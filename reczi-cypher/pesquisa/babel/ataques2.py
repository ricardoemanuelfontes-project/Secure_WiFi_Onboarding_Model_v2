"""
Ataques à versão 2: os mesmos da v1 que fazem sentido (com semente e selo), mais tentativas de
falsificar o selo. Versões pequenas para o selo ser fraco de propósito e as falsificações se verem.

  python3 ataques2.py [reutilizar|coincidencia|forja|todos]
"""
import random, sys, time
from multiprocessing import Pool
import importlib, os
babel2 = importlib.import_module(os.environ.get("BABEL", "babel2"))
from ataques import _ic


def reutilizar(n=11, h=3, msgs=3000):
    print(f"== 4. mesma chave em {msgs} mensagens (v2, n={n}, h={h})")
    rnd = random.Random(7)
    key = rnd.randbytes(32)
    seen = {}
    for _ in range(msgs):
        m = rnd.getrandbits(n - h)
        g = babel2.encrypt(key, bytes([m]), n, h, rand=rnd.randbytes)[babel2.S]
        seen.setdefault(g, set()).add(m)
    amb = sum(1 for s in seen.values() if len(s) > 1)
    print(f"   1.º glifo de dados: {len(seen)} glifos diferentes; glifos que correspondem a mais de um byte: {amb}")
    return amb


def coincidencia(n=11, h=3, msgs=3000):
    import pathlib
    print(f"== 6. índice de coincidência, mesma chave, {msgs} mensagens em profundidade (v2)")
    txt = pathlib.Path(__file__).resolve().parents[2].joinpath("README.md").read_bytes()
    rnd = random.Random(11)
    key = rnd.randbytes(32)
    N = 1 << n
    cols = [[] for _ in range(babel2.S + 8)]
    for _ in range(msgs):
        st = rnd.randrange(len(txt) - 100)
        gl = babel2.encrypt(key, txt[st:st + 8], n, h, rand=rnd.randbytes)
        for t in range(babel2.S + 8):
            cols[t].append(gl[t])
    ics = [_ic(c, N) for c in cols]
    print(f"   IC×{N} por coluna (semente | dados): " + " ".join(f"{v:.2f}" for v in ics[:babel2.S]) + " | " +
          " ".join(f"{v:.2f}" for v in ics[babel2.S:]))
    return ics


def _forja(args):
    seed, trials, n, h, k = args
    rnd = random.Random(seed)
    N = 1 << n
    d = n - h
    win = {}

    def tryit(name, key, gl):
        try:
            babel2.decrypt(key, gl, n, h, k=k)
            win[name] = win.get(name, 0) + 1
        except babel2.BadSeal:
            pass

    for _ in range(trials):
        key = rnd.randbytes(32)
        a = bytes(rnd.getrandbits(d) for _ in range(20))
        b = bytes(rnd.getrandbits(d) for _ in range(20))
        A = babel2.encrypt(key, a, n, h, rand=rnd.randbytes, k=k)
        B = babel2.encrypt(key, b, n, h, rand=rnd.randbytes, k=k)
        p = rnd.randrange(babel2.S, len(A) - k)
        g = A[:]; g[p] = (g[p] + 1 + rnd.randrange(N - 1)) % N; tryit("trocar um glifo", key, g)
        g = A[:]; g[p], g[p + 1] = g[p + 1], g[p]
        if g != A: tryit("trocar dois vizinhos", key, g)
        tryit("cortar o último glifo", key, A[:-1])
        tryit("tirar um glifo do meio", key, A[:p] + A[p + 1:])
        tryit("repetir um glifo", key, A[:p] + [A[p]] + A[p:])
        tryit("colar início de A com fim de B", key, A[:p] + B[p:])
        tryit("juntar A e B", key, A + B)
        tryit("acrescentar um glifo", key, A + [rnd.randrange(N)])
        tryit("glifos ao acaso", key, [rnd.randrange(N) for _ in range(len(A))])
    return win


def forja(n=4, h=1, k=3, trials=200_000):
    d = n - h
    print(f"== 7. falsificar o selo (n={n}, h={h}, selo de {k}×{d} = {k * d} bits: ao acaso passa 1 em {2 ** (k * d)})")
    with Pool(4) as p:
        res = p.map(_forja, [(s, trials // 4, n, h, k) for s in range(4)])
    names = ["trocar um glifo", "trocar dois vizinhos", "cortar o último glifo", "tirar um glifo do meio",
             "repetir um glifo", "colar início de A com fim de B", "juntar A e B", "acrescentar um glifo", "glifos ao acaso"]
    worst = 0
    for nm in names:
        w = sum(r.get(nm, 0) for r in res)
        ratio = w / trials * 2 ** (k * d)
        worst = max(worst, ratio)
        print(f"   {nm:32} passou {w:5} de {trials} vezes  (×{ratio:.2f} do acaso)")
    return worst


if __name__ == "__main__":
    what = sys.argv[1] if len(sys.argv) > 1 else "todos"
    t0 = time.time()
    if what in ("reutilizar", "todos"): reutilizar()
    if what in ("coincidencia", "todos"): coincidencia()
    if what in ("forja", "todos"): forja()
    print(f"({time.time() - t0:.0f}s)")
