package app.reczi.pgp

import android.app.Activity
import android.app.Instrumentation
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import app.reczi.pgp.medir.Medir
import java.io.ByteArrayOutputStream

/**
 * 1.15: o que só se prova num Android a sério (telemóvel ou emulador). Corre na versão de teste ("Reczi
 * teste"), ao lado da verdadeira, e não toca em nenhum cofre:
 *
 *     ./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
 *     adb install -r app/build/outputs/apk/debug/app-debug.apk
 *     adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
 *     adb shell am instrument -w app.reczi.pgp.teste.test/app.reczi.pgp.ProvasNoTelemovel
 *     adb shell am instrument -w -e medir 1 app.reczi.pgp.teste.test/app.reczi.pgp.ProvasNoTelemovel
 *
 * O primeiro prova o processo isolado que mostra fotografias e PDF: o Robolectric não tem processos
 * isolados, canos nem PdfRenderer. O segundo mede os mesmos trabalhos que o reczi-medir.jar mede num PC
 * (DEBIAN.md).
 */
class ProvasNoTelemovel : Instrumentation() {
    private var medir = false
    private val linhas = StringBuilder()
    private var falhas = 0

    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        medir = arguments?.getString("medir") != null
        start()
    }

    override fun onStart() {
        super.onStart()
        if (medir) {
            val t = runCatching { Medir.fazer(targetContext.cacheDir) { linhas.append(it).append('\n') } }
            t.exceptionOrNull()?.let { linhas.append("FALHOU: ").append(it) }
            return acabar(t.isSuccess)
        }
        val vermelha = desenho(4000, 2000, Color.RED)
        for ((nome, formato) in formatos()) caso("$nome de 4000x2000: chega inteiro, reduzido a ${VisorIsolado.LADO} de lado") {
            val q = ver(ByteArrayOutputStream().also { vermelha.compress(formato, 100, it) }.toByteArray(), pdf = false)
            q.imagem.width == VisorIsolado.LADO && q.imagem.height == VisorIsolado.LADO / 2 && perto(q.imagem, Color.RED)
        }
        caso("PNG com transparência: as cores voltam certas") {
            val q = ver(ByteArrayOutputStream().also { desenho(300, 300, 0x80_00_00_FF.toInt()).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray(), pdf = false)
            val c = q.imagem.getPixel(150, 150)
            Color.alpha(c) in 126..130 && Color.blue(c) > 250 && Color.red(c) < 5
        }
        val pdf = documento(listOf(Color.RED, Color.GREEN, Color.BLUE))
        for ((n, cor) in listOf(Color.RED, Color.GREEN, Color.BLUE).withIndex()) caso("PDF, página ${n + 1} de 3") {
            if (Build.VERSION.SDK_INT < 30) recusa { ver(pdf, pdf = true, pagina = n) }
            else ver(pdf, pdf = true, pagina = n).let { it.paginas == 3 && maxOf(it.imagem.width, it.imagem.height) in 2990..VisorIsolado.LADO && perto(it.imagem, cor) }
        }
        caso("fotografia estragada: recusa, e a app continua") { recusa { ver(byteArrayOf(-1, -40, -1, 1, 2, 3), pdf = false) } }
        caso("PDF estragado: recusa, e a app continua") { recusa { ver("%PDF-1.7 isto não é um PDF".toByteArray(), pdf = true) } }
        caso("depois dos estragados, um bom ainda se vê") { ver(pdf, pdf = true, pagina = 1).let { it.paginas == 3 } || Build.VERSION.SDK_INT < 30 }
        caso("20 MB de ficheiro passam pelo cano") {
            // Um JPEG com lixo depois do fim: o descodificador ignora-o, mas os bytes passam todos.
            val jpg = ByteArrayOutputStream().also { vermelha.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
            perto(ver(jpg + ByteArray(20 shl 20), pdf = false).imagem, Color.RED)
        }
        linhas.append("\n$falhas falha(s)")
        acabar(falhas == 0)
    }

    private fun acabar(bem: Boolean) = finish(if (bem) Activity.RESULT_OK else Activity.RESULT_CANCELED, Bundle().apply {
        putString(REPORT_KEY_STREAMRESULT, "\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n$linhas\n")
    })

    private fun formatos() = listOf("JPEG" to Bitmap.CompressFormat.JPEG, "PNG" to Bitmap.CompressFormat.PNG) +
        if (Build.VERSION.SDK_INT >= 30) listOf("WEBP" to Bitmap.CompressFormat.WEBP_LOSSY) else emptyList()

    private fun ver(bytes: ByteArray, pdf: Boolean, pagina: Int = 0): Quadro {
        val m = Memoria(VisorScreen.MAX).apply { write(bytes) }
        check(m.tipo() == (if (pdf) Memoria.Tipo.PDF else Memoria.Tipo.IMAGEM)) { "tipo: ${m.tipo()}" }
        return VisorIsolado.motor(targetContext.applicationContext, m, pdf, pagina)
    }

    private fun recusa(f: () -> Quadro) = runCatching(f).isFailure

    private fun caso(nome: String, prova: () -> Boolean) {
        val t = SystemClock.elapsedRealtime()
        val r = runCatching(prova)
        if (r.getOrNull() != true) falhas++
        linhas.append(if (r.getOrNull() == true) "ok     " else "FALHOU ").append(nome).append(" (${SystemClock.elapsedRealtime() - t} ms)")
        r.exceptionOrNull()?.let { linhas.append(": ").append(it) }
        linhas.append('\n')
    }

    private fun desenho(w: Int, h: Int, cor: Int) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(cor) }

    /** Páginas A4 com um retângulo de cor no meio. */
    private fun documento(cores: List<Int>): ByteArray {
        val d = PdfDocument()
        cores.forEachIndexed { i, cor ->
            val p = d.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
            val c: Canvas = p.canvas
            c.drawRect(100f, 100f, 495f, 742f, Paint().apply { color = cor })
            d.finishPage(p)
        }
        return ByteArrayOutputStream().also { d.writeTo(it); d.close() }.toByteArray()
    }

    /** A cor do meio da imagem é (quase) esta: o JPEG e o WebP não guardam as cores exatas. */
    private fun perto(b: Bitmap, cor: Int): Boolean {
        val c = b.getPixel(b.width / 2, b.height / 2)
        return listOf(Color.red(c) - Color.red(cor), Color.green(c) - Color.green(cor), Color.blue(c) - Color.blue(cor)).all { it in -12..12 }
    }
}
