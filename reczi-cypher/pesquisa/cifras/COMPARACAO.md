# Cinco cifras inventadas, atacadas e comparadas

Pesquisa, não código da app: nada disto está ligado ao Reczi cypher. São protótipos em Python,
nesta pasta, e cada número deste relatório sai de um script que se pode correr de novo (`rt_*.py`).

A regra foi a mesma para as cinco: inventar a partir de ideias e de história reais, atacar como uma
equipa de ataque a sério (métodos padronizados mais métodos inventados para cada cifra), corrigir o
que os ataques mostraram, e dizer também onde os meus próprios testes erraram.

## 1. As cinco

| Cifra | De onde vem | O que é | Ficheiro |
|---|---|---|---|
| **Charola** | Portugal: a rotunda dos Templários em Tomar (16 lados à volta de um octógono), a Ordem de Cristo (1319), a "política de sigilo" dos Descobrimentos, S. Martinho de Dume (séc. VI), a lenda de Fátima e Oureana | Cifra autenticada (AEAD) em esponja (duplex), estado de 768 bits, só somas, rotações e ou-exclusivos (ARX). O anel de 16 palavras roda um número secreto de lados em cada volta, e o octógono troca palavras por uma rota secreta | `charola.py` |
| **Tordesilhas** | Espanha: o tratado de 1494 que dividiu o mundo por uma linha, Saragoça (1529), o arquivo de Simancas, a cifra de Filipe II lida por Viète | Bloco de 128 bits, rede de Feistel desequilibrada em que a linha que divide o bloco muda de sítio em cada volta, num sítio secreto. 24 voltas, modo contador | `tordesilhas.py` |
| **Grande Cifra** | França: o nomenclador de Rossignol para Luís XIV (sílabas em números, homófonos, o código "apaga o anterior"), quebrado por Bazeries; a autochave de Vigenère | Texto partido em sílabas e palavras portuguesas, cada uma em códigos de 4 algarismos com homófonos, nulos e armadilhas. Por cima, uma cadeia secreta módulo 10000 com tabela nova em cada mensagem e autochave. Selo de 4 códigos | `grande_cifra.py` |
| **Azulejo** | Mundo árabe: az-zulayj, o girih quase cristalino (Isfahan, 1453), Fibonacci em Bugia, al-Kindi, Ibn ad-Durayhim | Bloco de 128 bits com dois tipos de volta (S-caixa e estrela de bytes; ARX) encadeados pela palavra de Fibonacci, que nunca se repete. 21 voltas, modo contador | `azulejo.py` |
| **Peregrinação** | Fernão Mendes Pinto (1614) | A cifra Babel v4 (ver `../babel/RELATORIO.md`): torre de 2048 glifos de muitas escritas, baralhada pela chave e a mudar a cada glifo, com homófonos ao acaso e selo | `peregrinacao.py` |

## 2. Bateria comum (`rt_comum.py`)

Todas passam a bateria estatística (1 MB de saída, 10 testes do NIST e afins, pior |z| abaixo de
1,7), e o efeito avalanche fica em 0,50 (mudar 1 bit da chave ou do nonce muda metade da saída).

Tamanho de uma mensagem de 86 carateres (91 bytes):

| Cifra | Bytes | Carateres a enviar | Autenticada? |
|---|---|---|---|
| Charola | 160 | 216 (base64) | sim, etiqueta de 128 bits |
| Tordesilhas | 99 | 132 (base64) | **não** |
| Azulejo | 99 | 132 (base64) | **não** |
| Grande Cifra | cerca de 249 | cerca de 249 algarismos | sim, selo de 4 códigos |
| Peregrinação | 270 (UTF-8) | **99 glifos** | sim, selo de 4 glifos |

A Peregrinação é a mais curta em carateres e a mais comprida em bytes. A Grande Cifra é a mais
comprida em carateres, mas só usa algarismos, como um telegrama.

Velocidade dos protótipos: Azulejo 16 MB/s, Charola e Tordesilhas 4,5 MB/s, Grande Cifra 2,5 MB/s
(só a cadeia) e Peregrinação 0,55 MB/s. São números de Python: servem só para comparar entre si.

## 3. Voltas reduzidas: quantas voltas cai cada uma (`rt_voltas.py`, `rt_reforco.py`)

Quando uma cifra tem voltas, ataca-se primeiro com menos voltas, para ver onde deixa de cair. A
margem de segurança é o número de voltas a dividir pelas voltas que caíram.

Ataques usados: diferencial (mudar 1 bit da entrada), diferencial com chave relacionada, cubos
(Dinur e Shamir) e integral (Square), e a bateria estatística. Depois, um reforço nas voltas
seguintes: os 128 bits da entrada, diferenças de um byte inteiro, e cubos de 18 bits.

