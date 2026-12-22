set -u
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I exp.py amostras div e0.txt --modo wordfreq --alfa 0.6 > e0.log 2>&1; echo "EXIT $?" >> e0.log
nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I exp.py amostras div e1.txt --modo poesia --alfa 0.6 --lambda 0.05 > e1.log 2>&1; echo "EXIT $?" >> e1.log
nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I analise_pares.py /tmp/claude-0/s/797814338253/scratchpad/corpus/corpus.jsonl e0.txt > an-e0.log 2>&1
nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I analise_pares.py /tmp/claude-0/s/797814338253/scratchpad/corpus/corpus.jsonl e1.txt > an-e1.log 2>&1
nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I /home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py div/corpus-H2.jsonl e0.txt --nome "E0 protótipo 1.8" --json det-H2-e0.json --listas cancioneiro > det-H2-e0.log 2>&1; echo "EXIT $?" >> det-H2-e0.log
nice -n 10 /tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python -I /home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py div/corpus-H2.jsonl e1.txt --nome "E1 poesia" --json det-H2-e1.json --listas cancioneiro > det-H2-e1.log 2>&1; echo "EXIT $?" >> det-H2-e1.log
echo FIM
