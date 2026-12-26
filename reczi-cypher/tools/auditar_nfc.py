#!/usr/bin/env python3
"""Auditoria dos serviços do APK, do lado de quem o descarrega: o do NFC (1.11) e o visor de ficheiros (1.15).

    python3 -I tools/auditar_nfc.py APP.apk AAPT2            # confere o APK
    python3 -I tools/auditar_nfc.py --provas APP.apk AAPT2   # e prova que cada verificação apanha o defeito

Chamado pelo auditar-apk.sh. No do NFC segue a cadeia como o Android a segue: o <service> do manifesto,
a meta-data host_apdu_service, o id do recurso, o ficheiro na tabela de recursos (no APK de release
o caminho vem encurtado, p. ex. res/3W.xml) e, nesse ficheiro, o AID e as condições. O visor, que abre
fotografias e PDF de fora, tem de estar fechado às outras apps e correr num processo isolado.

Sai com o número de verificações que falharam (0 = tudo bem).
"""
import re
import subprocess
import sys

ANDROID = "http://schemas.android.com/apk/res/android"
SERVICO = "app.reczi.pgp.ServicoNfc"
VISOR = "app.reczi.pgp.ServicoVisor"
ACAO = "android.nfc.cardemulation.action.HOST_APDU_SERVICE"
META = "android.nfc.cardemulation.host_apdu_service"
# O AID fixado (o mesmo de ChaveNfc.AID_HEX, conferido no ChaveNfcTest e no NfcAppTest).
AID = "F0CA9FC9956691"


class No:
    def __init__(self, nome):
        self.nome, self.attrs, self.filhos = nome, {}, []

    def todos(self, nome):
        """Todos os descendentes com este nome, a qualquer profundidade."""
        out = []
        for f in self.filhos:
            if f.nome == nome:
                out.append(f)
            out.extend(f.todos(nome))
        return out


def arvore(dump):
    """Lê o `aapt2 dump xmltree`: a profundidade vem da indentação."""
    raiz = No("#raiz")
    pilha = [(-1, raiz)]
    for linha in dump.splitlines():
        m = re.match(r"( *)([NEA]): (.*)$", linha)
        if not m:
            continue
        nivel, tipo, resto = len(m.group(1)), m.group(2), m.group(3)
        if tipo == "E":
            while pilha[-1][0] >= nivel:
                pilha.pop()
            no = No(re.match(r"(\S+)", resto).group(1))
            pilha[-1][1].filhos.append(no)
            pilha.append((nivel, no))
        elif tipo == "A":
            a = re.match(r"(?:(\S+?):)?([A-Za-z_]+)(?:\(0x[0-9a-f]+\))?=(.*)$", resto)
            if not a:
                continue
            ns, nome, valor = a.group(1), a.group(2), a.group(3)
            if ns == ANDROID:
                nome = "android:" + nome
            s = re.match(r'"((?:[^"\\]|\\.)*)"', valor)
            pilha[-1][1].attrs[nome] = s.group(1) if s else valor.strip()
    return raiz


def ficheiro_do_recurso(recursos, rid):
    """O caminho do ficheiro do recurso `rid` (p. ex. 0x7f060001) no `aapt2 dump resources`."""
    caminhos, dentro = [], False
    for linha in recursos.splitlines():
        m = re.match(r"\s*resource (0x[0-9a-f]+) ", linha)
        if m:
            dentro = m.group(1) == rid
            continue
        if dentro:
            f = re.search(r"\(file\) (\S+) type=XML", linha)
            if f:
                caminhos.append(f.group(1))
    return caminhos


