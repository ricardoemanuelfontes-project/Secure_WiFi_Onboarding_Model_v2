package app.reczi.pgp.core

/**
 * O léxico e os moldes do [Cancioneiro2] (o poema da 1.14, formato v6 do poema). Gerado por
 * pesquisa/poema_contexto/exportar_v6.py: não editar à mão. A tabela de pares está em
 * resources/app/reczi/pgp/core/cancioneiro2-pares.txt (gerada pelo mesmo script).
 *
 * As listas (palavras e formas, pela ordem), os [TEMPOS] e a tabela de pares são o formato: NUNCA
 * alterar nem reordenar, ou os poemas já enviados deixam de abrir. O `Cancioneiro2Test` fixa-os com
 * um SHA-256. Os moldes, os temas e os verbos dos moldes não levam dados, mas também são formato:
 * as palavras deles são os contextos das palavras de dados (e entram no SHA-256 pelos literais).
 * As classes dos determinantes calcula-as a app (as mesmas do protótipo: o SHA-256 também as fixa).
 *
 * Notação (a do lexico.py), sem pesos (na v6 todas as palavras de uma lista pesam o mesmo):
 * - substantivos: "singular" ou "singular/plural";
 * - adjetivos: "masculino" ou "masc/fem/masc. plural/fem. plural";
 * - verbos: "infinitivo" ou "infinitivo:forma=valor,..." para as formas irregulares;
 * - rimas: "classe: palavra/género ...";
 * - temas: "tema: palavra/género ...; título | título ...".
 */
internal object CancioneiroLexico2 {
    /** As formas dos verbos que os moldes usam (e que o leitor conhece), por esta ordem. */
    const val TEMPOS = "c3p c3s e1s e2s e3p e3s f1s f3p f3s i1s i3p i3s inf naoordem ordem p1p p1s p2s p3p p3s s1s s3p s3s"

    /** Alisamento dos pares, o beta com que a tabela foi feita e o peso de cada palavra (alfa 0: todas iguais). */
    const val MU = 20
    const val BETA = "0.6"
    const val U = 100

    /** Substantivos masculinos (na lista N vêm primeiro). */
    const val NOMES_M = """
abismo abrigo acaso alvor anel anjo arvoredo assobio astro aroma azulejo baloiço baú berço beiral
bordado bosque braço brinquedo búzio barro bando cabelo campanário canteiro cântico casaco
castanheiro cedro céu chão/chãos chapéu cipreste claustro colo começo cometa corpo corredor cravo
crepúsculo cume cisne corvo cordeiro cortejo coro degrau delírio deserto dedo domínio dono sono eco
eclipse encanto engano enigma espaço espanto espelho espírito eucalipto feitiço fim/fins fio fogo
fôlego fruto futuro farrapo filho fantasma fundo gesto girassol/girassóis grilo galho gemido
horizonte horror/horrores instante idioma jasmim/jasmins joelho jogo jardineiro lábio lago laço
lençol/lençóis leito lenço limiar lírio livro lobo lume luto leão/leões lugar/lugares manto mármore
medo melro milagre mistério monge mundo murmúrio musgo movimento naufrágio navio nome norte ombro
orvalho ouro olival/olivais pai peito perfume pescador pinheiro poema poente poeta portão porto povo
pranto príncipe pássaro passeio pinhal/pinhais pombal/pombais prazer/prazeres pulso quintal/quintais
quadro ramo rasto relâmpago remo riso rochedo rosto rouxinol/rouxinóis rebanho reino rei rumo sangue
segredo sinal/sinais sol/sóis sorriso salgueiro sapato silêncio seio susto tapete templo tesouro
tijolo trevo tronco túmulo telhado trono trigo trovão/trovões universo vale vaso veleiro
verão/verões verso vestido vidro vulto véu vinho zumbido modo pastor raio cavaleiro infinito esforço
moço resto leite lar muro comboio oceano exemplo cabo tom centro mestre termo costume palácio solo
conselho assento engenho leme perfil cérebro louro pano touro império poço princípio veneno nariz
terreno ritmo símbolo globo mato motivo talento chá bico recado teatro tio propósito reflexo estilo
licor copo mosteiro impulso galo lavrador metal pescoço botão baile instrumento excesso osso herói
intervalo carvalho freio discurso piloto drama granito banquete bicho instinto arrepio anseio
tumulto limite triunfo esqueleto traço piano foco farol autor conceito aposento membro pomar
conforto busto prato capricho peixe padrão marinheiro gato mago leitor soneto planeta estômago café
lustre banho barulho juízo labirinto arbusto imperador herdeiro cordão traje portal travesseiro
palhaço duque mensageiro pesadelo verbo pintor vulcão avô grupo parque monumento arroio hábito
ofício candeeiro paraíso ambiente boi contraste ferreiro compasso buraco salão mordomo estandarte
pente trilho sobrinho rito nascimento volume romance atalho macaco forno mastro asilo mito garoto
diálogo operário disco fogão contorno sulco concerto timbre bolo recinto jumento calafrio eixo
queijo pavilhão sermão colchão urso flanco emblema penhasco furacão letreiro veado cesto palco dique
camarim título filósofo terreiro oleiro teclado sonhador óleo hotel humor relevo painel gole rato
topo cobertor fragmento ovo bigode papagaio sofá bezerro sertão nadador inventor átomo jarro
carrinho couro fósforo terraço canário recorte
"""

