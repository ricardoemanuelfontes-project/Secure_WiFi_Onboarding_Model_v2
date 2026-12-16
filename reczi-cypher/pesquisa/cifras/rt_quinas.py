"""
Red team às Quinas: o que não cabe em rt_voltas / rt_reforco / rt_chaves.
  1. Bateria (1 MB), avalanche de chave e de nonce, tamanho, velocidade.
  2. Falsificação (8 formas, incluindo cortar 1 byte, já que o último bloco pode ser parcial).
  3. Nonce repetido.
  4. Ataque rotacional (próprio das cifras ARX): pares (x, x rodado 1 bit em cada palavra) saem
     rodados? As constantes de ouro devem impedir; sem elas, deve passar.
  5. Dados associados trocados, e mensagens de tamanhos vizinhos (fecho e domínio do último bloco).
"""
import base64, os, random, time
import numpy as np
import quinas
from comum import bateria, imprime, avalanche

R = random.Random(5)
rng = np.random.default_rng(5)
k = os.urandom(32)

print("== 1. bateria, avalanche, tamanho ==")
t = time.time(); d = quinas.fluxo(k, 1 << 20); dt = time.time() - t
imprime(f"Quinas ({1 / dt:.2f} MB/s neste protótipo)", bateria(d))
a = avalanche(lambda kk: quinas.encrypt(kk, b"\0" * 16, bytes(64)), 64, 300)
b = avalanche(lambda nn: quinas.encrypt(k, nn, bytes(64)), 64, 300, keylen=16)
print(f"   avalanche: chave {a[0]:.4f} (mín {a[1]:.3f}, máx {a[2]:.3f})   nonce {b[0]:.4f} (mín {b[1]:.3f}, máx {b[2]:.3f})")
m = "Encontro amanhã às nove, no sítio do costume. Traz a chave nova e não digas a ninguém.".encode()
c = 16 + len(quinas.encrypt(k, os.urandom(16), m))
cn = 16 + len(quinas.encrypt(k, os.urandom(16), quinas.nulos(m)))
print(f"   tamanho, mensagem de {len(m)} bytes: {c} bytes ({len(base64.b64encode(bytes(c)))} em base64);"
      f" com nulos (múltiplo de 32): {cn} bytes ({len(base64.b64encode(bytes(cn)))} em base64)")

print("\n== 2. falsificação ==")
n = os.urandom(16)
msg = os.urandom(91)
ct = quinas.encrypt(k, n, msg, b"ad")


def tenta(c, nn=n, ad=b"ad"):
    try:
        quinas.decrypt(k, nn, c, ad)
        return 1
    except ValueError:
        return 0


def bit(c, de, ate):
    b_ = bytearray(c); b_[R.randrange(de, ate)] ^= 1 << R.randrange(8); return bytes(b_)


T = 3000
casos = {
    "mudar 1 bit do texto cifrado": lambda: bit(ct, 0, len(ct) - 16),
    "mudar 1 bit da etiqueta": lambda: bit(ct, len(ct) - 16, len(ct)),
    "cortar 1 byte do fim do texto": lambda: ct[:-17] + ct[-16:],
    "acrescentar 1 byte": lambda: ct[:-16] + os.urandom(1) + ct[-16:],
    "cortar o último bloco inteiro": lambda: ct[:-16 - 27] + ct[-16:],
    "trocar os dois primeiros blocos": lambda: ct[32:64] + ct[:32] + ct[64:],
    "etiqueta ao acaso": lambda: ct[:-16] + os.urandom(16),
}
for nome, f in casos.items():
    print(f"   {nome:34} aceites {sum(tenta(f()) for _ in range(T))} em {T}")
print(f"   {'outro nonce':34} aceites {sum(tenta(ct, os.urandom(16)) for _ in range(T))} em {T}")
print(f"   {'outros dados associados':34} aceites {sum(tenta(ct, n, os.urandom(2)) for _ in range(T))} em {T}")

print("\n== 3. nonce repetido ==")
iguais, difs = 0, []
for _ in range(300):
    a_ = os.urandom(32) + os.urandom(64)
    b_ = os.urandom(32) + a_[32:]
    ca, cb = quinas.encrypt(k, n, a_), quinas.encrypt(k, n, b_)
    iguais += bytes(x ^ y for x, y in zip(ca[:32], cb[:32])) == bytes(x ^ y for x, y in zip(a_[:32], b_[:32]))
    difs.append(np.unpackbits(np.frombuffer(ca[32:96], np.uint8) ^ np.frombuffer(cb[32:96], np.uint8)).mean())
print(f"   1.º bloco: c ^ c' = p ^ p' em {iguais} de 300;  blocos seguintes (texto igual): {np.mean(difs):.4f} de bits diferentes")

print("\n== 4. ataque rotacional (pares rodados 1 bit em cada palavra) ==")


def rot_np(x, r):
    return (x << np.uint32(r)) | (x >> np.uint32(32 - r))


for consts in (False, True):
    linha = []
    for r in [1, 2, 3, 4, 6, 8, 21]:
        T2 = 1 << 14
        S = rng.integers(0, 2**32, (24, T2), dtype=np.uint64).astype(np.uint32)
        S2 = rot_np(S, 1)
        quinas.permute(S, r, consts); quinas.permute(S2, r, consts)
        ok = np.all(rot_np(S, 1) == S2, axis=0).mean()
        bits = np.unpackbits((rot_np(S, 1) ^ S2).astype(">u4").view(np.uint8).reshape(T2, -1), axis=1)
        z = np.abs((bits.sum(0) - T2 / 2) / np.sqrt(T2 / 4)).max()
        linha.append(f"{r}v: {ok:.3f}/|z| {z:.0f}")
    print(f"   {'sem' if not consts else 'com'} constantes: " + "   ".join(linha))
print("   (fração de pares que continuam exatamente rodados / pior desvio por bit; o acaso dá 0,000 e |z| < 6)")
