# Ideias para o Reczi cypher

O plano de trabalho, repensado depois da 1.6.0 (dezembro de 2026), outra vez depois de uma revisão
dos disfarces, outra vez no fim da 1.8.0, e outra vez depois de uma pesquisa do estado da arte
(`pesquisa/ESTADO_DA_ARTE.md`). O ponto 1 saiu na 1.7.0, o ponto 2 está na pesquisa e os pontos 3,
4 e 5 saíram na 1.8.0, e os pontos 6 e 12 na 1.9. O que vem a seguir está em "Depois da 1.8", e o que a pesquisa mudou está em
"O que a pesquisa de dezembro mudou". O que já está feito está no `README.md`; os limites, no
`THREAT_MODEL.md`. Este ficheiro é a memória do plano: quem pegar no projeto noutra sessão começa
por aqui.

## O que mudou desde a primeira lista

- A cifra própria existe (Quinas, 1.5). As mensagens já encurtaram tudo o que dava sem mexer no PGP,
  e a conversa foi um formato (1.6).
- O que mais incomoda continua igual: o disfarce não engana uma análise estatística. Agora está
  medido (ponto 2): sem conhecer a app, um detetor apanha 63% dos poemas com 8 versos e 99% com 16.
  O que mais ajuda é ter menos texto, e o maior corte que falta é o modo só código.
- As duas coisas pedidas no início, "uma cifra própria da app, rotativa" e "mensagens sem PGP",
  acabam por ser a mesma: o modo só código com chaves que rodam (ponto 4).
- A revisão dos disfarces (secção seguinte) deu isto: fica o poema, mas refeito; os outros formatos
  deixam de se escrever e continuam a abrir.
- O menu de email está parado, porque o pedido foi não mexer na parte de enviar emails.
- O repositório no GitHub é público.
- Na 1.8 saíram o poema novo, a conversa privada e a revisão às cegas. O detetor mostrou o que ainda
  falta ao poema: as palavras de conteúdo juntam-se sem sentido, e um modelo de pares de palavras
  apanha quase todas as mensagens inteiras.

## Disfarce: um formato só

A mesma mensagem ("Chego às 8.", modo compacto, com código) em todos os formatos, lida como um
estranho a leria:

| Formato | Caracteres | O que o denuncia |
|---|---|---|
| Poema | 1 550 (43 versos) | ver o ponto 3 |
| Rap e rap 2 | 2 400 e 2 600 | Deuses, futebol e géneros musicais à mistura. O rap 2 tem erros de gramática ("é os trovões") |
| Conversa | 3 400 | 48 pessoas diferentes numa só mensagem. Ninguém escreve assim a um amigo |
| Futebol | 4 100 | 11 substituições, e o marcador contradiz-se: os visitantes estão a ganhar e logo a seguir está 0-0 |
| Crónica | 4 150 | "Logo a seguir" 6 vezes, "para toda a família" 7, e aparece o "mousse de chocolate" |
| Viagem | 5 000 | De Portalegre a Armamar no mesmo dia, e "de cair o queixo" 6 vezes |

Porque fica o poema:

- **É o mais denso.** Gasta 2 a 3 vezes menos texto do que os outros.
- **É o único género onde não fazer sentido é normal.** Na poesia moderna, imagens estranhas são o
  costume; os surrealistas até tinham um jogo para isto, o "cadáver esquisito". Numa carta, num
  diário ou num relato, o leitor espera factos que batam certo, e os moldes falham em cada frase.
- **Mandar um poema a alguém é um gesto que existe.**

Os outros deixam de se escrever (1.7), mas continuam a abrir para sempre, por isso nenhuma mensagem
antiga se perde. No menu ficam três opções: Poema, Código (para mensagens compridas) e PGP normal
(para quem usa GnuPG). A parte boa da conversa, o "Responder" que segue o fio, passa para o poema
novo (ponto 3).

## Ordem

0. Do teu lado: guardar a chave de assinatura, testar no telemóvel e decidir o GitHub.
1. Feito na 1.7.0: menu de escrita com três formatos, código ligado por omissão, testar um backup,
   frase sorteada.
2. Feito: o detetor (`pesquisa/detetor/RELATORIO.md`).
3. Feito na 1.8.0: o poema novo.
4. Feito na 1.8.0: a conversa privada.
5. Feito na 1.8.0: a revisão às cegas, e as correções do que encontrou.
6. Feito na 1.9: o começo da conversa privada ligado às chaves PGP, **sem assinaturas** (negável,
   a tua escolha).
7. Feito na 1.14: o poema v6, que escolhe cada palavra pela anterior, só com aritmética inteira.
8. Modelo formal da conversa privada feito (`pesquisa/proverif/`). Falta repetir a revisão às cegas
   na conversa privada e no poema novo (precisa do teu OK).
9. Kit pronto (`pesquisa/leitura/`): falta dá-lo a umas cinco pessoas, do teu lado.
10. Regra nova: não acrescentar formatos.
11. Feito em dezembro: a Quinas contra as ferramentas de 2026. Caem 3 voltas das 21, e a 4.ª
    aguentou (`pesquisa/cifras/FERRAMENTAS_2026.md`).
12. Feito na 1.9: as chaves saltadas da conversa privada apagam-se ao fim de 7 dias (a tua escolha).
13. Feito na 1.10: ao criar uma chave, a app avisa se o email já existe (na app; nos diretórios
    públicos, pelo navegador).
14. Feito na 1.10: o CERT.PT de origem na app, com o email e a chave.
15. Feito na 1.10: "Ainda é válida?" em cada contacto, com atualização da mesma chave.
16. Feito na 1.11: passar a chave pública de um telemóvel para outro por NFC (um toque para cada
    sentido).
17. Feito na 1.12: o disfarce de conversa com quem recebe, com os temas da vida, futebol e política,
    o tema sorteado e a resposta no mesmo assunto (pedido teu de 24-12-2026).
18. Propostas da pesquisa de 24-12-2026 (apps parecidas e segurança): sete, por ordem
    (`pesquisa/APPS_E_SEGURANCA.md`). A 2 está feita na 1.12, e a 1, a 3, a 4 e a 5 na 1.13. A 6 e a
    7 mexem no PGP e esperam pelo teu OK.
19. Feito na 1.15, com o teu OK de 26-12-2026: ver ficheiros só dentro da app, e mensagens que morrem
    (o que está aberto sai do ecrã, e prazo na conversa privada). Nos telemóveis da família instala-se por
    adb, por decisão tua (`INSTALAR_ADB.md`).
20. Pedido teu de 26-12-2026: uma app igual em Debian 13, para comparar com o Android. O plano, as medidas
    e os testes estão no `DEBIAN.md`. A app em si ainda não existe.

A ordem: 6 e 12 (feitos na 1.9), 7 (feito na 1.14), depois 8 e 9, e no fim 13, 14, 15 e 16 (o 11 está feito; 13 a 15
feitos na 1.10, antes do 7: propus esta ordem e disseste para continuar). Os
pontos 13 a 15 são **sem Internet** (decisão tua de 22-12-2026: a parte da rede vai pelo navegador).
Os pontos 6 a 17 estão em "Depois da 1.8", com o porquê. Os pontos 13 a 15 tocam na parte do PGP e
do email, e entraram a teu pedido.

## 0. Do teu lado

- **Chave de assinatura.** O `reczi-release.p12` e a palavra-passe estão na pasta temporária
  da sessão que assina as versões, desde a 1.5. Essa pasta pode ser limpa a qualquer momento, e
  desaparece quando a sessão fechar.
  - Sem a chave, a próxima versão não atualiza por cima da que tens: seria preciso desinstalar e
    restaurar outra vez, como da 1.4.6 para a 1.5.
  - Guarda-a em dois sítios teus, com a palavra-passe à parte.
  - Não vai para o GitHub, de propósito. Uma sessão nova só consegue assinar versões novas se lha
    deres tu.
- **Instalar a versão nova e testar no telemóvel.** Os testes da app correm no computador
  (Robolectric), e falta confirmá-los num telemóvel a sério.
  1. Antes de instalar, faz um backup completo (☰ › Definições › Guardar backup…).
  2. Instala:
     - por cabo, com o `INSTALAR_ADB.md`;
     - por cima da 1.5 ou mais recente, atualiza diretamente;
     - quem recebe também precisa da versão nova: a 1.14 mudou o poema, e uma mensagem com prazo precisa da
       1.15;
     - por cima da 1.4.6, faz backup, desinstala, instala a versão nova, restaura o backup e volta
       a pôr os PINs.
  3. Manda uma mensagem com código secreto a quem já tenha a versão nova, em poema, normal e
     compacta, e abre a resposta.
  4. Experimenta a conversa privada com quem tenha a 1.8:
     - liga-a em Escrever;
     - manda duas mensagens seguidas;
     - responde do outro lado;
     - confirma que uma mensagem já aberta não abre outra vez.
  5. Abre uma mensagem antiga (da 1.5 ou anterior, em qualquer formato) que ainda tenhas numa
     conversa. Tem de abrir.
  6. Se o telemóvel tiver Android 15: usa a app, bloqueia o telemóvel uns minutos, desbloqueia e
     confirma que abre tudo como antes (contactos, códigos, notas). A chave do cofre "só
     desbloqueado" só foi testada no computador.
  7. Se alguma coisa falhar, guarda o que aparece no ecrã.
- **GitHub.** O repositório é público: qualquer pessoa vê o código, os documentos e a pesquisa. A
  chave de assinatura nunca lá esteve. Para passar o projeto para outra conta:
  1. copia-o com `git clone` (o ZIP não traz o histórico);
  2. põe-no num repositório privado;
  3. depois torna este privado ou apaga-o.

## 1. Já, porque é barato

### Menu de escrita só com Poema, Código e PGP normal

- Os outros formatos saem do menu. A app continua a abrir mensagens em todos eles.
- O formato guardado (o último escolhido, ou o de cada contacto) que já não está no menu passa a
  poema.
