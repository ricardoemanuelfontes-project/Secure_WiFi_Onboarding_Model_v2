"""
CHAROLA — cifra autenticada (AEAD) portuguesa.

A Charola do Convento de Cristo, em Tomar, é a rotunda dos Templários: um deambulatório de 16
lados à volta de um altar octogonal, ligados por 8 arcos. Os Templários chegaram a Portugal no
séc. XII (Gualdim Pais fundou o castelo de Tomar em 1160); quando a Ordem foi extinta, D. Dinis
passou-a para a Ordem de Cristo (1319), que depois pagou as navegações. Daí também a "política de
sigilo" dos Descobrimentos (rotas e mapas secretos; os historiadores ainda discutem até onde foi).

O estado é a própria Charola: 16 palavras de 32 bits no deambulatório (o anel de fora) e 8 no
octógono (dentro), 768 bits ao todo. Cada volta é uma "procissão":

  1. ARCOS: cada lado do octógono liga-se a dois lados do anel (soma, rotação, ou-exclusivo).
  2. DEAMBULAÇÃO: o anel roda um número secreto de lados e cada lado mistura-se com os vizinhos.
  3. SIGILO: dentro do octógono, cada palavra recebe outra por uma ROTA SECRETA (uma permutação
     tirada da chave, diferente em cada volta: como as rotas que não se punham nos mapas).
  4. CRUZ DE CRISTO: uma constante por volta, para nenhuma volta ser igual a outra.

Modo: duplex (como uma esponja): os primeiros 8 lados do anel são a "porta" por onde entram e
saem os dados; o resto é a "capacidade" (512 bits) que nunca se vê.
  - DUME (séc. VI): as constantes iniciais saem de um texto de S. Martinho de Dume, o bispo suevo
    de Braga (De correctione rusticorum, c. 572).
  - GUALDIM: a preparação da chave (rotas e rodas secretas).
  - CASA DA ÍNDIA: a etiqueta de 128 bits, o "registo de carga" que confirma que nada foi trocado.
  - OUREANA: antes da etiqueta, a chave entra outra vez no octógono ("conversão"), como na lenda
    da moura Fátima, que tomou o nome de Oureana (daí, diz a lenda, Ourém).

Tudo vetorizado com numpy: o estado é (24, B) para cifrar B mensagens em paralelo (ataques).
"""
import hashlib
import numpy as np
from comum import Drbg, rotl_np

ROUNDS = 12
U = np.uint32


def _consts(label, n):
    h = b""
    c = 0
    while len(h) < 4 * n:
        h += hashlib.sha256(label + c.to_bytes(4, "big")).digest()
        c += 1
    return np.frombuffer(h[: 4 * n], dtype=">u4").astype(U)


DUME = _consts(b"Martinho de Dume, De correctione rusticorum, Braga, c. 572", 24)
CRUZ = _consts(b"Ordem de Cristo, Tomar, 1319", 64)


class Charola:
    def __init__(self, key: bytes, rounds=ROUNDS):
        assert len(key) == 32
        self.key = np.frombuffer(key, dtype=">u4").astype(U)
        g = Drbg(key, "Charola / Gualdim")
        self.rounds = rounds
        self.walk = [1 + 2 * g.below(8) for _ in range(rounds)]  # rotação do anel: ímpar, 1..15
        self.route = []
        for _ in range(rounds):  # rota secreta: permutação sem pontos fixos (ninguém fica no lugar)
            while True:
                p = g.perm(8)
                if all(p[i] != i for i in range(8)):
                    break
            self.route.append(p)

    # ---------------------------------------------------------------- a procissão
    def permute(self, S):
        o, a = S[:16], S[16:]
        for r in range(self.rounds):
            for i in range(8):  # 1. arcos
                o[2 * i] += a[i]
                o[2 * i + 1] ^= rotl_np(o[2 * i], 7)
                a[i] ^= rotl_np(o[2 * i + 1] + o[2 * i], 9)
            o[:] = np.roll(o, self.walk[r], axis=0)  # 2. deambulação
            for k in range(16):
                o[k] += rotl_np(o[(k - 1) % 16] ^ o[(k + 1) % 16], 13)
            p = self.route[r]  # 3. sigilo
            for i in range(8):
                a[i] += rotl_np(a[p[i]], 18) ^ a[(i + 1) % 8]
            a[0] ^= CRUZ[r]  # 4. cruz de Cristo
            o[15] ^= CRUZ[32 + r]
        return S

    def inverse(self, S):
        o, a = S[:16], S[16:]
        for r in reversed(range(self.rounds)):
            o[15] ^= CRUZ[32 + r]
            a[0] ^= CRUZ[r]
            p = self.route[r]
            for i in reversed(range(8)):
                a[i] -= rotl_np(a[p[i]], 18) ^ a[(i + 1) % 8]
            for k in reversed(range(16)):
                o[k] -= rotl_np(o[(k - 1) % 16] ^ o[(k + 1) % 16], 13)
            o[:] = np.roll(o, -self.walk[r], axis=0)
            for i in reversed(range(8)):
                a[i] ^= rotl_np(o[2 * i + 1] + o[2 * i], 9)
                o[2 * i + 1] ^= rotl_np(o[2 * i], 7)
                o[2 * i] -= a[i]
        return S

    # ---------------------------------------------------------------- modo duplex
    def _start(self, nonces):
        B = nonces.shape[1]
        S = np.empty((24, B), dtype=U)
        S[:] = DUME[:, None]
        S[0:8] = self.key[:, None]
        S[8:12] = nonces
        with np.errstate(over="ignore"):
            self.permute(S)
            S[16:24] ^= self.key[:, None]
        return S

    def encrypt_many(self, nonces, blocks, ad=None):
        """nonces: (4, B) uint32; blocks: (n, 8, B) uint32 (n blocos de 32 bytes). Devolve (cifra, etiqueta)."""
        with np.errstate(over="ignore"):
            S = self._start(nonces)
            if ad is not None:
                for blk in ad:
                    S[0:8] ^= blk
                    self.permute(S)
                S[23] ^= U(1)  # separa dados associados de texto
            out = np.empty_like(blocks)
            for t, blk in enumerate(blocks):
                out[t] = S[0:8] ^ blk
                S[0:8] = out[t]
                self.permute(S)
            tag = self._tag(S)
        return out, tag

    def decrypt_many(self, nonces, cblocks, tag, ad=None):
        with np.errstate(over="ignore"):
            S = self._start(nonces)
            if ad is not None:
                for blk in ad:
                    S[0:8] ^= blk
                    self.permute(S)
                S[23] ^= U(1)
            out = np.empty_like(cblocks)
            for t, blk in enumerate(cblocks):
                out[t] = S[0:8] ^ blk
                S[0:8] = blk
                self.permute(S)
            ok = np.all(self._tag(S) == tag, axis=0)
        return out, ok

    def _tag(self, S):
        S[16:24] ^= self.key[:, None]  # Oureana
        S[22] ^= U(0xCA5A)  # Casa da Índia (domínio da etiqueta)
        self.permute(S)
        return S[0:4] ^ self.key[0:4, None]


