package app.reczi.pgp.core

import org.bouncycastle.bcpg.AEADAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator
import org.bouncycastle.openpgp.PGPLiteralData
import org.bouncycastle.openpgp.PGPLiteralDataGenerator
import org.bouncycastle.openpgp.operator.bc.BcPBEKeyEncryptionMethodGenerator
import org.bouncycastle.openpgp.operator.bc.BcPGPDataEncryptorBuilder
import org.pgpainless.PGPainless
import org.pgpainless.algorithm.DocumentSignatureType
import org.pgpainless.encryption_signing.EncryptionOptions
import org.pgpainless.encryption_signing.ProducerOptions
import org.pgpainless.encryption_signing.SigningOptions
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.util.Passphrase
import java.io.ByteArrayOutputStream
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * As correções da auditoria de dezembro de 2026 (AUDITORIA.md). Cada teste falha sem a correção
 * respetiva (confirmado tirando-a: ver AUDITORIA.md, "Mutação").
 */
class AuditoriaCorrecoesTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val pw = "palavra passe longa".toCharArray()
    private val plain = "conteudo secreto do backup".toByteArray()

    private fun literal(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        PGPLiteralDataGenerator().open(out, PGPLiteralData.BINARY, "", data.size.toLong(), Date()).use { it.write(data) }
        return out.toByteArray()
    }

    /** Backup com palavra-passe: SEIPDv1 (o de sempre) ou, com [aead], o formato novo SKESKv6 + SEIPDv2. */
    private fun backup(aead: Boolean): ByteArray {
        val b = BcPGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256).setWithIntegrityPacket(true)
        if (aead) b.setWithAEAD(AEADAlgorithmTags.OCB, 6).setUseV6AEAD()
        val gen = PGPEncryptedDataGenerator(b)
        gen.addMethod(BcPBEKeyEncryptionMethodGenerator(pw))
        val out = ByteArrayOutputStream()
        gen.open(out, ByteArray(1 shl 12)).use { it.write(literal(plain)) }
        return out.toByteArray()
    }

    // ---------------------------------------------------------------- achado 1: openPasswordBackup

    @Test
    fun passwordBackupOpensOrRefusesNeverReturnsTheInputAsIs() {
        val v1 = backup(aead = false)
        assertContentEquals(plain, Pgp.openPasswordBackup(v1, pw), "o backup normal continua a abrir")
        assertFailsWith<WrongPassphraseError> { Pgp.openPasswordBackup(v1, "outra palavra passe".toCharArray()) }

        // O formato AEAD novo (a PGPainless 1.7.8 não o sabe abrir): antes "abria" com qualquer
        // palavra-passe e devolvia o próprio ficheiro cifrado.
        val v2 = backup(aead = true)
        for (p in listOf(pw, "outra palavra passe".toCharArray())) {
            val e = assertFailsWith<PgpError> { Pgp.openPasswordBackup(v2, p) }
            assertTrue(e !is WrongPassphraseError || p !== pw, "não é a palavra-passe que está mal: ${e.message}")
        }

        // Um texto qualquer: antes era devolvido tal como veio.
        assertFailsWith<PgpError> { Pgp.openPasswordBackup("isto não é um backup, é só texto".toByteArray(), pw) }
        assertFailsWith<PgpError> { Pgp.openPasswordBackup(ByteArray(0), pw) }
    }

    // ---------------------------------------------------------------- achado 2: extractPublicKeys

    private val begin = "-----BEGIN PGP PUBLIC KEY BLOCK-----"
    private val end = "-----END PGP PUBLIC KEY BLOCK-----"

    /** O comportamento antigo (com o regex), como referência. */
    private fun reference(text: String): String {
        val blocks = Regex("$begin.*?$end", RegexOption.DOT_MATCHES_ALL).findAll(text).map { it.value }.toList()
        return if (blocks.isEmpty()) text else blocks.joinToString("\n")
    }

    @Test
    fun extractPublicKeysIsLinearWithManyBeginsAndNoEnd() {
        // 16 000 BEGIN sem END (578 KB): com o regex demorava 29 s.
        val hostile = "$begin\n".repeat(16_000)
        val t0 = System.nanoTime()
        assertEquals(hostile, Pgp.extractPublicKeys(hostile))
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue(ms < 1_000, "demorou $ms ms")
    }

    @Test
    fun extractPublicKeysGivesTheSameResultAsBefore() {
        val pieces = listOf(begin, end, "\n", "texto ", "A", "-----", "BEGIN", "$begin\nabc\n$end", "olá ")
        val rnd = java.util.Random(7)
        repeat(3_000) {
            val text = buildString { repeat(rnd.nextInt(12)) { append(pieces[rnd.nextInt(pieces.size)]) } }
            assertEquals(reference(text), Pgp.extractPublicKeys(text), "texto: $text")
        }
        val key = Pgp.armor(Pgp.certificateOf(Pgp.generate("Ana", "ana@exemplo.pt", pass)))
        val invite = "Olá! A minha chave:\n\n$key\n\nAbraço"
        assertEquals(key.trim().substringAfter("").let { reference(invite) }, Pgp.extractPublicKeys(invite))
        assertTrue(Pgp.extractPublicKeys(invite).startsWith(begin))
    }

    // ---------------------------------------------------------------- achado 4: "só assinada"

    @Test
    fun signedOnlyOrPasswordOnlyMessageSaysWhyInsteadOfWrongPassword() {
        val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val v = Vault(MemoryStore()).apply { addMyKey(ana) }
        val out = ByteArrayOutputStream()
        val protector = SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.copyOf()))
        PGPainless.encryptAndOrSign().onOutputStream(out)
            .withOptions(ProducerOptions.sign(SigningOptions.get().addInlineSignature(protector, ana, DocumentSignatureType.BINARY_DOCUMENT)).setAsciiArmor(true))
            .use { it.write("só assinado".toByteArray()) }
        val signedOnly = out.toString(Charsets.UTF_8.name())
        val e1 = assertFailsWith<PgpError> { v.decrypt(signedOnly, pass) }
        assertTrue(e1 !is WrongPassphraseError && "não está encriptada" in e1.message.orEmpty(), "${e1.message}")
        val e2 = assertFailsWith<PgpError> { Pgp.decrypt(signedOnly, listOf(ana), pass, emptyList()) }
        assertTrue(e2 !is WrongPassphraseError && "não está encriptada" in e2.message.orEmpty(), "${e2.message}")

        val out2 = ByteArrayOutputStream()
        PGPainless.encryptAndOrSign().onOutputStream(out2)
            .withOptions(ProducerOptions.encrypt(EncryptionOptions.encryptCommunications().addPassphrase(Passphrase(pw.copyOf()))).setAsciiArmor(true))
            .use { it.write("só com palavra-passe".toByteArray()) }
        val e3 = assertFailsWith<PgpError> { v.decrypt(out2.toString(Charsets.UTF_8.name()), pass) }
        assertTrue(e3 !is WrongPassphraseError && "palavra-passe, não para uma chave" in e3.message.orEmpty(), "${e3.message}")
    }

    // ---------------------------------------------------------------- achado 5: BouncyCastle

    @Test
    fun bouncyCastleIsAtLeast187() {
        val v = org.bouncycastle.jce.provider.BouncyCastleProvider().versionStr
        val (major, minor) = v.split(".").map { it.toInt() }
        assertTrue(major > 1 || minor >= 87, "BouncyCastle $v: os CVEs de 2026 só estão corrigidos no 1.87")
    }
}