- Uma resposta a uma conversa sai no formato do contacto, e já não em conversa.

### Código secreto ligado por omissão

- Hoje vem desligado, e só fica lembrado ao responder.
- Passa a vir ligado sempre que o único destinatário tem código combinado e o formato é disfarçado.
  Se o desligares, fica desligado para esse contacto.
- Porquê: sem o código, quem tem a app tira o disfarce e vê que por baixo está PGP.

### Testar um backup sem o restaurar

- **"Testar backup…"**, em Definições: escolhes o ficheiro, escreves a palavra-passe, e a app diz o
  que lá está (chaves, contactos, códigos, notas) sem importar nada. Também serve para a cópia de uma
  só chave (`.asc`): confirma que a palavra-passe a abre.
- **Ao gravar um backup completo**, a app passa também a abri-lo com a palavra-passe. Hoje só relê
  os bytes e compara-os (`MainActivity.saveAll`).
- **Porquê:** já se perdeu uma chave (a de assinatura da 1.4.6). Um backup que não abre, ou uma
  palavra-passe esquecida, só se descobre no dia em que faz falta. É o ensaio de restauro que está
  em aberto no `THREAT_MODEL.md` (secção 6).
- **Teste que falha sem ela:**
  - um backup bom diz o que tem;
  - um byte trocado ou a palavra-passe errada dão "não abre";
  - o teste não importa nada.

### Frase do código gerada pela app

- **"Sortear uma frase":** a app sorteia 7 palavras de uma lista de 1024 (`SecureRandom`, 70 bits).
  Uma lista de 2048 boas palavras portuguesas sem acentos não se conseguia fazer sem palavras raras;
  com 1024, e uma palavra a mais, ficam mais bits e palavras mais conhecidas.
  - Mostra-as, para as dizeres ao outro em pessoa ou numa chamada, ou mostra-as em QR para o outro
    telemóvel ler.
  - As palavras ficam em minúsculas e sem acentos: a frase só é normalizada com NFKC, e um acento
    ou uma maiúscula diferente dava outro código.
- **Aviso quando a frase escrita é fraca:** curta, uma só palavra com números, um clube e um ano.
- **Porquê:** é o limite A10 do modelo de ameaça. Hoje o mínimo é 8 caracteres, e "benfica1904" caiu
  à 6.ª tentativa (`Ataques16Test.knownLimitWeakSecretCodeFallsToADictionaryButNotThePgp`). Com 70
  bits sorteados, nem mil computadores dedicados chegavam lá em mil anos.
- **Nada muda nos formatos:** a frase gerada entra pelo mesmo caminho (`Disguise.deriveSecret`).
  Também prepara o ponto 4, que precisa de uma chave aleatória.

## 2. Detetor (feito)

Está em `pesquisa/detetor/`, em Python, e não entra na app. O relatório é o `RELATORIO.md`.

- **Corpus:** 600 poemas feitos pelo caminho real da app (`AmostrasPoemaTest`), contra 131 548
  versos de 58 obras de poetas portugueses em domínio público. Vêm do Gutenberg (de Camões a
  Florbela) e do Arquivo Pessoa, com a ortografia passada para a atual.
- **Resultado:** com o alarme afinado para 1% de falsos alarmes, quem só conhece poesia portuguesa
  apanha 2% a 14% com 1 a 4 versos, 63% com 8, 99% com 16 e todos com 32. Uma mensagem curta tem 41
  a 116 versos. Com poemas da app para treinar, 2 versos chegam; com as listas da app, chega 1.
- **O que o denuncia:**
  - moldes repetidos: 64% dos versos em 16, contra 2,6% na poesia;
  - nem um "de", "a", "não", "é", "eu" ou "se", e o "o" em 17 de cada 100 palavras, contra 3;
  - nunca "!", "?", ";", ":", "…" ou "—", que estão em 29% dos versos verdadeiros;
  - quase não rima: 2,7% dos versos, contra 55%.
- **Régua do poema novo:** o mesmo comando. Os alvos estão no relatório; a meta é o "todos juntos"
  abaixo de 10% com 16 versos.

## 3. Poema novo (feito na 1.8.0)

Como acabou, ponto a ponto (o plano está a seguir):

- **1 a 5 e 7:** feitos.
  - Gramática completa.
  - 315 moldes.
  - Tema e título.
  - Frequências do português, um pouco achatadas.
  - Nenhuma palavra de duplo sentido em todo o léxico, confirmado pelo teste.
  - Desgarrada: a resposta aceita o desafio, fica no tema e rima com o último verso.
- **6 (tamanho escondido):** feito. É o selo v5: o comprimento vai cifrado, o tamanho vai aos degraus
  (no máximo +12,5%), e os versos acrescentados no fim não contam.
- **8 (rima e métrica):** ficou a versão com rima e métrica, perto da poesia verdadeira (50% dos versos
  rimam em 8, e 89% têm a métrica do poema, contra 56% e 88%).
- **9 (mais curto com a conversa privada):** ficou aquém da conta. "Chego às 8." dá 33 versos na
  conversa privada, contra 57 no poema compacto, e não os 8 a 20 previstos:
  - o selo da conversa começa nos 64 bytes;
  - cada palavra do poema novo leva menos bits do que uma do poema da 1.7.
- **Resultado no detetor:**
  - passa os detetores de forma e o neural, mesmo todos juntos;
  - o modelo de pares de palavras apanha 42% dos trechos de 16 versos e 96% das mensagens inteiras
    (ver ponto 7 em "Depois da 1.8").
- **Custa versos:** 115 numa mensagem curta, contra 95 no poema da 1.7.

O que estava mal no poema da 1.7 (`core/Poem.kt`):

- **Faltam as palavras mais comuns do português.** As listas só têm palavras no masculino e no
  singular, e verbos na 3.ª pessoa do presente. Por isso nunca aparecem "de", "a", "não", "eu" ou
  "é".
- **Só há 14 moldes de verso.** Num poema de 95 versos, "Onde o …, o …" aparece 12 vezes e "Meu …
  como um …" 10.
- **Há palavras de duplo sentido nas listas.** Estão lá "pó", "cavalo" e "entrega", e também
  "branco", por isso pode sair "o pó branco". Pelas contas, "pó" aparece em metade dos poemas de uma
  mensagem normal.
- **Não tem tema nem título.** Cada verso fala de uma coisa diferente.

Como seria o novo, num formato novo (o antigo continua a abrir):

1. **Gramática completa:** feminino e plural, "eu" e "tu", passado e presente, e as palavras pequenas
   ("de", "a", "não") com as frequências do português.
2. **Muitos mais moldes:** perguntas, exclamações, "Ó mar…", imperativos, sem repetir o mesmo molde
   na mesma quadra.
3. **Um tema e um título por poema:** o tema (mar, cidade, noite, campo) é sorteado, para as imagens
   parecerem escolhidas de propósito.
4. **Frequências reais:** cada palavra aparece tantas vezes quanto no português escrito, em vez de
   todas igualmente prováveis. Custa algum tamanho.
5. **Palavras limpas:** sem duplo sentido, sem armas e sem compras e vendas.
6. **Tamanho escondido:** o comprimento vai cifrado lá dentro e o tamanho é arredondado. Não se vê
   quanto escreveste, e versos acrescentados no fim deixam de contar.
7. **Responder em desgarrada:** a resposta abre com uma quadra que pega no tema e na rima do último
   verso recebido, como nos cantares ao desafio.
8. **Rima e métrica decididas pelo detetor:** duas versões, uma em verso livre e outra em quadras de
   7 sílabas, comparadas com poesia portuguesa verdadeira. Fica a que passar melhor.
9. **Mais curto com a conversa privada:** uma mensagem curta passa a dar uns 8 a 20 versos, em vez
   de 40.

Limites honestos:

- Contra quem procura de propósito, texto feito de moldes nunca fica indetetável. O objetivo é passar
  despercebido em escala, a filtros e varrimentos automáticos.
- O que faria melhor ainda não é prático: esteganografia com um modelo de linguagem igual nos dois
  telemóveis. Os dois teriam de calcular exatamente as mesmas probabilidades, e processadores
  diferentes arredondam de maneira diferente.

## 4. Conversa privada: só código, com chaves que rodam (feito na 1.8.0)

O desenho ficou decidido assim (`core/ConversaPrivada.kt`):

- **Como começa:** a partir do código secreto que o par já tem, sem nada novo para combinar. As
  chaves de arranque de cada um saem do segredo do par.
  - Custo: quem souber o código lê as mensagens até à primeira resposta, e pode fazer-se passar por
    um dos dois (ponto 6 de "Depois da 1.8").
- **Quanto roda:** o Double Ratchet completo. A cura depois de um roubo está testada.
- **A Quinas vai por dentro.**
- **Tamanho:** "Chego às 8." leva 73 bytes por dentro (cabeçalho de 37, texto, 8 da Quinas e 16 da
  etiqueta) e dá 33 versos.
- **Limites:**
  - 50 mensagens saltadas de cada vez, e 200 guardadas no total;
  - o estado não vai no backup;
  - a conversa acaba quando o código muda ou o contacto é apagado;
  - se os dois começarem ao mesmo tempo, fica a conversa da chave mais pequena.

O plano, como estava:

- **O que é:** uma opção para conversas a dois, ao lado do PGP. Cada mensagem vai cifrada com uma
  chave que só serve para ela e que se apaga depois de usada. O PGP, os formatos que existem e o
  envio por email ficam como estão.
- **O que dá:**
  - mensagens mais curtas: "Chego às 8." passa de 159 bytes no modo compacto para uns 30 ou uns
    60, conforme o desenho. Menos texto disfarçado é menos prova estatística;
  - sigilo futuro: quem apanhar o telemóvel amanhã não lê as mensagens de ontem. Hoje isto é um
    limite escrito no `THREAT_MODEL.md`;
  - negação plausível: o outro sabe que foste tu, porque só os dois têm as chaves, mas não há
    assinatura que o prove a terceiros;
  - uma mensagem reenviada já não abre, porque a chave dela foi apagada.
