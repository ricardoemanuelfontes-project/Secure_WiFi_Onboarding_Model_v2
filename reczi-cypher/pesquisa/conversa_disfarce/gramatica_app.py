#!/usr/bin/env python3
"""
A gramática da conversa na app (1.12, "Disfarçado: conversa"). Parte da do protótipo da fase 1
(gerador.py, que fica como foi medido) e acrescenta:

- três temas novos: futebol, política e trabalho;
- mais variantes na saúde, na rua e nos animais (eram pequenos de mais para k = 10: FASE1.md, tabela 1);
- a primeira pessoa sem género ("sozinho/sozinha" passa a "sem ajuda"): quem escreve é a pessoa real,
  e a app não sabe se é homem ou mulher.

A gramática NÃO é o formato: quem lê só faz o HMAC de cada frase (leitura.py, ideia B). Pode mudar
de uma versão para a outra sem as mensagens antigas deixarem de abrir.

Uso:
  python3 -I gramatica_app.py --verificar      palavras proibidas e tamanho de cada lugar com bits
  python3 -I gramatica_app.py --exportar F.kt  escreve o CavaqueiraGramatica.kt (não editar à mão)
"""
import copy
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import gerador as g  # noqa: E402

REGRAS = copy.deepcopy(g.REGRAS)
LISTAS = copy.deepcopy(g.LISTAS)


def trocar(regra, antes, depois):
    """Troca um pedaço de molde numa regra (tem de existir: um erro aqui quer dizer que o gerador mudou)."""
    feito = False
    novos = []
    for m in REGRAS[regra]:
        if isinstance(m, tuple):
            if antes in m[1]:
                m, feito = (m[0], m[1].replace(antes, depois)), True
        elif antes in m:
            m, feito = m.replace(antes, depois), True
        novos.append(m)
    if not feito:
        raise KeyError(f"{regra}: não encontrei {antes!r}")
    REGRAS[regra] = novos


# --- primeira pessoa sem género ---------------------------------------------------------------
trocar("horta.facto", "|sozinh«EU:o/a»|", "|sem ajuda|")
trocar("casa.facto", "| sozinh«EU:o/a»|", "| sem ajuda|")
trocar("rua.facto", "| sozinh«EU:o/a»|", "| sem companhia|")
trocar("rua.facto", "| sozinh«EU:o/a»]", "| sem companhia]")
# O animal é de um dos dois: quem não é o dono não passeia com ele.
trocar("rua.facto", "| com a família| {A.com}]", "| com a família| com o cão do vizinho]")
trocar("cultura.facto", "fiquei viciad«EU:o/a» {O:cultura.todas.em}", "fiquei fã {O:cultura.todas.de}")
trocar("rua.mais", "E voltei tod«EU:o/a» molhad«EU:o/a»", "E cheguei a casa a pingar")
trocar("rua.mais", "Mas estou mort«EU:o/a» de cansaço", "Mas estou de rastos")
trocar("saude.facto", "{saude.estado.EU}", "{saude.estado_eu}")
REGRAS["saude.estado_eu"] = ["com dores de costas", "com a garganta inflamada", "com alergias", "com insónias",
                             "com dores de cabeça", "sem voz", "muito melhor", "de rastos", "com tosse", "com febre",
                             "com o nariz entupido", "sem energia nenhuma"]

