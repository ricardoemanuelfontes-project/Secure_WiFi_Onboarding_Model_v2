package app.reczi.pgp.core

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Modo disfarçado: esconde que o texto é OpenPGP.
 *
 * Uma mensagem ou chave PGP normal é reconhecível à primeira vista ("-----BEGIN PGP MESSAGE-----")
 * e, mesmo sem esse cabeçalho, os pacotes binários têm uma estrutura conhecida (e mostram os ids
 * das chaves dos destinatários). Aqui, os bytes PGP são misturados com ChaCha20 (AES-256-CTR até à
 * 1.5) e um valor aleatório novo de cada vez, e o resultado é escrito em Base64 URL-safe numa só linha, sem
 * cabeçalhos. O texto final parece uma sequência aleatória, como um token ou um código.
 *
 * IMPORTANTE: isto é camuflagem, NÃO é uma camada extra de segurança. A chave do disfarce é fixa e
 * está dentro da app: quem tiver a app (ou ler este código) consegue tirar o disfarce e ver que é
 * PGP. A confidencialidade continua a vir só do OpenPGP, por baixo. O disfarce também não esconde
 * que é texto encriptado; só que é PGP.
 *
 * Há várias formas de escrever o resultado, todas com os mesmos bytes por baixo (a escolha só
 * muda a aparência): "código" (Base64 URL-safe, curto), "palavras" (uma palavra por byte; já não
 * se oferece, mas continua a abrir), "poema" (ver [Poem]) e os textos corridos de [Books]
 * (crónica, diário de viagem, relato de futebol, letra de rap, letra 2 e, desde a 1.6, conversa).
 *
 * CÓDIGO SECRETO (opcional, por contacto): em vez da chave fixa, a camada de fora usa uma chave
 * derivada de uma frase combinada entre duas pessoas ([deriveSecret]; desde a 1.4.6 com as
 * impressões digitais das duas no sal). Nesse caso é mesmo uma
 * segunda camada de segurança: sem a frase, nem com a app se consegue ver que por baixo está PGP.
 * Desde a versão 1.4 esta camada usa ChaCha20 em vez de AES: o PGP por baixo já usa AES, e assim
 * as duas camadas são algoritmos diferentes com chaves independentes (uma "cascata"); se um dia
 * um deles falhar, o outro continua a proteger. As mensagens antigas (AES) continuam a abrir.
 *
 * QUINAS (1.5): com código secreto, a mensagem PGP passa primeiro pela cifra própria da app
 * ([Quinas]), que leva a sua etiqueta de 8 bytes, e só depois pelo ChaCha20 e pelo HMAC. É a
 * primeira camada, por dentro: o HMAC e o ChaCha20 recusam qualquer falsificação antes de a Quinas
 * lhe tocar, e se ela tiver uma falha o ChaCha20 e o PGP continuam lá. As mensagens da 1.4 (só
 * ChaCha20) continuam a abrir.
 *
 * MOLDURA (1.6): antes de tudo, os bytes do PGP que são sempre iguais saem ([Moldura]) e o nonce
 * passa de 16 para 12 bytes. Uma mensagem normal fica 38 bytes mais curta, uma compacta 22. Ao abrir,
 * a [Moldura] repõe a mensagem PGP byte a byte.
 *
 * Formato dos bytes: nonce || cifra(nonce, pgp) || etiqueta(4), em que a cifra é AES-256-CTR
 * (chave fixa até à 1.5, ou código secreto antigo), ChaCha20 (código secreto, 1.4 a 1.4.6), ChaCha20
 * por cima de Quinas (código secreto, 1.5; a Quinas acrescenta 8 bytes) ou, desde a 1.6, ChaCha20
 * (chave fixa) e ChaCha20 por cima de Quinas (código secreto), sobre a [Moldura] e com nonce de 12
 * bytes (até à 1.5: 16). A chave da etiqueta é diferente em cada versão, e é por ela que se sabe
 * qual abre a mensagem.
 * A etiqueta (HMAC-SHA256 truncado) serve para reconhecer de forma fiável um texto disfarçado,
 * saber que chave e que cifra o abrem, e detetar erros de cópia; a integridade real vem do OpenPGP.
 *
 * SELO V5 (1.8), o do poema novo ([Cancioneiro]): nonce(12) || etiqueta(4) || corpo, em que o corpo é
 * ChaCha20(tamanho em 2 bytes || mensagem || enchimento ao acaso) e tem um tamanho de [bucket] (128,
 * 144, 160... 256, 288...: oito por cada duplicação, no máximo +12,5%). Por dentro vai o mesmo que na
 * v4 ([Moldura] e, com código, a [Quinas]). A etiqueta vem antes do corpo porque o poema acaba com
 * bytes a mais (o último verso completa a estrofe): quem abre decifra o tamanho, sabe onde o corpo
 * acaba, confirma a etiqueta sobre esse corpo e ignora o resto. O tamanho arredondado também esconde o
 * tamanho exato da mensagem. As chaves têm nomes próprios ("v5"), diferentes das da v4.
 *
 * SELO DA CONVERSA PRIVADA (1.8, [ConversaPrivada]): o mesmo que o v5, só com código secreto e com chaves
 * próprias ("conversa v1"); por dentro vai a mensagem da conversa (já cifrada com a chave dessa
 * mensagem, com a Quinas), sem [Moldura], e o corpo começa em 64 bytes (64, 72, 80... 128, 144...).
 *
 * SELO V6 (1.12), o da conversa ([Cavaqueira]): nonce(12) || etiqueta(4) || ChaCha20(tamanho em 2 bytes ||
 * mensagem), sem enchimento (cada byte custa umas dez palavras). Por dentro vai o mesmo que na v5 ([Moldura]
 * e, com código, a [Quinas]); na conversa privada, a mensagem dela. Os bytes vão nos bits das frases (o
 * HMAC de cada frase, com uma chave própria): quem lê procura onde a mensagem começa, decifra o tamanho e
 * confirma a etiqueta. As chaves têm nomes próprios ("v6").
 */
