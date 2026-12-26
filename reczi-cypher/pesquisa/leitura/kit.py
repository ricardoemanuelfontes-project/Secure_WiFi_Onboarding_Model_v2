"""
Ponto 9: o kit para pessoas lerem poemas. 10 trechos de poesia portuguesa verdadeira e 10 de poemas da
app, misturados, sem título nem autor. Quem lê diz, para cada um, se acha que é de um poeta ou de um
programa.

    python3 -I kit.py <corpus.jsonl> <poemas-app-114.txt> <pasta de saída> [semente]

Escreve na pasta:
  kit.html           o que se dá a quem lê (instruções, os 20 trechos e a folha de respostas);
  chave.json         de onde vem cada trecho (NÃO dar a quem lê);
  respostas.csv      a folha para passar as respostas a limpo, para o analisar.py.

As regras, iguais para os dois lados (para que só o texto conte):
  - os poemas verdadeiros vêm do corpus inteiro, no máximo um por obra (cada livro é uma obra, e cada
    heterónimo do Pessoa também) e dois por autor (o Pessoa e os heterónimos contam como um só, para o
    kit não ser meio Pessoa e para haver menos poemas que as pessoas reconheçam). Só H2, as obras de
    onde o gerador não tirou os pares, dava 9 obras com trechos limpos, poucas para escolher 10. Para o
    detetor estatístico a separação conta, porque ele podia dar com os pares do gerador; para quem lê,
    não;
  - cada trecho tem entre 8 e 16 versos e acaba no fim de uma estrofe ou de uma frase; o tamanho
    escolhe-se ao acaso da mesma maneira para os dois lados;
  - sem título (o da app sai; os verdadeiros não o trazem nos versos);
  - os verdadeiros são do século XIX ou modernos (os clássicos denunciam-se pela língua da época);
  - os verdadeiros com ortografia antiga ficam de fora, porque denunciariam a época e não o programa
    (o poema da app usa a grafia de hoje):
      - letras dobradas e gregas: ph, th, y, ll, mm, nn, pp, tt; "naõ"; "sc" no início ("sciencia");
        m antes de consoante ("comsigo"); um h a mais no início ("hervas"); ch no lugar de c ("epocha");
      - consoantes mudas de antes do acordo de 1990 ("afectos", "susceptível");
      - acentos que hoje não se escrevem ("côr", "sôbre", "ésta", "afóra", "sáem", "andáva");
      - palavras que o wordfreq não conhece, ou que têm uma variante bem mais comum: com mais um acento
        ("espirito", "tao", "gloria"), á no lugar de à ("áquela"), z no lugar de s ou de ç ("quizer",
        "abrazo"), s no lugar de z ou de c ("tristesa", "setim"), c ou ç no lugar de s ("anciedade",
        "cançada"), c no lugar de ç ("estacões"), g no
        lugar de j ("geito"), mn no lugar de n ("somno"), "éo" e "aes" no lugar de "éu" e "ais" ("céo",
        "taes"). Trocar é por ê ou ó por ô não conta: "trémulo" é a grafia de Portugal, e o wordfreq,
        que mistura o Brasil, prefere "trêmulo";
      - a mesóclise e a ênclise antigas ("matá-la-hei", "amar-nos-à", "deixal-o");
      - uma lista curta de formas antigas ("agoa", "hontem", "pae", "heide", "tam", "Ignez");
  - ficam de fora também os erros que o corpus traz: palavras que a digitalização partiu e a que comeu
    uma letra ("asp ras" por "ásperas"), apóstrofos que se perderam ("dalmas", "dágua", "outr ora",
    "s erguiam"), texto em falta ou uma dúvida marcados pelo editor ("(...)", "[?]");
  - e ainda: algarismos, linhas só com numeração romana, apóstrofos, aspas ou parênteses por fechar (o
    corte apanhou o meio de uma fala), e os romances populares recolhidos (a língua é a antiga:
    "Stando", "mui");
  - a primeira palavra de cada verso conta como minúscula (a maiúscula vem de ser a primeira, não de
    ser um nome);
  - os espaços a mais do corpus (no começo do verso, ou dois seguidos) tiram-se, nos dois lados;
  - as regras da ortografia apanham também algumas palavras certas ("ira", "critica", "facto",
    "lês"). Isso só tira poemas da escolha; não muda nenhum texto.
O sorteio usa a semente dada (por omissão 2026), por isso o kit sai sempre igual.
"""
import collections
import html
import json
import os
import random
import re
import sys
import unicodedata

