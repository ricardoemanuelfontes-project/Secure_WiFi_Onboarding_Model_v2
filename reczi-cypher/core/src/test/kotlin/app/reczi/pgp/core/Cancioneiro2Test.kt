package app.reczi.pgp.core

import java.security.MessageDigest
import java.text.Normalizer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.14: o poema v6 ([Cancioneiro2]). O léxico, os moldes e a tabela de pares são o formato: os SHA-256
 * daqui fixam-nos, e os poemas que o protótipo em Python escreveu (pesquisa/poema_contexto/exportar_v6.py)
 * têm de se ler byte a byte. Se falharem, o formato mudou e os poemas já enviados deixam de abrir: não se
 * "corrige" o teste, desfaz-se a mudança.
 */
class Cancioneiro2Test {
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    @Test
    fun theTablesAreThePrototypesAndNeverChange() {
        assertEquals(RESUMO_SHA, sha(Cancioneiro2.resumo().toByteArray(Charsets.UTF_8)), "listas, formas, tempos, literais e determinantes")
        val pares = assertNotNull(Cancioneiro2::class.java.getResourceAsStream(Cancioneiro2.RECURSO)).use { it.readBytes() }
        assertEquals(PARES_SHA, sha(pares), "tabela de pares")
        assertEquals(700, Cancioneiro2.N.palavras.size)
        assertEquals(277, Cancioneiro2.A.palavras.size)
        assertEquals(87, Cancioneiro2.VI.palavras.size)
        assertEquals(193, Cancioneiro2.VT.palavras.size)
        assertEquals(16, Cancioneiro2.RIMAS.size)
        assertEquals(325, Cancioneiro2.MOLDES.size)
        assertEquals(1304, Cancioneiro2.contextos())
        // O corte em poemas (o isco) e o desafio da desgarrada são os da 1.8: servem se os títulos e as classes forem os mesmos.
        assertEquals(CancioneiroLexico.TEMAS, CancioneiroLexico2.TEMAS)
        assertEquals(Cancioneiro.RIMAS.keys.toList(), Cancioneiro2.RIMAS.keys.toList())
    }

    /** Os códigos de um contexto da tabela e o de um contexto qualquer são códigos de prefixo completos. */
    @Test
    fun everyContextCodeIsACompletePrefixCode() {
        for (ctx in listOf("^", "de", "D:o:s", "L:N:0", "nenhum contexto")) for (l in listOf(Cancioneiro2.N, Cancioneiro2.A, Cancioneiro2.VI, Cancioneiro2.VT) + Cancioneiro2.RIMAS.values) {
            val c = Cancioneiro2.codigo(l, ctx)
            val kraft = c.comp.sumOf { Math.pow(2.0, -it.toDouble()) }
            assertEquals(1.0, kraft, 1e-9, "${l.nome} depois de $ctx")
            assertEquals(c.comp.size, c.comp.indices.map { c.comp[it] to c.valor[it] }.toSet().size, "${l.nome} depois de $ctx")
        }
    }

    /** As palavras que não levam dados nunca são forma de uma palavra das listas, e cada forma é de uma só palavra. */
    @Test
    fun noDecorationWordIsADataWordAndEveryFormHasOneOwner() {
        val dono = HashMap<String, String>()
        for (l in listOf(Cancioneiro2.N, Cancioneiro2.A, Cancioneiro2.VI, Cancioneiro2.VT) + Cancioneiro2.RIMAS.values) {
            for ((i, p) in l.palavras.withIndex()) for (f in p.formas) {
                val quem = "${l.nome}:$i"
                val antes = dono.putIfAbsent(Prose.fold(f), quem)
                assertTrue(antes == null || antes == quem, "${Prose.fold(f)} é de $antes e de $quem")
            }
        }
        val lit = Cancioneiro2.literais()
        assertEquals(508, lit.size)
        for (w in lit) assertTrue(Prose.fold(w) !in dono, "'$w' não leva dados mas é forma de ${dono[Prose.fold(w)]}")
    }

    /** Os poemas que o protótipo escreveu (10, dois deles em desgarrada) leem-se nos mesmos bytes. */
    @Test
    fun readsThePrototypesPoems() {
        val txt = assertNotNull(Cancioneiro2Test::class.java.getResourceAsStream("/app/reczi/pgp/core/cancioneiro2-vetores.txt")).use { String(it.readBytes(), Charsets.UTF_8) }
        val blocos = txt.split("### ").filter { it.isNotBlank() }
        assertEquals(10, blocos.size)
        for (b in blocos) {
            val hex = b.substringBefore('\n')
            val dados = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val poema = b.substringAfter('\n').trimEnd('\n')
            assertContentEquals(dados, Cancioneiro2.read(poema).copyOf(dados.size), hex.take(16))
            assertNull(Disguise.unseal(poema, emptyList()), "bytes ao acaso não abrem")
        }
    }

