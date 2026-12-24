# Ponto 17, fase 1: a conversa com fio e a leitura por hash, medidas em Python

Dezembro de 2026. Ensaio em Python, só em `pesquisa/`. **Não mexe na app, no PGP, no envio de emails
nem nos formatos.** A cifra compacta (ideia A) continua a não existir: aqui esconde-se um corpo de
bytes ao acaso com uma etiqueta de ensaio de 8 bytes, só para medir. Nada disto entra na app sem o
teu OK (as seis decisões da secção 7 do [PESQUISA.md](PESQUISA.md) continuam em aberto).

## Em poucas linhas

(por preencher com os números)

## 1. O que se fez

| Ficheiro | O que é |
|---|---|
| `leitura.py` | Ideia B. Quem lê tira os prefixos das apps, parte em frases e normaliza. Cada frase com 3 palavras ou mais, que não seja pergunta nem comece por "E" ou "Mas", leva k bits (HMAC-SHA256 com chave). Procura a janela pela etiqueta. Quem escreve faz amostragem com rejeição (Hopper, Langford e von Ahn, 2002). |
| `gerador.py` | Ideia C. Um gerador de conversa com fio: cada par tem 3 amigos, 2 familiares de cada lado, um animal e 4 temas; cada bloco tem um tema e uma pessoa; a pessoa é nomeada uma vez e depois é "ele/ela"; uma resposta começa pelo tema do fim da mensagem recebida e responde à pergunta, se a havia. As continuações sem bits ("E a receita é da minha avó.") seguram o fio. |
| `testes.py` | 23 funções de teste: léxico, vocabulário completo, frases com e sem bits, sorteio contra a distribuição exata, ida e volta em todos os estilos, prefixos do WhatsApp e do Telegram, respostas do outro pelo meio, chave errada, frase mudada. |
| `controlos.py` | Controlos negativos: cada mutação estraga uma defesa e os testes têm de falhar; mais o controlo positivo. |
| `corpus_conversa.py` | O corpus de referência: legendas em português europeu (ver secção 3). |
| `amostras_16.py` | Põe as amostras da conversa da 1.6 no formato do detetor. |
| `medir.py` | Entropia e distorção de cada lugar, mensagens a sério (tamanho, tentativas, recomeços, tempo, ida e volta) e o fio. |
| `tabela_detetor.py` | Junta numa tabela os resultados das corridas do detetor (os JSON), para a secção 5. |
| `../detetor/detetor.py` | Duas opções novas, só acrescentadas: `--listas-ficheiro` (o vocabulário de quem tem a app) e `--ks` (os tamanhos das janelas). Sem elas, faz o mesmo que fazia. |

## 2. Testes e controlos

