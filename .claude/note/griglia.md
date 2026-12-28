# La misura della Home, la Home in modifica, i widget tirati col dito

- La misura della Home (`home/Shape.kt`: colonne da 3 a 6, righe da 4 a 8, posti nel dock da 3 a 6) è un dato della Home,
  `HomeLayout.shape`, salvato con lei: un file che non la dice è la Home di sempre, 4×6 con 4 nel dock. Chi la usa la
  riceve (`CellGrid`, `Grid`, le colonne dell'elenco e della ricerca): non c'è una costante da leggere. Le regole sono
  pure, in `home/`, coi loro test.
  - `HomeLayout.reshaped`: un'altra misura non perde niente. Quello che ci sta resta dov'è; il resto va il più vicino
    possibile nella sua pagina, poi in una pagina sua subito dopo, mai nei buchi delle altre; un widget più largo o più
    alto della griglia diventa largo o alto quanto lei; quello che non ha più posto nel dock va sulla pagina che la Home
    apre. Di ognuno si ricorda dov'era (`was`), e la Home di ogni misura si rifà da lì: la misura di prima ridà la Home di
    prima, qualunque altra ci sia stata in mezzo (`HomeShapeTest` prova tutte le coppie di misure, e catene a caso).
    Quello che una mano ha spostato dopo resta dove la mano l'ha messo, e così ciò che trova il suo posto preso (`sure`).
    Chi esce dal dock ha un id fatto dal suo posto lì e dalla sua app; uno già uscito può avere ormai quell'id per
    un'altra app (una cartella fatta sopra di lui, rimasta poi con quella sola): chi esce accanto ne prende un altro
    (`remade`), perché due riquadri con lo stesso id se ne vanno insieme quando se ne toglie uno.
    Scegliere un'altra pagina per il tasto Home non sposta niente e non fa dimenticare niente: quello che dal dock è già
    uscito resta accanto alla pagina che ce l'ha (`own`), e quando un dock più grande lo ha ripreso torna accanto alla
    stessa la volta dopo (`wasOut`; se era quella che la Home apriva non si scrive niente, e va accanto a quella che la
    Home apre allora). Lì è scritto anche il posto che una misura gli ha dato sulle pagine: chi è uscito dal
    dock e non è più in quel posto lo ha spostato una mano, e resta dov'è. La pagina scelta si ritrova tanti passi dopo la
    sua. Una sola cosa andando e tornando può cambiare: se la pagina che la Home apre l'aveva aggiunta una misura, e l'altra
    non ce l'ha, la Home apre quella prima di lei, e resta su quella.
  - `fitted`, che `readSettings` chiama sempre: una Home scritta fuori dalla sua misura, o con una misura che non si può
    scegliere, ci rientra senza perdere niente. "Tutto in un file" ridà la Home con la sua misura. La 0.3.0 una copia con
    una misura, o un'altra scelta nuova, la rifiuta come fatta da una versione più nuova e non cambia niente: legge
    `settings.json` senza campi che non conosce (`Strict` in `Backup.kt`).
  - Le pagine: `withPage` (una pagina vuota aggiunta a mano resta finché non la si toglie, `kept`), `pageMoved`,
    `withoutPage` (quello che ha va nelle altre, la più vicina prima, ognuno dov'era o lì accanto: in una pagina vuota
    resta tutto com'era; se non c'è posto la pagina resta) con `takers` (dove va, per dirlo prima), `opening` (`first`: la
    pagina che aprono il tasto Home e Indietro). Togliere una pagina vuota non fa dimenticare dov'era ogni cosa nelle
    altre misure: non ha spostato niente.
  - `fit` (`home/Fit.kt`): dove sta tutto su uno schermo, per una misura. Le icone vanno dal 70 al 130% di quello che
    sceglierebbe myGlass, uguali nelle pagine e nel dock, e non si toccano né coprono un nome (`FitTest`): in un dock con
    più posti che colonne i posti sono più stretti, e il dock si alza per le icone grandi e per i nomi. Fin dove la
    grandezza scelta le fa crescere lo dice `largest`; oltre, il dock si alza ancora e toglie altezza alle righe, e in
    certe misure le icone tornano più piccole. Per questo il cursore di «Griglia della Home» finisce lì (con sei posti nel dock
    sotto quattro colonne, prima del 100%), e sotto c'è scritto perché; e la Home, come il suo disegno in piccolo, usa la più
    piccola tra quella e la grandezza salvata, che resta quella scelta e torna con una griglia che la lascia fare.
  - I nomi sotto le icone hanno tre grandezze (`Lettering`), e seguono le lettere del telefono fino a 1,3 volte (`nameScale` in
    `home/Fit.kt`, con test): più grandi, in una cella ce ne stanno quattro o cinque, e i nomi sono quasi tutti tagliati. Tutto
    il resto va fino in fondo, al 200%. Quanto è grande un nome lo dice un punto solo, `nameLetters` in `apps/AppIcon.kt`, a chi
    lo scrive (`Named`: la Home, l'elenco delle app, "Regola") e a chi gli lascia il posto (la Home, il suo disegno, «Griglia
    della Home»).
    L'alone che ha attorno lo dice `Theme.halo`, in dp, e così quello del titolo sopra le app trovate: nero al 55%, di 2,7 dp,
    attorno a lettere chiare; bianco al 30%, di 1,5, attorno a lettere scure, che con quello delle altre avrebbero una nebbia.
    Ma all'80%, e altrettanto stretto, dove sulla parte più scura della foto (`Backdrop.lights`) le lettere scure da sole non si
    leggono, come sopra un bosco (`lightAround` in `glass/Cover.kt`, pura, con test): uno solo per tutta la Home, deciso con il
    tema e il suo sfondo, e mai sullo sfondo com'è disegnato.
  - Si sceglie in Aspetto, gruppo «Griglia della Home» (`ui/GridCard.kt`; «Griglia», lì sopra, è un disegno dell'elenco
    delle app), e da "Modifica Home" col tasto accanto ad "Aspetto", che
    apre "Pagine e griglia" (`ui/PagesCard.kt`: le pagine tutte insieme, piccole; una si sposta tenendola premuta, o coi
    tasti sotto, dove c'è anche quello che ne aggiunge una). È una pagina in cui si sceglie, e sta sul piano come le altre.
    Una frase lì non lascia una parola sola sull'ultima riga (`Told`).
    La riga delle pagine arriva ai bordi dello schermo, e una pagina è larga quanto serve perché quella dopo l'ultima intera
    spunti tagliata (`ThemeRow`, come le schede dei temi); tiene in vista la pagina scelta, intera (`pageInSight` in
    `ui/PagesRow.kt`, pura, con test). La Home in piccolo è `HomeSketch` (`home/HomeSketch.kt`): un disegno in un `Canvas`
    con una densità sua, in cui un dp è un dp della Home; lo sfondo letto piccolo una volta, i vetri del tema, le icone già
    pronte, e i widget come stanno sulla Home, con la lastra o senza (`HomeState.stands`), disegnati dallo stesso codice
    (`drawWidget`); di quelli delle altre app solo quanto posto prendono. Non è una seconda Home composta. La grandezza delle
    icone segue il dito solo nel disegno: la Home la riceve quando si alza.
    La pagina disegnata è quella che era davanti, e la Home ci resta anche se un'altra misura, o un altro ordine delle
    pagine, l'ha portata più in là (`Front.turn`, `HomeState.turn`).
  - Lasciato sopra il dock, un riquadro prende il posto più vicino tra quelli che il dock ha con lui dentro (`place` in
    `home/Landing.kt`): le icone di un dock non pieno stanno larghe, e non dove si contano i posti. Presa dal dock,
    un'icona resta sotto il dito: in mano ha la cella di una pagina, messa attorno al disegno che aveva lì (`lifted`).
  - Il blocco (`Settings.locked`): `Hands.lift` non prende in mano niente, un tocco lungo sullo sfondo non apre la
    modifica, e il menu di un riquadro (`TileMenu`) resta senza le voci che cambierebbero la Home; l'ultima riga dice
    cosa fa, "Sblocca la Home", ed è così che si capisce perché le altre non ci sono. Le azioni di un'app in quel menu
    ci sono ancora, e un tocco le avvia; tenute e mosse non vanno in mano (`Hands.action`): lasciate sulla Home
    sposterebbero quello che hanno sotto, o ne farebbero una cartella. Il blocco ferma le dita, non i sì: quello che si
    aggiunge chiedendolo va nel primo posto libero e non sposta niente, e si aggiunge anche a una Home bloccata
    ("Aggiungi alla Home" dall'elenco delle app e, per TalkBack, da un'azione; "Aggiungi" nel pannello di quello che
    chiede un'app, `PinActivity`).
  - Dove sta il menu di un riquadro (`home/Beside.kt`, pura, con test in ogni misura della Home): 12 dp (`SEEN_APART`, lì
    anche lui) da quello che se ne vede sopra la lastra, uguali sopra e sotto, per un'icona e per un widget (il
    direttore artistico, 27 dicembre 2026: prima erano 4 sopra e da 18 a 36 sotto). Di un'icona o di una cartella è la copia
    sollevata, grande quanto diventa (`Motion.HELD`), e non il nome, che sta sotto la lastra; di un widget la sua lastra o il suo
    posto. `beside` ne mette 6 (`MENU_APART`) da quello che riceve, e gli altri 6 sono già lì (`near` in `MenuCard`): `BesideTest`
    gli dà le stesse cose. Le icone della riga dopo le copre da prima che comincino, 10 dp prima al più vicino, e non ne resta
    fuori una striscia. Di quello che sta sulle
    pagine non passa sopra il dock: se sotto non ci sta si apre sopra l'icona. Solo uno troppo lungo per tutti e due i lati ci
    passa, perché l'altra scelta è coprire quello che si tiene. Uno che finirebbe a filo del dock, o che lo toccherebbe di 1 dp al
    più, finisce 4 dp prima (`DOCK_APART`), più vicino a quello di cui è: due vetri attaccati, con un filo di luce solo,
    sembravano un pannello unico. Così il menu di una cartella grande. Il lato si decide una volta: il menu aspetta, al più 200 ms
    (`ASKED`), che Android dica quante azioni ha l'app, o quando quelle arrivano salterebbe dall'altra parte. È largo quanto le
    colonne intere che bastano per 232 dp (`MENU_WIDE`) alla grandezza dei caratteri, quelle con l'icona più al centro
    (`Columns.span`; in una cartella aperta sono le sue), e i suoi fianchi stanno su quelli di quello di cui è (`Columns.sides`,
    pura, con test in ogni misura, nel dock, in una cartella aperta, a 320 dp, coi caratteri al 200%, da destra a sinistra e
    di lato): la lastra copre quello che c'è accanto, e due bordi che si mancano di pochi dp si vedevano più delle colonne
    (7 dp sotto un widget, 13 sopra un'icona). Sopra un'icona sta al centro della copia, e dove uscirebbe dai 18 dp di margine
    (`PAGE_SIDE`) parte dal bordo della copia, ristretto al margine ma largo almeno quanto le sue parole; se nemmeno così,
    più stretto attorno al suo mezzo. Sotto un widget o una cartella grande (`Around.paned`) prende i fianchi della lastra,
    se è larga almeno quanto le sue parole; se no parte dal suo bordo più vicino al bordo dello schermo, e da una lastra in
    mezzo allo schermo (mezza colonna al più) sta al centro. Dove non c'è niente di questo restano le colonne, e così il menu
    di niente, quello di una Home bloccata tenuta dove non c'è niente: è di un punto senza larghezza, e preso per un'icona
    partirebbe dal dito, e vicino a un bordo uscirebbe dal margine (`BesideTest`). Un fianco a
    24 dp o meno (`LITTLE`) da quello di ciò di cui è ci va sopra: di pochi dp non si manca mai, e per questo il menu di una
    lastra più stretta delle sue parole di 24 dp al più è largo quanto lei (le righe del menu vanno a capo, due al più).
    Così il menu di un'icona non è mai più largo di prima, e quello di un widget largo è largo quanto lui.
    Tra le azioni dell'app e le voci di myGlass c'è un filo. Una domanda sopra la Home è sempre `Ask` (`ui/Ask.kt`: il titolo, una
    frase, il no e il sì), come quella prima di togliere una cartella (`LeavingFolder`): sta al centro, larga 320 dp al più, e
    dove i due tasti non stanno affiancati, coi caratteri grandi, li ha uno sotto l'altro, il sì sopra e il no sotto, a 10 dp,
    larghi tutti e due quanto la colonna: ognuno largo quanto la sua parola faceva un moncone accanto al bordo dell'altro
    (`answersWide` e `answersAt`, pure, con test: quanto sarebbero larghi da soli si chiede prima di misurarli, una volta; TalkBack
    li dice nell'ordine in cui si vedono). Affiancati restano a destra. Un tocco fuori e Indietro sono un no.
    Dove quello che dice non ci sta scorre, e i tasti restano sotto, interi: in una colonna gli ultimi prendono solo l'altezza che
    avanza, e al 200% non ne restava.
  - Dietro un menu la Home va sotto una lastra (`Frost` in `home/TileMenu.kt`): lo sfondo come lo vede il vetro, sfocato (la
    copia piccola, `Backdrop.soft`, col suo shader `softShader`, che per i vetri è già sulla scheda grafica), il velo della
    Home se ne ha uno, e sopra quello che scurisce: del 20%, e del 34% dove la Home è già scura, anche sotto un tema chiaro, o
    sopra una foto scura non si vedrebbe. Sono rettangoli, che sbiadiscono mentre si disegnano (`shade`, `ModulateAlpha`):
    niente immagine sua e niente sfocatura mentre si disegna, e col menu aperto la scheda grafica ha quello che ha senza
    (`memory-menu`). Senza un widget è un rettangolo solo, sopra tutto lo schermo: anche sopra il dock, il campo dell'elenco e
    una cartella aperta. Il menu di quello che la ricerca trova e non è un'app (un contatto, un file, un'app da scaricare:
    `search/Pages.kt`) non ha copia: la lastra ha un buco grande quanto la sua riga, accesa com'era sotto il dito, con gli
    angoli tondi della riga (`holeCorners` con l'arco di un cerchio, `MenuCard` con `round`). Comincia dove comincia la riga, e
    non è più largo di lei.
  - Quello di cui è il menu sta sopra la lastra (`Lifted`): una sua copia, fatta dalla stessa composable com'è lì (un'app o
    una cartella con le sue icone piccole, sul vetro che ha o piatta come nel dock e in una cartella aperta), senza nome e
    senza niente per chi si fa leggere lo schermo; quello sotto, che un dito può tenere ancora, resta com'è. Cresce da quanto
    era sotto il dito (`Motion.ICON_GIVES`; da 1 con TalkBack, che non tiene niente) a quanto è grande quello che si porta
    (`Motion.HELD`), con `Bounce`, e ha in più l'ombra di chi è sollevato: la stessa immagine della sua ombra di icona
    (`Shade`), 1,25 volte più grande, 6 dp più in basso, al 35%. Di un'app che l'elenco ha portato a metà sotto il suo campo
    (`Menu.field`), o che esce dal pannello di una cartella, la copia è intera, e se ne va sbiadendo col menu. Un tocco fuori
    o Indietro la riportano alla sua grandezza con `Settle`, mentre lastra e menu sbiadiscono con `Leave`, e solo allora il
    menu è chiuso; una riga lo chiude subito, per quello che fa, e un'azione portata via con le dita toglie menu, lastra e
    copia nello stesso fotogramma. Quanto c'è di ognuno lo dice `Growth` (in `home/HomeState.kt`, con test), letto solo dove
    si disegna; la scelta della cartella viene al posto del menu e li trova dove erano (`Growth.after`). Un'app dello spazio
    privato tenuta sul suo vetro, in fondo all'elenco, ha la copia piatta e senza distintivo, com'è lì: il vetro dice già di
    chi è, e lo dice lui al menu (`bare` di `Hands.ask` e di `Menu`; non il campo, che dà anche la A–Z). Nella A–Z e trovata
    dalla ricerca ha il distintivo, come lì. Così un'app tenuta sul vetro
    di una raccolta (`Menu.glass`), in ogni tema, anche con le icone di vetro: la copia sale dal posto e dalla misura vera
    della sua icona, anche dove l'elenco la taglia (`Hands.ask` con `picture`). In una raccolta aperta è come in una
    cartella aperta (`Origin.In`, e la raccolta dice a `Hands.opened` dov'è): il menu sta sulle colonne del pannello, e la
    copia è piatta e tagliata dove finiscono le app in vista, col pallino grande che ha lì (`DotPlace.Home`).
  - Di un widget, che è vivo e non si disegna due volte, non c'è copia: la lastra ha un buco grande quanto il suo posto,
    quattro rettangoli attorno, mai una forma sola grande quanto lo schermo con dentro un buco, di cui la scheda grafica
    farebbe prima un'immagine. Nel buco la stessa lastra sta sotto le pagine (`UnderMenu`): resta acceso quello che il widget
    mostra, di myGlass o di un'altra app, e non un rettangolo attorno, che sembrava una lastra che non ha. È lo stesso widget
    e non un secondo disegnato sopra: un minuto che passa col menu aperto si vede una volta sola. Uno senza niente dietro ha lì
    anche il suo filo, nell'inchiostro dei nomi delle app, al 45% (`ASKED_OF`), su una foto chiara come su una scura: senza,
    sopra la foto scura dell'utente non si vedeva dove finiva, e il menu sembrava a 59 dp da lui. Tutto dentro il buco
    (`drawTileEdge`): a cavallo del suo bordo metà finiva sotto la lastra, ma non nelle curve, dove sembrava più grosso.
    Di uno che ha un vetro la lastra copre anche gli angoli del buco fuori dalla curva del vetro (`holeCorners` in
    `home/Beside.kt`, pura, con test): lì, nel quadrato del buco, si vedeva l'ombra del vetro.
  - Un widget di myGlass può essere largo e alto quanto una pagina della Home, e un file di widget può dire fino a quella
    della griglia più grande (`WIDEST`, `TALLEST` in `widget/WidgetSpec.kt`): l'editor riceve la misura (`page`) per
    disegnarlo com'è lì.
- La Home mentre si modifica è la Home com'è, con sopra il meno che serve per cambiarla. Lì tutto trema, e un vetro che si
  muove si ridisegna a ogni fotogramma: niente di quello che ha ogni riquadro è di vetro (`edit-panes`, vedi Preview).
  - Il tasto che toglie un riquadro (`home/Minus.kt`, con test) è un disco piatto di 22 dp nel colore delle pagine del tema,
    sull'angolo di quello che toglie: di un'icona è l'angolo del disegno, non della cella. Il centro sta 4 dp dentro il bordo
    che si vede, la curva dell'icona o della lastra, e lì non copre niente. Un widget senza niente dietro (`Tile.nude`, la
    stessa regola del filo) un bordo non ce l'ha, e la sua prima lettera comincia a 8,8 dp dall'angolo del riquadro: il centro
    va proprio su quell'angolo, 4 dp fuori dalla cella, e alla «L» di Oggi lascia 2,1 dp (dentro di 4 ne copriva 3,5; il
    direttore artistico, 28 dicembre 2026). A chi non vede dice cosa toglie («Togli Calendario»).
  - Il disco non riceve tocchi. Un dito che resta fermo è per lui da 24 dp dal suo centro, qualunque cosa ci sia lì: un altro
    riquadro, lo sfondo, il dock, il pannello di una cartella. Tranne dove è più vicino un punto o un arco della cornice, o
    il centro di un riquadro. Lo dice un posto solo, `SizeFrame.meant`, a cui chi legge un tocco chiede prima di farne altro
    (`TileTouch.press`, `Hands.press`). Un dito che si muove porta via il riquadro anche se è partito da lì: in 6×8 i tasti
    stanno a 62 dp l'uno dall'altro, e se quei 24 dp fossero del tasto un'icona non si prenderebbe quasi più.
  - Mentre una cornice è aperta nessun riquadro ha il tasto: i suoi punti cadevano sul disco del vicino (a 0,8 dp in
    `resize-left-frame`, e col disco sull'angolo il punto ci entrava di 4,8). Se ne va mentre la cornice arriva e torna mentre
    se ne va, nello stesso tempo (`SizeFrame.buttons`, letto solo dove si disegna; da un widget all'altro non torna), e
    intanto TalkBack non lo trova: se la cornice c'è lo chiede il tasto (`hidden`), e come sta un widget lo chiede chi lo
    piazza, così una cornice che arriva non rifà ogni riquadro (`resize-moves`: i riquadri rifatti restano quelli di prima).
    Un tocco dove era fa andare via la cornice e basta, come ogni tocco fuori.
  - Due tocchi di seguito sullo stesso tasto tolgono una cosa sola: nel dock e in una cartella aperta quella dopo arriva subito
    sotto il dito, e il secondo tocco, se scende lì entro 300 ms da quando il primo l'ha tolta, non fa niente
    (`SizeFrame.press`).
  - Un widget senza niente dietro, di myGlass o di un'altra app, ha un filo che dice quanto è grande (`thread` in
    `home/SizeFrame.kt`): 1 dp, il colore dei nomi delle app al 22%, la curva dei riquadri. Non quello dentro la cornice, che
    ha il suo. Chi ha una lastra non ne ha bisogno.
  - L'arco che dice che la misura di un widget si cambia (`Arc`, lì) ha i due colori del disco: il tratto in quello delle
    scritte della Home, il bordo in quello delle pagine, anche dove una foto l'ha girata. L'accento pieno è di quello che si
    è scelto, cioè della cornice, e di «Fine»: accanto alla Batteria un arco blu sembrava un altro pezzo del suo anello. È di
    4 dp dove le scritte sono chiare, e di 3 all'85% dove sono scure: lì, spesso com'era e quasi nero, era la cosa più pesante
    della Home. Quello che prende un dito è lo stesso.
  - La barra (`EditBar` in `home/HomeScreen.kt`) è un vetro solo, con «Widget», Aspetto, «Pagine e griglia» e «Annulla», e
    accanto «Fine», pieno d'accento. Gli ultimi tre sono solo un segno, col nome per chi non vede: con le scritte non ci
    stavano. «Widget» è scritto finché ci sta con «Fine» intero, se no anche lui è solo il segno (`pillWide` misura le parole:
    mai un pezzo con tre puntini): scritto su uno schermo di 411 dp (a conti fatti fino ai caratteri al 130%, in inglese al
    115%), solo un segno su uno di 360 e coi caratteri al 200%: foto `edit-seen-*` della release, e `edit-large.png` del debug,
    con uno schermo di 320. Le due parole prendono per prime il posto che vogliono, e i segni si dividono quello che resta
    (`weight` in `BarSign`): coi conti in dp a una parola mancavano due punti, e bastano a farne «Fi…». Sta dov'era «Cerca»,
    che è un po' più bassa, e comincia 2 dp prima (`barTop` in `home/Fit.kt`): 8 dp sopra il dock e 1 sotto il punto più basso di
    una cornice (`SizeFrameTest`).
  - «Annulla» rimette la Home com'era prima dell'ultima cosa fatta da una mano, e toccato di nuovo com'era prima di quella
    ancora (`home/Undo.kt`, pura, con test di mosse a caso, e nel mezzo altri che la cambiano e il processo che finisce). Un
    passo è la Home di prima, tutta, e non la mossa al contrario. Chi la cambia con una mano passa da un punto solo
    (`MyGlass.byHand`, in `home/Hands.kt`): in modifica è un passo, fuori no; una mossa che scrive due volte, come la
    cartella che nasce e poi riceve la sua parola, è un passo solo (`amend`). È un passo anche un widget di myGlass messo dalla
    pagina Widget, o salvato dall'editor, mentre la Home si modifica. Sono al più venti, solo in memoria, di tutto il
    processo e non di una `MainActivity`. Durano quanto la modifica, anche se intanto lo schermo si spegne o davanti c'è un'altra
    app: la Home al ritorno si sta ancora modificando, e un sito tolto per sbaglio un momento prima sarebbe perso per sempre. E se
    ne vanno quando a cambiarla è altro (un'app che se ne va, quello che un'app chiede di aggiungere, il widget di un'altra app,
    una copia, le pagine, un'altra griglia): nessuno lo deve dire, perché i passi sanno com'era la Home dopo l'ultima mano
    (`Steps.after`), e se quella che c'è è un'altra non valgono più. Il segno c'è sempre, spento finché non c'è niente da
    disfare, o gli altri si sposterebbero sotto un dito. La Home va alla pagina della cosa che torna, o da cui una se ne va
    (`Undone.page`).
    Due tocchi in fretta disfano una cosa sola: chi tocca due volte quella voleva, e l'altra nessuno la potrebbe rifare. Il
    secondo non fa niente se scende entro 300 ms da quando il primo ha disfatto (`TWICE`). Quello che torna si salva subito, e
    non dopo il quarto di secondo di sempre: finché non è scritto, una myGlass chiusa a forza riparte da un file che non lo ha, e
    allora il widget e la scorciatoia sono persi.
  - Quello che un passo tiene resta di myGlass anche per Android: l'id del widget di un'altra app, e una scorciatoia, che da
    qui nessuno potrebbe rifare. Chi ne parla con Android (`Guests`, `Pins`) guarda la Home e i passi insieme (`Undo.seen`), e
    li lascia andare quando i passi se ne vanno. La riga di una scorciatoia tolta e non ancora lasciata dice `taken`, in
    `pins.json`: se myGlass finisce lì, all'avvio dopo se ne va, o resterebbe «risparmiata» per sempre.
  - Quello che si toglie si dice a chi non vede: "Tolto: nome" (`Taken` in `home/HomeScreen.kt`). Così quello che si disfa,
    "Modifica annullata" e, al tocco dopo, "Annullata un’altra modifica": un lettore di schermo ridice solo parole diverse da
    quelle che c'erano.
- La misura di un widget, di myGlass o di un'altra app, si cambia trascinandolo, mai coi numeri: con la Home in modifica
  dall'arco che ha in un angolo, o dai punti della cornice, che arriva con un tocco sul widget o con "Ridimensiona" nel suo
  menu. L'editor non la cambia: un widget nuovo è di due celle per due finché un dito non lo tira, e uno che c'è si apre
  grande com'è sulla Home (`toEdit`) e salvandolo resta così, coi vicini fermi (`replace`), anche se il suo file dice
  un'altra misura: succede a chi lo ha messo in una griglia più stretta di lui. Una cartella no: ha le sue due misure, dal
  menu.
  - Le regole sono pure, con test, in `home/Stretch.kt`: da dove si prende (`grips`: un lato che non può andare da nessuna
    parte non ha il punto; `arc`: l'arco è in basso a destra o, dove quell'angolo non può andare da nessuna parte, in un
    altro che può), le misure che può avere (`Sizes`: uno di myGlass da una cella a tutta la pagina, uno di
    un'altra app quelle che dichiara, `Wants`, dove una misura più piccola di 0 vuol dire fino a una cella: chi non ne dice
    una ha già, da Android, quella con cui il widget nasce), fin dove arriva il lato preso (`Stretch`). Quello che si vede mentre il
    dito trascina (`HomeState.trial`) è la Home che si avrà lasciando lì, calcolata sempre da quella di quando è sceso e
    mai da quella provata prima: se torna indietro ogni cosa è dov'era. Si salva una volta, quando il dito si alza; un
    tocco che Android si riprende, Indietro e il tasto Home non lasciano niente.
  - Quello che c'è intorno fa posto come quando si posa un riquadro, ma nella stessa pagina (`HomeLayout.stretched`): se uno
    solo non ci troverebbe più posto, il lato si ferma prima. In un'altra griglia, e tornando a quella di prima, il widget
    ha la misura che gli ha dato la mano, e chi gli ha fatto posto resta dove è andato. Spesso ci resta anche quello che
    aveva spostato la griglia e nessuna mano: vedi i difetti noti.
  - `home/SizeFrame.kt` è la cornice: un nodo solo, sopra le pagine e sopra i tasti di una Home in modifica, che
    cominciano 4 dp sotto l'ultima riga. Il dito lo legge il riquadro più esterno della Home (`gripGestures`), che c'è
    sempre: widget e vicini vanno e vengono. Può prendere un lato ogni dito che scende, anche con un altro già appoggiato;
    da lì nessun dito è per quello che c'è sotto finché non si è alzato l'ultimo, o la pagina salterebbe.
  - Il widget va col dito insieme alla sua cornice, punto per punto: ha le celle che avrebbe lasciando lì, e da quelle è
    piazzato e teso fin dove sono i suoi lati (`Glide`, `stretch`), letti solo dove si piazza e si disegna. La Home si
    ricompone una volta quando il widget prende altre celle, e i vicini ci vanno con una molla. Si tende la lastra e non lo
    spazio che ha attorno: il suo bordo resta 4 dp dentro il filo. Con lei si tende quello che il widget mostra, di mezza
    cella al più. Se la cornice se ne va a metà strada il widget va avanti da solo, da dove lo si vedeva.
  - Il filo è 4 dp fuori dalla lastra (`APART`), uguale per ogni widget: uno senza niente dietro comincia proprio sul suo bordo,
    e a 2 dp il punto di sinistra stava a 3 dp dalla prima cifra dell'orologio grande. A 5, coi punti più grandi, quello in basso
    copriva il tasto che toglie il riquadro sotto. Col suo bordo un punto è largo 12 dp, e a 4 non copre il vicino
    (`SizeFrameTest`), e non esce dallo schermo; il tasto del vicino, con la cornice, non c'è (`MinusTest`). Un arco è a 2
    (`ARC_APART`).
  - Un punto e un arco si prendono da 24 dp dal loro centro. Sotto l'ultima riga, dove ci sono i tasti, solo da 14 (`NEAR`):
    il punto in basso è lì a 7 dp da loro, e un dito che mira a lui scende tante volte sotto il centro quante sopra. Un
    arco lascia al widget il dito che è più vicino al centro di un riquadro: in una griglia fitta uno di una cella si
    prende per spostarlo.
  - I punti sono nell'accento del tema e hanno attorno un bordo del colore su cui in quel tema si legge (`sheet`), non
    di quello che c'è lì sulla Home, anche se è girata (`Theme.own`): i due sono lontani tra loro, e così uno dei due si vede
    su qualunque foto. Un punto blu con un bordo scuro su una foto scura si perde. Il filo della cornice non ha bordo: su una
    foto dove l'accento è sotto 3 a 1 ha il colore dei nomi delle app, all'85% (`accentLines` in `glass/Cover.kt`, pura, con
    test). Lo si decide quando la cornice arriva, da quanto è chiara tutta la foto, perché sia lo stesso attorno a ogni widget;
    uno solo ne ha un altro se lì sotto quello si perderebbe (meno di 2 a 1). Sullo sfondo suo un tema ci tiene l'accento.
  - L'arco è lungo quanto la curva del suo angolo, e mai meno di 22 dp: con "Angoli" quasi a zero va avanti sui due lati
    (`arcAt`).
  - Un widget di un'altra app sa la sua misura (`OPTION_APPWIDGET_SIZES`) quando il dito si alza, o quando si ferma per un
    terzo di secondo: mai a ogni cella che passa.
  - Vicino a un lato dello schermo un dito che va verso il centro è "Indietro": i punti e gli archi che sono lì chiedono
    quel tocco per sé, finché ci sono (`FrameEdges`). Android ne lascia a un'app 200 dp per lato, contati dal basso: prima
    i punti della cornice, poi gli archi (`atEdges`).
  - Per chi non trascina il widget ha quattro azioni, "Più largo", "Più stretto", "Più alto", "Più basso", solo quelle
    possibili (`nudged`); la misura che ha la dice appena la cornice c'è, e dopo ogni cambio (`says`). Con una tastiera le
    stesse le fanno le frecce, quando la cornice c'è: prende lei i tasti (`FrameOn`, `focusTarget` e non `focusable`, che
    per TalkBack sarebbe un riquadro vuoto grande quanto lo schermo). In una Home bloccata queste azioni non ci sono, né
    quella che toglie il widget di un'altra app (`unlocked`).
- La Home va da sinistra a destra anche con una lingua che si legge da destra (`HomeScreen`): il dito, la griglia e le
  cartelle contano da sinistra. L'elenco delle app e le pagine vanno come il telefono, e così dentro il suo riquadro il
  widget di un'altra app (`GuestBox`).
