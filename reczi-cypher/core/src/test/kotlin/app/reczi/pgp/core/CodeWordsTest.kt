package app.reczi.pgp.core

import java.security.SecureRandom
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.7: a frase do código secreto sorteada pela app ([CodeWords]) e o QR que a passa ao outro
 * telemóvel ([Qr.ofCode]). Ver `IDEIAS.md`, "Frase do código gerada pela app".
 */
class CodeWordsTest {
    private val words = CodeWords.WORDS

    /** 1024 palavras diferentes, de 4 a 8 letras sem acentos, cada uma reconhecível pelas 4 primeiras. */
    @Test
    fun theListIsWellFormed() {
        assertEquals(1024, words.size)
        assertEquals(1024, words.toSet().size)
        assertTrue(words.all { Regex("[a-z]{4,8}").matches(it) }, words.filterNot { Regex("[a-z]{4,8}").matches(it) }.toString())
        val prefixes = words.groupBy { it.take(4) }.filterValues { it.size > 1 }
        assertTrue(prefixes.isEmpty(), "as 4 primeiras letras repetem-se: $prefixes")
        assertEquals(words.sorted(), words, "por ordem alfabética, para se rever à mão")
        assertEquals(70, CodeWords.BITS)
        assertEquals(1 shl (CodeWords.BITS / CodeWords.COUNT), words.size)
    }

    /**
     * Nenhuma palavra de duplo sentido (a regra de [Books], mais as que ficaram de fora ao fazer a
     * lista), nenhuma que o corretor do telemóvel mude, e nenhum par que só muda na última letra
     * (bela/belo), que se confunde dito ao telefone.
     */
    @Test
    fun noRiskyWords() {
        val banned = setOf(
            "erva", "dose", "carga", "entrega", "fronteira", "encomenda", "chocolate", "neve", "cavalo", "bomba", "droga",
            "haxixe", "arma", "pistola", "explosivo",
            // ao fazer a lista
            "branco", "cristal", "pedra", "neva", "fumo", "macaco", "negro", "pardos", "judiaria", "maldito", "traidor", "louco", "cegos",
            "igreja", "faca", "tiro", "punhal", "sabre", "paga", "vende", "compra", "troca", "rouba", "mata",
        )
        assertEquals(emptySet(), words.toSet() intersect banned)
        // Têm um gémeo acentuado que o corretor põe no lugar delas, ou só se escrevem bem com acento.
        val autocorrect = setOf("bebe", "acorda", "noticia", "duvida", "domino", "esta", "pela", "para")
        assertEquals(emptySet(), words.toSet() intersect autocorrect)
        val set = words.toSet()
        val pairs = words.filter { w -> w.last() in "aoe" }.flatMap { w -> "aoe".filter { it != w.last() }.map { w.dropLast(1) + it } }
            .filter { it in set }.map { it.dropLast(1) }.toSet()
        assertTrue(pairs.isEmpty(), "pares que só mudam na última letra: $pairs")
    }

    @Test
    fun generatedPhrasesHaveSevenWordsFromTheList() {
        repeat(200) {
            val code = CodeWords.generate()
            val parts = String(code).split(' ')
            assertEquals(CodeWords.COUNT, parts.size)
            assertTrue(parts.all { it in words })
            assertTrue(CodeWords.isGenerated(code))
            assertTrue(code.size >= Disguise.MIN_CODE)
        }
    }

    /** O sorteio usa o número que o gerador dá, sem mais nada: com um gerador fixo sai sempre o mesmo. */
    @Test
    fun theDrawIsTheRandomNumberAndNothingElse() {
        val fixed = object : SecureRandom() {
            var next = 0
            override fun nextInt(bound: Int): Int = (next++ * 300 + 7) % bound
        }
        val expected = (0 until 7).joinToString(" ") { words[(it * 300 + 7) % 1024] }
        assertEquals(expected, String(CodeWords.generate(fixed)))
    }

    /**
     * Todas as palavras saem com a mesma frequência (qui-quadrado com 1023 graus de liberdade: a
     * média é 1023 e o desvio padrão 45; o limite fica a mais de 6 desvios).
     */
    @Test
    fun everyWordIsEquallyLikely() {
        val counts = IntArray(1024)
        val index = words.withIndex().associate { (i, w) -> w to i }
        repeat(1024 * 100 / CodeWords.COUNT + 1) { String(CodeWords.generate()).split(' ').forEach { counts[index.getValue(it)]++ } }
        val n = counts.sum().toDouble()
        val e = n / 1024
        val chi = counts.sumOf { (it - e) * (it - e) / e }
        assertTrue(chi < 1300, "qui-quadrado $chi")
        assertTrue(counts.all { it > 0 })
    }

