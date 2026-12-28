# Stato del lavoro — per il coordinatore che riprende

Riscritto il 28 dicembre 2026, 02:08 UTC. Dice quello che è vero adesso: quando cambia si cambia, e la storia sta in git (quella
fino alla 0.7 è in questo file a e151306c).

## Da dove si riparte

**Il coordinamento è tornato alla prima sessione** (commit firmati `session_01DJSPDvKbqeokE6uhtcXkHa`) il 27 dicembre alle 15:25 UTC;
quella che aveva fatto uscire la 0.6.0 (`session_01SncfSqMVNNtWnfrpkCmHxP`) si era fermata alle 01:27. Un coordinatore alla volta: chi
riprende guarda prima chi ha scritto gli ultimi commit.

L'utente, il 27 dicembre: «Continua il progetto su My glass, dovrebbe mancare poco al rilascio della 0.7 poi parti con la 0.8. Che ci
sia sempre un occhio artistico».

### La 0.7.0

**Pubblicata dall'utente il 27 dicembre alle 19:05 UTC** dal ramo `release/v0.7.0` (d0e5f587), e finita: l'APK controllato con `check-release.sh` (versionCode 700, il
certificato di sempre, nessun permesso oltre a quelli di `apk_guard.txt`, 12,3 MB: sono 7,2 più della 0.6.0, 6,8 di icone delle app da scaricare), l'aggiornamento dalla
versione pubblicata provato (corsa 52158116483, i sette controlli verdi), quello che salva scritto tra i file dei test (`settings/0.7.0.json` e gli altri), il README
nuovo, i controlli dell'elenco (`fix/list-hands`): tutto in `main`.

**Il PIN dello spazio privato** (`space-pin`) è provato anche su un telefono appena acceso: la prima volta Android 15 lo chiede su una pagina sua, Android 17 mai. Con un dito
sulla tastiera del telefono nessuna prova l'ha visto (nell'emulatore i tasti di Android non si vedono nelle foto): l'utente lo sa. Un caso raro è in `difetti.md`.

### La 0.8.0

Il disegno è `compiti/design-0.8.md`, il piano e le domande all'utente `compiti/release-0.8.md`. L'utente, il 27 dicembre alle 17:00 UTC: «Attiva
altri agenti con opus 5.5 Max». Undici squadre (sviluppatore, poi revisore e direttore artistico insieme, poi i ritocchi), poi tre lettori e tre occhi
sull'unione come un'app sola, e un ultimo giro di correzioni in quattro rami (`feature/last-…`).

**`try/v0.8.0-next` è l'unione**, e `versionName` è già 0.8.0: quello che si prova è quello che esce. Ha tutti i rami fin dove sono arrivati, coi conflitti
risolti; a 5f4b05ec la Build è verde e nel banco anche i test (1366). Il coordinatore ha riletto tutto il codice dell'app cambiato dalla 0.7.0. Le ultime cose
entrate: un posto appena permesso (il calendario, dalla riga dei risultati) si aspetta fino a 3 s, o la giornata chiesta finiva sotto a tutto (`patience` in
`search/Groups.kt`); nel benvenuto i nomi delle app sono scritti e «Comincia» si legge intero su ogni schermo, anche coi caratteri più grandi.

Le scelte fatte nelle unioni: la mezza giornata che Aspetto mostra vale solo in Aspetto, il benvenuto ha quella del telefono; l'accento di un tema acceso
dalla foto vince su quello girato (`home/Stands.kt`); una cosa della Home dice le notifiche o cosa suona, mai tutte e due; nell'app amica il lettore da cui si
cerca è `Records` e quello che suona è `Player`; `notices_label` nomina messaggi, pallini, cosa suona; il PIN dello spazio privato si scrive coi tasti di una
tastiera (`write_pin`), come in `main`; quello che sta fra le righe della ricerca lo conta `arrivals` (`Groups.kt`), non il `rowKeys` di `feature/polish-search`;
una cartella chiusa ha sempre il pallino e mai il numero, come le raccolte (direttore artistico). `feature/last-home-menu` non si unisce: nell'unione c'è già
in un altro modo.

