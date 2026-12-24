# Ponto 17, fase 1: a conversa com fio e a leitura por hash, medidas em Python

Dezembro de 2026. Ensaio em Python, só em `pesquisa/`. **Não mexe na app, no PGP, no envio de emails
nem nos formatos.** A cifra compacta (ideia A) continua a não existir: aqui esconde-se um corpo de
bytes ao acaso com uma etiqueta de ensaio de 8 bytes, só para medir. Nada disto entra na app sem o
teu OK (as seis decisões da secção 7 do [PESQUISA.md](PESQUISA.md) continuam em aberto).

> **Depois (24-12-2026):** a conversa entrou na app na 1.12, a teu pedido. A gramática da app está em
> [gramatica_app.py](gramatica_app.py) (a desta fase, com futebol, política e trabalho, e a primeira
> pessoa sem género). O que mudou em relação a este ensaio está no [IDEIAS.md](../../IDEIAS.md),
> secção 17.

## Em poucas linhas

- **A leitura por hash (ideia B) funciona.**
  - Todas as mensagens escritas fizeram a ida e volta: as da tabela 3 e as 300 do detetor.
  - Os testes juntam-lhe os prefixos do WhatsApp e do Telegram, as respostas do outro pelo meio, tudo
    em maiúsculas e sem acentos.
  - Ler demora um ou dois milissegundos.
- **O fio (ideia C) funciona quase sempre.**
  - 264 de 300 respostas (88%) começam pelo tema da mensagem recebida.
  - As 64 que respondiam a uma pergunta começaram todas por uma resposta curta.
  - As 36 falhas vêm de quem responde ler mal o tema (secção 6).
- **O tamanho falha a meta.**
  - "Chego às 8." (22 bytes) a k = 10 sai com 213 palavras em média (186 a 242) e 15 balões. A meta
    era de 60 a 90 palavras e 3 a 5 balões.
  - São 0,83 bits por palavra, menos de metade dos 1,95 da conversa da 1.6. O PESQUISA.md já o
    esperava: cada regra que dá nexo tira escolhas.
- **k = 10 é o ponto certo.**
  - A k = 12, um terço das mensagens de 30 bytes falhou, mesmo com recomeços.
  - A k = 8, as mensagens ficam 17% mais compridas.
  - Três temas (saúde, rua e animais) são pequenos demais para k = 10.
- **Contra quem não tem a app, o protótipo é bem mais difícil de apanhar do que a conversa da 1.6.**
  - O modelo de letras passa de 41% para 0% das mensagens inteiras.
  - Todos os adversários juntos passam de 16% para 5%.
  - O detetor de pares fica em 0% (a meta era abaixo de 10%).
  - Mas o perfil das palavras pequenas piorou, de 6% para 34%.
- **Contra quem tem a app, nada mudou:** apanha 100% com 4 frases, como no poema.
- **Escrever demora 2,5 a 12,5 segundos em Python** (de 22 a 96 bytes, a k = 10). Num telemóvel, em
  Kotlin, não foi medido.
- **Testes:** 23 funções de teste, e as 23 mutações dos controlos negativos foram todas apanhadas.
- **O que falta:**
  - pessoas a ler, que é a medida que mais conta;
  - um corpus de mensagens verdadeiras;
  - as tuas decisões (secção 7 do PESQUISA.md).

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
**1. Entropia de cada lugar com bits** (enumeração exata, com os pesos; um estado típico por tema: pessoa e segunda pessoa amigas, a coisa do tema, o nome por dizer no início do bloco e já dito na continuação)

