"""
A torre de 2048 glifos: letras de vários alfabetos, todas da esquerda para a direita, sem acentos
soltos (marcas combinantes) e de blocos antigos do Unicode (bem suportados nos telemóveis).
A ordem aqui é fixa; quem baralha é a chave (a torre T da cifra).
"""
import unicodedata

BLOCOS = [
    ("latim", 0x0100, 0x024F, 256),
    ("grego", 0x0370, 0x03FF, 80),
    ("grego antigo", 0x1F00, 0x1FFF, 176),
    ("cirílico", 0x0400, 0x04FF, 240),
    ("arménio", 0x0531, 0x0587, 76),
    ("georgiano", 0x10D0, 0x10FA, 43),
    ("hiragana", 0x3041, 0x3096, 86),
    ("katakana", 0x30A1, 0x30FA, 90),
    ("coreano", 0xAC00, 0xD7A3, 600),
    ("chinês", 0x4E00, 0x9FA5, 10**6),
]


def _letras(a, b):
    out = []
    for cp in range(a, b + 1):
        ch = chr(cp)
        if unicodedata.category(ch) in ("Lu", "Ll", "Lo") and unicodedata.bidirectional(ch) == "L" \
                and unicodedata.combining(ch) == 0 and unicodedata.normalize("NFC", ch) == ch:
            out.append(ch)
    return out


def torre(total=2048):
    glifos = []
    for nome, a, b, quantos in BLOCOS:
        ls = _letras(a, b)
        if len(ls) > quantos:  # espalhados pelo bloco, não só os primeiros
            ls = [ls[k * len(ls) // quantos] for k in range(quantos)]
        glifos += ls[: total - len(glifos)]
        if len(glifos) == total:
            break
    assert len(glifos) == total and len(set(glifos)) == total
    return glifos


GLIFOS = torre()
INDICE = {g: k for k, g in enumerate(GLIFOS)}

if __name__ == "__main__":
    from collections import Counter
    def bloco(g):
        for nome, a, b, _ in BLOCOS:
            if a <= ord(g) <= b:
                return nome
    print(Counter(bloco(g) for g in GLIFOS))
    print("".join(GLIFOS[::37]))
