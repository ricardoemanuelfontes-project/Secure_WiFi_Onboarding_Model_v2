"""
Protótipo do poema novo: bits ↔ poema.

Os dados vão só nas palavras de conteúdo (substantivos, adjetivos, verbos e palavras de rima). Os
moldes, o tema, o título, a pontuação, o número (singular/plural) e as palavras de ligação são
sorteados e não levam dados: quem lê ignora tudo o que não é palavra das listas.

Cada lista tem um código de Huffman feito com as frequências do português, por isso cada palavra
sai com a frequência que tem na língua: o gerador "descomprime" bits ao acaso em palavras.

    venv/bin/python -I verso.py amostras <saida.txt> [--n 300] [--rima] [--semente 1]
    venv/bin/python -I verso.py exemplo [--rima] [--bytes 200]
    venv/bin/python -I verso.py verificar

Precisa do wordfreq (num venv com o wordfreq 3.1.1, o exportar.py dá o léxico da app byte a byte).
"""
import argparse
import heapq
import json
import os
import random
import re
import sys
import unicodedata

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lexico  # noqa: E402

AQUI = os.path.dirname(os.path.abspath(__file__))


def dobra(w):
    """Minúsculas e sem acentos: como o leitor compara as palavras."""
    w = unicodedata.normalize("NFD", w.lower())
    return "".join(c for c in w if unicodedata.category(c) != "Mn")


PALAVRA = re.compile(r"[a-záéíóúâêôãõàçü]+", re.I)

# ---------------------------------------------------------------------------------------------
# Sílabas métricas e rima (as mesmas aproximações do detetor, texto.py)

_V = set("aeiouáéíóúâêôãõü")
_TONICO = set("áéíóúâêô")
_TIL = set("ãõ")


def nucleos(w):
    res, i, n = [], 0, len(w)
    while i < n:
        c = w[i]
        if c not in _V:
            i += 1
            continue
        if c in "uü" and i > 0 and w[i - 1] in "qg" and i + 1 < n and w[i + 1] in _V:
            i += 1
            continue
        j = i + 1
        if j < n:
            d = w[j]
            if (c in "aeoáéóâêô" and d in "iu") or (c == "u" and d == "i") or (c == "i" and d == "u") or (c in _TIL and d in "oe"):
                j += 1
        res.append((i, j))
        i = j
    return res


def tonica(w):
    nuc = nucleos(w)
    if not nuc:
        return None, nuc
    for k in range(len(nuc) - 1, -1, -1):
        if any(ch in _TONICO for ch in w[nuc[k][0]:nuc[k][1]]):
            return k, nuc
    for k in range(len(nuc) - 1, -1, -1):
        if any(ch in _TIL for ch in w[nuc[k][0]:nuc[k][1]]):
            return k, nuc
    if len(nuc) == 1:
        return 0, nuc
    if re.search(r"(i|is|u|us|r|l|z|x|im|ins|um|uns|om|ons|n)$", w):
        return len(nuc) - 1, nuc
    return len(nuc) - 2, nuc


def rima(w):
    k, nuc = tonica(w)
    if k is None:
        return None
    r = w[nuc[k][0]:].replace("ç", "s")
    r = dobra(r).replace("ss", "s")
    return re.sub(r"z$", "s", r)


def silabas(ws):
    ws = [w for w in ws if nucleos(w)]
    if not ws:
        return 0
    total = sum(len(nucleos(w)) for w in ws)
    for a, b in zip(ws, ws[1:]):
        if a[-1] in "aeo" and (b[0] in _V or (b[0] == "h" and len(b) > 1 and b[1] in _V)):
            total -= 1
    k, nuc = tonica(ws[-1])
    return total - (len(nuc) - 1 - k)


# ---------------------------------------------------------------------------------------------
# Morfologia

VOGAIS = "aeiouãáéíóúâêôõ"


def plural(w):
    if w.endswith("ão"):
        return w[:-2] + "ões"
    if w[-1] in VOGAIS:
        return w + "s"
    if w[-1] in "rz":
        return w + "es"
    if w.endswith("m"):
        return w[:-1] + "ns"
    for a, b in (("al", "ais"), ("el", "éis"), ("ol", "óis"), ("ul", "uis"), ("il", "is")):
        if w.endswith(a):
            return w[:-2] + b
    if w.endswith("s"):
        return w
    raise ValueError(w)


def formas_adj(e):
    p = e.split("/")
    if len(p) == 4:
        return p
    m = p[0]
    if len(p) == 2:
        return [m, p[1], plural(m), plural(p[1])]
    if m.endswith("o"):
        return [m, m[:-1] + "a", m + "s", m[:-1] + "as"]
    if m.endswith("e"):
        return [m, m, m + "s", m + "s"]
    if m.endswith(("dor", "tor")):
        return [m, m + "a", m + "es", m + "as"]
    if m[-1] in "rzml":
        return [m, m, plural(m), plural(m)]
    if m.endswith("u"):
        return [m, m + "a", m + "s", m + "as"]
    raise ValueError(e)


PESSOAS = ["1s", "2s", "3s", "1p", "3p"]
TEMPOS = ["p", "e", "i", "s", "f", "c"]  # presente, pretérito, imperfeito, conjuntivo, futuro, condicional


def conjugar(e):
    inf, _, over = e.partition(":")
    over = dict(x.split("=") for x in over.split(",")) if over else {}
    st, t = inf[:-2], inf[-2:]
    f = {"inf": inf}
    if t == "ar":
        pres, pret, imp, sub = ["o", "as", "a", "amos", "am"], ["ei", "aste", "ou", "ámos", "aram"], ["ava", "avas", "ava", "ávamos", "avam"], ["e", "es", "e", "emos", "em"]
        ger = "ando"
        st_e1 = st_s = st
        if st.endswith("c"):
            st_e1 = st_s = st[:-1] + "qu"
        elif st.endswith("g"):
            st_e1 = st_s = st[:-1] + "gu"
        elif st.endswith("ç"):
            st_e1 = st_s = st[:-1] + "c"
        st_p1 = st
    else:
        if t == "er":
            pres, pret, ger = ["o", "es", "e", "emos", "em"], ["i", "este", "eu", "emos", "eram"], "endo"
        elif t == "ir":
            pres, pret, ger = ["o", "es", "e", "imos", "em"], ["i", "iste", "iu", "imos", "iram"], "indo"
        else:
            raise ValueError(e)
        imp, sub = ["ia", "ias", "ia", "íamos", "iam"], ["a", "as", "a", "amos", "am"]
        st_e1 = st
        st_p1 = st_s = st
        if st.endswith("c"):
            st_p1 = st_s = st[:-1] + "ç"
        elif st.endswith("g"):
            st_p1 = st_s = st[:-1] + "j"
    for k, pe in enumerate(PESSOAS):
        f["p" + pe] = (st_p1 if k == 0 else st) + pres[k]
        f["e" + pe] = (st_e1 if k == 0 else st) + pret[k]
        f["i" + pe] = st + imp[k]
        f["s" + pe] = st_s + sub[k]
        f["f" + pe] = inf + ["ei", "ás", "á", "emos", "ão"][k]
        f["c" + pe] = inf + ["ia", "ias", "ia", "íamos", "iam"][k]
    f["ger"] = st + ger
    if "s1s" in over:
        b = over["s1s"]
        f.update({"s1s": b, "s2s": b + "s", "s3s": b, "s1p": b[:-1] + "amos", "s3p": b + "m"})
    if "i1s" in over:
        b = over["i1s"]
        f.update({"i1s": b, "i2s": b + "s", "i3s": b, "i1p": b[:-1] + "amos", "i3p": b + "m"})
    for k, v in over.items():
        if k not in ("s1s", "i1s"):
            f[k] = v
    f["ordem"] = f["p3s"]        # imperativo, tu: canta!
    f["naoordem"] = f["s2s"]     # não cantes
    return f


