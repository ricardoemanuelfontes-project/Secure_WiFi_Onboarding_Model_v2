package app.reczi.pgp.core

import org.junit.Assume
import org.junit.Before
import org.pgpainless.PGPainless
import org.pgpainless.decryption_verification.ConsumerOptions
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.key.protection.UnlockSecretKey
import org.pgpainless.util.Passphrase
import kotlin.test.Test

/**
 * Medições de tamanho e de tempo (estudo, só com -Ptamanho=1). Escreve tabelas; não falha. Os
 * números de `pesquisa/TAMANHO.md` e da tabela do README saem daqui.
 */
class TamanhoTest {
    @Before fun only() = Assume.assumeTrue(System.getProperty("tamanho") != null)

    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val styles = listOf(
        Disguise.Style.Cancioneiro2, Disguise.Style.Cancioneiro, Disguise.Style.Poem, Disguise.Style.Chronicle, Disguise.Style.Chat, Disguise.Style.Trip,
        Disguise.Style.Football, Disguise.Style.Lyrics, Disguise.Style.Lyrics2,
    )

    /** Os pacotes OpenPGP de [bin]: tipo e tamanho com cabeçalho. */
    private fun packets(bin: ByteArray): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        var i = 0
        while (i < bin.size) {
            val h = bin[i].toInt() and 0xff
            val tag: Int
            val hl: Int
            val len: Int
            if (h and 0x40 != 0) {
                tag = h and 0x3f
                val b1 = bin[i + 1].toInt() and 0xff
                if (b1 < 192) { hl = 2; len = b1 } else if (b1 < 224) { hl = 3; len = ((b1 - 192) shl 8) + (bin[i + 2].toInt() and 0xff) + 192 } else { hl = 6; len = (2..5).fold(0) { a, j -> (a shl 8) or (bin[i + j].toInt() and 0xff) } }
            } else {
                tag = (h shr 2) and 0xf
                when (h and 3) { 0 -> { hl = 2; len = bin[i + 1].toInt() and 0xff }; 1 -> { hl = 3; len = ((bin[i + 1].toInt() and 0xff) shl 8) or (bin[i + 2].toInt() and 0xff) }; else -> { hl = 5; len = (1..4).fold(0) { a, j -> (a shl 8) or (bin[i + j].toInt() and 0xff) } } }
            }
            out += "tag$tag" to (hl + len)
            i += hl + len
        }
        return out
    }

    private fun book(st: Disguise.Style): Prose? = when (st) {
        Disguise.Style.Chronicle -> Books.chronicle
        Disguise.Style.Trip -> Books.trip
        Disguise.Style.Football -> Books.football
        Disguise.Style.Lyrics -> Books.lyrics
        Disguise.Style.Lyrics2 -> Books.lyrics2
        Disguise.Style.Chat -> Books.conversa
        else -> null
    }

    /**
     * Média de unidades (frases, versos, barras) em 20 disfarces de [bin]. No poema da 1.8 são 100:
     * o número de versos varia mais (cerca de 8%), porque cada palavra leva um número de bits diferente.
     */
    private fun units(bin: ByteArray, st: Disguise.Style, secret: ByteArray?) =
        (1..if (st == Disguise.Style.Cancioneiro || st == Disguise.Style.Cancioneiro2) 100 else 20).map { Disguise.units(Disguise.hide(bin, st, secret), st)!! }.average()

    @Test fun medir() {
        val alice = Pgp.generate("Alice", "alice@exemplo.pt", pass)
        val bob = Pgp.generate("Bob", "bob@exemplo.pt", pass)
        val aliceC = Pgp.certificateOf(alice)
        val bobC = Pgp.certificateOf(bob)
        val secret = ByteArray(32) { it.toByte() }

        println("=== onde vão os bytes (\"Chego às 8.\", chaves Curve25519, destinatários escondidos)")
        for ((name, recips, signer) in listOf(
            Triple("normal (Bob + eu, assinada)", listOf(aliceC, bobC), alice),
            Triple("compacta (só Bob, sem assinatura)", listOf(bobC), null),
        )) {
            val bin = Pgp.dearmor(Pgp.encrypt("Chego às 8.", recips, signer, if (signer != null) pass else null, hideRecipients = true))
            val fixed = Disguise.hide(bin, Disguise.Style.Code).length * 6 / 8
            val coded = Disguise.hide(bin, Disguise.Style.Code, secret).length * 6 / 8
            println("  $name: PGP ${bin.size} B ${packets(bin)}; disfarce v4 $fixed B (chave da app), $coded B (com código)")
        }

        println("=== tabela do README: unidades médias de 20 disfarces, \"Chego às 8.\", sem código")
        val rsaA = Pgp.generate("Rita", "rita@exemplo.pt", pass, rsa = true)
        val rsaB = Pgp.generate("Rui", "rui@exemplo.pt", pass, rsa = true)
        val cases = listOf(
            "ECC normal" to Pgp.encrypt("Chego às 8.", listOf(aliceC, bobC), alice, pass, hideRecipients = true),
            "ECC compacta" to Pgp.encrypt("Chego às 8.", listOf(bobC), null, null, hideRecipients = true),
            "RSA normal" to Pgp.encrypt("Chego às 8.", listOf(Pgp.certificateOf(rsaA), Pgp.certificateOf(rsaB)), rsaA, pass, hideRecipients = true),
            "RSA compacta" to Pgp.encrypt("Chego às 8.", listOf(Pgp.certificateOf(rsaB)), null, null, hideRecipients = true),
        ).map { (n, arm) -> n to Pgp.dearmor(arm) }
        println("  bytes PGP: " + cases.joinToString { (n, b) -> "$n ${b.size}" })
        println("  bytes do disfarce (chave da app): " + cases.joinToString { (n, b) -> "$n ${Disguise.hide(b, Disguise.Style.Code).length * 6 / 8}" })
        for (st in styles) println("  %-10s %s".format(st, cases.joinToString(" | ") { (n, b) -> "$n %.0f".format(units(b, st, null)) }))
        println("  com código, ECC: " + styles.joinToString(" | ") { st -> "$st %.0f / %.0f".format(units(cases[0].second, st, secret), units(cases[1].second, st, secret)) })
        // Conversa privada (1.8): a mesma frase num poema da conversa, que não leva PGP por dentro.
        val chat = (1..100).map {
            val m = ConversaPrivada.encrypt(ConversaPrivada.start(secret, Pgp.fingerprint(bob)), "Chego às 8.")
            Disguise.units(Disguise.hideChat(m, secret, Disguise.Style.Cancioneiro2), Disguise.Style.Cancioneiro2)!!
        }.average()
        println("  conversa privada (poema, 100): %.0f versos".format(chat))

        // Densidade de cada estilo: bits por carácter e por palavra, com 2000 bytes aleatórios.
        val r = java.util.Random(1).let { rnd -> ByteArray(2000).also(rnd::nextBytes) }
        println("=== densidade (2000 B)")
        for (st in Disguise.Style.entries) {
            val s = when (st) {
                Disguise.Style.Words -> r.joinToString(" ") { Disguise.WORDS[it.toInt() and 0xff] }
                Disguise.Style.Code -> java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(r)
                Disguise.Style.Poem -> Poem.write(r)
                Disguise.Style.Cancioneiro -> Cancioneiro.write(r)
                Disguise.Style.Cancioneiro2 -> Cancioneiro2.write(r)
                Disguise.Style.Cavaqueira -> continue // a conversa só se escreve com o selo v6 (Disguise.hide)
                else -> book(st)!!.write(r)
            }
            val w = s.split(Regex("\\s+")).count { it.isNotEmpty() }
            println("  %-10s %6d car %5d pal  %.2f bits/car  %.2f bits/pal".format(st, s.length, w, 16000.0 / s.length, 16000.0 / w))
        }

        // Tempo a abrir uma mensagem normal (duas cópias, a do Bob em segundo): como era até à 1.5
        // (um S2K para confirmar a palavra-passe e um por cada cópia experimentada) e como é agora.
        println("=== tempo a abrir (Bob, mensagem normal, destinatários escondidos)")
        val msg = Pgp.encrypt("Chego às 8.", listOf(aliceC, bobC), alice, pass, hideRecipients = true)
        fun before(): Long {
            val t0 = System.nanoTime()
            val protector = SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.copyOf()))
            UnlockSecretKey.unlockSecretKey(bob.secretKeys.asSequence().first { it.publicKey.isEncryptionKey }, protector)
            val options = ConsumerOptions.get().addDecryptionKey(bob, protector).addVerificationCert(aliceC)
            PGPainless.decryptAndOrVerify().onInputStream(msg.byteInputStream()).withOptions(options).use { it.readBytes() }
            return (System.nanoTime() - t0) / 1_000_000
        }
        fun after(): Long {
            val t0 = System.nanoTime()
            Pgp.decrypt(msg, listOf(bob), pass, listOf(aliceC))
            return (System.nanoTime() - t0) / 1_000_000
        }
        before(); after() // aquecer
        val b = (1..5).map { before() }.sorted()
        val a = (1..5).map { after() }.sorted()
        println("  até à 1.5: mediana ${b[2]} ms $b; 1.6: mediana ${a[2]} ms $a")
    }
}
