#!/usr/bin/env python3
"""
Medidas da fase 1 do ponto 17 (ensaio em Python; não mexe na app): o gerador com fio (gerador.py)
escrito pela leitura por hash (leitura.py).

  1. Entropia de cada lugar com bits, por enumeração exata das regras (com os pesos): quantas frases
     diferentes, entropia de Shannon e entropia mínima (a da frase mais provável). Daí o k máximo.
  2. Distorção da amostragem com rejeição: para uma chave ao acaso, a distribuição das frases que o
     escritor põe (Q) contra a do gerador sem segredo (P). Distância de variação total, divergência
     KL(Q‖P) por frase (limite de cima para quem tem o gerador mas não a chave) e a parte dos valores
     de k bits que nenhuma frase dá (aí o escritor falha e tem de recomeçar com outras escolhas).
  3. Mensagens a sério: para cada tamanho e cada k, mensagens escritas pelo escritor, com o estilo
     próprio de cada par: palavras, frases, balões, letras, tentativas por frase, recomeços, tempo
     em Python, e se quem lê recupera o corpo (ida e volta).
  4. O fio: numa resposta, se o primeiro bloco é sobre o tema do fim da mensagem recebida.

Com --amostras PASTA, escreve também as amostras para o detetor (formato "### ..." com uma frase por
linha) e o vocabulário do gerador.

Uso, nesta pasta:
    python3 -I medir.py [--rapido] [--colar FASE1.md] [--json resultados.json] [--amostras PASTA]
"""
import argparse
import json
import math
import pathlib
import random
import statistics
import sys
import time

AQUI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI))
import gerador as g  # noqa: E402
import leitura as L  # noqa: E402

INICIO = "<!-- início: gerado por pesquisa/conversa_disfarce/medir.py; não editar à mão -->"
FIM = "<!-- fim: gerado por pesquisa/conversa_disfarce/medir.py -->"

# Os tamanhos de contas.py para "Chego às 8.": hoje, e a compacta (esboço) com a chave inteira, com
# um bocado de chave e sem chave.
TAMANHOS = [("compacta, sem chave", 22), ("compacta, um bocado de chave", 30), ("compacta, chave inteira", 56),
            ("conversa privada de hoje", 96)]
KS = [8, 10, 12]
# A k = 12 só se medem os tamanhos pequenos: os lugares têm 9 a 13 bits de entropia mínima (tabela 1),
# muitos valores de 12 bits não têm frase, e cada falha gasta 64 × 2^12 tentativas antes de recomeçar.
K12_ATE = 30
CHAVES = [bytes([i]) * 32 for i in (1, 2, 3)]  # chaves de ensaio para a distorção
CHAVE, CHAVE_ETIQUETA = b"m" * 32, b"t" * 32
RECOMECOS = 5
AMOSTRAS_N, AMOSTRAS_TAM, AMOSTRAS_K = 150, 30, 10


def dec(x, casas=1):
    return f"{x:.{casas}f}".replace(".", ",")


# ---------------------------------------------------------------------------------------------
# 1 e 2: entropia e distorção, por enumeração

def estado_tipico(ctx, t, abre):
    """O estado de um lugar: pessoa e segunda pessoa amigas, a coisa do tema, o nome por dizer no
    início do bloco e já dito na continuação."""
    amigos = [p for p in ctx.pessoas(ctx.animal.dono) if not p.familia]
    coisa = g.LISTAS[g.COISA_DO_TEMA[t]][0] if t in g.COISA_DO_TEMA else None
    return g.Estado(ctx, ctx.animal.dono, S=amigos[0], Q=amigos[1], O=coisa, S_dito=not abre)


def entropia(dist):
    h = -sum(p * math.log2(p) for p in dist.values() if p > 0)
    return h, -math.log2(max(dist.values()))


def distorcao(dist, k, chave):
    """(variação total, KL(Q‖P) em bits por frase, parte dos valores sem frase) para uma chave."""
    nb = 1 << k
    massa = [0.0] * nb
    hs = {}
    for s, p in dist.items():
        h = L.bits_da_frase(chave, s, k)
        hs[s] = h
        massa[h] += p
    vazios = sum(1 for m in massa if m == 0.0) / nb
    tv = kl = 0.0
    for s, p in dist.items():
        q = p / (nb * massa[hs[s]] * (1.0 - vazios))
        tv += abs(p - q)
        kl += q * math.log2(q / p)
    return tv / 2, kl, vazios