# ---------------------------------------------------------------- interface comum
def _words(b, n):
    return np.frombuffer(b.ljust(4 * n, b"\0")[: 4 * n], dtype=">u4").astype(U)


def encrypt(key, nonce, msg: bytes):
    c = Charola(key)
    n = (len(msg) + 31) // 32
    pad = msg + b"\x80" + b"\0" * (32 * (n + 1) - len(msg) - 1)
    n = len(pad) // 32
    blocks = np.frombuffer(pad, dtype=">u4").astype(U).reshape(n, 8, 1)
    out, tag = c.encrypt_many(_words(nonce, 4)[:, None], blocks)
    return out.astype(">u4").tobytes(order="C") if False else b"".join(out[t, :, 0].astype(">u4").tobytes() for t in range(n)) + tag[:, 0].astype(">u4").tobytes()


def decrypt(key, nonce, ct: bytes):
    c = Charola(key)
    body, tag = ct[:-16], ct[-16:]
    n = len(body) // 32
    blocks = np.frombuffer(body, dtype=">u4").astype(U).reshape(n, 8, 1)
    out, ok = c.decrypt_many(_words(nonce, 4)[:, None], blocks, np.frombuffer(tag, dtype=">u4").astype(U)[:, None])
    if not ok[0]:
        raise ValueError("etiqueta errada")
    pt = b"".join(out[t, :, 0].astype(">u4").tobytes() for t in range(n))
    return pt[: pt.rindex(b"\x80")]


def fluxo(key, nbytes, rounds=ROUNDS, lanes=256, nonce_seed=0):
    """Fluxo de bytes para a bateria: texto a zeros, `lanes` nonces em paralelo, concatenados."""
    c = Charola(key, rounds)
    rng = np.random.default_rng(nonce_seed)
    nonces = rng.integers(0, 2**32, (4, lanes), dtype=np.uint64).astype(U)
    n = max(1, nbytes // (32 * lanes) + 1)
    out, _ = c.encrypt_many(nonces, np.zeros((n, 8, lanes), dtype=U))
    return out.transpose(2, 0, 1).astype(">u4").tobytes()[:nbytes]


if __name__ == "__main__":
    import os
    k, n = os.urandom(32), os.urandom(16)
    m = "Mensagem para a Casa da Índia: três naus partem amanhã.".encode()
    ct = encrypt(k, n, m)
    assert decrypt(k, n, ct) == m
    bad = bytearray(ct); bad[5] ^= 1
    try:
        decrypt(k, n, bytes(bad)); print("ERRO")
    except ValueError:
        pass
    c = Charola(k)
    S = np.random.default_rng(1).integers(0, 2**32, (24, 5), dtype=np.uint64).astype(U)
    with np.errstate(over="ignore"):
        assert np.array_equal(c.inverse(c.permute(S.copy())), S)
    print("ida e volta ok; alteração recusada; permutação invertível;", len(ct) - len(m), "bytes a mais")
