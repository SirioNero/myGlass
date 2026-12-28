# Build e Preview: come si compila e come si prova

- **Build** a ogni push (non su `ci/**` né su `design/**`). Su `main` compila anche la release, R8 compreso (circa 2
  minuti in più), ed è la sola corsa che scrive la cache di Gradle: le altre la leggono, e lì trovano tutto quello che
  serve anche a una release. La Build di un ramo che ha già un commit nuovo lascia il posto a quella del nuovo
  (`concurrency`, «cancelled»): con otto squadre insieme erano macchine perse. Su `main` e su `release/**` no, ogni
  commit ha la sua.
- Se una libreria non arriva (429, 5xx, tempo scaduto, connessione chiusa) `.github/build.sh` riprova dopo 20 secondi e
  dopo altri 60, l'ultima volta chiedendo prima alla copia di Maven Central di Google: sta lì e non in
  `settings.gradle.kts` perché F-Droid accetta solo i repository che conosce. Un errore del codice o di un test è
  rosso subito. `build.log` ha una riga (`===`) per ogni tentativo.
- **Preview** su `design/**` o a mano: emulatore, una foto di ogni schermata in ogni tema, tutto insieme all'APK
  sul ramo dei risultati di quel ramo (`git fetch origin ci/preview-main`). Lo script è `.github/preview.sh`. Prima
  di ogni foto l'orologio dell'emulatore torna alle 09:41 (in `log.txt` le ore vanno quindi avanti e indietro) e la
  barra di stato è quella finta di Android (demo mode), sempre uguale: tra due corse cambia solo quello che è
  cambiato in myGlass, e dove si fermano uno scorrimento o un pezzo trascinato. `dragged.txt` c'è solo se l'icona
  trascinata sulla Home non si è mossa al primo tentativo.
- Si lancia con `gh api -X POST repos/SirioNero/myGlass/actions/workflows/preview.yml/dispatches -f ref=<ramo>`; per
  i controlli sull'APK della release si aggiunge `-f 'inputs[variant]=release'`, e per un gruppo solo anche
  `-f 'inputs[only]=guests'` (più di uno: `'inputs[only]=start phone'`; senza `only`, tutti tranne quelli che scaricano
  qualcosa, le app vere (`apps…`) e un browser (`browser`), e `memory-collections`, che partono solo col loro nome:
  `BY_NAME` in `preview-release.py`). Un nome che non c'è ferma la corsa subito, e dice quali ci sono.
- Solo sui rami `try/baikal-…`, per provare: i gruppi `apps-baikal…` rifanno il telefono di chi ha migliaia di impegni su un
  server CalDAV. `.github/baikal.py serve` accende sulla macchina della corsa un Baïkal vero (docker, per digest), con un utente e
  una parola inventati lì, e lo riempie mentre l'emulatore parte (passo apposta in `preview.yml`): 6.608 impegni in otto anni da
  un seme fisso, con le prove che i controlli cercano in `made.json`. L'emulatore lo raggiunge con `adb reverse` su
  `localhost:8800`; DAVx5, Fossify Calendar, jtx Board e Tasks.org vengono da F-Droid (`NAMED` in `real_apps.py`). Quello che
  si vede e si misura va in `baikal.txt`, accanto alle foto. `apps-baikal`: la prima sincronizzazione e la ricerca;
  `apps-baikal-more`: tutti gli anni e il costo di guardare più indietro; `apps-baikal-changes`: il server che cambia, il
  telefono spento e senza rete; `apps-baikal-look`: Fossify e il widget di ogni misura; sulla 0.9.0 anche `apps-baikal-new`
  (un impegno nuovo scritto a parole) e `apps-baikal-notes` (una nota a jtx Board). DAVx5 comincia a sincronizzare appena un
  calendario è spuntato, e di suo porta solo gli impegni finiti da meno di 90 giorni.
