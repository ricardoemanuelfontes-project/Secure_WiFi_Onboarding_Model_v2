"""
Ponto 7: experiências com as frequências (e, depois, o contexto) das palavras do poema.

Regra destas medições: as obras dividem-se em duas metades, equilibradas por época e tamanho (a
mesma função grupos() do detetor). H1 só dá as contagens ao gerador; H2 só serve ao detetor. O
ponto de partida (o protótipo da 1.8) é medido na mesma divisão.

    python3 -I exp.py dividir <corpus.jsonl> <pasta>
    python3 -I exp.py amostras <pasta> <saida.txt> --modo wordfreq|poesia|ctx [--alfa 0.6] [--lambda 0.05] [--n 300] [--semente 7]
        [--mu 20] [--beta 0.6] [--moldes v5|v6]
"""
import argparse
import json
import os
import random
import sys
from collections import Counter

RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "detetor"))
sys.path.insert(0, os.path.join(RAIZ, "poema"))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import wordfreq  # noqa: E402,F401  (sem ele o verso.py dá outro poema, sem avisar)
import detetor  # noqa: E402
from texto import palavras  # noqa: E402
import verso  # noqa: E402


def dividir(corpus, pasta):
    os.makedirs(pasta, exist_ok=True)
    linhas, tamanho, epoca = [], Counter(), {}
    for l in open(corpus, encoding="utf-8"):
        r = json.loads(l)
        linhas.append((r["obra"], l))
        tamanho[r["obra"]] += len(r["versos"])
        epoca[r["obra"]] = r["epoca"]
    g = detetor.grupos(sorted(tamanho), tamanho, epoca, n=2)
    uni, big = Counter(), Counter()
    with open(os.path.join(pasta, "corpus-H1.jsonl"), "w", encoding="utf-8") as h1, \
            open(os.path.join(pasta, "corpus-H2.jsonl"), "w", encoding="utf-8") as h2:
        for obra, l in linhas:
            (h1 if g[obra] == 0 else h2).write(l)
            if g[obra] == 0:
                for v in json.loads(l)["versos"]:
                    t = ["^"] + [verso.dobra(w) for w in palavras(v)] + ["$"]
                    uni.update(t[1:-1])
                    big.update(f"{a} {b}" for a, b in zip(t, t[1:]))
    json.dump({"uni": uni, "big": big}, open(os.path.join(pasta, "contagens-H1.json"), "w", encoding="utf-8"))
    for k in (0, 1):
        obras = [o for o in g if g[o] == k]
        print(f"H{k + 1}: {len(obras)} obras, {sum(tamanho[o] for o in obras)} versos, "
              f"épocas {dict(Counter(epoca[o] for o in obras))}")
    print(f"contagens de H1: {sum(uni.values())} palavras, {len(uni)} diferentes; {len(big)} pares diferentes")