# --- mais variantes nos temas pequenos ------------------------------------------------------
REGRAS["saude.facto"] += [
    "{S} [começou a fazer dieta|anda a dormir melhor|já não tem dores|voltou a correr|anda a fazer fisioterapia|"
    "anda a nadar|começou a fazer ioga|deixou o açúcar|anda a beber mais água|anda a cuidar-se imenso]",
    "[estou a|ando a|comecei a|voltei a] [beber mais água|dormir melhor|comer melhor|fazer alongamentos|"
    "andar mais a pé|fazer exercício|cuidar mais de mim|deitar-me mais cedo]",
    "[o meu pai|a minha mãe|a minha avó|o meu avô|o meu tio|a minha tia|o meu irmão|a minha irmã] [está|anda] "
    "[muito melhor|a recuperar bem|com dores nas costas|com a tensão alta|com uma gripe|com imensa energia|"
    "a fazer fisioterapia|sem dores]",
    "a [médica|enfermeira|fisioterapeuta|dentista] [foi impecável|explicou tudo muito bem|é um amor|tem imensa paciência|"
    "mandou-me descansar|disse que não é nada]",
]
REGRAS["saude.obj"] = [
    "[o chá de limão|o mel|o descanso|a fisioterapia|a natação|o ioga] [está a ajudar imenso|fez milagres|"
    "não está a resultar|é a melhor coisa]",
    "[a gripe|a constipação|a alergia|a tosse|o pólen|a humidade|o frio] [anda a atacar toda a gente|não passa|"
    "já passou|voltou|deu cabo de mim|está insuportável]",
    "o centro de saúde [está|anda] [cheíssimo|impecável|sem médicos|cada vez melhor|uma confusão]",
    "[as análises|os exames|a radiografia|as consultas] [deram tudo bem|correram bem|vieram ótimas|ainda não chegaram]",
]
REGRAS["rua.facto"] += [
    "[fui|fomos] [ao jardim|ao miradouro|à praia|à serra|ao rio|ao parque|à aldeia] [ver o pôr do sol|apanhar ar|"
    "dar de comer aos patos|ver o mar|caminhar um bocado|tirar fotografias]",
    "o [céu|mar|rio|campo|jardim] estava [lindíssimo|cinzento|cheio de cor|um espetáculo|calmíssimo]",
    "[está|anda|tem estado] um tempo [esquisito|ótimo para passear|de praia|de inverno|maluco|péssimo]",
]
REGRAS["animais.facto"] += [
    "{A} [aprendeu|já sabe] a [dar a pata|sentar-se|ir buscar a bola|abrir a porta|subir para o sofá|pedir comida]",
    "{A} [dorme|passa o dia|fica] [a olhar pela janela|ao sol na varanda|enrolad«A:o/a» na manta|em cima do aquecedor|"
    "aos pés da cama|no meio da roupa]",
    "{A} [fez as pazes|anda a brincar|não se dá|implica] [com o gato da vizinha|com o cão do vizinho|com os pássaros|"
    "com a almofada nova|com as visitas|com o aspirador]",
]
REGRAS["animais.estado"] += ["enorme", "com um pelo lindo", "com a mania que manda", "cada vez mais espert«A:o/a»"]

# --- futebol ------------------------------------------------------------------------------
# Sem resultados (números), sem nomes de jogadores nem de clubes que são cidades, sem "marcar",
# "defesa", "cartão", "bilhete", "aposta", "claque", "intervalo", "tiro", "bomba", "ferro",
# "guarda-redes" e "banco" (CONVERSAS_REAIS.md, secção 2.1). "Os nossos" é a equipa de quem escreve.
LISTAS["futebol.equipas"] = g.coisas("""seleção f s; equipa f s; nossos m p; rapazes m p; miúdos m p;
    equipa feminina f s; seleção feminina f s; equipa dos miúdos f s""")
