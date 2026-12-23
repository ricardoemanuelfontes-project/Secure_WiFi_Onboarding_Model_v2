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

    /**
     * O texto como se lê no ecrã: sem os carateres de formatação do Unicode (categoria Cf, como o
     * espaço de largura zero, que não se veem) e na forma NFKC. Assim, a mesma letra acentuada
     * escrita de duas maneiras fica igual, e as letras de largura total (ｃｅｒｔ＠…) e o espaço
     * sem quebra passam às normais.
     */
    private fun comoSeLe(texto: String): String {
        val b = StringBuilder(texto.length)
        texto.codePoints().forEach { if (Character.getType(it) != Character.FORMAT.toInt()) b.appendCodePoint(it) }
        return Normalizer.normalize(b, Normalizer.Form.NFKC)
    }

    /** Um email já lido com [comoSeLe]: sem espaços à volta nem pontos no fim, em minúsculas. Null se não for um email. */
    private fun pronto(texto: String): String? {
        val e = texto.trim().trimEnd('.', '-').lowercase(Locale.ROOT)
        return e.takeIf { it.length <= MAX_EMAIL && EMAIL.matches(it) }
    }

    /**
     * Um email pronto a comparar, como se lê no ecrã ([comoSeLe]): sem espaços à volta nem pontos
     * no fim, e em minúsculas. Null se não for um email.
     */
    fun normalizarEmail(texto: String): String? = pronto(comoSeLe(texto))

    private fun marca(c: Char) = when (Character.getType(c)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true
        else -> false
    }
    private fun antesDaArroba(c: Char) = c.isLetterOrDigit() || marca(c) || c in SINAIS_LOCAIS || c.isSurrogate()
    private fun doDominio(c: Char) = c.isLetterOrDigit() || marca(c) || c == '-' || c == '.' || c.isSurrogate()

    /**
     * Todos os emails que um user ID mostra, e não só o do último par de < >. Uma chave falsa pode
     * escrever o email sem < > ("CERT.PT cert@cert.pt"), juntar outro par no fim, pô-lo entre aspas
     * ou plicas, colar-lhe um sinal, ou meter um espaço sem quebra ou um carater invisível pelo
     * meio, e quem a vê no ecrã lê o email na mesma. Por isso, a partir de cada @, alarga-se para
     * os dois lados enquanto os carateres puderem ser de um email; à esquerda conta também a forma
     * sem os sinais do princípio ('cert@… dá também cert@…).
     *
     * Em tempo linear, de propósito: o cartão de cada contacto chama isto a cada desenho, e um user
     * ID pode ter perto de 1 MiB (o máximo de um ficheiro). Cada troço entre dois @ é lido no
     * máximo duas vezes. Uma expressão regular do tipo `[…]+@[…]+` com findAll seria quadrática
     * numa palavra comprida sem @.
     */
    fun emailsDe(userId: String): Set<String> {
        val t = comoSeLe(userId)
        val achados = LinkedHashSet<String>()
        var arroba = t.indexOf('@')
        while (arroba >= 0) {
            var a = arroba
            while (a > 0 && antesDaArroba(t[a - 1])) a--
            var b = arroba + 1
            while (b < t.length && doDominio(t[b])) b++
            if (a < arroba && b > arroba + 1 && b - a <= MAX_EMAIL + 2) {
                val local = t.substring(a, arroba)
                val dominio = t.substring(arroba + 1, b)
                pronto("$local@$dominio")?.let { achados += it }
                val semSinais = local.dropWhile { !it.isLetterOrDigit() }
                if (semSinais.isNotEmpty() && semSinais != local) pronto("$semSinais@$dominio")?.let { achados += it }
            }
            arroba = t.indexOf('@', arroba + 1)
        }
        return achados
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
