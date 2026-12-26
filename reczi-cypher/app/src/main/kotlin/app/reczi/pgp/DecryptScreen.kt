package app.reczi.pgp

import android.net.Uri
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import app.reczi.pgp.core.ChatMessage
import app.reczi.pgp.core.DecryptResult
import app.reczi.pgp.core.OtherKeyError
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.SignatureStatus
import app.reczi.pgp.MainActivity.Companion.KIND_FILE_DEC
import app.reczi.pgp.MainActivity.Companion.KIND_MESSAGE

internal class DecryptScreen(a: MainActivity) : Screen(a, "Desencriptar") {
    /** As tuas chaves para as quais o ficheiro a desencriptar foi feito. */
    var fileKeys: List<String>? = null
    private val input = textArea("Cola aqui a mensagem (normal ou disfarçada)", 5, mono = true)
    private val fileLabel = label("").apply { visibility = View.GONE }
    private var fileMessage: String? = null
    private val status = TextView(a).apply { setPadding(0, dp(8), 0, dp(8)) }
    /** 1.15 (ponto 19): porque é que a mensagem que estava aberta já não está no ecrã. */
    private val aviso = label("").apply { visibility = View.GONE }
    /** 1.15: até quando se mostra a mensagem aberta (o prazo de quem a escreveu), ou null. */
    var ate: Long? = null
        private set
    override val aberto get() = output.text.isNotEmpty()
    // Não selecionável: copiar só pelo botão, que marca o texto como sensível e o limpa depois.
    private val output = TextView(a).apply { setTextIsSelectable(false); textSize = 16f }
    private var replyFpr: String? = null
    /** Se veio num poema da 1.8: o desafio dele, para a resposta em poema lhe responder em desgarrada; numa conversa da 1.12, o tema. */
    private var replyAnswering: String? = null
    /** Veio na conversa privada (1.8): a resposta segue nela. */
    private var replyChat = false
    private val reply = button("Responder") {
        replyFpr?.let { fpr -> a.enc.replyTo(fpr, replyAnswering, replyChat); a.messages.open(write = true) }
    }.apply { visibility = View.GONE }
    private val outBox = column(0)
    private val col = column()
    override val view: View = scroll(col)
    override val help get() =
        "Cola aqui o que recebeste (ou partilha-o da outra app para o Reczi cypher) e carrega em Desencriptar. " +
            "A app pede a palavra-passe da tua chave e mostra a mensagem.\n\n" +
            "Por cima da mensagem aparece quem a assinou:\n" +
            "• ✔ VERIFICADA: veio de um contacto que verificaste.\n" +
            "• NÃO VERIFICADA / REMETENTE DESCONHECIDO: não há certeza de quem a enviou.\n" +
            "• ASSINATURA INVÁLIDA: foi alterada ou é falsa. Não confies.\n\n" +
            "🔐 CONVERSA PRIVADA: veio na conversa sem PGP, com chave nova em cada mensagem. Abre só uma vez " +
            "(a chave dela é apagada ao abrir): se a quiseres guardar, guarda-a numa nota. Na conversa da 1.9, o começo e a primeira " +
            "resposta pedem a palavra-passe da tua chave, e só o contacto (com a chave dele e o vosso código) a podia escrever; " +
            "na da 1.8, basta o código, e só quem o tem a podia escrever.\n\n" +
            "⌛ PRAZO (1.15): na conversa privada, quem escreve pode marcar até quando a mensagem se mostra. Passado o prazo, sai do " +
            "ecrã e já não abre.\n\n" +
            "Copiar apaga o texto da área de transferência ao fim de ~45 s. A mensagem sai do ecrã ao fim de um tempo sem lhe tocares " +
            "(5 minutos, ou o que escolheres em ☰ > Definições).\n\n" +
            "Ficheiros: \"Ver aqui\" mostra uma fotografia, um texto ou um PDF só dentro da app, sem guardar nada; \"Guardar fora da app\" " +
            "deixa-o em claro no sítio que escolheres.\n\n" +
            "Responder: abre Escrever já com essa pessoa. Se recebeste um poema, a resposta em poema começa em desgarrada " +
            "(aceita o desafio e rima com o último verso); se recebeste uma conversa, a resposta sai em conversa e continua o " +
            "assunto (e, se a recebida acabava numa pergunta, começa por lhe responder); se veio na conversa privada, a resposta segue nela.\n\n" +
            "Se disser que não reconhece a mensagem, pode ter vindo com código secreto: confirma os algarismos com o remetente, em Contactos."

