package app.reczi.pgp.core

import java.nio.CharBuffer
import java.security.SecureRandom
import java.text.Normalizer

/**
 * A frase do código secreto sorteada pela app (1.7). Ver `IDEIAS.md`, "Frase do código gerada pela
 * app", e o limite A10 do `THREAT_MODEL.md`.
 *
 * - [WORDS]: 1024 palavras portuguesas, em minúsculas e sem acentos, de 4 a 8 letras. As 4
 *   primeiras letras de cada uma não se repetem noutra, e por isso 4 letras chegam para a
 *   reconhecer.
 * - Vêm do vocabulário dos disfarces, mais alguns nomes de animais, frutos, objetos e meses. Ficaram
 *   de fora:
 *   - estrangeirismos e formas verbais estranhas ("andei", "trocaste");
 *   - pares que só mudam na última letra (bela/belo, seca/seco), que se confundem ditos ao telefone;
 *   - palavras que o corretor do telemóvel muda ("bebe" para "bebé", "acorda" para "açorda");
 *   - palavras com segundo sentido.
 *   O `CodeWordsTest` verifica tudo isto.
 * - [generate] sorteia [COUNT] palavras com `SecureRandom`: 1024^7 = 2^70 frases.
 *
 * Não é um formato: a frase entra em [Disguise.deriveSecret] tal como uma frase escrita à mão, e
 * quem a recebe não precisa da lista. A lista pode mudar numa versão futura sem partir nada.
 */
object CodeWords {
    /** Palavras de uma frase sorteada. */
    const val COUNT = 7

    /** Bits de uma frase sorteada: [COUNT] palavras de 10 bits (1024 = 2^10). */
    const val BITS = 70

