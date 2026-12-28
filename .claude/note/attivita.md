# La copia in un file, e come Android tiene, chiude e rifà myGlass

- "Tutto in un file" (`Backup.kt`, Kotlin puro, con test; `ui/BackupCard.kt`): uno zip con `settings.json`, le foto che
  nomina e `search.json`, riletto tutto o niente (`docs/BACKUP.md`). Un campo nuovo delle impostazioni, della Home o
  delle scelte della ricerca ci va da solo. Il conto delle app aperte non ci va mai: la pagina "Ricerca" lo promette. Né le
  ultime ricerche (`no_backup/recent.json`) né la ricerca tenuta in memoria: di loro va solo quanto tenerle (`Choices.keep`,
  `Choices.recent`), e chi rimette una copia ha le sue ultime ricerche com'erano. Quando Android chiude myGlass la ricerca
  tenuta se ne va con lei, e le ultime restano (`ricerca.md`).
  Un'app è scritta col numero del profilo, che in un altro telefono o per un altro utente è diverso: quelle del profilo
  da cui viene la copia si cercano in quello in cui gira myGlass (`Here`, `Backup.home`), e chi non c'è non lascia buchi.
  `app/src/test/resources/settings/` ha quello che salvavano le versioni pubblicate, scritto dal loro codice con qualcosa
  di ogni cosa: i test lo rileggono intero, anche da una copia. `0.3.0-home.json`, `0.4.0-home.json`, `0.5.0-home.json` e
  `0.6.0-home.json` sono la Home che la Preview fa usare alla versione pubblicata (`published-settings-before.json`): `StockTest` ci prova i
  widget di serie che diventano quelli di adesso, e salta una versione uscita già con questi, che non ha niente da
  rinnovare. Dalla 0.4.0 ci sono anche la copia fatta da quella versione (`copies/`) e quello che leggeva dove il file non
  dice niente (`unsaid/`): un valore di partenza cambiato cambia, aggiornando, quello che nessuno ha toccato. Dopo ogni
  Release si aggiungono i suoi (`prove.md`, "Quando esce una Release").
- Android può tenere aperte due `MainActivity`: quella del tasto Home (task `home`) e quella dell'icona (task
  `standard`: myGlass aperta da un altro launcher, o da "Apri" dopo l'installazione), ognuna col suo `HomeState`.
  Quello che deve valere per tutte e due sta nelle impostazioni (`welcome` e `ready` in `Settings`), mai in una
  delle due.
- «Ho trovato myCar» (`search/Family.kt`) è del processo: la scheda che è fuori la vede anche una `MainActivity` nuova, e
  ognuna ha il suo movimento (`KinCard`). Viene sulla Home tornata davanti (`ON_START`) o quando l'elenco delle app cambia, in vista e col focus, ferma per
  1,2 s senza tocchi (`onUserInteraction` scrive `HomeState.touched`, per ogni `MainActivity`), senza niente aperto, e mai
  nella vita del processo in cui c'è stato il benvenuto (`Family.welcomed`). Le app per cui è già venuta stanno in
  `no_backup/asked.json`, fuori dalle copie: su un altro telefono si chiede di nuovo. Indietro, il tasto Home, «Non ora»,
  un tocco sul velo o un dito che la tira giù la mandano via, e così è chiesta; se la Home si ferma resta lì.
- Il benvenuto c'è, in tutte e due, finché `welcome` è vero (`HomeState.over`: `Screen.Welcome`); `begun` lo accende una
  volta sola, con `ready`, e chi aggiorna o rimette una copia non lo vede (`Backup.over` lascia `welcome` com'è). Lo chiude
  il tasto Home premuto sulla Home (`onNewIntent`, se non `away`); Indietro fa «Comincia» se myGlass è già la Home, se no
  lascia l'app, e la volta dopo il benvenuto c'è ancora. «Usa myGlass come Home» chiede ad Android di essere la Home
  (`Phone.askHome`): con un sì il benvenuto va nella Home, con un no resta com'è. Android rifà la domanda ogni volta; dalla
  seconda c'è «Don't ask again», che conta solo col suo altro tasto, «Set as default» (con «Cancel» chiede ancora). Da lì
  risponde no da sé, senza mostrare niente: nell'emulatore con Android 15 in 230 ms, con PermissionController già aperto.
  Un no entro `ANSWERED_UNASKED` (600 ms) è quello, e il benvenuto apre la pagina delle app Home di Android
  (`ACTION_HOME_SETTINGS`, di PermissionController): scelta lì myGlass, la pagina se ne va da sola e il benvenuto va nella
  Home. Se ne va disegnandosi sopra una Home già scoperta: `Root` lo tiene
  finché lui non dice che la sua scheda è cresciuta (`parting`). La prima volta (`ready` falso in `onCreate`) niente si
  disegna finché la Home in mezzo non è intera, al più `FIRST_HELD` (2 s): resta l'immagine di Android dell'app, e nessun
  fotogramma vuoto viene prima (`holdFirst`).
- Android può chiudere myGlass anche mentre un suo selettore di file è davanti, e rifarla per darle quello che è stato
  scelto. Lo prende solo il tasto che lo ha chiesto, e Compose lo riconosce da dove sta: per questo `MainActivity` si fa
  tenere da Android quale schermata era aperta, quante volte era stato premuto il tasto Home quando si è aperta e la metà
  del giorno che Aspetto mostrava (`HomeState.again`; senza, una foto scelta su «Di notte» andava al tema del giorno), e la
  schermata è detta con una parola che non cambia (`Screen.word`), non con la sua classe, che in
  ogni processo ha un altro numero. Senza, un tema o una copia scelti così si perdevano senza una riga, e di "Tutto in un
  file" restava un file vuoto (visto nell'emulatore, con Android 15 e 17). Quello che era rimasto di una pagina chiusa col
  tasto Home non va a una aperta dopo. Il numero è quello di quando si è aperta (`opens`) e non quello di adesso: il tasto
  Home non chiude il benvenuto a chi ci torna da un'altra app, dove magari cercava la sua copia, e coi due
  numeri diversi la copia scelta dopo si perdeva ancora. Così anche se intanto Android l'ha chiusa: una `MainActivity` rifatta
  da quello che Android teneva nasce lontana dallo schermo (`away`), e il tasto Home che la riporta non è uno premuto sulla
  Home. L'editor non torna: di quello che ci si stava facendo Android non
  ha niente.
- myGlass è nell'elenco delle app e nella ricerca, come le altre. La sua icona (elenco, Home, dock, tocco di un
  widget) non si avvia come un'altra app, che sarebbe una seconda `MainActivity` in un task suo: apre Aspetto nella
  Home dove è stata toccata (`Apps.launch`, `apps/Itself.kt`). Vale nel profilo in cui gira myGlass: in un altro
  profilo è un'altra installazione, con le sue impostazioni, e si apre come le altre app. La prima Home non la mette
  da sola tra le sue app.