| Tema | Lugar | Frases diferentes | Entropia (bits) | Entropia mínima (bits) | k máximo (mínima − 2) |
|---|---|---|---|---|---|
| horta | abre1 | 41994 | 14,6 | 12,9 | 10 |
| horta | abre2 | 105462 | 15,6 | 13,8 | 11 |
| horta | continua | 78840 | 14,8 | 13,1 | 11 |
| cozinha | abre1 | 34410 | 14,3 | 12,6 | 10 |
| cozinha | abre2 | 84630 | 15,3 | 13,6 | 11 |
| cozinha | continua | 63240 | 14,5 | 12,8 | 10 |
| cultura | abre1 | 26122 | 13,9 | 12,1 | 10 |
| cultura | abre2 | 69846 | 14,9 | 13,1 | 11 |
| cultura | continua | 52278 | 14,2 | 12,3 | 10 |
| animais | abre1 | 7922 | 12,1 | 10,3 | 8 |
| animais | abre2 | 24766 | 13,1 | 11,2 | 9 |
| animais | continua | 18587 | 12,5 | 10,5 | 8 |
| casa | abre1 | 26465 | 13,9 | 11,8 | 9 |
| casa | abre2 | 89215 | 14,9 | 12,9 | 10 |
| casa | continua | 67031 | 14,3 | 12,1 | 10 |
| rua | abre1 | 6416 | 11,9 | 9,2 | 7 |
| rua | abre2 | 14448 | 12,9 | 10,2 | 8 |
| rua | continua | 10776 | 12,0 | 9,5 | 7 |
| saude | abre1 | 2632 | 10,6 | 9,1 | 7 |
| saude | abre2 | 4536 | 11,6 | 10,1 | 8 |
| saude | continua | 3360 | 10,6 | 9,3 | 7 |

**2. Distorção da amostragem com rejeição** (média de 3 chaves de ensaio; Q = o que o escritor põe, P = o gerador sem segredo)

| Tema | Lugar | k = 8: variação total; KL(Q‖P); valores sem frase | k = 10: variação total; KL(Q‖P); valores sem frase | k = 12: variação total; KL(Q‖P); valores sem frase |
|---|---|---|---|---|
| horta | abre1 | 5,3%; 0.013; 0,0% | 10,6%; 0.052; 0,0% | 21,1%; 0.216; 0,0% |
| horta | abre2 | 3,5%; 0.006; 0,0% | 7,2%; 0.024; 0,0% | 14,4%; 0.101; 0,0% |
| horta | continua | 4,8%; 0.011; 0,0% | 10,0%; 0.046; 0,0% | 19,6%; 0.191; 0,0% |
| cozinha | abre1 | 5,6%; 0.015; 0,0% | 11,7%; 0.063; 0,0% | 23,3%; 0.258; 0,0% |
| cozinha | abre2 | 3,9%; 0.007; 0,0% | 8,0%; 0.029; 0,0% | 15,9%; 0.123; 0,0% |
| cozinha | continua | 5,5%; 0.014; 0,0% | 10,9%; 0.056; 0,0% | 21,7%; 0.237; 0,0% |
| cultura | abre1 | 6,8%; 0.021; 0,0% | 13,6%; 0.087; 0,0% | 27,9%; 0.344; 0,2% |
| cultura | abre2 | 4,7%; 0.010; 0,0% | 9,4%; 0.041; 0,0% | 18,5%; 0.172; 0,0% |
| cultura | continua | 6,3%; 0.018; 0,0% | 12,6%; 0.075; 0,0% | 25,3%; 0.315; 0,0% |
| animais | abre1 | 13,1%; 0.079; 0,0% | 26,4%; 0.295; 0,0% | 39,2%; 0.627; 14,2% |
| animais | abre2 | 8,8%; 0.037; 0,0% | 17,5%; 0.154; 0,0% | 34,4%; 0.641; 0,3% |
| animais | continua | 11,8%; 0.063; 0,0% | 23,3%; 0.253; 0,0% | 41,1%; 0.933; 1,1% |
| casa | abre1 | 7,5%; 0.025; 0,0% | 14,6%; 0.099; 0,0% | 29,8%; 0.369; 0,1% |
| casa | abre2 | 5,1%; 0.012; 0,0% | 9,8%; 0.045; 0,0% | 19,7%; 0.195; 0,0% |
| casa | continua | 6,5%; 0.019; 0,0% | 13,1%; 0.079; 0,0% | 26,6%; 0.315; 0,0% |
| rua | abre1 | 12,8%; 0.080; 0,0% | 27,4%; 0.351; 0,2% | 39,6%; 0.656; 20,8% |
| rua | abre2 | 8,4%; 0.033; 0,0% | 17,9%; 0.160; 0,0% | 33,8%; 0.646; 2,9% |
| rua | continua | 12,2%; 0.069; 0,0% | 25,0%; 0.324; 0,0% | 44,6%; 1.060; 6,9% |
| saude | abre1 | 20,8%; 0.210; 0,0% | 37,1%; 0.646; 8,1% | 43,4%; 0.721; 52,9% |
| saude | abre2 | 13,7%; 0.092; 0,0% | 26,7%; 0.395; 1,1% | 36,5%; 0.650; 33,1% |
| saude | continua | 20,6%; 0.228; 0,0% | 39,8%; 0.805; 4,4% | 49,9%; 1.147; 44,4% |

