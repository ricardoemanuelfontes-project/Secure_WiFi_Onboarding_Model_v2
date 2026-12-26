#!/usr/bin/env python3
"""
Ideia C do ponto 17 (fase 1, protótipo em Python; não mexe na app): um gerador de conversa que
segura o fio.

- Cada par tem o seu contexto, sorteado uma vez a partir de uma semente: três amigos, dois familiares
  de cada lado, um animal (de um dos dois) e quatro temas.
- Uma mensagem tem um ou mais blocos. Cada bloco é sobre um tema e tem uma pessoa de que se fala (e
  uma segunda, para "com a ajuda da Joana"), escolhidas no início do bloco.
- Uma resposta começa pelo tema da mensagem recebida. Se a recebida acabava numa pergunta, começa por
  uma resposta curta ("Claro!", "Ainda não").
- As frases com três palavras ou mais, que não são perguntas, levam bits (leitura.py). Passam todas por
  escolher(amostrar), que é quem decide qual das candidatas fica. As frases curtas ("Que giro!") e as
  perguntas não levam bits, e o gerador põe-nas à vontade.
- Sem fio (para comparar): a pessoa e o tema sorteiam-se a cada frase, como na conversa da 1.6.

O léxico segue as regras do poema: a lista de palavras proibidas do CancioneiroTest (lida do teste)
mais as da conversa (dias, horas, encontros, convites, combinar). O teste do léxico está em testes.py.

Gramática dos moldes:
  texto         fica como está
  [a|b|c]       uma das alternativas (pode ter dentro tudo o resto)
  {regra}       outra regra; as listas de palavras também são regras
  {S} {S.de}    a pessoa de que se fala (formas: "", de, em, a, com, por, para, ele, dele, nome)
  {Q} ...       a segunda pessoa do bloco
  {O:lista}     uma coisa da lista, que passa a ser "a coisa" ({O:lista.de} = "dos tomateiros")
  {O} {O.de}    a coisa atual (formas: "", um, de, em, a, com, por, tu, eu, nu)
  {A} {A.de}    o animal do par
  «S:o/a»       concorda com a pessoa (também «Q:..», «A:..», «EU:..» quem escreve, «TU:..» quem lê)
  «O:o/a/os/as» concorda com a coisa em género e número; «O#está/estão» só em número
  «A~mia/ladra» conforme o animal é gato ou cão

Cada regra escolhe o molde com peso igual ao número de frases que ele dá (assim, cada frase completa
sai com a mesma probabilidade), a não ser que os moldes tenham pesos escritos.
"""
import random
import re
import unicodedata
from dataclasses import dataclass, field

# ---------------------------------------------------------------------------------------------
# Pessoas, coisas e o animal

NOMES_F = ("Ana Rita Joana Inês Marta Sofia Catarina Beatriz Mariana Carolina Teresa Helena Sara Filipa Raquel "
           "Diana Cláudia Patrícia Susana Leonor Matilde Margarida Francisca Madalena Carla Sandra Vera Andreia "
           "Daniela Bárbara Mafalda Luísa Isabel Cristina Lúcia Graça Alice Laura").split()
NOMES_M = ("João Pedro Miguel Tiago Rui Nuno Bruno André Paulo Luís Jorge Hugo Diogo Gonçalo Duarte Francisco "
           "Tomás Rodrigo Martim Afonso Vasco Filipe Sérgio Renato Carlos Manuel António José Fernando Joaquim "
           "Henrique Gustavo Simão Daniel Fábio Vítor Samuel Rafael Artur").split()
FAMILIA = [("mãe", "f"), ("pai", "m"), ("irmã", "f"), ("irmão", "m"), ("avó", "f"), ("avô", "m"), ("tia", "f"),
           ("tio", "m"), ("prima", "f"), ("primo", "m"), ("madrinha", "f"), ("padrinho", "m"), ("cunhada", "f"),
           ("cunhado", "m")]
ANIMAIS = [("gata", "f", "gato"), ("gato", "m", "gato"), ("cadela", "f", "cao"), ("cão", "m", "cao")]
NOMES_ANIMAL = "Pipoca Tareco Farrusco Pantufa Riscas Mia Kiko Luna Simba Nina Bolacha Faísca Tobias Mimi Fred Becas Jade".split()

_CONTR = {
    "de": {"o": "do", "a": "da", "os": "dos", "as": "das", "um": "de um", "uma": "de uma", "uns": "de uns", "umas": "de umas"},
    "em": {"o": "no", "a": "na", "os": "nos", "as": "nas", "um": "num", "uma": "numa", "uns": "nuns", "umas": "numas"},
    "a": {"o": "ao", "a": "à", "os": "aos", "as": "às", "um": "a um", "uma": "a uma", "uns": "a uns", "umas": "a umas"},
    "com": {k: "com " + k for k in ("o", "a", "os", "as", "um", "uma", "uns", "umas")},
    "por": {"o": "pelo", "a": "pela", "os": "pelos", "as": "pelas", "um": "por um", "uma": "por uma", "uns": "por uns", "umas": "por umas"},
    "para": {k: "para " + k for k in ("o", "a", "os", "as", "um", "uma", "uns", "umas")},
}


def _art(g, n, definido=True):
    if definido:
        return {"ms": "o", "fs": "a", "mp": "os", "fp": "as"}[g + n]
    return {"ms": "um", "fs": "uma", "mp": "uns", "fp": "umas"}[g + n]


@dataclass(frozen=True)
class Pessoa:
    nome: str
    g: str
    familia: str = ""  # "" para os amigos; "A" ou "B": de quem é família

    def forma(self, forma, quem_fala):
        if forma == "ele":
            return "ela" if self.g == "f" else "ele"
        if forma == "dele":
            return "dela" if self.g == "f" else "dele"
        art = "a" if self.g == "f" else "o"
        if self.familia:
            meu = self.familia == quem_fala
            pos = ("minha" if self.g == "f" else "meu") if meu else ("tua" if self.g == "f" else "teu")
            nucleo = f"{pos} {self.nome}"
        else:
            nucleo = self.nome
        if forma == "nome":
            return nucleo if not self.familia else f"{art} {nucleo}"
        return (art if forma == "" else _CONTR[forma][art]) + " " + nucleo


@dataclass(frozen=True)
class Coisa:
    nome: str
    g: str
    n: str

    def forma(self, forma):
        if forma == "nu":
            return self.nome
        if forma in ("tu", "eu"):
            pos = {"tu": {"ms": "teu", "fs": "tua", "mp": "teus", "fp": "tuas"},
                   "eu": {"ms": "meu", "fs": "minha", "mp": "meus", "fp": "minhas"}}[forma][self.g + self.n]
            return f"{_art(self.g, self.n)} {pos} {self.nome}"
        if forma == "um":
            return f"{_art(self.g, self.n, False)} {self.nome}"
        art = _art(self.g, self.n)
        return (art if forma == "" else _CONTR[forma][art]) + " " + self.nome


@dataclass(frozen=True)
class Animal:
    nome: str
    g: str
    especie: str  # "gato" ou "cao"
    dono: str     # "A" ou "B"

    def forma(self, forma):
        if forma == "nome":
            return self.nome
        art = "a" if self.g == "f" else "o"
        return (art if forma == "" else _CONTR[forma][art]) + " " + self.nome


def coisas(texto):
    """'tomateiros m p; alfaces f p' → [Coisa, ...]"""
    out = []
    for item in texto.split(";"):
        item = " ".join(item.split())
        if item:
            *nome, g, n = item.split(" ")
            out.append(Coisa(" ".join(nome), g, n))
    return out


