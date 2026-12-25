# Ponto 7: o poema que escolhe cada palavra pela anterior (pesquisa na 1.9, na app na 1.14)

**Estado:** a fase 1 (1.9) foi só pesquisa em Python. A fase 2 passou para a app na 1.14, como poema
v6: está no fim deste relatório, em "Fase 2". O texto da fase 1 fica como estava, com as correções
assinaladas.

## A pergunta

No corpus inteiro, o modelo de pares de palavras apanhava o poema da 1.8 em 42% dos trechos de 16
versos. A pergunta do ponto 7: escolher cada palavra de dados pela palavra que vem antes dela no verso
baixa isso para menos de 10%, sem alongar muito as mensagens?

## Como se mediu

- **Divisão justa.** O gerador usa as obras de H1 (31 obras, 74 002 versos) e o detetor as de H2 (27
  obras, 72 137 versos). Nenhuma obra está dos dois lados.
- **Instrumento conferido antes de medir.** Num venv com o wordfreq 3.1.1, o `exportar.py` dá o
  léxico da app byte a byte. Gerar outra vez com a mesma semente dá os mesmos ficheiros, byte a byte
  (conferido na E0 e na E1).
- **Ida e volta.** Cada um dos 300 poemas de cada experiência passa pela ida e volta (o leitor
  recupera os bytes) antes de contar.
- **Tamanho medido pelo leitor:** bytes de dados por verso. A mediana de versos por poema não serve
  para comparar. O tamanho de cada mensagem é sorteado com o mesmo gerador do poema, e a mediana salta
  entre duas classes de tamanho.
- **Comparação volta a volta.** O detetor roda 3 vezes (as obras de H2 mudam de grupo). As obras de
  cada grupo são as mesmas em todas as experiências (conferido nos JSON: iguais nas 9 corridas em H2
  e nas 2 em H1), por isso dá para comparar volta a volta, e não só as médias.

## O instrumento tinha um defeito

O modelo de pares do detetor junta num só símbolo as palavras que viu menos de 2 vezes no treino, e
esse símbolo não custa nada. Um texto com mais palavras raras parece, por isso, mais normal, e um com
menos parece mais estranho. Era por isso que a E1 parecia pior do que a E0. A E1 usa os pesos da
poesia e tem menos raras: 14,4% contra 18,2% na poesia.

A correção é a opção `--fortes` do `../detetor/detetor.py`, que junta:
- um modelo de pares com custo para as raras: log2 de quantas raras o treino viu, que é o custo de
  dizer qual delas é;
- os modelos de linguagem e o "todos juntos" também para os dois lados, que apanham texto previsível
  demais.

Controlos:
- sem `--fortes`, o JSON inteiro sai idêntico ao de antes da alteração;
- com `--fortes`, os nove adversários antigos dão, um a um, exatamente os mesmos números. O "todos
  juntos" e o classificador mudam, porque passam a contar o adversário novo.

Os dois modelos de pares são adversários legítimos, e o disfarce tem de passar nos dois: na prática,
o antigo apanha "palavras raras a menos".

## Resultados (detetor em H2)

| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | todos juntos, dois lados, 16 | palavras, poema inteiro | com custo das raras, inteiro | palavras raras | bits por palavra de dados | bytes por verso |
|---|---|---|---|---|---|---|---|---|---|---|
| E0: o poema da 1.8 (pesos do wordfreq) | 22% [3–39] (0.79) | 6% [0–14] (0.76) | 18% [1–32] (0.69) | 1% [0–2] (0.64) | 0% [0–0] (0.41) | 58% [1–94] (0.89) | 24% [0–55] (0.84) | 17.7% (poesia 18.4%) | 7.64 | 3.14 |
| E1: pesos da poesia de H1 | 32% [8–49] (0.88) | 4% [0–7] (0.71) | 21% [6–36] (0.78) | 3% [0–6] (0.66) | 0% [0–0] (0.45) | 67% [17–98] (0.97) | 15% [0–33] (0.78) | 14.4% (poesia 18.2%) | 7.75 | 3.22 |
| E2: contexto, alfa 0,6 | 34% [10–60] (0.89) | 1% [0–4] (0.63) | 24% [4–43] (0.79) | 2% [0–3] (0.64) | 0% [0–0] (0.45) | 73% [22–99] (0.99) | 6% [0–18] (0.69) | 12.9% (poesia 18.3%) | 7.26 | 3.00 |
| E2: contexto, alfa 0,3 | 25% [2–50] (0.86) | 2% [0–5] (0.68) | 22% [2–45] (0.75) | 3% [0–4] (0.63) | 0% [0–0] (0.40) | 66% [12–98] (0.97) | 7% [0–18] (0.72) | 14.3% (poesia 17.7%) | 7.41 | 3.04 |
| E2: contexto, alfa 0 | 14% [2–26] (0.78) | 2% [0–6] (0.67) | 8% [1–14] (0.64) | 2% [0–3] (0.58) | 0% [0–0] (0.35) | 42% [1–90] (0.90) | 10% [0–29] (0.74) | 16.1% (poesia 18.3%) | 7.46 | 3.01 |
| E2: contexto, alfa 0, mu 60 | 13% [1–23] (0.76) | 4% [0–8] (0.70) | 7% [0–13] (0.63) | 1% [0–2] (0.60) | 0% [0–0] (0.35) | 42% [0–74] (0.86) | 13% [0–35] (0.76) | 17.0% (poesia 17.9%) | 7.76 | 3.11 |