- **Como começa (a decidir):**
  - em pessoa, por QR: uma chave aleatória passa de um telemóvel para o outro, na mesma altura em
    que confirmam as impressões digitais;
  - ou à distância, pelo PGP que já existe: a primeira mensagem e a resposta vão em PGP normal,
    assinadas, e levam as chaves para começar. O PGP só serve de canal seguro para o arranque, e
    nada nele muda.
- **Quanto roda (a decidir):**
  - simples: cada sentido tem a sua cadeia de chaves, e cada chave nasce da anterior, que se apaga.
    Uns 30 bytes por mensagem curta. Dá sigilo futuro, mas quem roubar o estado guardado no
    telemóvel lê as mensagens seguintes, até a conversa recomeçar;
  - completo: o Double Ratchet do Signal, com uma troca de chaves nova sempre que a conversa muda de
    sentido. Uns 60 bytes (mais 32 por mensagem), e a conversa recupera sozinha depois de um roubo.
- **A Quinas pode ir por dentro**, como hoje no código secreto, com mais 8 bytes. Também fica a
  decidir.
- **O que custa:**
  - é um protocolo, o código mais delicado da app. Por isso:
    - só primitivas padrão da BouncyCastle (X25519, HKDF, ChaCha20-Poly1305);
    - a especificação publicada do Signal, seguida à letra;
    - bateria de ataques e mutação, como nas defesas da 1.6;
  - mensagens perdidas ou fora de ordem: guardam-se as chaves das que faltam até um limite (por
    exemplo 50), e depois apagam-se;
  - as chaves da conversa vivem no cofre, como os códigos de hoje. Não vão no backup, senão
    perdia-se o sigilo futuro: depois de restaurar, a conversa recomeça;
  - é um formato novo, sem mexer nos que já existem. A app e o modelo de ameaça dizem: "Sem PGP:
    mais curto, depende só das chaves da conversa".
- **O PGP continua a ser o caminho para:**
  - assinaturas;
  - grupos;
  - ficheiros;
  - email;
  - compatibilidade com o GnuPG;
  - falar com quem ainda não combinou nada contigo.

## 5. Revisão às cegas (feita na 1.8.0)

Resultados (pormenores no `AUDITORIA.md`, achados 8 a 15):

- **Confirmou cinco problemas** e deu outros três como prováveis. Foram todos corrigidos.
- **O pior:** o ecrã de verificar dava "VERIFICADA" ao lado de texto não assinado.
- **Aguentaram:** a Quinas, os nonces, a Moldura e os backups.
- **O que não viu:** a revisão foi feita antes da conversa privada e do poema novo (ver ponto 8 de
  "Depois da 1.8").

O plano, como estava:

- **O que é:** uma sessão nova, sem esta conversa nem estas notas, recebe o repositório e uma só
  ordem: partir a Quinas, o disfarce e a app.
- **Porquê:** não é uma auditoria independente, porque é o mesmo tipo de modelo. Mas não conhece as
  escolhas feitas nem os pontos cegos de quem as fez. É o mais perto que se arranja sem pagar a
  alguém (`THREAT_MODEL.md`, secção 6).
- **Precisa do teu OK**, porque é outra sessão a correr.
- **Quando:** pode ser já, para a Quinas e a 1.6, e outra vez depois do ponto 4.

## Depois da 1.8

O projeto repensado no fim da 1.8.

**O que está bem e não se mexe:**
- O PGP vem de uma biblioteca padrão, e foi testado contra o GnuPG nos dois sentidos.
- O cofre protege o telemóvel: Keystore, só desbloqueado, PIN de pânico.
- Há baterias de ataque, e cada defesa tem um teste confirmado por mutação.
- A compilação é reprodutível.
- Os limites estão escritos com números.

**O que pesa:**
- **Os formatos acumulam-se.** Oito disfarces antigos, cinco selos, a Moldura, a Quinas, o
  Cancioneiro e a conversa privada têm de abrir para sempre. A superfície de leitura só cresce.
- **O disfarce chegou ao limite dos moldes.** Passa por quem lê de passagem e por filtros de
  palavras e de forma. Não passa por quem tem a app, nem por um modelo de pares com muito texto.
- **O código mais delicado só foi revisto por quem o escreveu.** São a conversa privada e a Quinas.
- **Tudo foi feito por um só autor com um modelo de IA**, sem auditoria humana.

### 6. Ligar o começo da conversa privada às chaves PGP (desenho novo)

- **O problema:** na conversa privada, o código é tudo. Quem o souber lê as mensagens até à primeira
  resposta e pode fazer-se passar por um dos dois. Quem copiar o telemóvel também, porque o código
  fica lá.
- **A ideia antiga:** juntar ao arranque uma troca com a subchave de encriptação PGP do contacto, e
  assinar essa troca com a chave de quem envia.
- **O que a pesquisa mudou** (`pesquisa/ESTADO_DA_ARTE.md`, secção 6):
  - Uma assinatura PGP é uma prova de autoria que qualquer pessoa pode verificar, para sempre.
  - O X3DH do Signal não assina as mensagens: autentica com trocas Diffie-Hellman, por isso é
    negável. O PQXDH perdeu parte disto por causa de uma assinatura.
- **O desenho novo, o padrão Noise KKpsk0** (analisado formalmente):
  - a primeira mensagem junta três coisas: uma troca da chave efémera com a subchave cv25519 do
    contacto, uma troca da minha subchave cv25519 com a dele, e o código como segredo partilhado;
  - depois segue o Double Ratchet de hoje, sem mudanças.
- **O que se ganha:**
  - só o dono da chave lê o começo;
  - só o contacto verdadeiro o pode ter escrito;
  - nada disto prova nada a um terceiro;
  - quem só tiver o código, ou uma cópia do telemóvel sem a palavra-passe PGP, já não lê o começo.
- **O que custa:**
  - a primeira mensagem de cada conversa pede a palavra-passe da chave, dos dois lados;
  - só dá com chaves Curve25519, não com RSA;
  - é a versão 2 do formato da conversa, e a versão 1 continua a abrir;
  - usa as chaves PGP, mas não mexe no PGP.
- **Decisão (22-12-2026): negável.** Feito na 1.9 (`ConversaPrivada`, versão 2):
  - o começo junta es, ss e o código (como psk do Noise); a primeira resposta junta ee e se; depois
    segue o Double Ratchet de sempre, com as etiquetas da versão 2;
  - a palavra-passe da chave só é pedida no começo (a quem recebe, no começo e na primeira resposta);
  - a versão 1 continua a abrir, e continua a escrever-se quando uma das chaves é RSA ou expirou, ou
    quando foi o contacto (ainda na 1.8) que começou a conversa;
  - depois da primeira mensagem da versão 2 de um contacto, a app recusa começos da versão 1 vindos
    dele (a "fixação", que não vai no backup);
  - custou mais do que o previsto num ponto: quem ainda tem a 1.8 não abre a versão 2, por isso os
    dois telemóveis têm de passar à 1.9;
  - limites escritos, com testes `v2_limite_`: quem tiver o código e a chave PGP de um dos dois faz-se
    passar pelo outro junto dele (KCI, como no Noise KK); o começo não tem sigilo para trás contra o
    código mais a chave de quem recebe; um começo gravado e repetido depois de se apagar a conversa
    abre outra vez;
  - provas do defeito na 1.8 e mutações em `pesquisa/conversa_v2/`; ainda sem verificação formal
    nem revisão às cegas (ponto 8).
- **O que falta (proposta, precisa do teu OK):** até o contacto escrever pela primeira vez na versão
  2, quem sabe o código ainda pode baixar uma conversa nova à versão 1 com um começo falso (a app
  mostra "só com o código, como na 1.8"). Não dá para fechar isto sozinho sem partir a conversa com
  quem ainda tem a 1.8. Um botão por contacto, "Recusar a conversa antiga", fecha-o à mão quando
  sabes que os dois já têm a 1.9: é a mesma fixação, posta logo.

### 7. Um poema que escolha as palavras pelo contexto

- **O problema medido:** um modelo de pares de palavras apanha o poema da 1.8 em 42% dos trechos de
  16 versos e em 96% das mensagens inteiras. Os bits a mais vêm das palavras de conteúdo, que se
  juntam ao acaso (`pesquisa/detetor/RELATORIO.md`).
- **A ideia:** o código de Huffman de cada palavra passa a depender da palavra anterior, com uma
  tabela de pares tirada da poesia.
  - Os dois telemóveis têm de calcular as mesmas tabelas, só com aritmética inteira.
  - É um formato novo.
- **Como:** primeiro em Python, medido com a mesma régua no corpus inteiro, como se fez na 1.8. Só
  passa para a app se ganhar.
- **Meta:** o modelo de pares abaixo de 10% com 16 versos.
- **O que a pesquisa acrescentou** (`pesquisa/ESTADO_DA_ARTE.md`, secção 2):
  - Os métodos "demonstravelmente seguros" (Meteor, Discop, iMEC e os de 2025 e 2026) só garantem
    que o texto não se distingue do modelo. O poema já tem isso em relação ao seu modelo; o que
    falta é um modelo melhor. É exatamente este ponto.
  - **Regra nova: só aritmética inteira.** Com probabilidades em vírgula flutuante, dois telemóveis
    diferentes não leem o mesmo poema. Um estudo de 2026 falhou em todas as mensagens com hardware
    diferente. Tabelas inteiras, fixas e presas por SHA-256, como hoje.
  - Trocar o Huffman por codificação por intervalos, também inteira, segue melhor as probabilidades
    de cada par de palavras e esconde mais bits por verso.
  - Cuidado com as palavras raras: a precisão finita apaga a cauda, e isso deixa marca.