# Verbos dos moldes (não levam dados): as formas irregulares que os moldes usam.
VERBOS_MOLDE = {
    "ser": dict(p=["sou", "és", "é", "somos", "são"], e=["fui", "foste", "foi", "fomos", "foram"], i=["era", "eras", "era", "éramos", "eram"], s=["seja", "sejas", "seja", "sejamos", "sejam"], inf="ser"),
    "estar": dict(p=["estou", "estás", "está", "estamos", "estão"], e=["estive", "estiveste", "esteve", "estivemos", "estiveram"], i=["estava", "estavas", "estava", "estávamos", "estavam"], s=["esteja", "estejas", "esteja", "estejamos", "estejam"], inf="estar"),
    "ter": dict(p=["tenho", "tens", "tem", "temos", "têm"], e=["tive", "tiveste", "teve", "tivemos", "tiveram"], i=["tinha", "tinhas", "tinha", "tínhamos", "tinham"], s=["tenha", "tenhas", "tenha", "tenhamos", "tenham"], inf="ter"),
    "ir": dict(p=["vou", "vais", "vai", "vamos", "vão"], e=["fui", "foste", "foi", "fomos", "foram"], i=["ia", "ias", "ia", "íamos", "iam"], s=["vá", "vás", "vá", "vamos", "vão"], inf="ir"),
    "vir": dict(p=["venho", "vens", "vem", "vimos", "vêm"], e=["vim", "vieste", "veio", "viemos", "vieram"], i=["vinha", "vinhas", "vinha", "vínhamos", "vinham"], s=["venha", "venhas", "venha", "venhamos", "venham"], inf="vir"),
    "ver": dict(p=["vejo", "vês", "vê", "vemos", "veem"], e=["vi", "viste", "viu", "vimos", "viram"], i=["via", "vias", "via", "víamos", "viam"], s=["veja", "vejas", "veja", "vejamos", "vejam"], inf="ver"),
    "saber": dict(p=["sei", "sabes", "sabe", "sabemos", "sabem"], e=["soube", "soubeste", "soube", "soubemos", "souberam"], i=["sabia", "sabias", "sabia", "sabíamos", "sabiam"], s=["saiba", "saibas", "saiba", "saibamos", "saibam"], inf="saber"),
    "poder": dict(p=["posso", "podes", "pode", "podemos", "podem"], e=["pude", "pudeste", "pôde", "pudemos", "puderam"], i=["podia", "podias", "podia", "podíamos", "podiam"], s=["possa", "possas", "possa", "possamos", "possam"], inf="poder"),
    "querer": dict(p=["quero", "queres", "quer", "queremos", "querem"], e=["quis", "quiseste", "quis", "quisemos", "quiseram"], i=["queria", "querias", "queria", "queríamos", "queriam"], s=["queira", "queiras", "queira", "queiramos", "queiram"], inf="querer"),
    "dizer": dict(p=["digo", "dizes", "diz", "dizemos", "dizem"], e=["disse", "disseste", "disse", "dissemos", "disseram"], i=["dizia", "dizias", "dizia", "dizíamos", "diziam"], s=["diga", "digas", "diga", "digamos", "digam"], inf="dizer"),
    "fazer": dict(p=["faço", "fazes", "faz", "fazemos", "fazem"], e=["fiz", "fizeste", "fez", "fizemos", "fizeram"], i=["fazia", "fazias", "fazia", "fazíamos", "faziam"], s=["faça", "faças", "faça", "façamos", "façam"], inf="fazer"),
    "dar": dict(p=["dou", "dás", "dá", "damos", "dão"], e=["dei", "deste", "deu", "demos", "deram"], i=["dava", "davas", "dava", "dávamos", "davam"], s=["dê", "dês", "dê", "dêmos", "deem"], inf="dar"),
    "ficar": dict(p=["fico", "ficas", "fica", "ficamos", "ficam"], e=["fiquei", "ficaste", "ficou", "ficámos", "ficaram"], i=["ficava", "ficavas", "ficava", "ficávamos", "ficavam"], s=["fique", "fiques", "fique", "fiquemos", "fiquem"], inf="ficar"),
    "deixar": dict(p=["deixo", "deixas", "deixa", "deixamos", "deixam"], e=["deixei", "deixaste", "deixou", "deixámos", "deixaram"], i=["deixava", "deixavas", "deixava", "deixávamos", "deixavam"], s=["deixe", "deixes", "deixe", "deixemos", "deixem"], inf="deixar"),
    "perder": dict(p=["perco", "perdes", "perde", "perdemos", "perdem"], e=["perdi", "perdeste", "perdeu", "perdemos", "perderam"], i=["perdia", "perdias", "perdia", "perdíamos", "perdiam"], s=["perca", "percas", "perca", "percamos", "percam"], inf="perder"),
}

# Determinantes que concordam: (masc sg, fem sg, masc pl, fem pl).
DET = {
    "o": ("o", "a", "os", "as"), "um": ("um", "uma", "uns", "umas"),
    "do": ("do", "da", "dos", "das"), "no": ("no", "na", "nos", "nas"), "ao": ("ao", "à", "aos", "às"),
    "pelo": ("pelo", "pela", "pelos", "pelas"), "num": ("num", "numa", "nuns", "numas"), "dum": ("dum", "duma", "duns", "dumas"),
    "meu": ("meu", "minha", "meus", "minhas"), "teu": ("teu", "tua", "teus", "tuas"), "seu": ("seu", "sua", "seus", "suas"),
    "nosso": ("nosso", "nossa", "nossos", "nossas"), "este": ("este", "esta", "estes", "estas"), "esse": ("esse", "essa", "esses", "essas"),
    "aquele": ("aquele", "aquela", "aqueles", "aquelas"), "deste": ("deste", "desta", "destes", "destas"), "desse": ("desse", "dessa", "desses", "dessas"),
    "neste": ("neste", "nesta", "nestes", "nestas"), "nesse": ("nesse", "nessa", "nesses", "nessas"), "daquele": ("daquele", "daquela", "daqueles", "daquelas"),
    "naquele": ("naquele", "naquela", "naqueles", "naquelas"), "todo": ("todo", "toda", "todos", "todas"), "outro": ("outro", "outra", "outros", "outras"),
    "tanto": ("tanto", "tanta", "tantos", "tantas"), "nenhum": ("nenhum", "nenhuma", "nenhuns", "nenhumas"), "algum": ("algum", "alguma", "alguns", "algumas"),
    "quanto": ("quanto", "quanta", "quantos", "quantas"), "cada": ("cada", "cada", "cada", "cada"), "pouco": ("pouco", "pouca", "poucos", "poucas"),
    "muito": ("muito", "muita", "muitos", "muitas"), "certo": ("certo", "certa", "certos", "certas"),
}


# ---------------------------------------------------------------------------------------------
# Léxico

def entradas(bloco):
    return bloco.split()


