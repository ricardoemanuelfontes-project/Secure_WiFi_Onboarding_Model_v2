"""
Texto português para o detetor: ortografia antiga → atual, palavras, palavras pequenas, língua,
sílabas métricas e rima.

Tudo são aproximações simples e iguais para os dois lados (poesia verdadeira e disfarces). O que
interessa é que não deem vantagem a nenhum: a ortografia antiga do Gutenberg ("ella", "n'um",
"cahir") é passada para a atual para que o detetor não aprenda a separar "1890" de "2026".
"""
import re
import unicodedata

# ---------------------------------------------------------------------------------------------
# Ortografia

# Formas antigas frequentes que as regras gerais (abaixo) não resolvem.
ANTIGAS = {
    "êle": "ele", "êles": "eles", "êste": "este", "êstes": "estes", "êsse": "esse", "êsses": "esses",
    "aquêle": "aquele", "aquêles": "aqueles", "sôbre": "sobre", "côr": "cor", "côres": "cores",
    "dêle": "dele", "dêles": "deles", "nêle": "nele", "nêles": "neles", "dêste": "deste", "nêste": "neste",
    "dêsse": "desse", "nêsse": "nesse", "fôr": "for", "fôra": "fora", "fôsse": "fosse", "tôda": "toda",
    "tôdas": "todas", "tôdo": "todo", "tôdos": "todos", "mêdo": "medo", "mêsmo": "mesmo",
    "mêsma": "mesma", "mêsmos": "mesmos", "mêsmas": "mesmas", "dôr": "dor", "dôres": "dores",
    "flôr": "flor", "flôres": "flores", "amôr": "amor", "ôlho": "olho", "ôlhos": "olhos", "nôvo": "novo",
    "fôgo": "fogo", "jôgo": "jogo", "sôpro": "sopro", "tôrre": "torre", "pôço": "poço", "fôlha": "folha",
    "fôlhas": "folhas", "sêr": "ser", "vêr": "ver", "lêr": "ler", "têr": "ter", "dêr": "der", "pêso": "peso",
    "mãi": "mãe", "mãis": "mães", "pae": "pai", "paes": "pais", "cousa": "coisa", "cousas": "coisas",
    "dous": "dois", "hontem": "ontem", "egreja": "igreja", "egual": "igual", "eguaes": "iguais",
    "logar": "lugar", "logares": "lugares", "emfim": "enfim", "emquanto": "enquanto", "comtudo": "contudo",
    "tambem": "também", "alguem": "alguém", "ninguem": "ninguém", "porem": "porém", "atraz": "atrás",
    "atravez": "através", "ha": "há", "á": "à", "ás": "às", "vae": "vai", "cae": "cai", "sae": "sai",
    "trae": "trai", "attrae": "atrai", "portuguez": "português", "mez": "mês", "francez": "francês",
    "inglez": "inglês", "cortez": "cortês", "burguez": "burguês", "camponez": "camponês", "freguez": "freguês",
    "teem": "têm", "veem": "vêem", "creança": "criança", "creanças": "crianças", "idéa": "ideia",
    "idéas": "ideias", "europêa": "europeia", "assembléa": "assembleia",
    "co'a": "com a", "co'as": "com as", "c'o": "com o", "c'os": "com os", "c'as": "com as",
    "p'ra": "pra", "pr'a": "pra", "pr'o": "pro", "p'lo": "pelo", "p'la": "pela", "minh'alma": "minha alma",
}
_GRAVE = str.maketrans("àèìòù", "aeiou")


def _palavra_atual(w):
    """Uma palavra (minúsculas) na ortografia atual."""
    if w in ANTIGAS:
        return ANTIGAS[w]
    if "ph" in w: w = w.replace("ph", "f")
    if "th" in w: w = w.replace("th", "t")
    if "rh" in w: w = w.replace("rh", "r")
    if "chr" in w: w = w.replace("chr", "cr")
    if "chl" in w: w = w.replace("chl", "cl")
    if "y" in w: w = w.replace("y", "i")
    w = re.sub(r"([aeiouáéíóúâêôãõ])h([aeiouáéíóúâêôãõ])", r"\1\2", w)  # cahir → cair
    w = re.sub(r"(ll|mm|nn|tt|pp|ff|cc|dd|gg|bb)", lambda m: m.group(1)[0], w)  # anno → ano
    w = re.sub(r"^sc([eiéíê])", r"c\1", w)  # scena → cena
    # Acento grave de sílaba átona (1911-1973: "sòmente") sai; o "à" e o "àquele" ficam.
    if w not in ("à", "às") and not w.startswith(("àquel", "àquil")):
        w = w.translate(_GRAVE)
    return ANTIGAS.get(w, w)


def atual(texto):
    """O texto com a ortografia antiga passada para a atual (só nas palavras; o resto fica)."""
    texto = unicodedata.normalize("NFC", texto).replace("’", "'").replace("‘", "'")
    # Contrações com apóstrofo: d'ella → della → dela, n'um → num.
    texto = re.sub(r"(?i)\b([dn])'(?=[a-záéíóúâêôh])", r"\1", texto)

    def troca(m):
        w = m.group(0)
        low = w.lower()
        novo = _palavra_atual(low)
        if novo == low:
            return w
        return novo.capitalize() if w[:1].isupper() else novo

    texto = re.sub(r"[a-záéíóúâêôãõàèìòùçüy']+", troca, texto, flags=re.I)
    return texto.replace("'", " ")