KL(Q‖P) em bits por frase: é o limite de cima do que ganha, por frase, quem tem o gerador mas não tem a chave (a média sobre as chaves não pode ser pior do que isto). "Valores sem frase": a parte dos 2^k valores que nenhuma frase do lugar dá; quando a mensagem precisa de um deles, o escritor falha e recomeça com outras escolhas (outro tema, outra pessoa).

**3. Mensagens escritas pelo escritor** (24 mensagens por casa a k = 8 e 10, 6 a k = 12; estilo próprio de cada par; até 5 recomeços). A k = 12, só até 30 bytes: a tabela 2 mostra porquê (valores sem frase).

| Tamanho | k | Palavras (média; mín.–máx.) | Frases (com bits) | Balões | Letras | Tentativas por frase (média; p99; máx.) | Recomeços | Falhas | Ida e volta | Escrever (s, média; máx.) | Ler (s) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 22 B (compacta, sem chave) | 8 | 249; 195–297 | 36 (22) | 22 | 1321 | 281; 1561; 2602 | 0 | 0/24 | 24/24 | 0,41; 0,6 | 0,001 |
| 22 B (compacta, sem chave) | 10 | 213; 186–242 | 29 (18) | 15 | 1131 | 1481; 10814; 39901 | 2 | 0/24 | 24/24 | 2,51; 9,3 | 0,001 |
| 22 B (compacta, sem chave) | 12 | 177; 160–189 | 26 (15) | 23 | 945 | 11671; 138087; 242035 | 0 | 0/6 | 6/6 | 10,95; 25,6 | 0,000 |
| 30 B (compacta, um bocado de chave) | 8 | 335; 293–403 | 47 (30) | 27 | 1777 | 271; 1366; 2427 | 0 | 0/24 | 24/24 | 0,51; 0,7 | 0,001 |
| 30 B (compacta, um bocado de chave) | 10 | 276; 225–319 | 37 (24) | 22 | 1470 | 1613; 14658; 41908 | 2 | 0/24 | 24/24 | 2,92; 10,3 | 0,001 |
| 30 B (compacta, um bocado de chave) | 12 | 250; 228–265 | 33 (20) | 13 | 1340 | 8423; 78032; 108042 | 14 | 2/6 | 4/4 | 84,21; 166,4 | 0,001 |
| 56 B (compacta, chave inteira) | 8 | 628; 539–682 | 88 (56) | 50 | 3339 | 278; 1488; 3030 | 0 | 0/24 | 24/24 | 1,45; 2,0 | 0,002 |
| 56 B (compacta, chave inteira) | 10 | 510; 430–571 | 69 (45) | 45 | 2712 | 1432; 10141; 31504 | 9 | 1/24 | 23/23 | 7,69; 37,6 | 0,001 |
| 96 B (conversa privada de hoje) | 8 | 1073; 970–1214 | 146 (96) | 86 | 5712 | 286; 1574; 4246 | 0 | 0/24 | 24/24 | 1,72; 2,3 | 0,002 |
| 96 B (conversa privada de hoje) | 10 | 883; 803–984 | 123 (77) | 50 | 4742 | 1386; 9803; 51530 | 15 | 0/24 | 24/24 | 12,45; 38,9 | 0,002 |

