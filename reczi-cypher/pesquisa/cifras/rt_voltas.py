"""
Red team, parte 2: voltas reduzidas. Para cada cifra por voltas (Charola, Tordesilhas, Azulejo),
quantas voltas cai cada distinguidor? A margem de segurança é voltas totais / voltas quebradas.

Distinguidores (modelo: o atacante escolhe as entradas, nonce ou bloco, e vê as saídas):
  D  diferencial: muda 1 bit da entrada; algum bit da diferença de saída tem desvio?
     (2^14 pares por bit de entrada, 16 bits de entrada; falha se |z| >= 6)
  DK diferencial de chave relacionada: o mesmo, mudando 1 bit da chave.
  C  cubo (cube tester, Dinur e Shamir): soma XOR da saída sobre todas as 2^k combinações de k bits
     da entrada; se algum bit dá sempre o mesmo em 16 chaves e contextos diferentes, há estrutura.
     Inclui o ataque integral (Square) quando o cubo é um byte inteiro.
  B  a bateria estatística sobre 256 KB em modo contador.
"""
import os, sys
import numpy as np
import charola, tordesilhas, azulejo
from comum import bateria

rng = np.random.default_rng(2026)


def E_charola(key, rounds):
    c = charola.Charola(key, rounds)

    def f(x):  # x: (T, 16) uint8 = nonce; saída: primeiro bloco do fluxo (32 bytes)
        n = np.ascontiguousarray(x).view(">u4").astype(np.uint32).T.copy()
        out, _ = c.encrypt_many(n, np.zeros((1, 8, x.shape[0]), dtype=np.uint32))
        return np.ascontiguousarray(out[0].T).astype(">u4").view(np.uint8)
    return f


def E_quinas(key, rounds, consts=True):
    import quinas
    q = quinas.Quinas(key, rounds, consts)

    def f(x):  # x: (T, 16) uint8 = nonce; saída: o 1.º bloco do fluxo (32 bytes)
        n = np.ascontiguousarray(x).view(">u4").astype(np.uint32).T.copy()
        return np.ascontiguousarray(q.keystream_first(n).T).astype(">u4").view(np.uint8)
    return f


def E_tord(key, rounds):
    c = tordesilhas.Tordesilhas(key, rounds)

    def f(x):
        v = np.ascontiguousarray(x).view(">u8").astype(np.uint64)
        h, l = c.encrypt(v[:, 0].copy(), v[:, 1].copy())
        return np.stack([h, l], axis=1).astype(">u8").view(np.uint8)
    return f


def E_azul(key, rounds):
    c = azulejo.Azulejo(key, rounds)
    return c.encrypt


CIFRAS = {"Charola": (E_charola, charola.ROUNDS), "Tordesilhas": (E_tord, tordesilhas.ROUNDS),
          "Azulejo": (E_azul, azulejo.ROUNDS), "Quinas": (E_quinas, 21)}
BITS_ENTRADA = [0, 7, 8, 15, 31, 32, 45, 63, 64, 77, 95, 96, 100, 111, 120, 127]


def flip(x, b):
    y = x.copy()
    y[:, b // 8] ^= np.uint8(0x80 >> (b % 8))
    return y


def diferencial(E, rounds, T=1 << 14):
    key = rng.bytes(32)
    f = E(key, rounds)
    x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
    base = f(x)
    pior = 0
    for b in BITS_ENTRADA:
        d = np.unpackbits(base ^ f(flip(x, b)), axis=1)
        z = (d.sum(0) - T / 2) / np.sqrt(T / 4)
        pior = max(pior, np.abs(z).max())
    return pior


def diferencial_chave(E, rounds, T=1 << 14, nchaves=16):
    x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
    pior = 0
    for b in rng.choice(256, nchaves, replace=False):
        k = bytearray(rng.bytes(32))
        a = E(bytes(k), rounds)(x)
        k[b // 8] ^= 0x80 >> (b % 8)
        d = np.unpackbits(a ^ E(bytes(k), rounds)(x), axis=1)
        z = (d.sum(0) - T / 2) / np.sqrt(T / 4)
        pior = max(pior, np.abs(z).max())
    return pior


CUBOS = {"byte 0 (integral)": list(range(0, 8)), "byte 15 (integral)": list(range(120, 128)),
         "12 bits espalhados": [0, 9, 18, 27, 36, 45, 54, 63, 72, 81, 90, 99],
         "16 bits de cima": list(range(0, 16)), "16 bits de baixo": list(range(112, 128))}


def cubo(E, rounds, M=16):
    resultados = {}
    for nome, bits in CUBOS.items():
        k = len(bits)
        somas = []
        for _ in range(M):
            f = E(rng.bytes(32), rounds)
            base = rng.integers(0, 256, 16, dtype=np.uint8)
            for b in bits:
                base[b // 8] &= ~np.uint8(0x80 >> (b % 8))
            x = np.repeat(base[None], 1 << k, axis=0)
            idx = np.arange(1 << k)
            for j, b in enumerate(bits):
                on = ((idx >> j) & 1).astype(bool)
                x[on, b // 8] |= np.uint8(0x80 >> (b % 8))
            y = f(x)
            s = np.bitwise_xor.reduce(y, axis=0)
            somas.append(np.unpackbits(s))
        somas = np.array(somas)
        const = np.sum((somas.min(0) == somas.max(0)))
        resultados[nome] = int(const)
    return resultados


def bat(E, rounds):
    f = E(rng.bytes(32), rounds)
    n = (256 << 10) // 16
    x = np.zeros((n, 16), dtype=np.uint8)
    x[:, 8:] = np.arange(n, dtype=">u8").view(np.uint8).reshape(n, 8)
    d = f(x).tobytes()
    r = bateria(d)
    return max(abs(v) for k, v in r.items() if k != "compressão zlib")


if __name__ == "__main__":
    so = sys.argv[1:] or list(CIFRAS)
    for nome in so:
        E, full = CIFRAS[nome]
        print(f"== {nome} ({full} voltas) ==", flush=True)
        print("   voltas   D (|z|)   DK (|z|)   B (|z|)   C (bits constantes por cubo)")
        seguidas = 0
        for r in list(range(1, full + 1)):
            d, dk, b = diferencial(E, r), diferencial_chave(E, r), bat(E, r)
            c = cubo(E, r)
            quebrada = d >= 6 or dk >= 6 or b >= 6 or any(v > 0 for v in c.values())
            print(f"   {r:5d}   {d:8.1f}   {dk:8.1f}   {b:7.1f}   {' '.join(str(v) for v in c.values())}"
                  f"   {'QUEBRADA' if quebrada else ''}", flush=True)
            seguidas = 0 if quebrada else seguidas + 1
            if seguidas >= 2 and r < full:
                r = full
                d, dk, b = diferencial(E, r), diferencial_chave(E, r), bat(E, r)
                c = cubo(E, r)
                print(f"   {r:5d}   {d:8.1f}   {dk:8.1f}   {b:7.1f}   {' '.join(str(v) for v in c.values())}"
                      "   (completa)", flush=True)
                break
