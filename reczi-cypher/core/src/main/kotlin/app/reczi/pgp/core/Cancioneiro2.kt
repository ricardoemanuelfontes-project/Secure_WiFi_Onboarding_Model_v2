package app.reczi.pgp.core

import app.reczi.pgp.core.Cancioneiro.escolhe
import app.reczi.pgp.core.Cancioneiro.um
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * CANCIONEIRO 2 (1.14): o poema v6, o que o menu "Poema" escreve desde a 1.14. O poema da 1.8
 * ([Cancioneiro], v5) continua a abrir para sempre, mas já não se escreve (IDEIAS.md, regra 10).
 *
 * O QUE MUDA EM RELAÇÃO À v5 (pesquisa/poema_contexto/RELATORIO.md, ponto 7)
 * - Cada palavra de dados escolhe-se pelo CONTEXTO: o código de Huffman de uma palavra depende do token
 *   que vem antes dela no verso. As frequências vêm da poesia portuguesa verdadeira (as obras de um
 *   lado da divisão; o detetor mede no outro lado). Assim as palavras aparecem juntas como na poesia:
 *   "de saudade", "o vento", "em silêncio".
 * - Os moldes têm mais palavras pequenas ("que", "de", "em", "por", "se", "te", "lhe") e menos palavras
 *   de conteúdo por verso, que era o que denunciava a v5 a um detetor de palavras.
 * - O artigo "o" cai em metade das vezes antes de um substantivo no plural ("colhi rosas"), e o "o"
 *   troca por "este", "aquele" ou "um" em 10% das vezes (eram 30%).
 * - Custa cerca de 19% mais versos do que a v5.
 *
 * O CONTEXTO de uma palavra de dados é:
 * - "^" no início do verso (cada linha começa de novo: o poema lê-se verso a verso);
 * - a classe de um determinante ("D:tipo:número"), porque a forma dele ("o" ou "a") depende do
 *   substantivo que vem a seguir e que ainda não foi escolhido. As classes juntam os determinantes que
 *   partilham formas sem acentos (o "a" de "o" e o "à" de "ao");
 * - uma palavra de dados: "L:lista:índice" (o escritor sabe-a antes de saber a forma);
 * - outra palavra qualquer: ela própria, sem acentos.
 *
 * Peso da palavra i da lista k depois do contexto c: r(c, k, i) * S + 10 * MU * U, em que r vem da
 * tabela de pares (round(10 * n ^ 0,6), com n as vezes que a poesia pôs a palavra depois de c), U = 100
 * para todas e S = U * tamanho da lista. Inteiros: o código sai igual em qualquer máquina. Um contexto
 * que não está na tabela dá o código de pesos iguais da lista.
 *
 * O FORMATO são as listas, as formas, os tempos, os moldes, os temas, os verbos dos moldes e a tabela
 * de pares ([CancioneiroLexico2] e cancioneiro2-pares.txt, gerados por pesquisa/poema_contexto/exportar_v6.py):
 * NUNCA mudar. O `Cancioneiro2Test` fixa-os com SHA-256 e lê os poemas que o protótipo em Python escreveu.
 */
internal object Cancioneiro2 {
    private const val P_TROCA = 0.10
    private const val P_SEM_ARTIGO = 0.5

    /** Uma lista de palavras de dados e as chaves de contexto de cada uma ("L:lista:índice"). */
    class Lista(val nome: String, val palavras: List<Cancioneiro.Palavra>) {
        val chaves: Array<String> = Array(palavras.size) { "L:$nome:$it" }
    }

    /** Um código de Huffman canónico: comprimento e valor do código de cada palavra. */
    class Codigo(pesos: List<Long>) {
        val comp: ByteArray
        val valor: IntArray

        init {
            val cod = Cancioneiro.huffman(pesos)
            require(cod.all { it.length <= 30 }) { "código comprido de mais" }
            comp = ByteArray(cod.size) { cod[it].length.toByte() }
            valor = IntArray(cod.size) { if (cod[it].isEmpty()) 0 else cod[it].toInt(2) }
        }

