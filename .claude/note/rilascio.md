# Versioni, firma, Release, sfondi e caratteri

- Versione: solo `versionName` in `app/build.gradle.kts`, X.Y.Z con Y e Z fino a 99; `versionCode` si ricava da lei
  (1.2.3 = 10203).
- **Release** sui tag `v*` (tag = "v" + `versionName`): controlla versione e chiave, compila la release senza firma,
  la firma, la controlla e pubblica solo `myGlass.apk`, quello che prende Obtainium. Se la Release del tag c'è già
  (fatta dalla pagina di GitHub) ci mette l'APK, se no la crea. Lanciata a mano fa tutto tranne pubblicare: è la prova
  dei secret. I controlli sono in `.github/release.sh` (versione, chiave, certificato e `versionCode` della Release
  prima); ogni errore dice cosa fare. Le novità di una versione stanno in `docs/releases/vX.Y.Z.md`, in italiano e in
  inglese: se sulla pagina della Release non c'è scritto niente ce le mette il workflow, dopo l'APK; un testo scritto
  dall'utente resta il suo, com'è. Senza quel file la corsa a mano si ferma, quella di un tag avvisa e l'APK esce lo
  stesso.
- **Cosa può l'APK**: `.github/apk_guard.txt` ha i permessi, i componenti esportati, quelli chiusi che hanno un permesso (è
  così che un'app prende notifiche, schermo o VPN, senza un `uses-permission`) e le app che myGlass vede (`<queries>`), anche
  delle librerie, uno per riga col suo perché. Ogni Preview della release e ogni Release lo confrontano con l'APK: di più,
  di meno o senza protezione è rosso. L'elenco cambia solo con un commit che dice perché; un permesso in più, o uno di
  quegli accessi, col sì dell'utente. `INTERNET` c'è solo per i risultati del web chiesti con un tocco (decisione
  dell'utente, 26 dicembre 2026), e `apk_guard.py` non lo rifiuta più da sé.
- **R8** riduce e rinomina solo la release, con le regole di Android e le nostre (`app/proguard-rules.pro`, ognuna col suo
  perché). Quello che si lancia tiene il nome della sua classe: il log dice il tipo di un errore (`javaClass.simpleName`), e
  «The copy can't be read: bm1» non lo capiva nessuno (`LogTest`; nella release lo guarda `look-copy`). Quei nomi pesano
  meno di 9 KB (3.599.532 byte di codice contro i 3.590.592 della 0.7.0, con dentro anche le rifiniture dei menu): sopra i
  50 si passerebbe a una parola fissa per tipo. Quanto pesa il codice lo dice ogni corsa di `search-download-icon`, al byte.
- I job della Release sono quattro, ognuno su una macchina sua: `precheck` e `sign` hanno la chiave e non eseguono
  Gradle né leggono cache; `build` esegue Gradle senza secret; `publish` è il solo che scrive nel repository. Un APK
  passa da un job all'altro come artifact di un giorno, con lo SHA-256 come output del job: se non coincidono la corsa
  si ferma.
- **`[skip ci]` mai sul commit che si tagga**, in nessun punto del messaggio (vale anche per `[ci skip]`, `[no ci]`,
  `[skip actions]`, `[actions skip]`, e per una riga `skip-checks: true` tra quelle in fondo, come `Co-Authored-By:`):
  GitHub non fa partire la Release e non lo dice. Si rimedia mettendo il tag su un commit senza quella scritta.
- Una Release fatta dalla pagina di GitHub, come col link di `STATO.md` (`releases/new?tag=…`), è già pubblica quando il
  workflow ci mette l'APK: va finché le Release immutabili (nelle impostazioni del repository) sono spente. Accese, a una
  Release pubblicata non si aggiunge più niente, e `publish` si ferma lì: allora si manda solo il tag, e la Release la fa
  il workflow da sé, da bozza, con l'APK prima di pubblicarla.
- Firma: la chiave, la stessa di myCar, arriva dai secret `KEYSTORE_BASE64`, `KEYSTORE_STORE_PASSWORD`,
  `KEYSTORE_KEY_ALIAS`, `KEYSTORE_KEY_PASSWORD`; la usa `apksigner` dopo la build, Gradle non la vede.
  `keystore.properties` serve solo a chi compila a casa. Cambiare chiave vuol dire che chi ha già l'app non può più
  aggiornarla.
- Le build `.dev` hanno la chiave di debug tenuta nella cache di Actions (`~/.android/debug.keystore`). AGP la creava in
  `~/.config/.android`, perché sui runner c'è `XDG_CONFIG_HOME`: ora l'azione `apk` fissa `ANDROID_USER_HOME`. La cache è
  di un ramo o di `main`, e scade dopo 7 giorni senza corse: allora la build nuova non si installa sopra la vecchia.
  Il repository è pubblico: quella chiave è di tutti.
- Le azioni di GitHub si fissano allo SHA del commit, con la versione in un commento. Sono tutte per Node 24 (dal 27 dicembre
  2026): di una fatta per Node 20 GitHub avvisa in ogni corsa, e la fa girare con Node 24 lo stesso.
- In `.claude/agents/` ci sono gli agenti (sviluppo, prove, rilascio, revisione, ed estetica, il direttore artistico, che
  guarda le foto e non cambia il codice); il coordinatore si avvia con `claude --agent coordinatore`.
- Sfondi: `python3 tools/wallpapers/make_wallpapers.py` (serve `skia-python`, che su una macchina senza schermo vuole anche
  `libEGL.so.1`, dal pacchetto `libegl1`) li ridisegna tutti, da `bands.sksl`
  (Chiaro, Scuro, Monokai) e da `sheets.sksl` (Ambra, Duna, Laguna, Carta, Alba, Velluto): quelli che ci sono già
  escono identici byte per byte. Un tema nuovo: `docs/THEMES.md`; `BuiltInThemesTest` controlla ogni file di
  `assets/themes`, e la Preview fotografa da sola Home, elenco delle app, ricerca e Aspetto di ogni tema dopo i primi
  tre (gruppo `themes`), e quello che dà al telefono (gruppo `phone`): blocco schermo, impostazioni rapide,
  Impostazioni. Android del primo colore `system` tiene solo la tonalità e la schiarisce: arancione, rosso e rosa
  lì si somigliano, e si vede solo in quelle foto (`system-quick-<id>.png`).
- Caratteri: Inter (OFL, `licenses/Inter-OFL.txt`), ridotti a latino, greco e cirillico con `pyftsubset`.
- **La pagina su GitHub**: `README.md` in inglese e `README.it.md` in italiano, uguali in quello che dicono (`BinksTest` legge i due). Le
  novità di una versione vanno nella sua Release (`docs/releases/`); sulla pagina si cambia solo quello che non è più vero, nelle due lingue.
  Le foto: Preview della release coi sei gruppi `readme-…` di `.github/preview-release.py` (partono solo col loro nome; frasi e dati in
  `PAGE_SAYS`) su un ramo col codice da taggare, Android 17; poi `readme-photos.py`. Cosa fa ogni gruppo: `prove-controlli.md`.
