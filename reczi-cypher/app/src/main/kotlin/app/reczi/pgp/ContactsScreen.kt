package app.reczi.pgp

import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import app.reczi.pgp.core.CertPt
import app.reczi.pgp.core.ChavesDeFora
import app.reczi.pgp.core.Contact
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.MainActivity.Companion.KIND_PUBLIC
import app.reczi.pgp.MainActivity.Companion.KIND_QR_PUBLIC
import app.reczi.pgp.MainActivity.Companion.KIND_UPDATE
import org.bouncycastle.openpgp.PGPPublicKeyRing

/** Chaves públicas de outras pessoas. */
internal class ContactsScreen(a: MainActivity) : Screen(a, "Contactos") {
    val input = textArea("Cola aqui a chave pública de alguém (normal ou disfarçada)", 4, mono = true)
    private val list = column(0)
    private val col = column()
    override val view: View = scroll(col)
    override val help get() =
        "Aqui guardas as chaves PÚBLICAS das pessoas a quem queres escrever.\n\n" +
            "Convidar: envia a tua chave pública com instruções para quem ainda não usa a app.\n" +
            "1. Importa a chave: cola o texto que te enviaram, abre um ficheiro, ou lê o QR do telemóvel da pessoa. " +
            "Se a chave dela for grande (RSA), o QR vem em vários códigos: lê-os um a um, a app diz quais faltam. " +
            "Se os dois telemóveis tiverem NFC, também podem encostá-los: tu carregas em \"Ler por NFC\" e ela em " +
            "\"Partilhar por NFC\" (em As minhas chaves).\n" +
            "2. Verifica: comparem a impressão digital (as letras e números) em pessoa ou por chamada. Serve para teres a certeza de que " +
            "a chave é mesmo dela e não de alguém a meio. Só depois podes encriptar para esse contacto.\n\n" +
            "Conversa: abre as Mensagens já viradas para esse contacto, com o formato e o código secreto que usaste da última vez.\n\n" +
            "Código secreto (opcional): uma frase combinada entre os dois, que fecha as mensagens disfarçadas com uma segunda camada. " +
            "O melhor é a app sortear a frase: um sorteia e mostra o QR, o outro lê-o. Os algarismos de confirmação têm de ser iguais " +
            "nos dois telemóveis. Depois, ao escreveres só para esse contacto num formato disfarçado, o código vem ligado. " +
            "Usa uma frase diferente para cada contacto (a app não deixa repetir). " +
            "Se mudarem a frase, as mensagens antigas com código deixam de abrir.\n\n" +
            "Conversa privada (1.8): com o código combinado, podes escrever a esse contacto sem PGP, com uma chave nova em cada " +
            "mensagem (em Escrever, a opção \"Conversa privada\"). Mudar ou apagar o código, ou apagar o contacto, acaba a conversa: " +
            "a mensagem seguinte começa uma nova. Desde a 1.9, com chaves Curve25519, o começo fica ligado às vossas chaves PGP; " +
            "depois de o contacto escrever nessa conversa, a app recusa começos antigos (só com o código) vindos dele, porque só os " +
            "conseguiria escrever quem sabe o código sem ter a chave dele. " +
            "Se abrires uma mensagem antes de outra mais antiga, a mais antiga só abre durante 7 dias: depois disso, a chave dela é apagada.\n\n" +
            "CERT.PT (1.10): a chave pública do CERT.PT (a equipa nacional de resposta a incidentes de segurança) vem com a app e " +
            "a impressão digital está fixa no código. Entra nos contactos com a tua primeira chave, por verificar: confirma a " +
            "impressão digital por outro caminho antes de carregares em \"Coincide\" (o cartão tem um botão para a página do " +
            "CERT.PT no diretório Trusted Introducer, que a publica). Se a apagares, não volta. Ao escreveres-lhe em PGP normal, " +
            "o \"Enviar por email…\" já leva o endereço ${CertPt.EMAIL}. Uma chave que diga ser do CERT.PT sem ser esta fica marcada " +
            "a vermelho.\n\n" +
            "A chave ainda é válida? (1.10): a app não liga à Internet, por isso não sabe se o dono prolongou ou revogou a chave " +
            "depois de a importares. O botão diz o que a app sabe e deixa-te procurar a chave no keys.openpgp.org (abre no " +
            "navegador, só depois de confirmares) e importar a atualização. A atualização só aceita a MESMA chave (a mesma " +
            "impressão digital): pode prolongá-la ou revogá-la, nunca trocá-la por outra. A validade também conta com a subchave " +
            "de encriptação: se ela acabou ou foi revogada, o cartão diz que a chave já não serve para encriptar."

