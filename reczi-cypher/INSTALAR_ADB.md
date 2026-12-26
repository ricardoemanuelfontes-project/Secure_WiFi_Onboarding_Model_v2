# Instalar o Reczi cypher por adb

Instalar ou atualizar a app a partir de um PC com Debian 13, por cabo USB. Serve para o teu telemóvel e
para os da família, com o mesmo PC. A app precisa de Android 8 ou mais recente.

> **Antes de mexer num telemóvel que já tem a app, faz um backup completo** (☰ › Definições, bloqueio e
> backup › Guardar backup…) e guarda-o fora do telemóvel.

## 1. No PC (uma vez)

```bash
sudo apt install adb
```

O pacote já traz as regras que deixam o PC falar com o telemóvel sem ser root.

Se quiseres ver também quem assinou o APK (passo 3), instala o `apksigner`. Traz o Java atrás: mais de
200 MB de disco.

```bash
sudo apt install apksigner
```

## 2. No telemóvel (uma vez)

1. Definições › Acerca do telemóvel › toca **7 vezes** em "Número da compilação". Nos Samsung está dentro
   de "Informações do software".
2. Volta atrás e abre **Opções de programador** (em alguns telemóveis está em Definições › Sistema).
3. Liga **Depuração USB**.

Os nomes mudam um pouco de marca para marca.

## 3. Confirmar o APK

```bash
sha256sum reczi-cypher-1.15.0.apk
```

Tem de dar o valor que veio com o APK. Com o `apksigner`:

```bash
apksigner verify --print-certs reczi-cypher-1.15.0.apk
```

Tem de dizer `CN=Reczi cypher`, e a linha "certificate SHA-256 digest" tem de ser esta:

```
2330f3130de47f4945bd24d6c447ef62f3de72d024d54036158a2b2bf7a724c3
```

Numa atualização, o próprio Android também confirma: recusa um APK assinado com outra chave.

## 4. Ligar o cabo

1. Desbloqueia o telemóvel e liga-o ao PC.
2. Corre `adb devices`.
3. O telemóvel pergunta se permites a depuração USB a partir deste computador. Aceita. Num PC que não é
   teu, não marques "Permitir sempre".
4. Corre `adb devices` outra vez. Tem de aparecer o número do telemóvel seguido de `device`.

## 5. Instalar

| O telemóvel tem | Comando |
|---|---|
| Nenhuma versão da app | `adb install reczi-cypher-1.15.0.apk` |
| A 1.5 ou mais recente | `adb install -r reczi-cypher-1.15.0.apk` (atualiza e guarda tudo: chaves, contactos, notas) |
| A 1.4.6 ou anterior | Outra chave de assinatura: vê a caixa abaixo |

Tem de responder `Success`. Para confirmar a versão instalada:

```bash
adb shell dumpsys package app.reczi.pgp | grep versionName
```

Com mais do que um telemóvel ligado, diz qual é: `adb -s <número> install …` (o número vem do
`adb devices`).

> **Da 1.4.6 ou anterior.** O Android não deixa instalar por cima, porque a chave de assinatura mudou na
> 1.5. Desinstalar apaga as chaves, os contactos e as notas, por isso a ordem conta:
> 1. faz o backup completo e copia-o para fora do telemóvel;
> 2. só depois desinstala: `adb uninstall app.reczi.pgp`;
> 3. instala com `adb install reczi-cypher-1.15.0.apk`;
> 4. na app, restaura o backup e volta a pôr os PINs.

## 6. No fim, desliga

Em Opções de programador, toca em **Revogar autorizações de depuração USB** e desliga a **Depuração USB**.

Com ela ligada, um PC autorizado instala e apaga apps, lê os ficheiros partilhados e carrega no ecrã como se
fosses tu. Contra o Reczi cypher, experimentado num Android 14:

| O PC tenta | O que consegue |
|---|---|
| Fotografar o ecrã (`screencap`) | Nada: a imagem sai preta |
| Abrir a pasta da app, ou correr como ela (`run-as`) | Nada: o Android recusa |
| **Ler o texto que está no ecrã (`uiautomator dump`)** | **Consegue:** lê a mensagem, a nota ou o ficheiro de texto que estiver aberto |

## Se falhar

| O que aparece | O que fazer |
|---|---|
| `adb devices` não mostra nada | Troca de cabo (muitos só carregam) ou de porta; no aviso do USB do telemóvel, escolhe "Transferência de ficheiros" |
| `unauthorized` | Desbloqueia o telemóvel e aceita a pergunta. Se não aparecer, desliga e liga o cabo |
| `no permissions` | Tira e volta a pôr o cabo e corre `adb kill-server`. Se continuar: `sudo usermod -aG plugdev $USER`, sai da sessão e entra outra vez |
| Samsung: a instalação é bloqueada | O "Auto Blocker" bloqueia comandos pelo cabo. Desliga-o em Definições › Segurança e privacidade, instala, e volta a ligá-lo |
| `INSTALL_FAILED_USER_RESTRICTED` | Costuma ser nos Xiaomi, Redmi e POCO: liga também "Instalar via USB" nas Opções de programador. Só o li em fóruns; não encontrei página da marca |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | A app instalada tem outra assinatura (1.4.6 ou anterior): vê a caixa do passo 5 |
| `INSTALL_FAILED_VERSION_DOWNGRADE` | O telemóvel já tem uma versão mais recente do que esse APK |
| `INSTALL_FAILED_VERIFICATION_FAILURE` | É o Play Protect. Repete com Internet; se continuar, desliga "Verificar apps por USB" nas Opções de programador, instala e volta a ligar |

## Porque é que o adb é o caminho para 2027

A partir de janeiro de 2027, a Google começa a exigir, por fases e no mundo todo, que os programadores se
registem com a identidade verificada, qualquer que seja a forma de instalar. Uma app não registada só se
instala ou atualiza por duas vias: o "fluxo avançado" do telemóvel ou o adb. Com o adb não precisas de te
registar, nem de esperar as 24 horas do fluxo avançado. Não encontrei a data de Portugal.

## Fontes

Lidas a 26-12-2026:

- pacotes do Debian 13: [adb 1:34.0.5-12](https://packages.debian.org/trixie/adb) (diz que depende das
  regras udev para não ser preciso root) e
  [apksigner 35.0.2-1](https://packages.debian.org/trixie/apksigner);
- documentação do Android: [opções de programador](https://developer.android.com/studio/debug/dev-options),
  [ligar um telemóvel](https://developer.android.com/studio/run/device) e
  [adb](https://developer.android.com/tools/adb);
- [Samsung, Auto Blocker](https://www.samsung.com/ie/support/mobile-devices/protect-your-galaxy-device-with-the-new-auto-blocker-feature/);
- [bayton.org, erros de instalação](https://bayton.org/android/resolve-app-install-errors) (o Play Protect);
- verificação da Google:
  [heise, 23-11-2026](https://www.heise.de/en/news/Starting-January-2027-Google-expands-Android-developer-verification-worldwide-11534186.html)
  e [perguntas frequentes](https://developer.android.com/developer-verification/guides/faq).