**Ancora al lavoro**, alle 02:08: tre direttori artistici sulle foto finali (`eight-final.js`, parte `eyes`), e le ultime corse di chi ha ritoccato il benvenuto e i
menu. Tutti gli altri hanno finito, riletture comprese.

**Le corse intere.**
- Release con Android 15 (52195145381, a e72fcb48): finita, 259 controlli giusti su 261, nessuna app caduta, e nessun numero peggiore di quelli della 0.7.0.
  I due che mancano: `events-themes`, sbagliato in sé e corretto dopo, e `space-hidden`, che Android 15 non può fare.
- Release con Android 17 (52199418196, a 66b5947a): finita, 260 su 263, nessuna app caduta. I tre `not seen`: `search-files-rtl`, sbagliato in sé e corretto dopo
  (con Android 15 ora è verde); `space-pin`, le raccolte tornate un attimo dopo i 20 s che il controllo aspettava (ora 45); `messages-themes`, l'emulatore fermo prima
  delle foto coi caratteri al 200%. Una corsa di prima (52187957976, a d31f0ca7) aveva dato cinque rossi, tutti spiegati e corretti.
- I gruppi con le app vere, Android 17 (52194391477): 21 su 21.
- Le foto del debug (52200950830, a 198dc034): finite, 569. Quelle del README rifatte da lì: cambiavano solo la cucina e la ricerca, e sono nell'unione.
- In corso, sul codice finale (5f4b05ec): tutti i controlli con Android 15 (52206067631, `try/v0.8.0-whole`), i gruppi toccati con Android 17 (52206069856,
  `try/v0.8.0-mend-17`), `messages-seen space-pin` con Android 17 (52206835828, `try/v0.8.0-whole-17`), e le foto del benvenuto (52205910599, `try/v0.8.0-mend-debug`).
- `memory-welcome` è verde (all'utente era stato detto che la 0.8.0 non esce finché non lo è): 27,5 MB sulla scheda grafica col benvenuto aperto, erano 40,
  e il limite è 33.
- L'elenco di F-Droid, richiesto alle 01:39: identico a quello che c'è già.

**Per chiudere**: quelle corse verdi; quello che dicono i tre direttori artistici corretto, e rifatti solo i gruppi toccati; quel commit in `main` con un'unione sola
(quello che si è provato è quello che entra); `release/v0.8.0` da quel commit; Release a mano; il link all'utente.
La prova della Release sull'unione è già riuscita (52188535331, a 3c37333c: stessa chiave, si installa sopra la 0.7.0, un permesso nuovo solo, il calendario;
non pubblica niente). Vicino alla mezzanotte degli emulatori gli impegni finti cambiano giorno a metà delle prove: le corse partono dopo. Quello che i lettori
hanno lasciato per dopo si raccoglie in `compiti/after-0.8.md` quando la 0.8.0 è fuori.

### La 0.9.0

L'utente, il 27 dicembre alle 19:12 UTC: quello che scrive diventa una nota o un impegno. Il piano e la strada consigliata (le note in Home Assistant con Plancia, gli
impegni nell'app calendario) sono in `compiti/release-0.9.md`; il disegno, fatto, in `compiti/design-0.9.md` (mandato all'utente alle 20:46 UTC: quello che ne dice vale più di quello che c'è scritto). Le fondamenta:
la porta di Plancia che scrive (`claude/myglass-note` in quel repository, 319b6f5, da unire dall'utente, perché pubblica una versione; il patto in `docs/notes-pact` qui, 8de34ec1) è finita, riletta e corretta; il giorno e l'ora scritti a parole
(`feature/written-dates`, 37dadb72) sono finiti, riletti e corretti; il disegno ha anche gli stati di una nota («forse scritta» e gli altri). La base è `try/v0.9.0-next` (8715e19a, verde nel banco): l'unione della 0.8.0 più quei due, da riunire con quella finale. Le due squadre delle righe nella ricerca (l'impegno, `feature/new-events`; la nota,
`feature/notes`) sono partite alle 00:18, con un secondo lettore delle date; le macchine di GitHub le usano solo quando la 0.8.0 non ne ha più bisogno (il coordinatore lo dice con un file nella sua cartella di lavoro).

