# Um disfarce de conversa com quem recebe (pesquisa, dezembro de 2026)

**Estado:** só pesquisa e ideias. Nada mudou na app. Um disfarce novo seria um formato novo, e isso
precisa do teu OK (pontos 10 e 17 do `IDEIAS.md`).

**Proveniência:** a pergunta e as decisões são do dono do projeto. A pesquisa, as contas e o texto
são do Claude (Anthropic), a 23-12-2026. As páginas da web foram lidas por agentes de leitura. Cada
número citado diz de onde vem, e o que só se leu pelo resumo está marcado nas fontes.

## A pergunta

"O poema não pode ser o único disfarce. Deveria haver um de conversa com a pessoa de destino, não?"

Ou seja, uma mensagem cifrada que, no WhatsApp ou no SMS, pareça uma mensagem normal para aquela
pessoa. E uma resposta que pareça responder-lhe.

## Em poucas linhas

- **A ideia faz sentido.** Conversar todos os dias é normal, e mandar poemas todos os dias não é.
  É o argumento mais forte a favor.
- **O obstáculo é o tamanho, não as frases.**
  - "Chego às 8." na conversa privada de hoje ocupa 96 bytes, e só 12 são texto.
  - Em conversa natural, a 1 a 3 bits por palavra (secção 3), isso dá 256 a 768 palavras.
  - Uma mensagem de WhatsApp tem, em média, 5,2 a 6,5 palavras, e menos de 4% passam das 20.
- **Uma conversa privada compacta encurta, mas não chega a uma mensagem normal.**
  - Com o esboço da ideia A (22 bytes, quando a catraca não anda), dá 59 a 176 palavras: uma
    mensagem comprida, nunca uma de 5.
  - Uma mensagem de tamanho normal leva no máximo uns 31 bits, mesmo à densidade do poema. Não chega
    sequer para uma etiqueta de 4 bytes (32 bits), a mais curta que faria sentido para impedir
    mensagens forjadas. Por isso, nenhuma mensagem autenticada cabe numa mensagem de tamanho
    normal.
- **A conversa da 1.6 caiu por três razões:**
  - o tamanho: levava o PGP por dentro, e dava 3 400 caracteres;
  - ninguém segurava o fio: os bits sorteavam cada nome, e apareciam 48 pessoas numa mensagem;
  - palavras que hoje são proibidas: dias, horas, convites.
- **Os detetores de 2025 olham para o fio da conversa e para os hábitos de quem escreve.** Uma
  conversa disfarçada tem de bater certo com as duas coisas.
- **Proposta, por esta ordem:**
  1. uma conversa privada compacta (é uma cifra nova: discute-se antes de fazer);
  2. ler sem saber como foi escrito, com um hash com chave por frase. O leitor nunca mais muda, e o
     gerador pode melhorar sem formatos novos;
  3. um gerador com as mesmas pessoas, os mesmos temas e o mesmo estilo em cada contacto, e respostas
     que seguem o fio;
  4. medir em Python antes de entrar na app.
- **À parte, sem cifra:** senhas combinadas. São frases do dia a dia com um significado combinado,
  como as canções do 25 de Abril.

## 1. A conversa da 1.6

- **Como era:**
  - uma mensagem comprida de uma pessoa para outra, feita de moldes ("Vi {PESSOA} {em:LUGAR}.",
    "Bora {CONVITE} {QUANDO}?");
  - os bits escolhiam cada pessoa, lugar, convite e momento, e davam 1,95 bits por palavra
    (`pesquisa/TAMANHO.md`);
  - acabava numa pergunta, num convite, num pedido ou numa notícia, e o "Responder" começava por lhe
    responder (`Books.conversa`, `Prose.lastAct`).