Velocidade do Python nesta máquina: 19,0 mil candidatas por segundo (sorteio, normalização e HMAC). Num telemóvel, em Kotlin, está por medir.

**4. O fio** (300 pares de mensagem e resposta, sem segredo)

- O primeiro bloco da resposta é sobre o tema do último bloco da recebida: 264 de 300 (88,0%). Quando o tema é o animal e quem responde não é o dono, conta como certo se a resposta não falar do animal como seu (pergunta por ele).
- Recebidas que acabam numa pergunta: 64; destas, a resposta começa por uma resposta curta ("Claro!", "Ainda não") em 64.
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

### As três metas do PESQUISA.md

| Meta | Resultado |
|---|---|
| "Chego às 8." em 60 a 90 palavras e 3 a 5 balões | **Falhada:** 213 palavras e 15 balões (22 bytes, k = 10) |
| O detetor de pares abaixo de 10% nas mensagens inteiras | **Cumprida, nas legendas:** 0%. Mas a conversa da 1.6 também dava 0% neste adversário, por isso esta meta não as separa. O modelo de letras e os adversários juntos separam (secção 5) |
| Pessoas a acertar pouco mais do que ao acaso | **Não medida** |

### O tamanho, contra o que o PESQUISA.md previa

| Tamanho | Previsto (de 3 a 1 bits por palavra) | Medido a k = 10 |
|---|---|---|
| 22 B | 60 a 180 palavras | 213 (186 a 242) |
| 30 B | 80 a 240 palavras | 276 (225 a 319) |
| 56 B | 150 a 450 palavras | 510 (430 a 571) |
| 96 B | 250 a 770 palavras | 883 (803 a 984) |

Fica acima do previsto em todos os tamanhos. São 0,83 a 0,88 bits por palavra, porque:
- cada frase com bits leva 10 bits em cerca de 7 palavras;
- as continuações ("E ...", "Mas ...") e as respostas curtas não levam bits.

### Para as decisões da secção 7 do PESQUISA.md

1. **Um segundo disfarce (decisão 1).**
   - O protótipo é melhor do que a conversa da 1.6 contra quem não tem a app, e segura o fio.
   - Mas cada mensagem é um testamento de 200 a 900 palavras, e quem tem a app apanha-o sempre.
   - **Eu não o punha na app assim.** Valia a pena com uma das três saídas para o tamanho
     ([CONVERSAS_REAIS.md](CONVERSAS_REAIS.md), secção 4), e depois de pessoas o lerem.
2. **A cifra compacta (decisão 2):** cada byte conta. 22 bytes dão 213 palavras, e 56 dão 510. A chave
   aos bocados (30 bytes) custa 30% mais do que sem chave.
3. **A leitura por hash (decisão 3):** funciona e aguenta o que as apps fazem ao texto. Se houver um
   segundo disfarce, é a que recomendo: o formato fica pequeno e fixo, e o gerador pode melhorar sem
   formatos novos.
4. **O corpus (decisão 5):** as legendas serviram para comparar disfarces entre si, mas não são
   mensagens. Com mensagens verdadeiras, os números podem mudar.

### O que corrigir no gerador, se continuar

Cada correção mede-se outra vez, e as que mexem no que o detetor vê ficam marcadas como afinadas
contra ele.

- **O perfil das palavras pequenas:** mais "não", "é" e "eu", e mais perguntas (secção 5).
- **A leitura do tema na resposta.**
  - Quem responde descobre o tema pelas palavras das duas últimas linhas compridas da mensagem
    recebida.
  - Nas 36 falhas, 34 vezes essas linhas apontam para outro tema. Nas outras 2, não têm palavras do
    tema que cheguem, e o texto todo aponta para outro.
  - Contei-as com um script de uma só vez, com as mesmas sementes da tabela 4.
- **Os temas pequenos:** enriquecer a saúde, a rua e os animais, ou tirá-los a k = 10.
- **Os recomeços:** a k = 10 e 56 bytes, uma mensagem em 24 falhou mesmo depois de 5 recomeços. Na
  app, isso teria de ter uma saída (outro k, ou mais recomeços).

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
- **O tempo é Python nesta máquina** (19 mil candidatas por segundo). Num telemóvel, em Kotlin, está
  por medir.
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

