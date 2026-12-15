package app.reczi.pgp.core

import org.bouncycastle.bcpg.AEADAlgorithmTags
import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.CompressionAlgorithmTags
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.openpgp.PGPCompressedDataGenerator
import org.bouncycastle.openpgp.PGPEncryptedDataGenerator
import org.bouncycastle.openpgp.PGPLiteralData
import org.bouncycastle.openpgp.PGPLiteralDataGenerator
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPPublicKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureGenerator
import org.bouncycastle.openpgp.operator.bc.BcPBEKeyEncryptionMethodGenerator
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder
import org.bouncycastle.openpgp.operator.bc.BcPGPDataEncryptorBuilder
import org.bouncycastle.openpgp.operator.bc.BcPublicKeyKeyEncryptionMethodGenerator
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.key.protection.UnlockSecretKey
import org.pgpainless.util.Passphrase
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Date
import kotlin.test.Test
import org.junit.Assume
import org.junit.Before

/**
 * Auditoria: ataques conhecidos ao OpenPGP e às importações, contra o core tal como está.
 * Não falha: escreve um relatório ("VULN", "OK", "INFO") para cada ataque. Os que derem VULN
 * passam depois a testes normais, com a correção.
 */
class AuditoriaTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val alice = Pgp.generate("Alice", "alice@exemplo.pt", pass)
    private val bob = Pgp.generate("Bob", "bob@exemplo.pt", pass)
    private val mallory = Pgp.generate("Bob", "bob@exemplo.pt", pass) // mesmo nome que o Bob
    private val aliceCert = Pgp.certificateOf(alice)
    private val bobCert = Pgp.certificateOf(bob)
    private val malloryCert = Pgp.certificateOf(mallory)
    private val report = StringBuilder()

    private fun line(kind: String, name: String, detail: String) {
        val s = "[%-4s] %-58s %s".format(kind, name, detail)
        report.appendLine(s)
        println(s)
    }

    private fun armor(bin: ByteArray, type: String = "MESSAGE"): String {
        val out = ByteArrayOutputStream()
        ArmoredOutputStream.builder().clearHeaders().build(out).use { it.write(bin) }
        return out.toString(Charsets.US_ASCII.name())
    }

    private fun decrypt(armored: String, certs: List<PGPPublicKeyRing> = listOf(bobCert)): Decrypted =
        Pgp.decrypt(armored, listOf(alice), pass, certs)

    private fun encKey(cert: PGPPublicKeyRing): PGPPublicKey = cert.publicKeys.asSequence().first { it.isEncryptionKey && !it.isMasterKey }

    private fun signingKey(key: PGPSecretKeyRing) = key.secretKeys.asSequence().first { !it.isMasterKey && it.publicKey.algorithm == 22 && !it.publicKey.isEncryptionKey }

    private fun priv(key: PGPSecretKeyRing) =
        UnlockSecretKey.unlockSecretKey(signingKey(key), SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.copyOf())))

    /** Cifra [inner] (pacotes OpenPGP já feitos) para a Alice, com as opções dadas. */
    private fun sealTo(cert: PGPPublicKeyRing, inner: ByteArray, integrity: Boolean = true, aead: Int? = null, password: CharArray? = null): ByteArray {
        val b = BcPGPDataEncryptorBuilder(SymmetricKeyAlgorithmTags.AES_256).setWithIntegrityPacket(integrity)
        if (aead != null) {
            b.setWithAEAD(AEADAlgorithmTags.OCB, aead)
            b.setUseV6AEAD()
        }
        val gen = PGPEncryptedDataGenerator(b)
        if (password != null) gen.addMethod(BcPBEKeyEncryptionMethodGenerator(password)) else gen.addMethod(BcPublicKeyKeyEncryptionMethodGenerator(encKey(cert)))
        val out = ByteArrayOutputStream()
        gen.open(out, ByteArray(1 shl 12)).use { it.write(inner) }
        return out.toByteArray()
    }

    private fun literal(data: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        PGPLiteralDataGenerator().open(out, PGPLiteralData.BINARY, "", data.size.toLong(), Date()).use { it.write(data) }
        return out.toByteArray()
    }

    /** OPS + literal + assinatura, com a assinatura feita sobre [signedData] (pode ser outro texto). */
    private fun signedPackets(signer: PGPSecretKeyRing, shown: ByteArray, signedData: ByteArray = shown, hash: Int = HashAlgorithmTags.SHA512): ByteArray {
        val p = priv(signer)
        val gen = PGPSignatureGenerator(BcPGPContentSignerBuilder(p.publicKeyPacket.algorithm, hash), signingKey(signer).publicKey)
        gen.init(PGPSignature.BINARY_DOCUMENT, p)
        val out = ByteArrayOutputStream()
        gen.generateOnePassVersion(false).encode(out)
        out.write(literal(shown))
        gen.update(signedData)
        gen.generate().encode(out)
        return out.toByteArray()
    }

    private fun attempt(name: String, expectFail: Boolean = true, body: () -> String) {
        val t0 = System.nanoTime()
        try {
            val r = body()
            val ms = (System.nanoTime() - t0) / 1_000_000
            if (expectFail) line("VULN", name, "aceite: $r (${ms} ms)") else line("OK", name, "$r (${ms} ms)")
        } catch (e: OutOfMemoryError) {
            line("VULN", name, "OutOfMemoryError (esgota a memória: a app fecha-se)")
        } catch (e: StackOverflowError) {
            line("VULN", name, "StackOverflowError (a app fecha-se)")
        } catch (e: PgpError) {
            val ms = (System.nanoTime() - t0) / 1_000_000
            line(if (expectFail) "OK" else "VULN", name, "recusado: ${e.message} (${ms} ms)")
        } catch (e: Throwable) {
            val ms = (System.nanoTime() - t0) / 1_000_000
            line("INFO", name, "exceção não tratada ${e.javaClass.simpleName}: ${e.message?.take(90)} (${ms} ms)")
        }
    }

    /** Demora uns 8 minutos: só corre com `gradle test -Pauditoria=1`. */
    @Before
    fun soQuandoPedida() = Assume.assumeTrue("auditoria pedida com -Pauditoria=1", System.getProperty("auditoria") != null)

    @Test
    fun auditoria() {
        val secret = "Encontro amanhã às nove, no sítio do costume.".repeat(3).toByteArray()

        // ---------- Mensagens ----------
        attempt("controlo: mensagem normal assinada pelo Bob", expectFail = false) {
            val d = decrypt(Pgp.encrypt(String(secret), listOf(aliceCert), bob, pass)); "${d.signature}"
        }

        // CVE-2026-85515: fim prematuro tratado como fim normal (salta a integridade).
        run {
            val big = "x".repeat(300_000)
            for ((label, text) in listOf("curta" to String(secret), "grande (300 KB)" to big)) {
                val bin = Pgp.dearmor(Pgp.encrypt(text, listOf(aliceCert), bob, pass))
                val cuts = (1..400).toList() + (1..60).map { bin.size * it / 61 }
                var accepted = 0
                var example = ""
                for (cut in cuts.distinct()) {
                    if (cut <= 0 || cut >= bin.size) continue
                    val r = runCatching { decrypt(armor(bin.copyOf(bin.size - cut))) }
                    if (r.isSuccess) { accepted++; if (example.isEmpty()) example = "corte de $cut bytes devolveu ${r.getOrNull()!!.text.length} caracteres" }
                }
                line(if (accepted > 0) "VULN" else "OK", "mensagem cortada no fim ($label)", if (accepted > 0) "$accepted cortes aceites; ex.: $example" else "todos os ${cuts.distinct().size} cortes recusados")
            }
        }

        attempt("SED sem MDC (base do EFAIL)") { val d = decrypt(armor(sealTo(aliceCert, literal(secret), integrity = false))); d.text.take(20) }

        // AEAD (SEIPDv2): CVE-2026-12817 (etiqueta final saltada) e CVE-2026-3505 (tamanho de bloco).
        run {
            val aligned = ByteArray(4096 * 4) { 'a'.code.toByte() }
            val ok = runCatching { decrypt(armor(sealTo(aliceCert, literal(aligned), aead = 6))) }
            line("INFO", "AEAD/OCB (SEIPDv2) para chave v4: aceite?", if (ok.isSuccess) "sim" else "não: ${ok.exceptionOrNull()?.message}")
            if (ok.isSuccess) {
                val bin = sealTo(aliceCert, literal(aligned), aead = 6)
                attempt("AEAD: etiqueta final alterada, dados alinhados ao bloco") {
                    val t = bin.copyOf(); t[t.size - 1] = (t[t.size - 1].toInt() xor 1).toByte(); decrypt(armor(t)).text.length.toString()
                }
                attempt("AEAD: último bloco cortado (alinhado)") { decrypt(armor(bin.copyOf(bin.size - 16 - 4096))).text.length.toString() }
                val idx = (0 until bin.size - 4).first { bin[it] == 2.toByte() && bin[it + 1] == 9.toByte() && bin[it + 2] == 2.toByte() && bin[it + 3] == 6.toByte() }
                attempt("AEAD: tamanho de bloco gigante (2^62)") { val t = bin.copyOf(); t[idx + 3] = 56; decrypt(armor(t)).text.length.toString() }
            }
        }

        attempt("bomba de compressão (200 MB de zeros)") {
            val out = ByteArrayOutputStream()
            PGPCompressedDataGenerator(CompressionAlgorithmTags.ZLIB).open(out).use { c ->
                PGPLiteralDataGenerator().open(c, PGPLiteralData.BINARY, "", 200L shl 20, Date()).use { l -> val z = ByteArray(1 shl 20); repeat(200) { l.write(z) } }
            }
            "comprimida em ${out.size()} bytes; " + decrypt(armor(sealTo(aliceCert, out.toByteArray()))).text.length
        }

        attempt("compressão aninhada 300 níveis") {
            var inner = literal(secret)
            repeat(300) {
                val out = ByteArrayOutputStream()
                PGPCompressedDataGenerator(CompressionAlgorithmTags.UNCOMPRESSED).open(out).use { it.write(inner) }
                inner = out.toByteArray()
            }
            decrypt(armor(sealTo(aliceCert, inner))).text.take(10)
        }

        // ---------- Assinaturas ----------
        attempt("assinatura do impostor com o mesmo nome do Bob", expectFail = false) {
            val d = decrypt(Pgp.encrypt(String(secret), listOf(aliceCert), mallory, pass), listOf(bobCert))
            if (d.signature is SignatureStatus.Valid) throw IllegalStateException("VULN: dada como válida do Bob") else "${d.signature}"
        }
        attempt("assinatura do Bob transplantada para outro texto", expectFail = false) {
            val d = decrypt(armor(sealTo(aliceCert, signedPackets(bob, "Paga 1000 euros ao Mallory".toByteArray(), secret))))
            if (d.signature is SignatureStatus.Valid) throw IllegalStateException("VULN: dada como válida") else "${d.signature}"
        }
        attempt("assinatura com SHA-1", expectFail = false) {
            val d = decrypt(armor(sealTo(aliceCert, signedPackets(bob, secret, hash = HashAlgorithmTags.SHA1))))
            if (d.signature is SignatureStatus.Valid) throw IllegalStateException("VULN: SHA-1 aceite como válida") else "${d.signature}"
        }
        attempt("dois blocos de texto (literal extra depois da assinatura)") {
            val d = decrypt(armor(sealTo(aliceCert, signedPackets(bob, secret) + literal("texto escondido".toByteArray()))))
            "${d.signature}; texto=${d.text.takeLast(30)}"
        }
        attempt("assinado mas NÃO encriptado, dado a desencriptar") {
            val bin = signedPackets(bob, secret); decrypt(armor(bin)).text.take(10)
        }

        // Texto assinado em claro (cleartext): injeções à volta do bloco assinado.
        run {
            val signed = Pgp.sign("Texto verdadeiro", bob, pass)
            fun check(name: String, msg: String) = attempt(name, expectFail = false) {
                val d = Pgp.verify(msg, listOf(bobCert))
                if (d.signature is SignatureStatus.Valid && d.text.contains("FALSO")) throw IllegalStateException("VULN: válido e mostra texto injetado: ${d.text}")
                "${d.signature}: \"${d.text.replace("\n", "⏎").take(60)}\""
            }
            check("cleartext: controlo", signed)
            check("cleartext: texto FALSO acrescentado depois", signed + "\nTexto FALSO depois da assinatura\n")
            check("cleartext: cabeçalho Hash com texto FALSO", signed.replaceFirst("Hash: ", "Hash: SHA256\nFALSO: ").replace("FALSO: SHA", "FALSO SHA"))
            check("cleartext: linha FALSO entre cabeçalho e texto", signed.replaceFirst(Regex("(Hash: [A-Z0-9]+)\n"), "$1\nTexto FALSO\n"))
            check("cleartext: segundo bloco com texto FALSO", signed + "\n-----BEGIN PGP SIGNED MESSAGE-----\nHash: SHA512\n\nTexto FALSO\n" + signed.substringAfter("Texto verdadeiro\n"))
        }

        // ---------- Chaves ----------
        // CVE-2026-59649: atributo de utilizador com tamanho enorme.
        attempt("chave com atributo de utilizador de 2 GB declarados") {
            val ua = byteArrayOf(0xFF.toByte(), 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xF0.toByte(), 1, 1, 2, 3, 4, 5, 6, 7, 8)
            val pkt = byteArrayOf(0xD1.toByte(), ua.size.toByte()) + ua
            "${Pgp.parseCertificates(bobCert.encoded + pkt).size} chave(s)"
        }
        attempt("chave com 20 000 certificações repetidas", expectFail = false) {
            var primary = bobCert.publicKey
            val sig = primary.signatures.asSequence().first()
            repeat(20_000) { primary = PGPPublicKey.addCertification(primary, sig) }
            val ring = PGPPublicKeyRing.insertPublicKey(bobCert, primary)
            val t0 = System.currentTimeMillis()
            Pgp.cleanCertificate(Pgp.parseCertificates(ring.encoded).first(), requireUsable = true)
            "limpa em ${System.currentTimeMillis() - t0} ms"
        }
        attempt("contacto com RSA de 1024 bits (fraca)") {
            val weak = org.pgpainless.PGPainless.buildKeyRing()
                .setPrimaryKey(org.pgpainless.key.generation.KeySpec.getBuilder(
                    org.pgpainless.key.generation.type.KeyType.RSA(org.pgpainless.key.generation.type.rsa.RsaLength._1024),
                    org.pgpainless.algorithm.KeyFlag.CERTIFY_OTHER, org.pgpainless.algorithm.KeyFlag.SIGN_DATA, org.pgpainless.algorithm.KeyFlag.ENCRYPT_COMMS))
                .addUserId("Fraca <fraca@exemplo.pt>").build()
            val cert = Pgp.cleanCertificate(Pgp.certificateOf(weak), requireUsable = true)
            Pgp.encrypt("ola", listOf(cert), null, null).length.toString() + " caracteres cifrados para RSA-1024"
        }
        // KO (Key Overwriting, 2022): mexer na parte pública guardada ao lado da parte privada.
        attempt("KO: chave privada com a parte pública da subchave de assinatura trocada") {
            val mine = signingKey(alice).publicKey.publicKeyPacket.key.encoded
            val theirs = signingKey(mallory).publicKey.publicKeyPacket.key.encoded
            val bytes = alice.encoded
            val at = (0..bytes.size - mine.size).first { i -> mine.indices.all { bytes[i + it] == mine[it] } }
            val t = bytes.copyOf(); theirs.copyInto(t, at)
            val ring = Pgp.parseSecretKeys(t).first()
            Pgp.sign("teste", ring, pass).take(40)
        }

        // ---------- Backups cifrados com palavra-passe (gpg --symmetric, OpenKeychain) ----------
        // CVE-2026-59648: Argon2 com memória escolhida pelo atacante.
        attempt("backup com Argon2 a pedir 2 TB de memória") {
            val salt = ByteArray(16) { 7 }
            val skesk = byteArrayOf(4, 9, 4) + salt + byteArrayOf(1, 1, 31)
            val seipd = byteArrayOf(1) + ByteArray(60) { 3 }
            val data = byteArrayOf(0xC3.toByte(), skesk.size.toByte()) + skesk + byteArrayOf(0xD2.toByte(), seipd.size.toByte()) + seipd
            val kind = Pgp.importKind(data)
            "tipo=$kind; " + Pgp.openPasswordBackup(data, "qualquer coisa".toCharArray()).size
        }
        attempt("backup AEAD com tamanho de bloco gigante") {
            val bin = sealTo(aliceCert, literal(secret), aead = 6, password = "palavra passe longa".toCharArray())
            val idx = (0 until bin.size - 4).first { bin[it] == 2.toByte() && bin[it + 1] == 9.toByte() && bin[it + 2] == 2.toByte() && bin[it + 3] == 6.toByte() }
            val t = bin.copyOf(); t[idx + 3] = 56
            Pgp.openPasswordBackup(t, "palavra passe longa".toCharArray()).size.toString()
        }

        println("\n==== RESUMO ====\n$report")
        java.io.File(System.getProperty("java.io.tmpdir"), "reczi-auditoria.txt").writeText(report.toString())
    }

    @Test
    fun segundaRonda() {
        fun timed(name: String, limitMs: Long, body: () -> String) {
            val t0 = System.nanoTime()
            try {
                val r = body()
                val ms = (System.nanoTime() - t0) / 1_000_000
                line(if (ms > limitMs) "VULN" else "OK", name, "$r (${ms} ms)")
            } catch (e: Throwable) {
                val ms = (System.nanoTime() - t0) / 1_000_000
                line(if (ms > limitMs || e is Error) "VULN" else "OK", name, "${e.javaClass.simpleName}: ${e.message?.take(80)} (${ms} ms)")
            }
        }
        // ---------- Entradas hostis (texto partilhado ou colado: sem limite de tamanho) ----------
        val begin = "-----BEGIN PGP PUBLIC KEY BLOCK-----\n"
        for (k in listOf(1000, 4000, 16000)) timed("extractPublicKeys: $k BEGIN sem END (${k * begin.length / 1024} KB)", 2000) {
            Pgp.extractPublicKeys(begin.repeat(k)).length.toString()
        }
        val vault = Vault(MemoryStore())
        val words = Disguise.WORDS
        val rnd = java.util.Random(1)
        for (kb in listOf(100, 1000, 4000)) timed("Vault.reveal com $kb KB de palavras", 3000) {
            val sb = StringBuilder(); while (sb.length < kb * 1024) sb.append(words[rnd.nextInt(256)]).append(' ')
            "disfarce? ${vault.reveal(sb.toString()) != null}"
        }
        for (kb in listOf(1000, 4000)) timed("Vault.reveal com $kb KB de base64url", 3000) {
            val sb = StringBuilder(); val a = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"; while (sb.length < kb * 1024) sb.append(a[rnd.nextInt(64)])
            "disfarce? ${vault.reveal(sb.toString()) != null}"
        }
        timed("parseCertificates: 4 MB de lixo armorado", 3000) {
            runCatching { Pgp.parseCertificates(("-----BEGIN PGP PUBLIC KEY BLOCK-----\n\n" + "QUFB".repeat(1 shl 20) + "\n-----END PGP PUBLIC KEY BLOCK-----").toByteArray()) }.exceptionOrNull()?.javaClass?.simpleName ?: "aceite"
        }
        timed("Qr.Assembler: 40 partes de um conjunto forjado (chave fixa é pública)", 2000) {
            val a = Qr.Assembler(); val id = byteArrayOf(1, 2, 3, 4); var done = false
            for (i in 0 until 40) done = a.add(Disguise.hide(byteArrayOf(1) + id + byteArrayOf(i.toByte(), 40) + ByteArray(1100) { 0x55 }))
            "completo=$done, ${a.result?.size} bytes → depois vai à validação de chaves"
        }

        // ---------- Atributo de utilizador gigante: e depois de passar pela limpeza e pelo cofre? ----------
        timed("atributo de 2 GB declarados: limpar e importar no cofre", 3000) {
            val ua = byteArrayOf(0xFF.toByte(), 0x7F, 0xFF.toByte(), 0xFF.toByte(), 0xF0.toByte(), 1, 1, 2, 3, 4, 5, 6, 7, 8)
            val certs = Pgp.parseCertificates(bobCert.encoded + byteArrayOf(0xD1.toByte(), ua.size.toByte()) + ua)
            val c = Pgp.cleanCertificate(certs.first(), requireUsable = true)
            val r = vault.importContacts(listOf(c))
            "importado: ${r.added.size}; atributos: ${c.publicKey.userAttributes.asSequence().count()}"
        }
        timed("atributo com 20 MB reais (memória proporcional ao ficheiro?)", 5000) {
            val body = ByteArray(20 shl 20)
            val len = body.size + 1
            val sub = byteArrayOf(0xFF.toByte(), (len ushr 24).toByte(), (len ushr 16).toByte(), (len ushr 8).toByte(), len.toByte(), 1) + body
            val pl = sub.size
            val pkt = byteArrayOf(0xD1.toByte(), 0xFF.toByte(), (pl ushr 24).toByte(), (pl ushr 16).toByte(), (pl ushr 8).toByte(), pl.toByte()) + sub
            val c = Pgp.cleanCertificate(Pgp.parseCertificates(bobCert.encoded + pkt).first(), requireUsable = true)
            "aceite, ${c.encoded.size / 1024} KB guardados no cofre se importada"
        }

        // ---------- RSA de 1024 bits feita com o BouncyCastle (a PGPainless recusa criá-la) ----------
        timed("contacto RSA-1024: limpar e encriptar para ele", 20000) {
            val kpg = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }
            val now = Date()
            val sign = org.bouncycastle.openpgp.operator.jcajce.JcaPGPKeyPair(org.bouncycastle.bcpg.PublicKeyAlgorithmTags.RSA_GENERAL, kpg.generateKeyPair(), now)
            val enc = org.bouncycastle.openpgp.operator.jcajce.JcaPGPKeyPair(org.bouncycastle.bcpg.PublicKeyAlgorithmTags.RSA_GENERAL, kpg.generateKeyPair(), now)
            val digest = org.bouncycastle.openpgp.operator.jcajce.JcaPGPDigestCalculatorProviderBuilder().build().get(HashAlgorithmTags.SHA1)
            val hs = org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator().apply { setKeyFlags(false, 3) }
            val es = org.bouncycastle.openpgp.PGPSignatureSubpacketGenerator().apply { setKeyFlags(false, 12) }
            val gen = org.bouncycastle.openpgp.PGPKeyRingGenerator(PGPSignature.POSITIVE_CERTIFICATION, sign, "Fraca <fraca@exemplo.pt>", digest,
                hs.generate(), null, org.bouncycastle.openpgp.operator.jcajce.JcaPGPContentSignerBuilder(1, HashAlgorithmTags.SHA256), null)
            gen.addSubKey(enc, es.generate(), null)
            val cert = gen.generatePublicKeyRing()
            val clean = runCatching { Pgp.cleanCertificate(cert, requireUsable = true) }
            if (clean.isFailure) "recusada ao importar: ${clean.exceptionOrNull()?.message?.take(70)}"
            else runCatching { Pgp.encrypt("ola", listOf(clean.getOrThrow()), null, null) }.fold({ "VULN: aceite e encriptado para RSA-1024" }, { "importada mas recusada ao encriptar: ${it.message?.take(60)}" })
        }

        // ---------- Backup AEAD com palavra-passe ----------
        timed("backup AEAD (SKESKv6+SEIPDv2) normal abre?", 5000) {
            val bin = sealTo(aliceCert, literal("ola".toByteArray()), aead = 6, password = "palavra passe longa".toCharArray())
            val hex = bin.take(80).joinToString("") { "%02x".format(it) }
            val r = runCatching { String(Pgp.openPasswordBackup(bin, "palavra passe longa".toCharArray())) }
            "abre=${r.isSuccess} ${r.exceptionOrNull()?.message?.take(50) ?: ""}; início=$hex"
        }
        println("\n==== RESUMO 2 ====\n$report")
        java.io.File(System.getProperty("java.io.tmpdir"), "reczi-auditoria2.txt").writeText(report.toString())
    }

    @Test
    fun terceiraRonda() {
        val pw = "palavra passe longa".toCharArray()
        val bin = sealTo(aliceCert, literal("ola".toByteArray()), aead = 6, password = pw)
        // SKESK (c3, tamanho 1 byte) e depois o SEIPDv2: cabeçalho d2 + tamanho, corpo 02 cifra aead bloco
        var at = 2 + (bin[1].toInt() and 0xff)
        check(bin[at] == 0xD2.toByte())
        val l0 = bin[at + 1].toInt() and 0xff
        val hdr = if (l0 < 192) 2 else if (l0 < 224) 2 else if (l0 == 255) 6 else 3
        val body = at + hdr
        line("INFO", "SEIPDv2 do backup", "corpo começa: " + bin.copyOfRange(body, body + 4).joinToString(" ") { "%02x".format(it) })
        for (c in listOf(16, 20, 26, 30, 40, 56)) {
            val t = bin.copyOf(); t[body + 3] = c.toByte()
            val t0 = System.nanoTime()
            val r = try { "abre: " + String(Pgp.openPasswordBackup(t, pw)) } catch (e: OutOfMemoryError) { "OutOfMemoryError" } catch (e: Throwable) { e.javaClass.simpleName + ": " + e.message?.take(60) }
            val ms = (System.nanoTime() - t0) / 1_000_000
            line(if (r.startsWith("OutOfMemory") || ms > 3000) "VULN" else "OK", "backup AEAD com bloco 2^${c + 6}", "$r ($ms ms)")
        }
        val now = Runtime.getRuntime()
        line("INFO", "memória da JVM de teste", "máx ${now.maxMemory() shr 20} MB")
        java.io.File(System.getProperty("java.io.tmpdir"), "reczi-auditoria3.txt").writeText(report.toString())
    }

    @Test
    fun quartaRonda() {
        val pw = "palavra passe longa".toCharArray()
        val plain = ("Chave 1: AAAA\n".repeat(20) + "Chave 2: BBBB\n".repeat(20)).toByteArray()
        val bin = sealTo(aliceCert, literal(plain), aead = 6, password = pw) // blocos de 64 bytes (octeto 0)
        val ver = org.bouncycastle.util.Strings::class.java.`package`?.implementationVersion ?: "?"
        line("INFO", "BouncyCastle em uso", ver)
        fun open(t: ByteArray) = try { val o = Pgp.openPasswordBackup(t, pw); if (o.contentEquals(plain)) "ABRE IGUAL" else "ABRE DIFERENTE (${o.size} de ${plain.size} bytes)" } catch (e: Throwable) { "recusado (${e.javaClass.simpleName})" }
        line("INFO", "controlo: backup AEAD intacto", open(bin))
        var bad = 0; var ex = ""
        for (cut in 1..200) { val r = open(bin.copyOf(bin.size - cut)); if (r.startsWith("ABRE")) { bad++; if (ex.isEmpty()) ex = "corte $cut: $r" } }
        line(if (bad > 0) "VULN" else "OK", "backup AEAD cortado (200 cortes)", if (bad > 0) "$bad aceites; ex.: $ex" else "todos recusados")
        bad = 0; ex = ""
        val start = 2 + (bin[1].toInt() and 0xff) + 2 + 36
        for (pos in start until bin.size) { val t = bin.copyOf(); t[pos] = (t[pos].toInt() xor 0x01).toByte(); val r = open(t); if (r.startsWith("ABRE")) { bad++; if (ex.isEmpty()) ex = "byte ${pos - start} do corpo: $r" } }
        line(if (bad > 0) "VULN" else "OK", "backup AEAD com 1 bit trocado (cada byte do corpo)", if (bad > 0) "$bad aceites; ex.: $ex" else "todos recusados")
        val t = bin.copyOf(); t[start - 33] = 1
        line(if (open(t).startsWith("ABRE")) "VULN" else "OK", "backup AEAD com tamanho de bloco alterado", open(t))
        java.io.File(System.getProperty("java.io.tmpdir"), "reczi-auditoria4.txt").writeText(report.toString())
    }

    @Test
    fun quintaRonda() {
        val pw = "palavra passe longa".toCharArray()
        val plain = "conteudo secreto do backup".toByteArray()
        val v2 = sealTo(aliceCert, literal(plain), aead = 6, password = pw)
        val v1 = sealTo(aliceCert, literal(plain), password = pw)
        for ((nome, bin) in listOf("SEIPDv2 (AEAD)" to v2, "SEIPDv1 (CFB+MDC)" to v1)) {
            val tipo = Pgp.importKind(bin)
            val r = runCatching { Pgp.openPasswordBackup(bin, pw) }
            val o = r.getOrNull()
            val what = when {
                o == null -> "recusado: ${r.exceptionOrNull()?.message}"
                o.contentEquals(plain) -> "decifrado corretamente"
                o.contentEquals(bin) -> "DEVOLVE O PRÓPRIO FICHEIRO CIFRADO, sem decifrar"
                else -> "devolve ${o.size} bytes desconhecidos"
            }
            line(if (o != null && !o.contentEquals(plain)) "VULN" else "INFO", "backup $nome: tipo=$tipo", what)
            val wrong = runCatching { Pgp.openPasswordBackup(bin, "outra palavra passe".toCharArray()) }
            line(if (wrong.isSuccess) "VULN" else "OK", "backup $nome com a palavra-passe ERRADA", if (wrong.isSuccess) "abre (${wrong.getOrNull()!!.size} bytes)" else "recusado")
        }
        val junk = "isto não é um backup, é só texto".toByteArray()
        val j = runCatching { Pgp.openPasswordBackup(junk, pw) }
        line(if (j.isSuccess) "VULN" else "OK", "openPasswordBackup com texto qualquer", if (j.isSuccess) "abre: devolve ${String(j.getOrNull()!!)}" else "recusado")
        java.io.File(System.getProperty("java.io.tmpdir"), "reczi-auditoria5.txt").writeText(report.toString())
    }
}
