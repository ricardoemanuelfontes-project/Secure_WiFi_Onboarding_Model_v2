"""
Ponto 7, fase 2: moldes de verso para um poema v6.

O que a fase 2 mediu (decomp.py e pequenas.py, poesia de H2 contra a E2 com alfa 0): o poema já não
tem falta de palavras raras (9,3% dos passos do modelo de pares, contra 9,2% na poesia). O que o
denuncia é a mistura: palavras de conteúdo a mais em cada verso (3,5 contra 2,8) e palavras pequenas a
menos. Faltam sobretudo "que", "de", "e", "em", "ao", "por", "se", "te", "mas", "não", "lhe"; sobram
artigos ("o", "a", "um", "uma") e "aquele", "este", "era", "na".

Os moldes não levam dados (o escritor escolhe-os pela métrica e pela rima). Por isso, mudar a
mistura é mudar os moldes:
- ficam os moldes da v5 com até 3 palavras de dados, e os de 4 com pelo menos 3 palavras pequenas;
- entram moldes novos, com 2 ou 3 palavras de dados e mais palavras pequenas: substantivos sem artigo
  depois de "de", "em", "por", "sem", "com" ("de saudade", "em silêncio"), orações com "que",
  pronomes "te", "lhe", "mim", "ti";
- o "o" troca por "este", "aquele" ou "um" em 10% das vezes, em vez de 30%;
- o artigo "o" cai em metade das vezes antes de um substantivo no plural ("colhi rosas");
- saem os moldes da v5 com 3 substantivos e os que dizem "era" (sobravam).

O custo: menos palavras de dados por verso, por isso mais versos por mensagem (medido pelo leitor).

As regras do disfarce valem aqui também: sem números, sem dias nem horas nem encontros, sem palavras
de duplo sentido. Cada molde só repete uma referência de adjetivo ou de verbo (A1, VI1), nunca a de
um substantivo (N1 duas vezes daria duas palavras de dados com o mesmo texto).
"""
import os
import sys

RAIZ = "/home/user/Secure_WiFi_Onboarding_Model_v2/reczi-cypher/pesquisa"
sys.path.insert(0, os.path.join(RAIZ, "poema"))
sys.path.insert(0, os.path.join(RAIZ, "detetor"))
import wordfreq  # noqa: E402,F401  (sem ele o verso.py dá outro poema, sem avisar)
import verso  # noqa: E402
from texto import PEQUENAS_SET  # noqa: E402

# Os moldes da v5, guardados ao importar (o instalar() troca o verso.MOLDES; assim pode correr mais de uma vez).
V5 = verso.MOLDES

