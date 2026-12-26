"""
GRANDE CIFRA — nomenclador com sobrecifra (França).

A "Grande Chiffre" de Antoine e Bonaventure Rossignol, ao serviço de Luís XIV, cifrava sílabas
francesas em números (cerca de 587), com homófonos e armadilhas: um dos números queria dizer
"apaga o anterior". Ficou por ler quase dois séculos, até Étienne Bazeries a quebrar na década de
1890, a adivinhar que os números eram sílabas (o primeiro grupo que leu foi "les ennemis").
O próprio Blaise de Vigenère (1586) inventou a autochave, em que a mensagem serve de chave a si
mesma; a cifra que hoje tem o seu nome é, na verdade, de Bellaso (1553).

A ideia: as duas coisas por cima uma da outra.
  1. ROSSIGNOL (nomenclador): o texto parte-se em palavras e sílabas portuguesas frequentes (com
     recurso a bytes para o resto), e cada unidade vira um código de 4 algarismos (0000 a 9999).
     As unidades frequentes têm mais códigos (homófonos), em proporção à frequência, para a
     contagem de frequências (o ataque de al-Kindi) ver tudo plano. Há NULOS (códigos que não
     querem dizer nada) e armadilhas APAGA (um código ao acaso seguido de "apaga o anterior").
     A tabela é baralhada pela chave.
  2. CÂMARA NEGRA (sobrecifra): cada código soma-se, módulo 10000, a um número de uma cadeia
     secreta (à maneira das "adições em cadeia" dos códigos do séc. XX), que passa por uma tabela
     secreta de 10000 entradas, nova em cada mensagem, e leva também o código anterior da mensagem
     (a autochave de Vigenère):
        r_i = P[(r_{i-7} + P[(r_{i-3} + p_{i-1} + i) mod N]) mod N],  c_i = (p_i + r_i) mod N
  3. SELO DO REI: no fim, um "fecho" que só acontece ali e 4 códigos de selo.

Saída: algarismos (a mensagem é um telegrama de grupos de 4), precedidos do nonce.
"""
import hmac, hashlib, json, os, random, re
from comum import Drbg

N = 10000
NULOS, APAGAS = 200, 50
SELO = 4
AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.normpath(os.path.join(AQUI, "..", ".."))
TREINO = ["README.md", "THREAT_MODEL.md", "CIFRA_RECZI.md", "IDEIAS.md"]
TESTE = ["AUDITORIA.md", "pesquisa/babel/RELATORIO.md"]

PALAVRAS = """de a o que e do da em um para é com não uma os no se na por mais as dos como mas foi ao ele
das tem à seu sua ou ser quando muito há nos já está eu também só pelo pela até isso ela entre era
depois sem mesmo aos ter seus quem nas me esse eles estão você tinha foram essa num nem suas meu às
minha têm numa pelos elas havia seja qual será nós tenho lhe deles essas esses pelas este fosse dele
tu te vocês vos lhes meus minhas teu tua teus tuas nosso nossa nossos nossas dela delas esta estes
estas aquele aquela isto aquilo estou amanhã hoje ontem agora sim obrigado obrigada bom boa dia noite
casa hora horas onde porque então ainda bem tudo nada sempre nunca aqui ali lá vou vai vamos fazer
ir ver dizer pode posso quero sei chave mensagem cifra texto código palavra tempo coisa vez""".split()
ATAQUES = ["ch", "lh", "nh", "qu", "gu", "br", "cr", "dr", "fr", "gr", "pr", "tr", "bl", "cl", "fl", "pl",
           "b", "c", "d", "f", "g", "j", "l", "m", "n", "p", "r", "s", "t", "v", "x", "z", "ç"]
VOGAIS = ["a", "e", "i", "o", "u", "ã", "á", "é", "í", "ó", "ú", "â", "ê", "ô", "õ"]
FINAIS = ["ão", "ões", "ção", "ções", "mente", "ar", "er", "ir", "es", "as", "os", "em", "am", "or",
          "al", "ente", "ado", "ada", "ndo", "nte", "st", "ns", "is", "ais", "eis", "ou", "ei", "ui",
          "ss", "rr", "nd", "mp", "nt", "rt", "rm", "sc"]
