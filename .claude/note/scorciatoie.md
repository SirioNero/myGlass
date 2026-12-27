# Quello che le app chiedono di mettere sulla Home: siti, contatti, azioni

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
