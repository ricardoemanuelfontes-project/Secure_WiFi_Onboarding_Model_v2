"""
Detetor do disfarce em poema: quanto se distinguem os poemas de um disfarce de poesia portuguesa
verdadeira, e a partir de quantos versos.

    python3 -I detetor.py <corpus.jsonl> <poemas.txt> [--nome NOME] [--json saida.json] [--neural cache.jsonl ...]

<poemas.txt>: poemas separados por linhas "### ..." (o que AmostrasPoemaTest escreve; um protótipo
de poema novo só tem de escrever o mesmo formato).

Também serve para a conversa (ponto 17, ../conversa_disfarce): o corpus são frases de legendas e os
"versos" são frases. Com --listas-ficheiro, quem tem a app usa o vocabulário escrito nesse ficheiro
(o do gerador) em vez das listas do poema; com --ks escolhem-se os tamanhos das janelas. Sem estas
opções, o detetor faz o mesmo que fazia.

Os adversários dão cada um uma nota a um texto (quanto mais alta, mais desconfiam):

- Sem conhecer a app (só sabem como é a poesia portuguesa):
  palavras pequenas, pontuação, moldes repetidos, rima, métrica, modelo de linguagem de letras,
  modelo de linguagem de palavras, e "todos juntos" (dispara se algum achar o texto raro).
  Com --neural (os bits por verso que o neural.py mediu), também um modelo de linguagem neural
  pré-treinado; corre só nos poemas que estão nessas medições.
  Com --fortes (1.9): o modelo de palavras com custo para as palavras raras, e os modelos de
  linguagem e o "todos juntos" também para os dois lados (apanham texto previsível demais).
  Com --normal-demais (1.14): alarmes só para o lado de baixo (o texto previsível ou típico demais),
  para cada modelo de linguagem, para o perfil das palavras pequenas, e todos juntos (Fisher).
- Com exemplos da app: um classificador treinado com poemas da app e poesia verdadeira.
- Com a app: as listas de palavras do poema (Poem.kt, ou com --listas cancioneiro as do poema da
  1.8: as palavras de dados e as dos moldes, tiradas do protótipo em ../poema).

Medida: o alarme é afinado para disparar em 1% dos textos verdadeiros, numa parte do corpus que não
serviu para treinar; mede-se que parte dos disfarces apanha, quantos falsos alarmes dá de facto
noutra parte do corpus, e a AUC (0,5 = ao calhas, 1 = separa tudo). As obras (livros, e cada
heterónimo do Pessoa) vão para 3 grupos: um treina, outro afina o alarme, o terceiro mede. Roda 3
vezes e faz-se a média.
"""
import argparse
import hashlib
import json
import math
import os
import random
import re
import sys
from collections import Counter

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from texto import PEQUENAS, PEQUENAS_SET, palavras, rima, sem_acentos, silabas  # noqa: E402

AQUI = os.path.dirname(os.path.abspath(__file__))
POEM_KT = os.path.join(AQUI, "..", "..", "core", "src", "main", "kotlin", "app", "reczi", "pgp", "core", "Poem.kt")
KS = [1, 2, 4, 8, 16, 32, "inteiro"]
ALARME = 0.01

GENERICOS = ["pequenas", "densidade", "pontuacao", "moldes", "rima", "metrica", "letras", "palavras"]
NOMES = {
    "pequenas": "Perfil das palavras pequenas (de, a, não, é...)",
    "densidade": "Poucas palavras pequenas",
    "pontuacao": "Pontuação que nunca aparece (! ? ; : … —)",
    "moldes": "Moldes de verso repetidos",
    "rima": "Falta de rima",
    "metrica": "Falta de métrica",
    "letras": "Modelo de linguagem (letras)",
    "palavras": "Modelo de linguagem (palavras)",
    "palavras_raras": "Modelo de linguagem (palavras), com custo para as palavras raras",
    "neural": "Modelo de linguagem neural (Qwen2.5-0.5B), longe do normal para os dois lados",
    "letras±": "Modelo de linguagem (letras), longe do normal para os dois lados",
    "palavras±": "Modelo de linguagem (palavras), longe do normal para os dois lados",
    "palavras_raras±": "Modelo de linguagem (palavras, com custo das raras), para os dois lados",
    "juntos": "Todos os anteriores juntos (Fisher)",
    "juntos±": "Todos juntos, cada um para os dois lados (Fisher)",
    "treinado": "Classificador treinado com poemas da app",
    "letras↓": "Modelo de linguagem (letras), previsível demais",
    "palavras↓": "Modelo de linguagem (palavras), previsível demais",
    "palavras_raras↓": "Modelo de linguagem (palavras, com custo das raras), previsível demais",
    "pequenas↓": "Perfil das palavras pequenas, perto demais da média",
    "juntos↓": "Normal demais em tudo ao mesmo tempo (Fisher, só o lado de baixo)",
    "listas": "Quem tem a app (listas do Poem.kt)",
}


