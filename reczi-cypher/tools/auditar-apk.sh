#!/usr/bin/env bash
# Auditoria do APK final, do lado de quem o descarrega: o que um atacante consegue ver sem código-fonte.
#   ANDROID_HOME=/caminho/do/sdk tools/auditar-apk.sh app/build/outputs/apk/release/app-release.apk
# Sai com erro se alguma verificação falhar. Precisa do aapt2 e do apksigner (build-tools 35) e do python3.
set -euo pipefail
APK="${1:?Uso: $0 ficheiro.apk}"
BT="${ANDROID_HOME:?Define ANDROID_HOME}/build-tools/35.0.0"
# Certificado da 1.5 em diante. O das versões até à 1.4.6 (2c4c4454…5187c394) perdeu-se com a chave:
# ver "Da 1.4.6 para a 1.5" no README.
EXPECTED_CERT="2330f3130de47f4945bd24d6c447ef62f3de72d024d54036158a2b2bf7a724c3"
# Da 1.10 em diante: a chave pública do CERT.PT que vem com a app (core/src/main/resources/.../cert-pt.asc).
# A app só a aceita com a impressão digital fixa no código (CertPt.FINGERPRINT); aqui confere-se o ficheiro inteiro.
EXPECTED_CERTPT="7543ccc8f120ef22b7f5e412cf7ef3afba3f6a1a427fc02a64832e3f28652eb6"
fails=0
ok()   { printf '  ok    %s\n' "$1"; }
bad()  { printf '  FALHA %s\n' "$1"; fails=$((fails + 1)); }
check() { if eval "$2"; then ok "$1"; else bad "$1"; fi; }

TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
"$BT/aapt2" dump xmltree --file AndroidManifest.xml "$APK" > "$TMP/manifest.txt"
"$BT/aapt2" dump badging "$APK" > "$TMP/badging.txt"
unzip -Z1 "$APK" > "$TMP/files.txt"

echo "== Manifesto"
check "não é depurável (debuggable)" "! grep -q 'android:debuggable.*=true' '$TMP/manifest.txt'"
check "cópias de segurança desligadas (allowBackup=false)" "grep -q 'android:allowBackup.*=false' '$TMP/manifest.txt'"
check "regras de extração de dados presentes" "grep -q 'android:dataExtractionRules' '$TMP/manifest.txt'"
check "sem tráfego em claro (usesCleartextTraffic)" "! grep -q 'usesCleartextTraffic.*=true' '$TMP/manifest.txt'"
perms="$(grep -o "uses-permission: name='[^']*'" "$TMP/badging.txt" | sed "s/.*name='//;s/'//" | sort | tr '\n' ' ')"
echo "  permissões: $perms"
check "sem acesso à Internet" "! grep -q 'android.permission.INTERNET' <<< '$perms'"
# Nomes inteiros (grep -x). Até à 1.10 eram pedaços de nome: "CAMERA" deixava passar SYSTEM_CAMERA, e
# "NFC" deixaria passar NFC_TRANSACTION_EVENT. O NFC entrou na 1.11 (passar a chave pública).
extra="$(tr ' ' '\n' <<< "$perms" | grep -v -x -E '(android\.permission\.(HIDE_OVERLAY_WINDOWS|CAMERA|USE_BIOMETRIC|NFC)|app\.reczi\.pgp\.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION)?' || true)"
check "só as permissões esperadas" "[ -z '$extra' ]"
check "câmara e NFC não são obrigatórios (a app instala-se sem eles)" "! grep -q -E \"^ *uses-feature: name='android.hardware.(camera|nfc)\" '$TMP/badging.txt'"
python3 - "$TMP/manifest.txt" > "$TMP/exported.txt" <<'PY'
import re, sys
kind = None; name = None; exported = None; out = []
def flush():
    if kind and exported: out.append(f"{kind} {name}")
for line in open(sys.argv[1]):
    m = re.match(r"\s*E: (activity|service|receiver|provider|activity-alias) ", line)
    if m:
        flush(); kind, name, exported = m.group(1), None, False; continue
    if re.match(r"\s*E: ", line) and not re.match(r"\s*E: (intent-filter|action|category|data|meta-data)", line):
        flush(); kind = None
    if kind:
        n = re.search(r"android:name\(0x[0-9a-f]+\)=\"([^\"]+)\"", line)
        if n and name is None: name = n.group(1)
        if re.search(r"android:exported\(0x[0-9a-f]+\)=(true|\(type 0x12\)0xffffffff)", line): exported = True
