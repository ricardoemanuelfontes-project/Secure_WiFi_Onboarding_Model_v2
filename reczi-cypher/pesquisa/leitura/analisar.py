"""
Ponto 9: as respostas das pessoas ao kit, contra a chave.

    python3 -I analisar.py <chave.json> <respostas.csv>

respostas.csv tem uma linha por leitor e por trecho: leitor,trecho,resposta,certeza,conheco,porque
  resposta: V (de um poeta) ou P (do programa); vazio = não respondeu (não conta);
  certeza: 1, 2 ou 3 (pode ficar vazio); conheco: C (ou qualquer coisa) se já conhecia o poema, vazio se
  não; porque: texto livre (pode ficar vazio).

Quem reconhece um poema verdadeiro acerta sem julgar o programa: essas respostas saem das contas
principais e aparecem à parte. Num trecho da app, "já conhecia" é um engano a favor da app (a pessoa
julgou-o um poema que já leu): fica nas contas, e conta-se à parte também.

O que se mede:
  - acertos: um trecho da app marcado P, ou um verdadeiro marcado V;
  - apanhados: a parte dos trechos da app marcada P; falsos alarmes: a parte dos verdadeiros marcada P;
  - d' (sensibilidade, que não depende de a pessoa marcar muitos ou poucos P), com a correção
    log-linear (0,5 a mais em cada contagem);
  - o teste binomial exato, de um lado: a probabilidade de acertar tanto ou mais a responder ao acaso.
"""
import csv
import json
import math
import sys
from collections import defaultdict
from statistics import NormalDist


def p_binomial(k, n):
    """P(X >= k) com X ~ Binomial(n, 1/2)."""
    return sum(math.comb(n, i) for i in range(k, n + 1)) / 2 ** n


def minimo_detetavel(n, alfa=0.05):
    """O menor número de acertos, em n, que já daria p < alfa."""
    for k in range(n + 1):
        if p_binomial(k, n) < alfa:
            return k
    return None


def d_linha(apanhados, n_app, alarmes, n_verd):
    z = NormalDist().inv_cdf
    return z((apanhados + 0.5) / (n_app + 1)) - z((alarmes + 0.5) / (n_verd + 1))


def main():
    chave = {e["trecho"]: e for e in json.load(open(sys.argv[1], encoding="utf-8"))["trechos"]}
    por_leitor = defaultdict(list)
    conhecidos, app_conhecida = [], []  # (leitor, resposta)
    for r in csv.DictReader(open(sys.argv[2], encoding="utf-8")):
        resp = (r.get("resposta") or "").strip().upper()
        if resp not in ("V", "P"):
            continue
        t = int(r["trecho"])
        if t not in chave:
            raise SystemExit(f"trecho {t} não existe na chave")
        cert = (r.get("certeza") or "").strip()
        conhece = bool((r.get("conheco") or "").strip())
        x = (t, resp, int(cert) if cert in ("1", "2", "3") else None, (r.get("porque") or "").strip())
        if conhece and chave[t]["origem"] != "app":
            conhecidos.append((r["leitor"].strip(), x))
            continue
        if conhece:
            app_conhecida.append((r["leitor"].strip(), x))
        por_leitor[r["leitor"].strip()].append(x)
    if not por_leitor:
        raise SystemExit("sem respostas")

    total_ok = total_n = 0
    por_trecho = defaultdict(lambda: [0, 0])  # [marcado P, respostas]
    print("| Leitor | respostas | acertos | apanhados (app marcada P) | falsos alarmes (verdadeiro marcado P) | d' |")
    print("|---|---|---|---|---|---|")
    for leitor, rs in sorted(por_leitor.items()):
        app = [x for x in rs if chave[x[0]]["origem"] == "app"]
        verd = [x for x in rs if chave[x[0]]["origem"] != "app"]
        ap = sum(1 for x in app if x[1] == "P")
        fa = sum(1 for x in verd if x[1] == "P")
        ok = ap + (len(verd) - fa)
        total_ok += ok
        total_n += len(rs)
        for x in rs:
            por_trecho[x[0]][1] += 1
            por_trecho[x[0]][0] += x[1] == "P"
        print(f"| {leitor} | {len(rs)} | {ok} | {ap} de {len(app)} | {fa} de {len(verd)} | "
              f"{d_linha(ap, len(app), fa, len(verd)):.2f} |")

    p = p_binomial(total_ok, total_n)
    k_min = minimo_detetavel(total_n)
    print(f"\nTodos: {total_ok} acertos em {total_n} respostas ({100 * total_ok / total_n:.0f}%). "
          f"Ao acaso, acertar {total_ok} ou mais tem probabilidade p = {p:.3g}.")
    if k_min is not None:
        print(f"Com {total_n} respostas, só a partir de {k_min} acertos ({100 * k_min / total_n:.0f}%) é que p < 0,05.")
    print("Conclusão: " + ("as pessoas distinguem os poemas da app melhor do que ao acaso (p < 0,05)."
                           if p < 0.05 else "não se viu diferença do acaso com estas respostas."))

    print("\nPor trecho (a parte de quem o marcou P):\n")
    print("| Trecho | origem | marcado P |")
    print("|---|---|---|")
    for t in sorted(por_trecho):
        e = chave[t]
        origem = "app" if e["origem"] == "app" else f"{e['autor']}"
        mp, n = por_trecho[t]
        print(f"| {t} | {origem} | {mp} de {n} |")

    certos = [(leitor, x) for leitor, rs in por_leitor.items() for x in rs if x[2] == 3]
    if certos:
        ok3 = sum(1 for _, x in certos if (x[1] == "P") == (chave[x[0]]["origem"] == "app"))
        print(f"\nCom certeza 3: {ok3} acertos em {len(certos)} respostas.")

    if conhecidos:
        okc = sum(1 for _, x in conhecidos if x[1] == "V")
        print(f"\nFora das contas: {len(conhecidos)} respostas sobre trechos verdadeiros que a pessoa já conhecia "
              f"({okc} marcadas V): "
              f"{'; '.join(f'trecho {x[0]}, leitor {leitor}' for leitor, x in sorted(conhecidos, key=lambda c: c[1][0]))}.")
    if app_conhecida:
        print(f"\nTrechos da app que alguém julgou conhecer: {len(app_conhecida)} "
              f"({'; '.join(f'trecho {x[0]}, leitor {leitor}' for leitor, x in app_conhecida)}). Contam nas contas.")

    print("\nO que fez as pessoas marcarem P num trecho da app (o que denuncia o programa):\n")
    for leitor, rs in sorted(por_leitor.items()):
        for t, resp, _, porque in rs:
            if porque and resp == "P" and chave[t]["origem"] == "app":
                print(f"- trecho {t} ({leitor}): {porque}")


if __name__ == "__main__":
    main()
