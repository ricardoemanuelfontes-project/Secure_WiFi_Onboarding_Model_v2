# Quinas, a cifra própria do Reczi cypher

Desde a 1.5. O código está em `core/Quinas.kt` e os testes em `core/.../QuinasTest.kt`. A pesquisa
que deu origem a ela (o protótipo em Python, os ataques e a comparação com as outras cinco cifras
inventadas) está em `pesquisa/cifras/QUINAS.md` e `pesquisa/cifras/COMPARACAO.md`.

As quinas são os cinco escudetes das armas de Portugal. Aqui, cada escudete é uma das cinco cifras
inventadas e atacadas antes dela (Charola, Tordesilhas, Grande Cifra, Azulejo e Peregrinação). De
cada uma ficou só o que os ataques deixaram de pé.

## Onde entra

Só no disfarce com **código secreto**. O PGP, o email e o disfarce sem código (chave fixa da app)
ficam como estavam.

```
mensagem → OpenPGP (AES) → Quinas (1.ª camada) → ChaCha20 → etiqueta HMAC → texto disfarçado
```

A Quinas é a **primeira camada**: é a primeira a tocar na mensagem PGP, e as outras ficam todas por
fora dela, sem nenhuma ser substituída.

Porquê por dentro e não por fora: quem ataca mexe primeiro na camada de fora. Assim, o HMAC e o
ChaCha20, estudados por toda a gente, recusam qualquer mensagem falsificada antes de a Quinas lhe
tocar.

**Regra de ouro: nunca sozinha.** A Quinas foi inventada e atacada aqui, mas ninguém de fora a
atacou.
- Se tiver um defeito que não se viu, o ChaCha20, o HMAC e o PGP continuam a proteger tudo.
- Se um dia for o ChaCha20 a cair, quem o tirar encontra a Quinas e não o PGP.
- Para chegar ao PGP é preciso quebrar as duas, e depois ainda falta o próprio PGP.

Cada camada tem a sua chave, e as chaves são independentes:
- as chaves da Quinas, do ChaCha20 e da etiqueta saem do código secreto (scrypt com as impressões
  digitais das duas pessoas), cada uma com o seu nome (`enc v3 quinas`, `enc v3 chacha20`,
  `mac v3 quinas`);
- cada mensagem tem um nonce novo de 16 bytes, que serve às duas cifras.

## Quanto custa

8 bytes por mensagem (a etiqueta da Quinas). A Quinas não tem enchimento: o texto cifrado tem o
tamanho exato do texto. Um disfarce com código fica com 16 (nonce) + PGP + 8 (Quinas) + 4 (HMAC)
bytes; na 1.4 eram 16 + PGP + 4. No estilo "palavras", isto dá 8 palavras a mais.

## Como funciona

**Estado:** 24 palavras de 32 bits (768 bits): um anel de 16 palavras à volta de um octógono de 8.
Só somas, rotações e ou-exclusivos. Não há tabelas, por isso corre em tempo constante.

**Dois tipos de volta**, encadeados pela palavra de Fibonacci `ABAABABAABAABABAABABA` (21 voltas,
13 A e 8 B):
- **Volta A, Procissão** (da Charola e da Tordesilhas):
  - arcos: cada lado do octógono liga-se a duas palavras do anel;
  - o anel roda por uma linha pública, tirada do número de ouro, e cada palavra mistura-se com as
    vizinhas;
  - a estrela `i → 3i + 5 (mod 8)` mistura o octógono.
- **Volta B, Laço** (do Azulejo): a volta ARX do ChaCha em 6 colunas de 4 palavras.

Depois de cada volta entram duas constantes do número de ouro, para nenhuma volta ser igual a
outra. Foi isto que impediu o deslize no Azulejo.

**Modo:** duplex com chave (da Charola e da Peregrinação).
- **Início:** a chave (256 bits) e o nonce (128 bits) entram no estado, que é baralhado.
- **A porta:** tem 256 bits. Cada bloco de 32 bytes de texto é misturado com a porta, e o cifrado
  fica no lugar dela (autochave, da Grande Cifra).
- **A capacidade:** os outros 512 bits nunca se veem.
- **Último bloco:** pode ser parcial; leva uma marca dentro do estado em vez de enchimento.
- **Fecho e etiqueta:** a chave volta a entrar no fim (o fecho), e a etiqueta sai de uma última
  permutação. Na app usa-se com 8 bytes.

