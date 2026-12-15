# Cifra Reczi (versão 1)

A cifra própria do Reczi cypher, desde a 1.5. O código está em `core/RecziCipher.kt` e os testes em
`core/.../RecziCipherTest.kt`.

## Onde entra

Só no disfarce com **código secreto**. O PGP, o email e o disfarce sem código (chave fixa da app)
ficam como estavam.

```
mensagem → OpenPGP (AES) → ChaCha20 → cifra Reczi → etiqueta → texto disfarçado
```

Cada camada tem a sua chave, e as chaves são independentes:

- as chaves do ChaCha20, da cifra Reczi e da etiqueta saem do código secreto (scrypt com as
  impressões digitais das duas pessoas), cada uma com o seu nome;
- cada mensagem tem um nonce novo de 16 bytes, e as chaves dessa mensagem são HMAC(chave, nonce).

**Regra de ouro: nunca sozinha.** A cifra Reczi foi feita por uma pessoa e testada, mas ninguém a
atacou a sério. Por isso fica sempre por fora do ChaCha20. Se um dia alguém a quebrar, só encontra
ChaCha20. Se alguém quebrar o ChaCha20, encontra a cifra Reczi. Para chegar ao PGP tem de quebrar
as duas, e ainda falta o próprio PGP.

## Como funciona

É uma **cifra de blocos de 128 bits** numa **rede de Feistel**, usada em **modo contador**: cifra os
blocos (0, 0), (0, 1), (0, 2), … e mistura o resultado (XOR) com a mensagem.

É **rotativa**: da chave de cada mensagem sai uma variante diferente da cifra, com:

- 4 tabelas de substituição (S-boxes) de 8 bits, baralhadas pela chave (Fisher–Yates sem enviesamento);
- o número de voltas, de 16 a 24;
- em cada volta: uma chave, uma ordem das S-boxes, três rotações e um multiplicador ímpar;
- chaves de branqueamento à entrada e à saída.

Tudo isto sai de um gerador determinístico: HMAC-SHA256 da chave em modo contador.

Uma volta (`F`, sobre metade do bloco, 64 bits):

1. `x = metade XOR chave da volta`
2. cada um dos 8 bytes passa pela S-box `(j + deslocamento) mod 4`
3. `x = x XOR rotl(x, a) XOR rotl(x, b)` (espalha cada byte pelos vizinhos)
4. `x = x × multiplicador ímpar` (mistura não linear)
5. `x = rotl(x, c)` (traz os bits altos para baixo)

Feistel: `(E, D) → (D, E XOR F(D))`.

## O que os testes garantem

| Garantia | Teste |
|---|---|
| É uma permutação: decifrar devolve o bloco original; cada S-box é uma permutação | `isAPermutationAndDecryptsBack` |
| É rotativa: o número de voltas cobre 16 a 24; cada chave tem as suas S-boxes; chaves que diferem num bit dão saídas sem relação | `rotatesWithEveryKey` |
| Avalanche: mudar 1 bit à entrada muda cerca de 64 dos 128 bits, e cada bit de saída muda com 45 a 55% | `avalanche` |
| O fluxo não tem desvios simples (frequência dos bytes, bits a 1, pares de bytes, blocos repetidos) | `streamLooksRandom` |
| Tirar só uma das camadas não mostra o PGP | `breakingEitherLayerAloneRevealsNothing` |
| Mensagens antigas (1.4 a 1.4.6) continuam a abrir | `oldMessagesStillOpenButOldAppsCannotReadNewOnes` |
| Funciona em todos os estilos de disfarce; sem o código, ou com outro, não abre | `secretCodeUsesTheRecziLayerInEveryStyle` |
| A cifra nunca muda: vetores fixos, confirmados por uma segunda implementação (Python), feita só a partir desta descrição | `knownAnswersNeverChange` |

## Limites

- Os testes mostram que não há defeitos óbvios. Não provam que seja forte: isso só se sabe depois
  de muita gente a atacar. É por isso que nunca está sozinha.
- Não torna o disfarce mais difícil de detetar. A cifra muda os bytes, e não a forma como são
  escritos em prosa. Isso é trabalho para o detetor estatístico (ver `IDEIAS.md`).
- Uma app 1.4.6 ou mais antiga não abre as mensagens novas com código. As duas pessoas têm de
  atualizar.
- **Não mudar.** As mensagens enviadas dependem de cada pormenor. Uma melhoria é uma cifra Reczi
  v2, com outro nome e outro formato, e a v1 continua a abrir.
