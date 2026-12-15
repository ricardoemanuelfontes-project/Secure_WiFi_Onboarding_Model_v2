package app.reczi.pgp.core

import org.bouncycastle.bcpg.BCPGInputStream
import org.bouncycastle.bcpg.Packet
import org.junit.Assume
import org.junit.Before
import kotlin.test.Test

/** Medições de tamanho (estudo, só com -Ptamanho=1). Escreve uma tabela; não falha. */
class TamanhoTest {
    @Before fun only() = Assume.assumeTrue(System.getProperty("tamanho") != null)

    private val pass = "cavalo bateria agrafo correto".toCharArray()

    private fun packets(bin: ByteArray): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        var i = 0
        while (i < bin.size) {
            val h = bin[i].toInt() and 0xff
            val tag: Int; var hl: Int; val len: Int
            if (h and 0x40 != 0) {
                tag = h and 0x3f
                val b1 = bin[i + 1].toInt() and 0xff
                if (b1 < 192) { hl = 2; len = b1 } else if (b1 < 224) { hl = 3; len = ((b1 - 192) shl 8) + (bin[i + 2].toInt() and 0xff) + 192 } else { hl = 6; len = ((bin[i+2].toInt() and 0xff) shl 24) or ((bin[i+3].toInt() and 0xff) shl 16) or ((bin[i+4].toInt() and 0xff) shl 8) or (bin[i+5].toInt() and 0xff) }
            } else {
                tag = (h shr 2) and 0xf
                when (h and 3) { 0 -> { hl = 2; len = bin[i+1].toInt() and 0xff }; 1 -> { hl = 3; len = ((bin[i+1].toInt() and 0xff) shl 8) or (bin[i+2].toInt() and 0xff) }; else -> { hl = 5; len = ((bin[i+1].toInt() and 0xff) shl 24) or ((bin[i+2].toInt() and 0xff) shl 16) or ((bin[i+3].toInt() and 0xff) shl 8) or (bin[i+4].toInt() and 0xff) } }
            }
            out += "tag$tag(h$hl)" to (hl + len)
            i += hl + len
        }
        return out
    }

    @Test fun medir() {
        val alice = Pgp.generate("Alice", "alice@exemplo.pt", pass)
        val bob = Pgp.generate("Bob", "bob@exemplo.pt", pass)
        val bobC = Pgp.certificateOf(bob); val aliceC = Pgp.certificateOf(alice)
        val textos = listOf("Chego às 8.", "Amanhã não posso, fica para sexta? Leva o livro que te emprestei.",
            "Olá! Já falei com o senhorio e ele aceita baixar a renda se ficarmos mais um ano. Diz-me o que achas antes de sábado, que ele quer resposta. Beijinhos")
        val secret = ByteArray(32) { it.toByte() }
        for (t in textos) {
            println("=== \"${t.take(40)}\" (${t.toByteArray().size} B UTF-8)")
            for ((nome, recips, signer) in listOf(
                Triple("normal (Bob+eu, assinada)", listOf(aliceC, bobC), alice),
                Triple("compacta (só Bob, sem assinatura)", listOf(bobC), null),
                Triple("Bob só, assinada", listOf(bobC), alice),
            )) {
                val arm = Pgp.encrypt(t, recips, signer, if (signer != null) pass else null, hideRecipients = true)
                val bin = Pgp.dearmor(arm)
                println("  $nome: PGP ${bin.size} B  pacotes=${packets(bin)}")
                for (sec in listOf(null, secret)) {
                    val raw = Disguise.hide(bin, Disguise.Style.Code, sec)
                    val row = StringBuilder("    ${if (sec == null) "sem código" else "com código"}: código ${raw.length} car.")
                    for (st in listOf(Disguise.Style.Poem, Disguise.Style.Chronicle, Disguise.Style.Trip, Disguise.Style.Football, Disguise.Style.Lyrics, Disguise.Style.Lyrics2)) {
                        val s = Disguise.hide(bin, st, sec)
                        row.append(" | $st ${s.length} car/${s.split(Regex("\\s+")).size} pal/${Disguise.units(s, st)} un")
                    }
                    println(row)
                }
            }
        }
        // Densidade de cada estilo: bits por carácter e por palavra, com 2000 bytes aleatórios.
        val r = java.util.Random(1).let { rnd -> ByteArray(2000).also(rnd::nextBytes) }
        println("=== densidade (2000 B)")
        for (st in Disguise.Style.values()) {
            val s = when (st) {
                Disguise.Style.Words -> r.joinToString(" ") { Disguise.WORDS[it.toInt() and 0xff] }
                Disguise.Style.Code -> java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(r)
                Disguise.Style.Poem -> Poem.write(r)
                else -> Books.all.first { b -> b.name == mapOf(Disguise.Style.Chronicle to "crónica", Disguise.Style.Trip to Books.trip.name, Disguise.Style.Football to Books.football.name, Disguise.Style.Lyrics to Books.lyrics.name, Disguise.Style.Lyrics2 to Books.lyrics2.name)[st] }.write(r)
            }
            val w = s.split(Regex("\\s+")).count { it.isNotEmpty() }
            println("  %-10s %6d car %5d pal  %.2f bits/car  %.2f bits/pal".format(st, s.length, w, 16000.0 / s.length, 16000.0 / w))
        }
    }
}