As constantes saem de SHA-256 de frases fixas ("Quinas: numero de ouro" e "Quinas: Ourique, 1139")
com um contador. Não há números escolhidos à mão.

## O que os ataques deram (pesquisa)

| Ataque | Resultado |
|---|---|
| Bateria estatística (1 MB) | pior \|z\| = 1,4 |
| Avalanche (chave e nonce) | 0,50 |
| Voltas reduzidas (diferencial, cubos, integral) | cai até 2 voltas; com chave relacionada, até 3. Com 4 e mais, nada |
| Ferramentas de 2026 (dezembro): trilhos com SAT, diferencial-linear com até 2^30 pares, rede neuronal | cai até **3 voltas**, com e sem chave relacionada. Com 4, nada (`pesquisa/cifras/FERRAMENTAS_2026.md`) |
| Chaves fracas, 40 chaves com 3 e 4 voltas | nenhuma |
| Falsificações, em 9 formas diferentes | 0 em 3000 em cada uma |
| Rotacional (próprio das cifras ARX) | só passa 1 volta |
| Nonce repetido | vaza o 1.º bloco diferente, como qualquer cifra de fluxo (na app o nonce é aleatório, de 16 bytes) |

**Margem:** 21 voltas contra 3 quebradas dá 7×, com ou sem chave relacionada (na app ninguém
escolhe as chaves: saem de HMAC). Até dezembro de 2026 contava 10× sem chave relacionada; as
ferramentas de 2026 tiraram mais uma volta. A melhor das outras cinco tinha 8× sem autenticação,
medida com as ferramentas antigas. Para comparar: o ChaCha perde a chave com 7 a 7,5 das 20 voltas
(uns 2,7×), e o Ascon com 7 das 12 da inicialização (1,7×).

## O que os testes da app garantem

| Garantia | Teste |
|---|---|
| A cifra nunca muda: vetores fixos tirados do protótipo em Python (0, 1, 31, 32, 33, 64 e 91 bytes, a permutação sozinha, e o SHA-256 de 1000 bytes cifrados). Mudar uma só rotação faz falhar este teste | `knownAnswersNeverChange` |
| Cifra e decifra todos os tamanhos de 0 a 200 bytes, com o tamanho exato mais 8 | `sealsAndOpensEveryLengthWithExactSize` |
| Qualquer alteração é recusada: cada bit, cortar ou acrescentar 1 byte, trocar blocos, outra chave, outro nonce | `anyChangeIsRefused` |
| Avalanche: mudar 1 bit da chave ou do nonce muda cerca de metade dos bits | `avalanche` |
| O fluxo não tem desvios simples (frequência dos bytes, bits a 1) | `streamLooksRandom` |
| Funciona em todos os estilos de disfarce; sem o código, ou com outro, não abre | `secretCodeUsesQuinasInEveryStyle` |
| É a 1.ª camada e as outras ficam: por baixo do ChaCha20 está a Quinas, e sem ela não aparece PGP | `quinasIsTheFirstLayerAndTheOthersStay` |
| Etiqueta de fora certa mas a Quinas alterada por dentro: recusada | `outerTagRightButQuinasTamperedIsRefused` |
| As mensagens da 1.4 à 1.4.6 continuam a abrir | `oldMessagesStillOpenButOldAppsCannotReadNewOnes` |

## Limites

- **Ninguém de fora a atacou.** Os ataques foram feitos por um só atacante, durante horas, a um
  protótipo. Os ataques académicos costumam ganhar 1 a 3 voltas sobre estes. Com 21 voltas há
  folga para isso, mas folga não é prova. É por isso que nunca está sozinha.
- **Não torna o disfarce mais difícil de detetar.** Muda os bytes, e não a forma como são escritos
  em prosa. Isso é trabalho para o detetor estatístico (ver `IDEIAS.md`).
- **É mais lenta que o ChaCha20** (21 voltas por bloco). Para mensagens de texto não se nota.
- **Uma app 1.4.6 ou mais antiga não abre as mensagens novas com código.** As duas pessoas têm de
  atualizar.
- **Não mudar.** As mensagens enviadas dependem de cada pormenor. Uma melhoria é uma Quinas v2, com
  outro nome e outro formato, e a v1 continua a abrir.

## História

Antes da Quinas, a 1.5 teve no código uma primeira cifra própria, a "cifra Reczi": uma rede de
Feistel rotativa, por fora do ChaCha20. Nunca foi publicada (não saiu nenhum APK com ela). Foi
substituída pela Quinas antes de sair, por isso nenhuma mensagem enviada depende dela.
