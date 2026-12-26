package app.reczi.pgp

import android.annotation.SuppressLint
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.os.Process
import android.system.Os
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import app.reczi.pgp.core.DecryptResult
import app.reczi.pgp.core.PgpError
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/*
 * 1.15 (ponto 19, ideia do dono): ver um ficheiro desencriptado só dentro da app. O conteúdo fica em
 * memória ([Memoria]) e no ecrã da app, que já bloqueia capturas; nada em claro vai para um ficheiro.
 *
 * As fotografias e os PDF vêm de fora e podem trazer um ataque contra quem os descodifica (a libwebp de
 * 2023, CVE-2023-4863, é o caso mais conhecido). Por isso não se descodificam na app, que tem as chaves
 * em memória: vão por um cano a um processo isolado ([ServicoVisor], `isolatedProcess`), sem permissões,
 * sem acesso aos ficheiros da app e sem cofre, que só devolve píxeis. É o que a documentação do
 * PdfRenderer recomenda para ficheiros de fora. O processo morre a seguir a cada imagem ou página.
 */

/** Um ficheiro em claro só em memória. Passa de [limite], dá erro; [apagar] põe tudo a zeros. */
internal class Memoria(private val limite: Int) : OutputStream() {
    private var b = ByteArray(64 * 1024)
    var tamanho = 0
        private set

    override fun write(x: Int) = write(byteArrayOf(x.toByte()), 0, 1)

    override fun write(de: ByteArray, off: Int, n: Int) {
        if (n > limite - tamanho) throw PgpError(
            "Este ficheiro é grande de mais para ver aqui (mais de ${limite shr 20} MB). Abre-o outra vez e escolhe guardá-lo fora da app.",
        )
        if (tamanho + n > b.size) {
            val maior = ByteArray(minOf(limite, maxOf(b.size * 2, tamanho + n)))
            b.copyInto(maior, 0, 0, tamanho)
            b.fill(0)
            b = maior
        }
        de.copyInto(b, tamanho, off, off + n)
        tamanho += n
    }

    fun para(o: OutputStream) = o.write(b, 0, tamanho)

    fun apagar() {
        b.fill(0)
        b = ByteArray(0)
        tamanho = 0
    }

    enum class Tipo { TEXTO, IMAGEM, PDF, OUTRO }

    /** O que o ficheiro é, pelos bytes do começo: o nome pode mentir. */
    fun tipo(): Tipo {
        fun em(i: Int, s: String) = i + s.length <= tamanho && s.indices.all { b[i + it] == s[it].code.toByte() }
        return when {
            em(0, "\u00ff\u00d8\u00ff") || em(0, "\u0089PNG") || em(0, "GIF87a") || em(0, "GIF89a") || (em(0, "RIFF") && em(8, "WEBP")) ||
                (em(0, "\u0000") && em(4, "ftyp")) || (em(0, "BM") && em(6, "\u0000\u0000\u0000\u0000")) -> Tipo.IMAGEM
            (0 until minOf(1024, tamanho)).any { em(it, "%PDF-") } -> Tipo.PDF
            // Um texto não tem bytes de controlo, além do tab e dos fins de linha e de página.
            (0 until minOf(1 shl 20, tamanho)).any { b[it] in 0..31 && b[it].toInt() !in TEXTO_CONTROLO } -> Tipo.OUTRO
            else -> Tipo.TEXTO
        }
    }

    /** O ficheiro como texto (UTF-8 ou, se não for, Windows-1252): só o começo, com um aviso, se passar de [max] caracteres. */
    fun texto(max: Int = MainActivity.MAX_SHOWN_TEXT): String {
        val lido = CharBuffer.allocate(max)
        val utf8 = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        val r = utf8.decode(ByteBuffer.wrap(b, 0, tamanho), lido, true)
        lido.flip()
        val t = if (r.isError) String(b, 0, minOf(max, tamanho), charset("windows-1252")) else lido.toString()
        val cortado = if (r.isError) tamanho > max else r.isOverflow
        return t.removePrefix("\uFEFF") + if (cortado) "\n\n[… mostra-se só o início: o ficheiro tem ${tamanho shr 10} KB]" else ""
    }