- Le foto del debug sono in undici gruppi, che `only` prende allo stesso modo (`look`, `phone` e `web` ci sono anche nella
  release: senza `variant` sono le foto). Ognuno comincia da myGlass appena installata, con «Tieni la ricerca» su «No»
  (`search.json` scritto dopo l'installazione): una ricerca chiusa con qualcosa scritto tornerebbe nella foto dopo, quella
  vuota, con quello che il web ha detto per lei. Le foto di quando torna sono nella release (`keep`, `keep-seen`):
  - `themes`: il benvenuto della prima volta, con myGlass già Home (`first-run.png`); poi con un'altra Home, nei suoi tre
    temi col telefono chiaro e con quello scuro, coi caratteri e lo schermo più grandi che ci siano, in cima e in fondo, su
    uno schermo di 360×640, e di nuovo con myGlass Home, anche coi caratteri e lo schermo più grandi, dove «Comincia» è più
    largo della scheda (`welcome-home-large`), e mentre se ne va, venti volte più lento (`welcome-*.png`; in
    `memory.txt` col benvenuto e dopo); la Home di ogni tema e, di quelli dopo i primi tre, elenco, ricerca (di Carta è
    in `library`) e Aspetto con la riga dei temi.
  - `library`: l'elenco delle app, la ricerca, il cambio di pagina, anche a metà strada sotto un dito fermo, la pagina
    Misure, e la ricerca in focus, vuota, con due risultati e con tanti, sotto Chiaro, Scuro, Carta e Monokai, e sopra una
    foto di tono opposto, poi col menu di un'app e coi caratteri e lo schermo più grandi che ci siano: `focus-*.png`. Di
    ognuna anche la strada, sotto un dito fermo (`focus-*-half-1…3.png`); quella in giù è con qualcosa di scritto
    (`search-away-*.png`). Prima, lo spazio privato fatto dalla shell, in fondo all'elenco, aperto, bloccato e riaperto
    sotto Scuro e Chiaro, e il suo orologio trovato dalla ricerca accanto a quello del telefono (`space-*.png`); poi va via.
    Alla fine le raccolte, sotto Scuro e Chiaro: in cima e in fondo, se c'è (`collections-*.png`), «Chiamate e messaggi» aperta
    tenendo il suo vetro dove sarebbe la quarta app e richiusa con Indietro (`collection-*.png`), poi l'elenco dalla A alla
    Z dal campo, scorso, toccato in fondo alle lettere, di nuovo alle raccolte con Indietro e con «se» scritto
    (`a-to-z-*.png`). Col menu di Orologio tenuto su una raccolta e di Contatti nella raccolta aperta, anche sotto Laguna,
    che ha le icone di vetro (`collections-menu-*.png`, `collection-menu-*.png`).
  - `look`: le scelte di Aspetto sotto Carta, Scuro e Ambra, con le foto che disegna `.github/photo.py`; la Home di
    Chiaro sopra quella foto, com'è e scurita, e quella di Scuro sopra la foto scurita, dove la lastra che arriva è il velo
    con le scritte bianche; col colore della foto scelto, con la Torcia e il giorno su una lastra messa dal menu, Scuro sopra la
    foto scurita come per Carta, dove il vetro del tema si legge e non c'è velo (`laid-home-dark-photo`), e Chiaro sopra la foto
    com'è, girata, come nel bozzetto della 0.8.0 (`laid-home-light-photo`, accanto a `laid-home-light`);
    con "Segui il telefono" e quella stessa foto, tre foto subito dopo che Android va scuro e tre dopo
    che torna chiaro, `follow-*`, solo da guardare; "Regola" con Chiaro sopra la foto scura, `laid-light-dark.png`; la
    forma scelta per le icone anche nella ricerca; "Regola", la Home in modifica e Aspetto coi caratteri più grandi che ci
    siano: `laid-large.png`, `edit-large.png`, `look-large.png`, e il gruppo "Sfondo", `look-large-wallpaper.png`. «Offri un
    liquore a Binks» aperto sotto Carta, con Lightning e senza un portafoglio, e con Lightning sotto Scuro: `look-binks*`. Le Home
    sopra una foto con le cartelle, che fino al 26 dicembre 2026 faceva lui, sono in `turned` e `veiled`: chi le vuole tutte
    chiede `look turned veiled`.
  - `whole`: Aspetto tutta, dall'alto in fondo, in ognuno dei nove temi, con aperte le schede della griglia e del vetro:
    `whole-<tema>-1…`, una foto ogni 1500 pixel finché un dito non la sposta più (`to_the_end`, che apre le schede strada
    facendo). Per aprire il vetro un cursore è spostato di niente che si veda, e la scheda dice «A modo tuo»; la griglia si
    apre da «4 × 6», quello che dice accanto al suo titolo («Griglia della Home»). Poi, col telefono seguito e di
    giorno, la notte scelta in Aspetto (`whole-follow-night*`), la Home dopo il tasto Home, che è di nuovo di giorno
    (`whole-follow-home`), e Aspetto riaperto, che la notte l'ha dimenticata (`whole-follow-again`); di nuovo la notte, e la
    pagina chiusa con «Chiudi» (`whole-follow-closing-1…2`, appena dopo, e `whole-follow-closed`) e con Indietro
    (`whole-follow-back-1…2` e `whole-follow-back`): la Home è di giorno, e nelle prime due, se c'è ancora la pagina che
    sbiadisce, lo è anche lei. A un fotogramma al secondo la dissolvenza si vede al più lì. Il pezzo di Home del vetro
    sotto un dito che scorre su Trasparenza, `whole-glass-1…3`: quanti shader c'erano prima e dopo lo dice un avviso della
    corsa (`::notice`, da quello che il debug scrive nel log quando myGlass lascia lo schermo), e devono essere quanti erano. E
    tutta la pagina sotto Scuro coi caratteri e lo schermo più grandi che ci siano, `whole-large-…`.
  - `turned`: le Home girate `turned-*`, sotto Chiaro, Carta e Scuro: com'è, una cartella aperta, l'elenco, i risultati, la
    ricerca in focus, vuota e con qualcosa di trovato (`-focus` e `-focus-found`), e sotto Chiaro col menu di un'app
    (`-focus-menu`), la modifica, la pagina Widget e l'editor, e in `turned-lamp*` una notte con una lampada accesa proprio
    dietro «Cerca»; un quadrante coi secondi e il mese, `turned-accent.png`, e la stessa Home col colore della foto scelto, com'è,
    in modifica, in "Regola" e sopra la foto scurita (`turned-photo`, `turned-photo-edit`, `turned-photo-adjust`,
    `turned-photo-dark`);
    la pagina Widget e l'editor anche sullo sfondo di
    Scuro e di Carta, `gallery-*` e `editor-*`, e con l'ora scelta, `*-editor-part.png` e `editor-part-*.png`.
  - `veiled`: quelle col velo delle pagine, `veil-*`, Scuro e Monokai sopra la foto scura e Chiaro sopra una chiara con dentro
    un bosco scuro, `photo.py day`: com'è, una cartella aperta, l'elenco, i risultati, la ricerca in focus, la modifica. E
    `names-on-light.png`, Chiaro sopra la parte di quella foto dove il bosco non c'è: l'alone dei nomi lì è quello leggero.
  - `phone`: sotto Monokai la ricerca, il menu di un'app e la Home in modifica; Aspetto dei primi tre temi, la pagina
    Widget in cima, a metà (`gallery-more`) e in fondo, dove sono Conto alla rovescia, Telefono, Torcia e quelli che vengono
    dopo (`gallery-end`), l'editor, un'icona trascinata; e quello che ogni tema dà al telefono: blocco schermo, impostazioni rapide,
    Impostazioni.
  - `web`: i risultati del web, con la rete dell'emulatore, per «monte bianco»: la riga che li chiede, con la tastiera e
    senza (`web-*-ask*.png`), mentre chiede se l'emulatore la disegna allora (`-asking`), quello che è arrivato sotto Chiaro
    e Scuro, e più giù (`-more`); in modalità aereo, `web-offline*`; coi caratteri e lo schermo più grandi, `web-large*`,
    fino ai titoli suggeriti (`web-large-suggestions`).
    Cosa c'è lo decide Wikipedia. Prima di ogni tocco l'orologio va all'ora vera: fermo al 23 dicembre 2026, un
    certificato fatto dopo non sarebbe ancora valido. Poi il motore di ricerca scritto a mano, sotto Scuro e Chiaro: la
    riga che lo chiede (`web-engine-*-row`), la pagina "Ricerca" aperta da lei sul campo vuoto con la tastiera
    (`web-engine-<tema>`), mentre si scrive `https://search.example.org/search?q=%s` (`-writing`), dopo Fatto (`-written`,
    la pagina dice cosa apre la riga) e la riga dopo (`-row-written`); poi myGlass si ferma e `search.json` va via.
  - `playing`: il widget «In riproduzione», con una canzone inventata (`--es plays`, `widget.md`). `playing-panes` è il
    bozzetto della 0.8.0, ogni widget sulla lastra che gli dà il menu (`panel`): si mette accanto a quello; `playing-glass` la
    stessa Home, dove il vetro è del widget (`ground`), e `playing-drawn` come la fa myGlass da sé. Poi sopra foto del tono
    opposto (`playing-light-dark`, `-light-day`, `-dark-day`, `-paper-dark`), in ogni tema (`playing-theme-*`), tenuto col suo
    menu, sotto Chiaro sopra la foto scura e sotto Scuro (`playing-menu-light-dark`, `playing-menu-dark`), quello che dice
    in sei misure (`playing-says-*`), la domanda com'è e dopo un no (`playing-question*`), parole lunghissime e arabe, una
    canzone che prende il posto di un'altra (`playing-turns-1…4`), le altre misure (`playing-more*`, `playing-wide-*`), i
    caratteri e lo schermo più grandi (`playing-large-*`, con la domanda dopo un no e la fine di quello che dice, che lì scorre), la
    pagina Widget e l'editor.
  - `agenda`: il widget degli impegni, che nel debug legge il calendario dell'emulatore (il sì l'ha dato l'installazione,
    `-g`): la shell ci mette quelli del pezzo 4 di `design-0.8.md` (`events_are`: `birthday`, `coffee` e `long`), alle 9:41 di
    mercoledì 23 dicembre 2026 a Roma. Com'è disegnato sopra la foto scurita (`agenda-drawn*`), «Niente in programma», il
    permesso che manca e nessun calendario, che sono inventati (`agenda-says-*`; il permesso anche in ogni misura,
    `agenda-says-refused-sizes`; senza calendario anche sotto Chiaro e Scuro in sei misure, `agenda-none-*`, e la spiegazione
    che porta un tocco, in italiano e in inglese, `agenda-none-why*`), in ogni tema, tenuto col suo menu sotto Chiaro sopra la
    foto scura
    e sotto Scuro (`agenda-menu-light-dark`, `agenda-menu-dark`), sopra foto di tono opposto, in nove misure con la
    lastra e senza (`agenda-sizes-*`), con parole lunghe, da destra, una notte e più giorni (`agenda-long`), con quindici
    impegni oggi e sotto l'ultimo quanti non ci stanno (`agenda-full`; al 200% `agenda-large-full`, uguale ad `agenda-large`:
    lì il 4×2 ha posto per un impegno solo e la riga non c'è, `widget.md`), al 200%
    (`agenda-large*`, e lì la spiegazione, `agenda-large-none-why*`), la domanda col permesso tolto dalla shell, quella di
    Android, il no e il sì (`agenda-question*`), la pagina
    Widget e l'editor.
  - `days`: Oggi e Mese, che si impaginano da sé (`widget.md`), in striscia, in una cella, 1×2, 2×1, 2×2, 3×2 e 4×2, sulla Home
    di 4×6 (in due foto, `days-46-*` e `days-46-more-*`), di 5×7 e di 6×8 (`dates` le dà la griglia), senza lastra e su lastra
    (`-off`, `-on`), accanto a «In riproduzione» e all'«Agenda», inventati come nella pagina Widget: in italiano e in inglese
    (`-it`, `-en`) e coi caratteri e lo schermo più grandi (`-large`, solo 4×6). Sotto Chiaro, sul suo sfondo.
  - `family`: «Ho trovato myCar», di una famiglia inventata (`--es found car,house,music`: nel debug myCar non è mai fidata, e
    negli emulatori Plancia e Xonos non ci sono). myCar sola sopra la foto della Preview con Chiaro (la Home è girata), ferma a 0, 100, 200, 330 e 600
    ms (`--el found_at`: `family-at-*`), sotto Scuro e Carta, le tre app (`family-three`), il sì detto (`family-done`, con
    `--es found_done 1`), i caratteri al 200% (`family-200`, `family-three-200`), le animazioni di Android spente
    (`family-still`), e la riga in cima alla pagina Ricerca con la scheda che riapre (`family-page`, `family-page-card`).
