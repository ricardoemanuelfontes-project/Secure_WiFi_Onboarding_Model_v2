"""
Exporta o poema v6 (ponto 7, fase 2) para a app:

- core/src/main/kotlin/app/reczi/pgp/core/CancioneiroLexico2.kt: as listas (depois de tirar as formas
  que não existem e as colisões com os moldes da v6), os tempos dos verbos, as classes dos determinantes,
  os temas, os verbos dos moldes e os moldes da v6;
- core/src/main/resources/app/reczi/pgp/core/cancioneiro2-pares.txt: a tabela de pares, em inteiros. Uma
  linha por contexto (o token que vem antes da palavra de dados), com "lista:índice:r" para cada palavra
  que a poesia de H1 pôs a seguir a esse contexto, em que r = round(10 * n ** 0,6) e n é quantas vezes;
- um resumo das tabelas, cujo SHA-256 o teste de Kotlin confirma (a app tem de ver o mesmo);
- vetores de teste: poemas escritos aqui, que o leitor de Kotlin tem de ler byte a byte.

Na app, o peso da palavra i da lista k depois do contexto c é r(c, k, i) * S + 10 * MU * U, com U = 100
para todas (alfa 0), S = U * tamanho da lista e MU = 20. São inteiros: o código de Huffman sai igual em
qualquer máquina.

    venv/bin/python -I exportar_v6.py <corpus-H1.jsonl> <CancioneiroLexico2.kt> <pares.txt> <resumo.txt> <vetores.txt>

Precisa do wordfreq (as formas que não existem no português saem da lista). Depois de a app publicar este
formato, nada disto pode mudar: os poemas já enviados deixariam de abrir.
"""
import hashlib
import os
import random
import sys

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
sys.path.insert(0, os.path.join(AQUI, "..", "poema"))
import moldes_v6  # noqa: E402  (põe o verso.py e o texto.py no caminho)
import exportar  # noqa: E402  (o exportador da v5: formas, entradas originais, quebra de linhas)
import lexico  # noqa: E402
import verso  # noqa: E402
from verso import PALAVRA, dobra  # noqa: E402


def chave_txt(c):
    """A chave de contexto como texto (a mesma notação na app)."""
    if c == "^":
        return "^"
    if isinstance(c, tuple) and c[0] == "D":
        return f"D:{c[1]}:{c[2]}"
    if isinstance(c, tuple) and c[0] == "L":
        return f"L:{c[1]}:{c[2]}"
    assert isinstance(c, str) and c.isalpha(), c
    return c


def listas_todas(F):
    return ["N", "A", "VI", "VT"] + ["R:" + c for c in F.rimas]


def entradas_de(F, nome):
    return F.rimas[nome[2:]] if nome.startswith("R:") else F.listas[nome]


def alcancaveis(F, C):
    """Os contextos que o escritor pode produzir antes de uma palavra de dados (os outros nunca servem)."""
    out = {"^"}
    out.update(C.det_tipo.values())
    for nome in listas_todas(F):
        out.update(("L", nome, i) for i in range(len(entradas_de(F, nome))))
    for _, m in F.moldes:
        for f in m:
            if f.tipo == "L":
                ws = PALAVRA.findall(f.txt)
                if ws:
                    out.add(C.chave(dobra(ws[-1])))
            elif f.tipo == "M":
                v = verso.VERBOS_MOLDE[f.extra[0]]
                for x in v.values():
                    for y in (x if isinstance(x, list) else [x]):
                        out.add(C.chave(dobra(PALAVRA.findall(y)[-1])))
    for t in F.temas.values():
        for n in t["nomes"]:
            out.update((C.chave(dobra(n["sg"])), C.chave(dobra(n["pl"]))))
    for c in out:
        if isinstance(c, str) and c != "^":
            assert c not in F.ler, f"contexto que é palavra de dados: {c}"
    return out


def pares(F, C):
    """A tabela de pares só com os contextos alcançáveis, ordenada (contexto, lista, índice)."""
    alc = alcancaveis(F, C)
    ordem = {nome: j for j, nome in enumerate(listas_todas(F))}
    linhas = []
    for c in sorted(alc, key=chave_txt):
        n = C.n.get(c)
        if not n:
            continue
        itens = sorted(n.items(), key=lambda kv: (ordem[kv[0][0]], kv[0][1]))
        partes = []
        for (k, i), cont in itens:
            r = round(10 * cont ** moldes_v6.BETA)
            assert r >= 1
            partes.append(f"{k}:{i}:{r}")
        linhas.append(chave_txt(c) + "\t" + " ".join(partes))
    return "\n".join(linhas) + "\n"


