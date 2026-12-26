#!/bin/bash
# Corre os cenários com o ProVerif 2.05, até 3 ao mesmo tempo, e junta os resultados.
# Uso: bash correr.sh /caminho/para/proverif /pasta/dos/registos [cenário.pv ...]
# Sem cenários, corre todos. Cada um fica limitado a 3,5 GB de memória e a 2 horas (rc=124 é o
# fim do tempo). Os registos completos (derivações e traços dos ataques) ficam na pasta dada; o
# resumo de todos os que lá estão vai para resultados.txt, ao lado deste ficheiro.
set -u
PV="$1"; OUT="$2"; shift 2; mkdir -p "$OUT"
cd "$(dirname "$0")"
LISTA=("$@"); [ ${#LISTA[@]} -eq 0 ] && LISTA=(v*.pv)
for f in "${LISTA[@]}"; do
  rm -f "$OUT/${f%.pv}.fim"
  ( ulimit -v 3500000
    t0=$(date +%s)
    timeout 7200 nice -n 10 "$PV" -lib conversa "$f" > "$OUT/${f%.pv}.log" 2>&1
    echo "rc=$? em $(( $(date +%s) - t0 )) s" > "$OUT/${f%.pv}.fim" ) &
  while [ "$(jobs -rp | wc -l)" -ge 3 ]; do sleep 5; done
done
wait
{ echo "ProVerif: $("$PV" --help 2>&1 | head -1)"
  for f in v*.pv; do
    [ -f "$OUT/${f%.pv}.fim" ] || continue
    echo; echo "== $f ($(cat "$OUT/${f%.pv}.fim"))"
    grep "^RESULT" "$OUT/${f%.pv}.log" | sed 's/^RESULT //; s/\[\]//g'
  done } > resultados.txt
