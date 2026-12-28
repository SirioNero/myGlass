# L'elenco delle app: lo spazio privato e le raccolte

- Lo spazio privato di Android, da Android 15 (`apps/PrivateSpace.kt`, `apps/Space.kt` puro con test, `home/SpaceRows.kt`):
  Android lo fa vedere solo alla Home del telefono che ha `ACCESS_HIDDEN_PROFILES`, e dice che è lui con
  `LauncherApps.getLauncherUserInfo` (tipo `PRIVATE`; nel dubbio è lui). Le sue app non sono in `Apps.all`: le ha
  `Apps.privateSpace`, solo mentre è aperto (sbloccato e non in quiet mode), segnate `secret`. In fondo all'elenco delle app
  c'è un vetro della Home: chiuso è alto 64 dp, col lucchetto, «Spazio privato» e «Sblocca»; aperto ha «Blocca»,
  l'ingranaggio se Android offre la sua pagina (`getPrivateSpaceSettingsIntent`, da Android 16) e le sue app nelle colonne
  dell'elenco (sotto le raccolte in quelle delle raccolte: qui sotto), senza il segno del profilo, che hanno nella A–Z e nella
  ricerca (`icone.md`): lì un lettore dello schermo le dice con lo spazio, come Android («Orologio privato»), nel vetro col nome
  solo. «Sblocca» chiede ad Android di aprirlo
  (`requestQuietModeEnabled`): Android chiede il blocco dello schermo e, se non viene dato, non dice niente; la parola resta
  al 40% finché lo spazio non si apre, o per 2 s dopo che la Home è tornata davanti. Da Android 16, se Android lo nasconde
  da chiuso (`PRIVATE_SPACE_ENTRYPOINT_HIDDEN`, che Impostazioni chiama «Nascondi lo spazio privato») nell'elenco non c'è,
  e il suo nome scritto intero, in italiano o in inglese, trova la riga «Apri lo spazio privato», come in Launcher3; da
  aperto lo stesso nome trova tutte le sue app. Di uno spazio chiuso non si sa niente e non si tocca niente, e anche da
  aperto le sue app non si contano (`opened.json`, quindi mai in «Più usate»), non vanno tra le ultime ricerche (`Reached` non
  ha le loro azioni e conversazioni: `ricerca.md`), una ricerca tenuta in memoria non le tiene (rifà le sue righe, e chiuso lo
  spazio non tornano) e non tiene mai il suo nome scritto intero, toccato o no (`spentOn`), né lo tengono le ultime ricerche, qualunque riga abbia
  toccato (`recentOn`): chi aprisse la ricerca dopo leggerebbe
  il nome di uno spazio nascosto, con la riga che lo apre; non vanno sulla Home (niente «Aggiungi alla
  Home», le loro azioni senza icona e senza poterle portare: `Pins.drafts`), né tra i widget (`Guests.profiles`), né in una
  copia rimessa (`BackupCard.here`, `forTheHome`); nel log non hanno nome, e chiuso lo spazio i loro disegni si buttano. Le
  sue notifiche si trovano solo mentre è aperto, finché Android le porta, come le altre: in memoria, mai in un file.
- Dato il blocco, l'elenco è com'era, con lo spazio dentro (`Unlocking` e `GoesOnWithSpace` in `home/SpaceRows.kt`, il primo con
  test). Android lo chiede sopra la Home, o su una pagina sua (Android 15, la prima volta dopo che si accende il telefono:
  Android 17 mai, provato riavviando gli emulatori), e quella pagina ferma la Home, che chiude l'elenco con qualunque cosa la
  fermi: qui no, se lo spazio è stato chiesto da meno di 15 s, è ancora chiuso e lo schermo è acceso quando la Home si ferma
  (`PowerManager.isInteractive`: fermata dallo schermo che si spegne, chi lo riaccende cerca la Home; spento dopo, quando la
  pagina del blocco l'ha già fermata, conta il minuto). Chi torna col tasto Home, o dopo più di un minuto, ritrova la Home: chi dà il blocco
  torna molto prima, e chi è stato via tanto rispondeva a una chiamata. Il tempo è quello che va avanti anche col telefono
  addormentato (`elapsedRealtime`); una chiamata più corta non si distingue dalla pagina del blocco (`difetti.md`). Chi
  lo chiede, «Sblocca», la sua riga nella A–Z o la ricerca, passa da `Apps.openSpace()`, che segna quando (`spaceAsked`), e
  dietro la pagina di Android restano l'elenco o la ricerca con le sue parole: una domanda che Android non prende non si
  aspetta, e una a cui la Home è già tornata non si aspetta due volte. Con una tastiera attaccata al telefono, dopo il PIN
  Android dà il cursore al campo dell'elenco, e la A–Z prende il posto delle raccolte, finché Indietro non le riporta: si tiene
  così.
  Aperto, il suo vetro cresce sotto il bordo dello schermo: l'elenco, se era in fondo, va giù con lui a ogni passo
  (`requestScrollToItem`, chiesto e mai aspettato), e smette appena un dito lo scorre o l'elenco se ne va. Nella A–Z, mentre la
  sua intestazione si vede, l'elenco la porta in cima, o fin dove arriva, con le sue app sotto (la riga, come quella di un'app,
  manda via la tastiera, che se no starebbe sopra di loro).
