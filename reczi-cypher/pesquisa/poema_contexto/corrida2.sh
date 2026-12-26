set -u
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
PY="nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I"
DET=/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py
$PY $DET div/corpus-H2.jsonl e1.txt --nome "E1 poesia" --json det-H2-e1-fortes.json --listas cancioneiro --fortes > det-H2-e1-fortes.log 2>&1; echo "EXIT $?" >> det-H2-e1-fortes.log
$PY exp.py amostras div e0b.txt --modo wordfreq --alfa 0.6 > e0b.log 2>&1; echo "EXIT $?" >> e0b.log
$PY exp.py amostras div e1b.txt --modo poesia --alfa 0.6 --lambda 0.05 > e1b.log 2>&1; echo "EXIT $?" >> e1b.log
cmp e0.txt e0b.txt && echo "e0 igual" >> corrida2.log || echo "e0 DIFERENTE" >> corrida2.log
cmp e1.txt e1b.txt && echo "e1 igual" >> corrida2.log || echo "e1 DIFERENTE" >> corrida2.log
$PY exp.py amostras div e2.txt --modo ctx --alfa 0.6 --lambda 0.05 --mu 20 --beta 0.6 > e2.log 2>&1; echo "EXIT $?" >> e2.log
$PY $DET div/corpus-H2.jsonl e2.txt --nome "E2 contexto mu=20 beta=0.6" --json det-H2-e2-fortes.json --listas cancioneiro --fortes > det-H2-e2-fortes.log 2>&1; echo "EXIT $?" >> det-H2-e2-fortes.log
echo FIM >> corrida2.log