import wordfreq

MIN_V, MAX_V, N = 8, 16, 10
PALAVRA = re.compile(r"[^\W\d_]+(?:-[^\W\d_]+)*", re.UNICODE)
ANTIGA = re.compile(r"ph|th|y|ll|mm|nn|pp|tt|õ(?![es])", re.IGNORECASE)
EPOCAS = ("xix", "moderno")
CONTAGEM = collections.Counter()  # quantas vezes cada palavra aparece no corpus (preenche-se no main)
MAX_AUTOR = 2  # no máximo dois trechos do mesmo autor (o Pessoa e os heterónimos contam como um)
VOGAIS = "aeiouáéíóúâêô"
ANTIGAS = {"agoa", "agoas", "hontem", "mãi", "pae", "paes", "deos", "heide", "hade", "hasde", "hãode", "tam", "afóra",
           "ignez"}
# Um m antes de uma consoante que não seja p, b ou n: "comsigo", "emfim", "comtudo".
M_ANTIGO = re.compile(r"m[cdfgjklqrstvwxz]")
# A mesóclise com h ou com acento grave: "matá-la-hei", "amar-nos-à" (hoje "matá-la-ei", "amar-nos-á").
MESOCLISE_H = re.compile(r"-(?:lo|la|los|las|me|te|se|nos|vos|lhe|lhes)-(?:h(?:ei|ás|á|emos|eis|ão|ia|ias|íamos|íeis|iam)|à)$")
# A ênclise antiga: "deixal-o", "fazel-a" (hoje "deixá-lo", "fazê-la").
ENCLISE_ANTIGA = re.compile(r"[lrsz]-(?:o|a|os|as)$")
# Texto em falta, marcado pelo editor.
LACUNA = re.compile(r"[(\[]\s*(?:\.\.\.|…|\?)\s*[)\]]")
# Contrações modernas que a regra do apóstrofo perdido apanharia.
CONTRACOES = {"doutro", "doutra", "doutros", "doutras", "noutro", "noutra", "noutros", "noutras", "dum", "duma",
              "duns", "dumas", "num", "numa", "nuns", "numas"}
ACENTOS = {"a": "áâãà", "e": "éê", "i": "í", "o": "óôõ", "u": "ú"}
ROMANO = re.compile(r"^[\sIVXLCDM.\-–—]+$")
FIM_FRASE = re.compile(r"[.!?…]['\"»”)]*\s*$")


def sem_acentos(w):
    return "".join(c for c in unicodedata.normalize("NFD", w) if unicodedata.category(c) != "Mn")


