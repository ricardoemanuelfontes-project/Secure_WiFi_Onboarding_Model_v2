# Mutações da 1.10 (gerado por tools/mutacoes_1_10.py; não editar à mão)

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
