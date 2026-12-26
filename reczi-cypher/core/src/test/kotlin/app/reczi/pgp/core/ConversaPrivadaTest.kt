package app.reczi.pgp.core

import org.bouncycastle.crypto.agreement.X25519Agreement
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.modes.ChaCha20Poly1305
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import org.bouncycastle.crypto.params.X25519PublicKeyParameters
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.8: a conversa privada ([ConversaPrivada], o Double Ratchet com a Quinas) e o seu selo no [Disguise].
 * Os ataques: mensagens repetidas, fora de ordem, perdidas, alteradas, com chaves de ordem baixa;
 * quem copia o telemóvel depois (sigilo para trás e cura); as duas pessoas a começar ao mesmo tempo;
 * código errado; estado estragado; o que não pode ir no backup.
 */
class ConversaPrivadaTest {
    private val ana = "A".repeat(40)
    private val rui = "B".repeat(40)
    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())

    @AfterTest fun restore() { ConversaPrivada.random = SecureRandom() }

    /** Os dois lados de uma conversa, só com o [ConversaPrivada] (sem cofre nem disfarce). */
    private inner class Par {
        var a: ConversaPrivada.Estado? = null
        var r: ConversaPrivada.Estado? = null

        fun anaSends(t: String): ByteArray = (a ?: ConversaPrivada.start(secret, rui).also { a = it }).let { ConversaPrivada.encrypt(it, t) }
        fun ruiSends(t: String): ByteArray = (r ?: ConversaPrivada.start(secret, ana).also { r = it }).let { ConversaPrivada.encrypt(it, t) }

        /** O Rui abre [m]: devolve o texto (e guarda o estado novo), ou null. */
        fun ruiOpens(m: ByteArray): String? = ConversaPrivada.decrypt(r, secret, rui, m)?.also { r = it.estado }?.texto
        fun anaOpens(m: ByteArray): String? = ConversaPrivada.decrypt(a, secret, ana, m)?.also { a = it.estado }?.texto
    }

    @Test
    fun aConversationGoesBackAndForth() {
        val p = Par()
        assertEquals("Chego às 8.", p.ruiOpens(p.anaSends("Chego às 8.")))
        assertEquals("Até já.", p.anaOpens(p.ruiSends("Até já.")))
        for (i in 0 until 20) {
            // Às vezes várias seguidas do mesmo lado.
            val n = 1 + i % 3
            val ms = (0 until n).map { p.anaSends("ana $i.$it") }
            for ((j, m) in ms.withIndex()) assertEquals("ana $i.$j", p.ruiOpens(m))
            assertEquals("rui $i", p.anaOpens(p.ruiSends("rui $i")))
        }
        // Texto vazio, comprido e com tudo o que o UTF-8 tem.
        for (t in listOf("", "x".repeat(ConversaPrivada.MAX_TEXT), "olá 👋 ação — «aspas» \u0000 fim")) assertEquals(t, p.ruiOpens(p.anaSends(t)))
        assertFailsWith<PgpError> { p.anaSends("x".repeat(ConversaPrivada.MAX_TEXT + 1)) }
    }

    @Test
    fun eachMessageOpensOnlyOnce() {
        val p = Par()
        val m1 = p.anaSends("um")
        assertEquals("um", p.ruiOpens(m1))
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, m1), "a primeira (começo da conversa) repetida")
        val m2 = p.anaSends("dois")
        val m3 = p.anaSends("três")
        assertEquals("três", p.ruiOpens(m3))
        assertEquals("dois", p.ruiOpens(m2), "a atrasada abre (chave saltada)")
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, m2), "a atrasada repetida")
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, m3))
        val r1 = p.ruiSends("resposta")
        assertEquals("resposta", p.anaOpens(r1))
        assertNull(ConversaPrivada.decrypt(p.a, secret, ana, r1), "a resposta repetida")
        // E mesmo depois de muitas trocas, as primeiras continuam a não abrir.
        repeat(5) { assertNotNull(p.ruiOpens(p.anaSends("a$it"))); assertNotNull(p.anaOpens(p.ruiSends("r$it"))) }
        for (m in listOf(m1, m2, m3)) assertNull(ConversaPrivada.decrypt(p.r, secret, rui, m))
        assertNull(ConversaPrivada.decrypt(p.a, secret, ana, r1))
    }

    @Test
    fun outOfOrderAndLostMessagesStillOpen() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        assertNotNull(p.anaOpens(p.ruiSends("olá")))
        val ms = (0 until 8).map { p.anaSends("m$it") }
        val rnd = Random(9)
        val order = ms.indices.shuffled(rnd)
        for (i in order.filter { it != 5 }) { // a 5 perdeu-se
            val o = assertNotNull(ConversaPrivada.decrypt(p.r, secret, rui, ms[i]), "m$i")
            assertEquals("m$i", o.texto)
            p.r = o.estado
        }
        // O Rui responde, a Ana responde: a catraca DH andou, e a 5 (da corrente antiga) ainda abre.
        assertNotNull(p.anaOpens(p.ruiSends("r")))
        val novas = (0 until 3).map { p.anaSends("n$it") }
        assertEquals("n2", p.ruiOpens(novas[2]))
        val late = assertNotNull(ConversaPrivada.decrypt(p.r, secret, rui, ms[5]), "a perdida, já de outra corrente")
        assertTrue(late.atrasada)
        p.r = late.estado
        assertEquals("n0", p.ruiOpens(novas[0]))
        assertEquals("n1", p.ruiOpens(novas[1]))
    }

    @Test
    fun tooManySkippedMessagesAreRefused() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        assertNotNull(p.anaOpens(p.ruiSends("olá")))
        val ms = (0..ConversaPrivada.MAX_SKIP + 1).map { p.anaSends("m$it") }
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, ms[ConversaPrivada.MAX_SKIP + 1]), "saltar ${ConversaPrivada.MAX_SKIP + 1}")
        assertEquals("m${ConversaPrivada.MAX_SKIP}", p.ruiOpens(ms[ConversaPrivada.MAX_SKIP]), "saltar ${ConversaPrivada.MAX_SKIP}")
        assertEquals("m0", p.ruiOpens(ms[0]))
        // As chaves saltadas guardadas nunca passam do máximo.
        var a = ConversaPrivada.start(secret, rui)
        var r: ConversaPrivada.Estado? = null
        repeat(8) { round ->
            val burst = (0..ConversaPrivada.MAX_SKIP).map { ConversaPrivada.encrypt(a, "x") }
            r = ConversaPrivada.decrypt(r, secret, rui, burst.last())!!.estado // salta as outras
            assertTrue(r!!.skipped.size <= ConversaPrivada.MAX_STORED, "volta $round: ${r!!.skipped.size}")
            a = ConversaPrivada.decrypt(a, secret, ana, ConversaPrivada.encrypt(r!!, "ok"))!!.estado
        }
    }

    /** Qualquer bit mudado é recusado, e a mensagem verdadeira abre depois (o estado não mudou). */
    @Test
    fun tamperedMessagesAreRefusedAndChangeNothing() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        assertNotNull(p.anaOpens(p.ruiSends("olá")))
        val m = p.anaSends("Chego às 8.")
        val before = p.r!!.encode()
        for (bit in 0 until m.size * 8) {
            val t = m.copyOf()
            t[bit / 8] = (t[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            assertNull(ConversaPrivada.decrypt(p.r, secret, rui, t), "bit $bit")
        }
        for (cut in listOf(1, 16, m.size - 37, m.size - 1)) assertNull(ConversaPrivada.decrypt(p.r, secret, rui, m.copyOf(m.size - cut)), "-$cut")
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, m + byteArrayOf(0)), "+1")
        assertContentEquals(before, p.r!!.encode(), "o estado dado nunca muda")
        assertEquals("Chego às 8.", p.ruiOpens(m))
    }

    /** Chaves X25519 de ordem baixa (segredo nulo) no cabeçalho: recusadas sem exceção. */
    @Test
    fun lowOrderKeysAreRefused() {
        val p = Par()
        val m = p.anaSends("olá")
        val bad = listOf(
            ByteArray(32),
            ByteArray(32).also { it[0] = 1 },
            hex("e0eb7a7c3b41b8ae1656e3faf19fc46ada098deb9c32b1fd866205165f49b800"),
            hex("5f9c95bca3508c24b1d0b1559c83ef5b04445cc4581c8e86d8224eddd09f1157"),
            hex("ecffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f"),
        )
        for (k in bad) {
            val t = m.copyOf()
            k.copyInto(t, 1)
            assertNull(ConversaPrivada.decrypt(null, secret, rui, t), k.joinToString("") { "%02x".format(it) })
            assertNull(ConversaPrivada.decrypt(p.r, secret, rui, t))
        }
    }

    /**
     * Quem roubou o estado da Ana e escreve como o Rui com uma chave de ordem baixa (o segredo X25519
     * dava zero, conhecido) conseguiria que a Ana tirasse dela as chaves seguintes, que ele saberia
     * calcular: a cura nunca chegava. A mensagem forjada tem de ser recusada.
     */
    @Test
    fun aStolenStateCannotForceKnownKeysWithALowOrderKey() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        assertNotNull(p.anaOpens(p.ruiSends("olá")))
        val roubado = ConversaPrivada.Estado.decode(p.a!!.encode())!!
        fun hkdf(ikm: ByteArray, salt: ByteArray, info: String, n: Int) =
            ByteArray(n).also { HKDFBytesGenerator(SHA256Digest()).apply { init(HKDFParameters(ikm, salt, info.toByteArray())) }.generateBytes(it, 0, n) }
        fun hmac(k: ByteArray, d: ByteArray) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(k, "HmacSHA256")); doFinal(d) }
        val baixa = hex("e0eb7a7c3b41b8ae1656e3faf19fc46ada098deb9c32b1fd866205165f49b800")
        // O que a Ana calcularia se aceitasse a chave: a raiz e a corrente a partir de um segredo a zeros.
        val ck = hkdf(ByteArray(32), roubado.rk, "Reczi conversa v1 / catraca", 64).copyOfRange(32, 64)
        val keys = hkdf(hmac(ck, byteArrayOf(1)), ByteArray(32), "Reczi conversa v1 / mensagem", 64)
        val header = byteArrayOf(1) + baixa + byteArrayOf(0, 0, 0, 0)
        val inner = Quinas.seal(keys.copyOfRange(32, 64), ByteArray(16), "sou o Rui".toByteArray())
        val c = ChaCha20Poly1305().apply { init(true, AEADParameters(KeyParameter(keys.copyOfRange(0, 32)), 128, ByteArray(12), header)) }
        val forjada = header + ByteArray(c.getOutputSize(inner.size)).also { c.doFinal(it, c.processBytes(inner, 0, inner.size, it, 0)) }
        assertNull(ConversaPrivada.decrypt(p.a, secret, ana, forjada), "a chave de ordem baixa é recusada")
        // E a conversa segue.
        assertEquals("ainda cá estou", p.ruiOpens(p.anaSends("ainda cá estou")))
    }

    // -----------------------------------------------------------------------------------------
    // Os três ataques de 2026 ao Double Ratchet (Cheval, Jacomme e Richards, "Automated formal
    // analysis of Signal's Double Ratchet: attacks, fixes and security proofs", IEEE S&P 2026), um a
    // um, contra a conversa privada. Nenhum passa aqui (ver pesquisa/ESTADO_DA_ARTE.md).

    /**
     * 1. A corrente vazia (o ataque à especificação): quem começa ainda não tem corrente de receção.
     *    Se a app tirasse chaves de uma corrente vazia (um valor por omissão), quem escrevesse com essa
     *    chave conhecida passava pelo contacto. A especificação passou a dizer que tirar chaves de uma
     *    corrente vazia tem de falhar; aqui falha.
     */
    @Test
    fun theEmptyChainAttackIsRefused() {
        val p = Par()
        val m1 = p.anaSends("começo") // a Ana começou: ainda não tem corrente de receção
        assertNull(p.a!!.ckr)
        val header = byteArrayOf(1) + p.a!!.dhr!! + byteArrayOf(0, 0, 0, 0) // a chave que a Ana espera do Rui
        for (mk in listOf(mac(ByteArray(32), byteArrayOf(1)), ByteArray(32))) {
            assertNull(ConversaPrivada.decrypt(p.a, secret, ana, header + forge(mk, header, "sou o Rui")), "corrente vazia")
        }
        // E a conversa segue.
        assertEquals("começo", p.ruiOpens(m1))
        assertEquals("resposta", p.anaOpens(p.ruiSends("resposta")))
    }

    /**
     * 2. A repetição com a chave escrita de outra maneira (libsignal): o X25519 ignora o bit mais alto
     *    da chave pública, por isso a mesma chave tem duas escritas com o mesmo segredo. Na libsignal,
     *    uma primeira mensagem repetida com esse bit trocado passava pelo filtro das repetidas e abria
     *    outra vez. Aqui o cabeçalho inteiro, com a chave tal como vem escrita, é autenticado.
     */
    @Test
    fun aReplayWithTheKeyWrittenDifferentlyIsRefused() {
        val p = Par()
        val m1 = p.anaSends("começo")
        assertEquals("começo", p.ruiOpens(m1))
        val mexida = m1.copyOf().also { it[32] = (it[32].toInt() xor 0x80).toByte() } // o bit 255 da chave
        // A premissa do ataque: as duas escritas dão o mesmo segredo.
        val inicialRui = X25519PrivateKeyParameters(kdf(secret, "Reczi conversa v1".toByteArray(), "chave inicial / $rui", 32))
        assertContentEquals(x25519(inicialRui, m1.copyOfRange(1, 33)), x25519(inicialRui, mexida.copyOfRange(1, 33)))
        val before = p.r!!.encode()
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, mexida), "não abre outra vez")
        assertNull(ConversaPrivada.decrypt(null, secret, rui, mexida), "nem num telemóvel sem conversa")
        assertContentEquals(before, p.r!!.encode())
        assertEquals("segue", p.anaOpens(p.ruiSends("segue")))
    }

    /**
     * 3. O estado fraco (libsignal): uma mensagem com o cabeçalho de um começo novo, mas que só abria
     *    com a conversa que já existia, deixava guardado o estado novo, com uma chave de médio prazo
     *    que já devia ter sido apagada. Aqui um começo novo só fica se a mensagem abrir com ele, e o
     *    estado guardado nunca leva as chaves iniciais (essas saem do código).
     */
    @Test
    fun aHalfBuiltConversationIsNeverKept() {
        val p = Par()
        val m1 = p.anaSends("começo")
        assertNotNull(p.ruiOpens(m1))
        val aceite = p.r!!.encode()
        assertNotNull(p.anaOpens(p.ruiSends("resposta")))
        val m2 = p.anaSends("dois")
        val before = p.r!!.encode()
        // O corpo de uma mensagem da conversa que existe, com a chave de um começo (velho ou novo) no cabeçalho.
        for (k in listOf(m1.copyOfRange(1, 33), X25519PrivateKeyParameters(SecureRandom()).generatePublicKey().encoded)) {
            val t = m2.copyOf()
            k.copyInto(t, 1)
            assertNull(ConversaPrivada.decrypt(p.r, secret, rui, t))
        }
        assertContentEquals(before, p.r!!.encode())
        assertEquals("dois", p.ruiOpens(m2))
        // As chaves iniciais (privadas) nunca ficam no estado guardado, de nenhum dos lados.
        val iniciais = listOf(ana, rui).map { X25519PrivateKeyParameters(kdf(secret, "Reczi conversa v1".toByteArray(), "chave inicial / $it", 32)).encoded }
        for (e in listOf(aceite, p.a!!.encode(), p.r!!.encode(), ConversaPrivada.start(secret, rui).encode())) {
            for (k in iniciais) assertFalse(e.toList().windowed(32).any { it == k.toList() }, "o estado não guarda uma chave inicial")
        }
    }

    /**
     * Sigilo para trás: quem copia o telemóvel da Ana (o estado e o código) depois de uma troca não
     * abre as mensagens que já passaram, de nenhum dos lados, a não ser as do começo, antes da
     * primeira resposta (essas saem só do código: é o limite escrito no THREAT_MODEL.md).
     */
    @Test
    fun copyingThePhoneLaterDoesNotOpenOldMessages() {
        val p = Par()
        val m1 = p.anaSends("começo"); assertNotNull(p.ruiOpens(m1))
        val r1 = p.ruiSends("resposta 1"); assertNotNull(p.anaOpens(r1))
        val m2 = p.anaSends("dois"); assertNotNull(p.ruiOpens(m2))
        val r2 = p.ruiSends("resposta 2"); assertNotNull(p.anaOpens(r2))
        val m3 = p.anaSends("três"); assertNotNull(p.ruiOpens(m3))
        // O atacante tem tudo o que está no telemóvel da Ana: o estado e o código (logo, as duas chaves iniciais).
        val copia = p.a!!.encode()
        for (m in listOf(r1, r2)) assertNull(ConversaPrivada.decrypt(ConversaPrivada.Estado.decode(copia), secret, ana, m), "como a Ana")
        for (m in listOf(m2, m3)) assertNull(ConversaPrivada.decrypt(null, secret, rui, m), "como o Rui, só com o código")
        assertNull(ConversaPrivada.decrypt(ConversaPrivada.Estado.decode(copia), secret, rui, m2), "o estado da Ana a fazer de Rui")
        // O limite: a primeira mensagem (antes de haver resposta) sai do código.
        assertEquals("começo", ConversaPrivada.decrypt(null, secret, rui, m1)?.texto)
    }

    /**
     * Cura: quem copiou o estado da Ana (e só ouve, sem mexer) lê enquanto a conversa não der a
     * volta; depois de a Ana e o Rui trocarem chaves novas, deixa de ler.
     */
    @Test
    fun aStolenStateStopsWorkingAfterARoundTrip() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        assertNotNull(p.anaOpens(p.ruiSends("olá")))
        var espiao = ConversaPrivada.Estado.decode(p.a!!.encode())!!
        val m = p.anaSends("ainda se lê")
        assertNotNull(p.ruiOpens(m))
        val r = p.ruiSends("também se lê")
        assertEquals("também se lê", ConversaPrivada.decrypt(espiao, secret, ana, r)?.texto, "antes da volta")
        espiao = ConversaPrivada.decrypt(espiao, secret, ana, r)!!.estado
        assertNotNull(p.anaOpens(r))
        // A Ana responde com uma chave nova (que o espião não tem), o Rui também.
        assertNotNull(p.ruiOpens(p.anaSends("volta")))
        val depois = p.ruiSends("já não se lê")
        assertNull(ConversaPrivada.decrypt(espiao, secret, ana, depois), "depois da volta")
        assertEquals("já não se lê", p.anaOpens(depois))
    }

    /**
     * As duas pessoas começam ao mesmo tempo: fica a conversa com a chave de início menor, dos dois
     * lados, as mensagens de ambas abrem, e as seguintes seguem na conversa que ficou.
     */
    @Test
    fun bothStartingAtTheSameTimeEndsInOneConversation() {
        repeat(12) { round ->
            val a = ConversaPrivada.start(secret, rui)
            val r = ConversaPrivada.start(secret, ana)
            val ma = listOf(ConversaPrivada.encrypt(a, "ana 1"), ConversaPrivada.encrypt(a, "ana 2"))
            val mr = listOf(ConversaPrivada.encrypt(r, "rui 1"))
            val anaGetsRui = ConversaPrivada.decrypt(a, secret, ana, mr[0])!!
            val ruiGetsAna = ConversaPrivada.decrypt(r, secret, rui, ma[0])!!
            assertEquals("rui 1", anaGetsRui.texto)
            assertEquals("ana 1", ruiGetsAna.texto)
            assertTrue(anaGetsRui.paralela != ruiGetsAna.paralela, "volta $round: um e só um dos lados fica com a sua")
            var sa = anaGetsRui.estado
            var sr = ruiGetsAna.estado
            // A segunda da Ana (ainda da conversa dela) também abre no Rui.
            val o2 = ConversaPrivada.decrypt(sr, secret, rui, ma[1])!!
            assertEquals("ana 2", o2.texto)
            sr = o2.estado
            // Daqui em diante, uma conversa só.
            repeat(3) {
                val x = ConversaPrivada.decrypt(sr, secret, rui, ConversaPrivada.encrypt(sa, "a$it"))
                assertEquals("a$it", x?.texto, "volta $round, a$it"); sr = x!!.estado
                val y = ConversaPrivada.decrypt(sa, secret, ana, ConversaPrivada.encrypt(sr, "r$it"))
                assertEquals("r$it", y?.texto, "volta $round, r$it"); sa = y!!.estado
            }
            assertTrue(sa.confirmed && sr.confirmed)
            // E as do começo que não ficou, chegadas tarde, não estragam a conversa.
            val tarde = ConversaPrivada.decrypt(if (anaGetsRui.paralela) sa else sr, secret, if (anaGetsRui.paralela) ana else rui, if (anaGetsRui.paralela) mr[0] else ma[0])
            if (tarde != null) assertTrue(tarde.paralela)
        }
    }

    /** O Rui perde o telemóvel (ou restaura um backup, que não leva a conversa) e começa de novo. */
    @Test
    fun aRestartedConversationIsAdoptedAndTheOldOneEnds() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        assertNotNull(p.anaOpens(p.ruiSends("olá")))
        val velha = p.anaSends("da conversa velha")
        p.r = null // telemóvel novo
        val nova = p.ruiSends("telemóvel novo")
        val o = assertNotNull(ConversaPrivada.decrypt(p.a, secret, ana, nova))
        assertTrue(o.nova)
        p.a = o.estado
        assertEquals("certo", p.ruiOpens(p.anaSends("certo")))
        assertEquals("segue", p.anaOpens(p.ruiSends("segue")))
        assertNull(ConversaPrivada.decrypt(p.r, secret, rui, velha), "a da conversa velha já não abre no telemóvel novo")
        assertNull(ConversaPrivada.decrypt(p.a, secret, ana, nova), "o recomeço repetido")
    }

    @Test
    fun theWrongCodeOpensNothing() {
        val p = Par()
        val m = p.anaSends("olá")
        val other = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
        assertNull(ConversaPrivada.decrypt(null, other, rui, m))
        assertNull(ConversaPrivada.decrypt(null, secret, "C".repeat(40), m), "outra pessoa com o mesmo código (outra chave inicial)")
        assertNull(ConversaPrivada.decrypt(null, secret, ana, m), "a Ana não abre o que ela própria mandou")
        assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m))
        // Um estado de outro código não serve (e o dado nunca muda).
        val r = ConversaPrivada.decrypt(null, secret, rui, m)!!.estado
        assertFalse(ConversaPrivada.belongs(r, other))
        assertTrue(ConversaPrivada.belongs(r, secret))
    }

    @Test
    fun stateSurvivesEncodingAndBrokenStatesAreRefused() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        val ms = (0 until 4).map { p.anaSends("m$it") }
        assertNotNull(p.ruiOpens(ms[3])) // fica com chaves saltadas
        val enc = p.r!!.encode()
        val back = assertNotNull(ConversaPrivada.Estado.decode(enc))
        assertContentEquals(enc, back.encode())
        assertEquals("m1", ConversaPrivada.decrypt(back, secret, rui, ms[1])?.texto)
        val rnd = Random(4)
        repeat(300) {
            val t = enc.copyOf()
            when (it % 3) {
                0 -> t[rnd.nextInt(t.size)] = rnd.nextInt(256).toByte()
                1 -> return@repeat assertNull(ConversaPrivada.Estado.decode(t.copyOf(rnd.nextInt(t.size))), "cortado")
                else -> return@repeat assertNull(ConversaPrivada.Estado.decode(t + rnd.nextBytes(1 + rnd.nextInt(9))), "a mais")
            }
            ConversaPrivada.Estado.decode(t) // pode abrir ou não, mas nunca rebenta
        }
        for (junk in listOf(ByteArray(0), ByteArray(3), rnd.nextBytes(500))) assertNull(ConversaPrivada.Estado.decode(junk))
    }

    @Test
    fun hostileMessagesNeverBreakIt() {
        val p = Par()
        assertNotNull(p.ruiOpens(p.anaSends("olá")))
        val rnd = Random(13)
        val m = p.anaSends("olá")
        val cases = listOf(ByteArray(0), byteArrayOf(1), ByteArray(60), ByteArray(61) { 1 }, rnd.nextBytes(5000)) +
            (0 until 200).map { byteArrayOf(1) + rnd.nextBytes(36 + rnd.nextInt(200)) } +
            listOf(m.copyOf().also { it[33] = 0xff.toByte(); it[34] = 0xff.toByte() }, m.copyOf().also { it[35] = 0xff.toByte(); it[36] = 0xff.toByte() })
        val start = System.nanoTime()
        for (c in cases) {
            assertNull(ConversaPrivada.decrypt(p.r, secret, rui, c))
            assertNull(ConversaPrivada.decrypt(null, secret, rui, c))
        }
        assertTrue((System.nanoTime() - start) / 1_000_000 < 10_000)
    }

    /**
     * O formato: a primeira mensagem reconstruída aqui só com as peças (X25519, HKDF, HMAC,
     * ChaCha20-Poly1305 e a Quinas), e vetores conhecidos com uma fonte de acaso fixa.
     */
    @Test
    fun theFormatIsTheDocumentedOneAndNeverChanges() {
        ConversaPrivada.random = fixedRandom(1)
        val a = ConversaPrivada.start(secret, rui)
        val m = ConversaPrivada.encrypt(a, "Chego às 8.")
        val s1 = X25519PrivateKeyParameters(fixedRandom(1))

        fun hkdf(ikm: ByteArray, salt: ByteArray, info: String, n: Int) =
            ByteArray(n).also { HKDFBytesGenerator(SHA256Digest()).apply { init(HKDFParameters(ikm, salt, info.toByteArray())) }.generateBytes(it, 0, n) }
        fun hmac(k: ByteArray, d: ByteArray) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(k, "HmacSHA256")); doFinal(d) }
        fun dh(k: X25519PrivateKeyParameters, pub: ByteArray) = ByteArray(32).also { X25519Agreement().apply { init(k) }.calculateAgreement(X25519PublicKeyParameters(pub, 0), it, 0) }

        val root = hkdf(secret, "Reczi conversa v1".toByteArray(), "raiz", 32)
        val prekeyRui = X25519PrivateKeyParameters(hkdf(secret, "Reczi conversa v1".toByteArray(), "chave inicial / $rui", 32))
        val ck = hkdf(dh(s1, prekeyRui.generatePublicKey().encoded), root, "Reczi conversa v1 / catraca", 64).copyOfRange(32, 64)
        val mk = hmac(ck, byteArrayOf(1))
        val keys = hkdf(mk, ByteArray(32), "Reczi conversa v1 / mensagem", 64)
        val header = byteArrayOf(1) + s1.generatePublicKey().encoded + byteArrayOf(0, 0, 0, 0)
        val inner = Quinas.seal(keys.copyOfRange(32, 64), ByteArray(16), "Chego às 8.".toByteArray())
        val c = ChaCha20Poly1305().apply { init(true, AEADParameters(KeyParameter(keys.copyOfRange(0, 32)), 128, ByteArray(12), header)) }
        val out = ByteArray(c.getOutputSize(inner.size)).also { c.doFinal(it, c.processBytes(inner, 0, inner.size, it, 0)) }
        assertContentEquals(header + out, m)
        assertEquals(37 + "Chego às 8.".toByteArray().size + Quinas.TAG + 16, m.size, "cabeçalho + texto + etiquetas (Quinas e Poly1305)")

        // A resposta, com o acaso fixo do outro lado, e o selo de fora com nonce fixo.
        ConversaPrivada.random = fixedRandom(2)
        val o = ConversaPrivada.decrypt(null, secret, rui, m)!!
        val reply = ConversaPrivada.encrypt(o.estado, "Até já.")
        assertEquals(KAT_FIRST, sha(m))
        assertEquals(KAT_REPLY, sha(reply))
        assertEquals(KAT_SEAL, sha(Disguise.sealChatForTest(m, secret, ByteArray(12) { (200 + it).toByte() })))
        ConversaPrivada.random = SecureRandom()
        assertEquals("Até já.", ConversaPrivada.decrypt(a, secret, ana, reply)?.texto)
    }

    /** O selo da conversa: corpos desde 64 bytes, só abre com o código certo, e os outros formatos não o confundem. */
    @Test
    fun theChatSeal() {
        assertEquals(listOf(64, 64, 72, 80, 128, 144), listOf(1, 64, 65, 73, 121, 129).map { Disguise.bucket(it, 64) })
        val p = Par()
        val m = p.anaSends("Chego às 8.")
        val other = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
        for (style in listOf(Disguise.Style.Cancioneiro2, Disguise.Style.Cancioneiro, Disguise.Style.Code)) {
            val text = Disguise.hideChat(m, secret, style)
            val o = assertNotNull(Disguise.unsealChat(text, listOf(other, secret)), style.name)
            assertContentEquals(m, o.msg)
            assertEquals(1, o.secret)
            assertNull(Disguise.unsealChat(text, listOf(other)))
            assertNull(Disguise.unseal(text, listOf(secret, other)), "não é um disfarce de PGP")
            if (style != Disguise.Style.Code) {
                assertNotNull(o.answering)
                println("conversa em poema, \"Chego às 8.\": ${text.lines().count { it.isNotBlank() } - 1} versos")
            } else println("conversa em código: ${text.length} caracteres")
        }
        assertFailsWith<PgpError> { Disguise.hideChat(m, secret, Disguise.Style.Poem) }
        // Um disfarce de PGP com o mesmo código não abre como conversa.
        val pgp = Pgp.dearmor(Pgp.encrypt("x", listOf(Pgp.certificateOf(Pgp.generate("Ana", "ana@exemplo.pt", "cavalo bateria agrafo correto".toCharArray()))), null, null))
        for (st in listOf(Disguise.Style.Cancioneiro2, Disguise.Style.Cancioneiro, Disguise.Style.Code)) {
            assertNull(Disguise.unsealChat(Disguise.hide(pgp, st, secret), listOf(secret)))
        }
    }

    /**
     * Pelo cofre: a Ana e o Rui com o mesmo código, em poema e em código, e o que acontece ao estado.
     * 1.9: as chaves de teste são Curve25519, por isso a conversa é da versão 2 (ConversaV2Test):
     * começar, abrir o começo e abrir a primeira resposta pedem primeiro a palavra-passe ([ChatKeyNeeded]).
     */
    @Test
    fun throughTheVault() {
        val pass = "cavalo bateria agrafo correto".toCharArray()
        /** [f] sem palavra-passe pede-a (com [starting] certo); com ela, segue. */
        fun <T> comChave(starting: Boolean, f: (CharArray?) -> T): T {
            val e = assertFailsWith<ChatKeyNeeded> { f(null) }
            assertEquals(starting, e.starting)
            return f(pass.copyOf())
        }
        val anaKey = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val ruiKey = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val anaStore = MemoryStore()
        val va = Vault(anaStore).apply { addMyKey(anaKey); importContacts(listOf(Pgp.certificateOf(ruiKey))) }
        val vr = Vault(MemoryStore()).apply { addMyKey(ruiKey); importContacts(listOf(Pgp.certificateOf(anaKey))) }
        val af = Pgp.fingerprint(anaKey)
        val rf = Pgp.fingerprint(ruiKey)
        assertFalse(va.canChat(rf, af))
        assertFailsWith<PgpError> { va.chatSend(rf, af, "olá", Disguise.Style.Code) }
        val phrase = "palavras muito secretas combinadas em pessoa".toCharArray()
        va.setCode(rf, phrase.copyOf())
        vr.setCode(af, phrase.copyOf())
        assertTrue(va.canChat(rf, af))

        val ida = comChave(true) { va.chatSend(rf, af, "Chego às 8.", Disguise.Style.Cancioneiro, passphrase = it) }
        val r1 = assertNotNull(comChave(false) { vr.chatReceive(ida, it) })
        assertEquals(2, r1.version)
        assertEquals("Chego às 8.", r1.text)
        assertEquals(af, r1.contactFpr)
        assertEquals(rf, r1.myFpr)
        assertTrue(r1.started)
        assertNotNull(r1.answering)
        val reaberta = assertFailsWith<PgpError>("abre uma vez") { vr.chatReceive(ida) }
        assertTrue(reaberta !is ChatKeyNeeded && "já foi aberta" in reaberta.message.orEmpty(), "reabrir não pede a palavra-passe: ${reaberta.message}")
        val volta = vr.chatSend(af, rf, "Até já.", Disguise.Style.Cancioneiro, r1.answering)
        assertTrue(volta.lines().drop(2).first() in Cancioneiro.DESAFIO, "a resposta em desgarrada")
        assertEquals("Até já.", comChave(false) { va.chatReceive(volta, it) }?.text)
        val codigo = va.chatSend(rf, af, "em código", Disguise.Style.Code)
        assertEquals("em código", vr.chatReceive(codigo)?.text)
        // Duas seguidas, sem resposta pelo meio: cada envio guarda o estado, cada uma tem a sua chave.
        val uma = va.chatSend(rf, af, "uma", Disguise.Style.Code)
        val duas = va.chatSend(rf, af, "duas", Disguise.Style.Code)
        assertEquals("uma", vr.chatReceive(uma)?.text)
        assertEquals("duas", vr.chatReceive(duas)?.text)

        // O que não é conversa: null (segue para o PGP). Um poema de PGP com o código também.
        assertNull(vr.chatReceive("Olá, tudo bem?"))
        va.setVerified(rf, true)
        val poemaPgp = va.disguise(va.encrypt("pgp", listOf(rf), af, true, pass, hideRecipients = true), Disguise.Style.Cancioneiro, rf, af)
        assertNull(vr.chatReceive(poemaPgp), "um poema de PGP com o código não é conversa")

        // O estado nunca vai no backup; restaurado noutro telemóvel, a conversa recomeça e segue.
        assertTrue(va.hasChat(rf))
        val backup = va.exportBackup(pass)
        assertTrue(Backup.open(backup, pass).keys.none { it.startsWith("chat-") })
        val novo = Vault(MemoryStore()).apply { importBackup(backup, pass) }
        assertFalse(novo.hasChat(rf))
        val recomeco = comChave(true) { novo.chatSend(rf, af, "telemóvel novo", Disguise.Style.Code, passphrase = it) }
        val r2 = assertNotNull(comChave(false) { vr.chatReceive(recomeco, it) })
        assertTrue(r2.started)
        val ok = vr.chatSend(af, rf, "ok", Disguise.Style.Code)
        assertEquals("ok", comChave(false) { novo.chatReceive(ok, it) }?.text)

        // Mudar o código, apagar o código ou o contacto apaga a conversa.
        va.setCode(rf, "outra frase combinada noutro dia".toCharArray())
        assertFalse(va.hasChat(rf))
        comChave(true) { va.chatSend(rf, af, "x", Disguise.Style.Code, passphrase = it) }
        assertTrue(va.hasChat(rf))
        va.clearCode(rf)
        assertFalse(va.hasChat(rf))
        vr.deleteContact(af)
        assertFalse(vr.hasChat(af))
        // Um estado estragado no cofre não impede de começar outra.
        va.setCode(rf, phrase.copyOf())
        anaStore.write("chat-$rf", byteArrayOf(1, 2, 3))
        va.clearCache()
        assertNotNull(comChave(true) { va.chatSend(rf, af, "de novo", Disguise.Style.Code, passphrase = it) })
    }

    private fun fixedRandom(seed: Int) = object : SecureRandom() {
        val r = Random(seed)
        override fun nextBytes(bytes: ByteArray) { r.nextBytes(bytes) }
    }

    private fun kdf(ikm: ByteArray, salt: ByteArray, info: String, n: Int) =
        ByteArray(n).also { HKDFBytesGenerator(SHA256Digest()).apply { init(HKDFParameters(ikm, salt, info.toByteArray())) }.generateBytes(it, 0, n) }

    private fun mac(k: ByteArray, d: ByteArray) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(k, "HmacSHA256")); doFinal(d) }

    private fun x25519(k: X25519PrivateKeyParameters, pub: ByteArray) =
        ByteArray(32).also { X25519Agreement().apply { init(k) }.calculateAgreement(X25519PublicKeyParameters(pub, 0), it, 0) }

    /** O corpo de uma mensagem fechado com a chave de mensagem [mk], como a app o faria (para forjar). */
    private fun forge(mk: ByteArray, header: ByteArray, text: String): ByteArray {
        val keys = kdf(mk, ByteArray(32), "Reczi conversa v1 / mensagem", 64)
        val inner = Quinas.seal(keys.copyOfRange(32, 64), ByteArray(16), text.toByteArray())
        val c = ChaCha20Poly1305().apply { init(true, AEADParameters(KeyParameter(keys.copyOfRange(0, 32)), 128, ByteArray(12), header)) }
        return ByteArray(c.getOutputSize(inner.size)).also { c.doFinal(it, c.processBytes(inner, 0, inner.size, it, 0)) }
    }

    private fun sha(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    private companion object {
        /** A primeira mensagem, a resposta (cada lado com o seu acaso fixo) e o selo de fora com nonce fixo. */
        const val KAT_FIRST = "79a32b780c039cf52e1845a0f11ebf8f8b07b3dfec1a4c82158a47d19e883be1"
        const val KAT_REPLY = "2a8371ed24cbb2c30318a95a3b4643d5212afb99c0e6756d2db016652f5248e6"
        const val KAT_SEAL = "d265a7d68087a85c67ba0945aa6d97a25e1135bdee75ed43b5bc5ebf7c35a79f"
    }
}
