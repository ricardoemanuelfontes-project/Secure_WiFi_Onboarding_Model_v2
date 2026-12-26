"""
Tira o título aos poemas da 1.8 antes de os medir: a poesia do corpus não tem títulos (o corpus.py
tira-os), por isso o detetor e o neural.py comparam só versos.

    python3 -I tira_titulos.py <poemas.txt> <poemas-sem-titulos.txt>

Cada poema vem depois de uma linha "### ..." (o que o AmostrasPoemaTest escreve): título, linha em
branco e versos. Fica a linha "### ..." e os versos.
"""
import re
import sys


def main():
    src = open(sys.argv[1], encoding="utf-8").read()
    out = []
    for bloco in re.split(r"(?m)^(?=### )", src):
        if not bloco.strip():
            continue
        cab, _, resto = bloco.partition("\n")
        linhas = resto.split("\n")
        if len(linhas) < 3 or linhas[1] != "":
            sys.exit("Poema sem título e linha em branco: " + cab)
        out.append(cab + "\n" + "\n".join(linhas[2:]).strip() + "\n\n")
    open(sys.argv[2], "w", encoding="utf-8").write("".join(out))
    print(len(out), "poemas")


if __name__ == "__main__":
    main()
