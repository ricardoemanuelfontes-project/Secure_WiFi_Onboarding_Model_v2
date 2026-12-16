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
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * CONVERSA PRIVADA (1.8): mensagens sem PGP, só com o código secreto combinado com o contacto e com
 * uma chave nova em cada mensagem. É o "Double Ratchet" do Signal (signal.org/docs/specifications/
 * doubleratchet), com as peças da app.
 *
 * PORQUÊ: no PGP, quem um dia apanhar a chave privada (e a palavra-passe) lê todas as mensagens
 * antigas que guardou. Aqui cada mensagem tem a sua chave, apagada depois de usada, e as chaves
 * andam para a frente: quem copiar o telemóvel hoje não lê as mensagens de ontem (sigilo para trás)
 * e, a partir das duas mensagens seguintes, também deixa de ler as novas (cura).
 *
 * COMO FUNCIONA
 * - Raiz: sai do código secreto do par ([Disguise.deriveSecret], que já leva as duas impressões
 *   digitais). Cada pessoa tem também uma "chave inicial" X25519 tirada do código, que só serve para
 *   começar.
 * - Quem começa sorteia uma chave X25519 e faz uma troca Diffie-Hellman com a chave inicial do outro;
 *   daí sai a primeira corrente de chaves. Cada resposta traz uma chave X25519 nova, e cada troca
 *   nova (a "catraca" DH) muda a raiz. Entre trocas, cada mensagem avança uma corrente de HMAC
 *   (a "catraca" simétrica): a chave de uma mensagem não deixa calcular as anteriores.
 * - Cada mensagem: versão, chave X25519 de quem envia, quantas mensagens teve a corrente anterior e o
 *   número desta (o cabeçalho), e o texto cifrado com a [Quinas] por dentro e ChaCha20-Poly1305 por
 *   fora, com o cabeçalho autenticado. Por fora de tudo vai o selo da conversa ([Disguise.hideChat]),
 *   com a chave do código: sem o código não se vê que é uma conversa, nem o cabeçalho.
 * - Mensagens perdidas ou fora de ordem abrem na mesma: guardam-se até [MAX_SKIP] chaves saltadas
 *   por corrente (no máximo [MAX_STORED] no total).
 *
 * LIMITES (THREAT_MODEL.md)
 * - Quem souber o código lê as mensagens até à primeira resposta (a chave inicial sai do código);
 *   depois disso, já não. Quem souber o código e estiver no meio desde o início pode fazer-se passar
 *   pelos dois: o código é a autenticação, por isso combina-se em pessoa.
 * - Cada mensagem abre uma vez: a chave é apagada ao abrir. É isso que protege as antigas.
 * - O estado (as chaves atuais) vive só no cofre deste telemóvel e não vai no backup: um estado
 *   antigo reposto abriria mensagens antigas e baralhava a conversa. Depois de restaurar um backup
 *   ou mudar de telemóvel, começa-se uma conversa nova.
 */
internal object ConversaPrivada {
    const val VERSION: Byte = 1
    /** O máximo de mensagens que se podem saltar de uma vez numa corrente (perdidas ou atrasadas). */
    const val MAX_SKIP = 50
    /** O máximo de chaves saltadas guardadas (as mais antigas saem primeiro). */
    const val MAX_STORED = 200
    private const val MAX_SEEN = 50
    /** O máximo de texto numa mensagem (bytes UTF-8): o selo leva o tamanho em 2 bytes. */
    const val MAX_TEXT = 60_000
    private const val HEADER = 1 + 32 + 2 + 2
    private const val MAGIC = 0x52435631 // "RCV1"
    /** De onde vêm as chaves X25519 novas (os testes põem aqui uma fonte fixa, para os vetores conhecidos). */
    internal var random: SecureRandom = SecureRandom()

