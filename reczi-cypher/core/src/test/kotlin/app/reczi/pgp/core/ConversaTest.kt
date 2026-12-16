package app.reczi.pgp.core

import java.security.MessageDigest
import java.text.Normalizer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 1.6: o disfarce em forma de conversa ([Books.conversa]). Acaba sempre numa pergunta, convite,
 * pedido ou notícia, e a resposta começa por responder a esse tipo.
 */
class ConversaTest {
    private val c = Books.conversa
    private val rnd = Random(1606)
    private fun bytes(n: Int) = ByteArray(n).also { rnd.nextBytes(it) }
    private fun opens(text: String, raw: ByteArray) = c.read(text)?.any { it.contentEquals(raw) } == true

    /** O formato fica fixo: mudar uma palavra ou um molde impede as mensagens já enviadas de abrir. */
    @Test
    fun formatNeverChanges() = assertEquals(DIGEST, c.digest)

    /**
     * O tipo da última frase, visto só pelo texto (sem a app): os moldes de cada tipo começam de
     * maneiras que só eles têm.
     */
    private fun actOfLastSentence(text: String): String {
        var t = text.trim()
        for (end in listOf("Fica bem.", "Até já.", "Diz qualquer coisa.", "Xau!", "Até mais.")) if (t.endsWith("\n\n$end")) t = t.removeSuffix(end).trim()
        val last = t.split(Regex("(?<=[.!?])\\s+")).last()
        return when {
            listOf("Bora ", "Queres ", "Apetece-te ", "Combinamos ").any { last.startsWith(it) } || last.endsWith(", vens?") -> "convite"
            listOf("Podes ", "Consegues ", "Lembras-te de ", "Não te esqueças de ").any { last.startsWith(it) } || " pediu para " in last -> "pedido"
            listOf("Sabes que ", "Adivinha: ", "Olha, ", "Ainda não te contei: ").any { last.startsWith(it) } -> "noticia"
            last.endsWith("?") -> "pergunta"
            else -> "nenhum: $last"
        }
    }

    @Test
    fun roundTripsAndAlwaysEndsWithAQuestionInviteRequestOrNews() {
        for (n in listOf(17, 20, 33, 64, 120, 167, 250, 420)) repeat(15) {
            val raw = bytes(n)
            val text = c.write(raw, rnd)
            assertTrue(opens(text, raw), "$n bytes")
            val act = assertNotNull(c.lastAct(text), text)
            assertEquals(act, actOfLastSentence(text), text.takeLast(200))
        }
    }

    /** A resposta: a primeira frase responde ao tipo da mensagem recebida, e lê-se na mesma. */
    @Test
    fun replyAnswersTheMessageItAnswers() {
        val firsts = mapOf(
            "pergunta" to listOf("Ainda não, ", "Já, ", "Não, "),
            "convite" to listOf("Bora! Pode ser ", "Não posso, tenho ", "Combinado, ", "Desta vez não dá, mas "),
            "pedido" to listOf("Claro, trato disso ", "Posso, mas só ", "Não sei se dá, "),
            "noticia" to listOf("A sério? ", "Não acredito! ", "Ah, "),
        )
        for ((act, starts) in firsts) repeat(40) {
            val raw = bytes(167)
            val text = c.write(raw, rnd, answering = act)
            assertTrue(starts.any { text.startsWith(it) }, "$act: ${text.take(80)}")
            assertTrue(opens(text, raw))
            assertNotNull(c.lastAct(text), "a resposta também acaba num tipo, para a conversa continuar")
        }
        // Um tipo desconhecido (ou nenhum) dá uma mensagem normal.
        val raw = bytes(100)
        assertTrue(opens(c.write(raw, rnd, answering = "outra coisa"), raw))
    }

