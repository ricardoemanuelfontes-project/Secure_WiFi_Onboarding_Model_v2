package app.reczi.pgp.core

import java.security.MessageDigest

/**
 * QUINAS: a cifra própria do Reczi cypher (desde a 1.5), a primeira camada do disfarce com código
 * secreto. É a primeira a tocar na mensagem PGP; por fora dela vão o ChaCha20 e o HMAC, que
 * continuam lá todos (ver [Disguise]).
 *
 * As quinas são os cinco escudetes das armas de Portugal. Esta cifra junta o melhor de cinco cifras
 * inventadas e atacadas antes dela (ver `pesquisa/cifras/QUINAS.md` e `COMPARACAO.md`):
 *  - Charola: o estado (um anel de 16 palavras à volta de um octógono de 8, 768 bits), só somas,
 *    rotações e ou-exclusivos (tempo constante, sem tabelas), e o modo duplex autenticado.
 *  - Tordesilhas: a linha que muda de sítio em cada volta (aqui pública, tirada do número de ouro).
 *  - Azulejo: dois tipos de volta encadeados pela palavra de Fibonacci (21 voltas: 13 A e 8 B), as
 *    constantes do número de ouro em cada volta e a estrela i -> 3i + 5 (mod 8) no octógono.
 *  - Grande Cifra: a autochave (o cifrado ocupa a porta do estado e muda tudo o que vem depois).
 *  - Peregrinação: o fecho que só acontece no fim, o selo de uma só fotografia e o tamanho exato.
 *
 * Formato: o texto cifrado tem o tamanho exato do texto, mais a etiqueta de [TAG] bytes. O nonce
 * vem de fora (o do disfarce). Esta implementação tem de dar exatamente os mesmos bytes que o
 * protótipo `pesquisa/cifras/quinas.py`: os vetores de [QuinasTest] saíram de lá.
 *
 * NUNCA mudar nada aqui depois de publicado: as mensagens já enviadas deixavam de abrir.
 */
internal object Quinas {
    const val TAG = 8
    private const val ROUNDS = 21
    private const val RATE = 32

    private val WORD = fibonacci(ROUNDS)
    private val OURO = consts("Quinas: numero de ouro", 128)
    private val INICIO = consts("Quinas: Ourique, 1139", 24)
    private val LINHA = intArrayOf(9, 3, 13, 7, 1, 11, 5, 15, 9, 3, 13, 7, 1)
    private val ESTRELA = IntArray(8) { (3 * it + 5) % 8 }
    private val COLUNAS = arrayOf(
        intArrayOf(0, 4, 8, 12), intArrayOf(1, 5, 9, 13), intArrayOf(2, 6, 10, 14), intArrayOf(3, 7, 11, 15),
        intArrayOf(16, 18, 20, 22), intArrayOf(17, 19, 21, 23),
    )

    private fun fibonacci(n: Int): String {
        var a = "A"
        var b = "AB"
        while (b.length < n) b = (b + a).also { a = b }
        return b.substring(0, n)
    }

    private fun consts(label: String, n: Int): IntArray {
        val out = IntArray(n)
        var c = 0
        var i = 0
        while (i < n) {
            val h = MessageDigest.getInstance("SHA-256").run {
                update(label.toByteArray(Charsets.US_ASCII))
                update(byteArrayOf((c ushr 24).toByte(), (c ushr 16).toByte(), (c ushr 8).toByte(), c.toByte()))
                digest()
            }
            for (j in 0 until 8) if (i < n) out[i++] = word(h, 4 * j)
            c++
        }
        return out
    }

    private fun word(b: ByteArray, o: Int) =
        ((b[o].toInt() and 0xff) shl 24) or ((b[o + 1].toInt() and 0xff) shl 16) or
            ((b[o + 2].toInt() and 0xff) shl 8) or (b[o + 3].toInt() and 0xff)

    private fun put(w: Int, b: ByteArray, o: Int) {
        b[o] = (w ushr 24).toByte(); b[o + 1] = (w ushr 16).toByte(); b[o + 2] = (w ushr 8).toByte(); b[o + 3] = w.toByte()
    }

    private fun rotl(x: Int, r: Int) = Integer.rotateLeft(x, r)

    private fun qr(s: IntArray, a: Int, b: Int, c: Int, d: Int) {
        s[a] += s[b]; s[d] = rotl(s[d] xor s[a], 16)
        s[c] += s[d]; s[b] = rotl(s[b] xor s[c], 12)
        s[a] += s[b]; s[d] = rotl(s[d] xor s[a], 8)
        s[c] += s[d]; s[b] = rotl(s[b] xor s[c], 7)
    }

