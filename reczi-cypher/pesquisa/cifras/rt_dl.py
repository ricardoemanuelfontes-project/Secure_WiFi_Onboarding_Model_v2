"""
Ponto 11 do IDEIAS.md: diferencial-linear com muitos mais pares.

O distinguidor "D" de rt_voltas.py olhava para 16 bits de entrada e 2^14 pares por bit: só via
desvios maiores do que uns 2^-5. Os ataques ao ChaCha (Aumasson e outros, 2008; os de 2016 a 2024)
medem desvios de 2^-10 e menos, com 2^30 pares e mais. Aqui: os 128 bits do nonce, um de cada vez,
2^20 pares por bit (ou mais), e os 256 bits da porta. Com 128 x 256 testes, o alarme é |z| >= 5
(cerca de 0,02 alarmes falsos esperados no total).

Uso: python3 rt_dl.py <voltas> [log2_pares] [entrada] [pares|estado]
  entrada: "bits" (os 128 bits, um de cada vez, por omissão) ou uma diferença em hexadecimal de
  32 dígitos (as quatro palavras do nonce), por exemplo a que o rt_trilhos.py encontra. Com 96
  dígitos, as primeiras oito palavras são uma diferença na chave (chave relacionada).
  pares:  também todas as combinações de dois bits da porta (máscaras lineares de 2 bits).
  estado: os 768 bits do estado inteiro (o atacante não os vê; serve para ver quanto sinal chega
          ao meio de um ataque mais comprido).
"""
import sys, time
import numpy as np
import quinas as Q

U = np.uint32


def porta(chaves, nonces, voltas):
    """O 1.º bloco do fluxo da Quinas com `voltas` voltas. chaves (8, B), nonces (4, B)."""
    B = nonces.shape[1]
    S = np.empty((24, B), dtype=U)
    S[:] = Q.INICIO[:, None]
    S[0:8] = chaves
    S[8:12] = nonces
    Q.permute(S, voltas)
    return S[0:8]


def bits(W):
    """(8, B) uint32 -> (B, 256) uint8, bit 0 = bit mais alto da palavra 0."""
    return np.unpackbits(np.ascontiguousarray(W.T).astype(">u4").view(np.uint8), axis=1)


def separar(delta):
    """Diferença no nonce (4 palavras) ou na chave e no nonce (12 palavras)."""
    if len(delta) == 12:
        return delta[:8, None], delta[8:, None]
    return np.zeros((8, 1), dtype=U), delta[:, None]


def ler(dh):
    return np.array([int(dh[i:i + 8], 16) for i in range(0, len(dh), 8)], dtype=U)


def contar(voltas, delta, n, rng):
    """Conta, para cada um dos 256 bits da porta, quantas vezes a diferença deu 1."""
    dk, dn = separar(delta)
    soma = np.zeros(256, dtype=np.int64)
    feitos = 0
    while feitos < n:
        B = min(1 << 16, n - feitos)
        k = rng.integers(0, 1 << 32, size=(8, 1), dtype=U).repeat(B, axis=1)  # uma chave por lote
        x = rng.integers(0, 1 << 32, size=(4, B), dtype=U)
        d = porta(k, x, voltas) ^ porta(k ^ dk, x ^ dn, voltas)
        soma += bits(d).sum(axis=0, dtype=np.int64)
        feitos += B
    return soma


def estado(chaves, nonces, voltas):
    B = nonces.shape[1]
    S = np.empty((24, B), dtype=U)
    S[:] = Q.INICIO[:, None]
    S[0:8] = chaves
    S[8:12] = nonces
    Q.permute(S, voltas)
    return S


