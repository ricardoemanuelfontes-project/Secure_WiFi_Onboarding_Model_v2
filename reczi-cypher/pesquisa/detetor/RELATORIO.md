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
  `Poem.kt`. É o mesmo teste que o `Poem.read` faz para ler.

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

- **Modelos de linguagem simples:** são n-gramas treinados com uns 44 000 versos. Um modelo neural
  apanharia mais cedo, sobretudo no poema novo, que terá gramática certa sem sentido de conjunto.
  Deve juntar-se à régua antes de medir o ponto 3. Um modelo pequeno, que corra num processador
  comum, chega.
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

Demora cerca de um minuto. Só precisa do Python 3 e do numpy. Os números mudam um pouco de corrida
para corrida, porque os poemas da app são novos de cada vez, mas as conclusões não mudam.
