# Mutações da 1.11 (gerado por tools/mutacoes_1_11.py; não editar à mão)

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