    init {
        col.addView(heading("Adicionar destinatário"))
        col.addView(button("Convidar alguém (envia a tua chave com instruções)…") { invite() })
        col.addView(input)
        col.addView(buttonRow(
            button("Colar") { input.setText(a.pasteText()) },
            button("De ficheiro…") { a.openFile(KIND_PUBLIC) },
            guard(primaryButton("Importar") { importPublic(input.text.toString().toByteArray()) }),
        ))
        col.addView(button("Ler QR do telemóvel do contacto") { a.scanQr(KIND_QR_PUBLIC) })
        if (a.temNfc()) col.addView(button("Ler por NFC do telemóvel do contacto") { a.lerPorNfc() })
        col.addView(heading("Destinatários"))
        col.addView(list)
    }

    override fun refresh() {
        list.removeAllViews()
        val contacts = a.snap.contacts.sortedBy { it.info.userId.lowercase() }
        if (contacts.isEmpty()) list.addView(label("Ainda não tens destinatários."))
        contacts.forEach { list.addView(contactCard(it)) }
    }

    /** Partilha a tua chave pública com um texto que explica à outra pessoa o que fazer. */
    private fun invite() {
        val mine = a.snap.myKeys.firstOrNull { it.info.canEncrypt }
            ?: return a.alert("Convidar", "Cria primeiro a tua chave em ☰ > As minhas chaves.")
        a.share(
            "Olá! Quero trocar mensagens encriptadas contigo com a app Reczi cypher.\n\n" +
                "1. Instala o Reczi cypher (eu envio-te a app).\n" +
                "2. Em ☰ > As minhas chaves, cria a tua chave.\n" +
                "3. Partilha esta mensagem inteira para o Reczi cypher (ou copia-a e usa \"Colar e detetar\") e carrega em Importar: " +
                "a minha chave fica nos teus Contactos.\n" +
                "4. Envia-me a tua chave: Chaves > Partilhar pública.\n" +
                "5. Depois confirmamos as impressões digitais por chamada ou em pessoa.\n\n" +
                "A minha chave (${mine.info.userId}):\n\n" + Pgp.armor(Pgp.certificateOf(mine.ring))
        )
    }

