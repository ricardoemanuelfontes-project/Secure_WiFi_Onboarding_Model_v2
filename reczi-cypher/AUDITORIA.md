# Auditoria de segurança (dezembro de 2026)

Ataques conhecidos contra o Reczi cypher 1.5.0. Os ataques ao core são executáveis em
`core/src/test/kotlin/app/reczi/pgp/core/AuditoriaTest.kt`: o teste não falha, escreve "VULN", "OK"
ou "INFO" para cada caso (em `/tmp/reczi-auditoria*.txt`). Como demora uns 8 minutos, só corre
quando pedida: `gradle test -Pauditoria=1`. Os números abaixo saem dessas corridas. A app Android foi revista no
código (não havia SDK do Android neste ambiente para a correr).

**Estado na 1.6.0:** as seis correções estão feitas (ver "Correções"). Depois veio uma bateria de
ataques à 1.6 (`Ataques16Test`), que encontrou um sétimo problema, também corrigido: cópias falsas
da chave de sessão prendiam a app (achado 7).

**Estado na 1.7.0:** os ataques ao que a 1.7 trouxe (a frase sorteada, o QR do código e o teste do
backup) não encontraram nenhum problema novo, e as 16 mutações das defesas novas foram apanhadas
(ver "1.7").

## Achados

| # | Gravidade | Onde | O quê | Prova | Estado |
|---|---|---|---|---|---|
| 1 | Média | `Pgp.openPasswordBackup` | Devolve os dados tal como vieram quando a PGPainless não os reconhece como OpenPGP cifrado: "abre" com a palavra-passe errada, e "abre" um texto qualquer. Acontece com backups no formato AEAD novo (SKESKv6 + SEIPDv2), que a PGPainless 1.7.8 não suporta. Não revela segredos, porque o resultado depois não passa como chave, mas quebra a regra "ou decifra, ou recusa". O `decrypt` normal está protegido, porque confirma `isEncrypted`. | `AuditoriaTest.quintaRonda` | corrigido (1.6.0) |
| 2 | Baixa (DoS) | `Pgp.extractPublicKeys` | O regex `BEGIN.*?END` é quadrático com muitos BEGIN sem END: 144 KB demoram 1,7 s e 578 KB demoram 29 s. O texto pode chegar partilhado por qualquer app (EXTRA_TEXT, sem limite de tamanho) ou colado. | `AuditoriaTest.segundaRonda` | corrigido (1.6.0) |
| 3 | Baixa (DoS) | `MainActivity.handleShare`, colar | Não há limite para o texto partilhado ou colado: vai inteiro para `vault.reveal`, para o campo de texto e para a importação. 4 MB custam cerca de 1 s em `reveal`, mas juntam-se ao achado 2. | revisão de código | corrigido (1.6.0) |
| 4 | Baixa (UX) | `Pgp.consume` | Uma mensagem só assinada (não encriptada), dada a desencriptar, dá "Palavra-passe errada" em vez de "não está encriptada". | `AuditoriaTest.auditoria` | corrigido (1.6.0) |
| 5 | Informativa | dependências | O BouncyCastle 1.82 tem CVEs de 2026: CVE-2026-3505, -12817, -59640, -59643, -59648, -59649 e -85515. Os que testei não são alcançáveis pela app: os cortes de mensagens são recusados, o AEAD/PKESKv6 não é suportado, o Argon2 é recusado, o atributo gigante não esgota a memória, e o SHA-1 é rejeitado. Mesmo assim, convém subir para o 1.87. | `AuditoriaTest` com `-Pbc=1.87` | corrigido (1.6.0) |
| 6 | Conhecida | diálogos | Nos diálogos de confirmação, a proteção contra toques por cima só existe no Android 12+ (as sobreposições são escondidas). No 8–11 não há `guard()`. Já estava em THREAT_MODEL §6. | revisão de código | corrigido (1.6.0) |
| 7 | Média (DoS) | `Pgp.consume` | Encontrado pela bateria da 1.6, mas já existia desde que há destinatários escondidos. Por cada cópia escondida da chave de sessão, a PGPainless desbloqueia outra vez a chave privada (S2K com 65 milhões de bytes de SHA-512, ~0,4 s num portátil). Uma mensagem com 126 cópias falsas e a verdadeira demorava 47 s a abrir, e um telemóvel ficava minutos preso em "a desencriptar…". Em PGP normal não havia limite ao número de cópias; num disfarce, a Moldura deixa pôr até 127 com a chave da app, que é pública. Qualquer pessoa o pode mandar. | `Ataques16Test.fakeKeyCopiesCostLittle` | corrigido (1.6.0) |

