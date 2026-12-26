"""
Ponto 7: a tabela de comparação das experiências, tirada dos JSON do detetor (--fortes) e da linha
"medido pelo leitor" dos registos do gerador. Nenhum número é copiado à mão.

    python3 -I tabela.py <pasta> NOME=det.json:gerador.log [...]
"""
import json
import os
import re
import sys


def pct(x):
    return f"{100 * x:.0f}%"


def linha(pasta, nome, det, log):
    d = json.load(open(os.path.join(pasta, det), encoding="utf-8"))
    m = d["medias"]
    g = open(os.path.join(pasta, log), encoding="utf-8").read()
    bpv = re.search(r"([\d.]+) bytes de dados por verso", g)
    bpp = re.search(r"([\d.]+) bits por palavra de dados", g)
    fora = d["descricao"]["disfarce"]["palavras que o treino viu menos de 2 vezes (%, 16 versos)"]
    fora_p = d["descricao"]["poesia"]["palavras que o treino viu menos de 2 vezes (%, 16 versos)"]
    v = d["voltas"]
    # A média das 3 voltas, o intervalo entre voltas (as obras mudam de grupo em cada volta) e a AUC.
    cel = lambda a, k: (f"{pct(m[a][k][0])} [{min(r[0] for r in v[a][k]) * 100:.0f}–{max(r[0] for r in v[a][k]) * 100:.0f}] "  # noqa: E731
                        f"({m[a][k][2]:.2f})")
    return (f"| {nome} | {cel('palavras', '16')} | {cel('palavras_raras', '16')} | {cel('palavras±', '16')} | "
            f"{cel('juntos', '16')} | {cel('juntos±', '16')} | {cel('palavras', 'inteiro')} | "
            f"{cel('palavras_raras', 'inteiro')} | {fora:.1f}% (poesia {fora_p:.1f}%) | "
            f"{bpp.group(1) if bpp else '?'} | {bpv.group(1) if bpv else '?'} |")


def main():
    pasta = sys.argv[1]
    print("| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | "
          "todos juntos, 16 | todos juntos, dois lados, 16 | palavras, poema inteiro | com custo das raras, inteiro | "
          "palavras raras | bits por palavra de dados | bytes por verso |")
    print("|---|" + "---|" * 10)
    for a in sys.argv[2:]:
        nome, _, resto = a.partition("=")
        det, _, log = resto.partition(":")
        print(linha(pasta, nome, det, log))
    print("\nEm cada célula: a parte apanhada com o alarme afinado para 1% de falsos alarmes (média das 3 voltas), "
          "entre parênteses retos o intervalo entre voltas, e entre parênteses a AUC.")




def voltas(pasta, pares, adversarios=("palavras", "palavras_raras", "palavras±"), k="16"):
    """Volta a volta (as mesmas obras em cada grupo, em todas as experiências): dá para comparar aos pares."""
    print(f"\nVolta a volta, {k} versos (parte apanhada em cada uma das 3 voltas):\n")
    print("| Experiência | " + " | ".join(adversarios) + " |")
    print("|---|" + "---|" * len(adversarios))
    for nome, det in pares:
        v = json.load(open(os.path.join(pasta, det), encoding="utf-8"))["voltas"]
        print(f"| {nome} | " + " | ".join("/".join(f"{r[0] * 100:.0f}" for r in v[a][k]) for a in adversarios) + " |")


if __name__ == "__main__":
    main()
    voltas(sys.argv[1], [(a.partition("=")[0], a.partition("=")[2].partition(":")[0]) for a in sys.argv[2:]])