    /** Ida e volta: o que se escreve lê-se, seja qual for o tamanho e o desafio. */
    @Test
    fun everythingWrittenReadsBack() {
        val rnd = Random(14)
        val temas = Cancioneiro2.TEMAS.keys.sorted()
        val classes = Cancioneiro2.RIMAS.keys.sorted()
        repeat(120) { n ->
            val data = ByteArray(1 + rnd.nextInt(if (n < 100) 400 else 1500)).also { rnd.nextBytes(it) }
            val desafio = if (n % 4 == 3) Cancioneiro.Desafio(temas[n % temas.size], classes.getOrNull(n % (classes.size + 1))) else null
            val poema = Cancioneiro2.write(data, desafio, Random(n))
            val back = Cancioneiro2.read(poema)
            assertTrue(back.size >= data.size, "poema $n: ${back.size} < ${data.size}")
            assertContentEquals(data, back.copyOf(data.size), "poema $n")
        }
    }

    /** Maiúsculas, acentos, pontuação, o título e as linhas de Windows não contam; as linhas sim (cada uma é um verso). */
    @Test
    fun caseAccentsPunctuationAndTitleDontMatter() {
        val rnd = Random(9)
        val data = ByteArray(300).also { rnd.nextBytes(it) }
        val poema = Cancioneiro2.write(data, random = rnd)
        val versions = mapOf(
            "maiúsculas" to poema.uppercase(),
            "NFD" to Normalizer.normalize(poema, Normalizer.Form.NFD),
            "sem pontuação" to poema.replace(Regex("[,.;:!?…—()\\-]"), " "),
            "sem acentos" to Prose.fold(poema),
            "sem título" to poema.substringAfter("\n\n"),
            "linhas de Windows" to poema.replace("\n", "\r\n"),
            "sem linhas em branco e com espaços" to poema.lines().filter { it.isNotBlank() }.joinToString("\n") { "  $it " },
        )
        for ((name, t) in versions) assertContentEquals(data, Cancioneiro2.read(t).copyOf(data.size), name)
    }

    /** No disfarce: o menu "Poema" escreve a v6, que abre com e sem código, com o isco e na resposta; o poema da 1.8 continua a abrir. */
    @Test
    fun theDisguiseWritesV6AndStillOpensV5() {
        for (s in listOf(null, secret)) {
            val v6 = Disguise.hide(fake, Disguise.Style.Cancioneiro2, s)
            val o6 = assertNotNull(Disguise.unseal(v6, listOfNotNull(s)), "v6 ${s != null}")
            assertContentEquals(fake, o6.pgp)
            assertEquals(if (s == null) -1 else 0, o6.secret)
            val v5 = Disguise.hide(fake, Disguise.Style.Cancioneiro, s)
            assertContentEquals(fake, assertNotNull(Disguise.unseal(v5, listOfNotNull(s)), "v5 ${s != null}").pgp)
            // A resposta em desgarrada: o desafio que vem do poema v6 serve para escrever outro.
            val resposta = Disguise.hide(fake, Disguise.Style.Cancioneiro2, s, o6.answering)
            assertTrue(resposta.lines()[2] in Cancioneiro.DESAFIO, resposta.lines()[2])
            assertContentEquals(fake, assertNotNull(Disguise.unseal(resposta, listOfNotNull(s))).pgp)
        }
        val isco = fake.copyOf().also { it[it.size - 1] = 7 }
        val dois = Disguise.hideWithDecoy(fake, isco, Disguise.Style.Cancioneiro2, secret)
        assertContentEquals(fake, assertNotNull(Disguise.unseal(dois, listOf(secret))).pgp)
        assertContentEquals(isco, assertNotNull(Disguise.unseal(dois, emptyList())).pgp)
    }

