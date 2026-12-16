package app.reczi.pgp.core

/**
 * O léxico e os moldes do [Cancioneiro] (o poema da 1.8). Gerado por pesquisa/poema/exportar.py a
 * partir do lexico.py e do verso.py: não editar à mão.
 *
 * As listas (palavras, formas e pesos) e os [TEMPOS] são o formato: NUNCA alterar, reordenar nem
 * mudar um peso, ou os poemas já enviados deixam de abrir. O `CancioneiroTest` fixa-os com um
 * SHA-256. Os moldes, os temas e os verbos dos moldes não levam dados: podem mudar, desde que
 * nenhuma palavra deles seja forma de uma palavra das listas (o teste confirma).
 *
 * Notação (a do lexico.py), com o peso depois de "#":
 * - substantivos: "singular" ou "singular/plural";
 * - adjetivos: "masculino" ou "masc/fem" ou "masc/fem/masc. plural/fem. plural";
 * - verbos: "infinitivo" ou "infinitivo:forma=valor,..." para as formas irregulares;
 * - rimas: "classe: palavra/género#peso ...";
 * - temas: "tema: palavra/género ...; título | título ...".
 */
internal object CancioneiroLexico {
    /** As formas dos verbos que os moldes usam (e que o leitor conhece), por esta ordem. */
    const val TEMPOS = "c3p c3s e1s e2s e3p e3s f1s f2s f3p f3s ger i1s i3p i3s inf naoordem ordem p1s p2s p3p p3s s3p s3s"

    /** Substantivos masculinos (na lista N vêm primeiro). */
    const val NOMES_M = """
abismo#319 abrigo#701 acaso#812 alvor#51 anel#764 anjo#1080 arvoredo#60 assobio#123 astro#386
aroma#245 azulejo#206 baloiço#55 baú#252 berço#366 beiral#51 bordado#186 bosque#375 braço#1370
brinquedo#698 búzio#160 barro#641 bando#635 cabelo#1861 campanário#72 canteiro#245 cântico#216
casaco#497 castanheiro#54 cedro#161 céu#1572 chão/chãos#1440 chapéu#511 cipreste#56 claustro#75
colo#520 começo#1467 cometa#289 corpo#3057 corredor#751 cravo#291 crepúsculo#216 cume#208 cisne#192
corvo#267 cordeiro#365 cortejo#211 coro#418 degrau#354 delírio#259 deserto#677 dedo#1165
domínio#1207 dono#1214 sono#786 eco#454 eclipse#334 encanto#335 engano#497 enigma#299 espaço#2560
espanto#257 espelho#779 espírito#1520 eucalipto#225 feitiço#316 fim/fins#3864 fio#813 fogo#1708
fôlego#324 fruto#795 futuro#2203 farrapo#121 filho#4489 fantasma#684 fundo#2067 gesto#557
girassol/girassóis#173 grilo#187 galho#297 gemido#158 horizonte#991 horror/horrores#646 instante#612
idioma#815 jasmim/jasmins#129 joelho#618 jogo#4413 jardineiro#158 lábio#602 lago#948 laço#632
lençol/lençóis#385 leito#380 lenço#294 limiar#192 lírio#177 livro#3564 lobo#749 lume#165 luto#525
leão/leões#1101 lugar/lugares#4312 manto#383 mármore#273 medo#2773 melro#51 milagre#780 mistério#746
monge#537 mundo#6723 murmúrio#71 musgo#104 movimento#2531 naufrágio#163 navio#1102 nome#5007
norte#2640 ombro#660 orvalho#108 ouro#1709 olival/olivais#94 pai#4446 peito#974 perfume#542
pescador#487 pinheiro#580 poema#851 poente#121 poeta#810 portão#631 porto#2336 povo#2781 pranto#163
príncipe#1251 pássaro#585 passeio#749 pinhal/pinhais#187 pombal/pombais#158 prazer/prazeres#1309
pulso#425 quintal/quintais#470 quadro#1272 ramo#1126 rasto#138 relâmpago#266 remo#273 riso#529
rochedo#143 rosto#1484 rouxinol/rouxinóis#98 rebanho#301 reino#1375 rei#2006 rumo#789 sangue#1461
segredo#1243 sinal/sinais#1874 sol/sóis#1855 sonho#2085 sorriso#848 salgueiro#287 sapato#703
silêncio#1279 seio#646 susto#380 tapete#455 templo#747 tesouro#673 tijolo#408 trevo#181 tronco#408
túmulo#486 telhado#477 trono#492 trigo#404 trovão/trovões#265 universo#1210 vale#2222 vaso#492
veleiro#128 verão/verões#1577 verso#508 vestido#1046 vidro#759 vulto#133 véu#292 vinho#1048
zumbido#144 modo#2226 pastor#844 raio#1232 cavaleiro#668 esforço#1385 moço#294 resto#1749 leite#1127
lar#840 muro#721 comboio#532 oceano#764 exemplo#3177 cabo#1558 tom#1476 centro#3233 mestre#1358
termo#2218 costume#835 papel#2606 palácio#922 solo#1337 conselho#2221 assento#575 engenho#228
leme#293 perfil#1663 cérebro#932 louro#231 pano#556 touro#440 império#724 poço#622 princípio#1515
veneno#476 nariz#777 terreno#1073 ritmo#850 símbolo#1010 globo#1611 mato#1154 motivo#2312
talento#954 chá#830 bico#518 recado#611 teatro#1218 tio#1005 propósito#1082 reflexo#501 estilo#1725
licor#177 copo#843 mosteiro#304 impulso#554 galo#487 lavrador#160 metal#879 pescoço#798 botão#713
baile#711 instrumento#1197 excesso#567 osso#763 herói#1135 intervalo#731 carvalho#850 freio#355
discurso#1199 piloto#1075 drama#892 granito#250 banquete#234 bicho#523 instinto#318 arrepio#214
anseio#202 tumulto#283 limite#1539 triunfo#386 esqueleto#278 traço#549 piano#521 foco#1254 farol#440
autor#2179 conceito#1422 aposento#183 membro#2754 pomar#165 conforto#477 busto#192 prato#904
capricho#250 peixe#1311 padrão#1571 marinheiro#357 gato#1169 mago#370 leitor#1078 soneto#116
planeta#1442 estômago#514 café#1693 lustre#106 banho#1316 barulho#877 juízo#577 labirinto#274
arbusto#272 imperador#537 herdeiro#425 cordão#327 traje#422 portal#1201 travesseiro#292 palhaço#581
duque#424 mensageiro#330 pesadelo#549 verbo#394 pintor#372 vulcão#353 avô#638 grupo#4881 parque#1630
monumento#500 arroio#146 hábito#732 ofício#443 candeeiro#110 paraíso#727 ambiente#1908 boi#516
contraste#465 ferreiro#235 compasso#167 buraco#756 salão#871 mordomo#193 estandarte#153 pente#223
trilho#394 sobrinho#587 rito#281 nascimento#1097 volume#1194 romance#954 atalho#211 macaco#634
forno#427 mastro#188 asilo#356 mito#770 garoto#1161 diálogo#827 operário#407 disco#1099 fogão#315
contorno#309 sulco#122 concerto#679 timbre#182 bolo#932 recinto#250 jumento#136 calafrio#128
eixo#670 queijo#795 pavilhão#356 sermão#321 colchão#315 urso#486 flanco#180 emblema#238 penhasco#199
furacão#640 letreiro#146 veado#201 cesto#201 palco#1176 dique#144 camarim#190 título#1868
filósofo#447 terreiro#193 oleiro#82 teclado#570 sonhador#210 óleo#826 hotel#1493 humor#1083
relevo#303 painel#787 gole#241 rato#706 topo#902 cobertor#363 fragmento#405 ovo#979 bigode#303
papagaio#297 sofá#666 bezerro#134 sertão#422 nadador#243 inventor#285 átomo#269 jarro#106
carrinho#441 couro#437 fósforo#272 terraço#328 canário#148 recorte#179
"""

