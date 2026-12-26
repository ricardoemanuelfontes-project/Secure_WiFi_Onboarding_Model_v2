# Estado da arte (dezembro de 2026)

Pesquisa feita depois da 1.8.0, para repensar o caminho. Para cada tema: o que o mundo faz hoje, o
que isso diz do Reczi cypher, e o que muda no plano (`IDEIAS.md`). As fontes estão em cada secção.
Onde só se leu um resumo ou uma fonte secundária, diz-se.

> **Continua em [APPS_E_SEGURANCA.md](APPS_E_SEGURANCA.md)** (24-12-2026): apps parecidas (StegPony,
> PGPony), o gpg.fail, o Pixnapping e a derivação de chaves, com sete propostas por decidir.

## Em poucas linhas

- **O que o mundo confirma:**
  - as dependências estão na última versão e sem falhas conhecidas;
  - as defesas do Android são as que se recomendam contra o spyware de 2025;
  - a conversa privada não cai em nenhum dos três ataques ao Double Ratchet publicados em 2026
    (há agora um teste para cada um).
- **O que muda no plano:**
  - **Ponto 6 redesenhado:** o começo da conversa ligado às chaves PGP sem assinaturas, ao estilo
    do X3DH e do Noise. Uma assinatura passava a provar a terceiros quem escreveu.
  - **Ponto 7 confirmado, com uma regra nova:** a literatura diz que o problema do poema é o
    modelo, e não a forma de esconder os bits. A melhoria tem de usar só aritmética inteira, porque
    com contas em vírgula flutuante dois telemóveis diferentes não leem o mesmo poema.
  - **Ponto novo, a Quinas contra as ferramentas de 2026:** procura automática de trilhos (SAT,
    MILP) e distinguidores com redes neuronais. A Quinas ainda não foi atacada com elas.
  - **Ponto novo pequeno, um prazo para as chaves saltadas:** é a recomendação da própria
    especificação do Double Ratchet.
- **Pós-quântico:** as camadas do código já resistem, porque são simétricas. O PGP não resiste, e o
  PGP pós-quântico está partido em dois formatos incompatíveis (IETF e GnuPG). Esperar.
- **Avaliado e posto de lado (com a razão em cada secção):** honey encryption, ML-KEM na conversa
  privada, caracteres invisíveis, PAKE.

## 1. Projetos parecidos

| Projeto | O que faz | Estado | O que tiramos |
|---|---|---|---|
| OpenKeychain | PGP no Android | Em manutenção desde 2021, sem funções novas. Em janeiro de 2026 ainda se pedia uma alternativa mantida na lista do GnuPG | Não há uma app PGP mantida e recomendada para Android. A biblioteca recomendada é a PGPainless, a que a app usa |
| Oversec, Kryptos, Layergram | Cifram texto dentro de qualquer app de mensagens; o Oversec e o Layergram escondem-no em caracteres Unicode invisíveis | O Oversec parou em 2019 | Os caracteres invisíveis são curtos, mas apagam-se ao copiar ou ao passar por certos filtros, e detetam-se com uma linha de código. O poema é comprido, mas sobrevive a tudo o que copia texto |
| Delta Chat | PGP sobre email (rPGP, chatmail) | A ETH Zurique encontrou cinco ataques em 2024, apesar de quatro auditorias. A causa foram interações entre protocolos e especificações pouco claras. O Autocrypt 2 (FOSDEM 2026) propõe pós-quântico e apagamento | Cada formato a mais é uma interação a mais. Reforça a regra de não acrescentar formatos (ponto 10) |
| Signal | Double Ratchet com PQXDH; desde outubro de 2025, o Triple Ratchet com SPQR (ML-KEM) | Ativo, com análises formais publicadas | Uma chave ML-KEM-768 tem mais de 1000 bytes, contra 32 do X25519, e o Signal tem de a partir em pedaços. Num poema, isso seriam milhares de palavras (secção 4) |
| Threema | Protocolo próprio | A ETH Zurique encontrou sete ataques (USENIX 2023). Um deles vinha de chaves mal separadas entre subprotocolos | Cada camada tem a sua etiqueta de derivação (`enc v3 quinas`, `Reczi conversa v1 / ...`); falta um teste que prove que nenhuma se repete (ideia) |
| Session | Mensageiro com sementes de 128 bits | Polémica em 2025: um investigador diz que as chaves curtas permitem ataques em lote, e a Session contesta | O código secreto leva como sal as impressões digitais do par, por isso um ataque em lote não serve: cada par obriga a recomeçar |
| Galois e a academia | Esconder mensagens em texto gerado por modelos de linguagem, para fugir à censura | Protótipos e artigos (Assemblage, PETS 2026; mensagens "dead-drop" com GPT-2). Não se encontrou nenhuma app em uso | O Reczi cypher já faz o que quase ninguém usa, mas está atrás do que se publica |

