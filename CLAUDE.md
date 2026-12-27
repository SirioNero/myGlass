# CLAUDE.md — myGlass

myGlass porta su GrapheneOS temi di vetro (linee pulite, rilievi, trasparenze), una schermata Home e un
creatore di widget. Obiettivo dell'utente: avvicinare GrapheneOS alla linea di iOS, con più stile.

Rispondi sempre in **italiano**. Codice, commenti e commit in inglese.

## Regole

- Niente root, niente ADB, niente Shizuku: solo quello che Android offre a qualunque app. È la condizione
  per stare bene su GrapheneOS.
- Il permesso `INTERNET` solo per i risultati del web chiesti con un tocco (decisione dell'utente, 26 dicembre 2026): li
  chiede un file solo, `search/Web.kt`, e `NetworkTest` guarda che nessun'altra parte di myGlass usi la rete (vedi
  "Ricerca"). Niente Google Play Services, niente librerie proprietarie (F-Droid).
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
- `notices/` le notifiche delle altre app, per chi le vuole: chi le ascolta, e quello che se ne tiene (`Note.kt` e
  `Written.kt` sono Kotlin puro, con test; vedi "Ricerca").
- Il vetro: `assets/shaders/glass.agsl`. La Home disegna lei lo sfondo, perché Android non lascia leggere i
  pixel dietro un'app; così un pannello costa solo qualche lettura di texture. Un pannello è una lastra sottile:
  il corpo uguale da un lato all'altro, e solo lungo il bordo una lente stretta e un filo di luce di 0,7 dp, pieno
  dove il bordo guarda la luce (`rim`) e tutto intorno quanto dice `outline`; l'ombra è larga e leggera, e un vetro
  che non ne ha (`shade` 0) si disegna nel suo rettangolo. `relief` dice quanta parte dello smusso del pannello
  c'è: tre decimi a 0, tutto da 0,75 (`GlassLook.DEEP`, `cutOf` in `glass/Cut.kt`); i temi di myGlass stanno tra 0
  e 0,30, e il cursore Rilievo ne aggiunge fino a 1,2: in fondo c'è di nuovo un rilievo. Dentro un vetro
  niente è un vetro: né un bottone, né un'icona di vetro, né una cartella nel dock (`LocalUnder`, più sotto). In AGSL
  `pow` di un numero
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
  Quale delle due è fuori lo dice `Sheet.focus`: vero per la ricerca sola, che è "in focus" (toccando "Cerca" o tirando
  giù), falso per l'elenco. Lo decide la porta da cui si entra, e resta così finché non è chiuso; cambia sotto il dito,
  quindi si legge solo dove si piazza e si disegna.
  Una schermata sopra la Home viene e va intera (`AnimatedContent` in `MainActivity`, `using null`): da solo Compose la
  farebbe crescere dall'angolo in alto a sinistra, tagliata a destra e in basso finché non è arrivata, e tagliata di nuovo
  mentre se ne va. Così era fino alla 0.4.0, a ogni apertura di Aspetto.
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
  - L'elenco è composto una volta, quando la Home è ferma; da chiuso è fuori dallo schermo. Così anche "Più usate": con la
    ricerca in focus si piazza lei e non la griglia, e niente si compone.
  - Il cursore che lampeggia non ridisegna nessun vetro: il testo di un campo Compose lo tiene già su un livello suo
    (contato: 2 vetri in 25 fotogrammi, quelli dell'apertura). Lo guarda `focus-still`.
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
    una va mentre l'altra viene. Così anche la lastra dietro un menu (`MenuCard`) e quello che scurisce lo schermo dietro
    il pannello di un'app che chiede (`PinActivity`). Il bordo sfumato di una pagina (`fadeTop`) è una striscia alta quanto
    la sfumatura.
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
  - Con loro se ne vanno (`Apps.unused`; le regole sono lì accanto, pure, con test) quelle di una grandezza che la Home
    non ha (`ofOtherSides`): ogni misura provata in "Griglia" ne lascia una per ogni app, e così le schermate che le
    mostrano piccole. Quanto sono grandi le sue lo dice la Home stessa quando si impagina (`IconSides`), con quelle dei
    widget (`WIDGET_ICON`) e delle azioni che la ricerca trova (`MARK`); restano quelle degli ultimi due schermi con la
    stessa misura, per un telefono che si piega.
    Chi disegna le icone della Home in una grandezza nuova la dice lì, o a ogni ritorno sarebbero da rifare. Di una vecchia
    il nome dice solo il lato della sua placca, `on light` o `on dark`, e solo se ce n'è una sotto (`IconName`,
    `Drawn.plated`: `No`, `Light` o `Dark`), mai il tema: quelle adattive, che sono quasi tutte, sono la stessa immagine in
    ogni tema, e una vecchia ne ha al più due per misura e forma, una per lato, le stesse in tutti i temi. Col tema nel nome
    a ogni tema provato sarebbero da ridisegnare. Si cerca prima senza placca, poi sul lato che il tema prova per primo, che
    quando c'è è sempre quello giusto (285 vecchie di F-Droid in cinque forme, nessuna eccezione), e sull'altro solo se si
    sa già che l'icona ci sta, perché su quello del tema si perde (`Sides`, finché myGlass gira; lo dimenticano un'app che
    cambia e uno spazio privato che si chiude). Fuori dallo schermo (`ofOtherPlates`) restano tutte e due: sull'altro lato
    un'icona sta in ogni tema dove sul suo si perde. In un menu (`bare`) se ne va quella di un lato che nessuna delle
    placche in uso prova per primo (`Settings.iconPlates`), ma ogni tema conta anche quelle della sua Home girata
    (`turnedPlates`), che sono dell'altro lato: i due lati sono sempre in uso, e nemmeno una regola più stretta ne toglie.
    I nomi di prima, `on #…` col colore della placca, non ci sono più: le cache sono solo in memoria. Costa: dopo i giri
    tra Chiaro e Scuro di `memory-use`, a `memory-away` restano 7 icone in più (32 dove erano 25, 0,8 MB), le vecchie
    dell'emulatore anche sull'altro lato. Voluto (26 dicembre 2026): meglio che ridisegnarle a ogni ritorno. E quelle di
    un disegno che una scorciatoia non ha
    più (`ofOldPins`): a ogni apertura del menu di un'app le sue azioni sono bozze
    nuove, due icone per ognuna, e quelle del menu di prima non le chiede più nessuno. Le immagini delle cartelle chiuse
    vanno con le loro icone (`spareMinis`), e così quelle delle icone piccole delle raccolte (`spareShelves`; la regola,
    `spared`, è pura, con test). Le icone grandi delle raccolte e quelle di una raccolta aperta sono le immagini
    dell'elenco, alla misura della Home e con lo stesso nome (`on light` o `on dark` compreso), ingrandite dove la raccolta
    le vuole più grandi: niente disegnato due volte.
  - Le icone hanno una forma alla volta, quella scelta (`Shaped.icon`): scelta un'altra, anche quella di partenza, alla
    prima icona chiesta se ne vanno quelle che con lei nessuno chiede più (`ofOtherShapes`, accanto alle altre), e solo
    quelle: sul vetro cerchio, goccia ed esagono sono lo stesso cerchio, e dall'una all'altra le icone restano. Con un tema
    di giorno e uno di notte ci sono quelle a colori e quelle sul vetro: ognuna va con la sua forma.
  - Un'icona che non si disegna più com'era lascia andare da sé la sua immagine (`onDispose` in `AppIcon`). Quello che un
    livello ha letto per disegnarsi Compose lo tiene, anche quando il livello non c'è più, finché qualcosa non lascia lo
    schermo (`SnapshotStateObserver`: letto nei sorgenti, e visto in un heap dell'emulatore), e un'icona di vetro ha un
    livello suo, che con un tema senza vetro se ne va. Toccato un tema e subito il tasto Home, il tema arriva col suo
    sfondo quando Aspetto non c'è già più, e nient'altro va via dopo: di un tema provato restavano tutte le icone della
    Home e dell'elenco, una per ogni posto in cui stavano (39 immagini dove erano 20).
  - Lo sfondo della Home (`Backdrop`) è di chi lo ha fatto, `Root`: quando un altro prende il suo posto, o quella Home
    se ne va, gli dice di lasciare le sue immagini (`Backdrop.free`: al loro posto un pixel solo; e `Glazier.forget`).
    Lo stesso fanno gli altri che ne hanno uno loro: ogni scheda di tema in Aspetto e i disegni della Home in piccolo
    (`rememberSmall`), e il pannello di un'app che chiede, il cui sfondo è grande quanto lo schermo: gli shader sono gli
    stessi per tutti, e lo terrebbero finché una Home non disegna di nuovo. Chi legge le immagini di un `Backdrop` fuori
    dal main thread ne prende una volta sola il riferimento: nel mezzo possono diventare quel pixel, con altre misure.
    Non basta che nessuno li disegni più: quello che è stato tolto dallo schermo resta in mano ad altri com'era, con lo
    sfondo di allora (`GlassElement`, o la funzione che lo disegna), per tutto il tempo che vogliono. Visti
    nell'emulatore:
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
  - Lasciati così: le schede dei temi in Aspetto hanno ognuna il suo sfondo in piccolo, e solo il pezzo che mostrano
    (`Backdrop.part`; quanto è chiaro lo dice tutto lo sfondo, come sulla Home): 5 MB nell'emulatore, finché
    Aspetto è aperto; la finestra della Home ha tre buffer grandi quanto lo schermo, che sono di Android. I due
    sfondi della Home (quello nitido e la copia piccola) restano anche con un'altra app davanti: rifarli al ritorno
    vorrebbe un fotogramma senza niente dietro. Le immagini delle cartelle chiuse sono al più 12, contate tra le icone.
    Le immagini piccole della ricerca (`search/Files.kt`, `People.kt`, `Shortcuts.kt`, `DownloadIcons.kt`: fino a 80 tra
    miniature dei file e copertine, 40 facce dei contatti, 40 foto delle conversazioni e 40 icone delle app da scaricare)
    se ne vanno un minuto dopo che la si è chiusa, o quando la loro fonte si spegne, e la pagina Misure non le conta.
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
  file, è ancora Aspetto: `Phone.asked`). Lo dice la pagina (`HoldColours` in `ui/LookScreen.kt`) e non il gruppo "Su tutto
  il telefono": un gruppo chiuso non è composto, e i colori partirebbero a ogni tocco. Android 15 li prende subito solo per
  uno sfondo appena impostato, poi quando lo schermo si spegne (visto nell'emulatore); lo sfondo invece cambia subito.
- La scheda "Su tutto il telefono" di Aspetto legge lo stato dal telefono (`system/Phone.kt`, regole pure in
  `system/Reach.kt`) e non dice mai quello che non ha letto: dov'è lo sfondo; se i colori sono arrivati, stimato
  dalla tinta di `system_accent1_500`; da dove Android prende i colori, da `theme_customization_overlay_packages`
  di `Settings.Secure`, che un'app può leggere (visto con Android 15: senza, quelle righe non ci sono).
  `dumpsys wallpaper` di Android 15 dice di chi è lo sfondo e dove, non i suoi colori: quelli si leggono nel log e
  nel dump di System UI (`ThemeOverlayController`), come fa il controllo `system-colours` della Preview
  della release. "Apri" chiede "Sfondo e stile" all'app `com.android.wallpaper`, che lo è in AOSP e in GrapheneOS (letto
  nel sorgente): dove ha un altro nome Android mostra l'elenco delle app che impostano uno sfondo.
  È un gruppo che si apre (`Fold`), e accanto al titolo dice quante cose restano da fare (`toDo` in `system/Reach.kt`, con
  test: essere la Home, starle dietro, dare i colori; non quello che Android fa da sé quando si blocca lo schermo), o «A
  posto», solo se il telefono ha detto che i colori sono arrivati (`allSet`): se non lo dice accanto al titolo non c'è niente. È
  già aperto se la pagina si apre con qualcosa da fare o da sapere, come che il telefono non lo dice (`toSee`); da lì in poi lo
  apre e lo chiude solo un tocco, o se ne andrebbe sotto gli occhi di chi ha appena finito.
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
    sopra colori su cui non si legge.
  - Cosa c'è sotto quello che si disegna ha tre stati (`Under`, in `LocalUnder`, `ui/Kit.kt`): lo sfondo, un piano, un
    vetro. Un tasto quieto è di vetro solo sullo sfondo. Lo dicono `Page` e `Card`; un vetro fatto con `.glass()` che
    ha dentro un tasto dice «sotto c'è un vetro» (`LocalUnder provides Under.Glass`), e `Field` ha `onGlass`, che dice
    chi lo chiama.
  - Un gruppo di una pagina è un `Block`: su un piano il titolo (`GroupTitle`, un'intestazione per TalkBack) e lo
    spazio, sullo sfondo la `Card` di sempre. Sopra un titolo ci sono 32 dp; 16 sopra quello del primo gruppo di una
    sezione (`opens`), o il titolo della sezione starebbe a metà tra quello che lo precede e quello che annuncia. Le
    righe di una lista sola stanno in `Rows`, con un `Hairline` tra due: lì si toccano, e ognuna tiene 8 dp sopra e
    sotto quello che dice.
  - `Window` è un buco nel piano: lo sfondo nitido di quel punto dello schermo, per vedere com'è sulla Home quello che
    si sceglie (i campioni delle icone, la lastra sopra i cursori del vetro, un widget nudo). Un'immagine e nessuno shader;
    non si tocca, e TalkBack non la legge.
  - Una scelta fatta è neutra: `Chip` e forme sono piene del colore del testo (`Theme.picked`: su una pagina scura di meno,
    o brillerebbe più del tasto da premere; lo guarda `PlaneTest`). L'accento pieno è della cosa
    da fare (`PillButton(main = true)`), una alla volta: nella scheda "Su tutto il telefono" il primo passo non ancora
    fatto, nell'editor «Salva»; e di quello che è acceso: un interruttore, la parte piena di un cursore, il tema in uso.
  - Quello che si preme, colori compresi (`Swatches`), è disegnato alto 40 dp e si tocca da 48 (`finger`): chi prende i
    tocchi è più grande del disegno, e chi impagina vede solo il disegno, così niente si sposta. Da solo Compose dà a un
    tasto piccolo un tocco vicino solo dove sotto non c'è altro che prende tocchi (letto nei sorgenti).
  - Un cursore (`Slider` in `ui/Kit.kt`) è largo quanto le scritte che ha sopra: il binario comincia dove comincia il titolo, e
    il centro del pallino, largo 24 dp, arriva a 12 dai suoi capi, sotto il dito come sotto gli occhi. Al minimo non si accende
    niente, o accanto al pallino resta un punto d'accento. A un capo l'ombra del pallino esce dalla linea della pagina: per
    questo un `Fold` taglia quello che ha dentro solo in alto e in basso.
- Aspetto (`ui/LookScreen.kt`) sotto i temi: "Su tutto il telefono", poi "Personalizza" con un gruppo per ogni cosa
  che si cambia (`Block`: il titolo, com'è adesso, le scelte), in fondo "Altro". Quello che si tocca una volta o mai sta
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
    nei loro posti veri (`FirstHome` in `ui/FirstHome.kt`, pura, con test). È anche sfocato quanto lei: di più, i nastri di
    Monokai dietro al giorno sbiadivano, e la sua data era verde dove la Home la scrive bianca. Torna con la Home in otto temi
    su nove, a ogni larghezza di una scheda; in Laguna la cresta chiara dell'onda in piccolo si perde, e su certi schermi la data
    è nell'accento dove la Home la scrive nel colore del testo.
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
    main thread: ferma costa come un'icona di vetro. Le icone piccole stanno sulla lastra senza niente sotto né un'ombra:
    nove riquadri in un vetro erano la cosa più fitta della Home. La tessera che un disegno ha nella cartella aperta arriva
    coi nomi (`seen`, letto solo mentre si disegna). La tengono l'ultimo posto di una grande, dove ci sono più app insieme, e
    i disegni su una Home girata, che si leggono sul colore del tema. Nel dock, che è già un vetro, è una tessera piatta,
    come lì le icone di vetro (`Theme.tile`): un velo del colore del testo (`Theme.hint`), il 9% su un vetro scuro e il 6% su
    uno chiaro, dove col 9% dei tasti era una scatola grigia. Una tessera ha il contorno che lì avrebbe il vetro (`drawTile` in
    `glass/Squircle.kt`, e `squircle`): con un arco di cerchio le icone del dock sono più tonde di quelle della pagina.
    Quella di una cartella, tra icone a colori, ha anche il loro filo di luce (`drawFolderTile`, coi numeri di `IconArt.LIGHT`):
    senza, in un dock scuro, sembra spenta. Tra icone di vetro no: lì non ce l'ha nessuna.
  - Aperta (`OpenFolder.kt`) è composta sopra la Home, che sotto non si ricompone. Tutto il movimento è `Unfold.open`, letto
    solo dove si disegna: un vetro solo, dalla lastra al pannello, e le icone piccole che diventano quelle grandi. Mentre si
    chiude i tocchi sono già della Home: il pannello le passa dietro (`zIndex`), e quello che disegna lo mostra un altro
    nodo, sopra (`Whole`). Il posto da cui esce si calcola dalla griglia (`Grid.placeOf`): dietro una cartella aperta la Home
    è fuori dallo schermo, e chiedere a lei dove sta darebbe un posto sbagliato.
  - Attorno alle sue app, a vedersi, ci sono 28 dp da ogni lato (`AROUND`): sopra le lettere del titolo, sotto quelle degli
    ultimi nomi, accanto alle icone (`openedOf` in `Unfold.kt`, con test in ogni misura della Home). Le celle sono quelle della
    Home, e più piccole solo dove lì tra le icone c'è molto posto (tre colonne, o quattro righe): nessun margine sarebbe largo
    quanto quello che c'è tra loro. Per questo un'app che ne esce va nella cella dove sta il suo centro (`landing`).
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
- Quello che le app chiedono di mettere sulla Home (`apps/Pin.kt`, pura, con test; `apps/Pins.kt`; `PinActivity.kt`): un
  sito o una web app di Vanadium, un contatto, una conversazione, e le azioni di un'app portate fuori dal suo menu.
  Android le chiama scorciatoie fissate, e `Pins` è il solo punto che gliene parla.
  - Sulla Home è un'icona come quelle delle app, dovunque stia un'app (riquadro, dock, cartella), perché la sua chiave è
    scritta come quella di un'app: `pacchetto/shortcut:id#profilo` (`pinKey`). Chi dalla chiave ricava il pacchetto o il
    profilo li legge giusti; chi deve sapere che non è un'app chiede `isPin`, o `AppEntry.pin`: `follow`, la regola dei 2
    secondi in `MainActivity`, `Backup`, `Apps.launch`. Chi mostra le icone della Home le prende da `iconsByKey`
    (`home/Pinned.kt`), app e scorciatoie insieme.
  - Android è quello che le conosce, e le dà solo alla Home predefinita. Ogni volta gli si dicono TUTTE quelle che la
    Home tiene di un'app (`toPin`: `pinShortcuts` non aggiunge, sostituisce), e quelle che dopo non ha più lasciano la
    Home (`lostPins`: l'app le ha tolte, o non c'è più). Di un profilo chiuso non si sa niente e non si tocca niente.
    Quando myGlass non è la Home predefinita restano dove sono, col nome e il disegno tenuti in `files/pins.json` e
    `files/pins/` (non in `settings.json`, che una copia porta su telefoni dove nessuna app le ha fatte), e un tocco dice
    perché non si aprono. Il sì dell'utente, la Home che cambia e il conto con Android passano per un lucchetto solo
    (`Pins.lock`): nessuno ne trova una da una parte e non dall'altra.
  - Ad Android si dice di lasciarne una solo quando la si vede andare via dalla Home, e nessun passo di «Annulla» può più
    rimetterla. Quelle che all'avvio sono in
    `pins.json` e non sulla Home nessuno le ha tolte: sono andate via con un `settings.json` che non si è letto, o non
    tutto. Sono risparmiate (`sparedPins`, `PinRecord.spared`): ancora fissate per Android, tenute qui col nome e il
    disegno, non mostrate né cercate, finché una copia che le nomina le rimette sulla Home o Android non le ha più. Senza,
    una Home rifatta da capo toglieva ad Android per sempre ogni sito di quella di prima, e nessuna copia lo riportava.
  - Nomi e id non vanno mai nel log: possono essere quelli di una persona. Per questo di un file dell'utente che non si
    legge o non si salva (`settings.json`, `search.json`, `opened.json`, `pins.json`, una copia) ci va solo il tipo
    dell'errore: il suo messaggio porta un pezzo del file, o il suo nome (`LogTest`).
  - Il nome: un'app ne dà uno corto e uno lungo. Sotto l'icona va il corto, a meno che non sia solo il lungo tagliato a
    tot lettere, come fa la rubrica ("Calogero Pr…"): allora il lungo, che la Home taglia da sé dove non ci sta
    (`pinLabel`). Dove c'è posto, nella domanda, il lungo (`Pinned.name`); la ricerca la trova con tutti e due.
    Android non mette limiti a quello che un'app dice di una scorciatoia: qui il nome sotto l'icona è di 60 segni al più,
    quello lungo e il messaggio di una spenta di 200, su una riga sola (`said` in `Pin.kt`). Per chi non vede, sulla Home
    si chiama "nome, app" (`AppEntry.said` in `home/Pinned.kt`): è così che la conoscono anche i controlli della Preview.
  - Il disegno: quello che dà Android, tenuto com'è prima di ogni tema (`Flat`: un'icona adattiva su tutte le 108 unità, da
    tagliare a ogni forma), e disegnato da `IconArt` come ogni icona, anche di vetro. Il distintivo è l'icona dell'app,
    piccola in basso a destra e nella stessa forma, dentro l'immagine (`IconArt.badged`, `IconShape.badge`): non un nodo in
    più. Sta tutto dentro l'icona, a 0,035 del lato dal bordo in ogni forma (`BadgeTest`), e le lascia il contorno delle
    altre: a colori ha attorno un filo, chiaro o scuro, quello che si vede di più sul colore del suo bordo (`hairAround`), o
    su un'icona dello stesso colore sembrerebbe un pezzo che manca; di vetro è una tessera piena del colore del disegno, e
    il disegno dell'app è un vuoto. Il segno di un'azione gli sta accanto, e non sotto (`asideOf` in `apps/Sign.kt`, pura,
    con test): un po' più in su e a sinistra, lungo al più 0,38 del lato. Così tutti, anche quelli a cui il distintivo non
    copriva niente, o due azioni di un'app una accanto all'altra sarebbero di due grandezze. Un'immagine, e il marchio di un
    sito, che è più grande di un segno, hanno il distintivo sopra. Una che la sua app ha spento è sbiadita, e un tocco dice
    perché. Un disegno che Android non ha potuto dare (un profilo appena chiuso, una Home che non è più quella del telefono)
    non è una scorciatoia senza disegno: resta quello di prima, e alla prossima occhiata si chiede di nuovo (`flat` dà un
    `Result`). Uno dato solo per indirizzo non si chiede mai (`pictureBy` in `Pin.kt`): Android lo leggerebbe intero dentro
    la Home, a ogni avvio, e uno di 12.000 punti di lato sono 576 MB. Una così ha l'icona della sua app, come chi non ne ha
    uno.
  - Un'app chiede (`PinActivity`, che apre Android: non è esportata, e nessuna app può chiedere al posto di un'altra): una
    finestra trasparente sopra l'app, col pannello di vetro del tema e dentro lo sfondo della Home, perché quello che c'è
    dietro una finestra nessuna app lo può leggere. Con "Aggiungi" va nel primo posto libero dalla pagina che la Home ha
    davanti (`Seat`; se Android ha avviato myGlass solo per chiedere e una Home non c'è ancora, dalla pagina che apre il
    tasto Home, `first`), e la Home la mostra quando torna in vista (`Pins.arrive`, `back`, `arrived`): un fotogramma dopo
    il tasto Home, che la manda alla pagina che apre. Non c'è un numero massimo di pagine: se quella davanti è piena va
    nella prima dopo che ha posto, anche una vuota aggiunta a mano, o in una nuova. Vale anche per una Home bloccata (vedi
    il blocco, più sotto). Se l'utente se ne va la domanda finisce lì (`onStop`). Di una Home che non c'è più `Seat` dice
    ancora l'ultima pagina, ma non la trattiene con la sua finestra (`Hands.leave`).
    Lì sotto lo sfondo della Home non c'è, e dove ha un colore forte nel pannello era una macchia: il suo vetro copre
    quasi tutto (`SHEET`). La finestra segue l'app che chiede, anche quando è in orizzontale: il pannello non è mai più
    largo di 420 dp (`WIDE`). "Aggiungi" vale solo mezzo secondo dopo il primo fotogramma del pannello (`SEEN`): un'app
    sceglie lei quando chiedere, e un dito già in arrivo su qualcosa di suo cadrebbe sul sì. Quello che è stato letto
    per la domanda è una bozza, e si lascia in qualunque modo il pannello se ne vada; ognuno lascia solo la sua,
    riconosciuta dal timbro (`Pins.forget`), o un'app che chiede due volte la stessa cosa si vedrebbe togliere la
    seconda dalla prima.
  - Un widget chiesto da un'app passa da `Guests.add` senza aprire le sue impostazioni, come nel launcher di Android
    (`PinWidgetFlowHandler`): l'app sa già cosa deve mostrare, e lo dice al widget quando riceve il suo id. Nel pannello
    c'è l'anteprima che l'app manda con la domanda, se la manda (`EXTRA_APPWIDGET_PREVIEW`). Quante celle prende si conta
    sulle celle che la Home ha misurato (`Seat.grid`) o, se non c'è ancora una Home, su quelle che la sua misura ha su
    questo schermo (`Shape.roughly` in `home/Fit.kt`, con test): mai su una griglia 4×6 data per buona.
  - Il disegno tenuto in `pins` è grande quanto l'icona più grande che una Home possa avere (`LARGEST_ICON` in
    `home/Fit.kt`: 66 dp per il 130% che si può scegliere), e la Home in piccolo di "Griglia" (`HomeSketch`) le disegna
    come le altre icone (`iconsByKey`).
  - Le azioni nel menu di un'app (`TileMenu`) hanno la loro icona, che arriva un momento dopo il nome: la riga è la
    stessa dal primo fotogramma, o perderebbe il tocco che ha sopra. Un tocco le avvia; tenute e mosse vanno in mano
    (`Hands.action`, `Origin.Menu`), e il menu resta composto, invisibile, finché il dito non si alza. Finché non sono
    sulla Home sono bozze (`Pins.drafts`), di cui non si tiene niente; per chi non trascina, la riga ha un'azione in più
    per TalkBack, "Aggiungi alla Home". Nel menu quasi tutte sono un segno come quelli delle altre righe, il disegno solo,
    nel loro colore: lo è un'icona con lo strato monocromatico, o con un disegno di un colore solo su un fondo bianco o
    grigio, come Android chiede alle azioni, o su niente se è tutto di un nero, un bianco o un grigio (`signOf` in
    `apps/Sign.kt`, pura, con test; `Pins.sign`). Dove il fondo finisce, un disco ha la sua ombra, che non è disegno. Le altre,
    e quelle in dubbio, sono un'immagine (un contatto, una conversazione): l'icona a 24 dp, piatta (`AppIcon` senza `badge` e
    con `flat`), attorno allo stesso centro. Una vecchia col suo contorno lì è intera e senza placca, che a quella grandezza le
    toglierebbe un quarto: ce l'ha solo se sul menu si perderebbe, cioè dove sta sulla sua placca dell'altro lato: un menu
    è chiaro o scuro come il lato che il tema prova per primo (`bare` in `IconArt`). La colonna è di 20 dp in ogni riga,
    anche prima che ci sia qualcosa dentro.
  - "Tutto in un file" porta la chiave e basta. Dove Android non ce l'ha non lascia buchi, è contata a parte dalle app
    (`pinsLost`), e la risposta dice quante non sono arrivate e che si rimettono dalla loro app, non che è tutto come
    nella copia. Quelle che Android ha, o darebbe (le azioni scritte nel manifest di un'app che c'è), tornano al loro
    posto (`Here.pins`). Quando myGlass non è la Home del telefono Android non risponde (`Pins.hosts`): quelle che qui
    non si tengono già restano fuori, e domanda e risposta dicono che arrivano quando lo sarà, non che non ci sono.
    Nella chiave c'è l'id che le ha dato la sua app, che può dire di cosa è: l'indirizzo di un sito, chi è un contatto.
