# Mutações da 1.9 (gerado por tools/mutacoes_1_9.py; não editar à mão)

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