def lugares():
    ctx = g.contexto(1)
    out = []
    for t in g.TEMAS:
        for regra, abre in (("abre1", True), ("abre2", True), ("continua", False)):
            est = estado_tipico(ctx, t, abre)
            dist = g.G.distribuicao(f"{t}.{regra}", est, L.normalizar)
            h, hmin = entropia(dist)
            d = {}
            for k in KS:
                rs = [distorcao(dist, k, c) for c in CHAVES]
                d[k] = tuple(statistics.mean(r[i] for r in rs) for i in range(3))
            out.append({"tema": t, "lugar": regra, "frases": len(dist), "H": h, "Hmin": hmin, "dist": d})
    return out


# ---------------------------------------------------------------------------------------------
# 3: mensagens

def contar(texto):
    ls = texto.split("\n")
    fr = [f for l in ls for f in L.frases(l)]
    return {"palavras": L.contar_palavras(texto), "frases": len(fr), "com_bits": sum(1 for f in fr if L.leva_bits(f)),
            "baloes": len(ls), "letras": len(texto)}


def escrever(corpo, k, ctx, rng, estilo=None, com_fio=True, recebida=None, quem="A", registo=None):
    """Escreve com recomeços: se o escritor falhar (SemFrase), recomeça com outras escolhas."""
    for r in range(1, RECOMECOS + 1):
        def esc(n, escolher):
            if registo is not None:
                registo.clear()
            return g.escrever_mensagem(ctx, quem, n, escolher, rng, recebida=recebida, estilo=estilo, com_fio=com_fio,
                                       registo=registo)
        try:
            texto, tent = L.escrever(corpo, CHAVE, CHAVE_ETIQUETA, k, esc, rng)
            return texto, tent, r
        except L.SemFrase:
            continue
    return None, None, RECOMECOS


def medir_casa(tam, k, n):
    rng = random.Random(f"medir:{tam}:{k}")
    linhas, tentativas, tempos, leituras = [], [], [], []
    recomecos, falhou, ida_volta = 0, 0, 0
    for i in range(n):
        ctx = g.contexto(f"medir:{tam}:{k}:{i}")
        corpo = rng.randbytes(tam - L.ETIQUETA)
        t0 = time.perf_counter()
        texto, tent, r = escrever(corpo, k, ctx, rng)
        tempos.append(time.perf_counter() - t0)
        recomecos += r - 1
        if texto is None:
            falhou += 1
            continue
        tentativas += tent
        linhas.append(contar(texto))
        t0 = time.perf_counter()
        lido = L.ler(texto, CHAVE, CHAVE_ETIQUETA, k)
        leituras.append(time.perf_counter() - t0)
        ida_volta += lido == corpo
    tentativas.sort()
    media = {c: statistics.mean(x[c] for x in linhas) for c in linhas[0]} if linhas else {}
    return {"tamanho": tam, "k": k, "mensagens": n, "escritas": len(linhas), "falharam": falhou, "recomecos": recomecos,
            "ida_volta": ida_volta, "media": media,
            "palavras_min_max": (min(x["palavras"] for x in linhas), max(x["palavras"] for x in linhas)) if linhas else None,
            "tentativas_media": statistics.mean(tentativas) if tentativas else None,
            "tentativas_p99": tentativas[int(0.99 * (len(tentativas) - 1))] if tentativas else None,
            "tentativas_max": tentativas[-1] if tentativas else None,
            "segundos_escrever": statistics.mean(tempos), "segundos_escrever_max": max(tempos),
            "segundos_ler": statistics.mean(leituras) if leituras else None}


def velocidade():
    """Candidatas por segundo (sorteio + normalização + HMAC), em Python, nesta máquina."""
    ctx = g.contexto(1)
    est = estado_tipico(ctx, "horta", False)
    rng = random.Random(1)
    n, t0 = 20000, time.perf_counter()
    for _ in range(n):
        L.bits_da_frase(CHAVE, L.normalizar(g.proclise(g.G.sortear("horta.continua", est, rng))), 10)
    return n / (time.perf_counter() - t0)


# ---------------------------------------------------------------------------------------------
# 4: o fio