object Disguise {
    private const val NONCE = 16
    /** O nonce desde a 1.6: 12 bytes chegam (só se repetiria ao fim de muitos biliões de mensagens). */
    private const val NONCE_V4 = 12
    private const val TAG = 4

    /**
     * [quinas]: chave da Quinas, a 1.ª camada por dentro do ChaCha20 (desde a 1.5), ou null.
     * [frame]: o PGP vai pela [Moldura] e o nonce tem [NONCE_V4] bytes (desde a 1.6).
     */
    private class Keys(
        val enc: ByteArray, val mac: ByteArray, val chacha: Boolean = false, val quinas: ByteArray? = null, val frame: Boolean = false,
    ) {
        val nonce get() = if (frame) NONCE_V4 else NONCE
    }

    /** Chave fixa da app (camuflagem), desde a 1.6: ChaCha20 sobre a [Moldura]. */
    private val fixed = Keys(derive("enc v4 chacha20"), derive("mac v4 moldura"), chacha = true, frame = true)

    /** A chave fixa até à 1.5 (AES-CTR), só para ler mensagens dessas versões. */
    private val fixedV1 = Keys(derive("enc"), derive("mac"))
    private val random = SecureRandom()

    /**
     * Chaves das camadas a partir de um código secreto já derivado ([deriveSecret]), desde a 1.5:
     * Quinas ([Quinas]) por dentro e ChaCha20 por fora. As três chaves (Quinas, ChaCha20 e
     * etiqueta) são independentes, tiradas do código com nomes diferentes.
     */
    private fun keysOf(secret: ByteArray) = Keys(
        hmac(secret, "enc v4 chacha20".toByteArray()), hmac(secret, "mac v4 quinas moldura".toByteArray()),
        chacha = true, quinas = hmac(secret, "enc v4 quinas".toByteArray()), frame = true,
    )

    /** As da 1.5 (Quinas e ChaCha20, sem [Moldura], nonce de 16), só para ler mensagens dessa versão. */
    private fun v3KeysOf(secret: ByteArray) = Keys(
        hmac(secret, "enc v3 chacha20".toByteArray()), hmac(secret, "mac v3 quinas".toByteArray()),
        chacha = true, quinas = hmac(secret, "enc v3 quinas".toByteArray()),
    )

    /** As da 1.4 até à 1.4.6 (só ChaCha20), só para ler mensagens dessas versões. */
    private fun v2KeysOf(secret: ByteArray) =
        Keys(hmac(secret, "enc v2 chacha20".toByteArray()), hmac(secret, "mac v2".toByteArray()), chacha = true)

    /** Chave fixa da app para o selo v5 do [Cancioneiro] (1.8). */
    private val fixedV5 = Keys(derive("enc v5 chacha20"), derive("mac v5 cancioneiro"), chacha = true, frame = true)

    /** As chaves do selo v5 a partir de um código secreto: Quinas por dentro e ChaCha20 por fora, como na v4. */
    private fun v5KeysOf(secret: ByteArray) = Keys(
        hmac(secret, "enc v5 chacha20".toByteArray()), hmac(secret, "mac v5 quinas cancioneiro".toByteArray()),
        chacha = true, quinas = hmac(secret, "enc v5 quinas".toByteArray()), frame = true,
    )

    /** Chave fixa da app para o selo v6 da conversa ([Cavaqueira], 1.12), e a das frases. */
    private val fixedV6 = Keys(derive("enc v6 chacha20"), derive("mac v6 cavaqueira"), chacha = true, frame = true)
    private val fraseV6 = derive("frase v6 cavaqueira")

    /** As chaves do selo v6 a partir de um código secreto: Quinas por dentro e ChaCha20 por fora, como na v5. */
    private fun v6KeysOf(secret: ByteArray) = Keys(
        hmac(secret, "enc v6 chacha20".toByteArray()), hmac(secret, "mac v6 quinas cavaqueira".toByteArray()),
        chacha = true, quinas = hmac(secret, "enc v6 quinas".toByteArray()), frame = true,
    )

    private fun fraseV6Of(secret: ByteArray) = hmac(secret, "frase v6 cavaqueira".toByteArray())

    /** A conversa privada escrita em conversa (1.12): chaves próprias, sem Quinas por fora (já vai por dentro). */
    private fun chatV6KeysOf(secret: ByteArray) = Keys(
        hmac(secret, "enc conversa v1 cavaqueira chacha20".toByteArray()), hmac(secret, "mac conversa v1 cavaqueira".toByteArray()),
        chacha = true, frame = true,
    )

    private fun chatFraseOf(secret: ByteArray) = hmac(secret, "frase conversa v1 cavaqueira".toByteArray())

    /**
     * As impressões digitais de quem escreve ([eu]) e de quem recebe ([outro]), na conversa: dão o contexto
     * (amigos, família, animal, o jeito de escrever de cada um), igual nos dois telemóveis.
     */
    class Par(val eu: String, val outro: String)

    /** A semente do contexto da conversa: do código secreto, se houver; senão das duas impressões digitais; senão ao acaso. */
    private fun sementeDe(secret: ByteArray?, par: Par?): ByteArray = when {
        secret != null -> hmac(secret, "contexto v6 cavaqueira".toByteArray())
        par != null -> listOf(limpa(par.eu), limpa(par.outro)).sorted().let { (lo, hi) -> derive("contexto v6 cavaqueira / $lo / $hi") }
        else -> ByteArray(32).also { random.nextBytes(it) }
    }

