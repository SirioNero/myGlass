# Quello che myGlass fa fuori dalla sua Home, e cosa Android non lascia fare

- Tutto il telefono: `system/GlassWallpaper.kt` è uno sfondo animato (fermo) che in `onComputeColors` dice ad
  Android fino a tre colori; Android costruisce dal primo i colori di impostazioni rapide, Impostazioni e app con
  colori dinamici. Il primo è l'accento scelto a mano, se no il colore più presente della foto messa come sfondo, se
  no il primo `system` del tema (`systemColours` in `theme/SystemColours.kt`, pura, con test): i grigi Android li
  scarta. Solo il primo è detto com'è: gli altri, che sono solo altre scelte in "Sfondo e stile", sono spostati di
  un soffio nel rosso e nel blu (di solito un livello su 255, al massimo quattro, otto vicino agli estremi), che
  nessuno vede. Il servizio dei temi di GrapheneOS da dicembre 2026 tiene il colore che ha finché è ancora, bit per
  bit, tra quelli che riceve (letto nel sorgente, non visto su un telefono), e nessuna app sa quale ha: così un
  colore che è stato primo non è mai tra gli altri, senza dover ricordare niente. E quando il telefono si avvia
  Android rilegge i colori che ha scritto nell'ordine di una `HashMap`: lo spostamento fa venire gli altri dopo il
  primo anche lì (`place`; nella 0.1.1 cinque temi su nove tornavano con un altro colore).
  Android chiede i colori a uno sfondo che parte solo se non ne ha (da Android 16 QPR1, letto nel sorgente e visto
  nell'emulatore con la 17; prima sempre): dopo un aggiornamento di myGlass o un riavvio del telefono ha quelli di
  prima e non chiede, quindi ogni motore dice i suoi da sé quando parte. Li scrive su disco ogni volta che il
  servizio dello sfondo si collega, non quando cambiano.
  Quando la tavolozza cambia Android non rifà la Home, e quello che c'è aperto resta aperto: `MainActivity` dice di
  prendersi i colori da sé (`assetsPaths` in `configChanges`; vale anche per la barra di navigazione, non per la
  grandezza dei caratteri). I colori si dicono ad Android quando l'utente lascia Aspetto, non a ogni prova, o tutto il
  telefono cambierebbe a ogni tema toccato (`GlassWallpaper.choosing`; un selettore aperto da Aspetto, per una foto o un
  file, è ancora Aspetto: `Phone.asked`). Lo dice la pagina (`HoldColours` in `ui/LookScreen.kt`) e non il gruppo "Su tutto
  il telefono": un gruppo chiuso non è composto, e i colori partirebbero a ogni tocco. Così il benvenuto, che ne ha una copia
  sua. Android 15 li prende subito solo per
  uno sfondo appena impostato, poi quando lo schermo si spegne (visto nell'emulatore); lo sfondo invece cambia subito.
  La metà del giorno che Aspetto mostra mentre si sceglie il tema della notte di giorno, o il contrario (`HomeState.half`),
  è solo della pagina: lo sfondo di Android segue la modalità vera del telefono (`GlassWallpaper.dark`, dalla sua
  configurazione) e non sa niente di lei, quindi provarla non cambia né lo sfondo né i colori del telefono.
- La scheda "Su tutto il telefono" di Aspetto legge lo stato dal telefono (`system/Phone.kt`, regole pure in
  `system/Reach.kt`) e non dice mai quello che non ha letto: dov'è lo sfondo; se i colori sono arrivati, stimato
  dalla tinta di `system_accent1_500`; da dove Android prende i colori, da `theme_customization_overlay_packages`
  di `Settings.Secure`, che un'app può leggere (visto con Android 15: senza, quelle righe non ci sono).
  «Imposta» accanto a «Home predefinita» chiede ad Android come il benvenuto, con un launcher suo e non quello dello sfondo:
  dopo due no e «non chiedere più» Android risponde no da sé, subito e senza mostrare niente, e una risposta arrivata in meno
  di `ANSWERED_UNASKED` (`unasked` in `ui/Welcome.kt`) apre la sua pagina delle app per la Home. Se no il tasto non farebbe
  niente.
  `dumpsys wallpaper` di Android 15 dice di chi è lo sfondo e dove, non i suoi colori: quelli si leggono nel log e
  nel dump di System UI (`ThemeOverlayController`), come fa il controllo `system-colours` della Preview
  della release. "Apri" chiede "Sfondo e stile" all'app `com.android.wallpaper`, che lo è in AOSP e in GrapheneOS (letto
  nel sorgente): dove ha un altro nome Android mostra l'elenco delle app che impostano uno sfondo.
  Accanto a «Colori di sistema» tre dischi di 16 dp coi colori che il telefono ha adesso (`Phone.accents`:
  `system_accent1/2/3_500`), riletti con il resto quando Android cambia la configurazione, cioè quando prende colori nuovi.
  È un gruppo che si apre (`Fold`), e accanto al titolo dice quante cose restano da fare (`toDo` in `system/Reach.kt`, con
  test: essere la Home, starle dietro, dare i colori; non quello che Android fa da sé quando si blocca lo schermo), o «A
  posto», solo se il telefono ha detto che i colori sono arrivati (`allSet`): se non lo dice accanto al titolo non c'è niente. È
  già aperto se la pagina si apre con qualcosa da fare o da sapere, come che il telefono non lo dice (`toSee`); da lì in poi lo
  apre e lo chiude solo un tocco, o se ne andrebbe sotto gli occhi di chi ha appena finito.
- Da Android 16 una Home senza i permessi di sistema non sceglie l'animazione con cui si apre un'app: quella chiesta
  con `ActivityOptions` vale per un'activity che si apre dentro un task; un'app che parte dalla Home è un task, e a
  un task Android la dà solo con `START_TASKS_FROM_RECENTS` (`shouldApplyAnimOptionsToTask` in `Transition.java`:
  letto nel sorgente di Android 16 e 17, non visto su un telefono). Lì l'apertura di un'app la può muovere solo
  quello che la Home disegna da sé.
- Limiti di Android senza root: la forma della tendina, delle notifiche, delle Impostazioni e delle altre app
  non si cambia; il passaggio chiaro/scuro di sistema lo fa solo l'utente.
- Se un aggiornamento arriva mentre myGlass è sullo schermo, Android 17 può riavviarla dall'APK che non c'è più e poi
  chiedere di nuovo quale Home usare (nell'emulatore una volta su otto, mai con la 15): cade prima del suo codice, che non
  può farci niente. Con Obtainium davanti c'è Obtainium; per questo la Preview aggiorna con le Impostazioni aperte.
- Aprendo un'app myGlass chiede ad Android di farla uscire dal rettangolo della sua icona, non dell'intera cella
  (`home/IconBox.kt`, `ActivityOptions.makeClipRevealAnimation` in `Apps.launch`; non dal tasto Vai della ricerca
  né dalle azioni rapide del menu). Android 13, 14 e 15 la fanno entrare intera, da più in basso e mezza
  trasparente, senza il ritaglio sull'icona (visto nell'emulatore con la 15, `apps-open-home-1.png`; letto nel
  sorgente per le altre due); da Android 16 la richiesta non vale per un'app (vedi sopra), che si apre come ha
  sempre fatto.