LISTAS["futebol.sitios"] = g.coisas("""estádio m s; bancada f s; café m s; sala f s; rua f s; casa toda f s""")
REGRAS.update({
    "futebol.obj": [
        "{O:futebol.equipas} «O#jogou/jogaram» [lindamente|muito mal|como nunca|uma miséria|com uma garra enorme|"
        "sem vontade nenhuma|um futebol bonito|ao ataque do princípio ao fim|muito melhor do que eu esperava|"
        "com o coração|aos tropeções|sem ideias nenhumas]",
        "{O:futebol.equipas} «O#ganhou/ganharam» [à rasca|com um golo no fim|sem espinhas|com toda a justiça|"
        "com muita sorte|de virada|sem merecer|com um golo de cabeça|com um golo lindíssimo|sem sofrer golos]",
        "{O:futebol.equipas} «O#perdeu/perderam» [sem merecer|com toda a justiça|mesmo no fim|com um golo de cabeça|"
        "sem jogar nada|outra vez|por culpa do árbitro|com um golo na própria baliza|depois de estar a ganhar]",
        "{O:futebol.equipas} «O#empatou/empataram» [outra vez|mesmo no fim|sem golos|à justa|com um golo de cabeça|"
        "sem merecer|depois de estar a perder|depois de estar a ganhar]",
        "{O:futebol.equipas} «O#levou/levaram» [uma goleada|uma cabazada|um banho de bola|um baile|uma lição|"
        "um susto enorme][| em casa| fora| sem reagir| do princípio ao fim]",
        "{O:futebol.equipas} «O#deu/deram» [um banho de bola|um baile|espetáculo|uma alegria enorme|um desgosto enorme|"
        "uma lição de futebol|tudo em campo][| aos adeptos| a toda a gente| à família toda]",
        "{O:futebol.equipas} [«O#vai/vão» ganhar tudo|não «O#ganha/ganham» nada|«O#está/estão» melhor«O#/es» do que nunca|"
        "«O#precisa/precisam» de um treinador novo|«O#merece/merecem» muito mais]",
        "o [treinador|capitão|avançado|médio|miúdo novo|árbitro|central|extremo] [esteve mal|esteve impecável|"
        "não viu nada|fez um jogo enorme|anda perdido|anda num grande momento|lesionou-se outra vez|voltou da lesão|"
        "foi o melhor em campo|desapareceu do jogo|não acertou uma]",
        "{O:futebol.sitios} [estava|ficou] [chei«O:o/a/os/as»|vazi«O:o/a/os/as»|em silêncio|ao rubro|uma loucura|"
        "a abarrotar]",
        "o golo [foi lindíssimo|foi de cabeça|foi um frango|foi mesmo no fim|foi um remate de longe|foi de livre|"
        "apareceu do nada|foi anulado|foi de calcanhar|foi um autogolo]",
        "a [época|liga|taça|seleção] [está|anda] [complicada|a correr lindamente|uma desilusão|cada vez mais renhida|"
        "melhor do que nunca|a dar-me cabo dos nervos]",
        "os adeptos [cantaram o jogo todo|assobiaram o treinador|aplaudiram de pé|não pararam de cantar|"
        "saíram tristíssimos|ficaram em êxtase]",
    ],
    "futebol.facto": [
        "{futebol.obj}",
        "[vi|fui ver|acompanhei|vi finalmente] o jogo [no café|em casa|no estádio|com a família|na televisão|"
        "no telemóvel|na rádio][| {S.com}| aos gritos| sem som| até ao fim]",
        "{S} [ficou rouc«S:o/a» de tanto gritar|não aguentou ver o fim|chorou com o golo|não percebe nada de futebol|"
        "só fala do jogo|ficou furios«S:o/a» com o árbitro|saltou do sofá no golo|anda doente pela bola|"
        "sabe a equipa toda de cor|discute com a televisão|tem a camisola nova|já não vê futebol]",
        "[saltei do sofá|gritei imenso|fiquei sem voz|quase me deu uma coisa|não consegui ver o fim|"
        "desliguei a televisão|tapei os olhos|abracei toda a gente] [no golo|no fim do jogo|com o golo deles|"
        "com o golo dos nossos|de nervos]",
        "o meu [pai|tio|irmão|avô|primo|cunhado] [não perde um jogo|sabe a equipa toda de cor|"
        "discute com o árbitro na televisão|ficou sem voz|chorou como uma criança|não fala de outra coisa|"
        "está insuportável com a vitória]",
        "já [não posso com|não aguento] [o nosso treinador|este árbitro|os comentadores de futebol|"
        "tanta conversa de futebol|esta época|tanto sofrimento]",
    ],
    "futebol.pergunta": ["Viste o jogo?", "O que achaste do jogo?", "Ainda acreditas no campeonato?",
                         "Vais ver o próximo jogo?", "Já viste o golo?", "Também sofreste?"],
    "futebol.mais": ["Mas para a próxima é que é", "E o árbitro não ajudou nada", "Mas pronto, é futebol",
                     "E o estádio a cantar o jogo todo", "Mas que sofrimento", "E eu quase sem unhas",
                     "Mas jogámos melhor", "E ainda falta imenso"],
})

