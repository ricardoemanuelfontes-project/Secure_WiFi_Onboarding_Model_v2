package app.reczi.pgp.core

import org.bouncycastle.bcpg.BCPGInputStream
import org.bouncycastle.bcpg.PacketTags
import java.io.IOException
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Ponto 16 (1.11): passar a chave pública por NFC. Um telemóvel faz de cartão e o outro lê-o. Aqui o
 * leitor liga-se ao cartão no mesmo processo, sem Android, e atacam-se os dois lados: pedidos hostis
 * ao cartão, cartões hostis ao leitor. Os limites são o tamanho máximo do QR, um número de pedidos
 * fixado antes de começar, e um prazo para a leitura inteira.
 */
class ChaveNfcTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()

    private fun hex(b: ByteArray) = b.joinToString("") { "%02X".format(it) }
    private fun sw(r: ByteArray) = hex(r.copyOfRange(r.size - 2, r.size))
    private fun partilha(n: Int) = ChaveNfc.Partilha(Random(n).nextBytes(n))
    private fun pedidosPara(n: Int) = 1 + (n + ChaveNfc.PARTE - 1) / ChaveNfc.PARTE

    /** Um leitor ligado a um cartão, que conta os pedidos. */
    private class Ligacao(val cartao: (ByteArray) -> ByteArray) {
        var pedidos = 0
        fun ler(): ByteArray = ChaveNfc.ler({ pedidos++; cartao(it) })
    }

    private fun pacotes(b: ByteArray): List<Int> {
        val i = BCPGInputStream(b.inputStream())
        val tags = mutableListOf<Int>()
        while (i.nextPacketTag() >= 0) {
            tags += i.nextPacketTag()
            i.readPacket()
        }
        return tags
    }

    // ------------------------------------------------------------------ ida e volta

    @Test
    fun umaChavePassaDeUmTelemovelParaOOutro() {
        for (rsa in listOf(false, true)) {
            val cert = Pgp.certificateOf(Pgp.generate("Ana", "ana@exemplo.pt", pass, rsa = rsa))
            val p = ChaveNfc.Partilha.de(cert)
            val l = Ligacao { ChaveNfc.resposta(it, p) }
            val lido = l.ler()
            assertContentEquals(cert.encoded, lido, "rsa=$rsa")
            assertEquals(Pgp.fingerprint(cert), Pgp.fingerprint(Pgp.parseCertificates(lido).single()))
            // Um pedido para começar e um por cada parte: nem mais, nem menos.
            assertEquals(pedidosPara(lido.size), l.pedidos, "rsa=$rsa, ${lido.size} bytes")
            if (rsa) assertTrue(l.pedidos > 5, "uma chave RSA vai em várias partes: ${l.pedidos} pedidos")
        }
    }

    @Test
    fun osTamanhosNaFronteiraDasPartes() {
        val max = ChaveNfc.MAX_BYTES
        assertEquals(Qr.MAX_KEY_BYTES, max, "o mesmo máximo do QR")
        for (n in listOf(1, 2, 239, 240, 241, 479, 480, 481, max - 1, max)) {
            val p = partilha(n)
            val l = Ligacao { ChaveNfc.resposta(it, p) }
            assertContentEquals(p.bytes, l.ler(), "$n bytes")
            assertEquals(pedidosPara(n), l.pedidos, "$n bytes")
        }
        // Vazia, ou maior do que cabe no QR: não se partilha.
        for (n in listOf(0, max + 1)) assertFailsWith<PgpError>("$n bytes") { ChaveNfc.Partilha(ByteArray(n)) }
    }

    @Test
    fun oCartaoSoServeAParteDaChaveQueEPublica() {
        val chave = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val lido = Ligacao { ChaveNfc.resposta(it, ChaveNfc.Partilha.de(Pgp.certificateOf(chave))) }.ler()
        val tags = pacotes(lido)
        assertTrue(PacketTags.SECRET_KEY !in tags && PacketTags.SECRET_SUBKEY !in tags, "$tags")
        assertTrue(PacketTags.PUBLIC_KEY in tags && PacketTags.PUBLIC_SUBKEY in tags, "controlo: $tags")
        // Controlo do instrumento: na chave privada, a mesma contagem encontra os pacotes secretos.
        assertTrue(PacketTags.SECRET_KEY in pacotes(chave.encoded))
    }

    // ------------------------------------------------------------------ o cartão

    @Test
    fun semPartilhaAbertaOCartaoNaoDaNada() {
        val p = partilha(500)
        assertEquals("9000", sw(ChaveNfc.resposta(ChaveNfc.SELECT, p)), "controlo: com a partilha aberta responde")
        for (apdu in listOf(ChaveNfc.SELECT, ChaveNfc.pedirParte(0), ChaveNfc.pedirParte(1), ByteArray(0), byteArrayOf(0x7F))) {
            assertEquals("6A82", hex(ChaveNfc.resposta(apdu, null)), "sem partilha, ${hex(apdu)} só recebe 'não encontrado'")
        }
        // O leitor diz o que se passa, sem insistir.
        val l = Ligacao { ChaveNfc.resposta(it, null) }
        val e = assertFailsWith<PgpError> { l.ler() }
        assertTrue("não está a partilhar" in e.message!!, e.message)
        assertEquals(1, l.pedidos)
    }

    @Test
    fun oCartaoRecusaPedidosMalFeitos() {
        val p = partilha(1000) // 5 partes, da 0 à 4
        val aid = ChaveNfc.AID
        val outroAid = aid.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        fun select(p2: Int, corpo: ByteArray, lc: Int = corpo.size, le: ByteArray = byteArrayOf(0)) =
            byteArrayOf(0x00, 0xA4.toByte(), 0x04, p2.toByte(), lc.toByte()) + corpo + le
        val casos = listOf(
            "SELECT de outro AID" to select(0, outroAid) to "6A82",
            "SELECT com o AID cortado" to select(0, aid.copyOf(aid.size - 1)) to "6A82",
            "SELECT com um byte a mais no AID" to select(0, aid + 0x00) to "6A82",
            "SELECT com o Lc errado" to select(0, aid, lc = aid.size + 1) to "6A82",
            "SELECT com Le diferente de 00" to select(0, aid, le = byteArrayOf(0x10)) to "6A82",
            "SELECT com P2 0C" to select(0x0C, aid) to "6A82",
            "SELECT sem corpo" to byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00) to "6A82",
            "parte que não existe" to ChaveNfc.pedirParte(5) to "6B00",
            "parte 65535" to ChaveNfc.pedirParte(0xFFFF) to "6B00",
            "parte sem Le" to ChaveNfc.pedirParte(0).copyOf(4) to "6700",
            "parte com um byte a mais" to ChaveNfc.pedirParte(0) + 0x00 to "6700",
            "parte com Le diferente de 00" to ChaveNfc.pedirParte(0).also { it[4] = 0x10 } to "6700",
            "instrução que não existe" to byteArrayOf(0x80.toByte(), 0xCA.toByte(), 0, 0, 0) to "6D00",
            "classe que não existe" to byteArrayOf(0x90.toByte(), 0xB0.toByte(), 0, 0, 0) to "6E00",
            "vazio" to ByteArray(0) to "6700",
            "três bytes" to byteArrayOf(0x00, 0xA4.toByte(), 0x04) to "6700",
        )
        for ((c, esperado) in casos) {
            val (nome, apdu) = c
            assertEquals(esperado, hex(ChaveNfc.resposta(apdu, p)), nome)
        }
        // Controlos: o SELECT sem Le (caso 3 da ISO 7816-4) e a última parte servem.
        assertEquals("9000", sw(ChaveNfc.resposta(select(0, aid, le = ByteArray(0)), p)))
        assertEquals(1000 - 4 * ChaveNfc.PARTE + 2, ChaveNfc.resposta(ChaveNfc.pedirParte(4), p).size)
    }

    @Test
    fun oCartaoSoDaDadosAPedidosBemFeitos() {
        // Oráculo: a resposta certa a cada pedido, calculada à parte.
        val p = partilha(1000)
        val cabecalho = byteArrayOf(1) + ByteBuffer.allocate(4).putInt(1000).array() +
            MessageDigest.getInstance("SHA-256").digest(p.bytes)
        val validos = mutableMapOf(ChaveNfc.SELECT.toList() to cabecalho)
        validos[ChaveNfc.SELECT.copyOf(ChaveNfc.SELECT.size - 1).toList()] = cabecalho
        for (i in 0 until 5) validos[ChaveNfc.pedirParte(i).toList()] = p.bytes.copyOfRange(i * 240, minOf(1000, (i + 1) * 240))
        val bons = validos.keys.map { it.toByteArray() }
        val r = Random(16)
        var comDados = 0
        repeat(30_000) { k ->
            val apdu = when (k % 3) {
                0 -> r.nextBytes(r.nextInt(0, 300))
                1 -> bons[r.nextInt(bons.size)].copyOf().also { if (it.isNotEmpty()) it[r.nextInt(it.size)] = r.nextInt(256).toByte() }
                else -> bons[r.nextInt(bons.size)].let { b -> b.copyOf(maxOf(0, b.size + r.nextInt(-3, 4))) }
            }
            val resp = ChaveNfc.resposta(apdu, p)
            assertTrue(resp.size >= 2, hex(apdu))
            val s = sw(resp)
            assertTrue(s in setOf("9000", "6A82", "6700", "6B00", "6D00", "6E00"), "${hex(apdu)} -> $s")
            val certo = validos[apdu.toList()]
            if (certo == null) {
                assertEquals(2, resp.size, "um pedido mal feito não recebe dados: ${hex(apdu)}")
            } else {
                assertEquals("9000", s, hex(apdu))
                assertContentEquals(certo, resp.copyOf(resp.size - 2), hex(apdu))
                comDados++
            }
        }
        assertTrue(comDados > 1000, "controlo: os pedidos bem feitos também foram experimentados ($comDados)")
    }

    // ------------------------------------------------------------------ o leitor

    @Test
    fun oLeitorDesconfiaDoCartao() {
        val p = partilha(1000)
        fun estragado(estraga: (ByteArray, ByteArray) -> ByteArray): (ByteArray) -> ByteArray =
            { apdu -> estraga(apdu, ChaveNfc.resposta(apdu, p)) }
        fun eParte(apdu: ByteArray, n: Int) = apdu.contentEquals(ChaveNfc.pedirParte(n))
        val ok = byteArrayOf(0x90.toByte(), 0)
        fun cabecalho(versao: Int = 1, tamanho: Int = 1000, extra: Int = 0) =
            byteArrayOf(versao.toByte()) + ByteBuffer.allocate(4).putInt(tamanho).array() + ByteArray(32 + extra) + ok
        val sel = ChaveNfc.SELECT
        val casos: List<Triple<String, (ByteArray) -> ByteArray, String>> = listOf(
            Triple("o cabeçalho com um byte a menos", estragado { a, r -> if (a.contentEquals(sel)) cabecalho(extra = -1) else r }, "não percebo"),
            Triple("o cabeçalho com um byte a mais", estragado { a, r -> if (a.contentEquals(sel)) cabecalho(extra = 1) else r }, "não percebo"),
            Triple("outra versão", estragado { a, r -> if (a.contentEquals(sel)) cabecalho(versao = 2) else r }, "outra versão"),
            Triple("tamanho zero", estragado { a, r -> if (a.contentEquals(sel)) cabecalho(tamanho = 0) else r }, "tamanho"),
            Triple("tamanho acima do máximo", estragado { a, r -> if (a.contentEquals(sel)) cabecalho(tamanho = ChaveNfc.MAX_BYTES + 1) else r }, "tamanho"),
            Triple("tamanho negativo", estragado { a, r -> if (a.contentEquals(sel)) cabecalho(tamanho = -1) else r }, "tamanho"),
            Triple("uma parte com um byte a menos", estragado { a, r -> if (eParte(a, 2)) r.copyOfRange(1, r.size) else r }, "tamanho errado"),
            Triple("uma parte com um byte a mais", estragado { a, r -> if (eParte(a, 2)) byteArrayOf(0) + r else r }, "tamanho errado"),
            Triple("a partilha fecha a meio", estragado { a, r -> if (eParte(a, 3)) byteArrayOf(0x6A, 0x82.toByte()) else r }, "deixou de partilhar"),
            Triple("uma resposta de erro a meio", estragado { a, r -> if (eParte(a, 1)) byteArrayOf(0x6F, 0x00) else r }, "não percebo"),
            Triple("um byte trocado", estragado { a, r -> if (eParte(a, 1)) r.copyOf().also { it[7] = (it[7] + 1).toByte() } else r }, "estragada"),
            Triple("uma resposta vazia", estragado { a, r -> if (eParte(a, 0)) ByteArray(0) else r }, "não percebo"),
            Triple("uma resposta de um byte", estragado { a, r -> if (eParte(a, 0)) byteArrayOf(0x90.toByte()) else r }, "não percebo"),
            Triple("a ligação perde-se", estragado { a, r -> if (eParte(a, 2)) throw IOException("Tag was lost.") else r }, "perdeu-se"),
        )
        for ((nome, cartao, palavra) in casos) {
            val e = assertFailsWith<PgpError>(nome) { ChaveNfc.ler(cartao) }
            assertTrue(palavra in e.message!!, "$nome: ${e.message}")
        }
        // Os cabeçalhos com o tamanho errado não chegam a pedir partes.
        for (t in listOf(0, -1, ChaveNfc.MAX_BYTES + 1, Int.MAX_VALUE)) {
            val l = Ligacao { a -> if (a.contentEquals(sel)) cabecalho(tamanho = t) else ChaveNfc.resposta(a, p) }
            assertFailsWith<PgpError> { l.ler() }
            assertEquals(1, l.pedidos, "tamanho $t")
        }
        // Controlo: sem estragar, lê-se.
        assertContentEquals(p.bytes, ChaveNfc.ler(estragado { _, r -> r }))
    }

    @Test
    fun umCartaoHostilNaoPrendeOLeitor() {
        val limite = pedidosPara(ChaveNfc.MAX_BYTES)
        val r = Random(7)
        repeat(3000) { caso ->
            var pedidos = 0
            val cartao: (ByteArray) -> ByteArray = {
                pedidos++
                val ok = byteArrayOf(0x90.toByte(), 0)
                when (r.nextInt(4)) {
                    0 -> r.nextBytes(r.nextInt(0, 300))
                    1 -> byteArrayOf(1) + ByteBuffer.allocate(4).putInt(r.nextInt()).array() + r.nextBytes(32) + ok
                    2 -> r.nextBytes(ChaveNfc.PARTE) + ok
                    else -> r.nextBytes(r.nextInt(0, ChaveNfc.PARTE)) + ok
                }
            }
            try {
                ChaveNfc.ler(cartao)
            } catch (_: PgpError) {
            }
            assertTrue(pedidos <= limite, "caso $caso: $pedidos pedidos (o limite é $limite)")
        }
        // O pior caso: o cabeçalho diz o máximo e cada parte vem do tamanho certo (a última é mais
        // curta), mas a soma de controlo não bate.
        var pedidos = 0
        val e = assertFailsWith<PgpError> {
            ChaveNfc.ler({ a ->
                pedidos++
                val ok = byteArrayOf(0x90.toByte(), 0)
                if (a.contentEquals(ChaveNfc.SELECT)) {
                    byteArrayOf(1) + ByteBuffer.allocate(4).putInt(ChaveNfc.MAX_BYTES).array() + ByteArray(32) + ok
                } else {
                    val n = ((a[2].toInt() and 0xFF) shl 8) or (a[3].toInt() and 0xFF)
                    ByteArray(minOf(ChaveNfc.PARTE, ChaveNfc.MAX_BYTES - n * ChaveNfc.PARTE)) + ok
                }
            })
        }
        assertTrue("estragada" in e.message!!, e.message)
        assertEquals(limite, pedidos)
    }

    @Test
    fun umCartaoLentoNaoPrendeOLeitor() {
        val p = partilha(ChaveNfc.MAX_BYTES)
        var agora = 0L
        var pedidos = 0
        val e = assertFailsWith<PgpError> {
            ChaveNfc.ler({ pedidos++; agora += 1_000_000_000L; ChaveNfc.resposta(it, p) }, relogio = { agora })
        }
        assertTrue("demorou" in e.message!!, e.message)
        assertTrue(pedidos <= ChaveNfc.PRAZO_MS / 1000 + 1, "$pedidos pedidos de um segundo")
        // Controlo: o mesmo cartão, a um milissegundo por pedido, lê-se até ao fim.
        agora = 0L
        assertContentEquals(p.bytes, ChaveNfc.ler({ agora += 1_000_000L; ChaveNfc.resposta(it, p) }, relogio = { agora }))
    }

    // ------------------------------------------------------------------ o formato

    @Test
    fun oFormatoEstaFixado() {
        // Uma vez publicado, não muda: um telemóvel com a 1.11 tem de ler outro com uma versão futura.
        assertEquals("F0CA9FC9956691", hex(ChaveNfc.AID))
        assertEquals(ChaveNfc.AID_HEX, hex(ChaveNfc.AID))
        assertEquals("00A4040007F0CA9FC995669100", hex(ChaveNfc.SELECT))
        assertEquals("80B0000000", hex(ChaveNfc.pedirParte(0)))
        assertEquals("80B0010200", hex(ChaveNfc.pedirParte(258)))
        assertEquals(240, ChaveNfc.PARTE)
        val p = ChaveNfc.Partilha("abc".toByteArray())
        assertEquals(
            "01" + "00000003" + "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD" + "9000",
            hex(ChaveNfc.resposta(ChaveNfc.SELECT, p)),
        )
        assertEquals("6162639000", hex(ChaveNfc.resposta(ChaveNfc.pedirParte(0), p)))
    }
}