# ---------------------------------------------------------------------------------------------
# Leitura

def ler_corpus(path):
    obras = {}
    for linha in open(path, encoding="utf-8"):
        r = json.loads(linha)
        obras.setdefault(r["obra"], {"epoca": r["epoca"], "poemas": []})["poemas"].append(r["versos"])
    return obras


def ler_disfarces(path):
    poemas, atual = [], None
    for linha in open(path, encoding="utf-8"):
        linha = linha.rstrip("\n")
        if linha.startswith("### "):
            if atual:
                poemas.append(atual)
            atual = []
        elif atual is not None:
            atual.append(linha.strip())
    if atual:
        poemas.append(atual)
    out = []
    for p in poemas:
        while p and not p[-1]:
            p.pop()
        while p and not p[0]:
            p.pop(0)
        out.append(p)
    return out


def listas_do_cancioneiro():
    """Todas as palavras que o poema da 1.8 escreve: as formas das listas e as dos moldes, sem acentos."""
    try:
        import wordfreq  # noqa: F401
    except ImportError:
        sys.exit("--listas cancioneiro precisa do wordfreq (sem ele o verso.py monta outras listas, que não são as da app).")
    sys.path.insert(0, os.path.join(AQUI, "..", "poema"))
    import verso  # noqa: E402
    F = verso.Formato()
    return set(F.ler) | set(F.literais)


def listas_da_app():
    """Palavras das listas e de ligação do Poem.kt, sem acentos (como o Poem.read as compara)."""
    src = open(POEM_KT, encoding="utf-8").read()
    ws = set()
    for nome in ("NOUNS", "ADJECTIVES", "VERBS"):
        m = re.search(rf'val {nome}: List<String> = """(.*?)"""', src, re.S)
        ws |= {sem_acentos(w.lower()) for w in m.group(1).split()}
    m = re.search(r"val FILLERS = setOf\((.*?)\)", src, re.S)
    ws |= set(re.findall(r'"(\w+)"', m.group(1)))
    return ws


# ---------------------------------------------------------------------------------------------
# Cada verso, medido uma vez

FIM = ["nada", ",", ".", ";", ":", "!", "?", "…", "—"]
DENTRO = [",", ";", ":", "!", "?", "…", "—", "aspas", "parenteses", "maiusculas"]
_RAW = re.compile(r"[A-Za-zÀ-ÖØ-öø-ÿ]+")


def pontuacao(linha):
    s = linha.replace("...", "…").replace("--", "—").rstrip()
    s2 = s.rstrip("»\"”’')] ")
    u = s2[-1:]
    if u == "…":
        fim = "…"
    elif u in ("!", "?"):
        fim = "?" if "?" in s2[-2:] else "!"
    elif u in (",", ".", ";", ":"):
        fim = u
    elif u in ("—", "-"):
        fim = "—"
    else:
        fim = "nada"
    c = Counter()
    for ch in s:
        if ch in ",;:!?…—":
            c[ch] += 1
        elif ch in "«»\"“”":
            c["aspas"] += 1
        elif ch in "()":
            c["parenteses"] += 1
    c["—"] += s.count(" - ")
    if fim in c and fim != "nada":
        c[fim] -= 1
    raw = _RAW.findall(linha)
    c["maiusculas"] = sum(1 for w in raw[1:] if w[0].isupper())
    return FIM.index(fim), [c[k] for k in DENTRO]


class Versos:
    """Tabela de todos os versos (da poesia e dos disfarces), com o que cada medida precisa."""

    def __init__(self, listas):
        self.listas = listas
        self.fw_i = {w: i for i, w in enumerate(PEQUENAS)}
        self.F = len(PEQUENAS) + 1
        self.ids_esq, self.ids_rima, self.ids_pal = {}, {}, {}
        self.cols = {k: [] for k in ("fim", "dentro", "esq", "rima", "ult", "sil", "ntok", "app", "fw", "tok", "txt", "nb", "nl")}
        self.gen = list(GENERICOS)

    def _id(self, d, x):
        return d.setdefault(x, len(d))

    def junta(self, linha, nb=0.0, nl=0):
        tok = palavras(linha)
        fw = Counter(self.fw_i.get(w, self.F - 1) for w in tok)
        fim, dentro = pontuacao(linha)
        c = self.cols
        c["fim"].append(fim)
        c["dentro"].append(dentro)
        c["esq"].append(self._id(self.ids_esq, tuple(w if w in PEQUENAS_SET else "_" for w in tok)) if len(tok) >= 3 else -1)
        r = rima(tok[-1]) if tok else None
        c["rima"].append(self._id(self.ids_rima, r) if r else -1)
        c["ult"].append(self._id(self.ids_pal, tok[-1]) if tok else -1)
        c["sil"].append(silabas(tok))
        c["ntok"].append(len(tok))
        c["app"].append(sum(1 for w in tok if sem_acentos(w) in self.listas))
        c["fw"].append(fw)
        c["tok"].append([self._id(self.ids_pal, w) for w in tok])
        c["txt"].append(" ".join(tok))
        c["nb"].append(nb)
        c["nl"].append(nl)
        return len(c["fim"]) - 1

    def fecha(self):
        c = self.cols
        n = len(c["fim"])
        self.FW = np.zeros((n, self.F), dtype=np.int16)
        for i, fw in enumerate(c["fw"]):
            for j, v in fw.items():
                self.FW[i, j] = v
        self.FIM = np.array(c["fim"], dtype=np.int8)
        self.DENTRO = np.array(c["dentro"], dtype=np.int16)
        for k in ("esq", "rima", "ult", "sil", "ntok", "app"):
            setattr(self, k.upper(), np.array(c[k], dtype=np.int32))
        self.TOK, self.TXT = c["tok"], c["txt"]
        self.NB, self.NL = np.array(c["nb"], dtype=np.float64), np.array(c["nl"], dtype=np.int32)
        del c["fw"]


