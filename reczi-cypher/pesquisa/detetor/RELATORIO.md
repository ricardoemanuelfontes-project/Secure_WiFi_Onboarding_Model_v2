# Detetor do disfarce em poema

Ponto 2 do `IDEIAS.md`: pôr um número em "o disfarce não engana a estatística". O poema da 1.7
(`core/Poem.kt`) foi medido contra poesia portuguesa verdadeira. A pergunta é que parte dos poemas
um detetor apanha, e a partir de quantos versos. Esta régua serve também para o poema novo
(ponto 3).

## Resumo

- **Quem só conhece poesia portuguesa** (não tem a app nem exemplos dela) passa, com 1 a 4 versos,
  quase todos os poemas da app: apanha 2% a 14%. Com 8 versos já apanha 63%, com 16 apanha 99% e
  com 32 todos. Uma mensagem curta dá 41 a 61 versos no modo compacto e 99 a 116 no normal, por
  isso é sempre apanhada. O alarme foi afinado para 1% de falsos alarmes, e no teste deu 1% a 3%.
- **Com alguns poemas da app para treinar**, 1 verso chega para apanhar 74% e 2 versos chegam para
  todos.
- **Com a app** (as listas de palavras do `Poem.kt`), 1 verso chega. Só 0,3% dos versos verdadeiros
  dão falso alarme, por exemplo "O frio leve treme." de Ricardo Reis. A partir de 2 versos, nenhum.
- **O que o denuncia:**
  - o mesmo molde de verso repete-se;
  - faltam as palavras mais comuns ("de", "a", "não", "é", "eu", "se") e sobra o "o";
  - nunca há "!", "?", ";", ":", "…" nem "—";
  - quase não rima.
- **O que isto confirma:** o poema atual é camuflagem para olhos, não para máquinas. O
  `THREAT_MODEL.md` já o dizia; agora há números, e uma régua para o poema novo.
- **O poema da 1.8** (ver "O poema da app (1.8)"):
  - passa pelos detetores de forma e pelo modelo neural, mesmo todos juntos;
  - um modelo de pares de palavras sozinho apanha 42% dos trechos de 16 versos e 96% das mensagens
    inteiras;
  - o que o denuncia são as palavras de conteúdo, sorteadas sem ligação entre si, e o próximo passo
    é escolhê-las pelo contexto.

## Que parte apanha cada adversário

O alarme dispara em 1% dos textos verdadeiros de um grupo de obras que não serviu para treinar.
Cada célula mostra que parte dos poemas da app ele apanha e, entre parênteses, a AUC (0,5 é ao
calhas e 1 separa tudo). "Poema inteiro" é o poema completo de uma mensagem (mediana de 103 versos),
comparado com trechos de poesia verdadeira do mesmo tamanho.

| Adversário | 1 verso | 2 versos | 4 versos | 8 versos | 16 versos | 32 versos | Poema inteiro |
|---|---|---|---|---|---|---|---|
| Perfil das palavras pequenas | 0% (0,46) | 0% (0,48) | 0% (0,59) | 1% (0,77) | 13% (0,95) | 75% (1,00) | 86% (0,99) |
| Poucas palavras pequenas | 0% (0,65) | 0% (0,73) | 0% (0,79) | 0% (0,86) | 1% (0,90) | 3% (0,95) | 25% (0,97) |
| Pontuação que nunca aparece | 0% (0,61) | 0% (0,60) | 0% (0,50) | 0% (0,73) | 1% (0,93) | 67% (0,98) | 59% (0,99) |
| Moldes de verso repetidos | 0% (0,50) | 0% (0,50) | 1% (0,59) | 43% (0,91) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
| Falta de rima | 0% (0,50) | 0% (0,56) | 0% (0,82) | 0% (0,89) | 0% (0,91) | 0% (0,91) | 0% (0,92) |
| Falta de métrica | 0% (0,50) | 0% (0,71) | 1% (0,79) | 2% (0,85) | 0% (0,86) | 1% (0,87) | 0% (0,86) |
| Modelo de linguagem de letras | 0% (0,62) | 0% (0,64) | 0% (0,67) | 0% (0,70) | 0% (0,72) | 0% (0,76) | 0% (0,78) |
| Modelo de linguagem de palavras | 3% (0,73) | 6% (0,81) | 16% (0,89) | 43% (0,95) | 76% (0,99) | 97% (1,00) | 100% (1,00) |
| **Todos os anteriores juntos** | **2% (0,70)** | **3% (0,83)** | **14% (0,93)** | **63% (0,98)** | **99% (0,99)** | **100% (1,00)** | **100% (1,00)** |
| Classificador treinado com poemas da app | 74% (0,99) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
| Quem tem a app (listas do `Poem.kt`) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |

Falsos alarmes medidos no grupo de teste:
- **Adversários genéricos:** entre 0% e 3% com até 32 versos, e até 4,4% no poema inteiro.
- **"Todos juntos":** 1,1% a 3,2%.
- **Classificador treinado:** 1,0% a 4,7%.
- **Quem tem a app:** 0,3% com 1 verso e 0% com 2 ou mais.

Ficam acima de 1% quando as obras do grupo de teste são diferentes das do grupo onde se afinou o
alarme. Os valores de cada volta estão em `resultados-poema-1.7.json`.

A rima e a métrica separam bem (AUC de 0,8 a 0,9), mas sozinhas não disparam a 1%. Muita poesia
verdadeira não rima nem tem métrica certa: Caeiro, Reis, Campos, o verso livre. Contam no "todos
juntos" e no classificador treinado.

## O que denuncia o poema

A poesia verdadeira inteira (131 548 versos) contra os 600 poemas da app (60 823 versos):

| | Poesia verdadeira | Poema da app |
|---|---|---|
| Palavras por verso | 6,0 | 6,4 |
| Palavras pequenas (artigos, preposições, pronomes...) | 49% | 40% |
| "de" / "a" / "não" / "é" / "eu" / "se", por 100 palavras | 2,5 / 3,7 / 1,3 / 0,8 / 0,6 / 1,3 | 0 / 0 / 0 / 0 / 0 / 0 |
| "o", por 100 palavras | 3,2 | 16,7 |
| Em 16 versos, versos com um molde repetido | 2,6% | 64% |
| Versos com "!", "?", ";", ":", "…" ou "—" | 29% | 0% |
| Maiúsculas a meio do verso, por 100 versos | 21 | 0 |
| Fim do verso: nada / "," / "." | 31% / 29% / 17% | 50% / 25% / 25% |
| Em 8 versos, versos que rimam | 55% | 2,7% |
| Em 8 versos, versos na métrica mais comum (±1 sílaba) | 88% | 62% |
| Modelo de palavras, bits por palavra (16 versos) | 7,7 | 9,0 |

Um trecho de um poema da app mostra o principal. Cada verso é um dos 14 moldes. Em 8 versos há 9
vezes "o", e nem um "de", "a" ou "não". Em 16 versos, os moldes já se repetem:

    Teme o tesouro simples sob o pacto
    Um começo olha sem tambor,
    Onde o riso mente, o mundo dança
    Meu pinheiro quebra como um marinheiro enevoado.

    Mas o corvo volta com o ferro sonoro
    No telhado mínimo o quarto maldiz,
    Este viajante verde nasce pelo cravo
    Quando o gelo ergue, tropeça o viajante.

Os versos verdadeiros que a app leria são 0,47% (613 em 131 459). São versos curtos feitos só de
palavras das listas, como "O frio leve treme." (Ricardo Reis), "Teu riso ecoa no vale" (Pessoa) e
"O céu profundo anil." (Gonçalves Crespo). É daí que vem o 0,3% de falsos alarmes de quem tem a
app com 1 verso. Com 2 versos seguidos, já não aparece nenhum.

## A régua para o poema novo

O poema novo (ponto 3) mede-se com o mesmo comando, e passa a valer a pena quando o "todos juntos"
deixar de o apanhar. Os alvos saem da tabela de cima:

- **Moldes:**
  - muitos mais;
  - num trecho de 16 versos, os que repetem um molde não devem passar muito dos 2,6% da poesia
    verdadeira.
