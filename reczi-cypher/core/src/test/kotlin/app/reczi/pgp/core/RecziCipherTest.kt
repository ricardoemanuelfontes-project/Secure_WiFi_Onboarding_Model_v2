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
 * 1.5: a cifra própria do Reczi cypher ([RecziCipher]), por fora do ChaCha20 no disfarce com código
 * secreto. Aqui verifica-se que é uma cifra a sério (permutação, avalanche, saída sem desvios
 * estatísticos), que é rotativa (cada mensagem tem a sua variante) e, sobretudo, que é só uma
 * camada a mais: sem ela, o ChaCha20 continua a esconder tudo.
 */
class RecziCipherTest {
    private val rnd = Random(20261215)
    private fun bytes(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }
    private fun key() = bytes(32)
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

    /**
     * Vetores conhecidos. Se este teste falhar, a cifra mudou e as mensagens já enviadas deixam de
     * abrir: não se "corrige" o teste, desfaz-se a mudança (uma melhoria é uma cifra Reczi v2).
     */
    @Test
    fun knownAnswersNeverChange() {
        val k = ByteArray(32) { it.toByte() }
        val s = RecziCipher.schedule(k)
        assertEquals(KAT_ROUNDS, s.rounds)
        assertEquals(KAT_STREAM, hex(RecziCipher.apply(k, ByteArray(48))))
        val (a, b) = RecziCipher.encryptBlock(s, 0x0123456789abcdefL, -0x123456789abcdf0L)
        assertEquals(KAT_BLOCK, "%016x%016x".format(a, b))
    }

    @Test
    fun isAPermutationAndDecryptsBack() {
        repeat(50) {
            val s = RecziCipher.schedule(key())
            s.sboxes.forEach { assertContentEquals(IntArray(256) { i -> i }, it.sortedArray(), "cada S-box é uma permutação") }
            repeat(40) {
                val l = rnd.nextLong()
                val r = rnd.nextLong()
                val (a, b) = RecziCipher.encryptBlock(s, l, r)
                assertEquals(l to r, RecziCipher.decryptBlock(s, a, b))
            }
        }
        val k = key()
        val msg = bytes(1000)
        assertContentEquals(msg, RecziCipher.apply(k, RecziCipher.apply(k, msg)), "cifrar duas vezes devolve o original")
        for (n in listOf(0, 1, 15, 16, 17, 33)) assertEquals(n, RecziCipher.apply(k, ByteArray(n)).size, "o tamanho não muda")
    }

    @Test
    fun rotatesWithEveryKey() {
        val rounds = HashSet<Int>()
        val firstBoxes = HashSet<String>()
        repeat(300) {
            val s = RecziCipher.schedule(key())
            rounds += s.rounds
            firstBoxes += s.sboxes[0].joinToString(",")
            assertTrue(s.rotA.indices.all { s.rotA[it] != s.rotB[it] })
            assertTrue(s.mult.all { it and 1L == 1L }, "multiplicadores ímpares")
        }
        assertEquals((RecziCipher.MIN_ROUNDS..RecziCipher.MAX_ROUNDS).toSet(), rounds, "o número de voltas varia de 16 a 24")
        assertEquals(300, firstBoxes.size, "cada chave tem as suas S-boxes")
        // A mesma mensagem com chaves vizinhas (um bit) sai completamente diferente.
        val k = key()
        val k2 = k.copyOf().also { it[31] = (it[31].toInt() xor 1).toByte() }
        val msg = ByteArray(4096)
        assertDiffersAboutHalf(RecziCipher.apply(k, msg), RecziCipher.apply(k2, msg))
    }

    /** Mudar um bit à entrada de um bloco muda cerca de metade dos bits à saída, e cada um com ~50%. */
    @Test
    fun avalanche() {
        val perBit = IntArray(128)
        var total = 0L
        var pairs = 0
        repeat(64) {
            val s = RecziCipher.schedule(key())
            val l = rnd.nextLong()
            val r = rnd.nextLong()
            val (a, b) = RecziCipher.encryptBlock(s, l, r)
            for (bit in 0 until 128) {
                val (a2, b2) = if (bit < 64) RecziCipher.encryptBlock(s, l xor (1L shl bit), r) else RecziCipher.encryptBlock(s, l, r xor (1L shl (bit - 64)))
                val da = a xor a2
                val db = b xor b2
                total += java.lang.Long.bitCount(da) + java.lang.Long.bitCount(db)
                for (o in 0 until 64) {
                    if ((da ushr o) and 1L == 1L) perBit[o]++
                    if ((db ushr o) and 1L == 1L) perBit[64 + o]++
                }
                pairs++
            }
        }
        val mean = total.toDouble() / pairs
        assertTrue(mean in 63.0..65.0, "média de bits mudados: $mean")
        perBit.forEachIndexed { o, c ->
            val p = c.toDouble() / pairs
            assertTrue(p in 0.45..0.55, "o bit de saída $o muda com probabilidade $p")
        }
    }