- Nei risultati del debug le foto dei gruppi stanno tutte insieme (due con lo stesso nome fanno una corsa rossa), e i testi
  sono uno per nome, con la parte di ogni gruppo sotto il suo: `crash.txt`, vuoto se ogni gruppo è arrivato in fondo
  e myGlass non è mai caduta (un gruppo in cui è caduta finisce le sue foto, poi è rosso, e dice cosa è caduto e dove,
  come i controlli della release), `log.txt`, `memory.txt`… In `timings.txt` c'è quanto è durato ognuno: il 26 dicembre 2026 `turned` da 10 a 11 minuti, gli altri da
  5 a 9, e la corsa intera da 13 a 15 (con un emulatore solo erano 40). Un gruppo è pensato per 17 minuti al massimo, e oltre la
  corsa avvisa: le foto che vengono dopo vanno in uno nuovo, una funzione di `preview.sh` col suo nome in `groups`.
- Una Preview per ramo: una nuova ferma solo quella in corso dello stesso ramo. I risultati vanno su
  `ci/preview-<ramo>`, riscritto a ogni corsa, anche da quella di un gruppo solo; nel nome del ramo ogni carattere
  che non è lettera, cifra, punto o trattino diventa `-` (`feature/app-widgets` → `ci/preview-feature-app-widgets`).
  Il messaggio del commit dice quale codice è stato provato, e quale `only`. Il vecchio `ci/preview` non si usa più.
  Un ramo di lavoro chiamato `ci/preview-x` verrebbe riscritto dalla Preview del ramo `x`.
- Tre lavori: `build` compila l'APK, una volta sola; un emulatore per ogni gruppo, tutti insieme, lo
  installa senza Gradle e solo se lo SHA-256 è quello di `build`; `publish`,
  il solo che scrive nel repository, mette tutto in un commit. Un gruppo che fallisce o si ferma non ferma gli altri
  e la corsa finisce in rosso, coi risultati di tutti. Senza APK si pubblica solo `build.log`. Nel suo artifact un gruppo
  ha i risultati in una cartella col suo nome, e `publish` li scarica tutti nello stesso posto: di un artifact solo
  `download-artifact` mette quello che c'è dentro dove gli si chiede, senza cartella, e il gruppo era «left no verdict».
