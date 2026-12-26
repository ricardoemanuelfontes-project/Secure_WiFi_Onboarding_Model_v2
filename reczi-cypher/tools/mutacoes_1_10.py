#!/usr/bin/env python3
"""
Mutações da 1.10 (controlos negativos): tira UMA defesa de cada vez, corre os testes e confirma que
o teste dessa defesa falha. Regra da casa: um ataque só conta se, sem a defesa, voltar a passar.

O que faz, por esta ordem:
  1. Confirma que cada mutação encontra o seu texto exatamente uma vez (senão não corre nada).
  2. Corre as classes de teste SEM mutação: têm de passar todas (o instrumento está bom).
  3. Para cada mutação: muda o ficheiro, corre as classes, lê os resultados JUnit, repõe o ficheiro
     e confirma pelo SHA-256 que voltou ao original (se não voltar, para tudo).
  4. Escreve a tabela (Markdown) e os números, contados aqui e não à mão.

Uso (a partir de reczi-cypher/):
  python3 tools/mutacoes_1_10.py --verificar          # só o passo 1
  python3 tools/mutacoes_1_10.py --saida F.md [--init espelho.init.gradle] [--so M91,M92]
  python3 tools/mutacoes_1_10.py --colar F.md AUDITORIA.md   (copia a tabela gerada para o bloco marcado)

Para a app é preciso ANDROID_HOME; --init passa um init script ao Gradle (p. ex. um espelho Maven
local para correr sem rede). Isto deteta defesas sem teste; não prova que as defesas chegam.
"""
import argparse
import glob
import hashlib
import json
import re
import os
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CF = "core/src/main/kotlin/app/reczi/pgp/core/ChavesDeFora.kt"
PG = "core/src/main/kotlin/app/reczi/pgp/core/Pgp.kt"
VA = "core/src/main/kotlin/app/reczi/pgp/core/Vault.kt"
MA = "app/src/main/kotlin/app/reczi/pgp/MainActivity.kt"
CS = "app/src/main/kotlin/app/reczi/pgp/ContactsScreen.kt"
KS = "app/src/main/kotlin/app/reczi/pgp/KeysScreen.kt"
ES = "app/src/main/kotlin/app/reczi/pgp/EncryptScreen.kt"
NO = "core/src/main/kotlin/app/reczi/pgp/core/Normalizacao.kt"
PO = "core/src/main/kotlin/app/reczi/pgp/core/Poem.kt"
PR = "core/src/main/kotlin/app/reczi/pgp/core/Prose.kt"

CLASSES = {
    "core": ["app.reczi.pgp.core.ChavesDeForaTest", "app.reczi.pgp.core.NormalizacaoTest"],
    "app": ["app.reczi.pgp.ChavesDeForaAppTest", "app.reczi.pgp.PrivacyFlowTest"],
}

