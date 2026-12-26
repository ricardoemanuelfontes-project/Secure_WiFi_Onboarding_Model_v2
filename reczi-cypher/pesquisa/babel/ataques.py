"""
Ataques à cifra Babel. Cada ataque corre numa versão pequena (poucos símbolos), onde os
defeitos aparecem com menos amostras, como se faz na criptanálise a sério.

  python3 -I ataques.py <versão> <ataque> [n] [h]

Ataques: posicao, pares, conhecido, reutilizar, malear, todos.
"""
import math, os, random, sys, time, importlib
from multiprocessing import Pool

V = os.environ.get("BABEL") or (sys.argv[1] if __name__ == "__main__" and len(sys.argv) > 1 else "babel")
mod = importlib.import_module(V)
Babel = mod.Babel


def chi2(counts, expected):
    return sum((c - expected) ** 2 / expected for c in counts)


def z_of_chi2(x, dof):
    return (x - dof) / math.sqrt(2 * dof)


# ---------------------------------------------------------------- 1. desvio por posição
def _posicao(args):
    seed, keys, n, h, plain, L, fixed_r = args
    rnd = random.Random(seed)
    N = 1 << n
    cnt = [[0] * N for _ in range(L)]
    for _ in range(keys):
        c = Babel(rnd.randbytes(32), n, h)
        for t in range(L):
            m = 0 if plain == "zeros" else rnd.getrandbits(n - h)
            r = 0 if fixed_r else rnd.getrandbits(h)
            cnt[t][c.enc(m, r)] += 1
    return cnt


