"""
Candidatos para as listas do poema: etiqueta a poesia do corpus com o spaCy (pt_core_news_sm) e
conta substantivos (com género), adjetivos e verbos (com quantas vezes levam complemento direto).
Cada forma que o poema geraria (plural, feminino, conjugações) tem de existir no português escrito
(wordfreq): assim caem os verbos irregulares e os plurais errados. A escolha final é à mão.

    venv/bin/python -I candidatos.py <corpus.jsonl> <saida.json>
"""
import json
import os
import sys
from collections import Counter, defaultdict

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from verso import conjugar, dobra, formas_adj, plural  # noqa: E402


def main():
    import spacy
    from wordfreq import word_frequency
    nlp = spacy.load("pt_core_news_sm", disable=["ner"])
    linhas = []
    for x in open(sys.argv[1], encoding="utf-8"):
        r = json.loads(x)
        linhas.append(" ".join(v for v in r["versos"] if v))
    nomes, adjs, verbos, obj = Counter(), Counter(), Counter(), Counter()
    genero = defaultdict(Counter)
    for doc in nlp.pipe(linhas, batch_size=64):
        for t in doc:
            w = t.text.lower()
            if not w.isalpha():
                continue
            if t.pos_ == "NOUN" and "Sing" in t.morph.get("Number"):
                g = t.morph.get("Gender")
                if g:
                    nomes[w] += 1
                    genero[w][g[0]] += 1
            elif t.pos_ == "ADJ" and t.morph.get("Gender") == ["Masc"] and t.morph.get("Number") == ["Sing"]:
                adjs[w] += 1
            elif t.pos_ == "VERB":
                lema = t.lemma_.lower()
                if lema.endswith(("ar", "er", "ir")):
                    verbos[lema] += 1
                    if any(c.dep_ == "obj" for c in t.children):
                        obj[lema] += 1

    def existe(ws, minimo=3e-7):
        return all(word_frequency(w, "pt") >= minimo for w in ws)

    out = {"N": [], "A": [], "V": []}
    for w, c in nomes.most_common():
        if c < 4 or len(w) < 3:
            continue
        g = genero[w].most_common(1)[0][0]
        if genero[w][g] < 0.85 * sum(genero[w].values()):
            continue
        try:
            pl = plural(w)
        except ValueError:
            continue
        if existe([w, pl]):
            out["N"].append([w, "m" if g == "Masc" else "f", pl, c, word_frequency(w, "pt")])
    for w, c in adjs.most_common():
        if c < 3 or len(w) < 3:
            continue
        try:
            f = formas_adj(w)
        except ValueError:
            continue
        if existe(f):
            out["A"].append([w, f, c, word_frequency(w, "pt")])
    for v, c in verbos.most_common():
        if c < 4:
            continue
        try:
            f = conjugar(v)
        except ValueError:
            continue
        if existe([f[k] for k in ("p1s", "p3s", "p3p", "e1s", "e3s", "i3s", "s3s", "ger")], 1e-7):
            out["V"].append([v, round(obj[v] / c, 2), c, word_frequency(v, "pt")])
    json.dump(out, open(sys.argv[2], "w", encoding="utf-8"), ensure_ascii=False, indent=0)
    print({k: len(v) for k, v in out.items()})


if __name__ == "__main__":
    main()
