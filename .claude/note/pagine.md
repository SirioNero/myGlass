# Aspetto e le altre pagine: il piano, i gruppi, i segni

- La riga dei temi in Aspetto (`ui/ThemeRow.kt`, pura, con test): le schede sono larghe quanto serve perché quella
  dopo l'ultima intera spunti tagliata dal bordo dello schermo (tre intere da 355 a 494 dp), e la riga si apre sulla
  scheda del tema in uso. Esce dal margine della pagina, che è scritto anche lì (`PageSide`, da `pageSide` di
  `ui/Page.kt`).
- Le pagine (Aspetto, Ricerca, Misure, Licenze, Widget, Pagine e griglia) non hanno vetri: stanno su un piano, un colore
  del tema al 92% (`GlassLook.PLANE`) sopra lo sfondo sfocato. È il colore del vetro, o quasi nero o bianco se su quello le
  scritte del tema non si leggono (`GlassTheme.sheet`: un tema importato scuro che non dice il suo `tint` ha il vetro
  bianco); un tema può dirne un altro per il piano (`plane`, `GlassTheme.page`). Lo dicono i temi scuri di serie, tranne
  Ambra che è già nera: il loro vetro deve staccarsi da una Home quasi nera, e grande quanto lo schermo era un grigio
  slavato. Quello che galleggia per poco (menu, domande, cartella aperta, campo e risultati della ricerca, la scheda di
  "Regola", il pannello di un'app che chiede) ha un colore a metà tra il piano e il vetro (`readable`, `GlassTheme.floating`):
  lo stesso dove i due sono uno, cioè in ogni tema chiaro, in Ambra e dove la Home ha un velo. Il piano lo disegna chi ospita la
  pagina (`Plane` in `ui/Plane.kt`: in `Root` e in `SearchPages`) e non la pagina, che arrivando scivola: il piano si
  dissolve soltanto, e tra due pagine resta fermo. Un punto solo dice se le pagine hanno il piano, `PageGround`: lo seguono
  il fondo, i gruppi, i margini (`pageSide`: 24 dp, e tutto comincia e finisce su una linea sola, anche la X), il colore
  dei titoli (`Theme.on`) e le barre di Android (`Planes`: sopra un piano, chiare o scure lo dice il suo colore e non lo
  sfondo).
  - L'editor di un widget è metà e metà (`widget/Editor.kt`). Sopra c'è la Home: il suo sfondo nitido, il widget com'è lì, i
    tasti in una capsula di vetro e «Salva». Sotto c'è il banco (`Bench`), un piano pieno: niente di nitido deve passare
    dietro quello che si sceglie. Vetri ce ne sono due, il widget e la capsula. La barra di Android in basso segue il banco
    (`Planes.low`). La cornice della parte scelta è quella di un widget sulla Home, lo stesso filo e lo stesso punto
    (`FRAME_LINE` e `drawDot` in `home/SizeFrame.kt`), 4 dp più fuori della parte per non toccarne le lettere, e la presa è sul
    punto. Il filo è nell'accento o, dove su quello che ha dietro si perde, nel colore dei nomi all'85% (`lineOver`): su una
    lastra del widget, che appena la si vuole di un colore è d'accento anche lei, conta la lastra (`lineOn` in `glass/Cover.kt`).
  - Nella pagina Widget l'unico vetro è quello dei widget (`widget/Gallery.kt`): ognuno è com'è sulla Home in quel punto dello
    schermo, sul suo vetro se lì ne ha bisogno, senza ombra (`lifted`: su un piano niente galleggia), se no nudo in una
    `Window` grande quanto lui. Lo si chiede una volta
    (`standIn` in `home/Stands.kt`), per dove sta all'apertura o, se è più in basso, per il fondo dello schermo, dove
    comparirà. Mentre si scorre non cambia, e quel pezzo di sfondo va con lui (`from` di `Window`): se no passerebbe nudo
    sopra colori su cui non si legge. Quello che è scritto nell'accento lo è solo se lo è sulla Home (`Standing.accented`): da
    solo, dove sta sulla pagina, il giorno di «Oggi» si leggerebbe nell'accento anche sotto una Home dove è bianco.
  - Cosa c'è sotto quello che si disegna ha tre stati (`Under`, in `LocalUnder`, `ui/Kit.kt`): lo sfondo, un piano, un
    vetro. Un tasto quieto è di vetro solo sullo sfondo. Lo dicono `Page` e `Card`; un vetro fatto con `.glass()` che
    ha dentro un tasto dice «sotto c'è un vetro» (`LocalUnder provides Under.Glass`), e `Field` ha `onGlass`, che dice
    chi lo chiama. Quello che si sceglie in un `Field` ha il colore del suo cursore, l'accento del tema: le maniglie piene, e
    sotto le lettere al 40% (`TextSelectionColors`): la ricerca riaperta ha tutte le sue parole scelte (`ricerca.md`).
    Le parole di un `Field` su una riga, più lunghe di lui, vanno tanto in là che il cursore si vede sempre, come nel campo di
    Compose; ma le sposta `OneLine`, che sa quanto ne resta nascosto: al capo dove continuano sfumano (`WordsLine`, con
    `FieldWordsTest`), quattro volte quanto ne è nascosto e al più tre quarti di una lettera, mai sopra il cursore: al 200% la
    sfumatura è intera, 21 dp, appena ne sono nascosti poco più di 5. Tagliata lì, al 200% la prima lettera era mezza: «ıccendi luce
    veranda»; e con una sfumatura lunga quanto il nascosto, 6 dp, quel pezzo di «a» si leggeva ancora, solo più chiaro, e la «p» di
    «spegni» senza l'asta sembrava una «ɔ». Al campo di Compose si dà tutto il posto che le parole vogliono, e lui non le sposta:
    col dito non si trascinano più di lato; il cursore portato a un capo si porta dietro le parole, come prima.
    Quello che è nascosto `OneLine` lo taglia anche dove le impagina (`clipToBounds`), non solo dove le disegna: il campo di Compose
    porta un tocco nella parte delle sue parole che si vede, e tagliate solo nel disegno per lui si vedevano tutte. Un tocco sulla
    lente, o prima delle parole, metteva il cursore su una lettera nascosta, e a ogni tocco le parole saltavano avanti di quanto il
    dito era lontano dal loro inizio (`web-lens`).
    Le foto al 200%, prima e dopo, sono quelle di `web-seen` e `web-seen-more` (`prove-controlli.md`).
  - Nella pagina "Ricerca" «Tieni la ricerca» e «Ultime ricerche» sono un `Block`, le `Chips` coi tempi, sotto una riga di
    `Small` nel grigio del testo; «Rimuovi tutte» delle ultime, come nel loro menu, quando ce n'è qualcuna, è un `Chip` sotto
    quella riga, non accanto: i tempi sono già una riga piena. «Dimentica» resta solo delle "Più usate"; per TalkBack ognuno dice
    di quale blocco è («Rimuovi tutte le ultime ricerche», «Dimentica le più usate»).
  - Le `Chips` vanno a capo a righe pari (`EvenRows` in `ui/Even.kt`, con `EvenRowsTest`): quante righe servirebbero andando a capo
    dove finisce la riga, r, e su quelle al più ⌈n/r⌉ per riga, o uno in più finché bastano r; con quel tanto la riga più vuota ne ha
    più che può, e le prime sono le più piene: sette di cui tre stanno su una riga vanno 3 + 2 + 2, non 3 + 3 + 1. Così «1 ora» al
    200% non resta sola, né un servizio di myCar sotto tre, né «Anno» sotto le altre misure dell'editor. Lo stesso `EvenRows` mette
    i servizi della scheda «Ho trovato myCar», centrati.
  - Le frecce che aprono o portano altrove (`FoldArrow`, quella di `WayLine`, quella di «Mostra altri N» in `PastRows.kt`) sono
    `WordGlyph`: crescono con le lettere, come un segno accanto a parole (`besideWords`).
  - Un gruppo di una pagina è un `Block`: su un piano il titolo (`GroupTitle`, un'intestazione per TalkBack) e lo
    spazio, sullo sfondo la `Card` di sempre. Sopra un titolo ci sono 32 dp; 16 sopra quello del primo gruppo di una
    sezione (`opens`), o il titolo della sezione starebbe a metà tra quello che lo precede e quello che annuncia. Le
    righe di una lista sola stanno in `Rows`, con un `Hairline` tra due: lì si toccano, e ognuna tiene 8 dp sopra e
    sotto quello che dice. Quello che una riga dice sotto il titolo va a capo a righe pari (`Detail` in `ui/Kit.kt`,
    `LineBreak.Heading`, come `Told` della griglia): andando a capo dove finiva la riga, nella pagina Ricerca «subito» restava
    solo sotto Friend, e al 200% «servizi» sotto myCar. Così anche il titolo di una riga (`Line`, e quindi di un
    interruttore) e quello di una domanda (`Question`): al 200% «Impostazioni / di Android», non «Impostazioni di / Android».
    Dove le due righe verrebbero lunghe uguali in tutti e due i modi (al 200% «Conti, azioni e / impostazioni» o «Conti, azioni /
    e impostazioni») decide la larghezza delle lettere: lì l'ultima parola è legata a quella prima con `\u00A0` nella stringa,
    come in `dots_allow`. Il tasto di una riga (`Line`) sta alla sua fine; chi la chiama lo può
    mettere sotto le parole, a 8 dp, a sinistra come loro (`under`), dove accanto a lui avrebbero troppo poco posto, con la regola
    e la funzione delle righe della casa nella ricerca (`narrowHouse`: uno schermo più stretto di 300 dp per la grandezza dei
    caratteri). Lo fanno solo le righe della scheda "Su tutto il telefono" (`Step`), e «Apri» di Licenze e «Rimetti» di «Sfondo»
    restano accanto. Un interruttore (`SwitchLine`) mette, con `more`, un paragrafo di `Small` tenue da leggere prima di
    accenderlo, quello di myCar nella pagina Ricerca (`ricerca.md`): sotto la riga, che resta alta come le altre col suo nome, il
    dettaglio e l'interruttore centrati fra loro, 8 dp più giù, e fino a 64 dp dal margine, dove comincia la colonna degli
    interruttori; tutto, paragrafo compreso, è una cosa sola da toccare e da sentire. Senza `more` la riga è un `Line` e basta.
    Nella scheda, coi caratteri al 200% il tasto è sotto, coi caratteri di serie, a 411 e a 360 dp, accanto.
  - `Window` è un buco nel piano: lo sfondo nitido di quel punto dello schermo, per vedere com'è sulla Home quello che
    si sceglie (le icone, i widget nell'accento, il pezzo di Home del vetro, un widget nudo). Un'immagine, quella della Home
    che c'è già, e nessuno shader; non si tocca, e TalkBack non la legge (niente di quello che ha dentro, nemmeno «Cerca»).
  - Una scelta fatta è neutra: `Chip` e forme sono piene del colore del testo (`Theme.picked`: su una pagina scura di meno,
    o brillerebbe più del tasto da premere; lo guarda `PlaneTest`). L'accento pieno è della cosa
    da fare (`PillButton(main = true)`), una alla volta: nella scheda "Su tutto il telefono" il primo passo non ancora
    fatto, nell'editor «Salva»; e di quello che è acceso: un interruttore, la parte piena di un cursore, il tema in uso.
    È l'accento del tema (`Theme.main`), e sulla Home, quando la Home ha quello della sua foto, quello: «Fine» di "Modifica
    Home" e di "Regola", «Salva» dell'editor. Il «sì» di una domanda resta del tema anche sopra la Home (`Ask`).
    In una domanda (`Ask` in `ui/Ask.kt`) le due risposte stanno a destra, una accanto all'altra col no prima; dove non ci
    stanno, coi caratteri grandi, sono una sotto l'altra, a 10 dp, quella che non è un no sopra, tutte e due larghe quanto la
    colonna (`answersWide`, `answersAt`, con `AskTest`).
  - Quello che si preme, colori compresi (`Swatches`), è disegnato alto 40 dp e si tocca da 48 (`finger`): chi prende i
    tocchi è più grande del disegno, e chi impagina vede solo il disegno, così niente si sposta. Da solo Compose dà a un
    tasto piccolo un tocco vicino solo dove sotto non c'è altro che prende tocchi (letto nei sorgenti).
  - Il primo dei colori di «Colore in evidenza» può essere «Dalla foto» (`FROM_PHOTO`, `sfondo-e-velo.md`): il colore che la Home
    prende dalla foto, col segno della foto sopra nel colore che lì si legge; TalkBack lo chiama così e conta gli altri senza di
    lui. La scheda di un tema non lo cerca: la sua Home ha l'accento del tema anche quando è scelto.
  - Un cursore (`Slider` in `ui/Kit.kt`) è largo quanto le scritte che ha sopra: il binario comincia dove comincia il titolo, e
    il centro del pallino, largo 24 dp, arriva a 12 dai suoi capi, sotto il dito come sotto gli occhi. Al minimo non si accende
    niente, o accanto al pallino resta un punto d'accento. A un capo l'ombra del pallino esce dalla linea della pagina: per
    questo un `Fold` taglia quello che ha dentro solo in alto e in basso.
- La pagina "Ricerca" (`ui/SearchScreen.kt`, il disegno in `.claude/compiti/design-search-page.md`): sotto il titolo fisso, la
  riga della famiglia (sotto), poi «Cosa trova» in sette righe di una lista sola (`FindRow` in `search/Finds.kt`, puro, con
  `FindsTest`): sei gruppi da aprire (`Fold`) e Casa, che è un interruttore suo (la casa dipende da un'altra app). I gruppi sono
  «Conti, azioni e impostazioni», «Persone e messaggi», «Calendario e orologio», «Musica, video e file», «Web e store» e «Scrivi
  le note in», con Casa fra gli ultimi due; un gruppo senza niente da accendere non c'è, come prima la sua riga. Chiuso, sotto il titolo dice com'è
  (`under` di `Fold`, in `Detail`, su quante righe servono): «Tutto acceso», «Tutto spento», o quelli accesi e poi gli altri, coi
  nomi brevi uniti come li unisce la scheda (`stateOf`, `named` di `Kin.kt`: «Contatti e conversazioni, non SMS né notifiche»), in
  minuscolo tranne il primo e i nomi delle app. «e», «né» e «non» vanno con la parola dopo (`\u00A0`, e in `named`), «timer e
  sveglie» è unito, e così “text messages”, che al 200% andava a capo «…, text / messages or notifications», e «i tuoi
  impegni» e «nuovi impegni» (“your events”, “new events”), che al 100%, su un telefono da 360-393 dp, andavano a capo «I tuoi
  impegni e nuovi / impegni, non timer e sveglie»; «app da scaricare» no. Dove l'ultimo
  nome ha già la sua «e» non se ne mette un'altra: su un telefono nuovo «Nuovi impegni, timer e
  sveglie, non i tuoi impegni», e non «Nuovi impegni e timer e sveglie, non impegni» (`FindsTest`, con le stringhe); quello che Android non lascia è spento, come il suo interruttore. Nella musica
  prima le app per nome, myCar per prima. Aperto, quello se ne va e sotto ci sono gli interruttori di oggi, ognuno col suo
  titolo, il suo dettaglio e le sue righe `Stuck`, e dentro al gruppo quello che si sceglie con loro (lo store, il motore di
  ricerca, "Dentro le app di musica e video"), senza i loro titoli di blocco. Nessun gruppo è aperto quando la pagina si apre,
  tranne quello per cui la si apre (una riga dei risultati, `about`), la musica se la si apre per le app di musica, quello di
  una fonte che Android non lascia più chiedere (`helped`), il calendario se non c'è nessun calendario da leggere, le note
  dopo una copia o con un elenco scelto che la casa adesso non lascia scrivere (`notesWait`: chiuso diceva «Spesa», e dentro
  «accendi Casa qui sopra») e la musica con un'app che era accesa nella copia (`opensItself`, `waiting`); e si apre da solo quando
  lo diventa (`follows`), senza scorrere la pagina, che niente si sposta sotto il dito.
  Poi «Cosa ricorda» (`search_remembers`): «Tieni la ricerca», «Ultime ricerche», "Più usate", e la frase sulla riservatezza
  16 dp più giù dello spazio fra due blocchi, 32 in tutto, come fra due gruppi: non sembra più una riga delle "Più usate".
  Ogni frase della pagina va a capo a righe pari (`Detail`), come nel disegno; di «Conti, azioni e impostazioni» e «Persone e
  messaggi» (“People and messages”) l'ultima parola è legata a quella prima (`\u00A0`), e i controlli le cercano così. Così
  «artista, album» nel dettaglio della Musica (“artist, album”, `HeldWordsTest`; il controllo `music-files` lo cerca così):
  «album.» andava a capo con la frase di Android, «titolo, artista, / album. Lo permetti…», al 100% da 393 dp in su e in
  inglese al 200%. Misurato da 320 a 600 dp in sei grandezze, legato non succede più in 676 casi su 1686 (in inglese 1119), e
  in 94 (258) la riga ne ha una in più, come a 393 dp al 100%: «Le canzoni del telefono: titolo, / artista, album. Lo permetti /
  nella pagina di Android.».
  Parole legate vanno a capo solo tutte insieme, e una fila più larga della riga Android la spezza dentro una parola, dove la
  riga finisce: tutta legata, «“Show results from the web”» della frase sulla riservatezza (344 dp al 200%) su un telefono da
  360 dp andava a capo «“Show re / sults…». Così quell'etichetta ha un posto solo dove andare a capo, fra le sue due metà
  («“Mostra risultati / dal web”», “Show results / from the web”), e a 411 dp sta su una riga come prima. `HeldWordsTest` misura
  ogni fila legata col carattere dell'app, a 25,5 dp: nella frase sulla riservatezza sta nella riga del telefono più stretto
  (320 dp, 272 di riga), nello stato di un gruppo chiuso accanto alla freccia di uno da 360 (269). La soglia vera di quello stato,
  al 200% (la riga è lo schermo meno 91 dp: 48 di margini, 10 e la freccia di 33): in italiano tutto sta da 320 dp in su, la fila
  più larga è «non timer e sveglie», 228 dp; in inglese da 352, e sotto si spezzano dentro una parola «not timers and alarms»
  (261 dp: sotto 352), «or timers and alarms» (247: sotto 338), «and text messages,» (234: sotto 326) e «Timers and alarms,»
  (230: sotto 322), a 320 dp tutte e quattro. Le altre stanno.
  «Come cerchi», la voce (`ui/HowYouSearch.kt`, `ricerca-voce.md`), sta fra la riga della famiglia e «Cosa trova», come nel disegno.
  Sotto «Voce», dopo un no di Android, una riga di `Stuck` dice cosa fare, con «Apri»; così, con la voce accesa, dopo una frase che
  il riconoscimento ha rifiutato per qualcosa che riprovare non cambia (non vede myGlass, non ha il microfono, non conosce la lingua
  o non l'ha scaricata): nel campo ne restano poche parole, e qui c'è tutta la frase. Le sue parole legate stanno nella colonna
  accanto ad «Apri» di un telefono da 360 dp coi caratteri più grandi (`HeldWordsTest`: 221 dp, e in inglese, accanto a «Open»,
  206): legato, «under “Voice input”.» era 239 dp, e Android lo spezzava dentro una parola. Ora «under» va da solo, e «in
  “Input vocale”,» (202 dp) resta insieme.
- In cima alla pagina Ricerca (`FamilyRow` in `search/FamilyCard.kt`), finché un'app della famiglia (myCar, Plancia,
  Xonos) è trovata e non aggiunta: le loro icone da 32 dp, una sopra l'altra di 10, con un anello di 2 dp del colore della
  pagina, «Ho trovato myCar, Plancia e Xonos», sotto «Possono rispondere nella ricerca», e la freccia; un tocco riapre la
  stessa scheda sopra la pagina. Di una myCar senza porta dice solo che quella versione non risponde. La scheda copre la Home e non è una
  pagina: è una lastra sola, del colore del tema e non della foto (in Chiaro su una foto scura è chiara, come ogni vetro sopra lo
  sfondo, `sfondo-e-velo.md`), e il suo tasto «Aggiungi alla ricerca» è l'accento pieno, la sola cosa da fare; «Non ora» è
  alto 48 dp e senza fondo. Le insegne (myGlass e le app trovate) stanno una sopra l'altra come nella riga della pagina, di 12 dp
  con un'app sola e di 10 con più, ognuna con un anello di 3 dp tagliato in quella sotto, dove si vede il vetro (`Signs`,
  `outline`); arrivano già così, una verso l'altra, e i servizi vanno a righe pari (`EvenRows`). Il sì e il no stanno sempre in
  fondo, sotto quello che dice, che scorre e sfuma dove continua (`CardText`): con tre app e le lettere al 200% la scheda non va
  più oltre lo schermo; un dito sul sì e sul no la tira giù come altrove. Dove le icone sono di vetro (come in Carta) quelle che
  dà la porta di myCar sono grigie come le altre (`doorTint`), anche nelle righe dei servizi. Per TalkBack la scheda ha il suo
  titolo (`paneTitle`) e viene prima, le icone non si leggono, la Home sotto è muta finché c'è un po' di scheda (`Quiet` di
  `Stage`), e Indietro è «Non ora».
- Aspetto (`ui/LookScreen.kt`) sotto i temi: "Su tutto il telefono", poi "Personalizza" con un gruppo per ogni cosa
  che si cambia (`Block`: il titolo, com'è adesso, le scelte), in fondo "Altro". Una scelta si fa guardando, non leggendo
  (0.8): sopra c'è com'è adesso, e sotto al più una riga di `Small` che dice solo quello che non si vede; frasi lunghe solo
  dove si decide qualcosa che non si torna indietro (una copia che sostituisce, una pagina che si toglie). Com'è adesso:
  i temi sono le schede; le icone, una `Window` alta 104 dp con quattro icone dell'utente e i loro nomi quando la Home li ha
  (`IconsNow` in `ui/IconShapes.kt`, alta uguale coi nomi e senza): quattro come le colonne della Home, così ognuna ha
  il posto che ha lì e un nome intero sulla Home è intero anche qui; coi pallini, quando sono scelti, sulla seconda e sulla
  quarta («3» e «12» col numero, `icone.md`); l'elenco delle app, due telefoni disegnati da toccare, «Griglia» e «Raccolte»
  (`ListChoice`, 96×128, angoli 14, il filo dell'accento e il nome in `SemiBold` su quello in uso, come sulle schede dei temi,
  senza parole dentro); la griglia, la Home in piccolo, sotto il titolo «Griglia della Home» (`grid_home`, solo lì: subito
  sopra c'è «Griglia» dell'elenco delle app; "Pagine e griglia" tiene `grid`); l'accento, una `Window` di 80 dp con l'anello
  della batteria e il giorno come li mette la Home su quel pezzo di sfondo (`AccentNow`): lo dice `standing`, la regola della
  Home, come nella pagina Widget, una volta sola, per il pezzo di schermo che la finestra ha quando la pagina si apre, o in
  fondo allo schermo se sta più giù, dove si vede la prima volta; mentre si scorre quel pezzo va con la finestra (il `from`
  di `Window`) e non si calcola niente. I due sono uno accanto all'altro come sulla prima Home, quindi la lastra è sotto
  tutti e due o sotto nessuno, e sono disegnati come la Home a metà: su una lastra le loro parti stanno dentro quanto lì, e
  non sono grandi la metà di quelle senza. Dove l'accento non si legge c'è l'inchiostro della Home, e il nome del giorno è
  nell'accento solo dove la Home scrive così quello che è nell'accento (`Standing.accented`, che cambia con l'accento provato).
  Con un altro tema o un altro sfondo si chiede di nuovo quando il cursore si ferma (150 ms, come per la Home sotto una
  pagina), e intanto la lastra resta, coi colori di adesso. Il vetro della lastra è quello
  della Home, che legge lo sfondo dove sta davvero: mentre si scorre può non essere quello del pezzo che la finestra mostra,
  come per i vetri dentro i widget della pagina Widget. Il vetro, una `Window` di 140 dp con «Cerca» e il dock con quattro
  icone dell'utente, piatte sul suo vetro (`GlassNow`): sopra «Cerca» e sotto il dock c'è quanto ai lati del dock, e il dock
  è quello della Home al 78%, come le sue icone (`SmallDock`: angoli 26, bordo 17, lente 28; con quelli della Home, alto 72
  dp, sarebbe una capsula). I cursori dicono ai due vetri un altro vetro, e non nasce nessuno shader. Con «Segui il
  telefono» acceso sotto c'è `Segments` «Di giorno · Di notte»: tutta la pagina si veste del tema di quella metà, che è
  quello che si sceglie. È uno stato della pagina (`HomeState.half`, letto da `HomeState.dark` in `Root` al posto della
  modalità del telefono, con test in `HalfTest`), non un'impostazione. Licenze e Misure, pagine di Aspetto, la portano anche
  loro, e Aspetto la ritrova quando torna da lì: verso di loro va subito, e nessun tema cambia. Si dimentica quando nessuna
  delle tre è aperta, o il telefono non si segue più, anche per una copia rimessa (`HomeState.halved`, guardato da `Root`), e
  col tasto Home; una registrazione di Misure passa dalla Home, e la dimentica. Se Android chiude myGlass mentre un selettore
  aperto da lì è davanti, la ridà con la schermata (`again`, `attivita.md`): una foto scelta su «Di notte» va al tema della
  notte. Andandosene con «Chiudi» o con Indietro, la pagina rimette prima la metà del telefono e se ne va quando quel tema è
  sullo schermo, al più dopo 300 ms (`leave` in `LookScreen`): andata nell'altra, pagina e Home cambierebbero tema a metà
  della dissolvenza, quando `Root` ha lo sfondo di questa. Il tasto Home non passa dalla pagina: per lui `Root` tiene pronto
  lo sfondo della metà del telefono finché Aspetto o una sua pagina mostra l'altra (`HomeState.spare`, con test; il perché
  dell'immagine in più in `memoria.md`), e il tema torna nel fotogramma dopo. I due temi scelti hanno accanto al nome un sole e una luna
  (`Glyph.Sun`, `Glyph.Moon`, 14 dp), con la linea del nome che hanno accanto: 1,8 per il tema in uso, che è semigrassetto,
  1,6 per gli altri. Il sole ha i raggi lunghi, da 8 a 10,4 dal centro attorno a un disco di 4,2: corti, a 14 dp, con la
  linea e le punte tonde sono punti attorno a un anello, e accanto al nome sembra una rotella. TalkBack li dice; la scheda "Su
  tutto il telefono" confronta la modalità del telefono col tema vero di quella modalità, non con quello che la pagina
  mostra. Quello che si tocca una volta o mai sta
  in un gruppo chiuso (`Fold`, `ui/Fold.kt`), che accanto al titolo può dire com'è messo ("Come il tema"), o sotto, dove coi
  caratteri grandi non ci stanno tutti e due. La sua freccia è una sola anche in "Dalle tue app" (`FoldArrow`), e quello che
  ha accanto finisce 10 dp prima (`FoldGap`). Il titolo sta a metà di una riga alta 56 dp, e quello che si apre comincia dove
  finisce quella riga: così un titolo è più vicino a quello che ha sotto che a quello che ha sopra. Una scelta
  nuova è un campo di `Settings`, che la Home segue appena cambia, e una riga in uno di questi gruppi. "Altro" è una lista
  sola: una riga che si apre lì è un `Fold`, una che porta a un'altra pagina, come le licenze, una `WayLine`. Il tema sullo
  schermo (`LocalTheme`) arriva dopo le impostazioni, con il
  suo sfondo, e può aggiungere righe: una risposta che viene insieme a un altro tema si dice quando quel tema c'è
  (`Settings.shows`), se no quelle righe la spingono fuori dallo schermo.
  - L'ultima riga di "Altro" è «Offri un liquore a Binks» (`BinksFold` in `ui/Binks.kt`; richiesta dell'utente, la stessa
    parte in myCar, Xonos e Plancia, con le stesse parole): una frase, Bitcoin o Lightning (`Chip` di scelta coi segni
    `Bottle` e `Bolt`), l'indirizzo o l'offerta BOLT12 per intero e selezionabile, «Apri nel portafoglio» (`bitcoin:` o
    `lightning:`; se nessuna app lo apre lo copia e lo dice) e «Copia». L'offerta (392 caratteri) si prende sempre da un
    file, mai a mano: `BinksTest` confronta l'impronta SHA-256 dei due, ne controlla la forma (checksum bech32, i record
    dell'offerta) e che il README li abbia uguali in tutte e due le lingue. Il biglietto del README coi due QR,
    `docs/pour-binks-a-sake.svg`, è quello di myCar (`docs/readme/make_binks.py` là): dopo ogni modifica i due codici si
    decodificano (es. `zxing-cpp`) e si confrontano con le stringhe.
  - La scheda di un tema (`ThemeCard`) è la prima Home di myGlass (`atFirst`) sotto quel tema, con lo sfondo e le scelte che ha
    qui: il vetro c'è dove c'è sulla Home, dock e «Cerca» (e le icone dei temi che le hanno di vetro), e dove la foto lo vuole
    c'è il velo (sotto). In mezzo ci sono l'ora, l'anello della batteria e il giorno, di quando la pagina si è aperta. È un
    disegno, più fitto della Home; ma come stanno i suoi tre widget, la lastra e le tinte, non lo decide lei: lo sfondo è steso
    come su questo schermo, in piccolo (la scheda ne ha il mezzo), e lì si chiede a `standing`, la regola della Home, coi widget
    nei loro posti veri (`FirstHome` in `ui/FirstHome.kt`, pura, con test). Del giorno, che sulla Home è una parte sola che si
    impagina da sé (`widget.md`), la scheda disegna il nome col colore del suo segno, quello dopo tutte le parti, e il numero con
    quello della parte (`Shown.mark`). È anche sfocato quanto lei: di più, i nastri di
    Monokai dietro al giorno sbiadivano, e la sua data era verde dove la Home la scrive bianca. Torna con la Home in otto temi
    su nove, a ogni larghezza di una scheda; in Laguna la cresta chiara dell'onda in piccolo si perde, e su certi schermi la data
    è nell'accento dove la Home la scrive nel colore del testo.
- Il benvenuto (`ui/WelcomeScreen.kt`; le misure e le regole in `ui/Welcome.kt`, pura, con `WelcomeTest`) è la pagina della
  prima volta, dove prima c'era Aspetto (`attivita.md`). Sta sul piano, senza X: «myGlass», una riga, tre schede, il nome di
  quella in mezzo, il tasto pieno e «Non ora» quieto. Le schede sono Laguna · Chiaro · Scuro su un telefono chiaro e
  Chiaro · Scuro · Laguna su uno scuro (`welcomeThemes`), e si apre su quella del tema in uso, che `begun` fa Chiaro su un
  telefono chiaro. Ognuna è `HomeSketch` della prima Home sotto quel tema, con `stands` da `standing` come la scheda di un
  tema (`sketchStands`), coi nomi e «Cerca» scritti (`written`) e le icone chieste da 42 dp: le strisce scure al posto dei
  nomi, giuste nei disegni piccoli di Aspetto, qui sembravano una schermata che sta ancora caricando. Scritti sempre, e non
  da una certa larghezza in su: la scheda ha 254 dp, 172 su 360×640 e 135 coi caratteri e lo schermo più grandi che ci
  siano, dove però un dp è più grande. Le misure sono di `WelcomeLayout`: la scheda ha la forma dello schermo, non più di 0,66 della sua larghezza e mai meno di 300 dp di
  altezza; dove non basta la pagina scorre, i tasti restano fermi in basso e sopra di loro c'è la sfumatura di 24 dp. Sopra
  il titolo ci sono 26 dp e fra la riga e la scheda 24, come nel bozzetto: il titolo sta vicino a quello che presenta. Il
  tasto è largo quanto la scheda e dice «Usa myGlass come Home», «Usa come Home» dove non ci sta (`pillWide`), «Comincia» se
  myGlass è già la Home, e allora al posto di «Non ora» c'è il vuoto. Con le lettere più grandi di Android nemmeno «Usa come
  Home» ci sta in una scheda, né «Comincia» (163 dp, dove la scheda ne ha 135): allora il tasto è largo quanto le parole, fino
  ai lati della pagina (`buttonWide`, che usa anche `homeButton`), perché un tasto che dice «Usa…» o «Comin…» non dice cosa
  fa. Il tema cambia quando una scheda si posa in mezzo, come lo sceglie Aspetto
  (`theme`, o `day` e `night` per chi segue il telefono), e la pagina si dissolve nel nuovo in 220 ms: il piano, le scritte e
  i fili delle schede, letti mentre si disegnano. Aspetto una dissolvenza sua non ce l'ha: il tasto pieno e le barre di
  Android cambiano subito. I colori del telefono no: il benvenuto ha la sua copia di `HoldColours`. Per TalkBack: il titolo
  (intestazione), la riga, le tre schede («Chiaro, 2 di 3», `Role.RadioButton`, scelta o no) e i tasti; dentro una scheda
  niente, e quelle ai lati si scelgono senza sfogliare.
- I segni (`ui/Glyphs.kt`; quelli della ricerca in `search/Marks.kt`) sono percorsi su un quadrato di 24, di una linea sola
  con le punte e gli angoli tondi. Quanto è spessa si dice in dp e non in parti del segno: 1,6 a ogni grandezza (`LINE`),
  1,8 accanto a una scritta semigrassetto (`BOLD_LINE`). Un segno per ogni cosa: due righe di un menu con lo stesso non ne
  hanno nessuno. Accanto a una parola cresce con le lettere del telefono, linea compresa, fino a una volta e mezza
  (`WordGlyph`, `besideWords`); da solo in un tasto tondo no.