PONT = [" ", ". ", ", ", ".", ",", "? ", "! ", "\n", "\n\n", ": ", "-", "(", ")", "\"", "`"]


def unidades():
    u = set(PONT) | set(FINAIS) | set(PALAVRAS) | {w + " " for w in PALAVRAS}
    u |= {a + v for a in ATAQUES for v in VOGAIS} | set(VOGAIS)
    u = sorted(u, key=lambda s: (-len(s), s))
    return u


UNIDADES = unidades()
_RE = re.compile("|".join(re.escape(x) for x in UNIDADES))


def tokens(texto: str):
    """Unidades (str) ou bytes soltos (int) para o que não está no nomenclador."""
    out, pos = [], 0
    for m in _RE.finditer(texto):
        for b in texto[pos:m.start()].encode():
            out.append(b)
        out.append(m.group())
        pos = m.end()
    for b in texto[pos:].encode():
        out.append(b)
    return out


def _corpus(nomes):
    return "\n\n".join(open(os.path.join(RAIZ, n), encoding="utf-8").read() for n in nomes)


def pesos():
    """Homófonos por unidade (congelados em nomenclador.json: a tabela não pode mudar)."""
    f = os.path.join(AQUI, "nomenclador.json")
    if os.path.exists(f):
        return json.load(open(f, encoding="utf-8"))
    cont = {}
    for t in tokens(_corpus(TREINO)):
        k = t if isinstance(t, str) else "#%d" % t
        cont[k] = cont.get(k, 0) + 1
    todas = UNIDADES + ["#%d" % b for b in range(256)]
    livres = N - NULOS - APAGAS - len(todas)
    total = sum(cont.get(k, 0) for k in todas)
    w = {k: 1 + int(livres * cont.get(k, 0) / total) for k in todas}
    resto = N - NULOS - APAGAS - sum(w.values())
    for k in sorted(todas, key=lambda k: -cont.get(k, 0))[:resto]:
        w[k] += 1
    assert sum(w.values()) == N - NULOS - APAGAS
    json.dump(w, open(f, "w", encoding="utf-8"), ensure_ascii=False, indent=0, sort_keys=True)
    return w


PESOS = pesos()


class Nomenclador:
    def __init__(self, key):
        p = Drbg(key, "Grande Cifra / Rossignol").perm(N)
        self.cod, self.uni, i = {}, {}, 0
        for k in sorted(PESOS):
            self.cod[k] = p[i:i + PESOS[k]]
            for c in self.cod[k]:
                self.uni[c] = k
            i += PESOS[k]
        self.nulos = set(p[i:i + NULOS]); i += NULOS
        self.apagas = p[i:i + APAGAS]
        self.apaga_set = set(self.apagas)
        self._todas = list(PESOS)

    def codifica(self, texto, rnd: random.Random, p_nulo=0.08, p_apaga=0.03, homofonos=True):
        out = []
        for t in tokens(texto):
            while rnd.random() < p_nulo:
                out.append(rnd.choice(sorted(self.nulos)))
            if rnd.random() < p_apaga:
                out.append(rnd.choice(self.cod[rnd.choice(self._todas)]))
                out.append(rnd.choice(self.apagas))
            k = t if isinstance(t, str) else "#%d" % t
            out.append(rnd.choice(self.cod[k]) if homofonos else self.cod[k][0])
        return out

    def descodifica(self, codes):
        pilha = []
        for c in codes:
            if c in self.nulos:
                continue
            if c in self.apaga_set:
                pilha.pop()
                continue
            pilha.append(self.uni[c])
        b = bytearray()
        for k in pilha:
            b += bytes([int(k[1:])]) if k.startswith("#") else k.encode()
        return b.decode()