    /** O que as apps de mensagens fazem ao texto não estraga a leitura (nem o tipo). */
    @Test
    fun survivesWhatChatAppsDo() {
        repeat(30) {
            val raw = bytes(167)
            val text = c.write(raw, rnd)
            val act = c.lastAct(text)
            val noAccents = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
            val versions = listOf(
                noAccents, text.uppercase(), text.replace("\n", " "), text.replace(". ", ". 😂 ").replace("?", "??"),
                text.replace(",", "").replace("!", "."), "  $text  \n",
            )
            for (v in versions) {
                assertTrue(opens(v, raw), v.take(60))
                assertEquals(act, c.lastAct(v))
            }
        }
    }

    /**
     * Nenhuma palavra de duplo sentido (a regra de [Books]) em nada do que a conversa escreve, nem
     * nas respostas. A "mousse de chocolate" das listas antigas ficou de fora desta.
     */
    @Test
    fun noDoubleMeaningWords() {
        val banned = setOf(
            "pó", "erva", "dose", "carga", "entrega", "fronteira", "encomenda", "chocolate", "neve", "cavalo", "bomba",
            "droga", "haxixe", "cocaína", "arma", "pistola", "explosivo",
        )
        val found = HashSet<String>()
        var natas = 0
        repeat(300) {
            val t = c.write(bytes(400), rnd, answering = listOf(null, "pergunta", "convite", "pedido", "noticia")[it % 5])
            val words = t.lowercase().split(Regex("[^\\p{L}]+"))
            found += words.filter { w -> w in banned }
            natas += words.count { w -> w == "pastéis" }
        }
        assertTrue(found.isEmpty(), "palavras a evitar: $found")
        assertTrue(natas > 0, "a amostra chega a todos os pratos")
    }

    /** "A Rita está cansada", "o Nuno está cansado": o adjetivo concorda com a pessoa. */
    @Test
    fun adjectivesAgreeWithThePerson() {
        val neutral = setOf("contente", "feliz", "triste", "doente", "melhor")
        val re = Regex("(?:^|[.!?]\\s+)(A|O) \\p{L}+ (?:está|anda) (\\p{L}+)(?: esta semana)?[.]")
        var seen = 0
        repeat(40) {
            for (m in re.findAll(c.write(bytes(167), rnd))) {
                val (art, adj) = m.destructured
                if (adj in neutral) continue
                seen++
                assertTrue(if (art == "A") adj.endsWith("a") else adj.endsWith("o"), m.value)
            }
        }
        assertTrue(seen > 20)
    }

    /** Pelo disfarce: com código secreto e a responder, abre com o código e só com ele. */
    @Test
    fun inTheDisguiseWithASecretCode() {
        val secret = MessageDigest.getInstance("SHA-256").digest("código de teste".toByteArray())
        val pgp = bytes(200)
        val text = Disguise.hide(pgp, Disguise.Style.Chat, secret, answering = "convite")
        assertTrue(listOf("Bora!", "Não posso", "Combinado", "Desta vez").any { text.startsWith(it) })
        assertEquals(pgp.toList(), assertNotNull(Disguise.revealWith(text, listOf(secret))).first.toList())
        assertNull(Disguise.reveal(text))
        assertNotNull(Disguise.lastAct(text))
        assertNull(Disguise.lastAct("Olá, isto é um texto qualquer. Vens jantar?"), "texto que não é do formato: sem tipo")
        assertNull(Disguise.lastAct(Disguise.hide(pgp, Disguise.Style.Chronicle)), "outro estilo: sem tipo")
    }

    /** Medido: a conversa leva pelo menos tantos bits por palavra como a crónica (frases mais curtas). */
    @Test
    fun atLeastAsDenseAsTheChronicle() {
        fun density(p: Prose) = (1..20).map { val raw = bytes(167); raw.size * 8.0 / p.write(raw, rnd).split(Regex("\\s+")).size }.average()
        val conversa = density(c)
        val cronica = density(Books.chronicle)
        println("bits por palavra: conversa %.2f, crónica %.2f".format(conversa, cronica))
        assertTrue(conversa >= cronica, "conversa $conversa, crónica $cronica")
    }

    private companion object {
        const val DIGEST = "f6149a24eb4aa23703d1714ece19aa14d0aed1054260438348c87d35a308598f"
    }
}
