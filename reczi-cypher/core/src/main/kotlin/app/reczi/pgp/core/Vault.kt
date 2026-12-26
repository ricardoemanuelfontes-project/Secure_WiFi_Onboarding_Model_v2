package app.reczi.pgp.core

import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.pgpainless.PGPainless

/** Armazenamento de pequenos ficheiros por nome. No Android, cada ficheiro é cifrado com o Keystore. */
interface Store {
    fun names(): List<String>
    fun read(name: String): ByteArray?
    fun write(name: String, data: ByteArray)
    fun delete(name: String)

    /** Põe de lado um ficheiro ilegível sem o destruir (por omissão, apaga-o). */
    fun quarantine(name: String) = delete(name)

    companion object {
        /**
         * Os nomes de entrada que o armazenamento da app aceita (KeystoreStore): letras minúsculas e,
         * se for de uma chave, "-" e a impressão digital. O [MemoryStore] aplica a MESMA regra, para os
         * testes do core apanharem um nome que a app recusaria. Barreira encontrada na 1.9: o nome
         * "chatv2-…" passava em todos os testes do core e na app dava "Erro inesperado" depois de a
         * mensagem estar gasta (a mensagem perdia-se).
         */
        val NAME = Regex("^[a-z]+(-[0-9A-F]{40,64})?$")
    }
}

/**
 * O armazenamento não se pode usar agora porque o telemóvel está bloqueado (Android 15 ou mais
 * recente: a chave do cofre só funciona com o telemóvel desbloqueado). NÃO é um ficheiro estragado:
 * desbloqueia-se e repete-se. Quem lê o cofre nunca a pode tratar como "ilegível" nem como "não há".
 */
class StoreLockedException(cause: Throwable? = null) : java.io.IOException("O telemóvel bloqueou: desbloqueia-o e repete.", cause)

class MemoryStore : Store {
    private val files = linkedMapOf<String, ByteArray>()
    override fun names() = files.keys.toList()
    override fun read(name: String) = files[name]?.copyOf()
    override fun write(name: String, data: ByteArray) {
        require(Store.NAME.matches(name)) { "nome inválido" } // como a app (ver Store.NAME)
        files[name] = data.copyOf()
    }
    override fun delete(name: String) { files.remove(name) }
}

data class MyKey(val ring: PGPSecretKeyRing, val info: KeyInfo)

data class Contact(
    val cert: PGPPublicKeyRing,
    val info: KeyInfo,
    val verified: Boolean,
    /** Se há um código secreto combinado com este contacto: os algarismos para o confirmar. */
    val codeCheck: String? = null,
    /** O código foi combinado antes da 1.4.6 (sal igual para todos): convém combiná-lo de novo. */
    val codeIsOld: Boolean = false,
)

/**
 * Um texto disfarçado já convertido em PGP normal; [codeFpr] é o contacto cujo código secreto o abriu
 * e [oldCode] diz se foi um código da versão antiga (sal igual para todos).
 */
data class Revealed(val armored: String, val codeFpr: String?, val oldCode: Boolean = false, val answering: String? = null)

/**
 * Uma mensagem da conversa privada ([Vault.chatReceive]): o texto, de quem veio, e como chegou.
 * [started]: o contacto começou uma conversa nova (a primeira mensagem, ou recomeçou); [late]:
 * chegou depois de mensagens mais recentes; [parallel]: era de uma conversa que o contacto começou ao
 * mesmo tempo que tu e que não ficou (a resposta segue na que ficou); [answering]: no poema, o desafio
 * para responder em desgarrada. [until] (1.15): até quando quem a escreveu a deixa mostrar (milissegundos
 * do relógio), ou null; [expired]: esse prazo já passou, e o texto não vem (a chave dela já se apagou).
 */
data class ChatMessage(
    val text: String,
    val contactFpr: String,
    val myFpr: String,
    val started: Boolean,
    val late: Boolean,
    val parallel: Boolean,
    val answering: String?,
    /** 1: só o código (até à 1.8); 2: ligada também às chaves PGP dos dois (1.9). */
    val version: Int = 1,
    val until: Long? = null,
    val expired: Boolean = false,
)

/**
 * A conversa privada da versão 2 precisa da palavra-passe da tua chave [myFpr] (para começar, para
 * abrir o começo do contacto ou a primeira resposta dele). A app pede-a e chama outra vez com ela.
 * [starting]: és tu a começar (a escrever), senão estás a abrir.
 */
class ChatKeyNeeded(val contact: String, val myFpr: String, val starting: Boolean) :
    PgpError("A conversa privada precisa da palavra-passe da tua chave para esta mensagem.")

/** Como está a conversa privada com um contacto ([Vault.chatInfo]). */
data class ChatInfo(
    /** A versão da conversa guardada (1 ou 2), ou null se não há conversa. */
    val version: Int?,
    /** O contacto já mandou uma mensagem da versão 2: os começos da versão 1 dele são recusados. */
    val pinned: Boolean,
    /** As duas chaves têm subchaves Curve25519 válidas: a próxima conversa começa na versão 2. */
    val v2: Boolean,
)

/** Algarismos de confirmação de um código secreto acabado de combinar. */
data class CodeCheck(
    /** Por cada chave tua (impressão digital): os algarismos que o contacto também tem de ver. */
    val digits: Map<String, String>,
    /** Os algarismos que uma versão antiga da app (até à 1.4.5) mostraria com a mesma frase. */
    val oldDigits: String,
)

/**
 * Um ficheiro do cofre que não foi possível ler ou avaliar. Se o ficheiro se leu mas a chave não
 * pôde ser avaliada (p. ex. relógio do telemóvel errado), [readable] traz a chave para backup.
 */
data class BrokenEntry(val name: String, val isPrivateKey: Boolean, val reason: String, val readable: PGPSecretKeyRing? = null)

/** Resultado de importar chaves públicas: as novas e as recusadas (com o motivo). */
data class ImportResult(val added: List<String>, val updated: Int, val rejected: List<String>)

/** Fotografia do cofre para a interface mostrar sem voltar a ler os ficheiros. */
data class Snapshot(
    val myKeys: List<MyKey>,
    val contacts: List<Contact>,
    val broken: List<BrokenEntry>,
    val notes: List<Note> = emptyList(),
)

/**
 * Uma nota guardada no cofre. O texto está encriptado (OpenPGP) para as tuas chaves; a [label]
 * é só para a reconheceres na lista e NÃO está protegida pela palavra-passe.
 */
data class Note(val id: String, val saved: java.util.Date, val label: String)

/** [Decoy] (1.13): o PIN de isco, que abre a app no modo isco (ver [Vault.setDecoy]). */
enum class PinResult { Ok, Panic, Wrong, Decoy }

/** O que um backup completo acrescentou ao cofre (o que já existia não conta). */
data class RestoreResult(val keys: Int, val contacts: Int, val notes: Int, val codes: Int)

/** O que um backup completo tem, visto sem o restaurar ([Vault.inspectBackup]): as chaves pelo nome e quantos do resto. */
data class BackupContents(val keys: List<String>, val contacts: Int, val codes: Int, val notes: Int)

/**
 * As tuas chaves privadas e as chaves públicas dos destinatários. Só deixa encriptar
 * para destinatários cuja impressão digital confirmaste ([setVerified]).
 *
 * Um ficheiro estragado nunca impede o acesso aos outros: aparece em [Snapshot.broken].
 * Todos os métodos são sincronizados; os dados lidos ficam em memória.
 */
class Vault(private val store: Store) {
    private val cache = HashMap<String, ByteArray>()
    /** Preferências privadas em memória (ver [prefs]); têm bloqueio próprio, curto. */
    private val prefsLock = Any()
    private var prefs: Map<String, String>? = null

