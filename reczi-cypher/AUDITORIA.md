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

**Estado na 1.8.0:** uma revisão às cegas confirmou cinco problemas e deu outros três como
prováveis; foram todos corrigidos (achados 8 a 15). Os ataques ao poema novo e à conversa privada
não encontraram nenhum. Das 32 mutações das defesas novas, 31 foram apanhadas; a que sobrou é
equivalente (ver "1.8").

**Depois da 1.8.0 (pesquisa de dezembro):** os três ataques ao Double Ratchet publicados em 2026
foram tentados contra a conversa privada, e nenhum passa. Há agora um teste para cada um, e as
quatro mutações foram apanhadas (ver "Os ataques de 2026 ao Double Ratchet"). A pesquisa está em
`pesquisa/ESTADO_DA_ARTE.md`.

**Estado na 1.9.0:** a conversa privada ficou ligada às chaves PGP (versão 2) e as chaves saltadas
passaram a ter prazo. Os ataques da 1.8 que o código sozinho permitia foram provados primeiro na 1.8
e deixam de passar na versão 2. Os testes e as releituras da 1.9 encontraram seis defeitos no próprio
código novo antes de sair, e três defesas sem teste; foram todos corrigidos, cada um com um teste. Na
corrida final das mutações (gerada por script, em "1.9"), 26 de 27 foram apanhadas, cada uma pelo
teste que lhe estava destinado; a que sobrou é equivalente.

**Estado na 1.10.0:** chegaram as chaves de fora (pontos 13, 14 e 15), e a app continua sem
Internet. Os testes encontraram um defeito que vinha de trás (a validade só contava a chave
principal) e dois conflitos do desenho novo com defesas antigas. Duas releituras do código novo como
um atacante encontraram, de cada vez, formas de uma chave falsa escapar ao aviso, e a segunda
encontrou também um defeito de tempo na normalização do Unicode, que estava na leitura do poema e da
prosa desde a 1.2 (a auditoria de dezembro não o apanhou: foi um erro meu). Foram todos corrigidos
antes de sair, cada um com um teste que falhou primeiro. Na corrida final das mutações (gerada por
script, em "1.10"), as 41 foram apanhadas, cada uma por um dos testes que lhe estavam destinados.

**Estado na 1.11.0:** chegou a chave pública por NFC (ponto 16), com uma permissão nova (`NFC`) e um
serviço que só o sistema pode chamar e que só está ligado com o ecrã de partilha aberto. A app
continua sem Internet. Antes de sair apanharam-se onze erros meus ou do instrumento (ver "1.11"),
entre eles uma frase errada no plano ("nos dois sentidos com um toque"), um teste que voltava a
ligar o que media, o teste da porta da frente, que não via componentes desligados, e uma defesa
contra um relé que assentava num comportamento sem teste. Nas mutações (corrida final, toda no
commit 552134f): 35 mutações (17 no núcleo, 18 na app), as 35 apanhadas, cada uma por um dos testes
que lhe estavam destinados.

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
| Texto colado de 4 MB (palavras ou base64) em `reveal` | 0,8 a 1 s, sem falhar (com marcas combinantes alternadas prendia, e isso não foi experimentado: ver 1.10, defeito 6) |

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
de fora. Na 1.9.0 também passaram as duas: 64 funções de teste na app e 230 no núcleo, das quais 7
são estudos que só correm quando pedidos. Na 1.10.0 também: 74 na app e 255 no núcleo, com os mesmos
7 estudos. As contagens foram tiradas por script dos resultados do JUnit, numa corrida feita do zero.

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

## 1.8: poema novo, conversa privada e revisão às cegas

A 1.8 trouxe três coisas que se podem atacar:

- o selo v5 e o leitor do poema novo;
- a conversa privada (Double Ratchet sobre o código secreto, sem PGP);
- as correções de uma revisão às cegas.

Os ataques estão em `CancioneiroTest`, `ConversaPrivadaTest` e `RevisaoCegaTest` (núcleo) e em
`ConversaPrivadaAppTest` e `RevisaoCegaAppTest` (app), e correm com a suíte normal.

### Revisão às cegas

Um agente novo leu o código à procura de problemas, sem ver o histórico nem estas auditorias. A
revisão foi feita antes de a conversa privada e o poema novo existirem na app, por isso não os viu.

- **Confirmados:** cinco problemas, cada um com um teste que falhava.
- **Prováveis:** outros três.
- **Gravidade:** a que a revisão deu.
- **Estado:** foram todos corrigidos.

| # | Gravidade | Onde | O quê | Teste |
|---|---|---|---|---|
| 8 | Média | `Pgp.verify`, ecrã Assinar e verificar | O ecrã dava "VERIFICADA" ao lado do texto colado, que podia ter partes não assinadas, e nunca mostrava o que a assinatura cobre. A biblioteca aceitava cabeçalhos inventados por cima do texto ("Nota: afinal são 1000 euros"), texto depois da assinatura e um segundo bloco. Agora o cabeçalho só pode ter "Hash:", o texto depois da assinatura fica de fora com um aviso, e o ecrã mostra o texto assinado. | `RevisaoCegaTest.cleartextInjectionsAreRefusedOrFlagged`, `textAfterTheSignatureIsFlaggedAndLeftOut`; `RevisaoCegaAppTest.theVerdictComesWithTheSignedTextOnly` |
| 9 | Baixa | `Vault.setCode` | Com a mesma frase em dois contactos, um deles fechava mensagens com o código do outro, e a app dizia que vinham do outro. Agora a frase é recusada, com o nome do contacto que já a tem. | `RevisaoCegaTest.theSamePhraseWithTwoContactsIsRefused` |
| 10 | Baixa | `CodeWords` | Sete palavras da lista nunca davam aviso, mesmo repetidas ("vida vida vida…", uns 10 bits). Agora as repetidas dão aviso, e o sorteio nunca repete palavras. | `RevisaoCegaTest.repeatedListWordsAreFlaggedAsWeak` |
| 11 | Baixa | `Vault.importBackup` | Restaurar o backup de outra pessoa marcava como verificados contactos que já cá estavam por verificar, e punha-lhes o código dela. Agora a verificação e os códigos só entram para contactos novos. | `RevisaoCegaTest.someoneElsesBackupDoesNotTouchMyExistingContacts` |
| 12 | Baixa | `ClipboardClearReceiver` | A limpeza dos 45 s apagava o que outra app tivesse copiado entretanto (por exemplo um código do banco). Agora só apaga a cópia da app. | `RevisaoCegaAppTest.clipboardClearOnlyRemovesWhatTheAppCopied` |
| 13 | Baixa (provável) | ecrã | Uma mensagem de 886 caracteres abre em 4 MB de texto, que iam todos para o ecrã. Agora o ecrã mostra o início e diz quantos caracteres tem. | `RevisaoCegaAppTest.hugeTextIsCutOnScreen` |
| 14 | Baixa (provável) | `Pgp.displayName`, `Pgp.generate` | U+2028 e U+2029 podem mudar de linha num ecrã sem serem caracteres de controlo: um nome podia simular uma segunda linha ("… VERIFICADA - assinada por Alice"). Agora passam a espaço, e uma chave nova não os aceita. | `RevisaoCegaTest.namesCannotBreakLines` |
| 15 | Informativa (provável) | bloqueio da app | O desbloqueio da app aceitava biometria fraca, ao contrário da palavra-passe com impressão digital. Agora só aceita a forte, ou o PIN do telemóvel. | revisão de código |

A revisão também achou quatro afirmações da documentação exageradas ou em falta, e foram corrigidas:

- **"Qualquer alteração a um disfarce é recusada."** Sem código secreto, a chave da etiqueta é
  pública: quem tem a app pode mudar o PGP de dentro e voltar a fechá-lo. O conteúdo não se forja
  (`RevisaoCegaTest.noCodeDisguiseCanBeResealedLimit`).
- **"As notas vivem só neste telemóvel."** O backup completo leva-as.
- **"Os leitores são Kotlin puro."** Um QR lido de uma imagem passa antes pelo descodificador de
  imagens do Android, que é código nativo.
- **Faltava dizer que uma mensagem assinada pode ser reencriptada** para outra pessoa, que a vê como
  assinada por ti. É assim no OpenPGP.

O que a revisão atacou e aguentou:

- **A Quinas:** uma cópia em Python bate com os vetores de teste, e um bit mudado espalha-se por
  completo em 3 a 4 das 21 voltas.
- **Nonces e chaves**, a **Moldura** e as **listas de palavras**.
- **Os leitores e as verificações do PGP.**
- **Os backups, o PIN e o manifesto.**

### Ataques ao poema novo e à conversa privada

| Ataque | Resultado |
|---|---|
| Mudar cada bit de um selo v5 (nonce, etiqueta e corpo), com a chave da app e com código | todos recusados |
| Acrescentar bytes no fim do selo | ignorados: a etiqueta cobre só o corpo, porque o leitor pode apanhar versos a mais no fim |
| Saber o tamanho da mensagem pelo poema | só se vê o degrau: 8 degraus por oitava, no máximo 12,5% acima do necessário |
| Textos hostis ao leitor do poema: vazio, 1,2 MB de "o mar canta", 50 000 "é", caracteres inválidos, 2000 caracteres Unicode ao acaso, um poema ao contrário | nenhum rebenta e nenhum abre; cada um demora menos de 5 s |
| Conversa privada: mudar cada bit de uma mensagem, cortá-la, acrescentar 1 byte | todas recusadas, e o estado guardado não muda |
| Repetir uma mensagem, também uma que chegou fora de ordem, ou o começo de uma conversa | cada uma abre uma só vez |
| Saltar mais de 50 mensagens de uma vez (para obrigar o telemóvel a calcular milhares de chaves) | recusado; nunca ficam guardadas mais de 200 chaves saltadas |
| 207 mensagens forjadas: vazias, curtas, 5000 bytes ao acaso, contadores no máximo | nenhuma abre e nenhuma rebenta; tudo em menos de 10 s |
| Chaves de ordem baixa do X25519 no cabeçalho | recusadas; com um estado roubado, também não forçam chaves conhecidas |
| Copiar o telemóvel mais tarde e abrir mensagens antigas guardadas | não abrem (sigilo futuro) |
| Ler com um estado roubado | deixa de dar depois de uma ida e volta (cura) |
| Os dois começam a conversa ao mesmo tempo | ficam numa só conversa |
| Código errado; estado guardado estragado | não abre nada; o estado estragado é recusado |

### Mutação das defesas da 1.8

Das 32 mutações (25 no núcleo, 7 na app), foram apanhadas 31. A que sobreviveu (M41) é equivalente:
tira uma verificação que a BouncyCastle já faz. Depois de cada uma, o ficheiro voltou ao original.
Duas (M37 e M47) deram primeiro erro de compilação, porque a mutação partia o Kotlin; foram
reescritas e repetidas, e as duas foram apanhadas.

