#!/usr/bin/env python3
"""
Prepara a entrega de uma versão: copia o APK (e o desfazedor) com o nome da versão, calcula as
somas SHA-256 e escreve o SHA256SUMS e o COMO-VERIFICAR.txt. Os valores são calculados aqui, ao
gerar, e não escritos à mão.

Antes de escrever, confere que o certificado que assinou o APK é o documentado (o mesmo valor que
tools/auditar-apk.sh exige). Se não for, para sem escrever nada.

Uso (a partir de reczi-cypher/, com ANDROID_HOME definido):
  python3 tools/preparar-entrega.py 1.11.0 PASTA_DE_SAIDA \\
      app/build/outputs/apk/release/app-release.apk core/build/libs/reczi-desfazer.jar
"""
import hashlib
import os
import re
import shutil
import subprocess
import sys

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def sha256(caminho):
    h = hashlib.sha256()
    with open(caminho, "rb") as f:
        for bloco in iter(lambda: f.read(1 << 20), b""):
            h.update(bloco)
    return h.hexdigest()


def certificado_documentado():
    txt = open(os.path.join(RAIZ, "tools/auditar-apk.sh"), encoding="utf-8").read()
    return re.search(r'EXPECTED_CERT="([0-9a-f]{64})"', txt).group(1)


def certificado_do_apk(apk):
    bt = os.path.join(os.environ["ANDROID_HOME"], "build-tools", "35.0.0", "apksigner")
    p = subprocess.run([bt, "verify", "--verbose", "--print-certs", apk], stdout=subprocess.PIPE,
                       stderr=subprocess.STDOUT, text=True)
    out = p.stdout
    certs = re.findall(r"certificate SHA-256 digest: ([0-9a-f]{64})", out)
    if p.returncode != 0 or "Verifies" not in [l.strip() for l in out.splitlines()]:
        sys.exit("A assinatura do APK não confere:\n" + out)
    if len(set(certs)) != 1:
        sys.exit("Esperava um só certificado, encontrei: " + ", ".join(sorted(set(certs))))
    return certs[0]


def main():
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    versao, saida, apk = sys.argv[1], sys.argv[2], sys.argv[3]
    jar = sys.argv[4] if len(sys.argv) > 4 else None
    if not re.fullmatch(r"\d+\.\d+\.\d+", versao):
        sys.exit("versão inválida: " + versao)
    esperado = certificado_documentado()
    cert = certificado_do_apk(apk)
    if cert != esperado:
        sys.exit(f"O APK foi assinado com outro certificado ({cert}); o documentado é {esperado}. Nada foi escrito.")
    os.makedirs(saida, exist_ok=True)
    nomes = [(apk, f"reczi-cypher-{versao}.apk")] + ([(jar, f"reczi-desfazer-{versao}.jar")] if jar else [])
    somas = []
    for origem, nome in nomes:
        destino = os.path.join(saida, nome)
        shutil.copyfile(origem, destino)
        somas.append((sha256(destino), nome))
    with open(os.path.join(saida, "SHA256SUMS"), "w", encoding="utf-8") as f:
        f.write("".join(f"{s}  {n}\n" for s, n in somas))
    apk_sha = somas[0][0]
    guia = f"""Reczi cypher {versao}: como verificar antes de instalar
(gerado por tools/preparar-entrega.py: os valores foram calculados ao gerar, não escritos à mão)

1. A soma SHA-256 do APK tem de ser esta (também está no SHA256SUMS):
     {apk_sha}  reczi-cypher-{versao}.apk
   No computador:  sha256sum reczi-cypher-{versao}.apk

2. O certificado que assinou o APK tem de ser o do Reczi cypher (o mesmo da 1.5 em diante):
     {cert}
   No computador:  apksigner verify --print-certs reczi-cypher-{versao}.apk
   O Android também o confere sozinho ao instalar por cima da versão anterior: se o certificado
   fosse outro, recusava a atualização.

3. O PASSO QUE NÃO SE PODE SALTAR: confirma o certificado por outro meio que não este ficheiro,
   por exemplo na tabela "Versões | Certificado (SHA-256)" do README, no GitHub. Quem trocasse o
   APK também trocava este guia.

O que isto prova: que o APK foi assinado com a chave do Reczi cypher e não foi alterado depois.
O que NÃO prova: a data, nem que o código está certo ou sem defeitos. Para isso há os testes, a
AUDITORIA.md e a compilação reprodutível (README, "Compilação reprodutível").

Se quiseres, assina o SHA256SUMS com a tua chave PGP, como fizeste com os teus PDFs:
     gpg --armor --detach-sign SHA256SUMS
Quem confiar na tua chave passa a poder confirmar as somas sem depender deste guia.
"""
    with open(os.path.join(saida, "COMO-VERIFICAR.txt"), "w", encoding="utf-8") as f:
        f.write(guia)
    for s, n in somas:
        print(f"{s}  {n}")
    print("certificado:", cert)


if __name__ == "__main__":
    main()