    @Synchronized
    fun snapshot(): Snapshot {
        val broken = mutableListOf<BrokenEntry>()
        val verified = try {
            verified()
        } catch (e: StoreLockedException) {
            throw e
        } catch (e: Exception) {
            broken += BrokenEntry(VERIFIED, false, "Lista de contactos verificados ilegível; todos ficam por verificar.")
            emptySet()
        }
        val myKeys = names().filter { it.startsWith(SEC) }.mapNotNull { name ->
            var ring: PGPSecretKeyRing? = null
            try {
                ring = PGPainless.readKeyRing().secretKeyRing(load(name) ?: return@mapNotNull null)
                    ?: throw PgpError("vazio")
                MyKey(ring, Pgp.info(ring))
            } catch (e: StoreLockedException) {
                throw e
            } catch (e: Exception) {
                broken += if (ring != null) {
                    BrokenEntry(name, true, "A chave lê-se, mas não pode ser usada agora: ${reason(e)} Confirma a data e a hora do telemóvel.", ring)
                } else {
                    BrokenEntry(name, true, reason(e))
                }
                null
            }
        }
        val mine = myKeys.map { it.info.fingerprint }.toSet()
        val myNames = myKeys.associate { it.info.fingerprint to it.info.userId }
        val contacts = names().filter { it.startsWith(PUB) }.mapNotNull { name ->
            try {
                val cert = PGPainless.readKeyRing().publicKeyRing(load(name) ?: return@mapNotNull null)
                    ?: throw PgpError("vazio")
                val info = Pgp.info(cert)
                if (info.fingerprint in mine) return@mapNotNull null
                val pairs = orNull { pairs(info.fingerprint) }
                val check = when {
                    pairs != null && pairs.size == 1 -> Disguise.checkDigits(pairs.values.single())
                    pairs != null -> pairs.entries.joinToString("; ") { (fpr, s) -> "${Disguise.checkDigits(s)} (${myNames[fpr] ?: fpr.takeLast(16)})" }
                    else -> orNull { code(info.fingerprint) }?.let(Disguise::checkDigits)
                }
                Contact(cert, info, info.fingerprint in verified, check, codeIsOld = pairs == null && check != null)
            } catch (e: StoreLockedException) {
                throw e
            } catch (e: Exception) {
                broken += BrokenEntry(name, false, reason(e))
                null
            }
        }
        val notes = names().filter { it.startsWith(NOTE) }.mapNotNull { name ->
            try {
                val (millis, label) = String(load(name) ?: return@mapNotNull null, Charsets.UTF_8).split("\n", limit = 3)
                Note(name.removePrefix(NOTE), java.util.Date(millis.toLong()), label)
            } catch (e: StoreLockedException) {
                throw e
            } catch (e: Exception) {
                broken += BrokenEntry(name, false, "Nota ilegível.")
                null
            }
        }.sortedByDescending { it.saved }
        prefs() // fica em memória: a interface lê-as sem tocar no armazenamento
        return Snapshot(myKeys, contacts, broken, notes)
    }

    fun myKeys(): List<PGPSecretKeyRing> = snapshot().myKeys.map { it.ring }

    fun myKey(fingerprint: String): PGPSecretKeyRing =
        snapshot().myKeys.firstOrNull { it.info.fingerprint == fingerprint }?.ring ?: throw PgpError("Chave não encontrada.")

    fun contacts(): List<Contact> = snapshot().contacts

    @Synchronized
    fun addMyKey(key: PGPSecretKeyRing) {
        Pgp.info(key)
        if (!Pgp.isProtected(key)) throw PgpError("Recuso guardar uma chave privada sem palavra-passe.")
        if (!Pgp.hasUsableSecret(key)) throw PgpError("Esta chave não contém a parte privada.")
        val fpr = Pgp.fingerprint(key)
        save(SEC + fpr, key.encoded)
        // Se a tinhas como destinatário, passa a ser tua.
        remove(PUB + fpr)
        setVerified(fpr, false)
    }

    @Synchronized
    fun deleteMyKey(fingerprint: String) {
        remove(SEC + fingerprint)
        forgetPrefs(fingerprint)
    }

    /**
     * Importa (ou atualiza) chaves públicas, uma a uma: as que não servem são recusadas com o
     * motivo, sem impedir as outras. As tuas próprias chaves são ignoradas. Uma chave nova tem
     * de ser válida e servir para encriptar; uma atualização é aceite mesmo que revogue a chave
     * (para saberes disso).
     */
    @Synchronized
    fun importContacts(certs: List<PGPPublicKeyRing>): ImportResult {
        val mine = snapshot().myKeys.map { it.info.fingerprint }.toSet()
        val added = mutableListOf<String>()
        val rejected = mutableListOf<String>()
        var updated = 0
        for (cert in certs) {
            val fpr = Pgp.fingerprint(cert)
            if (fpr in mine) continue
            try {
                val old = try {
                    load(PUB + fpr)?.let { PGPainless.readKeyRing().publicKeyRing(it) }
                } catch (e: StoreLockedException) {
                    throw e
                } catch (e: Exception) {
                    null // ficheiro estragado: substitui-se pela chave nova
                }
                val result = if (old != null) {
                    Pgp.cleanCertificate(PGPainless.mergeCertificate(old, cert), requireUsable = false)
                } else {
                    Pgp.cleanCertificate(cert, requireUsable = true)
                }
                save(PUB + fpr, result.encoded)
                if (old == null) added += fpr else updated++
            } catch (e: PgpError) {
                rejected += "${fpr.takeLast(16)}: ${e.message}"
            }
        }
        if (added.isEmpty() && updated == 0 && rejected.isNotEmpty()) throw PgpError(rejected.joinToString("\n"))
        return ImportResult(added, updated, rejected)
    }

    /** O que uma atualização mudou: a chave antes e depois, e se o ficheiro trazia alguma coisa nova. */
    data class Atualizacao(val antes: KeyInfo, val depois: KeyInfo, val guardada: Boolean)

    /**
     * Ponto 15 (1.10): atualiza a chave de UM contacto com um ficheiro (p. ex. o .asc que o
     * navegador descarregou do keys.openpgp.org). Só aceita a MESMA chave, com a mesma impressão
     * digital: uma atualização pode prolongar a validade, trazer subchaves ou assinaturas novas do
     * próprio dono, ou revogar, mas nunca trocar a chave por outra. As outras chaves do ficheiro
     * são ignoradas (não entram como contactos novos), e uma cópia mais velha não desfaz nada:
     * junta-se à que já está.
     */
    @Synchronized
    fun atualizarContacto(fingerprint: String, certs: List<PGPPublicKeyRing>): Atualizacao {
        val guardado = load(PUB + fingerprint) ?: throw PgpError("Este contacto já não existe.")
        val antes = PGPainless.readKeyRing().publicKeyRing(guardado)
            ?: throw PgpError("A chave guardada deste contacto está estragada: importa-a de novo.")
        val nova = certs.firstOrNull { Pgp.fingerprint(it) == fingerprint }
            ?: throw PgpError(
                "Este ficheiro não traz a chave deste contacto: a impressão digital não é a mesma. Uma atualização só pode " +
                    "prolongar ou revogar a MESMA chave; uma chave diferente nunca a substitui (se a pessoa mudou de chave, " +
                    "importa a nova como um contacto novo e confirma a impressão digital com ela)."
            )
        val depois = Pgp.cleanCertificate(PGPainless.mergeCertificate(antes, nova), requireUsable = false)
        val mudou = !depois.encoded.contentEquals(antes.encoded)
        if (mudou) save(PUB + fingerprint, depois.encoded)
        return Atualizacao(Pgp.info(antes), Pgp.info(depois), mudou)
    }

    /**
     * Ponto 14 (1.10): a chave do CERT.PT que vem com a app. Se já estiver nos contactos, junta-lhe
     * a cópia desta versão da app (é a mesma chave: só pode prolongar ou revogar). Se não estiver,
     * só a junta com [juntar] (a app pede isso uma vez; se a pessoa a apagar, não volta sozinha).
     * Devolve true se a juntou agora. Não a marca como verificada: a impressão digital confirma-se
     * à parte, como a de qualquer contacto.
     */
    @Synchronized
    fun certPt(juntar: Boolean): Boolean {
        val chave = CertPt.chave()
        if (load(PUB + CertPt.FINGERPRINT) != null) {
            atualizarContacto(CertPt.FINGERPRINT, listOf(chave))
            return false
        }
        if (!juntar) return false
        return CertPt.FINGERPRINT in importContacts(listOf(chave)).added
    }

    /**
     * Ponto 14 (1.10): o CERT.PT nesta [versao] da app. A app chama-a ao abrir o cofre e depois de
     * cada mudança. Num cofre sem chaves tuas não faz nada nem escreve nada: o PIN de pânico deixa o
     * cofre vazio e assim fica. Na primeira vez com uma chave tua, junta o CERT.PT aos contactos; numa
     * versão nova da app, só junta a cópia nova à que lá estiver (se a apagaste, não volta). A marca
     * fica nas preferências do cofre, que não vão nos backups: depois de restaurar um backup noutro
     * telemóvel, o CERT.PT volta a entrar uma vez. Devolve true se o juntou agora.
     */
    @Synchronized
    fun certPtNestaVersao(versao: String): Boolean {
        val feita = prefs()[PREF_CERTPT]
        if (feita == versao || names().none { it.startsWith(SEC) }) return false
        val juntou = certPt(juntar = feita == null)
        setPrefs(mapOf(PREF_CERTPT to versao))
        return juntou
    }

    @Synchronized
    fun deleteContact(fingerprint: String) {
        remove(PUB + fingerprint)
        remove(CODE + fingerprint)
        remove(PAIR + fingerprint)
        remove(CHAT + fingerprint)
        remove(CHAT2 + fingerprint)
        setVerified(fingerprint, false)
        forgetPrefs(fingerprint)
    }