| Mutação | Apanhada por |
|---|---|
| M28: o selo abre sem ver a etiqueta | `CancioneiroTest.seal5RefusesEveryChangeButIgnoresTrailingBytes`, `CancioneiroTest.hostileTextsNeverBreakTheReader` |
| M29: sem tamanhos fixos (o tamanho da mensagem fica à vista) | 4 testes falham, entre eles `CancioneiroTest.bucketSizes` |
| M30: a etiqueta cobre também o lixo do fim do poema | `CancioneiroTest.seal5RefusesEveryChangeButIgnoresTrailingBytes`, `CancioneiroTest.aConversationInPoems`, `CancioneiroTest.throughTheDisguiseWithAndWithoutCode` |
| M31: a conversa usa as chaves do poema (sem separação) | `ConversaPrivadaTest.theFormatIsTheDocumentedOneAndNeverChanges`, `ConversaPrivadaTest.theChatSeal`, `ConversaPrivadaTest.throughTheVault` |
| M32: o desafio ignora o título | `CancioneiroTest.theReplyAnswersInDesgarrada` |
| M33: o último verso pode acabar em dois pontos ou vírgula | `CancioneiroTest.itLooksLikeAPoem` |
| M34: o desafio não chega ao Responder (PGP) | `CancioneiroTest.aConversationInPoems` |
| M35: AD sem o cabeçalho | `ConversaPrivadaTest.theFormatIsTheDocumentedOneAndNeverChanges`, `ConversaPrivadaTest.tamperedMessagesAreRefusedAndChangeNothing`, `ConversaPrivadaTest.hostileMessagesNeverBreakIt` |
| M36: uma mensagem saltada abre mais de uma vez | `ConversaPrivadaTest.eachMessageOpensOnlyOnce` |
| M37: repetir o começo de uma conversa reabre-o | `ConversaPrivadaTest.eachMessageOpensOnlyOnce`, `ConversaPrivadaTest.aRestartedConversationIsAdoptedAndTheOldOneEnds`, `ConversaPrivadaTest.throughTheVault` |
| M38: sem limite de mensagens saltadas | `ConversaPrivadaTest.tooManySkippedMessagesAreRefused`, `ConversaPrivadaTest.hostileMessagesNeverBreakIt` |
| M39: desempate: adota sempre a conversa do outro | `ConversaPrivadaTest.bothStartingAtTheSameTimeEndsInOneConversation` |
| M40: abrir muda o estado dado (sem cópia) | 4 testes falham, entre eles `ConversaPrivadaTest.aStolenStateStopsWorkingAfterARoundTrip` |
| M41: sem a verificação explícita de ordem baixa | **sobreviveu** (equivalente: a BouncyCastle já recusa estas chaves, como mostra `lowOrderKeysAreRefused`) |
| M42: enviar não guarda o estado (a chave repetia-se) | `ConversaPrivadaTest.throughTheVault` |
| M43: receber não guarda o estado (abria outra vez) | `ConversaPrivadaTest.throughTheVault` |
| M44: o estado da conversa vai no backup | `ConversaPrivadaTest.throughTheVault` |
| M45: mudar o código não acaba a conversa | `ConversaPrivadaTest.throughTheVault` |
| M46: apagar o contacto não apaga a conversa | `ConversaPrivadaTest.throughTheVault` |
| M47: a mesma frase com dois contactos é aceite | `RevisaoCegaTest.theSamePhraseWithTwoContactsIsRefused` |
| M48: o backup de outra pessoa mexe nos contactos que já cá estavam | `RevisaoCegaTest.someoneElsesBackupDoesNotTouchMyExistingContacts` |
| M49: palavras repetidas sem aviso | `RevisaoCegaTest.repeatedListWordsAreFlaggedAsWeak` |
| M50: o sorteio pode repetir palavras | `RevisaoCegaTest.repeatedListWordsAreFlaggedAsWeak`, `CodeWordsTest.weakPhrasesAreFlagged` |
| M51: o cabeçalho do texto assinado aceita outras linhas | `RevisaoCegaTest.cleartextInjectionsAreRefusedOrFlagged` |
| M52: texto depois da assinatura sem aviso | `RevisaoCegaTest.textAfterTheSignatureIsFlaggedAndLeftOut`, `RevisaoCegaTest.cleartextInjectionsAreRefusedOrFlagged` |
| M53 (app): a área de transferência apaga o que outra app copiou | `RevisaoCegaAppTest.clipboardClearOnlyRemovesWhatTheAppCopied` |
| M54 (app): texto enorme no ecrã sem corte | `RevisaoCegaAppTest.hugeTextIsCutOnScreen` |
| M55 (app): conversa privada ligada por omissão | `ConversaPrivadaAppTest.theOptionNeedsACodeAndIsRememberedForTheContact` |
| M56 (app): assinar fica ligado na conversa | `ConversaPrivadaAppTest.theOptionNeedsACodeAndIsRememberedForTheContact` |
| M57 (app): Encriptar ignora a conversa | `ConversaPrivadaAppTest.receiveOnceAndReplyInTheConversation` |
| M58 (app): Ler não tenta a conversa | `ConversaPrivadaAppTest.receiveOnceAndReplyInTheConversation` |
| M59 (app): Responder a uma conversa sai em PGP | `ConversaPrivadaAppTest.receiveOnceAndReplyInTheConversation` |

### Limites da 1.8

- **Na conversa privada, o código é tudo.** Quem souber a frase e apanhar as mensagens lê-as até à
  primeira resposta. Também pode fazer-se passar por um dos dois, ou recomeçar a conversa. Não há
  chave de longo prazo nem assinatura: é o preço de não usar o PGP.
- **Cada mensagem da conversa abre uma vez, e o estado não vai no backup.** Depois de restaurar um
  backup, a conversa recomeça; as mensagens antigas já não abrem.
- **O sigilo futuro conta com o telemóvel.** A app apaga as chaves usadas, mas a memória flash pode
  guardar cópias antigas durante algum tempo.
- **O tamanho distingue a conversa do PGP.** Uma mensagem curta da conversa tem um corpo de menos de
  128 bytes, coisa que o poema PGP nunca tem. Quem tem a app vê qual é pelo tamanho, não pelo
  conteúdo.
- **Sem código, o disfarce pode ser refeito** (`RevisaoCegaTest.noCodeDisguiseCanBeResealedLimit`).
  A etiqueta usa então a chave da app, que é pública: quem tem a app pode mudar os bytes PGP de um
  disfarce e voltar a fechá-lo. O conteúdo não se forja, porque a integridade e a assinatura são as
  do OpenPGP.

## Os ataques de 2026 ao Double Ratchet

Cheval, Jacomme e Richards (IEEE S&P 2026) provaram o Double Ratchet com o ProVerif e encontraram
três ataques ao sigilo para trás: um na especificação e dois na libsignal. Foram tentados, um a um,
contra a conversa privada (`ConversaPrivadaTest`):

| Ataque | Porque não passa aqui | Teste |
|---|---|---|
| Corrente vazia: quem começa ainda não tem corrente de receção, e uma chave tirada de um valor vazio é conhecida de todos | Sem corrente, `advance` falha | `theEmptyChainAttackIsRefused` |
| Repetição com a chave escrita de outra maneira: o X25519 ignora o bit 255, por isso há duas escritas com o mesmo segredo | O cabeçalho inteiro, tal como vem escrito, é autenticado pelo Poly1305 | `aReplayWithTheKeyWrittenDifferentlyIsRefused` |
| Estado fraco: um começo novo que só abria com a sessão antiga ficava guardado, com uma chave de médio prazo | Um começo só fica se a mensagem abrir com ele, e o estado nunca guarda as chaves iniciais | `aHalfBuiltConversationIsNeverKept` |

As defesas já lá estavam; os testes prendem-nas. Cada mutação tirou uma defesa, e o ficheiro voltou
ao original depois de cada uma (`cmp` confirmou):

| Mutação | Apanhada por |
|---|---|
| M60: tirar chaves de uma corrente vazia (zeros), em vez de falhar | `theEmptyChainAttackIsRefused` |
| M61: o Poly1305 autentica o cabeçalho com a chave "normalizada" (sem o bit 255) | `aReplayWithTheKeyWrittenDifferentlyIsRefused`, `tamperedMessagesAreRefusedAndChangeNothing` |
| M62: um começo que não abre fica guardado na mesma | `aHalfBuiltConversationIsNeverKept` e mais 10 |
| M63: a chave inicial fica no estado, como chave da catraca | `aHalfBuiltConversationIsNeverKept` e mais 14 |

A recomendação da especificação que a app ainda não segue é apagar as chaves saltadas ao fim de
algum tempo. Hoje guarda até 200, sem prazo. Está no plano (`IDEIAS.md`).

## Palavras de duplo sentido nos formatos antigos

A bateria também passou as listas a pente fino. A conversa não tem nenhuma das palavras proibidas
(`ConversaTest.noDoubleMeaningWords`): o "mousse de chocolate" deu lugar a "pastéis de nata". Nos
formatos já publicados ficaram algumas, que não se podem mudar sem partir as mensagens antigas
(cada lista está presa pelo SHA-256): no futebol, "aguenta a carga"; na crónica, o provérbio "a
cavalo dado…" e o "mousse de chocolate" (também no diário de viagem); no poema, "cavalo", "pó" e
"entrega"; nas palavras antigas, "neve" e "cavalo". Para as tirar, só um formato novo.

O poema novo (1.8) é esse formato novo, e foi feito sem nenhuma. `CancioneiroTest.itLooksLikeAPoem`
procura as palavras proibidas em todas as formas das listas e em todas as palavras fixas, e não só
nos poemas que saem. Na revisão final saíram ainda "branco", "prata" e "papel", que são calão de
droga.

## 1.9: conversa privada ligada às chaves PGP e prazo das chaves saltadas

Decidiu o dono do projeto (ponto 6: negável; ponto 12: 7 dias; a 2026-12-22). Escreveu Claude
(Anthropic), numa sessão do Claude Code. Os testes estão em `ConversaV2Test` (núcleo),
`ConversaPrivadaTest.throughTheVault`, `ConversaPrivadaAppTest` e `SecureStoreTest` (app).

### O defeito antes da correção

Antes de mudar uma linha, três funções de teste correram no código da 1.8 sem alterações (d6b0561)
e passaram: quem só sabe o código lê o começo de uma conversa, escreve um começo que abre como sendo
do contacto, e as chaves saltadas ficam sem data. O resultado e a forma de o repetir estão em
[pesquisa/conversa_v2/LEIA-ME.md](pesquisa/conversa_v2/LEIA-ME.md). Os dois primeiros continuam
como limites escritos da versão 1, que abre para sempre.

### Ataques à versão 2

Cada ataque usa o código da própria app e troca só o que o atacante não sabe. Tem um controlo
positivo (o mesmo cálculo com o segredo certo abre: o instrumento está bom) e um controlo negativo
(a mutação que tira a defesa faz o ataque passar).

| Ataque | O que o trava | Função de teste | Mutação |
|---|---|---|---|
| Quem só sabe o código lê o começo | es e ss precisam da chave PGP de quem recebe | `v2_whoKnowsOnlyTheCodeCannotReadTheStart` | M64 |
| Quem só sabe o código escreve um começo em nome da Ana | ss precisa da chave PGP da Ana ou da do Rui | `v2_whoKnowsOnlyTheCodeCannotPoseAsAna` | M65 |
| Mais tarde, o código e a chave PGP de quem escreveu o começo | es precisa da chave nova de quem começou (apagada) | `v2_anasKeyAndTheCodeLaterDoNotOpenHerStart` | M80 |
| A chave PGP do Rui sem o código | o código entra como psk, antes de tudo | `v2_ruisKeyWithoutTheCodeReadsNothing` | M66 |
| Uma cópia do estado da Ana sem a chave PGP dela lê a primeira resposta | se precisa da chave PGP de quem começou | `v2_aCopyOfAnasStateWithoutHerKeyCannotReadTheFirstReply` | M67 |
| Mais tarde, as duas chaves PGP e o código leem a primeira resposta | ee: as duas chaves novas, já apagadas | `v2_bothPgpKeysLaterDoNotOpenTheFirstReply` | M68 |
| Descer à versão 1 depois da versão 2 | a fixação por contacto, guardada antes do estado | `v2_afterV2AV1StartIsRefused`, `throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message` | M69, M74 |
| Pontos de ordem baixa como chave estática ou chave nova | a BouncyCastle recusa, e a app também | `v2_lowOrderKeysAreRefused` | — |
| Mensagens hostis com o primeiro byte 2 | sem chave: só "precisa da chave" ou nada; com chave: nada | `v2_hostileMessagesNeverBreakIt` | — |
| Uma subchave PGP com a parte privada de outra chave | a privada tem de dar a pública | `aPgpKeyWithTheWrongPrivatePartIsNotUsed` | M72 |
| A mesma, com a validação da PGPainless ligada | a exceção da PGPainless é apanhada e a chave não serve | `withPgpainlessKeyValidationOnTheWrongPrivatePartIsSkippedToo` | M88 |
| Uma chave revogada (primária ou subchave) usada para a versão 2 | só subchaves de uma chave que ainda encripta | `x25519KeysComeFromThePgpEncryptionSubkey`, `throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` | M75, M82 |
| Atrasar uma mensagem e apreender o telemóvel depois | as chaves saltadas apagam-se aos 7 dias | `skippedKeysExpireAfterSevenDays`, `throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays`, `oldSkippedKeysLeaveTheVaultWhenTheAppOpens` | M70, M86 |
| Pôr o relógio para a frente e depois para trás | uma data no futuro passa logo a agora | `aClockThatWentBackDoesNotKeepKeysForever` | M71 |

O formato da versão 2 está preso por uma derivação independente, escrita no teste com a
BouncyCastle e sem o código da app, e pelo SHA-256 das duas primeiras mensagens
(`v2_theFormatIsTheDocumentedOneAndNeverChanges`).

### Defeitos que os testes da 1.9 apanharam antes de sair

1. **Reabrir uma mensagem já aberta pedia a palavra-passe**, antes de dizer que já tinha aberto.
   Apareceu no primeiro teste de ida e volta. Corrigido: uma chave minha de volta, ou uma corrente
   já conhecida, dá logo "não abre". Teste: `v2_reopeningOrMyOwnMessagesDoNotAskForTheKey` (M77, M81).
2. **Um estado da 1.8 nunca perdia as chaves saltadas** se nunca fosse regravado: cada leitura dava-lhes
   a data de "agora". Encontrado ao reler a correção do ponto 12 como um atacante. Corrigido: o estado
   antigo é regravado logo na primeira leitura. Teste: `throughTheVault_anOldStateIsRewrittenAtTheFirstRead` (M73).
3. **A PGPainless 1.7.8 dá a subchave de encriptação de uma chave cuja primária está revogada**
   (`getEncryptionSubkeys`); só `isUsableForEncryption` o vê. Apareceu quando o teste da revogação
   falhou. Corrigido em `Pgp.x25519Publics`. Testes: `x25519KeysComeFromThePgpEncryptionSubkey`,
   `throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` (M75).
