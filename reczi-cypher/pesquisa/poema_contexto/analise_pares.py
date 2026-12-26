"""
Ponto 7, passo 1: onde é que o modelo de pares do detetor encontra a surpresa no poema?

Treina o modelo de pares de palavras do detetor (o mesmo código: detetor.Palavras) em 2/3 das obras
do corpus e mede, no 1/3 que sobra e nos poemas do protótipo, a surpresa média de cada par
(bits, -log2 p), separada pelo tipo das duas palavras:
  D = palavra de dados (uma forma das listas do poema), L = palavra dos moldes (literal),
  O = outra, ^ = início do verso, $ = fim do verso.

    python3 -I analise_pares.py <corpus.jsonl> <poemas.txt> [--semente 2026]
"""
import argparse
import math
import os
import random
import sys
from collections import Counter, defaultdict

RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "detetor"))
sys.path.insert(0, os.path.join(RAIZ, "poema"))
import wordfreq  # noqa: E402,F401  (sem ele o verso.py dá outro poema, sem avisar)
import detetor  # noqa: E402
from texto import palavras  # noqa: E402
import verso  # noqa: E402


def classes(F):
    """As formas de dados (o dicionário de leitura do poema) e as palavras dos moldes."""
    return set(F.ler), set(F.literais)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("corpus")
    ap.add_argument("poemas")
    ap.add_argument("--semente", type=int, default=2026)
    a = ap.parse_args()
    F = verso.Formato()
    dados, lit = classes(F)
    obras = detetor.ler_corpus(a.corpus)
    nomes = sorted(obras)
    random.Random(a.semente).shuffle(nomes)
    corte = len(nomes) * 2 // 3
    treino = [v for o in nomes[:corte] for p in obras[o]["poemas"] for v in p if v.strip()]
    teste = [v for o in nomes[corte:] for p in obras[o]["poemas"] for v in p if v.strip()]
    app = [v for p in detetor.ler_disfarces(a.poemas) for v in p[1:] if v.strip()]  # sem o título
    ids, inv = {}, []

    def toks(v):
        out = []
        for w in palavras(v):
            if w not in ids:
                ids[w] = len(inv)
                inv.append(w)
            out.append(ids[w])
        return out

    M = detetor.Palavras().treinar([toks(v) for v in treino])

    def cl(t):
        if t == M.INICIO:
            return "^"
        if t == M.FIM:
            return "$"
        w = verso.dobra(inv[t])
        return "D" if w in dados else ("L" if w in lit else "O")

    def medir(versos):
        soma, conta = defaultdict(float), Counter()
        piores = Counter()
        for v in versos:
            t = toks(v)
            s = [M.INICIO] + [w if w in M.voc else M.RARA for w in t] + [M.FIM]
            orig = [M.INICIO] + t + [M.FIM]
            for (x, y), (ox, oy) in zip(zip(s, s[1:]), zip(orig, orig[1:])):
                pc = (M.n1w.get(y, 0) + 0.5) / (M.N1 + 0.5 * M.Vn)
                cv = M.cv.get(x, 0)
                p = max(M.big.get((x, y), 0) - M.d, 0) / cv + M.d * M.n1v[x] / cv * pc if cv else pc
                b = -math.log2(p)
                k = cl(ox) + cl(oy)
                soma[k] += b
                conta[k] += 1
                if k == "DD" or k == "LD":
                    piores[(inv[ox] if ox >= 0 else "^", inv[oy] if oy >= 0 else "$")] += b
        return soma, conta, piores

    sr, cr, _ = medir(teste)
    sa, ca, piores = medir(app)
    tr, ta = sum(cr.values()), sum(ca.values())
    print(f"treino: {len(treino)} versos; teste: {len(teste)} versos; protótipo: {len(app)} versos")
    print(f"surpresa média por par: poesia {sum(sr.values()) / tr:.2f} bits, protótipo {sum(sa.values()) / ta:.2f} bits\n")
    print("tipo | parte dos pares (poesia / protótipo) | surpresa média (poesia / protótipo) | contribuição para a diferença")
    linhas = []
    for k in sorted(set(cr) | set(ca)):
        pr, pa = cr[k] / tr, ca[k] / ta
        mr = sr[k] / cr[k] if cr[k] else float("nan")
        ma = sa[k] / ca[k] if ca[k] else float("nan")
        contrib = sa[k] / ta - sr[k] / tr
        linhas.append((contrib, k, pr, pa, mr, ma))
    for contrib, k, pr, pa, mr, ma in sorted(linhas, reverse=True):
        print(f"{k:3} | {pr:6.1%} / {pa:6.1%} | {mr:5.2f} / {ma:5.2f} | {contrib:+.3f}")
    # Só a surpresa de cada par (com a mistura de tipos do protótipo): quanto desceria a média do
    # protótipo se cada tipo de par tivesse a surpresa média que tem na poesia.
    so = sum((ca[k] / ta) * (sa[k] / ca[k] - sr[k] / cr[k]) for k in ca if cr[k])
    print(f"\nsó a surpresa de cada par (mistura do protótipo): {so:+.2f} bits por par")
    for k in sorted(ca, key=lambda k: -(ca[k] / ta) * ((sa[k] / ca[k]) - (sr[k] / cr[k] if cr[k] else 0))):
        if cr[k]:
            print(f"  {k}: {(ca[k] / ta) * (sa[k] / ca[k] - sr[k] / cr[k]):+.3f}")
    print("\nos 25 pares (D ou L seguido de D) que mais bits somam no protótipo:")
    for (x, y), b in piores.most_common(25):
        print(f"  {x} {y}: {b:.0f} bits")


if __name__ == "__main__":
    main()
