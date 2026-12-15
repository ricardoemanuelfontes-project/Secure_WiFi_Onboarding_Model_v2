package app.reczi.pgp.core

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * A cifra própria do Reczi cypher ("cifra Reczi", versão 1).
 *
 * É uma cifra de blocos de 128 bits numa rede de Feistel, usada em modo contador (como o AES-CTR):
 * gera um fluxo de bytes que se mistura (XOR) com a mensagem. É ROTATIVA: cada mensagem tem a sua
 * própria chave (derivada do código secreto e do nonce da mensagem), e dessa chave sai uma cifra
 * diferente: outras 4 tabelas de substituição (S-boxes), outro número de voltas (16 a 24), outras
 * rotações, outros multiplicadores e outra ordem das tabelas em cada volta.
 *
 * Onde entra: só no disfarce com código secreto, como camada EXTRA por fora do ChaCha20 (ver
 * [Disguise]). Nunca está sozinha: por baixo continua o ChaCha20 com uma chave independente, e por
 * baixo desse o OpenPGP. Se esta cifra tiver uma fraqueza que ninguém viu, quem a quebrar só
 * encontra ruído ChaCha20. Só pode acrescentar, nunca tirar.
 *
 * Estrutura de uma volta (F recebe metade do bloco, 64 bits):
 *   1. x = metade XOR chave da volta
 *   2. cada um dos 8 bytes passa pela S-box (j + deslocamento da volta) mod 4
 *   3. x = x XOR rotl(x, a) XOR rotl(x, b)        (espalha cada byte pelos vizinhos)
 *   4. x = x × multiplicador ímpar da volta        (mistura não linear, de baixo para cima)
 *   5. x = rotl(x, c)                              (traz os bits altos para baixo)
 * Feistel: (E, D) → (D, E XOR F(D)). Antes e depois das voltas há branqueamento (XOR com chaves).
 *
 * NÃO MUDAR: as mensagens já enviadas dependem de cada pormenor. O [RecziCipherTest] fixa vetores
 * conhecidos; uma melhoria tem de ser uma versão 2, com outro nome e outro formato.
 */
internal object RecziCipher {
    const val MIN_ROUNDS = 16
    const val MAX_ROUNDS = 24

    /** A cifra concreta de uma mensagem, tirada da sua chave. */
    internal class Schedule(
        val sboxes: Array<IntArray>,
        val roundKeys: LongArray,
        val shift: IntArray,
        val rotA: IntArray,
        val rotB: IntArray,
        val rotC: IntArray,
        val mult: LongArray,
        val whiteIn: LongArray,
        val whiteOut: LongArray,
    ) {
        val rounds get() = roundKeys.size
    }

    /** Gerador determinístico de bytes a partir da chave: HMAC-SHA256 em modo contador. */
    private class Bytes(key: ByteArray) {
        private val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
        private var block = ByteArray(0)
        private var pos = 0
        private var counter = 0L

        fun byte(): Int {
            if (pos == block.size) {
                mac.update("Reczi cypher / cifra Reczi v1 / ".toByteArray(Charsets.UTF_8))
                mac.update(ByteArray(8) { (counter ushr (56 - 8 * it)).toByte() })
                block = mac.doFinal()
                counter++
                pos = 0
            }
            return block[pos++].toInt() and 0xff
        }

        fun long(): Long {
            var v = 0L
            repeat(8) { v = (v shl 8) or byte().toLong() }
            return v
        }

        /** Um número uniforme em [0, bound), sem enviesamento (rejeita o que sobra). */
        fun below(bound: Int): Int {
            require(bound in 1..65536)
            val limit = 65536 - 65536 % bound
            while (true) {
                val v = (byte() shl 8) or byte()
                if (v < limit) return v % bound
            }
        }
    }

    fun schedule(key: ByteArray): Schedule {
        require(key.size == 32) { "A chave da cifra Reczi tem 32 bytes." }
        val g = Bytes(key)
        val sboxes = Array(4) {
            val s = IntArray(256) { it }
            for (i in 255 downTo 1) {
                val j = g.below(i + 1)
                val t = s[i]; s[i] = s[j]; s[j] = t
            }
            s
        }
        val rounds = MIN_ROUNDS + g.below(MAX_ROUNDS - MIN_ROUNDS + 1)
        val roundKeys = LongArray(rounds) { g.long() }
        val shift = IntArray(rounds) { g.below(4) }
        // a e b diferentes, entre 1 e 63: senão o passo 3 podia anular-se.
        val rotA = IntArray(rounds)
        val rotB = IntArray(rounds)
        for (i in 0 until rounds) {
            rotA[i] = 1 + g.below(63)
            do rotB[i] = 1 + g.below(63) while (rotB[i] == rotA[i])
        }
        val rotC = IntArray(rounds) { 1 + g.below(63) }
        // Ímpar: assim a multiplicação é invertível (não perde informação).
        val mult = LongArray(rounds) { g.long() or 1L }
        return Schedule(sboxes, roundKeys, shift, rotA, rotB, rotC, mult, longArrayOf(g.long(), g.long()), longArrayOf(g.long(), g.long()))
    }

    private fun f(s: Schedule, half: Long, i: Int): Long {
        val x = half xor s.roundKeys[i]
        var y = 0L
        for (j in 0 until 8) {
            val b = ((x ushr (8 * j)) and 0xff).toInt()
            y = y or (s.sboxes[(j + s.shift[i]) and 3][b].toLong() shl (8 * j))
        }
        y = y xor java.lang.Long.rotateLeft(y, s.rotA[i]) xor java.lang.Long.rotateLeft(y, s.rotB[i])
        y *= s.mult[i]
        return java.lang.Long.rotateLeft(y, s.rotC[i])
    }

    /** Cifra um bloco de 128 bits (duas metades de 64). */
    fun encryptBlock(s: Schedule, left: Long, right: Long): Pair<Long, Long> {
        var l = left xor s.whiteIn[0]
        var r = right xor s.whiteIn[1]
        for (i in 0 until s.rounds) {
            val t = l xor f(s, r, i)
            l = r
            r = t
        }
        return (l xor s.whiteOut[0]) to (r xor s.whiteOut[1])
    }

    /** O inverso de [encryptBlock]. O modo contador não precisa dele; serve para provar que é uma permutação. */
    fun decryptBlock(s: Schedule, left: Long, right: Long): Pair<Long, Long> {
        var l = left xor s.whiteOut[0]
        var r = right xor s.whiteOut[1]
        for (i in s.rounds - 1 downTo 0) {
            val t = r xor f(s, l, i)
            r = l
            l = t
        }
        return (l xor s.whiteIn[0]) to (r xor s.whiteIn[1])
    }

    /**
     * Cifra ou decifra (é a mesma operação): XOR de [data] com o fluxo da cifra para a chave [key]
     * (32 bytes, uma chave nova por mensagem). O contador do bloco n é (0, n).
     */
    fun apply(key: ByteArray, data: ByteArray): ByteArray {
        val s = schedule(key)
        val out = ByteArray(data.size)
        var n = 0L
        var off = 0
        while (off < data.size) {
            val (a, b) = encryptBlock(s, 0L, n++)
            for (k in 0 until minOf(16, data.size - off)) {
                val word = if (k < 8) a else b
                val ks = (word ushr (56 - 8 * (k % 8))).toByte()
                out[off + k] = (data[off + k].toInt() xor ks.toInt()).toByte()
            }
            off += 16
        }
        return out
    }
}
