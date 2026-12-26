package app.reczi.pgp

import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import app.reczi.pgp.core.ChaveNfc
import app.reczi.pgp.core.Pgp
import org.bouncycastle.bcpg.BCPGInputStream
import org.bouncycastle.bcpg.PacketTags
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowCardEmulation
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowNfcAdapter
import org.xmlpull.v1.XmlPullParser
import javax.crypto.KeyGenerator

/**
 * Ponto 16 (1.11) na app: passar a chave pública por NFC. O protocolo testa-se no núcleo
 * (ChaveNfcTest); aqui, a ligação ao Android: o serviço só responde com o ecrã de partilha aberto,
 * o modo de leitor só fica ligado com o ecrã de leitura aberto, e a chave lida entra pelo caminho de
 * sempre (o do QR), com os mesmos avisos. Não foi experimentado entre dois telemóveis verdadeiros.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NfcAppTest {
    private lateinit var controller: ActivityController<MainActivity>
    private val activity get() = controller.get()
    private val app get() = RuntimeEnvironment.getApplication()
    private val pass = "cavalo bateria agrafo correto"
    private val servicoNfc get() = ComponentName(app, ServicoNfc::class.java)

    @Before
    fun setUp() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        shadowOf(app).grantPermissions("android.permission.HIDE_OVERLAY_WINDOWS")
        Vaults.useForTests(app, key)
    }

    /** A partilha é global (como no telemóvel): não pode passar de um teste para o seguinte. */
    @After
    fun tearDown() = PartilhaNfc.fechar(app)

    private fun abrirApp(nfc: Boolean = true, hce: Boolean = true, ligado: Boolean = true) {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, nfc)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION, hce)
        ShadowNfcAdapter.setNfcHardwareExists(nfc)
        NfcAdapter.getDefaultAdapter(app)?.let { Shadow.extract<ShadowNfcAdapter>(it).setEnabled(ligado) }
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitIdle()
        dismissAlerts()
    }

    // ------------------------------------------------------------------ ajudas (como no AppFlowTest)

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

    private fun dialogText(d: AlertDialog = dialogs().last()): String =
        all(d.window!!.decorView).filterIsInstance<TextView>().joinToString("\n") { it.text.toString() }

    private fun press(which: Int) {
        assertTrue(dialogs().last().getButton(which).performClick())
        idle()
        waitIdle()
    }

    private fun dismissAlerts() {
        repeat(5) {
            val d = dialogs().lastOrNull() ?: return
            (d.getButton(AlertDialog.BUTTON_POSITIVE) ?: return).performClick()
            idle()
        }
    }

    private fun click(text: String) {
        val v = screen().filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }
        assertNotNull("Não encontrei \"$text\" no ecrã", v)
        assertTrue(v!!.performClick())
        idle()
        waitIdle()
    }

    private fun textOnScreen(): String = screen().filterIsInstance<TextView>().joinToString("\n") { it.text.toString() }

    private fun withMyKey() {
        activity.change("…", { activity.vault.addMyKey(Pgp.generate("Eu", "eu@exemplo.pt", pass.toCharArray())) })
        waitIdle()
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02X".format(it) }

    private fun leitor() = Shadow.extract<ShadowNfcAdapter>(NfcAdapter.getDefaultAdapter(app)!!)

    /** O que o NFC do Android vê: procura os serviços pela ação, e um serviço desligado não aparece. */
    private fun servicoRegistado(): Boolean =
        app.packageManager.queryIntentServices(Intent(HostApduService.SERVICE_INTERFACE).setPackage(app.packageName), 0)
            .any { it.serviceInfo.name == ServicoNfc::class.java.name }

    /**
     * O serviço, como o sistema o chama quando outro telemóvel encosta. Criado à mão de propósito:
     * `Robolectric.buildService` liga o componente para o poder criar (medido: o estado passava de
     * DISABLED a ENABLED), e voltava a ligar o que a app tinha acabado de desligar.
     */
    private fun servico() = ServicoNfc()

    private fun selectNoServico() = hex(servico().processCommandApdu(ChaveNfc.SELECT, null))

    private fun pacotes(b: ByteArray): List<Int> {
        val i = BCPGInputStream(b.inputStream())
        val tags = mutableListOf<Int>()
        while (i.nextPacketTag() >= 0) {
            tags += i.nextPacketTag()
            i.readPacket()
        }
        return tags
    }

    /**
     * Um telemóvel do outro lado (IsoDep). A sombra do Robolectric não responde a nada: a ligação cai.
     * Na API 34, `Tag.createMockTag` (escondido) ganhou um quarto argumento, o `cookie`.
     */
    private fun etiquetaIsoDep(): Tag = Tag::class.java
        .getMethod("createMockTag", ByteArray::class.java, IntArray::class.java, Array<Bundle>::class.java, Long::class.javaPrimitiveType)
        .invoke(null, byteArrayOf(1, 2, 3, 4), intArrayOf(3 /* TagTechnology.ISO_DEP */), arrayOf(Bundle()), 0L) as Tag

    private val lerPorNfc = "Ler por NFC do telemóvel do contacto"

    // ------------------------------------------------------------------ partilhar

    @Test
    fun aChavePublicaSoPassaComOEcraDePartilhaAberto() {
        abrirApp()
        withMyKey()
        val minha = activity.snap.myKeys.single()
        activity.show(MainActivity.TAB_KEYS)
        idle()
        // Antes de abrir: o serviço não está registado e, mesmo chamado, não dá nada.
        assertFalse(servicoRegistado())
        assertEquals("6A82", selectNoServico())

        click("Partilhar por NFC")
        val texto = dialogText()
        assertTrue(texto, Pgp.prettyFingerprint(minha.info.fingerprint) in texto && activity.wordsOf(minha.info.fingerprint) in texto)
        assertTrue(servicoRegistado())
        assertEquals(servicoNfc, ShadowCardEmulation.getPreferredService())
        // Outro telemóvel lê-a pelo serviço: é a parte pública, sem nada da privada.
        val lida = ChaveNfc.ler({ servico().processCommandApdu(it, null) })
        assertArrayEquals(Pgp.certificateOf(minha.ring).encoded, lida)
        val tags = pacotes(lida)
        assertTrue("$tags", PacketTags.SECRET_KEY !in tags && PacketTags.SECRET_SUBKEY !in tags && PacketTags.PUBLIC_KEY in tags)

        press(AlertDialog.BUTTON_POSITIVE) // Fechar
        assertEquals("6A82", selectNoServico())
        assertFalse(servicoRegistado())
        assertNull(ShadowCardEmulation.getPreferredService())
    }

    @Test
    fun voltarAtrasOuSairDaAppFechaAPartilha() {
        abrirApp()
        withMyKey()
        activity.show(MainActivity.TAB_KEYS)
        idle()
        // Voltar atrás: o diálogo cancela-se.
        click("Partilhar por NFC")
        assertEquals("9000", selectNoServico().takeLast(4))
        dialogs().last().cancel()
        idle()
        assertEquals("6A82", selectNoServico())
        assertFalse(servicoRegistado())
        assertNull(ShadowCardEmulation.getPreferredService())
        // Sair da app (outra app à frente, ou o ecrã desliga-se).
        click("Partilhar por NFC")
        assertEquals("9000", selectNoServico().takeLast(4))
        controller.pause()
        idle()
        assertEquals("6A82", selectNoServico())
        assertFalse(servicoRegistado())
        assertNull(ShadowCardEmulation.getPreferredService())
        assertTrue(dialogs().none { "Partilhar por NFC" in dialogText(it) })
    }

    @Test
    fun seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir() {
        abrirApp()
        // A app foi fechada à força com a partilha aberta: o serviço ficou ligado.
        app.packageManager.setComponentEnabledSetting(servicoNfc, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        assertTrue("controlo: ligado, o sistema vê-o", servicoRegistado())
        controller.recreate()
        waitIdle()
        assertFalse(servicoRegistado())
    }

    // ------------------------------------------------------------------ ler

    @Test
    fun oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto() {
        abrirApp()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        assertFalse(leitor().isInReaderMode)
        click(lerPorNfc)
        assertTrue(leitor().isInReaderMode)
        press(AlertDialog.BUTTON_NEGATIVE) // Cancelar
        assertFalse(leitor().isInReaderMode)

        click(lerPorNfc)
        dialogs().last().cancel() // voltar atrás
        idle()
        assertFalse(leitor().isInReaderMode)

        click(lerPorNfc)
        controller.pause()
        idle()
        assertFalse(leitor().isInReaderMode)
        assertTrue(dialogs().none { "Ler por NFC" in dialogText(it) })
    }

    @Test
    fun aChaveLidaEntraPeloCaminhoDeSempreComOsAvisos() {
        abrirApp()
        withMyKey()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        // O outro telemóvel partilha uma chave com o nome e o email do CERT.PT.
        val falsa = Pgp.generate("CERT.PT (CNCS)", "cert@cert.pt", pass.toCharArray())
        val cartao = ChaveNfc.Partilha.de(Pgp.certificateOf(falsa))
        click(lerPorNfc)
        activity.chaveLidaPorNfc { ChaveNfc.resposta(it, cartao) }
        waitIdle()
        assertFalse(leitor().isInReaderMode)
        val c = activity.snap.contacts.single { it.info.fingerprint == Pgp.fingerprint(falsa) }
        assertFalse("entra por verificar", c.verified)
        val aviso = dialogText()
        assertTrue(aviso, "NÃO é a chave do CERT.PT" in aviso)
        press(AlertDialog.BUTTON_POSITIVE)
        val verificar = dialogText()
        assertTrue(verificar, "Verificar destinatário" in verificar && Pgp.prettyFingerprint(Pgp.fingerprint(falsa)).replace("  ", "\n") in verificar)
    }

    /**
     * A defesa contra um relé que troque a chave a meio do caminho: a chave lida fica por verificar, e
     * a app só deixa encriptar para contactos verificados (EncryptScreen). Até à 1.11 não havia teste
     * que o provasse.
     */
    @Test
    fun umaChaveLidaPorNfcSoServeParaEncriptarDepoisDeVerificada() {
        abrirApp()
        withMyKey()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass.toCharArray())
        val cartao = ChaveNfc.Partilha.de(Pgp.certificateOf(ana))
        click(lerPorNfc)
        activity.chaveLidaPorNfc { ChaveNfc.resposta(it, cartao) }
        waitIdle()
        assertTrue(dialogText(), "Verificar destinatário" in dialogText())
        press(AlertDialog.BUTTON_NEGATIVE) // Agora não
        val destinatarios = { screen().filterIsInstance<CheckBox>().map { it.text.toString() } }
        click("☰")
        click("✉  Escrever (encriptar)")
        assertTrue("controlo: a lista de destinatários está no ecrã (${destinatarios()})", destinatarios().any { it.startsWith("Eu:") })
        assertTrue(destinatarios().toString(), destinatarios().none { it.startsWith("Ana") })
        // Controlo: depois de verificada, aparece.
        activity.change("…", { activity.vault.setVerified(Pgp.fingerprint(ana), true) })
        waitIdle()
        click("☰")
        click("✉  Escrever (encriptar)")
        assertTrue(destinatarios().toString(), destinatarios().any { it.startsWith("Ana") })
    }

    @Test
    fun umaChaveQueChegaDepoisDeCancelarNaoEntra() {
        abrirApp()
        withMyKey()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        val ana = Pgp.generate("Ana", "ana@exemplo.pt", pass.toCharArray())
        val cartao = ChaveNfc.Partilha.de(Pgp.certificateOf(ana))
        click(lerPorNfc)
        press(AlertDialog.BUTTON_NEGATIVE) // Cancelar; a leitura que já ia a meio acaba depois
        activity.chaveLidaPorNfc { ChaveNfc.resposta(it, cartao) }
        waitIdle()
        assertTrue(activity.snap.contacts.none { it.info.fingerprint == Pgp.fingerprint(ana) })
        assertTrue(dialogs().none { "Verificar destinatário" in dialogText(it) })
        // Controlo: com o ecrã de leitura aberto, a mesma chave entra.
        click(lerPorNfc)
        activity.chaveLidaPorNfc { ChaveNfc.resposta(it, cartao) }
        waitIdle()
        assertTrue(activity.snap.contacts.any { it.info.fingerprint == Pgp.fingerprint(ana) })
    }

    @Test
    fun oLeitorExplicaOQueCorreuMal() {
        abrirApp()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        // O outro telemóvel não está a partilhar.
        click(lerPorNfc)
        activity.chaveLidaPorNfc { ChaveNfc.resposta(it, null) }
        waitIdle()
        assertTrue(dialogText(), "não está a partilhar" in dialogText())
        assertFalse(leitor().isInReaderMode)
        press(AlertDialog.BUTTON_POSITIVE)
        // Uma etiqueta que não é um telemóvel (sem IsoDep).
        click(lerPorNfc)
        leitor().dispatchTagDiscovered(ShadowNfcAdapter.createMockTag())
        waitIdle()
        assertTrue(dialogText(), "Isto não é um telemóvel" in dialogText())
        assertFalse(leitor().isInReaderMode)
        press(AlertDialog.BUTTON_POSITIVE)
        // Um telemóvel que se afasta a meio: a ligação cai.
        click(lerPorNfc)
        leitor().dispatchTagDiscovered(etiquetaIsoDep())
        waitIdle()
        assertTrue(dialogText(), "perdeu-se" in dialogText())
        assertFalse(leitor().isInReaderMode)
    }

    // ------------------------------------------------------------------ sem NFC

    @Test
    fun semNfcOsBotoesNaoAparecem() {
        abrirApp(nfc = false, hce = false)
        withMyKey()
        activity.show(MainActivity.TAB_KEYS)
        idle()
        assertTrue("controlo", "Mostrar QR" in textOnScreen())
        assertFalse("Partilhar por NFC" in textOnScreen())
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        assertTrue("controlo", "Ler QR do telemóvel do contacto" in textOnScreen())
        assertFalse("Ler por NFC" in textOnScreen())
    }

    @Test
    fun comNfcMasSemFazerDeCartaoSoLe() {
        abrirApp(nfc = true, hce = false)
        withMyKey()
        activity.show(MainActivity.TAB_KEYS)
        idle()
        assertTrue("controlo", "Mostrar QR" in textOnScreen())
        assertFalse("Partilhar por NFC" in textOnScreen())
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        assertTrue(lerPorNfc in textOnScreen())
    }

    @Test
    fun comONfcDesligadoDizComoLigar() {
        abrirApp(ligado = false)
        withMyKey()
        activity.show(MainActivity.TAB_KEYS)
        idle()
        click("Partilhar por NFC")
        assertTrue(dialogText(), "O NFC está desligado" in dialogText())
        assertFalse(servicoRegistado())
        press(AlertDialog.BUTTON_POSITIVE) // Abrir as definições
        assertEquals(Settings.ACTION_NFC_SETTINGS, shadowOf(activity).nextStartedActivity?.action)
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        click(lerPorNfc)
        assertTrue(dialogText(), "O NFC está desligado" in dialogText())
        assertFalse(leitor().isInReaderMode)
    }

    // ------------------------------------------------------------------ manifesto

    @Test
    fun oServicoEstaDeclaradoComoDeve() {
        val info = app.packageManager.getServiceInfo(servicoNfc, PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.GET_META_DATA)
        assertEquals("só o sistema se liga a ele", "android.permission.BIND_NFC_SERVICE", info.permission)
        assertTrue(info.exported)
        assertFalse("vem desligado", info.enabled)
        val xml = app.resources.getXml(info.metaData.getInt("android.nfc.cardemulation.host_apdu_service"))
        val ns = "http://schemas.android.com/apk/res/android"
        val aids = mutableListOf<String>()
        val categorias = mutableListOf<String>()
        var desbloqueado = false
        var ecraLigado = false
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != XmlPullParser.START_TAG) continue
            when (xml.name) {
                "host-apdu-service" -> {
                    desbloqueado = xml.getAttributeBooleanValue(ns, "requireDeviceUnlock", false)
                    ecraLigado = xml.getAttributeBooleanValue(ns, "requireDeviceScreenOn", false)
                }
                "aid-group" -> categorias += xml.getAttributeValue(ns, "category")
                "aid-filter" -> aids += xml.getAttributeValue(ns, "name")
            }
        }
        assertTrue("só com o telemóvel desbloqueado", desbloqueado)
        assertTrue("só com o ecrã ligado", ecraLigado)
        assertEquals(listOf("other"), categorias)
        assertEquals("o AID do manifesto é o do protocolo", listOf(ChaveNfc.AID_HEX), aids)
    }
}
