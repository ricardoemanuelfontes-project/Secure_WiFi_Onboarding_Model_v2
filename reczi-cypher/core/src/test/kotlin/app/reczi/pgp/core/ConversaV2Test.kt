package app.reczi.pgp.core

import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.crypto.agreement.X25519Agreement
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.modes.ChaCha20Poly1305
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import org.bouncycastle.crypto.params.X25519PublicKeyParameters
import org.bouncycastle.openpgp.PGPPrivateKey
import org.bouncycastle.openpgp.PGPSecretKey
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyDecryptorBuilder
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyEncryptorBuilder
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider
import org.bouncycastle.openpgp.operator.bc.BcPGPKeyConverter
import org.pgpainless.PGPainless
import org.pgpainless.exception.KeyIntegrityException
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.key.protection.UnlockSecretKey
import org.pgpainless.util.Passphrase
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Date
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.9: a conversa privada ligada às chaves PGP (ponto 6 do IDEIAS.md: a versão 2, as trocas do Noise
 * KKpsk0 dentro do Double Ratchet) e o prazo das chaves saltadas (ponto 12).
 *
 * Regras da casa, do método do dono:
 * - Um defeito só entra com um teste que o prova ANTES da correção. Os testes "v1_" correram primeiro
 *   no código da 1.8 (d6b0561), sem nenhuma mudança, e passaram: os ataques funcionavam. O resultado
 *   ficou em pesquisa/conversa_v2/antes-1.8-d6b0561.xml. Continuam aqui como limites escritos da
 *   versão 1, que abre para sempre.
 * - Um ataque só conta com controlo negativo: cada teste "v2_" diz que peça o trava, e a mutação que
 *   tira essa peça faz o teste falhar (M64 em diante, em AUDITORIA.md).
 * - Os atacantes usam o código da própria app (ConversaPrivada.psk, kdfComeco, kdfResposta...),
 *   trocando só o que não sabem: se a peça da defesa sair, o ataque passa. E cada ataque tem o seu
 *   controlo positivo: o mesmo cálculo, com o segredo certo, abre (o instrumento está bom).
 * - Os testes "v2_limite_" passam porque o limite existe: está escrito, não escondido.
 */
class ConversaV2Test {
    private val ana = "A".repeat(40)
    private val rui = "B".repeat(40)
    private val secret = sha256("código de teste".toByteArray())
    private val sA = X25519PrivateKeyParameters(SecureRandom())
    private val sR = X25519PrivateKeyParameters(SecureRandom())
    private val pA = sA.generatePublicKey().encoded
    private val pR = sR.generatePublicKey().encoded
    private val daAna = ConversaPrivada.Estaticas(listOf(sA), listOf(pR))
    private val doRui = ConversaPrivada.Estaticas(listOf(sR), listOf(pA))

    @AfterTest
    fun restore() {
        ConversaPrivada.random = SecureRandom()
        ConversaPrivada.relogio = { System.currentTimeMillis() }
    }

    // ------------------------------------------------------------------ limites da versão 1 (provados na 1.8)

    /** Limite da v1: a chave inicial sai do código, por isso quem só sabe o código lê o começo. */
    @Test
    fun v1_whoKnowsOnlyTheCodeReadsTheStart() {
        val ana1 = ConversaPrivada.start(secret, rui)
        val m = ConversaPrivada.encrypt(ana1, "Chego às 8.")
        // O atacante só tem o código e a impressão digital do Rui, que é pública.
        assertEquals("Chego às 8.", ConversaPrivada.decrypt(null, secret, rui, m)?.texto)
    }

    /** Limite da v1: quem só sabe o código começa uma conversa, e o Rui aceita-a como da Ana. */
    @Test
    fun v1_whoKnowsOnlyTheCodePosesAsAna() {
        val falsa = ConversaPrivada.encrypt(ConversaPrivada.start(secret, rui), "Sou a Ana. Muda o sítio.")
        val r = ConversaPrivada.decrypt(null, secret, rui, falsa)
        assertEquals("Sou a Ana. Muda o sítio.", r?.texto)
        assertEquals(true, r?.nova)
    }

    // ------------------------------------------------------------------ a versão 2 funciona

