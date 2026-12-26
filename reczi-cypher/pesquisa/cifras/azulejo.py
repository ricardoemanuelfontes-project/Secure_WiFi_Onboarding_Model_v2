"""
AZULEJO — cifra por blocos de 128 bits (mundo árabe).

"Azulejo" vem do árabe az-zulayj, "pedrinha polida". Os padrões geométricos islâmicos (o zellige
de Marrocos, o girih) cobrem paredes com estrelas e laços que nunca se repetem de forma simples:
em 2007, Lu e Steinhardt mostraram que o girih do santuário Darb-i Imam (Isfahan, 1453) é quase
um quasicristal. A sequência quasiperiódica mais simples é a palavra de Fibonacci, e foi em Bugia
(Argélia), com mestres árabes, que Leonardo de Pisa (Fibonacci) aprendeu os algarismos que levou
para a Europa (Liber Abaci, 1202). Em Bagdade, no séc. IX, al-Kindi escreveu o primeiro texto
conhecido sobre análise de frequências, o primeiro ataque sistemático a cifras.

A ideia: duas voltas diferentes, encadeadas pela palavra de Fibonacci (ABAABABAABAAB...), que
nunca se repete com período nenhum. Com 21 voltas (um número de Fibonacci): 13 A e 8 B.
  A = ESTRELA: chave, S-caixa "al-Jabr" (inverso num corpo finito, com afim próprio), e os 16 bytes
      trocam de lugar como as pontas de uma estrela: i -> (k·i + t) mod 16, com k ímpar
      (estrela {16/k}) e t tirados da chave da volta.
  B = LAÇO: chave e uma volta ARX (soma, rotação, ou-exclusivo) sobre as 4 palavras de 32 bits.
IBN DURAIHIM prepara as chaves das voltas (Ibn ad-Durayhim, séc. XIV, escreveu sobre cifras):
K_n = S(rodar(K_{n-1})) ^ K_{n-2} ^ ouro(n), uma recorrência à maneira de Fibonacci, com
constantes tiradas do número de ouro.
Modo contador (CTR): nonce de 64 bits e contador de 64 bits.

Nota de desenho (primeiro ataque, antes de escrever a cifra): a S-caixa óbvia, o inverso módulo
257, tem a propriedade do ESPELHO: s(x ^ ff) = s(x) ^ ff para todos os x (diferencial de
probabilidade 1). Ficou de fora. Ver S_257 abaixo, usada só nos ataques.
"""
from decimal import Decimal, getcontext
import numpy as np

ROUNDS = 21


def fibonacci_word(n):
    a, b = "A", "AB"
    while len(b) < n:
        a, b = b, b + a
    return b[:n]


def _gmul(a, b, poly=0x11D):
    p = 0
    while b:
        if b & 1:
            p ^= a
        a <<= 1
        if a & 0x100:
            a ^= poly
        b >>= 1
    return p


def _sbox_aljabr():
    inv = [0] * 256
    for x in range(1, 256):
        for y in range(1, 256):
            if _gmul(x, y) == 1:
                inv[x] = y
                break
    r = lambda v, k: ((v << k) | (v >> (8 - k))) & 255
    s = [inv[x] ^ r(inv[x], 1) ^ r(inv[x], 3) ^ r(inv[x], 4) ^ r(inv[x], 6) ^ 0xC6 for x in range(256)]
    assert sorted(s) == list(range(256))
    return np.array(s, dtype=np.uint8)


S_ALJABR = _sbox_aljabr()
S_257 = np.array([pow(x + 1, 255, 257) - 1 for x in range(256)], dtype=np.uint8)  # só para ataques

getcontext().prec = 60
_PHI = int(((Decimal(5).sqrt() - 1) / 2) * (1 << 128))  # parte fracionária do número de ouro


def _gold(n):
    f0, f1 = 1, 1
    for _ in range(n):
        f0, f1 = f1, f0 + f1
    return np.frombuffer(((f0 * _PHI) % (1 << 128)).to_bytes(16, "big"), dtype=np.uint8)


STARS = (3, 5, 7, 9, 11, 13)
U32 = np.uint32


def _r32(x, r):
    return (x << U32(r)) | (x >> U32(32 - r))