def ler_lexico():
    lx = {"N": [], "A": [], "VI": [], "VT": [], "R": {}, "T": {}}
    for g, bloco in (("m", lexico.SUBST_M), ("f", lexico.SUBST_F)):
        for e in entradas(bloco):
            sg, _, pl = e.partition("/")
            lx["N"].append({"lema": sg, "g": g, "sg": sg, "pl": pl or plural(sg)})
    for e in entradas(lexico.ADJ):
        f = formas_adj(e)
        lx["A"].append({"lema": f[0], "f": f})
    for k, bloco in (("VI", lexico.VERBOS_I), ("VT", lexico.VERBOS_T)):
        for e in entradas(bloco):
            f = conjugar(e)
            lx[k].append({"lema": f["inf"], "f": f})
    for linha in lexico.RIMAS.strip().split("\n"):
        cl, _, ws = linha.partition(":")
        lx["R"][cl.strip()] = [{"lema": w.split("/")[0], "g": w.split("/")[1]} for w in ws.split()]
    for linha in lexico.TEMAS.strip().split("\n"):
        nome, _, resto = linha.partition(":")
        ws, _, titulos = resto.partition(";")
        lx["T"][nome.strip()] = {"nomes": [{"lema": w.split("/")[0], "g": w.split("/")[1], "sg": w.split("/")[0], "pl": plural(w.split("/")[0])} for w in ws.split()],
                                 "titulos": [t.strip() for t in titulos.split("|")]}
    return lx


# ---------------------------------------------------------------------------------------------
# Moldes. Fichas separadas por espaços:
#   N1 N2... substantivo (dados), N1s / N1p força singular / plural; A1 adjetivo que concorda com N1;
#   V1.p verbo que concorda com N1 no presente (p e i s f c = presente, pretérito, imperfeito,
#   conjuntivo, futuro, condicional); V.1s.e verbo na 1.ª pessoa do pretérito; V.inf V.ger
#   V.ordem V.naoordem; T substantivo do tema (decoração); AT / VT.p concordam com o tema;
#   o1 do1 meu1... determinantes que concordam com N1 (ou oT com o tema);
#   @ser1.p / @ser.1s.p verbos dos moldes (não levam dados); o resto é literal.
# Acabar em "?", "!" ou "…" fixa o fim; senão o fim do verso é sorteado.