- Le icone (`apps/IconArt.kt`: ognuna una volta, lontano dal main thread, mai mentre si va sullo schermo) hanno la luce del
  vetro: sul bordo un filo solo, 0,7 dp su un'icona di 64, e un'ombra larga e leggera, metà di quella di un riquadro, uguale
  per le icone a colori, di vetro e per le cartelle piccole (`Theme.small`). Niente lucidi, niente rilievi.
  - Ad Android si chiedono alla densità che serve per quanto sono grandi da disegnare (`densityFor` in `apps/Density.kt`, pura,
    con test): a quella del telefono una vecchia, che è di 48 dp, sarebbe stirata e sfocata. Né alla più fine che c'è:
    rimpicciolita più di due volte un'icona della ricerca o un distintivo escono seghettati.
  - Una adattiva tiene i suoi colori fino al bordo. Una vecchia, un disegno con un contorno suo, è a 0,72 del lato su una
    placca sua (`theme/Plates.kt`, pura, con test): ne ha due del colore del suo disegno (`ownPlates`; il colore lo trova
    `colourOf`), una chiara e una scura, a 0,91 e 0,24 di luce in HSL e lontane da un colore pieno. Nessuna è bianca: su
    una placca bianca un'icona è un timbro bianco, e l'elenco di un tema chiaro un foglio di timbri. Un disegno in nero,
    bianco e grigi, con appena un punto di colore o con tanti colori senza uno che vince, le ha grigie, un passo più chiare
    (`#EDEDED` e `#424242`: un grigio sembra più spento di un colore della stessa luce). Il tema dice solo da quale lato si
    comincia (`Plates.light`): dalla chiara in un tema chiaro, dalla scura in uno scuro, e al contrario su una Home girata
    (`turnedPlates`). Il disegno va sull'altra dove su quella si perde, e dove si perde su tutte e due su quella dove si
    perde meno (`plateOf`). Dalla chiara stacca chi è a 1,5:1 e più scuro di lei, e bastano poche linee, il 6% del
    disegno. Dalla scura chi è a 2:1 e più chiaro di lei (il nero le sta a quasi 2:1, e lì si perde), e ne serve un
    quarto: un blu o un rosso su cui si legge il bianco lì non si perde, ma è spento. Così un disegno nero sta sulla
    chiara anche in un tema scuro, uno bianco sulla scura anche in uno chiaro, e uno giallo, che sulla sua chiara si
    perde, sulla scura dappertutto. Un file di tema fatto per un myGlass di prima può dire ancora `plate`: si legge, e
    conta solo se è chiaro o scuro (`docs/THEMES.md`).
    Cambiato il tema resta com'era finché non è pronta sulla placca nuova, sulla Home e nei widget: non se ne va e torna.
  - Una vecchia che è già una tessera o un disco di un colore solo non ha placca: il suo colore arriva fino al bordo, e il
    disegno è un quinto più grande (`ownTile` in `apps/Ground.kt`, pura, con test); in una forma tonda solo se ci sta intero
    (`largestIn`), o la coda di un animale resterebbe fuori. Non se ha un buco (`noHoles`): un anello, o un disco col
    disegno tagliato fuori, diventerebbe una tessera vuota.
  - Nemmeno una tessera di più colori, sfumata, con una cornice, un'immagine (`fullTile`, lì accanto), o sarebbe una tessera
    nella tessera: riempie la forma, e la riga che ha sul bordo resta fuori (`FULL`). Dove i suoi quattro lati possono
    andare avanti (`FullTile.even`) è un po' più piccola della forma (`FULL_EVEN`), e gli angoli non le tolgono niente. Una
    forma tonda le taglierebbe gli angoli del disegno: lì è più piccola (`FULL_ROUND`), e ogni suo lato, se non ci arriva un
    disegno, va avanti fino al bordo (`goneOn`), anche con due o tre fasce di colore e con gli angoli tondi che ha. Un buco
    piccolo, come la tacca di un biglietto, prende il colore che ha accanto (`closed`).
  - Un disco con l'orlo di un colore solo riempie la forma anche lui (`discOf`, lì accanto; `lay` in `IconArt`): il colore
    va avanti, e la riga e l'ombra che ha attorno no. Uno con l'orlo di tanti colori, come una foto tonda, lo fa solo dove
    la forma è un cerchio. Una figura, un foglio, una pila di fogli (le mancano due angoli opposti), una cornice vuota hanno
    un contorno loro, e stanno sulla placca.
  - Una tessera o un disco di un colore solo che è bianco (`isWhite` in `apps/WhiteTile.kt`, puro, con test) non riempie la
    forma: l'icona è un timbro. Il suo disegno da solo, nei suoi colori e grande com'era sulla tessera (`drawingAlone`; di
    un disco `drawingOff`, senza la riga e l'ombra del suo orlo), sta sulla sua placca chiara in ogni tema (`onPale` in
    `IconArt`): era fatto per un fondo chiaro. Solo dove il bianco si riconosce lungo il bordo; se del disegno non resta
    niente, l'icona resta com'era. Una tessera di più colori col bordo bianco (`fullTile`) no.
  - Cos'è un'icona, su che placca sta e cosa c'è disegnato si guarda sempre in una grandezza sola (`LOOKED`), o sarebbe una
    tessera sulla Home e una figura nella ricerca. Di 285 vecchie di app di F-Droid (25 dicembre 2026) 76 sono tessere di un
    colore, 60 di più colori, 21 dischi (31 con le icone tonde), e 128 stanno su una placca (109 del colore del disegno, 19
    grigie); delle tessere e dei dischi 22 sono bianchi, e 20 diventano timbri. Con la squircle, in un tema chiaro 6 vanno
    sulla placca scura, in uno scuro 10 sulla chiara. Con le placche loro (26 dicembre 2026) ne cambiano 148, e 4 si leggono
    peggio, tenute così: `felixwiemuth.lincal` e `org.gdroid.gdroid` in un tema scuro, `org.example.rosary` in uno chiaro,
    sul suo grigio, e il timbro di `ro.ciubex.dscautorename`, che perde il contorno del suo foglio. Di quelle
    dell'emulatore l'Orologio è un disco, tessere non ce n'è, e 7 stanno su una placca. Una regola nuova si guarda su
    tutte, prima e dopo, in ogni forma: quasi ognuna ne sistema molte e ne rovina una o due.
  - Di vetro è il disegno solo: lo strato monocromatico, o quello che si stacca dal fondo dell'icona (`cutOut`, con test),
    punto per punto, perché un fondo può essere sfumato. In due livelli, c'è o non c'è, e a 0,30 quello che sta sotto i
    dettagli: in un colore solo una scala di grigi è una macchia. Dove i dettagli sono pochi, meno di un quarto del disegno,
    è il contrario: lui è pieno, e loro sono buchi (`On.few`), come gli occhi di un robot nelle icone che le app fanno di un
    colore solo; non su una tessera, o sarebbe un quadrato bianco. Di una tessera o di un disco vecchi resta il disegno,
    senza il fondo se lo si riconosce lungo il bordo (`onGround`): la tessera è già il vetro.
    Dove di un'icona senza fondo si stacca più del 70% il suo colore più presente è quello del disegno, su una tessera
    sfumata o di tanti colori: il disegno è l'altra parte, o l'icona sarebbe un quadrato bianco vuoto. I dettagli contano
    dal 2%, gli occhi di un robot o una parola su una tessera; sotto il 5% solo se stanno dentro il contorno e insieme
    (`isDrawing`), o sono le briciole di un'icona vecchia. Se quello che si stacca dal fondo è un blocco solo, pieno e di un
    colore, come un foglio con le sue righe, si cercano dentro di lui (`onBlock`). Quello che è largo un punto solo se ne va
    (`settled`), ma non da un'icona piccola, dove lo sono le lancette di un orologio, né dove è più di un ottavo dei
    dettagli (`cleared`): righe scritte su un foglio, una ragnatela. Un disegno che arriva ai bordi, come le colline della
    Galleria, ha con sé il suo fondo: è un quadretto in mezzo al vetro, grande come i disegni delle altre (`pictured`).
    Quello di una tessera vecchia è intero, e basta che non sia più grande di loro (`within`). Nell'emulatore di tutto
    questo si vedono la Galleria, le briciole e il robot di WebView, pieno e col cubo che è un buco: il resto si prova con
    le icone di app vere.
- I segni (`ui/Glyphs.kt`; quelli della ricerca in `search/Marks.kt`) sono percorsi su un quadrato di 24, di una linea sola
  con le punte e gli angoli tondi. Quanto è spessa si dice in dp e non in parti del segno: 1,6 a ogni grandezza (`LINE`),
  1,8 accanto a una scritta semigrassetto (`BOLD_LINE`). Un segno per ogni cosa: due righe di un menu con lo stesso non ne
  hanno nessuno. Accanto a una parola cresce con le lettere del telefono, linea compresa, fino a una volta e mezza
  (`WordGlyph`, `besideWords`); da solo in un tasto tondo no.
- Le forme delle icone sono i valori di `IconShape` (`apps/IconArt.kt`). Il vetro ha un raggio solo per i quattro angoli:
  dove una forma non ne ha uno (`radius` nullo: goccia, esagono) le icone di vetro sono rotonde, e Aspetto lo dice. Chi
  disegna un'icona, o la prepara, anche dentro un widget, la chiede a `Shaped` (`apps/AppIcon.kt`): `Apps` conosce solo
  la prima forma.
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
    certe misure le icone tornano più piccole. Per questo il cursore di "Griglia" finisce lì (con sei posti nel dock sotto
    quattro colonne, prima del 100%), e sotto c'è scritto perché; e la Home, come il suo disegno in piccolo, usa la più
    piccola tra quella e la grandezza salvata, che resta quella scelta e torna con una griglia che la lascia fare.
  - I nomi sotto le icone hanno tre grandezze (`Lettering`), e seguono le lettere del telefono fino a 1,3 volte (`nameScale` in
    `home/Fit.kt`, con test): più grandi, in una cella ce ne stanno quattro o cinque, e i nomi sono quasi tutti tagliati. Tutto
    il resto va fino in fondo, al 200%. Quanto è grande un nome lo dice un punto solo, `nameLetters` in `apps/AppIcon.kt`, a chi
    lo scrive (`Named`: la Home, l'elenco delle app, "Regola") e a chi gli lascia il posto (la Home, il suo disegno, "Griglia").
    L'alone che ha attorno lo dice `Theme.halo`, in dp, e così quello del titolo sopra le app trovate: nero al 55%, di 2,7 dp,
    attorno a lettere chiare; bianco al 30%, di 1,5, attorno a lettere scure, che con quello delle altre avrebbero una nebbia.
    Ma all'80%, e altrettanto stretto, dove sulla parte più scura della foto (`Backdrop.lights`) le lettere scure da sole non si
    leggono, come sopra un bosco (`lightAround` in `glass/Cover.kt`, pura, con test): uno solo per tutta la Home, deciso con il
    tema e il suo sfondo, e mai sullo sfondo com'è disegnato.
  - Si sceglie in Aspetto, gruppo "Griglia" (`ui/GridCard.kt`), e da "Modifica Home" col tasto accanto ad "Aspetto", che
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
  - Dove sta il menu di un riquadro (`home/Beside.kt`, pura, con test in ogni misura della Home): 6 dp (`MENU_APART`) dopo quello
    che se ne vede, cioè il fondo del nome o della lastra (`seen`), e non dopo la cella, che sotto un nome va avanti altri 23 dp:
    così copre le icone della riga dopo da prima che comincino, e non ne resta fuori una striscia. Di quello che sta sulle
    pagine non passa sopra il dock: se sotto non ci sta si apre sopra l'icona. Solo uno troppo lungo per tutti e due i lati ci
    passa, perché l'altra scelta è coprire quello che si tiene. Uno che finirebbe a filo del dock, o che lo toccherebbe di 1 dp al
    più, finisce 4 dp prima (`DOCK_APART`), più vicino a quello di cui è: due vetri attaccati, con un filo di luce solo,
    sembravano un pannello unico. Così il menu di una cartella grande. Il lato si decide una volta: il menu aspetta, al più 200 ms
    (`ASKED`), che Android dica quante azioni ha l'app, o quando quelle arrivano salterebbe dall'altra parte. I suoi fianchi
    stanno sulle linee tra le colonne (`Columns.span`), o di quello che copre lascerebbe fuori una striscia: le colonne intere
    che bastano per 232 dp alla grandezza dei caratteri, quelle con l'icona più al centro; in una cartella aperta sono le sue.
    Tra le azioni dell'app e le voci di myGlass c'è un filo. La domanda prima di togliere una cartella (`LeavingFolder`) sta
    al centro, larga 320 dp al più, e coi caratteri grandi ha i due tasti uno sotto l'altro.
  - Dietro un menu la Home va sotto una lastra (`Frost` in `home/TileMenu.kt`): lo sfondo come lo vede il vetro, sfocato (la
    copia piccola, `Backdrop.soft`, col suo shader `softShader`, che per i vetri è già sulla scheda grafica), il velo della
    Home se ne ha uno, e sopra quello che scurisce: del 20%, e del 34% dove la Home è già scura, anche sotto un tema chiaro, o
    sopra una foto scura non si vedrebbe. Sono rettangoli, che sbiadiscono mentre si disegnano (`shade`, `ModulateAlpha`):
    niente immagine sua e niente sfocatura mentre si disegna, e col menu aperto la scheda grafica ha quello che ha senza
    (`memory-menu`). Senza un widget è un rettangolo solo, sopra tutto lo schermo: anche sopra il dock, il campo dell'elenco e
    una cartella aperta. Il menu di quello che la ricerca trova e non è un'app (un contatto, un file, un'app da scaricare:
    `search/Pages.kt`) ha la lastra e nessuna copia.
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
    chi è (`AppEntry.secret` e `Menu.field`; trovata dalla ricerca ha il distintivo, come lì). Così un'app tenuta sul vetro
    di una raccolta (`Menu.glass`), in ogni tema, anche con le icone di vetro: la copia sale dal posto e dalla misura vera
    della sua icona, anche dove l'elenco la taglia (`Hands.ask` con `picture`). In una raccolta aperta è come in una
    cartella aperta (`Origin.In`, e la raccolta dice a `Hands.opened` dov'è): il menu sta sulle colonne del pannello, e la
    copia è piatta e tagliata dove finiscono le app in vista.
  - Di un widget, che è vivo e non si disegna due volte, non c'è copia: la lastra ha un buco grande quanto il suo posto,
    quattro rettangoli attorno, mai una forma sola grande quanto lo schermo con dentro un buco, di cui la scheda grafica
    farebbe prima un'immagine. Nel buco la stessa lastra sta sotto le pagine (`UnderMenu`): resta acceso quello che il widget
    mostra, di myGlass o di un'altra app, e non un rettangolo attorno, che sembrava una lastra che non ha. È lo stesso widget
    e non un secondo disegnato sopra: un minuto che passa col menu aperto si vede una volta sola. Dove i nomi delle app sono
    scuri lo si vedrebbe appena, e uno senza niente dietro ha lì anche il suo filo, al 45% (`ASKED_OF`). Di uno che ha un
    vetro la lastra copre anche gli angoli del buco fuori dalla curva del vetro (`holeCorners` in `home/Beside.kt`, pura, con
    test): lì, nel quadrato del buco, si vedeva l'ombra del vetro.
  - Un widget di myGlass può essere largo e alto quanto una pagina della Home, e un file di widget può dire fino a quella
    della griglia più grande (`WIDEST`, `TALLEST` in `widget/WidgetSpec.kt`): l'editor riceve la misura (`page`) per
    disegnarlo com'è lì.
- La Home mentre si modifica è la Home com'è, con sopra il meno che serve per cambiarla. Lì tutto trema, e un vetro che si
  muove si ridisegna a ogni fotogramma: niente di quello che ha ogni riquadro è di vetro (`edit-panes`, vedi Preview).
  - Il tasto che toglie un riquadro (`home/Minus.kt`, con test) è un disco piatto di 22 dp nel colore delle pagine del tema,
    sull'angolo di quello che toglie: di un'icona è l'angolo del disegno, non della cella. A chi non vede dice cosa toglie
    («Togli Calendario»).
  - Il disco non riceve tocchi. Un dito che resta fermo è per lui da 24 dp dal suo centro, qualunque cosa ci sia lì: un altro
    riquadro, lo sfondo, il dock, il pannello di una cartella. Tranne dove è più vicino un punto o un arco della cornice, o
    il centro di un riquadro. Lo dice un posto solo, `SizeFrame.meant`, a cui chi legge un tocco chiede prima di farne altro
    (`TileTouch.press`, `Hands.press`). Un dito che si muove porta via il riquadro anche se è partito da lì: in 6×8 i tasti
    stanno a 62 dp l'uno dall'altro, e se quei 24 dp fossero del tasto un'icona non si prenderebbe quasi più.
  - Il widget dentro la cornice non ha il tasto, e un tocco dove lo aveva fa andare via la cornice e basta. Così anche un tocco
    accanto al tasto di un altro riquadro: finché c'è la cornice un tasto vale solo sul suo disco, da 14 dp (`NEAR`).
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
    (`SizeFrameTest`) né il suo tasto (`MinusTest`), e non esce dallo schermo. Un arco è a 2 (`ARC_APART`).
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
- Lo sfondo della Home: la foto di un tema (`photos` in `settings.json`) o quella dietro a tutti (`photo`), e per ogni
  immagine come sta sullo schermo (`lays`, col nome della foto, o con l'id del tema per il suo sfondo): il punto al
  centro, l'ingrandimento, la sfocatura, lo scurimento (`glass/Lay.kt`, pura, con test). Chi lo mostra chiede
  `Settings.photo` e `Settings.lay`. `makeBackdrop` lo stende, lo sfoca e lo scurisce una volta, e da quello che ne esce
  fa la copia piccola (`Backdrop.soft`): così il vetro, il colore dei nomi e il vetro dietro ai widget delle altre app
  vanno con lo sfondo come si vede. Al blocco schermo e ai colori del telefono arriva la stessa parte della foto, nitida
  e con la sua luce (`Lay.spot`). In "Regola" (`ui/WallpaperEditor.kt`) lo muove la scheda grafica; la Home si rifà
  quando il dito si alza. Le icone che lì stanno sulla foto sono come le avrà la Home, anche girata: quanto è chiara la foto
  sotto il dito lo dice una sua copia piccola (`PhotoLights`), a ventesimi, o si ridisegnerebbero a ogni punto. Coi
  caratteri grandi il pannello può non starci tutto, e allora le scelte scorrono, e sfumano sopra il tasto che resta fermo; o
  può arrivare sopra le icone, e allora non si disegnano (`UnderIcons`), o ne spunterebbe una fetta: si vedono mentre un dito
  muove la foto, quando il pannello non c'è.
- Un tema è disegnato per il suo sfondo, e lì il vetro è esattamente quello del suo file. Sopra una foto, o quello sfondo
  scurito, resta finché ci si legge (`clearOver` in `glass/Cover.kt`, pura, con test): dove la foto è più lontana dal suo
  colore, scritte (4.5:1) e accento (2.1:1) si leggono e il riquadro è ancora del suo colore: uno chiaro, con le scritte
  scure, ha almeno 0,85 della luce del suo colore dove la foto è più scura, uno scuro lo stesso allo specchio. Se no quello
  che sta sulla Home è un velo (qui sotto), e quello che la copre un foglio: il colore del vetro al 92% (`GlassLook.PLANE`, lo
  stesso del piano delle pagine), che è anche dove finisce il cursore "Trasparenza". Il foglio lo dice `Settings.readable`,
  che sa se c'è una foto, con quanto è scuro e quanto è chiaro lo sfondo (`Backdrop.lights`). Un vetro che copre quanto basta
  per leggere, nel colore del vetro, è un grigio a metà: per questo non c'è.
  Il conto si fa quando cambiano tema o sfondo, mai a ogni fotogramma. Chi ha mosso "Trasparenza" decide lui.
  Anche l'ombra è disegnata per il suo sfondo, e lì è com'è nel file. Sopra una foto è nera, e in nessun tema più di 0,12, che
  è quella di Chiaro. Una blu sopra una foto scura è un alone attorno a ogni vetro; e quella di Scuro, 0,30 perché si veda sul suo
  sfondo quasi nero, sopra un tramonto era un riquadro scuro attorno a ogni vetro, la sera, che di giorno non c'era. Lo dice un
  punto solo, `overPhoto` in `glass/Cover.kt`, a `Settings.readable` e a "Regola": anche il velo (qui sotto) prende da lì
  l'ombra.
- Quello che sta appoggiato sulla Home ha l'inchiostro e il vetro della Home; quello che la copre ha quelli del tema. Sopra
  una foto su cui il vetro del tema non può stare c'è un velo solo, con sopra la tinta dei nomi delle app: dock, «Cerca» coi
  punti delle pagine, la barra di "Modifica Home", cartelle chiuse, grandi e aperte, campo e riquadro della ricerca, e la
  lastra che arriva sotto un widget. Di che colore è, e quanto copre, lo dice un punto solo, `veilOver` in `glass/Cover.kt`
  (pura, con test; `Veil`, e `veiled` per il tema che se ne fa). I casi sono due:
  - La foto è dell'altra parte (scura sotto un tema chiaro, o chiara sotto uno scuro): la Home è girata. I nomi hanno l'altra
    tinta, e il vetro del tema con le sue scritte sarebbe un foglio, la cosa più chiara di una Home scura. Il velo è del colore
    del testo del tema. Lì l'accento di un tema chiaro si perde, e tutto sarebbe bianco: un tema può averne un altro per quella
    Home (`turnedAccent`), che prendono l'anello della batteria e, dove stacca 4,5 a 1 in tutta la Home, il giorno e la data; e
    il centro di un quadrante, con la lancetta dei secondi, e il disco di oggi in un mese, che lo hanno senza che il file lo dica
    (`accents` in `widget/WidgetView.kt`).
    L'hanno i quattro chiari di serie: la tinta del loro accento (in Chiaro un azzurro) schiarita quanto basta perché sul velo
    stacchi 3 a 1 sopra qualunque foto. Un accento scelto dall'utente resta il suo.
  - È della stessa parte, ma il vetro del tema non ci si legge dappertutto: Scuro sopra un tramonto. Il velo è del colore
    delle pagine del tema (`GlassTheme.page`), tra quelli che ha il più lontano dalle sue scritte, e quindi quello che copre
    meno: il 45% di `#12161C` dove prima c'erano fogli di ardesia al 92%. È lo stesso allo specchio, con un tema chiaro sopra
    una foto chiara che ha dentro un bosco scuro. Del tema resta tutto il resto, come l'accento dove si vede, e il velo non copre
    mai meno del suo vetro (Carta resta carta).

  Copre dal 30% in su, a passi di 5, il meno che lascia leggere quelle scritte sulla foto dove è più scura e dove è più chiara, e
  il cursore "Trasparenza" muove lui: se c'è un velo si chiede sempre al vetro del file (`Theme.drawn`, `coverOf`), dovunque
  sia il cursore. Della foto lì si lascia fuori un centesimo per capo (`Backdrop.gleams`) e non il decimo di
  `Backdrop.lights`: una lampada in una foto scura non è la foto, ma può stare proprio dietro «Cerca», e la scritta bianca ci
  restava a 2,2:1. Sopra una luce più piccola di quel centesimo si legge ancora un po' meno di quanto dovrebbe. Quello che
  lascia passare è tutto sfocato (`frost` 1, da cui parte il cursore "Sfocatura"), o le linee della foto passerebbero sotto le
  scritte.
  Menu, domande, schede che galleggiano e pagine restano del tema; «Fine» e «Salva» restano nell'accento. Un'icona di vetro va
  con la Home, vetro e disegno (`Theme.icons`; dentro un widget, `Stand.ofHome`): col vetro del tema sarebbe la cosa più
  accesa dello schermo. Solo su una Home girata una nell'accento o nei colori della tavolozza tiene il vetro del tema, per cui
  quei colori sono scelti (sul velo, `Theme.tile`). Su una Home chiara col velo le ombre sono ancora più leggere
  (`BY_DAY`). Su una scura il filo di luce è tutto intorno almeno il 30% (`LINED`), e di più in un tema che ha il filo più debole
  (`rim`), così se ne vede quanto in Chiaro (`LINE_SEEN`; in Scuro è il 51%): dove la foto è quasi nera il velo ha la sua stessa
  luce, e una cartella chiusa si riconosce solo dal filo.
  - È un tema come gli altri, `Theme.home` (`ui/Theme.kt`), calcolato una volta per un tema e il suo sfondo, mai a ogni
    fotogramma; da lui si torna con `Theme.own`. Chi disegna non chiede niente: `OnHome { }` e `OverHome { }` dicono quale
    dei due è `LocalTheme`. Una cartella che si apre è della Home fino in fondo, e non cambia colore a metà strada. Una
    Home senza velo si disegna con lo stesso oggetto di sempre: non un pixel in più (`PlaneTest`).
  - Le foto del debug: `turned-*` è la Home girata, sotto Chiaro, Carta e Scuro (gruppo `turned`); `veil-*` quella dell'altro caso,
    sotto Scuro, Monokai e Chiaro (gruppo `veiled`).
- Un widget di myGlass sulla Home sta come dice `stands` (`widget/Stand.kt`, pura, con test), che `home/Stands.kt` chiede
  fuori dal main thread quando cambiano tema, sfondo, un widget o il suo posto, mai mentre si disegna: l'esito è in
  `HomeState.stands`. Mentre si tiene qualcosa in mano, un riquadro o il lato di un widget, tutti restano com'erano, e
  non si calcola niente; sotto una pagina di myGlass si aspetta che chi prova un tema o muove un cursore stia fermo un
  momento (`RESTS`). Finché l'esito
  non c'è (un momento, all'avvio) il widget non si vede: cambierebbe colori e misura sotto gli occhi. L'esito vale per il
  tema e lo sfondo per cui è stato detto (`Scenery`): nel fotogramma in cui ne arrivano altri la lastra resta dov'è e i
  colori sono quelli del tema nuovo, mai quelli di prima (`Standing.on`). Se la Home che arriva ha un velo la lastra è già
  quello, o la sera, quando sopra la stessa foto arriva il tema della notte, sarebbe per un momento un foglio. Il widget
  arriva, e la lastra viene e va, con una dissolvenza (`Motion.STAND`): sulla lastra le parti stanno più dentro, e si
  vedrebbero saltare.
  - Il vetro mette in rilievo una cosa, dove serve: non è la cornice di ogni riquadro. `base.ground` può essere `auto`,
    il vetro solo dove senza non si legge, e lo è in tutti i widget di serie tranne la Torcia, che è un tasto
    (`StockTest`). Lo decide `bare` in `glass/Cover.kt` (pura, con test): sotto quello che ogni parte disegna (di una
    scritta, quanto è larga nel giorno in cui è più lunga, `longest` in `widget/Fill.kt`, e non tutta la sua scatola)
    legge lo sfondo come si vede (`Backdrop.sharp`, un punto ogni 4 px, senza il 2% a ogni capo); una scritta deve
    staccare 4.5:1, 3:1 se è grande (24 dp, o 19 con peso 700, il corpo che esce da `fit`), 3:1 un anello, una barra, una
    forma, un quadrante; foto, icone e vetri interni non contano. Le scritte prendono una sola tinta, quella dei nomi
    delle icone o l'altra delle due; una parte colorata tiene il suo colore dove si legge. Se le parti hanno più colori
    diversi (gli anelli) il colore è quello che le distingue: o si leggono tutte così, o arriva la lastra. Quello che sta
    sopra una forma, una foto o un vetro del widget stesso (`beds`) non chiede niente allo sfondo: tiene il colore del suo
    file, e così la forma che ha sotto, o prenderebbero la stessa tinta tutti e due. Con `none` tiene il suo colore tutto
    quello che ne ha uno, e la tinta che si legge è solo quella del testo (`marks`, da cui passa ogni parte). Se tutto si
    legge il widget è nudo; se no arriva la lastra: il velo della Home, se ce n'è uno, o il vetro del tema, che copre almeno
    quanto quello degli altri widget e quanto `clearOver` dice per le luci di quel riquadro, anche se l'utente ha mosso
    "Trasparenza". Conta solo
    cosa c'è adesso (tema, sfondo, posto), mai cosa aveva prima: la stessa Home è la stessa dopo un tema provato e tolto, e
    dopo un riavvio.
  - Sopra una foto la Home ha una tinta sola, quella dei nomi delle app: un widget è nudo solo se si legge in quella, e se no
    ha la lastra anche dove nell'altra si leggerebbe. Con le due tinte, sopra una foto a mezza luce c'erano un orologio bianco e
    una Batteria scritta in scuro (`laid-home-light.png` del debug). Sullo sfondo del tema com'è disegnato (`Theme.onItsOwn`)
    valgono tutte e due, e così dove la lastra l'ha tolta il menu o non la vuole il file (`none`): lì basta leggere.
  - Dove la Home ha un velo la lastra che arriva è lui, con quelle stesse scritte sopra (`Stand.inked`): comincia da quanto
    copre sotto il dock, e copre di più solo se serve perché ogni parte passi la sua soglia di un decimo (`inked` in
    `glass/Cover.kt`). È una sola per una fila. Ce l'ha anche un widget il cui file vuole il vetro e non dice né di che colore né
    quanto copre (la Torcia, `Base.plain`). Se una parte che deve tenere il suo colore (gli anelli) lì non si legge arriva il
    vetro del tema, per cui quei colori sono disegnati. Non vale per un widget con un colore suo.
  - Due riquadri alti uguale, affiancati nelle stesse righe, non si spaiano (`Spot.beside`): se uno ha bisogno della lastra
    ce l'hanno tutti e due, e copre uguale, e così una fila di tre. Chi l'ha scelta dal menu fa per sé, e agli altri non
    chiede niente.
  - Sulla lastra arrivata le parti si impaginano 16 dp più dentro per lato: lo dice solo `Base.inset`, per chi disegna
    (`WidgetView`), per i tocchi (`Hands.part`, l'editor) e per `inset` in `.github/preview-release.py`.
  - Le scritte nell'accento restano nell'accento se arrivano tutte a 4.5:1 su quello che hanno dietro (lo sfondo, o il
    corpo del vetro contato come in `clearOver`, sulla copia sfocata), in ogni widget della Home; se una non ci arriva
    sono tutte nel colore del testo. Un widget col fondo di un colore suo (`Asked.coloured`) ne resta fuori: l'accento lì
    l'ha messo chi ha scelto il fondo, e il colore del testo potrebbe leggersi ancora meno.
  - Dal menu del riquadro la lastra si toglie e si mette (`Tile.panel`, come `Guest.panel`: da sola, sì, no; la scelta
    uguale a quello che la Home fa da sola torna "da sola"), tranne su un fondo `colour`. Senza lastra le scritte hanno
    la tinta che lì si legge. Uno sfondo scelto dopo nell'editor conta più della scelta del menu, che torna "da sola"
    (`HomeLayout.replace`), e così un ritocco al vetro che il menu aveva tolto.
  - Nell'editor un `auto` è sempre nudo, nella tinta che lì si legge. Sopra una foto a mezza luce può non essere quella che avrà
    sulla Home, dove sotto gli arriva il velo: nella tinta dei nomi, senza velo, chi lo sta facendo non lo leggerebbe. La parte
    scelta è nel colore che le si sta scegliendo, anche se non si legge. Nella pagina Widget è come sulla Home in quel punto
    dello schermo. Un'icona di vetro e un vetro interno (`pane`) in un widget che ha una lastra sono piatti (`Base.tileOn` in
    `widget/WidgetView.kt`).
- I widget di serie che la versione pubblicata aveva diversi restano nell'APK come dati (`assets/widgets/before/`, presi
  dal tag della Release): una Home che ne ha una copia mai modificata prende il widget di adesso con lo stesso nome di
  file (`renewed` in `widget/Stock.kt`, pura, con test); posto, celle e scelta della lastra restano, una copia modificata
  non si tocca. L'interruttore è uno, `RENEWS` lì: con `false` succede solo quando "Togli il vetro" cade su una di
  quelle copie. `before/` ne tiene una per nome: se un widget di serie cambia ancora dopo un'altra Release, quella di
  mezzo va aggiunta lì con un altro nome, e `MyGlass.renewed` deve leggerle tutte.