def palavras(texto):
    """'a; b c; d' → ['a', 'b c', 'd'] (uma lista de palavras é uma regra com moldes literais)."""
    return [" ".join(x.split()) for x in texto.split(";") if x.strip()]


# ---------------------------------------------------------------------------------------------
# As listas e as regras

LISTAS = {
    "horta.plantas": coisas("""tomateiros m p; alfaces f p; couves f p; pimentos m p; abóboras f p; morangueiros m p;
        framboesas f p; manjericão m s; salsa f s; coentros m p; hortelã f s; alecrim m s; sardinheiras f p; rosas f p;
        hortênsias f p; buganvília f s; limoeiro m s; laranjeira f s; oliveira f s; orquídeas f p; catos m p;
        tulipas f p; girassóis m p; favas f p; pepinos m p; cebolas f p; feijoeiros m p; figueira f s; videira f s;
        roseiras f p"""),
    "cozinha.pratos": coisas("""sopa de legumes f s; caldo verde m s; bacalhau com natas m s; bacalhau à brás m s;
        arroz de pato m s; arroz de marisco m s; bolo de laranja m s; bolo de cenoura m s; tarte de maçã f s;
        pataniscas f p; empadão m s; lasanha f s; arroz doce m s; mousse de manga f s; pão caseiro m s;
        frango assado m s; salada de grão f s; açorda f s; caldeirada f s; cozido m s; pastéis de bacalhau m p;
        feijoada f s; leite-creme m s; sopa de peixe f s; panquecas f p; bolo de iogurte m s; quiche f s;
        bolachas f p; polvo à lagareiro m s; migas f p"""),
    "cultura.ver": coisas("""série f s; série nova f s; série espanhola f s; série coreana f s; filme m s; filme novo m s;
        documentário m s; novela f s; peça f s; comédia f s; minissérie f s; programa de culinária m s"""),
    "cultura.ler": coisas("""livro m s; livro novo m s; romance m s; banda desenhada f s; biografia f s;
        livro de contos m s"""),
    "cultura.ouvir": coisas("""podcast m s; disco novo m s; programa de rádio m s; audiolivro m s"""),
    "casa.coisas": coisas("""máquina de lavar f s; frigorífico m s; esquentador m s; forno m s; aquecedor m s;
        máquina da loiça f s; televisão f s; secador m s; aspirador m s; micro-ondas m s; torradeira f s;
        máquina do café f s; arca congeladora f s; exaustor m s; ar condicionado m s; desumidificador m s;
        campainha f s; computador m s; impressora f s; rádio m s"""),
}
LISTAS["cultura.todas"] = LISTAS["cultura.ver"] + LISTAS["cultura.ler"] + LISTAS["cultura.ouvir"]