- **Porque saiu do menu na 1.7** (`IDEIAS.md`, "Disfarce: um formato só"):
  - 3 400 caracteres para "Chego às 8.", porque o PGP ia por dentro;
  - 48 pessoas diferentes numa só mensagem: cada nome era uma escolha dos bits, por isso mudava de
    frase para frase;
  - com as regras de hoje, também caía pelo léxico. "QUANDO" tem dias e horas ("no sábado", "à hora
    de almoço", "amanhã"), há convites para combinar encontros, e há "ganhou o euromilhões".
- **O que ficou:** o formato continua a abrir para sempre (`Style.Chat`). A ideia do "Responder" que
  segue o fio passou para a desgarrada do poema.

**A lição:** o que denuncia uma conversa não é cada frase, é o conjunto. Uma pessoa fala de poucas
pessoas e de um assunto de cada vez, e responde ao que lhe disseram.

## 2. Quanto ocupa

As tabelas saem do `contas.py`, nesta pasta (`python3 -I pesquisa/conversa_disfarce/contas.py`).

<!-- início: gerado por pesquisa/conversa_disfarce/contas.py; não editar à mão -->
Constantes lidas no código: cabeçalho 37 bytes (1 + 32 + 2 + 2), etiqueta da Quinas 8, Poly1305 16, nonce de fora 12, etiqueta de fora 4, degraus da conversa a partir de 64. A cópia dos degraus deu os valores que o `ConversaPrivadaTest` prende, e o tamanho por dentro bate com o dele.

**1. Para onde vão os 96 bytes de "Chego às 8." (12 bytes de texto) na conversa privada de hoje**

| Parte | Bytes |
|---|---|
| Nonce do selo de fora | 12 |
| Etiqueta do selo de fora | 4 |
| Tamanho (2 bytes) | 2 |
| Cabeçalho: versão (1), chave da catraca (32), contadores (2 + 2) | 37 |
| Texto | 12 |
| Etiqueta da Quinas | 8 |
| Etiqueta do Poly1305 | 16 |
| Enchimento até ao degrau | 5 |
| **Total** | **96** (768 bits) |

O texto é 12,5% do que vai. Só a chave da catraca é 33,3%.

**2. Tamanho em bytes, por comprimento do texto** (a compacta é um esboço e não existe)

| Texto | Conversa privada de hoje | Compacta, com a chave inteira | Compacta, com um bocado de chave | Compacta, sem chave |
|---|---|---|---|---|
| 1 byte | 80 | 44 | 18 | 16 |
| 12 bytes | 96 | 56 | 30 | 22 |
| 40 bytes | 120 | 88 | 60 | 52 |
| 100 bytes | 192 | 144 | 120 | 112 |

Esboço da compacta: texto + 1 byte de marca + uma etiqueta de 8 bytes (+ os 32 bytes da chave nova da catraca quando ela anda, ou um bocado de 8 se a chave for aos bocados), arredondado aos degraus a partir de 16 (16, 18, 20... 32, 36...). Sem nonce e sem contadores: quem recebe experimenta as chaves seguintes da conversa.

**3. Palavras de conversa para "Chego às 8."**, a vários bits por palavra

| Bits por palavra | Conversa privada de hoje (96 B) | Compacta, chave inteira (56 B) | Compacta, um bocado (30 B) | Compacta, sem chave (22 B) |
|---|---|---|---|---|
| 1: engana pessoas (Ziegler e outros, 2019, GPT-2 em inglês) | 768 palavras (≈ 38 × 20) | 448 palavras (≈ 22 × 20) | 240 palavras (≈ 12 × 20) | 176 palavras (≈ 9 × 20) |
| 1,95: conversa da 1.6, medida (TAMANHO.md) | 394 palavras (≈ 20 × 20) | 230 palavras (≈ 12 × 20) | 124 palavras (≈ 6 × 20) | 91 palavras (≈ 5 × 20) |
| 3: plausível em mais de metade das vezes (Ziegler e outros) | 256 palavras (≈ 13 × 20) | 150 palavras (≈ 8 × 20) | 80 palavras (≈ 4 × 20) | 59 palavras (≈ 3 × 20) |
| 4,8: poema da 1.6, medido (TAMANHO.md); denso de mais para conversa | 160 palavras (≈ 8 × 20) | 94 palavras (≈ 5 × 20) | 50 palavras (≈ 2 × 20) | 37 palavras (≈ 2 × 20) |

Entre parênteses: quantas mensagens de 20 palavras isso faz. Menos de 4% das mensagens de WhatsApp passam das 20 palavras, e dois terços têm 5 ou menos.

**4. Hash com chave: k bits por frase, para "Chego às 8."**

| k (bits por frase) | Conversa privada de hoje (96 B) | Compacta, chave inteira (56 B) | Compacta, um bocado (30 B) | Compacta, sem chave (22 B) |
|---|---|---|---|---|
| 8 | 96 frases, ~24 576 tentativas | 56 frases, ~14 336 tentativas | 30 frases, ~7 680 tentativas | 22 frases, ~5 632 tentativas |
| 12 | 64 frases, ~262 144 tentativas | 38 frases, ~155 648 tentativas | 20 frases, ~81 920 tentativas | 15 frases, ~61 440 tentativas |
| 16 | 48 frases, ~3 145 728 tentativas | 28 frases, ~1 835 008 tentativas | 15 frases, ~983 040 tentativas | 11 frases, ~720 896 tentativas |

Tentativas: em média 2^k frases candidatas por cada frase escrita, porque cada uma acerta nos k bits com probabilidade 1/2^k. O tempo de cada tentativa no telemóvel está por medir.

**5. Quantos bits leva uma mensagem de tamanho normal**

| Palavras (média de Rosenfeld e outros) | A 3 bits por palavra | A 4,8 bits por palavra |
|---|---|---|
| 5,2 (homens) | 15,6 bits | 25,0 bits |
| 6,5 (mulheres) | 19,5 bits | 31,2 bits |

O máximo é 31,2 bits, abaixo dos 32 bits de uma etiqueta de 4 bytes: não chega sequer para a etiqueta.
<!-- fim: gerado por pesquisa/conversa_disfarce/contas.py -->

**O que isto mostra:**

- **O que pesa é o envelope, não o texto:** 84 dos 96 bytes. Só a chave da catraca é um terço.
- **O esboço compacto corta:**
  - o nonce e a etiqueta do selo de fora;
  - os contadores;
  - uma das duas etiquetas de dentro;
  - a chave da catraca, nas mensagens em que ela não anda.

  Cada corte é uma opção de desenho, com o seu custo (ideia A).
- **Com o PGP por dentro é pior:** o poema da 1.8 leva 115 versos para "Chego às 8." (57 no modo
  compacto), contra 33 na conversa privada (`README.md`).

## 3. Quanto cabe numa palavra, e quanto tem uma mensagem

- **Medido aqui** (`pesquisa/TAMANHO.md`, com 2 000 bytes ao acaso): a conversa da 1.6 dava 1,95 bits
  por palavra, e o poema da 1.6 dava 4,80.
- **Com um modelo de linguagem** (Ziegler, Deng e Rush, EMNLP 2019, GPT-2 com 345 milhões de
  parâmetros, em inglês):
  - "Within 3 bits/word both Huffman and arithmetic coding give plausible next sentences over 50% of
    the time";
  - "only at 1 bit/word with τ=0.4 do the generations fool humans".

  Ou seja, para enganar pessoas é preciso descer a cerca de 1 bit por palavra. Com 3, o texto é
  plausível em metade das vezes.
- **A coerência custa bits:**
  - cada regra que dá nexo (as mesmas pessoas, um tema de cada vez) tira escolhas;
  - cada escolha que sai é um bit que deixa de caber;
  - por isso, uma conversa com nexo feita de moldes deve ficar abaixo dos 1,95 da 1.6. Está por
    medir.
- **Quanto tem uma mensagem** (Rosenfeld e outros: 4 355 783 mensagens de WhatsApp de 92 pessoas em
  Israel, com dados até 2015):
  - "About 33% of the messages contain 1 or 2 words, another 34% contain between 3 to 5 words,
    while less than 4% of the messages contain more than 20 words";
  - em média, 6,5 palavras nas mensagens das mulheres e 5,2 nas dos homens.

  Não é de Portugal nem é de hoje. Não encontrei números para Portugal.

**Conclusão das secções 2 e 3:** uma mensagem secreta curta, disfarçada de conversa, vai ser sempre
uma mensagem comprida:

- 60 a 180 palavras com a compacta, quando a catraca não anda;
- 80 a 240 com a chave nova aos bocados, e 150 a 450 com a chave inteira;
- 250 a 770 com a conversa privada de hoje.

O que se pode pedir é que essa mensagem comprida pareça verdadeira.

## 4. O que a pesquisa diz

### 4.1 Esconder numa conversa

- **RITS (2018):** esconde em tempo real, durante várias voltas de um diálogo automático.
- **Hi-Stega (ICONIP 2023):** parte da mensagem vai por textos normais encontrados na rede, e a parte
  de controlo vai escondida no comentário ou na resposta gerada.
- **Co-Stega (IH&MMSec 2024):**
  - ataca o mesmo problema que aqui: a pouca capacidade das respostas nas redes sociais;
  - um dicionário reversível liga os bits a unidades de sentido;
  - modelos de linguagem, a fazer de vários agentes, escrevem as respostas.
- **Geração "zero-shot" (NAACL 2024):** o modelo imita o contexto da conversa a partir de exemplos.
- **Codificação com retorno** (Guo e outros, arXiv, setembro de 2026):
  - agentes com modelos de linguagem conversam durante várias voltas;
  - no resumo: "0-0.1% empirical message error on an 8-bit payload in around 50 tokens", ou seja,
    8 bits em cerca de 50 pedaços de palavra;
  - quem lê não precisa do modelo: "the decoder is agnostic to the sender's model weights, prompt,
    and token probabilities";
  - um texto editado fica fora do modelo de ameaça;
  - as tabelas de capacidade em conversa só foram lidas por resumo, por isso não as cito.
- **A revisão mais recente** (Yan e outros, aceite no EMNLP 2026, com 148 métodos):
  - aponta nove problemas em aberto. Entre eles: contas que não dão o mesmo em máquinas diferentes,
    palavras partidas de maneiras diferentes, prompts por sincronizar e pouca capacidade;
  - e diz: "the field still lacks ready-to-use software and engineering-aware designs".
- **O clássico com prova** (Hopper, Langford e von Ahn, CRYPTO 2002):
  - tiram-se amostras do canal (textos normais) até uma função com chave dar os bits que se querem
    esconder, e quem lê só calcula a função;
  - em relação ao canal, é seguro com prova;
  - é a base da ideia B.

### 4.2 Sinais combinados, sem cifra

- **Rádio Londres (1941 a 1944):** as "mensagens pessoais" da BBC eram frases sem sentido aparente,
  combinadas com a Resistência.
  - O verso de Verlaine ("Les sanglots longs des violons de l'automne") foi para o ar a 1 de junho de
    1944, e o resto a 5 de junho.
  - Uma das fontes diz que agentes alemães infiltrados conheciam o sinal. Outra contesta que o verso
    anunciasse o desembarque.
  - A lição: uma senha só é secreta enquanto a lista o for.
- **25 de Abril de 1974:** duas canções normais, que só diziam alguma coisa a quem tinha combinado.
  - "E Depois do Adeus" passou nos Emissores Associados de Lisboa às 22h55 de 24 de abril.
  - "Grândola, Vila Morena" passou na Rádio Renascença por volta das 00h20 de 25 de abril (algumas
    fontes dizem 00h25).

### 4.3 Detetar numa conversa

- **GSDFuse (2025):**
  - as conversas partidas "severely limit extractable statistical features from single messages";
  - por isso, o detetor usa a árvore das respostas (quem responde a quem).
- **UP4LS (Expert Systems with Applications, 2025):**
  - junta um perfil de quem escreve, com "writing habits";
  - diz "overall Acc increased by 25%, F1 increased by 51%" sobre os detetores de base. O resumo não
    diz se é em valor absoluto ou relativo.
- **A revisão de 2026:** "LLM-based linguistic steganalysis methods have emerged only recently and
  remain relatively underexplored."

**Para aqui:** a conversa disfarçada vai ser julgada contra o fio da conversa e contra a maneira como
aquela pessoa escreve. Manter as mesmas pessoas, os mesmos temas e o mesmo estilo não é enfeite. É a
defesa.

### 4.4 Projetos parecidos

- **Kryptos** (F-Droid, versão 3.0 de 20-12-2026, AGPL-3.0):
  - um teclado que cifra dentro de qualquer app de mensagens, e um ecrã que decifra por cima da
    conversa;
  - usa o protocolo do Signal (libsignal), tem um modo com palavra-passe e PGP, e não tem Internet;
  - o disfarce é "a harmless-looking sequence of real words", e a página não diz como é feito;
  - disfarça em palavras, não em conversa.
- **Os outros** estão em `pesquisa/ESTADO_DA_ARTE.md`, secção 1. Não encontrei nenhum que disfarce
  em conversa com nexo e com respostas.

### 4.5 Modelos de linguagem em português europeu

- **Os abertos são grandes de mais:** o Gervásio PTPT tem 1 e 8 mil milhões de parâmetros, e o
  AMALIA (2026) tem 9 mil milhões. Não correm no telemóvel com contas exatas.
- **Contas exatas são possíveis num modelo pequeno.** O I-BERT (ICML 2021) corre um Transformer só
  com inteiros, sem passar a vírgula flutuante:
  - multiplicações de 8 bits e somas de 32;
  - polinómios para o GELU e o softmax;
  - raiz quadrada inteira.
- **Não encontrei um corpus aberto de conversas escritas em português europeu:**
  - o MultiWOZ-PT é traduzido do inglês, e são conversas com um serviço (reservas);
  - o Tatoeba (CC BY 2.0 FR) tem frases soltas, não conversas, e não vi como separa o português
    europeu do brasileiro;
  - os de conversa falada são pagos.

  Sem um corpus de referência, não há contra o que medir uma conversa disfarçada (secção 6).

## 5. Ideias

### A. Uma conversa privada compacta (a base de tudo)

Sem isto, o resto não serve: uma conversa de 250 palavras por mensagem não engana ninguém.

- **O que sai** (o esboço da secção 2):
  - o nonce e a etiqueta do selo de fora, porque cada chave de mensagem só serve uma vez;
  - os contadores: quem recebe experimenta as chaves seguintes da conversa, dentro de uma janela;
  - uma das duas etiquetas de dentro (fica uma de 8 bytes);
  - a chave da catraca, nas mensagens em que ela não anda.
- **O que fica:**
  - sigilo para a frente em cada mensagem (as chaves apagam-se);
  - cada mensagem abre uma vez;
  - sem assinaturas, negável como a versão 2;
  - a Quinas por dentro do ChaCha20.
- **Obrigatório:** a chave da catraca também vai cifrada. Uma chave X25519 à vista distingue-se de
  bytes ao acaso (o bit mais alto do último byte é sempre 0), e ao fim de umas mensagens nota-se.
- **Decisões de desenho, para discutir antes:**
  - quando anda a catraca:
    - a cada resposta, como hoje: numa conversa de pergunta e resposta, "Chego às 8." fica com 56
      bytes em todas as mensagens;
    - a cada k respostas: 22 bytes nas outras;
    - ou com a chave nova aos bocados, 8 bytes por mensagem: 30 bytes em todas, e a catraca anda a
      cada 4 mensagens de quem escreve.

    Andar menos atrasa a recuperação depois de um telemóvel comprometido;
  - uma etiqueta de 8 ou de 16 bytes;
  - o tamanho da janela de chaves a experimentar;
  - os degraus do enchimento.
- **É uma cifra nova.** Leva testes que falham sem cada defesa, mutações, a revisão às cegas e o
  modelo formal do ponto 8.

### B. Ler sem saber como foi escrito (um hash com chave por frase)

- **Quem lê:**
  - normaliza o texto (minúsculas, sem acentos, sem emojis, espaços simples) e parte-o em frases;
  - calcula, para cada frase, um HMAC com a chave da conversa e a posição da frase;
  - os primeiros k bits de cada HMAC são os bits da mensagem;
  - se o texto copiado trouxer linhas a mais, experimenta cada pedaço seguido até a etiqueta bater.
- **Quem escreve:** pede frases ao gerador até uma dar os k bits seguintes. São, em média, 2^k
  tentativas por frase (tabela 4 da secção 2).
- **Porque serve tão bem a este projeto:**
  1. **O formato fica pequeno e fixo:** a normalização, a divisão em frases, o hash, o k e a cifra
     de dentro. O gerador pode melhorar (moldes novos, palavras novas, um dia um modelo neural) sem
     formato novo. Hoje, cada melhoria do poema é um formato novo, para sempre (ponto 10).
  2. **Há contexto pessoal sem sincronizar listas:** nomes verdadeiros, o gato, o clube, a série.
     Quem lê não precisa de os conhecer.
  3. **O problema das contas exatas desaparece:** quem lê nunca corre o modelo. Quem escreve pode
     usar vírgula flutuante, porque ninguém refaz as suas contas.
  4. **Tem prova em relação ao gerador** (Hopper e outros): se a função com chave for pseudoaleatória
     e o gerador tiver variedade suficiente em cada frase, o que sai distribui-se como o texto do
     gerador.
- **Custos e limites:**
  - quem escreve faz muitas tentativas: com k = 12, umas 61 mil para 22 bytes. O tempo no telemóvel
    está por medir;
  - quem lê experimenta cada pedaço do texto com cada chave da janela. São contas pequenas, mas
    também estão por medir;
  - cada frase precisa de pelo menos 2^k variantes plausíveis;
  - se o gerador for de moldes, quem tem a app continua a reconhecer o texto. É o mesmo limite do
    poema;
  - mudar uma palavra estraga a mensagem, como hoje;
  - por palavra, leva menos do que o poema, que chega aos 4,8 bits por palavra. Mas uma conversa com
    nexo também não deve passar dos 2 (secção 3).
- **A alternativa é ler como o poema:** os bits escolhem as palavras, pelo código de Huffman ou por
  intervalos. É mais denso, mas quem lê precisa dos moldes e das listas exatas, e cada mudança é um
  formato novo.

### C. O gerador: uma conversa que segura o fio

- **As mesmas pessoas e os mesmos temas em cada contacto:**
  - 2 a 5 pessoas e 2 a 4 temas, sorteados uma vez a partir do código;
  - ou escritos por ti, no "contexto do par": os nomes verdadeiros dos amigos e do gato, a série que
    veem;
  - com a ideia B, não é preciso passá-los ao outro telemóvel.
- **Um assunto por mensagem:** uma abertura, 2 a 4 frases sobre um tema, e um fecho.
- **Respostas que seguem o fio:**
  - a uma novidade responde-se com uma reação, a uma pergunta com uma resposta, e a uma opinião com
    acordo ou desacordo;
  - o gerador usa a mensagem recebida como contexto, mas quem lê não precisa dela: escrever com
    contexto, ler sem contexto.
- **O estilo de quem escreve:**
  - tu, acentos ou não, emojis ou não, o riso ("ahah", "eheh"), maiúsculas e abreviaturas ("tb",
    "pq");
  - escolhido por quem usa, para bater com a maneira como já escreve (UP4LS);
  - nada de marcas do português do Brasil, como "kkk" para rir, ou "você" entre amigos.
- **Vários balões:** a mensagem parte-se pelas frases. Quem lê aceita cópias com "[data, hora] Nome:"
  à frente, como as do WhatsApp, do Signal e do Telegram.
- **O léxico:**
  - as regras de sempre: sem números e sem duplo sentido;
  - para a conversa, também sem dias, horas, encontros, convites ou "combinar", sem comércio,
    polícia, armas, drogas ou fronteiras;
  - atenção às armadilhas dos temas inocentes: "pó" (fermento em pó), "erva" (ervas aromáticas),
    "chocolate" e "neve" estão todas na lista;
  - um teste olha para o léxico inteiro, como no poema.
- **Tamanho honesto:**
  - cada mensagem secreta é uma mensagem comprida, de 60 a 180 palavras;
  - a ajuda da app deve dizer para não mandar só mensagens disfarçadas. Conversa normal à volta
    ajuda.

### D. Senhas combinadas (sem cifra)

- **Como é:**
  - uma lista curta (32 ou 64) de frases do dia a dia, cada uma com um significado escolhido pelo par
    ("Já regaste as plantas?" quer dizer "Está tudo bem contigo?");
  - a app sorteia as frases de uma lista grande, a partir do código, e mostra a tabela aos dois.
- **O que ganha:** mensagens do tamanho normal (5 a 8 palavras), que nenhum detetor apanha, porque
  são frases normais escritas à mão.
- **Os limites:**
  - é um código, não uma cifra: não prova quem mandou, e quem souber a lista pode mandar as frases;
  - só há os significados da lista;
  - uma frase repetida muitas vezes perde o disfarce;
  - e a lição de 1944: uma senha só é secreta enquanto a lista o for.
- **Formato:** não precisa de um formato novo, porque a app só mostra a lista.

### E. Mais tarde: um gerador neural, só do lado de quem escreve

- Graças à ideia B, um modelo pequeno de português pode propor frases com nexo, e os moldes
  acrescentam variedade. O leitor não muda.
- **O que custa:**
  - espaço no APK;
  - tempo por frase, vezes 2^k tentativas;
  - e faltam conversas em português europeu para o treinar.

### F. Visto e não seguido (por agora)

- **Um teclado que cifra e um ecrã que decifra por cima da conversa** (como o Kryptos):
  - é mais cómodo;
  - mas um teclado vê tudo o que se escreve, e desenhar por cima de outras apps é uma superfície
    grande e nova;
  - a app evita isto de propósito. Copiar, colar e partilhar chega.
- **Um modelo de linguagem com codificação aritmética nos dois telemóveis:** precisa de contas
  exatamente iguais nos dois, só com inteiros, e de um modelo grande no APK. A ideia B evita as duas
  coisas.
- **Frases reais tiradas de um corpus público:** quem ataca pode procurar as frases no mesmo corpus.
- **Carateres invisíveis ou espaços:** apagam-se ao copiar e detetam-se com uma linha de código. Já
  estão em "Cortado", no `IDEIAS.md`.

## 6. Como se mediria, antes de entrar na app

> **Feita a 24-12-2026:** os resultados da fase 1 estão no [FASE1.md](FASE1.md). O que se sabe das
> conversas verdadeiras, e os temas (futebol sim, política não), está no
> [CONVERSAS_REAIS.md](CONVERSAS_REAIS.md). O corpus foram legendas em português europeu, como
> remedeio: a decisão do corpus continua tua.

- **Fase 1, em Python:** o gerador (C) e a leitura por hash (B), com a compacta (A) só como tamanho.
  Mede-se:
  - palavras e balões por mensagem, para 22, 56 e 96 bytes;
  - tentativas por frase e, depois, o tempo num telemóvel;
  - o detetor de pares e o neural pequeno (`pesquisa/detetor/`), contra um corpus de conversa de
    referência;
  - a ida e volta de todas as mensagens geradas, e o teste do léxico.
- **O corpus de referência é o problema** (secção 4.5). Há três opções:
  - o Tatoeba em português, filtrado para pt-PT. É fraco: são frases soltas;
  - diálogos de teatro em domínio público. A língua é antiga;
  - as tuas próprias conversas, só no teu computador e nunca no repositório. São a melhor referência
    para o teu estilo, mas são dados privados. Decisão tua.
- **Pessoas a ler** (ponto 9): é aqui que conta mais. São 10 conversas verdadeiras e 10 da app,
  misturadas.
- **Metas:**
  - "Chego às 8." em 60 a 90 palavras e em 3 a 5 balões. Só se consegue com a compacta sem chave ou
    com a chave aos bocados: com a chave inteira, são 150 palavras ou mais;
  - o detetor de pares abaixo de 10% nas mensagens inteiras;
  - as pessoas a acertar pouco mais do que ao acaso.
- **Fase 2:** o desenho e os testes da cifra compacta (A), discutidos contigo antes.
- **Fase 3, só com o teu OK:** na app, um estilo novo no fim do enum, o "Responder" com contexto, os
  balões e a ajuda.

## 7. Decisões que são tuas

1. **Um segundo disfarce escrito?** Seria uma exceção à regra do ponto 10: um formato novo só entra
   se substituir um que se escreve.
2. **A cifra compacta (A):** avançar com o desenho? E a catraca anda a cada resposta, a cada k, ou
   com a chave aos bocados? É uma troca entre o tamanho e a recuperação depois de um telemóvel
   comprometido.
3. **A leitura por hash (B, a recomendada) ou como o poema?**
4. **O contexto do par:** escreves os nomes verdadeiros, ou ficam só os sorteados?
5. **O corpus para medir:** qual das três opções?
6. **As senhas combinadas (D):** valem a pena?

## O que NÃO foi pesquisado nem verificado

- O artigo do Meteor não abriu, porque o servidor recusou. O Co-Stega, o Hi-Stega e o RITS só foram
  lidos pelo resumo.
- Da codificação com retorno (Guo e outros), as secções 5 a 7 e as tabelas de capacidade só foram
  lidas por resumo.
- Da revisão de 2026 faltam os anexos, com os pormenores dos problemas em aberto.
- O tamanho das mensagens vem de um estudo de Israel, com dados até 2015. Não há números para
  Portugal nem para hoje. O corpus NUS ABC, que também os teria, não deu números legíveis.
- A conversa privada compacta é só uma conta de bytes, não um desenho. Não tem análise de segurança.
- Nada foi medido num telemóvel, e nada foi mostrado a pessoas.

## Como as contas foram conferidas

- **O instrumento:** o `contas.py` lê as constantes no código (`ConversaPrivada.kt`, `Disguise.kt`,
  `Quinas.kt`). Confere a sua cópia dos degraus, o início dos degraus e o tamanho por dentro contra o
  que o `ConversaPrivadaTest` prende. Se não encontrar ou não bater, pára.
- **Controlo negativo:** cinco cópias estragadas do script param todas:
  - os degraus a dividir por 7;
  - o cabeçalho com menos 1 byte;
  - o Poly1305 com mais 1;
  - o início dos degraus em 32;
  - e em 128.
- **Um erro meu, registado:** na primeira volta, o início dos degraus em 32 não parou. Na conversa
  privada, o corpo tem sempre 63 bytes ou mais, e aí começar em 32 ou em 64 dá os mesmos degraus: era
  um mutante equivalente. Mesmo assim, acrescentei a verificação contra o teste, e agora pára.
- **Controlo positivo:** o script original, pela mesma porta, dá as tabelas.

## Fontes

Lidas a 23-12-2026. "Lida": um agente leu a página e trouxe as citações (ou li eu o PDF). "Resumo":
só o resumo ou o resultado da pesquisa.

- Ziegler, Deng e Rush, "Neural Linguistic Steganography", EMNLP 2019 (lida, versão HTML):
  https://arxiv.org/abs/1909.01496
- Rosenfeld, Sina, Sarne, Avidov e Kraus, "WhatsApp Usage Patterns and Prediction Models" (lida, o
  PDF): https://u.cs.biu.ac.il/~sarit/data/articles/whatsapp-16-3.pdf
- Guo e outros, "Feedback Coding Enables Inference-Time Covert Agentic Communication", 2026 (lida em
  parte; secções 5 a 7 por resumo): https://arxiv.org/abs/2609.24994
- Yan, Chu, Yang e Murawaki, "A Comprehensive Survey on Linguistic Steganography", EMNLP 2026 (lida
  em parte): https://arxiv.org/abs/2608.29077
- Huang e outros, "GSDFuse", 2025 (lida em parte): https://arxiv.org/abs/2505.17085
- Wang e outros, "UP4LS", Expert Systems with Applications, 2025 (lida, o resumo):
  https://arxiv.org/abs/2311.01775
- Kryptos no F-Droid (lida): https://f-droid.org/en/packages/com.kryptos.android/
- Hopper, Langford e von Ahn, "Provably Secure Steganography", CRYPTO 2002 (resumo):
  https://eprint.iacr.org/2002/137
- Liao, Yang, Pang e Huang, "Co-Stega", IH&MMSec 2024 (resumo): https://doi.org/10.1145/3658664.3659657
- "Hi-Stega", ICONIP 2023 (resumo): https://doi.org/10.1007/978-981-99-8073-4_4
- "RITS: Real-Time Interactive Text Steganography Based on Automatic Dialogue Model", ICCCS 2018
  (resumo): https://www.researchgate.net/publication/327617706
- Lin e outros, "Zero-shot Generative Linguistic Steganography", NAACL 2024 (resumo):
  https://arxiv.org/abs/2403.10856
- Kim e outros, "I-BERT: Integer-only BERT Quantization", ICML 2021 (resumo):
  https://arxiv.org/abs/2101.01321
- Gervásio PTPT (resumo): https://huggingface.co/PORTULAN/gervasio-8b-portuguese-ptpt-decoder e o
  de 1 mil milhões citado em https://arxiv.org/abs/2402.12969
- AMALIA, 2026 (resumo): https://arxiv.org/abs/2603.26511
- MultiWOZ-PT (resumo): https://www.rcaap.pt/detail.jsp?id=oai:linguamatica.com:article/431
- Tatoeba, licença dos ficheiros (resumo): https://tatoeba.org/en/downloads
- Rádio Londres e Verlaine (resumo): https://en.wikipedia.org/wiki/Radio_Londres,
  https://en.wikipedia.org/wiki/Chanson_d%27automne, https://www.dday-overlord.com/?p=216383 e
  https://www.neoteo.com/en/secret-messages-on-the-bbc-1944
- 25 de Abril (resumo): https://en.wikipedia.org/wiki/Gr%C3%A2ndola,_Vila_Morena e
  https://www.rtp.pt/noticias/opiniao/felisbela-lopes/25-de-abril-de-74-nos-media-portugueses_1736893
