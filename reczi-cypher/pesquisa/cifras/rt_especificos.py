"""
Red team, parte 3: ataques próprios de cada cifra (padronizados e inventados).
"""
import os, random, sys, time
import numpy as np
import charola, tordesilhas, azulejo, grande_cifra as gc
from rt_voltas import E_azul

rng = np.random.default_rng(31)
R = random.Random(31)
SECOES = sys.argv[1:] or ["charola", "azulejo", "tordesilhas", "grande"]


def titulo(t):
    print("\n== " + t + " ==", flush=True)


# ------------------------------------------------------------------ CHAROLA
if "charola" in SECOES:
    titulo("Charola: falsificação da etiqueta (Casa da Índia)")
    k, n = os.urandom(32), os.urandom(16)
    m = os.urandom(100)
    ct = charola.encrypt(k, n, m)
    nb = (len(ct) - 16) // 32

    def tenta(c, nn=n):
        try:
            charola.decrypt(k, nn, c)
            return 1
        except (ValueError, IndexError):
            return 0
    T = 3000
    def bit(c, de, ate):  # muda exatamente 1 bit entre as posições de e ate (em bytes)
        b = bytearray(c)
        b[R.randrange(de, ate)] ^= 1 << R.randrange(8)
        return bytes(b)
    casos = {
        "mudar 1 bit do texto cifrado": lambda: bit(ct, 0, len(ct) - 16),
        "mudar 1 bit da etiqueta": lambda: bit(ct, len(ct) - 16, len(ct)),
        "cortar o último bloco": lambda: ct[:-48] + ct[-16:],
        "acrescentar um bloco": lambda: ct[:-16] + os.urandom(32) + ct[-16:],
        "trocar dois blocos": lambda: ct[32:64] + ct[:32] + ct[64:],
        "etiqueta ao acaso": lambda: ct[:-16] + os.urandom(16),
    }
    for nome, f in casos.items():
        print(f"   {nome:32} aceites {sum(tenta(f()) for _ in range(T))} em {T}")
    print(f"   {'outro nonce, mesma cifra':32} aceites {sum(tenta(ct, os.urandom(16)) for _ in range(T))} em {T}")

    titulo("Charola: nonce repetido (o mesmo nonce em duas mensagens)")
    iguais, difs = 0, []
    for _ in range(300):
        a = os.urandom(32) + os.urandom(64)
        b = os.urandom(32) + a[32:]  # 1.º bloco diferente, o resto igual
        ca, cb = charola.encrypt(k, n, a), charola.encrypt(k, n, b)
        iguais += ca[:32] == bytes(x ^ y ^ z for x, y, z in zip(a[:32], b[:32], cb[:32]))
        difs.append(np.unpackbits(np.frombuffer(ca[32:96], np.uint8) ^ np.frombuffer(cb[32:96], np.uint8)).mean())
    print(f"   bloco 1: c1 ^ c1' = p1 ^ p1' em {iguais} de 300 (o fluxo repete-se, como em qualquer cifra de fluxo)")
    print(f"   blocos 2 e 3 (texto igual): fração de bits diferentes {np.mean(difs):.4f} (0,5 = não se vê nada)")
    print("   => com nonce repetido vaza o 1.º bloco diferente (e os iguais antes dele); depois o estado diverge")

