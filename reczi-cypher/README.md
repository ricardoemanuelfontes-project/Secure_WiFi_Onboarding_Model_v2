# Reczi cypher

App Android para encriptar e desencriptar mensagens com OpenPGP, compatível com o GnuPG
(e com o `cofre` / Cofre PGP do Debian).

- **Chaves**: criar (Curve25519: ed25519 + cv25519, ou RSA 4096 se precisares; válida 2 anos), importar a tua chave privada
  do computador, partilhar a chave pública, backup da privada, prolongar a validade.
- **Contactos**: importar chaves públicas (colar, ficheiro ou partilhar a partir de outra app) e
  verificar a impressão digital. Só se pode encriptar para contactos verificados. A chave do
  CERT.PT vem com a app (1.10), e cada contacto tem "Ainda é válida?" com atualização da mesma chave.
- **Encriptar**: para um ou vários destinatários, sempre também para ti, assinado por omissão.
  Também podes escolher só a tua própria chave (uma nota para ti).
- **Desencriptar**: mostra o texto só depois de confirmar a integridade, e diz quem assinou.
  O botão "Responder" abre o Encriptar já com o remetente escolhido e com o formato usado da última
  vez com ele.
- **Avisos de validade**: ao abrir, a app avisa das chaves que expiram nos próximos 30 dias. Desde a
  1.10, a validade conta também com a subchave de encriptação, que pode acabar antes da principal.
- **Assinar e verificar** (sem encriptar): texto assinado em claro, pronto a enviar por email
  (por exemplo a um CERT), e ficheiros com a assinatura à parte (`nome.asc`, que o GnuPG verifica
  com `gpg --verify nome.asc nome`). Verifica textos assinados e ficheiros com `.asc` ou `.sig`.
- **Revogar e mudar a palavra-passe**: revogar uma chave (para sempre: deixa de assinar, e os
  contactos deixam de encriptar para ela quando importarem a pública revogada; as mensagens
  antigas continuam a abrir), guardar antes um certificado de revogação, e mudar a palavra-passe.
- **Sem "Version:"**: as mensagens, assinaturas e chaves exportadas não dizem que programa as fez.
- **Ficheiros e fotografias**: "Encriptar um ficheiro…" usa os destinatários escolhidos e guarda
  um `.pgp` normal (abre também no GnuPG); "Desencriptar um ficheiro…" faz o inverso. Desde a 1.15,
  podes vê-lo só dentro da app, sem guardar nada. Se a desencriptação falhar, o ficheiro incompleto é
  apagado.
- **Notas**: bloco de notas encriptado para as tuas chaves. Guardar não pede nada; ler pede a
  palavra-passe. O título de cada nota fica visível na lista e não é protegido pela palavra-passe.
- **QR**: "Mostrar QR" mostra a tua chave pública; "Ler QR" em Contactos importa a de outra pessoa
  com a câmara (ou de uma fotografia). A verificação da impressão digital continua a ser pedida.
- **NFC** (1.11, se os dois telemóveis o tiverem): "Partilhar por NFC" em As minhas chaves e "Ler por
  NFC" em Contactos passam a chave pública num toque, mesmo uma RSA. Um toque para cada sentido.
- **Chaves grandes (RSA)**: não cabem num só QR, por isso vão em vários códigos (3 para uma
  pública RSA 4096, 5 para a privada), mostrados ou impressos em sequência e lidos um a um, por
  qualquer ordem; a app diz quais faltam.
- **Backup em papel**: imprime a chave privada (protegida pela palavra-passe) em QR e em texto;
  restaura-se em Chaves > Importar > Ler QR.

## Organização da app

Uma barra em cima com **☰** (menu), o nome do ecrã e **? Ajuda**. O menu lateral está agrupado:

- **Mensagens**: Escrever (encriptar), Ler (desencriptar), Colar e detetar.
- **Assinaturas**: Assinar e verificar.
- **Pessoas e chaves**: Contactos, As minhas chaves.
- **Outros**: Notas, Definições (bloqueio e backup completo), Como funciona.

Em cada chave, as ações menos usadas estão em dois submenus: **Backup…** (ficheiro, papel,
certificado de revogação) e **Mais opções…** (copiar/enviar a pública, prolongar validade, mudar a
palavra-passe, impressão digital, revogar, apagar). O menu só abre com a app desbloqueada, e o
botão "voltar" fecha-o ou regressa às Mensagens.

- **Colar e detetar**: em Mensagens, vê o que está na área de transferência e leva-o para o sítio
  certo (mensagem para Ler, chave pública para Contactos, texto normal para Escrever).
- **Conversa**: num contacto verificado, abre as Mensagens viradas para ele, com o formato e a
  opção do código secreto usados da última vez, e um atalho "Colar o que recebi".
- **Convidar**: em Contactos, partilha a tua chave pública com instruções para quem ainda não usa
  a app. Ao importar, a app tira a chave do meio do texto.
- **Impressão digital em palavras**: ao verificar um contacto (e em "Mostrar QR"), a impressão
  digital aparece também como 20 palavras portuguesas, mais fáceis de ler em voz alta.

## Backup completo

Em ☰ > Definições, "Guardar backup…" cria um só ficheiro (`.rczbak`) com as chaves privadas, os
contactos e as verificações, os códigos secretos e as notas; "Restaurar…" junta-o ao cofre de
outro telemóvel, sem apagar nem substituir o que lá estiver. Os PINs da app não vão.

O ficheiro é cifrado com AES-256-GCM, com a chave derivada da palavra-passe do backup por Argon2id
(64 MiB, 3 passagens; desde a 1.13). Os backups feitos antes, com scrypt, continuam a abrir.
As chaves privadas lá dentro continuam protegidas pela sua própria palavra-passe.

**Testar um backup (1.7)**: "Testar um backup…" abre o ficheiro com a palavra-passe e diz o que tem
(as chaves pelo nome, quantos contactos, códigos secretos e notas), sem importar nada. Um backup que
não abre, ou uma palavra-passe esquecida, descobre-se assim antes de fazer falta. A cópia de uma só
chave (o `.asc` do "Backup…") testa-se com a palavra-passe da chave. Ao guardar um backup completo,
a app faz este ensaio sozinha: relê o ficheiro, abre-o e mostra o que tem; se não abrir, apaga-o e
pede para repetir.

**Importar qualquer backup pela mesma porta** (1.4.1): em ☰ > As minhas chaves > Importar (ou em
Restaurar) a app reconhece sozinha o que escolheste e leva-o ao sítio certo: a chave de um
"Backup…" (`.asc`), o backup completo (`.rczbak`), um backup protegido com palavra-passe ou código
(como o do OpenKeychain, `.sec.pgp`, ou um ficheiro de `gpg --symmetric`; o código pode ser escrito
com ou sem hífenes) ou uma chave exportada de outro programa (GnuPG, Kleopatra, Proton…). As chaves
públicas de contactos que venham num backup do OpenKeychain são importadas a seguir.

## Da 1.4.6 para a 1.5: chave de assinatura nova

A chave que assinou as versões até à 1.4.6 perdeu-se: ficou num computador temporário de uma sessão
de trabalho, que foi apagado. A 1.5 está assinada com uma chave nova, e por isso o Android não a deixa
instalar por cima da 1.4.6. A passagem faz-se uma vez, assim:

1. Na 1.4.6: ☰ > Definições > **Guardar backup…** (chaves privadas, contactos e verificações, códigos
   secretos e notas). Guarda uma cópia fora do telemóvel.
2. Desinstala a 1.4.6 e instala a 1.5.
3. Na 1.5: ☰ > Definições > **Restaurar…** com esse ficheiro, e volta a definir os PINs (não vão no
   backup).

Daí em diante, as atualizações instalam-se por cima como antes.

| Versões | Certificado (SHA-256) |
|---|---|
| até à 1.4.6 | `2c4c4454ea600bde0046fdd6299f86ef8e528fcd5f78bfae54538c075187c394` (chave perdida) |
| 1.5 em diante | `2330f3130de47f4945bd24d6c447ef62f3de72d024d54036158a2b2bf7a724c3` |

## Da 1.5 para a 1.6

A 1.6 instala-se por cima da 1.5 (é a mesma chave de assinatura) e não perde nada.

- **Os disfarces mudaram de formato.** Ficam mais curtos (ver Modo disfarçado), mas quem recebe
  precisa da 1.6: a 1.5 e as anteriores não os abrem. A 1.6 abre os disfarces de todas as versões.
  Enquanto o outro não atualizar, usa o PGP normal, que não mudou.
- **Formato novo, a conversa**, com um "Responder" que segue o fio.
- **"Responder" nas mensagens sem assinatura** (modo compacto) fechadas com código secreto: vai para
  o contacto cujo código abriu a mensagem.
- **Abrir uma mensagem é mais rápido** (0,4 s em vez de 1,1 s num portátil), e uma mensagem com
  centenas de cópias falsas da chave de sessão já não prende a app ([AUDITORIA.md](AUDITORIA.md),
  achado 7).
- As correções da auditoria de dezembro e a BouncyCastle 1.87.

## Da 1.6 para a 1.7

A 1.7 instala-se por cima da 1.6 (é a mesma chave de assinatura) e não perde nada. Nenhum formato de
mensagem mudou: a 1.6 e a 1.7 abrem as mensagens uma da outra.

- **Escrever tem só três formatos**: PGP normal, código e poema. Os textos corridos (crónica,
  conversa, diário de viagem, relato de futebol, letras de rap) saíram do menu, mas continuam a
  abrir. Eram duas a três vezes mais compridos do que o poema e repetiam frases que se notavam
  ("Logo a seguir", "para toda a família"). Quem os tinha escolhido, em geral ou para um contacto,
  passa a poema. O porquê está no [IDEIAS.md](IDEIAS.md), em "Disfarce: um formato só".
- **"Responder" usa o formato do contacto.** Já não obriga a responder em conversa.
- **O código secreto vem ligado** quando há código com o único destinatário e o formato é
  disfarçado. Sem ele, quem tem a app tira o disfarce e vê que por baixo está PGP. Se o desligares
  para um contacto, fica desligado para esse contacto.
