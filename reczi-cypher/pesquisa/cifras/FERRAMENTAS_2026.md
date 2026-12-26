# A Quinas contra as ferramentas de 2026

Ponto 11 do `IDEIAS.md`, feito em dezembro de 2026, depois da 1.8.0. É pesquisa: **não muda a
app**. A Quinas da app faz exatamente as mesmas contas que o protótipo `quinas.py` (os vetores do
`QuinasTest` saíram dele), por isso o que aqui cai, cai na app.

## Em poucas linhas

- **Caem 3 voltas das 21, com ou sem chave relacionada.** A primeira ronda de ataques dava 2 sem
  chave relacionada. Juntando duas ferramentas (o SAT escolhe a diferença de entrada, a
  diferencial-linear mede), a 3.ª volta fica com um desvio de 2^-3: bastam uns milhares de pares.
- **A 4.ª volta aguentou tudo o que se tentou:** a diferença do SAT com até 2^30 pares (mil milhões),
  máscaras de 1 e de 2 bits, os 128 bits do nonce um a um, chave relacionada e uma rede neuronal.
- **A margem passa de 10× para 7×** sem chave relacionada (21 voltas contra 3). Com chave
  relacionada já era 7×.
- **O SAT não consegue provar um limite para as 21 voltas.** Prova que não há trilhos baratos em 2 e
  3 voltas, mas o estado de 768 bits é grande demais para ir mais longe em horas.
- **Na app, nada muda.** A Quinas está por dentro do ChaCha20 e do HMAC. Ninguém escolhe a chave nem
  o nonce, e o melhor ataque fica a 18 voltas do fim.

## 1. As ferramentas

| Ferramenta | O que faz | Ficheiro |
|---|---|---|
| Procura automática de trilhos (SAT) | Escreve as contas da permutação como um problema lógico e pede ao resolvedor CaDiCaL (pela `python-sat`) o trilho diferencial mais provável. As somas seguem as condições de Lipmaa e Moriai. É o método do CryptoSMT, do CASCADA e do ArxPy | `rt_trilhos.py` |
| Diferencial-linear com muitos dados | Muda um bit, ou uma diferença escolhida, da entrada, e mede o desvio de cada bit e de cada par de bits da saída, com milhões de pares. É o tipo de ataque que mais voltas tira ao ChaCha | `rt_dl.py` |
| Rede neuronal (Gohr, CRYPTO 2019) | Treina uma rede (em numpy) para separar pares "verdadeiros" (entradas com uma diferença fixa) de pares ao acaso. Chave nova em cada amostra | `rt_neural.py` |

Cada trilho que o SAT encontrou foi confirmado com pares aleatórios: é a prova de que o modelo não
está errado. O peso é −log2 da probabilidade: peso 15 quer dizer 1 em 2^15 (32 768).

Dois modelos de ataque:
- **livre:** qualquer diferença nos 768 bits, e contam todas as somas. É a medida das cifras
  publicadas ("o melhor trilho em r voltas").
- **atacante:** como a Quinas se vê de fora. Só o nonce muda (palavras 8 a 11), a partir da 1.ª
  volta, e só se vê a porta no fim (palavras 0 a 7). As somas que não chegam à porta não contam.

## 2. Trilhos (SAT)

"> k" quer dizer que o resolvedor provou que não há nenhum trilho com peso k ou menos, e que a
procura parou aí (por tempo).

| Voltas | Modelo | Peso mínimo | Confirmado com 2^22 pares |
|---|---|---|---|
| 1 (A) | livre | 0 | 4 194 304 de 4 194 304 |
| 1 (B) | livre | 0 | 4 194 304 de 4 194 304 |
| 2 (AB) | livre | 6 | 65 040 (esperados uns 65 536) |
| 2 (BA) | livre | 2 | 1 049 337 (uns 1 048 576) |
| 2 (AA) | livre | > 14 | |
| 1 | atacante | 1 | 2 095 873 (uns 2 097 152) |
| 2 | atacante | 15 | 126 (uns 128) |
| 3 | atacante | > 37 | |
| 2 | atacante com chave relacionada | 7 | |
| 3 | atacante com chave relacionada | > 19 | |

