package app.reczi.pgp

import android.app.KeyguardManager
import android.content.Context
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.Spinner
import app.reczi.pgp.MainActivity.Companion.ECRA_OPCOES
import app.reczi.pgp.MainActivity.Companion.HOW_IT_WORKS
import app.reczi.pgp.MainActivity.Companion.KIND_BACKUP_ALL
import app.reczi.pgp.MainActivity.Companion.KIND_TEST_BACKUP
import app.reczi.pgp.MainActivity.Companion.PREF_ECRA
import app.reczi.pgp.MainActivity.Companion.PREF_LOCK_BIO
import app.reczi.pgp.MainActivity.Companion.PREF_STEPS_HIDDEN
import app.reczi.pgp.MainActivity.Companion.TAB_KEYS

/** Definições: o bloqueio da app e a ajuda geral. */
internal class SettingsScreen(a: MainActivity) : Screen(a, "Definições") {
    override val tab get() = "⚙"
    private val lockBox = column(0)
    /** 1.15 (ponto 19): ao fim de quanto tempo sem toques sai do ecrã o que está aberto. */
    private val ecra = Spinner(a)
    private val col = column()
    override val view: View = scroll(col)
    override val help get() =
        "Bloqueio da app: trava quem pegar no telemóvel desbloqueado.\n\n" +
            "• Impressão digital / bloqueio do telemóvel: a forma mais cómoda.\n" +
            "• PIN da app: um PIN só desta app. Se o esqueceres sem teres a impressão digital ligada, só reinstalando.\n" +
            "• PIN de pânico: escrito no ecrã de bloqueio, APAGA TUDO e abre a app vazia. Não há volta.\n\n" +
            "O bloqueio não substitui a palavra-passe da chave, que continua a ser pedida para assinar e desencriptar.\n\n" +
            "Backup completo: guarda tudo num ficheiro com palavra-passe própria (chaves, contactos, verificações, códigos secretos e notas; " +
            "os PINs não). No telemóvel novo, instala a app e usa Restaurar. O \"Backup…\" de cada chave, em As minhas chaves, guarda só essa chave. " +
            "A conversa privada não vai no backup (é isso que protege as mensagens antigas): depois de restaurar, a mensagem seguinte começa uma conversa nova. " +
            "Também não vai a lembrança de que cada contacto já usa a conversa ligada às chaves (1.9): depois de restaurar, até ele voltar a escrever, " +
            "um começo só com o código vindo dele volta a ser aceite.\n\n" +
            "Testar um backup: abre o ficheiro com a palavra-passe e diz o que tem, sem importar nada. Ao guardar um backup completo, " +
            "a app já faz este ensaio sozinha."

    init {
        col.addView(heading("Bloqueio da app"))
        col.addView(lockBox)
        col.addView(heading("O que está aberto sai do ecrã"))
        col.addView(label(
            "Uma mensagem, uma nota ou um ficheiro abertos saem do ecrã ao fim deste tempo sem lhes tocares, mesmo com a app à " +
                "frente. O que estás a escrever não se apaga. Uma mensagem da conversa privada não volta a abrir."
        ))
        ecra.adapter = ArrayAdapter(a, android.R.layout.simple_spinner_dropdown_item, ECRA_OPCOES.map { it.second })
        ecra.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (ECRA_OPCOES[position].first != a.ecraSegundos()) a.prefs.edit().putInt(PREF_ECRA, ECRA_OPCOES[position].first).apply()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
        col.addView(ecra)
        col.addView(heading("Backup completo"))
        col.addView(label(
            "Um só ficheiro, protegido por uma palavra-passe, com as tuas chaves, os contactos e verificações, os códigos secretos " +
                "e as notas. Serve para mudar de telemóvel sem refazer tudo. Restaurar junta ao que já cá está, sem apagar nada."
        ))
        col.addView(buttonRow(
            button("Guardar backup…") { a.pickBackupAll() },
            button("Restaurar…") { a.openFile(KIND_BACKUP_ALL) },
        ))
        col.addView(label(
            "Testar um backup: diz se o ficheiro abre com a palavra-passe e o que tem, sem importar nada. Faz o teste de vez em " +
                "quando: um backup que não abre só se descobre no dia em que faz falta."
        ))
        col.addView(button("Testar um backup…") { a.openFile(KIND_TEST_BACKUP) })
        col.addView(heading("Ajuda"))
        col.addView(button("Como funciona") { a.alert("Como funciona", HOW_IT_WORKS) })
        col.addView(button("Mostrar de novo os primeiros passos") {
            a.prefs.edit().remove(PREF_STEPS_HIDDEN).apply()
            a.show(TAB_KEYS)
        })
    }

    override fun refresh() {
        ecra.setSelection(ECRA_OPCOES.indexOfFirst { it.first == a.ecraSegundos() }.coerceAtLeast(0))
        refreshLock()
    }

