package app.reczi.pgp.core

import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import org.bouncycastle.crypto.engines.ChaCha7539Engine
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.ParametersWithIV

/**
 * O disfarce em conversa da 1.12 ("Disfarçado: conversa"; ponto 17 do IDEIAS.md). Passado para Kotlin
 * a partir do protótipo da fase 1 (pesquisa/conversa_disfarce/: leitura.py e gerador.py, medidos no
 * FASE1.md).
 *
 * QUEM LÊ não conhece a gramática (ideia B):
 * 1. tira os prefixos que as apps põem ao copiar ("[24/12/26, 15:04] Nome: ");
 * 2. parte o texto em frases (no fim de . ! ? …);
 * 3. levam [K] bits as frases com três palavras ou mais que não são perguntas e não começam por "E" nem
 *    por "Mas": os primeiros K bits do HMAC-SHA256 da frase normalizada (sem acentos, minúsculas, só letras);
 * 4. junta os bits e procura o sítio onde a mensagem começa: o [Disguise] decifra o tamanho e confirma a
 *    etiqueta.
 * As outras frases ("Que giro!", "Como está a Pipoca?", "E a receita é da minha avó.") não levam nada: é
 * com elas que a conversa segura o fio. A resposta do outro a meio, colada com nome e hora, também não
 * estraga a leitura (cada pessoa é lida à parte).
 *
 * QUEM ESCREVE pede frases ao gerador até uma dar os K bits seguintes (amostragem com rejeição, Hopper,
 * Langford e von Ahn, 2002). Como quem lê não conhece a gramática, a gramática ([CavaqueiraGramatica])
 * pode mudar de versão para versão sem as mensagens antigas deixarem de abrir. Se um tema não tiver frases
 * que cheguem para um valor, a frase vem de outro tema (quem lê não nota).
 *
 * O GERADOR segura o fio: cada bloco fala de um tema e de uma pessoa (o nome uma vez, depois "ele/ela");
 * o primeiro tema é sorteado; a resposta começa pelo tema da mensagem recebida e, se ela acabava numa
 * pergunta, por uma resposta curta. Cada par (pelas impressões digitais ou pelo código secreto) tem os
 * seus amigos, a sua família e o seu animal, e cada lado o seu jeito de escrever (maiúsculas, pontos,
 * risos, emojis). Quem escreve fala sempre sem género ("sem ajuda", não "sozinho/sozinha").
 *
 * IMPORTANTE: como os outros disfarces, é camuflagem contra quem lê sem a app. Quem tem a app reconhece
 * a gramática (pesquisa/conversa_disfarce/FASE1.md, secção 5), e só o código secreto esconde que por
 * baixo está PGP.
 */
internal object Cavaqueira {
    /** Bits por frase. Quem lê experimenta também [K_RESERVA] (o escritor usa-o se o K falhar). */
    const val K = 10
    const val K_RESERVA = 8
    private const val MIN_PALAVRAS = 3
    private val LIVRES = setOf("e", "mas")
    private val DOMINIO = "Reczi cypher / conversa v6 / frase\u0000".toByteArray(Charsets.US_ASCII)
    /** Menos do que isto não chega para o cabeçalho e uma mensagem: nem se tenta ler. */
    private const val MIN_FRASES = 16
    /** Um texto colado enorme não pode prender a app: só se leem as primeiras frases com bits. */
    private const val MAX_FRASES = 20_000
    /** Continuação sem bits ("E ...", "Mas ...") depois de uma frase com bits. */
    private const val MAIS = 0.15
    /** Na escrita, as frases até este número de palavras vêm primeiro. */
    private const val CURTA = 9

    // ------------------------------------------------------------------ leitura

    private const val WS = "[\\s\\u00A0\\u2007\\u202F]"
    private const val DATA = "[0-9]{1,4}[./-][0-9]{1,2}[./-][0-9]{1,4},?$WS+[0-9]{1,2}:[0-9]{2}(?::[0-9]{2})?"

    /** WhatsApp ("24/12/26, 15:04 - Nome: " e "[24/12/26, 15:04:33] Nome: "), Signal e parecidos. */
    private val PREFIXO = Regex("^\\[?$DATA(?:$WS?[AaPp]\\.?$WS?[Mm]\\.?)?\\]?$WS*(?:-$WS*)?([^:\\n]{1,40}):$WS")

    /** Telegram, ao copiar várias mensagens: uma linha "Nome, [24.12.26 15:04]" antes do texto. */
    private val CABECALHO = Regex("^([^\\[\\]\\n]{1,40}),$WS*\\[$DATA\\]$WS*$")
    private val FIM = Regex("[.!?…]+(?=$WS|$)")
    private val FIM_FRASE = Regex("[.!?…]+$WS*$")

    class Linha(val quem: String?, val texto: String)

    /** As linhas com texto, cada uma com quem a mandou (se a cópia o disser) e sem o prefixo. */
    fun linhas(texto: String): List<Linha> {
        val out = ArrayList<Linha>()
        var quem: String? = null
        for (bruta in texto.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            var linha = bruta.trim()
            val cab = CABECALHO.find(linha)
            if (cab != null) {
                quem = cab.groupValues[1].trim()
                continue
            }
            val pre = PREFIXO.find(linha)
            if (pre != null) {
                quem = pre.groupValues[1].trim()
                linha = linha.substring(pre.range.last + 1).trim()
            }
            if (linha.isNotEmpty()) out += Linha(quem, linha)
        }
        return out
    }

    /** As frases de uma linha, como estão escritas (com a pontuação). */
    fun frases(linha: String): List<String> {
        val out = ArrayList<String>()
        var ini = 0
        for (m in FIM.findAll(linha)) {
            val f = linha.substring(ini, m.range.last + 1).trim()
            if (f.isNotEmpty()) out += f
            ini = m.range.last + 1
        }
        val resto = linha.substring(ini).trim()
        if (resto.isNotEmpty()) out += resto
        return out
    }