O que isto diz:
- **Uma volta sozinha não custa nada.** Uma diferença só no bit mais alto de cada palavra passa as
  somas de graça. É normal nas cifras ARX; o ChaCha tem o mesmo.
- **A volta B é fraca sozinha** (BA custa 2): é o quarto de volta do ChaCha, mas só nas colunas,
  sem diagonais. **A força está nas voltas A**, com a corrente de 16 somas: duas voltas A seguidas
  custam mais de 14. Das 21 voltas, 13 são A.
- **Para o atacante, 3 voltas já não têm nenhum trilho melhor do que 2^-37.**

## 3. Diferencial-linear

O alarme é |z| ≥ 5 (com 32 768 testes, esperam-se 0,02 alarmes falsos); nos pares de bits, |z| ≥
5,5. A "diferença do SAT" é a entrada do trilho de 2 voltas do modelo do atacante: nonce
`00000000 00040000 80000000 00000040`.

| Voltas | Entrada | Pares | Resultado |
|---|---|---|---|
| 2 | cada um dos 128 bits do nonce | 2^16 por bit | cai (desvios perto de 1) |
| 3 | cada um dos 128 bits do nonce | 2^22 por bit | **cai**: 17 alarmes, desvio de 2^-8 |
| 3 | a diferença do SAT | 2^22 | **cai**: desvio de 2^-3 num bit, 2^-2,7 num par de bits |
| 3 | chave relacionada (a mesma diferença, nas palavras 1 a 3 da chave) | 2^22 | **cai**: 2^-3,3 |
| 4 | cada um dos 128 bits do nonce | 2^22 por bit | nada (pior \|z\| = 4,3 em 32 768 testes) |
| 4 | a diferença do SAT | 2^25 | nada (pior \|z\| = 3,6 em 256) |
| 4 | a diferença do SAT, bits e pares de bits | 2^27 | nada (pior \|z\| = 3,3 nos bits e 4,3 nos 32 640 pares: o nível do acaso) |
| 4 | a diferença do SAT, bits sozinhos | 2^30 | nada (pior \|z\| = 3,1 em 256: nenhum desvio acima de 2^-12,7) |
| 4 | chave relacionada | 2^25 | nada (pior \|z\| = 3,2) |

**Porque é que a 4.ª volta trava:** é uma volta do tipo A, e as duas metades do sinal morrem de
maneiras diferentes:
- os bits soltos mais desviados das 3 voltas estão na palavra 0. A 4.ª volta roda o anel 13 casas, e
  a palavra 0 vai parar a um sítio que a porta seguinte não lê. Medido: depois dessa volta, a porta
  só depende das palavras 2 a 11 do anel e de 5 das 8 do octógono;
- o par de bits mais desviado está nas palavras 3 e 4, que a porta lê. Mas chega lá pela corrente de
  somas encadeadas, e cada soma com transporte gasta correlação.

## 4. Rede neuronal

MLP de 768 → 256 → 128 → 1, treinada com 2^20 ou 2^21 pares e testada com 2^18 novos. Com 50% de
exatidão a rede não vê nada; o alarme é z ≥ 5 (uns 50,5%).

| Voltas | Entrada | Melhor exatidão | Resultado |
|---|---|---|---|
| 3 | 1 bit do nonce (o melhor da diferencial-linear) | 50,1% (z = +1,1) | não vê |
| 3 | a diferença do SAT | **53,8% (z = +39)** | **vê** |
| 4 | 1 bit do nonce | 50,3% (z = +2,7) | não vê |
| 4 | a diferença do SAT | 50,1% (z = +1,2) | não vê |

O que diz: a rede só vê quando cada par já leva sinal. Com a entrada certa, vê as 3 voltas; com 4,
não. Aqui não ganhou voltas à diferencial-linear, ao contrário do que aconteceu no Speck32/64
(blocos de 32 bits, onde cada par diz muito mais).