MOLDES = r"""
o1 N1 A1 VI1.p
o1 N1 VI1.p no2 N2
o1 N1 do2 N2 VI1.p
o1 N1 VI1.p A1
há um1 N1 A1 no2 N2
e o1 N1 , A1 , VI1.i
mas o1 N1 A1 não VI1.p
o1 N1 VT1.e o2 N2 A2
quem VT.3s.e o1 N1 A1 ?
que N1s tão A1 !
como @ser1.p A1 o1 N1 do2 N2 !
o1 N1 @estar1.i A1 no2 N2
o1 N1 @ir1.p VT.inf o2 N2
o1 N1 A1 VI1.f um dia
o1 N1 VI1.c se pudesse
talvez o1 N1 A1 VI1.s
quando o1 N1 VI1.p , o2 N2 VI2.p
enquanto o1 N1 VI1.p , eu VI.1s.p
onde VI1.p o1 N1 A1 ?
eu VT.1s.p o1 N1 A1
eu VT.1s.e o1 N1 do2 N2
eu VI.1s.i no1 N1 A1
não VT.1s.p o1 N1 , VT.1s.p o2 N2
ainda VT.1s.p o1 N1 que me VT.2s.e
@ser.1s.i um1 N1s A1
quero VT.inf o1 N1 A1
@saber.1s.p que o1 N1 A1 VI1.p
@ter.1s.i um1 N1s A1 no2 N2
@ficar.1s.p a VT.inf o1 N1 A1
@perder.1s.e o1 N1 A1 do2 N2
@ver.1s.e o1 N1 A1 VI.inf
@ver.1s.p N1p A1 no2 N2
tu VI.2s.p como o1 N1 A1
tu és o1 N1 A1 do2 N2
VI.ordem , N1s A1 !
não VT.naoordem o1 N1 A1
VT.ordem o1 N1 e VI.ordem
se VT.2s.p o1 N1 , VI.1s.p eu
porque VT.2s.e o1 N1 A1 , VI.1s.p
@ver.1s.p o1 N1 A1 no2 N2
ó N1s A1 , VI.ordem !
ó N1s do2 N2 , porque VI.2s.p ?
ó T , VT.ordem o1 N1 A1 !
noT T VI1.p o1 N1 A1
doT T @vir1.p um1 N1 A1
o1 N1 A1 @ser1.p como oT T
oT T VIT.p no1 N1 A1
oT T VTT.e o1 N1 A1
e oT T , AT , VIT.p
sobre oT T , N1p A1
entre oT T e o1 N1 A1
será que o1 N1 ainda VI1.p ?
quanto1 N1p A1 VI1.e !
ah , o1 N1 A1 do2 N2 !
e agora , N1s A1 ?
como um1 N1 A1 no2 N2
como quem VT.3s.p um1 N1 A1
N1p de N2s e de N3s
o1 N1 , o2 N2 , o3 N3
A1 o1 N1 , A2 o2 N2
tão A1 o1 N1 do2 N2 !
mais A1 que o1 N1 do2 N2
no1 N1 , no2 N2 , em todo o lado
nem o1 N1 nem o2 N2 A2
sem N1s , sem N2s , sem nada
só N1p A1 e N2p A2
e tudo era N1s A1
era uma vez um1 N1s A1
um dia o1 N1 A1 VI1.f
hoje o1 N1 VI1.p no2 N2
sempre que o1 N1 VI1.p , eu VI.1s.p
depois do1 N1 A1 , o2 N2
antes que o1 N1 A1 VI1.s
desde que o1 N1 VI1.e no2 N2
dá-me o1 N1 A1 , dá-me o2 N2
diz-me onde VI1.p o1 N1 A1
deixa-me VT.inf o1 N1 A1
o1 meu1 N1 A1 , o2 teu2 N2 A2
o1 teu1 N1 A1 VI1.p
no1 teu1 N1p A1
VT.1s.p o1 teu1 N1 A1
esse1 N1 A1 que VT.2s.e
este1 N1 A1 @ser1.p meu1
aquele1 N1 A1 do2 N2
naquele1 N1 A1 , o2 N2 VI2.i
cada1 N1s tem o2 seu2 N2 A2
todo1 o1 N1p A1 VI1.p
nenhum1 N1s A1 VI1.p
algum1 N1 A1 VI1.e
VT.inf o1 N1 , VT.inf o2 N2
é preciso VT.inf o1 N1 A1
a VI.inf , a VI.inf
para VT.inf o1 N1 A1
VI.ger , o1 N1 A1 VI1.p
VI.ordem ! o1 N1 A1 VI1.p
N1s . N2s . N3s
meu Deus , como o1 N1 A1 VI1.p !
Deus VI.3s.p no1 N1 A1
e o1 N1 , meu Deus , VI1.p
o1 N1 — A1 — VI1.p
tudo isto : o1 N1 , o2 N2 A2
o1 N1 VI1.p ; o2 N2 VI2.p
( o1 N1 A1 VI1.p )
pouco1 N1p , muito2 N2p
um1 N1s A1 qualquer
o1 N1 que VT.1s.e no2 N2
o1 N1 que nunca VT.2s.e
ainda que o1 N1 A1 VI1.s
VT.1s.i o1 N1 A1 do2 N2
o1 N1 e o2 N2 VI.3p.p
um1 N1 A1 , um2 N2 A2
o1 N1 VI1.i , A1
o1 N1 A1 VT1.p o2 N2 A2
o1 N1 A1 VT1.e o2 N2 do3 N3
o1 N1 do2 N2 VT1.i o3 N3 A3
o1 N1 de N2s VI1.p no3 N3 A3
no1 N1 A1 , o2 N2 do3 N3 VI2.p
sobre o1 N1 A1 , o2 N2 VI2.i
entre o1 N1 e o2 N2 , o3 N3 A3 VI3.p
eu VT.1s.e o1 N1 A1 do2 N2 A2
eu VT.1s.p o1 N1 do2 N2 , o3 N3 A3
tu VT.2s.e o1 N1 A1 no2 N2
VT.1s.i o1 N1 A1 e o2 N2 A2
o1 N1 A1 , o2 N2 A2 , o3 N3
A1 e A1 , o1 N1 VI1.p
o1 N1 , A1 e A1 , VT1.p o2 N2
como o1 N1 A1 que VT1.p o2 N2
quando o1 N1 A1 VI1.p , o2 N2 VT2.p o3 N3
enquanto o1 N1 VT1.p o2 N2 , o3 N3 VI3.p
o1 N1 VT1.e o2 N2 e o3 N3 A3
há N1p A1 no2 N2 do3 N3
havia um1 N1 A1 no2 N2 do3 N3
o1 N1 do2 N2 A2 @ser1.i A1
o1 N1 A1 @estar1.p no2 N2 A2
o1 N1 @ficar1.e A1 no2 N2 A2
um1 N1 A1 VT1.p o2 N2 A2
cada1 N1s VT1.p um2 N2 A2
todo1 o1 N1 do2 N2 VI1.p
nenhum1 N1s A1 VT1.p o2 N2
pelo1 N1 A1 VI.3p.e o2 N2p A2
VI.ger , o1 N1 A1 VT1.p o2 N2
o1 N1 que VT.1s.e no2 N2 A2
o1 N1 A1 que VT.2s.e no2 N2
ainda VT.1s.p o1 N1 A1 do2 N2
já não VT.1s.p o1 N1 do2 N2 A2
nunca VT.1s.e o1 N1 do2 N2
dá-me o1 N1 A1 e o2 N2 do3 N3
deixa o1 N1 VI.inf no2 N2 A2
VT.ordem o1 N1 A1 do2 N2
não VT.naoordem o1 N1 A1 do2 N2
onde VI1.p o1 N1 A1 , VI2.p o2 N2
que N1s tão A1 no2 N2 A2 !
ó N1s A1 do2 N2 , VI.ordem !
nem o1 N1 A1 nem o2 N2 A2
sem N1s , sem N2s A2 , sem o3 N3
o1 N1 e o2 N2 VT.3p.p o3 N3 A3
o1 N1 A1 e o2 N2 A2 VI.3p.i
no1 N1 do2 N2 , o3 N3 A3 VI3.e
depois do1 N1 A1 , o2 N2 VI2.e
antes que o1 N1 A1 VT1.s o2 N2
até que o1 N1 VT1.s o2 N2 A2
desde que o1 N1 A1 VI1.e no2 N2
sempre que o1 N1 VT1.p o2 N2 , eu VI.1s.p
se o1 N1 VT1.p o2 N2 , eu VI.1s.f
talvez o1 N1 A1 VT1.s o2 N2
que o1 N1 VT1.s o2 N2 A2
o1 N1 VI1.c no2 N2 A2
o1 N1 VT1.f o2 N2 do3 N3
um dia o1 N1 A1 VT1.f o2 N2
tu eras o1 N1 A1 e eu o2 N2 A2
eu @ser.1s.i o1 N1 do2 N2 A2
@ter.1s.p um1 N1 A1 no2 N2 do3 N3
@ver.1s.e o1 N1 A1 VI.inf no2 N2
@ver.1s.p N1p A1 no2 N2 A2
@saber.1s.p que o1 N1 A1 VT1.p o2 N2
não @saber.1s.p se o1 N1 VT1.p o2 N2
@deixar.1s.e o1 N1 A1 no2 N2 A2
o1 meu1 N1 A1 VI1.p no2 N2
o1 teu1 N1 A1 VT1.e o2 meu2 N2
este1 N1 A1 VT1.p o2 N2 do3 N3
aquele1 N1 A1 do2 N2 A2
do1 N1 A1 @vir2.p o2 N2 A2
o1 N1 VT1.p o2 N2 como um3 N3 A3
como um1 N1 A1 no2 N2 do3 N3
N1p A1 , N2p A2 , N3s
o1 N1 A1 de N2s A2
o1 N1 A1 , o2 N2 A2 : tudo VI.3s.p
tudo VI.3s.p no1 N1 A1 do2 N2
nada VT.3s.p o1 N1 A1
ninguém VT.3s.e o1 N1 A1 do2 N2
quem VT.3s.p o1 N1 do2 N2 VT.3s.p o3 N3
o1 N1 A1 VI1.i , A1 e A1
VI.ordem , N1s A1 , sobre o2 N2 !
para onde VI1.p o1 N1 A1 do2 N2 ?
o1 N1 A1 VI1.p ; o2 N2 A2 VI2.p
( o1 N1 A1 VT1.p o2 N2 )
o1 N1 — A1 , A1 — VI1.p
VT.inf o1 N1 A1 , VT.inf o2 N2 A2
é preciso VT.inf o1 N1 A1 do2 N2
para VT.inf o1 N1 A1 no2 N2
o1 N1 VT1.p o2 N2 e o3 N3 VI3.p
o1 N1 A1 ainda VT1.p o2 N2
só o1 N1 A1 VT1.p o2 N2
mas o1 N1 A1 não VT1.p o2 N2
e o1 N1 do2 N2 VI1.i no3 N3
já o1 N1 A1 VT1.e o2 N2
hoje o1 N1 A1 VT1.p o2 N2
ontem o1 N1 A1 VI1.e no2 N2
o1 N1 A1 tem o2 seu2 N2
ao1 N1 A1 , o2 N2 VT2.p o3 N3
pelo1 N1 do2 N2 VI.3p.e N3p A3
num1 N1 A1 , um2 N2 VI2.i
o1 A1 N1 do2 N2 VI1.p
no1 A1 N1 , o2 N2 VI2.i
o1 A1 N1 VT1.e o2 N2 A2
ó A1 N1s , VI.ordem !
o1 N1 A1 VT1.p o2 A2 N2
o1 N1 de N2s A2 VI1.p
o1 N1 VT1.i o2 N2 de N3s
eu VT.1s.p o1 N1 de N2s A2
entre N1p e N2p , o3 N3 A3 VI3.p
é o1 N1 A1 que VT1.p o2 N2
foi o1 N1 A1 que VT1.e o2 N2
era o1 N1 do2 N2 que VI1.i
quem VT.3s.e o1 N1 , quem VT.3s.e o2 N2 ?
não há N1s nem N2s no3 N3 A3
o1 N1 VI1.p como VI2.p um2 N2 A2
VT.1s.e o1 N1 e o2 N2 A2
VT.1s.f o1 N1 A1 do2 N2
VT.2s.f o1 N1 A1 no2 N2
@ir.1s.p VT.inf o1 N1 A1
@ir.1s.i VT.inf o1 N1 do2 N2
@poder.1s.p VT.inf o1 N1 A1
@querer.1s.p VT.inf o1 N1 do2 N2
@dizer.3p.p que o1 N1 A1 VI1.e
@dar.1s.p o1 N1 A1 ao2 N2
@dar.2s.e o1 N1 do2 N2 ao3 N3 A3
o1 N1 VI1.i A1 e A1 no2 N2
e o1 N1 A1 , e o2 N2 A2
e VI1.p o1 N1 , e VI2.p o2 N2
VI1.p o1 N1 A1 no2 N2
VI1.i o1 N1 , VI2.i o2 N2
VT1.p o1 N1 o2 N2 A2
o1 N1 VI1.p com o2 N2 A2
com N1p A1 , o2 N2 VI2.i
VT.1s.e o1 N1 com o2 N2 A2
o1 N1 A1 VI1.i com N2p
com o1 meu1 N1 A1 , VI.1s.p
o1 N1 VI1.p em N2p A2
em teu1 N1 A1 , o2 N2 VI2.p
em cada1 N1s há um2 N2 A2
em meu1 N1 A1 VI.3s.p o2 N2s
o1 N1 @ser1.p de N2s
um1 N1 de N2s A2
N1p de N2s , N3p de N4s
o1 N1 , de N2s A2 , VI1.p
longe do1 N1 A1 , o2 N2 VI2.p
perto do1 N1 , VT.1s.p o2 N2
dentro do1 N1 A1 há N2p
além do1 N1 , o2 N2 A2
o1 N1 VI1.p e VI1.p
o1 N1 A1 VI1.i e VI1.i
o1 N1 que VI1.p e o2 N2 que VT2.p o3 N3
o1 N1 A1 que me VT1.e
tu que me VT.2s.e o1 N1 A1
se me VT.2s.p , o1 N1 VI1.p
o1 N1 já não VI1.p no2 N2
não há N1s A1 no2 N2
não me VT.2s.p o1 N1 A1
ninguém me VT.3s.e o1 N1
já me VT1.e o1 N1 A1
o1 N1 não se VT1.p
o1 N1 VT1.p -me o2 N2 A2
VT.ordem -me o1 N1 A1
meu1 N1 A1 , teu2 N2 A2
meu1 N1 VI1.p no2 N2 A2
teu1 N1 A1 @ser1.p o2 N2 do3 N3
N1p A1 VI1.p no2 N2
N1p A1 e N2p A2
o1 N1 @ser1.p A1 e A1
o1 N1 @ser1.i A1 como N2p
o1 N1 @ser1.p A1 , o2 N2 @ser2.p A2
e o1 N1 @ser1.i A1
foi assim que o1 N1 VT1.e o2 N2
e eu , que VT.1s.i o1 N1 , VI.1s.e
também eu VT.1s.e o1 N1 A1
e tu , N1s A1 , VI.2s.p
há N1p que VI1.p
há N1p de N2s que VI1.p no3 N3
e o1 N1 que VT1.p o2 N2
o1 N1 , que VI1.p , VT1.p o2 N2
tudo o que VT.1s.e foi o1 N1s A1
de N1s em N2s , o3 N3 VI3.p
se o1 N1 VI1.p , que VI2.s o2 N2
com N1s e com N2s A2
que o1 N1 VI1.s e que o2 N2 VI2.s
como se fosse um1 N1s A1
como se o1 N1s fosse A1
o1 N1 @ser1.p de N2s e de N3s
nada se VT.3s.p no1 N1 A1
tudo se VT.3s.e no1 N1 do2 N2
o1 N1 que se VT1.p no2 N2
@saber.1s.p que o1 N1 VI1.p e que o2 N2 VI2.p
o1 N1 com que VT.1s.e o2 N2
o1 N1 em que VI.1s.i
não VT.1s.p nem o1 N1 nem o2 N2
e o1 N1 , e o2 N2 , e o3 N3
é de N1s o2 N2 que VT.1s.p
o1 N1 que VT.1s.i era de N2s
foi no1 N1 que VT.1s.e o2 N2 A2
há em cada1 N1s um2 N2 que VI2.p
o1 N1 , o2 N2 e o3 N3 A3 VI.3p.e
e eu , que VI.1s.i , VT.1s.e o1 N1
quem VT.3s.p o1 N1 não VT.3s.p o2 N2
o1 N1 que VT1.p é o2 N2 que VT2.p
"""