- **Palavras pequenas** com as frequências do português:
  - à volta de 49% das palavras;
  - "de", "a", "não", "é", "eu" e "se" nas quantidades da tabela;
  - o "o" perto de 3 em 100.
- **Pontuação:**
  - "!", "?", ";", ":", "…" e "—" em cerca de 29% dos versos;
  - os fins de verso com a mistura da poesia;
  - algumas maiúsculas a meio (por exemplo "Deus", "Lisboa", "Maio").
- **Rima e métrica:** só a versão rimada deve chegar a uns 55% de versos que rimam e 88% na métrica.
  O detetor diz qual das duas versões passa melhor (ponto 3, regra 8).
- **Meta:** o "todos juntos" abaixo de 10% com 16 versos e no tamanho de uma mensagem.

Limite honesto: o classificador treinado com exemplos do poema novo deve continuar a apanhá-lo.
Texto feito por moldes deixa sempre marcas que um modelo com exemplos aprende. O objetivo é passar
por filtros que só conhecem a língua, que é o que se encontra em escala.

## O protótipo do poema novo

O poema novo foi desenhado em Python (`pesquisa/poema`) e medido com esta régua antes de passar para
a app. Esta secção mede esse protótipo, no corpus mais pequeno que o modelo neural mediu. O poema que
a app escreve está medido na secção seguinte, no corpus inteiro, e são esses os números que contam. Desde a 1.8 a régua tem também um modelo de linguagem neural (`neural.py`, Qwen2.5-0.5B num
processador comum): mede quantos bits por letra o modelo gasta com o texto e dispara quando o
texto fica longe do normal, para cima (texto sem sentido) ou para baixo (texto previsível de mais).
O modelo neural é lento, por isso esta comparação usa os trechos de poesia verdadeira que ele mediu
(42 102 versos das mesmas 58 obras) e 150 poemas de cada lado; os outros números saem iguais aos de
cima, com pequenas diferenças de amostra.

| Adversário | 1 verso | 4 versos | 8 versos | 16 versos | 32 versos | Poema inteiro |
|---|---|---|---|---|---|---|
| Modelo neural, poema da 1.7 | 0% (0,56) | 2% (0,64) | 5% (0,64) | 10% (0,65) | 17% (0,69) | 3% (0,78) |
| Modelo neural, poema novo | 0% (0,51) | 0% (0,58) | 0% (0,62) | 1% (0,64) | 2% (0,66) | 1% (0,74) |
| Modelo de palavras, poema da 1.7 | 2% (0,61) | 4% (0,68) | 4% (0,73) | 10% (0,81) | 12% (0,86) | 19% (0,93) |
| Modelo de palavras, poema novo | 2% (0,59) | 4% (0,65) | 7% (0,71) | 9% (0,75) | 14% (0,80) | 24% (0,89) |
| **Todos juntos, poema da 1.7** | **0% (0,67)** | **6% (0,90)** | **24% (0,97)** | **71% (0,99)** | **100% (0,99)** | **99% (1,00)** |
| **Todos juntos, poema novo** | **1% (0,53)** | **0% (0,59)** | **0% (0,64)** | **0% (0,68)** | **0% (0,74)** | **3% (0,88)** |
| Classificador treinado, poema da 1.7 | 64% (0,99) | 100% | 100% | 100% | 100% | 100% |
| Classificador treinado, poema novo | 8% (0,76) | 48% (0,95) | 86% (0,98) | 100% | 100% | 100% |

O que mudou, medido sem detetor (poesia verdadeira | poema da 1.7 | poema novo):

| | Poesia | 1.7 | Novo |
|---|---|---|---|
| Palavras pequenas | 48% | 40% | 43% |
| "de" / "a" / "o" / "não" / "que", por 100 palavras | 2,6 / 3,9 / 3,1 / 1,1 / 3,5 | 0 / 0 / 16,7 / 0 / 1,1 | 1,5 / 5,8 / 5,5 / 0,9 / 2,5 |
| Em 16 versos, versos com um molde repetido | 2,8% | 64% | 0,7% |
| Versos com "!", "?", ";", ":", "…" ou "—" | 32% | 0% | 28% |
| Maiúsculas a meio do verso, por 100 versos | 24 | 0 | 17 |
| Em 8 versos, versos que rimam | 56% | 2,8% | 50% |
| Em 8 versos, versos na métrica mais comum (±1) | 87% | 62% | 89% |
| Modelo neural, bits por letra (16 versos) | 2,6 | 2,1 | 2,1 |
| Versos de uma mensagem curta (mediana) | | 104 | 139 |