<!-- início: gerado por pesquisa/conversa_disfarce/controlos.py; não editar à mão -->
| caso | o que a mutação estraga | testes que falham | resultado |
|---|---|---|---|
| nenhuma | controlo positivo: o código como está | 0 | passam todos |
| L1 | as perguntas levam bits | 9: `test_chave_errada_e_frase_mudada_dao_nada`, `test_escritor_recusa_frase_sem_bits_num_lugar_com_bits`, `test_frases_curtas_perguntas_e_continuacoes_nao_levam_bits` e mais 6 | apanhada |
| L2 | "E ..." e "Mas ..." levam bits | 9: `test_chave_errada_e_frase_mudada_dao_nada`, `test_escritor_recusa_frase_sem_bits_num_lugar_com_bits`, `test_frases_curtas_perguntas_e_continuacoes_nao_levam_bits` e mais 6 | apanhada |
| L3 | frases de duas palavras levam bits | 9: `test_chave_errada_e_frase_mudada_dao_nada`, `test_frases_curtas_perguntas_e_continuacoes_nao_levam_bits`, `test_frases_e_normalizacao` e mais 6 | apanhada |
| L4 | a normalização deixa os acentos | 6: `test_chave_errada_e_frase_mudada_dao_nada`, `test_frases_curtas_perguntas_e_continuacoes_nao_levam_bits`, `test_frases_e_normalizacao` e mais 3 | apanhada |
| L5 | a normalização deixa as maiúsculas | 12: `test_chave_errada_e_frase_mudada_dao_nada`, `test_escritor_recusa_frase_sem_bits_num_lugar_com_bits`, `test_frases_com_bits_em_estados_ao_acaso` e mais 9 | apanhada |
| L6 | os prefixos do WhatsApp ficam no texto | 2: `test_prefixos_das_apps`, `test_respostas_do_outro_pelo_meio_com_os_nomes_da_copia` | apanhada |
| L7 | o cabeçalho do Telegram fica no texto | 1: `test_prefixos_das_apps` | apanhada |
| L8 | não se lê a sequência de cada pessoa | 1: `test_respostas_do_outro_pelo_meio_com_os_nomes_da_copia` | apanhada |
| L9 | a janela só começa na primeira frase | 1: `test_janela_no_meio_de_outras_mensagens` | apanhada |
| L10 | a etiqueta não é conferida | 7: `test_chave_errada_e_frase_mudada_dao_nada`, `test_frases_sem_bits_pelo_meio_nao_estragam`, `test_ida_e_volta` e mais 4 | apanhada |
| L11 | quem lê volta a usar a lista de abreviaturas (com pe) | 3: `test_frases_e_normalizacao`, `test_ida_e_volta_em_todos_os_estilos`, `test_sem_acentos_uma_palavra_nao_passa_por_abreviatura` | apanhada |
| L12 | os degraus de tamanho saltam um | 5: `test_degraus_iguais_aos_de_contas`, `test_ida_e_volta`, `test_ida_e_volta_sem_fio` e mais 2 | apanhada |
| L13 | o escritor repete frases na mesma mensagem | 1: `test_escritor_nao_repete_frases_na_mesma_mensagem` | apanhada |
| L14 | o escritor aceita uma frase sem bits num lugar com bits | 1: `test_escritor_recusa_frase_sem_bits_num_lugar_com_bits` | apanhada |
| G1 | uma palavra proibida numa regra | 2: `test_mensagens_sem_proibidas_nem_algarismos`, `test_vocabulario_sem_proibidas_nem_algarismos` | apanhada |
| G2 | uma frase curta com três palavras | 1: `test_frases_curtas_perguntas_e_continuacoes_nao_levam_bits` | apanhada |
| G3 | uma frase com bits que acaba em pergunta | 8: `test_frases_com_bits_em_estados_ao_acaso`, `test_frases_com_bits_levam_bits_e_sao_uma_so_frase`, `test_frases_sem_bits_pelo_meio_nao_estragam` e mais 5 | apanhada |
| G4 | uma ligação "E " antes de uma frase com bits | 9: `test_chave_errada_e_frase_mudada_dao_nada`, `test_frases_com_bits_em_estados_ao_acaso`, `test_frases_com_bits_levam_bits_e_sao_uma_so_frase` e mais 6 | apanhada |
| G5 | uma frase com bits de duas palavras | 5: `test_frases_com_bits_em_estados_ao_acaso`, `test_frases_com_bits_levam_bits_e_sao_uma_so_frase`, `test_ida_e_volta` e mais 2 | apanhada |
| G6 | o sorteio ignora o tamanho das alternativas | 2: `test_alternativas_pesam_pelo_tamanho`, `test_sorteio_segue_a_distribuicao_exata` | apanhada |
| G7 | sem a próclise | 1: `test_proclise` | apanhada |
| G8 | um algarismo numa frase | 1: `test_mensagens_sem_proibidas_nem_algarismos` | apanhada |
| G9 | o vocabulário esquece as palavras com concordância (o defeito que o detetor mostrou) | 1: `test_vocabulario_cobre_tudo_o_que_o_gerador_escreve` | apanhada |

Controlo positivo: os 23 testes passam. Mutações apanhadas: 23 de 23.
<!-- fim: gerado por pesquisa/conversa_disfarce/controlos.py -->

## 3. O corpus de referência

A secção 6 do PESQUISA.md propunha três opções:
- o Tatoeba;
- teatro em domínio público;
- as tuas conversas.

**Nenhuma serviu para já:**
- o Tatoeba em português, descarregado, é quase todo do Brasil ("trem", "suco", "você"), e são frases soltas;
- o teatro antigo tem outra língua;
- as tuas conversas são decisão tua (a decisão 5 continua em aberto).

