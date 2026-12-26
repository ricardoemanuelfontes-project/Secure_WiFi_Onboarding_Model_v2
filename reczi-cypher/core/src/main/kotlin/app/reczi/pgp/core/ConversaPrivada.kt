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
 *   por corrente (no máximo [MAX_STORED] no total), e cada uma apaga-se ao fim de [PRAZO_SALTADAS]
 *   (1.9, ponto 12): quem atrasar uma mensagem de propósito e apreender o telemóvel mais tarde já
 *   não encontra a chave dela.
 *
 * VERSÃO 2 (1.9, ponto 6): O COMEÇO LIGADO ÀS CHAVES PGP, SEM ASSINATURAS
 * Na versão 1 o código é tudo (ver os limites). Na versão 2 o começo usa também as chaves PGP dos
 * dois, com as trocas do padrão Noise KKpsk0 (noiseprotocol.org; os padrões Noise foram analisados
 * formalmente). As chaves "estáticas" são as subchaves de encriptação Curve25519 das chaves PGP, as
 * mesmas que o PGP usa ([Pgp.x25519Publics]). Com I quem começa e R o contacto:
 * - a primeira corrente de I junta o código (psk), a chave nova e_I de I, e·S_R (es) e S_I·S_R (ss),
 *   com as duas chaves estáticas no resumo inicial (por esta ordem: I, R);
 * - a primeira resposta de R junta e_R·e_I (ee) e e_R·S_I (se);
 * - depois segue o Double Ratchet da versão 1, igual, com nomes próprios nas derivações.
 * O que se ganha: só R lê o começo (precisa de S_R), só I o pode ter escrito (precisa de S_I, ou de
 * S_R, que é do próprio R), e só I lê a primeira resposta. Não há assinaturas: quem tem o código e
 * uma das duas chaves privadas consegue escrever as mesmas mensagens, por isso nada disto prova nada a
 * um terceiro (é negável, como o X3DH do Signal). O que custa: a palavra-passe PGP no começo (I
 * para escrever e para ler a primeira resposta; R para ler o começo) e só funciona com chaves
 * Curve25519 (com RSA fica a versão 1). A versão 1 continua a abrir para sempre; depois de chegar
 * uma mensagem da versão 2 de um contacto, o cofre recusa começos da versão 1 desse contacto
 * ([decrypt], novasV1), que só poderiam vir de quem sabe o código e quer voltar ao mais fraco.
 *
 * MENSAGEM COM PRAZO (1.15, ponto 19): quem escreve pode dizer até quando a mensagem se mostra. O byte
 * da versão leva o bit [PRAZO] (0x11 ou 0x12), que vai autenticado com o cabeçalho e dá chaves próprias
 * a estas mensagens, e o texto leva antes, em 4 bytes, o minuto em que acaba (desde 1970). As mensagens
 * sem prazo ficam iguais, byte a byte. Quem recebe abre-a na mesma, para a chave dela se apagar, mas
 * depois do prazo o cofre já não entrega o texto ([Vault.chatReceive]). Só a 1.15 ou mais recente a
 * abre.
 *
 * LIMITES (THREAT_MODEL.md)
 * - O prazo conta pelo relógio do telemóvel de quem recebe: quem tiver esse telemóvel desbloqueado e
 *   atrasar o relógio ainda abre uma mensagem que nunca foi aberta. E não apaga o que já foi lido,
 *   copiado ou fotografado.
 * - Versão 1: quem souber o código lê as mensagens até à primeira resposta (a chave inicial sai do
 *   código); depois disso, já não. Quem souber o código e estiver no meio desde o início pode fazer-se
 *   passar pelos dois: o código é a autenticação, por isso combina-se em pessoa. Provado nos testes
 *   (ConversaV2Test, os testes "v1_").
 * - Versão 2: quem tiver o código E a chave privada PGP de um dos dois (cópia do telemóvel com a
 *   palavra-passe) faz-se passar pelo outro junto dele (o "KCI" do KK; teste v2_kci_*). E as mensagens
 *   do começo (até à primeira resposta) não têm sigilo para trás contra quem, mais tarde, juntar o
 *   código à chave privada PGP de quem as recebeu (como no Noise KK: o começo só tem es e ss); a
 *   partir da primeira resposta (ee), têm. Isto deteta e limita; não impede.
 * - As duas versões: um começo gravado e reenviado depois de apagares a conversa (Terminar, código
 *   novo, telemóvel novo) abre outra vez, como conversa nova: a lista do que já abriu vive no estado.
 * - O prazo das saltadas usa o relógio do telemóvel: atrasá-lo guarda-as mais tempo (adiantá-lo só as
 *   apaga mais cedo).
 * - Cada mensagem abre uma vez: a chave é apagada ao abrir. É isso que protege as antigas.
 * - O estado (as chaves atuais) vive só no cofre deste telemóvel e não vai no backup: um estado
 *   antigo reposto abriria mensagens antigas e baralhava a conversa. Depois de restaurar um backup
 *   ou mudar de telemóvel, começa-se uma conversa nova.
 */