    /** Substantivos femininos (na lista N vêm a seguir aos masculinos). */
    const val NOMES_F = """
água alma aldeia ânsia asa aurora ave andorinha angústia aflição/aflições abelha amiga boca bruma
brisa barca barba borboleta brasa beira beleza cadeira cama campina candeia casa cascata
cicatriz/cicatrizes cinza colina concha coroa criança culpa caverna cabana capa cabeça canela carne
catedral/catedrais cereja chave corda costa crença curva cortina distância dúvida dama desgraça
desilusão/desilusões encosta escola esperança estação/estações estátua esposa esfera face falésia
febre fenda floresta folha fome fonte força fruta fera festa flauta fita gaivota garganta gota graça
gruta gaiola gaveta gargalhada glória grandeza herança hera história horta ilha imagem/imagens
inquietação/inquietações intuição/intuições jarra lágrima lâmpada lembrança lenda letra lira
luz/luzes lama lareira lenha madeira mãe manhã mão/mãos mágoa mesa montanha morte música máscara
mulher/mulheres menina musa mancha mansão/mansões nave névoa natureza origem/origens ovelha página
paisagem/paisagens palavra pálpebra paz/pazes pele pena planície porta prece promessa pomba presença
pressa princesa pupila palma parede passagem/passagens perna pintura raiz/raízes rainha roda romã
ruína rocha rede relva sala sede serra sereia sorte seda selva saia terra tinta torre teia tenda
toalha tristeza trovoada tormenta varanda viagem/viagens vila viola voz/vozes vela vergonha vaidade
virtude visão/visões viúva janela ideia arte consciência frente honra taça treva sensação certeza
irmã canção expressão existência imaginação ciência mudança maravilha folhagem/folhagens essência
vitória margem/margens ambição banda doença entrada confusão noiva roupa ausência rapariga trança
ponte resposta filosofia cena impressão incerteza guitarra atenção diferença frase quadra deusa
chaga aparição intenção linguagem/linguagens costura energia revolta haste ironia superfície
inspiração recordação feição região extensão ocasião náusea garra fortaleza união tradição noção
coluna atmosfera trombeta sacola gazela casca escadaria lanterna respiração aliança costureira ninfa
estrofe fibra cozinha manteiga tocha espiga bacia cauda aranha vertigem/vertigens surpresa bruxa
meditação antiguidade atitude ansiedade homenagem/homenagens adega vaca madrinha aparência malha
experiência unidade invenção colheita laranja intriga lição medalha legenda esponja variedade
profecia separação regra preguiça sensibilidade metáfora vigília
"""

