package app.reczi.pgp.core

import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.pgpainless.PGPainless
import org.pgpainless.algorithm.EncryptionPurpose
import org.pgpainless.key.protection.SecretKeyRingProtector
import org.pgpainless.util.Passphrase
import java.security.MessageDigest
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pontos 13 a 15 (1.10, pedidos de 22-12-2026), sem Internet na app:
 * - 13: ao criar uma chave, avisar se o email já está numa chave tua ou num contacto, e o endereço
 *   da pesquisa no keys.openpgp.org (que só o navegador abre);
 * - 14: a chave do CERT.PT vem com a app, com a impressão digital fixa no código;
 * - 15: a validade conta com a subchave de encriptação, e a atualização só aceita a MESMA chave.
 */
class ChavesDeForaTest {
    private val pass = "cavalo bateria agrafo correto".toCharArray()
    private val dia = 24 * 3600_000L

    private fun protetor() = SecretKeyRingProtector.unlockAnyKeyWith(Passphrase(pass.copyOf()))

    private fun chave(nome: String, email: String, agora: Date = Date()) = Pgp.generate(nome, email, pass, now = agora)

    private fun subchaveDeEncriptacao(k: PGPSecretKeyRing): Long =
        PGPainless.inspectKeyRing(k).getEncryptionSubkeys(EncryptionPurpose.ANY).single().keyID

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    // ------------------------------------------------------------------ ponto 13: o email repetido

    @Test
    fun emailDosUserIds() {
        fun e(uid: String) = ChavesDeFora.emailsDe(uid)
        assertEquals(setOf("ana@exemplo.pt"), e("Ana Silva <Ana@Exemplo.PT>"))
        assertEquals(setOf("ana@exemplo.pt"), e("ana@exemplo.pt"))
        assertEquals(setOf("ana@exemplo.pt"), e("Ana (casa) <ana@exemplo.pt>"))
        assertEquals(setOf("cert@cert.pt"), e("CERT.PT (CNCS) <cert@cert.pt>"))
        assertEquals(emptySet(), e("Ana Silva"))
        assertEquals(emptySet(), e("Ana <>"))
        assertEquals(emptySet(), e("Ana <@exemplo.pt>"))
        assertEquals(emptySet(), e("Ana <ana@>"))
        // Conta tudo o que se lê como um email, e não só o último par de < >. Antes da correção,
        // "<ana silva@…>" não dava nada e, com dois pares, só contava o último.
        assertEquals(setOf("a@exemplo.pt", "b@exemplo.pt"), e("<a@exemplo.pt> Bea <b@exemplo.pt>"))
        assertEquals(setOf("silva@exemplo.pt"), e("Ana <ana silva@exemplo.pt>"))
        assertEquals(setOf("ana@exemplo.pt"), e("Ana ana@exemplo.pt"))
        // A plica pode ser parte do email (O'Neill) ou estar à volta dele: contam as duas leituras.
        // Como é um sinal raro num email, conta também como separador (segunda releitura): pode dar
        // um aviso a mais (neill@…), nunca a menos.
        assertEquals(setOf("o'neill@exemplo.pt", "neill@exemplo.pt"), e("O'Neill <O'Neill@exemplo.pt>"))
        assertEquals(setOf("'ana@exemplo.pt", "ana@exemplo.pt"), e("Ana 'ana@exemplo.pt'"))
    }

