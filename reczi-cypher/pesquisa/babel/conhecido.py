"""
Ataque de texto conhecido genérico (qualquer versão da Babel): adivinhar e deduzir.

O atacante sabe o texto e os glifos. Não sabe a torre nem os homófonos (nem a semente, na v4).
Simula a cifra com uma torre parcialmente conhecida; sempre que precisa de uma entrada que ainda
não conhece, experimenta todos os símbolos possíveis. Uma contradição (o glifo observado não bate
com a torre deduzida) corta o ramo.

Para medir só a dificuldade de recuperar a torre, os ponteiros iniciais (i, j, a; e k, z, w na
v4) são OFERECIDOS ao atacante. Um atacante real teria ainda de os adivinhar: multiplica o custo
por N^3 (v1) ou N^5·N/2 (v4).

  python3 conhecido.py <módulo> <n> <h> <semente S> <orçamento de nós> [tentativas]
"""
import importlib, random, sys, time, types


class Need(Exception):
    def __init__(self, slot):
        self.slot = slot


class PT:
    """Torre parcial: None = desconhecido. Cada entrada tem uma identidade (slot) que viaja com as trocas."""

    def __init__(self, N):
        self.v = [None] * N
        self.slot = list(range(N))

    def __getitem__(self, p):
        x = self.v[p]
        if x is None:
            raise Need(self.slot[p])
        return x


def _swap(self, p, q):
    T, U = self.T, self.U
    T.v[p], T.v[q] = T.v[q], T.v[p]
    T.slot[p], T.slot[q] = T.slot[q], T.slot[p]
    if T.v[p] is not None: U[T.v[p]] = p
    if T.v[q] is not None: U[T.v[q]] = q


SCAL = ["i", "j", "k", "z", "a", "w"]


class Budget(Exception):
    pass


def attack(mod, n, h, items, scalars, budget):
    """items: lista de (m ou None para semente, glifo). Devolve (objeto com o estado, nós)."""
    Babel = mod.Babel
    N, M, H = 1 << n, (1 << n) - 1, 1 << h
    o = Babel.__new__(Babel)
    o.n, o.h, o.d, o.N, o.M = n, h, n - h, N, M
    o.T, o.U = PT(N), [None] * N
    for s, v in scalars.items():
        setattr(o, s, v)
    o._swap = types.MethodType(_swap, o)
    v4 = hasattr(o, "_stir")
    pre = o._stir if v4 else o._advance
    post = o._after if v4 else o._mutate
    names = [s for s in SCAL if s in scalars]
    nodes = [0]

    def save():
        return (o.T.v[:], o.T.slot[:], o.U[:], [getattr(o, s) for s in names])

    def restore(sn):
        o.T.v[:], o.T.slot[:], o.U[:] = sn[0], sn[1], sn[2]
        for s, v in zip(names, sn[3]):
            setattr(o, s, v)

    def assign(slot, val):
        p = o.T.slot.index(slot)
        o.T.v[p] = val
        o.U[val] = p

    def unused():
        return [s for s in range(N) if o.U[s] is None]

    def step(t):
        nodes[0] += 1
        if nodes[0] > budget:
            raise Budget
        if t == len(items):
            return True
        sn = save()
        try:
            pre()
        except Need as e:
            for val in unused():
                restore(sn)
                assign(e.slot, val)
                if step(t):
                    return True
            restore(sn)
            return False
        m, g = items[t]
        vs = range(N) if m is None else [(m << h) | r for r in range(H)]
        for v in vs:
            if try_v(t, v, g):
                return True
        restore(sn)
        return False

    def try_v(t, v, g):
        sn = save()
        try:
            x = (v + (o.z if v4 else o.T[o.j]) + o.a) & M
            cur = o.T.v[x]
            if cur is None:
                if o.U[g] is not None:
                    restore(sn); return False
                o.T.v[x], o.U[g] = g, x
            elif cur != g:
                restore(sn); return False
            post(x, g)
        except Need as e:
            restore(sn)
            for val in unused():
                assign(e.slot, val)
                if try_v(t, v, g):
                    return True
                restore(sn)
            return False
        if step(t + 1):
            return True
        restore(sn)
        return False

    ok = step(0)
    return (o if ok else None), nodes[0]


def predicts(o, follow):
    """Com o estado deduzido, decifrar os glifos seguintes: quantos saem certos antes de faltar algo."""
    k = 0
    for m, g in follow:
        try:
            if o.U[g] is None:
                break
            if o.dec(g) != m:
                break
        except Need:
            break
        k += 1
    return k


def run(modname, n, h, S, budget, tries=3):
    mod = importlib.import_module(modname)
    N = 1 << n
    for t in range(tries):
        rnd = random.Random(500 + 37 * n + t)
        c = mod.Babel(rnd.randbytes(32), n, h)
        scalars = {s: getattr(c, s) for s in SCAL if hasattr(c, s)}
        items = []
        for _ in range(S):
            items.append((None, c.enc(rnd.getrandbits(n - h), rnd.getrandbits(h))))
        data = [rnd.getrandbits(n - h) for _ in range(8 * N + 40)]
        items += [(m, c.enc(m, rnd.getrandbits(h))) for m in data]
        L = S + 8 * N
        t0 = time.time()
        try:
            o, nodes = attack(mod, n, h, items[:L], scalars, budget)
            pred = predicts(o, items[L:]) if o else 0
            print(f"   {modname} N={N} h={h} semente={S}: {'estado encontrado' if o else 'sem solução'} em {nodes:>12,} nós "
                  f"({time.time() - t0:6.1f}s); decifra {pred}/40 seguintes", flush=True)
        except Budget:
            print(f"   {modname} N={N} h={h} semente={S}: desisti ao fim de {budget:,} nós ({time.time() - t0:.0f}s)", flush=True)


if __name__ == "__main__":
    a = sys.argv
    run(a[1], int(a[2]), int(a[3]), int(a[4]), int(a[5]), int(a[6]) if len(a) > 6 else 3)
