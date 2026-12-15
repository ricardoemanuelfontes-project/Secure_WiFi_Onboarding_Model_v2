"""
Red team, parte 2c: chaves fracas. Na Charola, a rotação do anel e a rota do octógono saem da
chave (o "sigilo"): há chaves em que a difusão é mais lenta? (ATAQUE DO SIGILO)
Mede o diferencial simples (16 bits de entrada, 2^13 pares) em muitas chaves, por número de voltas.
"""
import sys
import numpy as np
from rt_voltas import CIFRAS, flip, BITS_ENTRADA

rng = np.random.default_rng(99)


def d_chave(E, key, r, T=1 << 13):
    f = E(key, r)
    x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
    base = f(x)
    return max(np.abs((np.unpackbits(base ^ f(flip(x, b)), axis=1).sum(0) - T / 2) / np.sqrt(T / 4)).max()
               for b in BITS_ENTRADA)


nome = sys.argv[1]
E, _ = CIFRAS[nome]
for r in map(int, sys.argv[2:]):
    zs = []
    keys = [rng.bytes(32) for _ in range(40)]
    for k in keys:
        zs.append(d_chave(E, k, r))
    zs = np.array(zs)
    print(f"{nome} {r} voltas, 40 chaves: |z| mediana {np.median(zs):.1f}, máx {zs.max():.1f}, "
          f"chaves com |z| >= 6: {int(np.sum(zs >= 6))}", flush=True)
    if nome == "Charola" and np.any(zs >= 6):
        import charola
        for k, z in zip(keys, zs):
            if z >= 6:
                c = charola.Charola(k, r)
                print(f"   fraca (|z| {z:.1f}): rodas {c.walk}, rotas {c.route}")
        print("   fortes (amostra):")
        for k, z in list(zip(keys, zs))[:40]:
            if z < 4.5:
                c = charola.Charola(k, r)
                print(f"   |z| {z:.1f}: rodas {c.walk}")
