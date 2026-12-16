"""
Léxico do poema novo: substantivos com género, adjetivos, verbos regulares (com as exceções
anotadas) divididos em intransitivos e transitivos, substantivos de rima por classe, e os temas
(palavras de decoração, que não levam dados).

As palavras foram escolhidas à mão, com a ajuda dos candidatos que o candidatos.py tirou da poesia
do corpus (etiquetada com o spaCy). Cada forma que o poema gera tem de existir no português escrito
(wordfreq): o verso.py verifica.

Formato (o mesmo que vai para a app): uma entrada por palavra, separadas por espaços.
- Substantivos: "lema" ou "lema/plural" quando o plural não segue a regra.
- Adjetivos: "masc" (as outras formas pela regra) ou "masc/fem/mascpl/fempl".
- Verbos: "infinitivo" ou "infinitivo:forma=valor,forma=valor" para as formas irregulares
  (p1s p2s p3s p1p p3p presente, e1s... pretérito perfeito, i1s imperfeito, s1s conjuntivo).
- Rimas: "classe: palavra/g palavra/g ...", g = m ou f.
- Temas: "tema: palavra/g ...; título | título | ...".

Regras de limpeza (IDEIAS.md, "Regras que continuam"): sem números, sem palavras de duplo
sentido (drogas, armas, compras e vendas, polícia e prisão), sem horas nem dias nem encontros, e sem palavras com
outro sentido nessas áreas (ferro, arco, cogumelo, tiro, lança, notas, marcar, esquina, e ainda
branco, prata e papel, que são calão de droga).
"""

SUBST_M = """
abismo abrigo acaso alvor amanhecer anel anjo arvoredo assobio astro aroma azulejo
baloiço baú berço beiral bordado bosque braço brinquedo búzio barro bando
cabelo campanário canteiro cântico casaco castanheiro cedro céu chão/chãos chapéu
cheiro cipreste claustro colo começo cometa corpo corredor cravo crepúsculo cume cisne
corvo cordeiro cortejo coro
degrau delírio deserto dedo domínio dono sono
eco eclipse encanto engano enigma espaço espanto espelho estio espírito eucalipto
feitiço fim/fins fio fogo fôlego fruto futuro farrapo filho fantasma fundo
gesto girassol/girassóis grilo galho gemido
hálito horizonte horror/horrores
instante idioma
jasmim/jasmins joelho jogo jardineiro
lábio lago laço lençol/lençóis leito lenço limiar lírio livro lobo lume luto
leão/leões lugar/lugares
manto mármore medo melro milagre mistério monge mundo murmúrio musgo movimento
naufrágio navio nome norte
ombro orvalho ouro olival/olivais
pai peito perfume pescador pinheiro poema poente poeta portão porto povo pranto príncipe
pássaro passeio pinhal/pinhais pombal/pombais prazer/prazeres pulso
quintal/quintais quadro
ramo rasto regaço relâmpago remo riso rochedo rosto rouxinol/rouxinóis rebanho reino
rei rumo
sangue segredo sinal/sinais sol/sóis sonho sorriso sossego salgueiro sapato silêncio
seio susto
tapete templo tesouro tijolo trevo tronco túmulo telhado trono trigo trovão/trovões
universo
vale vaso veleiro verão/verões verso vestido vidro vulto véu vinho
zumbido
"""

SUBST_F = """
água alma aldeia ânsia asa aurora ave andorinha angústia aflição/aflições
abelha amiga
boca bruma brisa barca barba borboleta brasa beira beleza
cadeira cama campina candeia casa cascata cicatriz/cicatrizes cinza colina concha
coroa criança culpa caverna cabana capa cabeça canela carne catedral/catedrais
cereja chave corda costa crença curva cortina
distância dúvida dama desgraça desilusão/desilusões
encosta escola esperança estação/estações estátua esposa esfera
face falésia febre fenda floresta folha fome fonte força fruta fera festa flauta fita
gaivota garganta gota graça gruta gaiola gaveta gargalhada glória grandeza
herança hera história horta
ilha imagem/imagens inquietação/inquietações intuição/intuições
jarra
lágrima lâmpada lembrança lenda letra lira luz/luzes lama lareira lenha
madeira mãe manhã mão/mãos mágoa mentira mesa montanha morte música máscara
mulher/mulheres menina musa mancha mansão/mansões
nave névoa natureza
origem/origens ovelha
página paisagem/paisagens palavra pálpebra paz/pazes pele pena planície porta prece
promessa pomba presença pressa princesa pupila palma parede passagem/passagens perna
pintura
raiz/raízes rainha roda romã ruína rocha rede relva
sala sede serra sereia sorte seda selva saia
tarde terra tinta torre teia tenda toalha tristeza trovoada tormenta
varanda viagem/viagens vila viola voz/vozes vela vergonha vaidade virtude visão/visões
viúva
"""

