package app.reczi.pgp.core

import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 1.9: a conversa privada ligada às chaves PGP (ponto 6 do IDEIAS.md) e o prazo das chaves saltadas
 * (ponto 12).
 *
 * Regra da casa: um defeito só entra com um teste que o prova ANTES da correção. Estes três testes
 * correram primeiro no código da 1.8, sem nenhuma mudança, e passaram: os ataques funcionam. Ficam
 * como limites escritos da versão 1, que continua a abrir para sempre.
 */
class ConversaV2Test {
    private val ana = "A".repeat(40)
    private val rui = "B".repeat(40)
    private val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())

    /** Limite da v1: a chave inicial sai do código, por isso quem só sabe o código lê o começo. */
    @Test
    fun v1_whoKnowsOnlyTheCodeReadsTheStart() {
        val ana1 = ConversaPrivada.start(secret, rui)
        val m = ConversaPrivada.encrypt(ana1, "Chego às 8.")
        // O atacante só tem o código e a impressão digital do Rui, que é pública.
        assertEquals("Chego às 8.", ConversaPrivada.decrypt(null, secret, rui, m)?.texto)
    }

    /** Limite da v1: quem só sabe o código começa uma conversa, e o Rui aceita-a como da Ana. */
    @Test
    fun v1_whoKnowsOnlyTheCodePosesAsAna() {
        val falsa = ConversaPrivada.encrypt(ConversaPrivada.start(secret, rui), "Sou a Ana. Muda o sítio.")
        val r = ConversaPrivada.decrypt(null, secret, rui, falsa)
        assertEquals("Sou a Ana. Muda o sítio.", r?.texto)
        assertEquals(true, r?.nova)
    }

    /**
     * Defeito do ponto 12, provado na 1.8: a chave de uma mensagem saltada fica guardada sem data.
     * O estado não tem nenhuma hora lá dentro, por isso nada a pode apagar com o tempo: semanas
     * depois, a mensagem atrasada abre na mesma, e quem apreender o telemóvel encontra a chave.
     */
    @Test
    fun v1_skippedKeysAreKeptWithNoDate() {
        val ana1 = ConversaPrivada.start(secret, rui)
        val m1 = ConversaPrivada.encrypt(ana1, "um")
        val m2 = ConversaPrivada.encrypt(ana1, "dois")
        val r = ConversaPrivada.decrypt(null, secret, rui, m2)!!.estado
        assertEquals(1, r.skipped.size, "a chave da primeira ficou guardada")
        val guardado = r.encode()
        assertEquals(guardado.toList(), ConversaPrivada.Estado.decode(guardado)!!.encode().toList(), "sem data: igual hoje e daqui a um ano")
        assertEquals("um", ConversaPrivada.decrypt(r, secret, rui, m1)?.texto)
    }
}