    /** Adjetivos. */
    const val ADJETIVOS = """
alto amargo amarelo antigo ardente áspero atento azul baixo belo bom/boa/bons/boas bravo breve
brando calado calmo cansado claro cego celeste cheio cinzento comum contente cruel curto delicado
distante divino doce doente dourado escuro esguio esquecido estranho eterno feliz feroz fiel fino
firme forte frágil/frágil/frágeis/frágeis fresco frio gelado gentil grande húmido humilde imenso
inquieto inteiro jovem/jovem/jovens/jovens largo lento ligeiro limpo lindo longo louco luminoso
macio magro manso maduro meigo morno negro nobre novo nu/nua/nus/nuas oculto ousado pálido pequeno
perdido perfeito pesado pobre profundo pronto puro quente quieto rápido raro rasgado redondo rude
sagrado salgado secreto sereno severo silencioso simples/simples/simples/simples sombrio sonoro
suave sujo surdo tardio tenro terno tímido tranquilo triste último vago vazio velho veloz verde
vermelho alegre amado amoroso ausente brilhante constante distraído errante estreito famoso faminto
fechado aberto fugidio guardado imóvel/imóvel/imóveis/imóveis inocente intenso íntimo magoado
misterioso molhado obscuro orgulhoso parado pensativo precioso querido radiante risonho roxo
selvagem/selvagem/selvagens/selvagens sincero solitário sozinho sublime transparente valente vasto
ameno cristalino dormente erguido escondido mágico mortal noturno outonal/outonal/outonais/outonais
pacífico primaveril/primaveril/primaveris/primaveris quebrado sedento sonolento tenebroso vadio
vibrante humano mudo natural verdadeiro imortal incerto alheio infeliz justo único fraco absurdo
diferente honesto digno amplo pequenino singular descontente interior agudo leal inerte consciente
bonito loiro discreto grato pleno semelhante completo infantil primitivo informe indiferente sério
generoso curioso marítimo solene comprido voraz irreal anónimo materno sensual delicioso fixo
absoluto gigante glorioso descoberto nervoso extenso sentimental colossal hostil evidente disposto
juvenil obediente satisfeito esperto sentado deitado rigoroso célebre longínquo definitivo místico
carinhoso pintado espiritual original modesto inteligente encantador normal intacto aéreo liso
duvidoso remoto moreno denso repleto gigantesco vital confuso solar festivo nativo latente mútuo
doméstico celestial abundante maravilhoso acordado subterrâneo ancestral espontâneo especial
perturbado enorme
"""

    /** Verbos intransitivos. */
    const val VERBOS_I = """
arder adormecer amanhecer brilhar cantar chegar chorar correr crescer dançar descansar desaparecer
desmaiar despertar dormir:p1s=durmo,s1s=durma envelhecer errar flutuar
fugir:p1s=fujo,p2s=foges,p3s=foge,p3p=fogem,s1s=fuja gemer girar gritar hesitar mergulhar morar
morrer murmurar nascer navegar partir pousar regressar rezar rolar saltar sangrar sofrer
sorrir:p1s=sorrio,p2s=sorris,p3s=sorri,p1p=sorrimos,p3p=sorriem,s1s=sorria
subir:p2s=sobes,p3s=sobe,p3p=sobem suspirar sussurrar tardar tombar tremer
cair:p1s=caio,p2s=cais,p3s=cai,p1p=caímos,p3p=caem,e1s=caí,e2s=caíste,e3s=caiu,e1p=caímos,e3p=caíram,i1s=caía,s1s=caia
viajar viver voar voltar enlouquecer entristecer amadurecer vibrar demorar durar descer trabalhar
respirar brincar namorar avançar escapar resistir conversar permanecer pular falhar insistir
concordar sobreviver aparecer continuar acreditar confiar assistir reparar cansar faltar acabar
passar pensar falar cuidar agir fingir ceder mentir:p1s=minto,s1s=minta
"""