internal object ConversaPrivada {
    const val VERSION: Byte = 1
    /** Versão 2 (1.9): o começo ligado às chaves PGP (ver em cima). */
    const val VERSION_2: Byte = 2
    /** O máximo de mensagens que se podem saltar de uma vez numa corrente (perdidas ou atrasadas). */
    const val MAX_SKIP = 50
    /** O máximo de chaves saltadas guardadas (as mais antigas saem primeiro). */
    const val MAX_STORED = 200
    private const val MAX_SEEN = 50
    /** O máximo de texto numa mensagem (bytes UTF-8): o selo leva o tamanho em 2 bytes. */
    const val MAX_TEXT = 60_000
    /** Ponto 12: as chaves saltadas apagam-se ao fim de 7 dias (prazo escolhido pelo dono a 22-12-2026). */
    const val PRAZO_SALTADAS = 7L * 24 * 60 * 60 * 1000
    /** 1.15: o bit do byte da versão que diz que a mensagem traz prazo. */
    private const val PRAZO = 0x10
    private const val MINUTO = 60_000L
    private const val HEADER = 1 + 32 + 2 + 2
    /** O estado da 1.8 (lê-se e passa a "RCV2" quando se volta a guardar). */
    private const val MAGIC = 0x52435631 // "RCV1"
    /** O estado da 1.9: com a versão da conversa, a chave estática pendente e a data de cada saltada. */
    private const val MAGIC_2 = 0x52435632 // "RCV2"
    /** De onde vêm as chaves X25519 novas (os testes põem aqui uma fonte fixa, para os vetores conhecidos). */
    internal var random: SecureRandom = SecureRandom()
    /** O relógio, em milissegundos (os testes avançam-no para ver o prazo das saltadas). */
    internal var relogio: () -> Long = { System.currentTimeMillis() }

    /** Uma chave saltada: a chave da mensagem e quando foi guardada (relógio do telemóvel). */
    class Saltada(val mk: ByteArray, var quando: Long)

    /** As chaves estáticas da versão 2: as minhas privadas (a primeira é a preferida, para começar) e as públicas do contacto. */
    class Estaticas(val minhas: List<X25519PrivateKeyParameters>, val dele: List<ByteArray>)

    /** A mensagem precisa da tua chave privada PGP (começo ou primeira resposta da versão 2). */
    class PrecisaDaChave : Exception()

