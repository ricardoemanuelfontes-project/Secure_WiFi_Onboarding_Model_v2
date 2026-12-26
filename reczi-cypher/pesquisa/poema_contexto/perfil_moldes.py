import os, sys
from collections import Counter
RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "poema")); sys.path.insert(0, os.path.join(RAIZ, "detetor"))
import wordfreq  # noqa
import verso
from texto import PEQUENAS_SET
ms = [l for l in (sys.argv[1] if len(sys.argv) > 1 else verso.MOLDES).strip().split("\n")]
dist = Counter(); tot = Counter()
for s in ms:
    m = verso.ler_molde(s)
    d = sum(1 for f in m if f.tipo in ("N", "A", "V"))
    p = sum(1 for f in m if f.tipo == "D") + sum(1 for f in m if f.tipo == "L" for w in verso.PALAVRA.findall(f.txt) if w.lower() in PEQUENAS_SET)
    c = sum(1 for f in m if f.tipo in ("T", "M")) + sum(1 for f in m if f.tipo == "L" for w in verso.PALAVRA.findall(f.txt) if w.lower() not in PEQUENAS_SET)
    dist[d] += 1; tot["dados"] += d; tot["peq"] += p; tot["cont"] += c
print(len(ms), "moldes; dados por molde:", dict(sorted(dist.items())))
print(f"média: dados {tot['dados']/len(ms):.2f}, pequenas {tot['peq']/len(ms):.2f}, outras fixas {tot['cont']/len(ms):.2f}")
