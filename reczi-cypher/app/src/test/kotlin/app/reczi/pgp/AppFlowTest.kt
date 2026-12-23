package app.reczi.pgp

import android.app.AlertDialog
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import app.reczi.pgp.core.Backup
import app.reczi.pgp.core.BackupContents
import app.reczi.pgp.core.CodeWords
import app.reczi.pgp.core.Disguise
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
 * Percursos principais da app, como um utilizador: criar a chave, encriptar para si próprio,
 * ler, assinar e verificar, e navegar pelo menu lateral. Corre no computador (Robolectric).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppFlowTest {
    private lateinit var controller: ActivityController<MainActivity>
    private val activity get() = controller.get()
    private val pass = "cavalo bateria agrafo correto"

    @Before
    fun setUp() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val app = RuntimeEnvironment.getApplication()
        // Declarada no manifesto; o Robolectric não a concede sozinho.
        shadowOf(app).grantPermissions("android.permission.HIDE_OVERLAY_WINDOWS")
        Vaults.useForTests(app, key)
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitIdle()
    }

    // ------------------------------------------------------------------ ajudas

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /** Espera que o trabalho em segundo plano acabe (o diálogo de progresso fecha-se). */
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

    private fun field(hint: String): EditText =
        screen().filterIsInstance<EditText>().first { it.hint?.toString() == hint }

    private fun textOnScreen(): String = screen().filterIsInstance<TextView>().joinToString("\n") { it.text.toString() }

    /** Fecha os avisos abertos (boas-vindas, chave criada...) carregando em OK. */
    private fun dismissAlerts() {
        repeat(5) {
            val d = dialogs().lastOrNull() ?: return
            (d.getButton(AlertDialog.BUTTON_POSITIVE) ?: return).performClick()
            idle()
        }
    }

    /** Escreve a palavra-passe no diálogo aberto e carrega em OK. */
    private fun typePassphrase(p: String = pass) {
        waitIdle() // a app pode estar a ver para que chave é a mensagem
        val d = dialogs().last()
        val f = all(d.window!!.decorView).filterIsInstance<EditText>().first()
        f.setText(p)
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        waitIdle()
    }

    private fun menu(item: String) {
        click("☰")
        click(item)
    }

    private fun dialogTexts(d: AlertDialog): List<String> = all(d.window!!.decorView).filterIsInstance<TextView>().map { it.text.toString() }

    private fun clickInDialog(text: String) {
        val b = all(dialogs().last().window!!.decorView).filterIsInstance<Button>().firstOrNull { it.text.toString() == text }
        assertNotNull("Não encontrei \"$text\" no diálogo", b)
        assertTrue(b!!.performClick())
        idle()
    }

    /** O Rui, verificado, nos contactos. Devolve a impressão digital dele. */
    private fun addRui(): String {
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass.toCharArray())
        val ruiFpr = Pgp.fingerprint(rui)
        activity.change("…", { activity.vault.importContacts(listOf(Pgp.certificateOf(rui))); activity.vault.setVerified(ruiFpr, true) })
        waitIdle()
        return ruiFpr
    }

    private fun createKey() {
        dismissAlerts()
        field("Nome").setText("Ana")
        field("Email").setText("ana@exemplo.pt")
        field("Palavra-passe (mín. 12 caracteres)").setText(pass)
        field("Repete a palavra-passe").setText(pass)
        click("Criar chave")
        waitIdle()
        assertTrue(dialogs().any { d -> all(d.window!!.decorView).filterIsInstance<TextView>().any { it.text.toString() == "Chave criada" } })
        dismissAlerts()
    }

    // ------------------------------------------------------------------ testes

    @Test
    fun withoutKeyWriteExplainsWhereToGo() {
        dismissAlerts()
        menu("✉  Escrever (encriptar)")
        assertTrue(textOnScreen().contains("Ainda não tens a tua chave nesta app"))
        click("Ir para Chaves")
        assertTrue(textOnScreen().contains("Criar uma chave nova"))
    }

    @Test
    fun createKeyEncryptToSelfAndRead() {
        createKey()
        menu("✉  Escrever (encriptar)")
        val me = screen().filterIsInstance<CheckBox>().first { it.text.startsWith("Eu: Ana") }
        me.performClick()
        assertTrue(me.isChecked)
        field("Mensagem").setText("olá, isto é um teste")
        click("Encriptar")
        typePassphrase() // assinar
        val out = screen().filterIsInstance<EditText>().map { it.text.toString() }.first { it.contains("BEGIN PGP MESSAGE") }
        assertTrue(!out.contains("Version:"))

        menu("📥  Ler (desencriptar)")
        field("Cola aqui a mensagem (normal ou disfarçada)").setText(out)
        click("Desencriptar")
        typePassphrase()
        val shown = textOnScreen()
        assertTrue(shown, shown.contains("olá, isto é um teste"))
        assertTrue(shown, shown.contains("VERIFICADA"))
    }

    @Test
    fun disguisedAsPoemAndReadBack() {
        createKey()
        menu("✉  Escrever (encriptar)")
        screen().filterIsInstance<CheckBox>().first { it.text.startsWith("Eu: Ana") }.performClick()
        val label = "Disfarçado: poema"
        val spinner = screen().filterIsInstance<android.widget.Spinner>().first { s -> (0 until s.adapter.count).any { s.adapter.getItem(it).toString() == label } }
        spinner.setSelection((0 until spinner.adapter.count).first { spinner.adapter.getItem(it).toString() == label })
        idle()
        assertTrue(textOnScreen().contains("rima e métrica"))
        field("Mensagem").setText("encontro às 8")
        click("Encriptar")
        typePassphrase() // assinar
        val out = screen().filterIsInstance<EditText>().map { it.text.toString() }.first { it.lines().size > 20 }
        assertTrue(!out.contains("PGP"))
        val shown = textOnScreen()
        assertTrue(shown, shown.contains(Regex("Tamanho: \\d+ versos, cerca de \\d+ palavras")))

        menu("📥  Ler (desencriptar)")
        field("Cola aqui a mensagem (normal ou disfarçada)").setText(out)
        click("Desencriptar")
        typePassphrase()
        assertTrue(textOnScreen().contains("encontro às 8"))
    }

    /** Os formatos que deixaram de se escrever na 1.7 continuam a abrir (quem recebe não escolhe nada). */
    @Test
    fun retiredFormatsStillOpen() {
        createKey()
        val anaFpr = activity.vault.myKeys().map { Pgp.fingerprint(it) }.single()
        val retired = listOf(
            Disguise.Style.Words, Disguise.Style.Chronicle, Disguise.Style.Trip, Disguise.Style.Football,
            Disguise.Style.Lyrics, Disguise.Style.Lyrics2, Disguise.Style.Chat,
        )
        for (style in retired) {
            val armored = activity.vault.encrypt("ainda abre em $style", listOf(anaFpr), anaFpr, sign = false, passphrase = null, hideRecipients = true)
            menu("📥  Ler (desencriptar)")
            field("Cola aqui a mensagem (normal ou disfarçada)").setText(activity.vault.disguise(armored, style))
            click("Desencriptar")
            typePassphrase()
            assertTrue(style.name, textOnScreen().contains("ainda abre em $style"))
        }
    }

    /**
     * Responder (1.7): fica escolhido quem escreveu, com o formato usado da última vez com ele (a
     * conversa deixou de se escrever: passa a poema) e o código secreto ligado. Até à 1.6,
     * responder a uma conversa obrigava a responder em conversa.
     */
    @Test
    fun replyToAChatUsesThePoemAndTheCode() {
        createKey()
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass.toCharArray())
        val ruiFpr = Pgp.fingerprint(rui)
        val ana = activity.vault.myKeys().single()
        activity.change("…", {
            activity.vault.importContacts(listOf(Pgp.certificateOf(rui)))
            activity.vault.setVerified(ruiFpr, true)
            activity.vault.setCode(ruiFpr, "o gato comeu a sardinha".toCharArray())
            activity.vault.setPrefs(mapOf("fmt-$ruiFpr" to "9")) // conversa, escolhida na 1.6
        })
        waitIdle()
        // O Rui escreve em conversa, com a assinatura dele.
        val fromRui = Pgp.encrypt("vens jantar?", listOf(Pgp.certificateOf(ana)), rui, pass.toCharArray(), hideRecipients = true)
        val chat = Disguise.hide(Pgp.dearmor(fromRui), Disguise.Style.Chat)
        assertTrue(Disguise.lastAct(chat) != null)

        menu("📥  Ler (desencriptar)")
        field("Cola aqui a mensagem (normal ou disfarçada)").setText(chat)
        click("Desencriptar")
        typePassphrase()
        assertTrue(textOnScreen().contains("vens jantar?"))
        screen().filterIsInstance<Button>().first { it.text.startsWith("Responder a Rui") }.performClick()
        idle()

        assertTrue(screen().filterIsInstance<CheckBox>().first { it.text.startsWith("Rui") }.isChecked)
        val spinner = screen().filterIsInstance<android.widget.Spinner>().first { s -> (0 until s.adapter.count).any { s.adapter.getItem(it).toString() == "Disfarçado: poema" } }
        assertEquals("Disfarçado: poema", spinner.selectedItem.toString())
        assertTrue(screen().filterIsInstance<CheckBox>().first { it.text.startsWith("Fechar com o código secreto de Rui") }.isChecked)
    }

    /**
     * Mensagem sem ids (como vêm os disfarces) para a segunda de duas chaves: a palavra-passe da
     * primeira abre a chave errada, a app explica e pede a da outra, em vez de dizer só "errada".
     */
    @Test
    fun hiddenRecipientWithTwoKeysAsksForTheOtherPassphrase() {
        createKey()
        val pass2 = "a segunda chave tem outra frase"
        val second = Pgp.generate("Ana pessoal", "ana@pessoal.pt", pass2.toCharArray())
        activity.vault.addMyKey(second)
        val msg = Pgp.encrypt("para a chave pessoal", listOf(Pgp.certificateOf(second)), null, null, hideRecipients = true)
        assertTrue(Pgp.recipientKeyIds(msg).all { it == 0L })

        menu("📥  Ler (desencriptar)")
        field("Cola aqui a mensagem (normal ou disfarçada)").setText(msg)
        click("Desencriptar")
        typePassphrase() // a da primeira chave
        val explained = dialogs().last()
        val words = all(explained.window!!.decorView).filterIsInstance<TextView>().joinToString("\n") { it.text.toString() }
        assertTrue(words, words.contains("escreve a palavra-passe da outra chave"))
        explained.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        typePassphrase(pass2)
        assertTrue(textOnScreen().contains("para a chave pessoal"))
    }

    /**
     * Combinar o código secreto (1.4.6): os algarismos são os do par de chaves, e a app diz quais
     * apareceriam numa app antiga, para se dar pela diferença antes de usar o código.
     */
    @Test
    fun secretCodeShowsThePairDigitsAndTheOldOnes() {
        createKey()
        val ruiFpr = addRui()
        menu("👥  Contactos")
        click("Código secreto…")
        clickInDialog("Escrever uma frase combinada")
        val d = dialogs().last()
        all(d.window!!.decorView).filterIsInstance<EditText>().forEach { it.setText("o gato comeu a sardinha") }
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        waitIdle()
        val anaFpr = activity.vault.myKeys().map { Pgp.fingerprint(it) }.single()
        val pairDigits = Disguise.checkDigits(Disguise.deriveSecret("o gato comeu a sardinha".toCharArray(), anaFpr, ruiFpr))
        val oldDigits = Disguise.checkDigits(Disguise.deriveSecret("o gato comeu a sardinha".toCharArray()))
        val shown = dialogs().last().let { all(it.window!!.decorView).filterIsInstance<TextView>().joinToString("\n") { v -> v.text.toString() } }
        assertTrue(shown, shown.contains("Confirmação: $pairDigits"))
        assertTrue(shown, shown.contains("Se lá aparecer $oldDigits, a app de Rui"))
        dismissAlerts()
        assertTrue(textOnScreen().contains("✔ Código secreto combinado (confirmação: $pairDigits)"))
    }

    /**
     * 1.7: a app sorteia a frase (7 palavras da lista), mostra-a em QR para o outro telemóvel e
     * guarda-a; os algarismos são os da frase sorteada.
     */
    @Test
    fun drawnSecretCodeIsShownAsQrAndSaved() {
        createKey()
        val ruiFpr = addRui()
        menu("👥  Contactos")
        click("Código secreto…")
        clickInDialog("Sortear uma frase (recomendado)")
        val d = dialogs().last()
        val phrase = dialogTexts(d).single { t -> t.split(' ').let { it.size == CodeWords.COUNT && it.all { w -> w in CodeWords.WORDS } } }
        d.getButton(AlertDialog.BUTTON_NEUTRAL).performClick() // Mostrar QR
        idle()
        waitIdle()
        val qr = all(d.window!!.decorView).filterIsInstance<ImageView>().single { it.visibility == View.VISIBLE }
        assertNotNull(qr.drawable)
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick() // Guardar
        idle()
        waitIdle()
        val anaFpr = activity.vault.myKeys().map { Pgp.fingerprint(it) }.single()
        val digits = Disguise.checkDigits(Disguise.deriveSecret(phrase.toCharArray(), anaFpr, ruiFpr))
        val shown = dialogTexts(dialogs().last()).joinToString("\n")
        assertTrue(shown, shown.contains("Confirmação: $digits"))
        // Ao fechar, a frase sai do ecrã.
        assertTrue(dialogTexts(d).none { it == phrase })
    }

    /** 1.7: uma frase escrita fraca dá um aviso, com a razão; pode-se usar na mesma ou sortear uma. */
    @Test
    fun weakTypedSecretCodeWarns() {
        createKey()
        val ruiFpr = addRui()
        menu("👥  Contactos")
        click("Código secreto…")
        clickInDialog("Escrever uma frase combinada")
        val d = dialogs().last()
        all(d.window!!.decorView).filterIsInstance<EditText>().forEach { it.setText("benfica1904") }
        d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        val warning = dialogs().last()
        val text = dialogTexts(warning).joinToString("\n")
        assertTrue(text, text.contains("tem um ano (1904)") && text.contains("tem o nome de um clube"))
        // "Sortear uma" abre a frase sorteada, sem guardar a fraca.
        warning.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        assertTrue(dialogTexts(dialogs().last()).any { t -> t.split(' ').size == CodeWords.COUNT && t.split(' ').all { it in CodeWords.WORDS } })
        dialogs().last().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        idle()
        assertEquals(null, activity.snap.contacts.single { it.info.fingerprint == ruiFpr }.codeCheck)

        // "Usar mesmo assim" guarda-a.
        click("Código secreto…")
        clickInDialog("Escrever uma frase combinada")
        val d2 = dialogs().last()
        all(d2.window!!.decorView).filterIsInstance<EditText>().forEach { it.setText("benfica1904") }
        d2.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        idle()
        dialogs().last().getButton(AlertDialog.BUTTON_NEUTRAL).performClick()
        idle()
        waitIdle()
        val anaFpr = activity.vault.myKeys().map { Pgp.fingerprint(it) }.single()
        val digits = Disguise.checkDigits(Disguise.deriveSecret("benfica1904".toCharArray(), anaFpr, ruiFpr))
        assertTrue(dialogTexts(dialogs().last()).joinToString("\n").contains("Confirmação: $digits"))
    }

    /**
     * 1.7: testar um backup diz se abre e o que tem, sem importar nada: um backup com a chave do
     * Rui não a deixa na app. A cópia de uma só chave testa-se com a palavra-passe da chave.
     */
    @Test
    fun testingABackupImportsNothing() {
        createKey()
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass.toCharArray())
        val backupPass = "frase comprida do backup"
        val file = Backup.seal(mapOf("sec-${Pgp.fingerprint(rui)}" to rui.encoded), backupPass.toCharArray())
        fun answer(typed: String): String {
            val d = dialogs().last()
            all(d.window!!.decorView).filterIsInstance<EditText>().forEach { it.setText(typed) }
            d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idle()
            waitIdle()
            val shown = dialogTexts(dialogs().last()).joinToString("\n")
            dialogs().last().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idle()
            return shown
        }

        activity.testBackup(file)
        val good = answer(backupPass)
        assertTrue(good, good.contains("Abre com esta palavra-passe e tem 1 chave (Rui <rui@exemplo.pt>), 0 contactos, 0 códigos secretos e 0 notas."))
        assertTrue(good, good.contains("Não foi importado nada."))
        activity.testBackup(file)
        val bad = answer("palavra-passe errada")
        assertTrue(bad, bad.contains("O backup NÃO abre") && bad.contains("Palavra-passe do backup errada"))
        val damaged = file.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 1).toByte() }
        activity.testBackup(damaged)
        assertTrue(answer(backupPass).contains("O backup NÃO abre"))
        assertEquals(listOf("Ana <ana@exemplo.pt>"), activity.vault.myKeys().map { Pgp.info(it).userId })

        // A cópia de uma só chave (o .asc do "Backup…"): abre com a palavra-passe dela.
        activity.testBackup(Pgp.armor(rui).toByteArray())
        assertTrue(answer(pass).contains("A palavra-passe abre a chave Rui <rui@exemplo.pt>."))
        activity.testBackup(Pgp.armor(rui).toByteArray())
        assertTrue(answer("não é esta a palavra-passe").contains("A cópia NÃO abre"))
        assertEquals(listOf("Ana <ana@exemplo.pt>"), activity.vault.myKeys().map { Pgp.info(it).userId })
    }

    /**
     * 1.7: ao guardar um backup completo, a app volta a abri-lo com a palavra-passe e diz o que tem.
     * Se um restauro não trouxesse a chave (aqui, a entrada da Ana no cofre tem outra chave lá
     * dentro), a gravação falha em vez de dizer que o backup ficou guardado.
     */
    @Test
    fun savingABackupRehearsesTheRestore() {
        createKey()
        fun save(name: String): Pair<String, ByteArray> {
            menu("⚙  Definições, bloqueio e backup")
            click("Guardar backup…")
            val started = shadowOf(activity).nextStartedActivityForResult
            // O que o seletor de ficheiros devolve: um content://, que a app escreve e volta a ler.
            val uri = android.net.Uri.parse("content://teste.documentos/$name")
            val file = java.io.ByteArrayOutputStream()
            shadowOf(activity.contentResolver).registerOutputStream(uri, file)
            shadowOf(activity.contentResolver).registerInputStreamSupplier(uri) { java.io.ByteArrayInputStream(file.toByteArray()) }
            shadowOf(activity).receiveResult(started.intent, android.app.Activity.RESULT_OK, android.content.Intent().setData(uri))
            idle()
            val d = dialogs().last()
            all(d.window!!.decorView).filterIsInstance<EditText>().forEach { it.setText("frase comprida do backup") }
            d.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idle()
            waitIdle()
            val shown = dialogTexts(dialogs().last()).joinToString("\n")
            dialogs().last().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
            idle()
            return shown to file.toByteArray()
        }

        val (shown, file) = save("backup.rczbak")
        // 1.10: o contacto é o CERT.PT, que entra com a primeira chave (ponto 14).
        assertTrue(shown, shown.contains("Ensaio de restauro: o ficheiro abre com a palavra-passe e tem 1 chave (Ana <ana@exemplo.pt>), " +
            "1 contacto, 0 códigos secretos e 0 notas."))
        assertEquals(BackupContents(listOf("Ana <ana@exemplo.pt>"), 1, 0, 0), Vault.inspectBackup(file, "frase comprida do backup".toCharArray()))

        val ana = activity.vault.myKeys().single()
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass.toCharArray())
        Vaults.store(RuntimeEnvironment.getApplication()).write("sec-${Pgp.fingerprint(ana)}", rui.encoded)
        activity.vault.clearCache()
        val (failed, _) = save("estragado.rczbak")
        assertTrue(failed, failed.contains("O backup não abriu no ensaio de restauro. Repete."))
        assertTrue(failed, !failed.contains("Backup completo guardado"))
    }

    @Test
    fun signAndVerifyText() {
        createKey()
        menu("✍  Assinar e verificar")
        field("Texto a assinar").setText("ola eu sou o reczi")
        click("Assinar")
        typePassphrase()
        val signed = screen().filterIsInstance<EditText>().map { it.text.toString() }.first { it.contains("BEGIN PGP SIGNED MESSAGE") }
        assertTrue(!signed.contains("Version:"))
        field("Cola aqui o texto assinado que recebeste").setText(signed)
        click("Verificar")
        waitIdle()
        assertTrue(textOnScreen().contains("✔ VERIFICADA"))
        // Texto alterado: inválida.
        field("Cola aqui o texto assinado que recebeste").setText(signed.replace("reczi", "outro"))
        click("Verificar")
        waitIdle()
        assertTrue(textOnScreen().contains("ASSINATURA INVÁLIDA"))
    }

    @Test
    fun everyMenuEntryOpensItsScreen() {
        createKey()
        val expected = listOf(
            "✉  Escrever (encriptar)" to "Escrever (encriptar)",
            "📥  Ler (desencriptar)" to "Ler (desencriptar)",
            "✍  Assinar e verificar" to "Assinar e verificar",
            "👥  Contactos" to "Contactos",
            "🔑  As minhas chaves" to "Chaves",
            "📝  Notas" to "Notas",
            "⚙  Definições, bloqueio e backup" to "Definições",
        )
        for ((item, title) in expected) {
            menu(item)
            val bar = screen().filterIsInstance<TextView>().first { it.text.toString() == title }
            assertEquals(title, bar.text.toString())
        }
    }

    @Test
    fun keyMenusOpen() {
        createKey()
        menu("🔑  As minhas chaves")
        click("Mais opções…")
        val more = dialogs().last()
        val items = (0 until more.listView.adapter.count).map { more.listView.adapter.getItem(it).toString() }
        assertTrue(items.toString(), items.containsAll(listOf("Mudar a palavra-passe", "Revogar esta chave…", "Apagar esta chave…")))
        more.dismiss()
        idle()
        click("Backup…")
        val backup = dialogs().last()
        val b = (0 until backup.listView.adapter.count).map { backup.listView.adapter.getItem(it).toString() }
        assertTrue(b.toString(), b.any { it.startsWith("Certificado de revogação") })
    }
}
