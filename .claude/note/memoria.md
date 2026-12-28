# La pagina Misure e la memoria delle immagini

- La pagina Misure, in fondo ad Aspetto (`ui/MeasuresScreen.kt`; i conti in `ui/Measures.kt`, puri, con test), è per chi
  non può guardare il telefono da un computer: registra dieci secondi di Home e dice quanti fotogrammi sono arrivati
  tardi, a che ritmo, e quanto lavoro ha fatto myGlass. I contatori contano solo mentre registra. Sotto "Memoria in uso"
  dice dove va quella delle immagini: quante ne tiene myGlass e quanti MB, per lo sfondo, le icone e le foto nei widget
  (le conta `Held`, `glass/Held.kt`: chi tiene un'immagine la segna con `held(Keeps.…)`, e segnarla non la trattiene), e
  "Il resto", che è quello che Android conta e myGlass non tiene, detto anche in schermi interi; sotto c'è scritto cosa
  può esserci (finestre e livelli, i widget delle altre app, quello che la scheda grafica mette da parte) e che il conto
  di Android può essere di cinque minuti prima. Di cosa è fatto davvero non lo sa nessuno finché non lo dice un
  telefono: nell'emulatore Android non conta immagini e quella riga non c'è, e la Preview di debug la fa vedere dicendo
  alla pagina un numero (`--ei graphics`, vedi Build in `CLAUDE.md`; `measures.png`). Le conta quando è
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
  - Un'immagine si tiene grande quanto si disegna (le foto dei widget: `rememberPictures` in `widget/WidgetView.kt`; la copertina
    di quello che suona, una sola e al più 1 MB: `Players.square`, che se ne va quando sulla Home non c'è più un widget che la
    mostra, né uno che «Annulla» può rimettere), e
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
  - Il benvenuto ha tre sfondi in piccolo, uno per scheda e grandi quanto lei (`rememberSmall`: nell'emulatore 660×1470,
    3,9 MB l'uno, con la loro copia sfocata), e icone da 42 dp, una misura che la Home non tiene per altro (40 è quella
    dei segni della ricerca, `MARK`, che tiene): se ne vanno con lui (`Backdrop.free`, e `MyGlass.spare` quando la
    pagina va, che le trova con `ofOtherSides`; `WelcomeTest` guarda la misura). Ogni scheda ha un livello suo
    (`rememberGraphicsLayer`), da cui la Home in mezzo cresce andandosene: un elenco di cose da disegnare, non
    un'immagine. Una scheda compare sbiadendo cosa per cosa (`ModulateAlpha`), senza un'immagine di sé. E non si taglia
    alla forma di un telefono: un taglio così, che non è un rettangolo né un rettangolo tondo, Skia lo fa con
    un'immagine del taglio, rifatta ogni volta che la scheda cambia misura, cioè a ogni fotogramma mentre si sfoglia; da
    ferme, nell'emulatore, da 0,75 a 1 MB da parte per scheda. La scheda si taglia solo al suo rettangolo, che non costa
    niente, e il disegno dipinge il suo sfondo già in quella forma (`HomeSketch` con `corners`); quello che ci sta sopra,
    come l'ombra del dock, che arriva agli angoli, si taglia al rettangolo tondo più stretto che la tiene (`HOLDS`), che
    la scheda grafica fa mentre disegna. Quella che cresce ha gli angoli del suo viaggio, e lì il taglio resta.
  - Le barre di Android il benvenuto le prende dal primo fotogramma, anche quando non si vedono (`rootWindowInsets`):
    disposte senza, le schede sono più grandi (nell'emulatore 713×1584 invece di 660×1470) e ognuna disegna uno sfondo di
    quella misura, che resta da parte sulla scheda grafica quando arriva quello giusto: tre immagini da 4,31 MB, in un
    processo appena nato, e non sempre (corse 52176179059 e 52183217501). Prese così, col benvenuto sulla scheda grafica
    ci sono 27,5 MB, e 0,25 da parte, con Android 15 e con 17 (corse 52187857178 e 52190357812). Lo guarda
    `memory-welcome`.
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
    vorrebbe un fotogramma senza niente dietro. Mentre Aspetto, o una sua pagina, mostra l'altra metà del giorno `Root` ne
    tiene due in più, quelli della metà del telefono (`HomeState.spare`), che di solito sono quelli che erano sullo schermo e non si rifanno:
    il tasto Home chiude Aspetto senza passare dalla pagina, e senza di loro la pagina che sbiadisce e la Home cambierebbero
    tema a metà, quando lo sfondo di quella metà è stato rifatto. Se ne vanno appena la pagina torna alla metà del telefono o
    se ne va. Misure, che porta la metà di Aspetto (`pagine.md`), li conta solo se Aspetto mostrava l'altra: allora ci sono.
    Le immagini delle cartelle chiuse sono al più 12, contate tra le icone.
    Le immagini piccole della ricerca (`search/Files.kt`, `People.kt`, `Shortcuts.kt`, `DownloadIcons.kt`: fino a 80 tra
    miniature dei file e copertine, 40 facce dei contatti, 40 foto delle conversazioni e 40 icone delle app da scaricare)
    se ne vanno un minuto dopo che la si è chiusa, o quando la loro fonte si spegne, e la pagina Misure non le conta.
    Le copertine delle app di musica (`search/PlayerCovers.kt`, al più 12 per app, 40 dp) e le immagini dei risultati del web
    vanno con le parole per cui sono venute; una ricerca tenuta (`Keeping`) le tiene finché c'è lei, al più per il tempo di
    «Tieni la ricerca» (di serie 5 minuti, fino a 60), poi le lascia: nemmeno quelle le conta.

- «Ho trovato myCar» non ha immagini sue: le insegne sono icone disegnate da `AppIcon` (72, 56, 40 dp; 32 nella riga della
  pagina Ricerca), che `spare` toglie come le altre grandezze, e le icone dei servizi di myCar si leggono dalla sua porta
  grandi quanto si disegnano (20 dp), segnate `held(Keeps.Icons)`, e stanno in memoria solo mentre la scheda c'è.