package app.reczi.pgp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.cardemulation.CardEmulation
import android.nfc.tech.IsoDep
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.os.SystemClock
import android.provider.Settings
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import app.reczi.pgp.core.Backup
import app.reczi.pgp.core.ChatKeyNeeded
import app.reczi.pgp.core.BackupContents
import app.reczi.pgp.core.CodeWords
import app.reczi.pgp.core.Contact
import app.reczi.pgp.core.DecryptResult
import app.reczi.pgp.core.Disguise
import app.reczi.pgp.core.CertPt
import app.reczi.pgp.core.ChavesDeFora
import app.reczi.pgp.core.ChaveNfc
import app.reczi.pgp.core.KeyInfo
import app.reczi.pgp.core.Lock
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.PgpError
import app.reczi.pgp.core.PinResult
import app.reczi.pgp.core.Qr
import app.reczi.pgp.core.SignatureStatus
import app.reczi.pgp.core.Snapshot
import app.reczi.pgp.core.StoreLockedException
import app.reczi.pgp.core.Vault
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Protege uma janela da app (a principal e cada diálogo):
 * - sem capturas nem gravações de ecrã (FLAG_SECURE);
 * - no Android 12+, sem janelas de outras apps por cima;
 * - no Android 14+, o conteúdo fica escondido dos serviços de acessibilidade que não são
 *   ferramentas de acessibilidade. Esses serviços leem tudo o que está no ecrã e são o truque
 *   preferido do spyware; o FLAG_SECURE não os trava. O TalkBack e outras ferramentas a sério
 *   continuam a funcionar.
 */
internal fun protectWindow(w: android.view.Window?) {
    w ?: return
    w.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    if (Build.VERSION.SDK_INT >= 31) w.setHideOverlayWindows(true)
    if (Build.VERSION.SDK_INT >= 34) w.decorView.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES)
}

class MainActivity : Activity(), Ui {
    override val ctx: Activity get() = this
    private lateinit var store: KeystoreStore
    internal lateinit var vault: Vault
    internal var snap = Snapshot(emptyList(), emptyList(), emptyList())
    internal var loaded = false

    private val worker get() = Vaults.worker
    private val main = Handler(Looper.getMainLooper())
    private var progress: AlertDialog? = null
    private var running = 0

    private lateinit var content: FrameLayout
    private lateinit var screens: List<Screen>
    // Navegação: barra de cima (☰, título, ajuda) e menu lateral.
    private lateinit var menuButton: Button
    internal lateinit var titleView: TextView
    private lateinit var drawer: FrameLayout
    private lateinit var drawerPanel: LinearLayout
    private lateinit var signing: SignScreen
    internal lateinit var messages: MessagesScreen
    internal lateinit var contacts: ContactsScreen
    private lateinit var notes: NotesScreen
    private lateinit var keys: KeysScreen
    internal lateinit var enc: EncryptScreen
    internal lateinit var dec: DecryptScreen
    internal lateinit var visor: VisorScreen
    private var current = 0

    // Pedidos ao seletor de ficheiros: guardados no estado para sobreviverem à recriação da atividade.
    private var pendingOpen: String? = null
    private var pendingBackupFpr: String? = null
    /** Encriptar/desencriptar ficheiros: o ficheiro de entrada já escolhido e o que fazer com ele. */
    private var pendingIn: String? = null
    private var pendingSave: String? = null
    /** Leitura de QR à espera da permissão da câmara. */
    private var pendingScan: String? = null
    private var stoppedAt = 0L
    /** 1.12: tapa a janela quando a app deixa de estar à frente. */
    private lateinit var cortinaView: View

    // Bloqueio da app (PIN próprio e/ou impressão digital / bloqueio do telemóvel).
    private var locked = false
    internal var hasPin = false
    internal var hasPanic = false
    /** 1.13: há PIN de isco (no modo isco, como o cofre o mostra: ver Vault.setDecoy). */
    internal var hasDecoy = false
    private var everLoaded = false
    /** O cofre não abriu por o telemóvel estar bloqueado: tenta-se de novo ao voltar à app. */
    private var waitingForUnlock: (() -> Unit)? = null
    private var pendingShare: Intent? = null

    // ------------------------------------------------------------------ ciclo de vida

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        secureWindow(window)
        store = Vaults.store(this)
        vault = Vaults.vault(this)
        // NFC (1.11): a partilha só existe com o ecrã aberto. Se a app parou a meio de uma (fechada à
        // força, ou o telemóvel desligou-se), o serviço do NFC fica ligado: desliga-se aqui.
        PartilhaNfc.fechar(this)
        pendingOpen = savedInstanceState?.getString(STATE_OPEN)
        pendingBackupFpr = savedInstanceState?.getString(STATE_BACKUP)
        pendingIn = savedInstanceState?.getString(STATE_IN)
        pendingSave = savedInstanceState?.getString(STATE_SAVE)
        pendingScan = savedInstanceState?.getString(STATE_SCAN)

        enc = EncryptScreen(this)
        dec = DecryptScreen(this)
        messages = MessagesScreen(this)
        contacts = ContactsScreen(this)
        notes = NotesScreen(this)
        keys = KeysScreen(this)
        signing = SignScreen(this)
        visor = VisorScreen(this)
        // A ordem é a dos índices TAB_*: Mensagens (Escrever e Ler), Contactos, Notas, Chaves, Definições, Assinar,
        // e o visor de ficheiros (1.15), que não está no menu.
        screens = listOf(messages, contacts, notes, keys, SettingsScreen(this), signing, visor)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        page.addView(topBar())
        content = FrameLayout(this)
        page.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        drawer = buildDrawer()
        val root = FrameLayout(this).apply { fitsSystemWindows = true }
        root.addView(page)
        root.addView(drawer)
        root.addView(cortina())
        setContentView(root)

