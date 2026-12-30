# I controlli della Preview della release, gruppo per gruppo

- Con `variant: release` la Preview prova invece l'APK della release (R8, chiave usa e getta) con
  `.github/preview-release.py`, toccando quello che c'è scritto sullo schermo come farebbe una persona. Esiti in
  `checks.txt`: `ok`, `FAIL` (la corsa finisce in rosso), `not seen` (l'emulatore non ci è arrivato: non dice
  niente dell'app). Dopo ogni controllo una foto, e si guarda che myGlass sia ancora lo stesso processo, senza crash
  né blocchi. I controlli, per gruppo (`STEPS`), ognuno su un emulatore suo dove myGlass è appena installata:
  - `start`: `install`, `first-run` (il benvenuto al posto di Aspetto, col telefono chiaro: Laguna · Chiaro · Scuro, Chiaro
    in mezzo e messo; Scuro portato in mezzo da un dito che fa scorrere la scheda e si ferma, poi Chiaro e Scuro da un
    tocco; «Comincia», ed ecco la Home coi suoi widget e Scuro. `first-run-first.png` è lo schermo appena Android dice che
    il primo fotogramma è disegnato, solo da guardare: il benvenuto, e non una finestra vuota), `welcome-panes` (la scheda
    di Scuro nel benvenuto, riaperto, ha le lastre della Home in Scuro e nessun'altra: Orologio grande, Batteria e Oggi,
    dal loro bordo, che nella scheda si guarda tanto più da vicino quanto è più piccola; foto `welcome-panes-home.png` e
    `welcome-panes-card.png`. Con le lettere misurate nella densità dello schermo e non in quella della scheda, lì
    Batteria e Oggi avevano una lastra), `first-run-home` (il
    benvenuto c'è in ogni Home che Android apre, finché non lo si chiude; e per un'altra barra di navigazione Android non
    rifà la Home), `first-run-ask` (con un'altra Home: il tasto chiede ad Android di essere la Home, e c'è «Non ora», che
    apre la Home di myGlass come un'app; Indietro lascia l'app e il benvenuto resta. Alla domanda di Android si dice no:
    con «Cancel», poi con «Cancel» e «Don't ask again» spuntato (Android chiede ancora), poi con la casella spuntata e
    «Set as default»; da lì Android risponde no da sé, senza mostrare niente, e il benvenuto apre la pagina delle app Home
    di Android. Lì si sceglie myGlass (Android 17 chiede ancora se cambiare la Home, e gli si dice «Change»): la pagina se ne
    va da sola, o con Indietro, e il benvenuto va nella Home. Accanto
    all'esito quanto ha messo Android a rispondere ogni volta, scritto da myGlass nel log (da sé, 230 ms nell'emulatore con
    Android 15); foto `first-run-ask-*.png`, con la casella com'era al tocco), `search-themes` (foto dei
    risultati della ricerca e della sua pagina con un tema chiaro, uno scuro e Carta: sta qui perché qui c'è posto),
    `added-widget` e `added-icon` (con la pagina in vista piena, scritta a mano in `settings.json`, un widget dalla
    pagina Widget e un'app dall'elenco vanno nella pagina dopo, e la Home ci va da sola; qui per lo stesso motivo),
    `chosen-later` (myGlass chiusa da Android, `am kill`, mentre il suo selettore di file è davanti: la copia è lo stesso
    nel file scelto, un tema aperto da un file è messo, e la pagina è di nuovo lì; e il benvenuto, lasciato per un'altra
    app e ritrovato col tasto Home, due volte com'era e una con myGlass chiusa intanto da Android, c'è ancora, e la copia
    scelta dopo, da Aspetto, è letta, `chosen-later-first.png`. Con quello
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
  - `memory`, la memoria delle immagini (`memoria.md`). A ogni tappa `dumpsys gfxinfo` dice quanti MB myGlass ha sulla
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
    restano 20, e senza `onStop` tutte e 48), `memory-welcome` (il benvenuto, fatto ripartire da Android e non col tasto
    Home, che lo chiuderebbe, coi suoi tre sfondi in piccolo e le icone da 42 dp: in tutto, da parte o no, non più di quanto
    può avere un giro della Home, dell'elenco e di Aspetto, `TOUR`, che è pesato così; e passato lui, sulla Home, in uso
    sulla scheda grafica al più 2,5 MB più della stessa Home partita senza, `WELCOME_LEFT`, cioè un foglio di lettere e non
    l'immagine di una scheda, e non più immagini dello sfondo né icone; foto `memory-welcome-cards.png`).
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
    niente di più; poi un altro tema, un'altra Home e la foto cancellata: un file a metà non cambia niente, e il log dice
    perché col nome che ha nel codice, `NoBackup`, che R8 faceva di tre lettere (`proguard-rules.pro`); quello
    intero riporta tutto com'era, anche dove cercare, senza domande di Android, e il widget dell'altra app è ancora
    quello che Android ha; una fonte della ricerca che questa versione non conosce torna anche lei),
    `look-moved` (la stessa copia come l'avrebbe fatta un altro utente del telefono, con due app
    che qui non ci sono, rimessa da Aspetto passato il benvenuto: le icone trovano le loro app, la domanda dice quante ne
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
    l'APK di release, e il suo codice al byte, dove si pesa una regola di R8, e che le icone ci sono non compresse),
    `search-download-letter` (Kodi, senza icona nell'indice, ha la
    sua lettera), `search-download-icon-dense` (a 560 dpi, come un telefono a piena risoluzione, l'icona di Kore, che riempie la sua forma),
    `search-top` (un gruppo che arriva dopo, sopra gli altri, si vede anche con la tastiera, e non finisce dietro il
    campo; le app da scaricare arrivano sopra la riga del web solo se rispondono entro l'attesa della ricerca, e
    nell'emulatore ogni tanto tardano: allora stanno sotto, com'è giusto, lì non c'è niente da guardare, e lo script
    riscrive le lettere, tre volte al massimo, e dopo è `not seen`: `search-top-late.png` è la foto di quando è
    successo).
  - `search-allowed`, quello che si chiede ad Android e quello che ne viene, a parte perché insieme a `search` passava i 12
    minuti: `search-people` e `search-files` (dalla riga in fondo ai risultati alla domanda di Android; poi un
    contatto e un file che si aprono, e la cartella del file, dal menu del file tenuto, dove la sua riga si vede nitida
    attraverso la lastra, e nessuna riga del menu le sta sopra; col tasto Vai si apre anche una foto in una cartella con
    `.nomedia`, come quelle mandate in una chat, che per Android è un file e non un'immagine), `search-files-rtl` (myGlass
    in ebraico, che Android dispone da destra, con le parole inglesi: il menu del file tenuto comincia a destra, dove comincia
    la sua riga, ed è tutto nello schermo; messo da destra finirebbe quasi tutto fuori, `search-files-rtl-menu.png`), `search-options` (una
    fonte spenta e riaccesa dalla pagina "Ricerca"; con qualcosa di scritto in fondo al campo c'è solo la X; il web spento
    toglie la sua riga, e resta quella che chiede i risultati del web, che è una fonte a sé),
    `search-taken-back` (Android toglie i due permessi mentre quello che hanno trovato è sullo schermo, e per farlo chiude
    myGlass: è di nuovo lì, trova il resto, e propone ancora quelle due fonti), `search-most` (la ricerca si apre con le
    app più usate, anche se sono solo due, e nient'altro; l'elenco tirato su non le ha). La pagina "Ricerca" è più lunga dello
    schermo: qui e negli altri gruppi un controllo porta in vista quello che ci guarda (`bring`), e se dice che Android non
    permette un posto lo si vede sulla riga di quel posto (`says_no`), non contando quante volte c'è scritto. Chi la apre col
    segno in fondo al campo prima cancella quello che c'è scritto, e chiusa la pagina lo riscrive (`where_to_look`,
    `page_shut`); aperta da una riga dei risultati, sotto le parole ci sono ancora. Quello che trova sta in gruppi da aprire
    (`pagine.md`): chi tocca o legge un interruttore, o quello che sta con lui nel suo gruppo, apre prima il gruppo toccandone il
    titolo, e solo dove è chiuso (`IN_GROUP`, `group_opened`; chiuso è un gruppo che sotto il titolo dice com'è, `group_closed`),
    e `bring`, `tap`, `on`, `read_aloud` e `turned_on` lo fanno da soli sulla pagina (`on_search_page`: «Ricerca» e «Chiudi» in
    cima, o in inglese “Search settings” e “Close”, e non la riga di Aspetto; in inglese `IN_GROUP` ha le righe che la testa della
    voce guarda, “New events” e “Timers and alarms”, in “Calendar and clock”). Quello che sta più su di dove è arrivata la pagina `bring` lo cerca di nuovo dalla cima
    (`to_the_top`). «Cosa trova», «Tieni la ricerca» e «Ultime ricerche» restano punti fermi; Casa è una riga sua, sopra «Cosa
    ricorda», e le note un gruppo col titolo «Scrivi le note in» (`jot_page`). Un gruppo che deve aprirsi da solo non lo apre
    nessuno: la musica dalla proposta (`player-offer`), il web dalla sua riga (`web-engine`), le note da una loro riga
    (`jot-fails`), il calendario senza calendari (`events-none-page`).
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
  - `web-seen` e `web-seen-more`: `web-themes` in italiano e `web-themes-english` in inglese, foto da guardare coi caratteri al
    200%, sotto Chiaro sopra una foto scura (`letters-200`) e sotto Scuro (`dark-200`): il campo e le righe del web, di uno store e
    quella che chiede i risultati del web, per «timer 10 minuti» (`number`; in inglese «timer for 10 minutes») e per «accendi la
    luce della veranda» (`long`; «set me a timer for 10 minutes»), più lunga del campo e dei 24 segni che una riga ripete (foto
    `web-themes-<aspetto>[-english]-<cosa>`). Le due lingue insieme erano 381 s con Android 15, e con la 17 a 570 s mancava ancora
    l'ultima frase: per questo due gruppi (29 dicembre 2026), che con la 17 hanno messo 272 s e 240 s. Le frasi le dà la voce, le orecchie dell'amica (`VOICE_ON`), in
    minuscolo e senza punto come un riconoscimento che non è Whisper: scritte lettera per lettera porterebbero il gruppo oltre. Gli
    emulatori non hanno store: l'amica lo è per un suo alias, `.Store` (`market://search`), spento finché `a_store` non lo accende
    con `pm enable`, e la riga dice «Cerca “…” in Friend». Il controllo vuole le tre righe con le parole come le ripete `quoted`
    (un numero di quattro cifre al più, contate tutte, e che non sia la fine di una parola, tranne una cifra sola dopo un apostrofo,
    «dell'8 marzo», legato alla parola di lettere dopo, mai a un altro numero, e solo a una parola di dieci lettere al più, coi due di
    13 segni al più: legato, «17 aggiornamento”» era 247 dp, e a 360 dp Android lo spezzava dentro la parola; un numero di qualunque
    lunghezza col segno della sua unità dopo, «750 €», «20 %», «180 °C», che staccato al 200% cominciava una riga già a 411 dp, e col
    segno dei soldi prima, «€ 50», che allora non si lega alla parola dopo: legato a lei, «Cerca “cena € / 50 stasera” sul web» finiva
    una riga con «€»; il taglio dove una parola finisce, non dopo una parolina, con solo i «…» del taglio); che il campo sfumi invece
    di tagliare lo dice la foto.
    Dopo, in `web-seen`, `web-lens`: coi caratteri al 200% la voce dice «accendi la luce della veranda», e due tocchi sulla lente
    del campo devono lasciare le parole dov'erano, o spostarle meno di 12 dp (Compose stesso le porta avanti di quanto era nascosto
    della prima lettera, meno di mezza). Dove le parole stanno, fra la lente e la X, `inked` dice quanto ogni colonna non è del fondo
    (in ogni riga il colore di mezzo) e `moved_by` trova lo spostamento, entro 60 dp, dopo il quale le due misure si somigliano di
    più; i primi 24 dp, dove sfumano o arriva il cursore, restano fuori. Con le parole tagliate solo nel disegno saltavano avanti a
    ogni tocco di quanto il dito era lontano dal loro inizio (29 dicembre 2026). Foto `web-lens-before` e `web-lens-after`; se la
    tastiera non arriva, il campo non è stato toccato: non visto.
  - `focus`, la ricerca in focus: `focus-open` (toccando "Cerca", anche due volte in fretta, o appena la Home è di
    nuovo lì dopo un arresto forzato, e tirando giù: campo, tastiera, "Più usate" e nessun'altra app; un'app trovata
    sta sopra tutto il resto; la X cancella e la tastiera torna; una tirata corta lascia la Home com'era, senza
    tastiera), `focus-close` (Indietro, il tasto Home, un tocco fuori e un dito che tira giù, dal velo, dal campo e
    dai risultati: ogni volta la Home con "Cerca" dov'era, e senza tastiera; con qualcosa di scritto prima se ne va
    solo quella; e la Home tornando da un'app trovata, con Indietro premuto solo dopo che Android ha fermato la Home: la
    ricerca si chiude lì, e un emulatore lento ci mette secondi. Il tocco fuori cade 48 dp sotto l'ultima riga trovata, se è più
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
    usate", e con "Dimentica", nella pagina aperta dal segno in fondo al campo, che a chi si fa leggere lo schermo dice
    «Dimentica le più usate», se ne vanno tutte; chiusa la pagina la
    ricerca è ancora lì, con la sua tastiera), `focus-still` (la pagina Misure registra mentre la ricerca è aperta e
    ferma, col cursore che lampeggia: la Home non si ricompone, non nasce nessuno shader, e i vetri disegnati sono
    quelli dell'apertura, al più 6), `focus-scrolls` (lo stesso mentre un dito fa scorrere su e giù quello che si è
    trovato, con lo schermo più grande perché non ci stia tutto: il vetro del riquadro non si ridisegna a ogni passo;
    `focus-scrolls-1.png` e `-2.png` sono due momenti di quello scorrimento, e se nella seconda le righe della prima
    non sono più in su è `not seen`: dove non c'è niente da scorrere il dito ha in mano tutta la ricerca, e i suoi
    vetri si ridisegnano, com'è giusto. Le righe si riconoscono dalla forma e non dalla luce, perché al bordo del riquadro
    sfumano; la ricerca si vuota con la X prima di misurare, se no si riapre con quello che aveva, e i dieci secondi vanno in
    quello). I due tocchi vicini vengono da un comando solo, e quanto è passato lo dice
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
  - `letters`, su un emulatore suo, perché compila myGlass tutta e nessun altro controllo deve trovarla così: `first-letter`
    (la prima lettera nella ricerca appena aperta, in una myGlass appena partita, accanto alla seconda e alla terza, a una
    prima di nuovo dopo la X e alla prima nella ricerca riaperta: per ognuna `dumpsys gfxinfo … framestats` dei 10 secondi
    dopo il tasto, il fotogramma più lungo e il più lungo sul main thread. Prima com'è installata, poi compilata tutta
    (`cmd package compile -m speed -f`), come GrapheneOS ha ogni app. La prima ha le sue righe nel tempo delle altre: è
    `FAIL` se il suo fotogramma più lungo passa di metà e 200 ms il più lungo di quelle, o se Android scrive che myGlass ha
    tenuto un tasto più di 2 secondi (`spent … processing`, solo le righe di myGlass). Il 28 dicembre 2026, su questi
    emulatori, la prima ci metteva da metà a quanto le altre, nella 0.7.0 come adesso: con la 15 attorno a 1 s il fotogramma
    e 350 ms il main thread per ogni lettera, con la 17 da 0,4 a 1 s. Le righe `spent … processing` che ci sono negli altri
    gruppi, con la 15 (76 nella corsa della 0.8.0, 47 nei gruppi della casa; 24 in quella della 0.7.0), vengono dove
    l'emulatore è carico, a ogni lettera di `type_in` e non alla prima: lì è `FAIL` solo una sopra i 4 s, `WAITED` in
    `prove.md`).
  - La ricerca che ricorda (`ricerca.md`), in sei gruppi. `keep`: `keep-ways` (una ricerca sola con «dentista», che trova solo
    il web, chiusa con Indietro torna dal tasto con le parole, la X e la tastiera, `keep-reopened.png`; «qx» ne prende il posto,
    e torna dopo il tasto Home, un tocco fuori, un dito che la tira giù dal campo, lo schermo spento e riacceso; la Home non ha
    mai le parole, e l'elenco tirato su ha il campo vuoto e la lascia com'era), `keep-ends` (la X la finisce; «vibraz» chiusa
    senza aprire niente torna, e aperta da lì «Suoni e vibrazione» la ricerca si riapre vuota con «vibraz» tra le ultime,
    `keep-reached.png`; myGlass fermata con una ricerca tenuta si riapre vuota, e le ultime ci sono ancora), `keep-quiet`
    (niente di quello che si è scritto nel log; «dentista» in nessun file, «vibraz» solo in `no_backup/recent.json`).
    `keep-space` (con lo spazio privato aperto): `keep-locked` («orologio» chiusa con lo spazio aperto, due orologi; bloccato lo
    spazio torna con le parole e un orologio solo, `keep-space-locked.png`), `keep-hidden` («spazio privato», il suo nome intero,
    non torna mai: con lo spazio bloccato, e da Android 16 nascosto, chiusa con Indietro; dopo che la sua riga lo ha aperto, chiusa
    col tasto Home; con lo spazio aperto, dove trova il suo orologio, chiusa con Indietro e lo spazio bloccato: ogni volta il tasto
    apre la ricerca vuota, `keep-hidden-empty.png`), `keep-expires` (cinque minuti e un quarto dopo
    la chiusura il tasto apre la ricerca vuota, `keep-expired.png`). `keep-seen`: `keep-chosen` («Tieni la ricerca» nella
    pagina coi quattro tempi, `keep-page.png`; niente in `search.json` finché nessuno sceglie, `keep: 0` con «No», e allora
    una ricerca chiusa non torna; con «5 minuti» di nuovo sì), `keep-themes` (`keep-seen-<tema>-reopened.png`, la ricerca
    tornata con le parole scelte e la tastiera, e `keep-seen-<tema>-page.png`, i due gruppi della pagina, sotto Chiaro sopra
    la foto scura, Scuro, Carta e coi caratteri al 200%). `recent`: `recent-enters` (prima niente titolo; «orolog» che apre
    Orologio dalla riga delle app non entra, «vib» che apre la pagina nemmeno, se la trova, e «vibraz» sì, sotto le Più usate,
    `recent-one.png`), `recent-shown` (otto scritte per la via corta in `no_backup/recent.json`, la più nuova prima: con la
    tastiera le prime tre e «Mostra altri», che finisce sopra la tastiera dove questa comincia a 571 dp o più giù,
    `recent-three.png`; senza, «Mostra altri» le mostra tutte in ordine, `recent-all.png`), `recent-again` (Vai a campo vuoto
    non apre niente; un tocco su «dentista», la prima, la scrive e la cerca, con la tastiera, e una lettera va in fondo),
    `recent-menu` (tenuta, «Rimuovi» e «Rimuovi tutte», `recent-menu-open.png`: la prima toglie lei anche dal file, la seconda
    tutte, e il titolo se ne va, `recent-none.png`), `recent-cleaned` (nel file una di un minuto fa, una di due giorni e una di
    otto: all'avvio di myGlass, con «1 settimana» e senza aprire la ricerca, quella di otto giorni non c'è più; scelto «1 giorno»,
    con la pagina ancora aperta, nemmeno quella di due, `recent-cleaned-page.png`; poi di nuovo «1 settimana»). `recent-more`: `recent-chosen` («Ultime ricerche» nella pagina con
    «Rimuovi tutte», come nel loro menu, che dice «Rimuovi tutte le ultime ricerche», `recent-page.png`; «No» svuota il file e una pagina aperta non entra; con «1 settimana» di nuovo sì),
    `recent-copy` («Tutto in un file» non ha le ultime ricerche né il loro file; rimessa, quelle del telefono restano),
    `recent-quiet` (niente di loro nel log). `recent-seen`: `recent-themes` (`recent-seen-<tema>-three`, `-all`, `-menu`,
    `-one`, `-none`, negli stessi quattro temi, con quattro app tra le Più usate).
    Tutti i controlli che aprono la ricerca da «Cerca» passano da `search_door()`, che una ricerca tenuta la pulisce con la X:
    senza, la prima dopo una chiusa con qualcosa scritto non trovava il campo vuoto. E `under()`, che conta le Più usate, si
    ferma al titolo delle ultime ricerche.
  - `sources`, quello che la ricerca trova delle altre app, con l'amica: `music-files` (la musica accesa da sola nella
    pagina "Ricerca", che dice del permesso solo finché manca, `music-files-page.png`, passando dalla pagina di Android: una
    canzone scritta dallo script si trova da chi l'ha fatta, con la copertina, sta sopra la riga del web, al più tardi la
    seconda volta che la si cerca, e si apre nel lettore; a una che non sta in nessuna cartella non si dà un
    album, e di una che non dice niente di sé c'è solo il nome; accesi anche i file, una registrazione e un vocale di una
    chat sono lì, e nessuna canzone c'è due volte; il tasto Vai con una canzone in cima abbassa la tastiera, e non apre né
    lei né la riga che ha sotto), `chats` (le conversazioni dell'amica stanno sotto "Conversazioni", ognuna una volta, e non
    in «Azioni delle app»; quella che Android tiene solo per una notifica si apre con un tocco, un'altra col tasto Vai; e la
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
    `messages` non c'è posto). Gli ultimi due sono un gruppo a parte, `messages-seen`, sempre con l'amica e con nella rubrica
    chi ha scritto uno degli SMS (prima ce lo metteva `sources-themes`): con le foto di `sources-themes` passavano i 12 minuti;
    `limited` usa gli SMS che `messages-themes` ha lasciato.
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
    nessuno di quei nomi e di quelle stanze, né quello che è stato scritto, se non tra le ultime ricerche: `kept_nowhere`).
  - `house-trust`, che comincia con la casa già accesa: `house-copy` (una copia dice che Casa era accesa, e nient'altro di
    lei; rimessa, Casa è spenta, la pagina lo dice, e l'amica non riceve chiamate finché una mano non la riaccende),
    `house-fails` (l'amica che non risponde mai, che muore mentre accende, che lancia errori: la riga dice «Friend non
    risponde», e myGlass è lo stesso processo; poi tremila cose, di cui se ne guardano duemila, e la ricerca lo dice, e un
    nome di un milione di lettere), `house-trust-quiet` (come `house-quiet`, dopo un'app che non va e una copia).
  - `house-strangers`, a parte perché insieme a `house-trust` passava i 12 minuti, anche lui con la casa già accesa:
    `house-refuses` (l'amica che conosce un'altra myGlass: la pagina lo dice con
    l'interruttore di Casa acceso, e l'interruttore la spegne; allora non c'è più niente di permesso, e nemmeno una ricerca
    chiede qualcosa all'amica), `house-strangers` (tolta l'amica se ne vanno la scelta e la concessione; l'estranea e
    l'impostora non sono né proposte né chiamate, nemmeno con la concessione scritta a mano, e lo dice il loro log; `adb
    shell content call` alla porta dell'amica è rifiutato), `house-real` (la Plancia pubblicata: finché non ha la porta la
    pagina dice «Casa: aggiorna Plancia»; quando l'avrà, non deve far entrare né la myGlass di un emulatore né `adb`, e la
    pagina lo dice; prima scrive che la scheda «Ho trovato myCar» per Plancia c'è già stata, `asked_anew`, perché una Plancia
    con la porta la porterebbe sulla Home), `house-strangers-quiet` (come `house-quiet`, dopo tutto questo).
  - `family`, la scheda «Ho trovato myCar» (`search/FamilyCard.kt`), con l'amica come myCar (`A_CAR`, `prove.md`). Comincia
    nella vita del processo del benvenuto, e ogni vita nuova comincia con `asked_anew`, che scrive a mano per chi la scheda
    c'è già stata (`no_backup/asked.json`): `family-welcome` (20 s di Home ferma e nessuna scheda, e niente scritto),
    `family-once` (in una vita nuova viene da sola entro 30 s, `family-card`; «Non ora» la manda via, myCar è scritta e non le
    è detto di sì; nella vita dopo non torna in 20 s; in cima alla pagina Ricerca c'è la riga di myCar, `family-page`, che
    la riapre sopra la pagina, e Indietro la manda via), `family-search` (myCar installata con la ricerca aperta: in 20 s
    niente sopra la ricerca; chiusa la ricerca viene, e Indietro la manda via), `family-seen` (la scheda in Chiaro sopra la foto
    scura, il tema di chi la usa, `family-card-light-on-a-dark-photo`, e coi caratteri al 200%, `…-200`: appena viene, senza
    scorrere, il sì e il no ci sono, il sì sopra il no e tutti e due sotto il titolo; «Non ora» la manda via. Con tre app al 200%
    solo nel debug, dove `found` le inventa: `family-three-200`, e in `family.txt` se il sì e il no si vedono), `family-yes` (il sì: myCar tiene `ready`
    nelle sue preferenze, che si leggono da root, la scheda se ne va, `family-yes-gone`; nella vita dopo né la scheda né la
    riga della pagina).
  - `car-songs`, i servizi di myCar nella ricerca (`search/CarSongs.kt`), con l'amica come myCar e come app di musica spenta, che
    è l'app del suo Spotify (`A_CAR`, `A_PLAYER`), e il sì detto sulla scheda (`CAR_YES`). La porta dell'amica ha quattro servizi
    (Spotify, SoundCloud e RaiPlay che rispondono, Deezer che dà solo la pagina) e risponde secondo le parole (`WAYS` in
    `Door.kt`); nel log scrive lo SHA-256 delle parole, e l'amica quello di ogni indirizzo che apre (`Opened.kt`, «by name» o «as
    a browser»), letti da `door_heard`. `car-rows` (una riga per servizio: Spotify è quella di Friend, senza tasto tondo;
    SoundCloud col suo nome, RaiPlay sotto «Da guardare», Deezer «Si apre sui risultati», e la sua icona, che la porta non ha
    ancora, chiesta di nuovo finché la riga c'è, che resta fino al terzo tentativo, a 13 s: da lì riposa, e la seconda ricerca,
    passati 36 s, non la richiede; niente chiesto né all'apertura, né
    per una lettera, né con Vai; foto `car-rows-listen`, `car-rows-videos`), `car-hello` (in una vita nuova del processo un
    `hello` alla prima lettera, nessuno all'apertura né alla ricerca dopo), `car-songs` (un tocco su SoundCloud, una domanda:
    tre canzoni con le copertine della porta e «Mostra altri», niente si sposta, «Tutti i risultati» per ultimo; foto
    `car-songs-found`, `car-songs-all`), `car-open` (una canzone di Spotify si apre nell'amica per nome, una di SoundCloud,
    «Tutti i risultati» e Deezer come il browser; le parole tra le ultime ricerche), `car-back` (la ricerca tenuta torna con
    le canzoni, senza chiedere), `car-page` (l'interruttore di myCar sopra Friend, che suona subito ed è spenta per la ricerca: «Risponde con myCar; accesa, ascolti anche subito»; spento non ci sono
    righe, e sotto «Brani e film dai tuoi servizi», dove comincia, c'è la frase della scheda, `CAR_RULES`, che chi si fa leggere lo
    schermo sente con quello che myCar riceve; riacceso le righe tornano e la frase no; foto `car-page-switch`, `car-page-off`),
    `car-page-seen` (foto `car-page-<look>-on` e `-off` sotto Chiaro sopra la foto scura e coi caratteri al 200%), `car-quiet`
    (`nothing_told` e `kept_nowhere`; di myCar solo i servizi in `no_backup/car.json`).
  - `car-songs-bad`: `car-fails` (accesso, senza rete, nessuna risposta, in auto: ognuno la sua frase sopra «Tutti i
    risultati», e per `no_answer` «myCar non ha trovato risposta in SoundCloud»; foto `car-fails-*`), `car-stop` (una lettera in più e la ricerca chiusa fermano la domanda, che Friend tiene 13 s
    e poi risponde da sé: se risponde prima della lettera è `not seen`; senza risposta in 15 s «myCar non ha risposto in tempo»,
    non «SoundCloud…», foto `car-stop-late`, e `stop`; myCar che muore, la stessa frase, e myGlass resta), `car-odd` (canzone e pagina di un altro host come niente, titoli di 200 lettere
    tagliati, dieci canzoni, nessuna), `car-off` (`off` e `unknown` rifanno `hello`; senza il suo Spotify Friend non ha più la
    riga), `car-bad-quiet`, `car-away` (senza myCar niente righe e niente tenuto).
  - `car-songs-seen`: `car-seen` (foto `car-seen-<look>-rows` e `-found` sotto Chiaro sopra la foto scura, Scuro, Carta e coi
    caratteri al 200%; sopra la foto anche `-error` e `-page`, e `-error` anche al 200%, dove la frase dell'accesso vuole tre righe),
    `car-page-english` (in inglese, nel gruppo della musica aperto, sotto Friend «Answers through myCar; on, you can also play at
    once»; foto `car-page-english-row`). Sta qui perché in `car-songs` il gruppo passava i 12 minuti (757 s con Android 17, il 29
    dicembre 2026).
  - `car-songs-wait`: `car-wait` (la riga di Friend, l'app dello Spotify di myCar, che ha una ricerca sua: dal tocco «Chiedo a
    Friend con myCar…» e subito sotto «Tutti i risultati in Friend», che prima non c'era; con «garbino» toccato un secondo dopo
    apre la ricerca dell'amica con le parole («Searched: garbino», l'amica davanti) e la domanda ha il suo `stop` quando la ricerca
    se ne va, e se l'amica ha già rinunciato è `not seen`; con «tramontana» SoundCloud, la riga sotto, toccato mentre si aspetta
    Friend non si muove, e Friend torna a «Le canzoni arrivano qui, con myCar» sopra «Tutti i risultati», che resta, foto
    `car-wait-other`; Friend toccata di nuovo richiede, e SoundCloud torna com'era, dov'era; poi due tocchi a un secondo l'uno
    dall'altro non chiedono di nuovo e non fermano: tre domande in tutto (Spotify, SoundCloud, Spotify), nessuno `stop`, e se
    l'amica ha già risposto è `not seen`; le canzoni arrivano sopra «Tutti i risultati», foto `car-wait-songs`, la riga allora è
    disattivata per chi si fa leggere lo schermo (`enabled="false"`), e due tocchi non chiedono niente e restano; con «nessuna»
    «myCar non ha trovato risposta in Friend» sopra «Tutti i risultati», e un tocco chiede di nuovo, una volta), `car-wait-seen` (foto
    `car-wait-<look>-asking` e `-no-answer`, e le stesse con `-english`, sotto Chiaro sopra la foto scura, Scuro e sopra la foto
    coi caratteri al 200%: per «garbino» l'amica aspetta 12 s e poi dice `no_answer`, come la porta di myCar 0.8.5 dopo 2,4 s; se
    risponde prima della foto dell'attesa è `not seen`), `car-wait-quiet`.
  - `house-seen`: `house-themes` (foto: le luci appena scritte, con la tastiera su e il tasto già in vista, poi le altre cose e
    «Conferma», con «Tocca ancora» sotto il nome, la plancia della cucina e la riga di Ginevra, sotto Chiaro, Scuro e Carta). E in
    `house-seen-more`, perché
    tutto in un gruppo passava i 12 minuti (771 s con Android 15, il 27 dicembre 2026), `house-themes-photo`: lo stesso sotto
    Chiaro sopra una foto scura, lì anche coi caratteri al 200% (`HOUSE_OVER`). Le foto si chiamano come prima.
  - `house-board`, con la casa già accesa: `house-rooms` (la cucina scritta per nome è la sua plancia: la riga che dice le
    luci accese, la temperatura e la musica, le due barre, il tasto di ogni tessera, e nessuna riga delle sue cose; una cassa
    cercata per nome è una riga, che dice cosa suona; chi vive in casa è tra i contatti, con dov'è e da quando, e la parola
    «persona» non trova nessuno. Era in `house`, che con lei passava i 12 minuti), `house-board` (foto: la plancia della cucina; una tessera accende il pensile, il
    disco delle luci le spegne tutte con un comando solo e il titolo lo dice; un dito che sale dalla barra fa scorrere e non
    comanda niente, uno che la percorre di lato cambia la luminosità con un comando solo; uno che Android si riprende a metà
    (`CANCEL`) non comanda niente e la barra torna com'era; la musica va in pausa, il disco dice Riproduci e la barra resta a
    quella cassa mentre l'altra della cucina suona, con la sua tessera; la lampada
    dell'isola tenuta premuta ha la sua barra; la memoria con la plancia e con quella barra aperta; un dito di lato tra il campo
    e il riquadro, dove la barra è uscita dal vetro e non si vede, non comanda niente),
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
  - `jot`, le note della ricerca, con l'amica come casa che scrive note (`house-notes`: tre elenchi, Note e due Spesa, di righe
    di 30 lettere al più; è anche un'app di note, con `CREATE_NOTE`; nel log dice cosa le si chiede e com'è finita, e di una nota
    che riceve la lunghezza e lo SHA-256, mai il testo) e la casa già accesa, ma dove vanno le note non l'ha scelto nessuno
    (`A_JOT_HOUSE`): `jot-first` (la pagina come la si trova la prima volta, con l'amica che non permette gli elenchi,
    `house-notes-off`, ed è anche un'app di note: «Nessun posto» acceso, «Un elenco di casa», che apre l'amica, «Friend», e
    una frase sola, quella di dove permetterli; nessun elenco, niente scelto e nessuna riga chiesta; foto `jot-first-page`; poi
    l'amica torna `house-notes` e myGlass riparte da capo, con `restart()`: dopo il `kill -9` di `allow_house` Android ridarebbe
    la pagina giù alle note), `jot-none` (l'amica permette gli elenchi e non ne ha, `house-notes-none`: «Nessun posto» acceso,
    «Friend», nessun elenco e una frase sola, «Home Assistant non ha ancora un elenco: fanne uno lì.»; niente scelto e nessuna
    riga chiesta; foto `jot-none-page`; poi l'amica torna `house-notes` e myGlass riparte), `jot-choose` (nella pagina "Ricerca" «Scrivi le note in» ha «Nessun posto», scelto, «Note»,
    «Spesa», «Spesa (2)» e «Friend»; l'amica riceve un `lists` in più e nessuna riga; scelto «Note» col dito, `granted.json` ha
    l'elenco col suo nome e le sue 30 lettere, `search.json` solo `"notes": "house"`; foto `jot-choose-first` e
    `jot-choose-list`), `jot-write` (Vai sulla tastiera non scrive niente; un tocco sulla riga ne scrive una, e la riga dice
    «Scritta in Note» con le parole e Annulla, che la toglie; due tocchi svelti una sola; con l'amica lenta, `house-notes-slow`
    (14 s, e myGlass ne aspetta 12), «Forse scritta in Note», anche dopo la risposta tarda, e un tocco lì non fa niente; le
    parole restano nel campo; foto `jot-written` e `jot-maybe`), `jot-scrolled` («giochi da tavolo», che trova venti app da
    scaricare e nessuna del telefono: scritta la riga, il «Mostra altri» delle app da scaricare (più giù c'è quello del web) la
    spinge lontano dallo schermo, e riportata giù col dito dice ancora «Scritta in Note» con Annulla, senza scrivere di nuovo;
    foto `jot-scrolled-back`; dove l'emulatore disegna un fotogramma al secondo il dito che si muove vale per tenuto giù, e apre
    il menu dell'app che ha sotto: Indietro lo manda via), `jot-quiet` (niente di quello che si è scritto nel log di myGlass né
    nei suoi file).
  - `jot-more`, con l'elenco Note già scelto (`A_JOT`): `jot-app` (scelta «Friend» come app di note, la riga dice «Si apre
    Friend col testo» e due tocchi svelti la aprono una volta, con le parole, che il suo log conferma con lo SHA-256: da un
    segno scritto nel log prima dei tocchi, Android dice una sola richiesta `START … CREATE_NOTE` per l'amica e l'amica una
    nota sola; alla casa niente, e la ricerca si chiude; con «Nessun posto» né riga né proposta), `jot-copy` (una copia ha
    `"notes": "house"` e niente dell'elenco né del suo nome; rimessa dove non c'è niente di permesso, la pagina dice «Nella
    copia le note andavano in un elenco di casa: ripeti la scelta qui.» e la riga non c'è finché un dito non lo sceglie),
    `jot-more-quiet` (come `jot-quiet`).
  - `jot-fails`, anche lui con l'elenco già scelto: `jot-fails` (l'amica occupata, `house-notes-busy`: «Riprova tra poco»;
    senza la sua casa, `house-notes-away`: «L’elenco non risponde»; senza l'elenco, `house-notes-gone`: «L’elenco non c’è più»,
    e un tocco apre la pagina, dove l'elenco non è più scelto; che non permette più le note, `house-notes-off`: lo dice la riga
    prima del tocco, che apre l'amica e non scrive, e la pagina tiene «Note» acceso e dice in una frase sola «In Friend accendi
    “myGlass può scrivere nei tuoi elenchi” per scrivere in Note.», senza «Un elenco di casa» né altri elenchi; troppo lungo,
    detto prima, e non parte; `house-notes-late`: «Troppo tardi: toglila in Home Assistant»; la Plancia di prima delle note, `house-open`:
    nessuna riga, e la pagina tiene «Note» acceso, dice «Aggiorna Friend per scrivere in Note.» e non chiede elenchi; una foto
    di ognuno, `jot-fails-*`), `jot-fails-quiet` (come `jot-quiet`).
  - `jot-seen`: `jot-themes` (foto: la riga prima del tocco, scritta con Annulla, forse scritta, e la pagina, sotto Chiaro,
    Scuro e coi caratteri al 200%; coi caratteri al 200% anche quello che sotto il titolo prende più righe: un Annulla che non
    ha tolto niente, perché l'amica fermata con `am force-stop` ha dimenticato la riga, «Cambiata nell’elenco: non tolta»
    (`-changed`), una casa che non permette le note (`-off`) e un Annulla troppo tardi (`-too-late`), per ultimo, che riporta
    myGlass a una casa che le permette; coi caratteri al 130%, dove sotto una nota corta resta una riga, solo la riga forse scritta di
    «pane e latte», `jot-themes-letters-130-maybe`, con le parole corte, «Controlla l’elenco»). E in `jot-seen-more`, per stare nei 12 minuti, `jot-themes-photo`: tutto quello che la
    riga può dire, la proposta «Fanne una nota» e la riga verso un'app di note, sotto Chiaro sopra la foto scura.
  - `players`, con l'amica app di musica e spenta (`player_is`): `player-offer` (con tutti gli altri posti tra quelli da non
    proporre, per ultima nei risultati c'è «Cerca anche nelle app di musica», foto `player-offer-found`; un tocco apre la pagina
    "Ricerca" con «Dentro le app di musica e video» e l'amica in vista senza che un dito la scorra, foto `player-offer-page`, e
    l'amica resta spenta, senza domande né collegamenti; la X la toglie, con `Players` tra i posti da non proporre; poi
    `search.json` torna com'era), `player-off` (la pagina "Ricerca" ha «Dentro le app di musica e video», con l'amica spenta e
    «Risponde qui» sotto il suo nome; cosa riceverebbe un'app è scritto una volta, sotto il titolo, e il suo interruttore lo dice
    col suo nome a chi si fa leggere lo schermo (`PLAYER_HEARD`); il Bluetooth, che non si apre, non c'è; nei risultati niente
    di lei, e lei non riceve nemmeno un collegamento),
    `player-ask` (accesa con un dito dalla pagina: scrivendo c'è «Da ascoltare» con la sua riga «Cerca “…” in Friend», che dice
    «Le canzoni arrivano qui», e il suo log dice zero collegamenti e zero domande; un tocco, e sono uno e una, coi `rootHints`
    che non le prestano niente: le sue canzoni sotto la sua riga, in ordine (`under_row`), senza l'album che non si suona, la
    prima con la copertina del suo provider, l'unica letta; la riga e quello che le sta sopra non si spostano; un secondo tocco
    la richiede, con la riga allo stesso posto; una lettera in più porta via le canzoni, senza domande, e la riga resta),
    `player-play` (un tocco su una canzone e l'amica la suona: è la prova di R8 sull'APK della release, con `player-ask`;
    myGlass resta davanti; una che non suona in 8 secondi, con la riga in vista, apre l'amica; con la ricerca chiusa subito
    dopo il tocco l'amica sente lo stesso, e non si apre niente), `player-now` (l'amica ha `MEDIA_PLAY_FROM_SEARCH` sulla sua
    ricerca: in fondo alla sua riga c'è il tasto tondo «Ascolta subito in Friend», con lo spazio di un dito (`finger_room`);
    un tocco apre l'amica con «Plays at once: maestrale, vnd.android.cursor.item/*», e il suo servizio non riceve domande; foto
    `player-now-row` e `player-now-opened`), `player-go` (con l'amica accesa e parole che il telefono non trova la sua riga è in
    cima, sopra il web, e Vai la salta: apre la riga del web nel browser, su un motore scritto per la via corta e poi tolto, e
    l'amica non riceve niente, né un collegamento né una domanda; foto `player-go-found` e `player-go-open`), `player-copy` (una copia dice quali app di musica erano accese, e niente della
    concessione né delle canzoni; rimessa, l'amica è spenta, la pagina dice che era accesa, e lei non riceve niente finché un
    dito non la riaccende), `players-quiet` (nel log di myGlass e nei suoi file niente di quello che è stato scritto, né delle
    canzoni, se non le parole tra le ultime ricerche: `kept_nowhere`).
  - `players-bad`, con l'amica già accesa: `player-bad` (una canzone di una classe che myGlass non ha, o nessuno dentro:
    la riga dice «Si apre sui risultati» e la apre sulla sua ricerca con le parole, e la pagina «Si apre sui suoi risultati»;
    spenta e riaccesa, «Risponde qui» e la si chiede di nuovo; nessuna risposta non è un no: «Chiedo a Friend…», anche mentre
    myGlass la richiede da sé, circa 35 secondi in tutto, e poi «Friend non ha risposto in tempo» nella riga, «Risponde qui» nella pagina, e un secondo tocco la richiede, con la riga allo stesso
    posto (`player_late`, foto `player-bad-player-silent-asking`); l'amica che muore mentre si legge la copertina, o con
    copertine di 12.000 punti: le canzoni ci sono, senza; myGlass è sempre lo stesso processo), `player-stays` (l'amica che
    non fa entrare nessuno, con la sua ricerca spenta da `pm disable`, e quindi senza il tasto tondo: dice di no, e la sua
    riga resta dov'era, più chiara, con «Non si lascia cercare»; un tocco lì non le chiede niente; con una lettera in più non
    ha una riga; foto `player-stays-row`), `players-bad-quiet` (come `players-quiet`, dopo tutto questo).
  - `players-seen`, con l'amica già accesa: `players-themes` (foto: le parole scritte, con la tastiera, la riga «Cerca … in
    Friend» col tasto tondo, le canzoni che l'amica ha trovato sotto la riga, con la sua copertina, e la sua scheda nella pagina
    "Ricerca", sotto Chiaro sopra la foto scura, Scuro e Carta, e sopra la foto coi caratteri al 200%; sopra la foto anche
    `players_said`: la riga mentre l'amica è chiesta e quando non risponde in tempo (`player-silent`), quando non trova niente
    (`player-none`, «Niente con queste parole»), con cinque canzoni (`player-many`): tre e «Mostra altri», e dopo il tocco
    tutte, sotto la riga; e mentre cerca anche negli altri servizi (`player-parts`, «Cerco anche negli altri servizi…» con tre
    canzoni), poi col resto sotto, ognuna una volta).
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
    degli SMS dell'emulatore non ne mette), `messages-quiet` (niente di quei testi, di chi li ha scritti e di quello che è
    stato cercato è nel log o nei file di myGlass: decidono i byte di una copia dei file letta qui, in UTF-8 e UTF-16;
    `messages-quiet.txt` dice ogni file, cosa c'è attorno a una parola trovata e cosa ha detto `grep`, solo testimone, con
    una copia accanto dei file dove c'è). Le parole cercate hanno almeno quattro lettere: tre si trovano per caso nei byte di
    `base.art`, che scrive ART. Il 29 dicembre 2026, con Android 15, «ugo» era lì in mezzo a due suoi numeri (`22 75 67 6f
    90`, corsa 52435748136); chi scrive il messaggio che nessun altro legge, nell'amica, da allora è Ugolino Prova.
  - `messages-more`, il resto di `messages`, che tutto insieme passava i 12 minuti (905 s con Android 15, il 27 dicembre
    2026). Comincia dove `sms` e `notes` lasciano la ricerca, per la via corta (`messages_on`: gli SMS arrivati, l'amica che
    scrive, il permesso degli SMS e l'accesso alle notifiche dati dalla shell, la ricerca che guarda nei due e non tra le
    persone e i file). `notes-off` (spenta "Tra le notifiche" dalla pagina, con l'accesso ancora dato,
    Android non le porta più a myGlass, `dumpsys notification`, e non si trovano; riaccesa sì, senza domande),
    `messages-gone` (un minuto dopo che la ricerca è stata lasciata per un'altra app in quello che myGlass ha in memoria,
    `am dumpheap`, non c'è più nessuno dei testi trovati, né di quelli solo guardati, che prima c'erano tutti),
    `messages-taken-back` (Android toglie le notifiche coi risultati sullo schermo: le loro righe se ne vanno da sole e gli
    SMS restano; le ridà, e si trovano di nuovo senza che nessuno tocchi niente; toglie tutti e due, e chiude myGlass: è di
    nuovo lì, propone tutti e due, la pagina dice che Android non li permette, e di quello che era scritto non c'è niente),
    `notes-spoiled` (con una notifica i cui messaggi nessuno può leggere myGlass è lo stesso processo, scrive nel log che
    una cosa non si legge e trova le altre, anche quando parte con quella già lì. La tendina di Android, 15 o 17, ci
    cadrebbe a ogni riavvio, e coprirebbe tutto: per questo la notifica sta in fondo a un gruppo di tredici, di cui Android
    prepara solo le prime nove, e il controllo viene dopo quelli che guardano lo schermo), `messages-more-quiet` (come
    `messages-quiet`, dopo tutto questo: `messages-more-quiet.txt`).
  - `playing`, il widget «In riproduzione». Suona l'amica (`tools/friend/…/Player.kt`, `friend_plays`), con una `MediaSession` di
    Android come le app di musica; nel log scrive cosa le si chiede. `playing-asked` (dalla pagina Widget va sulla Home e
    chiede subito; con "Non ora" resta e dice cosa manca, e un tocco lo chiede di nuovo; "Continua" apre la pagina di Android,
    e a chi torna senza averlo permesso la domanda dice cosa può mancare), `playing-allowed` (permesso lì, la domanda se
    ne va da sola e ci sono titolo, artista e copertina; per questo Android non porta a myGlass nessuna notifica,
    `dumpsys notification`), `playing-keys` (Pausa, Avanti, Suona e Indietro arrivano all'amica una volta sola e nell'ordine, e il
    widget cambia quando cambia lei, anche la copertina; un tasto che una radio non dà non fa niente, e nemmeno apre; un tocco sulla
    copertina apre l'app, che non è contata), `playing-alone` (tolto l'accesso, il widget dice che manca e non
    che niente suona, subito e dopo un riavvio; in `search.json` "Tra le notifiche" è ancora accesa: permesso di nuovo dal widget,
    la scelta è spenta anche lì e Android non porta niente), `playing-last` (chiusa l'app, il widget dice che niente suona e quale
    app era; da solo non le chiede niente, e un dito sul suo tasto la fa ripartire col tasto 126 delle cuffie), `playing-spoiled` (senza
    titolo, con diecimila lettere, con una copertina di dodici milioni di punti, con un indirizzo al posto di una, che non si
    può leggere, senza niente: myGlass resta in piedi e mostra il resto), `playing-still` (una canzone che dice quattro volte al
    secondo dov'è non fa ridisegnare niente in dodici secondi, `gfxinfo`; con un'altra app davanti myGlass non segue nessuna
    sessione, `dumpsys media_session`, e di nuovo sulla Home sì: `playing-sessions.txt`), `playing-measures` (mentre
    suona scorre l'elenco delle app: la Home non si ricompone, nessuno shader), `playing-keeps` (delle copertine viste se ne tiene
    una, di 1 MB al più), `playing-quiet` (titoli, artista e disco non sono nel log né nei file di myGlass, letti qui come in
    `messages-quiet`; il nome dell'app nemmeno, tranne nelle righe che Android scrive da sé dentro il processo di myGlass).
  - `dots`, i pallini delle notifiche, con l'amica che scrive quello che contano (`tools/friend`, `Writer`: `dots`, `many`,
    `undots`, `none`). `dots-choice` (sotto «Nomi delle app» tre scelte, nessuna di partenza, e senza accesso la riga `dots_allow`;
    «Numero» senza accesso apre la pagina di Android per myGlass, e tornati senza darlo c'è la riga `playing_refused` e sotto
    `search_stuck`, `dots-refused.png`; un tocco su quella riga riapre la pagina; dato con `cmd notification`, non lo dice
    più e Android le porta; con `notification_badging` a 0 la riga dice che Android ha spento i pallini e «Apri» apre la sua
    pagina: la riga del controllo dice se si legge e quale pagina si apre, la «Verifica per prima cosa» del compito),
    `dots-counted` (l'amica scritta a mano sulla prima pagina, nel dock, in una cartella nel dock e in una sulla pagina, ultima
    in una cartella grande dove sta con altre nell'ultimo posto, e la sua conversazione con Olmo: quello che TalkBack legge di
    ognuno dice quante notifiche, la conversazione solo quella di Olmo; una che dice di essere cinque conta cinque, una senza
    parole, una in corso e una di un canale senza pallino niente, 120 in più si leggono tutte; vanno via con le notifiche; coi
    soli pallini accesi niente di quello che c'è scritto è in memoria, `am dumpheap`, tranne il nome di Olmo, che è sulla Home),
    `dots-listed` (nell'elenco, tra le raccolte e dalla A alla Z), `dots-drawn` (notifiche che vanno e vengono mentre la pagina
    Misure registra la Home: la Home e i suoi riquadri non si rifanno), `dots-spoiled` (la notifica avvelenata non butta giù
    niente: sta in fondo alla folla del suo gruppo, come in `notes-spoiled`, che conta 11 in più), `dots-taken-back` (tolto
    l'accesso, `cmd notification disallow_listener`, i pallini vanno via e la scelta dice `playing_refused`, senza
    `search_stuck`, perché nessuno ha detto no: `dots-taken-back-choice.png`; ridato, tornano da soli), `dots-off` (spenti,
    nessun pallino e Android non le porta più; riaccesi come solo pallino, TalkBack dice ancora
    quante).
  - `dots-seen`: `dots-themes` (foto: la stessa Home sotto Chiaro, Scuro, Carta e Monokai, di vetro, col solo pallino, in ogni
    forma, e con più di 99; Chiaro sopra una foto scura, dove il pallino ha il colore della Home girata, Scuro sopra una
    chiara, e coi caratteri al 200%; sotto Chiaro anche l'amica tenuta, sopra il suo menu, e la Home in modifica, che li tiene tutti),
    `dots-window` (foto: la finestra della scheda Icone di Aspetto, con la seconda e la quarta icona che hanno «3» e «12» col
    numero, sotto Chiaro e Scuro, col solo pallino, e di vetro con l'esagono scelto, che di vetro è rotondo; e senza pallini
    quando non sono scelti).
  - `dots-space`: `dots-space` (l'amica messa anche nello spazio privato, `pm install-existing`, e scritta lì, `am broadcast --user`:
    nel vetro dello spazio dice quante ne ha, e nient'altro ne dice; bloccato, niente dice una notifica, né in fondo all'elenco né
    sulla Home; riaperto, di quello che Android ha tolto non è rimasto niente. Se Android le tiene, la riga lo dice),
    `space-collections-large` (foto: l'elenco in raccolte con le icone al 130%, dove le raccolte hanno le loro più piccole di
    quelle dell'elenco, e le app dello spazio sotto di loro grandi come quelle, ognuna nel suo posto,
    `space-collections-large-end.png`; l'orologio dello spazio tenuto, con la copia sollevata dal suo posto e grande così,
    `space-collections-large-held.png`. Con l'icona dell'elenco sarebbe più larga del suo posto, e stretta a lui).
  - `events`, gli impegni del calendario (`impegni.md`), con l'amica come mappa del telefono. Gli impegni li scrive la shell
    in un calendario solo del telefono (`some_events`): un caffè in corso, che finisce entro mezzanotte anche se è fatto la
    sera tardi, un dentista e una cena domani, un dentista di 40 giorni fa, il tennis ogni settimana, tre giorni di ferie.
    `events-unasked` (su un telefono nuovo, spenti: non si trova niente, Android non ha chiesto niente, e nel log non c'è
    nessuna lettura del calendario, nemmeno dall'avvio; per le parole di un giorno la proposta degli impegni viene prima di
    quella dei contatti), `events-asked` (accesi dalla pagina
    "Ricerca" Android chiede; dopo un no la pagina lo dice, sono salvati accesi e il calendario non si legge, né Android
    richiede da sé mentre si scrive; la proposta in fondo ai risultati richiede, e dopo un sì «domani» li dà sotto «Domani ·
    …», con le sole ore, e sopra la riga del web), `events-card` (il primo trovato è una scheda, letta in una frase: titolo, «Domani, dalle 12:30 alle
    13:00», luogo; quello passato è una riga sotto «Mostra gli impegni passati, 1», che la apre e allora dice «Impegni passati, 1», con la sua data; le altezze in dp vanno
    accanto all'esito), `events-map` (la freccia apre l'amica su `geo:0,0?q=` col solo luogo), `events-open` (il calendario
    dell'emulatore cade su quello che Android scrive per aprire un impegno, `events/<id>` coi due momenti, perché prende l'id
    per un numero: lì è spento, e il calendario è l'amica, che dice cosa le arriva. Un tocco le dà il tennis dalle 18 della
    prossima volta, quella della scheda, e non della prima; il tasto Vai il dentista di domani), `events-change` (il titolo
    cambiato dalla shell cambia sullo schermo senza scrivere niente),
    `events-off` (spenti dalla pagina col permesso ancora dato: niente si trova, e dal riavvio nessuna lettura, nemmeno
    quando il calendario cambia), `events-quiet` (nessuna parola degli impegni o di quello che è stato cercato nel log o nei
    file di myGlass, se non quello che è stato scritto, tra le ultime ricerche: `kept_nowhere`).
  - `events-more`, cogli impegni già accesi e permessi (`an_agenda`, che poi aspetta la Home: un decimo di secondo dopo il
    riavvio `pidof` non trovava myGlass, e `health` lo prendeva per un processo finito): `events-many` (20 impegni settimanali, più di 2.000 volte in due
    anni: si trovano, e accanto all'esito ci sono quante volte e in quanti ms le ha lette, come lo dice il log; le app si
    trovano per le loro lettere), `events-long` (un titolo di 10.000 lettere e un luogo di 2.000: la scheda ne dice le prime,
    alta come una scheda, e myGlass resta lo stesso processo; uno senza titolo dice «Senza titolo»), `events-taken-back`
    (Android toglie il permesso coi risultati sullo schermo e chiude myGlass: torna, non trova impegni, li propone, la pagina
    dice che Android non li permette; ridato, si trovano), `events-more-quiet` (come `events-quiet`).
  - `events-seen`: `events-themes` (foto: la scheda con la tastiera, segnata per Vai, e senza; «domani», una scheda e una
    riga; il tennis, le ferie e «oggi» in alcuni; sotto Chiaro, Scuro, Carta, Monokai, Chiaro sopra una foto scura,
    `EVENTS_ON`). `events-seen-more`: `events-themes-more`, le stesse foto sopra quella foto da destra a sinistra e coi
    caratteri al 200% (`EVENTS_ON_MORE`): con le altre il gruppo con Android 17 arrivava a 762 s, e le ultime foto non
    venivano. Da destra a sinistra (`events-themes-right-to-left-*`, `events_from_the_right`)
    myGlass è in ebraico, come in `folder-mirrored`: non ne ha le parole, e sono le inglesi, coi giorni. «Forza layout da destra a
    sinistra» (`debug.force_rtl`) le avrebbe lasciate italiane, ma con le lingue dell'app cambiate l'emulatore non ha girato
    myGlass (27 dicembre 2026). La pillola della ricerca si tocca dov'è in italiano, dall'altra parte: «Search» è anche il nome
    dell'app di ricerca di Android, sulla Home, e un tocco sul primo «Search» apriva quella. Lì la linea del calendario deve
    stare a destra del testo, dentro la riga, e la freccia della scheda a sinistra: se è a destra il controllo è `FAIL`; se
    Android non dà la lingua, `not seen`. Le foto coi caratteri al 200% si fanno lo stesso.
  - `events-past`, quello che è finito tra gli impegni trovati (`impegni.md`), cogli impegni accesi e permessi (`past_ready`):
    oltre a quelli di `some_events`, tre dentisti passati (200, 400 e 800 giorni fa), un oculista di 10, 45, 400 e 2.300
    giorni fa e niente da venire, un commercialista di 500, 900 e 1.300 giorni fa, tre acquagym da venire e una di 20 giorni
    fa, un trasloco tutto ieri (`past_events`, `PAST_DAYS`). Quelli di più di un anno fa li dà la lettura più indietro, dalla
    tabella degli impegni. Le schede e le righe si leggono come TalkBack le dice (`titled`), il giorno come lo scrive myGlass
    (`day_said`). `events-past-one` (il dentista di domani, e sotto «Mostra gli impegni passati, 4»; aperta, i quattro passati sotto,
    dall'ultimo, con l'anno quando sono più di sei mesi fa; la riga dice «Impegni passati, 4» nello stesso posto e alta uguale
    (`opened_in_order`, per tutte), la scheda resta dov'era e la riga del web scende;
    toccata di nuovo si chiude, e una lettera tolta dal campo, altre parole, la chiude), `events-past-three` (tre acquagym da
    venire, scheda e due righe, senza "Mostra altri", e sotto «Mostra gli impegni passati, 1»; con cinque, "Mostra altri" tra le prime tre
    e la riga dei passati, e mostra le cinque e nessuna passata), `events-past-none` (niente da venire: la scheda è l'oculista
    di 10 giorni fa, letta «Passato, una settimana fa. Oculista. …», e sotto «Mostra gli altri impegni passati, 2»; aperta, quello di 45
    giorni e quello di 400, non quello di sei anni fa), `events-past-years` (il commercialista: «Passato, un anno fa.» col suo
    anno, e sotto gli altri due, con i loro), `events-past-series` (il tennis: la scheda è la prossima volta, e sotto la riga
    dei passati solo l'ultima, di 5 giorni fa, col nome del giorno), `events-past-yesterday` (il trasloco di ieri: «Passato.
    Trasloco. Ieri, tutto il giorno», da solo), `events-past-quiet` (come `events-quiet`, con le parole di questi). È durato da 260
    a 374 s con Android 15, da 296 a 323 s con la 17 (28 dicembre 2026).
  - `events-past-more`, con l'amica installata (il suo `Reader.kt`) e gli stessi impegni: `events-past-talkback` (l'amica, come
    TalkBack, sente «Mostra gli impegni passati, 4» come un bottone che apre: `android.widget.Button` tra i generi del nodo che si
    preme e dei suoi figli, perché Compose mette il ruolo e il nome su due nodi che inventa dentro di lui, e `click,expand`; premuta
    senza dito si apre, dice «Impegni passati, 4» e chiude, `click,collapse`; la scheda dell'oculista comincia con «Passato, una
    settimana fa.» e «Mostra gli altri impegni passati, 2» è un bottone che apre: `read_and_told`. Il 28 dicembre, prima che
    l'amica salisse al genitore, diceva `android.view.View -`: il nodo inventato col nome), `events-past-far` (6.400 impegni scritti con `sqlite3` nel database del
    calendario, uno ogni 12 ore da otto anni fa a un anno avanti, e tolte le volte che Android aveva calcolato, che rifà alla
    prima ricerca, che non si conta, poi `settle`: tre ricerche di «zibaldone», ognuna con myGlass appena ripartito; la riga dei
    passati dice quanti ne sono finiti negli ultimi cinque anni, uno più o uno meno, anche dove più indietro arriva dopo l'anno
    e la prima risposta è andata con l'anno solo; aperta, myGlass è lo stesso processo. Accanto all'esito quante volte più
    indietro è arrivato dopo l'anno e, di ogni ricerca, quante volte in quanti ms e quanti impegni in quanti ms;
    `events-past-far.txt` è quello che ha detto `sqlite3`. Non vuole che più indietro duri meno dell'anno: con Android 15, che
    serve una lettura alla volta, non succede mai; che la prima risposta non lo aspetti lo prova `EventsBeforeTest`, `impegni.md`),
    `events-beyond` (con quegli stessi impegni, «zibaldone»: sotto «Impegni» «Mostra altri», che dice quanti ne aggiunge fino ai 60
    col «+» perché il calendario ne ha di più («Mostra altri, 57+», quello degli impegni e non quello del web sopra di loro, «Mostra
    altri, 1»), e nessun «Altri N nel calendario» prima del tocco; toccato, in fondo al gruppo, sotto l'ultimo dei 60 e sopra la riga
    dei passati, senza niente in mezzo, «Altri N nel calendario», con N quanti Zibaldone non sono finiti nel database del calendario
    meno i 60, uno più o uno meno; per chi ha lo schermo letto è un pulsante; toccato, apre il calendario del telefono a mezzogiorno
    del giorno dell'ultimo che c'è (`content://com.android.calendar/time/…`, tipo `time/epoch`). Il Calendario degli emulatori su
    quell'indirizzo parte e si chiude subito («force-crash», anche dalla shell: corsa 52444785876, Android 17), come cade su quello
    di un impegno (`events-open`): qui lo si spegne, e i giorni li apre l'amico (`.Days`, accesa solo per questo controllo), che
    dice l'indirizzo che ha avuto; tutto in Chiaro sopra la foto scura, il tema di chi la usa; foto `events-beyond-more`, il gruppo
    con «Mostra altri», `events-beyond-end`, la sua fine, per il direttore artistico, ed `events-beyond-calendar`, l'amico con
    l'indirizzo),
    `events-past-more-quiet` (come `events-quiet`). È durato da 157 a 271 s con Android 15, da 189 a 290 s con la 17; con
    `events-beyond` (178 e 204 s, quasi tutti per scendere in fondo ai 60) 443 s con Android 15 e 465 con la 17 (corse 52315132779
    e 52315136450); con l'amico che apre il giorno, 204 e 183 s, e il gruppo 493 e 448 (corse 52450782099 e 52450788281).
  - `events-past-seen`: `events-past-themes` (foto `events-past-<tema>-<cosa>`: `open` la riga chiusa sotto il dentista di
    domani, `fold` aperta, con anni diversi, `past` l'oculista, passato, `series` il tennis aperto, `yesterday` il trasloco; sotto
    Chiaro sopra una foto scura, Scuro, Carta e coi caratteri al 200%). Con venti foto è durato da 494 a 679 s con Android 15, da
    484 a 647 s con la 17: con le macchine lente è vicino ai 720 di `ROOM`, e una foto in più qui non ci sta.
  - `plan`, un impegno nuovo scritto nella ricerca (`ricerca-scrivere.md`), con l'amica sola app che apre la pagina di un impegno
    nuovo: la sua (`.NewEvents`, spenta finché un controllo non la accende con `pm enable`) dice sullo schermo tutto quello che le
    arriva, e quella del calendario dell'emulatore è spenta. L'orologio è quello di Roma, a un'ora da UTC: in UTC un giorno
    dell'orologio è un giorno di UTC, e i giorni di un impegno di tutto il giorno potrebbero essere sbagliati senza che si veda.
    Quello che si scrive non ha accenti, che `input text` non sa scrivere: Written legge «martedi» come «martedì». `plan-card`
    («dentista Brambilla domani alle 15»: la scheda «Nuovo impegno» sotto quello che il telefono trova e sopra il web, letta in
    una frase, «Nuovo impegno: Dentista Brambilla, domani, martedì 29 dicembre, alle 15:00. Si apre in Friend, già riempito»; Vai
    sulla tastiera non apre niente, abbassa la tastiera e lascia la scheda e le parole), `plan-taps` (un tocco sulla scheda apre
    l'amica con titolo, inizio, fine, tutto il giorno, ripetizione, il tipo e i nomi di tutto quello che le arriva, e nient'altro:
    un'ora, due ore, tutto il giorno, più giorni, ogni martedì; di uno di tutto il giorno l'inizio e la fine stanno nel loro giorno
    sia in UTC sia sull'orologio, e a nessuna mezzanotte; la scheda dice «Si apre in Friend, già riempito», e di ogni martedì «Si
    apre in Friend: controlla che si ripeta»; tornati indietro, niente la riapre da sé), `plan-nothing` («venerdi 17»,
    «Formula 1» e «meteo domani» non hanno la scheda), `plan-off` («Nuovi impegni» nella pagina della ricerca dice che si apre in
    Friend, già riempito; spento non c'è la scheda, riacceso sì; con la pagina dell'amica spenta nessuna app apre un impegno nuovo, e
    non c'è né la scheda né la riga), `plan-quiet` (di quello che si è scritto niente nel log di myGlass, e nei suoi file nessuno
    dei due nomi, che nessun codice ha). È durato da 445 a 730 s con Android 15, da 414 a 573 s con la 17 (28 dicembre 2026):
    con 712 e 730 s l'emulatore era più lento in ogni controllo, non in uno (`plan-taps` 289 e 297 s, con la 17 197 e 204), ma
    oltre i 720 di `ROOM` la corsa avvisa: un controllo in più qui non ci sta.
  - `plan-seen`: `plan-themes` (foto della scheda di un'ora con la tastiera, e senza di un'ora, tutto il giorno, più giorni e ogni
    martedì sotto Chiaro; sopra una foto scura un'ora, sotto Scuro più giorni, come nel disegno; coi caratteri al 200% sopra la
    foto un'ora e più giorni, i due più lunghi; l'app che la apre è il calendario dell'emulatore). Con otto foto è durato da 392 a
    505 s con Android 15, da 325 a 627 s con la 17; con sedici durava 725 s con la 15, con dodici 903 s con la 17.
  - `plan-more`, come `plan` (l'amica sola app che apre un impegno nuovo, l'orologio di Roma), perché lì non c'è posto:
    `plan-twice` (con l'amica ferma, due tocchi svelti sulla scheda di «dentista Brambilla domani alle 15», in un comando solo:
    Android scrive di aver aperto la pagina di un impegno nuovo una volta sola, `START u0 {act=android.intent.action.INSERT …}`;
    accanto all'esito quanti ms dopo il primo è venuto il secondo, e se due pagine sono venute da due tocchi lontani più di
    quelli di una persona è `not seen`).
  - `head`, la testa della voce (`ricerca-scrivere.md`): l'amica è un orologio che non chiede permessi (`.Clock`, spenta finché
    `CLOCK_FRIEND` non la accende con `pm enable`), accanto a quello dell'emulatore, che vuole `SET_ALARM`: myGlass ce l'ha e può
    chiedere a tutti e due, e la scheda nomina l'amica, prima per il nome finché nessuno dei due è stato aperto da myGlass; l'orologio
    è quello di Roma. Dice sullo schermo e nel log quello che le arriva: quanto, o l'ora e i minuti, e i nomi di tutto. Niente accenti né
    apostrofi in quello che si scrive (`input text`). `head-timer` («timer di 10 minuti»: la scheda «Nuovo timer» sotto il suo
    titolo e sopra il web, letta in una frase, «Nuovo timer: 10 minuti. Avvialo con Friend»; Vai non apre niente e abbassa la
    tastiera; un tocco dà all'amica 600 secondi, `SKIP_UI` falso, e nient'altro), `head-alarm` («sveglia alle 7» e «svegliami
    alle 6:45»: «Nuova sveglia: oggi | domani, alle 07:00. Mettila con Friend», nessun «Nuovo impegno»; all'amica l'ora e i minuti e
    nient'altro), `head-night` (l'orologio del telefono alle 23, o alle 22 verso la fine di un'ora, con una zona di ore intere da
    UTC e senza ora legale, `Etc/GMT-N` è N ore a est, `at_night`: «svegliami alle 3» ha «Nuova sveglia: stanotte, alle 03:00.
    Mettila con Friend», foto `head-night-alarm`, nessun «Nuovo impegno», e all'amica 3 e 0; «dentista alle 3» è un impegno nuovo
    di domani alle 15:00, senza sveglia, foto `head-night-event`; poi la Home, come in `head-opens`, che la foto `head-night` dopo il
    controllo sia la Home e non la ricerca col dentista «domani» alle 12:41, che si leggeva come uno sbaglio, e l'orologio è di nuovo
    quello di Roma), `head-for` («set me a timer for 10
    minutes»: «Nuovo timer: 10 minuti. Avvialo con Friend», foto `head-for-timer`, e all'amica 600 secondi; «set an alarm for 7»:
    «Nuova sveglia: oggi | domani, alle 07:00», nessun impegno nuovo, foto `head-for-alarm`), `head-nothing` («timer alle 15» e una sveglia di tre giorni dopo non hanno la scheda; «sveglia Ottavio alle 7» è
    un impegno nuovo, «Sveglia Ottavio»), `head-asks` (`.ClockAsks`, che vuole un permesso suo, `<pacchetto>.CLOCK`, che myGlass
    non chiede mai, da sola: la scheda dice «Si apre Friend: lì lo avvii tu», con «lì lo avvii tu» unito (U+00A0), e il tocco la
    apre come l'elenco delle app, `MAIN` e
    `LAUNCHER`, senza niente; poi l'orologio dell'emulatore da solo, foto della scheda `head-asks-clock-card`: «Avvialo con Orologio», e
    il tocco gli chiede il timer, `SET_TIMER` nel log di Android, e lui lo avvia e si apre lì, foto `head-asks-clock`; Android tiene
    il suo `TIMER_EXPIRED` fra 8 e 10 minuti, `dumpsys alarm`. Alla fine l'orologio è fermato con `force-stop`, che gli toglie il
    timer: non suona nei controlli dopo), `head-quiet` (niente di quello che si è scritto nel log di myGlass,
    e delle parole di timer e sveglie niente nei suoi file; che i file siano stati letti lo dice `settings.json`, del benvenuto:
    quello delle ultime ricerche qui non c'è, perché le parole di un orologio non ci vanno mai).
  - `head-house`, con la casa dell'amica accesa (`A_HOUSE`) e l'amica orologio: `head-lamp` («accendi la luce veranda»: la luce,
    spenta, sopra il web, col tasto «Accendi» nell'accento, foto `head-house-accent`; un tocco la accende e l'accento se ne va,
    un altro la rispegne; con la tastiera, Vai non apre niente, nemmeno la pagina della luce che l'amica mostra, e abbassa la
    tastiera, foto `head-house-go` senza il segno di Vai; «spegni la lampada isola» ha «Spegni», e Vai non comanda niente: l'amica
    non riceve azioni),
    `head-where` («dove si trova ginevra» trova Ginevra, «Palestra · da 2 ore», sopra il web; «where is ottavio» Ottavio, in
    casa), `head-waits` (myGlass ripartita, la casa fuori memoria: «accendi la luce veranda» toccata tra le ultime ricerche, che
    scrive le parole tutte insieme, aspetta la casa, e la luce arriva sopra il web), `head-off` («Timer e sveglie» nella pagina
    della ricerca dice «Come “timer di 10 minuti”: lo avvia Friend, solo se tocchi la riga», con «di 10 minuti», «lo avvia» e «solo
    se tocchi» uniti da spazi che non vanno a capo, foto `head-off-page`; spento non c'è la scheda, riacceso
    sì; senza orologi, né la scheda né la riga), `head-opens` (in inglese coi caratteri al 200%, con il solo `.ClockAsks`: la
    scheda di «10 minute timer» dice «Opens Friend: start it there», con «start it there» unito, foto `head-opens-english-timer`
    (senza, «there» restava solo sulla seconda riga), e la riga «Timers and alarms»
    tutta intera, «Like “10 minute timer”: opens Friend, and you start it there», con «and you» unito, foto
    `head-opens-english-page-1`…: senza, «and» restava in fondo a una riga), `head-house-quiet` (come `head-quiet`).
  - `head-seen` e `head-seen-more`: `head-themes` e `head-themes-more` (foto `head-themes-<tema>-<cosa>`: `timer` «timer 1 ora e
    30», con la tastiera sotto Chiaro, `alarm` «sveglia alle 6:45», `night` «svegliami alle 3» con l'orologio alle 23 (`at_night`),
    la scheda di domani alle 03:00, «Stanotte, alle 03:00», `asks` la scheda di un orologio che si apre e basta, `house`
    la luce con «Accendi» nell'accento, `plug` «spegni presa acquario», con «Spegni» nell'accento e, dopo un tocco solo,
    `plug-confirm` con «Conferma» e «Tocca ancora» sotto il nome (che restano senza il secondo tocco, poi tornano «Spegni» e «Con
    corrente»: l'amica non riceve azioni), `where` Ginevra, `page` la pagina della
    ricerca alle righe «Nuovi impegni» e «Timer e sveglie», `page-1`, `page-2`… finché quello che dicono è stato tutto intero in
    una, `english` in inglese la scheda di «10 minute timer» e la stessa pagina, `english-timer` e `english-page-1`…; in
    `head-seen` sotto Chiaro tutte con l'inglese, tranne la sveglia della notte, sopra una foto scura timer e casa, e lì coi
    caratteri al 200% l'inglese e poi la sveglia della notte (dopo l'inglese: prima, la prima volta coi caratteri grandi, con
    Android 17 il campo si è letto dopo i 12 s che aspetta `found_for`, e il controllo era `not seen`; la sua scheda è quella di
    ogni sveglia, che c'è sotto Chiaro, e `head-night` l'ha sotto Scuro: anche sotto Chiaro `head-seen` ha messo 735 s con
    Android 17, e `head` 775 s con tutte e due in `head-night`, che per loro deve ingrandire i caratteri e far ripartire myGlass,
    29 dicembre 2026)
    (`letters-200-english-timer`, `letters-200-english-page-1`…: nessuna parolina da sola in fondo a una riga, «Clock starts it»
    e «on Tuesday» insieme); in `head-seen-more` sotto Scuro sveglia, casa e presa, coi caratteri al 200% timer, sveglia, la
    scheda che si apre e basta in italiano (`letters-200-asks`: «lì lo avvii tu» tutto sulla seconda riga, dove prima «tu»
    restava solo), casa, presa (col tasto sotto il nome) e pagina, sotto Carta, il cui accento è rosso, casa, presa e timer: lì «Accendi» non deve
    leggersi come la «Conferma» della 0.9.0). L'inglese al 200% è in `head-seen` perché lì c'era posto: con lui `head-seen-more`
    ha messo 790 s e 976 s con Android 15 (29 dicembre 2026). Le schede dicono «Avvialo con Friend», «Mettila con Friend».
  - `voice`, le orecchie della voce (`ricerca-voce.md`): l'amica è il riconoscimento del telefono (`.Hears`, spenta finché
    `ears_on` non la accende con `pm enable` e la sceglie con `settings put secure voice_recognition_service`), che non sente
    niente e dice di ogni frase quello che il controllo le ha detto col `Writer` (`ears_say`: le parole, una in più ogni `WORD`,
    8 s, perché uno sguardo allo schermo ne costa tre e una foto altrettanti; o l'errore con cui finire; senza niente, il
    silenzio). Nel suo log solo quante parole e come è finita (`ears_said`). Pronta con `A_JOT`, perché le parole sono quelle di
    una nota. Cancellata è anche quando Android la lascia andare: dopo il `destroy` di myGlass la slega subito dopo il `cancel`, e
    su un emulatore lento a volte prima che il `cancel` arrivi (29 dicembre 2026, con il 17 e con il 15), e allora lo dice in
    `onDestroy`; le cancellazioni si contano solo dopo che ascolta, appena prima di quello che la ferma. `voice-none`
    (l'emulatore `default` non ha riconoscimenti, e se ne ha è `not seen`: la pagina ha «Come cerchi»
    sopra «Cosa trova», «Voce» dice «Serve un’app che scrive quello che dici: nel telefono non c’è.» senza interruttore, niente
    «Il suono va solo…», nessun segno nel campo, Android non ha chiesto niente; foto `voice-none-page`), `voice-off` (con
    l'amica scelta «Voce» è spenta e dice «… Ascolta con Friend. Prima te lo chiede Android.», con dove va il suono, foto
    `voice-off-page`; con le orecchie dello straniero scelte, la pagina riaperta dice Stranger, e poi di nuovo Friend),
    `voice-asked` («Voce» toccata: la domanda di Android, foto `voice-asked-question`; dopo il no la pagina lo dice come di un
    posto, `refused()`, con la riga di `Stuck` e «Apri», foto `voice-asked-refused`, la voce salvata accesa, il permesso
    `USER_SET` non dato; «Apri» porta alla pagina di Android dell'app, e Indietro di nuovo alla pagina; il campo senza segno;
    toccata di nuovo Android richiede, e dopo il sì «Voce» è accesa con «Ascolta appena apro Cerca» spenta sotto, foto
    `voice-asked-on`), `voice-listens` (il segno subito prima di quello della pagina, alla stessa altezza, foto
    `voice-listens-sign`; un tocco: l'amica è chiesta, il segno dice «Smetti di ascoltare» ed è nell'accento, almeno 40 punti
    contro al più 10 prima, `accented`, il campo «Ti ascolto», foto `voice-listens-listening`; poi «comprare», foto
    `voice-listens-words`; finita la frase «comprare il latte» è nel campo con la X, e sotto la riga della nota, foto
    `voice-listens-heard`; niente è partito da solo: nessuna nota chiesta alla casa, myGlass davanti; un tocco sulla riga la
    scrive), `voice-typing` (mentre ascolta si scrive «qwz»: all'amica arriva la cancellazione, nel campo c'è quello che si è
    scritto con il web, e passata tutta la frase le sue parole non arrivano, foto `voice-typing-stopped`), `voice-head` (qui e non in
    `voice-more`, che con la 17 passerebbe i 720 s di `ROOM`: sei frasi della testa come le scrive Whisper, col punto, `HEARD_CARDS`:
    nel campo senza il punto, e ognuna con la sua scheda, la luce della veranda con «Accendi» e sotto nessuna riga della nota
    (`note_row`: né «Scrivi “…”» né «Troppo lungo per Note», in inglese «Write “…”», «Too long for»), la sveglia alle 7:30 in cifre, in
    lettere e in inglese («Set an alarm for seven thirty.»), il timer di cinque minuti con l'orologio dell'emulatore, e per ultima,
    con l'orologio del telefono alle 23 come in `head-night`, «Svegliami alle 3.», «Stanotte, alle 03:00», poi la Home e l'orologio
    di Roma; foto `voice-head-<lamp|alarm|alarm-words|timer|alarm-english|alarm-night>`; niente parte da solo), `voice-brief` (qui per
    lo stesso motivo: coi caratteri al 200% le poche parole del campo dopo una frase finita senza
    parole sono intere, senza «…», larghe 411 dp come gli emulatori e 360 dp con `wm density 480`: «Non va» del 9, «Senza lingua»
    del 13, «Riprova» del 7, «Non sente» del 9 con l'amica senza microfono (`pm revoke`, poi ridato), e in inglese «Try again» del
    7; tagliato vuol dire che il testo finisce dove comincia il segno del microfono, perché è largo quanto il suo posto, mentre uno
    intero finisce prima; la frase intera è quella che trova, perché chi si fa leggere lo schermo sente quella; dopo «Non va» e «Non
    sente» la pagina, con tutta la frase sotto «Voce» accanto ad «Apri», per vedere come va a capo, e a 360 dp anche in inglese, dopo
    «No answer» del 9, con «Open»; foto `voice-mend-unseen-200`, `voice-mend-unseen-page-200`, `voice-mend-no-language-200`,
    `voice-unheard-not-understood-200`, `voice-mend-deaf-200`, `voice-mend-deaf-page-200`, `voice-unheard-not-understood-english-200`,
    le stesse con `-360`, e `voice-mend-unseen-english-200-360`, `voice-mend-unseen-page-english-200-360`), `voice-quiet` (di
    `VOICE_SECRET`, anche le parole delle frasi della testa, niente nel log di myGlass, né nei suoi file fuori da `recent.json`;
    nessun file di suono).
  - `voice-more`, con la voce già accesa e permessa per la via corta (`VOICE_ON`: `pm grant` e `search.json`): `voice-leaving`
    (la pagina "Ricerca" aperta dal segno mentre ascolta, e il tasto Home: l'amica è cancellata tutte e due le volte, niente
    arriva nel campo, e tornando la ricerca non ascolta da sola; foto `voice-leaving-again`), `voice-unheard` (errore 7, «Non ho
    capito», foto `voice-unheard-not-understood`; errore 8, «Occupato: riprova tra poco», foto `voice-unheard-busy`; nel silenzio
    il campo torna a dire «Cerca app e altro», senza altro; con l'amica che dopo il suono non dice più niente, `EARS_MUTE`, come
    Whisper di una frase scritta vuota, dopo mezzo minuto ascolta ancora, e passato il minuto di `QUIET` il campo dice «Non ho
    capito» e all'amica arriva la cancellazione, foto `voice-unheard-quiet`), `voice-mend` (errore 9 col microfono permesso: il campo
    dice «Non risponde a myGlass», foto `voice-mend-unseen`, e la pagina sotto «Voce» tutta la frase con «Apri», foto
    `voice-mend-unseen-page`; dopo una frase con parole, «Comprare il latte.», la pagina non la dice più; di nuovo il 9, e «Apri»
    porta alla pagina Lingue di Android, quella con «Voice input» (non a quella dell'assistente digitale, che da Android 13 non ce
    l'ha), foto `voice-mend-unseen-opened`; con Android 17 «Apri» apre «Language & region», che «Voice input» non ce l'ha: è nella
    sua «Speech», e il controllo la tocca, foto `voice-mend-unseen-opened` della prima e `voice-mend-unseen-speech` della seconda,
    poi Indietro a «Language & region»; tornando con Indietro la pagina "Ricerca" c'è, senza la frase; errore 12: «Manca questa
    lingua», e la pagina dice di sceglierne un'altra in «Input vocale», foto `voice-mend-foreign` e `voice-mend-foreign-page`, e
    «Apri» apre la stessa pagina delle lingue, foto `voice-mend-foreign-opened`; errore 9 con l'amica senza microfono (`pm revoke`,
    e alla fine `pm grant`): Android finisce la frase appena l'amica è chiesta, il campo dice «Non ha il microfono», foto
    `voice-mend-deaf` e `voice-mend-deaf-page`, e «Apri» apre la pagina di Android dell'amica, con «Friend», foto
    `voice-mend-deaf-opened`; errore 13: «Manca questa lingua», foto `voice-mend-no-language` e `voice-mend-no-language-page`, e
    «Apri» apre l'amica, foto `voice-mend-no-language-opened`; tornando, ogni volta lo stesso), `voice-recent` (le ultime ricerche di `together`; mentre ascolta si
    tocca la più nuova: all'amica arriva la cancellazione, nel campo restano quelle parole, e passata tutta la frase le sue non
    arrivano, foto `voice-recent-stopped`), `voice-at-once` («Ascolta appena apro Cerca» accesa, foto `voice-at-once-page`; dalla
    pagina si accende File, che apre la pagina di Android, e tornando con Indietro la pagina "Ricerca" è lì e l'amica non è chiesta
    di ascoltare; tornando dalla pagina non ascolta; aperta dal suo tasto ascolta senza tocchi, foto `voice-at-once-listening`, e
    «ritirare le scarpe» arriva nel campo; con l'elenco delle app tirato su non ascolta; tirata giù la Home di 60 dp e lasciata, e
    tirata giù di 80 e riportata su, la ricerca non si apre e l'amica non è chiesta; tirata giù di 130 e lasciata, si apre e
    ascolta), `voice-more-quiet` (come `voice-quiet`).
  - `voice-seen`: `voice-themes`, con le ultime ricerche di `together` e le quattro app della Home più usate (foto
    `voice-themes-<tema>-<cosa>`: `page` la cima della pagina con la voce accesa, `sign` il campo vuoto col segno, sopra «Più usate»
    e «Ultime ricerche», `listening` «Ti ascolto» col segno nell'accento, `words` le parole a metà, `heard` quelle della frase con
    la riga della nota; sopra una foto scura sotto Chiaro, sotto Scuro, sotto Carta, e coi caratteri al 200%; sopra la foto scura e al
    200% anche l'elenco delle app tirato su, col segno nel suo campo vuoto, `list`, e mentre ascolta lì, `list-listening`). L'amica dice la nota
    come la scrive Whisper, «Comprare il latte.»: nel campo e nella riga il punto non c'è. Poi la pagina in inglese dalla cima,
    sotto Chiaro sopra la foto scura, coi caratteri al 200% e come sono (`voice-themes-english-200-page`, `voice-themes-english-page`).
  - `voice-said`, con la voce accesa per la via corta come `voice-more`: le frasi della testa come le chiede una voce, e la lingua
    in cui il riconoscimento è chiesto di ascoltare. `heard_card` fa dire all'amica una frase come la scrive Whisper, dalla
    ricerca vuota aperta dal suo tasto (in inglese toccata dov'è la pillola in italiano, `ways_in`): nel campo com'è, senza il punto
    finale, la sua scheda subito, sotto quella della luce nessuna riga della nota (`note_row`), e niente parte da solo.
    `voice-language` (l'amica scrive nel log solo l'etichetta della lingua,
    `EXTRA_LANGUAGE`, `asked_in`: con myGlass in italiano «it-IT», con myGlass in inglese «en-US», e in spagnolo, che myGlass non
    parla, inglese, con o senza paese, «en» o «en-US»: ogni volta con una frase chiesta, «Ehi, mi accendi la luce della veranda?» e
    «Hey, can you turn on luce veranda?», che ha la sua scheda; se Android non dà a myGlass lo spagnolo, `not seen`), `voice-ways`
    (ogni frase di `VOICE_ASKED` e, con myGlass in inglese, di `VOICE_ASKED_EN`, detta dopo la stessa come ordine, ha la sua scheda
    parola per parola, quella che sente chi si fa leggere lo schermo: «Ehi, mi accendi la luce della veranda?», «Ok, fammi un timer
    di cinque minuti.», «Senti, mi metti la sveglia alle 7:30?», «Allora, svegliami alle sette e trenta, va bene?», «Hey, can you
    turn on luce veranda?», «So, can you set a timer for five minutes?», «Hey, could you wake me up at seven thirty, please?»; delle
    prime tre e di quelle in inglese la foto sotto Scuro, come lo lascia il benvenuto, `voice-ways-dark-<lamp|timer|alarm>` e le
    stesse con `-english`), `voice-said-quiet` (come `voice-quiet`).
  - `voice-said-seen`: `voice-ways-themes`, le stesse foto sopra una foto scura sotto Chiaro e coi caratteri al 200% sopra la foto,
    `voice-ways-<aspetto>-<lamp|timer|alarm>` e con `-english`. In un gruppo suo, perché con `voice-said` passerebbe i 720 s di
    `ROOM`. Le foto sono prese come vengono (`as_it_comes`, tre secondi dopo la scheda): il cursore lampeggia alla fine delle parole,
    e `picture`, che aspetta due schermi uguali, l'aspettava invano, una trentina di secondi a foto (con Android 17 il gruppo, allora
    anche con Scuro, prendeva 1108 s); e se gli sguardi non trovano le parole nel campo, o la scheda, uno in più dice se mancano
    (`still_missing`): con Android 15 per venti secondi non le avevano trovate, e quello che diceva cosa c'era sullo schermo le aveva
    (29 dicembre 2026).
  - `together`, tutto insieme nella ricerca: l'amica è una casa che scrive nell'elenco Note e un'app di musica, lo straniero
    (`stranger`, che la build fa anche per questi gruppi) un'altra app di musica che trova cinque canzoni, tutte e due accese per
    la via corta; il calendario ha il dentista di domani e quattro passati (`PAST_EVENTS`); le quattro app della Home sono le più
    usate, e tra le ultime ricerche ci sono «dentista domani alle 15», con l'icona dell'amica (è arrivata a un'app di musica), e
    «dentista» (`TOGETHER_READY`). Le parole si scrivono toccando la loro ricerca: una lettera alla volta costerebbero due
    secondi l'una. `together-order` («dentista domani alle 15» ha il nuovo impegno, le due app di musica, il web e la nota
    nell'ordine di `Group`, letto da `search/Groups.kt`; nessun impegno, perché si trovano dalle parole del titolo; Vai non
    chiede niente alle app di musica, non scrive e non apre niente; un tocco sulla riga dell'amica chiede solo all'amica, uno
    sulla nota la scrive una volta e non chiede né apre altro: `together-order-written`), `together-themes` (foto
    `together-<tema>-empty`, il campo vuoto con le più usate e le ultime ricerche, `-typed` con la tastiera, `-plan-1…` da cima a
    fondo, `-events-1…` per «dentista», col dentista di domani e la riga dei passati: Chiaro sopra una foto scura e Scuro).
  - `together-seen`, preparato come `together`: `together-kept` («dentista» con la riga dei passati aperta e le cinque canzoni
    dello straniero mostrate tutte, chiusa con Indietro, torna dal tasto con le due cose com'erano e lo straniero non è chiesto di
    nuovo: `together-kept-before`, `-again`), `together-themes-more` (le foto di `together-themes` sotto Chiaro e al 200%).
  - `together-page`: `together-pages` (la pagina della ricerca coi blocchi in uso come in `together`: come si apre, tutti i
    gruppi chiusi, ognuno con com'è sotto il titolo, `together-page-<tema>-closed-1…`; col primo aperto, `-one-open`; poi tutti
    aperti, da cima a fondo, `together-page-<tema>-1…`: Chiaro sopra una foto scura e Scuro; una serie si ferma in fondo, o dopo 5
    foto chiusa e 12 aperta, 12 e 24 al 200%, dove ne bastano 4 e 10, 9 o 10 e 21 o 22 (con Android 15 e 17, 29 dicembre 2026), e il
    risultato dice quante ne ha fatte ognuna, e se una non è arrivata in fondo). Le stesse foto, preparate allo stesso modo, in
    altri due gruppi, che in uno solo erano 22 minuti: `together-page-more`,
    `together-pages-more` (Chiaro, e Scuro al 200% solo chiusa e con un gruppo aperto, `dark-200`), e `together-page-large`,
    `together-pages-large` (Chiaro sopra una foto scura al 200%, `letters-200`, che da sola ne vuole quanto due).
  - `together-new`, con l'amica che apre un impegno nuovo accanto al calendario degli emulatori e nessuna scelta, le cene di
    quattro sabati che vengono e di due passati nel calendario e tra le ultime ricerche le parole delle schede (`NEW_EVENTS_MANY`):
    `together-new-high` («cena sabato» trova la scheda della prima cena, due righe, «Mostra altri» e la riga dei passati; con la
    tastiera la scheda nuova sta sopra gli impegni, e sotto di loro non potrebbe finire più giù di 520 dp dall'alto, `PLAN_HIGH`:
    sotto finiva a 575, e il gruppo `Plan` è andato sopra `Events`; foto `together-new-high-1`), `together-new-themes` (foto
    `together-new-<tema>-<cosa>-1…`: la scheda col segno `NewDay` e «Si apre nel calendario» di un'ora, `newday`, e quella di
    «cena sabato» con le cene sotto, `both`, sopra la foto, in Scuro e al 200%, che in Chiaro è `together-new-high`; di due ore,
    `hours`, e in inglese, `english`, sopra la foto), `together-new-note` (le note accese nell'elenco Note dell'amica, «cena sabato»
    in Chiaro sopra la foto e la tastiera giù: la riga della nota, che non ha titolo, comincia almeno 19 dp sotto la fine della riga
    dei passati, `NOTE_APART`, misurati coi riquadri di uiautomator; a 8, il passo di un gruppo col titolo sotto «Mostra altri»,
    sembrava una riga in più degli impegni; foto `together-new-note`). Le
    parole che sono tutto il nome di un impegno trovato non scrivono un impegno nuovo (`namedIn`): per questo le cene hanno un
    nome più lungo di «Cena sabato».
  - `agenda`, il widget degli impegni (`widget.md`) su un telefono nuovo, dove nessuno ha permesso il calendario. La shell scrive
    nel calendario degli impegni (`agenda_ready`, con `an_event` di `events`) una colazione cominciata da venti minuti, un pranzo
    domani e un compleanno di tutto il giorno dopo. `agenda-asked` (dalla pagina Widget arriva sulla Home e myGlass chiede subito;
    con "Non ora" dice cosa manca, Android non ha chiesto niente e nel log non c'è una lettura; un tocco richiede), `agenda-no`
    (portato in cima alla prima pagina, "Continua" porta la domanda di Android; dopo il no il widget dice cosa manca, e niente
    richiede da sé, nemmeno dopo un riavvio), `agenda-yes` (dopo il sì dice, in una frase per TalkBack, la colazione «fino a…» e
    «Domani: … dalle 13:00 alle 14:30»; anche la ricerca guarda tra gli impegni), `agenda-taps` (un tocco sul primo impegno lo dà
    al calendario con inizio e fine; il calendario degli emulatori ci cade, come in `events-open`, e per quel tocco è spento e
    il calendario è l'amica; uno sotto oggi apre il calendario, e nessuno dei due si conta), `agenda-measures`
    (`measures`, col widget sulla Home), `agenda-quiet` (nessuna parola degli impegni nel log o nei file di myGlass).
  - `agenda-more`, col calendario permesso e il widget già in cima alla prima pagina (`agenda_on`): `agenda-changes` (un impegno
    che comincia dopo 45 secondi e dura un minuto: prima ha le sue ore, cominciato «fino alle…», finito non c'è più; il titolo
    cambiato dalla shell cambia sul widget; accanto all'esito quante letture, al più sei, e nessuna nel minuto dopo),
    `agenda-still` (nessun fotogramma in dodici secondi fermi; chi ascolta il calendario per myGlass, `dumpsys content`: uno con
    la Home, nessuno con un'altra app davanti, di nuovo uno tornati), `agenda-spoiled` (uno senza titolo dice «Senza titolo», uno
    di 10.000 lettere ne dice al più 700, trenta che si ripetono ogni giorno lasciano il widget com'era, e myGlass resta lo
    stesso processo; poi la shell li toglie. Ogni giorno e non ogni ora: di dodici ogni due ore (`FREQ=HOURLY`) il calendario
    dell'emulatore non ha dato nessuna volta), `agenda-taken-back` (Android toglie il permesso e chiude myGlass: riparte con la
    Home com'era, il widget dice cosa manca e nessuno chiede), `agenda-more-quiet` (come `agenda-quiet`).
  - Le giornate piene (`design-full-days.md`, `impegni.md`, `widget.md`), tre gruppi coi giorni dei disegni: un lunedì pieno
    come quello della prova con Baïkal (`try/baikal-09`), il suo martedì e un po' di mercoledì, inventati e scritti dalla shell nel
    calendario degli impegni (`full_days`, `FULL_DAYS`): il compleanno di tutto il giorno, un convegno di tre giorni, un seminario di
    33 ore, venti con le ore domani, uno senza titolo, un titolo di 160 lettere, emoji, ogni calendario col suo colore. L'orologio
    dell'emulatore è quello dei disegni, lunedì 28 dicembre 2026 alle 10:41 a Roma (`days_clock`, `cmd alarm set-time`, con l'ora
    di rete spenta), rimesso lì prima di ogni aspetto: alle 10:45 l'analisi finisce e il primo cambia da sé.
    - `days` (`days_ready`: gli impegni permessi e la ricerca che ci guarda, per la via corta): `days-tomorrow` («domani», chiusa:
      sotto il suo nome «Tutto il giorno: Giornata ecologica, Compleanno di Matteo, Convegno a Milano, 3», poi la scheda della
      passeggiata delle 7:15 con le sue ore e il suo posto, due voci con le loro ore e «Mostra altri, 16»; un tocco sulla riga apre i
      tre sotto di lei, il convegno «Fino a mercoledì 30», con la riga e il giorno fermi dove erano; un altro tocco li chiude; foto
      `days-tomorrow-closed` e `days-tomorrow-open`), `days-coming` («impegni», chiusa: OGGI con «Tutto il giorno: Compleanno di
      Giulia, Convegno a Milano, 2», la scheda dell'analisi che finisce alle 10:45, due voci e «Mostra altri, 26», ancora niente di
      domani; aperta, DOMANI con la sua riga e la passeggiata delle 7:15 sotto, e più giù MERCOLEDÌ 30 con «Tutto il giorno:
      Convegno a Milano, Seminario a Bologna Fiere, 2»: il seminario di 33 ore è martedì una voce delle 09:00 e mercoledì nella riga
      fino alle 18:00 (`fills`), mentre una cena che va nella notte resta della sua sera; poi la revisione del codice alle 10:00;
      foto `days-coming-closed`, `-open`, `-wednesday`),
      `days-right-to-left` («impegni» della giornata piena con myGlass in ebraico, come `events_from_the_right`, con lo stesso
      `in_hebrew`: le parole sono inglesi, TODAY, «All day: Compleanno di Giulia, Convegno a Milano, 2»; Chiaro sopra la foto
      scura, chiusa e con la riga aperta, foto `events-themes-right-to-left-impegni` e `-impegni-open`, coi nomi delle altre da
      destra perché il revisore le cerca lì. TODAY dev'essere a destra, e la linea di colore della riga, della scheda, della
      voce sotto e, aperta, dei due sotto la riga, a destra nella stessa colonna: in mezzo allo spazio del segno, 36 dp dal bordo
      destro della riga, un punto per parte; la cercano i punti dello schermo (`pixel_rows`, `line_of_colour`: il più vivo fra
      16 e 56 dp dal bordo, almeno 40 sopra il vetro; con Android 15 e 17 a 936-937, col mezzo a 938). Da guardare a occhio
      «2 ⌄» a sinistra. Qui e non in `events-seen-more`, dove il calendario è un altro e l'orologio quello vero: le giornate
      piene vogliono il loro (revisione del 29 dicembre 2026); e non in `days-seen`, che con lui con Android 17 durava 756 s,
      oltre i 12 minuti di `ROOM`, corsa 52487982751),
      `days-quiet` (nessuna parola di quegli impegni nel log o nei file di myGlass, fuori dalle parole scritte fra le ricerche
      recenti; anche di quello che ha scritto in ebraico).
    - `days-seen`: `days-themes` (foto `days-<aspetto>-domani`, `-domani-open`, `-impegni`, `-impegni-open`, fino a DOMANI: Chiaro
      sopra la foto scura, com'è il disegno, e Scuro, con le lettere al 100% e al 200%, poi Carta e Monokai, `DAYS_THEMES`; da
      guardare la linea di colore della riga «Tutto il giorno» nella colonna di quelle della scheda e delle righe).
    - `days-agenda` (`days_agendas`: il widget degli impegni in ogni misura, 4×4 sopra 4×2 sulla prima pagina, 2×2, 2×1 e 1×2 sulla
      seconda, e niente altro sulle due pagine): `days-agenda-photo` (in Chiaro sopra la foto scura, com'è il disegno, al 100% e al
      200%: ogni misura dice a TalkBack «Lunedì 28», la riga di oggi anche dove non si vede, tanti dei sei di oggi quanti il disegno
      ne fa stare (`AGENDA_SHOWS`: 4×4 sei e quattro, 4×2 tre e uno, 2×2 due e uno, 2×1 uno e uno, 1×2 uno e due) e «Altri N oggi»
      per quelli che restano; dove ci stanno tutti, dopo solo «Domani» con la sua riga), `days-agenda-dark` (lo stesso in Scuro, ma
      quanti ne stanno non è quello del disegno: il disegno è del widget spoglio, e sullo sfondo di Scuro il 4×2 sceglie da sé la
      sua lastra, con le lettere più piccole, e ne fa stare di più, al 200% due e «Altri 4 oggi» invece di uno e «Altri 5 oggi»,
      corsa 52423612261; qui almeno il primo, nell'ordine, e «Altri N oggi» per quelli che restano; accanto all'esito quanti ne dice
      ogni misura); foto `days-agenda-<aspetto>-1` e `-2`, da guardare accanto ai disegni: un'ora mai tagliata, 1×2 mai mezzo
      vuoto; `days-agenda-quiet` (come `days-quiet`).
  - `events-none`, un telefono senza calendari che si vedano, come uno con Fossify Calendar e nessun account (`impegni.md`):
    `no_calendar` nasconde quelli dell'emulatore, se ne ha (`visible` a 0, come fa un'app di calendario), permette il calendario
    dalla shell, accende gli impegni della ricerca e mette il widget in cima alla prima pagina. `events-none-widget` (il widget
    dice a TalkBack «Lunedì 28. Nessun calendario. Tocca per sapere perché»; un tocco porta la spiegazione, col nome del
    calendario dell'emulatore, «Non ora» e «Apri Calendario»; «Non ora» la chiude; nel log solo «Calendars that can be read: 0»),
    `events-none-search` («domani» ha la riga sotto il suo giorno, «impegni» sotto Impegni, mai «Niente in programma»; un tocco
    porta la spiegazione sopra i risultati e Indietro la chiude; «dentista» non trova impegni), `events-none-page` (sotto
    l'interruttore degli impegni la riga con «Perché?», che porta la spiegazione sopra la pagina), `events-none-comes` («Apri
    Calendario» apre il calendario dell'emulatore, che se ne fa uno suo viene nascosto; poi la shell fa un calendario vuoto, e il
    widget dice da sé «Niente in programma»; nascosto, di nuovo «Nessun calendario»; mostrato con «domani» aperto, la riga
    diventa da sé «Niente in programma»; con la pagina aperta, tornati dalle impostazioni di Android la riga non c'è più: se
    intanto la ricerca si è chiusa lo dice accanto all'esito, e la pagina si riapre), `events-none-quiet` (dei calendari il log
    dice solo quanti, mai «Prova»).
  - `events-none-seen`: `events-none-themes` (foto: il widget, «domani» e «impegni» senza calendari, sotto Chiaro sopra la foto
    scura, e lì coi caratteri al 200% anche la spiegazione e la pagina).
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
    lui; ha il suo filo, sotto Chiaro e sopra la foto scura: `says_whose`. Con un widget scurito come tutto il resto lì non
    c'era niente com'era, 0% e non 9).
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
    raccolte, più lungo dello schermo, è dopo di loro, aperto col suo orologio; riaperto lì con «Sblocca» viene in vista da sé,
    con l'orologio tutto intero, `space-collections-opened.png`; e in fondo all'elenco dalla A alla Z, col suo nome e
    l'orologio sotto, che tenuto lì ha il menu senza «Aggiungi alla Home», e la copia sopra la lastra col distintivo, come la
    sua riga: quello si guarda nella foto, `space-letters-menu-held.png`, non lo misura nessuno; poi le impostazioni di
    prima), `space-search` (la ricerca trova il
    suo orologio solo da aperto; «spazio privato» trova la riga che lo apre, e aperto le sue app), `space-hidden` (da
    Android 16, nascosto da Android: chiuso non è nell'elenco, la ricerca lo apre, e aperto c'è; con Android 15 `not
    seen`), `space-kept` (dopo l'orologio dello spazio aperto e trovato, e quello del telefono aperto dalla Home, che è
    contato, niente con il numero dello spazio in `opened.json`, `settings.json`, `search.json` e nel log di myGlass; poi
    la copia di tutto, fatta tolto lo spazio: con uno spazio privato sul telefono il selettore di Android nell'emulatore si
    apre su Recenti, e in Download non salva, aperto o bloccato, con Android 15 e 17).
  - `space-pin`, lo stesso spazio privato su un telefono che ha un PIN, come quello di chi ne ha uno davvero, in un emulatore
    suo: se il PIN restasse, nessun altro controllo troverebbe più la Home (`locked_by_pin` lo mette e lo toglie, qualunque
    cosa succeda, e poi rimette le impostazioni di prima). Un PIN che non va via, e un telefono spento che non si riaccende,
    fermano lì il gruppo, e lo dicono: il secondo non si legge come «the PIN does not go away». Con l'elenco in raccolte
    «Sblocca» fa chiedere il PIN ad Android: il tasto Home porta alla Home, e l'elenco non si riapre da sé; scritto il PIN
    l'elenco è ancora aperto, con lo spazio aperto in fondo. Il telefono prima si spegne e si riaccende: la prima volta
    Android 15 lo chiede su una pagina sua (`ConfirmLockPassword`), che ferma la Home (`space-pin-first.png`); dopo, e con
    Android 17 sempre, sopra la Home (`space-pin-again.png`). Il PIN lo scrivono i tasti di una tastiera attaccata (`input
    text`), e a chi ne usa una Android dà il cursore al campo dell'elenco: lì la A–Z viene con lui, e Indietro la porta via.
    Dove non viene, prima di andare in fondo si aspetta di vedere lo spazio aperto (`space_in_sight`), che arriva da sé un
    momento dopo che Android lo dice a myGlass. Mentre un cursore lampeggia sopra tanto vetro uiautomator non legge lo schermo:
    dove non trova niente i tre controlli dicono `not seen` e non `FAIL` (`unread`). Prima di dire `FAIL` si guarda ancora una
    volta (`still_missing`): il 28 dicembre 2026, con Android 17, ha detto che l'elenco non c'era più con l'elenco fra quello che
    c'era. Scritto il PIN il controllo è di nuovo un dito, con un tocco sull'orologio del telefono (`write_pin`): con Android 17
    quel tocco ha aperto, una volta, le notifiche di Android sopra l'elenco, e adesso le richiude. Un dito sullo schermo non dà
    il cursore, ma dove sono i suoi tasti non si vede: una foto di chi chiede il blocco
    viene nera. Che lo spazio venga in vista da sé lo guarda `space-collections`, senza PIN. Poi lo spazio chiesto dalla sua riga in fondo alla A–Z (`space-pin-letters`): prima
    senza PIN, e l'elenco va con lui finché l'orologio è in vista sotto il suo nome (`space-letters-opened.png`); poi col PIN,
    e scritto quello l'elenco è ancora dalla A alla Z, con lo spazio aperto in fondo (`space-pin-letters-opened.png`). Con
    Android 15 il telefono prima si spegne e si riaccende ancora, perché il PIN lo chieda `ConfirmLockPassword`, che ferma la
    Home: è lì che l'elenco resta solo per chi ha chiesto lo spazio (`Apps.openSpace`). Sopra la Home, che sta solo ferma,
    l'elenco restava anche col codice di prima, che non lo diceva: se Android 15 chiede così il controllo è `not seen`; con
    Android 17, che una pagina sua non la usa mai, guarda che l'elenco resti sopra la Home. Lì il
    cursore, e con Android 15 la tastiera venuta con lui, li manda via un dito sulle lettere al bordo, sopra la prima, dove il
    riquadro comincia e la tastiera non lo sposta (come fa la prima lettera toccata: `Index`); poi un dito sotto l'ultima
    riporta l'elenco in fondo. Un dito che comincia a scorrere l'elenco, come dopo il campo, lì cominciava su una riga: con
    Android 15 ha tenuto l'orologio e se ne è aperto il menu, con la 17 dopo c'erano le Impostazioni. E chiesto dalla riga che
    il suo nome trova nella ricerca (`space-pin-search`: la ricerca resta con le sue parole, che trovano l'orologio). Questo lo
    chiede sempre sopra la Home, anche con Android 15, perché il PIN è già stato dato dopo l'accensione: passa anche col codice
    di prima, e la via di Android che ferma la Home la vede solo `space-pin-letters`, che passa dallo stesso `Apps.openSpace`.
  - `collections`, l'elenco in raccolte (con le app dell'emulatore): `collections-off` (su un telefono nuovo «Raggruppa in
    raccolte» è spento, nel blocco «Elenco delle app», e l'elenco è com'era), `collections-on` (acceso si salva, e con le
    quattro app più aperte l'elenco è in raccolte: «Più usate» per prima con quattro app, Telefono, Messaggi e Contatti in
    «Chiamate e messaggi», Impostazioni negli strumenti, ognuna detta col suo nome e quante app ha; e «Nuove» non c'è, perché
    di nuovo c'è solo myGlass), `collection-new` (con l'app amica installata «Nuove» c'è, e ha solo lei), `collection-open`
    («Chiamate e messaggi» tenuta in mezzo al vetro si apre con le sue app e i loro nomi, Contatti si apre da lì, Indietro e
    un tocco sul campo la chiudono e l'elenco resta), `collection-menu` (Contatti tenuta sulla raccolta e nella raccolta
    aperta ha il menu dell'elenco con «Aggiungi alla Home», e la copia della sua icona è quella di lì, al suo posto, 1,07
    volte più grande: `collection-menu-held.png`, `collection-menu-in.png`; piatta o no, dentro l'icona dell'emulatore
    è la stessa, e la copia piatta la mostrano le foto del debug), `collection-over` (con una aperta chi ha lo schermo letto non
    trova il campo né le raccolte dietro, e un dito che va giù di 220 dp dal suo nome o dal campo, che basterebbe a mandare via
    l'elenco, la lascia lì), `collection-closes` (appena comincia a chiudersi, con le animazioni dodici volte più lente, un'app
    dell'elenco si apre anche dove le passa sopra una delle sue), `a-to-z` (il campo porta
    le app dalla A alla Z sotto le loro lettere, in ordine; scorrendo la tastiera va via e loro restano; Indietro riporta
    alle raccolte, e di nuovo chiude l'elenco),
    `a-to-z-letters` (un dito in fondo all'indice porta alle ultime lettere, in cima di nuovo alla prima),
    `a-to-z-web` (senza niente scritto la A–Z non ha la riga «Mostra risultati dal web»; scritto «ca» c'è, come nella
    ricerca, `a-to-z-web-written.png`; cancellato il campo, se ne va di nuovo), `collection-twice` (due tocchi svelti
    accanto a una raccolta aperta la chiudono e basta, sopra un'app dell'elenco; e due sulle icone piccole di «Strumenti»,
    a cui un profilo di lavoro dà più di quattro app, la aprono e basta, lì dove a raccolta aperta c'è una delle sue app),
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
  - Con le app vere, solo se li si nomina (`'inputs[only]=apps apps-menus apps-widgets apps-widgets-more apps-glass apps-sizes
    apps-sizes-more apps-offers'`): quelle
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
    - `apps-widgets` e `apps-widgets-more`: diciassette sulla Home, nove nelle prime due pagine e otto nelle ultime due, un
      gruppo per metà, ognuno passando dalla domanda di Android e dalle sue impostazioni, con
      qualcosa da mostrare (appuntamenti, note, attività, brani); sullo sfondo di Chiaro, su una foto scura, sotto Scuro,
      e con la lastra messa a mano. E `apps-lists` e `apps-lists-more`: gli elenchi che hanno dentro scorrono (Etar e l'agenda;
      WiFi Widget), e quello delle app resta chiuso.
    - `apps-glass`, con sulla Home solo l'agenda, il calendario e la batteria, ognuno sulla sua pagina: sullo sfondo di Chiaro
      l'agenda, bianca solo nel titolo, ha la lastra scura
      da sola, che resta, e le sue righe ne raggiungono il bordo; il menu del calendario, che ha il suo fondo, di un vetro non
      dice niente; quello della batteria, di una cella, lo mette e lo toglie, e dopo la scelta è di nuovo della Home.
    - `apps-sizes` e `apps-sizes-more`, quelli delle prime due pagine e quelli delle ultime due: un dito li stringe e li
      allarga, in larghezza e in altezza; uno che dice di poter essere più piccolo e qui non
      può è `FAIL`, e così uno che non riprende la sua misura; se di nessuno si sa quanto può essere piccolo è `not seen`. Quali
      non sono arrivati sulla Home lo dice la riga, e perché lo fa vedere `apps-ask-…-not-there.png`.
    - `apps-offers`: `apps-offers` ("Dalle tue app" con ogni anteprima; se in fondo all'elenco manca un'app che per Android
      offre widget è `FAIL`), `apps-asks` (WiFi Widget chiede di mettere sulla
      Home il suo widget, Fossify Notes una scorciatoia a una nota: il pannello, "Aggiungi", e sono lì).
    - `apps-work`, anche lui solo col suo nome: un profilo di lavoro come lo fa un'azienda (`at_work`) con otto delle app vere
      (`AT_WORK`: vecchie e nuove, disegni su un fondo, una tessera bianca, foto), le prime sei sulla Home accanto alle stesse
      del telefono, quattro di loro in una cartella, le ultime due nel dock, anche lì accanto alle loro. Foto sotto Chiaro,
      Scuro, Chiaro sopra la foto scura e con le icone di vetro: la Home, la cartella aperta (non sopra la foto), l'elenco, e
      sotto Chiaro e col vetro la ricerca (`apps-work-<aspetto>-*.png`);
      poi con le raccolte e dalla A alla Z (`apps-work-collections.png`, `apps-work-a-to-z.png`). Sotto ogni aspetto ogni
      copia ha il segno di Android in basso a destra, dentro la forma: `unsigned` guarda nel suo mezzo la valigetta, di un
      colore solo, che l'app del telefono accanto lì non ha (il disco bianco attorno è un filo, troppo sottile da cercare). A
      chi ha lo schermo letto le copie dicono anche il profilo, come Android (`getUserBadgedLabel`: «Aegis lavoro»), e le app
      del telefono il nome solo: uiautomator dà alla casella di un'icona anche un nodo senza parole, e si leggono tutti.
      Il gruppo dura 4 minuti e mezzo con Android 15, 5 con la 17 (27 dicembre 2026).
    - `apps-notes`, anche lui solo col suo nome, con le sole app di note vere che F-Droid ha tra le note (`REAL_NOTES`:
      Notally, Omni Notes, Fossify Notes e Notes): sono nella pagina "Ricerca", e scelta ognuna un tocco sulla riga la apre con
      le parole. Una foto della riga verso ognuna, con la sua icona (`apps-notes-row-<pacchetto>.png`), e una di ognuna aperta
      (`apps-notes-<pacchetto>.png`), e l'esito dice di ognuna se le parole sono sul suo
      schermo: un'app si consiglia solo se si è vista così. Notesnook e Joplin non ci sono: prima vogliono la loro riga in
      `real_apps.py`, con versione e SHA-256 dall'indice firmato di F-Droid. Il 28 dicembre 2026, con Android 15 e 17, uguali:
      Notally apre una nota nuova con le parole; Fossify Notes («Note» in italiano) le prende, ma prima chiede se farne una
      nota nuova o aggiungerle a quella generale, e l'esito dice «without them»; Omni Notes la prima volta mostra il suo
      benvenuto, e le parole non si vedono; Notes non è nella pagina: Android non la dà tra le app che prendono un testo da
      chiunque.
    - `apps-calendars`, anche lui solo col suo nome: la pagina di un impegno nuovo dei calendari veri, riempita dalla scheda
      della ricerca (`ricerca-scrivere.md`). Di Etar e Fossify Calendar mette sul telefono quelli che la corsa ha portato
      (`real_apps.py`: Fossify Calendar è in `NAMED`, che i gruppi `apps…` non mettono con tutte le altre), dà al calendario
      dell'emulatore il permesso del calendario e scrive un calendario del telefono dove salvare (`a_calendar`). Ognuno a sua
      volta è la sola app che apre un impegno nuovo, con l'orologio di Roma: `calendars-emulator` (`not seen`: quello degli
      emulatori ha nel manifest la pagina di un impegno nuovo e non la sua classe, e si ferma, a volte prima di arrivare davanti;
      lo si legge nel crash), `calendars-etar`,
      `calendars-fossify` (quattro di `plan-taps`, `REAL_KINDS`: un'ora, tutto il giorno, più giorni, ogni martedì, ognuno col suo
      titolo sulla pagina; le due ore no, che tutti e due prendono giuste; poi quello di più giorni con l'orologio di
      New York, e dalla shell come Android ne scrive uno di tutto il giorno nel suo calendario, dalla mezzanotte in UTC del primo
      giorno a quella dopo l'ultimo). Le foto (`calendars-<app>-<tipo>.png`) e quello che dice ogni pagina
      (`calendars-<app>.txt`, solo quello che dice l'app) vanno guardate: cosa fa ognuno coi giorni lo dice `ricerca-scrivere.md`.
      È durato da 490 a 765 s con Android 15 e da 491 a 644 s con la 17: i 765 s su un emulatore più lento in ogni controllo (Etar
      279 s invece di 155-212); con le due ore durava 747 s con la 17 (28 dicembre 2026).

    Il 26 dicembre 2026 `apps` e `apps-menus` duravano da 10 a 11 minuti e mezzo, `apps-offers` 7 al più. Il 27, con Android
    15 e 17, `apps-widgets` 410 e 521 s, `apps-widgets-more` 580 e 615, `apps-glass` 284 e 326, `apps-sizes` 428 e 476,
    `apps-sizes-more` 560 e 589 (`prove.md`): uniti, i widget arrivavano a un minuto dai 20 di `LIMIT`, e gli esiti delle
    due metà sono quelli di prima. Con Android 15 e 17 gli esiti sono gli stessi. Il 25 dicembre due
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
  - `readme-search-en` e `readme-search-it`, `readme-house-en` e `readme-house-it`, `readme-home-en` e `readme-home-it`,
    anche loro solo col loro nome: le foto della pagina su GitHub (`rilascio.md`), un gruppo per lingua. Si lanciano tutti e
    sei in una corsa, con Android 17, e `.claude/compiti/readme-photos.py` le taglia da lì. Il telefono è alle 09:41 di
    lunedì 28 dicembre 2026, con la batteria piena e senza le app dell'emulatore che non vanno nelle foto (`PAGE_GONE`);
    quello che la ricerca trova è inventato, con le frasi di ogni lingua, in `PAGE_SAYS`. `page-search-en` e `page-search-it`
    (sotto Chiaro sei ricerche lettera per lettera, dal campo vuoto a tutta la ricerca, `readme-search-<lingua>-…`; poi la
    voce, con l'amica come riconoscimento del telefono: il campo col microfono, quello che ascolta e la frase sentita con la
    scheda del timer, `readme-voice-<lingua>-1…3`), `page-house-en` e `page-house-it` (sotto Scuro la plancia della cucina
    con la lampada tenuta e portata al 20%, e chi è fuori: `readme-house-<lingua>`, `readme-people-<lingua>`), `page-home-en`
    e `page-home-it` (la prima Home nei nove temi, `readme-home-<tema>-<lingua>`). Foto fatte e mai giudicate: l'esito dice
    cosa c'è e di quale versione, e le foto si guardano tagliate, nel foglio di `readme-photos.py --sheet`: ognuna accanto
    alla stessa dell'altra lingua, e delle quattro che si muovono (`search-*`, `voice-*`) ogni fotogramma, con sotto il suo
    posto («3 of 17»; il campo vuoto delle ricerche, che torna, c'è una volta sola). Ognuna si scatta
    col cursore spento: se è acceso in ogni sguardo per tutto il tempo che la foto aspetta (20 s; 30 l'ultima di una ricerca,
    4 il campo che ascolta) il controllo è `not seen` («the caret was there in each picture of …»), e allora si rifà solo
    quel job, nella stessa corsa (`gh api -X POST repos/SirioNero/myGlass/actions/jobs/<id>/rerun`): `publish` rifà i
    risultati con tutti e sei, dove una corsa nuova di un gruppo solo li riscriverebbe con lui solo. Il 30 dicembre 2026
    (corsa 52673819048) `readme-search-it` è stato `not seen` su «cuci», e rifatto è passato; con la 17 i gruppi sono durati
    342 e 463 s (`search`), 163 e 181 (`house`), 192 e 154 (`home`).