    @Test
    fun oEmailEscritoComparaSemMaiusculasNemEspacos() {
        assertEquals("ana@exemplo.pt", ChavesDeFora.normalizarEmail("  ANA@Exemplo.pt \n"))
        // A mesma letra acentuada escrita de duas maneiras (composta e decomposta) conta como igual.
        assertEquals(ChavesDeFora.normalizarEmail("jos\u00e9@exemplo.pt"), ChavesDeFora.normalizarEmail("jose\u0301@exemplo.pt"))
        assertNull(ChavesDeFora.normalizarEmail(""))
        assertNull(ChavesDeFora.normalizarEmail("semarroba"))
        assertNull(ChavesDeFora.normalizarEmail("a@b@exemplo.pt"))
        // Como se lê no ecrã: sem invisíveis, sem largura total, sem o ponto final; e não mais
        // comprido do que um email pode ser.
        assertEquals("ana@exemplo.pt", ChavesDeFora.normalizarEmail("ana@exem\u200bplo.pt"))
        assertEquals("ana@exemplo.pt", ChavesDeFora.normalizarEmail("\uff41\uff4e\uff41\uff20exemplo.pt"))
        assertEquals("ana@exemplo.pt", ChavesDeFora.normalizarEmail("ana@exemplo.pt."))
        assertNull(ChavesDeFora.normalizarEmail("a".repeat(250) + "@exemplo.pt"))
    }

    /** Corre [bloco] numa thread à parte e falha se passar de [ms]; a thread é daemon, para não prender os testes. */
    private fun <T> emMenosDe(ms: Long, bloco: () -> T): T {
        var r: Result<T>? = null
        val t = Thread { r = runCatching(bloco) }.apply { isDaemon = true; start() }
        t.join(ms)
        assertFalse(t.isAlive, "Demorou mais de $ms ms")
        return r!!.getOrThrow()
    }

    /**
     * Um user ID enorme (até 1 MiB, o máximo de um ficheiro na app) lê-se depressa: o cartão de cada
     * contacto procura emails a cada desenho, e uma chave hostil não pode prender a app. Controlo:
     * com o mesmo tamanho e um email lá dentro, encontra-o.
     */
    @Test
    fun umUserIdEnormeLeSeDepressa() {
        val n = 1 shl 20
        val hostis = listOf(
            "a".repeat(n), "@".repeat(n), "a@".repeat(n / 2), "a.".repeat(n / 2) + "@b",
            "a".repeat(n / 2) + "@" + "b".repeat(n / 2), "<".repeat(n), "a@b ".repeat(n / 4),
            // Segunda releitura: invisíveis, que se leem das duas maneiras, e sinais raros.
            "\u3164".repeat(n), "a|".repeat(n / 2) + "@b",
        )
        for (uid in hostis) emMenosDe(2_000) { ChavesDeFora.emailsDe(uid) }
        assertEquals(setOf("cert@cert.pt"), emMenosDe(2_000) { ChavesDeFora.emailsDe("x ".repeat(n / 2) + "cert@cert.pt") })
    }

    /**
     * Marcas combinantes alternadas (U+0301 U+0316 …) tornavam a leitura quadrática, por causa da
     * normalização do Unicode: medido no Java 21, 40 000 pares levavam 2,6 s, e o tempo quadruplica
     * quando o texto duplica. Aqui, meio milhão de marcas (cerca de 1 MiB), a cada desenho do cartão.
     * O U+FF9E com o U+0301 também, porque o U+FF9E passa a marca na NFKC. Controlo: o email do fim
     * encontra-se.
     */
    @Test
    fun umUserIdComMarcasAlternadasLeSeDepressa() {
        val n = 1 shl 20
        val uid = "a" + "\u0301\u0316".repeat(n / 8) + " b" + "\uff9e\u0301".repeat(n / 8) + " cert@cert.pt"
        assertEquals(setOf("cert@cert.pt"), emMenosDe(2_000) { ChavesDeFora.emailsDe(uid) })
    }

