package app.reczi.pgp.core

import org.junit.Assume
import org.junit.Before
import java.io.File
import java.security.SecureRandom
import kotlin.test.Test

/**
 * Amostras do poema para o detetor da pesquisa (`pesquisa/detetor/`). Estudo: só corre com
 * -Pamostras=<pasta> e escreve lá `poemas-app.txt` (o poema até à 1.7) ou, com
 * -Pamostras.estilo=cancioneiro, `poemas-app-18.txt` (o poema da 1.8), ou, com
 * -Pamostras.estilo=conversa, `poemas-conversa-18.txt` (a conversa privada da 1.8 em poema), ou, com
 * -Pamostras.estilo=cancioneiro2, `poemas-app-114.txt` (o poema v6 da 1.14); não falha.
 *
 * Os poemas saem pelo caminho da app: mensagem PGP com destinatários escondidos, normal (para o
 * contacto e para mim, assinada) ou compacta (só para o contacto), e depois o disfarce em poema,
 * com código secreto ou com a chave da app. Os textos são frases de conversa com tamanhos
 * variados, para os poemas terem os comprimentos que se veem no uso.
 */
class AmostrasPoemaTest {
    @Before fun only() = Assume.assumeTrue(System.getProperty("amostras") != null)

    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val frases = listOf(
        "Chego às 8.", "Já estou a sair de casa.", "Liga-me quando puderes, é importante.",
        "Amanhã não posso, fica para sexta?", "O jantar é em casa da minha mãe.",
        "Viste a mensagem que te mandei ontem?", "Estou no café ao pé da estação.",
        "Não te esqueças de trazer os papéis do banco.", "Correu tudo bem, depois conto-te.",
        "A reunião passou para as três da tarde.", "Tenho saudades tuas.",
        "O comboio atrasou-se outra vez, chego mais tarde.", "Podes ir buscar a miúda à escola?",
        "Já paguei a renda deste mês.", "Vamos ao cinema no sábado?", "O médico disse que está tudo bem.",
        "Encontramo-nos no sítio do costume.", "Não digas nada a ninguém por enquanto.",
        "Ficou combinado com o senhorio para segunda.", "Mandei-te a morada por mensagem.",
        "Está a chover muito aqui, leva o guarda-chuva.", "Obrigado por ontem, foi muito bom.",
        "A chave fica debaixo do vaso.", "Preciso que me ligues antes das seis.",
        "O carro ficou na oficina até quinta.", "Feliz aniversário! Um beijinho grande.",
        "Comprei os bilhetes para o concerto.", "A tua irmã ligou a perguntar por ti.",
        "Hoje não vou conseguir, desculpa.", "Diz-me se recebeste isto.",
    )

    private fun texto(rnd: SecureRandom): String {
        val alvo = when (rnd.nextInt(20)) {
            in 0..9 -> 8 + rnd.nextInt(72)     // metade: mensagens curtas (até 80 caracteres)
            in 10..16 -> 80 + rnd.nextInt(220) // médias
            else -> 300 + rnd.nextInt(500)     // compridas
        }
        val sb = StringBuilder()
        while (sb.length < alvo) sb.append(if (sb.isEmpty()) "" else " ").append(frases[rnd.nextInt(frases.size)])
        return sb.toString()
    }

    @Test fun escrever() {
        val dir = File(System.getProperty("amostras")).apply { mkdirs() }
        val rnd = SecureRandom()
        val eu = Pgp.generate("Alice", "alice@exemplo.pt", pass)
        val contacto = Pgp.generate("Bob", "bob@exemplo.pt", pass)
        val euC = Pgp.certificateOf(eu)
        val contactoC = Pgp.certificateOf(contacto)
        val codigos = List(5) { ByteArray(32).also(rnd::nextBytes) }
        val n = System.getProperty("amostras.n")?.toInt() ?: 600
        val conversa = System.getProperty("amostras.estilo") == "conversa"
        val estilo = when {
            conversa || System.getProperty("amostras.estilo") == "cancioneiro" -> Disguise.Style.Cancioneiro
            System.getProperty("amostras.estilo") == "cancioneiro2" -> Disguise.Style.Cancioneiro2
            else -> Disguise.Style.Poem
        }
        val nome = when {
            conversa -> "poemas-conversa-18.txt"
            estilo == Disguise.Style.Cancioneiro -> "poemas-app-18.txt"
            estilo == Disguise.Style.Cancioneiro2 -> "poemas-app-114.txt"
            else -> "poemas-app.txt"
        }
        File(dir, nome).bufferedWriter().use { out ->
            repeat(n) { i ->
                val t = texto(rnd)
                if (conversa) {
                    // A conversa privada: sempre com o código do par, sem PGP.
                    val segredo = codigos[rnd.nextInt(codigos.size)]
                    val msg = ConversaPrivada.encrypt(ConversaPrivada.start(segredo, Pgp.fingerprint(contacto)), t)
                    val poema = Disguise.hideChat(msg, segredo, Disguise.Style.Cancioneiro)
                    check(Disguise.unsealChat(poema, codigos)?.msg?.contentEquals(msg) == true) { "o poema $i não abre" }
                    out.write("### n=$i modo=conversa codigo=sim texto=${t.length} bytes=${msg.size} versos=${Disguise.units(poema, estilo)}\n")
                    out.write(poema)
                    out.write("\n")
                    return@repeat
                }
                val compacta = rnd.nextBoolean()
                val comCodigo = rnd.nextInt(4) != 0
                val arm = if (compacta) Pgp.encrypt(t, listOf(contactoC), null, null, hideRecipients = true)
                else Pgp.encrypt(t, listOf(contactoC, euC), eu, pass, hideRecipients = true)
                val bin = Pgp.dearmor(arm)
                val poema = Disguise.hide(bin, estilo, if (comCodigo) codigos[rnd.nextInt(codigos.size)] else null)
                check(Disguise.revealWith(poema, codigos)?.first?.contentEquals(bin) == true) { "o poema $i não abre" }
                out.write("### n=$i modo=${if (compacta) "compacta" else "normal"} codigo=${if (comCodigo) "sim" else "nao"} texto=${t.length} pgp=${bin.size} versos=${Disguise.units(poema, estilo)}\n")
                out.write(poema)
                out.write("\n")
            }
        }
        println("amostras: $n poemas em ${File(dir, nome)}")
    }
}