    /** O fluxo não se distingue de bytes ao acaso com testes simples (frequências, bits, pares). */
    @Test
    fun streamLooksRandom() {
        val out = RecziCipher.apply(key(), ByteArray(1 shl 18))
        val counts = IntArray(256)
        out.forEach { counts[it.toInt() and 0xff]++ }
        val expected = out.size / 256.0
        val chi = counts.sumOf { (it - expected) * (it - expected) / expected }
        assertTrue(chi < 340, "qui-quadrado dos bytes (255 graus): $chi")
        val ones = out.sumOf { Integer.bitCount(it.toInt() and 0xff).toLong() }
        val bits = out.size * 8.0
        assertTrue(Math.abs(ones - bits / 2) < 4 * Math.sqrt(bits) / 2, "bits a 1: $ones de $bits")
        // Bytes seguidos não dependem um do outro (pares, 65535 graus, via aproximação normal).
        val pairCounts = IntArray(65536)
        for (i in 0 until out.size - 1 step 2) pairCounts[((out[i].toInt() and 0xff) shl 8) or (out[i + 1].toInt() and 0xff)]++
        val n = out.size / 2
        val e2 = n / 65536.0
        val chi2 = pairCounts.sumOf { (it - e2) * (it - e2) / e2 }
        val z = (chi2 - 65535) / Math.sqrt(2.0 * 65535)
        assertTrue(Math.abs(z) < 5, "pares de bytes: z = $z")
        // Blocos repetidos seriam um sinal de período curto.
        assertEquals(out.size / 16, out.toList().chunked(16).toSet().size, "nenhum bloco do fluxo se repete")
    }

    // ---- No disfarce ----

    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())
    private val pgp = Pgp.dearmor(Pgp.armor(Pgp.certificateOf(Pgp.generate("Ana", "ana@exemplo.pt", "cavalo bateria agrafo".toCharArray()))))

    private fun raw(text: String) = Base64.getUrlDecoder().decode(text)

    @Test
    fun secretCodeUsesTheRecziLayerInEveryStyle() {
        for (style in Disguise.Style.entries) {
            val text = Disguise.hide(pgp, style, secret)
            val opened = assertNotNull(Disguise.revealWith(text, listOf(secret)), "$style")
            assertContentEquals(pgp, opened.first)
            assertEquals(0, opened.second)
            assertNull(Disguise.reveal(text), "$style: sem o código, nem com a app")
            val other = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
            assertNull(Disguise.revealWith(text, listOf(other)), "$style: com outro código não abre")
        }
        // Sem código, o disfarce é o de sempre (chave fixa, sem cifra Reczi: seria inútil com uma chave pública).
        assertContentEquals(pgp, Disguise.reveal(Disguise.hide(pgp, Disguise.Style.Code)))
    }

    /**
     * O mais importante: a cifra Reczi é uma camada a MAIS. Quem a tirar (se um dia a quebrarem)
     * fica com ChaCha20, não com PGP; quem tirar só o ChaCha20 fica com a cifra Reczi.
     */
    @Test
    fun breakingEitherLayerAloneRevealsNothing() {
        val r = raw(Disguise.hide(pgp, Disguise.Style.Code, secret))
        val nonce = r.copyOfRange(0, 16)
        val body = r.copyOfRange(16, r.size - 4)
        assertEquals(pgp.size, body.size)
        val chachaKey = hmac(hmac(secret, "enc v3 chacha20".toByteArray()), nonce)
        val recziKey = hmac(hmac(secret, "enc v3 reczi".toByteArray()), nonce)

        val withoutReczi = RecziCipher.apply(recziKey, body)
        val withoutChacha = chacha(chachaKey, body)
        for (half in listOf(withoutReczi, withoutChacha)) {
            assertFalse(half.contentEquals(pgp))
            val same = half.indices.count { half[it] == pgp[it] }
            assertTrue(same < pgp.size / 64, "só coincidências ao acaso com o PGP: $same de ${pgp.size}")
        }
        assertContentEquals(pgp, chacha(chachaKey, withoutReczi), "e as duas juntas dão o PGP")
        assertContentEquals(withoutReczi, chacha(chachaKey, pgp), "por dentro está exatamente o ChaCha20")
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

    private fun assertDiffersAboutHalf(a: ByteArray, b: ByteArray) {
        val diff = a.indices.sumOf { Integer.bitCount((a[it].toInt() xor b[it].toInt()) and 0xff) }
        val bits = a.size * 8.0
        assertTrue(Math.abs(diff - bits / 2) < 5 * Math.sqrt(bits) / 2, "bits diferentes: $diff de $bits")
    }

    /** Calculados também por uma implementação independente (Python) a partir só da descrição em [RecziCipher]. */
    private companion object {
        const val KAT_ROUNDS = 17
        const val KAT_STREAM = "758c0a99229fb35dc7c0df5792cd67af6b95c58dcba7f0f2c32944a8c6c1bc50fd92bcbae2980693b7a24d6ed75b141e"
        const val KAT_BLOCK = "b4249ac18c53bcab89f0acc53e8d6660"
    }
}
