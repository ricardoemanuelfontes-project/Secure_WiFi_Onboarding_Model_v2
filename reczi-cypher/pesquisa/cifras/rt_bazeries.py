"""
Ataque de Bazeries à Câmara Negra (a sobrecifra da Grande Cifra), em versões pequenas.

O atacante mais forte possível: conhece os códigos do nomenclador (p) e os cifrados (c) de uma
mensagem, logo conhece a cadeia r_i = c_i - p_i. Quer a tabela secreta P da mensagem, para ler o
resto. Equação de cada posição i >= 7 (tudo conhecido menos P):
    P[(r_{i-7} + P[(r_{i-3} + p_{i-1} + i) mod N]) mod N] = r_i
Procura em profundidade: adivinha P[a] quando falta, e o resto sai por arrasto ou contradição.
Na cifra real N = 10000 e a tabela muda em cada mensagem; aqui N = 8, 12, 16, 24.
"""
import random, sys, time


def gera(N, L, seed):
    R = random.Random(seed)
    P = list(range(N)); R.shuffle(P)
    reg = [R.randrange(N) for _ in range(7)]
    prev = R.randrange(N)
    ps, rs = [], []
    for i in range(L):
        y = P[(reg[-3] + prev + i) % N]
        v = P[(reg[-7] + y) % N]
        reg.append(v); del reg[0]
        p = R.randrange(N)
        ps.append(p); rs.append(v)
        prev = p
    return P, ps, rs


def resolve(N, ps, rs, limite):
    L = len(rs)
    eqs = [((rs[i - 3] + ps[i - 1] + i) % N, rs[i - 7], rs[i]) for i in range(7, L)]
    P, Q = [-1] * N, [-1] * N
    nos = [0]

    def poe(x, v, mud):
        if P[x] == v:
            return True
        if P[x] != -1 or Q[v] != -1:
            return False
        P[x], Q[v] = v, x
        mud.append(x)
        return True

    def desfaz(mud):
        for x in mud:
            Q[P[x]] = -1
            P[x] = -1

    def dfs(k):
        nos[0] += 1
        if nos[0] > limite:
            raise TimeoutError
        while k < len(eqs) and P[eqs[k][0]] != -1:
            a, base, v = eqs[k]
            b = (base + P[a]) % N
            if P[b] == v:
                k += 1
                continue
            mud = []
            if not poe(b, v, mud):
                desfaz(mud)
                return False
            if dfs(k + 1):
                return True
            desfaz(mud)
            return False
        if k == len(eqs):
            return True
        a, base, v = eqs[k]
        for y in range(N):
            if Q[y] != -1:
                continue
            mud = []
            if poe(a, y, mud) and poe((base + y) % N, v, mud):
                if dfs(k + 1):
                    return True
            desfaz(mud)
        return False

    ok = dfs(0)
    return ok, P, nos[0]


if __name__ == "__main__":
    sys.setrecursionlimit(100000)
    for N in map(int, sys.argv[1:] or ["8", "12", "16"]):
        for s in range(3):
            L = 6 * N + 7
            P, ps, rs = gera(N, L + 40, 1000 * N + s)
            t = time.time()
            try:
                ok, Ph, nos = resolve(N, ps[:L], rs[:L], 30_000_000)
            except TimeoutError:
                print(f"   N={N:3d}: desisti aos 30 milhões de nós ({time.time() - t:.0f}s)", flush=True)
                continue
            certos = sum(Ph[x] == P[x] for x in range(N))
            print(f"   N={N:3d}: tabela encontrada em {nos:>12,} nós ({time.time() - t:6.1f}s); "
                  f"{certos}/{N} entradas certas", flush=True)