- **Feito na 1.9, só em pesquisa** (`pesquisa/poema_contexto/RELATORIO.md`):
  - **Mudança ao plano:** em vez do corpus inteiro, o gerador tira os pares de metade das obras e o
    detetor mede na outra metade. Sem isso, o detetor estaria a ver os próprios pares do gerador.
  - **O detetor tinha um defeito:** as palavras raras não custavam nada. Foi corrigido com
    `--fortes`, sem mudar os números antigos.
  - **Resultado:** escolher cada palavra pela anterior, com pesos iguais no léxico, nunca fica acima
    do poema da 1.8 nos modelos de palavras (volta a volta, abaixo em 7 dos 9 casos e igual nos outros
    2). A 16 versos, em média: 14% no modelo antigo (1.8: 22%), 2% com custo das raras (6%), 8% para
    os dois lados (18%). Custa uns 4% mais versos.
  - **Falta** baixar o modelo antigo dos 10%. O que o apanha é haver palavras raras a menos, porque o
    léxico é de palavras comuns (como o aviso acima previa).
  - **Por decidir (teu):** mais variantes, ou um léxico maior com curadoria. Depois disso, o formato
    v6.
- **Fase 2, feita na 1.14** (`pesquisa/poema_contexto/RELATORIO.md`, "Fase 2"):
  - **A fase 1 tinha errado a causa:** a E2 já tinha as raras da poesia (9,3% dos passos, contra
    9,2%). O que a denunciava era a mistura: palavras de conteúdo a mais e pequenas a menos. Por
    isso não foi preciso um léxico maior.
  - **Moldes novos:** 325, com menos palavras de dados (2,81 por molde, contra 3,55) e mais palavras
    pequenas. "Este", "aquele" e "um" em 10% das vezes em vez de 30%, e o artigo cai antes do plural.
  - **Resultado, com 16 versos:** o modelo de pares passa de 22% para 1% em H2, e de 42% para 1% no
    corpus inteiro. Nos poemas inteiros, passa de 96% para 4%. Nenhum outro adversário sem a app passa
    dos 3% com 16 versos. Treinado com poemas da app, apanha uns 30% com 4 versos e 95% com 16.
  - **Custo:** uns 18% mais versos ("Chego às 8.": 138 em vez de 116).
  - **Na app:** `Cancioneiro2.kt`, o léxico e a tabela de pares gerados pelo `exportar_v6.py`, presos
    por SHA-256, com vetores do Python que o Kotlin lê. O v5 continua a abrir.
  - **Um senão:** o poema v6 lê-se linha a linha. Se uma app juntar dois versos na mesma linha, não
    abre. A ajuda avisa.

### 8. Repetir a revisão às cegas

- **O quê:** a conversa privada, o poema novo e o selo v5, que a primeira revisão não viu.
- **Precisa do teu OK**, porque é outra sessão a correr.
- **Com um modelo formal da conversa privada:** a análise de 2026 do Double Ratchet foi feita no
  ProVerif, e os modelos estão publicados. Modelar a conversa privada da mesma maneira (com a raiz
  do código e a Quinas como cifra ideal) é a revisão de fora mais barata do protocolo. Os três
  ataques que essa análise encontrou já têm teste aqui, e nenhum passa (`AUDITORIA.md`).
  **Feito a 26-12-2026:** ver `pesquisa/proverif/LEIA-ME.md`.

### 9. Pôr pessoas a ler

- **Porquê:** o detetor não mede olhos humanos, e é para eles que o poema foi feito.
- **Um teste barato:**
  - 10 poemas verdadeiros e 10 da app, misturados e sem título de autor;
  - dados a umas cinco pessoas, que dizem quais acham falsos.
- **O kit está pronto, na 1.14** (`pesquisa/leitura/`, com o `LEIA-ME.md`):
  - `kit.pdf` para imprimir e `kit.html` para o telemóvel: 20 trechos de 8 a 16 versos, e uma folha
    onde se marca V ou P, a certeza (1 a 3), se já conhecia o poema, e porquê;
  - os da app vêm de 30 poemas v6 escritos pelo caminho da app (`AmostrasPoemaTest`);
  - os verdadeiros vêm do corpus, um por obra e dois por autor, sem grafia antiga nem erros da
    digitalização (a lista das regras está no `kit.py`; cada uma entrou depois de ler as amostras);
  - `analisar.py` dá os acertos, o d′ de cada pessoa, o p do teste binomial e o que as pessoas
    escreveram nos trechos da app que apanharam. As respostas sobre um poema verdadeiro que a pessoa
    já conhecia ficam fora das contas.
  - **Falta:** dá-lo às pessoas. Com 5 (100 respostas), só se vê diferença do acaso a partir de 59
    acertos.

### 10. Regra nova: não acrescentar formatos

Cada formato publicado tem de abrir para sempre. A partir da 1.8, um formato novo só entra se
substituir um que se escreve (como o 7 substituiria o poema da 1.8).

### 11. A Quinas contra as ferramentas de 2026

- **O problema:** a Quinas foi atacada com diferenciais escolhidos à mão, cubos, integral e
  rotacional. Hoje as cifras deste tipo (somas, rotações e ou-exclusivos) atacam-se com:
  - procura automática de trilhos diferenciais e lineares (resolvedores SAT, SMT e MILP:
    CryptoSMT, CASCADA, ArxPy);
  - distinguidores com redes neuronais (Gohr, 2019), que no Speck viram mais voltas do que os
    métodos clássicos.
- **O modo já é conhecido** (duplex com chave, como o Ascon, com provas). O que é inventado é a
  permutação, e é aí que os ataques vão.
- **Como:** em Python, na pesquisa (`pesquisa/cifras/`), com o protótipo que já existe. A medida é
  quantas voltas caem, e a margem que sobra das 21.
- **Não muda a app.** Se encontrar um defeito, a resposta é uma Quinas v2, e a v1 continua a abrir.
  Entretanto o ChaCha20 e o HMAC continuam por fora.
- **Feito (dezembro de 2026):** `pesquisa/cifras/FERRAMENTAS_2026.md`.
  - Caem 3 voltas das 21, com ou sem chave relacionada: o SAT escolhe a entrada, e a
    diferencial-linear vê um desvio de 2^-3.
  - A 4.ª volta aguentou tudo o que se tentou.
  - A margem passa de 10× para 7× sem chave relacionada.
  - Não há defeito que peça uma v2. As voltas B (só colunas) são as fracas, se um dia houver uma.

### 12. Um prazo para as chaves saltadas

- **O problema:** a conversa privada guarda até 200 chaves de mensagens saltadas, sem data. Quem
  atrasar uma mensagem de propósito e depois apreender o telemóvel encontra a chave dela.
- **A ideia:** é a recomendação da especificação do Double Ratchet. Cada chave saltada guarda a data,
  e apaga-se ao fim de um prazo.
- **O que custa:** uma mensagem que chegue depois do prazo já não abre. O estado guardado muda de
  versão, e a versão antiga continua a ler-se. Não é um formato de mensagem.
- **Decisão (22-12-2026): 7 dias.** Feito na 1.9. A limpeza corre ao abrir uma mensagem, ao ler e
  ao guardar o estado, e ao abrir a app. Os estados da 1.8 passam ao formato novo na primeira
  leitura, e o prazo conta daí. Limite escrito: quem atrasar o relógio do telemóvel estica o prazo,
  mas uma data no futuro passa logo a "agora".

### 13, 14 e 15. Chaves de fora: o email repetido, o CERT.PT e a validade

Pedidos teus de 22-12-2026. Tocam na parte do PGP e do email, que estava fechada; entram no fim da
lista, a teu pedido.

**O que já se sabe (pesquisa de 22-12-2026):**
- **O CERT.PT não criou uma chave nova: prolongou a mesma.** Impressão digital
  `B83E AA3C F80B 25C8 7C65 184E 3AC9 DECE A0F7 ACFB`, RSA de 4096 bits, de 2015.
  - A renovação foi assinada a 18-11-2026, e a chave vale até 17-11-2031. Faz isto de dois em dois
    anos desde 2018.
  - As 8 assinaturas da própria chave conferem (GnuPG).
  - A cópia de 2024 acabava a 18-11-2026: é essa a "extinta".
  - A impressão digital e a validade até 2031 conferem com o diretório Trusted Introducer (a rede
    europeia de CERTs, lido a 22-12-2026). Segundo a pesquisa, a página RFC 2350 do CNCS dá a mesma
    impressão digital; o site do CNCS não abriu daqui, por isso confirma lá no navegador.
- **A app já aceita a renovação.** Importar a chave nova por cima da antiga junta as assinaturas
  (`Vault.importContacts` faz `mergeCertificate`).
- **A app não tem Internet, de propósito.** O `tools/auditar-apk.sh` confirma isso em cada versão. É
  a garantia mais forte da app: mesmo com uma biblioteca comprometida, nada sai pela rede.

**O que dá para fazer sem Internet** (recomendado):

13. **Email repetido ao criar uma chave.**
    - Na própria app: avisar se o email já está numa chave tua ou num contacto. Sem rede; é simples.
    - Nos diretórios públicos: um botão "Procurar no keys.openpgp.org", que abre o navegador nessa
      pesquisa. Este diretório só mostra emails confirmados pelo dono.
    - O pedido revela o email ao diretório, por isso só acontece quando se carrega no botão.
14. **CERT.PT de origem.** A app traz a chave pública do CERT.PT, com a impressão digital fixa no
    código, e o email `cert@cert.pt`:
    - um contacto pronto, sem ser preciso importar;
    - o email do CERT.PT já escrito em "Enviar por email…" e no exemplo de "Assinar e verificar";
    - cada versão da app traz a cópia mais recente da chave.