FIM_DE_FRASE = [("", 33), (",", 36), (".", 8), (";", 7), (":", 3), ("…", 4), ("—", 1)]
FIM_DE_ESTROFE = [(".", 52), ("!", 14), ("…", 14), ("", 12), ("?", 2), (";", 3), (":", 3)]
# O último verso do poema acaba sempre a fechar (nunca em vírgula, dois pontos ou sem nada).
FIM_DO_POEMA = [(".", 70), ("!", 14), ("…", 14), ("?", 2)]


class Ficha:
    __slots__ = ("tipo", "ref", "extra", "txt")

    def __init__(self, tipo, ref=None, extra=None, txt=None):
        self.tipo, self.ref, self.extra, self.txt = tipo, ref, extra, txt


def ler_molde(s):
    out = []
    for t in s.split():
        m = re.fullmatch(r"N(\d)([sp]?)", t)
        if m:
            out.append(Ficha("N", m.group(1), m.group(2)))
            continue
        m = re.fullmatch(r"A(\d|T)", t)
        if m:
            out.append(Ficha("A", m.group(1)))
            continue
        m = re.fullmatch(r"V([IT])(\d|T)?\.(.+)", t)
        if m:
            out.append(Ficha("V", m.group(2), (m.group(1), m.group(3))))
            continue
        m = re.fullmatch(r"@([a-z]+)(\d|T)?\.(.+)", t)
        if m:
            out.append(Ficha("M", m.group(2), (m.group(1), m.group(3))))
            continue
        if t in ("T", "Tp"):
            out.append(Ficha("T", "T", "p" if t == "Tp" else ""))
            continue
        m = re.fullmatch(r"([a-z]+)(\d|T)", t)
        if m and m.group(1) in DET:
            out.append(Ficha("D", m.group(2), m.group(1)))
            continue
        out.append(Ficha("L", txt=t))
    return out


# ---------------------------------------------------------------------------------------------
# Códigos de Huffman canónicos (pesos inteiros; desempate pela ordem na lista)

def huffman(pesos):
    n = len(pesos)
    if n == 1:
        return [""]
    h = [(w, i, i) for i, w in enumerate(pesos)]
    heapq.heapify(h)
    pai, prox = {}, n
    while len(h) > 1:
        w1, o1, a = heapq.heappop(h)
        w2, o2, b = heapq.heappop(h)
        pai[a] = pai[b] = prox
        heapq.heappush(h, (w1 + w2, min(o1, o2), prox))
        prox += 1
    raiz = h[0][2]
    comp = []
    for i in range(n):
        k, x = 0, i
        while x != raiz:
            x = pai[x]
            k += 1
        comp.append(k)
    # Canónico: por (comprimento, índice).
    ordem = sorted(range(n), key=lambda i: (comp[i], i))
    codigos = [""] * n
    c, ultimo = 0, comp[ordem[0]]
    for j, i in enumerate(ordem):
        if j:
            c = (c + 1) << (comp[i] - ultimo)
            ultimo = comp[i]
        codigos[i] = format(c, "b").zfill(comp[i])
    return codigos


class Arvore:
    def __init__(self, codigos):
        self.cod = codigos
        self.por = {c: i for i, c in enumerate(codigos)}

    def ler(self, bits):
        c = ""
        while c not in self.por:
            c += bits.bit()
        return self.por[c]


# ---------------------------------------------------------------------------------------------
# O formato: léxico, pesos, códigos e dicionário de leitura

ALFA = float(os.environ.get("VERSO_ALFA", "0.6"))


def frequencia(ws):
    """Peso de um lema: a frequência das suas formas, achatada (freq^ALFA) para não repetir as
    mais comuns demasiado. Inteiro, para o código ser o mesmo em qualquer máquina."""
    try:
        from wordfreq import word_frequency
    except ImportError:
        return 1
    return max(1, round((sum(word_frequency(w, "pt") for w in ws) * 1e6) ** ALFA * 100))


def falta_no_portugues(ws):
    from wordfreq import word_frequency
    return [w for w in ws if word_frequency(w, "pt") < 1e-8]


