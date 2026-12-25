"""
Ponto 7, fase 2: de onde vêm os bits a mais do poema no modelo de pares do detetor (o "antigo", sem
custo das raras)? Mesma divisão do analise_pares.py (2/3 das obras treinam, 1/3 testa). Cada passo do
modelo é classificado pela palavra de chegada:
  P = palavra pequena (a lista do detetor), C = outra palavra que o treino viu 2 ou mais vezes,
  R = rara (o treino viu-a menos de 2 vezes; vale <unk>), $ = fim do verso.
    python3 -I decomp.py <corpus.jsonl> <poemas.txt> [<poemas2.txt> ...]
"""
import math, os, random, sys
from collections import Counter, defaultdict
RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "detetor"))
import detetor  # noqa
from texto import PEQUENAS_SET, palavras  # noqa


def main():
    obras = detetor.ler_corpus(sys.argv[1])
    nomes = sorted(obras)
    random.Random(2026).shuffle(nomes)
    corte = len(nomes) * 2 // 3
    treino = [v for o in nomes[:corte] for p in obras[o]["poemas"] for v in p if v.strip()]
    teste = [v for o in nomes[corte:] for p in obras[o]["poemas"] for v in p if v.strip()]
    ids, inv = {}, []

    def toks(v):
        out = []
        for w in palavras(v):
            if w not in ids:
                ids[w] = len(inv); inv.append(w)
            out.append(ids[w])
        return out

    M = detetor.Palavras().treinar([toks(v) for v in treino])

    def medir(versos):
        soma, conta = defaultdict(float), Counter()
        nv = 0
        for v in versos:
            t = toks(v)
            if not t:
                continue
            nv += 1
            s = [M.INICIO] + [w if w in M.voc else M.RARA for w in t] + [M.FIM]
            orig = [M.INICIO] + t + [M.FIM]
            for (x, y), oy in zip(zip(s, s[1:]), orig[1:]):
                pc = (M.n1w.get(y, 0) + 0.5) / (M.N1 + 0.5 * M.Vn)
                cv = M.cv.get(x, 0)
                p = max(M.big.get((x, y), 0) - M.d, 0) / cv + M.d * M.n1v[x] / cv * pc if cv else pc
                if oy == M.FIM:
                    k = "$"
                elif inv[oy] in PEQUENAS_SET:
                    k = "P"
                elif y == M.RARA:
                    k = "R"
                else:
                    k = "C"
                soma[k] += -math.log2(p); conta[k] += 1
        return soma, conta, nv

    ref = medir(teste)
    print(f"treino {len(treino)} versos, teste {len(teste)} versos")
    def linha(nome, r):
        s, c, nv = r
        t = sum(c.values())
        parts = " | ".join(f"{k} {c[k] / t:5.1%} a {s[k] / c[k]:5.2f}" for k in "PCR$" if c[k])
        print(f"{nome:28} {sum(s.values()) / t:5.2f} bits/passo; {t / nv:4.1f} passos/verso | {parts}")
    linha("poesia (teste)", ref)
    for p in sys.argv[2:]:
        app = [v for q in detetor.ler_disfarces(p) for v in q[1:] if v.strip()]
        r = medir(app)
        linha(os.path.basename(p), r)
        s, c, _ = r; sr, cr, _ = ref
        t, tr = sum(c.values()), sum(cr.values())
        mistura = sum((c[k] / t - cr[k] / tr) * sr[k] / cr[k] for k in "PCR$")
        custo = sum(c[k] / t * (s[k] / c[k] - sr[k] / cr[k]) for k in "PCR$" if c[k])
        print(f"{'':28} diferença {sum(s.values()) / t - sum(sr.values()) / tr:+.2f}: mistura {mistura:+.2f}, custo por classe {custo:+.2f}")


if __name__ == "__main__":
    main()
