"""
TORDESILHAS — cifra por blocos de 128 bits (Espanha e Portugal).

Em 1494, em Tordesilhas, Castela e Portugal dividiram o mundo por uma linha (370 léguas a oeste de
Cabo Verde). A linha nunca ficou bem marcada: discutiu-se onde passava durante décadas, e em 1529
o Tratado de Saragoça teve de pôr outra do outro lado do globo, para as Molucas. Pela mesma altura,
a cifra de Filipe II (centenas de símbolos, mudada várias vezes) foi lida pelo francês François
Viète, e o rei queixou-se ao Papa de que só podia ser feitiçaria.

A ideia: uma rede de Feistel DESEQUILIBRADA em que a linha que divide o bloco MUDA em cada volta,
num sítio secreto. Em cada volta r:
  - LINHA: o bloco divide-se em m_r bits de baixo (a "fonte") e 128 - m_r bits de cima (o "alvo"),
    com m_r secreto entre 24 e 104;
  - GALEÃO: o alvo recebe (ou-exclusivo) uma função da fonte: duas camadas de S-caixa secreta
    ("Simancas", o arquivo do Estado de Filipe II) e duas voltas ARX;
  - o bloco roda m_r bits para a direita, para o alvo da volta passar a fonte da volta seguinte.
SARAGOÇA prepara a chave: a S-caixa, as 24 linhas e as chaves de cada volta.
Modo contador (CTR): nonce de 64 bits e contador de 64 bits.

Blocos como pares (hi, lo) de uint64, vetorizados com numpy.
"""
import numpy as np
from comum import Drbg

ROUNDS = 24
U64, U32 = np.uint64, np.uint32
M64 = (1 << 64) - 1


def _shl(h, l, s):
    if s == 0:
        return h, l
    if s < 64:
        return (h << U64(s)) | (l >> U64(64 - s)), l << U64(s)
    if s == 64:
        return l.copy(), np.zeros_like(l)
    return l << U64(s - 64), np.zeros_like(l)


def _shr(h, l, s):
    if s == 0:
        return h, l
    if s < 64:
        return h >> U64(s), (l >> U64(s)) | (h << U64(64 - s))
    if s == 64:
        return np.zeros_like(h), h.copy()
    return np.zeros_like(h), h >> U64(s - 64)


def _rotr(h, l, s):
    a, b = _shr(h, l, s)
    c, d = _shl(h, l, (128 - s) % 128)
    return a | c, b | d


def _rotl(h, l, s):
    return _rotr(h, l, (128 - s) % 128)


def _low(h, l, m):
    if m <= 64:
        return np.zeros_like(h), l & U64((1 << m) - 1) if m < 64 else l.copy()
    return h & U64((1 << (m - 64)) - 1), l.copy()


def _r32(x, r):
    return (x << U32(r)) | (x >> U32(32 - r))


class Tordesilhas:
    def __init__(self, key: bytes, rounds=ROUNDS):
        g = Drbg(key, "Tordesilhas / Saragoça")
        self.rounds = rounds
        self.sbox = np.array(g.perm(256), dtype=U32)  # Simancas
        self.lines = []
        for r in range(rounds):  # linhas: nunca duas iguais seguidas, e nunca a meio exato
            while True:
                m = 24 + g.below(81)
                if m != 64 and (not self.lines or abs(m - self.lines[-1]) >= 8):
                    break
            self.lines.append(m)
        self.rk = np.array([[g.word() for _ in range(4)] for _ in range(rounds)], dtype=U32)

    def _sub(self, w):
        s = self.sbox
        return (s[w & 255] | (s[(w >> U32(8)) & 255] << U32(8)) | (s[(w >> U32(16)) & 255] << U32(16))
                | (s[w >> U32(24)] << U32(24)))

    def _galeao(self, h, l, r):
        k = self.rk[r]
        w = [(l & U64(0xFFFFFFFF)).astype(U32) ^ k[0], (l >> U64(32)).astype(U32) ^ k[1],
             (h & U64(0xFFFFFFFF)).astype(U32) ^ k[2], (h >> U64(32)).astype(U32) ^ k[3]]
        for _ in range(2):
            w = [self._sub(x) for x in w]
            a, b, c, d = w
            a = a + b; d = _r32(d ^ a, 16)
            c = c + d; b = _r32(b ^ c, 12)
            a = a + b; d = _r32(d ^ a, 8)
            c = c + d; b = _r32(b ^ c, 7)
            w = [b, c, d, a]
        lo = w[0].astype(U64) | (w[1].astype(U64) << U64(32))
        hi = w[2].astype(U64) | (w[3].astype(U64) << U64(32))
        return hi, lo

    def encrypt(self, h, l):
        h, l = h.copy(), l.copy()
        with np.errstate(over="ignore"):
            for r in range(self.rounds):
                m = self.lines[r]
                fh, fl = self._galeao(*_low(h, l, m), r)
                fh, fl = _shl(fh, fl, m)
                h, l = _rotr(h ^ fh, l ^ fl, m)
        return h, l

    def decrypt(self, h, l):
        h, l = h.copy(), l.copy()
        with np.errstate(over="ignore"):
            for r in reversed(range(self.rounds)):
                m = self.lines[r]
                h, l = _rotl(h, l, m)
                fh, fl = self._galeao(*_low(h, l, m), r)
                fh, fl = _shl(fh, fl, m)
                h, l = h ^ fh, l ^ fl
        return h, l


def _ctr(c, nonce: bytes, n):
    nv = U64(int.from_bytes(nonce[:8], "big"))
    h = np.full(n, nv, dtype=U64)
    l = np.arange(n, dtype=U64)
    a, b = c.encrypt(h, l)
    return np.stack([a, b], axis=1).astype(">u8").tobytes()


def encrypt(key, nonce, msg: bytes):
    ks = _ctr(Tordesilhas(key), nonce, (len(msg) + 15) // 16)
    return bytes(x ^ y for x, y in zip(msg, ks))


decrypt = encrypt


def fluxo(key, nbytes, rounds=ROUNDS, nonce=b"\0" * 8):
    return _ctr(Tordesilhas(key, rounds), nonce, nbytes // 16 + 1)[:nbytes]


if __name__ == "__main__":
    import os
    k = os.urandom(32)
    c = Tordesilhas(k)
    rng = np.random.default_rng(2)
    h = rng.integers(0, 2**63, 1000, dtype=np.uint64) * U64(2) + U64(1)
    l = rng.integers(0, 2**63, 1000, dtype=np.uint64) * U64(2)
    assert all(np.array_equal(x, y) for x, y in zip(c.decrypt(*c.encrypt(h, l)), (h, l)))
    n = os.urandom(8)
    m = "Viète leu a cifra de Filipe II.".encode()
    assert decrypt(k, n, encrypt(k, n, m)) == m
    print("ida e volta ok; linhas:", c.lines)