REGRAS = {
    # --- comuns ---------------------------------------------------------------------------
    # Os enfeites têm pesos escritos: numa conversa a sério, a maior parte das frases não os tem.
    "ini": [(12, ""), (1, "Imagina que "), (1, "Sabes que "), (1, "Acredita que "), (1, "Olha, "), (1, "Pois é, "),
            (1, "Finalmente "), (1, "Afinal "), (1, "Então, ")],
    "trans": [(4, ""), (2, "Olha, "), (2, "Já agora, "), (1, "Mudando de assunto, "), (2, "Ah, e "), (1, "Sabes que "),
              (1, "De resto, ")],
    # Nenhuma ligação começa por "E " ou "Mas ": essas frases não levam bits (leitura.LIVRES).
    "lig": [(10, ""), (1, "Também "), (1, "Ainda por cima, "), (1, "Entretanto, "), (1, "Aliás, ")],
    # "Parece que" só com o que outros fizeram ou com coisas, nunca com o que eu fiz.
    "evid": ["Parece que ", "Pelos vistos ", "Ao que parece, "],
    "diz": palavras("""disse-me; contou-me; jura; garante; acha; diz; anda a dizer; ligou-me a dizer;
        mandou-me uma mensagem a dizer; escreveu-me a dizer"""),

    # --- horta ------------------------------------------------------------------------------
    "horta.nu": palavras("""tomate; alface; couve; pimento; abóbora; morango; framboesa; manjericão; salsa; coentros;
        hortelã; alecrim; tomilho; louro; cebolinho; sardinheira; hortênsia; alfazema; girassol; malmequer; limoeiro;
        laranjeira; figueira; roseira; oliveira"""),
    "horta.estado": ["lind«O:o/a/os/as»", "chei«O:o/a/os/as» de flores", "a crescer imenso", "a ficar amarel«O:o/a/os/as»",
                     "mais bonit«O:o/a/os/as» do que nunca", "um bocadinho trist«O:e/e/es/es»", "enorm«O:e/e/es/es»",
                     "a precisar de água", "a secar com o calor", "viços«O:o/a/os/as»", "chei«O:o/a/os/as» de bichinhos",
                     "a dar imenso", "um mimo", "uma maravilha", "a recuperar", "«O#melhor/melhores» do que eu esperava"],
    "horta.lugar": palavras("""na varanda; no quintal; no jardim; na horta; no terraço; à porta de casa; junto ao muro;
        ao pé da janela"""),
    "horta.obj": [
        "{O:horta.plantas} «O#está/estão» {horta.estado}",
        "{O:horta.plantas} já «O#deu/deram» [flor|fruto|sinal de vida|rebentos novos]",
        "[os caracóis comeram|os pássaros comeram|a chuva estragou|o vento partiu|o granizo estragou|o calor queimou|"
        "a geada queimou] {O:horta.plantas} tod«O:o/a/os/as»",
        "{O:horta.plantas} «O#pegou/pegaram» [sem problemas|lindamente|muito bem|finalmente]",
        "{O:horta.plantas} «O#precisa/precisam» de [mais sol|mais água|uma poda|um vaso maior|terra nova|outro sítio|"
        "mais cuidado|adubo]",
    ],
    "horta.facto": [
        "{horta.obj}",
        "{S} [plantou|pôs] {O:horta.plantas} {horta.lugar}",
        "{S} deu-me [um pé|uma muda|um raminho|umas sementes|um vaso] de {horta.nu}",
        "[reguei|podei|adubei] {O:horta.plantas} [finalmente|outra vez|com a ajuda {Q.de}|sozinh«EU:o/a»|à pressa|"
        "com todo o cuidado]",
        "mudei {O:horta.plantas} de vaso[| finalmente| outra vez| com a ajuda {Q.de}]",
        "tratei {O:horta.plantas.de} [finalmente|outra vez|com a ajuda {Q.de}|sozinh«EU:o/a»|à pressa|com todo o cuidado]",
        "[tenho|já tenho|ainda tenho] {O:horta.plantas.um} {horta.lugar}",
        "a horta {S.de} [está|anda] [uma maravilha|um mimo|cheia de cor|um bocado abandonada|um encanto|linda|enorme|"
        "cheia de bichos]",
        "{S} [percebe imenso|não percebe nada|sabe tudo] de [plantas|jardinagem|hortas|flores|árvores de fruto]",
    ],
    "horta.pergunta": ["Como «O#está/estão» {O.tu}?", "E {O.tu}, já «O#deu/deram» flor?", "Tens regado {O.tu}?",
                       "Ainda tens plantas na varanda?", "Já fizeste a tua horta?", "Queres umas sementes de {horta.nu}?"],

    # --- cozinha ----------------------------------------------------------------------------
    "cozinha.ficou": ["delicios«O:o/a/os/as»", "salgad«O:o/a/os/as»", "insoss«O:o/a/os/as»", "perfeit«O:o/a/os/as»",
                      "«O#divinal/divinais»", "ótim«O:o/a/os/as»", "um bocado cr«O:u/ua/us/uas»", "uma delícia",
                      "um desastre", "um sucesso", "«O#melhor/melhores» do que eu esperava", "«O#espetacular/espetaculares»"],
    "cozinha.obj": [
        "{O:cozinha.pratos} «O#ficou/ficaram» {cozinha.ficou}",
        "{O:cozinha.pratos} «O#desapareceu/desapareceram» [num instante|num ápice|sem deixar rasto|num abrir e fechar de olhos]",
        "[toda a gente adorou|a família toda adorou|os miúdos adoraram|ninguém quis|ninguém provou] {O:cozinha.pratos}",
        "ninguém resistiu {O:cozinha.pratos.a}",
        "a receita {O:cozinha.pratos.de} [é muito mais fácil do que parece|é um segredo de família|leva imenso tempo|"
        "tem um truque|é antiga|vem de um livro antigo]",
        "o forno [avariou|deixou de aquecer|apagou-se] a meio {O:cozinha.pratos.de}",
    ],
    "cozinha.facto": [
        "{cozinha.obj}",
        "[fiz|tentei fazer|experimentei fazer|acabei de fazer|fiz finalmente|aprendi a fazer] {O:cozinha.pratos.um}"
        "[| para a família| só para mim| com a receita {S.de}| para {Q}| sem receita| como a minha avó fazia]",
        "{S} [ensinou-me a fazer {O:cozinha.pratos.nu}|deu-me a receita {O:cozinha.pratos.de}|fez-me {O:cozinha.pratos.um}|"
        "trouxe-me {O:cozinha.pratos.um}|anda a aprender a fazer {O:cozinha.pratos.nu}|está a fazer {O:cozinha.pratos.um}]",
        "[descobri|encontrei] uma receita [ótima|incrível|facílima|antiga|da minha avó] de {O:cozinha.pratos.nu}",
        "[estou a fazer|vou fazer|apetece-me fazer|queria aprender a fazer] {O:cozinha.pratos.um}",
    ],
    "cozinha.pergunta": ["Ainda tens a receita {O.de}?", "Já experimentaste fazer {O.um}?", "Qual é o teu segredo para {O}?",
                         "Queres a receita?", "Tens alguma receita boa para me dar?"],

    # --- cultura ----------------------------------------------------------------------------
    "cultura.pred": ["incrível", "genial", "um bocado parad«O:o/a/os/as»", "muito bem feit«O:o/a/os/as»", "uma desilusão",
                     "«O#melhor/melhores» do que eu esperava", "lindíssim«O:o/a/os/as»", "um bocado estranh«O:o/a/os/as»",
                     "viciante", "demasiado comprid«O:o/a/os/as»", "fraquinh«O:o/a/os/as»", "uma maravilha",
                     "emocionante", "divertidíssim«O:o/a/os/as»"],
    "cultura.cauda": ["", " que {S} me recomendou", " de que te falei", " sem parar", " aos bocadinhos", " {S.com}",
                      " por causa {S.de}"],
    "cultura.obj": [
        "{O:cultura.todas} [é|está] {cultura.pred}",
        "o fim {O:cultura.todas.de} [deixou-me sem palavras|é de chorar|não faz sentido nenhum|é perfeito|"
        "desiludiu-me imenso|apanhou-me de surpresa]",
        "a personagem principal {O:cultura.ver.de} [é irritante|é adorável|ficou mal escrita|é o melhor de tudo]",
    ],
    "cultura.facto": [
        "{cultura.obj}",
        "a personagem principal {O:cultura.ver.de} lembra-me {Q}",
        "[fiquei viciad«EU:o/a» {O:cultura.todas.em}|não consigo parar de pensar {O:cultura.todas.em}|adorei {O:cultura.todas}|"
        "detestei {O:cultura.todas}|achei {O:cultura.todas} um bocado lent«O:o/a/os/as»|chorei imenso com {O:cultura.todas}|"
        "ri-me imenso com {O:cultura.todas}|adormeci a meio {O:cultura.todas.de}|não percebi o fim {O:cultura.todas.de}]",
        "{S} [recomendou-me {O:cultura.todas}|emprestou-me {O:cultura.ler}|falou-me imenso {O:cultura.todas.de}|"
        "não se cala com {O:cultura.todas}|está viciad«S:o/a» {O:cultura.todas.em}|achou {O:cultura.todas} genial|"
        "odiou {O:cultura.todas}|ofereceu-me {O:cultura.ler}]",
        "[estou a ver|ando a ver|comecei a ver|acabei de ver|voltei a ver|vi finalmente] {O:cultura.ver}{cultura.cauda}",
        "[estou a ler|ando a ler|comecei a ler|acabei de ler|voltei a ler|li finalmente] {O:cultura.ler}{cultura.cauda}",
        "[estou a ouvir|ando a ouvir|comecei a ouvir|descobri] {O:cultura.ouvir}{cultura.cauda}",
    ],
    "cultura.pergunta": ["Já conheces {O}?", "O que achaste {O.de}?", "Em que parte vais?", "Queres que te empreste {O}?",
                         "Conheces alguma série boa?"],

    # --- animais ----------------------------------------------------------------------------
    "animais.sitio": palavras("""em cima da roupa lavada; no sofá; ao sol; dentro do armário; em cima do teclado;
        numa caixa de cartão; no cesto da roupa; na varanda; debaixo da mesa; em cima do frigorífico; à porta da rua;
        dentro do lava-loiça; no meio das almofadas; em cima da máquina de lavar; no tapete da entrada"""),
    "animais.sitio_meu": palavras("""na minha cama; no meu colo; em cima da minha mala; em cima do meu casaco"""),
    "animais.coisa": palavras("""um copo; o vaso da sala; o comando da televisão; uma planta; um novelo de lã;
        os auscultadores; um chinelo; a almofada nova; o jornal; a toalha da mesa; um sapato; a cortina; o tapete;
        a caixa dos lenços; uma luva; o cachecol"""),
    "animais.coisa_minha": palavras("""as minhas meias; o meu casaco; os meus óculos; a minha mala"""),
    "animais.estado": ["cada vez mais gord«A:o/a»", "muito mimad«A:o/a»", "chei«A:o/a» de energia", "mais calm«A:o/a»",
                       "muito brincalh«A:ão/ona»", "insuportável", "com um apetite enorme", "preguiços«A:o/a»", "carente",
                       "esquisit«A:o/a» com a comida", "a perder pelo", "lindíssim«A:o/a»"],
    "animais.gosto": palavras("""a escova; o banho; a ração nova; os brinquedos novos; a caixa de cartão; a manta do sofá;
        o veterinário; as visitas; o aspirador; a chuva; o secador; os pássaros da varanda; o meu casaco;
        a almofada do sofá"""),
    "animais.obj": [
        "{A} [dormiu|passou o dia|instalou-se] {animais.sitio}",
        "{A} [partiu|deitou ao chão|levou|escondeu|roeu|destruiu|desfez|arranhou] {animais.coisa}",
        "{A} [anda|está] {animais.estado}",
        "{A} [adora|detesta|não larga] {animais.gosto}",
        "{A} «A~miou/ladrou» [imenso|sem parar|para o pássaro da janela|ao vizinho|quando ouviu a campainha|"
        "para a porta]",
        "{A} [aprendeu a abrir|descobriu como abrir] [a porta da varanda|o armário da comida|a gaveta das meias|"
        "a janela da cozinha|a porta do quarto]",
        "{A} foi parar [ao quintal do vizinho|ao telhado|ao jardim da frente|a casa da vizinha|à rua|à varanda de baixo]",
        "{A} fugiu para [o quintal do vizinho|o telhado|o jardim da frente|a rua|debaixo da cama|dentro do armário]",
        "{A} [fez|inventou] uma brincadeira nova com {animais.coisa}",
    ],
    "animais.facto": [
        "{animais.obj}",
        "{A} [dormiu|passou o dia|instalou-se] {animais.sitio_meu}",
        "{A} [partiu|deitou ao chão|levou|escondeu|roeu|desfez|arranhou] {animais.coisa_minha}",
        "{A} não me [deixa|deixou] [trabalhar|dormir|ler em paz|sair de casa|fechar a porta|arrumar a roupa|estender a roupa]",
        "{A} «A~miou/ladrou» até eu acordar",
        "levei {A} ao veterinário e [está tudo bem|não é nada|precisa de dieta|tem de tomar um xarope|portou-se lindamente|"
        "fez um escândalo|apanhou um susto|ficou amu«A:ado/ada»]",
        "[encontrei|apanhei] {A} [a dormir|a brincar|a comer|a esconder-se|a fazer asneiras|enrolad«A:o/a»] {animais.sitio}",
        "{S} [ficou apaixonad«S:o/a» {A.por}|tem imenso medo {A.de}|trouxe um brinquedo para {A}|quer levar {A} para casa|"
        "mandou beijinhos para {A}|não acredita no tamanho {A.de}]",
    ],
    "animais.pergunta": ["Como está {A}?", "E {A}, já está melhor?", "{A} ainda faz asneiras?", "Tens fotografias {A.de}?"],

    # --- casa -------------------------------------------------------------------------------
    "casa.avaria": ["avariou outra vez", "começou a fazer um barulho esquisito", "deixou de funcionar", "está a dar o berro",
                    "não para de apitar", "encravou", "está a fazer das suas", "está nas últimas",
                    "desliga-se sozinh«O:o/a/os/as»", "está cada vez mais lent«O:o/a/os/as»"],
    "casa.arranjo": ["voltou a funcionar", "ficou como nov«O:o/a/os/as»", "já funciona outra vez", "está impecável"],
    "casa.obj": [
        "{O:casa.coisas} [{casa.avaria}|{casa.arranjo}]",
        "o vizinho de cima [anda em obras|está a renovar a casa|deixou a água a correr|mudou-se|tem um cão novo|"
        "está a pintar a fachada]",
        "a casa [está|anda] [um caos|uma confusão|de pernas para o ar|um brinco|cheia de caixas|irreconhecível|"
        "mais arrumada|um forno com este calor]",
        "{O:casa.coisas} {casa.avaria} [e o técnico não aparece|e ninguém sabe porquê|mesmo a meio do banho|como sempre]",
    ],
    "casa.facto": [
        "{casa.obj}",
        "{O:casa.coisas} {casa.avaria} e eu já não sei o que fazer",
        "pintei [a sala|o quarto|a cozinha|o corredor|a varanda|a casa de banho] de [azul|verde|amarelo|cinzento|"
        "cor-de-rosa|bege]",
        "mudei os móveis [da sala|do quarto|do escritório]",
        "arrumei finalmente [o sótão|a garagem|a arrecadação|o roupeiro|a despensa|as gavetas]",
        "pendurei [os quadros|as cortinas|o espelho|as prateleiras]",
        "montei [a estante|a cama nova|o roupeiro|a secretária]",
        "{S} [ajudou-me a|ensinou-me a] [pintar a sala|montar a estante|arranjar {O:casa.coisas}|mudar os móveis|"
        "arrumar o sótão|pendurar os quadros]",
        "[arranjei|consegui arranjar|finalmente arranjei|tentei arranjar] {O:casa.coisas}[| sozinh«EU:o/a»| com a ajuda {S.de}|"
        " com um vídeo]",
    ],
    "casa.pergunta": ["Já acabaste as obras?", "Como ficou a sala?", "Ainda tens problemas com {O}?",
                      "Conheces algum técnico bom?"],

    # --- rua (passeios, praia, tempo) ---------------------------------------------------------
    "rua.sitio": palavras("""à beira-rio; para a serra; à praia; ao parque; pela baixa; até ao farol; pela marginal;
        ao jardim botânico; pelo pinhal; pelo campo; até ao castelo; pela costa"""),
    "rua.obj": [
        "[o mar estava bravo|o mar estava um espelho|o mar estava gelado|a praia estava cheia|a praia estava vazia|"
        "a praia estava linda|o rio estava cheio|o parque estava cheio de gente|a serra estava cheia de nevoeiro|"
        "a marginal estava cheia de gente|a água estava gelada|a areia estava a escaldar]",
        "está [um frio de rachar|um calor insuportável|um vento horrível|um tempo maravilhoso|imenso nevoeiro|"
        "uma humidade terrível]",
        "[choveu|ventou|trovejou] [imenso por aqui|imenso cá na zona|sem parar|o tempo todo|como nunca]",
        "[não há|nunca vi] [ninguém na praia|tanta gente na rua|tanto trânsito|um céu assim|um mar assim|tantas gaivotas]",
        "[a praia|a serra|a marginal|a baixa] estava [cheia de gente|cheia de turistas|vazia|lindíssima|cheia de bicicletas]",
        "[o parque|o jardim|o pinhal|o miradouro|o passeio] estava [cheio de gente|cheio de turistas|vazio|lindíssimo|"
        "cheio de famílias]",
        "o vento [levou|virou|partiu] [o guarda-chuva|o chapéu|as cadeiras|o toldo do café|os vasos da varanda] "
        "[à vizinha|ao senhor da frente|a meio da rua|outra vez]",
        "[as árvores|os jacarandás|as laranjeiras da rua|as cerejeiras|as glicínias] já estão em flor",
    ],
    "rua.facto": [
        "{rua.obj}",
        "fui [dar uma volta|caminhar|correr|passear|andar de bicicleta] {rua.sitio}[| {S.com}| sozinh«EU:o/a»| com a família|"
        " {A.com}]",
        "apanhei [uma molha|um escaldão|uma constipação|um susto] [na praia|no parque|a caminho de casa|na serra|à beira-rio]",
        "{S} [descobriu|mostrou-me] [um caminho novo|um miradouro incrível|uma praia escondida|um jardim lindíssimo|"
        "um trilho na serra|uma praia sem ninguém]",
        "[vi|encontrei] [uns golfinhos|um arco-íris enorme|imensas gaivotas|um barco antigo|uma raposa|uns patos|um ninho]",
        "andei imenso [pela cidade|pela serra|à beira-mar|pelo campo|pelas ruas antigas|pelo bairro]",
        "[tenho andado|ando] a [caminhar|correr|nadar|andar de bicicleta|fazer caminhadas][ imenso| bastante| {S.com}|"
        " sozinh«EU:o/a»]",
    ],
    "rua.pergunta": ["Tens ido à praia?", "Aí também está frio?", "Ainda corres?", "Conheces algum trilho bom?"],

    # --- saúde ------------------------------------------------------------------------------
    "saude.estado": ["um bocado constipad«X:o/a»", "com dores de costas", "chei«X:o/a» de tosse", "mort«X:o/a» de cansaço",
                     "muito melhor",
                     "com a garganta inflamada", "com alergias", "com insónias", "com dores de cabeça", "sem voz"],
    "saude.facto": [
        "[ando|estou|fiquei] {saude.estado.EU}",
        "{S} [anda|está|ficou] {saude.estado.S}",
        "{S} [torceu|partiu|magoou] [o pé|o pulso|o joelho|o braço|o tornozelo|o ombro]",
        "fui ao médico e [não é nada|está tudo bem|tenho de fazer análises|tenho de descansar|é só uma constipação|"
        "tenho de fazer fisioterapia]",
        "[o chá de limão|o mel|o descanso|a fisioterapia|a natação|o ioga] [está a ajudar imenso|fez milagres|"
        "não está a resultar|é a melhor coisa]",
        "[comecei|voltei] a [fazer ginástica|nadar|correr|fazer ioga|andar a pé|fazer pilates]",
        "{S} [está|anda] a recuperar [lindamente|devagarinho|melhor do que se esperava|aos poucos]",
        "{S} [foi operad«S:o/a» ao|anda com problemas no|fez uma radiografia ao|está a tratar do] [joelho|ombro|pé|pulso|"
        "braço|tornozelo]",
        "[o médico|a médica|o fisioterapeuta|a enfermeira] [disse-me|garantiu-me|explicou-me] que [não é nada|é só cansaço|"
        "tenho de descansar|está tudo bem|vai passar|preciso de férias]",
        "[apanhei|fiquei com] [uma constipação|uma gripe|uma alergia|uma dor de garganta|uma tosse horrível|uma dor nas costas]",
        "{S} [apanhou|ficou com] [uma constipação|uma gripe|uma alergia|uma dor de garganta|uma tosse horrível|"
        "uma dor nas costas]",
    ],
    "saude.obj": [
        "[o chá de limão|o mel|o descanso|a fisioterapia|a natação|o ioga] [está a ajudar imenso|fez milagres|"
        "não está a resultar|é a melhor coisa]",
        "[a gripe|a constipação|a alergia|a tosse] [anda a atacar toda a gente|não passa|já passou|voltou]",
    ],
    "saude.pergunta": ["Já estás melhor?", "Como vai {S.ele} do pé?", "Já foste ao médico?", "Tens dormido melhor?"],

    # --- sem bits ---------------------------------------------------------------------------
    "geral.pergunta": ["E tu, como estás?", "E por aí, como vão as coisas?", "Contas-me as tuas novidades?", "Como vai a vida?",
                       "E a família, está boa?", "Tudo bem contigo?"],
}

