# Modelo formal da conversa privada (ponto 8)

Um modelo da conversa privada (`core/.../ConversaPrivada.kt`, versões 1 e 2) para o ProVerif 2.05.
O ProVerif prova, ou encontra um ataque, contra um atacante que controla a rede: lê, apaga, muda e
inventa mensagens, e corre quantas sessões quiser. Cada cenário muda o que o atacante sabe.

É a "revisão de fora mais barata" do ponto 8 do `IDEIAS.md`. A outra metade do ponto 8, a revisão
às cegas por outra sessão, continua à espera do teu OK.

## Como correr

1. **O ProVerif 2.05.**
   - Fonte: `proverif2.05.tar.gz` em bblanche.gitlabpages.inria.fr/proverif, com o SHA-256
     `4871f53c32ab4a04669a060c4886ba5d9080496963fb980a9a62d2c429ceabc4`.
   - Precisa do OCaml (no Ubuntu, o pacote `ocaml-nox`).
   - Compila-se com `sh ./build -nointeract`.
2. **Os cenários:** `bash correr.sh /caminho/para/proverif /pasta/dos/registos`.
   - Corre até 3 ao mesmo tempo, cada um com 3,5 GB e 2 horas no máximo.
   - Escreve o resumo em `resultados.txt`.
   - Os registos completos, com a derivação de cada ataque, ficam na pasta dada.
3. **Um cenário só:** `proverif -lib conversa v2-1-codigo.pv`.

Os onze levaram uns 10 minutos, 3 de cada vez, num computador de 4 núcleos (entre 1,5 e 3,5 minutos
cada). Os três de sigilo para trás (`v1-2`, `v2-4`, `v2-5`) usam `set selFun = Term`: com a
estratégia do ProVerif por omissão, passavam dos 10 minutos sem acabar. A estratégia muda o tempo,
não a validade do resultado.

## O que está no modelo

**A biblioteca `conversa.pvl`** tem as peças e os papéis, com os números de linha do código. Os
cenários `v*.pv` só dizem o que o atacante sabe e o que se pergunta.

- **Versão 2, quem começa (I) e quem recebe (R):**
  - o começo junta o psk (o código com as duas chaves estáticas), a chave nova de I, es e ss;
  - a primeira resposta junta ee e se;
  - a terceira mensagem vem depois da catraca DH, com uma chave nova de I.
- **Versão 1:** a chave inicial de quem recebe sai do código.
- **Cada mensagem:** ChaCha20-Poly1305 por fora, com o cabeçalho autenticado, e a Quinas por dentro,
  com a chave da mensagem tirada da corrente.
- **O elenco:**
  - a Ana e o Rui são honestos (os nomes dos testes `v2_limite_`);
  - o Carlos é desonesto: o atacante tem a chave estática dele e os códigos que ele combinou com os
    outros dois;
  - todos falam com todos, nos dois sentidos, em sessões sem limite;
  - a versão 1 corre ao lado da 2, com os mesmos códigos, como na app antes de chegar a primeira
    mensagem da versão 2.

## Os resultados

O ProVerif responde "true" quando prova a propriedade para qualquer número de sessões, e "false"
quando encontra um ataque. Nos controlos positivos, "false" é o certo: quer dizer que a conversa
honesta chega ao fim, e que o modelo não prova tudo por ter um erro que impede as mensagens de abrir.

| Cenário | O que o atacante sabe | O que cai |
|---|---|---|
| `v2-0` | nada | nada: os seis textos ficam secretos e ninguém aceita uma mensagem que o outro não escreveu |
| `v2-1` | o código, desde o início | nada |
| `v2-3` | as duas chaves PGP, desde o início, sem o código | nada |
| `v2-6` | o código, e pode pôr os dois telemóveis a fazer a conta do PGP com a mesma chave | nada |
| `v2-2` | o código e a chave PGP do Rui, desde o início | o que a Ana escreve ao Rui; a Ana aceita o atacante como se fosse o Rui; o Rui aceita um começo falso "da Ana". O que o Rui escreve continua secreto |
| `v2-4` | o código e a chave PGP do Rui, só depois das conversas | o começo que a Ana mandou ao Rui, e mais nada |
| `v2-5` | o código e as duas chaves PGP, só depois das conversas | os dois começos, e mais nada |
| `v2-7` | nada, mas manda outra vez um começo já aberto | no modelo, abre duas vezes; na app não (ver "O que o modelo NÃO cobre") |
| `v1-0` | nada | nada |
| `v1-1` | o código, desde o início | tudo: na versão 1, o código é a única identificação |
| `v1-2` | o código, só depois das conversas | os começos; as respostas não |