    @Synchronized
    fun setVerified(fingerprint: String, verified: Boolean) {
        val set = try { verified().toMutableSet() } catch (e: StoreLockedException) { throw e } catch (e: Exception) { mutableSetOf() }
        val changed = if (verified) set.add(fingerprint) else set.remove(fingerprint)
        if (changed) save(VERIFIED, set.sorted().joinToString("\n").toByteArray())
    }

    /**
     * Guarda o código secreto combinado com um contacto (ver [Disguise]). Fica guardada só a chave
     * derivada da frase, não a frase: uma por cada chave tua (versão 2, com as impressões digitais
     * das duas chaves no sal) e a da versão antiga, só para continuares a ler as mensagens antigas
     * que tenham vindo com a mesma frase. Devolve os algarismos de confirmação.
     *
     * Não é preciso nenhum interruptor "o outro já atualizou": ao combinarem o código, os
     * algarismos só coincidem se as duas apps forem da 1.4.6 ou mais recentes (uma antiga mostra os
     * [CodeCheck.oldDigits]).
     */
    fun setCode(fingerprint: String, code: CharArray): CodeCheck {
        val snap = snapshot()
        if (snap.contacts.none { it.info.fingerprint == fingerprint }) throw PgpError("Destinatário desconhecido.")
        val mine = snap.myKeys.map { it.info.fingerprint }
        if (mine.isEmpty()) throw PgpError("Cria primeiro a tua chave: o código secreto fica ligado a ela e à do contacto.")
        // Lento (scrypt): fora do bloqueio do cofre.
        val old = Disguise.deriveSecret(code)
        val pairs = mine.associateWith { Disguise.deriveSecret(code, it, fingerprint) }
        synchronized(this) {
            val now = snapshot()
            if (now.contacts.none { it.info.fingerprint == fingerprint }) throw PgpError("Destinatário desconhecido.")
            // A mesma frase com dois contactos: quem a sabe (um deles) consegue fechar mensagens com o
            // código do outro e a app dizia que vinham do outro. Cada contacto tem a sua frase.
            val other = now.contacts.firstOrNull { c ->
                c.info.fingerprint != fingerprint && code(c.info.fingerprint)?.let { java.security.MessageDigest.isEqual(it, old) } == true
            }
            if (other != null) {
                throw PgpError(
                    "Esta frase já é o código secreto com ${other.info.userId}. Usa uma frase diferente para cada contacto: " +
                        "quem sabe a frase consegue fazer-se passar por qualquer pessoa com quem a combinaste.",
                )
            }
            save(CODE + fingerprint, old)
            save(PAIR + fingerprint, encodePairs(pairs))
            // Um código novo começa uma conversa privada nova (a antiga era do código anterior).
            remove(CHAT + fingerprint)
        }
        return CodeCheck(pairs.mapValues { Disguise.checkDigits(it.value) }, Disguise.checkDigits(old))
    }

    @Synchronized
    fun clearCode(fingerprint: String) {
        remove(CODE + fingerprint)
        remove(PAIR + fingerprint)
        remove(CHAT + fingerprint)
    }

    /** O código da versão antiga (sal igual para todos), combinado antes da 1.4.6 ou guardado para ler o que veio com ele. */
    private fun code(fingerprint: String): ByteArray? = load(CODE + fingerprint)?.takeIf { it.size == 32 }

    /** Os códigos da versão 2 com um contacto: impressão digital de cada chave tua -> chave derivada. */
    private fun pairs(fingerprint: String): Map<String, ByteArray>? = load(PAIR + fingerprint)?.let(::decodePairs)

    /** A chave do código secreto para enviar a [contact] com a tua chave [myFpr]. */
    private fun sendSecret(contact: String, myFpr: String?): ByteArray {
        val pairs = pairs(contact) ?: return code(contact) ?: throw PgpError("Não há código secreto combinado com este contacto.")
        return pairs[myFpr ?: pairs.keys.singleOrNull()] ?: throw PgpError(
            "O código secreto com este contacto foi combinado quando ainda não tinhas esta chave. " +
                "Combinem-no de novo (pode ser a mesma frase), ou escolhe em \"De:\" a chave com que o combinaste."
        )
    }

    /**
     * Disfarça um texto PGP (mensagem ou chave). Com [codeFpr], usa o código secreto combinado
     * com esse contacto em vez da chave fixa da app.
     */
    @Synchronized
    fun disguise(armored: String, words: Boolean, codeFpr: String? = null): String =
        disguise(armored, if (words) Disguise.Style.Words else Disguise.Style.Code, codeFpr)

    /**
     * [decoyArmored] (1.13): a mensagem isco, já encriptada para as mesmas chaves; só com código secreto.
     * [myFpr]: a tua chave que envia (com várias chaves, escolhe o código combinado com ela). [contactFpr]: a
     * quem vai (se for só uma pessoa); na conversa (1.12), o par dá os amigos, a família e o animal, iguais
     * nos dois telemóveis.
     */
    @Synchronized
    fun disguise(
        armored: String, style: Disguise.Style, codeFpr: String? = null, myFpr: String? = null, answering: String? = null,
        contactFpr: String? = null, decoyArmored: String? = null,
    ): String {
        val secret = codeFpr?.let { sendSecret(it, myFpr) }
        val outro = codeFpr ?: contactFpr
        val par = if (myFpr != null && outro != null) Disguise.Par(myFpr, outro) else null
        // 1.13: com [decoyArmored], a mensagem isco vai no mesmo texto (ver Disguise.hideWithDecoy).
        if (decoyArmored != null) {
            secret ?: throw PgpError("A mensagem isco precisa do código secreto com esse contacto.")
            return Disguise.hideWithDecoy(Pgp.dearmor(armored), Pgp.dearmor(decoyArmored), style, secret, answering, par)
        }
        return Disguise.hide(Pgp.dearmor(armored), style, secret, answering, par)
    }

    /**
     * Se [text] for um texto disfarçado (com a chave da app ou com o código secreto de um
     * contacto), devolve-o como PGP normal; caso contrário devolve null.
     */
    @Synchronized
    fun reveal(text: String): Revealed? {
        class Code(val contact: String, val secret: ByteArray, val old: Boolean)
        val names = names()
        // Primeiro os códigos da versão 2; depois os antigos, para o que veio de apps antigas.
        val codes = names.filter { it.startsWith(PAIR) }.flatMap { n ->
            val fpr = n.removePrefix(PAIR)
            orNull { pairs(fpr) }.orEmpty().values.map { Code(fpr, it, old = false) }
        } + names.filter { it.startsWith(CODE) }.mapNotNull { n ->
            val fpr = n.removePrefix(CODE)
            orNull { code(fpr) }?.let { Code(fpr, it, old = true) }
        }
        val opened = Disguise.unseal(text, codes.map { it.secret }) ?: return null
        val armored = runCatching { Pgp.ensureArmored(opened.pgp) }.getOrNull() ?: return null
        val c = codes.getOrNull(opened.secret)
        return Revealed(armored, c?.contact, oldCode = c?.old == true, answering = opened.answering)
    }

    // ------------------------------------------------------------------ conversa privada (1.8)

    /**
     * Se há conversa privada possível com [contact] usando a tua chave [myFpr]: precisa de um
     * código secreto combinado com ele desde a 1.4.6 (com as impressões digitais das duas chaves).
     */
    @Synchronized
    fun canChat(contact: String, myFpr: String?): Boolean = orNull { chatSecret(contact, myFpr) } != null

    private fun chatSecret(contact: String, myFpr: String?): ByteArray = chatPair(contact, myFpr).second

    /** A tua chave que fala com [contact] (a de [myFpr], ou a única com código) e o segredo do par. */
    private fun chatPair(contact: String, myFpr: String?): Pair<String, ByteArray> {
        val pairs = pairs(contact) ?: throw PgpError(
            "A conversa privada precisa de um código secreto combinado com este contacto (na versão 1.4.6 ou mais recente).",
        )
        val me = myFpr ?: pairs.keys.singleOrNull()
        val secret = me?.let { pairs[it] } ?: throw PgpError(
            "O código secreto com este contacto foi combinado com outra chave tua. Escolhe-a em \"De:\", ou combinem o código de novo.",
        )
        return me to secret
    }

    /** A chave pública guardada de [contact], ou null. */
    private fun contactCert(contact: String): PGPPublicKeyRing? =
        orNull { load(PUB + contact) }?.let { runCatching { PGPainless.readKeyRing().publicKeyRing(it) }.getOrNull() }

    /** A tua chave privada [fpr] (ainda fechada), ou null. */
    private fun secretRing(fpr: String): PGPSecretKeyRing? =
        orNull { load(SEC + fpr) }?.let { runCatching { PGPainless.readKeyRing().secretKeyRing(it) }.getOrNull() }

