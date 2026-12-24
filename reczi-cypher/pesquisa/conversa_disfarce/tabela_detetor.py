#!/usr/bin/env python3
"""
Tabela de comparação das corridas do detetor (o JSON que detetor.py --json escreve), para o FASE1.md.
Os números saem dos ficheiros; não se copiam à mão.

    python3 -I tabela_detetor.py NOME=detetor.json [NOME=outro.json ...] [--colar FASE1.md]
"""
import argparse
import json
import pathlib
import sys

INICIO = "<!-- início: gerado por pesquisa/conversa_disfarce/tabela_detetor.py; não editar à mão -->"
FIM = "<!-- fim: gerado por pesquisa/conversa_disfarce/tabela_detetor.py -->"

ADVERSARIOS = [
    ("pequenas", "Perfil das palavras pequenas"),
    ("pontuacao", "Pontuação"),
    ("letras", "Modelo de letras"),
    ("palavras_raras", "Modelo de palavras, com custo das raras"),
    ("juntos", "Todos juntos (sem a app)"),
    ("juntos±", "Todos juntos, para os dois lados"),
    ("treinado", "Classificador treinado com amostras da app"),
    ("listas", "Quem tem a app (o vocabulário)"),
]
JANELAS = ["1", "4", "8", "16", "inteiro"]


def pct(x):
    return f"{100 * x:.0f}%"


def pct1(x):
    return f"{100 * x:.1f}%".replace(".", ",")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("corridas", nargs="+")
    ap.add_argument("--colar")
    a = ap.parse_args()
    corridas = []
    for c in a.corridas:
        nome, _, path = c.partition("=")
        corridas.append((nome, json.load(open(path, encoding="utf-8"))))
    s = ["Que parte das janelas de cada disfarce o alarme apanha, com o alarme afinado para 1% de falsos "
         "alarmes nas legendas (entre parênteses, a AUC: 0,5 é ao calhas, 1 separa tudo). Janelas de 1, 4, 8 "
         "e 16 frases seguidas, e a mensagem inteira.", ""]
    s.append("| Adversário | Disfarce | " + " | ".join(("mensagem inteira" if j == "inteiro" else f"{j} frase{'s' if j != '1' else ''}")
                                                  for j in JANELAS) + " |")
    s.append("|---|---|" + "---|" * len(JANELAS))
    for chave, nome in ADVERSARIOS:
        for i, (cn, d) in enumerate(corridas):
            m = d["medias"].get(chave)
            if m is None:
                continue
            cel = [f"{pct(m[j][0])} ({m[j][2]:.2f})".replace(".", ",", 1) if j in m else "—" for j in JANELAS]
            s.append(f"| {nome if i == 0 else ''} | {cn} | " + " | ".join(cel) + " |")
    s.append("")
    fa = [d["medias"][k][j][1] for _, d in corridas for k, _ in ADVERSARIOS if k != "listas" and k in d["medias"]
          for j in JANELAS if j in d["medias"][k]]
    s.append(f"Falsos alarmes medidos de facto nas legendas do grupo de teste: com o alarme afinado, ficam entre "
             f"{pct1(min(fa))} e {pct1(max(fa))} em todas as corridas e janelas. A regra de quem tem a app não se "
             f"afina (é \"todas as palavras estão no vocabulário\") e dá estes falsos alarmes com 1, 4 e 8 frases: "
             + "; ".join(f"{cn} " + ", ".join(pct1(d['medias']['listas'][j][1]) for j in ("1", "4", "8"))
                         for cn, d in corridas) + ".")
    t = "\n".join(s)
    if a.colar:
        p = pathlib.Path(a.colar)
        doc = p.read_text(encoding="utf-8")
        if doc.count(INICIO) != 1 or doc.count(FIM) != 1:
            sys.exit(f"{p}: os marcadores têm de aparecer uma vez cada.")
        antes, resto = doc.split(INICIO)
        _, depois = resto.split(FIM)
        p.write_text(antes + INICIO + "\n" + t + "\n" + FIM + depois, encoding="utf-8")
        print(f"Bloco substituído em {p}.")
    else:
        print(t)


if __name__ == "__main__":
    main()