    @Test
    fun avisaSeOEmailJaEstaNumaChaveTuaOuNumContacto() {
        val v = Vault(MemoryStore())
        val ana = chave("Ana", "Ana@Exemplo.pt")
        v.addMyKey(ana)
        // O Rui tem dois user IDs, e o email procurado está no segundo.
        val rui = PGPainless.modifyKeyRing(chave("Rui", "rui@exemplo.pt"))
            .addUserId("Rui Trabalho <rui@trabalho.pt>", protetor()).done()
        v.importContacts(listOf(Pgp.certificateOf(rui)))
        val s = v.snapshot()

        val minha = ChavesDeFora.ondeEsta(" ana@EXEMPLO.pt ", s.myKeys, s.contacts)
        assertEquals(listOf(Pgp.fingerprint(ana)), minha.map { it.fingerprint })
        assertTrue(minha.single().minha)
        val contacto = ChavesDeFora.ondeEsta("rui@trabalho.pt", s.myKeys, s.contacts)
        assertEquals(listOf(Pgp.fingerprint(rui)), contacto.map { it.fingerprint })
        assertFalse(contacto.single().minha)
        assertTrue(ChavesDeFora.ondeEsta("novo@exemplo.pt", s.myKeys, s.contacts).isEmpty())
        assertTrue(ChavesDeFora.ondeEsta("", s.myKeys, s.contacts).isEmpty())
    }

    @Test
    fun aPesquisaSoLevaOEmailCodificado() {
        assertEquals("https://keys.openpgp.org/search?q=ana%40exemplo.pt", ChavesDeFora.pesquisa(" Ana@Exemplo.pt "))
        // Caracteres válidos antes do @ (& = # ?) não acrescentam parâmetros nem partes ao endereço.
        assertEquals("https://keys.openpgp.org/search?q=a%26b%3Dc%23d%3Fe%40exemplo.pt", ChavesDeFora.pesquisa("a&b=c#d?e@exemplo.pt"))
        assertFailsWith<PgpError> { ChavesDeFora.pesquisa("") }
        assertFailsWith<PgpError> { ChavesDeFora.pesquisa("não é um email") }
    }

    @Test
    fun oEnderecoDaChaveSoComUmaImpressaoDigitalV4() {
        assertEquals(
            "https://keys.openpgp.org/vks/v1/by-fingerprint/B83EAA3CF80B25C87C65184E3AC9DECEA0F7ACFB",
            ChavesDeFora.porImpressao(CertPt.FINGERPRINT),
        )
        for (mau in listOf("", "B83E", CertPt.FINGERPRINT.lowercase(), "../../search?q=x", CertPt.FINGERPRINT + "00", "A".repeat(64))) {
            assertNull(ChavesDeFora.porImpressao(mau), mau)
        }
    }

    // ------------------------------------------------------------------ ponto 14: o CERT.PT

    @Test
    fun aChaveDoCertPtQueVemComAAppEAFixadaNoCodigo() {
        val c = CertPt.chave()
        assertEquals("B83EAA3CF80B25C87C65184E3AC9DECEA0F7ACFB", Pgp.fingerprint(c))
        val i = Pgp.info(c, Date(1_798_761_600_000L)) // 1-1-2027
        assertFalse(i.revoked)
        assertTrue(i.canEncrypt)
        assertEquals(1_952_713_011_000L, i.expires!!.time) // 17-11-2031, da renovação de 18-11-2026
        assertEquals("CERT.PT (CNCS) <cert@cert.pt>", i.userId)
        assertEquals(setOf(CertPt.EMAIL), ChavesDeFora.emails(c))
        // A cópia é a descarregada a 22-12-2026 (proveniência em CertPt): quem a trocar muda também isto.
        val bytes = assertNotNull(CertPt::class.java.getResourceAsStream(CertPt.RECURSO)).use { it.readBytes() }
        assertEquals("7543ccc8f120ef22b7f5e412cf7ef3afba3f6a1a427fc02a64832e3f28652eb6", sha256(bytes))
    }