    /**
     * O estado de uma conversa com um contacto (só neste telemóvel). [mine]: fui eu que a comecei;
     * [confirmed]: já chegou alguma mensagem nesta conversa; [start]: a chave com que começou;
     * [seen]: as chaves de início das conversas que já foram esta (as mensagens delas não voltam a
     * abrir); [refused]: as de conversas que o contacto começou ao mesmo tempo e não ficaram.
     */
    class Estado internal constructor(
        val root: ByteArray, // os primeiros 16 bytes do SHA-256 da raiz inicial: diz de que código é
        var rk: ByteArray,
        var dhs: ByteArray,
        var dhr: ByteArray?,
        var cks: ByteArray?,
        var ckr: ByteArray?,
        var ns: Int,
        var nr: Int,
        var pn: Int,
        val mine: Boolean,
        var confirmed: Boolean,
        val start: ByteArray,
        val skipped: LinkedHashMap<String, ByteArray> = LinkedHashMap(),
        val seen: ArrayList<String> = ArrayList(),
        val refused: ArrayList<String> = ArrayList(),
    ) {
        fun copy() = Estado(
            root, rk.copyOf(), dhs.copyOf(), dhr?.copyOf(), cks?.copyOf(), ckr?.copyOf(), ns, nr, pn, mine, confirmed, start,
            LinkedHashMap(skipped.mapValues { it.value.copyOf() }), ArrayList(seen), ArrayList(refused),
        )

        fun encode(): ByteArray {
            val bytes = ByteArrayOutputStream()
            DataOutputStream(bytes).run {
                writeInt(MAGIC)
                writeByte((if (mine) 1 else 0) or (if (confirmed) 2 else 0) or (if (dhr != null) 4 else 0) or (if (cks != null) 8 else 0) or (if (ckr != null) 16 else 0))
                write(root); write(rk); write(dhs); dhr?.let(::write); cks?.let(::write); ckr?.let(::write); write(start)
                writeInt(ns); writeInt(nr); writeInt(pn)
                writeShort(skipped.size)
                for ((k, mk) in skipped) { write(hex(k.substringBefore(':'))); writeInt(k.substringAfter(':').toInt()); write(mk) }
                writeShort(seen.size)
                for (s in seen) write(hex(s))
                writeShort(refused.size)
                for (s in refused) write(hex(s))
            }
            return bytes.toByteArray()
        }

        companion object {
            /** O inverso de [encode]; null se os bytes não forem um estado válido. */
            fun decode(b: ByteArray): Estado? = runCatching {
                DataInputStream(b.inputStream()).run {
                    require(readInt() == MAGIC)
                    val f = readUnsignedByte()
                    fun bytes(n: Int) = ByteArray(n).also { readFully(it) }
                    val root = bytes(16)
                    val rk = bytes(32)
                    val dhs = bytes(32)
                    val dhr = if (f and 4 != 0) bytes(32) else null
                    val cks = if (f and 8 != 0) bytes(32) else null
                    val ckr = if (f and 16 != 0) bytes(32) else null
                    val start = bytes(32)
                    val ns = readInt(); val nr = readInt(); val pn = readInt()
                    require(ns >= 0 && nr >= 0 && pn >= 0)
                    val skipped = LinkedHashMap<String, ByteArray>()
                    repeat(readUnsignedShort().also { require(it <= MAX_STORED) }) {
                        val dh = bytes(32); val n = readInt(); skipped[key(dh, n)] = bytes(32)
                    }
                    val seen = ArrayList<String>()
                    repeat(readUnsignedShort().also { require(it <= MAX_SEEN) }) { seen += hex(bytes(16)) }
                    val refused = ArrayList<String>()
                    repeat(readUnsignedShort().also { require(it <= MAX_SEEN) }) { refused += hex(bytes(16)) }
                    require(read() == -1)
                    Estado(root, rk, dhs, dhr, cks, ckr, ns, nr, pn, f and 1 != 0, f and 2 != 0, start, skipped, seen, refused)
                }
            }.getOrNull()
        }
    }

    /** Uma mensagem aberta: o texto e o estado novo, para guardar. */
    class Aberta(
        val texto: String,
        val estado: Estado,
        /** Era o início de uma conversa nova, começada pelo contacto. */
        val nova: Boolean,
        /** Chegou depois de outras mais recentes (fora de ordem). */
        val atrasada: Boolean,
        /**
         * É de uma conversa que o contacto começou ao mesmo tempo que tu e que não ficou (fica a
         * tua): abre, mas a resposta segue na conversa que ficou.
         */
        val paralela: Boolean = false,
    )

