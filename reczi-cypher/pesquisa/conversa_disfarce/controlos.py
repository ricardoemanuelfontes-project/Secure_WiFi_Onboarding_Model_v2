#!/usr/bin/env python3
"""
Controlos negativos dos testes do ensaio (testes.py): cada mutação estraga uma defesa da leitura ou
do gerador, e os testes têm de falhar. O primeiro caso, sem mutação, é o controlo positivo: os testes
passam todos.

Cada caso corre num processo à parte. A mutação muda o código-fonte de uma função (o trecho tem de
aparecer uma vez, senão o caso pára) ou os dados do gerador, e corre-se a suite inteira.

Uso, nesta pasta:
    python3 -I controlos.py                 tabela em Markdown
    python3 -I controlos.py --colar F.md    substitui o bloco gerado em F.md
"""
import argparse
import inspect
import io
import json
import pathlib
import subprocess
import sys
import textwrap
import time
import unittest

AQUI = pathlib.Path(__file__).resolve().parent
INICIO = "<!-- início: gerado por pesquisa/conversa_disfarce/controlos.py; não editar à mão -->"
FIM = "<!-- fim: gerado por pesquisa/conversa_disfarce/controlos.py -->"


def fonte(dono, nome, antes, depois):
    """Muda o código de dono.nome (uma função de um módulo ou um método de uma classe): o trecho antes,
    que tem de aparecer uma vez, passa a depois. A função nova vê as variáveis globais do módulo."""
    alvo = getattr(dono, nome)
    src = textwrap.dedent(inspect.getsource(alvo))
    if src.count(antes) != 1:
        raise SystemExit(f"mutação inválida: {antes!r} aparece {src.count(antes)} vezes em {nome}")
    modulo = sys.modules[alvo.__module__]
    novo = {}
    exec(compile(src.replace(antes, depois), f"<mutação de {nome}>", "exec"), modulo.__dict__, novo)
    setattr(dono, nome, novo[nome])


def regras(g, mudar):
    """Muda as regras do gerador e volta a compilar a gramática."""
    novas = {k: list(v) for k, v in g.REGRAS.items()}
    mudar(novas)
    g.REGRAS.clear()
    g.REGRAS.update(novas)
    g.G = g.Gramatica(g.REGRAS, g.LISTAS)


# nome → (o que estraga, função que aplica a mutação aos módulos)
CASOS = {
    "nenhuma": ("controlo positivo: o código como está", lambda L, g: None),
    "L1": ("as perguntas levam bits",
           lambda L, g: fonte(L, "leva_bits", 'return not (fim and "?" in fim.group())', "return True")),
    "L2": ('"E ..." e "Mas ..." levam bits',
           lambda L, g: fonte(L, "leva_bits", "or ws[0] in LIVRES", "")),
    "L3": ("frases de duas palavras levam bits",
           lambda L, g: fonte(L, "leva_bits", "len(ws) < MIN_PALAVRAS", "len(ws) < 2")),
    "L4": ("a normalização deixa os acentos",
           lambda L, g: fonte(L, "normalizar", 'if not unicodedata.combining(c)', "")),
    "L5": ("a normalização deixa as maiúsculas",
           lambda L, g: fonte(L, "normalizar", ".lower()", "")),
    "L6": ("os prefixos do WhatsApp ficam no texto",
           lambda L, g: fonte(L, "linhas", "m = _PREFIXO.match(linha.strip())", "m = None")),
    "L7": ("o cabeçalho do Telegram fica no texto",
           lambda L, g: fonte(L, "linhas", "m = _CABECALHO.match(linha.strip())", "m = None")),
    "L8": ("não se lê a sequência de cada pessoa",
           lambda L, g: fonte(L, "sequencias", "if len(quem) > 1:", "if False:")),
    "L9": ("a janela só começa na primeira frase",
           lambda L, g: fonte(L, "ler", "for s in range(len(vals)):", "for s in range(min(1, len(vals))):")),
    "L10": ("a etiqueta não é conferida",
            lambda L, g: fonte(L, "ler", "if hmac.compare_digest(etiqueta(chave_etiqueta, corpo), tag):", "if True:")),
    # Primeira versão desta mutação (errada, registada no FASE1.md): mudava só a condição de fora, e a
    # de dentro continuava a usar as abreviaturas passadas (nenhumas); era um mutante equivalente.
    "L11": ("quem lê volta a usar a lista de abreviaturas (com pe)",
            lambda L, g: fonte(L, "frases", "def frases(linha, abreviaturas=()):",
                               "def frases(linha, abreviaturas=ABREVIATURAS | {'pe'}):")),
    "L12": ("os degraus de tamanho saltam um",
            lambda L, g: fonte(L, "degrau", "for j in range(8):", "for j in range(7):")),
    "L13": ("o escritor repete frases na mesma mensagem",
            lambda L, g: fonte(L.Escritor, "__call__", "if norm in self.usadas:", "if False:")),
    "L14": ("o escritor aceita uma frase sem bits num lugar com bits",
            lambda L, g: fonte(L.Escritor, "__call__", "if not leva_bits(cand[0]):", "if False:")),
    "G1": ("uma palavra proibida numa regra",
           lambda L, g: regras(g, lambda r: r["rua.mais"].append("E hoje está um vento enorme"))),
    "G2": ("uma frase curta com três palavras",
           lambda L, g: g.ENCHER["resposta"].append("Mais ou menos")),
    "G3": ("uma frase com bits que acaba em pergunta",
           lambda L, g: regras(g, lambda r: r["horta.obj"].append("{O:horta.plantas} «O#está/estão» bem?"))),
    "G4": ('uma ligação "E " antes de uma frase com bits',
           lambda L, g: regras(g, lambda r: r["lig"].append((1, "E ")))),
    "G5": ("uma frase com bits de duas palavras",
           lambda L, g: regras(g, lambda r: r["rua.facto"].append("choveu imenso"))),
    "G6": ("o sorteio ignora o tamanho das alternativas",
           lambda L, g: fonte(g.Gramatica, "_sortear_no",
                              "rng.choices(alts, weights=[self.tamanho(a) for a in alts])[0]", "rng.choice(alts)")),
    "G7": ("sem a próclise",
           lambda L, g: fonte(g, "proclise", "if any(w.lower() in _ATRAI", "if False and any(w.lower() in _ATRAI")),
    "G8": ("um algarismo numa frase",
           lambda L, g: regras(g, lambda r: r["cozinha.mais"].append("E ainda sobraram 3 fatias"))),
    "G9": ("o vocabulário esquece as palavras com concordância (o defeito que o detetor mostrou)",
           lambda L, g: fonte(g, "vocabulario", "for antes, spec, depois in _COLADA.findall(m):",
                              "for antes, spec, depois in []:")),
}


