package app.reczi.pgp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock

/**
 * Limpa a área de transferência depois de copiar texto desencriptado. Usa um alarme do
 * sistema para funcionar mesmo que a app seja fechada ou o telemóvel adormeça.
 *
 * Só apaga a cópia da app: cada cópia leva uma etiqueta nova, e se o que lá está tiver outra
 * etiqueta (alguém copiou outra coisa depois, noutra app) fica como está. No Android 10 ou mais
 * recente, com a app em segundo plano, o sistema não deixa ver o que lá está: aí apaga na mesma,
 * porque deixar texto desencriptado à vista é pior do que obrigar a copiar outra vez.
 */
class ClipboardClearReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = clear(context)

    companion object {
        const val DELAY_MS = 45_000L
        private const val PREFS = "clipboard"
        private const val LABEL = "label"

        /** Etiqueta para uma cópia nova (fica guardada até à limpeza). */
        fun newLabel(context: Context): String {
            val label = "reczi-" + java.lang.Long.toHexString(java.security.SecureRandom().nextLong())
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(LABEL, label).apply()
            return label
        }

        fun schedule(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + DELAY_MS, pending(context))
        }

        fun clear(context: Context) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val ours = prefs.getString(LABEL, null)
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val now = runCatching { cm.primaryClipDescription }.getOrNull()
            // null: não há nada, ou o sistema não deixa ver (Android 10+ em segundo plano).
            val someoneElses = now != null && now.label?.toString() != ours
            if (ours != null && !someoneElses) {
                if (Build.VERSION.SDK_INT >= 28) cm.clearPrimaryClip() else cm.setPrimaryClip(ClipData.newPlainText("", ""))
            }
            prefs.edit().remove(LABEL).apply()
            (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending(context))
        }

        private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 0, Intent(context, ClipboardClearReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
