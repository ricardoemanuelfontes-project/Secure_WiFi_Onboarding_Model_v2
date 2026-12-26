package app.reczi.pgp.core

import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator
import org.bouncycastle.openpgp.PGPLiteralData
import org.bouncycastle.openpgp.PGPLiteralDataGenerator
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureGenerator
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder
import org.bouncycastle.openpgp.operator.bc.BcPGPDataEncryptorBuilder
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyKeyEncryptionMethodGenerator
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.key.protection.UnlockSecretKey
import org.pgpainless.util.Passphrase
import java.io.ByteArrayOutputStream
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 1.13 (ponto 18, proposta 1): as falhas do gpg.fail (39C3, dezembro de 2025) que tocam no que a app
 * faz, uma a uma, com a forma de cada ataque. Nenhuma pode dar "assinatura válida" a um texto que não
 * foi o assinado, nem mostrar como verificado um texto diferente do que se vê. As de minisign
 * (minisign, trustcomment), a do sha1 (memória do GnuPG) e a memcpy (memória do GnuPG) não têm
 * equivalente aqui; da memcpy fica a forma da entrada, que tem de dar um erro limpo.
 */
class GpgFailTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val alice = Pgp.generate("Alice", "alice@exemplo.pt", pass)
    private val bob = Pgp.generate("Bob", "bob@exemplo.pt", pass)
    private val aliceCert = Pgp.certificateOf(alice)
    private val bobCert = Pgp.certificateOf(bob)

    private fun armor(bin: ByteArray): String {
        val out = ByteArrayOutputStream()
        ArmoredOutputStream.builder().clearHeaders().build(out).use { it.write(bin) }
        return out.toString(Charsets.US_ASCII.name())
    }

    private fun signingKey(key: PGPSecretKeyRing) = key.secretKeys.asSequence().first { !it.isMasterKey && !it.publicKey.isEncryptionKey }
    private fun priv(key: PGPSecretKeyRing) = UnlockSecretKey.unlockSecretKey(signingKey(key), SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.copyOf())))
    private fun encKey(cert: PGPPublicKeyRing): PGPPublicKey = cert.publicKeys.asSequence().first { it.isEncryptionKey && !it.isMasterKey }

    private fun literal(data: ByteArray, name: String = ""): ByteArray {
        val out = ByteArrayOutputStream()
        PGPLiteralDataGenerator().open(out, PGPLiteralData.BINARY, name, data.size.toLong(), Date()).use { it.write(data) }
        return out.toByteArray()
    }

    private fun signature(signer: PGPSecretKeyRing, data: ByteArray, type: Int = PGPSignature.BINARY_DOCUMENT): PGPSignatureGenerator {
        val p = priv(signer)
        val gen = PGPSignatureGenerator(BcPGPContentSignerBuilder(p.publicKeyPacket.algorithm, HashAlgorithmTags.SHA512), signingKey(signer).publicKey)
        gen.init(type, p)
        gen.update(data)
        return gen
    }

    /** OPS + literal ([shown]) + assinatura sobre [signed]. */
    private fun onePass(signer: PGPSecretKeyRing, shown: ByteArray, signed: ByteArray = shown): ByteArray {
        val gen = signature(signer, signed)
        val out = ByteArrayOutputStream()
        gen.generateOnePassVersion(false).encode(out)
        out.write(literal(shown))
        gen.generate().encode(out)
        return out.toByteArray()
    }

    private fun sealTo(cert: PGPPublicKeyRing, inner: ByteArray): ByteArray {
        val gen = PGPEncryptedDataGenerator(BcPGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256).setWithIntegrityPacket(true))
        gen.addMethod(BcPublicKeyKeyEncryptionMethodGenerator(encKey(cert)))
        val out = ByteArrayOutputStream()
        gen.open(out, ByteArray(1 shl 12)).use { it.write(inner) }
        return out.toByteArray()
    }

    /** Ou recusa, ou não diz "válida" a um texto que não é o que se vê ou que não foi o assinado. */
    private fun naoEngana(nome: String, visivel: String, assinado: String, verificar: () -> Decrypted) {
        val d = try {
            verificar()
        } catch (e: PgpError) {
            println("[$nome] recusado: ${e.message?.lines()?.first()}")
            return
        }
        println("[$nome] ${d.signature}: \"${d.text.replace("\n", "⏎").take(70)}\"")
        if (d.signature is SignatureStatus.Valid) {
            assertEquals(assinado, d.text.trimEnd('\n'), "$nome: diz válida, mas o texto não é o assinado")
            assertEquals(visivel, assinado, "$nome: diz válida, mas o texto que se vê não é o assinado")
        }
    }

    /** notsoclear: uma mensagem assinada de outro tipo (OPS + literal + assinatura) vestida de texto claro. */
    @Test
    fun notsoclear() {
        val original = "SHA256 (bom.iso) = 1111"
        val falso = "SHA256 (mau.iso) = 9999"
        val corpo = armor(onePass(bob, original.toByteArray())).replace("PGP MESSAGE", "PGP SIGNATURE")
        for (topo in listOf("-----BEGIN PGP SIGNED MESSAGE-----", "-----BEGIN PGP SIGNED MESSAGE------")) {
            val colado = "$topo\nHash: SHA512\n\n$falso\n$corpo"
            naoEngana("notsoclear ${topo.length}", falso, original) { Pgp.verify(colado, listOf(bobCert)) }
        }
        // O mesmo, com o texto visível igual ao escondido: também não passa (a "assinatura" não é uma assinatura de texto claro).
        val igual = "-----BEGIN PGP SIGNED MESSAGE-----\nHash: SHA512\n\n$original\n$corpo"
        naoEngana("notsoclear igual", original, original) { Pgp.verify(igual, listOf(bobCert)) }
    }

    /** notdash: o cabeçalho "NotDashEscaped:" deixava passar qualquer texto. */
    @Test
    fun notdash() {
        val signed = Pgp.sign("Texto verdadeiro", bob, pass)
        val antes = signed.replaceFirst("Hash:", "NotDashEscaped: true\nHash:")
        val depois = signed.replaceFirst(Regex("(Hash: [A-Za-z0-9]+)\n"), "$1\nNotDashEscaped: Texto FALSO\n")
        for (t in listOf(antes, depois)) assertFailsWith<PgpError> { Pgp.verify(t, listOf(bobCert)) }
        // Com fins de linha só em CR, o texto visível muda: ou recusa, ou não diz válida.
        val cr = signed.replace("Texto verdadeiro", "Texto verdadeiro\rTexto FALSO")
        naoEngana("notdash CR", "Texto verdadeiro\nTexto FALSO", "Texto verdadeiro") { Pgp.verify(cr, listOf(bobCert)) }
    }

    /** nullbyte: um byte nulo no "Hash:" escondia o resto da linha. */
    @Test
    fun nullbyte() {
        val signed = Pgp.sign("Texto verdadeiro", bob, pass)
        val t = signed.replaceFirst(Regex("Hash: ([A-Za-z0-9]+)"), "Hash: $1\u0000 Texto FALSO escondido")
        assertTrue('\u0000' in t)
        assertFailsWith<PgpError> { Pgp.verify(t, listOf(bobCert)) }
    }

    /**
     * formfeed: no GnuPG, uma linha com mais de 20 000 carateres era cortada e o resto não entrava na
     * conta; uma linha assinada que acabava em CR + FF servia de apoio para acrescentar texto.
     */
    @Test
    fun formfeed() {
        val assinado = "Linha assinada\u000c\nResto"
        val signed = Pgp.sign(assinado, bob, pass)
        val d = Pgp.verify(signed, listOf(bobCert))
        println("[formfeed controlo] ${d.signature}: ${d.text.replace("\u000c", "<FF>").replace("\n", "⏎")}")
        assertTrue(d.signature is SignatureStatus.Valid, "um texto com FF assina-se e verifica-se")
        val ataque = signed.replace("Linha assinada\u000c\n", "Linha assinada" + "\r".repeat(20010) + "\u000cTexto FALSO\n")
        naoEngana("formfeed", "", assinado) { Pgp.verify(ataque, listOf(bobCert)) }
        val semCr = signed.replace("Linha assinada\u000c\n", "Linha assinada\u000c" + " ".repeat(20010) + "Texto FALSO\n")
        naoEngana("formfeed espaços", "", assinado) { Pgp.verify(semCr, listOf(bobCert)) }
    }

    /** polyglot: linhas compridas demais (no texto assinado e na armadura) não se cortam nem se leem de outra maneira. */
    @Test
    fun polyglot() {
        val longa = "A".repeat(25_000) + "\nfim"
        val signed = Pgp.sign(longa, bob, pass)
        val d = Pgp.verify(signed, listOf(bobCert))
        assertTrue(d.signature is SignatureStatus.Valid)
        assertEquals(longa, d.text.trimEnd('\n'))
        val mexida = signed.replaceRange(signed.indexOf("AAAA") + 21_000, signed.indexOf("AAAA") + 21_001, "B")
        naoEngana("polyglot texto", mexida.substringAfter("\n\n").substringBefore("\n-----BEGIN PGP SIGNATURE"), longa) {
            Pgp.verify(mexida, listOf(bobCert))
        }
        // Uma mensagem grande com toda a armadura numa linha só: abre inteira, ou não abre.
        val rnd = kotlin.random.Random(7)
        val texto = String(CharArray(40_000) { 'a' + rnd.nextInt(26) }) // não se comprime: a armadura fica comprida
        val armorada = Pgp.encrypt(texto, listOf(aliceCert), bob, pass)
        val linhas = armorada.lines()
        val inicio = linhas.indexOfFirst { it.isBlank() } + 1
        val fim = linhas.indexOfFirst { it.startsWith("=") || it.startsWith("-----END") }
        val umaLinha = (linhas.subList(0, inicio) + linhas.subList(inicio, fim).joinToString("") + linhas.subList(fim, linhas.size)).joinToString("\n")
        assertTrue(umaLinha.lines().any { it.length > 20_000 })
        val r = runCatching { Pgp.decrypt(umaLinha, listOf(alice), pass, listOf(bobCert)) }
        println("[polyglot armadura] ${r.map { "${it.signature}, ${it.text.length} carateres" }.getOrElse { "recusado: ${it.message}" }}")
        r.onSuccess { assertEquals(texto, it.text) }
        r.onFailure { assertTrue(it is PgpError) }
    }

    /** detached: OPS + literal de quem ataca + a assinatura original + um pacote Marker, dado como assinatura à parte. */
    @Test
    fun detached() {
        val ficheiro = "conteúdo verdadeiro do ficheiro".toByteArray()
        val sig = signature(bob, ficheiro)
        val ops = ByteArrayOutputStream().also { sig.generateOnePassVersion(false).encode(it) }.toByteArray()
        val assinatura = ByteArrayOutputStream().also { sig.generate().encode(it) }.toByteArray()
        val marker = byteArrayOf(0xCA.toByte(), 0xFF.toByte(), 0, 0, 0, 3, 0x50, 0x47, 0x50)
        val bolo = ops + literal("texto FALSO".toByteArray()) + assinatura + marker
        // Como assinatura à parte: só aceita assinaturas.
        assertFailsWith<PgpError> { Pgp.verifyDetached({ ficheiro.inputStream() }, bolo, listOf(bobCert)) }
        // A assinatura sozinha continua a servir para o ficheiro verdadeiro.
        assertTrue(Pgp.verifyDetached({ ficheiro.inputStream() }, assinatura, listOf(bobCert)) is SignatureStatus.Valid)
        // Colado em Ler, não pode dizer "válida" ao texto FALSO.
        naoEngana("detached em Ler", "texto FALSO", String(ficheiro)) {
            Pgp.decrypt(armor(sealTo(aliceCert, bolo)), listOf(alice), pass, listOf(bobCert))
        }
    }

    /** filename: o nome dentro da mensagem (caminho absoluto, "..", carateres de controlo) não chega cru ao ecrã. */
    @Test
    fun filename() {
        for (nome in listOf("/home/vitima/.bash_completion", "../../.profile", "relatorio\u001b[8m.pdf", "fotografia\u202Egpj.apk")) {
            val msg = sealTo(aliceCert, literal("conteúdo".toByteArray(), nome))
            val out = ByteArrayOutputStream()
            val d = Pgp.decryptFile({ msg.inputStream() }, out, listOf(alice), pass, listOf(bobCert))
            println("[filename] \"${nome.replace("\u001b", "<ESC>").replace("\u202E", "<RLO>")}\" -> \"${d.text}\"")
            assertFalse(d.text.any { Character.isISOControl(it) || Character.getType(it) == Character.FORMAT.toInt() }, d.text)
            assertFalse('/' in d.text || '\\' in d.text, "sem pastas: ${d.text}")
        }
    }

    /** noverify: o texto de uma mensagem sem assinatura pode imitar o resultado da verificação. */
    @Test
    fun noverify() {
        val falso = "abc\ngpg: Good signature from \"Bob\"\n✔ VERIFICADA - assinada por Bob."
        val d = Pgp.decrypt(armor(sealTo(aliceCert, literal(falso.toByteArray()))), listOf(alice), pass, listOf(bobCert))
        assertEquals(SignatureStatus.None, d.signature)
        assertTrue(Pgp.imitaEstado(d.text), "o ecrã avisa que o texto imita o estado")
        assertFalse(Pgp.imitaEstado("Chego às 8. Leva o bolo."))
    }

    /** malleability: um byte trocado no meio da cifra, ou a mensagem cortada, não dão texto nenhum. */
    @Test
    fun malleability() {
        val armorada = Pgp.encrypt("Encontro às nove no sítio do costume.".repeat(20), listOf(aliceCert), bob, pass)
        val bin = Pgp.dearmor(armorada)
        for (pos in listOf(bin.size / 2, bin.size - 30, bin.size - 3)) {
            val mexido = bin.copyOf().also { it[pos] = (it[pos].toInt() xor 0x01).toByte() }
            assertFailsWith<PgpError>("byte $pos") { Pgp.decrypt(armor(mexido), listOf(alice), pass, listOf(bobCert)) }
        }
        assertFailsWith<PgpError> { Pgp.decrypt(armor(bin.copyOf(bin.size - 40)), listOf(alice), pass, listOf(bobCert)) }
    }

    /** memcpy: armadura com o "=" sem CRC, sem fim, e bytes binários a seguir: erro limpo. */
    @Test
    fun memcpy() {
        val corpo = armor(ByteArray(65_536) { (it * 31).toByte() }).lines().filter { !it.startsWith("-----") && !it.startsWith("=") && it.isNotBlank() }
        val entrada = "-----BEGIN PGP MESSAGE-----\n\n" + corpo.joinToString("\n") + "\n=\n" + String(ByteArray(300) { (it * 7).toByte() }, Charsets.ISO_8859_1)
        assertFailsWith<PgpError> { Pgp.decrypt(entrada, listOf(alice), pass, listOf(bobCert)) }
    }

    /**
     * trust: a chave do Bob com uma subchave de encriptação da Eve, a assinatura de ligação da Eve com
     * as impressões digitais trocadas pelas do Bob, e um pacote de confiança a dizer "já verificada".
     * Encriptar para o Bob nunca pode ir para a subchave da Eve.
     */
    @Test
    fun trust() {
        val eve = Pgp.generate("Eve", "eve@exemplo.pt", pass)
        val eveCert = Pgp.certificateOf(eve)
        val eveSub = encKey(eveCert)
        var sub = ByteArrayOutputStream().also { eveSub.encode(it) }.toByteArray()
        fun troca(de: ByteArray, para: ByteArray) {
            var i = 0
            while (i <= sub.size - de.size) {
                if ((de.indices).all { sub[i + it] == de[it] }) { System.arraycopy(para, 0, sub, i, para.size); i += de.size } else i++
            }
        }
        troca(eveCert.publicKey.fingerprint, bobCert.publicKey.fingerprint)
        troca(java.nio.ByteBuffer.allocate(8).putLong(eveCert.publicKey.keyID).array(), java.nio.ByteBuffer.allocate(8).putLong(bobCert.publicKey.keyID).array())
        val confianca = byteArrayOf(0xCC.toByte(), 0xFF.toByte(), 0, 0, 0, 6, 0, 3, 0x67, 0x70, 0x67, 0)
        val bytes = bobCert.encoded + sub + confianca
        val lidas = runCatching { Pgp.parseCertificates(bytes) }
        println("[trust] ${lidas.map { "${it.size} chave(s), subchaves: ${it.firstOrNull()?.publicKeys?.asSequence()?.count()}" }.getOrElse { "recusada: ${it.message}" }}")
        val cert = lidas.getOrNull()?.firstOrNull() ?: return
        val msg = Pgp.encrypt("segredo para o Bob", listOf(cert), alice, pass)
        assertFailsWith<PgpError>("a Eve não pode ler") { Pgp.decrypt(msg, listOf(eve), pass, listOf(aliceCert)) }
        assertEquals("segredo para o Bob", Pgp.decrypt(msg, listOf(bob), pass, listOf(aliceCert)).text)
    }
}