def um_caso(nome):
    sys.path.insert(0, str(AQUI))
    import gerador as g
    import leitura as L
    import testes
    CASOS[nome][1](L, g)
    suite = unittest.defaultTestLoader.loadTestsFromModule(testes)
    t0 = time.time()
    res = unittest.TextTestRunner(stream=io.StringIO(), verbosity=0).run(suite)
    caidos = sorted({t.id().split(".")[-1] for t, _ in res.failures + res.errors})
    print(json.dumps({"caso": nome, "testes": res.testsRun, "caidos": caidos, "segundos": round(time.time() - t0, 1)}))


def tabela(resultados):
    s = ["| caso | o que a mutação estraga | testes que falham | resultado |", "|---|---|---|---|"]
    bons = 0
    for r in resultados:
        nome = r["caso"]
        caidos = r["caidos"]
        if nome == "nenhuma":
            ok = not caidos
            res = "passam todos" if ok else "FALHA: " + ", ".join(caidos)
        else:
            ok = bool(caidos)
            res = "apanhada" if ok else "NÃO APANHADA"
        bons += ok
        nomes = ", ".join(f"`{c}`" for c in caidos[:3]) + (f" e mais {len(caidos) - 3}" if len(caidos) > 3 else "")
        s.append(f"| {nome} | {CASOS[nome][0]} | {len(caidos)}{': ' + nomes if caidos else ''} | {res} |")
    n = len(resultados) - 1
    s.append("")
    s.append(f"Controlo positivo: {'os ' + str(resultados[0]['testes']) + ' testes passam' if not resultados[0]['caidos'] else 'FALHOU'}. "
             f"Mutações apanhadas: {bons - (not resultados[0]['caidos'])} de {n}.")
    return "\n".join(s), bons == len(resultados)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--um", help=argparse.SUPPRESS)
    ap.add_argument("--colar", help="ficheiro .md onde substituir o bloco entre os marcadores")
    a = ap.parse_args()
    if a.um:
        um_caso(a.um)
        return
    resultados = []
    for nome in CASOS:
        p = subprocess.run([sys.executable, "-I", str(AQUI / "controlos.py"), "--um", nome],
                           capture_output=True, text=True)
        linha = [l for l in p.stdout.splitlines() if l.startswith("{")]
        if p.returncode != 0 or not linha:
            sys.exit(f"o caso {nome} não correu:\n{p.stdout}\n{p.stderr}")
        r = json.loads(linha[-1])
        print(f"{nome}: {len(r['caidos'])} testes falham ({r['segundos']} s)", file=sys.stderr, flush=True)
        resultados.append(r)
    t, tudo_bem = tabela(resultados)
    if a.colar:
        p = pathlib.Path(a.colar)
        doc = p.read_text(encoding="utf-8")
        if doc.count(INICIO) != 1 or doc.count(FIM) != 1:
            sys.exit(f"{p}: os marcadores têm de aparecer uma vez cada.")
        antes, resto = doc.split(INICIO)
        _, depois = resto.split(FIM)
        p.write_text(antes + INICIO + "\n" + t + "\n" + FIM + depois, encoding="utf-8")
        print(f"Bloco substituído em {p}.")
    else:
        print(t)
    if not tudo_bem:
        sys.exit(1)


if __name__ == "__main__":
    main()
