# CLAUDE.md — myGlass

myGlass porta su GrapheneOS temi di vetro (linee pulite, rilievi, trasparenze), una schermata Home e un
creatore di widget. Obiettivo dell'utente: avvicinare GrapheneOS alla linea di iOS, con più stile.

Rispondi sempre in **italiano**. Codice, commenti e commit in inglese.

## Regole

- Niente root, niente ADB, niente Shizuku: solo quello che Android offre a qualunque app. È la condizione
  per stare bene su GrapheneOS.
- Il permesso `INTERNET` solo per i risultati del web chiesti con un tocco (decisione dell'utente, 26 dicembre 2026): li
  chiede un file solo, `search/Web.kt`, e `NetworkTest` guarda che nessun'altra parte di myGlass usi la rete
  (`.claude/note/ricerca-web.md`). Niente Google Play Services, niente librerie proprietarie (F-Droid).
- Il permesso `RECORD_AUDIO` solo per la voce della ricerca, che Android chiede quando la si accende (sì dell'utente, 28 dicembre
  2026): ascolta il riconoscimento scelto nel telefono, e con lui parla un file solo, `search/Ears.kt` (`HearingTest`). myGlass non
  tiene il suono, e di quello che si dice niente nel log (`.claude/note/ricerca-voce.md`).
- Un permesso in più si chiede prima all'utente. `.github/apk_guard.txt` ferma l'APK che ne ha uno non scritto lì.
- Chiedere prima di aggiungere una dipendenza o un file con licenza propria.
- Niente asset, nomi, icone o sfondi di Apple: somiglianza di stile, disegni nostri. "Liquid Glass" e
  "iOS" non vanno nel nome dell'app né nelle schermate.
- Le chiavi di firma non vanno mai nel repository.
- Quello che uno scrive, cerca o riceve, e i nomi delle persone, non vanno mai nel log né a un'altra app: vedi le note della
  ricerca. Di un file dell'utente che non si legge nel log va solo il tipo dell'errore (`LogTest`).
- Un tema e un widget sono file di dati: aggiungerne uno non deve richiedere codice
  (`docs/THEMES.md`, `docs/WIDGETS.md`).
- Ogni testo in `values/` (inglese) e `values-it/` (italiano).
- Un ramo per compito; `main` compila sempre.

## Le note: leggere quella della parte che si tocca

Perché una cosa è fatta così, e cosa si rompe a cambiarla, sta in `.claude/note/`, una nota per argomento. **Prima di toccare o
giudicare una parte si legge la sua nota, tutta**; le altre no. Quando la parte cambia si aggiorna la nota nello stesso ramo:
quello che è vero adesso, non la storia, che sta in git. In questo file si scrive solo una regola che vale per tutti.

| Si tocca | Nota | Da non rompere |
|---|---|---|
| il vetro, un movimento, la fluidità | `vetro.md` | Mentre un dito o una molla muove qualcosa niente si ricompone e non nasce nessuno shader: uno stato che cambia a ogni fotogramma si legge solo dove si piazza e si disegna. Distanze e molle solo in `ui/Motion.kt`. Dentro un vetro niente è un vetro |
| immagini, livelli, la pagina Misure | `memoria.md` | Niente immagine grande quanto lo schermo senza una ragione scritta: una schermata sbiadisce con `fades`, mai con `fadeIn` o un'`alpha`. Chi tiene un'immagine la segna con `held`, e la lascia |
| lo sfondo e i colori del telefono, l'apertura di un'app | `telefono.md` | I colori si dicono ad Android quando l'utente lascia Aspetto, non a ogni prova |
| Aspetto, le altre pagine, tasti e segni | `pagine.md` | Una pagina sta su un piano e non ha vetri. L'accento pieno è della sola cosa da fare. Un dito ha 48 dp |
| le icone delle app, i pallini delle notifiche | `icone.md` | Si disegnano una volta, lontano dal main thread |
| le cartelle | `cartelle.md` | Le regole stanno in tre punti puri: `HomeLayout`, `Landing`, `Unfold` |
| siti, contatti e azioni sulla Home | `scorciatoie.md` | Solo `Pins` ne parla con Android. Nomi e id mai nel log |
| griglia, dock, modifica, misura dei widget | `griglia.md` | Un'altra misura non perde niente, e quella di prima ridà la Home di prima |
| sfondo, foto, colori sopra una foto | `sfondo-e-velo.md` | Quello che sta sulla Home ha l'inchiostro della Home, quello che la copre del tema (`OnHome`, `OverHome`) |
| widget di myGlass e delle altre app | `widget.md` | Il vetro solo dove senza non si legge. Quello che il widget di un'altra app rompe si ferma in `GuestView` |
| elenco delle app, raccolte, spazio privato | `elenco.md` | Di uno spazio privato chiuso non si sa niente e non si dice niente |
| copia in un file, riavvii, due `MainActivity` | `attivita.md` | Una copia torna tutta o niente |
| la ricerca | `ricerca.md` | Una lettera risponde nello stesso fotogramma; niente di quello che si vede si sposta sotto il dito |
| luci, stanze e persone della casa | `ricerca-casa.md` e `docs/SOURCES.md` | Un'azione di casa la fa solo una mano sul suo tasto |
| SMS e notifiche | `ricerca-messaggi.md` | Niente di quello che c'è scritto va nel log, su disco, in una copia |
| gli impegni del calendario | `impegni.md` | Spenti non si legge niente, nemmeno all'avvio. Solo `READ_CALENDAR`, mai scritto. Di un impegno niente nel log, su disco, in una copia |
| un impegno scritto a parole nella ricerca | `ricerca-scrivere.md` | Meglio niente che il giorno sbagliato. `Written` capisce e dice con che cosa, `Plan` decide se la scheda c'è |
| una nota scritta nella ricerca | `ricerca.md` e `ricerca-casa.md` | Esce solo con un tocco sulla riga che dice dove va. «Scritta» si dice solo quando chi la riceve ha risposto di sì |
| app da scaricare | `ricerca-scaricare.md` | L'elenco di F-Droid si rifà prima di ogni versione |
| risultati del web | `ricerca-web.md` | Il web si chiede solo con un tocco |
| la voce della ricerca | `ricerca-voce.md` | Ascolta solo con la ricerca aperta, una frase alla volta, dopo un tocco o con «Ascolta appena apro Cerca». Dopo una frase non parte niente da solo. Con `SpeechRecognizer` parla solo `search/Ears.kt` |
| `.github`, un controllo, una corsa | `prove.md` | Una corsa verde può avere controlli `not seen`: si legge `checks.txt` |
| un controllo della release che c'è già | `prove-controlli.md` | È lungo: si cerca il nome del controllo con `grep` |
| versione, firma, Release | `rilascio.md` | `[skip ci]` mai sul commit che si tagga |

I difetti che si conoscono sono in `difetti.md`: prima di segnalarne uno si guarda lì.

## Com'è fatto

- `theme/` temi e cursori (Kotlin puro, con test). `glass/` shader AGSL, sfondo sfocato, luce. `ui/` le pagine e i pezzi comuni.
- `home/` griglia, gesti, dock, elenco delle app. `widget/` modello, disegno, editor. `system/` sfondo di Android.
- `apps/` le app, le icone, le scorciatoie, lo spazio privato.
- `guest/` i widget delle altre app (`Guest.kt` è Kotlin puro, con test: celle, limiti, cosa ridare ad Android).
- `search/` la ricerca. `notices/` le notifiche delle altre app, per chi le vuole. `events/` gli impegni del calendario. `playing/` quello che suona.
- Le regole sono in file di Kotlin puro, con test, senza Android; chi parla con Android è un file a parte.

Vale per tutti:

- Mai cambiare i modificatori del nodo che un dito sta trascinando: il gesto viene annullato.
- Uno scorrimento che aspetta (`scrollToItem`) un dito già giù lo rifiuta, e l'effetto che lo ha chiesto finisce lì per
  sempre: dove l'effetto deve restare si chiede e basta (`requestScrollToItem`), o si lancia a parte. Lo stesso per le
  pagine della Home (`requestScrollToPage`): e verso una pagina appena nata `animateScrollToPage` non si muove nemmeno.
- Il vetro mette in rilievo qualcosa, dove serve; non è la cornice di ogni riquadro (l'utente, 25 dicembre 2026).
- Quello che si vede passa sotto gli occhi del direttore artistico (agente `estetica`) prima di entrare in `main`.

## Build

- Gradle 9.3.1 (wrapper), AGP 9.1.1, Kotlin 2.4.0, compileSdk/targetSdk 37, minSdk 33, Java 21.
- La sessione cloud di Claude non raggiunge il Maven di Google: si compila con GitHub Actions, e GitHub si usa solo con
  `gh api`. **Build** parte a ogni push (non su `ci/**` né su `design/**`).
- **Preview** prova l'app negli emulatori. Senza `variant` fa le foto del debug, con `variant=release` i controlli sull'APK della
  release; `only` prende uno o più gruppi, `api=37.0` è Android 17 (se no 15):
  `gh api -X POST repos/SirioNero/myGlass/actions/workflows/preview.yml/dispatches -f ref=<ramo> -f 'inputs[variant]=release' -f 'inputs[only]=home look'`.
  I risultati vanno sul ramo `ci/preview-<ramo>` (ogni carattere strano diventa `-`), riscritto a ogni corsa; una corsa nuova ferma
  quella in corso dello stesso ramo. Mentre si lavora si lancia solo il gruppo che serve. Il resto è in `prove.md`.
- I rami `ci/…` sono pesanti (foto e APK): non si scaricano tutti. Un file solo si legge con
  `gh api -H 'Accept: application/vnd.github.raw' 'repos/SirioNero/myGlass/contents/checks.txt?ref=ci/preview-<ramo>'`.
- Il debug (`.dev`) si apre su una schermata precisa con
  `am start -n …/.MainActivity --es theme monokai --es screen look|licenses|measures|gallery|editor|edit`. Con
  `--ei graphics <MB>` la pagina Misure fa come se Android contasse quei MB di immagini, dove non ne conta
  (l'emulatore).
- Versione: solo `versionName` in `app/build.gradle.kts`; `versionCode` si ricava da lei. Il resto è in `rilascio.md`.

## Il lavoro in corso

È in `.claude/STATO.md`, coi compiti in `.claude/compiti/`. Gli agenti sono in `.claude/agents/`; il coordinatore si avvia con
`claude --agent coordinatore`.
