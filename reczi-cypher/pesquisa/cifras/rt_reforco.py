"""
Red team, parte 2b: reforço nas voltas onde os distinguidores simples deixaram de ver estrutura.
Um atacante a sério não fica pelos 16 bits de entrada: experimenta todos.
  D128: os 128 bits de entrada, um de cada vez, 2^16 pares cada.
  DB:   diferença de um byte inteiro (0xff) em cada uma das 16 posições, 2^16 pares.
  C18:  cubos de 18 bits (2^18 entradas) em 20 contextos, 4 posições de cubo (com 8 contextos o
        acaso já dava 1 a 2 bits "constantes" por cubo: falso alarme apanhado na 1.ª corrida).
Na Tordesilhas, D128 é também o ATAQUE DA LINHA: um bit que cai do lado "alvo" da linha passa a
volta de graça, e se a linha seguinte também o deixar do lado alvo, passa duas.
"""
import sys
import numpy as np
from rt_voltas import CIFRAS, flip

rng = np.random.default_rng(7)


def d_todos(E, r, T=1 << 16):
    f = E(rng.bytes(32), r)
    x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
    base = f(x)
    pior, onde = 0, None
    for b in range(128):
        d = np.unpackbits(base ^ f(flip(x, b)), axis=1)
        z = np.abs((d.sum(0) - T / 2) / np.sqrt(T / 4)).max()
        if z > pior:
            pior, onde = z, "bit %d" % b
    for j in range(16):
        y = x.copy(); y[:, j] ^= 0xFF
        d = np.unpackbits(base ^ f(y), axis=1)
        z = np.abs((d.sum(0) - T / 2) / np.sqrt(T / 4)).max()
        if z > pior:
            pior, onde = z, "byte %d (0xff)" % j
    return pior, onde


def cubo18(E, r, M=20):
    pos = {"bits 0-17": list(range(18)), "bits 110-127": list(range(110, 128)),
           "bits 55-72": list(range(55, 73)), "espalhados": list(range(0, 126, 7))[:18]}
    out = {}
    for nome, bits in pos.items():
        somas = []
        for _ in range(M):
            f = E(rng.bytes(32), r)
            base = rng.integers(0, 256, 16, dtype=np.uint8)
            for b in bits:
                base[b // 8] &= ~np.uint8(0x80 >> (b % 8))
            idx = np.arange(1 << len(bits))
            s = None
            for part in np.array_split(idx, 16):
                x = np.repeat(base[None], len(part), axis=0)
                for j, b in enumerate(bits):
                    on = ((part >> j) & 1).astype(bool)
                    x[on, b // 8] |= np.uint8(0x80 >> (b % 8))
                y = np.bitwise_xor.reduce(f(x), axis=0)
                s = y if s is None else s ^ y
            somas.append(np.unpackbits(s))
        somas = np.array(somas)
        out[nome] = int(np.sum(somas.min(0) == somas.max(0)))
    return out


if __name__ == "__main__":
    nome = sys.argv[1]
    E, full = CIFRAS[nome]
    for r in map(int, sys.argv[2:]):
        d, onde = d_todos(E, r)
        c = cubo18(E, r)
        print(f"{nome} {r} voltas: D128+DB pior |z| = {d:.1f} ({onde}); cubos de 18 bits, bits constantes: {c}"
              f"  {'QUEBRADA' if d >= 6 or any(c.values()) else ''}", flush=True)
