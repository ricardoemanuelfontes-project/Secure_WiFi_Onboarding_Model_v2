"""
Cifra Babel, versão 2 (protótipo de pesquisa).

Igual à versão 1 por dentro, com duas coisas novas, as duas vindas dos ataques à v1:

  SEMENTE: antes da mensagem vão S glifos totalmente ao acaso. Não levam dados, mas mudam a torre,
  por isso duas mensagens com a mesma chave deixam de começar no mesmo estado (na v1, o 1.º glifo
  era uma substituição fixa: ataque 4 e 6).

  SELO: depois da mensagem vão K glifos cujo valor é um resumo do estado da torre nesse momento.
  Como a torre depende de tudo o que passou por ela, mudar, cortar, colar ou acrescentar glifos
  estraga o selo. Quem decifra confere-o e recusa se não bater.
"""
import os
from babel import Babel as Babel1, Drbg

S = 4  # glifos de semente
K = 4  # glifos de selo


class Babel(Babel1):
    def __init__(self, key, n=11, h=3):
        super().__init__(key, n, h, version=2)

    def seal_value(self):
        # resumo do estado: três posições que dependem de tudo o que já passou
        v = self.a ^ self.T[self.i] ^ self.T[(self.j + self.a) & self.M]
        return v >> self.h  # d bits


class BadSeal(Exception):
    pass


def encrypt(key, data, n=11, h=3, rand=os.urandom, s=S, k=K):
    c = Babel(key, n, h)
    d, H = n - h, (1 << h) - 1
    rb = rand(2 * (s + len(data) + k) + 8)
    pos = [0]

    def rnd(bits):
        v = (rb[pos[0]] << 8) | rb[pos[0] + 1]
        pos[0] += 2
        return v & ((1 << bits) - 1)

    out = [c.enc(rnd(d), rnd(h)) for _ in range(s)]
    out += [c.enc(m, rnd(h)) for m in data]
    for _ in range(k):
        out.append(c.enc(c.seal_value(), rnd(h)))
    return out


def decrypt(key, glyphs, n=11, h=3, s=S, k=K):
    if len(glyphs) < s + k:
        raise BadSeal("curta demais")
    c = Babel(key, n, h)
    for g in glyphs[:s]:
        c.dec(g)
    data = bytes(c.dec(g) for g in glyphs[s:len(glyphs) - k])
    for g in glyphs[len(glyphs) - k:]:
        want = c.seal_value()
        if c.dec(g) != want:
            raise BadSeal("o selo não bate")
    return data


if __name__ == "__main__":
    key = os.urandom(32)
    msg = "Olá, Babel 2.".encode()
    a, b = encrypt(key, msg), encrypt(key, msg)
    assert decrypt(key, a) == msg and a != b
    bad = a[:]; bad[6] ^= 1
    try:
        decrypt(key, bad); print("ERRO: alteração passou")
    except BadSeal:
        print("ida e volta ok; alteração apanhada pelo selo")
    from glifos import GLIFOS
    print("".join(GLIFOS[g] for g in a))
