# Il vetro, i movimenti, la frequenza dello schermo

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
  Il benvenuto (`ui/WelcomeScreen.kt`): sfogliando, una scheda ai lati è al 92% (`Motion.SIDE_HOME`) e il nome sotto passa
  da una all'altra, letti dove si disegnano. Andandosene, la Home in mezzo cresce fino a essere lo schermo, con gli angoli
  fino a 0, con `Motion.Settle`: è il livello della sua scheda, disegnato sopra la pagina, perché il pager taglia quello che
  esce dai suoi lati. Titolo, vicine e tasti sbiadiscono nel primo terzo (`Motion.WELCOME_GOES`), e dall'85% della strada
  (`Motion.HOME_UNDER`) il benvenuto sbiadisce sopra la Home vera, già scoperta (`parting` in `Root`). Dove il tema non è
  ancora quello della scheda, o la scheda non è intera, se ne va con `fades`, come le altre.
- «Ho trovato myCar» (`search/FamilyCard.kt`): sotto la scheda la Home arretra e il velo scende con lo stesso codice e
  lo stesso avanzamento della ricerca in focus (`found` di `Stage`, `behindSearch` in `home/Sheet.kt`, `Veil(seen)` in
  `home/Library.kt`, e lo sfondo sfocato di `Wallpaper`): nessuna immagine e nessuno shader nuovi, la Home non si ricompone.
  La scheda è una lastra sola, il vetro del riquadro dei risultati, disegnata col `PanePainter` dove la scheda è a ogni
  fotogramma, come il campo della ricerca: la scheda si piazza una volta (`CardPlace`) e si sposta nel livello. Dentro
  niente è un vetro. I suoi angoli seguono quelli dello schermo: il `RoundedCorner` di Android in basso a sinistra meno il
  margine della scheda (`SIDE`), mai meno di 24 dp (`cardRound` in `Kin.kt`, con `KinTest`; dove Android non lo dice, 24),
  contato una volta per vista e densità (`rememberCardRound`): con lui il vetro, il suo fondo dove non c'è foto e il taglio di
  quello che scorre. Viene da 640 dp più giù con `Motion.SearchSettle`; le due insegne partono a 120 ms, 96 dp ciascuna,
  con `Motion.Arrive`, e il telefono fa un tic (`CLOCK_TICK`) quando si toccano, programmato sul tempo (`reaches`), non
  guardando i valori; senza animazioni di Android è tutta lì subito e niente tic. Va via con `Motion.Settle`, anche da
  dove un dito l'ha tirata giù (`KinCard`). Nel debug `--el found_at <ms>` la ferma a quel millisecondo (`along`).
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