TEMAS = ["horta", "cozinha", "cultura", "animais", "casa", "rua", "saude"]

# Proibidas na conversa, além da lista do poema (CancioneiroTest.BANNED, lida pelo teste): dias,
# partes do dia, encontros, convites, festas e refeições (são marcar), e números por extenso.
CONVERSA_PROIBIDAS = set("""
hoje ontem amanhã semana semanas manhã manhãs tarde tardes noite noites madrugada logo encontro encontros
encontrar combinar combinado combinamos convite convites convidar convidei bora festa jantar almoço lanche
aniversário duas onze doze vinte trinta cinquenta cento dúzia primeiro primeira segundo terceiro terceira
""".split())

# Continuações sem bits: começam por "E" ou "Mas" e falam do mesmo (a pessoa, a coisa, o animal).
# É aqui que o fio aguenta: uma frase sobre a mesma coisa tem poucas variantes e não chegaria
# para os bits, por isso não leva nenhum.
REGRAS.update({
    "horta.mais": ["E {S.ele} tod«S:o/a» orgulhos«S:o/a»", "Mas eu não percebo nada de plantas", "E a culpa foi da chuva",
                   "Mas não desisto", "E já «O#deu/deram» flor", "Mas «O#precisa/precisam» de mais sol",
                   "E a minha avó diz que é da lua", "Mas o vizinho tem uma horta muito melhor",
                   "E os caracóis andam por todo o lado"],
    "cozinha.mais": ["E a receita é da minha avó", "Mas ficou um bocado salgad«O:o/a/os/as»", "E {S.ele} repetiu",
                     "E não sobrou nada", "Mas para a próxima ponho menos sal", "E a cozinha ficou num caos",
                     "Mas valeu a pena", "E ainda tenho imenso no frigorífico"],
    "cultura.mais": ["E o fim é incrível", "Mas não te vou contar nada", "E a banda sonora é linda",
                     "Mas tens de ver desde o início", "E {S.ele} também está viciad«S:o/a»",
                     "Mas a meio fica um bocado parad«O:o/a/os/as»", "E já vou a meio", "Mas não é para toda a gente"],
    "animais.mais": ["E agora está a dormir como um anjo", "Mas é impossível zangar-me {A.com}",
                     "E ainda por cima fica a olhar para mim", "Mas eu adoro-«A:o/a»", "E faz sempre aquela cara de inocente",
                     "Mas está cada vez mais espert«A:o/a»", "E o veterinário diz que está ótim«A:o/a»"],
    "casa.mais": ["E o técnico nunca mais aparece", "Mas já está quase tudo arrumado", "E ficou lindíssimo",
                  "Mas ainda falta imenso", "E a casa toda cheira a tinta", "Mas não há paciência para mais",
                  "E eu sem saber o que fazer"],
    "rua.mais": ["E estava um vento enorme", "Mas valeu imenso a pena", "E voltei tod«EU:o/a» molhad«EU:o/a»",
                 "Mas soube mesmo bem", "E o mar estava lindíssimo", "Mas estou mort«EU:o/a» de cansaço",
                 "E vi imensas gaivotas"],
    "saude.mais": ["Mas já estou melhor", "E {S.ele} também", "Mas isto passa", "E ainda por cima tenho imenso trabalho",
                   "Mas não é nada de grave", "E o médico mandou-me descansar"],
    "geral.mais": ["Mas enfim, é a vida", "E eu a achar que já tinha visto tudo", "Mas olha, faz parte", "E ainda bem"],
})