## Ataques que falharam (comportamento correto)

| Ataque | Resultado |
|---|---|
| Mensagem cortada no fim (CVE-2026-85515), 847 cortes em mensagens de 150 B e de 300 KB | todos recusados |
| SED sem MDC (a base do EFAIL) | recusado |
| AEAD/OCB (SEIPDv2) para chave v4 | não suportado ("Version 6 PKESKs are not yet supported"): a superfície está fechada |
| Bomba de compressão (200 MB de zeros) | recusada em 1,1 s (limite de 4 MB) |
| Compressão aninhada 300 níveis | recusada |
| Assinatura de um impostor com o mesmo nome | "assinante desconhecido" |
| Assinatura transplantada para outro texto | "inválida" |
| Assinatura com SHA-1 | "rejeitada" |
| Literal extra depois da assinatura | recusado |
| Texto assinado em claro: texto acrescentado depois, ou segundo bloco | mostra só o texto assinado |
| Texto assinado em claro: texto injetado no cabeçalho ou antes do texto | recusado |
| Atributo de utilizador com 2 GB declarados (CVE-2026-59649) | descartado, sem esgotar a memória |
| 20 000 certificações repetidas | limpa em 141 ms |
| Contacto RSA-1024 | recusado ao importar |
| KO (Key Overwriting): parte pública da subchave trocada | não assina |
| Argon2 a pedir 2 TB (CVE-2026-59648) | recusado em 12 ms |
| Backup completo: nomes com `../` ou trocados | não há travessia de pastas: cada nome tem de bater com a impressão digital, e o cofre usa nomes de ficheiro aleatórios |
| QR: 40 partes forjadas | montam, e a seguir passam pela validação normal das chaves |
| Texto colado de 4 MB (palavras ou base64) em `reveal` | 0,8 a 1 s, sem falhar |

## App Android (revisão de código)

Está certo:

- sem Internet;
- só recebe texto partilhado (sem EXTRA_STREAM, por isso não há roubo de ficheiros por `content://`);
- `taskAffinity=""` (contra o StrandHogg);
- sem backup do Android;
- FLAG_SECURE e sobreposições escondidas, também nos diálogos;
- teclado sem aprendizagem e autofill excluído;
- área de transferência marcada como sensível e limpa sozinha;
- sem `Log`;
- o ficheiro decifrado é apagado se a decifra falhar;
- PIN com scrypt e esperas que crescem, contadas pelo tempo desde o arranque, por isso mudar o relógio não as encurta;
- arranque que falha fechado.

## Correções (feitas na 1.6.0)

Cada correção tem um teste que falha sem ela. Confirmei-o por mutação: tirei a correção,
corri o teste e vi-o falhar, depois repus o ficheiro e comparei-o byte a byte com o original.

