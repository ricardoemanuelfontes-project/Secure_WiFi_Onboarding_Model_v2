set -u
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
PY="nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I"
DET=/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py
$PY exp.py amostras div e2-a0.0-mu60.txt --modo ctx --alfa 0.0 --lambda 0.05 --mu 60 --beta 0.6 > e2-a0.0-mu60.log 2>&1; echo "EXIT $?" >> e2-a0.0-mu60.log
$PY $DET div/corpus-H2.jsonl e2-a0.0-mu60.txt --nome "E2 contexto alfa=0 mu=60 beta=0.6" --json det-H2-e2-a0.0-mu60.json --listas cancioneiro --fortes > det-H2-e2-a0.0-mu60.log 2>&1; echo "EXIT $?" >> det-H2-e2-a0.0-mu60.log
echo FIM > corrida4.fim