    @Test
    fun umaCopiaTrocadaNaoPassaPorSerDoCertPt() {
        // Uma chave qualquer, com o nome e o email do CERT.PT, no lugar da cópia que vem com a app.
        val falsa = Pgp.certificateOf(chave("CERT.PT (CNCS)", CertPt.EMAIL))
        assertFailsWith<PgpError> { CertPt.ler(falsa.encoded) }
        assertFailsWith<PgpError> { CertPt.ler(Pgp.armor(falsa).toByteArray()) }
        assertFailsWith<PgpError> { CertPt.ler(ByteArray(0)) }
        // Se o ficheiro trouxer a falsa e a verdadeira, fica só a verdadeira.
        val ambas = falsa.encoded + CertPt.chave().encoded
        assertEquals(CertPt.FINGERPRINT, Pgp.fingerprint(CertPt.ler(ambas)))
    }

    @Test
    fun oCertPtEntraUmaVezEDepoisSoSeAtualiza() {
        val v = Vault(MemoryStore())
        assertTrue(v.certPt(juntar = true))
        assertEquals(listOf(CertPt.FINGERPRINT), v.snapshot().contacts.map { it.info.fingerprint })
        // A impressão digital confirma-se à parte, por outro caminho, como a de qualquer contacto.
        assertFalse(v.snapshot().contacts.single().verified)
        // Outra vez: não duplica.
        assertFalse(v.certPt(juntar = true))
        assertEquals(1, v.snapshot().contacts.size)
        // Se a pessoa o apagar, não volta sozinho: a app só pede para o juntar na primeira vez.
        v.deleteContact(CertPt.FINGERPRINT)
        assertFalse(v.certPt(juntar = false))
        assertTrue(v.snapshot().contacts.isEmpty())
    }

    @Test
    fun oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta() {
        val loja = MemoryStore()
        val v = Vault(loja)
        // Cofre vazio (p. ex. depois do PIN de pânico): nada entra e nada se escreve.
        assertFalse(v.certPtNestaVersao("18"))
        assertTrue(loja.names().isEmpty())
        // Com a primeira chave tua, entra (por verificar) e fica a marca desta versão.
        v.addMyKey(chave("Ana", "ana@exemplo.pt"))
        assertTrue(v.certPtNestaVersao("18"))
        assertFalse(v.snapshot().contacts.single { it.info.fingerprint == CertPt.FINGERPRINT }.verified)
        assertEquals("18", v.prefs()[Vault.PREF_CERTPT])
        // A mesma versão: nada a fazer.
        assertFalse(v.certPtNestaVersao("18"))
        // Apagado, numa versão nova da app: não volta, e a marca passa à versão nova.
        v.deleteContact(CertPt.FINGERPRINT)
        assertFalse(v.certPtNestaVersao("19"))
        assertTrue(v.snapshot().contacts.none { it.info.fingerprint == CertPt.FINGERPRINT })
        assertEquals("19", v.prefs()[Vault.PREF_CERTPT])
        // Controlo: sem a marca (p. ex. um backup restaurado noutro telemóvel), volta a entrar uma vez.
        v.setPrefs(mapOf(Vault.PREF_CERTPT to null))
        assertTrue(v.certPtNestaVersao("19"))
    }

    @Test
    fun umaChaveQueDizSerDoCertPtSemOSerFicaMarcada() {
        assertFalse(CertPt.impostora(CertPt.chave()))
        assertTrue(CertPt.impostora(Pgp.certificateOf(chave("CERT.PT (CNCS)", "CERT@cert.pt"))))
        assertFalse(CertPt.impostora(Pgp.certificateOf(chave("Ana", "ana@exemplo.pt"))))
    }