# Adjetivos: masc (regra) ou masc/fem/mascpl/fempl.
ADJ = """
alto amargo amarelo antigo ardente áspero atento azul baixo belo bom/boa/bons/boas
bravo breve brando calado calmo cansado claro cego celeste certo cheio cinzento
comum contente cruel curto delicado distante divino doce doente dourado duro escuro esguio
esquecido estranho eterno feliz feroz fiel fino firme forte frágil/frágil/frágeis/frágeis
fresco frio gelado gentil grande grave húmido humilde imenso infinito inquieto inteiro
jovem/jovem/jovens/jovens largo lento ligeiro limpo lindo longo louco luminoso macio magro
manso maduro meigo morno negro nobre novo nu/nua/nus/nuas oculto ousado pálido pequeno
perdido perfeito pesado pobre profundo pronto puro quente quieto rápido raro rasgado
redondo rude sábio sagrado salgado secreto sereno severo silencioso
simples/simples/simples/simples sombrio sonoro suave sujo surdo tardio tenro terno tímido
tranquilo triste último vago vazio velho veloz verde vermelho alegre amado amoroso ausente
brilhante constante distraído errante estreito famoso faminto fechado aberto
fugidio guardado imóvel/imóvel/imóveis/imóveis inocente intenso íntimo lívido magoado
misterioso molhado obscuro orgulhoso parado pensativo precioso querido radiante risonho
roxo selvagem/selvagem/selvagens/selvagens sincero solitário sozinho sublime
transparente valente vasto vivo ameno cristalino dormente erguido escondido luzidio
mágico mortal nevoento noturno outonal/outonal/outonais/outonais pacífico primaveril/primaveril/primaveris/primaveris
quebrado sedento sonolento tenebroso vadio vibrante
"""

# Verbos intransitivos (o verso não lhes dá complemento direto).
VERBOS_I = """
arder adormecer amanhecer anoitecer brilhar cantar chegar chorar correr crescer
dançar descansar desaparecer desmaiar despertar dormir:p1s=durmo,s1s=durma ecoar envelhecer
errar escurecer estremecer flutuar florescer fugir:p1s=fujo,p2s=foges,p3s=foge,p3p=fogem,s1s=fuja
gemer girar gritar hesitar mergulhar morar morrer murchar murmurar nadar nascer navegar
pairar partir pousar regressar repousar rezar rolar saltar sangrar sofrer soluçar
sorrir:p1s=sorrio,p2s=sorris,p3s=sorri,p1p=sorrimos,p3p=sorriem,s1s=sorria
subir:p2s=sobes,p3s=sobe,p3p=sobem suspirar sussurrar tardar tombar tremer
cair:p1s=caio,p2s=cais,p3s=cai,p1p=caímos,p3p=caem,e1s=caí,e2s=caíste,e3s=caiu,e1p=caímos,e3p=caíram,i1s=caía,s1s=caia
viajar viver voar voltar emudecer enlouquecer entristecer amadurecer esvoaçar cintilar
ondular vibrar desabrochar demorar durar descer
"""

# Verbos transitivos (levam complemento direto no verso).
VERBOS_T = """
abraçar acender afagar amar apagar arrancar arrastar atravessar beber cobrir:p1s=cubro,s1s=cubra
colher contar consolar cruzar desenhar embalar enfeitar
esconder escolher escrever esquecer guardar iluminar inundar jurar lavar
lembrar levar libertar molhar mostrar ouvir:p1s=ouço,s1s=ouça perdoar pintar plantar
procurar recordar rasgar regar revelar salvar secar sentir:p1s=sinto,s1s=sinta soltar
tecer tocar varrer vestir:p1s=visto,s1s=vista beijar chamar buscar abrir
adivinhar aquecer cheirar desejar dourar esperar habitar juntar
merecer provar quebrar separar sonhar unir agradecer conhecer reconhecer
acordar alcançar apertar bordar cantarolar coser escutar inventar prometer encher esvaziar
"""

