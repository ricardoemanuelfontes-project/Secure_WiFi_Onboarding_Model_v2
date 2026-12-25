package app.reczi.pgp.core

import org.bouncycastle.crypto.generators.SCrypt
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** 1.13 (ponto 18, proposta 3): o backup com Argon2id (formato 2), e o formato 1 continua a abrir. */
class BackupV2Test {
    private val pass = "palavra-passe do backup comprida".toCharArray()
    private val entries = linkedMapOf("sec-ABC" to ByteArray(300) { it.toByte() }, "nota-1" to "olá".toByteArray())

    @Test
    fun newBackupsUseArgon2idAndReadBack() {
        val t0 = System.nanoTime()
        val file = Backup.seal(entries, pass)
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertEquals(2, Backup.formato(file))
        assertTrue(String(file.copyOf(15), Charsets.US_ASCII) == "RECZI-BACKUP-2\n")
        val t1 = System.nanoTime()
        val back = Backup.open(file, pass)
        println("Argon2id ${Backup.MEMORIA_KIB / 1024} MiB, ${Backup.PASSAGENS} passagens: selar $ms ms, abrir ${(System.nanoTime() - t1) / 1_000_000} ms")
        assertEquals(entries.keys, back.keys)
        for ((k, v) in entries) assertContentEquals(v, back.getValue(k))
        assertFailsWith<PgpError> { Backup.open(file, "outra palavra-passe qualquer".toCharArray()) }
    }

    /** Um backup do formato 1, feito aqui à parte com o algoritmo antigo, continua a abrir. */
    @Test
    fun formatOneStillOpens() {
        val magic = "RECZI-BACKUP-1\n".toByteArray(Charsets.US_ASCII)
        val salt = ByteArray(16) { (it * 3).toByte() }
        val nonce = ByteArray(12) { (it * 5).toByte() }
        val plain = ByteArrayOutputStream().also { b ->
            DataOutputStream(b).use { out ->
                out.writeInt(entries.size)
                for ((n, d) in entries) { out.writeUTF(n); out.writeInt(d.size); out.write(d) }
            }
        }.toByteArray()
        val key = SCrypt.generate(java.text.Normalizer.normalize(String(pass), java.text.Normalizer.Form.NFKC).toByteArray(), salt, 1 shl 15, 8, 1, 32)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
            updateAAD(magic); updateAAD(salt)
        }
        val v1 = magic + salt + nonce + c.doFinal(plain)
        assertEquals(1, Backup.formato(v1))
        val back = Backup.open(v1, pass)
        for ((k, v) in entries) assertContentEquals(v, back.getValue(k))
    }

    /** Um ficheiro falso não pode pedir memória ou tempo sem fim: recusa antes de derivar. */
    @Test
    fun parametersOutOfBoundsAreRefusedFast() {
        val file = Backup.seal(entries, pass)
        val p = 15
        for ((pos, valor) in listOf(p to 0x7F, p + 1 to 0, p + 1 to 0x10, p + 4 to 0, p + 4 to 200, p + 5 to 0, p + 5 to 64)) {
            val t = file.copyOf().also { it[pos] = valor.toByte() }
            val t0 = System.nanoTime()
            assertFailsWith<PgpError>("byte $pos = $valor") { Backup.open(t, pass) }
            assertTrue((System.nanoTime() - t0) / 1_000_000 < 3_000, "recusa depressa")
        }
    }

    /** Os parâmetros, o sal e o nonce estão autenticados: mudar qualquer byte do cabeçalho não abre. */
    @Test
    fun headerIsAuthenticated() {
        val file = Backup.seal(entries, pass)
        for (pos in listOf(17, 19, 21, 25, 40)) {
            val t = file.copyOf().also { it[pos] = (it[pos].toInt() xor 1).toByte() }
            assertFailsWith<PgpError>("byte $pos") { Backup.open(t, pass) }
        }
    }
}