def fio(n=300):
    """Numa resposta: o tema do primeiro bloco é o do último bloco da recebida? E quando a recebida
    acaba numa pergunta, a resposta começa por uma resposta curta?"""
    rng = random.Random("fio")
    certo = perg = perg_ok = 0
    for i in range(n):
        ctx = g.contexto(f"fio:{i}", g.ESTILO_LEGENDAS)
        ra, rb = [], []
        a = g.escrever_mensagem(ctx, "A", 10, lambda am: am(), rng, registo=ra)
        b = g.escrever_mensagem(ctx, "B", 10, lambda am: am(), rng, recebida=a, registo=rb)
        ultimo = ra[-1]
        esperado = ultimo if (ultimo != "animais" or ctx.animal.dono == "B") else None
        certo += (rb[0] == esperado) if esperado else (rb[0] != "animais")
        if a.rstrip().endswith("?"):
            perg += 1
            perg_ok += b.split("\n")[0] in g.ENCHER["resposta"]
    return {"respostas": n, "tema_certo": certo, "recebidas_com_pergunta": perg, "comecam_por_resposta": perg_ok}


# ---------------------------------------------------------------------------------------------
# Amostras para o detetor

def frases_por_linha(texto):
    return [f for l in texto.split("\n") for f in L.frases(l)]


def amostras(pasta):
    pasta = pathlib.Path(pasta)
    pasta.mkdir(parents=True, exist_ok=True)
    feitas = {}
    for nome, com_fio in (("prototipo-com-fio", True), ("prototipo-sem-fio", False)):
        rng = random.Random(f"amostras:{nome}")
        out = []
        for i in range(AMOSTRAS_N):
            ctx = g.contexto(f"amostras:{i}", g.ESTILO_LEGENDAS)
            corpo = rng.randbytes(AMOSTRAS_TAM - L.ETIQUETA)
            texto, _, _ = escrever(corpo, AMOSTRAS_K, ctx, rng, com_fio=com_fio)
            if texto is None:
                continue
            assert L.ler(texto, CHAVE, CHAVE_ETIQUETA, AMOSTRAS_K) == corpo
            out.append(f"### {nome} {i}")
            out.extend(frases_por_linha(texto))
        (pasta / f"{nome}.txt").write_text("\n".join(out) + "\n", encoding="utf-8")
        feitas[nome] = sum(1 for l in out if l.startswith("### "))
    (pasta / "vocabulario.txt").write_text("\n".join(sorted(g.vocabulario())) + "\n", encoding="utf-8")
    return feitas


# ---------------------------------------------------------------------------------------------
# Tabelas