def palavra_antiga(w):
    """Ortografia de antes de 1945 ou desconhecida: não deve entrar num kit sobre o programa."""
    lw = w.lower()
    if MESOCLISE_H.search(lw) or ENCLISE_ANTIGA.search(lw):
        return True
    for parte in lw.split("-"):
        if not parte:
            continue
        if (ANTIGA.search(parte) or parte.endswith("ae") or parte in ANTIGAS or re.match(r"sc[eiéí]", parte)
                or M_ANTIGO.search(parte)):
            return True
        # Um acento que hoje não se escreve ("ésta"): sem ele, a palavra é muito comum; com ele, rara.
        nua = sem_acentos(parte.replace("ç", "\0")).replace("\0", "ç")  # o ç não é acento
        if (nua != parte and "ã" not in parte and "õ" not in parte and "-" not in lw  # "amá-lo-ás" está certo
                and wordfreq.zipf_frequency(parte, "pt") < 2.5
                and wordfreq.zipf_frequency(nua, "pt") >= (3.5 if sum(c in VOGAIS for c in parte) >= 2 else 5.0)):
            # ("sáem", "andáva"; nas palavras de uma vogal só a fasquia é mais alta, por causa de "pôs" e "lês")
            return True
        z = wordfreq.zipf_frequency(parte, "pt")
        if (len(parte) > 2 and parte[0] in "dn" and parte[1] in VOGAIS and parte not in CONTRACOES and z < 3.0
                and wordfreq.zipf_frequency(parte[1:], "pt") >= 3.5):
            return True
        # Consoante muda de antes do acordo de 1990 ("afectos", "óptimo"): o poema da app escreve "afetos".
        # Basta que a palavra sem o c ou o p também exista; apanha "facto" e "pacto", que estão certas,
        # mas isso só tira trechos ao monte de onde se escolhe.
        for m in re.finditer(r"[cp](?=[tç])", parte):
            if wordfreq.zipf_frequency(parte[:m.start()] + parte[m.end():], "pt") >= 2.5:
                return True
        # Um ch que hoje é c ("epocha", "christo"): sem o h, a palavra (com ou sem mais um acento) é muito
        # mais comum.
        for m in re.finditer(r"ch", parte):
            sem = parte[:m.start()] + "c" + parte[m.end():]
            if max([wordfreq.zipf_frequency(v, "pt") for v in [sem] + variantes(sem)]) >= max(3.0, z + 1.5):
                return True
        # Um h a mais no início ("hervas", "hum"): a palavra sem ele é muito mais comum.
        if len(parte) > 2 and parte[0] == "h" and wordfreq.zipf_frequency(parte[1:], "pt") >= max(3.0, z + 1.5):
            return True
        if z == 0 and not w[:1].isupper():
            return True
        if ("ô" in parte or "ê" in parte) and z < 3.0 and wordfreq.zipf_frequency(sem_acentos(parte), "pt") > z + 1:
            return True
        if max(map(lambda v: wordfreq.zipf_frequency(v, "pt"), variantes(parte, z < 2.5)), default=0) >= z + 0.45:
            return True
    return False


def variantes(w, trocar=True):
    """A mesma palavra com mais um acento, ou com s no lugar de um z: se uma delas for muito mais comum,
    a palavra está na ortografia antiga ("espirito", "tao", "quizer")."""
    out = []
    for i, c in enumerate(w):
        # Acrescentar um acento, ou trocar á por à (só numa palavra rara: "áquela"); nunca tirá-lo ("nós" e
        # "pôr" não são "nos" e "por"), nem trocar é por ê ou ó por ô: "trémulo" e "fenómeno" são a
        # grafia de Portugal, e o wordfreq, que mistura o Brasil, conhece melhor "trêmulo" e "fenômeno".
        base = sem_acentos(c)
        if base == c:
            for a in ACENTOS.get(base, ""):
                out.append(w[:i] + a + w[i + 1:])
        elif trocar and c in "áà":
            out.append(w[:i] + ("à" if c == "á" else "á") + w[i + 1:])
        if c == "ç" and trocar:
            out.append(w[:i] + "s" + w[i + 1:])  # "cançada" (só numa palavra rara: "caça" não é "casa")
        if c == "z":
            out.append(w[:i] + "s" + w[i + 1:])
            out.append(w[:i] + "ç" + w[i + 1:])  # "abrazo" em vez de "abraço"
        if c == "s" and 0 < i < len(w) - 1 and w[i - 1] in VOGAIS and w[i + 1] in VOGAIS:
            out.append(w[:i] + "z" + w[i + 1:])  # "tristesa" em vez de "tristeza"
    if w[:1] == "s" and w[1:2] in ("e", "i", "é", "í"):
        out.append("c" + w[1:])  # "setim" em vez de "cetim"
    for i, c in enumerate(w):
        if c == "g" and w[i + 1:i + 2] in ("e", "i", "é", "í", "ê"):
            out.append(w[:i] + "j" + w[i + 1:])  # "geito" em vez de "jeito"
        if c == "m" and w[i + 1:i + 2] == "n":
            out.append(w[:i] + w[i + 1:])  # "somno" em vez de "sono"
        if c == "c" and i > 0 and w[i + 1:i + 2] in ("e", "i", "é", "í", "ê"):
            out.append(w[:i] + "s" + w[i + 1:])  # "descance", "anciedade"
        if c == "c" and trocar and w[i + 1:i + 2] in ("a", "o", "u", "õ", "ã"):
            out.append(w[:i] + "ç" + w[i + 1:])  # "estacões" (só numa palavra rara: "faca" não é "faça")
    for velho, novo in (("eo", "eu"), ("éo", "éu"), ("eos", "eus"), ("éos", "éus"), ("aes", "ais")):
        if w.endswith(velho):
            out.append(w[:-len(velho)] + novo)  # "céo" em vez de "céu"
    return out


