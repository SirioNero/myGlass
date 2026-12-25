# Compito: la misura di un widget si cambia trascinando angoli e lati

Riscritto il 25 dicembre 2026. Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md` (regole comuni),
`CLAUDE.md` del ramo da cui parti (tutto: regole, com'è fatto, Build; con più cura "Movimenti", "Perché mentre qualcosa si
muove…", "La misura della Home", "Widget delle altre app") e `.claude/agents/sviluppo.md`. L'aspetto della cornice è la voce
E36 di `.claude/compiti/estetica.md`; quello che cambia nella Home in modifica è V9 (parte 2, non tua).

- Ramo: `feature/resize`. Parte da dove dice il coordinatore (se `feature/clean-look` e `perf/memory` non sono ancora in
  `main`, da `origin/feature/clean-look`); quando in `main` ci sono, unisci `origin/main`, e comunque prima della consegna.
  Lavori nel tuo worktree, solo su quel ramo.
- Tuoi: in `home/` `GuestTile.kt` (`GuestSize`, che sparisce), `Gestures.kt`, `HomeScreen.kt`, `HomeLayout.kt`, `Hands.kt`,
  `HomeState.kt`, `TileMenu.kt`, `FolderIcon.kt`, `OpenFolder.kt`, `Folder.kt` e file nuovi (la cornice sta in un file suo, le
  sue regole in un altro, puro); `guest/Guest.kt` (`Wants`) e `guest/Guests.kt` dove si dice la misura a un widget;
  `ui/Motion.kt`; i testi; `docs/WIDGETS.md`; `.github/preview-release.py`; `CLAUDE.md`. La versione e il README no.

## Perché

L'utente, il 24 dicembre: "Anche i widget devono essere regolabili selezionando gli angoli o i lati e trascinando la loro
dimensione, non regolando dei numeri". Oggi la misura si cambia da una scheda con più e meno (`GuestSize`), e solo per i
widget delle altre app: quelli di myGlass hanno la misura del loro file. Usa myGlass su un telefono vero, coi gesti di
navigazione di Android e uno schermo a 120 Hz. Il suo metro è l'iPhone: lì in modifica ogni widget ha un arco nell'angolo in
basso a destra, che si prende e si trascina.

## Cosa deve vedere e poter fare

1. **Si capisce da solo.** Con la Home in modifica ogni widget che può cambiare misura (di myGlass o di un'altra app) ha
   un piccolo arco nell'angolo in basso a destra: un tratto solo che segue la curva del riquadro. Si prende e si trascina
   subito, senza passare da un menu.
2. **La cornice.** Un tocco su un widget con la Home in modifica, o "Ridimensiona" nel suo menu (ora anche per quelli di
   myGlass), lo sceglie: attorno ha un filo nell'accento con otto punti, quattro agli angoli e quattro a metà dei lati
   (E36: filo 1.5 dp col raggio del riquadro; punti pieni di 10 dp con un bordo di 2 dp; solo i quattro angoli dove un lato
   è di una cella; dischi piatti, nessun vetro). Ogni punto si prende da 48 dp. Un punto che non può muoversi non c'è. Un
   secondo tocco su un widget di myGlass già scelto apre l'editor, che resta anche nel menu ("Modifica widget").
   La cornice c'è per un widget alla volta.
3. **Trascinare.** Il lato o l'angolo preso va col dito punto per punto. Il lato opposto resta dov'è: da sinistra e
   dall'alto il widget cresce verso sinistra e verso l'alto. Un angolo cambia larghezza e altezza insieme.
   - Quando il lato passa la metà di una cella il widget prende le celle nuove, con una molla corta, e un colpetto della
     vibrazione lo dice. Quello che si vede è sempre la Home che si avrà lasciando lì: anche gli altri riquadri vanno al
     posto nuovo sotto gli occhi, e tornano al loro se il dito torna indietro.
   - Per questo la Home di prova si calcola **sempre da quella di quando il dito è sceso**, mai da quella di prova di
     prima, con una funzione pura; si salva una volta sola, quando il dito si alza. Un gesto annullato (Android che si
     riprende il tocco, Indietro, il tasto Home) lascia tutto com'era.
   - Lasciata, la cornice arriva alle sue celle con una molla che parte dalla velocità del dito.
   - Oltre un limite il lato cede poco e sempre meno (come un elastico, non più di una ventina di dp), e torna.
4. **Quello che c'è intorno** fa posto come quando si posa un riquadro (`put`, `nearest`), ma **nella stessa pagina**: se
   anche uno solo non ci troverebbe più posto, il lato si ferma prima. Allargare un widget non manda mai niente su
   un'altra pagina. La regola è pura (`HomeLayout`), con test.
5. **Limiti**: la griglia che la Home ha (la misura si passa, non è una costante); per un widget di un'altra app quello che
   dichiara (`Wants`), anche quando cresce da sinistra o dall'alto; per uno di myGlass da 1×1 a tutta la pagina. Una
   cartella resta alle sue due misure, dal menu, senza cornice né arco.
6. **Il widget dentro.** Uno di un'altra app sa la misura nuova (`OPTION_APPWIDGET_SIZES`) quando il dito si alza, o si
   ferma nelle celle nuove per un terzo di secondo: non a ogni passaggio, e mai a ogni punto. Tra una misura e l'altra
   quello che mostra si tende nel disegno. Per uno di myGlass la misura è anche nel suo `WidgetSpec` (`w`, `h`): guarda
   `replace`, che oggi la riprende da lì, e `widget/Stock.kt`, che rinnova i widget di serie mai modificati: uno solo
   ridimensionato resta uno di serie, e deve rinnovarsi con la misura che ha. `stands` (chi ha la lastra) non si rifà
   mentre il dito trascina, come per un riquadro in mano.
7. **I bordi dello schermo.** Coi gesti di navigazione, un dito che parte vicino al bordo e va verso il centro è
   "Indietro". Le maniglie vicine a un bordo lo chiedono per sé (`systemGestureExclusion`: Android ne concede 200 dp per
   lato, e solo finché servono: solo le maniglie che ci sono, non tutta la cornice). Senza, metà dei widget larghi non si
   potrebbe stringere da sinistra.
8. **Uscire**: un tocco fuori, Indietro, girare pagina, cominciare a spostare un riquadro, l'elenco o la ricerca che si
   aprono, il tasto Home. Uscendo dalla cornice con Indietro la Home resta in modifica, se c'era. La scheda coi numeri
   non c'è più, e nemmeno le sue scritte.
9. **TalkBack, Voice Access e tastiera**: sul widget le azioni "Più largo", "Più stretto", "Più alto", "Più basso" (solo
   quelle possibili), che dicono la misura nuova ("3 per 2"). La cornice non è l'unico modo.
10. Con la Home bloccata niente arco, niente cornice, niente "Ridimensiona", niente azioni di misura.

## Come si costruisce

- Le regole in Kotlin puro, prima di tutto il resto: quale lato, fin dove (limiti del widget, della griglia, dei vicini), a
  quante celle corrisponde un punto del dito, la Home che ne viene. Poi una prova a tappeto (migliaia di trascinamenti a
  caso su Home piene, da ogni lato e angolo, in ogni misura della griglia, con widget che hanno limiti a caso): niente
  perso, niente uno sull'altro, niente fuori dalla griglia, il lato opposto fermo, andata e ritorno nello stesso gesto è la
  Home di prima. Una da cui partire: `.claude/compiti/FuzzFolders.kt`.
- Un nodo solo per tutta la cornice, che decide lui quale maniglia è stata presa: un nodo che un dito tiene non esce dalla
  composizione e non cambia modificatori. Vale anche per l'arco: chi comincia da lì deve poter trascinare senza che il suo
  nodo cambi quando compare la cornice.
- La posizione della cornice si legge solo dove si piazza e si disegna: a ogni punto del dito non si ricompone niente. Quando
  le celle cambiano la Home si ricompone una volta, e va bene. Nessuno shader in più.
- La misura della Home (`home/Shape.kt`) e quello che ricorda di sé (`was`, `sure` in `HomeLayout.kt`): un widget
  ridimensionato è stato mosso da una mano, e i vicini che hanno fatto posto no: guarda come fa `put` oggi e scrivi cosa
  succede tornando alla griglia di prima.

## Quello che resta della revisione delle cartelle

Trovato da un revisore indipendente, non ancora corretto. Ognuno col suo test dove la regola è pura. Si fa per primo.

- `Gestures.kt`, `guestGestures`: la stessa correzione già fatta in `tileGestures` (efcb1b6): `isConsumed` letto prima di
  `consume()`, poi `giveUp()`. Un tocco che Android si riprende non deve valere come un dito che si alza.
- `FolderIcon.kt`, `rememberMinis`: una guardia per misure non positive.
- `Hands.kt`, "Rimuovi dalla cartella" e "Separa": a pagina piena mandano le app in un'altra pagina senza andarci né dirlo;
  `addToHome` ci va: fai uguale.
- `OpenFolder.kt` e `Folder.kt`: un nome incollato di oltre 40 caratteri è ignorato in silenzio, e con un a capo se ne vede
  una riga. Si taglia a 40 e gli a capo diventano spazi.
- `HomeLayout.arranged` e `Hands.shift`: il posto è contato tra le app visibili, ma `folder.apps` può averne di nascoste
  (profilo chiuso): spostando in fondo può finire un posto prima.
- Preview, se c'è posto nei gruppi `folders` e `folders-seen`: `folder-moves` non controlla che la cartella si sia aperta
  mentre misurava, `folder-out` che si chiuda con l'app in mano, `folder-themes` di aver rimesso l'app al suo posto.
- Solo sospetti, da verificare prima di toccare: un nome scritto si perde se il processo viene chiuso prima della
  conferma; nelle lingue da destra a sinistra la cartella si aprirebbe dal lato opposto. Se non sono veri, scrivilo.

## Prove

- Build verde. Preview della release: `host-resize` riscritto (una maniglia trascinata davvero, come fanno i controlli che
  trascinano un'icona; il widget sa la misura nuova: `dumpsys appwidget`), un widget di myGlass ridimensionato dall'arco e
  da un lato sinistro, che resta così dopo un force-stop, coi vicini al posto che la regola dice; un gesto annullato che
  lascia la Home com'era; dal lato sinistro coi gesti di navigazione accesi (`cmd overlay enable
  com.android.internal.systemui.navbar.gestural`) il widget si stringe e la Home resta in modifica. In un gruppo che ha
  posto (`timings.txt`), o in uno nuovo.
- Foto della cornice e dell'arco sotto Chiaro, Scuro e Carta, e sopra una foto chiara e una scura; con un widget 1×1, uno
  largo quanto la pagina, uno di un'altra app; una a metà del trascinamento, col dito fermo. **Guardale con Read**: la
  cornice è bella? I punti si vedono su ogni sfondo? L'arco si nota senza disturbare?
- Solo il tuo gruppo mentre lavori; alla fine tutta la corsa una volta (Android 15), e il tuo gruppo con `guests` anche con
  `inputs[api]=37.0`.
- `CLAUDE.md`: la voce "Misura" dei widget delle altre app diventa quella di tutti i widget; i gruppi e i controlli nuovi.

## Come lavorare

Commit piccoli, uno per modifica logica, push quando compila. Prima le correzioni della revisione, poi le regole pure, poi
la cornice, poi l'arco, poi le azioni per chi non trascina, poi i controlli. Se una scelta è dubbia scegli la più semplice
che resta bella, e scrivila nel resoconto. Un difetto fuori dal compito non si corregge: si segnala.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse di Actions coi loro esiti; quali foto guardare;
cosa non hai potuto provare e cosa va provato sul telefono vero.