    private fun contactCard(c: Contact): View {
        val v = card()
        v.addView(nameView(c.info.userId))
        v.addView(fingerprintView(c.info.fingerprint))
        val (validText, validColor) = a.validity(c.info)
        v.addView(TextView(a).apply { text = validText; validColor?.let { setTextColor(it) } })
        v.addView(TextView(a).apply {
            text = if (c.verified) "✔ Verificada" else "NÃO verificada - ainda não podes encriptar para esta chave"
            setTextColor(if (c.verified) green else orange)
        })
        certPtNote(c)?.let { (texto, cor) -> v.addView(TextView(a).apply { text = texto; cor?.let { setTextColor(it) } }) }
        if (c.info.fingerprint == CertPt.FINGERPRINT) v.addView(button("Ver no Trusted Introducer…") {
            a.openInBrowser(
                "Ver no Trusted Introducer",
                "Abre no navegador a página do CERT.PT no diretório Trusted Introducer, que publica a impressão digital da chave. " +
                    "Compara-a com a deste cartão, toda. O site fica a saber o endereço IP do teu telemóvel, e o endereço fica no " +
                    "histórico do navegador.",
                CertPt.PAGINA_TI,
            )
        })
        if (c.codeCheck != null) v.addView(TextView(a).apply {
            text = if (c.codeIsOld) {
                "Código secreto combinado com uma versão antiga (confirmação: ${c.codeCheck}). Funciona, mas é mais fraco: " +
                    "combinem-no de novo, os dois com a versão 1.4.6 ou mais recente (pode ser a mesma frase)."
            } else {
                "✔ Código secreto combinado (confirmação: ${c.codeCheck})"
            }
            setTextColor(if (c.codeIsOld) orange else green)
        })
        if (c.verified && c.info.canEncrypt) v.addView(primaryButton("Conversa") { a.messages.converse(c.info.fingerprint) })
        if (c.verified) v.addView(buttonRow(*listOfNotNull(
            button(if (c.codeCheck == null) "Código secreto…" else "Mudar código…") { a.askSecretCode(c) },
            if (c.codeCheck == null) null else button("Tirar código") {
                a.confirm("Tirar código secreto", "Deixas de conseguir abrir as mensagens de ${c.info.userId} enviadas com código secreto.", "Tirar") {
                    a.change("A guardar…", { a.vault.clearCode(c.info.fingerprint) })
                }
            },
        ).toTypedArray()))
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        if (!c.verified) row.addView(button("Verificar…") { a.showFingerprintAndVerify(c.info) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(button("Ainda é válida?") { stillValid(c) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(button("Remover") {
            a.confirm("Remover", "Remover a chave pública de ${c.info.userId}?", "Remover") {
                a.change("A remover…", { a.vault.deleteContact(c.info.fingerprint) })
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        v.addView(row)
        return v
    }

    /**
     * Lê as chaves públicas de um texto ou ficheiro. Uma chave disfarçada pela app volta primeiro a PGP
     * normal; uma chave no meio de outro texto (um convite com instruções) fica só a chave. A mesma
     * leitura serve para importar e para atualizar.
     */
    private fun readCertificates(data: ByteArray): List<PGPPublicKeyRing> {
        val text = String(data, Charsets.UTF_8)
        val plain = a.vault.reveal(text)?.armored?.toByteArray()
            ?: if ("BEGIN PGP PUBLIC KEY BLOCK" in text) Pgp.extractPublicKeys(text).toByteArray() else data
        return Pgp.parseCertificates(plain)
    }

    fun importPublic(data: ByteArray) {
        if (data.isEmpty()) return
        a.change("A importar…", { a.vault.importContacts(readCertificates(data)) }) { r ->
            input.setText("")
            val added = r.added.mapNotNull { fpr -> a.snap.contacts.firstOrNull { it.info.fingerprint == fpr } }
            val first = added.firstOrNull()
            val verify = { if (first != null) a.showFingerprintAndVerify(first.info) }
            // 1.10: o email de uma chave nova já está noutra chave (a mesma defesa que ao criar uma chave, ponto 13).
            val warnings = added.flatMap { warningsFor(it) }
            val then = if (warnings.isEmpty()) verify else { { a.alert("Atenção", warnings.joinToString("\n\n"), verify) } }
            when {
                r.rejected.isNotEmpty() -> a.alert("Algumas chaves foram recusadas", r.rejected.joinToString("\n"), then)
                first != null -> then()
                else -> a.alert("Importar", "A chave já existia e foi atualizada (ou era uma chave tua).")
            }
        }
    }

    /**
     * 1.10: uma chave nova cujo email já está noutra chave (tua ou de um contacto) pode ser alguém a
     * fazer-se passar por essa pessoa. Uma que diga ser do CERT.PT sem ser a chave fixa no código também.
     */
    private fun warningsFor(c: Contact): List<String> {
        if (CertPt.impostora(c.cert)) return listOf(
            "${c.info.userId} diz ser do CERT.PT, mas NÃO é a chave do CERT.PT que vem com a app. Pode ser falsa, ou o CERT.PT " +
                "pode ter mudado de chave: não a verifiques sem confirmares a impressão digital com o CERT.PT por outro caminho."
        )
        val others = a.snap.contacts.filter { it.info.fingerprint != c.info.fingerprint }
        return ChavesDeFora.emails(c.cert).flatMap { e -> ChavesDeFora.ondeEsta(e, a.snap.myKeys, others) }.distinct().map { m ->
            "${c.info.userId}: o email desta chave já está ${if (m.minha) "numa chave TUA" else "noutro contacto"}, ${m.nome} " +
                "(${Pgp.prettyFingerprint(m.fingerprint)}). Se a pessoa não te disse que mudou de chave, pode ser alguém a fazer-se " +
                "passar por ela: confirma a impressão digital antes de verificares."
        }
    }

    /** O que o cartão diz do CERT.PT: a chave que vem com a app, ou uma que se faz passar por ela. */
    private fun certPtNote(c: Contact): Pair<String, Int?>? = when {
        c.info.fingerprint == CertPt.FINGERPRINT ->
            "Vem com a app; a impressão digital está fixa no código. Antes de a verificares, confirma-a por outro caminho: " +
                "está publicada no diretório Trusted Introducer (botão abaixo)." to null
        CertPt.impostora(c.cert) ->
            "ATENÇÃO: diz ser do CERT.PT (${CertPt.EMAIL}), mas NÃO é a chave do CERT.PT que vem com a app." to red
        else -> null
    }

    /**
     * 1.10, ponto 15: "A chave ainda é válida?". A app não liga à Internet: diz o que sabe, deixa
     * procurar no keys.openpgp.org pelo navegador e importar a atualização da MESMA chave.
     */
    private fun stillValid(c: Contact) {
        val fpr = c.info.fingerprint
        val (state, _) = a.validity(c.info)
        val url = ChavesDeFora.porImpressao(fpr)
        val b = AlertDialog.Builder(a).setTitle("A chave ainda é válida?")
            .setMessage(
                "${c.info.userId}\n\nO que a app sabe: $state.\n\n" +
                    "A app não liga à Internet, por isso não sabe se o dono prolongou ou revogou a chave depois de a importares. " +
                    "Pede-lhe a chave atual, ou procura-a no keys.openpgp.org, e importa-a aqui. A atualização só aceita a MESMA " +
                    "chave (a mesma impressão digital): pode prolongá-la ou revogá-la, nunca trocá-la por outra."
            )
            .setPositiveButton("Importar a atualização…") { _, _ -> a.openFile(KIND_UPDATE + fpr) }
            .setNegativeButton("Fechar", null)
        if (url != null) b.setNeutralButton("Procurar…") { _, _ ->
            a.openInBrowser(
                "Procurar no keys.openpgp.org",
                "Abre no navegador o diretório público keys.openpgp.org com esta chave. O diretório fica a saber que impressão digital " +
                    "procuras e o endereço IP do teu telemóvel, e o endereço fica no histórico do navegador. Se o diretório tiver a " +
                    "chave, o navegador descarrega um ficheiro .asc: volta aqui e usa \"Importar a atualização…\".",
                url,
            )
        }
        b.showSecure()
    }

    /** O ficheiro escolhido em "Importar a atualização…": só pode prolongar ou revogar a mesma chave. */
    fun importUpdate(fpr: String, data: ByteArray) {
        if (data.isEmpty()) return
        a.change("A atualizar…", { a.vault.atualizarContacto(fpr, readCertificates(data)) }) { r ->
            val now = a.validity(r.depois).first
            a.alert("Atualizar a chave", when {
                !r.guardada -> "Nada mudou: o ficheiro não traz nada de novo para esta chave.\n\nO que a app sabe: $now."
                r.depois.revoked && !r.antes.revoked ->
                    "O dono REVOGOU esta chave. Não a uses mais: pede-lhe a chave nova e verifica-a."
                else -> "Chave atualizada.\n\nAntes: ${a.validity(r.antes).first}.\nAgora: $now."
            })
        }
    }
}
