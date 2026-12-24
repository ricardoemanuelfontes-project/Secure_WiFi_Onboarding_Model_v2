# Apps parecidas, PGP e segurança (24 de dezembro de 2026)

Pesquisa pedida: "uma pesquisa se existe uma app similar, sobre PGP, sobre todas as funcionalidades,
sobre segurança, sobre cifras e encriptação, para tornarmos esta app segura o máximo que for
possível".

Continua o [ESTADO_DA_ARTE.md](ESTADO_DA_ARTE.md), do início de dezembro. **Só traz o que é novo ou o
que lá faltava**: as dependências, o Double Ratchet, a Quinas, o pós-quântico e o spyware de 2025 estão
lá e não se repetem.

**Não mudou nada no código.** São propostas, e cada uma precisa do teu OK.

## Em poucas linhas

- **Há uma app parecida, e é recente: a StegPony** (F-Droid, versão 1.4.0 de 23 de dezembro de 2026).
  - Esconde mensagens cifradas em fotos ou em texto.
  - Não tem permissão de rede.
  - Tem uma mensagem isco, que abre com uma segunda palavra-passe.
  - Diz, antes de enviar, se o resultado é muito ou pouco detetável.

  É do mesmo autor da PGPony, uma app PGP para Android. Nenhuma das duas tem auditoria publicada.
  Nenhuma junta o que esta junta: PGP, disfarce em português, conversa privada negável, cifra
  própria, troca de chaves por NFC e nada de Internet.
- **PGP:** as falhas do gpg.fail (39C3, dezembro de 2025) atacam sobretudo as assinaturas em texto
  claro, que a app usa em "Assinar".
  - Li quatro das catorze. O código já trava duas (notdash e nullbyte).
  - Na terceira (notsoclear), o ecrã mostra o texto verificado e não o colado, que é a defesa que o
    próprio GnuPG recomenda.
  - A quarta (polyglot) depende de como a BouncyCastle lê as linhas compridas, e isso não sei.
  - Nenhuma tem teste ainda. Falta um para cada uma, e uma verificação a mais (proposta 1).
- **Android:** o Pixnapping (CVE-2025-48561) lê os píxeis de outra app, apesar do FLAG_SECURE.
  - Para esta app, o risco é baixo: há o PIN, o texto em claro só aparece depois de um gesto e é
    apagado ao fim de 5 minutos fora da app.
  - Há uma defesa simples: esconder o texto em claro quando a app deixa de estar à frente (proposta
    2).
- **Cifras:** o backup deriva a chave da palavra-passe com scrypt e N = 2^15. A OWASP pede hoje, no
  mínimo, N = 2^17 ou o Argon2id. Mudar é um formato novo de backup (proposta 3).
- **Há sete propostas, por ordem, na secção 6.** As duas primeiras são testes e uma defesa pequena. As
  outras mexem em formatos ou no PGP.

## 1. Apps parecidas

O que apareceu desde o início de dezembro, ou que faltava no ESTADO_DA_ARTE:

| App | O que diz que faz | Estado | Comparada com esta |
|---|---|---|---|
| **StegPony** (`com.stegpony.android`) | Esconde texto ou ficheiros em fotos (JPEG ou PNG) ou em texto: "uma sequência de palavras normais" ou caracteres invisíveis, que o próprio README diz serem fracos ("many apps strip them"). Cifra com uma palavra-passe ou com a chave pública de quem recebe. Tem uma mensagem isco sob uma segunda palavra-passe e uma nota de detetabilidade (baixa, média ou alta) antes de enviar. Usa Argon2id, X25519 e ChaCha20-Poly1305, num núcleo em Rust. Aceita chaves de hardware por NFC ou USB. Bloqueia capturas de ecrã e limpa a área de transferência | 1.4.0, de 23/12/2026. Licença Apache-2.0. Sem permissão de rede. Sem auditoria | **É a mais parecida com o disfarce.** Tem o que a app não tem: imagens, o isco e a nota de detetabilidade. Não explica como escolhe as palavras do modo de texto, por isso não dá para o comparar com o poema ou com a conversa |
| **PGPony** (`com.pgpony.android`), do mesmo autor | OpenPGP para texto e ficheiros. Chaves v4 e v6. ML-KEM-768/1024 e ML-DSA-65/87 (pós-quântico). Chaves de hardware (YubiKey 5 NFC, Nitrokey, Token2). Procura chaves por WKD e no keys.openpgp.org. BouncyCastle 1.87, AEAD-OCB, Argon2id e Keystore | 4.8.5, de 20/12/2026. Apache-2.0. Pede acesso total à rede, aos contactos e ao arranque automático. Sem auditoria | Faz mais PGP do que esta (v6, pós-quântico, hardware), mas precisa de rede e de muitas permissões. Esta app escolheu o contrário |
| **Qichain** (Codeberg) | Uma cópia do OpenKeychain que mantém o nome do pacote da API, para as integrações com outras apps continuarem a funcionar | Não vi a data da última versão | Confirma que o OpenKeychain está parado e que há quem o queira continuar |
| **GPG Key Manager** (`com.gpgapp`) | OpenPGP só no telemóvel, sem contas nem servidores | Só a vi no resumo de uma pesquisa | — |
| **Silence** (SMS cifradas) | Cifrava SMS entre utilizadores da app | Parada: segundo o F-Droid, o código já não está disponível (lido no resumo de uma pesquisa) | Não encontrei nenhuma app de SMS cifradas mantida. A app ocupa esse lugar pelo lado do disfarce, que segue por qualquer canal |
| **Phasm** | Esteganografia em fotos, com um modo que resiste à recompressão | Android e iOS (visto no resumo de uma pesquisa) | Só imagens |

