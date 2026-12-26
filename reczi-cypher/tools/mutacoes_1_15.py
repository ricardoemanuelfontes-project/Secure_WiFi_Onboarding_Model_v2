#!/usr/bin/env python3
"""
Mutações da 1.15 (controlos negativos): tira UMA defesa de cada vez, corre o teste que lhe está destinado e
confirma que falha. Um teste que passa sem a defesa não prova nada.

  python3 tools/mutacoes_1_15.py [--init arranque.init.gradle] [--so M03,M07]

Muda os ficheiros no sítio e repõe-nos a seguir (confere o SHA-256), por isso corre-o numa cópia do projeto.
Precisa do ANDROID_HOME. Escreve a tabela em Markdown; sai com o número das que sobreviveram.
"""
import argparse
import glob
import hashlib
import os
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CP = "core/src/main/kotlin/app/reczi/pgp/core/ConversaPrivada.kt"
VA = "core/src/main/kotlin/app/reczi/pgp/core/Vault.kt"
A = "app/src/main/kotlin/app/reczi/pgp/"
P, Q, T = "PrazoTest.", "PrazoAppTest.", "AttackTest."
# (nome, o que se estraga, [(ficheiro, antes, depois)...], módulo, teste que tem de falhar)
MUTACOES = [
    ("M01", "o prazo sem autenticação nem chaves próprias", [
        (CP, 'val prazo = if (versao and PRAZO != 0) " com prazo" else ""', 'val prazo = ""'),
        (CP, "AEADParameters(KeyParameter(key), 128, ByteArray(12), ad)", "AEADParameters(KeyParameter(key), 128, ByteArray(12), ad.clone().also { it[0] = (it[0].toInt() and PRAZO.inv()).toByte() })"),
    ], "core", P + "nobodyInTheMiddleAddsOrRemovesTheDeadline"),
    ("M02", "o cofre entrega o texto fora do prazo", [(VA, 'if (passou) "" else aberta.texto', "aberta.texto")], "core", P + "afterTheDeadlineTheVaultKeepsTheTextAndTheKeyIsGone"),
    ("M03", "no minuto em que o prazo acaba, ainda abre", [(VA, "agora >= aberta.ate", "agora > aberta.ate")], "core", P + "afterTheDeadlineTheVaultKeepsTheTextAndTheKeyIsGone"),
    ("M04", "fora do prazo, a chave da mensagem fica guardada", [(VA, "        save(CHAT + par.contact, aberta.estado.encode())\n", "        if (aberta.ate == null || agora < aberta.ate) save(CHAT + par.contact, aberta.estado.encode())\n")], "core", P + "afterTheDeadlineTheVaultKeepsTheTextAndTheKeyIsGone"),
    ("M05", "o prazo perde-se numa mensagem que chega fora de ordem", [(CP, "atrasada = true, versao = v, ate = t.ate", "atrasada = true, versao = v")], "core", P + "theDeadlineComesBackWithTheText"),
    ("M06", "o visor sem processo isolado", [("app/src/main/AndroidManifest.xml", 'android:isolatedProcess="true"', 'android:isolatedProcess="false"')], "app", T + "onlyTheFrontDoorIsOpen"),
    ("M07", "o visor aberto a outras apps", [("app/src/main/AndroidManifest.xml", 'android:name=".ServicoVisor"\n            android:exported="false"', 'android:name=".ServicoVisor"\n            android:exported="true"')], "app", T + "onlyTheFrontDoorIsOpen"),
    ("M08", "a resposta do processo isolado sem limites", [(A + "Visor.kt", "if (paginas !in 1..MAX_PAGINAS || w !in 1..LADO || h !in 1..LADO)", "if (false)")], "app", Q + "theDecoderRunsInAnIsolatedProcessAndItsAnswerIsChecked"),
    ("M09", "sair do visor não apaga o ficheiro", [(A + "MainActivity.kt", "if (i != TAB_VIEWER) visor.clearSensitive()", "")], "app", Q + "aTextFileIsShownInsideTheAppAndWipedOnLeaving"),
    ("M10", "o texto do ficheiro imita a assinatura sem aviso", [(A + "Visor.kt", "a.signatureText(r.copy(text = escrito))", "a.signatureText(r)")], "app", Q + "aTextFileIsShownInsideTheAppAndWipedOnLeaving"),
    ("M11", "um ficheiro sem limite de tamanho", [(A + "Visor.kt", "if (n > limite - tamanho) throw", "if (false) throw")], "app", Q + "theBytesDecideWhatAFileIsAndTooBigIsRefused"),
    ("M12", "um ficheiro que não é imagem vai na mesma ao descodificador", [(A + "Visor.kt", "b[it] in 0..31 && b[it].toInt() !in TEXTO_CONTROLO } -> Tipo.OUTRO", "b[it] in 0..31 && b[it].toInt() !in TEXTO_CONTROLO } -> Tipo.IMAGEM")], "app", Q + "picturesAndPdfGoToTheIsolatedProcessPageByPage"),
    ("M13", "o que está aberto não sai do ecrã", [(A + "MainActivity.kt", "val limite = ecraSegundos() * 1000L", "val limite = 0L")], "app", Q + "whatIsOpenLeavesTheScreenButADraftStays"),
    ("M14", "uma nota já mexida também sai", [(A + "NotesScreen.kt", "editing != null && !mexida", "editing != null")], "app", Q + "whatIsOpenLeavesTheScreenButADraftStays"),
    ("M15", "o prazo que acaba com a mensagem aberta não a tira do ecrã", [(A + "MainActivity.kt", "if (dec.aberto && faltaPrazo() <= 0)", "if (false)")], "app", Q + "aChatMessageWithADeadline"),
]


