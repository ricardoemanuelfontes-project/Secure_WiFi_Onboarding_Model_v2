package app.reczi.pgp

import android.app.AlertDialog
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import app.reczi.pgp.core.CertPt
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.Vault
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.pgpainless.PGPainless
import org.pgpainless.algorithm.EncryptionPurpose
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.util.Passphrase
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import javax.crypto.KeyGenerator

/**
 * Pontos 13 a 15 (1.10) na app: o email repetido ao criar uma chave, o CERT.PT que vem com a app
 * e "A chave ainda é válida?" com atualização. A app continua sem Internet: só o navegador liga,
 * e só depois de a pessoa confirmar.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChavesDeForaAppTest {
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

    private fun menu(item: String) {
        click("☰")
        click(item)
    }

    private fun field(hint: String): EditText =
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == hint }

    private fun typePassphrase() {
        waitIdle()
        val d = dialogs().last()
        all(d.window!!.decorView).filterIsInstance<EditText>().first().setText(pass)
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        waitIdle()
    }

    /** O cartão de um contacto, achado pela impressão digital (dois contactos podem ter o mesmo nome). */
    private fun card(fpr: String): View {
        val f = screen().filterIsInstance<TextView>().firstOrNull { it.text.toString() == Pgp.prettyFingerprint(fpr) }
        assertNotNull("Não encontrei o cartão de $fpr", f)
        return f!!.parent as View
    }

    private fun cardText(fpr: String): String = all(card(fpr)).filterIsInstance<TextView>().joinToString("\n") { it.text.toString() }

    private fun clickInCard(fpr: String, text: String) {
        val b = all(card(fpr)).filterIsInstance<Button>().firstOrNull { it.text.toString() == text }
        assertNotNull("Não encontrei \"$text\" no cartão", b)
        assertTrue(b!!.performClick())
        idle()
    }

    private fun protetor() = SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.toCharArray()))

    private fun textOnScreen(): String = screen().filterIsInstance<TextView>().joinToString("\n") { it.text.toString() }

    /** Uma chave minha, posta diretamente no cofre (com ela entra o CERT.PT). */
    private fun withMyKey() {
        activity.change("…", { activity.vault.addMyKey(Pgp.generate("Eu", "eu@exemplo.pt", pass.toCharArray())) })
        waitIdle()
    }

    /** Um contacto já verificado, posto diretamente no cofre. */
    private fun addVerified(name: String, email: String) =
        Pgp.generate(name, email, pass.toCharArray()).also { k ->
            activity.change("…", { activity.vault.importContacts(listOf(Pgp.certificateOf(k))); activity.vault.setVerified(Pgp.fingerprint(k), true) })
            waitIdle()
        }

    private fun fillNewKey(name: String, email: String) {
        field("Nome").setText(name)
        field("Email").setText(email)
        field("Palavra-passe (mín. 12 caracteres)").setText(pass)
        field("Repete a palavra-passe").setText(pass)
    }

    /** Escolhe um ficheiro no seletor que a app acabou de abrir. */
    private fun pickFile(name: String, bytes: ByteArray) {
        val started = shadowOf(activity).nextStartedActivityForResult
        assertNotNull("A app não abriu o seletor de ficheiros", started)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, started.intent.action)
        val uri = android.net.Uri.parse("content://teste.documentos/$name")
        shadowOf(activity.contentResolver).registerInputStreamSupplier(uri) { java.io.ByteArrayInputStream(bytes) }
        shadowOf(activity).receiveResult(started.intent, android.app.Activity.RESULT_OK, Intent().setData(uri))
        idle()
        waitIdle()
    }

    /** Fecha a app e abre-a de novo, com o mesmo cofre e as mesmas preferências. */
    private fun reopen() {
        controller.pause().stop().destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitIdle()
    }

    private fun clearStartedActivities() {
        while (shadowOf(activity).nextStartedActivity != null) Unit
    }

    private fun selectFormat(label: String) {
        val spinner = screen().filterIsInstance<android.widget.Spinner>().first { s -> (0 until s.adapter.count).any { s.adapter.getItem(it).toString() == label } }
        spinner.setSelection((0 until spinner.adapter.count).first { spinner.adapter.getItem(it).toString() == label })
        idle()
    }

    private fun recipient(startsWith: String): CheckBox = screen().filterIsInstance<CheckBox>().first { it.text.startsWith(startsWith) }

    /** A Ana revoga só a subchave de encriptação e volta a mandar a chave: a principal continua válida. */
    private fun anaWithoutEncryption(): String {
        val ana = addVerified("Ana", "ana@exemplo.pt")
        val sub = PGPainless.inspectKeyRing(ana).getEncryptionSubkeys(EncryptionPurpose.ANY).single().keyID
        val semEncriptar = PGPainless.modifyKeyRing(ana).revokeSubKey(sub, protetor()).done()
        activity.change("…", { activity.vault.importContacts(listOf(Pgp.certificateOf(semEncriptar))) })
        waitIdle()
        dismissAlerts()
        return Pgp.fingerprint(ana)
    }

    // ------------------------------------------------------------------ ponto 15: a validade

    /**
     * O defeito: o cartão dizia "Válida até…" (a data da chave principal) para uma chave cuja
     * subchave de encriptação o dono revogou. A app já não encriptava para ela (e escondia o botão
     * Conversa), mas o cartão não dizia porquê.
     */
    @Test
    fun umaChaveQueJaNaoEncriptaNaoApareceComoValida() {
        val fpr = anaWithoutEncryption()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        val t = cardText(fpr)
        assertFalse("Dizia \"Válida até\" para uma chave que já não serve para encriptar:\n$t", "Válida até" in t)
        assertTrue(t, "Já não serve para encriptar" in t)
    }

    /** Em Escrever, o mesmo contacto aparece desligado com a razão certa (dizia "expirada"). */
    @Test
    fun naEscritaODestinatarioDizPorQueNaoServe() {
        anaWithoutEncryption()
        menu("✉  Escrever (encriptar)")
        val cb = recipient("Ana <ana@exemplo.pt>")
        assertEquals("Ana <ana@exemplo.pt> (já não serve para encriptar)", cb.text.toString())
        assertFalse(cb.isEnabled)
    }

    // ------------------------------------------------------------------ ponto 14: o CERT.PT

    @Test
    fun oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado() {
        // Sem chave tua, o cofre fica como está (o PIN de pânico conta com isso).
        assertTrue(activity.snap.contacts.isEmpty())
        assertNull(activity.vault.prefs()[Vault.PREF_CERTPT])
        dismissAlerts()
        fillNewKey("Ana", "ana@exemplo.pt")
        click("Criar chave")
        dismissAlerts()
        val c = activity.snap.contacts.singleOrNull { it.info.fingerprint == CertPt.FINGERPRINT }
        assertNotNull("O CERT.PT não entrou com a primeira chave", c)
        assertFalse("O CERT.PT não pode entrar já verificado", c!!.verified)
        assertEquals("CERT.PT (CNCS) <cert@cert.pt>", c.info.userId)
        val version = activity.vault.prefs()[Vault.PREF_CERTPT]
        assertNotNull(version)
        // A marca fica no cofre: nas preferências do Android não fica nada do CERT.PT.
        assertTrue(activity.prefs.all.toString(), activity.prefs.all.keys.none { "cert" in it.lowercase() })
        // "Troca chaves com alguém" continua por fazer: o CERT.PT não conta como uma pessoa.
        assertTrue(textOnScreen(), "3. Troca chaves com alguém" in textOnScreen())
        // A pessoa apaga-o. Numa versão nova da app (outra versão guardada), não volta.
        activity.change("…", { activity.vault.deleteContact(CertPt.FINGERPRINT) })
        waitIdle()
        activity.vault.setPrefs(mapOf(Vault.PREF_CERTPT to "antiga"))
        reopen()
        assertTrue("O CERT.PT voltou depois de apagado", activity.snap.contacts.none { it.info.fingerprint == CertPt.FINGERPRINT })
        assertEquals(version, activity.vault.prefs()[Vault.PREF_CERTPT])
        // Controlo: sem a marca, entra.
        activity.vault.setPrefs(mapOf(Vault.PREF_CERTPT to null))
        reopen()
        assertTrue(activity.snap.contacts.any { it.info.fingerprint == CertPt.FINGERPRINT })
    }

    @Test
    fun aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho() {
        dismissAlerts()
        withMyKey()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        assertTrue(cardText(CertPt.FINGERPRINT), "Vem com a app" in cardText(CertPt.FINGERPRINT))
        // Alguém envia uma chave com o nome e o email do CERT.PT.
        val fake = Pgp.generate("CERT.PT (CNCS)", "cert@cert.pt", pass.toCharArray())
        activity.contacts.importPublic(Pgp.armor(Pgp.certificateOf(fake)).toByteArray())
        waitIdle()
        val warning = dialogText()
        assertTrue(warning, "NÃO é a chave do CERT.PT" in warning)
        press(AlertDialog.BUTTON_POSITIVE) // OK: segue para o ecrã de verificar
        val verify = dialogText()
        assertTrue(verify, "Verificar destinatário" in verify && "NÃO é a chave do CERT.PT" in verify)
        press(AlertDialog.BUTTON_NEGATIVE) // Agora não
        val t = cardText(Pgp.fingerprint(fake))
        assertTrue(t, "ATENÇÃO: diz ser do CERT.PT" in t)
        assertFalse(t, "Vem com a app" in t)
        assertFalse(t, "Ver no Trusted Introducer…" in t)
    }

    @Test
    fun oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe() {
        dismissAlerts()
        withMyKey()
        activity.change("…", { activity.vault.setVerified(CertPt.FINGERPRINT, true) })
        waitIdle()
        menu("✉  Escrever (encriptar)")
        recipient("CERT.PT (CNCS)").performClick()
        selectFormat("Disfarçado: poema")
        field("Mensagem").setText("um incidente")
        click("Encriptar")
        assertTrue(dialogText(), "O CERT.PT lê PGP normal" in dialogText())
        dismissAlerts()
        selectFormat("PGP normal")
        click("Encriptar")
        typePassphrase()
        clearStartedActivities()
        click("Enviar por email…")
        val send = shadowOf(activity).nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertArrayEquals(arrayOf(CertPt.EMAIL), send.getStringArrayExtra(Intent.EXTRA_EMAIL))
        assertTrue("BEGIN PGP MESSAGE" in send.getStringExtra(Intent.EXTRA_TEXT)!!)
        // Controlo: só para mim, o email vai sem destinatário escrito.
        recipient("CERT.PT (CNCS)").performClick()
        recipient("Eu: Eu").performClick()
        click("Encriptar")
        typePassphrase()
        clearStartedActivities()
        click("Enviar por email…")
        val mine = shadowOf(activity).nextStartedActivity.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertNull(mine.getStringArrayExtra(Intent.EXTRA_EMAIL))
    }

    // ------------------------------------------------------------------ ponto 13: o email repetido

    @Test
    fun criarComUmEmailQueJaEstaNumaChaveAvisaPrimeiro() {
        dismissAlerts()
        fillNewKey("Ana", "ana@exemplo.pt")
        click("Criar chave")
        assertTrue(dialogText(), "Chave criada" in dialogText())
        dismissAlerts()
        assertEquals(1, activity.snap.myKeys.size)
        // O mesmo email, com maiúsculas e espaços: avisa e, se cancelar, não cria.
        fillNewKey("Ana", "  ANA@Exemplo.pt ")
        click("Criar chave")
        val t = dialogText()
        assertTrue(t, "Este email já está numa chave" in t && "Chave tua: Ana <ana@exemplo.pt>" in t)
        press(AlertDialog.BUTTON_NEGATIVE)
        assertEquals(1, activity.snap.myKeys.size)
        // "Criar na mesma" cria.
        click("Criar chave")
        press(AlertDialog.BUTTON_POSITIVE)
        assertTrue(dialogText(), "Chave criada" in dialogText())
        dismissAlerts()
        assertEquals(2, activity.snap.myKeys.size)
        // O email de um contacto (o CERT.PT, que vem com a app): também avisa.
        fillNewKey("Alguém", "cert@cert.pt")
        click("Criar chave")
        val c = dialogText()
        assertTrue(c, "Contacto: CERT.PT (CNCS) <cert@cert.pt>" in c && "faz-te passar por ela" in c)
        press(AlertDialog.BUTTON_NEGATIVE)
        assertEquals(2, activity.snap.myKeys.size)
    }

    @Test
    fun aPesquisaSoAbreONavegadorDepoisDeConfirmar() {
        dismissAlerts()
        clearStartedActivities()
        field("Email").setText("ana+teste@exemplo.pt")
        click("Procurar este email no keys.openpgp.org…")
        assertNull("Abriu o navegador antes de confirmar", shadowOf(activity).nextStartedActivity)
        assertTrue(dialogText(), "fica a saber" in dialogText())
        press(AlertDialog.BUTTON_NEGATIVE) // Cancelar: nada
        assertNull(shadowOf(activity).nextStartedActivity)
        click("Procurar este email no keys.openpgp.org…")
        press(AlertDialog.BUTTON_POSITIVE) // Abrir
        val i = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("https://keys.openpgp.org/search?q=ana%2Bteste%40exemplo.pt", i.dataString)
        assertTrue(i.hasCategory(Intent.CATEGORY_BROWSABLE))
        // Sem email válido: só um aviso.
        field("Email").setText("isto não é um email")
        click("Procurar este email no keys.openpgp.org…")
        assertTrue(dialogText(), "Escreve primeiro um email válido." in dialogText())
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    // ------------------------------------------------------------------ ponto 15: a atualização

    @Test
    fun aAtualizacaoPeloEcraSoAceitaAMesmaChave() {
        dismissAlerts()
        val rui = addVerified("Rui", "rui@exemplo.pt")
        val fpr = Pgp.fingerprint(rui)
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        // Outra chave com o mesmo nome e email: recusada, e não entra nos contactos.
        val other = Pgp.generate("Rui", "rui@exemplo.pt", pass.toCharArray())
        clickInCard(fpr, "Ainda é válida?")
        assertTrue(dialogText(), "A chave ainda é válida?" in dialogText())
        press(AlertDialog.BUTTON_POSITIVE) // Importar a atualização…
        pickFile("outra.asc", Pgp.armor(Pgp.certificateOf(other)).toByteArray())
        assertTrue(dialogText(), "impressão digital" in dialogText())
        dismissAlerts()
        assertNull(activity.snap.contacts.firstOrNull { it.info.fingerprint == Pgp.fingerprint(other) })
        // A mesma chave, prolongada: aceite, e o contacto continua verificado.
        val before = activity.snap.contacts.single { it.info.fingerprint == fpr }.info.expires!!
        val longer = Pgp.extendExpiry(rui, pass.toCharArray(), years = 3)
        clickInCard(fpr, "Ainda é válida?")
        press(AlertDialog.BUTTON_POSITIVE)
        pickFile("rui.asc", Pgp.armor(Pgp.certificateOf(longer)).toByteArray())
        assertTrue(dialogText(), "Chave atualizada" in dialogText())
        dismissAlerts()
        val after = activity.snap.contacts.single { it.info.fingerprint == fpr }
        assertTrue(after.info.expires!!.after(before))
        assertTrue(after.verified)
        // O mesmo ficheiro outra vez: nada muda.
        clickInCard(fpr, "Ainda é válida?")
        press(AlertDialog.BUTTON_POSITIVE)
        pickFile("rui2.asc", Pgp.armor(Pgp.certificateOf(longer)).toByteArray())
        assertTrue(dialogText(), "Nada mudou" in dialogText())
    }

    @Test
    fun procurarAChaveSoDepoisDeConfirmar() {
        dismissAlerts()
        withMyKey()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        clearStartedActivities()
        clickInCard(CertPt.FINGERPRINT, "Ainda é válida?")
        press(AlertDialog.BUTTON_NEUTRAL) // Procurar…
        assertNull("Abriu o navegador antes de confirmar", shadowOf(activity).nextStartedActivity)
        press(AlertDialog.BUTTON_POSITIVE) // Abrir
        val i = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, i.action)
        assertEquals("https://keys.openpgp.org/vks/v1/by-fingerprint/${CertPt.FINGERPRINT}", i.dataString)
        // A página do Trusted Introducer, para confirmar a impressão digital: também só depois de confirmar.
        clickInCard(CertPt.FINGERPRINT, "Ver no Trusted Introducer…")
        assertNull("Abriu o navegador antes de confirmar", shadowOf(activity).nextStartedActivity)
        press(AlertDialog.BUTTON_POSITIVE) // Abrir
        assertEquals(CertPt.PAGINA_TI, shadowOf(activity).nextStartedActivity.dataString)
    }

    @Test
    fun importarUmaChaveComOEmailDeOutroContactoAvisa() {
        dismissAlerts()
        activity.show(MainActivity.TAB_CONTACTS)
        idle()
        // Controlo: uma chave nova sem email repetido segue logo para verificar.
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass.toCharArray())
        activity.contacts.importPublic(Pgp.armor(Pgp.certificateOf(rui)).toByteArray())
        waitIdle()
        assertTrue(dialogText(), "Verificar destinatário" in dialogText() && "Atenção" !in dialogText())
        press(AlertDialog.BUTTON_NEGATIVE)
        // Outra chave com o email do Rui.
        val other = Pgp.generate("Rui Novo", "rui@exemplo.pt", pass.toCharArray())
        activity.contacts.importPublic(Pgp.armor(Pgp.certificateOf(other)).toByteArray())
        waitIdle()
        val t = dialogText()
        assertTrue(t, "Atenção" in t && "já está noutro contacto, Rui <rui@exemplo.pt>" in t)
    }
}
