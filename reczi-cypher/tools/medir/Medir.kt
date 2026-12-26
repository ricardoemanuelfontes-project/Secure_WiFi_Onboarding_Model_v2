package app.reczi.pgp.medir

import app.reczi.pgp.core.Disguise
import app.reczi.pgp.core.MemoryStore
import app.reczi.pgp.core.Pgp
import app.reczi.pgp.core.Vault
import java.io.File
import java.util.Random

/**
 * Android contra Linux: o mesmo código faz os mesmos trabalhos num telemóvel e num PC, e diz quanto demoram
 * e quanta memória gastam. O DEBIAN.md diz como o correr nos dois. As chaves e as mensagens são de faz de
 * conta e só existem em memória: não abre o cofre da app nem mexe nas tuas chaves.
 */
object Medir {
    /** No PC: java -jar reczi-medir.jar [pasta para os ficheiros da prova]. */
    @JvmStatic
    fun main(args: Array<String>) = fazer(File(args.firstOrNull() ?: System.getProperty("java.io.tmpdir")), ::println)

    private const val FICHEIRO_MB = 20
    private var maximo = 0L

    /** A memória que o processo ocupa agora, em MB, a contar só a sua parte do que divide com outros (PSS). */
    private fun memoria(): Long {
        fun campo(f: String, c: String) = runCatching {
            File(f).useLines { l -> l.first { it.startsWith(c) }.filter(Char::isDigit).toLong() / 1024 }
        }.getOrNull()
        return (campo("/proc/self/smaps_rollup", "Pss:") ?: campo("/proc/self/status", "VmRSS:") ?: 0).also { maximo = maxOf(maximo, it) }
    }

    fun fazer(pasta: File, dizer: (String) -> Unit) {
        val inicio = System.nanoTime()
        val rt = Runtime.getRuntime()
        dizer("${System.getProperty("os.name")} ${System.getProperty("os.version")}, ${System.getProperty("os.arch")}, ${rt.availableProcessors()} núcleos, até ${rt.maxMemory() shr 20} MB para o Java")
        dizer("")
        dizer("| Trabalho | 1.ª vez (ms) | Depois (ms) | Memória (MB) |")
        dizer("|---|---:|---:|---:|")

        /** Faz [f] uma vez a frio e três a seguir (a mediana), e devolve o último resultado. */
        fun <T> mede(nome: String, vezes: Int = 3, f: () -> T): T {
            fun ms(g: () -> Unit): Long { val t = System.nanoTime(); g(); return (System.nanoTime() - t) / 1_000_000 }
            var r: T? = null
            val primeira = ms { r = f() }
            val depois = List(vezes) { ms { r = f() } }.sorted().getOrNull(vezes / 2)
            dizer("| $nome | $primeira | ${depois ?: "-"} | ${memoria()} |")
            @Suppress("UNCHECKED_CAST") return r as T
        }

        fun pass() = "cavalo bateria agrafo correto".toCharArray()
        fun frase() = "palavras muito secretas combinadas em pessoa".toCharArray()
        val ana = mede("Criar uma chave PGP") { Pgp.generate("Ana", "ana@exemplo.pt", pass()) }
        val rui = Pgp.generate("Rui", "rui@exemplo.pt", pass())
        val a = Vault(MemoryStore())
        val r = Vault(MemoryStore())
        a.addMyKey(ana)
        r.addMyKey(rui)
        a.importContacts(listOf(Pgp.certificateOf(rui)))
        r.importContacts(listOf(Pgp.certificateOf(ana)))
        val fa = Pgp.fingerprint(ana)
        val fr = Pgp.fingerprint(rui)
        a.setVerified(fr, true)
        r.setVerified(fa, true)

        val m = mede("Encriptar e assinar uma mensagem") { a.encrypt("Chego às 8.", listOf(fr), fa, true, pass()) }
        mede("Desencriptar e verificar") { check(r.decrypt(m, pass()).text == "Chego às 8.") }
        mede("Combinar o código secreto (Argon2id)") { a.setCode(fr, frase()) }
        r.setCode(fa, frase())
        val curta = a.encrypt("Chego às 8.", listOf(fr), fa, false, null, toSelf = false, hideRecipients = true)
        for ((nome, estilo) in listOf("poema" to Disguise.Style.Cancioneiro2, "conversa" to Disguise.Style.Cavaqueira)) {
            val t = mede("Disfarçar em $nome") { a.disguise(curta, estilo, fr, fa, contactFpr = fr) }
            mede("Tirar o disfarce ($nome)") { checkNotNull(r.reveal(t)) }
        }
        // Na conversa privada cada mensagem só abre uma vez: abrem-se quatro, uma de cada vez.
        val conversa = mede("Conversa privada: escrever") { a.chatSend(fr, fa, "Olá.", Disguise.Style.Code, passphrase = pass()) }
        val outras = ArrayDeque(List(4) { a.chatSend(fr, fa, "Olá outra vez.", Disguise.Style.Code, passphrase = pass()) })
        checkNotNull(r.chatReceive(conversa, pass()))
        mede("Conversa privada: abrir") { checkNotNull(r.chatReceive(outras.removeFirst(), pass())) }
        val copia = mede("Backup completo (Argon2id, 64 MB)") { a.exportBackup(frase()) }
        mede("Abrir o backup") { Vault(MemoryStore()).importBackup(copia, frase()) }

        val claro = File.createTempFile("medir", ".bin", pasta)
        val pgp = File.createTempFile("medir", ".pgp", pasta)
        val volta = File.createTempFile("medir", ".volta", pasta)
        try {
            val mb = ByteArray(1 shl 20).also { Random(1).nextBytes(it) }
            claro.outputStream().use { o -> repeat(FICHEIRO_MB) { o.write(mb) } }
            mede("Encriptar um ficheiro de $FICHEIRO_MB MB", 1) {
                claro.inputStream().use { i -> pgp.outputStream().use { o -> a.encryptFile(i, o, "prova.bin", listOf(fr), fa, true, pass()) } }
            }
            mede("Desencriptar um ficheiro de $FICHEIRO_MB MB", 1) {
                volta.outputStream().use { o -> r.decryptFile({ pgp.inputStream() }, o, pass()) }
            }
            check(claro.readBytes().contentEquals(volta.readBytes())) { "o ficheiro não voltou igual" }
        } finally {
            listOf(claro, pgp, volta).forEach { it.delete() }
        }
        dizer("")
        dizer("Memória máxima: $maximo MB. Demorou ${(System.nanoTime() - inicio) / 1_000_000_000} s ao todo.")
    }
}
