package app.reczi.pgp

import android.net.Uri
import android.text.TextUtils
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.ScrollView
import android.widget.Spinner
import app.reczi.pgp.core.CertPt
import app.reczi.pgp.core.ChavesDeFora
import app.reczi.pgp.core.KeyInfo
import app.reczi.pgp.core.Disguise
import app.reczi.pgp.MainActivity.Companion.FORMATS
import app.reczi.pgp.MainActivity.Companion.FORMAT_PGP
import app.reczi.pgp.MainActivity.Companion.FORMAT_TALK
import app.reczi.pgp.MainActivity.Companion.KIND_FILE_ENC
import app.reczi.pgp.MainActivity.Companion.MAX_INPUT_TEXT
import app.reczi.pgp.MainActivity.Companion.PREF_COMPACT
import app.reczi.pgp.MainActivity.Companion.TAB_KEYS
import app.reczi.pgp.MainActivity.Companion.VP_CONTACT_CHAT
import app.reczi.pgp.MainActivity.Companion.VP_CONTACT_CODE
import app.reczi.pgp.MainActivity.Companion.VP_CONTACT_FORMAT
import app.reczi.pgp.MainActivity.Companion.VP_FORMAT
import app.reczi.pgp.MainActivity.Companion.formatPosition

internal class EncryptScreen(a: MainActivity) : Screen(a, "Encriptar") {
    val draft = textArea("Mensagem", 5)
    private val recipients = column(0)
    private val boxes = mutableListOf<Pair<CheckBox, String>>()
    /** Destinatários a deixar escolhidos na próxima vez que o ecrã for mostrado (botão "Responder"). */
    private var preselect: Set<String>? = null
    /**
     * Ao responder a um poema da 1.8: a quem se responde e o desafio do poema dele (resposta em desgarrada).
     * Ao responder a uma conversa da 1.12: a quem se responde e o tema dela (a resposta continua o assunto).
     */
    private var answering: Pair<String, String>? = null
    private val myKeySpinner = Spinner(a)
    private var myFprs = listOf<String>()
    private val ownWarning = label("").apply { visibility = View.GONE }
    private val sign = CheckBox(a).apply { text = "Assinar com a minha chave"; isChecked = true }
    /** Modo compacto: sem assinatura e sem cópia para ti, para a mensagem (e o poema) ficar mais curta. */
    private val compact = CheckBox(a).apply {
        text = "Modo compacto: mensagem com cerca de metade do tamanho, mas sem assinatura e sem a conseguires reler"
        isChecked = a.prefs.getBoolean(PREF_COMPACT, false)
    }
    private val format = Spinner(a)
    private val formatHint = label("")
    /** Contacto cujo código secreto pode fechar a camada de fora (um só destinatário, com código). */
    private var codeFpr: String? = null
    private val useCode = CheckBox(a)
    /**
     * 1.13 (ponto 18, proposta 5): a mensagem isco, no mesmo texto. Só num disfarce fechado com o código
     * secreto (um só contacto), e fora da conversa privada.
     */
    private val decoyHint = label(
        "Mensagem isco (opcional): vai no mesmo texto, fechada com a chave da app em vez do vosso código. Quem tem o código " +
            "lê a mensagem de cima; quem abrir sem ele, ou com a app aberta com o PIN de isco, só lê esta. Escreve algo que " +
            "não faça mal ser lido. O texto fica com cerca do dobro do tamanho.",
    ).apply { visibility = View.GONE }
    private val decoyBox = textArea("Mensagem isco (vazia: não leva)", 2).apply { visibility = View.GONE }
    /** O contacto para quem a opção do código já foi posta como estava guardada (ver [updateCode]). */
    private var codeShownFor: String? = null
    /** O que se escolheu para o código com cada contacto, enquanto a escrita no cofre (em segundo plano) não acaba. */
    private val codeChoices = HashMap<String, Boolean>()
    /**
     * Conversa privada (1.8, ver core ConversaPrivada): sem PGP, com o código secreto do par e uma
     * chave nova em cada mensagem. Só com um contacto com quem há código combinado desde a 1.4.6.
     * 1.9: com chaves Curve25519, o começo fica também ligado às chaves PGP dos dois (versão 2).
     */
    private val chat = CheckBox(a)
    private val chatHint = label(
        "Sem PGP nem assinatura: a mensagem fecha com o vosso código secreto e com uma chave que muda em cada mensagem, " +
            "por isso quem um dia copiar um dos telemóveis não lê as que já passaram. Cada mensagem abre uma só vez. " +
            "O começo de cada conversa fica também ligado às vossas chaves PGP (pede a palavra-passe uma vez): quem só souber " +
            "o código não a lê nem se faz passar por ti. Em poema fica bem mais curta; com \"PGP normal\" sai em código. " +
            "Quem recebe precisa do Reczi cypher 1.9 (com uma chave RSA, a conversa fica como na 1.8).",
    ).apply { visibility = View.GONE }
    /** 1.15 (ponto 19): até quando a mensagem da conversa privada se mostra a quem a recebe. */
    private val prazo = Spinner(a).apply { visibility = View.GONE }
    private val prazoHint = label(
        "Passado o prazo, a app de quem recebe já não mostra a mensagem e apaga a chave dela. Conta pelo relógio do telemóvel dele, " +
            "não apaga o que ele já leu ou copiou, e precisa da 1.15 dos dois lados.",
    ).apply { visibility = View.GONE }
    private var chatFpr: String? = null
    private var chatShownFor: String? = null
    private val chatChoices = HashMap<String, Boolean>()
    /** O formato e o código escolhidos da última vez vêm do cofre, que só se lê depois de aberto. */
    private var choicesRestored = false
    private val output = textArea("", 5, mono = true).apply { keyListener = null; setTextIsSelectable(true) }
    private val outTitle = heading("Mensagem encriptada")
    private val outNote = label("").apply { visibility = View.GONE }
    private val outBox = column(0)
    /** Encriptar um ficheiro: o que estava escolhido quando se carregou no botão. */
    private var fileJob: Triple<List<String>, String, Boolean>? = null
    private val col = column()
    override val view: View = scroll(col)
    override val help get() =
        "Escreve a mensagem, escolhe para quem é e carrega em Encriptar. Depois copia ou partilha o resultado por onde quiseres " +
            "(mensagens, email...): só os destinatários o conseguem abrir.\n\n" +
            "• Para: só aparecem contactos verificados. \"Eu\" serve para guardares algo só para ti.\n" +
            "• Assinar: prova que foste tu a escrever; pede a tua palavra-passe.\n" +
            "• Formato: \"PGP normal\" abre em qualquer programa mas vê-se que é PGP; os \"Disfarçados\" não parecem PGP e só abrem no Reczi cypher. " +
            "Por baixo são iguais (a mesma encriptação); só muda a aparência: código (curto, parece um token), poema (título, " +
            "estrofes, rima e métrica, e o tamanho exato da mensagem fica escondido; desde a 1.14 cada palavra escolhe-se pela que " +
            "vem antes, como na poesia verdadeira, e o poema lê-se verso a verso: não juntes versos na mesma linha) ou conversa " +
            "(1.12: parece uma troca de mensagens " +
            "sobre a vida, com o tema sorteado; é o mais comprido). Depois de encriptar vês quantos versos ou balões ficou. " +
            "Ao responder a um poema, a resposta em poema começa em desgarrada: aceita o desafio e rima com o último verso dele. " +
            "Ao responder a uma conversa, a resposta em conversa continua o assunto dela. " +
            "Depois de encriptar, a app diz também quão detetável ficou, com os números medidos: quem o apanha a olho, " +
            "um programa sem a app, um programa treinado com textos da app, e quem tem a app. " +
            "Quem recebe não escolhe nada: a app reconhece o formato, também os das versões anteriores (o poema antigo, crónica, " +
            "conversa, viagem, futebol, rap), que continuam a abrir.\n" +
            "• Modo compacto: a mensagem fica com cerca de metade do tamanho, o que encurta muito o poema. Em troca não leva a tua assinatura " +
            "(o destinatário não confirma que é tua) e não fica encriptada para ti (não a consegues reler depois).\n" +
            "• Código secreto: só aparece com um formato disfarçado e um só destinatário com quem combinaste um código. Vem ligado; " +
            "se o desligares, fica desligado para esse contacto. Sem ele, quem tiver a app tira o disfarce e vê que por baixo é PGP.\n" +
            "• Conversa privada: com um só contacto com código, escreve sem PGP, com uma chave nova em cada mensagem (como o Signal). " +
            "Quem um dia copiar um dos telemóveis não lê as mensagens que já passaram, e as mensagens ficam muito mais curtas. " +
            "Cada uma abre uma só vez. Fica lembrada para esse contacto. Desde a 1.9 o começo de cada conversa usa também as " +
            "vossas chaves PGP: pede a palavra-passe da tua chave ao começar (e a ele, ao abrir), e quem só souber o código já " +
            "não a lê nem a escreve. Os dois precisam da 1.9. Desde a 1.15 podes pôr-lhe um prazo: depois dele, a app de quem recebe " +
            "já não a mostra.\n" +
            "• Palavra-passe: se a ligaste à impressão digital (☰ > As minhas chaves), basta o dedo ou o PIN do telemóvel.\n" +
            "• Só assinar (sem encriptar): está em ☰ > Assinar e verificar.\n" +
            "• Ficheiros e fotografias: usa os destinatários escolhidos acima e guarda um ficheiro .pgp."