def estrofes(versos):
    out, cur = [], []
    for v in versos:
        if v.strip():
            cur.append(" ".join(v.split()))  # espaços a mais do corpus (no começo, ou dois seguidos)
        elif cur:
            out.append(cur)
            cur = []
    if cur:
        out.append(cur)
    return out


def corte(versos, alvo):
    """Os primeiros versos, até perto de [alvo], a acabar no fim de uma estrofe ou de uma frase."""
    est = estrofes(versos)
    linhas, fins = [], []
    for e in est:
        for j, v in enumerate(e):
            linhas.append(v)
            fins.append("estrofe" if j == len(e) - 1 else ("frase" if FIM_FRASE.search(v) else ""))
        linhas.append("")
        fins.append("")
    # Contam-se só os versos; as linhas em branco separam as estrofes. Primeiro o fim de uma estrofe;
    # só se nenhuma acabar entre MIN_V e MAX_V versos, o fim de uma frase.
    for aceita in (lambda i: fins[i] == "estrofe", lambda i: bool(fins[i])):
        melhor = None
        n = 0
        for i, l in enumerate(linhas):
            if l == "":
                continue
            n += 1
            if MIN_V <= n <= MAX_V and aceita(i) and (melhor is None or abs(n - alvo) < abs(melhor[1] - alvo)):
                melhor = (i, n)
        if melhor is not None:
            return "\n".join(linhas[: melhor[0] + 1]).strip("\n")
    return None


# As palavras de uma letra do português; outra letra sozinha é um apóstrofo que se perdeu ("s erguiam").
UMA_LETRA = {"a", "e", "o", "é", "à", "ó", "ô"}


def limpo(trecho):
    if LACUNA.search(trecho):
        return False
    # Aspas e parênteses por fechar: o corte apanhou o meio de uma fala ou de um aparte.
    if (trecho.count("«") != trecho.count("»") or trecho.count("“") != trecho.count("”")
            or trecho.count("(") != trecho.count(")") or trecho.count('"') % 2 or "‘" in trecho):
        return False
    for v in trecho.split("\n"):
        if any(len(w) == 1 and w.lower() not in UMA_LETRA for w in PALAVRA.findall(v)):
            return False
        if any(c.isdigit() for c in v) or (v.strip() and ROMANO.match(v)) or "'" in v or "’" in v:
            return False
        ws = PALAVRA.findall(v)
        # A primeira palavra do verso tem maiúscula por ser a primeira, não por ser um nome.
        if any(palavra_antiga(w.lower() if i == 0 else w) for i, w in enumerate(ws)):
            return False
        if any(partida(a, b) for a, b in zip(ws, ws[1:])):
            return False
    return True


