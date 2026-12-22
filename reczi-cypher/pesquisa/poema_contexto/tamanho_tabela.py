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

# Tamanho (estimativa da ordem de grandeza; o formato da app não está desenhado). Duas formas:
# texto (uma linha por contexto) e binário simples (chave com o tamanho à frente; por par, a lista e
# o índice e a contagem em varint). Com e sem gzip.
import gzip, struct


def varint(x):
    out = bytearray()
    while True:
        b = x & 0x7F
        x >>= 7
        out.append(b | (0x80 if x else 0))
        if not x:
            return bytes(out)


listas = sorted({k[0] for v in C.n.values() for k in v})
lid = {l: i for i, l in enumerate(listas)}
for minimo in (1, 2):
    linhas, binario, nctx, npar = [], bytearray(), 0, 0
    for c, v in C.n.items():
        itens = sorted((k, x) for k, x in v.items() if x >= minimo)
        if not itens:
            continue
        nctx += 1
        npar += len(itens)
        ck = c if isinstance(c, str) else "|".join(map(str, c))
        linhas.append(ck + "\t" + " ".join(f"{lid[k[0]]}:{k[1]}:{x}" for k, x in itens))
        b = ck.encode("utf-8")
        binario += varint(len(b)) + b + varint(len(itens))
        for (l, i), x in itens:
            binario += varint(lid[l]) + struct.pack(">H", i) + varint(x)
    texto = "\n".join(linhas).encode("utf-8")
    print(f"pares vistos pelo menos {minimo} vez(es): {npar} pares em {nctx} contextos; "
          f"texto {len(texto) / 1024:.0f} KB (gzip {len(gzip.compress(texto, 9)) / 1024:.0f} KB); "
          f"binário {len(binario) / 1024:.0f} KB (gzip {len(gzip.compress(bytes(binario), 9)) / 1024:.0f} KB)")
