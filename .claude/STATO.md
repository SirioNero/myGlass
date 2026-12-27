# Stato del lavoro — per il coordinatore che riprende

Riscritto il 27 dicembre 2026, 18:13 UTC. Dice quello che è vero adesso: quando cambia si cambia, e la storia sta in git (quella
fino alla 0.7 è in questo file a e151306c).

## Da dove si riparte

**Il coordinamento è tornato alla prima sessione** (commit firmati `session_01DJSPDvKbqeokE6uhtcXkHa`) il 27 dicembre alle 15:25 UTC;
quella che aveva fatto uscire la 0.6.0 (`session_01SncfSqMVNNtWnfrpkCmHxP`) si era fermata alle 01:27. Un coordinatore alla volta: chi
riprende guarda prima chi ha scritto gli ultimi commit.

L'utente, il 27 dicembre: «Continua il progetto su My glass, dovrebbe mancare poco al rilascio della 0.7 poi parti con la 0.8. Che ci
sia sempre un occhio artistico».

### La 0.7.0

Tutto quello che porta è in `main`: spazio privato, raccolte (spente di partenza), app tenuta premuta, icone vecchie sul loro colore,
icone delle app da scaricare, risultati del web da Wikipedia e motore di ricerca scritto a mano (8073dd23), stanza, persone e contatti
nella ricerca, Binks. Il piano con le parole dell'utente è `compiti/release-0.7.md`, l'ultimo tratto `compiti/release-0.7-fine.md`.
**Plancia 0.1.46** è uscita il 27 dicembre alle 06:33 UTC con quello che serve (porta v2, stanze, persone): è il numero da scrivere al
posto di `PLANCIA_VERSION` nelle note.

Le corse intere di main a 8f415f68: Android 15 tutto verde (194 controlli, `space-hidden` non si può vedere lì); Android 17 due rossi,
guardati: `focus-close` ha premuto Indietro prima che Android fermasse la Home (macchina lentissima: la prova deve aspettare lo stop, il
codice è giusto), e `house-people` ha letto il fotogramma in cui la casa non dice più dove sono le persone e la freccia c'è ancora
(`HousePerson.kt`: la freccia si disegna solo se `position` non è nulla).

**`release/v0.7.0` c'è** (461212b8): `main` a 5c272486, più `fix/notices-again` (la ricerca che si rifà quando tornano le notifiche: provata
col codice vecchio, che le perde, e col nuovo, che no), `fix/house-hands` (barre e tessere della casa, oro delle luci, scheda del web),
`fix/list-hands` (raccolte, spazio privato, distanza del menu, vetri dell'elenco), `fix/last-touches` (i due rossi di Android 17 detti sopra),
e `versionName` 0.7.0. Le corse finali su quel codice: debug (52141533036) e app vere col browser (52141535020) tutte verdi; Android 17
(52141530958) 32 gruppi su 35, e i tre rossi sono capiti: `phone` era il launcher di Android bloccato sull'emulatore (rifatto: verde),
`collections` una prova sbagliata, `space` il PIN detto qui sotto; Android 15 (52141529104) 27 gruppi verdi su 35, nessun rosso, gli altri in coda. La Release a mano di prova
(52141537225) è verde: 0.7.0, versionCode 700, il certificato di sempre, l'APK come `apk_guard.txt`.

**L'utente ha già il link** («Dammi il link per pubblicare la 0.7», 17:22 UTC), col consiglio di aspettare l'ok del coordinatore, promesso per
le 20 di qui (19:00 UTC). Il link porta sul ramo, quindi non cambia: quello che si aggiunge a `release/v0.7.0` esce con lei.

**La candidata è `try/v0.7.0-next`** (cdc8f15b): `release/v0.7.0` più `fix/house-level` (coi caratteri grandi le barre della casa non dicevano la
percentuale: verde con Android 15 e 17, foto guardate), `fix/list-hands` fino in fondo (dopo il PIN l'elenco segue lo spazio privato che si apre, e
resta se Android chiede il PIN su una pagina sua), cdc8f15b (smette di seguirlo appena un dito ha l'elenco, o l'elenco se ne va) e le novità
corrette (`docs/releases/v0.7.0.md`: «chiara o scura come quello che ha intorno»).

Il nodo è `space-pin`. Con lo stesso codice è andata bene due volte (52145010177 con Android 17, 52147257088 con Android 15) e male una (52147254708, Android 17):
la prova scriveva il PIN coi tasti di una tastiera attaccata, che dà il cursore al campo dell'elenco e apre la tastiera sopra lo spazio. `aac97fe3` fa finta
di essere un dito. Lo dicono le corse di `space space-pin collections` sulla candidata: 52149796927 (15) e 52149794527 (17). Rileggono quella
correzione due che non l'hanno scritta (uno prova a romperla). Se non regge, la 0.7.0 esce senza: togliere b425d9cb e cdc8f15b dalla candidata.
Verdi quelle: `release/v0.7.0` va sulla candidata, Build e Release a mano di prova, e si scrive all'utente che ha l'ok, con lo stesso link.

Quello che dicono le riletture: casa, web e notifiche, elenco, raccolte e spazio privato, l'APK, l'occhio del direttore artistico e le novità frase per
frase, niente da fermare (tranne la frase detta sopra, corretta). Il direttore artistico riguarda adesso menu, spazio privato e casa sulle foto ultime.

Dopo l'ok: il README con le foto nuove (`docs/readme-0.7`, f3117a08: guardato dal direttore artistico, scelte sue) e i rami `fix/…` in `main`.
Quando l'utente pubblica: si fermano le Preview in coda (l'APK aspetta una macchina), `check-release.sh v0.7.0` (col venv che ha androguard),
`release/v0.7.0` in `main`, `published published-photo` su `main`, `saved.sh v0.7.0` (chiederà un valore per `collections` ed `engine` in
`Saved.kt`).

### La 0.8.0

Il disegno è `compiti/design-0.8.md`, il piano e le domande all'utente `compiti/release-0.8.md`. L'utente, alle 17:00 UTC: «Attiva altri agenti
con opus 5.5 Max». Lavorano insieme otto squadre (sviluppatore, poi revisore e direttore artistico insieme, poi i ritocchi), tutte partite da
`release/v0.7.0`: `feature/now-playing`, `feature/welcome`, `feature/live-look`, `feature/dots`, `feature/search-players`, `feature/finish-0.8` e, dal sì al
calendario, `feature/agenda` (`compiti/agenda.md`) e, dalle 18:08 UTC, `feature/agenda-widget`, che nasce da `now-playing` e `agenda`. Le
macchine di GitHub sono 20 per tutti: le prove finali della 0.7.0 passano prima. In `main` entrano dopo che la 0.7.0 è uscita, uno a uno, in
quest'ordine: finish-0.8, live-look, welcome, now-playing, dots, search-players, agenda, agenda-widget.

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