        /** Para escrever: (comprimento, valor) → índice. Só se faz quando é preciso. */
        private val porCodigo: Map<Long, Int> by lazy { comp.indices.associateBy { (comp[it].toLong() shl 32) or valor[it].toLong() } }

        /** Lê bits até formar o código de uma palavra (nenhum código é prefixo de outro). */
        fun ler(bits: Cancioneiro.Bits): Int {
            var v = 0L
            var n = 0L
            while (true) {
                porCodigo[(n shl 32) or v]?.let { return it }
                check(n < 30) { "código impossível" }
                v = (v shl 1) or bits.bit().toLong()
                n++
            }
        }
    }

    // -----------------------------------------------------------------------------------------
    // O léxico (ver CancioneiroLexico2)

    val TEMPOS: List<String> = CancioneiroLexico2.TEMPOS.split(" ")

    private fun entradas(bloco: String) = bloco.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }

    val N: Lista = Lista("N", listOf('m' to CancioneiroLexico2.NOMES_M, 'f' to CancioneiroLexico2.NOMES_F).flatMap { (g, bloco) ->
        entradas(bloco).map { txt ->
            val sg = txt.substringBefore('/')
            Cancioneiro.Palavra(sg, listOf(sg, if ('/' in txt) txt.substringAfter('/') else Cancioneiro.plural(sg)), g, CancioneiroLexico2.U)
        }
    })

    val A: Lista = Lista("A", entradas(CancioneiroLexico2.ADJETIVOS).map { txt ->
        val f = Cancioneiro.formasAdj(txt)
        Cancioneiro.Palavra(f[0], f, 'm', CancioneiroLexico2.U)
    })

    private fun verbos(nome: String, bloco: String) = Lista(nome, entradas(bloco).map { txt ->
        val f = Cancioneiro.conjugar(txt)
        Cancioneiro.Palavra(f.getValue("inf"), TEMPOS.map { f.getValue(it) }, 'm', CancioneiroLexico2.U)
    })

    val VI: Lista = verbos("VI", CancioneiroLexico2.VERBOS_I)
    val VT: Lista = verbos("VT", CancioneiroLexico2.VERBOS_T)

    /** Palavras de rima por classe (as mesmas classes da v5). */
    val RIMAS: Map<String, Lista> = CancioneiroLexico2.RIMAS.trim().lines().associate { linha ->
        val classe = linha.substringBefore(':').trim()
        classe to Lista("R:$classe", entradas(linha.substringAfter(':')).map { txt ->
            Cancioneiro.Palavra(txt.substringBefore('/'), listOf(txt.substringBefore('/')), txt.substringAfter('/')[0], CancioneiroLexico2.U)
        })
    }

    private val LISTAS: List<Lista> = listOf(N, A, VI, VT) + RIMAS.values
    private val POR_NOME: Map<String, Lista> = LISTAS.associateBy { it.nome }

    val TEMAS: Map<String, Cancioneiro.Tema> = CancioneiroLexico2.TEMAS.trim().lines().associate { linha ->
        val nome = linha.substringBefore(':').trim()
        val (ws, titulos) = linha.substringAfter(':').split(';')
        nome to Cancioneiro.Tema(nome, entradas(ws).map { w ->
            val sg = w.substringBefore('/')
            Cancioneiro.Palavra(sg, listOf(sg, Cancioneiro.plural(sg)), w.substringAfter('/')[0], 1)
        }, titulos.split('|').map { it.trim() })
    }
    private val NOMES_TEMAS = TEMAS.keys.sorted()

    private val VERBOS_MOLDE: Map<String, Map<String, List<String>>> = CancioneiroLexico2.VERBOS_MOLDE.trim().lines().associate { linha ->
        linha.substringBefore(':').trim() to linha.substringAfter(':').split(';').associate { p ->
            p.substringBefore('=').trim() to p.substringAfter('=').split(',').map { it.trim() }
        }
    }

    val MOLDES: List<String> = CancioneiroLexico2.MOLDES.trim().lines()
    private val FICHAS: List<List<Cancioneiro.Ficha>> = MOLDES.map(Cancioneiro::lerMolde)
    private val FIM_DE_DADOS: List<Int> = FICHAS.indices.filter { Cancioneiro.fimDeDados(FICHAS[it]) }
    private val ACABA_EM_N: List<Int> = FICHAS.indices.filter { Cancioneiro.acabaEmN(FICHAS[it]) }

    // -----------------------------------------------------------------------------------------
    // Determinantes: a classe (tipo, número) de cada um, e de cada forma sem acentos

    private val ORDEM_DET = compareBy<Pair<String, Char>>({ it.first }, { it.second })

    /** (tipo, número) → "D:tipo:número" do primeiro da classe; forma sem acentos → a mesma chave. */
    private val DET_TIPO: Map<Pair<String, Char>, String>
    private val DET_FORMA: Map<String, String>

    init {
        val dono = LinkedHashMap<String, MutableSet<Pair<String, Char>>>()
        for ((t, fs) in Cancioneiro.DET) for ((j, f) in fs.withIndex()) dono.getOrPut(Prose.fold(f)) { HashSet() } += t to (if (j >= 2) 'p' else 's')
        val pai = HashMap<Pair<String, Char>, Pair<String, Char>>()
        fun raiz(x0: Pair<String, Char>): Pair<String, Char> {
            var x = x0
            while (true) x = pai[x]?.takeIf { it != x } ?: return x
        }
        // Cada classe fica com o menor (tipo, número) como raiz, como no protótipo (union-find).
        for (cs in dono.values) {
            val s = cs.sortedWith(ORDEM_DET)
            for (c in s.drop(1)) {
                val a = raiz(s[0])
                val b = raiz(c)
                if (a != b) if (ORDEM_DET.compare(a, b) < 0) pai[b] = a else pai[a] = b
            }
        }
        DET_TIPO = dono.values.flatten().toSet().associateWith { raiz(it).let { r -> "D:${r.first}:${r.second}" } }
        DET_FORMA = dono.mapValues { (_, cs) -> DET_TIPO.getValue(cs.minWith(ORDEM_DET)) }
    }

    // -----------------------------------------------------------------------------------------
    // A tabela de pares e os códigos por contexto

    private class Pares(val indices: IntArray, val r: IntArray)

    internal const val RECURSO = "/app/reczi/pgp/core/cancioneiro2-pares.txt"

    /** Contexto → lista → as palavras que a poesia pôs depois desse contexto, com o r de cada uma. */
    private val PARES: Map<String, Map<Lista, Pares>> by lazy {
        val txt = Cancioneiro2::class.java.getResourceAsStream(RECURSO)?.use { String(it.readBytes(), Charsets.UTF_8) }
            ?: error("Falta a tabela do poema ($RECURSO).")
        val out = HashMap<String, Map<Lista, Pares>>()
        for (linha in txt.split('\n')) {
            if (linha.isEmpty()) continue
            val ctx = linha.substringBefore('\t')
            val porLista = LinkedHashMap<Lista, Pair<ArrayList<Int>, ArrayList<Int>>>()
            for (item in linha.substringAfter('\t').split(' ')) {
                val r = item.substringAfterLast(':').toInt()
                val resto = item.substringBeforeLast(':')
                val i = resto.substringAfterLast(':').toInt()
                val l = POR_NOME.getValue(resto.substringBeforeLast(':'))
                require(i in l.palavras.indices && r > 0)
                val (idx, rs) = porLista.getOrPut(l) { ArrayList<Int>() to ArrayList() }
                idx += i
                rs += r
            }
            out[ctx] = porLista.mapValues { (_, v) -> Pares(v.first.toIntArray(), v.second.toIntArray()) }
        }
        out
    }

    private val cache = ConcurrentHashMap<String, Codigo>()
    private val semPares = ConcurrentHashMap<String, Codigo>()
    private const val BASE = 10L * CancioneiroLexico2.MU * CancioneiroLexico2.U

    /** O código da lista [l] depois do contexto [ctx] (no máximo um por par da tabela, mais um por lista). */
    fun codigo(l: Lista, ctx: String): Codigo {
        val p = PARES[ctx]?.get(l) ?: return semPares.computeIfAbsent(l.nome) { Codigo(List(l.palavras.size) { BASE }) }
        return cache.computeIfAbsent(l.nome + "\t" + ctx) {
            val s = CancioneiroLexico2.U.toLong() * l.palavras.size
            val pesos = LongArray(l.palavras.size) { BASE }
            for ((j, i) in p.indices.withIndex()) pesos[i] += p.r[j] * s
            Codigo(pesos.asList())
        }
    }

    // -----------------------------------------------------------------------------------------
    // Leitura

    private class Lugar(val lista: Lista, val indice: Int)

    private val INDICE: Map<String, Lugar> = HashMap<String, Lugar>().also { m ->
        for (l in LISTAS) for ((i, p) in l.palavras.withIndex()) for (f in p.formas) m[Prose.fold(f)] = Lugar(l, i)
    }

    /** A chave de contexto de uma palavra (já sem acentos) que não é palavra de dados. */
    private fun chave(w: String): String = DET_FORMA[w] ?: w

    /**
     * Os bytes de um poema v6: verso a verso, o código de cada palavra das listas no contexto da palavra
     * anterior, pela ordem do texto. Nunca falha: um texto qualquer dá bytes quaisquer, que o selo recusa.
     * Ao contrário da v5, cada linha conta: juntar dois versos numa linha muda o contexto.
     */
    fun read(text: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        var acc = 0
        var n = 0
        for (linha in text.lines()) {
            var prev = "^"
            for (w in Prose.words(linha)) {
                val lugar = INDICE[w]
                if (lugar == null) {
                    prev = chave(w)
                    continue
                }
                val c = codigo(lugar.lista, prev)
                val len = c.comp[lugar.indice].toInt()
                val v = c.valor[lugar.indice]
                for (b in len - 1 downTo 0) {
                    acc = (acc shl 1) or ((v ushr b) and 1)
                    if (++n == 8) {
                        out.write(acc)
                        acc = 0
                        n = 0
                    }
                }
                prev = lugar.lista.chaves[lugar.indice]
            }
        }
        return out.toByteArray()
    }

    // -----------------------------------------------------------------------------------------
    // Escrever

    /**
     * Escreve [raw] num poema v6. [desafio]: o poema a que se responde (ver [Cancioneiro.desafio]); a
     * primeira estrofe começa então por um verso de desafio e rima com o último verso dele, no mesmo tema.
     */
    fun write(raw: ByteArray, desafio: Cancioneiro.Desafio? = null, random: Random = Prose.SECURE): String =
        Escritor(random).poema(raw, desafio?.takeIf { it.tema in TEMAS })

    private class Nome(var n: Char, var g: Char = 'm', var txt: String? = null)

    private class Opcao(val molde: Int, val pal: List<String>, val fim: Int, val rima: String?, val ultima: String, val silabas: Int, val nomes: Set<String>)

    private class Escritor(val rng: Random) {
        var meta = 10
        private var nomesDoVerso: Set<String> = emptySet()

        fun poema(dados: ByteArray, desafio: Cancioneiro.Desafio?): String {
            val bits = Cancioneiro.Bits(dados, rng)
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
                        est += rng.um(Cancioneiro.DESAFIO)
                        continue
                    }
                    est += linha(bits, tema, rimas, g, recentes, j == padrao.size - 1)
                }
                primeira = false
                estrofes += est
            }
            return Cancioneiro.cap(titulo) + "\n\n" + estrofes.joinToString("\n\n") { it.joinToString("\n") }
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
        private fun linha(
            bits: Cancioneiro.Bits, tema: Cancioneiro.Tema, rimas: MutableMap<String, Pair<String, MutableSet<String>>>, g: String?,
            recentes: MutableList<Int>, ultimo: Boolean,
        ): String {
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
                    // Nenhum molde rimou: o último substantivo vem da lista de rimas (há mais de 60 moldes que
                    // acabam em substantivo, por isso a janela nunca os tira todos).
                    val term = dela?.first?.takeIf { it in RIMAS } ?: rng.um(RIMAS.keys.sorted())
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
            val pal = fim(o.pal, if (!ultimo) 0 else if (bits.acabou) 2 else 1).map { w ->
                if (w in o.nomes && rng.nextDouble() < 0.09) Cancioneiro.cap(w) else w
            }
            return Cancioneiro.junta(pal)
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

        private fun opcao(bits: Cancioneiro.Bits, m: Int, tema: Cancioneiro.Tema, fimRima: String?): Opcao? {
            val pal = verso(bits, FICHAS[m], tema, fimRima)
            val ws = pal.filter(Cancioneiro::ePalavra).map { it.lowercase() }
            if (ws.isEmpty()) return null
            val ult = ws.last()
            return Opcao(m, pal, bits.i, fimRima ?: Cancioneiro.rima(ult), Prose.fold(ult), Cancioneiro.silabas(ws), nomesDoVerso)
        }

        /**
         * Um verso com o molde dado, cada palavra de dados lida com o código do seu contexto. [fimRima]:
         * classe de rima para o último substantivo. Tudo o que muda um contexto (o número dos substantivos,
         * as trocas e as quedas dos determinantes) decide-se antes de ler os dados.
         */
        private fun verso(bits: Cancioneiro.Bits, molde: List<Cancioneiro.Ficha>, tema: Cancioneiro.Tema, fimRima: String?): List<String> {
            val nomes = HashMap<String, Nome>()
            for (f in molde) if (f.tipo == 'N' && f.ref!! !in nomes) nomes[f.ref] = Nome(if (f.a.isNotEmpty()) f.a[0] else if (rng.nextDouble() < 0.28) 'p' else 's')
            val tn = rng.um(tema.nomes)
            nomes["T"] = Nome('s', tn.genero, tn.lema)
            val ultN = molde.indexOfLast { it.tipo == 'N' }
            // A rima forçada é sempre no singular: o determinante e os verbos que concordam com ela dependem disso.
            if (fimRima != null && ultN >= 0) nomes.getValue(molde[ultN].ref!!).n = 's'
            val dets = arrayOfNulls<String>(molde.size)
            for ((k, f) in molde.withIndex()) if (f.tipo == 'D') dets[k] = outroDet(molde, k, f.a)
            val cai = BooleanArray(molde.size)
            for ((k, f) in molde.withIndex()) if (f.tipo == 'D') cai[k] = semArtigo(molde, k, dets[k]!!, nomes)
            // Palavras de dados pela ordem do verso (é a ordem em que o leitor as encontra), cada uma no seu contexto.
            val dados = arrayOfNulls<Cancioneiro.Palavra>(molde.size)
            var prev = "^"
            for ((i, f) in molde.withIndex()) when (f.tipo) {
                'N' -> {
                    val d = nomes.getValue(f.ref!!)
                    val l = if (fimRima != null && i == ultN) RIMAS.getValue(fimRima) else N
                    val idx = codigo(l, prev).ler(bits)
                    val e = l.palavras[idx]
                    d.g = e.genero
                    if (l !== N) {
                        d.n = 's'
                        d.txt = e.lema
                    } else {
                        d.txt = if (d.n == 'p') e.formas[1] else e.formas[0]
                    }
                    prev = l.chaves[idx]
                }
                'A' -> {
                    val idx = codigo(A, prev).ler(bits)
                    dados[i] = A.palavras[idx]
                    prev = A.chaves[idx]
                }
                'V' -> {
                    val l = if (f.a == "I") VI else VT
                    val idx = codigo(l, prev).ler(bits)
                    dados[i] = l.palavras[idx]
                    prev = l.chaves[idx]
                }
                'D' -> if (!cai[i]) prev = DET_TIPO.getValue(dets[i]!! to (nomes[f.ref]?.n ?: 's'))
                'T' -> prev = chaveTxt(nomes.getValue("T").txt!!, prev)
                'M' -> prev = chaveTxt(verboDoMolde(f, nomes), prev)
                else -> prev = chaveTxt(f.txt, prev)
            }
            nomesDoVerso = nomes.filterKeys { it != "T" }.values.mapNotNull { it.txt }.toSet()
            val pal = ArrayList<String>(molde.size + 1)
            for ((k, f) in molde.withIndex()) when (f.tipo) {
                'N' -> pal += nomes.getValue(f.ref!!).txt!!
                'T' -> pal += nomes.getValue("T").txt!!
                'A' -> nomes.getValue(f.ref!!).let { d -> pal += dados[k]!!.formas[(if (d.g == 'm') 0 else 1) + (if (d.n == 'p') 2 else 0)] }
                'D' -> if (!cai[k]) nomes.getValue(f.ref!!).let { d ->
                    pal += Cancioneiro.DET.getValue(dets[k]!!)[(if (d.g == 'm') 0 else 1) + (if (d.n == 'p') 2 else 0)]
                }
                'V' -> pal += dados[k]!!.formas[TEMPOS.indexOf(tempo(f, nomes))]
                'M' -> pal += verboDoMolde(f, nomes)
                else -> pal += f.txt
            }
            return pal
        }

        /** O contexto que um texto fixo deixa: o da sua última palavra (se não tiver palavras, fica o anterior). */
        private fun chaveTxt(txt: String, prev: String): String {
            val w = Prose.words(txt).lastOrNull() ?: return prev
            return INDICE[w]?.let { it.lista.chaves[it.indice] } ?: chave(w)
        }

        private fun tempo(f: Cancioneiro.Ficha, nomes: Map<String, Nome>): String {
            val t = f.b
            if (t == "inf" || t == "ger" || t == "ordem" || t == "naoordem") return t
            val p = t.split(".")
            if (p.size == 2) return p[1] + p[0]
            return t + (if (nomes[f.ref]?.n == 'p') "3p" else "3s")
        }

        private fun verboDoMolde(f: Cancioneiro.Ficha, nomes: Map<String, Nome>): String {
            if (f.b == "inf") return f.a
            val p = f.b.split(".")
            val (pe, tp) = if (p.size == 2) p[0] to p[1] else (if (nomes[f.ref]?.n == 'p') "3p" else "3s") to p[0]
            return VERBOS_MOLDE.getValue(f.a).getValue(tp)[Cancioneiro.PESSOAS.indexOf(pe)]
        }

        /** Às vezes "o barco" passa a "aquele barco" ou "um barco" (não leva dados, mas muda o contexto). */
        private fun outroDet(molde: List<Cancioneiro.Ficha>, k: Int, d: String): String {
            val alt = Cancioneiro.TROCA_DET[d] ?: return d
            if (rng.nextDouble() >= P_TROCA) return d
            val antes = molde.getOrNull(k - 1)
            val depois = molde.getOrNull(k + 1)
            if (antes?.tipo == 'D' || depois?.tipo == 'D') return d // "todo o", "o meu": fica como está
            if (depois?.tipo == 'L' && depois.txt == "que") return d
            return rng.escolhe(alt)
        }

        /**
         * Se o artigo cai: só o "o" (nunca "do", "no", "um"...), só mesmo antes do seu substantivo e no
         * plural, nunca ao lado de outro determinante ("todos os", "os meus"), e em metade das vezes.
         */
        private fun semArtigo(molde: List<Cancioneiro.Ficha>, k: Int, d: String, nomes: Map<String, Nome>): Boolean {
            if (d != "o") return false
            val f = molde[k]
            val depois = molde.getOrNull(k + 1)
            if (depois == null || depois.tipo != 'N' || depois.ref != f.ref || nomes[f.ref]?.n != 'p') return false
            if (molde.getOrNull(k - 1)?.tipo == 'D') return false
            return rng.nextDouble() < P_SEM_ARTIGO
        }

        /** A pontuação do fim do verso. [onde]: 0 no meio da estrofe, 1 no fim, 2 no fim do poema. */
        private fun fim(pal: List<String>, onde: Int): List<String> {
            if (onde == 2) {
                if (pal.isNotEmpty() && pal.last() in setOf("?", "!", "…")) return pal
                val sem = if (pal.isNotEmpty() && pal.last() in setOf(":", ";", ",")) pal.dropLast(1) else pal
                return sem + rng.escolhe(Cancioneiro.FIM_DO_POEMA)
            }
            if (pal.isNotEmpty() && pal.last() in setOf("?", "!", "…", ":")) return pal
            val p = rng.escolhe(if (onde == 1) Cancioneiro.FIM_DE_ESTROFE else Cancioneiro.FIM_DE_FRASE)
            return if (p.isEmpty()) pal else pal + p
        }
    }

    // -----------------------------------------------------------------------------------------
    // Para os testes: o que a app lê, para comparar com o protótipo (exportar_v6.py)

    /** As palavras que nunca levam dados: as dos moldes, dos verbos dos moldes, dos temas, dos títulos e do desafio. */
    internal fun literais(): Set<String> {
        val lit = HashSet<String>()
        for (m in FICHAS) for (f in m) when (f.tipo) {
            'L' -> lit += Prose.words(f.txt)
            'M' -> { lit += Prose.fold(f.a); VERBOS_MOLDE.getValue(f.a).values.forEach { v -> v.forEach { lit += Prose.fold(it) } } }
            'D' -> Cancioneiro.DET.getValue(f.a).forEach { lit += Prose.fold(it) }
        }
        for (t in TEMAS.values) {
            t.nomes.forEach { n -> n.formas.forEach { lit += Prose.fold(it) } }
            t.titulos.forEach { lit += Prose.words(it) }
        }
        Cancioneiro.DESAFIO.forEach { lit += Prose.words(it) }
        lit += listOf("ó", "o", "deus", "fosse", "foi")
        Cancioneiro.DET.values.forEach { v -> v.forEach { lit += Prose.fold(it) } }
        return lit
    }

    /** O mesmo resumo que o exportar_v6.py escreve (listas, formas, literais e classes dos determinantes), para o SHA-256. */
    internal fun resumo(): String {
        val out = StringBuilder("tempos ").append(TEMPOS.joinToString(" ")).append('\n')
        out.append("mu ").append(CancioneiroLexico2.MU).append(" beta ").append(CancioneiroLexico2.BETA).append(" u ").append(CancioneiroLexico2.U).append('\n')
        for (l in LISTAS) {
            out.append("## ").append(l.nome).append('\n')
            for ((i, p) in l.palavras.withIndex()) {
                val fs = when {
                    l.nome.startsWith("R:") -> listOf(p.lema, p.genero.toString())
                    l.nome == "N" -> p.formas + p.genero.toString()
                    else -> p.formas
                }
                out.append(i).append(' ').append(fs.joinToString(" ")).append('\n')
            }
        }
        out.append("## literais\n").append(literais().sorted().joinToString(" ")).append('\n')
        out.append("## dets\n").append(DET_TIPO.entries.sortedWith(compareBy(ORDEM_DET) { it.key }).joinToString(" ") { (k, v) ->
            "${k.first}.${k.second}=" + v.removePrefix("D:").replace(':', '.')
        }).append('\n')
        return out.toString()
    }

    /** Quantas chaves de contexto tem a tabela (para os testes). */
    internal fun contextos(): Int = PARES.size
}