    private companion object {
        val TEXTO_CONTROLO = setOf(9, 10, 12, 13)
    }
}

/** Uma imagem, ou uma página de um PDF, já em píxeis. */
internal class Quadro(val imagem: Bitmap, val paginas: Int)

/**
 * O processo isolado. Recebe dois canos (por um lê o ficheiro, pelo outro devolve os píxeis) e não sabe
 * nada da app. Se não conseguir mostrar, fecha o cano sem escrever.
 */
class ServicoVisor : Service() {
    override fun onBind(intent: Intent?): IBinder = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            // Fora de um processo isolado não descodifica nada (se o manifesto um dia perder o isolatedProcess).
            if (code != VisorIsolado.DESENHAR || (Build.VERSION.SDK_INT >= 28 && !Process.isIsolated())) return super.onTransact(code, data, reply, flags)
            val entra = ParcelFileDescriptor.CREATOR.createFromParcel(data)
            val sai = ParcelFileDescriptor.CREATOR.createFromParcel(data)
            val pdf = data.readInt() == 1
            val pagina = data.readInt()
            sai.use {
                runCatching {
                    val bytes = ParcelFileDescriptor.AutoCloseInputStream(entra).use { it.readBytes() }
                    VisorIsolado.responder(if (pdf) VisorIsolado.pagina(bytes, pagina) else VisorIsolado.imagem(bytes), sai)
                }
            }
            return true
        }
    }
}

internal object VisorIsolado {
    const val DESENHAR = IBinder.FIRST_CALL_TRANSACTION
    /** O lado maior de uma imagem ou de uma página, em píxeis: dá para ampliar e cabe em 36 MB. */
    const val LADO = 3000
    private const val MAGIA = 0x52435658 // "RCVX"
    private const val MAX_PAGINAS = 100_000
    /** Um ficheiro que prenda o descodificador não prende a app: ao fim disto o processo dele morre. */
    private const val ESPERA_MS = 20_000L

    /** Os testes trocam-no: no computador não há processos isolados. */
    internal var motor: (Context, Memoria, Boolean, Int) -> Quadro = ::pedir

    // ---- do lado do processo isolado