# ------------------------------------------------------------------ AZULEJO
if "azulejo" in SECOES:
    titulo("Azulejo: ataque do Espelho (diferença 0xff em todos os bytes)")
    T = 1 << 14

    def espelho(sbox, r):
        c = azulejo.Azulejo(os.urandom(32), r, sbox=sbox)
        x = rng.integers(0, 256, (T, 16), dtype=np.uint8)
        d = c.encrypt(x) ^ c.encrypt(x ^ 0xFF)
        p_esp = np.mean(np.all(d == 0xFF, axis=1))
        bits = np.unpackbits(d, axis=1)
        z = np.abs((bits.sum(0) - T / 2) / np.sqrt(T / 4)).max()
        return p_esp, z
    print("   voltas   S-caixa inverso mod 257 (P[saída = espelho], |z|)   S-caixa al-Jabr (idem)")
    for r in [1, 2, 3, 4, 5, 6, 8]:
        a, b = espelho(azulejo.S_257, r), espelho(azulejo.S_ALJABR, r)
        print(f"   {r:5d}   {a[0]:8.4f}  {a[1]:7.1f}                           {b[0]:8.4f}  {b[1]:7.1f}")

    titulo("Azulejo: ataque de Fibonacci (deslize com chave relacionada)")
    for nome, w in [("Fibonacci (21)", azulejo.fibonacci_word(21)), ("periódica ABAB... (controlo)", ("AB" * 11)[:21]),
                    ("periódica AAB... (controlo)", ("AAB" * 7)[:21])]:
        ps = [s for s in range(1, 21) if all(w[i] == w[i + s] for i in range(21 - s))]
        print(f"   palavra {nome:30} períodos {ps}")
    print("   Com período s, a chave K' = (K_s, K_s+1) dá as chaves das voltas de K deslizadas s posições,")
    print("   e E_K' começa onde E_K vai na volta s. Teste: o estado de E_K depois da volta 20 é igual ao")
    print("   de E_K' depois da volta 20 - s, partindo do estado de E_K na volta s?")

    def voltas(c, x, de, ate):
        for r in range(de, ate):
            x = x ^ c.rk[r]
            x = c.sbox[x][:, c.perm[r]] if c.word[r] == "A" else c._laco(x)
        return x

    def deslize(w, s, consts):
        k = os.urandom(32)
        c = azulejo.Azulejo(k, 21, word=w, consts=consts)
        k2 = bytes(c.rk[s]) + bytes(c.rk[s + 1])
        c2 = azulejo.Azulejo(k2, 21, word=w, consts=consts)
        x = rng.integers(0, 256, (256, 16), dtype=np.uint8)
        with np.errstate(over="ignore"):
            meio = voltas(c, x, 0, s)
            fim = voltas(c, meio, s, 21)
            fim2 = voltas(c2, meio, 0, 21 - s)
        return np.mean(np.all(fim == fim2, axis=1))
    for nome, w, s in [("Fibonacci", azulejo.fibonacci_word(21), 13), ("ABAB (controlo)", ("AB" * 11)[:21], 2),
                       ("ABAB (controlo)", ("AB" * 11)[:21], 1)]:
        print(f"   {nome:16} s = {s:2d}: sem constantes {deslize(w, s, False):.3f}   com as constantes de ouro {deslize(w, s, True):.3f}")
    print("   (1,000 = o deslize funciona; 0,000 = não)")

# ------------------------------------------------------------------ TORDESILHAS
if "tordesilhas" in SECOES:
    titulo("Tordesilhas: ataque da Linha (descobrir onde passa a 1.ª linha, segredo da chave)")
    acertos = {}
    for r in [1, 2, 3, 4]:
        ok = 0
        for t in range(20):
            k = os.urandom(32)
            c = tordesilhas.Tordesilhas(k, r)
            from rt_voltas import E_tord
            f = E_tord(k, r)
            x = rng.integers(0, 256, (512, 16), dtype=np.uint8)
            base = f(x)
            av = np.zeros(128)
            for b in range(128):  # bit b da entrada, contado a partir do bit mais alto
                av[127 - b] = np.unpackbits(base ^ f(__import__("rt_voltas").flip(x, b)), axis=1).sum(1).mean()
            # a linha m: bits de 0 a m-1 são a fonte, de m a 127 o alvo; procura o corte que mais separa
            best, mh = -1, None
            for m in range(24, 105):
                a, b2 = av[:m], av[m:]
                tstat = abs(a.mean() - b2.mean()) / np.sqrt(a.var() / len(a) + b2.var() / len(b2) + 1e-9)
                if tstat > best:
                    best, mh = tstat, m
            ok += mh == c.lines[0]
        acertos[r] = ok
        print(f"   {r} voltas: linha certa em {ok} de 20 chaves", flush=True)
    print("   Sem autenticação (modo contador): mudar um bit do texto cifrado muda o mesmo bit do texto")
    print("   claro, e um nonce repetido dá a soma dos dois textos claros (como em qualquer CTR).")

