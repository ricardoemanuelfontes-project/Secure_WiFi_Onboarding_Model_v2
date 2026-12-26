package app.reczi.pgp.core

import java.util.PriorityQueue
import kotlin.random.Random

/**
 * CANCIONEIRO (1.8): o disfarce em poema, feito de novo. Os bytes viram um poema em português com
 * título, estrofes, rima e métrica, e quem responde pode responder em desgarrada.
 *
 * O poema da 1.7 ([Poem]) era apanhado por qualquer detetor de estatística com 16 versos
 * (pesquisa/detetor/RELATORIO.md): moldes que se repetem, faltam as palavras mais comuns, nunca há
 * "!" nem "?", quase não rima. Este foi desenhado e medido em Python (pesquisa/poema) contra poesia
 * portuguesa verdadeira, e só depois passou para aqui.
 *
 * COMO ESCREVE
 * - Os dados vão só nas palavras de conteúdo: substantivos (com género), adjetivos, verbos
 *   intransitivos, verbos transitivos e as palavras de rima (substantivos por classe de rima).
 * - Cada lista tem um código de Huffman canónico feito com a frequência das palavras no português
 *   (achatada), por isso cada palavra aparece com a frequência que tem na língua: escrever é
 *   "descomprimir" bits ao acaso em palavras. Uma palavra leva em média 6 a 9 bits.
 * - Tudo o resto é sorteado e não leva dados: o tema e o título, os moldes dos versos (315), o
 *   número (singular ou plural), as palavras de ligação, os determinantes ("o barco" ou "aquele
 *   barco"), a pontuação e as maiúsculas.
 * - Para cada verso, o escritor experimenta muitos moldes com os mesmos bits e fica com o que rima
 *   quando a estrofe pede rima e tem o número de sílabas mais perto da métrica do poema.
 *
 * COMO LÊ
 * Ignora tudo o que não é palavra das listas (maiúsculas, acentos, pontuação, quebras de linha,
 * palavras de ligação, título) e junta os códigos das palavras pela ordem em que aparecem. Por isso
 * mudar as quebras de linha ou a pontuação não estraga nada. O que sobra no fim (o último verso
 * acaba a estrofe com bits ao acaso) é ignorado pelo selo v5 do [Disguise], que guarda o tamanho.
 *
 * O FORMATO são as listas, as suas formas, os pesos e os tempos dos verbos ([CancioneiroLexico]):
 * NUNCA mudar. Os moldes, os temas e a pontuação podem mudar, desde que nenhuma palavra que não
 * leva dados seja forma de uma palavra das listas (o `CancioneiroTest` confirma as duas coisas).
 */
internal object Cancioneiro {
    /** Uma palavra de uma lista: o lema, as formas que o leitor conhece e o género ('m' ou 'f'). */
    class Palavra(val lema: String, val formas: List<String>, val genero: Char, val peso: Int)

    /** Uma lista de palavras com o seu código de Huffman canónico. */
    class Lista(val nome: String, val palavras: List<Palavra>) {
        val codigos: Array<String> = huffman(palavras.map { it.peso.toLong() })
        private val porCodigo: Map<Int, Int> = codigos.withIndex().associate { (i, c) -> chave(c.length, if (c.isEmpty()) 0 else c.toInt(2)) to i }

        /** Lê bits até formar o código de uma palavra (os códigos não são prefixo uns dos outros). */
        fun ler(bits: Bits): Palavra {
            var v = 0
            var n = 0
            while (true) {
                porCodigo[chave(n, v)]?.let { return palavras[it] }
                check(n < 24) { "código impossível" }
                v = (v shl 1) or bits.bit()
                n++
            }
        }

        private fun chave(n: Int, v: Int) = (n shl 24) or v
    }

    class Tema(val nome: String, val nomes: List<Palavra>, val titulos: List<String>) {
        val dobradas: Set<String> = nomes.flatMap { it.formas.map(Prose::fold) }.toSet()
    }

    /** A que poema se responde em desgarrada: o tema dele e a classe de rima do último verso. */
    data class Desafio(val tema: String, val classe: String?)

    // -----------------------------------------------------------------------------------------
    // Morfologia (a mesma do verso.py)

    private const val VOGAIS = "aeiouãáéíóúâêôõ"

    internal fun plural(w: String): String {
        if (w.endsWith("ão")) return w.dropLast(2) + "ões"
        if (w.last() in VOGAIS) return w + "s"
        if (w.last() in "rz") return w + "es"
        if (w.endsWith("m")) return w.dropLast(1) + "ns"
        for ((a, b) in listOf("al" to "ais", "el" to "éis", "ol" to "óis", "ul" to "uis", "il" to "is")) {
            if (w.endsWith(a)) return w.dropLast(2) + b
        }
        if (w.endsWith("s")) return w
        throw IllegalArgumentException(w)
    }

