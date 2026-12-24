#!/usr/bin/env python3
"""
Testes do ensaio do ponto 17 (fase 1): a leitura por hash (leitura.py) e o gerador com fio
(gerador.py). Correr com:  python3 -I testes.py   (ou  python3 -I -m unittest testes)

Os controlos negativos (mutações que estes testes têm de apanhar) estão em controlos.py.
"""
import collections
import math
import pathlib
import random
import re
import sys
import unittest

AQUI = pathlib.Path(__file__).resolve().parent
sys.path.insert(0, str(AQUI))

import contas  # noqa: E402
import gerador as g  # noqa: E402
import leitura as L  # noqa: E402

KT = AQUI.parents[1] / "core/src/test/kotlin/app/reczi/pgp/core/CancioneiroTest.kt"
CHAVE, CHAVE_ETIQUETA = b"k" * 32, b"e" * 32


def proibidas():
    """A lista BANNED do CancioneiroTest (lida do ficheiro, para não haver duas cópias) e a da conversa."""
    m = re.search(r'val BANNED = """(.*?)"""', KT.read_text(encoding="utf-8"), re.S)
    poema = set(m.group(1).split())
    assert len(poema) > 100, "a lista do CancioneiroTest não foi lida"
    return {g._sem_acentos(w.lower()) for w in poema | g.CONVERSA_PROIBIDAS}


def contextos_de_ensaio():
    """Contextos que cobrem os dois géneros de quem fala e as duas espécies (gato e cão)."""
    out, vistos = [], set()
    for s in range(200):
        ctx = g.contexto(s, g.ESTILO_LEGENDAS)
        chave = (ctx.genero["A"], ctx.animal.especie, ctx.animal.g)
        if chave not in vistos:
            vistos.add(chave)
            out.append(ctx)
    return out


def estados(ctx, quem, tema):
    """Estados para enumerar uma regra: com o nome da pessoa ainda por dizer e já dito, com uma pessoa
    de cada género, e com a coisa do bloco."""
    pessoas = ctx.pessoas(quem)
    f = next(p for p in pessoas if p.g == "f")
    m = next(p for p in pessoas if p.g == "m")
    coisa = g.LISTAS[g.COISA_DO_TEMA[tema]][0] if tema in g.COISA_DO_TEMA else None
    for S, Q in ((f, m), (m, f)):
        for dito in (False, True):
            yield g.Estado(ctx, quem, S=S, Q=Q, O=coisa, S_dito=dito)


def mensagem(ctx, quem, n, rng, recebida=None, estilo=None, com_fio=True):
    return g.escrever_mensagem(ctx, quem, n, lambda amostrar: amostrar(), rng, recebida=recebida, estilo=estilo,
                               com_fio=com_fio)


def escrever(corpo, k, rng, ctx, quem="A", recebida=None, estilo=None, com_fio=True, chave=CHAVE):
    def esc(n, escolher):
        return g.escrever_mensagem(ctx, quem, n, escolher, rng, recebida=recebida, estilo=estilo, com_fio=com_fio)
    texto, _ = L.escrever(corpo, chave, CHAVE_ETIQUETA, k, esc, rng)
    return texto


# ---------------------------------------------------------------------------------------------
# Léxico e frases