NOVOS = r"""
o1 N1 de N2s que VI1.p
e o1 N1 de N2s VI1.p
de N1s e de N2s se VT3.p o3 N3
em N1s e em N2s VI.1s.p
sem N1s , sem N2s , sem ti
com N1s de N2s e de N3s
é de N1s que se VT2.p o2 N2
não é de N1s , é de N2s
por N1s , por N2s , por ti
e por N1s VI.1s.p
foi por N1s que te VT.1s.e
o1 N1 de N2s e de N3s
o1 N1 que te VT.1s.e
o1 N1 que me VT.2s.e
é o1 N1 que te VT.1s.p
o que eu VT.1s.p é o1 N1
e o1 N1 que VI1.p em mim
o1 N1 que VI1.p por ti
e que o1 N1 me VT1.s
que o1 N1 te VT1.s
que o1 N1 lhe VT1.s o2 N2
que N1s é este1 que me VT.3s.p ?
e o1 N1 , que VI1.p , que VI1.p
e o que VI.3s.p @ser1.p o1 N1
que é feito do1 N1 A1 ?
mais A1 do que o1 N1
mais do que o1 N1 , o2 N2
para que o1 N1 VI1.s
ou o1 N1 , ou o2 N2 A2
mas o1 N1 @ser1.p de N2s
e o1 N1 @ser1.p só N2s
e não há N1s que te VT.3s.s
quando te VT.1s.p , o1 N1 VI1.p
porque o1 N1 @ser1.p A1 e A1
quando VI1.p o1 N1 de N2s
se te VT.1s.e , foi por N1s
mas se o1 N1 VI1.p , VI.1s.p
e o1 N1 , mas não o2 N2
@dar.1s.e -te o1 N1 e o2 N2
VT.2s.e -lhe o1 N1
ninguém lhe VT.3s.e o1 N1
por ti VT.1s.e o1 N1
em mim VI.3s.p o1 N1 do2 N2
de mim só VI.3s.p o1 N1
e de ti , N1s , que VT.1s.p ?
não te VT.1s.p , mas VT.1s.p o1 N1
só o1 N1 me VT1.p
tu és o1 N1 que me VT.3s.p
e ele , que VT.3s.i o1 N1
ela VI.3s.i de N1s
nem tu nem eu VT.1p.p o1 N1
e VI.1s.e ao1 N1 de N2s
VI.1s.p ao1 N1 e ao2 N2
ao1 N1 , ao2 N2 , a tudo
assim VI1.p o1 N1 A1
lá onde o1 N1 VI1.p
é sempre o1 N1 que VI1.p
bem @saber.1s.p que o1 N1 VI1.p
e mal VT.1s.p o1 N1
nunca mais VT.1s.e o1 N1
e nunca mais VI1.e o1 N1
já não VI.1s.p , já não VI.1s.p
também o1 N1 VI1.p
ainda o1 N1 VI1.p em mim
já o1 N1 não VI1.p
aqui VI1.p o1 N1
aqui , onde o1 N1 VI1.p
tão A1 e tão A1 , o1 N1
quanto mais VT.1s.p o1 N1 , mais VI.1s.p
mais e mais o1 N1 VI1.p
de meu1 N1 , de teu2 N2
o1 meu1 N1 @ser1.p de N2s
e o1 seu1 N1 de N2s
do1 meu1 N1 VI2.p o2 N2
no1 teu1 N1 VI.1s.p
o1 teu1 N1 @ser1.p o2 meu2 N2
e o1 seu1 N1 , e o2 seu2 N2
e o1 N1 que VT.1s.e em N2s
o1 N1 que VI1.p e o2 N2 que VI2.p
que o1 N1 VI1.s e que o2 N2 te VT2.s
e por N1s e por N2s VI.1s.e
não por N1s , mas por N2s
mas não é o1 N1 que VI1.p
VI.1s.p de N1s e VI.1s.p de N2s
é por ti que o1 N1 VI1.p
não sou de N1s nem de N2s
sou de N1s , sou de N2s
@ter.2s.p o1 N1 de N2s
@ter.1s.p em mim o1 N1 do2 N2
há em mim um1 N1 que VI1.p
estou em N1s , estou em N2s
@estar1.i o1 N1 em N2s
@estar1.p o1 N1 a VI.inf
e o1 N1 @estar1.p a VI.inf
@estar.1s.p a VT.inf o1 N1
que @ser1.p o1 N1 senão N2s ?
por mais que o1 N1 VI1.s
embora o1 N1 VI1.s
ainda que te VT.1s.s , N1s A1
até que o1 N1 te VT1.s
depois de tanto1 N1p , o2 N2 VI2.p
como quem VI.3s.p de N1s
como quem VT.3s.p o1 N1 em N2s
sem que o1 N1 VI1.s
para te VT.inf , N1s
tudo em mim VI.3s.p de N1s
quando me VT.2s.e , VI.1s.e
quando o1 N1 me VT1.e
e o1 N1 lhe VT1.e o2 N2
não lhe VT.1s.e o1 N1
e VI.1s.p ao1 N1
ao1 N1 do2 N2 VI.1s.p
@ser.inf o1 N1 , @ser.inf o2 N2
quero @ser.inf o1 N1 do2 N2
e @ter.inf o1 N1 em mim
bem VI1.p o1 N1
se VI.1s.p , só por N1s
ou VI.1s.p , ou VI.1s.p
lá VI1.p o1 N1 do2 N2p
no1 N1p do2 N2 VI.1s.e
o1 meu1 N1 VI1.p
só o1 N1 VI1.p
e se VI1.p o1 N1 ?
ao1 N1 que VI1.p
do1 N1p VI2.p o2 N2
bem VT.1s.p o1 N1
"""

