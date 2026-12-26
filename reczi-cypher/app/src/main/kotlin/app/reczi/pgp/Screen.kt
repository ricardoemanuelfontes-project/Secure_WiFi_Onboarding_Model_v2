package app.reczi.pgp

import android.app.Activity
import android.view.View

/** Um separador do ecrã principal. Vê a atividade por [a]; as ajudas de interface vêm de [Ui]. */
abstract class Screen(val a: MainActivity, val title: String) : Ui {
    override val ctx: android.app.Activity get() = a
    /** O que aparece no separador (por omissão, o título). */
    open val tab: String get() = title
    /** Explicação curta deste separador, mostrada pelo botão "? Ajuda". */
    abstract val help: String
    abstract val view: View
    abstract fun refresh()
    open fun clearSensitive() {}
    /** 1.15 (ponto 19): há aqui alguma coisa aberta, em claro, que sai do ecrã ao fim de um tempo sem toques. */
    open val aberto: Boolean get() = false
    /** Tira do ecrã o que está aberto e diz porquê; o que estás a escrever fica. */
    open fun esquecer(porque: String) = clearSensitive()
}

/** Aviso de um texto assinado colado com mais texto depois da assinatura. */
internal const val UNSIGNED_AFTER = "⚠ O texto que colaste continua depois da assinatura. Essa parte NÃO está assinada e não conta: lê só o que aparece aqui."

/** O texto para pôr no ecrã, cortado em [MainActivity.MAX_SHOWN_TEXT] caracteres (com aviso no fim). */
internal fun shown(text: String): String =
    if (text.length <= MainActivity.MAX_SHOWN_TEXT) text
    else text.take(MainActivity.MAX_SHOWN_TEXT) + "\n\n[… mostra-se só o início: o texto tem ${text.length} caracteres]"
