package app.reczi.pgp.core

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.generators.SCrypt
import org.bouncycastle.crypto.params.Argon2Parameters
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup completo do cofre num só ficheiro: chaves privadas, contactos (e quais estão verificados),
 * códigos secretos e notas. Serve para mudar de telemóvel sem refazer tudo.
 *
 * O ficheiro é cifrado com AES-256-GCM, com a chave derivada da palavra-passe do backup por scrypt
 * (N=2^15, r=8, p=1) e um sal aleatório. Sem a palavra-passe não se lê nem se altera nada.
 * As chaves privadas lá dentro continuam, além disso, protegidas pela sua própria palavra-passe.
 *
 * Formato 1 (até à 1.12): "RECZI-BACKUP-1\n" | sal(16) | nonce(12) | AES-GCM(entradas), com o cabeçalho
 * e o sal autenticados. Entradas: nº de entradas, e para cada uma nome (UTF) + tamanho + bytes.
 *
 * Formato 2 (1.13, ponto 18, proposta 3): o scrypt com N=2^15 ficava abaixo do mínimo da OWASP. Passa
 * a Argon2id com 64 MiB, 3 passagens e 1 via (o mínimo da OWASP é 19 MiB com 2 passagens):
 * "RECZI-BACKUP-2\n" | memória em KiB(4) | passagens(1) | vias(1) | sal(16) | nonce(12) | AES-GCM(entradas),
 * com tudo o que vem antes da cifra autenticado. Os parâmetros lidos de um ficheiro têm limites, para
 * um ficheiro falso não pedir memória ou tempo sem fim. A palavra-passe normaliza-se como no formato 1.
 * Os backups do formato 1 continuam a abrir; os novos saem todos no formato 2.
 */
object Backup {
    private val MAGIC = "RECZI-BACKUP-1\n".toByteArray(Charsets.US_ASCII)
    private val MAGIC2 = "RECZI-BACKUP-2\n".toByteArray(Charsets.US_ASCII)
    private const val SALT = 16
    private const val NONCE = 12
    private const val PARAMS = 6
    private const val MAX_ENTRIES = 100_000

    /** Argon2id dos backups novos. */
    internal const val MEMORIA_KIB = 64 * 1024
    internal const val PASSAGENS = 3
    internal const val VIAS = 1
    private val MEMORIA_ACEITE = 8 * 1024..128 * 1024
    private val PASSAGENS_ACEITES = 1..8
    private val VIAS_ACEITES = 1..4

    fun isBackup(data: ByteArray): Boolean =
        (data.size > MAGIC.size + SALT + NONCE && data.copyOf(MAGIC.size).contentEquals(MAGIC)) ||
            (data.size > MAGIC2.size + PARAMS + SALT + NONCE && data.copyOf(MAGIC2.size).contentEquals(MAGIC2))

    /** O formato do backup (1 ou 2), ou 0 se não for um backup. */
    fun formato(data: ByteArray): Int = when {
        !isBackup(data) -> 0
        data.copyOf(MAGIC2.size).contentEquals(MAGIC2) -> 2
        else -> 1
    }

    fun seal(entries: Map<String, ByteArray>, passphrase: CharArray): ByteArray {
        Pgp.checkNewPassphrase(passphrase)
        val plain = ByteArrayOutputStream()
        DataOutputStream(plain).use { out ->
            out.writeInt(entries.size)
            for ((name, data) in entries) {
                out.writeUTF(name)
                out.writeInt(data.size)
                out.write(data)
            }
        }
        val random = SecureRandom()
        val salt = ByteArray(SALT).also { random.nextBytes(it) }
        val nonce = ByteArray(NONCE).also { random.nextBytes(it) }
        val head = MAGIC2 + params(MEMORIA_KIB, PASSAGENS, VIAS)
        val key = argon2(passphrase, salt, MEMORIA_KIB, PASSAGENS, VIAS)
        try {
            return head + salt + nonce + cipher(Cipher.ENCRYPT_MODE, key, head + salt, nonce).doFinal(plain.toByteArray())
        } finally {
            key.fill(0)
        }
    }