# --- política -----------------------------------------------------------------------------
# Sem nomes, sem partidos, sem dinheiro (impostos, salários), sem juntar gente (manifestação,
# greve, campanha) e sem tribunais nem polícia: o governo, os debates, a câmara e a junta.
LISTAS["politica.coisas"] = g.coisas("""governo m s; parlamento m s; oposição f s; ministro m s; ministra f s;
    presidente da câmara m s; presidente da junta m s; deputados m p; políticos m p; câmara f s; junta f s""")
LISTAS["politica.media"] = g.coisas("""notícias f p; telejornal m s; comentadores m p; jornais m p;
    programas de debate m p""")
REGRAS.update({
    "politica.obj": [
        "{O:politica.coisas} [não «O#diz/dizem» nada de jeito|«O#anda/andam» perdid«O:o/a/os/as»|"
        "só «O#fala/falam» do mesmo|«O#está/estão» cada vez pior«O#/es»|«O#parece/parecem» uma novela|"
        "não «O#percebe/percebem» nada da vida real|«O#prometeu/prometeram» tudo e não «O#fez/fizeram» nada|"
        "«O#fugiu/fugiram» às perguntas todas|«O#voltou/voltaram» atrás outra vez|"
        "«O#anda/andam» em guerra com toda a gente|não «O#ouve/ouvem» ninguém]",
        "o debate [foi uma gritaria|foi uma vergonha|foi um tédio|não serviu para nada|foi melhor do que eu esperava|"
        "foi só ataques pessoais|não esclareceu nada|foi uma barulheira|foi um circo]",
        "os políticos [são todos iguais|prometem tudo e não fazem nada|não percebem nada da vida real|"
        "só aparecem na televisão quando lhes convém|vivem noutro mundo|não ouvem ninguém]",
        "a junta [arranjou finalmente|pintou|limpou|renovou|abandonou|mandou arranjar] [o jardim|a estrada|"
        "as passadeiras|o parque infantil|o passeio|a praça|o largo da igreja|a fonte]",
        "o presidente da câmara [prometeu arranjar|mandou arranjar|ainda não arranjou|esqueceu-se de arranjar] "
        "[a estrada|os buracos da rua|a iluminação da rua|o passeio da escola|a fonte da praça|o parque]",
        "o presidente da câmara [inaugurou|anda a mostrar a toda a gente|abriu finalmente] [a piscina municipal|"
        "o pavilhão novo|a biblioteca nova|o parque novo|a ciclovia|o centro de saúde novo]",
        "{O:politica.media} [«O#está/estão» cada vez pior«O#/es»|só «O#fala/falam» do mesmo|«O#tira/tiram»-me do sério|"
        "«O#é/são» uma tristeza|«O#exagera/exageram» em tudo|«O#deixa/deixam» qualquer pessoa deprimida]",
    ],
    "politica.facto": [
        "{politica.obj}",
        "[vi|estive a ver|apanhei|desliguei a meio|não consegui ver] o debate [na televisão|com o meu pai|"
        "sem paciência nenhuma|até ao fim|{S.com}|no telemóvel]",
        "{S} [discute política com toda a gente|não perde um debate|está cada vez mais revoltad«S:o/a»|"
        "já não liga a nada disso|anda a ler tudo sobre o governo|ficou furios«S:o/a» com o debate|"
        "grita com a televisão|acha que os políticos são todos iguais|quer ir para a junta|"
        "anda muito interessad«S:o/a» pela política]",
        "[já não tenho paciência para|deixei de ver|fujo de|desligo sempre|adormeço com] [os debates|as notícias|"
        "o telejornal|os comentadores|os programas de política|as entrevistas aos ministros]",
        "[ainda não sei|já sei|nem quero saber] em quem votar[| desta vez| para a câmara| para a junta]",
        "a [câmara|junta] [tirou|mudou|arranjou|pôs finalmente] [as árvores da praça|as flores da rotunda|"
        "os contentores do lixo|o parque infantil|as passadeiras|o coreto]",
    ],
    "politica.pergunta": ["Viste o debate?", "O que achaste do debate?", "Aí a junta já arranjou a estrada?",
                          "Ainda vês as notícias?", "Já sabes em quem vais votar?"],
    "politica.mais": ["Mas enfim, é sempre a mesma coisa", "E ninguém faz nada", "Mas não vale a pena chatear-me",
                      "E o meu pai a gritar com a televisão", "Mas pronto, há coisas piores",
                      "E as pessoas cada vez mais fartas", "E ninguém percebe nada"],
})