def partida(a, b):
    """Uma palavra que a digitalização partiu e a que comeu uma letra ("asp ras" por "ásperas"): duas
    palavras raras no corpus (até 3 vezes cada) que, com uma vogal no meio (e talvez mais um acento),
    dão uma palavra que o corpus ou o wordfreq conhecem."""
    a, b = a.lower(), b.lower()
    if len(a) < 2 or len(b) < 2 or not a.isalpha() or not b.isalpha():
        return False
    # O apóstrofo que o corpus perdeu: "outr ora" (outr'ora, hoje "outrora").
    if wordfreq.zipf_frequency(a, "pt") < 2.0 and wordfreq.zipf_frequency(a + b, "pt") >= 3.0:
        return True
    if CONTAGEM[a] > 3 or CONTAGEM[b] > 3:
        return False
    for v in VOGAIS:
        junta = a + v + b
        if any(CONTAGEM[x] >= 2 or wordfreq.zipf_frequency(x, "pt") >= 2.5 for x in [junta] + variantes(junta)):
            return True
    return False
    za, zb = wordfreq.zipf_frequency(a, "pt"), wordfreq.zipf_frequency(b, "pt")
    if min(za, zb) >= 3.0:
        return False
    for v in "aeiouáéíóúâêô":
        junta = a + v + b
        if max([wordfreq.zipf_frequency(x, "pt") for x in [junta] + variantes(junta)]) >= max(3.0, max(za, zb) + 0.5):
            return True
    return False


def poemas_app(caminho):
    """Os poemas do AmostrasPoemaTest: '### cabeçalho', depois o título, uma linha em branco e as estrofes."""
    out, cab, cur = [], None, []
    for l in open(caminho, encoding="utf-8").read().split("\n"):
        if l.startswith("### "):
            if cab is not None:
                out.append((cab, cur))
            cab, cur = l[4:], []
        else:
            cur.append(l)
    if cab is not None:
        out.append((cab, cur))
    res = []
    for cab, linhas in out:
        while linhas and not linhas[-1].strip():
            linhas.pop()
        # O título é a primeira linha, seguida de uma linha em branco.
        assert len(linhas) > 2 and linhas[0].strip() and not linhas[1].strip(), cab
        res.append((cab, linhas[0].strip(), linhas[2:]))
    return res


def autor(d):
    return "Fernando Pessoa" if d["obra"].startswith("pessoa:") else d["autor"]