Em cada célula: a parte apanhada com o alarme afinado para 1% de falsos alarmes (média das 3 voltas), entre parênteses retos o intervalo entre voltas, e entre parênteses a AUC.

Volta a volta, 16 versos (parte apanhada em cada uma das 3 voltas):

| Experiência | palavras | palavras_raras | palavras± |
|---|---|---|---|
| E0: o poema da 1.8 (pesos do wordfreq) | 39/3/24 | 0/14/3 | 32/1/20 |
| E1: pesos da poesia de H1 | 49/8/38 | 0/7/4 | 36/6/22 |
| E2: contexto, alfa 0,6 | 60/10/32 | 0/4/0 | 43/4/25 |
| E2: contexto, alfa 0,3 | 50/2/23 | 0/5/0 | 45/2/18 |
| E2: contexto, alfa 0 | 26/2/13 | 0/6/1 | 14/1/10 |
| E2: contexto, alfa 0, mu 60 | 23/1/15 | 0/8/5 | 13/0/7 |

## Um adversário que treina nas mesmas obras que o gerador (H1)

As obras de H1 são públicas. Um adversário que as use pode achar o poema previsível demais, porque os
pares vêm de lá. O resultado:

| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | todos juntos, dois lados, 16 | palavras, poema inteiro | com custo das raras, inteiro | palavras raras | bits por palavra de dados | bytes por verso |
|---|---|---|---|---|---|---|---|---|---|---|
| E0: o poema da 1.8 | 14% [5–24] (0.86) | 3% [0–6] (0.78) | 5% [3–8] (0.72) | 2% [0–4] (0.68) | 0% [0–0] (0.39) | 60% [47–72] (0.97) | 10% [0–28] (0.83) | 15.7% (poesia 16.6%) | 7.64 | 3.14 |
| E2: contexto, alfa 0 | 7% [4–10] (0.79) | 0% [0–0] (0.62) | 5% [3–8] (0.61) | 1% [0–2] (0.57) | 0% [0–0] (0.29) | 26% [13–44] (0.91) | 2% [0–5] (0.66) | 14.1% (poesia 16.4%) | 7.46 | 3.01 |

Em cada célula: a parte apanhada com o alarme afinado para 1% de falsos alarmes (média das 3 voltas), entre parênteses retos o intervalo entre voltas, e entre parênteses a AUC.

Volta a volta, 16 versos (parte apanhada em cada uma das 3 voltas):

| Experiência | palavras | palavras_raras | palavras± |
|---|---|---|---|
| E0: o poema da 1.8 | 14/5/24 | 6/0/3 | 3/5/8 |
| E2: contexto, alfa 0 | 6/4/10 | 0/0/0 | 3/4/8 |

Contra este adversário, a E2 não fica previsível demais: o modelo de pares para os dois lados dá o
mesmo que no poema da 1.8, e os outros dão menos.

## O que se conclui

- **Escolher cada palavra pela anterior quase resolve o modelo de pares com custo das raras.** A 16
  versos, apanha 1% a 4% dos poemas da E2 (o alarme dispara em 1% da poesia verdadeira), contra 6%
  no poema da 1.8. Mas a AUC fica entre 0,63 e 0,70: ainda há diferença, só que pequena demais para
  um alarme com poucos falsos alarmes.
