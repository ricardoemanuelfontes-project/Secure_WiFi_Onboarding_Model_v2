"""
Ponto 11 do IDEIAS.md: a Quinas contra a procura automática de trilhos diferenciais.

É o método das ferramentas de hoje para cifras ARX (CryptoSMT, CASCADA, ArxPy): escrever as contas
da permutação como um problema SAT e pedir a um resolvedor (aqui o CaDiCaL, pela pysat) o trilho
diferencial de menor peso. O peso é -log2 da probabilidade: um trilho de peso 40 passa com
probabilidade 2^-40.

O modelo (diferenças por ou-exclusivo):
  - rotações e ou-exclusivos passam as diferenças sem custo;
  - as constantes não contam (não mudam diferenças);
  - cada soma mod 2^32 segue as condições de Lipmaa e Moriai (FSE 2001): para entradas com
    diferenças a, b e saída com diferença c, o par é possível se, em cada bit i em que a, b e c
    coincidem, a(i+1) ^ b(i+1) ^ c(i+1) = b(i); o peso é o número de bits 0..30 em que não
    coincidem.

Três modelos:
  livre   qualquer diferença de entrada nos 768 bits, conta todas as somas. É a medida das
          cifras publicadas (o "melhor trilho em r voltas"), e dá o limite para as 21 voltas:
          um trilho de 21 voltas parte-se em bocados, e o peso dele é pelo menos a soma dos
          mínimos dos bocados.
  nonce   como o atacante a vê: só o nonce (palavras 8 a 11) muda, a partir da volta 0, e só se
          vê a porta (palavras 0 a 7) no fim. As somas que não chegam à porta não contam.
  chave   o mesmo, mas também a chave (palavras 0 a 7) pode mudar: chave relacionada.

Uso: python3 rt_trilhos.py <modelo> <volta_inicial> <voltas> [verificar]
Escreve uma linha JSON com o peso mínimo, o trilho (entrada e saída) e o tempo. Com "verificar",
confirma o trilho com pares aleatórios (só para pesos pequenos): é a prova de que o modelo não
está errado.
"""
import json, sys, time
import numpy as np
from pysat.formula import WCNF
from pysat.examples.rc2 import RC2
from pysat.card import ITotalizer
from pysat.solvers import Solver
import quinas as Q
from comum import rotl_np

PALAVRA = Q.fibonacci_word(Q.ROUNDS)
FALSO = 1  # a variável 1 é sempre falsa: a palavra ZERO é [FALSO] * 32


class Traco:
    """Executa a permutação sobre "vistas" (palavra, rotação) e regista as operações."""

    def __init__(self, n0=1):
        self.ops = []      # (tipo, saida, (p1, r1), (p2, r2))
        self.n = n0        # palavra 0 = diferença zero; as de entrada vêm antes de n0

    def nova(self):
        self.n += 1
        return self.n - 1

    @staticmethod
    def rot(v, r):
        return (v[0], (v[1] + r) % 32)

    def xor(self, x, y):
        if x[0] == 0:
            return y
        if y[0] == 0:
            return x
        o = self.nova()
        self.ops.append(("xor", o, x, y))
        return (o, 0)

    def add(self, x, y):
        if x[0] == 0 and y[0] == 0:
            return (0, 0)
        o = self.nova()
        self.ops.append(("add", o, x, y))
        return (o, 0)


def tracar(entrada, s, L, n0):
    """entrada: 24 vistas (palavras < n0). Aplica as voltas s..s+L-1 da Quinas; devolve o traço e
    as 24 vistas do fim."""
    t = Traco(n0)
    st = list(entrada)
    j = PALAVRA[:s].count("A")
    for r in range(s, s + L):
        if PALAVRA[r] == "A":
            for i in range(8):  # arcos
                st[2 * i] = t.add(st[2 * i], st[16 + i])
                st[2 * i + 1] = t.xor(st[2 * i + 1], t.rot(st[2 * i], 7))
                st[16 + i] = t.xor(st[16 + i], t.rot(t.add(st[2 * i + 1], st[2 * i]), 9))
            w = Q.LINHA[j]
            j += 1
            anel = st[:16]
            st[:16] = [anel[(k - w) % 16] for k in range(16)]  # novo[(k+w)%16] = velho[k]
            for k in range(16):
                st[k] = t.add(st[k], t.rot(t.xor(st[(k - 1) % 16], st[(k + 1) % 16]), 13))
            for i in range(8):  # estrela
                st[16 + i] = t.add(st[16 + i], t.xor(t.rot(st[16 + Q.ESTRELA[i]], 18), st[16 + (i + 1) % 8]))
        else:
            for a, b, c, d in Q.COLUNAS:  # laço (o quarto de volta do ChaCha)
                st[a] = t.add(st[a], st[b]); st[d] = t.rot(t.xor(st[d], st[a]), 16)
                st[c] = t.add(st[c], st[d]); st[b] = t.rot(t.xor(st[b], st[c]), 12)
                st[a] = t.add(st[a], st[b]); st[d] = t.rot(t.xor(st[d], st[a]), 8)
                st[c] = t.add(st[c], st[d]); st[b] = t.rot(t.xor(st[b], st[c]), 7)
    return t, st