flush()
print("\n".join(out))
PY
echo "  exportados: $(tr '\n' ' ' < "$TMP/exported.txt")"
# Da 1.11 em diante também o serviço do NFC, a que só o sistema se pode ligar (ver a secção NFC abaixo).
check "só a atividade principal e o serviço do NFC estão abertos a outras apps" "[ \"\$(sort '$TMP/exported.txt' | tr '\n' ' ')\" = 'activity app.reczi.pgp.MainActivity service app.reczi.pgp.ServicoNfc ' ]"
check "atividade numa tarefa própria (taskAffinity vazio, contra StrandHogg)" "grep -q 'android:taskAffinity(0x01010012)=\"\"' '$TMP/manifest.txt'"
check "sem fornecedores de conteúdo" "! grep -q -E 'E: provider ' '$TMP/manifest.txt'"

echo "== Serviços: NFC (1.11) e visor de ficheiros (1.15)"
# Só há estes dois. No do NFC segue-se a cadeia até ao AID; o do visor tem de estar fechado e isolado. As provas
# (estragar cada coisa e ver que é apanhada) correm com: python3 -I tools/auditar_nfc.py --provas APK AAPT2
python3 -I "$(dirname "$0")/auditar_nfc.py" "$APK" "$BT/aapt2" || fails=$((fails + $?))

echo "== Assinatura"
"$BT/apksigner" verify --verbose --print-certs "$APK" > "$TMP/sig.txt" 2>&1 || true
check "assinatura válida" "grep -q '^Verifies' '$TMP/sig.txt'"
check "sem esquema v1 (JAR), que é fraco" "grep -q 'v1 scheme (JAR signing): false' '$TMP/sig.txt'"
check "esquema v2 ou v3" "grep -q -E 'v(2|3) scheme .*: true' '$TMP/sig.txt'"
cert="$(grep -m1 'certificate SHA-256 digest' "$TMP/sig.txt" | awk '{print $NF}')"
echo "  certificado: $cert"
check "certificado é o do Reczi cypher" "[ '$cert' = '$EXPECTED_CERT' ]"

echo "== Conteúdo"
check "sem bibliotecas nativas (lib/)" "! grep -q '^lib/' '$TMP/files.txt'"
check "sem chaves ou certificados soltos (.p12 .jks .keystore .pem .key)" "! grep -q -i -E '\.(p12|pfx|jks|keystore|bks|pem|key)$' '$TMP/files.txt'"
check "sem configuração de serviços na cloud (google-services, firebase)" "! grep -q -i -E 'google-services|firebase|crashlytics' '$TMP/files.txt'"
certpt="$( { unzip -p "$APK" app/reczi/pgp/core/cert-pt.asc 2>/dev/null || true; } | sha256sum | cut -d' ' -f1)"
echo "  chave do CERT.PT: $certpt"
check "a chave do CERT.PT que vem com a app é a fixada" "[ '$certpt' = '$EXPECTED_CERTPT' ]"
mkdir "$TMP/x"; unzip -q -o "$APK" 'classes*.dex' -d "$TMP/x"
cat "$TMP"/x/classes*.dex > "$TMP/all.dex"
check "sem bibliotecas de testes (junit, robolectric, mockito)" "! grep -a -q -E 'org/junit/|org/robolectric/|org/mockito/' '$TMP/all.dex'"
check "sem bibliotecas de rede, anúncios ou estatísticas (okhttp, retrofit, firebase, analytics)" "! grep -a -q -i -E 'okhttp3/|retrofit2/|com/google/firebase|com/google/android/gms/(ads|analytics)|io/sentry|com/facebook/' '$TMP/all.dex'"
check "sem chaves privadas embutidas" "! grep -a -q -E -- '-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----[A-Za-z0-9+/=]' '$TMP/all.dex'"
check "sem a palavra-passe da chave de assinatura (storePassword/RECZI_STORE_PASSWORD)" "! grep -a -q -E 'RECZI_STORE_PASSWORD|storePassword' '$TMP/all.dex'"
check "sem registos no logcat (android.util.Log não é usado)" "! grep -a -q 'Landroid/util/Log;' '$TMP/all.dex'"

echo
if [ "$fails" -eq 0 ]; then echo "Tudo bem: $(basename "$APK")"; else echo "$fails verificação(ões) falharam"; exit 1; fi
