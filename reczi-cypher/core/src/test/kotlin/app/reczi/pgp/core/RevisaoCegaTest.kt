package app.reczi.pgp.core

import org.bouncycastle.openpgp.PGPSecretKeyRing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * O que a revisão às cegas (1.8) encontrou, já corrigido: cada teste falhava antes da correção.
 * Os que acabam em "Limite" passam e documentam um limite que fica (está no THREAT_MODEL).
 */
class RevisaoCegaTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val phrase = "o gato comeu a sardinha"

    private class Side(val vault: Vault, val fpr: String, val key: PGPSecretKeyRing)

    private fun side(name: String): Side {
        val key = Pgp.generate(name, "${name.lowercase()}@exemplo.pt", pass)
        return Side(Vault(MemoryStore()).apply { addMyKey(key) }, Pgp.fingerprint(key), key)
    }

    private fun knowEachOther(a: Side, b: Side, code: String? = null) {
        a.vault.importContacts(listOf(Pgp.certificateOf(b.key)))
        a.vault.setVerified(b.fpr, true)
        b.vault.importContacts(listOf(Pgp.certificateOf(a.key)))
        b.vault.setVerified(a.fpr, true)
        if (code != null) {
            a.vault.setCode(b.fpr, code.toCharArray())
            b.vault.setCode(a.fpr, code.toCharArray())
        }
    }

    private val alice by lazy { side("Alice") }
    private val bob by lazy { side("Bob").also { knowEachOther(alice, it) } }

    /** Um PS depois do bloco assinado não está assinado: o resultado diz que havia e não o inclui. */
    @Test
    fun textAfterTheSignatureIsFlaggedAndLeftOut() {
        val signed = Pgp.sign("Empresto-te 10 euros.", bob.key, pass)
        val r = alice.vault.verify(signed.trimEnd() + "\n\nPS: afinal são 1000 euros, para o IBAN PT50 0000 0000 0000 0000 0000 0.\n")
        assertTrue(r.signature is SignatureStatus.Valid && r.signerVerified)
        assertTrue(r.unsignedAfter)
        assertEquals("Empresto-te 10 euros.", r.text.trimEnd())
        assertFalse(alice.vault.verify(signed).unsignedAfter)
    }

    /** As variantes de injeção à volta do bloco: as do cabeçalho são recusadas, as de depois ficam assinaladas. */
    @Test
    fun cleartextInjectionsAreRefusedOrFlagged() {
        val signed = Pgp.sign("Texto verdadeiro", bob.key, pass)
        val hashLine = Regex("Hash: [A-Za-z0-9]+").find(signed)!!.value
        val sigStart = signed.indexOf("-----BEGIN PGP SIGNATURE-----")
        for (forged in listOf(
            signed.replaceFirst(hashLine, "$hashLine\nNota: Texto FALSO"),
            signed.replaceFirst(hashLine, "$hashLine\nComment: Texto FALSO"),
            signed.replaceFirst(hashLine, "$hashLine\nTexto FALSO"),
        )) {
            assertFailsWith<PgpError> { alice.vault.verify(forged) }
        }
        for (forged in listOf(
            signed.trimEnd() + "\nTexto FALSO\n",
            signed.trimEnd() + "\n\n\n\n\n\n\n\n\n\nTexto FALSO\n",
            signed.trimEnd() + "\n-----BEGIN PGP SIGNED MESSAGE-----\n$hashLine\n\nTexto FALSO\n" + signed.substring(sigStart),
        )) {
            val r = alice.vault.verify(forged)
            assertTrue(r.unsignedAfter)
            assertEquals("Texto verdadeiro", r.text.trimEnd())
            assertFalse("FALSO" in r.text)
        }
        // Um comentário dentro da armadura da assinatura não é texto assinado e não aparece no texto.
        val withComment = signed.substring(0, sigStart) + "-----BEGIN PGP SIGNATURE-----\nComment: Texto FALSO\n" +
            signed.substring(sigStart + "-----BEGIN PGP SIGNATURE-----\n".length)
        val r = alice.vault.verify(withComment)
        assertTrue(r.signature is SignatureStatus.Valid)
        assertEquals("Texto verdadeiro", r.text.trimEnd())
        // Fins de linha do Windows continuam a verificar.
        val lf = signed.replace("\r\n", "\n")
        assertTrue(alice.vault.verify(lf).signature is SignatureStatus.Valid)
        assertTrue(alice.vault.verify(lf.replace("\n", "\r\n")).signature is SignatureStatus.Valid)
    }

    /**
     * A mesma frase com dois contactos deixava um deles fechar mensagens com o código do outro (e a
     * app dizia que vinham do outro). Agora a app recusa-a; com frases diferentes, tudo como antes.
     */
    @Test
    fun theSamePhraseWithTwoContactsIsRefused() {
        val ana = side("Ana")
        val rui = side("Rui")
        val carla = side("Carla")
        knowEachOther(ana, rui, phrase)
        knowEachOther(ana, carla)
        val e = assertFailsWith<PgpError> { ana.vault.setCode(carla.fpr, phrase.toCharArray()) }
        assertTrue("Rui" in e.message!!, e.message)
        ana.vault.setCode(carla.fpr, "outra frase só com a Carla".toCharArray())
        // Voltar a combinar a mesma frase com o mesmo contacto continua a dar.
        ana.vault.setCode(rui.fpr, phrase.toCharArray())
    }

    /** Restaurar o backup de outra pessoa não verifica contactos que já cá estavam por verificar, nem lhes põe código. */
    @Test
    fun someoneElsesBackupDoesNotTouchMyExistingContacts() {
        val ana = side("Ana")
        val mallory = side("Mallory")
        val eve = side("Eve")
        val zé = side("Zé")
        ana.vault.importContacts(listOf(Pgp.certificateOf(eve.key)))
        mallory.vault.importContacts(listOf(Pgp.certificateOf(eve.key), Pgp.certificateOf(zé.key)))
        mallory.vault.setVerified(eve.fpr, true)
        mallory.vault.setVerified(zé.fpr, true)
        mallory.vault.setCode(eve.fpr, "frase que a Mallory sabe".toCharArray())
        val pw = "palavra-passe do clube 2026".toCharArray()
        ana.vault.importBackup(mallory.vault.exportBackup(pw), pw)
        val contacts = ana.vault.snapshot().contacts.associateBy { it.info.fingerprint }
        assertFalse(contacts.getValue(eve.fpr).verified)
        assertNull(contacts.getValue(eve.fpr).codeCheck)
        // Um contacto novo, que só vem no backup, traz a verificação (é o caso de restaurar o teu).
        assertTrue(contacts.getValue(zé.fpr).verified)
    }

    /** Sete vezes a mesma palavra da lista são uns 10 bits: tem aviso. As frases sorteadas nunca têm. */
    @Test
    fun repeatedListWordsAreFlaggedAsWeak() {
        val w = "vida vida vida vida vida vida vida"
        assertTrue(CodeWords.isGenerated(w.toCharArray()))
        assertTrue(CodeWords.weakness(w.toCharArray()).isNotEmpty())
        repeat(2000) { assertEquals(emptyList(), CodeWords.weakness(CodeWords.generate())) }
    }

    /** U+2028 e U+2029 mudam de linha num ecrã: num nome, passam a espaço; numa chave nova, são recusados. */
    @Test
    fun namesCannotBreakLines() {
        assertEquals("Mallory VERIFICADA - assinada por Alice", Pgp.displayName("Mallory VERIFICADA - assinada por Alice"))
        assertEquals("a b", Pgp.displayName("a b"))
        assertFailsWith<PgpError> { Pgp.generate("Mallory Alice", "m@exemplo.pt", pass) }
    }

    /**
     * Limite (passa): sem código secreto a etiqueta do disfarce tem chave pública, por isso quem
     * tem a app consegue alterar os bytes PGP de um disfarce e voltar a fechá-lo. O conteúdo não se
     * forja: a integridade e a assinatura são as do OpenPGP. Aqui tira-se uma cópia da chave de
     * sessão e a mensagem abre igual.
     */
    @Test
    fun noCodeDisguiseCanBeResealedLimit() {
        val ana = side("Ana")
        val rui = side("Rui")
        knowEachOther(ana, rui)
        val armored = rui.vault.encrypt("Chego às 8.", listOf(ana.fpr), rui.fpr, true, pass, toSelf = true, hideRecipients = true)
        val pgp = assertNotNull(Disguise.reveal(rui.vault.disguise(armored, Disguise.Style.Chat)))
        val opened = listOf(pgp.copyOfRange(96, pgp.size), pgp.copyOfRange(0, 96) + pgp.copyOfRange(192, pgp.size)).firstNotNullOf { altered ->
            runCatching { ana.vault.decrypt(Disguise.hide(altered, Disguise.Style.Chat), pass) }.getOrNull()
        }
        assertEquals("Chego às 8.", opened.text)
        assertTrue(opened.signature is SignatureStatus.Valid)
    }
}