- **O que falta é vocabulário raro.** O léxico tem 1 257 palavras de dados (700 substantivos, 279
  adjetivos e 278 verbos), e são palavras comuns. Com os pesos da poesia, o poema usa menos palavras
  raras do que a poesia verdadeira, e o adversário antigo apanha isso. **Corrigido na fase 2:** isto
  vale para os pesos da poesia (E1), mas não para a E2 com alfa 0, que já tem as raras da poesia. O
  que a denunciava era a mistura: palavras de conteúdo a mais e pequenas a menos (ver "Fase 2").
- **Pesos iguais para todas as palavras do léxico (alfa 0)** quase acertam a parte de raras (16,1%,
  contra 18,3% na poesia). Nos três modelos de palavras, nunca ficam acima da 1.8: volta a volta,
  ficam abaixo em 7 dos 9 casos e iguais nos outros 2. As médias a 16 versos:
  - adversário antigo: 14% (1.8: 22%);
  - com custo das raras: 2% (6%);
  - para os dois lados: 8% (18%).
- **A meta ainda não está cumprida:** menos de 10% em todos. O adversário antigo fica nos 13% a 14%.
  (Na fase 2, o poema v6 fica em 1%.)
- **Custo, na variante alfa 0:** uns 4% mais versos (3,01 bytes de dados por verso, contra 3,14).
- **A tabela de pares para a app** teria 32 704 pares (contexto, palavra) em 5 793 contextos: 178 KB
  num formato binário simples, 89 KB com gzip. Só com os pares vistos pelo menos 2 vezes, ficam
  9 211 pares em 950 contextos: 43 KB, ou 24 KB com gzip (`tamanho_tabela.py`). Não se mediu quanto
  a poda muda os resultados.
- **À vista**, os versos da E2 parecem-me mais poesia, mas é só a minha leitura (medir isso é o
  ponto 9). Para não escolher à mão, eis a primeira estrofe do primeiro poema das duas amostras, que
  escondem a mesma mensagem (432 bytes):
  - 1.8: "(as palavras magras voltam) / E parte a chave, e mora o vinho / E a praça, sozinha, falha, /
    A água tarda num carinho";
  - E2, alfa 0: "Dá-me este instante morno, dá-me o fogo / Uns mundos em que partia / E a lira humana,
    e um nome fresco, / Era o pastor do centro que resistia!".

  Nesta mensagem, o poema da 1.8 tem 145 linhas e o da E2 tem 157. Na média de todas, são os 4%.

## Resultados negativos

1. **A primeira análise foi deitada fora.** Foi feita sem o wordfreq instalado, e o gerador dava
   outro poema sem avisar. O `verso.py` e o detetor passaram a recusar correr sem ele.
2. **A hipótese "as raras grátis favorecem a 1.8" estava errada.** A 1.8 usa quase tantas raras como
   a poesia (17,7% contra 18,4%). O custo das raras até torna o detetor mais fraco contra a 1.8: 6%,
   contra 22%.
3. **Os pesos da poesia sozinhos (E1) pioram** contra o adversário antigo: 32%, contra 22%.
4. **O custo em versos estava sobrestimado.** O teste de 5 poemas da E2 sugeria 50% mais versos;
   medido pelo leitor nos 300 poemas de cada amostra, são 1% a 5%, conforme a variante.
5. **A primeira versão do leitor da E2 falhava a ida e volta.** A rima forçada é sempre no singular, e
   o número tem de ficar fixo antes das chaves de contexto. Foi encontrado pela própria ida e volta.
6. **A primeira versão deste relatório (commit `997a5ed`) exagerava em três sítios.** Foi apanhado ao
   conferir a prosa contra as tabelas:
   - dizia que a E2 com alfa 0 ficava abaixo da 1.8 "nas 3 voltas", mas são 7 casos abaixo e 2 iguais;
   - dizia "perto do acaso", mas a AUC de 0,63 a 0,70 diz que ainda há diferença;
   - dava um tamanho da tabela que nenhum script tinha medido. Agora é medido pelo
     `tamanho_tabela.py`.

   Os versos de exemplo também foram trocados: eram escolhidos à mão, e dois deles eram de outra
   variante.

## O que NÃO foi medido