    internal fun formasAdj(e: String): List<String> {
        val p = e.split("/")
        if (p.size == 4) return p
        val m = p[0]
        if (p.size == 2) return listOf(m, p[1], plural(m), plural(p[1]))
        return when {
            m.endsWith("o") -> listOf(m, m.dropLast(1) + "a", m + "s", m.dropLast(1) + "as")
            m.endsWith("e") -> listOf(m, m, m + "s", m + "s")
            m.endsWith("dor") || m.endsWith("tor") -> listOf(m, m + "a", m + "es", m + "as")
            m.last() in "rzml" -> listOf(m, m, plural(m), plural(m))
            m.endsWith("u") -> listOf(m, m + "a", m + "s", m + "as")
            else -> throw IllegalArgumentException(e)
        }
    }

    internal val PESSOAS = listOf("1s", "2s", "3s", "1p", "3p")

    /** Todas as formas de um verbo regular, com as exceções escritas na entrada ("dormir:p1s=durmo,s1s=durma"). */
    internal fun conjugar(e: String): Map<String, String> {
        val inf = e.substringBefore(':')
        val over = if (':' in e) e.substringAfter(':').split(",").associate { it.substringBefore('=') to it.substringAfter('=') } else emptyMap()
        val st = inf.dropLast(2)
        val t = inf.takeLast(2)
        val f = HashMap<String, String>()
        f["inf"] = inf
        val pres: List<String>
        val pret: List<String>
        val imp: List<String>
        val sub: List<String>
        val ger: String
        var stE1 = st
        var stS = st
        var stP1 = st
        if (t == "ar") {
            pres = listOf("o", "as", "a", "amos", "am")
            pret = listOf("ei", "aste", "ou", "ámos", "aram")
            imp = listOf("ava", "avas", "ava", "ávamos", "avam")
            sub = listOf("e", "es", "e", "emos", "em")
            ger = "ando"
            when {
                st.endsWith("c") -> { stE1 = st.dropLast(1) + "qu"; stS = stE1 }
                st.endsWith("g") -> { stE1 = st.dropLast(1) + "gu"; stS = stE1 }
                st.endsWith("ç") -> { stE1 = st.dropLast(1) + "c"; stS = stE1 }
            }
        } else {
            when (t) {
                "er" -> { pres = listOf("o", "es", "e", "emos", "em"); pret = listOf("i", "este", "eu", "emos", "eram"); ger = "endo" }
                "ir" -> { pres = listOf("o", "es", "e", "imos", "em"); pret = listOf("i", "iste", "iu", "imos", "iram"); ger = "indo" }
                else -> throw IllegalArgumentException(e)
            }
            imp = listOf("ia", "ias", "ia", "íamos", "iam")
            sub = listOf("a", "as", "a", "amos", "am")
            when {
                st.endsWith("c") -> { stP1 = st.dropLast(1) + "ç"; stS = stP1 }
                st.endsWith("g") -> { stP1 = st.dropLast(1) + "j"; stS = stP1 }
            }
        }
        val fut = listOf("ei", "ás", "á", "emos", "ão")
        val cond = listOf("ia", "ias", "ia", "íamos", "iam")
        for ((k, pe) in PESSOAS.withIndex()) {
            f["p$pe"] = (if (k == 0) stP1 else st) + pres[k]
            f["e$pe"] = (if (k == 0) stE1 else st) + pret[k]
            f["i$pe"] = st + imp[k]
            f["s$pe"] = stS + sub[k]
            f["f$pe"] = inf + fut[k]
            f["c$pe"] = inf + cond[k]
        }
        f["ger"] = st + ger
        over["s1s"]?.let { b -> f["s1s"] = b; f["s2s"] = b + "s"; f["s3s"] = b; f["s1p"] = b.dropLast(1) + "amos"; f["s3p"] = b + "m" }
        over["i1s"]?.let { b -> f["i1s"] = b; f["i2s"] = b + "s"; f["i3s"] = b; f["i1p"] = b.dropLast(1) + "amos"; f["i3p"] = b + "m" }
        for ((k, v) in over) if (k != "s1s" && k != "i1s") f[k] = v
        f["ordem"] = f.getValue("p3s")
        f["naoordem"] = f.getValue("s2s")
        return f
    }

    // -----------------------------------------------------------------------------------------
    // Códigos de Huffman canónicos (pesos inteiros; desempate pela ordem na lista)

    internal fun huffman(pesos: List<Long>): Array<String> {
        val n = pesos.size
        if (n == 1) return arrayOf("")
        class No(val w: Long, val o: Int, val id: Int)
        val h = PriorityQueue<No>(compareBy<No>({ it.w }, { it.o }, { it.id }))
        pesos.forEachIndexed { i, w -> h.add(No(w, i, i)) }
        val pai = IntArray(2 * n)
        var prox = n
        while (h.size > 1) {
            val a = h.poll()
            val b = h.poll()
            pai[a.id] = prox
            pai[b.id] = prox
            h.add(No(a.w + b.w, minOf(a.o, b.o), prox))
            prox++
        }
        val raiz = h.poll().id
        val comp = IntArray(n) { i -> var k = 0; var x = i; while (x != raiz) { x = pai[x]; k++ }; k }
        val ordem = (0 until n).sortedWith(compareBy({ comp[it] }, { it }))
        val codigos = Array(n) { "" }
        var c = 0L
        var ultimo = comp[ordem[0]]
        for ((j, i) in ordem.withIndex()) {
            if (j > 0) {
                c = (c + 1) shl (comp[i] - ultimo)
                ultimo = comp[i]
            }
            codigos[i] = java.lang.Long.toBinaryString(c).padStart(comp[i], '0')
        }
        return codigos
    }

