# Ideias para o Reczi cypher

O plano de trabalho, repensado depois da 1.6.0 (dezembro de 2026) e outra vez depois de uma revisão
dos disfarces. O ponto 1 saiu na 1.7.0 e o ponto 2 está na pesquisa. O que já está feito está no `README.md`; os limites, no
`THREAT_MODEL.md`. Este ficheiro é a memória do plano: quem pegar no projeto noutra sessão começa por
aqui.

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
1. Feito na 1.7.0 (ver "Feito"):
   - menu de escrita só com Poema, Código e PGP normal;
   - código secreto ligado por omissão;
   - testar um backup sem o restaurar;
   - frase do código gerada pela app.
2. Feito: o detetor mediu o poema atual contra poesia portuguesa verdadeira (ver "Feito" e
   `pesquisa/detetor/RELATORIO.md`).
3. Poema novo: protótipo em Python medido com o detetor; depois na app, com resposta em desgarrada.
   Antes de medir, junta-se à régua um modelo de linguagem neural pequeno.
4. Conversa privada: só código, com chaves que rodam. Primeiro discute-se o desenho.
5. Revisão às cegas (precisa do teu OK).

Porquê esta ordem:

- Primeiro o que é pequeno e protege já.
- Depois medir: o número diz o que vale a pena mudar no poema e quanto vale encurtar.
- O poema novo vem antes da conversa privada: serve também as mensagens PGP de hoje, e arrisca
  menos do que um protocolo.
- A conversa privada é a maior e a mais delicada, por isso só avança com o desenho discutido, como
  se fez com a cifra.
- A revisão às cegas cabe em qualquer altura, e vale a pena repeti-la depois do 4.

## 0. Do teu lado

- **Chave de assinatura.** O `reczi-release.p12` e a palavra-passe estão só na pasta temporária
  da sessão que assinou a 1.5, a 1.6 e a 1.7. Essa pasta pode ser limpa a qualquer momento, e
  desaparece quando a sessão fechar.
  - Sem a chave, a próxima versão não atualiza por cima da 1.7: seria preciso desinstalar e
    restaurar outra vez, como da 1.4.6 para a 1.5.
  - Guarda-a em dois sítios teus, com a palavra-passe à parte.
  - Não vai para o GitHub, de propósito. Uma sessão nova só consegue assinar versões novas se lha
    deres tu.
- **Instalar a versão nova e testar no telemóvel.** Os testes da app correm no computador
  (Robolectric), e falta confirmá-los num telemóvel a sério.
  1. Antes de instalar, faz um backup completo (☰ › Definições › Guardar backup…).
  2. Instala:
     - por cima da 1.5, da 1.6 ou da 1.7, atualiza diretamente;
     - por cima da 1.4.6, faz backup, desinstala, instala a versão nova, restaura o backup e volta
       a pôr os PINs.
  3. Manda uma mensagem com código secreto a quem já tenha a versão nova, em poema, normal e
     compacta, e abre a resposta.
  4. Abre uma mensagem antiga (da 1.5 ou anterior, em qualquer formato) que ainda tenhas numa
     conversa. Tem de abrir.
  5. Se o telemóvel tiver Android 15: usa a app, bloqueia o telemóvel uns minutos, desbloqueia e
     confirma que abre tudo como antes (contactos, códigos, notas). A chave do cofre "só
     desbloqueado" só foi testada no computador.
  6. Se alguma coisa falhar, guarda o que aparece no ecrã.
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

## 3. Poema novo

O que está mal no poema atual (`core/Poem.kt`):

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

## 4. Conversa privada: só código, com chaves que rodam

Junta os antigos pontos 2 e 3 da primeira lista, que são as duas coisas pedidas no início. Antes de
escrever código, discute-se o desenho, como se fez com a cifra.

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

## 5. Revisão às cegas

- **O que é:** uma sessão nova, sem esta conversa nem estas notas, recebe o repositório e uma só
  ordem: partir a Quinas, o disfarce e a app.
- **Porquê:** não é uma auditoria independente, porque é o mesmo tipo de modelo. Mas não conhece as
  escolhas feitas nem os pontos cegos de quem as fez. É o mais perto que se arranja sem pagar a
  alguém (`THREAT_MODEL.md`, secção 6).
- **Precisa do teu OK**, porque é outra sessão a correr.
- **Quando:** pode ser já, para a Quinas e a 1.6, e outra vez depois do ponto 4.

## Vulnerabilidades e o que fazer

| O que se encontrou | O que fazer |
|---|---|
| Quem conhece a app reconhece todos os disfarces (40 de 40, `Ataques16Test`) | Com moldes não tem cura: menos texto (ponto 4), e não prometer mais do que isto. Tornar o repositório privado também ajuda, porque a app não está em lojas e quem não tem o APK não tem as listas. É de graça, mas não se pode contar com isso |
| Sem código secreto, quem tem a app tira o disfarce e vê que é PGP | Feito na 1.7: frase sorteada pela app, e o código ligado por omissão quando existe |
| Frases fracas caem: "benfica1904" à 6.ª tentativa | Feito na 1.7: frase sorteada, e um aviso quando a frase escrita é fraca. Uma frase fraca aceite depois do aviso continua fraca |
| O tamanho do disfarce denuncia o tamanho da mensagem | Tamanho arredondado no poema novo (ponto 3) |
| Texto acrescentado no fim abre na mesma | Comprimento cifrado no poema novo (ponto 3). Desde a 1.7 o "Responder" já não olha para a última frase |
| Uma mensagem reenviada abre outra vez | Na conversa privada cada chave apaga-se depois de usada (ponto 4) |
| Palavras de duplo sentido nos formatos antigos | Os textos corridos já não se escrevem (1.7); o poema, que continua, ainda tem "pó", "branco", "cavalo" e "entrega", e o poema novo nasce sem elas (ponto 3) |
| Entradas sem limite prendiam a app (achados 2, 3 e 7 da `AUDITORIA.md`) | Cada formato novo nasce com limites e um teste de tempo |
| A Quinas só foi atacada por quem a fez | Revisão às cegas (ponto 5) |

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

## Regras que continuam

- Cada defesa nova tem um teste que falha sem ela, confirmado por mutação. Na 1.6 foram apanhadas 11
  de 11, e na 1.7 16 de 16 (ver `AUDITORIA.md`).
- Um formato publicado nunca muda. As melhorias vão para formatos novos, e as mensagens antigas
  continuam a abrir.
- Nos formatos novos não entram números nem palavras de duplo sentido.
- O PGP e o envio de emails não se mexem.

## Feito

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