    /**
     * Versão 2 possível com [contact]: a tua chave [me] e a dele têm subchaves de encriptação
     * Curve25519 válidas agora (não expiradas nem revogadas). Com RSA, ou com uma chave expirada,
     * a conversa fica na versão 1.
     */
    private fun chatV2(contact: String, me: String): Boolean =
        secretRing(me)?.let { Pgp.x25519Publics(it).isNotEmpty() } == true &&
            contactCert(contact)?.let { Pgp.x25519Publics(it).isNotEmpty() } == true

    /** As chaves estáticas para a conversa com [contact]: as tuas privadas (abertas com [passphrase]) e as públicas dele. */
    private fun chatStatics(contact: String, me: String, passphrase: CharArray): ConversaPrivada.Estaticas {
        val ring = secretRing(me) ?: throw PgpError("Chave não encontrada.")
        val minhas = Pgp.x25519Privates(ring, passphrase)
        if (minhas.isEmpty()) {
            throw PgpError("A tua chave não tem nenhuma subchave Curve25519 que esta palavra-passe abra: a conversa privada da versão 2 não a pode usar.")
        }
        return ConversaPrivada.Estaticas(minhas, contactCert(contact)?.let { Pgp.x25519Publics(it) }.orEmpty())
    }

    /** O contacto já mandou uma mensagem da versão 2 (ver [chatReceive]). */
    private fun pinned(contact: String): Boolean = orNull { load(CHAT2 + contact) } != null

    /**
     * A conversa guardada em [name], já sem as chaves saltadas fora de prazo (ponto 12), ou null. Se
     * mudou (saíram chaves) ou era um estado da 1.8 (as saltadas dele ganham a data de agora), fica
     * logo guardada assim: o prazo conta a partir da primeira vez que a 1.9 a lê, e não recomeça de
     * cada vez que é lida.
     */
    private fun loadChat(name: String, agora: Long): ConversaPrivada.Estado? {
        val bytes = orNull { load(name) } ?: return null
        val estado = ConversaPrivada.Estado.decode(bytes, agora) ?: return null
        if (ConversaPrivada.purge(estado, agora) || ConversaPrivada.Estado.antigo(bytes)) save(name, estado.encode())
        return estado
    }

    /** A conversa guardada com [contact] para este código (ver [loadChat]), ou null. */
    private fun chatState(contact: String, secret: ByteArray, agora: Long): ConversaPrivada.Estado? =
        loadChat(CHAT + contact, agora)?.takeIf { ConversaPrivada.belongs(it, secret) }

    /**
     * Escreve [text] na conversa privada com [contact] ([ConversaPrivada]): sem PGP, com uma chave nova
     * em cada mensagem, fechada com o código secreto do par e escrita em poema ou código ([style]).
     * Se ainda não há conversa (ou o código mudou), começa uma. O estado novo fica guardado ANTES de
     * a mensagem sair daqui: uma chave de mensagem nunca serve duas vezes.
     *
     * 1.9: se as duas chaves forem Curve25519 e válidas, a conversa nova é da versão 2 (ligada às
     * chaves PGP): começá-la precisa da tua palavra-passe ([passphrase]); sem ela, [ChatKeyNeeded].
     * Uma conversa da versão 1 que tu começaste recomeça na versão 2 (a do contacto continua na 1,
     * para quem ainda tem a 1.8 a poder abrir).
     *
     * 1.15: [until] é até quando a app do contacto mostra a mensagem (milissegundos do relógio), ou null
     * sem prazo. Com prazo, só a 1.15 ou mais recente a abre.
     */
    @Synchronized
    fun chatSend(
        contact: String, myFpr: String?, text: String, style: Disguise.Style, answering: String? = null, passphrase: CharArray? = null,
        until: Long? = null,
    ): String {
        val (me, secret) = chatPair(contact, myFpr)
        val agora = ConversaPrivada.relogio()
        val v2 = chatV2(contact, me)
        val estado = chatState(contact, secret, agora)?.takeUnless { it.versao == 1 && it.mine && v2 }
            ?: if (v2) {
                val pp = passphrase ?: throw ChatKeyNeeded(contact, me, starting = true)
                val st = chatStatics(contact, me, pp)
                // A preferida das tuas que ainda vale (as expiradas só servem para abrir) e a mais recente dele.
                val validas = secretRing(me)?.let { Pgp.x25519Publics(it) }.orEmpty()
                val eu = st.minhas.firstOrNull { k -> validas.any { it.contentEquals(k.generatePublicKey().encoded) } }
                    ?: throw PgpError("A tua chave não tem nenhuma subchave Curve25519 válida que esta palavra-passe abra.")
                ConversaPrivada.startV2(secret, eu, st.dele.first())
            } else {
                if (pinned(contact)) {
                    throw PgpError(
                        "Este contacto já usa a conversa privada ligada às chaves PGP, mas agora uma das chaves (a tua ou a dele) " +
                            "expirou ou foi revogada. Prolonguem a validade (☰ > As minhas chaves > Mais opções) e troquem as chaves " +
                            "atualizadas: a conversa só com o código não volta a ser aceite.",
                    )
                }
                ConversaPrivada.start(secret, contact)
            }
        val msg = ConversaPrivada.encrypt(estado, text, until)
        val out = Disguise.hideChat(msg, secret, style, answering, Disguise.Par(me, contact))
        save(CHAT + contact, estado.encode())
        return out
    }

    /**
     * Abre uma mensagem da conversa privada. Devolve null se [text] não for uma mensagem de conversa
     * de nenhum contacto com código. Se for (abre com o código de um contacto) mas não abrir na
     * conversa — já aberta, de uma conversa que já acabou, ou alterada —, dá [PgpError]: cada mensagem
     * abre uma só vez, porque a chave dela é apagada ao abrir.
     *
     * 1.9: o começo de uma conversa da versão 2, e a primeira resposta a uma que tu começaste,
     * precisam da tua palavra-passe ([passphrase]); sem ela, [ChatKeyNeeded]. Depois de abrir uma
     * mensagem da versão 2 de um contacto, os começos da versão 1 dele passam a ser recusados (só
     * podiam vir de quem sabe o código e quer voltar ao mais fraco).
     */
    @Synchronized
    fun chatReceive(text: String, passphrase: CharArray? = null): ChatMessage? {
        class Par(val contact: String, val mine: String, val secret: ByteArray)
        val pares = names().filter { it.startsWith(PAIR) }.flatMap { n ->
            val fpr = n.removePrefix(PAIR)
            orNull { pairs(fpr) }.orEmpty().map { (mine, secret) -> Par(fpr, mine, secret) }
        }
        val opened = Disguise.unsealChat(text, pares.map { it.secret }) ?: return null
        val par = pares[opened.secret]
        val agora = ConversaPrivada.relogio()
        // As saltadas fora de prazo saem do cofre já, abra esta mensagem ou não.
        val estado = loadChat(CHAT + par.contact, agora)
        val pinned = pinned(par.contact)
        val estaticas = passphrase?.let { chatStatics(par.contact, par.mine, it) }
        val aberta = try {
            ConversaPrivada.decrypt(estado, par.secret, par.mine, opened.msg, estaticas, novasV1 = !pinned)
        } catch (e: ConversaPrivada.PrecisaDaChave) {
            throw ChatKeyNeeded(par.contact, par.mine, starting = false)
        } catch (e: ConversaPrivada.ComecoAntigo) {
            throw PgpError(
                "Recusada: esta mensagem começa uma conversa privada da versão antiga (só com o código), mas este contacto já usa " +
                    "a versão ligada às chaves PGP. Quem sabe o código, mas não tem a chave do contacto, só consegue escrever assim. " +
                    "Confirma com o contacto por outro meio. (Se ele mudou para uma chave RSA, ou a dele expirou, combinem o código de novo.)",
            )
        } ?: throw PgpError(
            if (opened.msg[0].toInt() and 0x0f == 2 && estaticas != null && estaticas.dele.isEmpty()) {
                // Um começo da versão 2 precisa da chave do contacto, e a cópia guardada já não serve
                // (por exemplo, ele prolongou a validade e não voltou a mandar a chave): "já foi aberta"
                // seria falso. Encontrado ao reler o cofre na 1.9.
                "Não abre: a chave deste contacto que tens guardada já não serve (expirou ou foi revogada), e a conversa " +
                    "privada precisa dela. Pede-lhe a chave pública atualizada e importa-a. " +
                    "(Uma mensagem que já abriste também não volta a abrir.)"
            } else {
                "Esta mensagem da conversa privada já foi aberta, ou é de uma conversa que já acabou. " +
                    "Cada mensagem abre uma só vez: a chave dela foi apagada quando a abriste."
            },
        )
        // A fixação ANTES do estado: se esta escrita falhar, a mensagem ainda não está gasta e abre
        // depois. Pela ordem inversa, uma falha aqui perdia a mensagem (já aberta, mas nunca mostrada).
        // A mensagem abriu na versão 2, por isso é mesmo deste contacto (ou de quem tem o código e uma
        // das duas chaves PGP): fixar já é seguro mesmo que o estado não chegue a ser guardado.
        if (aberta.versao == 2 && !pinned) save(CHAT2 + par.contact, byteArrayOf(2))
        save(CHAT + par.contact, aberta.estado.encode())
        // 1.15: passou o prazo que o contacto marcou. A mensagem abriu, para a chave dela se apagar (o estado já
        // está guardado), mas o texto não sai do cofre.
        val passou = aberta.ate != null && agora >= aberta.ate
        return ChatMessage(
            if (passou) "" else aberta.texto, par.contact, par.mine, aberta.nova, aberta.atrasada, aberta.paralela, opened.answering, aberta.versao,
            until = aberta.ate, expired = passou,
        )
    }