    /** Na conversa, quem tem a impressão digital mais pequena é o "A" do contexto. */
    private fun ladoDe(par: Par?): Char = if (par != null && limpa(par.eu) > limpa(par.outro)) 'B' else 'A'

    private fun limpa(fpr: String) = fpr.filterNot { it.isWhitespace() }.uppercase()

    /**
     * As chaves do selo da conversa privada ([ConversaPrivada], 1.8): só com código secreto, com nomes
     * próprios. Sem Quinas por fora: ela já vai por dentro de cada mensagem da conversa.
     */
    private fun chatKeysOf(secret: ByteArray) = Keys(
        hmac(secret, "enc conversa v1 chacha20".toByteArray()), hmac(secret, "mac conversa v1".toByteArray()), chacha = true, frame = true,
    )

    /** As de antes da versão 1.4 (AES), só para ler mensagens antigas. */
    private fun oldKeysOf(secret: ByteArray) = Keys(hmac(secret, "enc".toByteArray()), hmac(secret, "mac".toByteArray()))

    const val MIN_CODE = 8

    /**
     * Versão 1 (até à 1.4.5): transforma a frase combinada numa chave de 32 bytes, com scrypt (lento e
     * com muita memória, para dificultar adivinhar a frase), com um sal FIXO, igual para toda a gente.
     * Isso deixa preparar uma tabela de frases comuns uma vez e usá-la contra as mensagens de todos.
     * Fica só para ler mensagens antigas e para os códigos combinados antes da 1.4.6; os novos usam a
     * versão 2 (abaixo). Diferenças de espaços no início/fim e de forma Unicode não contam;
     * maiúsculas e minúsculas contam.
     */
    fun deriveSecret(code: CharArray): ByteArray = scrypt(code, "Reczi cypher / código secreto v1")

    /**
     * Versão 2 (1.4.6): o sal leva as impressões digitais das duas chaves, por ordem (a ordem em que
     * se passam não conta). Cada par de pessoas fica com o seu próprio espaço de procura: uma tabela
     * de frases preparada para um par não serve para nenhum outro, e quem apanha uma mensagem nem
     * sabe a que par pertence (os disfarces não levam os ids das chaves). As impressões digitais são
     * públicas e as duas pessoas já as confirmaram uma à outra, por isso chegam à mesma chave sem
     * trocar mais nada.
     */
    fun deriveSecret(code: CharArray, fingerprintA: String, fingerprintB: String): ByteArray {
        val (lo, hi) = listOf(cleanFingerprint(fingerprintA), cleanFingerprint(fingerprintB)).sorted()
        return scrypt(code, "Reczi cypher / código secreto v2 / $lo / $hi")
    }

    private fun cleanFingerprint(fpr: String): String {
        val clean = fpr.filterNot { it.isWhitespace() }.uppercase()
        if (!clean.matches(Regex("[0-9A-F]{40,64}"))) throw PgpError("Impressão digital inválida: $fpr")
        return clean
    }

    private fun scrypt(code: CharArray, salt: String): ByteArray {
        val normalized = java.text.Normalizer.normalize(String(code).trim(), java.text.Normalizer.Form.NFKC)
        if (normalized.length < MIN_CODE) throw PgpError("O código secreto tem de ter pelo menos $MIN_CODE caracteres. Usa uma frase.")
        return org.bouncycastle.crypto.generators.SCrypt.generate(
            normalized.toByteArray(Charsets.UTF_8), salt.toByteArray(Charsets.UTF_8), 1 shl 15, 8, 1, 32,
        )
    }

    /** Seis algarismos para as duas pessoas confirmarem que escreveram a mesma frase. */
    fun checkDigits(secret: ByteArray): String {
        val h = hmac(secret, "check".toByteArray())
        val n = ((h[0].toInt() and 0xff) shl 16) or ((h[1].toInt() and 0xff) shl 8) or (h[2].toInt() and 0xff)
        return "%06d".format(n % 1_000_000).chunked(3).joinToString(" ")
    }

