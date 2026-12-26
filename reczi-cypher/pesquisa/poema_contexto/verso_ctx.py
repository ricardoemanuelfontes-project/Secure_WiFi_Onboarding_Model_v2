"""
Ponto 7, experiência E2: cada palavra de dados escolhida pelo contexto (a palavra antes dela no verso).

O código de Huffman de cada palavra passa a depender da chave do token que a antecede no verso:
- início do verso: "^";
- um determinante (o, a, os, aquela, numa...): a classe (tipo, número), porque a forma dele depende do
  substantivo que vem a seguir e que ainda não foi escolhido. As classes juntam os pares que partilham
  formas sem acentos ("a" de "o" e "à" de "ao"; "cada" no singular e no plural);
- uma palavra de dados: o seu lema (o escritor sabe-o antes de saber a forma);
- outra palavra: ela própria, sem acentos.

Pesos (inteiros, sem arredondamentos no fim): w(l | c) = round(10 * n(c, l) ** beta) * S + 10 * mu * U(l),
com n(c, l) as vezes que o lema l vem a seguir à chave c nas obras de H1, U(l) o peso da E1 (a
frequência na poesia de H1) e S a soma dos U da lista. É um alisamento de Dirichlet: com mu grande
volta-se à E1.

O leitor faz o mesmo verso a verso, só com o texto: não precisa do molde.
"""
import json
import os
import sys
from collections import defaultdict

RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "poema"))
import wordfreq  # noqa: E402,F401  (sem ele o verso.py dá outro poema, sem avisar)
import verso  # noqa: E402
from verso import DET, PALAVRA, Arvore, dobra, huffman  # noqa: E402


def formas(F, k, e):
    if k == "N":
        return [e["sg"], e["pl"]]
    if k == "A":
        return list(e["f"])
    if k.startswith("R:"):
        return [e["lema"]]
    return [e["f"][t] for t in F.tempos]


class Contexto:
    def __init__(self, F, h1_jsonl, mu=20, beta=0.6):
        self.F, self.mu, self.beta = F, mu, beta
        # Classes dos determinantes (union-find sobre (tipo, número) que partilham formas sem acentos).
        pai = {}

        def raiz(x):
            while pai.setdefault(x, x) != x:
                x = pai[x]
            return x

        dono = defaultdict(set)
        for t, fs in DET.items():
            for j, f in enumerate(fs):
                dono[dobra(f)].add((t, "p" if j >= 2 else "s"))
        for chaves in dono.values():
            cs = sorted(chaves)
            for c in cs[1:]:
                a, b = raiz(cs[0]), raiz(c)
                if a != b:
                    pai[max(a, b)] = min(a, b)
        self.det_forma = {f: ("D",) + raiz(sorted(cs)[0]) for f, cs in dono.items()}
        self.det_tipo = {k: ("D",) + raiz(k) for cs in dono.values() for k in cs}
        # Listas e pesos de base (os da E1, que o Formato já calculou com o verso.frequencia de agora).
        self.listas = dict(F.listas)
        self.listas.update({"R:" + c: v for c, v in F.rimas.items()})
        self.U = {k: [verso.frequencia(formas(F, k, e)) for e in v] for k, v in self.listas.items()}
        self.S = {k: sum(u) for k, u in self.U.items()}
        # Contagens de H1: n[chave][(lista, índice)].
        self.n = defaultdict(lambda: defaultdict(int))
        for linha in open(h1_jsonl, encoding="utf-8"):
            for v in json.loads(linha)["versos"]:
                prev = "^"
                for w in PALAVRA.findall(v):
                    d = dobra(w)
                    k = F.ler.get(d)
                    if k:
                        self.n[prev][k] += 1
                        prev = ("L",) + k
                    else:
                        prev = self.chave(d)
        self.cache = {}

    def chave(self, d):
        """A chave de um token que não é palavra de dados (já sem acentos)."""
        return self.det_forma.get(d, d)

    def codigo(self, k, c):
        """O código da lista k depois da chave c."""
        x = self.cache.get((k, c))
        if x is None:
            n = self.n.get(c, {})
            S, U, mu, beta = self.S[k], self.U[k], self.mu, self.beta
            pesos = [round(10 * n.get((k, i), 0) ** beta) * S + 10 * mu * U[i] for i in range(len(U))]
            x = self.cache[(k, c)] = Arvore(huffman(pesos))
        return x