As respostas do ProVerif, linha a linha, estão no `resultados.txt`. Todos os cenários, menos o
`v2-7`, têm o elenco todo: o Carlos e as duas versões ao mesmo tempo.

## O que o modelo acrescenta aos testes

Quase tudo confirma os limites que o `THREAT_MODEL.md` já dizia. O que é novo:

- **A falsificação com a chave roubada (KCI) fica pelo começo.** Quem tem o código e a chave PGP do
  Rui consegue que ele aceite um começo falso em nome da Ana. Mas não lê a resposta do Rui, que
  precisa da chave da Ana, nem consegue escrever a mensagem seguinte. O `THREAT_MODEL.md` dizia só
  que o atacante "se faz passar" pela Ana.
- **Usar a subchave PGP também na conversa não abre nada.** No `v2-6`, o atacante escolhe qualquer
  ponto, manda os dois telemóveis fazer a conta do PGP com ele e vê o resultado. Tudo continua
  provado. Isto conta com as derivações do PGP e da conversa serem independentes.
- **A versão 1 ao lado da 2, com o mesmo código, não enfraquece a 2.**
- **O sigilo para trás tem um limite exato:** mesmo com o código e as duas chaves PGP, mais tarde só
  abrem os começos.

## O que o modelo NÃO cobre

- **O estado da conversa:**
  - a lista de começos vistos (o reenvio está no v2-7, só para mostrar que o modelo não o cobre);
  - as chaves saltadas, com o máximo de 50 por corrente, de 200 no total e o prazo de 7 dias;
  - os começos ao mesmo tempo;
  - a recusa de começos da versão 1 depois da versão 2.

  Tudo isto tem testes (`ConversaV2Test`, `ConversaPrivadaTest`).
- **Em cada corrente, só a primeira mensagem (n = 0).** As seguintes avançam a corrente com o HMAC
  (a catraca simétrica), e isso não está no modelo.
- **Só a primeira catraca DH, até à terceira mensagem.**
  - O sigilo para trás está provado contra quem fica depois com as chaves de longo prazo (o código e
    as chaves PGP).
  - Não está provado contra quem copia o estado a meio da conversa.
  - A cura depois dessa cópia também não.
- **O selo de fora (`Disguise.hideChat`) e o disfarce.**
- **As peças são perfeitas no modelo:**
  - o X25519 não tem pontos de ordem baixa (o código recusa o segredo nulo);
  - o HKDF e o HMAC são funções ao acaso, diferentes para cada etiqueta;
  - o ChaCha20-Poly1305 e a Quinas são cifras autenticadas sem falhas.

  Os ataques à escrita da chave (o bit 255) não se exprimem aqui; têm o seu teste.
- **É um modelo simbólico, não computacional:** não dá probabilidades nem tamanhos de chave.
- **As chaves PGP:** cada um tem a chave pública certa do outro, verificada por impressão digital,
  QR ou NFC.

## Um erro do modelo, apanhado antes dos resultados

Na primeira versão, os valores sorteados (`new`) vinham depois das mensagens recebidas, como no
código. O ProVerif liga cada valor sorteado a tudo o que o papel recebeu antes, e os termos cresciam
sem fim: uma pergunta não acabou em 10 minutos. Com os sorteios no início de cada papel, a mesma
pergunta acabou em 1 segundo. O protocolo é o mesmo, porque um valor sorteado mais cedo continua
fresco.
