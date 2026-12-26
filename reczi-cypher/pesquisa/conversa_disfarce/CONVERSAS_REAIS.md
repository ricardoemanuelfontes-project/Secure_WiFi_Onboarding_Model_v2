# Como são as conversas por mensagem, e o que pedem a um segundo disfarce

Pesquisa de 24 de dezembro de 2026, pedida assim: "pesquisa como são feitas conversas por SMS longas
(envio + resposta) para que tenhamos um segundo disfarce mais parecido a ser msgs enviadas por humanos.
Sobre os vários tópicos de vida, de futebol, política, etc., em que o disfarce aleatoriamente escolhe um
tópico, mas que a clicar responder gere uma resposta à msg disfarce com lógica e nexo."

**Os outros documentos:**
- O [PESQUISA.md](PESQUISA.md) já tem os números do tamanho das mensagens de WhatsApp (Rosenfeld e
  outros) e a esteganografia em conversa. Não se repetem aqui.
- O [FASE1.md](FASE1.md) mede o protótipo.

Isto é só pesquisa. **Não mexe na app.**

## Em poucas linhas

- **A ideia faz sentido, e é quase exatamente a ideia C.** O protótipo da fase 1 já a faz:
  - cada par tem 4 temas, sorteados de 7;
  - o "Responder" começa pelo tema da mensagem recebida e responde primeiro à pergunta, se a houver.
- **Uma conversa longa verdadeira é longa porque tem muitas voltas curtas,** e não porque alguém
  escreve um texto comprido. Por mensagem:

  | Onde | Tamanho |
  |---|---|
  | SMS de estudantes de Cardiff, no País de Gales (artigo de 2003) | cerca de 14 palavras |
  | WhatsApp na Suíça (2014) | cerca de 30 letras, com três em cada quatro mensagens de 9 pedaços ou menos |
  | WhatsApp em Israel (até 2015) | 5 a 7 palavras |

  Para levar "Chego às 8." (22 bytes), o protótipo precisa de cerca de
  213 palavras (FASE1.md, tabela 3). Isso são 15 a 40 mensagens normais, todas da mesma pessoa e
  seguidas.
- **Há três saídas, e nenhuma é grátis** (secção 4):
  - assumir as mensagens compridas, como quem põe a conversa em dia;
  - repartir a mensagem secreta por várias voltas da conversa;
  - um gerador neural, que esconda mais bits em cada palavra.
- **Temas:**
  - **futebol: sim, com cuidado.** Nada de resultados, que são números. Nada de "marcar", que também
    é marcar um encontro. Nada de nomes de jogadores, que envelhecem numa época;
  - **política: não aconselho.** Precisa de notícias atuais, e a app não tem Internet. E vem cheia de
    palavras proibidas ou com duplo sentido.
- **O que mais se faz por SMS é combinar encontros e horas,** e é justamente o que o disfarce não pode
  usar. É uma falta que se nota, e não tem solução fácil.

## 1. O que se sabe das conversas por mensagem

### 1.1 O tamanho

- **SMS** (Thurlow e Brown, 2003): 544 mensagens de 135 estudantes da Universidade de Cardiff, no
  País de Gales. O resumo do artigo diz 159, e o corpo diz 135.
  - Em média, cerca de 14 palavras e 65 caracteres (a mediana é 55).
  - Cerca de três abreviaturas por mensagem, ou seja, 18,75% do texto.
- **WhatsApp na Suíça** (Ueberwasser e Stark, 2017): 617 conversas, 763.650 mensagens e 5.543.692
  pedaços (palavras, pontuação e emojis), recolhidos em junho e julho de 2014.
  - "For all languages, the average length of the messages is around thirty characters."
  - Um quarto das mensagens tem menos de 8 caracteres, metade menos de 20, e três quartos menos de 38.
  - Três quartos das mensagens têm 8 ou 9 pedaços ou menos (12 em romanche).