    private fun derive(label: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest("Reczi cypher / disfarce v1 / $label".toByteArray(Charsets.UTF_8))

    /**
     * Como o texto disfarçado é escrito. Words já não se oferece (parece uma lista ao acaso) mas
     * continua a abrir. Não mudar a ordem: a app guarda a escolha pelo nome. Os novos vão no fim:
     * [Style.Cancioneiro] é o poema da 1.8, com o selo v5; [Style.Cavaqueira] é a conversa da 1.12, com o selo v6;
     * [Style.Cancioneiro2] é o poema da 1.14 (poema v6, [Cancioneiro2]), também com o selo v5. Desde a 1.14 o
     * menu "Poema" escreve o [Style.Cancioneiro2]; o [Style.Cancioneiro] continua a abrir.
     */
    enum class Style { Code, Words, Poem, Chronicle, Trip, Football, Lyrics, Lyrics2, Chat, Cancioneiro, Cavaqueira, Cancioneiro2 }

    private fun book(style: Style): Prose? = when (style) {
        Style.Chronicle -> Books.chronicle
        Style.Trip -> Books.trip
        Style.Football -> Books.football
        Style.Lyrics -> Books.lyrics
        Style.Lyrics2 -> Books.lyrics2
        Style.Chat -> Books.conversa
        else -> null
    }

    /**
     * Na conversa ([Style.Chat]): o tipo da última frase do texto recebido ("pergunta", "convite",
     * "pedido" ou "noticia"), para a resposta lhe responder; null nos outros estilos.
     */
    fun lastAct(text: String): String? = runCatching { Books.conversa.lastAct(text) }.getOrNull()

    /** Se o que veio de uma mensagem recebida ([Opened.answering]) é de uma conversa da 1.12 (e não de um poema). */
    fun answersTalk(answering: String?): Boolean = answering?.startsWith(Cavaqueira.PREFIXO_RESPOSTA) == true

    /** Disfarça bytes PGP binários (mensagem ou chave pública). */
    fun hide(pgp: ByteArray, words: Boolean = false, secret: ByteArray? = null): String =
        hide(pgp, if (words) Style.Words else Style.Code, secret)

    /**
     * [answering]: na conversa, o tipo da mensagem a que se responde (ver [lastAct]); no poema da 1.8,
     * o desafio do poema recebido (ver [Opened.answering]), para responder em desgarrada.
     */
    fun hide(pgp: ByteArray, style: Style, secret: ByteArray? = null, answering: String? = null, par: Par? = null): String {
        val nonce = ByteArray(NONCE_V4).also { random.nextBytes(it) }
        if (style == Style.Cancioneiro) return Cancioneiro.write(seal5(pgp, secret?.let(::v5KeysOf) ?: fixedV5, nonce), desafioOf(answering))
        // 1.14: o poema v6 usa o mesmo selo v5 (o leitor tenta os dois poemas e a etiqueta diz qual era).
        if (style == Style.Cancioneiro2) return Cancioneiro2.write(seal5(pgp, secret?.let(::v5KeysOf) ?: fixedV5, nonce), desafioOf(answering))
        if (style == Style.Cavaqueira) return writeCavaqueira(pgp, secret, answering, par)
        return write(seal(pgp, secret?.let(::keysOf) ?: fixed, nonce), style, answering)
    }

    /**
     * 1.13 (ponto 18, proposta 5): a mensagem isco. Duas mensagens no mesmo texto, pela ordem que calhar: a
     * verdadeira fecha com o código secreto e o isco com a chave da app. Quem tem o código lê a verdadeira (o
     * leitor tenta os códigos antes da chave da app); quem não o tem, ou abre a app com o PIN de isco, só lê
     * o isco. No código são dois blocos separados por uma linha em branco; no poema, dois poemas, cada um
     * com o seu título; na conversa, uma conversa só, em que a segunda mensagem muda de assunto.
     */
    fun hideWithDecoy(pgp: ByteArray, decoy: ByteArray, style: Style, secret: ByteArray, answering: String? = null, par: Par? = null): String {
        val verdadeiraPrimeiro = random.nextBoolean()
        return when (style) {
            Style.Code, Style.Cancioneiro, Style.Cancioneiro2 -> {
                val verdadeira = hide(pgp, style, secret, answering, par)
                val isco = hide(decoy, style, null, answering, par)
                if (verdadeiraPrimeiro) "$verdadeira\n\n$isco" else "$isco\n\n$verdadeira"
            }
            Style.Cavaqueira -> writeCavaqueiraWithDecoy(pgp, decoy, secret, answering, par, verdadeiraPrimeiro)
            else -> throw PgpError("A mensagem isco só existe no poema, na conversa e no código.")
        }
    }

    private fun writeCavaqueiraWithDecoy(
        pgp: ByteArray, decoy: ByteArray, secret: ByteArray, answering: String?, par: Par?, verdadeiraPrimeiro: Boolean,
    ): String {
        val keys = v6KeysOf(secret)
        val frase = fraseV6Of(secret)
        val framed = Moldura.pack(pgp)
        val framedIsco = Moldura.pack(decoy)
        for (f in listOf(framed.size + (keys.quinas?.let { Quinas.TAG } ?: 0), framedIsco.size + (fixedV6.quinas?.let { Quinas.TAG } ?: 0))) {
            if (f > MAX_V6) throw PgpError(TOO_BIG_V6)
        }
        val verdadeira: Pair<() -> ByteArray, ByteArray> = { seal6(framed, keys) } to frase
        val isco: Pair<() -> ByteArray, ByteArray> = { seal6(framedIsco, fixedV6) } to fraseV6
        // O contexto (amigos, família, animal, estilo) é o do código: o mesmo das outras mensagens com este contacto.
        val text = Cavaqueira.escrever(
            if (verdadeiraPrimeiro) listOf(verdadeira, isco) else listOf(isco, verdadeira),
            sementeDe(secret, par), ladoDe(par), Cavaqueira.resposta(answering),
        )
        val back = Cavaqueira.ler(text, listOf(frase)) { _, tirar -> runCatching { open6(tirar, keys) }.getOrNull() }
        check(back != null && back.contentEquals(pgp)) { "A conversa escrita não abre." }
        val backIsco = Cavaqueira.ler(text, listOf(fraseV6)) { _, tirar -> runCatching { open6(tirar, fixedV6) }.getOrNull() }
        check(backIsco != null && backIsco.contentEquals(decoy)) { "O isco escrito não abre." }
        return text
    }

    /**
     * A conversa (selo v6): [answering] é o que [Opened.answering] trouxe da conversa recebida (o tema e se
     * acabava numa pergunta), para a resposta seguir o fio. Antes de a entregar, confirma que abre.
     */
    private fun writeCavaqueira(pgp: ByteArray, secret: ByteArray?, answering: String?, par: Par?): String {
        val keys = secret?.let(::v6KeysOf) ?: fixedV6
        val frase = secret?.let(::fraseV6Of) ?: fraseV6
        val framed = Moldura.pack(pgp)
        val inner0 = keys.quinas?.let { framed.size + Quinas.TAG } ?: framed.size
        if (inner0 > MAX_V6) throw PgpError(TOO_BIG_V6)
        val text = Cavaqueira.escrever({ seal6(framed, keys) }, frase, sementeDe(secret, par), ladoDe(par), Cavaqueira.resposta(answering))
        val back = Cavaqueira.ler(text, listOf(frase)) { _, tirar -> runCatching { open6(tirar, keys) }.getOrNull() }
        check(back != null && back.contentEquals(pgp)) { "A conversa escrita não abre." }
        return text
    }

    /** O máximo de bytes numa conversa: perto de 13 000 palavras. Mais do que isso, só em código ou poema. */
    private const val MAX_V6 = 2048
    private const val TOO_BIG_V6 = "A mensagem é grande de mais para uma conversa (passava de 13 000 palavras). Escolhe o código ou o poema."

    private fun seal6(framed: ByteArray, keys: Keys): ByteArray {
        val nonce = ByteArray(NONCE_V4).also { random.nextBytes(it) }
        val inner = keys.quinas?.let { Quinas.seal(it, quinasNonce(nonce), framed) } ?: framed
        return sealExact(inner, keys, nonce)
    }

    /** nonce || etiqueta || ChaCha20(tamanho em 2 bytes || [inner]), sem enchimento. */
    private fun sealExact(inner: ByteArray, keys: Keys, nonce: ByteArray): ByteArray {
        require(nonce.size == NONCE_V4 && inner.size <= MAX_V5)
        val plain = ByteArray(2 + inner.size)
        plain[0] = (inner.size ushr 8).toByte()
        plain[1] = inner.size.toByte()
        inner.copyInto(plain, 2)
        val body = cipher(keys, nonce, plain)
        return nonce + tag(keys, nonce, body) + body
    }

    /** O inverso de [sealExact], tirando os bytes aos poucos ([tirar] dá null se não houver que cheguem): o nonce e a mensagem. */
    private fun openExact(tirar: (Int) -> ByteArray?, keys: Keys): Pair<ByteArray, ByteArray>? {
        val head = NONCE_V4 + TAG
        val h = tirar(head + 2) ?: return null
        val nonce = h.copyOfRange(0, NONCE_V4)
        val first = cipher(keys, nonce, h.copyOfRange(head, head + 2))
        val len = ((first[0].toInt() and 0xff) shl 8) or (first[1].toInt() and 0xff)
        val raw = tirar(head + 2 + len) ?: return null
        val body = raw.copyOfRange(head, raw.size)
        if (!MessageDigest.isEqual(raw.copyOfRange(NONCE_V4, head), tag(keys, nonce, body))) return null
        return nonce to cipher(keys, nonce, body).copyOfRange(2, 2 + len)
    }

    /** O inverso de [seal6]: os bytes PGP. */
    private fun open6(tirar: (Int) -> ByteArray?, keys: Keys): ByteArray? {
        val (nonce, inner) = openExact(tirar, keys) ?: return null
        val opened = keys.quinas?.let { Quinas.open(it, quinasNonce(nonce), inner) ?: return null } ?: inner
        return Moldura.unpack(opened)
    }

    /** Uma conversa recebida, com a chave fixa ou com um dos códigos. */
    private fun unsealCavaqueira(text: String, secrets: List<ByteArray>): Opened? {
        // Os códigos antes da chave da app (1.13): com uma mensagem isco no mesmo texto, abre a verdadeira.
        val keys = secrets.withIndex().map { (i, s) -> i to v6KeysOf(s) } + listOf(-1 to fixedV6)
        val frases = secrets.map(::fraseV6Of) + listOf(fraseV6)
        return Cavaqueira.ler(text, frases) { j, tirar ->
            val (i, k) = keys[j]
            runCatching { open6(tirar, k) }.getOrNull()?.let { Opened(it, i, Cavaqueira.respostaA(text).codificar()) }
        }
    }

    /** Os bytes do disfarce com um nonce dado (os testes fixam assim o formato). */
    internal fun sealForTest(pgp: ByteArray, secret: ByteArray?, nonce: ByteArray): ByteArray = seal(pgp, secret?.let(::keysOf) ?: fixed, nonce)

    /** Os bytes do selo v5 com um nonce dado e enchimento a zeros (os testes fixam assim o formato). */
    internal fun seal5ForTest(pgp: ByteArray, secret: ByteArray?, nonce: ByteArray): ByteArray =
        seal5(pgp, secret?.let(::v5KeysOf) ?: fixedV5, nonce, zeroPad = true)

    /** Abre bytes do selo v5 (os testes atacam-no assim, sem passar pelo poema). */
    internal fun open5ForTest(raw: ByteArray, secret: ByteArray?): ByteArray? = open5(raw, secret?.let(::v5KeysOf) ?: fixedV5)

    /**
     * Tamanhos do corpo no selo v5: 128, 144, 160... 256, 288, 320... (oito por oitava, no máximo
     * +12,5%). Na conversa privada começam em 64 ([start]): 64, 72, 80... 128, 144...
     */
    internal fun bucket(n: Int, start: Int = 128): Int {
        require(n in 0..MAX_V5 + 2)
        var k = start
        while (true) {
            for (j in 0 until 8) {
                val b = k + k * j / 8
                if (n <= b) return b
            }
            k *= 2
        }
    }

    /** O máximo que cabe no selo v5 (o tamanho vai em 2 bytes): um poema disto teria uns 20 000 versos. */
    private const val MAX_V5 = 0xffff

    private fun seal5(pgp: ByteArray, keys: Keys, nonce: ByteArray, zeroPad: Boolean = false): ByteArray {
        val framed = Moldura.pack(pgp)
        val inner = keys.quinas?.let { Quinas.seal(it, quinasNonce(nonce), framed) } ?: framed
        if (inner.size > MAX_V5) throw PgpError("A mensagem é grande de mais para um poema. Escolhe o formato código.")
        return sealSized(inner, keys, nonce, 128, zeroPad)
    }

    /** nonce || etiqueta || ChaCha20(tamanho em 2 bytes || [inner] || enchimento), com o corpo do tamanho de [bucket]. */
    private fun sealSized(inner: ByteArray, keys: Keys, nonce: ByteArray, start: Int, zeroPad: Boolean): ByteArray {
        require(nonce.size == NONCE_V4 && inner.size <= MAX_V5)
        val plain = ByteArray(bucket(2 + inner.size, start))
        plain[0] = (inner.size ushr 8).toByte()
        plain[1] = inner.size.toByte()
        inner.copyInto(plain, 2)
        if (!zeroPad) {
            val pad = ByteArray(plain.size - 2 - inner.size).also { random.nextBytes(it) }
            pad.copyInto(plain, 2 + inner.size)
        }
        val body = cipher(keys, nonce, plain)
        return nonce + tag(keys, nonce, body) + body
    }

    /** O inverso de [seal5]. */
    private fun open5(raw: ByteArray, keys: Keys): ByteArray? {
        val inner = openSized(raw, keys, 128) ?: return null
        val opened = keys.quinas?.let { Quinas.open(it, quinasNonce(raw.copyOf(NONCE_V4)), inner) ?: return null } ?: inner
        return Moldura.unpack(opened)
    }

    /**
     * O inverso de [sealSized]. Os bytes podem ter lixo no fim (o poema acaba a estrofe com bits ao
     * acaso): o tamanho decifrado diz onde o corpo acaba, e só esse corpo conta para a etiqueta.
     */
    private fun openSized(raw: ByteArray, keys: Keys, start: Int): ByteArray? {
        val head = NONCE_V4 + TAG
        if (raw.size < head + 2) return null
        val nonce = raw.copyOfRange(0, NONCE_V4)
        val first = cipher(keys, nonce, raw.copyOfRange(head, head + 2))
        val len = ((first[0].toInt() and 0xff) shl 8) or (first[1].toInt() and 0xff)
        val size = bucket(2 + len, start)
        if (raw.size < head + size) return null
        val body = raw.copyOfRange(head, head + size)
        if (!MessageDigest.isEqual(raw.copyOfRange(NONCE_V4, head), tag(keys, nonce, body))) return null
        return cipher(keys, nonce, body).copyOfRange(2, 2 + len)
    }

    /**
     * Disfarça uma mensagem da conversa privada ([ConversaPrivada]) com o código secreto do par: o mesmo
     * selo do v5 com as chaves da conversa e corpos desde 64 bytes, escrito em poema
     * ([Style.Cancioneiro], com [answering] para a desgarrada) ou em código ([Style.Code]).
     */
    internal fun hideChat(msg: ByteArray, secret: ByteArray, style: Style, answering: String? = null, par: Par? = null): String {
        if (style == Style.Cavaqueira) {
            val keys = chatV6KeysOf(secret)
            val frase = chatFraseOf(secret)
            if (msg.size > MAX_V6) throw PgpError(TOO_BIG_V6)
            val text = Cavaqueira.escrever(
                { sealExact(msg, keys, ByteArray(NONCE_V4).also { random.nextBytes(it) }) }, frase, sementeDe(secret, par), ladoDe(par),
                Cavaqueira.resposta(answering),
            )
            val back = Cavaqueira.ler(text, listOf(frase)) { _, tirar -> openExact(tirar, keys)?.second }
            check(back != null && back.contentEquals(msg)) { "A conversa escrita não abre." }
            return text
        }
        val nonce = ByteArray(NONCE_V4).also { random.nextBytes(it) }
        val raw = sealSized(msg, chatKeysOf(secret), nonce, CHAT_START, zeroPad = false)
        return when (style) {
            Style.Cancioneiro -> Cancioneiro.write(raw, desafioOf(answering))
            Style.Cancioneiro2 -> Cancioneiro2.write(raw, desafioOf(answering))
            Style.Code -> Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
            else -> throw PgpError("A conversa privada escreve-se em poema, em conversa ou em código.")
        }
    }

    /** Os bytes do selo da conversa com um nonce dado e enchimento a zeros (os testes fixam assim o formato). */
    internal fun sealChatForTest(msg: ByteArray, secret: ByteArray, nonce: ByteArray): ByteArray =
        sealSized(msg, chatKeysOf(secret), nonce, CHAT_START, zeroPad = true)

    /** O que se tirou do selo de uma conversa: a mensagem, o índice do código que a abriu e o desafio (poema). */
    internal class ChatOpened(val msg: ByteArray, val secret: Int, val answering: String?)

    /** O inverso de [hideChat], com cada um dos códigos dados; null se nenhum abrir. */
    internal fun unsealChat(text: String, secrets: List<ByteArray>): ChatOpened? {
        if (secrets.isEmpty()) return null
        // O poema v6 (1.14) e o poema da 1.8: a etiqueta do selo diz qual era.
        val poemas = listOfNotNull(runCatching { Cancioneiro2.read(text) }.getOrNull(), runCatching { Cancioneiro.read(text) }.getOrNull())
        for (raw in listOfNotNull(fromCode(text)) + poemas) {
            for ((i, s) in secrets.withIndex()) openSized(raw, chatKeysOf(s), CHAT_START)?.let { msg ->
                val d = if (poemas.any { it === raw }) runCatching { Cancioneiro.desafio(text) }.getOrNull() else null
                return ChatOpened(msg, i, d?.let { it.tema + "/" + (it.classe ?: "") })
            }
        }
        // 1.12: escrita em conversa ([Cavaqueira]).
        return runCatching {
            Cavaqueira.ler(text, secrets.map(::chatFraseOf)) { i, tirar ->
                openExact(tirar, chatV6KeysOf(secrets[i]))?.let { (_, msg) -> ChatOpened(msg, i, Cavaqueira.respostaA(text).codificar()) }
            }
        }.getOrNull()
    }

    private const val CHAT_START = 64

    /** O desafio guardado em [Opened.answering] ("tema/classe de rima"), de volta. */
    private fun desafioOf(answering: String?): Cancioneiro.Desafio? {
        val p = answering?.split('/') ?: return null
        if (p.size != 2 || p[0] !in Cancioneiro.TEMAS) return null
        return Cancioneiro.Desafio(p[0], p[1].takeIf { it in Cancioneiro.RIMAS })
    }

    private fun seal(pgp: ByteArray, keys: Keys, nonce: ByteArray): ByteArray {
        require(nonce.size == keys.nonce)
        val framed = if (keys.frame) Moldura.pack(pgp) else pgp
        val body = cipher(keys, nonce, keys.quinas?.let { Quinas.seal(it, quinasNonce(nonce), framed) } ?: framed)
        return nonce + body + tag(keys, nonce, body)
    }

    /** A Quinas pede 16 bytes de nonce: o de 12 (1.6) leva 4 zeros no fim. */
    private fun quinasNonce(nonce: ByteArray) = nonce.copyOf(NONCE)

    private fun write(raw: ByteArray, style: Style, answering: String?): String {
        return when (style) {
            Style.Words -> raw.joinToString(" ") { WORDS[it.toInt() and 0xff] }
            Style.Poem -> Poem.write(raw)
            Style.Code -> Base64.getUrlEncoder().withoutPadding().encodeToString(raw)
            else -> book(style)!!.write(raw, answering = answering)
        }
    }

    /**
     * Tamanho de um texto disfarçado, para mostrar antes de enviar: quantas frases, versos ou
     * barras, conforme o estilo; null para o código.
     */
    fun units(text: String, style: Style): Int? = when (style) {
        Style.Code -> null
        Style.Words -> text.split(Regex("\\s+")).count { it.isNotEmpty() }
        Style.Poem -> text.lines().count { it.isNotBlank() }
        Style.Cancioneiro, Style.Cancioneiro2 -> text.lines().count { it.isNotBlank() } - 1 // sem o título
        Style.Cavaqueira -> text.lines().count { it.isNotBlank() } // balões
        else -> book(style)!!.units(text)
    }

    /**
     * Tira o disfarce. Devolve os bytes PGP binários, ou null se [text] não for um texto disfarçado
     * válido (p. ex. um texto normal, uma mensagem PGP normal, ou uma cópia cortada).
     */
    fun reveal(text: String): ByteArray? = revealWith(text, emptyList())?.first

    /**
     * Como [reveal], mas tenta também os códigos secretos indicados. Devolve os bytes PGP e o
     * índice do código que abriu o texto (-1 se foi a chave fixa da app).
     */
    fun revealWith(text: String, secrets: List<ByteArray>): Pair<ByteArray, Int>? = unseal(text, secrets)?.let { it.pgp to it.secret }

    /**
     * O que se tirou de um disfarce: os bytes PGP, o índice do código secreto que o abriu (-1 se foi
     * a chave fixa da app) e, se era um poema da 1.8, o desafio para responder em desgarrada
     * ("tema/classe de rima", para passar a [hide] como answering).
     */
    class Opened(val pgp: ByteArray, val secret: Int, val answering: String?)

    /** Como [revealWith], com o resto do que se sabe do disfarce (ver [Opened]). */
    fun unseal(text: String, secrets: List<ByteArray>): Opened? {
        // Um formato com problemas (p. ex. só num telemóvel) nunca pode impedir de ler os outros.
        // 1.13: um texto pode trazer duas mensagens (a verdadeira e o isco, ver [hideWithDecoy]). Tenta-se o
        // texto todo e cada parte, e os códigos antes da chave da app, para a verdadeira abrir primeiro.
        // 1.14: cada parte lê-se como poema v6 ([Cancioneiro2]) e como poema da 1.8; a etiqueta diz qual era.
        // Os títulos e as classes de rima são os mesmos nos dois, por isso o corte e o desafio são os da 1.8.
        val leitores = listOf<(String) -> ByteArray>(Cancioneiro2::read, Cancioneiro::read)
        val poemas = (listOf(text) + runCatching { Cancioneiro.poemas(text) }.getOrDefault(emptyList())).flatMap { p ->
            leitores.mapNotNull { ler -> runCatching { ler(p) }.getOrNull()?.takeIf { it.size >= NONCE_V4 + TAG + 2 }?.let { p to it } }
        }
        if (poemas.isNotEmpty()) {
            val keys5 = secrets.withIndex().map { (i, k) -> i to v5KeysOf(k) } + listOf(-1 to fixedV5)
            for ((i, keys) in keys5) for ((p, poema) in poemas) open5(poema, keys)?.let { pgp ->
                val d = runCatching { Cancioneiro.desafio(p) }.getOrNull()
                return Opened(pgp, i, d?.let { it.tema + "/" + (it.classe ?: "") })
            }
        }
        val books = runCatching { Books.all }.getOrDefault(emptyList())
        val blocos = paragrafos(text).takeIf { it.size >= 2 }?.mapNotNull(::fromCode).orEmpty()
        val candidates = (listOfNotNull(fromCode(text), fromWords(text), Poem.read(text)) + blocos +
            books.flatMap { b -> runCatching { b.read(text) }.getOrNull().orEmpty() }).filter { it.size > NONCE_V4 + TAG }
        if (candidates.isNotEmpty()) {
            val all = secrets.withIndex().flatMap { (i, k) -> listOf(i to keysOf(k), i to v3KeysOf(k), i to v2KeysOf(k), i to oldKeysOf(k)) } +
                listOf(-1 to fixed, -1 to fixedV1)
            for ((i, keys) in all) for (raw in candidates) open(raw, keys)?.let { return Opened(it, i, null) }
        }
        // 1.12: a conversa. Por último, porque faz o HMAC de cada frase do texto.
        return runCatching { unsealCavaqueira(text, secrets) }.getOrNull()
    }

    private fun open(raw: ByteArray, keys: Keys): ByteArray? {
        val n = keys.nonce
        if (raw.size <= n + TAG) return null
        val nonce = raw.copyOfRange(0, n)
        val body = raw.copyOfRange(n, raw.size - TAG)
        val tag = raw.copyOfRange(raw.size - TAG, raw.size)
        if (!MessageDigest.isEqual(tag, tag(keys, nonce, body))) return null
        val inner = cipher(keys, nonce, body)
        // A etiqueta de fora tem só 4 bytes: se bater por acaso com as chaves erradas, a da Quinas
        // (8 bytes) não bate, e passa-se às chaves seguintes em vez de dar lixo.
        val opened = keys.quinas?.let { Quinas.open(it, if (keys.frame) quinasNonce(nonce) else nonce, inner) ?: return null } ?: inner
        return if (keys.frame) Moldura.unpack(opened) else opened
    }

    /** Os blocos de um texto separados por linhas em branco (no máximo 8, para um texto colado com lixo não custar mais). */
    private fun paragrafos(text: String): List<String> =
        text.split(Regex("\\n[ \\t\\r]*\\n")).map { it.trim() }.filter { it.isNotEmpty() }.take(8)

    private fun fromCode(text: String): ByteArray? {
        val compact = text.filterNot { it.isWhitespace() }
        if (compact.length < 32 || compact.any { !(it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_') }) return null
        return try {
            Base64.getUrlDecoder().decode(compact)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun fromWords(text: String): ByteArray? {
        val tokens = text.lowercase().split(Regex("[\\s.,;:!?]+")).filter { it.isNotEmpty() }
        if (tokens.size <= NONCE_V4 + TAG) return null
        val out = ByteArray(tokens.size)
        for ((i, t) in tokens.withIndex()) out[i] = (WORD_INDEX[t] ?: return null).toByte()
        return out
    }

    fun isDisguised(text: String): Boolean = reveal(text) != null

    /** A camada de fora (ChaCha20 ou AES-CTR): um fluxo misturado por XOR, cifra e decifra igual. */
    private fun cipher(keys: Keys, nonce: ByteArray, data: ByteArray): ByteArray =
        if (keys.chacha) chacha20(keys, nonce, data) else ctr(keys, nonce, data)

    private fun ctr(keys: Keys, nonce: ByteArray, data: ByteArray): ByteArray =
        Cipher.getInstance("AES/CTR/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keys.enc, "AES"), IvParameterSpec(nonce))
            doFinal(data)
        }

    /**
     * ChaCha20 (RFC 7539). O nonce do disfarce tem 16 bytes e o ChaCha20 usa 12, por isso cada
     * mensagem tem a sua própria chave, HMAC(chave, nonce), e o nonce do ChaCha20 fica a zeros
     * (como no XChaCha20: nunca se repete a mesma chave).
     */
    private fun chacha20(keys: Keys, nonce: ByteArray, data: ByteArray): ByteArray {
        val engine = org.bouncycastle.crypto.engines.ChaCha7539Engine()
        engine.init(true, org.bouncycastle.crypto.params.ParametersWithIV(org.bouncycastle.crypto.params.KeyParameter(hmac(keys.enc, nonce)), ByteArray(12)))
        return ByteArray(data.size).also { engine.processBytes(data, 0, data.size, it, 0) }
    }

    private fun tag(keys: Keys, nonce: ByteArray, body: ByteArray): ByteArray = hmac(keys.mac, nonce, body).copyOf(TAG)

    private fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            parts.forEach { update(it) }
            doFinal()
        }

    /** 256 palavras portuguesas simples, sem acentos: uma por cada valor de byte. */
    internal val WORDS: List<String> = """
        casa mesa porta janela rua ponte rio mar sol lua ceu nuvem chuva vento neve fogo
        agua terra pedra areia monte vale campo flor rosa folha ramo raiz fruta figo uva pera
        limao laranja banana melao queijo leite manteiga ovo sal doce mel bolo sopa arroz massa peixe
        carne frango pato gato lobo urso rato vaca boi porco cabra burro cavalo pombo galo coelho
        sapo cobra aranha abelha mosca formiga livro papel caneta lapis carta jornal quadro foto filme musica
        piano viola flauta tambor sino voz canto festa jogo bola rede barco navio vela remo porto
        praia ilha costa farol onda mapa viagem mala comboio carro mota pneu roda motor estrada caminho
        cidade aldeia vila bairro jardim parque fonte praca torre igreja castelo museu escola aula mestre aluno
        amigo vizinho primo tio avo pai filho neto irmao colega chefe medico padeiro pastor pintor poeta
        dia noite manha tarde hora minuto semana ano ontem hoje cedo logo sempre nunca agora depois
        verde azul branco preto cinza roxo dourado claro escuro alto baixo largo curto longo novo velho
        grande pequeno gordo magro forte fraco quente frio seco limpo sujo cheio vazio certo errado calmo
        feliz triste lento veloz bonito feio rico pobre perto longe dentro fora cima fundo meio lado
        comer beber dormir andar correr saltar nadar voar ler falar ouvir olhar abrir fechar subir descer
        comprar vender pagar levar trazer mandar pedir dar ficar sair entrar voltar chegar partir esperar pensar
        dedo perna braco rosto olho nariz boca dente cabelo pele osso sangue chapeu casaco camisa sapato
    """.trim().split(Regex("\\s+"))

    private val WORD_INDEX: Map<String, Int> = WORDS.withIndex().associate { (i, w) -> w to i }
}