# ---------------------------------------------------------------------------------------------
# Modelos de linguagem

class Letras:
    """Modelo de letras de ordem n, com interpolação de Witten-Bell."""

    def __init__(self, n=5):
        self.n = n

    def treinar(self, textos):
        n = self.n
        self.c = [Counter() for _ in range(n)]
        self.tot = [Counter() for _ in range(n)]
        self.tipos = [Counter() for _ in range(n)]
        alfabeto = set()
        for t in textos:
            s = "\x02" * (n - 1) + t + "\x03"
            for i in range(n - 1, len(s)):
                ch = s[i]
                alfabeto.add(ch)
                for o in range(n):
                    ctx = s[i - o:i]
                    k = ctx + ch
                    if self.c[o][k] == 0:
                        self.tipos[o][ctx] += 1
                    self.c[o][k] += 1
                    self.tot[o][ctx] += 1
        self.V = len(alfabeto) + 1
        return self

    def logp(self, t):
        n = self.n
        s = "\x02" * (n - 1) + t + "\x03"
        lp = 0.0
        for i in range(n - 1, len(s)):
            ch, p = s[i], 1.0 / self.V
            for o in range(n):
                ctx = s[i - o:i]
                tot = self.tot[o].get(ctx, 0)
                if not tot:
                    break
                ty = self.tipos[o][ctx]
                p = (self.c[o].get(ctx + ch, 0) + ty * p) / (tot + ty)
            lp += math.log2(p)
        return lp, len(s) - (n - 1)


class Palavras:
    """Modelo de pares de palavras, com Kneser-Ney interpolado (palavras raras → <unk>)."""

    INICIO, FIM, RARA = -1, -2, -3  # as palavras são os ids da tabela de versos

    def treinar(self, toks):
        cont = Counter(w for t in toks for w in t)
        self.voc = {w for w, c in cont.items() if c >= 2}
        # Para o adversário com custo das raras (--fortes): o <unk> junta todas as palavras raras num só
        # símbolo e não diz QUAL é. Sem custo, um texto com palavras que a poesia não usa parece mais
        # normal (encontrado no ponto 7, na 1.9). O custo de escolher uma entre as raras do treino
        # (log2 de quantas são) é o mínimo: uma palavra nunca vista teria de custar mais.
        self.pen = math.log2(1 + sum(1 for c in cont.values() if c < 2))
        self.big = Counter()
        for t in toks:
            s = [self.INICIO] + [w if w in self.voc else self.RARA for w in t] + [self.FIM]
            self.big.update(zip(s, s[1:]))
        self.cv, self.n1v, self.n1w = Counter(), Counter(), Counter()
        for (a, b), c in self.big.items():
            self.cv[a] += c
            self.n1v[a] += 1
            self.n1w[b] += 1
        self.N1, self.d, self.Vn = len(self.big), 0.75, len(self.n1w) + 1
        return self

    def logp(self, t):
        s = [self.INICIO] + [w if w in self.voc else self.RARA for w in t] + [self.FIM]
        lp = 0.0
        for a, b in zip(s, s[1:]):
            pc = (self.n1w.get(b, 0) + 0.5) / (self.N1 + 0.5 * self.Vn)
            cv = self.cv.get(a, 0)
            p = max(self.big.get((a, b), 0) - self.d, 0) / cv + self.d * self.n1v[a] / cv * pc if cv else pc
            lp += math.log2(p)
        return lp, len(s) - 1, sum(1 for w in t if w not in self.voc)


# ---------------------------------------------------------------------------------------------
# Referência (o que o grupo de treino diz que é normal) e notas de cada janela de versos