    /** Verbos transitivos. */
    const val VERBOS_T = """
abraçar acender amar apagar arrancar arrastar atravessar beber cobrir:p1s=cubro,s1s=cubra colher
contar consolar cruzar desenhar embalar enfeitar esconder escolher escrever esquecer guardar
iluminar inundar jurar lavar lembrar levar libertar molhar mostrar ouvir:p1s=ouço,s1s=ouça perdoar
pintar plantar procurar recordar rasgar regar revelar salvar secar sentir:p1s=sinto,s1s=sinta soltar
tecer tocar varrer vestir:p1s=visto,s1s=vista chamar buscar abrir adivinhar aquecer cheirar desejar
esperar juntar merecer provar quebrar separar sonhar unir agradecer conhecer reconhecer acordar
alcançar apertar bordar coser escutar inventar prometer encher esvaziar olhar achar mandar vencer
adorar fechar levantar criar calar estender mover julgar entender receber abandonar temer negar
acompanhar ignorar ensinar compreender dobrar imaginar tratar animar formar espalhar tentar envolver
defender ajudar inspirar causar apanhar obedecer transformar aprender ofender admirar pegar misturar
pisar afastar apresentar devorar aproximar ocupar oferecer recolher confessar gravar assustar
aproveitar explicar enviar acertar estudar dividir arrumar aguardar terminar morder afirmar perceber
ordenar permitir curar visitar comparar confundir convidar percorrer mexer aumentar anunciar
suportar declarar encarar alterar dirigir exigir desviar estragar agarrar respeitar evitar descrever
esfregar recusar acalmar discutir puxar escalar resolver torcer considerar atender preparar
experimentar decidir dedicar implorar alimentar aconselhar observar convencer cultivar segurar
partilhar admitir derrubar lamber atrasar afundar seguir:p1s=sigo,s1s=siga
servir:p1s=sirvo,s1s=sirva pedir:p1s=peço,s1s=peça repetir:p1s=repito,s1s=repita
"""

