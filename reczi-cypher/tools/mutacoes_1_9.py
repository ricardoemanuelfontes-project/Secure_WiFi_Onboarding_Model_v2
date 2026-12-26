#!/usr/bin/env python3
"""
Mutações da 1.9 (controlos negativos): tira UMA defesa de cada vez, corre os testes e confirma que
o teste dessa defesa falha. Regra da casa: um ataque só conta se, sem a defesa, voltar a passar.

O que faz, por esta ordem:
  1. Confirma que cada mutação encontra o seu texto exatamente uma vez (senão não corre nada).
  2. Corre as classes de teste SEM mutação: têm de passar todas (o instrumento está bom).
  3. Para cada mutação: muda o ficheiro, corre as classes, lê os resultados JUnit, repõe o ficheiro
     e confirma pelo SHA-256 que voltou ao original (se não voltar, para tudo).
  4. Escreve a tabela (Markdown) e os números, contados aqui e não à mão.

Uso (a partir de reczi-cypher/):
  python3 tools/mutacoes_1_9.py --verificar          # só o passo 1
  python3 tools/mutacoes_1_9.py --saida F.md [--init espelho.init.gradle] [--so M64,M65]
  python3 tools/mutacoes_1_9.py --colar F.md AUDITORIA.md   (copia a tabela gerada para o bloco marcado)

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
CP = "core/src/main/kotlin/app/reczi/pgp/core/ConversaPrivada.kt"
PG = "core/src/main/kotlin/app/reczi/pgp/core/Pgp.kt"
VA = "core/src/main/kotlin/app/reczi/pgp/core/Vault.kt"
DS = "app/src/main/kotlin/app/reczi/pgp/DecryptScreen.kt"
ES = "app/src/main/kotlin/app/reczi/pgp/EncryptScreen.kt"
MA = "app/src/main/kotlin/app/reczi/pgp/MainActivity.kt"

CLASSES = {
    "core": ["app.reczi.pgp.core.ConversaV2Test", "app.reczi.pgp.core.ConversaPrivadaTest"],
    "app": ["app.reczi.pgp.ConversaPrivadaAppTest", "app.reczi.pgp.SecureStoreTest"],
}

# (id, o que tira, ficheiro, texto original, texto mutado, onde, funções de teste que a devem apanhar)
MUTACOES = [
    ("M64", "o começo sem es nem ss (só o código e a chave nova)", CP,
     'val k = hkdf(ePub + es + ss, ck, "Reczi conversa v2 / começo", 64)',
     'val k = hkdf(ePub, ck, "Reczi conversa v2 / começo", 64)', "core",
     ["ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotReadTheStart"]),
    ("M65", "o começo sem ss", CP,
     'val k = hkdf(ePub + es + ss, ck, "Reczi conversa v2 / começo", 64)',
     'val k = hkdf(ePub + es, ck, "Reczi conversa v2 / começo", 64)', "core",
     ["ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotPoseAsAna"]),
    ("M80", "o começo sem es", CP,
     'val k = hkdf(ePub + es + ss, ck, "Reczi conversa v2 / começo", 64)',
     'val k = hkdf(ePub + ss, ck, "Reczi conversa v2 / começo", 64)', "core",
     ["ConversaV2Test.v2_anasKeyAndTheCodeLaterDoNotOpenHerStart"]),
    ("M66", "o psk sem o código", CP,
     'return hkdf(pairSecret, h, "Reczi conversa v2 / psk", 32)',
     'return hkdf(ByteArray(32), h, "Reczi conversa v2 / psk", 32)', "core",
     ["ConversaV2Test.v2_ruisKeyWithoutTheCodeReadsNothing"]),
    ("M67", "a primeira resposta sem se", CP,
     'val k = hkdf(ee + se, rk, "Reczi conversa v2 / resposta", 64)',
     'val k = hkdf(ee, rk, "Reczi conversa v2 / resposta", 64)', "core",
     ["ConversaV2Test.v2_aCopyOfAnasStateWithoutHerKeyCannotReadTheFirstReply"]),
    ("M68", "a primeira resposta sem ee", CP,
     'val k = hkdf(ee + se, rk, "Reczi conversa v2 / resposta", 64)',
     'val k = hkdf(se, rk, "Reczi conversa v2 / resposta", 64)', "core",
     ["ConversaV2Test.v2_bothPgpKeysLaterDoNotOpenTheFirstReply"]),
    ("M69", "com a fixação, um começo da versão 1 abre na mesma", CP,
     "            if (!novasV1) throw ComecoAntigo()",
     "            if (false && !novasV1) throw ComecoAntigo()", "core",
     ["ConversaV2Test.v2_afterV2AV1StartIsRefused",
      "ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message"]),
    ("M70", "as chaves saltadas nunca saem (sem prazo)", CP,
     "    fun purge(s: Estado, agora: Long = relogio()): Boolean {\n        var changed = false",
     "    fun purge(s: Estado, agora: Long = relogio()): Boolean {\n        if (true) return false\n        var changed = false", "core",
     ["ConversaV2Test.skippedKeysExpireAfterSevenDays",
      "ConversaV2Test.throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays"]),
    ("M71", "uma data no futuro fica (o relógio para trás estica o prazo)", CP,
     "            if (sk.quando > agora) { sk.quando = agora; changed = true }\n",
     "", "core",
     ["ConversaV2Test.aClockThatWentBackDoesNotKeepKeysForever"]),
    ("M76", "dois começos ao mesmo tempo, v1 e v2: decide a chave menor (à sorte)", CP,
     "keep.mine && !keep.confirmed -> if (v != keep.versao) v == 1 else compare(dh, keep.start) < 0",
     "keep.mine && !keep.confirmed -> compare(dh, keep.start) < 0", "core",
     ["ConversaV2Test.v2_aV1AndAV2StartAtTheSameTimeEndInTheV1One"]),
    ("M77", "uma mensagem minha de volta é tratada como começo (pede a palavra-passe)", CP,
     "            return null\n        }\n        if (keep != null && keep.versao == v) {",
     "        }\n        if (keep != null && keep.versao == v) {", "core",
     ["ConversaV2Test.v2_reopeningOrMyOwnMessagesDoNotAskForTheKey"]),
    ("M81", "reabrir uma mensagem de uma corrente conhecida é tratado como começo", CP,
     "        if (keep != null && (keep.dhr?.contentEquals(dh) == true || keep.skipped.keys.any { it.startsWith(hex(dh) + \":\") })) return null\n",
     "", "core",
     ["ConversaV2Test.v2_reopeningOrMyOwnMessagesDoNotAskForTheKey"]),
    ("M89", "a primeira resposta sem a chave estática não pede a palavra-passe", CP,
     "            if (novaCorrente && s.estatica != null && estaticas == null) throw PrecisaDaChave()",
     "            // (sem pedir a chave)", "core",
     ["ConversaPrivadaTest.throughTheVault"]),
    ("M72", "a chave privada da subchave não é conferida com a pública", PG,
     "                if (!java.security.MessageDigest.isEqual(x.generatePublicKey().encoded, expected)) continue",
     "                // (sem conferir)", "core",
     ["ConversaV2Test.aPgpKeyWithTheWrongPrivatePartIsNotUsed"]),
    ("M75", "uma chave com a primária revogada ainda serve para a versão 2", PG,
     "        if (!runCatching { info.isUsableForEncryption }.getOrDefault(false)) return emptyList()",
     "        // (sem ver a revogação da primária)", "core",
     ["ConversaV2Test.x25519KeysComeFromThePgpEncryptionSubkey",
      "ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1"]),
    ("M88", "sem apanhar o KeyIntegrityException da PGPainless", PG,
     "                } catch (e: org.pgpainless.exception.KeyIntegrityException) {\n"
     "                    continue // a PGPainless também confere a chave, se a política o pedir: esta não serve\n"
     "                }\n",
     "                }\n", "core",
     ["ConversaV2Test.withPgpainlessKeyValidationOnTheWrongPrivatePartIsSkippedToo"]),
    ("M73", "um estado da 1.8 não é regravado na primeira leitura", VA,
     "if (ConversaPrivada.purge(estado, agora) || ConversaPrivada.Estado.antigo(bytes)) save(name, estado.encode())",
     "if (ConversaPrivada.purge(estado, agora)) save(name, estado.encode())", "core",
     ["ConversaV2Test.throughTheVault_anOldStateIsRewrittenAtTheFirstRead"]),
    ("M74", "o cofre não guarda a fixação", VA,
     "        if (aberta.versao == 2 && !pinned) save(CHAT2 + par.contact, byteArrayOf(2))\n",
     "", "core",
     ["ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message"]),
    ("M78", 'a fixação com o nome "chatv2-" (que a app recusa)', VA,
     '        private const val CHAT2 = "chatfixa-"',
     '        private const val CHAT2 = "chatv2-"', "core",
     ["ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message",
      "ConversaPrivadaTest.throughTheVault"]),
    ("M79", "a fixação depois do estado (a ordem antiga)", VA,
     "        if (aberta.versao == 2 && !pinned) save(CHAT2 + par.contact, byteArrayOf(2))\n"
     "        save(CHAT + par.contact, aberta.estado.encode())\n",
     "        save(CHAT + par.contact, aberta.estado.encode())\n"
     "        if (aberta.versao == 2 && !pinned) save(CHAT2 + par.contact, byteArrayOf(2))\n", "core",
     ["ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage"]),
    ("M82", "fixado e sem versão 2 possível, começa na versão 1", VA,
     "                if (pinned(contact)) {",
     "                if (false && pinned(contact)) {", "core",
     ["ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1"]),
    ("M83", "uma conversa da versão 1 que eu comecei não passa à versão 2", VA,
     "val estado = chatState(contact, secret, agora)?.takeUnless { it.versao == 1 && it.mine && v2 }",
     "val estado = chatState(contact, secret, agora)", "core",
     ["ConversaV2Test.barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt"]),
    ("M84", "o MemoryStore aceita nomes que a app recusa", VA,
     '        require(Store.NAME.matches(name)) { "nome inválido" } // como a app (ver Store.NAME)\n',
     "", "core",
     ["ConversaV2Test.barrier_theTestStoreRefusesNamesTheAppRefuses"]),
    ("M90", "um começo de quem tem a chave guardada inválida diz \"já foi aberta\"", VA,
     "            if (opened.msg[0].toInt() == 2 && estaticas != null && estaticas.dele.isEmpty()) {",
     "            if (false) {", "core",
     ["ConversaV2Test.throughTheVault_aStartFromAContactWhoseStoredKeyNoLongerServesSaysWhy"]),
    ("M85", "Ler não repete com a palavra-passe (a mensagem da versão 2 não abre)", DS,
     'a.workChat("A verificar…", { pp -> if (fromFile) null else a.vault.chatReceive(msg, pp) }) { chatMsg ->',
     'a.workChat("A verificar…", { _ -> if (fromFile) null else a.vault.chatReceive(msg, null) }) { chatMsg ->', "app",
     ["ConversaPrivadaAppTest.receiveOnceAndReplyInTheConversation"]),
    ("M87", "Escrever ignora a palavra-passe (não começa na versão 2)", ES,
     "Disguise.Style.Cancioneiro else Disguise.Style.Code, reply, pp) to",
     "Disguise.Style.Cancioneiro else Disguise.Style.Code, reply, null) to", "app",
     ["ConversaPrivadaAppTest.startingAConversationAsksForThePassphraseOnce"]),
    ("M86", "sem a limpeza das saltadas ao abrir a app", MA,
     "                    runCatching { vault.purgeChats() }\n",
     "", "app",
     ["ConversaPrivadaAppTest.oldSkippedKeysLeaveTheVaultWhenTheAppOpens"]),
]


# Mutações reescritas: a primeira forma não compilava (não conta como apanhada; repetiu-se a nova).
REESCRITAS = {
    "M77": "a primeira forma (`if (false && …)`) não compilava: o Kotlin não faz smart cast do `keep` "
           "depois de um `false &&`; reescrita a tirar o `return null`",
    "M81": "a mesma razão; reescrita a tirar a linha inteira",
}

# Juízo, à vista: mutações que sobrevivem porque não mudam o que se vê (e porquê).
EQUIVALENTES = {
    "M89": "a linha só pede a palavra-passe mais cedo. Sem ela, o advance recusa sozinho a primeira resposta "
           "sem a chave estática (error(\"falta a chave estática\")), e o acceptV2 a seguir lança \"precisa da "
           "chave\" na mesma; a única diferença é uma mensagem forjada com a chave de um começo já visto, que "
           "passa a ser recusada sem pedir a palavra-passe",
}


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


INICIO = "<!-- início: gerado por tools/mutacoes_1_9.py; não editar à mão -->"
FIM = "<!-- fim: gerado por tools/mutacoes_1_9.py -->"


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
        "# Mutações da 1.9 (gerado por tools/mutacoes_1_9.py; não editar à mão)",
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
        out.append(f"| {l['id']} | {l['oque']} | {l['estado']} | {txt or '—'} |")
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
