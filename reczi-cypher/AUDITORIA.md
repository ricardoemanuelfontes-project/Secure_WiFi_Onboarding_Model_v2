# Auditoria de segurança (dezembro de 2026)

Ataques conhecidos contra o Reczi cypher 1.5.0. Os ataques ao core são executáveis em
`core/src/test/kotlin/app/reczi/pgp/core/AuditoriaTest.kt`: o teste não falha, escreve "VULN", "OK"
ou "INFO" para cada caso (em `/tmp/reczi-auditoria*.txt`). Como demora uns 8 minutos, só corre
quando pedida: `gradle test -Pauditoria=1`. Os números abaixo saem dessas corridas. A app Android foi revista no
código (não havia SDK do Android neste ambiente para a correr).

## Achados

| # | Gravidade | Onde | O quê | Prova |
|---|---|---|---|---|
| 1 | Média | `Pgp.openPasswordBackup` | Devolve os dados tal como vieram quando a PGPainless não os reconhece como OpenPGP cifrado: "abre" com a palavra-passe errada, e "abre" um texto qualquer. Acontece com backups no formato AEAD novo (SKESKv6 + SEIPDv2), que a PGPainless 1.7.8 não suporta. Não revela segredos, porque o resultado depois não passa como chave, mas quebra a regra "ou decifra, ou recusa". O `decrypt` normal está protegido, porque confirma `isEncrypted`. | `AuditoriaTest.quintaRonda` |
| 2 | Baixa (DoS) | `Pgp.extractPublicKeys` | O regex `BEGIN.*?END` é quadrático com muitos BEGIN sem END: 144 KB demoram 1,7 s e 578 KB demoram 29 s. O texto pode chegar partilhado por qualquer app (EXTRA_TEXT, sem limite de tamanho) ou colado. | `AuditoriaTest.segundaRonda` |
| 3 | Baixa (DoS) | `MainActivity.handleShare`, colar | Não há limite para o texto partilhado ou colado: vai inteiro para `vault.reveal`, para o campo de texto e para a importação. 4 MB custam cerca de 1 s em `reveal`, mas juntam-se ao achado 2. | revisão de código |
| 4 | Baixa (UX) | `Pgp.consume` | Uma mensagem só assinada (não encriptada), dada a desencriptar, dá "Palavra-passe errada" em vez de "não está encriptada". | `AuditoriaTest.auditoria` |
| 5 | Informativa | dependências | O BouncyCastle 1.82 tem CVEs de 2026: CVE-2026-3505, -12817, -59640, -59643, -59648, -59649 e -85515. Os que testei não são alcançáveis pela app: os cortes de mensagens são recusados, o AEAD/PKESKv6 não é suportado, o Argon2 é recusado, o atributo gigante não esgota a memória, e o SHA-1 é rejeitado. Mesmo assim, convém subir para o 1.87. | `AuditoriaTest` com `-Pbc=1.87` |
| 6 | Conhecida | diálogos | Nos diálogos de confirmação, a proteção contra toques por cima só existe no Android 12+ (as sobreposições são escondidas). No 8–11 não há `guard()`. Já estava em THREAT_MODEL §6. | revisão de código |

## Ataques que falharam (comportamento correto)

| Ataque | Resultado |
|---|---|
| Mensagem cortada no fim (CVE-2026-85515), 847 cortes em mensagens de 150 B e de 300 KB | todos recusados |
| SED sem MDC (a base do EFAIL) | recusado |
| AEAD/OCB (SEIPDv2) para chave v4 | não suportado ("Version 6 PKESKs are not yet supported"): a superfície está fechada |
| Bomba de compressão (200 MB de zeros) | recusada em 1,1 s (limite de 4 MB) |
| Compressão aninhada 300 níveis | recusada |
| Assinatura de um impostor com o mesmo nome | "assinante desconhecido" |
| Assinatura transplantada para outro texto | "inválida" |
| Assinatura com SHA-1 | "rejeitada" |
| Literal extra depois da assinatura | recusado |
| Texto assinado em claro: texto acrescentado depois, ou segundo bloco | mostra só o texto assinado |
| Texto assinado em claro: texto injetado no cabeçalho ou antes do texto | recusado |
| Atributo de utilizador com 2 GB declarados (CVE-2026-59649) | descartado, sem esgotar a memória |
| 20 000 certificações repetidas | limpa em 141 ms |
| Contacto RSA-1024 | recusado ao importar |
| KO (Key Overwriting): parte pública da subchave trocada | não assina |
| Argon2 a pedir 2 TB (CVE-2026-59648) | recusado em 12 ms |
| Backup completo: nomes com `../` ou trocados | não há travessia de pastas: cada nome tem de bater com a impressão digital, e o cofre usa nomes de ficheiro aleatórios |
| QR: 40 partes forjadas | montam, e a seguir passam pela validação normal das chaves |
| Texto colado de 4 MB (palavras ou base64) em `reveal` | 0,8 a 1 s, sem falhar |

## App Android (revisão de código)

Está certo:

- sem Internet;
- só recebe texto partilhado (sem EXTRA_STREAM, por isso não há roubo de ficheiros por `content://`);
- `taskAffinity=""` (contra o StrandHogg);
- sem backup do Android;
- FLAG_SECURE e sobreposições escondidas, também nos diálogos;
- teclado sem aprendizagem e autofill excluído;
- área de transferência marcada como sensível e limpa sozinha;
- sem `Log`;
- o ficheiro decifrado é apagado se a decifra falhar;
- PIN com scrypt e esperas que crescem, contadas pelo tempo desde o arranque, por isso mudar o relógio não as encurta;
- arranque que falha fechado.

## Correções propostas (não feitas)

1. `openPasswordBackup`: exigir `metadata.isEncrypted` e que tenha sido aberto com a palavra-passe; caso contrário, "não é um backup cifrado que eu saiba abrir".
2. `extractPublicKeys`: procurar com `indexOf` (linear), em vez do regex.
3. Limite de tamanho (por exemplo 4 MB) para o texto partilhado e o colado.
4. Mensagem certa para "só assinada".
5. Subir o BouncyCastle para 1.87 (forçado por cima da PGPainless 1.7.8). Já testado: com
   `gradle test -Pbc=1.87` a suíte toda do core passa (104 testes, 0 falhas).
6. `guard()` nos diálogos de confirmação.