- **WhatsApp em Israel** (Rosenfeld e outros, já no PESQUISA.md): dois terços das mensagens têm 5
  palavras ou menos, e menos de 4% passam das 20.
- **Em Portugal, não encontrei nenhum corpus público** de SMS nem de WhatsApp em português europeu. Os
  que aparecem são do Brasil.
  - Há um estudo português sobre SMS de alunos do 2.º e 3.º ciclos, na revista Interacções, mas o
    servidor deu erro das duas vezes e não o li.

### 1.2 Para que servem

Thurlow e Brown dividiram as SMS em nove funções:
- informativa e prática;
- informativa e de relação;
- combinar (prático);
- combinar (social);
- saudação;
- manter a amizade;
- romântica;
- sexual;
- correntes.

**O que dizem em texto:**
- pelo menos dois terços das mensagens eram de relação;
- as informativas eram "as little as 15%";
- 22% das mensagens tinham mais de uma função.

As percentagens de cada função estão numa figura que não consegui ler.

**Para aqui, duas coisas:**
1. **Quase tudo o que se escreve é sobre as pessoas e a relação:** "como estás", novidades de quem se
   conhece, conversa miúda. É isso que a ideia C imita: família, amigos, animais, casa, saúde.
2. **Combinar encontros é uma das funções principais, e o disfarce não a pode usar.** Hoje, amanhã,
   horas, dias, "encontro" e "combinar" estão proibidos, porque são as palavras de um sinal
   escondido.
   - Uma conversa comprida sem nada disto é rara, e um leitor atento pode reparar.
   - Uma saída meio caminho seria combinar sem hora nem lugar ("Depois diz-me qualquer coisa"). Mas
     até isso cheira a combinação.
   - Fica proibido, a não ser que decidas outra coisa.

### 1.3 Como se organizam

- **Pergunta e resposta:** numa conversa, uma pergunta pede uma resposta, e a resposta vem primeiro.
  É o que a análise da conversa chama par adjacente.
- **Nas mensagens, as voltas baralham-se** (Chen e Chen, 2023, sobre conversas no WeChat):
  - quem escreve não vê o outro a escrever, e as respostas desencontram-se: "This inability may lead
    to apparently messy turn taking";
  - mas os pares de pergunta e resposta continuam a encontrar-se;
  - **entre pessoas próximas, uma volta parte-se em várias mensagens seguidas:** "sending a series of
    broken or fragmental messages in continuous turns rather than a complete message in one single
    turn occurs in very relaxing chatting between familiar or intimate interlocutors."
- **Isto justifica partir a mensagem em balões,** como a ideia C faz. Mas não encontrei nenhum estudo
  com números de quantas mensagens alguém manda seguidas. Procurei.
- **A resposta da ideia C segue esta ordem:**
  1. uma resposta curta à pergunta, se houve pergunta ("Claro!", "Ainda não");
  2. um comentário ao tema que veio;
  3. as novidades de quem responde (um bloco novo, com outro tema ou outra pessoa);
  4. às vezes, uma pergunta de volta.

  Na medida da fase 1 (FASE1.md, tabela 4), as 64 mensagens recebidas que acabavam numa pergunta
  tiveram todas uma resposta curta primeiro. A resposta começou pelo tema certo em 264 de 300 (88%). As
  falhas vêm de quem responde ler mal o tema, e estão explicadas no FASE1.md, secção 6.

## 2. Os temas

**O protótipo tem 7 temas:** horta, cozinha, cultura, animais, casa, rua e saúde.
- Cada par tem 4, sorteados.
- A resposta começa pelo tema que veio.
- O animal só é "meu" na boca do dono. Quem não é dono pergunta por ele.

**Cada tema precisa de milhares de frases diferentes em cada lugar com bits.**
- A k = 10, um lugar precisa de cerca de 12 bits de entropia mínima.
- Na medida do FASE1.md (tabela 1), a horta, a cozinha e a cultura chegam, e a casa fica à justa.
- Os animais (10,3), a rua (9,2) e a saúde (9,1) não chegam.