| # | O que mudou | Teste | Sem a correção |
|---|---|---|---|
| 1 | `openPasswordBackup` só aceita backups cifrados com palavra-passe e só devolve o que foi de facto decifrado. O formato AEAD novo e um texto qualquer dão "Isto não é um backup cifrado com palavra-passe que eu saiba abrir." | `AuditoriaCorrecoesTest.passwordBackupOpensOrRefusesNeverReturnsTheInputAsIs` | falha |
| 2 | `extractPublicKeys` procura com `indexOf` (linear), em vez do regex. 578 KB com 16 000 BEGIN sem END: de 29 s para menos de 1 s (o limite do teste). Um segundo teste compara o resultado com o do regex antigo em textos misturados ao acaso. | `extractPublicKeysIsLinearWithManyBeginsAndNoEnd`, `extractPublicKeysGivesTheSameResultAsBefore` | falha (1 min 14 s) |
| 3 | Limite para o texto partilhado com a app e para o colado: 1 048 576 caracteres (`MAX_INPUT_TEXT`), com um aviso a explicar. Ficou abaixo dos 4 MB propostos: uma mensagem curta fica muito longe (o disfarce mais comprido, diário de viagem com chave RSA, anda pelos 50 000 caracteres). Uma mensagem longa disfarçada em prosa pode passar (o diário de viagem gasta ~29 caracteres por byte, por isso 35 KB de texto já passam): ao escrever, a app avisa e sugere o código (1,3 caracteres por byte) ou o PGP normal. | `AttackTest.hugeSharedOrPastedTextIsRefused` (app) | falha, tanto sem o limite na partilha como sem o limite ao colar |
| 4 | Uma mensagem só assinada diz "não está encriptada"; uma encriptada só com palavra-passe diz que é para uma palavra-passe e não para uma chave. Antes, as duas davam "palavra-passe errada". | `signedOnlyOrPasswordOnlyMessageSaysWhyInsteadOfWrongPassword` | falha |
| 5 | BouncyCastle 1.87, forçado por cima da PGPainless 1.7.8, com os checksums confirmados na Maven Central (`gradle/verification-metadata.xml`). | `bouncyCastleIsAtLeast187` | falha com `-Pbc=1.82` |
| 6 | `showSecure()`: nos diálogos de escolha (os que têm "Cancelar"), o botão principal e as listas ignoram toques enquanto outra app desenha por cima, em todas as versões (Android 8+), e um aviso explica porquê. Os avisos só com "OK" ficam livres, para nunca prenderem ninguém. | `AttackTest.choiceDialogsIgnoreTapsThroughOverlays` (app); os mesmos toques sem nada por cima têm de passar, para o teste provar que os toques chegam | falha, tanto sem a proteção do botão como sem a da lista |
| 7 | A chave abre-se uma vez por subchave, antes de a PGPainless experimentar as cópias: cada cópia a mais passa a custar uma operação de X25519 (~2 ms). E acima de 64 cópias que obriguem a experimentar uma chave tua (`Pgp.MAX_KEY_COPIES`), a mensagem é recusada com uma explicação. 63 falsas e a verdadeira: de 24,6 s para 0,56 s. Com 127, é recusada em 20 ms. A cópia aberta só existe em memória, durante a desencriptação. | `Ataques16Test.fakeKeyCopiesCostLittle` | falha (24,6 s; sem o limite, falta a explicação) |

As correções 3 e 6 são da app e têm testes na `AttackTest` (Robolectric, no computador). Na 1.6.0,
a suíte da app passou toda (48 testes), e a do núcleo também (140 testes; 6 são estudos que só correm
quando pedidos). Na 1.7.0 passaram as duas: 56 testes na app e 151 no núcleo, com os mesmos 6 estudos
de fora.

Efeito secundário da correção 7: uma mensagem normal (assinada, destinatários escondidos) abre em
391 ms em vez de 1109 ms (medianas de 5, neste portátil). Antes, a chave abria até três vezes (uma para confirmar a palavra-passe e uma por cada cópia experimentada); agora abre uma.

## Bateria da 1.6 (`Ataques16Test`)

Ataques ao que a 1.6 trouxe de novo: o disfarce v4 com a Moldura, a conversa e o "Responder". As
mensagens são reais: a Ana, o Rui e a Carla, com a mesma frase secreta entre a Ana e o Rui e entre a
Ana e a Carla. Corre com a suíte normal.