    /** Um começo da versão 1 de um contacto que já usa a versão 2: recusado (ver [decrypt]). */
    class ComecoAntigo : Exception()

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
        val skipped: LinkedHashMap<String, Saltada> = LinkedHashMap(),
        val seen: ArrayList<String> = ArrayList(),
        val refused: ArrayList<String> = ArrayList(),
        /** 1 (só o código) ou 2 (ligada às chaves PGP). */
        val versao: Int = 1,
        /**
         * Versão 2, de quem começou: a minha chave estática (pública) usada no começo, até chegar a
         * primeira resposta, que a junta outra vez ("se"). Depois fica null.
         */
        var estatica: ByteArray? = null,
    ) {
        fun copy() = Estado(
            root, rk.copyOf(), dhs.copyOf(), dhr?.copyOf(), cks?.copyOf(), ckr?.copyOf(), ns, nr, pn, mine, confirmed, start,
            LinkedHashMap(skipped.mapValues { Saltada(it.value.mk.copyOf(), it.value.quando) }), ArrayList(seen), ArrayList(refused),
            versao, estatica?.copyOf(),
        )

        fun encode(): ByteArray {
            val bytes = ByteArrayOutputStream()
            DataOutputStream(bytes).run {
                writeInt(MAGIC_2)
                writeByte(versao)
                writeByte(
                    (if (mine) 1 else 0) or (if (confirmed) 2 else 0) or (if (dhr != null) 4 else 0) or (if (cks != null) 8 else 0) or
                        (if (ckr != null) 16 else 0) or (if (estatica != null) 32 else 0),
                )
                write(root); write(rk); write(dhs); dhr?.let(::write); cks?.let(::write); ckr?.let(::write); write(start); estatica?.let(::write)
                writeInt(ns); writeInt(nr); writeInt(pn)
                writeShort(skipped.size)
                for ((k, sk) in skipped) {
                    write(hex(k.substringBefore(':'))); writeInt(k.substringAfter(':').toInt()); write(sk.mk); writeLong(sk.quando)
                }
                writeShort(seen.size)
                for (s in seen) write(hex(s))
                writeShort(refused.size)
                for (s in refused) write(hex(s))
            }
            return bytes.toByteArray()
        }

        companion object {
            /** Se [b] é um estado da 1.8 ("RCV1"): o cofre grava-o logo no formato novo, com as datas. */
            fun antigo(b: ByteArray): Boolean =
                b.size >= 4 && ((b[0].toInt() and 0xff) shl 24 or ((b[1].toInt() and 0xff) shl 16) or ((b[2].toInt() and 0xff) shl 8) or (b[3].toInt() and 0xff)) == MAGIC

            /**
             * O inverso de [encode]; null se os bytes não forem um estado válido. Lê também o estado da
             * 1.8 ("RCV1", sempre versão 1): as saltadas dele, que não tinham data, contam a partir de
             * [agora] (o prazo começa quando a 1.9 as vê pela primeira vez).
             */
            fun decode(b: ByteArray, agora: Long = relogio()): Estado? = runCatching {
                DataInputStream(b.inputStream()).run {
                    val magic = readInt()
                    require(magic == MAGIC || magic == MAGIC_2)
                    val novo = magic == MAGIC_2
                    val versao = if (novo) readUnsignedByte() else 1
                    require(versao == 1 || versao == 2)
                    val f = readUnsignedByte()
                    require(f and (if (novo) 0xc0 else 0xe0) == 0)
                    fun bytes(n: Int) = ByteArray(n).also { readFully(it) }
                    val root = bytes(16)
                    val rk = bytes(32)
                    val dhs = bytes(32)
                    val dhr = if (f and 4 != 0) bytes(32) else null
                    val cks = if (f and 8 != 0) bytes(32) else null
                    val ckr = if (f and 16 != 0) bytes(32) else null
                    val start = bytes(32)
                    val estatica = if (f and 32 != 0) bytes(32) else null
                    require(estatica == null || versao == 2)
                    val ns = readInt(); val nr = readInt(); val pn = readInt()
                    require(ns >= 0 && nr >= 0 && pn >= 0)
                    val skipped = LinkedHashMap<String, Saltada>()
                    repeat(readUnsignedShort().also { require(it <= MAX_STORED) }) {
                        val dh = bytes(32); val n = readInt(); val mk = bytes(32)
                        skipped[key(dh, n)] = Saltada(mk, if (novo) readLong() else agora)
                    }
                    val seen = ArrayList<String>()
                    repeat(readUnsignedShort().also { require(it <= MAX_SEEN) }) { seen += hex(bytes(16)) }
                    val refused = ArrayList<String>()
                    repeat(readUnsignedShort().also { require(it <= MAX_SEEN) }) { refused += hex(bytes(16)) }
                    require(read() == -1)
                    Estado(root, rk, dhs, dhr, cks, ckr, ns, nr, pn, f and 1 != 0, f and 2 != 0, start, skipped, seen, refused, versao, estatica)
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
        /** 1 (só o código) ou 2 (ligada às chaves PGP). */
        val versao: Int = 1,
        /** 1.15: até quando a mensagem se mostra (milissegundos do relógio), ou null se não tem prazo. */
        val ate: Long? = null,
    )

    /** O que uma mensagem traz por dentro: o texto e, se tiver prazo, até quando se mostra. */
    internal class Claro(val texto: String, val ate: Long?)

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
        val (rk, cks) = kdfRk(rootOf(pairSecret), dh(s, their), 1)
        val pub = s.generatePublicKey().encoded
        return Estado(rootId(pairSecret), rk, s.encoded, their, cks, null, 0, 0, 0, mine = true, confirmed = false, start = pub).also { it.seen += startId(pub) }
    }

    /**
     * Começa uma conversa da versão 2 com o contacto: [eu] é a minha chave estática (privada, da
     * subchave de encriptação PGP) e [ele] a dele (pública, 32 bytes). A primeira mensagem já se
     * pode enviar; só o dono de [ele] a lê.
     */
    fun startV2(pairSecret: ByteArray, eu: X25519PrivateKeyParameters, ele: ByteArray): Estado {
        val e = X25519PrivateKeyParameters(random)
        val ePub = e.generatePublicKey().encoded
        val euPub = eu.generatePublicKey().encoded
        val (rk, cks) = kdfComeco(psk(pairSecret, euPub, ele), ePub, dh(e, ele), dh(eu, ele))
        return Estado(
            rootId(pairSecret), rk, e.encoded, ele.copyOf(), cks, null, 0, 0, 0, mine = true, confirmed = false, start = ePub,
            versao = 2, estatica = euPub,
        ).also { it.seen += startId(ePub) }
    }

    /**
     * Ponto 12: apaga de [s] as chaves saltadas guardadas há [PRAZO_SALTADAS] ou mais. Uma data no
     * futuro (o relógio andou para trás) passa a ser agora, para o prazo nunca ficar maior do que 7
     * dias do relógio atual. Devolve true se mudou alguma coisa.
     */
    fun purge(s: Estado, agora: Long = relogio()): Boolean {
        var changed = false
        val it = s.skipped.entries.iterator()
        while (it.hasNext()) {
            val sk = it.next().value
            if (sk.quando > agora) { sk.quando = agora; changed = true }
            if (agora - sk.quando >= PRAZO_SALTADAS) { sk.mk.fill(0); it.remove(); changed = true }
        }
        return changed
    }

    private fun trim(l: ArrayList<String>) { while (l.size > MAX_SEEN) l.removeAt(0) }

    private fun startId(start: ByteArray) = hex(MessageDigest.getInstance("SHA-256").digest(start).copyOf(16))

    // -----------------------------------------------------------------------------------------
    // Enviar e receber

    /**
     * Cifra [texto] na conversa: devolve os bytes da mensagem (o estado avança). [ate] (1.15): até quando
     * se mostra a quem a recebe (milissegundos do relógio, arredondados ao minuto para cima), ou null.
     */
    fun encrypt(estado: Estado, texto: String, ate: Long? = null): ByteArray {
        val plain = texto.toByteArray(Charsets.UTF_8)
        if (plain.size > MAX_TEXT) throw PgpError("A mensagem é comprida de mais para a conversa privada (máximo ${MAX_TEXT / 1000} mil caracteres).")
        val cks = estado.cks ?: throw PgpError("Esta conversa ainda não pode enviar.")
        if (estado.ns >= 0xffff) throw PgpError("Mandaste mensagens de mais sem resposta. Começa uma conversa nova.")
        val (next, mk) = kdfCk(cks)
        val fim = ate?.let { Math.floorDiv(it + MINUTO - 1, MINUTO).coerceIn(0, 0xffffffffL) }
        val header = header(estado.versao or (if (fim != null) PRAZO else 0), X25519PrivateKeyParameters(estado.dhs).generatePublicKey().encoded, estado.pn, estado.ns)
        estado.cks = next
        estado.ns++
        return header + seal(mk, header, if (fim != null) ByteArray(4) { (fim ushr (24 - 8 * it)).toByte() } + plain else plain)
    }

    /**
     * Abre uma mensagem do contacto. [estado]: a conversa que há com ele (ou null). Devolve null se a
     * mensagem não abrir com esta conversa nem como o começo de uma nova (repetida, já aberta, de
     * outra conversa ou alterada). O [estado] dado nunca muda: o estado novo vem em [Aberta.estado],
     * para guardar antes de mostrar o texto (já sem as saltadas fora de prazo).
     *
     * Versão 2: [estaticas] são as chaves estáticas (as minhas privadas e as públicas do contacto).
     * Sem elas, uma mensagem que precise delas (um começo, ou a primeira resposta a uma conversa que
     * eu comecei) lança [PrecisaDaChave]: pede-se a palavra-passe e chama-se outra vez.
     * Com [novasV1] a false (o contacto já usou a versão 2), um começo da versão 1 que abriria lança
     * [ComecoAntigo]: só pode vir de quem sabe o código e quer voltar ao mais fraco.
     */
    fun decrypt(
        estado: Estado?, pairSecret: ByteArray, myFpr: String, msg: ByteArray,
        estaticas: Estaticas? = null, novasV1: Boolean = true,
    ): Aberta? {
        if (msg.size < HEADER + 16 + Quinas.TAG) return null
        val v = msg[0].toInt() and PRAZO.inv()
        if (v != 1 && v != 2) return null
        val header = msg.copyOfRange(0, HEADER)
        val dh = header.copyOfRange(1, 33)
        val pn = u16(header, 33)
        val n = u16(header, 35)
        val body = msg.copyOfRange(HEADER, msg.size)
        // A conversa que há, sem as saltadas fora de prazo (numa cópia: o estado dado nunca muda).
        val keep = estado?.takeIf { belongs(it, pairSecret) }?.copy()?.also { purge(it) }
        // Uma chave minha de volta (uma mensagem minha reenviada): nunca é do contacto, e não vale
        // pedir a palavra-passe por ela.
        if (keep != null && (X25519PrivateKeyParameters(keep.dhs).generatePublicKey().encoded.contentEquals(dh) || (keep.mine && keep.start.contentEquals(dh)))) {
            return null
        }
        if (keep != null && keep.versao == v) {
            val s = keep.copy()
            // 1. Uma mensagem saltada antes (perdida ou atrasada), dentro do prazo.
            s.skipped.remove(key(dh, n))?.let { sk ->
                val t = abrir(sk.mk, header, body) ?: return@let
                s.confirmed = true
                return Aberta(t.texto, s, nova = false, atrasada = true, versao = v, ate = t.ate)
            }
            // 2. Na corrente atual, ou com uma chave nova do contacto (catraca DH). Na versão 2, a
            //    primeira resposta a uma conversa que eu comecei precisa da minha chave estática.
            val novaCorrente = s.dhr == null || !s.dhr!!.contentEquals(dh)
            if (novaCorrente && s.estatica != null && estaticas == null) throw PrecisaDaChave()
            runCatching { advance(s, dh, pn, n, header, body, estaticas) }.getOrNull()?.let { t ->
                s.confirmed = true
                return Aberta(t.texto, s, nova = false, atrasada = false, versao = v, ate = t.ate)
            }
        }
        // 3. O começo de uma conversa nova, pelo contacto.
        val id = startId(dh)
        // Uma mensagem de uma conversa que já foi esta: já abriu (ou é velha de mais) e não volta a abrir.
        if (keep != null && id in keep.seen) return null
        // Da corrente que já recebo, ou de uma com saltadas guardadas: já abriu, ou foi alterada.
        // Um começo traz sempre uma chave nova, por isso não é um começo (nem pede a palavra-passe).
        if (keep != null && (keep.dhr?.contentEquals(dh) == true || keep.skipped.keys.any { it.startsWith(hex(dh) + ":") })) return null
        val (fresh, t) = if (v == 1) {
            // Versão 1: com a chave inicial deste telemóvel, que sai do código.
            val f = runCatching { accept(pairSecret, myFpr, dh) }.getOrNull() ?: return null
            val t = runCatching { advance(f, dh, pn, n, header, body, null) }.getOrNull() ?: return null
            if (!novasV1) throw ComecoAntigo()
            f to t
        } else {
            acceptV2(pairSecret, estaticas ?: throw PrecisaDaChave(), dh, pn, n, header, body) ?: return null
        }
        val adopt = when {
            keep == null -> true
            id in keep.refused -> false
            // As duas pessoas começaram ao mesmo tempo (ainda sem resposta): fica a conversa com a
            // chave de início menor, dos dois lados (cada um adota a do outro só se for menor). Se
            // uma é da versão 1 e a outra da 2, fica a da versão 1, dos dois lados: quem ainda tem a
            // 1.8 só lê essa (encontrado no teste-barreira da 1.9: à sorte, metade das vezes ficava a
            // da versão 2 e o contacto da 1.8 deixava de ler). Com a fixação, a da versão 1 nem chega aqui.
            keep.mine && !keep.confirmed -> if (v != keep.versao) v == 1 else compare(dh, keep.start) < 0
            else -> true // o contacto recomeçou (p. ex. mudou de telemóvel ou restaurou um backup)
        }
        if (!adopt) {
            val k = keep!!.copy()
            if (id !in k.refused) k.refused += id
            trim(k.refused)
            return Aberta(t.texto, k, nova = true, atrasada = false, paralela = true, versao = v, ate = t.ate)
        }
        keep?.let { old -> fresh.seen += old.seen; fresh.refused += old.refused }
        fresh.seen += id
        trim(fresh.seen)
        trim(fresh.refused)
        return Aberta(t.texto, fresh, nova = true, atrasada = false, versao = v, ate = t.ate)
    }

    /** O estado de quem recebe o começo de uma conversa: a chave inicial, e logo a resposta pronta. */
    private fun accept(pairSecret: ByteArray, myFpr: String, theirStart: ByteArray): Estado {
        val (rk1, ckr) = kdfRk(rootOf(pairSecret), dh(prekey(pairSecret, myFpr), theirStart), 1)
        val r = X25519PrivateKeyParameters(random)
        val (rk2, cks) = kdfRk(rk1, dh(r, theirStart), 1)
        return Estado(rootId(pairSecret), rk2, r.encoded, theirStart, cks, ckr, 0, 0, 0, mine = false, confirmed = true, start = theirStart)
    }

    /**
     * Versão 2: o começo de uma conversa do contacto, experimentado com cada par de chaves estáticas
     * (as minhas privadas × as públicas dele; quase sempre uma de cada). Devolve o estado e o texto,
     * ou null se nenhum par o abrir.
     */
    private fun acceptV2(
        pairSecret: ByteArray, e: Estaticas, theirStart: ByteArray, pn: Int, n: Int, header: ByteArray, body: ByteArray,
    ): Pair<Estado, Claro>? {
        for (eu in e.minhas) for (ele in e.dele) {
            val f = runCatching { acceptV2(pairSecret, eu, ele, theirStart) }.getOrNull() ?: continue
            val t = runCatching { advance(f, theirStart, pn, n, header, body, null) }.getOrNull() ?: continue
            return f to t
        }
        return null
    }

    /** O estado de quem recebe o começo da versão 2 (es e ss com a minha chave estática), e logo a resposta pronta (ee e se). */
    private fun acceptV2(pairSecret: ByteArray, eu: X25519PrivateKeyParameters, ele: ByteArray, theirStart: ByteArray): Estado {
        val euPub = eu.generatePublicKey().encoded
        val (rk1, ckr) = kdfComeco(psk(pairSecret, ele, euPub), theirStart, dh(eu, theirStart), dh(eu, ele))
        val r = X25519PrivateKeyParameters(random)
        val (rk2, cks) = kdfResposta(rk1, dh(r, theirStart), dh(r, ele))
        return Estado(
            rootId(pairSecret), rk2, r.encoded, theirStart, cks, ckr, 0, 0, 0, mine = false, confirmed = true, start = theirStart, versao = 2,
        )
    }

    /** Avança [s] até à mensagem [n] da corrente de [dh] e abre-a; lança exceção se não abrir. */
    private fun advance(s: Estado, dh: ByteArray, pn: Int, n: Int, header: ByteArray, body: ByteArray, estaticas: Estaticas?): Claro {
        if (s.dhr == null || !s.dhr.contentEquals(dh)) {
            skip(s, pn)
            // Catraca DH: a chave nova do contacto muda a raiz duas vezes (a corrente dele e a minha).
            s.pn = s.ns
            s.ns = 0
            s.nr = 0
            s.dhr = dh
            val ee = dh(X25519PrivateKeyParameters(s.dhs), dh)
            val pendente = s.estatica
            val (rk1, ckr) = if (pendente == null) kdfRk(s.rk, ee, s.versao) else {
                // Versão 2, a primeira resposta a uma conversa que eu comecei: junta "se" (a minha
                // chave estática com a chave nova do contacto). Só o dono da chave estática a lê.
                val eu = estaticas?.minhas?.firstOrNull { MessageDigest.isEqual(it.generatePublicKey().encoded, pendente) }
                    ?: error("falta a chave estática")
                kdfResposta(s.rk, ee, dh(eu, dh))
            }
            s.estatica = null
            val mine = X25519PrivateKeyParameters(random)
            val (rk2, cks) = kdfRk(rk1, dh(mine, dh), s.versao)
            s.rk = rk2
            s.ckr = ckr
            s.cks = cks
            s.dhs = mine.encoded
        }
        skip(s, n)
        val (next, mk) = kdfCk(s.ckr ?: error("sem corrente"))
        s.ckr = next
        s.nr++
        return abrir(mk, header, body) ?: error("não abre")
    }

    /** Guarda as chaves das mensagens que faltam até [until] na corrente de receção. */
    private fun skip(s: Estado, until: Int) {
        val ckr = s.ckr ?: return // ainda não há corrente de receção: não há nada a saltar
        if (until > s.nr + MAX_SKIP) error("saltos de mais")
        var ck = ckr
        while (s.nr < until) {
            val (next, mk) = kdfCk(ck)
            s.skipped[key(s.dhr!!, s.nr)] = Saltada(mk, relogio())
            ck = next
            s.nr++
        }
        s.ckr = ck
        while (s.skipped.size > MAX_STORED) s.skipped.remove(s.skipped.keys.first())?.mk?.fill(0)
    }

    // -----------------------------------------------------------------------------------------
    // Peças. As de derivação são "internal" (só este módulo as vê) porque os testes de ataque
    // (ConversaV2Test) fazem de atacante com o código da própria app, trocando só o que o atacante
    // não sabe: assim, se uma defesa for tirada, o ataque passa e o teste falha (controlo negativo).

    internal fun header(versao: Int, dh: ByteArray, pn: Int, n: Int) =
        byteArrayOf(versao.toByte()) + dh + byteArrayOf((pn ushr 8).toByte(), pn.toByte(), (n ushr 8).toByte(), n.toByte())

    private fun u16(b: ByteArray, i: Int) = ((b[i].toInt() and 0xff) shl 8) or (b[i + 1].toInt() and 0xff)

    private fun key(dh: ByteArray, n: Int) = hex(dh) + ":" + n

    /** O texto fechado com a chave da mensagem: Quinas por dentro, ChaCha20-Poly1305 por fora (cabeçalho autenticado). */
    internal fun seal(mk: ByteArray, header: ByteArray, plain: ByteArray): ByteArray {
        val (ka, kq) = messageKeys(mk, header[0].toInt())
        return aead(true, ka, header, Quinas.seal(kq, ByteArray(16), plain))
    }

    internal fun open(mk: ByteArray, header: ByteArray, body: ByteArray): String? = abrir(mk, header, body)?.texto

    private fun abrir(mk: ByteArray, header: ByteArray, body: ByteArray): Claro? {
        val (ka, kq) = messageKeys(mk, header[0].toInt())
        val inner = runCatching { aead(false, ka, header, body) }.getOrNull() ?: return null
        val plain = Quinas.open(kq, ByteArray(16), inner) ?: return null
        val comPrazo = header[0].toInt() and PRAZO != 0
        if (comPrazo && plain.size < 4) return null
        val ate = if (comPrazo) (0 until 4).fold(0L) { n, i -> (n shl 8) or (plain[i].toLong() and 0xff) } * MINUTO else null
        val texto = java.nio.ByteBuffer.wrap(plain).apply { if (comPrazo) position(4) }
        return runCatching { Claro(Charsets.UTF_8.newDecoder().decode(texto).toString(), ate) }.getOrNull()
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

    private fun messageKeys(mk: ByteArray, versao: Int): Pair<ByteArray, ByteArray> {
        val prazo = if (versao and PRAZO != 0) " com prazo" else ""
        val k = hkdf(mk, ByteArray(32), "Reczi conversa v${versao and PRAZO.inv()} / mensagem$prazo", 64)
        return k.copyOfRange(0, 32) to k.copyOfRange(32, 64)
    }

    private fun kdfRk(rk: ByteArray, dhOut: ByteArray, versao: Int): Pair<ByteArray, ByteArray> {
        val k = hkdf(dhOut, rk, "Reczi conversa v$versao / catraca", 64)
        return k.copyOfRange(0, 32) to k.copyOfRange(32, 64)
    }

    /**
     * Versão 2, o "psk" do KKpsk0 (misturado primeiro): o segredo do par (o código) com o resumo do
     * protocolo e das duas chaves estáticas, pela ordem de quem começa ([sI]) e de quem recebe ([sR]).
     */
    internal fun psk(pairSecret: ByteArray, sI: ByteArray, sR: ByteArray): ByteArray {
        val h = MessageDigest.getInstance("SHA-256").run { update(PROTOCOLO); update(sI); update(sR); digest() }
        return hkdf(pairSecret, h, "Reczi conversa v2 / psk", 32)
    }

    private val PROTOCOLO = "Reczi conversa v2 / Noise_KKpsk0_25519 / Double Ratchet".toByteArray(Charsets.UTF_8)

    /** Versão 2, a primeira corrente de quem começa: a chave nova [ePub], es e ss. */
    internal fun kdfComeco(ck: ByteArray, ePub: ByteArray, es: ByteArray, ss: ByteArray): Pair<ByteArray, ByteArray> {
        val k = hkdf(ePub + es + ss, ck, "Reczi conversa v2 / começo", 64)
        return k.copyOfRange(0, 32) to k.copyOfRange(32, 64)
    }

    /** Versão 2, a primeira resposta: ee e se. */
    internal fun kdfResposta(rk: ByteArray, ee: ByteArray, se: ByteArray): Pair<ByteArray, ByteArray> {
        val k = hkdf(ee + se, rk, "Reczi conversa v2 / resposta", 64)
        return k.copyOfRange(0, 32) to k.copyOfRange(32, 64)
    }

    /** A catraca simétrica: (chave seguinte da corrente, chave da mensagem). */
    internal fun kdfCk(ck: ByteArray) = hmac(ck, byteArrayOf(2)) to hmac(ck, byteArrayOf(1))

    /** X25519; recusa as chaves que dão um segredo nulo (pontos de ordem baixa). */
    internal fun dh(priv: X25519PrivateKeyParameters, pub: ByteArray): ByteArray {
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