class Lexico(unittest.TestCase):
    def test_vocabulario_sem_proibidas_nem_algarismos(self):
        mas = proibidas()
        voc = {g._sem_acentos(w) for w in g.vocabulario()}
        self.assertFalse(voc & mas, f"palavras proibidas no vocabulário: {sorted(voc & mas)}")
        self.assertFalse([w for w in g.vocabulario() if re.search(r"\d", w)])

    def test_mensagens_sem_proibidas_nem_algarismos(self):
        # O vocabulário é uma extração dos moldes; aqui o mesmo controlo nas mensagens tal como saem.
        mas = proibidas()
        rng = random.Random(1)
        for s in range(60):
            ctx = g.contexto(s)
            t1 = mensagem(ctx, "A", 12, rng)
            t2 = mensagem(ctx, "B", 12, rng, recebida=t1)
            for t in (t1, t2):
                ws = {g._sem_acentos(w.lower()) for w in re.findall(r"[^\W\d_]+", t)}
                self.assertFalse(ws & mas, f"{sorted(ws & mas)} em:\n{t}")
                self.assertFalse(re.search(r"\d", t), t)

    def test_vocabulario_cobre_tudo_o_que_o_gerador_escreve(self):
        # O vocabulário vai para o adversário que tem a app (detetor --listas-ficheiro): se lhe faltar uma
        # palavra que o gerador escreve, o protótipo parece mais difícil de apanhar do que é. Defeito
        # encontrado no detetor: faltavam as palavras com concordância ("salgad«O:o/a/os/as»").
        voc = {g._sem_acentos(w) for w in g.vocabulario()}
        rng = random.Random(15)
        falta = set()
        for s in range(60):
            ctx = g.contexto(s)
            t1 = mensagem(ctx, "A", 12, rng)
            t2 = mensagem(ctx, "B", 12, rng, recebida=t1)
            t3 = mensagem(ctx, "A", 12, rng, com_fio=False)
            for t in (t1, t2, t3):
                falta |= {g._sem_acentos(w.lower()) for w in re.findall(r"[^\W\d_]+", t)} - voc
        self.assertFalse(falta, f"{len(falta)} palavras em falta, por exemplo {sorted(falta)[:20]}")

    def test_frases_curtas_perguntas_e_continuacoes_nao_levam_bits(self):
        curtas = [f for lst in g.ENCHER.values() for f in lst] + g.RISOS
        for f in curtas:
            self.assertFalse(L.leva_bits(f), f"curta com bits: {f!r}")
            self.assertLess(len(L.normalizar(f).split()), L.MIN_PALAVRAS, f)
        for ctx in contextos_de_ensaio():
            for quem in "AB":
                for t in g.TEMAS + ["geral"]:
                    for regra in (f"{t}.mais", f"{t}.pergunta"):
                        if regra not in g.G.regras:
                            continue
                        for est in estados(ctx, quem, t if t in g.TEMAS else "horta"):
                            for txt, _, _, _ in g.G._enum_ref(regra, est, est.O):
                                txt = g.proclise(txt)
                                final = txt if txt[-1] in ".!?…" else txt + "."
                                self.assertFalse(L.leva_bits(final), f"{regra}: {txt!r}")
                                self.assertEqual(len(L.frases(final)), 1, f"{regra}: {txt!r}")

    def _verifica_frase_com_bits(self, regra, txt):
        self.assertNotIn("?", txt, f"{regra}: {txt!r}")
        self.assertTrue(L.leva_bits(txt + "."), f"{regra}: {txt!r}")
        self.assertEqual(L.frases(txt + "."), [txt + "."], f"{regra}: {txt!r}")

    def test_frases_com_bits_levam_bits_e_sao_uma_so_frase(self):
        # Todas as frases de todas as regras com bits, no estado que dá as frases mais curtas: a pessoa
        # e a segunda pessoa são amigos (sem "a minha"), e o nome já foi dito ("ela" em vez de "a Ana").
        # O género de quem fala e a espécie do animal só mudam terminações, não o número de palavras.
        ctx = g.contexto(1, g.ESTILO_LEGENDAS)
        amigos = [p for p in ctx.pessoas("A") if not p.familia]
        for t in g.TEMAS:
            coisa = g.LISTAS[g.COISA_DO_TEMA[t]][0] if t in g.COISA_DO_TEMA else None
            est = g.Estado(ctx, "A", S=amigos[0], Q=amigos[1], O=coisa, S_dito=True)
            for regra in (f"{t}.abre1", f"{t}.abre2", f"{t}.continua"):
                for txt, _, _, _ in g.G._enum_ref(regra, est, est.O):
                    self._verifica_frase_com_bits(regra, g.proclise(txt))

    def test_frases_com_bits_em_estados_ao_acaso(self):
        # E uma amostra nos outros estados (família, nome por dizer, os dois lados, várias espécies).
        rng = random.Random(2)
        for ctx in contextos_de_ensaio():
            for quem in "AB":
                for t in g.TEMAS:
                    for est in estados(ctx, quem, t):
                        for regra in (f"{t}.abre1", f"{t}.abre2", f"{t}.continua"):
                            for _ in range(40):
                                self._verifica_frase_com_bits(regra, g.proclise(g.G.sortear(regra, est, rng)))

    def test_alternativas_pesam_pelo_tamanho(self):
        # Numa gramática de ensaio: "[a|{s}]" com s de três frases dá "a" uma vez em quatro.
        gr = g.Gramatica({"r": ["[a|{s}]"], "s": ["x", "y", "z"]}, {})
        est = g.Estado(contextos_de_ensaio()[0], "A")
        self.assertEqual(gr.distribuicao("r", est, lambda t: t), {"a": 0.25, "x": 0.25, "y": 0.25, "z": 0.25})
        rng = random.Random(14)
        n = 40_000
        a = sum(gr.sortear("r", est, rng) == "a" for _ in range(n))
        self.assertLess(abs(a / n - 0.25), 5 * math.sqrt(0.25 * 0.75 / n), a / n)

    def test_sorteio_segue_a_distribuicao_exata(self):
        # O sorteio (o que o escritor usa) e a enumeração (o que medir.py usa para a entropia) têm de dar
        # a mesma distribuição. Qui-quadrado numa regra com alternativas de tamanhos diferentes
        # ("[{casa.avaria}|{casa.arranjo}]"), com semente fixa.
        ctx = contextos_de_ensaio()[0]
        est = next(estados(ctx, "A", "casa"))
        regra = "casa.facto"
        dist = g.G.distribuicao(regra, est, L.normalizar)
        rng = random.Random(7)
        n = 200_000
        O0, conta = est.O, collections.Counter()
        for _ in range(n):
            est.O = O0  # o sorteio muda a coisa do bloco; a enumeração parte sempre da mesma
            conta[L.normalizar(g.proclise(g.G.sortear(regra, est, rng)))] += 1
        self.assertLessEqual(set(conta), set(dist))
        chi2 = sum((conta.get(s, 0) - n * p) ** 2 / (n * p) for s, p in dist.items())
        gl = len(dist) - 1
        # 5 desvios-padrão acima da média do qui-quadrado (média gl, variância 2 gl)
        self.assertLess(chi2, gl + 5 * math.sqrt(2 * gl), f"qui-quadrado {chi2:.0f} com {gl} graus de liberdade")
        self.assertAlmostEqual(sum(dist.values()), 1.0, places=9)

    def test_proclise(self):
        self.assertEqual(g.proclise("parece que ela disse-me que a sopa ficou boa"),
                         "parece que ela me disse que a sopa ficou boa")
        self.assertEqual(g.proclise("Também ligou-me a dizer que sim"), "Também me ligou a dizer que sim")
        self.assertEqual(g.proclise("Disse-me que a sopa ficou boa"), "Disse-me que a sopa ficou boa")
        self.assertEqual(g.proclise("Olha, mandou-me uma mensagem"), "Olha, mandou-me uma mensagem")