- **O modelo neural (Qwen2.5-0.5B) na E2.** Na 1.8 já não separava o poema da 1.8.
- **Um adversário "normal demais".** No "todos juntos para os dois lados", a E2 é mais típica do que
  a poesia verdadeira (AUC 0,35 em H2 e 0,29 com o adversário em H1). A 1.8 também, mas menos (0,41 e
  0,39). Ainda não se mediu quanto apanha um alarme virado para esse lado.
- **Pessoas a ler** (ponto 9). A leitura dos versos foi só minha, em poucos poemas.
- **Trigramas ou modelos maiores do lado do adversário:** só se mediram pares.
- **O tamanho do corpus.** O detetor só tem metade do corpus (27 obras), e os números ficam mais
  baixos do que os da 1.8 no corpus inteiro (42% a 16 versos), provavelmente porque treina com menos
  poesia. Só servem para comparar as experiências entre si.
- **A versão em Kotlin:** não existia na fase 1. Na fase 2 existe (ver "Fase 2").

## O que fazer a seguir (precisa da tua decisão)

1. **Mais variantes** para baixar o adversário antigo dos 10%: por exemplo, dar a cada lista a mesma
   parte de palavras raras que a poesia tem.
2. **Medir com o modelo neural e com o alarme "normal demais".**
3. **Se os números chegarem lá, um formato novo de poema (v6),** que substitui o v5 na escrita (o v5
   continua a abrir para sempre). A tabela de pares seria calculada pelo exportador, em inteiros, e
   presa por SHA-256, com vetores de teste cruzados entre Python e Kotlin.
4. **Um léxico maior, com palavras raras,** resolveria o resto. Mas cada palavra tem de passar pelas
   regras (sem duplo sentido, sem números), e esse trabalho de curadoria é teu.

O que a fase 2 fez desta lista: o 1 com outra variante (os moldes, não as raras), o alarme "normal
demais" do 2 (o neural não) e o 3. O 4 deixou de ser preciso.

## Proveniência

- As tabelas foram geradas pelo `tabela.py` a partir dos JSON e dos registos em `resultados/`, e
  coladas aqui por script.
- Os números da prosa foram conferidos contra elas a 22-12-2026 (ver o resultado negativo 6).
- O tamanho da tabela e o do léxico vêm de scripts: o tamanho está em `resultados/tamanho_tabela.log`,
  e o léxico foi contado nas listas do `../poema/verso.py`.
- As corridas usaram o venv com o wordfreq 3.1.1 e o `detetor.py` tal como está no commit `997a5ed`.
  As corridas sem `--fortes` saem iguais com o detetor de antes da alteração (é o primeiro controlo).

## Ficheiros

- `verso_ctx.py`: o escritor e o leitor com contexto (por cima do `../poema/verso.py`).
- `exp.py`: divide o corpus, gera as amostras (modos wordfreq, poesia e ctx) e mede pelo leitor.
- `tabela.py`: as tabelas deste relatório, a partir dos JSON do detetor e dos registos do gerador.
- `analise_pares.py`, `depura_ctx.py`, `tamanho_tabela.py`, `controlo_detetor.sh`, `corrida1.sh` a
  `corrida5.sh`: as análises, a depuração e as corridas, pela ordem.
- `resultados/`: os registos e os JSON. Os poemas gerados não estão, porque saem iguais com as mesmas
  sementes (conferido byte a byte na E0 e na E1; nas variantes da E2 não foi conferido).
- Os caminhos nos scripts são os da sessão onde foram feitos, e é preciso um venv com o wordfreq 3.1.1.

# Fase 2 (1.14): o poema v6, que passou para a app

**Estado:** na app desde a 1.14 (`core/src/main/kotlin/app/reczi/pgp/core/Cancioneiro2.kt`). Os
poemas novos escrevem-se em v6. O v5 continua a abrir para sempre, e os dois usam o mesmo selo (o
leitor experimenta o v6 e depois o v5, e é a etiqueta do selo que decide).

## O que a fase 1 tinha errado

A fase 1 dizia que o modelo de pares antigo apanhava o poema por ter palavras raras a menos. O
`decomp.py` mediu de onde vêm os bits a mais, passo a passo, contra a poesia de H2 (2/3 das obras
treinam e 1/3 testa). Cada passo do modelo conta para a palavra onde chega: pequena, outra palavra
que o treino viu, rara (vista menos de 2 vezes) ou fim do verso. A diferença para a poesia divide-se
em duas partes. A mistura é haver mais passos de uma classe do que de outra. O custo por classe é
cada passo da mesma classe custar mais.

