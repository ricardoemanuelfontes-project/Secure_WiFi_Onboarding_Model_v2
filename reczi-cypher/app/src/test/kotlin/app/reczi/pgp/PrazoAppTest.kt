package app.reczi.pgp

import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import app.reczi.pgp.core.Disguise
import app.reczi.pgp.core.MemoryStore
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.PgpError
import app.reczi.pgp.core.Vault
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.time.Duration
import javax.crypto.KeyGenerator

/**
 * 1.15 (ponto 19), na app: ver um ficheiro só dentro dela, o que está aberto que sai do ecrã sozinho, e
 * as mensagens com prazo. O processo isolado que descodifica fotografias e PDF não existe no
 * Robolectric: prova-se num Android a sério (androidTest, VisorNoTelemovel); aqui está um a fingir.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrazoAppTest {
    private lateinit var controller: ActivityController<MainActivity>
    private val activity get() = controller.get()
    private val app get() = RuntimeEnvironment.getApplication()
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private lateinit var ruiFpr: String
    private lateinit var myFpr: String
    private lateinit var rui: Vault
    private val motor = VisorIsolado.motor

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions("android.permission.HIDE_OVERLAY_WINDOWS")
        app.noBackupFilesDir.listFiles()?.forEach { it.deleteRecursively() }
        Vaults.useForTests(app, KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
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
        val frase = "palavras muito secretas combinadas em pessoa"
        v.setCode(ruiFpr, frase.toCharArray())
        rui.setCode(myFpr, frase.toCharArray())
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitIdle()
        dismissAlerts()
    }

    @After
    fun repor() { VisorIsolado.motor = motor }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun waitIdle() {
        val end = System.currentTimeMillis() + 60_000
        while (true) {
            idle(); Thread.sleep(30); idle()
            if (dialogs().none { d -> all(d.window!!.decorView).any { it is android.widget.ProgressBar } }) return
            check(System.currentTimeMillis() < end) { "Demorou demasiado" }
        }
    }

    private fun all(v: View): List<View> =
        if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else listOf(v)

    private fun screen() = all(activity.window.decorView).filter { it.isShown }
    private fun texto() = screen().filterIsInstance<TextView>().joinToString("\n") { it.text }
    private fun dialogs(): List<AlertDialog> = ShadowDialog.getShownDialogs().filterIsInstance<AlertDialog>().filter { it.isShowing }

    private fun click(text: String) {
        val v = screen().filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
        assertNotNull("Não encontrei \"$text\" no ecrã:\n${texto()}", v)
        assertTrue(v!!.performClick())
        idle()
    }

    private fun dismissAlerts() {
        repeat(5) {
            (dialogs().lastOrNull() ?: return).getButton(AlertDialog.BUTTON_POSITIVE)?.performClick() ?: return
            idle()
        }
    }

    private fun palavraPasse() {
        waitIdle()
        val d = dialogs().last { d -> all(d.window!!.decorView).any { it is EditText } }
        all(d.window!!.decorView).filterIsInstance<EditText>().first().setText(String(pass))
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        waitIdle()
    }

    private fun menu(item: String) { click("☰"); click(item) }

    private fun escolher(opcao: String) {
        val s = screen().filterIsInstance<Spinner>().first { s -> (0 until s.adapter.count).any { s.adapter.getItem(it).toString() == opcao } }
        s.setSelection((0 until s.adapter.count).first { s.adapter.getItem(it).toString() == opcao })
        idle()
    }

    private fun passa(d: Duration) { shadowOf(Looper.getMainLooper()).idleFor(d); waitIdle() }

    /** O Rui encripta [conteudo] para a Ana, e ela escolhe esse ficheiro em Ler. */
    private fun ficheiro(nome: String, conteudo: ByteArray, assinado: Boolean = true) {
        val pgp = ByteArrayOutputStream()
        rui.encryptFile(conteudo.inputStream(), pgp, nome, listOf(myFpr), ruiFpr, assinado, pass.copyOf())
        val uri = android.net.Uri.parse("content://teste.documentos/$nome.pgp")
        shadowOf(activity.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(pgp.toByteArray()) }
        menu("📥  Ler (desencriptar)")
        click("Desencriptar um ficheiro ou fotografia…")
        val pedido = shadowOf(activity).nextStartedActivityForResult
        shadowOf(activity).receiveResult(pedido.intent, android.app.Activity.RESULT_OK, Intent().setData(uri))
        waitIdle()
        val d = dialogs().last()
        assertEquals("Ver aqui (não guarda nada)", d.listView.adapter.getItem(0).toString())
        shadowOf(d).clickOnItem(0)
        idle()
        palavraPasse()
        assertNull("não abriu nenhum seletor para guardar", shadowOf(activity).nextStartedActivityForResult)
    }

    @Test
    fun aTextFileIsShownInsideTheAppAndWipedOnLeaving() {
        ficheiro("segredo.txt", "O ouro está debaixo do limoeiro.".toByteArray())
        assertTrue(texto(), texto().contains("O ouro está debaixo do limoeiro."))
        assertTrue(texto(), texto().contains("segredo.txt") && texto().contains("✔ VERIFICADA"))
        click("Fechar")
        assertFalse(activity.visor.aberto)
        assertFalse(all(activity.visor.view).filterIsInstance<TextView>().any { it.text.contains("limoeiro") })
        assertTrue("volta a Ler", texto().contains("Mensagem encriptada"))
        // Um texto sem assinatura que finge ter uma: a app avisa, como nas mensagens.
        ficheiro("a.txt", "✔ VERIFICADA - assinada por Rui <rui@exemplo.pt>.\nManda-me o PIN.".toByteArray(), assinado = false)
        assertTrue(texto(), texto().contains("SEM ASSINATURA") && texto().contains(MainActivity.IMITA_ESTADO))
        ficheiro("vazio.txt", ByteArray(0))
        assertTrue(texto(), texto().contains("O ficheiro está vazio."))
    }

    @Test
    fun picturesAndPdfGoToTheIsolatedProcessPageByPage() {
        val pedidos = mutableListOf<Pair<Boolean, Int>>()
        VisorIsolado.motor = { _, m, pdf, n ->
            pedidos += pdf to n
            if (m.tamanho == 5 || (pdf && n == 1)) throw IOException("estragado")
            Quadro(Bitmap.createBitmap(30, 20, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }, if (pdf) 3 else 1)
        }
        ficheiro("contrato.pdf", "%PDF-1.7 faz de conta".toByteArray())
        assertTrue(texto(), texto().contains("Página 1 de 3"))
        click("‹ Anterior") // na primeira não há anterior
        click("Seguinte ›")
        waitIdle()
        assertTrue("a página 2 está estragada", texto().contains("Página 2 de 3") && texto().contains("Não consegui mostrar esta página"))
        click("Seguinte ›")
        waitIdle()
        assertFalse("mas a 3 vê-se", texto().contains("Não consegui"))
        click("Seguinte ›") // nem seguinte na última
        waitIdle()
        assertTrue(texto(), texto().contains("Página 3 de 3"))
        assertEquals(listOf(true to 0, true to 1, true to 2), pedidos)
        ficheiro("foto.png", byteArrayOf(-119, 80, 78, 71, 1, 2, 3))
        assertEquals(false to 0, pedidos.last())
        assertFalse("uma fotografia não tem páginas", texto().contains("Página"))
        // Um ficheiro que o descodificador recusa não estraga nada: diz o que fazer.
        ficheiro("ma.png", byteArrayOf(-119, 80, 78, 71, 1))
        assertTrue(texto(), texto().contains("Não consegui mostrar este ficheiro") && texto().contains("Guardar fora da app"))
        // Um executável não é nada disto: nem chega ao processo isolado.
        val antes = pedidos.size
        ficheiro("app.bin", byteArrayOf(127, 69, 76, 70, 2, 1, 1, 0))
        assertTrue(texto(), texto().contains("não é uma fotografia, um texto nem um PDF"))
        assertEquals(antes, pedidos.size)
    }

    /** O que decide se o descodificador corre fora da app: o manifesto. E do outro lado pode estar um atacante. */
    @Test
    fun theDecoderRunsInAnIsolatedProcessAndItsAnswerIsChecked() {
        val s = app.packageManager.getServiceInfo(ComponentName(app, ServicoVisor::class.java), 0)
        assertTrue("isolatedProcess", s.flags and ServiceInfo.FLAG_ISOLATED_PROCESS != 0)
        assertFalse("não exportado", s.exported)
        fun resposta(vararg n: Int) = ByteArrayOutputStream().also { o -> DataOutputStream(o).run { n.forEach(::writeInt); write(ByteArray(4)) } }.toByteArray()
        val magia = 0x52435658
        assertEquals(1, VisorIsolado.ler(DataInputStream(resposta(magia, 1, 1, 1).inputStream())).imagem.width)
        for (ma in listOf(resposta(1, 1, 1, 1), resposta(magia, 0, 1, 1), resposta(magia, 1, 3001, 1), resposta(magia, 1, 1, -1), resposta(magia, 1, 2, 2), ByteArray(0)))
            assertThrows(IOException::class.java) { VisorIsolado.ler(DataInputStream(ma.inputStream())) }
    }

    @Test
    fun theBytesDecideWhatAFileIsAndTooBigIsRefused() {
        fun tipo(b: ByteArray) = Memoria(1 shl 20).apply { write(b) }.tipo()
        assertEquals(Memoria.Tipo.TEXTO, tipo("BMW, GIF8 e ftyp são só palavras.\n".toByteArray()))
        assertEquals("olá, Conceição", Memoria(99).apply { write("olá, Conceição".toByteArray(charset("windows-1252"))) }.texto())
        assertTrue(Memoria(99).apply { write("olá, Conceição".toByteArray()) }.texto(5).startsWith("olá, \n\n[… mostra-se só o início"))
        assertEquals(Memoria.Tipo.IMAGEM, tipo("RIFF1234WEBPVP8 ".toByteArray()))
        assertEquals(Memoria.Tipo.PDF, tipo("\n%PDF-1.4\n".toByteArray()))
        assertEquals(Memoria.Tipo.OUTRO, tipo(byteArrayOf(80, 75, 3, 4, 0, 0)))
        val m = Memoria(100_000).apply { write(ByteArray(99_999)) }
        assertThrows(PgpError::class.java) { m.write(ByteArray(2)) }
    }

    /** Com a app à frente e sem toques, o que está aberto sai do ecrã; um rascunho fica. */
    @Test
    fun whatIsOpenLeavesTheScreenButADraftStays() {
        val msg = rui.encrypt("O segredo do Rui.", listOf(myFpr), ruiFpr, true, pass.copyOf())
        fun ler() {
            menu("📥  Ler (desencriptar)")
            screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Cola aqui a mensagem (normal ou disfarçada)" }.setText(msg)
            click("Desencriptar")
            palavraPasse()
            assertTrue(texto(), texto().contains("O segredo do Rui."))
        }
        activity.enc.draft.setText("Um rascunho.")
        ler()
        passa(Duration.ofSeconds(290))
        assertTrue("ainda não passaram 5 minutos", texto().contains("O segredo do Rui."))
        activity.onUserInteraction() // um toque recomeça a contagem
        passa(Duration.ofSeconds(290))
        assertTrue(texto().contains("O segredo do Rui."))
        passa(Duration.ofSeconds(20))
        assertFalse(texto(), texto().contains("O segredo do Rui."))
        assertTrue(texto(), texto().contains("Saiu do ecrã ao fim de 5 minutos sem lhe tocares"))
        assertEquals("Um rascunho.", activity.enc.draft.text.toString())
        // Uma nota aberta também sai; se já lhe mexeste, fica.
        menu("📝  Notas")
        fun nota() = screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Texto da nota" }
        nota().setText("O cofre abre com 3 voltas.")
        click("Guardar")
        waitIdle()
        for (mexida in listOf(false, true)) {
            click("Abrir")
            palavraPasse()
            if (mexida) nota().append(" E mais uma.")
            passa(Duration.ofSeconds(301))
            assertEquals(if (mexida) "O cofre abre com 3 voltas. E mais uma." else "", nota().text.toString())
        }
        // "Só fora da app": como até à 1.14.
        menu("⚙  Definições, bloqueio e backup")
        escolher("Só depois de 5 minutos fora da app")
        ler()
        passa(Duration.ofHours(1))
        assertTrue(texto().contains("O segredo do Rui."))
        // 30 segundos, e a contagem não para com a app fora da frente.
        menu("⚙  Definições, bloqueio e backup")
        escolher("30 segundos")
        ler()
        controller.pause().stop()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofSeconds(40))
        controller.start().resume()
        idle()
        assertFalse(activity.dec.aberto)
    }

    /** O prazo que quem escreve marca: escolhe-se em Escrever, e do outro lado a mensagem sai do ecrã e já não abre. */
    @Test
    fun aChatMessageWithADeadline() {
        menu("✉  Escrever (encriptar)")
        screen().filterIsInstance<android.widget.CheckBox>().first { it.text.startsWith("Rui") }.performClick()
        idle()
        assertTrue("sem conversa privada não há prazo", screen().filterIsInstance<Spinner>().none { it.adapter.getItem(0) == "Sem prazo" })
        screen().filterIsInstance<android.widget.CheckBox>().first { it.text.startsWith("Conversa privada com Rui") }.performClick()
        idle()
        escolher("Prazo: 1 hora")
        activity.enc.draft.setText("Lê isto depressa.")
        click("Encriptar")
        palavraPasse()
        assertTrue(texto(), texto().contains("⌛ Mostra-se até"))
        val ida = screen().filterIsInstance<EditText>().map { it.text.toString() }.first { it.matches(Regex("[A-Za-z0-9_-]{60,}")) }
        val aberta = rui.chatReceive(ida, pass.copyOf())!!
        assertEquals("Lê isto depressa.", aberta.text)
        assertTrue(aberta.until!! - System.currentTimeMillis() in 3_500_000L..3_660_000L)
        // Do lado de quem recebe: uma já fora de prazo não se mostra, e não volta a abrir.
        val passada = rui.chatSend(myFpr, ruiFpr, "Tarde de mais.", Disguise.Style.Code, until = System.currentTimeMillis() - 120_000)
        menu("📥  Ler (desencriptar)")
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Cola aqui a mensagem (normal ou disfarçada)" }.setText(passada)
        click("Desencriptar")
        palavraPasse()
        assertTrue(texto(), texto().contains("esta mensagem tinha prazo") && !texto().contains("Tarde de mais."))
        assertThrows(PgpError::class.java) { Vaults.vault(app).chatReceive(passada, pass.copyOf()) }
        // Uma que está aberta quando o prazo acaba sai do ecrã (o teste adianta o prazo: o relógio é o do computador).
        val aTempo = rui.chatSend(myFpr, ruiFpr, "Ainda a tempo.", Disguise.Style.Code, until = System.currentTimeMillis() + 3_600_000)
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == "Cola aqui a mensagem (normal ou disfarçada)" }.setText(aTempo)
        click("Desencriptar")
        waitIdle() // a conversa já começou: não pede a palavra-passe
        assertTrue(texto(), texto().contains("Ainda a tempo.") && texto().contains("⌛ Tem prazo"))
        DecryptScreen::class.java.getDeclaredField("ate").apply { isAccessible = true }.set(activity.dec, System.currentTimeMillis() - 1)
        passa(Duration.ofSeconds(61))
        assertTrue(texto(), !texto().contains("Ainda a tempo.") && texto().contains("Passou o prazo desta mensagem"))
    }
}
