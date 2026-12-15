# Quinas: a cifra convergente

Pesquisa, ainda não está na app. Protótipo em `quinas.py`, ataques em `rt_quinas.py` e nos
`rt_voltas.py`, `rt_reforco.py` e `rt_chaves.py` (com o nome `Quinas`).

As quinas são os cinco escudetes das armas de Portugal; a tradição liga-as à batalha de Ourique
(1139) e às cinco chagas de Cristo. Aqui cada escudete é uma das cinco cifras de `COMPARACAO.md`,
e de cada uma fica só o que os ataques deixaram de pé.

## 1. O que vem de cada uma

| De | Fica | Fica de fora, e porquê |
|---|---|---|
| **Charola** | A geometria (anel de 16 palavras à volta de um octógono de 8, 768 bits). Só somas, rotações e ou-exclusivos: tempo constante, sem tabelas. O modo duplex autenticado, com a chave a entrar no início e outra vez no fecho | As rodas secretas: o ataque do Sigilo mostrou que não davam força e criavam chaves fracas (21% com 3 voltas) |
| **Tordesilhas** | A linha que muda de sítio em cada volta, agora **pública** (a rotação do anel segue o número de ouro: 9, 3, 13, 7, 1, 11, 5, 15...). A margem larga | A linha secreta: o ataque da Linha encontrava-a até 3 voltas. A S-caixa em tabela (tempo variável) |
| **Azulejo** | Dois tipos de volta encadeados pela palavra de Fibonacci (21 voltas: 13 A e 8 B). As constantes de ouro em todas as voltas. A estrela i → 3i + 5 (mod 8) no octógono | A S-caixa em tabela |
| **Grande Cifra** | A autochave: o cifrado ocupa a porta do estado e muda tudo o que vem a seguir. Os **nulos**: enchimento opcional para esconder o tamanho exato | O nomenclador (só vale com a sobrecifra; e é caro em tamanho) |
| **Peregrinação** | O fecho que só acontece no fim e o selo de uma só fotografia. Uma mensagem do tamanho exato do texto (o último bloco pode ser parcial, como "um glifo por byte") | A torre em tabela (tempo variável) |

## 2. Como funciona

- **Estado:** 24 palavras de 32 bits: o anel (16) e o octógono (8).
- **Volta A, Procissão (Charola):** arcos (cada lado do octógono liga-se a dois do anel), o anel roda pela linha pública e mistura-se com os vizinhos, a estrela mistura o octógono.
- **Volta B, Laço (Azulejo):** a volta ARX do ChaCha em 6 colunas de 4 palavras.
- **Ordem:** a palavra de Fibonacci ABAABABAABAABABAABABA; depois de cada volta, uma constante do número de ouro.
- **Modo:** duplex com chave. A porta (256 bits) leva os dados; a capacidade (512 bits) nunca se vê. Nonce de 128 bits, etiqueta de 128 bits, dados associados opcionais.
- **Tamanho exato:** nonce 16 + texto + etiqueta 16. Uma mensagem de 91 bytes dá 123 bytes; a Charola dava 160. Com os nulos (para esconder o tamanho), 128.

## 3. Os ataques

| Ataque | Resultado |
|---|---|
| Bateria estatística (1 MB) | pior \|z\| = 1,4 |
| Avalanche (chave e nonce) | 0,50 nos dois |
| Voltas reduzidas (diferencial, cubos, integral, bateria) | cai até **2 voltas**; com chave relacionada, até **3**. Com 4 e mais, nada |
| Reforço (os 128 bits de entrada, bytes inteiros, cubos de 18 bits) com 3, 4 e 5 voltas | nada (pior \|z\| = 4,4, o nível do acaso) |
| Chaves fracas (ataque do Sigilo), 40 chaves com 3 e 4 voltas | **nenhuma** (na Charola eram 21% com 3 voltas) |
| Falsificar: mudar 1 bit, cortar ou acrescentar 1 byte, cortar um bloco, trocar blocos, etiqueta ao acaso, outro nonce, outros dados associados | **0 em 3000** em cada uma das 9 formas |
| Nonce repetido | vaza o 1.º bloco diferente (como qualquer cifra de fluxo); depois o estado diverge (0,499) |
| Rotacional (próprio das cifras ARX) | só passa 1 volta, com ou sem as constantes |

**Margem:** 21 voltas contra 3 quebradas com chave relacionada dá **7×**; sem chave relacionada (na
app as chaves saem de HMAC, ninguém as escolhe), 21 contra 2 dá 10×. A melhor das cinco era a
Tordesilhas, com 8×.

**Uma correção à minha expectativa:** esperava que as constantes de ouro fossem o que trava o
ataque rotacional, e não são. Sem elas, o ataque também não passa da 1.ª volta: quem o trava são
as muitas somas de cada volta. As constantes continuam lá pelo que mostraram no Azulejo (impedem o
deslize) e para nenhuma volta ser igual a outra.

**Comparada com as cinco:** é a única que junta autenticação, tempo constante, margem de 7× ou
mais e nenhuma chave fraca nas testadas, e é a mais curta das autenticadas em bytes (só a
Tordesilhas e o Azulejo, sem autenticação, ficam mais curtos; em carateres, a Peregrinação). O preço é a velocidade:
21 voltas por bloco (3 MB/s no protótipo, contra 4,5 da Charola com 12).

## 4. O que isto não prova

Os mesmos limites das outras cinco: um só atacante (um modelo), horas em vez de anos, protótipo
em Python. Os ataques académicos costumam ganhar 1 a 3 voltas sobre os que usei; com 21 voltas
há folga para isso, mas folga não é prova.

## 5. Proposta para a app (por decidir contigo, nada feito)

A Quinas entra como **primeira camada**: é a primeira a tocar na mensagem, e as outras ficam todas
por fora, sem substituir nenhuma.

```
mensagem PGP  ->  Quinas (1.ª camada, a nossa)  ->  ChaCha20  ->  [cifra Reczi?]  ->  HMAC  ->  palavras do disfarce
```

Porquê por dentro e não por fora: quem ataca mexe primeiro na camada de fora. Assim, o HMAC e o
ChaCha20 (estudados por toda a gente) recusam qualquer mensagem falsificada antes de a Quinas lhe
tocar. Se a Quinas tiver um defeito que eu não vi, o ChaCha20, o HMAC e o PGP continuam a proteger
tudo. Se for o ChaCha20 a falhar um dia, a Quinas e o PGP continuam lá.

Decisões para tomar antes de mexer na app:
1. **A cifra Reczi (a Feistel da 1.5, ainda não publicada)** fica por fora do ChaCha20, ou a Quinas
   ocupa o lugar dela? Ficar é mais uma camada; sair é uma mensagem mais curta e menos código.
2. **Tamanho da etiqueta da Quinas:** 16 bytes (o normal) ou 8 (mais curto, e o HMAC de fora
   também confirma). No disfarce, cada byte a mais custa palavras.
3. Só no disfarce com código secreto (como a cifra Reczi) ou também no outro.

Na app seria em Kotlin, com vetores de teste tirados deste protótipo em Python (como se fez com a
cifra Reczi) e as mensagens antigas a continuar a abrir.