15. **"A chave ainda é válida?"** em cada contacto, com o CERT.PT incluído.
    - Sem rede, a app já sabe as datas: mostra "válida até…", "expirou a…" ou "revogada", e avisa
      um mês antes de acabar.
    - Para atualizar, o botão abre o navegador no keys.openpgp.org, já na chave certa (pela
      impressão digital). O `.asc` descarregado abre-se com a app.
    - **A app só aceita a atualização se a impressão digital for a mesma.** Assim, uma atualização
      só pode prolongar ou revogar a chave, e nunca trocá-la por outra.
    - **Se o CERT.PT um dia mudar de chave** (impressão digital nova), a app não a aceita sozinha. É
      preciso a chave nova vir assinada pela antiga, ou confirmar a impressão digital no site do
      CNCS. Também pode vir numa versão nova da app.

**A alternativa, com Internet:** a app ia ao keys.openpgp.org (ou ao diretório do próprio domínio,
WKD) e atualizava sozinha. O que custa:
- perde a garantia de não ter rede;
- cada verificação diz ao servidor que chaves tens;
- uma troca de chave automática é o ataque clássico de substituição de chaves.

**Decisão (22-12-2026): sem Internet** ("não ter ligação à Internet é o melhor"). O navegador faz a
parte da rede, e a app continua sem a permissão de Internet.

**Feito na 1.10 (23-12-2026).** Ver a secção 1.10 do `AUDITORIA.md`. Onde ficou diferente do plano
acima, e porquê:
- **O CERT.PT entra com a tua primeira chave, e não na instalação.** A primeira versão punha-o logo
  ao abrir a app, e a suite apanhou dois conflitos com defesas antigas: depois do PIN de pânico, o
  armazenamento tem de ficar vazio, e nas preferências do Android só pode ficar "welcomed". Agora a
  marca fica dentro do cofre, e um cofre sem chaves tuas não recebe nada. Se o apagares, não volta;
  depois de restaurar um backup noutro telemóvel, volta uma vez (a marca não vai no backup, como as
  outras preferências).
- **O email do CERT.PT** vai escrito em "Enviar por email…" quando a mensagem encriptada é para
  ele. Um poema ou um código para o CERT.PT é recusado, porque ele não tem a app. Em "Assinar e
  verificar" ficou tudo como estava (o plano punha lá o email do CERT.PT): é a parte do email, e
  mexi o mínimo. Fica por fazer, se quiseres.
- **Para confirmar a impressão digital**, o cartão do CERT.PT tem "Ver no Trusted Introducer…" (a
  página dele no diretório, conferida a 22 e 23-12-2026). O site do CNCS continua sem abrir daqui.
- **Uma chave que diga ser do CERT.PT sem ser a fixada** dá um aviso ao importar e fica a vermelho
  no cartão e ao verificar. Pode ser falsa, ou o CERT.PT pode ter mudado de chave: confirma-se por fora, e a versão
  seguinte da app traz a nova.
- **O aviso do email repetido também aparece ao importar** uma chave com o email de outro contacto
  ou de uma chave tua (a mesma defesa em todos os caminhos).
- **Um defeito encontrado pelo caminho:** a validade mostrada só contava a chave principal. Uma chave
  cuja subchave de encriptação acabou, ou foi revogada sozinha, aparecia como "Válida até…" (e, em
  Escrever, como "expirada"). O teste que o prova falhou antes da correção
  (`pesquisa/chaves_de_fora/defeito-antes.txt`).
- **Ao reler o código como um atacante, antes de sair:** a chave falsa escapava ao aviso com o
  email escrito de outra maneira (em duas rondas: primeiro sinais, aspas e largura total; depois
  invisíveis que não são de formatação, um emoji e um sinal raro colado), e um texto com marcas
  combinantes alternadas prendia a leitura: no cartão e, desde a 1.2, também ao ler um poema ou
  uma prosa recebidos. Provas em `pesquisa/chaves_de_fora/defeito-antes-2.txt` e
  `defeito-antes-3.txt`.

### 16. Passar a chave pública por NFC (pedido teu; feito na 1.11)

Pergunta de 22-12-2026: dá para passar a chave pública de um telemóvel para outro por NFC? Dá.

- **O Android Beam já não existe:** foi descontinuado no Android 10 e retirado no Android 14 (API
  34). Não serve.
- **O caminho que resta:** um telemóvel faz de cartão (Host Card Emulation, `HostApduService`) e o
  outro lê-o como leitor (`enableReaderMode` com `IsoDep`), com comandos APDU:
  - o "cartão" só responde com o ecrã "Partilhar por NFC" aberto e com o telemóvel
    desbloqueado (`requireDeviceUnlock`);
  - um identificador de aplicação (AID) privado, que começa por F0;
  - o alcance é de uns 4 cm;
  - só precisa da permissão de NFC, não da de Internet: a garantia de não ter rede fica. O NFC fica
    opcional no manifesto (`required="false"`), para a app instalar em telemóveis sem NFC.
- **Um toque para cada sentido (corrigido na 1.11).** Escrevi aqui "nos dois sentidos com um toque",
  e está errado: um telemóvel em modo de leitor deixa de poder fazer de cartão (a documentação do
  `enableReaderMode` diz que o controlador de NFC passa a ser só leitor e desliga a emulação de
  cartão). Para trocarem as chaves são dois toques, com os papéis trocados. Erro meu, apanhado ao
  confirmar o desenho na documentação, antes de escrever código.
- **O que se ganha:** uma chave RSA passa num toque, em vez de vários QR.
- **O que não muda:** a chave recebida entra pelo caminho de importar que já existe (com os limites
  de tamanho e a limpeza da chave), e a impressão digital continua a confirmar-se com a pessoa à
  frente. O NFC só transporta: não prova de quem é a chave.
- **Riscos a testar:** um leitor escondido perto (só com o ecrã aberto, a 4 cm), um "cartão" com uma
  chave trocada (por isso a impressão digital), e entradas hostis nos APDU (limites e fuzz).
- **Como ficou na 1.11** (pormenores e provas em AUDITORIA.md, "1.11: a chave pública por NFC"):
  - o serviço vem desligado no manifesto e a app só o liga com o ecrã "Partilhar por NFC" aberto;
    fechar, voltar atrás ou sair da app desligam-no, e abrir a app desliga um que tenha ficado
    ligado de uma queda;
  - só o sistema se pode ligar a ele (`BIND_NFC_SERVICE`), e só com o telemóvel desbloqueado e o
    ecrã ligado; sem partilha aberta responde `6A 82` a tudo, como um AID que ninguém registou;
  - o AID é `F0CA9FC9956691` (privado, 7 bytes ao acaso); a chave vai em partes de 240 bytes, com
    a versão, o tamanho e o SHA-256 à frente;
  - o leitor desconfia do cartão: aceita no máximo o mesmo que o QR (44 000 bytes), sabe antes de
    começar quantos pedidos vai fazer, recusa partes do tamanho errado, confere o SHA-256 e
    desiste ao fim de 20 s;
  - a chave lida entra pelo caminho do QR, com os mesmos avisos (chave que diz ser do CERT.PT,
    email repetido) e por verificar.
- **Fontes:** Android Beam (en.wikipedia.org/wiki/Android_Beam); remoções da API 34
  (developer.android.com/sdk/api_diff/34/changes/alldiffs_index_removals); Host Card Emulation
  (developer.android.com/develop/connectivity/nfc/hce); um exemplo de HCE com leitor
  (github.com/grundid/host-card-emulation-sample).

### 17. Um disfarce de conversa com quem recebe (feito na 1.12)

**Na app (1.12.0), a teu pedido de 24-12-2026:** "Disfarçado: conversa" (`Cavaqueira.kt`, selo v6 no
`Disguise.kt`).
- **A gramática** vem de `pesquisa/conversa_disfarce/gramatica_app.py`. É a do protótipo da fase 1,
  com três temas novos (futebol, política, trabalho) e a primeira pessoa sem género; exporta-se para
  `CavaqueiraGramatica.kt` com `--exportar`. A gramática não é o formato: pode mudar entre versões
  sem estragar as conversas já enviadas, porque a leitura vai pelo hash de cada frase.
- **O formato (selo v6) não muda mais:** nonce(12) || etiqueta(4) || ChaCha20(tamanho(2) || Moldura),
  dentro da Quinas quando há código, com 10 bits por frase (8 de reserva).
- **A resposta** traz o tema e a pergunta da mensagem recebida (`cavaqueira/<tema>/<p>`), e começa
  por eles.
- **As personagens** saem do código secreto, ou das duas chaves quando não há código: as mesmas nos
  dois telemóveis.
- **Na escrita, frases curtas primeiro** (até 9 palavras): a conversa ficou cerca de 20% mais curta.
- **Medido no computador** ("Chego às 8.", assinada): cerca de 2600 palavras e 3 s. Compacta: cerca de
  1100 palavras. Na conversa privada: cerca de 800 palavras.
- **Partilhar uma chave pública não oferece a conversa:** dava milhares de palavras, escritas no fio
  da interface.
- **Testes:** só a ida e volta (`CavaqueiraTest`); a bateria de ataques e as mutações ficam para
  quando disseres.

**A proposta, tal como estava antes:**

Pergunta de 23-12-2026: o poema não devia ser o único disfarce. Devia haver um de conversa com a
pessoa de destino? A pesquisa está em `pesquisa/conversa_disfarce/PESQUISA.md`, e as contas saem de
um script (`contas.py`, na mesma pasta).

- **A ideia faz sentido:** conversar todos os dias é normal, e mandar poemas todos os dias não é.
- **O obstáculo é o tamanho:**
  - "Chego às 8." na conversa privada ocupa 96 bytes, e só 12 são texto;
  - em conversa natural (1 a 3 bits por palavra), dá 256 a 768 palavras;
  - uma mensagem de WhatsApp tem, em média, 5,2 a 6,5 palavras.
- **A conversa da 1.6 caiu por três razões:** o tamanho (levava o PGP por dentro), não segurava o fio
  (48 pessoas numa mensagem) e usava palavras que hoje são proibidas (dias, horas, convites).