- **Contra quem só conhece o português**, o poema novo passa neste corpus: o "todos juntos" fica em
  0% até 32 versos e em 3% no poema inteiro, que é o nível dos falsos alarmes. Era 71% com 16 versos.
  No corpus inteiro, o modelo de pares de palavras sozinho apanha muito mais (secção seguinte).
- **O modelo neural não o separa** (1% com 16 versos). O texto é gramatical, e o modelo até o acha
  um pouco mais previsível do que a poesia do corpus, que é antiga e mais difícil para ele.
- **Com exemplos do poema novo para treinar**, apanha-se com 16 versos, como se previa: o texto feito
  por moldes deixa marcas que um classificador aprende (o "a" e o "o" ainda sobram, e o "de" e o "em"
  faltam). Era a meta da régua: passar pelos filtros que só conhecem a língua.
- **Custa versos:** as palavras de ligação e a rima não levam dados, por isso uma mensagem curta dá
  139 versos em vez de 104. O selo v5 arredonda o tamanho (no máximo +12,5%) para não o revelar.

## O poema da app (1.8)

O poema que a app escreve (em Kotlin, com o léxico final) foi medido com a mesma régua no corpus
inteiro: 131 548 versos de 58 obras.

- **Amostras:** 300 poemas de mensagens PGP e 300 da conversa privada, com os mesmos textos.
- **Tamanho:** mediana de 129 e de 69 versos por poema.
- **Quem tem a app** usa as listas do Cancioneiro (`--listas cancioneiro`).

Os valores de cada volta estão em `resultados-poema-1.8.json`.

| Adversário | 1 verso | 2 versos | 4 versos | 8 versos | 16 versos | 32 versos | Poema inteiro |
|---|---|---|---|---|---|---|---|
| Modelo de palavras, poema da 1.7 | 3% (0,73) | 6% (0,81) | 16% (0,89) | 43% (0,95) | 76% (0,99) | 97% (1,00) | 100% (1,00) |
| Modelo de palavras, poema da 1.8 | 2% (0,69) | 5% (0,74) | 12% (0,81) | 22% (0,88) | 42% (0,94) | 70% (0,98) | 96% (1,00) |
| Modelo de palavras, conversa privada | 2% (0,68) | 9% (0,75) | 13% (0,82) | 29% (0,89) | 41% (0,94) | 71% (0,98) | 89% (1,00) |
| **Todos juntos, poema da 1.7** | **2% (0,70)** | **3% (0,83)** | **14% (0,93)** | **63% (0,98)** | **99% (0,99)** | **100% (1,00)** | **100% (1,00)** |
| **Todos juntos, poema da 1.8** | **2% (0,57)** | **2% (0,60)** | **1% (0,63)** | **0% (0,69)** | **0% (0,76)** | **0% (0,85)** | **7% (0,94)** |
| **Todos juntos, conversa privada** | **1% (0,56)** | **2% (0,61)** | **1% (0,64)** | **0% (0,70)** | **0% (0,77)** | **0% (0,85)** | **9% (0,89)** |
| Classificador treinado, poema da 1.7 | 74% (0,99) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
| Classificador treinado, poema da 1.8 | 7% (0,81) | 30% (0,90) | 68% (0,97) | 86% (0,99) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
| Classificador treinado, conversa privada | 11% (0,81) | 30% (0,90) | 56% (0,96) | 91% (0,99) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
| Quem tem a app, poema da 1.8 e conversa | 100% (0,94) | 100% (0,99) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |

Os outros adversários sozinhos (palavras pequenas, pontuação, moldes, rima, métrica, letras) não
apanham nenhum trecho até 32 versos. No poema inteiro, o que mais apanha são os moldes, com 8%.