def modelo(nome, s, L):
    livres = {"livre": range(24), "nonce": range(8, 12), "chave": range(12)}[nome]
    entrada = [(0, 0)] * 24
    for n, p in enumerate(livres):
        entrada[p] = (n + 1, 0)
    t, saida = tracar(entrada, s, L, len(livres) + 1)
    ops = t.ops
    if nome != "livre":  # só se vê a porta: só contam as operações que lá chegam
        precisa = {v[0] for v in saida[:8] if v[0]}
        usadas = []
        for op in reversed(ops):
            if op[1] in precisa:
                usadas.append(op)
                precisa.update(x[0] for x in op[2:] if x[0])
        ops = list(reversed(usadas))
    return entrada, livres, ops, saida


class Cnf:
    def __init__(self):
        self.nv = 1
        self.duras = [[-FALSO]]
        self.pesos = []
        self.bits = {0: [FALSO] * 32}

    def palavra(self, p):
        if p not in self.bits:
            self.bits[p] = list(range(self.nv + 1, self.nv + 33))
            self.nv += 32
        return self.bits[p]

    def vista(self, v):
        b = self.palavra(v[0])
        return [b[(i - v[1]) % 32] for i in range(32)]  # rotl: bit i vem do bit i - r

    def xor(self, o, x, y):
        a, b, c = self.vista(x), self.vista(y), self.palavra(o)
        for i in range(32):
            self.duras += [[-a[i], -b[i], -c[i]], [a[i], b[i], -c[i]], [a[i], -b[i], c[i]], [-a[i], b[i], c[i]]]

    def add(self, o, x, y):
        a, b, c = self.vista(x), self.vista(y), self.palavra(o)
        D = self.duras
        D += [[-a[0], -b[0], -c[0]], [a[0], b[0], -c[0]], [a[0], -b[0], c[0]], [-a[0], b[0], c[0]]]
        for i in range(31):
            self.nv += 1
            w = self.nv
            self.pesos.append(w)
            # w = 1 se e só se a, b e c não coincidem no bit i
            D += [[-a[i], b[i], w], [a[i], -b[i], w], [-a[i], c[i], w], [a[i], -c[i], w],
                  [-w, a[i], b[i], c[i]], [-w, -a[i], -b[i], -c[i]]]
            # se coincidem: a(i+1) ^ b(i+1) ^ c(i+1) ^ b(i) = 0
            q = [a[i + 1], b[i + 1], c[i + 1], b[i]]
            for m in range(16):
                if bin(m).count("1") % 2:  # proíbe as atribuições de paridade ímpar
                    D.append([w] + [(-q[k] if (m >> k) & 1 else q[k]) for k in range(4)])


def minimo(duras, pesos, nv, metodo, kmin=0, kmax=400, registo=None):
    """O peso mínimo. "rc2": MaxSAT (núcleos). "sobe": SAT com o peso <= k, k = kmin, kmin+1, ...
    (a primeira solução é a melhor; cada "não" antes dela é uma prova)."""
    if metodo == "rc2":
        w = WCNF()
        for c in duras:
            w.append(c)
        for p in pesos:
            w.append([-p], weight=1)
        with RC2(w, solver="cd15", adapt=True, exhaust=True, minz=True) as rc2:
            m = rc2.compute()
            return rc2.cost, m
    tot = ITotalizer(lits=pesos, ubound=kmax, top_id=nv)
    with Solver(name="cd15", bootstrap_with=duras) as sol:
        for c in tot.cnf.clauses:
            sol.add_clause(c)
        for k in range(kmin, kmax + 1):
            t0 = time.time()
            ok = sol.solve(assumptions=[-tot.rhs[k]])
            if registo:
                registo(k, ok, time.time() - t0)
            if ok:
                return k, sol.get_model()
    return None, None


