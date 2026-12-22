package app.reczi.pgp.core

import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.random.Random
import kotlin.test.Test

/** Só no worktree da 1.8 (d6b0561): escreve um estado real da 1.8 com duas chaves saltadas e as mensagens delas. */
class GerarEstado18Test {
    @Test
    fun gerar() {
        ConversaPrivada.random = object : SecureRandom() {
            val r = Random(18)
            override fun nextBytes(bytes: ByteArray) { r.nextBytes(bytes) }
        }
        val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())
        val rui = "B".repeat(40)
        val ana = ConversaPrivada.start(secret, rui)
        val m1 = ConversaPrivada.encrypt(ana, "um")
        val m2 = ConversaPrivada.encrypt(ana, "dois")
        val m3 = ConversaPrivada.encrypt(ana, "três")
        val r = ConversaPrivada.decrypt(null, secret, rui, m3)!!
        check(r.texto == "três" && r.estado.skipped.size == 2)
        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
        java.io.File("/tmp/claude-0/s/797814338253/scratchpad/provas-v2/estado-1.8.txt").writeText(
            "estado=" + hex(r.estado.encode()) + "\nm1=" + hex(m1) + "\nm2=" + hex(m2) + "\n",
        )
    }
}
