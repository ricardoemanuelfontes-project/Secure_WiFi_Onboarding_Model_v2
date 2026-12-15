"""
Ataque do Sigilo, parte 2: o pior caso. Em vez de esperar por uma chave fraca ao acaso, percorre
TODAS as combinações de rodas (rotação do anel) para 4 voltas (8^4 = 4096), com rotas ao acaso,
e mede o diferencial. As 10 piores são medidas outra vez com mais pares, e com 5 voltas
(acrescentando cada uma das 8 rodas possíveis).
"""
import itertools
import numpy as np
import charola
from rt_voltas import flip, BITS_ENTRADA

rng = np.random.default_rng(4)


def mede(walk, T, route_seed):
    c = charola.Charola(bytes(32), len(walk))
    c.walk = list(walk)
    g = np.random.default_rng(route_seed)
    c.route = []
    for _ in walk:
        while True:
            p = list(g.permutation(8))
            if all(p[i] != i for i in range(8)):
                break
        c.route.append(p)
    c.key = np.frombuffer(rng.bytes(32), dtype=">u4").astype(np.uint32)

    def f(x):
        n = np.ascontiguousarray(x).view(">u4").astype(np.uint32).T.copy()
        out, _ = c.encrypt_many(n, np.zeros((1, 8, x.shape[0]), dtype=np.uint32))
        return np.ascontiguousarray(out[0].T).astype(">u4").view(np.uint8)
    x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
    base = f(x)
    return max(np.abs((np.unpackbits(base ^ f(flip(x, b)), axis=1).sum(0) - T / 2) / np.sqrt(T / 4)).max()
               for b in BITS_ENTRADA)


rodas = range(1, 16, 2)
res = []
for w in itertools.product(rodas, repeat=4):
    res.append((mede(w, 1 << 10, hash(w) & 0xFFFF), w))
res.sort(reverse=True)
print("4 voltas, 4096 combinações de rodas (2^10 pares): |z| >= 6 em", sum(z >= 6 for z, _ in res))
print("as 10 piores, medidas outra vez com 2^14 pares e 3 rotas diferentes:")
for z, w in res[:10]:
    zz = [mede(w, 1 << 14, s) for s in range(3)]
    print(f"   rodas {w}: {z:.1f} -> {' '.join(f'{v:.1f}' for v in zz)}", flush=True)
print("5 voltas: as 3 piores de 4 voltas + cada roda possível na 5.ª (2^14 pares):")
for z, w in res[:3]:
    print(f"   {w} + r: " + " ".join(f"{mede(w + (r,), 1 << 14, 0):.1f}" for r in rodas), flush=True)
