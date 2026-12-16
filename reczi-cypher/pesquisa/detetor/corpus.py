"""
Junta a poesia verdadeira num só ficheiro: os livros do Gutenberg (livros.txt) e os poemas do
Arquivo Pessoa, já descarregados por obter_corpus.py.

    python3 -I corpus.py <pasta dos dados>

Escreve <pasta>/corpus.jsonl, um poema por linha: {obra, epoca, autor, titulo, versos}, com ""
entre estrofes e os versos já na ortografia atual. Do Gutenberg tira o cabeçalho e a licença, os
prefácios e notas em prosa, os títulos, os números, os índices e as epígrafes noutras línguas.
"""
import gzip
import html
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from texto import atual, e_portugues  # noqa: E402

AQUI = os.path.dirname(os.path.abspath(__file__))


def livros():
    out = []
    for linha in open(os.path.join(AQUI, "livros.txt"), encoding="utf-8"):
        if linha.startswith("#") or not linha.strip():
            continue
        cabeca, titulo = linha.rstrip("\n").split(" | ")
        gid, epoca, autor = cabeca.split(" ", 2)
        out.append((gid, epoca, autor, titulo))
    return out


def _titulo(l):
    letras = [c for c in l if c.isalpha()]
    if len(letras) >= 2 and all(c.isupper() for c in letras):
        return True
    return bool(re.fullmatch(r"[IVXLCDM]+[.)]?|[*\-_=. ]+", l))


def _lixo(l):
    return bool(re.search(r"gutenberg|http|www\.|pgdp|produced|transcri|ilustra|illustra|\bnota\b", l, re.I))


def _limpa(l):
    l = re.sub(r"\[\w{1,3}\]", "", l)  # chamadas de nota
    l = l.replace("_", "").replace("--", "—")
    l = re.sub(r"=(\S[^=]*)=", r"\1", l)
    return l.strip()


def gutenberg(texto):
    """Os poemas de um livro do Gutenberg: lista de poemas, cada um uma lista de estrofes."""
    s = texto.find("*** START OF")
    s = texto.find("\n", s) + 1 if s >= 0 else 0
    e = texto.find("*** END OF")
    corpo = texto[s:e if e > 0 else None].replace("\r", "")
    blocos = [b.split("\n") for b in re.split(r"\n\s*\n", corpo)]
    poemas, poema = [], []

    def fecha():
        nonlocal poema
        if poema:
            poemas.append(poema)
        poema = []

    for bloco in blocos:
        linhas = [l.strip() for l in bloco if l.strip()]
        if not linhas:
            continue
        if any(len(l) >= 60 for l in linhas) or not e_portugues(" ".join(linhas)) or any(_lixo(l) for l in linhas):
            fecha()  # prosa (o Gutenberg parte a prosa aos ~70 caracteres), outra língua ou aviso
            continue
        if len(linhas) == 1:
            fecha()  # linha solta: título, dedicatória, assinatura, data
            continue
        estrofe = []
        for l in linhas:
            l = _limpa(l)
            if not l:
                continue
            if _titulo(l):
                if estrofe:
                    poema.append(estrofe)
                    estrofe = []
                fecha()
                continue
            if any(c.isdigit() for c in l):
                continue  # número de estrofe, data, índice
            estrofe.append(l)
        if estrofe:
            poema.append(estrofe)
    fecha()
    return poemas


def _texto_html(s):
    s = re.sub(r"<[^>]+>", "", s)
    return html.unescape(s).replace("\xa0", " ").strip()


def pagina_pessoa(pagina):
    """(autor, título, versos) de uma página do Arquivo Pessoa, com "" entre estrofes; None se
    não for poesia."""
    m = re.search(r'(?s)<div class="texto-poesia">(.*?)</div>', pagina)
    if not m:
        return None
    autor = re.search(r'<div class="autor">(.*?)</div>', pagina)
    titulo = re.search(r'(?s)<h1 class="titulo-texto">(.*?)</h1>', pagina)
    titulo = _texto_html(titulo.group(1)) if titulo else ""
    corpo = re.sub(r"<p\s*/>", "<p></p>", m.group(1))  # <p /> separa estrofes
    corpo = re.sub(r"<br\s*/?>", "</p><p>", corpo)
    paras = [_texto_html(p) for p in re.findall(r"(?s)<p[^>]*>(.*?)</p>", corpo)]
    # Muitas páginas abrem com o título num parágrafo à parte: <p>Título</p><p /> e depois o poema.
    if len(paras) >= 3 and paras[0] and not paras[1]:
        seguinte = next((p for p in paras[2:] if p), "")
        if paras[0] == titulo or "/" in paras[0] or paras[0] == seguinte:
            paras = paras[2:]
    return (_texto_html(autor.group(1)) if autor else ""), titulo, paras


def pessoa(versos):
    """Os poemas (listas de estrofes) de um texto do Arquivo Pessoa: os números romanos separam."""
    if not e_portugues(" ".join(versos)):
        return []
    poemas, atual_, estrofe = [], [], []
    for l in versos + [""]:
        l = l.strip()
        if not l:
            if estrofe:
                atual_.append(estrofe)
            estrofe = []
            continue
        if _titulo(l) or any(c.isdigit() for c in l):
            if estrofe:
                atual_.append(estrofe)
            estrofe = []
            if atual_:
                poemas.append(atual_)
            atual_ = []
            continue
        estrofe.append(l)
    if atual_:
        poemas.append(atual_)
    return poemas


def main(dados):
    out_path = os.path.join(dados, "corpus.jsonl")
    n_poemas = n_versos = 0
    with open(out_path, "w", encoding="utf-8") as out:
        def escreve(obra, epoca, autor, titulo, estrofes):
            nonlocal n_poemas, n_versos
            versos = []
            for est in estrofes:
                if versos:
                    versos.append("")
                versos += [atual(l) for l in est]
            if sum(1 for v in versos if v) < 2:
                return
            out.write(json.dumps({"obra": obra, "epoca": epoca, "autor": autor, "titulo": titulo, "versos": versos}, ensure_ascii=False) + "\n")
            n_poemas += 1
            n_versos += sum(1 for v in versos if v)

        for gid, epoca, autor, titulo in livros():
            path = os.path.join(dados, "gutenberg", f"pg{gid}.txt")
            if not os.path.exists(path):
                print("falta", path)
                continue
            for p in gutenberg(open(path, encoding="utf-8").read()):
                escreve(f"gutenberg:{gid}", epoca, autor, titulo, p)
        pasta = os.path.join(dados, "pessoa", "html")
        nomes = sorted(os.listdir(pasta), key=lambda n: int(n.split(".")[0])) if os.path.isdir(pasta) else []
        for nome in nomes:
            lido = pagina_pessoa(gzip.open(os.path.join(pasta, nome), "rt", encoding="utf-8", errors="replace").read())
            if not lido:
                continue
            autor, titulo, versos = lido
            autor = autor if autor in ("Fernando Pessoa", "Álvaro de Campos", "Ricardo Reis", "Alberto Caeiro") else "outros"
            for q in pessoa(versos):
                escreve(f"pessoa:{autor}", "moderno", autor, titulo, q)
    print(f"{n_poemas} poemas, {n_versos} versos em {out_path}")


if __name__ == "__main__":
    main(sys.argv[1])