def posicao(n=6, h=2, keys=200_000, L=12):
    """Com muitas chaves, o primeiro, segundo, ... glifo têm alguma preferência? (como o RC4)"""
    print(f"== 1. desvio por posição (n={n}, h={h}, {keys} chaves)")
    N = 1 << n
    worst = 0
    for plain in ["zeros", "acaso"]:
        for fixed_r in [False, True]:
            parts = 4
            with Pool(parts) as p:
                res = p.map(_posicao, [(s, keys // parts, n, h, plain, L, fixed_r) for s in range(parts)])
            zs = []
            for t in range(L):
                tot = [sum(r[t][g] for r in res) for g in range(N)]
                zs.append(z_of_chi2(chi2(tot, keys / N), N - 1))
            worst = max(worst, max(abs(z) for z in zs))
            print(f"   texto={plain:5} homófonos={'fixos (RNG partido)' if fixed_r else 'ao acaso'}: z por posição " +
                  " ".join(f"{z:+.1f}" for z in zs))
    print(f"   pior |z| = {worst:.1f}  (|z| > 5 seria um desvio real)")
    return worst


# ---------------------------------------------------------------- 2. pares e repetições
def _pares(args):
    seed, steps, n, h, plain, fixed_r = args
    rnd = random.Random(seed)
    N, M = 1 << n, (1 << n) - 1
    dig = [0] * (N * N)
    gap = [0] * 9
    cmp_ = [0] * 9  # quantas comparações a cada distância (as primeiras posições de cada chave têm menos)
    diff = [0] * N
    rel = {}  # (m, (g - g_prev) mod N)
    per = 4096
    done = 0
    while done < steps:
        c = Babel(rnd.randbytes(32), n, h)
        hist = []
        for _ in range(per):
            m = 0 if plain == "zeros" else rnd.getrandbits(n - h)
            r = 0 if fixed_r else rnd.getrandbits(h)
            g = c.enc(m, r)
            if hist:
                dig[hist[-1] * N + g] += 1
                diff[(g - hist[-1]) & M] += 1
                key = (m, (g - hist[-1]) & M)
                rel[key] = rel.get(key, 0) + 1
            for k in range(1, 9):
                if len(hist) >= k:
                    cmp_[k] += 1
                    if hist[-k] == g:
                        gap[k] += 1
            hist.append(g)
            if len(hist) > 8:
                hist.pop(0)
        done += per
    return dig, gap, diff, rel, cmp_


def pares(n=6, h=2, steps=8_000_000):
    """Pares de glifos seguidos, repetições a curta distância, diferenças, e se o glifo revela o byte."""
    print(f"== 2. pares, repetições e diferenças (n={n}, h={h}, {steps} glifos)")
    N = 1 << n
    worst = 0
    for plain, fixed_r in [("acaso", False), ("zeros", False), ("zeros", True)]:
        with Pool(4) as p:
            res = p.map(_pares, [(s + 100, steps // 4, n, h, plain, fixed_r) for s in range(4)])
        dig = [sum(r[0][k] for r in res) for k in range(N * N)]
        gap = [sum(r[1][k] for r in res) for k in range(9)]
        diff = [sum(r[2][k] for r in res) for k in range(N)]
        cmps = [sum(r[4][k] for r in res) for k in range(9)]
        total = sum(dig)
        zd = z_of_chi2(chi2(dig, total / (N * N)), N * N - 1)
        zf = z_of_chi2(chi2(diff, total / N), N - 1)
        zg = [(gap[k] - cmps[k] / N) / math.sqrt(cmps[k] / N) for k in range(1, 9)]
        # relação byte <-> diferença de glifos (texto ao acaso)
        zr = 0.0
        if plain == "acaso":
            rel = {}
            for r in res:
                for k2, v in r[3].items():
                    rel[k2] = rel.get(k2, 0) + v
            D = 1 << (n - h)
            tab = [[rel.get((m, d), 0) for d in range(N)] for m in range(D)]
            rows = [sum(row) for row in tab]
            cols = [sum(tab[m][d] for m in range(D)) for d in range(N)]
            x = sum((tab[m][d] - rows[m] * cols[d] / total) ** 2 / (rows[m] * cols[d] / total)
                    for m in range(D) for d in range(N) if rows[m] and cols[d])
            zr = z_of_chi2(x, (D - 1) * (N - 1))
        w = max(abs(zd), abs(zf), max(abs(z) for z in zg), abs(zr))
        worst = max(worst, w)
        print(f"   texto={plain:5} homófonos={'fixos' if fixed_r else 'acaso'}: pares z={zd:+.1f}  diferenças z={zf:+.1f}  "
              f"byte↔diferença z={zr:+.1f}  repetições a 1..8: " + " ".join(f"{z:+.1f}" for z in zg))
    print(f"   pior |z| = {worst:.1f}")
    return worst


# ---------------------------------------------------------------- 3. texto conhecido: recuperar o estado
class Budget(Exception):
    pass


def recover(pairs, n, h, budget):
    """
    Procura em profundidade (adivinhar e deduzir): adivinha i, j, a iniciais e vai preenchendo a
    torre só quando é preciso, testando os homófonos possíveis. Devolve (estado, nós visitados).
    """
    N, M, H = 1 << n, (1 << n) - 1, 1 << h
    nodes = [0]
    L = len(pairs)

    def step(t, T, U, i, j, a):
        nodes[0] += 1
        if nodes[0] > budget:
            raise Budget
        if t == L:
            return (T[:], i, j, a)
        m, g = pairs[t]
        i2 = (i + 1) & M
        for Ti in ([T[i2]] if T[i2] is not None else [s for s in range(N) if U[s] is None]):
            newi = T[i2] is None
            if newi:
                T[i2], U[Ti] = Ti, i2
            j2 = (j + Ti) & M
            for Tj in ([T[j2]] if T[j2] is not None else [s for s in range(N) if U[s] is None]):
                newj = T[j2] is None
                if newj:
                    T[j2], U[Tj] = Tj, j2
                for r in range(H):
                    x = (((m << h) | r) + Tj + a) & M
                    if T[x] is not None:
                        if T[x] != g:
                            continue
                        newx = False
                    else:
                        if U[g] is not None:
                            continue
                        T[x], U[g] = g, x
                        newx = True
                    # mutação (com entradas desconhecidas = None)
                    S, SU = T[:], U[:]
                    def sw(p, q):
                        T[p], T[q] = T[q], T[p]
                        if T[p] is not None: U[T[p]] = p
                        if T[q] is not None: U[T[q]] = q
                    sw(i2, j2)
                    sw(x, (g + a) & M)
                    res = None
                    if T[i2] is not None:
                        res = step(t + 1, T, U, i2, j2, (a + g + T[i2]) & M)
                    else:  # a troca trouxe para i uma entrada ainda desconhecida: adivinhar
                        for s in [s for s in range(N) if U[s] is None]:
                            T[i2], U[s] = s, i2
                            res = step(t + 1, T, U, i2, j2, (a + g + s) & M)
                            if res:
                                break
                            T[i2], U[s] = None, None
                    if res:
                        return res
                    T[:], U[:] = S, SU
                    if newx:
                        T[x], U[g] = None, None
                if newj:
                    T[j2], U[Tj] = None, None
            if newi:
                T[i2], U[Ti] = None, None
        return None

    N_ = N
    for i0 in range(N_):
        for j0 in range(N_):
            for a0 in range(N_):
                res = step(0, [None] * N_, [None] * N_, i0, j0, a0)
                if res:
                    return res, nodes[0]
    return None, nodes[0]


def predicts(state, follow, n, h):
    """Com o estado recuperado, quantos dos glifos seguintes se decifram sem ambiguidade e bem."""
    T, i, j, a = state
    N, M = 1 << n, (1 << n) - 1
    T = T[:]
    ok = 0
    for m, g in follow:
        i = (i + 1) & M
        if T[i] is None: break
        j = (j + T[i]) & M
        if T[j] is None or g not in T: break
        x = T.index(g)
        v = (x - T[j] - a) & M
        if v >> h != m: break
        y = (g + a) & M
        T[i], T[j] = T[j], T[i]
        T[x], T[y] = T[y], T[x]
        if T[i] is None: break
        a = (a + g + T[i]) & M
        ok += 1
    return ok


def conhecido(sizes=((3, 1), (4, 1), (4, 2), (5, 1), (5, 2), (6, 2)), budget=30_000_000, tries=3):
    """Ataque de texto conhecido: com o texto e o glifo de cada posição, recuperar o estado da torre."""
    print("== 3. texto conhecido → recuperar o estado (adivinhar e deduzir)")
    rows = []
    for n, h in sizes:
        N = 1 << n
        for k in range(tries):
            rnd = random.Random(1000 * n + 10 * h + k)
            c = Babel(rnd.randbytes(32), n, h)
            data = [rnd.getrandbits(n - h) for _ in range(6 * N + 40)]
            glyphs = [c.enc(m, rnd.getrandbits(h)) for m in data]
            pairs = list(zip(data, glyphs))
            L = 6 * N
            t0 = time.time()
            try:
                st, nodes = recover(pairs[:L], n, h, budget)
                dt = time.time() - t0
                pred = predicts(st, pairs[L:], n, h) if st else 0
                rows.append((n, h, nodes, dt, pred))
                print(f"   n={n} (N={N}) h={h}: estado encontrado em {nodes:>11,} nós, {dt:6.1f}s; decifra {pred}/40 glifos seguintes")
            except Budget:
                dt = time.time() - t0
                rows.append((n, h, None, dt, 0))
                print(f"   n={n} (N={N}) h={h}: desisti ao fim de {budget:,} nós ({dt:.0f}s)")
    return rows


# ---------------------------------------------------------------- 4. reutilizar a chave
def reutilizar(n=11, h=3, msgs=3000):
    """Se a mesma chave cifrar muitas mensagens, o primeiro glifo é uma substituição fixa?"""
    print(f"== 4. mesma chave em {msgs} mensagens (n={n}, h={h})")
    rnd = random.Random(7)
    key = rnd.randbytes(32)
    seen = {}
    for _ in range(msgs):
        m = rnd.getrandbits(n - h)
        g = Babel(key, n, h).enc(m, rnd.getrandbits(h))
        seen.setdefault(g, set()).add(m)
    amb = sum(1 for s in seen.values() if len(s) > 1)
    print(f"   {len(seen)} glifos diferentes no 1.º lugar; glifos que correspondem a mais de um byte: {amb}")
    print("   → com chave repetida, o 1.º glifo é uma substituição fixa (cada glifo = um só byte).")
    return amb


# ---------------------------------------------------------------- 5. alterar um glifo
def malear(n=11, h=3, trials=300, L=200):
    """Trocar um glifo a meio: o resto da mensagem estraga-se (bom) ou só aquele byte (mau)?"""
    print(f"== 5. alterar um glifo a meio (n={n}, h={h})")
    rnd = random.Random(9)
    broken = []
    for _ in range(trials):
        key = rnd.randbytes(32)
        data = bytes(rnd.getrandbits(n - h) for _ in range(L))
        c = Babel(key, n, h)
        gl = [c.enc(m, rnd.getrandbits(h)) for m in data]
        p = rnd.randrange(L // 4, L // 2)
        gl[p] = (gl[p] + 1 + rnd.randrange((1 << n) - 1)) % (1 << n)
        d = Babel(key, n, h)
        out = bytes(d.dec(g) for g in gl)
        broken.append(sum(1 for k in range(p + 1, L) if out[k] != data[k]) / (L - p - 1))
    avg = sum(broken) / len(broken)
    print(f"   depois do glifo alterado, {100 * avg:.1f}% dos bytes saem errados (ao acaso seria {100 * (1 - 2 ** -(n - h)):.1f}%)")
    return avg


# ---------------------------------------------------------------- 6. índice de coincidência
def _ic(seq, N):
    from collections import Counter
    c = Counter(seq)
    L = len(seq)
    return sum(v * (v - 1) for v in c.values()) / (L * (L - 1)) * N if L > 1 else 0


def coincidencia(n=11, h=3, msgs=400):
    """
    Português a sério (o README da app) cifrado. (a) Índice de coincidência do texto cifrado
    (1.0 = ao acaso; o português em bytes dá muito mais). (b) Muitas mensagens com a MESMA chave,
    alinhadas por posição ("em profundidade", como se atacou a Chaocipher): coluna a coluna.
    """
    import pathlib
    print(f"== 6. índice de coincidência com português real (n={n}, h={h})")
    txt = pathlib.Path(__file__).resolve().parents[2].joinpath("README.md").read_bytes()
    rnd = random.Random(11)
    N = 1 << n
    c = Babel(rnd.randbytes(32), n, h)
    gl = [c.enc(b, rnd.getrandbits(h)) for b in txt]
    print(f"   texto: IC×256 = {_ic(list(txt), 256):.2f};  cifrado: IC×{N} = {_ic(gl, N):.3f}  (ao acaso: 1.000)")
    key = rnd.randbytes(32)
    cols = [[] for _ in range(8)]
    for k in range(msgs):
        start = rnd.randrange(len(txt) - 100)
        e = Babel(key, n, h)
        for t in range(8):
            cols[t].append(e.enc(txt[start + t], rnd.getrandbits(h)))
    ics = [_ic(col, N) for col in cols]
    print(f"   mesma chave, {msgs} mensagens, IC×{N} por coluna: " + " ".join(f"{v:.1f}" for v in ics))
    return ics


if __name__ == "__main__":
    what = sys.argv[2] if len(sys.argv) > 2 else "todos"
    t0 = time.time()
    if what in ("posicao", "todos"): posicao()
    if what in ("pares", "todos"): pares()
    if what in ("reutilizar", "todos"): reutilizar()
    if what in ("malear", "todos"): malear()
    if what in ("coincidencia", "todos"): coincidencia()
    if what in ("conhecido", "todos"): conhecido()
    print(f"({time.time() - t0:.0f}s)")