Falsos alarmes:
- **Quem tem a app:** 12,8% dos versos soltos de poesia verdadeira (11,9% na conversa), 2,9% com 2
  versos, 0,3% com 4 e nenhum a partir de 8. Um verso solto de poesia cabe muitas vezes nas listas.
- **Os outros:** entre 0% e 4,7%.

O que se vê:

- **O adversário mais forte sem a app é o modelo de palavras sozinho.** O "todos juntos" junta as
  raridades de todos os testes (Fisher). Os testes em que o poema novo passa diluem o modelo de
  palavras, por isso juntos apanham menos do que ele sozinho. Quem olhar só para os pares de palavras
  apanha:
  - 42% dos trechos de 16 versos;
  - 96% das mensagens inteiras;
  - 89% na conversa privada, que tem poemas mais curtos.
- **Correção à secção anterior.** O protótipo foi medido nos 42 102 versos que o modelo neural
  mediu. Com menos texto para aprender, o modelo de palavras fica mais fraco:

  | Modelo de palavras, 16 versos | 42 102 versos | Corpus inteiro |
  |---|---|---|
  | Protótipo | 9% | 40% |
  | Poema da app (1.8) | 6% | 42% |
  | Poema da 1.7 | 10% | 76% |

  A comparação entre versões aguenta-se, mas os números absolutos não. "O poema novo passa" só vale
  contra o "todos juntos".
- **Com exemplos do poema**, um classificador apanha-o com 16 versos, como se previa.
- **Tamanho:** "Chego às 8." dá 115 versos no poema da 1.8 e 95 no da 1.7, com uma chave ECC no modo
  normal. Na conversa privada dá 33 versos.

O modelo neural, nos 42 102 versos que mediu (150 poemas de cada lado):

| Adversário | 1 verso | 4 versos | 8 versos | 16 versos | 32 versos | Poema inteiro |
|---|---|---|---|---|---|---|
| Modelo neural, poema da 1.7 | 0% (0,56) | 2% (0,64) | 5% (0,64) | 10% (0,65) | 17% (0,69) | 3% (0,78) |
| Modelo neural, poema da 1.8 | 0% (0,50) | 0% (0,59) | 0% (0,59) | 0% (0,61) | 0% (0,63) | 0% (0,72) |
| Modelo neural, conversa privada | 0% (0,43) | 0% (0,45) | 0% (0,45) | 0% (0,45) | 0% (0,44) | 0% (0,48) |
| Todos juntos com o neural, poema da 1.8 | 1% (0,53) | 0% (0,58) | 0% (0,60) | 0% (0,62) | 0% (0,70) | 1% (0,85) |
| Todos juntos com o neural, conversa privada | 1% (0,50) | 0% (0,55) | 0% (0,57) | 0% (0,58) | 0% (0,66) | 3% (0,72) |

O modelo neural não o separa. O texto é gramatical, e o modelo acha-o mais previsível do que a
poesia do corpus: 2,2 bits por letra, contra 2,6.

Sem detetor (poesia verdadeira | poema da 1.8 | conversa privada):

| | Poesia | Poema da 1.8 | Conversa privada |
|---|---|---|---|
| Palavras pequenas | 49% | 43% | 43% |
| "de" / "a" / "o" / "não" / "que", por 100 palavras | 2,5 / 3,7 / 3,2 / 1,3 / 3,7 | 1,5 / 5,9 / 5,4 / 0,9 / 2,5 | 1,5 / 5,9 / 5,4 / 0,9 / 2,5 |
| Em 16 versos, versos com um molde repetido | 2,6% | 0,5% | 0,6% |
| Versos com "!", "?", ";", ":", "…" ou "—" | 29% | 28% | 27% |
| Maiúsculas a meio do verso, por 100 versos | 21 | 18 | 18 |
| Em 8 versos, versos que rimam | 56% | 50% | 49% |
| Em 8 versos, versos na métrica mais comum (±1) | 88% | 89% | 91% |
| Modelo de palavras, bits por palavra (16 versos) | 7,7 | 8,7 | 8,7 |

