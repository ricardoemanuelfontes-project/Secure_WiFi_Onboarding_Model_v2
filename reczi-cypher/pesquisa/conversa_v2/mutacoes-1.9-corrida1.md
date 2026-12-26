# Mutações da 1.9, primeira corrida (gerado por tools/mutacoes_1_9.py; não editar à mão)

Código: 0ce7284. Gerado a 2026-12-22 17:53 UTC.

Sem mutação passou tudo: app: 14 funções de teste; core: 54 funções de teste.

26 mutações (23 no núcleo, 3 na app): 22 apanhada, 2 não compilou, 2 sobreviveu. Depois de cada uma, o ficheiro voltou ao original (SHA-256 conferido).

| Mutação | O que tira | Resultado | Funções de teste que falharam |
|---|---|---|---|
| M64 | o começo sem es nem ss (só o código e a chave nova) | apanhada | `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotReadTheStart`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges`, `ConversaV2Test.v2_anasKeyAndTheCodeLaterDoNotOpenHerStart`, `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotPoseAsAna` |
| M65 | o começo sem ss | apanhada | `ConversaV2Test.v2_whoKnowsOnlyTheCodeCannotPoseAsAna`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M80 | o começo sem es | apanhada | `ConversaV2Test.v2_anasKeyAndTheCodeLaterDoNotOpenHerStart`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M66 | o psk sem o código | apanhada | `ConversaV2Test.v2_ruisKeyWithoutTheCodeReadsNothing`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M67 | a primeira resposta sem se | apanhada | `ConversaV2Test.v2_aCopyOfAnasStateWithoutHerKeyCannotReadTheFirstReply`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M68 | a primeira resposta sem ee | apanhada | `ConversaV2Test.v2_bothPgpKeysLaterDoNotOpenTheFirstReply`, `ConversaV2Test.v2_theFormatIsTheDocumentedOneAndNeverChanges` |
| M69 | com a fixação, um começo da versão 1 abre na mesma | apanhada | `ConversaV2Test.v2_afterV2AV1StartIsRefused`, `ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message` |
| M70 | as chaves saltadas nunca saem (sem prazo) | apanhada | `ConversaV2Test.skippedKeysExpireAfterSevenDays`, `ConversaV2Test.throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays`, `ConversaV2Test.throughTheVault_anOldStateIsRewrittenAtTheFirstRead`, `ConversaV2Test.aClockThatWentBackDoesNotKeepKeysForever`, `ConversaV2Test.aStateFrom18IsReadAndItsSkippedKeysGetSevenDays` |
| M71 | uma data no futuro fica (o relógio para trás estica o prazo) | apanhada | `ConversaV2Test.aClockThatWentBackDoesNotKeepKeysForever` |
| M76 | dois começos ao mesmo tempo, v1 e v2: decide a chave menor (à sorte) | apanhada | `ConversaV2Test.v2_aV1AndAV2StartAtTheSameTimeEndInTheV1One`, `ConversaV2Test.barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt` |
| M77 | uma mensagem minha de volta é tratada como começo (pede a palavra-passe) | não compilou | — |
| M81 | reabrir uma mensagem de uma corrente conhecida é tratado como começo | não compilou | — |
| M89 | a primeira resposta sem a chave estática não pede a palavra-passe | sobreviveu | — |
| M72 | a chave privada da subchave não é conferida com a pública | apanhada | `ConversaV2Test.aPgpKeyWithTheWrongPrivatePartIsNotUsed` |
| M75 | uma chave com a primária revogada ainda serve para a versão 2 | apanhada | `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1`, `ConversaV2Test.x25519KeysComeFromThePgpEncryptionSubkey` |
| M88 | sem apanhar o KeyIntegrityException da PGPainless | sobreviveu | — |
| M73 | um estado da 1.8 não é regravado na primeira leitura | apanhada | `ConversaV2Test.throughTheVault_anOldStateIsRewrittenAtTheFirstRead` |
| M74 | o cofre não guarda a fixação | apanhada | `ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message`, `ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage`, `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` |
| M78 | a fixação com o nome "chatv2-" (que a app recusa) | apanhada | `ConversaPrivadaTest.throughTheVault`, `ConversaV2Test.throughTheVault_theContactsV1StartsAreRefusedAfterItsFirstV2Message`, `ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage`, `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1`, `ConversaV2Test.throughTheVault_skippedKeysLeaveTheStorageAfterSevenDays` e mais 1 |
| M79 | a fixação depois do estado (a ordem antiga) | apanhada | `ConversaV2Test.throughTheVault_aFailedPinWriteDoesNotLoseTheMessage` |
| M82 | fixado e sem versão 2 possível, começa na versão 1 | apanhada | `ConversaV2Test.throughTheVault_pinnedAndTheContactsKeyRevokedDoesNotFallBackToV1` |
| M83 | uma conversa da versão 1 que eu comecei não passa à versão 2 | apanhada | `ConversaV2Test.barrier_everyWayToStartAConversationUsesV2WhenBothKeysAllowIt` |
| M84 | o MemoryStore aceita nomes que a app recusa | apanhada | `ConversaV2Test.barrier_theTestStoreRefusesNamesTheAppRefuses` |
| M85 | Ler não repete com a palavra-passe (a mensagem da versão 2 não abre) | apanhada | `ConversaPrivadaAppTest.receiveOnceAndReplyInTheConversation` |
| M87 | Escrever ignora a palavra-passe (não começa na versão 2) | apanhada | `ConversaPrivadaAppTest.startingAConversationAsksForThePassphraseOnce` |
| M86 | sem a limpeza das saltadas ao abrir a app | apanhada | `ConversaPrivadaAppTest.oldSkippedKeysLeaveTheVaultWhenTheAppOpens` |

Isto deteta defesas sem teste; não prova que as defesas chegam nem que não há outras faltas.
