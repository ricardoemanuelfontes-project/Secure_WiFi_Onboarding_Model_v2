package app.reczi.pgp.core

import java.security.MessageDigest
import java.text.Normalizer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.8: o poema novo ([Cancioneiro]) e o selo v5 do [Disguise]. O léxico e os códigos são o formato:
 * os SHA-256 daqui fixam-nos. Se falharem, o formato mudou e os poemas já enviados deixam de abrir:
 * não se "corrige" o teste, desfaz-se a mudança.
 */
class CancioneiroTest {
    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private fun sha(s: String) = sha(s.toByteArray(Charsets.UTF_8))
    private fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); parts.forEach { update(it) }; doFinal() }

    private fun chacha(key: ByteArray, data: ByteArray): ByteArray {
        val e = org.bouncycastle.crypto.engines.ChaCha7539Engine()
        e.init(true, org.bouncycastle.crypto.params.ParametersWithIV(org.bouncycastle.crypto.params.KeyParameter(key), ByteArray(12)))
        return ByteArray(data.size).also { e.processBytes(data, 0, data.size, it, 0) }
    }

    private fun fixedKey(label: String) = MessageDigest.getInstance("SHA-256").digest("Reczi cypher / disfarce v1 / $label".toByteArray())

    /** As tabelas são as do protótipo em Python (pesquisa/poema/exportar.py, o SHA-256 que ele escreve). */
    @Test
    fun theTablesAreThePrototypesAndNeverChange() {
        val r = Cancioneiro.resumo()
        val formato = r.substring(0, r.indexOf("## literais"))
        assertEquals(FORMAT_SHA, sha(formato), "listas, formas, pesos, códigos e tempos")
        assertEquals(700, Cancioneiro.N.palavras.size)
        assertEquals(279, Cancioneiro.A.palavras.size)
        assertEquals(87, Cancioneiro.VI.palavras.size)
        assertEquals(191, Cancioneiro.VT.palavras.size)
        assertEquals(16, Cancioneiro.RIMAS.size)
        // Os códigos de cada lista são um código de prefixo completo (a soma de 2^-comprimento dá 1).
        for (l in listOf(Cancioneiro.N, Cancioneiro.A, Cancioneiro.VI, Cancioneiro.VT) + Cancioneiro.RIMAS.values) {
            val kraft = l.codigos.sumOf { Math.pow(2.0, -it.length.toDouble()) }
            assertEquals(1.0, kraft, 1e-12, l.nome)
            assertEquals(l.codigos.size, l.codigos.toSet().size, l.nome)
        }
    }

    /**
     * As palavras que não levam dados (moldes, temas, títulos, desafio, determinantes) nunca são
     * forma de uma palavra das listas, e cada forma é de uma só palavra. Se um molde novo trouxer
     * uma palavra das listas, o leitor lia-a como dados: este teste não deixa.
     */
    @Test
    fun noDecorationWordIsADataWordAndEveryFormHasOneOwner() {
        val dono = HashMap<String, String>()
        for (l in listOf(Cancioneiro.N, Cancioneiro.A, Cancioneiro.VI, Cancioneiro.VT) + Cancioneiro.RIMAS.values) {
            for ((i, p) in l.palavras.withIndex()) for (f in p.formas) {
                val k = Prose.fold(f)
                val quem = "${l.nome}:$i"
                val antes = dono.putIfAbsent(k, quem)
                assertTrue(antes == null || antes == quem, "$k é de $antes e de $quem")
            }
        }
        val lit = Cancioneiro.literais()
        assertEquals(514, lit.size)
        for (w in lit) assertTrue(Prose.fold(w) !in dono, "'$w' não leva dados mas é forma de ${dono[Prose.fold(w)]}")
        // E as palavras escritas nos moldes, uma a uma.
        for (m in Cancioneiro.MOLDES) for (f in Cancioneiro.lerMolde(m)) if (f.tipo == 'L') for (w in Prose.words(f.txt)) assertTrue(w !in dono, "molde '$m': '$w'")
    }

    /** Ida e volta: o que se escreve lê-se, seja qual for o tamanho, e o que sobra no fim é só lixo. */
    @Test
    fun everythingWrittenReadsBack() {
        val rnd = Random(18)
        repeat(300) { n ->
            val data = ByteArray(1 + rnd.nextInt(if (n < 250) 400 else 1500)).also { rnd.nextBytes(it) }
            val poema = Cancioneiro.write(data, random = Random(n))
            val back = Cancioneiro.read(poema)
            assertTrue(back.size >= data.size, "poema $n: ${back.size} < ${data.size}")
            assertContentEquals(data, back.copyOf(data.size), "poema $n")
        }
    }

    /** O leitor não liga a quebras de linha, maiúsculas, acentos, pontuação nem ao título. */
    @Test
    fun layoutCaseAccentsAndPunctuationDontMatter() {
        val rnd = Random(8)
        val data = ByteArray(300).also { rnd.nextBytes(it) }
        val poema = Cancioneiro.write(data, random = rnd)
        val versions = mapOf(
            "numa linha" to poema.replace("\n", " "),
            "maiúsculas" to poema.uppercase(),
            "NFD" to Normalizer.normalize(poema, Normalizer.Form.NFD),
            "sem pontuação" to poema.replace(Regex("[,.;:!?…—()\\-]"), " "),
            "sem acentos" to Prose.fold(poema),
            "sem título" to poema.substringAfter("\n\n"),
            "linhas de Windows" to poema.replace("\n", "\r\n"),
            "linhas partidas a meio" to poema.replace(Regex(" (?=[a-z])"), "\n").replace("\n\n", "\n"),
        )
        for ((name, t) in versions) assertContentEquals(data, Cancioneiro.read(t).copyOf(data.size), name)
    }

    /** Um poema fixo lê-se sempre nos mesmos bytes (o leitor, de ponta a ponta). */
    @Test
    fun aKnownPoemReadsToKnownBytes() {
        val back = Cancioneiro.read(KNOWN_POEM)
        assertEquals(KNOWN_POEM_BYTES, back.joinToString("") { "%02x".format(it) })
    }

    /** O selo v5: vetores conhecidos, e a mesma coisa reconstruída aqui com as peças. */
    @Test
    fun seal5KnownAnswersNeverChange() {
        val fixed = Disguise.seal5ForTest(fake, null, nonce)
        val coded = Disguise.seal5ForTest(fake, secret, nonce)
        assertEquals(KAT5_FIXED, sha(fixed))
        assertEquals(KAT5_CODE, sha(coded))

        val framed = Moldura.pack(fake)
        fun plain(inner: ByteArray) = ByteArray(Disguise.bucket(2 + inner.size)).also {
            it[0] = (inner.size ushr 8).toByte(); it[1] = inner.size.toByte(); inner.copyInto(it, 2)
        }
        val fb = chacha(hmac(fixedKey("enc v5 chacha20"), nonce), plain(framed))
        assertContentEquals(nonce + hmac(fixedKey("mac v5 cancioneiro"), nonce, fb).copyOf(4) + fb, fixed)
        val q = Quinas.seal(hmac(secret, "enc v5 quinas".toByteArray()), nonce.copyOf(16), framed)
        val cb = chacha(hmac(hmac(secret, "enc v5 chacha20".toByteArray()), nonce), plain(q))
        assertContentEquals(nonce + hmac(hmac(secret, "mac v5 quinas cancioneiro".toByteArray()), nonce, cb).copyOf(4) + cb, coded)

        assertContentEquals(fake, Disguise.open5ForTest(fixed, null))
        assertContentEquals(fake, Disguise.open5ForTest(coded, secret))
        assertNull(Disguise.open5ForTest(fixed, secret), "chave errada")
        assertNull(Disguise.open5ForTest(coded, null), "chave errada")
    }

    /** Os tamanhos do corpo: 128, 144... 256, 288... e nunca mais de 12,5% acima do que é preciso. */
    @Test
    fun bucketSizes() {
        assertEquals(listOf(128, 128, 144, 160, 176, 192, 208, 224, 240, 256, 288, 320), listOf(1, 128, 129, 145, 161, 177, 193, 209, 225, 241, 257, 289).map(Disguise::bucket))
        var last = 0
        for (n in 1..0x10001) {
            val b = Disguise.bucket(n)
            assertTrue(b >= n && b >= last && (n <= 128 || b * 8 < n * 9 + 8), "$n → $b")
            last = b
        }
    }

    /**
     * Qualquer bit mudado no nonce, na etiqueta ou no corpo é recusado; bytes a mais no fim (o fim do
     * poema) não contam; cortar o corpo é recusado.
     */
    @Test
    fun seal5RefusesEveryChangeButIgnoresTrailingBytes() {
        val rnd = Random(5)
        for (s in listOf(null, secret)) {
            val raw = Disguise.seal5ForTest(fake, s, nonce)
            for (extra in listOf(0, 1, 7, 31)) assertContentEquals(fake, Disguise.open5ForTest(raw + rnd.nextBytes(extra), s), "+$extra")
            for (bit in 0 until raw.size * 8) {
                val m = raw.copyOf()
                m[bit / 8] = (m[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
                assertNull(Disguise.open5ForTest(m, s), "bit $bit")
            }
            for (cut in listOf(1, 2, 50, raw.size - 17, raw.size - 1)) assertNull(Disguise.open5ForTest(raw.copyOf(raw.size - cut), s), "-$cut")
        }
    }

    /** Pelo caminho todo: Disguise.hide e unseal, com e sem código, e a mensagem PGP volta igual. */
    @Test
    fun throughTheDisguiseWithAndWithoutCode() {
        val pass = "cavalo bateria agrafo correto".toCharArray()
        val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val pgp = Pgp.dearmor(Pgp.encrypt("Chego às 8.", listOf(Pgp.certificateOf(ana), Pgp.certificateOf(rui)), ana, pass, hideRecipients = true))
        val other = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
        for (s in listOf(null, secret)) {
            val text = Disguise.hide(pgp, Disguise.Style.Cancioneiro, s)
            val o = assertNotNull(Disguise.unseal(text, listOfNotNull(other, s)), "abre (${s != null})")
            assertContentEquals(pgp, o.pgp)
            assertEquals(if (s == null) -1 else 1, o.secret, "o código certo")
            assertNotNull(o.answering, "um poema da 1.8 traz o desafio para a resposta")
            if (s != null) assertNull(Disguise.unseal(text, listOf(other)), "sem o código não abre")
            println("${if (s == null) "sem" else "com"} código: ${text.lines().count { it.isNotBlank() } - 1} versos, ${text.length} caracteres")
        }
        // Os outros formatos não trazem desafio, e um poema da 1.7 continua a abrir.
        assertNull(Disguise.unseal(Disguise.hide(pgp, Disguise.Style.Poem), emptyList())?.answering)
        assertContentEquals(pgp, Disguise.reveal(Disguise.hide(pgp, Disguise.Style.Poem)))
    }

    /** A desgarrada: a resposta começa por um verso de desafio, fica no tema e rima com o último verso. */
    @Test
    fun theReplyAnswersInDesgarrada() {
        val rnd = Random(3)
        var rimou = 0
        repeat(40) { n ->
            val poema = Cancioneiro.write(rnd.nextBytes(200), random = Random(n))
            val d = assertNotNull(Cancioneiro.desafio(poema))
            val titulo = poema.lines().first()
            assertTrue(titulo in Cancioneiro.TEMAS.getValue(d.tema).titulos.map { t -> t.replaceFirstChar { it.uppercaseChar() } }, "$titulo / ${d.tema}")
            assertEquals(d, Cancioneiro.desafio(titulo.uppercase() + "\n\n" + poema.substringAfter("\n\n").replace("\n", "\r\n")), "maiúsculas e linhas de Windows")
            if (n < 10) println("sem título: ${Cancioneiro.desafio(poema.substringAfter("\n\n"))?.tema} (era ${d.tema})")
            val data = rnd.nextBytes(150)
            val resposta = Cancioneiro.write(data, d, Random(1000 + n))
            assertContentEquals(data, Cancioneiro.read(resposta).copyOf(data.size), "a resposta também se lê")
            val versos = resposta.lines().drop(2)
            assertTrue(versos[0] in Cancioneiro.DESAFIO, versos[0])
            assertTrue(resposta.lines().first() in Cancioneiro.TEMAS.getValue(d.tema).titulos.map { t -> t.replaceFirstChar { it.uppercaseChar() } })
            if (d.classe != null) {
                for (k in listOf(1, 3)) {
                    val w = versos[k].lowercase().split(Regex("[^a-záéíóúâêôãõàçü]+")).last { it.isNotEmpty() }
                    assertEquals(d.classe, Cancioneiro.rima(w), "verso ${k + 1}: ${versos[k]}")
                }
                rimou++
            }
        }
        assertTrue(rimou > 30, "rimou em $rimou de 40")
    }

    /** Pela app: a Ana escreve em poema, o Rui abre e responde em desgarrada, a Ana abre a resposta. */
    @Test
    fun aConversationInPoems() {
        val pass = "cavalo bateria agrafo correto".toCharArray()
        val anaKey = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val ruiKey = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val ana = Vault(MemoryStore()).apply { addMyKey(anaKey); importContacts(listOf(Pgp.certificateOf(ruiKey))) }
        val rui = Vault(MemoryStore()).apply { addMyKey(ruiKey); importContacts(listOf(Pgp.certificateOf(anaKey))) }
        val anaFpr = ana.snapshot().myKeys.single().info.fingerprint
        val ruiFpr = rui.snapshot().myKeys.single().info.fingerprint
        ana.setVerified(ruiFpr, true)
        rui.setVerified(anaFpr, true)
        val ida = ana.disguise(ana.encrypt("Chego às 8.", listOf(ruiFpr), anaFpr, true, pass, hideRecipients = true), Disguise.Style.Cancioneiro)
        val r1 = rui.decrypt(ida, pass)
        assertEquals("Chego às 8.", r1.text)
        val desafio = assertNotNull(r1.answering)
        val volta = rui.disguise(rui.encrypt("Até já.", listOf(anaFpr), ruiFpr, true, pass, hideRecipients = true), Disguise.Style.Cancioneiro, answering = desafio)
        assertTrue(volta.lines().drop(2).first() in Cancioneiro.DESAFIO, volta.lines().take(4).joinToString(" / "))
        assertEquals("Até já.", ana.decrypt(volta, pass).text)
    }

    /** O que sai parece um poema: título, estrofes, versos com maiúscula, sem espaços a mais nem palavras de duplo sentido. */
    @Test
    fun itLooksLikeAPoem() {
        val rnd = Random(21)
        val vistas = HashSet<String>()
        repeat(60) { n ->
            val poema = Cancioneiro.write(rnd.nextBytes(250), random = Random(n))
            val linhas = poema.lines()
            assertTrue(linhas[0].isNotBlank() && linhas[1].isEmpty(), "título e linha em branco")
            for (l in linhas.drop(2)) {
                if (l.isEmpty()) continue
                assertTrue(l[0].isUpperCase() || l[0] == '(', "maiúscula: $l") // um aparte entre parênteses pode começar em minúscula
                assertTrue("  " !in l && " ," !in l && " ." !in l && !l.startsWith(" ") && !l.endsWith(" "), "espaços: '$l'")
                assertTrue(l.length in 8..90, "tamanho: $l")
            }
            assertTrue("\n\n\n" !in poema)
            assertTrue(linhas.last().last() in ".!?…", "o último verso fecha: ${linhas.last()}")
            vistas += Prose.words(poema)
        }
        val proibidas = BANNED.filter { Prose.fold(it) in vistas }
        assertTrue(proibidas.isEmpty(), "palavras de duplo sentido: $proibidas")
        // E nas listas todas, não só no que saiu nestes poemas.
        val todas = (listOf(Cancioneiro.N, Cancioneiro.A, Cancioneiro.VI, Cancioneiro.VT) + Cancioneiro.RIMAS.values)
            .flatMap { l -> l.palavras.flatMap { p -> p.formas.map(Prose::fold) } }.toSet() + Cancioneiro.literais()
        val nasListas = BANNED.filter { Prose.fold(it) in todas }
        assertTrue(nasListas.isEmpty(), "nas listas: $nasListas")
    }

    /** Textos hostis nunca rebentam o leitor, e não abrem. */
    @Test
    fun hostileTextsNeverBreakTheReader() {
        val rnd = Random(66)
        val texts = listOf(
            "", " ", "\n\n\n", "o mar canta ".repeat(100_000), "é".repeat(50_000), "\u0000￿\uD800",
            (1..2000).map { (rnd.nextInt(0x2FFFF)).let { c -> if (c in 0xD800..0xDFFF) 'x'.code else c } }.joinToString("") { String(Character.toChars(it)) },
            Cancioneiro.write(rnd.nextBytes(100), random = rnd).reversed(),
        )
        for (t in texts) {
            val start = System.nanoTime()
            Cancioneiro.read(t)
            Cancioneiro.desafio(t)
            assertNull(Disguise.unseal(t, listOf(secret)), t.take(30))
            val ms = (System.nanoTime() - start) / 1_000_000
            assertTrue(ms < 5_000, "${t.take(20)}: $ms ms")
        }
    }

    /** Escrever uma mensagem comprida não demora (no telemóvel, umas 4 vezes isto). */
    @Test
    fun writingIsFastEnough() {
        val data = Random(4).nextBytes(2_000)
        Cancioneiro.write(data, random = Random(1)) // aquecer
        val start = System.nanoTime()
        val poema = Cancioneiro.write(data, random = Random(2))
        val ms = (System.nanoTime() - start) / 1_000_000
        println("2000 bytes: ${poema.lines().count { it.isNotBlank() } - 1} versos em $ms ms")
        assertTrue(ms < 3_000, "$ms ms")
        val t0 = System.nanoTime()
        Cancioneiro.read(poema)
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 500)
    }

    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())

    /** A mesma mensagem "PGP" sintética do MolduraTest. */
    private val fake: ByteArray = run {
        val head = byteArrayOf(0xC1.toByte(), 0x5E, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0x12, 1, 7, 0x40)
        val pk = ByteArray(32) { it.toByte() } + byteArrayOf(0x30) + ByteArray(48) { (it + 100).toByte() }
        val body = ByteArray(150) { (it * 11 + 1).toByte() }
        head + pk + head + pk + byteArrayOf(0xD2.toByte(), 151.toByte(), 1) + body
    }
    private val nonce = ByteArray(12) { (200 + it).toByte() }

    internal companion object {
        /** SHA-256 do resumo das tabelas até "## literais" (o mesmo que o exportar.py calcula). */
        const val FORMAT_SHA = "089d82880056aa907aca6ee4dd24e05caa81cbc235975c0fb60af10a6f02e9c2"
        const val KAT5_FIXED = "c002612bf90bded5c9e3be48463f81b1680dcc13886e12e663c780262b161add"
        const val KAT5_CODE = "c63f6dab19fbd17ed4e0c1311033b8d67f929b4c7b304e8e14a3db2d264bae98"

        /** Escrito pela app com os bytes 03 0a 11... (40 bytes, de 7 em 7) e Random(1808); o resto é lixo do fim. */
        val KNOWN_POEM = listOf(
            "O vento",
            "",
            "Já me contaram os túmulos novos;",
            "Diz-me onde chega a resposta interior,",
            "Em cada Página há uma irmã velha",
            "Quem ajuda um Mito não ama o vapor.",
            "",
            "Com piloto e com vestido salgado",
            "Tudo o que toquei foi o hotel leal,",
            "Seguia o sonho novo do passado!",
            "",
            "Naquela esponja estranha, o Céu faltava",
            "Deus foge nessa Dúvida pesada;",
            "Longe dum nome antigo, o membro falta,",
            "A chuva inspirou a bruxa parada",
            "O chá nasce como sangra um sol velho",
            "Antes que a sala interior sorria.",
            "Nem os filhos nem uma festa baixa,",
            "O quintal escuro insistia e assistia.",
        ).joinToString("\n")
        const val KNOWN_POEM_BYTES = "030a11181f262d343b424950575e656c737a81888f969da4abb2b9c0c7ced5dce3eaf1f8ff060d149f630286870192dd"

        /** Palavras com outro sentido (drogas, armas, comércio, polícia, números, dias e horas). */
        val BANNED = """
            pó erva dose carga entrega fronteira encomenda chocolate neve cavalo bomba droga haxixe cocaína arma pistola
            explosivo heroína linha carreira farinha cristal agulha balança pedra charro ganza liamba cogumelo seringa
            pastilha espingarda faca navalha punhal espada sabre lança flecha bala tiro munição granada canhão ferro gatilho
            calibre chumbo metralhadora preço venda vender comprar troca trocar pagar dinheiro lucro negócio cliente
            mercadoria pacote quilo grama gramas moeda cheque polícia prisão cadeia cárcere grades juiz tribunal crime
            ladrão roubo algema cela esquadra dois três quatro cinco seis sete oito nove dez cem mil milhão segunda terça
            quarta quinta sexta sábado domingo hora horas minuto minutos amanhã reunião esquina janeiro fevereiro março
            abril maio junho julho agosto setembro outubro novembro dezembro branco branca prata papel
        """.trim().split(Regex("\\s+"))
    }
}