# ---------------------------------------------------------------------------------------------
# Leitura

class Leitura(unittest.TestCase):
    def test_frases_e_normalizacao(self):
        # Quem lê não conhece abreviaturas (o gerador não as escreve); o corpus de referência sim.
        self.assertEqual(L.frases("O Sr. Silva plantou couves. A Dra. Ana também!", L.ABREVIATURAS),
                         ["O Sr. Silva plantou couves.", "A Dra. Ana também!"])
        self.assertEqual(L.frases("O Sr. Silva plantou couves."), ["O Sr.", "Silva plantou couves."])
        self.assertEqual(L.frases("Fiz um bolo... Ficou ótimo?! Sim"), ["Fiz um bolo...", "Ficou ótimo?!", "Sim"])
        self.assertEqual(L.normalizar("  Já FIZ o pão-de-ló, à MÃE!! "), "ja fiz o pao de lo a mae")
        self.assertTrue(L.leva_bits("Fiz um bolo"))
        self.assertFalse(L.leva_bits("Fiz um bolo?"))
        self.assertFalse(L.leva_bits("Fiz um bolo?!"))
        self.assertTrue(L.leva_bits("Fiz um bolo!"))
        self.assertFalse(L.leva_bits("E fiz um bolo."))
        self.assertFalse(L.leva_bits("Mas fiz um bolo."))
        self.assertTrue(L.leva_bits("Mais fiz um bolo."))
        self.assertFalse(L.leva_bits("Que giro!"))

    def test_sem_acentos_uma_palavra_nao_passa_por_abreviatura(self):
        # Defeito encontrado pela ida e volta: sem acentos, "pé." fica "pe.", que estava na lista de
        # abreviaturas ("Pe." de padre), e quem lê juntava duas frases numa.
        for linha in ("O Rafael anda com problemas no pe. O fisioterapeuta disse-me que esta tudo bem.",
                      "A avo partiu o pe. Ela esta bem."):
            self.assertEqual(len(L.frases(linha)), 2, linha)

    def test_prefixos_das_apps(self):
        casos = {
            "24/12/26, 15:04 - Ana Rita: Fiz um bolo.": ("Ana Rita", "Fiz um bolo."),
            "[24/12/26, 15:04:33] Ana: Fiz um bolo.": ("Ana", "Fiz um bolo."),
            "12/24/26, 3:04 PM - Ana: Fiz um bolo.": ("Ana", "Fiz um bolo."),
            "24.12.2026, 15:04 - Ana: Fiz um bolo.": ("Ana", "Fiz um bolo."),
            "Fiz um bolo: ficou ótimo.": (None, "Fiz um bolo: ficou ótimo."),
        }
        for linha, esperado in casos.items():
            self.assertEqual(L.linhas(linha), [esperado], linha)
        self.assertEqual(L.linhas("Ana, [24.12.26 15:04]\nFiz um bolo.\nFicou ótimo."),
                         [("Ana", "Fiz um bolo."), ("Ana", "Ficou ótimo.")])

    def test_degraus_iguais_aos_de_contas(self):
        for n in range(1, 5000):
            self.assertEqual(L.degrau(n), contas.degrau(n, L.INICIO_DEGRAUS), n)
        self.assertEqual(L.degraus_ate(100), [16, 18, 20, 22, 24, 26, 28, 30, 32, 36, 40, 44, 48, 52, 56, 60, 64,
                                              72, 80, 88, 96])

    def test_ida_e_volta(self):
        rng = random.Random(3)
        for k in (4, 6, 8):
            for tam in (22, 30, 56):
                for s in range(2):
                    ctx = g.contexto(100 * k + s)  # estilo próprio do par (maiúsculas, pontuação, emojis...)
                    corpo = rng.randbytes(tam - L.ETIQUETA)
                    texto = escrever(corpo, k, rng, ctx)
                    self.assertEqual(L.ler(texto, CHAVE, CHAVE_ETIQUETA, k), corpo, f"k={k} {tam} B\n{texto}")

    def test_ida_e_volta_em_todos_os_estilos(self):
        rng = random.Random(4)
        ctx = g.contexto(5)
        for ponto in ("completo", "leve", "linhas"):
            for maiusculas in (True, False):
                for acentos in (True, False):
                    est = g.Estilo(maiusculas=maiusculas, ponto=ponto, riso="Ahah", emoji=0.3, acentos=acentos,
                                   enchimento=0.25)
                    corpo = rng.randbytes(22 - L.ETIQUETA)
                    texto = escrever(corpo, 6, rng, ctx, estilo=est)
                    self.assertEqual(L.ler(texto, CHAVE, CHAVE_ETIQUETA, 6), corpo, texto)
                    # e também depois de quem recebe mudar maiúsculas e tirar acentos
                    self.assertEqual(L.ler(g._sem_acentos(texto).upper(), CHAVE, CHAVE_ETIQUETA, 6), corpo)

    def test_ida_e_volta_sem_fio(self):
        rng = random.Random(5)
        ctx = g.contexto(6)
        corpo = rng.randbytes(30 - L.ETIQUETA)
        texto = escrever(corpo, 6, rng, ctx, com_fio=False)
        self.assertEqual(L.ler(texto, CHAVE, CHAVE_ETIQUETA, 6), corpo)

    def test_frases_sem_bits_pelo_meio_nao_estragam(self):
        rng = random.Random(6)
        ctx = g.contexto(7, g.ESTILO_LEGENDAS)
        corpo = rng.randbytes(22 - L.ETIQUETA)
        texto = escrever(corpo, 6, rng, ctx)
        extra = ["Que giro!", "Ahah", "Já viste isto?", "E a receita é da minha avó.", "Mas enfim, é a vida.",
                 "Como estão os teus pais e a tua irmã?", "😂"]
        ls = texto.split("\n")
        out = []
        for i, l in enumerate(ls):
            out.append(l)
            out.append(extra[i % len(extra)])
        self.assertEqual(L.ler("\n".join(out), CHAVE, CHAVE_ETIQUETA, 6), corpo)
        # e dentro da mesma linha, entre duas frases
        meio = [l.replace(". ", ". E ainda bem. Que giro! ", 1) for l in ls]
        self.assertEqual(L.ler("\n".join(meio), CHAVE, CHAVE_ETIQUETA, 6), corpo)

    def test_janela_no_meio_de_outras_mensagens(self):
        rng = random.Random(8)
        ctx = g.contexto(8)
        corpo = rng.randbytes(30 - L.ETIQUETA)
        texto = escrever(corpo, 6, rng, ctx, quem="B")
        antes = mensagem(ctx, "A", 9, rng)
        depois = mensagem(ctx, "A", 9, rng, recebida=texto)
        self.assertEqual(L.ler(antes + "\n" + texto + "\n" + depois, CHAVE, CHAVE_ETIQUETA, 6), corpo)

    def test_respostas_do_outro_pelo_meio_com_os_nomes_da_copia(self):
        # Uma cópia do WhatsApp com as linhas das duas pessoas misturadas: lê-se pela sequência de cada uma.
        rng = random.Random(9)
        ctx = g.contexto(9)
        corpo = rng.randbytes(30 - L.ETIQUETA)
        texto = escrever(corpo, 6, rng, ctx, estilo=g.Estilo(ponto="linhas"))
        outro = mensagem(ctx, "B", 12, rng, estilo=g.Estilo(ponto="linhas")).split("\n")
        out = []
        for i, l in enumerate(texto.split("\n")):
            out.append(f"24/12/26, 15:{i:02d} - Ana: {l}")
            if i < len(outro):
                out.append(f"24/12/26, 15:{i:02d} - Rui: {outro[i]}")
        copia = "\n".join(out)
        self.assertIsNone(L.ler("\n".join(l.split(": ", 1)[1] for l in out), CHAVE, CHAVE_ETIQUETA, 6),
                          "sem os nomes, as linhas do outro estragam a mensagem (o teste não testaria nada)")
        self.assertEqual(L.ler(copia, CHAVE, CHAVE_ETIQUETA, 6), corpo)

    def test_chave_errada_e_frase_mudada_dao_nada(self):
        rng = random.Random(10)
        ctx = g.contexto(10, g.ESTILO_LEGENDAS)
        corpo = rng.randbytes(22 - L.ETIQUETA)
        texto = escrever(corpo, 6, rng, ctx)
        self.assertEqual(L.ler(texto, CHAVE, CHAVE_ETIQUETA, 6), corpo)
        self.assertIsNone(L.ler(texto, b"x" * 32, CHAVE_ETIQUETA, 6))
        self.assertIsNone(L.ler(texto, CHAVE, b"x" * 32, 6))
        self.assertIsNone(L.ler(texto, CHAVE, CHAVE_ETIQUETA, 5))
        # trocar uma palavra numa frase com bits muda os bits dessa frase
        frases_com_bits = [f for l in texto.split("\n") for f in L.frases(l) if L.leva_bits(f)]
        alvo = frases_com_bits[len(frases_com_bits) // 2]
        palavras_ = alvo.split(" ")
        i = next(j for j, w in enumerate(palavras_) if w.isalpha() and len(w) > 3)
        mudada = " ".join(palavras_[:i] + ["imenso"] + palavras_[i + 1:])
        self.assertNotEqual(L.normalizar(mudada), L.normalizar(alvo))
        self.assertIsNone(L.ler(texto.replace(alvo, mudada, 1), CHAVE, CHAVE_ETIQUETA, 6))

    def test_escritor_falha_com_semfrase_quando_o_gerador_nao_chega(self):
        rng = random.Random(11)
        poucas = ["Fiz um bolo", "Plantei umas couves", "Arranjei o forno"]
        esc = L.Escritor(rng.randbytes(8), CHAVE, 12, rng, max_tentativas=500)
        with self.assertRaises(L.SemFrase):
            for _ in range(len(esc.valores)):
                esc(lambda: (rng.choice(poucas), None))

    def test_escritor_nao_repete_frases_na_mesma_mensagem(self):
        # Com um gerador pequeno (120 frases, uns 30 por cada valor de 2 bits) e 64 frases a escolher
        # (uns 16 por valor), sem esta regra uma repetição é praticamente certa.
        rng = random.Random(13)
        pool = [f"Plantei {n} couves no quintal" for n in ("umas", "imensas", "poucas", "lindas", "novas", "velhas",
                                                           "duras", "tenras", "roxas", "grandes", "pequenas", "bonitas")]
        pool = [f"{a} {b}" for a in pool for b in ("ao sol", "com calma", "sem pressa", "com cuidado",
                                                    "com a avó", "outra vez", "finalmente", "à pressa", "com jeito",
                                                    "sozinha")]
        esc = L.Escritor(rng.randbytes(16), CHAVE, 2, rng, max_tentativas=10_000)
        escolhidas = [esc(lambda: (rng.choice(pool), None))[0] for _ in range(len(esc.valores))]
        self.assertEqual(len(escolhidas), 64)
        self.assertEqual(len(set(escolhidas)), len(escolhidas), escolhidas)

    def test_escritor_recusa_frase_sem_bits_num_lugar_com_bits(self):
        rng = random.Random(12)
        esc = L.Escritor(rng.randbytes(8), CHAVE, 4, rng, max_tentativas=500)
        with self.assertRaises(ValueError):
            esc(lambda: ("Já fizeste o bolo?", None))
        with self.assertRaises(ValueError):
            esc(lambda: ("E fiz um bolo", None))


if __name__ == "__main__":
    unittest.main(verbosity=1)
