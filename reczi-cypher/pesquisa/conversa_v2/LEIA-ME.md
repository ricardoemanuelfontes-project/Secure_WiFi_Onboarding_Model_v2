# Provas da conversa privada v2 (1.9): o defeito ANTES da correção

Regra da casa: um achado só entra com um teste que prove o defeito ANTES da correção. Esta pasta
guarda essa prova para os pontos 6 e 12 do plano (IDEIAS.md), tal como saiu, sem edição à mão.

## O que se provou na 1.8 (código sem alterações, commit d6b0561)

`ConversaV2Test-na-1.8.kt` tem três funções de teste que descrevem ATAQUES ou faltas. Correram na
1.8 sem alterações e PASSARAM, ou seja, na 1.8 os ataques funcionam:

| Função de teste | O que mostra na 1.8 |
|---|---|
| `v1_whoKnowsOnlyTheCodeReadsTheStart` | quem só sabe o código combinado lê o começo de uma conversa |
| `v1_whoKnowsOnlyTheCodePosesAsAna` | quem só sabe o código escreve um começo que abre como sendo da Ana |
| `v1_skippedKeysAreKeptWithNoDate` | as chaves de mensagens saltadas ficam guardadas sem data (para sempre) |

O resultado é `antes-1.8-d6b0561.xml` (JUnit, 2026-12-22T13:48:47Z: 3 funções de teste, 0 falhas).

Para repetir:

```
git worktree add --detach /caminho/wt-18 d6b0561
cp ConversaV2Test-na-1.8.kt /caminho/wt-18/reczi-cypher/core/src/test/kotlin/app/reczi/pgp/core/ConversaV2Test.kt
cd /caminho/wt-18/reczi-cypher/core && gradle --offline test --tests 'app.reczi.pgp.core.ConversaV2Test'
```

Na 1.9, os dois primeiros ataques continuam a funcionar nas conversas da versão 1 (é o formato da
1.8, que tem de abrir para sempre) e deixam de funcionar na versão 2: ver `ConversaV2Test.kt`
(`v2_whoKnowsOnlyTheCodeCannotReadTheStart`, `v2_whoKnowsOnlyTheCodeCannotPoseAsAna`), cada um com
um controlo positivo e um controlo negativo (mutação) registado em AUDITORIA.md.

## Um estado verdadeiro da 1.8

`estado-1.8.txt` foi escrito por `GerarEstado18.kt`, no mesmo worktree da 1.8 (aleatoriedade fixa,
semente 18; código de teste "código de teste"; contacto "B" x 40): um estado com duas chaves
saltadas e as duas mensagens que elas abrem. `ConversaV2Test.kt` usa estes bytes (ESTADO_18, M1_18,
M2_18) para provar que a 1.9 lê os estados da 1.8 e que as chaves saltadas deles passam a ter 7 dias
a contar da primeira leitura (e não da última, defeito encontrado ao reler a correção).

## O que isto NÃO prova

- Não prova que a versão 2 é segura em geral: só que estes ataques concretos funcionavam na 1.8 e
  deixam de funcionar na versão 2. A versão 2 ainda não teve verificação formal (ProVerif) nem
  revisão às cegas (ponto 8 do plano).
- Não prova a data: o carimbo do XML é o do relógio da máquina que o gerou.

## Proveniência

- Decidiu: o dono do projeto (ponto 6 "negável", ponto 12 "7 dias", a 2026-12-22).
- Escreveu: Claude (Anthropic), numa sessão do Claude Code; nada foi editado à mão depois de gerado.
- SHA-256 dos ficheiros (calculados por script ao escrever este ficheiro):

```
977e7ced1e1c2a0518736a3442d64570841447c0c95ae0948b6b55e69e6f0474  antes-1.8-d6b0561.xml
301123b528f5c087d3a3c6378aa142e2c264fa380a14cdcf33636c5895b660c0  estado-1.8.txt
a161f6072acb65cc6dbc43adbce3f9dd748fa433be8a457f0c43932c9dbbad8f  GerarEstado18.kt
94f7044a74dca5dcdbd90aeca2837e70e98c0bf120fc9d8da75f92aa8f8cd5f5  ConversaV2Test-na-1.8.kt
```