- **Proposta:**
  - **A.** Uma conversa privada compacta: "Chego às 8." com 22 a 56 bytes, conforme a catraca anda.
    É uma cifra nova, e discute-se antes de fazer.
  - **B.** Ler sem saber como foi escrito: um hash com chave por frase (Hopper, Langford e von Ahn,
    2002). O formato fica pequeno e fixo, e o gerador pode melhorar sem formatos novos.
  - **C.** Um gerador com as mesmas pessoas, os mesmos temas e o mesmo estilo em cada contacto, e
    respostas que seguem o fio.
  - **D.** À parte, senhas combinadas: frases normais com um significado combinado, sem cifra.
- **Mesmo assim, cada mensagem secreta fica uma mensagem comprida:** 60 a 180 palavras na compacta,
  quando a catraca não anda. Uma mensagem de tamanho normal não chega sequer para a etiqueta.
- **Medir primeiro, em Python,** como no ponto 7. Só entra na app se ganhar, e com o teu OK.
- **Por decidir (teu):**
  - um segundo disfarce, que seria uma exceção ao ponto 10;
  - a cifra compacta, e quando anda a catraca;
  - a leitura por hash, ou como o poema;
  - o contexto do par: nomes verdadeiros, ou só sorteados;
  - o corpus para medir;
  - as senhas combinadas.
- **Fase 1, feita a 24-12-2026, em Python** (`pesquisa/conversa_disfarce/FASE1.md`):
  - **a leitura por hash (B) funciona:** todas as mensagens fazem a ida e volta, mesmo com os prefixos
    do WhatsApp e do Telegram, as respostas do outro pelo meio, tudo em maiúsculas ou sem acentos;
  - **o fio (C) funciona quase sempre:** 88% das respostas começam pelo tema que veio (as falhas vêm
    de quem responde ler mal o tema), e todas as perguntas têm resposta primeiro;
  - **contra quem não tem a app,** o protótipo é bem mais difícil de apanhar do que a conversa da 1.6.
    O modelo de letras passa de 41% para 0% das mensagens inteiras, e o detetor de pares fica em 0%
    (a meta era ficar abaixo de 10%);
  - **mas quem tem a app apanha-o sempre,** como o poema, e "Chego às 8." precisa de 213 palavras em
    média (a meta era de 60 a 90);
  - **k = 10 é o ponto certo.** A saúde, a rua e os animais são pequenos demais;
  - **o corpus foi um remedeio:** legendas em português europeu. A decisão 5 continua tua.
- **Como são as conversas verdadeiras, e os temas** (pedido de 24-12-2026,
  `pesquisa/conversa_disfarce/CONVERSAS_REAIS.md`):
  - uma conversa longa é feita de muitas voltas curtas (5 a 14 palavras por mensagem), e não de um
    texto comprido;
  - há três saídas para o tamanho: assumir mensagens compridas, repartir por várias voltas, ou um
    gerador neural;
  - o futebol entra, com cuidado (sem resultados, sem "marcar", sem nomes de jogadores). A política
    não a aconselho.

### 18. Pesquisa de 24-12-2026: apps parecidas e segurança (propostas; precisam do teu OK)

Pedido teu: pesquisar se há uma app parecida, e PGP, funcionalidades, segurança, cifras e encriptação,
"para tornarmos esta app segura o máximo que for possível". Está em `pesquisa/APPS_E_SEGURANCA.md`, e
continua o `ESTADO_DA_ARTE.md` sem o repetir.

- **Há uma app parecida com o disfarce:** a StegPony (F-Droid, 23-12-2026). Esconde em fotos ou em
  texto, sem rede, com uma mensagem isco e uma nota de detetabilidade. É do autor da PGPony. Nenhuma
  das duas tem auditoria, e nenhuma junta o que esta junta.
- **As propostas, por ordem:**
  1. os casos do gpg.fail como testes do "Verificar", e a verificação de que o texto verificado é o
     texto visível. É robustez, mas é código do PGP. **Feito na 1.13:** 11 casos em `GpgFailTest`; o
     "Verificar" recusa quando o texto que se vê não é o que a assinatura cobre, avisa quando o texto
     fala de assinaturas, e os nomes de ficheiro ficam sem pastas;
  2. esconder o texto em claro quando a app deixa de estar à frente (o ataque Pixnapping). **Feito na
     1.12:** a janela fica tapada por uma cortina com o nome da app, e os diálogos abertos ficam
     escondidos até a app voltar à frente (`Cortina`, no `Ui.kt`). Na 1.13, no Android 15 ou mais
     recente, só destapa quando a app volta a ser a de cima (a correção da Guardsquare de 28-10-2025);
  3. backup v2 com Argon2id, ou com scrypt e N = 2^17 (hoje é N = 2^15, abaixo do mínimo da OWASP).
     É um formato novo de backup, e os antigos continuam a abrir. **Feito na 1.13:** Argon2id com
     64 MiB, 3 passagens e 1 via, e os parâmetros autenticados no cabeçalho (`BackupV2Test`);
  4. uma nota honesta de quão detetável é o disfarce, no ecrã onde se escreve. **Feito na 1.13:**
     depois de encriptar, com os números do `pesquisa/detetor/RELATORIO.md` e da secção 5 do
     `pesquisa/conversa_disfarce/FASE1.md`;
  5. uma mensagem isco no disfarce, a discutir primeiro. **Feito na 1.13:** a verdadeira fecha com o
     código secreto e o isco com a chave da app, no mesmo texto (dois blocos no código, dois poemas,
     ou uma conversa em que a segunda mensagem muda de assunto); o leitor tenta os códigos primeiro.
     Junta-se o PIN de isco: abre a app numa camada só em memória, sem códigos, conversas privadas,
     notas nem os outros PINs (`DecoyTest`). Limite: quem tiver a app e olhar com atenção vê que o
     texto tem mais do que o isco precisa;
  6. chaves de hardware (YubiKey ou Nitrokey por NFC). Mexe no PGP. **Não feito:** pediste para não
     mexer no PGP, e precisa de uma chave física para testar. Fica à espera da tua decisão;
  7. PGP pós-quântico: esperar. **Não feito:** mexe no PGP, e a especificação e as bibliotecas ainda
     não estão prontas (secção 3.2 da pesquisa).

### 19. Da tua conversa com o Gemini (26-12-2026; feito na 1.15)

O que se aproveita da conversa são duas ideias tuas e um aviso que ele deu de passagem. O resto do
que ele recomenda já está na app. Deste o OK a 26-12-2026 e escolheste o adb para os telemóveis da família.

**O que ficou feito:**

- **"Ver aqui"** (`app/Visor.kt`): fotografias, texto e PDF, até 32 MB, só em memória. O `PdfRenderer` lê de um
  ficheiro que só existe em memória (`memfd`). As fotografias e os PDF abrem-se num processo isolado do
  Android. Experimentado num Android 14 (`ProvasNoTelemovel`).
- **O que está aberto sai do ecrã** ao fim de 5 minutos sem toques, ou 30 segundos, ou 1 minuto, ou só fora da
  app. O que estás a escrever fica.
- **Prazo na conversa privada:** 1 hora, 6 horas, 1 dia ou 7 dias. Não foi preciso um formato novo inteiro: um
  bit no byte da versão, e as mensagens sem prazo ficam iguais byte a byte.
- **Instalar por adb:** `INSTALAR_ADB.md`.

**Ideia que sobrou, à espera do teu OK:** a app avisar quando a depuração USB está ligada. Um PC autorizado lê o
texto que estiver no ecrã, e é fácil esquecer de a desligar depois de instalar.

**O que tinha proposto:**

1. **Ver ficheiros dentro da app (ideia tua).** Na 1.14, "Desencriptar um ficheiro ou fotografia…"
   guarda o resultado onde escolheres, fora da app. A proposta é um "Ver aqui": desencripta para a
   memória e mostra fotografias, texto e PDF no ecrã da app, que já bloqueia capturas, sem escrever
   nada em claro. Usa a função de desencriptar que já existe e não mexe no PGP. O PDF abria-se num
   processo isolado, sem acesso ao cofre, porque um PDF de fora pode trazer um ataque. Por confirmar:
   o `PdfRenderer` do Android a ler da memória. Limites: outra câmara apontada ao ecrã, um telemóvel
   comprometido, e o tamanho do ficheiro.
2. **Mensagens que morrem (o teu "kill switch").** Na conversa privada, a chave de cada mensagem já
   se apaga ao abrir. Faltam dois prazos:
   - o texto aberto apagar-se do ecrã ao fim de um tempo, mesmo com a app à frente (hoje só depois de
     5 minutos fora da app);
   - quem escreve marcar até quando a mensagem abre. É uma versão nova da mensagem, porque os
     formatos lançados não mudam, e depende do relógio do telemóvel.

   No PGP não dá: a chave do destinatário abre sempre a mensagem.