    /** As letras com acento que o gerador escreve, e a letra sem acento (o mesmo que dá o NFKD). */
    private val SEM_ACENTO = CharArray(0x100).also { t ->
        val pares = "àaáaâaãaäaåaèeéeêeëeìiíiîiïiòoóoôoõoöoùuúuûuüuçcñnýyÿyÀaÁaÂaÃaÄaÅaÈeÉeÊeËeÌiÍiÎiÏiÒoÓoÔoÕoÖoÙuÚuÛuÜuÇcÑnÝy"
        for (i in pares.indices step 2) t[pares[i].code] = pares[i + 1]
    }

    /** Sem acentos, minúsculas, só as letras de a a z, espaços simples. */
    fun normalizar(frase: String): String {
        val sb = StringBuilder(frase.length)
        var espaco = false
        for (c in frase) {
            val l = when {
                c in 'a'..'z' -> c
                c in 'A'..'Z' -> c + 32
                c.code < 0x80 -> ' '
                c.code < 0x100 && SEM_ACENTO[c.code] != '\u0000' -> SEM_ACENTO[c.code]
                else -> return normalizarDevagar(frase)
            }
            if (l == ' ') {
                espaco = true
            } else {
                if (espaco && sb.isNotEmpty()) sb.append(' ')
                espaco = false
                sb.append(l)
            }
        }
        return sb.toString()
    }

    /** O mesmo que [normalizar], para textos com outros carateres (emojis, ª, letras de outras línguas). */
    private fun normalizarDevagar(frase: String): String {
        // 1.13: pela [Normalizacao.segura]. Com a NFKD direta, um texto colado só com marcas alternadas prendia a
        // app (1 MiB levava 195 s; ver NormalizacaoTest). O resultado é o mesmo: as marcas saem todas.
        val d = Normalizacao.segura(frase, Normalizer.Form.NFKD)
        val sb = StringBuilder(d.length)
        var espaco = false
        for (c in d) {
            val t = Character.getType(c)
            if (t == Character.NON_SPACING_MARK.toInt() || t == Character.COMBINING_SPACING_MARK.toInt() ||
                t == Character.ENCLOSING_MARK.toInt()
            ) continue
            val l = if (c in 'A'..'Z') c + 32 else c
            if (l in 'a'..'z') {
                if (espaco && sb.isNotEmpty()) sb.append(' ')
                espaco = false
                sb.append(l)
            } else {
                espaco = true
            }
        }
        return sb.toString()
    }

    /** A frase normalizada, se levar bits (três palavras ou mais, não é pergunta, não começa por "E"/"Mas"); senão null. */
    fun normaSeLeva(frase: String): String? {
        val n = normalizar(frase)
        if (n.isEmpty()) return null
        var palavras = 1
        for (c in n) if (c == ' ') palavras++
        if (palavras < MIN_PALAVRAS || n.substringBefore(' ') in LIVRES) return null
        val fim = FIM_FRASE.find(frase)
        if (fim != null && '?' in fim.value) return null
        return n
    }

