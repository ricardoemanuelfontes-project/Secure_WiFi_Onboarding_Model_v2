"""
Exporta o poema novo para a app: o léxico final (depois de tirar as formas que não existem e as
colisões), com o peso de cada palavra, os moldes e os verbos dos moldes, para
core/src/main/kotlin/app/reczi/pgp/core/CancioneiroLexico.kt. Escreve também um resumo das tabelas
(formas e códigos de cada palavra, e as palavras que nunca levam dados), cujo SHA-256 o teste de
Kotlin confirma: assim a app lê exatamente o que o protótipo escreve.

    venv/bin/python -I exportar.py <CancioneiroLexico.kt> <resumo.txt>

Precisa do wordfreq (os pesos saem das frequências do português). Depois de a app publicar este
formato, o léxico nunca mais pode mudar: os poemas já enviados deixariam de abrir.
"""
import hashlib
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lexico  # noqa: E402
import verso  # noqa: E402


def formas(F, k, e):
    if k == "N":
        return [e["sg"], e["pl"]]
    if k == "A":
        return list(e["f"])
    return [e["f"][t] for t in F.tempos]


def confere(F):
    """Cada forma (sem acentos) é de uma só entrada, e nunca de uma palavra que não leva dados."""
    dono = {}
    for nome in ["N", "A", "VI", "VT"] + ["R:" + c for c in F.rimas]:
        ents = F.rimas[nome[2:]] if nome.startswith("R:") else F.listas[nome]
        lemas = [e["lema"] for e in ents]
        assert len(set(lemas)) == len(lemas), f"lema repetido em {nome}"
        for i, e in enumerate(ents):
            fs = [e["lema"]] if nome.startswith("R:") else formas(F, nome, e)
            for f in fs:
                d = verso.dobra(f)
                assert d not in F.literais, (d, nome)
                assert dono.setdefault(d, (nome, i)) == (nome, i), (d, dono[d], (nome, i))


def resumo(F):
    """As tabelas como a app as vê: por lista, cada entrada com o código e as formas."""
    confere(F)
    out = ["tempos " + " ".join(F.tempos)]
    nomes = ["N", "A", "VI", "VT"] + ["R:" + c for c in F.rimas]
    for nome in nomes:
        out.append("## " + nome)
        if nome.startswith("R:"):
            ents = F.rimas[nome[2:]]
        else:
            ents = F.listas[nome]
        cod = F.cod[nome].cod
        for i, e in enumerate(ents):
            if nome.startswith("R:"):
                fs = [e["lema"], e["g"]]
            elif nome == "N":
                fs = formas(F, nome, e) + [e["g"]]
            else:
                fs = formas(F, nome, e)
            out.append(f"{i} {cod[i]} " + " ".join(fs))
    out.append("## literais")
    out.append(" ".join(sorted(F.literais)))
    return "\n".join(out) + "\n"


def entrada_original(bloco_lemas, lema):
    """A entrada do lexico.py (com o plural ou as exceções escritas) de um lema."""
    for e in bloco_lemas:
        if e.split("/")[0].split(":")[0] == lema:
            return e
    raise KeyError(lema)


def quebra(itens, largura=100, recuo=""):
    linhas, atual = [], ""
    for it in itens:
        if atual and len(atual) + 1 + len(it) > largura:
            linhas.append(recuo + atual)
            atual = it
        else:
            atual = (atual + " " + it) if atual else it
    if atual:
        linhas.append(recuo + atual)
    return "\n".join(linhas)