### De onde vêm os bits a mais

O modelo de pares foi treinado com dois terços das obras e medido no outro terço e nos poemas da
app. Na poesia verdadeira cada par de palavras custa 8,03 bits; no poema da 1.8, 9,16 (+1,13). Por
tipo de par (C: palavra de conteúdo, F: palavra pequena):

| Par | Poesia: parte dos pares | Poesia: bits | App: parte dos pares | App: bits | Contributo |
|---|---|---|---|---|---|
| C seguida de C ("rei vago", "hotel leal") | 8,3% | 13,7 | 14,3% | 14,9 | +0,98 |
| F seguida de C ("a hera", "do trovão") | 23,3% | 11,6 | 26,7% | 13,2 | +0,83 |
| F seguida de F ("de que", "não me") | 15,5% | 6,5 | 8,4% | 5,5 | −0,55 |
| Os outros (C seguida de F, princípio e fim de verso, palavras raras) | | | | | −0,14 |

- **A causa:** as palavras de conteúdo são sorteadas cada uma por si. Cada palavra sai com uma
  frequência perto da que tem na língua (um pouco achatada), mas falta a ligação entre palavras. Na língua, um nome traz os seus adjetivos e um
  verbo os seus complementos; aqui juntam-se ao acaso. Também há mais pares de duas palavras de
  conteúdo do que na poesia.
- **Por que não se resolve com os moldes:** os moldes já fazem bem a parte das palavras pequenas.
  Os bits a mais estão nas palavras que levam os dados.
- **O próximo passo:** um escritor que escolha cada palavra pelo contexto. O código de Huffman de
  cada palavra passa a depender da palavra anterior, com uma tabela de pares tirada da poesia.
  - Custa uma tabela de pares dentro da app.
  - Os dois telemóveis têm de calcular exatamente as mesmas probabilidades, com aritmética inteira.
  - É um formato novo.

## Como se mediu

### Poesia verdadeira

São 58 obras de poetas portugueses em domínio público (`livros.txt`), com 6 042 poemas e 131 548
versos. A tabela mostra os versos por época e de onde vêm:

| Época | Versos | Poetas e fonte |
|---|---|---|
| Séc. XX | 40 550 | Florbela, Sá-Carneiro, Pessanha, Botto, Pascoaes, Augusto Gil, Feijó, Almada e outros, do Projeto Gutenberg. Fernando Pessoa e heterónimos (2 043 poemas), do Arquivo Pessoa |
| Séc. XIX | 59 871 | Cesário Verde, Antero, Nobre, Junqueiro, Gomes Leal, João de Deus, Garrett, Herculano, os Romanceiros e outros |
| Clássicos (XVI a XVIII) | 31 127 | Camões, Bocage, Tolentino, Gonzaga, Bandarra |

Limpeza (`corpus.py`):

- **O que sai:** o cabeçalho e a licença do Gutenberg, os prefácios e as notas em prosa, os títulos,
  os números, os índices e as epígrafes noutras línguas. Do Pessoa saem também os poemas em inglês e
  em francês.
- **Ortografia:** a antiga passa para a atual ("ella" fica "ela", "n'um" fica "num", "cahir" fica
  "cair", "anno" fica "ano", "lyrio" fica "lirio"). Assim o detetor não separa 1890 de 2026 em vez
  de poesia de disfarce. Nenhuma palavra das listas da app muda com isto.

### Poemas da app

São 600 poemas feitos pelo caminho real (`AmostrasPoemaTest`, com `-Pamostras=<pasta>`):

- mensagem PGP com destinatários escondidos, metade normal (assinada, para o contacto e para mim) e
  metade compacta;
- 3 em 4 com código secreto;
- textos de conversa de 8 a 800 caracteres.

Cada poema foi confirmado a abrir. Têm 41 a 224 versos, com mediana de 103.

Para a 1.8, o mesmo teste escreve o poema novo, com `-Pamostras.estilo=cancioneiro`, e o da conversa
privada, com `-Pamostras.estilo=conversa` (sempre com código). Saíram 300 de cada, com mediana de 129
e de 69 versos. O título sai antes de medir (`tira_titulos.py`), porque a poesia do corpus não tem
títulos.

