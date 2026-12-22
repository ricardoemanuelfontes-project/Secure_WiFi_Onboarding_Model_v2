import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import exp  # noqa: F401  (caminhos)
import json, verso, verso_ctx
from verso import dobra
from wordfreq import word_frequency
cont = json.load(open("div/contagens-H1.json", encoding="utf-8"))["uni"]
total = sum(cont.values())
def frequencia(ws):
    c = sum(cont.get(dobra(w), 0) for w in ws) / total
    wf = sum(word_frequency(w, "pt") for w in ws)
    return max(1, round(((c + 0.05 * wf) / 1.05 * 1e6) ** 0.6 * 100))
verso.frequencia = frequencia
F = verso.Formato()
C = verso_ctx.Contexto(F, "div/corpus-H1.jsonl", mu=20, beta=0.6)
pares = sum(len(v) for v in C.n.values())
ctxs = len(C.n)
uma = sum(1 for v in C.n.values() for c in v.values() if c == 1)
print(f"contextos: {ctxs}; pares (contexto, palavra) com contagem > 0: {pares}; dos quais vistos uma só vez: {uma}")
for minimo in (2, 3, 5):
    p = sum(1 for v in C.n.values() for c in v.values() if c >= minimo)
    print(f"  só os vistos pelo menos {minimo} vezes: {p}")