# Rimas: classe → palavras (substantivos no singular) com o género.
RIMAS = """
ade: saudade/f verdade/f vontade/f tempestade/f eternidade/f liberdade/f claridade/f mocidade/f amizade/f piedade/f idade/f felicidade/f bondade/f novidade/f serenidade/f imensidade/f
ao: solidão/f ilusão/f paixão/f razão/f emoção/f multidão/f escuridão/f gratidão/f clarão/m serão/m pião/m oração/f
or: dor/f cor/f rumor/m ardor/m fulgor/m tremor/m pudor/m vapor/m temor/m louvor/m esplendor/m clamor/m sabor/m tambor/m calor/m
ia: alegria/f poesia/f magia/f melodia/f fantasia/f harmonia/f nostalgia/f ousadia/f romaria/f travessia/f valentia/f sabedoria/f companhia/f ventania/f melancolia/f sinfonia/f
ida: vida/f ferida/f partida/f despedida/f avenida/f subida/f descida/f saída/f ermida/f corrida/f guarida/f
ada: estrada/f alvorada/f jornada/f chegada/f morada/f balada/f geada/f enseada/f escada/f fada/f almofada/f toada/f
ento: momento/m pensamento/m tormento/m lamento/m alento/m firmamento/m sentimento/m juramento/m esquecimento/m convento/m elemento/m
ura: ternura/f loucura/f altura/f aventura/f amargura/f brancura/f doçura/f figura/f frescura/f verdura/f candura/f criatura/f formosura/f lonjura/f planura/f
ente: gente/f corrente/f semente/f nascente/f torrente/f serpente/f continente/m oriente/m ocidente/m dente/m parente/m vertente/f
eira: oliveira/f cerejeira/f fogueira/f ribeira/f bandeira/f poeira/f videira/f figueira/f palmeira/f laranjeira/f macieira/f ladeira/f roseira/f soleira/f brincadeira/f sementeira/f
ado: passado/m fado/m prado/m pecado/m cuidado/m arado/m legado/m cajado/m bocado/m condado/m
inho: caminho/m carinho/m ninho/m moinho/m espinho/m linho/m pinho/m vizinho/m rosmaninho/m
ino: destino/m menino/m hino/m sino/m peregrino/m violino/m
ela: donzela/f capela/f tigela/f aguarela/f procela/f cancela/f viela/f tela/f panela/f costela/f
elo: castelo/m novelo/m anelo/m apelo/m desvelo/m selo/m
im: alecrim/m cetim/m clarim/m festim/m
"""

TEMAS = """
mar: mar/m onda/f maré/f areia/f praia/f barco/m espuma/f; O mar | Maré | Na praia | Areia | Barcos | Marés
noite: noite/f lua/f sombra/f luar/m estrela/f; Noite | A lua | Luar | Sombras | Estrelas | De noite
cidade: rua/f praça/f chaminé/f bairro/m elétrico/m calçada/f; A rua | Praça | O bairro | Chaminés | Na cidade | Ruas
campo: campo/m seara/f vinha/f monte/m rio/m ribeiro/m; O campo | Searas | O rio | No monte | Vinhas | Ribeiro
chuva: chuva/f inverno/m nuvem/f vento/m nevoeiro/m; Chuva | Nuvens | O vento | Nevoeiro | Chuva miúda | Vento
amor: amor/m beijo/m coração/m carta/f; Amor | Carta | Coração | Beijo | Cantiga de amor | Cartas
jardim: jardim/m flor/f rosa/f primavera/f árvore/f; O jardim | Rosas | Primavera | Flores | No jardim | Árvores
tempo: tempo/m memória/f retrato/m fotografia/f infância/f outono/m; O tempo | Memória | Retrato | Outono | Infância | Fotografia
"""