- Con la release `build` compila anche "l'amica", `tools/friend/`: un'app che c'è solo negli emulatori, e che dà alla
  ricerca quello che le danno le app degli altri, fatto bene e fatto male. È un progetto Gradle suo (`./gradlew -p
  tools/friend`), col catalogo di versioni e il wrapper di myGlass, senza R8, firmato con la stessa chiave usa e getta. I
  controlli la installano loro (`a_friend`), e nel log scrive chi le chiede qualcosa (etichetta `Friend`). Ha delle
  conversazioni: una pubblicata tre volte, una con una foto enorme data per indirizzo, una che Android tiene solo per una
  notifica. E fa come Telegram, anche col suo codice, se glielo si dice (`friend_says`). Suona anche, in silenzio, con una
  `MediaSession` di Android (`Player.kt`; `friend_plays`): due canzoni inventate con la loro copertina, e quelle dette male.
  Aperta per averla (`house_is`) ha
  anche una casa, che è una fonte intera (`House.kt`): con un cancello, un garage e una serratura per cui offre un verbo, una
  luce che non dice mai di essersi accesa; e sa non rispondere, lanciare errori, morire mentre fa qualcosa, avere tremila
  cose o nomi di un milione di lettere, e conoscere un'altra myGlass e non far entrare nessuno. `Reader.kt` preme un tasto come TalkBack, senza un dito, e dice nel log cosa TalkBack sa del nodo che si preme (quello col nome, o il suo genitore: Compose dà il nome e il ruolo a nodi che inventa dentro di lui): cos'è, coi generi dei suoi figli, e se apre o chiude qualcosa (`read_and_told`).
  La sua casa ha anche stanze, con luci, due casse che suonano e un termometro, e chi ci vive: chi in casa, chi in palestra
  con la sua posizione, e con `house-untold` nessuno dice dove si trova. Con `house-slow` risponde quasi quanto myGlass
  aspetta e non ha niente finché non le si chiede di guardare: così l'elenco arriva dopo le altre righe. Con `house-before`
  è come le fonti prima delle stanze e delle persone, la Plancia pubblicata: le colonne di allora, nessuno che ci vive,
  niente `where`, e nessuna risposta a `lights`. E apre `geo:`:
  negli emulatori non c'è una mappa, e la freccia di una persona ne vuole una. Per questo, dove è installata, myGlass la conta
  tra le mappe (`AppKind.Maps`), e così l'estranea e l'impostora. Apre anche un impegno (`vnd.android.cursor.item/event`) e
  dice quale e da quando a quando: il calendario degli emulatori ci cade, e `events-open` lo spegne.
  Aperta per esserlo (`player_is`) è un'app di musica, con `androidx.media` come myGlass (`Player.kt`): per qualunque parola
  tre canzoni, una con la copertina del suo provider (`Covers.kt`), una con quella di un'altra app e una dalla rete, e un
  album che non si suona; e una sua ricerca per `MEDIA_SEARCH`, che scrive le parole con cui si apre, e anche per
  `MEDIA_PLAY_FROM_SEARCH` («Plays at once: …», con `EXTRA_MEDIA_FOCUS`). Nel log dice chi si
  collega e se le si chiede di non prestarle niente (`EXCLUDE_CAPABILITIES`), chi cerca, cosa le si dice di suonare e chi
  legge una copertina: mai le parole. E sa sbagliare: una canzone di una classe che nessun altro ha (`player-wrong`),
  nessuna risposta (`player-silent`), nessuno dentro (`player-refuses`), morire mentre si legge una copertina
  (`player-dies`), copertine di 12.000 punti (`player-huge`), non suonare mai (`player-stuck`); e trovare niente
  (`player-none`) o cinque canzoni (`player-many`, due in più dopo l'album); o, come Xonos, a chi dice `AGAIN` le prime tre
  canzoni con `MORE`, e il resto 8 secondi dopo a chi chiede `ALL`, con una delle tre di nuovo (`player-parts`). Di ogni ricerca
  scrive se aveva `AGAIN` e `ALL`.
- Per i gruppi della casa `build` la compila altre due volte, con un'altra chiave: "l'estranea", che ha un nome suo, e
  "l'impostora", che ha quello di Plancia. E scarica la Plancia pubblicata, `Plancia-debug.apk` della sua ultima Release,
  quella che il suo README dice di installare: resta com'è, con la sua firma, che è come myGlass la conosce. Sta nella cache
  come l'APK pubblicato di myGlass; se manca, `plancia.txt` dice perché e il suo controllo è `not seen`. `house-real` scrive
  prima che la scheda «Ho trovato myCar» per Plancia c'è già stata (`asked_anew`), perché non guarda quella.
- Per i gruppi `family` e `car-songs*` `build` compila l'amica anche come myCar (`assembleCar`: `io.github.sirionero.mycar`, con la porta
  del patto in `Door.kt`, che risponde solo alla myGlass firmata come lei, e cerca secondo le parole), firmata con la chiave
  della release, come myGlass crede alla vera (`car.apk`, controllato come le altre). Quella non è un'app di musica e non apre
  indirizzi: lo fa l'amica di sempre (`Opened.kt`), anche come il browser, accesa da `pm enable` e fatta il browser del telefono
  (`cmd role add-role-holder android.app.role.BROWSER`) solo per `car-open`: Android manda l'indirizzo di un sito che nessuna
  app ha fatto suo al browser, che negli emulatori è WebView Shell, e gli altri controlli non ne vogliono un altro.
- Finito lo script, la Preview chiude l'emulatore da sé, a forza se resta (una volta ha risposto "bye bye" ed è
  rimasto: la corsa non finiva più). Rete di sicurezza: il passo dell'emulatore si ferma dopo 35 minuti nella
  release e 25 nel debug, sotto i 45 e i 35 del job, e quello che c'è viene pubblicato. Il colore lo decide lo
  script: rossa se fallisce o non arriva in fondo, verde se passa.
