package app.reczi.pgp.core

import org.bouncycastle.openpgp.PGPKeyRing
import org.bouncycastle.openpgp.PGPPublicKeyRing
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Date
import java.util.Locale

/**
 * Pontos 13 e 15 (1.10, pedidos de 22-12-2026): o email repetido ao criar uma chave e a validade
 * das chaves dos contactos.
 *
 * A app continua SEM permissão de Internet (decisão de 22-12-2026). Daqui só saem endereços, que o
 * navegador abre quando a pessoa carrega no botão e confirma: o diretório fica a saber o que se
 * procurou, e é por isso que nunca acontece sozinho.
 */
object ChavesDeFora {
    /** O diretório público. Só mostra emails que o dono da chave confirmou. */
    const val DIRETORIO = "https://keys.openpgp.org"

    /** Dias de aviso antes de uma chave acabar (o mesmo aviso que a app já dava). */
    const val DIAS_DE_AVISO = 30L

    /** A mesma regra do [Pgp.generate]: algo@algo, sem espaços nem < >. */
    private val EMAIL = Regex("^[^@\\s<>]+@[^@\\s<>]+$")
    private val IMPRESSAO_V4 = Regex("^[0-9A-F]{40}$")
    private const val DIA = 24 * 3600_000L
    /** O comprimento máximo de um endereço de email (RFC 5321): mais comprido não é um email. */
    private const val MAX_EMAIL = 254
    /** Os sinais que podem estar antes do @ de um email (RFC 5322), além de letras e algarismos. */
    private const val SINAIS_LOCAIS = ".!#$%&'*+-/=?^_`{|}~"
    /** Destes, os que são raros num email e que, no ecrã, se leem como separadores ("CERT.PT|cert@…"). */
    private const val SINAIS_RAROS = "!#$%&'*/=?^`{|}~"

    /**
     * Os carateres que o Unicode manda não desenhar (Default_Ignorable_Code_Point, na
     * DerivedCoreProperties.txt do Unicode 15.0), em pares de início e fim. Além dos de formatação,
     * como o espaço de largura zero, estão aqui o CGJ (U+034F) e os seletores de variante, que contam
     * como marcas, os preenchimentos do hangul (U+115F, U+1160, U+3164 e U+FFA0), que contam como
     * letras, e alguns ainda por atribuir. Conferida com o Perl 5.38, que tem o Unicode 15.0, o mesmo
     * do Java 21 (pesquisa/chaves_de_fora/sonda/unicode.pl).
     */
    private val IGNORAVEIS = intArrayOf(
        0x00AD, 0x00AD, 0x034F, 0x034F, 0x061C, 0x061C, 0x115F, 0x1160, 0x17B4, 0x17B5,
        0x180B, 0x180F, 0x200B, 0x200F, 0x202A, 0x202E, 0x2060, 0x206F, 0x3164, 0x3164,
        0xFE00, 0xFE0F, 0xFEFF, 0xFEFF, 0xFFA0, 0xFFA0, 0xFFF0, 0xFFF8,
        0x1BCA0, 0x1BCA3, 0x1D173, 0x1D17A, 0xE0000, 0xE0FFF,
    )

    /**
     * Um carater que não se vê: um dos [IGNORAVEIS], ou um de controlo que não é espaço nem fim de
     * linha (U+0000 a U+0008, U+000E a U+001B, U+007F a U+0084 e U+0086 a U+009F).
     */
    private fun invisivel(c: Int): Boolean {
        if (c < 0xA0) return (c < 0x20 || c >= 0x7F) && !Character.isWhitespace(c) && c != 0x85
        var i = 0
        while (i < IGNORAVEIS.size && c >= IGNORAVEIS[i]) {
            if (c <= IGNORAVEIS[i + 1]) return true
            i += 2
        }
        return false
    }

