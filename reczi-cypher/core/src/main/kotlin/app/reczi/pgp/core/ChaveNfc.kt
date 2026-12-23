package app.reczi.pgp.core

import org.bouncycastle.openpgp.PGPPublicKeyRing
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest

/**
 * Passar a chave pública de um telemóvel para outro por NFC (ponto 16, 1.11).
 *
 * Um telemóvel faz de cartão (no Android, um HostApduService) e o outro lê-o (enableReaderMode com
 * IsoDep). Um telemóvel em modo de leitor deixa de poder fazer de cartão, por isso é um toque para
 * cada sentido. Aqui fica só o protocolo, sem nada do Android, para se testar no computador.
 *
 * O NFC só transporta: não prova de quem é a chave. A chave lida entra pelo caminho de importar de
 * sempre (o mesmo do QR), e a impressão digital confirma-se com a pessoa à frente.
 *
 * O protocolo (versão 1), em APDU curtos:
 *  - o leitor escolhe a app pelo AID: `00 A4 04 00 07 <AID> 00`; o cartão responde com a versão (1
 *    byte), o tamanho da chave (4 bytes) e o SHA-256 dela (32 bytes), e `90 00`;
 *  - o leitor pede cada parte pelo número n (0, 1, 2…): `80 B0 <n, 2 bytes> 00`; o cartão responde
 *    com a parte ([PARTE] bytes; a última com o que sobra) e `90 00`.
 *
 * O cartão não guarda estado entre pedidos. Sem uma partilha aberta, responde a tudo `6A 82` ("não
 * encontrado"). O leitor desconfia do cartão: só aceita até [MAX_BYTES] (o máximo do QR), sabe
 * antes de começar quantos pedidos vai fazer, recusa partes do tamanho errado, confere o SHA-256 no
 * fim e desiste ao fim de [PRAZO_MS].
 */
object ChaveNfc {
    /** O AID desta app: começa por F (a gama dos AID privados) e tem 7 bytes, tirados ao acaso. */
    const val AID_HEX = "F0CA9FC9956691"
    private val AID_FIXO = AID_HEX.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    val AID: ByteArray get() = AID_FIXO.copyOf()

    const val VERSAO: Byte = 1
    /** Bytes por parte: cabe num APDU curto (até 256 bytes de resposta), com folga. */
    const val PARTE = 240
    /** O mesmo máximo do QR (40 códigos de 1100 bytes). */
    const val MAX_BYTES = Qr.MAX_KEY_BYTES
    /** O tempo máximo de uma leitura inteira, para um cartão lento não prender o leitor. */
    const val PRAZO_MS = 20_000L

    private const val CABECALHO = 1 + 4 + 32
    private val OK = byteArrayOf(0x90.toByte(), 0x00)
    private val NAO_ENCONTRADO = byteArrayOf(0x6A, 0x82.toByte())
    private val TAMANHO_ERRADO = byteArrayOf(0x67, 0x00)
    private val PARTE_ERRADA = byteArrayOf(0x6B, 0x00)
    private val INSTRUCAO_DESCONHECIDA = byteArrayOf(0x6D, 0x00)
    private val CLASSE_DESCONHECIDA = byteArrayOf(0x6E, 0x00)