# (id, o que tira, ficheiro, texto original, texto mutado, onde, funções de teste que a devem apanhar)
MUTACOES = [
    ("M91", "a atualização aceita outra chave (sem conferir a impressão digital)", VA,
     "        val nova = certs.firstOrNull { Pgp.fingerprint(it) == fingerprint }",
     "        val nova = certs.firstOrNull()", "core",
     ["ChavesDeForaTest.aAtualizacaoProlongaMasSoComAMesmaChave"]),
    ("M92", "a cópia do CERT.PT na app aceita qualquer chave (sem a impressão digital fixa)", CF,
     "        return chaves.firstOrNull { Pgp.fingerprint(it) == FINGERPRINT }",
     "        return chaves.firstOrNull()", "core",
     ["ChavesDeForaTest.umaCopiaTrocadaNaoPassaPorSerDoCertPt"]),
    ("M93", "o CERT.PT volta depois de apagado (sem olhar para o juntar)", VA,
     "        if (!juntar) return false\n",
     "", "core",
     ["ChavesDeForaTest.oCertPtEntraUmaVezEDepoisSoSeAtualiza",
      "ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta"]),
    ("M94", "o CERT.PT entra num cofre vazio (sem esperar pela primeira chave tua)", VA,
     "        if (feita == versao || store.names().none { it.startsWith(SEC) }) return false",
     "        if (feita == versao) return false", "core",
     ["ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta"]),
    ("M95", "a validade não lê a data da subchave de encriptação", PG,
     "            encryptUntil = encryptUntil(i),",
     "            encryptUntil = null,", "core",
     ["ChavesDeForaTest.aValidadeContaComASubchaveDeEncriptacao"]),
    ("M96", "a validade sem o ramo \"a subchave de encriptação já acabou\"", CF,
     "            encriptar != null && !encriptar.after(agora) -> Validade(Estado.NAO_ENCRIPTA, encriptar, null)\n",
     "", "core",
     ["ChavesDeForaTest.aValidadeContaComASubchaveDeEncriptacao", "ChavesDeForaTest.aValidadePelaOrdemCerta"]),
    ("M97", "a validade ignora uma chave que já não encripta (subchave revogada)", CF,
     "            !info.canEncrypt -> Validade(Estado.NAO_ENCRIPTA, null, null)\n",
     "", "core",
     ["ChavesDeForaTest.umaSubchaveDeEncriptacaoRevogadaNaoPassaPorValida", "ChavesDeForaTest.aValidadePelaOrdemCerta"]),
    ("M98", "a pesquisa leva o email sem codificar", CF,
     '        return "$DIRETORIO/search?q=" + URLEncoder.encode(e, "UTF-8")',
     '        return "$DIRETORIO/search?q=" + e', "core",
     ["ChavesDeForaTest.aPesquisaSoLevaOEmailCodificado"]),
    ("M99", "o endereço da chave aceita qualquer texto como impressão digital", CF,
     '        if (IMPRESSAO_V4.matches(fingerprint)) "$DIRETORIO/vks/v1/by-fingerprint/$fingerprint" else null',
     '        "$DIRETORIO/vks/v1/by-fingerprint/$fingerprint"', "core",
     ["ChavesDeForaTest.oEnderecoDaChaveSoComUmaImpressaoDigitalV4"]),
    ("M100", "uma chave com o email do CERT.PT, sem ser a dele, não fica marcada", CF,
     "    fun impostora(chave: PGPKeyRing): Boolean = Pgp.fingerprint(chave) != FINGERPRINT && EMAIL in ChavesDeFora.emails(chave)",
     "    fun impostora(chave: PGPKeyRing): Boolean = false", "core",
     ["ChavesDeForaTest.umaChaveQueDizSerDoCertPtSemOSerFicaMarcada"]),
    ("M101", "o email escrito compara-se sem normalizar (maiúsculas e espaços contam)", CF,
     "        val e = normalizarEmail(email) ?: return emptyList()\n        return minhas.filter",
     "        val e = email\n        return minhas.filter", "core",
     ["ChavesDeForaTest.avisaSeOEmailJaEstaNumaChaveTuaOuNumContacto"]),
    ("M102", "a atualização recusa uma revogação (pede uma chave que ainda sirva)", VA,
     "        val depois = Pgp.cleanCertificate(PGPainless.mergeCertificate(antes, nova), requireUsable = false)",
     "        val depois = Pgp.cleanCertificate(PGPainless.mergeCertificate(antes, nova), requireUsable = true)", "core",
     ["ChavesDeForaTest.aAtualizacaoTrazARevogacao"]),
    ("M103", "abre o navegador sem confirmar", MA,
     '        confirm(title, "$whatTheSiteLearns\\n\\nQuem faz a ligação é o navegador: a app continua sem Internet.\\n\\n$url", "Abrir") {',
     "        run {", "app",
     ["ChavesDeForaAppTest.aPesquisaSoAbreONavegadorDepoisDeConfirmar", "ChavesDeForaAppTest.procurarAChaveSoDepoisDeConfirmar"]),
    ("M104", "cria a chave sem ver se o email já está noutra", KS,
     "        if (same.isEmpty()) return createNow()",
     "        if (true) return createNow()", "app",
     ["ChavesDeForaAppTest.criarComUmEmailQueJaEstaNumaChaveAvisaPrimeiro"]),
    ("M105", "o cartão volta à regra antiga (só a data da chave principal)", MA,
     "        val v = ChavesDeFora.validade(info)",
     "        val v = ChavesDeFora.validade(info.copy(canEncrypt = true, encryptUntil = null))", "app",
     ["ChavesDeForaAppTest.umaChaveQueJaNaoEncriptaNaoApareceComoValida"]),
    ("M106", "em Escrever, a razão volta a ser \"expirada\"", ES,
     '        ChavesDeFora.Estado.NAO_ENCRIPTA -> "já não serve para encriptar"',
     '        ChavesDeFora.Estado.NAO_ENCRIPTA -> "expirada"', "app",
     ["ChavesDeForaAppTest.naEscritaODestinatarioDizPorQueNaoServe"]),
    ("M107", "o email para o CERT.PT vai sem o endereço escrito", ES,
     "to = if (CertPt.FINGERPRINT in outputTo) listOf(CertPt.EMAIL) else emptyList()",
     "to = emptyList()", "app",
     ["ChavesDeForaAppTest.oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe"]),
    ("M108", "um poema para o CERT.PT passa (sem o aviso do formato)", ES,
     "            CertPt.FINGERPRINT in to && fmt.style != null -> return a.alert(",
     "            false -> return a.alert(", "app",
     ["ChavesDeForaAppTest.oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe"]),
    ("M109", "o ficheiro da atualização vai pela importação geral (aceita outra chave)", MA,
     "contacts.importUpdate(kind.removePrefix(KIND_UPDATE), bytes)",
     "contacts.importPublic(bytes)", "app",
     ["ChavesDeForaAppTest.aAtualizacaoPeloEcraSoAceitaAMesmaChave"]),
    ("M110", "o CERT.PT não entra depois de criar a primeira chave (só ao reabrir a app)", MA,
     "            runCatching { certPtNestaVersao() }\n            r to vault.snapshot()",
     "            r to vault.snapshot()", "app",
     ["ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado"]),
    ("M111", "ao abrir a app, o CERT.PT não entra (só depois de uma mudança)", MA,
     "                    runCatching { certPtNestaVersao() }\n                    Result.success(vault.snapshot())",
     "                    Result.success(vault.snapshot())", "app",
     ["ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado"]),
    ("M112", "os primeiros passos contam o CERT.PT como alguém com quem trocaste chaves", KS,
     "        val people = a.snap.contacts.filter { it.info.fingerprint != CertPt.FINGERPRINT }",
     "        val people = a.snap.contacts", "app",
     ["ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado"]),
    ("M113", "importar sem os avisos (email repetido, CERT.PT falso)", CS,
     "            val warnings = added.flatMap { warningsFor(it) }",
     "            val warnings = emptyList<String>()", "app",
     ["ChavesDeForaAppTest.importarUmaChaveComOEmailDeOutroContactoAvisa",
      "ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho"]),
    ("M114", "o cartão de uma chave falsa do CERT.PT sem o aviso", CS,
     "        CertPt.impostora(c.cert) ->\n",
     "        false ->\n", "app",
     ["ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho"]),
    ("M115", "verificar uma chave falsa do CERT.PT sem o aviso", MA,
     "            contact != null && CertPt.impostora(contact.cert) -> box.addView(",
     "            false -> box.addView(", "app",
     ["ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho"]),
    ("M116", "a M94 vista da app: o PIN de pânico deixa o CERT.PT no armazenamento", VA,
     "        if (feita == versao || store.names().none { it.startsWith(SEC) }) return false",
     "        if (feita == versao) return false", "app",
     ["PrivacyFlowTest.panicPinLeavesNothingBehind"]),
    ('M117', 'os emails de uma chave voltam à regra antiga (só o último par de < >)', CF,
     '        chave.publicKey.userIDs.asSequence().flatMap { emailsDe(it) }.toSet()',
     '        chave.publicKey.userIDs.asSequence().mapNotNull { u -> normalizarEmail(Regex("<([^<>]*)>").findAll(u).lastOrNull()?.groupValues?.get(1) ?: u) }.toSet()', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira', 'ChavesDeForaTest.oEmailRepetidoTambemSeVeSemSinais']),
    ('M118', 'a leitura não tira os carateres que não se veem', CF,
     '                !invisivel(c) -> b.appendCodePoint(c)',
     '                true -> b.appendCodePoint(c)', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira', 'ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados', 'ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos']),
    ('M119', 'os emails lidos com uma expressão regular e findAll (quadrática num user ID comprido)', CF,
     '    private fun lerEmails(t: String, achados: MutableSet<String>) {\n        var arroba = t.indexOf(\'@\')\n        while (arroba >= 0) {\n            var a = arroba\n            var depoisDoRaro = -1\n            while (a > 0) {\n                val c = Character.codePointBefore(t, a)\n                if (!antesDaArroba(c)) break\n                a -= Character.charCount(c)\n                if (depoisDoRaro < 0 && c < 0x80 && c.toChar() in SINAIS_RAROS) depoisDoRaro = a + 1\n            }\n            var b = arroba + 1\n            while (b < t.length) {\n                val c = Character.codePointAt(t, b)\n                if (!doDominio(c)) break\n                b += Character.charCount(c)\n            }\n            for (inicio in intArrayOf(a, depoisDoRaro)) {\n                if (inicio < 0 || inicio >= arroba || b == arroba + 1 || b - inicio > MAX_EMAIL + 2) continue\n                val local = t.substring(inicio, arroba)\n                val dominio = t.substring(arroba + 1, b)\n                pronto("$local@$dominio")?.let { achados += it }\n                val semSinais = semSinaisAoPrincipio(local)\n                if (semSinais.isNotEmpty() && semSinais != local) pronto("$semSinais@$dominio")?.let { achados += it }\n            }\n            arroba = t.indexOf(\'@\', arroba + 1)\n        }\n    }\n',
     '    private fun lerEmails(t: String, achados: MutableSet<String>) {\n        Regex("[\\\\p{L}\\\\p{M}\\\\p{N}.!#$%&\'*+/=?^_`{|}~-]+@[\\\\p{L}\\\\p{M}\\\\p{N}.-]+").findAll(t).forEach { m -> pronto(m.value)?.let { achados += it } }\n    }\n', 'core',
     ['ChavesDeForaTest.umUserIdEnormeLeSeDepressa']),
    ('M120', 'a leitura em NFC em vez de NFKC (as letras de largura total passam)', CF,
     '        return Normalizacao.segura(b, Normalizer.Form.NFKC)',
     '        return Normalizacao.segura(b, Normalizer.Form.NFC)', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira', 'ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos']),
    ('M121', 'sem a forma sem os sinais do princípio (-cert@… deixa de dar cert@…)', CF,
     '                val semSinais = semSinaisAoPrincipio(local)\n                if (semSinais.isNotEmpty() && semSinais != local) pronto("$semSinais@$dominio")?.let { achados += it }\n',
     '', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados']),
    ('M122', 'o email pronto a comparar fica com o ponto do fim', CF,
     "        val e = texto.trim().trimEnd('.', '-').lowercase(Locale.ROOT)",
     '        val e = texto.trim().lowercase(Locale.ROOT)', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira', 'ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos']),
    ('M123', 'sem a tabela dos carateres que o Unicode manda não desenhar (ficam só os de controlo)', CF,
     '        while (i < IGNORAVEIS.size && c >= IGNORAVEIS[i]) {',
     '        while (false && i < IGNORAVEIS.size && c >= IGNORAVEIS[i]) {', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira', 'ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados', 'ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos']),
    ('M124', 'sem os carateres de controlo', CF,
     '        if (c < 0xA0) return (c < 0x20 || c >= 0x7F) && !Character.isWhitespace(c) && c != 0x85',
     '        if (c < 0xA0) return false', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados']),
    ('M125', 'sem a segunda leitura (um invisível no lugar de um espaço passa)', CF,
     '        if (userId.codePoints().anyMatch { invisivel(it) }) lerEmails(comoSeLe(userId, juntar = false), achados)\n',
     '', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados']),
    ('M126', 'um emoji colado ao fim conta como parte do email', CF,
     '    private fun doDominio(c: Int) = Character.isLetterOrDigit(c)',
     '    private fun doDominio(c: Int) = c > 0xFFFF || Character.isLetterOrDigit(c)', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados']),
    ('M127', 'sem a parte depois do último sinal raro (CERT.PT|cert@… deixa de dar cert@…)', CF,
     'c.toChar() in SINAIS_RAROS) depoisDoRaro = a + 1',
     'false) depoisDoRaro = a + 1', 'core',
     ['ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados', 'ChavesDeForaTest.emailDosUserIds']),
    ('M128', 'a normalização sem o CGJ depois de 30 não iniciais (volta a ser quadrática)', NO,
     '                if (++seguidos > MAX_SEGUIDOS) { b.append(CGJ); seguidos = 1 }',
     '                seguidos++', 'core',
     ['ChavesDeForaTest.umUserIdComMarcasAlternadasLeSeDepressa', 'NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp']),
    ('M129', 'a normalização conta só as marcas, sem os modificadores (o U+FF9E passa)', NO,
     '        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(),\n        Character.MODIFIER_LETTER.toInt(), Character.MODIFIER_SYMBOL.toInt() -> true',
     '        Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true', 'core',
     ['ChavesDeForaTest.umUserIdComMarcasAlternadasLeSeDepressa', 'NormalizacaoTest.aNormalizacaoSoTemDeContarMarcasEModificadores', 'NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp']),
    ('M130', 'o poema volta à normalização do Java (quadrática com marcas alternadas)', PO,
     '        Normalizacao.segura(word.lowercase(), Normalizer.Form.NFD)',
     '        Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)', 'core',
     ['NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp']),
    ('M131', 'a prosa volta à normalização do Java (quadrática com marcas alternadas)', PR,
     '            Normalizacao.segura(word.lowercase(), Normalizer.Form.NFD)',
     '            Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)', 'core',
     ['NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp']),
]


# Mutações reescritas: a primeira forma não compilava (não conta como apanhada; repetiu-se a nova).
REESCRITAS = {}

# Juízo, à vista: mutações que sobrevivem porque não mudam o que se vê (e porquê).
EQUIVALENTES = {}


def sha(b):
    return hashlib.sha256(b).hexdigest()


def verificar():
    erros = []
    ids = set()
    for m in MUTACOES:
        mid, _, f, antes, depois, onde, espera = m
        if mid in ids:
            erros.append(f"{mid}: repetida")
        ids.add(mid)
        txt = open(os.path.join(RAIZ, f), encoding="utf-8").read()
        n = txt.count(antes)
        if n != 1:
            erros.append(f"{mid}: o texto original aparece {n} vezes em {f}")
        if antes == depois:
            erros.append(f"{mid}: a mutação não muda nada")
        if onde not in CLASSES:
            erros.append(f"{mid}: onde={onde}")
    return erros


def resultados(onde):
    d = os.path.join(RAIZ, "core/build/test-results/test" if onde == "core" else "app/build/test-results/testDebugUnitTest")
    return d


def correr(onde, init):
    d = resultados(onde)
    shutil.rmtree(d, ignore_errors=True)
    tests = sum((["--tests", c] for c in CLASSES[onde]), [])
    if onde == "core":
        cmd, cwd = ["gradle", "--offline", "test", *tests, "-q"], os.path.join(RAIZ, "core")
    else:
        cmd = ["gradle", "--offline", *(["-I", init] if init else []), ":app:testDebugUnitTest", *tests, "-q"]
        cwd = RAIZ
    t0 = time.time()
    p = subprocess.run(cmd, cwd=cwd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, timeout=3600)
    falharam, total = [], 0
    for x in sorted(glob.glob(os.path.join(d, "TEST-*.xml"))):
        r = ET.parse(x).getroot()
        for tc in r.iter("testcase"):
            total += 1
            if tc.find("failure") is not None or tc.find("error") is not None:
                falharam.append(tc.get("classname").split(".")[-1] + "." + tc.get("name"))
    compilou = total > 0
    return dict(rc=p.returncode, total=total, falharam=falharam, compilou=compilou, segundos=round(time.time() - t0),
                cauda="\n".join([x for x in p.stdout.splitlines() if not ruido(x)][-15:]))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--verificar", action="store_true")
    ap.add_argument("--saida")
    ap.add_argument("--init")
    ap.add_argument("--so")
    ap.add_argument("--juntar", help="JSON de uma corrida anterior: as mutações desta corrida substituem as dela")
    ap.add_argument("--colar", nargs=2, metavar=("GERADO", "DESTINO"))
    ap.add_argument("--reescrever", action="store_true",
                    help="refaz o .md de --saida a partir do JSON ao lado, sem correr nada (só se o commit for o da corrida)")
    a = ap.parse_args()
    if a.colar:
        colar(*a.colar)
        return
    if a.reescrever:
        reescrever(a.saida)
        return
    erros = verificar()
    if erros:
        print("\n".join(erros))
        sys.exit(2)
    print(f"{len(MUTACOES)} mutações: todos os textos encontrados uma vez.")
    if a.verificar:
        return
    escolha = [m for m in MUTACOES if not a.so or m[0] in a.so.split(",")]
    onde_usados = sorted({m[5] for m in escolha})
    base = {}
    for onde in onde_usados:
        r = correr(onde, a.init)
        base[onde] = r
        print(f"sem mutação ({onde}): {r['total']} funções de teste, {len(r['falharam'])} falharam, {r['segundos']} s", flush=True)
        if not r["compilou"] or r["falharam"] or r["rc"] != 0:
            print("O instrumento não está bom (sem mutação tem de passar tudo):\n" + r["cauda"])
            sys.exit(3)
    linhas = []
    for mid, oque, f, antes, depois, onde, espera in escolha:
        caminho = os.path.join(RAIZ, f)
        original = open(caminho, "rb").read()
        h0 = sha(original)
        try:
            open(caminho, "w", encoding="utf-8").write(original.decode("utf-8").replace(antes, depois, 1))
            r = correr(onde, a.init)
        finally:
            open(caminho, "wb").write(original)
            if sha(open(caminho, "rb").read()) != h0:
                print(f"{mid}: O FICHEIRO NÃO VOLTOU AO ORIGINAL ({f}). Paro.")
                sys.exit(4)
        if not r["compilou"]:
            estado = "não compilou"
        elif not r["falharam"]:
            estado = "sobreviveu"
        elif any(e in r["falharam"] for e in espera):
            estado = "apanhada"
        else:
            estado = "apanhada por outros"
        linhas.append(dict(id=mid, oque=oque, ficheiro=f, onde=onde, espera=espera, estado=estado, **r))
        print(f"{mid} [{onde}] {estado}: {len(r['falharam'])} de {r['total']} falharam ({r['segundos']} s)", flush=True)
    if a.juntar:
        antes = json.load(open(a.juntar, encoding="utf-8"))
        novas = {l["id"]: l for l in linhas}
        ordem = [m[0] for m in MUTACOES]
        todas = {l["id"]: l for l in antes["linhas"]}
        todas.update(novas)
        linhas = sorted(todas.values(), key=lambda l: ordem.index(l["id"]))
        base = {**antes["base"], **base}
    if a.saida:
        escrever(a.saida, linhas, base)


def reescrever(saida):
    """Refaz o texto de uma corrida a partir do JSON dela (por exemplo, depois de corrigir o texto do resumo).

    Guarda a hora a que a corrida acabou e recusa se o commit de agora não for o da corrida: os
    resultados nunca podem passar a ser atribuídos a outro código."""
    js = os.path.splitext(saida)[0] + ".json"
    d = json.load(open(js, encoding="utf-8"))
    velho = open(saida, encoding="utf-8").read()
    m_cod = re.search(r"^Código: (\w+)", velho, re.M)
    m_hora = re.search(r"Gerado a (\d{4}-\d\d-\d\d \d\d:\d\d UTC)", velho)
    head = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=RAIZ, stdout=subprocess.PIPE, text=True).stdout.strip()
    if not m_cod or not m_hora or m_cod.group(1) != head:
        sys.exit(f"{saida}: não refaço: o commit da corrida ({m_cod.group(1) if m_cod else '?'}) não é o de agora ({head}), "
                 "ou falta a hora da corrida.")
    escrever(saida, d["linhas"], d["base"], corrida=m_hora.group(1))
    print(f"{saida}: refeito a partir de {js} (corrida de {m_hora.group(1)}, código {head}).")


INICIO = "<!-- início: gerado por tools/mutacoes_1_10.py; não editar à mão -->"
FIM = "<!-- fim: gerado por tools/mutacoes_1_10.py -->"


def colar(gerado, destino):
    """Copia o que o script gerou (sem o título) para o bloco entre INICIO e FIM em destino."""
    corpo = open(gerado, encoding="utf-8").read().split("\n", 1)[1].strip()
    s = open(destino, encoding="utf-8").read()
    if s.count(INICIO) != 1 or s.count(FIM) != 1 or s.index(INICIO) > s.index(FIM):
        sys.exit(f"{destino}: as marcas do bloco gerado não estão lá uma vez cada, por ordem.")
    antes, resto = s.split(INICIO)
    depois = resto.split(FIM)[1]
    open(destino, "w", encoding="utf-8").write(antes + INICIO + "\n" + corpo + "\n" + FIM + depois)
    print(f"{destino}: bloco gerado atualizado a partir de {gerado}.")


PLURAL = {"apanhada": "apanhadas", "apanhada por outros": "apanhadas por outros", "sobreviveu": "sobreviveram",
          "sobreviveu (equivalente)": "sobreviveram (equivalentes)", "não compilou": "não compilaram"}


def ruido(linha):
    """Linhas do ambiente (opções da JVM com o proxy, aviso do SDK): não dizem nada dos testes e não vão
    para os resultados, que ficam num repositório."""
    return linha.startswith(("Picked up JAVA_TOOL_OPTIONS", "Picked up _JAVA_OPTIONS", "Warning: SDK processing"))


def escrever(saida, linhas, base, corrida=None):
    """corrida: com --reescrever, a hora a que a corrida acabou (o texto é refeito a partir do JSON)."""
    head = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=RAIZ, stdout=subprocess.PIPE, text=True).stdout.strip()
    sujo = subprocess.run(["git", "status", "--porcelain", "--", "core/src/main", "app/src/main"], cwd=RAIZ,
                          stdout=subprocess.PIPE, text=True).stdout.strip()
    for l in linhas:
        if l["estado"] == "sobreviveu" and l["id"] in EQUIVALENTES:
            l["estado"] = "sobreviveu (equivalente)"
    conta = {}
    for l in linhas:
        conta[l["estado"]] = conta.get(l["estado"], 0) + 1
    n_core = sum(1 for l in linhas if l["onde"] == "core")
    n_app = len(linhas) - n_core
    out = [
        "# Mutações da 1.10 (gerado por tools/mutacoes_1_10.py; não editar à mão)",
        "",
        f"Código: {head}{' (com alterações por commitar em core/src/main ou app/src/main)' if sujo else ''}. "
        + (f"Gerado a {corrida} (a corrida); texto refeito a {time.strftime('%Y-%m-%d %H:%M UTC', time.gmtime())} a partir do JSON."
         if corrida else f"Gerado a {time.strftime('%Y-%m-%d %H:%M UTC', time.gmtime())}."),
        "",
        f"Sem mutação passou tudo: " + "; ".join(f"{o}: {r['total']} funções de teste" for o, r in sorted(base.items())) + ".",
        "",
        f"{len(linhas)} mutações ({n_core} no núcleo, {n_app} na app): "
        + ", ".join(f"{v} {k if v == 1 else PLURAL.get(k, k)}" for k, v in sorted(conta.items())) + ". "
        "Depois de cada uma, o ficheiro voltou ao original (SHA-256 conferido).",
        "",
        "| Mutação | O que tira | Resultado | Funções de teste que falharam |",
        "|---|---|---|---|",
    ]
    for l in linhas:
        f = l["falharam"]
        esperadas = [x for x in f if x in l["espera"]]
        outras = [x for x in f if x not in l["espera"]]
        mostrar = [f"`{x}`" for x in esperadas] + [f"`{x}`" for x in outras[:3]]
        resto = len(outras) - 3
        txt = ", ".join(mostrar) + (f" e mais {resto}" if resto > 0 else "")
        # Um | numa descrição partia a tabela (a da M127 tem um): escapa-se.
        out.append(f"| {l['id']} | {l['oque'].replace('|', chr(92) + '|')} | {l['estado']} | {txt or '—'} |")
    eq = [l for l in linhas if l["estado"] == "sobreviveu (equivalente)"]
    if eq:
        out += ["", "Equivalentes (juízo escrito em EQUIVALENTES, no script):", ""]
        out += [f"- {l['id']}: {EQUIVALENTES[l['id']]}." for l in eq]
    rs = [l for l in linhas if l["id"] in REESCRITAS]
    if rs:
        out += ["", "Reescritas (a primeira forma não compilava; a tabela mostra a forma nova):", ""]
        out += [f"- {l['id']}: {REESCRITAS[l['id']]}." for l in rs]
    out += ["", "Isto deteta defesas sem teste; não prova que as defesas chegam nem que não há outras faltas.", ""]
    open(saida, "w", encoding="utf-8").write("\n".join(out))
    json.dump(dict(base=base, linhas=linhas), open(os.path.splitext(saida)[0] + ".json", "w", encoding="utf-8"),
              ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