# --- trabalho -----------------------------------------------------------------------------
# Sem "reunião", sem salários, sem clientes nem entregas, sem horas nem prazos.
LISTAS["trabalho.coisas"] = g.coisas("""escritório m s; projeto novo m s; computador do trabalho m s; teletrabalho m s;
    equipa nova f s; empresa f s; cantina f s; impressora do escritório f s""")
LISTAS["trabalho.pessoas"] = g.coisas("""chefe m s; chefe nova f s; colega nova f s; colega novo m s; estagiário m s;
    estagiária f s""")
REGRAS.update({
    "trabalho.obj": [
        "{O:trabalho.coisas} [«O#está/estão»|«O#anda/andam»] [uma confusão|a correr bem|a correr mal|um caos|"
        "cada vez melhor|um descanso|impecáve«O#l/is»|irreconhecíve«O#l/is»|chei«O:o/a/os/as» de mudanças|"
        "um bocado parad«O:o/a/os/as»]",
        "{O:trabalho.pessoas} [«O#está/estão»|«O#anda/andam»] [insuportáve«O#l/is»|de mau humor|impecáve«O#l/is»|"
        "cada vez mais simpátic«O:o/a/os/as»|esquisit«O:o/a/os/as»|chei«O:o/a/os/as» de ideias|cansad«O:o/a/os/as»|"
        "a adorar o trabalho|de férias|em teletrabalho]",
        "o trabalho [está|anda] [uma loucura|mais calmo|a correr bem|a correr mal|cheio de mudanças|um descanso|"
        "um bocado parado|uma correria]",
        "{O:trabalho.pessoas} [é um amor|é impecável|é um bocado esquisit«O:o/a/os/as»|não para de falar|sabe imenso|"
        "ajuda toda a gente|tem imensa paciência|faz um café ótimo]",
        "a empresa [mudou de escritório|está a crescer imenso|anda a mudar tudo|fechou para férias|"
        "está cada vez melhor|mudou de chefe|renovou o escritório]",
    ],
    "trabalho.facto": [
        "{trabalho.obj}",
        "[tenho|ando com|estou com] [imenso trabalho|trabalho até ao pescoço|tanto trabalho|um projeto enorme|"
        "uma confusão no trabalho][| ultimamente| como nunca| em cima| outra vez]",
        "{S} [mudou de emprego|está a adorar o trabalho novo|anda chei«S:o/a» de trabalho|foi promovid«S:o/a»|"
        "anda em teletrabalho|detesta o chefe|está de férias|começou num emprego novo|anda cansadíssim«S:o/a»|"
        "quer mudar de área|voltou ao escritório]",
        "[o meu chefe|a minha chefe|o meu colega|a minha colega|a estagiária|o estagiário] [deu-me os parabéns|"
        "pediu-me ajuda|anda de mau humor|está de férias|elogiou o meu trabalho|trouxe bolos para toda a gente|"
        "ensinou-me imenso|mudou de equipa]",
        "[mudaram-me de|mudei de] [secretária|equipa|projeto|computador|gabinete|andar]",
        "[comecei|acabei|apresentei|terminei finalmente] [um projeto novo|o relatório|a apresentação|"
        "um trabalho enorme|o curso de formação|a mudança de escritório]",
        "[estou|ando] em teletrabalho[| outra vez| finalmente| e adoro| e já não aguento]",
    ],
    "trabalho.pergunta": ["Como vai o trabalho?", "Ainda estás em teletrabalho?", "Já tens férias?",
                          "Como é a equipa nova?", "O teu chefe já está melhor?"],
    "trabalho.mais": ["Mas não me posso queixar", "E ainda por cima o computador encravou", "Mas faz parte",
                      "Mas está quase", "E o café da máquina cada vez pior", "Mas ao menos a equipa é boa",
                      "E as férias nunca mais chegam"],
})