    // -----------------------------------------------------------------------------------------
    // O léxico (ver CancioneiroLexico)

    val TEMPOS: List<String> = CancioneiroLexico.TEMPOS.split(" ")

    private fun entradas(bloco: String) = bloco.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    private fun semPeso(e: String): Pair<String, Int> = e.substringBeforeLast('#') to e.substringAfterLast('#').toInt()

    val N: Lista = Lista("N", listOf('m' to CancioneiroLexico.NOMES_M, 'f' to CancioneiroLexico.NOMES_F).flatMap { (g, bloco) ->
        entradas(bloco).map { e ->
            val (txt, peso) = semPeso(e)
            val sg = txt.substringBefore('/')
            Palavra(sg, listOf(sg, if ('/' in txt) txt.substringAfter('/') else plural(sg)), g, peso)
        }
    })

    val A: Lista = Lista("A", entradas(CancioneiroLexico.ADJETIVOS).map { e ->
        val (txt, peso) = semPeso(e)
        val f = formasAdj(txt)
        Palavra(f[0], f, 'm', peso)
    })

    private fun verbos(nome: String, bloco: String) = Lista(nome, entradas(bloco).map { e ->
        val (txt, peso) = semPeso(e)
        val f = conjugar(txt)
        Palavra(f.getValue("inf"), TEMPOS.map { f.getValue(it) }, 'm', peso)
    })

    val VI: Lista = verbos("VI", CancioneiroLexico.VERBOS_I)
    val VT: Lista = verbos("VT", CancioneiroLexico.VERBOS_T)

    /** Palavras de rima por classe; a classe é a terminação a partir da vogal tónica ([rima]). */
    val RIMAS: Map<String, Lista> = CancioneiroLexico.RIMAS.trim().lines().associate { linha ->
        val classe = linha.substringBefore(':').trim()
        classe to Lista("R:$classe", entradas(linha.substringAfter(':')).map { e ->
            val (txt, peso) = semPeso(e)
            Palavra(txt.substringBefore('/'), listOf(txt.substringBefore('/')), txt.substringAfter('/')[0], peso)
        })
    }

    val TEMAS: Map<String, Tema> = CancioneiroLexico.TEMAS.trim().lines().associate { linha ->
        val nome = linha.substringBefore(':').trim()
        val (ws, titulos) = linha.substringAfter(':').split(';')
        nome to Tema(nome, entradas(ws).map { w ->
            val sg = w.substringBefore('/')
            Palavra(sg, listOf(sg, plural(sg)), w.substringAfter('/')[0], 1)
        }, titulos.split('|').map { it.trim() })
    }
    private val NOMES_TEMAS = TEMAS.keys.sorted()

    private val VERBOS_MOLDE: Map<String, Map<String, List<String>>> = CancioneiroLexico.VERBOS_MOLDE.trim().lines().associate { linha ->
        linha.substringBefore(':').trim() to linha.substringAfter(':').split(';').associate { p ->
            p.substringBefore('=').trim() to p.substringAfter('=').split(',').map { it.trim() }
        }
    }

    /** Determinantes que concordam: masculino singular, feminino singular, masculino plural, feminino plural. */
    internal val DET: Map<String, List<String>> = listOf(
        "o a os as", "um uma uns umas", "do da dos das", "no na nos nas", "ao à aos às", "pelo pela pelos pelas",
        "num numa nuns numas", "dum duma duns dumas", "meu minha meus minhas", "teu tua teus tuas", "seu sua seus suas",
        "nosso nossa nossos nossas", "este esta estes estas", "esse essa esses essas", "aquele aquela aqueles aquelas",
        "deste desta destes destas", "desse dessa desses dessas", "neste nesta nestes nestas", "nesse nessa nesses nessas",
        "daquele daquela daqueles daquelas", "naquele naquela naqueles naquelas", "todo toda todos todas",
        "outro outra outros outras", "tanto tanta tantos tantas", "nenhum nenhuma nenhuns nenhumas",
        "algum alguma alguns algumas", "quanto quanta quantos quantas", "cada cada cada cada", "pouco pouca poucos poucas",
        "muito muita muitos muitas", "certo certa certos certas",
    ).associate { s -> s.split(" ").let { it[0] to it } }

    /** A primeira linha da resposta em desgarrada (não leva dados). */
    val DESAFIO = listOf(
        "Vou dizer-te o que sei", "E digo-te o que sei", "Já que vens ao desafio", "Aceito o teu desafio",
        "Disseste o que querias", "Também eu tenho que dizer", "Pois então, aqui vai", "Agora é a minha vez",
    )