    /**
     * Encontrado ao reler o código como um atacante: uma chave falsa escapava ao aviso se escrevesse
     * o email de outra maneira (só contava o último par de < >, ou o user ID inteiro se fosse só um
     * email). No ecrã, quem a vê lê "cert@cert.pt" na mesma.
     */
    @Test
    fun umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira() {
        fun falsa(uid: String) = PGPainless.extractCertificate(PGPainless.generateKeyRing().modernKeyRing(uid))
        fun legivel(uid: String) = uid.map { if (it.code in 32..126) "$it" else "\\u%04x".format(it.code) }.joinToString("")
        val disfarces = listOf(
            "CERT.PT (CNCS) cert@cert.pt", // sem < >
            "CERT.PT <cert@cert.pt> <outro@exemplo.pt>", // outro par no fim
            "CERT.PT: cert@cert.pt.", // pontuação à volta
            "CERT.PT \u00abcert@cert.pt\u00bb", // aspas angulares
            "CERT.PT 'cert@cert.pt'", // plicas
            "CERT.PT cert@cert.pt/", // um sinal colado ao fim
            "CERT.PT\u00a0cert@cert.pt", // espaço sem quebra
            "CERT.PT <cert@ce\u200brt.pt>", // espaço de largura zero no meio
            "CERT.PT <\u2060cert@cert.pt\u200d>", // invisíveis nas pontas
            "CERT.PT \uff43\uff45\uff52\uff54\uff20\uff43\uff45\uff52\uff54\uff0e\uff50\uff54", // letras de largura total
        )
        // Controlo: as mesmas formas com outro email, ou outro email parecido, não são marcadas.
        for (uid in listOf("Ana (casa) ana@exemplo.pt", "Ana <ana@exemplo.pt> <rui@exemplo.pt>", "CERT.PT <xcert@cert.pt>",
            "CERT.PT <a+cert@cert.pt>", "CERT.PT <cert@cert.pt.exemplo.com>")) {
            assertFalse(CertPt.impostora(falsa(uid)), "Marcada sem razão: $uid")
        }
        val escaparam = disfarces.filterNot { CertPt.impostora(falsa(it)) }
        assertTrue(escaparam.isEmpty(), "Escaparam ao aviso ${escaparam.size} de ${disfarces.size}: ${escaparam.map(::legivel)}")
    }