### Adversários

Os oito primeiros só sabem como é a poesia portuguesa (aprendem-no com um grupo de obras):

- **Perfil das palavras pequenas:** teste G entre as contagens de 228 palavras de classe fechada
  (artigos, preposições, pronomes, conjunções, os advérbios e as formas de "ser", "estar", "ter" e
  "haver" mais comuns) e as da poesia.
- **Poucas palavras pequenas:** quantas faltam em relação ao costume.
- **Pontuação que nunca aparece:** quantos sinais se esperavam dos tipos que não aparecem
  nenhuma vez.
- **Moldes repetidos:** cada verso fica reduzido às palavras pequenas e ao lugar das outras, e
  conta-se quantos versos repetem esse esqueleto no trecho.
- **Rima:** a vogal tónica até ao fim, comparada com os 4 versos à volta.
- **Métrica:** sílabas métricas com sinalefa, contadas até à tónica.
- **Modelos de linguagem:** um de letras (ordem 5, Witten-Bell) e um de pares de palavras
  (Kneser-Ney).
- **Todos juntos:** o método de Fisher sobre os anteriores. Soma quão raro é o texto em cada
  coisa, e dá peso a um texto um pouco estranho em várias coisas ao mesmo tempo.
- **Classificador treinado:** regressão logística sobre todas as medidas, com poemas da app para
  aprender.
- **Quem tem a app:** todas as palavras do trecho estão nas listas ou nas palavras de ligação do
  `Poem.kt`. É o mesmo teste que o `Poem.read` faz para ler. Para a 1.8 (`--listas cancioneiro`),
  são as listas e as palavras fixas do Cancioneiro, tiradas do protótipo em `pesquisa/poema`. Este
  passo precisa do `wordfreq`: sem ele, as listas saem diferentes das da app, e o detetor recusa-se a
  correr.

**Com `--fortes` (1.9).** O modelo de pares junta num só símbolo as palavras que viu menos de 2
vezes, e esse símbolo não custa nada. Por isso confunde duas coisas: pares estranhos e palavras raras
a menos. Encontrado no ponto 7 (`../poema_contexto/RELATORIO.md`). A opção junta três adversários:
- o mesmo modelo de pares, com custo para as raras (log2 de quantas raras o treino viu);
- os modelos de linguagem para os dois lados (também apitam com texto previsível demais);
- o "todos juntos" para os dois lados.

Controlos: sem a opção, o resultado sai idêntico ao de antes; com ela, os nove adversários antigos
dão, um a um, os mesmos números. O "todos juntos" e o classificador mudam, porque passam a contar o
adversário novo.

**Com `--normal-demais` (1.14).** Na fase 1 do ponto 7, o "todos juntos" para os dois lados achava o
poema por contexto mais típico do que a poesia verdadeira (AUC abaixo de 0,5), e ninguém media um
alarme virado para esse lado. A opção junta alarmes só para o lado de baixo, afinados como os outros
em 1% da poesia: um para cada modelo de linguagem (letras, palavras, palavras com custo das raras),
outro para o perfil das palavras pequenas, e um "todos juntos" (Fisher) desses. Os nomes acabam em
"↓". Os números do poema da 1.14 estão na fase 2 do `../poema_contexto/RELATORIO.md`.

### Validação

- **Grupos:** as obras vão para 3 grupos com tamanhos parecidos em cada época. Cada livro conta
  como uma obra, e cada heterónimo do Pessoa também.
- **Papéis:** um grupo treina os modelos, outro afina o alarme (1% de falsos alarmes) e o terceiro
  mede os falsos alarmes e a AUC.
- **Voltas:** os papéis rodam 3 vezes, e o resultado é a média das 3.
- **Classificador treinado:**
  - aprende com metade do grupo de afinação e com um terço dos poemas da app;
  - afina com a outra metade do grupo;
  - mede com outro terço da app.
- **Trechos:**
  - até 8 versos, são versos seguidos dentro do mesmo poema;
  - com mais versos, podem passar de um poema ao seguinte da mesma obra;
  - por cada obra tiram-se 80 trechos de cada tamanho, e por cada poema da app 2.