    /**
     * O texto como se lê no ecrã, na forma NFKC ([Normalizacao.segura]): a mesma letra acentuada
     * escrita de duas maneiras fica igual, e as letras de largura total (ｃｅｒｔ＠…) e o espaço sem
     * quebra passam às normais. Os carateres que não se veem ([invisivel]) tiram-se (juntar) ou
     * passam a espaço, porque tanto podem colar o que está à volta como separá-lo: o preenchimento do
     * hangul desenha-se como um espaço em muitas letras, e no espaço de largura zero a linha pode
     * partir. Basta tirá-los antes: a NFKC nunca dá um invisível a partir de um carater que se vê
     * (pesquisa/chaves_de_fora/sonda/nfkc.pl).
     */
    private fun comoSeLe(texto: String, juntar: Boolean): String {
        val b = StringBuilder(texto.length)
        texto.codePoints().forEach { c ->
            when {
                !invisivel(c) -> b.appendCodePoint(c)
                !juntar -> b.append(' ')
            }
        }
        return Normalizacao.segura(b, Normalizer.Form.NFKC)
    }

    /** Um email já lido com [comoSeLe]: sem espaços à volta nem pontos no fim, em minúsculas. Null se não for um email. */
    private fun pronto(texto: String): String? {
        val e = texto.trim().trimEnd('.', '-').lowercase(Locale.ROOT)
        return e.takeIf { it.length <= MAX_EMAIL && EMAIL.matches(it) }
    }

    /**
     * Um email pronto a comparar, como se lê no ecrã ([comoSeLe], sem os invisíveis): sem espaços à
     * volta nem pontos no fim, e em minúsculas. Null se não for um email.
     */
    fun normalizarEmail(texto: String): String? = pronto(comoSeLe(texto, juntar = true))

    private fun marca(c: Int) = when (Character.getType(c)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }

    // Por carater inteiro (code point), e não por Char: as letras fora do plano básico contam, os emojis não.
    private fun antesDaArroba(c: Int) = Character.isLetterOrDigit(c) || marca(c) || (c < 0x80 && c.toChar() in SINAIS_LOCAIS)
    private fun doDominio(c: Int) = Character.isLetterOrDigit(c) || marca(c) || c == '-'.code || c == '.'.code
    private fun semSinaisAoPrincipio(s: String): String {
        var i = 0
        while (i < s.length && !Character.isLetterOrDigit(s.codePointAt(i))) i += Character.charCount(s.codePointAt(i))
        return s.substring(i)
    }

    /**
     * Todos os emails que um user ID mostra, e não só o do último par de < >. Uma chave falsa pode
     * escrever o email sem < > ("CERT.PT cert@cert.pt"), juntar outro par no fim, pô-lo entre aspas
     * ou plicas, colar-lhe um sinal, ou meter pelo meio um carater que não se vê, e quem a vê no ecrã
     * lê o email na mesma. Por isso, a partir de cada @, alarga-se para os dois lados enquanto os
     * carateres puderem ser de um email. À esquerda contam também a parte depois do último sinal raro
     * ("CERT.PT|cert@…" dá também cert@…) e a forma sem os sinais do princípio ('cert@… dá também
     * cert@…); assim, o'neill@… conta também como neill@…, o que pode dar um aviso a mais, nunca a
     * menos. Os invisíveis contam das duas maneiras, tirados e como espaço ([comoSeLe]).
     *
     * Em tempo linear, de propósito: o cartão de cada contacto chama isto a cada desenho, e um user
     * ID pode ter perto de 1 MiB (o máximo de um ficheiro). Em cada leitura, cada troço entre dois @
     * é lido no máximo duas vezes, e a normalização não fica quadrática ([Normalizacao]). Uma
     * expressão regular do tipo `[…]+@[…]+` com findAll seria quadrática numa palavra comprida sem @.
     */
    fun emailsDe(userId: String): Set<String> {
        val achados = LinkedHashSet<String>()
        lerEmails(comoSeLe(userId, juntar = true), achados)
        if (userId.codePoints().anyMatch { invisivel(it) }) lerEmails(comoSeLe(userId, juntar = false), achados)
        return achados
    }