    fun open(data: ByteArray, passphrase: CharArray): Map<String, ByteArray> {
        val plain = when (formato(data)) {
            1 -> {
                val salt = data.copyOfRange(MAGIC.size, MAGIC.size + SALT)
                val nonce = data.copyOfRange(MAGIC.size + SALT, MAGIC.size + SALT + NONCE)
                val start = MAGIC.size + SALT + NONCE
                decifrar(data, start, nonce, MAGIC + salt) { scrypt(passphrase, salt) }
            }
            2 -> {
                val p = MAGIC2.size
                val memoria = ((data[p].toInt() and 0xFF) shl 24) or ((data[p + 1].toInt() and 0xFF) shl 16) or
                    ((data[p + 2].toInt() and 0xFF) shl 8) or (data[p + 3].toInt() and 0xFF)
                val passagens = data[p + 4].toInt() and 0xFF
                val vias = data[p + 5].toInt() and 0xFF
                if (memoria !in MEMORIA_ACEITE || passagens !in PASSAGENS_ACEITES || vias !in VIAS_ACEITES) {
                    throw PgpError("Backup inválido (parâmetros fora dos limites).")
                }
                val salt = data.copyOfRange(p + PARAMS, p + PARAMS + SALT)
                val nonce = data.copyOfRange(p + PARAMS + SALT, p + PARAMS + SALT + NONCE)
                val start = p + PARAMS + SALT + NONCE
                decifrar(data, start, nonce, data.copyOf(p + PARAMS) + salt) { argon2(passphrase, salt, memoria, passagens, vias) }
            }
            else -> throw PgpError("Isto não é um backup completo do Reczi cypher.")
        }
        return try {
            DataInputStream(ByteArrayInputStream(plain)).use { input ->
                val n = input.readInt()
                if (n !in 0..MAX_ENTRIES) throw PgpError("Backup inválido.")
                val entries = LinkedHashMap<String, ByteArray>()
                repeat(n) {
                    val name = input.readUTF()
                    val size = input.readInt()
                    if (size < 0 || size > plain.size) throw PgpError("Backup inválido.")
                    entries[name] = ByteArray(size).also { input.readFully(it) }
                }
                entries
            }
        } catch (e: PgpError) {
            throw e
        } catch (e: Exception) {
            throw PgpError("Backup inválido.", e)
        }
    }

    private fun decifrar(data: ByteArray, start: Int, nonce: ByteArray, aad: ByteArray, chave: () -> ByteArray): ByteArray {
        val key = chave()
        return try {
            cipher(Cipher.DECRYPT_MODE, key, aad, nonce).doFinal(data, start, data.size - start)
        } catch (e: Exception) {
            throw PgpError("Palavra-passe do backup errada, ou o ficheiro está danificado.", e)
        } finally {
            key.fill(0)
        }
    }

    private fun params(memoria: Int, passagens: Int, vias: Int) =
        byteArrayOf((memoria ushr 24).toByte(), (memoria ushr 16).toByte(), (memoria ushr 8).toByte(), memoria.toByte(), passagens.toByte(), vias.toByte())

    /** A palavra-passe normalizada (NFKC), igual nos dois formatos: não mudar. */
    private fun normalizada(passphrase: CharArray): ByteArray =
        java.text.Normalizer.normalize(String(passphrase), java.text.Normalizer.Form.NFKC).toByteArray(Charsets.UTF_8)

    private fun scrypt(passphrase: CharArray, salt: ByteArray): ByteArray = SCrypt.generate(normalizada(passphrase), salt, 1 shl 15, 8, 1, 32)

    internal fun argon2(passphrase: CharArray, salt: ByteArray, memoria: Int, passagens: Int, vias: Int): ByteArray {
        val pw = normalizada(passphrase)
        try {
            val gen = Argon2BytesGenerator()
            gen.init(
                Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13)
                    .withMemoryAsKB(memoria).withIterations(passagens).withParallelism(vias).withSalt(salt).build(),
            )
            return ByteArray(32).also { gen.generateBytes(pw, it) }
        } finally {
            pw.fill(0)
        }
    }

    private fun cipher(mode: Int, key: ByteArray, aad: ByteArray, nonce: ByteArray): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            updateAAD(aad)
        }
}