| Texto | bits por passo | palavras pequenas | outras palavras vistas | raras | fim do verso | a mais que a poesia: mistura + custo por classe |
|---|---|---|---|---|---|---|
| poesia de H2 (o terço de teste) | 7.63 | 44.5% | 31.9% | 9.2% | 14.4% | - |
| E0: o poema da 1.8 (v5) | 8.48 | 37.4% | 38.7% | 10.2% | 13.7% | +0.84 = +0.37 + +0.47 |
| E2: contexto, alfa 0 (fase 1) | 8.30 | 37.4% | 39.4% | 9.3% | 13.9% | +0.66 = +0.43 + +0.23 |
| E3c: poema v6 (o da app) | 7.81 | 42.9% | 34.1% | 9.1% | 13.9% | +0.18 = +0.15 + +0.03 |

As raras não eram o problema: são 9,3% dos passos na E2 e 9,2% na poesia. O problema era a mistura:
palavras pequenas a menos (37,4% contra 44,5%) e palavras de conteúdo a mais. Os moldes da v5 têm
3,55 palavras de dados e 2,74 palavras pequenas, em média (`perfil_moldes.py`). O `pequenas.py`
mostra o que falta na E2, por 100 versos: "que" (−7,6), "de" (−6,4), "e" (−5,4), e depois "em", "ao",
"por", "do", "se", "mais", "te", "mas", "não" e "lhe". Sobram artigos: "a" (+13,4), "o" (+12,2), "um", "uma", e também
"era".

Um léxico maior, com mais raras, não teria resolvido nada disto. O `raras.py` conta as palavras do
léxico que a poesia de H1 viu menos de 2 vezes: 23 dos 700 substantivos, 1 dos 279 adjetivos, 0 dos
87 verbos intransitivos, 1 dos 191 transitivos, e 21 das 181 palavras de rima.

## O que mudou (v6)

- **Os moldes** (`moldes_v6.py`). São 325: 199 moldes da v5 e 126 novos.
  - Ficam os moldes da v5 com até 3 palavras de dados, e os de 4 com pelo menos 3 palavras pequenas.
  - Saem os que têm 3 substantivos e os que dizem "era".
  - Os novos têm 2 ou 3 palavras de dados e mais palavras pequenas: "de saudade", "em silêncio",
    orações com "que", e "te", "lhe", "mim" e "ti".
  - Em média, cada molde tem 2,81 palavras de dados e 3,05 palavras pequenas (v5: 3,55 e 2,74).
  - O "o" troca por "este", "aquele" ou "um" em 10% das vezes (v5: 30%).
  - O artigo "o" cai em metade das vezes antes de um substantivo no plural ("colhi rosas").
- **O código de cada palavra depende da anterior**, como na E2 com alfa 0 (mu 20, beta 0,6).
  - O contexto é o que vem antes no verso: o começo da linha, uma classe de determinante (os que se
    escrevem igual ficam juntos), uma palavra de dados (lista e número) ou a própria palavra.
  - O peso da palavra i da lista k depois do contexto c é r(c, k, i) × S + 10 × MU × U, em que r =
    round(10 × n^0,6) e n é quantas vezes a poesia de H1 pôs essa palavra depois de c. U = 100 para
    todas as palavras, e S = U × o tamanho da lista.
  - Tudo é inteiro, por isso o código sai igual em qualquer máquina.
  - Um contexto que não está na tabela usa o código de pesos iguais da lista.
- **A tabela de pares** é tirada só das obras de H1, e só dos contextos a que o escritor consegue
  chegar. Tem 1304 contextos e 22 925 pares, com 214 826 bytes, e está presa por SHA-256 no teste.
- **O leitor lê linha a linha**, e cada linha começa no contexto do começo do verso. Se alguém juntar
  dois versos na mesma linha, a leitura falha. A v5 lia na mesma; a ajuda da app avisa.
- **Desempate fixo** (`../poema/verso.py`). Quando uma forma cabe em duas listas, o desempate entre
  frequências iguais dependia da semente de hash do Python, e com alfa 0 as frequências são todas
  iguais. Agora é por ordem alfabética. Ficou conferido com as sementes 1, 2 e 3:
  - o léxico da v5 sai igual ao da app, byte a byte;
  - a exportação da v6 sai igual nas três.

## Resultados

Detetor em H2: o gerador tirou os pares de H1, e o detetor nunca viu essas obras.

| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | o maior dos "normal demais", 16 | o maior dos outros sem a app, 16 | treinado com a app, 4 | treinado, 16 | palavras, poema inteiro | a maior AUC sem a app, poema inteiro | bytes por verso |
|---|---|---|---|---|---|---|---|---|---|---|---|
| E0: o poema da 1.8 (v5) | 22% [3–39] (0.79) | 6% [0–14] (0.76) | 18% [1–32] (0.69) | 1% [0–2] (0.64) | pequenas↓: 0% (alarme falso 1%, AUC 0.55) | palavras_raras±: 2% (alarme falso 4%, AUC 0.54) | 52% [48–60] (0.96) | 99% [98–100] (1.00) | 58% [1–94] (0.89) | palavras: AUC 0.89 | 3.14 |
| E2: contexto, alfa 0 (fase 1) | 14% [2–26] (0.78) | 2% [0–6] (0.67) | 8% [1–14] (0.64) | 2% [0–3] (0.58) | pequenas↓: 0% (alarme falso 2%, AUC 0.53) | palavras_raras±: 2% (alarme falso 7%, AUC 0.44) | 47% [40–54] (0.94) | 100% [100–100] (1.00) | 42% [1–90] (0.90) | palavras: AUC 0.90 | 3.01 |
| E3: moldes v6, primeira lista (361) | 1% [0–2] (0.52) | 0% [0–0] (0.37) | 0% [0–1] (0.45) | 0% [0–0] (0.20) | juntos↓: 3% (alarme falso 4%, AUC 0.61) | letras±: 1% (alarme falso 11%, AUC 0.45) | 36% [24–54] (0.91) | 96% [92–99] (0.99) | 1% [0–2] (0.50) | pontuacao: AUC 0.75 | 2.69 |
| E3b: moldes v6, lista final (325) | 1% [0–2] (0.53) | 0% [0–0] (0.43) | 0% [0–0] (0.45) | 0% [0–0] (0.22) | juntos↓: 2% (alarme falso 5%, AUC 0.57) | letras±: 2% (alarme falso 10%, AUC 0.45) | 26% [26–28] (0.90) | 94% [88–100] (0.99) | 2% [0–3] (0.53) | pontuacao: AUC 0.73 | 2.63 |
| E3c: a E3b com o desempate fixo (a da app) | 1% [0–2] (0.54) | 0% [0–0] (0.43) | 1% [0–1] (0.45) | 0% [0–0] (0.23) | juntos↓: 3% (alarme falso 5%, AUC 0.57) | letras±: 2% (alarme falso 12%, AUC 0.44) | 28% [17–36] (0.90) | 94% [88–98] (0.99) | 1% [0–3] (0.54) | pontuacao: AUC 0.75 | 2.65 |

Em cada célula: a parte apanhada com o alarme afinado para 1% de falsos alarmes (média das 3 voltas), entre parênteses retos o intervalo entre voltas, e entre parênteses a AUC.

Adversário em H1, que treina nas mesmas obras de onde o gerador tirou os pares:

| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | o maior dos "normal demais", 16 | o maior dos outros sem a app, 16 | treinado com a app, 4 | treinado, 16 | palavras, poema inteiro | a maior AUC sem a app, poema inteiro | bytes por verso |
|---|---|---|---|---|---|---|---|---|---|---|---|
| E2: contexto, alfa 0 (fase 1) | 7% [4–10] (0.79) | 0% [0–0] (0.62) | 5% [3–8] (0.61) | 1% [0–2] (0.57) | pequenas↓: 0% (alarme falso 2%, AUC 0.51) | densidade: 1% (alarme falso 2%, AUC 0.75) | 49% [38–64] (0.93) | 100% [100–100] (1.00) | 26% [13–44] (0.91) | palavras: AUC 0.91 | 3.01 |
| E3b: moldes v6, lista final (325) | 0% [0–0] (0.55) | 0% [0–0] (0.38) | 0% [0–0] (0.38) | 0% [0–0] (0.21) | palavras↓: 0% (alarme falso 5%, AUC 0.45) | pequenas: 0% (alarme falso 2%, AUC 0.39) | 32% [22–44] (0.90) | 94% [86–98] (0.99) | 0% [0–0] (0.56) | letras↓: AUC 0.77 | 2.63 |
| E3c: a E3b com o desempate fixo (a da app) | 0% [0–1] (0.56) | 0% [0–0] (0.39) | 0% [0–1] (0.38) | 0% [0–0] (0.22) | palavras↓: 0% (alarme falso 6%, AUC 0.44) | palavras_raras±: 0% (alarme falso 4%, AUC 0.38) | 39% [29–52] (0.91) | 94% [90–96] (0.99) | 0% [0–0] (0.59) | letras↓: AUC 0.80 | 2.65 |