    /**
     * Segunda releitura (23-12-2026), depois da correção acima: ainda escapavam ao aviso os
     * carateres que não se veem e não são de formatação (o CGJ e os seletores de variante, que
     * contam como marcas, e os preenchimentos do hangul, que contam como letras), um invisível no
     * lugar de um espaço (o preenchimento do hangul desenha-se como um espaço em muitas letras, e no
     * espaço de largura zero a linha pode partir), um carater de controlo, um emoji colado (contava
     * como parte do email) e um sinal raro colado antes. No ecrã, quem vê estas chaves lê
     * "cert@cert.pt" na mesma.
     */
    @Test
    fun umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados() {
        fun falsa(uid: String) = PGPainless.extractCertificate(PGPainless.generateKeyRing().modernKeyRing(uid))
        fun legivel(uid: String) = uid.codePoints().toArray().joinToString("") { if (it in 32..126) Character.toString(it) else "\\u{%x}".format(it) }
        fun c(cp: Int) = Character.toString(cp)
        val disfarces = listOf(
            "CERT.PT <ce\u034frt@cert.pt>", // CGJ, uma marca que não se vê
            "CERT.PT <cert@cert.pt\ufe0f>", // seletor de variante
            "CERT.PT <cert@cert.pt${c(0xE0100)}>", // seletor de variante, fora do plano básico
            "CERT.PT <cert@cert.pt\u3164>", // preenchimentos do hangul, que contam como letras
            "CERT.PT <\u3164cert@cert.pt>",
            "CERT.PT <cert@cert.pt\uffa0>",
            "CERT.PT <cert\u115f@cert.pt>",
            "CERT.PT <cert@cert.pt\u180b>", // seletor de variante mongol
            "CERT.PT <cert@cert.pt\u17b4>", // vogal khmer que não se escreve
            "CERT.PT <cert@cert.pt${c(0xE0002)}>", // por atribuir, mas o Unicode manda não os desenhar
            "CERT.PT <cert\u2065@cert.pt>",
            "CERT.PT <cert\u0001@cert.pt>", // um carater de controlo
            "CERT.PT\u3164cert@cert.pt", // um invisível no lugar de um espaço
            "CERT.PT\u200bcert@cert.pt",
            "CERT.PT cert@cert.pt${c(0x1F512)}", // um emoji colado ao fim
            "CERT.PT|cert@cert.pt", // um sinal raro colado antes
            "CERT.PT/cert@cert.pt",
            "CERT.PT=cert@cert.pt",
            "a".repeat(300) + "|cert@cert.pt", // e com um nome comprido antes do sinal
        )
        // Controlos. Já davam aviso antes: um símbolo do plano básico colado ao fim, e um hífen
        // colado ao princípio, como num travessão de lista. Não dão: uma letra colada, um + (como em
        // a+cert@…), um domínio mais comprido e um acento que se vê. Limite: com um ponto antes,
        // lê-se como um email só, tal como maria.ana@… não é ana@….
        for (uid in listOf("CERT.PT cert@cert.pt\u2713", "CERT.PT -cert@cert.pt")) {
            assertTrue(CertPt.impostora(falsa(uid)), "Sem aviso: ${legivel(uid)}")
        }
        for (uid in listOf("CERT.PT <xcert@cert.pt>", "CERT.PT <a+cert@cert.pt>", "CERT.PT <cert@cert.pt.exemplo.com>",
            "CERT.PT <cert@cert.pt\u0301>", "CERT.PT.cert@cert.pt")) {
            assertFalse(CertPt.impostora(falsa(uid)), "Marcada sem razão: ${legivel(uid)}")
        }
        assertEquals(setOf("maria.ana@exemplo.pt"), ChavesDeFora.emailsDe("Maria <maria.ana@exemplo.pt>"))
        val escaparam = disfarces.filterNot { CertPt.impostora(falsa(it)) }
        assertTrue(escaparam.isEmpty(), "Escaparam ao aviso ${escaparam.size} de ${disfarces.size}: ${escaparam.map(::legivel)}")
    }

    /** O mesmo no aviso do email repetido (ponto 13), que usa a mesma leitura dos user IDs. */
    @Test
    fun oEmailRepetidoTambemSeVeSemSinais() {
        fun chaveCom(uid: String) = PGPainless.extractCertificate(PGPainless.generateKeyRing().modernKeyRing(uid))
        val v = Vault(MemoryStore())
        v.addMyKey(chave("Rui", "rui@exemplo.pt"))
        val semSinais = chaveCom("Ana ana@exemplo.pt")
        val entreAspas = chaveCom("Bea «bea@exemplo.pt»")
        v.importContacts(listOf(semSinais, entreAspas))
        val s = v.snapshot()
        val achados = listOf("ana@exemplo.pt", "bea@exemplo.pt").map { e -> ChavesDeFora.ondeEsta(e, s.myKeys, s.contacts).map { it.fingerprint } }
        assertEquals(listOf(listOf(Pgp.fingerprint(semSinais)), listOf(Pgp.fingerprint(entreAspas))), achados)
    }

    // ------------------------------------------------------------------ ponto 15: a validade e a atualização

    private fun ruiComAna(ana: PGPSecretKeyRing): Vault {
        val rui = Vault(MemoryStore())
        rui.addMyKey(chave("Rui", "rui@exemplo.pt"))
        rui.importContacts(listOf(Pgp.certificateOf(ana)))
        return rui
    }