| Cifra | Voltas | Cai até | Margem | O que a quebra |
|---|---|---|---|---|
| Charola | 12 | 3 (em 1 chave em cada 5) | 4× | diferencial a partir do nonce |
| Tordesilhas | 24 | 3 | **8×** | diferencial, cubos |
| Azulejo | 21 | 4 | 5× | diferencial, cubos, integral |

O reforço não levou nenhuma acima disto. Atenção: são ataques simples. A criptanálise académica
costuma ganhar mais 1 a 3 voltas com trilhos otimizados, por isso as margens reais são menores.

## 4. Ataques próprios de cada cifra

### Métodos inventados para estas cifras

| Ataque | Alvo | Ideia | Resultado |
|---|---|---|---|
| **da Linha** | Tordesilhas | Um bit do lado "alvo" da linha passa a volta sem mexer em nada; o perfil da avalanche denuncia onde a linha passa, que é segredo da chave | Descobre a 1.ª linha em 20 de 20 chaves com 1 volta, 16 com 2, 7 com 3, 0 com 4 |
| **do Sigilo** | Charola | As rodas e rotas secretas mudam a difusão de chave para chave: há chaves fracas? | Sim, com 3 voltas: 21% das chaves são fracas (z até 51). Dependem da roda: na 3.ª volta, as rodas 13 e 15 dão 54% de chaves fracas e a roda 1 dá 0%. Com 4 voltas, percorri as 4096 combinações de rodas possíveis: nenhuma é fraca (a pior dá z = 5,4 com poucos pares e cai para 4, o nível do acaso, quando medida outra vez com 16 vezes mais) |
| **do Espelho** | Azulejo | A S-caixa óbvia (inverso módulo 257) satisfaz s(x ^ ff) = s(x) ^ ff | Encontrado ao desenhar, antes de existir cifra. Com essa S-caixa, o espelho passa a 1.ª volta sempre, vê-se a 2 voltas (z = 42) e ainda numa chave em 6 a 4 voltas (z = 8). Trocada pela al-Jabr (mínimo teórico: DDT 4, LAT 16), desaparece à 2.ª volta |
| **de Fibonacci** | Azulejo | Deslizar a cifra contra si própria com uma chave relacionada, ao longo dos períodos da palavra das voltas (13, 18 e 20) | Sem as constantes do número de ouro, o deslize funciona sempre; com elas, nunca. As constantes são a peça que segura isto |
| **de Bazeries** | Grande Cifra | O atacante mais forte (conhece os códigos e os cifrados) tenta recuperar a tabela secreta da mensagem, por adivinhar e deduzir | Tabela de 8 a 16 entradas: instantâneo. 24: 0,3 a 3,4 milhões de nós. 32: uma vez em 14 milhões, duas vezes desisti aos 30 milhões. A cifra real tem 10000, e a mensagem é muito mais curta do que a tabela |
| **Acaso Partido** e **Fotografia** | Peregrinação | Gerador de acaso partido; alinhar o selo depois de cortar ou acrescentar | Ver `../babel/RELATORIO.md`: na v4 só a versão de 8 glifos mostra desvios, e as 9 falsificações ficam ao nível do acaso |

### Métodos padronizados

| Ataque | Charola | Tordesilhas | Grande Cifra | Azulejo | Peregrinação |
|---|---|---|---|---|---|
| Falsificar (mudar, cortar, acrescentar, trocar, ao acaso, outro nonce) | 0 em 3000, em todas as 7 formas | sem autenticação: tudo passa | 0 em 3000, em todas as 7 formas | sem autenticação: tudo passa | ao nível do acaso |
| Nonce repetido | vaza o 1.º bloco diferente (como qualquer cifra de fluxo); depois o estado diverge (0,498) | **dois textos somados** (CTR) | vaza o 1.º código diferente; a autochave faz divergir logo a seguir | **dois textos somados** (CTR) | não há nonce: a semente ao acaso faz esse papel |
| Frequências (al-Kindi) | — | — | sem homófonos z = 12817; com homófonos z = 36; com a sobrecifra z = 0,7 | — | índice de coincidência 1,0 |
| Texto conhecido | — | — | o nomenclador sozinho deixa ler 42% de outra mensagem: tudo depende da sobrecifra | — | 8 glifos cai, 16 não |

## 5. Comparação final