**De onde vem isto:** das páginas do F-Droid e das lojas, e dos README da StegPony e da PGPony. São
afirmações dos autores. Não li o código nem testei nenhuma destas apps.

## 2. Funcionalidades lado a lado

"Não aparece" quer dizer que a página da app não fala nisso. Não quer dizer que a app não o tenha.

| | Reczi cypher 1.11 | StegPony 1.4 | PGPony 4.8 |
|---|---|---|---|
| Funciona sem permissão de rede | Sim | Sim | Não |
| PGP de texto e ficheiros, assinar e verificar | Sim | Não (usa chaves da PGPony só para esconder) | Sim |
| Chaves v6 e pós-quântico no PGP | Não | — | Sim |
| Chaves de hardware (YubiKey, Nitrokey) | Não. Deteta-as e explica | Sim | Sim |
| Disfarce em texto | Sim: poema, código, conversa | Sim, sem dizer como | Não aparece |
| Disfarce em fotos | Não | Sim | Não aparece |
| Mensagem isco | Não. Tem o PIN de pânico, que apaga tudo | Sim | Não aparece |
| Nota de quão detetável fica | Não (só o detetor de pesquisa) | Sim | — |
| PIN da app | Sim, e o de pânico | Sim | Não aparece |
| Sem capturas de ecrã e área de transferência limpa | Sim | Sim | Não aparece |
| Troca de chaves por NFC entre telemóveis | Sim | Não aparece (o NFC é para as chaves de hardware) | Não aparece |
| Conversa privada com sigilo para a frente, negável | Sim | Não aparece | Não aparece |
| Cifra própria por cima das normalizadas | Sim (Quinas) | Não aparece | Não aparece |
| Auditoria de fora publicada | Não (as auditorias estão documentadas no repositório) | Não | Não |

**O que tiramos daqui:**
- **Duas ideias valem a pena:** a mensagem isco e a nota de detetabilidade (propostas 4 e 5).
- **As chaves de hardware e o pós-quântico são PGP:** ficam como decisão tua (propostas 6 e 7).

## 3. PGP

### 3.1 O gpg.fail (39C3, dezembro de 2025)

- Foram 14 falhas em quatro programas: GnuPG, Sequoia, age e minisign. Segundo a LWN, 11 são do
  GnuPG.
