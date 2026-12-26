#!/usr/bin/env python3
"""
Converte as amostras da conversa da 1.6 para o formato do detetor: blocos "### ..." com uma frase por
linha, partidas com a mesma função das amostras do protótipo (leitura.frases), para os dois lados
serem cortados da mesma maneira.

As amostras vêm de uma sonda Kotlin temporária (o código está no FASE1.md), que escreve, com
Books.conversa.write, 150 mensagens com um corpo de 30 bytes ao acaso (o mesmo das amostras do
protótipo). As linhas em branco entre parágrafos ficam de fora.

    python3 -I amostras_16.py <conversa-16-bruto.txt> <conversa-16.txt>
"""
import pathlib
import sys

AQUI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI))
import leitura  # noqa: E402


def main():
    entrada, saida = sys.argv[1], sys.argv[2]
    out, n = [], 0
    for linha in open(entrada, encoding="utf-8"):
        linha = linha.rstrip("\n")
        if linha.startswith("### "):
            out.append(linha)
            n += 1
        elif linha.strip():
            out.extend(leitura.frases(linha.strip()))
    pathlib.Path(saida).write_text("\n".join(out) + "\n", encoding="utf-8")
    print(f"{n} mensagens, {len(out) - n} frases")


if __name__ == "__main__":
    main()