class Referencia:
    def __init__(self, V, linhas):
        ids = np.array(linhas)
        fw = V.FW[ids].sum(0).astype(np.float64) + 0.5
        self.p_fw = fw / fw.sum()
        fim = np.bincount(V.FIM[ids], minlength=len(FIM)).astype(np.float64) + 0.5
        self.p_fim = fim / fim.sum()
        self.l_dentro = (V.DENTRO[ids].sum(0) + 0.5) / len(ids)
        self.l_fim = fim / len(ids)
        todas = V.FW[ids].sum(0)
        self.p_peq = 1.0 - todas[-1] / todas.sum()
        self.letras = Letras().treinar(V.TXT[i] for i in linhas)
        self.palavras = Palavras().treinar([V.TOK[i] for i in linhas])
        top = np.argsort(-V.FW[ids].sum(0)[:-1])[:40]
        self.top = top
        self.cache = {}
        # Bits por letra do modelo neural na poesia de treino: o detetor neural mede a distância
        # a este valor, para os dois lados (texto estranho demais, ou previsível demais).
        self.neural_ref = float(V.NB[ids].sum()) / max(1, int(V.NL[ids].sum())) if "neural" in V.gen else 0.0

    def lm(self, V, i):
        r = self.cache.get(i)
        if r is None:
            lpl, nl = self.letras.logp(V.TXT[i])
            lpw, nw, oov = self.palavras.logp(V.TOK[i])
            r = self.cache[i] = (lpl, nl, lpw, nw, oov)
        return r


def _g(obs, esp):
    m = obs > 0
    return 2.0 * float(np.sum(obs[m] * np.log(obs[m] / esp[m])))


def notas(V, R, janela):
    """As notas dos adversários (e as medidas para o classificador) de uma janela de versos."""
    ids = [i for i in janela if i >= 0]
    n = len(ids)
    quebras = sum(1 for i in janela if i < 0)
    a = np.array(ids)
    fw = V.FW[a].sum(0).astype(np.float64)
    N = fw.sum()
    out = {}
    out["pequenas"] = _g(fw, N * R.p_fw) if N else 0.0
    # Palavras pequenas a menos do que é costume (só conta a falta).
    out["densidade"] = (N * R.p_peq - (N - fw[-1])) / math.sqrt(N * R.p_peq * (1 - R.p_peq)) if N else 0.0
    fim = np.bincount(V.FIM[a], minlength=len(FIM)).astype(np.float64)
    dentro = V.DENTRO[a].sum(0).astype(np.float64)
    # Quantos sinais se esperavam (pela poesia verdadeira) dos tipos que nunca aparecem na janela:
    # é o -log da probabilidade de não aparecer nenhum, se cada tipo vier ao acaso (Poisson).
    out["pontuacao"] = float(n * (R.l_dentro[dentro == 0].sum() + R.l_fim[1:][fim[1:] == 0].sum()))
    esq = [V.ESQ[i] for i in ids if V.ESQ[i] >= 0]
    ce = Counter(esq)
    out["moldes"] = sum(1 for e in esq if ce[e] >= 2) / len(esq) if esq else 0.0
    rimas = com = 0
    for p, i in enumerate(ids):
        r = V.RIMA[i]
        if r < 0:
            continue
        com += 1
        for q in range(max(0, p - 4), min(n, p + 5)):
            j = ids[q]
            if q != p and V.RIMA[j] == r and V.ULT[j] != V.ULT[i]:
                rimas += 1
                break
    out["rima"] = 1.0 - (rimas / com if com else 0.0)
    sil = [V.SIL[i] for i in ids if V.SIL[i] > 0]
    reg = max(sum(1 for s in sil if abs(s - v) <= 1) for v in set(sil)) / len(sil) if sil else 0.0
    out["metrica"] = 1.0 - reg
    lm = [R.lm(V, i) for i in ids]
    out["letras"] = -sum(x[0] for x in lm) / max(1, sum(x[1] for x in lm))
    out["palavras"] = -sum(x[2] for x in lm) / max(1, sum(x[3] for x in lm))
    out["palavras_raras"] = (-sum(x[2] for x in lm) + R.palavras.pen * sum(x[4] for x in lm)) / max(1, sum(x[3] for x in lm))
    out["fora"] = sum(x[4] for x in lm) / max(1, sum(len(V.TOK[i]) for i in ids))
    if "neural" in V.gen:
        out["neural_bpl"] = float(V.NB[a].sum()) / max(1, int(V.NL[a].sum()))
        out["neural"] = abs(out["neural_bpl"] - R.neural_ref)
    ntok = V.NTOK[a]
    out["listas"] = float(V.APP[a].sum()) / max(1, int(ntok.sum()))
    # Medidas para o classificador treinado.
    sil_a = np.array(sil) if sil else np.zeros(1)
    toks = [t for i in ids for t in V.TOK[i]]
    vec = [out[k] for k in V.gen]
    vec += [out["pequenas"] / max(N, 1.0)]
    vec += list(fw[R.top] / max(N, 1.0))
    vec += list(fim / n) + list(dentro / n)
    vec += [ntok.mean(), ntok.std(), sil_a.mean(), sil_a.std()]
    vec += [len(ce) / len(esq) if esq else 1.0, quebras / n, len(set(toks)) / max(1, len(toks))]
    vec += [sum(x[4] for x in lm) / max(1, len(toks))]
    out["vec"] = vec
    return out


