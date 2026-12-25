# Ponto 9: pessoas a ler poemas

O detetor mede programas, não olhos. Este kit mede os olhos: 20 trechos de poemas, 10 de poetas
portugueses e 10 do poema da app (1.14), misturados e sem título nem autor. Quem lê diz, em cada um,
se acha que é de um poeta (V) ou do programa (P), com que certeza, e se já conhecia o poema.

**Não mostres esta pasta a quem vai ler:** o `chave.json` diz de onde vem cada trecho.

## Como fazer

1. Dá o `kit.pdf` (para imprimir) ou o `kit.html` (para abrir no telemóvel) a umas cinco pessoas.
   Cada uma lê sozinha, sem pesquisar os versos, e preenche a folha do fim.
2. Passa as respostas para o `respostas.csv`, uma linha por pessoa e por trecho:
   `leitor,trecho,resposta,certeza,conheco,porque`. Por exemplo, `Ana,3,P,2,,a rima parece forçada`, ou
   `Rui,11,V,3,C,` para um poema que o Rui já conhecia. Ou manda-mas como estiverem, e eu passo-as.
3. Corre `python3 -I analisar.py chave.json respostas.csv`.

## O que o resultado diz

- **Acertos:** um trecho da app marcado P, ou um verdadeiro marcado V. Ao acaso, acerta-se metade.
- **p:** a probabilidade de acertar tanto ou mais a responder ao acaso. Abaixo de 0,05, as pessoas
  distinguem os poemas da app.
- **Quantas respostas chegam:** com 5 pessoas (100 respostas), só se vê diferença do acaso a partir de
  59 acertos (59%). Com 3 pessoas (60 respostas), a partir de 37 (62%). Menos do que isso não quer
  dizer que o poema engana: quer dizer que não se viu.
- **d':** a sensibilidade de cada pessoa, que não muda por ela marcar muitos ou poucos P (0 = ao
  acaso).
- **Poemas que a pessoa já conhecia:** quem reconhece um poema verdadeiro acerta sem julgar o
  programa, por isso essas respostas saem das contas e aparecem à parte. Um trecho da app que alguém
  julgou conhecer conta nas contas (é um engano a favor da app) e também aparece à parte.
- **O que denuncia o programa:** o script junta o que as pessoas escreveram nos trechos da app que
  apanharam. É a parte mais útil para melhorar o poema.

## Como se fez

- `kit.py` escolhe os trechos, com as regras escritas no início do ficheiro e a semente 2026: o kit
  sai sempre igual com os mesmos ficheiros de entrada.
  - **Os verdadeiros** vêm do corpus de poesia portuguesa em domínio público, do século XIX e modernos,
    no máximo um por obra e dois por autor (o Pessoa e os heterónimos contam como um). Só as obras que
    o gerador nunca viu (H2) davam 9 com trechos limpos; para quem lê, essa separação não conta.
  - **Sem ortografia antiga nem erros do corpus**, que denunciariam a época ou a digitalização e não o
    programa: letras dobradas, consoantes mudas de antes de 1990 ("afectos"), acentos que já não se
    escrevem ("côr", "sáem"), variantes antigas ("espirito", "quizer", "somno", "céo", "deixal-o"),
    palavras partidas pela digitalização ("asp ras" por "ásperas") e apóstrofos perdidos ("outr ora").
    A lista toda está no início do `kit.py`. Cada regra entrou depois de ler as amostras e de ver o que
    escapava. Na última volta, com as regras finais, li as palavras raras de 567 trechos aceites (20
    de outros poetas e 547 do Pessoa): sobram o vocabulário dos poetas, a grafia de Portugal
    ("trémulo", "harmónio") e as onomatopeias do Campos; de grafia antiga, só o "incarnação" do
    Pessoa.
  - **Os da app** vêm do `poemas-app-114.txt`: 30 poemas escritos pelo caminho da app, com mensagens
    PGP de vários tamanhos e o disfarce em poema (`AmostrasPoemaTest`, com
    `-Pamostras.estilo=cancioneiro2`).
  - **Os mesmos cortes para os dois:** entre 8 e 16 versos, no fim de uma estrofe (ou de uma frase, se
    nenhuma estrofe acabar aí), com o tamanho sorteado da mesma maneira.
- `analisar.py` lê as respostas.
- `pdf.js` faz o PDF a partir do HTML (Chromium, pelo Playwright).

## Limites

- **As regras da ortografia não apanham tudo.** Algumas marcas da época passam, sobretudo apóstrofos
  que se perderam no corpus e que dão palavras certas ("bolhas dar" por "bolhas d'ar"). Num trecho
  verdadeiro, isso faz parecer o poeta um programa: joga contra o teste do poeta, não do programa.
- **As regras tiram poemas verdadeiros, e isso não é neutro.** Para a ortografia ser a mesma dos dois
  lados, ficam de fora os poemas com palavras antigas, e com eles parte do vocabulário raro dos poetas
  do século XIX. Os verdadeiros que sobram são um pouco mais parecidos com a língua de hoje, como o
  poema da app. Por isso, o kit mede se o poema da app se distingue da poesia antiga escrita na grafia
  de hoje, e não da poesia antiga tal como foi impressa.
- **A app nunca escreve diálogos nem aspas; os poetas escrevem.** Isso não se tirou: é uma diferença
  verdadeira, que qualquer pessoa pode usar.
- **São trechos, não poemas inteiros.** Uma mensagem curta dá uns 140 versos, e as pessoas só veem 8 a
  16. Um poema inteiro dá mais por onde pegar.
- **Os verdadeiros são poesia antiga** (a de domínio público). A comparação justa seria com poesia de
  hoje, mas essa não se pode copiar para aqui.
- **Cinco pessoas é pouco.** Serve para ver se há uma diferença grande, não uma pequena.