    /** A permutação: s[0..15] é o anel, s[16..23] o octógono. */
    internal fun permute(s: IntArray) {
        val tmp = IntArray(16)
        var j = 0
        for (r in 0 until ROUNDS) {
            if (WORD[r] == 'A') {
                for (i in 0 until 8) { // arcos
                    s[2 * i] += s[16 + i]
                    s[2 * i + 1] = s[2 * i + 1] xor rotl(s[2 * i], 7)
                    s[16 + i] = s[16 + i] xor rotl(s[2 * i + 1] + s[2 * i], 9)
                }
                val w = LINHA[j++] // deambulação pela linha pública
                for (k in 0 until 16) tmp[(k + w) % 16] = s[k]
                tmp.copyInto(s, 0, 0, 16)
                for (k in 0 until 16) s[k] += rotl(s[(k + 15) % 16] xor s[(k + 1) % 16], 13)
                for (i in 0 until 8) s[16 + i] += rotl(s[16 + ESTRELA[i]], 18) xor s[16 + (i + 1) % 8] // estrela
            } else {
                for (c in COLUNAS) qr(s, c[0], c[1], c[2], c[3]) // laço
            }
            s[16] = s[16] xor OURO[r]
            s[15] = s[15] xor OURO[64 + r]
        }
    }

    private fun start(key: IntArray, nonce: ByteArray): IntArray {
        val s = INICIO.copyOf()
        key.copyInto(s, 0, 0, 8)
        for (i in 0 until 4) s[8 + i] = word(nonce, 4 * i)
        permute(s)
        for (i in 0 until 8) s[16 + i] = s[16 + i] xor key[i]
        return s
    }

    private fun tag(s: IntArray, key: IntArray): ByteArray {
        for (i in 0 until 8) s[16 + i] = s[16 + i] xor key[i] // o fecho: só acontece aqui
        s[23] = s[23] xor 0x51
        permute(s)
        val t = ByteArray(16)
        for (i in 0 until 4) put(s[i] xor key[i], t, 4 * i)
        return t.copyOf(TAG)
    }

    /** Cifra ou decifra [data]; devolve o resultado e a etiqueta calculada. */
    private fun run(key32: ByteArray, nonce: ByteArray, data: ByteArray, decrypting: Boolean): Pair<ByteArray, ByteArray> {
        require(key32.size == 32 && nonce.size == 16)
        val key = IntArray(8) { word(key32, 4 * it) }
        val s = start(key, nonce)
        val out = ByteArray(data.size)
        val rate = ByteArray(RATE)
        var i = 0
        while (true) {
            for (w in 0 until 8) put(s[w], rate, 4 * w)
            val len = minOf(RATE, data.size - i)
            for (b in 0 until len) {
                val c = (data[i + b].toInt() xor rate[b].toInt()).toByte()
                out[i + b] = c
                rate[b] = if (decrypting) data[i + b] else c // autochave: o cifrado ocupa a porta
            }
            if (len == RATE && i + RATE < data.size) {
                for (w in 0 until 8) s[w] = word(rate, 4 * w)
                permute(s)
                i += RATE
                continue
            }
            // Último bloco (parcial ou inteiro): tamanho exato, enchimento dentro do estado.
            if (len < RATE) rate[len] = (rate[len].toInt() xor 0x80).toByte()
            for (w in 0 until 8) s[w] = word(rate, 4 * w)
            s[22] = s[22] xor (if (len == RATE) 2 else 3)
            break
        }
        return out to tag(s, key)
    }

    /** Cifra: o resultado tem o tamanho de [data] mais [TAG] bytes. */
    fun seal(key: ByteArray, nonce: ByteArray, data: ByteArray): ByteArray {
        val (c, t) = run(key, nonce, data, false)
        return c + t
    }

    /** Decifra e confirma a etiqueta; null se a etiqueta não bater (texto alterado, chave errada). */
    fun open(key: ByteArray, nonce: ByteArray, sealed: ByteArray): ByteArray? {
        if (sealed.size < TAG) return null
        val body = sealed.copyOfRange(0, sealed.size - TAG)
        val (p, t) = run(key, nonce, body, true)
        return if (MessageDigest.isEqual(t, sealed.copyOfRange(body.size, sealed.size))) p else null
    }
}
