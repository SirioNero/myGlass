# Stato del lavoro — per il coordinatore che riprende

Riscritto il 28 dicembre 2026, 00:35 UTC. Dice quello che è vero adesso: quando cambia si cambia, e la storia sta in git (quella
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

Il disegno è `compiti/design-0.8.md`, il piano e le domande all'utente `compiti/release-0.8.md`. L'utente, alle 17:00 UTC: «Attiva altri agenti
con opus 5.5 Max». Lavorano insieme undici squadre (sviluppatore, poi revisore e direttore artistico insieme, poi i ritocchi), tutte partite da
`release/v0.7.0`: `feature/now-playing`, `feature/welcome`, `feature/live-look`, `feature/dots`, `feature/search-players`, `feature/finish-0.8` e, dal sì al
calendario, `feature/agenda` (`compiti/agenda.md`) e `feature/agenda-widget`, che nasce da `now-playing` e `agenda`; e il secondo giro di rifiniture, nato
dalla candidata della 0.7.0: `feature/polish-search`, `feature/polish-apps`, `feature/polish-menus`. Le macchine di GitHub sono 20 per tutti. In `main` entrano
uno a uno, finiti e riletti, in quest'ordine: finish-0.8, live-look, welcome, now-playing, dots, search-players, agenda, agenda-widget, e per ultimi i
tre `polish-…`. Il coordinatore ha già riletto tutta l'app di `finish-0.8`, `live-look`, `welcome`, `now-playing`, `agenda-widget` e `polish-search`, e di `polish-apps`
tutto fino a b635b7f3; di `dots`, `search-players` e `agenda` chi ascolta, cosa si tiene, cosa esce e le schede: fin lì vanno bene.

**`try/v0.8.0-next` è l'unione** (9e34d4de, e `versionName` è già 0.8.0: quello che si prova è quello che esce): `main` più tutti gli undici rami, `feature/last-app`, `feature/last-checks`, `docs/readme-0.8` e le quattro parti dell'ultimo giro (`feature/last-home`, `-search`, `-page`, `-look`)
fin dove sono arrivati, coi conflitti risolti; compila e i suoi test sono verdi (61a8d835 nel banco, 1356 test). Le scelte fatte nelle unioni: la mezza giornata che Aspetto mostra vale solo in Aspetto, il benvenuto ha quella del telefono; l'accento di un tema acceso
dalla foto vince su quello girato (`home/Stands.kt`); una cosa della Home dice le notifiche o cosa suona, mai tutte e due; nell'app amica il lettore da cui si cerca è `Records` e quello che suona è `Player`; `notices_label` nomina
messaggi, pallini, cosa suona; il PIN dello spazio privato si scrive coi tasti di una tastiera (`write_pin`), come in `main`; quello che sta fra le righe della ricerca lo conta `arrivals` (`Groups.kt`), non il `rowKeys` di
`feature/polish-search`, che faceva lo stesso per le sole proposte; nel controllo `space-pin-letters` ci sono le correzioni di due rami insieme, e il nome che la riga dell'orologio ha davvero («Orologio privato»). Quando un ramo va
avanti si unisce ancora lì (`.claude/note/prove.md`: 52 gruppi, e 11 solo per nome).

**Chi ha finito** (tutto, riletture e ritocchi compresi): in riproduzione, pallini, musica, aspetto dal vivo, rifiniture e colore della foto, `last-app`, `last-page`, `last-look`, `last-search`. **Agli ultimi ritocchi**, già riletti da tutti e
due: gli impegni, il widget Agenda (la frase del permesso che manca al 200%), i tre `polish-…`. **Ancora da rileggere**: il benvenuto, `last-home`, `last-checks`, e `feature/crumbs-0.8`, cinque cose piccole e vere lasciate dai lettori (la sera che finisce dopo
mezzanotte e la memoria di un widget tolto sono già nell'unione; manca il colore di un tramonto). Ogni ramo si unisce lì uno a uno.

**La prima corsa intera con Android 17** (52187957976, a d31f0ca7, prima degli ultimi ritocchi): 239 controlli alle 00:25, cinque rossi, tutti spiegati. Uno era vero: dalla proposta «Cerca anche nelle app di musica» il blocco finiva sotto la barra di Android (`player-offer`; corretto in
217faeb7, e per la riga di una fonte in 6e967c18). Quattro erano il controllo: `agenda-taps` (la colazione finta più corta), `published-settings` e `photo-settings` (un widget cambiato con la 0.8.0 si cerca col suo nome senza la versione), `first-run-ask` (Android 17 chiede una volta in più se
cambiare la Home). `focus-scrolls` non è stato visto: emulatore lento, da riguardare nella corsa che decide.

**`memory-welcome` è verde** (all'utente era stato detto che la 0.8.0 non esce finché non lo è): 27,5 MB sulla scheda grafica col benvenuto aperto, erano 40, e il limite è 33 (corsa 52187857178; una seconda volta nella corsa che decide). La causa: in un processo appena nato il primo fotogramma si
disponeva senza le barre di Android, le tre schede erano più grandi, e ognuna disegnava uno sfondo di quella misura, che restava da parte quando arrivava quello giusto; adesso le barre ci sono dal primo fotogramma. Le due cose da cucire sono cucite in be98b521: in una domanda sopra la Home il testo scorre e i due tasti restano sotto, uno sopra l'altro dove non ci stanno; un permesso dato per una cosa non ne riaccende un'altra
che sullo schermo risultava spenta (`Search.noticesForOthers`, per il widget e per i pallini). Deciso dal direttore artistico: una cartella chiusa ha sempre il pallino e mai il numero, come le raccolte.

**L'ultima lettura** (22:21–22:48, sul codice di be98b521): tre revisori nuovi, uno su quello che esce dal telefono, uno su chi aggiorna dalla 0.7.0 e chi torna indietro, uno su quello che cade o rallenta: **niente da fermare**. Hanno corretto
due parole delle novità e una pagina (`docs/BACKUP.md`), già nell'unione; un quarto ha provato a smentirli, e conferma. Le foto di tutte le schermate a be98b521 sono la corsa 52180434012 (`try/v0.8.0-eyes`): su quelle, o su quelle finali, guarda per l'ultima volta il direttore artistico.

**I pezzi insieme**: tre lettori hanno letto l'unione come un'app sola (niente che blocca), e `feature/last-app` ha corretto le cuciture; `feature/last-checks` finisce i controlli. Tre occhi hanno guardato i pezzi nuovi
uno accanto all'altro (la Home; la ricerca e l'elenco; chi lo usa la prima volta). **L'ultimo giro**, dalle 21:18, corregge quello che hanno trovato, in quattro rami nati dall'unione, ognuno riletto da un revisore e dal
direttore artistico: `feature/last-home`, `feature/last-search`, `feature/last-page` (la pagina Ricerca e le parole), `feature/last-look`. Deciso lì: Oggi e Mese salgono sulla riga dei widget nuovi cambiando solo i due file;
la correzione intera (8 dp sulla lastra invece di 16) sposterebbe anche i widget fatti da chi lo usa, e resta per dopo. La prima corsa intera dell'unione (52168107763, controlli della release, Android 15, a 906c6e5b, su
`try/v0.8.0-whole`) è finita: 253 controlli giusti su 255, coi numeri della 0.7.0, l'aggiornamento dalla versione pubblicata compreso (Home e impostazioni identiche); i due che mancano sono un controllo sbagliato in sé, corretto dopo, e uno che Android 15 non può fare. Le foto
(`try/v0.8.0-seen`, 38dfe7c7) sono verdi e guardate. Quella che decide si rifà alla fine, con Android 15 e 17. Nessun'altra squadra fa corse
intere (`comune.md`).

**Per chiudere**: tutto in `try/v0.8.0-next`; la corsa intera verde (release con Android 15 e 17, debug, e `published published-photo`, l'aggiornamento dalla 0.7.0) e guardata dal direttore artistico (le foto del README ci sono già, fatte
alle 23:23 da corse di prova: si rifanno solo se qualcosa che si vede lì è cambiato); quel commit in `main` (un'unione sola: quello che si è provato è quello che entra); l'elenco di F-Droid rifatto (alle 20:34 era
lo stesso che c'è già, del 26 dicembre: si richiede un'ultima volta prima della Release); `release/v0.8.0` da quel commit; Release a mano; il link all'utente. La prova della Release sull'unione è già riuscita (52188535331, a 3c37333c:
stessa chiave, si installa sopra la 0.7.0, un permesso nuovo solo, il calendario; non pubblica niente). Le corse che decidono partono dopo la mezzanotte UTC degli emulatori: vicino alla mezzanotte gli impegni finti cambiano giorno a metà delle prove.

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