# ---------------------------------------------------------------------------------------------
# Janelas de versos

def chave(versos):
    """A mesma do neural.py: identifica um poema nas medições do modelo neural."""
    return hashlib.sha256("\n".join(versos).encode("utf-8")).hexdigest()


def ler_neural(paths):
    out = {}
    for path in paths or []:
        for linha in open(path, encoding="utf-8"):
            r = json.loads(linha)
            out[r["h"]] = (r["bits"], r["letras"])
    return out


def unidade(V, p, neu=None):
    """Um poema como lista de ids de versos (-1 entre estrofes), com os bits do modelo neural."""
    nb, nl = neu.get(chave(p)) if neu else ([0.0] * len(p), [0] * len(p))
    return [V.junta(v, b, n) if v else -1 for v, b, n in zip(p, nb, nl)]


def unidades_obra(V, poemas, neu=None):
    """Os poemas de uma obra (só os que o modelo neural mediu, se houver medições)."""
    out = []
    for p in poemas:
        if neu and chave(p) not in neu:
            continue
        ids = unidade(V, p, neu)
        if sum(1 for i in ids if i >= 0) >= 1:
            out.append(ids)
    return out


def _janela(ids, inicio, k):
    """k versos seguidos a partir do verso [inicio] (contando só versos), com as quebras no meio."""
    pos = [p for p, i in enumerate(ids) if i >= 0]
    return ids[pos[inicio]:pos[inicio + k - 1] + 1]


def janelas_reais(obras, k, rng, por_obra, comprimentos):
    out = []
    for poemas in obras:
        if k == "inteiro" or k > 8:
            fluxo = []
            for p in poemas:
                fluxo += p + [-1]
            n = sum(1 for i in fluxo if i >= 0)
            for _ in range(por_obra):
                L = rng.choice(comprimentos) if k == "inteiro" else k
                if n >= L:
                    out.append(_janela(fluxo, rng.randrange(n - L + 1), L))
        else:
            cand = [(p, s) for p in poemas for s in range(sum(1 for i in p if i >= 0) - k + 1)]
            for p, s in rng.sample(cand, min(por_obra, len(cand))):
                out.append(_janela(p, s, k))
    return out


def janelas_app(poemas, k, rng, por_poema=2):
    out = []
    for p in poemas:
        n = sum(1 for i in p if i >= 0)
        if k == "inteiro":
            out.append(p)
        else:
            for _ in range(por_poema):
                if n >= k:
                    out.append(_janela(p, rng.randrange(n - k + 1), k))
    return out


# ---------------------------------------------------------------------------------------------
# Medida

def auc(pos, neg):
    x = np.concatenate([pos, neg])
    ordem = np.argsort(x, kind="mergesort")
    r = np.empty(len(x))
    xs = x[ordem]
    i = 0
    while i < len(xs):  # postos médios nos empates
        j = i
        while j + 1 < len(xs) and xs[j + 1] == xs[i]:
            j += 1
        r[ordem[i:j + 1]] = (i + j) / 2.0 + 1
        i = j + 1
    return float((r[:len(pos)].sum() - len(pos) * (len(pos) + 1) / 2) / (len(pos) * len(neg)))


def medir(cal, teste, app):
    """Alarme afinado em [cal] (1% de falsos alarmes): (apanhados na app, falsos no teste, AUC)."""
    t = float(np.quantile(cal, 1 - ALARME))
    return float(np.mean(app > t)), float(np.mean(teste > t)), auc(app, teste)


def percentil(ref_ordenado, x):
    n = len(ref_ordenado)
    return (np.searchsorted(ref_ordenado, x, "left") + np.searchsorted(ref_ordenado, x, "right")) / (2.0 * n)


def treinar_lr(X, y, lam=1.0, voltas=30):
    mu, sd = X.mean(0), X.std(0) + 1e-9
    Z = np.c_[np.ones(len(X)), (X - mu) / sd]
    w = np.zeros(Z.shape[1])
    reg = lam * np.eye(Z.shape[1])
    reg[0, 0] = 0
    for _ in range(voltas):
        p = 1 / (1 + np.exp(-np.clip(Z @ w, -30, 30)))
        g = Z.T @ (p - y) + reg @ w
        H = (Z * (p * (1 - p))[:, None]).T @ Z + reg
        w -= np.linalg.solve(H, g)
    return lambda Xn: np.c_[np.ones(len(Xn)), (Xn - mu) / sd] @ w


