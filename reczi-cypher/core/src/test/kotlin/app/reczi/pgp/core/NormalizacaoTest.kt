package app.reczi.pgp.core

import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A normalização do Unicode com texto de fora. Encontrado a 23-12-2026, ao reler a leitura dos
 * emails da 1.10: a Poem e a Prose tiram os acentos com a NFD do texto inteiro recebido, e a NFD do
 * Java põe as marcas combinantes por ordem com uma ordenação por inserção. Com marcas alternadas
 * (U+0301 U+0316 …), o tempo quadruplica quando o texto duplica: medido antes da correção, o
 * Disguise.reveal levava 0,76 s com 10 000 pares e 3,0 s com 20 000. Na 1.12 voltou pela conversa (a
 * Cavaqueira normalizava com a NFKD direta): o Disguise.reveal do texto daqui levava 195 s. Corrigido
 * na 1.13.
 */
class NormalizacaoTest {
    private fun <T> emMenosDe(ms: Long, bloco: () -> T): T {
        var r: Result<T>? = null
        val t = Thread { r = runCatching(bloco) }.apply { isDaemon = true; start() }
        t.join(ms)
        assertFalse(t.isAlive, "Demorou mais de $ms ms")
        return r!!.getOrThrow()
    }

    /**
     * Um texto do tamanho máximo que a app aceita (MainActivity.MAX_INPUT_TEXT, 1 MiB de carateres),
     * só com marcas alternadas, lê-se depressa: o poema, a prosa e o Disguise.reveal, que a app chama
     * com o texto que se cola ou partilha. O U+FF9E com o U+0301 também, porque o U+FF9E passa a
     * marca na NFKC.
     */
    @Test
    fun lerUmTextoComMarcasAlternadasNaoPrendeAApp() {
        val n = 1 shl 20
        val pares = n / 4 - 1
        val texto = "a" + "\u0301\u0316".repeat(pares) + " b" + "\uff9e\u0301".repeat(pares)
        check(texto.length <= n)
        emMenosDe(3_000) { Poem.read(texto) }
        emMenosDe(3_000) { Prose.words(texto) }
        emMenosDe(3_000) { Disguise.reveal(texto) }
        // 1.13: o aviso de texto que fala de assinaturas também passa pela normalização.
        emMenosDe(3_000) { Pgp.imitaEstado(texto) }
    }

    /**
     * A Normalizacao só conta as marcas e os modificadores. Confere-se, nos dados do Unicode do Java,
     * que nenhum outro carater começa a sua decomposição (NFKD) por um carater não inicial: se um dia
     * houver, este teste falha e a contagem tem de mudar.
     */
    @Test
    fun aNormalizacaoSoTemDeContarMarcasEModificadores() {
        // Não inicial (classe de combinação canónica diferente de 0): a NFD troca-o de lugar com uma
        // marca. O U+0345 (classe 240, a mais alta) passa para depois dele se a classe dele for de 1 a
        // 239; o U+0301 (classe 230) passa para antes dele se a classe dele for maior do que 230.
        fun naoInicial(c: Int): Boolean {
            val x = Character.toString(c)
            return listOf("a\u0345$x", "a$x\u0301").any { Normalizer.normalize(it, Normalizer.Form.NFD) != it }
        }
        fun primeiroDaNfkd(c: Int) = Normalizer.normalize(Character.toString(c), Normalizer.Form.NFKD).codePointAt(0)
        // Controlos do próprio teste: marcas que são não iniciais, e um CGJ e uma letra que não são.
        assertTrue(naoInicial(0x0301) && naoInicial(0x0345) && naoInicial(0x3099))
        assertFalse(naoInicial('a'.code) || naoInicial(0x034F) || naoInicial(0x3164))
        val fora = mutableListOf<String>()
        var conferidos = 0
        for (c in 0..Character.MAX_CODE_POINT) {
            if (!Character.isDefined(c) || Normalizacao.podeNaoSerInicial(c)) continue
            conferidos++
            if (naoInicial(primeiroDaNfkd(c))) fora += "U+%04X".format(c)
        }
        assertTrue(fora.isEmpty(), "Começam por um não inicial: $fora")
        assertTrue(conferidos > 250_000, "Só $conferidos")
        // Os dois modificadores que obrigam a contar Lm e Sk começam mesmo por um não inicial.
        for (c in listOf(0xFF9E, 0xFF9F)) assertTrue(naoInicial(primeiroDaNfkd(c)), "U+%04X".format(c))
    }

    /**
     * A correção não muda o que se lê. Num texto sem CGJ e sem mais de 30 marcas ou modificadores
     * seguidos, a normalização é a mesma do Java; com sequências mais compridas, as palavras que a
     * prosa lê (o poema usa a mesma regra) também são as mesmas.
     */
    @Test
    fun aCorrecaoNaoMudaOQueSeLe() {
        val curtos = listOf("Ação", "e\u0301", "\uff43\uff45\uff52\uff54\uff20\uff43\uff45\uff52\uff54", "a" + "\u0316\u0301".repeat(15),
            "\uff9e\u0301".repeat(15), "\u01c4 \ufb01 \u2460")
        for (t in curtos) for (f in Normalizer.Form.values()) assertEquals(Normalizer.normalize(t, f), Normalizacao.segura(t, f), "$t $f")
        fun palavrasComONormalizerDoJava(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        val compridos = listOf(
            "O mar" + "\u0301\u0316".repeat(100) + "azul canta" + "\uff9e\u0301".repeat(40) + " sob a lua",
            "ca" + "\u0327\u0301".repeat(50) + "o " + "\u0dd9\u0dcf".repeat(40) + " fim",
        )
        for (t in compridos) assertEquals(palavrasComONormalizerDoJava(t), Prose.words(t), t)
    }
}
