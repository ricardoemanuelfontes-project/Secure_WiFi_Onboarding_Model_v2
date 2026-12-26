package app.reczi.pgp.core

import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.15 (ponto 19): a mensagem com prazo na conversa privada. O prazo vai no texto cifrado e o cabeçalho
 * diz que ele lá está; depois do prazo a chave apaga-se na mesma, mas o texto não sai do cofre.
 */
class PrazoTest {
    private val segredo = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())
    private val ana = "A".repeat(40)
    private val rui = "B".repeat(40)
    private val sA = X25519PrivateKeyParameters(SecureRandom())
    private val sR = X25519PrivateKeyParameters(SecureRandom())
    private val doRui = ConversaPrivada.Estaticas(listOf(sR), listOf(sA.generatePublicKey().encoded))
    private val T0 = 1_800_000_000_000L // janeiro de 2027, num minuto certo
    private val HORA = 3_600_000L

    @AfterTest
    fun repor() { ConversaPrivada.relogio = { System.currentTimeMillis() } }

    private fun comeco(v2: Boolean) =
        if (v2) ConversaPrivada.startV2(segredo, sA, sR.generatePublicKey().encoded) else ConversaPrivada.start(segredo, rui)

    /** Nas duas versões: o texto e o prazo voltam certos, e uma mensagem sem prazo fica como sempre foi. */
    @Test
    fun theDeadlineComesBackWithTheText() {
        for (v2 in listOf(false, true)) {
            val s = comeco(v2)
            val com = ConversaPrivada.encrypt(s, "Às nove, no sítio do costume.", T0 + HORA)
            val sem = ConversaPrivada.encrypt(s, "Está bem.")
            assertEquals(listOf(if (v2) 0x12 else 0x11, if (v2) 2 else 1), listOf(com[0].toInt(), sem[0].toInt()))
            val a = assertNotNull(ConversaPrivada.decrypt(null, segredo, rui, com, doRui))
            assertEquals("Às nove, no sítio do costume." to T0 + HORA, a.texto to a.ate)
            assertEquals(if (v2) 2 else 1, a.versao, "o bit do prazo não é uma versão da conversa")
            val b = assertNotNull(ConversaPrivada.decrypt(a.estado, segredo, rui, sem, doRui))
            assertEquals("Está bem." to null, b.texto to b.ate)
            // Fora de ordem: a mensagem com prazo que ficou para trás abre com a chave guardada.
            val c = assertNotNull(ConversaPrivada.decrypt(null, segredo, rui, sem, doRui))
            val d = assertNotNull(ConversaPrivada.decrypt(c.estado, segredo, rui, com, doRui))
            assertTrue(d.atrasada && d.ate == T0 + HORA)
        }
    }

    /**
     * Ataque: quem apanha a mensagem no caminho (e sabe o código, senão nem vê o cabeçalho) tira-lhe o prazo,
     * ou põe-no numa que não o tem. Não abre: o bit vai autenticado e as chaves são outras.
     */
    @Test
    fun nobodyInTheMiddleAddsOrRemovesTheDeadline() {
        for (ate in listOf(T0, null)) {
            val m = ConversaPrivada.encrypt(comeco(true), "Combinado.", ate)
            m[0] = (m[0].toInt() xor 0x10).toByte()
            assertNull(ConversaPrivada.decrypt(null, segredo, rui, m, doRui))
        }
    }

    private val pass = "cavalo bateria agrafo correto".toCharArray()

    /** A Ana e o Rui, cada um com o seu cofre e o mesmo código. */
    private inner class Par {
        val anaKey = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val ruiKey = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val af = Pgp.fingerprint(anaKey)
        val rf = Pgp.fingerprint(ruiKey)
        val va = cofre(anaKey, ruiKey, rf)
        val vr = cofre(ruiKey, anaKey, af)

        private fun cofre(minha: org.bouncycastle.openpgp.PGPSecretKeyRing, dele: org.bouncycastle.openpgp.PGPSecretKeyRing, fpr: String) =
            Vault(MemoryStore()).apply {
                addMyKey(minha)
                importContacts(listOf(Pgp.certificateOf(dele)))
                setCode(fpr, "palavras muito secretas combinadas em pessoa".toCharArray())
            }

        fun escreve(t: String, ate: Long?, estilo: Disguise.Style = Disguise.Style.Code) =
            va.chatSend(rf, af, t, estilo, passphrase = pass.copyOf(), until = ate)
    }

    /** Pelo cofre: dentro do prazo mostra-se; no minuto em que acaba já não, e a chave apagou-se na mesma. */
    @Test
    fun afterTheDeadlineTheVaultKeepsTheTextAndTheKeyIsGone() {
        var agora = T0
        ConversaPrivada.relogio = { agora }
        val p = Par()
        val a = p.escreve("Dentro do prazo.", T0 + HORA)
        val b = p.escreve("Fora do prazo.", T0 + HORA, Disguise.Style.Cancioneiro2)
        val c = p.escreve("Sem prazo.", null)
        agora = T0 + HORA - 1
        val aberta = assertNotNull(p.vr.chatReceive(a, pass.copyOf()))
        assertEquals(listOf("Dentro do prazo.", T0 + HORA, false), listOf(aberta.text, aberta.until, aberta.expired))
        agora = T0 + HORA
        val passada = assertNotNull(p.vr.chatReceive(b, pass.copyOf()))
        assertEquals(listOf("", T0 + HORA, true), listOf(passada.text, passada.until, passada.expired))
        // Atrasar o relógio depois já não a traz de volta: a chave dela apagou-se quando ela abriu.
        agora = T0
        assertFailsWith<PgpError> { p.vr.chatReceive(b, pass.copyOf()) }
        // A conversa segue, nos dois sentidos.
        assertEquals("Sem prazo.", p.vr.chatReceive(c, pass.copyOf())?.text)
        assertEquals("Recebido.", p.va.chatReceive(p.vr.chatSend(p.af, p.rf, "Recebido.", Disguise.Style.Code), pass.copyOf())?.text)
    }

    /** Limite escrito: uma mensagem que nunca foi aberta abre com o relógio atrasado. */
    @Test
    fun limit_aClockSetBackStillOpensAMessageThatWasNeverOpened() {
        var agora = T0
        ConversaPrivada.relogio = { agora }
        val p = Par()
        val m = p.escreve("Por abrir.", T0 + HORA)
        agora = T0 + 30 * 24 * HORA // um mês depois...
        agora = T0 + 1 // ... com o relógio posto para trás
        assertEquals("Por abrir.", p.vr.chatReceive(m, pass.copyOf())?.text)
    }
}