    internal val FIM_DE_FRASE = listOf("" to 33, "," to 36, "." to 8, ";" to 7, ":" to 3, "…" to 4, "—" to 1)
    internal val FIM_DE_ESTROFE = listOf("." to 52, "!" to 14, "…" to 14, "" to 12, "?" to 2, ";" to 3, ":" to 3)
    /** O último verso do poema acaba sempre a fechar (nunca em vírgula, dois pontos ou sem nada). */
    internal val FIM_DO_POEMA = listOf("." to 70, "!" to 14, "…" to 14, "?" to 2)
    internal val TROCA_DET = mapOf(
        "o" to listOf("este" to 3, "esse" to 2, "aquele" to 3, "um" to 6, "outro" to 1),
        "do" to listOf("deste" to 3, "desse" to 2, "daquele" to 3, "dum" to 4),
        "no" to listOf("neste" to 3, "nesse" to 2, "naquele" to 3, "num" to 4),
    )

    // -----------------------------------------------------------------------------------------
    // Moldes. Fichas separadas por espaços:
    //   N1 N2... substantivo (dados), N1s / N1p força singular / plural; A1 adjetivo que concorda com N1;
    //   VI1.p VT1.p verbo que concorda com N1 no presente (p e i s f c = presente, pretérito, imperfeito,
    //   conjuntivo, futuro, condicional); VI.1s.e verbo na 1.ª pessoa do pretérito; VT.inf VT.ger
    //   VT.ordem VT.naoordem; T substantivo do tema (decoração); AT / VIT.p concordam com o tema;
    //   o1 do1 meu1... determinantes que concordam com N1 (ou oT com o tema);
    //   @ser1.p / @ser.1s.p verbos dos moldes (não levam dados); o resto é literal.
    // Acabar em "?", "!", "…" ou ":" fixa o fim; senão o fim do verso é sorteado.

    /** Uma ficha de um molde: [tipo] N A V M T D ou L (literal); [a] e [b] dependem do tipo. */
    class Ficha(val tipo: Char, val ref: String? = null, val a: String = "", val b: String = "", val txt: String = "")

    private val R_N = Regex("N(\\d)([sp]?)")
    private val R_A = Regex("A(\\d|T)")
    private val R_V = Regex("V([IT])(\\d|T)?\\.(.+)")
    private val R_M = Regex("@([a-z]+)(\\d|T)?\\.(.+)")
    private val R_D = Regex("([a-z]+)(\\d|T)")

    internal fun lerMolde(s: String): List<Ficha> = s.split(" ").filter { it.isNotEmpty() }.map { t ->
        R_N.matchEntire(t)?.let { return@map Ficha('N', it.groupValues[1], it.groupValues[2]) }
        R_A.matchEntire(t)?.let { return@map Ficha('A', it.groupValues[1]) }
        R_V.matchEntire(t)?.let { return@map Ficha('V', it.groupValues[2].ifEmpty { null }, it.groupValues[1], it.groupValues[3]) }
        R_M.matchEntire(t)?.let { return@map Ficha('M', it.groupValues[2].ifEmpty { null }, it.groupValues[1], it.groupValues[3]) }
        if (t == "T" || t == "Tp") return@map Ficha('T', "T", if (t == "Tp") "p" else "")
        R_D.matchEntire(t)?.let { if (it.groupValues[1] in DET) return@map Ficha('D', it.groupValues[2], it.groupValues[1]) }
        Ficha('L', txt = t)
    }

    val MOLDES: List<String> = CancioneiroLexico.MOLDES.trim().lines()
    private val FICHAS: List<List<Ficha>> = MOLDES.map(::lerMolde)

    // -----------------------------------------------------------------------------------------
    // Leitura: forma sem acentos → (lista, palavra)

    private class Lugar(val lista: Lista, val indice: Int)

    private val INDICE: Map<String, Lugar> = HashMap<String, Lugar>().also { m ->
        for (l in listOf(N, A, VI, VT) + RIMAS.values) {
            for ((i, p) in l.palavras.withIndex()) for (f in p.formas) m[Prose.fold(f)] = Lugar(l, i)
        }
    }

    /**
     * Os bytes de um poema: os códigos das palavras das listas, pela ordem do texto, em bytes (os
     * bits que não chegam a um byte ficam de fora). Nunca falha: um texto qualquer dá bytes
     * quaisquer, que o selo do [Disguise] recusa.
     */
    fun read(text: String): ByteArray {
        val bits = java.io.ByteArrayOutputStream()
        var acc = 0
        var n = 0
        for (w in Prose.words(text)) {
            val lugar = INDICE[w] ?: continue
            for (c in lugar.lista.codigos[lugar.indice]) {
                acc = (acc shl 1) or (c - '0')
                if (++n == 8) {
                    bits.write(acc)
                    acc = 0
                    n = 0
                }
            }
        }
        return bits.toByteArray()
    }