def resolver(nome, s, L, metodo="sobe", kmin=0, registo=None):
    entrada, livres, ops, saida = modelo(nome, s, L)
    f = Cnf()
    ent_bits = []
    for p in livres:
        ent_bits += f.palavra(entrada[p][0])
    f.duras.append(list(ent_bits))  # alguma diferença na entrada
    for tp, o, x, y in ops:
        (f.add if tp == "add" else f.xor)(o, x, y)
    for v in saida:
        f.vista(v)
    t0 = time.time()
    custo, m = minimo(f.duras, f.pesos, f.nv, metodo, kmin, registo=registo)
    dt = time.time() - t0
    m = set(x for x in m if x > 0)

    def val(v):
        b = f.vista(v)
        return sum(1 << i for i in range(32) if b[i] in m)

    din = [val(entrada[p]) if entrada[p][0] else 0 for p in range(24)]
    dout = [val(v) if v[0] else 0 for v in saida]
    return {"modelo": nome, "inicio": s, "voltas": L, "padrao": PALAVRA[s:s + L], "peso": custo,
            "somas": sum(1 for o in ops if o[0] == "add"), "segundos": round(dt, 1),
            "entrada": [f"{x:08x}" for x in din], "saida": [f"{x:08x}" for x in dout]}


def segmento(S, s, L):
    """As voltas s..s+L-1 da permutação, iguais às de quinas.permute (S: (24, B) uint32)."""
    o, a = S[:16], S[16:]
    j = PALAVRA[:s].count("A")
    with np.errstate(over="ignore"):
        for r in range(s, s + L):
            if PALAVRA[r] == "A":
                for i in range(8):
                    o[2 * i] += a[i]
                    o[2 * i + 1] ^= rotl_np(o[2 * i], 7)
                    a[i] ^= rotl_np(o[2 * i + 1] + o[2 * i], 9)
                o[:] = np.roll(o, Q.LINHA[j], axis=0)
                j += 1
                for k in range(16):
                    o[k] += rotl_np(o[(k - 1) % 16] ^ o[(k + 1) % 16], 13)
                for i in range(8):
                    a[i] += rotl_np(a[Q.ESTRELA[i]], 18) ^ a[(i + 1) % 8]
            else:
                for c in Q.COLUNAS:
                    Q._qr(S, *c)
            a[0] ^= Q.OURO[r]
            o[15] ^= Q.OURO[64 + r]
    return S


def verificar(res, n=1 << 22, rng=np.random.default_rng(11)):
    """Conta quantos pares aleatórios seguem a diferença do trilho (entrada -> saída)."""
    s, L = res["inicio"], res["voltas"]
    din = np.array([int(x, 16) for x in res["entrada"]], dtype=np.uint32)[:, None]
    dout = np.array([int(x, 16) for x in res["saida"]], dtype=np.uint32)[:, None]
    olhar = slice(0, 24) if res["modelo"] == "livre" else slice(0, 8)
    certos, feitos = 0, 0
    while feitos < n:
        B = min(1 << 20, n - feitos)
        X = rng.integers(0, 1 << 32, size=(24, B), dtype=np.uint32)
        Y = X ^ din
        segmento(X, s, L)
        segmento(Y, s, L)
        certos += int(np.all((X ^ Y)[olhar] == dout[olhar], axis=0).sum())
        feitos += B
    return certos, feitos


if __name__ == "__main__":
    nome, s, L = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
    opcoes = sys.argv[4:]
    metodo = "rc2" if "rc2" in opcoes else "sobe"
    kmin = next((int(o[5:]) for o in opcoes if o.startswith("kmin=")), 0)
    def registo(k, ok, dt):
        print(f"# {nome} {s} {L}: peso <= {k}: {'sim' if ok else 'não'} ({dt:.1f} s)", file=sys.stderr, flush=True)
    res = resolver(nome, s, L, metodo, kmin, registo)
    if "verificar" in opcoes and res["peso"] <= 18:
        c, n = verificar(res)
        res["verificado"] = f"{c} de {n} pares (o trilho promete pelo menos 2^-{res['peso']} = {n / 2 ** res['peso']:.0f})"
    print(json.dumps(res), flush=True)