    /** Como está a conversa privada com [contact] usando a tua chave [myFpr] (para a app explicar). */
    @Synchronized
    fun chatInfo(contact: String, myFpr: String?): ChatInfo {
        val me = orNull { chatPair(contact, myFpr) }?.first
        val versao = orNull { load(CHAT + contact) }?.let { ConversaPrivada.Estado.decode(it) }?.versao
        return ChatInfo(versao, pinned(contact), me != null && chatV2(contact, me))
    }

    /**
     * Ponto 12: apaga de todas as conversas guardadas as chaves saltadas com 7 dias ou mais. A app
     * chama-o ao abrir o cofre; cada envio e cada mensagem recebida fazem o mesmo à sua conversa.
     * Devolve quantas chaves apagou.
     */
    @Synchronized
    fun purgeChats(agora: Long = ConversaPrivada.relogio()): Int {
        var apagadas = 0
        for (name in names().filter { it.startsWith(CHAT) && !it.startsWith(CHAT2) }) {
            val antes = orNull { load(name) }?.let { ConversaPrivada.Estado.decode(it, agora) }?.skipped?.size ?: continue
            apagadas += antes - (loadChat(name, agora)?.skipped?.size ?: antes)
        }
        return apagadas
    }

    /** Apaga a conversa privada com [contact] (as chaves atuais): a próxima mensagem começa uma nova. */
    @Synchronized
    fun endChat(contact: String) = remove(CHAT + contact)

    /** Se há uma conversa privada guardada com [contact]. */
    @Synchronized
    fun hasChat(contact: String): Boolean = CHAT + contact in names()

    /** Texto recebido → PGP normal, com uma explicação útil quando não se reconhece. */
    private fun normalize(text: String): Revealed {
        reveal(text)?.let { return it }
        if ("-----BEGIN PGP" !in text) {
            throw PgpError(
                "Não reconheço esta mensagem. Se foi enviada com código secreto, confirma que tens nesse contacto " +
                    "o mesmo código que o remetente (os algarismos de confirmação têm de ser iguais)."
            )
        }
        return Revealed(text, null)
    }

    // ------------------------------------------------------------------ notas

    /**
     * Guarda uma nota encriptada para todas as tuas chaves utilizáveis (não precisa de palavra-passe
     * para guardar; só para ler). Com [id], substitui essa nota. Devolve o id.
     */
    @Synchronized
    fun saveNote(id: String?, label: String, text: String): String {
        if (text.isBlank()) throw PgpError("Escreve primeiro a nota.")
        val mine = snapshot().myKeys.filter { it.info.canEncrypt }.map { Pgp.certificateOf(it.ring) }
        if (mine.isEmpty()) throw PgpError("Precisas de uma chave tua válida para guardar notas (separador Chaves).")
        val noteId = id ?: ByteArray(20).also { java.security.SecureRandom().nextBytes(it) }.joinToString("") { "%02X".format(it) }
        if (!Regex("[0-9A-F]{40}").matches(noteId)) throw PgpError("Nota desconhecida.")
        val clean = Pgp.displayName(label.ifBlank { "Nota" })
        val armored = Pgp.encrypt(text, mine, null, null)
        synchronized(this) { save(NOTE + noteId, "${System.currentTimeMillis()}\n$clean\n$armored".toByteArray(Charsets.UTF_8)) }
        return noteId
    }

    /** Desencripta o texto de uma nota. */
    fun readNote(id: String, passphrase: CharArray): String {
        val armored = synchronized(this) {
            String(load(NOTE + id) ?: throw PgpError("Nota desconhecida."), Charsets.UTF_8).split("\n", limit = 3).getOrNull(2)
        } ?: throw PgpError("Nota ilegível.")
        val myKeys = snapshot().myKeys.map { it.ring }
        return Pgp.decrypt(armored, myKeys, passphrase, myKeys.map { Pgp.certificateOf(it) }).text
    }

    @Synchronized
    fun deleteNote(id: String) = remove(NOTE + id)

    // ------------------------------------------------------------------ PIN da app

    @Synchronized
    fun hasPin(): Boolean = load(PIN) != null

    @Synchronized
    fun hasPanicPin(): Boolean = load(PANIC) != null

    @Synchronized
    fun hasDecoyPin(): Boolean = load(ISCO) != null

    /** Define o PIN que abre a app. Não pode ser igual ao PIN de pânico nem ao de isco. */
    fun setPin(pin: CharArray) {
        if (matches(PANIC, pin)) throw PgpError("O PIN da app tem de ser diferente do PIN de pânico.")
        if (matches(ISCO, pin)) throw PgpError("O PIN da app tem de ser diferente do PIN de isco.")
        val hash = Lock.hash(pin)
        synchronized(this) { save(PIN, hash) }
    }

    /** Define o PIN de pânico (ver [checkPin]). Só com PIN da app definido, e diferente dele. */
    fun setPanicPin(pin: CharArray) {
        if (!hasPin()) throw PgpError("Define primeiro o PIN da app.")
        if (matches(PIN, pin)) throw PgpError("O PIN de pânico tem de ser diferente do PIN da app.")
        if (matches(ISCO, pin)) throw PgpError("O PIN de pânico tem de ser diferente do PIN de isco.")
        val hash = Lock.hash(pin)
        synchronized(this) { save(PANIC, hash) }
    }

    /** Define o PIN de isco (ver [setDecoy]). Só com PIN da app definido, e diferente dele e do de pânico. */
    fun setDecoyPin(pin: CharArray) {
        if (!hasPin()) throw PgpError("Define primeiro o PIN da app.")
        if (matches(PIN, pin)) throw PgpError("O PIN de isco tem de ser diferente do PIN da app.")
        if (matches(PANIC, pin)) throw PgpError("O PIN de isco tem de ser diferente do PIN de pânico.")
        val hash = Lock.hash(pin)
        synchronized(this) { save(ISCO, hash) }
    }

    /** Tira o PIN da app (e, com ele, o de pânico e o de isco). */
    @Synchronized
    fun clearPin() { remove(PIN); remove(PANIC); remove(ISCO) }

    @Synchronized
    fun clearPanicPin() = remove(PANIC)

    @Synchronized
    fun clearDecoyPin() = remove(ISCO)

    /**
     * Confere um PIN escrito no ecrã de bloqueio. [PinResult.Panic] quer dizer que foi escrito o
     * PIN de pânico: quem chama deve apagar tudo ([wipe] e a chave do armazenamento).
     */
    fun checkPin(pin: CharArray): PinResult {
        // Confere sempre os três, para o tempo de resposta não denunciar qual foi. Com os PINs que estão
        // guardados, também no modo isco: o PIN da app verdadeiro tem de o conseguir fechar.
        val ok = matchesReal(PIN, pin)
        val panic = matchesReal(PANIC, pin)
        // No modo isco, o PIN que se definiu nesse modo (só em memória) também entra, e fica-se no modo isco.
        val isco = matchesReal(ISCO, pin) || (decoy && matches(PIN, pin))
        return when { panic -> PinResult.Panic; ok -> PinResult.Ok; isco -> PinResult.Decoy; else -> PinResult.Wrong }
    }

    /** O PIN atual, antes de mudar ou tirar o bloqueio. No modo isco, o PIN de isco faz de PIN da app. */
    fun confirmPin(pin: CharArray): Boolean = matches(PIN, pin)

    private fun matches(name: String, pin: CharArray): Boolean {
        val stored = synchronized(this) { load(name) }
        return Lock.matches(stored, pin)
    }

    private fun matchesReal(name: String, pin: CharArray): Boolean {
        val stored = synchronized(this) { loadReal(name) }
        return Lock.matches(stored, pin)
    }

    // ------------------------------------------------------------------ modo isco (1.13)

