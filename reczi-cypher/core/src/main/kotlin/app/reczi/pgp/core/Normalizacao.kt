package app.reczi.pgp.core

import java.text.Normalizer

/**
 * A normalização do Unicode sem ficar lenta com texto de fora (encontrado a 23-12-2026).
 *
 * A normalização do Java (como a do ICU, no Android) põe as marcas combinantes por ordem com uma
 * ordenação por inserção. Numa sequência comprida de marcas alternadas (U+0301 U+0316 …), o tempo
 * quadruplica quando o texto duplica: no Java 21, 40 000 pares levavam 2,6 s, e ler 1 MiB de texto
 * recebido levaria mais de meia hora (extrapolado; pesquisa/chaves_de_fora/defeito-antes-3.txt). O UAX #15
 * (secção 13, "Stream-Safe Text Format") resolve isto pondo um CGJ (U+034F, que não se vê e trava a
 * reordenação) depois de 30 carateres não iniciais seguidos.
 *
 * O Java não diz se um carater é inicial (a classe de combinação canónica), por isso conta-se cada
 * carater que o pode ser ou dar, pelas categorias: as marcas (Mn, Mc, Me) e os modificadores (Lm,
 * Sk; o U+FF9E e o U+FF9F passam a marcas na NFKC). Contar a mais não faz mal, só põe mais CGJ. Que
 * nenhum outro carater começa a decomposição por um não inicial está conferido nos dados do Unicode
 * do Java (NormalizacaoTest) e do Perl (pesquisa/chaves_de_fora/sonda/unicode.pl). Assim, cada
 * sequência de não iniciais fica com poucas dezenas de carateres, e a normalização é linear.
 *
 * O resultado sai sem nenhum CGJ, os postos aqui e os que já lá estavam: para quem usa isto é igual,
 * porque a [ChavesDeFora] já os tira antes e a [Poem] e a [Prose] tiram todas as marcas depois. Num
 * texto sem CGJ e sem mais de 30 marcas ou modificadores seguidos, o resultado é o mesmo da
 * normalização do Java.
 */
internal object Normalizacao {
    private const val MAX_SEGUIDOS = 30
    private const val CGJ = '\u034F'

    /** Uma marca (Mn, Mc, Me) ou um modificador (Lm, Sk). */
    fun podeNaoSerInicial(c: Int) = when (Character.getType(c)) {
        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(),
        Character.MODIFIER_LETTER.toInt(), Character.MODIFIER_SYMBOL.toInt() -> true
        else -> false
    }

    fun segura(texto: CharSequence, forma: Normalizer.Form): String {
        val b = StringBuilder(texto.length + texto.length / MAX_SEGUIDOS + 1)
        var seguidos = 0
        var i = 0
        while (i < texto.length) {
            val c = Character.codePointAt(texto, i)
            i += Character.charCount(c)
            if (podeNaoSerInicial(c)) {
                if (++seguidos > MAX_SEGUIDOS) { b.append(CGJ); seguidos = 1 }
            } else seguidos = 0
            b.appendCodePoint(c)
        }
        val n = Normalizer.normalize(b, forma)
        return if (n.indexOf(CGJ) < 0) n else n.replace(CGJ.toString(), "")
    }
}