        val fromHistory = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        val share = if (savedInstanceState == null && !fromHistory) intent else null
        startup(share)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (loaded && !locked) handleShare(intent) else pendingShare = intent
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_OPEN, pendingOpen)
        outState.putString(STATE_BACKUP, pendingBackupFpr)
        outState.putString(STATE_IN, pendingIn)
        outState.putString(STATE_SAVE, pendingSave)
        outState.putString(STATE_SCAN, pendingScan)
    }

    override fun onPause() {
        // O NFC só fica ligado com a app à frente: ao sair, fecham-se já a partilha e o modo de leitor.
        fecharNfc()
        tapar(true)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        // No Android 15 ou mais recente, o onPause pode não chegar quando outra app abre esta e se põe
        // por cima (Guardsquare, correção de 28-10-2025): só o onResume chega. Por isso, aí, só se
        // destapa quando a app fica mesmo à frente (onTopResumedActivityChanged).
        tapar(Build.VERSION.SDK_INT >= 35)
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        tapar(!isTopResumedActivity)
    }

    private var tapado = false
    /** A visibilidade de cada parte do ecrã antes de a cortina a esconder. */
    private val antesDaCortina = HashMap<View, Int>()

    /**
     * 1.12: com a app fora da frente, o ecrã fica tapado, o que está por baixo deixa de ser desenhado e
     * os diálogos ficam escondidos ([Cortina]).
     */
    private fun tapar(sim: Boolean) {
        if (!::cortinaView.isInitialized || sim == tapado) return
        tapado = sim
        val root = cortinaView.parent as? ViewGroup ?: return
        if (sim) {
            for (i in 0 until root.childCount) root.getChildAt(i).takeIf { it !== cortinaView }?.let { v ->
                antesDaCortina[v] = v.visibility
                v.visibility = View.INVISIBLE
            }
            cortinaView.visibility = View.VISIBLE
            Cortina.fechar()
        } else {
            for ((v, vis) in antesDaCortina) v.visibility = vis
            antesDaCortina.clear()
            cortinaView.visibility = View.GONE
            Cortina.abrir()
        }
    }

    /**
     * O que se vê (e o que fica desenhado) quando a app não está à frente: só o nome. Um toque destapa:
     * se outra app estiver por cima, o toque vai para ela e não chega aqui.
     */
    private fun cortina(): View = FrameLayout(this).apply {
        setBackgroundColor(BRAND_BLACK)
        visibility = View.GONE
        isClickable = true
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        setOnClickListener { tapar(false) }
        addView(TextView(this@MainActivity).apply {
            text = "Reczi cypher"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }.also { cortinaView = it }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // Ao fim de 5 minutos fora da app, apaga do ecrã as mensagens em claro.
        val away = if (stoppedAt == 0L) 0L else SystemClock.elapsedRealtime() - stoppedAt
        if (away > 5 * 60_000) screens.forEach { if (it.aberto) it.esquecer("Saiu do ecrã depois de 5 minutos fora da app.") else it.clearSensitive() }
        vigiar()
        // O cofre não abriu por o telemóvel estar bloqueado: tenta de novo (e volta a pedir o PIN).
        waitingForUnlock?.let { retry ->
            waitingForUnlock = null
            retry()
            return
        }
        // Volta a bloquear ao fim de um minuto fora da app (mas não a meio de escolher um ficheiro).
        val picking = pendingOpen != null || pendingBackupFpr != null || pendingSave != null
        if (away > LOCK_AFTER_MS && loaded && !locked && !picking && lockEnabled()) showLock()
    }

    override fun onDestroy() {
        progress?.dismiss()
        main.removeCallbacks(vigia)
        if (::visor.isInitialized) visor.clearSensitive()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ o que está aberto sai do ecrã (1.15, ponto 19)

    /** O último toque, em tempo desde que o telemóvel ligou (mudar a hora não conta). */
    private var ultimoToque = 0L
    private val vigia = Runnable { vigiar() }

    override fun onUserInteraction() {
        super.onUserInteraction()
        ultimoToque = SystemClock.elapsedRealtime()
    }

    /** Uma mensagem, uma nota ou um ficheiro acabados de abrir: o tempo começa a contar. */
    internal fun abriu() {
        ultimoToque = SystemClock.elapsedRealtime()
        vigiar()
    }

    /** O tempo sem toques escolhido nas Definições, em segundos (0: só depois de 5 minutos fora da app). */
    internal fun ecraSegundos() = prefs.getInt(PREF_ECRA, ECRA_OPCOES[2].first)

    /**
     * Tira do ecrã o que está aberto (nunca o que estás a escrever) ao fim do tempo escolhido sem toques, com a app
     * à frente ou não; e uma mensagem da conversa privada quando acaba o prazo que quem a escreveu marcou.
     */
    private fun vigiar() {
        main.removeCallbacks(vigia)
        if (!::visor.isInitialized) return
        val abertos = listOf(dec, notes, visor)
        fun faltaPrazo() = dec.ate?.let { it - System.currentTimeMillis() } ?: Long.MAX_VALUE
        if (dec.aberto && faltaPrazo() <= 0) dec.esquecer("⌛ Passou o prazo desta mensagem: saiu do ecrã, e já não volta a abrir.")
        val limite = ecraSegundos() * 1000L
        val falta = if (limite > 0) ultimoToque + limite - SystemClock.elapsedRealtime() else Long.MAX_VALUE
        if (falta <= 0) {
            val tempo = ECRA_OPCOES.firstOrNull { it.first * 1000L == limite }?.second ?: "${limite / 1000} s"
            abertos.filter { it.aberto }.forEach { it.esquecer("Saiu do ecrã ao fim de $tempo sem lhe tocares (muda-se em ☰ > Definições).") }
        }
        if (abertos.none { it.aberto }) return
        // Volta a ver pelo menos de minuto a minuto: a hora do telemóvel pode mudar.
        val proximo = minOf(falta, faltaPrazo())
        if (proximo < Long.MAX_VALUE) main.postDelayed(vigia, proximo.coerceIn(100, 60_000))
    }

    /** Um dia e uma hora, como se escrevem em Portugal. */
    internal fun quando(ms: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag("pt-PT")).format(Date(ms))

    /** Lê o cofre em segundo plano; se não for possível abri-lo, mostra o ecrã de recuperação. */
    private fun load(firstTime: Boolean = false, then: () -> Unit = {}) {
        work("A abrir o cofre…", {
            try {
                if (store.isKeyLost()) Result.failure(VaultKeyLostException()) else {
                    // Até à 1.4.2 havia fingerprints em claro fora do cofre. Se falhar, fica para a próxima abertura.
                    runCatching { movePrefsToVault() }
                    runCatching { QuickPass(this).moveIntoVault() }
                    // 1.9, ponto 12: as chaves de mensagens saltadas com 7 dias ou mais saem do cofre.
                    runCatching { vault.purgeChats() }
                    // 1.10, ponto 14: o CERT.PT entra nos contactos uma vez; cada versão nova junta-lhe a cópia que traz.
                    runCatching { certPtNestaVersao() }
                    Result.success(vault.snapshot())
                }
            } catch (e: Exception) {
                Result.failure<Snapshot>(e)
            }
        }) { r ->
            r.fold({ s ->
                snap = s
                loaded = true
                everLoaded = true
                if (firstTime) show(if (s.myKeys.isEmpty()) TAB_KEYS else TAB_MESSAGES) else screens[current].refresh()
                if (firstTime) warnExpiring(s)
                if (firstTime) welcome(s)
                then()
            }) { e ->
                // Telemóvel bloqueado a meio: volta a passar pelo PIN quando for desbloqueado.
                if (e is StoreLockedException) showDeviceLocked { startup(pendingShare) } else showOpenFailed(e) { load(firstTime = true) }
            }
        }
    }

    // ------------------------------------------------------------------ bloqueio da app

    private fun lockEnabled() = hasPin || prefs.getBoolean(PREF_LOCK_BIO, false)

    /**
     * Ao abrir: vê se há PIN da app e mostra o ecrã de bloqueio, ou abre logo o cofre. Não conseguir
     * ler o PIN nunca é o mesmo que não haver PIN: nesse caso a app não abre o cofre (até à 1.4.5,
     * um erro a ler o PIN deixava entrar sem ele).
     */
    private fun startup(share: Intent?) {
        pendingShare = share
        // 1.13: abrir de novo começa sempre fora do modo isco, e o PIN decide outra vez. Sem isto, tirar o PIN
        // (a fingir) no modo isco e reabrir a app abria-a no modo normal sem PIN.
        if (vault.decoy) {
            everLoaded = false
            screens.forEach { it.clearSensitive() }
        }
        work("A abrir…", {
            vault.setDecoy(false)
            // null: a chave do cofre desapareceu (vai para o ecrã de recuperação, que não abre nada).
            runCatching { if (store.isKeyLost()) null else Triple(vault.hasPin(), vault.hasPanicPin(), vault.hasDecoyPin()) }
        }) { r ->
            val pins = r.getOrElse { e ->
                return@work if (e is StoreLockedException) showDeviceLocked { startup(pendingShare) }
                else showOpenFailed(e) { startup(pendingShare) }
            } ?: return@work showOpenFailed(VaultKeyLostException()) { startup(pendingShare) }
            hasPin = pins.first
            hasPanic = pins.second
            hasDecoy = pins.third
            if (lockEnabled()) showLock() else unlocked()
        }
    }

    /** O cofre só abre com o telemóvel desbloqueado (Android 15+): espera, e tenta de novo ao voltar. */
    private fun showDeviceLocked(retry: () -> Unit) {
        loaded = false
        locked = true
        waitingForUnlock = retry
        content.removeAllViews()
        val col = column()
        col.addView(heading("Desbloqueia o telemóvel"))
        col.addView(label("O cofre só abre com o telemóvel desbloqueado. Desbloqueia-o e volta a esta app."))
        col.addView(button("Tentar de novo") {
            waitingForUnlock = null
            retry()
        })
        content.addView(scroll(col))
    }

    private fun unlocked(decoy: Boolean = false) {
        locked = false
        val share = pendingShare
        pendingShare = null
        // 1.13: o PIN de isco liga o modo isco; qualquer outra forma de entrar desliga-o. Ao mudar de modo,
        // o que estava nos ecrãs sai e o cofre lê-se outra vez.
        if (vault.decoy != decoy) {
            screens.forEach { it.clearSensitive() }
            enc.forgetChoices()
            work("A abrir…", { vault.setDecoy(decoy); Triple(vault.hasPin(), vault.hasPanicPin(), vault.hasDecoyPin()) }) { (pin, panic, isco) ->
                hasPin = pin
                hasPanic = panic
                hasDecoy = isco
                load(firstTime = true) { handleShare(share) }
            }
            return
        }
        if (everLoaded) {
            loaded = true
            show(current)
            handleShare(share)
        } else {
            load(firstTime = true) { handleShare(share) }
        }
    }

    private fun showLock() {
        locked = true
        content.removeAllViews()
        menuButton.alpha = 0.4f
        helpButton.visibility = View.GONE
        titleView.text = "Reczi cypher"
        if (::drawer.isInitialized) drawer.visibility = View.GONE
        val bio = prefs.getBoolean(PREF_LOCK_BIO, false)
        val col = column(dp(24))
        col.addView(heading("Reczi cypher bloqueada"))
        if (hasPin) {
            val pin = field("PIN", InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
            val msg = label("")
            col.addView(pin)
            col.addView(showToggle(pin))
            col.addView(msg)
            col.addView(guard(primaryButton("Entrar") { tryPin(pin, msg) }))
        }
        if (bio) col.addView(button("Impressão digital / bloqueio do telemóvel") { systemUnlock() })
        content.addView(scroll(col))
        if (bio) systemUnlock()
    }

    /**
     * Quanto falta esperar depois de demasiados PINs errados. Conta pelo tempo desde que o telemóvel
     * ligou (SystemClock.elapsedRealtime), não pela hora: mudar a hora nas definições não salta a
     * espera. Se o telemóvel reiniciou entretanto (esse tempo volta a zero), a espera começa de novo.
     */
    private fun pinWaitLeft(): Long {
        val wait = prefs.getLong(PREF_PIN_WAIT, 0)
        if (wait <= 0) return 0
        val now = SystemClock.elapsedRealtime()
        val boot = bootCount()
        if (prefs.getInt(PREF_PIN_BOOT, -1) != boot) {
            prefs.edit().putLong(PREF_PIN_DEADLINE, now + wait).putInt(PREF_PIN_BOOT, boot).apply()
            return wait
        }
        return (prefs.getLong(PREF_PIN_DEADLINE, 0) - now).coerceIn(0, wait)
    }

    private fun bootCount(): Int = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)

    private fun tryPin(pin: EditText, msg: TextView) {
        val wait = pinWaitLeft()
        if (wait > 0) {
            pin.setText("")
            msg.text = "Demasiadas tentativas. Espera ${wait / 1000 + 1} s."
            return
        }
        val chars = pin.takeChars()
        if (chars.isEmpty()) return
        work("A abrir…", { try { vault.checkPin(chars) } finally { chars.fill('\u0000') } }) { r ->
            when (r) {
                PinResult.Ok -> {
                    prefs.edit().remove(PREF_PIN_FAILS).remove(PREF_PIN_UNTIL).remove(PREF_PIN_WAIT).remove(PREF_PIN_DEADLINE).remove(PREF_PIN_BOOT).apply()
                    unlocked()
                }
                PinResult.Panic -> panic()
                // 1.13: o PIN de isco abre a app sem códigos, conversas privadas nem notas (ver Vault.setDecoy).
                PinResult.Decoy -> {
                    prefs.edit().remove(PREF_PIN_FAILS).remove(PREF_PIN_UNTIL).remove(PREF_PIN_WAIT).remove(PREF_PIN_DEADLINE).remove(PREF_PIN_BOOT).apply()
                    unlocked(decoy = true)
                }
                PinResult.Wrong -> {
                    // A partir da 5.ª tentativa errada, cada erro obriga a esperar o dobro (30 s, 1 min, ... até 1 h).
                    val fails = prefs.getInt(PREF_PIN_FAILS, 0) + 1
                    val edit = prefs.edit().putInt(PREF_PIN_FAILS, fails)
                    if (fails >= 5) {
                        val wait = (30_000L shl (fails - 5).coerceAtMost(7)).coerceAtMost(MAX_PIN_WAIT_MS)
                        edit.putLong(PREF_PIN_WAIT, wait).putLong(PREF_PIN_DEADLINE, SystemClock.elapsedRealtime() + wait)
                            .putInt(PREF_PIN_BOOT, bootCount()).remove(PREF_PIN_UNTIL)
                    }
                    edit.apply()
                    msg.text = "PIN errado."
                    msg.setTextColor(red)
                }
            }
        }
    }

    /**
     * PIN de pânico: apaga tudo (chaves, contactos, notas, códigos, PINs e a chave do Keystore) e
     * abre a app vazia, como se fosse nova. O rótulo do progresso é o mesmo de uma abertura normal.
     */
    private fun panic() {
        work("A abrir…", {
            // Primeiro a chave do Keystore e os ficheiros, de uma vez: sem a chave, o que sobrar no
            // armazenamento já não se lê. Depois esquece o que estava em memória.
            store.wipe()
            runCatching { vault.wipe() }
            vault.clearCache()
            clearClipboard()
            prefs.edit().clear().commit()
        }) {
            hasPin = false
            hasPanic = false
            hasDecoy = false
            everLoaded = false
            loaded = false
            snap = Snapshot(emptyList(), emptyList(), emptyList())
            screens.forEach { it.clearSensitive() }
            enc.forgetChoices()
            unlocked()
        }
    }

    /** Desbloqueia com a impressão digital ou com o PIN/padrão do próprio telemóvel. */
    private fun systemUnlock() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        // Sem bloqueio de ecrã no telemóvel não há com que confirmar. Só o dono o consegue tirar
        // (o Android pede o PIN atual), por isso deixa-se entrar e avisa-se.
        if (km == null || !km.isDeviceSecure) {
            if (hasPin) return alert("Bloqueio", "O telemóvel já não tem bloqueio de ecrã. Usa o PIN da app.")
            unlocked()
            return alert("Bloqueio", "O telemóvel já não tem bloqueio de ecrã, por isso a app abriu sem pedir nada. Define um bloqueio nas definições do Android.")
        }
        if (Build.VERSION.SDK_INT >= 30) {
            BiometricPrompt.Builder(this)
                .setTitle("Reczi cypher")
                .setSubtitle("Desbloquear a app")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        if (locked && !isDestroyed) unlocked()
                    }
                })
        } else {
            // Android 8 a 10: o ecrã do sistema que confirma o bloqueio do telemóvel.
            @Suppress("DEPRECATION")
            val intent = km.createConfirmDeviceCredentialIntent("Reczi cypher", "Desbloquear a app")
            if (intent == null) unlocked() else startActivityForResult(intent, REQ_UNLOCK)
        }
    }

    /** Pede um PIN novo (duas vezes). */
    internal fun askNewPin(title: String, hint: String, onOk: (CharArray) -> Unit) =
        askPassphrase(title, hint, repeat = true, fieldHint = "PIN (mín. ${Lock.MIN_PIN} algarismos)", numeric = true, onOk = onOk)

    /** Antes de mudar ou tirar o bloqueio, confirma o PIN atual. */
    internal fun withCurrentPin(then: () -> Unit) {
        if (!hasPin) return then()
        askPassphrase("PIN atual", "", fieldHint = "PIN", numeric = true) { chars ->
            work("A verificar…", { try { vault.confirmPin(chars) } finally { chars.fill('\u0000') } }) { ok ->
                if (ok) then() else alert("PIN", "PIN errado.")
            }
        }
    }

    /** Guarda uma alteração aos PINs e atualiza o que o ecrã mostra. */
    internal fun changePins(task: () -> Unit, done: () -> Unit = {}) {
        work("A guardar…", { task(); Triple(vault.hasPin(), vault.hasPanicPin(), vault.hasDecoyPin()) }) { (pin, panic, isco) ->
            hasPin = pin
            hasPanic = panic
            hasDecoy = isco
            screens[current].refresh()
            done()
        }
    }

    /** Ao abrir a app, avisa das chaves (tuas e de contactos verificados) que expiram em breve. */
    private fun warnExpiring(s: Snapshot) {
        val lines = s.myKeys.map { "A tua chave" to it.info }
            .plus(s.contacts.filter { it.verified }.map { "Contacto" to it.info })
            .mapNotNull { (who, info) ->
                ChavesDeFora.validade(info).takeIf { it.estado == ChavesDeFora.Estado.A_ACABAR }?.let { "$who ${info.userId}: faltam ${it.dias} dia(s)" }
            }
        if (lines.isEmpty()) return
        alert(
            "Chaves quase a expirar",
            lines.joinToString("\n") + "\n\nAs tuas: usa Mais opções > \"Prolongar validade\" em ☰ > As minhas chaves e volta a enviar a chave pública. " +
                "As dos contactos: pede-lhes a chave atualizada. Depois de expirar, a app deixa de encriptar para esse contacto até a importares de novo."
        )
    }

    /**
     * Ponto 14 (1.10): o CERT.PT nesta versão da app (ver [Vault.certPtNestaVersao]). Num cofre sem
     * chaves tuas não faz nada; a marca fica no cofre, não nas preferências do Android.
     */
    private fun certPtNestaVersao() {
        vault.certPtNestaVersao(versionCode().toString())
    }

    @Suppress("DEPRECATION")
    private fun versionCode(): Long {
        val i = packageManager.getPackageInfo(packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else i.versionCode.toLong()
    }

    /** Altera o cofre em segundo plano e volta a mostrar o separador com os dados novos. */
    internal fun <T> change(label: String, task: () -> T, done: (T) -> Unit = {}) {
        work(label, {
            val r = task()
            // 1.10, ponto 14: com a primeira chave tua (criada, importada ou restaurada), entra o CERT.PT.
            runCatching { certPtNestaVersao() }
            r to vault.snapshot()
        }) { (r, s) ->
            snap = s
            screens[current].refresh()
            done(r)
        }
    }

    /** Texto partilhado de outra app (email, mensagens...). */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val shared = runCatching { intent.getCharSequenceExtra(Intent.EXTRA_TEXT) }.getOrNull()
        setIntent(Intent(this, MainActivity::class.java))
        // Limite antes de tudo o resto (auditoria, achado 3): um texto gigante não chega a ser lido.
        if (shared != null && shared.length > MAX_INPUT_TEXT) return alert("Partilha", TEXT_TOO_BIG)
        val text = shared?.toString()?.trim()
        if (text.isNullOrEmpty()) return alert("Partilha", "Não recebi texto. Partilha a mensagem ou a chave como texto.")
        route(text, "Partilha")
    }

    /** "Colar e detetar": vê o que está na área de transferência e leva-o para o sítio certo. */
    internal fun pasteAndRoute() {
        val text = (pasteTextOrNull() ?: return).trim()
        if (text.isEmpty()) return alert("Colar", "A área de transferência está vazia. Copia primeiro a mensagem ou a chave na outra app.")
        route(text, "Colar")
    }

    /** Leva um texto recebido (partilhado ou colado) para o ecrã certo: mensagem, chave ou texto por encriptar. */
    private fun route(original: String, title: String) {
        // Texto disfarçado (pela app ou com um código secreto): vê-se primeiro o que está por baixo.
        work("A ler…", { vault.reveal(original)?.armored }) { plain ->
            val text = plain ?: original
            when {
                // A mensagem fica como chegou: o cofre tira o disfarce ao desencriptar.
                "BEGIN PGP MESSAGE" in text || "BEGIN PGP SIGNED MESSAGE" in text -> { dec.setMessage(original); messages.open(write = false) }
                "BEGIN PGP PUBLIC KEY BLOCK" in text -> { show(TAB_CONTACTS); contacts.input.setText(text) }
                "BEGIN PGP PRIVATE KEY BLOCK" in text -> alert(title, "Por segurança, importa chaves privadas a partir de um ficheiro, em ☰ > As minhas chaves.")
                else -> { enc.draft.setText(text); messages.open(write = true) }
            }
        }
    }

    // ------------------------------------------------------------------ ajuda e primeiros passos

    /** Botão "? Ajuda", no canto de cima de cada separador. */
    private val helpButton by lazy {
        Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = "? Ajuda"
            isAllCaps = false
            setTextColor(BRAND_RED_LIGHT)
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity).setTitle("Ajuda: ${screens[current].title}").setMessage(screens[current].help)
                    .setPositiveButton("OK", null)
                    .setNeutralButton("Como funciona") { _, _ -> alert("Como funciona", HOW_IT_WORKS) }
                    .showSecure()
            }
        }
    }

    /** Na primeira vez que a app abre sem chaves, explica por onde começar. */
    private fun welcome(s: Snapshot) {
        if (prefs.getBoolean(PREF_WELCOMED, false)) return
        prefs.edit().putBoolean(PREF_WELCOMED, true).apply()
        if (s.myKeys.isNotEmpty()) return // já usavas a app: não precisas da apresentação
        alert("Bem-vindo ao Reczi cypher", "$HOW_IT_WORKS\n\nEm ☰ > As minhas chaves tens os primeiros passos, por ordem. O bloqueio da app está em ☰ > Definições.\n\nJá tinhas chaves (nesta app ou noutro programa)? Importa a chave ou o backup em ☰ > As minhas chaves > Importar.")
    }

    /** Chaves privadas de que há registo de backup (ficheiro, papel, ou importadas de um backup). */
    internal fun backedUp(): Set<String> =
        vaultPrefs().keys.filter { it.startsWith(VP_BACKED_UP) }.map { it.removePrefix(VP_BACKED_UP) }.toSet()

    internal fun markBackedUp(fingerprint: String) = markBackedUp(listOf(fingerprint))

    internal fun markBackedUp(fingerprints: List<String>) {
        if (fingerprints.isEmpty()) return
        setVaultPrefs(fingerprints.map { VP_BACKED_UP + it to "1" }) { if (loaded && !locked) screens[current].refresh() }
    }

    /**
     * As preferências que dizem com quem e como comunicas ficam no cofre, cifradas (ver
     * [Vault.prefs]); nas preferências do Android só ficam opções sem nada de pessoal.
     */
    internal fun vaultPrefs(): Map<String, String> = runCatching { vault.prefs() }.getOrDefault(emptyMap())

    /** Guarda preferências privadas no cofre, na fila de trabalho (a escrita é cifrada e lenta). */
    internal fun setVaultPrefs(changes: List<Pair<String, String?>>, then: () -> Unit = {}) {
        worker.execute {
            runCatching { vault.setPrefs(changes.toMap()) }
            main.post { if (!isDestroyed) then() }
        }
    }

    /**
     * Até à versão 1.4.2, o formato usado com cada contacto (pelo fingerprint), as chaves com
     * backup e o formato escolhido ficavam nas preferências do Android, em claro. Passam para o
     * cofre e só depois saem das preferências. Corre em segundo plano (por isso commit: tem de ficar gravado).
     */
    @SuppressLint("ApplySharedPref")
    private fun movePrefsToVault() {
        val old = prefs.all.filterKeys {
            it.startsWith(LEGACY_CONTACT_FORMAT) || it.startsWith(LEGACY_CONTACT_CODE) || it == LEGACY_BACKED_UP || it == LEGACY_FORMAT || it == LEGACY_USE_CODE
        }
        if (old.isEmpty()) return
        val moved = HashMap<String, String?>()
        for ((k, v) in old) when {
            k.startsWith(LEGACY_CONTACT_FORMAT) && v is Int -> moved[VP_CONTACT_FORMAT + k.removePrefix(LEGACY_CONTACT_FORMAT)] = v.toString()
            k.startsWith(LEGACY_CONTACT_CODE) && v == true -> moved[VP_CONTACT_CODE + k.removePrefix(LEGACY_CONTACT_CODE)] = "1"
            k == LEGACY_BACKED_UP && v is Set<*> -> v.filterIsInstance<String>().forEach { moved[VP_BACKED_UP + it] = "1" }
            k == LEGACY_FORMAT && v is Int && v != FORMAT_PGP -> moved[VP_FORMAT] = v.toString()
            // LEGACY_USE_CODE só sai das preferências: desde a 1.7 o código vem ligado por omissão,
            // e o que fica lembrado é a escolha com cada contacto.
        }
        vault.setPrefs(moved.filterKeys { Vault.isPrefName(it) })
        prefs.edit().apply { old.keys.forEach { remove(it) } }.commit()
    }

    internal fun show(i: Int) {
        // Sair do visor apaga da memória o ficheiro que lá estava (1.15).
        if (i != TAB_VIEWER) visor.clearSensitive()
        current = i
        content.removeAllViews()
        content.addView(screens[i].view)
        menuButton.alpha = 1f
        helpButton.visibility = View.VISIBLE
        titleView.text = screens[i].title
        screens[i].refresh()
    }

    // ------------------------------------------------------------------ navegação: barra e menu lateral

    private fun topBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(BRAND_BLACK)
        }
        menuButton = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = "☰"
            textSize = 22f
            contentDescription = "Menu"
            setTextColor(Color.WHITE)
            minWidth = dp(56)
            setOnClickListener { openDrawer() }
        }
        titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            text = "Reczi cypher"
        }
        bar.addView(menuButton)
        bar.addView(titleView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(helpButton)
        return bar
    }

    /** Entrada do menu: [sub] = indentada dentro de um grupo; [active] = onde estás agora. */
    private class NavItem(val label: String, val active: () -> Boolean, val go: () -> Unit)

    private fun navGroups(): List<Pair<String, List<NavItem>>> = listOf(
        "Mensagens" to listOf(
            NavItem("✉  Escrever (encriptar)", { current == TAB_MESSAGES && messages.writing }) { messages.open(write = true) },
            NavItem("📥  Ler (desencriptar)", { current == TAB_MESSAGES && !messages.writing }) { messages.open(write = false) },
            NavItem("📋  Colar e detetar", { false }) { pasteAndRoute() },
        ),
        "Assinaturas" to listOf(
            NavItem("✍  Assinar e verificar", { current == TAB_SIGN }) { show(TAB_SIGN) },
        ),
        "Pessoas e chaves" to listOf(
            NavItem("👥  Contactos", { current == TAB_CONTACTS }) { show(TAB_CONTACTS) },
            NavItem("🔑  As minhas chaves", { current == TAB_KEYS }) { show(TAB_KEYS) },
        ),
        "Outros" to listOf(
            NavItem("📝  Notas", { current == TAB_NOTES }) { show(TAB_NOTES) },
            NavItem("⚙  Definições, bloqueio e backup", { current == TAB_SETTINGS }) { show(TAB_SETTINGS) },
            NavItem("❓  Como funciona", { false }) { alert("Como funciona", HOW_IT_WORKS) },
        ),
    )

    private fun buildDrawer(): FrameLayout {
        val overlay = FrameLayout(this).apply { visibility = View.GONE }
        // Fundo escurecido: tocar fora do menu fecha-o.
        overlay.addView(View(this).apply {
            setBackgroundColor(0x99000000.toInt())
            setOnClickListener { closeDrawer() }
        })
        drawerPanel = column(0).apply {
            setBackgroundColor(if (isNight) 0xFF1E1E1E.toInt() else Color.WHITE)
            isClickable = true // não deixa passar toques para o ecrã por baixo
        }
        val width = minOf(dp(300), (resources.displayMetrics.widthPixels * 0.82).toInt())
        overlay.addView(scroll(drawerPanel), FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START))
        return overlay
    }

    private fun refreshDrawer() {
        drawerPanel.removeAllViews()
        drawerPanel.addView(TextView(this).apply {
            text = "Reczi cypher"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setBackgroundColor(BRAND_BLACK)
            setPadding(dp(20), dp(20), dp(20), dp(20))
        })
        val accent = if (isNight) BRAND_RED_LIGHT else BRAND_RED
        for ((group, items) in navGroups()) {
            drawerPanel.addView(TextView(this).apply {
                text = group.uppercase(Locale.ROOT)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(accent)
                setPadding(dp(20), dp(16), dp(20), dp(4))
            })
            for (item in items) {
                val on = item.active()
                drawerPanel.addView(TextView(this).apply {
                    text = item.label
                    textSize = 16f
                    setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
                    if (on) setBackgroundColor(if (isNight) 0x33FFFFFF else 0x14000000)
                    setPadding(dp(28), dp(12), dp(20), dp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        closeDrawer()
                        item.go()
                    }
                })
            }
        }
    }

    private fun openDrawer() {
        if (!loaded || locked) return
        refreshDrawer()
        drawer.visibility = View.VISIBLE
        val panel = drawerPanel.parent as View
        panel.translationX = -dp(300).toFloat()
        panel.animate().translationX(0f).setDuration(180).start()
    }

    private fun closeDrawer() {
        if (drawer.visibility != View.VISIBLE) return
        val panel = drawerPanel.parent as View
        panel.animate().translationX(-panel.width.toFloat()).setDuration(150).withEndAction { drawer.visibility = View.GONE }.start()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            drawer.visibility == View.VISIBLE -> closeDrawer()
            // Com a app aberta noutro ecrã, "voltar" leva primeiro às Mensagens.
            loaded && !locked && current != TAB_MESSAGES -> show(TAB_MESSAGES)
            else -> @Suppress("DEPRECATION") super.onBackPressed()
        }
    }

    /** [retry]: "Tentar de novo" (volta ao PIN se ainda não se sabe se há PIN). */
    private fun showOpenFailed(e: Throwable, retry: () -> Unit) {
        loaded = false
        content.removeAllViews()
        val col = column()
        col.addView(heading("Não é possível abrir o cofre"))
        col.addView(label(
            if (e is VaultKeyLostException) {
                "A chave de proteção que este telemóvel guardava para o cofre desapareceu (por exemplo, depois de " +
                    "uma reposição ou atualização do sistema). As chaves guardadas nesta app já não podem ser lidas."
            } else {
                "O sistema de segurança do telemóvel não respondeu (${e.javaClass.simpleName}). " +
                    "Pode ser temporário: tenta de novo, ou reinicia o telemóvel."
            } + "\n\nSe tens um backup das tuas chaves privadas, também podes começar um cofre novo e importá-lo. " +
                "Nada é apagado: os ficheiros e a chave antiga ficam postos de lado."
        ))
        col.addView(button("Tentar de novo") { retry() })
        col.addView(button("Começar um cofre novo…") {
            typedConfirm("Cofre novo", "Vais começar um cofre vazio. Escreve NOVO para confirmar:", "NOVO") {
                work("A preparar…", { store.resetVault(); vault.clearCache() }) { load(firstTime = true) }
            }
        })
        content.addView(scroll(col))
    }

    // ------------------------------------------------------------------ trabalho em segundo plano

    /**
     * Como [work], para a conversa privada (1.9): se a versão 2 precisar da chave PGP ([ChatKeyNeeded]:
     * começar, abrir o começo do contacto ou a primeira resposta dele), pede a palavra-passe dessa
     * chave e repete com ela, apagando-a no fim. Cancelar não muda nada (a mensagem fica por abrir).
     */
    internal fun <T> workChat(label: String, task: (CharArray?) -> T, done: (T) -> Unit) {
        work(label, { runCatching { task(null) } }) { r ->
            when (val e = r.exceptionOrNull()) {
                null -> done(r.getOrThrow())
                is ChatKeyNeeded -> keyPassphrase(
                    "Conversa privada",
                    if (e.starting) "A conversa nova fica ligada às vossas chaves PGP. Palavra-passe da tua chave:"
                    else "Esta mensagem abre com a tua chave PGP (só no começo da conversa). Palavra-passe:",
                    fpr = e.myFpr,
                ) { chars -> work(label, { try { task(chars) } finally { chars.fill('\u0000') } }, done) }
                else -> showError(e)
            }
        }
    }

    internal fun <T> work(label: String, task: () -> T, done: (T) -> Unit) {
        if (running++ == 0) showProgress(label)
        worker.execute {
            val r = runCatching(task)
            main.post {
                if (--running == 0) {
                    progress?.dismiss()
                    progress = null
                }
                if (isDestroyed) return@post
                r.fold(done) { showError(it) }
            }
        }
    }

    private fun showProgress(label: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(ProgressBar(context))
            addView(TextView(context).apply { text = label; setPadding(dp(16), 0, 0, 0) })
        }
        progress = AlertDialog.Builder(this).setView(row).setCancelable(false).showSecure()
    }

    internal fun showError(e: Throwable) {
        val msg = when (e) {
            is PgpError -> e.message ?: "Erro."
            is StoreLockedException -> "O telemóvel bloqueou a meio da operação. Desbloqueia-o e repete."
            is VaultKeyLostException -> return showOpenFailed(e) { startup(pendingShare) }
            is OutOfMemoryError -> "Não há memória suficiente para esta operação."
            else -> "Erro inesperado (${e.javaClass.simpleName})."
        }
        alert("Erro", msg)
    }

    // ------------------------------------------------------------------ janelas e diálogos

    private fun secureWindow(w: android.view.Window?) = protectWindow(w)

    internal fun alert(title: String, text: String, then: (() -> Unit)? = null) {
        AlertDialog.Builder(this).setTitle(title).setMessage(text)
            .setPositiveButton("OK") { _, _ -> then?.invoke() }
            .setCancelable(then == null)
            .showSecure()
    }

    internal fun confirm(title: String, text: String, yes: String, onYes: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(text)
            .setPositiveButton(yes) { _, _ -> onYes() }
            .setNegativeButton("Cancelar", null)
            .showSecure()
    }

    /** Confirmação que obriga a escrever uma palavra. */
    internal fun typedConfirm(title: String, text: String, word: String, onYes: () -> Unit) {
        val box = column(dp(20))
        box.addView(TextView(this).apply { this.text = text })
        val typed = field(word)
        box.addView(typed)
        val d = AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("Confirmar") { _, _ -> onYes() }
            .setNegativeButton("Cancelar", null).showSecure()
        val ok = d.getButton(AlertDialog.BUTTON_POSITIVE)
        ok.isEnabled = false
        typed.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { ok.isEnabled = s.toString() == word }
        })
    }

    /** Pede a palavra-passe; o CharArray entregue a [onOk] tem de ser apagado por quem o usa. */
    internal fun askPassphrase(
        title: String, hint: String, repeat: Boolean = false, fieldHint: String = "Palavra-passe", numeric: Boolean = false,
        onCancel: () -> Unit = {}, extra: View? = null, onOk: (CharArray) -> Unit,
    ) {
        val box = column(dp(20))
        if (hint.isNotEmpty()) box.addView(TextView(this).apply { text = hint })
        val type = if (numeric) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val p1 = field(fieldHint, type)
        val p2 = field("Repete", type)
        box.addView(p1)
        if (repeat) box.addView(p2)
        box.addView(showToggle(p1, p2))
        extra?.let { box.addView(it) }
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton("OK", null).setNegativeButton("Cancelar") { _, _ -> p1.setText(""); p2.setText(""); onCancel() }
            .setOnCancelListener { onCancel() }
            .showSecure()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (repeat && p1.text.toString() != p2.text.toString()) {
                p2.error = "Não coincidem."
                return@setOnClickListener
            }
            val chars = p1.takeChars()
            p2.setText("")
            dialog.dismiss()
            onOk(chars)
        }
        guard(dialog.getButton(AlertDialog.BUTTON_POSITIVE))
        p1.requestFocus()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    }

    // ------------------------------------------------------------------ palavra-passe com impressão digital

    /**
     * Palavra-passe de uma chave tua. Se estiver guardada (ver [QuickPass]), pede só a impressão digital
     * ou o PIN do telemóvel; senão pede-a escrita, com a opção de a guardar para a próxima vez.
     * [fpr]: a chave a usar. Sem ela, [candidates] são as tuas chaves que servem (as da mensagem, ao
     * desencriptar), ou todas; usa a primeira com a palavra-passe guardada. Com [allowStored] a false
     * pede-a sempre escrita (p. ex. quando a guardada abriu a chave errada). O CharArray entregue a
     * [onOk] tem de ser apagado por quem o usa.
     */
    internal fun keyPassphrase(
        title: String, hint: String, fpr: String? = null, onCancel: () -> Unit = {}, candidates: List<String>? = null,
        allowStored: Boolean = true, onOk: (CharArray) -> Unit,
    ) {
        val keys = fpr?.let { listOf(it) } ?: candidates?.takeIf { it.isNotEmpty() } ?: snap.myKeys.map { it.info.fingerprint }
        val stored = if (allowStored && quick.available()) keys.filter { quick.has(it) } else emptyList()
        val typed = { typedPassphrase(title, hint, keys.singleOrNull(), onCancel, onOk) }
        val target = stored.firstOrNull() ?: return typed()
        val cipher = quick.decrypter(target) ?: run {
            alert("Impressão digital", "A palavra-passe guardada deixou de servir (por exemplo, juntaste uma impressão digital nova ao telemóvel ou mudaste o bloqueio). Escreve-a e, se quiseres, guarda-a de novo.") { typed() }
            return
        }
        authorize(cipher, title, onFail = typed) { ok ->
            val chars = runCatching { quick.open(target, ok) }.getOrNull() ?: return@authorize typed()
            onOk(chars)
        }
    }

    /** Pede a palavra-passe escrita; [rememberFpr]: chave para a qual se oferece "usar a impressão digital". */
    private fun typedPassphrase(title: String, hint: String, rememberFpr: String?, onCancel: () -> Unit, onOk: (CharArray) -> Unit) {
        val remember = CheckBox(this).apply {
            text = "Da próxima vez, usar a impressão digital (ou o PIN do telemóvel)"
            isChecked = false
        }
        val offer = rememberFpr != null && quick.available() && !quick.has(rememberFpr)
        askPassphrase(title, hint, onCancel = onCancel, extra = remember.takeIf { offer }) { chars ->
            if (offer && remember.isChecked) rememberPassphrase(rememberFpr!!, chars) { onOk(chars) } else onOk(chars)
        }
    }

    /**
     * Guarda [chars] para a chave [fpr] depois de confirmar que é a palavra-passe certa e de o Android
     * confirmar o dono. Não apaga [chars]: no fim chama [then], que fica com essa responsabilidade.
     */
    private fun rememberPassphrase(fpr: String, chars: CharArray, then: () -> Unit) {
        work("A verificar…", { runCatching { Pgp.checkPassphrase(vault.myKey(fpr), chars) }.getOrDefault(false) }) { right ->
            if (!right) return@work alert("Impressão digital", "A palavra-passe está errada, por isso não foi guardada.", then)
            val cipher = try { quick.encrypter() } catch (e: Exception) {
                return@work alert("Impressão digital", "Este telemóvel não deixou guardar a palavra-passe (${e.javaClass.simpleName}).", then)
            }
            authorize(cipher, "Guardar a palavra-passe", onFail = then) { ok ->
                val saved = runCatching { quick.save(fpr, ok, chars) }.isSuccess
                screens[current].refresh()
                if (saved) then() else alert("Impressão digital", "Não foi possível guardar a palavra-passe.", then)
            }
        }
    }

    /** Liga a impressão digital a uma chave a partir do separador Chaves. */
    internal fun enableQuick(info: KeyInfo) {
        if (!quick.available()) {
            return alert(
                "Impressão digital",
                "Precisa de Android 11 ou mais recente e de um bloqueio de ecrã definido (impressão digital, PIN, padrão ou palavra-passe)."
            )
        }
        askPassphrase("Usar a impressão digital", "${info.userId}\n\nEscreve uma última vez a palavra-passe desta chave:") { chars ->
            rememberPassphrase(info.fingerprint, chars) {
                chars.fill('\u0000')
                if (quick.has(info.fingerprint)) alert("Impressão digital", "Feito. A partir de agora, onde se pedia a palavra-passe desta chave basta a impressão digital ou o PIN do telemóvel.")
            }
        }
    }

    /** Pede ao Android a impressão digital (ou o PIN do telemóvel) e devolve a cifra autorizada. */
    private fun authorize(cipher: javax.crypto.Cipher, subtitle: String, onFail: () -> Unit, onOk: (javax.crypto.Cipher) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) return onFail()
        BiometricPrompt.Builder(this)
            .setTitle("Reczi cypher")
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(QuickPass.AUTHENTICATORS)
            .build()
            .authenticate(BiometricPrompt.CryptoObject(cipher), CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    if (isDestroyed) return
                    val ok = result?.cryptoObject?.cipher ?: return onFail()
                    onOk(ok)
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    // Cancelado ou bloqueado: escreve-se a palavra-passe como antes.
                    if (!isDestroyed) onFail()
                }
            })
    }

    /** A impressão digital em palavras, cinco por linha. */
    internal fun wordsOf(fingerprint: String) = Pgp.fingerprintWords(fingerprint).chunked(5).joinToString("\n") { it.joinToString(" ") }

    /** Mostra a impressão digital (primeiro, em grande) e pede a confirmação de que coincide. */
    internal fun showFingerprintAndVerify(info: KeyInfo) {
        val box = column(dp(20))
        box.addView(TextView(this).apply {
            text = Pgp.prettyFingerprint(info.fingerprint).replace("  ", "\n")
            typeface = Typeface.MONOSPACE
            textSize = 20f
            setPadding(0, 0, 0, dp(12))
        })
        box.addView(nameView(info.userId))
        box.addView(TextView(this).apply {
            text = "\nA mesma impressão digital em palavras (mais fácil de ler em voz alta):\n\n${wordsOf(info.fingerprint)}\n\n" +
                "Confirma-a com o dono da chave por outro meio (em pessoa, chamada de voz...): as letras e números ou as palavras, " +
                "tanto faz, mas todas. Ele vê as dele em Chaves > Mostrar QR. Só carrega em \"Coincide\" se for exatamente igual."
        })
        // 1.10, ponto 14: o CERT.PT confirma-se por outro caminho; uma chave que diz ser dele sem o ser fica a vermelho.
        val contact = snap.contacts.firstOrNull { it.info.fingerprint == info.fingerprint }
        when {
            info.fingerprint == CertPt.FINGERPRINT -> box.addView(TextView(this).apply {
                text = "\nEsta é a chave do CERT.PT que vem com a app (a impressão digital está fixa no código). " +
                    "Confirma-a por outro caminho: está publicada no diretório Trusted Introducer (no cartão do CERT.PT, " +
                    "\"Ver no Trusted Introducer…\")."
            })
            contact != null && CertPt.impostora(contact.cert) -> box.addView(TextView(this).apply {
                text = "\nATENÇÃO: esta chave diz ser do CERT.PT, mas NÃO é a chave do CERT.PT que vem com a app. " +
                    "Não carregues em \"Coincide\" sem confirmares a impressão digital com o CERT.PT."
                setTextColor(red)
            })
        }
        val d = AlertDialog.Builder(this).setTitle("Verificar destinatário").setView(scroll(box))
            .setPositiveButton("Coincide") { _, _ ->
                change("A guardar…", { vault.setVerified(info.fingerprint, true) })
            }
            .setNegativeButton("Agora não", null)
            .showSecure()
        guard(d.getButton(AlertDialog.BUTTON_POSITIVE))
    }

    // ------------------------------------------------------------------ ficheiros e área de transferência

    internal fun openFile(kind: String) {
        pendingOpen = kind
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_OPEN
        )
    }

    internal fun saveBackup(fingerprint: String) {
        pendingBackupFpr = fingerprint
        startActivityForResult(
            Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/pgp-keys")
                .putExtra(Intent.EXTRA_TITLE, "chave-privada-${fingerprint.takeLast(16)}.asc")
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true), // só armazenamento local (não cloud)
            REQ_SAVE
        )
    }

    /** Segundo passo de encriptar/desencriptar um ficheiro: escolher onde guardar o resultado. */
    private fun pickOutput(input: Uri, kind: String, name: String) {
        pendingIn = input.toString()
        pendingSave = kind
        val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
        startActivityForResult(
            Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE, name),
            REQ_SAVE_FILE
        )
    }

    /** 1.15 (ponto 19): um ficheiro recebido vê-se só aqui, em memória, ou guarda-se fora da app. */
    private fun verOuGuardar(input: Uri, name: String, plain: String) {
        AlertDialog.Builder(this).setTitle(name)
            .setItems(arrayOf("Ver aqui (não guarda nada)", "Guardar fora da app…")) { _, i ->
                if (i == 0) dec.viewFile(input, plain) else pickOutput(input, KIND_FILE_DEC, plain)
            }
            .setNegativeButton("Cancelar", null)
            .showSecure()
    }

    /** Nome do ficheiro escolhido, como o seletor o mostra. */
    internal fun fileName(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "ficheiro"

    internal fun deleteDocument(uri: Uri) {
        runCatching { DocumentsContract.deleteDocument(contentResolver, uri) }
    }

    /** Escreve em [out]; se [task] falhar, apaga o ficheiro incompleto antes de mostrar o erro. */
    internal fun <T> writeTo(out: Uri, task: (java.io.OutputStream) -> T): T = try {
        contentResolver.openOutputStream(out, "wt")!!.use(task)
    } catch (e: Throwable) {
        deleteDocument(out)
        throw e
    }

    @Deprecated("API da framework; não usamos AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        // Voltar de um seletor de ficheiros (ou do ecrã de desbloqueio) não conta como tempo fora da app.
        stoppedAt = 0L
        if (requestCode == REQ_UNLOCK) {
            if (resultCode == RESULT_OK && locked) unlocked()
            return
        }
        if (requestCode == REQ_SAVE_TEXT) {
            val text = pendingText
            pendingText = null
            val out = data?.data?.takeIf { resultCode == RESULT_OK } ?: return
            if (text == null) return work("…", { deleteDocument(out) }) { alert("Guardar", "Não ficou nada guardado. Repete a operação.") }
            work("A guardar…", { writeTo(out) { it.write(text.toByteArray(Charsets.UTF_8)) } }) { alert("Guardar", "Ficheiro guardado.") }
            return
        }
        val kind = pendingOpen
        val backupFpr = pendingBackupFpr
        val input = pendingIn?.let(Uri::parse)
        val saveKind = pendingSave
        pendingOpen = null
        pendingBackupFpr = null
        pendingIn = null
        pendingSave = null
        val uri: Uri = data?.data?.takeIf { resultCode == RESULT_OK } ?: return
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return alert("Erro", "Local de ficheiro não suportado.")
        when (requestCode) {
            REQ_OPEN -> when (kind) {
                KIND_FILE_ENC -> work("…", { fileName(uri) }) { name -> pickOutput(uri, KIND_FILE_ENC, "$name.pgp") }
                KIND_FILE_DEC -> work("A ver o ficheiro…", {
                    contentResolver.openInputStream(uri)!!.use { vault.myKeysForFile(it) } to fileName(uri)
                }) { (forKeys, name) ->
                    dec.fileKeys = forKeys
                    if (forKeys.isEmpty()) return@work alert("Desencriptar", "Este ficheiro não foi encriptado para nenhuma das tuas chaves.")
                    val plain = Regex("\\.(pgp|gpg|asc)$", RegexOption.IGNORE_CASE).replace(name, "")
                    verOuGuardar(uri, name, if (plain != name && plain.isNotEmpty()) plain else "$name.aberto")
                }
                KIND_QR_PUBLIC, KIND_QR_PRIVATE -> work("A ler o código QR…", { readQrImage(uri) }) { text ->
                    if (text == null) return@work alert("QR", "Não encontrei nenhum código QR nesta imagem. Tenta uma fotografia mais nítida e de frente.")
                    // Uma fotografia por código: numa chave grande, pede as seguintes até estarem todas.
                    val asm = qrAssembler ?: Qr.Assembler().also { qrAssembler = it }
                    val (done, message) = feedQr(asm, text)
                    if (done) {
                        qrAssembler = null
                        handleQr(kind, asm.result!!)
                    } else {
                        confirm("QR", message, "Escolher outra fotografia") { openFile(kind) }
                    }
                }
                KIND_BACKUP_ALL -> work("A ler o ficheiro…", { readUri(uri, MAX_BACKUP) }) { bytes -> restoreAll(bytes) }
                KIND_TEST_BACKUP -> work("A ler o ficheiro…", { readUri(uri, MAX_BACKUP) }) { bytes -> testBackup(bytes) }
                KIND_SIGN_FILE -> signing.signFile(uri)
                KIND_VERIFY_DATA -> signing.verifyPickSignature(uri)
                KIND_VERIFY_SIG -> signing.verifyFile(uri)
                else -> work("A ler o ficheiro…", { readUri(uri, if (kind == KIND_PRIVATE) MAX_BACKUP else MAX_FILE) }) { bytes ->
                    when (kind) {
                        KIND_PRIVATE -> keys.importPrivate(bytes)
                        KIND_PUBLIC -> contacts.importPublic(bytes)
                        KIND_MESSAGE -> dec.loadFile(bytes)
                        else -> if (kind != null && kind.startsWith(KIND_UPDATE)) contacts.importUpdate(kind.removePrefix(KIND_UPDATE), bytes)
                    }
                }
            }
            REQ_SAVE -> {
                if (backupFpr == null) {
                    work("…", { deleteDocument(uri) }) {
                        alert("Backup", "A cópia NÃO foi guardada. Repete o backup.")
                    }
                    return
                }
                work("A guardar a cópia…", {
                    val bytes = Pgp.armor(vault.backupRing(backupFpr)).toByteArray()
                    contentResolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
                    // Confirma que ficou bem escrito.
                    if (!readUri(uri).contentEquals(bytes)) throw PgpError("A cópia ficou incompleta. Repete o backup.")
                }) {
                    markBackedUp(backupFpr)
                    alert("Backup", "Cópia da chave privada guardada. Guarda-a num local seguro e offline.")
                }
            }
            REQ_SAVE_ALL -> saveAll(uri)
            REQ_SAVE_FILE -> when {
                input == null -> work("…", { deleteDocument(uri) }) { alert("Ficheiro", "Não ficou nada guardado. Repete a operação.") }
                saveKind == KIND_FILE_ENC -> enc.runFileJob(input, uri)
                else -> dec.decryptFile(input, uri)
            }
        }
    }

    // ------------------------------------------------------------------ backup completo

    /** Backup completo: pede onde guardar; a palavra-passe é pedida a seguir ([saveAll]). */
    internal fun pickBackupAll() {
        if (snap.myKeys.isEmpty()) return alert("Backup completo", "Ainda não tens nenhuma chave para guardar.")
        val day = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        startActivityForResult(
            Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream")
                .putExtra(Intent.EXTRA_TITLE, "reczi-cypher-backup-$day.rczbak")
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true), // só armazenamento local (não cloud)
            REQ_SAVE_ALL
        )
    }

    private fun saveAll(out: Uri) {
        askPassphrase(
            "Palavra-passe do backup",
            "Escolhe uma palavra-passe para este ficheiro (mín. ${Pgp.MIN_PASSPHRASE} caracteres). Vais precisar dela para o restaurar; " +
                "pode ser a mesma da tua chave. Sem ela, o backup não se abre.",
            repeat = true,
            onCancel = { work("…", { deleteDocument(out) }) {} },
        ) { chars ->
            work("A guardar o backup…", {
                try {
                    val bytes = vault.exportBackup(chars)
                    writeTo(out) { it.write(bytes) }
                    // Confirma que ficou bem escrito e (1.7) ensaia o restauro: o que ficou no ficheiro
                    // abre com a palavra-passe e traz as chaves.
                    val written = readUri(out, MAX_BACKUP)
                    if (!written.contentEquals(bytes)) { deleteDocument(out); throw PgpError("O backup ficou incompleto. Repete.") }
                    val seen = try { Vault.inspectBackup(written, chars) } catch (e: PgpError) { null }
                    if (seen == null || seen.keys.isEmpty()) { deleteDocument(out); throw PgpError("O backup não abriu no ensaio de restauro. Repete.") }
                    seen
                } finally {
                    chars.fill('\u0000')
                }
            }) { seen ->
                markBackedUp(snap.myKeys.map { it.info.fingerprint })
                alert(
                    "Backup completo guardado",
                    "Ensaio de restauro: o ficheiro abre com a palavra-passe e tem ${contents(seen)}.\n\n" +
                        "Não leva os PINs da app. Guarda o ficheiro num local seguro e offline, e faz um novo quando acrescentares contactos ou notas. " +
                        "Para o voltares a ensaiar mais tarde: Definições > Testar um backup."
                )
            }
        }
    }

    /** "1 chave (Ana <…>), 2 contactos, 1 código secreto e 0 notas". */
    private fun contents(c: BackupContents): String {
        fun n(k: Int, one: String, many: String) = "$k ${if (k == 1) one else many}"
        val keys = n(c.keys.size, "chave", "chaves") + if (c.keys.isEmpty()) "" else " (${c.keys.joinToString(", ")})"
        return "$keys, ${n(c.contacts, "contacto", "contactos")}, ${n(c.codes, "código secreto", "códigos secretos")} e ${n(c.notes, "nota", "notas")}"
    }

    /**
     * Testar um backup sem o restaurar (1.7): diz se abre com a palavra-passe e o que lá está, sem
     * importar nada. Serve para o backup completo e para a cópia de uma só chave (.asc), que se
     * testa com a palavra-passe da chave.
     */
    internal fun testBackup(bytes: ByteArray) {
        if (Backup.isBackup(bytes)) {
            return askPassphrase("Testar backup", "Palavra-passe que deste a este backup. Não se importa nada: a app só diz o que lá está.") { chars ->
                work("A abrir o backup…", {
                    try { Result.success(Vault.inspectBackup(bytes, chars)) } catch (e: PgpError) { Result.failure(e) } finally { chars.fill('\u0000') }
                }) { r ->
                    r.onSuccess { c ->
                        alert("O backup abre", "Abre com esta palavra-passe e tem ${contents(c)}.\n\nNão foi importado nada.")
                    }.onFailure { e ->
                        alert("O backup NÃO abre", "${e.message}\n\nNão foi importado nada. Se a palavra-passe estiver certa, o ficheiro está " +
                            "estragado: faz um backup novo enquanto tens este telemóvel.")
                    }
                }
            }
        }
        val rings = runCatching { Pgp.parseSecretKeys(bytes) }.getOrNull()
            ?: return alert("Testar backup", "Este ficheiro não é um backup completo do Reczi cypher nem a cópia de uma chave privada. Não foi importado nada.")
        val names = rings.joinToString(", ") { runCatching { Pgp.info(it).userId }.getOrDefault(Pgp.fingerprint(it).takeLast(16)) }
        askPassphrase("Testar backup", "Cópia da chave $names. Escreve a palavra-passe da chave: a app só confirma que a abre, sem importar nada.") { chars ->
            work("A abrir a chave…", { try { rings.all { Pgp.checkPassphrase(it, chars) } } finally { chars.fill('\u0000') } }) { ok ->
                if (ok) alert("A cópia abre", "A palavra-passe abre a chave $names.\n\nNão foi importado nada.")
                else alert("A cópia NÃO abre", "Esta palavra-passe não abre a chave $names. Não foi importado nada.")
            }
        }
    }

    internal fun restoreAll(bytes: ByteArray) {
        // Um ficheiro de uma só chave (.asc) ou um backup de outra app, escolhido em Restaurar: importa-se na mesma.
        if (!Backup.isBackup(bytes)) return keys.importPrivate(bytes)
        askPassphrase("Restaurar backup completo", "Palavra-passe que deste a este backup:") { chars ->
            change("A restaurar…", { try { vault.importBackup(bytes, chars) } finally { chars.fill('\u0000') } }) { r ->
                markBackedUp(snap.myKeys.map { it.info.fingerprint })
                alert(
                    "Backup restaurado",
                    "Acrescentado: ${r.keys} chave(s), ${r.contacts} contacto(s), ${r.codes} código(s) secreto(s) e ${r.notes} nota(s).\n\n" +
                        "O que já existia neste telemóvel ficou como estava."
                )
            }
        }
    }

    // ------------------------------------------------------------------ códigos QR

    /** Mostra uma chave como código QR. */
    internal fun showQr(title: String, key: org.bouncycastle.openpgp.PGPKeyRing, note: String) {
        val side = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels) - dp(96)
        work("A desenhar o QR…", { Qr.ofKey(key).map { QrScanner.render(it.modules, side) } }) { bitmaps ->
            val box = column(dp(20))
            box.setBackgroundColor(Color.WHITE)
            val image = ImageView(this).apply { adjustViewBounds = true }
            val which = TextView(this).apply { setTextColor(Color.BLACK); setTypeface(null, Typeface.BOLD); gravity = Gravity.CENTER }
            var index = 0
            fun draw() {
                image.setImageBitmap(bitmaps[index])
                // Sem suavizar: os quadrados têm de ficar nítidos para a câmara os ler.
                (image.drawable as? android.graphics.drawable.BitmapDrawable)?.setFilterBitmap(false)
                which.text = "Código ${index + 1} de ${bitmaps.size}"
            }
            draw()
            box.addView(image, LinearLayout.LayoutParams(side, side))
            if (bitmaps.size > 1) {
                // Chave grande (RSA): vários códigos, que o outro telemóvel lê um a um.
                box.addView(which)
                box.addView(buttonRow(
                    button("◀ Anterior") { index = (index + bitmaps.size - 1) % bitmaps.size; draw() },
                    primaryButton("Seguinte ▶") { index = (index + 1) % bitmaps.size; draw() },
                ))
                box.addView(TextView(this).apply {
                    text = "Esta chave é grande e vai em ${bitmaps.size} códigos. Quem lê vai vendo quais faltam; a ordem não importa."
                    setTextColor(Color.BLACK)
                })
            }
            box.addView(TextView(this).apply { this.text = note; setTextColor(Color.BLACK); setPadding(0, dp(12), 0, 0) })
            AlertDialog.Builder(this).setTitle(title).setView(scroll(box)).setPositiveButton("Fechar", null).showSecure()
        }
    }

    /** Códigos QR lidos até agora (uma chave grande vem em vários; ver [Qr.Assembler]). */
    private var qrAssembler: Qr.Assembler? = null

    /** Junta um código lido aos anteriores. Devolve se a chave já está completa e o que dizer a quem lê. */
    private fun feedQr(asm: Qr.Assembler, text: String): Pair<Boolean, String> = try {
        if (asm.add(text)) true to ""
        else false to "Lidos ${asm.have} de ${asm.total} códigos. Falta(m): ${asm.missing.joinToString(", ")}. Aponta para o seguinte."
    } catch (e: PgpError) {
        false to (e.message ?: "Este código QR não é do Reczi cypher.")
    }

    /** Lê um QR com a câmara (pedindo a permissão na primeira vez) ou, em alternativa, de uma fotografia. */
    internal fun scanQr(kind: String) {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            pendingScan = kind
            return requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
        }
        val asm = Qr.Assembler()
        qrAssembler = asm
        QrScanner(
            this,
            if (kind == KIND_QR_PRIVATE) "Ler o backup em papel" else "Ler a chave de um contacto",
            accept = { feedQr(asm, it) },
            onPhoto = { openFile(kind) },
            onDone = { qrAssembler = null; handleQr(kind, asm.result!!) },
        ).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_CAMERA) return
        val kind = pendingScan ?: return
        pendingScan = null
        val granted = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        if (kind.startsWith(KIND_QR_CODE)) {
            val c = snap.contacts.firstOrNull { it.info.fingerprint == kind.removePrefix(KIND_QR_CODE) } ?: return
            return if (granted) scanSecretCode(c)
            else alert("Câmara", "Sem acesso à câmara não consigo ler o QR. Escreve as palavras: Código secreto… > Escrever uma frase combinada.")
        }
        if (granted) return scanQr(kind)
        confirm(
            "Câmara", "Sem acesso à câmara não consigo ler o código diretamente. Podes tirar uma fotografia ao código " +
                "com a app da câmara e escolhê-la aqui.", "Escolher fotografia",
        ) { qrAssembler = Qr.Assembler(); openFile(kind) }
    }

    /** Lê um QR de uma imagem escolhida, reduzindo-a primeiro se for muito grande. */
    private fun readQrImage(uri: Uri): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3200) sample *= 2
        val bmp = contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw PgpError("Não consigo abrir esta imagem.")
        return try { QrScanner.decodeBitmap(bmp) } finally { bmp.recycle() }
    }

    private fun handleQr(kind: String?, bytes: ByteArray) {
        if (kind == KIND_QR_PRIVATE) {
            show(TAB_KEYS)
            keys.importPrivate(bytes)
        } else {
            show(TAB_CONTACTS)
            contacts.importPublic(bytes)
        }
    }

    // ------------------------------------------------------------------ NFC (ponto 16, 1.11)

    /** O diálogo "Partilhar por NFC" aberto: a chave só passa por NFC enquanto ele estiver aberto. */
    private var nfcPartilha: AlertDialog? = null
    /** O diálogo "Ler por NFC" aberto: o modo de leitor só fica ligado enquanto ele estiver aberto. */
    private var nfcLeitura: AlertDialog? = null

    internal fun temNfc() = packageManager.hasSystemFeature(PackageManager.FEATURE_NFC)
    internal fun podePartilharPorNfc() = packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)

    /** O NFC deste telemóvel, pronto a usar; se não estiver, diz porquê e devolve null. */
    private fun nfcPronto(titulo: String): NfcAdapter? {
        val nfc = NfcAdapter.getDefaultAdapter(this)
        when {
            nfc == null -> alert(titulo, "Este telemóvel não tem NFC. Usa o QR.")
            !nfc.isEnabled -> confirm(titulo, "O NFC está desligado. Liga-o nas definições do telemóvel e volta a tentar.", "Abrir as definições") {
                runCatching { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
            }
            else -> return nfc
        }
        return null
    }

    /**
     * Mostra a chave pública [cert] por NFC enquanto o diálogo estiver aberto. Só aceita a parte
     * pública ([ChaveNfc.Partilha.de]). Ao fechar o diálogo, ou ao sair da app, a partilha acaba.
     */
    internal fun partilharPorNfc(cert: org.bouncycastle.openpgp.PGPPublicKeyRing, nome: String, fingerprint: String) {
        val titulo = "Partilhar por NFC"
        val nfc = nfcPronto(titulo) ?: return
        val partilha = try {
            ChaveNfc.Partilha.de(cert)
        } catch (e: PgpError) {
            return alert(titulo, e.message ?: "")
        }
        fecharNfc()
        var este: AlertDialog? = null
        val d = AlertDialog.Builder(this).setTitle(titulo)
            .setMessage(
                "Encosta as costas deste telemóvel às do outro. No outro, abre ☰ > Contactos > \"Ler por NFC\".\n\n" +
                    "A tua chave pública só passa enquanto este ecrã estiver aberto. Para receberes a do outro, fecha-o e " +
                    "carrega tu em \"Ler por NFC\": um telemóvel a ler não consegue mostrar a sua.\n\n" +
                    "$nome\n${Pgp.prettyFingerprint(fingerprint)}\n\nEm palavras:\n${wordsOf(fingerprint)}\n\n" +
                    "Depois confirmem os dois que a impressão digital acima é a mesma que aparece no telemóvel do outro."
            )
            .setPositiveButton("Fechar") { _, _ -> fecharNfc() }
            .setOnDismissListener { if (este != null && nfcPartilha === este) fecharNfc() }
            .showSecure()
        este = d
        nfcPartilha = d
        PartilhaNfc.abrir(this, partilha)
        // Com a app à frente, este serviço passa à frente de outro que tenha o mesmo AID.
        runCatching { CardEmulation.getInstance(nfc).setPreferredService(this, ComponentName(this, ServicoNfc::class.java)) }
    }

    /** Lê a chave pública de um contacto por NFC. O modo de leitor só fica ligado com o diálogo aberto. */
    internal fun lerPorNfc() {
        val titulo = "Ler por NFC"
        val nfc = nfcPronto(titulo) ?: return
        fecharNfc()
        var este: AlertDialog? = null
        val d = AlertDialog.Builder(this).setTitle(titulo)
            .setMessage(
                "Encosta as costas deste telemóvel às do outro. No outro, abre ☰ > As minhas chaves > \"Partilhar por NFC\".\n\n" +
                    "Não afastes os telemóveis até aparecer a chave do outro."
            )
            .setNegativeButton("Cancelar") { _, _ -> fecharNfc() }
            .setOnDismissListener { if (este != null && nfcLeitura === este) fecharNfc() }
            .showSecure()
        este = d
        nfcLeitura = d
        // As bandeiras que a documentação do Android recomenda para ler outro telemóvel (HCE).
        nfc.enableReaderMode(this, { tag -> lerEtiqueta(tag) }, NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null)
    }

    /** Corre na linha do NFC, não na do ecrã. */
    private fun lerEtiqueta(tag: Tag) {
        val iso = IsoDep.get(tag)
            ?: return runOnUiThread { fimDaLeituraNfc(null, "Isto não é um telemóvel a partilhar uma chave. No outro, abre \"Partilhar por NFC\".") }
        try {
            iso.connect()
            iso.timeout = 2_000
            chaveLidaPorNfc { iso.transceive(it) }
        } catch (e: Exception) {
            runOnUiThread { fimDaLeituraNfc(null, "A ligação perdeu-se. Encosta os telemóveis outra vez e não os afastes até ao fim.") }
        } finally {
            runCatching { iso.close() }
        }
    }

    /** Lê a chave pela ligação [transceive] e entrega-a ao caminho de importar de sempre (o mesmo do QR). */
    internal fun chaveLidaPorNfc(transceive: (ByteArray) -> ByteArray) {
        val lida = try {
            Result.success(ChaveNfc.ler(transceive))
        } catch (e: PgpError) {
            Result.failure(e)
        }
        runOnUiThread { fimDaLeituraNfc(lida.getOrNull(), lida.exceptionOrNull()?.message) }
    }

    private fun fimDaLeituraNfc(chave: ByteArray?, erro: String?) {
        // Se a leitura foi cancelada entretanto, o que chegou depois não entra.
        if (nfcLeitura == null) return
        fecharNfc()
        if (chave == null) return alert("Ler por NFC", erro ?: "Não consegui ler a chave.")
        show(TAB_CONTACTS)
        contacts.importPublic(chave)
    }

    /** Fecha a partilha e o modo de leitor, já (não espera pelo fecho do diálogo, que chega depois). */
    private fun fecharNfc() {
        nfcPartilha?.let { d ->
            nfcPartilha = null
            PartilhaNfc.fechar(this)
            NfcAdapter.getDefaultAdapter(this)?.let { nfc -> runCatching { CardEmulation.getInstance(nfc).unsetPreferredService(this) } }
            if (d.isShowing) d.dismiss()
        }
        nfcLeitura?.let { d ->
            nfcLeitura = null
            NfcAdapter.getDefaultAdapter(this)?.let { nfc -> runCatching { nfc.disableReaderMode(this) } }
            if (d.isShowing) d.dismiss()
        }
    }

    /** Texto e cor para mostrar o estado da assinatura de uma mensagem, texto assinado ou ficheiro. */
    internal fun signatureText(r: DecryptResult): Pair<String, Int> {
        val (text, color) = signatureLine(r)
        // gpg.fail, "noverify" (1.13): o texto da mensagem pode imitar esta linha.
        val imita = r.signature !is SignatureStatus.Valid || !r.signerVerified
        return if (imita && Pgp.imitaEstado(r.text)) "$text\n$IMITA_ESTADO" to color else text to color
    }

    private fun signatureLine(r: DecryptResult): Pair<String, Int> {
        val who = r.signerName ?: "chave desconhecida"
        return when (val s = r.signature) {
            SignatureStatus.Invalid ->
                "⚠ ASSINATURA INVÁLIDA - o conteúdo foi alterado ou é falso!" to red
            is SignatureStatus.Valid ->
                if (r.signerVerified) "✔ VERIFICADA - assinada por $who." to green
                else "NÃO VERIFICADA - assinada por $who, mas ainda não confirmaste esta chave (${s.fingerprint.takeLast(16)})." to orange
            is SignatureStatus.Rejected ->
                "⚠ ASSINATURA RECUSADA - assinada por $who, mas essa chave foi revogada, expirou ou usa algoritmos fracos. Não confies no remetente." to red
            SignatureStatus.UnknownSigner -> "REMETENTE DESCONHECIDO - assinada por uma chave que não tens." to orange
            SignatureStatus.None -> "SEM ASSINATURA - não é possível confirmar quem a enviou." to orange
        }
    }

    internal fun readUri(uri: Uri, limit: Int = MAX_FILE): ByteArray = contentResolver.openInputStream(uri)!!.use { input ->
        val bytes = input.readUpTo(limit + 1)
        if (bytes.size > limit) throw PgpError("O ficheiro é demasiado grande.")
        bytes
    }

    internal fun copy(text: String, sensitive: Boolean) {
        if (text.length > MAX_SHOWN_TEXT) {
            return alert("Copiar", "O texto é grande de mais para a área de transferência (${text.length} caracteres). Só se mostra e copia até $MAX_SHOWN_TEXT.")
        }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        // Uma etiqueta nova em cada cópia: a limpeza dos 45 s só apaga se ainda for esta cópia.
        val label = if (sensitive) ClipboardClearReceiver.newLabel(this) else "texto"
        val clip = ClipData.newPlainText(label, text)
        if (sensitive) {
            // Pede ao teclado/sistema para não mostrar o conteúdo na pré-visualização (Android 13+).
            val key = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
            clip.description.extras = PersistableBundle().apply { putBoolean(key, true) }
        }
        cm.setPrimaryClip(clip)
        if (sensitive) {
            ClipboardClearReceiver.schedule(this) // funciona mesmo que a app seja fechada
            main.postDelayed({ ClipboardClearReceiver.clear(applicationContext) }, ClipboardClearReceiver.DELAY_MS)
        }
        if (Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, if (sensitive) "Copiado. Limpo após ~45 s." else "Copiado.", Toast.LENGTH_SHORT).show()
        }
    }

    internal fun pasteText(): String = pasteTextOrNull() ?: ""

    /** O texto da área de transferência; null (e um aviso) se passar do limite ([MAX_INPUT_TEXT]). */
    internal fun pasteTextOrNull(): String? {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this) ?: return ""
        if (t.length > MAX_INPUT_TEXT) {
            alert("Colar", TEXT_TOO_BIG)
            return null
        }
        return t.toString()
    }

    internal fun clearClipboard() = ClipboardClearReceiver.clear(applicationContext)

    /** A chave do cofre só funciona com o telemóvel desbloqueado (Android 15 ou mais recente). */
    internal fun vaultUnlockedOnly(): Boolean = runCatching { store.isUnlockedOnly() }.getOrDefault(false)

    internal fun share(text: String) {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Partilhar"))
    }

    /**
     * Abre a app de email com o texto no corpo, em texto simples. Mantém as linhas tal e qual,
     * o que importa nas assinaturas: um email em HTML ou com linhas reformatadas deixa de verificar.
     */
    internal fun email(text: String, subject: String = "", to: List<String> = emptyList()) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
            .apply { if (subject.isNotEmpty()) putExtra(Intent.EXTRA_SUBJECT, subject) }
            // 1.10, ponto 14: o destinatário já escrito (só o do CERT.PT, que está fixo no código).
            .apply { if (to.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, to.toTypedArray()) }
        // Só apps de email (as que tratam "mailto:").
        send.selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        try {
            startActivity(Intent.createChooser(send, "Enviar por email"))
        } catch (e: android.content.ActivityNotFoundException) {
            alert("Email", "Não encontrei nenhuma app de email. Usa Copiar e cola no teu email (em texto simples, não em HTML).")
        }
    }

    /**
     * Pontos 13 e 15 (1.10): abre um endereço no navegador, mas só depois de dizer o que o site fica
     * a saber. A app continua sem Internet: quem faz a ligação é o navegador.
     */
    internal fun openInBrowser(title: String, whatTheSiteLearns: String, url: String) {
        confirm(title, "$whatTheSiteLearns\n\nQuem faz a ligação é o navegador: a app continua sem Internet.\n\n$url", "Abrir") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
            } catch (e: android.content.ActivityNotFoundException) {
                alert(title, "Não encontrei nenhum navegador. O endereço é:\n$url")
            }
        }
    }

    /** Texto à espera de ser guardado no ficheiro que se está a escolher (só em memória). */
    private var pendingText: String? = null

    /** Guarda um texto num ficheiro novo, à escolha (p. ex. uma assinatura .asc ou um certificado de revogação). */
    internal fun saveText(name: String, text: String) {
        pendingText = text
        startActivityForResult(
            Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain")
                .putExtra(Intent.EXTRA_TITLE, name),
            REQ_SAVE_TEXT
        )
    }

    /**
     * Pergunta em que formato partilhar um texto PGP: normal ou disfarçado (ver Disguise no núcleo). Serve para
     * as chaves públicas, por isso sem a conversa: uma chave dava milhares de palavras, e aqui escreve-se no fio
     * da interface.
     */
    internal fun pickFormat(armored: String, then: (String) -> Unit) {
        val formats = FORMATS.filter { it.style != Disguise.Style.Cavaqueira }
        AlertDialog.Builder(this).setTitle("Formato")
            .setItems(formats.map { it.label }.toTypedArray()) { _, i -> then(formatted(armored, formats[i].id, null)) }
            .setNegativeButton("Cancelar", null)
            .showSecure()
    }

    /**
     * [format]: o id do formato ([Format.id]). [codeFpr]: contacto cujo código secreto fecha a camada
     * de fora (só nos formatos disfarçados); [myFpr]: a tua chave que envia (o código é do par).
     */
    /**
     * [answering]: no poema, o desafio do poema a que se responde (resposta em desgarrada); na conversa, o
     * tema da conversa recebida. [contactFpr]: a quem vai, se for só uma pessoa (na conversa, dá o contexto do par).
     */
    internal fun formatted(
        armored: String, format: Int, codeFpr: String?, myFpr: String? = null, answering: String? = null, contactFpr: String? = null,
        decoyArmored: String? = null,
    ): String = formatById(format).style?.let { vault.disguise(armored, it, codeFpr, myFpr, answering, contactFpr, decoyArmored) } ?: armored

    /**
     * Combinar (ou mudar) o código secreto com um contacto. Desde a 1.7 a app pode sortear a frase
     * ([CodeWords], 70 bits) e passá-la ao outro telemóvel por QR; uma frase escrita à mão continua a
     * servir, com um aviso quando parece fácil de adivinhar.
     */
    internal fun askSecretCode(c: Contact) {
        val name = c.info.userId
        val box = column(dp(20))
        box.addView(TextView(this).apply {
            text = "O código secreto fecha os disfarces com uma frase que só tu e $name sabem: sem ela, nem quem tem a app " +
                "vê que por baixo é PGP. Combinem-na em pessoa ou numa chamada, nunca por mensagem.\n\n" +
                "O melhor é a app sortear uma: um de vocês sorteia e mostra o QR, o outro lê-o com a câmara.\n\n" +
                "Se um dia a mudarem, as mensagens antigas com código deixam de abrir."
        })
        lateinit var dialog: AlertDialog
        box.addView(primaryButton("Sortear uma frase (recomendado)") { dialog.dismiss(); showCodePhrase(c, CodeWords.generate(), drawn = true) })
        box.addView(button("Ler o QR do telemóvel de $name") { dialog.dismiss(); scanSecretCode(c) })
        box.addView(button("Escrever uma frase combinada") { dialog.dismiss(); typeSecretCode(c) })
        dialog = AlertDialog.Builder(this).setTitle("Código secreto").setView(scroll(box)).setNegativeButton("Cancelar", null).showSecure()
    }

    /**
     * Mostra uma frase de código secreto para a guardar: a que a app sorteou ([drawn], com a opção
     * de a mostrar em QR) ou a que se leu do QR do outro telemóvel. [phrase] é apagada ao fechar.
     */
    private fun showCodePhrase(c: Contact, phrase: CharArray, drawn: Boolean) {
        val name = c.info.userId
        val box = column(dp(20))
        box.addView(TextView(this).apply {
            text = if (drawn) "Diz estas ${CodeWords.COUNT} palavras a $name, ou mostra-lhe o QR: na app de $name, " +
                "Contactos > Código secreto… > Ler o QR. Guarda-a também aqui."
            else "Frase lida do telemóvel de $name:"
        })
        val words = TextView(this).apply {
            setText(phrase, 0, phrase.size)
            textSize = 22f
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(false)
            setPadding(0, dp(12), 0, dp(12))
        }
        box.addView(words)
        box.addView(TextView(this).apply {
            text = "Depois de a guardarem, aparecem algarismos de confirmação nos dois telemóveis: têm de ser iguais."
        })
        val image = ImageView(this).apply { adjustViewBounds = true; visibility = View.GONE; setBackgroundColor(Color.WHITE) }
        box.addView(image)
        val builder = AlertDialog.Builder(this).setTitle(if (drawn) "Frase sorteada" else "Código secreto").setView(scroll(box))
            .setPositiveButton("Guardar", null).setNegativeButton("Cancelar", null)
            .setOnDismissListener { words.text = ""; image.setImageDrawable(null); phrase.fill('\u0000') }
        if (drawn) builder.setNeutralButton("Mostrar QR", null)
        val dialog = builder.showSecure()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val copy = phrase.copyOf()
            dialog.dismiss()
            saveSecretCode(c, copy)
        }
        if (drawn) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { button ->
            button.isEnabled = false
            val side = minOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels) - dp(96)
            val copy = phrase.copyOf()
            work("A desenhar o QR…", { try { QrScanner.render(Qr.ofCode(copy).modules, side) } finally { copy.fill('\u0000') } }) { bmp ->
                if (!dialog.isShowing) return@work
                image.setImageBitmap(bmp)
                // Sem suavizar: os quadrados têm de ficar nítidos para a câmara os ler.
                (image.drawable as? android.graphics.drawable.BitmapDrawable)?.setFilterBitmap(false)
                image.visibility = View.VISIBLE
            }
        }
    }

    /**
     * Lê o QR com a frase que o outro telemóvel sorteou. Não aceita fotografias: ficava uma imagem
     * da frase na galeria.
     */
    private fun scanSecretCode(c: Contact) {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            pendingScan = KIND_QR_CODE + c.info.fingerprint
            return requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
        }
        val got = java.util.concurrent.atomic.AtomicReference<CharArray?>()
        QrScanner(
            this, "Ler o código secreto",
            accept = { text ->
                Qr.readCode(text)?.let { got.getAndSet(it)?.fill('\u0000'); true to "" }
                    ?: (false to "Este QR não é de um código secreto. No telemóvel de ${c.info.userId}: Contactos > " +
                        "Código secreto… > Sortear uma frase > Mostrar QR.")
            },
            onPhoto = {
                alert("Código secreto", "O código secreto não se lê de fotografias: ficava uma imagem da frase na galeria. " +
                    "Lê o QR com a câmara, ou escreve as palavras (Código secreto… > Escrever uma frase combinada).")
            },
            onDone = { got.getAndSet(null)?.let { showCodePhrase(c, it, drawn = false) } },
        ).show()
    }

    /** A frase escrita à mão (as duas apps têm de a escrever igual), com um aviso quando parece fraca. */
    private fun typeSecretCode(c: Contact) {
        val name = c.info.userId
        askPassphrase(
            "Código secreto",
            "Escreve a frase que combinaste com $name. Têm os dois de escrever exatamente a mesma frase, cada um na sua app " +
                "(mín. ${Disguise.MIN_CODE} caracteres; maiúsculas, minúsculas e acentos contam). Se a frase foi sorteada, " +
                "escreve as palavras como aparecem, com um espaço entre elas.",
            repeat = true,
            fieldHint = "Frase combinada",
        ) { chars ->
            val weak = CodeWords.weakness(chars)
            if (weak.isEmpty() || chars.size < Disguise.MIN_CODE) return@askPassphrase saveSecretCode(c, chars)
            val reasons = if (weak.size == 1) weak[0] else weak.dropLast(1).joinToString(", ") + " e " + weak.last()
            AlertDialog.Builder(this).setTitle("Frase fácil de adivinhar")
                .setMessage(
                    "Esta frase $reasons.\n\nQuem apanhar uma mensagem e tiver a app pode experimentar frases destas, uma atrás " +
                        "da outra, sem limite. Uma frase sorteada pela app não se adivinha."
                )
                .setPositiveButton("Sortear uma") { _, _ -> chars.fill('\u0000'); showCodePhrase(c, CodeWords.generate(), drawn = true) }
                .setNeutralButton("Usar mesmo assim") { _, _ -> saveSecretCode(c, chars) }
                .setNegativeButton("Cancelar") { _, _ -> chars.fill('\u0000') }
                .setOnCancelListener { chars.fill('\u0000') }
                .showSecure()
        }
    }

    /** Guarda o código secreto e mostra os algarismos de confirmação. [chars] é apagado. */
    private fun saveSecretCode(c: Contact, chars: CharArray) {
        change("A guardar…", {
            try { vault.setCode(c.info.fingerprint, chars) } finally { chars.fill('\u0000') }
        }) { check ->
            val names = snap.myKeys.associate { it.info.fingerprint to it.info.userId }
            val digits = check.digits.values.singleOrNull()?.let { "Confirmação: $it" }
                ?: ("Confirmação, conforme a tua chave que ${c.info.userId} tem:\n" +
                    check.digits.entries.joinToString("\n") { (fpr, d) -> "• $d - ${names[fpr] ?: fpr.takeLast(16)}" })
            alert(
                "Código secreto guardado",
                "$digits\n\nNa app de ${c.info.userId} têm de aparecer os mesmos algarismos. " +
                    "Se forem diferentes, um dos dois escreveu a frase de outra maneira. Se lá aparecer " +
                    "${check.oldDigits}, a app de ${c.info.userId} é antiga (até à 1.4.5): atualizem os dois antes de usar o código.\n\n" +
                    "A partir de agora, ao escreveres só para ${c.info.userId} num formato disfarçado, a opção do código vem ligada."
            )
        }
    }

    internal val prefs get() = getSharedPreferences("prefs", Context.MODE_PRIVATE)
    /** Palavras-passe guardadas para desbloquear com a impressão digital. */
    internal val quick by lazy { QuickPass(applicationContext) }

    internal fun validity(info: KeyInfo): Pair<String, Int?> {
        val fmt = DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("pt-PT"))
        // 1.10, ponto 15: a regra está no núcleo e conta com a subchave de encriptação.
        val v = ChavesDeFora.validade(info)
        val date = v.data?.let { fmt.format(it) }
        return when (v.estado) {
            ChavesDeFora.Estado.REVOGADA -> "REVOGADA - não uses esta chave" to red
            ChavesDeFora.Estado.EXPIRADA -> "EXPIRADA em $date" to red
            ChavesDeFora.Estado.NAO_ENCRIPTA ->
                (if (date != null) "Já não serve para encriptar: a subchave de encriptação acabou a $date"
                else "Já não serve para encriptar: a subchave de encriptação foi revogada (ou não existe)") to red
            ChavesDeFora.Estado.A_ACABAR -> "Expira em ${v.dias} dia(s), a $date" to orange
            ChavesDeFora.Estado.VALIDA -> "Válida até $date" to null
            ChavesDeFora.Estado.SEM_PRAZO -> "Sem data de validade" to null
        }
    }

    // ------------------------------------------------------------------ separadores

    internal companion object {
        const val REQ_OPEN = 1
        const val REQ_SAVE = 2
        const val TAB_MESSAGES = 0
        const val TAB_CONTACTS = 1
        const val TAB_NOTES = 2
        const val TAB_KEYS = 3
        const val TAB_SETTINGS = 4
        const val TAB_SIGN = 5
        const val TAB_VIEWER = 6
        /** 1.15: ao fim de quantos segundos sem toques sai do ecrã o que está aberto. */
        const val PREF_ECRA = "ecraSegundos"
        val ECRA_OPCOES = listOf(30 to "30 segundos", 60 to "1 minuto", 300 to "5 minutos", 0 to "Só depois de 5 minutos fora da app")
        const val PREF_WELCOMED = "welcomed"
        const val PREF_STEPS_HIDDEN = "stepsHidden"
        // Preferências privadas, no cofre (cifradas): dizem com quem e como comunicas.
        const val VP_CONTACT_FORMAT = "fmt-"
        /** Código secreto com cada contacto: "0" desligado, "1" ligado; sem nada guardado vem ligado (1.7). */
        const val VP_CONTACT_CODE = "usecode-"
        /** Conversa privada com cada contacto (1.8): "1" ligada; sem nada guardado vem desligada. */
        const val VP_CONTACT_CHAT = "privchat-"
        const val VP_BACKED_UP = "backedup-"
        const val VP_FORMAT = "format"
        // Onde ficavam até à 1.4.2, em claro nas preferências do Android (só para as passar para o cofre).
        const val LEGACY_CONTACT_FORMAT = "fmt-"
        const val LEGACY_CONTACT_CODE = "usecode-"
        const val LEGACY_BACKED_UP = "backedUp"
        const val LEGACY_FORMAT = "format"
        const val LEGACY_USE_CODE = "useCode"
        const val HOW_IT_WORKS =
            "O Reczi cypher encripta mensagens de forma que só o destinatário as consegue ler.\n\n" +
                "Cada pessoa tem uma chave com duas partes. A PÚBLICA é como um cadeado aberto: dás a quem quiseres, e quem a tiver pode " +
                "fechar mensagens para ti. A PRIVADA é a única que as abre: fica no teu telemóvel, protegida pela tua palavra-passe.\n\n" +
                "Para falares com alguém: trocam as chaves públicas, confirmam que são as certas (verificar) e, a partir daí, " +
                "encriptas com a chave dele e ele com a tua. O texto encriptado pode ir por qualquer app de mensagens.\n\n" +
                "DISFARCE: em vez do bloco \"BEGIN PGP MESSAGE\", que se reconhece logo, a mensagem pode sair como um código ao acaso " +
                "(parece um token), como um poema em português, com título, estrofes, rima e métrica, ou (1.12) como uma conversa por " +
                "mensagens sobre a vida: horta, cozinha, séries, animais, casa, passeios, saúde, futebol, política, trabalho, com o tema " +
                "sorteado. Quem recebe não escolhe nada: a app reconhece. Ao responder a um poema, a resposta começa em desgarrada: aceita " +
                "o desafio e rima com o último verso. Desde a 1.14 o poema escolhe cada palavra pela que vem antes, como na poesia " +
                "verdadeira, e um programa que só conhece poesia quase nunca o distingue; fica um pouco mais comprido, lê-se verso a " +
                "verso (não juntes versos na mesma linha) e só abre na 1.14 ou mais recente. Os poemas antigos continuam a abrir. " +
                "Ao responder a uma conversa, a resposta continua o assunto. A conversa é o mais " +
                "comprido (no modo compacto, uma mensagem curta dá mais de mil palavras); a conversa privada fica bem mais curta.\n\n" +
                "CÓDIGO SECRETO: com cada contacto podem combinar uma frase (a app sorteia-a e passa-a por QR). Fecha os disfarces com uma " +
                "segunda camada: sem a frase, nem com a app se vê que por baixo há uma mensagem.\n\n" +
                "CONVERSA PRIVADA: com quem tens código, podes escrever sem PGP, com uma chave nova em cada mensagem (como o Signal). " +
                "Quem um dia copiar um dos telemóveis não lê as mensagens que já passaram, e as mensagens ficam muito mais curtas. " +
                "Cada uma abre uma só vez. Desde a 1.9 o começo fica também ligado às vossas chaves PGP: só o contacto a pode ler e " +
                "escrever, mesmo que alguém saiba o código (pede a palavra-passe da chave só no começo).\n\n" +
                "NO MENU ☰ há ainda: Assinar (provar que foste tu, sem encriptar), Notas (só tuas, encriptadas), o backup completo " +
                "e o bloqueio com PIN (e um PIN de pânico que apaga tudo). Os ficheiros encriptam-se em Escrever e abrem-se em Ler. " +
                "Cada ecrã tem um botão \"? Ajuda\".\n\n" +
                "CERT.PT: a chave pública do CERT.PT (a equipa nacional de resposta a incidentes) vem com a app e entra nos " +
                "contactos com a tua primeira chave, para lhe escreveres em PGP normal. Confirma-a antes de a verificares.\n\n" +
                "NFC (1.11): se os dois telemóveis tiverem NFC, a chave pública passa num toque. Num, \"Partilhar por NFC\" (em " +
                "As minhas chaves); no outro, \"Ler por NFC\" (em Contactos). É um toque para cada sentido. A chave só passa " +
                "enquanto o ecrã de partilha estiver aberto, e o NFC não prova de quem ela é: confirmem a impressão digital, " +
                "como com o QR.\n\n" +
                "ECRÃ TAPADO (1.12): quando a app deixa de estar à frente (outra app por cima, partilhar, escolher um ficheiro), o " +
                "ecrã fica tapado e só mostra o nome; volta quando a app volta à frente. Assim nenhuma outra app consegue ler o que " +
                "lá estava, nem pelos píxeis. As capturas e as gravações de ecrã estão sempre bloqueadas.\n\n" +
                "MENSAGEM ISCO E PIN DE ISCO (1.13): num disfarce fechado com o código secreto, podes escrever também uma mensagem " +
                "isco, que vai no mesmo texto fechada com a chave da app. Quem tem o vosso código lê a verdadeira; quem abrir sem " +
                "ele só lê o isco. O PIN de isco (em Definições, ao lado do PIN de pânico) abre a app sem códigos secretos, conversas " +
                "privadas nem notas: uma mensagem com isco mostra só o isco, e as que só têm código não abrem. O que se mudar nesse " +
                "modo fica só em memória. As chaves e os contactos são os mesmos, por isso o PGP normal abre na mesma. Limites: quem " +
                "tiver a app e olhar com atenção vê que o texto tem mais do que o isco precisa (não o consegue ler); e com a " +
                "impressão digital ligada, a app pode ser aberta com o teu dedo sem passar pelo isco.\n\n" +
                "QUÃO DETETÁVEL (1.13): depois de encriptar num disfarce, a app diz com números medidos quem o apanha: um programa " +
                "que não tem a app, um programa treinado com textos da app, e quem tem a app. Ninguém mediu ainda o olho de uma " +
                "pessoa.\n\n" +
                "VERIFICAR (1.13): a app recusa uma mensagem assinada em que o texto que se vê não é o que a assinatura cobre (os " +
                "truques do gpg.fail, de 2025), e avisa quando o próprio texto fala de assinaturas: o que conta é só a linha da app. " +
                "Os ficheiros recebidos ficam só com o nome, sem pastas.\n\n" +
                "VER FICHEIROS AQUI (1.15): ao abrir em Ler um ficheiro encriptado, podes vê-lo só dentro da app: uma fotografia, um " +
                "texto ou um PDF. Fica em memória, nada se guarda em claro, e apaga-se quando sais. As fotografias e os PDF são abertos " +
                "por um processo à parte, sem acesso às tuas chaves, porque um ficheiro de fora pode trazer um ataque. Não impede " +
                "ninguém de fotografar o ecrã.\n\n" +
                "O QUE ESTÁ ABERTO SAI DO ECRÃ (1.15): ao fim de um tempo sem tocares no ecrã (5 minutos, ou o que escolheres em " +
                "Definições), a mensagem, a nota ou o ficheiro abertos saem do ecrã, mesmo com a app à frente. O que estás a escrever " +
                "não se apaga.\n\n" +
                "MENSAGENS COM PRAZO (1.15): na conversa privada podes marcar até quando a mensagem se mostra (uma hora, seis horas, " +
                "um dia, uma semana). Depois do prazo, a app de quem recebe já não a mostra e apaga a chave dela. Precisa da 1.15 dos " +
                "dois lados e conta pelo relógio do telemóvel de quem recebe. Não apaga o que ele já leu ou copiou. No PGP não há " +
                "prazo: a chave de quem recebe abre sempre a mensagem.\n\n" +
                "BACKUP (1.13): os backups novos usam Argon2id (64 MiB, 3 passagens), mais difícil de atacar com placas gráficas do " +
                "que o scrypt dos antigos, que continuam a abrir.\n\n" +
                "A app não usa a Internet: és tu que copias ou partilhas o que ela produz. Três botões abrem o navegador, só " +
                "depois de confirmares: procurar um email ou uma chave no keys.openpgp.org, e ver a impressão digital do " +
                "CERT.PT no diretório Trusted Introducer."
        const val REQ_SAVE_ALL = 6
        const val KIND_BACKUP_ALL = "backupAll"
        /** Testar um backup sem o restaurar (1.7). */
        const val KIND_TEST_BACKUP = "testBackup"
        const val MAX_BACKUP = 64 shl 20
        const val REQ_SAVE_FILE = 3
        const val REQ_UNLOCK = 4
        const val REQ_CAMERA = 5
        const val STATE_IN = "pendingIn"
        const val STATE_SAVE = "pendingSave"
        const val STATE_SCAN = "pendingScan"
        const val KIND_FILE_ENC = "fileEnc"
        const val KIND_SIGN_FILE = "signFile"
        /** Um ficheiro de assinatura é pequeno; acima disto não é uma assinatura. */
        const val MAX_SIGNATURE = 1 shl 20
        const val KIND_VERIFY_DATA = "verifyData"
        const val KIND_VERIFY_SIG = "verifySig"
        const val REQ_SAVE_TEXT = 40
        const val KIND_FILE_DEC = "fileDec"
        const val KIND_QR_PUBLIC = "qrPublic"
        const val KIND_QR_PRIVATE = "qrPrivate"
        /** Ler o QR de um código secreto: vem seguido da impressão digital do contacto (ver [scanSecretCode]). */
        const val KIND_QR_CODE = "qrCode-"
        const val PREF_LOCK_BIO = "lockBio"
        const val PREF_PIN_FAILS = "pinFails"
        /** Até à 1.4.4: a hora até quando esperar (saltava-se mudando a hora). Só para apagar. */
        const val PREF_PIN_UNTIL = "pinUntil"
        const val PREF_PIN_WAIT = "pinWait"
        const val PREF_PIN_DEADLINE = "pinDeadline"
        const val PREF_PIN_BOOT = "pinBoot"
        const val LOCK_AFTER_MS = 60_000L
        const val MAX_PIN_WAIT_MS = 3600_000L
        const val MAX_FILE = 1 shl 20
        const val STATE_OPEN = "pendingOpen"
        const val STATE_BACKUP = "pendingBackup"
        const val KIND_PRIVATE = "private"
        const val KIND_PUBLIC = "public"
        /** "update-" e a impressão digital do contacto a atualizar (como o KIND_QR_CODE). */
        const val KIND_UPDATE = "update-"
        const val KIND_MESSAGE = "message"
        // Ids guardados nas preferências: nunca mudar os números (o 2 era "palavras", que já não se oferece).
        const val FORMAT_PGP = 0
        const val FORMAT_CODE = 1
        const val FORMAT_WORDS = 2
        const val FORMAT_POEM = 3
        const val FORMAT_CHRONICLE = 4
        const val FORMAT_TRIP = 5
        const val FORMAT_FOOTBALL = 6
        const val FORMAT_LYRICS = 7
        const val FORMAT_LYRICS2 = 8
        const val FORMAT_CHAT = 9
        /** O poema da 1.8 ([app.reczi.pgp.core.Cancioneiro]); o 3 era o poema antigo, que continua a abrir. */
        const val FORMAT_VERSE = 10
        /** A conversa da 1.12 ([app.reczi.pgp.core.Cavaqueira]); o 9 era a conversa da 1.6, que continua a abrir. */
        const val FORMAT_TALK = 11
        const val PREF_COMPACT = "compact"
        /** Desde a 1.6 todos os disfarces saem no formato v4 (com a Moldura), que as versões antigas não leem. */
        private const val ONLY_16 = "Quem recebe precisa do Reczi cypher 1.6 ou mais recente."
        /** O poema da 1.14 (poema v6, escolhido pelo contexto) só abre na 1.14 ou mais recente; o da 1.8 continua a abrir. */
        private const val ONLY_114 = "Quem recebe precisa do Reczi cypher 1.14 ou mais recente."
        /** gpg.fail, "noverify": aviso quando o texto da mensagem fala de assinatura e a mensagem não está verificada. */
        const val IMITA_ESTADO = "⚠ O texto da mensagem fala de assinatura ou de verificação, mas esse texto foi escrito por quem a " +
            "enviou: o que conta é só esta linha."
        /** A conversa da 1.12 usa o selo v6. */
        private const val ONLY_112 = "Quem recebe precisa do Reczi cypher 1.12 ou mais recente."
        /**
         * Os formatos que se escrevem, pela ordem do menu. Desde a 1.7 são só estes três (IDEIAS.md,
         * "Disfarce: um formato só"). Os outros (crónica, conversa, viagem, futebol, rap e rap 2)
         * continuam a abrir, porque [Disguise.reveal] lê todos, mas já não se escrevem. Os tamanhos são
         * médias medidas (TamanhoTest, chaves ECC).
         */
        val FORMATS = listOf(
            Format(FORMAT_PGP, "PGP normal", null, "",
                "Mensagem PGP normal: abre em qualquer programa OpenPGP (GnuPG, etc.), mas vê-se logo que é PGP."),
            Format(FORMAT_CODE, "Disfarçado: código", Disguise.Style.Code, "",
                "Parece um código ao acaso; não se vê que é PGP. É o mais curto, o melhor para mensagens compridas. $ONLY_16"),
            Format(FORMAT_VERSE, "Disfarçado: poema", Disguise.Style.Cancioneiro2, "versos",
                "Parece um poema em português, com título, estrofes, rima e métrica, e as palavras vêm juntas como na poesia " +
                    "verdadeira. Uma mensagem curta dá à volta de 140 versos (perto de 70 com o modo compacto); com chaves RSA, " +
                    "bastante mais. Ao responder a um poema, a resposta começa em desgarrada: aceita o desafio e rima com o último " +
                    "verso. O poema lê-se verso a verso: não juntes versos na mesma linha. $ONLY_114"),
            Format(FORMAT_TALK, "Disfarçado: conversa", Disguise.Style.Cavaqueira, "balões",
                "Parece uma conversa por mensagens entre duas pessoas, sobre a vida: horta, cozinha, séries, animais, casa, passeios, " +
                    "saúde, futebol, política, trabalho. O tema é sorteado. Ao responder a uma conversa, a resposta continua o assunto " +
                    "(e, se ela acabava numa pergunta, começa por lhe responder). É o mais comprido de todos: cada frase leva só um " +
                    "bocadinho da mensagem. Cola o texto todo de uma vez; pode ir em várias mensagens seguidas. $ONLY_112"),
        )

        /**
         * Formatos que deixaram de se escrever (continuam a abrir): os da 1.7 e, na 1.8, o poema antigo.
         * Quem os tinha escolhido passa ao poema da 1.8.
         */
        private val RETIRED = setOf(FORMAT_WORDS, FORMAT_POEM, FORMAT_CHRONICLE, FORMAT_CHAT, FORMAT_TRIP, FORMAT_FOOTBALL, FORMAT_LYRICS, FORMAT_LYRICS2)

        /** O formato com este id; os que deixaram de se escrever passam a poema, e um id desconhecido a PGP normal. */
        fun formatById(id: Int): Format =
            FORMATS.firstOrNull { it.id == (if (id in RETIRED) FORMAT_VERSE else id) } ?: FORMATS[0]

        fun formatPosition(id: Int): Int = FORMATS.indexOf(formatById(id))
        /** Cores da marca Reczi: o preto e o vermelho do ícone. */
        const val BRAND_BLACK = 0xFF121212.toInt()
        const val BRAND_RED = 0xFFE53935.toInt()
        const val BRAND_RED_LIGHT = 0xFFFF6F60.toInt()
        /** MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED (API 29), também enviado em versões anteriores. */
        const val FLAG_PARTIALLY_OBSCURED = 0x2

        /**
         * Limite do texto partilhado ou colado: 1 milhão de caracteres (auditoria, achado 3). Uma
         * mensagem curta tem uns KB, e disfarçada em prosa umas dezenas de milhares de caracteres; só
         * uma mensagem muito comprida disfarçada em prosa chega cá, e o Encriptar avisa quando isso
         * acontece. O próprio Android já corta perto disto (as partilhas passam pelo Binder, com 1 MB).
         */
        const val MAX_INPUT_TEXT = 1 shl 20

        /** O máximo de caracteres que se põe num ecrã: uma mensagem pequena comprimida pode abrir em 4 MB de texto. */
        const val MAX_SHOWN_TEXT = 200_000
        const val TEXT_TOO_BIG = "O texto é grande de mais: passa de um milhão de caracteres, o máximo que a app lê. Se for uma " +
            "mensagem muito comprida disfarçada em texto, pede-a no formato código ou em PGP normal."
    }
}

private fun java.io.InputStream.readUpTo(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (out.size() < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/** Um formato de saída: [style] null é o PGP normal; [unit] é como se conta o tamanho (frases, versos…). */
class Format(val id: Int, val label: String, val style: Disguise.Style?, val unit: String, val hint: String)
