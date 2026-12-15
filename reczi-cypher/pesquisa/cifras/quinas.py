"""
QUINAS — a cifra convergente: o melhor das cinco, numa só.

As quinas são os cinco escudetes das armas de Portugal; a tradição liga-as à batalha de Ourique
(1139) e às cinco chagas de Cristo. Aqui, cada escudete é uma das cinco cifras, e de cada uma fica
só o que os ataques deixaram de pé:

  CHAROLA      a geometria (anel de 16 palavras à volta de um octógono de 8, 768 bits), só somas,
               rotações e ou-exclusivos (ARX: tempo constante, sem tabelas), e o modo duplex
               autenticado. FICA DE FORA o segredo das rodas: o ataque do Sigilo mostrou que não
               dá força e cria chaves fracas.
  TORDESILHAS  a linha que muda de sítio em cada volta, agora PÚBLICA (a rotação do anel segue a
               sequência do número de ouro), e a margem larga: a meta é >= 7×.
  AZULEJO      dois tipos de volta encadeados pela palavra de Fibonacci (21 voltas: 13 A e 8 B),
               constantes do número de ouro em cada volta (o ataque de Fibonacci mostrou que são
               elas que impedem o deslize), e a estrela i -> 3i + 5 (mod 8) no octógono.
  GRANDE CIFRA a autochave: o texto entra no estado (no duplex, o cifrado substitui a porta), e os
               NULOS: enchimento opcional para esconder o tamanho exato.
  PEREGRINAÇÃO o fecho que só acontece no fim e o selo de uma só fotografia, e mensagens do tamanho
               exato do texto (o último bloco pode ser parcial, como um glifo por byte).

Volta A (PROCISSÃO, da Charola): arcos, deambulação pela linha pública, estrela no octógono, ouro.
Volta B (LAÇO, do Azulejo): a volta ARX do ChaCha em 6 colunas de 4 palavras, ouro.

Modo: duplex com chave. Porta (rate) de 256 bits, capacidade de 512. Nonce de 128 bits, etiqueta
de 128 bits. A cifra fica com o tamanho exato do texto: nonce 16 + texto + etiqueta 16 bytes.
"""
import hashlib
import numpy as np
from comum import rotl_np

U = np.uint32
ROUNDS = 21
PHI = (5 ** 0.5 - 1) / 2


def fibonacci_word(n):
    a, b = "A", "AB"
    while len(b) < n:
        a, b = b, b + a
    return b[:n]


def _consts(label, n):
    h, c = b"", 0
    while len(h) < 4 * n:
        h += hashlib.sha256(label + c.to_bytes(4, "big")).digest()
        c += 1
    return np.frombuffer(h[:4 * n], dtype=">u4").astype(U)


OURO = _consts(b"Quinas: numero de ouro", 128)          # constantes de cada volta
INICIO = _consts(b"Quinas: Ourique, 1139", 24)           # estado inicial
# Rotação pública do anel em cada volta A: 1 + 2·floor(8·frac((j+1)·φ)), escrita por extenso para
# não depender de contas com vírgula flutuante (a app em Kotlin usa a mesma tabela).
LINHA = [9, 3, 13, 7, 1, 11, 5, 15, 9, 3, 13, 7, 1]
assert LINHA == [1 + 2 * int(8 * (((j + 1) * PHI) % 1)) for j in range(len(LINHA))]
ESTRELA = [(3 * i + 5) % 8 for i in range(8)]            # sem pontos fixos
COLUNAS = [(0, 4, 8, 12), (1, 5, 9, 13), (2, 6, 10, 14), (3, 7, 11, 15), (16, 18, 20, 22), (17, 19, 21, 23)]


def _qr(S, a, b, c, d):
    S[a] += S[b]; S[d] = rotl_np(S[d] ^ S[a], 16)
    S[c] += S[d]; S[b] = rotl_np(S[b] ^ S[c], 12)
    S[a] += S[b]; S[d] = rotl_np(S[d] ^ S[a], 8)
    S[c] += S[d]; S[b] = rotl_np(S[b] ^ S[c], 7)