def kotlin(F):
    m_orig = verso.entradas(lexico.SUBST_M)
    f_orig = verso.entradas(lexico.SUBST_F)
    adj_orig = verso.entradas(lexico.ADJ)
    vi_orig = verso.entradas(lexico.VERBOS_I)
    vt_orig = verso.entradas(lexico.VERBOS_T)

    def peso(k, e):
        return verso.frequencia(formas(F, k, e))

    nm, nf = [], []
    for e in F.listas["N"]:
        if e["g"] == "m":
            nm.append(f"{entrada_original(m_orig, e['lema'])}#{peso('N', e)}")
        else:
            nf.append(f"{entrada_original(f_orig, e['lema'])}#{peso('N', e)}")
    # A ordem da lista N é: todos os masculinos e depois todos os femininos.
    ordem = [e["g"] for e in F.listas["N"]]
    assert ordem == sorted(ordem, key=lambda g: 0 if g == "m" else 1), "N tem de ser masculinos e depois femininos"
    adj = [f"{entrada_original(adj_orig, e['lema'])}#{peso('A', e)}" for e in F.listas["A"]]
    vi = [f"{entrada_original(vi_orig, e['lema'])}#{peso('VI', e)}" for e in F.listas["VI"]]
    vt = [f"{entrada_original(vt_orig, e['lema'])}#{peso('VT', e)}" for e in F.listas["VT"]]
    rimas = []
    for c, ents in F.rimas.items():
        rimas.append(c + ": " + " ".join(f"{e['lema']}/{e['g']}#{verso.frequencia([e['lema']])}" for e in ents))
    temas = []
    for nome, t in F.temas.items():
        temas.append(nome + ": " + " ".join(f"{n['sg']}/{n['g']}" for n in t["nomes"]) + "; " + " | ".join(t["titulos"]))
    moldes = verso.MOLDES.strip().split("\n")
    assert len(set(moldes)) == len(moldes), "moldes repetidos"
    verbos = []
    for v, d in verso.VERBOS_MOLDE.items():
        verbos.append(v + ": " + "; ".join(f"{t}={','.join(d[t])}" for t in ("p", "e", "i", "s")))

    def bloco(nome, doc, conteudo):
        assert '"""' not in conteudo and "$" not in conteudo
        return f"    /** {doc} */\n    const val {nome} = \"\"\"\n{conteudo}\n\"\"\"\n"

    partes = [
        "package app.reczi.pgp.core\n",
        "/**",
        " * O léxico e os moldes do [Cancioneiro] (o poema da 1.8). Gerado por pesquisa/poema/exportar.py a",
        " * partir do lexico.py e do verso.py: não editar à mão.",
        " *",
        " * As listas (palavras, formas e pesos) e os [TEMPOS] são o formato: NUNCA alterar, reordenar nem",
        " * mudar um peso, ou os poemas já enviados deixam de abrir. O `CancioneiroTest` fixa-os com um",
        " * SHA-256. Os moldes, os temas e os verbos dos moldes não levam dados: podem mudar, desde que",
        " * nenhuma palavra deles seja forma de uma palavra das listas (o teste confirma).",
        " *",
        " * Notação (a do lexico.py), com o peso depois de \"#\":",
        " * - substantivos: \"singular\" ou \"singular/plural\";",
        " * - adjetivos: \"masculino\" ou \"masc/fem\" ou \"masc/fem/masc. plural/fem. plural\";",
        " * - verbos: \"infinitivo\" ou \"infinitivo:forma=valor,...\" para as formas irregulares;",
        " * - rimas: \"classe: palavra/género#peso ...\";",
        " * - temas: \"tema: palavra/género ...; título | título ...\".",
        " */",
        "internal object CancioneiroLexico {",
        f"    /** As formas dos verbos que os moldes usam (e que o leitor conhece), por esta ordem. */",
        f"    const val TEMPOS = \"{' '.join(F.tempos)}\"\n",
        bloco("NOMES_M", "Substantivos masculinos (na lista N vêm primeiro).", quebra(nm)),
        bloco("NOMES_F", "Substantivos femininos (na lista N vêm a seguir aos masculinos).", quebra(nf)),
        bloco("ADJETIVOS", "Adjetivos.", quebra(adj)),
        bloco("VERBOS_I", "Verbos intransitivos.", quebra(vi)),
        bloco("VERBOS_T", "Verbos transitivos.", quebra(vt)),
        bloco("RIMAS", "Palavras de rima, por classe (só as classes com 4 ou mais).", "\n".join(rimas)),
        bloco("TEMAS", "Temas: substantivos de decoração (não levam dados) e títulos.", "\n".join(temas)),
        bloco("VERBOS_MOLDE", "Verbos dos moldes (não levam dados): presente, pretérito, imperfeito e conjuntivo.", "\n".join(verbos)),
        bloco("MOLDES", "Moldes de verso (ver Cancioneiro.Molde).", "\n".join(moldes)),
        "}",
    ]
    return "\n".join(partes) + "\n"


def main():
    saida_kt, saida_resumo = sys.argv[1], sys.argv[2]
    # Sem o wordfreq o verso.py não falha: dá pesos todos iguais e resolve as colisões de outra
    # maneira, ou seja, outro formato. Aqui isso seria um léxico errado: recusa.
    try:
        import wordfreq  # noqa: F401
    except ImportError:
        sys.exit("Precisa do wordfreq: sem ele as listas e os pesos saem diferentes dos da app.")
    F = verso.Formato()
    r = resumo(F)
    with open(saida_resumo, "w", encoding="utf-8") as f:
        f.write(r)
    with open(saida_kt, "w", encoding="utf-8") as f:
        f.write(kotlin(F))
    print("resumo sha256", hashlib.sha256(r.encode("utf-8")).hexdigest())
    print({k: len(v) for k, v in F.listas.items()}, "rimas", len(F.rimas), "literais", len(F.literais))


if __name__ == "__main__":
    main()