    @Test
    fun v2_aConversationGoesBackAndForth() {
        var a = ConversaPrivada.startV2(secret, sA, pR)
        val m1 = ConversaPrivada.encrypt(a, "Chego às 8.")
        assertEquals(2, m1[0].toInt(), "cabeçalho da versão 2")
        assertFailsWith<ConversaPrivada.PrecisaDaChave>("o começo precisa da chave do Rui") { ConversaPrivada.decrypt(null, secret, rui, m1) }
        val o1 = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m1, doRui))
        assertEquals("Chego às 8.", o1.texto)
        assertEquals(2, o1.versao)
        assertTrue(o1.nova)
        var r = o1.estado
        assertEquals(2, r.versao)
        // O Rui responde sem palavra-passe; a Ana precisa da dela para a primeira resposta (se).
        val x1 = ConversaPrivada.encrypt(r, "Até já.")
        assertFailsWith<ConversaPrivada.PrecisaDaChave> { ConversaPrivada.decrypt(a, secret, ana, x1) }
        val o2 = assertNotNull(ConversaPrivada.decrypt(a, secret, ana, x1, daAna))
        assertEquals("Até já.", o2.texto)
        a = o2.estado
        assertNull(a.estatica, "depois da primeira resposta, a chave estática já não faz falta")
        assertNull(ConversaPrivada.decrypt(a, secret, ana, x1), "e cada mensagem abre uma só vez")
        // Daqui em diante é o Double Ratchet: nenhum dos dois precisa das chaves PGP.
        repeat(6) { i ->
            val am = ConversaPrivada.encrypt(a, "a$i")
            if (i % 2 == 0) ConversaPrivada.encrypt(a, "outra a$i") // às vezes duas seguidas; a segunda perde-se
            val ro = assertNotNull(ConversaPrivada.decrypt(r, secret, rui, am))
            r = ro.estado
            assertEquals("a$i", ro.texto)
            val rm = ConversaPrivada.encrypt(r, "r$i")
            val ao = assertNotNull(ConversaPrivada.decrypt(a, secret, ana, rm))
            a = ao.estado
            assertEquals("r$i", ao.texto)
            assertEquals(2, ao.versao)
        }
    }

    @Test
    fun v2_outOfOrderAndLostMessages() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val m = (0 until 4).map { ConversaPrivada.encrypt(a, "m$it") }
        val o3 = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m[3], doRui), "a primeira a chegar é a quarta")
        var r = o3.estado
        assertEquals(3, r.skipped.size)
        val o1 = assertNotNull(ConversaPrivada.decrypt(r, secret, rui, m[1]), "atrasada: já não precisa da chave")
        assertTrue(o1.atrasada)
        r = o1.estado
        // As respostas: a primeira perde-se e a terceira chega antes da segunda.
        val x = (0 until 3).map { ConversaPrivada.encrypt(r, "x$it") }
        val ax2 = assertNotNull(ConversaPrivada.decrypt(a, secret, ana, x[2], daAna))
        assertEquals("x2", ax2.texto)
        assertEquals("x1", ConversaPrivada.decrypt(ax2.estado, secret, ana, x[1])?.texto, "atrasada, sem chave")
    }

    /**
     * Reabrir uma mensagem já aberta, ou receber de volta uma mensagem minha, dá "não abre" sem pedir
     * a palavra-passe (encontrado ao correr o primeiro teste: pedia-a antes de dizer que já abriu).
     */
    @Test
    fun v2_reopeningOrMyOwnMessagesDoNotAskForTheKey() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val m1 = ConversaPrivada.encrypt(a, "um")
        assertNull(ConversaPrivada.decrypt(a, secret, ana, m1), "a minha primeira mensagem de volta")
        val o = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m1, doRui))
        assertNull(ConversaPrivada.decrypt(o.estado, secret, rui, m1), "o Rui reabre o começo")
        val r = o.estado
        val x1 = ConversaPrivada.encrypt(r, "um de volta")
        assertNull(ConversaPrivada.decrypt(r, secret, rui, x1), "a minha resposta de volta")
        val a2 = assertNotNull(ConversaPrivada.decrypt(a, secret, ana, x1, daAna)).estado
        assertNull(ConversaPrivada.decrypt(a2, secret, ana, x1), "a Ana reabre a primeira resposta")
        // Com uma saltada guardada dessa corrente, a reabertura de outra da mesma corrente também.
        val x2 = ConversaPrivada.encrypt(r, "dois")
        val x3 = ConversaPrivada.encrypt(r, "três")
        val a3 = assertNotNull(ConversaPrivada.decrypt(a2, secret, ana, x3)).estado
        assertNull(ConversaPrivada.decrypt(a3, secret, ana, x3))
        assertEquals("dois", ConversaPrivada.decrypt(a3, secret, ana, x2)?.texto)
    }

    /** Mensagens hostis da versão 2: sem chaves, "preciso da chave" ou null; com chaves, sempre null; nunca rebenta, e depressa. */
    @Test
    fun v2_hostileMessagesNeverBreakIt() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, ConversaPrivada.encrypt(a, "olá"), doRui)).estado
        val m = ConversaPrivada.encrypt(a, "olá")
        val rnd = Random(29)
        val cases = listOf(byteArrayOf(2), ByteArray(61) { 2 }) +
            (0 until 200).map { byteArrayOf(2) + rnd.nextBytes(36 + rnd.nextInt(200)) } +
            listOf(m.copyOf().also { it[33] = 0xff.toByte(); it[34] = 0xff.toByte() }, m.copyOf().also { it[35] = 0xff.toByte(); it[36] = 0xff.toByte() }) +
            (0 until 50).map { i -> m.copyOf().also { it[37 + i % (m.size - 37)] = (it[37 + i % (m.size - 37)].toInt() xor (1 shl (i % 8))).toByte() } }
        val start = System.nanoTime()
        for (c in cases) {
            for (estado in listOf(r, null)) {
                assertNull(ConversaPrivada.decrypt(estado, secret, rui, c, doRui))
                runCatching { ConversaPrivada.decrypt(estado, secret, rui, c) }.onSuccess { assertNull(it) }
                    .onFailure { assertTrue(it is ConversaPrivada.PrecisaDaChave, it.toString()) }
            }
        }
        assertTrue((System.nanoTime() - start) / 1_000_000 < 20_000)
    }

    /** O Rui com duas subchaves (uma antiga) e a Ana que ainda tem a pública antiga dele: abre na mesma. */
    @Test
    fun v2_theRightKeyPairIsFoundAmongSeveral() {
        val antiga = X25519PrivateKeyParameters(SecureRandom())
        val m = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, antiga.generatePublicKey().encoded), "olá")
        val varias = ConversaPrivada.Estaticas(listOf(sR, antiga), listOf(X25519PrivateKeyParameters(SecureRandom()).generatePublicKey().encoded, pA))
        assertEquals("olá", ConversaPrivada.decrypt(null, secret, rui, m, varias)?.texto)
    }

    // ------------------------------------------------------------------ ataques à versão 2

    /**
     * Ataque: quem sabe o código (e as chaves públicas, que estão nas chaves PGP) tenta ler o começo.
     * Trava-o: es e ss precisam da chave privada do Rui. Controlo negativo: M64 (o começo sem es nem
     * ss, só com o código) faz este teste falhar.
     */
    @Test
    fun v2_whoKnowsOnlyTheCodeCannotReadTheStart() {
        val m = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "Chego às 8.")
        val eva = X25519PrivateKeyParameters(SecureRandom())
        // Pelo caminho da app: a Eva faz de Rui com a chave dela.
        assertFailsWith<ConversaPrivada.PrecisaDaChave> { ConversaPrivada.decrypt(null, secret, rui, m) }
        assertNull(ConversaPrivada.decrypt(null, secret, rui, m, ConversaPrivada.Estaticas(listOf(eva), listOf(pA))))
        // Com o código da app: tudo o que a Eva sabe; es e ss trocados pelo melhor que ela tem.
        val header = m.copyOfRange(0, 37)
        val ePub = header.copyOfRange(1, 33)
        fun tenta(es: ByteArray, ss: ByteArray): String? {
            val (_, ck) = ConversaPrivada.kdfComeco(ConversaPrivada.psk(secret, pA, pR), ePub, es, ss)
            return ConversaPrivada.open(ConversaPrivada.kdfCk(ck).second, header, m.copyOfRange(37, m.size))
        }
        assertNull(tenta(ConversaPrivada.dh(eva, ePub), ConversaPrivada.dh(eva, pA)))
        // Controlo positivo: o mesmo cálculo com a chave do Rui abre (o instrumento está bom).
        assertEquals("Chego às 8.", tenta(ConversaPrivada.dh(sR, ePub), ConversaPrivada.dh(sR, pA)))
    }

    /**
     * Ataque: quem sabe o código começa uma conversa a dizer que é a Ana. Trava-o: ss = S_Ana·S_Rui
     * (precisa da chave privada da Ana ou da do Rui). Controlo negativo: M65 (sem ss) faz este teste falhar.
     */
    @Test
    fun v2_whoKnowsOnlyTheCodeCannotPoseAsAna() {
        val eva = X25519PrivateKeyParameters(SecureRandom())
        // Pelo caminho da app: a Eva começa com a chave dela.
        val m1 = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, eva, pR), "Sou a Ana. Muda o sítio.")
        assertNull(ConversaPrivada.decrypt(null, secret, rui, m1, doRui))
        // Com o código da app: o resumo com a chave pública da Ana (é pública), es certo (a Eva escolhe
        // a chave nova) e ss trocado pelo melhor que a Eva tem.
        fun forja(ss: ByteArray): ByteArray {
            val e = X25519PrivateKeyParameters(SecureRandom())
            val ePub = e.generatePublicKey().encoded
            val (_, ck) = ConversaPrivada.kdfComeco(ConversaPrivada.psk(secret, pA, pR), ePub, ConversaPrivada.dh(e, pR), ss)
            val header = ConversaPrivada.header(2, ePub, 0, 0)
            return header + ConversaPrivada.seal(ConversaPrivada.kdfCk(ck).second, header, "Sou a Ana. Muda o sítio.".toByteArray())
        }
        assertNull(ConversaPrivada.decrypt(null, secret, rui, forja(ConversaPrivada.dh(eva, pR)), doRui))
        // Controlo positivo: com a chave da Ana, o mesmo forjar abre.
        assertEquals("Sou a Ana. Muda o sítio.", ConversaPrivada.decrypt(null, secret, rui, forja(ConversaPrivada.dh(sA, pR)), doRui)?.texto)
    }

    /**
     * Ataque: quem tem só a chave PGP do Rui (cópia do telemóvel com a palavra-passe), sem o código,
     * tenta ler o começo. Trava-o: o código entra antes de tudo (psk). Controlo negativo: M66 (psk sem o
     * código) faz este teste falhar.
     */
    @Test
    fun v2_ruisKeyWithoutTheCodeReadsNothing() {
        val m = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "Chego às 8.")
        assertNull(ConversaPrivada.decrypt(null, sha256("outro código".toByteArray()), rui, m, doRui))
        assertEquals("Chego às 8.", ConversaPrivada.decrypt(null, secret, rui, m, doRui)?.texto, "controlo positivo")
    }

    /**
     * Ataque: quem copiou o estado da Ana (o cofre, sem a palavra-passe da chave PGP) depois de ela
     * começar tenta ler a primeira resposta do Rui, pondo uma chave sua no lugar da dela. Trava-o: se =
     * S_Ana·e_Rui. Na versão 1, um estado copiado lê as mensagens até à cura (ConversaPrivadaTest,
     * aStolenStateStopsWorkingAfterARoundTrip). Controlo negativo: M67 (a resposta sem se).
     */
    @Test
    fun v2_aCopyOfAnasStateWithoutHerKeyCannotReadTheFirstReply() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val m = ConversaPrivada.encrypt(a, "Chego às 8.")
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m, doRui)).estado
        val x = ConversaPrivada.encrypt(r, "Até já.")
        val copia = assertNotNull(ConversaPrivada.Estado.decode(a.encode()))
        assertFailsWith<ConversaPrivada.PrecisaDaChave> { ConversaPrivada.decrypt(copia, secret, ana, x) }
        val eva = X25519PrivateKeyParameters(SecureRandom())
        val falsa = assertNotNull(ConversaPrivada.Estado.decode(a.encode())).also { it.estatica = eva.generatePublicKey().encoded }
        assertNull(ConversaPrivada.decrypt(falsa, secret, ana, x, ConversaPrivada.Estaticas(listOf(eva), listOf(pR))))
        assertEquals("Até já.", ConversaPrivada.decrypt(copia, secret, ana, x, daAna)?.texto, "controlo positivo: com a chave da Ana abre")
    }

    /**
     * Ataque: mais tarde, a Eva junta o código às DUAS chaves PGP (cópias dos dois telemóveis e as
     * palavras-passe) e tenta ler a primeira resposta que gravou. Trava-o: ee = e_Ana·e_Rui, duas chaves
     * novas que a app já apagou. (O começo, esse, abre: é o limite escrito no teste seguinte.) Controlo
     * negativo: M68 (a resposta sem ee).
     */
    @Test
    fun v2_bothPgpKeysLaterDoNotOpenTheFirstReply() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val eAna = X25519PrivateKeyParameters(a.dhs) // só para o controlo positivo: a app apaga-a
        val m = ConversaPrivada.encrypt(a, "Chego às 8.")
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m, doRui)).estado
        val x = ConversaPrivada.encrypt(r, "Até já.")
        // A Eva: tudo o que sai do código e das duas chaves estáticas.
        val ePub = m.copyOfRange(1, 33)
        val (rk1, _) = ConversaPrivada.kdfComeco(ConversaPrivada.psk(secret, pA, pR), ePub, ConversaPrivada.dh(sR, ePub), ConversaPrivada.dh(sA, pR))
        val hx = x.copyOfRange(0, 37)
        val rPub = hx.copyOfRange(1, 33)
        fun tenta(ee: ByteArray): String? {
            val (_, ckr) = ConversaPrivada.kdfResposta(rk1, ee, ConversaPrivada.dh(sA, rPub))
            return ConversaPrivada.open(ConversaPrivada.kdfCk(ckr).second, hx, x.copyOfRange(37, x.size))
        }
        assertNull(tenta(ConversaPrivada.dh(X25519PrivateKeyParameters(SecureRandom()), rPub)))
        assertEquals("Até já.", tenta(ConversaPrivada.dh(eAna, rPub)), "controlo positivo: com a chave nova da Ana abre")
    }

    /**
     * Ataque: a Eva gravou o começo e, mais tarde, junta o código à chave PGP da ANA (quem o escreveu:
     * uma cópia antiga da chave e a palavra-passe), sem o telemóvel dela de agora. Não lê o começo:
     * es = e_Ana·S_Rui precisa da chave nova da Ana (já apagada) ou da chave do Rui. Sem teste até
     * aqui: a mutação que tira só o es sobrevivia a todos (encontrado ao planear as mutações).
     * Controlo negativo: M80 (o começo sem es).
     */
    @Test
    fun v2_anasKeyAndTheCodeLaterDoNotOpenHerStart() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val eAna = X25519PrivateKeyParameters(a.dhs) // só para o controlo positivo: a app apaga-a
        val m = ConversaPrivada.encrypt(a, "Chego às 8.")
        val header = m.copyOfRange(0, 37)
        val ePub = header.copyOfRange(1, 33)
        fun tenta(es: ByteArray): String? {
            val (_, ck) = ConversaPrivada.kdfComeco(ConversaPrivada.psk(secret, pA, pR), ePub, es, ConversaPrivada.dh(sA, pR))
            return ConversaPrivada.open(ConversaPrivada.kdfCk(ck).second, header, m.copyOfRange(37, m.size))
        }
        // O melhor que a Eva tem: a chave da Ana com a chave nova (que está no cabeçalho), ou um valor ao acaso.
        assertNull(tenta(ConversaPrivada.dh(sA, ePub)))
        assertNull(tenta(ConversaPrivada.dh(X25519PrivateKeyParameters(SecureRandom()), pR)))
        assertEquals("Chego às 8.", tenta(ConversaPrivada.dh(eAna, pR)), "controlo positivo: com a chave nova da Ana abre")
    }

    /**
     * LIMITE ESCRITO (passa porque o limite existe): o começo não tem sigilo para trás contra quem,
     * mais tarde, junta o código à chave PGP do Rui: es e ss saem de S_Rui. Como no Noise KK. Na
     * versão 1 bastava o código.
     */
    @Test
    fun v2_limite_theStartOpensLaterWithTheCodeAndRuisKey() {
        val m = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "Chego às 8.")
        assertEquals("Chego às 8.", ConversaPrivada.decrypt(null, secret, rui, m, doRui)?.texto)
    }

    /**
     * LIMITE ESCRITO (o "KCI" do KK; passa porque o limite existe): quem tem o código E a chave PGP do
     * Rui escreve ao Rui como se fosse a Ana, porque ss = S_Rui·S_Ana também sai da chave do Rui. Sem
     * assinaturas não há outra forma: é o preço de ser negável. A defesa é a chave PGP fechada com a
     * palavra-passe; isto não a substitui.
     */
    @Test
    fun v2_limite_kciWithRuisKeyPosesAsAnaToRui() {
        val e = X25519PrivateKeyParameters(SecureRandom())
        val ePub = e.generatePublicKey().encoded
        val (_, ck) = ConversaPrivada.kdfComeco(ConversaPrivada.psk(secret, pA, pR), ePub, ConversaPrivada.dh(e, pR), ConversaPrivada.dh(sR, pA))
        val header = ConversaPrivada.header(2, ePub, 0, 0)
        val falsa = header + ConversaPrivada.seal(ConversaPrivada.kdfCk(ck).second, header, "Sou a Ana.".toByteArray())
        assertEquals("Sou a Ana.", ConversaPrivada.decrypt(null, secret, rui, falsa, doRui)?.texto)
    }

    /**
     * LIMITE ESCRITO (como na versão 1; passa porque o limite existe): a lista dos começos já vistos vai
     * com o estado da conversa. Apagado o estado (conversa terminada, o mesmo código combinado outra
     * vez, ou outro telemóvel com o backup, que não leva conversas), um começo gravado abre outra vez.
     * Com o estado não abre, e com outro código também não (o selo e a psk mudam com ele).
     */
    @Test
    fun v2_limite_aRecordedStartOpensAgainAfterTheConversationIsDeleted() {
        val m = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "Chego às 8.")
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m, doRui))
        assertNull(ConversaPrivada.decrypt(r.estado, secret, rui, m, doRui), "com o estado, não volta a abrir")
        assertEquals("Chego às 8.", ConversaPrivada.decrypt(null, secret, rui, m, doRui)?.texto, "sem o estado, abre outra vez")
        assertNull(ConversaPrivada.decrypt(null, sha256("outro código".toByteArray()), rui, m, doRui), "com outro código, não")
        // Pelo cofre, com chaves PGP verdadeiras.
        val p = Par2()
        val ida = p.anaEscreve("Chego às 8.")
        assertEquals("Chego às 8.", p.vr.chatReceive(ida, pass.copyOf())?.text)
        val gasta = assertFailsWith<PgpError> { p.vr.chatReceive(ida, pass.copyOf()) }
        assertTrue("já foi aberta" in gasta.message.orEmpty(), gasta.message)
        p.vr.endChat(p.af)
        assertEquals("Chego às 8.", p.vr.chatReceive(ida, pass.copyOf())?.text, "conversa terminada: abre outra vez")
        p.vr.setCode(p.af, frase.copyOf())
        assertEquals("Chego às 8.", p.vr.chatReceive(ida, pass.copyOf())?.text, "o mesmo código outra vez: abre outra vez")
        p.vr.setCode(p.af, "outra frase combinada noutro encontro".toCharArray())
        assertNull(p.vr.chatReceive(ida, pass.copyOf()), "com outro código, o selo já não abre")
    }

    /**
     * Ataque: o contacto já usa a versão 2; quem sabe o código começa uma da versão 1 a dizer que é a
     * Ana. Trava-o: com novasV1 = false (o cofre fá-lo depois da primeira mensagem da versão 2 do
     * contacto), o começo antigo é recusado mesmo abrindo. Controlo negativo: M69 (ignorar novasV1).
     */
    @Test
    fun v2_afterV2AV1StartIsRefused() {
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "olá"), doRui)).estado
        val falsa = ConversaPrivada.encrypt(ConversaPrivada.start(secret, rui), "Sou a Ana. Muda o sítio.")
        assertFailsWith<ConversaPrivada.ComecoAntigo> { ConversaPrivada.decrypt(r, secret, rui, falsa, novasV1 = false) }
        assertFailsWith<ConversaPrivada.ComecoAntigo> { ConversaPrivada.decrypt(null, secret, rui, falsa, novasV1 = false) }
        // Controlo positivo: sem a fixação, o ataque da versão 1 funciona (é o limite da v1).
        assertEquals("Sou a Ana. Muda o sítio.", ConversaPrivada.decrypt(r, secret, rui, falsa)?.texto)
        // O que não abre continua a ser só "não abre" (null), não "recusado".
        assertNull(ConversaPrivada.decrypt(r, sha256("outro".toByteArray()), rui, falsa, novasV1 = false))
    }

    /**
     * Os dois começam ao mesmo tempo, um na versão 1 (p. ex. ainda na 1.8) e o outro na 2: fica a da
     * versão 1, dos dois lados, sempre (antes era à sorte, pela chave menor: encontrado no
     * teste-barreira). Vinte vezes, porque a regra antiga acertava metade. Controlo negativo: M76.
     */
    @Test
    fun v2_aV1AndAV2StartAtTheSameTimeEndInTheV1One() {
        repeat(20) {
            val ana2 = ConversaPrivada.startV2(secret, sA, pR) // a Ana (1.9) começa na versão 2
            val daAnaM = ConversaPrivada.encrypt(ana2, "olá da Ana")
            val rui1 = ConversaPrivada.start(secret, ana) // o Rui começa na versão 1 (1.8, ou sem a chave dela)
            val doRuiM = ConversaPrivada.encrypt(rui1, "olá do Rui")
            // A Ana recebe o começo do Rui: adota-o (é a versão 1).
            val a = assertNotNull(ConversaPrivada.decrypt(ana2, secret, ana, doRuiM))
            assertTrue(!a.paralela, "volta $it: a Ana adota a da versão 1")
            assertEquals(1, a.estado.versao)
            // O Rui (se tiver a 1.9) recebe o começo da Ana: abre-o, mas fica com a dele (versão 1).
            val r = assertNotNull(ConversaPrivada.decrypt(rui1, secret, rui, daAnaM, doRui))
            assertTrue(r.paralela, "volta $it: o Rui fica com a dele")
            // E seguem os dois na mesma conversa.
            val resposta = ConversaPrivada.encrypt(a.estado, "na tua")
            assertEquals("na tua", ConversaPrivada.decrypt(r.estado, secret, rui, resposta)?.texto)
        }
    }

    /** Chaves X25519 de ordem baixa: como chave estática do contacto e como chave nova do começo. */
    @Test
    fun v2_lowOrderKeysAreRefused() {
        for (k in LOW_ORDER.map(::hex)) {
            assertFails("a minha chave contra uma estática de ordem baixa") { ConversaPrivada.startV2(secret, sA, k) }
            val m = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "olá").also { k.copyInto(it, 1) }
            assertNull(ConversaPrivada.decrypt(null, secret, rui, m, doRui), "chave nova de ordem baixa no começo")
            val m2 = ConversaPrivada.encrypt(ConversaPrivada.startV2(secret, sA, pR), "olá")
            assertNull(ConversaPrivada.decrypt(null, secret, rui, m2, ConversaPrivada.Estaticas(listOf(sR), listOf(k))), "estática do contacto de ordem baixa")
        }
    }

    // ------------------------------------------------------------------ ponto 12: o prazo das chaves saltadas

    /** Uma chave saltada apaga-se aos 7 dias. Controlo negativo: M70 (sem a limpeza) faz este teste falhar. */
    @Test
    fun skippedKeysExpireAfterSevenDays() {
        var agora = T0
        ConversaPrivada.relogio = { agora }
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val m1 = ConversaPrivada.encrypt(a, "um")
        val m2 = ConversaPrivada.encrypt(a, "dois")
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m2, doRui)).estado
        assertEquals(listOf(T0), r.skipped.values.map { it.quando })
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS - 1
        assertEquals("um", ConversaPrivada.decrypt(r, secret, rui, m1)?.texto, "1 ms antes do prazo ainda abre")
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS
        assertNull(ConversaPrivada.decrypt(r, secret, rui, m1), "no prazo já não abre")
        // E o estado que sai de uma mensagem aberta já vem sem ela.
        val m3 = ConversaPrivada.encrypt(a, "três")
        assertEquals(0, assertNotNull(ConversaPrivada.decrypt(r, secret, rui, m3)).estado.skipped.size)
    }

    /**
     * Um relógio que andou para trás não guarda as chaves para sempre: a data no futuro passa a ser
     * agora. Controlo negativo: M71 (sem esse acerto) faz este teste falhar.
     */
    @Test
    fun aClockThatWentBackDoesNotKeepKeysForever() {
        var agora = 4_000_000_000_000L // o telemóvel estava no ano 2096
        ConversaPrivada.relogio = { agora }
        val a = ConversaPrivada.startV2(secret, sA, pR)
        val m1 = ConversaPrivada.encrypt(a, "um")
        val r = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, ConversaPrivada.encrypt(a, "dois"), doRui)).estado
        agora = T0 // acertaram o relógio
        assertTrue(ConversaPrivada.purge(r, agora), "a data no futuro foi acertada")
        assertEquals(listOf(T0), r.skipped.values.map { it.quando })
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS
        assertNull(ConversaPrivada.decrypt(r, secret, rui, m1))
    }

    /**
     * Um estado da 1.8 (bytes reais, feitos pelo código da 1.8 em d6b0561 por um teste que só existiu
     * nesse worktree) lê-se na 1.9: a mensagem saltada abre, e as saltadas dele ganham 7 dias a contar
     * da primeira leitura.
     */
    @Test
    fun aStateFrom18IsReadAndItsSkippedKeysGetSevenDays() {
        var agora = T0
        ConversaPrivada.relogio = { agora }
        val bytes = hex(ESTADO_18)
        assertTrue(ConversaPrivada.Estado.antigo(bytes))
        val r = assertNotNull(ConversaPrivada.Estado.decode(bytes))
        assertEquals(1, r.versao)
        assertEquals(listOf(T0, T0), r.skipped.values.map { it.quando })
        assertEquals("um", ConversaPrivada.decrypt(r, secret, rui, hex(M1_18))?.texto)
        val novo = r.encode()
        assertEquals("RCV2", String(novo.copyOf(4), Charsets.US_ASCII))
        val outra = assertNotNull(ConversaPrivada.Estado.decode(novo))
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS - 1
        assertEquals("dois", ConversaPrivada.decrypt(outra, secret, rui, hex(M2_18))?.texto)
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS
        assertNull(ConversaPrivada.decrypt(outra, secret, rui, hex(M2_18)))
    }

    /** O estado novo (RCV2): ida e volta com a chave estática pendente e as datas; o que não é estado é recusado. */
    @Test
    fun theNewStateEncodingRoundTripsAndRefusesNonsense() {
        val a = ConversaPrivada.startV2(secret, sA, pR)
        ConversaPrivada.encrypt(a, "x")
        val b = a.encode()
        assertEquals("RCV2", String(b.copyOf(4), Charsets.US_ASCII))
        val back = assertNotNull(ConversaPrivada.Estado.decode(b))
        assertContentEquals(b, back.encode())
        assertContentEquals(pA, back.estatica)
        assertNull(ConversaPrivada.Estado.decode(b.copyOf().also { it[4] = 3 }), "versão 3 não existe")
        assertNull(ConversaPrivada.Estado.decode(b.copyOf().also { it[4] = 1 }), "chave estática pendente numa conversa da versão 1")
        assertNull(ConversaPrivada.Estado.decode(b.copyOf().also { it[5] = (it[5].toInt() or 0x40).toByte() }), "bit desconhecido")
        assertNull(ConversaPrivada.Estado.decode(hex(ESTADO_18).also { it[4] = (it[4].toInt() or 0x20).toByte() }), "a 1.8 não tinha chave estática")
    }

    /**
     * O formato da versão 2 é o documentado e nunca muda: a primeira mensagem e a resposta calculadas
     * aqui à parte, só com as fórmulas escritas no cabeçalho de ConversaPrivada (sem chamar as peças
     * da app), e os SHA-256 fixos. Se alguém tirar o código, es, ss, ee ou se, este teste falha.
     */
    @Test
    fun v2_theFormatIsTheDocumentedOneAndNeverChanges() {
        val sAf = X25519PrivateKeyParameters(fixedRandom(21))
        val sRf = X25519PrivateKeyParameters(fixedRandom(22))
        val pAf = sAf.generatePublicKey().encoded
        val pRf = sRf.generatePublicKey().encoded
        ConversaPrivada.random = fixedRandom(23)
        val a = ConversaPrivada.startV2(secret, sAf, pRf)
        val m = ConversaPrivada.encrypt(a, "Chego às 8.")
        val e = X25519PrivateKeyParameters(fixedRandom(23))
        val ePub = e.generatePublicKey().encoded

        val h = sha256("Reczi conversa v2 / Noise_KKpsk0_25519 / Double Ratchet".toByteArray(Charsets.UTF_8) + pAf + pRf)
        val ck0 = hkdf(secret, h, "Reczi conversa v2 / psk", 32)
        val k1 = hkdf(ePub + x25519(e, pRf) + x25519(sAf, pRf), ck0, "Reczi conversa v2 / começo", 64)
        val header = byteArrayOf(2) + ePub + byteArrayOf(0, 0, 0, 0)
        assertContentEquals(header + body(hmac(k1.copyOfRange(32, 64), byteArrayOf(1)), header, "Chego às 8."), m)

        ConversaPrivada.random = fixedRandom(24)
        val o = assertNotNull(ConversaPrivada.decrypt(null, secret, rui, m, ConversaPrivada.Estaticas(listOf(sRf), listOf(pAf))))
        val reply = ConversaPrivada.encrypt(o.estado, "Até já.")
        val rr = X25519PrivateKeyParameters(fixedRandom(24))
        val k2 = hkdf(x25519(rr, ePub) + x25519(rr, pAf), k1.copyOfRange(0, 32), "Reczi conversa v2 / resposta", 64)
        val header2 = byteArrayOf(2) + rr.generatePublicKey().encoded + byteArrayOf(0, 0, 0, 0)
        assertContentEquals(header2 + body(hmac(k2.copyOfRange(32, 64), byteArrayOf(1)), header2, "Até já."), reply)

        assertEquals(KAT2_FIRST, shaHex(m))
        assertEquals(KAT2_REPLY, shaHex(reply))
        ConversaPrivada.random = SecureRandom()
        assertEquals("Até já.", ConversaPrivada.decrypt(a, secret, ana, reply, ConversaPrivada.Estaticas(listOf(sAf), listOf(pRf)))?.texto)
    }

    // ------------------------------------------------------------------ as chaves X25519 das chaves PGP

    /** As chaves estáticas saem da subchave de encriptação Curve25519 (a mesma que o PGP usa); RSA não tem. */
    @Test
    fun x25519KeysComeFromThePgpEncryptionSubkey() {
        val pass = "cavalo bateria agrafo correto".toCharArray()
        val k = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val pubs = Pgp.x25519Publics(Pgp.certificateOf(k))
        assertEquals(1, pubs.size)
        // É o ponto da subchave de encriptação (0x40 e os 32 bytes, no formato antigo do OpenPGP).
        val sub = Pgp.certificateOf(k).publicKeys.asSequence().first { it.isEncryptionKey && !it.isMasterKey }
        val ponto = (sub.publicKeyPacket.key as org.bouncycastle.bcpg.ECDHPublicBCPGKey).encodedPoint.toByteArray().takeLast(33)
        assertEquals(0x40, ponto[0].toInt())
        assertContentEquals(ponto.drop(1).toByteArray(), pubs[0])
        val privs = Pgp.x25519Privates(k, pass)
        assertEquals(1, privs.size)
        assertContentEquals(pubs[0], privs[0].generatePublicKey().encoded, "a privada dá a pública da subchave")
        assertFailsWith<WrongPassphraseError> { Pgp.x25519Privates(k, "errada errada errada".toCharArray()) }
        // Expirada: já não serve para começar (pública vazia); a privada ainda abre o que chegar.
        val depois = Date(System.currentTimeMillis() + 3L * 365 * 24 * 3600 * 1000)
        assertTrue(Pgp.x25519Publics(k, depois).isEmpty())
        assertEquals(1, Pgp.x25519Privates(k, pass, depois).size)
        // Revogada (de vez ou "retirada"): nada. A PGPainless, sozinha, ainda dava a subchave quando é a
        // primária que está revogada (encontrado aqui; controlo negativo: M75).
        for (razao in listOf(Pgp.RevokeReason.Compromised, Pgp.RevokeReason.Retired)) {
            val revogada = Pgp.certificateOf(Pgp.revoke(k, pass, razao))
            assertTrue(Pgp.info(revogada).revoked)
            assertTrue(Pgp.x25519Publics(revogada).isEmpty(), razao.name)
        }
        // RSA: nada (a conversa fica na versão 1).
        val rsa = Pgp.generate("Rui", "rui@exemplo.pt", pass, rsa = true)
        assertTrue(Pgp.x25519Publics(rsa).isEmpty())
        assertTrue(Pgp.x25519Privates(rsa, pass).isEmpty())
    }

    /**
     * Uma chave PGP com a parte privada da subchave trocada (estragada, ou feita de propósito) não
     * serve: a privada tem de dar a pública da subchave. Controlo negativo: M72 (sem esta conferência).
     */
    @Test
    fun aPgpKeyWithTheWrongPrivatePartIsNotUsed() {
        val t = SubchaveTrocada()
        // Controlo positivo do instrumento: a subchave trocada abre com a palavra-passe e dá a privada do Rui.
        val aberta = t.ring.getSecretKey(t.subId).extractPrivateKey(BcPBESecretKeyDecryptorBuilder(BcPGPDigestCalculatorProvider()).build(pass))
        val x = BcPGPKeyConverter().getPrivateKey(aberta) as X25519PrivateKeyParameters
        assertContentEquals(Pgp.x25519Publics(Pgp.certificateOf(t.rui)).single(), x.generatePublicKey().encoded)
        assertTrue(Pgp.x25519Privates(t.ring, pass).isEmpty(), "a privada que não dá a pública da subchave não sai")
        assertEquals(1, Pgp.x25519Privates(t.ana, pass).size, "e a chave verdadeira continua a dar")
    }

    /**
     * A mesma chave com a validação de parâmetros da PGPainless ligada (vem desligada e a app não a
     * liga; a PGPainless 2 pode mudar isso): ao abrir, é a própria PGPainless que recusa a subchave,
     * com KeyIntegrityException. A chave também não serve, e o erro não sai daqui. Controlo negativo:
     * M88 (sem apanhar a exceção). Na corrida das mutações da 1.9 sem este teste, a M88 sobreviveu.
     */
    @Test
    fun withPgpainlessKeyValidationOnTheWrongPrivatePartIsSkippedToo() {
        val t = SubchaveTrocada()
        val politica = PGPainless.getPolicy()
        val antes = politica.enableKeyParameterValidation
        politica.enableKeyParameterValidation = true
        try {
            // Controlo do instrumento: com a política ligada, a PGPainless recusa mesmo esta subchave...
            assertFailsWith<KeyIntegrityException> {
                UnlockSecretKey.unlockSecretKey(t.ring.getSecretKey(t.subId), SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.copyOf())))
            }
            assertTrue(Pgp.x25519Privates(t.ring, pass).isEmpty(), "a subchave recusada não sai, e o erro também não")
            // ... e aceita a verdadeira (controlo positivo).
            assertEquals(1, Pgp.x25519Privates(t.ana, pass).size)
        } finally {
            politica.enableKeyParameterValidation = antes
        }
    }

    /** A chave da Ana com a parte privada da subchave de cifra trocada pela do Rui (estragada, ou de propósito). */
    private inner class SubchaveTrocada {
        val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val subId: Long
        val ring: PGPSecretKeyRing

        init {
            val dec = BcPBESecretKeyDecryptorBuilder(BcPGPDigestCalculatorProvider()).build(pass)
            val subA = ana.secretKeys.asSequence().first { it.publicKey.isEncryptionKey && !it.isMasterKey }
            val subR = rui.secretKeys.asSequence().first { it.publicKey.isEncryptionKey && !it.isMasterKey }
            val trocada = PGPPrivateKey(subA.keyID, subA.publicKey.publicKeyPacket, subR.extractPrivateKey(dec).privateKeyDataPacket)
            val sha1 = BcPGPDigestCalculatorProvider().get(HashAlgorithmTags.SHA1)
            val enc = BcPBESecretKeyEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256, sha1, 0x60).build(pass)
            subId = subA.keyID
            ring = PGPSecretKeyRing.insertSecretKey(ana, PGPSecretKey(trocada, subA.publicKey, sha1, false, enc))
        }
    }

    // ------------------------------------------------------------------ pelo cofre

    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val frase = "palavras muito secretas combinadas em pessoa".toCharArray()

    /** A Ana e o Rui, cada um com o seu cofre, chaves PGP verdadeiras e o mesmo código combinado. */
    private inner class Par2(rsaAna: Boolean = false) {
        val anaKey = Pgp.generate("Ana", "ana@exemplo.pt", pass, rsa = rsaAna)
        val ruiKey = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val anaStore = MemoryStore()
        val ruiStore = MemoryStore()
        val va = Vault(anaStore).apply { addMyKey(anaKey); importContacts(listOf(Pgp.certificateOf(ruiKey))) }
        val vr = Vault(ruiStore).apply { addMyKey(ruiKey); importContacts(listOf(Pgp.certificateOf(anaKey))) }
        val af = Pgp.fingerprint(anaKey)
        val rf = Pgp.fingerprint(ruiKey)
        val segredo: ByteArray

        init {
            va.setCode(rf, frase.copyOf())
            vr.setCode(af, frase.copyOf())
            segredo = Disguise.deriveSecret(frase.copyOf(), af, rf)
        }

        fun anaEscreve(t: String) = va.chatSend(rf, af, t, Disguise.Style.Code, passphrase = pass.copyOf())
        fun versao(texto: String) = assertNotNull(Disguise.unsealChat(texto, listOf(segredo))).msg[0].toInt()
        fun guardado(store: MemoryStore, fpr: String) = assertNotNull(ConversaPrivada.Estado.decode(assertNotNull(store.read("chat-$fpr"))))

        /** Um começo da versão 1 escrito por quem só sabe o código, a dizer que é a Ana. */
        fun falsaV1(t: String) = Disguise.hideChat(ConversaPrivada.encrypt(ConversaPrivada.start(segredo, rf), t), segredo, Disguise.Style.Code)
    }

    /**
     * Ataque pelo cofre: depois da primeira mensagem da versão 2 da Ana, um começo da versão 1 "da Ana"
     * é recusado. Antes dela abre (compatível com a 1.8: limite escrito). Controlo negativo: M74 (o
     * cofre não guarda a fixação) faz este teste falhar.
     */
    @Test
    fun throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message() {
        val p = Par2()
        assertEquals("Sou a Ana.", p.vr.chatReceive(p.falsaV1("Sou a Ana."))?.text, "antes: o limite da versão 1")
        assertTrue(!p.vr.chatInfo(p.af, p.rf).pinned)
        val ida = p.anaEscreve("olá")
        assertEquals(2, p.versao(ida))
        assertFailsWith<WrongPassphraseError> { p.vr.chatReceive(ida, "errada errada errada".toCharArray()) }
        val aberta = assertNotNull(p.vr.chatReceive(ida, pass.copyOf()))
        assertEquals(2, aberta.version)
        assertTrue(p.vr.chatInfo(p.af, p.rf).pinned)
        val e = assertFailsWith<PgpError> { p.vr.chatReceive(p.falsaV1("Sou a Ana. Muda o sítio.")) }
        assertTrue(e !is ChatKeyNeeded && "Recusada" in e.message.orEmpty(), e.message)
        // A conversa verdadeira segue; a fixação não vai no backup (limite escrito) e sai com o contacto.
        val volta = p.vr.chatSend(p.af, p.rf, "olá de volta", Disguise.Style.Code)
        assertEquals("olá de volta", p.va.chatReceive(volta, pass.copyOf())?.text)
        assertTrue(Backup.open(p.vr.exportBackup(pass), pass).keys.none { it.startsWith("chatfixa-") })
        p.vr.deleteContact(p.af)
        assertTrue(p.ruiStore.names().none { it.startsWith("chatfixa-") })
    }

    /**
     * Se guardar a fixação falhar, a mensagem não se perde: ainda não está gasta e abre depois.
     * Defeito encontrado na app (o nome "chatv2-" era recusado DEPOIS de o estado estar guardado: a
     * mensagem ficava gasta sem ser mostrada). Controlo negativo: M79 (a ordem antiga).
     */
    @Test
    fun throughTheVault_aFailedPinWriteDoesNotLoseTheMessage() {
        val p = Par2()
        var falha = true
        val fragil = object : Store by p.ruiStore {
            override fun write(name: String, data: ByteArray) {
                if (falha && name.startsWith("chatfixa-")) throw java.io.IOException("disco cheio")
                p.ruiStore.write(name, data)
            }
        }
        val vr2 = Vault(fragil)
        val ida = p.anaEscreve("não te percas")
        assertFailsWith<java.io.IOException> { vr2.chatReceive(ida, pass.copyOf()) }
        assertTrue(!p.ruiStore.names().any { it.startsWith("chat-") }, "nada gasto")
        falha = false
        assertEquals("não te percas", vr2.chatReceive(ida, pass.copyOf())?.text)
        assertTrue(vr2.chatInfo(p.af, p.rf).pinned)
    }

    /** BARREIRA: o MemoryStore dos testes recusa os nomes que a app recusa (ver Store.NAME). */
    @Test
    fun barrier_theTestStoreRefusesNamesTheAppRefuses() {
        val fpr = "AB".repeat(20)
        for (mau in listOf("chatv2-$fpr", "chat_$fpr", "Chat-$fpr", "chat-${fpr.lowercase()}", "chat-", "../chat-$fpr", "chat-$fpr\n"))
            assertFailsWith<IllegalArgumentException>(mau) { MemoryStore().write(mau, byteArrayOf(1)) }
        for (bom in listOf("chat-$fpr", "chatfixa-$fpr", "prefs", "verified"))
            MemoryStore().write(bom, byteArrayOf(1))
    }

    /**
     * BARREIRA: todos os caminhos do cofre que começam uma conversa começam na versão 2 quando as duas
     * chaves o permitem, e pedem a palavra-passe. Um caminho novo que se esqueça disto faz este teste
     * falhar. A conversa da versão 1 que o CONTACTO começou continua na versão 1 (sem palavra-passe),
     * para quem ainda tem a 1.8 a poder abrir.
     */
    @Test
    fun barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt() {
        val p = Par2()
        val caminhos = linkedMapOf<String, () -> Unit>(
            "sem conversa" to {},
            "conversa da versão 1 que eu comecei" to {
                p.anaStore.write("chat-${p.rf}", ConversaPrivada.start(p.segredo, p.rf).encode())
                p.va.clearCache()
            },
            "estado estragado" to { p.anaStore.write("chat-${p.rf}", byteArrayOf(1, 2, 3)); p.va.clearCache() },
            "terminar a conversa" to { p.va.endChat(p.rf) },
            "código combinado outra vez" to { p.va.setCode(p.rf, frase.copyOf()) },
        )
        for ((nome, prepara) in caminhos) {
            prepara()
            assertFailsWith<ChatKeyNeeded>(nome) { p.va.chatSend(p.rf, p.af, "x", Disguise.Style.Code) }
            val t = p.va.chatSend(p.rf, p.af, "x $nome", Disguise.Style.Code, passphrase = pass.copyOf())
            assertEquals(2, p.versao(t), nome)
            assertEquals(2, p.va.chatInfo(p.rf, p.af).version, nome)
            assertEquals("x $nome", p.vr.chatReceive(t, pass.copyOf())?.text, nome)
        }
        // O Rui ainda na 1.8 começa uma da versão 1: a Ana responde nela, sem palavra-passe, e ele abre.
        val rui18 = ConversaPrivada.start(p.segredo, p.af)
        val dele = Disguise.hideChat(ConversaPrivada.encrypt(rui18, "olá da 1.8"), p.segredo, Disguise.Style.Code)
        assertEquals(1, p.va.chatReceive(dele)?.version)
        val resposta = p.va.chatSend(p.rf, p.af, "olá da 1.9", Disguise.Style.Code)
        assertEquals(1, p.versao(resposta))
        val msg = assertNotNull(Disguise.unsealChat(resposta, listOf(p.segredo))).msg
        assertEquals("olá da 1.9", ConversaPrivada.decrypt(rui18, p.segredo, p.rf, msg)?.texto)
    }

    /** Com uma chave RSA (sem Curve25519), a conversa fica na versão 1: sem palavra-passe, como na 1.8. */
    @Test
    fun throughTheVault_withAnRsaKeyTheConversationStaysV1() {
        val p = Par2(rsaAna = true)
        assertTrue(!p.va.chatInfo(p.rf, p.af).v2)
        val t = p.va.chatSend(p.rf, p.af, "olá", Disguise.Style.Code)
        assertEquals(1, p.versao(t))
        assertEquals(1, p.vr.chatReceive(t)?.version)
    }

    /**
     * Depois da fixação, se a chave do contacto deixar de servir (revogada ou expirada), o cofre não
     * começa uma conversa da versão 1, que o contacto recusaria: diz o que fazer.
     */
    @Test
    fun throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1() {
        val p = Par2()
        val ida = p.vr.chatSend(p.af, p.rf, "olá", Disguise.Style.Code, passphrase = pass.copyOf())
        assertNotNull(p.va.chatReceive(ida, pass.copyOf()))
        assertTrue(p.va.chatInfo(p.rf, p.af).pinned)
        p.va.importContacts(listOf(Pgp.certificateOf(Pgp.revoke(p.ruiKey, pass, Pgp.RevokeReason.Retired))))
        p.va.endChat(p.rf)
        assertTrue(!p.va.chatInfo(p.rf, p.af).v2)
        val e = assertFailsWith<PgpError> { p.va.chatSend(p.rf, p.af, "x", Disguise.Style.Code, passphrase = pass.copyOf()) }
        assertTrue("expirou ou foi revogada" in e.message.orEmpty(), e.message)
        assertTrue(!p.va.hasChat(p.rf), "e não ficou nenhuma conversa começada")
    }

    /**
     * A cópia que o Rui guardou da chave da Ana já não serve (aqui revogada; o mesmo acontece se a Ana
     * prolongar a validade e não lha voltar a mandar). Um começo da versão 2 da Ana não abre, e o cofre
     * diz porquê, em vez de "já foi aberta" (encontrado ao reler o cofre). Controlo positivo: o mesmo
     * começo abre num cofre do Rui com a chave dela válida. Controlo negativo: M90 (a mensagem antiga).
     */
    @Test
    fun throughTheVault_aStartFromAContactWhoseStoredKeyNoLongerServesSaysWhy() {
        val p = Par2()
        p.vr.importContacts(listOf(Pgp.certificateOf(Pgp.revoke(p.anaKey, pass, Pgp.RevokeReason.Retired))))
        val ida = p.anaEscreve("olá")
        assertEquals(2, p.versao(ida), "do lado da Ana as duas chaves valem: começa na versão 2")
        assertFailsWith<ChatKeyNeeded> { p.vr.chatReceive(ida) }
        val e = assertFailsWith<PgpError> { p.vr.chatReceive(ida, pass.copyOf()) }
        assertTrue(e !is ChatKeyNeeded && "chave pública atualizada" in e.message.orEmpty(), e.message)
        assertTrue("já foi aberta" !in e.message.orEmpty(), e.message)
        // Controlo positivo: a mensagem está boa; com a chave da Ana válida, abre.
        val outro = Vault(MemoryStore()).apply {
            addMyKey(p.ruiKey)
            importContacts(listOf(Pgp.certificateOf(p.anaKey)))
            setCode(p.af, frase.copyOf())
        }
        assertEquals("olá", outro.chatReceive(ida, pass.copyOf())?.text)
        // E uma mensagem gasta, com a chave dela válida, continua a dizer "já foi aberta".
        val gasta = assertFailsWith<PgpError> { outro.chatReceive(ida, pass.copyOf()) }
        assertTrue("já foi aberta" in gasta.message.orEmpty(), gasta.message)
    }

    /** Ponto 12 no cofre: as saltadas saem do armazenamento aos 7 dias. Controlo negativo: M70. */
    @Test
    fun throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays() {
        var agora = T0
        ConversaPrivada.relogio = { agora }
        val p = Par2()
        val m1 = p.anaEscreve("um")
        val m2 = p.va.chatSend(p.rf, p.af, "dois", Disguise.Style.Code)
        assertEquals("dois", p.vr.chatReceive(m2, pass.copyOf())?.text)
        assertEquals(1, p.guardado(p.ruiStore, p.af).skipped.size)
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS - 1
        assertEquals(0, p.vr.purgeChats())
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS
        assertEquals(1, p.vr.purgeChats())
        assertEquals(0, p.guardado(p.ruiStore, p.af).skipped.size, "já não está no armazenamento")
        val e = assertFailsWith<PgpError> { p.vr.chatReceive(m1) }
        assertTrue(e !is ChatKeyNeeded, "e não pede a palavra-passe para dizer que não abre")
    }

    /**
     * Proveniência dos bytes que o teste da app usa (ConversaPrivadaAppTest, ESTADO_2023): o estado da
     * 1.8 (ESTADO_18) lido com o relógio a 2023-11-14 (1 700 000 000 000 ms) e regravado no formato
     * novo, com as duas chaves saltadas dessa data. A app não chega à ConversaPrivada (é internal).
     */
    @Test
    fun theAppTestStateIsThe18StateReadIn2023() {
        val e = assertNotNull(ConversaPrivada.Estado.decode(hex(ESTADO_18), 1_700_000_000_000L))
        assertEquals(listOf(1_700_000_000_000L, 1_700_000_000_000L), e.skipped.values.map { it.quando })
        assertEquals(ESTADO_2023, e.encode().joinToString("") { "%02x".format(it) })
    }

    /**
     * Um estado da 1.8 no cofre passa ao formato novo logo na primeira leitura, e o prazo conta daí, em
     * vez de recomeçar de cada vez que é lido. Defeito encontrado ao reler a correção do ponto 12;
     * controlo negativo: M73 (não regravar o estado antigo).
     */
    @Test
    fun throughTheVault_anOldStateIsRewrittenAtTheFirstRead() {
        var agora = T0
        ConversaPrivada.relogio = { agora }
        val store = MemoryStore()
        val nome = "chat-" + "C".repeat(40)
        store.write(nome, hex(ESTADO_18))
        val v = Vault(store)
        assertEquals(0, v.purgeChats())
        assertEquals("RCV2", String(assertNotNull(store.read(nome)).copyOf(4), Charsets.US_ASCII))
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS - 1
        assertEquals(0, v.purgeChats())
        agora = T0 + ConversaPrivada.PRAZO_SALTADAS
        assertEquals(2, v.purgeChats(), "7 dias depois da primeira leitura")
    }

    // ------------------------------------------------------------------ peças

    /** Ver theAppTestStateIsThe18StateReadIn2023 (o mesmo valor está em ConversaPrivadaAppTest). */
    private val ESTADO_2023 =
            "52435632011eea2ff18f8256b58b0014675c18d2de494549404b4b3e8976501ad5e30d706638b7d9b8d5e139b5ec50d2e0b3" +
            "238fe4e560e99726cf3974c7eee472fa7f6793579c3c2eec921e8b3d6514259d0c138a687c45693529009a6c3eae80fab763" +
            "feb7d9fc7a298ae740f3edc9f7ea4a666d139a83a91dce63c1762ace998bbe27ddcb3b0ea1c323f33e721caf78bfa8236afa" +
            "3ec86c3af87dad125d9eb4224bafe258469f325a312ccef5ebe0e7a5974a4b227c45693529009a6c3eae80fab763feb7d9fc" +
            "7a298ae740f3edc9f7ea4a666d1300000000000000030000000000027c45693529009a6c3eae80fab763feb7d9fc7a298ae7" +
            "40f3edc9f7ea4a666d1300000000a154b62b6d443288104af7d71d68c5e25943455d0235969be84e515f32ada37a0000018b" +
            "cfe568007c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d130000000117765ff70a876bc95810" +
            "40ecbc88a97c32591c2e6c013dd3855b863d4ba0685a0000018bcfe5680000017a3c28bf5de76dfe3e9e98b4469087130000"

    private fun fixedRandom(seed: Int) = object : SecureRandom() {
        val r = Random(seed)
        override fun nextBytes(bytes: ByteArray) { r.nextBytes(bytes) }
    }

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b)
    private fun shaHex(b: ByteArray) = sha256(b).joinToString("") { "%02x".format(it) }
    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    private fun hkdf(ikm: ByteArray, salt: ByteArray, info: String, n: Int) = ByteArray(n).also {
        HKDFBytesGenerator(SHA256Digest()).apply { init(HKDFParameters(ikm, salt, info.toByteArray(Charsets.UTF_8))) }.generateBytes(it, 0, n)
    }

    private fun hmac(k: ByteArray, d: ByteArray) = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(k, "HmacSHA256")); doFinal(d) }

    private fun x25519(k: X25519PrivateKeyParameters, pub: ByteArray) =
        ByteArray(32).also { X25519Agreement().apply { init(k) }.calculateAgreement(X25519PublicKeyParameters(pub, 0), it, 0) }

    /** O corpo de uma mensagem com a chave de mensagem [mk], pelas fórmulas documentadas (versão 2). */
    private fun body(mk: ByteArray, header: ByteArray, text: String): ByteArray {
        val keys = hkdf(mk, ByteArray(32), "Reczi conversa v2 / mensagem", 64)
        val inner = Quinas.seal(keys.copyOfRange(32, 64), ByteArray(16), text.toByteArray(Charsets.UTF_8))
        val c = ChaCha20Poly1305().apply { init(true, AEADParameters(KeyParameter(keys.copyOfRange(0, 32)), 128, ByteArray(12), header)) }
        return ByteArray(c.getOutputSize(inner.size)).also { c.doFinal(it, c.processBytes(inner, 0, inner.size, it, 0)) }
    }

    private companion object {
        /** Um instante fixo (janeiro de 2027) para os testes do prazo. */
        const val T0 = 1_800_000_000_000L

        val LOW_ORDER = listOf(
            "0000000000000000000000000000000000000000000000000000000000000000",
            "0100000000000000000000000000000000000000000000000000000000000000",
            "e0eb7a7c3b41b8ae1656e3faf19fc46ada098deb9c32b1fd866205165f49b800",
            "5f9c95bca3508c24b1d0b1559c83ef5b04445cc4581c8e86d8224eddd09f1157",
            "ecffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff7f",
        )

        /** Gerados pelo código da 1.8 (ver aStateFrom18IsReadAndItsSkippedKeysGetSevenDays). */
        const val ESTADO_18 = "524356311eea2ff18f8256b58b0014675c18d2de494549404b4b3e8976501ad5e30d706638b7d9b8d5e139b5ec50d2e0b3238fe4e560e99726cf3974c7eee472fa7f6793579c3c2eec921e8b3d6514259d0c138a687c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d139a83a91dce63c1762ace998bbe27ddcb3b0ea1c323f33e721caf78bfa8236afa3ec86c3af87dad125d9eb4224bafe258469f325a312ccef5ebe0e7a5974a4b227c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d1300000000000000030000000000027c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d1300000000a154b62b6d443288104af7d71d68c5e25943455d0235969be84e515f32ada37a7c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d130000000117765ff70a876bc9581040ecbc88a97c32591c2e6c013dd3855b863d4ba0685a00017a3c28bf5de76dfe3e9e98b4469087130000"
        const val M1_18 = "017c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d1300000000cbd1977f5db04f1f7ca0367c2260baa18c18026e36149d64b3cc"
        const val M2_18 = "017c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d1300000001fe71e339a5d44708aff6e993084ac5ccd3539d67dba1239201820930"

        /** A primeira mensagem e a resposta da versão 2, cada lado com o seu acaso fixo. */
        const val KAT2_FIRST = "d39efdb42d672fc26699bb104b563dfbaadcd006f229fff26b6728df057b9552"
        const val KAT2_REPLY = "aed9d766782f099a3a305b104e9c235897e49db0a0e224ef1025758fc8f54c9b"
    }
}