## Limites

- **O adversário pode ter mais texto.** O modelo de palavras melhorou muito de 42 mil para 131 mil
  versos. Treinado com mais poesia, ou com texto de hoje, apanharia ainda mais. Contra quem tiver
  muito texto, o poema da 1.8 não chega.
- **Modelos de linguagem:** os n-gramas são treinados com uns 44 000 versos, e o neural é pequeno
  (0,5 mil milhões de parâmetros) e treinado sobretudo com texto moderno. Um modelo grande, ou um
  treinado com poesia, pode separar melhor; e a poesia do corpus é antiga, o que o confunde. Um
  corpus de poesia de hoje daria uma medida mais justa.
- **Pessoas a ler:** não foram medidas. O olho humano é o adversário para que o poema foi feito,
  mas sem leitores não há número honesto.
- **A poesia verdadeira é canónica:** vai do século XVI ao XX, e a ortografia foi aproximada à atual
  sem ficar perfeita. Faltam poemas de hoje, e poemas que as pessoas mandam umas às outras. Uma
  amostra mais moderna pode subir ou baixar os falsos alarmes.
- **Falsos alarmes acima de 1%:** por vezes chegam a 2% ou 4%, porque um grupo de obras não
  representa bem o outro. Um filtro a sério sofre do mesmo.
- **O que nenhum detetor de texto vê:** um poema de 100 versos numa conversa já chama a atenção,
  seja qual for o texto. Encurtar as mensagens (ponto 4) ajuda nas duas coisas.

## Repetir

```sh
python3 -I obter_corpus.py dados          # ~25 min: Gutenberg e Arquivo Pessoa, devagar
python3 -I corpus.py dados                # dados/corpus.jsonl
cd ../../core && gradle --offline test --tests app.reczi.pgp.core.AmostrasPoemaTest -Pamostras=$PWD/../pesquisa/detetor/dados
cd ../pesquisa/detetor && python3 -I detetor.py dados/corpus.jsonl dados/poemas-app.txt --nome "Poema da 1.7" --json resultados-poema-1.7.json
```

Com o modelo neural (precisa do onnxruntime, do tokenizers e da pasta do modelo, ver `neural.py`):

```sh
venv/bin/python -I neural.py <modelo> corpus dados/corpus.jsonl dados/neural-corpus.jsonl
venv/bin/python -I neural.py <modelo> poemas dados/poemas-app.txt dados/neural-app.jsonl --max 150
python3 -I detetor.py dados/neural-corpus.corpus.jsonl dados/poemas-app.txt --neural dados/neural-corpus.jsonl --neural dados/neural-app.jsonl --nome "Poema"
```

Para a 1.8 (com o `wordfreq` instalado, para as listas do Cancioneiro):

```sh
cd ../../core
gradle --offline test --tests app.reczi.pgp.core.AmostrasPoemaTest -Pamostras=$PWD/../pesquisa/detetor/dados -Pamostras.estilo=cancioneiro -Pamostras.n=300
gradle --offline test --tests app.reczi.pgp.core.AmostrasPoemaTest -Pamostras=$PWD/../pesquisa/detetor/dados -Pamostras.estilo=conversa -Pamostras.n=300
cd ../pesquisa/detetor
python3 -I tira_titulos.py dados/poemas-app-18.txt dados/app18.txt
python3 -I tira_titulos.py dados/poemas-conversa-18.txt dados/conversa18.txt
venv/bin/python -I detetor.py dados/corpus.jsonl dados/app18.txt --nome "Poema da 1.8 (app)" --listas cancioneiro
venv/bin/python -I detetor.py dados/corpus.jsonl dados/conversa18.txt --nome "Conversa privada em poema (1.8)" --listas cancioneiro
```

O detetor sem o modelo neural demora cerca de um minuto e só precisa do Python 3 e do numpy; o modelo
neural mede umas 370 fichas por segundo num processador comum (uns 10 minutos por 150 poemas). Os números mudam um pouco de corrida
para corrida, porque os poemas da app são novos de cada vez, mas as conclusões não mudam.