    /**
     * 1.13: os poemas de um texto que traz mais do que um (a mensagem e o isco), cortado em cada linha que é
     * um título da app. Com menos de dois títulos, devolve uma lista vazia (o texto é um poema só).
     */
    fun poemas(text: String): List<String> {
        val linhas = text.lines()
        // Só uma linha curta pode ser um título: um texto colado enorme não passa outra vez pela normalização toda.
        val titulos = linhas.indices.filter { i ->
            linhas[i].length <= TITULO_MAX && Prose.words(linhas[i]).let { it.isNotEmpty() && it in TITULOS }
        }
        if (titulos.size < 2) return emptyList()
        val cortes = (listOf(0) + titulos + linhas.size).distinct().sorted()
        return cortes.zipWithNext { a, b -> linhas.subList(a, b).joinToString("\n") }.filter { it.isNotBlank() }.take(8)
    }

    private val TITULOS: Set<List<String>> by lazy { TEMAS.values.flatMap { t -> t.titulos.map { Prose.words(it) } }.toSet() }
    private val TITULO_MAX: Int by lazy { 2 * TEMAS.values.flatMap { it.titulos }.maxOf { it.length } + 8 }

    /**
     * O tema e a rima do último verso de um poema recebido, para a resposta em desgarrada. O tema é
     * o do título (cada título é de um só tema) ou, sem título, o que tem mais palavras no texto; a
     * classe de rima só conta se for uma das listas de rimas.
     */
    fun desafio(text: String): Desafio? {
        val linhas = text.trim().lines().filter { it.isNotBlank() }
        if (linhas.size < 2) return null
        // O título diz o tema (cada título é de um só tema); sem título, o tema mais falado no poema.
        val titulo = Prose.words(linhas.first())
        val ws = Prose.words(text)
        val tema = NOMES_TEMAS.firstOrNull { t -> TEMAS.getValue(t).titulos.any { Prose.words(it) == titulo } }
            ?: NOMES_TEMAS.maxByOrNull { t -> ws.count { it in TEMAS.getValue(t).dobradas } } ?: return null
        val ultima = linhas.last().lowercase().split(Regex("[^a-záéíóúâêôãõàçü]+")).lastOrNull { it.isNotEmpty() }
        return Desafio(tema, ultima?.let(::rima)?.takeIf { it in RIMAS })
    }

    // -----------------------------------------------------------------------------------------
    // Sílabas métricas e rima (as aproximações do detetor, pesquisa/detetor/texto.py)

    private const val V = "aeiouáéíóúâêôãõü"
    private const val TONICO = "áéíóúâêô"
    private const val TIL = "ãõ"
    private val OXITONAS = listOf("i", "is", "u", "us", "r", "l", "z", "x", "im", "ins", "um", "uns", "om", "ons", "n")

    private fun nucleos(w: String): List<IntArray> {
        val res = ArrayList<IntArray>(4)
        var i = 0
        val n = w.length
        while (i < n) {
            val c = w[i]
            if (c !in V) { i++; continue }
            if ((c == 'u' || c == 'ü') && i > 0 && (w[i - 1] == 'q' || w[i - 1] == 'g') && i + 1 < n && w[i + 1] in V) { i++; continue }
            var j = i + 1
            if (j < n) {
                val d = w[j]
                if ((c in "aeoáéóâêô" && (d == 'i' || d == 'u')) || (c == 'u' && d == 'i') || (c == 'i' && d == 'u') || (c in TIL && (d == 'o' || d == 'e'))) j++
            }
            res.add(intArrayOf(i, j))
            i = j
        }
        return res
    }

    private fun tonica(w: String, nuc: List<IntArray>): Int {
        for (k in nuc.indices.reversed()) if ((nuc[k][0] until nuc[k][1]).any { w[it] in TONICO }) return k
        for (k in nuc.indices.reversed()) if ((nuc[k][0] until nuc[k][1]).any { w[it] in TIL }) return k
        if (nuc.size == 1) return 0
        return if (OXITONAS.any { w.endsWith(it) }) nuc.size - 1 else nuc.size - 2
    }

    /** A terminação a partir da vogal tónica, sem acentos ("saudade" → "ade", "solidão" → "ao"). */
    internal fun rima(w: String): String? {
        val nuc = nucleos(w)
        if (nuc.isEmpty()) return null
        var r = Prose.fold(w.substring(nuc[tonica(w, nuc)][0]).replace("ç", "s")).replace("ss", "s")
        if (r.endsWith("z")) r = r.dropLast(1) + "s"
        return r
    }

    /** Sílabas métricas de um verso, com sinalefa, contadas até à tónica da última palavra. */
    internal fun silabas(ws0: List<String>): Int {
        val ws = ws0.filter { nucleos(it).isNotEmpty() }
        if (ws.isEmpty()) return 0
        var total = ws.sumOf { nucleos(it).size }
        for (x in 0 until ws.size - 1) {
            val a = ws[x]
            val b = ws[x + 1]
            if (a.last() in "aeo" && (b[0] in V || (b[0] == 'h' && b.length > 1 && b[1] in V))) total--
        }
        val nuc = nucleos(ws.last())
        return total - (nuc.size - 1 - tonica(ws.last(), nuc))
    }

    internal const val LETRAS = "abcdefghijklmnopqrstuvwxyzáéíóúâêôãõàçü"
    internal fun ePalavra(w: String) = w.isNotEmpty() && w.all { it.lowercaseChar() in LETRAS }

