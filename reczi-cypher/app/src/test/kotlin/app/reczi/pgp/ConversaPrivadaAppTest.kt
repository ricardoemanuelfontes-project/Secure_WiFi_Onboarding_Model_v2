package app.reczi.pgp

import android.app.AlertDialog
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import app.reczi.pgp.core.Disguise
import app.reczi.pgp.core.MemoryStore
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import javax.crypto.KeyGenerator

/**
 * 1.8, na app: a conversa privada (sem PGP, com chave nova em cada mensagem). A Ana (a app) e o Rui
 * (um cofre à parte, como se fosse o telemóvel dele) combinaram o mesmo código secreto.
 * 1.9: as chaves são Curve25519, por isso a conversa é da versão 2 (ligada às chaves PGP): começar,
 * abrir o começo e abrir a primeira resposta pedem a palavra-passe; o resto não.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConversaPrivadaAppTest {
    private lateinit var controller: ActivityController<MainActivity>
    private val activity get() = controller.get()
    private val app get() = RuntimeEnvironment.getApplication()
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val phrase = "palavras muito secretas combinadas em pessoa"
    private lateinit var ruiFpr: String
    private lateinit var myFpr: String
    private lateinit var rui: Vault

    @Before
    fun setUp() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        shadowOf(app).grantPermissions("android.permission.HIDE_OVERLAY_WINDOWS")
        app.noBackupFilesDir.listFiles()?.forEach { it.deleteRecursively() }
        Vaults.useForTests(app, key)
        val v = Vaults.vault(app)
        val me = Pgp.generate("Ana", "ana@exemplo.pt", pass).also { v.addMyKey(it) }
        val ruiKey = Pgp.generate("Rui", "rui@exemplo.pt", pass)
        v.importContacts(listOf(Pgp.certificateOf(ruiKey)))
        myFpr = Pgp.fingerprint(me)
        ruiFpr = Pgp.fingerprint(ruiKey)
        v.setVerified(ruiFpr, true)
        rui = Vault(MemoryStore()).apply {
            addMyKey(ruiKey)
            importContacts(listOf(Pgp.certificateOf(me)))
            setVerified(myFpr, true)
        }
    }

    private fun combine() {
        Vaults.vault(app).setCode(ruiFpr, phrase.toCharArray())
        rui.setCode(myFpr, phrase.toCharArray())
    }

    private fun launch() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitIdle()
        dismissAlerts()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun waitIdle(timeoutMs: Long = 60_000) {
        val end = System.currentTimeMillis() + timeoutMs
        while (true) {
            idle()
            Thread.sleep(30)
            idle()
            val busy = ShadowDialog.getShownDialogs().any { d -> d.isShowing && all(d.window!!.decorView).any { it is android.widget.ProgressBar } }
            if (!busy) return
            check(System.currentTimeMillis() < end) { "Demorou demasiado" }
        }
    }

    private fun all(v: View): List<View> =
        if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else listOf(v)

    private fun screen(): List<View> = all(activity.window.decorView).filter { it.isShown }
    private fun textOnScreen() = screen().filterIsInstance<TextView>().joinToString("\n") { it.text }
    private fun dialogs(): List<AlertDialog> = ShadowDialog.getShownDialogs().filterIsInstance<AlertDialog>().filter { it.isShowing }

    private fun click(text: String) {
        val v = screen().filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
        assertNotNull("Não encontrei \"$text\" no ecrã", v)
        assertTrue(v!!.performClick())
        idle()
    }

    private fun dismissAlerts() {
        repeat(5) {
            val d = dialogs().lastOrNull() ?: return
            (d.getButton(AlertDialog.BUTTON_POSITIVE) ?: return).performClick()
            idle()
        }
    }

    private fun box(text: String): CheckBox? = screen().filterIsInstance<CheckBox>().firstOrNull { it.text.startsWith(text) }
    private fun chatBox() = box("Conversa privada com Rui")

    private fun openWrite() {
        click("☰")
        click("✉  Escrever (encriptar)")
    }

    private fun chooseFormat(label: String) {
        val s = screen().filterIsInstance<Spinner>().first { s -> (0 until s.adapter.count).any { s.adapter.getItem(it).toString() == label } }
        s.setSelection((0 until s.adapter.count).first { s.adapter.getItem(it).toString() == label })
        idle()
    }

    private fun read(text: String) {
        click("☰")
        click("📥  Ler (desencriptar)")
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Cola aqui a mensagem (normal ou disfarçada)" }.setText(text)
        click("Desencriptar")
        waitIdle()
    }

    /** O texto de todos os diálogos abertos (para as mensagens de erro dos testes). */
    private fun dialogTexts() = dialogs().joinToString("\n---\n") { d -> all(d.window!!.decorView).filterIsInstance<TextView>().joinToString("\n") { it.text } }

    /** Os diálogos abertos que pedem uma palavra-passe. */
    private fun passphraseDialogs() = dialogs().filter { d -> all(d.window!!.decorView).any { it is EditText } }

    /** Escreve [p] no diálogo da palavra-passe da conversa privada e carrega em OK. */
    private fun typePassphrase(p: String = String(pass)) {
        waitIdle()
        val d = passphraseDialogs().last()
        val texts = all(d.window!!.decorView).filterIsInstance<TextView>().joinToString("\n") { it.text }
        assertTrue(texts, texts.contains("chave"))
        all(d.window!!.decorView).filterIsInstance<EditText>().first().setText(p)
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        waitIdle()
    }

    private fun written(): String = screen().filterIsInstance<EditText>().map { it.text.toString() }
        .first { it.lines().size > 20 || it.matches(Regex("[A-Za-z0-9_-]{60,}")) }

    @Test
    fun theOptionNeedsACodeAndIsRememberedForTheContact() {
        launch()
        openWrite()
        box("Rui")!!.performClick()
        idle()
        assertNull("sem código não há conversa privada", chatBox())
        controller.pause().stop().destroy()
        combine()
        launch()
        openWrite()
        box("Rui")!!.performClick()
        idle()
        val c = chatBox()
        assertNotNull("com código há conversa privada", c)
        c!!
        assertFalse("vem desligada", c.isChecked)
        c.performClick()
        idle()
        assertTrue(textOnScreen().contains("Cada mensagem abre uma só vez"))
        assertFalse("sem assinatura", box("Assinar com a minha chave")!!.isEnabled)
        assertFalse("sem modo compacto", box("Modo compacto")!!.isEnabled)
        assertNull("o código vai sempre", box("Fechar com o código secreto"))
        // Com outro destinatário a mais (além de ti), não há conversa.
        box("Eu: Ana")!!.performClick()
        idle()
        assertNotNull("a Ana não conta", chatBox())
        // Lembrada para o Rui, também depois de fechar e abrir a app.
        val end = System.currentTimeMillis() + 30_000
        while (Vaults.vault(app).prefs()["privchat-$ruiFpr"] != "1") { check(System.currentTimeMillis() < end); idle(); Thread.sleep(30) }
        controller.pause().stop().destroy()
        launch()
        openWrite()
        box("Rui")!!.performClick()
        idle()
        assertTrue(chatBox()!!.isChecked)
    }

    @Test
    fun receiveOnceAndReplyInTheConversation() {
        combine()
        launch()
        val ida = rui.chatSend(myFpr, ruiFpr, "Chego às 8.", Disguise.Style.Cancioneiro, passphrase = pass.copyOf())
        read(ida)
        // 1.9: o começo da versão 2 abre com a chave da Ana: a app pede a palavra-passe uma vez.
        assertEquals("o começo pede a palavra-passe", 1, passphraseDialogs().size)
        typePassphrase()
        val shown = textOnScreen()
        assertTrue(dialogTexts() + "\n===\n" + shown, shown.contains("CONVERSA PRIVADA com Rui <rui@exemplo.pt>: só quem tem a chave PGP deste contacto e o vosso código"))
        assertTrue(shown, shown.contains("Chego às 8."))
        assertTrue(shown, shown.contains("Só abre uma vez"))
        // A segunda vez já não abre (e não pede a palavra-passe para o dizer).
        read(ida)
        assertTrue("reabrir não pede a palavra-passe", passphraseDialogs().isEmpty())
        assertTrue(dialogs().any { d -> all(d.window!!.decorView).filterIsInstance<TextView>().any { it.text.contains("já foi aberta") } })
        dismissAlerts()
        read(rui.chatSend(myFpr, ruiFpr, "Outra.", Disguise.Style.Cancioneiro))
        assertTrue("a segunda do mesmo começo já não pede", passphraseDialogs().isEmpty())
        // Responder segue na conversa, em poema e em desgarrada.
        screen().filterIsInstance<android.widget.Button>().first { it.text.startsWith("Responder a Rui") }.performClick()
        idle()
        assertTrue(chatBox()!!.isChecked)
        chooseFormat("Disfarçado: poema")
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Mensagem" }.setText("Até já.")
        click("Encriptar")
        waitIdle()
        assertTrue("sem palavra-passe", dialogs().none { d -> all(d.window!!.decorView).any { it is EditText } })
        val volta = written()
        assertTrue(textOnScreen().contains("Responde em desgarrada"))
        assertTrue(textOnScreen().contains("Conversa ligada às vossas chaves PGP."))
        // O Rui começou: a primeira resposta abre com a chave dele.
        val got = rui.chatReceive(volta, pass.copyOf())
        assertNotNull("o Rui abre a resposta", got)
        got!!
        assertEquals("Até já.", got.text)
        assertEquals(myFpr, got.contactFpr)
        // Em código, com "PGP normal" escolhido.
        click("Limpar")
        chooseFormat("PGP normal")
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Mensagem" }.setText("em código")
        click("Encriptar")
        waitIdle()
        assertEquals("em código", rui.chatReceive(written())?.text)
    }

    /**
     * Começar uma conversa da versão 2 na app: pede a palavra-passe uma vez; cancelar ou errar não deixa
     * conversa começada; a seguinte já não pede.
     */
    @Test
    fun startingAConversationAsksForThePassphraseOnce() {
        combine()
        launch()
        fun escreve(t: String) {
            openWrite()
            box("Rui")!!.performClick()
            idle()
            if (!chatBox()!!.isChecked) chatBox()!!.performClick()
            idle()
            chooseFormat("PGP normal")
            screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Mensagem" }.setText(t)
            click("Encriptar")
            waitIdle()
        }
        escreve("olá")
        assertEquals("começar pede a palavra-passe", 1, passphraseDialogs().size)
        passphraseDialogs().last().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        idle()
        waitIdle()
        assertFalse("cancelar não começa nada", Vaults.vault(app).hasChat(ruiFpr))
        click("Encriptar")
        typePassphrase("errada errada errada")
        assertTrue(dialogs().any { d -> all(d.window!!.decorView).filterIsInstance<TextView>().any { it.text.contains("Palavra-passe errada") } })
        dismissAlerts()
        assertFalse("errar não começa nada", Vaults.vault(app).hasChat(ruiFpr))
        click("Encriptar")
        typePassphrase()
        val ida = written()
        assertTrue(textOnScreen(), textOnScreen().contains("quem ainda tiver a app 1.8 não a abre"))
        val got = rui.chatReceive(ida, pass.copyOf())
        assertNotNull(got)
        assertEquals("olá", got!!.text)
        assertEquals(2, got.version)
        click("Limpar")
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Mensagem" }.setText("outra")
        click("Encriptar")
        waitIdle()
        assertTrue("a seguinte não pede", passphraseDialogs().isEmpty())
        assertEquals("outra", rui.chatReceive(written())?.text)
    }

    /**
     * Ponto 12 na app: ao abrir a app, as chaves saltadas com 7 dias ou mais saem do cofre, mesmo que
     * nunca mais se abra uma mensagem dessa conversa. Controlo negativo: M86 (sem a limpeza ao abrir).
     */
    @Test
    fun oldSkippedKeysLeaveTheVaultWhenTheAppOpens() {
        val antes = hex(ESTADO_2023)
        val store = Vaults.store(app)
        store.write("chat-$ruiFpr", antes)
        launch()
        val end = System.currentTimeMillis() + 30_000
        while (store.read("chat-$ruiFpr")!!.contentEquals(antes)) {
            check(System.currentTimeMillis() < end) { "as chaves saltadas antigas ficaram no cofre" }
            idle()
            Thread.sleep(30)
        }
        assertEquals("já não há nenhuma para apagar", 0, Vaults.vault(app).purgeChats())
        assertTrue("ficou mais pequeno (sem as duas)", store.read("chat-$ruiFpr")!!.size < antes.size)
    }

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    /**
     * Um estado da conversa privada com duas chaves saltadas de 2023-11-14 (antigas). A proveniência
     * está presa no core: ConversaV2Test.theAppTestStateIsThe18StateReadIn2023.
     */
    private val ESTADO_2023 =
            "52435632011eea2ff18f8256b58b0014675c18d2de494549404b4b3e8976501ad5e30d706638b7d9b8d5e139b5ec50d2e0b3" +
            "238fe4e560e99726cf3974c7eee472fa7f6793579c3c2eec921e8b3d6514259d0c138a687c45693529009a6c3eae80fab763" +
            "feb7d9fc7a298ae740f3edc9f7ea4a666d139a83a91dce63c1762ace998bbe27ddcb3b0ea1c323f33e721caf78bfa8236afa" +
            "3ec86c3af87dad125d9eb4224bafe258469f325a312ccef5ebe0e7a5974a4b227c45693529009a6c3eae80fab763feb7d9fc" +
            "7a298ae740f3edc9f7ea4a666d1300000000000000030000000000027c45693529009a6c3eae80fab763feb7d9fc7a298ae7" +
            "40f3edc9f7ea4a666d1300000000a154b62b6d443288104af7d71d68c5e25943455d0235969be84e515f32ada37a0000018b" +
            "cfe568007c45693529009a6c3eae80fab763feb7d9fc7a298ae740f3edc9f7ea4a666d130000000117765ff70a876bc95810" +
            "40ecbc88a97c32591c2e6c013dd3855b863d4ba0685a0000018bcfe5680000017a3c28bf5de76dfe3e9e98b4469087130000"
}