class EscritorCtx(verso.Escritor):
    """O Escritor do protótipo, com a escolha de cada palavra de dados pelo contexto."""

    def __init__(self, F, rng, ctx, rima=False):
        super().__init__(F, rng, rima=rima)
        self.ctx = ctx

    def verso(self, bits, molde, tema, fim_rima=None):
        F, rng, ctx = self.F, self.rng, self.ctx
        nomes = {}
        for f in molde:
            if f.tipo == "N" and f.ref not in nomes:
                nomes[f.ref] = {"n": f.extra or ("p" if rng.random() < 0.28 else "s")}
        tn = rng.choice(F.temas[tema]["nomes"])
        nomes["T"] = {"n": "s", "g": tn["g"], "txt": tn["sg"]}
        ult_n = max((i for i, f in enumerate(molde) if f.tipo == "N"), default=None)
        # A rima forçada é sempre no singular: tem de se saber ANTES das chaves (o determinante e os
        # verbos que concordam com ela já dependem do número). Encontrado pela ida e volta.
        if fim_rima and ult_n is not None:
            nomes[molde[ult_n].ref]["n"] = "s"
        # As trocas de determinante ("o" → "aquele") decidem-se antes: mudam a chave do que vem depois.
        dets = {k: self._outro_det(molde, k, f.extra) for k, f in enumerate(molde) if f.tipo == "D"}
        # Sem artigo (v6): None = o determinante não se escreve, e a chave fica a do que vem antes.
        dets = {k: self._sem_artigo(molde, k, d, nomes) for k, d in dets.items()}
        out, prev = [], "^"
        for i, f in enumerate(molde):
            if f.tipo == "N":
                d = nomes[f.ref]
                if fim_rima and i == ult_n:
                    k = "R:" + fim_rima
                    idx = ctx.codigo(k, prev).ler(bits)
                    e = F.rimas[fim_rima][idx]
                    d.update(g=e["g"], n="s", txt=e["lema"])
                else:
                    k = "N"
                    idx = ctx.codigo(k, prev).ler(bits)
                    e = F.listas["N"][idx]
                    d.update(g=e["g"], txt=e["pl"] if d["n"] == "p" else e["sg"])
                out.append(("N", f.ref))
                prev = ("L", k, idx)
            elif f.tipo == "A":
                idx = ctx.codigo("A", prev).ler(bits)
                out.append(("A", F.listas["A"][idx]))
                prev = ("L", "A", idx)
            elif f.tipo == "V":
                k = "V" + f.extra[0]
                idx = ctx.codigo(k, prev).ler(bits)
                out.append(("V", F.listas[k][idx]))
                prev = ("L", k, idx)
            else:
                out.append((f.tipo, None))
                if f.tipo == "D":
                    if dets[i] is not None:
                        n = nomes[f.ref]["n"] if f.ref in nomes else "s"
                        prev = ctx.det_tipo[(dets[i], n)]
                elif f.tipo == "T":
                    prev = self._chave_txt(nomes["T"]["txt"], prev)
                elif f.tipo == "M":
                    v, t = f.extra
                    prev = self._chave_txt(self._molde_verbo(v, t, f.ref, nomes), prev)
                else:
                    prev = self._chave_txt(f.txt, prev)
        self._nomes = {d["txt"] for r, d in nomes.items() if r != "T" and "txt" in d}
        pal = []
        for k, (f, (_, e)) in enumerate(zip(molde, out)):
            if f.tipo == "N":
                pal.append(nomes[f.ref]["txt"])
            elif f.tipo == "T":
                pal.append(nomes["T"]["txt"])
            elif f.tipo == "A":
                d = nomes[f.ref]
                pal.append(e["f"][(0 if d["g"] == "m" else 1) + (2 if d["n"] == "p" else 0)])
            elif f.tipo == "D":
                if dets[k] is None:
                    continue
                d = nomes[f.ref]
                pal.append(self._det(dets[k], d["g"], d["n"]))
            elif f.tipo == "V":
                pal.append(e["f"][self._tempo(f, nomes)])
            elif f.tipo == "M":
                v, t = f.extra
                pal.append(self._molde_verbo(v, t, f.ref, nomes))
            else:
                pal.append(f.txt)
        return pal

    def _sem_artigo(self, molde, k, d, nomes):
        """Na v5 o determinante escreve-se sempre (a v6 muda isto)."""
        return d

    def _chave_txt(self, txt, prev):
        """A chave do último token de um texto fixo (se não tiver palavras, fica a anterior)."""
        ws = PALAVRA.findall(txt)
        if not ws:
            return prev
        d = dobra(ws[-1])
        k = self.F.ler.get(d)
        return ("L",) + k if k else self.ctx.chave(d)


def ler_ctx(F, ctx, texto):
    bits = []
    for linha in texto.split("\n"):
        prev = "^"
        for w in PALAVRA.findall(linha):
            d = dobra(w)
            k = F.ler.get(d)
            if k:
                bits.append(ctx.codigo(k[0], prev).cod[k[1]])
                prev = ("L",) + k
            else:
                prev = ctx.chave(d)
    b = "".join(bits)
    return bytes(int(b[i:i + 8], 2) for i in range(0, len(b) - 7, 8))


def bits_ctx(F, ctx, texto):
    """(bits de código, palavras de dados) do texto, lidos como o leitor os lê."""
    b = n = 0
    for linha in texto.split("\n"):
        prev = "^"
        for w in PALAVRA.findall(linha):
            d = dobra(w)
            k = F.ler.get(d)
            if k:
                b += len(ctx.codigo(k[0], prev).cod[k[1]])
                n += 1
                prev = ("L",) + k
            else:
                prev = ctx.chave(d)
    return b, n
