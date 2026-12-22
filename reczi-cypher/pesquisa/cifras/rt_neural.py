"""
Ponto 11 do IDEIAS.md: um distinguidor com rede neuronal, ao estilo de Gohr (CRYPTO 2019).

Gohr treinou redes para distinguir pares de saídas do Speck (entradas com uma diferença fixa) de
pares ao acaso, e viu mais voltas do que os métodos clássicos. Desde então é uma das ferramentas
normais contra cifras ARX. Aqui:

  - pares "verdadeiros": a mesma chave, nonces n e n ^ delta, o 1.º bloco do fluxo (256 bits) de
    cada um, com a Quinas reduzida a r voltas;
  - pares "ao acaso": a mesma chave, dois nonces sem relação;
  - a rede (uma MLP de 768 -> 256 -> 128 -> 1, em numpy) vê os dois blocos e o ou-exclusivo deles,
    e diz qual é qual. Chave nova em cada amostra: a rede tem de servir para chaves que não viu.

Medida: a exatidão num conjunto de teste novo (2^18 amostras). Com 50%, a rede não vê nada; o
desvio padrão é 0,1%, por isso o alarme é z >= 5 (50,5% ou mais).

Uso: python3 rt_neural.py <voltas> <delta em hexadecimal, 32 dígitos> [log2_treino] [épocas]
"""
import sys, time
import numpy as np
import quinas as Q

U = np.uint32


def porta(chaves, nonces, voltas):
    B = nonces.shape[1]
    S = np.empty((24, B), dtype=U)
    S[:] = Q.INICIO[:, None]
    S[0:8] = chaves
    S[8:12] = nonces
    Q.permute(S, voltas)
    return S[0:8]


def bits(W):
    return np.unpackbits(np.ascontiguousarray(W.T).astype(">u4").view(np.uint8), axis=1)


def dados(voltas, delta, n, rng):
    X = np.empty((n, 768), dtype=np.uint8)
    y = np.empty(n, dtype=np.float32)
    feitos = 0
    while feitos < n:
        B = min(1 << 16, n - feitos)
        k = rng.integers(0, 1 << 32, size=(8, B), dtype=U)
        x = rng.integers(0, 1 << 32, size=(4, B), dtype=U)
        verdadeiro = rng.integers(0, 2, size=B).astype(bool)
        x2 = np.where(verdadeiro[None, :], x ^ delta[:, None], rng.integers(0, 1 << 32, size=(4, B), dtype=U))
        a, b = bits(porta(k, x, voltas)), bits(porta(k, x2, voltas))
        X[feitos:feitos + B, :256] = a
        X[feitos:feitos + B, 256:512] = b
        X[feitos:feitos + B, 512:] = a ^ b
        y[feitos:feitos + B] = verdadeiro
        feitos += B
    return X, y


class Rede:
    def __init__(self, tamanhos, rng):
        self.p = []
        for a, b in zip(tamanhos[:-1], tamanhos[1:]):
            self.p += [(rng.standard_normal((a, b)) * np.sqrt(2.0 / a)).astype(np.float32), np.zeros(b, np.float32)]
        self.m = [np.zeros_like(q) for q in self.p]
        self.v = [np.zeros_like(q) for q in self.p]
        self.t = 0

    def frente(self, X):
        acts = [X]
        h = X
        n = len(self.p) // 2
        for l in range(n):
            z = h @ self.p[2 * l] + self.p[2 * l + 1]
            h = np.maximum(z, 0) if l < n - 1 else z
            acts.append(h)
        return acts

    def passo(self, X, y, lr, wd=1e-5):
        acts = self.frente(X)
        z = acts[-1][:, 0]
        pr = 1 / (1 + np.exp(-z))
        g = ((pr - y) / len(y))[:, None].astype(np.float32)
        n = len(self.p) // 2
        grads = [None] * len(self.p)
        for l in reversed(range(n)):
            grads[2 * l] = acts[l].T @ g + wd * self.p[2 * l]
            grads[2 * l + 1] = g.sum(0)
            if l > 0:
                g = (g @ self.p[2 * l].T) * (acts[l] > 0)
        self.t += 1
        b1, b2 = 0.9, 0.999
        for i, gr in enumerate(grads):
            self.m[i] = b1 * self.m[i] + (1 - b1) * gr
            self.v[i] = b2 * self.v[i] + (1 - b2) * gr * gr
            mh = self.m[i] / (1 - b1 ** self.t)
            vh = self.v[i] / (1 - b2 ** self.t)
            self.p[i] -= lr * mh / (np.sqrt(vh) + 1e-8)

    def exatidao(self, X, y, lote=1 << 14):
        certos = 0
        for i in range(0, len(y), lote):
            z = self.frente(X[i:i + lote].astype(np.float32))[-1][:, 0]
            certos += int(((z > 0) == (y[i:i + lote] > 0.5)).sum())
        return certos / len(y)


def main():
    voltas = int(sys.argv[1])
    dh = sys.argv[2]
    delta = np.array([int(dh[i:i + 8], 16) for i in range(0, 32, 8)], dtype=U)
    n_treino = 1 << (int(sys.argv[3]) if len(sys.argv) > 3 else 20)
    epocas = int(sys.argv[4]) if len(sys.argv) > 4 else 10
    n_teste = 1 << 18
    rng = np.random.default_rng(1139 + voltas)
    t0 = time.time()
    Xt, yt = dados(voltas, delta, n_treino, rng)
    Xv, yv = dados(voltas, delta, n_teste, rng)
    print(f"{voltas} voltas, delta {dh}: dados em {time.time() - t0:.0f} s", flush=True)
    rede = Rede([768, 256, 128, 1], rng)
    lote = 2048
    melhor = 0.5
    for ep in range(epocas):
        lr = 1e-3 * (0.5 ** (ep // 4))
        ordem = rng.permutation(n_treino)
        for i in range(0, n_treino, lote):
            j = ordem[i:i + lote]
            rede.passo(Xt[j].astype(np.float32), yt[j], lr)
        acc_t = rede.exatidao(Xt[:1 << 16], yt[:1 << 16])
        acc_v = rede.exatidao(Xv, yv)
        melhor = max(melhor, acc_v)
        z = (acc_v - 0.5) / (0.5 / np.sqrt(n_teste))
        print(f"  época {ep + 1}: treino {acc_t:.4f}, teste {acc_v:.4f} (z = {z:+.1f}), {time.time() - t0:.0f} s", flush=True)
    z = (melhor - 0.5) / (0.5 / np.sqrt(n_teste))
    # A melhor época escolhe-se no próprio teste: o alarme leva isso em conta (z >= 5, não 3).
    print(f"RESULTADO {voltas} voltas, delta {dh}: melhor exatidão {melhor:.4f}, z = {z:+.1f} -> "
          f"{'DISTINGUE' if z >= 5 else 'não distingue'}", flush=True)


if __name__ == "__main__":
    main()