- **A app sorteia a frase do código secreto**: 7 palavras de uma lista de 1024 (70 bits), passadas
  ao outro telemóvel por QR ou ditas em voz alta. Uma frase escrita à mão continua a servir, com um
  aviso quando parece fácil de adivinhar.
- **Testar um backup sem o restaurar**, e o mesmo ensaio, feito sozinho, ao guardar um backup
  completo (ver Backup completo).

## Da 1.7 para a 1.8

A 1.8 instala-se por cima da 1.7 (é a mesma chave de assinatura) e não perde nada. O PGP normal e o
código não mudaram. O poema mudou: quem recebe precisa da 1.8 para abrir um poema novo, e a 1.8
continua a abrir os poemas e os disfarces de todas as versões. Enquanto o outro não atualizar, usa o
código ou o PGP normal.

- **Poema novo**, com título, estrofes, rima, métrica, pontuação e as palavras pequenas do
  português (ver Modo disfarçado). Contra quem só conhece poesia portuguesa, passa muito melhor do
  que o da 1.7, mas não passa por tudo (ver Modelo de ameaça e
  [pesquisa/detetor/RELATORIO.md](pesquisa/detetor/RELATORIO.md)). É mais comprido: 115 versos em
  vez de 95 numa mensagem curta.
- **O tamanho da mensagem fica escondido**: o poema cresce aos degraus, no máximo 12,5% acima do
  necessário.
- **Responder em desgarrada**: a resposta a um poema aceita o desafio. Fica no mesmo tema e começa a
  rimar com o último verso que chegou.
- **Conversa privada** (opcional, por contacto, só com código secreto): mensagens sem PGP, cada uma
  com uma chave nova. Quem copiar o telemóvel mais tarde não abre as mensagens antigas, e cada
  mensagem abre uma só vez (ver Conversa privada).
- **As correções de uma revisão às cegas** ([AUDITORIA.md](AUDITORIA.md), achados 8 a 15). Entre
  elas:
  - o aviso de texto acrescentado a um texto assinado;
  - a recusa da mesma frase secreta com dois contactos.
- **A ajuda foi reescrita** em todos os ecrãs, e "Como funciona" explica a app toda.

## Da 1.8 para a 1.9

A 1.9 instala-se por cima da 1.8 (é a mesma chave de assinatura) e não perde nada. O PGP normal, o
código e o poema não mudaram. Mudou a conversa privada: com chaves Curve25519, as conversas novas
são da versão 2, que quem ainda tem a 1.8 não abre. **Atualizem os dois telemóveis.** A 1.9 continua
a abrir e a escrever a versão 1, para quem ainda está na 1.8 e para as chaves RSA.

- **A conversa privada fica ligada às chaves PGP** (versão 2, o padrão Noise KKpsk0, sem
  assinaturas): quem só souber o código já não lê o começo de uma conversa nem a escreve em nome do
  contacto. Pede a palavra-passe da chave só no começo (a quem recebe, no começo e na primeira
  resposta). Depois de um contacto escrever na versão 2, a app recusa começos da versão antiga
  vindos dele.
- **As chaves de mensagens saltadas apagam-se ao fim de 7 dias** (recomendação da especificação do
  Double Ratchet). Uma mensagem atrasada mais do que isso já não abre.
- **Os defeitos que os testes da 1.9 apanharam antes de sair** estão em [AUDITORIA.md](AUDITORIA.md)
  (secção 1.9), com as provas do defeito na 1.8 em
  [pesquisa/conversa_v2/](pesquisa/conversa_v2/LEIA-ME.md).

## Da 1.9 para a 1.10

A 1.10 instala-se por cima da 1.9 (é a mesma chave de assinatura) e não perde nada. O PGP normal, o
código, o poema e a conversa privada não mudaram: quem ainda tem a 1.9 abre tudo o que a 1.10 escreve.
São os pontos 13, 14 e 15 de [IDEIAS.md](IDEIAS.md), feitos sem Internet na app.

- **A app continua sem permissão de Internet.** O que precisa da rede abre o navegador, e só depois de
  confirmares, num aviso que diz o que o site fica a saber. São três endereços, montados pela app:
  a pesquisa de um email e a chave de uma impressão digital no keys.openpgp.org, e a página do
  CERT.PT no diretório Trusted Introducer.
- **O email já está noutra chave?** Ao criar uma chave, a app avisa se o email já está numa chave tua
  ou num contacto e pede confirmação. Lê o email como se vê no ecrã: sem contar maiúsculas, com ou
  sem < >, entre aspas, com carateres invisíveis ou com letras de largura total. "Procurar este email no
  keys.openpgp.org…" abre a pesquisa no navegador: o diretório só mostra chaves cujo dono confirmou o
  email. Ao importar uma chave com o email de outro contacto ou de uma chave tua, a app também avisa,
  antes de pedir a verificação.
- **CERT.PT de origem.** A chave pública do CERT.PT (a equipa nacional de resposta a incidentes, no
  CNCS) vem com a app, e a impressão digital está fixa no código:
  `B83E AA3C F80B 25C8 7C65 184E 3AC9 DECE A0F7 ACFB`. Entra nos contactos com a tua primeira chave,
  por verificar. Se a apagares, não volta (só uma vez depois de restaurares um backup noutro
  telemóvel: essa escolha não vai no backup). O cartão tem "Ver no Trusted Introducer…", para a
  confrontares com a que o diretório publica antes de carregares em "Coincide". Ao escreveres-lhe
  em PGP normal, "Enviar por email…" já leva o endereço `cert@cert.pt`; um poema ou um código para o
  CERT.PT é recusado, porque o CERT.PT não tem esta app. Uma chave que diga ser do CERT.PT sem ser
  esta dá um aviso ao importar e fica a vermelho no cartão e ao verificar. Ela pode ser falsa, ou o
  CERT.PT pode ter mudado de chave: confirma-a antes de a usares.
- **A chave ainda é válida?** Em cada contacto. Diz o que a app sabe e deixa procurar a chave no
  keys.openpgp.org pelo navegador. Depois importa-se o ficheiro descarregado. A atualização só aceita
  a MESMA chave (a mesma impressão digital): pode prolongá-la ou revogá-la, nunca trocá-la por outra.
- **Defeito corrigido.** A validade mostrada só contava a chave principal: uma chave cuja subchave
  de encriptação acabou, ou foi revogada sozinha, aparecia como "Válida até…" (e, em Escrever, como
  "expirada"). Agora o cartão diz "Já não serve para encriptar". O teste que o prova falhou com o ecrã da 1.9
  ([pesquisa/chaves_de_fora/defeito-antes.txt](pesquisa/chaves_de_fora/defeito-antes.txt)); ver
  [AUDITORIA.md](AUDITORIA.md), secção 1.10.
- **Outro defeito, mais antigo, corrigido.** Um texto com milhares de marcas combinantes alternadas
  (acentos soltos, uns sobre os outros) prendia a leitura do poema e da prosa: com o máximo que a
  app aceita (1 MiB), ler a mensagem colada levaria mais de meia hora. Vinha da 1.2. Agora lê-se em
  menos de um segundo no computador onde correram os testes (no telemóvel não foi medido), e as
  palavras lidas não mudam.
  O teste falhou antes da correção
  ([pesquisa/chaves_de_fora/defeito-antes-3.txt](pesquisa/chaves_de_fora/defeito-antes-3.txt)).

## Da 1.10 para a 1.11

A 1.11 instala-se por cima da 1.10 (é a mesma chave de assinatura) e não perde nada. Nada do que a
app escreve mudou: quem ainda tem a 1.10 abre tudo o que a 1.11 escreve. É o ponto 16 de
[IDEIAS.md](IDEIAS.md).

- **A chave pública por NFC.** Num telemóvel, ☰ > As minhas chaves > "Partilhar por NFC"; no outro,
  ☰ > Contactos > "Ler por NFC do telemóvel do contacto". Encostam-se as costas dos dois. É um toque
  para cada sentido: um telemóvel a ler não consegue mostrar a sua. Uma chave RSA passa num toque,
  em vez de três QR.
- **Só com o ecrã aberto.** A chave só passa enquanto o ecrã de partilha estiver aberto: fechá-lo,
  voltar atrás, sair da app ou desligar o ecrã acabam com a partilha. O serviço de NFC da app vem
  desligado e só se liga nesse momento; só o sistema se pode ligar a ele, e só com o telemóvel
  desbloqueado e o ecrã ligado.
- **O NFC não prova de quem é a chave.** A chave lida entra pelo mesmo caminho do QR, com os mesmos
  avisos, e fica por verificar. Confirmem a impressão digital: aparece no ecrã de quem partilha.
- **Uma permissão nova, `NFC`.** É uma permissão normal: o Android não pergunta. A app continua sem
  Internet, e instala-se num telemóvel sem NFC (aí os botões não aparecem).
- **Não foi experimentado entre dois telemóveis verdadeiros.** Foi testado no computador: o protocolo
  e a ligação ao Android (com o Robolectric). Ver [AUDITORIA.md](AUDITORIA.md), secção 1.11.

## Da 1.11 para a 1.12

A 1.12 instala-se por cima da 1.11 (é a mesma chave de assinatura) e não perde nada. Os formatos que
já existiam não mudaram. O formato novo, a conversa, só abre na 1.12 ou mais recente.

