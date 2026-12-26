# Modelo de ameaça do Reczi cypher

Versão 1.15.0. Este documento diz o que a app protege, contra quem, e onde acaba. Serve para quem a
usa decidir se lhe serve, e para uma auditoria comparar com o código.

Regra do documento: cada garantia e cada limite apontam para o sítio onde se confirmam, um ficheiro
ou um teste. Uma garantia sem teste é uma intenção. Os caminhos são relativos a esta pasta:
`core/` é o núcleo (Kotlin puro, `core/src/main/kotlin/app/reczi/pgp/core/`), `app/` é a app
Android (`app/src/main/kotlin/app/reczi/pgp/`), e os testes estão em `*/src/test/`. O que só se prova num
Android a sério está em `app/src/androidTest/` (1.15).

A app nunca teve uma auditoria independente. Foi desenhada, atacada e medida por quem a fez.

## 1. O que há para proteger

| Ativo | Onde vive | Como está protegido |
|---|---|---|
| Chaves privadas OpenPGP | Cofre (`sec-<impressão digital>`) | Palavra-passe OpenPGP (mín. 12 caracteres; AES-256, SHA-512 iterado, contagem 65 011 712) e, por cima, a cifra do cofre |
| O texto das mensagens | Só em memória e no ecrã, enquanto estão abertas | OpenPGP em trânsito; ecrã protegido; apagado do ecrã ao fim de 5 min fora da app |
| Com quem falas | Contactos e lista de verificados, no cofre | Cifra do cofre; nomes dos ficheiros aleatórios |
| Códigos secretos | Chaves derivadas (nunca a frase), no cofre | Cifra do cofre |
| Notas | Cofre | OpenPGP para as tuas chaves e cifra do cofre |
| PIN da app e PIN de pânico | Cofre | scrypt (N=2^14, r=8, p=1) com sal, e cifra do cofre |
| Preferências pessoais (formato por contacto, backups feitos) | Cofre | Cifra do cofre |
| Mensagens em trânsito | A app de mensagens que escolheres | OpenPGP, e opcionalmente disfarce e código secreto; ou, na conversa privada, o código e as chaves da conversa (desde a 1.9, com o começo ligado também às chaves PGP dos dois) |
| Estado da conversa privada (as chaves atuais de cada conversa) | Cofre (`chat-<impressão digital>`), um por contacto | Cifra do cofre; nunca vai no backup; apaga-se quando o código muda ou é apagado, e quando o contacto é apagado |
| Fixação na versão 2 da conversa privada (1.9: "este contacto já usa a versão ligada às chaves") | Cofre (`chatfixa-<impressão digital>`), um por contacto | Cifra do cofre; não vai no backup; sai com o contacto |

A "cifra do cofre" é AES-256-GCM por ficheiro, com uma chave do Android Keystore que não sai do chip
de segurança (StrongBox, quando existe). Atenção: só as chaves privadas e as notas precisam também
da palavra-passe OpenPGP. O resto do cofre (contactos, verificados, códigos, PIN, preferências)
depende só da chave do Keystore.

## 2. Quem ataca

| | Quem | O que consegue à partida |
|---|---|---|
| A1 | Quem interceta as mensagens: rede, operador, servidores da app de mensagens | Ler e guardar tudo o que passa |
| A2 | Filtros automáticos e quem lê de passagem | Procurar palavras e formatos conhecidos |
| A3 | Quem tem a app, o código ou o desfazedor e tira o disfarce | Ver o OpenPGP que está por baixo de um disfarce sem código secreto |
| A4 | Quem pega no telemóvel desbloqueado | Usar o ecrã e as apps durante algum tempo |
| A5 | Quem obriga a abrir a app | Exigir o PIN ou o dedo |
| A6 | Análise forense de um telemóvel apreendido | Copiar os ficheiros da app; com uma falha do sistema, correr código como a app |
| A7 | Outra app sem privilégios no mesmo telemóvel | Desenhar por cima, ler a área de transferência quando pode, mandar intents, usar acessibilidade |
| A8 | Um teclado de terceiros | Ver tudo o que se escreve |
| A9 | A cadeia de fornecimento | Trocar uma biblioteca, o Gradle ou o APK que alguém instala |
| A10 | Quem ataca um par concreto com código secreto | Experimentar frases comuns contra as mensagens desse par |
| A11 | Quem está perto com uma antena ou um leitor de NFC (1.11) | Falar com o NFC do telemóvel a poucos centímetros; com um relé, levar a conversa mais longe |
| A12 | Um PC a que autorizaste a depuração USB, por exemplo para instalar por adb (1.15) | Instalar e apagar apps, carregar no ecrã, ler os ficheiros partilhados e o texto que estiver no ecrã |
| A13 | Quem te manda um ficheiro preparado para atacar quem o abre (1.15) | Uma fotografia ou um PDF que explora uma falha do descodificador |

**Fora do modelo** (a app não se defende disto, e diz que não):

- Root, spyware com controlo total, um sistema operativo comprometido.
- Um serviço de acessibilidade que se declare ferramenta de acessibilidade.
- Ataques ao hardware (ler a memória com o telemóvel aberto, falhas do chip de segurança).
- Quem conhece a app e procura os seus disfarces: reconhece-os (medido, ver secção 5).
- Os metadados da app de mensagens (quem, quando, quanto).

## 3. Fronteiras de confiança

1. **Chip de segurança ↔ app.** A chave do cofre vive no Keystore; a app só lhe pede para cifrar e
   decifrar (`app/KeystoreStore.kt`).
2. **App ↔ outras apps.** A caixa de areia do Android, mais as proteções da interface (secção 4.4).
3. **Telemóvel ↔ mundo.** Sem permissão de Internet: só sai o que tu partilhas, copias ou guardas
   num ficheiro (`app/src/main/AndroidManifest.xml`). Desde a 1.10, também o endereço que confirmas
   abrir no navegador: a pesquisa de um email ou de uma impressão digital no keys.openpgp.org, ou a
   página do CERT.PT no Trusted Introducer (`MainActivity.openInBrowser`). A app não recebe nada
   dessa ligação: o que vier entra como qualquer ficheiro escolhido por ti. Desde a 1.11, o NFC:
   só com o ecrã "Partilhar por NFC" aberto sai a tua chave pública, e só com o ecrã "Ler por NFC"
   aberto entra uma chave (secção 4.6).
4. **Entradas de fora ↔ núcleo.** Texto colado ou partilhado, ficheiros, QR, backups e, desde a
   1.11, o que chega por NFC (`core/ChaveNfc.kt`) são lidos como não confiáveis. Os leitores de texto, disfarces, QR e backups são Kotlin puro (sem código
   nativo) e passaram por fuzzing. Um QR lido de uma imagem passa antes pelo descodificador de
   imagens do Android (`BitmapFactory`, código nativo), dentro do processo da app. As fotografias e os PDF
   que se veem dentro da app (1.15) não: vão para um processo isolado (secção 4.7).

## 4. O que se garante, e onde se confirma

### 4.1 Mensagens