Corpus inteiro, como se mediu a 1.8. O detetor também vê as obras do gerador, e é a medida que se
compara com os 42% e os 96% do `../detetor/RELATORIO.md`:

| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | o maior dos "normal demais", 16 | o maior dos outros sem a app, 16 | treinado com a app, 4 | treinado, 16 | palavras, poema inteiro | a maior AUC sem a app, poema inteiro | bytes por verso |
|---|---|---|---|---|---|---|---|---|---|---|---|
| E3c: a E3b com o desempate fixo (a da app) | 1% [0–1] (0.65) | 0% [0–0] (0.41) | 0% [0–0] (0.47) | 0% [0–0] (0.27) | palavras_raras↓: 0% (alarme falso 3%, AUC 0.59) | pontuacao: 0% (alarme falso 2%, AUC 0.39) | 31% [22–40] (0.90) | 95% [91–98] (0.99) | 4% [0–12] (0.73) | letras↓: AUC 0.84 | 2.65 |

- **A meta da fase 1** era o modelo de pares abaixo de 10% com 16 versos. Ficou em 1% (v5: 22% em H2
  e 42% no corpus inteiro).
- **Em H2, com 16 versos,** nenhum adversário sem a app passa dos 3%. Os "normal demais" apanham no
  máximo 3%, e os falsos alarmes deles ficam entre 2% e 5%, por isso não separam.
- **Poemas inteiros, em H2:**
  - o modelo de pares apanha 1% (v5: 58%);
  - o que mais apanha é o de letras para baixo, com 25% e 14% de falsos alarmes. Seguem-se o de
    letras para os dois lados, com 21% e 22% de falsos alarmes, e o "todos juntos" para baixo, com 13%
    e 17%. Ficam ao nível dos falsos alarmes, por isso não separam;
  - os moldes apanham 7%, com 2% de falsos alarmes;
  - as AUC mais altas são as da pontuação (0,75) e da rima (0,73), mas nenhuma das duas apanha com
    1% de falsos alarmes.
- **Em H1:** tudo abaixo de 1% com 16 versos. Nos poemas inteiros, os moldes apanham 7%, com 2% de
  falsos alarmes.
- **No corpus inteiro:** o modelo de pares apanha 1% com 16 versos (v5: 42%) e 4% dos poemas inteiros
  (v5: 96%). Os moldes apanham 5% dos poemas inteiros. A AUC mais alta é a do modelo de letras para
  baixo (0,84 nos poemas inteiros), mas com 1% de falsos alarmes não apanha nenhum.
- **Treinado com poemas da app:** apanha 28% (H2), 39% (H1) e 31% (corpus inteiro) com 4 versos, 94%
  a 95% com 16, e todos os poemas inteiros. Quem tem exemplos dos poemas da app reconhece-os, como
  antes. E quem tem a app lê-os: o leitor reconhece o formato.
- **As três variantes** (E3, E3b, E3c) ficam dentro do intervalo entre voltas umas das outras.
  - A E3 tem a primeira lista de moldes v6 (361), e o artigo ainda não cai.
  - A E3b tem os moldes aparados (325), e o artigo cai antes do plural.
  - A E3c é a E3b com o desempate fixo. É a que passou para a app.
  - A lista da E3 não ficou guardada; ficaram só os resultados.
- **O que ainda sobra** (`pequenas.py`, E3c contra a poesia, por 100 versos):
  - artigos a mais: "a" (+17,5) e "o" (+15,5);
  - a menos: "e" (−3,3) e "ao" (−2,5).

  As palavras pequenas por verso passaram a 3,09, contra 2,91 na poesia (v5: 2,73).

## Tamanho

- **Pelo leitor:** 2,65 bytes de dados por verso (v5: 3,14), ou seja, uns 18% mais versos.
- **No `TamanhoTest`** (`-Ptamanho=1`), para "Chego às 8.", a média de 100 poemas:

  | | ECC, normal | ECC, compacto | RSA, normal | RSA, compacto |
  |---|---|---|---|---|
  | Poema v6 (1.14) | 138 | 68 | 670 | 246 |
  | Poema v5 (1.8), na mesma corrida | 116 | 57 | 567 | 209 |

  Com código secreto, chave ECC: 151 versos no normal e 67 no compacto. Na conversa privada em
  poema, 38 versos.