class CamaraNegra:
    """Sobrecifra: cadeia de 7 números módulo 10000, com tabela secreta por mensagem e autochave."""

    def __init__(self, key, nonce):
        g = Drbg(hmac.new(key, b"Camara Negra" + nonce, hashlib.sha256).digest(), "por mensagem")
        self.P = g.perm(N)
        self.r = [g.below(N) for _ in range(7)]
        self.prev = g.below(N)
        self.i = 0

    def _next(self):
        P, r = self.P, self.r
        y = P[(r[-3] + self.prev + self.i) % N]
        v = P[(r[-7] + y) % N]
        r.append(v)
        del r[0]
        self.i += 1
        return v

    def enc(self, p):
        c = (p + self._next()) % N
        self.prev = p
        return c

    def dec(self, c):
        p = (c - self._next()) % N
        self.prev = p
        return p

    def selo(self):
        self.r[-1] = (self.r[-1] + N // 2 + 1) % N  # o fecho: só acontece aqui
        self.prev = (self.prev + 7919) % N
        return [self.enc(0) for _ in range(SELO)]


def encrypt(key, nonce, texto: str, rnd=None, **kw):
    rnd = rnd or random.Random(os.urandom(16))
    codes = Nomenclador(key).codifica(texto, rnd, **kw)
    cn = CamaraNegra(key, nonce)
    out = [cn.enc(p) for p in codes] + cn.selo()
    return "".join("%04d" % c for c in out)


def decrypt(key, nonce, digitos: str):
    cs = [int(digitos[i:i + 4]) for i in range(0, len(digitos), 4)]
    if len(cs) < SELO or len(digitos) % 4:
        raise ValueError("curta demais")
    cn = CamaraNegra(key, nonce)
    codes = [cn.dec(c) for c in cs[:-SELO]]
    if cn.selo() != cs[-SELO:]:
        raise ValueError("o selo do rei não bate")
    return Nomenclador(key).descodifica(codes)


def fluxo_codigos(key, n, nonce=b"\0" * 16):
    """A cadeia da Câmara Negra sozinha (texto a zeros): n números módulo 10000."""
    cn = CamaraNegra(key, nonce)
    return [cn.enc(0) for _ in range(n)]


def fluxo(key, nbytes, nonce=b"\0" * 16):
    """Para a bateria: números < 8192 da cadeia, 13 bits cada (os outros deitam-se fora)."""
    bits, acc, nb, out = 0, 0, 0, bytearray()
    cn = CamaraNegra(key, nonce)
    while len(out) < nbytes:
        v = cn.enc(0)
        if v >= 8192:
            continue
        acc = (acc << 13) | v
        nb += 13
        while nb >= 8:
            nb -= 8
            out.append((acc >> nb) & 255)
        acc &= (1 << nb) - 1
    return bytes(out[:nbytes])


if __name__ == "__main__":
    k, n = os.urandom(32), os.urandom(16)
    m = "Encontro amanhã às nove, no sítio do costume. Traz a chave nova! Ω"
    ct = encrypt(k, n, m)
    assert decrypt(k, n, ct) == m
    bad = ct[:8] + ("%04d" % ((int(ct[8:12]) + 1) % N)) + ct[12:]
    try:
        decrypt(k, n, bad); print("ERRO: alteração aceite")
    except (ValueError, KeyError, IndexError, UnicodeDecodeError):
        pass
    print(ct[:60], "...")
    t = _corpus(TESTE)
    nom = Nomenclador(k)
    cs = nom.codifica(t, random.Random(1))
    assert nom.descodifica(cs) == t
    print("ida e volta ok; corpus de teste: %d carateres -> %d códigos (%.2f car./código, %.2f algarismos por caráter)"
          % (len(t), len(cs), len(t) / len(cs), 4 * len(cs) / len(t)))
    print("unidades:", len(UNIDADES), "+ 256 bytes; códigos: %d com homófonos, %d nulos, %d apagas"
          % (N - NULOS - APAGAS, NULOS, APAGAS))