Fontes: [OpenKeychain](https://en.wikipedia.org/wiki/OpenKeychain), [lista do GnuPG, jan. 2026](https://lists.gnupg.org/pipermail/gnupg-users/2026-January/068091.html), [Oversec](https://github.com/oversecio/oversec), [análise do Delta Chat](https://eprint.iacr.org/2024/918), [Autocrypt 2](https://fosdem.org/2026/schedule/event/autocrypt_2_post-quantum-cryptography_and_reliable_deletion_forward-secrecy), [SPQR](https://signal.org/blog/spqr/), [Threema](https://breakingthe3ma.app/), [Session](https://openwall.com/lists/oss-security/2025/01/15/2) e [resposta](https://getsession.org/blog/a-response-to-recent-claims-about-sessions-security-architecture), [mensagens "dead-drop"](https://arxiv.org/abs/2110.07009).

## 2. Esconder texto em texto (o disfarce)

### De onde vem o Cancioneiro

- As **funções de imitação** de Peter Wayner (1992) e o **NICETEXT** de Chapman e Davida (1997)
  são os antepassados diretos do poema. Usam dicionários por tipo de palavra, moldes de frase e um
  código de Huffman ao contrário: os bits escolhem as palavras.
- **O aviso deles, há 30 anos:**
  - o próprio Wayner escreveu que imitar as estatísticas engana uma máquina que conta letras e
    pares, mas não um leitor que olha para a gramática;
  - os autores do NICETEXT chamaram fracos aos moldes fixos.
- O detetor do ponto 2 mediu o mesmo em 2026: o modelo de pares de palavras apanha 96% das
  mensagens inteiras.

### O que mudou desde 2019

- **Modelos de linguagem com codificação aritmética** (Ziegler e outros, 2019): os bits cifrados
  escolhem cada palavra segundo as probabilidades do modelo.
- **Esteganografia demonstravelmente segura:**
  - Meteor (CCS 2021);
  - Discop (IEEE S&P 2023);
  - iMEC (ICLR 2023, com patente pedida pelos autores);
  - SparSamp (2025);
  - codificação por intervalos (2026).
- **Todas garantem a mesma coisa:** o texto não se distingue do que o modelo escreveria sozinho.
  Nenhuma garante que o modelo escreve como uma pessoa. Cachin (1998) deu a medida: a distância
  (divergência KL) entre o texto disfarçado e o texto verdadeiro.

**O que isto diz do Cancioneiro.** Em relação ao seu próprio modelo, o poema já é "demonstravelmente
seguro": os bytes cifrados parecem aleatórios e escolhem as palavras exatamente com as probabilidades
dos códigos de Huffman. O que o denuncia é o modelo, ou seja, os moldes e as palavras que se juntam
ao acaso. Por isso o caminho é melhorar o modelo (ponto 7), e não trocar a forma de esconder.

### As armadilhas conhecidas, e onde a app está

| Armadilha | O que acontece | No Reczi cypher |
|---|---|---|
| Palavras que se partem de várias maneiras | Os modelos neurais partem palavras em pedaços, o texto lê-se de várias formas e quem recebe não consegue abrir | O poema evita-o: cada forma de palavra tem um só dono (`CancioneiroTest.noDecorationWordIsADataWordAndEveryFormHasOneOwner`) |
| Contas em vírgula flutuante | Com outro telemóvel, outro processador ou outra versão do modelo, as probabilidades mudam um pouco e a mensagem não abre. O estudo STEALTH (pré-publicação de 2026) falhou em todas as mensagens com hardware diferente | Hoje as tabelas são inteiras e fixas. **Regra nova para o ponto 7:** só aritmética inteira, tabelas fixas e um SHA-256 que as prenda |
| A cauda das palavras raras | Com precisão finita, as palavras muito raras desaparecem e isso deixa marca (ACL 2026) | Para ter em conta no ponto 7: as frequências mínimas têm de ser escolhidas e medidas |
| Detetores com modelos grandes | Modelos de linguagem afinados para detetar (2024) apanham bem os métodos antigos | Contra quem tenha um modelo grande de português e muito texto, o poema não promete nada. Já está escrito no `THREAT_MODEL.md` |

- **Poesia:** há trabalho com poesia clássica chinesa (Luo e Huang, 2016 e 2017, com cadeias de
  Markov e redes recorrentes). Chegaram ao mesmo resultado: quanto mais se esconde, pior fica o
  poema.
- **Cifrar com a forma do destino (FTE, Dyer e outros, CCS 2013):** fazer o texto cifrado parecer um
  protocolo de rede escolhido. O disfarce é a mesma ideia aplicada a poemas.

Fontes: [NICETEXT](https://wiretapped.mirrorservice.org/steganography/nicetext/icics97.pdf), [funções de imitação](https://en.wikipedia.org/wiki/Mimic_function), [Neural Linguistic Steganography](https://arxiv.org/abs/1909.01496), [Meteor](https://eprint.iacr.org/2021/686), [Discop](https://dingjinyang.github.io/publication/sp23_discop), [iMEC](https://arxiv.org/abs/2210.14889), [SparSamp](https://arxiv.org/pdf/2503.19499), [codificação por intervalos](https://arxiv.org/html/2604.08052), [STEALTH](https://arxiv.org/pdf/2611.16928), [cauda invisível](https://aclanthology.org/2026.findings-acl.1013/), [detetor com LLM](https://arxiv.org/abs/2406.04218), [Cachin](https://eprint.iacr.org/2000/028), [poesia chinesa](https://yuboluo.github.io/publication/02_stegornn/02_StegoRNN.pdf), [FTE](https://eprint.iacr.org/2012/494).

## 3. Cifras: a Quinas no mundo

### O modo é conhecido; a permutação é nova

- **O modo da Quinas** (duplex com chave) é da família do Ascon, que o NIST tornou norma em agosto
  de 2025 (SP 800-232), e do Keccak.
  - Tem provas de segurança (Daemen, Mennink e Van Assche, 2017), desde que a permutação seja boa.
  - O que é inventado na Quinas é a permutação de 768 bits. É aí que os ataques têm de ir.
- **Como se ataca hoje uma cifra ARX (somas, rotações e ou-exclusivos):**
  - **procura automática de trilhos diferenciais e lineares** com resolvedores SAT, SMT e MILP:
    CryptoSMT, CASCADA, ArxPy e a "Window Heuristic" de 2024. Encontram trilhos que à mão não se
    veem;
  - **distinguidores com redes neuronais** (Gohr, CRYPTO 2019): no Speck, uma rede pequena viu mais
    voltas do que os métodos clássicos, e os trabalhos de 2024 ainda ganharam mais;
  - **estratégia do trilho longo** (Sparkle e Alzette): uma forma de desenhar ARX com limites
    demonstrados para os trilhos.
- **O que falta à Quinas:** foi atacada com diferenciais escolhidos à mão, cubos, integral e
  rotacional, e não com estas ferramentas. Isto passa a ser um ponto do plano. É pesquisa em
  Python, que não muda a app.
  - **Feito a seguir** (`pesquisa/cifras/FERRAMENTAS_2026.md`): caem 3 voltas das 21, com ou sem
    chave relacionada, e a 4.ª aguentou. A margem passa de 10× para 7× sem chave relacionada.

### Cascata, compromisso de chave, derivação

- **Cascata** (Maurer e Massey, 1993; prova corrigida por Gaži e Maurer em 2009): uma cascata de
  cifras com chaves independentes é pelo menos tão forte como a primeira, num modelo de ataque
  limitado. A regra "a Quinas nunca sozinha, com chaves independentes" é a prática certa.
- **Compromisso de chave:**
  - O ChaCha20-Poly1305 e o AES-GCM não prendem o texto cifrado a uma só chave. Com chaves tiradas
    de palavras-passe e uma máquina que responde "abre" ou "não abre" a pedido, isto recupera
    palavras-passe: os ataques de partição (USENIX 2021) fizeram-no aos servidores Shadowsocks.
  - Aqui não há essa máquina: quem tenta abrir é uma pessoa que cola o texto, e o código sorteado
    tem 70 bits. Fica anotado e não é urgente.
  - Se um dia houver abertura automática, usar uma construção que prenda a chave (HMAC inteiro).
- **Derivação do código:**
  - Hoje é scrypt com N=2^15. A OWASP recomenda Argon2id (19 MiB, 2 passagens) ou scrypt com
    N=2^17.
  - Com a frase sorteada (70 bits) isto é secundário. Uma frase escrita à mão e fraca ganharia 4
    vezes com N=2^17.
  - Fica para uma "derivação v3", se um dia se mexer no código secreto.
- **Honey encryption** (Juels e Ristenpart, 2014): com a chave errada sai uma mensagem falsa
  plausível, e quem experimenta códigos não sabe quando acertou.
  - Combina com a ideia de "falsa fé", mas não serve aqui.
  - Exige que nada denuncie a chave certa, e aqui há etiquetas e PGP por dentro: quem tenta códigos
    reconhece o PGP.
  - Também não há um bom modelo de mensagens curtas em português.
  - **Posta de lado.**

Fontes: [Ascon, SP 800-232](https://csrc.nist.gov/pubs/sp/800/232/final), [duplex com chave](https://eprint.iacr.org/2017/498), [Gohr](https://eprint.iacr.org/2019/037), [SoK sobre distinguidores neurais](https://eprint.iacr.org/2024/1300.pdf), [Window Heuristic](https://eprint.iacr.org/2024/1743), [trilho longo](https://eprint.iacr.org/2016/984), [Sparkle](https://orbilu.uni.lu/bitstream/10993/41993/1/main.pdf), [cascatas](https://eprint.iacr.org/2009/093), [ataques de partição](https://eprint.iacr.org/2020/1491), [OWASP](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), [honey encryption](https://eprint.iacr.org/2014/155).

## 4. Pós-quântico

- **NIST IR 8547, versão final (outubro de 2026):** os algoritmos de chave pública de hoje (RSA,
  curvas elípticas) ficam desaconselhados depois de 2030 e proibidos depois de 2035. O ML-KEM-768
  passa a ser a escolha por omissão. (Lido em resumos; o documento está no NIST.)
- **OpenPGP:**
  - a RFC 9980 define o ML-KEM-768+X25519, que também pode ir em subchaves v4;
  - o GnuPG segue o LibrePGP e o seu Kyber não é compatível com a RFC. Segundo a LWN, em maio de
    2026, foi a segunda rutura;
  - a PGPainless 2.0 já tem as chaves v6.
- **Para o PGP da app:** pôr pós-quântico no PGP é mexer no PGP, e o pedido foi não mexer. Além
  disso, hoje obrigaria a escolher um dos lados da rutura. **Esperar.**
- **Para a conversa privada:**
  - a raiz sai do código, que é simétrico: um computador quântico não o parte, se o código for
    forte;
  - as trocas X25519 dão a cura, mas não resistem a um computador quântico;
  - quem gravar hoje e tiver um computador quântico amanhã precisa, além disso, do código;
  - pôr ML-KEM custaria mais de 1 KB por mensagem: o Signal parte-o em pedaços (SPQR), e num poema
    isso seriam milhares de palavras;
  - **não fazer**, e escrevê-lo no modelo de ameaça.

Fontes: [RFC 9980 / draft-ietf-openpgp-pqc](https://datatracker.ietf.org/doc/html/draft-ietf-openpgp-pqc), [NIST IR 8547](https://nvlpubs.nist.gov/nistpubs/ir/2026/NIST.IR.8547.pdf), [GnuPG e o OpenPGP](https://www.openpgp.org/about/gnupg/), [PGPainless 2.0](https://pgpainless.readthedocs.io/en/latest/pgpainless-core/migration_2.0.html), [SPQR](https://signal.org/blog/spqr/).

## 5. A conversa privada contra os ataques de 2026

Cheval, Jacomme e Richards (Oxford e Inria, IEEE S&P 2026) provaram com o ProVerif o sigilo para
trás e a cura do Double Ratchet inteiro, com mensagens saltadas. Encontraram três ataques ao sigilo
para trás:

| Ataque | O que era | Na conversa privada | Teste |
|---|---|---|---|
| Corrente vazia (na especificação) | Quem começa ainda não tem corrente de receção. Se a implementação tirar chaves de um valor vazio, quem escrever com essa chave conhecida passa pelo outro. A especificação passou a exigir que isto falhe | Sem corrente, a app recusa (`advance` falha com "sem corrente") | `theEmptyChainAttackIsRefused` |
| Estado fraco (libsignal) | Uma mensagem com o cabeçalho de um começo novo, mas que só abria com a sessão antiga, deixava guardada a sessão nova, com a chave de médio prazo que devia ter sido apagada | Um começo novo só fica se a mensagem abrir com ele, e o estado guardado nunca leva as chaves iniciais | `aHalfBuiltConversationIsNeverKept` |
| Repetição com a chave escrita de outra maneira (libsignal) | O X25519 ignora o bit mais alto da chave pública, por isso a mesma chave tem duas escritas com o mesmo segredo. O filtro de repetidas comparava os bytes, e a primeira mensagem voltava a abrir | O cabeçalho inteiro, com a chave tal como vem escrita, é autenticado pelo Poly1305. A escrita trocada não abre | `aReplayWithTheKeyWrittenDifferentlyIsRefused` |

- Cada teste novo foi confirmado por mutação: com a defesa tirada, o teste falha (ver
  `AUDITORIA.md`).
- **Uma recomendação da especificação que a app ainda não segue:** apagar as chaves saltadas ao fim
  de algum tempo.
  - Hoje a app guarda até 200, sem prazo.
  - Quem atrasar uma mensagem de propósito e depois apreender o telemóvel encontra a chave lá.
  - Passa a ponto pequeno do plano; falta decidir o prazo.
- **O limite que continua:**
  - a chave inicial sai do código, e o código fica no telemóvel;
  - quem copiar o telemóvel lê as primeiras mensagens de cada conversa, até à primeira resposta;
  - o ponto 6 reduz isto.

Fontes: [diapositivos de Cheval, Jacomme e Richards (junho de 2026)](https://bblanche.gitlabpages.inria.fr/proverif//25years/Jessica.pdf), [artigo](https://eprint.iacr.org/2026/727), [especificação do Double Ratchet](https://signal.org/docs/specifications/doubleratchet/), [análise de 2017 (Cohn-Gordon e outros)](https://eprint.iacr.org/2016/1013).

## 6. Ponto 6 repensado: começar sem assinar

- **A ideia antiga** (`IDEIAS.md`): assinar a troca do começo com a chave PGP.
- **O que a pesquisa mostrou:**
  - O X3DH do Signal autentica com trocas Diffie-Hellman, sem assinaturas. Por isso é negável:
    qualquer dos dois podia ter calculado tudo, e ninguém prova a um terceiro quem escreveu.
  - O PQXDH perdeu parte disto por causa de uma assinatura (PETS 2024).
  - Uma assinatura PGP no começo seria uma prova de autoria que fica para sempre.
- **A proposta:** o padrão Noise KKpsk0, analisado formalmente (Girol e outros, USENIX 2020; Noise
  Explorer).
  - O padrão serve para quando as duas pessoas já conhecem as chaves estáticas uma da outra e
    partilham um segredo.
  - Neste caso, as chaves estáticas são as subchaves de encriptação cv25519 do PGP, e o segredo é o
    código.
  - A primeira mensagem junta três coisas:
    - uma troca da chave efémera com a subchave do outro;
    - uma troca da minha subchave com a dele;
    - o código.
- **O que se ganha:**
  - só quem tem a chave privada PGP do contacto lê o começo;
  - só quem tem a minha o pode ter escrito;
  - nada disto prova nada a um terceiro;
  - quem só souber o código já não lê nem se faz passar.
- **O que custa:**
  - pede a palavra-passe PGP dos dois lados, na primeira mensagem de cada conversa;
  - só funciona com chaves Curve25519;
  - é a versão 2 do formato da conversa, e a versão 1 continua a abrir;
  - **precisa do teu OK no desenho.** Usa as chaves PGP, mas não mexe no PGP.

Fontes: [negabilidade do X3DH](https://eprint.iacr.org/2021/642), [PQXDH e negabilidade](https://petsymposium.org/popets/2024/popets-2024-0148.pdf), [Noise, análise espectral](https://www.usenix.org/conference/usenixsecurity20/presentation/girol), [Noise Explorer](https://www.wireguard.com/papers/kobeissi-bhargavan-noise-explorer-2018.pdf).

## 7. Android

- **Spyware que lê o ecrã:** o Sturnus (novembro de 2025) lê o Signal, o WhatsApp e o Telegram pelo
  serviço de acessibilidade, depois de decifrados, e grava o que se escreve.
- **O que a app já faz contra isto** (confirmado no código):
  - marca as janelas como sensíveis para a acessibilidade (Android 14+), por isso só as ferramentas
    de acessibilidade a sério as leem;
  - FLAG_SECURE;
  - esconde as janelas de outras apps por cima dela;
  - pede um teclado sem aprendizagem;
  - marca a área de transferência como sensível;
  - não faz backup.
- **O teclado:** o pedido de "sem aprendizagem" é um pedido, não uma garantia, e alguns teclados
  ignoram-no. O conselho continua: um teclado sem acesso à rede.
- **Análise forense:** as fugas da Cellebrite (2024 e 2025) mostram extração em Pixels com Android
  normal, com o telemóvel desbloqueado, bloqueado ou acabado de ligar. O GrapheneOS resiste. (Lido
  em fontes secundárias.)
  - Conselho para quem corre mais risco: GrapheneOS, e desligar o telemóvel antes de o largar.
    Desligado, as chaves não estão na memória.
- **Modo de Proteção Avançada** (Android 16, API 36): uma app pode saber se está ligado e endurecer
  quando está. Pede uma permissão nova, por isso fica anotado e não se faz já.

Fontes: [Sturnus](https://www.threatfabric.com/blogs/sturnus-banking-trojan-bypassing-whatsapp-telegram-and-signal), [teclado sem aprendizagem (Briar)](https://code.briarproject.org/briar/briar/-/merge_requests/1783), [área de transferência](https://developer.android.com/privacy-and-security/risks/secure-clipboard-handling), [Cellebrite e GrapheneOS](https://discuss.privacyguides.net/t/updated-cellebrite-google-pixel-matrix-leak-february-2025/25911), [Modo de Proteção Avançada](https://developer.android.com/privacy-and-security/advanced-protection-mode).

## 8. Qualidade e cadeia de fornecimento

| Tema | O mundo | Aqui |
|---|---|---|
| BouncyCastle | A 1.87 (11 de novembro de 2026) é a última e corrige 12 CVEs. A 1.84 corrigiu o CVE-2026-3505 (blocos AEAD do PGP sem limite), e a 1.85 mais 32 | Usa a 1.87. Nada a fazer |
| PGPainless | O CVE-2026-76088 (pacotes comprimidos dentro de pacotes comprimidos, sem limite) foi corrigido na 1.7.8 e na 2.0.4. Já há uma 2.0.5, com chaves v6 | Usa a 1.7.8, que tem a correção. Passar à 2.0 é mexer no PGP: não se faz |
| Verificação das dependências | O Gradle verifica somas e assinaturas (`verification-metadata.xml`) | Já existe |
| Fuzzing guiado por cobertura | O Jazzer (JUnit 5, Kotlin) descobre caminhos que o fuzzing aleatório não vê | Hoje o fuzzing é aleatório. Os leitores (poema, selos, Moldura, conversa, backup) ganhavam com o Jazzer. Ideia |
| Vetores Wycheproof (C2SP) | Casos difíceis para ChaCha20-Poly1305, X25519 e HKDF | A BouncyCastle já é testada com eles; o ganho aqui seria pequeno |
| Verificação formal | O Double Ratchet tem modelos ProVerif publicados (2026) | Modelar a conversa privada no ProVerif, com a Quinas como cifra ideal, é a revisão de fora mais barata do protocolo. Junta-se ao ponto 8 |
| Rotação da chave de assinatura (APK v3) | Troca-se de chave com prova, mas só tendo a antiga | Não salva uma chave perdida: guardar a chave continua a ser o essencial |

Fontes: [BouncyCastle](https://www.bouncycastle.org), [1.84](https://www.bouncycastle.org/resources/new-releases-bouncy-castle-java-1-84-and-bouncy-castle-java-lts-2-73-11/), [CVE-2026-76088](https://app.opencve.io/cve/CVE-2026-76088), [verificação no Gradle](https://docs.gradle.org/current/userguide/dependency_verification.html), [Jazzer](https://github.com/CodeIntelligenceTesting/jazzer), [Wycheproof](https://github.com/C2SP/wycheproof), [rotação APK v3](https://source.android.com/docs/security/features/apksigning/v3).

## 9. Ideias vistas e não seguidas (por agora)

- **PAKE para combinar o código à distância** (como o Magic Wormhole, com SPAKE2 ou CPace):
  - com um código curto, cada tentativa de quem ataca vê-se, e só tem uma por troca (no Magic
    Wormhole, 1 em 65 536);
  - aqui o código combina-se em pessoa, por isso não faz falta;
  - se um dia se quiser combinar por telefone, é esta a forma certa, com duas mensagens disfarçadas;
  - a BouncyCastle não traz CPace pronto.
- **Chaves de uso único entregues por QR**, como os "one-time prekeys" do Signal: davam sigilo para
  trás à primeira mensagem, mas é muita mecânica para o que ganha. O ponto 6 cobre a maior parte.
- **Rodar o código** (trocá-lo por um derivado depois de cada conversa começada): dava sigilo para
  trás ao próprio código, mas os dois lados dessincronizam-se ao primeiro backup restaurado.

Fontes: [ataques ao Magic Wormhole](https://sources.debian.org/src/magic-wormhole/0.18.0-1/docs/attacks.rst), [SPAKE2, RFC 9382](https://www.rfc-editor.org/rfc/rfc9382.html).