    // -----------------------------------------------------------------------------------------
    // Raiz e chaves iniciais (a partir do código secreto do par)

    private fun rootOf(pairSecret: ByteArray) = hkdf(pairSecret, "Reczi conversa v1".toByteArray(), "raiz", 32)

    /** O que fica guardado para saber de que código é um estado (sem guardar a raiz). */
    private fun rootId(pairSecret: ByteArray) = MessageDigest.getInstance("SHA-256").digest(rootOf(pairSecret)).copyOf(16)

    private fun prekey(pairSecret: ByteArray, fpr: String) =
        X25519PrivateKeyParameters(hkdf(pairSecret, "Reczi conversa v1".toByteArray(), "chave inicial / ${clean(fpr)}", 32))

    private fun clean(fpr: String) = fpr.filterNot { it.isWhitespace() }.uppercase()

    /** Se [estado] foi feito com este código (um código novo começa uma conversa nova). */
    fun belongs(estado: Estado, pairSecret: ByteArray) = MessageDigest.isEqual(estado.root, rootId(pairSecret))

    /** Começa uma conversa com o contacto [theirFpr]: a primeira mensagem já se pode enviar. */
    fun start(pairSecret: ByteArray, theirFpr: String): Estado {
        val s = X25519PrivateKeyParameters(random)
        val their = prekey(pairSecret, theirFpr).generatePublicKey().encoded
        val (rk, cks) = kdfRk(rootOf(pairSecret), dh(s, their))
        val pub = s.generatePublicKey().encoded
        return Estado(rootId(pairSecret), rk, s.encoded, their, cks, null, 0, 0, 0, mine = true, confirmed = false, start = pub).also { it.seen += startId(pub) }
    }

    private fun trim(l: ArrayList<String>) { while (l.size > MAX_SEEN) l.removeAt(0) }

    private fun startId(start: ByteArray) = hex(MessageDigest.getInstance("SHA-256").digest(start).copyOf(16))

    // -----------------------------------------------------------------------------------------
    // Enviar e receber

    /** Cifra [texto] na conversa: devolve os bytes da mensagem (o estado avança). */
    fun encrypt(estado: Estado, texto: String): ByteArray {
        val plain = texto.toByteArray(Charsets.UTF_8)
        if (plain.size > MAX_TEXT) throw PgpError("A mensagem é comprida de mais para a conversa privada (máximo ${MAX_TEXT / 1000} mil caracteres).")
        val cks = estado.cks ?: throw PgpError("Esta conversa ainda não pode enviar.")
        if (estado.ns >= 0xffff) throw PgpError("Mandaste mensagens de mais sem resposta. Começa uma conversa nova.")
        val (next, mk) = kdfCk(cks)
        val header = header(X25519PrivateKeyParameters(estado.dhs).generatePublicKey().encoded, estado.pn, estado.ns)
        estado.cks = next
        estado.ns++
        return header + seal(mk, header, plain)
    }