- **Nenhuma das páginas que li fala da BouncyCastle nem da PGPainless**, as bibliotecas da app.
- As que tocam no que a app faz são as das **assinaturas em texto claro** ("-----BEGIN PGP SIGNED
  MESSAGE-----"). A app produ-las em "Assinar" e verifica-as em "Verificar"
  (`core/.../Pgp.kt`: `sign`, `cleartextBlock` e `verify`).

| Falha | O que faz | Na app |
|---|---|---|
| **notsoclear** | Uma mensagem assinada de outro tipo (one-pass) vestida de texto claro. Quem verifica vê o texto de quem ataca, e a ferramenta diz "assinatura válida" para os dados originais | O ecrã mostra o texto que a biblioteca verificou, e não o que foi colado (`SignScreen.kt`: "O veredicto vale só para este texto"). **Falta:** um teste com este caso, e recusar quando o texto verificado não é igual ao texto visível no bloco |
| **notdash** | O GnuPG aceita qualquer texto depois de um cabeçalho "NotDashEscaped:" | A app recusa qualquer linha de cabeçalho que não seja "Hash:", desde a auditoria |
| **nullbyte** | Um byte nulo no cabeçalho "Hash:" esconde o texto que vem a seguir | A expressão do "Hash:" só aceita letras, algarismos e hífens, por isso recusa o byte nulo. **Falta** o teste |
| **polyglot** | Uma linha de armadura comprida demais: o GnuPG deita fora dados, e o Sequoia lê-a de outra maneira | Não sei o que a BouncyCastle faz. **Falta** o teste |
| As outras dez | detached, filename, formfeed, malleability, memcpy, noverify, sha1, trust, minisign e trustcomment | **Não as li** |

**O que o GnuPG recomenda agora** (blogue, 26 de dezembro de 2025):
- "Except for legacy purposes you should not use cleartext signatures." O conselho é usar assinaturas
  separadas, que a app já faz para ficheiros.
- E nunca assumir que o que se vê é o que foi assinado.

**Proposta 1:**
- Juntar aos testes do núcleo um caso de cada (notsoclear, notdash, nullbyte, polyglot).
- Juntar uma verificação: o texto que a biblioteca devolve tem de ser igual ao texto visível do bloco,
  depois de tirar os "- " do início das linhas e os espaços do fim.
- Se um teste falhar, a correção é de robustez: não troca o PGP nem muda formatos.

### 3.2 O PGP pós-quântico já existe noutra app

- A PGPony já oferece ML-KEM e ML-DSA, com a mesma BouncyCastle 1.87 que a app usa.
- O que o ESTADO_DA_ARTE dizia continua válido:
  - o GnuPG segue outro formato (o LibrePGP), por isso uma chave pós-quântica pode não abrir no
    GnuPG;
  - a PGPainless 1.7.8 não tem chaves v6.
- Mexe no PGP. **O meu conselho continua a ser esperar** (proposta 7).

## 4. Android

### O Pixnapping (CVE-2025-48561)

**Como funciona:**
1. Uma app maliciosa, sem permissões especiais, abre a app que quer espiar (por um "intent").
2. Põe por cima atividades meio transparentes.
3. Lê os píxeis um a um por um canal lateral da placa gráfica (o GPU.zip).

**O que se sabe:**
- O FLAG_SECURE não o trava. Nas palavras da Guardsquare: "FLAG_SECURE only prevents the display.
  The underlying rendering of the content still occurs."
- Foi demonstrado em Pixels do 6 ao 9 e num Galaxy S25, com Android 13 a 16.
- A Google corrigiu uma parte em setembro de 2025, e os investigadores encontraram maneira de a
  contornar. A Google prometeu mais para o boletim de dezembro de 2025. Não encontrei se saiu nem se
  resolveu.

**Nesta app, o risco é baixo:**
- quem abrir a app por um "intent" cai no ecrã do PIN, ou no ecrã inicial;
- as mensagens decifradas e os códigos só aparecem depois de um gesto de quem usa a app;
- o texto em claro é apagado ao fim de 5 minutos fora da app.

**A defesa que a Guardsquare propõe:**
- esconder as vistas sensíveis em `onPause` e voltar a mostrá-las em `onResume`;
- a 28 de outubro corrigiram: em alguns telemóveis com Android 15 ou mais recente, o `onPause` nem
  sempre chegava, e mudaram a maneira de o fazer. Não li a versão nova;
- o custo, aqui: com o ecrã dividido, o texto escondia-se ao usar a outra metade.

**Proposta 2:** esconder o texto em claro e os códigos quando a app deixa de estar à frente, com um
teste. É pequena e não mexe em formatos nem no PGP.

As outras defesas do Android (acessibilidade, janelas por cima, teclado, área de transferência, PIN de
pânico) estão no ESTADO_DA_ARTE, secção 7, e não mudaram.

## 5. Cifras e encriptação

### 5.1 Chaves derivadas de palavras-passe

| Onde | Hoje | OWASP (folha de 2026) | Comentário |
|---|---|---|---|
| **Backup** (`Backup.kt`) | scrypt, N = 2^15, r = 8, p = 1 (32 MiB) | Argon2id com 19 MiB, t = 2 e p = 1, ou scrypt com N = 2^17, r = 8 e p = 1 (128 MiB), no mínimo | A palavra-passe do backup é escolhida por uma pessoa, por isso o que trava as tentativas é a derivação. **Fica abaixo do mínimo.** Subir obriga a um formato novo (RECZI-BACKUP-2), mas os backups antigos continuam a abrir. O tempo no telemóvel tem de ser medido. As chaves privadas lá dentro continuam protegidas pela sua própria palavra-passe |
| **Código secreto** (`Disguise.kt`) | scrypt, N = 2^15, com as impressões digitais do par como sal | O mesmo | A app sorteia-o com cerca de 70 bits, por isso a derivação conta pouco. E a regra é não mexer na sua normalização. Nada a mudar |
| **PIN da app** (`Lock.kt`) | scrypt, N = 2^14 | — | Um PIN de 4 a 6 algarismos não aguenta tentativas fora do telemóvel, com derivação nenhuma. O próprio código o diz. O que protege é a espera entre tentativas e o PIN de pânico, e as chaves têm a sua própria palavra-passe. Nada a mudar |

### 5.2 O que as outras usam

A StegPony usa X25519, ChaCha20-Poly1305 e Argon2id, a escolha moderna habitual. A app já usa o X25519
na conversa privada, o AES-256-GCM no backup, e a Quinas mais as camadas normalizadas no disfarce. A
única coisa a aprender daqui é o Argon2id (proposta 3).

## 6. Propostas, por ordem

Todas precisam do teu OK.

1. **Os casos do gpg.fail como testes do "Verificar",** e a verificação de que o texto verificado é o
   texto visível (secção 3.1). É robustez e não muda formatos. Mas é código do PGP, por isso pergunto.
2. **Esconder o texto em claro quando a app deixa de estar à frente** (Pixnapping, secção 4). É
   pequena.
3. **Backup v2 com Argon2id (ou scrypt com N = 2^17).** É um formato novo de backup, e os antigos
   continuam a abrir. Antes de decidir, mede-se o tempo num telemóvel.
4. **Uma nota honesta de quão detetável é o disfarce,** no ecrã onde se escreve, como a da StegPony.
   - Usa os números do detetor por estilo e tamanho. Por exemplo: "quem tiver a app reconhece isto
     em 4 frases; um programa genérico, quase nunca".
   - É texto no ecrã e na ajuda. Não muda formatos.
5. **Uma mensagem isco no disfarce:** um segundo código abre uma mensagem inofensiva.
   - Precisa de ser discutida primeiro:
     - com a leitura por hash (ideia B do ponto 17), o isco pode ser uma segunda janela no mesmo
       texto, mas a mensagem fica com o dobro do tamanho;
     - no poema, é um formato novo.
   - Junta-se ao PIN de pânico: um apaga, o outro mostra outra coisa.
6. **Chaves de hardware** (YubiKey ou Nitrokey por NFC): a chave privada deixa de poder ser copiada do
   telemóvel. Mexe no PGP e dá muito trabalho.
7. **PGP pós-quântico:** esperar (secção 3.2).

## O que NÃO foi verificado

- **O código da StegPony e da PGPony:** não o li. As funções são o que os autores dizem, e nenhuma das
  duas tem auditoria.
- **O gpg.fail:** só li 4 das 14 falhas, e nenhuma página diz se já há correções. Nada do que li fala
  da BouncyCastle ou da PGPainless.
- **O que a BouncyCastle faz com linhas de armadura compridas demais** (a falha polyglot): não sei.
- **O Pixnapping:** o artigo dos investigadores não se deixou ler (o PDF veio sem texto). Não sei o
  que se passou depois de outubro de 2025, e não testei a app contra o ataque.
- **Os números da OWASP:** vêm de um resumo da página, cuja fonte em bruto no GitHub dá os mesmos
  19 MiB. Não abri a página em si.
- **O tempo do Argon2id e do scrypt com N = 2^17 num telemóvel:** está por medir.
- **O artigo português sobre SMS de alunos** (revista Interacções): o servidor deu erro duas vezes.
  Era para a outra pesquisa, a das conversas.

## Fontes

- StegPony: [F-Droid](https://f-droid.org/packages/com.stegpony.android/) e [README](https://github.com/norsehorse-dev/StegPonyAndroid).
- PGPony: [F-Droid](https://f-droid.org/en/packages/com.pgpony.android/) e [README](https://github.com/norsehorse-dev/PGPonyAndroid).
- [Qichain](https://codeberg.org/mateowoetam/qichain), [GPG Key Manager](https://f-droid.org/en/packages/com.gpgapp/), [Silence no F-Droid](https://f-droid.org/packages/org.smssecure.smssecure/), [Phasm](https://play.google.com/store/apps/details?id=com.phasm.app).
- gpg.fail: [página principal](https://gpg.fail), [notsoclear](https://gpg.fail/notsoclear), [notdash](https://gpg.fail/notdash), [nullbyte](https://gpg.fail/nullbyte), [polyglot](https://gpg.fail/polyglot); [blogue do GnuPG, 26/12/2025](https://gnupg.org/blog/20251226-cleartext-signatures.html); [LWN](https://lwn.net/Articles/1054220/) (lida só no resumo da pesquisa); [oss-security](https://openwall.com/lists/oss-security/2025/12/28/2).
- Pixnapping: [Guardsquare](https://www.guardsquare.com/blog/mititgate-pixnapping-attack-risks), [site dos investigadores](https://www.pixnapping.com/), [Kaspersky](https://www.kaspersky.com/blog/pixnapping-cve-2025-48561/54756) (lida só no resumo).
- [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html).
- No código da app: `core/src/main/kotlin/app/reczi/pgp/core/Pgp.kt` (`sign`, `cleartextBlock`, `verify`), `Backup.kt`, `Disguise.kt`, `Lock.kt`; `app/src/main/kotlin/app/reczi/pgp/SignScreen.kt`, `MainActivity.kt` (FLAG_SECURE, `onPause`, `onStart`, PIN de pânico).