NOVOS = ["futebol", "politica", "trabalho"]
TEMAS = g.TEMAS + NOVOS
for _t in NOVOS:
    _obj = "{" + _t + ".obj}"
    REGRAS[f"{_t}.abre1"] = [(3, "{ini}{" + _t + ".facto}"), (1, "{S} {diz} que " + _obj)]
    REGRAS[f"{_t}.abre2"] = [(3, "{trans}{" + _t + ".facto}"), (1, "{trans}{S} {diz} que " + _obj)]
    REGRAS[f"{_t}.continua"] = [(6, "{lig}{" + _t + ".facto}"), (3, "{lig}{S.ele} {diz} que " + _obj),
                                (2, "{evid}" + _obj)]

COISA_DO_TEMA = dict(g.COISA_DO_TEMA, futebol="futebol.equipas", politica="politica.coisas",
                     trabalho="trabalho.coisas")


# ---------------------------------------------------------------------------------------------
# As palavras de cada tema (para saber de que fala uma mensagem recebida)

def palavras_do_tema():
    def do_tema(t):
        ws = set()
        for nome, moldes in REGRAS.items():
            if nome.startswith(t + "."):
                for m in moldes:
                    ws |= set(re.findall(r"[a-zà-ü]{4,}", (m[1] if isinstance(m, tuple) else m).lower()))
        for nome, lista in LISTAS.items():
            if nome.startswith(t + "."):
                for c in lista:
                    ws |= set(re.findall(r"[a-zà-ü]{4,}", c.nome.lower()))
        return {g._sem_acentos(w) for w in ws}
    todos = {t: do_tema(t) for t in TEMAS}
    return {t: sorted(todos[t] - set().union(*(v for k, v in todos.items() if k != t))) for t in TEMAS}


# ---------------------------------------------------------------------------------------------
# Verificar

def vocabulario():
    ws = set()
    for moldes in REGRAS.values():
        for m in moldes:
            m = m[1] if isinstance(m, tuple) else m
            m = re.sub(r"\{[^{}]*\}", " ", m)
            for antes, spec, depois in g._COLADA.findall(m):
                for f in re.split(r"[:#~]", spec, maxsplit=1)[1].split("/"):
                    ws |= set(re.findall(r"[^\W\d_]+", antes + f + depois))
            ws |= set(re.findall(r"[^\W\d_]+", g._COLADA.sub(" ", m)))
    for lista in LISTAS.values():
        for c in lista:
            ws |= set(re.findall(r"[^\W\d_]+", c.nome))
    for x in g.NOMES_F + g.NOMES_M + g.NOMES_ANIMAL + [n for n, _ in g.FAMILIA] + [n for n, _, _ in g.ANIMAIS]:
        ws.add(x)
    for lst in list(g.ENCHER.values()) + [g.RISOS]:
        for f in lst:
            ws |= set(re.findall(r"[^\W\d_]+", f))
    return {w.lower() for w in ws}


def proibidas():
    raiz = pathlib.Path(__file__).resolve().parents[2]
    teste = (raiz / "core/src/test/kotlin/app/reczi/pgp/core/CancioneiroTest.kt").read_text(encoding="utf-8")
    bloco = re.search(r'val BANNED = """(.*?)"""', teste, re.S).group(1)
    return set(bloco.split()) | g.CONVERSA_PROIBIDAS


def verificar():
    voc = vocabulario()
    ruins = sorted(voc & proibidas())
    print("palavras proibidas no vocabulário:", ruins or "nenhuma")
    # Nenhuma primeira pessoa com género (a app não sabe quem escreve).
    eu = [(n, m) for n, ms in REGRAS.items() for m in ms if "EU:" in (m[1] if isinstance(m, tuple) else m)
          or "TU:" in (m[1] if isinstance(m, tuple) else m) or ".EU}" in (m[1] if isinstance(m, tuple) else m)]
    print("moldes com género de quem escreve ou de quem lê:", eu or "nenhum")
    gram = g.Gramatica(REGRAS, LISTAS)
    print("\n| Tema | abre1 | abre2 | continua |\n|---|---|---|---|")
    for t in TEMAS:
        print(f"| {t} | " + " | ".join(f"{gram.tamanho_ref(f'{t}.{x}'):.0f}" for x in ("abre1", "abre2", "continua")) + " |")
    pt = palavras_do_tema()
    print("\npalavras de cada tema:", {t: len(v) for t, v in pt.items()})
    return not ruins and not eu