    private fun lerEmails(t: String, achados: MutableSet<String>) {
        var arroba = t.indexOf('@')
        while (arroba >= 0) {
            var a = arroba
            var depoisDoRaro = -1
            while (a > 0) {
                val c = Character.codePointBefore(t, a)
                if (!antesDaArroba(c)) break
                a -= Character.charCount(c)
                if (depoisDoRaro < 0 && c < 0x80 && c.toChar() in SINAIS_RAROS) depoisDoRaro = a + 1
            }
            var b = arroba + 1
            while (b < t.length) {
                val c = Character.codePointAt(t, b)
                if (!doDominio(c)) break
                b += Character.charCount(c)
            }
            for (inicio in intArrayOf(a, depoisDoRaro)) {
                if (inicio < 0 || inicio >= arroba || b == arroba + 1 || b - inicio > MAX_EMAIL + 2) continue
                val local = t.substring(inicio, arroba)
                val dominio = t.substring(arroba + 1, b)
                pronto("$local@$dominio")?.let { achados += it }
                val semSinais = semSinaisAoPrincipio(local)
                if (semSinais.isNotEmpty() && semSinais != local) pronto("$semSinais@$dominio")?.let { achados += it }
            }
            arroba = t.indexOf('@', arroba + 1)
        }
    }

    /** Todos os emails de uma chave, de todos os user IDs (também os revogados ou expirados). */
    fun emails(chave: PGPKeyRing): Set<String> =
        chave.publicKey.userIDs.asSequence().flatMap { emailsDe(it) }.toSet()

    /** Uma chave (tua ou de um contacto) que já tem o email. */
    data class Encontro(val fingerprint: String, val nome: String, val minha: Boolean)

    /**
     * Ponto 13: onde o email já está, primeiro nas tuas chaves e depois nos contactos. Vazio se o
     * email não for válido. Só avisa: criar outra chave com o mesmo email continua a ser possível
     * (por exemplo, para substituir uma chave antiga).
     */
    fun ondeEsta(email: String, minhas: List<MyKey>, contactos: List<Contact>): List<Encontro> {
        val e = normalizarEmail(email) ?: return emptyList()
        return minhas.filter { e in emails(it.ring) }.map { Encontro(it.info.fingerprint, it.info.userId, minha = true) } +
            contactos.filter { e in emails(it.cert) }.map { Encontro(it.info.fingerprint, it.info.userId, minha = false) }
    }

    /** Ponto 13: o endereço da pesquisa deste email no diretório. O email vai codificado, e só ele. */
    fun pesquisa(email: String): String {
        val e = normalizarEmail(email) ?: throw PgpError("Escreve primeiro um email válido.")
        return "$DIRETORIO/search?q=" + URLEncoder.encode(e, "UTF-8")
    }

    /**
     * Ponto 15: o endereço do ficheiro .asc com a chave desta impressão digital no diretório. Null
     * se não for uma impressão digital v4 (40 algarismos hexadecimais, em maiúsculas), a única que
     * o diretório tem.
     */
    fun porImpressao(fingerprint: String): String? =
        if (IMPRESSAO_V4.matches(fingerprint)) "$DIRETORIO/vks/v1/by-fingerprint/$fingerprint" else null

    /** Do pior para o melhor. */
    enum class Estado { REVOGADA, EXPIRADA, NAO_ENCRIPTA, A_ACABAR, VALIDA, SEM_PRAZO }

    /**
     * [data]: quando acabou ou acaba (null se não se sabe ou não acaba); [dias]: quantos faltam
     * (só em [Estado.A_ACABAR] e [Estado.VALIDA]).
     */
    data class Validade(val estado: Estado, val data: Date?, val dias: Long?)

