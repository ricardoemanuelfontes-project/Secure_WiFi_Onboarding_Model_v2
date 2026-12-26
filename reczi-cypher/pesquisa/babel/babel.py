"""
Cifra Babel, versão 1 (protótipo de pesquisa, NÃO usar na app).

Ideia: uma "torre" de N símbolos (glifos de vários alfabetos) baralhada pela chave. Cada byte
da mensagem é escrito como um glifo da torre; a torre muda a cada glifo (rotativa), e cada byte
tem 2^h formas possíveis (homófonos) escolhidas AO ACASO no momento de cifrar, por isso a mesma
mensagem com a mesma chave nunca sai igual. O glifo escrito realimenta o estado.

Parâmetros: n bits por glifo (N = 2^n símbolos), h bits de homófono, d = n - h bits de dados.
Versão real: n = 11 (2048 glifos), h = 3, d = 8 (um byte por glifo).
As versões pequenas (n = 4..8) servem para atacar: os defeitos aparecem mais depressa.
"""
import hmac, hashlib, os


class Drbg:
    """Bytes determinísticos a partir da chave (HMAC-SHA256 em modo contador)."""

    def __init__(self, key, label=b"Babel v1"):
        self.key, self.label, self.c, self.buf = key, label, 0, b""

    def byte(self):
        if not self.buf:
            self.buf = hmac.new(self.key, self.label + self.c.to_bytes(8, "big"), hashlib.sha256).digest()
            self.c += 1
        b, self.buf = self.buf[0], self.buf[1:]
        return b

    def below(self, bound):
        lim = 65536 - 65536 % bound
        while True:
            v = (self.byte() << 8) | self.byte()
            if v < lim:
                return v % bound


class Babel:
    def __init__(self, key, n=11, h=3, version=1):
        self.n, self.h, self.d = n, h, n - h
        self.N, self.M = 1 << n, (1 << n) - 1
        g = Drbg(key, b"Babel v%d" % version)
        T = list(range(self.N))
        for k in range(self.N - 1, 0, -1):
            r = g.below(k + 1)
            T[k], T[r] = T[r], T[k]
        self.T = T
        self.U = [0] * self.N
        for p, s in enumerate(T):
            self.U[s] = p
        self.i, self.j, self.a = g.below(self.N), g.below(self.N), g.below(self.N)

    def _swap(self, p, q):
        T, U = self.T, self.U
        T[p], T[q] = T[q], T[p]
        U[T[p]], U[T[q]] = p, q

    def _advance(self):
        self.i = (self.i + 1) & self.M
        self.j = (self.j + self.T[self.i]) & self.M

    def _mutate(self, x, g):
        M = self.M
        self._swap(self.i, self.j)
        self._swap(x, (g + self.a) & M)
        self.a = (self.a + g + self.T[self.i]) & M

    def enc(self, m, r):
        """m: d bits de dados; r: h bits ao acaso. Devolve o índice do glifo."""
        self._advance()
        v = (m << self.h) | r
        x = (v + self.T[self.j] + self.a) & self.M
        g = self.T[x]
        self._mutate(x, g)
        return g

    def dec(self, g):
        self._advance()
        x = self.U[g]
        v = (x - self.T[self.j] - self.a) & self.M
        self._mutate(x, g)
        return v >> self.h


def encrypt(key, data, n=11, h=3, rand=os.urandom):
    c = Babel(key, n, h)
    rs = rand(len(data))
    return [c.enc(m, rs[k] & ((1 << h) - 1)) for k, m in enumerate(data)]


def decrypt(key, glyphs, n=11, h=3):
    c = Babel(key, n, h)
    return bytes(c.dec(g) for g in glyphs)


if __name__ == "__main__":
    k = os.urandom(32)
    msg = "Olá, isto é um teste da cifra Babel.".encode()
    c1, c2 = encrypt(k, msg), encrypt(k, msg)
    assert decrypt(k, c1) == msg and decrypt(k, c2) == msg
    print("ida e volta ok; duas cifras da mesma mensagem iguais?", c1 == c2)
    # versões pequenas também
    for n, h in [(4, 1), (6, 2), (8, 2)]:
        d = n - h
        data = bytes(b % (1 << d) for b in os.urandom(500))
        assert decrypt(k, encrypt(k, data, n, h), n, h) == data
    print("versões pequenas ok")