def _qr_inv(S, a, b, c, d):
    S[b] = rotl_np(S[b], 25) ^ S[c]; S[c] -= S[d]
    S[d] = rotl_np(S[d], 24) ^ S[a]; S[a] -= S[b]
    S[b] = rotl_np(S[b], 20) ^ S[c]; S[c] -= S[d]
    S[d] = rotl_np(S[d], 16) ^ S[a]; S[a] -= S[b]


def permute(S, rounds=ROUNDS, consts=True):
    """A permutação das Quinas sobre S (24, B) uint32, no lugar."""
    o, a = S[:16], S[16:]
    word = fibonacci_word(rounds)
    j = 0
    with np.errstate(over="ignore"):
        for r, t in enumerate(word):
            if t == "A":
                for i in range(8):  # arcos
                    o[2 * i] += a[i]
                    o[2 * i + 1] ^= rotl_np(o[2 * i], 7)
                    a[i] ^= rotl_np(o[2 * i + 1] + o[2 * i], 9)
                o[:] = np.roll(o, LINHA[j], axis=0)  # deambulação pela linha pública
                j += 1
                for k in range(16):
                    o[k] += rotl_np(o[(k - 1) % 16] ^ o[(k + 1) % 16], 13)
                for i in range(8):  # estrela no octógono
                    a[i] += rotl_np(a[ESTRELA[i]], 18) ^ a[(i + 1) % 8]
            else:
                for c in COLUNAS:  # laço
                    _qr(S, *c)
            if consts:
                a[0] ^= OURO[r]
                o[15] ^= OURO[64 + r]
    return S


def inverse(S, rounds=ROUNDS, consts=True):
    o, a = S[:16], S[16:]
    word = fibonacci_word(rounds)
    j = word.count("A")
    with np.errstate(over="ignore"):
        for r in reversed(range(rounds)):
            if consts:
                o[15] ^= OURO[64 + r]
                a[0] ^= OURO[r]
            if word[r] == "A":
                j -= 1
                for i in reversed(range(8)):
                    a[i] -= rotl_np(a[ESTRELA[i]], 18) ^ a[(i + 1) % 8]
                for k in reversed(range(16)):
                    o[k] -= rotl_np(o[(k - 1) % 16] ^ o[(k + 1) % 16], 13)
                o[:] = np.roll(o, -LINHA[j], axis=0)
                for i in reversed(range(8)):
                    a[i] ^= rotl_np(o[2 * i + 1] + o[2 * i], 9)
                    o[2 * i + 1] ^= rotl_np(o[2 * i], 7)
                    o[2 * i] -= a[i]
            else:
                for c in reversed(COLUNAS):
                    _qr_inv(S, *c)
    return S


class Quinas:
    def __init__(self, key: bytes, rounds=ROUNDS, consts=True):
        assert len(key) == 32
        self.key = np.frombuffer(key, dtype=">u4").astype(U)
        self.rounds, self.consts = rounds, consts

    def _p(self, S):
        return permute(S, self.rounds, self.consts)

    def start(self, nonces):
        """nonces: (4, B). Chave e nonce entram, a permutação mistura, e a chave entra outra vez na
        capacidade (para que conhecer o estado num momento não dê a chave)."""
        B = nonces.shape[1]
        S = np.empty((24, B), dtype=U)
        S[:] = INICIO[:, None]
        S[0:8] = self.key[:, None]
        S[8:12] = nonces
        self._p(S)
        S[16:24] ^= self.key[:, None]
        return S

    def tag(self, S):
        S[16:24] ^= self.key[:, None]  # fecho: só acontece aqui (a chave volta, como na Charola)
        S[23] ^= U(0x51)               # e o domínio da etiqueta
        self._p(S)
        return S[0:4] ^ self.key[0:4, None]

    # vetorizado, só blocos inteiros (para os ataques)
    def keystream_first(self, nonces):
        S = self.start(nonces)
        return S[0:8].copy()


def _bytes(words):
    return words.astype(">u4").tobytes()


def _words(b):
    return np.frombuffer(b, dtype=">u4").astype(U)


