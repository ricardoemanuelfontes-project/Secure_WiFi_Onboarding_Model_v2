package app.reczi.pgp.core

/**
 * A gramática da conversa ([Cavaqueira], 1.12). Gerado por pesquisa/conversa_disfarce/gramatica_app.py
 * (python3 -I gramatica_app.py --exportar): não editar à mão.
 *
 * Não é o formato: quem lê só faz o HMAC de cada frase. Pode mudar de uma versão para a outra.
 *
 * "@regra" começa uma regra; cada linha seguinte é um molde, com o peso (ou "-") e um tab antes, e
 * um ¶ no fim (os espaços no fim contam). "%lista" começa uma lista de coisas: nome, género, número.
 */
internal object CavaqueiraGramatica {
    val REGRAS: String get() = R0
    private const val R0 = """
@ini
12	¶
1	Imagina que ¶
1	Sabes que ¶
1	Acredita que ¶
1	Olha, ¶
1	Pois é, ¶
1	Finalmente ¶
1	Afinal ¶
1	Então, ¶
@trans
4	¶
2	Olha, ¶
2	Já agora, ¶
1	Mudando de assunto, ¶
2	Ah, e ¶
1	Sabes que ¶
1	De resto, ¶
@lig
10	¶
1	Também ¶
1	Ainda por cima, ¶
1	Entretanto, ¶
1	Aliás, ¶
@evid
-	Parece que ¶
-	Pelos vistos ¶
-	Ao que parece, ¶
@diz
-	disse-me¶
-	contou-me¶
-	jura¶
-	garante¶
-	acha¶
-	diz¶
-	anda a dizer¶
-	ligou-me a dizer¶
-	mandou-me uma mensagem a dizer¶
-	escreveu-me a dizer¶
@horta.nu
-	tomate¶
-	alface¶
-	couve¶
-	pimento¶
-	abóbora¶
-	morango¶
-	framboesa¶
-	manjericão¶
-	salsa¶
-	coentros¶
-	hortelã¶
-	alecrim¶
-	tomilho¶
-	louro¶
-	cebolinho¶
-	sardinheira¶
-	hortênsia¶
-	alfazema¶
-	girassol¶
-	malmequer¶
-	limoeiro¶
-	laranjeira¶
-	figueira¶
-	roseira¶
-	oliveira¶
@horta.estado
-	lind«O:o/a/os/as»¶
-	chei«O:o/a/os/as» de flores¶
-	a crescer imenso¶
-	a ficar amarel«O:o/a/os/as»¶
-	mais bonit«O:o/a/os/as» do que nunca¶
-	um bocadinho trist«O:e/e/es/es»¶
-	enorm«O:e/e/es/es»¶
-	a precisar de água¶
-	a secar com o calor¶
-	viços«O:o/a/os/as»¶
-	chei«O:o/a/os/as» de bichinhos¶
-	a dar imenso¶
-	um mimo¶
-	uma maravilha¶
-	a recuperar¶
-	«O#melhor/melhores» do que eu esperava¶
@horta.lugar
-	na varanda¶
-	no quintal¶
-	no jardim¶
-	na horta¶
-	no terraço¶
-	à porta de casa¶
-	junto ao muro¶
-	ao pé da janela¶
@horta.obj
-	{O:horta.plantas} «O#está/estão» {horta.estado}¶
-	{O:horta.plantas} já «O#deu/deram» [flor|fruto|sinal de vida|rebentos novos]¶
-	[os caracóis comeram|os pássaros comeram|a chuva estragou|o vento partiu|o granizo estragou|o calor queimou|a geada queimou] {O:horta.plantas} tod«O:o/a/os/as»¶
-	{O:horta.plantas} «O#pegou/pegaram» [sem problemas|lindamente|muito bem|finalmente]¶
-	{O:horta.plantas} «O#precisa/precisam» de [mais sol|mais água|uma poda|um vaso maior|terra nova|outro sítio|mais cuidado|adubo]¶
@horta.facto
-	{horta.obj}¶
-	{S} [plantou|pôs] {O:horta.plantas} {horta.lugar}¶
-	{S} deu-me [um pé|uma muda|um raminho|umas sementes|um vaso] de {horta.nu}¶
-	[reguei|podei|adubei] {O:horta.plantas} [finalmente|outra vez|com a ajuda {Q.de}|sem ajuda|à pressa|com todo o cuidado]¶
-	mudei {O:horta.plantas} de vaso[| finalmente| outra vez| com a ajuda {Q.de}]¶
-	tratei {O:horta.plantas.de} [finalmente|outra vez|com a ajuda {Q.de}|sem ajuda|à pressa|com todo o cuidado]¶
-	[tenho|já tenho|ainda tenho] {O:horta.plantas.um} {horta.lugar}¶
-	a horta {S.de} [está|anda] [uma maravilha|um mimo|cheia de cor|um bocado abandonada|um encanto|linda|enorme|cheia de bichos]¶
-	{S} [percebe imenso|não percebe nada|sabe tudo] de [plantas|jardinagem|hortas|flores|árvores de fruto]¶
@horta.pergunta
-	Como «O#está/estão» {O.tu}?¶
-	E {O.tu}, já «O#deu/deram» flor?¶
-	Tens regado {O.tu}?¶
-	Ainda tens plantas na varanda?¶
-	Já fizeste a tua horta?¶
-	Queres umas sementes de {horta.nu}?¶
@cozinha.ficou
-	delicios«O:o/a/os/as»¶
-	salgad«O:o/a/os/as»¶
-	insoss«O:o/a/os/as»¶
-	perfeit«O:o/a/os/as»¶
-	«O#divinal/divinais»¶
-	ótim«O:o/a/os/as»¶
-	um bocado cr«O:u/ua/us/uas»¶
-	uma delícia¶
-	um desastre¶
-	um sucesso¶
-	«O#melhor/melhores» do que eu esperava¶
-	«O#espetacular/espetaculares»¶
@cozinha.obj
-	{O:cozinha.pratos} «O#ficou/ficaram» {cozinha.ficou}¶
-	{O:cozinha.pratos} «O#desapareceu/desapareceram» [num instante|num ápice|sem deixar rasto|num abrir e fechar de olhos]¶
-	[toda a gente adorou|a família toda adorou|os miúdos adoraram|ninguém quis|ninguém provou] {O:cozinha.pratos}¶
-	ninguém resistiu {O:cozinha.pratos.a}¶
-	a receita {O:cozinha.pratos.de} [é muito mais fácil do que parece|é um segredo de família|leva imenso tempo|tem um truque|é antiga|vem de um livro antigo]¶
-	o forno [avariou|deixou de aquecer|apagou-se] a meio {O:cozinha.pratos.de}¶
@cozinha.facto
-	{cozinha.obj}¶
-	[fiz|tentei fazer|experimentei fazer|acabei de fazer|fiz finalmente|aprendi a fazer] {O:cozinha.pratos.um}[| para a família| só para mim| com a receita {S.de}| para {Q}| sem receita| como a minha avó fazia]¶
-	{S} [ensinou-me a fazer {O:cozinha.pratos.nu}|deu-me a receita {O:cozinha.pratos.de}|fez-me {O:cozinha.pratos.um}|trouxe-me {O:cozinha.pratos.um}|anda a aprender a fazer {O:cozinha.pratos.nu}|está a fazer {O:cozinha.pratos.um}]¶
-	[descobri|encontrei] uma receita [ótima|incrível|facílima|antiga|da minha avó] de {O:cozinha.pratos.nu}¶
-	[estou a fazer|vou fazer|apetece-me fazer|queria aprender a fazer] {O:cozinha.pratos.um}¶
@cozinha.pergunta
-	Ainda tens a receita {O.de}?¶
-	Já experimentaste fazer {O.um}?¶
-	Qual é o teu segredo para {O}?¶
-	Queres a receita?¶
-	Tens alguma receita boa para me dar?¶
@cultura.pred
-	incrível¶
-	genial¶
-	um bocado parad«O:o/a/os/as»¶
-	muito bem feit«O:o/a/os/as»¶
-	uma desilusão¶
-	«O#melhor/melhores» do que eu esperava¶
-	lindíssim«O:o/a/os/as»¶
-	um bocado estranh«O:o/a/os/as»¶
-	viciante¶
-	demasiado comprid«O:o/a/os/as»¶
-	fraquinh«O:o/a/os/as»¶
-	uma maravilha¶
-	emocionante¶
-	divertidíssim«O:o/a/os/as»¶
@cultura.cauda
-	¶
-	 que {S} me recomendou¶
-	 de que te falei¶
-	 sem parar¶
-	 aos bocadinhos¶
-	 {S.com}¶
-	 por causa {S.de}¶
@cultura.obj
-	{O:cultura.todas} [é|está] {cultura.pred}¶
-	o fim {O:cultura.todas.de} [deixou-me sem palavras|é de chorar|não faz sentido nenhum|é perfeito|desiludiu-me imenso|apanhou-me de surpresa]¶
-	a personagem principal {O:cultura.ver.de} [é irritante|é adorável|ficou mal escrita|é o melhor de tudo]¶
@cultura.facto
-	{cultura.obj}¶
-	a personagem principal {O:cultura.ver.de} lembra-me {Q}¶
-	[fiquei fã {O:cultura.todas.de}|não consigo parar de pensar {O:cultura.todas.em}|adorei {O:cultura.todas}|detestei {O:cultura.todas}|achei {O:cultura.todas} um bocado lent«O:o/a/os/as»|chorei imenso com {O:cultura.todas}|ri-me imenso com {O:cultura.todas}|adormeci a meio {O:cultura.todas.de}|não percebi o fim {O:cultura.todas.de}]¶
-	{S} [recomendou-me {O:cultura.todas}|emprestou-me {O:cultura.ler}|falou-me imenso {O:cultura.todas.de}|não se cala com {O:cultura.todas}|está viciad«S:o/a» {O:cultura.todas.em}|achou {O:cultura.todas} genial|odiou {O:cultura.todas}|ofereceu-me {O:cultura.ler}]¶
-	[estou a ver|ando a ver|comecei a ver|acabei de ver|voltei a ver|vi finalmente] {O:cultura.ver}{cultura.cauda}¶
-	[estou a ler|ando a ler|comecei a ler|acabei de ler|voltei a ler|li finalmente] {O:cultura.ler}{cultura.cauda}¶
-	[estou a ouvir|ando a ouvir|comecei a ouvir|descobri] {O:cultura.ouvir}{cultura.cauda}¶
@cultura.pergunta
-	Já conheces {O}?¶
-	O que achaste {O.de}?¶
-	Em que parte vais?¶
-	Queres que te empreste {O}?¶
-	Conheces alguma série boa?¶
@animais.sitio
-	em cima da roupa lavada¶
-	no sofá¶
-	ao sol¶
-	dentro do armário¶
-	em cima do teclado¶
-	numa caixa de cartão¶
-	no cesto da roupa¶
-	na varanda¶
-	debaixo da mesa¶
-	em cima do frigorífico¶
-	à porta da rua¶
-	dentro do lava-loiça¶
-	no meio das almofadas¶
-	em cima da máquina de lavar¶
-	no tapete da entrada¶
@animais.sitio_meu
-	na minha cama¶
-	no meu colo¶
-	em cima da minha mala¶
-	em cima do meu casaco¶
@animais.coisa
-	um copo¶
-	o vaso da sala¶
-	o comando da televisão¶
-	uma planta¶
-	um novelo de lã¶
-	os auscultadores¶
-	um chinelo¶
-	a almofada nova¶
-	o jornal¶
-	a toalha da mesa¶
-	um sapato¶
-	a cortina¶
-	o tapete¶
-	a caixa dos lenços¶
-	uma luva¶
-	o cachecol¶
@animais.coisa_minha
-	as minhas meias¶
-	o meu casaco¶
-	os meus óculos¶
-	a minha mala¶
@animais.estado
-	cada vez mais gord«A:o/a»¶
-	muito mimad«A:o/a»¶
-	chei«A:o/a» de energia¶
-	mais calm«A:o/a»¶
-	muito brincalh«A:ão/ona»¶
-	insuportável¶
-	com um apetite enorme¶
-	preguiços«A:o/a»¶
-	carente¶
-	esquisit«A:o/a» com a comida¶
-	a perder pelo¶
-	lindíssim«A:o/a»¶
-	enorme¶
-	com um pelo lindo¶
-	com a mania que manda¶
-	cada vez mais espert«A:o/a»¶
@animais.gosto
-	a escova¶
-	o banho¶
-	a ração nova¶
-	os brinquedos novos¶
-	a caixa de cartão¶
-	a manta do sofá¶
-	o veterinário¶
-	as visitas¶
-	o aspirador¶
-	a chuva¶
-	o secador¶
-	os pássaros da varanda¶
-	o meu casaco¶
-	a almofada do sofá¶
@animais.obj
-	{A} [dormiu|passou o dia|instalou-se] {animais.sitio}¶
-	{A} [partiu|deitou ao chão|levou|escondeu|roeu|destruiu|desfez|arranhou] {animais.coisa}¶
-	{A} [anda|está] {animais.estado}¶
-	{A} [adora|detesta|não larga] {animais.gosto}¶
-	{A} «A~miou/ladrou» [imenso|sem parar|para o pássaro da janela|ao vizinho|quando ouviu a campainha|para a porta]¶
-	{A} [aprendeu a abrir|descobriu como abrir] [a porta da varanda|o armário da comida|a gaveta das meias|a janela da cozinha|a porta do quarto]¶
-	{A} foi parar [ao quintal do vizinho|ao telhado|ao jardim da frente|a casa da vizinha|à rua|à varanda de baixo]¶
-	{A} fugiu para [o quintal do vizinho|o telhado|o jardim da frente|a rua|debaixo da cama|dentro do armário]¶
-	{A} [fez|inventou] uma brincadeira nova com {animais.coisa}¶
@animais.facto
-	{animais.obj}¶
-	{A} [dormiu|passou o dia|instalou-se] {animais.sitio_meu}¶
-	{A} [partiu|deitou ao chão|levou|escondeu|roeu|desfez|arranhou] {animais.coisa_minha}¶
-	{A} não me [deixa|deixou] [trabalhar|dormir|ler em paz|sair de casa|fechar a porta|arrumar a roupa|estender a roupa]¶
-	{A} «A~miou/ladrou» até eu acordar¶
-	levei {A} ao veterinário e [está tudo bem|não é nada|precisa de dieta|tem de tomar um xarope|portou-se lindamente|fez um escândalo|apanhou um susto|ficou amu«A:ado/ada»]¶
-	[encontrei|apanhei] {A} [a dormir|a brincar|a comer|a esconder-se|a fazer asneiras|enrolad«A:o/a»] {animais.sitio}¶
-	{S} [ficou apaixonad«S:o/a» {A.por}|tem imenso medo {A.de}|trouxe um brinquedo para {A}|quer levar {A} para casa|mandou beijinhos para {A}|não acredita no tamanho {A.de}]¶
-	{A} [aprendeu|já sabe] a [dar a pata|sentar-se|ir buscar a bola|abrir a porta|subir para o sofá|pedir comida]¶
-	{A} [dorme|passa o dia|fica] [a olhar pela janela|ao sol na varanda|enrolad«A:o/a» na manta|em cima do aquecedor|aos pés da cama|no meio da roupa]¶
-	{A} [fez as pazes|anda a brincar|não se dá|implica] [com o gato da vizinha|com o cão do vizinho|com os pássaros|com a almofada nova|com as visitas|com o aspirador]¶
@animais.pergunta
-	Como está {A}?¶
-	E {A}, já está melhor?¶
-	{A} ainda faz asneiras?¶
-	Tens fotografias {A.de}?¶
@casa.avaria
-	avariou outra vez¶
-	começou a fazer um barulho esquisito¶
-	deixou de funcionar¶
-	está a dar o berro¶
-	não para de apitar¶
-	encravou¶
-	está a fazer das suas¶
-	está nas últimas¶
-	desliga-se sozinh«O:o/a/os/as»¶
-	está cada vez mais lent«O:o/a/os/as»¶
@casa.arranjo
-	voltou a funcionar¶
-	ficou como nov«O:o/a/os/as»¶
-	já funciona outra vez¶
-	está impecável¶
@casa.obj
-	{O:casa.coisas} [{casa.avaria}|{casa.arranjo}]¶
-	o vizinho de cima [anda em obras|está a renovar a casa|deixou a água a correr|mudou-se|tem um cão novo|está a pintar a fachada]¶
-	a casa [está|anda] [um caos|uma confusão|de pernas para o ar|um brinco|cheia de caixas|irreconhecível|mais arrumada|um forno com este calor]¶
-	{O:casa.coisas} {casa.avaria} [e o técnico não aparece|e ninguém sabe porquê|mesmo a meio do banho|como sempre]¶
@casa.facto
-	{casa.obj}¶
-	{O:casa.coisas} {casa.avaria} e eu já não sei o que fazer¶
-	pintei [a sala|o quarto|a cozinha|o corredor|a varanda|a casa de banho] de [azul|verde|amarelo|cinzento|cor-de-rosa|bege]¶
-	mudei os móveis [da sala|do quarto|do escritório]¶
-	arrumei finalmente [o sótão|a garagem|a arrecadação|o roupeiro|a despensa|as gavetas]¶
-	pendurei [os quadros|as cortinas|o espelho|as prateleiras]¶
-	montei [a estante|a cama nova|o roupeiro|a secretária]¶
-	{S} [ajudou-me a|ensinou-me a] [pintar a sala|montar a estante|arranjar {O:casa.coisas}|mudar os móveis|arrumar o sótão|pendurar os quadros]¶
-	[arranjei|consegui arranjar|finalmente arranjei|tentei arranjar] {O:casa.coisas}[| sem ajuda| com a ajuda {S.de}| com um vídeo]¶
@casa.pergunta
-	Já acabaste as obras?¶
-	Como ficou a sala?¶
-	Ainda tens problemas com {O}?¶
-	Conheces algum técnico bom?¶
@rua.sitio
-	à beira-rio¶
-	para a serra¶
-	à praia¶
-	ao parque¶
-	pela baixa¶
-	até ao farol¶
-	pela marginal¶
-	ao jardim botânico¶
-	pelo pinhal¶
-	pelo campo¶
-	até ao castelo¶
-	pela costa¶
@rua.obj
-	[o mar estava bravo|o mar estava um espelho|o mar estava gelado|a praia estava cheia|a praia estava vazia|a praia estava linda|o rio estava cheio|o parque estava cheio de gente|a serra estava cheia de nevoeiro|a marginal estava cheia de gente|a água estava gelada|a areia estava a escaldar]¶
-	está [um frio de rachar|um calor insuportável|um vento horrível|um tempo maravilhoso|imenso nevoeiro|uma humidade terrível]¶
-	[choveu|ventou|trovejou] [imenso por aqui|imenso cá na zona|sem parar|o tempo todo|como nunca]¶
-	[não há|nunca vi] [ninguém na praia|tanta gente na rua|tanto trânsito|um céu assim|um mar assim|tantas gaivotas]¶
-	[a praia|a serra|a marginal|a baixa] estava [cheia de gente|cheia de turistas|vazia|lindíssima|cheia de bicicletas]¶
-	[o parque|o jardim|o pinhal|o miradouro|o passeio] estava [cheio de gente|cheio de turistas|vazio|lindíssimo|cheio de famílias]¶
-	o vento [levou|virou|partiu] [o guarda-chuva|o chapéu|as cadeiras|o toldo do café|os vasos da varanda] [à vizinha|ao senhor da frente|a meio da rua|outra vez]¶
-	[as árvores|os jacarandás|as laranjeiras da rua|as cerejeiras|as glicínias] já estão em flor¶
@rua.facto
-	{rua.obj}¶
-	fui [dar uma volta|caminhar|correr|passear|andar de bicicleta] {rua.sitio}[| {S.com}| sem companhia| com a família| com o cão do vizinho]¶
-	apanhei [uma molha|um escaldão|uma constipação|um susto] [na praia|no parque|a caminho de casa|na serra|à beira-rio]¶
-	{S} [descobriu|mostrou-me] [um caminho novo|um miradouro incrível|uma praia escondida|um jardim lindíssimo|um trilho na serra|uma praia sem ninguém]¶
-	[vi|encontrei] [uns golfinhos|um arco-íris enorme|imensas gaivotas|um barco antigo|uma raposa|uns patos|um ninho]¶
-	andei imenso [pela cidade|pela serra|à beira-mar|pelo campo|pelas ruas antigas|pelo bairro]¶
-	[tenho andado|ando] a [caminhar|correr|nadar|andar de bicicleta|fazer caminhadas][ imenso| bastante| {S.com}| sem companhia]¶
-	[fui|fomos] [ao jardim|ao miradouro|à praia|à serra|ao rio|ao parque|à aldeia] [ver o pôr do sol|apanhar ar|dar de comer aos patos|ver o mar|caminhar um bocado|tirar fotografias]¶
-	o [céu|mar|rio|campo|jardim] estava [lindíssimo|cinzento|cheio de cor|um espetáculo|calmíssimo]¶
-	[está|anda|tem estado] um tempo [esquisito|ótimo para passear|de praia|de inverno|maluco|péssimo]¶
@rua.pergunta
-	Tens ido à praia?¶
-	Aí também está frio?¶
-	Ainda corres?¶
-	Conheces algum trilho bom?¶
@saude.estado
-	um bocado constipad«X:o/a»¶
-	com dores de costas¶
-	chei«X:o/a» de tosse¶
-	mort«X:o/a» de cansaço¶
-	muito melhor¶
-	com a garganta inflamada¶
-	com alergias¶
-	com insónias¶
-	com dores de cabeça¶
-	sem voz¶
@saude.facto
-	[ando|estou|fiquei] {saude.estado_eu}¶
-	{S} [anda|está|ficou] {saude.estado.S}¶
-	{S} [torceu|partiu|magoou] [o pé|o pulso|o joelho|o braço|o tornozelo|o ombro]¶
-	fui ao médico e [não é nada|está tudo bem|tenho de fazer análises|tenho de descansar|é só uma constipação|tenho de fazer fisioterapia]¶
-	[o chá de limão|o mel|o descanso|a fisioterapia|a natação|o ioga] [está a ajudar imenso|fez milagres|não está a resultar|é a melhor coisa]¶
-	[comecei|voltei] a [fazer ginástica|nadar|correr|fazer ioga|andar a pé|fazer pilates]¶
-	{S} [está|anda] a recuperar [lindamente|devagarinho|melhor do que se esperava|aos poucos]¶
-	{S} [foi operad«S:o/a» ao|anda com problemas no|fez uma radiografia ao|está a tratar do] [joelho|ombro|pé|pulso|braço|tornozelo]¶
-	[o médico|a médica|o fisioterapeuta|a enfermeira] [disse-me|garantiu-me|explicou-me] que [não é nada|é só cansaço|tenho de descansar|está tudo bem|vai passar|preciso de férias]¶
-	[apanhei|fiquei com] [uma constipação|uma gripe|uma alergia|uma dor de garganta|uma tosse horrível|uma dor nas costas]¶
-	{S} [apanhou|ficou com] [uma constipação|uma gripe|uma alergia|uma dor de garganta|uma tosse horrível|uma dor nas costas]¶
-	{S} [começou a fazer dieta|anda a dormir melhor|já não tem dores|voltou a correr|anda a fazer fisioterapia|anda a nadar|começou a fazer ioga|deixou o açúcar|anda a beber mais água|anda a cuidar-se imenso]¶
-	[estou a|ando a|comecei a|voltei a] [beber mais água|dormir melhor|comer melhor|fazer alongamentos|andar mais a pé|fazer exercício|cuidar mais de mim|deitar-me mais cedo]¶
-	[o meu pai|a minha mãe|a minha avó|o meu avô|o meu tio|a minha tia|o meu irmão|a minha irmã] [está|anda] [muito melhor|a recuperar bem|com dores nas costas|com a tensão alta|com uma gripe|com imensa energia|a fazer fisioterapia|sem dores]¶
-	a [médica|enfermeira|fisioterapeuta|dentista] [foi impecável|explicou tudo muito bem|é um amor|tem imensa paciência|mandou-me descansar|disse que não é nada]¶
@saude.obj
-	[o chá de limão|o mel|o descanso|a fisioterapia|a natação|o ioga] [está a ajudar imenso|fez milagres|não está a resultar|é a melhor coisa]¶
-	[a gripe|a constipação|a alergia|a tosse|o pólen|a humidade|o frio] [anda a atacar toda a gente|não passa|já passou|voltou|deu cabo de mim|está insuportável]¶
-	o centro de saúde [está|anda] [cheíssimo|impecável|sem médicos|cada vez melhor|uma confusão]¶
-	[as análises|os exames|a radiografia|as consultas] [deram tudo bem|correram bem|vieram ótimas|ainda não chegaram]¶
@saude.pergunta
-	Já estás melhor?¶
-	Como vai {S.ele} do pé?¶
-	Já foste ao médico?¶
-	Tens dormido melhor?¶
@geral.pergunta
-	E tu, como estás?¶
-	E por aí, como vão as coisas?¶
-	Contas-me as tuas novidades?¶
-	Como vai a vida?¶
-	E a família, está boa?¶
-	Tudo bem contigo?¶
@horta.mais
-	E {S.ele} tod«S:o/a» orgulhos«S:o/a»¶
-	Mas eu não percebo nada de plantas¶
-	E a culpa foi da chuva¶
-	Mas não desisto¶
-	E já «O#deu/deram» flor¶
-	Mas «O#precisa/precisam» de mais sol¶
-	E a minha avó diz que é da lua¶
-	Mas o vizinho tem uma horta muito melhor¶
-	E os caracóis andam por todo o lado¶
@cozinha.mais
-	E a receita é da minha avó¶
-	Mas ficou um bocado salgad«O:o/a/os/as»¶
-	E {S.ele} repetiu¶
-	E não sobrou nada¶
-	Mas para a próxima ponho menos sal¶
-	E a cozinha ficou num caos¶
-	Mas valeu a pena¶
-	E ainda tenho imenso no frigorífico¶
@cultura.mais
-	E o fim é incrível¶
-	Mas não te vou contar nada¶
-	E a banda sonora é linda¶
-	Mas tens de ver desde o início¶
-	E {S.ele} também está viciad«S:o/a»¶
-	Mas a meio fica um bocado parad«O:o/a/os/as»¶
-	E já vou a meio¶
-	Mas não é para toda a gente¶
@animais.mais
-	E agora está a dormir como um anjo¶
-	Mas é impossível zangar-me {A.com}¶
-	E ainda por cima fica a olhar para mim¶
-	Mas eu adoro-«A:o/a»¶
-	E faz sempre aquela cara de inocente¶
-	Mas está cada vez mais espert«A:o/a»¶
-	E o veterinário diz que está ótim«A:o/a»¶
@casa.mais
-	E o técnico nunca mais aparece¶
-	Mas já está quase tudo arrumado¶
-	E ficou lindíssimo¶
-	Mas ainda falta imenso¶
-	E a casa toda cheira a tinta¶
-	Mas não há paciência para mais¶
-	E eu sem saber o que fazer¶
@rua.mais
-	E estava um vento enorme¶
-	Mas valeu imenso a pena¶
-	E cheguei a casa a pingar¶
-	Mas soube mesmo bem¶
-	E o mar estava lindíssimo¶
-	Mas estou de rastos¶
-	E vi imensas gaivotas¶
@saude.mais
-	Mas já estou melhor¶
-	E {S.ele} também¶
-	Mas isto passa¶
-	E ainda por cima tenho imenso trabalho¶
-	Mas não é nada de grave¶
-	E o médico mandou-me descansar¶
@geral.mais
-	Mas enfim, é a vida¶
-	E eu a achar que já tinha visto tudo¶
-	Mas olha, faz parte¶
-	E ainda bem¶
@horta.abre1
3	{ini}{horta.facto}¶
1	{S} {diz} que {horta.obj}¶
@horta.abre2
3	{trans}{horta.facto}¶
1	{trans}{S} {diz} que {horta.obj}¶
@horta.continua
6	{lig}{horta.facto}¶
3	{lig}{S.ele} {diz} que {horta.obj}¶
2	{evid}{horta.obj}¶
@cozinha.abre1
3	{ini}{cozinha.facto}¶
1	{S} {diz} que {cozinha.obj}¶
@cozinha.abre2
3	{trans}{cozinha.facto}¶
1	{trans}{S} {diz} que {cozinha.obj}¶
@cozinha.continua
6	{lig}{cozinha.facto}¶
3	{lig}{S.ele} {diz} que {cozinha.obj}¶
2	{evid}{cozinha.obj}¶
@cultura.abre1
3	{ini}{cultura.facto}¶
1	{S} {diz} que {cultura.obj}¶
@cultura.abre2
3	{trans}{cultura.facto}¶
1	{trans}{S} {diz} que {cultura.obj}¶
@cultura.continua
6	{lig}{cultura.facto}¶
3	{lig}{S.ele} {diz} que {cultura.obj}¶
2	{evid}{cultura.obj}¶
@animais.abre1
3	{ini}{animais.facto}¶
1	{S} {diz} que {animais.obj}¶
@animais.abre2
3	{trans}{animais.facto}¶
1	{trans}{S} {diz} que {animais.obj}¶
@animais.continua
6	{lig}{animais.facto}¶
3	{lig}{S.ele} {diz} que {animais.obj}¶
2	{evid}{animais.obj}¶
@casa.abre1
3	{ini}{casa.facto}¶
1	{S} {diz} que {casa.obj}¶
@casa.abre2
3	{trans}{casa.facto}¶
1	{trans}{S} {diz} que {casa.obj}¶
@casa.continua
6	{lig}{casa.facto}¶
3	{lig}{S.ele} {diz} que {casa.obj}¶
2	{evid}{casa.obj}¶
@rua.abre1
3	{ini}{rua.facto}¶
1	{S} {diz} que {rua.obj}¶
@rua.abre2
3	{trans}{rua.facto}¶
1	{trans}{S} {diz} que {rua.obj}¶
@rua.continua
6	{lig}{rua.facto}¶
3	{lig}{S.ele} {diz} que {rua.obj}¶
2	{evid}{rua.obj}¶
@saude.abre1
3	{ini}{saude.facto}¶
1	{S} {diz} que {saude.obj}¶
@saude.abre2
3	{trans}{saude.facto}¶
1	{trans}{S} {diz} que {saude.obj}¶
@saude.continua
6	{lig}{saude.facto}¶
3	{lig}{S.ele} {diz} que {saude.obj}¶
2	{evid}{saude.obj}¶
@saude.estado_eu
-	com dores de costas¶
-	com a garganta inflamada¶
-	com alergias¶
-	com insónias¶
-	com dores de cabeça¶
-	sem voz¶
-	muito melhor¶
-	de rastos¶
-	com tosse¶
-	com febre¶
-	com o nariz entupido¶
-	sem energia nenhuma¶
@futebol.obj
-	{O:futebol.equipas} «O#jogou/jogaram» [lindamente|muito mal|como nunca|uma miséria|com uma garra enorme|sem vontade nenhuma|um futebol bonito|ao ataque do princípio ao fim|muito melhor do que eu esperava|com o coração|aos tropeções|sem ideias nenhumas]¶
-	{O:futebol.equipas} «O#ganhou/ganharam» [à rasca|com um golo no fim|sem espinhas|com toda a justiça|com muita sorte|de virada|sem merecer|com um golo de cabeça|com um golo lindíssimo|sem sofrer golos]¶
-	{O:futebol.equipas} «O#perdeu/perderam» [sem merecer|com toda a justiça|mesmo no fim|com um golo de cabeça|sem jogar nada|outra vez|por culpa do árbitro|com um golo na própria baliza|depois de estar a ganhar]¶
-	{O:futebol.equipas} «O#empatou/empataram» [outra vez|mesmo no fim|sem golos|à justa|com um golo de cabeça|sem merecer|depois de estar a perder|depois de estar a ganhar]¶
-	{O:futebol.equipas} «O#levou/levaram» [uma goleada|uma cabazada|um banho de bola|um baile|uma lição|um susto enorme][| em casa| fora| sem reagir| do princípio ao fim]¶
-	{O:futebol.equipas} «O#deu/deram» [um banho de bola|um baile|espetáculo|uma alegria enorme|um desgosto enorme|uma lição de futebol|tudo em campo][| aos adeptos| a toda a gente| à família toda]¶
-	{O:futebol.equipas} [«O#vai/vão» ganhar tudo|não «O#ganha/ganham» nada|«O#está/estão» melhor«O#/es» do que nunca|«O#precisa/precisam» de um treinador novo|«O#merece/merecem» muito mais]¶
-	o [treinador|capitão|avançado|médio|miúdo novo|árbitro|central|extremo] [esteve mal|esteve impecável|não viu nada|fez um jogo enorme|anda perdido|anda num grande momento|lesionou-se outra vez|voltou da lesão|foi o melhor em campo|desapareceu do jogo|não acertou uma]¶
-	{O:futebol.sitios} [estava|ficou] [chei«O:o/a/os/as»|vazi«O:o/a/os/as»|em silêncio|ao rubro|uma loucura|a abarrotar]¶
-	o golo [foi lindíssimo|foi de cabeça|foi um frango|foi mesmo no fim|foi um remate de longe|foi de livre|apareceu do nada|foi anulado|foi de calcanhar|foi um autogolo]¶
-	a [época|liga|taça|seleção] [está|anda] [complicada|a correr lindamente|uma desilusão|cada vez mais renhida|melhor do que nunca|a dar-me cabo dos nervos]¶
-	os adeptos [cantaram o jogo todo|assobiaram o treinador|aplaudiram de pé|não pararam de cantar|saíram tristíssimos|ficaram em êxtase]¶
@futebol.facto
-	{futebol.obj}¶
-	[vi|fui ver|acompanhei|vi finalmente] o jogo [no café|em casa|no estádio|com a família|na televisão|no telemóvel|na rádio][| {S.com}| aos gritos| sem som| até ao fim]¶
-	{S} [ficou rouc«S:o/a» de tanto gritar|não aguentou ver o fim|chorou com o golo|não percebe nada de futebol|só fala do jogo|ficou furios«S:o/a» com o árbitro|saltou do sofá no golo|anda doente pela bola|sabe a equipa toda de cor|discute com a televisão|tem a camisola nova|já não vê futebol]¶
-	[saltei do sofá|gritei imenso|fiquei sem voz|quase me deu uma coisa|não consegui ver o fim|desliguei a televisão|tapei os olhos|abracei toda a gente] [no golo|no fim do jogo|com o golo deles|com o golo dos nossos|de nervos]¶
-	o meu [pai|tio|irmão|avô|primo|cunhado] [não perde um jogo|sabe a equipa toda de cor|discute com o árbitro na televisão|ficou sem voz|chorou como uma criança|não fala de outra coisa|está insuportável com a vitória]¶
-	já [não posso com|não aguento] [o nosso treinador|este árbitro|os comentadores de futebol|tanta conversa de futebol|esta época|tanto sofrimento]¶
@futebol.pergunta
-	Viste o jogo?¶
-	O que achaste do jogo?¶
-	Ainda acreditas no campeonato?¶
-	Vais ver o próximo jogo?¶
-	Já viste o golo?¶
-	Também sofreste?¶
@futebol.mais
-	Mas para a próxima é que é¶
-	E o árbitro não ajudou nada¶
-	Mas pronto, é futebol¶
-	E o estádio a cantar o jogo todo¶
-	Mas que sofrimento¶
-	E eu quase sem unhas¶
-	Mas jogámos melhor¶
-	E ainda falta imenso¶
@politica.obj
-	{O:politica.coisas} [não «O#diz/dizem» nada de jeito|«O#anda/andam» perdid«O:o/a/os/as»|só «O#fala/falam» do mesmo|«O#está/estão» cada vez pior«O#/es»|«O#parece/parecem» uma novela|não «O#percebe/percebem» nada da vida real|«O#prometeu/prometeram» tudo e não «O#fez/fizeram» nada|«O#fugiu/fugiram» às perguntas todas|«O#voltou/voltaram» atrás outra vez|«O#anda/andam» em guerra com toda a gente|não «O#ouve/ouvem» ninguém]¶
-	o debate [foi uma gritaria|foi uma vergonha|foi um tédio|não serviu para nada|foi melhor do que eu esperava|foi só ataques pessoais|não esclareceu nada|foi uma barulheira|foi um circo]¶
-	os políticos [são todos iguais|prometem tudo e não fazem nada|não percebem nada da vida real|só aparecem na televisão quando lhes convém|vivem noutro mundo|não ouvem ninguém]¶
-	a junta [arranjou finalmente|pintou|limpou|renovou|abandonou|mandou arranjar] [o jardim|a estrada|as passadeiras|o parque infantil|o passeio|a praça|o largo da igreja|a fonte]¶
-	o presidente da câmara [prometeu arranjar|mandou arranjar|ainda não arranjou|esqueceu-se de arranjar] [a estrada|os buracos da rua|a iluminação da rua|o passeio da escola|a fonte da praça|o parque]¶
-	o presidente da câmara [inaugurou|anda a mostrar a toda a gente|abriu finalmente] [a piscina municipal|o pavilhão novo|a biblioteca nova|o parque novo|a ciclovia|o centro de saúde novo]¶
-	{O:politica.media} [«O#está/estão» cada vez pior«O#/es»|só «O#fala/falam» do mesmo|«O#tira/tiram»-me do sério|«O#é/são» uma tristeza|«O#exagera/exageram» em tudo|«O#deixa/deixam» qualquer pessoa deprimida]¶
@politica.facto
-	{politica.obj}¶
-	[vi|estive a ver|apanhei|desliguei a meio|não consegui ver] o debate [na televisão|com o meu pai|sem paciência nenhuma|até ao fim|{S.com}|no telemóvel]¶
-	{S} [discute política com toda a gente|não perde um debate|está cada vez mais revoltad«S:o/a»|já não liga a nada disso|anda a ler tudo sobre o governo|ficou furios«S:o/a» com o debate|grita com a televisão|acha que os políticos são todos iguais|quer ir para a junta|anda muito interessad«S:o/a» pela política]¶
-	[já não tenho paciência para|deixei de ver|fujo de|desligo sempre|adormeço com] [os debates|as notícias|o telejornal|os comentadores|os programas de política|as entrevistas aos ministros]¶
-	[ainda não sei|já sei|nem quero saber] em quem votar[| desta vez| para a câmara| para a junta]¶
-	a [câmara|junta] [tirou|mudou|arranjou|pôs finalmente] [as árvores da praça|as flores da rotunda|os contentores do lixo|o parque infantil|as passadeiras|o coreto]¶
@politica.pergunta
-	Viste o debate?¶
-	O que achaste do debate?¶
-	Aí a junta já arranjou a estrada?¶
-	Ainda vês as notícias?¶
-	Já sabes em quem vais votar?¶
@politica.mais
-	Mas enfim, é sempre a mesma coisa¶
-	E ninguém faz nada¶
-	Mas não vale a pena chatear-me¶
-	E o meu pai a gritar com a televisão¶
-	Mas pronto, há coisas piores¶
-	E as pessoas cada vez mais fartas¶
-	E ninguém percebe nada¶
@trabalho.obj
-	{O:trabalho.coisas} [«O#está/estão»|«O#anda/andam»] [uma confusão|a correr bem|a correr mal|um caos|cada vez melhor|um descanso|impecáve«O#l/is»|irreconhecíve«O#l/is»|chei«O:o/a/os/as» de mudanças|um bocado parad«O:o/a/os/as»]¶
-	{O:trabalho.pessoas} [«O#está/estão»|«O#anda/andam»] [insuportáve«O#l/is»|de mau humor|impecáve«O#l/is»|cada vez mais simpátic«O:o/a/os/as»|esquisit«O:o/a/os/as»|chei«O:o/a/os/as» de ideias|cansad«O:o/a/os/as»|a adorar o trabalho|de férias|em teletrabalho]¶
-	o trabalho [está|anda] [uma loucura|mais calmo|a correr bem|a correr mal|cheio de mudanças|um descanso|um bocado parado|uma correria]¶
-	{O:trabalho.pessoas} [é um amor|é impecável|é um bocado esquisit«O:o/a/os/as»|não para de falar|sabe imenso|ajuda toda a gente|tem imensa paciência|faz um café ótimo]¶
-	a empresa [mudou de escritório|está a crescer imenso|anda a mudar tudo|fechou para férias|está cada vez melhor|mudou de chefe|renovou o escritório]¶
@trabalho.facto
-	{trabalho.obj}¶
-	[tenho|ando com|estou com] [imenso trabalho|trabalho até ao pescoço|tanto trabalho|um projeto enorme|uma confusão no trabalho][| ultimamente| como nunca| em cima| outra vez]¶
-	{S} [mudou de emprego|está a adorar o trabalho novo|anda chei«S:o/a» de trabalho|foi promovid«S:o/a»|anda em teletrabalho|detesta o chefe|está de férias|começou num emprego novo|anda cansadíssim«S:o/a»|quer mudar de área|voltou ao escritório]¶
-	[o meu chefe|a minha chefe|o meu colega|a minha colega|a estagiária|o estagiário] [deu-me os parabéns|pediu-me ajuda|anda de mau humor|está de férias|elogiou o meu trabalho|trouxe bolos para toda a gente|ensinou-me imenso|mudou de equipa]¶
-	[mudaram-me de|mudei de] [secretária|equipa|projeto|computador|gabinete|andar]¶
-	[comecei|acabei|apresentei|terminei finalmente] [um projeto novo|o relatório|a apresentação|um trabalho enorme|o curso de formação|a mudança de escritório]¶
-	[estou|ando] em teletrabalho[| outra vez| finalmente| e adoro| e já não aguento]¶
@trabalho.pergunta
-	Como vai o trabalho?¶
-	Ainda estás em teletrabalho?¶
-	Já tens férias?¶
-	Como é a equipa nova?¶
-	O teu chefe já está melhor?¶
@trabalho.mais
-	Mas não me posso queixar¶
-	E ainda por cima o computador encravou¶
-	Mas faz parte¶
-	Mas está quase¶
-	E o café da máquina cada vez pior¶
-	Mas ao menos a equipa é boa¶
-	E as férias nunca mais chegam¶
@futebol.abre1
3	{ini}{futebol.facto}¶
1	{S} {diz} que {futebol.obj}¶
@futebol.abre2
3	{trans}{futebol.facto}¶
1	{trans}{S} {diz} que {futebol.obj}¶
@futebol.continua
6	{lig}{futebol.facto}¶
3	{lig}{S.ele} {diz} que {futebol.obj}¶
2	{evid}{futebol.obj}¶
@politica.abre1
3	{ini}{politica.facto}¶
1	{S} {diz} que {politica.obj}¶
@politica.abre2
3	{trans}{politica.facto}¶
1	{trans}{S} {diz} que {politica.obj}¶
@politica.continua
6	{lig}{politica.facto}¶
3	{lig}{S.ele} {diz} que {politica.obj}¶
2	{evid}{politica.obj}¶
@trabalho.abre1
3	{ini}{trabalho.facto}¶
1	{S} {diz} que {trabalho.obj}¶
@trabalho.abre2
3	{trans}{trabalho.facto}¶
1	{trans}{S} {diz} que {trabalho.obj}¶
@trabalho.continua
6	{lig}{trabalho.facto}¶
3	{lig}{S.ele} {diz} que {trabalho.obj}¶
2	{evid}{trabalho.obj}¶
%horta.plantas
tomateiros	m	p
alfaces	f	p
couves	f	p
pimentos	m	p
abóboras	f	p
morangueiros	m	p
framboesas	f	p
manjericão	m	s
salsa	f	s
coentros	m	p
hortelã	f	s
alecrim	m	s
sardinheiras	f	p
rosas	f	p
hortênsias	f	p
buganvília	f	s
limoeiro	m	s
laranjeira	f	s
oliveira	f	s
orquídeas	f	p
catos	m	p
tulipas	f	p
girassóis	m	p
favas	f	p
pepinos	m	p
cebolas	f	p
feijoeiros	m	p
figueira	f	s
videira	f	s
roseiras	f	p
%cozinha.pratos
sopa de legumes	f	s
caldo verde	m	s
bacalhau com natas	m	s
bacalhau à brás	m	s
arroz de pato	m	s
arroz de marisco	m	s
bolo de laranja	m	s
bolo de cenoura	m	s
tarte de maçã	f	s
pataniscas	f	p
empadão	m	s
lasanha	f	s
arroz doce	m	s
mousse de manga	f	s
pão caseiro	m	s
frango assado	m	s
salada de grão	f	s
açorda	f	s
caldeirada	f	s
cozido	m	s
pastéis de bacalhau	m	p
feijoada	f	s
leite-creme	m	s
sopa de peixe	f	s
panquecas	f	p
bolo de iogurte	m	s
quiche	f	s
bolachas	f	p
polvo à lagareiro	m	s
migas	f	p
%cultura.ver
série	f	s
série nova	f	s
série espanhola	f	s
série coreana	f	s
filme	m	s
filme novo	m	s
documentário	m	s
novela	f	s
peça	f	s
comédia	f	s
minissérie	f	s
programa de culinária	m	s
%cultura.ler
livro	m	s
livro novo	m	s
romance	m	s
banda desenhada	f	s
biografia	f	s
livro de contos	m	s
%cultura.ouvir
podcast	m	s
disco novo	m	s
programa de rádio	m	s
audiolivro	m	s
%casa.coisas
máquina de lavar	f	s
frigorífico	m	s
esquentador	m	s
forno	m	s
aquecedor	m	s
máquina da loiça	f	s
televisão	f	s
secador	m	s
aspirador	m	s
micro-ondas	m	s
torradeira	f	s
máquina do café	f	s
arca congeladora	f	s
exaustor	m	s
ar condicionado	m	s
desumidificador	m	s
campainha	f	s
computador	m	s
impressora	f	s
rádio	m	s
%cultura.todas
série	f	s
série nova	f	s
série espanhola	f	s
série coreana	f	s
filme	m	s
filme novo	m	s
documentário	m	s
novela	f	s
peça	f	s
comédia	f	s
minissérie	f	s
programa de culinária	m	s
livro	m	s
livro novo	m	s
romance	m	s
banda desenhada	f	s
biografia	f	s
livro de contos	m	s
podcast	m	s
disco novo	m	s
programa de rádio	m	s
audiolivro	m	s
%futebol.equipas
seleção	f	s
equipa	f	s
nossos	m	p
rapazes	m	p
miúdos	m	p
equipa feminina	f	s
seleção feminina	f	s
equipa dos miúdos	f	s
%futebol.sitios
estádio	m	s
bancada	f	s
café	m	s
sala	f	s
rua	f	s
casa toda	f	s
%politica.coisas
governo	m	s
parlamento	m	s
oposição	f	s
ministro	m	s
ministra	f	s
presidente da câmara	m	s
presidente da junta	m	s
deputados	m	p
políticos	m	p
câmara	f	s
junta	f	s
%politica.media
notícias	f	p
telejornal	m	s
comentadores	m	p
jornais	m	p
programas de debate	m	p
%trabalho.coisas
escritório	m	s
projeto novo	m	s
computador do trabalho	m	s
teletrabalho	m	s
equipa nova	f	s
empresa	f	s
cantina	f	s
impressora do escritório	f	s
%trabalho.pessoas
chefe	m	s
chefe nova	f	s
colega nova	f	s
colega novo	m	s
estagiário	m	s
estagiária	f	s
"""

