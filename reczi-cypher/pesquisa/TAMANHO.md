# Mensagens mais curtas (estudo da 1.6)

Pergunta: onde vão os bytes de uma mensagem curta, e o que se pode cortar sem perder segurança e sem
mexer no PGP? As medições saem de `core/src/test/kotlin/app/reczi/pgp/core/TamanhoTest.kt`, que só
corre quando pedido (`gradle test -Ptamanho=1`) e escreve as tabelas sem falhar. A mensagem é
"Chego às 8." (12 bytes), com chaves Curve25519 e destinatários escondidos, como a app faz.

## Onde vão os bytes

| Mensagem | PGP | Pacotes | Disfarce 1.5 | Disfarce 1.6 | Com código (1.6) |
|---|---|---|---|---|---|
| Normal: para o Bob e para mim, assinada | 383 B | 2 cópias da chave de sessão (96 B cada) + dados cifrados (191 B) | 404 B | 366 B | 374 B |
| Compacta: só para o Bob, sem assinatura | 161 B | 1 cópia (96 B) + dados cifrados (65 B) | 181 B | 159 B | 167 B |

Os dados cifrados da mensagem normal levam 191 bytes, mas o texto só tem 12. O resto é a
assinatura (mais de 100 bytes), o cabeçalho do texto, o prefixo aleatório e a verificação de
integridade. Cada cópia da chave de sessão para X25519 tem 96 bytes. Desses, 80 são aleatórios: o
ponto efémero (32) e a chave embrulhada (48). Os outros 16 são sempre iguais quando o destinatário
está escondido.

## O que a 1.6 cortou

A **Moldura** tira, antes de cifrar o disfarce, o que no PGP é sempre igual:

- os 16 bytes fixos de cada cópia escondida da chave de sessão;
- o cabeçalho do pacote de dados cifrados.

No primeiro byte fica escrito quantas cópias havia, e do outro lado a Moldura repõe o PGP byte a
byte. Ao embrulhar, ela própria confirma que o consegue repor. Se não conseguir, ou se o PGP não
tiver a forma esperada (RSA, ou destinatários à vista), manda-o inteiro, só com mais esse byte. Numa
mensagem grande, o pacote de dados vai em partes e fica como está: saem só os bytes fixos das
cópias. Os testes estão em `MolduraTest`, e um deles escreve o formato à mão a partir desta
descrição.

O **nonce** do disfarce passou de 16 para 12 bytes. 96 bits aleatórios chegam: só ao fim de uns 2^48
mensagens é que dois nonces teriam boa probabilidade de coincidir.

| | Normal | Compacta |
|---|---|---|
| 1.5 | 404 B | 181 B |
| 1.6 | 366 B (−38 B, −9%) | 159 B (−22 B, −12%) |

Com chaves RSA, a Moldura não se aplica: cada cópia RSA tem mais de 500 bytes, quase todos
aleatórios. Só se ganha o nonce, e o disfarce fica com o PGP mais 17 bytes (1706 → 1723 numa
mensagem normal).

## O que não cortei, e porquê

- **A etiqueta de fora (4 bytes).** É o que recusa uma mensagem mexida antes de chegar ao PGP, e o
  que faz a app reconhecer os seus disfarces: um texto ao acaso passa 1 vez em 4 mil milhões. Com 2
  bytes, passava 1 em 65 mil, e cada um custava uma tentativa de desencriptar.
- **O nonce abaixo de 12 bytes.** Com 8, dois nonces iguais já seriam prováveis ao fim de uns 4 mil
  milhões de mensagens. Nonces iguais dão o mesmo fluxo de cifra, e isso revelaria a diferença entre
  as duas mensagens. Não vale 4 bytes.
- **Compressão.** Numa mensagem curta não há nada a comprimir: o texto tem 12 bytes, e o resto são
  chaves, assinatura e etiquetas, que são aleatórios.
- **A assinatura e a cópia para mim.** São o que o modo compacto já tira (de 366 para 159 bytes). Em
  troca, o destinatário não confirma quem escreveu e eu não consigo reler. Fica como escolha, não
  como regra.