# Quantas vezes o "o" troca por outro determinante (na v5: 30%).
P_TROCA = 0.10
# Quantas vezes cai o artigo antes de um substantivo no plural ("colhi rosas", "rosas e espinhos").
P_SEM_ARTIGO = 0.5


def dados(m):
    return sum(1 for f in m if f.tipo in ("N", "A", "V"))


def pequenas(m):
    n = sum(1 for f in m if f.tipo == "D")
    for f in m:
        if f.tipo == "L":
            n += sum(1 for w in verso.PALAVRA.findall(f.txt) if w.lower() in PEQUENAS_SET)
    return n


def moldes_v6():
    fica = []
    for s in V5.strip().split("\n"):
        m = verso.ler_molde(s)
        nomes = sum(1 for f in m if f.tipo == "N")
        era = any(f.tipo == "L" and f.txt in ("era", "eras") for f in m)
        if nomes <= 2 and not era and (dados(m) <= 3 or (dados(m) == 4 and pequenas(m) >= 3)):
            fica.append(s)
    novos = [s.strip() for s in NOVOS.strip().split("\n") if s.strip()]
    repetidos = sorted(set(fica) & set(novos))
    assert not repetidos, repetidos
    for s in novos:
        m = verso.ler_molde(s)
        refs = [f.ref for f in m if f.tipo == "N"]
        assert len(refs) == len(set(refs)), f"substantivo repetido: {s}"
        assert dados(m) >= 1, f"sem dados: {s}"
    return fica + novos


def instalar():
    """Põe os moldes da v6 no verso.py (antes de criar o Formato) e a troca de determinantes a 10%."""
    verso.MOLDES = "\n".join(moldes_v6())

    def _outro_det(self, molde, k, d):
        # O mesmo que o Escritor._outro_det da v5, só com outra probabilidade de troca.
        if d not in self.TROCA_DET or self.rng.random() >= P_TROCA:
            return d
        antes = molde[k - 1] if k > 0 else None
        depois = molde[k + 1] if k + 1 < len(molde) else None
        if (antes is not None and antes.tipo == "D") or (depois is not None and depois.tipo == "D"):
            return d
        if depois is not None and depois.tipo == "L" and depois.txt in ("que",):
            return d
        alt = self.TROCA_DET[d]
        return self.rng.choices([x for x, _ in alt], weights=[w for _, w in alt])[0]

    verso.Escritor._outro_det = _outro_det

    def _sem_artigo(self, molde, k, d, nomes):
        # Só o artigo "o" (nunca "do", "no", "um"...), só antes do substantivo a que se refere e no
        # plural, e nunca ao lado de outro determinante ("todos os", "os meus").
        if d != "o":
            return d
        f = molde[k]
        depois = molde[k + 1] if k + 1 < len(molde) else None
        antes = molde[k - 1] if k > 0 else None
        if depois is None or depois.tipo != "N" or depois.ref != f.ref or nomes.get(f.ref, {}).get("n") != "p":
            return d
        if antes is not None and antes.tipo == "D":
            return d
        return None if self.rng.random() < P_SEM_ARTIGO else d

    import verso_ctx
    verso_ctx.EscritorCtx._sem_artigo = _sem_artigo


# Os parâmetros da v6 (os da E3b e da E3c, medidos na fase 2): pesos iguais para todas as palavras de cada
# lista (alfa 0), alisamento mu = 20 e beta = 0,6 nos pares, contados nas obras de H1.
MU, BETA, U = 20, 0.6, 100


def formato(h1_jsonl):
    """O Formato e o Contexto da v6, exatamente como a app os usa (o exportar_v6.py e o exp.py chamam isto)."""
    instalar()
    verso.frequencia = lambda ws: U
    import verso_ctx
    F = verso.Formato()
    return F, verso_ctx.Contexto(F, h1_jsonl, mu=MU, beta=BETA)
