package app.reczi.pgp.core

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.13 (ponto 18, proposta 5): a mensagem isco e o modo isco. Só a ida e volta: com o código abre a
 * verdadeira, sem ele (ou no modo isco) só o isco, e o modo isco não toca no que está guardado.
 */
class DecoyTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val secret = MessageDigest.getInstance("SHA-256").digest("o nosso código".toByteArray())
    private val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass)
    private val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)

    private fun pgp(text: String) =
        Pgp.dearmor(Pgp.encrypt(text, listOf(Pgp.certificateOf(ana), Pgp.certificateOf(rui)), ana, pass, hideRecipients = true))

    @Test
    fun eachMessageOpensWithItsKey() {
        val verdadeira = pgp("Chego às 8.")
        val isco = pgp("Bom dia, tudo bem por aí?")
        val outro = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
        for (style in listOf(Disguise.Style.Code, Disguise.Style.Cancioneiro2, Disguise.Style.Cancioneiro, Disguise.Style.Cavaqueira)) repeat(3) {
            val t0 = System.nanoTime()
            val text = Disguise.hideWithDecoy(verdadeira, isco, style, secret)
            val escrita = (System.nanoTime() - t0) / 1_000_000
            val com = assertNotNull(Disguise.unseal(text, listOf(outro, secret)), "$style: com o código")
            assertContentEquals(verdadeira, com.pgp, "$style: com o código abre a verdadeira")
            assertEquals(1, com.secret)
            assertContentEquals(isco, Disguise.unseal(text, emptyList())?.pgp, "$style: sem código, o isco")
            assertContentEquals(isco, Disguise.unseal(text, listOf(outro))?.pgp, "$style: com outro código, o isco")
            if (it == 0) println("$style com isco: ${text.split(Regex("\\s+")).count { w -> w.isNotEmpty() }} palavras, escrito em $escrita ms")
        }
        // Sem isco, tudo como antes (os códigos passaram a ser tentados primeiro).
        for (style in listOf(Disguise.Style.Code, Disguise.Style.Cancioneiro2, Disguise.Style.Cancioneiro, Disguise.Style.Cavaqueira)) {
            assertContentEquals(verdadeira, Disguise.unseal(Disguise.hide(verdadeira, style, null), listOf(secret))?.pgp, "$style sem código")
            assertContentEquals(verdadeira, Disguise.unseal(Disguise.hide(verdadeira, style, secret), listOf(outro, secret))?.pgp, "$style com código")
        }
    }

    @Test
    fun decoyModeHidesCodesAndKeepsWhatIsSaved() {
        val store = MemoryStore()
        val a = Vault(store).apply { addMyKey(ana); importContacts(listOf(Pgp.certificateOf(rui))) }
        val b = Vault(MemoryStore()).apply { addMyKey(rui); importContacts(listOf(Pgp.certificateOf(ana))) }
        val anaFpr = a.snapshot().myKeys.single().info.fingerprint
        val ruiFpr = b.snapshot().myKeys.single().info.fingerprint
        a.setVerified(ruiFpr, true)
        b.setVerified(anaFpr, true)
        a.setCode(ruiFpr, "frase combinada entre os dois".toCharArray())
        b.setCode(anaFpr, "frase combinada entre os dois".toCharArray())
        a.setPin("1234".toCharArray())
        a.setDecoyPin("4321".toCharArray())
        assertEquals(PinResult.Decoy, a.checkPin("4321".toCharArray()))
        assertEquals(PinResult.Ok, a.checkPin("1234".toCharArray()))
        assertEquals(PinResult.Wrong, a.checkPin("9999".toCharArray()))

        val real = b.encrypt("Chego às 8.", listOf(anaFpr), ruiFpr, false, null, hideRecipients = true)
        val decoy = b.encrypt("Bom dia.", listOf(anaFpr), ruiFpr, false, null, hideRecipients = true)
        val text = b.disguise(real, Disguise.Style.Code, codeFpr = anaFpr, myFpr = ruiFpr, decoyArmored = decoy)
        val soCodigo = b.disguise(real, Disguise.Style.Code, codeFpr = anaFpr, myFpr = ruiFpr)
        assertEquals("Chego às 8.", a.decrypt(text, pass).text)

        val guardado = store.names().associateWith { store.read(it)!!.toList() }
        a.setDecoy(true)
        assertTrue(a.decoy)
        assertEquals("Bom dia.", a.decrypt(text, pass).text)
        assertNull(a.reveal(soCodigo), "a que só tem código não abre no modo isco")
        assertNull(a.snapshot().contacts.single().codeCheck)
        assertFalse(a.canChat(ruiFpr, anaFpr))
        assertTrue(a.hasPin())
        assertFalse(a.hasPanicPin())
        assertFalse(a.hasDecoyPin())
        assertTrue(a.confirmPin("4321".toCharArray()), "no modo isco, o PIN de isco faz de PIN da app")
        // O que se muda no modo isco fica em memória.
        a.setCode(ruiFpr, "outra frase qualquer aqui".toCharArray())
        assertNotNull(a.snapshot().contacts.single().codeCheck)
        a.saveNote(null, "isco", "nada de especial")
        assertEquals(1, a.snapshot().notes.size)
        a.setPin("1111".toCharArray())
        a.setPanicPin("2222".toCharArray())
        assertEquals(PinResult.Decoy, a.checkPin("1111".toCharArray()), "o PIN posto no modo isco abre o modo isco")
        a.clearPin()
        assertEquals(guardado, store.names().associateWith { store.read(it)!!.toList() })
        // O ecrã de bloqueio confere sempre os PINs guardados.
        assertEquals(PinResult.Ok, a.checkPin("1234".toCharArray()))
        assertEquals(PinResult.Decoy, a.checkPin("4321".toCharArray()))

        a.setDecoy(false)
        assertFalse(a.decoy)
        assertEquals("Chego às 8.", a.decrypt(text, pass).text)
        assertNotNull(a.snapshot().contacts.single().codeCheck)
        assertTrue(a.snapshot().notes.isEmpty())
        assertTrue(a.hasDecoyPin())
        // Sem PIN de isco guardado, o modo isco não liga.
        a.clearDecoyPin()
        a.setDecoy(true)
        assertFalse(a.decoy)
    }
}