def dets(C):
    """As classes dos determinantes: tipo.número=classe (a classe junta os que partilham formas sem acentos)."""
    return " ".join(f"{t}.{n}={c[1]}.{c[2]}" for (t, n), c in sorted(C.det_tipo.items()))


def resumo(F, C):
    exportar.confere(F)
    out = ["tempos " + " ".join(F.tempos), f"mu {moldes_v6.MU} beta {moldes_v6.BETA} u {moldes_v6.U}"]
    for nome in listas_todas(F):
        out.append("## " + nome)
        for i, e in enumerate(entradas_de(F, nome)):
            if nome.startswith("R:"):
                fs = [e["lema"], e["g"]]
            elif nome == "N":
                fs = exportar.formas(F, nome, e) + [e["g"]]
            else:
                fs = exportar.formas(F, nome, e)
            out.append(f"{i} " + " ".join(fs))
    out.append("## literais")
    out.append(" ".join(sorted(F.literais)))
    out.append("## dets")
    out.append(dets(C))
    return "\n".join(out) + "\n"


def kotlin(F, C):
    m_orig = verso.entradas(lexico.SUBST_M)
    f_orig = verso.entradas(lexico.SUBST_F)
    adj_orig = verso.entradas(lexico.ADJ)
    vi_orig = verso.entradas(lexico.VERBOS_I)
    vt_orig = verso.entradas(lexico.VERBOS_T)
    ordem = [e["g"] for e in F.listas["N"]]
    assert ordem == sorted(ordem, key=lambda g: 0 if g == "m" else 1), "N tem de ser masculinos e depois femininos"
    nm = [exportar.entrada_original(m_orig, e["lema"]) for e in F.listas["N"] if e["g"] == "m"]
    nf = [exportar.entrada_original(f_orig, e["lema"]) for e in F.listas["N"] if e["g"] == "f"]
    adj = [exportar.entrada_original(adj_orig, e["lema"]) for e in F.listas["A"]]
    vi = [exportar.entrada_original(vi_orig, e["lema"]) for e in F.listas["VI"]]
    vt = [exportar.entrada_original(vt_orig, e["lema"]) for e in F.listas["VT"]]
    rimas = [c + ": " + " ".join(f"{e['lema']}/{e['g']}" for e in ents) for c, ents in F.rimas.items()]
    temas = [nome + ": " + " ".join(f"{n['sg']}/{n['g']}" for n in t["nomes"]) + "; " + " | ".join(t["titulos"])
             for nome, t in F.temas.items()]
    moldes = [s for s, _ in F.moldes]
    assert len(set(moldes)) == len(moldes), "moldes repetidos"
    verbos = [v + ": " + "; ".join(f"{t}={','.join(d[t])}" for t in ("p", "e", "i", "s")) + f"; inf={d['inf']}"
              for v, d in verso.VERBOS_MOLDE.items()]

    def bloco(nome, doc, conteudo):
        assert '"""' not in conteudo and "$" not in conteudo
        assert len(conteudo.encode("utf-8")) < 60000, f"{nome} grande de mais para uma constante"
        return f"    /** {doc} */\n    const val {nome} = \"\"\"\n{conteudo}\n\"\"\"\n"

    partes = [
        "package app.reczi.pgp.core\n",
        "/**",
        " * O léxico e os moldes do [Cancioneiro2] (o poema da 1.14, formato v6 do poema). Gerado por",
        " * pesquisa/poema_contexto/exportar_v6.py: não editar à mão. A tabela de pares está em",
        " * resources/app/reczi/pgp/core/cancioneiro2-pares.txt (gerada pelo mesmo script).",
        " *",
        " * As listas (palavras e formas, pela ordem), os [TEMPOS] e a tabela de pares são o formato: NUNCA",
        " * alterar nem reordenar, ou os poemas já enviados deixam de abrir. O `Cancioneiro2Test` fixa-os com",
        " * um SHA-256. Os moldes, os temas e os verbos dos moldes não levam dados, mas também são formato:",
        " * as palavras deles são os contextos das palavras de dados (e entram no SHA-256 pelos literais).",
        " * As classes dos determinantes calcula-as a app (as mesmas do protótipo: o SHA-256 também as fixa).",
        " *",
        " * Notação (a do lexico.py), sem pesos (na v6 todas as palavras de uma lista pesam o mesmo):",
        " * - substantivos: \"singular\" ou \"singular/plural\";",
        " * - adjetivos: \"masculino\" ou \"masc/fem/masc. plural/fem. plural\";",
        " * - verbos: \"infinitivo\" ou \"infinitivo:forma=valor,...\" para as formas irregulares;",
        " * - rimas: \"classe: palavra/género ...\";",
        " * - temas: \"tema: palavra/género ...; título | título ...\".",
        " */",
        "internal object CancioneiroLexico2 {",
        "    /** As formas dos verbos que os moldes usam (e que o leitor conhece), por esta ordem. */",
        f"    const val TEMPOS = \"{' '.join(F.tempos)}\"\n",
        "    /** Alisamento dos pares, o beta com que a tabela foi feita e o peso de cada palavra (alfa 0: todas iguais). */",
        f"    const val MU = {moldes_v6.MU}",
        f"    const val BETA = \"{moldes_v6.BETA}\"",
        f"    const val U = {moldes_v6.U}\n",
        bloco("NOMES_M", "Substantivos masculinos (na lista N vêm primeiro).", exportar.quebra(nm)),
        bloco("NOMES_F", "Substantivos femininos (na lista N vêm a seguir aos masculinos).", exportar.quebra(nf)),
        bloco("ADJETIVOS", "Adjetivos.", exportar.quebra(adj)),
        bloco("VERBOS_I", "Verbos intransitivos.", exportar.quebra(vi)),
        bloco("VERBOS_T", "Verbos transitivos.", exportar.quebra(vt)),
        bloco("RIMAS", "Palavras de rima, por classe (só as classes com 4 ou mais).", "\n".join(rimas)),
        bloco("TEMAS", "Temas: substantivos de decoração (não levam dados) e títulos.", "\n".join(temas)),
        bloco("VERBOS_MOLDE", "Verbos dos moldes (não levam dados): presente, pretérito, imperfeito, conjuntivo e infinitivo.",
              "\n".join(verbos)),
        bloco("MOLDES", "Moldes de verso da v6 (ver Cancioneiro.lerMolde).", "\n".join(moldes)),
        "}",
    ]
    return "\n".join(partes) + "\n"