    /**
     * Abre uma mensagem do contacto. [estado]: a conversa que há com ele (ou null). Devolve null se a
     * mensagem não abrir com esta conversa nem como o começo de uma nova (repetida, já aberta, de
     * outra conversa ou alterada). O [estado] dado nunca muda: o estado novo vem em [Aberta.estado],
     * para guardar antes de mostrar o texto.
     */
    fun decrypt(estado: Estado?, pairSecret: ByteArray, myFpr: String, msg: ByteArray): Aberta? {
        if (msg.size < HEADER + 16 + Quinas.TAG || msg[0] != VERSION) return null
        val header = msg.copyOfRange(0, HEADER)
        val dh = header.copyOfRange(1, 33)
        val pn = u16(header, 33)
        val n = u16(header, 35)
        val body = msg.copyOfRange(HEADER, msg.size)
        if (estado != null && belongs(estado, pairSecret)) {
            val s = estado.copy()
            // 1. Uma mensagem saltada antes (perdida ou atrasada).
            s.skipped.remove(key(dh, n))?.let { mk ->
                val t = open(mk, header, body) ?: return@let
                s.confirmed = true
                return Aberta(t, s, nova = false, atrasada = true)
            }
            // 2. Na corrente atual, ou com uma chave nova do contacto (catraca DH).
            runCatching { advance(s, dh, pn, n, header, body) }.getOrNull()?.let { t ->
                s.confirmed = true
                return Aberta(t, s, nova = false, atrasada = false)
            }
        }
        // 3. O começo de uma conversa nova, pelo contacto (com a chave inicial deste telemóvel).
        val keep = estado?.takeIf { belongs(it, pairSecret) }
        val id = startId(dh)
        // Uma mensagem de uma conversa que já foi esta: já abriu (ou é velha de mais) e não volta a abrir.
        if (keep != null && id in keep.seen) return null
        val fresh = runCatching { accept(pairSecret, myFpr, dh) }.getOrNull() ?: return null
        val t = runCatching { advance(fresh, dh, pn, n, header, body) }.getOrNull() ?: return null
        val adopt = when {
            keep == null -> true
            id in keep.refused -> false
            // As duas pessoas começaram ao mesmo tempo (ainda sem resposta): fica a conversa com a
            // chave de início menor, dos dois lados (cada um adota a do outro só se for menor).
            keep.mine && !keep.confirmed -> compare(dh, keep.start) < 0
            else -> true // o contacto recomeçou (p. ex. mudou de telemóvel ou restaurou um backup)
        }
        if (!adopt) {
            val k = keep!!.copy()
            if (id !in k.refused) k.refused += id
            trim(k.refused)
            return Aberta(t, k, nova = true, atrasada = false, paralela = true)
        }
        keep?.let { old -> fresh.seen += old.seen; fresh.refused += old.refused }
        fresh.seen += id
        trim(fresh.seen)
        trim(fresh.refused)
        return Aberta(t, fresh, nova = true, atrasada = false)
    }

    /** O estado de quem recebe o começo de uma conversa: a chave inicial, e logo a resposta pronta. */
    private fun accept(pairSecret: ByteArray, myFpr: String, theirStart: ByteArray): Estado {
        val (rk1, ckr) = kdfRk(rootOf(pairSecret), dh(prekey(pairSecret, myFpr), theirStart))
        val r = X25519PrivateKeyParameters(random)
        val (rk2, cks) = kdfRk(rk1, dh(r, theirStart))
        return Estado(rootId(pairSecret), rk2, r.encoded, theirStart, cks, ckr, 0, 0, 0, mine = false, confirmed = true, start = theirStart)
    }

    /** Avança [s] até à mensagem [n] da corrente de [dh] e abre-a; lança exceção se não abrir. */
    private fun advance(s: Estado, dh: ByteArray, pn: Int, n: Int, header: ByteArray, body: ByteArray): String {
        if (s.dhr == null || !s.dhr.contentEquals(dh)) {
            skip(s, pn)
            // Catraca DH: a chave nova do contacto muda a raiz duas vezes (a corrente dele e a minha).
            s.pn = s.ns
            s.ns = 0
            s.nr = 0
            s.dhr = dh
            val (rk1, ckr) = kdfRk(s.rk, dh(X25519PrivateKeyParameters(s.dhs), dh))
            val mine = X25519PrivateKeyParameters(random)
            val (rk2, cks) = kdfRk(rk1, dh(mine, dh))
            s.rk = rk2
            s.ckr = ckr
            s.cks = cks
            s.dhs = mine.encoded
        }
        skip(s, n)
        val (next, mk) = kdfCk(s.ckr ?: error("sem corrente"))
        s.ckr = next
        s.nr++
        return open(mk, header, body) ?: error("não abre")
    }