# ------------------------------------------------------------------ GRANDE CIFRA
if "grande" in SECOES:
    titulo("Grande Cifra: falsificação do Selo do Rei")
    k, n = os.urandom(32), os.urandom(16)
    m = "Encontro amanhã às nove, no sítio do costume."
    ct = gc.encrypt(k, n, m)
    L = len(ct) // 4

    def tenta(c):
        try:
            return gc.decrypt(k, n, c) is not None
        except (ValueError, IndexError, KeyError, UnicodeDecodeError):
            return False

    def cod(i):
        return int(ct[4 * i:4 * i + 4])

    def com(i, v, c=None):
        c = c or ct
        return c[:4 * i] + "%04d" % (v % 10000) + c[4 * i + 4:]
    T = 3000
    casos = {
        "mudar um código (+1)": lambda: (lambda i: com(i, cod(i) + 1))(R.randrange(L - 4)),
        "mudar um algarismo": lambda: (lambda i: ct[:i] + str((int(ct[i]) + R.randrange(1, 10)) % 10) + ct[i + 1:])(R.randrange(len(ct) - 16)),
        "cortar o último código de dados": lambda: ct[:4 * (L - 5)] + ct[4 * (L - 4):],
        "acrescentar um código": lambda: ct[:4 * (L - 4)] + "%04d" % R.randrange(10000) + ct[4 * (L - 4):],
        "trocar dois códigos vizinhos": lambda: (lambda i: ct[:4 * i] + ct[4 * i + 4:4 * i + 8] + ct[4 * i:4 * i + 4] + ct[4 * i + 8:])(R.randrange(L - 6)),
        "selo ao acaso": lambda: ct[:4 * (L - 4)] + "".join("%04d" % R.randrange(10000) for _ in range(4)),
        "tirar o selo e pôr os 4 últimos dados": lambda: ct[:4 * (L - 4)],
    }
    for nome, f in casos.items():
        print(f"   {nome:38} aceites {sum(tenta(f()) for _ in range(T))} em {T}")
    print("   (1 em 10^16 seria o acaso com 4 códigos de selo)")

    titulo("Grande Cifra: al-Kindi (frequências dos códigos cifrados)")
    texto = gc._corpus(gc.TESTE)
    nom = gc.Nomenclador(k)
    cods_claros = nom.codifica(texto, random.Random(1))
    cods_sem_h = nom.codifica(texto, random.Random(1), homofonos=False, p_nulo=0, p_apaga=0)
    cn = gc.CamaraNegra(k, n)
    cods_cif = [cn.enc(p) for p in cods_claros]

    def chi(cods, N=10000):
        c = np.bincount(cods, minlength=N)
        e = len(cods) / N
        return ((c - e) ** 2 / e).sum(), N - 1

    for nome, cs in [("nomenclador sem homófonos", cods_sem_h), ("nomenclador com homófonos", cods_claros),
                     ("com a Câmara Negra (o que se envia)", cods_cif)]:
        x, dof = chi(cs)
        top = np.bincount(cs).max()
        print(f"   {nome:38} {len(cs)} códigos, qui-quadrado z = {(x - dof) / np.sqrt(2 * dof):+9.1f}, código mais usado {top}x")
    # mensagens curtas, muitas, nonces diferentes: 1.º código cifrado é plano?
    primeiros = [gc.CamaraNegra(k, os.urandom(16)).enc(nom.codifica("Olá", random.Random(i))[0]) for i in range(20000)]
    x, dof = chi(primeiros)
    print(f"   {'1.º código de 20000 mensagens \"Olá\"':38} qui-quadrado z = {(x - dof) / np.sqrt(2 * dof):+9.1f}")

    titulo("Grande Cifra: Bazeries (o nomenclador sozinho, se a Câmara Negra caísse)")
    # O atacante conhece um texto e os códigos (sem sobrecifra): quanto lê de outra mensagem?
    tx = texto[:len(texto) // 2]
    cs = nom.codifica(tx, random.Random(2))
    aprendido = {}
    # alinha: reconstrói, sabendo o texto, que código saiu para cada unidade (nulos e apagas por eliminação)
    toks = gc.tokens(tx)
    # aproximação do atacante: códigos que aparecem e o seu significado (dá-se-lhe o mapa dos códigos vistos)
    for c in cs:
        aprendido[c] = nom.uni.get(c, "nulo" if c in nom.nulos else "apaga")
    outro = nom.codifica(texto[len(texto) // 2:], random.Random(3))
    lidos = np.mean([c in aprendido for c in outro])
    print(f"   texto conhecido de {len(tx)} carateres: {len(aprendido)} de 10000 códigos aprendidos;"
          f" lê {100 * lidos:.0f}% dos códigos de outra mensagem")
    print("   => o nomenclador sozinho é um livro de códigos: a segurança toda está na Câmara Negra")

    titulo("Grande Cifra: nonce repetido")
    leak, tot = 0, 0
    for i in range(300):
        a = nom.codifica("Encontro amanhã às nove.", random.Random(10 + i))
        b = nom.codifica("Encontro amanhã às dez!", random.Random(1000 + i))
        A, B = gc.CamaraNegra(k, n), gc.CamaraNegra(k, n)
        ca, cb = [A.enc(p) for p in a], [B.enc(p) for p in b]
        for j in range(min(len(a), len(b))):
            tot += 1
            leak += (ca[j] - cb[j]) % 10000 == (a[j] - b[j]) % 10000
    print(f"   posições onde c - c' = p - p' (vazamento): {leak} de {tot} ({100 * leak / tot:.1f}%; o acaso dá 0,01%)")
    print("   (a autochave faz o fluxo divergir logo depois do 1.º código diferente; os homófonos ao acaso")
    print("   fazem quase sempre o 1.º código já ser diferente)")
