package app.reczi.pgp.core

import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.5: a Quinas ([Quinas]), a cifra própria do Reczi cypher, primeira camada do disfarce com código
 * secreto, por dentro do ChaCha20 e do HMAC. Verifica-se que dá os mesmos bytes que o protótipo em
 * Python, que recusa qualquer alteração, e que é só uma camada a mais: sem ela, o ChaCha20 continua
 * a esconder tudo.
 */
class QuinasTest {
    private val rnd = Random(20261215)
    private fun bytes(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }
    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

    private fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            parts.forEach { update(it) }
            doFinal()
        }

    private fun chacha(key: ByteArray, data: ByteArray): ByteArray {
        val e = org.bouncycastle.crypto.engines.ChaCha7539Engine()
        e.init(true, org.bouncycastle.crypto.params.ParametersWithIV(org.bouncycastle.crypto.params.KeyParameter(key), ByteArray(12)))
        return ByteArray(data.size).also { e.processBytes(data, 0, data.size, it, 0) }
    }

    private val katKey = ByteArray(32) { it.toByte() }
    private val katNonce = ByteArray(16) { (100 + it).toByte() }
    private fun katMsg(n: Int) = ByteArray(n) { ((it * 7 + 3) % 256).toByte() }

    /**
     * Vetores conhecidos, tirados do protótipo `pesquisa/cifras/quinas.py` (uma implementação
     * independente). Se este teste falhar, a cifra mudou e as mensagens já enviadas deixam de abrir:
     * não se "corrige" o teste, desfaz-se a mudança.
     */
    @Test
    fun knownAnswersNeverChange() {
        for ((n, want) in KAT) assertEquals(want, hex(Quinas.seal(katKey, katNonce, katMsg(n))), "$n bytes")
        val s = IntArray(24)
        val inicio = MessageDigest.getInstance("SHA-256").run {
            update("Quinas: Ourique, 1139".toByteArray()); update(ByteArray(4)); digest()
        }
        assertEquals("a5b179e4", hex(inicio.copyOf(4)))
        // A permutação sozinha, a partir do estado inicial (as 24 constantes de "Ourique").
        val start = (0 until 3).flatMap { c ->
            val h = MessageDigest.getInstance("SHA-256").run {
                update("Quinas: Ourique, 1139".toByteArray()); update(byteArrayOf(0, 0, 0, c.toByte())); digest()
            }
            (0 until 8).map { j -> java.nio.ByteBuffer.wrap(h, 4 * j, 4).int }
        }
        start.toIntArray().copyInto(s)
        Quinas.permute(s)
        assertEquals(KAT_PERM, s.joinToString("") { "%08x".format(it) })
        val big = Quinas.seal(katKey, katNonce, katMsg(1000))
        assertEquals(KAT_SHA1000, hex(MessageDigest.getInstance("SHA-256").digest(big)))
    }

    @Test
    fun sealsAndOpensEveryLengthWithExactSize() {
        for (n in (0..100) + listOf(255, 256, 257, 1000, 4096)) {
            val k = bytes(32)
            val nonce = bytes(16)
            val m = bytes(n)
            val c = Quinas.seal(k, nonce, m)
            assertEquals(n + Quinas.TAG, c.size, "tamanho exato + etiqueta")
            assertContentEquals(m, Quinas.open(k, nonce, c), "$n bytes")
        }
    }

    @Test
    fun anyChangeIsRefused() {
        val k = bytes(32)
        val nonce = bytes(16)
        val m = bytes(70)
        val c = Quinas.seal(k, nonce, m)
        for (bit in 0 until c.size * 8) {
            val bad = c.copyOf()
            bad[bit / 8] = (bad[bit / 8].toInt() xor (1 shl (bit % 8))).toByte()
            assertNull(Quinas.open(k, nonce, bad), "bit $bit")
        }
        assertNull(Quinas.open(k, nonce, c.copyOfRange(0, 69) + c.copyOfRange(70, c.size)), "cortar 1 byte")
        assertNull(Quinas.open(k, nonce, c.copyOfRange(0, 70) + byteArrayOf(0) + c.copyOfRange(70, c.size)), "acrescentar 1 byte")
        assertNull(Quinas.open(k, nonce, c.copyOfRange(32, 64) + c.copyOfRange(0, 32) + c.copyOfRange(64, c.size)), "trocar blocos")
        assertNull(Quinas.open(bytes(32), nonce, c), "outra chave")
        assertNull(Quinas.open(k, bytes(16), c), "outro nonce")
        assertNull(Quinas.open(k, nonce, ByteArray(3)), "curta demais")
    }

    @Test
    fun avalanche() {
        repeat(40) {
            val k = bytes(32)
            val nonce = bytes(16)
            val m = ByteArray(64)
            val base = Quinas.seal(k, nonce, m)
            val k2 = k.copyOf().also { val i = rnd.nextInt(32); it[i] = (it[i].toInt() xor (1 shl rnd.nextInt(8))).toByte() }
            assertDiffersAboutHalf(base, Quinas.seal(k2, nonce, m))
            val n2 = nonce.copyOf().also { val i = rnd.nextInt(16); it[i] = (it[i].toInt() xor (1 shl rnd.nextInt(8))).toByte() }
            assertDiffersAboutHalf(base, Quinas.seal(k, n2, m))
        }
    }

    @Test
    fun streamLooksRandom() {
        val k = bytes(32)
        val out = java.io.ByteArrayOutputStream()
        repeat(512) { out.write(Quinas.seal(k, bytes(16), ByteArray(256)), 0, 256) }
        val s = out.toByteArray()
        val counts = IntArray(256)
        s.forEach { counts[it.toInt() and 0xff]++ }
        val e = s.size / 256.0
        val z = (counts.sumOf { (it - e) * (it - e) / e } - 255) / Math.sqrt(2.0 * 255)
        assertTrue(Math.abs(z) < 5, "bytes: z = $z")
        val ones = s.sumOf { Integer.bitCount(it.toInt() and 0xff) }
        val bits = s.size * 8.0
        assertTrue(Math.abs(ones - bits / 2) < 5 * Math.sqrt(bits) / 2, "bits a 1: $ones de $bits")
    }

    private fun assertDiffersAboutHalf(a: ByteArray, b: ByteArray) {
        val diff = a.indices.sumOf { Integer.bitCount((a[it].toInt() xor b[it].toInt()) and 0xff) }
        val bits = a.size * 8.0
        assertTrue(Math.abs(diff - bits / 2) < 5 * Math.sqrt(bits) / 2, "bits diferentes: $diff de $bits")
    }

    // ---- No disfarce ----

    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())
    private val pgp = Pgp.dearmor(Pgp.armor(Pgp.certificateOf(Pgp.generate("Ana", "ana@exemplo.pt", "cavalo bateria agrafo".toCharArray()))))

    private fun raw(text: String) = Base64.getUrlDecoder().decode(text)

    @Test
    fun secretCodeUsesQuinasInEveryStyle() {
        for (style in Disguise.Style.entries) {
            val text = Disguise.hide(pgp, style, secret)
            val opened = assertNotNull(Disguise.revealWith(text, listOf(secret)), "$style")
            assertContentEquals(pgp, opened.first)
            assertEquals(0, opened.second)
            assertNull(Disguise.reveal(text), "$style: sem o código, nem com a app")
            val other = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
            assertNull(Disguise.revealWith(text, listOf(other)), "$style: com outro código não abre")
        }
        // Sem código, o disfarce é o de sempre (chave fixa, sem Quinas: seria inútil com uma chave pública).
        val plain = raw(Disguise.hide(pgp, Disguise.Style.Code))
        assertEquals(16 + pgp.size + 4, plain.size)
        assertContentEquals(pgp, Disguise.reveal(Disguise.hide(pgp, Disguise.Style.Code)))
    }

    /**
     * O mais importante: a Quinas é uma camada a MAIS. Quem tirar o ChaCha20 (se um dia o
     * quebrarem) fica com a Quinas, não com PGP; e por baixo do ChaCha20 está exatamente a Quinas.
     */
    @Test
    fun quinasIsTheFirstLayerAndTheOthersStay() {
        val r = raw(Disguise.hide(pgp, Disguise.Style.Code, secret))
        val nonce = r.copyOfRange(0, 16)
        val body = r.copyOfRange(16, r.size - 4)
        assertEquals(pgp.size + Quinas.TAG, body.size, "a Quinas acrescenta só a etiqueta de 8 bytes")
        assertContentEquals(hmac(hmac(secret, "mac v3 quinas".toByteArray()), nonce, body).copyOf(4), r.copyOfRange(r.size - 4, r.size))

        val inner = chacha(hmac(hmac(secret, "enc v3 chacha20".toByteArray()), nonce), body)
        val q = hmac(secret, "enc v3 quinas".toByteArray())
        assertContentEquals(pgp, Quinas.open(q, nonce, inner), "por baixo do ChaCha20 está a Quinas")
        val same = pgp.indices.count { inner[it] == pgp[it] }
        assertTrue(same < pgp.size / 64, "sem a Quinas, só coincidências ao acaso com o PGP: $same de ${pgp.size}")
        val same2 = pgp.indices.count { body[it] == pgp[it] }
        assertTrue(same2 < pgp.size / 64, "o que se envia não mostra o PGP: $same2 de ${pgp.size}")
    }

    /**
     * Uma mensagem com a etiqueta de fora certa mas a Quinas alterada por dentro é recusada (a
     * etiqueta de fora tem só 4 bytes; a da Quinas apanha o resto).
     */
    @Test
    fun outerTagRightButQuinasTamperedIsRefused() {
        val nonce = bytes(16)
        val q = hmac(secret, "enc v3 quinas".toByteArray())
        val inner = Quinas.seal(q, nonce, pgp).also { it[10] = (it[10].toInt() xor 1).toByte() }
        val body = chacha(hmac(hmac(secret, "enc v3 chacha20".toByteArray()), nonce), inner)
        val forged = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(nonce + body + hmac(hmac(secret, "mac v3 quinas".toByteArray()), nonce, body).copyOf(4))
        assertNull(Disguise.revealWith(forged, listOf(secret)))
    }

    /** As mensagens da 1.4 à 1.4.6 (só ChaCha20) continuam a abrir; essas versões não abrem as novas. */
    @Test
    fun oldMessagesStillOpenButOldAppsCannotReadNewOnes() {
        val encV2 = hmac(secret, "enc v2 chacha20".toByteArray())
        val macV2 = hmac(secret, "mac v2".toByteArray())
        val nonce = bytes(16)
        val body = chacha(hmac(encV2, nonce), pgp)
        val old = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce + body + hmac(macV2, nonce, body).copyOf(4))
        val opened = assertNotNull(Disguise.revealWith(old, listOf(secret)))
        assertContentEquals(pgp, opened.first)

        // O que uma app 1.4.6 faria com uma mensagem nova: a etiqueta não bate, não reconhece.
        val r = raw(Disguise.hide(pgp, Disguise.Style.Code, secret))
        val n = r.copyOfRange(0, 16)
        val b = r.copyOfRange(16, r.size - 4)
        assertFalse(hmac(macV2, n, b).copyOf(4).contentEquals(r.copyOfRange(r.size - 4, r.size)))
    }

    private companion object {
        val KAT = listOf(
            0 to "213705b9d54d72c9",
            1 to "08e2d0df2a827f780b",
            31 to "0884c45405209dc9646a6414ec419654e08e7a0c0b9080cb0bd3a65c74b25d917d5c3105ab29a3",
            32 to "0884c45405209dc9646a6414ec419654e08e7a0c0b9080cb0bd3a65c74b25d3d34580d1a5d25efde",
            33 to "0884c45405209dc9646a6414ec419654e08e7a0c0b9080cb0bd3a65c74b25d3dd25805402750e2f37c",
            64 to "0884c45405209dc9646a6414ec419654e08e7a0c0b9080cb0bd3a65c74b25d3dd2a1f35bd2a8b2ec1b71aaf9198d0cc82fa137f50444d49186de1dc80933025413566de6b9e8491d",
            91 to "0884c45405209dc9646a6414ec419654e08e7a0c0b9080cb0bd3a65c74b25d3dd2a1f35bd2a8b2ec1b71aaf9198d0cc82fa137f50444d49186de1dc80933025474f1bd64ed809af23395b886d2c1d547dda7fd4d70b1b6e1ba37e9d18b35ac7e2fecc1",
        )
        const val KAT_PERM = "755633fb508fef539d239ca8fe492135054d79ab1eb51339de987fb71d5d9b2f896a4d6c2ec200d66aeb0d07178e7c5fee6fb636731eec4bd4c4faffc2544113e38d27a124e4a7af4810a66f5cc9e0859e63d416626f88e797a773d5b44f27db"
        const val KAT_SHA1000 = "fd36cd824c1c3f41804d2d3541762be03dd483dea14c9593e0daf22877d1fea7"
    }
}