    /** O primeiro pedido do leitor: escolher esta app pelo AID. */
    val SELECT: ByteArray get() = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, AID_FIXO.size.toByte()) + AID_FIXO + byteArrayOf(0x00)

    /** O pedido da parte [n]. */
    fun pedirParte(n: Int): ByteArray {
        require(n in 0..0xFFFF) { "parte $n" }
        return byteArrayOf(0x80.toByte(), 0xB0.toByte(), (n ushr 8).toByte(), n.toByte(), 0x00)
    }

    /**
     * A chave que um telemóvel mostra enquanto o ecrã "Partilhar por NFC" está aberto. De fora do
     * núcleo só se cria com [de], que só aceita a parte pública de uma chave: uma chave privada nem
     * chega a compilar.
     */
    class Partilha internal constructor(internal val bytes: ByteArray) {
        init {
            if (bytes.isEmpty() || bytes.size > MAX_BYTES) throw PgpError("Esta chave é demasiado grande para passar por NFC.")
        }

        internal val cabecalho: ByteArray =
            byteArrayOf(VERSAO) + ByteBuffer.allocate(4).putInt(bytes.size).array() + MessageDigest.getInstance("SHA-256").digest(bytes)
        internal val partes = (bytes.size + PARTE - 1) / PARTE

        companion object {
            fun de(chave: PGPPublicKeyRing) = Partilha(chave.encoded)
        }
    }

    /** A resposta do cartão ao pedido [apdu]. Sem [partilha] (o ecrã de partilha fechado), é sempre `6A 82`. */
    fun resposta(apdu: ByteArray, partilha: Partilha?): ByteArray {
        if (partilha == null) return NAO_ENCONTRADO.copyOf()
        if (apdu.size < 4) return TAMANHO_ERRADO.copyOf()
        val classe = apdu[0]
        val instrucao = apdu[1]
        return when {
            classe == 0x00.toByte() && instrucao == 0xA4.toByte() ->
                if (eOSelectDestaApp(apdu)) partilha.cabecalho + OK else NAO_ENCONTRADO.copyOf()
            classe == 0x80.toByte() && instrucao == 0xB0.toByte() -> {
                if (apdu.size != 5 || apdu[4] != 0x00.toByte()) return TAMANHO_ERRADO.copyOf()
                val n = ((apdu[2].toInt() and 0xFF) shl 8) or (apdu[3].toInt() and 0xFF)
                if (n >= partilha.partes) return PARTE_ERRADA.copyOf()
                partilha.bytes.copyOfRange(n * PARTE, minOf(partilha.bytes.size, (n + 1) * PARTE)) + OK
            }
            classe == 0x00.toByte() || classe == 0x80.toByte() -> INSTRUCAO_DESCONHECIDA.copyOf()
            else -> CLASSE_DESCONHECIDA.copyOf()
        }
    }

    /** `00 A4 04 00 07 <AID>`, com ou sem `Le = 00` no fim (casos 3 e 4 da ISO 7816-4). */
    private fun eOSelectDestaApp(apdu: ByteArray): Boolean {
        val n = AID_FIXO.size
        if (apdu[2] != 0x04.toByte() || apdu[3] != 0x00.toByte()) return false
        if (apdu.size != 5 + n && apdu.size != 6 + n) return false
        if (apdu[4] != n.toByte()) return false
        if (apdu.size == 6 + n && apdu[5 + n] != 0x00.toByte()) return false
        return apdu.copyOfRange(5, 5 + n).contentEquals(AID_FIXO)
    }

    private const val NAO_PERCEBO = "O outro telemóvel respondeu uma coisa que não percebo. Tenta outra vez; se não der, usem o QR."

    /**
     * Lê a chave de um cartão. [transceive] manda um pedido e devolve a resposta (no Android,
     * IsoDep.transceive). Devolve os bytes da chave, que depois entram pelo caminho de importar de
     * sempre. Qualquer falha é um [PgpError] com uma explicação para quem está a ler.
     */
    fun ler(transceive: (ByteArray) -> ByteArray, relogio: () -> Long = System::nanoTime): ByteArray {
        val inicio = relogio()
        fun pedir(apdu: ByteArray, primeiro: Boolean): ByteArray {
            val r = try {
                transceive(apdu)
            } catch (e: IOException) {
                throw PgpError("A ligação perdeu-se a meio. Encosta os telemóveis outra vez e não os afastes até ao fim.", e)
            }
            if (relogio() - inicio > PRAZO_MS * 1_000_000) throw PgpError("A leitura demorou demais. Encosta os telemóveis outra vez.")
            if (r.size < 2) throw PgpError(NAO_PERCEBO)
            val sw = r.copyOfRange(r.size - 2, r.size)
            if (sw.contentEquals(NAO_ENCONTRADO)) throw PgpError(
                if (primeiro) "O outro telemóvel não está a partilhar uma chave. Nele, abre ☰ > As minhas chaves e carrega em \"Partilhar por NFC\"."
                else "O outro telemóvel deixou de partilhar a meio (o ecrã fechou-se?). Tenta outra vez."
            )
            if (!sw.contentEquals(OK)) throw PgpError(NAO_PERCEBO)
            return r.copyOf(r.size - 2)
        }

        val cabecalho = pedir(SELECT, primeiro = true)
        if (cabecalho.size != CABECALHO) throw PgpError(NAO_PERCEBO)
        if (cabecalho[0] != VERSAO) throw PgpError(
            "O outro telemóvel tem outra versão da app, que passa a chave de outra maneira. Atualizem as duas, ou usem o QR."
        )
        val tamanho = ByteBuffer.wrap(cabecalho, 1, 4).int
        if (tamanho <= 0 || tamanho > MAX_BYTES) throw PgpError(
            "A chave do outro telemóvel tem um tamanho que não aceito ($tamanho bytes; o máximo é $MAX_BYTES)."
        )
        val soma = cabecalho.copyOfRange(5, CABECALHO)
        val partes = (tamanho + PARTE - 1) / PARTE
        val chave = ByteArrayOutputStream(tamanho)
        for (n in 0 until partes) {
            val parte = pedir(pedirParte(n), primeiro = false)
            if (parte.size != minOf(PARTE, tamanho - n * PARTE)) throw PgpError("Uma parte da chave chegou com o tamanho errado. Tenta outra vez.")
            chave.write(parte)
        }
        val bytes = chave.toByteArray()
        if (!MessageDigest.isEqual(MessageDigest.getInstance("SHA-256").digest(bytes), soma)) {
            throw PgpError("A chave chegou estragada (não bate com a soma de controlo). Tenta outra vez.")
        }
        return bytes
    }
}
