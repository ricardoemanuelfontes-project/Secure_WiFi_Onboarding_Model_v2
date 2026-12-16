# Ideias para o Reczi cypher

O plano de trabalho, repensado depois da 1.6.0 (dezembro de 2026). O que já está feito está no
`README.md`; os limites, no `THREAT_MODEL.md`. Este ficheiro é a memória do plano: quem pegar no
projeto noutra sessão começa por aqui.

## O que mudou desde a primeira lista

- A cifra própria existe (Quinas, 1.5). As mensagens já encurtaram tudo o que dava sem mexer no PGP,
  e a conversa já é um formato (1.6). Dos pontos da primeira lista, estão feitos o das mensagens
  mais curtas e o da conversa (ver "Feito", no fim).
- O que mais incomoda continua igual: o disfarce não engana uma análise estatística. O que mais
  ajuda é ter menos texto, e o maior corte que falta é o modo só código.
- As duas coisas pedidas no início, "uma cifra própria da app, rotativa" e "mensagens sem PGP",
  acabam por ser a mesma: o modo só código com chaves que rodam. Ficaram juntas no ponto 4.
- O menu de email está parado, porque o pedido foi não mexer na parte de enviar emails.
- O repositório no GitHub é público.

## Ordem

0. Do teu lado: guardar a chave de assinatura, testar a 1.6.0 no telemóvel e decidir o GitHub.
1. Testar um backup sem o restaurar (pequena).
2. Código secreto gerado pela app (pequena).
3. Medir o disfarce: o detetor.
4. Conversa privada: só código, com chaves que rodam (a grande; primeiro discute-se o desenho).
5. Formatos mais naturais, guiados pelo detetor.
6. Revisão às cegas (precisa do teu OK).

Porquê esta ordem:

- Primeiro o que é pequeno e protege já.
- Depois medir. O número diz quanto vale encurtar as mensagens, e ajuda a escolher o desenho do
  ponto 4 (uns 30 bytes ou uns 60 por mensagem curta).
- O 4 é o maior e o mais delicado, por isso só avança com o desenho discutido, como se fez com a
  cifra.
- O 5 depende do 3.
- O 6 cabe em qualquer altura, e vale a pena repeti-lo depois do 4.

## 0. Do teu lado

- **Chave de assinatura.** O `reczi-release.p12` e a palavra-passe estão só na pasta temporária
  da sessão que assinou a 1.5 e a 1.6. Essa pasta pode ser limpa a qualquer momento, e desaparece
  quando a sessão fechar.
  - Sem a chave, a próxima versão não atualiza por cima da 1.6: seria preciso desinstalar e
    restaurar outra vez, como da 1.4.6 para a 1.5.
  - Guarda-a em dois sítios teus, com a palavra-passe à parte.
  - Não vai para o GitHub, de propósito. Uma sessão nova só consegue assinar versões novas se lha
    deres tu.
- **Instalar a 1.6.0 e testar no telemóvel.** Os testes da app correm no computador (Robolectric),
  e falta confirmá-los num telemóvel a sério.
  1. Antes de instalar, faz um backup completo (☰ › Definições › Guardar backup…).
  2. Instala:
     - por cima da 1.5, a 1.6 atualiza diretamente;
     - por cima da 1.4.6, faz backup, desinstala, instala a 1.6, restaura o backup e volta a pôr
       os PINs.
  3. Manda uma mensagem com código secreto a quem já tenha a 1.6, no formato conversa e no
     compacto, e abre a resposta.
  4. Abre uma mensagem antiga (da 1.5 ou anterior) que ainda tenhas numa conversa. Tem de abrir.
  5. Abre uma mensagem no formato conversa e carrega em "Responder". A primeira frase da resposta
     tem de responder à última frase da mensagem.
  6. Se o telemóvel tiver Android 15: usa a app, bloqueia o telemóvel uns minutos, desbloqueia e
     confirma que abre tudo como antes (contactos, códigos, notas). A chave do cofre "só
     desbloqueado" só foi testada no computador.
  7. Se alguma coisa falhar, guarda o que aparece no ecrã.
