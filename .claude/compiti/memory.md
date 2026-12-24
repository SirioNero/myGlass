# Compito: la memoria

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md` (regole comuni), `CLAUDE.md` (tutto: regole, com'è
fatto, Build) e `.claude/agents/sviluppo.md`.

- Ramo: `perf/memory`, da `origin/main`. Lavori nel tuo worktree, solo su quel ramo.
- Tuoi: quello che la misura indica (di solito `glass/`, `apps/AppIcon.kt`, `home/`, `guest/GuestView.kt`,
  `system/GlassWallpaper.kt`), `ui/MeasuresScreen.kt` e `ui/Measures.kt`, `.github/preview.sh` e
  `.github/preview-release.py` per misurare, `CLAUDE.md`. La versione e il README no.

## Perché

L'utente ha mandato la pagina Misure del suo telefono (0.3.0, Android 17, schermo a 120 Hz, tema Chiaro): **"Memoria in
uso 879 MB, 582 di immagini"**. Quel 582 è `summary.graphics` di `Debug.MemoryInfo`: memoria della scheda grafica, cioè
immagini caricate, livelli e superfici. Per una Home è da tre a cinque volte troppo: su un telefono vuol dire altre app
chiuse da Android mentre si torna alla Home, ed è il contrario di "super migliorativo al livello di prestazioni". Gli altri
numeri di quella pagina sono buoni (609 fotogrammi in 10 secondi, 9 in ritardo, 0 Home rifatte, 0 shader creati) e non
devono peggiorare: di solito 9,3 ms per fotogramma, a 120 Hz, dove ce ne sono 8,3.

## Cosa fare

1. **Misura prima di toccare.** Nell'emulatore (debug e release): `dumpsys meminfo io.github.sirionero.myglass` (le righe
   Graphics, GL mtrack, EGL mtrack, Native Heap), `dumpsys gfxinfo io.github.sirionero.myglass` (livelli, cache, memoria
   della GPU), e in app quello che serve per sapere chi tiene cosa: quante immagini e di che misura (sfondo, copie
   sfocate, icone, foto dei widget, anteprime dei temi in Aspetto), quanti livelli (`graphicsLayer`,
   `rememberGraphicsLayer`, `CompositingStrategy.Offscreen`) e di che misura, e quando nascono. Misura con: Home appena
   avviata; dopo aver aperto e chiuso l'elenco delle app; dopo Aspetto (la riga dei temi, "Regola"); dopo una cartella
   aperta; con un widget di un'altra app; dopo cinque minuti di uso. L'emulatore ha uno schermo più piccolo di un telefono
   di oggi: conta in pixel e fai la proporzione (quello dell'utente è a 120 Hz, e ha circa 4 milioni di pixel).
2. **Scrivi la tabella**: chi tiene quanto, dal più grosso. Sospetti da guardare per primi, nessuno verificato: lo sfondo
   tenuto intero più volte (uno per tema provato in Aspetto? uno per `MainActivity`? quello dello sfondo animato
   `GlassWallpaper` nello stesso processo?), le copie sfocate a misura piena, l'elenco delle app composto una volta con un
   livello per icona, i livelli delle pagine della Home, le icone tenute più grandi di come si disegnano, immagini
   `HARDWARE` mai lasciate, Aspetto che resta in memoria dopo che è stato chiuso.
3. **Togli i più grossi**, uno per commit, e dopo ognuno rimisura. Regole: un'immagine si tiene alla misura a cui si
   disegna; quello che non è sullo schermo e si rifà in fretta si lascia andare (`onTrimMemory`, e quando la Home lascia
   lo schermo); un livello a tutto schermo deve avere un motivo scritto. Niente che faccia nascere shader, ricomporre la
   Home o saltare un fotogramma mentre qualcosa si muove: `measures` deve restare `ok`.
4. **La pagina Misure** dice anche da dove viene la memoria, in due o tre righe che un non tecnico può fotografare e
   mandare (per esempio: sfondo, icone, livelli), così la prossima foto dal telefono dice di più.
5. **Un controllo** nella Preview della release che fallisce se la memoria delle immagini passa un tetto ragionevole
   dopo un giro di Home, elenco, Aspetto e ritorno (il tetto lo scegli dai numeri, con un margine, e lo scrivi in
   `CLAUDE.md`).

## Prove

Build verde, test per i conti puri. Nel resoconto la tabella prima/dopo, in MB e in pixel, coi comandi usati. Quello che
l'emulatore non può dire (120 Hz, la memoria vera di un telefono) scrivilo come "da guardare sul telefono": l'utente
rimanda la foto delle Misure dopo l'aggiornamento.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse coi loro esiti; la tabella; cosa non hai
potuto provare.