    @Test
    fun aAtualizacaoProlongaMasSoComAMesmaChave() {
        val ana = chave("Ana", "ana@exemplo.pt", Date(System.currentTimeMillis() - 30 * dia))
        val fpr = Pgp.fingerprint(ana)
        val rui = ruiComAna(ana)
        val prolongada = Pgp.extendExpiry(ana, pass, years = 3)
        val r = rui.atualizarContacto(fpr, listOf(Pgp.certificateOf(prolongada)))
        assertTrue(r.depois.expires!!.after(r.antes.expires))
        assertEquals(r.depois.expires, rui.snapshot().contacts.single().info.expires)

        // Outra chave com o mesmo nome e email: recusada, e não entra como contacto novo.
        val outra = Pgp.certificateOf(chave("Ana", "ana@exemplo.pt"))
        val e = assertFailsWith<PgpError> { rui.atualizarContacto(fpr, listOf(outra)) }
        assertTrue("impressão digital" in e.message!!, e.message)
        assertEquals(listOf(fpr), rui.snapshot().contacts.map { it.info.fingerprint })
        // Um ficheiro com as duas: entra só a atualização da Ana, e a outra é ignorada.
        rui.atualizarContacto(fpr, listOf(outra, Pgp.certificateOf(prolongada)))
        assertEquals(listOf(fpr), rui.snapshot().contacts.map { it.info.fingerprint })
    }

    @Test
    fun umaCopiaVelhaNaoDesfazAAtualizacao() {
        val ana = chave("Ana", "ana@exemplo.pt")
        val fpr = Pgp.fingerprint(ana)
        val rui = ruiComAna(ana)
        rui.atualizarContacto(fpr, listOf(Pgp.certificateOf(Pgp.extendExpiry(ana, pass, years = 3))))
        val prolongada = rui.snapshot().contacts.single().info.expires
        // Alguém volta a dar ao Rui a cópia antiga, com a validade mais curta: a data não recua.
        val r = rui.atualizarContacto(fpr, listOf(Pgp.certificateOf(ana)))
        assertEquals(prolongada, r.depois.expires)
        assertEquals(prolongada, rui.snapshot().contacts.single().info.expires)
    }

    @Test
    fun aAtualizacaoTrazARevogacao() {
        val ana = chave("Ana", "ana@exemplo.pt")
        val fpr = Pgp.fingerprint(ana)
        val rui = ruiComAna(ana)
        val r = rui.atualizarContacto(fpr, listOf(Pgp.certificateOf(Pgp.revoke(ana, pass, Pgp.RevokeReason.Compromised))))
        assertFalse(r.antes.revoked)
        assertTrue(r.depois.revoked)
        assertTrue(rui.snapshot().contacts.single().info.revoked)
    }

    @Test
    fun atualizarUmContactoQueNaoExisteNaoOCria() {
        val rui = Vault(MemoryStore())
        val ana = Pgp.certificateOf(chave("Ana", "ana@exemplo.pt"))
        assertFailsWith<PgpError> { rui.atualizarContacto(Pgp.fingerprint(ana), listOf(ana)) }
        assertTrue(rui.snapshot().contacts.isEmpty())
    }

    /**
     * O defeito que isto corrige: a app mostrava "Válida até…" com a data da chave principal, mesmo
     * quando a subchave de encriptação já tinha acabado (e a app já não encriptava para ela), e só
     * avisava pela data da principal.
     */
    @Test
    fun aValidadeContaComASubchaveDeEncriptacao() {
        val ana = chave("Ana", "ana@exemplo.pt")
        // A subchave de encriptação passa a acabar daqui a 10 dias; a principal vale 2 anos.
        val curta = PGPainless.modifyKeyRing(ana)
            .setExpirationDateOfSubkey(Date(System.currentTimeMillis() + 10 * dia), subchaveDeEncriptacao(ana), protetor()).done()
        val cert = Pgp.certificateOf(curta)
        // Vista uns segundos depois de assinada, como na app. No mesmo instante, a assinatura nova
        // ainda não conta, e a PGPainless diz que a subchave não tem ligação válida.
        val agora = Date(System.currentTimeMillis() + 5_000)

        val hoje = Pgp.info(cert, agora)
        assertTrue(hoje.expires!!.time > agora.time + 600 * dia)
        val v = ChavesDeFora.validade(hoje, agora)
        assertEquals(ChavesDeFora.Estado.A_ACABAR, v.estado)
        assertTrue(v.dias in 9L..10L, "${v.dias}")

        val daqui11 = Date(agora.time + 11 * dia)
        val depois = Pgp.info(cert, daqui11)
        assertFalse(depois.canEncrypt)
        assertTrue(depois.expires!!.after(daqui11)) // a principal ainda vale: era aqui que dizia "Válida até"
        val v11 = ChavesDeFora.validade(depois, daqui11)
        assertEquals(ChavesDeFora.Estado.NAO_ENCRIPTA, v11.estado)
        // Diz quando acabou (a data da subchave de encriptação), e não "foi revogada (ou não existe)".
        val acabou = v11.data
        assertTrue(acabou != null && acabou.after(agora) && acabou.before(daqui11), "$acabou")
    }