    /**
     * Modo isco (1.13, ponto 18, proposta 5): a app abriu com o PIN de isco. Enquanto durar, os códigos
     * secretos, as conversas privadas, as notas e os PINs passam para uma camada só em memória, que começa
     * vazia, com o PIN de isco no lugar do PIN da app. Os disfarces só abrem com a chave da app (é a da
     * mensagem isco), e nada do que se mudar nesse modo toca no que está guardado. As chaves e os
     * contactos são os mesmos.
     */
    @Volatile
    var decoy: Boolean = false
        private set

    private val overlay = HashMap<String, ByteArray>()

    /** Liga ou desliga o modo isco. A camada de memória começa sempre vazia; sem PIN de isco guardado, não liga. */
    @Synchronized
    fun setDecoy(on: Boolean) {
        overlay.clear()
        decoy = false
        if (!on) return
        val isco = loadReal(ISCO) ?: return
        overlay[PIN] = isco
        decoy = true
    }

    private fun hidden(name: String): Boolean =
        decoy && (name == PIN || name == PANIC || name == ISCO || ESCONDIDOS.any { name.startsWith(it) })

    /** Os nomes do cofre, como se veem agora: no modo isco, sem os escondidos e com os da camada de memória. */
    private fun names(): List<String> = if (!decoy) store.names() else store.names().filterNot(::hidden) + overlay.keys

    /** Apaga TUDO o que está no cofre: chaves, contactos, códigos, notas, PINs e preferências. Não há volta. */
    @Synchronized
    fun wipe() {
        cache.clear()
        overlay.clear()
        decoy = false
        synchronized(prefsLock) {
            store.names().forEach { store.delete(it) }
            prefs = null
        }
    }

    // ------------------------------------------------------------------ preferências privadas

    /**
     * Preferências que dizem com quem e como comunicas: o formato usado com cada contacto, se usas
     * o código secreto, que chaves já têm backup, o formato escolhido. Ficam aqui, cifradas como o
     * resto do cofre, e não nas preferências do Android, que estão em claro no telemóvel (numa
     * extração forense mostrariam os fingerprints das pessoas a quem escreves). As que acabam em
     * "-<fingerprint>" saem quando esse contacto ou essa chave é apagado. Não vão nos backups.
     *
     * Têm um bloqueio próprio e curto, para a interface as poder ler sem esperar pelas operações
     * longas do cofre. Ficam em memória a partir do primeiro [snapshot].
     */
    fun prefs(): Map<String, String> = synchronized(prefsLock) { prefs ?: readPrefs().also { prefs = it } }

    /** Muda preferências privadas (null apaga) e guarda-as logo. */
    fun setPrefs(changes: Map<String, String?>) {
        for ((k, v) in changes) {
            require(isPrefName(k)) { "Nome de preferência inválido." }
            require(v == null || (v.isNotEmpty() && v.none { it == '\n' || it == '\r' })) { "Valor de preferência inválido." }
        }
        synchronized(prefsLock) {
            val now = prefs()
            val next = now.toMutableMap()
            for ((k, v) in changes) if (v == null) next.remove(k) else next[k] = v
            if (next == now) return
            if (next.isEmpty()) store.delete(PREFS) else store.write(PREFS, next.toSortedMap().entries.joinToString("\n") { "${it.key}=${it.value}" }.toByteArray())
            prefs = next
        }
    }

    /** Esquece as preferências ligadas a um contacto ou a uma chave tua. */
    private fun forgetPrefs(fingerprint: String) {
        val gone = prefs().keys.filter { it.endsWith("-$fingerprint") }
        if (gone.isNotEmpty()) setPrefs(gone.associateWith { null })
    }

    /** Um ficheiro estragado só faz perder preferências (o próximo [setPrefs] substitui-o). */
    private fun readPrefs(): Map<String, String> {
        val data = orNull { store.read(PREFS) } ?: return emptyMap()
        return String(data, Charsets.UTF_8).lines().mapNotNull { line ->
            val i = line.indexOf('=')
            if (i > 0 && i < line.length - 1 && isPrefName(line.substring(0, i))) line.substring(0, i) to line.substring(i + 1) else null
        }.toMap()
    }

    // ------------------------------------------------------------------ backup completo

    /**
     * Tudo o que está no cofre num só ficheiro cifrado com [passphrase] (ver [Backup]): chaves
     * privadas, contactos e verificações, códigos secretos e notas. Os PINs da app não vão: o
     * bloqueio é de cada telemóvel.
     */
    fun exportBackup(passphrase: CharArray): ByteArray {
        val entries = synchronized(this) {
            names().filter { name -> KINDS.any { name.startsWith(it) } || name == VERIFIED }
                .mapNotNull { name -> orNull { load(name) }?.let { name to it } }.toMap()
        }
        if (entries.keys.none { it.startsWith(SEC) }) throw PgpError("Ainda não tens nenhuma chave para pôr no backup.")
        return Backup.seal(entries, passphrase)
    }

    /**
     * Junta ao cofre o que vem num backup completo. Nada do que já cá está é apagado nem
     * substituído: chaves, notas e códigos que já existam ficam como estão; os contactos são
     * atualizados como numa importação normal, e a verificação e o código secreto só vêm para os
     * contactos que o backup acrescenta. Cada entrada é validada antes de entrar.
     */
    fun importBackup(data: ByteArray, passphrase: CharArray): RestoreResult {
        val entries = Backup.open(data, passphrase) // lento (Argon2id, ou scrypt nos antigos): fora do bloqueio do cofre
        synchronized(this) {
            var keys = 0
            var notes = 0
            var codes = 0
            for ((name, bytes) in entries.filterKeys { it.startsWith(SEC) }) {
                val ring = backupKey(name, bytes) ?: continue
                if (load(name) != null) continue
                if (succeeds { addMyKey(ring) }) keys++
            }
            val before = snapshot().contacts.map { it.info.fingerprint }.toSet()
            val certs = entries.filterKeys { it.startsWith(PUB) }.mapNotNull { (name, bytes) -> backupContact(name, bytes) }
            val imported = if (certs.isEmpty()) ImportResult(emptyList(), 0, emptyList())
            else orNull { importContacts(certs) } ?: ImportResult(emptyList(), 0, emptyList())
            // Verificações e códigos só para os contactos que o backup trouxe. Os que já cá estavam
            // ficam como estão: um backup de outra pessoa (ficheiro e palavra-passe dados por ela)
            // não pode marcar como verificado um contacto que tu não verificaste.
            val known = snapshot().contacts.map { it.info.fingerprint }.toSet() - before
            entries[VERIFIED]?.toString(Charsets.UTF_8)?.lines()?.filter { it in known }?.forEach { setVerified(it, true) }
            val withCode = HashSet<String>()
            for ((name, bytes) in entries) {
                val fpr = backupCode(name, bytes) ?: continue
                if (fpr in known && load(name) == null) { save(name, bytes); withCode += fpr }
            }
            codes = withCode.size
            for ((name, bytes) in entries.filterKeys { it.startsWith(NOTE) }) {
                if (backupNote(name, bytes) && load(name) == null) { save(name, bytes); notes++ }
            }
            return RestoreResult(keys, imported.added.size, notes, codes)
        }
    }

    // ------------------------------------------------------------------ assinar e ficheiros

    /** Assina um texto sem o encriptar (ver [Pgp.sign]). */
    fun sign(text: String, myFpr: String, passphrase: CharArray): String = Pgp.sign(text, myKey(myFpr), passphrase)

    /** Verifica um texto assinado e diz de quem é a assinatura. */
    fun verify(message: String): DecryptResult {
        val snap = snapshot()
        val d = Pgp.verify(message, trustOrder(snap))
        return result(d.text, d.signature, snap, null).copy(unsignedAfter = d.unsignedAfter)
    }

    /** Encripta um ficheiro para os mesmos destinatários que [encrypt] aceitaria. */
    fun encryptFile(
        input: java.io.InputStream, output: java.io.OutputStream, fileName: String?,
        recipientFprs: List<String>, myFpr: String, sign: Boolean, passphrase: CharArray?,
    ) {
        val snap = snapshot()
        val me = snap.myKeys.firstOrNull { it.info.fingerprint == myFpr }?.ring ?: throw PgpError("Chave não encontrada.")
        Pgp.encryptFile(input, output, fileName, recipients(snap, recipientFprs, myFpr), if (sign) me else null, passphrase)
    }

    /** true se o ficheiro encriptado é para uma das tuas chaves (ou tem destinatário oculto). */
    fun isFileForMe(input: java.io.InputStream): Boolean {
        val ids = Pgp.recipientKeyIds(input)
        val mine = snapshot().myKeys.flatMap { Pgp.keyIds(it.ring) }.toSet()
        return ids.any { it == 0L || it in mine }
    }