def main():
    corpus, app, saida = sys.argv[1], sys.argv[2], sys.argv[3]
    semente = int(sys.argv[4]) if len(sys.argv) > 4 else 2026
    rng = random.Random(semente)
    os.makedirs(saida, exist_ok=True)

    verdadeiros = []
    for l in open(corpus, encoding="utf-8"):
        d = json.loads(l)
        verdadeiros.append(d)
        for v in d["versos"]:
            CONTAGEM.update(w.lower() for w in PALAVRA.findall(v))
    rng.shuffle(verdadeiros)
    escolhidos, obras, autores, vistos = [], set(), {}, 0
    for d in verdadeiros:
        if len(escolhidos) == N:
            break
        vistos += 1
        if d["obra"] in obras or d["epoca"] not in EPOCAS or d["autor"].endswith("(recolha)"):
            continue  # uma obra (livro) dá no máximo um trecho; os romances recolhidos têm a língua antiga
        if autores.get(autor(d), 0) >= MAX_AUTOR:
            continue
        t = corte(d["versos"], rng.randint(MIN_V, MAX_V))
        if t is None or not limpo(t):
            continue
        obras.add(d["obra"])
        autores[autor(d)] = autores.get(autor(d), 0) + 1
        escolhidos.append({"origem": "poeta", "obra": d["obra"], "autor": d["autor"], "livro": d["titulo"],
                           "epoca": d["epoca"], "texto": t})
    assert len(escolhidos) == N, f"só {len(escolhidos)} trechos verdadeiros limpos"

    da_app = poemas_app(app)
    rng.shuffle(da_app)
    for cab, titulo, versos in da_app:
        if sum(1 for e in escolhidos if e["origem"] == "app") == N:
            break
        t = corte(versos, rng.randint(MIN_V, MAX_V))
        if t is None:
            continue
        escolhidos.append({"origem": "app", "amostra": cab, "titulo_tirado": titulo, "texto": t})
    assert sum(1 for e in escolhidos if e["origem"] == "app") == N

    rng.shuffle(escolhidos)
    for i, e in enumerate(escolhidos, 1):
        e["trecho"] = i
    json.dump({"semente": semente, "verdadeiros_vistos": vistos, "trechos": escolhidos},
              open(os.path.join(saida, "chave.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    with open(os.path.join(saida, "respostas.csv"), "w", encoding="utf-8") as f:
        f.write("leitor,trecho,resposta,certeza,conheco,porque\n")
        for i in range(1, len(escolhidos) + 1):
            f.write(f"A,{i},,,,\n")
    open(os.path.join(saida, "kit.html"), "w", encoding="utf-8").write(pagina(escolhidos))
    print(f"{len(escolhidos)} trechos; verdadeiros: {vistos} poemas vistos para escolher {N}")


INSTRUCOES = """
<p>Obrigado por ajudares. Há aqui 20 trechos de poemas em português. Alguns são de poetas portugueses
(antigos, em domínio público); outros foram escritos por um programa de computador. Não te digo
quantos são de cada.</p>
<p>Para cada trecho, marca na folha do fim:</p>
<ul>
<li><b>V</b> se achas que é de um poeta, ou <b>P</b> se achas que é do programa;</li>
<li>quão certo estás: <b>1</b> = palpite, <b>2</b> = acho que sim, <b>3</b> = tenho a certeza;</li>
<li><b>C</b> se já conhecias o poema (responde na mesma às outras colunas);</li>
<li>se quiseres, o que te fez decidir (uma palavra, um verso, a rima, o sentido...).</li>
</ul>
<p>Lê com calma e não pesquises os versos na Internet. Não há respostas certas ou erradas sobre ti: o que
se mede é o programa.</p>
"""

CSS = """
body { font-family: Georgia, 'Times New Roman', serif; max-width: 40em; margin: 2em auto; padding: 0 1em;
       line-height: 1.45; color: #1a1a1a; }
h1 { font-size: 1.4em; } h2 { font-size: 1.05em; margin-top: 1.8em; }
pre { font-family: inherit; white-space: pre-wrap; margin: 0.4em 0 0 1.2em; }
.trecho { break-inside: avoid; page-break-inside: avoid; }
table { border-collapse: collapse; width: 100%; margin-top: 1em; }
td, th { border: 1px solid #888; padding: 0.35em 0.5em; text-align: left; }
th { background: #eee; } td.n { width: 3em; text-align: center; } td.c { width: 6em; }
.folha { break-before: page; page-break-before: always; }
"""


def pagina(trechos):
    partes = [f"<!DOCTYPE html>\n<html lang=\"pt-PT\"><head><meta charset=\"utf-8\"><title>Poemas: quem os escreveu?</title>"
              f"<style>{CSS}</style></head><body>", "<h1>Poemas: quem os escreveu?</h1>", INSTRUCOES]
    for e in trechos:
        partes.append(f"<div class=\"trecho\"><h2>Trecho {e['trecho']}</h2><pre>{html.escape(e['texto'])}</pre></div>")
    partes.append("<div class=\"folha\"><h1>Folha de respostas</h1><p>Nome ou iniciais: ____________________</p>"
                  "<table><tr><th>Trecho</th><th>V ou P</th><th>Certeza (1, 2, 3)</th><th>Já conhecia (C)</th>"
                  "<th>O que te fez decidir</th></tr>")
    for e in trechos:
        partes.append(f"<tr><td class=\"n\">{e['trecho']}</td><td class=\"c\"></td><td class=\"c\"></td>"
                      f"<td class=\"c\"></td><td></td></tr>")
    partes.append("</table></div></body></html>\n")
    return "\n".join(partes)


if __name__ == "__main__":
    main()
