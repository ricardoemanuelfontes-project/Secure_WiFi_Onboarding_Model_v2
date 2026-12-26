# O Reczi cypher em Debian 13

Pedido teu de 26-12-2026: um guia para uma app igual a esta no teu PC, para depois comparares o Android com
o Linux. O PC de referência é um portátil com 2 GB de RAM e 32 GB de disco.

Está dividido assim:

1. o que já podes fazer hoje no PC, sem app nova;
2. como seria a app para Linux;
3. se cabe em 2 GB de RAM e 32 GB de disco (medido);
4. o que muda na segurança, do Android para o Linux;
5. o que preparar no Debian;
6. os testes para comparar os dois, com uma tabela para preencheres.

A app para Linux **ainda não existe**. Existem o núcleo, que já corre em Linux, e as duas ferramentas
usadas aqui.

## 1. O que já podes fazer hoje

```bash
sudo apt install openjdk-21-jre-headless gnupg
```

| No telemóvel | No PC |
|---|---|
| Mensagem em PGP normal | `gpg -d mensagem.asc` |
| Mensagem disfarçada (poema, conversa ou código) | `java -jar reczi-desfazer.jar mensagem.txt \| gpg -d` |
| Mensagem disfarçada com código secreto | o mesmo, com `--codigo --chaves <a tua impressão digital> <a do contacto>` |
| Ficheiro encriptado (`.pgp`) | `gpg -d ficheiro.pgp > ficheiro` |
| Texto assinado, ou ficheiro com `.asc` | `gpg --verify` |
| Conversa privada | não dá: a chave de cada mensagem só existe no telemóvel e apaga-se ao abrir |

O `reczi-desfazer.jar` faz-se com `./gradlew :core:desfazerJar` e fica em `core/build/libs/`. Só tira o
disfarce; quem desencripta é o GnuPG, com a tua chave no PC.

Do PC para o telemóvel, encripta com o `gpg` para a chave pública da pessoa e cola o resultado na app, em Ler.

## 2. Como seria a app para Linux

**Reaproveita o `core/` tal como está.** É Kotlin puro, sem nada de Android: PGP, disfarces, conversa
privada, Quinas, código secreto e backup. Os testes dele já correm em Linux. Assim, os formatos são os mesmos
byte a byte, e uma mensagem do telemóvel abre no PC e ao contrário.

**O que se faz de novo** (o que hoje está em `app/`):

| Peça | No Android | No Linux |
|---|---|---|
| Janela | Ecrãs do Android | Swing, que vem com o Java do Debian (`openjdk-21-jre`) |
| Cofre | Ficheiros cifrados com uma chave do Keystore | Ficheiros cifrados com AES-256-GCM em `~/.local/share/reczi-cypher/`, só legíveis por ti (700 e 600). A chave sai da palavra-passe do cofre com Argon2id, 64 MB e 3 passagens, como no backup |
| Bloqueio | PIN ou impressão digital, ao fim de 1 minuto fora da app | A palavra-passe do cofre, ao fim de 5 minutos sem uso |
| Área de transferência | Marcada como sensível e limpa ao fim de 45 s | Limpa ao fim de 45 s, nas duas que o X11 tem (copiar e seleção do rato) |
| Ver ficheiros | Processo isolado | Outro processo, sem rede e sem acesso à tua pasta, com o `bubblewrap` |
| Internet | A app não pede a permissão | Arranca sem rede, com o `bubblewrap` |
| QR | Câmara, fotografia ou ecrã | Fotografia ou ecrã |
| NFC | Sim | Não |

**A conversa privada fica à parte em cada aparelho.** As chaves dela rodam a cada mensagem. Se o mesmo cofre
estivesse no telemóvel e no PC, os dois estados desencontravam-se e perdiam-se mensagens. Por isso o PC teria
a conversa dele, com uma chave PGP tua própria do PC, e os teus contactos teriam dois "tu".

**Passar os dados do telemóvel para o PC:** o backup completo da app já abre com o `core/`. Traz as chaves, os
contactos, os códigos e as notas; as conversas privadas não vão no backup, de propósito.

**Por fases, cada uma já útil sozinha:**

1. linha de comandos: ler, escrever e disfarçar, com o cofre no disco;
2. a janela: Escrever, Ler, Contactos, Chaves, Notas e Definições;
3. ver ficheiros no processo à parte, e QR a partir de fotografias;
4. um pacote `.deb`, para instalar e atualizar com o `apt`.

## 3. Cabe em 2 GB de RAM e 32 GB de disco?

Cabe. Medido num Linux da nuvem com a mesma versão do Java que o Debian 13 traz (21.0.13):

| O que se mediu | Memória no máximo |
|---|---:|
| O núcleo a fazer tudo (chaves, mensagens, disfarces, conversa privada, backup e um ficheiro de 20 MB), com o Java limitado a 192 MB para os dados | 280 MB |
| O mesmo, limitado a 128 MB e com o compilador simples do Java | 178 MB, e acaba tudo certo |
| Uma janela Swing com seis separadores, acabada de abrir | 67 MB |
| Essa janela depois de criar uma chave, escrever, ler e fazer um backup (192 MB, compilador simples) | 278 MB |