**Os dados ficam fora do repositório,** numa pasta temporária da sessão: são descarregados, e por isso
não são de confiança. Foram lidos só com `python3 -I`. As somas SHA-256 servem para conferir uma
repetição.

| O quê | SHA-256 |
|---|---|
| OpenSubtitles 2018, "pt" monolingue, o começo descarregado (`.txt.gz`) | `939f8e5415a830a34872dae63ca17f8f5aa31367267f4eb8aeff5b6dea425441` |
| O mesmo, descomprimido (`.txt`, entrada do `corpus_conversa.py`) | `b4b8db99af2000fd1c549ef62e3bca3ba29bb63a92aa76ee22160d25cbf6c7d7` |
| Tatoeba, frases em português (`por_sentences.tsv.bz2`, posto de lado, secção 3) | `5d6a43324c5f8f0be4316b36eb4394ab271ffdab8cba4e6e9a265340840643b5` |
| O corpus de referência (`corpus-legendas.jsonl`, 72.000 frases) | `d846c966d9697dfce24cf43a5d15d86f5dcec02d1494376c692384b8393d4c0e` |
| A conversa da 1.6: 150 mensagens no formato do detetor | `d7e9fe06f965616927e396f5cb2474c622d504b48bc6198f9bbe57c375aaa0b8` |
| A conversa da 1.6: 4.000 mensagens para o vocabulário | `88c322d27a2edca7006e8053616e7f10c5d6a38d351956475214c27012bf3f60` |
| O vocabulário do gerador (1.072 palavras) | `b1b20e7b5cb28efe077ec3c83cb065939767c691b730b1b0c8ab71013b829c74` |
| Protótipo com fio: 150 mensagens | `e0c1825934228eb3fc560ce807e5d273a3dad3b913e7dc8a1dc8c0a5d0200aa6` |
| Protótipo sem fio: 150 mensagens | `0f8f6f7b94f32d26b7f6d6707943433fc4fbd861d70251f9020ca054167fa595` |
| Detetor: conversa da 1.6, protótipo com fio, protótipo sem fio (JSON) | `097b9677…d0e3`, `7b2896c7…6509`, `26483744…8487` |

**O código que correu:**
- `leitura.py` `33962e2b…bfa7` e `gerador.py` `31734dad…7b38`, nos controlos e na medição;
- `testes.py` `e379a852…be6d` e `controlos.py` `1a7e888f…788f`, nos controlos;
- `medir.py` `990fa207…054c`, na medição.

São os ficheiros deste commit. Correu em Python 3.13, numa máquina de 4 processadores.

**Como se repete:**

```
python3 -I corpus_conversa.py <legendas.txt> --saida <corpus.jsonl>
python3 -I amostras_16.py <conversa-16-bruto.txt> <conversa-16.txt>
python3 -I testes.py
python3 -I controlos.py --colar FASE1.md                      # 18 minutos
python3 -I medir.py --amostras <pasta> --json <medir.json> --colar FASE1.md
python3 -I ../detetor/detetor.py <corpus.jsonl> <pasta>/prototipo-com-fio.txt --nome "protótipo com fio" --fortes \
        --ks 1,2,4,8,16,inteiro --listas-ficheiro <pasta>/vocabulario.txt --json <com-fio.json>
python3 -I tabela_detetor.py "conversa da 1.6=<16.json>" "protótipo com fio=<com-fio.json>" \
        "protótipo sem fio=<sem-fio.json>" --colar FASE1.md
```

**As amostras são deterministas:** cada mensagem sai de uma semente fixa. As do detetor foram geradas
num ensaio do `medir.py` antes de eu corrigir o vocabulário (erro 5), e essa correção não mexe nas
mensagens. A medição completa voltou a gerá-las com o
código final, e os dois ficheiros saíram iguais byte a byte (as mesmas somas da tabela). O vocabulário
que escreveu é o corrigido.

**A sonda Kotlin** que escreveu as amostras da 1.6 está no anexo. Correu uma vez e foi apagada.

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
