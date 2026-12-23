#!/usr/bin/env python3
"""
Mutações da 1.11 (controlos negativos): tira UMA defesa do NFC de cada vez, corre os testes e confirma
que o teste dessa defesa falha. Regra da casa: um ataque só conta se, sem a defesa, voltar a passar.
O mesmo funcionamento do tools/mutacoes_1_10.py (copiado; só mudam a lista, as classes e os nomes).

O que faz, por esta ordem:
  0. Lê o commit, e se o código ou os testes têm alterações por commitar, no início e no fim da
     corrida (a corrida de ensaio da 1.11 começou num commit e acabou noutro, e o texto só dizia o
     do fim).
  1. Confirma que cada mutação encontra o seu texto exatamente uma vez (senão não corre nada).
  2. Corre as classes de teste SEM mutação: têm de passar todas (o instrumento está bom).
  3. Para cada mutação: muda o ficheiro, corre as classes, lê os resultados JUnit, repõe o ficheiro
     e confirma pelo SHA-256 que voltou ao original (se não voltar, para tudo).
  4. Escreve a tabela (Markdown) e os números, contados aqui e não à mão.

Uso (a partir de reczi-cypher/):
  python3 tools/mutacoes_1_11.py --verificar          # só o passo 1
  python3 tools/mutacoes_1_11.py --saida F.md [--init espelho.init.gradle] [--so M132,M133]
  python3 tools/mutacoes_1_11.py --colar F.md AUDITORIA.md   (copia a tabela gerada para o bloco marcado)

Para a app é preciso ANDROID_HOME; --init passa um init script ao Gradle (p. ex. um espelho Maven
local para correr sem rede). Isto deteta defesas sem teste; não prova que as defesas chegam.
O manifesto e o ficheiro do AID também se estragam aqui; no APK final, a mesma prova faz-se com
tools/auditar_nfc.py --provas.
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
CN = "core/src/main/kotlin/app/reczi/pgp/core/ChaveNfc.kt"
PN = "app/src/main/kotlin/app/reczi/pgp/PartilhaNfc.kt"
MA = "app/src/main/kotlin/app/reczi/pgp/MainActivity.kt"
CS = "app/src/main/kotlin/app/reczi/pgp/ContactsScreen.kt"
KS = "app/src/main/kotlin/app/reczi/pgp/KeysScreen.kt"
ES = "app/src/main/kotlin/app/reczi/pgp/EncryptScreen.kt"
MF = "app/src/main/AndroidManifest.xml"
SX = "app/src/main/res/xml/servico_nfc.xml"

CLASSES = {
    "core": ["app.reczi.pgp.core.ChaveNfcTest"],
    # O AttackTest só com a porta da frente: desde a 1.11 vê os componentes desligados (o serviço do NFC).
    "app": ["app.reczi.pgp.NfcAppTest", "app.reczi.pgp.AttackTest.onlyTheFrontDoorIsOpen"],
}

# O que conta como código para dizer se a corrida foi feita sobre um commit limpo.
CODIGO = ["core/src", "app/src", "build.gradle.kts", "settings.gradle.kts", "core/build.gradle.kts",
          "app/build.gradle.kts", "gradle.properties"]


def git(*args):
    return subprocess.run(["git", *args], cwd=RAIZ, stdout=subprocess.PIPE, text=True).stdout.strip()


def estado_git():
    return dict(commit=git("rev-parse", "--short", "HEAD"), sujo=bool(git("status", "--porcelain", "--", *CODIGO)))

# (id, o que tira, ficheiro, texto original, texto mutado, onde, funções de teste que a devem apanhar)
MUTACOES = [
    # ---- o cartão (o telemóvel que partilha)
    ("M132", "sem partilha aberta, o cartão responde \"tudo bem\" em vez de \"não encontrado\"", CN,
     "        if (partilha == null) return NAO_ENCONTRADO.copyOf()",
     "        if (partilha == null) return OK.copyOf()", "core",
     ["ChaveNfcTest.semPartilhaAbertaOCartaoNaoDaNada"]),
    ("M133", "o cartão aceita um SELECT de qualquer AID", CN,
     "        return apdu.copyOfRange(5, 5 + n).contentEquals(AID_FIXO)",
     "        return true", "core",
     ["ChaveNfcTest.oCartaoRecusaPedidosMalFeitos", "ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos"]),
    ("M134", "o cartão não confere o Lc do SELECT", CN,
     "        if (apdu[4] != n.toByte()) return false\n",
     "", "core",
     ["ChaveNfcTest.oCartaoRecusaPedidosMalFeitos", "ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos"]),
    ("M135", "o cartão serve uma parte depois da última (e rebenta)", CN,
     "                if (n >= partilha.partes) return PARTE_ERRADA.copyOf()",
     "                if (n > partilha.partes) return PARTE_ERRADA.copyOf()", "core",
     ["ChaveNfcTest.oCartaoRecusaPedidosMalFeitos", "ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos"]),
    ("M136", "o cartão não confere o tamanho nem o Le do pedido de uma parte", CN,
     "                if (apdu.size != 5 || apdu[4] != 0x00.toByte()) return TAMANHO_ERRADO.copyOf()",
     "                if (apdu.size < 4) return TAMANHO_ERRADO.copyOf()", "core",
     ["ChaveNfcTest.oCartaoRecusaPedidosMalFeitos", "ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos"]),
    ("M137", "o cartão não confere o tamanho mínimo de um pedido (e rebenta com um vazio)", CN,
     "        if (apdu.size < 4) return TAMANHO_ERRADO.copyOf()\n",
     "", "core",
     ["ChaveNfcTest.oCartaoRecusaPedidosMalFeitos", "ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos"]),
    ("M138", "o cartão não confere P1 e P2 do SELECT", CN,
     "        if (apdu[2] != 0x04.toByte() || apdu[3] != 0x00.toByte()) return false\n",
     "", "core",
     ["ChaveNfcTest.oCartaoRecusaPedidosMalFeitos", "ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos"]),
    ("M139", "uma partilha vazia é aceite", CN,
     "            if (bytes.isEmpty() || bytes.size > MAX_BYTES) throw",
     "            if (bytes.size > MAX_BYTES) throw", "core",
     ["ChaveNfcTest.osTamanhosNaFronteiraDasPartes"]),
    ("M140", "uma partilha maior do que o QR é aceite", CN,
     "            if (bytes.isEmpty() || bytes.size > MAX_BYTES) throw",
     "            if (bytes.isEmpty() || bytes.size > MAX_BYTES + 1) throw", "core",
     ["ChaveNfcTest.osTamanhosNaFronteiraDasPartes"]),
    # ---- o leitor (o telemóvel que lê)
    ("M141", "o leitor aceita um cabeçalho de tamanho errado", CN,
     "        if (cabecalho.size != CABECALHO) throw PgpError(NAO_PERCEBO)",
     "        if (cabecalho.size < CABECALHO) throw PgpError(NAO_PERCEBO)", "core",
     ["ChaveNfcTest.oLeitorDesconfiaDoCartao"]),
    ("M142", "o leitor não confere a versão", CN,
     "        if (cabecalho[0] != VERSAO) throw PgpError(",
     "        if (false) throw PgpError(", "core",
     ["ChaveNfcTest.oLeitorDesconfiaDoCartao"]),
    ("M143", "o leitor aceita um tamanho acima do máximo (e pede as partes que o cartão quiser)", CN,
     "        if (tamanho <= 0 || tamanho > MAX_BYTES) throw PgpError(",
     "        if (tamanho <= 0) throw PgpError(", "core",
     ["ChaveNfcTest.oLeitorDesconfiaDoCartao"]),
    ("M144", "o leitor não confere o tamanho de cada parte", CN,
     "            if (parte.size != minOf(PARTE, tamanho - n * PARTE)) throw",
     "            if (parte.size > PARTE) throw", "core",
     ["ChaveNfcTest.oLeitorDesconfiaDoCartao"]),
    ("M145", "o leitor não confere a soma de controlo (SHA-256)", CN,
     "        if (!MessageDigest.isEqual(MessageDigest.getInstance(\"SHA-256\").digest(bytes), soma)) {",
     "        if (false) {", "core",
     ["ChaveNfcTest.oLeitorDesconfiaDoCartao", "ChaveNfcTest.umCartaoHostilNaoPrendeOLeitor"]),
    ("M146", "o leitor não tem prazo (um cartão lento prende-o)", CN,
     "            if (relogio() - inicio > PRAZO_MS * 1_000_000) throw",
     "            if (false) throw", "core",
     ["ChaveNfcTest.umCartaoLentoNaoPrendeOLeitor"]),
    ("M147", "uma ligação perdida rebenta em vez de se explicar", CN,
     "            } catch (e: IOException) {",
     "            } catch (e: UnsupportedOperationException) {", "core",
     ["ChaveNfcTest.oLeitorDesconfiaDoCartao"]),
    ("M148", "o AID muda (o formato publicado)", CN,
     '    const val AID_HEX = "F0CA9FC9956691"',
     '    const val AID_HEX = "F0CA9FC9956692"', "core",
     ["ChaveNfcTest.oFormatoEstaFixado"]),
    # ---- a app: o serviço e a partilha
    ("M149", "fechar a partilha não apaga a chave (o serviço continua a responder)", PN,
     "        atual = null\n        servico(ctx, ligado = false)",
     "        servico(ctx, ligado = false)", "app",
     ["NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto", "NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha"]),
    ("M150", "fechar a partilha não desliga o serviço", PN,
     "        atual = null\n        servico(ctx, ligado = false)",
     "        atual = null", "app",
     ["NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto", "NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha",
      "NfcAppTest.seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir"]),
    ("M151", "o serviço vem ligado no manifesto", MF,
     '            android:enabled="false"',
     '            android:enabled="true"', "app",
     ["NfcAppTest.oServicoEstaDeclaradoComoDeve", "AttackTest.onlyTheFrontDoorIsOpen"]),
    ("M152", "qualquer app se pode ligar ao serviço (sem BIND_NFC_SERVICE)", MF,
     '            android:exported="true"\n            android:permission="android.permission.BIND_NFC_SERVICE">',
     '            android:exported="true">', "app",
     ["NfcAppTest.oServicoEstaDeclaradoComoDeve", "AttackTest.onlyTheFrontDoorIsOpen"]),
    ("M153", "o serviço responde com o telemóvel bloqueado", SX,
     '    android:requireDeviceUnlock="true"',
     '    android:requireDeviceUnlock="false"', "app",
     ["NfcAppTest.oServicoEstaDeclaradoComoDeve"]),
    ("M154", "o AID do manifesto deixa de ser o do protocolo", SX,
     '        <aid-filter android:name="F0CA9FC9956691" />',
     '        <aid-filter android:name="F0CA9FC9956692" />', "app",
     ["NfcAppTest.oServicoEstaDeclaradoComoDeve"]),
    ("M155", "sair da app não fecha a partilha nem o modo de leitor", MA,
     "        fecharNfc()\n        super.onPause()",
     "        super.onPause()", "app",
     ["NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha", "NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto"]),
    ("M156", "voltar atrás no ecrã de partilha não a fecha", MA,
     "            .setOnDismissListener { if (este != null && nfcPartilha === este) fecharNfc() }",
     "            .setOnDismissListener { }", "app",
     ["NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha"]),
    ("M157", "voltar atrás no ecrã de leitura não desliga o modo de leitor", MA,
     "            .setOnDismissListener { if (este != null && nfcLeitura === este) fecharNfc() }",
     "            .setOnDismissListener { }", "app",
     ["NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto"]),
    ("M158", "ao abrir, a app não desliga um serviço que ficou ligado de uma queda", MA,
     "        PartilhaNfc.fechar(this)\n        pendingOpen",
     "        pendingOpen", "app",
     ["NfcAppTest.seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir"]),
    ("M159", "fechar não tira a preferência do serviço", MA,
     "            NfcAdapter.getDefaultAdapter(this)?.let { nfc -> runCatching { CardEmulation.getInstance(nfc).unsetPreferredService(this) } }\n",
     "", "app",
     ["NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto", "NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha"]),
    # ---- a app: ler
    ("M160", "fechar não desliga o modo de leitor", MA,
     "            NfcAdapter.getDefaultAdapter(this)?.let { nfc -> runCatching { nfc.disableReaderMode(this) } }\n",
     "", "app",
     ["NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto"]),
    ("M161", "uma chave que chega depois de cancelar entra na mesma", MA,
     "        if (nfcLeitura == null) return\n",
     "", "app",
     ["NfcAppTest.umaChaveQueChegaDepoisDeCancelarNaoEntra"]),
    ("M162", "a chave lida entra por um atalho, sem os avisos nem a verificação", MA,
     "        show(TAB_CONTACTS)\n        contacts.importPublic(chave)",
     "        show(TAB_CONTACTS)\n        change(\"…\", { vault.importContacts(Pgp.parseCertificates(chave)) })", "app",
     ["NfcAppTest.aChaveLidaEntraPeloCaminhoDeSempreComOsAvisos"]),
    # ---- a app: sem NFC
    ("M163", "o botão de partilhar aparece num telemóvel que não faz de cartão", KS,
     "        if (a.podePartilharPorNfc()) {",
     "        if (true) {", "app",
     ["NfcAppTest.semNfcOsBotoesNaoAparecem", "NfcAppTest.comNfcMasSemFazerDeCartaoSoLe"]),
    ("M164", "o botão de ler aparece num telemóvel sem NFC", CS,
     "        if (a.temNfc()) col.addView(",
     "        if (true) col.addView(", "app",
     ["NfcAppTest.semNfcOsBotoesNaoAparecem"]),
    ("M165", "com o NFC desligado, abre-se a partilha na mesma (sem dizer como o ligar)", MA,
     "            !nfc.isEnabled -> confirm(",
     "            false -> confirm(", "app",
     ["NfcAppTest.comONfcDesligadoDizComoLigar"]),
    # ---- a defesa contra um relé (uma defesa antiga, que não tinha teste)
    ("M166", "Escrever oferece contactos por verificar (uma chave trocada por um relé serviria logo)", ES,
     "        val verified = a.snap.contacts.filter { it.verified }.sortedBy { it.info.userId.lowercase() }",
     "        val verified = a.snap.contacts.sortedBy { it.info.userId.lowercase() }", "app",
     ["NfcAppTest.umaChaveLidaPorNfcSoServeParaEncriptarDepoisDeVerificada"]),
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
    inicio = estado_git()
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
        fim = estado_git()
        g = dict(inicio=inicio, fim=fim, juntou=bool(a.juntar),
                 diferencas=inicio["commit"] != fim["commit"] and bool(git("diff", "--name-only", inicio["commit"], fim["commit"], "--", *CODIGO)))
        escrever(a.saida, linhas, base, git_info=g)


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
    escrever(saida, d["linhas"], d["base"], corrida=m_hora.group(1), git_info=d.get("git"))
    print(f"{saida}: refeito a partir de {js} (corrida de {m_hora.group(1)}, código {head}).")


INICIO = "<!-- início: gerado por tools/mutacoes_1_11.py; não editar à mão -->"
FIM = "<!-- fim: gerado por tools/mutacoes_1_11.py -->"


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


def escrever(saida, linhas, base, corrida=None, git_info=None):
    """corrida: com --reescrever, a hora a que a corrida acabou (o texto é refeito a partir do JSON).
    git_info: o commit e o estado do código no início e no fim da corrida."""
    if git_info is None:  # um JSON de antes de haver estes dados: só se sabe o de agora
        agora = estado_git()
        git_info = dict(inicio=agora, fim=agora, juntou=False, diferencas=False)
    h0, h1 = git_info["inicio"]["commit"], git_info["fim"]["commit"]
    codigo = f"Código: {h1}" if h0 == h1 else (
        f"Código: começou em {h0} e acabou em {h1}, "
        + ("COM diferenças no código entre os dois" if git_info["diferencas"] else "sem diferenças no código entre os dois"))
    if git_info["inicio"]["sujo"] or git_info["fim"]["sujo"]:
        codigo += " (com alterações por commitar no código ou nos testes)"
    if git_info.get("juntou"):
        codigo += "; juntou mutações de outra corrida (ver o JSON)"
    for l in linhas:
        if l["estado"] == "sobreviveu" and l["id"] in EQUIVALENTES:
            l["estado"] = "sobreviveu (equivalente)"
    conta = {}
    for l in linhas:
        conta[l["estado"]] = conta.get(l["estado"], 0) + 1
    n_core = sum(1 for l in linhas if l["onde"] == "core")
    n_app = len(linhas) - n_core
    out = [
        "# Mutações da 1.11 (gerado por tools/mutacoes_1_11.py; não editar à mão)",
        "",
        f"{codigo}. "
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
        # Um | numa descrição partia a tabela (a da M127, na 1.10, tinha um): escapa-se.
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
    json.dump(dict(git=git_info, base=base, linhas=linhas), open(os.path.splitext(saida)[0] + ".json", "w", encoding="utf-8"),
              ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
