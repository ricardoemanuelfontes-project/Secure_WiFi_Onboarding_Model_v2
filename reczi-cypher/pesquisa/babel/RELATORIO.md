# Cifra Babel: inventar, atacar, corrigir

Pesquisa, não código da app. Nada disto está ligado ao Reczi cypher. Os protótipos estão em Python,
nesta pasta, e cada número deste relatório sai de um script que se pode correr de novo.

## 1. O que já existe (pesquisa)

| O que existe | Ideia | Como caiu |
|---|---|---|
| Substituição homofónica (Mântua, 1401) | Cada letra tem vários símbolos possíveis, para achatar as frequências | Programas especializados quebram-nas; o Zodiac 340 foi resolvido em 2020 |
| Handycipher | Substituição com 3045 símbolos não determinística e letras de engano | Cifra de papel e lápis; pequena |
| Chaocipher (1918) | Dois alfabetos que se baralham depois de cada letra | Texto conhecido (2010); só texto cifrado com 75 letras (Lasry, 2021) |
| RC4 e família (RC4A, VMPC, Spritz) | Uma permutação de 256 valores que vai trocando entradas | Desvios estatísticos em 20 variantes; o Spritz tem desvios provados e recuperação do estado |
| Base2048 e Base65536 (qntm) | Escrever bytes com milhares de caracteres Unicode, de vários alfabetos | Não é cifra: é só escrita, sem chave |
| Cifras de substituição com Unicode | Trocar letras por letras de outro bloco Unicode | Deslocamento fixo, trivial |

Não encontrei nada que junte as quatro coisas: (1) um alfabeto de milhares de glifos de vários
idiomas, (2) baralhado pela chave e que muda a cada glifo, (3) homófonos escolhidos ao acaso no
momento de cifrar, que mudam o próprio estado, e (4) um selo de integridade feito pela própria torre.
Isso não prova que não exista: diz só que não o encontrei.

## 2. A invenção: a torre de Babel

- **A torre:** 2048 glifos (latim, grego, grego antigo, cirílico, arménio, georgiano, hiragana,
  katakana, coreano e chinês; ver `glifos.py`), baralhados pela chave. É o alfabeto secreto da
  mensagem.
- **Um byte, um glifo:** cada glifo leva 11 bits, 8 de dados e 3 de homófono. O homófono é tirado
  ao acaso no momento: a mesma mensagem, com a mesma chave, nunca sai igual.
- **Rotativa:** depois de cada glifo, a torre troca entradas de lugar e o glifo escrito realimenta o
  estado. Em cada posição há um alfabeto diferente.

## 3. As versões e os ataques

Os ataques correm em versões pequenas da cifra (8, 16, 32 ou 64 glifos em vez de 2048), como se faz
na criptanálise a sério: os defeitos são os mesmos, mas aparecem com muito menos amostras. "z" é
quantos desvios-padrão um número se afasta do que daria o puro acaso. Até cerca de 3 é ruído;
acima de 5 é um defeito real.

### v1: a ideia crua (`babel.py`)

Torre baralhada, dois ponteiros (i, j) e um acumulador (a), como no RC4. Depois de cada glifo há
duas trocas na torre e o glifo escrito soma-se ao acumulador.

| Ataque | Resultado | |
|---|---|---|
| Desvio por posição (1 milhão de chaves) | pior z = 2,4 | passa |
| Índice de coincidência com português real | 1,001 (o acaso dá 1,000) | passa |
| Alterar um glifo a meio | o resto sai todo errado (99,6%) | passa |
| **Mesma chave em várias mensagens** | o 1.º glifo é uma substituição fixa: índice de coincidência 13,7 na 1.ª coluna | **QUEBRADA** |
| **Pares de glifos seguidos, texto constante** (16 glifos, 64 milhões) | z = +22,6; com o gerador de acaso partido, z = +98 | **QUEBRADA** |
| Texto conhecido: recuperar a torre | 8 glifos: 0,1 s. 16 glifos, com os ponteiros oferecidos: 2,5 milhões de nós (22 s) | só nas versões pequenas |

O que se aprendeu: (1) duas mensagens com a mesma chave não podem começar no mesmo estado;
(2) duas trocas por glifo mexem pouco na torre, e o par (glifo, glifo seguinte) denuncia a
estrutura, exatamente como os desvios conhecidos do RC4.

Um erro meu, apanhado a tempo: o primeiro teste de "repetições a curta distância" mostrava
repetições a menos (z até −5,2), mas o defeito era do teste. Não descontava que as primeiras
posições de cada chave têm menos comparações. Corrigido o teste, a v1 dá |z| ≤ 2,3 nas repetições.
Os desvios dos pares com texto constante não dependem disto e mantêm-se.