- **GitHub.** O repositório é público: qualquer pessoa vê o código, os documentos e a pesquisa. A
  chave de assinatura nunca lá esteve. Para passar o projeto para outra conta:
  1. copia-o com `git clone` (o ZIP não traz o histórico);
  2. põe-no num repositório privado;
  3. depois torna este privado ou apaga-o.

## 1. Testar um backup (pequena)

- **"Testar backup"**, em Definições: escolhes o ficheiro, escreves a palavra-passe, e a app diz o
  que lá está (chaves, contactos, códigos, notas) sem importar nada.
- **Ao gravar um backup**, a app passa também a abri-lo com a palavra-passe. Hoje só relê os bytes e
  compara-os (`MainActivity.saveAll`).
- **Porquê:** já se perdeu uma chave (a de assinatura da 1.4.6). Um backup que não abre, ou uma
  palavra-passe esquecida, só se descobre no dia em que faz falta. É o ensaio de restauro que está
  em aberto no `THREAT_MODEL.md` (secção 6).
- **Teste que falha sem ela:**
  - um backup bom diz o que tem;
  - um byte trocado ou a palavra-passe errada dão "não abre";
  - o teste não importa nada.

## 2. Código secreto gerado pela app (pequena)

- **"Gerar frase":** a app sorteia 6 palavras de uma lista de 2048 (`SecureRandom`, 66 bits).
  - Mostra-as, para as dizeres ao outro em pessoa ou numa chamada, ou passa-as por QR com o leitor
    que já existe.
  - As palavras ficam em minúsculas e sem acentos: a frase só é normalizada com NFKC, e um acento
    ou uma maiúscula diferente dava outro código.
- **Aviso quando a frase escrita é fraca:** curta, uma só palavra com números, um clube e um ano.
- **Porquê:** é o limite A10 do modelo de ameaça. Hoje o mínimo é 8 caracteres, e "benfica1904" caiu
  à 6.ª tentativa (`Ataques16Test.knownLimitWeakSecretCodeFallsToADictionaryButNotThePgp`). Com 66
  bits sorteados, nem mil computadores dedicados chegavam lá em mil anos.
- **Nada muda nos formatos:** a frase gerada entra pelo mesmo caminho (`Disguise.deriveSecret`).
  Também prepara o ponto 4, que precisa de uma chave aleatória.

## 3. Medir o disfarce: o detetor

- **O que é:** um detetor que tenta separar os textos disfarçados de texto português escrito por
  pessoas. Passa a dar um número a "não engana a estatística": que parte dos disfarces apanha, por
  formato e por comprimento.
- **Dá para fazer daqui.** Em dezembro de 2026 estavam acessíveis:
  - o Projeto Gutenberg;
  - a Wikipédia;
  - o corpus Floresta do NLTK (notícias do Público);
  - as frequências de palavras do `wordfreq`.
- **Comparar com o mesmo género:**
  - notícias para a crónica e o futebol;
  - poesia para o poema;
  - conversas para a conversa, que é o mais difícil de arranjar em português de Portugal.
- **O número que mais interessa: a partir de quantas frases o detetor acerta.** Responde a três
  coisas:
  - quanto se ganha com mensagens mais curtas (ponto 4);
  - que formato passa melhor em cada app (a conversa numa app de mensagens, a crónica num email);
  - como se porta a conversa, que ficou por medir na 1.6.
- **Expectativa honesta:**
  - num texto comprido, um detetor feito de propósito vai apanhar quase tudo;
  - um modelo de linguagem também reconhece texto feito de moldes, sem sentido de conjunto;
  - o detetor não esconde melhor: diz onde estamos e o que vale a pena mudar.