- "Tutto in un file" (`Backup.kt`, Kotlin puro, con test; `ui/BackupCard.kt`): uno zip con `settings.json`, le foto che
  nomina e `search.json`, riletto tutto o niente (`docs/BACKUP.md`). Un campo nuovo delle impostazioni, della Home o
  delle scelte della ricerca ci va da solo. Il conto delle app aperte non ci va mai: la pagina "Ricerca" lo promette.
  Un'app è scritta col numero del profilo, che in un altro telefono o per un altro utente è diverso: quelle del profilo
  da cui viene la copia si cercano in quello in cui gira myGlass (`Here`, `Backup.home`), e chi non c'è non lascia buchi.
  `app/src/test/resources/settings/` ha quello che salvavano le versioni pubblicate, scritto dal loro codice con qualcosa
  di ogni cosa: i test lo rileggono intero, anche da una copia. `0.3.0-home.json`, `0.4.0-home.json`, `0.5.0-home.json` e
  `0.6.0-home.json` sono la Home che la Preview fa usare alla versione pubblicata (`published-settings-before.json`): `StockTest` ci prova i
  widget di serie che diventano quelli di adesso, e salta una versione uscita già con questi, che non ha niente da
  rinnovare. Dalla 0.4.0 ci sono anche la copia fatta da quella versione (`copies/`) e quello che leggeva dove il file non
  dice niente (`unsaid/`): un valore di partenza cambiato cambia, aggiornando, quello che nessuno ha toccato. Dopo ogni
  Release si aggiungono i suoi (vedi "Quando esce una Release").
- Mai cambiare i modificatori del nodo che un dito sta trascinando: il gesto viene annullato.
- Uno scorrimento che aspetta (`scrollToItem`) un dito già giù lo rifiuta, e l'effetto che lo ha chiesto finisce lì per
  sempre: dove l'effetto deve restare si chiede e basta (`requestScrollToItem`), o si lancia a parte. Lo stesso per le
  pagine della Home (`requestScrollToPage`): e verso una pagina appena nata `animateScrollToPage` non si muove nemmeno.
- Android può tenere aperte due `MainActivity`: quella del tasto Home (task `home`) e quella dell'icona (task
  `standard`: myGlass aperta da un altro launcher, o da "Apri" dopo l'installazione), ognuna col suo `HomeState`.
  Quello che deve valere per tutte e due sta nelle impostazioni (`welcome` e `ready` in `Settings`), mai in una
  delle due.
- Android può chiudere myGlass anche mentre un suo selettore di file è davanti, e rifarla per darle quello che è stato
  scelto. Lo prende solo il tasto che lo ha chiesto, e Compose lo riconosce da dove sta: per questo `MainActivity` si fa
  tenere da Android quale schermata era aperta e quante volte era stato premuto il tasto Home quando si è aperta
  (`HomeState.again`), e la schermata è detta con una parola che non cambia (`Screen.word`), non con la sua classe, che in
  ogni processo ha un altro numero. Senza, un tema o una copia scelti così si perdevano senza una riga, e di "Tutto in un
  file" restava un file vuoto (visto nell'emulatore, con Android 15 e 17). Quello che era rimasto di una pagina chiusa col
  tasto Home non va a una aperta dopo. Il numero è quello di quando si è aperta (`opens`) e non quello di adesso: il tasto
  Home non chiude la pagina della prima volta a chi ci torna da un'altra app, dove magari cercava la sua copia, e coi due
  numeri diversi la copia scelta dopo si perdeva ancora. Così anche se intanto Android l'ha chiusa: una `MainActivity` rifatta
  da quello che Android teneva nasce lontana dallo schermo (`away`), e il tasto Home che la riporta non è uno premuto sulla
  Home. L'editor non torna: di quello che ci si stava facendo Android non
  ha niente.
- myGlass è nell'elenco delle app e nella ricerca, come le altre. La sua icona (elenco, Home, dock, tocco di un
  widget) non si avvia come un'altra app, che sarebbe una seconda `MainActivity` in un task suo: apre Aspetto nella
  Home dove è stata toccata (`Apps.launch`, `apps/Itself.kt`). Vale nel profilo in cui gira myGlass: in un altro
  profilo è un'altra installazione, con le sue impostazioni, e si apre come le altre app. La prima Home non la mette
  da sola tra le sue app.
- Lo spazio privato di Android, da Android 15 (`apps/PrivateSpace.kt`, `apps/Space.kt` puro con test, `home/SpaceRows.kt`):
  Android lo fa vedere solo alla Home del telefono che ha `ACCESS_HIDDEN_PROFILES`, e dice che è lui con
  `LauncherApps.getLauncherUserInfo` (tipo `PRIVATE`; nel dubbio è lui). Le sue app non sono in `Apps.all`: le ha
  `Apps.privateSpace`, solo mentre è aperto (sbloccato e non in quiet mode), segnate `secret`. In fondo all'elenco delle app
  c'è un vetro della Home: chiuso è alto 64 dp, col lucchetto, «Spazio privato» e «Sblocca»; aperto ha «Blocca»,
  l'ingranaggio se Android offre la sua pagina (`getPrivateSpaceSettingsIntent`, da Android 16) e le sue app nelle colonne
  dell'elenco, senza il distintivo, che hanno nella ricerca (`getUserBadgedIcon`). «Sblocca» chiede ad Android di aprirlo
  (`requestQuietModeEnabled`): Android chiede il blocco dello schermo e, se non viene dato, non dice niente; la parola resta
  al 40% finché lo spazio non si apre, o per 2 s dopo che la Home è tornata davanti. Da Android 16, se Android lo nasconde
  da chiuso (`PRIVATE_SPACE_ENTRYPOINT_HIDDEN`, che Impostazioni chiama «Nascondi lo spazio privato») nell'elenco non c'è,
  e il suo nome scritto intero, in italiano o in inglese, trova la riga «Apri lo spazio privato», come in Launcher3; da
  aperto lo stesso nome trova tutte le sue app. Di uno spazio chiuso non si sa niente e non si tocca niente, e anche da
  aperto le sue app non si contano (`opened.json`, quindi mai in «Più usate»), non vanno sulla Home (niente «Aggiungi alla
  Home», le loro azioni senza icona e senza poterle portare: `Pins.drafts`), né tra i widget (`Guests.profiles`), né in una
  copia rimessa (`BackupCard.here`, `forTheHome`); nel log non hanno nome, e chiuso lo spazio i loro disegni si buttano. Le
  sue notifiche si trovano solo mentre è aperto, finché Android le porta, come le altre: in memoria, mai in un file.
- Le raccolte (0.7, `apps/Gatherings.kt` puro con test, `home/Collections.kt`, `home/OpenCollection.kt`, `home/AToZ.kt`):
  con «Raggruppa in raccolte» (Aspetto, blocco «Elenco delle app», `Settings.collections`, spento di partenza: spento,
  l'elenco è com'era) le app dell'elenco sono in raccolte su vetro, quadrate, due per fila (le colonne della Home diviso 2,
  almeno 2), a filo del campo, col nome sotto come i nomi della Home. «Più usate» (le quattro più aperte, da
  `opened.json`: senza aperture non c'è, e non si apre), «Nuove» (installate da chi ha il telefono da meno di 30 giorni, la
  più nuova prima; mai quelle venute col telefono), poi per tipo (`Gathering`: chiamate e messaggi, social, foto e video,
  musica, mappe, letture, lavoro, sicurezza, salute, giochi, strumenti, altre), dalle risposte agli intent (`Kinds`) e dalle
  categorie di F-Droid (`fdroid.tsv`, coi nomi inglesi): un'app in una sola, la prima della tabella, i giochi prima di
  tutto, l'app delle Impostazioni negli strumenti. Le raccolte vanno per aperture, con l'ordine della tabella a parità, e
  «Altre» per ultima; l'ordine si rifà solo a elenco chiuso, mai mentre lo si guarda (subito solo se cambiano le app).
  Dentro, le app più aperte prima. Fino a quattro app sono tutte grandi; con di più le prime tre sono grandi e le quattro
  dopo piccole nell'ultimo posto, in un'immagine sola fatta fuori dal main thread, che apre la raccolta come il vetro
  tenuto premuto. Le grandi sono le immagini dell'elenco (ingrandite dove la raccolta vuole icone più grandi, `ShelfFit`) e
  si toccano e tengono come nell'elenco, col menu sollevato dal loro posto (vedi il menu). Aperta è il pannello di una
  cartella (`Grid.openedOf`, `Motion.Unfold`) sopra l'elenco scurito: il vetro cresce dal riquadro, anche da dove l'elenco
  lo taglia, le icone escono dal loro posto e i nomi arrivano da metà strada; il riquadro e il suo nome intanto non ci sono;
  se le file non ci stanno scorre; si chiude con un tocco fuori o con Indietro, e torna nel suo riquadro. Toccato il campo, a campo vuoto c'è l'elenco dalla A alla Z sul vetro dei risultati (righe di 56 dp, lettere
  come intestazioni, lo spazio privato in fondo) con l'indice delle lettere sul bordo: solo quelle che hanno app, più «#»,
  una sì e una no con «•» dove a 16 dp non ci stanno; un dito lì salta di lettera in lettera, con un colpo leggero. Chi lo
  scorre, o tocca l'indice, guarda e non scrive: la tastiera va via col cursore, come nel resto di myGlass, e l'elenco
  dalla A alla Z resta (ha uno stato suo, non il cursore). Scrivendo è la ricerca di sempre. Indietro a campo vuoto riporta
  alle raccolte, anche quando è la tastiera a prenderlo; dalle raccolte chiude l'elenco. Lo spazio privato è in fondo alle
  raccolte, largo come loro.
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
    conta come perso. Gli id che nessun riquadro usa, né un passo di «Annulla» (vedi la Home mentre si modifica), tornano ad
    Android (`leftover`).
  - Aggiungere: la pagina Widget ha in alto "Di myGlass" e "Dalle tue app" (`guest/Offers.kt`). La prima volta
    Android chiede se myGlass può mostrare i widget delle altre app (`ACTION_APPWIDGET_BIND`; con "consenti sempre"
    non lo chiede più), poi il widget apre le sue impostazioni, se ne ha. Rifiutato o annullato: l'id torna ad
    Android e sulla Home non resta niente.
  - Nell'elenco ogni widget ha la sua anteprima. Un widget fatto per stare su uno sfondo è disegnato in bianco senza
    niente dietro, e sul pannello di un tema chiaro (Carta più di tutti) non si vedrebbe: un'anteprima quasi tutta
    trasparente e del tono dei pannelli sta su un fondo del colore del testo (`Tone` in `guest/Guest.kt`, pura, con
    test; il tono si legge da una copia piccola dell'immagine o del widget impaginato, `Preview`). Basta che ci si perda
    l'intestazione, su una fascia come quelle della Home (qui sotto, `Tone.lostOn`): se il widget è una carta da sé
    (`Tone.card`) il fondo è grande quanto lei, con la sua curva, e se l'immagine comincia con quella scritta le va sopra di 8
    dp, o la curva ne taglierebbe la prima lettera. Le anteprime cominciano tutte sulla linea della pagina; al centro sta solo
    quella che ha un fondo più grande di lei. Il posto è largo 148 dp e alto 100, o 56 per un widget alto una cella, che lì
    era più grande che sulla Home; nel pannello di un'app che chiede è largo quanto l'anteprima (`alone`).
    Un'immagine ha gli angoli che il widget avrebbe sulla Home, alla sua scala (l'icona dell'app, dove di anteprime non ce n'è,
    no), attorno al fondo che ha dentro (`groundIn`, pura, con test) e non al vuoto che ha sopra. Non si ritaglia, o il bordo
    sarebbe a gradini: se ne fa una copia piccola, una volta e lontano dal main thread, che riempie quel contorno.
  - Sulla Home un widget così ha dietro un vetro del tema solo dove si perderebbe: scritte bianche su uno sfondo chiaro
    sotto di lui, nere su uno scuro (`Tone.lostOver` e `backing` in `guest/Guest.kt`, `paneBehind` in
    `home/GuestTile.kt`). Dei due colori del tema, quello del vetro e quello delle scritte, il pannello prende quello su
    cui il widget si legge (un vetro fumé anche in un tema chiaro), e lì copre lo sfondo più degli altri pannelli: sotto
    scritte bianche il meno, dal 72 all'85%, perché stacchino 6:1 anche sullo sfondo più bianco (`UNDER_WHITE`); messo
    a mano dove il widget si legge già è come gli altri. Il tono si legge dai contorni (`Tone.lines`): un'icona copre
    più delle scritte accanto, ma sono le scritte da leggere. Un widget può perdersi in un punto solo, come l'agenda di Todo
    Agenda, col titolo bianco sul niente e sotto righe col loro fondo: guardato tutto insieme sembrava leggersi. Per questo si
    guarda anche a fasce alte 40 dp (`bandsOf`), senza le righe di punti che hanno un fondo né quelle accanto: se una è fatta di
    scritte e lì si perde arriva il vetro, del colore che serve a lei (`Tone.lost`). Di scritte vuol dire tanti contorni da un
    lato all'altro (`edges`) per quello che c'è disegnato: più di 0,3 per metterlo, più di 0,2 per tenerlo. Di diciassette
    widget veri il 25 dicembre 2026 quel titolo era tra 0,63 e 0,85 in ogni misura, da una cella di altezza a otto, e tutto il
    resto al più 0,04. Una riga di punti è di un fondo se copre abbastanza e non è fatta di contorni (`Row.ground`): un titolo in
    maiuscolo da un lato all'altro copre quanto un fondo. E se una fascia è scritta nell'altro colore di quasi tutti i contorni,
    che sopra righe scure sono le fini delle righe, conta lei (`Tone.against`): quell'agenda è bianca, e su una foto scura non
    vuole un vetro chiaro. Provato con 1120 stati di un'agenda disegnata qui: su uno sfondo scuro nessun vetro, su uno chiaro
    arriva e resta in tutti. Il widget si guarda appena è impaginato e poi sempre più di rado, mai a ogni aggiornamento
    (`Looks`): un orologio, che cambia ogni minuto, non più di una volta ogni 2; uno rimasto fermo più a lungo torna come nuovo.
    Sul vetro il widget ha 8 dp in meno per lato e ne riempie di più: per questo chi ne ha uno venuto da solo lo tiene più a
    lungo (`STILL_BARE`), se no andrebbe e verrebbe. Uno messo a mano non conta: tolto lui, la scelta torna alla Home. Quegli 8 dp
    non li ha un widget che è una carta da sé, cioè col fondo da un lato all'altro in più di metà delle righe in cui disegna
    qualcosa (`Tone.card`): arriva al bordo del vetro, e i due sono una carta sola, dove se no sarebbe un riquadro nel riquadro.
    Si contano solo quelle righe perché un'agenda cambia da un giorno all'altro, e con lei cambierebbe misura il widget. Mentre un
    dito ne prova la misura il vetro resta quello che è, anche se il widget si è già disegnato di nuovo. Dal menu del riquadro si mette o si
    toglie; nei dati (`Guest.panel`) le scelte sono tre, e quella uguale a ciò che la Home fa da sola torna `Auto`, così
    una scelta fatta con un tema non resta d'intralcio con un altro. Il menu non ne parla per un widget che ha già un fondo suo
    (`Panel.offered`): dietro, un vetro non si vedrebbe. Ne parla dove la Home lo mette, dove qualcuno ha già scelto, e dove il
    widget è per più di un terzo aria.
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
  - Quello che un widget di un'altra app può rompere (un layout che non si apre, un'eccezione mentre si misura o si
    disegna) si ferma in `GuestView`: al suo posto una scritta, e una riga nel log.
  - Angoli: la vista del widget è ritagliata con la curva dei riquadri (`Squircle` in `GuestBox`), di 30 dp o di un quarto del
    suo lato corto, se è meno: in una cella sola, larga 80 dp e alta di più, con 30 il vetro dietro sembrava una botte. Il
    raggio lo dice un punto solo, `guestRound` in `guest/Guest.kt` (pura, con test), a chi ritaglia, al vetro dietro, al filo,
    alla cornice e all'arco di una Home in modifica, al disegno della Home e alle anteprime. Un widget che si disegna con un
    margine suo dentro la vista, come quelli vecchi di Android (8 dp), non arriva alla curva e resta coi suoi angoli: così
    anche nel launcher di serie.