def vetores(F, C):
    """Poemas escritos aqui para o leitor de Kotlin: 8 normais e 2 em desgarrada."""
    import verso_ctx
    rng = random.Random(2026)
    out = []
    for j in range(10):
        nb = rng.randrange(20, 120)
        dados = bytes(rng.randrange(256) for _ in range(nb))
        desafio = None
        if j >= 8:
            desafio = (sorted(F.temas)[j % len(F.temas)], sorted(F.rimas)[j % len(F.rimas)])
        E = verso_ctx.EscritorCtx(F, random.Random(1000 + j), C, rima=True)
        p = E.poema(dados, desafio)
        assert verso_ctx.ler_ctx(F, C, p)[:nb] == dados, f"vetor {j}: ida e volta falhou"
        out.append(f"### {dados.hex()}\n{p}\n")
    return "\n".join(out)


def main():
    try:
        import wordfreq  # noqa: F401
    except ImportError:
        sys.exit("Precisa do wordfreq: sem ele as listas saem diferentes das da app.")
    h1, saida_kt, saida_pares, saida_resumo, saida_vetores = sys.argv[1:6]
    F, C = moldes_v6.formato(h1)
    r = resumo(F, C)
    p = pares(F, C)
    for caminho, txt in ((saida_resumo, r), (saida_pares, p), (saida_kt, kotlin(F, C)), (saida_vetores, vetores(F, C))):
        with open(caminho, "w", encoding="utf-8", newline="\n") as f:
            f.write(txt)
    h1_sha = hashlib.sha256(open(h1, "rb").read()).hexdigest()
    print("corpus H1 sha256", h1_sha)
    print("resumo sha256", hashlib.sha256(r.encode("utf-8")).hexdigest())
    print("pares sha256", hashlib.sha256(p.encode("utf-8")).hexdigest())
    print({k: len(v) for k, v in F.listas.items()}, "rimas", len(F.rimas), "literais", len(F.literais),
          "moldes", len(F.moldes), "contextos", p.count("\n"), "pares", sum(len(x.split("\t")[1].split()) for x in p.strip().split("\n")),
          f"tabela {len(p.encode('utf-8')) / 1024:.0f} KB")


if __name__ == "__main__":
    main()
