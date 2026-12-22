set -u
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
PY="nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I"
DET=/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py
# O adversário que treina nas obras de onde o gerador tirou os pares (H1): o texto pode parecer previsível demais.
$PY $DET div/corpus-H1.jsonl e0.txt --nome "E0 protótipo 1.8, adversário em H1" --json det-H1-e0.json --listas cancioneiro --fortes > det-H1-e0.log 2>&1; echo "EXIT $?" >> det-H1-e0.log
$PY $DET div/corpus-H1.jsonl e2-a0.0.txt --nome "E2 alfa=0, adversário em H1" --json det-H1-e2-a0.0.json --listas cancioneiro --fortes > det-H1-e2-a0.0.log 2>&1; echo "EXIT $?" >> det-H1-e2-a0.0.log
echo FIM > corrida5.fim