| Garantia | Como | Onde se confirma |
|---|---|---|
| Só o destinatário lê (A1) | OpenPGP com PGPainless 1.7.8 sobre BouncyCastle 1.87 (forçado por cima do 1.82, pelos CVEs de 2026); não há criptografia feita à mão no PGP (a cifra própria, Quinas, fica só no disfarce com código secreto) | `core/Pgp.kt`; `PgpTest.encryptDecryptBetweenTwoPeople`; `GnuPgInteropTest` (GnuPG 2.4, nos dois sentidos) |
| Uma mensagem alterada não abre | O texto só é devolvido depois de lida até ao fim e verificada a integridade (MDC/AEAD); a assinatura vai à parte | `Pgp.decrypt`; `PgpTest.failureCases`; `CypherTest.damagedDisguiseIsRejected` |
| Assinaturas que não enganam | Uma subchave alheia não tapa um contacto verificado; chaves revogadas ou expiradas não contam | `ReviewFixesTest.foreignSubkeyCannotShadowAVerifiedContact` e seguintes |
| Uma atualização nunca troca a chave de um contacto (1.10) | `Vault.atualizarContacto` só aceita a mesma impressão digital; junta à que está (uma cópia velha não desfaz nada) e aceita a revogação | `ChavesDeForaTest.aAtualizacaoProlongaMasSoComAMesmaChave`, `umaCopiaVelhaNaoDesfazAAtualizacao`, `aAtualizacaoTrazARevogacao`; `ChavesDeForaAppTest.aAtualizacaoPeloEcraSoAceitaAMesmaChave` |
| A chave do CERT.PT que vem com a app é a que está fixada no código (1.10) | `CertPt.ler` só aceita a impressão digital fixa; entra por verificar; uma chave que diz ser do CERT.PT sem o ser dá um aviso ao importar e fica a vermelho no cartão e ao verificar | `ChavesDeForaTest.aChaveDoCertPtQueVemComAAppEAFixadaNoCodigo`, `umaCopiaTrocadaNaoPassaPorSerDoCertPt`, `umaChaveQueDizSerDoCertPtSemOSerFicaMarcada`; `ChavesDeForaAppTest.aChaveVerdadeiraTemANotaEAFalsaFicaAVermelho` |
| A validade mostrada conta com a subchave de encriptação (1.10) | `ChavesDeFora.validade`, usada no cartão, no aviso ao abrir e em Escrever; a 1.9 mostrava "Válida até…" para uma chave que já não encriptava | `ChavesDeForaTest.aValidadeContaComASubchaveDeEncriptacao`, `umaSubchaveDeEncriptacaoRevogadaNaoPassaPorValida`, `aValidadePelaOrdemCerta`; `ChavesDeForaAppTest.umaChaveQueJaNaoEncriptaNaoApareceComoValida`, `naEscritaODestinatarioDizPorQueNaoServe` |
| Uma chave com um email que já está noutra avisa (1.10) | `ChavesDeFora.ondeEsta`, ao criar uma chave e ao importar; o email lê-se como se vê (`ChavesDeFora.emailsDe`: com ou sem < >, sem maiúsculas, em NFKC; os carateres que o Unicode manda não desenhar e os de controlo contam tirados e como espaço; à esquerda do @ conta também a parte depois de um sinal raro), em tempo linear | `ChavesDeForaTest.avisaSeOEmailJaEstaNumaChaveTuaOuNumContacto`, `oEmailRepetidoTambemSeVeSemSinais`, `umaChaveFalsaNaoEscapaAoAvisoPorEscreverOEmailDeOutraManeira`, `umaChaveFalsaNaoEscapaComInvisiveisNemSinaisColados`, `umUserIdEnormeLeSeDepressa`, `umUserIdComMarcasAlternadasLeSeDepressa`; `ChavesDeForaAppTest.criarComUmEmailQueJaEstaNumaChaveAvisaPrimeiro`, `importarUmaChaveComOEmailDeOutroContactoAvisa` |
| Uma mensagem recebida não prende a leitura (1.10; o defeito vinha da 1.2) | A normalização do Unicode do texto recebido não fica quadrática com marcas combinantes alternadas (`Normalizacao.segura`, o "Stream-Safe Text Format" do UAX #15), no poema, na prosa e na leitura dos emails | `NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp`, `aNormalizacaoSoTemDeContarMarcasEModificadores`, `aCorrecaoNaoMudaOQueSeLe`; `ChavesDeForaTest.umUserIdComMarcasAlternadasLeSeDepressa` |
| Os disfarces não dizem quem fala com quem (A3) | Destinatários escondidos: os ids das chaves vão a zeros; a assinatura vai cifrada | `HiddenRecipientsTest`; `GnuPgInteropTest.hiddenRecipientsBothWays` |
| Os disfarces passam por texto (A2) | Formatos de prosa sem "BEGIN PGP", sem base64, sem números nem palavras de duplo sentido (nos formatos novos; nos antigos ficaram algumas, ver secção 5) | `core/Prose.kt`, `core/Books.kt`; `ProseTest`; `ConversaTest.noDoubleMeaningWords`; `CancioneiroTest.itLooksLikeAPoem` (o léxico inteiro do poema da 1.8) |
| O poema da 1.8 lê-se sempre de volta, e só as palavras das listas contam | Dados só nas palavras de conteúdo (substantivos, adjetivos, verbos, rimas), com um código de Huffman por lista; as palavras de ligação, a pontuação, as maiúsculas e a disposição não contam | `core/Cancioneiro.kt`; `CancioneiroTest.everythingWrittenReadsBack`, `layoutCaseAccentsAndPunctuationDontMatter`, `aKnownPoemReadsToKnownBytes`, `noDecorationWordIsADataWordAndEveryFormHasOneOwner`, `hostileTextsNeverBreakTheReader` |
| O tamanho da mensagem vai em degraus (poema da 1.8 e conversa privada) | Selo v5: o comprimento vai cifrado lá dentro e o corpo tem um de oito tamanhos por oitava (no máximo +12,5%), com enchimento aleatório; texto acrescentado no fim não conta | `Disguise.bucket`, `sealSized`/`openSized`; `CancioneiroTest.bucketSizes`, `seal5RefusesEveryChangeButIgnoresTrailingBytes` |
| Um formato publicado nunca muda | Cada formato fixado por SHA-256 nos testes; melhorias vão para formatos novos | `ProseTest` (lista de digests); `CancioneiroTest.theTablesAreThePrototypesAndNeverChange`, `seal5KnownAnswersNeverChange`; `ConversaPrivadaTest.theFormatIsTheDocumentedOneAndNeverChanges` |
| Por baixo do disfarce só há OpenPGP | O desfazedor, com o mesmo código, mostra o que está por baixo | `core/Desfazer.kt`; `DesfazerTest` |
| Com código secreto, nem quem tem a app vê PGP (A3) | Camada ChaCha20 por cima do AES do OpenPGP, com chave derivada da frase por scrypt (N=2^15) | `core/Disguise.kt`; `CypherTest.secretCodeLayerNeedsTheSameCodeOnBothSides` |
| A cifra própria (Quinas) não pode piorar nada | 1.ª camada, por dentro do ChaCha20 e do HMAC, com chave independente; o HMAC recusa falsificações antes de ela lhes tocar; sem ela não aparece PGP | `core/Quinas.kt`; `QuinasTest.quinasIsTheFirstLayerAndTheOthersStay`, `outerTagRightButQuinasTamperedIsRefused`; vetores fixos tirados do protótipo em Python |
| Uma tabela de frases não serve contra todos (A10) | Desde a 1.4.6, o sal são as impressões digitais das duas chaves; cada par tem o seu | `Disguise.deriveSecret`; `PairCodeTest` |
| A frase do código não se adivinha, se for sorteada (A10) | 1.7: 7 palavras de 1024 com `SecureRandom` (70 bits); a frase escrita à mão tem um aviso quando parece fraca e, desde a 1.8, também quando repete palavras da lista | `core/CodeWords.kt`; `CodeWordsTest.everyWordIsEquallyLikely`, `theDrawIsTheRandomNumberAndNothingElse`, `weakPhrasesAreFlagged`; `RevisaoCegaTest.repeatedListWordsAreFlaggedAsWeak` |
| O QR da frase só dá a frase | Disfarçado, com marca própria; ao ler, só aceita 4 a 16 palavras em minúsculas; o leitor de chaves recusa-o | `Qr.ofCode`, `Qr.readCode`; `CodeWordsTest.theQrCarriesThePhrase`, `otherQrsAreNotACode` |
| Com código combinado, o disfarce vem fechado com ele | 1.7: a opção vem ligada para o único destinatário com código; desligada, fica desligada para esse contacto | `app/EncryptScreen.updateCode`; `PrivacyFlowTest.secretCodeComesOnAndStaysOffOnceTurnedOff` |
| Com código secreto, qualquer alteração a um disfarce é recusada; sem código, a etiqueta de fora tem chave pública e só apanha erros de cópia (quem altera esbarra na integridade do OpenPGP) | Etiqueta HMAC de 4 bytes por fora e, com código, a da Quinas (8 bytes); a Moldura (1.6) repõe o PGP byte a byte e confirma-o ao embrulhar; o limite sem código está em `RevisaoCegaTest.noCodeDisguiseCanBeResealedLimit` | `core/Disguise.kt`, `core/Moldura.kt`; `Ataques16Test.everyBitFlipIsRefused`, `truncatedOrExtendedIsRefused`, `randomForgeriesNeverOpen`, `editingTheConversationNeverOpensSomethingElse`; `MolduraTest` |
| A mesma mensagem nunca sai igual (A2, A3) | Nonce aleatório de 12 bytes; a Moldura tira os bytes fixos do PGP antes de cifrar | `Ataques16Test.sameMessageNeverLooksTheSame` (8000 disfarces: nonces únicos, nenhum byte com padrão) |
| A conversa não deixa uma marca no fim (A2) | O tipo da última frase é sorteado por igual entre pergunta, convite, pedido e notícia | `Prose.write`; `Ataques16Test.endingsAreSpreadOverTheFourActs` |
| O "Responder" de uma mensagem sem assinatura vai só para quem tem o código | Vai para o contacto cujo código abriu a mensagem; a chave da app (pública) nunca dá "Responder" | `DecryptResult.secretCodeFpr` em `core/Vault.kt`, `app/DecryptScreen.kt`; `Ataques16Test.replyTargetComesOnlyFromTheCodeThatOpenedIt` |
| Muitas cópias da chave de sessão não prendem a app | A chave privada abre uma vez por subchave (antes, uma vez por cópia experimentada); acima de 64 cópias que obriguem a experimentar uma chave tua, recusa com uma explicação | `Pgp.consume`, `Pgp.MAX_KEY_COPIES`; `Ataques16Test.fakeKeyCopiesCostLittle` |
| Pontos de ordem baixa do X25519 não passam | A BouncyCastle recusa o acordo de chaves, e a app diz "danificada"; na conversa privada há ainda uma verificação própria (redundante: a mutação que a tira sobrevive, porque a BouncyCastle já recusa) | `Ataques16Test.lowOrderX25519PointsAreRefusedCleanly`; `ConversaPrivadaTest.lowOrderKeysAreRefused`, `aStolenStateCannotForceKnownKeysWithALowOrderKey` |
| Conversa privada: copiar um telemóvel mais tarde não abre as mensagens que já passaram (sigilo para trás) | Double Ratchet (o do Signal) com X25519, HKDF-SHA256, HMAC-SHA256 e ChaCha20-Poly1305 da BouncyCastle, e a Quinas por dentro; cada mensagem tem a sua chave, apagada ao abrir. Exceção: as mensagens antes da primeira resposta (ver secção 5) | `core/ConversaPrivada.kt`; `ConversaPrivadaTest.copyingThePhoneLaterDoesNotOpenOldMessages` |
| Conversa privada: um estado roubado deixa de servir depois de uma volta (cura) | Cada resposta traz uma chave X25519 nova, que muda a raiz | `ConversaPrivadaTest.aStolenStateStopsWorkingAfterARoundTrip` |
| Conversa privada: os três ataques ao Double Ratchet publicados em 2026 (Cheval, Jacomme e Richards, IEEE S&P 2026) não passam | Sem corrente de receção, recusa (não tira chaves de um valor vazio); o cabeçalho é autenticado tal como vem escrito (uma chave X25519 com o bit 255 trocado não reabre um começo); um começo só fica se a mensagem abrir com ele, e o estado nunca guarda as chaves iniciais | `ConversaPrivadaTest.theEmptyChainAttackIsRefused`, `aReplayWithTheKeyWrittenDifferentlyIsRefused`, `aHalfBuiltConversationIsNeverKept`; `pesquisa/ESTADO_DA_ARTE.md` |
| Conversa privada: cada mensagem abre uma só vez; repetida, alterada ou de uma conversa que já acabou, é recusada e não muda nada | O estado novo só se guarda depois de a mensagem abrir; as chaves de começo já vistas não voltam a abrir; o cabeçalho vai autenticado | `ConversaPrivadaTest.eachMessageOpensOnlyOnce`, `tamperedMessagesAreRefusedAndChangeNothing`, `throughTheVault` |
| Conversa privada: mensagens perdidas ou fora de ordem abrem, sem deixar prender a app | Guardam-se até 50 chaves saltadas por corrente e 200 no total; mais do que isso é recusado | `ConversaPrivadaTest.outOfOrderAndLostMessagesStillOpen`, `tooManySkippedMessagesAreRefused`, `hostileMessagesNeverBreakIt` |
| Conversa privada: começarem os dois ao mesmo tempo acaba numa conversa só, e um recomeço do contacto é aceite | Desempate pela chave de começo menor, igual dos dois lados; se um começo é da versão 1 e o outro da 2, fica o da versão 1, dos dois lados (1.9) | `ConversaPrivadaTest.bothStartingAtTheSameTimeEndsInOneConversation`, `aRestartedConversationIsAdoptedAndTheOldOneEnds`; `ConversaV2Test.v2_aV1AndAV2StartAtTheSameTimeEndInTheV1One` |
| Conversa privada: só quem tem o código do par abre, ou vê que é uma conversa | Chaves e selo derivados do código do par (com as duas impressões digitais), com nomes próprios, separados dos do poema | `ConversaPrivadaTest.theWrongCodeOpensNothing`, `theChatSeal`; `Disguise.chatKeysOf` |
| Conversa privada: o estado nunca vai no backup, e acaba quando o código muda | Fora dos tipos do backup; apagado em `setCode`, `clearCode` e `deleteContact`; cada envio guarda o estado antes de a mensagem sair (uma chave nunca serve duas vezes) | `Vault.chatSend`, `chatReceive`; `ConversaPrivadaTest.throughTheVault` |
| Conversa privada v2 (1.9): quem só sabe o código já não lê o começo nem escreve um começo em nome do contacto | O padrão Noise KKpsk0 com as subchaves Curve25519 das chaves PGP: o começo junta es (chave nova com a chave do contacto) e ss (as duas chaves PGP), com o código como psk | `ConversaPrivada.startV2`, `kdfComeco`, `psk`; `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotReadTheStart`, `v2_whoKnowsOnlyTheCodeCannotPoseAsAna`, `v2_ruisKeyWithoutTheCodeReadsNothing` |
| Conversa privada v2: o começo não abre mais tarde com o código e a chave PGP de quem o escreveu | es precisa da chave nova de quem começou (apagada) ou da chave de quem recebe | `ConversaV2Test.v2_anasKeyAndTheCodeLaterDoNotOpenHerStart` |
| Conversa privada v2: a primeira resposta só abre com a chave PGP de quem começou, e mais tarde nem com as duas chaves PGP e o código | A primeira resposta junta ee (as duas chaves novas) e se (a chave PGP de quem começou com a chave nova de quem responde) | `ConversaPrivada.kdfResposta`; `ConversaV2Test.v2_aCopyOfAnasStateWithoutHerKeyCannotReadTheFirstReply`, `v2_bothPgpKeysLaterDoNotOpenTheFirstReply` |
| Conversa privada v2: sem descida de versão. Depois da primeira mensagem da versão 2 de um contacto, um começo da versão 1 "dele" é recusado | A fixação (`chatfixa-`), guardada antes do estado; com ela, a versão 1 nem é aceite | `ConversaV2Test.v2_afterV2AV1StartIsRefused`, `throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message`, `throughTheVault_aFailedPinWriteDoesNotLoseTheMessage` |
| Conversa privada v2: todos os caminhos de começar uma conversa usam a versão 2 quando as duas chaves o permitem (barreira) | `Vault.chatSend`: sem estado, estado estragado, conversa terminada, código novo, ou conversa da versão 1 que eu comecei | `ConversaV2Test.barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt` |
| Conversa privada v2: uma chave revogada ou expirada não serve; com a fixação e sem versão 2 possível, a app diz porquê em vez de descer à versão 1 | `Pgp.x25519Publics` (só subchaves de encriptação válidas, de uma chave que ainda encripta) e `Pgp.x25519Privates` (a privada tem de dar a pública) | `ConversaV2Test.x25519KeysComeFromThePgpEncryptionSubkey`, `aPgpKeyWithTheWrongPrivatePartIsNotUsed`, `throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` |
| Conversa privada: as chaves de mensagens saltadas apagam-se ao fim de 7 dias (1.9) | Cada uma guarda a data; a limpeza corre ao abrir, ao ler e ao guardar o estado, e ao abrir a app; uma data no futuro passa a agora | `ConversaPrivada.purge`, `PRAZO_SALTADAS`, `Vault.purgeChats`; `ConversaV2Test.skippedKeysExpireAfterSevenDays`, `aClockThatWentBackDoesNotKeepKeysForever`, `throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays`, `throughTheVault_anOldStateIsRewrittenAtTheFirstRead`; `ConversaPrivadaAppTest.oldSkippedKeysLeaveTheVaultWhenTheAppOpens` |
| Os nomes que o cofre usa são os que o armazenamento da app aceita (barreira) | `Store.NAME`, aplicado pelo `KeystoreStore` e pelo `MemoryStore` dos testes do núcleo | `ConversaV2Test.barrier_theTestStoreRefusesNamesTheAppRefuses`; `SecureStoreTest.theNameRuleIsTheSameAsTheCoreTestStore` |
| Conversa privada, na app: vem desligada, fica lembrada por contacto, sem assinatura nem modo compacto; na versão 2 pede a palavra-passe da chave só no começo (a quem recebe, no começo e na primeira resposta); o "Responder" segue na conversa | `app/EncryptScreen.kt`, `app/DecryptScreen.kt`, `MainActivity.workChat` | `ConversaPrivadaAppTest` |
| Conversa privada: passado o prazo que quem escreveu marcou, a app já não mostra a mensagem, e a chave dela apaga-se quando a mensagem passa pela app (1.15) | O minuto do fim vai cifrado antes do texto; um bit no byte da versão, autenticado, dá chaves próprias a estas mensagens. O cofre não entrega o texto fora do prazo, e o ecrã tira-o se o prazo acabar com ele aberto. As mensagens sem prazo ficam iguais, byte a byte | `ConversaPrivada.PRAZO`, `Vault.chatReceive`, `MainActivity.vigiar`; `PrazoTest`, `PrazoAppTest.aChatMessageWithADeadline` |
| Conversa privada: quem está no meio não tira, não muda nem acrescenta um prazo | O bit vai autenticado e muda as chaves da mensagem | `PrazoTest.nobodyInTheMiddleAddsOrRemovesTheDeadline` |
| Um backup que não se sabe abrir é recusado | Só devolve o que foi de facto decifrado com a palavra-passe | `Pgp.openPasswordBackup`; `AuditoriaCorrecoesTest.passwordBackupOpensOrRefusesNeverReturnsTheInputAsIs` |

### 4.2 O cofre e os ficheiros (A6)

| Garantia | Como | Onde se confirma |
|---|---|---|
| Os ficheiros copiados não dizem nada | AES-256-GCM com chave do Keystore; nomes aleatórios; o nome de cada entrada vai lá dentro, cifrado; o nome do ficheiro entra como AAD | `app/KeystoreStore.kt`; `AttackTest.stolenFilesShowNothing`; `SecureStoreTest` |
| Trocar ficheiros não engana a app | O AAD prende cada conteúdo ao seu ficheiro | `SecureStoreTest.swappedFilesAreRefused` |
| Nada vai para cópias de segurança | `allowBackup=false`, `dataExtractionRules` a excluir tudo, dados em `noBackupFilesDir` | `AttackTest.backupsTakeNothing` |
| Uma escrita interrompida não estraga o cofre | Escrita atómica (temporário, fsync, rename); o índice refaz-se a partir dos ficheiros | `SecureStoreTest.orphanFromAnInterruptedWriteIsPutAside`, `lostOrBrokenIndexIsRebuiltFromTheFiles` |
| Com o telemóvel bloqueado, o cofre não abre (Android 15+) | A chave tem `setUnlockedDeviceRequired`; os cofres antigos mudam de chave na abertura, sem perder nada | `KeystoreStore.upgradeKey`; `UnlockedKeyTest` |
| Bloqueado não é estragado | Uma leitura que falha por bloqueio nunca vira "ilegível", "lista vazia" ou backup incompleto | `StoreLockedException` em `core/Vault.kt`; `LockedStoreTest`; `UnlockedKeyTest.aLockedPhoneIsNeverABrokenVault` |
| Backup completo cifrado | scrypt (N=2^15) e AES-256-GCM, com a palavra-passe do backup | `core/Backup.kt`; `PhasesTest.fullBackupMovesEverythingToANewPhone`; `ImportBackupTest` |
| Um backup que não abre descobre-se antes de fazer falta | 1.7: ao gravar, a app relê o ficheiro e abre-o com a palavra-passe (se não abrir, ou não trouxer as chaves, apaga-o); "Testar um backup…" faz o mesmo a qualquer ficheiro, sem importar nada | `Vault.inspectBackup`; `InspectBackupTest`; `AppFlowTest.savingABackupRehearsesTheRestore`, `testingABackupImportsNothing` |

### 4.3 Quem pega no telemóvel (A4, A5)

| Garantia | Como | Onde se confirma |
|---|---|---|
| Adivinhar o PIN é lento | A partir do 5.º erro, espera que duplica (30 s até 1 h), contada pelo tempo desde que o telemóvel ligou | `AttackTest.guessingThePinIsSlowedDown`, `changingTheClockOrRebootingDoesNotSkipTheWait` |
| Não conseguir ler o PIN não deixa entrar | O arranque falha fechado (até à 1.4.5 contava como "sem PIN") | `UnlockedKeyTest.openingWhileThePhoneIsLockedDoesNotSkipTheAppPin`, `aKeystoreErrorWhileReadingThePinDoesNotOpenTheVault` |
| Ecrã esquecido | Bloqueia ao fim de 1 min fora; o texto em claro sai do ecrã ao fim de 5 min | `AttackTest.forgottenScreenLocksAndForgets` |
| Ecrã esquecido com a app à frente (1.15) | Uma mensagem, uma nota ou um ficheiro abertos saem do ecrã ao fim de 5 min sem toques (ou 30 s, ou 1 min, em Definições). O que se está a escrever fica | `MainActivity.vigiar`; `PrazoAppTest.whatIsOpenLeavesTheScreenButADraftStays` |
| Partilhar para a app bloqueada não passa | Só aparece o ecrã do PIN | `AttackTest.sharingDoesNotGetPastTheLock` |
| PIN de pânico | Destrói as chaves do Keystore e os ficheiros, e abre a app vazia, com o mesmo tempo de resposta. Desde a 1.10, o CERT.PT só entra num cofre com uma chave tua, por isso o cofre vazio continua vazio | `KeystoreStore.wipe`; `PrivacyFlowTest.panicPinLeavesNothingBehind`; `PhasesTest.appPinAndPanicPin`; `ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta` |

### 4.4 Outras apps no mesmo telemóvel (A7, A8)

| Garantia | Como | Onde se confirma |
|---|---|---|
| Sem capturas nem gravação de ecrã | `FLAG_SECURE` em todas as janelas e diálogos | `AttackTest.noScreenshotsAnywhere` |
| Acessibilidade de spyware não lê o ecrã (Android 14+) | `setAccessibilityDataSensitive` | `PrivacyFlowTest.screenIsHiddenFromAccessibilitySpyware` |
| Toques através de janelas por cima são recusados | `guard()` nos botões críticos e, desde a 1.6, no botão principal e nas listas de todos os diálogos de escolha (`showSecure`), também no Android 8 a 11; `setHideOverlayWindows` (Android 12+) | `app/Ui.kt`; `AttackTest.tapsThroughAnOverlayAreRefused`, `choiceDialogsIgnoreTapsThroughOverlays` |
| O teclado não aprende | `IME_FLAG_NO_PERSONALIZED_LEARNING` e fora do preenchimento automático | `AttackTest.theKeyboardLearnsNothing` |
| A área de transferência esquece | Copiado como sensível e limpo depois | `app/ClipboardClearReceiver.kt`; `AttackTest.copiedSecretsLeaveTheClipboard` |
| Só a porta da frente está aberta | Uma só atividade exportada, que só aceita texto; tarefa própria. Desde a 1.11 também o serviço do NFC, a que só o sistema se pode ligar (`BIND_NFC_SERVICE`) e que está desligado fora do ecrã de partilha (secção 4.6) | `AttackTest.onlyTheFrontDoorIsOpen` (desde a 1.11 vê também os componentes desligados), `sharedFilePointingAtTheVaultIsIgnored`; `NfcAppTest.oServicoEstaDeclaradoComoDeve` |

### 4.5 Código e distribuição (A9)

| Garantia | Como | Onde se confirma |
|---|---|---|
| Sem rede e sem registos | Sem permissão de Internet (o Android recusa qualquer ligação); nada de `android.util.Log`. Os três endereços da 1.10 abrem-se no navegador, só depois de um aviso que diz o que o site fica a saber | `AttackTest.noLogsAndNoNetworkInTheCode`; `tools/auditar-apk.sh`; `ChavesDeForaAppTest.aPesquisaSoAbreONavegadorDepoisDeConfirmar`, `procurarAChaveSoDepoisDeConfirmar` |
| Aleatoriedade boa | `SecureRandom` em tudo | `NoWeakRandomTest` |
| Entradas maliciosas não rebentam a app | Cerca de 23 000 entradas estragadas ou aleatórias em todos os leitores de fora; texto colado ou partilhado limitado a 1 048 576 caracteres; procura de chaves linear (o regex antigo demorava 29 s com 578 KB); ler o fim de uma conversa com um milhão de caracteres hostis demora menos de 0,2 s; desde a 1.10, também um texto com marcas combinantes alternadas (até à 1.9 prendia a leitura do poema e da prosa, ver acima) | `FuzzTest`; `MAX_INPUT_TEXT` em `app/MainActivity.kt`, `AttackTest.hugeSharedOrPastedTextIsRefused`; `AuditoriaCorrecoesTest.extractPublicKeysIsLinearWithManyBeginsAndNoEnd`; `Ataques16Test.lastActNeverHangsOrCrashes`; `NormalizacaoTest.lerUmTextoComMarcasAlternadasNaoPrendeAApp` |
| Bibliotecas conferidas | SHA-256 de cada dependência e do Gradle wrapper | `gradle/verification-metadata.xml`, `gradle/wrapper/gradle-wrapper.properties` |
| O APK é o que o código diz | Compilação reprodutível (byte a byte) e auditoria do APK final: não depurável, permissões mínimas, assinatura v2/v3 com o certificado esperado, sem código nativo nem bibliotecas de rede | `README.md` (Compilação reprodutível); `tools/auditar-apk.sh` |

### 4.6 NFC (A11, 1.11)

| Garantia | Como | Onde se confirma |
|---|---|---|
| Sem o ecrã de partilha aberto, nada sai por NFC | O serviço vem desligado no manifesto e o diálogo liga-o; fechar, voltar atrás e sair da app desligam-no; ao abrir, a app desliga um que tenha ficado ligado de uma queda. Mesmo ligado, sem partilha responde `6A 82` a tudo, a mesma resposta que o Android dá a um AID que ninguém registou (`HostEmulationManager`, Android 14) | `NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto`, `voltarAtrasOuSairDaAppFechaAPartilha`, `seAAppParouAMeioDeUmaPartilhaOServicoDesligaAoAbrir`; `ChaveNfcTest.semPartilhaAbertaOCartaoNaoDaNada` |
| Só passa a parte pública da chave | `ChaveNfc.Partilha.de` só aceita um `PGPPublicKeyRing`: com uma chave privada, nem compila | `ChaveNfcTest.oCartaoSoServeAParteDaChaveQueEPublica`; `NfcAppTest.aChavePublicaSoPassaComOEcraDePartilhaAberto` |
| Só o sistema fala com o serviço, com o telemóvel desbloqueado e o ecrã ligado | `BIND_NFC_SERVICE`; `requireDeviceUnlock` e `requireDeviceScreenOn`; um só AID, privado (`F0CA9FC9956691`), da categoria "other" | `NfcAppTest.oServicoEstaDeclaradoComoDeve`; no APK, `tools/auditar_nfc.py` (com `--provas`) |
| O cartão não rebenta nem dá dados a pedidos mal feitos | Não guarda estado; a pedidos estragados responde só com códigos de erro | `ChaveNfcTest.oCartaoRecusaPedidosMalFeitos`, `oCartaoSoDaDadosAPedidosBemFeitos` (30 000 pedidos, com um oráculo da resposta certa) |
| Um cartão hostil não prende nem engana o leitor | No máximo o tamanho do QR (44 000 bytes); o número de pedidos sabe-se antes de começar; partes do tamanho certo; SHA-256 no fim; desiste ao fim de 20 s; cada falha explica-se | `ChaveNfcTest.oLeitorDesconfiaDoCartao`, `umCartaoHostilNaoPrendeOLeitor`, `umCartaoLentoNaoPrendeOLeitor` |
| O que chega por NFC passa pelas defesas do QR | O mesmo `importPublic` (avisos da chave que diz ser do CERT.PT e do email repetido) e fica por verificar; o modo de leitor só com o ecrã de leitura aberto; uma leitura que acaba depois de cancelar não entra | `NfcAppTest.aChaveLidaEntraPeloCaminhoDeSempreComOsAvisos`, `umaChaveLidaPorNfcSoServeParaEncriptarDepoisDeVerificada`, `umaChaveQueChegaDepoisDeCancelarNaoEntra`, `oModoDeLeitorSoFicaLigadoComOEcraDeLeituraAberto` |

### 4.7 Ficheiros vistos dentro da app (A13, 1.15)

| Garantia | Como | Onde se confirma |
|---|---|---|
| Ver um ficheiro não escreve nada em claro | Desencripta-se para a memória (`Memoria`), que se põe a zeros ao sair do ecrã, ao fim do tempo sem toques ou se a desencriptação falhar | `app/Visor.kt`, `DecryptScreen.viewFile`; `PrazoAppTest.aTextFileIsShownInsideTheAppAndWipedOnLeaving` |
| Uma fotografia ou um PDF preparados não chegam às chaves | Descodificam-se num processo isolado do Android (`isolatedProcess`): outro utilizador do sistema, sem permissões, sem os ficheiros da app e sem o Keystore. Morre a seguir a cada imagem ou página, e ao fim de 20 s mesmo que fique preso | `app/src/main/AndroidManifest.xml`, `ServicoVisor`; `PrazoAppTest.theDecoderRunsInAnIsolatedProcessAndItsAnswerIsChecked`; `ProvasNoTelemovel` (num Android 14); `tools/auditar_nfc.py` no APK |
| O processo isolado, mesmo tomado, só consegue mostrar outra imagem | Só devolve números e píxeis, com os limites confirmados do lado da app | `VisorIsolado.ler`; o mesmo teste |
| O ficheiro não se faz passar por outra coisa | O tipo vê-se pelos bytes, não pelo nome; um texto que imite a linha da assinatura da app dá um aviso | `Memoria.tipo`; `PrazoAppTest.theBytesDecideWhatAFileIsAndTooBigIsRefused`, `aTextFileIsShownInsideTheAppAndWipedOnLeaving` |

## 5. Limites conhecidos

O que a app não garante, e onde isso está.

- **Telemóvel comprometido** (root, spyware, acessibilidade que se declara ferramenta): vê o que tu
  vês e o que escreves. Fora do modelo.
- **O resto do cofre não precisa da palavra-passe OpenPGP.** Contactos, lista de verificados,
  códigos, PIN e preferências dependem só da chave do Keystore. Quem conseguir correr código como a
  app com o telemóvel desbloqueado lê-os. As chaves privadas e as notas não (`core/Vault.kt`).
- **Antes do Android 15**, a chave do cofre funciona sempre que o telemóvel já foi desbloqueado
  desde que ligou. Prendê-la ao desbloqueio só é seguro a partir do 15: do 12 ao 14, tirar o
  bloqueio de ecrã apagava-a (`VaultKeys.unlockedOnlySupported` em `app/KeystoreStore.kt`).
- **Desbloqueio "fraco"** (rosto que não seja de classe 3, Smart Lock): enquanto vale, o Android
  guarda a chave do cofre em memória com o telemóvel bloqueado, e a proteção do Android 15 perde-se
  nesse tempo (Keystore do Android, `keystore2/src/super_key.rs`, `lock_unlocked_device_required_keys`).
- **O disfarce é camuflagem, não esteganografia indetetável.** Texto feito de listas e moldes, sem
  sentido global: engana filtros de palavras e leituras rápidas, não uma análise dirigida.
  - **Quem conhece a app** tem as listas (estão lá dentro): com elas, um disfarce lê-se até ao fim e
    um texto escrito por uma pessoa não. Medido: 40 de 40 disfarces reconhecidos, 0 de 12 textos
    normais (`Ataques16Test.knownLimitAppAwareObserverRecognisesDisguisedTexts`). No poema da 1.8
    todas as palavras são das listas: o detetor reconhece 100% dos trechos, com falsos alarmes só em
    versos soltos de poesia verdadeira (13% com 1 verso, 0% a partir de 8). Com código secreto não o
    abre, mas sabe que é do Reczi cypher.
  - **Sem a app**, a estatística (`pesquisa/detetor/RELATORIO.md`, com o alarme afinado para 1% de
    falsos alarmes em poesia portuguesa verdadeira): o poema da 1.7 era apanhado em 63% dos trechos
    de 8 versos e em 99% dos de 16. O poema da 1.8 passa os detetores de forma (rima, métrica,
    pontuação, moldes, palavras pequenas: 0% com 16 versos, mesmo todos juntos), mas um modelo de
    pares de palavras treinado com 131 548 versos apanha 42% dos trechos de 16 versos e 96% dos
    poemas inteiros, porque as palavras de conteúdo são sorteadas e juntam-se sem sentido.
  - **Com exemplos do poema para treinar**, um classificador apanha-o com 16 versos.
  - Uma mensagem curta ("Chego às 8.") dá 115 versos no poema e 33 na conversa privada.
- **Sem código secreto, a camada do disfarce não acrescenta segredo.** A chave é fixa e está no
  código (`Disguise.fixed`).
- **O tamanho e a forma da mensagem veem-se.** O comprimento do disfarce deixa adivinhar o tamanho
  do texto. Desde a 1.8, no poema e na conversa privada, o tamanho vai em degraus de até 12,5%:
  vê-se a ordem de grandeza, não o tamanho exato; o formato código continua a mostrar o tamanho.
  Sem código secreto, também se vê quantas cópias leva (uma por destinatário, mais a tua) e o tipo de
  chave, mas não de quem são (`HiddenRecipientsTest`).
- **Sem sigilo futuro no PGP.** É OpenPGP: quem obtiver a chave privada e a palavra-passe lê as
  mensagens antigas que tiver guardado. A conversa privada (1.8) tem-no, com os limites seguintes.
- **Conversa privada da versão 1 (1.8, ou com uma chave RSA): o código é tudo.** Não há PGP nem
  assinaturas: a conversa abre-se e escreve-se com o código secreto do par. A versão 2 (1.9) fecha
  os dois primeiros pontos abaixo; os seus limites estão no ponto seguinte. A versão 1 continua a
  abrir para sempre, e escreve-se quando uma das chaves é RSA ou expirou, ou quando foi o contacto
  (ainda na 1.8) que a começou. Os dois ataques ficam provados na 1.8 em `pesquisa/conversa_v2/` e
  continuam como limites escritos da versão 1 (`ConversaV2Test.v1_whoKnowsOnlyTheCodeReadsTheStart`,
  `v1_whoKnowsOnlyTheCodePosesAsAna`).
  - Quem souber o código lê as mensagens de uma conversa até à primeira resposta, porque a chave
    inicial de cada um sai do código. Depois da primeira resposta, já não
    (`ConversaPrivadaTest.copyingThePhoneLaterDoesNotOpenOldMessages`, a última verificação). Para
    o sigilo valer desde o início, a primeira mensagem de uma conversa pode ser banal.
  - Quem souber o código e estiver no meio desde o início pode fazer-se passar por qualquer dos dois.
    Também pode começar uma conversa nova em nome do contacto: a app aceita-a, como quando o contacto
    muda de telemóvel, e avisa que começou uma conversa nova. Por isso o código combina-se em pessoa
    ou por QR.
  - Cada mensagem abre uma vez. Depois de aberta, só fica o que estiver no ecrã ou numa nota. Uma
    mensagem que chegue depois de restaurar um backup, de mudar de telemóvel ou de mudar o código já
    não abre.
  - O sigilo para trás depende de o telemóvel apagar de facto o estado antigo. O cofre reescreve o
    ficheiro, mas numa memória flash os blocos antigos podem ficar até serem reutilizados: quem
    copiar a memória e conseguir também a chave do Keystore pode, em teoria, recuperar um estado
    antigo.
  - Quem tem a app vê que é um poema (ou um código) do Reczi cypher. Pelo tamanho, uma mensagem curta
    da conversa distingue-se de uma mensagem PGP, porque é mais pequena do que qualquer PGP. Sem o
    código não se vê mais nada: nem o cabeçalho, nem de quem é.
- **Conversa privada da versão 2 (1.9): o código e as chaves PGP.** Os limites (os três primeiros
  têm o seu teste `v2_limite_` em `ConversaV2Test`, que passa porque o limite existe):
  - Quem tiver o código E a chave PGP de um dos dois (com a palavra-passe) faz-se passar pelo outro
    junto desse um (KCI), como no Noise KK (`v2_limite_kciWithRuisKeyPosesAsAnaToRui`). Fica pelo
    começo: não lê a resposta nem consegue escrever a mensagem seguinte (modelo formal,
    `pesquisa/proverif/v2-2-codigo-e-chave-do-rui.pv`).
  - O começo não tem sigilo para trás contra quem, mais tarde, juntar o código à chave PGP de quem o
    recebeu: es e ss saem dessa chave (`v2_limite_theStartOpensLaterWithTheCodeAndRuisKey`). A partir
    da primeira resposta já não abre (ee). Na versão 1 bastava o código.
  - Um começo gravado e repetido depois de se apagar a conversa abre outra vez, como na versão 1: a
    lista de começos vistos vai com o estado. Apaga-se ao terminar a conversa, ao combinar outra vez o
    mesmo código, e não vai no backup (outro telemóvel). Com outro código já não abre: o selo e a psk
    mudam com ele (`v2_limite_aRecordedStartOpensAgainAfterTheConversationIsDeleted`).
  - **Antes da fixação, quem sabe o código pode baixar a conversa à versão 1.** A fixação só chega com
    a primeira mensagem da versão 2 do contacto. Até lá, um começo falso da versão 1 "do contacto" é
    aceite (é o que a 1.8 dele enviaria), e a conversa segue nele: quem o forjou lê as respostas,
    como na 1.8. A app mostra-o: a mensagem aparece "só com o código, como na 1.8", e o aviso ao
    escrever diz que a conversa é só com o código. Para uma conversa nova, o começo é o momento
    frágil; a ideia de fixar à mão está no IDEIAS (ponto 6, "o que falta")
    (`throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message`, primeira verificação).
  - Quem ainda tem a 1.8 não abre a versão 2: os dois telemóveis precisam da 1.9.
  - A fixação não vai no backup: depois de restaurar, até o contacto voltar a escrever na versão 2,
    um começo da versão 1 vindo dele volta a ser aceite (e só o escreve quem sabe o código).
  - As chaves saltadas apagam-se ao fim de 7 dias, mas quem atrasar o relógio do telemóvel estica o
    prazo (uma data no futuro passa logo a "agora", por isso adiantar o relógio não serve).
  - A palavra-passe da chave fica na memória só durante o cálculo, e o array é apagado no fim; o
    Java não garante que não fique cópia noutro sítio da memória.
- **O prazo de uma mensagem depende do telemóvel de quem a recebe (1.15).**
  - Conta pelo relógio dele: quem o tiver desbloqueado e atrasar a hora ainda abre uma mensagem que nunca
    foi aberta (`PrazoTest.limit_aClockSetBackStillOpensAMessageThatWasNeverOpened`).
  - A chave só se apaga quando a mensagem passa pela app. Se ninguém a abrir, o segredo de onde a chave sai
    fica no telemóvel até a conversa avançar.
  - Uma app mudada de propósito ignora o prazo. É um pedido à app do outro, não uma garantia contra ele.
  - Não apaga o que já foi lido, copiado para uma nota ou fotografado.
- **Ver um ficheiro na app não impede uma fotografia ao ecrã** com outro telemóvel. Um telemóvel
  comprometido também o vê. O conteúdo passa pela memória da app, que o Java não garante apagar toda.
  Só se veem ficheiros até 32 MB; o PDF precisa do Android 11.
- **Um PC com a depuração USB autorizada (A12, 1.15).** Medido num Android 14 com o APK de release: não
  captura o ecrã (sai preto), não abre a pasta da app nem corre como ela (`run-as` recusado). **Mas lê o
  texto que estiver no ecrã** (`uiautomator dump`): o `setAccessibilityDataSensitive` não o trava. Também
  carrega nos botões e pode desinstalar a app. Por isso o [INSTALAR_ADB.md](INSTALAR_ADB.md) manda desligar
  a depuração no fim.
- **Frases fracas no código secreto escritas à mão** continuam a cair a um ataque dirigido ao vosso
  par (A10), a uns 150 ms por tentativa num portátil: "benfica1904" caiu à 6.ª tentativa de um
  dicionário pequeno (`Ataques16Test.knownLimitWeakSecretCodeFallsToADictionaryButNotThePgp`). Cai só
  a camada de fora: o PGP por baixo continua fechado e sem destinatários à vista. Desde a 1.7 a app
  sorteia a frase e avisa quando a escrita parece fraca, mas quem aceitar o aviso fica com a frase
  fraca; e o aviso só apanha o que um ataque tenta primeiro. Os códigos combinados antes da 1.4.6
  ficam com o sal antigo, igual para todos, até serem combinados de novo (`Contact.codeIsOld`).
- **O QR da frase sorteada mostra a frase a quem o fotografar com a app**, tal como quem a ouvir. A
  app não lê o QR de uma fotografia (para a frase não ficar na galeria), mas não impede que alguém o
  fotografe com outra app.
- **Repetição (PGP).** Uma mensagem PGP reenviada mais tarde abre outra vez, igual. A app não guarda o
  que já abriu, de propósito, para não deixar rasto. Na conversa privada é ao contrário: cada mensagem
  abre uma só vez.
- **Texto acrescentado no fim de um disfarce** abre na mesma, com os mesmos bytes, porque o fim tem
  espaço para uns bits a mais. O conteúdo e o remetente não mudam
  (`Ataques16Test.textAddedAtTheEndChangesNothingButTheVisibleLastSentence`). Na 1.6, o "Responder"
  da conversa respondia à última frase que se via; desde a 1.7 já não olha para ela.
- **"Fechada com o código" não é uma assinatura.** No modo compacto, o "Responder" vai para o contacto
  cujo código abriu a mensagem. Isso mostra que veio de alguém que sabe a frase. Até à 1.7, a mesma
  frase podia ser combinada com dois contactos, e um deles conseguia fechar mensagens que a app
  dizia virem do outro; desde a 1.8 a app recusa a mesma frase com dois contactos
  (`RevisaoCegaTest.theSamePhraseWithTwoContactsIsRefused`). Só a assinatura prova quem escreveu.
- **Palavras de duplo sentido nos formatos antigos.** Ficaram algumas nos formatos publicados antes da
  1.6 ("carga", "cavalo", "pó", "entrega", "neve", "mousse de chocolate"). Cada formato está preso pelo
  SHA-256, e mudá-lo partia as mensagens antigas; a lista completa está em `AUDITORIA.md`. Desde a 1.7
  os textos corridos já não se escrevem. O poema da 1.7 tinha "pó", "branco", "cavalo" e "entrega" nas
  listas; desde a 1.8 só se lê, e o poema que se escreve é o novo, cujo léxico inteiro (formas e
  moldes) não tem nenhuma das palavras a evitar (`CancioneiroTest.itLooksLikeAPoem`).
- **Memória da JVM.** O texto em claro passa por `String` e pelo `TextView`, que não se apagam. Os
  `CharArray` das palavras-passe apagam-se depois de usados, onde a biblioteca deixa.
- **Área de transferência.** Com a app aberta, limpa aos 45 s. Com a app fechada, quem limpa é um
  alarme que o Android trata como inexato e pode atrasar com o telemóvel em repouso
  (`setAndAllowWhileIdle` em `app/ClipboardClearReceiver.kt`). Desde a 1.8 só apaga a cópia da app:
  se entretanto copiaste outra coisa, fica. No Android 10 ou mais recente, com a app em segundo
  plano, o sistema não deixa a app ver o que lá está, e aí ela apaga na mesma
  (`RevisaoCegaAppTest.clipboardClearOnlyRemovesWhatTheAppCopied`).
- **Uma assinatura diz quem escreveu, não para quem.** Quem recebe uma mensagem tua assinada pode
  encriptá-la de novo para outra pessoa, que a vê como "VERIFICADA - assinada por" ti. É assim no
  OpenPGP. Se importar a quem escreveste, põe o nome no texto.
- **Texto assinado colado.** A verificação vale só para o bloco assinado. Desde a 1.8 o ecrã mostra o
  texto que a assinatura cobre, recusa cabeçalhos que não sejam "Hash:" e avisa quando há texto
  depois da assinatura (`RevisaoCegaTest.cleartextInjectionsAreRefusedOrFlagged`). Um comentário dentro
  da armadura da assinatura é aceite, mas não aparece como texto assinado.
- **Restaurar o backup completo de outra pessoa** acrescenta as chaves privadas dela às tuas. Desde a
  1.8 não mexe nos contactos que já tinhas: a verificação e o código secreto que vêm no backup só
  entram para contactos novos (`RevisaoCegaTest.someoneElsesBackupDoesNotTouchMyExistingContacts`).
- **Mensagens enormes.** Uma mensagem pequena comprimida pode abrir em 4 MB de texto; desde a 1.8 o
  ecrã mostra e copia só os primeiros 200 000 caracteres.
- **Desbloqueio forçado com o dedo** (A5): com a impressão digital ligada, o PIN de pânico nunca
  chega a ser pedido.
- **Quem conhece a app** sabe que existe PIN de pânico. Garante-se que os dados não se recuperam, não
  que ninguém desconfie de uma app vazia.
- **Ficheiros postos de lado** (`vault-avariados`) ficam ilegíveis para sempre depois da mudança
  para a chave do Android 15, porque a chave antiga é destruída (`KeystoreStore.upgradeKey`).
- **A primeira instalação é confiança cega.** O Android recusa atualizações assinadas por outra
  chave, mas na primeira instalação ninguém confere. O certificado esperado está em
  `tools/auditar-apk.sh` (`EXPECTED_CERT`). Na 1.5 a chave mudou (a antiga perdeu-se), por isso a
  passagem da 1.4.6 para a 1.5 é outra vez uma primeira instalação: confere o certificado no README.
- **Os testes correm no computador** (Robolectric), não num telemóvel. O comportamento do Keystore
  real (StrongBox, chaves "só desbloqueado") é imitado nos testes (`MemoryVaultKeys` em
  `UnlockedKeyTest`); falta confirmá-lo num Android 15 a sério.
- **Computadores quânticos.** O PGP (Curve25519 ou RSA) não lhes resiste: quem guardar as mensagens
  hoje poderá lê-las no dia em que houver um computador quântico grande. O NIST manda deixar estes
  algoritmos depois de 2030 (NIST IR 8547). As camadas do código secreto são simétricas e resistem,
  se a frase for forte. Na conversa privada, as trocas X25519 não resistem, mas a raiz sai do código:
  é preciso também o código. O PGP pós-quântico existe (RFC 9980), mas não se pôs: era mexer no PGP,
  e o GnuPG usa outro formato, incompatível (`pesquisa/ESTADO_DA_ARTE.md`, secção 4).
- **Análise forense de um telemóvel ligado.** As ferramentas comerciais extraem dados de telemóveis
  Android normais, mesmo bloqueados, sobretudo se já foram desbloqueados desde que ligaram
  (fugas de 2024 e 2025). Desligado, as chaves não estão na memória. Para quem corre mais risco:
  desligar o telemóvel antes de o largar, e um sistema mais duro (GrapheneOS).
- **A app não sabe sozinha se uma chave foi revogada ou prolongada (1.10).** Sem Internet, só sabe
  o que lhe dás: "Ainda é válida?" ajuda a ir ver, mas uma revogação só chega quando importas a
  chave atualizada.
- **A chave do CERT.PT está fixada no código.** A confiança nela vem de quem fez a app, que conferiu
  a impressão digital no keys.openpgp.org e na página do CERT.PT no Trusted Introducer (22 e
  23-12-2026); o site do CNCS não abriu daqui. Por isso entra por verificar. Se o CERT.PT mudar de
  chave, só uma versão nova da app traz a nova; até lá, ela aparece a vermelho, como "diz ser do
  CERT.PT", e confirma-se por fora.
- **O que os sites veem.** O keys.openpgp.org fica a saber o email ou a impressão digital que
  procuras, e o teu endereço IP; o Trusted Introducer, o IP. O endereço fica no histórico do
  navegador.
- **Os avisos do email (o email repetido, e a chave que diz ser do CERT.PT) comparam emails, não
  pessoas.** Leem o email como se vê no ecrã: com ou sem < >, entre aspas ou com sinais à volta, sem
  os carateres invisíveis (contados tirados e como espaço) e com as letras de largura total passadas
  às normais. Um email parecido
  (outro domínio, letras trocadas, "rn" por "m", um "с" cirílico no lugar do "c") não avisa, nem um
  email escrito ao contrário com um controlo de direção, que o ecrã pode mostrar direito. Um ponto
  ou um + colado antes do email («CERT.PT.cert@cert.pt») lê-se como parte dele, como em maria.ana@…,
  e também não avisa. Confirmar a
  impressão digital continua a ser o que protege (`ChavesDeFora.emailsDe`).
- **O NFC não é cifrado (1.11).** Com o ecrã de partilha aberto, uma antena perto lê a chave pública,
  com o nome e o email que tem lá dentro (o mesmo que fotografar o QR). Um relé pode levar a conversa
  mais longe e trocar a chave a meio. Isso não passa pela verificação da impressão digital, desde que
  ela se faça: a app não deixa encriptar para um contacto por verificar. O SHA-256 do protocolo só
  apanha estragos, não trocas.
- **O NFC não foi experimentado entre dois telemóveis verdadeiros (1.11).** Está testado no computador:
  o protocolo e a ligação ao Android, com o Robolectric. Fica por ver: quanto tempo o Android demora a
  ver o serviço depois de a app o ligar; o NFC seguro (Android 10+); e as diferenças entre
  fabricantes. Sobre o tempo, a app chama `setPreferredService` logo depois de ligar o serviço, e
  isso obriga o NFC do Android a reler a lista de serviços (`CardEmulationManager.isServiceRegistered`,
  lido no código do Android 14). O aviso geral do sistema chega com 1 s de atraso, ou 10 s durante o
  arranque do telemóvel (`PackageManagerService`, lido no código atual). Ao fechar, o Android pode
  continuar a encaminhar o AID para a app durante esse atraso; a app já responde `6A 82`, porque
  apaga a partilha antes de desligar o serviço.
- **Auto-auditoria.** Quem fez a app auditou-a. É necessário, não é suficiente.

## 6. Em aberto

Já identificados e ainda não feitos.

- **Um QR lido de uma fotografia** ainda se descodifica no processo da app. O processo isolado do visor
  (1.15) serve também para isto.
- **Esteganografia em imagem**, se for feita: pelo mesmo processo isolado.
- **Auditoria independente.**
- **Um poema que escolha as palavras pelo contexto.** O que ainda denuncia o poema da 1.8 a um modelo
  de pares de palavras são as palavras de conteúdo, sorteadas sem ligação entre si
  (`pesquisa/detetor/RELATORIO.md`). Escolhê-las pelo contexto obriga os dois telemóveis a calcular
  exatamente as mesmas probabilidades.
- **A conversa privada não foi revista por mais ninguém.** Segue a especificação do Double Ratchet
  do Signal, com primitivas da BouncyCastle, e passou a bateria de ataques e as mutações; mas é o
  código mais delicado da app. A versão 2 (1.9) segue o padrão Noise KKpsk0. A combinação com o
  Double Ratchet e com as subchaves PGP tem desde 26-12-2026 um modelo formal no ProVerif
  (`pesquisa/proverif/LEIA-ME.md`), que confirma os limites escritos aqui. O modelo não cobre o
  estado da conversa nem o disfarce. A revisão às cegas continua por fazer (ponto 8 do plano).
- **A Quinas não foi analisada por mais ninguém.** Passou os ataques da pesquisa (`pesquisa/cifras/`)
  com margem de 7×, mas um só atacante durante horas não prova que seja forte. Por isso fica por
  dentro do ChaCha20 e do HMAC, e nunca sozinha. Em dezembro de 2026 foi atacada também com as
  ferramentas de hoje para cifras deste tipo (procura automática de trilhos com SAT, diferencial-linear
  com até mil milhões de pares, rede neuronal): caem 3 voltas das 21, com ou sem chave relacionada, e a
  4.ª aguentou. A margem é de 7× (`pesquisa/cifras/FERRAMENTAS_2026.md`).
- ~~As chaves saltadas da conversa privada não têm prazo.~~ Feito na 1.9: apagam-se ao fim de 7 dias.
- **Experimentar o NFC entre dois telemóveis** (1.11): um com o NFC seguro (Android 10+) e um mais
  antigo; abrir a partilha e encostar logo; fechar e encostar logo.

## 7. Suposições

- O Android, o Keystore e o chip de segurança cumprem o que prometem.
- PGPainless e BouncyCastle estão corretos.
- Confirmas a impressão digital de cada contacto fora da app (em pessoa ou por chamada); a do
  CERT.PT, na página dele no Trusted Introducer ou com o próprio CERT.PT.
- As palavras-passe são fortes, e as frases dos códigos também (as sorteadas pela app são).
- O APK instalado é o oficial (o certificado confere).

## 8. Como verificar sem acreditar nisto

1. Corre os testes: `./gradlew :core:test :app:testDebugUnitTest`. Têm de ficar verdes.
2. Escolhe uma defesa, tira-a do código e corre outra vez. Se nada falhar, a defesa não estava a ser
   medida, e isso é um achado. Foi assim que se validaram `AttackTest`, `UnlockedKeyTest`,
   `LockedStoreTest`, `AuditoriaCorrecoesTest`, `Ataques16Test`, na 1.7 `CodeWordsTest`,
   `InspectBackupTest` e os fluxos da app, e na 1.8 `CancioneiroTest`, `ConversaPrivadaTest`,
   `ConversaPrivadaAppTest`, `RevisaoCegaTest` e `RevisaoCegaAppTest`, e depois da 1.8 os testes
   dos ataques de 2026 ao Double Ratchet (as mutações estão em `AUDITORIA.md`).
3. Corre `tools/auditar-apk.sh` sobre o APK que tens instalado.
4. Compila de novo e compara o SHA-256 do APK (secção Compilação reprodutível do `README.md`).
5. Usa o desfazedor (`reczi-desfazer.jar`) para confirmar que por baixo de um disfarce só está
   OpenPGP normal, que o GnuPG abre.