def tabelas(lug, casas, vel, f, rapido):
    s = []
    s.append("**1. Entropia de cada lugar com bits** (enumeração exata, com os pesos; um estado típico por "
             "tema: pessoa e segunda pessoa amigas, a coisa do tema, o nome por dizer no início do bloco e "
             "já dito na continuação)")
    s.append("")
    s.append("| Tema | Lugar | Frases diferentes | Entropia (bits) | Entropia mínima (bits) | k máximo (mínima − 2) |")
    s.append("|---|---|---|---|---|---|")
    for x in lug:
        s.append(f"| {x['tema']} | {x['lugar']} | {x['frases']} | {dec(x['H'])} | {dec(x['Hmin'])} | "
                 f"{max(0, math.floor(x['Hmin'] - 2))} |")
    s.append("")
    s.append("**2. Distorção da amostragem com rejeição** (média de 3 chaves de ensaio; Q = o que o escritor "
             "põe, P = o gerador sem segredo)")
    s.append("")
    s.append("| Tema | Lugar | " + " | ".join(f"k = {k}: variação total; KL(Q‖P); valores sem frase" for k in KS) + " |")
    s.append("|---|---|" + "---|" * len(KS))
    for x in lug:
        cel = []
        for k in KS:
            tv, kl, vz = x["dist"][k]
            cel.append(f"{dec(100 * tv)}%; {kl:.3f}; {dec(100 * vz)}%")
        s.append(f"| {x['tema']} | {x['lugar']} | " + " | ".join(cel) + " |")
    s.append("")
    s.append("KL(Q‖P) em bits por frase: é o limite de cima do que ganha, por frase, quem tem o gerador mas "
             "não tem a chave (a média sobre as chaves não pode ser pior do que isto). \"Valores sem frase\": "
             "a parte dos 2^k valores que nenhuma frase do lugar dá; quando a mensagem precisa de um deles, o "
             "escritor falha e recomeça com outras escolhas (outro tema, outra pessoa).")
    s.append("")
    s.append(f"**3. Mensagens escritas pelo escritor** ({casas[0]['mensagens']} mensagens por casa a k = 8 e 10, "
             f"{[c for c in casas if c['k'] == 12][0]['mensagens']} a k = 12; estilo próprio de cada par; até "
             f"{RECOMECOS} recomeços). A k = 12, só até {K12_ATE} bytes: a tabela 2 mostra porquê (valores sem frase).")
    s.append("")
    s.append("| Tamanho | k | Palavras (média; mín.–máx.) | Frases (com bits) | Balões | Letras | Tentativas por frase "
             "(média; p99; máx.) | Recomeços | Falhas | Ida e volta | Escrever (s, média; máx.) | Ler (s) |")
    s.append("|---|---|---|---|---|---|---|---|---|---|---|---|")
    nomes = dict((t, n) for n, t in TAMANHOS)
    for c in casas:
        m = c["media"]
        if not m:
            s.append(f"| {c['tamanho']} B ({nomes[c['tamanho']]}) | {c['k']} | — | — | — | — | — | {c['recomecos']} | "
                     f"{c['falharam']}/{c['mensagens']} | — | — | — |")
            continue
        s.append(f"| {c['tamanho']} B ({nomes[c['tamanho']]}) | {c['k']} | {dec(m['palavras'], 0)}; "
                 f"{c['palavras_min_max'][0]}–{c['palavras_min_max'][1]} | {dec(m['frases'], 0)} ({dec(m['com_bits'], 0)}) | "
                 f"{dec(m['baloes'], 0)} | {dec(m['letras'], 0)} | {dec(c['tentativas_media'], 0)}; {c['tentativas_p99']}; "
                 f"{c['tentativas_max']} | {c['recomecos']} | {c['falharam']}/{c['mensagens']} | "
                 f"{c['ida_volta']}/{c['escritas']} | {dec(c['segundos_escrever'], 2)}; {dec(c['segundos_escrever_max'], 1)} | "
                 f"{dec(c['segundos_ler'], 3)} |")
    s.append("")
    s.append(f"Velocidade do Python nesta máquina: {dec(vel / 1000)} mil candidatas por segundo (sorteio, "
             f"normalização e HMAC). Num telemóvel, em Kotlin, está por medir.")
    s.append("")
    s.append(f"**4. O fio** ({f['respostas']} pares de mensagem e resposta, sem segredo)")
    s.append("")
    s.append(f"- O primeiro bloco da resposta é sobre o tema do último bloco da recebida: "
             f"{f['tema_certo']} de {f['respostas']} ({dec(100 * f['tema_certo'] / f['respostas'])}%). Quando o "
             f"tema é o animal e quem responde não é o dono, conta como certo se a resposta não falar do animal "
             f"como seu (pergunta por ele).")
    s.append(f"- Recebidas que acabam numa pergunta: {f['recebidas_com_pergunta']}; destas, a resposta começa por "
             f"uma resposta curta (\"Claro!\", \"Ainda não\") em {f['comecam_por_resposta']}.")
    if rapido:
        s.append("")
        s.append("(Corrida rápida, com menos mensagens: só para ensaiar o script.)")
    return "\n".join(s)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--rapido", action="store_true")
    ap.add_argument("--colar")
    ap.add_argument("--json")
    ap.add_argument("--amostras")
    a = ap.parse_args()
    if a.amostras:
        print("amostras:", amostras(a.amostras), file=sys.stderr, flush=True)
    t0 = time.time()
    lug = lugares()
    print(f"lugares: {time.time() - t0:.0f} s", file=sys.stderr, flush=True)
    casas = []
    for _, tam in TAMANHOS:
        for k in KS:
            if k == 12 and tam > K12_ATE:
                continue
            n = (1 if k == 12 else 2) if a.rapido else (6 if k == 12 else 24)
            t0 = time.time()
            casas.append(medir_casa(tam, k, n))
            print(f"{tam} B, k = {k}: {time.time() - t0:.0f} s", file=sys.stderr, flush=True)
    vel = velocidade()
    f = fio(20 if a.rapido else 300)
    t = tabelas(lug, casas, vel, f, a.rapido)
    if a.json:
        pathlib.Path(a.json).write_text(json.dumps({"lugares": lug, "casas": casas, "velocidade": vel, "fio": f},
                                                   ensure_ascii=False, indent=1), encoding="utf-8")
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


if __name__ == "__main__":
    main()
