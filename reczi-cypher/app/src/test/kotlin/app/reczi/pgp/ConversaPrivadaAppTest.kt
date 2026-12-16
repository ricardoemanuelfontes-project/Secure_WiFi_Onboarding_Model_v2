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
        val ida = rui.chatSend(myFpr, ruiFpr, "Chego às 8.", Disguise.Style.Cancioneiro)
        read(ida)
        assertTrue("sem palavra-passe", dialogs().none { d -> all(d.window!!.decorView).any { it is EditText } })
        val shown = textOnScreen()
        assertTrue(shown, shown.contains("CONVERSA PRIVADA com Rui"))
        assertTrue(shown, shown.contains("Chego às 8."))
        assertTrue(shown, shown.contains("Só abre uma vez"))
        // A segunda vez já não abre.
        read(ida)
        assertTrue(dialogs().any { d -> all(d.window!!.decorView).filterIsInstance<TextView>().any { it.text.contains("já foi aberta") } })
        dismissAlerts()
        read(rui.chatSend(myFpr, ruiFpr, "Outra.", Disguise.Style.Cancioneiro))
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
        val got = rui.chatReceive(volta)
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
}