def pares(voltas, delta, n, rng, todo=False):
    """Correlação de cada bit e de cada par de bits da diferença (porta, ou o estado todo)."""
    nb = 768 if todo else 256
    dk, dn = separar(delta)
    G = np.zeros((nb, nb), dtype=np.float64)
    um = np.zeros(nb, dtype=np.float64)
    feitos = 0
    while feitos < n:
        B = min(1 << 16, n - feitos)
        k = rng.integers(0, 1 << 32, size=(8, 1), dtype=U).repeat(B, axis=1)
        x = rng.integers(0, 1 << 32, size=(4, B), dtype=U)
        f = estado if todo else porta
        d = f(k, x, voltas) ^ f(k ^ dk, x ^ dn, voltas)
        sg = 1.0 - 2.0 * bits(d).astype(np.float32)
        um += sg.sum(axis=0)
        if not todo:
            G += sg.T @ sg
        feitos += B
    return um / n, G / n


def main_pares():
    voltas, n, dh, modo = int(sys.argv[1]), 1 << int(sys.argv[2]), sys.argv[3], sys.argv[4]
    delta = ler(dh)
    rng = np.random.default_rng(7 + voltas)
    t0 = time.time()
    um, G = pares(voltas, delta, n, rng, todo=(modo == "estado"))
    z1 = um * np.sqrt(n)
    print(f"{voltas} voltas, delta {dh}, 2^{int(np.log2(n))} pares, {time.time() - t0:.0f} s", flush=True)
    nomes = (lambda i: f"palavra {i // 32} bit {31 - i % 32}")
    ordem = np.argsort(-np.abs(z1))
    print(f"  bits sozinhos ({len(um)} testes): pior |z| = {abs(z1[ordem[0]]):.1f}; "
          f"com |z| >= 5: {int((np.abs(z1) >= 5).sum())}", flush=True)
    for i in ordem[:6]:
        if abs(z1[i]) >= 5:
            print(f"    {nomes(i)}: correlação {um[i]:+.5f} (2^{np.log2(abs(um[i])):.1f})", flush=True)
    if modo == "pares":
        iu = np.triu_indices(256, 1)
        z2 = G[iu] * np.sqrt(n)
        j = int(np.argmax(np.abs(z2)))
        print(f"  pares de bits ({len(z2)} testes, alarme |z| >= 5,5): pior |z| = {abs(z2[j]):.1f} "
              f"({nomes(iu[0][j])} com {nomes(iu[1][j])}); alarmes: {int((np.abs(z2) >= 5.5).sum())}", flush=True)


def main():
    if len(sys.argv) > 4:
        return main_pares()
    voltas = int(sys.argv[1])
    n = 1 << (int(sys.argv[2]) if len(sys.argv) > 2 else 20)
    entrada = sys.argv[3] if len(sys.argv) > 3 else "bits"
    rng = np.random.default_rng(2026 + voltas)
    if entrada == "bits":
        deltas = []
        for b in range(128):
            d = np.zeros(4, dtype=U)
            d[b // 32] = U(1) << U(31 - b % 32)
            deltas.append((f"bit {b}", d))
    else:
        deltas = [(entrada, ler(entrada))]
    t0 = time.time()
    pior = (0.0, None, None)
    alarmes = []
    for nome, d in deltas:
        z = (contar(voltas, d, n, rng) - n / 2) / (np.sqrt(n) / 2)
        i = int(np.argmax(np.abs(z)))
        if abs(z[i]) > abs(pior[0]):
            pior = (float(z[i]), nome, i)
        if abs(z[i]) >= 5:
            alarmes.append((nome, i, float(z[i]), float(z[i]) / np.sqrt(n)))
    testes = len(deltas) * 256
    print(f"{voltas} voltas, 2^{int(np.log2(n))} pares por entrada, {testes} testes, "
          f"{time.time() - t0:.0f} s", flush=True)
    print(f"  pior |z| = {abs(pior[0]):.2f} ({pior[1]}, bit {pior[2]} da porta)", flush=True)
    if alarmes:
        print(f"  ALARMES (|z| >= 5): {len(alarmes)}; os maiores:", flush=True)
        for nome, i, z, eps in sorted(alarmes, key=lambda a: -abs(a[2]))[:8]:
            print(f"    {nome} -> bit {i} da porta: z = {z:.1f}, desvio = {eps:+.5f} (2^{np.log2(abs(eps)):.1f})", flush=True)
    else:
        print("  nenhum alarme", flush=True)


if __name__ == "__main__":
    main()