- **Densidade:** 0,63 bits por carater (v5: 0,75; o poema da 1.7: 0,87).

## Na app

- **`Cancioneiro2.kt`** é o escritor e o leitor. Do Cancioneiro (v5) aproveita os títulos, os temas,
  as rimas, a desgarrada e o selo, que esconde o tamanho e cifra o comprimento.
- **Gerados pelo `exportar_v6.py`** a partir do protótipo:
  - `CancioneiroLexico2.kt`, o léxico e os moldes;
  - `cancioneiro2-pares.txt`, a tabela de pares;
  - `cancioneiro2-vetores.txt`, 10 poemas escritos pelo Python (de 20 a 120 bytes, 2 em desgarrada)
    que o Kotlin tem de ler.

  Saem iguais com as sementes de hash 1, 2 e 3.
- **`Disguise.Style.Cancioneiro2`** fica no fim do enum. A escrita é em v6, e a leitura experimenta o
  v6 e depois o v5.
- **`Cancioneiro2Test`**, com 10 testes:
  - as tabelas são as do protótipo (SHA-256 do resumo e da tabela de pares);
  - o código de cada contexto é um código de prefixo completo;
  - nenhuma palavra fixa é palavra de dados;
  - lê os poemas do protótipo;
  - ida e volta com 120 poemas, com desgarrada;
  - maiúsculas, acentos, pontuação e título não contam;
  - o disfarce escreve v6 e abre v5, com e sem código, na resposta e com isco;
  - parece um poema (sem as palavras proibidas);
  - textos hostis: um texto com todos os contextos, de 592 mil carateres, lê-se em meio segundo;
  - rapidez: 2000 bytes dão 731 versos, escritos em cerca de 1 segundo.

  Os tempos são deste contentor, não de um telemóvel.

## O que NÃO foi medido (fase 2)

- **O modelo neural na v6.** Na v5 já apanhava 0%.
- **O adversário com as listas da v6.** As corridas usaram as listas da v5 ou as do Poem.kt. Quem
  tem a app reconhece o poema, porque o leitor o lê.
- **Pessoas a ler** (ponto 9).
- **Trigramas ou modelos maiores** do lado do adversário.
- **Telemóveis:** só a JVM deste contentor.
- **Apps de mensagens que juntem as linhas:** um poema v6 assim não se lê.

## Resultados negativos (fase 2)

1. **A hipótese da fase 1 estava errada:** não eram as raras, era a mistura (ver acima).
2. **A primeira exportação da v6 mudava com a semente de hash do Python** (o desempate). Viu-se ao
   exportar duas vezes, e foi corrigido sem mudar a v5.
3. **O `python -I` ignora o `PYTHONHASHSEED`.** Por isso, as provas de determinismo correram sem `-I`.

## Proveniência (fase 2)

- **As tabelas** foram geradas pelo `tabela_fase2.py` e coladas aqui por script:
  - a partir dos JSON do detetor (`det-*-nd.json`, com `--fortes --normal-demais`) e da linha
    "medido pelo leitor" dos registos do gerador;
  - a da origem dos bits, a partir do `resultados/decomp-fase2.log`.
- **Os números da prosa** vêm desses ficheiros e de `pequenas-fase2.log`, `perfil_moldes-fase2.log`
  e `raras-fase2.log`.
- **Os tamanhos** vêm do `TamanhoTest` de 25-12-2026.
- **Os comandos** estão no `corrida6.sh`.

## Ficheiros (fase 2)

- `moldes_v6.py`: os moldes, a troca a 10% e o artigo que cai. O `formato()` dá o Formato e o
  Contexto que a app usa.
- `exportar_v6.py`: o léxico, a tabela de pares, o resumo e os vetores para o Kotlin.
- `exp.py --moldes v6`: as amostras da v6.
- `tabela_fase2.py`, `decomp.py`, `pequenas.py`, `perfil_moldes.py`, `raras.py`, `corrida6.sh`: as
  tabelas, as análises e as corridas.
- `resultados/`: os registos e os JSON da fase 2 (`*-nd.*`, `e3*-v6.log`, `*-fase2.log`).