def descrever(V, reais, app):
    """Números simples, poesia verdadeira contra disfarce: o que se vê sem detetor."""
    out = {}
    for nome, ids in (("poesia", reais), ("disfarce", app)):
        a = np.array(ids)
        fw = V.FW[a].sum(0)
        N = fw.sum()
        fim = np.bincount(V.FIM[a], minlength=len(FIM)) / len(a)
        dentro = V.DENTRO[a].sum(0) / len(a)
        d = {
            "palavras por verso": float(V.NTOK[a].mean()),
            "palavras pequenas (%)": 100.0 * (1 - fw[-1] / N),
            "versos com ! ? ; : … ou — (%)": 100.0 * float(np.mean((V.DENTRO[a][:, 1:7].sum(1) > 0) | np.isin(V.FIM[a], [3, 4, 5, 6, 7, 8]))),
            "maiúsculas a meio do verso, por 100 versos": 100.0 * float(dentro[DENTRO.index("maiusculas")]),
            "fim do verso (%)": {FIM[i]: round(100.0 * float(fim[i]), 1) for i in range(len(FIM))},
            "por 100 palavras": {w: round(100.0 * float(fw[PEQUENAS.index(w)]) / N, 2) for w in ("de", "a", "o", "e", "que", "não", "é", "eu", "se", "me", "um", "do", "da", "em", "com", "como")},
        }
        out[nome] = d
    return out