    const val TEMAS = "horta cozinha cultura animais casa rua saude futebol politica trabalho"
    const val COISA_DO_TEMA = "horta=horta.plantas cozinha=cozinha.pratos casa=casa.coisas cultura=cultura.todas futebol=futebol.equipas politica=politica.coisas trabalho=trabalho.coisas"
    const val NOMES_F = "Ana Rita Joana Inês Marta Sofia Catarina Beatriz Mariana Carolina Teresa Helena Sara Filipa Raquel Diana Cláudia Patrícia Susana Leonor Matilde Margarida Francisca Madalena Carla Sandra Vera Andreia Daniela Bárbara Mafalda Luísa Isabel Cristina Lúcia Graça Alice Laura"
    const val NOMES_M = "João Pedro Miguel Tiago Rui Nuno Bruno André Paulo Luís Jorge Hugo Diogo Gonçalo Duarte Francisco Tomás Rodrigo Martim Afonso Vasco Filipe Sérgio Renato Carlos Manuel António José Fernando Joaquim Henrique Gustavo Simão Daniel Fábio Vítor Samuel Rafael Artur"
    const val FAMILIA = "mãe:f pai:m irmã:f irmão:m avó:f avô:m tia:f tio:m prima:f primo:m madrinha:f padrinho:m cunhada:f cunhado:m"
    const val ANIMAIS = "gata:f:gato gato:m:gato cadela:f:cao cão:m:cao"
    const val NOMES_ANIMAL = "Pipoca Tareco Farrusco Pantufa Riscas Mia Kiko Luna Simba Nina Bolacha Faísca Tobias Mimi Fred Becas Jade"
    /** As frases curtas, que não levam bits: "tipo:frase|frase|...", um tipo por linha. */
    const val ENCHER = """
saudacao:Olá!|Olá|Então?|Boas!|Ei!|Viva!|Olá olá
reacao:Que giro!|A sério?|Que bom!|Que pena|Não acredito!|Que chatice|Uau|Imagino|Boa!|Fixe!
resposta:Sim!|Ainda não|Claro!|Assim assim|Sim sim|Pois|Já!
apoio:Pois|Enfim|Imagina|Sim sim|Pois é|Bem
despedida:Beijinhos|Bjs|Um beijinho|Abraço|Um abraço|Beijos
riso:Ahah|Ahahah|Eheh|Haha
emoji:😂|😅|😊|🙈|❤️
"""
    /** As palavras que só um tema usa: "tema:palavra palavra ...", um tema por linha. */
    const val PALAVRAS_TEMA = """
horta:abandonada abobora aboboras adubei adubo alecrim alface alfaces alfazema amarel bichinhos bichos bocadinho bonit buganvilia caracois catos cebolas cebolinho coentros comeram couve couves cuidado desisto encanto enorm estragou favas feijoeiros ficar figueira fizeste framboesa framboesas fruto geada girassois girassol granizo horta hortas hortela hortensia hortensias jardinagem junto lado laranjeira limoeiro lind louro lugar maior malmequer manjericao mimo morango morangueiros muda muro oliveira orgulhos orquideas outro pegaram pegou pepinos percebo pimento pimentos plantas plantou poda podei precisar pressa queimou raminho rebentos regado reguei rosas roseira roseiras salsa sardinheira sardinheiras secar sementes sinal terra terraco tomate tomateiros tomilho tratei trist tulipas umas vicos videira
cozinha:acorda adoraram adorou antiga apagou apetece apice aprender aprendi aquecer arroz assado bacalhau bolachas bolo bras caldeirada caldo caseiro cenoura cozido creme deixar delicia delicios desapareceram desastre divinais divinal doce empadao espetacular espetaculares experimentaste experimentei facil facilima fazia feijoada grao insoss instante iogurte lagareiro laranja lasanha legumes leite leva maca manga marisco migas mousse natas otima panquecas pasteis pataniscas pato peixe perfeit polvo ponho pratos provou qual queria quiche quis rasto receita repetiu resistiu salada salgad segredo sobrou sopa sucesso tarte truque
cultura:achei achou adoravel adorei adormeci audiolivro banda biografia bocadinhos cala cauda causa chorar chorei comedia comprid consigo contar contos coreana culinaria cultura demasiado desde desenhada desiludiu detestei disco divertidissim documentario emocionante empreste emprestou escrita espanhola estranh falei falou feit filme fraquinh genial inicio irritante lembra minisserie nenhum odiou ofereceu ouvir palavras peca pensar percebi perfeito personagem podcast pred principal programa recomendou romance sentido serie sonora surpresa viciad viciante
animais:acordar acredita adora agora almofada almofadas animais anjo apaixonad apetite aprendeu aquela armario arranhou asneiras auscultadores baixo beijinhos brincadeira brincalh brincar brinquedo brinquedos buscar cachecol caixa calm cara carente cartao casaco cesto chao chinelo colo comando comida copo cortina debaixo deitou dentro desfez destruiu dorme dormiu enrolad entrada escandalo esconder escondeu escova espert estender gato gaveta gord gosto implica impossivel inocente instalou inventou jornal ladrou larga lava lavada lencos levar levei lindo luva mala manda mania manta medo meias mesa meus mimad minhas miou novelo numa oculos olhar ouviu passaro pata pazes pedir planta portou preguicos racao roeu roupa sair sapato sentar subir tamanho tapete teclado telhado toalha tomar trabalhar veterinario visitas xarope zangar
casa:acabaste amarelo aparece apitar arca arranjei arranjo arrecadacao arrumada arrumado arrumei avaria azul barulho bege berro brinco caixas cheira condicionado congeladora corredor cortinas desliga despensa desumidificador esquentador estante exaustor fachada funciona funcionar garagem gavetas irreconhecivel micro montar montei moveis obras ondas pendurar pendurei pernas pintar pintei porque prateleiras quadros renovar rosa roupeiro sotao sozinh suas tecnico tinta torradeira ultimas video
rua:aldeia andado andei antigas apanhar aqui arco areia assim bairro baixa barco bastante beira bicicleta bicicletas botanico bravo cadeiras calmissimo caminhadas caminhar caminho castelo cerejeiras chapeu cheguei choveu cidade companhia corres costa escaldao escaldar escondida familias farol fomos gaivotas gelada gelado glicinias golfinhos guarda imensas inverno iris jacarandas laranjeiras lindissima maluco maravilhoso marginal miradouro molha mostrou nevoeiro ninho passear patos pelas pessimo pingar pinhal praia rachar raposa ruas senhor serra soube tantas terrivel tirar toldo transito trilho trovejou turistas vasos vazia vazio ventou virou volta zona
saude:acucar ajudar alergia alergias alongamentos alta analises atacar beber braco cansaco cedo chegaram cheissimo constipad consultas correram costas cuidar deitar dentista descansar devagarinho disse dores dormido enfermeira entupido exames exercicio explicou febre fisioterapeuta fisioterapia foste garantiu garganta ginastica grave gripe inflamada insonias ioga irma isto joelho limao magoou medica medico medicos milagres mort nariz natacao ombro operad otimas passar pilates polen poucos preciso pulso radiografia resultar tensao torceu tornozelo tosse tratar vieram
futebol:abarrotar abracei acertou acompanhei acreditas adeptos aguentou alegria anulado apareceu aplaudiram arbitro assobiaram ataque autogolo avancado baile baliza bancada bonito cabazada calcanhar camisola campeonato cantar cantaram capitao central chorou complicada conversa coracao crianca cunhado deles depois desgosto doente empataram empatou epoca equipas espinhas estadio estar esteve extase extremo feminina fora futebol ganha ganham ganhar ganharam ganhou garra goleada golo golos grande gritei gritos jogamos jogar jogaram jogo jogou justa justica lesao lesionou levaram licao livre longe medio merece merecem merecer miseria miudo momento muita nenhumas nervos nosso nossos pararam perderam perdeu perdido primo principio propria proximo rapazes rasca reagir remate renhida rouc rubro sairam saltei saltou selecao silencio sitios sofrer sofreste sofrimento sorte taca tapei treinador tristissimos tropecoes unhas vazi virada vitoria vontade
politica:abandonou abriu acha adormeco aparecem arranjou ataques atras barulheira biblioteca buracos camara chatear ciclovia circo contentores convem coreto debate debates deixam deixei deprimida deputados desligo desta disso dizem enfim entrevistas esclareceu escola esqueceu estive estrada exagera exageram falam fartas fazem fizeram fonte fugiram fujo governo grita gritaria guerra igreja iguais iluminacao inaugurou infantil interessad jeito jornais junta largo lhes limpou lixo media mesma ministra ministro ministros mostrar mundo municipal noticias noutro oposicao ouve ouvem parecem parlamento passadeiras pavilhao percebem perdid perguntas pessoa pessoais pintou piores piscina politica politicos praca presidente programas prometem prometeram prometeu qualquer quem quero real revoltad rotunda sabes serio serviu sobre tedio telejornal tira tiram tirou todos tristeza vale vergonha vivem voltaram votar
trabalho:adorar apresentacao apresentei area bolos calmo cansad cansadissim cantina chefe chegam colega correria curso elogiou emprego empresa estagiaria estagiario falar fechou formacao gabinete humor impecave insuportave irreconhecive mudanca mudancas mudaram parabens parado pediu pescoco projeto promovid queixar relatorio simpatic teletrabalho terminei ultimamente
"""
}