# ---------------------------------------------------------------------------------------------
# Exportar para Kotlin

def _molde(m):
    peso, texto = (str(m[0]), m[1]) if isinstance(m, tuple) else ("-", m)
    if "\n" in texto or "\t" in texto or "¶" in texto or "$" in texto or '"""' in texto:
        raise ValueError(f"molde com carateres que o formato não aceita: {texto!r}")
    return f"{peso}\t{texto}¶"


def exportar(destino):
    linhas = []
    for nome, moldes in REGRAS.items():
        linhas.append(f"@{nome}")
        linhas += [_molde(m) for m in moldes]
    for nome, lista in LISTAS.items():
        linhas.append(f"%{nome}")
        linhas += [f"{c.nome}\t{c.g}\t{c.n}" for c in lista]
    # Partido em pedaços de menos de 60 KB (o limite de uma constante no ficheiro .class é 64 KB).
    pedacos, atual = [], []
    for l in linhas:
        if sum(len(x.encode()) + 1 for x in atual) + len(l.encode()) > 60000:
            pedacos.append(atual)
            atual = []
        atual.append(l)
    pedacos.append(atual)
    pt = palavras_do_tema()
    k = []
    k.append("package app.reczi.pgp.core\n")
    k.append("/**")
    k.append(" * A gramática da conversa ([Cavaqueira], 1.12). Gerado por pesquisa/conversa_disfarce/gramatica_app.py")
    k.append(" * (python3 -I gramatica_app.py --exportar): não editar à mão.")
    k.append(" *")
    k.append(" * Não é o formato: quem lê só faz o HMAC de cada frase. Pode mudar de uma versão para a outra.")
    k.append(" *")
    k.append(" * \"@regra\" começa uma regra; cada linha seguinte é um molde, com o peso (ou \"-\") e um tab antes, e")
    k.append(" * um ¶ no fim (os espaços no fim contam). \"%lista\" começa uma lista de coisas: nome, género, número.")
    k.append(" */")
    k.append("internal object CavaqueiraGramatica {")
    k.append("    val REGRAS: String get() = " + " + ".join(f"R{i}" for i in range(len(pedacos))))
    for i, p in enumerate(pedacos):
        k.append(f'    private const val R{i} = """')
        k += p
        k.append('"""')
    k.append("")
    k.append(f'    const val TEMAS = "{" ".join(TEMAS)}"')
    k.append('    const val COISA_DO_TEMA = "' + " ".join(f"{a}={b}" for a, b in COISA_DO_TEMA.items()) + '"')
    k.append(f'    const val NOMES_F = "{" ".join(g.NOMES_F)}"')
    k.append(f'    const val NOMES_M = "{" ".join(g.NOMES_M)}"')
    k.append('    const val FAMILIA = "' + " ".join(f"{n}:{gg}" for n, gg in g.FAMILIA) + '"')
    k.append('    const val ANIMAIS = "' + " ".join(f"{n}:{gg}:{e}" for n, gg, e in g.ANIMAIS) + '"')
    k.append(f'    const val NOMES_ANIMAL = "{" ".join(g.NOMES_ANIMAL)}"')
    k.append('    /** As frases curtas, que não levam bits: "tipo:frase|frase|...", um tipo por linha. */')
    k.append('    const val ENCHER = """')
    for tipo, fs in g.ENCHER.items():
        k.append(f"{tipo}:" + "|".join(fs))
    k.append("riso:" + "|".join(g.RISOS))
    k.append("emoji:" + "|".join(g.EMOJIS))
    k.append('"""')
    k.append('    /** As palavras que só um tema usa: "tema:palavra palavra ...", um tema por linha. */')
    k.append('    const val PALAVRAS_TEMA = """')
    for t, ws in pt.items():
        k.append(f"{t}:" + " ".join(ws))
    k.append('"""')
    k.append("}")
    pathlib.Path(destino).write_text("\n".join(k) + "\n", encoding="utf-8")
    print("escrito", destino, "com", len(pedacos), "pedaço(s) de regras")


if __name__ == "__main__":
    if "--exportar" in sys.argv:
        exportar(sys.argv[sys.argv.index("--exportar") + 1])
    else:
        sys.exit(0 if verificar() else 1)
