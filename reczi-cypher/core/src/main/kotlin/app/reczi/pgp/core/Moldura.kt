package app.reczi.pgp.core

import java.io.ByteArrayOutputStream

/**
 * MOLDURA (1.6): antes de disfarçar, tira da mensagem PGP os bytes que são sempre iguais e, ao
 * tirar o disfarce, volta a pô-los. A mensagem PGP que sai é a mesma, byte a byte: o PGP não muda
 * (o GnuPG e o desfazedor recebem exatamente o que a PGPainless escreveu).
 *
 * Nos disfarces, os destinatários vão escondidos e as chaves são Curve25519. Cada cópia da chave de
 * sessão (pacote PKESK) tem então 96 bytes, dos quais 16 são sempre os mesmos: cabeçalho, versão,
 * os 8 zeros do id escondido, algoritmo e tamanhos. Só 80 são de facto da mensagem (o ponto
 * efémero, 32, e a chave de sessão embrulhada, 48). O pacote cifrado (SEIPD) começa por 3 a 6
 * bytes que se deduzem do tamanho. Numa mensagem normal (duas cópias) poupa 34 a 35 bytes; na
 * compacta (uma cópia), 18 a 19.
 *
 * Formato: 1 byte, com k (as PKESK X25519 escondidas do início, 0 a 127) e, no bit 7, se o resto é
 * um único SEIPD versão 1 com tamanho definido; depois k × 80 bytes; depois o corpo do SEIPD sem a
 * versão (bit 7) ou o resto da mensagem tal como estava.
 *
 * Só se tira o que se consegue repor exatamente: [pack] confirma com [unpack] antes de devolver e,
 * se não der igual (chaves RSA, tamanhos por partes nas mensagens grandes, outro programa),
 * devolve 0 seguido da mensagem inteira (custa 1 byte). Por isso [unpack] (pack(x)) == x sempre.
 *
 * NUNCA mudar depois de publicado: as mensagens já enviadas deixavam de abrir.
 */
internal object Moldura {
    /** PKESK v3, X25519 (ECDH, algoritmo 18), id escondido: os 15 bytes antes do ponto efémero. */
    private val HEAD = byteArrayOf(0xC1.toByte(), 0x5E, 0x03, 0, 0, 0, 0, 0, 0, 0, 0, 0x12, 0x01, 0x07, 0x40)
    private const val POINT = 32
    private const val WRAPPED = 48
    private const val PKESK = 96 // HEAD (15) + ponto (32) + tamanho da chave embrulhada (1) + 48
    private const val KEEP = POINT + WRAPPED
    private const val SEIPD_TAG = 0xD2.toByte()

    fun pack(pgp: ByteArray): ByteArray {
        var i = 0
        var k = 0
        val keep = ByteArrayOutputStream()
        while (k < 127 && i + PKESK <= pgp.size && isPkesk(pgp, i)) {
            keep.write(pgp, i + HEAD.size, POINT)
            keep.write(pgp, i + HEAD.size + POINT + 1, WRAPPED)
            i += PKESK
            k++
        }
        val rest = pgp.copyOfRange(i, pgp.size)
        val body = seipdBody(rest)
        val packed = byteArrayOf(((if (body != null) 0x80 else 0) or k).toByte()) + keep.toByteArray() + (body ?: rest)
        return if (unpack(packed)?.contentEquals(pgp) == true) packed else byteArrayOf(0) + pgp
    }

    /** O inverso de [pack]; null se [packed] for curto de mais para o que diz ter. */
    fun unpack(packed: ByteArray): ByteArray? {
        if (packed.isEmpty()) return null
        val h = packed[0].toInt() and 0xff
        val k = h and 0x7f
        val start = 1 + k * KEEP
        if (packed.size < start) return null
        val out = ByteArrayOutputStream(packed.size + k * (PKESK - KEEP) + 6)
        for (j in 0 until k) {
            val at = 1 + j * KEEP
            out.write(HEAD)
            out.write(packed, at, POINT)
            out.write(WRAPPED)
            out.write(packed, at + POINT, WRAPPED)
        }
        if (h and 0x80 != 0) {
            val len = packed.size - start + 1 // + a versão
            out.write(SEIPD_TAG.toInt())
            out.write(length(len))
            out.write(1)
        }
        out.write(packed, start, packed.size - start)
        return out.toByteArray()
    }

    private fun isPkesk(b: ByteArray, at: Int): Boolean {
        for (j in HEAD.indices) if (b[at + j] != HEAD[j]) return false
        return b[at + HEAD.size + POINT] == WRAPPED.toByte()
    }

    /** O corpo de um SEIPD v1 que ocupa exatamente [rest], sem cabeçalho nem versão; senão null. */
    private fun seipdBody(rest: ByteArray): ByteArray? {
        if (rest.size < 3 || rest[0] != SEIPD_TAG) return null
        val l0 = rest[1].toInt() and 0xff
        val (head, len) = when {
            l0 < 192 -> 2 to l0
            l0 < 224 -> if (rest.size < 3) return null else 3 to ((l0 - 192) shl 8) + (rest[2].toInt() and 0xff) + 192
            l0 == 255 -> if (rest.size < 6) return null else 6 to (2..5).fold(0) { acc, j -> (acc shl 8) or (rest[j].toInt() and 0xff) }
            else -> return null // tamanho por partes (mensagens grandes): fica como está
        }
        if (len < 1 || head.toLong() + len != rest.size.toLong() || rest[head] != 1.toByte()) return null
        return rest.copyOfRange(head + 1, rest.size)
    }

    /** Tamanho de pacote no formato novo, na forma mais curta (a que a BouncyCastle escreve). */
    private fun length(n: Int): ByteArray = when {
        n < 192 -> byteArrayOf(n.toByte())
        n < 8384 -> byteArrayOf((((n - 192) shr 8) + 192).toByte(), ((n - 192) and 0xff).toByte())
        else -> byteArrayOf(0xFF.toByte(), (n ushr 24).toByte(), (n ushr 16).toByte(), (n ushr 8).toByte(), n.toByte())
    }
}