    /**
     * Ponto 15: a validade de uma chave para quem lhe quer escrever. Conta a data até à qual se
     * pode encriptar ([KeyInfo.encryptUntil]), e não só a da chave principal: a subchave de
     * encriptação pode acabar antes, ou ser revogada sozinha. Uma chave que acaba exatamente
     * [agora] já acabou.
     */
    fun validade(info: KeyInfo, agora: Date = Date()): Validade {
        val principal = info.expires
        val encriptar = info.encryptUntil
        return when {
            info.revoked -> Validade(Estado.REVOGADA, null, null)
            principal != null && !principal.after(agora) -> Validade(Estado.EXPIRADA, principal, null)
            encriptar != null && !encriptar.after(agora) -> Validade(Estado.NAO_ENCRIPTA, encriptar, null)
            !info.canEncrypt -> Validade(Estado.NAO_ENCRIPTA, null, null)
            else -> {
                val ate = listOfNotNull(principal, encriptar).minOrNull() ?: return Validade(Estado.SEM_PRAZO, null, null)
                val dias = Math.floorDiv(ate.time - agora.time, DIA)
                Validade(if (dias <= DIAS_DE_AVISO) Estado.A_ACABAR else Estado.VALIDA, ate, dias)
            }
        }
    }
}

/**
 * Ponto 14 (1.10): a chave pública do CERT.PT, a equipa nacional de resposta a incidentes (no
 * CNCS), vem com a app. A impressão digital fica fixa AQUI, no código: a cópia dos recursos só é
 * usada se for esta chave, e uma chave que diga ser do CERT.PT sem o ser fica marcada.
 *
 * Proveniência da cópia (`cert-pt.asc`, SHA-256 7543ccc8…2eb6, conferido no teste):
 * - descarregada a 22-12-2026 de keys.openpgp.org/vks/v1/by-fingerprint/B83E…ACFB, e outra vez a
 *   23-12-2026, igual byte a byte;
 * - impressão digital conferida na página do CERT.PT no diretório Trusted Introducer ([PAGINA_TI])
 *   a 22-12-2026 e outra vez a 23-12-2026 (a mesma, válida até 2031-11-17); o site do CNCS não
 *   abriu daqui;
 * - as 8 assinaturas próprias conferem no GnuPG;
 * - RSA de 4096 bits de 2015, renovada a 18-11-2026 e válida até 17-11-2031.
 *
 * Cada versão da app traz a cópia mais recente. A cópia junta-se à que já estiver nos contactos
 * (a mesma chave), e por isso só pode prolongar ou revogar, nunca trocar.
 */
object CertPt {
    const val FINGERPRINT = "B83EAA3CF80B25C87C65184E3AC9DECEA0F7ACFB"
    const val EMAIL = "cert@cert.pt"
    const val RECURSO = "/app/reczi/pgp/core/cert-pt.asc"
    /** A página do CERT.PT no diretório Trusted Introducer, que publica a impressão digital (conferido a 22 e 23-12-2026). */
    const val PAGINA_TI = "https://www.trusted-introducer.org/trusted-introducer/directory/teams/certpt/"

    /** A chave que vem com a app. */
    fun chave(): PGPPublicKeyRing {
        val dados = CertPt::class.java.getResourceAsStream(RECURSO)?.use { it.readBytes() }
            ?: throw PgpError("A cópia da chave do CERT.PT não está na app.")
        return ler(dados)
    }

    /** Lê a cópia e só aceita a chave fixa acima; as outras que o ficheiro traga são ignoradas. */
    fun ler(dados: ByteArray): PGPPublicKeyRing {
        val chaves = try { Pgp.parseCertificates(dados) } catch (e: PgpError) { emptyList() }
        return chaves.firstOrNull { Pgp.fingerprint(it) == FINGERPRINT }
            ?: throw PgpError("A cópia da chave do CERT.PT na app não é a chave certa.")
    }

    /** Diz ser do CERT.PT (tem o email) mas não é a chave fixa: pode ser uma chave trocada. */
    fun impostora(chave: PGPKeyRing): Boolean = Pgp.fingerprint(chave) != FINGERPRINT && EMAIL in ChavesDeFora.emails(chave)
}
