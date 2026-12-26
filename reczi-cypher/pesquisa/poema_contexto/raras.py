import json, os, sys
RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "poema")); sys.path.insert(0, os.path.join(RAIZ, "poema_contexto"))
import wordfreq  # noqa
import verso, verso_ctx
F = verso.Formato()
cont = json.load(open("div/contagens-H1.json", encoding="utf-8"))["uni"]
tot = {}
for k, v in list(F.listas.items()) + [("R:" + c, v) for c, v in F.rimas.items()]:
    n = len(v); r = 0
    for e in v:
        c = sum(cont.get(verso.dobra(w), 0) for w in verso_ctx.formas(F, k, e))
        if c < 2: r += 1
    tot[k] = (n, r)
print({k: v for k, v in tot.items() if not k.startswith("R:")})
print("rimas:", sum(v[0] for k, v in tot.items() if k.startswith("R:")), sum(v[1] for k, v in tot.items() if k.startswith("R:")))