    // -----------------------------------------------------------------------------------------
    // Escrever

    /**
     * Escreve [raw] num poema. [desafio]: o poema a que se responde (ver [desafio]); a primeira
     * estrofe começa então por um verso de desafio e rima com o último verso dele, no mesmo tema.
     */
    fun write(raw: ByteArray, desafio: Desafio? = null, random: Random = Prose.SECURE): String =
        Escritor(random).poema(raw, desafio?.takeIf { it.tema in TEMAS })

    /** Lê os bits dos dados; quando acabam, dá bits ao acaso (o leitor ignora o que vier a mais). */
    class Bits(private val dados: ByteArray, private val rng: Random) {
        var i = 0
        private val total = dados.size * 8
        val acabou get() = i >= total

        fun bit(): Int {
            val r = if (i < total) (dados[i ushr 3].toInt() ushr (7 - (i and 7))) and 1 else rng.nextInt(2)
            i++
            return r
        }
    }

    private class Nome(var n: Char, var g: Char = 'm', var txt: String? = null)

    private class Opcao(val molde: Int, val pal: List<String>, val fim: Int, val rima: String?, val ultima: String, val silabas: Int, val nomes: Set<String>)

    internal fun <T> Random.escolhe(itens: List<Pair<T, Int>>): T {
        var r = nextInt(itens.sumOf { it.second })
        for ((x, w) in itens) {
            if (r < w) return x
            r -= w
        }
        return itens.last().first
    }

    internal fun <T> Random.um(itens: List<T>): T = itens[nextInt(itens.size)]

    internal fun fimDeDados(fs: List<Ficha>): Boolean {
        for (f in fs.asReversed()) {
            if (f.tipo == 'L' && f.txt.none { it.lowercaseChar() in LETRAS }) continue
            return f.tipo == 'N' || f.tipo == 'A' || f.tipo == 'V'
        }
        return false
    }

    internal fun acabaEmN(fs: List<Ficha>): Boolean {
        val k = fs.indexOfLast { it.tipo == 'N' }
        return k >= 0 && fs.subList(k + 1, fs.size).all { it.tipo == 'L' && it.txt.none { c -> c.lowercaseChar() in LETRAS } } && fs[k].a != "p"
    }

    private val FIM_DE_DADOS: List<Int> = FICHAS.indices.filter { fimDeDados(FICHAS[it]) }
    private val ACABA_EM_N: List<Int> = FICHAS.indices.filter { acabaEmN(FICHAS[it]) }

    private class Escritor(val rng: Random) {
        var meta = 10
        private var nomesDoVerso: Set<String> = emptySet()

        fun poema(dados: ByteArray, desafio: Desafio?): String {
            val bits = Bits(dados, rng)
            val tema = TEMAS.getValue(desafio?.tema ?: rng.um(NOMES_TEMAS))
            val titulo = rng.um(tema.titulos)
            meta = rng.escolhe(listOf(10 to 40, 12 to 18, 8 to 16, 11 to 14, 7 to 12))
            val estrofes = ArrayList<List<String>>()
            val recentes = ArrayList<Int>()
            var primeira = true
            while (!bits.acabou || estrofes.isEmpty()) {
                val padrao = if (primeira && desafio != null) listOf(null, "A", null, "A")
                else esquema(rng.escolhe(listOf(2 to 5, 3 to 11, 4 to 44, 5 to 8, 6 to 6, 8 to 10)))
                val rimas = HashMap<String, Pair<String, MutableSet<String>>>()
                if (primeira && desafio?.classe != null && desafio.classe in RIMAS) rimas["A"] = desafio.classe to HashSet()
                val est = ArrayList<String>()
                for ((j, g) in padrao.withIndex()) {
                    if (primeira && desafio != null && j == 0) {
                        est += rng.um(DESAFIO)
                        continue
                    }
                    est += linha(bits, tema, rimas, g, recentes, j == padrao.size - 1)
                }
                primeira = false
                estrofes += est
            }
            return cap(titulo) + "\n\n" + estrofes.joinToString("\n\n") { it.joinToString("\n") }
        }

        /** Que versos rimam na estrofe (null = livre; a mesma letra = rimam entre si). O último rima sempre. */
        private fun esquema(tam: Int): List<String?> = when (tam) {
            2 -> listOf("A", "A")
            3 -> listOf("A", null, "A")
            4 -> rng.escolhe(listOf(listOf(null, "A", null, "A") to 60, listOf("A", "B", "A", "B") to 25, listOf("A", "A", "B", "B") to 15))
            5 -> listOf(null, "A", null, null, "A")
            6 -> listOf(null, "A", null, "A", null, "A")
            else -> listOf(null, "A", null, "A", null, "B", null, "B")
        }

