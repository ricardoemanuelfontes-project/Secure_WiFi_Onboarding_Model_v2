# Ideias para o Reczi cypher

Ideias discutidas, ainda nenhuma feita. Ficam aqui para decidir mais tarde. O que já está decidido
e feito está no `README.md`; os limites e o que está em aberto, no `THREAT_MODEL.md`.

## Ordem proposta

1. Detetor estatístico do disfarce (medir antes de mexer).
2. Modo "só código", com a chave trocada por QR em pessoa.
3. Chaves rotativas (sigilo futuro), por cima do modo "só código".
4. Menu de email.
5. Formatos de disfarce mais ricos, guiados pelo detetor.

## 1. Detetor estatístico do disfarce

O que mais incomoda no disfarce: não engana uma análise estatística feita de propósito (vocabulário
fixo, frases do mesmo molde, palavras distribuídas de forma demasiado uniforme).

- Construir um classificador que tente distinguir os textos disfarçados de texto português verdadeiro.
- Passa a ser a régua: "não engana a estatística" vira um número, e cada formato novo tem de o baixar.
- Primeiro a régua, depois a correção.

## 2. Modo "só código" (sem PGP), como opção

Não tirar o PGP: pô-lo ao lado, como opção para conversas a dois.

- Ganho principal: mensagens 3 a 5 vezes mais curtas (uma mensagem curta passa de 200 a 420 bytes
  para 60 a 80). Menos texto é menos prova estatística.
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

## Testes de ataque a juntar

- O detetor estatístico (ponto 1).
- Fuzzing do email, se esse menu avançar (anexos e MIME maliciosos).
- Mutação de cada defesa nova: tirar a defesa tem de fazer falhar o teste certo.
- Teste num telemóvel real com Android 15 (o cofre "só desbloqueado" só foi testado no computador).

## Fica de fora, de propósito

- **Uma cifra própria da app.** Uma cifra nova não vale nada até ser atacada durante anos por muita
  gente; o segredo tem de estar na chave, não no método (princípio de Kerckhoffs). Destruiria a
  compatibilidade com o GnuPG e a confiança que o resto da app constrói. Inventa-se na forma, na
  experiência de utilização e na combinação, nunca na matemática da cifra.