    @Test
    fun umaSubchaveDeEncriptacaoRevogadaNaoPassaPorValida() {
        val ana = chave("Ana", "ana@exemplo.pt")
        val semEncriptar = PGPainless.modifyKeyRing(ana).revokeSubKey(subchaveDeEncriptacao(ana), protetor()).done()
        val i = Pgp.info(Pgp.certificateOf(semEncriptar))
        assertFalse(i.revoked)
        assertFalse(i.canEncrypt)
        assertEquals(ChavesDeFora.Estado.NAO_ENCRIPTA, ChavesDeFora.validade(i).estado)
    }

    @Test
    fun aValidadePelaOrdemCerta() {
        val agora = Date()
        fun info(expira: Long?, revogada: Boolean = false, encripta: Boolean = true, encriptaAte: Long? = expira) = KeyInfo(
            fingerprint = "A".repeat(40), userId = "x", created = Date(agora.time - 100 * dia),
            expires = expira?.let { Date(agora.time + it) }, revoked = revogada, canEncrypt = encripta, canSign = true,
            encryptUntil = encriptaAte?.let { Date(agora.time + it) },
        )
        fun estado(i: KeyInfo) = ChavesDeFora.validade(i, agora).estado
        assertEquals(ChavesDeFora.Estado.REVOGADA, estado(info(-dia, revogada = true, encripta = false)))
        assertEquals(ChavesDeFora.Estado.REVOGADA, estado(info(400 * dia, revogada = true, encripta = false)))
        assertEquals(ChavesDeFora.Estado.EXPIRADA, estado(info(-dia, encripta = false)))
        assertEquals(ChavesDeFora.Estado.EXPIRADA, estado(info(0, encripta = false))) // acaba agora: já acabou
        assertEquals(ChavesDeFora.Estado.A_ACABAR, estado(info(30 * dia)))
        assertEquals(30L, ChavesDeFora.validade(info(30 * dia), agora).dias)
        assertEquals(ChavesDeFora.Estado.VALIDA, estado(info(31 * dia)))
        assertEquals(ChavesDeFora.Estado.SEM_PRAZO, estado(info(null)))
        assertEquals(ChavesDeFora.Estado.A_ACABAR, estado(info(400 * dia, encriptaAte = 5 * dia)))
        assertEquals(ChavesDeFora.Estado.NAO_ENCRIPTA, estado(info(400 * dia, encripta = false, encriptaAte = -dia)))
        assertEquals(Date(agora.time - dia), ChavesDeFora.validade(info(400 * dia, encripta = false, encriptaAte = -dia), agora).data)
        // Uma leitura feita antes de a subchave acabar (canEncrypt ainda true) não pode dar "-1 dia(s)".
        assertEquals(ChavesDeFora.Estado.NAO_ENCRIPTA, estado(info(400 * dia, encripta = true, encriptaAte = -dia)))
        assertEquals(ChavesDeFora.Estado.NAO_ENCRIPTA, estado(info(null, encripta = false, encriptaAte = null)))
    }
}
