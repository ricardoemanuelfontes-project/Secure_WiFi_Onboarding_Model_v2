# Ponto 7: o poema que escolhe as palavras pelo contexto (em curso, parado a pedido)

**Experiência a meio. Os números daqui são provisórios: não são resultados.** Guardado no repositório
só para não se perder durante a pausa (o scratchpad da sessão pode ser apagado).

## O que já está feito

- **Divisão justa do corpus** (`exp.py dividir`, com `detetor.grupos(n=2)`):
  - as tabelas do gerador saem das obras de H1 (31 obras, 74 002 versos);
  - o detetor treina e mede nas de H2 (27 obras, 72 137 versos).
- **Instrumento conferido:** num venv com o wordfreq 3.1.1, o `exportar.py` dá o léxico da app byte a byte.
- **E0** = o poema da 1.8 (pesos do wordfreq).
- **E1** = os mesmos moldes, com os pesos da poesia de H1.
- **E2** = cada palavra de dados escolhida pela palavra antes dela no verso (`verso_ctx.py`).
  - Numa ida e volta de 164 versos, escritor e leitor tiveram as mesmas chaves em todos.
  - Isto depois de corrigir um defeito que a própria ida e volta encontrou: a rima forçada tem de fixar o singular antes das chaves.
  - A corrida grande (300 poemas) ainda não foi feita.

## Números provisórios: detetor em H2, alarme a 1% de falsos alarmes

| | palavras, 16 versos | palavras, poema inteiro | versos por poema (mediana) |
|---|---|---|---|
| E0 (1.8) | 22% (AUC 0,79) | 58% | 85 |
| E1 (poesia de H1) | 32% (AUC 0,88) | 67% | 121 |

- Fonte: `resultados-provisorios/det-H2-e0.log`, `det-H2-e1.log`, `e0.log` e `e1.log`.
- A E2 só teve um teste de 5 poemas, com mediana de 153 versos (poucos poemas para valer).
- O "bits por palavra" que o `exp.py` escreve no modo `ctx` está errado: são os bits sem contexto. Falta medi-lo pelo leitor.

## Problema no instrumento, a corrigir antes de comparar

O modelo de palavras do detetor (`Palavras` em `../detetor/detetor.py`) junta num só símbolo todas as
palavras que viu menos de 2 vezes no treino, e esse símbolo não tem custo próprio. Um texto com
palavras que a poesia não usa pode por isso parecer *mais* normal. Exemplos destas palavras: região,
união, ambiente (as que o wordfreq favorece).

Hipótese, ainda por medir: é isto que faz a E1 sair pior do que a E0.

Falta acrescentar ao detetor, sem mudar os números antigos:
- um adversário com custo para as palavras raras;
- versões dos adversários "para os dois lados", que também apanham texto previsível demais.

## Resultado negativo (instrumento)

A primeira análise foi feita sem o wordfreq instalado, e o gerador deu outro poema sem avisar. Foi
deitada fora. Agora não volta a acontecer:
- o `verso.py` recusa correr sem o wordfreq;
- o detetor recusa `--listas cancioneiro` sem ele (`det-H2-proto18.log`).

## Para reproduzir

- Os caminhos nos scripts são os da sessão onde foram feitos.
- É preciso um venv com o wordfreq 3.1.1.
- A ordem dos passos está em `corrida1.sh`.
