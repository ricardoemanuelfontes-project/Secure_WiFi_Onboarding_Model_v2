"""
Cifra Babel, versão 4 (protótipo de pesquisa).

Igual à v3 com uma correção vinda dos ataques à v3: o fecho só mexia em `a`, que as voltas da
torre não usam, e o glifo escrito também só entrava em `a`. Cortar ou acrescentar um glifo deixava
as torres do emissor e do recetor quase alinhadas (passava 1,6× o acaso). Agora o glifo escrito
entra também no ponteiro k, e o fecho mexe em k, j e z.

--- (texto da v3) ---

Correções vindas dos ataques à v2:

  NÚCLEO: na v1/v2 a torre mudava pouco entre glifos (duas trocas, como o RC4), e em versões
  pequenas os pares de glifos seguidos mostravam desvios com texto constante (z = +22) e
  repetições a curta distância a menos (z = -5). Agora cada glifo dá duas voltas à torre com três
  ponteiros (i com passo ímpar secreto, j, k) e a máscara sai de uma consulta tripla
  z = T[j + T[i + T[z + k]]] (ideia do Spritz, o sucessor do RC4), antes da substituição.

  SELO: na v2 cada glifo do selo resumia o estado no seu momento, por isso qualquer pedaço final do
  selo era também um selo válido (cortar ou acrescentar um glifo passava 1 em 2^d em vez de 1 em
  2^(K·d)). Agora o selo inteiro é tirado de uma só fotografia do estado no fim dos dados, depois
  de um "fecho" que só acontece ali.

Mantém-se: torre de 2^n glifos baralhada pela chave, homófonos ao acaso, realimentação pelo glifo
escrito, semente de S glifos ao acaso no início.
"""
import os
from babel import Drbg

S = 4
K = 4


class BadSeal(Exception):
    pass


class Babel:
    def __init__(self, key, n=11, h=3):
        self.n, self.h, self.d = n, h, n - h
        self.N, self.M = 1 << n, (1 << n) - 1
        g = Drbg(key, b"Babel v4")
        T = list(range(self.N))
        for q in range(self.N - 1, 0, -1):
            r = g.below(q + 1)
            T[q], T[r] = T[r], T[q]
        self.T, self.U = T, [0] * self.N
        for p, s in enumerate(T):
            self.U[s] = p
        self.i, self.j, self.k, self.z, self.a = (g.below(self.N) for _ in range(5))
        self.w = 2 * g.below(self.N // 2) + 1  # passo ímpar: i percorre a torre toda

    def _swap(self, p, q):
        T, U = self.T, self.U
        T[p], T[q] = T[q], T[p]
        U[T[p]], U[T[q]] = p, q

    def _stir(self):
        T, M = self.T, self.M
        for _ in range(2):
            self.i = (self.i + self.w) & M
            self.j = (self.k + T[(self.j + T[self.i]) & M]) & M
            self.k = (self.i + self.k + T[self.j]) & M
            self._swap(self.i, self.j)
        self.z = T[(self.j + T[(self.i + T[(self.z + self.k) & M]) & M]) & M]

    def _after(self, x, g):
        M = self.M
        self._swap(x, (g + self.a + self.k) & M)
        self.a = (self.a + g) & M
        self.k = (self.k + g + 1) & M  # o glifo escrito mexe também nas voltas da torre

    def enc(self, m, r):
        self._stir()
        x = (((m << self.h) | r) + self.z + self.a) & self.M
        g = self.T[x]
        self._after(x, g)
        return g

    def dec(self, g):
        self._stir()
        x = self.U[g]
        v = (x - self.z - self.a) & self.M
        self._after(x, g)
        return v >> self.h

    def close(self, k):
        """Fecho e fotografia: k valores de d bits, todos tirados do estado no fim dos dados."""
        M = self.M  # só acontece aqui: o fim não se confunde com dados
        self.a = (self.a + self.N // 2 + 1) & M
        self.k = (self.k ^ self.a) & M
        self.j = (self.j + self.a + 1) & M
        self.z = (self.z + self.N // 2 + 1) & M
        out = []
        for _ in range(k):
            self._stir()
            out.append(self.z >> self.h)
        return out


def encrypt(key, data, n=11, h=3, rand=os.urandom, s=S, k=K):
    c = Babel(key, n, h)
    d = n - h
    rb = rand(2 * (s + len(data) + k) + 8)
    pos = [0]

    def rnd(bits):
        v = (rb[pos[0]] << 8) | rb[pos[0] + 1]
        pos[0] += 2
        return v & ((1 << bits) - 1)

    out = [c.enc(rnd(d), rnd(h)) for _ in range(s)]
    out += [c.enc(m, rnd(h)) for m in data]
    for v in c.close(k):
        out.append(c.enc(v, rnd(h)))
    return out


def decrypt(key, glyphs, n=11, h=3, s=S, k=K):
    if len(glyphs) < s + k:
        raise BadSeal("curta demais")
    c = Babel(key, n, h)
    for g in glyphs[:s]:
        c.dec(g)
    data = bytes(c.dec(g) for g in glyphs[s:len(glyphs) - k])
    want = c.close(k)
    got = [c.dec(g) for g in glyphs[len(glyphs) - k:]]
    if got != want:
        raise BadSeal("o selo não bate")
    return data


if __name__ == "__main__":
    key = os.urandom(32)
    msg = "Olá, Babel 4.".encode()
    a, b = encrypt(key, msg), encrypt(key, msg)
    assert decrypt(key, a) == msg and a != b
    for n, h in [(4, 1), (5, 2), (6, 2)]:
        data = bytes(x % (1 << (n - h)) for x in os.urandom(300))
        assert decrypt(key, encrypt(key, data, n, h), n, h) == data
    bad = a[:]; bad[6] ^= 1
    try:
        decrypt(key, bad); print("ERRO")
    except BadSeal:
        print("ida e volta ok (também nas versões pequenas); alteração apanhada")
    from glifos import GLIFOS
    print("".join(GLIFOS[g] for g in a))