| Ataque | Resultado |
|---|---|
| Mudar um bit, em todas as posições (4264 alterações: mensagem normal com a chave da app, compacta com código) | todas recusadas |
| Cortar no início ou no fim, em todos os tamanhos; acrescentar 1 a 48 bytes | tudo recusado |
| Mexer nas frases da conversa: tirar, repetir, trocar (1021 alterações numa corrida) | 1008 recusadas; 13 dão exatamente os mesmos bytes (frases só de ligação, como "Fica bem."); nenhuma abre outra mensagem |
| Acrescentar uma frase no fim ("Viste a Rita?") | abre com os mesmos bytes; o "Responder" passa a responder à frase que se vê no fim (ver limites) |
| 5000 mensagens forjadas ao acaso, com tamanhos reais | nenhuma abre |
| A mesma mensagem disfarçada 4000 vezes, com a chave da app e com código | os nonces nunca se repetem; nenhum byte, em nenhuma posição, tem padrão (pior qui-quadrado 337 e 323, para 255 graus de liberdade; o teste aceita até 400) |
| Fins da conversa em 2000 mensagens | pergunta 498, pedido 511, notícia 481, convite 510. Antes desta bateria, 4 em cada 10 acabavam num convite: era uma marca, e foi corrigida |
| "Responder" com a mesma frase secreta em dois contactos | cada mensagem vai para quem a fechou; a chave da app (que toda a gente tem) nunca dá "Responder" a ninguém |
| Ler o tipo da última frase de textos hostis com 1 milhão de caracteres | 35 a 174 ms, sem rebentar |
| Os 7 pontos de ordem baixa do X25519 numa cópia da chave de sessão | recusados ("danificada"), sem usar um segredo nulo |
| Cópias falsas da chave de sessão | **achado 7**, corrigido |
| Quinas com o nonce de 12 bytes e 4 zeros: nonces a um bit de distância | metade dos bits da saída mudam (média a menos de 0,5% de 50%), em 300 chaves × 20 bits |

### Mutação das defesas novas

Para cada defesa nova, estraguei o código de propósito e corri os testes. Uma defesa que nenhum
teste apanha é uma defesa que pode desaparecer sem ninguém dar por isso. Apanharam as 11 (7 no
núcleo, 4 na app). Depois de cada uma, o ficheiro voltou ao original, confirmado byte a byte.

| Mutação | Apanhada por |
|---|---|
| M1: sem a etiqueta de fora (4 bytes) | 9 testes falham |
| M2: nonce fixo | `sameMessageNeverLooksTheSame` |
| M3: o "Responder" vai para o primeiro contacto que tem código, e não para o do código que abriu | `replyTargetComesOnlyFromTheCodeThatOpenedIt` |
| M4: o fim da conversa escolhido entre todos os moldes de fim, sem sortear antes o tipo (fins desequilibrados) | `endingsAreSpreadOverTheFourActs` |
| M5: sem abrir a chave uma vez | `fakeKeyCopiesCostLittle` (24,6 s) |
| M6: sem o limite de 64 cópias | `fakeKeyCopiesCostLittle` (a recusa perde a explicação) |
| M7: `lastAct` sem confirmar que o texto é mesmo um disfarce | `ConversaTest.inTheDisguiseWithASecretCode` |
| M8 (app): sem a proteção no botão principal dos diálogos de escolha | `AttackTest.choiceDialogsIgnoreTapsThroughOverlays` |
| M9 (app): sem a proteção nas listas dos diálogos | `AttackTest.choiceDialogsIgnoreTapsThroughOverlays` |
| M10 (app): sem o limite no texto partilhado | `AttackTest.hugeSharedOrPastedTextIsRefused` |
| M11 (app): sem o limite no texto colado | `AttackTest.hugeSharedOrPastedTextIsRefused` |

### Limites medidos

Estes não são falhas de código: são o que o desenho permite, e ficam escritos para ninguém contar com
mais do que isto.