- Ricerca (`search/`; la pagina "Ricerca", dal segno in fondo al campo e da Aspetto, è `ui/SearchScreen.kt`): un campo
  solo trova app, azioni dentro le app, conversazioni, pagine delle Impostazioni, conti e misure, contatti, le cose di casa,
  musica, file, app da scaricare, e per il resto apre web e negozi; con un tocco anche i primi risultati del web. Quello che
  si scrive non va nel log, non si salva, alla tastiera si chiede di non impararlo, ed esce dal telefono solo aprendo un
  risultato in un'altra app, con un tocco o col tasto Vai, o toccando «Mostra risultati dal web», che lo manda a
  Wikipedia.
  - Ci si arriva in due modi, e sono due schermate (`home/Library.kt`). Toccando "Cerca", o tirando giù la Home, è in
    focus (`Sheet.focus`): il campo col cursore e la tastiera, "Più usate" (quelle che ci sono, al più una riga), e
    dietro lo sfondo sfocato e scurito (`Veil`). Quanto lo dice `darkBehind` (`glass/Cover.kt`, pura, con test): 8% di nero
    dove sullo sfondo si scrive in scuro, che di più sarebbe solo grigio; 34% dove si scrive in bianco; ma 12% dove il velo
    della Home toglie alla foto quasi un quarto della sua luce o di più, come sopra un tramonto: lì, col 34%, vetro e
    sfondo sarebbero della stessa tinta. Conta com'è metà della foto (`Backdrop.half`) e non quanto copre il velo: una lampada
    in una notte lo vuole spesso, ma la foto è quasi nera, e lì il vetro si vede perché è lei a scurirsi. Nessun'altra app, né
    da vedere né per TalkBack. Tirando su la Home c'è l'elenco, col campo in cima: lì niente tastiera finché non si tocca il
    campo, niente "Più usate" e niente velo. Passando da una porta all'altra quello che era scritto se ne va.
  - «Cerca» diventa il campo, e il campo «Cerca»: è una cosa sola che sale o scende (`home/Travel.kt`), sotto un dito o da
    sola. Tutto quello che si vede è funzione di `Sheet.open`: dov'è il vetro, quanto si vede di ogni scritta, quanto è scesa
    la Home, da dove compare quello che sta sotto il campo. Lo dice `Passage` (`home/Focus.kt`, pura, con test) dai due capi
    fermi (`Rest`), che ognuno dice quando viene impaginato: con più pagine, con caratteri più grandi o in un'altra griglia
    la strada è già quella giusta.
    - Il vetro è uno, disegnato nel posto di quel fotogramma (`FieldGlass`), come il pannello di una cartella che si apre; ai
      due capi è proprio quello che lì sta fermo. Se la ricerca è per strada lo dice un sì solo, `Travel.on`: con lui il
      tasto della Home non si vede più e si vede questo, o per un fotogramma ce ne sarebbero due, o nessuno.
    - Nel primo quarto di strada la Home scende e svanisce, prima che dietro l'elenco perché la ricerca le passa sopra le icone
      (`Sheet.behind`), e le scritte del tasto diventano quelle del campo. Quello che è uguale ai due capi, la parola e la
      lente, è una cosa sola che cresce, ognuna quanto le serve (coi caratteri grandi la lente più delle lettere), e non è mai
      più chiara che nel campo: quella del campo viene sopra quella del tasto, che solo dopo se ne va. Di quello che non lo è, i
      puntini delle pagine e la lente, o quello che uno ha scritto e la parola del tasto (`Travel.written`), uno se n'è quasi
      andato prima che venga l'altro (`leaves`, `comes`), o si leggerebbero uno sull'altro. Prima del fondo del vetro le lettere
      sfumano, invece di essere tagliate. Il segno in fondo al campo va con quel capo del vetro, e viene quando lì c'è posto per
      lui intero (`Motion.FIELD_WIDE`). Sotto il campo non c'è niente finché non è quasi arrivato (`Motion.FIELD_NEAR`).
    - Sale con una molla sua, `Motion.SearchSettle`, che non passa mai il suo posto: con una che ci va, lì il vetro si vedrebbe
      fermarsi di colpo. Torna con quella dell'elenco, `Motion.Settle`: con la sua ci metterebbe di più, e c'è chi l'aspetta (un
      dito, vedi sotto). L'ultimo dp di quando sale non lo vede e non lo aspetta nessuno: la tastiera se ne va col dito che
      porta giù la ricerca (`Sheet.lowered`), e non con uno che arriva un momento prima di lei.
    - Mentre torna da sola la ricerca è già dietro la Home, per chi tocca, ma le si vede passare davanti: quello che
      `SearchField` disegna lo mostra un altro nodo, sopra (`showsFront`), come fa `Whole` per una cartella. Niente di tutto
      questo è un'immagine grande quanto lo schermo: contato nell'emulatore a ogni passo, sulla scheda grafica ci sono al più
      0,4 MB più che da ferma, e a parte si disegna solo la striscia dove le lettere sfumano, 20 KB.
    - Un dito che tira giù il campo lo ha in mano punto per punto fino al tasto, quasi 700 dp (`Sheet.away`); ma se si
      chiude lo decide quanta strada ha fatto lui, la stessa che gli serve per aprire (`felt`, 100 dp). Uno che arriva mentre
      la ricerca se ne sta andando da sola non la riprende: aspetta che non ci sia più, e ha in mano la Home chiusa
      (`Sheet.take`), da cui viene l'elenco se va in su e la ricerca, con la tastiera, se va in giù.
    - La tastiera si chiede in due momenti soli: al tocco, e quando lascia il dito che ha aperto. Con "Rimuovi animazioni"
      di Android non c'è nessuna strada: c'è il tasto o c'è il campo.
  - Mentre qualcuno la guarda, la riga "Più usate" non cambia ordine e non ne prende altre: perde solo le app che il
    telefono non ha più, e tutte se le si fa dimenticare. Se era vuota, come per chi apre la ricerca appena myGlass è
    partita, le prende quando si sanno (`mostShown` in `search/Often.kt`, con test).
  - Quello che si trova sta in due posti, da tutte e due le porte (`search/Results.kt`, `search/FoundPane.kt`). Le app
    sono icone sullo sfondo, dove erano le più usate: due righe al più, senza "Mostra altri". Tutto il resto è una lista
    sola su un vetro solo, alto quanto le sue righe, che finisce almeno 12 dp sopra la tastiera: se sono di più scorrono lì
    dentro. Ma 120 dp li ha sempre: dove non ci stanno, coi caratteri più grandi, finisce dietro la tastiera. La
    lista è grande quanto lo schermo, così un dito la muove anche da sotto un riquadro corto, e il vetro è un modificatore
    della lista: si misura insieme a lei, se no il suo bordo arriverebbe un fotogramma dopo le righe, e mentre scorre non
    cambia. Dove sta tutto lo dice `Extent` (con test). Sullo schermo le app stanno anche sopra un conto, che nell'ordine
    di `Group` viene prima: il tasto Vai apre lui. Dove le righe continuano oltre il bordo del vetro non sono tagliate a
    metà parola: sfumano in una striscia di 44 dp, quasi una riga, mai più di un terzo del riquadro, e mai più alta di
    quanto c'è di nascosto (`Extent.fades`), così arrivati in fondo se n'è andata da sé.
  - Di ogni gruppo si vedono tre righe, poi "Mostra altri"; di app da scaricare una sola, se il telefono ha trovato
    qualcosa di suo (`few` in `Groups.kt`, con test): quello che uno ha viene prima di quello che potrebbe installare. Il
    negozio in cui si aprono è in fondo alla riga del loro titolo. Il web ha il titolo solo dove non è il primo sul vetro: lì
    la sua riga dice già dove cerca, ma sotto le righe di un gruppo sembrava una di loro (sotto "Impostazioni di Android"
    un'altra pagina, sotto "Mostra altri" un'app da scaricare).
  - I segni all'inizio delle righe sono nel colore del testo e di nessun altro, e così la lettera di un'app da scaricare,
    senza un segno sopra: che si scarica lo dice già il nome del gruppo. Una pagina delle Impostazioni ha l'icona di quell'app
    (`Search.settings`), e un ingranaggio nostro dove non c'è: i due cursori sono il segno in fondo al campo.
  - Quello che apre il tasto Vai ha sotto un fondo dell'inchiostro, e nessun colore: il 10% dove quello che ha sotto è scuro,
    il 6% dove è chiaro, che di più è una scatola grigia (`Theme.marked`; per un'app, che sta sullo sfondo e non sul vetro,
    `markedApp`). Quella riga non ha il filo sopra né sotto, e il suo segno non ha la sua tessera: sarebbe una scatola nella
    scatola. Vale per ogni riga accesa, anche quella tenuta dal suo menu (`Searching.lights`). Lì la scritta piccola ha
    l'86% dell'inchiostro, e tutto quanto su un velo, dove con l'86% starebbe a 4,1:1 (`Theme.softMarked`,
    con test).
  - Campo e riquadro sono lo stesso vetro, quello su cui si legge (`readable`): del tema, o il velo della Home. Sono
    larghi quanto il dock (`FIELD_SIDE`), e quello che hanno dentro comincia dove cominciano le icone. Dentro non c'è altro
    vetro: l'icona di un'app, nella riga di una sua azione, lì è piatta. Quello che sta su una tessera (i segni, le iniziali,
    i tasti di una riga) ce l'ha del grigio del tema, `Theme.hint`.
  - Il menu di un contatto, di un file o di un'app da scaricare comincia dove comincia il riquadro, e la riga tenuta resta
    accesa finché il menu c'è (`Searching.holds`).
  - In fondo al campo (`signs` di `Field`) c'è un segno alla volta: a campo vuoto quello che apre la pagina "Ricerca", e
    appena c'è scritto qualcosa, nello stesso posto, una X che lo cancella: cursore e tastiera restano, o tornano. La X non
    chiude. Chi cambia dove cercare da quel segno riscrive quello che cercava. Dove coi caratteri grandi "Cerca app e altro"
    non ci sta il campo dice "Cerca" (`brief`), ma per chi non vede, e per i controlli, si chiama ancora con tutto il nome:
    "Cerca" e basta è il tasto della Home.
  - In focus si chiude in quattro modi: tasto Home, Indietro, un tocco dove non c'è niente, tirando giù. Con qualcosa di
    scritto e la tastiera su, Indietro e il tocco abbassano prima quella. A campo vuoto un Indietro solo chiude tutto:
    Android lo dà alla tastiera, e `KeyboardGone` (`home/Focus.kt`, con test) capisce che se n'è andata da quanto è scesa
    davvero, perché un gesto cominciato e annullato la abbassa di poco e la riporta su. E non se n'è andata se al suo
    posto ne viene un'altra, dal tasto che le cambia o da quello che ascolta: quale sia quella di adesso Android lo scrive
    (`DEFAULT_INPUT_METHOD`) prima di togliere quella di prima. Dove è myGlass a mandarla via il cursore si toglie prima
    (`keyboardAway`), o la ricerca se ne andrebbe con lei. Un tocco non chiude fino a 24 dp sotto l'ultima cosa che c'è
    (`untaken`). Nell'elenco Indietro a campo vuoto toglie la tastiera e basta, e un tocco a vuoto non fa niente.
  - Senza tastiera una ricerca vuota non serve a niente. Qualunque cosa l'abbia mandata via, un dito che la tira o
    qualcosa che le è venuto sopra (la pagina "Ricerca", il menu di un'app o di quello che si è trovato, una finestra di
    Android), quando non c'è più il cursore torna, e la tastiera con lui. È una regola sola, in `home/Library.kt`: una
    cosa nuova che copre la ricerca si aggiunge lì. Aspetta un ottavo di secondo (`Motion.KEYBOARD_BACK`): quel che si è
    toccato può stare aprendo un'altra app, e la tastiera si vedrebbe andare e venire.
  - Due tocchi non sono per quello che hanno sotto (`strayTouches` in `home/Stage.kt`): il secondo di due svelti, che
    aprirebbe un'app della Home che sta tornando, o dopo la X la pagina "Ricerca", il cui segno è venuto lì (`gaveWay`); e
    quello di un altro dito mentre il primo ha in mano la ricerca, che con la X le toglierebbe quello che sta scorrendo e la
    lascerebbe a metà strada.
  - Una lettera ha due tempi. `Search.now` risponde nello stesso fotogramma: conti, app, azioni, conversazioni, pagine.
    `Search.slow` (contatti, musica, file, app da scaricare) lavora su altri thread e si ferma alla lettera dopo: chi
    risponde entro 150 ms, o entro mezzo secondo dove un elenco è ancora da leggere (la prima ricerca, quella dopo un minuto
    di riposo, una fonte appena accesa: `Search.hasRead`), sta al suo posto, nell'ordine di `Group`; chi tarda va in fondo a
    tutto, anche sotto le proposte, nell'ordine in cui arriva (`gather`, `Answers` e `pieces` in `Groups.kt`). Niente di
    quello che è sullo schermo si sposta sotto il dito, e nessuna riga dice di aspettare. Sotto la pagina "Ricerca", dove
    nessuno vede le righe, va al suo posto anche chi tarda (`among`): con qualcosa di scritto la apre la riga che propone SMS
    o notifiche dopo un no di Android (vedi sotto), e lì si accendono altre fonti. Chi deve svegliare un'altra app per
    rispondere, come la casa quando il suo elenco non è in memoria, non lo aspetta nessuno, nemmeno Vai (`Search.aside`): va
    in fondo e basta.
  - Il tasto Vai apre il risultato evidenziato, il primo nell'ordine di `Group`: se subito non c'è niente aspetta che
    abbiano risposto tutti (`firstOf` e `Go`), o al nome di un contatto risponderebbe la riga del web, che c'è sempre. Una
    riga che suona, una canzone o una registrazione, non la apre e non la evidenzia mai: se è la prima Vai abbassa la
    tastiera e basta, e non apre quella che ha sotto, che nessuno ha chiesto. Così una cosa di casa che la sua app non mostra;
    e non ne comanda nessuna. Una riga di un tipo nuovo lo deve dire in `Found.byGo`, che è un `when` senza `else`.
    `SearchSpeedTest` guarda quanto ci mette una lettera.
  - Quello che c'è da sapere di una fonte sta in un punto solo, `Search.source` (un `when` senza `else`): chi la deve
    permettere e come glielo si chiede (`Asking`: nessuno, una domanda o una pagina di Android, un'altra app), cosa tiene
    in memoria (`Memory`: quando si rilegge, quando si butta) e se adesso è permessa. Per farne una: un valore di `Group`, al suo
    posto tra i risultati; la riga in `Search.source`; dove trova, in `now` o in `slow`; la sua riga (`Found`, con `byGo`,
    `Searching.run`, `FoundRow` in `Results.kt`); il titolo e l'interruttore (`ui/SearchScreen.kt`), con quello che trova. Del
    permesso lì non si scrive: finché manca lo dice `Sources.asks`, nella pagina e nelle proposte in fondo ai risultati.
    Senza che nessuno l'abbia scritto sono accese solo quelle di una lista chiusa (`FROM_THE_START` in `Choices.kt`), che
    non chiedono niente a nessuno, e due che vanno con un'altra finché non le si tocca: la musica coi file, e le
    conversazioni con "Dentro le app", dove stavano fino alla 0.5.0. Una che manca in `search.json`, o che questa versione non
    conosce, non accende mai niente. I nomi di `Group` sono in quel file: non si cambiano. Spenta, una fonte non chiede niente
    ad Android, nemmeno all'avvio (chi legge aspetta il file: `Remembered.known`), butta quello che teneva, e le sue righe se
    ne vanno subito (`Shelf.turn`, `without`).
  - Le canzoni (`Songs.kt`, pura, con test) si trovano per titolo, artista, album, e per i nomi del file e della cartella.
    Vengono da `MediaStore.Audio.Media`, che con l'accesso a tutti i file si legge intero, con gli stessi numeri dei file,
    e senza `READ_MEDIA_AUDIO`; senza quell'accesso ci sono solo suonerie, sveglie e avvisi (visto nell'emulatore, con
    Android 15 e 17). Per Android è musica tutto quello che non sta nelle cartelle di suonerie, registrazioni e simili,
    anche un vocale arrivato in una chat: qui è una canzone solo se sta in `Music/` o se dice chi l'ha fatta (`isSong`), e
    il resto resta tra i file. Dove una canzone non dice il suo album Android mette il nome della cartella, e a una che non
    sta in nessuna quello della radice, "0" o il numero della scheda: non si mostrano (`Tags`). Con la musica spenta e i file
    accesi le canzoni sono file.
    Accese tutte e due, dai file va via solo quella che la Musica trova con le stesse parole: "love" è in mylovesong.mp3, ma
    non è una parola di quella canzone, e tolta anche da lì non si troverebbe più. Un errore si perdona solo se quello che è
    scritto non c'è nemmeno tra i file (`findNearly`). Una canzone ha la nota anche tra i file; il resto che si sente, una
    registrazione o un vocale, ha un'onda.
  - Le conversazioni (`Chats.kt`, pura, con test; `Shortcuts.kt`) sono le scorciatoie che dicono in che posto dell'app
    portano (`LocusId`), o che Android tiene da parte per una notifica (`FLAG_MATCH_CACHED`: spesso ci sono solo lì), o che
    hanno la categoria delle conversazioni. Ognuna c'è una volta, anche se la sua app la pubblica in due modi, come fa
    Telegram, e non sta anche in "Dentro le app". Si trovano per nome: di quello che c'è scritto Android non dice niente.
    Una che c'è solo perché Android la tiene ancora si mostra finché la sua app ne pubblica un'altra, o qualcosa che ha una
    categoria (`sorted`). Telegram toglie ogni chat che ha un messaggio, e lascia quelle per condividere: così ci sono tutte. Con
    un codice suo non lascia che "Nuovo messaggio", e di un'app bloccata Android 17 dà solo quello che tiene: allora non si
    vede il nome di nessuno (letto nei sorgenti, e provato con l'amica).
    La foto si disegna fuori dal main thread, una alla volta, grande quanto la riga. Una data solo per indirizzo non si
    chiede (`pictureBy` in `apps/Pin.kt`): Android la leggerebbe intera qui dentro, 576 MB per una di 12.000 × 12.000 punti
    (visto nell'emulatore), e la sua app saprebbe che la sua riga è sullo schermo mentre qualcuno scrive. Signal, Telegram e
    Messaggi non fanno così (letto nei loro sorgenti). Al suo posto ci sono le iniziali, solo di parole che cominciano con
    una lettera (`initials` in `Names.kt`): chi si chiama come un numero di telefono ha un segno.
  - Le cose di casa, una luce o una tapparella, le ha un'altra app, la fonte, e quello che le due si dicono è
    `docs/SOURCES.md`; per adesso è Plancia. Le regole sono pure, con test: cosa si legge di quello che dice (`Pact.kt`), chi
    è fidato (`Trust.kt`), quando si chiede (`House.kt`, `Waits.kt`), come si cerca (`Things.kt`), cosa fa un tocco
    (`Press.kt`), le parole per ogni tipo e ogni stato (`HouseWords.kt`). Con Android parlano solo `HouseKeeper.kt` (quale
    app è, e se è permessa) e `HouseDoor.kt` (le chiamate).
    - **Un'azione di casa non arriva mai da un tema, da un widget o da una copia**: la fa solo una mano, sul tasto di una riga
      che ha davanti. Un file può dire al più che Casa era accesa.
    - Si chiede qualcosa a un'app solo se è nella lista scritta nel codice, col pacchetto e l'impronta (`KNOWN`), o se è
      firmata col certificato di myGlass stessa; non nella `.dev`, che ha una chiave di tutti: lo decide il nome del
      pacchetto. Le altre non sono né proposte né chiamate, e a ogni chiamata si guarda di nuovo di chi è quella porta.
    - Accesa vuol dire due cose: la scelta, in `search.json` come le altre, e la concessione, in `no_backup/granted.json`
      (`Grants`), che dice a quale app, con quale firma, e non va in nessuna copia. Rimessa una copia Casa è spenta, e la
      pagina dice che lì era accesa, finché una mano non la riaccende. Se quell'app se ne va, o torna con un'altra firma,
      vanno via tutte e due (`held`). Accesa, nella pagina "Ricerca" ha sempre l'interruttore, che la spegne: anche dove la sua
      app non fa entrare questa myGlass, o va aggiornata lei o myGlass, e lì non c'è altro da fare (`stuck` in `Trust.kt`). Chi cerca sa che è accesa un momento prima che ci sia una porta a cui chiedere, perché
      le due si scrivono prima su disco: l'elenco la aspetta (`House.things`), o non si troverebbe niente fino alla lettera
      dopo.
    - Alla fonte non si dice mai cosa si cerca: dà tutto il suo elenco (se ne leggono 2.000), che sta in memoria fino a dieci
      minuti dopo l'ultima ricerca e mai su disco. Lo si chiede alla prima lettera. Come stanno le cose si chiede di nuovo
      solo mentre righe di casa sono in vista e lo dicono da più di 30 secondi. Le righe restano dove sono: tengono l'id, e
      il resto lo leggono da `House.now`.
    - Quale tasto ha una cosa lo dice myGlass, qualunque verbo offra la fonte (`ThingKind.verbs`): una porta, un cancello, un
      garage, una serratura, un allarme, un sensore, e quello che non si conosce, mai. Prese, clima, scene, script e pulsanti
      vogliono due tocchi (`twice`): cosa fanno non lo sa nessuno.
    - Un tocco non vale (`Press`) se il tasto è arrivato, ha cambiato parola o si è spostato da meno di mezzo secondo: era
      per quello che c'era prima. Né se da meno di mezzo secondo è cambiato quello che ha intorno (`Calm`): un menu, la pagina
      "Ricerca", le notifiche o la tastiera che se ne sono andati, il foglio che è tornato al suo posto. Vanno via tutti in un
      momento, il tasto lì sotto c'era da sempre, e il secondo di due tocchi svelti fuori da un menu accenderebbe una luce. Una
      cosa nuova che può coprire i risultati si aggiunge lì (`beside` in `home/Library.kt`, `Searching.covered`). Un dito che si
      sposta, anche lungo il tasto, non l'ha toccato. Quello che un tocco fa è il verbo che c'era scritto quando il dito è
      sceso. Nessuno comanda senza passare da lì.
    - Chi si fa leggere lo schermo sente il tasto un momento prima di premerlo, e intanto la parola può cambiare: con lei ci
      sono la stanza e lo stato (`stateDescription`), che si rileggono da sé quando cambiano lì, e «Conferma» dice anche cosa.
    - Una chiamata a un'altra app non si interrompe, e può non finire mai: una fonte ha due thread suoi, uno per leggere e
      uno per comandare, e chi non aspetta più smette di ascoltare. Il client è quello instabile: con l'altro, se cade la
      fonte Android chiude anche myGlass. Si comanda una cosa alla volta: finché un'azione è ancora là, anche una chiesta
      prima di spegnere e riaccendere Casa, la riga dice «Un momento» e non parte niente, né adesso né quando quella finisce
      (`OneCall` in `House.kt`): se no un tocco di ore prima accenderebbe una luce quando la fonte si sblocca.
    - Di una riga col tasto si deve leggere cosa comanda e com'è adesso: il nome può andare su due righe, e se manca il posto la
      stanza si taglia prima dello stato (`WhereAndHow`). Coi caratteri grandi il tasto è sotto e non accanto (`NARROW`).
    - Né un nome, né una stanza, né uno stato vanno nel log o su disco.
    - Una riga che non apre niente chi si fa leggere lo schermo la trova senza il suo tasto (`opens` in `Touched`): due suoi
      tocchi su una cosa che non fa niente diventano un dito nel mezzo di lei, che coi caratteri grandi può essere il tasto.
    - Una stanza (`room` e `room_id` del patto, `HouseRooms.kt`): quando quello che si scrive è il nome di una stanza, al posto
      delle righe delle sue cose c'è la sua plancia (`Found.Board`, `HouseBoard.kt`): il nome, una riga che dice le luci accese,
      la temperatura e la musica, la barra delle luci e quella della musica (`HouseCapsule.kt`), una tessera per ogni altra cosa
      (`HouseTiles.kt`) e, sotto, le altre stanze trovate, come righe: un tocco porta lì la plancia. La barra delle luci le
      comanda tutte con un'azione sola (`lights` del patto, una alla volta come le altre): il disco le accende o le spegne, un
      dito che va di lato oltre lo slop ne cambia la luminosità (la media di quelle accese; una che non si regola conta 100), uno
      che va in su o in giù fa scorrere i risultati e non comanda niente. Quella della musica fa lo stesso col volume, e il suo
      disco è Pausa o Riproduci. Una luce che si regola, tenuta premuta, apre sotto la sua fila una barra solo per lei. Una
      tessera ha le regole del tasto della sua riga (`Press`, `twice`); un sensore si guarda e basta. La plancia non è mai la riga
      di Vai: Vai apre la stanza nella sua app, se lei la mostra (`room_opens`), e sempre la prima trovata, anche dopo un tocco su
      un'altra.
    - L'oro di una luce accesa è del tema (`Theme.lamp`, `ui/Lamp.kt`): quello che dice il suo file (`lamp`, in
      `docs/THEMES.md`), o il colore del tema più vicino all'oro, fatto più chiaro o più scuro finché stacca 3 a 1 dal fondo di
      una barra (l'inchiostro al 9%) sul vetro dei risultati o sul velo della Home; sopra c'è l'inchiostro o il colore di quel
      vetro (`onLamp`). Lo si calcola una volta per tema e sfondo, come `Theme.home`.
    - Chi vive in casa (`person` del patto, `HousePeople.kt`, `HousePerson.kt`) si trova tra le persone, mai tra le cose, anche
      coi contatti spenti: una riga sua col volto, il nome, dov'è («In casa», «Fuori casa» o il nome della zona) e da quando,
      riscritto ogni mezzo minuto, e la freccia, che apre la mappa del telefono con `geo:`, i due numeri e il nome, e
      nient'altro (`HouseMaps.kt`). Volto e tocco sono del contatto che ha tutte le parole del suo nome, se è uno solo
      (`whoLives` in `Search.kt`); senza, un tocco la apre nella sua app, se lei la mostra. Vai apre solo il contatto, mai la
      sua app né la mappa. Con l'interruttore «dove» della fonte spento la riga ha solo il nome e dice che la fonte non dice dove
      si trova, senza freccia. Con l'elenco della casa in memoria queste righe sono le prime tra le persone; senza, arrivano dopo,
      in fondo, con le cose di casa (`Search.aside`), e non spostano quello che c'è.
    - Un contatto ha un volto del suo colore (`Faces.kt`, `FaceTint.kt`: lo stesso nome ha sempre lo stesso colore) e, sotto, il
      tipo del numero come lo scrive Android («Cellulare · 055 123456», `People.kt`).
    - Da Plancia, dalla prima versione dopo la 0.1.38 (la seconda della porta), passano le stanze (le aree di Home Assistant,
      o quella del dispositivo), la luminosità e il volume di quello che myGlass può comandare, brano e artista di un lettore, e
      delle persone il nome; solo col suo interruttore «dove» anche se sono a casa o fuori, la zona, da quando e dove si trovano.
      Non passano: una pagina per una cosa o per una stanza (`opens` e `room_opens` sono sempre 0, quindi con Plancia Vai su una
      plancia non apre niente, e un tocco su una persona senza contatto nemmeno), le foto delle persone, le copertine. Con la
      Plancia 0.1.38, che ha la porta di prima, senza stanze né persone, la ricerca resta com'era: una riga per ogni cosa, nessuna
      plancia, nessuno di casa (lo prova `house-before`, con l'amica fatta come lei). Una Plancia più vecchia non ha la porta, e
      la pagina "Ricerca" dice «Casa: aggiorna Plancia».
  - Quello che un'altra app, o un file, dice di sé passa da `told` (`Told.kt`): solo testo, una riga, 160 segni al più.
  - Quello che le persone scrivono lo si trova in due posti, spenti finché qualcuno non li accende: gli SMS
    (`TextMessages.kt`, `READ_SMS`; le regole in `Messages.kt`, pura, con test) e "Tra le notifiche" (`Noticed.kt` e
    `notices/`), i messaggi di ogni app finché la loro notifica è lì. **Di quello che c'è scritto, e di chi l'ha scritto,
    niente va nel log, su disco, in una copia o a un'altra app**: nel log c'è quanto ci ha messo a leggere gli SMS, e di che
    tipo era un errore. Né al servizio di Android che riceve i testi sullo schermo delle app (Content Capture: sui Pixel lo usa
    Android System Intelligence, GrapheneOS non ce l'ha). Compose gli dà ogni parola che disegna: a ogni avvio mette da sé su
    sì `importantForContentCapture` della sua vista, non chiede a nessuna vista se è importante, e salta solo i campi password,
    non quello che è `sensitiveContent` (letto nei sorgenti di Compose 1.11.2): una vista messa a no non basterebbe. Per questo
    `MainActivity.onCreate` lo spegne per tutta la finestra di myGlass (`setContentCaptureEnabled(false)`, dove Android dice di
    chiamarlo): Compose fa ancora il suo lavoro, e Android lo butta. Letto, non visto: l'emulatore quel servizio non ce l'ha.
    - Si leggono dalla terza lettera (`inMessages`), mai all'avvio né aprendo la ricerca: gli ultimi 10.000 SMS, di mille
      segni al più, e i messaggi di 50 notifiche. Se ne vanno un minuto dopo la ricerca, e subito quando il posto si spegne o
      Android lo nega: dall'heap di Java, che è quello che guarda `messages-gone`. Le parole che Android ha già impaginato per
      disegnarle (la cache di minikin, nella memoria nativa) possono restare finché altre non prendono il loro posto, e lì non
      guarda nessuno. Una loro riga è contenuto sensibile (`MessageRow.kt`): da Android 15 chi condivide lo schermo non la fa
      vedere.
    - Così anche le loro righe, che Compose da solo terrebbe. Lo stato di un elenco ha tutto quello che l'elenco ha mostrato
      per ultimo: quello dei risultati è loro, e non della Home. E dove la Home non si ridisegna, con un'altra app davanti o lo
      schermo spento, quello che stava attorno alle righe le ha ancora com'erano: un minuto dopo la si disegna una volta, dove
      nessuno la vede (`drawUnseen` in `Searching.kt`). Visto nell'heap di myGlass, nell'emulatore.
    - Un messaggio arrivato con un codice, per entrare o per pagare, si trova tre ore dopo (`Codes.kt`, pura, con test:
      `waits`, `hasCode`). Android 17 fa così da sé con gli SMS, per chi non è fidato, e una Home non lo è: il provider li
      lascia fuori finché non sono passate tre ore (`getOtpWhereFilter` in `ProviderUtil.java` di TelephonyProvider, letto
      nel sorgente di GrapheneOS; in Android 15 e 16 fino a QPR1 non c'è). Sotto la 17 lo fa myGlass: salta gli SMS in arrivo
      da meno di tre ore con quello che può essere un codice. Una notifica con un codice, dalla 15, Android la dà nascosta a
      chi non è fidato, ma intera alla Home predefinita, a cui il suo ruolo dà `receive_sensitive_notifications`: lì una riga
      con un codice aspetta tre ore su ogni versione. Un codice qui sono da 4 a 8 cifre, anche a gruppi divisi da uno spazio
      o un trattino, senza altre cifre accanto, o una parola di 5-8 lettere e cifre con almeno una cifra: più largo di
      Android, di cui non si è letto come riconosce un codice (è in ExtServices), così aspettano anche un anno, un numero di
      telefono, «COVID19». Meglio uno in più che uno in meno. Il tempo si legge quando si cerca, come nel resto della
      ricerca: un messaggio torna da sé. Uno con un'ora più avanti di adesso, da un orologio spostato, aspetta anche lui.
      Non visto nell'emulatore: i messaggi della Preview non hanno cifre, apposta.
    - Ogni parola scritta deve cominciarne una del messaggio o di chi l'ha mandato, senza errori perdonati; le parolette non
      contano; un numero da sei cifre in su vale anche se è un pezzo di quello di chi scrive. La riga dice chi (il nome in
      rubrica, se i contatti sono accesi, o il numero coi suoi spazi), il punto del testo in cui c'è la parola (`pieceOf`), e
      quando. Le righe sono due, se si è trovato anche altro (`few`).
    - Il tasto Vai apre una conversazione solo se quello che è scritto sta tutto nel nome o nel numero di chi c'è: non una
      trovata per una parola del testo, né una riga delle notifiche di cui Android non conosce la conversazione (`byGo`).
    - Lo stesso messaggio, come SMS e come notifica, ha una riga sola, tra gli SMS (`isAlso`: stesse parole, stesso mittente,
      entro dieci minuti). Una notifica trovata solo per il nome non ha una riga se la sua conversazione ne ha già una.
    - Chi ascolta le notifiche (`notices/Listener.kt`) sta nel processo della Home: se cade, cade lei, e Android la rifà con
      la stessa notifica ancora lì. Sul main passa soltanto l'oggetto, com'è; lo legge `Notices`, su una corsia sua, ognuno
      dentro un suo riparo (`readEach`: un'altra app può averci messo una classe che solo lei ha). Di una notifica tiene la
      chiave, l'app col profilo, l'ora e se è un messaggio (`Note`, al più 200): quello che dice, e di che conversazione è, lo
      si chiede ad Android di nuovo, per chiave, mentre qualcuno cerca. L'id di una conversazione può dire chi scrive
      (quello di WhatsApp il numero, dice una revisione: non verificato qui), e così il pezzo della chiave che sceglie l'app,
      il tag: la chiave resta solo finché "Tra le notifiche" è accesa e Android le porta. Un riassunto di gruppo non è un
      messaggio (`isMessage`).
    - È collegato finché qualcuno lo vuole (`Use`: adesso solo la ricerca; chi altro ne ha bisogno aggiunge un valore). Spento
      gli si dice di smettere (`requestUnbind`), e riacceso di tornare: la concessione in Android resta. Finché `search.json`
      non è letto non si sa, e non si fa niente (`Kept`, pura, con test).
    - Un tocco su una riga delle notifiche apre la conversazione, se Android la conosce; se no quello che aprirebbe la
      notifica: è l'unico `PendingIntent` di un'altra app che myGlass manda (`Notices.open`), e come si chiede cambia con la
      versione di Android (`startMode`); se nemmeno quello, l'app.
    - A un'app arrivata da un file Android può negare SMS e notifiche senza chiedere niente a nessuno ("impostazioni con
      limitazioni"). Dopo un no (non mentre la domanda è sullo schermo: `Sources.waits`) la riga che li propone apre la pagina
      "Ricerca", dove una volta sola c'è cosa fare e il tasto per la pagina dell'app (`Asking.guarded`, `Sources.stuck`). La
      voce nei tre puntini di quella pagina c'è solo dopo che Android ha detto di no (visto nell'emulatore, con Android 15 e
      17).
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
  - File, musica e contatti sono spenti finché qualcuno non li accende, dalla pagina "Ricerca" o dall'ultima riga dei
    risultati; allora Android chiede (`MANAGE_EXTERNAL_STORAGE`, sulla sua pagina, e `READ_CONTACTS`), e tornando indietro la
    ricerca è com'era. Senza permesso la fonte non c'è, e basta: quando Android lo toglie chiude myGlass, che riparte
    senza. Casa la permette la sua app, in una pagina sua. Un APK apre la sua cartella: installarlo vorrebbe un altro permesso.
  - Le app da scaricare sono in `assets/fdroid.tsv` (tutte quelle di F-Droid, 5140 il 23 dicembre 2026, 251 KB
    nell'APK), fatto da `tools/fdroid/make_list.py` con l'indice di F-Droid. **Si rifà prima di ogni versione**: si
    lancia a mano il workflow **F-Droid list**, si guarda sul ramo `ci/fdroid-list` cosa è cambiato, e si copia da lì in
    `app/src/main/assets/` (`git fetch origin ci/fdroid-list && git show FETCH_HEAD:fdroid.tsv > …`). Se manca o è
    rovinato non ci sono app da scaricare, o ce ne sono meno, e il resto si trova come sempre. Da sé parte solo su `main`,
    quando cambiano lo script o il workflow: le corse sono una alla volta, e un'unione di `main` in un altro ramo fermava
    quella di un altro.
    L'ordine dell'elenco è quanto un'app è conosciuta, per quello che l'indice lascia capire (`known`: gli anni, una
    pagina per i traduttori, un sito…; i download lì non ci sono). La ricerca parte da quel posto, e chi è trovato peggio
    scende (`down` in `Listed.kt`): un'app che conoscono tutti passa davanti a una parola nel nome di un'altra.
  - Le icone delle app da scaricare (0.7) sono nell'APK, `assets/fdroid-icons.pack`, per le prime `ICONS` = 3500 app
    dell'elenco: scaricate durante la ricerca, F-Droid vedrebbe quasi tutte le ricerche (scelta dell'utente). Il 23
    dicembre 2026: 3191 icone, 6,81 MB; tutte le 5140 app sarebbero 4724 icone e 10,08 MB (oltre 8 MB si chiede
    all'utente, e `IconPackTest` si ferma). Con loro l'APK di release pesa 12,00 MB (la 0.6.0 ne pesava 5,12). Le fa il workflow **F-Droid list** con `fdroid.tsv`, e si copiano con lui
    (`git show FETCH_HEAD:fdroid-icons.pack > app/src/main/assets/fdroid-icons.pack`, e `F-Droid-icons.tsv` in `licenses/`):
    WebP 112 px con trasparenza, qualità 80; in cima un indice di testo (`F-Droid icons\t<giorno>\t112`, poi
    `pacchetto\tbyte\tlicenza` per immagine e una riga vuota), poi le immagini in fila. Nell'APK non è compresso
    (`noCompress`): `search/PackedIcons.kt` legge ogni immagine dov'è (`Os.pread`), e l'indice la prima volta che serve.
    `licenses/F-Droid-icons.tsv` dice di ognuna pacchetto, licenza dell'app, sorgente e da dove viene; le app con
    NonFreeAssets (i loro disegni non hanno la licenza dell'app) ci sono come escluse, e tengono la lettera come quelle
    senza icona nell'indice (45 e 264 delle prime 3500). La pagina Licenze lo dice in una riga, coi marchi. Le immagini le
    fa Pillow 13.0.0, solo nel workflow: in un venv, fissato con gli hash in `tools/fdroid/requirements.txt`, mai
    nell'app. Lanciato a mano con `icons` (un numero di app), il workflow misura e non pubblica: in fondo al log, ogni 250
    app, quante icone e quanti MB.
    Il segno della riga è `search/DownloadMark.kt`: l'icona, o la prima lettera nella forma delle icone sul fondo `hint`,
    che tiene anche sulla riga evidenziata; l'icona arriva sopra la lettera in `Motion.STAND` e niente si sposta; piatta
    anche coi temi di vetro; TalkBack legge la lettera e non l'icona. `search/DownloadIcons.kt` prende le immagini da
    `IconPictures` (qui `PackedIcons`) solo per le righe in vista, lontano dal main thread, le legge piccole (`sampleOf`,
    mai oltre 4096 px) e le disegna con `IconArt.colour` grandi quanto si disegnano; le ultime 40 restano, e vanno via con
    l'elenco un minuto dopo la ricerca.
  - Un negozio ha una riga solo se porta davvero a qualcosa (`Stores.kt`, dai loro sorgenti): il nuovo F-Droid apre la
    ricerca vuota, e le parole vanno negli appunti; Aurora Store apre solo la pagina di un'app; quello di GrapheneOS,
    Obtainium e Accrescent niente. Nell'emulatore non ce n'è nessuno.
  - Il web. La riga che lo apre nel browser ha l'icona del browser del telefono, e gli altri browser, con le app che cercano
    sul web, stanno sotto "Mostra altri", ognuno con la sua (`webSearches` in `Outside.kt`, `Found.Web.with`). Dove cerca
    (dal 26 dicembre 2026, richiesta dell'utente: niente DuckDuckGo, e niente motore scelto da myGlass, «così F-Droid non dice
    nulla»): col motore di ricerca scritto a mano nella pagina "Ricerca", se c'è; se no col motore del browser, a cui le
    parole vanno con `ACTION_WEB_SEARCH` (`WebSearch.asks`), e la riga non nomina nessun motore («Con Vanadium», e sulle
    righe degli altri «Col suo motore di ricerca»); se no da nessuna parte: la riga dice «Scegli un motore di ricerca» e apre
    la pagina "Ricerca" sul campo, con la tastiera (`show(Group.Web)`; anche Vai). Senza motore scritto gli altri browser che
    non prendono le parole non hanno una riga (`lookingWith`, `WebRowsTest`); il motore scritto si apre solo in un'app che
    apre le pagine (`WebSearch.browses`): una che prende solo le parole, come l'app Google, cerca col suo. Il browser
    dell'emulatore (WebView Shell) non le prende.
    - Il campo «Motore di ricerca» (`EngineBlock` in `ui/SearchScreen.kt`, sotto le fonti, solo con il web acceso; vuoto
      all'inizio): l'indirizzo dei risultati di un motore, con `%s` dove vanno le parole (es. una SearXNG). Regole in
      `SearchEngine.kt` (puro, `SearchEngineTest`): indirizzo intero, al più 2048 segni, senza spazi né segni di controllo, né
      `@`, `%` o `\` prima del percorso, porta da 1 a 65535; solo `https`, o `http` per un indirizzo di casa (`home`: il
      telefono, 10/8, 172.16/12, 192.168/16, 169.254/16, 100.64/10 di Tailscale, `::1`, fc00::/7, fe80::/10, un nome di una
      parola sola, e i nomi che finiscono in .local, .lan, .home, .home.arpa, .internal, .intranet, .private, .corp o
      .localhost; un host con lettere o cifre non ASCII non è mai di casa); `%s` dopo l'host. Un host la cui ultima parte
      "finisce in un numero" (tutta cifre, o `0x…`) il browser lo legge come IPv4 (standard URL, come Chromium: parti ottali
      con lo zero davanti, esadecimali, meno di quattro, punto finale tolto, e dopo aver reso ASCII cifre e lettere come
      ８ e ｘ): va bene solo scritto in quattro parti decimali ASCII senza zeri davanti (tranne "0"), ogni altra forma si
      rifiuta (`http://0x08080808/`, `http://134744072/`, `http://010.010.010.010/`, `http://8.526344/` sono 8.8.8.8, che
      prima passavano per «di casa»; trovato dalla revisione del 27 dicembre 2026). Un nome di una parola non può essere
      tutto cifre né `0x…`. Le parole vanno al posto di ogni `%s`, scritte come in un indirizzo
      (`WebPlaces.encoded`). Si salva in `search.json` (`Choices.engine`, quindi anche nelle copie) solo quando quello che è
      scritto va bene; sotto il campo cosa non va, o cosa apre la riga. Svuotato, il campo lo toglie. Non va mai nel log, e
      myGlass non lo raggiunge: lo apre solo il browser (`ACTION_VIEW`, `CATEGORY_BROWSABLE`, il pacchetto del browser). Con
      la tastiera su, Compose tiene in vista solo il campo, appena sopra la tastiera, e la riga sotto restava dietro (visto in
      CI: sopra la tastiera di Android 15, sotto il bordo dello schermo con Android 17, dove la tastiera dell'emulatore è solo
      la sua barra): il campo e la riga stanno in una colonna sola, portata in vista quando la tastiera si ferma e ogni volta
      che la riga cambia (`KEYBOARD_STILL_MS`).
    - Chi prende `ACTION_WEB_SEARCH`, letto nel sorgente il 26 dicembre 2026: Chromium (`chrome/android/java/AndroidManifest.xml`)
      lo dà alla sua `SearchActivity` (`IntentOrigin.WEB_SEARCH`, `SearchManager.QUERY`), che mette le parole nella sua
      casella, tutte selezionate, e cerca al primo Invio col motore predefinito del browser (`SearchUiCoordinator.beginQuery`:
      non cerca da sola). Vanadium (GrapheneOS/Vanadium, commit 112d89e del 17 dicembre 2026) tiene quel filtro: la patch 0163
      gli aggiunge GLOBAL_SEARCH, la 0166 apre WEB_SEARCH in incognito se è scelto "apri i link in incognito", la 0124 mette
      DuckDuckGo come motore predefinito (scelta del browser, non di myGlass). Cromite (uazo/cromite, patch
      `Enable-share-intent.patch`, letta il 27 dicembre 2026; nel suo APK 153 il manifest dice lo stesso) dà WEB_SEARCH anche
      al suo `IntentDispatcher` (`ChromeLauncherActivity`), che manda le parole a `SharedIntentShareActivity`: un foglio con
      l'indirizzo della ricerca nel motore del browser e "Apri" / "Apri in incognito" (in incognito da solo, se scelto). Con
      due attività dello stesso browser per le parole, l'intent col solo pacchetto (`setPackage`, com'era anche in `main`)
      faceva chiedere ad Android quale, con la sua finestra (visto in CI con Android 15 e 17): le parole vanno alla prima
      attività che Android elenca per quell'app (`WebSearch.words`, `setClassName`). Lo prova `browser-words` con Cromite.
    - «Mostra risultati dal web» (`Group.FromWeb`, `Found.FromWeb`, `WebBlock.kt`) sta in fondo a tutto, accesa dall'inizio e
      spenta dalla pagina "Ricerca", che dice ogni volta cosa manderebbe e a chi. **Il web si chiede solo con un tocco**, su
      quella riga o su «Riprova» dove non ha risposto: mai a ogni lettera, mai all'avvio, mai in disparte, né col tasto Vai
      (`byGo`). Un tocco vale per quello che c'è scritto in quel momento: cambiato il testo, quello che era arrivato se ne va
      e la riga torna a chiedere (`WebAnswers.keep`). Vale un tocco solo su una riga ferma da mezzo secondo, con le stesse
      parole e con niente di cambiato attorno (`Knock`, con `Calm`): così anche le righe di quello che arriva, che può
      comparire sotto un dito.
    - Cosa esce: quello che è scritto, 200 segni al più, solo a Wikipedia, solo in HTTPS, e solo gli indirizzi che lascia
      passare `WebPlaces.mayAsk`. Due richieste insieme alla Wikipedia del telefono (in italiano su un telefono in italiano, se
      no in inglese), tutte e due a `/w/api.php`: i titoli che suggerisce (`action=opensearch`, 8 al più, coi reindirizzamenti
      risolti) e le sue prime tre pagine (`generator=search`); poi al più tre immagini, di `thumb.wikimedia.org` o
      `upload.wikimedia.org` (sempre sotto `/wikipedia/`). Wikipedia dà le sue su `thumb.wikimedia.org` (visto il 26 dicembre
      2026: fino ad allora myGlass le lasciava passare solo da `upload.wikimedia.org`, e non ne arrivava nessuna), con in fondo
      tre parole che dicono da dove le ha date (`utm_source=it.wikipedia.org`, `utm_campaign=api`, `utm_content=thumbnail`):
      uguali per tutti, all'immagine non servono, e non escono (`WebPlaces.picture`). Sono larghe 250 punti: Wikimedia le dà
      solo in certe larghezze (20, 40, 60, 120, 250, 330, 500, 960 e più), e a un'altra risponde 429 (T360589). Lo User-Agent
      è `myGlass/<versione> (+https://github.com/SirioNero/myGlass)`; niente cookie (se il processo ne ha un gestore non si
      chiede niente), niente cache, niente Referer, niente id, nessun reindirizzamento seguito, e ogni connessione si chiude
      appena letta la risposta (`Connection: close`: Android la terrebbe aperta cinque minuti).
    - Limiti: 5 secondi dal tocco per tutto, immagini comprese (`WEB_WAIT`); al più 16 KB i titoli, 64 KB le pagine, 512 KB
      un'immagine, che non si legge oltre 4096 punti di lato; tutto fuori dal main thread. Il testo che arriva passa da `told`.
    - Niente su disco. In memoria finché quello che è arrivato è sullo schermo (`DisposableEffect` in `Results.kt`), immagini
      comprese. Nel log solo il tipo di un errore (`WebTrouble`, la classe, e di una risposta che non era quella chiesta
      il suo codice) e quale delle richieste era, e quante delle immagini sono arrivate (`picturesSaid`): mai parole,
      indirizzi o titoli.
    - Cosa si vede (`webFound`): una scheda, la prima pagina, col titolo, cosa è, le prime frasi e l'immagine, e sotto in
      piccolo «Wikipedia»; le altre due pagine con la loro immagine; e i titoli suggeriti che non sono già fra le pagine (al
      più 4; se le ripetono tutti, niente suggerimenti), con in grassetto quello che aggiungono e un tasto che li scrive nel
      campo. Un tocco apre la pagina nel browser. Il posto di un'immagine c'è dal primo fotogramma, e una che non arriva è un
      foglio. La riga dice «Manda “…” a Wikipedia».
    - Senza rete (modalità aereo, nessuna connessione, il permesso Rete di GrapheneOS spento per myGlass) il blocco dice che
      il telefono non arriva a internet e cosa guardare, con «Riprova»: lo capisce dall'errore, senza `ACCESS_NETWORK_STATE`.
    - La rete la usa una parte sola del codice, `search/Web.kt` (`HttpsURLConnection`, nessuna dipendenza nuova), e
      `NetworkTest` guarda che resti così, con le sue difese e col solo `INTERNET` nel manifest.
    - I termini, letti il 26 dicembre 2026: Wikimedia vuole uno User-Agent con un contatto e chiamate misurate, e i testi sono
      CC BY-SA (per questo «Wikipedia» sotto la scheda). Wikipedia è libera: F-Droid non ha niente da segnare.
    - Il gruppo `web` della Preview della release lo prova, e quello del debug ne fa le foto (vedi "Build").

## Prossimi passi

Il lavoro in corso, coi compiti pronti per gli agenti, è in `.claude/STATO.md`.

Numeretti delle notifiche.

Difetti noti:
- Ripristinando un backup su un telefono nuovo, le icone delle app non ancora reinstallate spariscono dalla Home
  dopo 2 secondi (`MainActivity.kt`). "Tutto in un file" dice prima quante sono.
- Una foto tolta dallo sfondo o da un widget resta nella cartella dell'app (`files/photos`).
- Con due icone dello stesso pacchetto, un cambio di icona può far seguire quella sbagliata (`apps/Follow.kt`).
- Dopo un ripristino di Android su un telefono nuovo le scorciatoie di un'app non ancora reinstallata lasciano la Home,
  come le sue icone: finché l'app non c'è Android non le dà (`apps/Pins.kt`, `settle`).
- Il menu di un'app nell'elenco di tutte non ha le sue azioni: le ha solo quello della sua icona sulla Home.
- Con più icone uscite da un dock rimpicciolito, se una mano sposta o toglie la prima, o toglie un'app dal dock, un dock di
  nuovo grande non riprende neanche le altre: restano sulle pagine (`sure` in `home/HomeLayout.kt`). Non si perde niente.
- Dopo aver scelto un'altra griglia, spostare un'icona o cambiare la misura di un widget fa dimenticare di solito dov'erano
  anche le cose che quella griglia aveva spostato e nessuna mano ha toccato: tornando a quella di prima restano dove sono,
  col loro posto libero (sempre `sure`: rifà i posti con la misura nuova del widget, e crede spostato a mano chi non è dove
  andrebbe adesso). Non si perde niente, e se il widget riprende la sua misura prima di cambiare griglia tornano tutte.
- Se Android chiude myGlass mentre un widget di un'altra app ha davanti le sue impostazioni, dopo quel widget non è sulla
  Home e niente lo dice: va aggiunto di nuovo (`adding` in `guest/Guests.kt` sta solo in memoria; letto, non provato).
- Con la 0.6.0 il vetro messo dal menu dietro un widget di Fossify Calendar ha avuto sul telefono una tinta gialla, poi
  andata via da sola. Non riprodotto: nessuna corsa, letti il diff dalla 0.5.0 di `glass/`, `guest/`, `ui/Theme.kt` e Fossify.
- Dopo Indietro, o un tocco fuori, il menu resta composto per circa mezzo secondo, finché la copia non è tornata giù
  (`Growth.goes`), e intanto prende i tocchi: quelli sulla sua scheda (le righe non fanno più niente), e il gesto
  dell'elenco non parte (`busy` in `Stage`).
- In un tema scuro la placca scura di un'icona vecchia può stare vicina al pannello di una cartella aperta: è del colore
  del suo disegno, e niente la tiene lontana da lui (fino alla 0.6 la placca era del tema, e `BuiltInThemesTest` la voleva
  a 1,1:1 dal vetro del tema al 92% sopra il nero, `TOLD`). Di 285 vecchie di F-Droid, sotto Scuro 118 stanno sulla
  scura: 49 sono a meno di 1,1:1 da quel vetro (`#36404F`), 6 dal pannello com'è nella foto `apps-dark-folder`
  (`#232B36`; 20 sotto 1,2:1). Da quel vetro sotto Laguna sono 20, sotto Monokai 25, sotto Velluto 2. Tenuto così (26
  dicembre 2026): la forma la tiene il filo di luce del bordo.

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
    `-f 'inputs[only]=guests'` (più di uno: `'inputs[only]=start phone'`; senza `only`, tutti tranne quelli che scaricano
    qualcosa, le app vere (`apps…`) e un browser (`browser`), e `memory-collections`, che partono solo col loro nome:
    `BY_NAME` in `preview-release.py`). Un nome che non c'è ferma la corsa subito, e dice quali ci sono.
  - Le foto del debug sono in sette gruppi, che `only` prende allo stesso modo (`look`, `phone` e `web` ci sono anche nella
    release: senza `variant` sono le foto). Ognuno comincia da myGlass appena installata:
    - `themes`: la pagina della prima volta, la Home di ogni tema e, di quelli dopo i primi tre, elenco, ricerca (di Carta è
      in `library`) e Aspetto con la riga dei temi.
    - `library`: l'elenco delle app, la ricerca, il cambio di pagina, anche a metà strada sotto un dito fermo, la pagina
      Misure, e la ricerca in focus, vuota, con due risultati e con tanti, sotto Chiaro, Scuro, Carta e Monokai, e sopra una
      foto di tono opposto, poi col menu di un'app e coi caratteri e lo schermo più grandi che ci siano: `focus-*.png`. Di
      ognuna anche la strada, sotto un dito fermo (`focus-*-half-1…3.png`); quella in giù è con qualcosa di scritto
      (`search-away-*.png`). Prima, lo spazio privato fatto dalla shell, in fondo all'elenco, aperto, bloccato e riaperto
      sotto Scuro e Chiaro, e il suo orologio trovato dalla ricerca accanto a quello del telefono (`space-*.png`); poi va via.
      Alla fine le raccolte, sotto Scuro e Chiaro: in cima e in fondo (`collections-*.png`), «Chiamate e messaggi» aperta
      tenendo il suo vetro dove sarebbe la quarta app e richiusa con Indietro (`collection-*.png`), poi l'elenco dalla A alla
      Z dal campo, scorso, toccato in fondo alle lettere, di nuovo alle raccolte con Indietro e con «se» scritto
      (`a-to-z-*.png`). Col menu di Orologio tenuto su una raccolta e di Contatti nella raccolta aperta, anche sotto Laguna,
      che ha le icone di vetro (`collections-menu-*.png`, `collection-menu-*.png`).
    - `look`: le scelte di Aspetto sotto Carta, Scuro e Ambra, con le foto che disegna `.github/photo.py`; la Home di
      Chiaro sopra quella foto, com'è e scurita, e quella di Scuro sopra la foto scurita, dove la lastra che arriva è il velo
      con le scritte bianche; con "Segui il telefono" e quella stessa foto, tre foto subito dopo che Android va scuro e tre dopo
      che torna chiaro, `follow-*`, solo da guardare; "Regola" con Chiaro sopra la foto scura, `laid-light-dark.png`; la
      forma scelta per le icone anche nella ricerca; "Regola", la Home in modifica e Aspetto coi caratteri più grandi che ci
      siano: `laid-large.png`, `edit-large.png`, `look-large.png`, e il gruppo "Sfondo", `look-large-wallpaper.png`. «Offri un
      liquore a Binks» aperto sotto Carta, con Lightning e senza un portafoglio, e con Lightning sotto Scuro: `look-binks*`. Le Home
      sopra una foto con le cartelle, che fino al 26 dicembre 2026 faceva lui, sono in `turned` e `veiled`: chi le vuole tutte
      chiede `look turned veiled`.
    - `turned`: le Home girate `turned-*`, sotto Chiaro, Carta e Scuro: com'è, una cartella aperta, l'elenco, i risultati, la
      ricerca in focus, vuota e con qualcosa di trovato (`-focus` e `-focus-found`), e sotto Chiaro col menu di un'app
      (`-focus-menu`), la modifica, la pagina Widget e l'editor, e in `turned-lamp*` una notte con una lampada accesa proprio
      dietro «Cerca»; un quadrante coi secondi e il mese, `turned-accent.png`; la pagina Widget e l'editor anche sullo sfondo di
      Scuro e di Carta, `gallery-*` e `editor-*`, e con l'ora scelta, `*-editor-part.png` e `editor-part-*.png`.
    - `veiled`: quelle col velo delle pagine, `veil-*`, Scuro e Monokai sopra la foto scura e Chiaro sopra una chiara con dentro
      un bosco scuro, `photo.py day`: com'è, una cartella aperta, l'elenco, i risultati, la ricerca in focus, la modifica. E
      `names-on-light.png`, Chiaro sopra la parte di quella foto dove il bosco non c'è: l'alone dei nomi lì è quello leggero.
    - `phone`: sotto Monokai la ricerca, il menu di un'app e la Home in modifica; Aspetto dei primi tre temi, la pagina
      Widget e l'editor, un'icona trascinata; e quello che ogni tema dà al telefono: blocco schermo, impostazioni rapide,
      Impostazioni.
    - `web`: i risultati del web, con la rete dell'emulatore, per «monte bianco»: la riga che li chiede, con la tastiera e
      senza (`web-*-ask*.png`), mentre chiede se l'emulatore la disegna allora (`-asking`), quello che è arrivato sotto Chiaro
      e Scuro, e più giù (`-more`); in modalità aereo, `web-offline*`; coi caratteri e lo schermo più grandi, `web-large*`.
      Cosa c'è lo decide Wikipedia. Prima di ogni tocco l'orologio va all'ora vera: fermo al 23 dicembre 2026, un
      certificato fatto dopo non sarebbe ancora valido. Poi il motore di ricerca scritto a mano, sotto Scuro e Chiaro: la
      riga che lo chiede (`web-engine-*-row`), la pagina "Ricerca" aperta da lei sul campo vuoto con la tastiera
      (`web-engine-<tema>`), mentre si scrive `https://search.example.org/search?q=%s` (`-writing`), dopo Fatto (`-written`,
      la pagina dice cosa apre la riga) e la riga dopo (`-row-written`); poi myGlass si ferma e `search.json` va via.
  - Nei risultati del debug le foto dei gruppi stanno tutte insieme (due con lo stesso nome fanno una corsa rossa), e i testi
    sono uno per nome, con la parte di ogni gruppo sotto il suo: `crash.txt`, vuoto se ogni gruppo è arrivato in fondo
    e myGlass non è mai caduta (un gruppo in cui è caduta finisce le sue foto, poi è rosso, e dice cosa è caduto e dove,
    come i controlli della release), `log.txt`, `memory.txt`… In `timings.txt` c'è quanto è durato ognuno: il 26 dicembre 2026 `turned` da 10 a 11 minuti, gli altri da
    5 a 9, e la corsa intera da 13 a 15 (con un emulatore solo erano 40). Un gruppo è pensato per 17 minuti al massimo, e oltre la
    corsa avvisa: le foto che vengono dopo vanno in uno nuovo, una funzione di `preview.sh` col suo nome in `groups`.
  - Una Preview per ramo: una nuova ferma solo quella in corso dello stesso ramo. I risultati vanno su
    `ci/preview-<ramo>`, riscritto a ogni corsa, anche da quella di un gruppo solo; nel nome del ramo ogni carattere
    che non è lettera, cifra, punto o trattino diventa `-` (`feature/app-widgets` → `ci/preview-feature-app-widgets`).
    Il messaggio del commit dice quale codice è stato provato, e quale `only`. Il vecchio `ci/preview` non si usa più.
    Un ramo di lavoro chiamato `ci/preview-x` verrebbe riscritto dalla Preview del ramo `x`.
  - Tre lavori: `build` compila l'APK, una volta sola; un emulatore per ogni gruppo, tutti insieme, lo
    installa senza Gradle e solo se lo SHA-256 è quello di `build`; `publish`,
    il solo che scrive nel repository, mette tutto in un commit. Un gruppo che fallisce o si ferma non ferma gli altri
    e la corsa finisce in rosso, coi risultati di tutti. Senza APK si pubblica solo `build.log`.
  - Con la release `build` compila anche "l'amica", `tools/friend/`: un'app che c'è solo negli emulatori, e che dà alla
    ricerca quello che le danno le app degli altri, fatto bene e fatto male. È un progetto Gradle suo (`./gradlew -p
    tools/friend`), col catalogo di versioni e il wrapper di myGlass, senza R8, firmato con la stessa chiave usa e getta. I
    controlli la installano loro (`a_friend`), e nel log scrive chi le chiede qualcosa (etichetta `Friend`). Ha delle
    conversazioni: una pubblicata tre volte, una con una foto enorme data per indirizzo, una che Android tiene solo per una
    notifica. E fa come Telegram, anche col suo codice, se glielo si dice (`friend_says`). Aperta per averla (`house_is`) ha
    anche una casa, che è una fonte intera (`House.kt`): con un cancello, un garage e una serratura per cui offre un verbo, una
    luce che non dice mai di essersi accesa; e sa non rispondere, lanciare errori, morire mentre fa qualcosa, avere tremila
    cose o nomi di un milione di lettere, e conoscere un'altra myGlass e non far entrare nessuno. `Reader.kt` preme un tasto come TalkBack, senza un dito.
    La sua casa ha anche stanze, con le luci, una cassa che suona e un termometro, e chi ci vive: chi in casa, chi in palestra
    con la sua posizione, e con `house-untold` nessuno dice dove si trova. Con `house-slow` risponde quasi quanto myGlass
    aspetta e non ha niente finché non le si chiede di guardare: così l'elenco arriva dopo le altre righe. Con `house-before`
    è come le fonti prima delle stanze e delle persone, la Plancia pubblicata: le colonne di allora, nessuno che ci vive,
    niente `where`, e nessuna risposta a `lights`. E apre `geo:`:
    negli emulatori non c'è una mappa, e la freccia di una persona ne vuole una. Per questo, dove è installata, myGlass la conta
    tra le mappe (`AppKind.Maps`), e così l'estranea e l'impostora.
  - Per i gruppi della casa `build` la compila altre due volte, con un'altra chiave: "l'estranea", che ha un nome suo, e
    "l'impostora", che ha quello di Plancia. E scarica la Plancia pubblicata, `Plancia-debug.apk` della sua ultima Release,
    quella che il suo README dice di installare: resta com'è, con la sua firma, che è come myGlass la conosce. Sta nella cache
    come l'APK pubblicato di myGlass; se manca, `plancia.txt` dice perché e il suo controllo è `not seen`.
  - Finito lo script, la Preview chiude l'emulatore da sé, a forza se resta (una volta ha risposto "bye bye" ed è
    rimasto: la corsa non finiva più). Rete di sicurezza: il passo dell'emulatore si ferma dopo 35 minuti nella
    release e 25 nel debug, sotto i 45 e i 35 del job, e quello che c'è viene pubblicato. Il colore lo decide lo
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
      pagina Widget e un'app dall'elenco vanno nella pagina dopo, e la Home ci va da sola; qui per lo stesso motivo),
      `chosen-later` (myGlass chiusa da Android, `am kill`, mentre il suo selettore di file è davanti: la copia è lo stesso
      nel file scelto, un tema aperto da un file è messo, e la pagina è di nuovo lì; e dalla pagina della prima volta,
      lasciata per un'altra app e ritrovata col tasto Home, due volte com'era e una con myGlass chiusa intanto da Android, la
      copia scelta è letta, `chosen-later-first.png`. Con quello
      delle foto non si prova: lascia vedere myGlass dietro, e chi si vede Android non lo chiude).
    - `home`: `own-entry` e `own-entry-home` (myGlass è tra le app; la sua icona, nell'elenco e sulla Home, apre
      Aspetto senza un'altra `MainActivity`), `theme-light`, `theme-dark`, `theme-monokai`, `widget-ready`,
      `widget-made`, `restart`, `update`, `widget-edge`, `theme-import`, `theme-delete`, `licenses` (le tre licenze; la X,
      disegnata da 40 dp, ha posto per un dito, e la licenza scelta lo dice a chi si fa leggere lo schermo), `measures` (la pagina
      Misure registra mentre l'elenco delle app si apre e se ne va: la Home non si ricompone e non nasce nessuno shader),
      `menu-moves` (la stessa pagina mentre il menu di un'app viene e se ne va con Indietro: la Home si ricompone solo quando
      viene e quando va, i suoi riquadri non più di una volta, e non nasce nessuno shader; foto `menu-moves-open.png`),
      `widget-bare` (sullo sfondo di Monokai, il solo dei nove che nella prima Home chiede una lastra, con una Home scritta
      a mano in `settings.json`: sopra i nastri colorati la Batteria e Oggi, affiancati, ce l'hanno tutti e due perché ne ha
      bisogno Oggi (foto `widget-bare-ribbons.png`), e alla Batteria resta mentre un dito tiene Oggi, `widget-bare-held.png`;
      ce l'ha l'orologio grande tre righe più in basso del suo posto, con le parti 16 dp più dentro. In una pagina sua, al
      suo posto, l'orologio non l'ha e comincia sulla linea della prima colonna di icone; in un'altra una Batteria sola,
      dov'era con Oggi accanto, nemmeno. La lastra si riconosce dal bordo: il salto di luce più netto tra due punti vicini,
      `rim`. Mentre Oggi è in mano no, perché la Home è in modifica e lì anche un widget nudo ha un filo: si guarda che
      dentro la luce sia la stessa, `light_in`),
      `widget-glass` (il menu della Batteria le toglie il vetro, che un force-stop non riporta, e glielo rimette; quello di
      Oggi accanto resta: foto del menu e della Home dopo), `widget-ground` (nell'editor l'orologio grande ha «Solo se
      serve» tra gli sfondi, con sotto cosa vuol dire, ed è disegnato senza lastra, foto `widget-ground-editor.png`; con
      «Vetro» la lastra c'è, e ci sono colore e trasparenza da scegliere).
    - `memory`, la memoria delle immagini (vedi sopra). A ogni tappa `dumpsys gfxinfo` dice quanti MB myGlass ha sulla
      scheda grafica, di che tipo, quanti non servono a nessuno ("to spare": Android li toglie quando gli pare) e quali
      superfici ha: una riga per tappa in `memory.txt`, e tutto quello che è stato detto in `memory-<tappa>.txt`.
      Nell'emulatore la scheda grafica non c'è, e `dumpsys meminfo` alla voce Graphics dà 0. I tetti sono scritti sopra
      quei controlli (`TOUR`, `HELD`, `AWAY`, `USED`, `LEFT`, `GROWN`), in MB per lo schermo dell'emulatore: quello
      trovato il 24 e il 25 dicembre 2026 e fino a un quinto in più. In dodici corse, sette con Android 15 e cinque con
      la 17, una tappa in cui niente si muove cambia di meno di 2 MB, e una presa con una pagina a metà strada di meno
      di 4: un'immagine grande quanto lo schermo, che è quello che i tetti devono trovare, sono 9,9. Le lettere stanno su
      fogli loro, da 2 MB l'uno (una volta, dall'avvio, da 4): ogni grandezza in cui una lettera si vede è un disegno in
      più, e la Home che si allontana ne ha una nuova a ogni fotogramma. Pieno un foglio ne arriva un altro, che poi se ne
      va da solo.
      `memory-tour` (la Home appena partita, l'elenco delle app, Aspetto, "Regola", la pagina Misure e di nuovo la Home;
      poi ancora Aspetto con le animazioni accese, quando una pagina è a metà strada, con tre foto del passaggio da
      guardare, `memory-look-moving-1…3.png` e `memory-back-moving-1…3.png`: mai più di 33 MB, erano 51, e tornati sulla
      Home non più di 17 ancora in uso. In "Regola" l'immagine sotto le dita sta solo sulla scheda grafica: Android 17
      la conta con le altre, e lì sono 34 MB, Android 15 la dà a parte, e sono 24; il controllo la toglie dal conto e la
      guarda da sola, mai più grande dello schermo. E della pagina Misure legge la riga dello sfondo, che deve dire le
      immagini che la Home tiene: `memory-measures.png`), `page-whole` (Aspetto è intero mentre viene e mentre se ne va:
      nelle sei foto di quel passaggio, e in altre quattro della chiusura con Android cento volte più lento,
      `page-whole-going-1…4.png`, perché a sparire ci mette meno che a venire, e nelle prime a metà strada non lo si vedeva
      quasi mai. Dove si vede il titolo si vede altrettanto la X, che sta all'altro capo della stessa riga: prima di
      `using null` del titolo c'era l'80% e della X niente. Se mentre viene, o mentre se ne va, nessuna foto lo trova a metà
      strada è `not seen`, e dice quale delle due. Visto cadere su un ramo di prova col taglio rimesso solo in chiusura: del
      titolo l'87 e il 42%, della X niente), `memory-menu` (col menu di un'app aperto, sulla Home e nell'elenco delle app,
      e dopo: solo numeri. Nelle prime corse, con Android 15 e 17, col menu aperto al più 0,2 MB in più che senza, perché la
      lastra non è un'immagine sua; foto `memory-menu-open.png` e `memory-menu-list-open.png`), `memory-folder` e
      `memory-guest` (con le cartelle, una aperta,
      e con un widget di un'altra app: solo numeri), `memory-wallpaper` (myGlass anche come sfondo del telefono: con
      un'altra app davanti niente di suo disegna più sulla scheda grafica e lì restano meno di 20 MB, erano 51; e dietro
      il blocco schermo lo sfondo c'è ancora, `memory-wallpaper-lock.png`: lo si guarda sotto l'orologio, che senza
      notifiche è grande mezzo schermo, e dove lo si guardava prima cambiava la misura con le sue cifre. Tre foto prese
      mentre lo schermo si accende, `memory-wallpaper-lock-wake-1…3.png`, sono solo da guardare: uno sfondo che
      arrivasse dopo il blocco schermo si vedrebbe lì, con l'orologio sul niente. E anche qui, dove Android non dice a
      myGlass che non si vede più, le icone di un tema provato e lasciato se ne vanno con un'altra app davanti: di 48 ne
      restano 20, e senza `onStop` tutte e 48).
    - `memory-long`, che con quelli sopra passerebbe i 12 minuti: `memory-use` (cinque giri di una persona sulla Home:
      l'elenco, le pagine, una cartella, un altro tema; dopo il quinto non più di 40 MB, erano 56. E quello che un giro
      lascia, che un giorno di giri ammucchia: di quello che è ancora in uso, cioè tutto meno il "to spare", non più di
      0,5 MB oltre il primo giro, dove due corse sono uguali entro 0,1; e di tutto non più di 1,2 oltre il secondo,
      perché il "to spare" va e viene di 0,6, una texture, e dopo il primo giro di più. Un foglio di lettere in più non
      conta, solo se è proprio quello, `sheets_more`: in due corse su nove ce n'era uno per un paio di giri. Con l'ombra
      delle icone sfocata a ogni grandezza erano 2,5, 2,8 e 1,6 del primo conto e 2,0, 2,0 e 1,1 del secondo: l'ultima di quelle corse, col
      confronto di prima, il quinto giro contro il primo e 1,5 al più, passava), `memory-away` (con un'altra app
      davanti non più di 20 MB; e le icone di un tema provato e lasciato, disegnate in un altro modo, se ne vanno, e non
      ne restano più di quante erano prima di provarlo: lo dice myGlass stessa, riga `myGlass keeps` di `dumpsys
      activity`. Il tema di prima lo rimette in fretta, col tasto Home un momento dopo, `theme_in_a_hurry`: è l'ordine in
      cui restavano, e che una macchina lenta dava da sé), `memory-photo` (una foto di 1600 × 1200 in un
      widget scritto a mano in `settings.json` si vede, ed è tenuta grande quanto si disegna e non intera),
      `memory-theme` (un altro tema scelto in Aspetto, aperto dall'icona di myGlass con la Home com'è: dello sfondo del
      tema lasciato non resta niente, e `myGlass keeps` dice ancora 2 immagini di sfondo. Senza `Backdrop.free` erano 4,
      e `memory-away`, che viene dopo un giro con un altro tema, trovava 26,5 MB e non 16,6 in cinque delle otto corse
      fatte fin lì), `memory-second` (la Home dell'icona, poi il tasto Home: Android finisce la prima, e del suo sfondo
      myGlass non tiene niente, né un'immagine né un MB in più; quello che aveva sulla scheda grafica resta lì "to
      spare"), `memory-follow` ("Segui il telefono" con Chiaro di giorno e Monokai di notte, scritto a mano in
      `settings.json`: Android va scuro e torna chiaro, `cmd uimode night`, la Home gli va dietro, e con un'altra app
      davanti le icone dei due temi ci sono ancora tutte; una Home che non va dietro ad Android è `FAIL`). Visti cadere,
      su un ramo di prova: con uno sfondo tenuto apposta `memory-second` dice 4 immagini e 20,1 MB dove erano 2 e 10,0;
      senza `onDispose` in `AppIcon`, e con le icone della notte tolte apposta, `memory-away` 41 icone dove erano 27 prima
      di provare il tema, e `memory-follow` 38 dove erano 43 (la riga `myGlass keeps` conta le immagini vive); e
      `memory-follow` con una Home che resta di giorno. In una corsa intera `memory.txt` è uno solo: le righe di `memory`,
      poi quelle di `memory-long`, di `shape-pages` e di `pins`.
    - `memory-collections`, che parte solo col suo nome (`BY_NAME`): `collections-use` e `collections-away`, gli stessi
      di `memory-use` e `memory-away` con l'elenco in raccolte (e le quattro app più aperte), da mettere accanto a quelli
      lanciandoli insieme (`'inputs[only]=memory-long memory-collections'`); in `memory.txt` le sue righe vengono dopo.
    - `guests`: `host-add` (un widget dell'orologio dell'emulatore dalla pagina Widget alla Home, passando per la
      domanda di Android; sotto il tema Carta, messo da `settings.json`: la foto `host-offers.png` è l'elenco dei
      widget lì, dove quelli disegnati in bianco si vedono solo sul loro fondo), `host-glass` (ancora sotto Carta: dietro
      quel widget, che è bianco, c'è un vetro scuro da solo; il menu lo toglie, un force-stop non lo riporta, il menu
      lo rimette, e quel menu dice di chi è: del widget senza vetro resta acceso quello che si vede, `says_whose`,
      `host-glass-menu-bare.png`), `host-restart` (c'è ancora, con
      quello che mostra, dopo un aggiornamento, che chiude anche il processo; qui torna il tema di prima),
      `host-resize` (dal menu la cornice, su una Home che si usa e basta; un dito ne porta su di una cella il lato di sotto,
      e Android sa la misura nuova già mentre il dito è fermo: `dumpsys` non la dice, si legge da dove Android la tiene
      scritta, `appwidgets.xml`; un tocco fuori chiude la cornice e nient'altro),
      `host-hold` (tenuto premuto ha il menu di ogni riquadro; tolto, l'id torna ad Android:
      `dumpsys appwidget`), `host-gone` (un widget che Android non ha più, scritto a mano in `settings.json`, aspetta
      nel suo riquadro e un tocco lo rimette; quello di un'app che non c'è se ne va), `host-touch` (uno scorrimento
      che parte sul widget gira pagina o apre l'elenco delle app; un tocco è del widget), `host-twice` (due tocchi svelti
      che chiudono la ricerca, col widget lì sotto: il secondo non è suo, e la sua app non si apre), `host-scroll` (il widget
      con l'elenco delle conversazioni dei Messaggi dell'emulatore, a cui lo script fa arrivare dodici SMS con
      `adb emu sms send`: la lista dentro il widget scorre sotto il dito e l'elenco delle app resta chiuso, e di lato
      uno scorrimento che parte sulla lista gira pagina; poi con myGlass in ebraico la lista è impaginata da destra, come la
      vuole la sua app, `host-scroll-mirrored.png`; se non passa, `host-scroll-log.txt` ha quello che Android ha
      scritto di Messaggi e dei widget), `apps-open` (un'altra app si apre dal dock, dalla Home e dall'elenco).
    - `look`, che comincia con un widget di un'altra app sulla Home: `look-shape` (una forma scelta per le icone le
      taglia sulla Home, anche dopo un force-stop: si confrontano i quattro angoli di una), `look-wallpaper` (una foto
      dietro a tutti i temi, ingrandita, spostata e scurita col dito in "Regola"; sopra di lei il dock del tema chiaro è un
      velo, scuro abbastanza per le scritte bianche di quella Home, e la foto ci si vede ancora attraverso), `look-search`
      (la pagina "Ricerca" si apre anche da Aspetto; contatti e
      file accesi e poi negati ad Android restano spenti, e la pagina dice perché; un interruttore dice se è acceso a chi
      si fa leggere lo schermo), `look-grid` (cinque colonne scelte
      nella scheda "Griglia": la copia che segue le porta con sé, e le ridà), `look-copy` (tutto in un file, e
      niente di più; poi un altro tema, un'altra Home e la foto cancellata: un file a metà non cambia niente, quello
      intero riporta tutto com'era, anche dove cercare, senza domande di Android, e il widget dell'altra app è ancora
      quello che Android ha; una fonte della ricerca che questa versione non conosce torna anche lei),
      `look-moved` (la stessa copia come l'avrebbe fatta un altro utente del telefono, con due app
      che qui non ci sono, rimessa dalla pagina della prima volta: le icone trovano le loro app, la domanda dice quante ne
      mancano, il widget aspetta un tocco, e la pagina resta aperta a dire com'è andata, anche quando il tema della
      copia è arrivato).
    - `shape`, la misura della Home, che comincia con un widget di un'altra app: `shape-grid` (un'altra griglia scelta
      in Aspetto: una più grande non sposta niente; in 3×4 con 3 nel dock c'è ancora tutto, dentro la griglia e senza
      niente sopra altro, e il widget dell'altra app è quello di Android, largo quanto le sue celle; la griglia di prima
      è la Home di prima, com'era salvata), `shape-dock` (un dock da sei e poi da tre posti: chi non ha posto va sulla
      Home, e torna al suo posto; con sei posti la grandezza delle icone si sceglie fino a meno del 100%, e la scheda
      dice perché), `shape-lock` (bloccata, la Home non entra in modifica, e dopo un force-stop lo è
      ancora: un'icona portata via resta dov'era, e i menu hanno la riga che la sblocca).
    - `shape-pages`, anche lui con un widget di un'altra app: `shape-pages` (le pagine tutte insieme: una aggiunta,
      spostata col tasto e col dito, tolta con quello che ha, che nella pagina vuota che lo prende resta dov'era, e tolta
      da vuota; quella che apre il tasto Home; e con cinque pagine quella appena aggiunta è in vista, intera),
      `shape-memory` (la memoria delle immagini; sta qui perché con `memory` non c'è posto. Una Home piena in 6×8 con le
      icone al 130%, la scheda "Griglia", le pagine tutte insieme: mai più di 25 MB in uso, `SHAPED`, e di 37 in tutto,
      `TRIED`. Poi
      cinque colonne e altre due grandezze delle icone provate e lasciate: degli sfondi su cui la Home è disegnata in
      piccolo non resta niente, e con un'altra app davanti nemmeno delle icone provate: 18, dove senza `ofOtherSides`
      restavano 74. Per quegli sfondi è solo una guardia: nell'emulatore passa anche senza `free` in `rememberSmall`),
      `shape-restart` (griglia, grandezza delle icone, scelta due volte di fila, e dei nomi dopo un force-stop, salvate e
      sullo schermo).
    - `shape-seen`, le foto da guardare: `shape-seen` (una Home piena in 3×4, 5×7 e 6×8 sotto Chiaro, Scuro e Carta, con
      icone colorate e di vetro al 130 e al 70%, una 6×8 al 100%, una 3×8 con una grandezza salvata che lì non ci sta, e
      il suo disegno in Aspetto), `shape-looks` (la Home in modifica con la sua barra, cinque pagine insieme con una
      cartella piccola e una grande, le scelte sotto e il menu di una Home bloccata: sotto Chiaro, sotto Carta e coi
      caratteri del telefono al 200%), `menu-list` (il menu di un'app che l'elenco ha portato a metà sotto il campo: la lastra
      copre anche il campo, il cui bordo non si vede più, e la copia della sua icona è intera, anche quello che era dietro il
      campo, com'era prima che l'elenco si muovesse e grande quanto quello che si porta. L'elenco qui scorre solo con tre
      colonne, icone al 130% e lo schermo più grande).
    - `shape-panes`, in un gruppo suo perché con le foto sopra non ci stava: `shape-wide` (col dito un widget di
      myGlass arriva a sei celle di larghezza in una Home di sei colonne, senza spostare quello che ha sotto; in una di tre,
      tirato fino al bordo dello schermo, torna com'era, e una cella più in qua ne ha due), `shape-panes` (con le icone di vetro su una pagina piena 4×6 e 6×8, quanti vetri si disegnano
      mentre l'elenco si apre e una pagina gira: la Home non si ricompone e non nasce nessuno shader; i numeri sono nella
      riga del controllo. Il dito che gira pagina parte sullo sfondo, dove uno fermo comincia a modificare la Home: mentre
      si registra un dito fermo non conta prima di sei secondi, `no_hold`, e la Home si guarda lo stesso dopo),
      `edit-panes` (la pagina Misure registra una Home piena che trema, 4×6 e 6×8, sotto un tema con le icone a
      colori: di vetro si disegnano la barra e il dock, una volta in quaranta fotogrammi, e non nasce nessuno shader. Coi
      tasti di vetro erano 20 a ogni fotogramma, e 44 in 6×8).
    - `search`, quello che si trova nella ricerca, aperta da "Cerca" (il campo sopra l'elenco delle app lo prova
      `focus-list`): `search-typo` (un'app con una lettera sbagliata, aperta
      col tasto Vai; resta contata tra le aperte), `search-page` (una pagina delle Impostazioni), `search-sum` (un
      conto, che un tocco copia), `search-web` (il browser dell'emulatore non prende le parole e non c'è un motore scritto: la
      riga dice «Scegli un motore di ricerca» e apre la pagina "Ricerca" sul campo, con la tastiera), `search-downloads`
      (un'app di F-Droid; senza negozi si apre il browser),
      `search-download-icon` (la riga di Fennec F-Droid ha l'icona vera e non la lettera, misurata sui pixel; dice quanto pesa
      l'APK di release e che le icone ci sono non compresse), `search-download-letter` (Kodi, senza icona nell'indice, ha la
      sua lettera), `search-download-icon-dense` (a 560 dpi, come un telefono a piena risoluzione, l'icona di Kore, che riempie la sua forma),
      `search-top` (un gruppo che arriva dopo, sopra gli altri, si vede anche con la tastiera, e non finisce dietro il
      campo; le app da scaricare arrivano sopra la riga del web solo se rispondono entro l'attesa della ricerca, e
      nell'emulatore ogni tanto tardano: allora stanno sotto, com'è giusto, lì non c'è niente da guardare, e lo script
      riscrive le lettere, tre volte al massimo, e dopo è `not seen`: `search-top-late.png` è la foto di quando è
      successo), `search-people` e `search-files` (dalla riga in fondo ai risultati alla domanda di Android; poi un
      contatto e un file che si aprono, e la cartella del file; col tasto Vai si apre anche una foto in una cartella con
      `.nomedia`, come quelle mandate in una chat, che per Android è un file e non un'immagine), `search-options` (una
      fonte spenta e riaccesa dalla pagina "Ricerca"; con qualcosa di scritto in fondo al campo c'è solo la X; il web spento
      toglie la sua riga, e resta quella che chiede i risultati del web, che è una fonte a sé),
      `search-taken-back` (Android toglie i due permessi mentre quello che hanno trovato è sullo schermo, e per farlo chiude
      myGlass: è di nuovo lì, trova il resto, e propone ancora quelle due fonti), `search-most` (la ricerca si apre con le
      app più usate, anche se sono solo due, e nient'altro; l'elenco tirato su non le ha). La pagina "Ricerca" è più lunga dello
      schermo: qui e negli altri gruppi un controllo porta in vista quello che ci guarda (`bring`), e se dice che Android non
      permette un posto lo si vede sulla riga di quel posto (`says_no`), non contando quante volte c'è scritto. Chi la apre col
      segno in fondo al campo prima cancella quello che c'è scritto, e chiusa la pagina lo riscrive (`where_to_look`,
      `page_shut`); aperta da una riga dei risultati, sotto le parole ci sono ancora.
    - `web`, i risultati del web, con la rete dell'emulatore: `web-quiet` (scritto «Monte Bianco», con la riga che chiede i
      risultati sullo schermo e 8 secondi dopo, il kernel non ha contato un byte per l'uid di myGlass, né mandato né ricevuto:
      la mappa delle app di `dumpsys netstats`, `mAppUidStatsMap`, che nessuno svuota; quello che il dump ne dice va in
      `web-netstats.txt`. Deve essere `ok` in ogni corsa), `web-results` (un tocco sulla riga, e arrivano la scheda, le pagine
      e i suggerimenti, con le immagini, viste dai colori nel loro posto; solo adesso i byte ci sono, e con loro quello che
      dice `web-quiet` vale qualcosa: `web-came.png`. Se non è arrivata nessuna immagine chiede le stesse cose dal
      runner, come le chiede myGlass, e dice quante immagini dà lì Wikipedia, cosa risponde la prima e quanti titoli
      suggerisce: le sue pagine sono in `web-runner.json`), `web-letter` (una lettera in più toglie quello che era arrivato, la
      riga torna a chiedere, e negli 8 secondi dopo non passano più di 300 byte), `web-offline` (in modalità aereo il blocco
      dice che il telefono non arriva a internet, `web-no-way.png`), `web-engine` (la riga senza motore apre la pagina sul
      campo; scritto `https://example.org/?q=%s` lettera per lettera, Fatto, si salva in `search.json`, la pagina e la riga
      dicono example.org, e un tocco apre il browser su quell'indirizzo, visto nella riga START di Android; nel frattempo
      nessun byte per myGlass; svuotato, il campo lo toglie). Dove Wikipedia non risponde all'emulatore, o non ha niente, è
      `not seen` e non `FAIL`. Provato il 27 dicembre 2026 (b7e604de) con Android 15 e 17, `search web browser`: 23 `ok` su
      23 in tutte e due; `web-quiet` 0 byte; Cromite 153 riceve le parole dal suo `IntentDispatcher` e mostra il suo foglio
      con la ricerca nel motore che ha (Ecosia su Android 15, Brave Search su 17).
    - `focus`, la ricerca in focus: `focus-open` (toccando "Cerca", anche due volte in fretta, o appena la Home è di
      nuovo lì dopo un arresto forzato, e tirando giù: campo, tastiera, "Più usate" e nessun'altra app; un'app trovata
      sta sopra tutto il resto; la X cancella e la tastiera torna; una tirata corta lascia la Home com'era, senza
      tastiera), `focus-close` (Indietro, il tasto Home, un tocco fuori e un dito che tira giù, dal velo, dal campo e
      dai risultati: ogni volta la Home con "Cerca" dov'era, e senza tastiera; con qualcosa di scritto prima se ne va
      solo quella; e la Home tornando da un'app trovata. Il tocco fuori cade 48 dp sotto l'ultima riga trovata, se è più
      giù di 440 dp, e mai sulla tastiera, di cui Android dice dove comincia: `off_found`), `focus-stays` (quello che
      non deve chiuderla: un tocco che ha mancato qualcosa di poco, un dito che ci ripensa o che va in su, Vai a campo
      vuoto, le notifiche tirate giù e rimandate su, sotto le quali la tastiera resta, e Indietro che chiude il menu di
      un'app: la tastiera, che per il menu se n'era andata, torna; due tocchi svelti fuori, sopra un'icona della Home, non
      aprono niente; e con Android 17 il gesto Indietro dal bordo, cominciato e ripreso, la lascia dov'è, lasciato andare la
      chiude: `focus-stays-gesture.png` è a metà), `focus-keyboards` (la tastiera che se ne va perché ne è stata scelta
      un'altra non la chiude. Nell'emulatore ce n'è una sola: gliene viene scritta come scelta una che non c'è, e Android fa
      quello che fa col tasto che le cambia, fino a dove verrebbe l'altra: `focus-keyboards-none.png`), `focus-list`
      (l'altra porta: nell'elenco le stesse parole trovano le stesse cose, Indietro e la X lasciano l'elenco, e così la
      domanda di Android per i contatti), `focus-forgets` (a ricerca aperta un'app tolta dal telefono lascia subito "Più
      usate", e con "Dimentica", nella pagina aperta dal segno in fondo al campo, se ne vanno tutte; chiusa la pagina la
      ricerca è ancora lì, con la sua tastiera), `focus-still` (la pagina Misure registra mentre la ricerca è aperta e
      ferma, col cursore che lampeggia: la Home non si ricompone, non nasce nessuno shader, e i vetri disegnati sono
      quelli dell'apertura, al più 6), `focus-scrolls` (lo stesso mentre un dito fa scorrere su e giù quello che si è
      trovato, con lo schermo più grande perché non ci stia tutto: il vetro del riquadro non si ridisegna a ogni passo;
      `focus-scrolls-1.png` e `-2.png` sono due momenti di quello scorrimento, e se nella seconda le righe della prima
      non sono più in su è `not seen`: dove non c'è niente da scorrere il dito ha in mano tutta la ricerca, e i suoi
      vetri si ridisegnano, com'è giusto). I due tocchi vicini vengono da un comando solo, e quanto è passato lo dice
      `dumpsys input`: se è più di quello che Android dà a chi tocca due volte il controllo è `not seen`. Le strisciate
      sono a passi (`stroke`): di uno `swipe` l'emulatore ogni tanto dice all'app solo la fine. L'emulatore con Android
      17 dice di avere una tastiera fisica, e quella di Android lì è solo una striscia: questo gruppo la chiede intera
      (`show_ime_with_hard_keyboard`).
    - `focus-seen`, la strada tra «Cerca» e il campo: `focus-moves` (la pagina Misure registra mentre la ricerca si apre e si
      chiude, prima con un tocco e poi sotto un dito: la Home non si ricompone, non nasce nessuno shader, e a ogni passo si
      disegna un vetro solo, quello che va, `ON_ITS_WAY`. Aperta con un tocco, per una decina di fotogrammi sono due: anche il
      tasto, che non si vede già più, mentre torna alla misura che ha senza un dito sopra. Poi le foto, con Android venti volte
      più lento: `focus-moves-opens-1…9.png`, `focus-moves-closes-1…5.png` e, toccata di nuovo mentre torna,
      `focus-moves-again-1…6.png`), `focus-early` (un dito che arriva mentre la ricerca se ne sta andando: se va in su c'è
      l'elenco, se va in giù la ricerca con la sua tastiera, due volte di fila. Con Android sei volte più lento, o il dito
      dell'emulatore arriva tardi; e scende dove non c'era la tastiera, vedi sotto), `focus-closed` (a ricerca chiusa si
      disegnano solo i vetri della Home, mentre la luce segue un telefono che si gira: lo gira `adb emu sensor`, e l'elenco
      col suo campo, che ci sono sempre, non disegnano niente), `focus-unmoved` (con "Rimuovi animazioni", com'è l'emulatore,
      il telefono si fotografa da sé mentre la ricerca si apre e si chiude, da prima del tocco: in ogni foto c'è il tasto o c'è
      il campo, e niente tra i due. Ogni passaggio si misura con la sua prima foto e la sua ultima, e comincia in un minuto che ha
      posto per tutte: l'orologio grande della prima Home che va avanti di un minuto basta ad allontanare una foto della Home da
      una del minuto prima più di due foto della stessa cosa, e il 26 dicembre, con Android 17, 19 foto della Home erano state
      prese per qualcosa in mezzo). Visti cadere su un ramo di prova, ognuno per il suo difetto: il vetro del dock ridisegnato
      a ogni passo, l'elenco che si disegna anche a ricerca chiusa, la strada che c'è anche con "Rimuovi animazioni".
    - `sources`, quello che la ricerca trova delle altre app, con l'amica: `music-files` (la musica accesa da sola nella
      pagina "Ricerca", che dice del permesso solo finché manca, `music-files-page.png`, passando dalla pagina di Android: una
      canzone scritta dallo script si trova da chi l'ha fatta, con la copertina, sta sopra la riga del web, al più tardi la
      seconda volta che la si cerca, e si apre nel lettore; a una che non sta in nessuna cartella non si dà un
      album, e di una che non dice niente di sé c'è solo il nome; accesi anche i file, una registrazione e un vocale di una
      chat sono lì, e nessuna canzone c'è due volte; il tasto Vai con una canzone in cima abbassa la tastiera, e non apre né
      lei né la riga che ha sotto), `chats` (le conversazioni dell'amica stanno sotto "Conversazioni", ognuna una volta, e non
      in "Dentro le app"; quella che Android tiene solo per una notifica si apre con un tocco, un'altra col tasto Vai; e la
      foto data per indirizzo myGlass non la chiede: lo dice il log dell'amica, dove con Android 17 si vede che la chiede il
      launcher di serie. Poi l'amica fa come Telegram, che non pubblica nessuna conversazione: chi ha scritto c'è ancora, e
      nessuno quando lì c'è un codice), `sources-off` (spente dalla pagina, conversazioni e canzoni con le stesse parole,
      riscritte appena la pagina è chiusa, non ci sono più, e una canzone è di nuovo un file; riaccese ci sono tutte),
      `chats-home` (la conversazione con la foto data per indirizzo, scritta a mano sulla Home, e nel menu dell'amica: la foto
      non la chiede nemmeno lì, e Android la conta), `quiet-log` (in quello che myGlass ha scritto nel log da quando è
      installata, qualunque parte di lei l'abbia scritto, nessuna delle parole scritte nei controlli di prima, né un nome o un
      titolo trovato). Visti cadere su un ramo di prova, ognuno per il suo difetto: il tasto Vai che sceglie anche una canzone,
      la foto chiesta lo stesso, le conversazioni che restano, le lettere nel log.
    - `sources-seen`: `sources-themes` (foto: conversazioni, un contatto, canzoni e file trovati con la stessa parola, con la
      tastiera e senza, sotto Chiaro, Scuro e Carta, e sotto Chiaro sopra una foto scura, lì anche coi caratteri al 200%, dove
      si scorre fino ai file, e con la pagina "Ricerca"), `messages-themes` (lo stesso con SMS e notifiche, e la pagina dopo che
      Android ha detto di no a tutti e due), `limited` (Android che nega gli SMS come a un'app arrivata da un file: la ricerca
      dice cosa fare, da lì si apre la pagina dell'app, si toglie la limitazione e dopo Android chiede. Sta qui perché con
      `messages` non c'è posto).
    - `house`, le cose di casa, con l'amica: `house-on` (senza un'app che le abbia niente dice che potrebbero esserci; quando
      c'è la ricerca la propone per prima, un tocco apre l'amica, che lascia entrare myGlass, e tornando indietro le cose
      sono lì, trovate per nome, per stanza e per quello che sono, e una stanza scritta per nome è la sua plancia; una
      temperatura che si guarda si aggiorna dov'è),
      `house-act` (il tasto accende e la riga lo dice; due tocchi svelti ne fanno uno, e un dito che scende sul tasto e
      scorre, o va lungo il tasto, nessuno; cancello, garage e serratura non hanno un tasto, e un tocco lì non fa niente; la
      presa vuole il secondo tocco, e del primo si dimentica; il tasto Vai apre quella che la sua app mostra, e non ne comanda
      nessuna; di una luce che non risponde si legge «Inviato, nessuna conferma»; chi legge lo schermo preme il tasto senza un
      dito), `house-over` (il menu di un'altra riga copre tutto, e un tocco dove una luce ha il suo tasto lo manda via: il
      secondo, che arriva subito, alla luce non fa niente, uno che arriva dopo sì. Visto cadere su un ramo di prova, senza
      `Calm`), `house-hand` (qualcuno in casa usa l'interruttore mentre un dito è sul tasto: la parola cambia sotto il dito, e
      quello che si fa è quello che c'era scritto quando è sceso), `house-quiet` (nel log di myGlass e nei suoi file non c'è
      nessuno di quei nomi e di quelle stanze, né quello che è stato scritto).
    - `house-trust`, che comincia con la casa già accesa: `house-copy` (una copia dice che Casa era accesa, e nient'altro di
      lei; rimessa, Casa è spenta, la pagina lo dice, e l'amica non riceve chiamate finché una mano non la riaccende),
      `house-fails` (l'amica che non risponde mai, che muore mentre accende, che lancia errori: la riga dice «Friend non
      risponde», e myGlass è lo stesso processo; poi tremila cose, di cui se ne guardano duemila, e la ricerca lo dice, e un
      nome di un milione di lettere), `house-refuses` (l'amica che conosce un'altra myGlass: la pagina lo dice con
      l'interruttore di Casa acceso, e l'interruttore la spegne; allora non c'è più niente di permesso, e nemmeno una ricerca
      chiede qualcosa all'amica), `house-strangers` (tolta l'amica se ne vanno la scelta e la concessione; l'estranea e
      l'impostora non sono né proposte né chiamate, nemmeno con la concessione scritta a mano, e lo dice il loro log; `adb
      shell content call` alla porta dell'amica è rifiutato), `house-real` (la Plancia pubblicata: finché non ha la porta la
      pagina dice «Casa: aggiorna Plancia»; quando l'avrà, non deve far entrare né la myGlass di un emulatore né `adb`, e la
      pagina lo dice), `house-trust-quiet` (come `house-quiet`, dopo tutto questo).
    - `house-seen`: `house-themes` (foto: le luci appena scritte, con la tastiera su e il tasto già in vista, poi le altre cose e
      «Conferma», la plancia della cucina e la riga di Ginevra, sotto Chiaro, Scuro e Carta, e sotto Chiaro sopra una foto
      scura, lì anche coi caratteri al 200%).
    - `house-board`, con la casa già accesa: `house-rooms` (la cucina scritta per nome è la sua plancia: la riga che dice le
      luci accese, la temperatura e la musica, le due barre, il tasto di ogni tessera, e nessuna riga delle sue cose; una cassa
      cercata per nome è una riga, che dice cosa suona; chi vive in casa è tra i contatti, con dov'è e da quando, e la parola
      «persona» non trova nessuno. Era in `house`, che con lei passava i 12 minuti), `house-board` (foto: la plancia della cucina; una tessera accende il pensile, il
      disco delle luci le spegne tutte con un comando solo e il titolo lo dice; un dito che sale dalla barra fa scorrere e non
      comanda niente, uno che la percorre di lato cambia la luminosità con un comando solo; la musica va in pausa e il disco dice
      Riproduci; la lampada dell'isola tenuta premuta ha la sua barra; la memoria con la plancia e con quella barra aperta),
      `house-board-quiet` (come `house-quiet`, dopo la plancia).
    - `house-people`, con la casa già accesa e l'amica lenta (`house-slow`): `house-people` (finché l'elenco della casa non è in
      memoria chi vive in casa arriva dopo, in fondo, con le cose di casa, sotto il contatto e sotto il web, al bordo dello schermo
      col nome e la freccia in vista e dov'è no: il controllo la porta in vista (`bring`); con l'elenco in memoria è il primo
      tra le persone, con dov'è e da quando; il contatto dice il tipo del suo numero; la freccia dice dove porta e apre la mappa,
      che qui è l'amica; Vai apre il contatto; chi è in casa, e di cui l'amica non dà la posizione, non ha freccia; con l'amica
      che non dice dove sono (`house-untold`) la riga lo dice, senza freccia; la memoria con le persone), `house-before`
      (l'amica come le fonti prima delle stanze e delle persone, come la Plancia pubblicata: le colonne di allora e nessuno che
      ci vive. La ricerca è com'era: la cucina è una riga per ogni cosa, col suo tasto, e niente plancia; Ginevra è solo un
      contatto, e la casa non c'è fino in fondo alla pagina (`somewhere`); mai una chiamata `lights`), `house-people-quiet` (come `house-quiet`, dopo le persone, e nemmeno dov'è una di
      loro).
    - `phone`, che comincia con un widget di un'altra app sulla Home: `system-colours` (lo sfondo di myGlass impostato
      dalla scheda di Aspetto, poi un tema, un accento e una foto: cosa riceve Android e cosa ne dice la scheda; per
      nessuno di quei colori Android rifà la Home. La scheda è aperta da sola con «1 cosa da fare», resta aperta quando è
      fatta, e la volta dopo è chiusa con «A posto»: un tema e un file si scelgono così, e Android non riceve niente finché
      Aspetto non si chiude, `system-colours-closed.png`), `system-colours-restart` (il processo chiuso e riavviato
      con un altro tema già scritto in `settings.json`, come dopo un aggiornamento: Android riceve i colori di quel
      tema, e riletti come all'avvio del telefono cominciano ancora dallo stesso; con Android 15, che li chiede sempre,
      per il motore che li dice da sé è solo una guardia), `host-relaunch` (i colori del telefono cambiano mentre quel
      widget è sullo schermo: la Home resta quella, sulla stessa pagina, e il widget è ancora lui, stesso id, disegnato
      di nuovo coi colori nuovi).
    - `messages`, quello che le persone scrivono. All'amica scrive qualcuno quando un controllo lo dice (`writes`,
      `tools/friend/…/Writer.kt`), con quello che c'è sullo schermo lasciato com'è; gli SMS li fa arrivare l'emulatore, senza
      cifre, o Android li terrebbe per dei codici. `sms` (dalla riga in fondo ai risultati alla domanda di Android; uno si
      trova per una parola, da solo, con chi l'ha mandato; di uno lungo si vede il punto giusto; un tocco apre la sua
      conversazione, il tasto Vai no), `notes` (la riga apre la pagina di Android, e tornando indietro la ricerca è com'era;
      il messaggio con una conversazione apre quella, l'altro quello che dice la sua notifica; né un riassunto di gruppo né
      un avviso sono righe; uno tolto non si trova più), `messages-once` (un SMS che ha anche una notifica ha una riga sola,
      e spenti gli SMS è tra le notifiche. La mette l'amica, come un'app che mostra gli SMS accanto ai suoi messaggi: quella
      degli SMS dell'emulatore non ne mette), `notes-off` (spenta "Tra le notifiche" dalla pagina, con l'accesso ancora dato,
      Android non le porta più a myGlass, `dumpsys notification`, e non si trovano; riaccesa sì, senza domande),
      `messages-gone` (un minuto dopo che la ricerca è stata lasciata per un'altra app in quello che myGlass ha in memoria,
      `am dumpheap`, non c'è più nessuno dei testi trovati, né di quelli solo guardati, che prima c'erano tutti),
      `messages-taken-back` (Android toglie le notifiche coi risultati sullo schermo: le loro righe se ne vanno da sole e gli
      SMS restano; toglie anche quelli, e chiude myGlass: è di nuovo lì, propone tutti e due, la pagina dice che Android non
      li permette, e di quello che era scritto non c'è niente),
      `notes-spoiled` (con una notifica i cui messaggi nessuno può leggere myGlass è lo stesso processo, scrive nel log che
      una cosa non si legge e trova le altre, anche quando parte con quella già lì. La tendina di Android, 15 o 17, ci
      cadrebbe a ogni riavvio, e coprirebbe tutto: per questo la notifica sta in fondo a un gruppo di tredici, di cui Android
      prepara solo le prime nove, e il controllo viene dopo quelli che guardano lo schermo), `messages-quiet` (niente di quei
      testi, di chi li ha scritti e di quello che è stato cercato è nel log o nei file di myGlass: decidono i byte di una
      copia dei file letta qui, in UTF-8 e UTF-16; `messages-quiet.txt` dice ogni file, cosa c'è attorno a una parola
      trovata e cosa ha detto `grep`, solo testimone, con una copia accanto dei file dove c'è).
    - `pins`, quello che un'app chiede di mettere sulla Home. Nell'emulatore chiede la rubrica: la scheda di un contatto ha
      "Create shortcut" nel suo menu. `pin-asked` (sopra la rubrica sale il pannello; "Annulla", Indietro e un tocco fuori
      non lasciano niente: né sulla Home, né in quello che Android conta, `dumpsys shortcut`, né in `pins.json`; e nemmeno
      il tasto Home col pannello aperto, dopo il quale Android non ha più l'activity della domanda),
      `pin-added` (con "Aggiungi" è sulla Home, nella pagina dopo quella piena, e Android la conta; tornando col tasto
      Home, coi movimenti accesi come su un telefono, la Home è su quella pagina; un tocco apre la scheda di quel
      contatto), `pin-places` (scritta a mano accanto alle app: portata su un'app fa una cartella e si apre da lì; il suo
      menu dice di che app è, non la disinstalla, e la toglie dalla cartella; portata giù è l'ultima del dock, e si apre da
      lì), `pin-stays` (dopo un force-stop e dopo un aggiornamento c'è, disegnata com'era, e Android la conta ancora),
      `pin-found` (la ricerca la trova per nome, senza cercare nei contatti, e la apre), `pin-measure` (una Home scritta
      a mano, 6×8 con cinque cose in un dock da sei, che si apre sulla seconda pagina, piena, e dopo ha una pagina vuota
      aggiunta a mano; niente di quello che c'era prima, nemmeno `pins.json`: chiesta dalla rubrica va nella prima cella
      della pagina vuota e non sposta niente, e tornando col tasto Home la Home è lì; c'è nel disegno della Home in
      "Griglia", `pin-measure-card.png`; portata giù tra due del dock è la sesta, e si apre da lì; dal dock su un'app
      della pagina piena fa una cartella al posto di quella), `pin-memory` (l'ultimo, perché da lì in poi myGlass è anche
      lo sfondo del telefono, e Android non le dice più quando non si vede: lo sfondo che il pannello ha per sé, grande
      quanto quello della Home, se ne va con lui, con la rubrica ancora davanti; e aperto tre volte il menu di
      Impostazioni, le icone delle sue azioni, ogni volta nuove, se ne vanno con un'altra app davanti. Visto cadere su un
      ramo di prova, con l'app di prima: 4 immagini di sfondo e 20,1 MB dove sono 2 e 10,0, e 30 icone dove sono 17).
    - `pins-actions`: `pin-action` (le azioni di Impostazioni nel suo menu, con le loro icone; una tenuta e mossa va in
      mano, e lasciata dove c'era la galleria è lì col suo nome, Android la conta, un tocco la apre), `pin-removed`
      (scritte a mano come le porta una copia: una seconda azione della stessa app, che Android fissa quando gli si chiede,
      e una che nessuna app ha, che se ne va da sola; tolta la prima dal suo menu, Android conta solo la seconda),
      `pin-off` (una spenta è sbiadita, e riaccesa ha i suoi colori subito, senza che myGlass riparta. Nell'emulatore nessuna
      app ne spegne una a comando: che è spenta è scritto a mano in `pins.json`, con un'altra Home predefinita, quando
      Android a myGlass non dice niente; tornata lei la predefinita, Android dice che è accesa),
      `pin-app-gone` (quella chiesta dalla rubrica, tolta dal menu, non è più nemmeno di Android; rimessa, e spenta la
      rubrica, che per Android è come disinstallarla, lascia la Home da sola), `pin-grid` (cinque colonne scelte nella
      scheda "Griglia" con un'azione sulla Home: niente si sposta e Android conta le stesse; la copia che segue le porta
      con sé), `pin-copy` (tutto in un file con un
      contatto e un'azione sulla Home, rimesso su una Home che non li ha e ha la misura di sempre, dove Android non ne
      tiene nessuno, come su un altro telefono, e per questo senza `pins.json`: la domanda dice che una non arriva,
      contata a parte dalle app; l'azione torna al suo posto, nella misura della copia, e Android la fissa di nuovo, il
      contatto non lascia buchi, e la risposta dice quante
      non sono arrivate e da dove si rimettono, non che è tutto come nella copia), `pin-spared` (il contatto chiesto di
      nuovo, e i riquadri delle due scritti in `settings.json` in modo che non si leggano: myGlass parte senza, Android
      le conta ancora tutte e due, `pins.json` le tiene da parte coi loro disegni, e la copia di prima, a cui stavolta non
      manca niente, le rimette al loro posto: anche il contatto, che nessuno potrebbe rifare, e che si apre),
      `pin-locked` (la Home bloccata, scritto a mano: il contatto chiesto dalla rubrica si aggiunge con "Aggiungi", in un
      posto libero, e il resto non cambia; la Home resta bloccata e non entra in modifica; il suo menu ha "Sblocca la
      Home" e niente che la cambi; un'azione di Impostazioni tenuta e mossa nel menu non va in mano, il menu resta, e un
      tocco la avvia; la riga del menu sblocca).
    - `pins-seen`: `pin-themes` (foto: un contatto tra le app e le azioni di Impostazioni scritte a mano, nel dock e in
      una cartella con un'app; la Home, il menu di un'app con le sue azioni, il pannello sopra l'app che chiede; sotto
      Chiaro, Scuro, Carta e Monokai, e con le icone di vetro, quadrate e rotonde; poi la Home con le icone a colori
      tonde, a goccia e a esagono, col distintivo dentro ognuna; un contatto col nome più lungo che
      la rubrica lascia passare, che taglia a 30 lettere, nel pannello e sotto l'icona; il pannello coi caratteri più
      grandi che Android ha, e sopra la rubrica in orizzontale: queste ultime solo se la rubrica ci arriva, e la riga del
      controllo dice quali ci sono), e `edit-undo`, che sta qui perché c'è posto (con la Home in modifica il widget di un'altra
      app, un contatto nel dock e un'app della prima pagina, tolti uno dopo l'altro, sono detti ognuno, e tornano con «Annulla»
      dall'ultimo al primo: `settings.json` è uguale a com'era prima di ognuno, il widget è lui e si disegna, sulla sua pagina,
      dove la Home va da sola, e il contatto si apre; intanto Android li ha ancora tutti e due, `dumpsys appwidget` e
      `dumpsys shortcut`, anche dopo che lo schermo si è spento e riacceso. Poi un widget messo dalla pagina Widget e ritoccato
      nell'editor torna com'era e se ne va, e ogni volta è detto. Tolti di nuovo, e usciti con «Fine», Android non li ha più, né li tiene `pins.json`; e un'azione di
      Impostazioni tolta prima che myGlass sia chiusa a forza se ne va quando riparte). Un widget nell'emulatore non lo chiede
      nessuna app: lo chiede una vera, in `apps-asks`. Di browser l'emulatore ha solo quello di prova di WebView: un sito lo
      chiede un browser vero, nel gruppo `browser`. La scheda di un contatto lascia vedere
      la finestra che ha dietro e sta come lei: in orizzontale ci va solo con l'elenco della rubrica dietro, mai sopra
      la Home.
    - `folders`, le cartelle: `folder-born` (un'app portata su un'altra, non proprio al centro, e lasciata lì: una cartella al
      posto della seconda, col nome giusto; foto della lastra sotto un dito fermo, di quando se ne va e di quando torna),
      `folder-open` (si apre; Indietro, il tasto Home e un tocco fuori la chiudono; un'app si apre da dentro, e al ritorno è
      chiusa), `folder-fill` (un'altra app ci entra, in fondo), `folder-name` (il nome scritto resta dopo un force-stop, e
      anche se lo schermo si spegne prima della conferma),
      `folder-dock` (nasce anche nel dock pieno, e si apre lì), `folder-out` (un'app portata fuori col dito resta dove la si
      lascia, e la cartella si chiude col dito ancora giù; un'altra tolta dal suo menu, e quella rimasta sola è di nuovo
      un'icona al posto della cartella),
      `folder-menu` (chiede prima di andarsene con quello che ha dentro; separata, ogni app ha la sua cella, e la Home va
      alla pagina di quelle che non ci stavano), `folder-large`
      (una grande: un tocco su una delle sue icone apre quell'app, uno sull'ultimo posto la cartella; dal menu torna piccola
      e di nuovo grande, allo stesso posto), `folder-mirrored` (con una lingua che si legge da destra una cartella resta dove
      il dito l'ha lasciata, e lì si apre).
    - `folders-seen`, che in un gruppo solo con quelli sopra non ci starebbero: `folder-moves` (la pagina Misure registra
      mentre una si apre e si chiude: la Home sotto non si ricompone e non nasce nessuno shader; poi foto a metà strada, con
      Android venti volte più lento), `folder-themes` (foto di cartelle chiuse, aperte, mentre nascono e di una grande, sotto
      Chiaro, Scuro, Carta e Monokai, e con le icone di vetro rotonde), `menu-seen` (foto del menu di un'app, sulla pagina, nel
      dock e in una cartella aperta, e di un widget, sotto Chiaro e con Chiaro sopra la foto scura, anche con le icone di vetro;
      l'icona di cui è il menu è sollevata sopra la lastra, com'era, punto per punto, e grande quanto quello che si porta,
      quella accanto è sotto la lastra, con lo sfondo sfocato, dove niente è nitido, e nessuna riga del menu le sta sopra. Del
      widget, che non ha niente dietro, resta com'era quello che mostra, e il resto del suo posto è la stessa lastra, sotto di
      lui; sotto Chiaro ha il suo filo: `says_whose`. Con un widget scurito come tutto il resto lì non c'era niente com'era, 0%
      e non 9).
    - `resize`, la Home in modifica. Prima quello che ha ogni riquadro: `edit-minus` (in 6×8 ogni tasto dice cosa toglie e ha
      posto per un dito; un tocco 18 dp accanto a lui toglie un widget, un'icona, una del dock e una di una cartella aperta,
      che va sulla Home lì accanto, uno a 30 dp niente; un dito che parte dal tasto porta via l'icona, e così uno che parte
      dal suo mezzo). Poi la misura di un widget di myGlass cambiata col dito:
      `resize-left` (uno largo quanto la pagina si stringe dal
      lato sinistro; coi gesti di navigazione lì un dito che va verso il centro è "Indietro", e senza la cornice lo è: con
      la cornice il widget si stringe e la Home resta in modifica), `resize-arc` (preso dall'arco: meno di mezza cella non
      cambia niente; oltre, il widget ha una colonna in più e quello accanto va nel posto più vicino della stessa pagina,
      col dito ancora giù e niente di salvato finché non si alza; una cartella non ha l'arco; il secondo tocco apre
      l'editor), tutti e due anche dopo un force-stop, `resize-leave` (Indietro, un tocco
      fuori, un'altra pagina e il tasto Home tolgono la cornice e nient'altro, anche un tocco a 20 dp dal tasto che toglie un
      altro widget; sotto una cartella aperta non c'è niente da
      prendere), `resize-cancel` (Android che si riprende il tocco, Indietro e il tasto Home col dito ancora giù lasciano
      tutto com'era), `resize-keys` (le frecce di una tastiera, con la cornice: una cella in più o in meno, mai meno di una;
      è quello che fanno le azioni di TalkBack, che `uiautomator` non dice), `resize-locked` (in una Home bloccata il menu di
      un widget non ha niente della misura), `resize-moves`
      (la pagina Misure registra un dito che va in giro con l'angolo di un widget, una volta poco e una a lungo: la Home e i
      riquadri si ricompongono lo stesso numero di volte, anche il widget che va col dito, e non nasce nessuno shader). Lo
      script riconosce la cornice dai suoi punti,
      cerchi pieni nell'accento del tema (`dotted`), e l'arco da quanto ha nel mezzo del colore delle scritte (`arced`).
    - `resize-seen`, con un widget di un'altra app: foto degli archi, della cornice attorno a un widget largo quanto la
      pagina, a uno di una cella e a quello dell'altra app, e di un angolo sotto un dito fermo a metà strada, sotto Chiaro,
      Scuro e Carta, sopra una foto chiara e una scura, e con Chiaro sopra quella scura, dove il filo è chiaro e non blu.
      Sotto Chiaro e Carta il widget dell'altra app ha una lastra, e un dito gli tiene l'angolo prima e dopo mezza cella
      (`…-app-held-1.png` e `-2.png`): lo script guarda che la lastra finisca 4 dp dentro il filo (`goes_along`). Guarda anche
      che i punti arrivino a 4,5 dp dal loro centro, o coprirebbero il tasto di chi sta accanto, e che il loro bordo sia lontano
      dal loro colore (`ringed`, almeno 4 a 1: in ogni tema l'accento è a 4,6 o più da
      quello su cui si legge, e mai oltre 3,7 da quello delle scritte). `edit-seen`: foto della Home in modifica com'è su un
      telefono nuovo, sotto Chiaro, Scuro, Carta e Monokai, con Chiaro sopra la foto scura, lì anche col menu di un'app
      (`edit-seen-menu-on-a-dark-photo.png`), su uno schermo di 360 dp, e coi caratteri al 200% su uno di 411, su uno di 360,
      lì anche il menu (`edit-seen-menu-letters-200.png`), e su uno di 320, il più stretto che ci sia, e una piena di icone in
      6×8; in ognuna la barra ha le sue cinque cose, «Fine» è intero (`off_middle`: una parola tagliata non sta nel mezzo del
      suo tasto), e ogni cosa della pagina e del dock ha il suo tasto.
    - `space`, lo spazio privato, fatto dalla shell come lo fa Impostazioni (`pm create-user --profileOf 0 --user-type
      android.os.usertype.profile.PRIVATE`, con l'orologio dell'emulatore dentro, e avviato: il telefono non ha un blocco,
      e lo spazio si apre senza chiederlo): `space-list` (in fondo all'elenco delle app, aperto, col suo orologio sotto il
      nome e «Blocca», detto «sbloccato» a chi ha lo schermo letto; l'orologio si apre nello spazio, `u<numero>` in `dumpsys
      activity`; da Android 16 l'ingranaggio apre la sua pagina nelle Impostazioni), `space-menu` (il suo
      orologio, tenuto sul vetro, ha un menu senza «Aggiungi alla Home», perché niente dello spazio va sulla Home, e la copia
      sopra la lastra è com'è sul vetro, piatta e senza distintivo, grande quanto quello che si porta: `space-menu-held.png`),
      `space-lock` («Blocca»: Android lo ha in quiet mode, l'orologio va via, al posto del tasto «Sblocca»),
      `space-unlock` («Sblocca» lo riapre subito, e Android lo dice `RUNNING_UNLOCKED`), `space-collections` (con l'elenco in
      raccolte è dopo di loro, aperto col suo orologio, e in fondo all'elenco dalla A alla Z, col suo nome e l'orologio sotto;
      poi le impostazioni di prima), `space-search` (la ricerca trova il
      suo orologio solo da aperto; «spazio privato» trova la riga che lo apre, e aperto le sue app), `space-hidden` (da
      Android 16, nascosto da Android: chiuso non è nell'elenco, la ricerca lo apre, e aperto c'è; con Android 15 `not
      seen`), `space-kept` (dopo l'orologio dello spazio aperto e trovato, e quello del telefono aperto dalla Home, che è
      contato, niente con il numero dello spazio in `opened.json`, `settings.json`, `search.json` e nel log di myGlass; poi
      la copia di tutto, fatta tolto lo spazio: con uno spazio privato sul telefono il selettore di Android nell'emulatore si
      apre su Recenti, e in Download non salva, aperto o bloccato, con Android 15 e 17).
    - `collections`, l'elenco in raccolte (con le app dell'emulatore): `collections-off` (su un telefono nuovo «Raggruppa in
      raccolte» è spento, nel blocco «Elenco delle app», e l'elenco è com'era), `collections-on` (acceso si salva, e con le
      quattro app più aperte l'elenco è in raccolte: «Più usate» per prima con quattro app, Telefono, Messaggi e Contatti in
      «Chiamate e messaggi», Impostazioni negli strumenti, ognuna detta col suo nome e quante app ha), `collection-open`
      («Chiamate e messaggi» tenuta in mezzo al vetro si apre con le sue app e i loro nomi, Contatti si apre da lì, Indietro e
      un tocco sul campo la chiudono e l'elenco resta), `collection-menu` (Contatti tenuta sulla raccolta e nella raccolta
      aperta ha il menu dell'elenco con «Aggiungi alla Home», e la copia della sua icona è quella di lì, al suo posto, 1,07
      volte più grande: `collection-menu-held.png`, `collection-menu-in.png`; piatta o no, dentro l'icona dell'emulatore
      è la stessa, e la copia piatta la mostrano le foto del debug), `a-to-z` (il campo porta
      le app dalla A alla Z sotto le loro lettere, in ordine; scorrendo la tastiera va via e loro restano; Indietro riporta
      alle raccolte, e di nuovo chiude l'elenco),
      `a-to-z-letters` (un dito in fondo all'indice porta alle ultime lettere, in cima di nuovo alla prima),
      `a-to-z-web` (senza niente scritto la A–Z non ha la riga «Mostra risultati dal web»; scritto «ca» c'è, come nella
      ricerca, `a-to-z-web-written.png`; cancellato il campo, se ne va di nuovo),
      `collections-again` (rispento, l'elenco è di nuovo quello di tutte le app).
    - `published`, che non comincia da myGlass appena installata ma dalla versione pubblicata: l'APK dell'ultima
      Release, a cui `build` cambia solo la firma (la stessa chiave usa e getta), usato come da una persona, con due
      pagine di Home, ogni scelta diversa da quella di partenza, un'altra misura della Home, una cartella e un widget di
      un'altra app (se quella versione li conosce: la misura e la cartella dalla 0.4.0, il widget dalla 0.2.0) e lo
      sfondo di myGlass. Il tema è Ambra, il cui sfondo è ancora quello pubblicato: sopra uno ridisegnato la Home non può
      avere i colori di prima, e allora `published-home` è `not seen` e chiede un altro tema in `CHOSEN`. Poi la build
      nuova ci va sopra, come con
      Obtainium: `published-home` (dal tasto Home e dall'icona si apre la Home, senza niente della prima volta, e sulle due
      pagine le stesse cose sono agli stessi posti e negli stessi colori: `published-before-*.png` e
      `published-after-*.png`, da guardare una accanto all'altra), `published-settings` (tutto quello che c'era in `settings.json` c'è ancora con gli stessi
      valori, e niente è finito in `settings.unreadable.json`; i widget di serie mai modificati sono quelli di adesso,
      ognuno al suo posto, e quello fatto a mano è com'era: quali, lo script lo ricava da `assets/widgets/before/` e da
      `RENEWS`), `published-wallpaper` (lo sfondo è ancora quello di
      myGlass e la tavolozza del telefono viene dallo stesso colore), `published-new` (la pagina Widget si apre su
      "Dalle tue app").
    - `published-photo`, lo stesso aggiornamento su un telefono come tanti: il tema Chiaro sopra una foto scura e il
      resto com'era il primo giorno, con in più una cartella, il widget di un'altra app, una seconda pagina e un widget
      fatto a mano sul vetro. È la Home a cui la 0.5.0 cambia di più l'aspetto: nella 0.4.0 lì ogni cosa era un foglio
      chiaro. I passi sono quelli di `published`, tranne lo sfondo di myGlass sul telefono, e cosa c'è di scelto lo dice
      un'altra tabella (`DARK_PHOTO`). `photo-home` (si apre la stessa Home, senza niente della prima volta, con le
      stesse cose agli stessi posti e dietro la stessa foto; dock, «Cerca», cartella e widget non sono fogli chiari:
      accanto all'esito c'è quanta luce ha ognuno, e quanta la foto lì di fianco. Coi fogli della 0.4.0 erano da 0,44 a
      0,68 in più, ora al massimo 0,08, e oltre 0,25 è `FAIL`; foto `published-photo-before-*.png` e
      `published-photo-after-*.png`, da guardare una accanto all'altra), `photo-settings` (come `published-settings`),
      `photo-used` (l'elenco delle app, la ricerca, il menu di un'app, la cartella, il menu del widget dell'altra app,
      Aspetto e la Home in modifica si aprono uno dopo l'altro, e da ognuno si torna col gesto Indietro: una foto di
      ognuno, `published-photo-list.png`, `-found`, `-menu`, `-folder`, `-guest-menu`, `-look` e `-edit`. E nella ricerca né
      il campo né il riquadro sono fogli chiari, con la misura di `photo-home`. Se il gesto non arriva si riapre quello che
      era aperto e se ne fa un altro, una volta sola, e l'esito lo dice: due di fila no, o un posto che ne vuole due
      passerebbe. Senza la cartella o il widget dell'altra app è `not seen`).
    - Con le app vere, solo se li si nomina (`'inputs[only]=apps apps-menus apps-widgets apps-sizes apps-offers'`): quelle
      dell'emulatore non hanno icone vecchie né menu con molte azioni, e i loro widget non li usa nessuno. Sono 29, di
      F-Droid, scelte perché insieme abbiano di tutto: 14 con un'icona vecchia (disco, tessera, sagoma, tratto, disegno
      ritagliato), 15 con una adattiva, con e senza disegno in un colore; 13 hanno azioni e 18 widget, di quelli di tutti i
      giorni (meteo, note, calendario, attività, musica, abitudini). Quali, e perché ognuna, lo dice `.github/real_apps.py`:
      le fissa per versione e SHA-256 e le scarica (192 MB; poi le tiene la cache di Actions, finché l'elenco non cambia).
      Nel repository non ce n'è nessuna, e quel job non ha segreti. F-Droid ogni tanto risponde 502: le si chiede ancora,
      anche alle sue copie, e si va avanti se ne mancano fino a sei. Si lanciano prima di una Release, e quando cambia
      qualcosa in `apps/`, `guest/` o `home/TileMenu.kt`; le foto vanno guardate, sono lì per quello.
      - `apps`: `apps-looks` (la Home piena, il dock, una cartella chiusa e aperta, l'elenco, sotto sette aspetti; in ogni
        icona si vede qualcosa, di vetro resta qualcosa di quello che ha dentro a colori, e a colori una vecchia che è già una
        tessera o un disco riempie la forma, o se è bianca è un timbro sulla sua placca chiara, `FILL`), `apps-search`
        (per nome, per a cosa serve, per un'azione), `apps-measures` (l'elenco con tutte si apre: la Home non si ricompone).
      - `apps-menus`: `apps-menus` (il menu di ogni app con azioni: ce ne sono quante ne ha Android), `apps-actions`
        (quattro portate sulla Home).
      - `apps-widgets`: diciassette sulla Home, ognuno passando dalla domanda di Android e dalle sue impostazioni, con
        qualcosa da mostrare (appuntamenti, note, attività, brani); sullo sfondo di Chiaro, su una foto scura, sotto Scuro,
        e con la lastra messa a mano. E `apps-glass`: sullo sfondo di Chiaro l'agenda, bianca solo nel titolo, ha la lastra scura
        da sola, che resta, e le sue righe ne raggiungono il bordo; il menu del calendario, che ha il suo fondo, di un vetro non
        dice niente; quello della batteria, di una cella, lo mette e lo toglie, e dopo la scelta è di nuovo della Home. E
        `apps-lists`: gli elenchi che hanno dentro scorrono, e quello delle app resta chiuso.
      - `apps-sizes`: un dito li stringe e li allarga, in larghezza e in altezza; uno che dice di poter essere più piccolo e qui non
        può è `FAIL`, e così uno che non riprende la sua misura; se di nessuno si sa quanto può essere piccolo è `not seen`. Quali
        non sono arrivati sulla Home lo dice la riga, e perché lo fa vedere `apps-ask-…-not-there.png`.
      - `apps-offers`: `apps-offers` ("Dalle tue app" con ogni anteprima; se in fondo all'elenco manca un'app che per Android
        offre widget è `FAIL`), `apps-asks` (WiFi Widget chiede di mettere sulla
        Home il suo widget, Fossify Notes una scorciatoia a una nota: il pannello, "Aggiungi", e sono lì).

      Il 26 dicembre 2026 `apps` e `apps-menus` duravano da 10 a 11 minuti e mezzo, `apps-offers` 7 al più, `apps-sizes` da 14
      a 18 e `apps-widgets` da 17 a 19, con Android 15 a un minuto dai 20 di `LIMIT`: due passano i 12 di `ROOM`, e la corsa lo
      dice, ma non allungano quelle senza di loro. Con Android 15 e 17 gli esiti sono gli stessi. Il 25 dicembre due
      controlli sono caduti per un difetto vero, corretto prima della 0.5.0: `apps-looks` (di vetro pMetro e Notally erano un
      quadrato pieno) e `apps-sizes` (Auxio dice di poter essere alto una cella, e ne restava due). Gli altri difetti li hanno
      trovati le foto: dopo una correzione delle icone si confrontano una per una quelle di prima e di dopo
      (`apps-where.json`, nei risultati, dice dove sta ognuna), perché una ne sposta altre: chieste ad Android più nitide,
      una era finita sull'altra placca.
    - `browser`, che una corsa intera lascia fuori: un browser vero della famiglia di Vanadium, Cromite per x86_64, scaricato
      ogni volta nell'ultima versione (350 MB), chiede di mettere sulla Home un sito e una web app. Le due pagine sono nostre
      (`.github/sites.py`): le dà la macchina della corsa, e il telefono le vede come `http://localhost` (`adb reverse`), che
      per un browser vale quanto `https`. `browser-site` (dal menu del browser al pannello di myGlass, col titolo della
      pagina e il nome del browser; sulla Home l'icona è il disegno che il browser ha dato ad Android, confrontato punto per
      punto com'è disegnato da `IconArt` (quello del sito è una tessera di un colore, e riempie la forma: `tile_colour`), col
      distintivo del browser; un tocco, col browser chiuso, lo apre su quella pagina), `browser-app` (la web app
      installata dal browser: Cromite non ne fa un'app di Android, chiede una scorciatoia anche per lei, e un tocco la apre
      senza la barra del browser; se un giorno ne facesse un'app è `not seen`, e lo dice), `browser-again` (tutti e due
      ancora, uno dopo l'altro senza passare dalla Home, con un altro nome scritto nella finestra del browser: dopo un
      force-stop ci sono, disegnati com'erano, e la ricerca li trova per nome e ne apre uno; una web app chiesta da "Create
      shortcut" si apre nel browser come un sito, e così vuole lui), `browser-words` (fatto browser del telefono col ruolo
      `android.app.role.BROWSER`, senza motore scritto la riga del web dice «Con Cromite» e un tocco gli dà le parole con
      `WEB_SEARCH`, visto nella riga START di Android, senza la finestra di Android che chiede quale attività: quale le prende,
      quale resta davanti, e dove sono le parole (nella sua casella, o in quello che mostra); poi il browser di prima torna
      quello del telefono; se Cromite non prendesse le parole è `not seen`, e la riga deve chiedere un motore). Le domande del primo avvio le passa leggendo lo
      schermo, anche quelle che non conosce. Quello che non riesce al browser è `not seen` col motivo, e si capisce da tre
      file: `browser-screens.txt` (cosa c'era sullo schermo a ogni passo), `browser-*-browser.txt` (cosa ha chiesto alle
      pagine, e cosa ne ha scritto Android), `browser-*-given.png` (il disegno che ha dato). In Chromium 153 la voce del menu
      è "Install and create shortcut", non più "Add to Home screen". Provato il 25 e il 26 dicembre 2026 con Android 15 e 17.
  - Nei risultati della release `checks.txt`, `crash.txt` (vuoto se myGlass non è mai caduta) e `timings.txt` sono di
    tutti i gruppi, con le foto accanto. In `crash.txt` c'è qualcosa anche quando un gruppo non è arrivato in fondo, o myGlass
    si è bloccata. Nella cartella di ogni gruppo ci sono i file che ogni emulatore ha per sé:
    `log.txt`, quello che Android ha scritto di myGlass, e quello che scrive chi disegna per le app (etichetta `HWUI`,
    tranne i fotogrammi in ritardo: con Android 15 Skia dice lì quello che non gli riesce; visto per una foto che non
    si legge, non per uno shader che la scheda grafica rifiuta. Una quarantina di righe per gruppo sono le due che ogni
    app dell'emulatore scrive quando parte, `Unknown dataspace 0` e `Failed to initialize 101010-2 format`: non dicono
    niente); `crash-others.txt`, quello che è caduto e non è myGlass
    (un'app o uno strumento dell'emulatore: può essere il motivo di un `not seen`); `appwidget.txt`, quello che
    Android dice dei widget (`dumpsys appwidget`): quali offre ogni app, quali tiene per myGlass. `log-first-run.txt`
    ha ogni activity che parte, finisce o viene rifatta al primo avvio, e perché. Se va storto qualcosa prima dei
    controlli di un gruppo (l'installazione, il primo avvio) c'è una riga in più col nome del gruppo, e la foto
    `<gruppo>-not-ready.png`.
  - Quanto dura è in `timings.txt`: ogni controllo, ogni gruppo, tutta la corsa. Una corsa dura quanto il suo gruppo più
    lungo e altri 5-8 minuti, per compilare l'APK (il 26 dicembre 2026 da 2 minuti e mezzo a 5 e mezzo) e preparare
    l'emulatore, se nessun gruppo aspetta una macchina. Nelle corse intere di quel giorno, una con Android 15 e una con
    la 17, lanciate insieme a una del debug: `sources-seen` e `house-trust` poco più di 12 minuti con Android 15 (743 e
    728 s: passano i 12 di `ROOM`, e la corsa l'ha detto), 8 e mezzo e 10 con la 17; `messages` fino a 11 e mezzo,
    `search` e `resize-seen` fino a 10 e mezzo, `house` e `pins-actions` fino a 9 e mezzo, `focus` e `home` fino a 9,
    `look`, `start`, `folders-seen`, `shape-panes`, `pins` e `pins-seen` fino a 8 e mezzo, `phone`, `memory`,
    `memory-long`, `guests` e `resize` fino a 8, `house-seen` fino a 7 e mezzo, `folders` e `shape` fino a 7,
    `shape-seen` e `focus-seen` fino a 6 e mezzo, `sources` fino a 6, `shape-pages` fino a 5 e mezzo, `published-photo`
    5, `published` 3 (4 se la versione pubblicata conosce i widget delle altre app); `browser`, lanciato a parte, 7 e
    mezzo; `space`, lanciato da solo, 5 con Android 15 e 7 con la 17; `web`, lanciato da solo, 3 con Android 15 e 2 e mezzo
    con la 17. Con la stanza e le persone (corse del 26 dicembre, sera, su `feature/house-rooms`): `house` 10 e mezzo con
    Android 15 e 8 con la 17 (631 e 463 s; con `house-rooms` dentro era arrivato a 809 s su una macchina lenta, e ora quel
    controllo sta in `house-board`), `house-board` 4 (233 e 221 s), `house-people` 6 (358 e 321 s), `house-seen` 12 con
    Android 15 su una macchina lenta (724 s) e 7 e mezzo con la 17. Su una macchina lenta un gruppo dura anche un quarto di
    più (una volta `look` 12 minuti e mezzo, dove ne voleva 10). Uno dopo l'altro gli stessi controlli vorrebbero quasi
    quattro ore.
    I gruppi sono trentaquattro, senza quelli che partono solo col loro nome (`BY_NAME`), e GitHub dà venti macchine alla
    volta, anche a più corse insieme: in una corsa intera almeno dieci aspettano che altri finiscano. Quel giorno con
    Android 15 hanno aspettato in undici, fino a 11 minuti, e la corsa è durata 29; con la 17, pronta un minuto dopo,
    hanno aspettato tutti, da 6 a 23 minuti, e la corsa è durata 38.
  - **Aggiungere un controllo**: in `timings.txt` si cerca un gruppo che abbia posto. Un gruppo è pensato per 12
    minuti al massimo (`ROOM`): se li passa la corsa avvisa, e dopo 20 (`LIMIT`) non comincia nessun altro suo
    controllo, e quelli rimasti sono `not seen`. Si scrive la funzione in `preview-release.py` (`raise Wrong` è
    `FAIL`, `raise Unseen` è `not seen`, il testo che restituisce va accanto all'esito), la sua riga in `STEPS` sotto
    quel gruppo e il suo nome qui sopra. Un nome dato a due cose dello script ferma la corsa prima che cominci, e dice
    quale (`twice`): due rami che ne aggiungono uno uguale si uniscono senza conflitto, e vale solo l'ultimo. Così una foto
    chiamata come un controllo: quella della fine del controllo le va sopra. Può contare su quello che i controlli prima di
    lui hanno lasciato in quel gruppo, mai su un altro gruppo. Se nessuno ha posto, una riga `group("nome", OPENED)` ne
    comincia uno nuovo (`OPENED`: myGlass aperta la prima volta e Aspetto chiuso; `A_GUEST`: un widget di un'altra app
    sulla Home; `A_FRIEND`: l'amica installata, con le sue conversazioni; `A_HOUSE`: con la sua casa, già accesa):
    costa un emulatore, non tempo. Mentre ci si lavora si lancia solo quel gruppo; tutta la corsa una volta, alla
    fine.
  - **Un'impostazione nuova** va anche in `CHOSEN` di `preview-release.py`, con un valore diverso da quello di
    partenza, insieme alla novità che la porta: la versione pubblicata non la conosce ancora e la lascia (lo dice la
    riga di `published-home`), dalla Release dopo l'aggiornamento non la può perdere senza che si veda. Se una versione
    sposta o rinomina di proposito qualcosa in `settings.json`, `published-settings` è `FAIL` finché lo script non sa
    dov'è finito. La misura della Home è nella Home che lo script le dà (`MEASURE`), con una pagina vuota tenuta e la
    seconda pagina come quella del tasto Home (`PAGES`), e una versione che non le conosce le lascia come una scelta che
    non conosce. C'è anche il blocco: l'ultimo controllo del gruppo, il solo che modifica la Home col dito, prima la
    sblocca dal suo menu. In `DARK_PHOTO` non va: `published-photo` è il telefono di chi non ha toccato quasi niente.
  - **Quando esce una Release** la versione da cui cominciano `published` e `published-photo` cambia da sola: si lanciano
    quei due gruppi su `main` (`only`: `published published-photo`) e si leggono le righe di `published-home` e di
    `photo-home`, che dicono da quale versione a quale e cosa la versione pubblicata non ha tenuto di quello che le è stato
    dato. Delle schermate della versione pubblicata lo script
    non sa niente: chiude col tasto Indietro quella della prima volta, scrive le scelte in `settings.json` e lascia che
    sia lei a riscriverlo, riconosce i riquadri dai nomi; lo sfondo lo imposta dalla schermata di Android. Se un gruppo è
    `not seen` il motivo dice dove si è fermato, prima dell'aggiornamento: se la versione pubblicata salva in un altro
    modo si correggono `CHOSEN`, `DARK_PHOTO` e `MADE`. È `not seen` anche su un ramo più vecchio di lei (Android
    non torna indietro): ci si unisce `main`. Quella corsa su `main` lascia l'APK pubblicato nella cache di Actions, dove
    lo trovano tutti i rami: GitHub conta ogni download, e così le prove non ne aggiungono (la cache scade dopo 7 giorni
    senza corse).
    Dopo quella corsa si aggiungono i file di quella versione a quelli che i test rileggono: su un ramo suo,
    `.claude/compiti/saved.sh v0.5.0` (il tag della Release) li scrive col codice di quel tag. Se salva qualcosa che la
    versione prima non salvava non scrive niente e dice cosa: ogni cosa vuole un valore in `Saved.kt`, lì accanto. La Home
    (`0.5.0-home.json`) la prende da quella corsa, che per questo vuole il gruppo `published`: se non c'è lo dice.
  - Quando i controlli stavano tutti in un emulatore solo, dei widget delle altre app si è tolto per il tempo: il
    force-stop a parte (lo copre l'aggiornamento), le foto dei riquadri sotto Ambra e della scheda della misura sotto
    Carta, un riquadro che aspetta tolto col suo tasto in modifica. Provati nelle quattro corse del 23 dicembre 2026,
    prima di `system-colours`; ora il posto per rimetterli c'è.
  - Sei cose dell'emulatore (Android 15). Quello che si scrive in un campo si manda una lettera per comando
    (`type_in`): quelle di un solo `input text` hanno tutte l'ora della prima, e Android butta quelle vecchie di 10
    secondi. E col cursore che lampeggia lo schermo non è mai fermo per `uiautomator`: prima di leggerlo un dito muove
    l'elenco, e la tastiera se ne va (`begin_to_scroll`). Il suo `grep -E` cade (SIGSEGV in `regexec`) quando il pattern
    ha un insieme tra parentesi quadre e una riga ha un byte non ASCII: nei pattern mandati all'emulatore niente
    `[...]` (`keep_log`). Con `-i` ogni lettera diventa un insieme, e la libreria C di Android 15 guarda ogni byte sopra 127
    oltre 512 MB più in là della tabella dell'insieme (`regex2.h` di bionic: `ch < NC` con un numero negativo; corretto in
    Android 16, `(unsigned)ch < NC`): `grep -i` cade (SIGSEGV in `mstep`; sui file di myGlass in
    `cache/oat_primary/x86_64/base.art`, che scrive ART) o legge quello che c'è lì e trova quello che non c'è. Chi cade non
    trova niente: fino al 26 dicembre 2026 `messages-quiet` su Android 15 passava senza aver letto quei file, e una volta
    è caduto con una lista vuota (51997987073). I file si leggono qui (`kept_by`; `messages-quiet` li copia in un momento e
    ne guarda i byte), e il `grep` dell'emulatore resta solo come testimone (`messages-quiet.txt`). La finestra della
    tastiera resta al suo posto da due a quattro secondi dopo che non si vede
    più: un dito che scende lì nel frattempo è suo, myGlass non lo riceve mai, e lo dice solo il log di Android
    (`Touched window was removed: … InputMethod`; `dumpsys input` dice chi ha il tocco). Nella Preview di debug la
    pagina in più della Home in modifica così non girava, tre corse su cinque il 24 dicembre 2026: ora quel dito viene
    prima che la ricerca scenda (`preview.sh`). Il widget del suo Calendario cade da solo appena ha un evento da
    mostrare, in qualsiasi Home (un `Long` convertito a `Int` in `CalendarAppWidgetService`, visto nel log): non serve
    a provare niente. Di quello che sta in parte sotto altro `uiautomator` dice solo il pezzo che resta fuori, e il centro di
    quel pezzo non è il suo: il tasto di Oggi, coperto in alto dalle icone, sembrava 6 dp più in basso, e un dito «a 20 dp»
    da lui lo toccava (`resize-leave`, 25 dicembre 2026). Nel suo primo fotogramma una Home appena avviata non sa quanto
    sono alte le barre di Android, e tutto è più in su: una lettura dello schermo può durare tre secondi e cominciare lì. Chi
    conta i punti da un riquadro letto subito dopo un avvio, o confronta dove sta, lo chiede a `placed` o a `settled`, che ne
    vogliono due letture uguali (`resize-seen`, 26 dicembre 2026).
  - La tacca del telefono, e con lei una barra di stato alta il doppio, la dice ad Android l'emulatore appena partito. Se
    in quel momento `adb root` chiude adb si perde (tre gruppi su dodici in una corsa del 25 dicembre 2026), e in quella
    corsa ogni Home ha altre celle. La chiede anche `cutout` (`ui.py`), che guarda quanto è alta la barra e se è rimasta
    bassa chiede ancora: com'è andata lo dice la riga `The status bar is …` nel log del lavoro. La barra di Android 17
    riguarda la tacca solo quando cambia qualcosa di Android, non della sua interfaccia: `cutout` accende anche i gesti di
    navigazione, che ogni corsa vuole.
  - Una sfumatura con più di tre colori (un `Brush` con quattro punti) fa morire l'emulatore della Preview mentre Aspetto è
    sullo schermo: `The emulator does not answer any more`, in sei gruppi di due corse del 25 dicembre 2026, per l'ombra sotto
    il pallino dei cursori. A un telefono vero non succede, ma qui dopo non si prova più niente: al più tre colori, o due
    sfumature una sull'altra (`Knob` in `ui/Kit.kt`).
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
    Android: quelli di tutti i giorni (meteo, musica, note) li hanno i gruppi con le app vere, `apps-widgets` e
    `apps-sizes`; quelli che vogliono un server (Home Assistant) si provano sul telefono.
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
  prima); ogni errore dice cosa fare. Le novità di una versione stanno in `docs/releases/vX.Y.Z.md`, in italiano e in
  inglese: se sulla pagina della Release non c'è scritto niente ce le mette il workflow, dopo l'APK; un testo scritto
  dall'utente resta il suo, com'è. Senza quel file la corsa a mano si ferma, quella di un tag avvisa e l'APK esce lo
  stesso.
- **Cosa può l'APK**: `.github/apk_guard.txt` ha i permessi, i componenti esportati, quelli chiusi che hanno un permesso (è
  così che un'app prende notifiche, schermo o VPN, senza un `uses-permission`) e le app che myGlass vede (`<queries>`), anche
  delle librerie, uno per riga col suo perché. Ogni Preview della release e ogni Release lo confrontano con l'APK: di più,
  di meno o senza protezione è rosso. L'elenco cambia solo con un commit che dice perché; un permesso in più, o uno di
  quegli accessi, col sì dell'utente. `INTERNET` c'è solo per i risultati del web chiesti con un tocco (decisione
  dell'utente, 26 dicembre 2026), e `apk_guard.py` non lo rifiuta più da sé.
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
- In `.claude/agents/` ci sono gli agenti (sviluppo, prove, rilascio, revisione, ed estetica, il direttore artistico, che
  guarda le foto e non cambia il codice); il coordinatore si avvia con `claude --agent coordinatore`.
- Sfondi: `python3 tools/wallpapers/make_wallpapers.py` (serve `skia-python`, che su una macchina senza schermo vuole anche
  `libEGL.so.1`, dal pacchetto `libegl1`) li ridisegna tutti, da `bands.sksl`
  (Chiaro, Scuro, Monokai) e da `sheets.sksl` (Ambra, Duna, Laguna, Carta, Alba, Velluto): quelli che ci sono già
  escono identici byte per byte. Un tema nuovo: `docs/THEMES.md`; `BuiltInThemesTest` controlla ogni file di
  `assets/themes`, e la Preview fotografa da sola Home, elenco delle app, ricerca e Aspetto di ogni tema dopo i primi
  tre (gruppo `themes`), e quello che dà al telefono (gruppo `phone`): blocco schermo, impostazioni rapide,
  Impostazioni. Android del primo colore `system` tiene solo la tonalità e la schiarisce: arancione, rosso e rosa
  lì si somigliano, e si vede solo in quelle foto (`system-quick-<id>.png`).
- Caratteri: Inter (OFL, `licenses/Inter-OFL.txt`), ridotti a latino, greco e cirillico con `pyftsubset`.