def verificar(manifesto, recursos, xml_de, saida=print):
    """As verificações; devolve o número das que falharam. `xml_de(caminho)` dá o dump desse ficheiro."""
    falhas = 0

    def check(descricao, bom):
        nonlocal falhas
        saida(("  ok    " if bom else "  FALHA ") + descricao)
        if not bom:
            falhas += 1
        return bom

    m = arvore(manifesto)
    servicos = m.todos("service")
    if not check("há só dois serviços, o do NFC e o visor", sorted(s.attrs.get("android:name", "") for s in servicos) == [SERVICO, VISOR]):
        return falhas  # a cadeia partiu-se: o check acima já contou a falha
    s, v = sorted(servicos, key=lambda x: x.attrs["android:name"])
    check("o visor corre num processo isolado (isolatedProcess=true)", v.attrs.get("android:isolatedProcess") == "true")
    check("o visor está fechado às outras apps (exported=false, sem filtros)", v.attrs.get("android:exported") == "false" and not v.filhos)
    check("o do NFC: só o sistema se pode ligar a ele (BIND_NFC_SERVICE)", s.attrs.get("android:permission") == "android.permission.BIND_NFC_SERVICE")
    check("o do NFC: vem desligado (android:enabled=false); a app liga-o só com o ecrã de partilha aberto", s.attrs.get("android:enabled") == "false")
    check("o do NFC: exportado (é o sistema que se liga a ele)", s.attrs.get("android:exported") == "true")
    filtros = [f for f in s.filhos if f.nome == "intent-filter"]
    check(
        "o do NFC: responde só à ação do NFC (um filtro, uma ação, nada mais)",
        len(filtros) == 1
        and [(f.nome, f.attrs.get("android:name")) for f in filtros[0].filhos] == [("action", ACAO)],
    )
    metas = [f for f in s.filhos if f.nome == "meta-data"]
    ok_meta = check(
        "uma só meta-data, a do host_apdu_service, a apontar para um recurso",
        len(metas) == 1
        and metas[0].attrs.get("android:name") == META
        and re.fullmatch(r"@0x[0-9a-f]{8}", metas[0].attrs.get("android:resource", "")) is not None,
    )
    if not ok_meta:
        return falhas  # a cadeia partiu-se: o check acima já contou a falha
    caminhos = ficheiro_do_recurso(recursos, metas[0].attrs["android:resource"][1:])
    if not check(f"o recurso é um só ficheiro XML ({', '.join(caminhos) or 'nenhum'})", len(caminhos) == 1):
        return falhas  # a cadeia partiu-se: o check acima já contou a falha
    x = arvore(xml_de(caminhos[0]))
    raiz = x.filhos
    if not check("o ficheiro é um host-apdu-service", len(raiz) == 1 and raiz[0].nome == "host-apdu-service"):
        return falhas  # a cadeia partiu-se: o check acima já contou a falha
    h = raiz[0]
    check("só com o telemóvel desbloqueado (requireDeviceUnlock=true)", h.attrs.get("android:requireDeviceUnlock") == "true")
    check("só com o ecrã ligado (requireDeviceScreenOn=true)", h.attrs.get("android:requireDeviceScreenOn") == "true")
    grupos = [f for f in h.filhos if f.nome == "aid-group"]
    check("nada além de um grupo de AID (sem filtros de prefixo nem outros)", [f.nome for f in h.filhos] == ["aid-group"])
    check("o grupo é da categoria \"other\" (não é de pagamentos)", len(grupos) == 1 and grupos[0].attrs.get("android:category") == "other")
    aids = [(f.nome, f.attrs.get("android:name")) for g in grupos for f in g.filhos]
    check(f"um só AID, o fixado ({AID}: privado, começa por F; 7 bytes)", aids == [("aid-filter", AID)])
    return falhas


def dumps(apk, aapt2):
    def corre(*args):
        return subprocess.run([aapt2, "dump", *args, apk], check=True, capture_output=True, text=True).stdout

    return corre("xmltree", "--file", "AndroidManifest.xml"), corre("resources"), (lambda c: corre("xmltree", "--file", c))