def grupos(obras, tamanho, epoca, n=3):
    """Reparte as obras por n grupos com tamanhos parecidos em cada época."""
    g, tot = {}, [0] * n
    for e in sorted(set(epoca.values())):
        por = [0] * n
        for o in sorted((o for o in obras if epoca[o] == e), key=lambda o: -tamanho[o]):
            j = min(range(n), key=lambda j: (por[j], tot[j]))
            g[o] = j
            por[j] += tamanho[o]
            tot[j] += tamanho[o]
    return g


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("corpus")
    ap.add_argument("poemas")
    ap.add_argument("--nome", default="disfarce")
    ap.add_argument("--json")
    ap.add_argument("--por-obra", type=int, default=60)
    ap.add_argument("--semente", type=int, default=2026)
    ap.add_argument("--neural", action="append", help="medições do neural.py (corpus e disfarces)")
    ap.add_argument("--listas", choices=["poem", "cancioneiro"], default="poem",
                    help="as listas de quem tem a app: as do Poem.kt (até à 1.7) ou as do Cancioneiro (1.8)")
    ap.add_argument("--listas-ficheiro",
                    help="vocabulário de quem tem a app, um texto qualquer (conta cada palavra que lá aparece); "
                         "substitui --listas")
    ap.add_argument("--ks", help="tamanhos das janelas, separados por vírgulas (por omissão: 1,2,4,8,16,32,inteiro)")
    ap.add_argument("--fortes", action="store_true",
                    help="1.9: junta o modelo de palavras com custo das raras e adversários para os dois lados "
                         "(os números dos outros adversários não mudam; o 'juntos' e o 'treinado' sim)")
    ap.add_argument("--normal-demais", action="store_true",
                    help="1.14: junta alarmes para o lado de baixo (texto previsível ou típico demais); "
                         "os números dos outros adversários não mudam")
    a = ap.parse_args()
    rng = random.Random(a.semente)
    if a.ks:
        KS[:] = [x if x == "inteiro" else int(x) for x in a.ks.split(",")]
        if 8 not in KS or 16 not in KS:
            sys.exit("--ks tem de incluir 8 e 16 (a descrição do fim usa essas janelas)")

    if a.listas_ficheiro:
        NOMES["listas"] = f"Quem tem a app (vocabulário de {os.path.basename(a.listas_ficheiro)})"
        listas = {sem_acentos(w) for w in palavras(open(a.listas_ficheiro, encoding="utf-8").read())}
    elif a.listas == "cancioneiro":
        NOMES["listas"] = "Quem tem a app (listas do Cancioneiro)"
        listas = listas_do_cancioneiro()
    else:
        listas = listas_da_app()
    V = Versos(listas)
    neu = ler_neural(a.neural)
    if neu:
        V.gen.append("neural")
    if a.fortes:
        V.gen.append("palavras_raras")
    GEN = V.gen
    DOIS = ["letras", "palavras", "palavras_raras"] if a.fortes else []
    # Lado de baixo (--normal-demais): a nota ao contrário, afinada como as outras em 1% da poesia.
    BAIXO = [d + "↓" for d in ("letras", "palavras", "palavras_raras", "pequenas") if d in GEN]
    obras = ler_corpus(a.corpus)
    unid = {o: unidades_obra(V, d["poemas"], neu) for o, d in obras.items()}
    unid = {o: u for o, u in unid.items() if u}
    disf = [unidade(V, p, neu) for p in ler_disfarces(a.poemas) if not neu or chave(p) in neu]
    V.fecha()
    tamanho = {o: sum(1 for p in u for i in p if i >= 0) for o, u in unid.items()}
    g = grupos(list(unid), tamanho, {o: obras[o]["epoca"] for o in unid})
    for j in range(3):
        por_epoca = Counter()
        for o in unid:
            if g[o] == j:
                por_epoca[obras[o]["epoca"]] += tamanho[o]
        print(f"grupo {j + 1}: {sum(1 for o in unid if g[o] == j)} obras, " + ", ".join(f"{e} {v}" for e, v in sorted(por_epoca.items())) + " versos")
    comprimentos = [sum(1 for i in p if i >= 0) for p in disf]
    print(f"poesia: {len(unid)} obras, {sum(tamanho.values())} versos; {a.nome}: {len(disf)} poemas, "
          f"{sum(comprimentos)} versos (mediana {sorted(comprimentos)[len(comprimentos) // 2]} por poema)", flush=True)

    res = {d: {str(k): [] for k in KS} for d in GEN + [x + "±" for x in DOIS] + ["juntos"] + (["juntos±"] if a.fortes else [])
           + ["treinado", "listas"] + (BAIXO + ["juntos↓"] if a.normal_demais else [])}
    notas_medias = {d: {str(k): [] for k in KS} for d in GEN + (["neural_bpl"] if "neural" in GEN else [])
                    + (["fora"] if a.fortes else [])}
    for volta in range(3):
        treino = [o for o in unid if g[o] == volta]
        cal_o = [o for o in unid if g[o] == (volta + 1) % 3]
        tes_o = [o for o in unid if g[o] == (volta + 2) % 3]
        R = Referencia(V, [i for o in treino for p in unid[o] for i in p if i >= 0])
        app_tr = [p for j, p in enumerate(disf) if j % 3 == (volta + 1) % 3]
        app_te = [p for j, p in enumerate(disf) if j % 3 == (volta + 2) % 3]
        for k in KS:
            cal = [notas(V, R, w) for w in janelas_reais([unid[o] for o in cal_o], k, rng, a.por_obra, comprimentos)]
            tes = [notas(V, R, w) for w in janelas_reais([unid[o] for o in tes_o], k, rng, a.por_obra, comprimentos)]
            jan_app = janelas_app(disf, k, rng)
            app = [notas(V, R, w) for w in jan_app]
            for d in GEN:
                c, t, x = (np.array([s[d] for s in v]) for v in (cal, tes, app))
                res[d][str(k)].append(medir(c, t, x))
                notas_medias[d][str(k)].append((float(t.mean()), float(x.mean())))
            if "neural" in GEN:
                t, x = (np.array([s["neural_bpl"] for s in v]) for v in (tes, app))
                notas_medias["neural_bpl"][str(k)].append((float(t.mean()), float(x.mean())))
            # Quem tem a app: a regra é "todas as palavras estão nas listas" (o Poem.read lê o texto).
            t, x = (np.array([s["listas"] for s in v]) for v in (tes, app))
            res["listas"][str(k)].append((float(np.mean(x >= 1.0)), float(np.mean(t >= 1.0)), auc(x, t)))
            # Todos juntos (método de Fisher): soma de -log(quão raro é cada nota no grupo de
            # afinação). Dá peso a um texto que é um pouco estranho em várias coisas ao mesmo tempo.
            ref = {d: np.sort([s[d] for s in cal]) for d in GEN}
            jun = lambda v: -np.sum([np.log(1.0 - percentil(ref[d], np.array([s[d] for s in v])) + 0.5 / len(ref[d]))  # noqa: E731
                                     for d in GEN], axis=0)
            res["juntos"][str(k)].append(medir(jun(cal), jun(tes), jun(app)))
            if a.fortes:
                # Para os dois lados: o alarme também dispara num texto previsível demais (um gerador que
                # copia os pares da poesia pode ficar abaixo do normal). A nota é a distância ao meio da
                # poesia de afinação; o alarme afina-se como os outros, em 1% dela.
                for d in DOIS:
                    lado = lambda v, d=d: np.abs(percentil(ref[d], np.array([s[d] for s in v])) - 0.5)  # noqa: E731
                    res[d + "±"][str(k)].append(medir(lado(cal), lado(tes), lado(app)))
                jun2 = lambda v: -np.sum([np.log(2.0 * np.minimum(q, 1.0 - q) + 0.5 / len(ref[d]))  # noqa: E731
                                          for d in GEN for q in [percentil(ref[d], np.array([s[d] for s in v]))]], axis=0)
                res["juntos±"][str(k)].append(medir(jun2(cal), jun2(tes), jun2(app)))
                t, x = (np.array([s["fora"] for s in v]) for v in (tes, app))
                notas_medias["fora"][str(k)].append((float(t.mean()), float(x.mean())))
            if a.normal_demais:
                for db in BAIXO:
                    d = db[:-1]
                    c, t, x = (np.array([s[d] for s in v]) for v in (cal, tes, app))
                    res[db][str(k)].append(medir(-c, -t, -x))
                # Fisher só com o lado de baixo: um texto que fica abaixo do meio em tudo ao mesmo tempo.
                jun3 = lambda v: -np.sum([np.log(percentil(ref[d], np.array([s[d] for s in v])) + 0.5 / len(ref[d]))  # noqa: E731
                                          for d in GEN], axis=0)
                res["juntos↓"][str(k)].append(medir(jun3(cal), jun3(tes), jun3(app)))
            # Treinado: aprende com metade do grupo de afinação e com um terço dos poemas da app; a
            # outra metade afina o alarme; mede com o grupo de teste e com outro terço da app.
            tr_app = [notas(V, R, w) for w in janelas_app(app_tr, k, rng)]
            te_app = [notas(V, R, w) for w in janelas_app(app_te, k, rng)]
            cal_a, cal_b = cal[0::2], cal[1::2]
            X = np.array([s["vec"] for s in cal_a] + [s["vec"] for s in tr_app])
            y = np.r_[np.zeros(len(cal_a)), np.ones(len(tr_app))]
            f = treinar_lr(X, y)
            vec = lambda v: np.array([s["vec"] for s in v])  # noqa: E731
            res["treinado"][str(k)].append(medir(f(vec(cal_b)), f(vec(tes)), f(vec(te_app))))
            print(f"volta {volta + 1}, {k} versos: " + ", ".join(f"{d} {res[d][str(k)][-1][0]:.0%}" for d in res), flush=True)

    media = {d: {k: [float(np.mean([r[i] for r in v])) for i in range(3)] for k, v in ks.items()} for d, ks in res.items()}
    print(f"\n## {a.nome}: que parte apanha cada adversário (alarme afinado para 1% de falsos alarmes)\n")
    print("| Adversário | " + " | ".join(f"{k} verso{'s' if k != 1 else ''}" if k != "inteiro" else "poema inteiro" for k in KS) + " |")
    print("|---|" + "---|" * len(KS))
    for d in res:
        print(f"| {NOMES[d]} | " + " | ".join(f"{media[d][str(k)][0]:.0%} ({media[d][str(k)][2]:.2f})" for k in KS) + " |")
    print("\nEntre parênteses, a AUC. Falsos alarmes medidos de facto no grupo de teste:")
    for d in res:
        print(f"  {NOMES[d]}: " + ", ".join(f"{k}: {media[d][str(k)][1]:.1%}" for k in KS))
    desc = descrever(V, [i for u in unid.values() for p in u for i in p if i >= 0], [i for p in disf for i in p if i >= 0])
    nm = {d: {k: [float(np.mean([r[i] for r in v])) for i in range(2)] for k, v in ks.items()} for d, ks in notas_medias.items()}
    if "neural" in GEN:
        desc["poesia"]["modelo neural, bits por letra (16 versos)"] = nm["neural_bpl"]["16"][0]
        desc["disfarce"]["modelo neural, bits por letra (16 versos)"] = nm["neural_bpl"]["16"][1]
    desc["poesia"]["em 16 versos, versos com molde repetido (%)"] = 100.0 * nm["moldes"]["16"][0]
    desc["disfarce"]["em 16 versos, versos com molde repetido (%)"] = 100.0 * nm["moldes"]["16"][1]
    desc["poesia"]["em 8 versos, versos que rimam (%)"] = 100.0 * (1 - nm["rima"]["8"][0])
    desc["disfarce"]["em 8 versos, versos que rimam (%)"] = 100.0 * (1 - nm["rima"]["8"][1])
    desc["poesia"]["em 8 versos, versos na métrica mais comum ±1 (%)"] = 100.0 * (1 - nm["metrica"]["8"][0])
    desc["disfarce"]["em 8 versos, versos na métrica mais comum ±1 (%)"] = 100.0 * (1 - nm["metrica"]["8"][1])
    desc["poesia"]["modelo de palavras, bits por palavra (16 versos)"] = nm["palavras"]["16"][0]
    desc["disfarce"]["modelo de palavras, bits por palavra (16 versos)"] = nm["palavras"]["16"][1]
    if a.fortes:
        desc["poesia"]["modelo de palavras com custo das raras, bits por palavra (16 versos)"] = nm["palavras_raras"]["16"][0]
        desc["disfarce"]["modelo de palavras com custo das raras, bits por palavra (16 versos)"] = nm["palavras_raras"]["16"][1]
        desc["poesia"]["palavras que o treino viu menos de 2 vezes (%, 16 versos)"] = 100.0 * nm["fora"]["16"][0]
        desc["disfarce"]["palavras que o treino viu menos de 2 vezes (%, 16 versos)"] = 100.0 * nm["fora"]["16"][1]
    print("\nSem detetor (poesia verdadeira | disfarce):")
    for nome in desc["poesia"]:
        x, y = desc["poesia"][nome], desc["disfarce"][nome]
        if isinstance(x, dict):
            print(f"  {nome}: " + ", ".join(f"{w} {x[w]} | {y[w]}" for w in x))
        else:
            print(f"  {nome}: {x:.1f} | {y:.1f}")
    if a.json:
        json.dump({"nome": a.nome, "medias": media, "voltas": res, "notas_medias": nm, "descricao": desc, "grupos": {o: g[o] for o in unid}},
                  open(a.json, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