| | Charola | Tordesilhas | Grande Cifra | Azulejo | Peregrinação |
|---|---|---|---|---|---|
| Margem nas voltas | 4× | **8×** | sem voltas | 5× | sem voltas |
| Autenticada | **sim** | não | sim | não | sim (selo curto: 32 bits) |
| Pior achado | chaves fracas com voltas reduzidas | a linha vê-se até 3 voltas | nonce repetido vaza 1 código | o espelho (corrigido no desenho) | estado minúsculo nas versões de 8 glifos |
| Tempo constante (contra ataques de tempo) | **sim**: só ARX, sem tabelas | não: S-caixa em tabela | não: tabelas | não: S-caixa em tabela | não: torre em tabela, como o RC4 |
| De onde vem a força | da permutação inventada (as rodas e rotas saem de HMAC) | das voltas inventadas, mas a S-caixa, as linhas e as chaves saem de HMAC | quase toda do HMAC que faz a tabela e a cadeia de cada mensagem | **toda inventada**, incluindo a preparação das chaves | da torre inventada (baralhada por HMAC) |
| Originalidade | média: esponja ARX conhecida, rodas e rotas secretas novas | alta: a linha móvel e secreta | média: ideias antigas juntas de forma nova | alta: voltas quasiperiódicas | **a mais alta** |

O que eu diria, com honestidade:

1. **Nenhuma destas deve substituir o ChaCha20 ou o PGP.** Foram atacadas por uma pessoa (um
   modelo) durante horas; as cifras a sério são atacadas por centenas de pessoas durante anos.
2. **Das cinco, para a app, seria a Charola** (e melhor ainda a Quinas, a convergente: secção 6), com
   uma correção: as rodas deixam de ser secretas e passam a ser fixas, escolhidas pela melhor
   difusão. O ataque do Sigilo mostrou que o segredo das rodas não dá força nenhuma e cria chaves
   fracas (com 3 voltas; com 4 já nenhuma combinação é fraca, mas o segredo também não ajuda). É a única que corre em tempo constante sem esforço (não tem tabelas) e já vem
   autenticada.
3. **A Tordesilhas tem a melhor margem**, mas precisa de autenticação à parte e de uma S-caixa
   sem tabela para correr em tempo constante.
4. **O Azulejo é a mais "inventada"** (até a preparação das chaves é nova) e foi a que mais ensinou:
   dois defeitos de desenho (a S-caixa espelho e o deslize sem constantes) apanhados por ataques
   inventados para ela.
5. **A Peregrinação é a mais original**, e a única que muda a forma da mensagem (glifos de muitas
   escritas). É também a menos compreendida: pertence à família do RC4, onde os defeitos só
   aparecem com milhares de milhões de amostras.

## 6. A convergente

Com estes resultados, juntei o melhor das cinco numa só, a **Quinas**: ver `QUINAS.md`. Está na app
desde a 1.5, como primeira camada do disfarce com código secreto (ver `CIFRA_QUINAS.md` na raiz).

## 7. Erros meus apanhados pelo caminho

Fica aqui de propósito: um teste errado é tão perigoso como uma cifra errada.

- **Falso alarme nos cubos:** os cubos de 18 bits começaram com 8 contextos. Com 8, o acaso já
  dá 1 a 2 bits "constantes" por cubo, e marquei como quebradas voltas que não estavam. Repetido
  com 20 contextos, não havia nada.
- **Falsificações que não falsificavam:** a primeira versão do teste de "mudar 1 bit" às vezes não
  mudava nada (escolhia a posição e o bit em sorteios separados) e dava "aceites 1061 em 3000".
  Corrigido o teste, 0 em 3000.
- **Um mínimo assustador que era sorte:** uma corrida de avalanche da Charola deu um mínimo de
  0,398 (4,6 desvios-padrão). Repetido com 2000 chaves e bit a bit da chave, o desvio é igual ao
  do acaso.
- **Da cifra Babel:** um teste de repetições que contava mal as primeiras posições (ver o
  relatório da Babel).

A lição é a mesma das quatro vezes: antes de acreditar num resultado, medir quanto dá o puro
acaso no mesmo teste, e confirmar que o teste mexeu mesmo naquilo que diz mexer.

## 8. Como repetir

```
cd pesquisa/cifras
python3 rt_comum.py                        # bateria, avalanche, tamanho
python3 rt_voltas.py Charola               # voltas reduzidas (também Tordesilhas, Azulejo)
python3 rt_reforco.py Charola 3 4 5        # reforço nas voltas indicadas
python3 rt_especificos.py                  # ataques próprios de cada cifra
python3 rt_chaves.py Charola 3 4           # chaves fracas
python3 rt_sigilo.py; python3 rt_sigilo4.py  # ataque do Sigilo
python3 rt_bazeries.py 8 12 16 24 32       # ataque de Bazeries
python3 rt_quinas.py; python3 rt_voltas.py Quinas   # a convergente
```
