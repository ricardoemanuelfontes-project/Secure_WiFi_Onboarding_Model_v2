set -u
export OMP_NUM_THREADS=1 OPENBLAS_NUM_THREADS=1 MKL_NUM_THREADS=1
cd /tmp/claude-0/s/797814338253/scratchpad/p7
PY=/tmp/claude-0/s/797814338253/scratchpad/venv-lm/bin/python
DET=/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa/detetor/detetor.py
nice -n 10 $PY -I $DET div/corpus-H2.jsonl e0.txt --nome "E0 protótipo 1.8" --json ctl-e0-sem.json --listas cancioneiro > ctl-e0-sem.log 2>&1; echo "EXIT $?" >> ctl-e0-sem.log
nice -n 10 $PY -I $DET div/corpus-H2.jsonl e0.txt --nome "E0 protótipo 1.8" --json ctl-e0-fortes.json --listas cancioneiro --fortes > ctl-e0-fortes.log 2>&1; echo "EXIT $?" >> ctl-e0-fortes.log
$PY -I - <<'PYEOF'
import json
a = json.load(open("det-H2-e0.json")); b = json.load(open("ctl-e0-sem.json")); c = json.load(open("ctl-e0-fortes.json"))
print("1) sem --fortes, igual ao de antes da alteração:", a == b)
antigos = ["pequenas", "densidade", "pontuacao", "moldes", "rima", "metrica", "letras", "palavras", "listas"]
iguais = all(a["voltas"][d] == c["voltas"][d] for d in antigos)
print("2) com --fortes, os adversários antigos iguais:", iguais, "| novos:", [d for d in c["voltas"] if d not in a["voltas"]])
PYEOF
echo FIM