    private fun refreshLock() {
        lockBox.removeAllViews()
        lockBox.addView(label(
            "O bloqueio trava quem pegar no telemóvel desbloqueado: pede-se ao abrir a app e depois de 1 minuto fora dela. " +
                "A palavra-passe da chave continua a ser pedida para assinar e desencriptar; para a trocar pela impressão digital, " +
                "usa Mais opções > \"Usar a impressão digital\" em ☰ > As minhas chaves."
        ))
        lockBox.addView(label(
            if (a.vaultUnlockedOnly()) {
                "✔ A chave do cofre só funciona com o telemóvel desbloqueado: com ele bloqueado, nem uma ferramenta que corra " +
                    "como esta app consegue abrir o cofre."
            } else {
                "A chave do cofre funciona sempre que o telemóvel já foi desbloqueado desde que ligou. Prendê-la ao telemóvel " +
                    "desbloqueado só é seguro a partir do Android 15 (antes, tirar o bloqueio de ecrã apagava-a)."
            }
        ))
        lockBox.addView(CheckBox(a).apply {
            text = "Desbloquear com a impressão digital (ou o bloqueio do telemóvel)"
            isChecked = a.prefs.getBoolean(PREF_LOCK_BIO, false)
            setOnClickListener {
                val on = isChecked
                val km = a.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                if (on && km?.isDeviceSecure != true) {
                    isChecked = false
                    a.alert("Bloqueio", "O telemóvel não tem bloqueio de ecrã. Define primeiro um PIN, padrão ou impressão digital nas definições do Android.")
                } else if (!on && a.hasPin) {
                    // Desligar a alternativa não precisa de confirmação: o PIN da app continua a proteger.
                    a.prefs.edit().putBoolean(PREF_LOCK_BIO, false).apply()
                } else {
                    a.prefs.edit().putBoolean(PREF_LOCK_BIO, on).apply()
                }
            }
        })
        if (!a.hasPin) {
            lockBox.addView(button("Definir um PIN da app…") {
                a.askNewPin(
                    "PIN da app",
                    "Um PIN só desta app. Se te esqueceres dele e não tiveres a impressão digital ligada acima, a única saída é " +
                        "reinstalar a app, e perdes o que não tiver backup.",
                ) { chars -> a.changePins({ try { a.vault.setPin(chars) } finally { chars.fill('\u0000') } }) }
            })
            return
        }
        lockBox.addView(label("✔ PIN da app definido."))
        lockBox.addView(buttonRow(
            button("Mudar PIN…") {
                a.withCurrentPin {
                    a.askNewPin("PIN novo", "") { chars -> a.changePins({ try { a.vault.setPin(chars) } finally { chars.fill('\u0000') } }) }
                }
            },
            button("Tirar PIN") {
                a.withCurrentPin { a.changePins({ a.vault.clearPin() }) }
            },
        ))
        lockBox.addView(label(
            (if (a.hasPanic) "✔ PIN de pânico definido. " else "") +
                "PIN de pânico: se o escreveres no ecrã de bloqueio, a app APAGA TUDO (chaves, contactos, notas e códigos) e abre vazia, " +
                "como se fosse nova. Não há volta: só recuperas o que tiveres em backup."
        ))
        lockBox.addView(buttonRow(*listOfNotNull(
            button(if (a.hasPanic) "Mudar PIN de pânico…" else "Definir PIN de pânico…") {
                val missing = a.snap.myKeys.filter { it.info.fingerprint !in a.backedUp() }
                val go = {
                a.withCurrentPin {
                    a.askNewPin("PIN de pânico", "Tem de ser diferente do PIN da app. Escolhe um que não escrevas por engano.") { chars ->
                        a.changePins({ try { a.vault.setPanicPin(chars) } finally { chars.fill('\u0000') } }) {
                            a.alert("PIN de pânico", "Guardado. Confirma que tens backup da chave privada fora do telemóvel.")
                        }
                    }
                }
                }
                if (missing.isEmpty()) go() else a.confirm(
                    "Sem backup",
                    "Não há backup registado de: ${missing.joinToString(", ") { it.info.userId }}.\n\n" +
                        "O PIN de pânico apaga tudo sem volta. Faz primeiro o backup, a não ser que já o tenhas noutro sítio.",
                    "Continuar mesmo assim",
                ) { go() }
            },
            if (a.hasPanic) button("Tirar PIN de pânico") { a.withCurrentPin { a.changePins({ a.vault.clearPanicPin() }) } } else null,
        ).toTypedArray()))
        // 1.13 (ponto 18, proposta 5): o PIN de isco.
        lockBox.addView(label(
            (if (a.hasDecoy) "✔ PIN de isco definido. " else "") +
                "PIN de isco: se o escreveres no ecrã de bloqueio, a app abre como se não houvesse códigos secretos, conversas " +
                "privadas nem notas. Uma mensagem com isco mostra só o isco, e as que só têm código não abrem. O que se mudar " +
                "nesse modo (códigos, notas, PINs) fica só em memória e não toca no que está guardado. As chaves e os " +
                "contactos são os mesmos, por isso o que vier só em PGP abre na mesma. Com a impressão digital ligada acima, " +
                "quem te obrigar pode abrir a app com o teu dedo, sem passar pelo isco."
        ))
        lockBox.addView(buttonRow(*listOfNotNull(
            button(if (a.hasDecoy) "Mudar PIN de isco…" else "Definir PIN de isco…") {
                a.withCurrentPin {
                    a.askNewPin("PIN de isco", "Tem de ser diferente do PIN da app e do PIN de pânico.") { chars ->
                        a.changePins({ try { a.vault.setDecoyPin(chars) } finally { chars.fill('\u0000') } })
                    }
                }
            },
            if (a.hasDecoy) button("Tirar PIN de isco") { a.withCurrentPin { a.changePins({ a.vault.clearDecoyPin() }) } } else null,
        ).toTypedArray()))
    }
}
