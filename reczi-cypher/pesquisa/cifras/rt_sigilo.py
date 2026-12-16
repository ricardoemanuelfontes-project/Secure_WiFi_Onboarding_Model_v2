"""
Ataque do Sigilo: o que torna uma chave da Charola fraca a 3 voltas? Mede o diferencial em 300
chaves e compara com as rodas (rotação do anel) e as rotas (permutação do octógono) de cada uma.
"""
import numpy as np
import charola
from rt_voltas import E_charola, flip, BITS_ENTRADA

rng = np.random.default_rng(123)
T = 1 << 12
linhas = []
for _ in range(300):
    k = rng.bytes(32)
    f = E_charola(k, 3)
    x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
    base = f(x)
    z = max(np.abs((np.unpackbits(base ^ f(flip(x, b)), axis=1).sum(0) - T / 2) / np.sqrt(T / 4)).max()
            for b in BITS_ENTRADA)
    c = charola.Charola(k, 3)
    novos = [sum(p[i] < i for i in range(8)) for p in c.route]  # referências a valores já atualizados
    linhas.append((z, c.walk, novos))
zs = np.array([l[0] for l in linhas])
fraca = zs >= 6
print(f"300 chaves, 3 voltas (2^12 pares): fracas {fraca.sum()} ({100 * fraca.mean():.0f}%)")
for r in range(3):
    print(f" roda da volta {r}:")
    for w in range(1, 16, 2):
        sel = np.array([l[1][r] == w for l in linhas])
        if sel.sum():
            print(f"   roda {w:2d}: {sel.sum():3d} chaves, fracas {100 * fraca[sel].mean():5.1f}%")
for r in range(3):
    print(f" rota da volta {r}: referências a valores já mexidos (p[i] < i)")
    for n in range(0, 8):
        sel = np.array([l[2][r] == n for l in linhas])
        if sel.sum() >= 5:
            print(f"   {n}: {sel.sum():3d} chaves, fracas {100 * fraca[sel].mean():5.1f}%")