def provas(manifesto, recursos, xml_de):
    """Cada estrago tem de fazer falhar pelo menos uma verificação; sem estragos, nenhuma falha."""
    caminho = ficheiro_do_recurso(recursos, re.search(r"host_apdu_service.*\n.*android:resource\(0x[0-9a-f]+\)=@(0x[0-9a-f]+)", manifesto).group(1))[0]
    xml = xml_de(caminho)

    def troca(texto, antes, depois):
        assert texto.count(antes) == 1, antes
        return texto.replace(antes, depois)

    linha_servico = re.search(r"\n( *)E: service .*\n", manifesto)
    ind = linha_servico.group(1)
    outro_servico = f"\n{ind}E: service (line=999)\n{ind}  A: {ANDROID}:name(0x01010003)=\"app.reczi.pgp.Outro\" (Raw: \"app.reczi.pgp.Outro\")\n"
    estragos = [
        ("sem a permissão BIND_NFC_SERVICE", "m", lambda t: re.sub(r"\n *A: \S*:permission\(0x01010006\)=\"android.permission.BIND_NFC_SERVICE\"[^\n]*", "", t)),
        ("outra permissão", "m", lambda t: t.replace('"android.permission.BIND_NFC_SERVICE"', '"android.permission.NFC"')),
        ("ligado no manifesto", "m", lambda t: troca(t, ":enabled(0x0101000e)=false", ":enabled(0x0101000e)=true")),
        ("sem android:enabled (ligado por omissão)", "m", lambda t: re.sub(r"\n *A: \S*:enabled\(0x0101000e\)=false", "", t)),
        ("o visor sem isolamento", "m", lambda t: troca(t, ":isolatedProcess(0x010103a9)=true", ":isolatedProcess(0x010103a9)=false")),
        ("o visor sem android:isolatedProcess", "m", lambda t: re.sub(r"\n *A: \S*:isolatedProcess\(0x010103a9\)=true", "", t)),
        ("o visor aberto a outras apps", "m", lambda t: re.sub(r'("app\.reczi\.pgp\.ServicoVisor"[^\n]*\n[^\n]*:exported\(0x01010010\)=)false', r"\g<1>true", t)),
        ("um serviço a mais", "m", lambda t: t[: linha_servico.start()] + outro_servico + t[linha_servico.start():]),
        ("uma ação a mais no filtro", "m", lambda t: troca(t, f'"{ACAO}" (Raw: "{ACAO}")', f'"{ACAO}" (Raw: "{ACAO}")\n{ind}        E: action (line=998)\n{ind}          A: {ANDROID}:name(0x01010003)="android.intent.action.VIEW" (Raw: "x")')),
        ("a meta-data com outro nome", "m", lambda t: troca(t, f'"{META}" (Raw: "{META}")', '"outra" (Raw: "outra")')),
        ("a meta-data a apontar para um recurso que não existe", "m", lambda t: re.sub(r"(android:resource\(0x01010025\)=@)0x[0-9a-f]+", r"\g<1>0x7f0f0f0f", t)),
        ("sem exigir o telemóvel desbloqueado", "x", lambda t: troca(t, ":requireDeviceUnlock(0x010103ec)=true", ":requireDeviceUnlock(0x010103ec)=false")),
        ("sem requireDeviceUnlock", "x", lambda t: re.sub(r"\n *A: \S*:requireDeviceUnlock\(0x010103ec\)=true", "", t)),
        ("sem exigir o ecrã ligado", "x", lambda t: troca(t, ":requireDeviceScreenOn(0x0101061d)=true", ":requireDeviceScreenOn(0x0101061d)=false")),
        ("categoria de pagamentos", "x", lambda t: troca(t, '"other" (Raw: "other")', '"payment" (Raw: "payment")')),
        ("outro AID", "x", lambda t: troca(t, f'"{AID}" (Raw: "{AID}")', '"F0CA9FC9956692" (Raw: "F0CA9FC9956692")')),
        ("um AID a mais", "x", lambda t: t.rstrip("\n") + "\n" + re.search(r"\n( *E: aid-filter[^\n]*\n *A: [^\n]*)", t).group(1) + "\n"),
        ("um filtro de prefixo", "x", lambda t: t.rstrip("\n") + f"\n      E: aid-prefix-filter (line=99)\n        A: {ANDROID}:name(0x01010003)=\"F0*\" (Raw: \"F0*\")\n"),
    ]

    def conta(m, x):
        return verificar(m, recursos, lambda c: x if c == caminho else xml_de(c), saida=lambda _: None)

    falhas = 0
    base = conta(manifesto, xml)
    print(f"  {'ok   ' if base == 0 else 'FALHA'} controlo positivo: o APK sem estragos passa ({base} falhas)")
    falhas += base != 0
    for nome, onde, estraga in estragos:
        n = conta(estraga(manifesto), xml) if onde == "m" else conta(manifesto, estraga(xml))
        print(f"  {'ok   ' if n > 0 else 'FALHA'} apanha: {nome} ({n} falha{'s' if n != 1 else ''})")
        falhas += n == 0
    return falhas


def main(argv):
    if argv[:1] == ["--provas"]:
        m, r, x = dumps(*argv[1:3])
        n = provas(m, r, x)
    elif len(argv) == 2:
        n = verificar(*dumps(*argv))
    else:
        print(__doc__)
        return 2
    return min(n, 100)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