class Azulejo:
    def __init__(self, key: bytes, rounds=ROUNDS, sbox=S_ALJABR, word=None, consts=True):
        assert len(key) == 32
        self.sbox = sbox
        self.inv = np.zeros(256, dtype=np.uint8)
        self.inv[sbox] = np.arange(256, dtype=np.uint8)
        self.word = word or fibonacci_word(rounds)
        k = np.frombuffer(key, dtype=np.uint8)
        K = [k[:16].copy(), k[16:].copy()]
        for n in range(2, len(self.word) + 1):  # Ibn Duraihim (K_0..K_R: R+1 chaves)
            v = sbox[np.roll(K[-1], 1)] ^ K[-2]
            if consts:
                v = v ^ _gold(n)
            K.append(v)
        self.rk = K
        self.perm, self.iperm = [], []
        for r, t in enumerate(self.word):
            if t == "A":
                kk, tt = STARS[int(K[r][0]) % 6], int(K[r][1]) % 16
                p = np.array([(kk * i + tt) % 16 for i in range(16)])
                self.perm.append(p)
                ip = np.empty(16, dtype=int)
                ip[p] = np.arange(16)
                self.iperm.append(ip)
            else:
                self.perm.append(None)
                self.iperm.append(None)

    @staticmethod
    def _laco(x):
        w = np.ascontiguousarray(x).view("<u4")
        a, b, c, d = (w[:, i].copy() for i in range(4))
        a = a + b; d = _r32(d ^ a, 16)
        c = c + d; b = _r32(b ^ c, 12)
        a = a + b; d = _r32(d ^ a, 8)
        c = c + d; b = _r32(b ^ c, 7)
        return np.stack([a, b, c, d], axis=1).astype("<u4").view(np.uint8)

    @staticmethod
    def _laco_inv(x):
        w = np.ascontiguousarray(x).view("<u4")
        a, b, c, d = (w[:, i].copy() for i in range(4))
        b = _r32(b, 25) ^ c; c = c - d
        d = _r32(d, 24) ^ a; a = a - b
        b = _r32(b, 20) ^ c; c = c - d
        d = _r32(d, 16) ^ a; a = a - b
        return np.stack([a, b, c, d], axis=1).astype("<u4").view(np.uint8)

    def encrypt(self, x):
        """x: (B, 16) uint8."""
        x = np.ascontiguousarray(x, dtype=np.uint8).copy()
        with np.errstate(over="ignore"):
            for r, t in enumerate(self.word):
                x ^= self.rk[r]
                if t == "A":
                    x = self.sbox[x][:, self.perm[r]]
                else:
                    x = self._laco(x)
            x ^= self.rk[len(self.word)]
        return x

    def decrypt(self, x):
        x = np.ascontiguousarray(x, dtype=np.uint8).copy()
        with np.errstate(over="ignore"):
            x ^= self.rk[len(self.word)]
            for r in reversed(range(len(self.word))):
                if self.word[r] == "A":
                    x = self.inv[x[:, self.iperm[r]]]
                else:
                    x = self._laco_inv(np.ascontiguousarray(x))
                x ^= self.rk[r]
        return x


def _ctr(c, nonce, n):
    blk = np.zeros((n, 16), dtype=np.uint8)
    blk[:, :8] = np.frombuffer(nonce[:8].ljust(8, b"\0"), dtype=np.uint8)
    blk[:, 8:] = np.arange(n, dtype=">u8").view(np.uint8).reshape(n, 8)
    return c.encrypt(blk).tobytes()


def encrypt(key, nonce, msg: bytes):
    ks = _ctr(Azulejo(key), nonce, (len(msg) + 15) // 16)
    return bytes(x ^ y for x, y in zip(msg, ks))


decrypt = encrypt


def fluxo(key, nbytes, rounds=ROUNDS, nonce=b"\0" * 8, **kw):
    return _ctr(Azulejo(key, rounds, **kw), nonce, nbytes // 16 + 1)[:nbytes]


if __name__ == "__main__":
    import os
    k = os.urandom(32)
    c = Azulejo(k)
    x = np.frombuffer(os.urandom(16 * 1000), dtype=np.uint8).reshape(1000, 16)
    assert np.array_equal(c.decrypt(c.encrypt(x)), x)
    n = os.urandom(8)
    m = "Al-Kindi, Bagdade, séc. IX.".encode()
    assert decrypt(k, n, encrypt(k, n, m)) == m
    assert all(S_257[v ^ 0xFF] == S_257[v] ^ 0xFF for v in range(256))
    print("ida e volta ok;", c.word, "A=%d B=%d" % (c.word.count("A"), c.word.count("B")))