- **Quem conhece a app reconhece o disfarce.** As listas de palavras são públicas (a app é o próprio
  dicionário). Com elas, um texto disfarçado lê-se até ao fim, e um texto escrito por uma pessoa para
  na primeira palavra que não está nas listas. Exigindo 100 bytes lidos: 40 de 40 disfarces
  reconhecidos, 0 de 12 textos normais. Com código secreto, quem conhece a app não abre a mensagem,
  mas sabe que é do Reczi cypher.
- **O código secreto vale o que a frase valer.** Quem apanha uma mensagem e conhece as chaves públicas
  do par pode experimentar frases sem ninguém saber, a 150 ms por tentativa neste processador (scrypt,
  32 MB por tentativa). "benfica1904" caiu à 6.ª tentativa de um dicionário pequeno. Cai só a camada
  de fora: por dentro está o PGP, que só a chave privada abre, e os destinatários continuam escondidos.
- **Texto acrescentado no fim de um texto disfarçado** abre na mesma, com os mesmos bytes (o fim tem
  espaço para uns bits a mais). O conteúdo e o remetente não mudam; só o "Responder" da conversa
  passa a responder à última frase que se vê.
- **Repetição:** uma mensagem reenviada mais tarde abre outra vez, igual. A app não guarda o que já
  abriu (de propósito: não deixa rasto).
- **"Fechada com o código" não é uma assinatura.** No modo compacto, o "Responder" vai para o contacto
  cujo código abriu a mensagem. Mostra que veio de alguém que sabe a frase. Até à 1.7, a mesma frase
  podia servir para dois contactos e um deles podia passar pelo outro; desde a 1.8 a app recusa-o.
  Só a assinatura prova quem escreveu.

## 1.7: frase sorteada, QR do código e teste do backup

A 1.7 trouxe três coisas que se podem atacar: a frase do código sorteada pela app, o QR que a leva
ao outro telemóvel, e o teste de um backup (que a app também faz sozinha ao gravar). Os ataques
estão em `CodeWordsTest` e `InspectBackupTest` (núcleo) e em `AppFlowTest` e `PrivacyFlowTest`
(app), e correm com a suíte normal.

| Ataque | Resultado |
|---|---|
| Procurar viés no sorteio: 14 629 frases (102 403 palavras) | as 1024 palavras saem todas, e o qui-quadrado fica abaixo do limite (a média é 1023; o teste aceita até 1300) |
| Trocar o gerador por um fixo | sai sempre a mesma frase: o sorteio usa só o número que o gerador dá |
| Frases que um ataque experimenta primeiro: "benfica1904", "slb 1904 campeão sempre", só algarismos, "password", sequências, menos de 4 palavras | todas dão aviso; 50 frases sorteadas não dão nenhum |
| QR com a marca do código e uma frase fora do tipo: maiúsculas, acentos, dois espaços, espaço no início ou no fim, 3 ou 17 palavras, mudança de linha, curta, 161 letras | todos recusados |
| A mesma frase com outra marca (0, 1, 3, "q") | recusada |
| QR de um código dado ao leitor de chaves | recusado, com a indicação de onde se lê |
| QR de uma chave dado ao leitor de códigos; um texto qualquer; um carácter mudado a meio | recusados |
| QR disfarçado sem nada dentro | recusado sem rebentar, nos dois leitores |
| Backup forjado com a palavra-passe certa: chave com o nome de outra, chave sem palavra-passe, lixo, contacto com o nome trocado, códigos de contactos que não vêm ou com o tamanho errado, notas mal formadas | o teste não conta nada, e o restauro também não traz nada (os dois usam as mesmas regras) |
| Backup com a palavra-passe errada, ou com um byte mudado | "O backup NÃO abre" |
| Testar um backup com a chave de outra pessoa | diz o que lá está e não importa nada |
| Gravar um backup cuja chave não voltaria num restauro | a gravação falha e o ficheiro é apagado |

### Mutação das defesas da 1.7