    /** O aviso de frase fraca apanha o que um ataque tenta primeiro, e cala-se perante uma frase sorteada. */
    @Test
    fun weakPhrasesAreFlagged() {
        fun w(s: String) = CodeWords.weakness(s.toCharArray())
        // A do ataque de dicionário da 1.6 (Ataques16Test): cai à 6.ª tentativa.
        val benfica = w("benfica1904")
        assertTrue(benfica.contains("tem menos de 16 caracteres"), benfica.toString())
        assertTrue(benfica.contains("tem um ano (1904)"), benfica.toString())
        assertTrue(benfica.contains("tem o nome de um clube"), benfica.toString())
        assertTrue(w("slb 1904 campeão sempre").contains("tem o nome de um clube"))
        assertTrue(w("12345678901234567890").contains("só tem algarismos"))
        assertTrue(w("aaaaaaaaaaaaaaaaaaaa").any { it.startsWith("repete-se") })
        assertTrue(w("abcd efgh ijkl mnop").any { it.startsWith("repete-se") })
        assertTrue(w("a minha password secreta").contains("tem uma palavra-passe muito usada"))
        assertTrue(w("minha frase secreta").contains("tem menos de 4 palavras"))
        assertTrue(w("Lisboa em 2024 foi fixe").contains("tem um ano (2024)"))
        // Sem razão à vista (o que não prova que sejam fortes).
        assertEquals(emptyList(), w("o gato comeu a sardinha"))
        assertEquals(emptyList(), w("vou ao porto de comboio amanhã"))
        repeat(50) { assertEquals(emptyList(), CodeWords.weakness(CodeWords.generate())) }
    }

    /** O QR leva a frase de um telemóvel para o outro, e só a frase: tudo o resto é recusado. */
    @Test
    fun theQrCarriesThePhrase() {
        val code = CodeWords.generate()
        val qr = Qr.ofCode(code)
        assertTrue(qr.modules.isNotEmpty())
        assertTrue(!qr.text.contains(String(code).split(' ').first()), "num leitor de QR qualquer não se lê a frase")
        assertContentEquals(code, Qr.readCode(qr.text))
        // Uma frase escrita à mão, desde que seja do mesmo tipo (minúsculas sem acentos), também passa.
        assertContentEquals("o gato comeu a sardinha".toCharArray(), Qr.readCode(Qr.ofCode("o gato comeu a sardinha".toCharArray()).text))
    }

    @Test
    fun otherQrsAreNotACode() {
        val ring = Pgp.generate("Ana", "ana@exemplo.pt", "cavalo bateria agrafo correto".toCharArray())
        // O QR de uma chave não é um código, e o de um código não é uma chave.
        assertNull(Qr.readCode(Qr.ofKey(Pgp.certificateOf(ring)).single().text))
        val e = assertFailsWith<PgpError> { Qr.Assembler().add(Qr.ofCode(CodeWords.generate()).text) }
        assertTrue(e.message!!.contains("código secreto"), e.message)
        // Um QR da app com a marca do código mas com uma frase fora do tipo, ou partido.
        fun forged(s: String) = Disguise.hide(byteArrayOf(2) + s.toByteArray(Charsets.UTF_8))
        for (bad in listOf(
            "Com Maiúsculas e mais", "acentuação não passa aqui", "duas  palavras com dois espaços", " começa com espaço e mais",
            "acaba com espaço e mais ", "tres palavras so", "linha\nnova no meio daqui", "curto", "a".repeat(161),
            (1..17).joinToString(" ") { "palavra" },
        )) assertNull(Qr.readCode(forged(bad)), bad)
        assertNotNull(Qr.readCode(forged("quatro palavras chegam aqui")))
        // A mesma frase sem a marca do código (ou com a das partes de uma chave) não passa.
        for (mark in listOf<Byte>(0, 1, 3, 'q'.code.toByte())) {
            assertNull(Qr.readCode(Disguise.hide(byteArrayOf(mark) + "quatro palavras chegam aqui".toByteArray(Charsets.UTF_8))), "marca $mark")
        }
        val good = Qr.ofCode(CodeWords.generate()).text
        val i = good.length / 2
        assertNull(Qr.readCode(good.substring(0, i) + (if (good[i] == 'A') 'B' else 'A') + good.substring(i + 1)))
        assertNull(Qr.readCode("texto qualquer"))
        // Disfarce sem nada dentro: recusado sem rebentar, aqui e ao ler chaves.
        assertNull(Qr.readCode(Disguise.hide(ByteArray(0))))
        assertFailsWith<PgpError> { Qr.Assembler().add(Disguise.hide(ByteArray(0))) }
    }
}
