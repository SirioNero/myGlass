# L'elenco delle app: lo spazio privato e le raccolte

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
  tutto, l'app delle Impostazioni negli strumenti. Una raccolta di un tipo che avrebbe un'app sola non c'è, e quell'app è in
  «Altre» (un vetro con un'icona e tre posti vuoti non dice niente più del suo nome); «Più usate» e «Nuove» restano anche con
  una, perché le loro app sono anche nelle altre. Le raccolte vanno per aperture, con l'ordine della tabella a parità, e
  «Altre» per ultima; l'ordine si rifà solo a elenco chiuso, mai mentre lo si guarda (subito solo se cambiano le app).
  Dentro, le app più aperte prima. Fino a quattro app sono tutte grandi; con di più le prime tre sono grandi e le quattro
  dopo piccole nell'ultimo posto, in un'immagine sola fatta fuori dal main thread, che apre la raccolta come il vetro
  tenuto premuto. Le grandi sono le immagini dell'elenco (ingrandite dove la raccolta vuole icone più grandi, `ShelfFit`) e
  si toccano e tengono come nell'elenco, col menu sollevato dal loro posto (`griglia.md`). Aperta è il pannello di una
  cartella (`Grid.openedOf`, `Motion.Unfold`) sopra la lastra smerigliata di un menu, e non sopra l'elenco nitido e scuro:
  lo sfondo sfocato come lo vede il vetro, il velo della Home se c'è, e lo scuro del menu (`drawFrost` in
  `home/TileMenu.kt`), che sbiadisce mentre si disegna, senza un'immagine sua né uno shader in più; il vetro cresce dal riquadro, anche da dove l'elenco
  lo taglia, le icone escono dal loro posto e i nomi arrivano da metà strada; il riquadro e il suo nome intanto non ci sono;
  se le file non ci stanno scorre; si chiude con un tocco fuori o con Indietro, e torna nel suo riquadro. Toccato il campo, a campo vuoto c'è l'elenco dalla A alla Z sul vetro dei risultati (righe di 56 dp, lettere
  come intestazioni, lo spazio privato in fondo) con l'indice delle lettere sul bordo: solo quelle che hanno app, più «#»,
  una sì e una no con «•» dove a 16 dp non ci stanno; un dito lì salta di lettera in lettera, con un colpo leggero. Chi lo
  scorre, o tocca l'indice, guarda e non scrive: la tastiera va via col cursore, come nel resto di myGlass, e l'elenco
  dalla A alla Z resta (ha uno stato suo, non il cursore). Scrivendo è la ricerca di sempre. Indietro a campo vuoto riporta
  alle raccolte, anche quando è la tastiera a prenderlo; dalle raccolte chiude l'elenco. Lo spazio privato è in fondo alle
  raccolte, largo come loro.