    /** O que sai parece um poema, sem palavras de duplo sentido (as da 1.8) nem nas listas nem nos moldes. */
    @Test
    fun itLooksLikeAPoem() {
        val rnd = Random(22)
        val vistas = HashSet<String>()
        repeat(40) { n ->
            val poema = Cancioneiro2.write(rnd.nextBytes(250), random = Random(n))
            val linhas = poema.lines()
            assertTrue(linhas[0].isNotBlank() && linhas[1].isEmpty(), "título e linha em branco")
            for (l in linhas.drop(2)) {
                if (l.isEmpty()) continue
                assertTrue(l[0].isUpperCase() || l[0] == '(', "maiúscula: $l")
                assertTrue("  " !in l && " ," !in l && " ." !in l && !l.startsWith(" ") && !l.endsWith(" "), "espaços: '$l'")
                assertTrue(l.length in 6..90, "tamanho: $l")
            }
            assertTrue("\n\n\n" !in poema)
            assertTrue(linhas.last().last() in ".!?…", "o último verso fecha: ${linhas.last()}")
            vistas += Prose.words(poema)
        }
        val proibidas = CancioneiroTest.BANNED.filter { Prose.fold(it) in vistas }
        assertTrue(proibidas.isEmpty(), "palavras de duplo sentido: $proibidas")
        val todas = (listOf(Cancioneiro2.N, Cancioneiro2.A, Cancioneiro2.VI, Cancioneiro2.VT) + Cancioneiro2.RIMAS.values)
            .flatMap { l -> l.palavras.flatMap { p -> p.formas.map(Prose::fold) } }.toSet() + Cancioneiro2.literais()
        val nasListas = CancioneiroTest.BANNED.filter { Prose.fold(it) in todas }
        assertTrue(nasListas.isEmpty(), "nas listas e nos moldes: $nasListas")
    }

    /**
     * Textos hostis nunca rebentam o leitor nem o demoram: o pior é um texto que passa por todos os
     * contextos (cada código calcula-se uma vez; no máximo um por par da tabela).
     */
    @Test
    fun hostileTextsNeverBreakTheReader() {
        val rnd = Random(67)
        val listas = listOf(Cancioneiro2.N, Cancioneiro2.A, Cancioneiro2.VI, Cancioneiro2.VT) + Cancioneiro2.RIMAS.values
        val primeiras = listas.map { it.palavras[0].formas[0] }
        val contextos = Cancioneiro2.literais().toList() + listas.flatMap { l -> l.palavras.map { it.formas[0] } }
        val todos = contextos.joinToString(" ") { c -> primeiras.joinToString(" ") { "$c $it" } }
        val texts = listOf(
            "", " ", "\n\n\n", "o mar canta\n".repeat(100_000), "é".repeat(50_000), "\u0000￿\uD800", todos,
            (1..2000).map { (rnd.nextInt(0x2FFFF)).let { c -> if (c in 0xD800..0xDFFF) 'x'.code else c } }.joinToString("") { String(Character.toChars(it)) },
            Cancioneiro2.write(rnd.nextBytes(100), random = rnd).reversed(),
        )
        for (t in texts) {
            val start = System.nanoTime()
            Cancioneiro2.read(t)
            assertNull(Disguise.unseal(t, listOf(secret)), t.take(30))
            val ms = (System.nanoTime() - start) / 1_000_000
            println("${t.length} caracteres: $ms ms")
            assertTrue(ms < 15_000, "${t.take(20)}: $ms ms")
        }
    }

    /** Escrever uma mensagem comprida não demora (no telemóvel, umas 4 vezes isto). */
    @Test
    fun writingIsFastEnough() {
        val data = Random(4).nextBytes(2_000)
        Cancioneiro2.write(data, random = Random(1)) // aquecer
        val start = System.nanoTime()
        val poema = Cancioneiro2.write(data, random = Random(2))
        val ms = (System.nanoTime() - start) / 1_000_000
        println("2000 bytes: ${poema.lines().count { it.isNotBlank() } - 1} versos em $ms ms")
        assertTrue(ms < 4_000, "$ms ms")
        val t0 = System.nanoTime()
        Cancioneiro2.read(poema)
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 1_000)
    }

    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())

    /** A mesma mensagem "PGP" sintética do MolduraTest. */
    private val fake: ByteArray = run {
        val head = byteArrayOf(0xC1.toByte(), 0x5E, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0x12, 1, 7, 0x40)
        val pk = ByteArray(32) { it.toByte() } + byteArrayOf(0x30) + ByteArray(48) { (it + 100).toByte() }
        val body = ByteArray(150) { (it * 11 + 1).toByte() }
        head + pk + head + pk + byteArrayOf(0xD2.toByte(), 151.toByte(), 1) + body
    }

    private companion object {
        /** SHA-256 do resumo que o exportar_v6.py escreve (listas, formas, tempos, literais e classes dos determinantes). */
        const val RESUMO_SHA = "fd156404942ae30b3f44054c50a481b1c8e1337452dbb29473d28e71771aff6b"
        /** SHA-256 da tabela de pares (cancioneiro2-pares.txt), a mesma que o exportar_v6.py escreve. */
        const val PARES_SHA = "253c075f39f0b0fb64cf44787667748e71d0fc7e97ebcf9fd28f65ffaa40cd2b"
    }
}