# As regras que o planeador usa: abertura do primeiro bloco, dos outros, e continuação com bits.
# Pesos escritos: o discurso indireto ("ela diz que") tem tantas variantes que, pesado pelo tamanho,
# tomava conta de tudo.
for _t in TEMAS:
    _obj = "{" + _t + ".obj}"
    REGRAS[f"{_t}.abre1"] = [(3, "{ini}{" + _t + ".facto}"), (1, "{S} {diz} que " + _obj)]
    REGRAS[f"{_t}.abre2"] = [(3, "{trans}{" + _t + ".facto}"), (1, "{trans}{S} {diz} que " + _obj)]
    REGRAS[f"{_t}.continua"] = [(6, "{lig}{" + _t + ".facto}"), (3, "{lig}{S.ele} {diz} que " + _obj), (2, "{evid}" + _obj)]

# Frases curtas (menos de três palavras): não levam bits.
ENCHER = {
    "saudacao": ["Olá!", "Olá", "Então?", "Boas!", "Ei!", "Viva!", "Olá olá"],
    "reacao": ["Que giro!", "A sério?", "Que bom!", "Que pena", "Não acredito!", "Que chatice", "Uau", "Imagino", "Boa!",
               "Fixe!"],
    "resposta": ["Sim!", "Ainda não", "Claro!", "Assim assim", "Sim sim", "Pois", "Já!"],
    "apoio": ["Pois", "Enfim", "Imagina", "Sim sim", "Pois é", "Bem"],
    "despedida": ["Beijinhos", "Bjs", "Um beijinho", "Abraço", "Um abraço", "Beijos"],
}
RISOS = ["Ahah", "Ahahah", "Eheh", "Haha"]
EMOJIS = ["😂", "😅", "😊", "🙈", "❤️"]


# ---------------------------------------------------------------------------------------------
# Os moldes

FORMAS_COISA = ("um", "de", "em", "a", "com", "por", "tu", "eu", "nu")


def lista_forma(s):
    """'cozinha.pratos.um' → ('cozinha.pratos', 'um'); 'horta.plantas' → ('horta.plantas', '')."""
    lista, _, f = s.rpartition(".")
    return (lista, f) if f in FORMAS_COISA else (s, "")