3. **Instalar nos telemóveis da família em 2027.** A verificação de programadores da Google começa a
   chegar ao mundo todo em janeiro de 2027, por fases, e abrange todas as formas de instalar
   ([heise, 23-11-2026](https://www.heise.de/en/news/Starting-January-2027-Google-expands-Android-developer-verification-worldwide-11534186.html)).
   Não encontrei a data de Portugal. Uma app não registada continua a instalar-se por duas vias:
   - **o "fluxo avançado" em cada telemóvel:** liga-se uma vez nas opções de programador, com um
     reinício e 24 horas de espera, por 7 dias ou para sempre. Sem ele, as atualizações também falham
     ([perguntas frequentes da Google](https://developer.android.com/developer-verification/guides/faq));
   - **uma conta de distribuição limitada tua:** grátis, sem documento de identificação, até 50
     telemóveis que aceitem por QR ou ligação. Pede conta Google com verificação em dois passos, um
     perfil de pagamentos (nome e morada) e um email
     ([página da Google](https://developer.android.com/developer-verification/guides/limited-distribution)).

   Instalar por cabo, com o `adb`, continua livre. É uma escolha tua; não muda nada no código.

Porquê esta ordem:
- O 6 fechava o maior limite do que é novo (feito na 1.9, negável).
- O 12 era pequeno e fechava uma recomendação da especificação (feito na 1.9, 7 dias).
- O 7 é o maior e o mais incerto, por isso vem depois e só com medida.
- O 11 está feito.
- O 8 e o 9 podem ir em qualquer altura.
- O 13, o 14 e o 15 ficam no fim, como pediste. Sem Internet, são pequenos.
- O 16 (NFC) vem depois deles: é o único que acrescenta uma permissão nova (a de NFC). Feito na
  1.11.
- O 17 (conversa) precisa de uma cifra nova e de medida, por isso vem depois de decidires. Pode
  andar junto com o 7, porque os dois mexem no gerador.
- O 18 são propostas novas. As duas primeiras são pequenas e podem ir em qualquer altura. As outras
  mexem em formatos ou no PGP, e esperam pela tua decisão.
- O 19 são ideias tuas da conversa com o Gemini. Feitas na 1.15, sem mexer no PGP.
- O 20 (Debian) vem a seguir, se quiseres a app: o núcleo já corre em Linux, falta o cofre no disco e a janela.

## O que a pesquisa de dezembro mudou

Resumo de `pesquisa/ESTADO_DA_ARTE.md`:

- **Confirmado:**
  - a BouncyCastle 1.87 e a PGPainless 1.7.8 são as versões certas, já com as correções dos CVE
    de 2026;
  - as defesas do Android são as recomendadas contra o spyware que lê o ecrã;
  - a verificação das dependências já existe.
- **Testado:** os três ataques de 2026 ao Double Ratchet não passam na conversa privada. Há agora um
  teste para cada um, confirmado por mutação (`AUDITORIA.md`).
- **Mudou o plano:**
  - o ponto 6 fica sem assinaturas;
  - o ponto 7 só com aritmética inteira;
  - entram os pontos 11 e 12;
  - o ponto 8 ganha um modelo formal.
- **Pós-quântico:**
  - as camadas do código já resistem;
  - o PGP não resiste, e não se mexe: era mexer no PGP, e o PGP pós-quântico está partido em dois
    formatos incompatíveis;
  - na conversa privada, o ML-KEM não cabe num poema.
- **Posto de lado:** ver "Cortado".

## Vulnerabilidades e o que fazer

| O que se encontrou | O que fazer |
|---|---|
| Quem conhece a app reconhece todos os disfarces (40 de 40, `Ataques16Test`; 100% dos trechos do poema da 1.8) | Com moldes não tem cura: menos texto (a conversa privada dá 33 versos em vez de 57), e não prometer mais do que isto. Tornar o repositório privado também ajuda, porque a app não está em lojas e quem não tem o APK não tem as listas. É de graça, mas não se pode contar com isso |
| Sem código secreto, quem tem a app tira o disfarce e vê que é PGP | Feito na 1.7: frase sorteada pela app, e o código ligado por omissão quando existe |
| Frases fracas caem: "benfica1904" à 6.ª tentativa | Feito na 1.7: frase sorteada, e um aviso quando a frase escrita é fraca. Uma frase fraca aceite depois do aviso continua fraca |
| O tamanho do disfarce denuncia o tamanho da mensagem | Feito na 1.8: no poema e na conversa privada, o tamanho vai aos degraus. O código continua a mostrá-lo |
| Texto acrescentado no fim abre na mesma | Feito na 1.8: no poema novo o comprimento vai cifrado, e o que vem depois não conta |
| Uma mensagem reenviada abre outra vez | Feito na 1.8 para a conversa privada: cada mensagem abre uma vez. No PGP continua |
| Palavras de duplo sentido nos formatos antigos | Os antigos já não se escrevem; o poema da 1.8 não tem nenhuma, e o teste olha para o léxico inteiro |
| Entradas sem limite prendiam a app (achados 2, 3 e 7 da `AUDITORIA.md`) | Cada formato novo nasce com limites e um teste de tempo (a conversa privada e o leitor do poema também) |
| A Quinas só foi atacada por quem a fez | A revisão às cegas atacou-a e ela aguentou. Ainda não é uma análise independente |
| Um modelo de pares de palavras apanha 96% das mensagens inteiras no poema da 1.8 | Feito na 1.14 (ponto 7): o poema v6 fica em 4% das mensagens inteiras e 1% dos trechos de 16 versos. Quem tem exemplos dos poemas da app ainda os reconhece |
| Na conversa privada, quem tem o código lê até à primeira resposta e faz-se passar | Ponto 6 |
| A conversa privada e o poema novo não foram revistos por mais ninguém | Ponto 8 |
| Os três ataques de 2026 ao Double Ratchet | Testados: nenhum passa, e há um teste para cada um (`AUDITORIA.md`) |
| As chaves saltadas da conversa privada não têm prazo | Ponto 12 |
| A Quinas não tinha sido atacada com as ferramentas automáticas de hoje | Feito (ponto 11): caem 3 das 21 voltas, margem de 7× |
| A cópia antiga da chave do CERT.PT expirou a 18-11-2026 | Feito na 1.10: a app traz a cópia prolongada até 17-11-2031 (ponto 14), e "Ainda é válida?" importa as seguintes (ponto 15) |
| A validade mostrada só contava a chave principal (encontrado na 1.10) | Feito na 1.10: conta a subchave de encriptação, no cartão, no aviso ao abrir e em Escrever |
| Uma chave falsa do CERT.PT escapava ao aviso com o email escrito de outra maneira (encontrado na 1.10, antes de sair) | Feito na 1.10: o email lê-se como se vê no ecrã, em tempo linear |
| Numa segunda releitura, ainda escapavam ao aviso os invisíveis que não são de formatação, um carater de controlo, um emoji e um sinal raro colado (1.10, antes de sair) | Feito na 1.10: tiram-se os carateres que o Unicode manda não desenhar e os de controlo, lidos também como espaço |
| Um texto com marcas combinantes alternadas prendia a leitura do poema e da prosa: mais de meia hora com 1 MiB (desde a 1.2; encontrado na 1.10) | Feito na 1.10: normalização segura (UAX #15), linear; as palavras lidas não mudam |
| Um nome com controlos de direção (U+202E) pode aparecer trocado no ecrã, em toda a app: "\u202Etp.trec@trec" pode mostrar-se como "cert@cert.pt" | Por fazer: mostrar os nomes sem esses controlos, ou avisar quando os tiverem. Mexe em todos os ecrãs que mostram nomes; precisa do teu OK. Até lá, a impressão digital é o que protege |
| O PGP não resiste a um computador quântico | Esperar: não se mexe no PGP, e o PGP pós-quântico está partido em dois formatos. As camadas do código já resistem |

## Parado: menu de email

- **Porquê parado:** o pedido foi não mexer na parte de enviar emails. O que já existe fica como
  está: "Enviar por email…" e assinar para o CERT.
- **Se um dia avançar:**
  - a parte de receber não mexe no envio: abrir anexos "encrypted.asc" de PGP/MIME e mostrar o
    texto e os anexos que vêm lá dentro;
  - enviar PGP/MIME "a sério" não dá: as apps de email do Android não deixam outra app montá-lo, e a
    app não tem Internet, de propósito;
  - antes de começar, ver como o CERT assina: um anexo "signature.asc" é PGP/MIME, e "BEGIN PGP
    SIGNED MESSAGE" no texto é inline;
  - com ele vem o fuzzing de anexos e MIME maliciosos.

## Cortado

- **Esteganografia em imagem.** Ninguém a pediu, e ler imagens de fora passa por código nativo, que
  a app evita de propósito. O modelo de ameaça (secção 6) guarda a regra para o caso de um dia se
  fazer: descodificar as imagens num processo isolado.
- **Rodar algoritmos.** É mais código e mais sítios onde errar, sem mudar nada no texto. Rodar
  chaves, sim (ponto 4).
- **Trocar o PGP por uma cifra própria.** O PGP e o email ficam como estão. A Quinas existe (ver
  `CIFRA_QUINAS.md`), mas só por dentro do ChaCha20: nunca sozinha.
- **Da pesquisa de dezembro** (as razões estão em `pesquisa/ESTADO_DA_ARTE.md`):
  - **honey encryption** (uma chave errada dá uma mensagem falsa plausível): não serve com etiquetas
    nem com PGP por dentro, porque quem experimenta códigos reconhece o PGP;
  - **ML-KEM na conversa privada:** mais de 1 KB por mensagem, o que num poema dava milhares de
    palavras. A raiz do código já resiste;
  - **PGP pós-quântico, por agora:** era mexer no PGP, e a RFC 9980 e o GnuPG não se entendem;
  - **caracteres invisíveis** (como o Oversec): apagam-se ao copiar e detetam-se com uma linha de
    código;
  - **PAKE para combinar o código à distância:** o código combina-se em pessoa. Fica anotado para o
    dia em que se quiser combinar por telefone.

## Regras que continuam

- Cada defesa nova tem um teste que falha sem ela, confirmado por mutação. Foram apanhadas:
  - na 1.6, 11 de 11;
  - na 1.7, 16 de 16;
  - na 1.8, 31 de 32 (a que sobrou é equivalente);
  - depois da 1.8, nos testes dos ataques de 2026, 4 de 4;
  - na 1.9, 26 de 27 (a que sobrou é equivalente), cada uma pelo teste que lhe estava destinado.

  Ver `AUDITORIA.md`.
- Um formato publicado nunca muda. As melhorias vão para formatos novos, e as mensagens antigas
  continuam a abrir.
- Nos formatos novos não entram números nem palavras de duplo sentido.
- Um formato novo só entra se substituir um que se escreve (ponto 10).
- O PGP e o envio de emails não se mexem.
- **O método do dono** (dos documentos SOS dele), adotado em todo o projeto desde a 1.9:
  - um achado só entra com um teste que prove o defeito ANTES da correção, e a prova fica guardada
    (como em `pesquisa/conversa_v2/`);
  - um ataque só conta com controlo negativo (sem a defesa, volta a passar: a mutação) e com
    controlo positivo (com o segredo certo, o mesmo cálculo abre: o instrumento está bom);
  - antes de acusar, confirma-se o instrumento; a suite passa toda antes e depois;
  - os limites ficam escritos no código, ao lado do que limitam ("isto deteta, não impede"), e os
    resultados negativos ficam registados como tal;
  - "o que NÃO foi auditado" é a parte mais importante de um relatório;
  - os números são contados por script ao gerar, não escritos à mão (por exemplo
    `tools/mutacoes_1_9.py`), e diz-se "funções de teste", não "testes";
  - um bloco de proveniência diz quem decidiu e quem escreveu;
  - barreiras: testes que impedem uma classe inteira de defeitos de voltar (por exemplo, todos os
    caminhos de começar uma conversa, ou os nomes que o armazenamento da app aceita);
  - "uma porta com fechadura ao lado de uma porta sem nada": cada caminho de entrada leva a mesma
    defesa;
  - as defesas cuja premissa mudou voltam a ser verificadas, e as correções próprias são relidas como
    um atacante as leria;
  - as entregas assinadas levam a assinatura à parte (.asc) e um guia que diz o passo que não se pode
    saltar (confirmar a impressão digital por outro meio), e o que a assinatura prova e não prova (não
    prova a data nem que o conteúdo está certo).

## Feito

- **Ponto 19 (1.15.0): ver ficheiros só na app, e mensagens que morrem.** Ver a secção 19.
- **Ponto 20, o plano (26-12-2026): `DEBIAN.md`**, com o que já dá para fazer no PC, o desenho da app para
  Linux, a memória que gasta e o que muda na segurança. O `tools/medir/` mede os mesmos trabalhos nos dois.
- **Ponto 8, primeira metade (26-12-2026): o modelo formal da conversa privada** no ProVerif
  (`pesquisa/proverif/`). Confirma os limites do `THREAT_MODEL.md`, e mostra que a falsificação com a
  chave roubada (KCI) fica pelo começo. Falta a revisão às cegas, que precisa do teu OK.
- **Pesquisa de 26-12-2026: para que nichos a app seria útil em Portugal**
  (`pesquisa/NICHOS_PORTUGAL.md`). Os seis com mais fundamento:
  - famílias contra a burla "Olá pai, olá mãe";
  - vítimas de violência com o telemóvel controlado;
  - parentes onde cortam a Internet ou bloqueiam apps;
  - jornalistas, advogados e denunciantes.

  Cada um com os números, o que a app resolve e os limites. Não muda nada na app.
- **Ponto 9 (1.14.0): o kit para pessoas lerem poemas.** Ver a secção 9 e o
  `pesquisa/leitura/LEIA-ME.md`. Falta dá-lo às pessoas.
- **Ponto 7, fase 2 (1.14.0): o poema v6.** Ver a secção 7 e a fase 2 do
  `pesquisa/poema_contexto/RELATORIO.md`. O modelo de pares passa de 22% para 1% com 16 versos (em
  H2), com uns 18% mais versos. O v5 continua a abrir.
- **Ponto 18, propostas 1, 3, 4 e 5 (1.13.0):** ver a secção 18.
- **Ponto 17 e ponto 18, proposta 2 (1.12.0):** o disfarce de conversa e o ecrã tapado fora da app.
  Ver as secções 17 e 18. Testes só de ida e volta; os outros ficam para depois.

- **Ponto 16 (1.11.0): a chave pública por NFC.** Ver a secção 16, e a secção da 1.11 no
  `AUDITORIA.md`.
  - **Um toque para cada sentido**, e não "nos dois sentidos com um toque", como eu tinha escrito.
  - **Só com o ecrã de partilha aberto:** o serviço vem desligado e só o sistema o pode chamar.
  - **O leitor desconfia do cartão,** e a chave lida entra pelo caminho do QR, por verificar.
  - **Não foi experimentado entre dois telemóveis verdadeiros.**
- **Pontos 13, 14 e 15 (1.10.0), sem Internet na app.** Ver a secção 13, 14 e 15, e a secção da 1.10
  no `AUDITORIA.md`.
  - **Email repetido:** aviso ao criar uma chave e ao importar; a pesquisa no keys.openpgp.org só
    pelo navegador, depois de um aviso.
  - **CERT.PT de origem:** a chave fixada no código, que entra com a primeira chave tua; o email já
    escrito; chaves falsas a vermelho.
  - **"Ainda é válida?":** a atualização só aceita a mesma impressão digital, e a validade conta com
    a subchave de encriptação (o defeito da 1.9 está provado).
- **Pontos 6 e 12 (1.9.0).** Ver as secções 6 e 12, e a secção da 1.9 no `AUDITORIA.md`.
  - **Conversa privada ligada às chaves PGP (versão 2):** o começo junta o código às subchaves
    Curve25519 das duas chaves PGP (Noise KKpsk0, negável), e depois segue o Double Ratchet. Quem só
    sabe o código já não lê nem se faz passar por ninguém. Com uma chave RSA, ou com um contacto ainda
    na 1.8, fica a versão 1. Os ataques da 1.8 foram provados primeiro, na 1.8, e deixam de passar.
  - **Chaves saltadas com prazo:** apagam-se ao fim de 7 dias.
  - **Seis defeitos do código novo** encontrados antes de sair (pelos testes e por releituras), e
    três defesas sem teste. Todos corrigidos, cada um com um teste.
  - **Mutações:** 26 de 27 apanhadas (a que sobrou é equivalente).
  - Com chaves Curve25519, as conversas novas são da versão 2, que a 1.8 não abre: é preciso
    atualizar os dois telemóveis (a versão 1 continua a abrir).
- **Ponto 7 começado (só pesquisa, nada mudou na app).** `pesquisa/poema_contexto/`: o detetor tinha
  um defeito (as palavras raras não custavam nada), corrigido sem mudar os números antigos; e um poema
  que escolhe cada palavra pela anterior já fica abaixo do da 1.8 em todos os modelos de palavras.
- **Ponto 11, a Quinas contra as ferramentas de 2026 (dezembro de 2026).**
  `pesquisa/cifras/FERRAMENTAS_2026.md`: caem 3 voltas das 21, e a 4.ª aguentou; margem de 7×.
- **Pesquisa do estado da arte (dezembro de 2026, depois da 1.8.0).** `pesquisa/ESTADO_DA_ARTE.md`:
  - projetos parecidos;
  - esconder texto em texto;
  - cifras;
  - pós-quântico;
  - Android;
  - qualidade.

  Com ela vieram três testes novos na conversa privada, um por cada ataque de 2026 ao Double
  Ratchet: nenhum passa, e as quatro mutações foram apanhadas.
- **Pontos 3, 4 e 5 (1.8.0).** Ver as secções 3, 4 e 5, e a secção da 1.8 no `AUDITORIA.md`.
  - **Poema novo (Cancioneiro):** dados só nas palavras de conteúdo, com rima, métrica, tema, título
    e desgarrada. O selo v5 esconde o tamanho. O léxico é gerado do protótipo em Python e fica preso
    por SHA-256.
  - **Conversa privada:** Double Ratchet a partir do código, com a Quinas por dentro. Cada mensagem
    abre uma vez, e o estado não vai no backup.
  - **Revisão às cegas:** oito correções (cinco problemas confirmados e três prováveis), e quatro
    afirmações da documentação acertadas.
  - **Ajuda reescrita** em todos os ecrãs.
- **Ponto 2: detetor (pesquisa).**
  - `pesquisa/detetor/`: corpus de poesia portuguesa (Gutenberg e Arquivo Pessoa), oito
    adversários que não conhecem a app, um classificador treinado e quem tem as listas.
  - Medido por número de versos, com validação por grupos de obras.
  - O poema da 1.7 é apanhado sempre no tamanho de uma mensagem (ver "2. Detetor").
- **Ponto 1 (1.7.0).**
  - Menu de escrita só com PGP normal, código e poema. Os outros formatos continuam a abrir, e quem
    os tinha escolhido passa a poema. O "Responder" usa o formato do contacto.
  - Código secreto ligado por omissão para o único destinatário com código; desligado, fica "0" para
    esse contacto.
  - Frase do código sorteada pela app: `CodeWords` (1024 palavras, 7 por frase, 70 bits), QR
    disfarçado com marca própria (`Qr.ofCode`/`Qr.readCode`) e aviso de frase fraca.
  - Testar um backup sem o restaurar (`Vault.inspectBackup`), e o mesmo ensaio ao gravar.
- **Mensagens mais curtas (1.6).** O estudo está em `pesquisa/TAMANHO.md`.
  - A Moldura tira os bytes fixos do PGP e repõe-nos do outro lado, byte a byte.
  - O nonce passou de 16 para 12 bytes.
  - Numa mensagem curta: de 404 para 366 bytes (normal) e de 181 para 159 (compacta).
  - Não se cortou a etiqueta de 4 bytes, nem o nonce abaixo de 12, nem nada do PGP por dentro.
- **Conversa com "Responder" que segue o fio (1.6).** A mensagem acaba numa pergunta, num convite,
  num pedido ou numa notícia, sorteados por igual, e a resposta começa por uma frase que responde a
  essa última. Foi atacada na bateria da 1.6 (`Ataques16Test`, ver `AUDITORIA.md`). Na revisão dos
  disfarces saiu do menu de escrita; a ideia do "Responder" passa para o poema novo.
- **Cifra própria (1.5).** A Quinas, por dentro do disfarce com código secreto (`CIFRA_QUINAS.md`).
