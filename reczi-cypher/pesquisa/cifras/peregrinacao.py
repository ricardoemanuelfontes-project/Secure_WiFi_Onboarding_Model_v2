"""
PEREGRINAÇÃO — a cifra Babel v4 (ver ../babel/RELATORIO.md), com o nome do livro de Fernão Mendes
Pinto (1614): a viagem por muitas línguas e escritas. Torre de 2048 glifos de várias escritas
(n = 11), 3 bits de homófono por glifo (h = 3), semente de 4 glifos e selo de 4.

Aqui só se adapta à interface comum das cinco cifras.
"""
import os, sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "babel"))
import babel4  # noqa: E402
from glifos import GLIFOS, INDICE  # noqa: E402


def encrypt(key, nonce, msg: bytes):
    """Sem nonce: a semente de glifos ao acaso faz esse papel."""
    return "".join(GLIFOS[g] for g in babel4.encrypt(key, msg))


def decrypt(key, nonce, texto: str):
    return babel4.decrypt(key, [INDICE[ch] for ch in texto])


def fluxo(key, nbytes, n=11, h=3):
    """Para a bateria: os índices dos glifos (11 bits cada) cifrando zeros, em bits seguidos."""
    out, acc, nb = bytearray(), 0, 0
    while len(out) < nbytes:
        for g in babel4.encrypt(key, bytes(4096), n, h):
            acc = (acc << n) | g
            nb += n
            while nb >= 8:
                nb -= 8
                out.append((acc >> nb) & 255)
            acc &= (1 << nb) - 1
    return bytes(out[:nbytes])


if __name__ == "__main__":
    k = os.urandom(32)
    m = "Peregrinação, 1614.".encode()
    t = encrypt(k, None, m)
    assert decrypt(k, None, t) == m
    print(t)