- Le raccolte (0.7, `apps/Gatherings.kt` puro con test, `home/Collections.kt`, `home/OpenCollection.kt`, `home/AToZ.kt`):
  scelte in Aspetto (blocco «Elenco delle app», `Settings.collections`, no di partenza: l'elenco è com'era) toccando uno di
  due telefoni disegnati, «Griglia» e «Raccolte» (`ListChoice` in `ui/LookScreen.kt`; TalkBack dice di «Raccolte» anche cosa
  sono, con `collections_detail`; la scheda sotto, che sceglie le colonne della Home, si chiama «Griglia della Home»), le app
  dell'elenco sono in raccolte su vetro, quadrate, due per fila (le colonne
  della Home diviso 2,
  almeno 2), a filo del campo, col nome sotto come i nomi della Home. «Più usate» (le quattro più aperte, da
  `opened.json`: senza aperture non c'è, e non si apre), «Nuove» (installate da chi ha il telefono da meno di 30 giorni, la
  più nuova prima; mai quelle venute col telefono, né myGlass stessa, che da sola era un vetro vuoto), poi per tipo
  (`Gathering`: chiamate e messaggi, social, foto e video, musica, mappe, letture, lavoro, sicurezza, salute, giochi,
  strumenti, altre), dalle risposte agli intent (`Kinds`) e dalle categorie di F-Droid (`fdroid.tsv`, coi nomi inglesi):
  un'app in una sola, la prima della tabella, i giochi prima di tutto, l'app delle Impostazioni negli strumenti. Una raccolta
  di un tipo che avrebbe un'app sola non c'è, e quell'app è in «Altre» (un vetro con un'icona e tre posti vuoti non dice niente
  più del suo nome); «Più usate» e «Nuove» restano anche con una, perché le loro app sono anche nelle altre. Le raccolte vanno
  per aperture, con l'ordine della tabella a parità, e «Altre» per ultima; l'ordine si rifà solo a elenco chiuso, mai mentre
  lo si guarda (subito solo se cambiano le app).
  Dentro, le app più aperte prima. Fino a quattro app sono tutte grandi; con di più le prime tre sono grandi e le quattro
  dopo piccole nell'ultimo posto, in un'immagine sola fatta fuori dal main thread, che apre la raccolta come il vetro
  tenuto premuto. Le grandi sono le immagini dell'elenco (ingrandite dove la raccolta vuole icone più grandi, `ShelfFit`) e
  si toccano e tengono come nell'elenco, col menu sollevato dal loro posto (`griglia.md`). Aperta è il pannello di una
  cartella (`Grid.openedOf`, `Motion.Unfold`) sopra la lastra smerigliata di un menu, e non sopra l'elenco nitido e scuro:
  lo sfondo sfocato come lo vede il vetro, il velo della Home se c'è, e lo scuro del menu (`drawFrost` in
  `home/TileMenu.kt`), che sbiadisce mentre si disegna, senza un'immagine sua né uno shader in più; il vetro cresce dal
  riquadro, anche da dove l'elenco lo taglia, le icone escono dal loro posto e i nomi arrivano da metà strada; il riquadro e il suo nome intanto non ci sono;
  se le file non ci stanno scorre; si chiude con un tocco fuori o con Indietro, e torna nel suo riquadro (il resto è qui
  sotto). Toccato il campo, a campo vuoto c'è l'elenco dalla A alla Z sul vetro dei risultati (righe di 56 dp, lettere
  come intestazioni, lo spazio privato in fondo) con l'indice delle lettere sul bordo: solo quelle che hanno app, più «#»,
  una sì e una no con «•» dove a 16 dp non ci stanno; un dito lì salta di lettera in lettera, con un colpo leggero. Chi lo
  scorre, o tocca l'indice, guarda e non scrive: la tastiera va via col cursore, come nel resto di myGlass, e l'elenco
  dalla A alla Z resta (ha uno stato suo, non il cursore). Scrivendo è la ricerca di sempre. Indietro a campo vuoto riporta
  alle raccolte, anche quando è la tastiera a prenderlo; dalle raccolte chiude l'elenco. Lo spazio privato è in fondo alle
  raccolte, largo come loro, con le sue app sulle stesse x delle icone delle raccolte (`ShelfFit.middle`): due per raccolta,
  quindi il doppio delle colonne di raccolte (4, e 6 con sei colonne della Home), ognuna in un posto largo quanto un'icona
  più lo spazio tra due (`ShelfFit.pitch`), dove ha il suo nome. Con le colonne dell'elenco la seconda e la terza stavano
  14 dp fuori riga (`ShelvesTest`). L'icona è grande come quelle delle raccolte dove quelle sono più piccole che nell'elenco,
  e mai più grande (`ShelfFit.spaced`): con l'icona dell'elenco, su un telefono stretto con tre colonne e le icone più grandi,
  sarebbe più larga del suo posto, e `size` la stringerebbe a un ovale. È la stessa immagine dell'elenco disegnata più piccola, come
  fa una raccolta (`requiredSize` e `graphicsLayer` in `ListedApp`, nessuna immagine nuova), e il suo menu solleva la copia
  dal suo posto e grande così, non grande come sulla Home. `ShelvesTest` guarda che l'icona stia nel suo posto; la foto con le
  icone al 130% è `space-collections-large` (`prove-controlli.md`).
