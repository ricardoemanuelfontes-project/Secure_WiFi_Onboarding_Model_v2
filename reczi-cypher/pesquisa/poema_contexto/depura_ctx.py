import os, random, sys, json
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import exp  # noqa: F401  (põe os caminhos)
import verso, verso_ctx
from verso import PALAVRA, dobra
cont = json.load(open("div/contagens-H1.json", encoding="utf-8"))["uni"]
total = sum(cont.values())
from wordfreq import word_frequency
def frequencia(ws):
    c = sum(cont.get(dobra(w), 0) for w in ws) / total
    wf = sum(word_frequency(w, "pt") for w in ws)
    return max(1, round(((c + 0.05 * wf) / 1.05 * 1e6) ** 0.6 * 100))
verso.frequencia = frequencia
F = verso.Formato()
C = verso_ctx.Contexto(F, "div/corpus-H1.jsonl", mu=20, beta=0.6)
rng = random.Random(7)
class E(verso_ctx.EscritorCtx):
    traco = []
    def verso(self, bits, molde, tema, fim_rima=None):
        self._t = []
        orig = C.codigo
        def cod(k, c, _o=orig):
            self._t.append((k, c))
            return _o(k, c)
        C.codigo = cod
        try:
            pal = super().verso(bits, molde, tema, fim_rima)
        finally:
            C.codigo = orig
        self._por_id = getattr(self, "_por_id", {})
        self._por_id[id(pal)] = (list(self._t), list(pal))
        return pal
    def _fim(self, pal, ultimo):
        E.traco.append(self._por_id[id(pal)])
        return super()._fim(pal, ultimo)
W = E(F, rng, C, rima=True)
nb = verso.tamanho_v5(rng.choice([161, 239, 408, 494]), True)
dados = bytes(rng.randrange(256) for _ in range(nb))
p = W.poema(dados)
linhas = [l for l in p.split("\n")[1:] if l.strip()]
for n, (l, (t, pal)) in enumerate(zip(linhas, E.traco)):
    prev = "^"; lt = []
    for w in PALAVRA.findall(l):
        d = dobra(w); k = F.ler.get(d)
        if k:
            lt.append((k[0], prev)); prev = ("L",) + k
        else:
            prev = C.chave(d)
    if lt != t:
        print("verso", n, repr(l)); print(" fichas:", pal); print(" escritor:", t); print(" leitor:  ", lt); break
else:
    print("todos os versos iguais:", len(linhas), len(E.traco))