class Formato:
    def __init__(self, relatorio=False):
        lx = ler_lexico()
        self.temas = lx["T"]
        moldes = [ler_molde(s) for s in MOLDES.strip().split("\n")]
        usados = {f.extra[1] for m in moldes for f in m if f.tipo == "V"}
        tempos = set()
        for u in usados:
            p = u.split(".")
            if p[0] in ("inf", "ger", "ordem", "naoordem"):
                tempos.add(p[0])
            elif len(p) == 1:
                tempos.update(p[0] + pe for pe in ("3s", "3p"))
            else:
                tempos.add(p[1] + p[0])
        tempos.update({"inf"})
        self.tempos = sorted(tempos)
        # Literais dos moldes e decoração: nunca podem ser palavras de dados.
        lit = set()
        for m in moldes:
            for f in m:
                if f.tipo == "L":
                    lit.update(dobra(w) for w in PALAVRA.findall(f.txt))
                elif f.tipo == "M":
                    v = VERBOS_MOLDE[f.extra[0]]
                    for k, x in v.items():
                        lit.update(dobra(y) for y in (x if isinstance(x, list) else [x]))
                elif f.tipo == "D":
                    lit.update(dobra(x) for x in DET[f.extra])
        for t in self.temas.values():
            for n in t["nomes"]:
                lit.update((dobra(n["sg"]), dobra(n["pl"])))
            for tt in t["titulos"]:
                lit.update(dobra(w) for w in PALAVRA.findall(tt))
        lit.update(dobra(w) for w in PALAVRA.findall(" ".join(DESAFIO)))
        lit.update({"ó", "o", "deus", "fosse", "foi"})
        for formas in DET.values():
            lit.update(dobra(x) for x in formas)
        self.literais = lit
        # Formas de cada lema.
        listas = {"N": [], "A": [], "VI": [], "VT": []}
        for e in lx["N"]:
            listas["N"].append((e, [e["sg"], e["pl"]]))
        for e in lx["A"]:
            listas["A"].append((e, list(e["f"])))
        for k in ("VI", "VT"):
            for e in lx[k]:
                listas[k].append((e, [e["f"][t] for t in self.tempos]))
        rimas = {cl: [(e, [e["lema"]]) for e in ws] for cl, ws in lx["R"].items()}
        # Formas que não existem no português escrito (erro de morfologia ou palavra rara demais).
        self.inexistentes = []
        try:
            for k, itens in listas.items():
                fica = []
                for e, fs in itens:
                    # Só as formas comuns: as raras (tu cantaste, cantariam) podem faltar nas contagens.
                    comuns = fs if k in ("N", "A") else [e["f"][t] for t in ("p1s", "p3s", "p3p", "e1s", "e3s", "i3s", "inf", "ger", "s3s")]
                    falta = falta_no_portugues(comuns)
                    if falta:
                        self.inexistentes.append((k, e["lema"], falta))
                    else:
                        fica.append((e, fs))
                listas[k] = fica
        except ImportError:
            pass
        # Colisões: uma forma (sem acentos) só pode ser de um lema, e nunca de um literal.
        retirados = []
        while True:
            dono = {}
            for nome, itens in list(listas.items()) + [("R:" + c, v) for c, v in rimas.items()]:
                for i, (e, fs) in enumerate(itens):
                    for f in fs:
                        dono.setdefault(dobra(f), set()).add((nome, e["lema"]))
            pior = None
            for f, ds in dono.items():
                if f in lit:
                    pior = (f, sorted(ds)[0])
                    break
            for f, ds in dono.items():
                if pior:
                    break
                if len(ds) > 1:
                    # sorted(ds) antes: com pesos iguais (alfa 0, ponto 7), o desempate seguia a ordem do
                    # conjunto, que muda de processo para processo. Com pesos diferentes (v5) não muda nada.
                    cands = sorted(sorted(ds), key=lambda d: frequencia(self._formas(listas, rimas, d)))
                    pior = (f, cands[0])
                    break
            if not pior:
                break
            f, (nome, lema) = pior
            retirados.append((lema, nome, f))
            if nome.startswith("R:"):
                c = nome[2:]
                rimas[c] = [x for x in rimas[c] if x[0]["lema"] != lema]
            else:
                listas[nome] = [x for x in listas[nome] if x[0]["lema"] != lema]
        self.retirados = retirados
        self.listas = {k: [e for e, _ in v] for k, v in listas.items()}
        self.rimas = {c: [e for e, _ in v] for c, v in rimas.items() if len(v) >= 4}
        # Pesos e códigos.
        self.cod = {}
        for k, v in listas.items():
            self.cod[k] = Arvore(huffman([frequencia(fs) for _, fs in v]))
        for c, v in rimas.items():
            if c in self.rimas:
                self.cod["R:" + c] = Arvore(huffman([frequencia(fs) for _, fs in v]))
        # Dicionário de leitura: forma → (lista, índice).
        self.ler = {}
        for k, v in listas.items():
            for i, (e, fs) in enumerate(v):
                for f in fs:
                    self.ler[dobra(f)] = (k, i)
        for c, v in rimas.items():
            if c in self.rimas:
                for i, (e, fs) in enumerate(v):
                    self.ler[dobra(e["lema"])] = ("R:" + c, i)
        self.rima_de = {dobra(e["lema"]): c for c, v in self.rimas.items() for e in v}
        self.moldes = [(s, m) for s, m in zip(MOLDES.strip().split("\n"), moldes)]
        if relatorio:
            self.relatorio()

    @staticmethod
    def _formas(listas, rimas, d):
        nome, lema = d
        itens = rimas[nome[2:]] if nome.startswith("R:") else listas[nome]
        for e, fs in itens:
            if e["lema"] == lema:
                return fs
        return [lema]

    def relatorio(self):
        print("retirados por formas inexistentes:", len(self.inexistentes))
        for r in self.inexistentes:
            print("  ", r)
        print("retirados por colisão:", len(self.retirados))
        for r in self.retirados:
            print("  ", r)
        for k in ("N", "A", "VI", "VT"):
            c = self.cod[k].cod
            print(f"{k}: {len(c)} lemas, {sum(len(x) for x in c) / len(c):.1f} bits em média por lema, "
                  f"{self.bits_medios(k):.2f} bits por palavra (com as frequências)")
        for cl in self.rimas:
            print(f"R:{cl}: {len(self.rimas[cl])} palavras, {self.bits_medios('R:' + cl):.2f} bits por palavra")

    def bits_medios(self, k):
        c = self.cod[k].cod
        return sum(len(x) * 2.0 ** -len(x) for x in c)


DESAFIO = [
    "Vou dizer-te o que sei", "E digo-te o que sei", "Já que vens ao desafio", "Aceito o teu desafio",
    "Disseste o que querias", "Também eu tenho que dizer", "Pois então, aqui vai", "Agora é a minha vez",
]


# ---------------------------------------------------------------------------------------------
# Bits

class Bits:
    """Lê os bits dos dados; quando acabam, dá bits ao acaso (o leitor ignora o que vier a mais)."""

    def __init__(self, dados, rng):
        self.b = "".join(format(x, "08b") for x in dados)
        self.i = 0
        self.rng = rng

    @property
    def acabou(self):
        return self.i >= len(self.b)

    def bit(self):
        if self.i < len(self.b):
            r = self.b[self.i]
        else:
            r = "1" if self.rng.random() < 0.5 else "0"
        self.i += 1
        return r


# ---------------------------------------------------------------------------------------------
# Escrever

def cap(s):
    return s[:1].upper() + s[1:]


