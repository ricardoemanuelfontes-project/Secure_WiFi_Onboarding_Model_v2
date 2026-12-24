#!/usr/bin/env python3
"""
Corpus de referência de conversa em português europeu, para o detetor (fase 1 do ponto 17).

Não há um corpus público de mensagens de telemóvel em português europeu que se possa descarregar
sem pedir licença. O mais perto são legendas de filmes e séries: diálogo, frases curtas, registo
falado. Usa-se o começo do ficheiro monolingue "pt" do OpenSubtitles (OPUS, versão 2018), que mistura
legendas de Portugal e do Brasil, e ficam só os blocos em português europeu.

O que faz:
  1. lê o ficheiro em blocos de LINHAS linhas seguidas (cada bloco é, quase sempre, um filme ou um
     episódio, ou um pedaço de um);
  2. classifica cada bloco pela forma do progressivo: em Portugal "estou a fazer", no Brasil "estou
     fazendo". Um bloco é de Portugal se tem pelo menos MIN_PROG progressivos e os de Portugal são pelo
     menos RAZAO vezes os do Brasil;
  3. escolhe BLOCOS blocos de Portugal espalhados por igual pelo ficheiro;
  4. limpa as linhas: tira o travessão do diálogo; deita fora as que têm algarismos, notas musicais,
     parênteses, retos, chavetas, endereços, as que estão todas em maiúsculas e as compridas demais;
  5. parte as linhas em frases com a mesma função de quem lê o disfarce (leitura.frases, com as
     abreviaturas, porque isto foi escrito por pessoas);
  6. de cada bloco guarda as primeiras FRASES_POR_BLOCO frases, em "poemas" de POR_REGISTO frases
     (o formato do detetor: {"obra", "epoca", "versos"}).

Os dados descarregados são de fora: este script lê-os pelo caminho e não executa nada deles. Correr
com python3 -I. A saída e a proveniência (sha256 da entrada e da saída, parâmetros, contagens) vão
para fora do repositório.

    python3 -I corpus_conversa.py <pt-opensubtitles-prefixo.txt> --saida <corpus.jsonl>
"""
import argparse
import hashlib
import json
import pathlib
import re
import sys

AQUI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI))
import leitura  # noqa: E402

LINHAS = 2000
MIN_PROG = 5
RAZAO = 3
BLOCOS = 120
FRASES_POR_BLOCO = 600
POR_REGISTO = 20
MAX_LETRAS = 200

_EST = r"(?:estou|estás|está|estamos|estão|estava|estavas|estávamos|estavam|estive|esteve|estiveram|estar)"
PROG_PT = re.compile(rf"\b{_EST}\s+a\s+[a-zà-ü]+(?:ar|er|ir|or)\b", re.I)
PROG_BR = re.compile(rf"\b{_EST}\s+[a-zà-ü]+(?:ando|endo|indo|ondo)\b", re.I)
FORA = re.compile(r"[0-9♪♫#\[\](){}<>]|https?:|www\.", re.I)


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for bloco in iter(lambda: f.read(1 << 20), b""):
            h.update(bloco)
    return h.hexdigest()


def blocos(path):
    """Os blocos completos de LINHAS linhas (o último, incompleto ou cortado a meio, fica de fora)."""
    atual = []
    with open(path, encoding="utf-8", errors="replace") as f:
        for linha in f:
            atual.append(linha.rstrip("\n"))
            if len(atual) == LINHAS:
                yield atual
                atual = []


def classificar(linhas):
    texto = "\n".join(linhas)
    pt, br = len(PROG_PT.findall(texto)), len(PROG_BR.findall(texto))
    if pt + br < MIN_PROG:
        return "poucos", pt, br
    if pt >= RAZAO * max(br, 1) or (br == 0 and pt >= MIN_PROG):
        return "pt", pt, br
    if br >= RAZAO * max(pt, 1):
        return "br", pt, br
    return "misto", pt, br


def limpar(linha):
    """A linha limpa, ou None se for para deitar fora."""
    linha = re.sub(r"^\s*-\s*", "", linha).strip()
    if not linha or len(linha) > MAX_LETRAS or FORA.search(linha):
        return None
    letras = [c for c in linha if c.isalpha()]
    if not letras or all(c.isupper() for c in letras) and len(letras) > 1:
        return None
    return linha


def frases_do_bloco(linhas):
    out = []
    for linha in linhas:
        limpa = limpar(linha)
        if limpa:
            out.extend(f for f in leitura.frases(limpa, leitura.ABREVIATURAS) if any(c.isalpha() for c in f))
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("entrada")
    ap.add_argument("--saida", required=True)
    a = ap.parse_args()
    saida = pathlib.Path(a.saida).resolve()
    if AQUI.parents[2] in saida.parents:
        sys.exit("a saída tem de ficar fora do repositório (são dados de fora)")

    classes, pts = {}, []
    for i, bl in enumerate(blocos(a.entrada)):
        c, pt, br = classificar(bl)
        classes[c] = classes.get(c, 0) + 1
        if c == "pt":
            pts.append(i)
    if len(pts) < BLOCOS:
        sys.exit(f"só há {len(pts)} blocos de Portugal")
    escolhidos = sorted({pts[round(j * (len(pts) - 1) / (BLOCOS - 1))] for j in range(BLOCOS)})

    n_frases, n_registos = 0, 0
    with open(saida, "w", encoding="utf-8") as f:
        for i, bl in enumerate(blocos(a.entrada)):
            if i not in escolhidos:
                continue
            fr = frases_do_bloco(bl)[:FRASES_POR_BLOCO]
            for r in range(0, len(fr) - POR_REGISTO + 1, POR_REGISTO):
                f.write(json.dumps({"obra": f"legendas-{i:04d}", "epoca": "legendas", "versos": fr[r:r + POR_REGISTO]},
                                   ensure_ascii=False) + "\n")
                n_registos += 1
                n_frases += POR_REGISTO

    prov = {
        "entrada": str(pathlib.Path(a.entrada).name), "entrada_sha256": sha256(a.entrada),
        "parametros": {"LINHAS": LINHAS, "MIN_PROG": MIN_PROG, "RAZAO": RAZAO, "BLOCOS": BLOCOS,
                       "FRASES_POR_BLOCO": FRASES_POR_BLOCO, "POR_REGISTO": POR_REGISTO, "MAX_LETRAS": MAX_LETRAS},
        "blocos": classes, "escolhidos": escolhidos,
        "registos": n_registos, "frases": n_frases,
        "saida": saida.name, "saida_sha256": sha256(saida),
    }
    pathlib.Path(str(saida) + ".proveniencia.json").write_text(json.dumps(prov, ensure_ascii=False, indent=1),
                                                                encoding="utf-8")
    print(json.dumps({k: v for k, v in prov.items() if k != "escolhidos"}, ensure_ascii=False))


if __name__ == "__main__":
    main()