- **Disfarce novo: conversa.** Em "Formato", "Disfarçado: conversa". A mensagem sai como uma troca
  de mensagens entre duas pessoas, em balões curtos, sobre a vida: horta, cozinha, séries e livros,
  animais, casa, passeios e tempo, saúde, futebol, política e trabalho. O tema de cada mensagem é
  sorteado, e o assunto vai mudando como numa conversa a sério. Ver [Modo disfarçado](#modo-disfarçado).
- **Responder a uma conversa continua o assunto.** Ao "Responder", a resposta sai em conversa e
  começa pelo tema da mensagem recebida. Se a recebida acabava numa pergunta, a resposta começa por
  lhe responder.
- **Os mesmos amigos, família e animal nos dois lados.** Com um código secreto (ou, sem ele, a partir
  das vossas duas chaves), as duas apps sorteiam as mesmas personagens. Assim as mensagens de um e
  do outro falam das mesmas pessoas.
- **Também na conversa privada.** Ali a mensagem fica bem mais curta.
- **Ecrã tapado fora da app.** Quando a app deixa de estar à frente (outra app por cima, partilhar,
  escolher um ficheiro), o ecrã fica tapado com o nome da app e os diálogos abertos ficam escondidos;
  voltam quando a app volta à frente. É contra o Pixnapping (CVE-2025-48561), que lê os píxeis de
  outra app mesmo com as capturas de ecrã bloqueadas.

## Da 1.12 para a 1.13

A 1.13 instala-se por cima da 1.12 (é a mesma chave de assinatura) e não perde nada. Os formatos que
já existiam não mudaram. Uma mensagem com isco precisa da 1.13 do lado de quem recebe: numa app mais
antiga, a conversa abre só o isco, o poema abre o primeiro dos dois e o código não abre.

- **Mensagem isco.** Num disfarce fechado com o código secreto (poema, conversa ou código), há um campo
  "Mensagem isco". O isco vai no mesmo texto, fechado com a chave da app. Quem tem o vosso código lê a
  verdadeira; quem abrir sem ele só lê o isco. O texto fica com cerca do dobro do tamanho. Quem tiver a
  app e olhar com atenção vê que há mais texto do que o isco precisa, mas não o consegue ler.
- **PIN de isco.** Em Definições, ao lado do PIN de pânico. Escrito no ecrã de bloqueio, abre a app
  sem códigos secretos, conversas privadas nem notas. Uma mensagem com isco mostra só o isco, e as que
  só têm código não abrem. O que se mudar nesse modo fica só em memória e não toca no que está
  guardado. As chaves e os contactos são os mesmos. Com a impressão digital ligada, a app pode ser
  aberta com o teu dedo sem passar pelo isco.
- **Quão detetável.** Depois de encriptar num disfarce, a app diz com os números medidos quem o
  apanha: um programa sem a app, um programa treinado com textos da app, e quem tem a app.
- **"Verificar" mais desconfiado.** Recusa uma mensagem assinada em que o texto que se vê não é o que
  a assinatura cobre (os casos do gpg.fail, apresentado no 39C3 em dezembro de 2025). Avisa quando o
  próprio texto fala de assinaturas ou de verificação. Os nomes dos ficheiros recebidos ficam sem
  pastas.
- **Backups com Argon2id.** Os backups novos derivam a chave com Argon2id (64 MiB, 3 passagens), em vez
  de scrypt. Os backups antigos continuam a abrir.
- **Ecrã tapado mais firme.** No Android 15 ou mais recente, o ecrã só destapa quando a app volta a ser
  a de cima (correção da Guardsquare de 28-10-2025 ao Pixnapping). Tocar no ecrã tapado também
  destapa.
- **Corrigido: um texto hostil prendia a app na leitura da conversa.** Desde a 1.12, colar ou partilhar
  um texto de 1 MiB só com acentos soltos alternados prendia a app cerca de 3 minutos: a leitura da
  conversa normalizava o texto sem o limite que o poema já tinha desde a 1.10. Agora esse texto lê-se
  em menos de meio segundo (`NormalizacaoTest`).

## Da 1.13 para a 1.14

A 1.14 instala-se por cima da 1.13 (é a mesma chave de assinatura) e não perde nada. Mudou o poema:
quem recebe precisa da 1.14 para abrir um poema novo. A 1.14 continua a abrir os poemas e os disfarces
de todas as versões. Enquanto o outro não atualizar, usa o código.

- **Poema novo (v6).** Cada palavra de dados escolhe-se pela que vem antes, com uma tabela de pares
  de palavras tirada da poesia portuguesa, como na poesia verdadeira. Os moldes dos versos têm menos
  palavras de dados e mais palavras pequenas ("que", "de", "em", "te").
  - O modelo de pares de palavras, que apanhava 42% dos trechos de 16 versos e 96% das mensagens
    inteiras do poema da 1.8, apanha agora 1% e 4%. Nenhum outro programa sem a app passa dos 3% com
    16 versos.
  - Um programa treinado com poemas da app ainda os apanha: uns 30% com 4 versos e 95% com 16.
  - Custa uns 18% mais versos ("Chego às 8.": 138 versos em vez de 116).
  - O estudo está em [pesquisa/poema_contexto/RELATORIO.md](pesquisa/poema_contexto/RELATORIO.md),
    na "Fase 2".
- **O poema lê-se verso a verso.** Se uma app de mensagens juntar dois versos na mesma linha, o poema
  novo não abre. O da 1.8 abria na mesma.
- **Na conversa privada,** com o formato poema, as mensagens também saem no poema novo.

## Da 1.14 para a 1.15

A 1.15 instala-se por cima da 1.14 (é a mesma chave de assinatura) e não perde nada. Os disfarces e as
mensagens são os mesmos. Só uma mensagem com prazo precisa da 1.15 dos dois lados.

- **Ver ficheiros sem os guardar.** Em Ler, "Desencriptar um ficheiro ou fotografia…" pergunta se o
  queres "Ver aqui (não guarda nada)" ou "Guardar fora da app…".
  - Mostra fotografias, texto e PDF, até 32 MB. O PDF precisa do Android 11 ou mais recente. As
    fotografias em HEIC podem não abrir aqui: não as experimentei.
  - O ficheiro fica só em memória, e apaga-se quando sais desse ecrã.
  - Quem abre as fotografias e os PDF é um processo isolado, sem acesso às chaves nem aos ficheiros da
    app, porque um ficheiro de fora pode trazer um ataque.
- **O que está aberto sai do ecrã.** Uma mensagem, uma nota ou um ficheiro saem ao fim de 5 minutos sem
  tocares no ecrã, mesmo com a app à frente. Em ☰ > Definições podes mudar para 30 segundos, para 1
  minuto, ou para só depois de 5 minutos fora da app, como na 1.14. O que estás a escrever não se apaga.
- **Mensagens com prazo, na conversa privada.** Em Escrever escolhes 1 hora, 6 horas, 1 dia ou 7 dias.
  Passado o prazo, a app de quem recebe já não mostra a mensagem. Conta pelo relógio do telemóvel dele, e
  não apaga o que ele já leu ou copiou.
- **Dois guias novos:** [INSTALAR_ADB.md](INSTALAR_ADB.md), para instalar por cabo, e
  [DEBIAN.md](DEBIAN.md), com o plano de uma app igual em Linux e as medidas para comparar os dois.

## Ajuda dentro da app

- **Bem-vindo**: na primeira abertura sem chaves, uma explicação curta de como funciona.
- **Primeiros passos**: em As minhas chaves, uma lista (criar chave, backup, trocar chaves,
  verificar) que se vai riscando sozinha e desaparece quando está tudo feito.
- **? Ajuda**: em cada ecrã, explica o que esse ecrã faz.
- **Lembrete de backup**: cada chave sem backup registado mostra um aviso, e definir o PIN de
  pânico sem backup pede confirmação. Conta como backup: guardar em ficheiro, imprimir em papel,
  ou a chave ter sido importada. O registo fica só nas preferências da app.

## Bloqueio da app

Em ☰ > Definições:

- **Impressão digital / bloqueio do telemóvel**: pedido ao abrir e depois de 1 minuto fora da app.
- **PIN da app**: um PIN próprio (guardado só como scrypt com sal). A partir da 5.ª tentativa
  errada, há uma espera que vai duplicando (30 s, 1 min… até 1 h). A espera conta pelo tempo
  desde que o telemóvel ligou, não pela hora: mudar a hora nas definições não a salta (até à 1.4.4
  saltava), e reiniciar o telemóvel faz a espera começar de novo.
- **PIN de pânico**: escrito no ecrã de bloqueio, apaga tudo (ficheiros do cofre e a chave do
  Keystore) e abre a app vazia. Não há volta.

O bloqueio é uma porta, não uma cifra: trava quem pega no telemóvel desbloqueado. A chave do
Keystore não fica presa à impressão digital, de propósito: o Android destrói chaves dessas quando
se tira o bloqueio de ecrã, e o cofre perdia-se. As chaves privadas continuam protegidas pela
palavra-passe OpenPGP.

Não conseguir ler o PIN nunca deixa entrar (1.4.6): se a app não consegue confirmar se há PIN
(o telemóvel bloqueou durante a abertura, ou o Keystore não respondeu), não abre o cofre e volta a
perguntar ao tentar de novo. Até à 1.4.5, um erro a ler o PIN contava como "não há PIN".

## Palavra-passe com impressão digital (opcional)

Em As minhas chaves, cada chave tem "Mais opções… > Usar a impressão digital" (Android 11 ou mais
recente, com bloqueio de ecrã). Escreve-se a palavra-passe uma última vez; depois, para assinar,
desencriptar, abrir notas e prolongar a validade basta a impressão digital ou o PIN/padrão do
telemóvel. Também aparece como opção ("Da próxima vez, usar a impressão digital") na janela que
pede a palavra-passe.

A palavra-passe fica cifrada (AES-256-GCM) com uma chave do Keystore que exige a confirmação do
dono em cada utilização (impressão digital de classe forte ou o bloqueio do telemóvel), e só com o
telemóvel desbloqueado. Se se juntar uma impressão digital nova ou se tirar o bloqueio de ecrã, o
Android invalida essa chave: a palavra-passe guardada deixa de servir e escreve-se de novo. Perder
isto não faz perder nada (as chaves continuam no cofre). Fica guardada dentro do cofre (cifrada
também com a chave dele), por isso nenhum nome de ficheiro tem o fingerprint da chave. O PIN de
pânico apaga-a também. Não usa o
PIN da app, de propósito: um PIN de 4 algarismos protegeria a palavra-passe muito menos do que o
chip de segurança do telemóvel.

## Modo disfarçado

Uma mensagem PGP normal vê-se logo que é PGP (`-----BEGIN PGP MESSAGE-----`). Em "Formato" podes
escolher a aparência. Por baixo são todos iguais (a mesma mensagem OpenPGP, com a mesma camada de
disfarce); só muda a forma de a escrever, e quem recebe não escolhe nada: a app reconhece o formato.

Desde a 1.7 escrevem-se três, e desde a 1.12 quatro:

- **PGP normal**: abre em qualquer programa OpenPGP.
- **Disfarçado: código**: uma linha de letras e números ao acaso, sem cabeçalhos. O mais curto.
- **Disfarçado: poema** (novo na 1.8, refeito na 1.14): um poema com título, estrofes, rima, métrica,
  pontuação e as palavras pequenas do português. Por exemplo, o início de um dos poemas de teste, tal
  como saiu:

  > De noite
  >
  > Tu que me entendeste a barca cristalina.
  > Não sou de mesa nem de meditação.
  > Que pomba tão remota no chão absoluto!
  > Os vidros que se lembram na aflição…

  Os dados vão só nas palavras de conteúdo (substantivos, adjetivos, verbos e as palavras de rima).
  Desde a 1.14, o código de Huffman de cada uma depende da palavra que vem antes no verso, com uma
  tabela de pares tirada da poesia portuguesa e só com números inteiros, para dar o mesmo em qualquer
  telemóvel. O resto é sorteado e não leva dados: o tema, o título, os moldes dos versos, as palavras
  de ligação, a pontuação e as maiúsculas. Para cada verso, a app experimenta vários moldes e fica com
  o que rima e tem a métrica do poema. O poema cresce aos degraus, para não mostrar o tamanho certo da
  mensagem. Ao "Responder", a resposta aceita o desafio: fica no mesmo tema e começa a rimar com o
  último verso que chegou. O poema lê-se verso a verso: não se podem juntar versos na mesma linha.

Os outros já não se escrevem, mas continuam a abrir, tal como o antigo formato "palavras":

- **Disfarçado: poema da 1.8**: o mesmo poema, mas cada palavra tinha um código fixo, feito com a
  frequência da palavra no português. Um modelo de pares de palavras apanhava 42% dos trechos de 16
  versos.
- **Disfarçado: poema da 1.7**: versos em quadras ("Sobre o muro querido morre um luar"). Cada
  palavra de três listas (substantivos, adjetivos, verbos) leva um byte. É mais curto do que o novo,
  mas uma análise estatística apanha-o com 16 versos.

- **Disfarçado: crónica do dia-a-dia**: as novidades da semana ("No sábado à noite, a avó Graça fez
  cozido à portuguesa para toda a família."), com provérbios e expressões.
- **Disfarçado: conversa** (1.6): uma mensagem comprida a um amigo, com novidades, perguntas,
  convites e pedidos ("O Rui pediu para ir buscar o miúdo no domingo.", "Bora tomar um café daqui a
  bocado?", "Sabes que a Carolina vai casar?"). Acaba sempre numa pergunta, num convite, num pedido
  ou numa notícia, sorteados por igual. Na 1.6, quando quem recebia carregava em "Responder", a
  resposta saía também em conversa e a primeira frase respondia à última que chegou. A "O Rui pediu
  para ir buscar o miúdo no domingo.", por exemplo, podia responder "Posso, mas só ao final do dia.".
- **Disfarçado: diário de viagem**: uma volta por Portugal, com terras, tascas e monumentos.
- **Disfarçado: relato de futebol**: lances, faltas e substituições ("Pouco depois, Rui Matos
  arranca pela esquerda e remata de longe!").
- **Disfarçado: letra de rap**: barras rimadas aos pares, com deuses antigos, futebol e géneros
  musicais ("Do amapiano à kizomba, celebro o manjar").
- **Disfarçado: letra de rap 2** (1.4.4): como a letra de rap, com heróis, musas e criaturas ao
  lado dos deuses ("Sou Anansi no dancehall, sigo a segurança"). O mesmo nome nunca aparece duas
  vezes na mesma barra, há 14 barras diferentes em vez de 10, e 12 aberturas e 12 fechos que às
  vezes nem aparecem: o princípio e o fim deixam de ser uma marca fácil de procurar.

Os textos corridos são moldes de frase com espaços, e cada espaço tem a sua lista de opções, à
medida daquele sítio da frase; cada opção guarda alguns bits (ver `Prose.kt` e `Books.kt`).
As listas evitam palavras de duplo sentido e números. Em todos os formatos de texto, maiúsculas,
acentos, pontuação e quebras de linha não contam ao ler, por isso sobrevivem ao que as apps de
mensagens fazem.

Tamanho, para uma mensagem curta ("Chego às 8."): média de 20 disfarces (100 nos poemas da 1.8 e da 1.14), medida
no `TamanhoTest` (`gradle test -Ptamanho=1`). Depois de encriptar, a app mostra o tamanho. O estudo completo, com
onde vão os bytes e o que a 1.6 cortou, está em [pesquisa/TAMANHO.md](pesquisa/TAMANHO.md).

| Formato | Chave ECC, normal | ECC, compacto | Chave RSA, normal | RSA, compacto |
|---|---|---|---|---|
| Poema (1.14) | 138 versos | 68 versos | 670 versos | 246 versos |
| *Já não se escrevem:* | | | | |
| Poema da 1.8 | 116 versos | 57 versos | 567 versos | 209 versos |
| Poema da 1.7 | 96 versos | 42 versos | 448 versos | 159 versos |
| Crónica | 128 frases | 58 frases | 590 frases | 210 frases |
| Conversa | 229 frases | 102 frases | 1074 frases | 380 frases |
| Diário de viagem | 179 frases | 79 frases | 841 frases | 299 frases |
| Relato de futebol | 122 frases | 54 frases | 563 frases | 200 frases |
| Letra de rap | 110 barras | 48 barras | 507 barras | 181 barras |
| Letra de rap 2 | 122 barras | 53 barras | 573 barras | 203 barras |

Os números são do `TamanhoTest` da 1.14 (25-12-2026). Nos formatos antigos mudam uma ou duas unidades
em relação às versões anteriores, porque cada corrida sorteia outros disfarces.

- **Poemas da 1.8 e da 1.14:** o número de versos varia de mensagem para mensagem (uns 8% na 1.8),
  porque cada palavra leva um número de bits diferente.
- **Conversa privada (1.8):** não leva PGP, por isso o tipo de chave não conta. "Chego às 8." dá
  38 versos no poema da 1.14 (33 no da 1.8).
- **Conversa (formato antigo):** as frases são curtas; em caracteres, fica a meio da tabela.
- **Código secreto:** acrescenta 1 a 5 unidades nos formatos antigos. Nos poemas da 1.8 e da 1.14, só
  conta quando os 8 bytes a mais passam para o degrau seguinte (com chave ECC, no modo normal, 151
  versos em vez de 138 no poema da 1.14, e 126 em vez de 116 no da 1.8).

Com chaves RSA, as mensagens PGP são cerca de 4 vezes maiores. Para o poema, o modo compacto ajuda
muito.

**Modo compacto** (em Escrever): a mensagem vai sem assinatura e sem cópia para ti, e fica com menos
de metade do tamanho (disfarçada, 159 em vez de 366 bytes numa mensagem curta). Em troca, o destinatário não
confirma que é tua e tu não a consegues reler.

A chave pública também pode ser partilhada disfarçada. A app reconhece sozinha um texto disfarçado
ao colar, importar ou receber por partilha.

### Desfazedor de disfarce (no computador)

Um pequeno programa Java que tira o disfarce e mostra o PGP normal que está por baixo, sem a app e
sem Internet. Usa o mesmo código da app, por isso lê exatamente os mesmos formatos. Não desencripta
nada nem pede chaves privadas: só tira a camada de fora.

```bash
./gradlew :core:desfazerJar                         # core/build/libs/reczi-desfazer.jar
java -jar reczi-desfazer.jar mensagem.txt           # escreve o PGP que está por baixo
java -jar reczi-desfazer.jar mensagem.txt | gpg -d  # e o GnuPG desencripta
java -jar reczi-desfazer.jar --codigo --chaves <impressão digital> <impressão digital> mensagem.txt
                                                    # com código secreto (pede a frase; as duas
                                                    # impressões digitais desde a 1.4.6)
```

Serve para confirmar, de fora, que o disfarce só esconde PGP normal, e para ler no computador uma
mensagem disfarçada. Também é reprodutível: o mesmo commit dá sempre o mesmo `.jar`.

Como as mensagens disfarçadas não dizem para que chave são (ver Destinatários escondidos, abaixo), o
GnuPG escreve "anonymous recipient" e experimenta as tuas chaves secretas. A cópia de quem envia vai
em primeiro lugar na mensagem para o GnuPG de quem recebe acertar à primeira, sem avisos.

### Código secreto por contacto (opcional)

Em Contactos, num contacto verificado, podes combinar um **código secreto**: uma frase que os dois
guardam, cada um na sua app (combinada em pessoa ou por chamada). A app mostra seis algarismos de
confirmação, que têm de ser iguais nos dois telemóveis. Depois, em Encriptar, com um formato
disfarçado e só esse destinatário, aparece a opção "Fechar com o código secreto". Desde a 1.7 vem
ligada; se a desligares para um contacto, fica desligada para esse contacto.

**Frase sorteada (1.7).** "Código secreto…" oferece três caminhos:

- **Sortear uma frase** (o recomendado): 7 palavras de uma lista de 1024, com `SecureRandom`, ou seja
  70 bits. A app mostra-as para as dizeres ao outro, ou em QR para o outro telemóvel as ler.
- **Ler o QR do telemóvel do outro**: com a câmara, nunca de uma fotografia, para não ficar uma
  imagem da frase na galeria. O QR vai disfarçado como os das chaves, por isso um leitor de QR
  qualquer só vê um código ao acaso. Quem tiver a app e fotografar o QR fica com a frase, tal como
  quem a ouvir: mostra-se só a quem combina o código.
- **Escrever uma frase combinada**, como até aqui. Se parecer fácil de adivinhar, a app avisa e diz
  porquê: curta, com menos de 4 palavras, com um ano, com o nome de um clube, só algarismos, uma
  palavra-passe muito usada ou uma sequência. O aviso não prova que uma frase é forte: só apanha o que
  um ataque tenta primeiro.

As palavras da lista (`CodeWords.kt`) estão em minúsculas e sem acentos, e as 4 primeiras letras de
cada uma não se repetem noutra. Ficaram de fora as palavras com segundo sentido, os pares que só
mudam na última letra (bela/belo), que se confundem ao telefone, e as palavras que o corretor do
telemóvel muda ("bebe" para "bebé"). Com 70 bits sorteados, nem mil computadores dedicados chegavam
lá em mil anos. A frase sorteada entra pelo mesmo caminho de uma escrita à mão (scrypt com as duas
impressões digitais no sal), por isso nada mudou nos formatos.

Com o código, a camada de fora passa a ser uma segunda cifra a sério (ChaCha20, com chave derivada
da frase por scrypt): sem a frase, nem com a app se consegue ver que por baixo está PGP. Desde a
versão 1.4 é ChaCha20 e não AES, porque o OpenPGP por baixo já usa AES: assim são dois algoritmos
diferentes com chaves independentes (uma "cascata"), e se um dia um deles falhar o outro continua a
proteger. As mensagens com código feitas antes da 1.4 (AES) continuam a abrir.

**Quinas (1.5).** A primeira camada é a cifra própria da app, a Quinas: é a primeira a tocar na
mensagem PGP, e o ChaCha20 e a etiqueta ficam por fora dela. Junta o melhor de cinco cifras
inventadas e atacadas para isto (ver `pesquisa/cifras/`). É uma camada a mais, nunca a única: se
tiver uma falha, o ChaCha20 continua lá; se for o ChaCha20 a cair, quem o tirar encontra a Quinas e
não o PGP. Custa 8 bytes por mensagem (a etiqueta dela). As mensagens da 1.4 à 1.4.6 continuam a
abrir; essas versões não abrem as mensagens novas com código. Pormenores em
[CIFRA_QUINAS.md](CIFRA_QUINAS.md). Em dezembro de 2026 foi atacada com as ferramentas de hoje: caem 3
das 21 voltas, e a 4.ª aguentou
([pesquisa/cifras/FERRAMENTAS_2026.md](pesquisa/cifras/FERRAMENTAS_2026.md)). Fica guardada só a
chave derivada, dentro do cofre. Se mudarem a frase, as mensagens antigas com código deixam de
abrir.

**"Responder" sem assinatura (1.6).** Uma mensagem no modo compacto não leva assinatura, e por isso
o "Responder" não sabia a quem responder. Se vier fechada com um código secreto, a resposta vai para
o contacto cujo código a abriu. Isto mostra que a mensagem veio de alguém que sabe a frase. Por isso,
desde a 1.8, a app não deixa combinar a mesma frase com dois contactos: um deles podia fazer-se passar
pelo outro. Só a assinatura prova quem a escreveu.

**Sal das duas chaves (1.4.6).** Até à 1.4.5, o scrypt usava um sal fixo, igual para toda a gente:
quem preparasse uma tabela de frases comuns podia usá-la contra as mensagens de todos ao mesmo
tempo. Agora o sal leva as impressões digitais das duas chaves (a tua e a do contacto, por ordem),
que são públicas e que os dois já confirmaram: cada par de pessoas tem o seu próprio espaço de
procura, e quem apanha uma mensagem nem sabe a que par pertence (os disfarces não levam os ids das
chaves). Contra quem ataca o vosso par em concreto, o que protege continua a ser uma frase longa e
pessoal.

- Não há interruptor "o outro já atualizou": ao combinarem o código, os algarismos só coincidem se as
  duas apps forem da 1.4.6 ou mais recentes. Se no telemóvel do outro aparecerem os algarismos que a
  app indica como "de uma app antiga", atualizem os dois antes de usar o código.
- Os códigos combinados antes da 1.4.6 continuam a funcionar como antes, com o aviso de que são da
  versão antiga. Para os reforçar, combinem-nos de novo, os dois (pode ser a mesma frase): as
  mensagens antigas continuam a abrir.
- Com várias chaves tuas, a app mostra os algarismos de cada uma (coincidem os da chave que o
  contacto tem). Uma chave criada depois de combinarem o código não o tem: para a usares com esse
  contacto, combinem-no de novo.
- No desfazedor: `java -jar reczi-desfazer.jar --codigo --chaves <a tua impressão digital> <a do contacto> mensagem.txt`.

Limites do disfarce sem código secreto, para não haver ilusões:

- Só quem usa o Reczi cypher (ou o desfazedor acima) consegue tirar o disfarce; o GnuPG sozinho não.
- É camuflagem, não é segurança a mais: a chave do disfarce é fixa e está dentro da app, por isso
  quem tiver a app consegue ver que por baixo está PGP. O segredo da mensagem continua a depender
  só do OpenPGP.
- Esconde que é PGP, não esconde que é texto cifrado.

**Destinatários escondidos (1.4.6).** As mensagens disfarçadas não levam os ids das chaves para que
foram encriptadas (ficam a zeros, como com o `--throw-keyids` do GnuPG). Quem tirar o disfarce, com
a app ou com o desfazedor, vê que é PGP mas não para quem é nem quem o enviou: a assinatura vai lá
dentro, cifrada. Quem recebe experimenta as chaves que tem. O "PGP normal" continua com os ids,
porque pode ir para outros programas OpenPGP. Se tiveres várias chaves e a palavra-passe (ou a
impressão digital) abrir a errada, a app diz-te e pede a da outra. As versões anteriores da app já
abriam mensagens assim.

### Conversa privada (1.8, opcional; versão 2 na 1.9)

Com um só destinatário que tenha código secreto, Escrever mostra também "Conversa privada com …
(chave nova em cada mensagem)". Vem desligada, e a escolha fica guardada para esse
contacto. Ligada, a mensagem não leva PGP. Vai num protocolo à parte, o Double Ratchet (o desenho do
Signal), começado a partir do código secreto dos dois. Sai em poema com o formato poema e em código
com os outros.

- **Uma chave nova em cada mensagem**, apagada depois de usada. Quem copiar o telemóvel mais tarde não
  abre as mensagens antigas. E quem roubar o estado de um telemóvel deixa de ler depois de uma ida e
  volta.
- **Cada mensagem abre uma só vez.** Para a guardares, copia-a para uma nota. Mensagens perdidas ou
  fora de ordem abrem na mesma (até 50 saltadas de cada vez).
- **Desde a 1.9, o começo fica ligado às chaves PGP dos dois** (versão 2): pede a palavra-passe da
  tua chave ao começar uma conversa, e a quem recebe, para abrir o começo e a primeira resposta.
  Depois, chega o código. Não leva assinatura, por isso nada prova a um terceiro quem escreveu.
  Com uma chave RSA, ou com um contacto ainda na 1.8, a conversa é da versão 1 (só o código, sem
  palavra-passe).
- **As chaves de mensagens saltadas apagam-se ao fim de 7 dias** (1.9).
- **Podes pôr um prazo à mensagem** (1.15): 1 hora, 6 horas, 1 dia ou 7 dias. Depois dele, a app de quem
  recebe já não a mostra; se ainda não a tinha aberto, diz que o prazo passou e apaga a chave dela. A
  1.14 e as anteriores não abrem uma mensagem com prazo.
- **Se um de vocês prolongar a validade da chave, tem de a mandar outra vez.** Com a cópia guardada
  expirada, um começo da versão 2 não abre, e a app diz porquê.
- **"Responder" segue na conversa.**
- **Mudar o código ou apagar o contacto acaba a conversa.** O estado da conversa não vai no backup;
  depois de restaurar um, a conversa recomeça.

O que não faz: na versão 1, quem souber o código e apanhar as mensagens lê-as até à primeira
resposta, e pode fazer-se passar por um de vocês. Na versão 2 isso exige também a chave PGP de um de
vocês, com a palavra-passe: quem tiver o código e a tua chave faz-se passar pelo contacto junto de
ti, e quem juntar mais tarde o código à chave de quem recebeu lê o começo (não a resposta). E antes
de o contacto te escrever a primeira vez na versão 2, quem souber o código ainda consegue começar uma
conversa da versão 1 em nome dele (é o que a 1.8 dele mandaria): a app mostra-a como "só com o
código". Depois da primeira mensagem da versão 2 dele, isso passa a ser recusado. Sorteia o código e
passa-o em pessoa. Os pormenores estão em `ConversaPrivada.kt` e no
[THREAT_MODEL.md](THREAT_MODEL.md).

## Segurança

- **Sem Internet**: a app não tem acesso à rede. Os ficheiros só entram e saem quando os
  escolhes. Desde a 1.10, três botões pedem ao navegador que abra um endereço (keys.openpgp.org e a
  página do CERT.PT no Trusted Introducer), sempre depois de um aviso que diz o que o site fica a
  saber; a app não recebe nada dessa ligação. Permissões: `HIDE_OVERLAY_WINDOWS`, para esconder janelas de outras apps por cima
  desta (Android 12+); `CAMERA`, pedida só
  quando carregas em "Ler QR" (as imagens não são guardadas, e podes recusar e usar uma fotografia);
  `USE_BIOMETRIC`, para a impressão digital (sem pedido); e, desde a 1.11, `NFC`, para passar a chave
  pública (sem pedido). Até à 1.10 esta lista não tinha a `USE_BIOMETRIC`, que já lá estava.
- **Chaves privadas protegidas em duas camadas**:
  1. A palavra-passe OpenPGP (mínimo 12 caracteres): AES-256, SHA-512 iterado com sal,
     65 011 712 iterações. É o máximo do formato que o GnuPG 2.4 também aceita.
  2. Cada ficheiro do cofre é cifrado com AES-256-GCM, com uma chave do Android Keystore
     (StrongBox quando existe) que não sai do chip de segurança do telemóvel.
- **Cofre só com o telemóvel desbloqueado (1.4.6, Android 15 ou mais recente).** A chave do cofre
  só funciona com o telemóvel desbloqueado: quando bloqueia, o Android tira-a da memória, e nem
  quem consiga correr código como a app (uma ferramenta forense num telemóvel apreendido ligado,
  por exemplo) abre o cofre. Os cofres que já existiam mudam de chave sozinhos na primeira abertura
  com o Android 15: cada ficheiro é cifrado de novo, um a um, e se a app parar a meio continua na
  vez seguinte, sem perder nada. Em ☰ > Definições aparece se está ligado.
  - Não se usa antes do Android 15: do 12 ao 14, tirar o bloqueio de ecrã apagava estas chaves (e
    com elas o cofre), e sem bloqueio de ecrã nem funcionavam. O Android 15 corrigiu isso.
  - Se tiveres um desbloqueio "fraco" ligado (reconhecimento facial que não seja de classe 3, ou
    Smart Lock / desbloqueio prolongado), o Android guarda a chave em memória enquanto esse
    desbloqueio valer, e esta proteção perde-se nesse tempo.
  - Com o telemóvel bloqueado a meio de uma operação, a app diz "O telemóvel bloqueou" e não toma
    isso por ficheiros estragados: nada vai para o lado, nada se apaga.
- Os dados ficam em `noBackupFilesDir` e estão excluídos de cópias de segurança e de transferências
  para outro telemóvel. **Se desinstalares a app, as chaves desaparecem: faz backup.**
- **Nada de pessoal fora do cofre (1.4.3)**. Os nomes dos ficheiros do cofre são aleatórios
  (`v2-<aleatório>`); o nome de cada entrada (que tem o fingerprint do contacto ou da chave) está
  lá dentro, cifrado, e um índice cifrado liga uns aos outros. Quem copiar os ficheiros não fica a
  saber de quem são as chaves, com quem há código secreto, nem se há PIN de pânico: só quantos
  ficheiros há. O formato usado com cada contacto, as chaves com backup e o formato escolhido
  também ficam no cofre (até à 1.4.2 estavam em claro nas preferências do Android). Nas
  preferências do Android só ficam opções sem nada de pessoal (modo compacto, bloqueio por
  impressão digital, contador de PIN errado). Os cofres antigos passam para o formato novo na
  primeira abertura.
- **Capturas de ecrã bloqueadas** (`FLAG_SECURE`), na janela principal e em cada diálogo.
- **Toques por cima (tapjacking)**: os botões importantes ignoram toques enquanto outra app desenha
  por cima da janela, e um aviso explica porquê. Desde a 1.6, também o botão principal e as listas
  dos diálogos de escolha, em todas as versões (antes, nesses diálogos, só no Android 12+, onde as
  janelas por cima ficam escondidas).
- **Serviços de acessibilidade (Android 14+)**: o conteúdo da app fica escondido dos serviços de
  acessibilidade que não são ferramentas de acessibilidade. Esses serviços conseguem ler tudo o que
  está no ecrã (é o truque mais usado pelo spyware no Android) e o bloqueio de capturas não os
  trava. O TalkBack e as outras ferramentas de acessibilidade continuam a funcionar.
- **Teclado e área de transferência**: o teclado não aprende o que escreves, e o preenchimento
  automático está desligado. O texto desencriptado não é selecionável. Ao copiá-lo pelo botão, é
  marcado como sensível e apagado da área de transferência após ~45 s, por um alarme do sistema que
  funciona mesmo com a app fechada.
- **Contactos**: as chaves públicas são validadas antes de serem guardadas, e as subchaves que
  não pertencem à chave são retiradas. Na verificação de assinaturas, as tuas chaves e os contactos
  verificados têm prioridade, por isso uma chave importada não consegue fazer-se passar por eles.
- **Cofre robusto**: um ficheiro estragado não impede o acesso ao resto. Se o telemóvel perder a
  chave do Keystore, a app avisa e não apaga nada.
- **O que está aberto sai do ecrã**: ao fim de 5 minutos fora da app e, desde a 1.15, ao fim de 5 minutos
  sem tocares no ecrã (ou 30 segundos, ou 1 minuto, em Definições).
- **Ficheiros vistos na app** (1.15): ficam só em memória. As fotografias e os PDF são descodificados num
  processo isolado do Android (outro utilizador do sistema, sem permissões, sem os ficheiros da app e sem
  as chaves), que só devolve píxeis e morre a seguir.
- **Memória**: as palavras-passe e os PINs passam em arrays que se apagam logo a seguir. Em
  Kotlin/Java não há forma garantida de apagar tudo da RAM (o sistema copia objetos e as
  bibliotecas guardam as chaves em números que não se apagam); o Android isola a memória de cada app.
- **Aleatório só criptográfico**: chaves, nonces e sais vêm do `SecureRandom`, e também as
  escolhas que não protegem nada (a ordem dos moldes do disfarce, os parágrafos, o enchimento do
  fim). Um teste lê o código-fonte e recusa qualquer outro gerador.
- **Criptografia**: feita pelo [PGPainless](https://pgpainless.org) 1.7.8 / BouncyCastle 1.87
  (forçado por cima do 1.82 que a PGPainless traz, pelos CVEs de 2026).
  Não há criptografia própria no OpenPGP. Os códigos QR usam o ZXing 3.5.3.
- **Bibliotecas conferidas na compilação**: o Gradle descarregado tem de ter o SHA-256 oficial, e
  cada biblioteca (da app, do núcleo, dos testes e das ferramentas de compilação) tem o SHA-256 em
  `gradle/verification-metadata.xml`. Uma biblioteca adulterada faz a compilação parar.

## Modelo de ameaça

Para que serve a app e para que não serve. É isto que uma auditoria compara com o código. A app
ainda não teve uma auditoria independente. O documento completo, com o sítio (ficheiro ou teste)
onde se confirma cada garantia e cada limite, e o que está em aberto, é o
[THREAT_MODEL.md](THREAT_MODEL.md); aqui fica o resumo.

**Protege contra:**

- **Quem interceta as mensagens** (rede, operador, servidores da app de mensagens): só vê texto
  cifrado com OpenPGP. O segredo depende só do OpenPGP; sem código secreto, o disfarce não
  acrescenta segurança.
- **Filtros automáticos e quem lê de passagem**: os formatos disfarçados não têm "BEGIN PGP" nem
  base64 e leem-se como texto. Com o código secreto, sem a frase nem se percebe que há PGP por baixo.
- **Quem tira o disfarce** (com a app ou o desfazedor): vê PGP, mas não para quem é nem quem o
  enviou, porque os disfarces não levam os ids das chaves (1.4.6).
- **Quem copia o telemóvel mais tarde, na conversa privada** (1.8): cada mensagem usa uma chave nova,
  apagada depois de usada, por isso as mensagens antigas não abrem.
- **Quem pega no telemóvel desbloqueado**: PIN da app ou impressão digital, bloqueio ao fim de
  1 minuto fora, e o texto em claro sai do ecrã ao fim de 5 minutos fora.
- **Coação para abrir a app**: o PIN de pânico destrói as chaves do Keystore (o que sobrar no
  armazenamento fica ilegível para sempre) e a app abre vazia, como nova. O ecrã diz "A abrir…"
  como numa abertura normal, e o tempo de resposta é o mesmo.
- **Cópia dos ficheiros da app** (extração forense): o cofre só se abre com a chave do chip de
  segurança, que não sai do telemóvel; os nomes dos ficheiros não dizem nada; as chaves privadas
  têm ainda a palavra-passe OpenPGP. Nada vai para cópias de segurança. No Android 15 ou mais
  recente, com o telemóvel bloqueado, nem a correr como a app se abre o cofre (1.4.6).
- **Outras apps no mesmo telemóvel**: as proteções descritas em Segurança (capturas, janelas por
  cima, teclado, preenchimento automático, área de transferência, acessibilidade).
- **Fugas pela rede**: a app não tem permissão de Internet, por isso o Android não a deixa abrir
  ligações. Os três endereços da 1.10 abrem-se no navegador, e só depois de confirmares.
- **Alguém que tente usar o NFC da app** (1.11): sem o ecrã de partilha aberto, o serviço está
  desligado, não fica registado no Android, e o telemóvel responde a um leitor como se a app não
  estivesse instalada. Com o ecrã aberto, só passa a chave pública. Uma chave trocada a meio do caminho (um relé) não passa pela
  verificação, porque a impressão digital se confirma com a pessoa à frente.
- **Bibliotecas adulteradas na compilação**: conferidas por SHA-256.

**Não protege contra:**

- **Um telemóvel comprometido** (root, spyware com controlo total, ou um serviço de acessibilidade
  que se declare ferramenta de acessibilidade): vê o que tu vês e o que escreves.
- **Um PC autorizado na depuração USB**: não captura o ecrã nem abre a pasta da app, mas lê o texto que
  estiver aberto e carrega nos botões. Desliga a depuração depois de instalar
  ([INSTALAR_ADB.md](INSTALAR_ADB.md), passo 6).
- **Uma fotografia ao ecrã**, tirada com outro telemóvel, seja de uma mensagem ou de um ficheiro.
- **O teclado**: um teclado de terceiros pode registar o que escreves. O pedido para não aprender
  é só um pedido; usa um teclado de confiança.
- **Quem conhece a app**: as listas de palavras estão dentro da app, por isso quem as usar reconhece
  um texto disfarçado. Num teste, reconheceu 40 de 40 disfarces e nenhum de 12 textos escritos por
  pessoas. Com código secreto, não o abre, mas sabe que é do Reczi cypher. Mesmo sem a app, uma
  análise estatística apanha o poema da 1.7 a partir de uns 16 versos. No poema da 1.8, um modelo de
  pares de palavras, treinado com muita poesia, apanhava 42% dos trechos de 16 versos e 96% das
  mensagens inteiras, que têm mais de 100 versos
  ([pesquisa/detetor/RELATORIO.md](pesquisa/detetor/RELATORIO.md)). No poema da 1.14 apanha 1% e 4%,
  e nenhum outro programa sem a app passa dos 3% com 16 versos. Mas um programa treinado com poemas
  da app apanha uns 30% com 4 versos, 95% com 16 e todos os poemas inteiros
  ([pesquisa/poema_contexto/RELATORIO.md](pesquisa/poema_contexto/RELATORIO.md), "Fase 2"). É
  camuflagem para quem lê de passagem ou procura palavras, não esteganografia indetetável.
- **Metadados fora da app**: com quem trocas mensagens, quando e quanto, na app de mensagens que
  usas.
- **O tamanho da mensagem**: no código e no PGP normal, o comprimento deixa adivinhar o tamanho do
  que vai lá dentro, como em qualquer encriptação sem enchimento. Nos poemas (desde a 1.8) e na
  conversa privada só se vê o degrau (no máximo 12,5% a mais). Também se vê quantas cópias leva (uma por
  destinatário, mais a tua) e o tipo de chave (ECC ou RSA), mas não de quem são.
- **Quem sabe o código, na conversa privada**: na versão 1, lê as mensagens que apanhar até à
  primeira resposta, e pode fazer-se passar por um de vocês. Na versão 2 (1.9) precisa também da
  chave PGP de um de vocês. Não há assinatura.
- **Desbloqueio forçado com o dedo**: se ligares a impressão digital, alguém pode obrigar-te a
  usá-la, e o PIN de pânico nunca chega a ser pedido. Com esse risco, usa só o PIN da app.
- **Quem conhece o Reczi**: a app é pública, por isso quem a conhece sabe que existe PIN de pânico.
  Garante-se que os dados não se recuperam, não que ninguém desconfie.
- **Frases fracas no código secreto escritas à mão**: desde a 1.4.6 o sal é de cada par de chaves,
  por isso já não se testa uma frase contra as mensagens de toda a gente de uma vez; mas quem atacar
  o vosso par em concreto pode experimentar frases comuns, a uns 150 ms por tentativa num portátil
  (num teste, "benfica1904" caiu à 6.ª tentativa). Cai só a camada de fora: por baixo continua o PGP.
  Desde a 1.7 a app sorteia a frase (70 bits) e avisa quando a escrita parece fraca; mas uma frase
  fraca escrita à mão, aceite depois do aviso, continua fraca. Os códigos combinados antes da 1.4.6
  continuam com o sal antigo, igual para todos, até os combinarem de novo.
- **Perder o telemóvel sem backup**: as chaves vão com ele.
- **Verificar o destinatário errado**: confirmar o fingerprint de cada contacto é contigo.
- **Ler a tua chave pública por NFC** (1.11): não vai cifrada. Com o ecrã de partilha aberto, uma
  antena escondida perto pode lê-la, com o nome e o email que tem lá dentro (o mesmo que fotografar
  o QR).

## Estrutura

- O id interno da app continua `app.reczi.pgp` (só o nome visível mudou), para as atualizações
  se instalarem por cima da versão anterior sem perder as chaves.
- `core/`: a criptografia e o cofre, em Kotlin puro. Tem testes que incluem trocas reais com o
  GnuPG 2.4 nos dois sentidos, e testes de "fuzzing": milhares de textos, ficheiros e códigos QR
  estragados ou ao acaso passam por tudo o que lê coisas vindas de fora, e só se aceita a resposta
  "não é válido", sem exceções inesperadas nem demoras (o texto colado pode ser um livro inteiro).
- `app/`: a interface Android (só a framework, sem AndroidX) e o armazenamento no Keystore.
  Um ficheiro por separador (`KeysScreen.kt`, `EncryptScreen.kt`, `DecryptScreen.kt`…); o
  `MainActivity.kt` só tem o que é comum: o bloqueio e o PIN de pânico, os diálogos, os ficheiros
  e os QR. As ajudas de interface estão em `Ui.kt` e o armazenamento cifrado em `KeystoreStore.kt`.
  Tem testes da interface (Robolectric, correm no computador sem telemóvel): criar chave,
  encriptar para ti e ler, assinar e verificar, o menu e os submenus das chaves, o cofre (nomes
  dos ficheiros, passagem dos cofres antigos, ficheiros estragados) e a acessibilidade. Só os testes usam
  AndroidX; o APK não leva nenhuma dependência AndroidX. Em `app/src/androidTest/` está o que só se prova
  num Android a sério (1.15): o processo isolado que mostra as fotografias e os PDF.
- `tools/medir/`: o programa que mede os mesmos trabalhos num PC e no telemóvel ([DEBIAN.md](DEBIAN.md)).
  Não vai no APK.

## Testes de ataque

Para validar um mínimo de segurança, há várias baterias que fazem o papel de quem tenta tirar alguma
coisa da app. Não substituem uma auditoria independente, mas apanham os erros mais comuns.

**`AttackTest`** (`./gradlew :app:testDebugUnitTest`), 15 cenários:

| Quem ataca | O que tenta | O que se verifica |
|---|---|---|
| Root ou análise forense | Copiar os ficheiros da app depois de um uso normal | Nenhum nome, email, fingerprint, id de chave, palavra-passe, frase do código, nota, mensagem ou chave PGP aparece, nem em UTF-8 nem UTF-16; os nomes dos ficheiros não dizem nada |
| Cópia de segurança | adb backup, cloud do Google, passar para outro telemóvel | Tudo excluído |
| Outra app | Procurar portas abertas | Só a atividade principal, que só aceita texto; sem serviços, fornecedores ou recetores abertos; sem Internet; tarefa própria (contra StrandHogg) |
| Outra app | Partilhar um "ficheiro" que aponta para o cofre | Ignorado: a app só lê texto partilhado |
| Outra app | Partilhar texto com a app bloqueada | Só aparece o ecrã do PIN; menu e "voltar" não passam |
| Outra app | Capturas e gravação de ecrã | Todas as janelas e diálogos com FLAG_SECURE e escondidos da acessibilidade |
| Outra app | Toques através de uma janela por cima (tapjacking) | Recusados, também no botão principal e nas listas dos diálogos de escolha; os mesmos toques sem nada por cima passam, e os avisos só com "OK" fecham-se sempre |
| Outra app | Partilhar ou deixar na área de transferência um texto gigante, para a app ficar presa | Recusado logo, com um aviso, sem o ler |
| Quem pega no telemóvel | Adivinhar o PIN | Espera a partir do 5.º erro, que não se salta fechando a app |
| Quem pega no telemóvel | Mudar a hora ou reiniciar para saltar a espera | Não salta |
| Quem pega no telemóvel | Ler a área de transferência | Marcada como sensível e limpa ao fim de 45 s, mesmo com a app fechada |
| Quem pega no telemóvel | Ecrã esquecido aberto | Bloqueia ao fim de 1 min fora; ao fim de 5 min o texto em claro desaparece |
| O teclado | Aprender o que se escreve | Todos os campos pedem "não aprender" e ficam fora do preenchimento automático |
| Quem lê o código | Registos (logcat) ou ligações à rede | Nenhum |

Para confirmar que os testes servem para alguma coisa, estragou-se a app de propósito (sem
FLAG_SECURE, sem proteção contra toques por cima, a espera do PIN pela hora, sem limpar o ecrã ao
fim de 5 minutos; na 1.6, sem a proteção nos diálogos de escolha e sem o limite do texto partilhado
ou colado), e de cada vez falhou o teste certo.

**`UnlockedKeyTest`** e **`LockedStoreTest`** (1.4.6), com chaves que se portam como as do Android 15:

| Quem ataca | O que tenta | O que se verifica |
|---|---|---|
| Quem pega no telemóvel | Abrir a app com o telemóvel bloqueado para ela não conseguir ler o PIN | Não abre o cofre; depois de desbloquear, pede o PIN da app |
| Quem pega no telemóvel | Um erro do Keystore ao ler o PIN | Não abre o cofre; "Tentar de novo" volta ao PIN |
| Ferramenta forense | Correr como a app com o telemóvel bloqueado | O cofre não abre, e nada passa por "estragado" |
| O próprio telemóvel | Bloquear a meio de uma leitura, ou desbloquear entre a leitura e a escrita | Nada vai para o lado, nenhuma lista fica vazia, nenhum backup sai incompleto |
| O próprio telemóvel | Parar a meio da mudança de chave | Lê-se tudo com as duas chaves e a mudança acaba na vez seguinte |

Também aqui se estragou a app de propósito (o erro a ler o PIN a contar como "sem PIN", as
leituras bloqueadas a passar por "ilegível", a chave nova sem a exigência do desbloqueio), e de
cada vez falhou o teste certo.

**`Ataques16Test`** (núcleo, 1.6; corre com `gradle test` em `core/`), 14 ataques ao que a 1.6 trouxe:
o disfarce v4 com a Moldura, a conversa e o "Responder". Inclui mudar cada bit, cortar e acrescentar,
mexer nas frases, 5000 mensagens forjadas, a mesma mensagem 8000 vezes à procura de padrões, pontos
de ordem baixa do X25519, cópias falsas da chave de sessão e textos hostis de um milhão de
caracteres. Também mede dois limites: o que vê quem conhece a app, e quanto aguenta uma frase fraca.
Encontrou um problema, as cópias falsas que prendiam a app, que foi corrigido. Depois estragou-se de
propósito cada defesa nova (7 mutações), e os testes apanharam todas: 6 pela bateria, 1 pelo
`ConversaTest`. Resultados em [AUDITORIA.md](AUDITORIA.md).

**`CodeWordsTest`** e **`InspectBackupTest`** (núcleo, 1.7), com os fluxos da app em `AppFlowTest` e
`PrivacyFlowTest`, atacam o que a 1.7 trouxe. A frase sorteada usa só o gerador seguro, e as 1024
palavras saem com a mesma frequência. O QR do código recusa frases fora do tipo, partidas ou sem a
marca, e o leitor de chaves recusa o QR de um código. O teste de um backup conta só o que um
restauro traria e não importa nada. Ao gravar, um backup cuja chave não voltaria num restauro
falha, em vez de dizer que ficou guardado. Não apareceu nenhum problema novo. Estragou-se de
propósito cada defesa nova (16 mutações, 10 no núcleo e 6 na app), e os testes apanharam todas.

**`CancioneiroTest`**, **`ConversaPrivadaTest`** e **`RevisaoCegaTest`** (núcleo, 1.8), com
`ConversaPrivadaAppTest` e `RevisaoCegaAppTest` na app, atacam o que a 1.8 trouxe:

- cada bit do selo v5 e de uma mensagem da conversa privada;
- textos hostis ao leitor do poema;
- mensagens repetidas, fora de ordem, forjadas, ou com saltos de mais;
- chaves de ordem baixa, estados roubados e telemóveis copiados mais tarde.

A revisão às cegas confirmou cinco problemas e deu outros três como prováveis. Foram todos corrigidos,
e todos menos um têm um teste que falha sem a correção.
Estragou-se de propósito cada defesa nova (32 mutações, 25 no núcleo e 7 na app), e os testes
apanharam 31. A que sobrou é equivalente: tira uma verificação que a BouncyCastle já faz. Resultados
em [AUDITORIA.md](AUDITORIA.md).

Depois da 1.8, uma pesquisa do estado da arte
([pesquisa/ESTADO_DA_ARTE.md](pesquisa/ESTADO_DA_ARTE.md)) encontrou três ataques ao Double Ratchet
publicados em 2026 (IEEE S&P 2026). `ConversaPrivadaTest` ganhou um teste para cada um, e nenhum
passa na conversa privada. As quatro mutações das defesas foram apanhadas.

**`ConversaV2Test`** (núcleo, 1.9, 37 funções de teste), com `ConversaPrivadaTest` e, na app,
`ConversaPrivadaAppTest` e `SecureStoreTest`, atacam a versão 2 da conversa privada:

- quem só sabe o código tenta ler o começo e fazer-se passar por um de vocês (provado primeiro na 1.8,
  onde passa);
- a chave de quem escreveu, junta mais tarde ao código, tenta abrir o começo;
- começos da versão 1 e da 2 ao mesmo tempo, a fixação na versão 2, chaves revogadas ou expiradas e
  chaves PGP com a parte privada trocada;
- as chaves saltadas com mais de 7 dias, por todos os caminhos por onde o estado é lido.

Os testes e as releituras encontraram seis defeitos no código novo antes de sair, e três defesas sem
teste; todos têm agora um teste que falha sem a correção. Estragou-se de propósito cada defesa nova
(27 mutações, 24 no núcleo e 3 na app), e os testes apanharam 26, cada uma pelo teste que lhe estava
destinado. A que sobrou é equivalente: tira uma linha que só servia para pedir a palavra-passe mais
cedo. Resultados em
[AUDITORIA.md](AUDITORIA.md).

**`ChavesDeForaTest`** (núcleo, 1.10, 22 funções de teste) e **`NormalizacaoTest`** (núcleo, 3), com
**`ChavesDeForaAppTest`** (app, 10) e `PrivacyFlowTest`, atacam o que a 1.10 trouxe:

- uma atualização com outra chave, uma cópia velha por cima de uma nova, e uma revogação;
- uma cópia trocada da chave do CERT.PT, e uma chave que diz ser dele sem o ser;
- o CERT.PT depois do PIN de pânico, depois de apagado, e antes de haver uma chave tua;
- emails escritos com maiúsculas e espaços, e um email com `+` e `@` no endereço da pesquisa;
- emails escritos com carateres que não se veem, um emoji ou um sinal colado, e textos com meio
  milhão de marcas combinantes alternadas, no cartão e ao ler uma mensagem;
- o navegador aberto sem confirmação.

Encontraram um defeito que vinha de trás (a validade só contava a chave principal), provado com o
teste a falhar antes da correção, e dois conflitos do desenho novo com defesas antigas (o PIN de
pânico e as preferências em claro), que mudaram o desenho. Ao reler o código novo como um atacante,
apareceu um buraco no aviso de chave falsa: o email do CERT.PT escrito de outra maneira (sem < >,
com um carater invisível, em letras de largura total) não era marcado. Fechou-se antes de sair, com
o teste a falhar primeiro e uma leitura em tempo linear, medida com um user ID de 1 MiB. Uma segunda
releitura, antes da corrida final das mutações, encontrou mais formas de escapar (carateres
invisíveis que não são de formatação, um emoji, um sinal raro colado) e um defeito de tempo na
normalização do Unicode, que também estava na leitura do poema e da prosa desde a 1.2. Fecharam-se
da mesma maneira, com os testes a falhar primeiro. Estragou-se de propósito cada defesa nova (41
mutações, 27 no núcleo e 14 na app), e os testes apanharam as 41, cada uma por um dos testes que lhe
estavam destinados. Na primeira corrida tinha sobrevivido uma (a validade sem a data em que a
subchave acabou), e os testes foram reforçados. Resultados em
[AUDITORIA.md](AUDITORIA.md).

**`AuditoriaCorrecoesTest`** (núcleo): um teste por cada correção da auditoria de dezembro, e cada um
falha sem a sua correção.

**`tools/auditar-apk.sh`** olha para o APK final como quem o descarrega: não é depurável, cópias de
segurança desligadas, só as permissões esperadas (pelo nome inteiro) e sem Internet, só a atividade
principal e o serviço do NFC abertos (o serviço conferido até ao AID por `tools/auditar_nfc.py`, que
também prova que apanha cada estrago com `--provas`),
assinatura v2/v3 sem v1 e com o certificado do Reczi cypher, sem bibliotecas nativas, sem chaves
ou palavras-passe embutidas, sem bibliotecas de testes, rede, anúncios ou estatísticas, sem logcat.

```bash
ANDROID_HOME=/caminho/do/sdk tools/auditar-apk.sh app/build/outputs/apk/release/app-release.apk
```

## Compilar

Precisa de JDK 17+ e do SDK do Android (plataforma 35).

```bash
./gradlew :core:test              # testes do núcleo (precisa do gpg instalado para os de interoperabilidade)
./gradlew :app:testDebugUnitTest  # testes da interface
./gradlew :app:assembleRelease
# APK em app/build/outputs/apk/release/app-release.apk
```

Para o instalar no telemóvel pelo cabo: [INSTALAR_ADB.md](INSTALAR_ADB.md).

### Compilação reprodutível

O mesmo código dá sempre o mesmo APK, byte a byte. A 1.4.3 foi compilada duas vezes do zero, uma
delas noutra pasta, e o APK assinado saiu com o mesmo SHA-256
(`dc2e4e52f676a81a4b64f9805b8ab425259ab21e76e6f8f2685cb4833f68dc94`). Isto foi confirmado com o
OpenJDK 21 e o Linux; noutro sistema ou com outro JDK ainda não foi experimentado. Na 1.9.0
repetiu-se: o commit `997a5ed`, compilado do zero numa cópia noutra pasta (um `git worktree`), deu o
mesmo APK assinado
(`54b2ccab346f6a96339318b3b68a41ccded09fbca7c11deba88c97833141dff1`) e o mesmo desfazedor
(`18efe9714a051d7709609b6d8880875193af218bce3e1e62dda9adf0836847c4`). Na 1.10.0 também: o commit
`33170bb`, compilado do zero noutra pasta, deu o mesmo APK assinado
(`8e67acd2c10326f3ed770c0646ea814564662202e7dad1cbc85a1239bc13ae05`) e o mesmo desfazedor
(`a28f0b266b3f3a90bc1d9b7c1426bf9a6bacdcb31316ae10fcf0ed88cafd48de`). Na 1.11.0 também: o commit
`552134f`, compilado do zero noutra pasta, deu o mesmo APK assinado
(`b1f896394ba1e7a9df3ed5cfb63f47d9b7db71352b99e9c55d472dc5319e16e5`) e o mesmo desfazedor
(`81887715fc49cba3a6297667ecd2ef37f6882244471b587e5ff8d5659419bc91`). O APK assinado da 1.12.0 que
foi entregue tem o SHA-256 `7a82f52bd23f23f6797b43195f06d067843aa66163bb1db53aa35bce17f87cb6`, e o
da 1.13.0 tem `7cf168b3c17a131401195b88fe777fab44b80c10e6d62ae017fec4312f94c6f2`, e o da 1.14.0
tem `b6436cc9541a4a607e01df3c351493eb916a0d44c29faadeff93f21e00e664be`; a compilação do zero noutra
pasta ainda não foi repetida nestas três versões. Assim, qualquer
pessoa pode confirmar que um APK publicado vem deste código, sem ter de confiar em quem o compilou:

1. Compila o mesmo commit com uma chave tua (`-Preczi.storeFile=...`).
2. Compara o conteúdo, que não depende da chave: a assinatura fica fora dos ficheiros do zip
   (assinatura v2/v3; a v1 não é usada).

```bash
mkdir a b
unzip -q -d a reczi-cypher-publicado.apk
unzip -q -d b app/build/outputs/apk/release/app-release.apk
diff -r a b && echo "igual"
```

### Verificação das bibliotecas

Compila sempre a partir da pasta de cima (como acima): é aí que está a verificação das bibliotecas
(`gradle/verification-metadata.xml`), que também cobre o núcleo. Ao mudar uma biblioteca, atualiza
as somas e confere o que mudou antes de o guardar:

```bash
./gradlew --write-verification-metadata sha256 clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug :core:test
```

A assinatura usa a chave `../reczi-signing/reczi-release.p12`, fora do projeto (ou outra com
`-Preczi.storeFile=<caminho>`), e a palavra-passe `reczi.storePassword` em `~/.gradle/gradle.properties`
(ou a variável `RECZI_STORE_PASSWORD`). Sem isso, a compilação de release falha em vez de produzir um
APK sem assinatura. **Guarda a chave e a palavra-passe em segurança e em sítios diferentes (fora de
qualquer computador temporário), e nunca as publiques**: as atualizações da app têm de ser assinadas com a mesma chave, senão o Android obriga a
desinstalar (e perdes as chaves que não tenham backup).
