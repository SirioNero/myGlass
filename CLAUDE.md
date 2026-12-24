# CLAUDE.md — myGlass

myGlass porta su GrapheneOS temi di vetro (linee pulite, rilievi, trasparenze), una schermata Home e un
creatore di widget. Obiettivo dell'utente: avvicinare GrapheneOS alla linea di iOS, con più stile.

Rispondi sempre in **italiano**. Codice, commenti e commit in inglese.

## Regole

- Niente root, niente ADB, niente Shizuku: solo quello che Android offre a qualunque app. È la condizione
  per stare bene su GrapheneOS.
- Niente permesso `INTERNET`, niente Google Play Services, niente librerie proprietarie (F-Droid).
- Chiedere prima di aggiungere una dipendenza o un file con licenza propria.
- Niente asset, nomi, icone o sfondi di Apple: somiglianza di stile, disegni nostri. "Liquid Glass" e
  "iOS" non vanno nel nome dell'app né nelle schermate.
- Le chiavi di firma non vanno mai nel repository.
- Un tema e un widget sono file di dati: aggiungerne uno non deve richiedere codice
  (`docs/THEMES.md`, `docs/WIDGETS.md`).
- Ogni testo in `values/` (inglese) e `values-it/` (italiano).
- Un ramo per compito; `main` compila sempre.
- Tenere aggiornato questo file.

## Com'è fatto

- `theme/` temi e cursori (Kotlin puro, con test). `glass/` shader AGSL, sfondo sfocato, luce.
- `home/` griglia, gesti, dock, libreria app. `widget/` modello, disegno, editor. `system/` sfondo di Android.
- `guest/` i widget delle altre app (`Guest.kt` è Kotlin puro, con test: celle, limiti, cosa ridare ad Android).
- `search/` la ricerca (vedi sotto).
- Il vetro: `assets/shaders/glass.agsl`. La Home disegna lei lo sfondo, perché Android non lascia leggere i
  pixel dietro un'app; così un pannello costa solo qualche lettura di texture. In AGSL `pow` di un numero
  negativo non è definito, e `cast` è una parola riservata. Un `RuntimeShader` ricompila il testo ogni volta che
  se ne crea uno, e ogni cosa che gli si dice (numero, colore, sfondo) butta via il suo shader nativo, rifatto al
  disegno dopo: per questo tutti i pannelli si disegnano con 8 shader compilati all'avvio su un thread a parte
  (`glass/Glazier.kt`), quello che un pannello dice e non cambia si calcola una volta (`Cut`) e a ogni disegno
  passano solo la posizione, e la luce se si è mossa (`Slots`). Un pannello fuori dallo schermo non si ridisegna
  e non segue la luce (`Sight.kt`). La luce insegue il telefono a ogni fotogramma e chiede fotogrammi solo mentre
  è in viaggio (`Chase.kt`). `GlassCount` conta pannelli disegnati e shader compilati: nel debug sempre (li scrive
  nel log quando myGlass lascia lo schermo), nella release solo mentre la pagina Misure registra.
- Movimenti: distanze, soglie e molle stanno tutte in `ui/Motion.kt`. Quello che un dito ha in mano va con lui punto
  per punto; lasciato, arriva con una molla che parte alla velocità del dito. L'elenco delle app è uno `Sheet`
  (`home/Sheet.kt`, con test): verso l'alto viene lui, verso il basso la ricerca, e cosa fa tirare giù la Home lo dice
  un punto solo, `Sheet.take()`. La Home finisce di sparire dove l'elenco comincia a vedersi (`HOME_GONE`): due
  schermate di icone mezze trasparenti, una sull'altra, non si leggono. Chi scorre senza dito (TalkBack, Voice Access,
  la schermata lunga di Android) chiede una pagina intera e sposta solo le app (`scrollsAlone`, su ogni elenco dentro lo
  `Sheet`): quello che avanza in cima Compose lo dà allo `Sheet` come se venisse da un dito, che però non si alza mai.
  Così anche la rotella di un mouse e Pag↑ di una tastiera: se chi scorre è un dito lo dice `whoScrolls`, in `Stage`.
- Perché mentre qualcosa si muove myGlass non faccia altro lavoro:
  - Quello che cambia a ogni fotogramma (dito, molla, pagina, ora, luce) si passa come cosa da leggere, un `State` o
    una funzione, e si legge solo dove si piazza e si disegna: né la Home né i riquadri si ricompongono. Lo conta
    `Count` (`ui/Measures.kt`), e se succede mentre l'elenco si muove il controllo `measures` della Preview è `FAIL`.
  - Un riquadro non legge `LocalConfiguration`: Android la cambia sotto tutte le app (colori del telefono, barra di
    navigazione), e si ricomporrebbero tutti. La legge la Home, e passa la lingua.
  - Uno stato letto mentre si disegna fa ridisegnare tutto il suo livello: quello che sta sopra un vetro ha un livello
    suo (`graphicsLayer { }`), così la luce ridisegna il vetro e non le scritte.
  - Un livello che si sposta o cambia misura lo dice a ogni vetro che ha dentro, e tutti si ridisegnano: per questo la
    Home che si allontana e le icone dell'elenco si muovono nel disegno (`scale`, `translate`) e non col livello.
  - L'elenco è composto una volta, quando la Home è ferma; da chiuso è fuori dallo schermo.
- Frequenza dello schermo (`ui/Rates.kt`, con test): myGlass chiede la più alta mentre un dito tocca e per il secondo
  dopo; il resto del tempo niente, e una Home ferma non disegna. Dove lo schermo ha solo frequenze fisse Android
  accetta un numero e non "alta", e lo lascia cadere nei fotogrammi in cui qualcosa cambia posizione, perché Compose
  lì chiede già "alta" da sé: per le pagine e gli elenchi che scorrono resta la spinta che Android dà a ogni tocco
  (letto nei sorgenti di Compose 1.11 e di Android 17, non visto su un telefono).
