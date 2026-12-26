"""
Ponto 7, fase 2: as tabelas do RELATORIO.md (secção "Fase 2"), tiradas dos JSON do detetor (--fortes
--normal-demais) e da linha "medido pelo leitor" dos registos do gerador. Nenhum número é copiado à mão.

    python3 -I tabela_fase2.py <pasta> NOME=det.json:gerador.log [...]
    python3 -I tabela_fase2.py decomp resultados/decomp-fase2.log FICHEIRO=NOME [...]

"listas" não conta: nas corridas de E0 a E3b são as listas da v5 (--listas cancioneiro), nas da E3c as do
Poem.kt (o poema da 1.7). Nenhuma é a da v6.
"""
import json
import os
import re
import sys

SEM_APP = lambda m: [a for a in m if a not in ("treinado", "listas")]  # noqa: E731
BAIXO = ("letras↓", "palavras↓", "palavras_raras↓", "pequenas↓", "juntos↓")
COLUNAS = ("palavras", "palavras_raras", "palavras±", "juntos")


def pct(x):
    return f"{100 * x:.0f}%"


def linha(pasta, nome, det, log):
    d = json.load(open(os.path.join(pasta, det), encoding="utf-8"))
    m, v = d["medias"], d["voltas"]
    bpv = "?"
    if log:
        g = open(os.path.join(pasta, log), encoding="utf-8").read()
        r = re.search(r"([\d.]+) bytes de dados por verso", g)
        bpv = r.group(1) if r else "?"

    def cel(a, k):
        return (f"{pct(m[a][k][0])} [{min(r[0] for r in v[a][k]) * 100:.0f}–{max(r[0] for r in v[a][k]) * 100:.0f}] "
                f"({m[a][k][2]:.2f})")

    def maior(adv, k):
        a = max(adv, key=lambda x: (m[x][k][0], m[x][k][2]))
        return f"{a}: {pct(m[a][k][0])} (alarme falso {pct(m[a][k][1])}, AUC {m[a][k][2]:.2f})"

    outros = [a for a in SEM_APP(m) if a not in COLUNAS and a not in BAIXO]
    baixo = [a for a in BAIXO if a in m]
    auc = max(SEM_APP(m), key=lambda x: m[x]["inteiro"][2])
    return (f"| {nome} | " + " | ".join(cel(a, "16") for a in COLUNAS) + f" | {maior(baixo, '16') if baixo else '-'} | "
            f"{maior(outros, '16')} | {cel('treinado', '4')} | {cel('treinado', '16')} | {cel('palavras', 'inteiro')} | "
            f"{auc}: AUC {m[auc]['inteiro'][2]:.2f} | {bpv} |")


def main():
    pasta = sys.argv[1]
    print("| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | "
          "o maior dos \"normal demais\", 16 | o maior dos outros sem a app, 16 | treinado com a app, 4 | treinado, 16 | "
          "palavras, poema inteiro | a maior AUC sem a app, poema inteiro | bytes por verso |")
    print("|---|" + "---|" * 11)
    for a in sys.argv[2:]:
        nome, _, resto = a.partition("=")
        det, _, log = resto.partition(":")
        print(linha(pasta, nome, det, log))
    print("\nEm cada célula: a parte apanhada com o alarme afinado para 1% de falsos alarmes (média das 3 voltas), "
          "entre parênteses retos o intervalo entre voltas, e entre parênteses a AUC.")


def decomp(log, nomes):
    """A tabela do decomp.py: de onde vêm os bits a mais, por classe de palavra de chegada."""
    linhas = open(log, encoding="utf-8").read().splitlines()
    print("| Texto | bits por passo | palavras pequenas | outras palavras vistas | raras | fim do verso | "
          "a mais que a poesia: mistura + custo por classe |")
    print("|---|" + "---|" * 6)
    for i, l in enumerate(linhas):
        m = re.match(r"(.+?)\s+([\d.]+) bits/passo;.*\| P\s+([\d.]+)%.*\| C\s+([\d.]+)%.*\| R\s+([\d.]+)%.*\| \$\s+([\d.]+)%", l)
        if not m:
            continue
        d = re.search(r"diferença ([+-][\d.]+): mistura ([+-][\d.]+), custo por classe ([+-][\d.]+)",
                      linhas[i + 1] if i + 1 < len(linhas) else "")
        nome = nomes.get(m.group(1).strip(), m.group(1).strip())
        resto = f"{d.group(1)} = {d.group(2)} + {d.group(3)}" if d else "-"
        print(f"| {nome} | {m.group(2)} | {m.group(3)}% | {m.group(4)}% | {m.group(5)}% | {m.group(6)}% | {resto} |")


if __name__ == "__main__":
    if sys.argv[1] == "decomp":
        decomp(sys.argv[2], dict(a.partition("=")[::2] for a in sys.argv[3:]))
        sys.exit()
    main()