## 5. O que isto muda

- **A margem é 7×** (21 voltas contra 3), com ou sem chave relacionada. Antes contava 10× sem chave
  relacionada.
- **Para comparar,** com ataques publicados e anos de trabalho de muita gente:
  - o ChaCha (20 voltas) perde a chave com 7 voltas, e os trabalhos de 2024 a 2026 chegam a 7,25 e
    7,5: margem de uns 2,7×;
  - o Ascon (a norma do NIST) perde a chave com 7 das 12 voltas da inicialização: 1,7×.
- **Uma estimativa, não uma prova:** os ataques académicos costumam ganhar 1 a 3 voltas sobre
  ataques como estes, e tirar a chave custa mais 1 ou 2. Ficariam umas 5 a 8 voltas: a margem da
  Quinas continuava perto da do ChaCha, ou acima.
- **Na app, nada muda.** A Quinas nunca está sozinha: por fora estão o ChaCha20 e um HMAC, com chaves
  independentes, e ninguém escolhe a chave nem o nonce.
- **Se um dia houvesse uma Quinas v2** (não está no plano: nada do que se encontrou o pede), as voltas
  B seriam o sítio a mexer, porque são as fracas. Uma v2 podia pôr diagonais nas voltas B, ou usar
  só voltas A.

## 6. O que não se fez

- **Trilhos lineares com o SAT.** O lado linear só entrou pela diferencial-linear.
- **Propriedade de divisão** (integral, com MILP ou SAT). Os cubos de até 18 bits da primeira ronda
  não viram nada com 3 voltas.
- **Um limite provado para as 21 voltas.** Precisava de segmentos de 3 ou 4 voltas no modelo livre,
  e cada um leva horas a dias. As cifras novas desenham-se ao contrário, para o limite se poder
  provar: a Sparkle (finalista do concurso do NIST para cifras leves) usa caixas ARX pequenas
  (Alzette) e a "estratégia do trilho longo". A Quinas não foi desenhada assim.
- **Olhos de fora.** Continua a ser um só atacante, durante horas.

## 7. Como repetir

Uns 90 minutos em 4 processadores, quase tudo nos passos mais pesados. Os resultados em bruto destas
corridas estão em `resultados_2026/`.

```bash
cd pesquisa/cifras
pip install python-sat
python3 rt_trilhos.py livre 0 2 verificar        # 2 voltas (AB): peso 6, confirmado com pares
python3 rt_trilhos.py nonce 0 2 verificar        # modelo do atacante: peso 15
python3 rt_dl.py 3 22                            # os 128 bits do nonce, 3 voltas
python3 rt_dl.py 3 22 00000000000400008000000000000040          # a diferença do SAT
python3 rt_dl.py 4 27 00000000000400008000000000000040 pares    # 4 voltas, pares de bits
python3 rt_neural.py 3 00000000000400008000000000000040 20 6    # a rede, 3 voltas
```

Fontes:
- Lipmaa e Moriai, [diferenciais da soma](https://eprint.iacr.org/2001/001) (FSE 2001).
- Gohr, [distinguidores neuronais](https://eprint.iacr.org/2019/037) (CRYPTO 2019).
- ChaCha:
  - [Bellini e outros](https://tosc.iacr.org/index.php/ToSC/article/view/10983) (ToSC 2023);
  - [Xu e outros](https://tosc.iacr.org/index.php/ToSC/article/view/11626) (ToSC 2024);
  - [Flórez-Gutiérrez e Todo](https://eprint.iacr.org/2025/437) (2025);
  - [ePrint 2026/1837](https://eprint.iacr.org/2026/1837).
- Ascon: [Rohit e outros](https://eprint.iacr.org/2021/1556) (ToSC 2021), [ePrint 2024/743](https://eprint.iacr.org/2024/743).
- [Trilho longo](https://eprint.iacr.org/2016/984) e [Sparkle](https://orbilu.uni.lu/bitstream/10993/41993/1/main.pdf).
