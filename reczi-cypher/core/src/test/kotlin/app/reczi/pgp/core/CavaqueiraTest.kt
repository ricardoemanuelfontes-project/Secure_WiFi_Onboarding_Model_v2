package app.reczi.pgp.core

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.12: a conversa ([Cavaqueira], selo v6). Só a ida e volta, para a app nunca entregar uma conversa
 * que não abre; a bateria de ataques e as mutações ficam para depois.
 */
class CavaqueiraTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val secret = MessageDigest.getInstance("SHA-256").digest("o nosso código".toByteArray())

    private fun pgp(text: String = "Chego às 8."): ByteArray {
        val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        return Pgp.dearmor(Pgp.encrypt(text, listOf(Pgp.certificateOf(ana), Pgp.certificateOf(rui)), ana, pass, hideRecipients = true))
    }

    @Test
    fun throughTheDisguiseWithAndWithoutCode() {
        val m = pgp()
        val other = MessageDigest.getInstance("SHA-256").digest("outro código".toByteArray())
        for (s in listOf(null, secret)) {
            val t0 = System.nanoTime()
            val text = Disguise.hide(m, Disguise.Style.Cavaqueira, s)
            val ms = (System.nanoTime() - t0) / 1_000_000
            val o = assertNotNull(Disguise.unseal(text, listOfNotNull(other, s)), "abre (${s != null})")
            assertContentEquals(m, o.pgp)
            assertEquals(if (s == null) -1 else 1, o.secret, "o código certo")
            assertTrue(Disguise.answersTalk(o.answering), "traz o tema para a resposta: ${o.answering}")
            if (s != null) assertNull(Disguise.unseal(text, listOf(other)), "sem o código não abre")
            val palavras = text.split(Regex("\\s+")).count { it.isNotEmpty() }
            println("${if (s == null) "sem" else "com"} código: ${m.size} bytes PGP, ${Disguise.units(text, Disguise.Style.Cavaqueira)} balões, $palavras palavras, $ms ms")
        }
    }

    /** Copiada do WhatsApp com nome e hora, e com as respostas do outro pelo meio: abre na mesma. */
    @Test
    fun pastedFromAChatAppWithRepliesInTheMiddle() {
        val m = pgp()
        val text = Disguise.hide(m, Disguise.Style.Cavaqueira)
        val linhas = text.lines()
        val colado = buildString {
            for ((i, l) in linhas.withIndex()) {
                append("[24/12/26, 15:${(10 + i % 50).toString().padStart(2, '0')}] Ana: ").append(l).append('\n')
                if (i % 7 == 3) append("[24/12/26, 15:${(10 + i % 50).toString().padStart(2, '0')}] Rui: Fiz um bolo de laranja delicioso para a família.\n")
            }
        }
        assertContentEquals(m, Disguise.unseal(colado, emptyList())?.pgp, "com prefixos e respostas pelo meio")
        assertContentEquals(m, Disguise.unseal(text.uppercase(), emptyList())?.pgp, "em maiúsculas")
        assertContentEquals(m, Disguise.unseal("Olá! Isto é outra coisa.\n$text\nAté logo.", emptyList())?.pgp, "com texto antes e depois")
    }

    /** Pela app: a Ana escreve em conversa, o Rui abre e responde no mesmo assunto, a Ana abre a resposta. */
    @Test
    fun aConversationThroughTheApp() {
        val anaKey = Pgp.generate("Ana", "ana@exemplo.pt", pass)
        val ruiKey = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        val ana = Vault(MemoryStore()).apply { addMyKey(anaKey); importContacts(listOf(Pgp.certificateOf(ruiKey))) }
        val rui = Vault(MemoryStore()).apply { addMyKey(ruiKey); importContacts(listOf(Pgp.certificateOf(anaKey))) }
        val anaFpr = ana.snapshot().myKeys.single().info.fingerprint
        val ruiFpr = rui.snapshot().myKeys.single().info.fingerprint
        ana.setVerified(ruiFpr, true)
        rui.setVerified(anaFpr, true)
        val ida = ana.disguise(ana.encrypt("Chego às 8.", listOf(ruiFpr), anaFpr, true, pass, hideRecipients = true), Disguise.Style.Cavaqueira, myFpr = anaFpr, contactFpr = ruiFpr)
        val r1 = rui.decrypt(ida, pass)
        assertEquals("Chego às 8.", r1.text)
        val tema = assertNotNull(r1.answering)
        assertTrue(Disguise.answersTalk(tema), tema)
        val volta = rui.disguise(rui.encrypt("Até já.", listOf(anaFpr), ruiFpr, true, pass, hideRecipients = true), Disguise.Style.Cavaqueira, myFpr = ruiFpr, answering = tema, contactFpr = anaFpr)
        assertEquals("Até já.", ana.decrypt(volta, pass).text)
        // No modo compacto (sem assinatura nem cópia para quem escreve), a mais curta que a app faz.
        val compacta = ana.disguise(ana.encrypt("Chego às 8.", listOf(ruiFpr), anaFpr, false, null, toSelf = false, hideRecipients = true),
            Disguise.Style.Cavaqueira, myFpr = anaFpr, contactFpr = ruiFpr)
        assertEquals("Chego às 8.", rui.decrypt(compacta, pass).text)
        println("compacta: ${Disguise.units(compacta, Disguise.Style.Cavaqueira)} balões, ${compacta.split(Regex("\\s+")).count { it.isNotEmpty() }} palavras; " +
            "normal: ${Disguise.units(ida, Disguise.Style.Cavaqueira)} balões, ${ida.split(Regex("\\s+")).count { it.isNotEmpty() }} palavras")
        val dir = java.io.File(System.getProperty("amostras.dir") ?: "build")
        dir.mkdirs()
        java.io.File(dir, "conversa-exemplo.txt").writeText("=== A Ana escreve ($tema) ===\n$ida\n\n=== O Rui responde ===\n$volta\n")
        println("exemplo em ${java.io.File(dir, "conversa-exemplo.txt").absolutePath}")
    }

    /** A conversa privada também se escreve em conversa. */
    @Test
    fun thePrivateChatInConversation() {
        val msg = ByteArray(96) { (it * 7).toByte() }
        val text = Disguise.hideChat(msg, secret, Disguise.Style.Cavaqueira)
        val o = assertNotNull(Disguise.unsealChat(text, listOf(MessageDigest.getInstance("SHA-256").digest("x".toByteArray()), secret)))
        assertContentEquals(msg, o.msg)
        assertEquals(1, o.secret)
        assertNull(Disguise.unseal(text, listOf(secret)), "não se confunde com uma mensagem normal")
        println("conversa privada (96 bytes): ${Disguise.units(text, Disguise.Style.Cavaqueira)} balões, ${text.split(Regex("\\s+")).count { it.isNotEmpty() }} palavras")
    }

    /** Textos que não são conversas não abrem nem rebentam. */
    @Test
    fun otherTextsDontOpen() {
        for (t in listOf("", "Olá", "Fiz um bolo. Ficou ótimo. A Joana adorou. ".repeat(200), "?".repeat(5000), "a b c. ".repeat(3000))) {
            assertNull(Disguise.unseal(t, listOf(secret)))
        }
    }
}