## Come si lavora

- L'utente lavora «in ultracode»: più agenti insieme (strumento Workflow), ogni lavoro riletto da chi non l'ha scritto prima di entrare
  in `main`, e quello che si vede guardato dal direttore artistico. A ogni agente si danno `compiti/comune.md`, il suo compito e quali
  note leggere. Il limite d'uso dell'abbonamento ha già fermato tutto tre volte (il 26 dicembre per più di un giorno): pochi agenti,
  compiti netti, commit e push almeno ogni 10 minuti («salva ogni 10 min il lavoro»).
- Le unioni in `main` le fa il coordinatore, dopo aver riletto il diff, con Build verde. I minuti di Actions non si contano (deciso
  dall'utente il 26 dicembre: il repository è pubblico).
- **Rilasci**: il token della sessione non può creare tag, Release, né cancellare rami (403). Si prepara `release/vX.Y.Z`, si lancia
  Release a mano (`actions/workflows/release.yml/dispatches`), poi l'utente pubblica dal link
  `https://github.com/SirioNero/myGlass/releases/new?tag=vX.Y.Z&target=release%2FvX.Y.Z&title=…`, senza il testo (`&body=…`): la pagina
  nasce vuota, e dopo `myGlass.apk` il workflow ci mette le novità da `docs/releases/vX.Y.Z.md`. Dopo: `bash
  .claude/compiti/check-release.sh vX.Y.Z` (vuole androguard), il ramo in `main`, `published published-photo` su `main`, `saved.sh
  vX.Y.Z` su un ramo suo. `versionCode` = maggiore*10000 + minore*100 + patch.
- La copia locale scarica i rami per nome, senza `ci/*` (foto e APK: 12 GB).
- Foto affiancate: `python3 .claude/compiti/sheet.py uscita.png larghezza-di-ogni-foto foto…` (serve Pillow).
- Un controllo della Preview che trascina deve lasciare il dito dove la regola guarda: è il dito, non il centro dell'app, a dire se
  un'app è fuori dal pannello di una cartella.

## Cosa ha deciso l'utente

- **Il vetro mette in rilievo qualcosa, dove serve**: «I vetri servono per mettere in rilievo qualcosa, dove serve.. no che ogni
  riquadro deve avere un vetro» (25 dicembre), dopo «Ci sono troppi vetri anche dove non servono».
- «Deve essere qualcosa di super migliorativo al livello di prestazioni e design». Priorità: fluidità e movimenti, poi più scelte.
- «L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile». «Attiva anche un subagente che guarda l'estetica di tutta
  l'app». «Che ci sia sempre un occhio artistico».
- «Anche i widget devono essere regolabili selezionando gli angoli o i lati e trascinando la loro dimensione, non regolando dei numeri».
- «myGlass deve avere una perfetta integrazione con app tipo Plancia, Home Assistant, app musicali, in modo che se cerco qualcosa la
  trova, trova la musica, file, contatti. È possibile anche messaggi?».
- «Quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con la ricerca di Mylab)»: tastiera aperta, e
  sullo schermo solo il campo e i risultati. myLab è un'altra sua applicazione, privata: come si comporta lì la ricerca è in
  `focus-mylab.md`. **Di quell'applicazione in questo repository, che è pubblico, non si scrive altro: né dove sta, né di cosa si
  occupa.**
- Gesto verso il basso sulla Home: resta la ricerca. Niente `EXPAND_STATUS_BAR`, non richiederlo.
- **Permessi**: sì a file e contatti (0.3.0), SMS e accesso alle notifiche (24 dicembre), tutti facoltativi e spenti finché non li
  accende; `ACCESS_HIDDEN_PROFILES`, che viene con lo spazio privato chiesto da lui; `INTERNET` solo per i risultati del web chiesti con
  un tocco (26 dicembre: «Sì, procedi»; poi «Togli duck duck go … o semplicemente fai mettere a mano all'utente quale motore di
  ricerca»); `READ_CALENDAR`, solo in lettura, per la ricerca e il widget Agenda (27 dicembre: «Sì fai chiedere permise di del calendario,
  così se cerco un impegno mi propone la scheda»). Nessun altro senza chiedere; mai chiavi nel repository o in chat.