        /** Um verso: experimenta vários moldes com os mesmos bits e fica com o que rima e mede melhor. */
        private fun linha(bits: Bits, tema: Tema, rimas: MutableMap<String, Pair<String, MutableSet<String>>>, g: String?, recentes: MutableList<Int>, ultimo: Boolean): String {
            val janela = recentes.takeLast(60).toHashSet()
            val livres = FICHAS.indices.filter { it !in janela }
            val amostra = if (g != null) FIM_DE_DADOS.filter { it !in janela } else amostra(livres, 40)
            val i0 = bits.i
            var ops = ArrayList<Opcao>()
            for (m in amostra) {
                bits.i = i0
                opcao(bits, m, tema, null)?.let { ops += it }
            }
            if (g != null) {
                val dela = rimas[g]
                var boas = if (dela != null) ops.filter { it.rima == dela.first && it.ultima !in dela.second } else ops.filter { it.rima in RIMAS }
                if (boas.isEmpty()) {
                    // Nenhum molde rimou: o último substantivo vem da lista de rimas.
                    val term = dela?.first ?: rng.um(RIMAS.keys.sorted())
                    boas = ACABA_EM_N.filter { it !in janela }.mapNotNull { m -> bits.i = i0; opcao(bits, m, tema, term) }
                }
                if (boas.isNotEmpty()) ops = ArrayList(boas)
            }
            val melhor = ops.minOf { Math.abs(it.silabas - meta) }
            val o = rng.um(ops.filter { Math.abs(it.silabas - meta) == melhor })
            bits.i = o.fim
            recentes += o.molde
            if (g != null) rimas.getOrPut(g) { (o.rima ?: "") to HashSet() }.second += o.ultima
            // A última estrofe (os dados acabaram): este é o último verso do poema.
            val pal = fim(o.pal, if (!ultimo) 0 else if (bits.acabou) 2 else 1).map { w -> if (w in o.nomes && rng.nextDouble() < 0.09) cap(w) else w }
            return junta(pal)
        }

        private fun amostra(itens: List<Int>, k: Int): List<Int> {
            val a = itens.toMutableList()
            val n = minOf(k, a.size)
            for (i in 0 until n) {
                val j = i + rng.nextInt(a.size - i)
                val t = a[i]; a[i] = a[j]; a[j] = t
            }
            return a.subList(0, n)
        }

        private fun opcao(bits: Bits, m: Int, tema: Tema, fimRima: String?): Opcao? {
            val pal = verso(bits, FICHAS[m], tema, fimRima)
            val ws = pal.filter(::ePalavra).map { it.lowercase() }
            if (ws.isEmpty()) return null
            val ult = ws.last()
            return Opcao(m, pal, bits.i, fimRima ?: rima(ult), Prose.fold(ult), silabas(ws), nomesDoVerso)
        }

        /** Um verso com o molde dado. [fimRima]: classe de rima para o último substantivo. */
        private fun verso(bits: Bits, molde: List<Ficha>, tema: Tema, fimRima: String?): List<String> {
            val nomes = HashMap<String, Nome>()
            for (f in molde) if (f.tipo == 'N' && f.ref!! !in nomes) nomes[f.ref] = Nome(if (f.a.isNotEmpty()) f.a[0] else if (rng.nextDouble() < 0.28) 'p' else 's')
            val tn = rng.um(tema.nomes)
            nomes["T"] = Nome('s', tn.genero, tn.lema)
            val ultN = molde.indexOfLast { it.tipo == 'N' }
            // Palavras de dados pela ordem do verso (é a ordem em que o leitor as encontra).
            val dados = arrayOfNulls<Palavra>(molde.size)
            for ((i, f) in molde.withIndex()) when (f.tipo) {
                'N' -> {
                    val d = nomes.getValue(f.ref!!)
                    if (fimRima != null && i == ultN) {
                        val e = RIMAS.getValue(fimRima).ler(bits)
                        d.g = e.genero
                        d.n = 's'
                        d.txt = e.lema
                    } else {
                        val e = N.ler(bits)
                        d.g = e.genero
                        d.txt = if (d.n == 'p') e.formas[1] else e.formas[0]
                    }
                }
                'A' -> dados[i] = A.ler(bits)
                'V' -> dados[i] = (if (f.a == "I") VI else VT).ler(bits)
            }
            nomesDoVerso = nomes.filterKeys { it != "T" }.values.mapNotNull { it.txt }.toSet()
            val pal = ArrayList<String>(molde.size + 1)
            for ((k, f) in molde.withIndex()) pal += when (f.tipo) {
                'N' -> nomes.getValue(f.ref!!).txt!!
                'T' -> nomes.getValue("T").txt!!
                'A' -> nomes.getValue(f.ref!!).let { d -> dados[k]!!.formas[(if (d.g == 'm') 0 else 1) + (if (d.n == 'p') 2 else 0)] }
                'D' -> nomes.getValue(f.ref!!).let { d -> DET.getValue(outroDet(molde, k, f.a))[(if (d.g == 'm') 0 else 1) + (if (d.n == 'p') 2 else 0)] }
                'V' -> dados[k]!!.formas[TEMPOS.indexOf(tempo(f, nomes))]
                'M' -> verboDoMolde(f, nomes)
                else -> f.txt
            }
            return pal
        }