**O que usei, como remedeio para a fase 1, foram legendas de filmes e séries** do OpenSubtitles (OPUS,
versão 2018). É diálogo, com frases curtas e registo falado, mas **não são mensagens de telemóvel**: são
traduções, têm mais perguntas e exclamações, palavrões, "você" de cortesia, e nada de abreviaturas nem
emojis.

O `corpus_conversa.py`:
1. lê o começo do ficheiro "pt" (que mistura Portugal e Brasil) em blocos de 2.000 linhas;
2. fica com os blocos em que o progressivo de Portugal ("estou a fazer") ganha pelo menos 3 para 1 ao do
   Brasil ("estou fazendo");
3. escolhe 120 blocos espalhados por igual;
4. deita fora as linhas com algarismos, notas musicais, parênteses, endereços ou só maiúsculas;
5. parte o resto em frases com a mesma função de quem lê o disfarce.

Ficaram **72.000 frases de 120 blocos**. Dos 3.159 blocos lidos, 2.493 eram de Portugal, 506 mistos,
152 do Brasil e 8 tinham progressivos a menos para decidir.

Para o detetor, cada frase é um "verso", nos dois lados.

## 4. Medidas

<!-- início: gerado por pesquisa/conversa_disfarce/medir.py; não editar à mão -->
<!-- fim: gerado por pesquisa/conversa_disfarce/medir.py -->

## 5. O detetor

O `pesquisa/detetor/detetor.py` correu três vezes contra as 72.000 frases das legendas, sempre com as
mesmas opções:

```
--fortes --ks 1,2,4,8,16,inteiro --listas-ficheiro <vocabulário>
```

**Os três disfarces:**
- **A conversa da 1.6:** 150 mensagens de 30 bytes ao acaso, escritas pela própria app (a sonda Kotlin
  do anexo). O vocabulário de quem tem a app saiu de mais 4.000 mensagens.
- **O protótipo com fio:** 150 primeiras mensagens de 30 bytes, a k = 10.
- **O protótipo sem fio:** as mesmas, sem a regra do fio. É a ablação: cada bloco sorteia o tema e a
  pessoa sem olhar para o anterior.

Nos protótipos, o estilo é o mais parecido com as legendas (maiúsculas, pontuação completa, sem
emojis). O vocabulário é o do gerador: 1.072 palavras, com todas as formas de concordância (ver o erro 5
da secção 7).

<!-- início: gerado por pesquisa/conversa_disfarce/tabela_detetor.py; não editar à mão -->
Que parte das janelas de cada disfarce o alarme apanha, com o alarme afinado para 1% de falsos alarmes nas legendas (entre parênteses, a AUC: 0,5 é ao calhas, 1 separa tudo). Janelas de 1, 4, 8 e 16 frases seguidas, e a mensagem inteira.