    /** Substantivos femininos (na lista N vêm a seguir aos masculinos). */
    const val NOMES_F = """
água#3688 alma#1543 aldeia#1075 ânsia#177 asa#737 aurora#360 ave#753 andorinha#144 angústia#291
aflição/aflições#243 abelha#461 amiga#1726 boca#1914 bruma#95 brisa#334 barca#255 barba#531
borboleta#467 brasa#208 beira#822 beleza#1509 cadeira#1018 cama#1629 campina#653 candeia#116
casa#6542 cascata#246 cicatriz/cicatrizes#369 cinza#695 colina#475 concha#285 coroa#821 criança#3776
culpa#1515 caverna#504 cabana#287 capa#1146 cabeça#2874 canela#324 carne#1167 catedral/catedrais#404
cereja#247 chave#1609 corda#710 costa#2140 crença#786 curva#606 cortina#409 distância#1379
dúvida#1728 dama#688 desgraça#432 desilusão/desilusões#237 encosta#366 escola#3761 esperança#1529
estação/estações#1688 estátua#539 esposa#1636 esfera#672 face#1358 falésia#110 febre#624 fenda#268
floresta#1364 folha#1324 fome#1523 fonte#2261 força#3297 fruta#693 fera#393 festa#2482 flauta#219
fita#764 gaivota#166 garganta#604 gota#490 graça#2249 gruta#232 gaiola#244 gaveta#325 gargalhada#199
glória#822 grandeza#354 herança#591 hera#157 história#4644 horta#439 ilha#1903 imagem/imagens#2870
inquietação/inquietações#176 intuição/intuições#300 jarra#134 lágrima#707 lâmpada#411 lembrança#788
lenda#931 letra#1442 lira#253 luz/luzes#2251 lama#534 lareira#243 lenha#296 madeira#1218 mãe#4535
manhã#2574 mão/mãos#3262 mágoa#251 mesa#1407 montanha#1213 morte#3440 música#3919 máscara#766
mulher/mulheres#5254 menina#2168 musa#351 mancha#553 mansão/mansões#465 nave#698 névoa#160
natureza#1550 origem/origens#1632 ovelha#386 página#2355 paisagem/paisagens#689 palavra#3285
pálpebra#142 paz/pazes#2453 pele#1205 pena#2439 planície#236 porta#2166 prece#261 promessa#915
pomba#230 presença#1736 pressa#615 princesa#1172 pupila#172 palma#698 parede#1378
passagem/passagens#1443 perna#1235 pintura#921 prata#781 raiz/raízes#942 rainha#1429 roda#974
romã#100 ruína#435 rocha#887 rede#3326 relva#168 sala#2256 sede#1511 serra#1271 sereia#333
sorte#1635 seda#351 selva#402 saia#877 terra#3341 tinta#594 torre#1019 teia#252 tenda#326 toalha#481
tristeza#748 trovoada#235 tormenta#144 varanda#376 viagem/viagens#2041 vila#1534 viola#537
voz/vozes#2300 vela#719 vergonha#1147 vaidade#230 virtude#612 visão/visões#1655 viúva#450
janela#1197 ideia#2744 arte#2335 consciência#1153 frente#3279 honra#1020 taça#718 treva#386
sensação#1159 certeza#2322 irmã#1841 canção#1219 expressão#1335 existência#1225 imaginação#562
ciência#1884 mudança#2251 maravilha#758 folhagem/folhagens#110 essência#494 vitória#2065
margem/margens#932 ambição#416 banda#1837 doença#1691 entrada#1720 confusão#936 noiva#652 roupa#1914
ausência#918 rapariga#571 trança#202 ponte#1252 resposta#2240 filosofia#923 cena#1909 impressão#1056
incerteza#422 guitarra#524 atenção#2673 diferença#1886 frase#1311 quadra#581 deusa#528 chaga#317
aparição#413 intenção#1234 linguagem/linguagens#1176 costura#283 energia#2285 revolta#778 haste#209
ironia#492 superfície#824 inspiração#773 recordação#289 feição#150 região#3560 extensão#934
ocasião#1111 náusea#221 garra#385 fortaleza#1005 união#1784 tradição#1215 noção#797 coluna#924
atmosfera#613 trombeta#130 sacola#330 gazela#107 casca#354 escadaria#222 lanterna#383 respiração#440
aliança#892 costureira#153 ninfa#103 estrofe#103 fibra#513 cozinha#1129 manteiga#430 tocha#312
espiga#119 bacia#564 cauda#335 aranha#651 vertigem/vertigens#113 surpresa#1278 bruxa#513
meditação#280 antiguidade#332 atitude#1325 ansiedade#617 homenagem/homenagens#1149 adega#178
vaca#649 madrinha#273 aparência#817 malha#312 experiência#2100 unidade#1934 invenção#471
colheita#457 laranja#693 intriga#275 lição#869 medalha#861 legenda#884 esponja#281 variedade#959
profecia#322 separação#612 regra#1706 preguiça#315 sensibilidade#424 metáfora#318 vigília#210
"""