    val WORDS: List<String> = """
        abacate abanar abelha abertura abismo abre abril acabar acalma acaso acelera acena acerta acha
        acredita adega adeptos adeus admira adormece adro afasta aflita afunda agarra agenda agitado
        agora agosto agradar agreste aguarda agudo aguenta ajuda alameda aldeia alegre alface alheira
        alho alicate alimento aliviada alma almofada altar alto altura alvorada amado amanhece amargo
        ambiente ameixa amigo amizade amor ananases anda anel anil animada anoitece anos ansiosa antiga
        apaga apanhar aparece apelo apita aplaude apreciar aproxima aquecer aqui aranha arcadas arco
        arde ardor armadura arraial arrisca arroz arrumar asfalto aspirar assado assina assobio astral
        astuto atalhos atrasa atum audaz aulas avenida azar azeite azul bacalhau baile bairro baixa
        balada balde baliza bambu banco bandeja banquete barbeiro barco barra batatas bate bege beija
        beira belo berlinde bica bifanas bigorna bilhete biscoito bitoque boca bochecha boleia bolo
        bolso borda borracha bosque brando brasa bravo breve brilha brinde bronze bule buscar cabana
        cabelo cabide cabo cabrito cachecol cacto cadeira cair cais cala caldo calma calor camelo
        caminha campo canal caneca canguru canja canoa cansada canta capela caras carmesim carne carro
        carta carvalho casa casco causa cava cebolas cedinho cedo cedro cegonha ceifa celeiro cenoura
        centro cerejas cerrado certo cesto cetro chafariz chaleira chama chatice chave chega cheia choco
        chora chove chuva ciclismo cidade cinema cinto cinza cisne claque clara classe claustro clube
        cobertor cobre coelho coentros cofre coisa cola colhe colina coluna combina come comida compras
        comum conchas conduz confia consulta conta convite copo coral cordeiro coreto coroa corpo corre
        corta coruja corvo costa cotovelo couve cozida cravo cresce criatura cruza cultura cunhada cura
        curta dado damas dedo defesa degrau deixa demora dente derrete desaba desce deseja desfile
        desiste desliza desmarca despensa desvia devagar devolve dezembro diamante dias direita discreto
        disposta distante divide dizer dobra doce dono donzela dorme dourada doutor dribla duna duro
        eclipse ecoa elefante elemento embarca emerge emigrar empatado emprego empurra enche encontra
        energia enevoado engano engomar enigma enorme ensaio entra envelope epifania equipa ergue erro
        ervilhas escada escola escreve escudo esfinge esguio espera espinho esquece esticar estojo
        estrada eterno exame existe fado faia fala falha falso falta fantasia farol fartura favas fazer
        febras fecha feijoada feira feita feliz feriado ferro ferve festival fica fiel figo figura filho
        filme filtro final fingido fino finta firme fita fixe flamingo flauta flor flutua fluvial foca
        fogo folha fome fonte forja formiga forno forte fraco frango frente fresca frio frito fruta
        fundo fura futebol gaivota galho galinha ganha garagem garfo garrafa gatinho gato gazela geada
        gelo generoso genial gente gesto gigante ginjinha giro glaciar golfinho golo gorro gosto goteja
        grande gravata grelhada grilo grisalho grita grosso grutas guarda guitarra harmonia harpa hera
        hesita hoje holofote honesto hora horta hotel humano humilde idade ideal igual ilha imagina
        imenso imortal incerto infinito inocente inquieto insiste instante interior inunda inventa
        iogurte janela jantar jardim jarra jasmim javali joelho jogo jornal jorra jovem judo julho junho
        junta jura justo lado lagar lago lamento lance lanterna laranjas largo lasanha lateral lavar
        leal legumes leite lembra leme lento leopardo letra leve liberta lida ligar limiar limonada
        limpo lince linho lira lista livre lixo lobo local loiro loja lombo longe lontra loureiro luar
        lugar lulas lume luminoso luta luvas macio madruga maduro maestro magia magoado magusto maio
        mala malha manda manga manjar manso manta mapa maratona marca maresia marginal marina martelo
        marujo mastro matriz medida medo medusa meias meio melancia melhor melodia melro mensagem mente
        mercado merendas mergulha mesa mestre metal mete metro migas milagre milho minhoca minutos miolo
        mistura mochila moda modelo moeda moelas moinho molde mole molha momento monte morada morcego
        morna mosca mostra mota motivo motor mudo mundo muralha murcha murmura muro museu musgo nacional
        nada namorado nariz nasce nata natural navega navio nervosa neto nevoeiro nobre noite nome norte
        notas novela novo nozes nublado nulo nunca nuvem obras obriga observa oceano ocidente oculto
        ocupa oeste oferece oficina olho oliveira ombro omelete onda ontem orelha orgulho oriente
        orvalho oscila osso ostra otimismo ouro ousado outono outubro ouve ovelha ovos pacto padaria
        padrinho paladar palco palheiro palmeira panda panela pano pantera papas papel papo parafuso
        parcela pardal parece parque parreira parte passa pastor patins pato pausa pede pedir pegada
        peito peixe pelicano pena penedo penhasco pensa pente pepino pequeno percebe perde perfeito
        pergunta perna persegue perto peru pesa pesca petisca piano pilar pilhas pimenta pinguim pinhal
        pinta piscina piso planta pobre pode poema poente poesia poeta polvo pomar pombo ponte porto
        poste pousada povo pradaria praia pranto prateado precoce prego prenda pressa prevenir prima
        profundo promete pronto prova prudente pudim pulga pulo pulseira puro puxa quadrado quarta
        quebra queijo quente quer quieto quinta quiosque rabanete rachar radiante raio raiz ramo rancho
        raposa raquete raro rascunho rasga raso rasto rato rebanho rebolar recado recebe recibo reclama
        recolhe recupera redes redondo reforma rega regressa reino relato reluz relvado remata remo
        renasce renda renovar rente reserva resiste respira ressoa resto retrato revela riacho ribeira
        rico rima risca riso ritual robalo robusto rochedo roda rola romana rombo rompe rosado rosto
        rotunda roupa rouxinol roxo ruas rubro rude ruela ruge ruivo rumo rural sabe sabor sagrado sala
        salgado salta salva sanfona santo sapato sapo sardinha saudade savana seco secreto segredo segue
        selo selva semana semeia sempre senhor sente separa sereno serpente serra serve sesta setembro
        severo sexta simples sinal sincero sinfonia singular sino sobe sobreiro socalcos solar soldado
        solta soma sombra sonha sono sopa sopra sorri sorte suave subir subtil suor surge surpresa
        suspira sussurra susto talento talho tambor tapete tarda tasca tatuagem taxista tear teatro tece
        tecido tela telefone telhado teme tempo tenda tenro tenta termas ternura terra tesoura testa
        texugo tigela tigre tijolo tinta tipo tira toalha toca tolo tomar topo toque torce tormenta
        torneio torre torto touro trabalha trato trave traz treino treme trevo tridente trigo tripas
        triste trompete trono troveja truta tucano tulipa turismo turno turquesa turvo uiva umbigo unha
        urso utopia vacila vagueia vaidoso vale valor vantagem vapor varanda vaso vassoura vasto vazio
        veado vela velho veloz veludo vence vendaval venta verbo verde vermelho verso vestido viagem
        viaja vibra vida vidro viela vigia vila vindimas vinho vinil violino visitas vista vitral vivo
        vizinha voar volta vontade voto xadrez xisto zangado zebra zelo zumbe
    """.trim().split(Regex("\\s+"))

