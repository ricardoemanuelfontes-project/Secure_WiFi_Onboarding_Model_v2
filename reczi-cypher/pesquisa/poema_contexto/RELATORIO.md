# Ponto 7: o poema que escolhe cada palavra pela anterior (pesquisa, 1.9)

**Estado:** pesquisa em Python. Nada mudou na app: o poema da app continua a ser o da 1.8 (v5). Um
poema novo seria um formato novo (ponto 10), e isso é uma decisão tua.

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
- **Ida e volta.** Cada poema passa pela ida e volta (o leitor recupera os bytes) antes de contar.
- **Tamanho medido pelo leitor:** bytes de dados por verso. A mediana de versos por poema não serve
  para comparar. O tamanho de cada mensagem é sorteado com o mesmo gerador do poema, e a mediana salta
  entre duas classes de tamanho.
- **Comparação volta a volta.** O detetor roda 3 vezes (as obras de H2 mudam de grupo). As obras de
  cada grupo são as mesmas em todas as experiências, por isso dá para comparar volta a volta, e não só
  as médias.

## O instrumento tinha um defeito

O modelo de pares do detetor junta num só símbolo as palavras que viu menos de 2 vezes no treino, e
esse símbolo não custa nada. Um texto com mais palavras raras parece, por isso, mais normal, e um com
menos parece mais estranho. Era por isso que a E1 parecia pior do que a E0. A E1 usa os pesos da
poesia e tem menos raras: 14,4% contra 18,2% na poesia.

A correção é a opção `--fortes` do `../detetor/detetor.py`, que junta:
- um modelo de pares com custo para as raras: log2 de quantas raras o treino viu, o mínimo honesto;
- os modelos de linguagem e o "todos juntos" também para os dois lados, que apanham texto previsível
  demais.

Controlos:
- sem `--fortes`, o JSON inteiro sai idêntico ao de antes da alteração;
- com `--fortes`, os adversários antigos dão exatamente os mesmos números.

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

- **Escolher cada palavra pela anterior resolve o modelo de pares.** Com custo das raras, a E2 fica
  perto do acaso: 1% a 4% a 16 versos, contra 6% do poema da 1.8.
- **O que falta é vocabulário raro.** O léxico tem 1 257 palavras de dados (700 substantivos, 279
  adjetivos e 278 verbos), e são palavras comuns. Com os pesos da poesia, o poema usa menos palavras
  raras do que a poesia verdadeira, e o adversário antigo apanha isso.
- **Pesos iguais para todas as palavras do léxico (alfa 0)** quase acertam a parte de raras (16,1%,
  contra 18,3% na poesia). Ficam abaixo da 1.8 em todos os modelos de palavras, nas 3 voltas, a 16
  versos:
  - adversário antigo: 14% (1.8: 22%);
  - com custo das raras: 2% (6%);
  - para os dois lados: 8% (18%).
- **A meta ainda não está cumprida:** menos de 10% em todos. O adversário antigo fica nos 13% a 14%.
- **Custo:** uns 4% mais versos (3,01 bytes de dados por verso, contra 3,14).
- **A tabela de pares para a app** teria 32 704 pares (contexto, palavra), ou 9 211 se ficarem só os
  vistos pelo menos 2 vezes. São umas dezenas de KB.
- **À vista**, os versos da E2 soam mais a poesia. Exemplos:
  - E2: "Eu estudo a noiva de pranto ardente", "Eu era o fogo do tronco valente";
  - 1.8: "Um foco leva-me esse joelho diferente".

## Resultados negativos

1. **A primeira análise foi deitada fora.** Foi feita sem o wordfreq instalado, e o gerador dava
   outro poema sem avisar. O `verso.py` e o detetor passaram a recusar correr sem ele.
2. **A hipótese "as raras grátis favorecem a 1.8" estava errada.** A 1.8 usa quase tantas raras como
   a poesia (17,7% contra 18,4%). O custo das raras até torna o detetor mais fraco contra a 1.8: 6%,
   contra 22%.
3. **Os pesos da poesia sozinhos (E1) pioram** contra o adversário antigo: 32%, contra 22%.
4. **O custo em versos estava sobrestimado.** O teste de 5 poemas da E2 sugeria 50% mais versos;
   medido pelo leitor, são 4%.
5. **A primeira versão do leitor da E2 falhava a ida e volta.** A rima forçada é sempre no singular, e
   o número tem de ficar fixo antes das chaves de contexto. Foi encontrado pela própria ida e volta.

## O que NÃO foi medido

- **O modelo neural (Qwen2.5-0.5B) na E2.** Na 1.8 já não separava o poema da 1.8.
- **Um adversário "normal demais".** No "todos juntos para os dois lados", a E2 é mais típica do que
  a poesia verdadeira (AUC 0,35 em H2 e 0,29 com o adversário em H1). Ainda não se mediu quanto apanha
  um alarme virado para esse lado.
- **Pessoas a ler** (ponto 9). A leitura dos versos foi só minha, em poucos poemas.
- **Trigramas ou modelos maiores do lado do adversário:** só se mediram pares.
- **O tamanho do corpus.** O corpus do detetor é metade do corpus (27 obras), por isso os números são
  mais baixos do que os da 1.8 no corpus inteiro (42% a 16 versos). Só servem para comparar as
  experiências entre si.
- **A versão em Kotlin:** não existe.

## O que fazer a seguir (precisa da tua decisão)

1. **Mais variantes** para baixar o adversário antigo dos 10%: por exemplo, dar a cada lista a mesma
   parte de palavras raras que a poesia tem.
2. **Medir com o modelo neural e com o alarme "normal demais".**
3. **Se os números chegarem lá, um formato novo de poema (v6),** que substitui o v5 na escrita (o v5
   continua a abrir para sempre). A tabela de pares seria calculada pelo exportador, em inteiros, e
   presa por SHA-256, com vetores de teste cruzados entre Python e Kotlin.
4. **Um léxico maior, com palavras raras,** resolveria o resto. Mas cada palavra tem de passar pelas
   regras (sem duplo sentido, sem números), e esse trabalho de curadoria é teu.

## Ficheiros

- `verso_ctx.py`: o escritor e o leitor com contexto (por cima do `../poema/verso.py`).
- `exp.py`: divide o corpus, gera as amostras (modos wordfreq, poesia e ctx) e mede pelo leitor.
- `tabela.py`: as tabelas deste relatório, a partir dos JSON do detetor e dos registos do gerador.
- `analise_pares.py`, `depura_ctx.py`, `tamanho_tabela.py`, `controlo_detetor.sh`, `corrida1.sh` a
  `corrida5.sh`: as análises, a depuração e as corridas, pela ordem.
- `resultados/`: os registos e os JSON. Os poemas gerados não estão, porque saem iguais com as mesmas
  sementes.
- Os caminhos nos scripts são os da sessão onde foram feitos, e é preciso um venv com o wordfreq 3.1.1.