- Nei risultati della release `checks.txt`, `crash.txt` (vuoto se myGlass non è mai caduta) e `timings.txt` sono di
  tutti i gruppi, con le foto accanto. In `crash.txt` c'è qualcosa anche quando un gruppo non è arrivato in fondo, o myGlass
  si è bloccata. Nella cartella di ogni gruppo ci sono i file che ogni emulatore ha per sé:
  `log.txt`, scelto per chi scrive (`WHOLE` e `NAMING` in `preview-release.py`; nel debug, in `preview.sh`, le ultime 300
  righe scelte così, ma senza gli eventi di Android, `am_` e `wm_`, né chi dice di quello in cui la ricerca può guardare),
  perché va su un ramo pubblico e serve a capire cosa si è rotto. Tutto quello che scrivono myGlass e il runtime del
  suo processo (etichetta `rionero.myglass`, le ultime 15 lettere del nome: lì c'è un `OutOfMemoryError`; non la riga che
  Android 15 vi scrive, sempre uguale, per ogni APK di un'altra app che myGlass ha lasciato, `DONE_WITH`, tolta da un terzo
  `grep`: un quinto delle righe della release, quasi metà delle 300 del debug), un crash di
  qualunque app, l'amica, e chi disegna per le app (etichetta `HWUI`, tranne i fotogrammi in ritardo: con Android 15
  Skia dice lì quello che non gli riesce; visto per una foto che non si legge, non per uno shader che la scheda grafica
  rifiuta. Una quarantina di righe per gruppo sono le due che ogni app dell'emulatore scrive quando parte, `Unknown
  dataspace 0` e `Failed to initialize 101010-2 format`: non dicono niente). Di Android, le righe che nominano myGlass
  (o l'amica, il cui nome comincia così) di chi dice cosa succede ai suoi processi, alle sue attività e finestre, allo
  sfondo che è e ai suoi widget, e a quello in cui la ricerca può guardare (notifiche, musica, app, domande di Android,
  ruolo della Home); e di Plancia. Nessun altro: `uiautomator` scrive ogni nodo che salta, con le sue parole
  (`AccessibilityNodeInfoDumper`, una riga su otto il 27 dicembre 2026), `adbd` i comandi dello script (con Android 17
  ne restano quasi sempre due, che hanno nel comando la fine del log; 19 in `start`, che chiede spesso
  `logcat -d -s myGlass:I`), e tastiera, compilatore, scorciatoie, scatti e Indietro di ogni finestra erano più di metà
  del resto: il log è da un quarto a sette decimi di prima (in byte, nelle corse intere con la 17 della 0.7.0 e della 0.8.0:
  `collections` 0,25, `pins` 0,63, `start`, che ha due controlli in più, 0,71; `messages`, con Android 17, aveva 1967
  righe, i due gruppi che ne sono nati 470 e 442). Lo scelgono sul telefono due `grep`: prima quello di chi nomina
  myGlass, che ha meno da provare su ogni riga, poi quello di chi scrive: nell'ordine contrario «the logs, at the end»
  prendeva da 13 a 29 s, e così da 4 a 13 nella corsa intera con la 17 (27 dicembre 2026). Chi aggiunge un'etichetta la
  mette lì, se dice cosa è andato storto e niente di quello che si scrive o si vede;
  `crash-others.txt`, quello che è caduto e non è myGlass
  (un'app o uno strumento dell'emulatore: può essere il motivo di un `not seen`); `appwidget.txt`, quello che
  Android dice dei widget (`dumpsys appwidget`): quali offre ogni app, quali tiene per myGlass. `log-first-run.txt`
  ha ogni activity che parte, finisce o viene rifatta al primo avvio, e perché. Se va storto qualcosa prima dei
  controlli di un gruppo (l'installazione, il primo avvio) c'è una riga in più col nome del gruppo, e la foto
  `<gruppo>-not-ready.png`. Una riga così, `FAIL`, anche dopo i controlli, se nel `log.txt` del gruppo Android scrive che
  myGlass ha tenuto un tasto o un tocco più di 4 s (`WAITED`, `kept_waiting`: le righe `InputDispatcher … spent … ms
  processing` che le nominano, che Android scrive da 2 s in su). Con la 15 ce ne sono in ogni corsa, dove l'emulatore è più
  carico: nelle corse intere della 0.8.0 76 e 53 (da 2002 a 3448 ms, una trentina in `house`), una con la 17 (2697 ms), 24 in
  quella della 0.7.0 con la 15 (fino a 2567 ms). La riga dice quante, la più lunga e la sua ora in `log.txt`; il tasto no.
- Quanto dura è in `timings.txt`: ogni controllo, ogni gruppo, tutta la corsa. Una corsa dura quanto il suo gruppo più
  lungo e altri 5-8 minuti, per compilare l'APK (il 26 dicembre 2026 da 2 minuti e mezzo a 5 e mezzo) e preparare
  l'emulatore, se nessun gruppo aspetta una macchina. Nelle corse intere di quel giorno, una con Android 15 e una con
  la 17, lanciate insieme a una del debug: `sources-seen` e `house-trust` poco più di 12 minuti con Android 15 (743 e
  728 s: passano i 12 di `ROOM`, e la corsa l'ha detto), 8 e mezzo e 10 con la 17; `messages` fino a 11 e mezzo,
  `search` e `resize-seen` fino a 10 e mezzo, `house` e `pins-actions` fino a 9 e mezzo, `focus` e `home` fino a 9,
  `look`, `start`, `folders-seen`, `shape-panes`, `pins` e `pins-seen` fino a 8 e mezzo, `phone`, `memory`,
  `memory-long`, `guests` e `resize` fino a 8, `house-seen` fino a 7 e mezzo, `folders` e `shape` fino a 7,
  `shape-seen` e `focus-seen` fino a 6 e mezzo, `sources` fino a 6, `shape-pages` fino a 5 e mezzo, `published-photo`
  5, `published` 3 (4 se la versione pubblicata conosce i widget delle altre app); `browser`, lanciato a parte, 7 e
  mezzo; `space`, lanciato da solo, 5 con Android 15 e 7 con la 17; `web`, lanciato da solo, 3 con Android 15 e 2 e mezzo
  con la 17; `playing` (27 dicembre 2026) 6 con tutti e due (fino a 358 e 370 s); `dots` e `dots-space`, lanciati da
  soli lo stesso giorno, 6 e mezzo e 3 con Android 15 (378 e 170 s), 7 e 3 con la 17 (402 e 159 s); `dots-seen`, con le
  Home sopra le foto e `dots-window`, 7 con Android 15 e 7 e mezzo con la 17 nelle corse intere della 0.8.0 (428 e 461 s).
  Con la stanza e le persone (corse del 26 dicembre, sera, su `feature/house-rooms`): `house` 10 e mezzo con
  Android 15 e 8 con la 17 (631 e 463 s; con `house-rooms` dentro era arrivato a 809 s su una macchina lenta, e ora quel
  controllo sta in `house-board`), `house-board` 4 (233 e 221 s), `house-people` 6 (358 e 321 s), `house-seen` 12 con
  Android 15 su una macchina lenta (724 s) e 7 e mezzo con la 17. Con gli impegni (corse del 27 e 28 dicembre su
  `feature/agenda`): `events` da 4 e mezzo a 7 minuti con Android 15 (282-427 s) e 4 e mezzo con la 17 (263-273 s), `events-more` 4
  (242-257 s, e 248-251 con la 17), `events-seen` da 8 a 12 con Android 15 (494-712 s, quasi tutti di `events-themes`) e 7 e
  mezzo con la 17 (445 s); con la pagina in ebraico, dal 28 dicembre, 9 con Android 15 (554 s) e 10 con la 17 (600 s), e una
  volta 14 con Android 15 (858 s, 785 di `events-themes`, su `fix/own-calendars`), e 762 s con la 17 nella corsa intera della 0.8.1
  (52251311103), con le ultime foto `not seen`: da lì quelle da destra e al 200% sono in `events-seen-more`. `plan` 730 s con
  Android 15 e 573 con la 17 (`feature/new-events`): un controllo in più va in `plan-more`. Col widget degli impegni (corse del 27 dicembre su `feature/agenda-widget`): `agenda` 4 (225-239
  s con Android 15, 255 con la 17), `agenda-more` 7 (397-419 s, e 441 con la 17). Senza calendari (corse del 28 dicembre su
  `fix/own-calendars`): `events-none` 4 con Android 15 (237-243 s) e 4 e mezzo con la 17 (280 s), `events-none-seen` da 3 a 3
  e mezzo (186-217 s) e 4 con la 17 (250 s). Su una macchina lenta un gruppo dura anche un quarto di
  più (una volta `look` 12 minuti e mezzo, dove ne voleva 10). Uno dopo l'altro gli stessi controlli vorrebbero quasi
  quattro ore.
  Dal 27 dicembre 2026 `search`, `sources-seen` e `house-trust` sono divisi in due, perché passavano i 12 minuti (`search` fino
  a 789 s con Android 15): `search` e `search-allowed` (dalla domanda dei contatti in poi), `sources-seen` e `messages-seen`
  (che mette lui nella rubrica chi ha scritto un SMS, come faceva `sources-themes`), `house-trust` e `house-strangers`, ognuno
  dei due ultimi con il suo controllo del log in fondo. La sera anche `messages` (905 s con Android 15 su una macchina lenta,
  nella corsa intera della 0.7.0) e `house-seen` (fino a 771 s con Android 15): `messages` tiene `sms`, `notes` e
  `messages-once`, e `messages-more` il resto, che comincia dove i primi due lasciano la ricerca, per la via corta
  (`messages_on`); ognuno ha in fondo il suo controllo del log. `house-seen` ha le foto della casa sotto Chiaro, Scuro e Carta,
  `house-seen-more` quelle sopra una foto scura, anche coi caratteri al 200%. Lanciati da soli su `feature/last-checks`, con
  Android 15 e con la 17: `messages` 508 e 450 s, `messages-more` 429 e 439, `house-seen` 455 e 319, `house-seen-more` 340 e
  363. `space-pin`, un gruppo suo, 483 s con Android 15 e 508 con la 17, e 567 con Android 15 da quando anche
  `space-pin-letters` spegne e riaccende il telefono (222 s suoi, erano 152; 28 dicembre 2026); una volta con la 17
  1230, su una macchina lenta già
  al primo avvio di myGlass (42 s invece di 15): `space-pin` ci ha messo 950 s invece di 224, e `space-pin-search` non è
  partito prima dei 20 minuti. Così quelli con le app vere, che partono solo col loro nome e
  arrivavano a 1148 s (`apps-widgets`) e 1068 (`apps-sizes`): ora `apps-widgets` e `apps-sizes` hanno i widget delle prime due
  pagine, `apps-widgets-more` e `apps-sizes-more` quelli delle ultime due, ognuno sulla sua pagina di sempre (la foto di una
  pagina è quella di prima: le pagine vuote prima delle loro sono tenute come aggiunte da una mano, se no la Home le chiude,
  `fitted`, e i widget finiscono su un'altra pagina), e `apps-glass` solo i tre che guarda, l'agenda, il calendario e la
  batteria. Ogni gruppo dà qualcosa da mostrare solo alle sue app (`real_things`) e mette sulla Home solo i loro widget
  (`real_put`): per tutti e diciassette ci volevano da 350 a 450 s prima di qualunque controllo. Il 27 dicembre, con Android
  15 e 17: `search` 296 e 395 s, `search-allowed` 486 e 452, `sources-seen` 295 e 316, `messages-seen` 486 e 326,
  `house-trust` 346 e 365, `house-strangers` 206 e 271, `apps-widgets` 410 e 521, `apps-widgets-more` 580 e 615,
  `apps-glass` 284 e 326, `apps-sizes` 428 e 476, `apps-sizes-more` 560 e 589: tutti sotto i 12 minuti.
  Le app di musica (corse del 27 dicembre 2026 su `feature/search-players`): `players` da 6 e mezzo a 7 con Android 15
  (386-432 s) e 6 con la 17 (367 s), `players-bad` da 5 e mezzo a 6 e mezzo (322-395 s) e 6 (356 s), `players-seen` da 5
  a 6 (308-356 s) e 6 e mezzo (388 s).
  Le note (corse del 28 dicembre 2026 su `feature/notes`), con Android 15 e 17: `jot` 452 e 308 s, `jot-more` 420 e 384,
  `jot-fails` 425 e 435, `jot-seen` 540 e 514, `jot-seen-more` 426 e 600, `apps-notes` 296 e 303.
  Tutto insieme (corse del 28 dicembre 2026 su `feature/nine-together`), con Android 15 e 17: `together` 391 e 468 s,
  `together-seen` 332 e 421, `together-page` 493 e 448, `together-new` 474 e 470.
  I gruppi sono ottantuno, senza quelli che partono solo col loro nome (`BY_NAME`), e GitHub dà venti macchine alla
  volta, anche a più corse insieme: in una corsa intera almeno sessantuno aspettano che altri finiscano. Il 26 dicembre con
  Android 15 hanno aspettato in undici, fino a 11 minuti, e la corsa è durata 29; con la 17, pronta un minuto dopo,
  hanno aspettato tutti, da 6 a 23 minuti, e la corsa è durata 38.
  Nelle corse intere della 0.7.0 (27 dicembre 2026, una con Android 15 e una con la 17, lanciate con quella del debug e
  quella delle app vere, e altre in corsa) due gruppi hanno passato i 12 minuti, che ora sono divisi: `messages` con Android 15
  (905 s; con la 17 647) e `space` con la 17 (787 s, con dentro `space-pin`, che ne prendeva 198; con la 15 575). Poi, con
  Android 15, `house` 666 s, `search` 611, `house-trust` 607,
  `folders-seen` 586, `home` 579, `resize-seen` 554, `pins-actions` 544, `look` 542, e gli altri sotto i 9 minuti;
  `house-board` e `house-people` poco più di 4, `web` 3 e mezzo. Con la 17 nessun altro oltre gli 11 minuti e mezzo
  (`house-seen` 693 s). Le macchine erano poche per tutte: con Android 15 i gruppi hanno aspettato fino a 67 minuti,
  compresi i 6 della build, e la corsa è durata un'ora e mezza; con la 17 fino a 35, e un'ora.
- **Aggiungere un controllo**: in `timings.txt` si cerca un gruppo che abbia posto. Un gruppo è pensato per 12
  minuti al massimo (`ROOM`): se li passa la corsa avvisa, e dopo 20 (`LIMIT`) non comincia nessun altro suo
  controllo, e quelli rimasti sono `not seen`. Si scrive la funzione in `preview-release.py` (`raise Wrong` è
  `FAIL`, `raise Unseen` è `not seen`, il testo che restituisce va accanto all'esito), la sua riga in `STEPS` sotto
  quel gruppo e il suo nome qui sopra. Un nome dato a due cose dello script ferma la corsa prima che cominci, e dice
  quale (`twice`): due rami che ne aggiungono uno uguale si uniscono senza conflitto, e vale solo l'ultimo. Così una foto
  chiamata come un controllo: quella della fine del controllo le va sopra. Può contare su quello che i controlli prima di
  lui hanno lasciato in quel gruppo, mai su un altro gruppo. Se nessuno ha posto, una riga `group("nome", OPENED)` ne
  comincia uno nuovo (`OPENED`: myGlass aperta la prima volta, Scuro scelto nel benvenuto e il benvenuto chiuso;
  `A_GUEST`: un widget di un'altra app sulla Home; `A_FRIEND`: l'amica installata, con le sue conversazioni; `TO_PLAY`: l'amica installata e basta;
  `A_HOUSE`: con la sua casa, già accesa; `A_JOT_HOUSE`: con una casa che scrive note, accesa, e dove vanno le note non scelto; `A_JOT`: lo
  stesso, con l'elenco Note scelto per la via corta; `A_PLAYER`: l'amica app di musica, spenta per la ricerca; `A_PLAYER_ON`: accesa per la via corta; `A_CAR`: l'amica come myCar; `CAR_YES`: il sì sulla sua scheda):
  costa un emulatore, non tempo. Mentre ci si lavora si lancia solo quel gruppo; tutta la corsa una volta, alla
  fine. Un controllo che apre la ricerca da «Cerca» lo fa con `search_door()`: una ricerca chiusa senza arrivare a niente
  torna per cinque minuti con le sue parole («Tieni la ricerca», `ricerca.md`), e lei la pulisce con la X.
- **Un'impostazione nuova** va anche in `CHOSEN` di `preview-release.py`, con un valore diverso da quello di
  partenza, insieme alla novità che la porta: la versione pubblicata non la conosce ancora e la lascia (lo dice la
  riga di `published-home`), dalla Release dopo l'aggiornamento non la può perdere senza che si veda. Se una versione
  sposta o rinomina di proposito qualcosa in `settings.json`, `published-settings` è `FAIL` finché lo script non sa
  dov'è finito. La misura della Home è nella Home che lo script le dà (`MEASURE`), con una pagina vuota tenuta e la
  seconda pagina come quella del tasto Home (`PAGES`), e una versione che non le conosce le lascia come una scelta che
  non conosce. C'è anche il blocco: l'ultimo controllo del gruppo, il solo che modifica la Home col dito, prima la
  sblocca dal suo menu. In `DARK_PHOTO` non va: `published-photo` è il telefono di chi non ha toccato quasi niente.
- **Quando esce una Release** la versione da cui cominciano `published` e `published-photo` cambia da sola: si lanciano
  quei due gruppi su `main` (`only`: `published published-photo`) e si leggono le righe di `published-home` e di
  `photo-home`, che dicono da quale versione a quale e cosa la versione pubblicata non ha tenuto di quello che le è stato
  dato. Delle schermate della versione pubblicata lo script
  non sa niente: chiude col tasto Indietro quella della prima volta, scrive le scelte in `settings.json` e lascia che
  sia lei a riscriverlo, riconosce i riquadri dai nomi; lo sfondo lo imposta dalla schermata di Android. Se un gruppo è
  `not seen` il motivo dice dove si è fermato, prima dell'aggiornamento: se la versione pubblicata salva in un altro
  modo si correggono `CHOSEN`, `DARK_PHOTO` e `MADE`. È `not seen` anche su un ramo più vecchio di lei (Android
  non torna indietro): ci si unisce `main`. Quella corsa su `main` lascia l'APK pubblicato nella cache di Actions, dove
  lo trovano tutti i rami: GitHub conta ogni download, e così le prove non ne aggiungono (la cache scade dopo 7 giorni
  senza corse).
  Dopo quella corsa si aggiungono i file di quella versione a quelli che i test rileggono: su un ramo suo,
  `.claude/compiti/saved.sh v0.5.0` (il tag della Release) li scrive col codice di quel tag. Se salva qualcosa che la
  versione prima non salvava non scrive niente e dice cosa: ogni cosa vuole un valore in `Saved.kt`, lì accanto. La Home
  (`0.5.0-home.json`) la prende da quella corsa, che per questo vuole il gruppo `published`: se non c'è lo dice.
- Quando i controlli stavano tutti in un emulatore solo, dei widget delle altre app si è tolto per il tempo: il
  force-stop a parte (lo copre l'aggiornamento), le foto dei riquadri sotto Ambra e della scheda della misura sotto
  Carta, un riquadro che aspetta tolto col suo tasto in modifica. Provati nelle quattro corse del 23 dicembre 2026,
  prima di `system-colours`; ora il posto per rimetterli c'è.
- Sei cose dell'emulatore (Android 15). Quello che si scrive in un campo si manda una lettera per comando
  (`type_in`): quelle di un solo `input text` hanno tutte l'ora della prima, e Android butta quelle vecchie di 10
  secondi. E col cursore che lampeggia lo schermo non è mai fermo per `uiautomator`: prima di leggerlo un dito muove
  l'elenco, e la tastiera se ne va (`begin_to_scroll`). Il suo `grep -E` cade (SIGSEGV in `regexec`) quando il pattern
  ha un insieme tra parentesi quadre e una riga ha un byte non ASCII: nei pattern mandati all'emulatore niente
  `[...]` (`keep_log`). Con `-i` ogni lettera diventa un insieme, e la libreria C di Android 15 guarda ogni byte sopra 127
  oltre 512 MB più in là della tabella dell'insieme (`regex2.h` di bionic: `ch < NC` con un numero negativo; corretto in
  Android 16, `(unsigned)ch < NC`): `grep -i` cade (SIGSEGV in `mstep`; sui file di myGlass in
  `cache/oat_primary/x86_64/base.art`, che scrive ART) o legge quello che c'è lì e trova quello che non c'è. Chi cade non
  trova niente: fino al 26 dicembre 2026 `messages-quiet` su Android 15 passava senza aver letto quei file, e una volta
  è caduto con una lista vuota (51997987073). I file si leggono qui (`kept_by`; `messages-quiet` li copia in un momento e
  ne guarda i byte), e il `grep` dell'emulatore resta solo come testimone (`messages-quiet.txt`). Dalla 0.9.0 un file può avere quello che è
  stato scritto, uno solo: `no_backup/recent.json`, le ultime ricerche. Casa, impegni e app di musica lo guardano con una regola sola
  (`kept_nowhere`): lì ci sono solo parole che qualcuno ha scritto (`all_typed`), e niente di quello che è stato trovato; per messaggi, note,
  impegni nuovi e widget nemmeno quelle. La finestra della
  tastiera resta al suo posto da due a quattro secondi dopo che non si vede
  più: un dito che scende lì nel frattempo è suo, myGlass non lo riceve mai, e lo dice solo il log di Android
  (`Touched window was removed: … InputMethod`; `dumpsys input` dice chi ha il tocco). Nella Preview di debug la
  pagina in più della Home in modifica così non girava, tre corse su cinque il 24 dicembre 2026: ora quel dito viene
  prima che la ricerca scenda (`preview.sh`). Il widget del suo Calendario cade da solo appena ha un evento da
  mostrare, in qualsiasi Home (una `NullPointerException` in `CalendarAppWidgetModel.kt:236`, `getString(...) must not be
  null`, in `crash-others.txt` dei gruppi con le app vere): non serve a provare niente. Così BatteryBot Pro, tra le app vere,
  appena il suo widget viene messo (`ForegroundServiceStartNotAllowedException`: avvia da dietro un servizio in primo piano).
  Di quello che sta in parte sotto altro `uiautomator` dice solo il pezzo che resta fuori, e il centro di
  quel pezzo non è il suo: il tasto di Oggi, coperto in alto dalle icone, sembrava 6 dp più in basso, e un dito «a 20 dp»
  da lui lo toccava (`resize-leave`, 25 dicembre 2026). Nel suo primo fotogramma una Home appena avviata non sa quanto
  sono alte le barre di Android, e tutto è più in su: una lettura dello schermo può durare tre secondi e cominciare lì. Chi
  conta i punti da un riquadro letto subito dopo un avvio, o confronta dove sta, lo chiede a `placed` o a `settled`, che ne
  vogliono due letture uguali (`resize-seen`, 26 dicembre 2026).
- La tacca del telefono, e con lei una barra di stato alta il doppio, la dice ad Android l'emulatore appena partito. Se
  in quel momento `adb root` chiude adb si perde (tre gruppi su dodici in una corsa del 25 dicembre 2026), e in quella
  corsa ogni Home ha altre celle. La chiede anche `cutout` (`ui.py`), che guarda quanto è alta la barra e se è rimasta
  bassa chiede ancora: com'è andata lo dice la riga `The status bar is …` nel log del lavoro. La barra di Android 17
  riguarda la tacca solo quando cambia qualcosa di Android, non della sua interfaccia: `cutout` accende anche i gesti di
  navigazione, che ogni corsa vuole.
- Una sfumatura con più di tre colori (un `Brush` con quattro punti) fa morire l'emulatore della Preview mentre Aspetto è
  sullo schermo: `The emulator does not answer any more`, in sei gruppi di due corse del 25 dicembre 2026, per l'ombra sotto
  il pallino dei cursori. A un telefono vero non succede, ma qui dopo non si prova più niente: al più tre colori, o due
  sfumature una sull'altra (`Knob` in `ui/Kit.kt`).
- Nell'emulatore le animazioni delle app sono spente (lo fa da sé l'azione che lo avvia): un movimento di Compose è
  già finito al suo primo fotogramma. Uno che lì si interrompe, e su un telefono non porta da nessuna parte, nella
  Preview arriva lo stesso: così `widget-ready` passava anche quando la Home non andava alla pagina del widget. Un
  controllo a cui questo importa le riaccende per il tempo di un tocco (`tap_moving`), e non di più: mentre la Home in
  modifica trema `uiautomator` non trova niente.
- L'emulatore ha 4 core e 6 GB, tutto quello che ha il runner: con la metà le app di Android si bloccano e le loro
  finestre coprono le nostre. Disegna circa un fotogramma al secondo: gli scorrimenti di prova durano 1500 ms o
  più, e una foto si scatta quando due di fila sono uguali. Uno scorrimento che arriva in ritardo può passare per un
  dito fermo e spostare un riquadro: nel debug una pressione lunga vale due secondi (`long_press_timeout`), e
  `ui.py hold` ne tiene quattro.
- Dalla 0.1.0 myGlass gira su un telefono vero. L'emulatore non giudica la fluidità né le animazioni: quelle, la
  luce che segue il telefono e la torcia si giudicano lì. Di un'app che si apre restano le foto
  `apps-open-*-1…5`, scattate con Android dieci volte più lento (`transition_animation_scale`): solo da guardare.
  L'emulatore ha Android 15, che un'app la apre in un altro modo da Android 16 e 17 (`telefono.md`): quelle foto non
  dicono cosa si vede su un telefono di oggi. Dei widget delle altre app l'emulatore ha solo quelli delle app di
  Android: quelli di tutti i giorni (meteo, musica, note) li hanno i gruppi con le app vere, `apps-widgets` e
  `apps-sizes`; quelli che vogliono un server (Home Assistant) si provano sul telefono.