    /** Adjetivos. */
    const val ADJETIVOS = """
alto#3461 amargo#396 amarelo#1076 antigo#2489 ardente#318 áspero#195 atento#647 azul#2382 baixo#2862
belo#2141 bom/boa/bons/boas#8584 bravo#738 breve#2091 brando#247 branco#2521 calado#597 calmo#1320
cansado#1198 claro#3172 cego#765 celeste#475 cheio#1990 cinzento#325 comum#3647 contente#842
cruel#856 curto#1744 delicado#552 distante#1293 divino#739 doce#2122 doente#1684 dourado#762
escuro#1062 esguio#75 esquecido#736 estranho#1872 eterno#808 feliz#4386 feroz#431 fiel#1295 fino#723
firme#1186 forte#4265 frágil/frágil/frágeis/frágeis#732 fresco#672 frio#1651 gelado#599 gentil#656
grande#10324 grave#1946 húmido#168 humilde#765 imenso#1015 infinito#616 inquieto#205 inteiro#1892
jovem/jovem/jovens/jovens#4579 largo#1193 lento#823 ligeiro#336 limpo#1164 lindo#2526 longo#3102
louco#1726 luminoso#300 macio#388 magro#492 manso#254 maduro#559 meigo#217 morno#230 negro#2157
nobre#1215 novo#8070 nu/nua/nus/nuas#786 oculto#446 ousado#401 pálido#231 pequeno#3547 perdido#1466
perfeito#2016 pesado#1152 pobre#2316 profundo#1181 pronto#1845 puro#1075 quente#2050 quieto#642
rápido#2265 raro#1015 rasgado#240 redondo#542 rude#391 sagrado#934 salgado#527 secreto#1005
sereno#355 severo#532 silencioso#411 simples/simples/simples/simples#4359 sombrio#472 sonoro#623
suave#1007 sujo#888 surdo#424 tardio#242 tenro#148 terno#346 tímido#479 tranquilo#853 triste#2304
último#4802 vago#1314 vazio#1156 velho#2462 veloz#390 verde#2881 vermelho#1882 alegre#1887 amado#873
amoroso#596 ausente#647 brilhante#1262 constante#1636 distraído#257 errante#220 estreito#524
famoso#1897 faminto#308 fechado#1356 aberto#2235 fugidio#24 guardado#485
imóvel/imóvel/imóveis/imóveis#974 inocente#1185 intenso#924 íntimo#616 magoado#294 misterioso#633
molhado#498 obscuro#388 orgulhoso#747 parado#1402 pensativo#118 precioso#649 querido#1683
radiante#299 risonho#87 roxo#496 selvagem/selvagem/selvagens/selvagens#1197 sincero#716
solitário#571 sozinho#2132 sublime#289 transparente#779 valente#678 vasto#666 ameno#185
cristalino#234 dormente#233 erguido#349 escondido#794 mágico#880 mortal#1097 noturno#626
outonal/outonal/outonais/outonais#43 pacífico#840 primaveril/primaveril/primaveris/primaveris#59
quebrado#705 sedento#172 sonolento#106 tenebroso#155 vadio#634 vibrante#393 humano#3139 mudo#1116
natural#3127 verdadeiro#2154 imortal#495 incerto#376 alheio#469 infeliz#823 justo#1224 único#3654
fraco#1096 absurdo#848 diferente#5486 honesto#574 digno#683 amplo#1092 pequenino#283 singular#653
descontente#309 interior#2486 agudo#403 leal#854 inerte#218 consciente#815 bonito#2140 loiro#690
discreto#469 grato#608 pleno#1036 semelhante#1821 completo#1805 infantil#1718 primitivo#390
informe#651 indiferente#477 sério#2494 generoso#421 curioso#826 marítimo#436 solene#373 comprido#390
voraz#285 irreal#234 anónimo#260 materno#430 sensual#603 delicioso#581 fixo#688 absoluto#875
gigante#1488 glorioso#339 descoberto#1229 nervoso#945 extenso#573 sentimental#475 colossal#247
hostil#545 evidente#949 disposto#982 juvenil#850 obediente#229 satisfeito#724 esperto#568
sentado#866 deitado#503 rigoroso#388 célebre#442 longínquo#167 definitivo#602 místico#346
carinhoso#319 pintado#475 espiritual#1000 original#3136 modesto#388 inteligente#1552 encantador#393
normal#2695 intacto#336 aéreo#1227 liso#703 duvidoso#313 remoto#583 moreno#689 denso#342 repleto#461
gigantesco#395 vital#934 confuso#722 solar#1471 festivo#234 nativo#886 latente#268 mútuo#427
doméstico#897 celestial#420 abundante#480 maravilhoso#1613 acordado#728 subterrâneo#424
ancestral#785 espontâneo#405 especial#4422 perturbado#268 enorme#2143
"""

