"""
Red team, parte 1: a bateria comum às cinco cifras.
  1. Bateria estatística sobre 1 MB de saída (texto a zeros).
  2. Avalanche: mudar 1 bit da chave ou do nonce muda metade dos bits de saída?
  3. Tamanho: quanto cresce uma mensagem curta, em bytes e em carateres a enviar.
  4. Velocidade (do protótipo em Python: só serve para comparar ordens de grandeza).
"""
import base64, os, sys, time
import numpy as np
from comum import bateria, imprime, avalanche
import charola, tordesilhas, grande_cifra, azulejo, peregrinacao, babel4

MB = 1 << 20
k = bytes(range(32))
CIFRAS = {
    "Charola": lambda kk, n=b"\0" * 16: charola.fluxo(kk, MB, lanes=256, nonce_seed=int.from_bytes(n[:4], "big")),
    "Tordesilhas": lambda kk, n=b"\0" * 8: tordesilhas.fluxo(kk, MB, nonce=n),
    "Grande Cifra": lambda kk, n=b"\0" * 16: grande_cifra.fluxo(kk, MB, nonce=n),
    "Azulejo": lambda kk, n=b"\0" * 8: azulejo.fluxo(kk, MB, nonce=n),
    "Peregrinação": lambda kk, n=None: peregrinacao.fluxo(kk, MB),
}

print("== 1. bateria estatística (1 MB cada; |z| < 4 é normal, >= 6 é falha) ==")
pior = {}
for nome, f in CIFRAS.items():
    t = time.time()
    d = f(k)
    dt = time.time() - t
    pior[nome] = imprime(f"{nome}  ({1 / dt:.2f} MB/s neste protótipo)", bateria(d))

print("\n== 2. avalanche (fração de bits de saída que muda com 1 bit; ideal 0,5) ==")


def curto(f, n=64):
    return lambda kk: f(kk)[:n]


aval = {}
for nome, mod, nlen in [("Charola", charola, 16), ("Tordesilhas", tordesilhas, 8), ("Azulejo", azulejo, 8)]:
    fk = lambda kk, mod=mod, nlen=nlen: mod.encrypt(kk, b"\0" * nlen, bytes(64))
    fn = lambda nn, mod=mod: mod.encrypt(k, nn, bytes(64))
    a, b = avalanche(fk, 64, 200), avalanche(fn, 64, 200, keylen=nlen)
    aval[nome] = (a, b)
    print(f"   {nome:14} chave {a[0]:.4f} (mín {a[1]:.3f}, máx {a[2]:.3f})   nonce {b[0]:.4f} (mín {b[1]:.3f}, máx {b[2]:.3f})")
fk = lambda kk: bytes(grande_cifra.fluxo_codigos(kk, 32))  # cadeia: códigos < 10000, comparar como números
def gc_aval(keyflip, trials=200):
    rng = np.random.default_rng(1); difs = []
    for _ in range(trials):
        kk = bytearray(rng.integers(0, 256, 32, dtype=np.uint8).tobytes()); nn = bytearray(rng.integers(0, 256, 16, dtype=np.uint8).tobytes())
        a = grande_cifra.fluxo_codigos(bytes(kk), 32, bytes(nn))
        tgt = kk if keyflip else nn
        b_ = rng.integers(len(tgt) * 8); tgt[b_ // 8] ^= 1 << (b_ % 8)
        b = grande_cifra.fluxo_codigos(bytes(kk), 32, bytes(nn))
        difs.append(np.mean([x != y for x, y in zip(a, b)]))
    return np.mean(difs), np.min(difs)
a, b = gc_aval(True), gc_aval(False)
print(f"   {'Grande Cifra':14} códigos diferentes: chave {a[0]:.4f} (mín {a[1]:.3f})   nonce {b[0]:.4f} (mín {b[1]:.3f})   (ideal 0,9999)")
fixo = lambda n: bytes(n)  # Peregrinação: mesmo acaso, só muda a chave
def pg(kk):
    g = babel4.encrypt(kk, bytes(48), rand=fixo)
    acc = 0
    for x in g: acc = (acc << 11) | x
    return acc.to_bytes((11 * len(g) + 7) // 8, "big")
a = avalanche(pg, 64, 200)
print(f"   {'Peregrinação':14} chave {a[0]:.4f} (mín {a[1]:.3f}, máx {a[2]:.3f})   (sem nonce: a semente ao acaso faz esse papel)")

print("\n== 3. tamanho: mensagem de", end=" ")
m = "Encontro amanhã às nove, no sítio do costume. Traz a chave nova e não digas a ninguém."
mb = m.encode()
print(f"{len(m)} carateres ({len(mb)} bytes) ==")
linhas = []
c = charola.encrypt(k, b"\1" * 16, mb); bc = 16 + len(c)
linhas.append(("Charola", bc, len(base64.b64encode(b"\0" * bc)), "nonce 16 + blocos de 32 + etiqueta 16 (base64)"))
c = tordesilhas.encrypt(k, b"\1" * 8, mb); bt = 8 + len(c)
linhas.append(("Tordesilhas", bt, len(base64.b64encode(b"\0" * bt)), "nonce 8, sem etiqueta (base64)"))
c = azulejo.encrypt(k, b"\1" * 8, mb); ba = 8 + len(c)
linhas.append(("Azulejo", ba, len(base64.b64encode(b"\0" * ba)), "nonce 8, sem etiqueta (base64)"))
tam = [len(grande_cifra.encrypt(k, b"\1" * 16, m)) for _ in range(50)]
dg = 39 + int(np.mean(tam))
linhas.append(("Grande Cifra", dg, dg, f"algarismos: nonce 39 + 4 por código (média de 50; de {min(tam)} a {max(tam)})"))
g = peregrinacao.encrypt(k, None, mb)
linhas.append(("Peregrinação", len(g.encode()), len(g), "1 glifo por byte + 8 (UTF-8: 2 a 3 bytes por glifo)"))
print(f"   {'cifra':14} {'bytes':>6} {'carateres':>10}   como")
for nome, by, ch, como in linhas:
    print(f"   {nome:14} {by:6d} {ch:10d}   {como}")
