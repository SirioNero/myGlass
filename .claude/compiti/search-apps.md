# Compito: la ricerca dentro le altre app (dopo la 0.4.0, e dopo il focus)

Questo foglio contiene **cinque compiti in fila**: la parte 0, piccola, e quattro rami. Uno sviluppatore alla volta: riceve
tutto quello che sta fuori dalle parti, più la sua parte. Ogni ramo si unisce a `main` prima che cominci il prossimo.

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md` (regole comuni), `CLAUDE.md` (tutto; della ricerca la
voce "Ricerca"), `.claude/agents/sviluppo.md`, per le parti 2 e 4 `docs/SOURCES.md` (il patto con le app che danno risultati)
e, se c'è, `.claude/compiti/estetica.md`.

| Parte | Ramo | Da `origin/main` quando dentro c'è | Cosa porta |
|---|---|---|---|
| 0 | `feature/apk-guard` | subito | il guardiano dei permessi dell'APK |
| 1 | `feature/search-sources` | `feature/focus`, `feature/home-shape`, `feature/pins` | fonti in un punto solo, musica nei file, conversazioni, l'app finta |
| 2 | `feature/search-house` | la parte 1 | Casa (il patto, dal lato di myGlass) |
| 3 | `feature/search-messages` | la parte 2 | SMS e notifiche; sblocca i pallini |
| 4 | `feature/search-players` | la parte 3, e il via del coordinatore | musica dentro le app: per ultima, o mai |

Le parti 2 e 3 non si aspettano: se il coordinatore le scambia, non cambia niente nel loro testo.

- Tuoi, in ogni parte: `search/*`; `ui/SearchScreen.kt`; i testi in `values/` e `values-it/`; i test; `tools/friend/` (l'app
  finta); `.github/preview-release.py` e `.github/workflows/preview.yml` (solo l'app finta e i gruppi nuovi); `CLAUDE.md`; del
  README solo le righe su cosa trova la ricerca e sui permessi (in inglese e in italiano). In più: parte 0
  `.github/release.sh` (solo il confronto) e la lista nuova; parte 2 la riga in `<queries>` e `docs/SOURCES.md`, che deve
  restare vero; parte 3 `READ_SMS`, il servizio e una cartella nuova per l'ascoltatore; parte 4 `gradle/libs.versions.toml`,
  `app/build.gradle.kts` (solo `androidx.media` e il file di R8), `app/proguard-rules.pro`, una riga in `<queries>`.
- Non tuoi: `home/*` (i movimenti della ricerca sono del focus), `apps/*`, `glass/*`, `guest/*`, `widget/*`, `ui/Kit.kt` e
  l'aspetto dei controlli, `Settings.kt` (le scelte della ricerca stanno in `search.json` e in un file nuovo in `no_backup/`),
  la versione.
- **`comune.md` dice "niente dipendenze nuove e niente permessi nuovi". L'utente ha approvato queste eccezioni, e solo queste**:
  `READ_SMS` e l'accesso alle notifiche (un servizio nel manifest), nella parte 3; la libreria `androidx.media`, nella parte 4.
  Le righe in `<queries>` non sono permessi. Per qualsiasi altra cosa: fermati e scrivilo.
- Cosa cambia sotto di te, dai rami che entrano in `main` prima:
  - `feature/focus`: come si apre la ricerca, `home/Library.kt`, forse i pannelli di `Results.kt`. Parti da quello che trovi.
  - `feature/home-shape`: le colonne non sono più `COLS` (`SearchResults(searching, typed, apps, cols, …)`).
  - `feature/pins`: `.PinActivity` nel manifest; `AppEntry.info` può essere nullo; le scorciatoie fissate tra le app.
  - `perf/memory`: `.github/preview-release.py`, `preview.sh`, `preview.yml`.
  - `feature/clean-look`, parte 2, lavora sull'aspetto di `search/Results.kt` e `ui/SearchScreen.kt`: non insieme a te. Unisci
    `origin/main` spesso.

## Perché

L'utente il 24 dicembre: "myGlass deve avere una perfetta integrazione con app tipo Plancia, Home Assistant, app musicali, in
modo che se cerco qualcosa la trova, trova la musica, file, contatti. È possibile anche messaggi?". Ha approvato le eccezioni
scritte sopra, facoltative e spente finché non le accende lui.

Oggi la ricerca trova app, azioni, pagine, conti, contatti, file, app da scaricare, e promette che quello che si scrive esce dal
telefono solo aprendo un risultato, con un tocco. **Quella promessa resta intera**: niente di quello che si scrive va a un'altra
app senza un tocco.

Due critici hanno letto la prima stesura di questo compito e ci hanno trovato 44 buchi. Le regole qui sotto li chiudono: dove
ti sembrano strette, il motivo è lì. Niente di quello che segue è stato visto su un telefono.

## Per tutte le parti: le regole

1. **Niente all'apertura.** "Quando la ricerca si apre" nel codice non esiste: c'è `warm`, 300 ms dopo ogni apertura
   dell'elenco delle app, anche tirato su solo per toccare un'icona (`search/Searching.kt` r. 127-140), e c'è `begin`, alla
   prima lettera (`search/Results.kt` r. 110). **Mai agganciare a `warm` qualcosa che legge messaggi o sveglia un'altra app.**
2. **L'ordine dei gruppi**, fisso: Conti, App, Dentro le app, **Conversazioni**, Impostazioni (stesso fotogramma: `Search.now`);
   poi Contatti, **Casa**, **Musica**, **SMS**, **Tra le notifiche**, File, Da scaricare, Web, Store; in fondo le proposte, e
   dopo la parte 4 la riga "Cerca … in". Ogni parte aggiunge i suoi gruppi a quel posto. I nomi dei gruppi finiscono in
   `search.json`: quelli che ci sono non si toccano, e i nuovi, una volta scelti, non si cambiano.
3. **Quello che arriva dopo va in fondo**, sotto tutto, anche sotto le proposte, nell'ordine in cui arriva. Niente di quello
   che è sullo schermo si sposta, e non c'è nessuna riga d'attesa che poi sparisce. Regola pura, con test.
4. **Il tasto Vai** (`firstOf`, in `Groups.kt`) apre la prima riga di tutte o niente: se la prima è di quelle qui sotto nessuna è
   evidenziata, e Vai abbassa la tastiera e basta, senza andare a quella dopo. Non sceglie mai: una riga che suona (anche una
   canzone tra i file), una riga che comanda la casa, un messaggio trovato solo da una parola del suo testo, una riga delle
   notifiche che non ha la scorciatoia della conversazione. Regola pura, con test.
5. **Spento se non è scritto.** Oggi un gruppo non scritto in `search.json` vale acceso, tranne File e Contatti
   (`Choices.kt` r. 16), e `Sources.allowed` ha un `else -> true` (`Sources.kt` r. 41-45). Da adesso: acceso senza essere
   scritto solo chi è in una lista chiusa (i gruppi di oggi; Conversazioni, che non chiede niente; Musica, che segue i File);
   ogni altro gruppo, anche uno che questa versione non conosce, è spento. `allowed` diventa un `when` senza `else`. Test: una
   chiave mancante o sconosciuta non accende mai niente, anche in un file di una versione più vecchia o più nuova.
6. **Spegnere una fonte butta il suo elenco, e le sue righe spariscono subito.** Oggi no (`Sources.kt` r. 53-63).
7. **Quello che viene da un'altra app** è testo: `toString()`, una riga, tagliato. Il nome dell'app mostrato è sempre
   l'etichetta del pacchetto. Un'immagine di un'altra app non si decodifica né si disegna mai sul thread principale, e si
   riduce sempre alla misura della riga. Un'eccezione dentro qualcosa di un'altra app non arriva mai alla Home.
8. **Nel log** mai quello che si scrive, un mittente, un testo, il nome di una cosa di casa, un titolo: di un errore si scrive
   la classe e basta. `part` oggi scrive l'eccezione intera (`Search.kt` r. 105): correggilo nella parte 1.
9. **Le proposte in fondo ai risultati**: al massimo due per volta. Prima Casa, se c'è Plancia (non chiede niente ad Android),
   poi SMS, poi notifiche. "Non proporlo più" come le altre.
10. **Sezioni brevi**: SMS e Tra le notifiche mostrano al più due righe finché ci sono altri gruppi.

### Com'è venuta la parte 1 (in `main` dal 26 dicembre): da sapere prima di aggiungere una fonte

I passi per farne una sono in `CLAUDE.md`, voce "Ricerca" («Quello che c'è da sapere di una fonte sta in un punto solo»). In più:

- `Asking` ha tre casi: nessuno, una finestra di Android, una sua pagina. Un sì chiesto a un'altra app, come Plancia, è un caso nuovo, col
  suo testo in `Sources.asks`. L'ordine delle proposte, e che siano due al più, stanno in `OFFERED` e `OFFERS` (`Groups.kt`).
- Una risposta ha 150 ms, o 500 se una fonte accesa non ha ancora letto (`Memory.there`, `Search.hasRead`); poi va sotto tutto. Chi parla con
  un'altra app tiene pronto il suo elenco, o finirà spesso in fondo. Quante righe si vedono di un gruppo lo dice `few`: le due al più di SMS
  e notifiche vanno lì.
- Chi legge all'avvio aspetta `choices.known()`; `turn(false)` butta tutto. Il testo di un'altra app passa da `told()`, le iniziali da
  `Initials(name, mark)`, e un'immagine di una scorciatoia si chiede solo dopo `pictureBy`.
- Chi ha scritto si trova già in "Conversazioni": perché non ci sia due volte, un messaggio trovato si riconosce dalla sua app e dal
  `LocusId` (`Shortcut.locus`), o dalla scorciatoia.
- Nella Preview: `quiet-log` resta l'ultimo controllo del gruppo `sources`, e ogni parola nuova scritta nei controlli, o trovata, si aggiunge
  al suo elenco `secret`. L'amica fa quello che le dice `friend_says(like)`, e quello che pubblica in ogni caso sta in `FRIEND_TELLS`; la riga
  del web si cerca con `on_web(parola)`. Le foto stanno in `sources-seen` (`SOURCES_ON` sono gli aspetti), i controlli in `sources`, che ne
  ha già da 5 a 7 minuti e mezzo: per le parti 2 e 3 c'è un gruppo loro. Un nome dato a due cose dello script ferma la corsa.

## Parte 0 — il guardiano dell'APK (`feature/apk-guard`)

Oggi "mai `INTERNET`, nessun permesso senza chiedere" lo guarda una persona: `.github/release.sh` controlla pacchetto,
versione, firma e che l'APK non sia debuggable (r. 44-59), non i permessi; `.claude/compiti/apk.py` li stampa a mano, dopo.

1. Un file nel repository con i permessi (`uses-permission`) e i componenti esportati dell'APK della release, uno per riga,
   ognuno col suo perché. Lo scrivi leggendo l'APK vero: quello che aggiungono le librerie va dentro anche lui.
2. Un confronto, in un punto solo, tra quel file e l'APK firmato: **rosso** se c'è `android.permission.INTERNET`, qualsiasi
   cosa in più, o qualcosa in meno. Lo chiamano sia `.github/release.sh` sia la Preview della release (controllo `install`).
3. Prova che morde: su un commit del tuo ramo aggiungi un permesso innocuo (`android.permission.VIBRATE`, **non** `INTERNET`),
   lancia la Preview con `only: start`, guarda il rosso, togli il commit dopo. Scrivi i numeri delle due corse.
4. `CLAUDE.md`: la lista cambia solo con un commit che dice perché.

In `release.sh` aggiungi solo il confronto: è il file dei rilasci, il coordinatore lo rilegge.

## Parte 1 — fonti, musica nei file, conversazioni (`feature/search-sources`)

Nessun permesso e nessuna libreria.

### Cosa dice Android (letto nei sorgenti di GrapheneOS 17; non visto su un telefono)

- **Scorciatoie.** `everyAction` chiede le scorciatoie del manifest e quelle dinamiche (`Search.kt` r. 244-258). Le
  conversazioni che Android tiene da parte per una notifica vengono solo con `FLAG_MATCH_CACHED`. A una Home la scorciatoia
  arriva senza persone, senza intent e senza icona; `isLongLived()` è nascosto; restano `getLocusId()`, `isCached()`,
  `getCategories()`. Signal, Telegram e Messaggi mettono un `LocusId` alle loro conversazioni.
- **La foto** si chiede con `getShortcutIconDrawable`. Per una scorciatoia con l'icona data per indirizzo quella chiamata
  decodifica l'immagine intera nel processo della Home, senza limiti (`LauncherApps.java` r. 1788-1839 nei sorgenti di Android
  17): qualunque app può pubblicarne una. Se esista un modo pubblico di limitarla: non verificato.
- **Musica.** `MediaStore.Audio.Media` ha `IS_MUSIC`; oggi `Files.kt` legge da `MediaStore.Files`. Che con l'accesso a tutti i
  file le righe di `Audio.Media` si leggano: non verificato. `loadThumbnail` lancia un'eccezione quando la copertina non c'è.

### Cosa deve vedere e poter fare

1. **Le fonti, in un punto solo.** Oggi `Sources.turn` manda ogni gruppo che non è Contatti alla pagina dei file, e `allowed`
   è un `when` su due gruppi. Per ogni fonte, in un punto: se Android la permette, come si chiede (finestra, pagina di
   Android, un'altra app, niente), come si rilegge, come si butta. Aggiungerne una non deve toccare dieci file. Dentro: le
   regole 5 e 6, e la 8.
2. **Vai** (regola 4), per quello che c'è in questa parte: le canzoni.
3. **Musica nei file.** **Verifica per prima cosa** se `MediaStore.Audio.Media` si legge con l'accesso a tutti i file:
   - se sì: sono canzoni le righe con `IS_MUSIC`, unite ai file per `_id`;
   - se no: per cartella. `Music/` sì; `Recordings/`, `Ringtones/`, `Notifications/`, `Alarms/` e le cartelle delle chat no.
   Scrivi nel resoconto cosa hai trovato. Un gruppo "Musica": copertina (o la nota), titolo, "Artista · Album" senza
   `<unknown>`. Si trova per titolo, artista, album e nome del file, con le regole degli elenchi lunghi. Un tocco: nel lettore,
   come un file; tenuta premuta: la cartella; Vai mai. Una canzone non compare anche tra i File; un vocale resta tra i File.
   Finché nessuno tocca il suo interruttore, "Musica" è accesa se lo sono i File.
4. **Conversazioni.** Si chiede anche `FLAG_MATCH_CACHED`. È una conversazione la scorciatoia che ha un `LocusId`, o è tenuta
   da parte (`isCached`), o ha la categoria `android.shortcut.conversation`: regola pura. Vanno nel gruppo "Conversazioni",
   subito dopo "Dentro le app" e nello stesso fotogramma, e non più in "Dentro le app"; la stessa chat pubblicata due volte
   (Telegram lo fa) è una riga. Foto, nome, app; un tocco e Vai la aprono con `startShortcut`. Accese da subito, con un
   interruttore. Le foto: una alla volta, fuori dal thread principale, dentro `runCatching`, ridotte alla misura della riga e
   l'originale buttato; tenute in poche, come `faces` in `People.kt`.
5. **L'app finta nasce qui**, `tools/friend/`: un progetto Gradle suo (il suo `settings.gradle.kts`), compilato con
   `./gradlew -p tools/friend` e col catalogo di versioni della radice (`from(files("../../gradle/libs.versions.toml"))`):
   **nessuna copia del wrapper**, nessun file binario in più. Senza R8. Per ora: un'activity, una conversazione pubblicata come
   scorciatoia con `LocusId`, la stessa pubblicata due volte, e una con un'icona enorme data per indirizzo. La Preview, nel job
   `build` e solo con `variant: release`, la compila e la firma lì **con la stessa chiave usa e getta di myGlass**: è
   "l'amica". Va agli emulatori col suo SHA-256, come `published.apk`. Le parti dopo le aggiungono il loro pezzo.
6. **La pagina "Ricerca"**: gli interruttori di Musica e Conversazioni, nell'ordine dei risultati, con cosa trovano.

### Prove

Test puri: regole 3, 4, 5 e 6; canzoni (anche senza tag); cosa è una conversazione, e i doppioni. `SearchSpeedTest`: 20.000
file di cui 5.000 canzoni sotto 100 ms a lettera. Preview della release, gruppo nuovo `sources`: `music-files` (un file audio
coi tag, scritto dallo script, si trova per artista e si apre; una registrazione resta tra i File; Vai su una parola che trova
solo la canzone non la fa partire), `chats` (la conversazione dell'amica sta in "Conversazioni" e non in "Dentro le app", una
volta sola; Vai la apre; con l'icona enorme myGlass è ancora lo stesso processo), `sources-off` (spenta dalla pagina, le righe
spariscono subito), `quiet-log` (nel log di myGlass nessuna delle parole scritte, né un titolo). Allarga `search-themes` con le
foto dei gruppi nuovi, e `look-copy`: una copia con un gruppo che questa versione non conosce non accende niente.

## Parte 2 — Casa (`feature/search-house`)

**Dalla parte di Plancia è fatto** (`feature/myglass-door`, cb0af54; note in `.claude/STATO.md`). Quattro cose uscite
scrivendola, che il patto (`docs/SOURCES.md`) non dice ancora e che questa parte ci scrive:

1. Con la fonte pronta (`ready`) e `count` = 0 si chiede `refresh` una volta, coi tempi d'attesa già scritti: se no un elenco
   vuoto non lo riempie mai nessuno.
2. «Non si comanda da qui» arriva in `value` anche quando c'è uno `state`: si mostrano tutti e due.
3. Un aspirapolvere in pausa dà `paused`, come un lettore: le parole le mette myGlass, secondo il tipo.
4. L'allarme e la serratura in movimento danno oggi lo stato scritto in inglese da Home Assistant. Qui si aggiungono al patto i
   loro codici (almeno: allarme spento, inserito, in inserimento, scattato; serratura che si apre, che si chiude, bloccata), con
   le parole nelle due lingue; poi il coordinatore fa aggiungere la stessa riga a Plancia, prima di unirla.

Le due app si provano insieme nell'emulatore prima di pubblicare Plancia: l'app finta di `tools/friend/` fa la fonte, e una
corsa a parte usa il codice della porta vera.

Costruisci il lato di myGlass di `docs/SOURCES.md`. Dall'altra parte c'è Plancia, che ha un compito suo: se qualcosa del patto
non regge alla prova, **prima di cambiarlo scrivilo al coordinatore**.

### Cosa dice Android (letto nei sorgenti di Android 17; non visto su un telefono)

- Un `<queries><intent>` con un'azione rende visibile anche un provider che la dichiara; si trovano con
  `queryIntentContentProviders`.
- Si chiamano con `contentResolver.acquireUnstableContentProviderClient(authority)`: con quello normale, se l'altra app cade
  Android chiude anche myGlass. Una chiamata a un provider non si può interrompere: chi non aspetta più smette di ascoltare, e
  il thread resta occupato finché l'altra app non risponde.
- Plancia: pacchetto `it.plancia.ha`, certificato `18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836` (letto
  dai due APK della sua Release v0.1.20). Quella di oggi non ha la porta. Risponde solo alla myGlass firmata con la chiave
  vera: mai alla `.dev`, mai a quella della Preview.

### Cosa deve vedere e poter fare

1. **Chi è fidato** (regola pura): una fonte firmata col certificato di myGlass stessa, o nella lista con pacchetto e impronta
   (una riga: Plancia). La lista è **codice**: mai in `search.json`, in un tema o in una copia. **Nella build `.dev` la regola
   del certificato uguale non vale** (quella chiave è di tutti): si decide dal nome del proprio pacchetto, non da
   `BuildConfig.DEBUG`. Un'altra app non viene né proposta né chiamata. Preso il client, ricontrolla che l'authority sia
   ancora di quel pacchetto (`resolveContentProvider`).
2. **Quando si chiede.** Alla prima lettera, e solo se Casa è accesa e myGlass non ha un elenco di meno di 10 minuti: `hello`,
   poi l'elenco. Nessuno li aspetta: né Vai né le proposte. Se arrivano dopo quello che è già sullo schermo, la sezione va in
   fondo (regola 3). Dopo 5 secondi senza risposta la pagina dice "Plancia non risponde"; un elenco che arriva più tardi si
   tiene lo stesso. L'elenco sta in memoria fino a 10 minuti dopo l'ultima ricerca che l'ha usato, mai su disco, e si rilegge
   solo se `stamp` del saluto è cambiato. Letto, è una fonte lenta di casa nostra: ci cerchi con le nostre regole su nome,
   stanza e parole in più.
3. **`refresh`** solo quando righe di casa sono sullo schermo con uno stato più vecchio di 30 secondi; mai più di una volta
   ogni 30 secondi; dopo un fallimento si aspetta 30 secondi, poi 5 minuti, poi un'ora. **Mai** perché l'elenco è vuoto o
   vecchio. Poi `hello`, e se `stamp` è cambiato si rilegge: le righe si aggiornano **sul posto**, senza riordinare finché la
   sezione è sullo schermo.
4. **La riga**: il segno del tipo (disegni nostri, pochi), il nome, "Stanza · stato". Lo stato ha un testo **per ogni coppia
   tipo e stato**, così in italiano si accorda ("Luce cucina · Spenta", "Tapparella · Chiusa"); i numeri vengono da `number` e
   `unit` e si scrivono come li scrive il telefono ("21,5 °C"); `value` com'è, per il resto. Sotto il titolo, quando serve:
   l'ora a cui valeva lo stato, perché non si aggiorna, e "ne guardo 2.000 su …" se `count` è più grande.
5. **Il tasto**, a destra, con la parola del verbo. C'è solo per i tipi e i verbi della tabella del patto, **qualunque cosa
   dica la fonte**: mai per `door`, `gate`, `garage`, `lock`, `alarm`, `sensor`, `other`, né per quello che non conosciamo. Per
   `switch`, `climate`, `scene`, `script`, `button` **due tocchi**: il primo cambia la parola in "Conferma", e solo un secondo
   tocco entro 3 secondi comanda. Un tasto che ha cambiato parola da meno di mezzo secondo non fa niente. Regole pure.
6. **Un tocco che comanda**: `act` col verbo che era scritto quando il dito è sceso. La riga dice che sta facendo, poi il nuovo
   stato o la frase dell'esito. Mai "fatto" per `sent`. Fino a tre tocchi aspettano il loro turno; il quarto dice "Un momento".
   Un `act` può partire mentre un `refresh` è in corso. Le frasi: `sent` "Inviato, nessuna conferma"; `unavailable` "Non
   disponibile"; `not_allowed` "Non da qui"; `changed` "È cambiata: riprova" (e si rilegge l'elenco); `busy` "Un momento";
   `no_network` "Nessuna rete per la casa"; `no_answer` "Casa non risponde"; `refused` "Plancia deve ricollegarsi a Home
   Assistant"; nessuna risposta dalla fonte "Plancia non risponde"; un esito sconosciuto "Non riuscito". Il resto della riga
   apre la fonte solo se `opens` è 1; se no non è un tasto.
7. **Accendere.** Spenta finché non la accende, dalla pagina o dalla proposta in fondo. Accenderla scrive una **concessione** in
   un file in `no_backup/` (pacchetto e impronta del certificato); in `search.json` resta solo la scelta. Se l'app sparisce o
   cambia firma, la concessione si cancella. Da una copia la scelta torna e la concessione no: Casa è spenta, e la pagina dice
   "Era accesa nella copia: riaccendila qui". Se la fonte risponde `off` o `not_set_up` si apre la sua activity dell'elenco
   delle app, come la pagina di Android per i file; tornando si guarda di nuovo, e l'elenco che myGlass aveva si butta.
8. **Nella pagina "Ricerca"**: "Casa" compare solo se una fonte fidata è installata. Se un pacchetto della lista c'è, con la
   firma giusta, ma non offre la fonte: una riga spenta, "Casa: aggiorna Plancia". Se la fonte lancia `SecurityException`:
   niente tra risultati e proposte, e la riga "Plancia non accetta questa myGlass". Se le versioni non si parlano: quale delle
   due app aggiornare.
9. **Thread**: per ogni fonte due thread suoi, uno per leggere e uno per comandare, non quelli di `Dispatchers.IO`: una
   chiamata ferma tiene il suo thread e basta. myGlass non cade mai per una fonte.
10. **Mai da un file**: scrivi in `CLAUDE.md` che un'azione di casa non arriva mai da un tema, da un widget o da una copia.
11. **L'app finta** cresce: una porta secondo il patto, con una luce che si accende, un cancello che offre un verbo e non deve
    avere il tasto, una presa (due tocchi), un sensore con numero e unità, una cosa che risponde `sent`; e i casi cattivi, da
    scegliere dallo script: non risponde mai, lancia un'eccezione, muore durante una chiamata, tremila righe, testi da un
    megabyte. Scrive nel log quante chiamate riceve. In più due build di debug con un'altra chiave: "l'estranea" (un altro
    nome di pacchetto) e "l'impostora" (pacchetto `it.plancia.ha`).

### Prove

Test puri: chi è fidato (anche nella `.dev`); righe oltre i limiti; quale tasto e quanti tocchi per ogni tipo; il mezzo
secondo; la fila dei tre tocchi; la frase di **ogni** esito della tabella; quando si aggiorna e quanto si aspetta dopo un
fallimento; la concessione che una copia non porta. `SearchSpeedTest`: 2.000 cose di casa sotto 25 ms. Preview della release,
gruppo nuovo `house`, **nell'emulatore tre esiti soli** (fatto, inviato, non risponde): `house-on` (proposta per prima; accesa
passando dall'amica e tornando; trovata per nome e per stanza), `house-act` (il tasto accende e la riga lo dice; il cancello
non ha tasto; la presa chiede il secondo tocco; Vai non comanda; "Inviato, nessuna conferma"; l'amica che non risponde e quella
che muore durante una chiamata: la frase giusta, e myGlass è lo stesso processo), `house-strangers` (estranea e impostora: né
proposte né chiamate, lo dice il loro log; `adb shell content call` alla porta dell'amica è rifiutato), `house-real` (la
Plancia pubblicata, scaricata nel job `build` dall'ultima Release del suo repository e **non** rifirmata, accanto alla myGlass
della Preview, che ha il nome giusto e la firma sbagliata: finché non ha la porta c'è la riga "Casa: aggiorna Plancia" e
nessuna chiamata; quando l'avrà, la porta rifiuta, "Casa" non dà righe, e `adb shell content call` è rifiutato; se il download
non riesce: `not seen`), `house-copy` (una copia fatta con Casa accesa, rimessa: Casa è spenta e la pagina lo dice),
`quiet-log`. Guarda in `timings.txt` che il gruppo stia nei 12 minuti; se no, due gruppi. Anche con `inputs[api]=37.0`.

## Parte 3 — SMS e notifiche (`feature/search-messages`)

### Cosa dice Android (letto nei sorgenti di GrapheneOS 17, dove non è scritto altro; non visto su un telefono)

- **SMS.** `READ_SMS` si chiede a runtime; Android chiede per gruppo, e la finestra dice "inviare e visualizzare SMS". Chi non
  è l'app degli SMS legge una vista coi soli ricevuti e inviati, e la query è controllata: `LIMIT` nel `sortOrder` o nella
  selezione fa tornare un cursore nullo su Android 17. Quindi: nessuna selezione, `date DESC`, e si leggono le prime righe. Un
  SMS riconosciuto come codice non c'è per tre ore. Colonne: `_id`, `thread_id`, `address`, `date`, `type`, `body`. RCS e
  testo degli MMS non ci sono.
- **L'ascoltatore.** Un `NotificationListenerService` con
  `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` e l'azione
  `android.service.notification.NotificationListenerService`; col meta-data
  `android.service.notification.disabled_filter_types` = `ongoing` Android non gli manda quelle in corso. L'accesso si dà nella
  pagina di Android (`Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS`) e si legge con
  `NotificationManager.isNotificationListenerAccessGranted`. `requestUnbind()` e `requestRebind(componente)` lo spengono e lo
  riaccendono senza toccare l'accesso.
- **Le chiamate arrivano sul thread principale.** `getActiveNotifications()` e `getActiveNotifications(chiavi)` portano ogni
  notifica intera, immagini comprese: la versione leggera è nascosta. Android chiama `onListenerDisconnected` anche da
  `onDestroy`.
- **Una notifica fatta male.** Fuori dal sistema, leggere un campo che ha dentro una classe che myGlass non ha rilancia
  `BadParcelableException`; il servizio di Android ripara solo `IllegalArgumentException`. Senza un riparo nostro la Home cade,
  Android la riavvia e ricollega l'ascoltatore, la notifica è ancora lì, e cade di nuovo.
- **Aprire.** Una conversazione la dice `Ranking.isConversation()`, e `getConversationShortcutInfo()` dà la sua scorciatoia.
  Per mandare il `contentIntent` da un'app in vista si deve dire ad Android che può aprire una schermata, e **dipende dalla
  versione**: da Android 16 `setPendingIntentBackgroundActivityStartMode(MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE)`; su
  14 e 15 `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` (il 14 lancia un'eccezione per un valore che non conosce); su 13 il metodo
  non c'è. myGlass accetta Android 13 (`minSdk` 33) e lint non ferma la build.
- **La Home predefinita** riceve intere anche le notifiche coi codici; Android lo guarda quando il servizio si collega.
- **Impostazioni con limitazioni.** `READ_SMS` e l'accesso alle notifiche sono protetti per un'app arrivata da un file, e lo
  restano dopo gli aggiornamenti. myGlass non può sapere se è limitata. Lo stato sta in un app-op
  (`ACCESS_RESTRICTED_SETTINGS`); che `adb shell appops set <pacchetto> ACCESS_RESTRICTED_SETTINGS deny` metta l'app in quello
  stato nell'emulatore: non verificato.
- In myCar c'è un ascoltatore già fatto (`notify/MyCarNotificationListener.kt`), se il clone è nella sessione: sola lettura.

### Cosa deve vedere e poter fare

1. **SMS.** Spenti finché non li accende, dalla pagina o dalla proposta in fondo; allora la finestra di Android. Si leggono
   **alla terza lettera**, fuori dal thread principale, i 10.000 più recenti; 60 secondi dopo la fine della ricerca se ne
   vanno, e subito se si spengono. Si cerca da tre lettere nel testo e nel mittente: ogni parola scritta deve cominciare una
   parola, nessun errore perdonato, le parolette non contano; i più recenti prima. La riga: chi (il nome dai contatti, se sono
   accesi; due numeri sono lo stesso se, normalizzati, sono uguali per intero o nelle ultime nove cifre: regola pura), il
   pezzo di testo intorno alla prima parola trovata, la data. Un tocco: `People.write(numero)`, cioè la conversazione. Vai solo
   se è stato trovato dal mittente. **Non promettere tempi**: misura sul telefono, con una riga nel log che ha solo il tempo.
2. **L'ascoltatore non lancia mai.** Sul thread principale passa solo l'oggetto a un thread suo. Lì ogni notifica si legge
   dentro un suo `try/catch` di qualsiasi eccezione: quella notifica non conta, e nel log va la classe. Tiene **solo**: chiave,
   pacchetto, profilo, ora, se è un messaggio, id della scorciatoia. **Mai testi, mai immagini, mai la notifica intera.** La
   prima lettura, quando si collega, fuori dal thread principale. Solo le notifiche dei profili di cui myGlass mostra le app.
   Al più 200 chiavi.
3. **Tra le notifiche.** È un messaggio la notifica che è una conversazione, o ha la categoria messaggio, o lo stile messaggi,
   e **non** è un riassunto di gruppo: regola pura. **Verifica per prima cosa** che `getActiveNotifications(chiavi)` si possa
   chiamare da un thread non principale e renda le notifiche giuste:
   - se sì: alla terza lettera si rileggono per chiave i soli messaggi (al più 50), dentro lo stesso riparo, e di ognuno si
     tengono solo le scritte: titolo, righe con chi le ha scritte (al più 20, di 300 caratteri), ora. Via 60 secondi dopo la
     ricerca;
   - se no: le scritte si tengono mentre arrivano, ma solo finché "Tra le notifiche" è accesa, mai per i soli pallini.
   In tutti e due i casi tutto si butta subito in `onListenerDisconnected` e allo spegnimento, e le righe spariscono.
4. **Doppioni e codici.** Lo stesso messaggio arrivato come SMS e come notifica è una riga: stesso mittente e stesso testo, non
   "stessa app". Le notifiche dell'app degli SMS contano: un codice appena arrivato si trova solo lì.
5. **Aprire una riga delle notifiche.** Un tocco: la scorciatoia della conversazione se c'è; se no il `contentIntent`, senza
   intent di riempimento, col modo giusto per la versione, tutto dentro `runCatching`; se non parte, l'activity dell'elenco di
   quell'app. Vai: solo dalla scorciatoia, mai dal `contentIntent`. È l'unico `PendingIntent` che myGlass manda.
6. **Acceso e spento.** Il servizio nel manifest. Acceso dalla pagina o dalla proposta, che aprono la pagina di Android per
   myGlass; tornando, la ricerca è com'era. **Resta collegato finché la fonte è accesa** (e, più avanti, i pallini):
   `requestUnbind()` solo quando l'utente le spegne, `requestRebind` quando riaccende. Chi toglie l'accesso non chiude
   myGlass: la fonte se ne va e la pagina dice "Android non lo permette ancora".
7. **Dopo un rifiuto** per SMS o notifiche, la proposta in fondo apre la pagina "Ricerca" su quella riga, non la pagina di
   Android. Lì: "Se Android dice che l'impostazione ha delle limitazioni: nella pagina dell'app tocca i tre puntini in alto,
   poi "Consenti impostazioni con limitazioni", e riprova", con "Apri" sulla pagina dell'app. Non indovinare il motivo.
8. **Contenuto sensibile.** **Verifica per prima cosa** se la versione di Compose del progetto ha un modo di segnare un nodo
   come contenuto sensibile (da Android 15): se sì, sulle righe di SMS e notifiche; se no, scrivilo e lascia stare.
9. **L'app finta** cresce: una notifica di messaggi con la scorciatoia, una senza, un riassunto di gruppo, e una "avvelenata"
   (un campo con dentro una classe che solo lei ha). **Verifica per prima cosa** se la notifica avvelenata resta nella tendina
   dell'emulatore: se Android la toglie da sé, il riparo si prova solo coi test, e lo scrivi.

### Prove

Test puri: SMS (parole, pezzo di testo, stesso numero, Vai); cosa è un messaggio, coi riassunti; i doppioni; il riparo (un
lettore finto che lancia); cosa resta dopo lo spegnimento; il modo di aprire per ogni versione. `SearchSpeedTest`: 10.000 SMS
sotto 100 ms a lettera. Preview della release, gruppo nuovo `messages`, **anche con `inputs[api]=37.0`**: `sms` (dodici SMS
**senza cifre** con `adb emu sms send`: su Android 17 uno che sembra un codice sparisce per tre ore; dalla proposta alla
finestra di Android; trovato per una parola; un tocco apre la conversazione; Vai su una parola del solo testo non la apre),
`notes` (l'interruttore apre la pagina di Android; dato l'accesso, il messaggio dell'amica si trova e si apre dalla
scorciatoia, quello senza scorciatoia dal `contentIntent`; il riassunto non è una riga; con la notifica avvelenata myGlass è lo
stesso processo; tolta la notifica la riga non c'è più), `messages-taken-back` (Android toglie gli SMS e l'accesso alle
notifiche con quei risultati sullo schermo: myGlass c'è, trova il resto, li propone di nuovo, e di quei testi non resta una
riga), `limited` (con l'app-op: dopo il rifiuto la proposta apre la pagina con l'aiuto; se l'emulatore non entra in quello
stato: `not seen`, e lo scrivi), `quiet-log` (nel log nessun pezzo dei messaggi né un mittente).

## Parte 4 — musica dentro le app (`feature/search-players`)

Per ultima, o mai: comincia solo quando il coordinatore dice che l'utente ha risposto alla domanda sulle app di musica. È
l'unico punto in cui quello che si scrive va a un'altra app, e **solo con un tocco**.

### Cosa dice Android (letto nei sorgenti; non visto su un telefono)

- `MediaBrowser` di Android non ha la ricerca: ce l'ha `MediaBrowserCompat.search(query, extras, callback)` di
  `androidx.media`. Le app si trovano con `queryIntentServices` sull'azione `android.media.browse.MediaBrowserService`.
- **Il thread.** La libreria legge le risposte sul thread di chi ha costruito il browser, e quella di una ricerca con un cast
  senza riparo: una voce che non è un `MediaItem` lancia `ClassCastException`, una classe sconosciuta
  `BadParcelableException`. Sul thread principale cadrebbe la Home.
- **Le capacità.** Su Android 17 collegare un `MediaBrowser` passa all'altra app le "capacità" dell'app in primo piano
  (posizione, microfono, fotocamera "solo mentre l'app è in uso"), a meno che nei `rootHints` ci sia la chiave
  `android.service.media.extra.EXCLUDE_CAPABILITIES`. La costante è nascosta: si scrive il testo. Android 13-16: non
  verificato; la chiave non fa danni dove non è conosciuta.
- **R8.** Le classi di `androidx.media` che viaggiano tra due app (`MediaBrowserCompat$MediaItem`, `MediaDescriptionCompat`,
  `MediaSessionCompat$Token`, `android.support.v4.os.ResultReceiver`…) passano col loro nome: se R8 lo cambia, l'altra app non
  le trova. Al commit 19a064ae di androidx la libreria non ha un file di regole suo, né un manifest suo; la versione pubblicata
  che userai: non verificato.
- **Chi entra** lo decide l'app: molte fanno cercare e non suonare chi non è "fidato", e contano come fidato chi ha l'accesso
  alle notifiche. Un servizio fatto con media3 risponde solo quando ha finito, e non c'è modo di fermarlo.
- `MediaControllerCompat.getPlaybackState()` entra nell'altra app e aspetta. Il `MediaController` di Android, costruito dal
  token di Android che sta dentro quello della libreria, chiede al sistema.
- **Le copertine.** Letta nel modo normale (`openInputStream`, `ImageDecoder`, `loadThumbnail`), una copertina tiene un
  collegamento stabile al provider dell'altra app finché il file è aperto: se quella cade, Android chiude anche myGlass.
- **Xonos** (`it.xonos.ma`) non dichiara né categoria audio né `CATEGORY_APP_MUSIC`: `AppKind.Audio` non la vede. Le app si
  riconoscono dal servizio. Fino alla sua versione che riconosce myGlass, Xonos prende per un'auto chiunque la interroghi.

### Cosa deve vedere e poter fare

1. **La libreria**: `androidx.media:media`. Guarda sul Maven di Google qual è l'ultima stabile che compila pulita, e scrivi
   cosa è entrato con lei: dipendenze, manifest unito, peso dell'APK. Il guardiano della parte 0 deve restare verde senza
   toccare la lista, tranne la riga in `<queries>`, che non è un permesso. La pagina delle licenze nomina la libreria nuova.
2. **La pagina "Ricerca"**: una scheda "Dentro le app di musica" **solo se** almeno un'app offre il servizio, e solo con
   quelle. Ognuna col suo interruttore, spento, e sotto: "Quando tocchi "Cerca in <app>", <app> riceve le parole che hai
   scritto, e può mandarle in rete ai suoi servizi." Si accende solo da lì. La concessione sta in `no_backup/` con pacchetto e
   impronta, come per Casa: da una copia torna spenta e la pagina dice quali erano accese; se l'app sparisce o cambia firma si
   cancella. La frase in fondo alla pagina resta vera: quello che si scrive esce solo con un tocco.
3. **La riga in fondo ai risultati**, una sola: "Cerca "…" in:" e le app accese. C'è solo se quello che è scritto ha almeno tre
   lettere, al più 40 caratteri e cinque parole, e non è un conto, un numero di telefono, una mail, un indirizzo o un numero di
   più di sei cifre (regola pura). **Finché non si tocca, a quelle app non arriva niente e non ci si collega.** Vai non la
   tocca mai.
4. **Il tocco su un'app.** Un thread nuovo, con un suo `Looper` dentro un `try/catch`: **un thread per collegamento**; se la
   sua `Looper.loop()` esce con un'eccezione, quel collegamento è finito ("Non si lascia cercare") e la Home no. Su quel thread
   si costruisce il browser, coi `rootHints` che hanno `android.service.media.extra.EXCLUDE_CAPABILITIES`; 2 secondi per
   collegarsi, 3 per la risposta; alla risposta o alla scadenza ci si scollega. Mai leggere `extras`; al più 12 voci, solo
   quelle che si possono suonare; mai `iconBitmap`.
5. **La sezione** "In <app>", in fondo (regola 3): copertina, titolo, sottotitolo. Vale per le parole con cui è stata chiesta:
   quando le parole cambiano, se ne va. Un secondo tocco sulla stessa app la sostituisce sul posto.
6. **La copertina**: solo da un `content://` di un provider **della stessa app**, deciso con
   `resolveContentProvider(authority).packageName`, mai dal testo dell'indirizzo; un'authority con `@` si rifiuta. Si legge con
   `acquireUnstableContentProviderClient(authority).openTypedAssetFile(…)`, e tutto si chiude a 1,5 secondi. Una lettura alla
   volta per app, su thread suoi; un tetto di byte e uno di pixel; decodificata già alla misura della riga. Mai da `http`.
7. **Il tocco su una riga**: un collegamento nuovo, il `MediaController` di Android, `playFromMediaId`. Mai i `get…` del
   controller: solo i suoi avvisi, sul thread del collegamento. **Il collegamento resta finché lo stato dice "suona" o passano
   4 secondi, anche se intanto la ricerca si chiude.** La riga dice che lo sta chiedendo; se in 4 secondi non suona **e quella
   riga è ancora sullo schermo**, si apre l'app: la sua activity dell'elenco delle app, mai il `sessionActivity`.
8. **Se l'app rifiuta, non sa cercare o non risponde**: nella pagina, sotto il suo nome, "Non si lascia cercare". Nella riga
   in fondo il suo nome resta solo se l'app ha un'activity per `android.intent.action.MEDIA_SEARCH`, e allora dice "Apri <app>
   e cerca" e la apre con quelle parole, col componente scritto per intero. `MEDIA_PLAY_FROM_SEARCH` non cerca, fa partire
   musica: se usi quella, la parola è "Suona".
9. Nessun caso speciale per nome di pacchetto, nemmeno per Xonos.
10. **L'app finta** cresce: un `MediaBrowserServiceCompat` (della stessa libreria: niente media3) che sa cercare, dà una
    copertina dal suo provider e scrive nel log quanti collegamenti e quante domande riceve; e i casi cattivi: una voce della
    classe sbagliata, muore durante la lettura di una copertina, un'immagine enorme, non risponde mai.

### Prove

Test puri: cosa si può mandare (regola del punto 3); le concessioni; la sezione che se ne va quando le parole cambiano; di chi
è una copertina. Preview della release, gruppo nuovo `players`: `player-off` (spenta: l'amica non riceve nemmeno un
collegamento), `player-ask` (accesa dalla pagina; scrivendo c'è la riga, e il log dell'amica dice zero domande; un tocco: "In
…" con la sua canzone e la copertina), `player-play` (un tocco la fa suonare: **è la prova di R8** sull'APK della release),
`player-bad` (i casi cattivi: myGlass è lo stesso processo, e la pagina dice "Non si lascia cercare"), `player-copy` (da una
copia torna spenta), `quiet-log`. Sul telefono vero: Xonos, un'app di musica di F-Droid.

## Dati

- `search.json` (`Choices`): le scelte dei gruppi nuovi e delle app di musica. Va in "Tutto in un file" da solo. **Rimettere
  una copia non fa nessuna domanda ad Android e non accende niente che parli con un'altra app.**
- `no_backup/`, un file nuovo: le concessioni (pacchetto e impronta) di Casa e delle app di musica. Non va in nessuna copia:
  `Backup.kt` non si tocca.
- Niente altro su disco. Testi dei messaggi, righe di casa, risposte delle app di musica: solo in memoria, per i tempi scritti
  in ogni parte.
- Nel manifest, e niente altro: parte 2 l'azione `io.github.sirionero.myglass.SOURCE` in `<queries>`; parte 3 `READ_SMS` e il
  servizio dell'ascoltatore; parte 4 l'azione `android.media.browse.MediaBrowserService` in `<queries>`. **Non** `INTERNET`,
  `RECEIVE_SENSITIVE_NOTIFICATIONS`, `READ_MEDIA_AUDIO`, `QUERY_ALL_PACKAGES`, `SEND_SMS`, media3. Ogni riga nuova va nella
  lista del guardiano, col suo perché. Il commento in cima al manifest resta vero.

## Prestazioni

Come nel resto dell'app. Una lettera risponde nello stesso fotogramma: in `Search.now` entrano solo le conversazioni, che sono
già in memoria. Le fonti lente lavorano su altri thread e si fermano alla lettera dopo (`ensureActive` nei giri lunghi). I
tempi di `SearchSpeedTest` di oggi non peggiorano. Ogni chiamata a un'altra app ha il suo tempo massimo e i suoi thread.
Copertine e foto: piccole, tenute in poche, mai sul thread principale. L'ascoltatore non tiene immagini. Niente di nuovo si
ricompone mentre la ricerca o la Home si muovono: `measures` resta `ok`.

## Prove (per tutte le parti)

- Build verde sul ramo. Solo il tuo gruppo mentre lavori; tutta la corsa una volta alla fine (Android 15), e dove è scritto
  anche con `inputs[api]=37.0`.
- **Guarda le foto con Read**, una per una, sui temi Chiaro, Scuro e Carta, con la tastiera su: una riga di casa si deve capire
  senza spiegazioni, e il tasto "Accendi" si deve vedere senza scorrere quando si cerca "luce".
- Aggiorna `CLAUDE.md`: la voce "Ricerca", i gruppi della Preview, l'app finta.

## Come lavorare

Commit piccoli, uno per modifica logica, e push quando compila. Dove è scritto **"verifica per prima cosa"**, fallo prima di
scrivere il resto, e metti nel resoconto cosa hai trovato e quale dei due casi hai costruito. Se una scelta di design è dubbia
scegli tu la più semplice che resta bella, e scrivila. Se trovi un difetto fuori dal compito non correggerlo: segnalalo. I
nomi usati qui per rami, gruppi, file e controlli sono proposte: valgono i comportamenti.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse di Actions coi loro esiti; quali foto guardare; ogni
"verifica per prima cosa" con la risposta; quanto pesa in più l'APK (parte 4: cosa è entrato con `androidx.media`); cosa non
hai potuto provare e cosa va provato sul telefono vero (Plancia vera, Signal, la domanda degli SMS, la pagina delle notifiche
e le impostazioni con limitazioni, Xonos, un'app di musica di F-Droid).

**Dal coordinatore, 25 dicembre, 19:45 UTC.** La corsa intera della release su `feature/search-sources` (51836159998) l'ha fermata il
coordinatore: aveva 21 macchine in coda davanti alle ultime prove della 0.5.0, che esce stasera. Fino ad allora solo i gruppi che
servono a chi sta lavorando (`search`, `start`), uno per volta; la corsa intera si fa dopo, sul codice unito a quello della 0.5.0,
che va comunque rifatta.


**Dal coordinatore, 25 dicembre, 21:05 UTC: per chi corregge la parte 1.** La 0.5.0 è finita, il suo codice è in `main` (9c42f599), e la
corsa intera ora si può fare. La ricerca a fuoco la sta unendo a `main` un'altra squadra, in **`feature/focus-next`** (come, è scritto in
fondo a `focus.md`): **non unire `main` da solo**, o risolvi una seconda volta gli stessi otto conflitti, e in un altro modo. Finite le
correzioni guarda se quel ramo è già in `main` (`git merge-base --is-ancestor origin/feature/focus-next origin/main`): se sì unisci
`main`; se no unisci `origin/feature/focus-next` al suo ultimo commit con la Build verde, e di nuovo alla fine se si è mosso. La prova
d'unione in `scratchpad/sources/joint/` (note del 20:30) dice che di tuo in più c'è una riga sola, in `preview-release.py`. Le prove
finali una volta sola, su quel codice.

**Dal coordinatore, 25 dicembre, 21:15 UTC: una cosa in più per chi corregge la parte 1**, trovata da chi l'ha scritta. `apps/Pins.kt`
(`flat`) chiede ancora intera l'immagine che un'app dà per indirizzo: Android la legge dentro la Home, 576 MB per una di 12.000 punti di
lato, e la Home cade, a ogni avvio se la scorciatoia è sulla Home. La regola c'è già, `ownPicture` in `search/Chats.kt`: spostala in
`apps/` (pura, coi suoi test), falla usare a tutti e due, e in `flat` una così è una scorciatoia senza disegno suo (`Result.success(null)`),
come chi non ne ha: non «non si è potuto chiedere», o si richiederebbe a ogni occhiata. Un sito di un browser e un contatto hanno
un'immagine che Android tiene (`Ic-f`) o del pacchetto (`Ic-r`) e restano com'erano: guardalo nei gruppi `pins` e `pins-actions`, che
devono passare uguali con Android 15 e 17. L'amica ha già una conversazione con un'icona così: se chiederne la scorciatoia sulla Home
costa poco, un controllo; se no il test puro basta, e dillo. Un commit suo, che si toglie da solo.

**Dal coordinatore, 25 dicembre, 21:25 UTC: il tasto Vai.** Il direttore artistico ha visto che, con una canzone in cima, è evidenziata una
riga più in basso, spesso quella del web, e Vai manda la parola a un sito anche se la cosa cercata è sul telefono. Deciso: la migliore è
la prima riga di tutte, nell'ordine dei gruppi, o nessuna. Se la prima è una canzone o una registrazione niente è evidenziato, e Vai
abbassa la tastiera e basta. È anche quello che servirà nella parte 2: «luce» e Vai non deve saltare la riga della casa per aprire quella
dopo. Cambiano `firstOf` coi suoi test, e la fine del controllo `music-files`.
E i testi della pagina «Ricerca» senza parole da tecnico: quello che trova, e il permesso solo quando manca davvero.

**Dal coordinatore, 25 dicembre, 21:40 UTC: chi scrive a chi.** Chi ha riletto la riservatezza della parte 1 ha trovato due casi in cui
vengono fuori nomi e foto che l'utente aveva nascosto. Decisi tutti e due come propone:
- **Le conversazioni seguono «Dentro le app» finché nessuno tocca il loro interruttore**, come la musica segue i file. Fino alla 0.5.0
  stavano lì dentro, e chi ha spento quella voce le aveva spente: in `contains`, se la chiave manca, `Group.Chats -> Group.Actions in
  this`. Con un file vuoto restano accese. Un test col file che scriveva la 0.4.0 (`{"groups":{"Actions":false}}`).
- **Un'app bloccata dall'utente** (Android 17 QPR2, «Blocco app») non dà scorciatoie alla Home, tranne quelle tenute per una notifica, che
  arrivano con `FLAG_MATCH_CACHED` senza altri segni proprio perché nessuno le mostri. **Regola cambiata alle 22:20**: quella di prima («la
  stessa app ne pubblica ancora almeno una») toglieva dalle conversazioni tutto Telegram, sempre. Telegram pubblica la chat di chi scrive,
  manda la notifica e la ritira subito: per una Home è sempre e solo tenuta. Quello che lascia pubblicato, `compose` e `did3_…`, non ha
  né LocusId né la categoria di Android, e per `isChat` non è una conversazione. La regola giusta l'ha provata lo scettico coi casi veri
  (Telegram libero, col suo codice, bloccato da Android; Signal libero e bloccato): **una conversazione che Android tiene soltanto vale
  se la stessa app, nella stessa risposta, pubblica ancora (dynamic o manifest) una conversazione oppure una scorciatoia con almeno una
  categoria**. I `did3_` ne hanno una loro; con un codice resta solo `compose`, che non ne ha. Regola pura; nel test le tre forme vere di
  Telegram. L'amica ne pubblica una fatta come le sue, o il controllo `chats` resta verde con la regola sbagliata. Niente permesso
  `LOCK_APPS`.

**Dal coordinatore, 25 dicembre, 22:20 UTC: dopo lo scettico.** Quello che ha confermato si corregge come dice lui, con queste scelte:
- **Una canzone non si perde** (V1): `Songs.level` resta com'è; dai File si tolgono solo le canzoni che la Musica ha davvero trovato con
  quelle parole, non tutte. Il test che resta: ogni file trovato con la Musica spenta, con la Musica accesa è in uno dei due gruppi, e in
  uno solo.
- **La Musica perdona un errore solo se la parola giusta non c'è da nessuna parte tra i file** (il suo punto 1): «conto» non deve mettere
  «Canto» sopra «Conto corrente.pdf». Va insieme alla regola del tasto Vai: da sola, una delle due fa un danno.
- **Da spenta non si legge niente** (punto 2): con «Dentro le app» e «Conversazioni» spente ad Android non si chiede niente; con la sola
  «Conversazioni» spenta non si chiede quello che tiene soltanto.
- **Le righe della pagina «Ricerca»** (A4): il permesso solo quando manca davvero, per tutte e tre, Contatti, File e Musica.
- **Le iniziali** (A6): solo da parole che cominciano con una lettera; se non ce ne sono, il fumetto per una conversazione e la figura per
  un contatto.
- **La nota e l'onda** (A3): una canzone ha la nota dovunque stia, se si sa che è una canzone; l'onda è di una registrazione.
- **Appena dato il permesso** (A5): la prima ricerca può aspettare un po' di più chi non ha ancora letto i suoi elenchi, se costa poco; se
  no si lascia, e si scrive tra le cose da guardare sul telefono.
- **Chiaro sopra una foto scura e i caratteri al 200%** (A8) si guardano prima di unire: è il telefono dell'utente.
- **V3**: si toglie la frase, dallo script e da CLAUDE.md; la metà del controllo che guarda davvero resta.

**Dal coordinatore, 26 dicembre, 03:30 UTC: Plancia e il patto, confrontati riga per riga** (Plancia cb0af54, `docs/SOURCES.md` di
`feature/search-house` a 7d92c610). Le due parti si parlano: un `refresh` con l'elenco ancora vuoto lo riempie, `value` arriva anche con
uno `state`, l'aspirapolvere in pausa dice `paused`, una risposta senza `at` c'è solo quando Plancia non sa com'è la cosa. Restano due cose.
- **Nel patto e in myGlass, per chi corregge la parte 2**: manca lo stato di un robot che si è fermato e aspetta qualcuno, incastrato o
  col serbatoio pieno. Home Assistant lo chiama `error`, e oggi arriva scritto così, in inglese, in `value`. Si aggiunge `error` agli stati di
  `docs/SOURCES.md` e a `How`: «Ha un problema», "Has a problem", uguale per ogni tipo. Il tasto resta quello che dice la fonte.
- **In Plancia**, sul ramo `feature/myglass-door`, in una volta sola con quello che uscirà dalla rilettura di Casa (mai su `main`: lì ogni
  push pubblica). In `nowOf` (`door/Table.kt`):
  - `lock`: passano `locked`, `unlocked`, `locking`, `unlocking`, `jammed`; `open` e `opening`, lo scrocco tirato, valgono `unlocked` e
    `unlocking`;
  - `alarm_control_panel`: passano `disarmed`, `arming`, `armed_home`, `armed_away`, `armed_night`, `pending`, `disarming`, `triggered`;
    `armed_vacation` e `armed_custom_bypass` valgono `armed`;
  - `vacuum`: anche `error`;
  - quello che non è in questi elenchi resta in `value`, com'è adesso. Cambiano `TableTest` (l'elenco dei codici e le tre righe),
    `ListingTest` e `HouseTest` (`jammed`).

**Dal coordinatore, 26 dicembre, 03:32 UTC: Casa e messaggi insieme.** I due rami si toccano in 14 file, quasi sempre con due righe da tenere tutte e
due (provato con 7d92c610 e 7fca63e8). Entra in `main` per primo quello finito per primo, di solito Casa; **chi corregge l'altro ci unisce `main` prima
della sua ultima corsa** e risolve così. I punti in cui serve una scelta:
- **L'ordine** (`Group`, da cui viene quello sullo schermo): `Sums, Apps, Actions, Chats, Pages, People, House, Music, Sms, Notices, Files, Downloads,
  Web, Stores`. Quello che si può accendere viene proposto in quest'ordine: `House, People, Files, Sms, Notices`, sempre due alla volta.
- **`gather`** è quello di Casa, con la pazienza dei messaggi: `search.hasRead(on, typed)`. Con `few` si contano le righe arrivate insieme (`together`),
  e per Casa ne restano tre: chi ha detto il nome di una stanza vuole quella.
- **`Touched`** ha tutto: dentro la colonna di Casa (`opens`, `where`, `under`), al posto del titolo solo, la riga del titolo con l'ora di un messaggio
  (`time`). Un messaggio non ha `where`; una cosa della casa non ha un'ora.
- **`Offer` e `Sources.asks`** danno un testo già scritto (`String`), come in Casa, perché lì c'è il nome di un'app; `find_allow_sms`, `find_allow_notices`
  e `find_stuck` si leggono allo stesso modo. `refused` è quella di Casa (`allows`), con in più `group != waits` dei messaggi (finché la domanda è
  sullo schermo un no non c'è ancora; vale anche per la casa, che apre la pagina di un'altra app), e `stuck` ci si appoggia.
- **`Found.byGo`**: il commento dice tutte e due le cose, prima la casa e poi i messaggi. Il `when` resta senza `else`.
- **I test**: le proposte si provano con la casa e senza; le fonti spente da sole sono quelle di tutti e due i rami.
- **Lo script**: i gruppi restano separati (`house`, `house-trust`, `messages`); `nothing_told` è lo stesso, identico, in tutti e due. In `preview.yml`
  l'elenco dei gruppi li ha tutti. In `quiet-log`, che resta l'ultimo di `sources`, niente di nuovo.
- **`refused()`** dello script nei messaggi dà i nomi dei posti e non più quanti sono, perché con altri interruttori non stanno tutti sullo
  schermo: vale quella, con `says_no(…)` che li guarda uno per uno. Dopo l'unione nessuno la confronta con un numero (`grep 'refused() =='`), e
  anche `limited`, che ora sta in fondo a `sources-seen`, resta lì.
- **L'amica** ha un `AndroidManifest.xml` con i pezzi di tutti e due.
- Dopo l'unione: tutti i test, `sources sources-seen house house-trust messages search focus` con Android 15 e 17, e una foto della pagina «Ricerca»
  intera, coi caratteri normali e al 200%: con cinque interruttori in più è la prima volta che la si vede tutta.

**Dal coordinatore, 26 dicembre, 03:57 UTC: una corsa verde che non ha provato niente.** La 51891376518 (messaggi, Android 17, 93a69b50) è verde, ma
quattro controlli su sei sono `not seen`: la notifica avvelenata dell'amica (`OnlyHere` in `EXTRA_MESSAGES`, `poison()` in `Writer.kt`) fa cadere da capo
la tendina di Android 17 (`crash-others.txt`: `getParcelableArray` dentro `NotifBindPipeline`), e «System UI keeps stopping» copre tutto quello che viene
dopo. Non cade solo la tendina di Android 15, come dice il commento lì. Quindi con tutti e due quel veleno non può stare dove la tendina legge; dove non
legge nessuno il controllo prova solo che myGlass non apre tutto il sacco, e che ognuna è letta dentro il suo riparo (`readEach`) lo prova il test puro. Il
veleno va per ultimo nel gruppo, e se la tendina cade lo stesso lo dice la riga del controllo. La consegna vuole una corsa con Android 17 in cui i sei
sono tutti `ok`: si legge `checks.txt`, non il colore.