def corre(modulo, testes, init):
    """Corre só [testes] e devolve {teste: falhou}, ou None se nem compilou."""
    tarefa, pasta = (":core:test", "core/build/test-results/test") if modulo == "core" else (":app:testDebugUnitTest", "app/build/test-results/testDebugUnitTest")
    for f in glob.glob(f"{RAIZ}/{pasta}/TEST-*.xml"):
        os.remove(f)
    cmd = ["./gradlew", "-q", *(["--init-script", init] if init else []), tarefa, "--max-workers=2"]
    for t in sorted(set(testes)):
        cmd += ["--tests", f"*{t}"]
    subprocess.run(cmd, cwd=RAIZ, capture_output=True, text=True, timeout=600)
    r = {}
    for f in glob.glob(f"{RAIZ}/{pasta}/TEST-*.xml"):
        raiz = ET.parse(f).getroot()
        for c in raiz.findall("testcase"):
            r[raiz.get("name").split(".")[-1] + "." + c.get("name")] = c.find("failure") is not None or c.find("error") is not None
    return r or None


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--init")
    ap.add_argument("--so", help="só estas, separadas por vírgulas")
    a = ap.parse_args()
    lista = [m for m in MUTACOES if not a.so or m[0] in a.so.split(",")]
    texto = {f: open(f"{RAIZ}/{f}", encoding="utf-8").read() for m in lista for f, _, _ in m[2]}
    for nome, _, trocas, _, _ in lista:
        for f, antes, _ in trocas:
            if texto[f].count(antes) != 1:
                sys.exit(f"{nome}: o texto a estragar aparece {texto[f].count(antes)} vezes em {f}")
    for modulo in ("core", "app"):
        testes = [m[4] for m in lista if m[3] == modulo]
        r = corre(modulo, testes, a.init) if testes else {}
        if r is None or any(r.get(t, True) for t in testes):
            sys.exit(f"sem estragos, os testes de {modulo} tinham de passar: {r}")
    print("| Mutação | O que se estragou | Teste | Resultado |\n|---|---|---|---|", flush=True)
    vivas = 0
    for nome, que, trocas, modulo, teste in lista:
        t0 = time.time()
        try:
            for f in {f for f, _, _ in trocas}:
                novo = texto[f]
                for g, antes, depois in trocas:
                    novo = novo.replace(antes, depois) if g == f else novo
                open(f"{RAIZ}/{f}", "w", encoding="utf-8").write(novo)
            r = corre(modulo, [teste], a.init)
        finally:
            for f in {f for f, _, _ in trocas}:
                open(f"{RAIZ}/{f}", "w", encoding="utf-8").write(texto[f])
                assert hashlib.sha256(open(f"{RAIZ}/{f}", "rb").read()).digest() == hashlib.sha256(texto[f].encode()).digest()
        falhou = None if r is None else r.get(teste)
        vivas += falhou is not True
        estado = {True: "apanhada", False: "**sobreviveu**", None: "**não compilou**"}[falhou]
        print(f"| {nome} | {que} | `{teste}` | {estado} ({time.time() - t0:.0f} s) |", flush=True)
    print(f"\n{len(lista)} mutações, {len(lista) - vivas} apanhadas, {vivas} por apanhar.")
    return vivas


if __name__ == "__main__":
    sys.exit(main())
