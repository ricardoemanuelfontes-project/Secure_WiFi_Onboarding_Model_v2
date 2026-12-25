set -u
# Ponto 7, fase 2: as amostras do poema v6 e as corridas do detetor (--fortes --normal-demais).
# As amostras E0 e E2 são as da fase 1 (corrida1.sh a corrida5.sh).
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
PY="nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I"
R=/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa
DET=$R/detetor/detetor.py
EXP=$R/poema_contexto/exp.py
V6="--modo ctx --alfa 0.0 --lambda 0.05 --mu 20 --beta 0.6 --moldes v6"

# E3 (a primeira lista de moldes v6, 361) e E3b (moldes aparados, 325, e o artigo a cair antes do plural) foram
# gerados com este comando, com o moldes_v6.py de cada momento. A lista da E3 não ficou guardada.
# $PY $EXP amostras div e3-v6.txt $V6 > e3-v6.log 2>&1
# $PY $EXP amostras div e3b-v6.txt $V6 > e3b-v6.log 2>&1

# E3c: a E3b com o desempate fixo no verso.py. É a que o exportar_v6.py passou para a app.
$PY $EXP amostras div e3c-v6.txt $V6 > e3c-v6.log 2>&1; echo "EXIT $?" >> e3c-v6.log
# A mesma, com outra semente de hash (sem -I, que ignora o PYTHONHASHSEED): os primeiros 20 poemas têm de sair iguais.
PYTHONHASHSEED=7 nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python $EXP amostras div e3c-v6-h7.txt $V6 --n 20 > e3c-v6-h7.log 2>&1; echo "EXIT $?" >> e3c-v6-h7.log

# Detetor. As corridas de E0 a E3b usaram --listas cancioneiro (as listas da v5); as da E3c não (ficaram as do
# Poem.kt). O adversário "listas" não entra nas tabelas da fase 2: nenhuma das duas listas é a da v6.
$PY $DET div/corpus-H2.jsonl e0.txt --nome "E0: o poema da 1.8" --json det-H2-e0-nd.json --listas cancioneiro --fortes --normal-demais > det-H2-e0-nd.log 2>&1; echo "EXIT $?" >> det-H2-e0-nd.log
$PY $DET div/corpus-H2.jsonl e2-a0.0.txt --nome "E2: contexto, alfa 0" --json det-H2-e2-a0.0-nd.json --listas cancioneiro --fortes --normal-demais > det-H2-e2-a0.0-nd.log 2>&1; echo "EXIT $?" >> det-H2-e2-a0.0-nd.log
$PY $DET div/corpus-H1.jsonl e2-a0.0.txt --nome "E2 alfa 0, adversário em H1" --json det-H1-e2-a0.0-nd.json --listas cancioneiro --fortes --normal-demais > det-H1-e2-a0.0-nd.log 2>&1; echo "EXIT $?" >> det-H1-e2-a0.0-nd.log
$PY $DET div/corpus-H2.jsonl e3-v6.txt --nome "E3: contexto, alfa 0, moldes v6" --json det-H2-e3-v6-nd.json --listas cancioneiro --fortes --normal-demais > det-H2-e3-v6-nd.log 2>&1; echo "EXIT $?" >> det-H2-e3-v6-nd.log
$PY $DET div/corpus-H2.jsonl e3b-v6.txt --nome "E3b: moldes v6 aparados, artigo cai no plural" --json det-H2-e3b-v6-nd.json --listas cancioneiro --fortes --normal-demais > det-H2-e3b-v6-nd.log 2>&1; echo "EXIT $?" >> det-H2-e3b-v6-nd.log
$PY $DET div/corpus-H1.jsonl e3b-v6.txt --nome "E3b moldes v6, adversário em H1" --json det-H1-e3b-v6-nd.json --listas cancioneiro --fortes --normal-demais > det-H1-e3b-v6-nd.log 2>&1; echo "EXIT $?" >> det-H1-e3b-v6-nd.log
$PY $DET div/corpus-H2.jsonl e3c-v6.txt --nome "E3c: poema v6 (o da app)" --json det-H2-e3c-v6-nd.json --fortes --normal-demais > det-H2-e3c-v6-nd.log 2>&1; echo "EXIT $?" >> det-H2-e3c-v6-nd.log
$PY $DET div/corpus-H1.jsonl e3c-v6.txt --nome "E3c: poema v6 (o da app), adversário com H1" --json det-H1-e3c-v6-nd.json --fortes --normal-demais > det-H1-e3c-v6-nd.log 2>&1; echo "EXIT $?" >> det-H1-e3c-v6-nd.log
$PY $DET /tmp/claude-0/s/797814338253/scratchpad/corpus/corpus.jsonl e3c-v6.txt --nome "E3c: poema v6 (o da app), corpus inteiro" --json det-todo-e3c-v6-nd.json --fortes --normal-demais > det-todo-e3c-v6-nd.log 2>&1; echo "EXIT $?" >> det-todo-e3c-v6-nd.log

# Análises (o RELATORIO.md, fase 2).
A=$R/poema_contexto/resultados
$PY $R/poema_contexto/decomp.py div/corpus-H2.jsonl e0.txt e2-a0.0.txt e3c-v6.txt > $A/decomp-fase2.log 2>&1; echo "EXIT $?" >> $A/decomp-fase2.log
for f in e0.txt e2-a0.0.txt e3c-v6.txt; do echo "== $f"; $PY $R/poema_contexto/pequenas.py div/corpus-H2.jsonl $f; done > $A/pequenas-fase2.log 2>&1
$PY $R/poema_contexto/raras.py > $A/raras-fase2.log 2>&1
echo FIM > corrida6.fim
