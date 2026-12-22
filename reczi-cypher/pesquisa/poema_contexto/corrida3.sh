set -u
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
PY="nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I"
DET=/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py
for A in 0.3 0.0; do
  $PY exp.py amostras div e2-a$A.txt --modo ctx --alfa $A --lambda 0.05 --mu 20 --beta 0.6 > e2-a$A.log 2>&1; echo "EXIT $?" >> e2-a$A.log
  $PY $DET div/corpus-H2.jsonl e2-a$A.txt --nome "E2 contexto alfa=$A mu=20 beta=0.6" --json det-H2-e2-a$A.json --listas cancioneiro --fortes > det-H2-e2-a$A.log 2>&1; echo "EXIT $?" >> det-H2-e2-a$A.log
done
echo FIM > corrida3.fim