- Sì alla libreria `androidx.media`, per cercare nelle app di musica; sì a lavorare nel repository di Plancia; una modifica sola in
  Xonos (che riconosca myGlass): per altro, chiedere.
- Le icone delle app da scaricare dentro l'APK, ognuna con la sua licenza (26 dicembre).
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono.

## Le altre sue app

- **Plancia** è `SirioNero/Home-Assistant-on-Gearslip` (pacchetto `it.plancia.ha`; non ha un CLAUDE.md): Home Assistant sullo schermo
  dell'auto; sul telefono ha le impostazioni e la porta per myGlass (`docs/SOURCES.md`). **Ogni push sul suo `main` pubblica subito una
  Release**: si lavora su un ramo, e a unire è l'utente. Ha una chiave sua (certificato `18ef3fc3…c836`); myGlass e myCar un'altra
  (`e477a479…cc31`): ognuna controlla pacchetto e certificato dell'altra nel codice. I rami che non sono di myGlass sono di altri
  lavori: non si toccano. Da dire all'utente se capita: una luce chiamata solo «Cancello» o «Garage» si comanda; se è il relè che apre,
  va chiamata «Relè cancello».
- **Xonos** è `SirioNero/MusicAssistantServer-on_Android` (`it.xonos.ma`; ha un CLAUDE.md lungo, che si legge per primo): ha un
  `MediaLibraryService` che sa cercare. Il ramo `claude/myglass-ricerca` (d3ae203) gli fa riconoscere myGlass, e aspetta la parte 4
  della ricerca: si unisce allora, alzando prima la sua versione, dal link `compare/main...claude/myglass-ricerca`. Da chiedergli
  allora: se chiude Xonos o myCar e sale in auto molto più tardi, il menu aspetta che il server si fermi e riparta.
- **myCar** (`SirioNero/MyCar`) si legge soltanto.

## Da chiedere all'utente, quando capita (niente ferma i lavori)

- Tre foto del telefono: la Home, la Home di sera col tema scuro, la pagina Misure dopo un po' d'uso. **I 582 MB di immagini visti con
  la 0.3.0 non sono né spiegati né riprodotti**: ora quella pagina dice dove vanno.
- Com'è andato «Aggiungi a schermata Home» in Vanadium (nell'emulatore, con Cromite, va).
- Quali app di musica usa oltre a Xonos.
- Se i widget di serie rinnovati gli piacciono (`RENEWS` in `widget/Stock.kt`, se no).
- In Plancia l'indirizzo di casa è `https` o `http`? Con `http` la casa nella ricerca resta spenta finché non accende un interruttore
  in Plancia che spiega il rischio.
- Pacchetti di icone; installare gli APK trovati dalla ricerca (`REQUEST_INSTALL_PACKAGES`).
- Una cosa della firma di Plancia, già detta: solo lui la può sistemare. Qui, in un file pubblico, non si scrive quale.

## Per dopo

- `house-on` su Android 17 conta un aggiornamento in più su una macchina lenta. I gruppi `search` (fino a 889 s), `sources-seen` (821 s),
  `house-trust` (728 s), `apps-widgets` e `apps-sizes` passano i 720 s di `ROOM`. La descrizione di `only` in `preview.yml` non nomina i
  gruppi nuovi. `whole_card()` può passare oltre il punto cercato, e `system-colours` resta «not seen».
- Con Android 15 la memoria nativa sale di 11-12 MB subito dopo la prima apertura di Aspetto: la causa si cerca con un dump dell'heap.
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste; altri widget di myGlass, tra cui uno «in riproduzione» e uno per la casa, nello stile di myGlass (passano dalle
  porte della ricerca dentro le app); «Disinstalla» trascinando; ordine delle app da scaricare.
- Rami già uniti o di prova: solo l'utente può cancellarli (facoltativo). Sono tutti quelli che non sono `main`, `release/…` e i rami
  nominati sopra come da unire.