LETRAS = "a-záéíóúâêôãõàçü"
_PALAVRA = re.compile(rf"[{LETRAS}]+", re.I)


def palavras(linha):
    """As palavras de uma linha, em minúsculas (os hífenes separam: "amo-te" → "amo", "te")."""
    return [w.lower() for w in _PALAVRA.findall(linha)]


def sem_acentos(s):
    return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")


# ---------------------------------------------------------------------------------------------
# Palavras pequenas (classe fechada): artigos, preposições e contrações, pronomes, conjunções,
# advérbios frequentes e as formas mais comuns de ser, estar, ter e haver. É conhecimento geral
# da língua, não sai do corpus nem da app.
PEQUENAS = sorted(set("""
o a os as um uma uns umas de do da dos das em no na nos nas num numa nuns numas dum duma
ao à aos às por pelo pela pelos pelas para pra pro com sem sob sobre entre até contra desde
ante após perante trás que se e ou nem mas porém pois porque como quando onde enquanto se
embora logo então já não sim só também ainda mais menos muito pouco tão tanto quanto bem mal
aqui ali lá cá aí hoje ontem amanhã sempre nunca jamais assim agora depois antes
eu tu ele ela nós vós eles elas me te se lhe lhes nos vos mim ti si comigo contigo consigo
meu minha meus minhas teu tua teus tuas seu sua seus suas nosso nossa nossos nossas
vosso vossa vossos vossas este esta estes estas esse essa esses essas aquele aquela aqueles
aquelas isto isso aquilo deste desta destes destas desse dessa disso disto daquele daquela
daquilo neste nesta nisto nesse nessa nisso naquele naquela naquilo dele dela deles delas
nele nela neles nelas qual quais quem cujo cuja todo toda todos todas tudo nada nenhum
nenhuma algum alguma alguns algumas outro outra outros outras cada mesmo mesma
é são era eram foi foram ser sou és somos fosse seja está estão estava estar estou
tem têm tinha ter tenho há havia haver ó ah oh
""".split()))
PEQUENAS_SET = set(PEQUENAS)


# ---------------------------------------------------------------------------------------------
# Língua: palavras que só uma das línguas usa (para tirar as epígrafes e os poemas do Pessoa em
# inglês ou em francês).
_LINGUAS = {
    "pt": set("não do da dos das em na nos nas um uma com ao à os é eu meu minha mais quando onde tudo sem "
              "só há isto isso também ainda pelo pela até já lhe nem seu sua ela ele então porque aquele "
              "coração ella elle n'um d'um".split()),
    "en": set("the and of to in is my that it with his her be not for as on i you all this but are was by "
              "from or which so what there their they we thee thou thy shall".split()),
    "fr": set("le les des du dans qui et est une pour sur au ce je il nous vous mon pas plus sont avec leur "
              "ne toi moi cette être".split()),
    "es": set("el los las y del lo su pero muy yo mi es está mis sus hay cuando donde".split()),
    "la": set("et est non ad cum quod sed ut deus nec enim atque quae sunt mihi tibi ego".split()),
}


def e_portugues(texto):
    """Se o texto (antes da ortografia atual) é português."""
    ws = [w.lower() for w in re.findall(r"[\w']+", texto)]
    conta = {k: sum(w in v for w in ws) for k, v in _LINGUAS.items()}
    outras = max(v for k, v in conta.items() if k != "pt")
    return conta["pt"] >= 1 and conta["pt"] > outras


# ---------------------------------------------------------------------------------------------
# Sílabas, sílaba tónica e rima (aproximações da escansão portuguesa).

_V = set("aeiouáéíóúâêôãõü")
_TONICO = set("áéíóúâêô")
_TIL = set("ãõ")


def nucleos(w):
    """As vogais de cada sílaba de [w] (minúsculas): lista de (início, fim)."""
    res, i, n = [], 0, len(w)
    while i < n:
        c = w[i]
        if c not in _V:
            i += 1
            continue
        if c in "uü" and i > 0 and w[i - 1] in "qg" and i + 1 < n and w[i + 1] in _V:
            i += 1  # "que", "quando", "água": o u junta-se à vogal seguinte
            continue
        j = i + 1
        if j < n:
            d = w[j]
            if (c in "aeoáéóâêô" and d in "iu") or (c == "u" and d == "i") or (c == "i" and d == "u") or (c in _TIL and d in "oe"):
                j += 1  # ditongo: pai, céu, fui, partiu, mão, põe
        res.append((i, j))
        i = j
    return res


def tonica(w):
    """Índice (em [nucleos]) da sílaba tónica de [w], ou None se não tiver vogais."""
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
    """A rima de [w]: da vogal tónica ao fim, sem acentos ("saudade" → "ade", "coração" → "ao")."""
    k, nuc = tonica(w)
    if k is None:
        return None
    r = w[nuc[k][0]:].replace("ç", "s")
    r = sem_acentos(r).replace("ss", "s")
    return re.sub(r"z$", "s", r)


def silabas(ws):
    """Sílabas métricas de um verso (palavras em minúsculas): até à tónica da última palavra,
    com sinalefa entre vogal átona final e vogal inicial."""
    ws = [w for w in ws if nucleos(w)]
    if not ws:
        return 0
    total = sum(len(nucleos(w)) for w in ws)
    for a, b in zip(ws, ws[1:]):
        if a[-1] in "aeo" and (b[0] in _V or (b[0] == "h" and len(b) > 1 and b[1] in _V)):
            total -= 1
    k, nuc = tonica(ws[-1])
    return total - (len(nuc) - 1 - k)