4. **Dois começos ao mesmo tempo, um da versão 1 e outro da 2, acabavam à sorte**: ficava o da chave
   menor, e metade das vezes era o da versão 2, que o contacto da 1.8 não lê. O teste-barreira falhou
   numa corrida (esperava a versão 1, veio a 2). Corrigido: fica o da versão 1, dos dois lados. Teste:
   `v2_aV1AndAV2StartAtTheSameTimeEndInTheV1One`, com 20 repetições porque a regra antiga acertava
   metade (M76).
5. **O nome "chatv2-" era recusado pelo armazenamento da app**, que só aceita letras antes da
   impressão digital, e a fixação era escrita DEPOIS do estado: a mensagem ficava gasta sem ser
   mostrada ("Erro inesperado (IllegalArgumentException)" no teste da app). Os testes do núcleo não
   o viam, porque o `MemoryStore` aceitava qualquer nome. Corrigido de três maneiras: o nome passou a
   `chatfixa-`; a fixação é escrita antes do estado; e o `MemoryStore` aplica a regra de nomes da app
   (`Store.NAME`), uma barreira para todos os nomes futuros. Testes:
   `throughTheVault_aFailedPinWriteDoesNotLoseTheMessage` (M79),
   `barrier_theTestStoreRefusesNamesTheAppRefuses` (M84) e, na app,
   `SecureStoreTest.theNameRuleIsTheSameAsTheCoreTestStore`. Com a barreira, o nome antigo é apanhado
   pelos testes do cofre no núcleo (M78).
6. **Um começo de um contacto cuja chave guardada já não serve dizia "já foi aberta"**, depois de
   pedir a palavra-passe. Acontece quando o contacto prolonga a validade da chave e não a volta a
   mandar: do lado dele as duas chaves valem e começa na versão 2; do lado de quem recebe, a cópia
   guardada expirou, e o começo não abre. A segurança estava certa (não abria), mas a explicação era
   falsa. Encontrado ao reler o cofre como um atacante, enquanto as mutações corriam. Corrigido: diz
   que a chave guardada expirou ou foi revogada e pede a atualizada. Teste:
   `throughTheVault_aStartFromAContactWhoseStoredKeyNoLongerServesSaysWhy`, com controlo positivo (o
   mesmo começo abre num cofre com a chave válida) (M90).

Três defesas não tinham nenhum teste que falhasse sem elas:
- só o es (o ss também impedia a leitura a quem só sabe o código);
- a limpeza das chaves saltadas ao abrir a app;
- o `catch` do `KeyIntegrityException` (a primeira corrida das mutações mostrou-o).

As duas primeiras foram encontradas ao planear as mutações. Cada uma tem agora o seu teste (M80, M86,
M88).

Ao escrever o teste do limite "um começo gravado volta a abrir", viu-se que o THREAT_MODEL dava um
exemplo errado: "código novo". Com outro código o começo não abre, porque o selo e a psk mudam com ele.
O texto foi corrigido, e o teste prova os dois lados
(`v2_limite_aRecordedStartOpensAgainAfterTheConversationIsDeleted`).

### Mutação das defesas da 1.9

Cada defesa nova foi estragada de propósito, uma de cada vez, com as classes de teste da conversa
privada a correr por cima (no núcleo `ConversaV2Test` e `ConversaPrivadaTest`; na app
`ConversaPrivadaAppTest` e `SecureStoreTest`). O script (`tools/mutacoes_1_9.py`) aplica cada
mutação, corre os testes, lê os resultados do JUnit, repõe o ficheiro e confere o SHA-256.

**Primeira corrida** (commit 0ce7284,
[pesquisa/conversa_v2/mutacoes-1.9-corrida1.md](pesquisa/conversa_v2/mutacoes-1.9-corrida1.md)):
22 de 26 apanhadas. As quatro que faltam, uma a uma:

- **M77 e M81 não compilaram.** A mutação estava mal escrita (`if (false && keep != null …)`: o
  Kotlin deixa de saber que `keep` não é nulo). Não contam como apanhadas. Foram reescritas para tirar
  o `return null` e a linha inteira, e voltaram a correr.
- **M88 sobreviveu: o `catch` do `KeyIntegrityException` não tinha teste.** A PGPainless só lança
  essa exceção com a validação de parâmetros ligada, e ela vem desligada (o campo não é iniciado no
  construtor da `Policy` 1.7.8; a app nunca a liga). Teste novo, com a política ligada e reposta no
  fim: `withPgpainlessKeyValidationOnTheWrongPrivatePartIsSkippedToo`. Tem controlo do instrumento
  (com a política ligada, a PGPainless recusa mesmo a subchave trocada) e controlo positivo (a chave
  verdadeira passa).
- **M89 sobreviveu e é equivalente**, com a razão escrita no script: a linha só pede a palavra-passe
  mais cedo. Sem ela, o `advance` recusa sozinho a primeira resposta sem a chave estática, e o
  `acceptV2` pede a palavra-passe na mesma. A única diferença é uma mensagem forjada com a chave de um
  começo já visto, que passa a ser recusada sem pedir a palavra-passe.

A segunda corrida começou e foi parada na segunda mutação, para entrar a correção 6. Ao parar, a
mutação que estava aplicada ficou no ficheiro (o script repõe-no no fim de cada mutação, e foi parado
a meio). Foi reposta a partir do commit, e o `git diff` das fontes ficou vazio antes de continuar.

**Corrida final** (a tabela), com tudo no mesmo commit: as quatro da primeira corrida tratadas, os
testes novos e a M90 da correção 6. Uma primeira tentativa desta corrida foi parada a meio, numa pausa
pedida pelo dono, durante a 15.ª mutação: as 14 que tinham acabado foram todas apanhadas, menos a M89, e a
mutação que estava aplicada (`Pgp.kt`, sem ver a revogação da primária) ficou no ficheiro. Foi
reposta a partir do commit, e o `git diff` das fontes ficou vazio. Essa tentativa não gravou
resultados. A corrida foi depois repetida do princípio, e a tabela é a dessa repetição. Além do que o
script conta, um segundo script conferiu no JSON que cada uma das 26 apanhadas falhou no teste
esperado, e não só noutro qualquer. O resumo do texto gerado foi refeito do JSON depois de corrigido
um plural no script (`--reescrever`, que guarda a hora da corrida e recusa se o commit não for o
mesmo; a recusa foi experimentada numa cópia com outro commit). As caudas guardadas nos JSON (o fim
da saída de cada corrida, só para diagnóstico) traziam as linhas das opções da JVM deste ambiente,
com o proxy. O script passou a tirá-las, e foram tiradas dos dois JSON da 1.9; um script conferiu que
nenhum outro campo mudou.

<!-- início: gerado por tools/mutacoes_1_9.py; não editar à mão -->
Código: e48b8ff. Gerado a 2026-12-22 22:56 UTC (a corrida); texto refeito a 2026-12-22 23:00 UTC a partir do JSON.

Sem mutação passou tudo: app: 14 funções de teste; core: 57 funções de teste.

27 mutações (24 no núcleo, 3 na app): 26 apanhadas, 1 sobreviveu (equivalente). Depois de cada uma, o ficheiro voltou ao original (SHA-256 conferido).

| Mutação | O que tira | Resultado | Funções de teste que falharam |
|---|---|---|---|
| M64 | o começo sem es nem ss (só o código e a chave nova) | apanhada | `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotReadTheStart`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges`, `ConversaV2Test.v2_anasKeyAndTheCodeLaterDoNotOpenHerStart`, `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotPoseAsAna` |
| M65 | o começo sem ss | apanhada | `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotPoseAsAna`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M80 | o começo sem es | apanhada | `ConversaV2Test.v2_anasKeyAndTheCodeLaterDoNotOpenHerStart`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M66 | o psk sem o código | apanhada | `ConversaV2Test.v2_ruisKeyWithoutTheCodeReadsNothing`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges`, `ConversaV2Test.v2_limite_aRecordedStartOpensAgainAfterTheConversationIsDeleted` |
| M67 | a primeira resposta sem se | apanhada | `ConversaV2Test.v2_aCopyOfAnasStateWithoutHerKeyCannotReadTheFirstReply`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M68 | a primeira resposta sem ee | apanhada | `ConversaV2Test.v2_bothPgpKeysLaterDoNotOpenTheFirstReply`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M69 | com a fixação, um começo da versão 1 abre na mesma | apanhada | `ConversaV2Test.v2_afterV2AV1StartIsRefused`, `ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message` |
| M70 | as chaves saltadas nunca saem (sem prazo) | apanhada | `ConversaV2Test.skippedKeysExpireAfterSevenDays`, `ConversaV2Test.throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays`, `ConversaV2Test.throughTheVault_anOldStateIsRewrittenAtTheFirstRead`, `ConversaV2Test.aClockThatWentBackDoesNotKeepKeysForever`, `ConversaV2Test.aStateFrom18IsReadAndItsSkippedKeysGetSevenDays` |
| M71 | uma data no futuro fica (o relógio para trás estica o prazo) | apanhada | `ConversaV2Test.aClockThatWentBackDoesNotKeepKeysForever` |
| M76 | dois começos ao mesmo tempo, v1 e v2: decide a chave menor (à sorte) | apanhada | `ConversaV2Test.v2_aV1AndAV2StartAtTheSameTimeEndInTheV1One`, `ConversaV2Test.barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt` |
| M77 | uma mensagem minha de volta é tratada como começo (pede a palavra-passe) | apanhada | `ConversaV2Test.v2_reopeningOrMyOwnMessagesDoNotAskForTheKey` |
| M81 | reabrir uma mensagem de uma corrente conhecida é tratado como começo | apanhada | `ConversaV2Test.v2_reopeningOrMyOwnMessagesDoNotAskForTheKey`, `ConversaV2Test.v2_aConversationGoesBackAndForth` |
| M89 | a primeira resposta sem a chave estática não pede a palavra-passe | sobreviveu (equivalente) | — |
| M72 | a chave privada da subchave não é conferida com a pública | apanhada | `ConversaV2Test.aPgpKeyWithTheWrongPrivatePartIsNotUsed` |
| M75 | uma chave com a primária revogada ainda serve para a versão 2 | apanhada | `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1`, `ConversaV2Test.x25519KeysComeFromThePgpEncryptionSubkey`, `ConversaV2Test.throughTheVault_aStartFromAContactWhoseStoredKeyNoLongerServesSaysWhy` |
| M88 | sem apanhar o KeyIntegrityException da PGPainless | apanhada | `ConversaV2Test.withPgpainlessKeyValidationOnTheWrongPrivatePartIsSkippedToo` |
| M73 | um estado da 1.8 não é regravado na primeira leitura | apanhada | `ConversaV2Test.throughTheVault_anOldStateIsRewrittenAtTheFirstRead` |
| M74 | o cofre não guarda a fixação | apanhada | `ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message`, `ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage`, `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` |
| M78 | a fixação com o nome "chatv2-" (que a app recusa) | apanhada | `ConversaPrivadaTest.throughTheVault`, `ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message`, `ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage`, `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1`, `ConversaV2Test.throughTheVault_aStartFromAContactWhoseStoredKeyNoLongerServesSaysWhy` e mais 3 |
| M79 | a fixação depois do estado (a ordem antiga) | apanhada | `ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage` |
| M82 | fixado e sem versão 2 possível, começa na versão 1 | apanhada | `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` |
| M83 | uma conversa da versão 1 que eu comecei não passa à versão 2 | apanhada | `ConversaV2Test.barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt` |
| M84 | o MemoryStore aceita nomes que a app recusa | apanhada | `ConversaV2Test.barrier_theTestStoreRefusesNamesTheAppRefuses` |
| M90 | um começo de quem tem a chave guardada inválida diz "já foi aberta" | apanhada | `ConversaV2Test.throughTheVault_aStartFromAContactWhoseStoredKeyNoLongerServesSaysWhy` |
| M85 | Ler não repete com a palavra-passe (a mensagem da versão 2 não abre) | apanhada | `ConversaPrivadaAppTest.receiveOnceAndReplyInTheConversation` |
| M87 | Escrever ignora a palavra-passe (não começa na versão 2) | apanhada | `ConversaPrivadaAppTest.startingAConversationAsksForThePassphraseOnce` |
| M86 | sem a limpeza das saltadas ao abrir a app | apanhada | `ConversaPrivadaAppTest.oldSkippedKeysLeaveTheVaultWhenTheAppOpens` |

Equivalentes (juízo escrito em EQUIVALENTES, no script):

- M89: a linha só pede a palavra-passe mais cedo. Sem ela, o advance recusa sozinho a primeira resposta sem a chave estática (error("falta a chave estática")), e o acceptV2 a seguir lança "precisa da chave" na mesma; a única diferença é uma mensagem forjada com a chave de um começo já visto, que passa a ser recusada sem pedir a palavra-passe.