def amostras(pasta, saida, modo, alfa, lam, n, semente, ctx_mu=None, ctx_beta=0.6, moldes="v5"):
    if moldes == "v6":
        import moldes_v6
    if modo in ("poesia", "ctx"):
        cont = json.load(open(os.path.join(pasta, "contagens-H1.json"), encoding="utf-8"))["uni"]
        total = sum(cont.values())
        from wordfreq import word_frequency

        def frequencia(ws):
            # Frequência na poesia de H1, com um pouco da do português em geral para as que lá não
            # aparecem (sem isso ficavam todas com o mesmo peso mínimo).
            c = sum(cont.get(verso.dobra(w), 0) for w in ws) / total
            wf = sum(word_frequency(w, "pt") for w in ws)
            return max(1, round(((c + lam * wf) / (1 + lam) * 1e6) ** alfa * 100))

        verso.frequencia = frequencia
    else:
        verso.ALFA = alfa
    if moldes == "v6":
        # A v6 tem um caminho só, o mesmo do exportador (pesos iguais, mu e beta da v6).
        assert modo == "ctx" and alfa == 0.0 and ctx_mu == moldes_v6.MU and ctx_beta == moldes_v6.BETA
        F, C = moldes_v6.formato(os.path.join(pasta, "corpus-H1.jsonl"))
    else:
        F = verso.Formato()
    rng = random.Random(semente)
    if ctx_mu is not None:
        import verso_ctx
        if moldes != "v6":
            C = verso_ctx.Contexto(F, os.path.join(pasta, "corpus-H1.jsonl"), mu=ctx_mu, beta=ctx_beta)
        E = verso_ctx.EscritorCtx(F, rng, C, rima=True)
        leitor = lambda p: verso_ctx.ler_ctx(F, C, p)  # noqa: E731
        medida = lambda p: verso_ctx.bits_ctx(F, C, p)  # noqa: E731
    else:
        E = verso.Escritor(F, rng, rima=True)
        leitor = lambda p: verso.ler(F, p)  # noqa: E731

        def medida(p):
            ks = [F.ler.get(verso.dobra(w)) for w in verso.PALAVRA.findall(p)]
            ks = [k for k in ks if k]
            return sum(len(F.cod[k[0]].cod[k[1]]) for k in ks), len(ks)
    bits = {k: F.bits_medios(k) for k in ("N", "A", "VI", "VT")}
    nv = []
    tot = {"bits": 0, "palavras": 0, "bytes": 0, "versos": 0}
    with open(saida, "w", encoding="utf-8") as f:
        for i in range(n):
            nb = verso.tamanho_v5(rng.choice([161, 239, 408, 494]), True)
            dados = bytes(rng.randrange(256) for _ in range(nb))
            p = E.poema(dados)
            assert leitor(p)[:nb] == dados, f"ida e volta falhou no poema {i}"
            versos = sum(1 for x in p.split("\n") if x.strip())
            nv.append(versos)
            b, w = medida(p)
            tot["bits"] += b; tot["palavras"] += w; tot["bytes"] += nb; tot["versos"] += versos - 1
            f.write(f"### n={i} bytes={nb} versos={versos}\n{p}\n\n")
    nv.sort()
    print(f"{modo} moldes={moldes} ({len(F.moldes)}) alfa={alfa} lambda={lam} mu={ctx_mu} beta={ctx_beta}: bits por palavra {', '.join(f'{k} {v:.2f}' for k, v in bits.items())}; "
          f"versos por poema: mediana {nv[len(nv) // 2]} (de {nv[0]} a {nv[-1]})")
    # Medido pelo leitor, no texto: os bits de código de todas as palavras de dados (as do fim, sem
    # dados, também contam) e os bytes de dados por verso (sem o título).
    print(f"medido pelo leitor: {tot['bits'] / tot['palavras']:.2f} bits por palavra de dados, "
          f"{tot['palavras'] / tot['versos']:.2f} palavras de dados por verso, {tot['bytes'] / tot['versos']:.2f} bytes de dados por verso")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("acao", choices=["dividir", "amostras"])
    ap.add_argument("a")
    ap.add_argument("b")
    ap.add_argument("c", nargs="?")
    ap.add_argument("--modo", default="poesia")
    ap.add_argument("--alfa", type=float, default=0.6)
    ap.add_argument("--lambda", dest="lam", type=float, default=0.05)
    ap.add_argument("--n", type=int, default=300)
    ap.add_argument("--semente", type=int, default=7)
    ap.add_argument("--mu", type=int, default=20)
    ap.add_argument("--beta", type=float, default=0.6)
    ap.add_argument("--moldes", choices=["v5", "v6"], default="v5")
    a = ap.parse_args()
    if a.acao == "dividir":
        dividir(a.a, a.b)
    else:
        amostras(a.a, a.b, a.modo, a.alfa, a.lam, a.n, a.semente,
                 ctx_mu=a.mu if a.modo == "ctx" else None, ctx_beta=a.beta, moldes=a.moldes)


if __name__ == "__main__":
    main()