_PARTE = re.compile(r"\[|\]|\||\{[^{}]*\}|«[^«»]*»|[^\[\]|{}«»]+")


def compilar(molde):
    toks = _PARTE.findall(molde)
    if "".join(toks) != molde:
        raise ValueError(f"molde com carateres soltos: {molde!r}")
    pos = 0

    def seq(dentro):
        nonlocal pos
        partes = []
        while pos < len(toks):
            t = toks[pos]
            if t == "[":
                pos += 1
                alts = [seq(True)]
                while pos < len(toks) and toks[pos] == "|":
                    pos += 1
                    alts.append(seq(True))
                if pos >= len(toks) or toks[pos] != "]":
                    raise ValueError(f"falta ']' em {molde!r}")
                pos += 1
                partes.append(("alt", alts))
            elif t in ("|", "]"):
                if not dentro:
                    raise ValueError(f"'{t}' solto em {molde!r}")
                return ("seq", partes)
            elif t.startswith("{"):
                partes.append(("ref", t[1:-1]))
                pos += 1
            elif t.startswith("«"):
                partes.append(("conc", t[1:-1]))
                pos += 1
            else:
                partes.append(("lit", t))
                pos += 1
        return ("seq", partes)

    arv = seq(False)
    if pos != len(toks):
        raise ValueError(f"molde mal fechado: {molde!r}")
    return arv


class Gramatica:
    def __init__(self, regras=REGRAS, listas=LISTAS):
        self.listas = listas
        self.regras = {}
        for nome, moldes in regras.items():
            pesos = [m[0] if isinstance(m, tuple) else None for m in moldes]
            arvs = [compilar(m[1] if isinstance(m, tuple) else m) for m in moldes]
            self.regras[nome] = (arvs, pesos if any(p is not None for p in pesos) else None)
        self._tam = {}

    # Tamanho: quantas frases diferentes (contando derivações) cada nó dá.
    def tamanho(self, no):
        k = no[0]
        if k == "seq":
            t = 1
            for p in no[1]:
                t *= self.tamanho(p)
            return t
        if k == "alt":
            return sum(self.tamanho(a) for a in no[1])
        if k in ("lit", "conc"):
            return 1
        return self.tamanho_ref(no[1])

    def tamanho_ref(self, nome):
        if nome in self._tam:
            return self._tam[nome]
        if nome in ("S", "Q", "O", "A") or nome[:2] in ("S.", "Q.", "O.", "A."):
            t = 1
        elif nome.startswith("O:"):
            t = len(self.listas[lista_forma(nome[2:])[0]])
        else:
            regra, _ = self._regra_e_sujeito(nome)
            arvs, _ = self.regras[regra]
            t = sum(self.tamanho(a) for a in arvs)
        self._tam[nome] = t
        return t

    def _regra_e_sujeito(self, nome):
        """'saude.estado.EU' → ('saude.estado', 'EU'): uma regra com «X:..» que concorda com quem se diz."""
        if nome in self.regras:
            return nome, None
        regra, _, x = nome.rpartition(".")
        if regra in self.regras and x in ("EU", "TU", "S", "Q", "A"):
            return regra, x
        raise KeyError(f"regra desconhecida: {nome}")

    # Sorteio
    def sortear(self, nome, est, rng):
        regra, x = self._regra_e_sujeito(nome)
        arvs, pesos = self.regras[regra]
        if pesos:
            no = rng.choices(arvs, weights=[p if p is not None else 1 for p in pesos])[0]
        else:
            no = rng.choices(arvs, weights=[self.tamanho(a) for a in arvs])[0]
        antigo = est.x
        if x:
            est.x = x
        try:
            return self._sortear_no(no, est, rng)
        finally:
            est.x = antigo

    def _sortear_no(self, no, est, rng):
        k = no[0]
        if k == "lit":
            return no[1]
        if k == "seq":
            return "".join(self._sortear_no(p, est, rng) for p in no[1])
        if k == "alt":
            alts = no[1]
            return self._sortear_no(rng.choices(alts, weights=[self.tamanho(a) for a in alts])[0], est, rng)
        if k == "conc":
            return est.concorda(no[1])
        return self._ref(no[1], est, rng)

    # Distribuição exata (para medir a entropia de cada posição; o sorteio acima tem de dar o mesmo)
    def distribuicao(self, nome, est, normalizar):
        """{frase normalizada: probabilidade} de tudo o que a regra dá neste estado, depois dos pronomes."""
        out = {}
        for txt, p, _, _ in self._enum_ref(nome, est, est.O):
            n = normalizar(proclise(txt))
            out[n] = out.get(n, 0.0) + p
        return out

    def _enum_no(self, no, est, O):
        k = no[0]
        if k == "lit":
            return [(no[1], 1.0, O, False)]
        if k == "conc":
            antigo, est.O = est.O, O
            try:
                return [(est.concorda(no[1]), 1.0, O, False)]
            finally:
                est.O = antigo
        if k == "alt":
            tams = [self.tamanho(a) for a in no[1]]
            tot = sum(tams)
            return [(t, p * w / tot, O2, m) for a, w in zip(no[1], tams) for t, p, O2, m in self._enum_no(a, est, O)]
        if k == "seq":
            parciais = [("", 1.0, O, False)]
            for parte in no[1]:
                parciais = [(t1 + t2, p1 * p2, O2, m1 or m2) for t1, p1, O1, m1 in parciais
                            for t2, p2, O2, m2 in self._enum_no(parte, est, O1)]
            return parciais
        return self._enum_ref(no[1], est, O)

    def _enum_ref(self, nome, est, O):
        if nome == "S" or nome.startswith("S."):
            est.menciona_S = False
            t = est.forma_S(nome[2:])
            return [(t, 1.0, O, est.menciona_S)]
        if nome == "Q" or nome.startswith("Q."):
            return [(est.Q.forma(nome[2:], est.quem), 1.0, O, False)]
        if nome == "A" or nome.startswith("A."):
            return [(est.ctx.animal.forma(nome[2:]), 1.0, O, False)]
        if nome == "O" or nome.startswith("O."):
            return [(O.forma(nome[2:]), 1.0, O, False)]
        if nome.startswith("O:"):
            lista, forma = lista_forma(nome[2:])
            itens = self.listas[lista]
            return [(c.forma(forma), 1.0 / len(itens), c, False) for c in itens]
        regra, x = self._regra_e_sujeito(nome)
        arvs, pesos = self.regras[regra]
        ws = [p if p is not None else 1 for p in pesos] if pesos else [self.tamanho(a) for a in arvs]
        tot = sum(ws)
        antigo = est.x
        if x:
            est.x = x
        try:
            return [(t, p * w / tot, O2, m) for a, w in zip(arvs, ws) for t, p, O2, m in self._enum_no(a, est, O)]
        finally:
            est.x = antigo

    def _ref(self, nome, est, rng):
        if nome == "S" or nome.startswith("S."):
            return est.forma_S(nome[2:])
        if nome == "Q" or nome.startswith("Q."):
            return est.Q.forma(nome[2:], est.quem)
        if nome == "A" or nome.startswith("A."):
            return est.ctx.animal.forma(nome[2:])
        if nome == "O" or nome.startswith("O."):
            return est.O.forma(nome[2:])
        if nome.startswith("O:"):
            lista, forma = lista_forma(nome[2:])
            est.O = rng.choice(self.listas[lista])
            return est.O.forma(forma)
        return self.sortear(nome, est, rng)


# ---------------------------------------------------------------------------------------------
# O contexto do par e o estado de cada mensagem