Reescritas (a primeira forma não compilava; a tabela mostra a forma nova):

- M77: a primeira forma (`if (false && …)`) não compilava: o Kotlin não faz smart cast do `keep` depois de um `false &&`; reescrita a tirar o `return null`.
- M81: a mesma razão; reescrita a tirar a linha inteira.

Isto deteta defesas sem teste; não prova que as defesas chegam nem que não há outras faltas.
<!-- fim: gerado por tools/mutacoes_1_9.py -->

### O que NÃO foi auditado na 1.9

Esta é a parte mais importante desta secção.

- **Não há modelo formal** (ProVerif ou Tamarin) da versão 2, nem da junção do Noise KKpsk0 com o
  Double Ratchet e com as subchaves PGP. O padrão Noise está analisado; esta junção não. É o ponto 8.
  (Feito a 26-12-2026: ver a última secção.)
- **Não houve revisão às cegas** do código novo, por outro agente ou por uma pessoa (ponto 8).
- **Não foi experimentado num telemóvel verdadeiro**, só no Robolectric: o diálogo da palavra-passe,
  a impressão digital a dar a palavra-passe para a conversa, e o tempo do cálculo num telemóvel lento.
- **Não há outra implementação** com que comparar a versão 2: a interoperabilidade só foi testada
  entre cópias da própria app (a derivação independente do teste do formato é a única segunda
  opinião).
- **Chaves com várias subchaves Curve25519** foram testadas no núcleo
  (`v2_theRightKeyPairIsFoundAmongSeveral`), mas não com chaves vindas do GnuPG com subchaves rodadas.
- **A revogação** depende do que a PGPainless 1.7.8 diz em `isUsableForEncryption`. Não foram
  revistas outras formas de invalidar uma chave, como uma ligação de subchave com assinatura expirada.
- **O número de pares tentados** (todas as minhas subchaves × todas as dele) não tem limite próprio:
  o tempo cresce com o produto. O teste de mensagens hostis mede só com uma subchave de cada lado.
- **O prazo das chaves saltadas** confia no relógio do telemóvel (limite escrito no THREAT_MODEL).
- **Apagar de facto na memória flash** continua como na 1.8: não se mexeu.


## 1.10: chaves de fora (pontos 13, 14 e 15), sem Internet na app

Pediu o dono do projeto a 2026-12-22, e decidiu que a app continua sem Internet: a parte da rede vai
pelo navegador. Escreveu Claude (Anthropic), numa sessão do Claude Code. Os testes estão em
`ChavesDeForaTest` e `NormalizacaoTest` (núcleo) e em `ChavesDeForaAppTest` (app); as contas de
funções de teste estão no fim desta secção, tiradas dos resultados do JUnit.

### O defeito antes da correção

Ao ligar a validade à subchave de encriptação, viu-se que a app da 1.9 só contava a chave principal.
Uma chave cuja subchave de encriptação acabou, ou foi revogada sozinha (a principal continua
válida), aparecia no cartão como "Válida até…"; a app já não encriptava para ela, e escondia o botão
"Conversa", mas não dizia porquê. Em Escrever, o mesmo contacto aparecia como "(expirada)".

Antes de mudar a app, `ChavesDeForaAppTest.umaChaveQueJaNaoEncriptaNaoApareceComoValida` correu com
o ecrã da 1.9 (só o núcleo já tinha as funções novas, que o ecrã ainda não usava) e falhou: o cartão
dizia "Válida até 23/12/2028" para uma chave sem subchave de encriptação válida. A mensagem da falha
está em [pesquisa/chaves_de_fora/defeito-antes.txt](pesquisa/chaves_de_fora/defeito-antes.txt).
Depois da correção passa. O segundo caminho (a razão em Escrever) foi encontrado a seguir, ao procurar
o mesmo defeito noutros sítios; o teste dele (`naEscritaODestinatarioDizPorQueNaoServe`) foi escrito
já com a correção feita, e a prova de que falha sem ela é a mutação M106.

### Como ficou cada pedido