- **Onde fica:** na pesquisa (`pesquisa/`), em Python. Não entra na app.

## 4. Conversa privada: só código, com chaves que rodam

Junta os antigos pontos 2 e 3, que são as duas coisas pedidas no início. Antes de escrever código,
discute-se o desenho, como se fez com a cifra.

- **O que é:** uma opção para conversas a dois, ao lado do PGP. Cada mensagem vai cifrada com uma
  chave que só serve para ela e que se apaga depois de usada. O PGP, os formatos que existem e o
  envio por email ficam como estão.
- **O que dá:**
  - mensagens mais curtas: "Chego às 8." passa de 159 bytes no modo compacto para uns 30 ou uns
    60, conforme o desenho. Menos texto disfarçado é menos prova estatística;
  - sigilo futuro: quem apanhar o telemóvel amanhã não lê as mensagens de ontem. Hoje isto é um
    limite escrito no `THREAT_MODEL.md`;
  - negação plausível: o outro sabe que foste tu, porque só os dois têm as chaves, mas não há
    assinatura que o prove a terceiros.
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

## 5. Formatos mais naturais, guiados pelo detetor

- **Como:**
  - mais moldes de frase e um vocabulário maior;
  - palavras com frequências próximas das do português real (`wordfreq`), em vez de todas
    igualmente prováveis. Custa algum tamanho.
- **Só formatos novos:** os publicados estão presos pelo SHA-256. Cada formato novo tem de baixar o
  número do detetor, e deixa de fora as palavras de duplo sentido que ficaram nos antigos.
- **Limite honesto:** contra quem procura de propósito, texto feito de moldes nunca fica indetetável.
  O objetivo é passar despercebido em escala, a filtros e varrimentos automáticos.
- **O que faria melhor ainda não é prático:** esteganografia com um modelo de linguagem igual nos
  dois telemóveis. Os dois teriam de calcular exatamente as mesmas probabilidades, e processadores
  diferentes arredondam de maneira diferente.

## 6. Revisão às cegas

- **O que é:** uma sessão nova, sem esta conversa nem estas notas, recebe o repositório e uma só
  ordem: partir a Quinas, o disfarce e a app.
- **Porquê:** não é uma auditoria independente, porque é o mesmo tipo de modelo. Mas não conhece as
  escolhas feitas nem os pontos cegos de quem as fez. É o mais perto que se arranja sem pagar a
  alguém (`THREAT_MODEL.md`, secção 6).
- **Precisa do teu OK**, porque é outra sessão a correr.
- **Quando:** pode ser já, para a Quinas e a 1.6, e outra vez depois do ponto 4.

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
  de 11 (ver `AUDITORIA.md`).
- Um formato publicado nunca muda. As melhorias vão para formatos novos, e as mensagens antigas
  continuam a abrir.
- Nos formatos novos não entram números nem palavras de duplo sentido.
- O PGP e o envio de emails não se mexem.

## Feito

- **Mensagens mais curtas (1.6).** O estudo está em `pesquisa/TAMANHO.md`.
  - A Moldura tira os bytes fixos do PGP e repõe-nos do outro lado, byte a byte.
  - O nonce passou de 16 para 12 bytes.
  - Numa mensagem curta: de 404 para 366 bytes (normal) e de 181 para 159 (compacta).
  - Não se cortou a etiqueta de 4 bytes, nem o nonce abaixo de 12, nem nada do PGP por dentro.
- **Conversa com "Responder" que segue o fio (1.6).** A mensagem acaba numa pergunta, num convite,
  num pedido ou numa notícia, sorteados por igual. A resposta começa por uma frase que responde a
  essa última. Foi atacada na bateria da 1.6 (`Ataques16Test`, ver `AUDITORIA.md`). Falta medi-la com
  o detetor (ponto 3).
- **Cifra própria (1.5).** A Quinas, por dentro do disfarce com código secreto (`CIFRA_QUINAS.md`).