**Um tema novo só vale se tiver o tamanho da horta.**

### 2.1 Futebol: sim, com cuidado

Pus 65 palavras de futebol contra as listas proibidas do projeto (a do poema e a da conversa), com um
script. Só três caíram: "segunda" (de "segunda parte"), "domingo" e "ontem". **Mas a lista não chega.**
À mão, saem também:

| Palavra | Porquê |
|---|---|
| "marcar", "marcou" | Também é marcar um encontro, como "combinar". Usar "meter um golo" |
| "transferência" | Também é de dinheiro |
| "bilhete", "aposta" | Comércio e jogo a dinheiro |
| "cartão" | Também é o cartão do banco |
| "defesa", "expulso" | Também se dizem num tribunal |
| "claque" | Puxa por violência e polícia |
| "intervalo" | Um momento, quase uma hora marcada |
| "Porto", "Braga" | São clubes, mas também são cidades, ou seja, lugares. O Benfica e o Sporting não têm esse problema |

**E há três regras:**
- **Nada de resultados.** Os números estão proibidos, por extenso também. Fica "ganhámos à rasca",
  "levámos uma goleada", "empatámos outra vez".
- **Nada de nomes de jogadores nem de treinadores.** Mudam todas as épocas, e uma mensagem com o nome
  de alguém que já saiu do clube tem data. Fica "o guarda-redes", "o miúdo novo", "o nosso
  treinador".
- **Nada de "o jogo de domingo" ou "de ontem".** Fica "o último jogo", ou só "o jogo".

**Para dar nexo:** o clube de cada pessoa entra no contexto do par (como os amigos e o animal), e quem
responde fala do mesmo clube.

### 2.2 Política: não aconselho

- **Precisa de notícias atuais:** nomes, casos, eleições. A app não tem Internet, por isso o que
  escrevesse ficava datado. E uma conversa sobre um caso de há dois anos chama a atenção.
- **Vem cheia de palavras proibidas.** Das 29 que testei, 5 já estão nas listas: tribunal, juiz,
  polícia, crime e prisão.
  - À mão, saem ainda as de dinheiro ("impostos", "salário", "inflação") e as de juntar gente
    ("manifestação", "greve", "campanha").
  - Fica pouco mais do que "o governo" e "as notícias".
- **Falar de política pode, por si só, chamar a atenção** de quem lê.

**A decisão é tua.** Eu não a punha.

### 2.3 Outros temas que cabem

Cabem temas sem números, sem encontros e sem dinheiro:
- **a escola dos filhos ou dos sobrinhos:** sem notas, que são números;
- **o trabalho, em geral:** sem "reunião", que está proibida;
- **o carro e a oficina;**
- **o exercício:** correr, o ginásio;
- **viagens já feitas:** sem datas nem cidades.

Cada um tem de chegar ao tamanho da horta. É trabalho de escrita, e cada palavra passa pelo teste do
léxico.

## 3. O protótipo comparado com isto

Na medida completa do FASE1.md (tabela 3), "Chego às 8." a 22 bytes e k = 10 sai com 213 palavras
em média (de 186 a 242), partidas em 15 balões. São 0,83 bits por palavra, menos de metade dos 1,95
da conversa da 1.6.

O PESQUISA.md já esperava isto: "cada regra que dá nexo tira escolhas". Uma mensagem verdadeira tem
5 a 14 palavras. **Uma mensagem disfarçada é sempre um testamento.**

## 4. As três saídas

1. **Assumir as mensagens compridas.**
   - A mensagem comprida de quem põe a conversa em dia existe: "Desculpa o testamento, mas tinha
     tanta coisa para te contar". Menos de 4% das mensagens passam das 20 palavras, mas entre família
     que fala pouco não é estranho.
   - É barato, e o resto fica como está.
   - Mas, se todas as mensagens do par forem testamentos, isso também é um padrão.