@dataclass
class Estilo:
    maiusculas: bool = True
    ponto: str = "completo"  # "completo", "leve" (sem ponto no fim de cada balão) ou "linhas" (uma frase por linha)
    riso: str = ""           # "" = sem riso
    emoji: float = 0.0
    acentos: bool = True
    enchimento: float = 0.15  # probabilidade de uma frase curta depois de cada frase com bits


ESTILO_LEGENDAS = Estilo()  # o mais parecido com o corpus de referência (legendas): para o detetor


@dataclass
class Contexto:
    amigos: list
    familia: dict
    animal: Animal
    temas: list
    genero: dict
    estilo: dict = field(default_factory=dict)

    def pessoas(self, quem):
        outro = "B" if quem == "A" else "A"
        return self.amigos + self.familia[quem] + self.familia[outro]


def contexto(semente, estilo=None):
    rng = random.Random(f"contexto:{semente}")
    nf, nm = rng.sample(NOMES_F, 3), rng.sample(NOMES_M, 3)
    amigos = [Pessoa(n, "f") for n in nf[:2]] + [Pessoa(nm[0], "m")]
    if rng.random() < 0.5:
        amigos = [Pessoa(nf[2], "f")] + [Pessoa(n, "m") for n in nm[1:]]
    fam = rng.sample(FAMILIA, 4)
    familia = {"A": [Pessoa(n, g, "A") for n, g in fam[:2]], "B": [Pessoa(n, g, "B") for n, g in fam[2:]]}
    nome, g, esp = rng.choice(ANIMAIS)
    animal = Animal(rng.choice(NOMES_ANIMAL), g, esp, rng.choice("AB"))
    temas = rng.sample(TEMAS, 4)
    genero = {"A": rng.choice("fm"), "B": rng.choice("fm")}
    est = {}
    for q in "AB":
        if estilo is not None:
            est[q] = estilo
        else:
            est[q] = Estilo(maiusculas=rng.random() < 0.6, ponto=rng.choice(["completo", "leve", "linhas"]),
                            riso=rng.choice(RISOS + [""]), emoji=rng.choice([0.0, 0.1, 0.3]),
                            acentos=rng.random() < 0.8, enchimento=rng.choice([0.08, 0.15, 0.25]))
    return Contexto(amigos, familia, animal, temas, genero, est)


@dataclass
class Estado:
    ctx: Contexto
    quem: str
    S: Pessoa = None
    Q: Pessoa = None
    O: Coisa = None
    x: str = None  # com quem concordam os «X:..» de uma regra chamada como regra.EU / regra.S
    S_dito: bool = False      # já se disse o nome da pessoa neste bloco: daí em diante é "ele/ela"
    menciona_S: bool = False  # a frase em sorteio diz o nome

    def forma_S(self, forma):
        """O nome da pessoa (a primeira vez no bloco) ou o pronome (depois)."""
        p = self.S
        if self.S_dito:
            ele = "ela" if p.g == "f" else "ele"
            return {"": ele, "ele": ele, "dele": "d" + ele, "de": "d" + ele, "com": "com " + ele, "para": "para " + ele,
                    "por": "por " + ele, "em": "n" + ele}.get(forma, p.forma(forma, self.quem))
        self.menciona_S = True
        return p.forma({"ele": "", "dele": "de"}.get(forma, forma), self.quem)

    def _g(self, quem):
        if quem == "S":
            return self.S.g
        if quem == "Q":
            return self.Q.g
        if quem == "A":
            return self.ctx.animal.g
        if quem == "EU":
            return self.ctx.genero[self.quem]
        if quem == "TU":
            return self.ctx.genero["B" if self.quem == "A" else "A"]
        raise KeyError(quem)

    def concorda(self, spec):
        if "#" in spec:
            quem, formas = spec.split("#")
            sg, pl = formas.split("/")
            return sg if self.O.n == "s" else pl
        if "~" in spec:
            quem, formas = spec.split("~")
            gato, cao = formas.split("/")
            return gato if self.ctx.animal.especie == "gato" else cao
        quem, formas = spec.split(":")
        fs = formas.split("/")
        if quem == "X":
            quem = self.x
        if quem == "O":
            return fs[{"ms": 0, "fs": 1, "mp": 2, "fp": 3}[self.O.g + self.O.n]] if len(fs) == 4 else fs[0 if self.O.g == "m" else 1]
        return fs[0 if self._g(quem) == "m" else 1]


G = Gramatica()


def _sem_acentos(s):
    return "".join(c for c in unicodedata.normalize("NFD", s) if unicodedata.category(c) != "Mn")


def palavras_do_tema(tema):
    """As palavras que só aparecem nos moldes e nas listas de um tema (para perceber de que fala uma
    mensagem recebida)."""
    def do_tema(t):
        ws = set()
        for nome, (arvs, _) in G.regras.items():
            if nome.startswith(t + "."):
                for a in arvs:
                    ws |= set(re.findall(r"[a-zà-ü]{4,}", str(a).lower()))
        for nome, lista in LISTAS.items():
            if nome.startswith(t + "."):
                for c in lista:
                    ws |= set(re.findall(r"[a-zà-ü]{4,}", c.nome.lower()))
        return {_sem_acentos(w) for w in ws}
    todos = {t: do_tema(t) for t in TEMAS}
    outras = set().union(*(v for k, v in todos.items() if k != tema))
    return todos[tema] - outras


_PALAVRAS_TEMA = {t: palavras_do_tema(t) for t in TEMAS}


def tema_recebido(texto):
    """O tema do fim da mensagem recebida (as duas últimas linhas com frases compridas), ou do todo."""
    longas = [l for l in texto.split("\n") if len(l.split()) >= 3]
    return tema_de(" ".join(longas[-2:])) or tema_de(texto)


def tema_de(texto):
    """O tema de que mais fala um texto (pelas palavras de cada tema), ou None."""
    ws = set(_sem_acentos(texto.lower()).split())
    ws = {re.sub(r"[^a-z]", "", w) for w in ws}
    conta = {t: len(ws & v) for t, v in _PALAVRAS_TEMA.items()}
    melhor = max(conta, key=conta.get)
    return melhor if conta[melhor] >= 2 else None


# ---------------------------------------------------------------------------------------------
# Uma mensagem

MAIS = 0.3  # probabilidade de uma continuação sem bits depois de cada frase com bits

COISA_DO_TEMA = {"horta": "horta.plantas", "cozinha": "cozinha.pratos", "casa": "casa.coisas", "cultura": "cultura.todas"}


_ATRAI = {"que", "não", "nunca", "também", "já", "só", "sempre", "talvez", "quem", "onde", "quando", "porque", "nem"}
_ENCL = re.compile(r"\b([^\W\d_]+)-(me|te|se|lhe|lhes|nos|vos|o|a|os|as)\b")


def proclise(frase):
    """O pronome passa para antes do verbo quando, na mesma oração, há antes uma palavra que o puxa
    ("que", "não", "também"...), como se faz em Portugal: "parece que ela disse-me" → "parece que
    ela me disse"."""
    out, pos = [], 0
    for m in _ENCL.finditer(frase):
        trecho = re.split(r"[,;:.!?]", frase[:m.start()])[-1]
        if any(w.lower() in _ATRAI for w in re.findall(r"[^\W\d_]+", trecho)):
            out.append(frase[pos:m.start()] + m.group(2) + " " + m.group(1))
            pos = m.end()
    out.append(frase[pos:])
    return "".join(out)


def _capital(s, maiusculas):
    if not s:
        return s
    return (s[0].upper() if maiusculas else s[0].lower()) + s[1:]