    /**
     * Desencripta um ficheiro para [output]. Em [DecryptResult.text] vem o nome original, se houver.
     * Se lançar um erro, quem chamou tem de apagar o que ficou escrito (ver [Pgp.decryptFile]).
     */
    fun decryptFile(open: () -> java.io.InputStream, output: java.io.OutputStream, passphrase: CharArray): DecryptResult {
        val snap = snapshot()
        val myKeys = snap.myKeys.map { it.ring }
        if (myKeys.isEmpty()) throw PgpError("Ainda não tens nenhuma chave privada.")
        val d = Pgp.decryptFile(open, output, myKeys, passphrase, trustOrder(snap))
        return result(d.text, d.signature, snap, null)
    }

    /** Assina um ficheiro e devolve a assinatura à parte, em texto (ver [Pgp.signDetached]). */
    fun signDetached(input: java.io.InputStream, myFpr: String, passphrase: CharArray): String =
        Pgp.signDetached(input, myKey(myFpr), passphrase)

    /** Verifica um ficheiro com a assinatura à parte e diz de quem é. */
    fun verifyDetached(open: () -> java.io.InputStream, signature: ByteArray): DecryptResult {
        val snap = snapshot()
        return result("", Pgp.verifyDetached(open, signature, trustOrder(snap)), snap, null)
    }

    // ------------------------------------------------------------------ gerir as tuas chaves

    /** Muda a palavra-passe de uma chave tua. */
    @Synchronized
    fun changePassphrase(fingerprint: String, old: CharArray, new: CharArray) {
        save(SEC + fingerprint, Pgp.changePassphrase(myKey(fingerprint), old, new).encoded)
    }

    /** Certificado de revogação de uma chave tua, para guardar à parte (não revoga nada sozinho). */
    fun revocationCertificate(fingerprint: String, passphrase: CharArray): String =
        Pgp.revocationCertificate(myKey(fingerprint), passphrase)

    /** Revoga uma chave tua de vez. Devolve a chave pública revogada, para enviar aos contactos. */
    @Synchronized
    fun revoke(fingerprint: String, passphrase: CharArray, reason: Pgp.RevokeReason): String {
        val revoked = Pgp.revoke(myKey(fingerprint), passphrase, reason)
        save(SEC + fingerprint, revoked.encoded)
        return Pgp.armor(Pgp.certificateOf(revoked))
    }

    /**
     * As tuas chaves (impressões digitais) para as quais a mensagem foi encriptada, pela ordem das
     * tuas chaves. Com destinatário oculto, são todas.
     */
    fun myKeysFor(text: String): List<String> = myKeysFor(Pgp.recipientKeyIds(normalize(text).armored))

    fun myKeysForFile(input: java.io.InputStream): List<String> = myKeysFor(Pgp.recipientKeyIds(input))

    private fun myKeysFor(ids: List<Long>): List<String> {
        val mine = snapshot().myKeys
        if (0L in ids) return mine.map { it.info.fingerprint }
        return mine.filter { k -> Pgp.keyIds(k.ring).any { it in ids } }.map { it.info.fingerprint }
    }

    /** Esquece o que estava em memória (depois de começar um cofre novo). */
    @Synchronized
    fun clearCache() {
        cache.clear()
        synchronized(prefsLock) { prefs = null }
    }

    /** A chave privada para backup, incluindo uma que se lê mas não pode ser avaliada agora. */
    fun backupRing(fingerprint: String): PGPSecretKeyRing {
        val snap = snapshot()
        return snap.myKeys.firstOrNull { it.info.fingerprint == fingerprint }?.ring
            ?: snap.broken.mapNotNull { it.readable }.firstOrNull { Pgp.fingerprint(it) == fingerprint }
            ?: throw PgpError("Chave não encontrada.")
    }

    /** Põe de lado um ficheiro ilegível (as chaves privadas nunca são destruídas). */
    @Synchronized
    fun discardBroken(name: String) {
        cache.remove(name)
        store.quarantine(name)
    }

    private fun verified(): Set<String> =
        load(VERIFIED)?.toString(Charsets.UTF_8)?.lines()?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    /**
     * Encripta para os destinatários indicados e para ti próprio, para conseguires reler o que
     * enviaste. Os destinatários podem ser contactos (têm de estar verificados) ou chaves tuas
     * (p. ex. para guardar uma nota só para ti). Assina se [sign].
     *
     * Modo compacto: com [toSelf] a false a mensagem vai só para os destinatários escolhidos (fica
     * mais curta, mas tu deixas de a conseguir reler); sem [sign] poupa-se também a assinatura.
     *
     * Com [hideRecipients] a mensagem não diz para que chaves é (ver [Pgp.encrypt]): serve para os
     * disfarces, em que quem tira a camada de fora não deve ficar a saber quem fala com quem.
     */
    fun encrypt(
        text: String, recipientFprs: List<String>, myFpr: String, sign: Boolean, passphrase: CharArray?, toSelf: Boolean = true,
        hideRecipients: Boolean = false,
    ): String {
        if (text.isEmpty()) throw PgpError("Escreve primeiro a mensagem.")
        val snap = snapshot()
        val me = snap.myKeys.firstOrNull { it.info.fingerprint == myFpr }?.ring ?: throw PgpError("Chave não encontrada.")
        return Pgp.encrypt(text, recipients(snap, recipientFprs, myFpr, toSelf), if (sign) me else null, passphrase, hideRecipients)
    }

    private fun recipients(snap: Snapshot, recipientFprs: List<String>, myFpr: String, toSelf: Boolean = true): List<PGPPublicKeyRing> {
        if (recipientFprs.isEmpty()) throw PgpError("Escolhe pelo menos um destinatário.")
        val contacts = snap.contacts.associateBy { it.info.fingerprint }
        val mine = snap.myKeys.associateBy { it.info.fingerprint }
        if (myFpr !in mine) throw PgpError("Chave não encontrada.")
        // A tua cópia vai primeiro. Sem ids, o GnuPG experimenta as cópias da última para a primeira
        // e regista como erro cada uma que não é sua: assim quem recebe abre logo a dele, sem avisos.
        return (if (toSelf) listOf(myFpr) + recipientFprs else recipientFprs).distinct().map { fpr ->
            val own = mine[fpr]
            if (own != null) {
                if (!own.info.canEncrypt) throw PgpError("A tua chave ${own.info.userId} expirou ou foi revogada.")
                return@map Pgp.certificateOf(own.ring)
            }
            val c = contacts[fpr] ?: throw PgpError("Destinatário desconhecido.")
            if (!c.verified) throw PgpError("Ainda não verificaste a chave de ${c.info.userId}.")
            if (c.info.revoked) throw PgpError("A chave de ${c.info.userId} foi REVOGADA.")
            if (!c.info.canEncrypt) throw PgpError("A chave de ${c.info.userId} expirou.")
            c.cert
        }
    }

    /** Chaves para verificar assinaturas, por ordem de confiança: as tuas, contactos verificados, os restantes. */
    private fun trustOrder(snap: Snapshot): List<PGPPublicKeyRing> =
        snap.myKeys.map { Pgp.certificateOf(it.ring) } + snap.contacts.filter { it.verified }.map { it.cert } +
            snap.contacts.filterNot { it.verified }.map { it.cert }

    private fun result(text: String, signature: SignatureStatus, snap: Snapshot, codeFpr: String?): DecryptResult {
        val signer = when (signature) {
            is SignatureStatus.Valid -> signature.fingerprint
            is SignatureStatus.Rejected -> signature.fingerprint
            else -> null
        }
        val mine = snap.myKeys.firstOrNull { it.info.fingerprint == signer }
        val contact = snap.contacts.firstOrNull { it.info.fingerprint == signer }
        return DecryptResult(
            text = text,
            signature = signature,
            signerName = mine?.info?.userId ?: contact?.info?.userId,
            signerVerified = signature is SignatureStatus.Valid && (mine != null || contact?.verified == true),
            secretCodeWith = codeFpr?.let { fpr -> snap.contacts.firstOrNull { it.info.fingerprint == fpr }?.info?.userId },
            secretCodeFpr = codeFpr?.takeIf { fpr -> snap.contacts.any { it.info.fingerprint == fpr } },
        )
    }

    /**
     * true se a mensagem foi encriptada para uma das tuas chaves (ou para um destinatário oculto).
     * Aceita mensagens normais e disfarçadas (ver [reveal]).
     */
    fun isForMe(text: String): Boolean {
        val message = normalize(text).armored
        val ids = Pgp.recipientKeyIds(message)
        val mine = snapshot().myKeys.flatMap { Pgp.keyIds(it.ring) }.toSet()
        return ids.any { it == 0L || it in mine }
    }