    init {
        col.addView(heading("Mensagem encriptada"))
        col.addView(input)
        col.addView(fileLabel)
        col.addView(buttonRow(
            button("Colar") { setMessage(a.pasteText()) },
            button("De ficheiro…") { a.openFile(KIND_MESSAGE) },
            primaryButton("Desencriptar") { decrypt() },
        ))
        col.addView(label("Um texto só assinado (sem encriptar) também se verifica aqui."))
        col.addView(button("Desencriptar um ficheiro ou fotografia…") { a.openFile(KIND_FILE_DEC) })
        outBox.addView(heading("Mensagem original"))
        outBox.addView(status)
        outBox.addView(output)
        outBox.addView(buttonRow(
            button("Copiar (limpa após ~45 s)") { a.copy(output.text.toString(), sensitive = true) },
            button("Limpar") { clearSensitive() },
        ))
        outBox.addView(reply)
        outBox.visibility = View.GONE
        col.addView(aviso)
        col.addView(outBox)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, n: Int, m: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, n: Int, m: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!s.isNullOrEmpty()) { fileMessage = null; fileLabel.visibility = View.GONE }
            }
        })
    }

    override fun refresh() {}

    fun setMessage(text: String) {
        fileMessage = null
        fileLabel.visibility = View.GONE
        input.setText(text)
    }

    /** Mensagem de um ficheiro (armorada ou binária .gpg/.pgp); fica fora do campo de texto. */
    fun loadFile(bytes: ByteArray) {
        a.work("A ler a mensagem…", { Pgp.ensureArmored(bytes) }) { armored ->
            input.setText("")
            fileMessage = armored
            fileLabel.text = "Mensagem carregada do ficheiro (${bytes.size / 1024 + 1} KB)."
            fileLabel.visibility = View.VISIBLE
        }
    }

    override fun esquecer(porque: String) {
        clearSensitive()
        aviso.text = porque
        aviso.visibility = View.VISIBLE
    }

    override fun clearSensitive() {
        ate = null
        aviso.visibility = View.GONE
        output.text = ""
        status.text = ""
        replyFpr = null
        replyAnswering = null
        replyChat = false
        reply.visibility = View.GONE
        outBox.visibility = View.GONE
    }

    fun decrypt() {
        val msg = fileMessage ?: input.text.toString().trim()
        if (msg.isEmpty()) return
        clearSensitive()
        if (Pgp.isSignedText(msg)) return a.work("A verificar a assinatura…", { a.vault.verify(msg) }) { showResult(it, signedOnly = true) }
        // Uma mensagem da conversa privada (com o código de um contacto): na 1.8 abre já; na 1.9, o
        // começo e a primeira resposta pedem a palavra-passe da tua chave (workChat).
        val fromFile = fileMessage != null
        a.workChat("A verificar…", { pp -> if (fromFile) null else a.vault.chatReceive(msg, pp) }) { chatMsg ->
            if (chatMsg != null) return@workChat showChat(chatMsg)
            a.work("A verificar…", { a.vault.myKeysFor(msg) }) { forKeys ->
                if (forKeys.isEmpty()) return@work a.alert("Desencriptar", "Esta mensagem não foi encriptada para nenhuma das tuas chaves.")
                open(msg, forKeys, allowStored = true)
            }
        }
    }

    /** Uma mensagem da conversa privada: de quem, como chegou, e que abre uma só vez. */
    private fun showChat(m: ChatMessage) {
        val who = a.snap.contacts.firstOrNull { it.info.fingerprint == m.contactFpr }
        val name = who?.info?.userId ?: m.contactFpr.takeLast(16)
        status.text = if (m.expired) {
            "⌛ CONVERSA PRIVADA com $name: esta mensagem tinha prazo, até ${a.quando(m.until!!)}, e já passou. A app não a mostra, e a " +
                "chave dela já foi apagada."
        } else buildString {
            append(
                if (m.version == 2) "🔐 CONVERSA PRIVADA com $name: só quem tem a chave PGP deste contacto e o vosso código a podia ter escrito."
                else "🔐 CONVERSA PRIVADA com $name (só com o código, como na 1.8): só quem tem o vosso código secreto a podia escrever.",
            )
            if (m.parallel) append("\nComeçaram os dois uma conversa ao mesmo tempo: continua na tua, e a resposta segue nela.")
            else if (m.started) append("\n$name começou uma conversa nova (a anterior, se havia, acabou).")
            if (m.late) append("\nChegou depois de mensagens mais recentes.")
            append("\nSó abre uma vez: a chave dela já foi apagada. Para a guardares, guarda-a numa nota.")
            m.until?.let { append("\n⌛ Tem prazo: mostra-se até ${a.quando(it)}, e depois sai do ecrã.") }
        }
        status.setTextColor(if (m.expired) orange else green)
        ate = m.until
        replyFpr = who?.takeIf { it.verified }?.info?.fingerprint
        replyAnswering = m.answering
        replyChat = true
        reply.text = "Responder a $name"
        reply.maxLines = 1
        reply.ellipsize = TextUtils.TruncateAt.END
        reply.visibility = if (replyFpr != null) View.VISIBLE else View.GONE
        output.text = shown(m.text)
        outBox.visibility = View.VISIBLE
        output.post { (view as ScrollView).smoothScrollTo(0, outBox.top) }
        a.abriu()
    }

    /**
     * Com o destinatário escondido e várias chaves, a palavra-passe guardada (impressão digital) pode
     * abrir a chave errada: nesse caso pede-se a palavra-passe escrita, da outra chave.
     */
    private fun open(msg: String, forKeys: List<String>, allowStored: Boolean) {
        a.keyPassphrase("Desencriptar", "Palavra-passe da tua chave:", candidates = forKeys, allowStored = allowStored) { chars ->
            a.work("A desencriptar…", {
                try { runCatching { a.vault.decrypt(msg, chars) } } finally { chars.fill('\u0000') }
            }) { r ->
                val e = r.exceptionOrNull()
                when {
                    e == null -> showResult(r.getOrThrow())
                    e is OtherKeyError -> a.alert("Desencriptar", e.message.orEmpty()) { open(msg, forKeys, allowStored = false) }
                    else -> a.showError(e)
                }
            }
        }
    }

    /** 1.15 (ponto 19): desencripta um ficheiro para a memória e mostra-o só dentro da app ([VisorScreen]). */
    fun viewFile(input: Uri, name: String) {
        a.keyPassphrase("Ver ficheiro", "Palavra-passe da tua chave:", candidates = fileKeys) { chars ->
            val m = Memoria(VisorScreen.MAX)
            a.work("A desencriptar o ficheiro…", {
                try {
                    a.vault.decryptFile({ a.contentResolver.openInputStream(input)!! }, m, chars)
                } catch (e: Throwable) {
                    // Os bytes são escritos antes de a integridade estar confirmada: se falhar, não se mostra nada.
                    m.apagar()
                    throw e
                } finally {
                    chars.fill('\u0000')
                }
            }) { r -> a.visor.mostrar(m, r.text.ifEmpty { name }, r) }
        }
    }

    /** Desencripta um ficheiro já escolhido para o destino já escolhido. */
    fun decryptFile(input: Uri, out: Uri) {
        a.keyPassphrase(
            "Desencriptar ficheiro", "Palavra-passe da tua chave:", onCancel = { a.work("…", { a.deleteDocument(out) }) {} }, candidates = fileKeys,
        ) { chars ->
            a.work("A desencriptar o ficheiro…", {
                try {
                    // Se falhar (ficheiro alterado, palavra-passe errada...), o que já foi escrito é apagado.
                    a.writeTo(out) { o -> a.vault.decryptFile({ a.contentResolver.openInputStream(input)!! }, o, chars) }
                } finally {
                    chars.fill('\u0000')
                }
            }) { r ->
                val original = if (r.text.isEmpty()) "" else "\n\nNome original: ${r.text}"
                a.alert("Ficheiro desencriptado", "Ficou guardado onde escolheste.$original\n\n${a.signatureText(r).first}")
            }
        }
    }

    private fun showResult(r: DecryptResult, signedOnly: Boolean = false) {
        val (text, color) = a.signatureText(r)
        status.text = when {
            signedOnly -> "$text\nEste texto não estava encriptado, só assinado." + if (r.unsignedAfter) "\n$UNSIGNED_AFTER" else ""
            r.secretCodeWith == null -> text
            r.oldSecretCode -> "$text\n🔒 Veio fechada com o código secreto combinado com ${r.secretCodeWith}, na versão antiga " +
                "(mais fraca). Combinem-no de novo, os dois com a versão 1.4.6 ou mais recente."
            else -> "$text\n🔒 Veio fechada com o código secreto combinado com ${r.secretCodeWith}."
        }
        status.setTextColor(color)
        // Responder: a quem assinou com uma chave que já verificaste e que ainda serve para encriptar;
        // sem assinatura (modo compacto), ao contacto do código secreto que a abriu (só ele o tem).
        val signer = (r.signature as? SignatureStatus.Valid)?.fingerprint?.takeIf { r.signerVerified }
        fun contact(fpr: String?) = a.snap.contacts.firstOrNull { fpr != null && it.info.fingerprint == fpr && it.verified && it.info.canEncrypt }?.info
        val known = contact(signer)
            ?: a.snap.myKeys.firstOrNull { it.info.fingerprint == signer && it.info.canEncrypt }?.info
            ?: contact(r.secretCodeFpr).takeIf { r.signature == SignatureStatus.None }
        replyFpr = known?.fingerprint
        replyAnswering = r.answering
        reply.text = "Responder a ${known?.userId ?: ""}"
        reply.maxLines = 1
        reply.ellipsize = TextUtils.TruncateAt.END
        reply.visibility = if (known != null) View.VISIBLE else View.GONE
        output.text = shown(r.text)
        outBox.visibility = View.VISIBLE
        output.post { (view as ScrollView).smoothScrollTo(0, outBox.top) }
        a.abriu()
    }
}
