package app.reczi.pgp

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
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

/** O que a revisão às cegas (1.8) encontrou no ecrã, já corrigido: cada teste falhava antes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RevisaoCegaAppTest {
    private lateinit var controller: ActivityController<MainActivity>
    private val activity get() = controller.get()
    private val pass = "cavalo bateria agrafo correto"

    @Before
    fun setUp() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app).grantPermissions("android.permission.HIDE_OVERLAY_WINDOWS")
        Vaults.useForTests(app, key)
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitIdle()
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

    private fun dialogs(): List<AlertDialog> = ShadowDialog.getShownDialogs().filterIsInstance<AlertDialog>().filter { it.isShowing }

    private fun click(text: String) {
        val v = screen().filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
        assertNotNull("Não encontrei \"$text\" no ecrã", v)
        assertTrue(v!!.performClick())
        idle()
    }

    private fun field(hint: String): EditText = screen().filterIsInstance<EditText>().first { it.hint?.toString() == hint }

    private fun dismissAlerts() {
        repeat(5) {
            val d = dialogs().lastOrNull() ?: return
            (d.getButton(AlertDialog.BUTTON_POSITIVE) ?: return).performClick()
            idle()
        }
    }

    private fun typePassphrase(p: String = pass) {
        waitIdle()
        val d = dialogs().last()
        all(d.window!!.decorView).filterIsInstance<EditText>().first().setText(p)
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        waitIdle()
    }

    private fun menu(item: String) {
        click("☰")
        click(item)
    }

    private fun createKey() {
        dismissAlerts()
        field("Nome").setText("Ana")
        field("Email").setText("ana@exemplo.pt")
        field("Palavra-passe (mín. 12 caracteres)").setText(pass)
        field("Repete a palavra-passe").setText(pass)
        click("Criar chave")
        waitIdle()
        dismissAlerts()
    }

    private fun shownTexts() = screen().filterIsInstance<TextView>().filter { it !is EditText }.map { it.text.toString() }

    private fun signed(text: String): String {
        field("Texto a assinar").setText(text)
        click("Assinar")
        typePassphrase()
        return screen().filterIsInstance<EditText>().map { it.text.toString() }.first { it.contains("BEGIN PGP SIGNED MESSAGE") }
    }

    private fun verify(pasted: String) {
        field("Cola aqui o texto assinado que recebeste").setText(pasted)
        click("Verificar")
        waitIdle()
    }

    /**
     * Um cabeçalho inventado por cima do texto é recusado; um PS depois do bloco fica de fora: o
     * veredicto vem com o aviso e com o texto que está de facto assinado.
     */
    @Test
    fun theVerdictComesWithTheSignedTextOnly() {
        createKey()
        menu("✍  Assinar e verificar")
        val s = signed("Empresto-te 10 euros.")
        val hash = Regex("Hash: [A-Za-z0-9]+").find(s)!!.value
        verify(s.replaceFirst(hash, "$hash\nNota: afinal são 1000 euros, para o IBAN PT50 0000 0000 0000 0000 0000 0"))
        assertFalse(shownTexts().any { "✔ VERIFICADA" in it })
        assertTrue(dialogs().any { d -> all(d.window!!.decorView).filterIsInstance<TextView>().any { "Hash:" in it.text } })
        dismissAlerts()

        verify(s + "\nPS: e devolve-os só em 2030.\n")
        val shown = shownTexts()
        assertTrue(shown.any { "✔ VERIFICADA" in it && "NÃO está assinada" in it })
        assertTrue(shown.any { it.trimEnd() == "Empresto-te 10 euros." })
        assertFalse(shown.any { "2030" in it })
    }

    /** A limpeza dos 45 s não apaga o que outra app copiou depois; apaga a cópia da app. */
    @Test
    fun clipboardClearOnlyRemovesWhatTheAppCopied() {
        val app = RuntimeEnvironment.getApplication()
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        activity.copy("texto desencriptado", sensitive = true)
        cm.setPrimaryClip(ClipData.newPlainText("banco", "código 482913")) // outra app, depois
        ClipboardClearReceiver().onReceive(app, Intent(app, ClipboardClearReceiver::class.java))
        assertEquals("código 482913", cm.primaryClip!!.getItemAt(0).text?.toString())

        activity.copy("outro texto desencriptado", sensitive = true)
        ClipboardClearReceiver().onReceive(app, Intent(app, ClipboardClearReceiver::class.java))
        val left = if (cm.hasPrimaryClip()) cm.primaryClip?.getItemAt(0)?.text?.toString() else null
        assertTrue(left.isNullOrEmpty())
    }

    /** Uma mensagem pequena pode abrir em 4 MB de texto: o ecrã mostra só o início. */
    @Test
    fun hugeTextIsCutOnScreen() {
        val big = "A".repeat(MainActivity.MAX_SHOWN_TEXT + 10)
        val s = shown(big)
        assertTrue(s.length < MainActivity.MAX_SHOWN_TEXT + 200)
        assertTrue(s.endsWith("${big.length} caracteres]"))
        assertEquals("curto", shown("curto"))
        assertNull(null)
    }
}
