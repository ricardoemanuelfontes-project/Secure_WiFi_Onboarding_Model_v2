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
    private val ENTRE_SINAIS = Regex("<([^<>]*)>")
    private val IMPRESSAO_V4 = Regex("^[0-9A-F]{40}$")
    private const val DIA = 24 * 3600_000L

    /**
     * Um email pronto a comparar: sem espaços à volta, na forma NFC (a mesma letra acentuada
     * escrita de duas maneiras fica igual) e em minúsculas. Null se não for um email.
     */
    fun normalizarEmail(texto: String): String? {
        val e = Normalizer.normalize(texto.trim(), Normalizer.Form.NFC).lowercase(Locale.ROOT)
        return e.takeIf { EMAIL.matches(it) }
    }

    /** O email de um user ID: o que está entre o último par de < e >, ou o user ID todo se for só um email. */
    fun emailDe(userId: String): String? {
        val dentro = ENTRE_SINAIS.findAll(userId).lastOrNull()?.groupValues?.get(1)
        return normalizarEmail(dentro ?: userId)
    }

    /** Todos os emails de uma chave, de todos os user IDs (também os revogados ou expirados). */
    fun emails(chave: PGPKeyRing): Set<String> =
        chave.publicKey.userIDs.asSequence().mapNotNull { emailDe(it) }.toSet()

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
