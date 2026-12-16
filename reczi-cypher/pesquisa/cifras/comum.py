"""
Base comum às cinco cifras: preparação de chaves e a bateria de testes estatísticos.

A preparação das chaves (expandir 32 bytes em tabelas, rotações, etc.) usa HMAC-SHA256 em modo
contador, para que os ataques meçam a INVENÇÃO de cada cifra e não um gerador de chaves fraco.
"""
import hmac, hashlib, math, zlib
import numpy as np


class Drbg:
    def __init__(self, key, label):
        self.key, self.label, self.c, self.buf = key, label if isinstance(label, bytes) else label.encode(), 0, b""

    def bytes(self, n):
        while len(self.buf) < n:
            self.buf += hmac.new(self.key, self.label + self.c.to_bytes(8, "big"), hashlib.sha256).digest()
            self.c += 1
        out, self.buf = self.buf[:n], self.buf[n:]
        return out

    def below(self, bound):
        lim = (1 << 32) - (1 << 32) % bound
        while True:
            v = int.from_bytes(self.bytes(4), "big")
            if v < lim:
                return v % bound

    def word(self):
        return int.from_bytes(self.bytes(4), "big")

    def perm(self, n):
        p = list(range(n))
        for i in range(n - 1, 0, -1):
            j = self.below(i + 1)
            p[i], p[j] = p[j], p[i]
        return p


M32 = 0xFFFFFFFF


def rotl(x, r):
    r &= 31
    return ((x << r) | (x >> (32 - r))) & M32 if r else x


def rotl_np(x, r):
    r &= 31
    return (x << np.uint32(r)) | (x >> np.uint32(32 - r)) if r else x


# ------------------------------------------------------------------ bateria estatística
def _z_chi2(x, dof):
    return (x - dof) / math.sqrt(2 * dof)


def bateria(data: bytes):
    """
    Testes clássicos (subconjunto do NIST SP 800-22 e outros) sobre uma sequência de bytes.
    Devolve {teste: z}; |z| > 5 é desvio real. (Para os p-valores do NIST, z ~ normal padrão.)
    """
    a = np.frombuffer(data, dtype=np.uint8)
    bits = np.unpackbits(a).astype(np.int8)
    n = bits.size
    r = {}
    r["frequência (monobit)"] = (bits.sum() - n / 2) / math.sqrt(n / 4)
    # frequência por blocos de 128 bits
    m = 128
    blocks = bits[: n - n % m].reshape(-1, m).mean(axis=1)
    chi = 4 * m * ((blocks - 0.5) ** 2).sum()
    r["frequência por blocos"] = _z_chi2(chi, blocks.size)
    # corridas
    pi = bits.mean()
    runs = 1 + np.count_nonzero(bits[1:] != bits[:-1])
    r["corridas (runs)"] = (runs - 2 * n * pi * (1 - pi)) / (2 * math.sqrt(2 * n) * pi * (1 - pi))
    # bytes
    cnt = np.bincount(a, minlength=256)
    r["bytes (qui-quadrado)"] = _z_chi2(((cnt - a.size / 256) ** 2 / (a.size / 256)).sum(), 255)
    # pares de bytes
    if a.size >= 1 << 20:
        pairs = a[: a.size - a.size % 2].reshape(-1, 2).astype(np.int32)
        pc = np.bincount(pairs[:, 0] * 256 + pairs[:, 1], minlength=65536)
        e = pairs.shape[0] / 65536
        r["pares de bytes"] = _z_chi2(((pc - e) ** 2 / e).sum(), 65535)
    # autocorrelação em bits, desfasamentos 1..64 (pior)
    worst = 0
    for d in list(range(1, 33)) + [64, 128, 256, 512]:
        x = np.count_nonzero(bits[d:] != bits[:-d])
        z = (x - (n - d) / 2) / math.sqrt((n - d) / 4)
        worst = max(worst, abs(z))
    # corrigir por múltiplos testes: 36 desfasamentos
    r["autocorrelação (pior de 36)"] = worst - math.sqrt(2 * math.log(36))
    # espectral (FFT), NIST
    k = min(n, 1 << 20)
    s = np.abs(np.fft.rfft(2 * bits[:k] - 1))[: k // 2]
    T = math.sqrt(math.log(1 / 0.05) * k)
    n1 = np.count_nonzero(s < T)
    n0 = 0.95 * k / 2
    r["espectral (FFT)"] = (n1 - n0) / math.sqrt(k * 0.95 * 0.05 / 4)
    # entropia aproximada m=8 (via qui-quadrado de 8 bits sobrepostos)
    w = np.lib.stride_tricks.sliding_window_view(bits[: 1 << 20], 8) @ (1 << np.arange(7, -1, -1))
    c8 = np.bincount(w, minlength=256)
    r["padrões de 8 bits sobrepostos"] = _z_chi2(((c8 - w.size / 256) ** 2 / (w.size / 256)).sum(), 255) / 2.0
    # complexidade linear (Berlekamp-Massey) em blocos de 1000 bits
    Ls = [berlekamp_massey(bits[i * 1000:(i + 1) * 1000]) for i in range(min(40, n // 1000))]
    mean = sum(Ls) / len(Ls)
    # Para sequências ao acaso: média 500 + 2/9, desvio-padrão ~1,03 por bloco (NIST SP 800-22, 2.10).
    r["complexidade linear (média, 1000 bits)"] = (mean - 500.222) / (1.03 / math.sqrt(len(Ls)))
    # compressão
    ratio = len(zlib.compress(data[: 1 << 20], 9)) / min(len(data), 1 << 20)
    r["compressão zlib"] = (1.0 - ratio) * 1000  # aleatório não comprime: ~0 (negativo = cresce)
    return r


def berlekamp_massey(s):
    s = list(int(x) for x in s)
    n = len(s)
    c, b = [1] + [0] * n, [1] + [0] * n
    L, m = 0, -1
    for i in range(n):
        d = s[i]
        for j in range(1, L + 1):
            d ^= c[j] & s[i - j]
        if d:
            t = c[:]
            for j in range(n - i + m):
                if b[j]:
                    c[j + i - m] ^= 1
            if L <= i // 2:
                L, m, b = i + 1 - L, i, t
    return L


def avalanche(f, nbytes=64, trials=200, keylen=32, seed=1):
    """Muda 1 bit da chave (ou do nonce): que fração dos bits de saída muda? Ideal 0,5."""
    rng = np.random.default_rng(seed)
    fr = []
    for _ in range(trials):
        k = bytearray(rng.integers(0, 256, keylen, dtype=np.uint8).tobytes())
        a = np.frombuffer(f(bytes(k))[:nbytes], np.uint8)
        b_ = rng.integers(keylen * 8)
        k[b_ // 8] ^= 1 << (b_ % 8)
        b = np.frombuffer(f(bytes(k))[:nbytes], np.uint8)
        fr.append(np.unpackbits(a ^ b).mean())
    fr = np.array(fr)
    return fr.mean(), fr.min(), fr.max()


def imprime(nome, r):
    print(nome)
    pior = max(abs(v) for k, v in r.items() if k != "compressão zlib")
    for k, v in r.items():
        marca = "  " if abs(v) < 4 else "!!" if abs(v) >= 6 else " ?"
        print(f"   {marca} {k:42} {v:+8.2f}")
    return pior