# Mais palavras (1.8), escolhidas à mão dos candidatos do corpus com as mesmas regras de limpeza.
SUBST_M += """
lado modo pastor raio cavaleiro infinito esforço moço resto leite lar muro comboio oceano
exemplo cabo tom perdão centro mestre termo costume palácio solo conselho assento
engenho leme perfil cérebro louro pano touro império poço princípio veneno nariz terreno
ritmo símbolo globo mato motivo talento chá bico recado teatro tio propósito reflexo estilo
licor copo mosteiro impulso galo lavrador metal pescoço botão baile instrumento excesso osso
herói intervalo carvalho freio discurso piloto drama granito banquete bicho instinto arrepio
anseio tumulto limite triunfo esqueleto traço piano foco farol autor conceito morro aposento
membro pomar conforto busto prato capricho peixe padrão marinheiro gato mago leitor soneto
planeta estômago café lustre banho barulho juízo labirinto arbusto imperador herdeiro cordão
traje portal travesseiro palhaço duque mensageiro pesadelo verbo pintor vulcão avô grupo parque
monumento arroio hábito ofício candeeiro paraíso ambiente boi contraste ferreiro compasso
buraco salão mordomo estandarte pente trilho ânimo sobrinho rito nascimento volume romance
atalho macaco forno mastro asilo mito garoto diálogo operário disco fogão contorno sulco
concerto timbre bolo recinto jumento calafrio eixo queijo pavilhão sermão colchão urso flanco
emblema penhasco furacão letreiro veado cesto palco dique camarim título filósofo terreiro
oleiro teclado sonhador óleo hotel humor relevo painel brinco gole rato topo cobertor
fragmento ovo bigode papagaio sofá bezerro sertão nadador inventor átomo jarro carrinho couro
fósforo terraço canário recorte
"""

SUBST_F += """
janela ideia arte consciência frente honra taça treva sensação certeza irmã canção expressão
existência imaginação ciência mudança maravilha folhagem/folhagens essência vitória
margem/margens ambição banda doença entrada confusão noiva roupa ausência rapariga trança
ponte resposta filosofia cena impressão incerteza guitarra atenção diferença frase quadra
deusa chaga aparição intenção linguagem/linguagens costura energia revolta haste ironia
superfície inspiração recordação feição região extensão ocasião náusea garra fortaleza união
tradição noção cantiga coluna atmosfera trombeta sacola gazela casca escadaria lanterna
respiração aliança costureira ninfa estrofe fibra cozinha manteiga tocha espiga bacia cauda
aranha vertigem/vertigens surpresa bruxa meditação antiguidade atitude ansiedade
homenagem/homenagens adega vaca madrinha aparência malha experiência unidade invenção colheita
laranja intriga lição medalha legenda esponja variedade profecia separação regra preguiça
sensibilidade metáfora vigília
"""

ADJ += """
humano mudo natural verdadeiro imortal incerto alheio infeliz justo único fraco absurdo
diferente honesto digno amplo pequenino singular descontente interior agudo leal inerte
consciente bonito loiro discreto grato pleno semelhante completo infantil primitivo solto
informe indiferente sério generoso curioso contínuo marítimo solene comprido voraz irreal
anónimo materno sensual delicioso fixo absoluto gigante glorioso descoberto nervoso extenso
sentimental colossal hostil evidente disposto juvenil obediente satisfeito esperto sentado
deitado rigoroso célebre longínquo definitivo místico carinhoso pintado espiritual original
modesto inteligente encantador normal intacto aéreo liso duvidoso remoto moreno denso
repleto gigantesco vital confuso solar festivo nativo latente mútuo doméstico celestial
abundante maravilhoso acordado subterrâneo ancestral espontâneo especial perturbado enorme
"""

VERBOS_I += """
trabalhar respirar brincar namorar avançar escapar resistir conversar permanecer pular
falhar insistir concordar sobreviver aparecer continuar acreditar confiar assistir reparar
cansar faltar entrar acabar passar pensar falar cuidar agir fingir ceder
mentir:p1s=minto,s1s=minta
"""

VERBOS_T += """
olhar achar mandar vencer adorar fechar levantar criar comer calar estender
mover julgar entender receber abandonar temer negar acompanhar ignorar ensinar compreender
dobrar imaginar tratar animar formar espalhar tentar envolver defender ajudar aceitar
inspirar causar apanhar obedecer transformar aprender ofender admirar virar pegar misturar
pisar afastar apresentar devorar aproximar ocupar oferecer recolher confessar gravar assustar
aproveitar explicar enviar acertar estudar dividir arrumar aguardar terminar morder afirmar
perceber ordenar permitir curar visitar comparar confundir convidar percorrer mexer aumentar
anunciar suportar declarar encarar alterar dirigir exigir desviar estragar
agarrar respeitar evitar descrever esfregar recusar acalmar discutir puxar escalar resolver
torcer considerar atender preparar experimentar decidir dedicar implorar alimentar
aconselhar observar convencer cultivar segurar partilhar admitir derrubar lamber atrasar
afundar seguir:p1s=sigo,s1s=siga servir:p1s=sirvo,s1s=sirva pedir:p1s=peço,s1s=peça
repetir:p1s=repito,s1s=repita
"""