def escrever_mensagem(ctx, quem, n, escolher, rng, recebida=None, estilo=None, com_fio=True, registo=None):
    """Uma mensagem de quem ("A" ou "B") com n frases que levam bits, cada uma escolhida por
    escolher(amostrar). Devolve o texto, com os balões em linhas. Se registo for uma lista, recebe o
    tema de cada bloco (para medir.py medir o fio).

    Com fio: cada bloco tem um tema e uma pessoa; uma resposta começa pelo tema da recebida.
    Sem fio (para comparar): tema e pessoa sorteados a cada frase, e nada segue a recebida."""
    est_txt = estilo or ctx.estilo[quem]
    est = Estado(ctx, quem)
    pessoas = ctx.pessoas(quem)
    baloes = []  # cada balão: lista de (texto, tipo), com tipo "bits", "curta" ou "pergunta"

    def curta(tipo):
        if tipo == "riso":
            return est_txt.riso or rng.choice(ENCHER["apoio"])
        return rng.choice(ENCHER[tipo])

    # Abertura
    if recebida is None:
        if rng.random() < 0.6:
            baloes.append([(curta("saudacao"), "curta")])
    elif com_fio and recebida.rstrip().endswith("?"):
        baloes.append([(curta("resposta"), "curta")])
    elif rng.random() < 0.6:
        baloes.append([(curta(rng.choice(["reacao", "riso"])), "curta")])

    # Os temas: o da recebida primeiro (o fio), depois os do par. O animal só é tema nas mensagens de
    # quem é o dono (o outro pergunta por ele).
    dono = ctx.animal.dono == quem
    primeiro = tema_recebido(recebida) if (recebida and com_fio) else None
    if primeiro == "animais" and not dono:
        baloes.append([(proclise(_capital(G.sortear("animais.pergunta", est, rng), True)), "pergunta")])
        primeiro = None
    meus = [t for t in ctx.temas if dono or t != "animais"] or ["horta"]
    ordem = ([primeiro] if primeiro else []) + [t for t in rng.sample(meus, len(meus)) if t != primeiro]
    restantes, b = n, 0
    while restantes > 0:
        tema = ordem[b % len(ordem)]
        if registo is not None:
            registo.append(tema)
        L = min(restantes, rng.choice([3, 4, 4, 5, 5, 6]))
        if 0 < restantes - L < 3:
            L = restantes
        est.S, est.Q = rng.sample(pessoas, 2)
        est.S_dito = False
        est.O = rng.choice(LISTAS[COISA_DO_TEMA[tema]]) if tema in COISA_DO_TEMA else None
        balao = []
        livres = set()
        for i in range(L):
            t = tema
            if not com_fio:
                t = rng.choice([x for x in TEMAS if dono or x != "animais"])
                est.S, est.Q = rng.sample(pessoas, 2)
                est.S_dito = False
            regra = f"{t}.abre{1 if b == 0 else 2}" if i == 0 else f"{t}.continua"

            def amostrar(regra=regra):
                est.menciona_S = False
                txt = proclise(G.sortear(regra, est, rng))
                return _capital(txt, True), (est.O, est.menciona_S)

            texto, (coisa, disse) = escolher(amostrar)
            est.O = coisa
            est.S_dito = est.S_dito or disse
            balao.append((texto, "bits"))
            # Continuação sem bits, sobre o mesmo (com fio), sem repetir uma que já saiu
            if com_fio and rng.random() < MAIS:
                for _ in range(20):
                    regra_mais = f"{t}.mais" if rng.random() < 0.85 else "geral.mais"
                    est.menciona_S = False
                    livre = proclise(_capital(G.sortear(regra_mais, est, rng), True))
                    if livre not in livres:
                        livres.add(livre)
                        est.S_dito = est.S_dito or est.menciona_S
                        balao.append((livre, "livre"))
                        break
            if rng.random() < est_txt.enchimento:
                baloes.append(balao)
                baloes.append([(curta(rng.choice(["riso", "apoio", "reacao"])), "curta")])
                balao = []
        # Uma pergunta sobre o tema do bloco (com fio; a coisa e a pessoa são as do bloco)
        if com_fio and tema != "animais" and rng.random() < 0.25 and \
                (tema not in COISA_DO_TEMA or est.O in LISTAS[COISA_DO_TEMA[tema]]):
            balao.append((proclise(_capital(G.sortear(f"{tema}.pergunta", est, rng), True)), "pergunta"))
        if balao:
            baloes.append(balao)
        restantes -= L
        b += 1

    # Fecho
    if not any(tp == "pergunta" for bl in baloes for _, tp in bl) and rng.random() < 0.4:
        baloes.append([(G.sortear("geral.pergunta", est, rng), "pergunta")])
    if rng.random() < 0.5:
        baloes.append([(curta("despedida"), "curta")])
    return compor(baloes, est_txt, rng)


def compor(baloes, est, rng):
    """O texto final: pontuação, maiúsculas, acentos e emojis conforme o estilo; um balão por linha
    (no estilo "linhas", uma frase por linha). Entre duas frases da mesma linha fica sempre um sinal
    de fim de frase, para quem lê as conseguir separar."""
    linhas_ = []
    for bl in baloes:
        partes = []
        for j, (txt, tp) in enumerate(bl):
            ultimo = j == len(bl) - 1
            if tp in ("bits", "livre") and txt[-1] not in ".!?…":
                if est.ponto == "completo" or (est.ponto == "leve" and not ultimo):
                    txt += "."
            partes.append(_capital(txt, est.maiusculas))
        if est.ponto == "linhas":
            linhas_.extend(partes)
        else:
            linhas_.append(" ".join(partes))
    if est.emoji:
        linhas_ = [l + " " + rng.choice(EMOJIS) if rng.random() < est.emoji else l for l in linhas_]
    texto = "\n".join(linhas_)
    if not est.acentos:
        texto = _sem_acentos(texto)
    return texto


_COLADA = re.compile(r"([^\W\d_]*)«([^«»]*)»([^\W\d_]*)")


def vocabulario():
    """Todas as palavras que o gerador pode escrever (para o adversário que tem a app). As palavras
    com concordância juntam o radical a cada terminação ("salgad«O:o/a/os/as»" dá salgado, salgada,
    salgados, salgadas); testes.py confere que cobre tudo o que as mensagens trazem."""
    ws = set()
    for nome, moldes in REGRAS.items():
        for m in moldes:
            m = m[1] if isinstance(m, tuple) else m
            m = re.sub(r"\{[^{}]*\}", " ", m)
            for antes, spec, depois in _COLADA.findall(m):
                for f in re.split(r"[:#~]", spec, maxsplit=1)[1].split("/"):
                    ws |= set(re.findall(r"[^\W\d_]+", antes + f + depois))
            ws |= set(re.findall(r"[^\W\d_]+", _COLADA.sub(" ", m)))
    for lista in LISTAS.values():
        for c in lista:
            ws |= set(re.findall(r"[^\W\d_]+", c.forma("") + " " + c.forma("um") + " " + c.forma("tu") + " " + c.forma("eu")))
    for x in NOMES_F + NOMES_M + NOMES_ANIMAL + [n for n, _ in FAMILIA] + [n for n, _, _ in ANIMAIS]:
        ws.add(x)
    for lst in list(ENCHER.values()) + [RISOS]:
        for f in lst:
            ws |= set(re.findall(r"[^\W\d_]+", f))
    for f in ("o", "a", "os", "as", "do", "da", "no", "na", "ao", "à", "pelo", "pela", "com", "para", "meu", "minha",
              "teu", "tua", "ela", "ele", "dela", "dele", "nela", "nele", "de", "um", "uma", "uns", "umas", "num", "numa",
              "dos", "das", "nos", "nas", "aos", "às", "pelos", "pelas", "meus", "minhas", "teus", "tuas"):
        ws.add(f)
    return {w.lower() for w in ws}