2. **Repartir a mensagem secreta por várias voltas.**
   - Cada mensagem leva um bocado. A resposta da outra pessoa, gerada pela app dela, segue a conversa
     (e pode levar os bocados dela).
   - Parece uma conversa a sério: voltas curtas e alternadas.
   - Mas "Chego às 8." pode precisar de 5 a 10 voltas, e as duas pessoas têm de ir respondendo até
     a mensagem estar completa.
   - Quem lê tem de juntar os bocados de várias mensagens.
   - É um protocolo novo: tem de ser desenhado e discutido contigo antes, como a cifra compacta.
3. **Mais bits por palavra, com um gerador neural** (ideia E do PESQUISA.md).
   - Com 3 bits por palavra, os 22 bytes cabiam em cerca de 60 palavras (tabela 3 do PESQUISA.md).
   - Mas precisa de um modelo de português europeu no telemóvel, com contas só em inteiros, e é um
     projeto grande.

As três podem juntar-se. Por exemplo, a saída 1 já, a 3 mais tarde.

## 5. Propostas (decisões tuas)

1. **O futebol como oitavo tema,** com o clube de cada pessoa no contexto do par e as regras da
   secção 2.1. A política fica de fora.
2. **Enriquecer a saúde, a rua e os animais,** ou tirá-los quando k = 10.
3. **Corrigir o perfil das palavras pequenas:** mais "não", "é" e "eu", e mais perguntas (FASE1.md,
   secção 5). Mede-se depois, e marca-se como afinado contra o detetor.
4. **Estudar a saída 2 (várias voltas) no papel,** antes de qualquer código.
5. **O corpus continua a ser o que falta:** mensagens verdadeiras em português europeu (a decisão 5
   do PESQUISA.md). As tuas, só no teu computador, seriam a melhor referência.

## O que NÃO foi verificado

- **Nenhum número é de Portugal:** são do País de Gales (SMS, artigo de 2003), da Suíça (WhatsApp, 2014) e de
  Israel (WhatsApp, até 2015). Os hábitos mudaram desde então: há mais áudio e mais emojis.
- **Thurlow e Brown:** as percentagens de cada função estão numa figura que não li. A conclusão
  (secção 4 do artigo) também não a li: só o resumo e o corpo.
- **Chen e Chen:** só li cerca de 40% do texto. O resto veio num resumo. São 25 conversas escolhidas à
  mão, sem números.
- **O estudo português da revista Interacções:** não o li (erro do servidor).
- **Quantas mensagens alguém manda seguidas:** não encontrei números.
- **As palavras de futebol e de política:** testei-as contra as listas, mas nenhuma frase foi escrita
  nem medida. As exclusões feitas à mão são juízo meu.

## Fontes

- Thurlow, C., com Brown, A. (2003), "Generation Txt? The sociolinguistics of young people's
  text-messaging", Discourse Analysis Online: [artigo](https://extra.shu.ac.uk/daol/articles/v1/n1/a3/thurlow2002003-paper.html),
  [secção 2](https://extra.shu.ac.uk/daol/articles/v1/n1/a3/thurlow2002003-03.html),
  [secção 3](https://extra.shu.ac.uk/daol/articles/v1/n1/a3/thurlow2002003-04.html).
- Ueberwasser, S., e Stark, E. (2017), "What's up, Switzerland? A corpus-based research project in a
  multilingual country", Linguistik Online 84(5): [texto](https://bop.unibe.ch/linguistik-online/article/download/3849/5833?inline=1).
- Chen e Chen (2023), "The naturalness of Chinese online chatting: Organization and
  recontextualization", Frontiers in Communication 8:994192: [texto](https://www.frontiersin.org/journals/communication/articles/10.3389/fcomm.2023.994192/full).
- Rosenfeld e outros, "WhatsApp Usage Patterns and Prediction Models": no PESQUISA.md.
- As listas proibidas: `CancioneiroTest.BANNED` e `gerador.CONVERSA_PROIBIDAS`. O script que testou as
  palavras dos temas ficou fora do repositório, porque é de uma só vez. Faz o mesmo que o teste do
  léxico em `testes.py`.
