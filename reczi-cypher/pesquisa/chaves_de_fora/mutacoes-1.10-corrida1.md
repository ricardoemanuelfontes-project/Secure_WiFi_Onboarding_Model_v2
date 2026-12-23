# Mutações da 1.10 (gerado por tools/mutacoes_1_10.py; não editar à mão)

Código: b8be54a. Gerado a 2026-12-23 12:06 UTC.

Sem mutação passou tudo: app: 16 funções de teste; core: 17 funções de teste.

26 mutações (12 no núcleo, 14 na app): 25 apanhadas, 1 sobreviveu. Depois de cada uma, o ficheiro voltou ao original (SHA-256 conferido).

| Mutação | O que tira | Resultado | Funções de teste que falharam |
|---|---|---|---|
| M91 | a atualização aceita outra chave (sem conferir a impressão digital) | apanhada | `ChavesDeForaTest.aAtualizacaoProlongaMasSoComAMesmaChave` |
| M92 | a cópia do CERT.PT na app aceita qualquer chave (sem a impressão digital fixa) | apanhada | `ChavesDeForaTest.umaCopiaTrocadaNaoPassaPorSerDoCertPt` |
| M93 | o CERT.PT volta depois de apagado (sem olhar para o juntar) | apanhada | `ChavesDeForaTest.oCertPtEntraUmaVezEDepoisSoSeAtualiza`, `ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta` |
| M94 | o CERT.PT entra num cofre vazio (sem esperar pela primeira chave tua) | apanhada | `ChavesDeForaTest.oCertPtSoEntraNumCofreComUmaChaveTuaEDepoisDeApagadoNaoVolta` |
| M95 | a validade não lê a data da subchave de encriptação | apanhada | `ChavesDeForaTest.aValidadeContaComASubchaveDeEncriptacao` |
| M96 | a validade sem o ramo "a subchave de encriptação já acabou" | sobreviveu | — |
| M97 | a validade ignora uma chave que já não encripta (subchave revogada) | apanhada | `ChavesDeForaTest.aValidadePelaOrdemCerta`, `ChavesDeForaTest.umaSubchaveDeEncriptacaoRevogadaNaoPassaPorValida` |
| M98 | a pesquisa leva o email sem codificar | apanhada | `ChavesDeForaTest.aPesquisaSoLevaOEmailCodificado` |
| M99 | o endereço da chave aceita qualquer texto como impressão digital | apanhada | `ChavesDeForaTest.oEnderecoDaChaveSoComUmaImpressaoDigitalV4` |
| M100 | uma chave com o email do CERT.PT, sem ser a dele, não fica marcada | apanhada | `ChavesDeForaTest.umaChaveQueDizSerDoCertPtSemOSerFicaMarcada` |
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

Isto deteta defesas sem teste; não prova que as defesas chegam nem que não há outras faltas.