| Adversário | Disfarce | 1 frase | 4 frases | 8 frases | 16 frases | mensagem inteira |
|---|---|---|---|---|---|---|
| Perfil das palavras pequenas | conversa da 1.6 | 0% (0,54) | 0% (0,57) | 0% (0,69) | 2% (0,89) | 6% (0,92) |
|  | protótipo com fio | 0% (0,61) | 1% (0,69) | 1% (0,75) | 2% (0,85) | 34% (0,96) |
|  | protótipo sem fio | 0% (0,63) | 1% (0,72) | 3% (0,80) | 16% (0,91) | 51% (0,98) |
| Pontuação | conversa da 1.6 | 0% (0,35) | 0% (0,42) | 0% (0,51) | 0% (0,53) | 0% (0,50) |
|  | protótipo com fio | 9% (0,42) | 0% (0,61) | 0% (0,72) | 8% (0,81) | 6% (0,80) |
|  | protótipo sem fio | 11% (0,37) | 0% (0,49) | 0% (0,67) | 1% (0,86) | 1% (0,83) |
| Modelo de letras | conversa da 1.6 | 1% (0,79) | 1% (0,91) | 6% (0,95) | 34% (0,98) | 41% (0,98) |
|  | protótipo com fio | 0% (0,62) | 0% (0,64) | 0% (0,68) | 0% (0,71) | 0% (0,76) |
|  | protótipo sem fio | 0% (0,66) | 0% (0,71) | 0% (0,74) | 0% (0,78) | 0% (0,82) |
| Modelo de palavras, com custo das raras | conversa da 1.6 | 1% (0,73) | 1% (0,88) | 3% (0,92) | 9% (0,96) | 4% (0,96) |
|  | protótipo com fio | 0% (0,60) | 0% (0,68) | 0% (0,73) | 0% (0,76) | 0% (0,80) |
|  | protótipo sem fio | 0% (0,64) | 0% (0,74) | 0% (0,76) | 0% (0,82) | 0% (0,85) |
| Todos juntos (sem a app) | conversa da 1.6 | 0% (0,65) | 0% (0,78) | 2% (0,88) | 14% (0,95) | 16% (0,96) |
|  | protótipo com fio | 1% (0,58) | 0% (0,68) | 0% (0,76) | 0% (0,85) | 5% (0,93) |
|  | protótipo sem fio | 1% (0,62) | 0% (0,70) | 0% (0,78) | 1% (0,90) | 5% (0,95) |
| Todos juntos, para os dois lados | conversa da 1.6 | 0% (0,45) | 0% (0,56) | 0% (0,72) | 2% (0,89) | 3% (0,88) |
|  | protótipo com fio | 1% (0,40) | 0% (0,37) | 0% (0,43) | 0% (0,57) | 0% (0,76) |
|  | protótipo sem fio | 1% (0,45) | 0% (0,34) | 0% (0,42) | 0% (0,64) | 0% (0,79) |
| Classificador treinado com amostras da app | conversa da 1.6 | 37% (0,93) | 97% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
|  | protótipo com fio | 20% (0,88) | 76% (0,99) | 98% (1,00) | 100% (1,00) | 100% (1,00) |
|  | protótipo sem fio | 26% (0,89) | 89% (0,99) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
| Quem tem a app (o vocabulário) | conversa da 1.6 | 100% (0,97) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
|  | protótipo com fio | 100% (0,94) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |
|  | protótipo sem fio | 100% (0,94) | 100% (1,00) | 100% (1,00) | 100% (1,00) | 100% (1,00) |

Falsos alarmes medidos de facto nas legendas do grupo de teste: com o alarme afinado, ficam entre 0,7% e 2,1% em todas as corridas e janelas. A regra de quem tem a app não se afina (é "todas as palavras estão no vocabulário") e dá estes falsos alarmes com 1, 4 e 8 frases: conversa da 1.6 6,4%, 0,0%, 0,0%; protótipo com fio 12,8%, 0,2%, 0,0%; protótipo sem fio 12,8%, 0,1%, 0,0%.
<!-- fim: gerado por pesquisa/conversa_disfarce/tabela_detetor.py -->

**Como se lê:**

1. **Contra quem não tem a app, o protótipo é bem mais difícil de apanhar do que a conversa da 1.6.**
   - O modelo de letras apanhava 41% das mensagens inteiras da 1.6. No protótipo, 0%.
   - Todos os adversários juntos passam de 16% para 5%.
   - O detetor de pares, que é a meta do PESQUISA.md, apanha 0% nas três corridas. Até 16 frases,
     ninguém apanha mais de 3% das janelas do protótipo, exceto a pontuação, que dá 9% com uma frase
     só (perto do acaso, AUC 0,42).
