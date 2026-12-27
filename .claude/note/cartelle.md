# Le cartelle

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
- Coi pallini delle notifiche una cartella piccola ha quello di tutte le sue app insieme, col morso nella lastra; una grande ne ha
  uno su ogni iconcina che sta da sola, e sull'ultimo posto per tutte le altre, anche quelle che lì non si vedono (`minisSpots` in
  `FolderIcon.kt`), almeno 6 dp. Chiusa, piccola o grande, ha sempre il pallino e mai il numero, anche con «Numero»: il morso di un
  numero taglia le iconcine (già con una cifra l'angolo della terza, `DotTest`; con «99+» quasi metà, e un pezzo della seconda).
  Quella piccola ha il pallino di «Pallino», 0,17 del lato, senza i 6 dp delle iconcine, che sotto i 35 dp di lato (sei colonne e
  icone piccole) lo farebbero più largo, e di nuovo nella terza. La somma la dice TalkBack, dopo il nome. Vedi `icone.md`.