def _run(key, nonce, data, ad, decrypting, rounds=ROUNDS):
    q = Quinas(key, rounds)
    S = q.start(_words(nonce)[:, None])
    if ad:
        for i in range(0, len(ad) + 1, 32):
            blk = ad[i:i + 32]
            if len(blk) < 32:
                blk = blk + b"\x80" + bytes(31 - len(blk))
            S[0:8, 0] ^= _words(blk)
            q._p(S)
        S[23] ^= U(1)  # fim dos dados associados
    out = bytearray()
    n = len(data)
    i = 0
    while True:
        blk = data[i:i + 32]
        rate = bytearray(_bytes(S[0:8, 0]))
        if len(blk) == 32 and i + 32 < n:
            res = bytes(x ^ y for x, y in zip(blk, rate))
            novo = blk if decrypting else res  # autochave: o cifrado ocupa a porta
            S[0:8, 0] = _words(novo)
            out += res
            q._p(S)
            i += 32
            continue
        # último bloco (parcial ou inteiro): tamanho exato, enchimento dentro do estado
        res = bytes(x ^ y for x, y in zip(blk, rate))
        cif = blk if decrypting else res
        rate[:len(cif)] = cif
        if len(cif) < 32:
            rate[len(cif)] ^= 0x80
        S[0:8, 0] = _words(bytes(rate))
        S[22] ^= U(2 if len(cif) == 32 else 3)  # o último bloco não se confunde com um do meio
        out += res
        break
    return bytes(out), q.tag(S)[:, 0]


def nulos(msg: bytes, bloco=32):
    """Enchimento opcional (Grande Cifra): arredonda o tamanho para múltiplos de `bloco`, para o
    tamanho exato não se ver. 1 byte 0x80 e zeros; tira-se com desnulos."""
    k = bloco - (len(msg) + 1) % bloco
    return msg + b"\x80" + bytes(k % bloco)


def desnulos(msg: bytes):
    return msg[:msg.rindex(b"\x80")]


def encrypt(key, nonce, msg: bytes, ad=b"", taglen=16):
    """taglen: 16 bytes por omissão; a app usa 8 (o HMAC de fora também confirma)."""
    c, t = _run(key, nonce, msg, ad, False)
    return c + _bytes(t)[:taglen]


def decrypt(key, nonce, ct: bytes, ad=b"", taglen=16):
    if len(ct) < taglen:
        raise ValueError("curta demais")
    body, tag = ct[:-taglen], ct[-taglen:]
    p, t = _run(key, nonce, body, ad, True)
    if _bytes(t)[:taglen] != tag:  # (na app: comparação em tempo constante)
        raise ValueError("etiqueta errada")
    return p


def fluxo(key, nbytes, rounds=ROUNDS, lanes=256, nonce_seed=0):
    """Para a bateria: texto a zeros, `lanes` nonces em paralelo, blocos de 32 bytes concatenados."""
    q = Quinas(key, rounds)
    rng = np.random.default_rng(nonce_seed)
    nonces = rng.integers(0, 2**32, (4, lanes), dtype=np.uint64).astype(U)
    S = q.start(nonces)
    n = nbytes // (32 * lanes) + 1
    out = []
    for _ in range(n):
        out.append(S[0:8].copy())  # texto zero: cifrado = porta, e a porta fica igual
        q._p(S)
    return np.stack(out).transpose(2, 0, 1).astype(">u4").tobytes()[:nbytes]


if __name__ == "__main__":
    import os
    k, n = os.urandom(32), os.urandom(16)
    for L in [0, 1, 31, 32, 33, 64, 91, 200]:
        m = os.urandom(L)
        ct = encrypt(k, n, m, b"cabecalho")
        assert len(ct) == L + 16
        assert decrypt(k, n, ct, b"cabecalho") == m
        for bad in [b"outro", b""]:
            try:
                decrypt(k, n, ct, bad); raise SystemExit("ERRO: AD trocado aceite")
            except ValueError:
                pass
    m = "Encontro amanhã às nove.".encode()
    assert desnulos(decrypt(k, n, encrypt(k, n, nulos(m)))) == m
    S = np.random.default_rng(1).integers(0, 2**32, (24, 5), dtype=np.uint64).astype(U)
    assert np.array_equal(inverse(permute(S.copy())), S)
    print("ida e volta ok (0 a 200 bytes, tamanho exato); dados associados verificados; permutação invertível")
    print("palavra:", fibonacci_word(ROUNDS), " linhas das voltas A:", LINHA[:13])