    /** Palavras de rima, por classe (só as classes com 4 ou mais). */
    const val RIMAS = """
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

    /** Temas: substantivos de decoração (não levam dados) e títulos. */
    const val TEMAS = """
mar: mar/m onda/f maré/f areia/f praia/f barco/m espuma/f; O mar | Maré | Na praia | Areia | Barcos | Marés
noite: noite/f lua/f sombra/f luar/m estrela/f; Noite | A lua | Luar | Sombras | Estrelas | De noite
cidade: rua/f praça/f chaminé/f bairro/m elétrico/m calçada/f; A rua | Praça | O bairro | Chaminés | Na cidade | Ruas
campo: campo/m seara/f vinha/f monte/m rio/m ribeiro/m; O campo | Searas | O rio | No monte | Vinhas | Ribeiro
chuva: chuva/f inverno/m nuvem/f vento/m nevoeiro/m; Chuva | Nuvens | O vento | Nevoeiro | Chuva miúda | Vento
amor: amor/m beijo/m coração/m carta/f; Amor | Carta | Coração | Beijo | Cantiga de amor | Cartas
jardim: jardim/m flor/f rosa/f primavera/f árvore/f; O jardim | Rosas | Primavera | Flores | No jardim | Árvores
tempo: tempo/m memória/f retrato/m fotografia/f infância/f outono/m; O tempo | Memória | Retrato | Outono | Infância | Fotografia
"""

    /** Verbos dos moldes (não levam dados): presente, pretérito, imperfeito, conjuntivo e infinitivo. */
    const val VERBOS_MOLDE = """
ser: p=sou,és,é,somos,são; e=fui,foste,foi,fomos,foram; i=era,eras,era,éramos,eram; s=seja,sejas,seja,sejamos,sejam; inf=ser
estar: p=estou,estás,está,estamos,estão; e=estive,estiveste,esteve,estivemos,estiveram; i=estava,estavas,estava,estávamos,estavam; s=esteja,estejas,esteja,estejamos,estejam; inf=estar
ter: p=tenho,tens,tem,temos,têm; e=tive,tiveste,teve,tivemos,tiveram; i=tinha,tinhas,tinha,tínhamos,tinham; s=tenha,tenhas,tenha,tenhamos,tenham; inf=ter
ir: p=vou,vais,vai,vamos,vão; e=fui,foste,foi,fomos,foram; i=ia,ias,ia,íamos,iam; s=vá,vás,vá,vamos,vão; inf=ir
vir: p=venho,vens,vem,vimos,vêm; e=vim,vieste,veio,viemos,vieram; i=vinha,vinhas,vinha,vínhamos,vinham; s=venha,venhas,venha,venhamos,venham; inf=vir
ver: p=vejo,vês,vê,vemos,veem; e=vi,viste,viu,vimos,viram; i=via,vias,via,víamos,viam; s=veja,vejas,veja,vejamos,vejam; inf=ver
saber: p=sei,sabes,sabe,sabemos,sabem; e=soube,soubeste,soube,soubemos,souberam; i=sabia,sabias,sabia,sabíamos,sabiam; s=saiba,saibas,saiba,saibamos,saibam; inf=saber
poder: p=posso,podes,pode,podemos,podem; e=pude,pudeste,pôde,pudemos,puderam; i=podia,podias,podia,podíamos,podiam; s=possa,possas,possa,possamos,possam; inf=poder
querer: p=quero,queres,quer,queremos,querem; e=quis,quiseste,quis,quisemos,quiseram; i=queria,querias,queria,queríamos,queriam; s=queira,queiras,queira,queiramos,queiram; inf=querer
dizer: p=digo,dizes,diz,dizemos,dizem; e=disse,disseste,disse,dissemos,disseram; i=dizia,dizias,dizia,dizíamos,diziam; s=diga,digas,diga,digamos,digam; inf=dizer
fazer: p=faço,fazes,faz,fazemos,fazem; e=fiz,fizeste,fez,fizemos,fizeram; i=fazia,fazias,fazia,fazíamos,faziam; s=faça,faças,faça,façamos,façam; inf=fazer
dar: p=dou,dás,dá,damos,dão; e=dei,deste,deu,demos,deram; i=dava,davas,dava,dávamos,davam; s=dê,dês,dê,dêmos,deem; inf=dar
ficar: p=fico,ficas,fica,ficamos,ficam; e=fiquei,ficaste,ficou,ficámos,ficaram; i=ficava,ficavas,ficava,ficávamos,ficavam; s=fique,fiques,fique,fiquemos,fiquem; inf=ficar
deixar: p=deixo,deixas,deixa,deixamos,deixam; e=deixei,deixaste,deixou,deixámos,deixaram; i=deixava,deixavas,deixava,deixávamos,deixavam; s=deixe,deixes,deixe,deixemos,deixem; inf=deixar
perder: p=perco,perdes,perde,perdemos,perdem; e=perdi,perdeste,perdeu,perdemos,perderam; i=perdia,perdias,perdia,perdíamos,perdiam; s=perca,percas,perca,percamos,percam; inf=perder
"""

    /** Moldes de verso da v6 (ver Cancioneiro.lerMolde). */
    const val MOLDES = """
o1 N1 A1 VI1.p
o1 N1 VI1.p no2 N2
o1 N1 do2 N2 VI1.p
o1 N1 VI1.p A1
há um1 N1 A1 no2 N2
e o1 N1 , A1 , VI1.i
mas o1 N1 A1 não VI1.p
quem VT.3s.e o1 N1 A1 ?
que N1s tão A1 !
como @ser1.p A1 o1 N1 do2 N2 !
o1 N1 @estar1.i A1 no2 N2
o1 N1 @ir1.p VT.inf o2 N2
o1 N1 A1 VI1.f um dia
o1 N1 VI1.c se pudesse
talvez o1 N1 A1 VI1.s
quando o1 N1 VI1.p , o2 N2 VI2.p
enquanto o1 N1 VI1.p , eu VI.1s.p
onde VI1.p o1 N1 A1 ?
eu VT.1s.p o1 N1 A1
eu VT.1s.e o1 N1 do2 N2
eu VI.1s.i no1 N1 A1
não VT.1s.p o1 N1 , VT.1s.p o2 N2
ainda VT.1s.p o1 N1 que me VT.2s.e
@ser.1s.i um1 N1s A1
quero VT.inf o1 N1 A1
@saber.1s.p que o1 N1 A1 VI1.p
@ter.1s.i um1 N1s A1 no2 N2
@ficar.1s.p a VT.inf o1 N1 A1
@perder.1s.e o1 N1 A1 do2 N2
@ver.1s.e o1 N1 A1 VI.inf
@ver.1s.p N1p A1 no2 N2
tu VI.2s.p como o1 N1 A1
tu és o1 N1 A1 do2 N2
VI.ordem , N1s A1 !
não VT.naoordem o1 N1 A1
VT.ordem o1 N1 e VI.ordem
se VT.2s.p o1 N1 , VI.1s.p eu
@ver.1s.p o1 N1 A1 no2 N2
ó N1s A1 , VI.ordem !
ó N1s do2 N2 , porque VI.2s.p ?
ó T , VT.ordem o1 N1 A1 !
noT T VI1.p o1 N1 A1
doT T @vir1.p um1 N1 A1
o1 N1 A1 @ser1.p como oT T
oT T VIT.p no1 N1 A1
oT T VTT.e o1 N1 A1
e oT T , AT , VIT.p
sobre oT T , N1p A1
entre oT T e o1 N1 A1
será que o1 N1 ainda VI1.p ?
quanto1 N1p A1 VI1.e !
ah , o1 N1 A1 do2 N2 !
e agora , N1s A1 ?
como um1 N1 A1 no2 N2
como quem VT.3s.p um1 N1 A1
tão A1 o1 N1 do2 N2 !
mais A1 que o1 N1 do2 N2
no1 N1 , no2 N2 , em todo o lado
nem o1 N1 nem o2 N2 A2
sem N1s , sem N2s , sem nada
um dia o1 N1 A1 VI1.f
hoje o1 N1 VI1.p no2 N2
sempre que o1 N1 VI1.p , eu VI.1s.p
depois do1 N1 A1 , o2 N2
antes que o1 N1 A1 VI1.s
desde que o1 N1 VI1.e no2 N2
dá-me o1 N1 A1 , dá-me o2 N2
diz-me onde VI1.p o1 N1 A1
deixa-me VT.inf o1 N1 A1
o1 meu1 N1 A1 , o2 teu2 N2 A2
o1 teu1 N1 A1 VI1.p
no1 teu1 N1p A1
VT.1s.p o1 teu1 N1 A1
esse1 N1 A1 que VT.2s.e
este1 N1 A1 @ser1.p meu1
aquele1 N1 A1 do2 N2
cada1 N1s tem o2 seu2 N2 A2
todo1 o1 N1p A1 VI1.p
nenhum1 N1s A1 VI1.p
algum1 N1 A1 VI1.e
é preciso VT.inf o1 N1 A1
a VI.inf , a VI.inf
para VT.inf o1 N1 A1
meu Deus , como o1 N1 A1 VI1.p !
Deus VI.3s.p no1 N1 A1
e o1 N1 , meu Deus , VI1.p
o1 N1 — A1 — VI1.p
tudo isto : o1 N1 , o2 N2 A2
( o1 N1 A1 VI1.p )
pouco1 N1p , muito2 N2p
um1 N1s A1 qualquer
o1 N1 que VT.1s.e no2 N2
o1 N1 que nunca VT.2s.e
ainda que o1 N1 A1 VI1.s
o1 N1 e o2 N2 VI.3p.p
o1 N1 VI1.i , A1
sobre o1 N1 A1 , o2 N2 VI2.i
tu VT.2s.e o1 N1 A1 no2 N2
como o1 N1 A1 que VT1.p o2 N2
todo1 o1 N1 do2 N2 VI1.p
o1 N1 que VT.1s.e no2 N2 A2
o1 N1 A1 que VT.2s.e no2 N2
ainda VT.1s.p o1 N1 A1 do2 N2
já não VT.1s.p o1 N1 do2 N2 A2
nunca VT.1s.e o1 N1 do2 N2
não VT.naoordem o1 N1 A1 do2 N2
que N1s tão A1 no2 N2 A2 !
nem o1 N1 A1 nem o2 N2 A2
depois do1 N1 A1 , o2 N2 VI2.e
antes que o1 N1 A1 VT1.s o2 N2
até que o1 N1 VT1.s o2 N2 A2
desde que o1 N1 A1 VI1.e no2 N2
sempre que o1 N1 VT1.p o2 N2 , eu VI.1s.p
se o1 N1 VT1.p o2 N2 , eu VI.1s.f
que o1 N1 VT1.s o2 N2 A2
um dia o1 N1 A1 VT1.f o2 N2
eu @ser.1s.i o1 N1 do2 N2 A2
@saber.1s.p que o1 N1 A1 VT1.p o2 N2
não @saber.1s.p se o1 N1 VT1.p o2 N2
o1 meu1 N1 A1 VI1.p no2 N2
o1 teu1 N1 A1 VT1.e o2 meu2 N2
tudo VI.3s.p no1 N1 A1 do2 N2
nada VT.3s.p o1 N1 A1
para onde VI1.p o1 N1 A1 do2 N2 ?
é preciso VT.inf o1 N1 A1 do2 N2
para VT.inf o1 N1 A1 no2 N2
o1 N1 A1 ainda VT1.p o2 N2
só o1 N1 A1 VT1.p o2 N2
mas o1 N1 A1 não VT1.p o2 N2
já o1 N1 A1 VT1.e o2 N2
hoje o1 N1 A1 VT1.p o2 N2
ontem o1 N1 A1 VI1.e no2 N2
o1 N1 A1 tem o2 seu2 N2
ó A1 N1s , VI.ordem !
eu VT.1s.p o1 N1 de N2s A2
é o1 N1 A1 que VT1.p o2 N2
foi o1 N1 A1 que VT1.e o2 N2
quem VT.3s.e o1 N1 , quem VT.3s.e o2 N2 ?
VT.1s.e o1 N1 e o2 N2 A2
@ir.1s.p VT.inf o1 N1 A1
@ir.1s.i VT.inf o1 N1 do2 N2
@poder.1s.p VT.inf o1 N1 A1
@querer.1s.p VT.inf o1 N1 do2 N2
@dizer.3p.p que o1 N1 A1 VI1.e
@dar.1s.p o1 N1 A1 ao2 N2
e o1 N1 A1 , e o2 N2 A2
e VI1.p o1 N1 , e VI2.p o2 N2
o1 N1 VI1.p com o2 N2 A2
VT.1s.e o1 N1 com o2 N2 A2
com o1 meu1 N1 A1 , VI.1s.p
em teu1 N1 A1 , o2 N2 VI2.p
em cada1 N1s há um2 N2 A2
em meu1 N1 A1 VI.3s.p o2 N2s
o1 N1 @ser1.p de N2s
um1 N1 de N2s A2
perto do1 N1 , VT.1s.p o2 N2
dentro do1 N1 A1 há N2p
além do1 N1 , o2 N2 A2
o1 N1 VI1.p e VI1.p
o1 N1 A1 que me VT1.e
tu que me VT.2s.e o1 N1 A1
se me VT.2s.p , o1 N1 VI1.p
o1 N1 já não VI1.p no2 N2
não há N1s A1 no2 N2
não me VT.2s.p o1 N1 A1
ninguém me VT.3s.e o1 N1
já me VT1.e o1 N1 A1
o1 N1 não se VT1.p
o1 N1 VT1.p -me o2 N2 A2
VT.ordem -me o1 N1 A1
o1 N1 @ser1.p A1 e A1
o1 N1 @ser1.i A1 como N2p
e o1 N1 @ser1.i A1
foi assim que o1 N1 VT1.e o2 N2
e eu , que VT.1s.i o1 N1 , VI.1s.e
também eu VT.1s.e o1 N1 A1
e tu , N1s A1 , VI.2s.p
há N1p que VI1.p
e o1 N1 que VT1.p o2 N2
o1 N1 , que VI1.p , VT1.p o2 N2
tudo o que VT.1s.e foi o1 N1s A1
se o1 N1 VI1.p , que VI2.s o2 N2
com N1s e com N2s A2
que o1 N1 VI1.s e que o2 N2 VI2.s
como se fosse um1 N1s A1
como se o1 N1s fosse A1
nada se VT.3s.p no1 N1 A1
tudo se VT.3s.e no1 N1 do2 N2
o1 N1 que se VT1.p no2 N2
@saber.1s.p que o1 N1 VI1.p e que o2 N2 VI2.p
o1 N1 com que VT.1s.e o2 N2
o1 N1 em que VI.1s.i
não VT.1s.p nem o1 N1 nem o2 N2
é de N1s o2 N2 que VT.1s.p
foi no1 N1 que VT.1s.e o2 N2 A2
há em cada1 N1s um2 N2 que VI2.p
e eu , que VI.1s.i , VT.1s.e o1 N1
quem VT.3s.p o1 N1 não VT.3s.p o2 N2
o1 N1 que VT1.p é o2 N2 que VT2.p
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

}
