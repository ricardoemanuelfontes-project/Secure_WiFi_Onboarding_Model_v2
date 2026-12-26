package app.reczi.pgp.core

import org.bouncycastle.openpgp.PGPSecretKeyRing
import java.util.Base64
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Red team da 1.6: ataques ao que é novo (o disfarce v4 com a [Moldura], a conversa e o "Responder"
 * ao contacto do código secreto). Cada teste é um ataque concreto, descrito no comentário, e passa
 * quando o ataque falha. Os dois "knownLimit" fazem o contrário: mostram, medidos, os limites que
 * já estão no THREAT_MODEL (o que o disfarce NÃO faz), para não ficarem só escritos no papel.
 *
 * Personagens: a Ana combinou a MESMA frase com o Rui e com a Carla (o sal leva as duas impressões
 * digitais, por isso as chaves são outras). O Rui e a Carla escrevem à Ana.
 */
class Ataques16Test {
    private val rnd = Random(20261215)
    private val s = Scene

    private fun raw(text: String): ByteArray = Base64.getUrlDecoder().decode(text)
    private fun code(raw: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
    private fun opens(text: String) = Disguise.revealWith(text, s.secrets)

    /**
     * Ataque: mudar a mensagem pelo caminho, um bit de cada vez, em todas as posições (com a chave
     * da app e com o código). A etiqueta de fora (4 bytes) e, com código, a da Quinas (8 bytes)
     * recusam todas: nenhuma alteração abre, nem com a chave da app nem com nenhum dos códigos.
     */
    @Test
    fun everyBitFlipIsRefused() {
        for (text in listOf(s.fixedCode, s.codeCode)) {
            val r = raw(text)
            assertNotNull(opens(text))
            for (i in r.indices) for (b in 0 until 8) {
                val m = r.copyOf()
                m[i] = (m[i].toInt() xor (1 shl b)).toByte()
                assertNull(opens(code(m)), "byte $i, bit $b de ${r.size}")
            }
        }
    }

    /** Ataque: cortar o fim ou o início, ou acrescentar bytes. Nada disso abre. */
    @Test
    fun truncatedOrExtendedIsRefused() {
        for (text in listOf(s.fixedCode, s.codeCode)) {
            val r = raw(text)
            for (n in 1 until r.size) {
                assertNull(opens(code(r.copyOf(n))), "cortada no fim, fica com $n")
                assertNull(opens(code(r.copyOfRange(r.size - n, r.size))), "cortada no início, fica com $n")
            }
            for (k in 1..48) assertNull(opens(code(r + rnd.nextBytes(k))), "mais $k bytes")
        }
    }

    /**
     * Ataque: mexer no texto da conversa (tirar, repetir ou trocar frases). Ou é recusado, ou dá
     * exatamente os mesmos bytes (as frases só de ligação, como "Fica bem.", não levam dados): nunca
     * abre outra mensagem.
     */
    @Test
    fun editingTheConversationNeverOpensSomethingElse() {
        for (text in listOf(s.fixedChat, s.codeChat)) {
            val original = assertNotNull(opens(text)).first
            val sentences = text.split(Regex("(?<=[.!?])\\s+"))
            var refused = 0
            var same = 0
            fun check(t: List<String>) {
                val r = opens(t.joinToString(" "))
                if (r == null) refused++ else {
                    assertContentEquals(original, r.first, "abriu outra coisa: ${t.joinToString(" ").take(120)}")
                    same++
                }
            }
            for (i in sentences.indices) {
                check(sentences.take(i) + sentences.drop(i + 1)) // tirar
                check(sentences.take(i + 1) + sentences.drop(i)) // repetir
                if (i + 1 < sentences.size) check(sentences.take(i) + sentences[i + 1] + sentences[i] + sentences.drop(i + 2)) // trocar
            }
            println("conversa de ${sentences.size} frases: ${refused + same} alterações, $refused recusadas, $same iguais (só ligação)")
            assertTrue(refused >= 2 * sentences.size, "recusadas $refused, iguais $same")
        }
    }

    /**
     * Quem está no meio acrescenta uma frase no fim ("Viste a Rita?"). A mensagem abre na mesma e
     * com os mesmos bytes (o PGP não muda: só cabem uns bits a mais no enchimento do fim), e o
     * "Responder" passa a responder à frase que se vê no fim, que é o que faz sentido a quem lê a
     * conversa na app de mensagens. Não há nada a ganhar: nem o conteúdo nem o remetente mudam.
     */
    @Test
    fun textAddedAtTheEndChangesNothingButTheVisibleLastSentence() {
        val original = assertNotNull(opens(s.codeChat)).first
        val t = s.codeChat.trimEnd() + " Viste a Rita?"
        val r = opens(t)
        if (r != null) assertContentEquals(original, r.first)
        assertEquals("pergunta", Disguise.lastAct(t))
    }

    /**
     * Ataque ao "Responder" sem assinatura (modo compacto): a resposta vai para o contacto cujo
     * código secreto abriu a mensagem. Cada mensagem é atribuída ao código que a fechou (cada
     * contacto tem a sua frase: a mesma com dois é recusada), e a chave da app (que toda a gente
     * tem) nunca passa por código de ninguém, por isso quem a usa não ganha um "Responder".
     */
    @Test
    fun replyTargetComesOnlyFromTheCodeThatOpenedIt() {
        val fromRui = s.ana.vault.decrypt(s.codeChat, s.pass)
        assertEquals(SignatureStatus.None, fromRui.signature)
        assertEquals(s.rui.fpr, fromRui.secretCodeFpr)
        assertEquals("Chego às 8.", fromRui.text)
        val fromCarla = s.ana.vault.decrypt(s.carlaCodeChat, s.pass)
        assertEquals(s.carla.fpr, fromCarla.secretCodeFpr)
        val anyone = s.ana.vault.decrypt(s.compactFixedChat, s.pass)
        assertNull(anyone.secretCodeFpr)
        assertNull(anyone.secretCodeWith)
        // A Carla tem um código com a Ana, mas não abre o que o Rui lhe mandou.
        assertNull(Disguise.revealWith(s.codeChat, listOf(s.secretAC)))
        assertNull(s.carla.vault.reveal(s.codeChat))
    }

    /**
     * Ataque: quem não sabe o código fabrica mensagens ao acaso, de tamanhos reais, à espera que uma
     * abra. A etiqueta de fora deixa passar 1 em cada 4 mil milhões e, com código, ainda falta a da
     * Quinas (mais 64 bits). Nenhuma abre.
     */
    @Test
    fun randomForgeriesNeverOpen() {
        val sizes = listOf(raw(s.fixedCode).size, raw(s.codeCode).size)
        repeat(5_000) {
            val r = rnd.nextBytes(sizes[it % 2] + rnd.nextInt(-8, 9))
            assertNull(opens(code(r)))
        }
    }

    /**
     * Ataque estatístico: a mesma mensagem disfarçada 4000 vezes (com a chave da app e com o
     * código). Os nonces nunca se repetem (se se repetissem, via-se que eram a mesma) e nenhum byte,
     * em nenhuma posição, tem padrão (qui-quadrado): a Moldura tira os bytes fixos do PGP, e os que
     * ficam não se notam por fora.
     */
    @Test
    fun sameMessageNeverLooksTheSame() {
        val pgp = Pgp.dearmor(s.normalArmored)
        for (secret in listOf(null, s.secretAR)) {
            val outs = (1..4000).map { raw(Disguise.hide(pgp, Disguise.Style.Code, secret)) }
            assertEquals(outs.size, outs.map { it.copyOf(12).toList() }.toSet().size, "nonces repetidos")
            assertEquals(1, outs.map { it.size }.toSet().size)
            var worst = 0.0
            for (pos in outs[0].indices) {
                val counts = IntArray(256)
                outs.forEach { counts[it[pos].toInt() and 0xff]++ }
                val e = outs.size / 256.0
                val chi = counts.sumOf { (it - e) * (it - e) / e }
                worst = maxOf(worst, chi)
                // 255 graus de liberdade: média 255; 400 só por azar 1 vez em 50 milhões.
                assertTrue(chi < 400, "posição $pos de ${outs[0].size}: qui-quadrado $chi")
            }
            println("${if (secret == null) "chave da app" else "código"}: ${outs[0].size} posições, pior qui-quadrado %.0f".format(worst))
        }
    }

    /**
     * Ataque estatístico à conversa: se quase todas acabassem da mesma maneira (antes desta
     * versão, 4 em cada 10 acabavam num convite), isso era uma marca. Cada tipo de fim sai entre 15%
     * e 35% das vezes.
     */
    @Test
    fun endingsAreSpreadOverTheFourActs() {
        val counts = HashMap<String, Int>()
        repeat(2000) {
            val text = Books.conversa.write(rnd.nextBytes(listOf(170, 260, 366, 420)[it % 4]), rnd)
            counts.merge(assertNotNull(Books.conversa.lastAct(text)), 1, Int::plus)
        }
        println("tipo da última frase em 2000 conversas: $counts")
        assertEquals(setOf("pergunta", "convite", "pedido", "noticia"), counts.keys)
        counts.forEach { (act, n) -> assertTrue(n in 300..700, "$act: $n de 2000 ($counts)") }
    }

    /**
     * Ataque de negação de serviço ao "Responder": o tipo da última frase lê-se de textos colados
     * por qualquer um. Um milhão de caracteres (o máximo que a app aceita) só de palavras da
     * conversa, a mesma conversa repetida, caracteres estranhos: responde depressa e nunca rebenta.
     */
    @Test
    fun lastActNeverHangsOrCrashes() {
        val words = Books.conversa.write(rnd.nextBytes(400), rnd).split(Regex("\\s+"))
        val inputs = listOf(
            (1..150_000).joinToString(" ") { words[rnd.nextInt(words.size)] },
            "Vens? ".repeat(170_000),
            s.fixedChat.repeat(1_000_000 / s.fixedChat.length),
            "\u0000‮😀".repeat(250_000),
            "a".repeat(1_000_000),
            "",
        )
        for (t in inputs) {
            val start = System.nanoTime()
            Disguise.lastAct(t)
            val ms = (System.nanoTime() - start) / 1_000_000
            println("lastAct com ${t.length} caracteres: $ms ms")
            assertTrue(ms < 10_000, "${t.length} caracteres: $ms ms")
        }
    }

    /**
     * Ataque de curva inválida ao X25519: com a chave da app (que é pública), qualquer pessoa fabrica
     * um disfarce cuja cópia da chave de sessão traz um ponto de ordem baixa (os 7 conhecidos). A
     * Moldura repõe o pacote tal e qual e a BouncyCastle recusa o acordo de chaves: a app diz
     * "danificada", sem rebentar e sem usar um segredo nulo.
     */
    @Test
    fun lowOrderX25519PointsAreRefusedCleanly() {
        val pgp = Pgp.dearmor(s.compactArmored)
        assertEquals(0xC1, pgp[0].toInt() and 0xff, "começa por uma PKESK")
        for (h in LOW_ORDER) {
            val p = pgp.copyOf()
            h.chunked(2).forEachIndexed { i, b -> p[15 + i] = b.toInt(16).toByte() }
            val text = code(Disguise.sealForTest(p, null, rnd.nextBytes(12)))
            val e = assertFailsWith<PgpError> { s.ana.vault.decrypt(text, s.pass) }
            println("ponto ${h.take(8)}…: ${e.message} (${e.cause?.message})")
        }
    }

    /**
     * Ataque de negação de serviço com cópias falsas da chave de sessão (pela Moldura, cujo primeiro
     * byte diz quantas há, até 127, com a chave da app, que é pública; ou mesmo em PGP normal).
     * ACHADO desta bateria: a PGPainless desbloqueava a chave da Ana (S2K, ~0,4 s) por cada cópia
     * escondida; 126 falsas mais a verdadeira demoravam 47 s num portátil, minutos num telemóvel.
     * Agora a chave abre uma vez por desencriptação, cada cópia a mais custa uma operação de X25519
     * e acima de [Pgp.MAX_KEY_COPIES] nem se tenta.
     */
    @Test
    fun fakeKeyCopiesCostLittle() {
        val pgp = Pgp.dearmor(s.compactArmored)
        val real = pgp.copyOf(96)
        val seipd = pgp.copyOfRange(96, pgp.size)
        fun fake() = real.copyOf(15) + rnd.nextBytes(32) + byteArrayOf(48) + rnd.nextBytes(48)
        fun fakes(n: Int) = (1..n).fold(ByteArray(0)) { acc, _ -> acc + fake() }
        val max = Pgp.MAX_KEY_COPIES
        val cases = listOf(
            Triple("${max - 1} falsas + a verdadeira", fakes(max - 1) + real + seipd, true),
            Triple("$max falsas", fakes(max) + seipd, false),
            Triple("127 falsas (o máximo da Moldura)", fakes(127) + seipd, false),
        )
        assertEquals(0xFF, Moldura.pack(cases[2].second)[0].toInt() and 0xff, "127 cópias na Moldura")
        for ((name, msg, opens) in cases) {
            val text = code(Disguise.sealForTest(msg, null, rnd.nextBytes(12)))
            val start = System.nanoTime()
            val r = runCatching { s.ana.vault.decrypt(text, s.pass) }
            val ms = (System.nanoTime() - start) / 1_000_000
            println("$name: ${r.map { "abriu: ${it.text}" }.getOrElse { "recusada: ${it.message}" }} ($ms ms)")
            // Antes da correção, 63 cópias falsas eram 63 S2K: uns 25 s aqui.
            assertTrue(ms < 5_000, "$name: $ms ms")
            if (opens) assertEquals("Chego às 8.", r.getOrThrow().text) else assertTrue(r.exceptionOrNull() is PgpError)
            // Acima do máximo nem se experimenta: recusa logo, a dizer porquê.
            if (msg.size > 96 * max + seipd.size) assertTrue("cópias" in r.exceptionOrNull()?.message.orEmpty(), "$name: ${r.exceptionOrNull()?.message}")
        }
        // Uma mensagem normal (duas cópias): um S2K em vez de dois ou três.
        val start = System.nanoTime()
        assertEquals("Chego às 8.", s.ana.vault.decrypt(s.fixedChat, s.pass).text)
        println("mensagem normal disfarçada: ${(System.nanoTime() - start) / 1_000_000} ms a abrir")
    }

    /**
     * A Quinas pede 16 bytes de nonce e na 1.6 recebe os 12 do disfarce mais 4 zeros. Ataque de
     * nonces relacionados: nonces que diferem num só bit dão saídas sem relação (metade dos bits
     * mudam), por isso os 4 zeros fixos não abrem nenhuma porta.
     */
    @Test
    fun quinasWithPaddedNoncesHasNoRelatedNonceWeakness() {
        val key = rnd.nextBytes(32)
        val zeros = ByteArray(256)
        var sum = 0.0
        var n = 0
        val seen = HashSet<List<Byte>>()
        repeat(300) {
            val nonce = rnd.nextBytes(12).copyOf(16)
            val base = Quinas.seal(key, nonce, zeros)
            assertTrue(seen.add(base.toList()))
            for (bit in 0 until 96 step 5) {
                val other = nonce.copyOf()
                other[bit / 8] = (other[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
                val o = Quinas.seal(key, other, zeros)
                val frac = base.indices.sumOf { Integer.bitCount((base[it].toInt() xor o[it].toInt()) and 0xff) } / (base.size * 8.0)
                assertTrue(frac in 0.40..0.60, "bit $bit do nonce: $frac")
                sum += frac
                n++
            }
        }
        assertTrue(abs(sum / n - 0.5) < 0.005, "média ${sum / n}")
    }

    /**
     * LIMITE CONHECIDO (medido): o disfarce engana quem procura palavras ou lê por alto, não quem
     * conhece a app. As listas são públicas (a app é o próprio dicionário): com elas, todo o texto
     * disfarçado se lê até ao fim, e um texto escrito por uma pessoa para na primeira palavra que não
     * está nas listas. Uma frase curta e banal pode ler-se ("Fica bem e dá notícias." dá uns bits),
     * mas um disfarce nunca tem menos de ~150 bytes, por isso basta pedir 100. Com código secreto,
     * quem conhece a app não abre a mensagem, mas sabe que é do Reczi cypher.
     */
    @Test
    fun knownLimitAppAwareObserverRecognisesDisguisedTexts() {
        fun decodedBytes(t: String) = (Books.all.map { runCatching { it.read(t)?.firstOrNull()?.size }.getOrNull() ?: 0 } +
            (Poem.read(t)?.size ?: 0)).max()
        fun looksLikeReczi(t: String) = decodedBytes(t) >= 100
        val parsed = HUMAN.filter { h -> Books.all.any { runCatching { it.read(h) }.getOrNull() != null } }
        for (h in HUMAN) assertTrue(!looksLikeReczi(h), "falso positivo: $h")
        var recognised = 0
        for (style in listOf(Disguise.Style.Chat, Disguise.Style.Chronicle, Disguise.Style.Poem, Disguise.Style.Lyrics2)) repeat(10) {
            val t = Disguise.hide(rnd.nextBytes(200), style, s.secretAR)
            if (looksLikeReczi(t)) recognised++
            assertNull(Disguise.reveal(t), "sem o código não abre")
        }
        println("reconhecidos por quem conhece as listas: $recognised de 40 disfarces, 0 de ${HUMAN.size} textos normais " +
            "(${parsed.size} curtos leem-se, mas com menos de um byte: ${parsed.joinToString(" | ")})")
        assertEquals(40, recognised)
    }

    /**
     * LIMITE CONHECIDO (medido): o código secreto aguenta o que a frase aguentar. Quem apanha uma
     * mensagem e sabe de que par é (as chaves públicas dos dois) experimenta frases sem ninguém
     * saber; cada tentativa custa um scrypt (N=2^15, r=8: 32 MB de memória). "benfica1904" cai com
     * um dicionário pequeno. O que cai é só a camada de fora: por dentro está o PGP, que só a
     * chave privada da Ana abre, e os destinatários continuam escondidos.
     */
    @Test
    fun knownLimitWeakSecretCodeFallsToADictionaryButNotThePgp() {
        val weak = "benfica1904"
        val secret = Disguise.deriveSecret(weak.toCharArray(), s.ana.fpr, s.rui.fpr)
        val msg = Disguise.hide(Pgp.dearmor(s.compactArmored), Disguise.Style.Chat, secret)
        val dictionary = listOf("12345678", "password", "sporting1906", "porto1893", "benfica1910", "benfica1904", "o gato comeu a sardinha")
        val start = System.nanoTime()
        var tries = 0
        var found: Pair<String, ByteArray>? = null
        for (guess in dictionary) {
            tries++
            val k = Disguise.deriveSecret(guess.toCharArray(), s.ana.fpr, s.rui.fpr)
            Disguise.revealWith(msg, listOf(k))?.let { found = guess to it.first }
            if (found != null) break
        }
        val ms = (System.nanoTime() - start) / 1_000_000.0 / tries
        println("dicionário: \"${found?.first}\" à ${tries}.ª tentativa, %.0f ms por tentativa neste processador".format(ms))
        val (guess, bytes) = assertNotNull(found)
        assertEquals(weak, guess)
        // A camada de fora caiu; o PGP não. Sem ids: não diz para quem é.
        val armored = Pgp.ensureArmored(bytes)
        assertTrue(Pgp.recipientKeyIds(armored).all { it == 0L })
        assertFailsWith<PgpError> { s.carla.vault.decrypt(armored, s.pass) }
        assertEquals("Chego às 8.", s.ana.vault.decrypt(armored, s.pass).text)
    }

    private companion object {
        /** Os pontos de ordem baixa da Curve25519 (e os não canónicos que dão neles), em little-endian. */
        val LOW_ORDER = listOf(
            "0000000000000000000000000000000000000000000000000000000000000000",
            "0100000000000000000000000000000000000000000000000000000000000000",
            "e0eb7a7c3b41b8ae1656e3faf19fc46ada098deb9c32b1fd866205165f49b800",
            "5f9c95bca3508c24b1d0b1559c83ef5b04445cc4581c8e86d8224eddd09f1157",
            "ecffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f",
            "edffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f",
            "eeffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f",
        )

        /** Mensagens escritas por uma pessoa, do género das que a conversa imita. */
        val HUMAN = listOf(
            "Olá! Então, como correu a semana? Por aqui tudo bem, a Rita já voltou do Porto. Vens jantar sábado?",
            "Bom dia. Ontem fui ao médico e afinal não era nada. Logo à noite ligo-te para combinarmos o fim de semana.",
            "Já viste o tempo? Amanhã vai chover o dia todo, se calhar é melhor adiarmos a ida à praia.",
            "Olha, a tua mãe pediu para lhe levares o guarda-chuva que ficou cá em casa. Beijinhos!",
            "Desculpa só responder agora, estive enfiado no trabalho. Sexta dá-me jeito, a que horas?",
            "Sabes que o Nuno vai casar? Fiquei a saber hoje pela prima dele. Ainda não acredito.",
            "Podes ver se deixei as chaves do carro em tua casa? Não as encontro em lado nenhum.",
            "Parabéns pelo novo emprego! Temos de festejar, diz-me quando tens tempo.",
            "Cheguei bem, a viagem foi tranquila. O hotel é pequeno mas fica mesmo ao lado da estação.",
            "Lembras-te daquele restaurante em Coimbra? Fechou. Que pena, era o melhor arroz de pato.",
            "Fica bem e dá notícias.",
            "Combinado então, até amanhã!",
        )
    }
}

/** As três personagens e as mensagens que trocam: feito uma vez para a classe toda (o scrypt é lento). */
private object Scene {
    val pass = "cavalo bateria agrafo correto".toCharArray()
    private const val PHRASE = "o gato comeu a sardinha"

    class Side(val vault: Vault, val fpr: String, val key: PGPSecretKeyRing)

    private fun side(name: String): Side {
        val key = Pgp.generate(name, "${name.lowercase()}@exemplo.pt", pass)
        return Side(Vault(MemoryStore()).apply { addMyKey(key) }, Pgp.fingerprint(key), key)
    }

    private const val PHRASE_CARLA = "a sardinha fugiu ao gato"

    private fun knowEachOther(a: Side, b: Side, phrase: String) {
        a.vault.importContacts(listOf(Pgp.certificateOf(b.key)))
        a.vault.setVerified(b.fpr, true)
        b.vault.importContacts(listOf(Pgp.certificateOf(a.key)))
        b.vault.setVerified(a.fpr, true)
        a.vault.setCode(b.fpr, phrase.toCharArray())
        b.vault.setCode(a.fpr, phrase.toCharArray())
    }

    val ana = side("Ana")
    val rui = side("Rui")
    val carla = side("Carla")

    init {
        // Uma frase por contacto: a app recusa a mesma frase com dois (ver RevisaoCegaTest).
        knowEachOther(ana, rui, PHRASE)
        knowEachOther(ana, carla, PHRASE_CARLA)
    }

    val secretAR = Disguise.deriveSecret(PHRASE.toCharArray(), ana.fpr, rui.fpr)
    val secretAC = Disguise.deriveSecret(PHRASE_CARLA.toCharArray(), ana.fpr, carla.fpr)
    val secrets = listOf(secretAR, secretAC)

    /** Rui -> Ana, normal (assinada, também para ele). */
    val normalArmored = rui.vault.encrypt("Chego às 8.", listOf(ana.fpr), rui.fpr, true, pass, toSelf = true, hideRecipients = true)

    /** Rui -> Ana, compacta (sem assinatura, só para ela). */
    val compactArmored = rui.vault.encrypt("Chego às 8.", listOf(ana.fpr), rui.fpr, false, null, toSelf = false, hideRecipients = true)
    private val carlaCompact = carla.vault.encrypt("Chego às 9.", listOf(ana.fpr), carla.fpr, false, null, toSelf = false, hideRecipients = true)

    val fixedCode = rui.vault.disguise(normalArmored, Disguise.Style.Code)
    val codeCode = rui.vault.disguise(compactArmored, Disguise.Style.Code, ana.fpr, rui.fpr)
    val fixedChat = rui.vault.disguise(normalArmored, Disguise.Style.Chat)
    val codeChat = rui.vault.disguise(compactArmored, Disguise.Style.Chat, ana.fpr, rui.fpr)
    val compactFixedChat = rui.vault.disguise(compactArmored, Disguise.Style.Chat)
    val carlaCodeChat = carla.vault.disguise(carlaCompact, Disguise.Style.Chat, ana.fpr, carla.fpr)
}