    /** Desencripta uma mensagem normal ou disfarçada (ver [Disguise]). */
    fun decrypt(text: String, passphrase: CharArray): DecryptResult {
        val revealed = normalize(text)
        val message = revealed.armored
        val snap = snapshot()
        val myKeys = snap.myKeys.map { it.ring }
        if (myKeys.isEmpty()) throw PgpError("Ainda não tens nenhuma chave privada.")
        if (!isForMe(message)) throw PgpError("Esta mensagem não foi encriptada para nenhuma das tuas chaves.")
        val d = Pgp.decrypt(message, myKeys, passphrase, trustOrder(snap))
        return result(d.text, d.signature, snap, revealed.codeFpr).copy(oldSecretCode = revealed.oldCode, answering = revealed.answering)
    }

    private fun load(name: String): ByteArray? {
        if (hidden(name)) return overlay[name]
        return loadReal(name)
    }

    /** O que está mesmo guardado, também no modo isco (o ecrã de bloqueio confere sempre os PINs verdadeiros). */
    private fun loadReal(name: String): ByteArray? {
        cache[name]?.let { return it }
        val data = store.read(name) ?: return null
        cache[name] = data
        return data
    }

    private fun save(name: String, data: ByteArray) {
        if (hidden(name)) {
            overlay[name] = data
            return
        }
        store.write(name, data)
        cache[name] = data
    }

    private fun remove(name: String) {
        if (hidden(name)) {
            overlay.remove(name)
            return
        }
        cache.remove(name)
        store.delete(name)
    }

    private fun reason(e: Exception) = (e as? PgpError)?.message ?: "Ficheiro ilegível (${e.javaClass.simpleName})."

    /** Como runCatching { }.getOrNull(), mas um cofre bloqueado não passa por ficheiro estragado nem por "não há". */
    private inline fun <T> orNull(block: () -> T): T? = try {
        block()
    } catch (e: StoreLockedException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private inline fun succeeds(block: () -> Unit): Boolean = orNull { block(); true } ?: false

    companion object {
        /** Preferência do cofre: a versão da app em que o CERT.PT foi visto pela última vez (1.10). */
        const val PREF_CERTPT = "certPt"
        private const val SEC = "sec-"
        private const val PUB = "pub-"
        private const val VERIFIED = "verified"
        private const val CODE = "code-"
        /** Códigos secretos da versão 2 (1.4.6), um por contacto, com uma chave derivada por cada chave tua. */
        private const val PAIR = "codepair-"
        private val PAIR_MAGIC = "RCP2".toByteArray(Charsets.US_ASCII)
        private val FPR = Regex("[0-9A-F]{40,64}")
        private const val NOTE = "note-"
        /** O estado da conversa privada com cada contacto ([ConversaPrivada]); nunca vai nos backups. */
        private const val CHAT = "chat-"
        /** 1.9: o contacto já mandou uma mensagem da versão 2 da conversa privada (não vai no backup). */
        /** A fixação na versão 2 (só letras: ver Store.NAME). Não vai no backup (não está em KINDS). */
        private const val CHAT2 = "chatfixa-"
        private const val PIN = "pin"
        private const val PANIC = "panic"
        /** 1.13: o PIN de isco. */
        private const val ISCO = "isco"
        private const val PREFS = "prefs"
        private val PREF_NAME = Regex("^[a-z][A-Za-z]*(-[0-9A-F]{40,64})?$")

        /** Nome aceite para uma preferência privada: letras, opcionalmente seguidas de "-<fingerprint>". */
        fun isPrefName(name: String) = PREF_NAME.matches(name)
        /** O que entra num backup completo (além da lista de verificados). */
        private val KINDS = listOf(SEC, PUB, CODE, PAIR, NOTE)
        /** O que o modo isco esconde (além dos três PINs): códigos, conversas privadas e notas. */
        private val ESCONDIDOS = listOf(CODE, PAIR, CHAT, CHAT2, NOTE)

        /**
         * Abre um backup completo com a palavra-passe e diz o que se restauraria, sem tocar em
         * nenhum cofre (1.7): as chaves privadas (pelo nome), os contactos, os códigos secretos e as
         * notas que passam as validações de [importBackup]. É o ensaio do restauro, para se saber se
         * o backup abre antes de ele fazer falta. Palavra-passe errada, ficheiro estragado ou que
         * não é um backup: [PgpError].
         */
        fun inspectBackup(data: ByteArray, passphrase: CharArray): BackupContents {
            val entries = Backup.open(data, passphrase)
            try {
                // As regras de addMyKey: válida, protegida por palavra-passe e com a parte privada.
                val keys = entries.mapNotNull { (n, b) -> if (n.startsWith(SEC)) backupKey(n, b) else null }
                    .mapNotNull { ring -> runCatching { Pgp.info(ring).takeIf { Pgp.isProtected(ring) && Pgp.hasUsableSecret(ring) } }.getOrNull() }
                val contacts = entries.mapNotNull { (n, b) -> if (n.startsWith(PUB)) backupContact(n, b) else null }.map { Pgp.fingerprint(it) }.toSet()
                val codes = entries.mapNotNull { (n, b) -> backupCode(n, b) }.filter { it in contacts }.toSet()
                val notes = entries.count { (n, b) -> n.startsWith(NOTE) && backupNote(n, b) }
                return BackupContents(keys.map { it.userId }, contacts.size, codes.size, notes)
            } finally {
                entries.values.forEach { it.fill(0) }
            }
        }

        /** Uma chave privada do backup, se se ler e o nome for o da impressão digital dela. */
        private fun backupKey(name: String, bytes: ByteArray): PGPSecretKeyRing? =
            runCatching { PGPainless.readKeyRing().secretKeyRing(bytes) }.getOrNull()?.takeIf { name == SEC + Pgp.fingerprint(it) }

        /** Um contacto do backup, se se ler e o nome for o da impressão digital dele. */
        private fun backupContact(name: String, bytes: ByteArray): PGPPublicKeyRing? =
            runCatching { PGPainless.readKeyRing().publicKeyRing(bytes) }.getOrNull()?.takeIf { name == PUB + Pgp.fingerprint(it) }

        /** O contacto de um código secreto do backup (antigo: 32 bytes; da versão 2: ver [decodePairs]), se a entrada servir. */
        private fun backupCode(name: String, bytes: ByteArray): String? = when {
            name.startsWith(CODE) && bytes.size == 32 -> name.removePrefix(CODE)
            name.startsWith(PAIR) && decodePairs(bytes) != null -> name.removePrefix(PAIR)
            else -> null
        }

        /** Uma nota do backup: nome hexadecimal, data, título e o texto encriptado. */
        private fun backupNote(name: String, bytes: ByteArray): Boolean {
            val parts = String(bytes, Charsets.UTF_8).split("\n", limit = 3)
            return FPR.matches(name.removePrefix(NOTE)) && parts.size == 3 && parts[0].toLongOrNull() != null && "BEGIN PGP MESSAGE" in parts[2]
        }

        /** "RCP2" e, por cada chave tua: tamanho e impressão digital (ASCII), e os 32 bytes da chave derivada. */
        private fun encodePairs(pairs: Map<String, ByteArray>): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            out.write(PAIR_MAGIC)
            for ((fpr, secret) in pairs) {
                val f = fpr.toByteArray(Charsets.US_ASCII)
                require(FPR.matches(fpr) && secret.size == 32)
                out.write(f.size)
                out.write(f)
                out.write(secret)
            }
            return out.toByteArray()
        }

        private fun decodePairs(data: ByteArray): Map<String, ByteArray>? {
            if (data.size < PAIR_MAGIC.size || !data.copyOf(PAIR_MAGIC.size).contentEquals(PAIR_MAGIC)) return null
            val out = LinkedHashMap<String, ByteArray>()
            var i = PAIR_MAGIC.size
            while (i < data.size) {
                val n = data[i].toInt() and 0xff
                if (i + 1 + n + 32 > data.size) return null
                val fpr = String(data, i + 1, n, Charsets.US_ASCII)
                if (!FPR.matches(fpr)) return null
                out[fpr] = data.copyOfRange(i + 1 + n, i + 1 + n + 32)
                i += 1 + n + 32
            }
            return out.takeIf { it.isNotEmpty() }
        }
    }
}

data class DecryptResult(
    val text: String,
    val signature: SignatureStatus,
    val signerName: String?,
    /** A assinatura é de uma chave tua ou de um destinatário que verificaste. */
    val signerVerified: Boolean,
    /** Se a mensagem vinha disfarçada com um código secreto: o contacto com quem está combinado. */
    val secretCodeWith: String? = null,
    /** O código secreto era da versão antiga (sal igual para todos). */
    val oldSecretCode: Boolean = false,
    /** A impressão digital desse contacto (para responder a uma mensagem sem assinatura). */
    val secretCodeFpr: String? = null,
    /** Texto assinado: havia mais texto depois da assinatura, que não está assinado (ver [Decrypted.unsignedAfter]). */
    val unsignedAfter: Boolean = false,
    /** Veio num poema da 1.8: o desafio para a resposta lhe responder em desgarrada (ver [Disguise.Opened.answering]). */
    val answering: String? = null,
)