    /** Guarda as chaves das mensagens que faltam até [until] na corrente de receção. */
    private fun skip(s: Estado, until: Int) {
        val ckr = s.ckr ?: return // ainda não há corrente de receção: não há nada a saltar
        if (until > s.nr + MAX_SKIP) error("saltos de mais")
        var ck = ckr
        while (s.nr < until) {
            val (next, mk) = kdfCk(ck)
            s.skipped[key(s.dhr!!, s.nr)] = mk
            ck = next
            s.nr++
        }
        s.ckr = ck
        while (s.skipped.size > MAX_STORED) s.skipped.remove(s.skipped.keys.first())
    }

    // -----------------------------------------------------------------------------------------
    // Peças

    private fun header(dh: ByteArray, pn: Int, n: Int) =
        byteArrayOf(VERSION) + dh + byteArrayOf((pn ushr 8).toByte(), pn.toByte(), (n ushr 8).toByte(), n.toByte())

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xff) shl 8) or (b[i + 1].toInt() and 0xff)

    private fun key(dh: ByteArray, n: Int) = hex(dh) + ":" + n

    /** O texto fechado com a chave da mensagem: Quinas por dentro, ChaCha20-Poly1305 por fora (cabeçalho autenticado). */
    private fun seal(mk: ByteArray, header: ByteArray, plain: ByteArray): ByteArray {
        val (ka, kq) = messageKeys(mk)
        return aead(true, ka, header, Quinas.seal(kq, ByteArray(16), plain))
    }

    private fun open(mk: ByteArray, header: ByteArray, body: ByteArray): String? {
        val (ka, kq) = messageKeys(mk)
        val inner = runCatching { aead(false, ka, header, body) }.getOrNull() ?: return null
        val plain = Quinas.open(kq, ByteArray(16), inner) ?: return null
        return runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(plain)).toString() }.getOrNull()
    }

    /** ChaCha20-Poly1305 com nonce a zeros: cada chave serve para uma só mensagem. */
    private fun aead(encrypt: Boolean, key: ByteArray, ad: ByteArray, data: ByteArray): ByteArray {
        val c = ChaCha20Poly1305()
        c.init(encrypt, AEADParameters(KeyParameter(key), 128, ByteArray(12), ad))
        val out = ByteArray(c.getOutputSize(data.size))
        val n = c.processBytes(data, 0, data.size, out, 0)
        c.doFinal(out, n)
        return out
    }

    private fun messageKeys(mk: ByteArray): Pair<ByteArray, ByteArray> {
        val k = hkdf(mk, ByteArray(32), "Reczi conversa v1 / mensagem", 64)
        return k.copyOfRange(0, 32) to k.copyOfRange(32, 64)
    }

    private fun kdfRk(rk: ByteArray, dhOut: ByteArray): Pair<ByteArray, ByteArray> {
        val k = hkdf(dhOut, rk, "Reczi conversa v1 / catraca", 64)
        return k.copyOfRange(0, 32) to k.copyOfRange(32, 64)
    }

    /** A catraca simétrica: (chave seguinte da corrente, chave da mensagem). */
    private fun kdfCk(ck: ByteArray) = hmac(ck, byteArrayOf(2)) to hmac(ck, byteArrayOf(1))

    /** X25519; recusa as chaves que dão um segredo nulo (pontos de ordem baixa). */
    private fun dh(priv: X25519PrivateKeyParameters, pub: ByteArray): ByteArray {
        val out = ByteArray(32)
        X25519Agreement().apply { init(priv) }.calculateAgreement(X25519PublicKeyParameters(pub, 0), out, 0)
        if (out.all { it == 0.toByte() }) error("chave de ordem baixa")
        return out
    }

    private fun hkdf(ikm: ByteArray, salt: ByteArray, info: String, n: Int): ByteArray =
        ByteArray(n).also { HKDFBytesGenerator(SHA256Digest()).apply { init(HKDFParameters(ikm, salt, info.toByteArray(Charsets.UTF_8))) }.generateBytes(it, 0, n) }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(data) }

    private fun compare(a: ByteArray, b: ByteArray): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            val d = (a[i].toInt() and 0xff) - (b[i].toInt() and 0xff)
            if (d != 0) return d
        }
        return a.size - b.size
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
}