| Pedido | O que a app faz | Funções de teste | Mutações |
|---|---|---|---|
| 13: avisar se o email já existe | Ao criar uma chave, procura o email (lido como se vê: sem maiúsculas, espaços nem invisíveis, em NFKC) nas tuas chaves e nos contactos, em todos os user IDs, e pede confirmação | `avisaSeOEmailJaEstaNumaChaveTuaOuNumContacto`, `oEmailEscritoComparaSemMaiusculasNemEspacos`, `oEmailRepetidoTambemSeVeSemSinais`, `emailDosUserIds`, `criarComUmEmailQueJaEstaNumaChaveAvisaPrimeiro` | M101, M104, M117, M121 |
| 13: nos diretórios públicos | "Procurar este email no keys.openpgp.org…": o email vai codificado e só ele; abre no navegador depois de um aviso | `aPesquisaSoLevaOEmailCodificado`, `aPesquisaSoAbreONavegadorDepoisDeConfirmar` | M98, M103 |
| 13, noutro caminho: importar | Uma chave nova com o email de outra avisa antes da verificação | `importarUmaChaveComOEmailDeOutroContactoAvisa` | M113 |
| 14: a chave do CERT.PT | Vem nos recursos do núcleo; só se aceita a impressão digital fixa no código | `aChaveDoCertPtQueVemComAAppEAFixadaNoCodigo`, `umaCopiaTrocadaNaoPassaPorSerDoCertPt` | M92 |
| 14: entra uma vez | Com a primeira chave tua, por verificar; se a apagares, não volta; num cofre vazio não se escreve nada | `oCertPtEntraUmaVezEDepoisSoSeAtualiza`, `oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta`, `oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado`, `PrivacyFlowTest.panicPinLeavesNothingBehind` | M93, M94, M110, M111, M116 |
| 14: o email | `cert@cert.pt` vai escrito no "Enviar por email…" de uma mensagem para o CERT.PT; um poema ou um código para ele é recusado | `oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe` | M107, M108 |
| 14: chaves falsas | Uma chave com o email do CERT.PT sem ser a fixada dá um aviso ao importar e fica a vermelho no cartão e ao verificar | `umaChaveQueDizSerDoCertPtSemOSerFicaMarcada`, `umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira`, `umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho` | M100, M113 a M115, M117, M118, M120 a M127 |
| 13 e 14: a leitura dos emails não prende a app | Linear, mesmo com um user ID de 1 MiB (o máximo de um ficheiro) ou com meio milhão de marcas combinantes alternadas; o cartão de cada contacto faz esta leitura a cada desenho | `umUserIdEnormeLeSeDepressa`, `umUserIdComMarcasAlternadasLeSeDepressa` | M119, M128, M129 |
| Fora dos pedidos: ler uma mensagem recebida não prende a app | O poema e a prosa normalizam o texto recebido sem ficar quadráticos (`Normalizacao.segura`, o "Stream-Safe Text Format" do UAX #15); as palavras lidas não mudam | `NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp`, `aNormalizacaoSoTemDeContarMarcasEModificadores`, `aCorrecaoNaoMudaOQueSeLe` | M128 a M131 |
| 15: a validade | Conta a data até à qual se pode encriptar (a subchave de encriptação) e se ainda se pode | `aValidadeContaComASubchaveDeEncriptacao`, `umaSubchaveDeEncriptacaoRevogadaNaoPassaPorValida`, `aValidadePelaOrdemCerta`, `umaChaveQueJaNaoEncriptaNaoApareceComoValida`, `naEscritaODestinatarioDizPorQueNaoServe` | M95, M96, M97, M105, M106 |
| 15: "Ainda é válida?" | Diz o que a app sabe; procura a chave pela impressão digital (só v4) no navegador, depois de um aviso | `oEnderecoDaChaveSoComUmaImpressaoDigitalV4`, `procurarAChaveSoDepoisDeConfirmar` | M99, M103 |
| 15: a atualização | Só aceita a mesma impressão digital; junta (uma cópia velha não desfaz nada); aceita a revogação; não cria contactos | `aAtualizacaoProlongaMasSoComAMesmaChave`, `umaCopiaVelhaNaoDesfazAAtualizacao`, `aAtualizacaoTrazARevogacao`, `atualizarUmContactoQueNaoExisteNaoOCria`, `aAtualizacaoPeloEcraSoAceitaAMesmaChave` | M91, M102, M109 |

**No APK.** `tools/auditar-apk.sh` passou a conferir o SHA-256 da chave do CERT.PT que vai dentro do
APK (`app/reczi/pgp/core/cert-pt.asc`, `7543ccc8…2eb6`, o mesmo do ficheiro no repositório). Controlo
negativo: no APK da 1.9.0, que não a traz, essa verificação falha, e só essa (o script corre até ao
fim e sai com erro). Controlo positivo: no APK da 1.10.0 (SHA-256 `8e67acd2…ae05`) passaram todas
as verificações, esta incluída, e o `unzip -l` mostra lá dentro `app/reczi/pgp/core/cert-pt.asc`.

### Defeitos e conflitos que os testes da 1.10 apanharam antes de sair

1. **O CERT.PT entrava logo ao abrir a app, e a marca ficava nas preferências do Android.** A suite
   completa da app falhou em três sítios:
   - `PrivacyFlowTest.panicPinLeavesNothingBehind`: depois do PIN de pânico, a app voltava a escrever
     o CERT.PT no cofre vazio (ficavam `v2-index` e um ficheiro);
   - `PrivacyFlowTest.oldPlainPrefsMoveIntoTheVault`: aparecia uma chave nova nas preferências em
     claro, onde só pode estar "welcomed";
   - `AppFlowTest.savingABackupRehearsesTheRestore`: o backup passava a ter 1 contacto.

   As duas primeiras são defesas antigas, e não se mexeu nesses testes: mudou-se o desenho. A marca
   passou para dentro do cofre (`Vault.PREF_CERTPT`), e o CERT.PT só entra num cofre que já tem uma
   chave tua (`Vault.certPtNestaVersao`). Testes: `oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta`
   (M94, e a mesma mutação vista da app, M116). A terceira é a mudança pedida (o CERT.PT é um
   contacto), e o teste passou a esperar "1 contacto", com a razão escrita ao lado.
2. **Os "Primeiros passos" riscavam "Troca chaves com alguém" por causa do CERT.PT.** Encontrado ao
   procurar o código que conta contactos. Corrigido: o CERT.PT não conta como uma pessoa. Teste:
   `oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado` (M112).
3. **O primeiro teste da subchave de encriptação falhou por causa do próprio teste.** Avaliava a chave
   no mesmo instante em que a assinatura nova foi feita, e para a PGPainless a subchave ficava sem
   ligação válida (`AssertionError: Subkey has no valid binding signature`, lançado como `Error` e não como
   `Exception`). A app avalia sempre depois; o teste passou a fazer o mesmo, e `Pgp.info` apanha as
   duas coisas, para uma chave estranha nunca rebentar a app.
4. **A afirmação de proveniência no código foi conferida outra vez.** O comentário de `CertPt` diz
   que a impressão digital foi conferida no Trusted Introducer a 22-12-2026. Hoje, os primeiros
   endereços que tentei deram 404; o registo da sessão de 22-12 mostra o endereço certo
   (`/trusted-introducer/directory/teams/certpt/`), que abriu outra vez a 23-12-2026 com a mesma
   impressão digital e validade até 2031-11-17. O endereço ficou no código (`CertPt.PAGINA_TI`), e o
   cartão do CERT.PT abre-o no navegador.
5. **Uma chave falsa escapava ao aviso se escrevesse o email de outra maneira.** Encontrado ao reler o
   código novo como um atacante, enquanto corria a primeira ronda de mutações. A app só lia o email do
   último par de < > (ou o user ID inteiro, se fosse só um email). Uma chave com o user ID
   "CERT.PT (CNCS) cert@cert.pt" (sem < >) não ficava marcada. O mesmo acontecia com outro par no fim,
   com o email entre aspas ou plicas, com um sinal colado, com um espaço sem quebra, com um espaço de
   largura zero pelo meio ou com letras de largura total. No ecrã, quem a vê lê "cert@cert.pt" na
   mesma. O aviso do email repetido (ponto 13) falhava da mesma maneira. Os dois testes falharam antes
   da correção, e só eles (19 funções de teste, 2 falharam): escaparam ao aviso 10 das 10 formas, e
   o aviso do email repetido não encontrou nenhuma das duas chaves
   ([pesquisa/chaves_de_fora/defeito-antes-2.txt](pesquisa/chaves_de_fora/defeito-antes-2.txt), lido
   do XML do JUnit com `tools/falhas_junit.py`).

   Corrigido em `ChavesDeFora.emailsDe`. O texto é lido como se vê (sem os carateres invisíveis do
   Unicode, em NFKC) e, a partir de cada @, a leitura alarga-se para os dois lados enquanto os
   carateres puderem ser de um email. A leitura tem de ser linear: o cartão de cada contacto faz-a a
   cada desenho, e um user ID pode ter perto de 1 MiB (o máximo de um ficheiro). Uma expressão regular
   com `findAll` seria quadrática. `umUserIdEnormeLeSeDepressa` mede-o com 1 MiB; a mutação M119 (a
   versão com expressão regular) mostra que o teste a apanha.

   O teste `emailDosUserIds` foi reescrito para a função nova (`emailDe` deixou de existir). Mantém
   os casos antigos e muda dois de propósito: com dois pares de < > contam os dois, e
   "<ana silva@…>" dá "silva@…". `oEmailEscritoComparaSemMaiusculasNemEspacos` ganhou os invisíveis,
   as letras de largura total e o ponto do fim. Testes novos:
   `umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` e `oEmailRepetidoTambemSeVeSemSinais`,
   com controlos (emails parecidos que não são o mesmo não são marcados) (M117, M118, M120 a M122).

6. **Segunda releitura: ainda escapavam formas ao aviso, e a normalização ficava quadrática.** Antes
   da corrida final das mutações, voltei a ler `emailsDe` como um atacante, e uma sonda em Java contra
   as classes compiladas confirmou o que encontrei
   ([pesquisa/chaves_de_fora/sonda/](pesquisa/chaves_de_fora/sonda/)). Escapavam ao aviso:
   - os carateres que não se veem e não são de formatação (Cf), que a primeira correção não tirava:
     marcas que não se desenham (o CGJ U+034F, os seletores de variante, o seletor mongol U+180B e
     o U+17B4 do khmer), os preenchimentos do hangul (U+115F, U+1160, U+3164 e U+FFA0), que contam
     como letras e se desenham vazios, e os ignoráveis ainda por atribuir (U+2065, U+E0002);
   - um carater de controlo pelo meio, e um invisível no lugar de um espaço ("CERT.PT", U+3164,
     "cert@cert.pt"), que a primeira correção colava ao nome;
   - um emoji colado ao fim: a leitura ia por Char e aceitava qualquer metade de um par substituto;
   - um sinal raro colado antes ("CERT.PT|cert@cert.pt", e também com / ou =).

   Havia também um defeito de tempo, mais grave. A normalização do Unicode do Java põe as marcas
   combinantes por ordem com uma ordenação por inserção, e com marcas alternadas (U+0301 U+0316 …)
   o tempo quadruplica quando o texto duplica: 40 000 pares levavam 2,6 s. No cartão de um contacto
   com um user ID assim, do tamanho máximo de um ficheiro, seriam perto de dois minutos a cada desenho
   (extrapolado das medições).

   O mesmo defeito de tempo estava num sítio mais antigo, que já saiu: a leitura do poema (desde a
   1.2) e da prosa (desde a 1.4) normaliza o texto inteiro recebido. O `Disguise.reveal` levava 3,0 s
   com 20 000 pares; com 1 MiB de texto, o máximo que a app aceita, seriam mais de meia hora a ler uma
   mensagem colada ou partilhada (extrapolado). A auditoria contra a 1.5.0 experimentou texto colado
   de 4 MB, mas só com palavras ou base64, e não olhou para a normalização: foi um erro meu.

   Os três testes novos falharam antes da correção, e só eles (nas duas classes, 23 funções de teste,
   3 falharam): escaparam ao aviso 19 das 19 formas,
   o user ID com meio milhão de marcas passou dos 2 s, e a leitura de 1 MiB passou dos 3 s
   ([pesquisa/chaves_de_fora/defeito-antes-3.txt](pesquisa/chaves_de_fora/defeito-antes-3.txt)).

   Correção:
   - `Normalizacao.segura` (novo) faz o que o UAX #15 manda para texto de fora (o "Stream-Safe Text
     Format"): põe um CGJ depois de 30 carateres seguidos que podem não ser iniciais, e assim a
     normalização fica linear. O Java não diz que carateres são iniciais, por isso contam-se as marcas
     e os modificadores (Lm e Sk, porque o U+FF9E passa a marca na NFKC). Um teste percorre o Unicode
     inteiro do Java e confirma que nenhum outro carater começa a decomposição por um não inicial; o
     Perl 5.38 (Unicode 15.0) diz o mesmo. Usam-na a `ChavesDeFora`, o poema e a prosa. As palavras
     lidas não mudam: um teste compara-as com as da normalização do Java.
   - A leitura dos emails tira todos os carateres que o Unicode manda não desenhar
     (Default_Ignorable_Code_Point, lista conferida com o Perl) e os de controlo que não são espaços,
     e lê o texto das duas maneiras: com os invisíveis tirados e como espaço. Vai por carater inteiro
     (code point): as letras fora do plano básico contam, os emojis não. À esquerda do @ conta também
     a parte depois do último sinal raro.

   Mudou de propósito: "O'Neill <o'neill@…>" passa a contar também como neill@… (`emailDosUserIds`),
   o que pode dar um aviso a mais, nunca a menos. A normalização da palavra-passe do backup e do
   código secreto não mudou: só a própria pessoa os escreve, e mudá-la podia impedir de abrir um
   backup antigo. Testes novos: `umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados` (com
   controlos: uma letra colada, um +, um domínio mais comprido e um acento que se vê não são
   marcados), `umUserIdComMarcasAlternadasLeSeDepressa` e o `NormalizacaoTest` (M118, M123 a M131).

### Mutação das defesas da 1.10

Como na 1.9: cada defesa nova foi estragada de propósito, uma de cada vez, com as classes de teste
desta parte a correr por cima (no núcleo `ChavesDeForaTest` e `NormalizacaoTest`; na app `ChavesDeForaAppTest` e
`PrivacyFlowTest`). O script é `tools/mutacoes_1_10.py`, com o mesmo mecanismo do da 1.9.

**Primeira corrida** (commit b8be54a,
[pesquisa/chaves_de_fora/mutacoes-1.10-corrida1.md](pesquisa/chaves_de_fora/mutacoes-1.10-corrida1.md)):
25 de 26 apanhadas. A M96 sobreviveu: sem o ramo "a subchave de encriptação já acabou", o ramo
seguinte dá o mesmo estado ("já não encripta"), mas sem a data em que acabou, e o cartão diria "foi
revogada (ou não existe)". Os testes só conferiam o estado; passaram a conferir também a data
(`aValidadeContaComASubchaveDeEncriptacao` e `aValidadePelaOrdemCerta`). Durante esta corrida
apareceu o defeito 5, e as M117 a M122 entraram com a correção.

**Uma primeira tentativa da corrida final** (commit 6c29453) foi parada de propósito, logo depois das
corridas sem mutação, quando a segunda releitura encontrou o defeito 6. Não gravou resultados, e as
fontes ficaram iguais ao commit (`git status` limpo). Com a correção, as M118 a M121 foram reescritas
para o código novo (os textos que estragavam já não existiam) e entraram as M123 a M131.

**Corrida final** (a tabela), com tudo no mesmo commit: 41 de 41 apanhadas. Além do que o script
conta, um segundo script conferiu no JSON que cada uma compilou e falhou num dos testes que lhe
estavam destinados, e que essas listas são as do script. O texto da tabela foi refeito a partir do
JSON (`--reescrever`, no mesmo commit) depois de o script passar a escapar o `|` das descrições: o da
M127 partia a tabela.

<!-- início: gerado por tools/mutacoes_1_10.py; não editar à mão -->
Código: 9838208. Gerado a 2026-12-23 14:23 UTC (a corrida); texto refeito a 2026-12-23 14:27 UTC a partir do JSON.

Sem mutação passou tudo: app: 16 funções de teste; core: 25 funções de teste.

41 mutações (27 no núcleo, 14 na app): 41 apanhadas. Depois de cada uma, o ficheiro voltou ao original (SHA-256 conferido).

| Mutação | O que tira | Resultado | Funções de teste que falharam |
|---|---|---|---|
| M91 | a atualização aceita outra chave (sem conferir a impressão digital) | apanhada | `ChavesDeForaTest.aAtualizacaoProlongaMasSoComAMesmaChave` |
| M92 | a cópia do CERT.PT na app aceita qualquer chave (sem a impressão digital fixa) | apanhada | `ChavesDeForaTest.umaCopiaTrocadaNaoPassaPorSerDoCertPt` |
| M93 | o CERT.PT volta depois de apagado (sem olhar para o juntar) | apanhada | `ChavesDeForaTest.oCertPtEntraUmaVezEDepoisSoSeAtualiza`, `ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta` |
| M94 | o CERT.PT entra num cofre vazio (sem esperar pela primeira chave tua) | apanhada | `ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta` |
| M95 | a validade não lê a data da subchave de encriptação | apanhada | `ChavesDeForaTest.aValidadeContaComASubchaveDeEncriptacao` |
| M96 | a validade sem o ramo "a subchave de encriptação já acabou" | apanhada | `ChavesDeForaTest.aValidadePelaOrdemCerta`, `ChavesDeForaTest.aValidadeContaComASubchaveDeEncriptacao` |
| M97 | a validade ignora uma chave que já não encripta (subchave revogada) | apanhada | `ChavesDeForaTest.aValidadePelaOrdemCerta`, `ChavesDeForaTest.umaSubchaveDeEncriptacaoRevogadaNaoPassaPorValida` |
| M98 | a pesquisa leva o email sem codificar | apanhada | `ChavesDeForaTest.aPesquisaSoLevaOEmailCodificado` |
| M99 | o endereço da chave aceita qualquer texto como impressão digital | apanhada | `ChavesDeForaTest.oEnderecoDaChaveSoComUmaImpressaoDigitalV4` |
| M100 | uma chave com o email do CERT.PT, sem ser a dele, não fica marcada | apanhada | `ChavesDeForaTest.umaChaveQueDizSerDoCertPtSemOSerFicaMarcada`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` |
| M101 | o email escrito compara-se sem normalizar (maiúsculas e espaços contam) | apanhada | `ChavesDeForaTest.avisaSeOEmailJaEstaNumaChaveTuaOuNumContacto` |
| M102 | a atualização recusa uma revogação (pede uma chave que ainda sirva) | apanhada | `ChavesDeForaTest.aAtualizacaoTrazARevogacao` |
| M103 | abre o navegador sem confirmar | apanhada | `ChavesDeForaAppTest.procurarAChaveSoDepoisDeConfirmar`, `ChavesDeForaAppTest.aPesquisaSoAbreONavegadorDepoisDeConfirmar` |
| M104 | cria a chave sem ver se o email já está noutra | apanhada | `ChavesDeForaAppTest.criarComUmEmailQueJaEstaNumaChaveAvisaPrimeiro` |
| M105 | o cartão volta à regra antiga (só a data da chave principal) | apanhada | `ChavesDeForaAppTest.umaChaveQueJaNaoEncriptaNaoApareceComoValida` |
| M106 | em Escrever, a razão volta a ser "expirada" | apanhada | `ChavesDeForaAppTest.naEscritaODestinatarioDizPorQueNaoServe` |
| M107 | o email para o CERT.PT vai sem o endereço escrito | apanhada | `ChavesDeForaAppTest.oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe` |
| M108 | um poema para o CERT.PT passa (sem o aviso do formato) | apanhada | `ChavesDeForaAppTest.oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe` |
| M109 | o ficheiro da atualização vai pela importação geral (aceita outra chave) | apanhada | `ChavesDeForaAppTest.aAtualizacaoPeloEcraSoAceitaAMesmaChave` |
| M110 | o CERT.PT não entra depois de criar a primeira chave (só ao reabrir a app) | apanhada | `ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado`, `ChavesDeForaAppTest.procurarAChaveSoDepoisDeConfirmar`, `ChavesDeForaAppTest.criarComUmEmailQueJaEstaNumaChaveAvisaPrimeiro`, `ChavesDeForaAppTest.oEmailDoCertPtVaiEscritoEOPoemaNaoLheServe` e mais 1 |
| M111 | ao abrir a app, o CERT.PT não entra (só depois de uma mudança) | apanhada | `ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado` |
| M112 | os primeiros passos contam o CERT.PT como alguém com quem trocaste chaves | apanhada | `ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado` |
| M113 | importar sem os avisos (email repetido, CERT.PT falso) | apanhada | `ChavesDeForaAppTest.importarUmaChaveComOEmailDeOutroContactoAvisa`, `ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho` |
| M114 | o cartão de uma chave falsa do CERT.PT sem o aviso | apanhada | `ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho` |
| M115 | verificar uma chave falsa do CERT.PT sem o aviso | apanhada | `ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho` |
| M116 | a M94 vista da app: o PIN de pânico deixa o CERT.PT no armazenamento | apanhada | `PrivacyFlowTest.panicPinLeavesNothingBehind`, `ChavesDeForaAppTest.oCertPtEntraComAPrimeiraChaveENaoVoltaSeForApagado` |
| M117 | os emails de uma chave voltam à regra antiga (só o último par de < >) | apanhada | `ChavesDeForaTest.oEmailRepetidoTambemSeVeSemSinais`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados` |
| M118 | a leitura não tira os carateres que não se veem | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` |
| M119 | os emails lidos com uma expressão regular e findAll (quadrática num user ID comprido) | apanhada | `ChavesDeForaTest.umUserIdEnormeLeSeDepressa`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `ChavesDeForaTest.emailDosUserIds`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` e mais 1 |
| M120 | a leitura em NFC em vez de NFKC (as letras de largura total passam) | apanhada | `ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` |
| M121 | sem a forma sem os sinais do princípio (-cert@… deixa de dar cert@…) | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados` |
| M122 | o email pronto a comparar fica com o ponto do fim | apanhada | `ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` |
| M123 | sem a tabela dos carateres que o Unicode manda não desenhar (ficam só os de controlo) | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `ChavesDeForaTest.oEmailEscritoComparaSemMaiusculasNemEspacos`, `ChavesDeForaTest.umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira` |
| M124 | sem os carateres de controlo | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados` |
| M125 | sem a segunda leitura (um invisível no lugar de um espaço passa) | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados` |
| M126 | um emoji colado ao fim conta como parte do email | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados` |
| M127 | sem a parte depois do último sinal raro (CERT.PT\|cert@… deixa de dar cert@…) | apanhada | `ChavesDeForaTest.umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `ChavesDeForaTest.emailDosUserIds` |
| M128 | a normalização sem o CGJ depois de 30 não iniciais (volta a ser quadrática) | apanhada | `ChavesDeForaTest.umUserIdComMarcasAlternadasLeSeDepressa`, `NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp` |
| M129 | a normalização conta só as marcas, sem os modificadores (o U+FF9E passa) | apanhada | `ChavesDeForaTest.umUserIdComMarcasAlternadasLeSeDepressa`, `NormalizacaoTest.aNormalizacaoSoTemDeContarMarcasEModificadores` |
| M130 | o poema volta à normalização do Java (quadrática com marcas alternadas) | apanhada | `NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp` |
| M131 | a prosa volta à normalização do Java (quadrática com marcas alternadas) | apanhada | `NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp` |

Isto deteta defesas sem teste; não prova que as defesas chegam nem que não há outras faltas.
<!-- fim: gerado por tools/mutacoes_1_10.py -->

### O que NÃO foi auditado na 1.10

- **Não foi experimentado num telemóvel verdadeiro**, só no Robolectric: que navegador abre, como o
  navegador oferece o `.asc` descarregado, se o seletor de ficheiros o mostra, e se a app de email
  aceita o endereço já escrito (`EXTRA_EMAIL`).
- **O keys.openpgp.org não entra nos testes**, porque a app não liga. A página da pesquisa e o
  ficheiro da chave foram vistos à mão a partir daqui, a 22 e 23-12-2026, com o email do CERT.PT
  (público), e nunca com dados teus.
- **A impressão digital do CERT.PT** foi conferida no keys.openpgp.org e no Trusted Introducer. O site
  do CNCS não abriu daqui, e mais ninguém a voltou a conferir.
- **Emails parecidos** (outro domínio, letras trocadas) não avisam: a comparação é de emails, não de
  pessoas. O aviso lê o email como se vê depois de tirar os invisíveis, mas não junta letras parecidas
  de outros alfabetos (um "с" cirílico no lugar do "c"). Com um ponto ou um + colado antes
  («CERT.PT.cert@cert.pt», «a+cert@cert.pt»), lê-se como um email só, tal como maria.ana@… não é
  ana@…. Um email escrito ao contrário com um
  controlo de direção (U+202E) também não é apanhado, e o ecrã pode mostrá-lo direito. O nome de um
  contacto com controlos de direção também pode aparecer trocado noutros ecrãs da app, e isso não
  foi mexido. Confirmar a impressão digital continua a ser o que protege.
- **O aviso conta todos os user IDs**, também os revogados: uma chave com um email antigo revogado
  ainda avisa. Foi de propósito (mais vale avisar a mais).
- **A data até à qual se pode encriptar** segue a regra da PGPainless 1.7.8
  (`getExpirationDateForUse`: a mais tardia das subchaves de encriptação, sem passar a da principal),
  conferida no bytecode. Não foi testada com chaves do GnuPG com várias subchaves de encriptação
  rodadas.
- **A marca do CERT.PT não vai nos backups**, como as outras preferências: depois de restaurar um
  backup noutro telemóvel, o CERT.PT volta a entrar uma vez, mesmo que o tivesses apagado.
- **Como o Android desenha os carateres invisíveis e os de controlo** não foi visto num telemóvel. Por
  isso a leitura dos emails conta as duas maneiras: tirados e como espaço.
- **A contagem da `Normalizacao`** (marcas e modificadores) foi conferida nos dados do Unicode do
  Java 21 e do Perl 5.38, os dois com o Unicode 15.0. O Android normaliza com o ICU, com a sua versão
  do Unicode, e essa não foi conferida: um carater novo que não fosse marca nem modificador e
  começasse por um não inicial voltaria a deixar a normalização lenta, só no Android. O teste falha
  quando o Java onde corre tiver um carater assim.
- **Os tempos são de um computador** (Java 21), não de um telemóvel, que é mais lento. Os testes
  mostram que o tempo cresce em linha reta com o tamanho do texto, não quanto demora no telemóvel.
- **Outros sítios com tempo quadrático.** Depois do defeito 6, procurei as outras normalizações e as
  expressões regulares aplicadas a texto de fora: as normalizações que ficaram são as da palavra-passe
  do backup e do código secreto (escritos pela própria pessoa), e as expressões regulares são
  lineares (sem repetições que se sobreponham). O resto do código que lê texto de fora não voltou a
  ser revisto à procura de tempo quadrático.

### As suites na 1.10.0

No commit 9838208 (o da corrida final das mutações), as duas suites correram do zero, uma a seguir à
outra, e passaram todas: no núcleo, 255 funções de teste em 33 classes (7 são estudos que só correm
quando pedidos); na app, 74 funções de teste em 10 classes. As contas saíram dos XML do JUnit, com
`tools/falhas_junit.py` (os estudos, do atributo `skipped`).

## 1.11: a chave pública por NFC (ponto 16)

Um telemóvel faz de cartão (Host Card Emulation, `HostApduService`) e o outro lê-o (modo de leitor,
`IsoDep`). O protocolo é Kotlin puro, no núcleo (`core/ChaveNfc.kt`), e testa-se no computador
ligando o leitor ao cartão no mesmo processo (`ChaveNfcTest`). A ligação ao Android está em
`app/PartilhaNfc.kt` e `MainActivity` (os diálogos), e testa-se com o Robolectric (`NfcAppTest`).
A chave lida entra pelo mesmo `importPublic` do QR.

### O desenho, confirmado antes do código

A documentação e o código do Android foram lidos por dois agentes de leitura, a 23-12-2026: o
primeiro leu as páginas da documentação, o segundo o código (AOSP). As frases entre aspas, em inglês,
são as que eles copiaram das páginas. O primeiro apanhou dois erros do resumo automático das páginas:
para o `enableReaderMode` e para o `removeAidsForService`, o resumo dizia "não encontrado", e o texto
da página tinha as frases. As citações vêm do texto.

**Na documentação** (developer.android.com):

- `NfcAdapter.enableReaderMode`: "In this mode the NFC controller will only act as an NFC tag
  reader/writer, thus disabling any peer-to-peer (Android Beam) and card-emulation modes of the NFC
  adapter on this device." Por isso é **um toque para cada sentido**. No IDEIAS, ponto 16, eu tinha
  escrito "nos dois sentidos com um toque": estava errado. Erro meu, apanhado aqui, antes do código.
- A mesma página: "For interacting with tags that are emulated on another Android device using
  Android's host-based card-emulation, the recommended flags are `FLAG_READER_NFC_A` and
  `FLAG_READER_SKIP_NDEF_CHECK`." São as que a app usa.
- `HostApduService`: num AID privado, "bits 8-5 of the first byte must each be set to '1'" (começa por
  F), e "If you do use proprietary AIDs, it is recommended to choose an AID of at least 6 bytes, to
  reduce the risk of collisions". O AID da app tem 7 bytes, tirados ao acaso: `F0CA9FC9956691`.
- O guia do HCE: "Set the `android:exported` attribute to `true`, and require the
  `android.permission.BIND_NFC_SERVICE` permission in your service declaration", porque "Since
  `android.permission.BIND_NFC_SERVICE` is a system permission, this effectively enforces that only
  the Android OS can bind to your service." E: "Your application also needs to hold the `NFC`
  permission to register as an HCE service." É a permissão nova da 1.11 (serve também para ler).
- `CardEmulation.setPreferredService`: "The specified Activity must currently be in resumed state", e
  "this preference is not persisted by the OS". A app chama-o ao abrir o ecrã de partilha (com a
  atividade à frente) e tira-o no `onPause`, como a página sugere.
- O guia do HCE, sobre o tamanho: "A reasonable upper bound is about 1 KB of data, which can usually
  be exchanged within 300 ms." O máximo de uma resposta do HCE não vem na documentação; a do `IsoDep`
  diz que um APDU normal leva até 255 bytes de dados ("a maximum APDU length of 261 bytes"). A app
  pede partes de 240 bytes, com pedidos de 5 bytes.
- O desbloqueio: "By default, device unlock is not required, and your service is invoked even if the
  device is locked" (o guia, para o Android 9 e anteriores). No código (`ApduServiceInfo`, Android
  14), por omissão `requireDeviceUnlock` é falso e `requireDeviceScreenOn` é verdadeiro (o agente
  descreveu o código, não o citou). A app põe os dois a verdadeiro.

**No código do Android** (AOSP, licença Apache-2.0):

- O NFC só se conseguiu ler na etiqueta `android-14.0.0_r1` (no ramo principal, os endereços deram
  404). Em `CardEmulationManager.isServiceRegistered`, que o `setPreferredService` chama:

  ```
  // If we don't know about this service yet, it may have just been enabled
  // using PackageManager.setComponentEnabledSetting(). The PackageManager
  // broadcasts are delayed by 10 seconds in that scenario, which causes
  // calls to our APIs referencing that service to fail.
  // Hence, update the cache in case we don't know about the service.
  if (DBG) Log.d(TAG, "Didn't find passed in service, invalidating cache.");
  mServiceCache.invalidateCache(userId, true);
  ```

  Ou seja, **`setPreferredService` obriga o NFC a reler a lista de serviços** quando não conhece o
  serviço. A app chama-o logo depois de ligar o serviço.
- Em `HostEmulationManager`: `static final byte[] AID_NOT_FOUND = {0x6A, (byte)0x82};`, enviado quando
  nenhum serviço registou o AID (`// Tell the remote we don't handle this AID`), e também quando falta
  desbloquear o telemóvel ou ligar o ecrã. O serviço da app, sem partilha aberta, responde o mesmo.
  Quem sonda o AID não distingue "a app, sem partilha" de "um telemóvel sem a app" pela resposta.
  Pelo tempo não foi medido; com o serviço desligado, nem há código da app a correr.
- `PackageManagerService` (ramo principal, no espelho do GitHub; o agente leu até a meio do ficheiro):
  `private static final long BROADCAST_DELAY = 1 * 1000L; // 1 second (in millis)`, e 10 s só no
  arranque do telemóvel (`BROADCAST_DELAY_DURING_STARTUP`; o agente juntou o nome de dois pedaços da
  página). Só as mudanças com `DONT_KILL_APP` esperam. Eu lembrava-me de 10 s em geral: estava
  errado. O comentário do NFC fala em 10 s; o NFC lido é o do Android 14, e o
  `PackageManagerService` o de agora.

### O protocolo e as defesas

| Defesa | Onde | Teste |
|---|---|---|
| Sem o ecrã de partilha aberto, o serviço está desligado: vem assim no manifesto, e a app só o liga com o diálogo aberto | `AndroidManifest.xml`, `PartilhaNfc` | `NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto` |
| Fechar, voltar atrás ou sair da app fecham a partilha (primeiro a chave, depois o serviço) e tiram a preferência | `MainActivity.fecharNfc`, `onPause` | `NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha` |
| Ao abrir, a app desliga um serviço que tenha ficado ligado de uma queda | `MainActivity.onCreate` | `NfcAppTest.seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir` |
| Sem partilha, o cartão responde `6A 82` a tudo | `ChaveNfc.resposta` | `ChaveNfcTest.semPartilhaAbertaOCartaoNaoDaNada` |
| Só a parte pública: `Partilha.de` só aceita um `PGPPublicKeyRing` | `ChaveNfc.Partilha` | `ChaveNfcTest.oCartaoSoServeAParteDaChaveQueEPublica` (com controlo: na privada, a mesma contagem encontra os pacotes secretos) |
| O cartão recusa pedidos mal feitos e nunca rebenta | `ChaveNfc.resposta` | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos` (16 casos com o código esperado), `oCartaoSoDaDadosAPedidosBemFeitos` (30 000 pedidos estragados, com um oráculo da resposta certa) |
| O leitor aceita no máximo o tamanho do QR (44 000 bytes) e, lido o cabeçalho, sabe quantos pedidos vai fazer (no máximo 185) | `ChaveNfc.ler` | `ChaveNfcTest.oLeitorDesconfiaDoCartao`, `umCartaoHostilNaoPrendeOLeitor` (3000 cartões hostis, nenhum passa do limite) |
| O leitor recusa partes do tamanho errado, outra versão e um cabeçalho do tamanho errado, e confere o SHA-256 | `ChaveNfc.ler` | `ChaveNfcTest.oLeitorDesconfiaDoCartao` (14 cartões estragados, cada um com a sua explicação) |
| O leitor desiste ao fim de 20 s | `ChaveNfc.ler` | `ChaveNfcTest.umCartaoLentoNaoPrendeOLeitor` (relógio falso; controlo: o mesmo cartão, rápido, lê-se) |
| Uma ligação perdida explica-se, não rebenta | `ChaveNfc.ler`, `MainActivity.lerEtiqueta` | `ChaveNfcTest.oLeitorDesconfiaDoCartao`, `NfcAppTest.oLeitorExplicaOQueCorreuMal` |
| O modo de leitor só fica ligado com o ecrã de leitura aberto | `MainActivity.lerPorNfc`, `fecharNfc` | `NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto` |
| A chave lida entra pelo caminho do QR, com os avisos, e por verificar | `MainActivity.fimDaLeituraNfc` | `NfcAppTest.aChaveLidaEntraPeloCaminhoDeSempreComOsAvisos` |
| Uma leitura que acaba depois de cancelar não entra | `MainActivity.fimDaLeituraNfc` | `NfcAppTest.umaChaveQueChegaDepoisDeCancelarNaoEntra` |
| O formato publicado não muda (AID, pedidos, cabeçalho) | `ChaveNfc` | `ChaveNfcTest.oFormatoEstaFixado` |
| O serviço está declarado como deve: `BIND_NFC_SERVICE`, desligado, desbloqueado e ecrã ligado, um só AID, o do protocolo | `AndroidManifest.xml`, `res/xml/servico_nfc.xml` | `NfcAppTest.oServicoEstaDeclaradoComoDeve`; no APK, `tools/auditar_nfc.py` |

### Erros meus e do instrumento, apanhados antes de sair

1. **"Nos dois sentidos com um toque"** (IDEIAS, ponto 16): errado, ver acima.
2. **O instrumento mexia no que media.** `Robolectric.buildService` liga o componente para o poder
   criar: medido, o estado passava de `DISABLED` (2) a `ENABLED` (1). A ajuda do teste que chamava o
   serviço voltava a ligar o que a app tinha acabado de desligar, e dois testes falhavam. O teste
   passou a criar o serviço à mão (`ServicoNfc()`). **E a minha primeira explicação estava errada:**
   atribuí a falha a um defeito do Robolectric com o `COMPONENT_ENABLED_STATE_DEFAULT`, e mudei o
   código para `DISABLED` por causa disso. Depois de encontrar a causa, repus o `DEFAULT` à experiência, sem
   o `buildService`: os 11 testes passaram. O código ficou com `DISABLED` por outra razão (não
   depende do manifesto), e só escreve quando o estado muda.
3. **`Tag.createMockTag` mudou na API 34** (ganhou um quarto argumento). Só afeta o teste.
4. **O `auditar_nfc.py` contava duas vezes a mesma falha** quando a cadeia se partia: no APK 1.10.0
   dizia 3 falhas onde havia 2. Corrigido; as provas passaram a dar uma falha por estrago.
5. **A lista de permissões do `auditar-apk.sh` comparava pedaços de nome.** "CAMERA" deixava passar
   `android.permission.SYSTEM_CAMERA`, e o sufixo `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` de outra
   app também passava. Passou a comparar nomes inteiros. Controlos, com o filtro antigo e o novo lado
   a lado:

   | Permissões no APK | Filtro antigo | Filtro novo |
   |---|---|---|
   | `CAMERA` e `NFC` (as esperadas) | apanha (o `NFC` não estava na lista) | passa |
   | `android.permission.SYSTEM_CAMERA` | passa | apanha |
   | `android.permission.NFC_TRANSACTION_EVENT` | apanha | apanha |
   | `android.permission.NFC_PREFERRED_PAYMENT_INFO` | apanha | apanha |
   | `app.reczi.pgp.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | passa | passa |
   | `outra.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | passa | apanha |

6. **O `AttackTest.onlyTheFrontDoorIsOpen` exigia uma lista de permissões sem `NFC`, e "nenhum
   serviço".** Vi-o ao reler o teste antes da suite completa. Medido no commit f2e9acd: falhava na
   lista de permissões. A parte dos serviços passava, mas sem ver nada: o teste pedia os componentes
   sem `MATCH_DISABLED_COMPONENTS`, e um componente desligado não aparece (medido com uma sonda: sem a
   bandeira, a lista de serviços vinha vazia; com ela, aparece o `ServicoNfc`, desligado, exportado,
   com `BIND_NFC_SERVICE`). **Ou seja, até à 1.11 o teste não via componentes desligados:** um
   recetor, serviço ou fornecedor exportado e desligado, que a app pudesse ligar depois, passava. A
   auditoria do APK não tinha este ponto cego: lê o manifesto inteiro, e foi ela que listou o serviço.
   O teste passou a pedir os componentes com `MATCH_DISABLED_COMPONENTS`, a aceitar só o serviço do
   NFC (com `BIND_NFC_SERVICE`, desligado) e a permissão `NFC`. Prova: a M152 (tirar o
   `BIND_NFC_SERVICE` do manifesto, com o serviço desligado) passou a ser apanhada também por ele.
7. **A defesa contra um relé assentava num comportamento sem teste:** a app só oferece para encriptar
   as tuas chaves e os contactos verificados (a lista de Escrever, onde também vão dar Responder e
   Conversa, que além disso só aparecem com o contacto verificado), mas nenhum teste o provava.
   `NfcAppTest.umaChaveLidaPorNfcSoServeParaEncriptarDepoisDeVerificada` prova-o de ponta a ponta: a
   chave lida não aparece em Escrever e, depois de verificada, aparece. A M166 (tirar o filtro) é
   apanhada por ele.
8. **O atraso do aviso do sistema:** lembrava-me de 10 s; são 1 s (10 s só no arranque).
9. **A lista de permissões do README** não tinha a `USE_BIOMETRIC`, que lá está desde a impressão
   digital.
10. **Um número de cabeça:** no rascunho desta secção escrevi que uma chave RSA eram "6 a 7 pedidos".
    Medido com o código da app, antes de qualquer commit: são 11 (ver abaixo).
11. **A corrida das mutações dizia só o commit do fim.** A corrida de ensaio começou no f2e9acd e
    acabou no 35ce24d, porque fiz commit da documentação a meio; o texto gerado diz só "35ce24d".
    Entre os dois não há diferenças no código (conferido com `git diff`), por isso os resultados
    valem para o f2e9acd, mas o texto não o dizia. O `tools/mutacoes_1_11.py` passou a registar o
    commit, e se há alterações por commitar no código ou nos testes, no início e no fim da corrida.

### A auditoria do APK

O `tools/auditar-apk.sh` passou a aceitar a permissão `NFC` e o serviço, e a exigir que a câmara e o
NFC não sejam obrigatórios. O serviço é conferido por `tools/auditar_nfc.py`, que segue a cadeia como
o Android: o único `<service>`, a meta-data `host_apdu_service`, o id do recurso, o ficheiro na tabela
de recursos (no APK de release o caminho vem encurtado, `res/3W.xml`) e, nele, as condições e o AID.
Com `--provas`, estraga as dumps do APK uma coisa de cada vez (15 estragos: sem a permissão, outra
permissão, ligado, sem `enabled`, um segundo serviço, uma ação a mais, outra meta-data, um recurso
que não existe, sem desbloqueio (falso e ausente), sem ecrã ligado, pagamentos, outro AID, um AID a
mais, um filtro de prefixo) e confirma que cada um faz falhar pelo menos uma verificação; sem
estragos, nenhuma falha (controlo positivo). No APK da 1.10.0, que não tem NFC, a auditoria inteira
falha em 2 verificações, como devia.

### Mutação das defesas da 1.11

O mesmo método da 1.10 (`tools/mutacoes_1_11.py`): tira uma defesa de cada vez, corre as classes de
teste do NFC (`ChaveNfcTest`, `NfcAppTest` e, desde a corrida final, o
`AttackTest.onlyTheFrontDoorIsOpen`) e confirma que falha um dos testes destinados a essa defesa.

- **Corrida de ensaio** (código do f2e9acd; ver o erro 11 acima): 34 mutações, 34 apanhadas, cada
  uma por um dos testes que lhe estavam destinados (`pesquisa/nfc/mutacoes-1.11-ensaio.md`).
- **Depois do ensaio** juntaram-se o teste do relé (M166) e o `AttackTest` corrigido (M151 e M152
  passam a esperá-lo também). Antes de repetir tudo, as duas mutações que dependiam disso correram
  sozinhas: a M152 fez falhar o `AttackTest.onlyTheFrontDoorIsOpen` e o
  `NfcAppTest.oServicoEstaDeclaradoComoDeve`; a M166, o teste do relé.
- **Corrida final**, toda no mesmo commit (o texto abaixo é gerado pelo script e diz qual):

<!-- início: gerado por tools/mutacoes_1_11.py; não editar à mão -->
Código: 552134f. Gerado a 2026-12-23 18:49 UTC.

Sem mutação passou tudo: app: 13 funções de teste; core: 10 funções de teste.

35 mutações (17 no núcleo, 18 na app): 35 apanhadas. Depois de cada uma, o ficheiro voltou ao original (SHA-256 conferido).

| Mutação | O que tira | Resultado | Funções de teste que falharam |
|---|---|---|---|
| M132 | sem partilha aberta, o cartão responde "tudo bem" em vez de "não encontrado" | apanhada | `ChaveNfcTest.semPartilhaAbertaOCartaoNaoDaNada` |
| M133 | o cartão aceita um SELECT de qualquer AID | apanhada | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos` |
| M134 | o cartão não confere o Lc do SELECT | apanhada | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos` |
| M135 | o cartão serve uma parte depois da última (e rebenta) | apanhada | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos` |
| M136 | o cartão não confere o tamanho nem o Le do pedido de uma parte | apanhada | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos` |
| M137 | o cartão não confere o tamanho mínimo de um pedido (e rebenta com um vazio) | apanhada | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos` |
| M138 | o cartão não confere P1 e P2 do SELECT | apanhada | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `ChaveNfcTest.oCartaoSoDaDadosAPedidosBemFeitos` |
| M139 | uma partilha vazia é aceite | apanhada | `ChaveNfcTest.osTamanhosNaFronteiraDasPartes` |
| M140 | uma partilha maior do que o QR é aceite | apanhada | `ChaveNfcTest.osTamanhosNaFronteiraDasPartes` |
| M141 | o leitor aceita um cabeçalho de tamanho errado | apanhada | `ChaveNfcTest.oLeitorDesconfiaDoCartao` |
| M142 | o leitor não confere a versão | apanhada | `ChaveNfcTest.oLeitorDesconfiaDoCartao` |
| M143 | o leitor aceita um tamanho acima do máximo (e pede as partes que o cartão quiser) | apanhada | `ChaveNfcTest.oLeitorDesconfiaDoCartao`, `ChaveNfcTest.umCartaoHostilNaoPrendeOLeitor` |
| M144 | o leitor não confere o tamanho de cada parte | apanhada | `ChaveNfcTest.oLeitorDesconfiaDoCartao` |
| M145 | o leitor não confere a soma de controlo (SHA-256) | apanhada | `ChaveNfcTest.oLeitorDesconfiaDoCartao`, `ChaveNfcTest.umCartaoHostilNaoPrendeOLeitor` |
| M146 | o leitor não tem prazo (um cartão lento prende-o) | apanhada | `ChaveNfcTest.umCartaoLentoNaoPrendeOLeitor` |
| M147 | uma ligação perdida rebenta em vez de se explicar | apanhada | `ChaveNfcTest.oLeitorDesconfiaDoCartao` |
| M148 | o AID muda (o formato publicado) | apanhada | `ChaveNfcTest.oFormatoEstaFixado` |
| M149 | fechar a partilha não apaga a chave (o serviço continua a responder) | apanhada | `NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto`, `NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha` |
| M150 | fechar a partilha não desliga o serviço | apanhada | `NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto`, `NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha`, `NfcAppTest.seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir` |
| M151 | o serviço vem ligado no manifesto | apanhada | `AttackTest.onlyTheFrontDoorIsOpen`, `NfcAppTest.oServicoEstaDeclaradoComoDeve` |
| M152 | qualquer app se pode ligar ao serviço (sem BIND_NFC_SERVICE) | apanhada | `AttackTest.onlyTheFrontDoorIsOpen`, `NfcAppTest.oServicoEstaDeclaradoComoDeve` |
| M153 | o serviço responde com o telemóvel bloqueado | apanhada | `NfcAppTest.oServicoEstaDeclaradoComoDeve` |
| M154 | o AID do manifesto deixa de ser o do protocolo | apanhada | `NfcAppTest.oServicoEstaDeclaradoComoDeve` |
| M155 | sair da app não fecha a partilha nem o modo de leitor | apanhada | `NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto`, `NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha` |
| M156 | voltar atrás no ecrã de partilha não a fecha | apanhada | `NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha` |
| M157 | voltar atrás no ecrã de leitura não desliga o modo de leitor | apanhada | `NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto` |
| M158 | ao abrir, a app não desliga um serviço que ficou ligado de uma queda | apanhada | `NfcAppTest.seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir` |
| M159 | fechar não tira a preferência do serviço | apanhada | `NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto`, `NfcAppTest.voltarAtrasOuSairDaAppFechaAPartilha` |
| M160 | fechar não desliga o modo de leitor | apanhada | `NfcAppTest.oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto`, `NfcAppTest.oLeitorExplicaOQueCorreuMal`, `NfcAppTest.aChaveLidaEntraPeloCaminhoDeSempreComOsAvisos` |
| M161 | uma chave que chega depois de cancelar entra na mesma | apanhada | `NfcAppTest.umaChaveQueChegaDepoisDeCancelarNaoEntra` |
| M162 | a chave lida entra por um atalho, sem os avisos nem a verificação | apanhada | `NfcAppTest.aChaveLidaEntraPeloCaminhoDeSempreComOsAvisos`, `NfcAppTest.umaChaveLidaPorNfcSoServeParaEncriptarDepoisDeVerificada` |
| M163 | o botão de partilhar aparece num telemóvel que não faz de cartão | apanhada | `NfcAppTest.comNfcMasSemFazerDeCartaoSoLe`, `NfcAppTest.semNfcOsBotoesNaoAparecem` |
| M164 | o botão de ler aparece num telemóvel sem NFC | apanhada | `NfcAppTest.semNfcOsBotoesNaoAparecem` |
| M165 | com o NFC desligado, abre-se a partilha na mesma (sem dizer como o ligar) | apanhada | `NfcAppTest.comONfcDesligadoDizComoLigar` |
| M166 | Escrever oferece contactos por verificar (uma chave trocada por um relé serviria logo) | apanhada | `NfcAppTest.umaChaveLidaPorNfcSoServeParaEncriptarDepoisDeVerificada` |

Isto deteta defesas sem teste; não prova que as defesas chegam nem que não há outras faltas.
<!-- fim: gerado por tools/mutacoes_1_11.py -->

Conferido à parte, a partir do JSON (`pesquisa/nfc/mutacoes-1.11.json`): as 35 compilaram, todas
fizeram falhar pelo menos um teste destinado a elas, e o `AttackTest.onlyTheFrontDoorIsOpen` falhou
com a M151 e com a M152. O commit não mudou durante a corrida, e não havia alterações por commitar no
código nem nos testes.

### O que NÃO foi auditado na 1.11

- **Não foi experimentado entre dois telemóveis verdadeiros.** O Robolectric simula o adaptador de
  NFC, a emulação de cartão e o gestor de pacotes; não simula o encaminhamento do AID nem o rádio.
  Fica por ver: quanto tempo o Android demora a ver o serviço depois de a app o ligar; o NFC seguro
  (Android 10+); as diferenças entre fabricantes; e o que acontece se outra app registar o mesmo AID
  (com a app à frente, a preferência devia ganhar).
- **O caminho do `IsoDep` só foi testado com a sombra do Robolectric**, que não responde a nada: só
  se viu o caso da ligação perdida. A conversa inteira testa-se ligando o leitor ao cartão no mesmo
  processo, sem rádio.
- **Os tempos não foram afinados num telemóvel:** 2 s por pedido e 20 s para a leitura inteira.
  Medido com o código da app: uma chave Curve25519 (a de omissão) tem 680 bytes e são 4 pedidos; uma
  RSA de 4096 bits, 2250 bytes e 11 pedidos; a chave do CERT.PT fixada na app, 9293 bytes e 40
  pedidos; o máximo são 185. Ao ritmo que o guia do HCE dá como razoável (1 KB em 300 ms), a RSA
  levaria menos de 1 s e a chave maior que a app aceita (44 000 bytes) uns 13 s, abaixo dos 20 s do
  prazo, mas não muito. É uma conta, não uma medida.
- **O NFC não é cifrado**, de propósito: só passa a chave pública. Com o ecrã de partilha aberto, uma
  antena perto lê-a (o nome e o email). Um relé pode trocá-la a meio; isso não passa da verificação
  da impressão digital, que se faz com a pessoa à frente, e até lá a chave não serve para encriptar
  (testado na 1.11).
- **O ecrã de partilha não se fecha sozinho**: fecha-se ao sair da app ou quando o ecrã se desliga.
- **O que o telemóvel mostra por NFC fora da app** (o próprio controlador, outras apps com HCE) não é
  da app e não foi visto.
- **Registar o AID em tempo de execução** (`registerAidsForService`) não foi usado: o serviço desligado
  chega. Não se confirmou se esse registo fica guardado depois de a app fechar: o ficheiro do Android
  que o diria (`RegisteredServicesCache`) deu 404.
- **Do código do Android, ficou por ler:** onde o aviso atrasado é enviado (`SEND_PENDING_BROADCAST`),
  o caminho de `setComponentEnabledSetting` até ele, e a segunda metade do `PackageManagerService`.
  As descrições de `requireDeviceUnlock` e `requireDeviceScreenOn` vieram do resumo automático da
  página, não do texto.
- **A `PartilhaNfc` só escreve o estado do serviço quando ele muda.** Isso não é uma defesa e não tem
  teste próprio: se a condição se invertesse, a partilha deixava de funcionar ou de fechar, e aí os
  testes de partilha falham; se desaparecesse, a app escrevia à toa, e nenhum teste o vê.

### As suites na 1.11.0

Do zero (`cleanTest`), no commit 552134f, antes da corrida final das mutações:

- **Núcleo:** 34 classes, 265 funções de teste, 0 falharam (7 são os estudos que só correm quando
  pedidos, os mesmos da 1.10). Mais 10 funções e uma classe do que na 1.10: o `ChaveNfcTest`.
- **App (Robolectric):** 11 classes, 86 funções de teste, 0 falharam. Mais 12 funções e uma classe:
  o `NfcAppTest`.

Contadas a partir dos XML do JUnit, por script.

O APK assinado deste commit passou o `tools/auditar-apk.sh` (com o `auditar_nfc.py`) e o
`auditar_nfc.py --provas`. Compilado outra vez num worktree à parte, no mesmo commit, saiu igual
byte a byte: APK `b1f896394ba1e7a9df3ed5cfb63f47d9b7db71352b99e9c55d472dc5319e16e5`,
desfazedor `81887715fc49cba3a6297667ecd2ef37f6882244471b587e5ff8d5659419bc91`.

## 1.14: o poema v6 (ponto 7, fase 2)

Um formato novo de poema, que escreve no lugar do da 1.8 (regra 10 do `IDEIAS.md`). O estudo está na
fase 2 do `pesquisa/poema_contexto/RELATORIO.md`.

### O que muda e o que fica

- **Fica o selo.** O poema v6 usa o selo v5 da 1.8, sem mudanças: tamanho aos degraus, comprimento
  cifrado, e a etiqueta que decide se a mensagem é dali.
- **Muda só a maneira de pôr os bytes em palavras.** `Disguise.Style.Cancioneiro2` fica no fim do
  enum, e os ids de formato guardados nas definições não mudam. A leitura experimenta o v6 e depois o
  v5. Um poema lido com o leitor errado dá bytes ao acaso, e a etiqueta recusa-os.
- **O PGP, o email, o código e a conversa privada** não mudaram. A conversa privada em poema passa a
  escrever v6.

### Entradas hostis

- **O leitor nunca falha:** qualquer texto dá bytes, e é o selo que os recusa.
- **A memória dos códigos tem limite.** Guarda os códigos já feitos, mas só para os contextos da
  tabela (1304), e os que não estão na tabela usam um código por lista.
- **Tempos medidos no `Cancioneiro2Test`** (JVM deste contentor, não um telemóvel):
  - um texto com todos os contextos da tabela, de 592 mil carateres, lê-se em 0,5 s;
  - 1,2 milhões de carateres, em 1,2 s.
- **As tabelas estão presas** por SHA-256: o resumo do léxico e a tabela de pares. Os 10 poemas
  escritos pelo protótipo em Python têm de se ler no Kotlin.

### O que NÃO foi auditado na 1.14

- **Mutações:** não correram nesta versão.
- **Revisão às cegas** do poema v6: é o ponto 8 e precisa do teu OK.
- **Num telemóvel:** os tempos são todos da JVM deste contentor.
- **Apps de mensagens que juntam linhas:** o poema v6 lê-se linha a linha e, assim, não abre. Só está
  escrito na ajuda; não se viu que apps o fazem.

### As suites na 1.14.0

- **Núcleo:** 39 classes, 297 funções de teste, 0 falharam (7 são os estudos que só correm quando
  pedidos). Correu na pasta de trabalho, antes do commit, em 19,1 minutos. Depois disso só mudou uma
  expressão regular do `Cavaqueira.kt` (em baixo), e as três classes que testam o `Cavaqueira`
  correram outra vez: `CavaqueiraTest`, `DecoyTest` e `NormalizacaoTest`, 10 funções, 0 falharam. O
  `TamanhoTest` também o usa, mas é um estudo que só mede tamanhos e nunca falha; não voltou a
  correr.
- **App (Robolectric):** 11 classes, 86 funções de teste, 0 falharam.

Contadas a partir dos XML do JUnit, por script.

**Duas falhas que vinham da 1.12.** Na 1.12 e na 1.13 só correram os testes de ida e volta da app, e
não a suite inteira. Foi isso que as deixou passar. A suite inteira desta versão apanhou-as:

- **`AndroidRegexTest`:** a expressão que parte as frases da conversa disfarçada (`PARTE`, no
  `Cavaqueira.kt`) tinha chavetas sem barra dentro de `[...]`. Agora levam barra, e a expressão diz o
  mesmo. Compilei a antiga com o ICU 74 (a biblioteca de expressões do Android), por `ctypes`, e o
  ICU aceita-a; a expressão que partiu a 1.4 (`\{[^}]*}`) é recusada, como devia. Por isso, a 1.12 e
  a 1.13 não deviam ter falhado nos telemóveis com esse ICU: a regra do teste é mais apertada do que
  o ICU. Não vi o ICU das versões mais antigas do Android.
- **`PrivacyFlowTest`:** o teste ainda esperava três formatos de escrita, e a 1.12 juntou a conversa
  (ponto 17, pedida por ti). Agora espera quatro e chama-se `onlyFourFormatsAreWritten`.

**O Maven Central recusou um ficheiro.** O Robolectric precisa do
`nativeruntime-dist-compat-1.0.16.jar`, e o Maven Central respondeu 429 (pedidos de mais). O ficheiro
estava na cache do Gradle, com o SHA-256 que o `gradle/verification-metadata.xml` fixa, e foi
servido de uma pasta local por um script de arranque do Gradle que não está no repositório. O
Gradle verificou o SHA-256 na mesma.

O APK assinado da 1.14.0 tem o SHA-256
`b6436cc9541a4a607e01df3c351493eb916a0d44c29faadeff93f21e00e664be` (4 253 508 bytes):
versionCode 22, o certificado de sempre (`2330f313…a724c3`) e sem a permissão INTERNET. A
compilação do zero noutra pasta não foi repetida.

## Ponto 8: modelo formal da conversa privada (26-12-2026)

Um modelo no ProVerif 2.05, feito à mão a partir do `ConversaPrivada.kt`, com onze cenários: o
atacante controla a rede e, em cada um, sabe mais alguma coisa (o código, uma chave PGP, as duas,
antes ou depois das conversas). Está em `pesquisa/proverif/`, com o mapa para as linhas do código,
o modo de correr e o resultado de cada pergunta (`resultados.txt`).

- **Confirma os limites já escritos** no `THREAT_MODEL.md`, para a versão 1 e para a 2.
- **Novo:** quem tem o código e a chave PGP do Rui faz-se passar pela Ana só no começo. Não lê a
  resposta do Rui nem consegue escrever a mensagem seguinte.
- **Usar a subchave PGP também na conversa** não abre nenhum ataque no modelo, mesmo que o atacante
  ponha os telemóveis a fazer a conta do PGP com pontos escolhidos por ele.

**O que não prova:** o estado da conversa (reenvios, mensagens saltadas, começos ao mesmo tempo), o
que vem depois da terceira mensagem, o selo de fora, o disfarce, e que o código faz o que o modelo
diz. As cifras são perfeitas no modelo, a Quinas incluída. Ninguém de fora o reviu. A revisão às
cegas do ponto 8 continua por fazer.