    /** Verbos intransitivos. */
    const val VERBOS_I = """
arder#391 adormecer#365 amanhecer#477 brilhar#1021 cantar#2251 chegar#6264 chorar#1646 correr#2605
crescer#2204 dançar#2479 descansar#1084 desaparecer#1127 desmaiar#375 despertar#839
dormir:p1s=durmo,s1s=durma#2518 envelhecer#366 errar#1651 flutuar#308
fugir:p1s=fujo,p2s=foges,p3s=foge,p3p=fogem,s1s=fuja#1642 gemer#396 girar#1176 gritar#1603
hesitar#325 mergulhar#679 morar#2558 morrer#3885 murmurar#129 nascer#2137 navegar#556 partir#9794
pousar#501 regressar#950 rezar#913 rolar#1196 saltar#1072 sangrar#464 sofrer#2403
sorrir:p1s=sorrio,p2s=sorris,p3s=sorri,p1p=sorrimos,p3p=sorriem,s1s=sorria#1174
subir:p2s=sobes,p3s=sobe,p3p=sobem#1805 suspirar#284 sussurrar#269 tardar#3321 tombar#319 tremer#606
cair:p1s=caio,p2s=cais,p3s=cai,p1p=caímos,p3p=caem,e1s=caí,e2s=caíste,e3s=caiu,e1p=caímos,e3p=caíram,i1s=caía,s1s=caia#2883
viajar#1739 viver#5420 voar#1443 voltar#7533 enlouquecer#425 entristecer#199 amadurecer#290
vibrar#328 demorar#1543 durar#2132 descer#1211 trabalhar#6942 respirar#949 brincar#1578 namorar#928
avançar#1355 escapar#1113 resistir#920 conversar#3369 permanecer#1787 pular#886 falhar#1678
insistir#1048 concordar#1692 sobreviver#1108 aparecer#3303 continuar#4515 acreditar#4370
confiar#1536 assistir#2048 reparar#826 cansar#698 faltar#4807 acabar#4962 passar#7456 pensar#5712
falar#8472 cuidar#1874 agir#1694 fingir#997 ceder#1709 mentir:p1s=minto,s1s=minta#2821
"""

    /** Verbos transitivos. */
    const val VERBOS_T = """
abraçar#1062 acender#606 amar#3738 apagar#1007 arrancar#790 arrastar#625 atravessar#1029 beber#1973
cobrir:p1s=cubro,s1s=cubra#1470 colher#572 contar#7247 consolar#563 cruzar#923 desenhar#1411
embalar#256 enfeitar#258 esconder#1385 escolher#3070 escrever#3398 esquecer#2648 guardar#2625
iluminar#491 inundar#250 jurar#1320 lavar#1451 lembrar#4203 levar#5569 libertar#876 molhar#643
mostrar#4504 ouvir:p1s=ouço,s1s=ouça#3803 perdoar#1018 pintar#1295 plantar#1693 procurar#3577
recordar#1197 rasgar#435 regar#311 revelar#2007 salvar#2148 secar#1637
sentir:p1s=sinto,s1s=sinta#5326 soltar#1450 tecer#235 tocar#2787 varrer#314
vestir:p1s=visto,s1s=vista#3726 chamar#4547 buscar#3537 abrir#3105 adivinhar#737 aquecer#503
cheirar#1216 desejar#2563 esperar#5161 juntar#3382 merecer#2128 provar#3747 quebrar#1908
separar#1105 unir#1488 agradecer#1637 conhecer#4586 reconhecer#1659 acordar#4158 alcançar#1782
apertar#893 bordar#989 coser#180 escutar#1545 inventar#880 prometer#1620 encher#1012 esvaziar#265
olhar#5530 achar#7583 mandar#2866 vencer#1851 adorar#2339 fechar#1884 levantar#1953 criar#3513
calar#1619 estender#908 mover#1116 julgar#1189 entender#3965 receber#4054 abandonar#1357 temer#2668
negar#1387 acompanhar#1939 ignorar#1055 ensinar#2589 compreender#1305 dobrar#862 imaginar#2420
tratar#3651 animar#943 formar#7934 espalhar#1077 tentar#4561 envolver#1965 defender#2188 ajudar#5960
inspirar#902 causar#4993 apanhar#865 obedecer#582 transformar#1761 aprender#2555 ofender#532
admirar#798 pegar#3447 misturar#1487 pisar#911 afastar#1310 apresentar#3658 devorar#283
aproximar#1344 ocupar#1531 oferecer#2527 recolher#770 confessar#970 assustar#858 aproveitar#1673
explicar#2767 enviar#2186 acertar#1095 estudar#2590 dividir#1411 arrumar#955 aguardar#1161
terminar#2570 morder#585 afirmar#2902 perceber#2624 ordenar#763 permitir#3089 curar#1442
visitar#3289 comparar#998 confundir#747 convidar#1198 percorrer#696 mexer#1362 aumentar#3013
anunciar#1892 suportar#1395 declarar#1511 encarar#859 alterar#818 dirigir#1504 exigir#1576
desviar#732 estragar#856 agarrar#671 respeitar#2659 evitar#1753 descrever#1614 esfregar#390
recusar#1362 acalmar#765 discutir#1581 puxar#1127 escalar#1518 resolver#2052 torcer#712
considerar#2458 atender#1560 preparar#1881 experimentar#1113 decidir#2548 dedicar#1120 implorar#600
alimentar#1394 aconselhar#542 observar#1624 convencer#869 cultivar#687 segurar#2558 partilhar#977
admitir#1230 derrubar#918 lamber#402 atrasar#883 afundar#487 seguir:p1s=sigo,s1s=siga#4475
servir:p1s=sirvo,s1s=sirva#2687 pedir:p1s=peço,s1s=peça#4861 repetir:p1s=repito,s1s=repita#1310
"""