Foram apanhadas as 16 (10 no núcleo, 6 na app). Depois de cada uma, o ficheiro voltou ao original,
confirmado byte a byte. Duas defesas ainda não tinham um teste que falhasse sem elas, e ganharam um
antes das mutações: a marca do QR do código (M17) e, ao gravar, a recusa de um backup que não
traria as chaves (M25).

| Mutação | Apanhada por |
|---|---|
| M12: o sorteio só usa 1000 das 1024 palavras (viés) | `everyWordIsEquallyLikely`, `theDrawIsTheRandomNumberAndNothingElse` |
| M13: o sorteio usa `java.util.Random` em vez do gerador seguro | `theDrawIsTheRandomNumberAndNothingElse` |
| M14: uma frase sorteada deixa de ser reconhecida como sorteada | `generatedPhrasesHaveSevenWordsFromTheList` |
| M15: o aviso sem a regra dos clubes | `weakPhrasesAreFlagged` |
| M16: o aviso sem a regra do ano | `weakPhrasesAreFlagged` |
| M17: ler o QR do código sem ver a marca | `otherQrsAreNotACode` |
| M18: ler o QR do código sem ver os caracteres | `otherQrsAreNotACode` |
| M19: o leitor de chaves aceita o QR de um código | `otherQrsAreNotACode` |
| M20: o teste do backup conta chaves sem palavra-passe | `InspectBackupTest.onlyWhatARestoreWouldBringCounts` |
| M21: o teste do backup conta códigos de contactos que não vêm no backup | `InspectBackupTest.onlyWhatARestoreWouldBringCounts` |
| M22 (app): o código secreto vem desligado | `PrivacyFlowTest.secretCodeComesOnAndStaysOffOnceTurnedOff` |
| M23 (app): um formato retirado, guardado de antes, passa a PGP normal em vez de poema | `PrivacyFlowTest.oldPlainPrefsMoveIntoTheVault`, `onlyThreeFormatsAreWritten`, `AppFlowTest.replyToAChatUsesThePoemAndTheCode` |
| M24 (app): a conversa volta ao menu de escrita | `PrivacyFlowTest.onlyThreeFormatsAreWritten` |
| M25 (app): o ensaio ao gravar só vê se o backup abre, e não se traz as chaves | `AppFlowTest.savingABackupRehearsesTheRestore` |
| M26 (app): testar um backup importa-o | `AppFlowTest.testingABackupImportsNothing` |
| M27 (app): uma frase escrita fraca não dá aviso | `AppFlowTest.weakTypedSecretCodeWarns` |

### Limites da 1.7

- **O aviso de frase fraca só apanha o óbvio.** Uma frase sem razão à vista não fica forte por isso,
  e quem escolhe "Usar mesmo assim" fica com a frase que escreveu. Só a frase sorteada tem os 70
  bits garantidos.
- **O QR do código vai disfarçado com a chave da app, que é pública.** Quem o fotografar com a app,
  ou conhecer o formato, lê a frase. Serve para passar a frase em pessoa, de um telemóvel para o
  outro. O ecrã da frase está protegido contra capturas, e a app recusa ler o código de uma
  fotografia, para não ficar uma imagem da frase na galeria.
- **O ensaio confirma o ficheiro, não o sítio onde ficou.** Se o ficheiro se perder ou se estragar
  depois, só um novo "Testar um backup…" o descobre.

## Palavras de duplo sentido nos formatos antigos

A bateria também passou as listas a pente fino. A conversa não tem nenhuma das palavras proibidas
(`ConversaTest.noDoubleMeaningWords`): o "mousse de chocolate" deu lugar a "pastéis de nata". Nos
formatos já publicados ficaram algumas, que não se podem mudar sem partir as mensagens antigas
(cada lista está presa pelo SHA-256): no futebol, "aguenta a carga"; na crónica, o provérbio "a
cavalo dado…" e o "mousse de chocolate" (também no diário de viagem); no poema, "cavalo", "pó" e
"entrega"; nas palavras antigas, "neve" e "cavalo". Para as tirar, só um formato novo.