- Mentre una raccolta è aperta (`Opening` e `Scrolled` in `home/OpenCollection.kt`, con test):
  - Due tocchi svelti sono uno. Aprirla dalle icone piccole, o chiuderla toccando fuori, mette altro sotto il dito, e un secondo
    tocco che scende entro 300 ms non fa niente (`Sheet.gaveWay`, che `strayTouches` in `home/Stage.kt` già guarda). Indietro
    non lo segna, e nemmeno l'elenco che se ne va: lì si perderebbe il primo tocco sulla Home.
  - Un dito che va in giù, sul pannello o fuori, non porta via l'elenco (`keepsDrags`, come sulle pagine della ricerca). Appena
    comincia a chiudersi i tocchi sono già dell'elenco, anche dove le sue app stanno ancora tornando al loro posto: i gesti
    del pannello ci sono solo finché è aperta (`wanted`), perché un'app che li rifiuta soltanto se li tiene lo stesso.
  - Chi ha lo schermo letto trova solo lei, e niente del campo e delle raccolte dietro (`BehindCollection` in
    `home/Library.kt`, su un riquadro suo, l'unica cosa che si ricompone). Alle file fuori vista ci arriva perché la raccolta dice
    quanto è scorsa e quanto può (`verticalScrollAxisRange`): con uno `scrollBy` e basta Android non offre di scorrere.
  - Quanto è scorsa si tiene per la raccolta, e non per l'elenco delle sue app: una che si installa o si aggiorna intanto non
    la riporta in cima.
- I vetri dell'elenco (le raccolte, quella che si apre, lo spazio privato) sono `Pane.Shelf` (`glass/Glass.kt`): la lastra di
  una cartella della Home, ma senza il 12% dello sfondo nitido che quella lascia passare. Dietro l'elenco lo sfondo è già tutto
  sfocato, e lì dentro le righe nette della foto erano l'unica cosa nitida. Lo shader è lo stesso.
- Coi pallini delle notifiche un'app li ha nell'elenco (col numero, nell'accento del tema), dalla A alla Z e tra le raccolte (solo
  il pallino: lì le icone sono piccole), e l'ultimo posto di una raccolta ha quello delle sue app. Lo spazio privato chiuso non
  ha icone, e di lui non resta niente nei conti (`DotCounts` tiene solo le icone sullo schermo). Vedi `icone.md`.