    fun mac(chave: ByteArray): Mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(chave, "HmacSHA256")) }

    /** Os primeiros k bits do HMAC da frase normalizada. */
    private fun bits(mac: Mac, norm: String, k: Int): Int {
        mac.update(DOMINIO)
        mac.update(norm.toByteArray(Charsets.US_ASCII))
        val d = mac.doFinal()
        val x = ((d[0].toInt() and 0xff) shl 24) or ((d[1].toInt() and 0xff) shl 16) or
            ((d[2].toInt() and 0xff) shl 8) or (d[3].toInt() and 0xff)
        return x ushr (32 - k)
    }

    /**
     * As sequências de frases a ler: o texto todo e, se a cópia disser quem mandou cada linha, as linhas
     * de cada pessoa (a resposta do outro a meio não estraga a mensagem).
     */
    private fun sequencias(texto: String): List<List<String>> {
        val ls = linhas(texto)
        val seqs = mutableListOf(ls.flatMap { frases(it.texto) })
        val quem = ls.mapNotNull { it.quem }.toSortedSet()
        if (quem.size > 1) for (q in quem) seqs += ls.filter { it.quem == q }.flatMap { frases(it.texto) }
        return seqs
    }

    /**
     * Procura em [texto] uma mensagem escondida. [chaves]: as chaves das frases, pela ordem. Para cada
     * chave, cada K e cada sítio onde a mensagem pode começar, chama [abrir] com o índice da chave e uma
     * função que tira n bytes a partir desse sítio (null se não houver frases que cheguem); devolve o
     * primeiro resultado que não for null.
     */
    fun <T> ler(texto: String, chaves: List<ByteArray>, abrir: (Int, (Int) -> ByteArray?) -> T?): T? {
        if (chaves.isEmpty()) return null
        val seqs = sequencias(texto).map { seq -> seq.mapNotNull(::normaSeLeva).take(MAX_FRASES) }
            .filter { it.size >= MIN_FRASES }.distinct()
        if (seqs.isEmpty()) return null
        for ((i, chave) in chaves.withIndex()) {
            val mac = mac(chave)
            for (k in intArrayOf(K, K_RESERVA)) for (seq in seqs) {
                val v = IntArray(seq.size) { bits(mac, seq[it], k) }
                for (s in v.indices) {
                    abrir(i) { n -> paraBytes(v, s, k, n) }?.let { return it }
                }
            }
        }
        return null
    }

    /** n bytes a partir do valor s (os valores têm k bits cada), ou null se não chegarem. */
    private fun paraBytes(v: IntArray, s: Int, k: Int, n: Int): ByteArray? {
        if (n < 0) return null
        val precisa = (8L * n + k - 1) / k
        if (s + precisa > v.size) return null
        val out = ByteArray(n)
        var acc = 0L
        var nb = 0
        var j = s
        var o = 0
        while (o < n) {
            while (nb < 8) {
                acc = (acc shl k) or v[j++].toLong()
                nb += k
            }
            nb -= 8
            out[o++] = (acc ushr nb).toByte()
            acc = acc and ((1L shl nb) - 1)
        }
        return out
    }

    /** Os bits de [dados] em valores de k bits; o último completa-se com bits ao acaso. */
    private fun paraValores(dados: ByteArray, k: Int, sorte: Sorte): IntArray {
        val n = (8 * dados.size + k - 1) / k
        val out = IntArray(n)
        var acc = 0L
        var nb = 0
        var i = 0
        for (j in 0 until n) {
            while (nb < k && i < dados.size) {
                acc = (acc shl 8) or (dados[i++].toLong() and 0xff)
                nb += 8
            }
            if (nb >= k) {
                nb -= k
                out[j] = ((acc ushr nb) and ((1L shl k) - 1)).toInt()
            } else {
                val falta = k - nb
                out[j] = (((acc and ((1L shl nb) - 1)) shl falta) or sorte.bits(falta).toLong()).toInt()
                nb = 0
            }
            acc = acc and ((1L shl nb) - 1)
        }
        return out
    }

    // ------------------------------------------------------------------ a resposta

    /** O que a resposta precisa de saber da mensagem recebida: o tema do fim e se acabava numa pergunta. */
    class Resposta(val tema: String?, val pergunta: Boolean) {
        /** Para guardar em [Disguise.Opened.answering]: "cavaqueira/tema/p" ("-" sem tema, "-" sem pergunta). */
        fun codificar() = "$PREFIXO_RESPOSTA${tema ?: "-"}/${if (pergunta) "p" else "-"}"
    }

    const val PREFIXO_RESPOSTA = "cavaqueira/"

    fun resposta(answering: String?): Resposta? {
        val p = answering?.takeIf { it.startsWith(PREFIXO_RESPOSTA) }?.removePrefix(PREFIXO_RESPOSTA)?.split('/') ?: return null
        if (p.size != 2) return null
        return Resposta(p[0].takeIf { it in G.temas }, p[1] == "p")
    }

    /** O tema do fim de uma mensagem recebida (as duas últimas linhas com frases compridas, ou o todo) e se acaba numa pergunta. */
    fun respostaA(texto: String): Resposta {
        val ls = linhas(texto).map { it.texto }
        val longas = ls.filter { l -> l.split(' ').count { it.isNotBlank() } >= 3 }
        val tema = temaDe(longas.takeLast(2).joinToString(" ")) ?: temaDe(ls.joinToString(" "))
        val ultima = ls.lastOrNull().orEmpty().trimEnd { !(it.isLetterOrDigit() || it in ".!?…") }
        return Resposta(tema, ultima.endsWith("?"))
    }

    private fun temaDe(texto: String): String? {
        val ws = semAcentos(texto.lowercase()).split(Regex("\\s+")).map { w -> w.filter { it in 'a'..'z' } }.toSet()
        val conta = G.temas.associateWith { t -> G.palavrasTema[t].orEmpty().count { it in ws } }
        val melhor = conta.maxByOrNull { it.value } ?: return null
        return melhor.key.takeIf { melhor.value >= 2 }
    }

    // ------------------------------------------------------------------ quem escreve

    class SemFrase : Exception()

    /** Uma frase candidata, com a coisa de que fala e se diz o nome da pessoa do bloco. */
    private class Candidata(val texto: String, val coisa: Coisa?, val disse: Boolean)

    /** [usadas]: as frases já escritas, partilhadas pelas mensagens da mesma conversa (1.13), para nenhuma se repetir. */
    private class Escritor(val valores: IntArray, val mac: Mac, val k: Int, val max: Int, val usadas: HashSet<String> = HashSet()) {
        var i = 0
        fun faltam() = valores.size - i

        /**
         * Pede candidatas a [amostrar] até uma dar os k bits seguintes; depois de [max], também a [reserva].
         * Na primeira metade só aceita frases até [CURTA] palavras: as mensagens a sério são curtas, e a
         * conversa fica mais pequena.
         */
        fun escolher(amostrar: () -> Candidata, reserva: () -> Candidata): Candidata {
            val alvo = valores[i]
            for (t in 0 until 2 * max) {
                val c = if (t < max) amostrar() else reserva()
                val norm = normalizar(c.texto)
                val palavras = norm.count { it == ' ' } + 1
                if (norm.isEmpty() || palavras < MIN_PALAVRAS || (t < max / 2 && palavras > CURTA)) continue
                if (norm.substringBefore(' ') in LIVRES || '?' in c.texto) continue
                if (norm in usadas || bits(mac, norm, k) != alvo) continue
                // Quem lê tem de ver uma só frase, e com bits.
                if (frases(c.texto).size != 1) continue
                usadas += norm
                i++
                return c
            }
            throw SemFrase()
        }
    }

    /**
     * Escreve a conversa que esconde os bytes de [selar] (chamada outra vez, com outro nonce, a cada
     * recomeço). [chaveFrase]: a chave das frases; [semente]: a do contexto do par; [quem]: 'A' ou 'B'.
     */
    fun escrever(selar: () -> ByteArray, chaveFrase: ByteArray, semente: ByteArray, quem: Char, resposta: Resposta?): String =
        escrever(listOf(selar to chaveFrase), semente, quem, resposta)

    /**
     * 1.13: várias mensagens seguidas na mesma conversa (a verdadeira e a mensagem isco), cada uma com a
     * sua chave das frases. As frases com bits de cada uma ficam todas juntas; a seguinte muda de
     * assunto. A abertura e o fecho são da conversa toda.
     */
    fun escrever(blocos: List<Pair<() -> ByteArray, ByteArray>>, semente: ByteArray, quem: Char, resposta: Resposta?): String {
        require(blocos.isNotEmpty())
        val ctx = contexto(semente)
        val macs = blocos.map { mac(it.second) }
        for (tentativa in 0 until 8) {
            val k = if (tentativa < 6) K else K_RESERVA
            val raws = blocos.map { it.first() }
            val sorte = Sorte(ByteArray(32).also { random.nextBytes(it) })
            val usadas = HashSet<String>()
            val escs = raws.mapIndexed { j, raw -> Escritor(paraValores(raw, k, sorte), macs[j], k, 16 shl k, usadas) }
            val texto = try {
                escreverMensagem(ctx, quem, escs, sorte, resposta)
            } catch (e: SemFrase) {
                continue
            }
            check(escs.all { it.faltam() == 0 })
            return texto
        }
        throw PgpError("Não consegui escrever a conversa. Tenta outra vez, ou escolhe o poema ou o código.")
    }

    private val random = SecureRandom()

    private enum class Tipo { BITS, LIVRE, CURTA, PERGUNTA }

    private class Parte(val texto: String, val tipo: Tipo)

    private fun escreverMensagem(ctx: Contexto, quem: Char, escs: List<Escritor>, sorte: Sorte, resposta: Resposta?): String {
        val estilo = ctx.estilo.getValue(quem)
        val est = Estado(ctx, quem)
        val pessoas = ctx.pessoas(quem)
        val baloes = ArrayList<List<Parte>>()
        fun curta(tipo: String): String =
            if (tipo == "riso") estilo.riso.ifEmpty { sorte.escolha(G.encher.getValue("apoio")) } else sorte.escolha(G.encher.getValue(tipo))
        fun pergunta(regra: String) = Parte(capital(proclise(G.sortear(regra, est, sorte)), true), Tipo.PERGUNTA)

        // Abertura
        when {
            resposta == null -> if (sorte.real() < 0.6) baloes += listOf(Parte(curta("saudacao"), Tipo.CURTA))
            resposta.pergunta -> baloes += listOf(Parte(curta("resposta"), Tipo.CURTA))
            sorte.real() < 0.6 -> baloes += listOf(Parte(curta(sorte.escolha(listOf("reacao", "riso"))), Tipo.CURTA))
        }

        // Os temas: o da recebida primeiro (o fio), senão um ao acaso; depois mais dois a quatro. O animal
        // só é tema nas mensagens de quem é o dono (o outro pergunta por ele).
        val dono = ctx.animal.dono == quem
        var primeiro = resposta?.tema
        if (primeiro == "animais" && !dono) {
            baloes += listOf(pergunta("animais.pergunta"))
            primeiro = null
        }
        val meus = G.temas.filter { dono || it != "animais" }
        var ordem = (listOfNotNull(primeiro) + sorte.baralhar(meus).filter { it != primeiro }).take(3 + sorte.inteiro(3))

        var b = 0
        for ((j, esc) in escs.withIndex()) {
            if (j > 0) {
                // A mensagem seguinte (1.13) muda de assunto: temas que ainda não saíram, se os houver.
                val novos = sorte.baralhar(meus).filter { it !in ordem }
                ordem = novos.ifEmpty { sorte.baralhar(meus) }.take(3 + sorte.inteiro(3))
            }
            var restantes = esc.faltam()
            var bl = 0
            while (restantes > 0) {
                val tema = ordem[bl % ordem.size]
                var n = minOf(restantes, sorte.escolha(TAMANHOS_BLOCO))
                if (restantes - n in 1..2) n = restantes
                val (s, q) = sorte.amostra(pessoas, 2)
                est.S = s
                est.Q = q
                est.sDito = false
                est.O = G.coisaDoTema[tema]?.let { sorte.escolha(G.lista(it)) }
                var balao = ArrayList<Parte>()
                val livres = HashSet<String>()
                for (i in 0 until n) {
                    val regra = if (i == 0) "$tema.abre${if (b == 0) 1 else 2}" else "$tema.continua"
                    val c = esc.escolher({ amostra(regra, est, sorte) }, { reserva(est, sorte, tema) })
                    est.O = c.coisa
                    est.sDito = est.sDito || c.disse
                    balao += Parte(c.texto, Tipo.BITS)
                    // Continuação sem bits, sobre o mesmo, sem repetir uma que já saiu
                    if (sorte.real() < MAIS) {
                        for (tent in 0 until 20) {
                            val regraMais = if (sorte.real() < 0.85) "$tema.mais" else "geral.mais"
                            est.mencionaS = false
                            val livre = capital(proclise(G.sortear(regraMais, est, sorte)), true)
                            if (livres.add(livre)) {
                                est.sDito = est.sDito || est.mencionaS
                                balao += Parte(livre, Tipo.LIVRE)
                                break
                            }
                        }
                    }
                    if (sorte.real() < estilo.enchimento) {
                        baloes += balao
                        baloes += listOf(Parte(curta(sorte.escolha(listOf("riso", "apoio", "reacao"))), Tipo.CURTA))
                        balao = ArrayList()
                    }
                }
                // Uma pergunta sobre o tema do bloco (a coisa e a pessoa são as do bloco)
                val lista = G.coisaDoTema[tema]
                if (tema != "animais" && sorte.real() < 0.25 && (lista == null || est.O in G.lista(lista))) balao += pergunta("$tema.pergunta")
                if (balao.isNotEmpty()) baloes += balao
                restantes -= n
                b++
                bl++
            }
        }

        // Fecho
        if (baloes.none { bl -> bl.any { it.tipo == Tipo.PERGUNTA } } && sorte.real() < 0.4) {
            baloes += listOf(Parte(G.sortear("geral.pergunta", est, sorte), Tipo.PERGUNTA))
        }
        if (sorte.real() < 0.5) baloes += listOf(Parte(curta("despedida"), Tipo.CURTA))
        return compor(baloes, estilo, sorte)
    }

    private val TAMANHOS_BLOCO = listOf(3, 4, 4, 5, 5, 6)
    private val TEMAS_GRANDES = listOf("horta", "cozinha", "casa", "cultura", "futebol")

    private fun amostra(regra: String, est: Estado, sorte: Sorte): Candidata {
        est.mencionaS = false
        val txt = proclise(G.sortear(regra, est, sorte))
        return Candidata(capital(txt, true), est.O, est.mencionaS)
    }

    /** Uma frase de um tema grande, quando o do bloco não tem frases que cheguem; a coisa do bloco fica. */
    private fun reserva(est: Estado, sorte: Sorte, tema: String): Candidata {
        val antes = est.O
        val outro = sorte.escolha(TEMAS_GRANDES.filter { it != tema })
        val c = amostra("$outro.continua", est, sorte)
        est.O = antes
        return Candidata(c.texto, antes, c.disse)
    }

    /**
     * O texto final: pontuação, maiúsculas, acentos e emojis conforme o estilo; um balão por linha (no
     * estilo "linhas", uma frase por linha). Entre duas frases da mesma linha fica sempre um sinal de fim
     * de frase, para quem lê as conseguir separar.
     */
    private fun compor(baloes: List<List<Parte>>, est: Estilo, sorte: Sorte): String {
        val linhas = ArrayList<String>()
        for (bl in baloes) {
            val partes = bl.mapIndexed { j, p ->
                var txt = p.texto
                if ((p.tipo == Tipo.BITS || p.tipo == Tipo.LIVRE) && txt.last() !in ".!?…") {
                    if (est.ponto == Ponto.COMPLETO || (est.ponto == Ponto.LEVE && j != bl.lastIndex)) txt += "."
                }
                capital(txt, est.maiusculas)
            }
            if (est.ponto == Ponto.LINHAS) linhas += partes else linhas += partes.joinToString(" ")
        }
        val comEmoji = if (est.emoji > 0) linhas.map { if (sorte.real() < est.emoji) it + " " + sorte.escolha(G.emojis) else it } else linhas
        val texto = comEmoji.joinToString("\n")
        return if (est.acentos) texto else semAcentos(texto)
    }

    private fun capital(s: String, maiusculas: Boolean): String =
        if (s.isEmpty()) s else (if (maiusculas) s[0].uppercaseChar() else s[0].lowercaseChar()) + s.substring(1)

    private fun semAcentos(s: String): String =
        Normalizacao.segura(s, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }

    private val ATRAI = setOf("que", "não", "nunca", "também", "já", "só", "sempre", "talvez", "quem", "onde", "quando", "porque", "nem")
    private val ENCL = Regex("(?<!\\p{L})(\\p{L}+)-(me|te|se|lhe|lhes|nos|vos|o|a|os|as)(?!\\p{L})")
    private val PALAVRA = Regex("\\p{L}+")
    private val PAUSA = Regex("[,;:.!?]")

    /**
     * O pronome passa para antes do verbo quando, na mesma oração, há antes uma palavra que o puxa ("que",
     * "não", "também"...), como se faz em Portugal: "parece que ela disse-me" → "parece que ela me disse".
     */
    private fun proclise(frase: String): String {
        if ('-' !in frase) return frase
        val out = StringBuilder()
        var pos = 0
        for (m in ENCL.findAll(frase)) {
            if (m.groupValues[1].endsWith('r')) continue // infinitivo: "não vale a pena chatear-me"
            val trecho = frase.substring(0, m.range.first).split(PAUSA).last()
            if (PALAVRA.findAll(trecho).any { it.value.lowercase() in ATRAI }) {
                out.append(frase, pos, m.range.first).append(m.groupValues[2]).append(' ').append(m.groupValues[1])
                pos = m.range.last + 1
            }
        }
        out.append(frase, pos, frase.length)
        return out.toString()
    }

    // ------------------------------------------------------------------ pessoas, coisas, contexto

    private val CONTR: Map<String, Map<String, String>> = run {
        val arts = listOf("o", "a", "os", "as", "um", "uma", "uns", "umas")
        mapOf(
            "de" to listOf("do", "da", "dos", "das", "de um", "de uma", "de uns", "de umas"),
            "em" to listOf("no", "na", "nos", "nas", "num", "numa", "nuns", "numas"),
            "a" to listOf("ao", "à", "aos", "às", "a um", "a uma", "a uns", "a umas"),
            "com" to arts.map { "com $it" },
            "por" to listOf("pelo", "pela", "pelos", "pelas", "por um", "por uma", "por uns", "por umas"),
            "para" to arts.map { "para $it" },
        ).mapValues { (_, v) -> arts.zip(v).toMap() }
    }

    private fun artigo(g: Char, n: Char, definido: Boolean = true): String = when {
        definido && n == 's' -> if (g == 'f') "a" else "o"
        definido -> if (g == 'f') "as" else "os"
        n == 's' -> if (g == 'f') "uma" else "um"
        else -> if (g == 'f') "umas" else "uns"
    }

    private fun contraido(forma: String, art: String) = if (forma == "") art else CONTR.getValue(forma).getValue(art)

    class Pessoa(val nome: String, val g: Char, val familia: Char? = null) {
        fun forma(forma: String, quemFala: Char): String {
            if (forma == "ele") return if (g == 'f') "ela" else "ele"
            if (forma == "dele") return if (g == 'f') "dela" else "dele"
            val art = if (g == 'f') "a" else "o"
            val nucleo = if (familia != null) {
                val pos = if (familia == quemFala) (if (g == 'f') "minha" else "meu") else (if (g == 'f') "tua" else "teu")
                "$pos $nome"
            } else {
                nome
            }
            if (forma == "nome") return if (familia == null) nucleo else "$art $nucleo"
            return contraido(forma, art) + " " + nucleo
        }
    }

    class Coisa(val nome: String, val g: Char, val n: Char) {
        fun forma(forma: String): String = when (forma) {
            "nu" -> nome
            "tu", "eu" -> {
                val pos = when (forma + g + n) {
                    "tums" -> "teu"; "tufs" -> "tua"; "tump" -> "teus"; "tufp" -> "tuas"
                    "eums" -> "meu"; "eufs" -> "minha"; "eump" -> "meus"; else -> "minhas"
                }
                "${artigo(g, n)} $pos $nome"
            }
            "um" -> "${artigo(g, n, false)} $nome"
            else -> contraido(forma, artigo(g, n)) + " " + nome
        }
    }

    class Animal(val nome: String, val g: Char, val especie: String, val dono: Char) {
        fun forma(forma: String): String =
            if (forma == "nome") nome else contraido(forma, if (g == 'f') "a" else "o") + " " + nome
    }

    private enum class Ponto { COMPLETO, LEVE, LINHAS }

    private class Estilo(
        val maiusculas: Boolean, val ponto: Ponto, val riso: String, val emoji: Double, val acentos: Boolean, val enchimento: Double,
    )

    private class Contexto(val amigos: List<Pessoa>, val familia: Map<Char, List<Pessoa>>, val animal: Animal, val estilo: Map<Char, Estilo>) {
        fun pessoas(quem: Char): List<Pessoa> = amigos + familia.getValue(quem) + familia.getValue(if (quem == 'A') 'B' else 'A')
    }

    /** O contexto de um par, sempre igual para a mesma semente: amigos, família de cada lado, o animal e o jeito de escrever. */
    private fun contexto(semente: ByteArray): Contexto {
        val r = Sorte(semente)
        val nf = r.amostra(G.nomesF, 3)
        val nm = r.amostra(G.nomesM, 3)
        var amigos = listOf(Pessoa(nf[0], 'f'), Pessoa(nf[1], 'f'), Pessoa(nm[0], 'm'))
        if (r.real() < 0.5) amigos = listOf(Pessoa(nf[2], 'f'), Pessoa(nm[1], 'm'), Pessoa(nm[2], 'm'))
        val fam = r.amostra(G.familia, 4)
        val familia = mapOf(
            'A' to fam.take(2).map { Pessoa(it.first, it.second, 'A') },
            'B' to fam.drop(2).map { Pessoa(it.first, it.second, 'B') },
        )
        val (gen, esp) = r.escolha(G.animais)
        val animal = Animal(r.escolha(G.nomesAnimal), gen, esp, if (r.real() < 0.5) 'A' else 'B')
        val estilo = "AB".associateWith {
            Estilo(
                maiusculas = r.real() < 0.6, ponto = r.escolha(Ponto.entries), riso = r.escolha(G.risos + ""),
                emoji = r.escolha(listOf(0.0, 0.1, 0.3)), acentos = r.real() < 0.8, enchimento = r.escolha(listOf(0.05, 0.1, 0.15)),
            )
        }
        return Contexto(amigos, familia, animal, estilo)
    }

    private class Estado(val ctx: Contexto, val quem: Char) {
        var S: Pessoa? = null
        var Q: Pessoa? = null
        var O: Coisa? = null
        /** Com quem concordam os «X:..» de uma regra chamada como regra.S. */
        var x: String? = null
        /** Já se disse o nome da pessoa neste bloco: daí em diante é "ele/ela". */
        var sDito = false
        /** A frase em sorteio diz o nome. */
        var mencionaS = false

        fun formaS(forma: String): String {
            val p = S!!
            if (sDito) {
                val ele = if (p.g == 'f') "ela" else "ele"
                return when (forma) {
                    "", "ele" -> ele
                    "dele", "de" -> "d$ele"
                    "com" -> "com $ele"
                    "para" -> "para $ele"
                    "por" -> "por $ele"
                    "em" -> "n$ele"
                    else -> p.forma(forma, quem)
                }
            }
            mencionaS = true
            return p.forma(
                when (forma) {
                    "ele" -> ""
                    "dele" -> "de"
                    else -> forma
                },
                quem,
            )
        }

        fun concorda(spec: String): String {
            if ('#' in spec) {
                val f = spec.substringAfter('#').split('/')
                return if (O?.n == 'p') f[1] else f[0]
            }
            if ('~' in spec) {
                val f = spec.substringAfter('~').split('/')
                return if (ctx.animal.especie == "gato") f[0] else f[1]
            }
            var quemC = spec.substringBefore(':')
            val f = spec.substringAfter(':').split('/')
            if (quemC == "X") quemC = x ?: "S"
            if (quemC == "O") {
                val o = O ?: return f[0]
                return if (f.size == 4) f[(if (o.g == 'f') 1 else 0) + (if (o.n == 'p') 2 else 0)] else f[if (o.g == 'f') 1 else 0]
            }
            val g = when (quemC) {
                "S" -> S!!.g
                "Q" -> Q!!.g
                "A" -> ctx.animal.g
                else -> throw IllegalStateException("concordância desconhecida: $spec")
            }
            return f[if (g == 'f') 1 else 0]
        }
    }

    // ------------------------------------------------------------------ a gramática

    private sealed class No {
        /** Quantas frases diferentes dá (contando derivações); -1 até se calcular. */
        var tam = -1.0
    }

    private class Lit(val s: String) : No()
    private class Conc(val spec: String) : No()
    private class Ref(val nome: String) : No()
    private class Seq(val partes: List<No>) : No()
    private class Alt(val alts: List<No>) : No() {
        var acum: DoubleArray? = null
    }

    private class Regra(val moldes: List<No>, val pesos: DoubleArray?) {
        var acum: DoubleArray? = null
    }

    private val PARTE = Regex("\\[|\\]|\\||\\{[^\\{\\}]*\\}|«[^«»]*»|[^\\[\\]|\\{\\}«»]+")

    private fun compilar(molde: String): No {
        val toks = PARTE.findAll(molde).map { it.value }.toList()
        require(toks.joinToString("") == molde) { "molde com carateres soltos: $molde" }
        var pos = 0
        fun seq(dentro: Boolean): No {
            val partes = ArrayList<No>()
            while (pos < toks.size) {
                val t = toks[pos]
                when {
                    t == "[" -> {
                        pos++
                        val alts = arrayListOf(seq(true))
                        while (pos < toks.size && toks[pos] == "|") {
                            pos++
                            alts += seq(true)
                        }
                        require(pos < toks.size && toks[pos] == "]") { "falta ']' em $molde" }
                        pos++
                        partes += Alt(alts)
                    }
                    t == "|" || t == "]" -> {
                        require(dentro) { "'$t' solto em $molde" }
                        return Seq(partes)
                    }
                    t.startsWith("{") -> { partes += Ref(t.substring(1, t.length - 1)); pos++ }
                    t.startsWith("«") -> { partes += Conc(t.substring(1, t.length - 1)); pos++ }
                    else -> { partes += Lit(t); pos++ }
                }
            }
            return Seq(partes)
        }
        val arv = seq(false)
        require(pos == toks.size) { "molde mal fechado: $molde" }
        return arv
    }

    private val FORMAS_COISA = setOf("um", "de", "em", "a", "com", "por", "tu", "eu", "nu")

    /** "cozinha.pratos.um" → ("cozinha.pratos", "um"); "horta.plantas" → ("horta.plantas", ""). */
    private fun listaForma(s: String): Pair<String, String> {
        val f = s.substringAfterLast('.', "")
        return if (f in FORMAS_COISA) s.substringBeforeLast('.') to f else s to ""
    }

    /** A gramática, lida do [CavaqueiraGramatica] na primeira vez que é precisa. */
    private object G {
        val regras = HashMap<String, Regra>()
        val listas = HashMap<String, List<Coisa>>()
        val temas: List<String> = CavaqueiraGramatica.TEMAS.split(' ')
        val coisaDoTema: Map<String, String> = CavaqueiraGramatica.COISA_DO_TEMA.split(' ').associate { it.substringBefore('=') to it.substringAfter('=') }
        val nomesF = CavaqueiraGramatica.NOMES_F.split(' ')
        val nomesM = CavaqueiraGramatica.NOMES_M.split(' ')
        val familia = CavaqueiraGramatica.FAMILIA.split(' ').map { it.substringBefore(':') to it.substringAfter(':')[0] }
        val animais = CavaqueiraGramatica.ANIMAIS.split(' ').map { a -> a.split(':').let { it[1][0] to it[2] } }
        val nomesAnimal = CavaqueiraGramatica.NOMES_ANIMAL.split(' ')
        val encher: Map<String, List<String>> = CavaqueiraGramatica.ENCHER.lines().filter { ':' in it }
            .associate { it.substringBefore(':') to it.substringAfter(':').split('|') }
        val risos = encher.getValue("riso")
        val emojis = encher.getValue("emoji")
        val palavrasTema: Map<String, Set<String>> = CavaqueiraGramatica.PALAVRAS_TEMA.lines().filter { ':' in it }
            .associate { it.substringBefore(':') to it.substringAfter(':').split(' ').filter(String::isNotEmpty).toSet() }

        init {
            var regra: String? = null
            var lista: String? = null
            val moldes = ArrayList<No>()
            val pesos = ArrayList<Double?>()
            val coisas = ArrayList<Coisa>()
            fun fechar() {
                regra?.let { nome ->
                    regras[nome] = Regra(moldes.toList(), if (pesos.any { it != null }) DoubleArray(pesos.size) { pesos[it] ?: 1.0 } else null)
                }
                lista?.let { listas[it] = coisas.toList() }
                regra = null
                lista = null
                moldes.clear()
                pesos.clear()
                coisas.clear()
            }
            for (l in CavaqueiraGramatica.REGRAS.split('\n')) {
                when {
                    l.isEmpty() -> {}
                    l.startsWith("@") -> { fechar(); regra = l.substring(1) }
                    l.startsWith("%") -> { fechar(); lista = l.substring(1) }
                    regra != null -> {
                        require(l.endsWith("¶")) { "molde sem ¶: $l" }
                        val peso = l.substringBefore('\t')
                        pesos += if (peso == "-") null else peso.toDouble()
                        moldes += compilar(l.substring(peso.length + 1, l.length - 1))
                    }
                    lista != null -> l.split('\t').let { coisas += Coisa(it[0], it[1][0], it[2][0]) }
                }
            }
            fechar()
        }

        val listasCache = HashMap<String, List<Coisa>>()

        fun lista(nome: String): List<Coisa> = listas[nome] ?: throw IllegalStateException("lista desconhecida: $nome")

        fun tamanho(no: No): Double {
            if (no.tam >= 0) return no.tam
            val t = when (no) {
                is Lit, is Conc -> 1.0
                is Seq -> no.partes.fold(1.0) { acc, p -> acc * tamanho(p) }
                is Alt -> no.alts.sumOf { tamanho(it) }
                is Ref -> tamanhoRef(no.nome)
            }
            no.tam = t
            return t
        }

        private val tamRef = HashMap<String, Double>()

        fun tamanhoRef(nome: String): Double = tamRef[nome] ?: run {
            val t = when {
                nome in PESSOAS || nome.length > 2 && nome[1] == '.' && nome.substring(0, 1) in PESSOAS -> 1.0
                nome.startsWith("O:") -> lista(listaForma(nome.substring(2)).first).size.toDouble()
                else -> regra(nome).first.moldes.sumOf { tamanho(it) }
            }
            tamRef[nome] = t
            t
        }

        private val PESSOAS = setOf("S", "Q", "O", "A")

        /** "saude.estado.S" → (a regra saude.estado, "S"): uma regra com «X:..» que concorda com quem se diz. */
        fun regra(nome: String): Pair<Regra, String?> {
            regras[nome]?.let { return it to null }
            val base = nome.substringBeforeLast('.')
            val x = nome.substringAfterLast('.')
            val r = regras[base]
            if (r != null && x in setOf("S", "Q", "A")) return r to x
            throw IllegalStateException("regra desconhecida: $nome")
        }

        fun sortear(nome: String, est: Estado, sorte: Sorte): String = StringBuilder().also { regraEm(nome, est, sorte, it) }.toString()

        private fun regraEm(nome: String, est: Estado, sorte: Sorte, sb: StringBuilder) {
            val (r, x) = regra(nome)
            val acum = r.acum ?: acumulado(r.pesos ?: DoubleArray(r.moldes.size) { tamanho(r.moldes[it]) }).also { r.acum = it }
            val antes = est.x
            if (x != null) est.x = x
            try {
                gerar(r.moldes[sorte.indice(acum)], est, sorte, sb)
            } finally {
                est.x = antes
            }
        }

        private fun gerar(no: No, est: Estado, sorte: Sorte, sb: StringBuilder) {
            when (no) {
                is Lit -> sb.append(no.s)
                is Seq -> for (p in no.partes) gerar(p, est, sorte, sb)
                is Alt -> {
                    val acum = no.acum ?: acumulado(DoubleArray(no.alts.size) { tamanho(no.alts[it]) }).also { no.acum = it }
                    gerar(no.alts[sorte.indice(acum)], est, sorte, sb)
                }
                is Conc -> sb.append(est.concorda(no.spec))
                is Ref -> ref(no.nome, est, sorte, sb)
            }
        }

        private fun ref(nome: String, est: Estado, sorte: Sorte, sb: StringBuilder) {
            val forma = if (nome.length > 2 && nome[1] == '.') nome.substring(2) else ""
            when {
                nome == "S" || nome.startsWith("S.") -> sb.append(est.formaS(forma))
                nome == "Q" || nome.startsWith("Q.") -> sb.append(est.Q!!.forma(forma, est.quem))
                nome == "A" || nome.startsWith("A.") -> sb.append(est.ctx.animal.forma(forma))
                nome == "O" || nome.startsWith("O.") -> sb.append(est.O!!.forma(forma))
                nome.startsWith("O:") -> {
                    val (l, f) = listaForma(nome.substring(2))
                    val c = sorte.escolha(lista(l))
                    est.O = c
                    sb.append(c.forma(f))
                }
                else -> regraEm(nome, est, sorte, sb)
            }
        }

        private fun acumulado(pesos: DoubleArray): DoubleArray {
            val a = DoubleArray(pesos.size)
            var s = 0.0
            for (i in pesos.indices) {
                s += pesos[i]
                a[i] = s
            }
            return a
        }
    }

    /** Para os testes: todas as regras se compilam e se sorteiam (a gramática vem de um ficheiro gerado). */
    internal fun regras(): Set<String> = G.regras.keys

    // ------------------------------------------------------------------ sorte

    /** Números ao acaso tirados do ChaCha20 com a chave dada (a mesma chave dá sempre os mesmos). */
    internal class Sorte(chave: ByteArray) {
        private val motor = ChaCha7539Engine().apply {
            init(true, ParametersWithIV(KeyParameter(java.security.MessageDigest.getInstance("SHA-256").digest(chave)), ByteArray(12)))
        }
        private val buf = ByteArray(512)
        private var pos = buf.size

        private fun byte(): Int {
            if (pos == buf.size) {
                java.util.Arrays.fill(buf, 0)
                motor.processBytes(buf, 0, buf.size, buf, 0)
                pos = 0
            }
            return buf[pos++].toInt() and 0xff
        }

        private fun u32(): Long = ((byte().toLong() shl 24) or (byte().toLong() shl 16) or (byte().toLong() shl 8) or byte().toLong())

        /** Um inteiro de 0 a 2^n - 1 (n até 31). */
        fun bits(n: Int): Int = if (n == 0) 0 else (u32() ushr (32 - n)).toInt()

        /** Um real em [0, 1). */
        fun real(): Double = ((u32() ushr 5) * 67108864.0 + (u32() ushr 6)) / 9007199254740992.0

        /** Um inteiro de 0 a n - 1, sem viés. */
        fun inteiro(n: Int): Int {
            require(n > 0)
            val limite = (1L shl 32) - (1L shl 32) % n
            while (true) {
                val x = u32()
                if (x < limite) return (x % n).toInt()
            }
        }

        fun <T> escolha(xs: List<T>): T = xs[inteiro(xs.size)]

        /** O índice escolhido com os pesos acumulados [acum]. */
        fun indice(acum: DoubleArray): Int {
            val x = real() * acum[acum.size - 1]
            for (i in acum.indices) if (x < acum[i]) return i
            return acum.size - 1
        }

        fun <T> baralhar(xs: List<T>): List<T> {
            val a = xs.toMutableList()
            for (i in a.size - 1 downTo 1) {
                val j = inteiro(i + 1)
                val t = a[i]
                a[i] = a[j]
                a[j] = t
            }
            return a
        }

        fun <T> amostra(xs: List<T>, n: Int): List<T> = baralhar(xs).take(n)
    }
}