    fun imagem(b: ByteArray): Quadro {
        val lida = if (Build.VERSION.SDK_INT >= 28) comImageDecoder(b) else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(b, 0, b.size, o)
            var s = 1
            while (maxOf(o.outWidth, o.outHeight) / s > LADO) s *= 2
            BitmapFactory.decodeByteArray(b, 0, b.size, BitmapFactory.Options().apply { inSampleSize = s }) ?: throw IOException("imagem")
        }
        return Quadro(if (lida.config == Bitmap.Config.ARGB_8888) lida else lida.copy(Bitmap.Config.ARGB_8888, false), 1)
    }

    /** O ImageDecoder já roda as fotografias pela orientação que trazem. */
    @SuppressLint("NewApi") // só a partir do Android 9: ver [imagem]
    private fun comImageDecoder(b: ByteArray): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(b))) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        val f = LADO.toFloat() / maxOf(info.size.width, info.size.height)
        if (f < 1) d.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
    }

    /** O PdfRenderer precisa de um ficheiro onde possa saltar: este só existe em memória (memfd). */
    fun pagina(b: ByteArray, n: Int): Quadro {
        if (Build.VERSION.SDK_INT < 30) throw IOException("PDF")
        val fd = Os.memfd_create("visor", 0)
        try {
            var feito = 0
            while (feito < b.size) feito += Os.write(fd, b, feito, b.size - feito)
            PdfRenderer(ParcelFileDescriptor.dup(fd)).use { r ->
                r.openPage(n.coerceIn(0, r.pageCount - 1)).use { p ->
                    val f = LADO.toFloat() / maxOf(p.width, p.height)
                    val bmp = Bitmap.createBitmap((p.width * f).toInt().coerceAtLeast(1), (p.height * f).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return Quadro(bmp, r.pageCount)
                }
            }
        } finally {
            Os.close(fd)
        }
    }

    fun responder(q: Quadro, sai: ParcelFileDescriptor) {
        val px = ByteBuffer.allocate(q.imagem.width * q.imagem.height * 4)
        q.imagem.copyPixelsToBuffer(px)
        DataOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(sai)).use { o ->
            for (n in listOf(MAGIA, q.paginas, q.imagem.width, q.imagem.height)) o.writeInt(n)
            o.write(px.array())
        }
    }

    // ---- do lado da app (no fio de trabalho)

    private fun pedir(ctx: Context, dados: Memoria, pdf: Boolean, pagina: Int): Quadro {
        val chegou = CountDownLatch(1)
        var servico: IBinder? = null
        val ligacao = object : ServiceConnection {
            override fun onServiceConnected(nome: ComponentName?, b: IBinder?) { servico = b; chegou.countDown() }
            override fun onServiceDisconnected(nome: ComponentName?) {}
        }
        val largou = AtomicBoolean()
        // Largar o serviço mata o processo isolado: já não serve para mais nada.
        val largar = Runnable { if (largou.compareAndSet(false, true)) runCatching { ctx.unbindService(ligacao) } }
        val main = Handler(Looper.getMainLooper())
        try {
            if (!ctx.bindService(Intent(ctx, ServicoVisor::class.java), ligacao, Context.BIND_AUTO_CREATE)) throw IOException("sem serviço")
            chegou.await(ESPERA_MS, TimeUnit.MILLISECONDS)
            val b = servico ?: throw IOException("o serviço não respondeu")
            main.postDelayed(largar, ESPERA_MS)
            val (leFicheiro, escreveFicheiro) = ParcelFileDescriptor.createPipe()
            val (lePixeis, escrevePixeis) = ParcelFileDescriptor.createPipe()
            val pedido = Parcel.obtain()
            try {
                leFicheiro.writeToParcel(pedido, 0)
                escrevePixeis.writeToParcel(pedido, 0)
                pedido.writeInt(if (pdf) 1 else 0)
                pedido.writeInt(pagina)
                b.transact(DESENHAR, pedido, null, IBinder.FLAG_ONEWAY)
            } finally {
                pedido.recycle()
                leFicheiro.close()
                escrevePixeis.close()
            }
            thread { runCatching { ParcelFileDescriptor.AutoCloseOutputStream(escreveFicheiro).use { dados.para(it) } } }
            return ler(DataInputStream(ParcelFileDescriptor.AutoCloseInputStream(lePixeis)))
        } finally {
            main.removeCallbacks(largar)
            largar.run()
        }
    }

    /** Só números e píxeis, com os limites confirmados: do outro lado pode já estar um atacante. */
    internal fun ler(i: DataInputStream): Quadro = i.use {
        if (i.readInt() != MAGIA) throw IOException("resposta estranha")
        val paginas = i.readInt()
        val w = i.readInt()
        val h = i.readInt()
        if (paginas !in 1..MAX_PAGINAS || w !in 1..LADO || h !in 1..LADO) throw IOException("resposta estranha")
        val px = ByteArray(w * h * 4)
        i.readFully(px)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.copyPixelsFromBuffer(ByteBuffer.wrap(px))
        px.fill(0)
        Quadro(bmp, paginas)
    }
}

/** Uma imagem que se amplia com dois dedos e se arrasta com um; dois toques ampliam ou voltam ao início. */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
internal class Lupa(ctx: Context) : View(ctx) {
    private var imagem: Bitmap? = null
    private var zoom = 1f
    private var dx = 0f
    private var dy = 0f
    private val tinta = Paint(Paint.FILTER_BITMAP_FLAG)
    private val onde = Matrix()