2. **Um adversário piorou: o perfil das palavras pequenas.** Apanhava 6% das mensagens da 1.6; apanha
   34% do protótipo com fio e 51% do protótipo sem fio. Os números do próprio detetor dizem porquê.
   Por 100 palavras:

   | Palavra | Legendas | Protótipo |
   |---|---|---|
   | "a" | 3,4 | 8 a 9 |
   | "não" | 2,8 | 1,0 |
   | "é" | 2,1 | 1,0 a 1,2 |
   | "eu" | 1,0 | 0,2 a 0,4 |
   | "se" | 1,1 | 0,2 |

   A conversa verdadeira nega, pergunta e diz "eu". O gerador conta coisas na terceira pessoa ("a
   minha prima", "a dizer que") e quase nunca nega. É o próximo defeito a corrigir. Mas só se pode
   corrigir **depois** destas medidas, e o resultado tem de ser medido outra vez e marcado como
   afinado contra o detetor.
3. **O fio parece ajudar.** Sem fio, o perfil das palavras pequenas sobe de 34% para 51%. O
   classificador treinado, com 4 frases, sobe de 76% para 89%. São 150 mensagens de cada lado. Uma
   diferença de 17 pontos é cerca de três vezes o erro de amostragem, mas não fiz outro teste.
4. **Contra quem tem a app, nada mudou: apanha 100%, em todas as janelas,** como no poema e na
   conversa da 1.6.
   - O vocabulário é fechado: com 4 frases já não há falsos alarmes (0,2% nas legendas).
   - O classificador treinado com amostras do gerador apanha 98% a 100% a partir de 8 frases.

   Moldes de frase não se escondem de quem tem o gerador. A lição é a mesma do poema. Só um gerador
   muito maior, ou neural (ideia E do PESQUISA.md), muda isto.

## 6. O que isto quer dizer

(por preencher)

## 7. Erros meus, registados

Encontrados pelos testes, antes de qualquer correção, e corrigidos com um teste que falha sem a correção:

1. **Quem lê juntava duas frases numa.** A lista de abreviaturas tinha "pe" (de "Pe.", padre), e "pé."
   sem acentos fica "pe.". Apanhou-o a ida e volta no estilo sem acentos. Quem lê deixou de usar
   abreviaturas: o gerador não as escreve. O corpus continua a usá-las, sem "pe" nem "sta".
2. **Uma frase curta com três palavras ("Mais ou menos") levaria bits.** Passou a ser "Assim assim".
3. **Palavras proibidas na minha própria gramática:**
   - "à primeira" (um ordinal, proibido pela lista da conversa);
   - o nome "Marco", que sem acentos é "março".
4. **Frases com bits de duas palavras** ("choveu imenso", "ando constipada"). O teste que percorre todas
   as frases de todos os lugares com bits encontrou 9; foram reescritas.
5. **O vocabulário dado ao detetor estava incompleto.** Faltavam as palavras com concordância:
   "salgad«O:o/a/os/as»" dava "salgad" e "o", mas nunca "salgado". Viu-se no próprio detetor: a regra de
   quem tem a app apanhava cada vez menos com janelas maiores, o que só acontece se faltarem palavras. O
   protótipo parecia melhor do que é. Juntei um teste (as palavras de 180 mensagens geradas têm de estar
   todas no vocabulário) e a mutação G9.

Encontrados pelos controlos negativos:

6. **Dois testes fracos.**
   - O de não repetir frases passava por sorte: com 60 frases e 16 escolhas, só via a falha 4 vezes em 5.
     Agora são 120 frases e 64 escolhas.
   - O do qui-quadrado usava uma regra sem alternativas de tamanhos diferentes, por isso não via o sorteio
     estragado. Agora há um teste numa gramática de ensaio e o qui-quadrado usa `casa.facto`.
7. **A mutação L11 estava mal escrita.** Mudava só a condição de fora, e a de dentro continuava igual: era
   um mutante equivalente. Agora muda o valor por omissão.

Encontrados ao correr:

8. **A primeira versão do `medir.py` tentou k = 12 com 56 e 96 bytes.** Cada falha gasta 64 × 2^12
   tentativas antes de recomeçar, e a corrida não acabava. Parei-a: a k = 12 só se medem 22 e 30 bytes, e
   a tabela 2 mostra porquê.
9. **A primeira corrida do detetor na conversa da 1.6 parou.** Com 30 bytes, essas mensagens têm cerca de
   21 frases, e não há janelas de 32. As três corridas usam agora as mesmas janelas: 1, 2, 4, 8, 16 e a
   mensagem inteira.

E, antes dos testes existirem, ao ler amostras à mão:
- os nomes de listas com pontos eram partidos no sítio errado;
- as regras de abertura e de continuação entravam depois de a gramática estar compilada;
- palavras proibidas ou com duplo sentido: "logo", "roubou", "pela enésima vez";
- "Parece que" antes do que eu próprio fiz, "ela disse-me" em vez de "ela me disse", e "ele/ela" sem se
  ter dito antes de quem se fala.

## 8. Limites

- **O corpus são legendas, não mensagens** (secção 3). Um corpus de mensagens a sério pode dar números
  bem diferentes, para melhor ou para pior.
- **A cifra compacta não existe.** O corpo são bytes ao acaso, com uma etiqueta de ensaio. Os tamanhos
  são os do esboço do `contas.py`.
- **O tempo é Python nesta máquina.** Num telemóvel, em Kotlin, está por medir.
- **A entropia de cada lugar é medida num estado típico** (uma pessoa, uma coisa). Noutros estados muda
  pouco, mas não foi medida.
- **A divergência KL é um limite de cima com hipóteses:**
  - o HMAC porta-se como uma função ao acaso;
  - não conta com as regras de não repetir frases e do limite de tentativas;
  - é por frase, e as frases de uma mensagem não são independentes.

  E só mede contra quem tem o gerador. Contra quem só conhece português verdadeiro, quem conta é o
  detetor.
- **O fio é medido pelo tema, não pelo sentido.** Ninguém leu as respostas para dizer se fazem sentido.
- **O vocabulário do gerador é fechado** (1.072 palavras). Quem tem a app apanha qualquer mensagem, como
  no poema. Só um gerador muito maior, ou neural, resolve isto.
- **Os adversários do detetor foram feitos para poesia.** A rima e a métrica não querem dizer nada
  aqui. Os modelos de letras e de palavras, a pontuação e as palavras pequenas servem.
- **As amostras do detetor são todas primeiras mensagens** (sem respostas), com 30 bytes e k = 10, no
  estilo mais parecido com as legendas (maiúsculas, pontuação completa, sem emojis).

## O que NÃO foi verificado

- **Pessoas a ler** (ponto 9). Ninguém leu as mensagens. É a medida que mais conta, e não foi feita.
- **O modelo neural pequeno** do detetor não correu nesta fase.
- **Nada em Kotlin nem num telemóvel.**
- **As cópias das apps:** os prefixos do WhatsApp e do Telegram vêm de expressões regulares e de exemplos
  escritos por mim. Não testei exportações verdadeiras (nem do Signal, do Messenger ou de apps de SMS).
- **O que o telemóvel de quem recebe faz ao texto:** maiúsculas e acentos estão testados. Aspas
  "inteligentes", correção automática e emojis convertidos em texto não estão.
- **A segurança do esquema todo** (chaves, catraca) não foi analisada. A ideia B só define como se lê, e
  a compacta (A) não está desenhada.

## Proveniência

(por preencher)

## Anexo: a sonda Kotlin temporária

Correu uma vez com `./gradlew :core:test --tests app.reczi.pgp.core.AmostrasConversa16Probe
-Pamostras=<pasta>` e foi apagada a seguir (não está no repositório):

```kotlin
package app.reczi.pgp.core

import java.io.File
import kotlin.random.Random
import kotlin.test.Test

class AmostrasConversa16Probe {
    @Test fun escrever() {
        val dir = System.getProperty("amostras") ?: return
        val c = Books.conversa
        val rnd = Random(2026)
        File(dir).mkdirs()
        File(dir, "conversa-16-bruto.txt").bufferedWriter().use { out ->
            repeat(150) { i ->
                val raw = ByteArray(30).also { rnd.nextBytes(it) }
                val t = c.write(raw, rnd)
                check(c.read(t)?.any { it.contentEquals(raw) } == true) { "a mensagem $i não abre" }
                out.write("### conversa-16 $i\n")
                out.write(t)
                out.write("\n")
            }
        }
        File(dir, "conversa-16-para-vocabulario.txt").bufferedWriter().use { out ->
            repeat(4000) { i ->
                val raw = ByteArray(16 + rnd.nextInt(200)).also { rnd.nextBytes(it) }
                out.write(c.write(raw, rnd, answering = if (i % 2 == 0) null else listOf("pergunta", "convite", "pedido", "noticia")[i / 2 % 4]))
                out.write("\n")
            }
        }
    }
}
```