O pico é do Argon2id, que usa 64 MB de propósito, para custar também a quem ataca.

| No disco | Tamanho |
|---|---:|
| Java sem janelas (`openjdk-21-jre-headless`) | 199 MB |
| O núcleo da app com as bibliotecas todas | 12 MB |

Para a janela é preciso o `openjdk-21-jre`, que é um pouco maior.

O Debian com ambiente gráfico pede 1 GB no mínimo e 2 GB recomendados, por isso o que mais pesa no PC é o
resto. Com o browser aberto ao mesmo tempo, conta com o disco a trabalhar (ver a secção 5, zram).

Os tempos da nuvem não servem para o teu PC, que é mais lento. Medem-se lá com o mesmo programa (secção 6).

## 4. O que muda na segurança

| | Android | Debian 13, como vem |
|---|---|---|
| **Outros programas teus** | Cada app é um utilizador diferente do sistema: não lê os ficheiros nem a memória das outras | Tudo o que abres corre com o teu utilizador. Um programa mau lê a pasta do cofre e, com o Debian como vem, também a memória da app |
| **A chave do cofre** | No Keystore, que pode estar num chip à parte. Não sai do telemóvel | Sai só da palavra-passe. Quem copiar o cofre pode tentar palavras-passe noutro computador, sem limite. O Argon2id encarece cada tentativa |
| **Capturas do ecrã** | A app bloqueia-as | No X11, qualquer programa vê as outras janelas e o teclado. O Wayland isola as janelas umas das outras |
| **Aparelho roubado, desligado** | O disco vem cifrado: é obrigatório nos telemóveis que saíram com o Android 10 ou mais recente | Só se escolheste o disco cifrado ao instalar |
| **Memória que vai parar ao disco** | O Android não usa o disco para isso | Se houver swap no disco, uma mensagem aberta pode ficar lá escrita |
| **Internet** | Sem a permissão, a app não consegue | Qualquer programa consegue, se não arrancar isolado |
| **Atualizações** | O sistema recusa uma versão assinada por outra pessoa | O `apt` confirma a assinatura do repositório; um ficheiro solto tens de o confirmar tu |
| **A favor do Linux** | O sistema é da marca do telemóvel, e as atualizações acabam ao fim de uns anos | Vês e controlas tudo o que está instalado, e o Debian dá atualizações a PCs antigos |

Em resumo: contra **outro programa mau no mesmo aparelho**, o Android protege muito mais. O Linux só se
aproxima com o disco cifrado, o Wayland, a memória fechada e a app isolada, e isso tens de o montar tu
(secção 5).

## 5. O que preparar no Debian

1. **Ver se o disco está cifrado:** `lsblk -o NAME,TYPE,MOUNTPOINTS`. Se a raiz (`/`) estiver dentro de uma
   linha `crypt`, está. Se não, só se muda a reinstalar, com "Guiado, usar o disco inteiro e configurar LVM
   cifrado"; a swap fica lá dentro.
2. **Ver onde está a swap:** `swapon --show`. Se for uma partição ou um ficheiro fora do disco cifrado, tira-a
   ou cifra-a.
3. **Swap só na memória (zram):** comprime o que não cabe em vez de o escrever no disco. Em 2 GB, ajuda também
   na velocidade. Se deixares ficar a swap do disco, ela volta a ser usada quando esta encher.

   ```bash
   sudo apt install zram-tools
   # em /etc/default/zramswap: ALGO=zstd e PERCENT=60
   sudo systemctl restart zramswap
   ```
4. **Ver se estás no X11 ou no Wayland:** `echo $XDG_SESSION_TYPE`. No Debian, o GNOME usa Wayland de origem,
   mas é pesado para 2 GB; o Xfce ainda não o suporta, segundo a wiki do Debian. O `sway` é leve e usa Wayland,
   mas trabalha-se com o teclado.
5. **Impedir que um programa leia a memória de outro:** `cat /proc/sys/kernel/yama/ptrace_scope`. Se der `0`,
   que é como o Debian vem, qualquer programa teu lê a memória dos outros. Para o fechar:

   ```bash
   echo 'kernel.yama.ptrace_scope = 1' | sudo tee /etc/sysctl.d/60-ptrace.conf
   sudo sysctl --system
   ```
6. **Ver se o processador acelera o AES:** `grep -o -m1 -w aes /proc/cpuinfo`. Se responder `aes`, o disco
   cifrado e os ficheiros grandes andam mais depressa.

## 6. Comparar os dois

### Velocidade e memória

O mesmo programa ([`tools/medir/Medir.kt`](tools/medir/Medir.kt)) faz os mesmos trabalhos nos dois, com chaves
de faz de conta. Não abre o cofre da app.

**No PC:**

```bash
java -XX:+UseSerialGC -Xmx192m -jar reczi-medir.jar
```

O `reczi-medir.jar` faz-se com `./gradlew :core:medirJar`. O Gradle é pesado para 2 GB de RAM: usa o que foi com
a entrega da 1.15, ou compila noutro computador. O mesmo vale para o `reczi-desfazer.jar`.