- **Tudo o que é PGP por dentro.** Uma chave de sessão AES-128 em vez de AES-256 pouparia 16 bytes por
  cópia. Uma assinatura com menos subpacotes também pouparia alguns. As duas coisas mexem no PGP, e
  ficaram de fora.

### Uma ideia que fica para decidires: "modo só código"

Está descrita em `IDEIAS.md` (ponto 4, "Conversa privada"). Entre duas pessoas que trocaram uma
chave aleatória em pessoa, a mensagem podia ir só com uma cifra simétrica, sem PGP por baixo. "Chego
às 8." ficaria com uns 40 bytes: nonce, texto e uma etiqueta completa de 16 bytes. Hoje são 159 no
modo compacto (374 numa normal com código). Seria 4 vezes mais curta do que a compacta, em todos os
formatos: um poema de uns 10 versos, uma conversa de umas 25 frases.

O preço:

- deixa de ser PGP;
- a chave combinada passa a ser a única proteção, por isso tem de ser aleatória (por QR) e não uma
  frase inventada. Hoje, quem adivinha a frase do código só tira a camada de fora (a 150 ms por
  tentativa, ver AUDITORIA.md); nesse modo, lia a mensagem;
- não há assinatura.

Não mexe no PGP, que fica tal como está, mas é um caminho sem ele: por isso ficou para decidires.
No plano repensado depois da 1.6 (`IDEIAS.md`), junta-se às chaves que rodam.

## Tamanho de cada formato

Médias de 20 disfarces de "Chego às 8.", sem código, em unidades do formato (versos, frases ou barras):

| Formato | ECC normal | ECC compacta | RSA normal | RSA compacta |
|---|---|---|---|---|
| Poema | 95 | 41 | 447 | 158 |
| Crónica | 129 | 59 | 589 | 208 |
| Conversa | 230 | 102 | 1073 | 380 |
| Diário de viagem | 180 | 79 | 839 | 297 |
| Relato de futebol | 121 | 54 | 563 | 200 |
| Letra de rap | 108 | 48 | 508 | 180 |
| Letra de rap 2 | 123 | 54 | 572 | 203 |

Com código secreto (ECC, normal / compacta): poema 97 / 43, crónica 131 / 60, conversa 233 / 106,
viagem 183 / 84, futebol 122 / 57, rap 111 / 50, rap 2 125 / 56.

A conversa tem mais frases porque são curtas ("Bora tomar um café daqui a bocado?"). Em caracteres, fica a meio da
tabela.

## Densidade

Com 2000 bytes aleatórios:

| Formato | Bits por palavra | Caracteres por byte |
|---|---|---|
| Código | (uma linha só) | 1,3 |
| Palavras (antigo) | 8,00 | 5,9 |
| Poema | 4,80 | 9,2 |
| Letra de rap | 3,01 | 14,0 |
| Letra de rap 2 | 2,77 | 15,6 |
| Relato de futebol | 2,13 | 22,5 |
| Conversa | 1,95 | 22,0 |
| Crónica | 1,84 | 24,3 |
| Diário de viagem | 1,76 | 28,8 |

Um texto que se lê como português normal gasta poucas escolhas por frase, e por isso leva poucos
bits. É por isso que a prosa é comprida.

## Tempo a abrir

Ao abrir uma mensagem normal (assinada, destinatários escondidos), a mediana de 5 neste portátil
passou de 1109 ms (1.5) para 391 ms (1.6). Isto não veio do tamanho. Veio da correção do achado 7
(AUDITORIA.md): a chave privada abre uma vez, em vez de uma vez por cada cópia experimentada.

## Conclusão

A 1.6 cortou cerca de 10% dos bytes sem perder nada: só saiu o que era sempre igual. A diferença
grande continua a estar noutros sítios:

- no modo compacto, que corta 57%;
- na escolha do formato: o poema gasta menos de metade dos caracteres da crónica, e o código cerca
  de um vigésimo.

Para ir muito mais longe, era preciso mexer no PGP (o "modo só código" acima) ou escrever textos mais
densos, que já não se leriam como português normal.
