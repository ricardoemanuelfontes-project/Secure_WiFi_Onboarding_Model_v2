"""Que palavras pequenas faltam (ou sobram) no poema, por cada 100 versos, contra a poesia de H2."""
import os, sys
from collections import Counter
RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "detetor"))
import detetor  # noqa
from texto import PEQUENAS_SET, palavras  # noqa
obras = detetor.ler_corpus(sys.argv[1])
real = [v for o in obras.values() for p in o["poemas"] for v in p if v.strip()]
app = [v for q in detetor.ler_disfarces(sys.argv[2]) for v in q[1:] if v.strip()]
def perfil(vs):
    c = Counter(w for v in vs for w in palavras(v) if w in PEQUENAS_SET)
    return {w: 100 * n / len(vs) for w, n in c.items()}, sum(c.values()) / len(vs)
pr, tr = perfil(real); pa, ta = perfil(app)
print(f"pequenas por verso: poesia {tr:.2f}, poema {ta:.2f}")
d = sorted(((pa.get(w, 0) - pr.get(w, 0), w) for w in set(pr) | set(pa)))
print("faltam (por 100 versos, poema - poesia):", ", ".join(f"{w} {x:+.1f} ({pr.get(w,0):.1f})" for x, w in d[:45]))
print("sobram:", ", ".join(f"{w} {x:+.1f} ({pr.get(w,0):.1f})" for x, w in d[::-1][:25]))
