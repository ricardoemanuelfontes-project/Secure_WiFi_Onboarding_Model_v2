# A app seria útil em Portugal? Para quem, e porquê

Pesquisa de 26-12-2026, a teu pedido. A app é para ti, para os amigos e para a família. Isto
responde só à pergunta "seria útil, e a quem", com fontes. Não muda nada na app.

"Útil" quer dizer aqui duas coisas: a necessidade existe em Portugal, com números, e a app resolve
uma parte dela que as apps comuns não resolvem. Não quer dizer que as pessoas a usariam: isso só se
sabe experimentando com elas.

## Resposta curta

**Sim, para alguns nichos pequenos, e quase todos pela mesma razão: precisam de mais do que o
WhatsApp dá.**

- **Cifrar não é a vantagem.** O WhatsApp já cifra as conversas de ponta a ponta e é usado por 79% dos
  internautas em Portugal ([Digital News Report Portugal 2026](https://reutersinstitute.politics.ox.ac.uk/digital-news-report/2026/portugal)).
- **A vantagem é a mistura.** Na pesquisa de 24-12-2026 nenhuma app juntava o que esta junta
  ([APPS_E_SEGURANCA.md](APPS_E_SEGURANCA.md)):
  - o disfarce em português (poema ou conversa);
  - funciona sem Internet, por qualquer canal (SMS, email, WhatsApp, papel);
  - o PGP normal (OpenPGP), compatível com o GnuPG;
  - a conversa privada, com chaves que rodam e sem assinaturas (negável);
  - as chaves trocadas em pessoa (NFC, QR ou o código combinado).
- **Os nichos com mais fundamento**, do mais forte para o mais fraco:
  1. famílias que querem saber se a mensagem é mesmo do filho (burla "Olá pai, olá mãe");
  2. vítimas de violência doméstica ou no namoro com o telemóvel controlado;
  3. famílias com parentes onde cortam a Internet ou bloqueiam apps (Moçambique, Venezuela);
  4. jornalistas e as fontes;
  5. advogados e clientes;
  6. denunciantes, no primeiro contacto com um jornalista ou advogado.
- **Onde não acrescenta:**
  - a conversa do dia a dia;
  - esconder com quem se fala (os metadados);
  - empresas e serviços com regras de arquivo;
  - quem tem pouca prática com o telemóvel.

## O que a app tem, e a quem serve

| O que tem | O que dá | A quem serve |
|---|---|---|
| Disfarce em português (poema, conversa) | A mensagem parece um poema ou uma conversa banal | Quem tem alguém a ver-lhe o telemóvel; quem manda mensagens por canais vigiados |
| Sem Internet (a app não tem a permissão) | Cifra e decifra sem rede; o texto vai pelo canal que houver | Quem está onde cortam a Internet ou bloqueiam apps |
| PGP normal, com assinaturas | Email cifrado que o GnuPG abre; prova de quem escreveu | Advogados, jornalistas, famílias contra a burla |
| Conversa privada (chaves que rodam, negável) | Um telemóvel apreendido não abre as mensagens antigas; nada prova a terceiros quem escreveu | Jornalistas, fontes, advogados |
| Chaves trocadas em pessoa (NFC, QR, código) | Ninguém se faz passar pelo outro com um número novo | Famílias contra a burla |
| Esconde o texto quando sai da frente, bloqueia capturas de ecrã, mensagem isco, PIN de isco | Protege contra quem pega no telemóvel ou obriga a abri-lo | Vítimas de violência com o telemóvel controlado |

## Os nichos

### 1. Famílias: saber se é mesmo o filho (burla "Olá pai, olá mãe")

**A necessidade.**

- A burla é por WhatsApp: alguém escreve de um número novo, diz que é o filho e pede dinheiro.
- Em 2023, a PSP contou 4 389 denúncias (outra notícia diz 4 312) e estimou os prejuízos em cerca de
  5,3 milhões de euros ([DN](https://www.dn.pt/sociedade/so-em-janeiro-houve-260-denuncias-relativas-a-burla-ola-pai-ola-mae);
  [Tek Notícias](https://tek.sapo.pt/noticias/internet/artigos/prejuizos-com-a-burla-ola-mae-ola-pai-podem-ter-chegado-aos-53-milhoes-de-euros-em-2023/)).
- Em janeiro de 2024 houve mais 260 ([Observador](https://observador.pt/2024/02/08/psp-recebeu-em-janeiro-260-denuncias-relativas-a-burla-ola-pai-ola-mae/)).
- As detenções continuaram em 2025 ([Renascença](https://rr.pt/noticia/pais/2025/09/11/mulher-detida-em-matosinhos-por-burla-ola-pai-ola-mae/439418/)).
- Já há uma variante com a voz do familiar clonada por inteligência artificial ([RFM](https://rfm.pt/atualidade/20392/a-nova-burla-no-whatsapp-recria-voz-de-familiares-atraves-da-inteligencia-artificial)).
- A PSP aconselha ligar para o número antigo do familiar.

**Porque é que a app serve.**

- Uma mensagem assinada com a chave PGP que trocaram em pessoa só pode vir de quem tem essa chave.
  Uma mensagem da conversa privada só pode vir de quem sabe o código.
- Um número novo não as consegue escrever. A voz clona-se; a assinatura não.

**Os limites.**

- Os dois têm de ter a app e de ter trocado as chaves antes de haver problema.
- A burla vive da pressa e da emoção. A verificação só ajuda se for um hábito.
- Só 56% a 59% dos portugueses dos 16 aos 74 anos têm pelo menos competências digitais básicas
  ([Pacto de Competências Digitais, dezembro de 2025](https://bo.digital.gov.pt/api/assets/etic/a7059433-672c-4af5-9ac8-f1b5762459ed);
  [Digital Skills and Jobs Platform](https://digital-skills-jobs.europa.eu/en/latest/insights/portugal-snapshot-digital-skills)).
  Verificar uma assinatura PGP é difícil para quem não tem esse à-vontade, e os pais e os avós são
  quem a burla procura.

### 2. Violência doméstica e no namoro: o telemóvel controlado

**A necessidade.**

- Em 2025 houve 29 644 participações por violência doméstica, 85,5% delas entre cônjuges,
  companheiros ou ex (25 357), segundo o RASI
  ([DNotícias](https://www.dnoticias.pt/2026/3/31/486794-forcas-policiais-registam-quase-30-mil-participacoes-por-violencia-domestica-em-2025/)).
- No estudo nacional da UMAR de 2026 (8 080 alunos do 7.º ao 12.º ano):
  - 68,2% não consideram violência pelo menos um de 15 comportamentos;
  - o controlo é o mais aceite (53,4%), e os exemplos dados são o "controlo dos telemóveis" e o das
    redes sociais sem autorização;
  - entre quem namora, 46,9% já sofreram controlo.

  Fontes: [Observador](https://observador.pt/2026/02/13/estudo-revela-que-682-dos-jovens-em-portugal-legitimam-violencia-no-namoro/)
  e [DN](https://www.dn.pt/sociedade/682-dos-jovens-em-portugal-legitimam-violncia-no-namoro).
- Programas espiões instalados por parceiros: a Kaspersky encontrou-os em 63 utilizadores portugueses
  em 2023 ([Securelist](https://securelist.com/state-of-stalkerware-2023/)). Só conta quem usa o
  antivírus dela, por isso é um mínimo.

**Porque é que a app serve.**

- O disfarce faz a mensagem para uma amiga, uma irmã ou uma técnica de apoio parecer um poema ou uma
  conversa banal.
- A app esconde o texto quando deixa de estar à frente e não deixa tirar capturas de ecrã.
- Para quando obrigam a abrir a app:
  - a mensagem isco mostra outro texto a quem abre sem o código;
  - o PIN de isco abre a app sem códigos, conversas nem notas.

**Os limites.**

- A app instalada vê-se.
- Um programa espião com acesso à acessibilidade lê o que se escreve, antes de a app cifrar.
- Quem conhece a app reconhece um texto disfarçado, mesmo sem o abrir. O disfarce é camuflagem para
  quem lê de passagem, não esteganografia indetetável (README, "Quem conhece a app").
- Não substitui um plano de segurança nem o apoio especializado: APAV 116 006; Serviço de Informação
  a Vítimas de Violência Doméstica 800 202 148, gratuito e a qualquer hora.

### 3. Famílias com parentes onde cortam a Internet ou bloqueiam apps

**A necessidade.**

- **Moçambique, outubro e novembro de 2024.** Depois das eleições:
  - os operadores cortaram os dados móveis várias vezes;
  - o Facebook, o WhatsApp e o Instagram foram bloqueados;
  - tudo voltou a 18 de novembro, e os três operadores avisaram os clientes por SMS: os SMS
    continuaram a funcionar.

  Fontes: [Human Rights Watch](https://www.hrw.org/news/2024/11/06/mozambique-post-election-internet-restrictions-hinder-rights),
  [Internet Society Pulse](https://pulse.internetsociety.org/en/shutdowns/internet-suspended-in-mozambique-25-october-2024/)
  e [Context](https://www.context.news/?p=93100).
- **Venezuela.** O Signal está bloqueado desde 8 de agosto de 2024
  ([Engadget](https://www.engadget.com/social-media/russia-and-venezuela-have-blocked-encrypted-messaging-app-signal-221433099.html);
  [Internet Society Pulse](https://pulse.internetsociety.org/en/shutdowns/content-blocking-in-venezuela-2-september-2024/)).
- **Quem vai para lá.** Em 2023 emigraram para Moçambique 1 439 portugueses, para a Venezuela 532 e
  para Angola 381 ([Observatório da Emigração](https://observatorioemigracao.pt/np4/file/10247/OEm_EmigracaoPortuguesa2024.pdf)).
  Há quase 1,8 milhões de portugueses a viver no estrangeiro
  ([Portugal Global](https://portugalglobal.pt/noticias/2025/fevereiro/ha-quase-1-8-milhoes-de-portugueses-la-fora/)).

**Porque é que a app serve.**

- Sem Internet, a app cifra e disfarça. O texto pode ir por SMS.
- Um poema em português não destoa em Moçambique, em Angola ou numa família luso-venezuelana.
- Um disfarce em inglês destoaria.

**Os limites.**

- O SMS não esconde quem fala com quem, nem quando.
- O poema é comprido: "Chego às 8." dá 38 versos na conversa privada e 68 a 138 com PGP (README,
  tabela de tamanhos). Por SMS, isso são muitas mensagens.
- Onde o Estado vigia, ser apanhado com uma app de cifra pode ser um risco em si. Um programa
  treinado com poemas da app reconhece 95% dos trechos de 16 versos
  ([poema_contexto/RELATORIO.md](poema_contexto/RELATORIO.md), fase 2).

### 4. Jornalistas e fontes

**A necessidade.**

- O caso e-Toupeira, em 2021:
  - uma procuradora mandou vigiar dois jornalistas durante cerca de dois meses e ver as contas de um
    deles, para descobrir as fontes;
  - o processo tinha transcrições de mensagens de outros jornalistas;
  - a Federação Europeia de Jornalistas fez o primeiro alerta sobre Portugal ao Conselho da Europa.

  Fontes: [Observador](https://observador.pt/2021/01/13/processo-em-que-dois-jornalistas-foram-vigiados-tem-transcricoes-de-mensagens-de-outros-jornalistas/),
  [Renascença](https://rr.pt/noticia/pais/2021/01/13/vigilancia-de-jornalistas-erc-critica-gravidade-da-atuacao-do-ministerio-publico/222263/)
  e [DN](https://www.dn.pt/arquivo/diario-de-noticias/parlamento-vai-ouvir-pgr-sobre-vigilancia-a-jornalistas-no-caso-e-toupeira-13283756.html).
- O acesso aos metadados das comunicações precisa hoje de autorização judicial (Lei 18/2024, depois
  de o Tribunal Constitucional ter travado as leis anteriores em 2022 e 2023;
  [Diário da República](https://diariodarepublica.pt/dr/detalhe/lei/18-2024-840278734)).

**Porque é que a app serve.**

- A conversa privada apaga a chave de cada mensagem depois de a abrir: um telemóvel apreendido não
  abre as antigas.
- Não tem assinaturas, por isso uma mensagem não prova a terceiros quem a escreveu.
- O PGP serve para o email, e o disfarce para canais onde uma mensagem cifrada daria nas vistas.

**Os limites.**

- No e-Toupeira, a vigilância foi na rua e nas contas bancárias. A app não protege nada disso.
- Os metadados ficam no operador e na app de mensagens.
- O Signal já serve a maior parte do que um jornalista precisa, e é mais fácil.

### 5. Advogados e clientes

**A necessidade.**

- Em setembro de 2025, a Ordem dos Advogados lembrou as regras das buscas a escritórios: juiz
  presente e um representante da Ordem
  ([OA](https://portal.oa.pt/comunicacao/comunicados/2025_2/comunicado-buscas-e-apreensoes-em-escritorios-de-advogados/)).
- No mesmo mês, o bastonário criticou que se constituísse arguido um advogado do caso TAP
  ([Observador](https://observador.pt/2025/09/24/ordem-dos-advogados-critica-constituicao-de-advogado-como-arguido-no-caso-tap/)).
- O Tribunal Constitucional discutiu em 2025 se o telemóvel e o email profissional contam como
  "escritório" (Acórdão 628/25; [vLex](https://vlex.pt/vid/acordao-n-628-25-1087212007)). Não li o
  texto inteiro.

**Porque é que a app serve.**

- O PGP é o padrão do email cifrado, e o da app é compatível com o GnuPG.
- A conversa privada não deixa histórico legível no telemóvel.

**Os limites.**

- Um escritório precisa de arquivo, de várias pessoas e de cumprir o RGPD. A app é de pessoa para
  pessoa.
- O PGP não tem sigilo para trás: quem tiver a chave e a palavra-passe lê os emails antigos.

### 6. Denunciantes, no primeiro contacto

**A necessidade.**

- A Lei 93/2021 protege quem denuncia infrações.
- O Mecanismo Nacional Anticorrupção recebeu 266 denúncias em 2025
  ([DN, sobre o relatório do MENAC](https://www.dn.pt/sociedade/nmero-de-condenaes-por-corrupo-est-em-crescimento-desde-2023)).
- Antes de denunciar, muita gente fala primeiro com um jornalista ou com um advogado.

**Porque é que a app serve.** É esse primeiro contacto, sem deixar o conteúdo legível.

**Os limites.**

- A lei protege os canais formais. Usar a app não dá proteção legal.
- Os metadados continuam lá.

## Onde a app não acrescenta

- **A conversa do dia a dia.** O WhatsApp e o Signal já cifram e são mais fáceis.
- **Esconder com quem se fala.** A app protege o conteúdo, não os metadados: o canal vê quem manda a
  quem, quando e quanto.
- **Empresas e serviços com regras de arquivo**, como a saúde. Precisam de sistemas geridos.
  - Não encontrei orientações portuguesas sobre dados de saúde em mensagens.
  - O caso de maio de 2026 no SNS 24 foi de acessos indevidos ao sistema central, não de mensagens
    ([Renascença](https://rr.pt/noticia/pais/2026/05/22/dados-de-utentes-ordem-dos-medicos-alerta-para-possivel-falha-de-ciberseguranca-no-sns/471817/)).
- **Quem tem pouca prática com o telemóvel.** Os números estão no nicho 1.

## Porque é que o português pesa

- **O disfarce só engana onde texto em português não destoa:** Portugal, os países africanos de
  língua portuguesa e a diáspora.
- **Os poemas saem de poesia portuguesa** em domínio público, em português europeu. É a norma escrita
  de Moçambique e de Angola.
- **A app mais parecida não junta o português ao resto.** Na pesquisa de 24-12-2026, a mais
  parecida era a StegPony: também esconde mensagens cifradas em texto e tem uma mensagem isco, mas
  não junta o disfarce em português ao PGP, à conversa privada e ao NFC
  ([APPS_E_SEGURANCA.md](APPS_E_SEGURANCA.md)). Não verifiquei em que línguas ela escreve.

## O que pode mudar a resposta

**O Chat Control**, o regulamento europeu sobre a análise automática de mensagens privadas:

- Segundo quem acompanha as negociações, a reunião de 8 de dezembro de 2026 acabou sem acordo sobre
  o regulamento definitivo.
- A análise voluntária pelas empresas continua permitida até 3 de abril de 2028 (Regulamento (UE)
  2026/1881).
- Fontes: [Fight Chat Control](https://fightchatcontrol.eu/chat-control-overview),
  [Wikipédia](https://en.wikipedia.org/wiki/Chat_Control) e
  [CEAD](https://ceadigilaw.org/en/blog/chat-control-returns-eu-csam-regulation-trilogue/). Não vi o
  comunicado oficial.

Se um dia a análise passar a ser obrigatória, uma app que cifra antes de o texto entrar no WhatsApp
fica de fora: a análise só vê o poema. Isso alargaria o nicho a quem só quer as mensagens privadas
fora de análises automáticas.

## Limites desta pesquisa

- **As fontes** são notícias, relatórios e páginas oficiais.
  - Alguns números são de segunda mão: o do MENAC vem do DN, e o do Chat Control de sites de
    acompanhamento.
  - Números de anos diferentes não se comparam.
- **Não falei com ninguém destes nichos** e não houve testes com pessoas a usar a app.
- **A força de cada nicho** é a minha leitura dos números: quanta gente, quão grave, e quanto a app
  resolve que as outras não resolvem.