    /**
     * Sorteia uma frase: [COUNT] palavras diferentes separadas por um espaço (69,97 bits em vez de
     * 70, e nunca o aviso de palavras repetidas). Quem a recebe apaga-a depois de a usar.
     */
    fun generate(random: SecureRandom = SecureRandom()): CharArray {
        val picked = ArrayList<String>(COUNT)
        while (picked.size < COUNT) {
            val w = WORDS[random.nextInt(WORDS.size)]
            if (w !in picked) picked += w
        }
        val out = CharArray(picked.sumOf { it.length } + COUNT - 1) { ' ' }
        var i = 0
        for (w in picked) {
            w.toCharArray(out, i)
            i += w.length + 1
        }
        return out
    }

    /** Se [code] é uma frase como as que a app sorteia: [COUNT] palavras da lista, separadas por um espaço. */
    fun isGenerated(code: CharArray): Boolean {
        val parts = String(code).split(' ')
        return parts.size == COUNT && parts.all { it in SET }
    }

    private val SET = WORDS.toHashSet()

    /** Nomes de clubes que aparecem em palavras-passe (sem os que também são terras, como "porto"). */
    private val CLUBS = listOf("benfica", "sporting", "fcporto", "boavista", "belenenses")

    /** Siglas de clubes: só contam sozinhas ou com algarismos a seguir ("slb1904"). */
    private val CLUB_INITIALS = listOf("slb", "scp", "fcp")

    /** Palavras-passe e pedaços de teclado que se tentam primeiro. */
    private val COMMON = listOf("password", "passw0rd", "senha", "qwerty", "azerty", "asdf", "zxcv", "abc123", "iloveyou", "teamo", "amote")

    /**
     * Porque é que uma frase escrita à mão parece fácil de adivinhar; vazio se não se vê razão.
     * Não prova que uma frase é forte: só apanha os casos que um ataque tenta primeiro. Uma frase
     * com o formato das sorteadas só tem aviso se repetir palavras (sete vezes "vida" são uns 10
     * bits, não 70): a app não sabe se foi ela que a sorteou ou se alguém a escreveu à mão.
     */
    fun weakness(code: CharArray): List<String> {
        if (isGenerated(code)) {
            val parts = String(code).split(' ')
            return if (parts.toSet().size < parts.size) listOf("repete palavras") else emptyList()
        }
        val text = Normalizer.normalize(String(code).trim(), Normalizer.Form.NFKC).lowercase()
        val plain = Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        val out = mutableListOf<String>()
        if (text.length < 16) out += "tem menos de 16 caracteres"
        if (text.split(Regex("[^\\p{L}\\p{N}]+")).count { it.isNotEmpty() } < 4) out += "tem menos de 4 palavras"
        Regex("(19|20)\\d\\d").find(plain)?.let { out += "tem um ano (${it.value})" }
        val joined = plain.filterNot { it.isWhitespace() }
        val tokens = plain.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val initials = tokens.any { t -> CLUB_INITIALS.any { t.startsWith(it) && t.drop(it.length).all(Char::isDigit) } }
        if (CLUBS.any { it in joined } || initials) out += "tem o nome de um clube"
        if (joined.all { it.isDigit() }) out += "só tem algarismos"
        else if (COMMON.any { it in joined }) out += "tem uma palavra-passe muito usada"
        if (text.toSet().size <= 3 || sequence(plain)) out += "repete-se ou segue uma sequência (aaaa, 1234, abcd)"
        return out
    }

    /** Quatro letras ou algarismos seguidos, a subir ou a descer (abcd, 1234, 9876). */
    private fun sequence(s: String): Boolean = s.windowed(4).any { w ->
        w.all { it.isLetterOrDigit() } && (w.zipWithNext().all { (a, b) -> b - a == 1 } || w.zipWithNext().all { (a, b) -> a - b == 1 })
    }

    /** Os bytes UTF-8 de [code], sem passar por uma String. Quem os recebe apaga-os depois. */
    internal fun utf8(code: CharArray): ByteArray {
        val buf = Charsets.UTF_8.newEncoder().encode(CharBuffer.wrap(code))
        val out = ByteArray(buf.remaining()).also { buf.get(it) }
        if (buf.hasArray()) buf.array().fill(0)
        return out
    }
}
