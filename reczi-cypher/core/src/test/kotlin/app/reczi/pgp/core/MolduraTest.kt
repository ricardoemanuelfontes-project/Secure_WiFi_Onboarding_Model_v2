package app.reczi.pgp.core

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.6: a [Moldura] (os bytes fixos do PGP saem antes do disfarce) e o formato v4 do disfarce
 * (nonce de 12 bytes). O PGP que sai ao abrir tem de ser exatamente o que entrou.
 */
class MolduraTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass)
    private val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)
    private val anaC = Pgp.certificateOf(ana)
    private val ruiC = Pgp.certificateOf(rui)
    private val rnd = Random(16)

    private fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); parts.forEach { update(it) }; doFinal() }

    private fun chacha(key: ByteArray, data: ByteArray): ByteArray {
        val e = org.bouncycastle.crypto.engines.ChaCha7539Engine()
        e.init(true, org.bouncycastle.crypto.params.ParametersWithIV(org.bouncycastle.crypto.params.KeyParameter(key), ByteArray(12)))
        return ByteArray(data.size).also { e.processBytes(data, 0, data.size, it, 0) }
    }

    private fun sha(label: String) = MessageDigest.getInstance("SHA-256").digest("Reczi cypher / disfarce v1 / $label".toByteArray())
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    private fun message(text: String, to: List<org.bouncycastle.openpgp.PGPPublicKeyRing>, signed: Boolean, hide: Boolean = true) =
        Pgp.dearmor(Pgp.encrypt(text, to, if (signed) ana else null, if (signed) pass else null, hideRecipients = hide))

    @Test
    fun realMessagesComeBackByteForByteAndShorter() {
        val normal = message("Chego às 8.", listOf(anaC, ruiC), signed = true)
        val compact = message("Chego às 8.", listOf(ruiC), signed = false)
        val longer = message("Amanhã não posso, fica para sexta? ".repeat(8), listOf(anaC, ruiC), signed = true)
        for ((name, m, saved) in listOf(Triple("normal", normal, 34), Triple("compacta", compact, 18), Triple("comprida", longer, 35))) {
            val p = Moldura.pack(m)
            assertContentEquals(m, Moldura.unpack(p), name)
            assertEquals(m.size - saved, p.size, "$name: poupa $saved bytes")
        }
        // O que não se consegue repor exatamente fica como está (1 byte a mais), e volta igual.
        val rsa = Pgp.generate("Rita", "rita@exemplo.pt", pass, rsa = true)
        val big = ByteArray(30_000).also { rnd.nextBytes(it) }
        val others = listOf(
            message("Chego às 8.", listOf(Pgp.certificateOf(rsa)), signed = false),
            message(Base64.getEncoder().encodeToString(big), listOf(ruiC), signed = false), // tamanhos por partes
            message("Chego às 8.", listOf(anaC, ruiC), signed = true, hide = false), // ids visíveis
            Pgp.dearmor(Pgp.armor(anaC)), // uma chave pública
            ByteArray(0), byteArrayOf(0), byteArrayOf(0xC1.toByte()), big,
        )
        for (m in others) {
            val p = Moldura.pack(m)
            assertContentEquals(m, Moldura.unpack(p))
            assertTrue(p.size <= m.size + 1)
        }
        // A grande perde só as cópias da chave de sessão (o SEIPD por partes fica como está).
        val bigMsg = others[1]
        assertEquals(bigMsg.size - 16 + 1, Moldura.pack(bigMsg).size)
    }

    /** O formato da Moldura, escrito aqui à mão a partir da descrição (não da implementação). */
    @Test
    fun formatIsExactlyAsDocumented() {
        val point = List(2) { ByteArray(32) { b -> (b * 3 + it).toByte() } }
        val wrapped = List(2) { ByteArray(48) { b -> (b * 5 + it).toByte() } }
        val seipdBody = ByteArray(250) { (it * 7).toByte() }
        val head = byteArrayOf(0xC1.toByte(), 0x5E, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0x12, 1, 7, 0x40)
        val pkesk = (0..1).map { head + point[it] + byteArrayOf(0x30) + wrapped[it] }
        val len = 251 // versão + corpo
        val seipd = byteArrayOf(0xD2.toByte(), (((len - 192) shr 8) + 192).toByte(), ((len - 192) and 0xff).toByte(), 1) + seipdBody
        val pgp = pkesk[0] + pkesk[1] + seipd
        val expected = byteArrayOf(0x82.toByte()) + point[0] + wrapped[0] + point[1] + wrapped[1] + seipdBody
        assertContentEquals(expected, Moldura.pack(pgp))
        assertContentEquals(pgp, Moldura.unpack(expected))
    }

    /** Lixo à entrada: nunca rebenta, e o que devolve tem um tamanho limitado. */
    @Test
    fun hostileInputNeverBreaksUnpack() {
        repeat(20_000) {
            val n = rnd.nextInt(0, 400)
            val b = ByteArray(n).also { rnd.nextBytes(it) }
            if (n > 0 && rnd.nextBoolean()) b[0] = (b[0].toInt() or 0x7f).toByte() // muitos PKESK pedidos
            val out = Moldura.unpack(b)
            if (out != null) assertTrue(out.size <= b.size + 127 * 16 + 6)
        }
        assertNull(Moldura.unpack(ByteArray(0)))
        assertNull(Moldura.unpack(byteArrayOf(5) + ByteArray(399)), "diz ter 5 PKESK e só traz 399 bytes")
    }

    // ------------------------------------------------------------------ o disfarce v4

    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())

    /** Uma mensagem "PGP" sintética e fixa, para os vetores conhecidos. */
    private val fake: ByteArray = run {
        val head = byteArrayOf(0xC1.toByte(), 0x5E, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0x12, 1, 7, 0x40)
        val pk = ByteArray(32) { it.toByte() } + byteArrayOf(0x30) + ByteArray(48) { (it + 100).toByte() }
        val body = ByteArray(150) { (it * 11 + 1).toByte() }
        head + pk + head + pk + byteArrayOf(0xD2.toByte(), 151.toByte(), 1) + body
    }
    private val nonce = ByteArray(12) { (200 + it).toByte() }

    /**
     * Vetores do formato v4. Se falharem, o formato mudou e as mensagens já enviadas deixam de abrir:
     * não se "corrige" o teste, desfaz-se a mudança.
     */
    @Test
    fun v4KnownAnswersNeverChange() {
        val fixed = Disguise.sealForTest(fake, null, nonce)
        val coded = Disguise.sealForTest(fake, secret, nonce)
        assertEquals(KAT_FIXED, hex(MessageDigest.getInstance("SHA-256").digest(fixed)))
        assertEquals(KAT_CODE, hex(MessageDigest.getInstance("SHA-256").digest(coded)))

        // E a mesma coisa reconstruída aqui com as peças (ChaCha20, HMAC, Quinas, Moldura).
        val framed = Moldura.pack(fake)
        val fb = chacha(hmac(sha("enc v4 chacha20"), nonce), framed)
        assertContentEquals(nonce + fb + hmac(sha("mac v4 moldura"), nonce, fb).copyOf(4), fixed)
        val q = Quinas.seal(hmac(secret, "enc v4 quinas".toByteArray()), nonce.copyOf(16), framed)
        val cb = chacha(hmac(hmac(secret, "enc v4 chacha20".toByteArray()), nonce), q)
        assertContentEquals(nonce + cb + hmac(hmac(secret, "mac v4 quinas moldura".toByteArray()), nonce, cb).copyOf(4), coded)

        val code = Base64.getUrlEncoder().withoutPadding()
        assertContentEquals(fake, Disguise.reveal(code.encodeToString(fixed)))
        assertContentEquals(fake, Disguise.revealWith(code.encodeToString(coded), listOf(secret))?.first)
    }

    /** As mensagens sem código de antes da 1.6 (AES-CTR, nonce de 16) continuam a abrir. */
    @Test
    fun fixedKeyMessagesFromBeforeStillOpen() {
        val pgp = message("Chego às 8.", listOf(anaC, ruiC), signed = true)
        val n = ByteArray(16).also { rnd.nextBytes(it) }
        val body = Cipher.getInstance("AES/CTR/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(sha("enc"), "AES"), IvParameterSpec(n)); doFinal(pgp)
        }
        val old = Base64.getUrlEncoder().withoutPadding().encodeToString(n + body + hmac(sha("mac"), n, body).copyOf(4))
        assertContentEquals(pgp, Disguise.reveal(old))
        // E as novas são 38 bytes mais curtas (34 da Moldura, 4 do nonce).
        val now = Base64.getUrlDecoder().decode(Disguise.hide(pgp, Disguise.Style.Code))
        assertEquals(16 + pgp.size + 4 - 38, now.size)
    }

    /** O disfarce v4 continua a abrir em todos os estilos, com e sem código, e decifra. */
    @Test
    fun v4OpensInEveryStyleAndDecrypts() {
        val v = Vault(MemoryStore()).apply { addMyKey(rui) }
        val armored = Pgp.encrypt("Olá Rui, chego às 8.", listOf(ruiC), ana, pass, hideRecipients = true)
        val pgp = Pgp.dearmor(armored)
        for (style in Disguise.Style.entries) for (s in listOf(null, secret)) {
            val text = Disguise.hide(pgp, style, s)
            val back = assertNotNull(Disguise.revealWith(text, listOfNotNull(s)), "$style ${s != null}").first
            assertContentEquals(pgp, back, "$style")
        }
        val text = Disguise.hide(pgp, Disguise.Style.Chronicle)
        assertEquals("Olá Rui, chego às 8.", v.decrypt(text, pass).text)
    }

    private companion object {
        const val KAT_FIXED = "9241e77b87ec47c46fed6bed6588d4a8e67cdd2b00b174c52a79c4478028f971"
        const val KAT_CODE = "d8f926f73c3959d55c92ec146150b922620cb45d2e2b85e4c93887c326b216cf"
    }
}