    init {
        col.addView(heading("Mensagem"))
        col.addView(draft)
        col.addView(heading("Para"))
        col.addView(recipients)
        col.addView(label("A mensagem também é sempre encriptada para a tua chave, para a conseguires reler."))
        col.addView(ownWarning)
        col.addView(myKeySpinner)
        col.addView(sign)
        sign.isEnabled = !compact.isChecked
        compact.setOnClickListener {
            a.prefs.edit().putBoolean(PREF_COMPACT, compact.isChecked).apply()
            updateCode()
        }
        col.addView(compact)
        col.addView(heading("Formato"))
        format.adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, FORMATS.map { it.label })
        format.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                // Só se guarda o que muda (o "PGP normal" é não ter nada guardado).
                val want = FORMATS[position].id.takeIf { it != FORMAT_PGP }?.toString()
                if (a.loaded && a.vaultPrefs()[VP_FORMAT] != want) a.setVaultPrefs(listOf(VP_FORMAT to want))
                updateCode()
                formatHint.text = FORMATS[position].hint
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        col.addView(format)
        col.addView(formatHint)
        // A escolha fica para este contacto: "0" desligado, "1" ligado (sem nada guardado, vem ligado).
        useCode.setOnClickListener {
            codeFpr?.let {
                codeChoices[it] = useCode.isChecked
                a.setVaultPrefs(listOf(VP_CONTACT_CODE + it to if (useCode.isChecked) "1" else "0"))
            }
            updateCode()
        }
        col.addView(useCode)
        col.addView(decoyHint)
        col.addView(decoyBox)
        // A escolha fica para este contacto: "1" ligada; sem nada guardado, vem desligada.
        chat.setOnClickListener {
            chatFpr?.let {
                chatChoices[it] = chat.isChecked
                a.setVaultPrefs(listOf(VP_CONTACT_CHAT + it to if (chat.isChecked) "1" else null))
            }
            updateCode()
        }
        col.addView(chat)
        col.addView(chatHint)
        prazo.adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, PRAZOS.map { it.first })
        prazo.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) = updateCode()
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        col.addView(prazo)
        col.addView(prazoHint)
        col.addView(primaryButton("Encriptar") { encrypt() })
        col.addView(button("Encriptar um ficheiro ou fotografia…") { pickFile() })
        col.addView(label("Para assinar sem encriptar (por exemplo, um email ao CERT), usa ☰ > Assinar e verificar."))
        outBox.addView(outTitle)
        outBox.addView(outNote)
        outBox.addView(output)
        outBox.addView(buttonRow(
            button("Copiar") { a.copy(output.text.toString(), sensitive = false) },
            button("Partilhar") { a.share(output.text.toString()) },
            button("Limpar") { clearSensitive() },
        ))
        // 1.10, ponto 14: se a mensagem é para o CERT.PT, o email dele já vai escrito (está fixo no código).
        outBox.addView(button("Enviar por email…") {
            a.email(output.text.toString(), to = if (CertPt.FINGERPRINT in outputTo) listOf(CertPt.EMAIL) else emptyList())
        })
        outBox.visibility = View.GONE
        col.addView(outBox)
    }

    /**
     * A opção do código secreto só aparece quando faz sentido: formato disfarçado e um único
     * contacto escolhido (além de ti) com quem tens um código combinado. Quando aparece para um
     * contacto, vem como ficou da última vez com ele, e ligada se nunca a desligaste: sem o código,
     * quem tem a app tira o disfarce e vê que por baixo é PGP.
     */
    private fun updateCode() {
        val mine = a.snap.myKeys.map { it.info.fingerprint }.toSet()
        val others = boxes.filter { it.first.isChecked }.map { it.second }.filterNot { it in mine }
        val c = others.singleOrNull()?.let { fpr -> a.snap.contacts.firstOrNull { it.info.fingerprint == fpr && it.codeCheck != null } }
        codeFpr = c?.info?.fingerprint?.takeIf { selectedFormat().id != FORMAT_PGP }
        useCode.text = "Fechar com o código secreto de ${c?.info?.userId ?: ""}"
        useCode.visibility = if (codeFpr != null) View.VISIBLE else View.GONE
        val fpr = codeFpr
        if (fpr != null && fpr != codeShownFor) useCode.isChecked = codeChoices[fpr] ?: (a.vaultPrefs()[VP_CONTACT_CODE + fpr] != "0")
        codeShownFor = fpr
        // A conversa privada: um só contacto com código da versão 2 (com as impressões digitais).
        val cc = others.singleOrNull()?.let { f -> a.snap.contacts.firstOrNull { it.info.fingerprint == f && it.codeCheck != null && !it.codeIsOld } }
        chatFpr = cc?.info?.fingerprint
        chat.text = "Conversa privada com ${cc?.info?.userId ?: ""} (chave nova em cada mensagem)"
        chat.visibility = if (chatFpr != null) View.VISIBLE else View.GONE
        val cf = chatFpr
        if (cf != null && cf != chatShownFor) chat.isChecked = chatChoices[cf] ?: (a.vaultPrefs()[VP_CONTACT_CHAT + cf] == "1")
        chatShownFor = cf
        val on = chatOn()
        chatHint.visibility = if (on) View.VISIBLE else View.GONE
        prazo.visibility = chatHint.visibility
        prazoHint.visibility = if (on && prazo.selectedItemPosition > 0) View.VISIBLE else View.GONE
        // Na conversa não há PGP: nem assinatura, nem modo compacto, e o código vai sempre.
        sign.isEnabled = !on && !compact.isChecked
        compact.isEnabled = !on
        if (on) useCode.visibility = View.GONE
        val isco = codeFpr != null && useCode.isChecked && !on && levaIsco(selectedFormat().style)
        decoyHint.visibility = if (isco) View.VISIBLE else View.GONE
        decoyBox.visibility = decoyHint.visibility
    }

    /** Os disfarces que levam mensagem isco (1.13). */
    private fun levaIsco(style: Disguise.Style?) =
        style == Disguise.Style.Code || style == Disguise.Style.Cancioneiro || style == Disguise.Style.Cancioneiro2 ||
            style == Disguise.Style.Cavaqueira

    private fun chatOn() = chatFpr != null && chat.isChecked

    /** O formato escolhido da última vez (uma vez, depois de o cofre abrir). */
    private fun restoreChoices() {
        if (choicesRestored || !a.loaded) return
        choicesRestored = true
        format.setSelection(formatPosition(a.vaultPrefs()[VP_FORMAT]?.toIntOrNull() ?: FORMAT_PGP))
    }

    /** PIN de pânico: volta às escolhas de uma app nova (nada do que estava escolhido fica à vista). */
    fun forgetChoices() {
        choicesRestored = false
        format.setSelection(formatPosition(FORMAT_PGP))
        useCode.isChecked = false
        codeShownFor = null
        codeChoices.clear()
        chat.isChecked = false
        prazo.setSelection(0)
        chatShownFor = null
        chatChoices.clear()
        compact.isChecked = false
        sign.isEnabled = true
        preselect = null
    }

    /**
     * Prepara uma resposta: fica escolhido só este destinatário, com o formato usado da última vez com ele.
     * [answering]: se a mensagem recebida era um poema da 1.8, o desafio dele (a resposta em poema responde-lhe).
     * [chat]: a mensagem veio na conversa privada, e a resposta segue nela.
     */
    fun replyTo(fingerprint: String, answering: String? = null, chat: Boolean = false) {
        this.answering = answering?.let { fingerprint to it }
        if (chat) chatChoices[fingerprint] = true
        chatShownFor = null
        restoreChoices()
        a.vaultPrefs()[VP_CONTACT_FORMAT + fingerprint]?.toIntOrNull()?.let { format.setSelection(formatPosition(it)) }
        // A uma conversa responde-se em conversa (o assunto continua).
        if (Disguise.answersTalk(answering)) format.setSelection(formatPosition(FORMAT_TALK))
        // O código fica como estava guardado para este contacto (ligado, se nunca o desligaste): ver updateCode.
        codeShownFor = null
        preselect = setOf(fingerprint)
        draft.setText("")
        output.setText("")
        outBox.visibility = View.GONE
    }

    override fun refresh() {
        restoreChoices()
        val checked = preselect ?: boxes.filter { it.first.isChecked }.map { it.second }.toSet()
        preselect = null
        recipients.removeAllViews()
        boxes.clear()
        fun add(name: String, fpr: String, usable: Boolean, why: String) {
            val cb = CheckBox(a).apply {
                text = if (usable) name else "$name ($why)"
                isEnabled = usable
                isChecked = usable && fpr in checked
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setOnClickListener { updateCode() }
            }
            if (usable) boxes += cb to fpr
            recipients.addView(cb)
        }
        // As tuas próprias chaves: para guardares uma nota só para ti, ou enviares entre as tuas chaves.
        val mine = a.snap.myKeys.map { it.info }.filter { it.canEncrypt }
        mine.forEach { add("Eu: ${it.userId}", it.fingerprint, true, "") }
        val verified = a.snap.contacts.filter { it.verified }.sortedBy { it.info.userId.lowercase() }
        verified.forEach { c -> add(c.info.userId, c.info.fingerprint, c.info.canEncrypt, whyNot(c.info)) }
        if (a.snap.myKeys.isEmpty()) {
            // Sem chave tua não há "Eu" nem se pode encriptar: diz porquê e leva lá.
            recipients.addView(label("Ainda não tens a tua chave nesta app, por isso não há destinatários (nem \"Eu\"). Cria-a ou importa-a em ☰ > As minhas chaves."))
            recipients.addView(button("Ir para Chaves") { a.show(TAB_KEYS) })
        } else if (verified.isEmpty()) {
            recipients.addView(label("Para escrever a outras pessoas, adiciona-as e verifica-as em ☰ > Contactos. Para testar, escolhe \"Eu\"."))
        }
        myFprs = mine.map { it.fingerprint }
        val selected = myKeySpinner.selectedItemPosition
        myKeySpinner.adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, mine.map { "De: ${it.userId}" })
        if (selected in mine.indices) myKeySpinner.setSelection(selected)
        myKeySpinner.visibility = if (mine.size > 1) View.VISIBLE else View.GONE
        if (a.snap.myKeys.isNotEmpty() && mine.isEmpty()) {
            ownWarning.text = "A tua chave expirou ou foi revogada. Usa Mais opções > \"Prolongar validade\" em ☰ > As minhas chaves."
            ownWarning.setTextColor(red)
            ownWarning.visibility = View.VISIBLE
        } else {
            ownWarning.visibility = View.GONE
        }
        updateCode()
    }

    override fun clearSensitive() {
        answering = null
        draft.setText("")
        decoyBox.setText("")
        output.setText("")
        outBox.visibility = View.GONE
    }

    private fun encrypt() {
        val text = draft.text.toString()
        val to = boxes.filter { it.first.isChecked }.map { it.second }
        val me = myFprs.getOrNull(myKeySpinner.selectedItemPosition.coerceAtLeast(0))
        val fmt = selectedFormat()
        updateCode()
        val code = codeFpr?.takeIf { useCode.isChecked }
        val small = compact.isChecked
        val decoyText = decoyBox.text.toString().takeIf { it.isNotBlank() && decoyBox.visibility == View.VISIBLE && code != null }
        when {
            text.isEmpty() -> return a.alert("Encriptar", "Escreve primeiro a mensagem.")
            me == null && a.snap.myKeys.isNotEmpty() -> return a.alert("Encriptar", "A tua chave expirou ou foi revogada. Usa Mais opções > \"Prolongar validade\" em ☰ > As minhas chaves.")
            me == null -> return a.alert("Encriptar", "Cria primeiro a tua chave em ☰ > As minhas chaves.")
            to.isEmpty() -> return a.alert("Encriptar", "Escolhe pelo menos um destinatário (podes escolher-te a ti).")
            // 1.10, ponto 14: o CERT.PT não tem esta app; um poema ou um código chegavam-lhe ilegíveis.
            CertPt.FINGERPRINT in to && fmt.style != null -> return a.alert(
                "Encriptar",
                "O CERT.PT lê PGP normal, não esta app: um poema ou um código chegavam-lhe ilegíveis. Escolhe o formato \"PGP normal\".",
            )
        }
        // Com um só contacto (além de ti), lembra o formato para a próxima conversa com ele (o código
        // fica lembrado quando se carrega na opção).
        val mine = a.snap.myKeys.map { it.info.fingerprint }.toSet()
        to.filterNot { it in mine }.singleOrNull()?.let { other -> a.setVaultPrefs(listOf(VP_CONTACT_FORMAT + other to fmt.id.toString())) }
        chatFpr?.takeIf { chatOn() }?.let { return chatSend(it, me!!, text, fmt) }
        // A desgarrada só faz sentido no poema (e o fio, na conversa) e só para a pessoa a quem se responde.
        val reply = answering?.takeIf { (fpr, ans) -> fits(fmt, ans) && to.filterNot { it in mine } == listOf(fpr) }?.second
        val other = to.filterNot { it in mine }.singleOrNull()
        val run = { chars: CharArray? ->
            a.work("A encriptar…", {
                // Nos disfarces a mensagem não diz para que chaves é: quem tirar a camada de fora não
                // fica a saber quem fala com quem.
                val hide = fmt.style != null
                try {
                    val armored = a.vault.encrypt(text, to, me!!, chars != null, chars, toSelf = !small, hideRecipients = hide)
                    // 1.13: a mensagem isco, encriptada para as mesmas chaves e com as mesmas opções.
                    val isco = decoyText?.let { a.vault.encrypt(it, to, me, chars != null, chars, toSelf = !small, hideRecipients = hide) }
                    a.formatted(armored, fmt.id, code, me, reply, other, isco)
                } finally { chars?.fill('\u0000') }
            }) { out ->
                showOutput(if (small) "Mensagem encriptada (compacta: não a consegues reler)" else "Mensagem encriptada", out, to)
                outNote.text = (sizeNote(out, fmt, small) + replyNote(fmt, reply) + detectNote(fmt.style, code != null) +
                    (if (decoyText != null) DECOY_NOTE else "")).trim()
                outNote.visibility = if (outNote.text.isEmpty()) View.GONE else View.VISIBLE
            }
        }
        if (sign.isChecked && !small) a.keyPassphrase("Assinar", "Palavra-passe da tua chave:", me) { run(it) } else run(null)
    }

    /**
     * Na conversa privada: em poema (o formato poema) ou em código (os outros). Só pede a palavra-passe
     * ao começar uma conversa da versão 2 (1.9, ligada às chaves PGP).
     */
    private fun chatSend(contact: String, me: String, text: String, fmt: Format) {
        val poem = fmt.style == Disguise.Style.Cancioneiro || fmt.style == Disguise.Style.Cancioneiro2
        val talk = fmt.style == Disguise.Style.Cavaqueira
        val reply = answering?.takeIf { (fpr, ans) -> fits(fmt, ans) && fpr == contact }?.second
        val name = a.snap.contacts.firstOrNull { it.info.fingerprint == contact }?.info?.userId ?: ""
        val style = when {
            poem -> Disguise.Style.Cancioneiro2
            talk -> Disguise.Style.Cavaqueira
            else -> Disguise.Style.Code
        }
        val ate = PRAZOS[prazo.selectedItemPosition.coerceAtLeast(0)].second?.let { System.currentTimeMillis() + it * 3_600_000L }
        a.workChat("A escrever na conversa privada…", { pp ->
            a.vault.chatSend(contact, me, text, style, reply, pp, ate) to
                a.vault.chatInfo(contact, me)
        }) { (out, info) ->
            showOutput("Mensagem da conversa privada", out)
            val versao = when {
                info.version == 2 && info.pinned -> "Conversa ligada às vossas chaves PGP."
                info.version == 2 -> "Conversa ligada às vossas chaves PGP (1.9): quem ainda tiver a app 1.8 não a abre. Atualizem os dois."
                info.v2 -> "Conversa só com o código, porque foi o contacto que a começou assim (app 1.8?). Passa sozinha a ficar " +
                    "ligada às vossas chaves quando ele escrever com a 1.9."
                else -> "Conversa só com o código: uma das vossas chaves não é Curve25519 (ou expirou), por isso não pode ficar ligada às chaves PGP."
            }
            outNote.text = (if (poem || talk) sizeNote(out, fmt, false) + "\n" else "") +
                "Só $name a abre, e uma só vez.\n" +
                (ate?.let { "⌛ Mostra-se até ${a.quando(it)}; só abre na 1.15 ou mais recente.\n" } ?: "") + versao + replyNote(fmt, reply) + detectNote(style, true)
            outNote.visibility = View.VISIBLE
        }
    }

    private fun selectedFormat(): Format = FORMATS[format.selectedItemPosition.coerceIn(0, FORMATS.size - 1)]

    /** Quanto ficou o texto disfarçado, para veres antes de enviar se ficou comprido de mais. */
    /** Se o que veio da mensagem recebida serve para a resposta neste formato: o desafio no poema, o tema na conversa. */
    private fun fits(fmt: Format, answering: String): Boolean = when (fmt.style) {
        Disguise.Style.Cancioneiro, Disguise.Style.Cancioneiro2 -> !Disguise.answersTalk(answering)
        Disguise.Style.Cavaqueira -> Disguise.answersTalk(answering)
        else -> false
    }

    private fun replyNote(fmt: Format, reply: String?): String = when {
        reply == null -> ""
        fmt.style == Disguise.Style.Cavaqueira -> "\nContinua o assunto da conversa que recebeste."
        else -> "\nResponde em desgarrada ao poema que recebeste."
    }

    /**
     * 1.13 (ponto 18, proposta 4): quão detetável fica o que saiu, com os números medidos
     * (`pesquisa/detetor/RELATORIO.md`, `pesquisa/conversa_disfarce/FASE1.md`, secção 5, e, para o poema da 1.14,
     * `pesquisa/poema_contexto/RELATORIO.md`, fase 2).
     */
    private fun detectNote(style: Disguise.Style?, withCode: Boolean): String {
        style ?: return "\nQuão detetável: vê-se logo que é PGP."
        val app = if (withCode) "quem tiver a app reconhece que o texto saiu dela, mas sem o vosso código não o abre nem vê " +
            "que há uma mensagem lá dentro"
        else "quem tiver a app abre o disfarce e vê que lá dentro há uma mensagem PGP (não a consegue ler); com o código " +
            "secreto, nem isso"
        return "\nQuão detetável (medido): " + when (style) {
            Disguise.Style.Code -> "a olho, vê-se que não foi escrito por uma pessoa (parece um código ao acaso), mas não diz " +
                "que é PGP; $app."
            Disguise.Style.Cancioneiro -> "um programa que só conhece poesia portuguesa apanha cerca de 4 em cada 10 trechos de " +
                "16 versos e 96% dos poemas inteiros; treinado com poemas da app, apanha 68% com 4 versos e todos a partir de 16; " +
                "$app. A olho, ninguém mediu."
            Disguise.Style.Cancioneiro2 -> "um programa que só conhece poesia portuguesa quase nunca o apanha: o teste que apanhava " +
                "42% dos trechos de 16 versos e 96% dos poemas inteiros da 1.8 apanha agora 1% e 4%, e nenhum outro passa dos 5%; " +
                "treinado com poemas da app, apanha cerca de 30% com 4 versos, 95% com 16 e todos os poemas inteiros; $app. " +
                "A olho, ninguém mediu."
            Disguise.Style.Cavaqueira -> "sem a app, os testes juntos apanham cerca de 5% das conversas inteiras (um deles, o " +
                "das palavras pequenas, chega a 34%); treinado com conversas da app, apanha 76% com 4 frases e todas a partir " +
                "de 16; $app. A olho, ninguém mediu. São os números do protótipo da conversa."
            else -> ""
        }
    }

    private val DECOY_NOTE = "\nLeva também a mensagem isco: sem o vosso código, só se lê o isco. Quem tiver a app e olhar com " +
        "atenção vê que há mais texto do que o isco precisa, mas não o consegue ler."

    private fun sizeNote(text: String, fmt: Format, small: Boolean): String {
        val style = fmt.style ?: return ""
        val units = Disguise.units(text, style) ?: return ""
        val words = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        val size = "Tamanho: $units ${fmt.unit}, cerca de $words palavras."
        return when {
            // A app não aceita colar nem receber por partilha mais do que isto (auditoria, achado 3).
            text.length > MAX_INPUT_TEXT -> "$size Passa de um milhão de caracteres: quem recebe não o consegue colar nem " +
                "partilhar com a app. Usa o formato código ou o PGP normal, ou divide a mensagem."
            words < 1500 -> size
            small -> "$size Ficou comprido (as chaves RSA e as mensagens longas dão textos maiores); " +
                "o código ou o poema ficam mais curtos."
            else -> "$size Ficou comprido: o modo compacto (acima) encurta para cerca de metade, " +
                "e o código ou o poema ficam mais curtos."
        }
    }

    /** Para quem é a mensagem que está no ecrã (para o "Enviar por email…"). */
    private var outputTo: List<String> = emptyList()

    private fun showOutput(title: String, text: String, to: List<String> = emptyList()) {
        outputTo = to
        outNote.visibility = View.GONE
        outTitle.text = title
        output.setText(text)
        outBox.visibility = View.VISIBLE
        output.post { (view as ScrollView).smoothScrollTo(0, outBox.top) }
    }

    /** Porque não se pode encriptar para um contacto (1.10: também quando só a subchave de encriptação acabou). */
    private fun whyNot(info: KeyInfo): String = when (ChavesDeFora.validade(info).estado) {
        ChavesDeFora.Estado.REVOGADA -> "revogada"
        ChavesDeFora.Estado.NAO_ENCRIPTA -> "já não serve para encriptar"
        else -> "expirada"
    }

    private fun myKey(): String? {
        val me = myFprs.getOrNull(myKeySpinner.selectedItemPosition.coerceAtLeast(0))
        when {
            me != null -> {}
            a.snap.myKeys.isNotEmpty() -> a.alert("Chave", "A tua chave expirou ou foi revogada. Usa Mais opções > \"Prolongar validade\" em ☰ > As minhas chaves.")
            else -> a.alert("Chave", "Cria primeiro a tua chave em ☰ > As minhas chaves.")
        }
        return me
    }

    /** Encriptar um ficheiro: usa os destinatários, a chave e a opção "Assinar" deste ecrã. */
    private fun pickFile() {
        val to = boxes.filter { it.first.isChecked }.map { it.second }
        val me = myKey() ?: return
        if (to.isEmpty()) return a.alert("Encriptar ficheiro", "Escolhe primeiro, em \"Para\", pelo menos um destinatário (podes escolher-te a ti).")
        fileJob = Triple(to, me, sign.isChecked)
        a.openFile(KIND_FILE_ENC)
    }

    fun runFileJob(input: Uri, out: Uri) {
        val job = fileJob
        fileJob = null
        if (job == null) return a.work("…", { a.deleteDocument(out) }) { a.alert("Ficheiro", "Não ficou nada guardado. Repete a operação.") }
        val (to, me, signed) = job
        val run = { chars: CharArray? ->
            a.work("A encriptar o ficheiro…", {
                try {
                    val name = a.fileName(input)
                    a.writeTo(out) { o -> a.contentResolver.openInputStream(input)!!.use { i -> a.vault.encryptFile(i, o, name, to, me, signed, chars) } }
                } finally {
                    chars?.fill('\u0000')
                }
            }) {
                a.alert(
                    "Ficheiro encriptado",
                    "Ficou guardado onde escolheste (.pgp). Abre em qualquer programa OpenPGP e no Reczi cypher " +
                        "(Mensagens > Ler > Desencriptar um ficheiro). O ficheiro original não foi apagado."
                )
            }
        }
        if (signed) {
            // Se desistires aqui, o ficheiro de destino (ainda vazio) é apagado.
            a.keyPassphrase("Assinar o ficheiro", "Palavra-passe da tua chave:", me, onCancel = { a.work("…", { a.deleteDocument(out) }) {} }) { run(it) }
        } else {
            run(null)
        }
    }

    private companion object {
        /** Os prazos de uma mensagem da conversa privada, em horas. */
        val PRAZOS = listOf(
            "Sem prazo" to null, "Prazo: 1 hora" to 1, "Prazo: 6 horas" to 6, "Prazo: 1 dia" to 24, "Prazo: 7 dias" to 168,
        )
    }
}