    fun mostrar(b: Bitmap?) {
        imagem?.run { if (isMutable) eraseColor(0); recycle() }
        imagem = b
        ampliar(0f, 0f, 1f)
    }

    private fun base() = imagem?.let { minOf(width.toFloat() / it.width, height.toFloat() / it.height) } ?: 1f

    /** Passa a [novo], com o ponto (x, y), medido a partir do centro, no mesmo sítio do ecrã. */
    private fun ampliar(x: Float, y: Float, novo: Float) {
        val z = novo.coerceIn(1f, 8f)
        dx = x - (x - dx) * z / zoom
        dy = y - (y - dy) * z / zoom
        zoom = z
        mover(0f, 0f)
    }

    private fun mover(x: Float, y: Float) {
        val b = imagem
        val fx = if (b == null) 0f else ((b.width * base() * zoom - width) / 2).coerceAtLeast(0f)
        val fy = if (b == null) 0f else ((b.height * base() * zoom - height) / 2).coerceAtLeast(0f)
        dx = (dx + x).coerceIn(-fx, fx)
        dy = (dy + y).coerceIn(-fy, fy)
        invalidate()
    }

    private val dedos = ScaleGestureDetector(ctx, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            ampliar(d.focusX - width / 2f, d.focusY - height / 2f, zoom * d.scaleFactor)
            return true
        }
    })
    private val dedo = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, x: Float, y: Float): Boolean { mover(-x, -y); return true }
        override fun onDoubleTap(e: MotionEvent): Boolean {
            ampliar(e.x - width / 2f, e.y - height / 2f, if (zoom > 1f) 1f else 3f)
            return true
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        dedos.onTouchEvent(e)
        dedo.onTouchEvent(e)
        return true
    }

    override fun onDraw(c: Canvas) {
        val b = imagem ?: return
        val s = base() * zoom
        onde.setTranslate(-b.width / 2f, -b.height / 2f)
        onde.postScale(s, s)
        onde.postTranslate(width / 2f + dx, height / 2f + dy)
        c.drawBitmap(b, onde, tinta)
    }
}

