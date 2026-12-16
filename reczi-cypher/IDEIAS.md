# Ideias para o Reczi cypher

Ideias discutidas. As 6 e 7 foram feitas na 1.6; as outras ficam aqui para decidir mais tarde. O que já está decidido
e feito está no `README.md`; os limites e o que está em aberto, no `THREAT_MODEL.md`.

## Ordem proposta

1. Detetor estatístico do disfarce (medir antes de mexer).
2. Modo "só código", com a chave trocada por QR em pessoa.
3. Chaves rotativas (sigilo futuro), por cima do modo "só código".
4. Menu de email.
5. Formatos de disfarce mais ricos, guiados pelo detetor.
6. Mensagens mais curtas: feito na 1.6.
7. Disfarce em forma de conversa, com respostas que seguem o fio: feito na 1.6.

## 1. Detetor estatístico do disfarce

O que mais incomoda no disfarce: não engana uma análise estatística feita de propósito (vocabulário
fixo, frases do mesmo molde, palavras distribuídas de forma demasiado uniforme).

- Construir um classificador que tente distinguir os textos disfarçados de texto português verdadeiro.
- Passa a ser a régua: "não engana a estatística" vira um número, e cada formato novo tem de o baixar.
- Primeiro a régua, depois a correção.

## 2. Modo "só código" (sem PGP), como opção

Não tirar o PGP: pô-lo ao lado, como opção para conversas a dois.

- Ganho principal: mensagens 4 vezes mais curtas do que no modo compacto. Medido na 1.6
  (`pesquisa/TAMANHO.md`): uma mensagem curta tem hoje 159 a 374 bytes disfarçada, e ficaria com uns
  40 (nonce, texto, etiqueta de 16 bytes). Menos texto é menos prova estatística.
- Sabe-se que veio do outro, porque só os dois têm a chave. Não há assinatura que prove a terceiros
  quem escreveu (negação plausível).
- Para ser seguro:
  - chave aleatória trocada por QR em pessoa (ou uma frase de 7 palavras gerada pela app), nunca uma
    frase inventada pelas pessoas;
  - etiqueta de integridade completa (ChaCha20-Poly1305, 16 bytes), não os 4 bytes de hoje, que só
    chegam porque o PGP por baixo garante a integridade;
  - proteger a chave guardada (PIN da app ou palavra-passe), para quem apanhar o telemóvel aberto não
    ler as mensagens dos dois sentidos;
  - formato novo, sem mexer nos que já existem;
  - dizer na app e no modelo de ameaça: "Sem PGP: mais curto, depende só do código".
- O PGP fica para o que só ele dá: assinaturas, grupos, ficheiros, email, compatibilidade com o
  GnuPG, não precisar de combinar um segredo antes.

## 3. Chaves rotativas (sigilo futuro)

- Rodar **chaves**, não algoritmos: uma chave nova por mensagem e a anterior apagada, como no Signal.
- Ganho: quem apanhar o telemóvel amanhã não lê as mensagens de ontem. Hoje é uma limitação
  escrita no modelo de ameaça (o OpenPGP não tem sigilo futuro).
- Encaixa naturalmente no modo "só código".
- Rodar algoritmos não ajuda: mais código, mais sítios para errar, e nenhuma mudança no texto do
  disfarce.

## 4. Menu de email

Objetivo: enviar e ler emails cifrados e assinados (por exemplo com um CERT) a partir do telemóvel,
sem precisar do PC.

- **Dá para fazer:**
  - enviar cifrado e assinado: PGP no corpo e também em anexo .asc, com aviso de que o assunto vai
    às claras;
  - enviar só assinado de forma robusta: texto e assinatura em anexo (no corpo, as apps de email
    podem mudar as linhas e estragar a assinatura);
  - abrir anexos "encrypted.asc" de PGP/MIME e mostrar o texto e os anexos que vêm lá dentro.
- **Difícil:** enviar PGP/MIME "a sério". As apps de email do Android não deixam outra app montá-lo,
  e o Reczi não tem Internet, de propósito.
- **Antes de começar:** ver como o CERT assina os emails dele. Anexo "signature.asc" é PGP/MIME;
  "BEGIN PGP SIGNED MESSAGE" no texto é inline.

## 5. Formatos de disfarce mais ricos

- Mais moldes de frase e vocabulário maior.
- Palavras com frequências próximas do português real, em vez de todas igualmente prováveis (custa
  algum tamanho, mas o texto fica mais natural).
- Cada formato novo é medido com o detetor do ponto 1.
- Limite honesto: contra um especialista dedicado, texto gerado por moldes nunca fica indetetável. O
  objetivo é passar despercebido em escala (filtros, varrimentos automáticos).

## 6. Mensagens mais curtas (feito na 1.6)

O estudo completo está em `pesquisa/TAMANHO.md`. Em resumo:

- **Cortado:** a Moldura tira os 16 bytes fixos de cada cópia escondida da chave de sessão e o
  cabeçalho do pacote de dados, e repõe-nos do outro lado byte a byte. O nonce passou de 16 para 12
  bytes. Numa mensagem curta, de 404 para 366 bytes (normal) e de 181 para 159 (compacta).
- **Não cortado:** a etiqueta de 4 bytes (é o que recusa alterações antes do PGP), o nonce abaixo de
  12 bytes (o risco de repetição cresce depressa), e tudo o que é PGP por dentro.
- **Comprimir não ajuda:** numa mensagem curta, quase tudo são chaves e assinatura, que são
  aleatórias. Um dicionário próprio só ganharia nos 12 bytes do texto.
- **Codificação mais densa:** fica para o ponto 5. Mais bits por palavra querem dizer frases menos
  naturais.
- O que ainda encurtaria muito é o modo "só código" (ponto 2), que fica para decidires.

## 7. Disfarce em forma de conversa (feito na 1.6)

Formato "conversa": novidades, perguntas, convites e pedidos, a acabar numa pergunta, num convite,
num pedido ou numa notícia, sorteados por igual. Ao carregar em "Responder", a app lê o tipo da
última frase da mensagem recebida, e a resposta disfarçada começa por uma frase que lhe responde (a
um convite, sim ou não; a uma pergunta, uma resposta). Nada fica guardado: o fio está no próprio
texto.

- Custo: uma mensagem curta dá à volta de 230 frases curtas (102 no modo compacto), cerca de 22
  caracteres por byte, a meio da tabela dos formatos.
- Atacado na bateria da 1.6 (`Ataques16Test`, ver `AUDITORIA.md`): alterações recusadas, fins
  equilibrados, o "Responder" só para quem tem o código.
- Falta: medir a conversa com o detetor do ponto 1, que ainda não existe. A bateria só mediu o
  observador que conhece a app e as listas, e esse reconhece-a sempre.

## Testes de ataque a juntar

- O detetor estatístico (ponto 1).
- Fuzzing do email, se esse menu avançar (anexos e MIME maliciosos).
- Mutação de cada defesa nova: tirar a defesa tem de fazer falhar o teste certo. Feito para as
  defesas da 1.6 (11 de 11 apanhadas, 7 no núcleo e 4 na app, ver `AUDITORIA.md`); continua a ser a
  regra para as próximas.
- Teste num telemóvel real com Android 15 (o cofre "só desbloqueado" só foi testado no computador).

## Fica de fora, de propósito

- **Trocar o PGP por uma cifra própria.** O PGP e o email ficam como estão. A cifra própria
  existe (Quinas, 1.5, ver `CIFRA_QUINAS.md`), mas só como camada a mais no disfarce com
  código secreto, por dentro do ChaCha20: nunca sozinha.