### v2: semente e selo (`babel2.py`)

- **Semente:** 4 glifos ao acaso antes da mensagem.
- **Selo:** 4 glifos no fim, que resumem a torre.

| Ataque | Resultado | |
|---|---|---|
| Mesma chave em 3000 mensagens | o índice de coincidência fica em 1,0 em todas as colunas; o 1.º glifo já corresponde a vários bytes | **corrigido** |
| **Falsificar o selo: cortar o último glifo** | passa 1 vez em 8, em vez de 1 em 512 (×64) | **QUEBRADA** |
| **Falsificar o selo: acrescentar um glifo** | ×64 | **QUEBRADA** |
| Falsificar: trocar dois glifos vizinhos | ×3,2 | defeito |
| Falsificar: trocar um glifo, tirar um do meio, colar A com B, juntar, glifos ao acaso | ×0,9 a ×1,2 | passa |

Porquê: cada glifo do selo resumia o estado no seu próprio momento. Por isso qualquer pedaço final
do selo era também um selo válido, e só o 1.º glifo protegia de facto.

### v3: núcleo novo e selo de uma só fotografia (`babel3.py`)

- **Núcleo:** em cada glifo, duas voltas à torre com três ponteiros (i com passo ímpar secreto, j, k)
  e uma máscara tirada de uma consulta tripla, z = T[j + T[i + T[z + k]]]. A ideia vem do Spritz.
- **Selo:** todos os glifos do selo saem de uma única fotografia do estado no fim dos dados.

| Ataque | Resultado | |
|---|---|---|
| Pares com texto constante (16 glifos, 64 milhões) | z = −0,2 (na v1 era +22,6) | **corrigido** |
| Mesma chave, índice de coincidência | 1,0 em todas as colunas | passa |
| **Falsificar: cortar ou acrescentar um glifo** | ×1,6 (11 desvios-padrão) | defeito residual |
| Outras falsificações | ×0,9 a ×1,05 | passa |

Porquê o resíduo: o "fecho" que separa os dados do selo só mexia no acumulador `a`, e as voltas da
torre não usam o `a`. As torres do emissor e do recetor ficavam quase alinhadas.

### v4: o glifo mexe nas voltas, o fecho mexe em tudo (`babel4.py`)

- O glifo escrito entra também no ponteiro `k`, que as voltas da torre usam.
- O fecho mexe em `a`, `k`, `j` e `z`, e só acontece no fim dos dados.

| Ataque | Resultado | |
|---|---|---|
| Falsificar o selo (as 9 formas: cortar, acrescentar, trocar vizinhos, trocar um glifo, tirar do meio, colar, juntar, ao acaso, selo de outra mensagem) | todas ao nível do acaso | **corrigido** |
| Pares, repetições e diferenças (16 e 32 glifos, 64 milhões) | pior z = 2,3, também com o gerador de acaso partido | passa |
| Gerador de acaso partido, texto constante, só 8 glifos | pares z = +72,9 | só na versão de 8 glifos |
| Desvio por posição (1 milhão de chaves, 16 e 64 glifos) | pior z = 2,0 | passa |
| Mesma chave, índice de coincidência (3000 mensagens) | 0,98 a 1,04 | passa |
| Texto conhecido: recuperar a torre, 8 glifos | 23 mil nós sem semente; cerca de 110 mil com a semente de 4 | cai, só na versão pequena |
| Texto conhecido: recuperar a torre, 16 glifos | desisti duas vezes aos 60 milhões de nós | não caiu |

O desvio da versão de 8 glifos vem de o estado ser minúsculo (8 posições, 3 ponteiros): com o
gerador de acaso partido e texto constante, a torre volta a estados já vistos. A partir de 16 glifos
desaparece. A cifra real tem 2048.

## 4. O que fica

- A v4 é a primeira versão em que nenhum dos ataques deste relatório passa na versão real.
- O ataque que mais rendeu foi o de **texto conhecido**: com 8 glifos cai em segundos, e com 16
  não caiu. Entre uma coisa e a outra, o esforço cresceu mais de mil vezes. A versão real (2048)
  está muito longe disto, mas isto não é uma prova de segurança: é só o que estes ataques mediram.
- Continua no grupo das cifras como o RC4: estado secreto que se vai baralhando. Os desvios
  conhecidos do RC4 precisaram de milhares de milhões de amostras para aparecer, e estes testes
  usaram dezenas de milhões. Ataques com mais amostras podem encontrar o que estes não viram.
- A comparação com outras quatro cifras inventadas está em `../cifras/` (aqui com o nome
  Peregrinação).