    /** Palavras de rima, por classe (só as classes com 4 ou mais). */
    const val RIMAS = """
ade: saudade/f#510 verdade/f#3892 vontade/f#1981 tempestade/f#816 eternidade/f#382 liberdade/f#1651 claridade/f#118 mocidade/f#217 amizade/f#938 piedade/f#457 idade/f#2085 felicidade/f#964 bondade/f#422 novidade/f#783 serenidade/f#211 imensidade/f#16
ao: solidão/f#433 ilusão/f#477 paixão/f#924 razão/f#1794 emoção/f#646 multidão/f#603 escuridão/f#410 gratidão/f#437 clarão/m#81 serão/m#1847 pião/m#93 oração/f#646
or: dor/f#1632 cor/f#1500 rumor/m#236 ardor/m#90 fulgor/m#61 tremor/m#169 pudor/m#139 vapor/m#422 temor/m#263 louvor/m#267 esplendor/m#189 clamor/m#174 sabor/m#570 tambor/m#229 calor/m#1062
ia: alegria/f#1122 poesia/f#828 magia/f#628 melodia/f#294 fantasia/f#721 harmonia/f#464 nostalgia/f#239 ousadia/f#267 romaria/f#110 travessia/f#267 valentia/f#113 sabedoria/f#540 companhia/f#1651 ventania/f#100 melancolia/f#164 sinfonia/f#145
ida: vida/f#6497 ferida/f#464 partida/f#1271 despedida/f#444 avenida/f#1047 subida/f#398 descida/f#270 saída/f#1400 ermida/f#66 corrida/f#1122 guarida/f#65
ada: estrada/f#1400 alvorada/f#226 jornada/f#762 chegada/f#1062 morada/f#410 balada/f#371 geada/f#88 enseada/f#132 escada/f#489 fada/f#306 almofada/f#223 toada/f#55
ento: momento/m#3892 pensamento/m#1122 tormento/m#125 lamento/m#426 alento/m#101 firmamento/m#70 sentimento/m#1062 juramento/m#290 esquecimento/m#357 convento/m#278 elemento/m#742
ura: ternura/f#160 loucura/f#721 altura/f#1651 aventura/f#742 amargura/f#156 brancura/f#45 doçura/f#189 figura/f#1033 frescura/f#160 verdura/f#63 candura/f#26 criatura/f#504 formosura/f#45 lonjura/f#14 planura/f#19
ente: gente/f#3679 corrente/f#912 semente/f#319 nascente/f#311 torrente/f#100 serpente/f#282 continente/m#721 oriente/m#816 ocidente/m#524 dente/m#504 parente/m#470 vertente/f#220
eira: oliveira/f#1202 cerejeira/f#103 fogueira/f#267 ribeira/f#246 bandeira/f#964 poeira/f#422 videira/f#115 figueira/f#259 palmeira/f#205 laranjeira/f#132 macieira/f#77 ladeira/f#197 roseira/f#66 soleira/f#55 brincadeira/f#863 sementeira/f#30
ado: passado/m#2571 fado/m#152 prado/m#342 pecado/m#637 cuidado/m#1439 arado/m#81 legado/m#578 cajado/m#109 bocado/m#451 condado/m#352
inho: caminho/m#2210 carinho/m#682 ninho/m#393 moinho/m#302 espinho/m#199 linho/m#149 pinho/m#220 vizinho/m#711 rosmaninho/m#42
ino: destino/m#1343 menino/m#1253 hino/m#603 sino/m#382 peregrino/m#149 violino/m#274
ela: donzela/f#152 capela/f#398 tigela/f#205 aguarela/f#35 procela/f#1 cancela/f#152 viela/f#76 tela/f#1033 panela/f#403 costela/f#199
elo: castelo/m#794 novelo/m#49 anelo/m#12 apelo/m#451 desvelo/m#13 selo/m#510
im: alecrim/m#137 cetim/m#91 clarim/m#49 festim/m#84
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

    /** Verbos dos moldes (não levam dados): presente, pretérito, imperfeito e conjuntivo. */
    const val VERBOS_MOLDE = """
ser: p=sou,és,é,somos,são; e=fui,foste,foi,fomos,foram; i=era,eras,era,éramos,eram; s=seja,sejas,seja,sejamos,sejam
estar: p=estou,estás,está,estamos,estão; e=estive,estiveste,esteve,estivemos,estiveram; i=estava,estavas,estava,estávamos,estavam; s=esteja,estejas,esteja,estejamos,estejam
ter: p=tenho,tens,tem,temos,têm; e=tive,tiveste,teve,tivemos,tiveram; i=tinha,tinhas,tinha,tínhamos,tinham; s=tenha,tenhas,tenha,tenhamos,tenham
ir: p=vou,vais,vai,vamos,vão; e=fui,foste,foi,fomos,foram; i=ia,ias,ia,íamos,iam; s=vá,vás,vá,vamos,vão
vir: p=venho,vens,vem,vimos,vêm; e=vim,vieste,veio,viemos,vieram; i=vinha,vinhas,vinha,vínhamos,vinham; s=venha,venhas,venha,venhamos,venham
ver: p=vejo,vês,vê,vemos,veem; e=vi,viste,viu,vimos,viram; i=via,vias,via,víamos,viam; s=veja,vejas,veja,vejamos,vejam
saber: p=sei,sabes,sabe,sabemos,sabem; e=soube,soubeste,soube,soubemos,souberam; i=sabia,sabias,sabia,sabíamos,sabiam; s=saiba,saibas,saiba,saibamos,saibam
poder: p=posso,podes,pode,podemos,podem; e=pude,pudeste,pôde,pudemos,puderam; i=podia,podias,podia,podíamos,podiam; s=possa,possas,possa,possamos,possam
querer: p=quero,queres,quer,queremos,querem; e=quis,quiseste,quis,quisemos,quiseram; i=queria,querias,queria,queríamos,queriam; s=queira,queiras,queira,queiramos,queiram
dizer: p=digo,dizes,diz,dizemos,dizem; e=disse,disseste,disse,dissemos,disseram; i=dizia,dizias,dizia,dizíamos,diziam; s=diga,digas,diga,digamos,digam
fazer: p=faço,fazes,faz,fazemos,fazem; e=fiz,fizeste,fez,fizemos,fizeram; i=fazia,fazias,fazia,fazíamos,faziam; s=faça,faças,faça,façamos,façam
dar: p=dou,dás,dá,damos,dão; e=dei,deste,deu,demos,deram; i=dava,davas,dava,dávamos,davam; s=dê,dês,dê,dêmos,deem
ficar: p=fico,ficas,fica,ficamos,ficam; e=fiquei,ficaste,ficou,ficámos,ficaram; i=ficava,ficavas,ficava,ficávamos,ficavam; s=fique,fiques,fique,fiquemos,fiquem
deixar: p=deixo,deixas,deixa,deixamos,deixam; e=deixei,deixaste,deixou,deixámos,deixaram; i=deixava,deixavas,deixava,deixávamos,deixavam; s=deixe,deixes,deixe,deixemos,deixem
perder: p=perco,perdes,perde,perdemos,perdem; e=perdi,perdeste,perdeu,perdemos,perderam; i=perdia,perdias,perdia,perdíamos,perdiam; s=perca,percas,perca,percamos,percam
"""

    /** Moldes de verso (ver Cancioneiro.Molde). */
    const val MOLDES = """
o1 N1 A1 VI1.p
o1 N1 VI1.p no2 N2
o1 N1 do2 N2 VI1.p
o1 N1 VI1.p A1
há um1 N1 A1 no2 N2
e o1 N1 , A1 , VI1.i
mas o1 N1 A1 não VI1.p
o1 N1 VT1.e o2 N2 A2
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
porque VT.2s.e o1 N1 A1 , VI.1s.p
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
N1p de N2s e de N3s
o1 N1 , o2 N2 , o3 N3
A1 o1 N1 , A2 o2 N2
tão A1 o1 N1 do2 N2 !
mais A1 que o1 N1 do2 N2
no1 N1 , no2 N2 , em todo o lado
nem o1 N1 nem o2 N2 A2
sem N1s , sem N2s , sem nada
só N1p A1 e N2p A2
e tudo era N1s A1
era uma vez um1 N1s A1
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
naquele1 N1 A1 , o2 N2 VI2.i
cada1 N1s tem o2 seu2 N2 A2
todo1 o1 N1p A1 VI1.p
nenhum1 N1s A1 VI1.p
algum1 N1 A1 VI1.e
VT.inf o1 N1 , VT.inf o2 N2
é preciso VT.inf o1 N1 A1
a VI.inf , a VI.inf
para VT.inf o1 N1 A1
VI.ger , o1 N1 A1 VI1.p
VI.ordem ! o1 N1 A1 VI1.p
N1s . N2s . N3s
meu Deus , como o1 N1 A1 VI1.p !
Deus VI.3s.p no1 N1 A1
e o1 N1 , meu Deus , VI1.p
o1 N1 — A1 — VI1.p
tudo isto : o1 N1 , o2 N2 A2
o1 N1 VI1.p ; o2 N2 VI2.p
( o1 N1 A1 VI1.p )
pouco1 N1p , muito2 N2p
um1 N1s A1 qualquer
o1 N1 que VT.1s.e no2 N2
o1 N1 que nunca VT.2s.e
ainda que o1 N1 A1 VI1.s
VT.1s.i o1 N1 A1 do2 N2
o1 N1 e o2 N2 VI.3p.p
um1 N1 A1 , um2 N2 A2
o1 N1 VI1.i , A1
o1 N1 A1 VT1.p o2 N2 A2
o1 N1 A1 VT1.e o2 N2 do3 N3
o1 N1 do2 N2 VT1.i o3 N3 A3
o1 N1 de N2s VI1.p no3 N3 A3
no1 N1 A1 , o2 N2 do3 N3 VI2.p
sobre o1 N1 A1 , o2 N2 VI2.i
entre o1 N1 e o2 N2 , o3 N3 A3 VI3.p
eu VT.1s.e o1 N1 A1 do2 N2 A2
eu VT.1s.p o1 N1 do2 N2 , o3 N3 A3
tu VT.2s.e o1 N1 A1 no2 N2
VT.1s.i o1 N1 A1 e o2 N2 A2
o1 N1 A1 , o2 N2 A2 , o3 N3
A1 e A1 , o1 N1 VI1.p
o1 N1 , A1 e A1 , VT1.p o2 N2
como o1 N1 A1 que VT1.p o2 N2
quando o1 N1 A1 VI1.p , o2 N2 VT2.p o3 N3
enquanto o1 N1 VT1.p o2 N2 , o3 N3 VI3.p
o1 N1 VT1.e o2 N2 e o3 N3 A3
há N1p A1 no2 N2 do3 N3
havia um1 N1 A1 no2 N2 do3 N3
o1 N1 do2 N2 A2 @ser1.i A1
o1 N1 A1 @estar1.p no2 N2 A2
o1 N1 @ficar1.e A1 no2 N2 A2
um1 N1 A1 VT1.p o2 N2 A2
cada1 N1s VT1.p um2 N2 A2
todo1 o1 N1 do2 N2 VI1.p
nenhum1 N1s A1 VT1.p o2 N2
pelo1 N1 A1 VI.3p.e o2 N2p A2
VI.ger , o1 N1 A1 VT1.p o2 N2
o1 N1 que VT.1s.e no2 N2 A2
o1 N1 A1 que VT.2s.e no2 N2
ainda VT.1s.p o1 N1 A1 do2 N2
já não VT.1s.p o1 N1 do2 N2 A2
nunca VT.1s.e o1 N1 do2 N2
dá-me o1 N1 A1 e o2 N2 do3 N3
deixa o1 N1 VI.inf no2 N2 A2
VT.ordem o1 N1 A1 do2 N2
não VT.naoordem o1 N1 A1 do2 N2
onde VI1.p o1 N1 A1 , VI2.p o2 N2
que N1s tão A1 no2 N2 A2 !
ó N1s A1 do2 N2 , VI.ordem !
nem o1 N1 A1 nem o2 N2 A2
sem N1s , sem N2s A2 , sem o3 N3
o1 N1 e o2 N2 VT.3p.p o3 N3 A3
o1 N1 A1 e o2 N2 A2 VI.3p.i
no1 N1 do2 N2 , o3 N3 A3 VI3.e
depois do1 N1 A1 , o2 N2 VI2.e
antes que o1 N1 A1 VT1.s o2 N2
até que o1 N1 VT1.s o2 N2 A2
desde que o1 N1 A1 VI1.e no2 N2
sempre que o1 N1 VT1.p o2 N2 , eu VI.1s.p
se o1 N1 VT1.p o2 N2 , eu VI.1s.f
talvez o1 N1 A1 VT1.s o2 N2
que o1 N1 VT1.s o2 N2 A2
o1 N1 VI1.c no2 N2 A2
o1 N1 VT1.f o2 N2 do3 N3
um dia o1 N1 A1 VT1.f o2 N2
tu eras o1 N1 A1 e eu o2 N2 A2
eu @ser.1s.i o1 N1 do2 N2 A2
@ter.1s.p um1 N1 A1 no2 N2 do3 N3
@ver.1s.e o1 N1 A1 VI.inf no2 N2
@ver.1s.p N1p A1 no2 N2 A2
@saber.1s.p que o1 N1 A1 VT1.p o2 N2
não @saber.1s.p se o1 N1 VT1.p o2 N2
@deixar.1s.e o1 N1 A1 no2 N2 A2
o1 meu1 N1 A1 VI1.p no2 N2
o1 teu1 N1 A1 VT1.e o2 meu2 N2
este1 N1 A1 VT1.p o2 N2 do3 N3
aquele1 N1 A1 do2 N2 A2
do1 N1 A1 @vir2.p o2 N2 A2
o1 N1 VT1.p o2 N2 como um3 N3 A3
como um1 N1 A1 no2 N2 do3 N3
N1p A1 , N2p A2 , N3s
o1 N1 A1 de N2s A2
o1 N1 A1 , o2 N2 A2 : tudo VI.3s.p
tudo VI.3s.p no1 N1 A1 do2 N2
nada VT.3s.p o1 N1 A1
ninguém VT.3s.e o1 N1 A1 do2 N2
quem VT.3s.p o1 N1 do2 N2 VT.3s.p o3 N3
o1 N1 A1 VI1.i , A1 e A1
VI.ordem , N1s A1 , sobre o2 N2 !
para onde VI1.p o1 N1 A1 do2 N2 ?
o1 N1 A1 VI1.p ; o2 N2 A2 VI2.p
( o1 N1 A1 VT1.p o2 N2 )
o1 N1 — A1 , A1 — VI1.p
VT.inf o1 N1 A1 , VT.inf o2 N2 A2
é preciso VT.inf o1 N1 A1 do2 N2
para VT.inf o1 N1 A1 no2 N2
o1 N1 VT1.p o2 N2 e o3 N3 VI3.p
o1 N1 A1 ainda VT1.p o2 N2
só o1 N1 A1 VT1.p o2 N2
mas o1 N1 A1 não VT1.p o2 N2
e o1 N1 do2 N2 VI1.i no3 N3
já o1 N1 A1 VT1.e o2 N2
hoje o1 N1 A1 VT1.p o2 N2
ontem o1 N1 A1 VI1.e no2 N2
o1 N1 A1 tem o2 seu2 N2
ao1 N1 A1 , o2 N2 VT2.p o3 N3
pelo1 N1 do2 N2 VI.3p.e N3p A3
num1 N1 A1 , um2 N2 VI2.i
o1 A1 N1 do2 N2 VI1.p
no1 A1 N1 , o2 N2 VI2.i
o1 A1 N1 VT1.e o2 N2 A2
ó A1 N1s , VI.ordem !
o1 N1 A1 VT1.p o2 A2 N2
o1 N1 de N2s A2 VI1.p
o1 N1 VT1.i o2 N2 de N3s
eu VT.1s.p o1 N1 de N2s A2
entre N1p e N2p , o3 N3 A3 VI3.p
é o1 N1 A1 que VT1.p o2 N2
foi o1 N1 A1 que VT1.e o2 N2
era o1 N1 do2 N2 que VI1.i
quem VT.3s.e o1 N1 , quem VT.3s.e o2 N2 ?
não há N1s nem N2s no3 N3 A3
o1 N1 VI1.p como VI2.p um2 N2 A2
VT.1s.e o1 N1 e o2 N2 A2
VT.1s.f o1 N1 A1 do2 N2
VT.2s.f o1 N1 A1 no2 N2
@ir.1s.p VT.inf o1 N1 A1
@ir.1s.i VT.inf o1 N1 do2 N2
@poder.1s.p VT.inf o1 N1 A1
@querer.1s.p VT.inf o1 N1 do2 N2
@dizer.3p.p que o1 N1 A1 VI1.e
@dar.1s.p o1 N1 A1 ao2 N2
@dar.2s.e o1 N1 do2 N2 ao3 N3 A3
o1 N1 VI1.i A1 e A1 no2 N2
e o1 N1 A1 , e o2 N2 A2
e VI1.p o1 N1 , e VI2.p o2 N2
VI1.p o1 N1 A1 no2 N2
VI1.i o1 N1 , VI2.i o2 N2
VT1.p o1 N1 o2 N2 A2
o1 N1 VI1.p com o2 N2 A2
com N1p A1 , o2 N2 VI2.i
VT.1s.e o1 N1 com o2 N2 A2
o1 N1 A1 VI1.i com N2p
com o1 meu1 N1 A1 , VI.1s.p
o1 N1 VI1.p em N2p A2
em teu1 N1 A1 , o2 N2 VI2.p
em cada1 N1s há um2 N2 A2
em meu1 N1 A1 VI.3s.p o2 N2s
o1 N1 @ser1.p de N2s
um1 N1 de N2s A2
N1p de N2s , N3p de N4s
o1 N1 , de N2s A2 , VI1.p
longe do1 N1 A1 , o2 N2 VI2.p
perto do1 N1 , VT.1s.p o2 N2
dentro do1 N1 A1 há N2p
além do1 N1 , o2 N2 A2
o1 N1 VI1.p e VI1.p
o1 N1 A1 VI1.i e VI1.i
o1 N1 que VI1.p e o2 N2 que VT2.p o3 N3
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
meu1 N1 A1 , teu2 N2 A2
meu1 N1 VI1.p no2 N2 A2
teu1 N1 A1 @ser1.p o2 N2 do3 N3
N1p A1 VI1.p no2 N2
N1p A1 e N2p A2
o1 N1 @ser1.p A1 e A1
o1 N1 @ser1.i A1 como N2p
o1 N1 @ser1.p A1 , o2 N2 @ser2.p A2
e o1 N1 @ser1.i A1
foi assim que o1 N1 VT1.e o2 N2
e eu , que VT.1s.i o1 N1 , VI.1s.e
também eu VT.1s.e o1 N1 A1
e tu , N1s A1 , VI.2s.p
há N1p que VI1.p
há N1p de N2s que VI1.p no3 N3
e o1 N1 que VT1.p o2 N2
o1 N1 , que VI1.p , VT1.p o2 N2
tudo o que VT.1s.e foi o1 N1s A1
de N1s em N2s , o3 N3 VI3.p
se o1 N1 VI1.p , que VI2.s o2 N2
com N1s e com N2s A2
que o1 N1 VI1.s e que o2 N2 VI2.s
como se fosse um1 N1s A1
como se o1 N1s fosse A1
o1 N1 @ser1.p de N2s e de N3s
nada se VT.3s.p no1 N1 A1
tudo se VT.3s.e no1 N1 do2 N2
o1 N1 que se VT1.p no2 N2
@saber.1s.p que o1 N1 VI1.p e que o2 N2 VI2.p
o1 N1 com que VT.1s.e o2 N2
o1 N1 em que VI.1s.i
não VT.1s.p nem o1 N1 nem o2 N2
e o1 N1 , e o2 N2 , e o3 N3
é de N1s o2 N2 que VT.1s.p
o1 N1 que VT.1s.i era de N2s
foi no1 N1 que VT.1s.e o2 N2 A2
há em cada1 N1s um2 N2 que VI2.p
o1 N1 , o2 N2 e o3 N3 A3 VI.3p.e
e eu , que VI.1s.i , VT.1s.e o1 N1
quem VT.3s.p o1 N1 não VT.3s.p o2 N2
o1 N1 que VT1.p é o2 N2 que VT2.p
"""

}
