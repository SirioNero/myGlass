# CLAUDE.md — myGlass

myGlass porta su GrapheneOS temi di vetro (linee pulite, rilievi, trasparenze), una schermata Home e un
creatore di widget. Obiettivo dell'utente: avvicinare GrapheneOS alla linea di iOS, con più stile.

Rispondi sempre in **italiano**. Codice, commenti e commit in inglese.

## Regole

- Niente root, niente ADB, niente Shizuku: solo quello che Android offre a qualunque app. È la condizione
  per stare bene su GrapheneOS.
- Niente permesso `INTERNET`, niente Google Play Services, niente librerie proprietarie (F-Droid).
- Chiedere prima di aggiungere una dipendenza o un file con licenza propria.
- Niente asset, nomi, icone o sfondi di Apple: somiglianza di stile, disegni nostri. "Liquid Glass" e
  "iOS" non vanno nel nome dell'app né nelle schermate.
- Le chiavi di firma non vanno mai nel repository.
- Un tema e un widget sono file di dati: aggiungerne uno non deve richiedere codice
  (`docs/THEMES.md`, `docs/WIDGETS.md`).
- Ogni testo in `values/` (inglese) e `values-it/` (italiano).
- Un ramo per compito; `main` compila sempre.
- Tenere aggiornato questo file.

## Com'è fatto

- `theme/` temi e cursori (Kotlin puro, con test). `glass/` shader AGSL, sfondo sfocato, luce.
- `home/` griglia, gesti, dock, libreria app. `widget/` modello, disegno, editor. `system/` sfondo di Android.
- Il vetro: `assets/shaders/glass.agsl`. La Home disegna lei lo sfondo, perché Android non lascia leggere i
  pixel dietro un'app; così un pannello costa solo qualche lettura di texture. In AGSL `pow` di un numero
  negativo non è definito, e `cast` è una parola riservata.
- Tutto il telefono: `system/GlassWallpaper.kt` è uno sfondo animato (fermo) che in `onComputeColors` dice ad
  Android i tre colori `system` del tema; Android ci costruisce i colori di impostazioni rapide,
  Impostazioni e app con colori dinamici. Android prende i colori nuovi quando lo schermo si spegne (verificato
  nell'emulatore, Android 15): lo sfondo invece cambia subito.
- Mai cambiare i modificatori del nodo che un dito sta trascinando: il gesto viene annullato.
- Limiti di Android senza root: la forma della tendina, delle notifiche, delle Impostazioni e delle altre app
  non si cambia; il passaggio chiaro/scuro di sistema lo fa solo l'utente.
- Un'app si apre dal rettangolo della sua icona, non dell'intera cella (`home/IconBox.kt`,
  `ActivityOptions.makeClipRevealAnimation` in `Apps.launch`): è l'animazione che Android dà a una Home senza i
  permessi di sistema. Dal tasto Vai della ricerca e dalle azioni rapide del menu un'app si apre senza.

## Prossimi passi

Widget delle altre app (`AppWidgetHost`), cartelle, numeretti delle notifiche, altri temi.

Difetti noti:
- Ripristinando un backup su un telefono nuovo, le icone delle app non ancora reinstallate spariscono dalla Home
  dopo 2 secondi (`MainActivity.kt`).
- Con due icone dello stesso pacchetto, un cambio di icona può far seguire quella sbagliata (`apps/Follow.kt`).

## Build

- Gradle 9.3.1 (wrapper), AGP 9.1.1, Kotlin 2.4.0, compileSdk/targetSdk 37, minSdk 33, Java 21.
- La sessione cloud di Claude non raggiunge il Maven di Google: si compila con GitHub Actions.
  - **Build** a ogni push (non su `design/**`).
  - **Preview** su `design/**` o a mano: emulatore, una foto di ogni schermata in ogni tema, tutto sul ramo
    `ci/preview` insieme all'APK (`git fetch origin ci/preview`). Lo script è `.github/preview.sh`.
    Con `variant: release` prova invece l'APK della release (R8, chiave usa e getta) con `.github/preview-release.py`: esiti in `checks.txt`.
  - L'emulatore disegna circa un fotogramma al secondo: gli scorrimenti di prova durano 1500 ms o più, e una foto
    si scatta quando due di fila sono uguali. `only: library` prova solo l'elenco delle app, in metà tempo.
  - Non ancora provato su un telefono vero (fluidità, luce che segue il telefono, torcia).
- Finché il repository è privato i minuti di Actions sono contati, e ogni job ne costa almeno uno: una Preview ne usa
  una decina, una Release poco meno.
- Il debug (`.dev`) si apre su una schermata precisa con
  `am start -n …/.MainActivity --es theme monokai --es screen look|gallery|editor|edit`.
- Versione: solo `versionName` in `app/build.gradle.kts`, X.Y.Z con Y e Z fino a 99; `versionCode` si ricava da lei
  (1.2.3 = 10203).
- **Release** sui tag `v*` (tag = "v" + `versionName`): controlla versione e chiave, compila la release senza firma,
  la firma, la controlla e pubblica solo `myGlass.apk`, quello che prende Obtainium. Se la Release del tag c'è già
  (fatta dalla pagina di GitHub) ci mette l'APK, se no la crea. Lanciata a mano fa tutto tranne pubblicare: è la prova
  dei secret. I controlli sono in `.github/release.sh` (versione, chiave, certificato e `versionCode` della Release
  prima); ogni errore dice cosa fare.
- I job della Release sono quattro, ognuno su una macchina sua: `precheck` e `sign` hanno la chiave e non eseguono
  Gradle né leggono cache; `build` esegue Gradle senza secret; `publish` è il solo che scrive nel repository. Un APK
  passa da un job all'altro come artifact di un giorno, con lo SHA-256 come output del job: se non coincidono la corsa
  si ferma.
- **`[skip ci]` mai sul commit che si tagga**, in nessun punto del messaggio (vale anche per `[ci skip]`, `[no ci]`,
  `[skip actions]`, `[actions skip]`): GitHub non fa partire la Release e non lo dice. Si rimedia mettendo il tag su
  un commit senza quella scritta.
- Firma: la chiave, la stessa di myCar, arriva dai secret `KEYSTORE_BASE64`, `KEYSTORE_STORE_PASSWORD`,
  `KEYSTORE_KEY_ALIAS`, `KEYSTORE_KEY_PASSWORD`; la usa `apksigner` dopo la build, Gradle non la vede.
  `keystore.properties` serve solo a chi compila a casa. Cambiare chiave vuol dire che chi ha già l'app non può più
  aggiornarla.
- Le build `.dev` hanno la chiave di debug tenuta nella cache di Actions (`~/.android/debug.keystore`). AGP la creava in
  `~/.config/.android`, perché sui runner c'è `XDG_CONFIG_HOME`: ora l'azione `apk` fissa `ANDROID_USER_HOME`. La cache è
  di un ramo o di `main`, e scade dopo 7 giorni senza corse: allora la build nuova non si installa sopra la vecchia. A
  repository pubblico quella chiave è di tutti.
- Le azioni di GitHub si fissano allo SHA del commit, con la versione in un commento.
- In `.claude/agents/` ci sono gli agenti (sviluppo, prove, rilascio, revisione); il coordinatore si avvia con
  `claude --agent coordinatore`.
- Sfondi: `python3 tools/wallpapers/make_wallpapers.py` (serve `skia-python`) li ridisegna da `bands.sksl`.
- Caratteri: Inter (OFL, `licenses/Inter-OFL.txt`), ridotti a latino, greco e cirillico con `pyftsubset`.