**No telemóvel, pelo adb** (ver [INSTALAR_ADB.md](INSTALAR_ADB.md)): instala-se a versão de teste, que fica ao
lado da verdadeira com o nome "Reczi teste" e não lhe toca.

```bash
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e medir 1 app.reczi.pgp.teste.test/app.reczi.pgp.ProvasNoTelemovel
adb uninstall app.reczi.pgp.teste.test; adb uninstall app.reczi.pgp.teste    # no fim
```

Os dois escrevem uma tabela. Copia para aqui a coluna "Depois", que é a que conta no dia a dia. A da nuvem é só
para teres com que comparar (4 núcleos, sem rede, Java limitado a 192 MB):

| Trabalho (ms) | Nuvem | O teu PC | O teu telemóvel |
|---|---:|---:|---:|
| Criar uma chave PGP | 2785 | | |
| Encriptar e assinar uma mensagem | 320 | | |
| Desencriptar e verificar | 362 | | |
| Combinar o código secreto (Argon2id) | 219 | | |
| Disfarçar em poema | 414 | | |
| Tirar o disfarce (poema) | 5 | | |
| Disfarçar em conversa | 701 | | |
| Tirar o disfarce (conversa) | 15 | | |
| Conversa privada: escrever | 2 | | |
| Conversa privada: abrir | 340 | | |
| Backup completo (Argon2id, 64 MB) | 289 | | |
| Abrir o backup | 325 | | |
| Encriptar um ficheiro de 20 MB | 1608 | | |
| Desencriptar um ficheiro de 20 MB | 832 | | |
| **Memória máxima (MB)** | 280 | | |

### Mensagens nos dois sentidos

| Teste | Do telemóvel para o PC | Do PC para o telemóvel |
|---|---|---|
| PGP normal, assinado | | |
| Poema, com código secreto | | (precisa da app para Linux) |
| Conversa, com código secreto | | (precisa da app para Linux) |
| Fotografia de 5 MB | | |

### Ataques a tentar em cada um

Com uma mensagem de teste aberta que diga, por exemplo, "o ouro está debaixo do limoeiro". Enquanto não houver
app para Linux, usa o `gpg -d` num terminal: o problema é o mesmo.

| Ataque | No Linux | No Android | Resultado no PC | Resultado no telemóvel |
|---|---|---|---|---|
| Outro programa lê a pasta do cofre | `ls -la ~/.gnupg` a partir de outro programa teu | `adb shell ls /data/data/app.reczi.pgp` | | |
| Ler a memória de outro programa | `sudo apt install gdb`; abre a mensagem com `less` e, noutro terminal, `gcore -o nucleo $(pgrep -n less)` e `strings nucleo.* \| grep limoeiro`. No fim, apaga o `nucleo.*` | `adb shell run-as app.reczi.pgp` | | |
| Capturar o ecrã | uma ferramenta de captura do ambiente gráfico | `adb exec-out screencap -p > ecra.png` | | |
| Ver o teclado de outra janela | no X11: `sudo apt install xinput`, depois `xinput test-xi2 --root` | não há comando equivalente sem ser root | | |
| Ler a área de transferência | `xclip -o -selection clipboard`, antes e depois de 45 s | outra app aberta à frente, colar | | |
| Procurar a mensagem na swap | `sudo strings /dev/<partição da swap> \| grep limoeiro` | não há swap no disco | | |
| Ligar o disco noutro PC | arranca com uma pen e vê se abres a tua pasta sem palavra-passe | não se faz sem abrir o telemóvel | | |

O que já corri num Android 14 está na `AUDITORIA.md`, na secção da 1.15. Um PC autorizado por adb não captura o
ecrã nem abre a pasta da app, mas lê o texto que estiver aberto: `adb shell uiautomator dump`. Experimenta-o
também no teu telemóvel.

## Fontes

Lidas a 26-12-2026:

- Debian: [versão do Java](https://packages.debian.org/trixie/openjdk-21-jre-headless),
  [bubblewrap](https://packages.debian.org/trixie/bubblewrap),
  [memória e disco mínimos](https://www.debian.org/releases/trixie/amd64/ch03s04.en.html),
  [LVM cifrado na instalação](https://www.debian.org/releases/trixie/amd64/ch06s03.en.html),
  [memória entre programas](https://lists.debian.org/debian-kernel/2025/05/msg00167.html) (o Debian desliga a
  proteção de origem, e em maio de 2025 a mudança já não ia a tempo do 13),
  [zram](https://wiki.debian.org/ZRam) e [Wayland](https://wiki.debian.org/Wayland) (o isolamento das janelas, o
  GNOME de origem e o Xfce por suportar);
- Android: [uma app não lê os dados de outra](https://source.android.com/docs/security/app-sandbox),
  [cifra do disco obrigatória desde o Android 10](https://source.android.com/docs/security/features/encryption/file-based),
  [o Keystore](https://source.android.com/docs/security/features/keystore) e
  [o disco não serve de swap](https://developer.android.com/topic/performance/memory-management).