- La pagina Misure, in fondo ad Aspetto (`ui/MeasuresScreen.kt`; i conti in `ui/Measures.kt`, puri, con test), è per chi
  non può guardare il telefono da un computer: registra dieci secondi di Home e dice quanti fotogrammi sono arrivati
  tardi, a che ritmo, e quanto lavoro ha fatto myGlass. I contatori contano solo mentre registra. Sotto "Memoria in uso"
  dice dove va quella delle immagini: quante ne tiene myGlass e quanti MB, per lo sfondo, le icone e le foto nei widget
  (le conta `Held`, `glass/Held.kt`: chi tiene un'immagine la segna con `held(Keeps.…)`, e segnarla non la trattiene), e
  "Il resto", che è quello che Android conta e myGlass non tiene, detto anche in schermi interi; sotto c'è scritto cosa
  può esserci (finestre e livelli, i widget delle altre app, quello che la scheda grafica mette da parte) e che il conto
  di Android può essere di cinque minuti prima. Di cosa è fatto davvero non lo sa nessuno finché non lo dice un
  telefono: nell'emulatore Android non conta immagini e quella riga non c'è, e la Preview di debug la fa vedere dicendo
  alla pagina un numero (`--ei graphics`, vedi in fondo a Build; `measures.png`). Le conta quando è
  rimasta sola sopra la Home (`alone`, che `Root` sa da quante schermate ha composte): aperta da Aspetto lo ha ancora
  sotto finché non se n'è andato, con gli sfondi in piccolo di tutti i temi, che le sue schede lasciano andandosene
  (`Backdrop.free`, vedi sotto). Prima diceva 20 immagini di sfondo dove la Home ne tiene 2.
- Memoria delle immagini: quella che la pagina Misure chiama "di immagini" (`summary.graphics`: finestre, livelli e
  quello che sta sulla scheda grafica). Un'immagine grande quanto lo schermo sono 4 byte a pixel: 9,9 MB nell'emulatore,
  16 su un telefono da 4 milioni di pixel. Sulla scheda grafica Android lascia a un'app 48 byte per ogni pixel dello
  schermo (`Max resource usage` in `dumpsys gfxinfo`: 124 MB nell'emulatore, quasi 200 su quel telefono), e fin lì non
  toglie niente per fare posto: toglie quello che nessuno usa da 10 secondi, ma solo mentre l'app disegna, e il resto
  quando dell'app non si vede più niente (visto nell'emulatore, con Android 15; con la 17 i numeri sono gli stessi a
  ogni tappa). Quindi:
  - Lo sfondo del telefono (`GlassWallpaper`) si disegna una volta sola e senza scheda grafica (`lockCanvas`, non
    `lockHardwareCanvas`), e non tiene l'immagine: la tiene la sua superficie, e Android dice quando va rifatta
    (`onSurfaceRedrawNeeded`). Uno sfondo è in vista dietro ogni app: se disegna sulla scheda grafica, per Android
    myGlass non lascia mai lo schermo, e di quello che la Home ha disegnato non viene tolto niente (nell'emulatore, con
    un'altra app davanti, 51 MB invece di 15).
  - Un livello grande quanto lo schermo ha la sua ragione scritta, o non c'è. Una schermata che viene o va sbiadisce
    mentre si disegna, cosa per cosa (`fades` in `ui/Page.kt`, `CompositingStrategy.ModulateAlpha`): con `fadeIn` e
    `fadeOut`, o con un'`alpha` su un livello qualsiasi, è prima un'immagine di tutta la schermata, e sono due quando
    una va mentre l'altra viene. Il bordo sfumato di una pagina (`fadeTop`) è una striscia alta quanto la sfumatura.
  - Un'ombra sfocata mentre si disegna (`BlurMaskFilter` su quello che va allo schermo) la scheda grafica la tiene per
    ogni grandezza che ha avuto, finché la Home è in vista; una pagina che gira e una Home che si allontana ne hanno una
    nuova a ogni fotogramma, sfocata in quel fotogramma. L'ombra delle icone è sfocata una volta, in un'immagine per ogni
    grandezza (`apps/Shade.kt`).
  - Un'immagine si tiene grande quanto si disegna (le foto dei widget: `rememberPictures` in `widget/WidgetView.kt`), e
    quella che serve a una schermata sola se ne va con lei (`Sheet.free` in "Regola": tutta la foto, sulla scheda
    grafica).
  - Quando una Home lascia lo schermo (`MainActivity.onStop`) se ne vanno le icone di un tipo che i temi in uso non
    hanno, rimaste da un tema provato (`MyGlass.spare`; quali, lo dice `ofOtherLooks` in `apps/Apps.kt`, pura, con test:
    il nome di un'icona dice il suo tipo tra due barre, dovunque sia). I tipi in uso li dicono le impostazioni
    (`Settings.iconLooks`, lì accanto): quello del tema, e con "Segui il telefono" quelli del tema del giorno e di
    quello della notte, o a ogni sera e a ogni mattina le icone sarebbero da ridisegnare, coi posti vuoti finché non
    arrivano. Lo dice anche Android (`MyGlass.onTrimMemory`, da `TRIM_MEMORY_UI_HIDDEN` in su), ma lui solo non basta:
    a un'app che è anche lo sfondo del telefono, che è quello che Aspetto propone, non lo dice. Visto nell'emulatore con
    Android 15, col codice di prima: con un'altra app davanti le icone tenute restavano 48 su 48, e scendevano da 50 a
    32 dove lo sfondo non è di myGlass. Nei sorgenti di Android 17 di GrapheneOS lo sfondo è un servizio che Android
    tiene legato, e chi lo ospita resta sopra lo stato a cui quel messaggio viene mandato (chi lo manda, `AppProfiler`,
    non è stato letto).
  - Le icone hanno una forma alla volta, quella scelta (`shapeLeft`, accanto a quelle due, e `Shaped.icon`): scelta
    un'altra, anche quella di partenza, quelle di prima se ne vanno alla prima icona chiesta. La forma scelta e non
    quella tagliata: goccia ed esagono sul vetro sono un cerchio, e con un tema di giorno e uno di notte servono le une
    e le altre.
  - Lo sfondo della Home (`Backdrop`) è di chi lo ha fatto, `Root`: quando un altro prende il suo posto, o quella Home
    se ne va, gli dice di lasciare le sue immagini (`Backdrop.free`: al loro posto un pixel solo; e `Glazier.forget`).
    Lo stesso fa ogni scheda di tema in Aspetto col suo sfondo in piccolo. Non basta che nessuno li disegni più: quello
    che è stato tolto dallo schermo resta in mano ad altri com'era, con lo sfondo di allora (`GlassElement`, o la
    funzione che lo disegna), per tutto il tempo che vogliono. Visti nell'emulatore:
    - Quello che esce di vista nelle pagine della Home e nell'elenco delle app, chi le impagina lo mette da parte per
      usarlo di nuovo (fino a 7 per tipo). Era la pagina che la Home ha solo mentre la si cambia: con un tema scelto
      dopo gli sfondi tenuti erano due, 10 MB in più (16 su quel telefono), finché la Home non veniva cambiata ancora.
    - Quello che Compose tiene di una schermata per chi la legge (un servizio di accessibilità, `uiautomator`) è
      com'era all'ultima lettura, con tutto quello che da allora se n'è andato: 12 secondi dopo aver lasciato Aspetto
      gli sfondi delle sue nove schede c'erano ancora tutti (18 immagini, 5 MB), e alla lettura dopo non più. Il perché
      non è letto nei sorgenti di Compose.

    Le immagini non si riciclano (`recycle`), che farebbe cadere chi ne sta disegnando una: se ne vanno quando non le
    ha più nessuno.
  - Due `MainActivity` hanno ognuna il suo sfondo, ma insieme durano mezzo secondo: appena quella del tasto Home copre
    quella dell'icona, Android finisce la prima (`recent-task-trimmed` nel log: il suo task non è tra le app recenti;
    visto nell'emulatore con Android 15 e 17), e il suo sfondo se ne va con lei.
  - Un livello (`graphicsLayer`) da solo non è un'immagine: è un elenco di cose da disegnare. L'elenco delle app, che
    ha un livello per icona, aperto mette sulla scheda grafica 0,1 MB più della Home (13,7 e 13,8 in ogni corsa), e dove
    un livello verrebbe disegnato a parte (`Scratch RenderTarget` in `dumpsys gfxinfo`) ci sono 45 KB; con le pagine
    della Home appena partita 5 KB, e tutti i livelli della finestra insieme sono 15 KB di comandi (`render nodes`).
    Diventa un'immagine grande quanto lui quando va disegnato a parte: un'`alpha`, un effetto, un modo di fusione
    (vedi sopra `fades`). myGlass i livelli non li conta: si vedono lì, nell'emulatore.
  - Lasciati così: le schede dei temi in Aspetto hanno ognuna il suo sfondo in piccolo (5 MB nell'emulatore, finché
    Aspetto è aperto); la finestra della Home ha tre buffer grandi quanto lo schermo, che sono di Android. I due
    sfondi della Home (quello nitido e la copia piccola) restano anche con un'altra app davanti: rifarli al ritorno
    vorrebbe un fotogramma senza niente dietro. Le immagini delle cartelle chiuse sono al più 12, contate tra le icone.
    Le miniature dei file e le facce dei contatti della ricerca (`search/Files.kt`, `search/People.kt`: fino a 80 e 40
    immagini piccole) c'erano già, restano finché quella fonte è accesa, e la pagina Misure non le conta.
- Tutto il telefono: `system/GlassWallpaper.kt` è uno sfondo animato (fermo) che in `onComputeColors` dice ad
  Android fino a tre colori; Android costruisce dal primo i colori di impostazioni rapide, Impostazioni e app con
  colori dinamici. Il primo è l'accento scelto a mano, se no il colore più presente della foto messa come sfondo, se
  no il primo `system` del tema (`systemColours` in `theme/SystemColours.kt`, pura, con test): i grigi Android li
  scarta. Solo il primo è detto com'è: gli altri, che sono solo altre scelte in "Sfondo e stile", sono spostati di
  un soffio nel rosso e nel blu (di solito un livello su 255, al massimo quattro, otto vicino agli estremi), che
  nessuno vede. Il servizio dei temi di GrapheneOS da dicembre 2026 tiene il colore che ha finché è ancora, bit per
  bit, tra quelli che riceve (letto nel sorgente, non visto su un telefono), e nessuna app sa quale ha: così un
  colore che è stato primo non è mai tra gli altri, senza dover ricordare niente. E quando il telefono si avvia
  Android rilegge i colori che ha scritto nell'ordine di una `HashMap`: lo spostamento fa venire gli altri dopo il
  primo anche lì (`place`; nella 0.1.1 cinque temi su nove tornavano con un altro colore).
  Android chiede i colori a uno sfondo che parte solo se non ne ha (da Android 16 QPR1, letto nel sorgente e visto
  nell'emulatore con la 17; prima sempre): dopo un aggiornamento di myGlass o un riavvio del telefono ha quelli di
  prima e non chiede, quindi ogni motore dice i suoi da sé quando parte. Li scrive su disco ogni volta che il
  servizio dello sfondo si collega, non quando cambiano.
  Quando la tavolozza cambia Android non rifà la Home, e quello che c'è aperto resta aperto: `MainActivity` dice di
  prendersi i colori da sé (`assetsPaths` in `configChanges`; vale anche per la barra di navigazione, non per la
  grandezza dei caratteri). I colori si dicono ad Android quando l'utente lascia Aspetto, non a ogni prova, o tutto il
  telefono cambierebbe a ogni tema toccato (`GlassWallpaper.choosing`; un selettore aperto da Aspetto, per una foto o un
  file, è ancora Aspetto: `Phone.asked`). Android 15 li prende subito solo per uno sfondo appena impostato, poi quando lo
  schermo si spegne (visto nell'emulatore); lo sfondo invece cambia subito.
- La scheda "Su tutto il telefono" di Aspetto legge lo stato dal telefono (`system/Phone.kt`, regole pure in
  `system/Reach.kt`) e non dice mai quello che non ha letto: dov'è lo sfondo; se i colori sono arrivati, stimato
  dalla tinta di `system_accent1_500`; da dove Android prende i colori, da `theme_customization_overlay_packages`
  di `Settings.Secure`, che un'app può leggere (visto con Android 15: senza, quelle righe non ci sono).
  `dumpsys wallpaper` di Android 15 dice di chi è lo sfondo e dove, non i suoi colori: quelli si leggono nel log e
  nel dump di System UI (`ThemeOverlayController`), come fa il controllo `system-colours` della Preview
  della release. "Apri" chiede "Sfondo e stile" all'app `com.android.wallpaper`, che lo è in AOSP e in GrapheneOS (letto
  nel sorgente): dove ha un altro nome Android mostra l'elenco delle app che impostano uno sfondo.
- La riga dei temi in Aspetto (`ui/ThemeRow.kt`, pura, con test): le schede sono larghe quanto serve perché quella
  dopo l'ultima intera spunti tagliata dal bordo dello schermo (tre intere da 350 a 489 dp), e la riga si apre sulla
  scheda del tema in uso. Esce dal margine della pagina, che è scritto anche lì (`PageSide`, i 16 dp di `ui/Page.kt`).
- Aspetto (`ui/LookScreen.kt`) sotto i temi: "Su tutto il telefono", poi "Personalizza" con una scheda per ogni cosa
  che si cambia (`Card`: il titolo, com'è adesso, le scelte), in fondo "Altro". Quello che si tocca una volta o mai sta
  in una scheda chiusa (`Fold`, `ui/Fold.kt`), che accanto al titolo può dire com'è messa ("Come il tema"). Una scelta
  nuova è un campo di `Settings`, che la Home segue appena cambia, e una riga in una di queste schede; una pagina sua si
  apre da una riga con "Apri", come le licenze. Il tema sullo schermo (`LocalTheme`) arriva dopo le impostazioni, con il
  suo sfondo, e può aggiungere righe: una risposta che viene insieme a un altro tema si dice quando quel tema c'è
  (`Settings.shows`), se no quelle righe la spingono fuori dallo schermo.
- Cartelle (`home/`): una cartella è un `Tile` con `folder`, sulle pagine come nel dock. Le regole sono pure, con test, e
  stanno in tre punti soli:
  - `HomeLayout.kt` con `Folder.kt`: tutto quello che ne cambia una. Con un'app sola è quell'app, allo stesso posto, e con
    nessuna non c'è (`Tile.holding`): vale anche per un'app disinstallata, un cambio di icona, una copia di un altro
    telefono, un file scritto a mano. Tutte le app di una Home, anche quelle nelle cartelle, le dà `HomeLayout.apps`. Nel
    dock una cartella è `folder:<id>` tra le chiavi di `dock`, e quello che ha dentro sta in `dockFolders`.
  - `Landing.kt`: dove va quello che il dito ha in mano. È il solo che dice quando nasce una cartella: un'app entra in quello
    che ha sotto se i centri delle due icone sono vicini (`Motion.FOLDER_TAKES`, e un po' di più, `FOLDER_KEEPS`, una volta
    fuori la lastra: un dito che trema non cambia idea); più in là prende quel posto, come ha sempre fatto.
  - `Unfold.kt`: come si apre e si chiude, e dove sta ogni cosa a ogni punto della strada (`Way`, `Opened`).
  - Il nome: quello scritto dall'utente è `name`; se no a cosa servono le sue prime due app (`kind`, da
    `ApplicationInfo.category` e da `AppKind`, in `search/Kinds.kt`), e la parola è nella lingua del telefono di adesso.
  - Chiusa (`FolderIcon.kt`) è un vetro e un'immagine sola con le prime nove app in piccolo, fatta una volta lontano dal
    main thread: ferma costa come un'icona di vetro.
  - Aperta (`OpenFolder.kt`) è composta sopra la Home, che sotto non si ricompone. Tutto il movimento è `Unfold.open`, letto
    solo dove si disegna: un vetro solo, dalla lastra al pannello, e le icone piccole che diventano quelle grandi. Mentre si
    chiude i tocchi sono già della Home: il pannello le passa dietro (`zIndex`), e quello che disegna lo mostra un altro
    nodo, sopra (`Whole`). Il posto da cui esce si calcola dalla griglia (`Grid.placeOf`): dietro una cartella aperta la Home
    è fuori dallo schermo, e chiedere a lei dove sta darebbe un posto sbagliato.
  - Un'app portata fuori resta al dito del suo riquadro nel pannello, che per questo rimane composto, chiuso, finché quel dito
    non si alza (`OpenFolder`).
  - Grande (`Tile.large`, dal menu "Ingrandisci") prende due celle per due, ed è un riquadro di vetro come quelli dei widget:
    le prime nove app si aprono con un tocco, e un tocco sul bordo, sul nome o su un posto vuoto apre la cartella. Se le app
    sono di più ne hanno uno loro solo otto, e nell'ultimo posto ci sono tutte le altre, in ancora più piccolo: lì il tocco
    la apre. Dove stanno i posti, grande o piccola, chiusa o mentre si apre, lo dice solo `Minis` in `Unfold.kt`. Nel dock è
    sempre piccola.
  - Un'app lasciata su una cartella, o su un'altra app, va al suo posto piccolo da dove il dito l'ha lasciata: `Hands.land`
    scrive la Home e insieme dice da dove viene ogni icona (`HomeState.arrival`, un `Arrival`), e fino all'arrivo la
    disegna `Arriving` in `FolderIcon.kt`.
- Le forme delle icone sono i valori di `IconShape` (`apps/IconArt.kt`). Il vetro ha un raggio solo per i quattro angoli:
  dove una forma non ne ha uno (`radius` nullo: goccia, esagono) le icone di vetro sono rotonde, e Aspetto lo dice. Chi
  disegna un'icona, o la prepara, anche dentro un widget, la chiede a `Shaped` (`apps/AppIcon.kt`): `Apps` conosce solo
  la prima forma.
- Lo sfondo della Home: la foto di un tema (`photos` in `settings.json`) o quella dietro a tutti (`photo`), e per ogni
  immagine come sta sullo schermo (`lays`, col nome della foto, o con l'id del tema per il suo sfondo): il punto al
  centro, l'ingrandimento, la sfocatura, lo scurimento (`glass/Lay.kt`, pura, con test). Chi lo mostra chiede
  `Settings.photo` e `Settings.lay`. `makeBackdrop` lo stende, lo sfoca e lo scurisce una volta, e da quello che ne esce
  fa la copia piccola (`Backdrop.soft`): così il vetro, il colore dei nomi e il vetro dietro ai widget delle altre app
  vanno con lo sfondo come si vede. Al blocco schermo e ai colori del telefono arriva la stessa parte della foto, nitida
  e con la sua luce (`Lay.spot`). In "Regola" (`ui/WallpaperEditor.kt`) lo muove la scheda grafica; la Home si rifà
  quando il dito si alza.
- Un tema è disegnato per il suo sfondo, e lì il vetro è esattamente quello del suo file. Sopra una foto, o quello sfondo
  scurito, copre di più: quanto basta perché scritte e accento si leggano, e non oltre (`clearOver` in `glass/Cover.kt`,
  pura, con test; la chiede `Settings.readable`, che sa se c'è una foto, con quanto è scuro e quanto è chiaro lo sfondo,
  `Backdrop.lights`). Il conto si fa quando cambiano tema o sfondo, mai a ogni fotogramma. Chi ha mosso "Trasparenza"
  decide lui; finché non la tocca, in Aspetto il cursore sta dove il vetro è davvero, e sotto c'è scritto perché.
- "Tutto in un file" (`Backup.kt`, Kotlin puro, con test; `ui/BackupCard.kt`): uno zip con `settings.json`, le foto che
  nomina e `search.json`, riletto tutto o niente (`docs/BACKUP.md`). Un campo nuovo delle impostazioni, della Home o
  delle scelte della ricerca ci va da solo. Il conto delle app aperte non ci va mai: la pagina "Ricerca" lo promette.
  Un'app è scritta col numero del profilo, che in un altro telefono o per un altro utente è diverso: quelle del profilo
  da cui viene la copia si cercano in quello in cui gira myGlass (`Here`, `Backup.home`), e chi non c'è non lascia buchi.
  `app/src/test/resources/settings/` ha quello che salvavano le versioni pubblicate, scritto dal loro codice con qualcosa
  di ogni cosa: i test lo rileggono intero, anche da una copia.
- Mai cambiare i modificatori del nodo che un dito sta trascinando: il gesto viene annullato.
- Uno scorrimento che aspetta (`scrollToItem`) un dito già giù lo rifiuta, e l'effetto che lo ha chiesto finisce lì per
  sempre: dove l'effetto deve restare si chiede e basta (`requestScrollToItem`), o si lancia a parte. Lo stesso per le
  pagine della Home (`requestScrollToPage`): e verso una pagina appena nata `animateScrollToPage` non si muove nemmeno.
- Android può tenere aperte due `MainActivity`: quella del tasto Home (task `home`) e quella dell'icona (task
  `standard`: myGlass aperta da un altro launcher, o da "Apri" dopo l'installazione), ognuna col suo `HomeState`.
  Quello che deve valere per tutte e due sta nelle impostazioni (`welcome` e `ready` in `Settings`), mai in una
  delle due.
- myGlass è nell'elenco delle app e nella ricerca, come le altre. La sua icona (elenco, Home, dock, tocco di un
  widget) non si avvia come un'altra app, che sarebbe una seconda `MainActivity` in un task suo: apre Aspetto nella
  Home dove è stata toccata (`Apps.launch`, `apps/Itself.kt`). Vale nel profilo in cui gira myGlass: in un altro
  profilo è un'altra installazione, con le sue impostazioni, e si apre come le altre app. La prima Home non la mette
  da sola tra le sue app.
- Da Android 16 una Home senza i permessi di sistema non sceglie l'animazione con cui si apre un'app: quella chiesta
  con `ActivityOptions` vale per un'activity che si apre dentro un task; un'app che parte dalla Home è un task, e a
  un task Android la dà solo con `START_TASKS_FROM_RECENTS` (`shouldApplyAnimOptionsToTask` in `Transition.java`:
  letto nel sorgente di Android 16 e 17, non visto su un telefono). Lì l'apertura di un'app la può muovere solo
  quello che la Home disegna da sé.
- Limiti di Android senza root: la forma della tendina, delle notifiche, delle Impostazioni e delle altre app
  non si cambia; il passaggio chiaro/scuro di sistema lo fa solo l'utente.
- Se un aggiornamento arriva mentre myGlass è sullo schermo, Android 17 può riavviarla dall'APK che non c'è più e poi
  chiedere di nuovo quale Home usare (nell'emulatore una volta su otto, mai con la 15): cade prima del suo codice, che non
  può farci niente. Con Obtainium davanti c'è Obtainium; per questo la Preview aggiorna con le Impostazioni aperte.
- Aprendo un'app myGlass chiede ad Android di farla uscire dal rettangolo della sua icona, non dell'intera cella
  (`home/IconBox.kt`, `ActivityOptions.makeClipRevealAnimation` in `Apps.launch`; non dal tasto Vai della ricerca
  né dalle azioni rapide del menu). Android 13, 14 e 15 la fanno entrare intera, da più in basso e mezza
  trasparente, senza il ritaglio sull'icona (visto nell'emulatore con la 15, `apps-open-home-1.png`; letto nel
  sorgente per le altre due); da Android 16 la richiesta non vale per un'app (vedi sopra), che si apre come ha
  sempre fatto.

- Widget delle altre app: myGlass è un `AppWidgetHost`, come ogni Home e senza permessi in più. `guest/Guests.kt` è
  il solo punto che parla con Android di loro. Un host per processo, anche con due `MainActivity`, e una vista sola
  per ogni widget, che va alla Home tornata sullo schermo; Android manda gli aggiornamenti solo mentre una Home è in
  vista (`GuestsOnScreen`), e una Home senza questi widget non crea niente di tutto questo.
  - Nelle impostazioni un `Tile` ha `guest`: l'id che Android ha dato al widget, il provider e il profilo. L'id vale
    finché Android lo conferma (`Guests.check`, all'avvio e quando una Home torna in vista). Se Android non ce l'ha
    più (app reinstallata, backup su un altro telefono) il riquadro resta al suo posto col nome dell'app e "Tocca per
    rimetterlo"; se ne va, come le icone, solo se nessuna app offre più quel widget. Un profilo ancora chiuso non
    conta come perso. Gli id che nessun riquadro usa tornano ad Android (`leftover`).
  - Aggiungere: la pagina Widget ha in alto "Di myGlass" e "Dalle tue app" (`guest/Offers.kt`). La prima volta
    Android chiede se myGlass può mostrare i widget delle altre app (`ACTION_APPWIDGET_BIND`; con "consenti sempre"
    non lo chiede più), poi il widget apre le sue impostazioni, se ne ha. Rifiutato o annullato: l'id torna ad
    Android e sulla Home non resta niente.
  - Nell'elenco ogni widget ha la sua anteprima. Un widget fatto per stare su uno sfondo è disegnato in bianco senza
    niente dietro, e sul pannello di un tema chiaro (Carta più di tutti) non si vedrebbe: un'anteprima quasi tutta
    trasparente e del tono dei pannelli sta su un fondo del colore del testo (`Tone` in `guest/Guest.kt`, pura, con
    test; il tono si legge da una copia piccola dell'immagine o del widget impaginato, `Preview`).
  - Sulla Home un widget così ha dietro un vetro del tema solo dove si perderebbe: scritte bianche su uno sfondo chiaro
    sotto di lui, nere su uno scuro (`Tone.lostOver` e `backing` in `guest/Guest.kt`, `paneBehind` in
    `home/GuestTile.kt`). Dei due colori del tema, quello del vetro e quello delle scritte, il pannello prende quello su
    cui il widget si legge (un vetro fumé anche in un tema chiaro), e lì copre lo sfondo più degli altri pannelli; messo
    a mano dove il widget si legge già è come gli altri. Il tono si legge dai contorni (`Tone.lines`): un'icona copre
    più delle scritte accanto, ma sono le scritte da leggere. Il widget si guarda appena è impaginato e poi sempre più
    di rado, mai a ogni aggiornamento (`Looks`): un orologio, che cambia ogni minuto, non più di una volta ogni 2; uno
    rimasto fermo più a lungo torna come nuovo. Col vetro il widget ha 8 dp in meno per lato e ne riempie di più: per
    questo chi lo ha lo tiene più a lungo (`STILL_BARE`), se no andrebbe e verrebbe. Dal menu del riquadro si mette o si
    toglie; nei dati (`Guest.panel`) le scelte sono tre, e quella uguale a ciò che la Home fa da sola torna `Auto`, così
    una scelta fatta con un tema non resta d'intralcio con un altro.
  - La vista di un widget si rifà quando Android rifà `MainActivity` senza chiudere il processo (`Guests.show`: un altro
    `owner`), e nella stessa Home quando cambia quello da cui il widget prende l'aspetto: i colori del telefono, chiaro o
    scuro, la lingua (un altro `stamp`). L'id resta quello, e Android non chiede niente.
  - Tocchi (`guestGestures` in `home/Gestures.kt`): la vista di Android sta dentro un nodo di Compose che guarda
    passare i tocchi prima di lei. Un tocco è del widget. Tenuto premuto è del riquadro, come per ogni riquadro
    (menu, trascinamento), e il widget riceve un annullamento: non vede mai un tocco lungo. Uno scorrimento di lato
    lo prende il pager. Uno verso l'alto apre l'elenco delle app, tranne quando parte su qualcosa che dentro il widget
    scorre: `GuestView` lo dice alla Home con l'ora del tocco (`HomeState.guestScroll`) e `verticalDrags` lo lascia
    stare. Mentre la Home è in modifica il widget non riceve tocchi.
  - `verticalDrags` guarda ogni tocco sulla Home prima del pager e dei riquadri, e se lo tiene appena va più in su o in
    giù che di lato: un colpo veloce Android può raccontarlo tutto in una volta, e il pager lo prenderebbe per sé per
    pochi punti di lato.
  - Misura: dal menu del riquadro ("Ridimensiona"), o toccandolo in modifica, una scheda con più e meno, una cella
    alla volta e dentro i limiti che il widget dichiara (`Wants`). A ogni cambio il widget sa quanto è grande
    (`OPTION_APPWIDGET_SIZES`).
  - Quello che un widget di un'altra app può rompere (un layout che non si apre, un'eccezione mentre si misura o si
    disegna) si ferma in `GuestView`: al suo posto una scritta, e una riga nel log.
  - Angoli: la vista del widget è ritagliata con la curva dei riquadri del tema (`Squircle` in `GuestBox`). Un
    widget che si disegna con un margine suo dentro la vista, come quelli vecchi di Android (8 dp), non arriva alla
    curva e resta coi suoi angoli: così anche nel launcher di serie.
- Ricerca (`search/`; la pagina "Ricerca", dal tasto accanto al campo e da Aspetto, è `ui/SearchScreen.kt`): il campo
  sopra l'elenco delle app trova app, azioni dentro le app, pagine delle Impostazioni, conti e misure, contatti, file,
  app da scaricare, e per il resto apre web e negozi. Quello che si scrive non va nel log, non si salva, alla tastiera si
  chiede di non impararlo, ed esce dal telefono solo aprendo un risultato in un'altra app, con un tocco o col tasto Vai.
  - Una lettera ha due tempi. `Search.now` risponde nello stesso fotogramma: conti, app, azioni, pagine.
    `Search.slow` (contatti, file, app da scaricare) lavora su altri thread, si ferma alla lettera dopo, e quello che
    trova va sotto quello che c'è già (`gather` e `then` in `Groups.kt`): niente si sposta sotto il dito. L'ordine è
    quello di `Group`. Lo è anche per il tasto Vai, che apre il risultato evidenziato: se subito non c'è niente aspetta
    che abbiano risposto tutti (`firstOf` e `Go`), o al nome di un contatto risponderebbe la riga del web, che c'è
    sempre. `SearchSpeedTest` guarda quanto ci mette una lettera.
  - Le parole si confrontano in `Names.kt` e `Find.kt` (pure, con test come tutto quello che non parla con Android):
    l'inizio di ogni parola, senza accenti né segni. Solo tra le app del telefono, che sono poche, si indovina anche
    (`guess`): iniziali, pezzi di parola, un errore da quattro lettere. In un elenco lungo (pagine, azioni, contatti,
    app da scaricare) qualcosa somiglia sempre a quello che si scrive, e niente è meglio di un risultato a caso: tutte
    le parole nella stessa riga, un errore solo in una parola intera da cinque lettere in su, e le parolette ("di",
    "per", "the") non contano. Un errore si cerca sempre e solo se senza non si trova niente.
  - Un'app si trova anche col nome inglese, con quello che fa (`AppKind`) e, se è una di quelle di F-Droid, con quello che
    ne dice l'elenco (`installed` in `Listed.kt`): "password" trova KeePassDX. Una pagina delle Impostazioni si trova con
    le parole delle due lingue (`PhonePage`), e solo se il telefono ce l'ha. Le pagine di Android si aprono da sole
    (`alone`): sopra una lasciata aperta lì, Indietro porterebbe a quella e non alla ricerca.
  - Tre app di F-Droid su quattro si descrivono solo in inglese. `Meanings.kt` ha le parole italiane con cui si cerca
    un'app e cosa vogliono dire: "bici" trova chi dice "bicycle", solo a parola intera. Una parola che manca è una riga lì.
  - Le app aperte di più vengono prima. Il conto è in `no_backup/opened.json` (`apps/Opened.kt`), fuori da
    `settings.json` e dai backup; dove cercare è in `files/search.json`, che va anche in "Tutto in un file".
  - File e contatti sono spenti finché qualcuno non li accende, dalla pagina "Ricerca" o dall'ultima riga dei risultati;
    allora Android chiede (`MANAGE_EXTERNAL_STORAGE`, sulla sua pagina, e `READ_CONTACTS`), e tornando indietro la
    ricerca è com'era. Senza permesso la fonte non c'è, e basta: quando Android lo toglie chiude myGlass, che riparte
    senza. Un APK apre la sua cartella: installarlo vorrebbe un altro permesso.
  - Le app da scaricare sono in `assets/fdroid.tsv` (tutte quelle di F-Droid, 5140 il 23 dicembre 2026, 251 KB
    nell'APK), fatto da `tools/fdroid/make_list.py` con l'indice di F-Droid. **Si rifà prima di ogni versione**: si
    lancia a mano il workflow **F-Droid list**, si guarda sul ramo `ci/fdroid-list` cosa è cambiato, e si copia da lì in
    `app/src/main/assets/` (`git fetch origin ci/fdroid-list && git show FETCH_HEAD:fdroid.tsv > …`). Se manca o è
    rovinato non ci sono app da scaricare, o ce ne sono meno, e il resto si trova come sempre.
    L'ordine dell'elenco è quanto un'app è conosciuta, per quello che l'indice lascia capire (`known`: gli anni, una
    pagina per i traduttori, un sito…; i download lì non ci sono). La ricerca parte da quel posto, e chi è trovato peggio
    scende (`down` in `Listed.kt`): un'app che conoscono tutti passa davanti a una parola nel nome di un'altra.
  - Un negozio ha una riga solo se porta davvero a qualcosa (`Stores.kt`, dai loro sorgenti): il nuovo F-Droid apre la
    ricerca vuota, e le parole vanno negli appunti; Aurora Store apre solo la pagina di un'app; quello di GrapheneOS,
    Obtainium e Accrescent niente. Nell'emulatore non ce n'è nessuno.

## Prossimi passi

Il lavoro in corso, coi compiti pronti per gli agenti, è in `.claude/STATO.md`.

Numeretti delle notifiche; i widget che un'app chiede di mettere sulla Home da sé (`LauncherApps.PinItemRequest`).

Difetti noti:
- Ripristinando un backup su un telefono nuovo, le icone delle app non ancora reinstallate spariscono dalla Home
  dopo 2 secondi (`MainActivity.kt`). "Tutto in un file" dice prima quante sono.
- Una foto tolta dallo sfondo o da un widget resta nella cartella dell'app (`files/photos`).
- Con due icone dello stesso pacchetto, un cambio di icona può far seguire quella sbagliata (`apps/Follow.kt`).

## Build

- Gradle 9.3.1 (wrapper), AGP 9.1.1, Kotlin 2.4.0, compileSdk/targetSdk 37, minSdk 33, Java 21.
- La sessione cloud di Claude non raggiunge il Maven di Google: si compila con GitHub Actions.
  - **Build** a ogni push (non su `ci/**` né su `design/**`). Su `main` compila anche la release, R8 compreso (circa 2
    minuti in più), ed è la sola corsa che scrive la cache di Gradle: le altre la leggono, e lì trovano tutto quello che
    serve anche a una release.
  - Se una libreria non arriva (429, 5xx, tempo scaduto, connessione chiusa) `.github/build.sh` riprova dopo 20 secondi e
    dopo altri 60, l'ultima volta chiedendo prima alla copia di Maven Central di Google: sta lì e non in
    `settings.gradle.kts` perché F-Droid accetta solo i repository che conosce. Un errore del codice o di un test è
    rosso subito. `build.log` ha una riga (`===`) per ogni tentativo.
  - **Preview** su `design/**` o a mano: emulatore, una foto di ogni schermata in ogni tema, tutto insieme all'APK
    sul ramo dei risultati di quel ramo (`git fetch origin ci/preview-main`). Lo script è `.github/preview.sh`. Prima
    di ogni foto l'orologio dell'emulatore torna alle 09:41 (in `log.txt` le ore vanno quindi avanti e indietro) e la
    barra di stato è quella finta di Android (demo mode), sempre uguale: tra due corse cambia solo quello che è
    cambiato in myGlass, e dove si fermano uno scorrimento o un pezzo trascinato. `dragged.txt` c'è solo se l'icona
    trascinata sulla Home non si è mossa al primo tentativo.
  - Si lancia con `gh api -X POST repos/SirioNero/myGlass/actions/workflows/preview.yml/dispatches -f ref=<ramo>`; per
    i controlli sull'APK della release si aggiunge `-f 'inputs[variant]=release'`, e per un gruppo solo anche
    `-f 'inputs[only]=guests'` (più di uno: `'inputs[only]=start phone'`; senza `only`, tutti). Nel debug `only` è
    `library` (l'elenco delle app, la ricerca, il cambio di pagina, anche a metà strada sotto un dito fermo, e la pagina
    Misure), `look` (le scelte di Aspetto sotto Carta, Scuro e Ambra, con le foto che disegna `.github/photo.py`; la forma
    scelta per le icone anche nella ricerca; "Regola" coi caratteri e lo schermo più grandi che ci siano) o `themes`
    (Home, elenco e Aspetto di ogni tema): solo quelle foto. Un nome che non c'è ferma la corsa subito, e dice quali ci
    sono.
  - Una Preview per ramo: una nuova ferma solo quella in corso dello stesso ramo. I risultati vanno su
    `ci/preview-<ramo>`, riscritto a ogni corsa, anche da quella di un gruppo solo; nel nome del ramo ogni carattere
    che non è lettera, cifra, punto o trattino diventa `-` (`feature/app-widgets` → `ci/preview-feature-app-widgets`).
    Il messaggio del commit dice quale codice è stato provato, e quale `only`. Il vecchio `ci/preview` non si usa più.
    Un ramo di lavoro chiamato `ci/preview-x` verrebbe riscritto dalla Preview del ramo `x`.
  - Tre lavori: `build` compila l'APK, una volta sola; un emulatore per ogni gruppo di controlli, tutti insieme, lo
    installa senza Gradle e solo se lo SHA-256 è quello di `build` (le foto di debug sono un gruppo solo); `publish`,
    il solo che scrive nel repository, mette tutto in un commit. Un gruppo che fallisce o si ferma non ferma gli altri
    e la corsa finisce in rosso, coi risultati di tutti. Senza APK si pubblica solo `build.log`.
  - Finito lo script, la Preview chiude l'emulatore da sé, a forza se resta (una volta ha risposto "bye bye" ed è
    rimasto: la corsa non finiva più). Rete di sicurezza: il passo dell'emulatore si ferma dopo 35 minuti nella
    release e 45 nel debug, sotto i 45 e i 60 del job, e quello che c'è viene pubblicato. Il colore lo decide lo
    script: rossa se fallisce o non arriva in fondo, verde se passa.
  - Con `variant: release` la Preview prova invece l'APK della release (R8, chiave usa e getta) con
    `.github/preview-release.py`, toccando quello che c'è scritto sullo schermo come farebbe una persona. Esiti in
    `checks.txt`: `ok`, `FAIL` (la corsa finisce in rosso), `not seen` (l'emulatore non ci è arrivato: non dice
    niente dell'app). Dopo ogni controllo una foto, e si guarda che myGlass sia ancora lo stesso processo, senza crash
    né blocchi. I controlli, per gruppo (`STEPS`), ognuno su un emulatore suo dove myGlass è appena installata:
    - `start`: `install`, `first-run`, `first-run-home` (Aspetto della prima volta c'è in ogni Home che Android apre,
      finché non lo si chiude; e per un'altra barra di navigazione Android non rifà la Home), `search-themes` (foto dei
      risultati della ricerca e della sua pagina con un tema chiaro, uno scuro e Carta: sta qui perché qui c'è posto),
      `added-widget` e `added-icon` (con la pagina in vista piena, scritta a mano in `settings.json`, un widget dalla
      pagina Widget e un'app dall'elenco vanno nella pagina dopo, e la Home ci va da sola; qui per lo stesso motivo).
    - `home`: `own-entry` e `own-entry-home` (myGlass è tra le app; la sua icona, nell'elenco e sulla Home, apre
      Aspetto senza un'altra `MainActivity`), `theme-light`, `theme-dark`, `theme-monokai`, `widget-ready`,
      `widget-made`, `restart`, `update`, `widget-edge`, `theme-import`, `theme-delete`, `licenses`, `measures` (la pagina
      Misure registra mentre l'elenco delle app si apre e se ne va: la Home non si ricompone e non nasce nessuno shader).
    - `memory`, la memoria delle immagini (vedi sopra). A ogni tappa `dumpsys gfxinfo` dice quanti MB myGlass ha sulla
      scheda grafica, di che tipo, quanti non servono a nessuno ("to spare": Android li toglie quando gli pare) e quali
      superfici ha: una riga per tappa in `memory.txt`, e tutto quello che è stato detto in `memory-<tappa>.txt`.
      Nell'emulatore la scheda grafica non c'è, e `dumpsys meminfo` alla voce Graphics dà 0. I tetti sono scritti sopra
      quei controlli (`TOUR`, `HELD`, `AWAY`, `USED`, `LEFT`, `GROWN`), in MB per lo schermo dell'emulatore: quello
      trovato il 24 dicembre 2026 e fino a un quinto in più. In dodici corse, sette con Android 15 e cinque con
      la 17, una tappa in cui niente si muove cambia di meno di 2 MB, e una presa con una pagina a metà strada di meno
      di 4: un'immagine grande quanto lo schermo, che è quello che i tetti devono trovare, sono 9,9.
      `memory-tour` (la Home appena partita, l'elenco delle app, Aspetto, "Regola", la pagina Misure e di nuovo la Home;
      poi ancora Aspetto con le animazioni accese, quando una pagina è a metà strada, con tre foto del passaggio da
      guardare, `memory-look-moving-1…3.png` e `memory-back-moving-1…3.png`: mai più di 34 MB, erano 51, e tornati sulla
      Home non più di 17 ancora in uso. In "Regola" l'immagine sotto le dita sta solo sulla scheda grafica: Android 17
      la conta con le altre, e lì sono 34 MB, Android 15 la dà a parte, e sono 24; il controllo la toglie dal conto e la
      guarda da sola, mai più grande dello schermo. E della pagina Misure legge la riga dello sfondo, che deve dire le
      immagini che la Home tiene: `memory-measures.png`), `memory-folder` e `memory-guest` (con le cartelle, una aperta,
      e con un widget di un'altra app: solo numeri), `memory-wallpaper` (myGlass anche come sfondo del telefono: con
      un'altra app davanti niente di suo disegna più sulla scheda grafica e lì restano meno di 20 MB, erano 51; e dietro
      il blocco schermo lo sfondo c'è ancora, `memory-wallpaper-lock.png`: lo si guarda sotto l'orologio, che senza
      notifiche è grande mezzo schermo, e dove lo si guardava prima cambiava la misura con le sue cifre. Tre foto prese
      mentre lo schermo si accende, `memory-wallpaper-lock-wake-1…3.png`, sono solo da guardare: uno sfondo che
      arrivasse dopo il blocco schermo si vedrebbe lì, con l'orologio sul niente. E anche qui, dove Android non dice a
      myGlass che non si vede più, le icone di un tema provato e lasciato se ne vanno con un'altra app davanti: 48 e
      30, e senza `onStop` 48 e 48).
    - `memory-long`, che con quelli sopra passerebbe i 12 minuti: `memory-use` (cinque giri di una persona sulla Home:
      l'elenco, le pagine, una cartella, un altro tema; dopo il quinto non più di 40 MB, erano 56. E quello che un giro
      lascia, che un giorno di giri ammucchia: di quello che è ancora in uso, cioè tutto meno il "to spare", non più di
      0,5 MB oltre il primo giro, dove due corse sono uguali entro 0,1; e di tutto non più di 1,2 oltre il secondo,
      perché il "to spare" va e viene di 0,6, una texture, e dopo il primo giro di più. Con l'ombra delle icone sfocata
      a ogni grandezza erano 2,5, 2,8 e 1,6 del primo conto e 2,0, 2,0 e 1,1 del secondo: l'ultima di quelle corse, col
      confronto di prima, il quinto giro contro il primo e 1,5 al più, passava), `memory-away` (con un'altra app
      davanti non più di 20 MB; e le icone di un tema provato e lasciato, disegnate in un altro modo, se ne vanno: lo
      dice myGlass stessa, riga `myGlass keeps` di `dumpsys activity`), `memory-photo` (una foto di 1600 × 1200 in un
      widget scritto a mano in `settings.json` si vede, ed è tenuta grande quanto si disegna e non intera),
      `memory-theme` (un altro tema scelto in Aspetto, aperto dall'icona di myGlass con la Home com'è: dello sfondo del
      tema lasciato non resta niente, e `myGlass keeps` dice ancora 2 immagini di sfondo. Senza `Backdrop.free` erano 4,
      e `memory-away`, che viene dopo un giro con un altro tema, trovava 26,5 MB e non 16,6 in cinque delle otto corse
      fatte fin lì), `memory-second` (la Home dell'icona, poi il tasto Home: Android finisce la prima, e del suo sfondo
      myGlass non tiene niente, né un'immagine né un MB in più; quello che aveva sulla scheda grafica resta lì "to
      spare"), `memory-follow` ("Segui il telefono" con Chiaro di giorno e Monokai di notte, scritto a mano in
      `settings.json`: Android va scuro e torna chiaro, `cmd uimode night`, e con un'altra app davanti le icone dei due
      temi ci sono ancora tutte). Gli ultimi due sono stati visti cadere una volta, su un ramo di prova: con uno sfondo
      tenuto apposta `memory-second` dice 4 immagini e 20,1 MB dove erano 2 e 10,0, e col codice di prima
      `memory-follow` 43 icone dove erano 45 (per due sole: quelle tolte ma ancora disegnate restano vive, e la riga
      `myGlass keeps` conta le immagini vive). `memory` dura da 8 a 10 minuti e `memory-long` da 9 a 11. In una corsa
      con tutti e due `memory.txt` è uno solo: prima le righe di `memory`, poi quelle di `memory-long`.
    - `guests`: `host-add` (un widget dell'orologio dell'emulatore dalla pagina Widget alla Home, passando per la
      domanda di Android; sotto il tema Carta, messo da `settings.json`: la foto `host-offers.png` è l'elenco dei
      widget lì, dove quelli disegnati in bianco si vedono solo sul loro fondo), `host-glass` (ancora sotto Carta: dietro
      quel widget, che è bianco, c'è un vetro scuro da solo; il menu lo toglie, un force-stop non lo riporta, il menu
      lo rimette), `host-restart` (c'è ancora, con
      quello che mostra, dopo un aggiornamento, che chiude anche il processo; qui torna il tema di prima),
      `host-resize`, `host-hold` (tenuto premuto ha il menu di ogni riquadro; tolto, l'id torna ad Android:
      `dumpsys appwidget`), `host-gone` (un widget che Android non ha più, scritto a mano in `settings.json`, aspetta
      nel suo riquadro e un tocco lo rimette; quello di un'app che non c'è se ne va), `host-touch` (uno scorrimento
      che parte sul widget gira pagina o apre l'elenco delle app; un tocco è del widget), `host-scroll` (il widget
      con l'elenco delle conversazioni dei Messaggi dell'emulatore, a cui lo script fa arrivare dodici SMS con
      `adb emu sms send`: la lista dentro il widget scorre sotto il dito e l'elenco delle app resta chiuso, e di lato
      uno scorrimento che parte sulla lista gira pagina; se non passa, `host-scroll-log.txt` ha quello che Android ha
      scritto di Messaggi e dei widget), `apps-open` (un'altra app si apre dal dock, dalla Home e dall'elenco).
    - `look`, che comincia con un widget di un'altra app sulla Home: `look-shape` (una forma scelta per le icone le
      taglia sulla Home, anche dopo un force-stop: si confrontano i quattro angoli di una), `look-wallpaper` (una foto
      dietro a tutti i temi, ingrandita, spostata e scurita col dito in "Regola"; sopra di lei il vetro del tema chiaro
      è chiaro abbastanza per le sue scritte), `look-search` (la pagina "Ricerca" si apre anche da Aspetto; contatti e
      file accesi e poi negati ad Android restano spenti, e la pagina dice perché), `look-copy` (tutto in un file, e
      niente di più; poi un altro tema, un'altra Home e la foto cancellata: un file a metà non cambia niente, quello
      intero riporta tutto com'era, anche dove cercare, senza domande di Android, e il widget dell'altra app è ancora
      quello che Android ha), `look-moved` (la stessa copia come l'avrebbe fatta un altro utente del telefono, con due app
      che qui non ci sono, rimessa dalla pagina della prima volta: le icone trovano le loro app, la domanda dice quante ne
      mancano, il widget aspetta un tocco, e la pagina resta aperta a dire com'è andata, anche quando il tema della
      copia è arrivato).
    - `search`, la ricerca nel campo sopra l'elenco delle app: `search-typo` (un'app con una lettera sbagliata, aperta
      col tasto Vai; resta contata tra le aperte), `search-page` (una pagina delle Impostazioni), `search-sum` (un
      conto, che un tocco copia), `search-web`, `search-downloads` (un'app di F-Droid; senza negozi si apre il browser),
      `search-top` (un gruppo che arriva dopo, sopra gli altri, si vede anche con la tastiera, e non finisce dietro il
      campo), `search-people` e `search-files` (dalla riga in fondo ai risultati alla domanda di Android; poi un
      contatto e un file che si aprono, e la cartella del file; col tasto Vai si apre anche una foto in una cartella con
      `.nomedia`, come quelle mandate in una chat, che per Android è un file e non un'immagine), `search-options` (una
      fonte spenta e riaccesa dalla pagina "Ricerca"), `search-taken-back` (Android toglie i due permessi mentre quello
      che hanno trovato è sullo schermo, e per farlo chiude myGlass: è di nuovo lì, trova il resto, e propone ancora
      quelle due fonti), `search-most` (le quattro app più usate ci sono solo per chi apre l'elenco per cercare).
    - `phone`, che comincia con un widget di un'altra app sulla Home: `system-colours` (lo sfondo di myGlass impostato
      dalla scheda di Aspetto, poi un tema, un accento e una foto: cosa riceve Android e cosa ne dice la scheda; per
      nessuno di quei colori Android rifà la Home), `system-colours-restart` (il processo chiuso e riavviato
      con un altro tema già scritto in `settings.json`, come dopo un aggiornamento: Android riceve i colori di quel
      tema, e riletti come all'avvio del telefono cominciano ancora dallo stesso; con Android 15, che li chiede sempre,
      per il motore che li dice da sé è solo una guardia), `host-relaunch` (i colori del telefono cambiano mentre quel
      widget è sullo schermo: la Home resta quella, sulla stessa pagina, e il widget è ancora lui, stesso id, disegnato
      di nuovo coi colori nuovi).
    - `folders`, le cartelle: `folder-born` (un'app portata su un'altra, non proprio al centro, e lasciata lì: una cartella al
      posto della seconda, col nome giusto; foto della lastra sotto un dito fermo, di quando se ne va e di quando torna),
      `folder-open` (si apre; Indietro, il tasto Home e un tocco fuori la chiudono; un'app si apre da dentro, e al ritorno è
      chiusa), `folder-fill` (un'altra app ci entra, in fondo), `folder-name` (il nome scritto resta dopo un force-stop),
      `folder-dock` (nasce anche nel dock pieno, e si apre lì), `folder-out` (un'app portata fuori col dito resta dove la si
      lascia; un'altra tolta dal suo menu, e quella rimasta sola è di nuovo un'icona al posto della cartella),
      `folder-menu` (chiede prima di andarsene con quello che ha dentro; separata, ogni app ha la sua cella), `folder-large`
      (una grande: un tocco su una delle sue icone apre quell'app, uno sull'ultimo posto la cartella; dal menu torna piccola
      e di nuovo grande, allo stesso posto).
    - `folders-seen`, che in un gruppo solo con quelli sopra non ci starebbero: `folder-moves` (la pagina Misure registra
      mentre una si apre e si chiude: la Home sotto non si ricompone e non nasce nessuno shader; poi foto a metà strada, con
      Android venti volte più lento), `folder-themes` (foto di cartelle chiuse, aperte, mentre nascono e di una grande, sotto
      Chiaro, Scuro, Carta e Monokai, e con le icone di vetro rotonde).
    - `published`, che non comincia da myGlass appena installata ma dalla versione pubblicata: l'APK dell'ultima
      Release, a cui `build` cambia solo la firma (la stessa chiave usa e getta), usato come da una persona, con due
      pagine di Home, ogni scelta diversa da quella di partenza, una cartella e un widget di un'altra app (se quella
      versione li conosce: dalla 0.4.0 e dalla 0.2.0) e lo sfondo di myGlass. Poi la build nuova ci va sopra, come con
      Obtainium: `published-home` (dal tasto Home e dall'icona si apre la Home, senza niente della prima volta, e sulle due
      pagine le stesse cose sono agli stessi posti: `published-before-*.png` e `published-after-*.png`, da guardare una
      accanto all'altra), `published-settings` (tutto quello che c'era in `settings.json` c'è ancora con gli stessi
      valori, e niente è finito in `settings.unreadable.json`), `published-wallpaper` (lo sfondo è ancora quello di
      myGlass e la tavolozza del telefono viene dallo stesso colore), `published-new` (la pagina Widget si apre su
      "Dalle tue app").
  - Nei risultati della release `checks.txt`, `crash.txt` (vuoto se myGlass non è mai caduta) e `timings.txt` sono di
    tutti i gruppi, con le foto accanto. Nella cartella di ogni gruppo ci sono i file che ogni emulatore ha per sé:
    `log.txt`, quello che Android ha scritto di myGlass; `crash-others.txt`, quello che è caduto e non è myGlass
    (un'app o uno strumento dell'emulatore: può essere il motivo di un `not seen`); `appwidget.txt`, quello che
    Android dice dei widget (`dumpsys appwidget`): quali offre ogni app, quali tiene per myGlass. `log-first-run.txt`
    ha ogni activity che parte, finisce o viene rifatta al primo avvio, e perché. Se va storto qualcosa prima dei
    controlli di un gruppo (l'installazione, il primo avvio) c'è una riga in più col nome del gruppo, e la foto
    `<gruppo>-not-ready.png`.
  - Quanto dura è in `timings.txt`: ogni controllo, ogni gruppo, tutta la corsa. Una corsa dura quanto il suo gruppo più
    lungo e altri 5 o 6 minuti, per preparare l'APK e l'emulatore. Il 24 dicembre 2026, con tutti i gruppi, da 15 a 16
    minuti: `search` e `look` fino a 11, `phone` e `home` fino a 9 e mezzo, `folders-seen` 9, `guests`, `start` e `folders`
    fino a 8, `published` 3 (4 se la versione pubblicata conosce i widget delle altre app). Uno dopo l'altro gli stessi
    controlli ne vorrebbero più di 60.
  - **Aggiungere un controllo**: in `timings.txt` si cerca un gruppo che abbia posto. Un gruppo è pensato per 12
    minuti al massimo (`ROOM`): se li passa la corsa avvisa, e dopo 20 (`LIMIT`) non comincia nessun altro suo
    controllo, e quelli rimasti sono `not seen`. Si scrive la funzione in `preview-release.py` (`raise Wrong` è
    `FAIL`, `raise Unseen` è `not seen`, il testo che restituisce va accanto all'esito), la sua riga in `STEPS` sotto
    quel gruppo e il suo nome qui sopra. Può contare su quello che i controlli prima di lui hanno lasciato in quel
    gruppo, mai su un altro gruppo. Se nessuno ha posto, una riga `group("nome", OPENED)` ne comincia uno nuovo
    (`OPENED`: myGlass aperta la prima volta e Aspetto chiuso; `A_GUEST`: un widget di un'altra app sulla Home):
    costa un emulatore, non tempo. Mentre ci si lavora si lancia solo quel gruppo; tutta la corsa una volta, alla
    fine.
  - **Un'impostazione nuova** va anche in `CHOSEN` di `preview-release.py`, con un valore diverso da quello di
    partenza, insieme alla novità che la porta: la versione pubblicata non la conosce ancora e la lascia (lo dice la
    riga di `published-home`), dalla Release dopo l'aggiornamento non la può perdere senza che si veda. Se una versione
    sposta o rinomina di proposito qualcosa in `settings.json`, `published-settings` è `FAIL` finché lo script non sa
    dov'è finito.
  - **Quando esce una Release** la versione da cui comincia `published` cambia da sola: si lancia quel gruppo su
    `main` (`only`: `published`) e si legge la riga di `published-home`, che dice da quale versione a quale e cosa la
    versione pubblicata non ha tenuto di quello che le è stato dato. Delle schermate della versione pubblicata lo script
    non sa niente: chiude col tasto Indietro quella della prima volta, scrive le scelte in `settings.json` e lascia che
    sia lei a riscriverlo, riconosce i riquadri dai nomi; lo sfondo lo imposta dalla schermata di Android. Se il gruppo è
    `not seen` il motivo dice dove si è fermato, prima dell'aggiornamento: se la versione pubblicata salva in un altro
    modo si correggono `CHOSEN` e `MADE`. È `not seen` anche su un ramo più vecchio della versione pubblicata (Android
    non torna indietro): ci si unisce `main`. Quella corsa su `main` lascia l'APK pubblicato nella cache di Actions, dove
    lo trovano tutti i rami: GitHub conta ogni download, e così le prove non ne aggiungono (la cache scade dopo 7 giorni
    senza corse).
  - Quando i controlli stavano tutti in un emulatore solo, dei widget delle altre app si è tolto per il tempo: il
    force-stop a parte (lo copre l'aggiornamento), le foto dei riquadri sotto Ambra e della scheda della misura sotto
    Carta, un riquadro che aspetta tolto col suo tasto in modifica. Provati nelle quattro corse del 23 dicembre 2026,
    prima di `system-colours`; ora il posto per rimetterli c'è.
  - Tre cose dell'emulatore (Android 15) da sapere. Quello che si scrive in un campo si manda una lettera per comando
    (`type_in`): quelle di un solo `input text` hanno tutte l'ora della prima, e Android butta quelle vecchie di 10
    secondi. E col cursore che lampeggia lo schermo non è mai fermo per `uiautomator`: prima di leggerlo un dito muove
    l'elenco, e la tastiera se ne va (`begin_to_scroll`). Il suo `grep -E` cade (SIGSEGV in `regexec`) quando il pattern
    ha un insieme tra parentesi quadre e una riga ha un byte non ASCII: nei pattern mandati all'emulatore niente
    `[...]` (`keep_log`). Il widget del suo Calendario cade da solo appena ha un evento da mostrare, in qualsiasi
    Home (un `Long` convertito a `Int` in `CalendarAppWidgetService`, visto nel log): non serve a provare niente.
  - Nell'emulatore le animazioni delle app sono spente (lo fa da sé l'azione che lo avvia): un movimento di Compose è
    già finito al suo primo fotogramma. Uno che lì si interrompe, e su un telefono non porta da nessuna parte, nella
    Preview arriva lo stesso: così `widget-ready` passava anche quando la Home non andava alla pagina del widget. Un
    controllo a cui questo importa le riaccende per il tempo di un tocco (`tap_moving`), e non di più: mentre la Home in
    modifica trema `uiautomator` non trova niente.
  - L'emulatore ha 4 core e 6 GB, tutto quello che ha il runner: con la metà le app di Android si bloccano e le loro
    finestre coprono le nostre. Disegna circa un fotogramma al secondo: gli scorrimenti di prova durano 1500 ms o
    più, e una foto si scatta quando due di fila sono uguali. Uno scorrimento che arriva in ritardo può passare per un
    dito fermo e spostare un riquadro: nel debug una pressione lunga vale due secondi (`long_press_timeout`), e
    `ui.py hold` ne tiene quattro.
  - Dalla 0.1.0 myGlass gira su un telefono vero. L'emulatore non giudica la fluidità né le animazioni: quelle, la
    luce che segue il telefono e la torcia si giudicano lì. Di un'app che si apre restano le foto
    `apps-open-*-1…5`, scattate con Android dieci volte più lento (`transition_animation_scale`): solo da guardare.
    L'emulatore ha Android 15, che un'app la apre in un altro modo da Android 16 e 17 (vedi sopra): quelle foto non
    dicono cosa si vede su un telefono di oggi. Dei widget delle altre app l'emulatore ha solo quelli delle app di
    Android: quelli di tutti i giorni (meteo, musica, note) si provano sul telefono.
- Il debug (`.dev`) si apre su una schermata precisa con
  `am start -n …/.MainActivity --es theme monokai --es screen look|licenses|measures|gallery|editor|edit`. Con
  `--ei graphics <MB>` la pagina Misure fa come se Android contasse quei MB di immagini, dove non ne conta
  (l'emulatore).
- Versione: solo `versionName` in `app/build.gradle.kts`, X.Y.Z con Y e Z fino a 99; `versionCode` si ricava da lei
  (1.2.3 = 10203).
- **Release** sui tag `v*` (tag = "v" + `versionName`): controlla versione e chiave, compila la release senza firma,
  la firma, la controlla e pubblica solo `myGlass.apk`, quello che prende Obtainium. Se la Release del tag c'è già
  (fatta dalla pagina di GitHub) ci mette l'APK, se no la crea. Lanciata a mano fa tutto tranne pubblicare: è la prova
  dei secret. I controlli sono in `.github/release.sh` (versione, chiave, certificato e `versionCode` della Release
  prima); ogni errore dice cosa fare.
- I job della Release sono quattro, ognuno su una macchina sua: `precheck` e `sign` hanno la chiave e non eseguono
  Gradle né leggono cache; `build` esegue Gradle senza secret; `publish` è il solo che scrive nel repository. Un APK
  passa da un job all'altro come artifact di un giorno, con lo SHA-256 come output del job: se non coincidono la corsa
  si ferma.
- **`[skip ci]` mai sul commit che si tagga**, in nessun punto del messaggio (vale anche per `[ci skip]`, `[no ci]`,
  `[skip actions]`, `[actions skip]`): GitHub non fa partire la Release e non lo dice. Si rimedia mettendo il tag su
  un commit senza quella scritta.
- Firma: la chiave, la stessa di myCar, arriva dai secret `KEYSTORE_BASE64`, `KEYSTORE_STORE_PASSWORD`,
  `KEYSTORE_KEY_ALIAS`, `KEYSTORE_KEY_PASSWORD`; la usa `apksigner` dopo la build, Gradle non la vede.
  `keystore.properties` serve solo a chi compila a casa. Cambiare chiave vuol dire che chi ha già l'app non può più
  aggiornarla.
- Le build `.dev` hanno la chiave di debug tenuta nella cache di Actions (`~/.android/debug.keystore`). AGP la creava in
  `~/.config/.android`, perché sui runner c'è `XDG_CONFIG_HOME`: ora l'azione `apk` fissa `ANDROID_USER_HOME`. La cache è
  di un ramo o di `main`, e scade dopo 7 giorni senza corse: allora la build nuova non si installa sopra la vecchia.
  Il repository è pubblico: quella chiave è di tutti.
- Le azioni di GitHub si fissano allo SHA del commit, con la versione in un commento.
- In `.claude/agents/` ci sono gli agenti (sviluppo, prove, rilascio, revisione); il coordinatore si avvia con
  `claude --agent coordinatore`.
- Sfondi: `python3 tools/wallpapers/make_wallpapers.py` (serve `skia-python`) li ridisegna tutti, da `bands.sksl`
  (Chiaro, Scuro, Monokai) e da `sheets.sksl` (Ambra, Duna, Laguna, Carta, Alba, Velluto): quelli che ci sono già
  escono identici byte per byte. Un tema nuovo: `docs/THEMES.md`; `BuiltInThemesTest` controlla ogni file di
  `assets/themes`, e la Preview fotografa da sola Home, elenco delle app e Aspetto di ogni tema dopo i primi tre
  (`only: themes` fa solo quelle foto), poi quello che dà al telefono: blocco schermo, impostazioni rapide,
  Impostazioni. Android del primo colore `system` tiene solo la tonalità e la schiarisce: arancione, rosso e rosa
  lì si somigliano, e si vede solo in quelle foto (`system-quick-<id>.png`).
- Caratteri: Inter (OFL, `licenses/Inter-OFL.txt`), ridotti a latino, greco e cirillico con `pyftsubset`.
