"""
Descarrega a poesia verdadeira para o detetor (fica fora do repositório, na pasta indicada):

- os livros de livros.txt, do Projeto Gutenberg (texto UTF-8);
- as páginas de poesia do Arquivo Pessoa (arquivopessoa.net/textos/1..4700), devagar, duas de
  cada vez com uma pausa, e guardadas tal como vêm (html.gz), para a leitura poder mudar sem se
  voltar a descarregar.

    python3 -I obter_corpus.py <pasta dos dados>

Pode ser interrompido e retomado: o que já está descarregado não se volta a pedir.
"""
import gzip
import os
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor

AQUI = os.path.dirname(os.path.abspath(__file__))
UA = {"User-Agent": "Mozilla/5.0 (pesquisa; leitura lenta)"}


def get(url):
    for tentativa in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            time.sleep(2 ** tentativa)
        except Exception:
            time.sleep(2 ** tentativa)
    raise RuntimeError(f"não consegui descarregar {url}")


def gutenberg(dados):
    pasta = os.path.join(dados, "gutenberg")
    os.makedirs(pasta, exist_ok=True)
    for linha in open(os.path.join(AQUI, "livros.txt"), encoding="utf-8"):
        if linha.startswith("#") or not linha.strip():
            continue
        gid = linha.split()[0]
        path = os.path.join(pasta, f"pg{gid}.txt")
        if os.path.exists(path):
            continue
        corpo = get(f"https://www.gutenberg.org/cache/epub/{gid}/pg{gid}.txt")
        with open(path, "wb") as f:
            f.write(corpo)
        print("gutenberg", gid, len(corpo), flush=True)
        time.sleep(1)


def pessoa(dados, ultimo=4700):
    pasta = os.path.join(dados, "pessoa", "html")
    os.makedirs(pasta, exist_ok=True)
    vistos_path = os.path.join(dados, "pessoa", "vistos.txt")
    vistos = set(open(vistos_path).read().split()) if os.path.exists(vistos_path) else set()

    def um(i):
        time.sleep(0.4)
        return i, get(f"http://arquivopessoa.net/textos/{i}")

    falta = [i for i in range(1, ultimo + 1) if str(i) not in vistos]
    with open(vistos_path, "a") as vistos_f, ThreadPoolExecutor(2) as ex:
        for k, (i, pagina) in enumerate(ex.map(um, falta)):
            if pagina and b'class="texto-poesia"' in pagina:
                with gzip.open(os.path.join(pasta, f"{i}.html.gz"), "wb") as f:
                    f.write(pagina)
            vistos_f.write(f"{i}\n")
            if k % 200 == 0:
                vistos_f.flush()
                print("pessoa", i, flush=True)


if __name__ == "__main__":
    dados = sys.argv[1]
    gutenberg(dados)
    pessoa(dados)
    print("fim")