class Escritor:
    def __init__(self, F, rng, rima=False):
        self.F, self.rng, self.rima = F, rng, rima

    TROCA_DET = {
        "o": [("este", 3), ("esse", 2), ("aquele", 3), ("um", 6), ("outro", 1)],
        "do": [("deste", 3), ("desse", 2), ("daquele", 3), ("dum", 4)],
        "no": [("neste", 3), ("nesse", 2), ("naquele", 3), ("num", 4)],
    }

    def _outro_det(self, molde, k, d):
        """Às vezes "o barco" passa a "aquele barco" ou "um barco" (não muda os dados)."""
        if d not in self.TROCA_DET or self.rng.random() >= 0.3:
            return d
        antes = molde[k - 1] if k > 0 else None
        depois = molde[k + 1] if k + 1 < len(molde) else None
        if (antes is not None and antes.tipo == "D") or (depois is not None and depois.tipo == "D"):
            return d  # "todo o", "o meu": fica como está
        if depois is not None and depois.tipo == "L" and depois.txt in ("que",):
            return d
        alt = self.TROCA_DET[d]
        return self.rng.choices([x for x, _ in alt], weights=[w for _, w in alt])[0]

    def _det(self, d, g, n):
        return DET[d][(0 if g == "m" else 1) + (2 if n == "p" else 0)]

    def verso(self, bits, molde, tema, fim_rima=None):
        """Um verso com o molde dado. fim_rima: classe de rima para o último substantivo."""
        F, rng = self.F, self.rng
        nomes = {}
        # Número de cada substantivo (sorteado) e o tema.
        for f in molde:
            if f.tipo == "N" and f.ref not in nomes:
                nomes[f.ref] = {"n": f.extra or ("p" if rng.random() < 0.28 else "s")}
        tn = rng.choice(F.temas[tema]["nomes"])
        nomes["T"] = {"n": "s", "g": tn["g"], "txt": tn["sg"]}
        ult_n = max((i for i, f in enumerate(molde) if f.tipo == "N"), default=None)
        # Palavras de dados pela ordem do verso (é a ordem em que o leitor as encontra).
        out = []
        for i, f in enumerate(molde):
            if f.tipo == "N":
                d = nomes[f.ref]
                if fim_rima and i == ult_n:
                    e = F.rimas[fim_rima][F.cod["R:" + fim_rima].ler(bits)]
                    d.update(g=e["g"], n="s", txt=e["lema"])
                else:
                    e = F.listas["N"][F.cod["N"].ler(bits)]
                    d.update(g=e["g"], txt=e["pl"] if d["n"] == "p" else e["sg"])
                out.append(("N", f.ref))
            elif f.tipo == "A":
                e = F.listas["A"][F.cod["A"].ler(bits)]
                out.append(("A", e))
            elif f.tipo == "V":
                k = "V" + f.extra[0]
                e = F.listas[k][F.cod[k].ler(bits)]
                out.append(("V", e))
            else:
                out.append((f.tipo, None))
        # Texto.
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
                d = nomes[f.ref]
                pal.append(self._det(self._outro_det(molde, k, f.extra), d["g"], d["n"]))
            elif f.tipo == "V":
                pal.append(e["f"][self._tempo(f, nomes)])
            elif f.tipo == "M":
                v, t = f.extra
                pal.append(self._molde_verbo(v, t, f.ref, nomes))
            else:
                pal.append(f.txt)
        return pal

    @staticmethod
    def _tempo(f, nomes):
        t = f.extra[1]
        if t in ("inf", "ger", "ordem", "naoordem"):
            return t
        p = t.split(".")
        if len(p) == 2:
            return p[1] + p[0]
        n = nomes[f.ref]["n"]
        return t + ("3p" if n == "p" else "3s")

    @staticmethod
    def _molde_verbo(v, t, ref, nomes):
        V = VERBOS_MOLDE[v]
        if t == "inf":
            return V["inf"]
        p = t.split(".")
        if len(p) == 2:
            pe, tp = p
        else:
            tp = p[0]
            pe = "3p" if nomes[ref]["n"] == "p" else "3s"
        return V[tp][PESSOAS.index(pe)]

    def junta(self, pal):
        s = ""
        for w in pal:
            if w in (",", ".", ";", ":", "!", "?", "…", ")") or w.startswith("-"):
                s = s.rstrip() + w
            elif w == "(":
                s += " ("
            elif s.endswith("("):
                s += w
            else:
                s += (" " if s else "") + w
        s = s.replace("( ", "(")
        # Maiúscula no início e depois de ". ! ?" a meio do verso; "ó" e "Deus".
        s = re.sub(r"([.!?] )([a-záéíóúâêôãõç])", lambda m: m.group(1) + m.group(2).upper(), s)
        s = re.sub(r"\bó\b", "ó", s)
        return cap(s.strip())

    def poema(self, dados, desafio=None):
        """Bits → poema. desafio: (tema, rima) do poema a que se responde (desgarrada)."""
        F, rng = self.F, self.rng
        bits = Bits(dados, rng)
        tema = desafio[0] if desafio else rng.choice(sorted(F.temas))
        titulo = rng.choice(F.temas[tema]["titulos"])
        # Métrica do poema: o escritor escolhe, de entre os moldes, o verso que mais se aproxima.
        self.meta = rng.choices([10, 12, 8, 11, 7], weights=[40, 18, 16, 14, 12])[0]
        estrofes, recentes = [], []
        primeira = True
        while not bits.acabou or not estrofes:
            if primeira and desafio:
                padrao = [None, "A", None, "A"]
            else:
                tam = 4 if self.rima else rng.choices([2, 3, 4, 5, 6, 8], weights=[5, 11, 44, 8, 6, 10])[0]
                padrao = esquema(tam, rng)
            rimas = {}
            if primeira and desafio and desafio[1] in F.rimas:
                rimas["A"] = (desafio[1], set())
            est = []
            for j, g in enumerate(padrao):
                if primeira and desafio and j == 0:
                    est.append(rng.choice(DESAFIO))
                    continue
                est.append(self._linha(bits, tema, rimas, g, recentes, j == len(padrao) - 1))
            primeira = False
            estrofes.append(est)
        return cap(titulo) + "\n\n" + "\n\n".join("\n".join(e) for e in estrofes)

    def _linha(self, bits, tema, rimas, g, recentes, ultimo):
        """Um verso: experimenta vários moldes com os mesmos bits e fica com o que rima e mede melhor."""
        F, rng = self.F, self.rng
        janela = set(recentes[-60:])
        livres = [m for m in F.moldes if m[0] not in janela]
        # Num verso que rima, a rima tem de cair numa palavra de dados (não num fim fixo como "um dia").
        amostra = [m for m in livres if fim_de_dados(m[1])] if g else rng.sample(livres, min(40, len(livres)))
        i0 = bits.i
        ops = []
        for nome, molde in amostra:
            bits.i = i0
            pal = self.verso(bits, molde, tema)
            ws = [w.lower() for w in pal if PALAVRA.fullmatch(w)]
            if not ws:
                continue
            ops.append((nome, pal, bits.i, rima(ws[-1]), dobra(ws[-1]), silabas(ws), self._nomes))
        if g:
            if g in rimas:
                term, usadas = rimas[g]
                boas = [o for o in ops if o[3] == term and o[4] not in usadas]
            else:
                boas = [o for o in ops if o[3] in F.rimas]
            if not boas:
                # Nenhum molde rimou: o último substantivo vem da lista de rimas.
                term = rimas[g][0] if g in rimas else rng.choice(sorted(F.rimas))
                boas = []
                for nome, molde in livres:
                    if not acaba_em_n(molde):
                        continue
                    bits.i = i0
                    pal = self.verso(bits, molde, tema, term)
                    ws = [w.lower() for w in pal if PALAVRA.fullmatch(w)]
                    boas.append((nome, pal, bits.i, term, dobra(ws[-1]), silabas(ws), self._nomes))
            ops = boas
        melhor = min(abs(o[5] - self.meta) for o in ops)
        nome, pal, fim, term, ult, _, nomes = rng.choice([o for o in ops if abs(o[5] - self.meta) == melhor])
        bits.i = fim
        recentes.append(nome)
        if g:
            rimas.setdefault(g, (term, set()))[1].add(ult)
        if ultimo and bits.acabou:
            ultimo = 2  # a última estrofe: este é o último verso do poema
        pal = self._fim(pal, ultimo)
        # Personificação: às vezes um substantivo com maiúscula (o leitor não liga a maiúsculas).
        pal = [w[:1].upper() + w[1:] if w in nomes and rng.random() < 0.09 else w for w in pal]
        return self.junta(pal)

    def _fim(self, pal, ultimo):
        """A pontuação do fim do verso. ultimo: 0 no meio da estrofe, 1 no fim, 2 no fim do poema."""
        rng = self.rng
        if ultimo == 2:
            if pal and pal[-1] in ("?", "!", "…"):
                return pal
            if pal and pal[-1] in (":", ";", ","):
                pal = pal[:-1]
            tab = FIM_DO_POEMA
            p = rng.choices([x for x, _ in tab], weights=[w for _, w in tab])[0]
            return pal + [p]
        if pal and pal[-1] in ("?", "!", "…", ":"):
            return pal
        tab = FIM_DE_ESTROFE if ultimo else FIM_DE_FRASE
        p = rng.choices([x for x, _ in tab], weights=[w for _, w in tab])[0]
        return pal + ([p] if p else [])