/** O ecrã onde se vê o ficheiro. Não está no menu: abre-se a partir de Ler, e sair dele apaga tudo da memória. */
internal class VisorScreen(a: MainActivity) : Screen(a, "Ver ficheiro") {
    private val nome = nameView("")
    private val estado = TextView(a)
    private val texto = TextView(a).apply { setTextIsSelectable(false); textSize = 16f; setPadding(0, dp(8), 0, dp(8)) }
    private val lerTexto = scroll(texto)
    private val lupa = Lupa(a)
    private val paginas = label("").apply { gravity = Gravity.CENTER }
    private val passar = LinearLayout(a).apply {
        orientation = LinearLayout.HORIZONTAL
        addView(button("‹ Anterior") { pagina(atual - 1) })
        addView(paginas, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(button("Seguinte ›") { pagina(atual + 1) })
    }
    private val copiar = button("Copiar (limpa após ~45 s)") { a.copy(texto.text.toString(), sensitive = true) }
    private var dados: Memoria? = null
    private var pdf = false
    private var atual = 0
    private var total = 0
    override val view: View = column().apply {
        addView(nome)
        addView(estado)
        val area = FrameLayout(a)
        area.addView(lerTexto)
        area.addView(lupa)
        addView(area, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        addView(passar)
        addView(copiar)
        addView(button("Fechar") { a.messages.open(write = false) })
    }
    override val aberto get() = dados != null
    override val help get() =
        "O ficheiro foi desencriptado para a memória e só existe neste ecrã: nada ficou guardado em claro, e as capturas de ecrã estão " +
            "bloqueadas. Ao sair daqui (Fechar, voltar ou outro ecrã do menu) apaga-se da memória.\n\n" +
            "• Fotografias e PDF: amplia com dois dedos, arrasta com um; dois toques ampliam ou voltam ao tamanho do ecrã.\n" +
            "• Quem os abre é um processo à parte, sem acesso às tuas chaves nem aos ficheiros da app, para um ficheiro mal-intencionado " +
            "não chegar a elas.\n" +
            "• Se ficares um tempo sem tocar no ecrã, o ficheiro também sai (☰ > Definições).\n\n" +
            "Não impede ninguém de fotografar o ecrã com outro telemóvel. Só mostra fotografias, texto e PDF (o PDF precisa de Android 11), " +
            "até ${MAX shr 20} MB; o resto guarda-se fora da app."

    override fun refresh() {}

    fun mostrar(m: Memoria, comoSeChama: String, r: DecryptResult) {
        clearSensitive()
        dados = m
        a.show(MainActivity.TAB_VIEWER)
        val tipo = m.tipo()
        val escrito = if (tipo == Memoria.Tipo.TEXTO) m.texto() else ""
        nome.text = comoSeChama
        // Com o texto do ficheiro à vista: se imitar esta linha, a app avisa, como nas mensagens.
        val (linha, cor) = a.signatureText(r.copy(text = escrito))
        estado.text = linha
        estado.setTextColor(cor)
        when {
            m.tamanho == 0 -> dizer("O ficheiro está vazio.")
            tipo == Memoria.Tipo.TEXTO -> { dizer(escrito); copiar.visibility = View.VISIBLE }
            tipo == Memoria.Tipo.OUTRO -> dizer("Este ficheiro não é uma fotografia, um texto nem um PDF, por isso não se vê aqui. $GUARDA")
            else -> { pdf = tipo == Memoria.Tipo.PDF; pagina(0) }
        }
        a.abriu()
    }

    private fun dizer(t: String) {
        lupa.mostrar(null)
        lupa.visibility = View.GONE
        texto.text = t
        lerTexto.visibility = View.VISIBLE
    }

    private fun pagina(n: Int) {
        val m = dados ?: return
        if (n < 0 || (total > 0 && n >= total)) return
        a.work("A mostrar…", { runCatching { VisorIsolado.motor(a.applicationContext, m, pdf, n) } }) { r ->
            if (dados !== m) return@work r.getOrNull()?.imagem?.recycle() ?: Unit
            atual = n
            r.fold({ q ->
                total = q.paginas
                lupa.mostrar(q.imagem)
                lupa.contentDescription = if (pdf) "Página ${n + 1} de $total" else "Fotografia"
                lupa.visibility = View.VISIBLE
                lerTexto.visibility = View.GONE
            }) {
                dizer(
                    (if (it is OutOfMemoryError) "Não há memória para mostrar este ficheiro. "
                    else if (pdf && Build.VERSION.SDK_INT < 30) "Para ver um PDF aqui é preciso Android 11 ou mais recente. "
                    else "Não consegui mostrar ${if (total > 1) "esta página" else "este ficheiro"} (${if (pdf) "um PDF com palavra-passe ou estragado" else "um formato que o Android não abre aqui, como HEIC, ou estragado"}). ") + GUARDA,
                )
            }
            // Uma página estragada não impede de ver as outras.
            paginas.text = "Página ${n + 1} de $total"
            passar.visibility = if (total > 1) View.VISIBLE else View.GONE
        }
    }

    override fun clearSensitive() {
        dados?.apagar()
        dados = null
        atual = 0
        total = 0
        nome.text = ""
        estado.text = ""
        texto.text = ""
        lupa.mostrar(null)
        for (v in listOf(lerTexto, lupa, passar, copiar)) v.visibility = View.GONE
    }

    override fun esquecer(porque: String) {
        clearSensitive()
        dizer("$porque Para o veres outra vez, abre-o de novo em ☰ > Ler.")
    }

    companion object {
        const val MAX = 32 shl 20
        private const val GUARDA = "Para o abrires noutra app, volta a Ler, escolhe-o outra vez e carrega em \"Guardar fora da app…\"."
    }
}
