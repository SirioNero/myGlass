# I lavori che aspettano, dopo la 0.9.0 (28 dicembre 2026)

Cinque lavori, in ordine. I primi tre erano cominciati e sono stati fermati alle 18:10 UTC, quando l'utente ha chiesto di passare a un nuovo
coordinatore: quello che c'è è sui rami, e nessuno ci scrive più. Il testo intero dato alle squadre è negli script di `launch/` sul ramo
`design/coordinator-tools` (`STATO.md`, «Gli strumenti»).

## 1. La voce, primo pezzo: «la testa» (per la 1.0.0) — `feature/voice-words`

**In `main` dal 29 dicembre 2026** (8aef702d). Dopo, sul ramo `feature/voice-clock`: timer e sveglie come si dicono (`STATO.md`).

La ricerca capisce «dov'è [nome]», «accendi la luce in cucina», «timer di 10 minuti», «sveglia alle 7», scritti o detti. Disegno in
`design-1.0-head.md` (su quel ramo), regole nella nota `ricerca-scrivere.md` (lì sopra pure). **Scritto tutto**: codice, test (Build verde a
09efed29, corsa 52354081546), quattro gruppi di controlli, note (d50a8d8f). Nasce da `release/v0.9.0`: per prima cosa ci si unisce `main`.
Resta, in quest'ordine:
1. **Il permesso `SET_ALARM`**, a cui l'utente ha detto sì (`STATO.md`, «Permessi»): `com.android.alarm.permission.SET_ALARM` nel manifest, la sua riga
   in `.github/apk_guard.txt` col perché. Con quello l'orologio di Android avvia timer e sveglie dal tocco sulla scheda, e non si apre e basta. Il
   caso «un orologio che vuole un permesso che myGlass non ha» resta: `.ClockAsks` dell'amica (`tools/friend`) ne deve volere un altro, e `head-asks`
   si corregge; `ricerca-scrivere.md` e il disegno dicono ancora che il permesso non c'è.
2. **Le corse**, mai fatte: `head head-house head-seen head-seen-more` con Android 15 (`feature/voice-words`) e 17 (`feature/voice-words-17`, stesso commit),
   `variant=release`; e i gruppi di prima che quelle righe toccano (`search plan plan-more house house-people jot recent together together-page together-new`).
3. Chi non l'ha scritto rilegge la differenza; il direttore artistico guarda le foto; si corregge; in `main`.
Niente parte da solo: lo fa un dito sulla sua riga, mai il tasto Vai. Se la voce potrà avviare da sola un timer o una luce lo decide l'utente.

## 2. La voce, secondo pezzo: «le orecchie» (per la 1.0.0)

Si tocca il microfono accanto al campo, si parla, le parole si scrivono da sole nella ricerca, che resta uguale. Come, con quali servizi, cosa si vede e in
che passi: `design-1.0-voice.md`, provato su emulatori veri. L'utente ha detto sì al permesso **`RECORD_AUDIO`**: entra nel manifest insieme al codice che lo
usa, si chiede solo quando si accende la voce, ed è spento finché non lo si accende. Quello che si dice non esce dal telefono e non va mai nel log.
Prima serve il punto 52 di `after-0.9.md` (la riga della nota arriva dopo le altre quando le parole arrivano tutte insieme).

## 3. Le giornate piene (l'utente ha «tantissimi impegni, sincronizzati con baikal») — `feature/full-days`

**In `main` dal 29 dicembre 2026** (1b9fb891), dal disegno di `design-full-days.md`. Punti 1-5, 8, 17, 23-25 e 57 di `after-0.9.md`.
Cosa deve diventare vero: in una giornata la prima cosa è **la prossima con un'ora non ancora finita**, e quello che dura tutto il giorno sta in una riga sola
(«Tutto il giorno · …»), uguale nella ricerca, nell'Agenda e per TalkBack; la lista aperta si legge come una giornata, con le ore in colonna, e «impegni» è
diviso per giorno; un impegno che si ripete lo dice; al 200% un'ora non si taglia mai. Mai più lento con 6.600 impegni (`SearchEventsTest`).

## 4. Le foto della pagina su GitHub — `try/page-shots-0.9`, poi `feature/page-0.9`

Il testo di `README.md` e `README.it.md` dice già le cose della 0.9.0; le foto sono della 0.8.0. `try/page-shots-0.9` (5b776cfa) è `release/v0.9.0` con dentro
`try/page-shots`, scontri risolti: mancano le ricerche nuove nei gruppi `readme-…` («dentist» con la riga dei passati, l'impegno scritto, la nota per una lista di
casa, forse le ultime ricerche), la corsa con Android 17, il taglio con `readme-photos.py`, e un direttore artistico che non le ha fatte. Va in `main` solo `feature/page-0.9`.

## 5. La pagina «Ricerca», la scheda «Ho trovato myCar», e la solidità — non cominciati

- **La pagina «Ricerca»** è lunga cinque schermate, con più di sedici interruttori in fila, e quello che l'utente ha chiesto («Tieni la ricerca», «Ultime ricerche»)
  sta nella quinta: un disegno nuovo, che dica in un'occhiata cosa è acceso e abbia posto per «Timer e sveglie» e per la voce. **La scheda «Ho trovato myCar»**:
  angoli come quelli dello schermo, icone sovrapposte, capsule a righe pari, tre app al 200%. Punti 14, 35-37, 39, 46-48, 60, 62, 66-72.
- **La solidità**: punti 43, 12, 13, 16, 27, 28, 9, 10, 55, 31, e dei punti 30, 50, 56, 61 i controlli che non possono fallire.

Prima di tutto questo viene **quello che l'utente trova usando la 0.9.0** sul telefono: se è un guasto, una 0.9.1 da `release/v0.9.0`. Il 29 dicembre ha
trovato i brani con myCar e la voce italiana di myCar: il guasto è in myCar, e l'utente ha detto sì a metterli nella 1.0, senza 0.9.1 (`STATO.md`).