def fim_de_dados(fs):
    """A última palavra do verso vem de uma lista de dados."""
    for f in reversed(fs):
        if f.tipo == "L" and not PALAVRA.search(f.txt):
            continue
        return f.tipo in ("N", "A", "V")
    return False


def acaba_em_n(fs):
    """O último substantivo é o fim do verso (só pontuação depois) e pode ir no singular."""
    k = max((i for i, f in enumerate(fs) if f.tipo == "N"), default=None)
    return k is not None and all(f.tipo == "L" and not PALAVRA.search(f.txt) for f in fs[k + 1:]) and fs[k].extra != "p"


def esquema(tam, rng):
    """Que versos rimam na estrofe (None = livre; a mesma letra = rimam entre si). O último rima sempre."""
    if tam == 2:
        return ["A", "A"]
    if tam == 3:
        return ["A", None, "A"]
    if tam == 4:
        return rng.choices([[None, "A", None, "A"], ["A", "B", "A", "B"], ["A", "A", "B", "B"]], weights=[60, 25, 15])[0]
    if tam == 5:
        return [None, "A", None, None, "A"]
    if tam == 6:
        return [None, "A", None, "A", None, "A"]
    return [None, "A", None, "A", None, "B", None, "B"]


# ---------------------------------------------------------------------------------------------
# Ler

def ler(F, texto):
    bits = []
    for w in PALAVRA.findall(texto):
        k = F.ler.get(dobra(w))
        if k:
            bits.append(F.cod[k[0]].cod[k[1]])
    b = "".join(bits)
    return bytes(int(b[i:i + 8], 2) for i in range(0, len(b) - 7, 8))


def desafio(F, texto):
    """(tema, classe de rima) de um poema recebido, para a resposta em desgarrada."""
    linhas = [x for x in texto.strip().split("\n") if x.strip()]
    if not linhas:
        return None
    ws = [dobra(w) for w in PALAVRA.findall(texto)]
    conta = {t: sum(1 for w in ws if w in {dobra(n["sg"]) for n in d["nomes"]} | {dobra(n["pl"]) for n in d["nomes"]}) for t, d in F.temas.items()}
    tema = max(sorted(conta), key=lambda t: conta[t])
    ult = [dobra(w) for w in PALAVRA.findall(linhas[-1])]
    classe = F.rima_de.get(ult[-1]) if ult else None
    return tema, classe


# ---------------------------------------------------------------------------------------------
# Tamanhos (como no selo v5: nonce 12 + etiqueta 4 + tamanho cifrado 2 + mensagem, arredondado)

def balde(n):
    """Tamanhos possíveis: 128, 144, 160... 256, 288, 320... (oito por oitava: no máximo +12,5%)."""
    k = 128
    while True:
        for j in range(8):
            b = k + k * j // 8
            if n <= b:
                return b
        k *= 2


def tamanho_v5(pgp, codigo):
    # A Moldura tira uns 30 bytes ao PGP; a Quinas põe 8 com código.
    m = pgp - 30 + (8 if codigo else 0)
    return 12 + 4 + balde(2 + m)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("modo", choices=["amostras", "exemplo", "verificar"])
    ap.add_argument("saida", nargs="?")
    ap.add_argument("--n", type=int, default=300)
    ap.add_argument("--rima", action="store_true")
    ap.add_argument("--semente", type=int, default=1)
    ap.add_argument("--bytes", type=int, default=0)
    ap.add_argument("--tamanhos", help="poemas-app.txt: usa os tamanhos de PGP de lá")
    a = ap.parse_args()
    # Sem o wordfreq, o Formato não falha: dá pesos todos iguais e não tira as formas que não existem,
    # ou seja, outro poema, que já não é o da app. Medir esse poema enganava (aconteceu na 1.9, ao
    # começar o ponto 7: a primeira análise foi deitada fora). Como o exportar.py, recusa.
    try:
        import wordfreq  # noqa: F401
    except ImportError:
        sys.exit("Precisa do wordfreq (por exemplo num venv): sem ele o poema sai diferente do da app.")
    F = Formato(relatorio=a.modo == "verificar")
    rng = random.Random(a.semente)
    E = Escritor(F, rng, rima=a.rima)
    if a.modo == "verificar":
        erros = 0
        for t in range(200):
            dados = bytes(rng.randrange(256) for _ in range(rng.randrange(20, 400)))
            p = E.poema(dados)
            if ler(F, p)[:len(dados)] != dados:
                erros += 1
        print("ida e volta: erros", erros, "em 200")
        return
    if a.modo == "exemplo":
        n = a.bytes or tamanho_v5(200, True)
        dados = bytes(rng.randrange(256) for _ in range(n))
        p = E.poema(dados)
        print(p)
        print(f"\n({n} bytes, {sum(1 for x in p.split(chr(10)) if x.strip()) - 1} versos)")
        d = desafio(F, p)
        print("\n--- resposta em desgarrada", d)
        print(E.poema(bytes(rng.randrange(256) for _ in range(n)), desafio=d))
        return
    tamanhos = []
    if a.tamanhos:
        for linha in open(a.tamanhos, encoding="utf-8"):
            m = re.match(r"### .*codigo=(\w+).*pgp=(\d+)", linha)
            if m:
                tamanhos.append(tamanho_v5(int(m.group(2)), m.group(1) == "sim"))
    with open(a.saida, "w", encoding="utf-8") as f:
        for i in range(a.n):
            n = tamanhos[i % len(tamanhos)] if tamanhos else tamanho_v5(rng.choice([161, 239, 408, 494]), True)
            dados = bytes(rng.randrange(256) for _ in range(n))
            p = E.poema(dados)
            assert ler(F, p)[:n] == dados
            versos = sum(1 for x in p.split("\n") if x.strip())
            f.write(f"### n={i} bytes={n} versos={versos}\n{p}\n\n")


if __name__ == "__main__":
    main()