        private fun tempo(f: Ficha, nomes: Map<String, Nome>): String {
            val t = f.b
            if (t == "inf" || t == "ger" || t == "ordem" || t == "naoordem") return t
            val p = t.split(".")
            if (p.size == 2) return p[1] + p[0]
            return t + (if (nomes[f.ref]?.n == 'p') "3p" else "3s")
        }

        private fun verboDoMolde(f: Ficha, nomes: Map<String, Nome>): String {
            if (f.b == "inf") return f.a
            val p = f.b.split(".")
            val (pe, tp) = if (p.size == 2) p[0] to p[1] else (if (nomes[f.ref]?.n == 'p') "3p" else "3s") to p[0]
            return VERBOS_MOLDE.getValue(f.a).getValue(tp)[PESSOAS.indexOf(pe)]
        }

        /** Às vezes "o barco" passa a "aquele barco" ou "um barco" (não muda os dados). */
        private fun outroDet(molde: List<Ficha>, k: Int, d: String): String {
            val alt = TROCA_DET[d] ?: return d
            if (rng.nextDouble() >= 0.3) return d
            val antes = molde.getOrNull(k - 1)
            val depois = molde.getOrNull(k + 1)
            if (antes?.tipo == 'D' || depois?.tipo == 'D') return d // "todo o", "o meu": fica como está
            if (depois?.tipo == 'L' && depois.txt == "que") return d
            return rng.escolhe(alt)
        }

        /** A pontuação do fim do verso. [onde]: 0 no meio da estrofe, 1 no fim, 2 no fim do poema. */
        private fun fim(pal: List<String>, onde: Int): List<String> {
            if (onde == 2) {
                if (pal.isNotEmpty() && pal.last() in setOf("?", "!", "…")) return pal
                val sem = if (pal.isNotEmpty() && pal.last() in setOf(":", ";", ",")) pal.dropLast(1) else pal
                return sem + rng.escolhe(FIM_DO_POEMA)
            }
            if (pal.isNotEmpty() && pal.last() in setOf("?", "!", "…", ":")) return pal
            val p = rng.escolhe(if (onde == 1) FIM_DE_ESTROFE else FIM_DE_FRASE)
            return if (p.isEmpty()) pal else pal + p
        }
    }

    private val PONTUACAO = setOf(",", ".", ";", ":", "!", "?", "…", ")")
    private val MAIUSCULA = Regex("([.!?] )([a-záéíóúâêôãõç])")

    internal fun junta(pal: List<String>): String {
        val s = StringBuilder()
        for (w in pal) {
            when {
                w in PONTUACAO || w.startsWith("-") -> {
                    while (s.isNotEmpty() && s.last() == ' ') s.setLength(s.length - 1)
                    s.append(w)
                }
                w == "(" -> s.append(" (")
                s.endsWith("(") -> s.append(w)
                else -> s.append(if (s.isNotEmpty()) " " else "").append(w)
            }
        }
        val t = s.toString().replace("( ", "(").replace(MAIUSCULA) { it.groupValues[1] + it.groupValues[2].uppercase() }
        return cap(t.trim())
    }

    internal fun cap(s: String) = s.replaceFirstChar { it.uppercaseChar() }

    // -----------------------------------------------------------------------------------------
    // Para os testes: o que a app lê, para comparar com o protótipo (exportar.py)

    /** As palavras que nunca levam dados: as dos moldes, dos verbos dos moldes, dos temas, dos títulos e do desafio. */
    internal fun literais(): Set<String> {
        val lit = HashSet<String>()
        for (m in FICHAS) for (f in m) when (f.tipo) {
            'L' -> lit += Prose.words(f.txt)
            'M' -> { lit += Prose.fold(f.a); VERBOS_MOLDE.getValue(f.a).values.forEach { v -> v.forEach { lit += Prose.fold(it) } } }
            'D' -> DET.getValue(f.a).forEach { lit += Prose.fold(it) }
        }
        for (t in TEMAS.values) {
            t.nomes.forEach { n -> n.formas.forEach { lit += Prose.fold(it) } }
            t.titulos.forEach { lit += Prose.words(it) }
        }
        DESAFIO.forEach { lit += Prose.words(it) }
        lit += listOf("ó", "o", "deus", "fosse", "foi")
        DET.values.forEach { v -> v.forEach { lit += Prose.fold(it) } }
        return lit
    }

    /** O mesmo resumo que o exportar.py escreve (tabelas, códigos e literais), para o SHA-256. */
    internal fun resumo(): String {
        val out = StringBuilder("tempos ").append(TEMPOS.joinToString(" ")).append('\n')
        for (l in listOf(N, A, VI, VT) + RIMAS.values) {
            out.append("## ").append(l.nome).append('\n')
            for ((i, p) in l.palavras.withIndex()) {
                val fs = when {
                    l.nome.startsWith("R:") -> listOf(p.lema, p.genero.toString())
                    l.nome == "N" -> p.formas + p.genero.toString()
                    else -> p.formas
                }
                out.append(i).append(' ').append(l.codigos[i]).append(' ').append(fs.joinToString(" ")).append('\n')
            }
        }
        out.append("## literais\n").append(literais().sorted().joinToString(" ")).append('\n')
        return out.toString()
    }
}
