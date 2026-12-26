# Compito: le cose piccole che si toccano ogni giorno

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md`, `CLAUDE.md` e `.claude/compiti/estetica.md`, capitoli 1, 2
e 9: i punti di quel capitolo che sono di questo lavoro sono scritti qui accanto a ogni voce.

- **Il lavoro è diviso in tre**, perché tocca file diversi e si può fare insieme. Ognuno nel suo ramo, da `origin/main`; alla fine si
  uniscono in `feature/small-things`, e lì si fa la corsa intera.
  - **Le mani**, ramo `feature/undo` (gemello `feature/undo-try`): voci 1, 2, 3 e 5. Tuoi: `home/Undo.kt` (nuovo), `home/HomeState.kt`,
    `home/Hands.kt`, `home/HomeScreen.kt` tranne `lettered`, `home/TileMenu.kt` (c'è anche `MenuCard`), `home/Beside.kt`,
    `home/OpenFolder.kt`, `home/Unfold.kt`, `home/SizeFrame.kt`, `apps/Pin.kt`, `apps/Pins.kt`, `guest/Guests.kt`, un segno in
    `ui/Glyphs.kt`.
  - **Gli occhi**, ramo `feature/small-looks` (gemello `feature/small-looks-try`): voci 8, 4, 6, 7 e 10, in quest'ordine. Tuoi:
    `home/GuestTile.kt`, `home/HomeSketch.kt`, `guest/Guest.kt`, `guest/Offers.kt`, `ui/Kit.kt` (il cursore), `ui/Fold.kt`,
    `WholePhoneCard` in `ui/LookScreen.kt`, `ui/PagesCard.kt`, `ui/WallpaperEditor.kt`, `system/Reach.kt`, `lettered` in
    `home/HomeScreen.kt`, `halo` in `ui/Theme.kt`, e i controlli `apps…` (vedi "Prove").
  - **Le icone**, ramo `feature/real-apps-fixes` (gemello `try/real-apps-fixed`): la voce 9 e tutto l'elenco in fondo. Le fa chi le ha
    già in mano. Tuoi: `apps/IconArt.kt`, `apps/Ground.kt`, `apps/CutOut.kt`, `apps/Sign.kt`, `theme/Plates.kt`; in `apps/AppIcon.kt`
    l'alone dei nomi è di «Gli occhi».
  - Di tutti: i testi, i test, gli script della Preview, `CLAUDE.md`. Se serve una riga in un file di un altro, falla e scrivilo nel
    resoconto.
- L'utente: «L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile»; «deve essere qualcosa di super migliorativo al
  livello di prestazioni e design». Usa Chiaro sopra una foto scura, i gesti, Android 17, 120 Hz.
- Una voce, un commit, che si toglie da solo. Nell'ordine scritto: se il tempo finisce, resta fuori l'ultima.
- Di nessuno dei tre: `search/*`, `home/Stage.kt`, `home/Library.kt`, `home/Sheet.kt` (li ha `feature/focus-next`); `glass/Cover.kt`,
  `widget/Stand.kt`, `home/Stands.kt`, il resto di `ui/Theme.kt`, la scheda di un tema e "Sfondo" in Aspetto, `widget/Editor.kt` (li ha
  `feature/dark-veil`); lo shader.

## Cosa fare

1. **«Annulla» mentre si modifica la Home** (punto 8). Il meno toglie con un tocco solo, e chi sbaglia deve ritrovare l'app nell'elenco,
   o ha perso le scelte di un widget. Nella barra di "Modifica Home" un segno, una freccia che torna (disegno nostro, in
   `ui/Glyphs.kt`), rimette la Home com'era prima dell'ultima cosa fatta; di nuovo, quella prima. Vale per tutto quello che fa una
   mano lì: togliere, spostare, una cartella nata, separata o portata via, la misura di un widget.
   - Il segno c'è appena si entra in modifica, spento finché non c'è niente da disfare: gli altri tasti non si spostano sotto un
     dito. Con lui le parole nella barra stanno ancora con la regola di adesso (`pillWide`): su 360 dp e coi caratteri al 200%.
   - La regola è pura, con test (`home/Undo.kt`): le Home di prima, al più venti, solo in memoria. Si butta tutto quando la modifica
     finisce, quando la Home lascia lo schermo, e quando la Home cambia per mano di altri (una copia rimessa, un'app che se ne va,
     quello che un'app chiede di aggiungere, un'altra griglia): una Home vecchia non deve mai portare via quello che è arrivato dopo.
     Non serve andare a cercare chi altro la cambia: i passi sanno com'era la Home dopo l'ultima mossa fatta da una mano, e se quella
     che c'è adesso è un'altra non valgono più. Chi la cambia con una mano passa da un punto solo in `Hands`, e una mossa è un passo
     anche quando scrive due volte (la cartella che nasce e poi riceve la sua parola, `kind`).
   - Quello che i passi tengono è di tutto il processo e non di una `MainActivity`, come i widget e le scorciatoie: sta in `MyGlass`.
   - **Il widget di un'altra app** torna ad Android (`leftover`, `Guests.tidy`) solo quando nessun passo lo tiene più: rimesso, è lo
     stesso, con le sue scelte. Vale anche per `Guests.check`, che toglie da `live` quello che non è sulla Home, e per chi guarda
     quando la Home cambia (`init`): devono guardare la Home **e** i passi. Se myGlass finisce nel mezzo, all'avvio dopo gli id che
     nessuno usa tornano indietro come oggi.
   - **Una scorciatoia** (`Pins`): Android smette di tenerla quando la Home non l'ha più, e un sito tolto non lo rimette nessuno. Quindi
     anche lei va detta ad Android solo quando i passi se ne vanno (`toPin`, `lostPins`, `settle`), e fino ad allora restano la sua riga
     in `pins.json` e il suo disegno; ma la ricerca non la trova (`onHome`). È il caso da provare per primo.
     La trappola: se myGlass finisce mentre un passo la tiene, all'avvio dopo sarebbe «risparmiata» per sempre (`sparedPins`: in
     `pins.json` e non sulla Home), cioè contata da Android e non mostrata a nessuno. Ma questa una mano l'ha tolta. Quindi la sua riga
     lo dice (un campo nuovo di `PinRecord`, falso di partenza, scritto quando lascia la Home), e all'avvio si lascia andare.
   - Rimessa una Home, si va alla pagina di quello che è tornato o si è mosso (`state.show`), se non è quella davanti.
   - I dischi, la cornice e gli archi seguono la Home che è tornata; «Annulla» con un dito che tiene qualcosa non fa niente.
   - La domanda prima di togliere una cartella resta. Fuori dalla modifica (il menu di un'icona) non cambia niente.
   - TalkBack: "Annulla l'ultima modifica". E **dopo «Togli»** (punto 9) una frase, "Tolto: nome", detta come la misura di un widget dopo
     ogni cambio (`says` in `home/SizeFrame.kt`).
2. **Il menu di un'icona dice di chi è** (punto 11). Quello che si tiene resta com'è, e tutto il resto si scurisce: un buco nell'ombra di
   `MenuCard`, con la forma dell'icona (`Shaped`) o la curva del riquadro, nel posto da cui si calcola dove sta il menu (`seen`). Un
   disegno solo, che si fa meno e più scuro mentre si disegna come adesso (`ModulateAlpha`): nessuna immagine grande quanto lo
   schermo. Anche nella cartella aperta e nel dock. Per un widget nudo guarda se un rettangolo acceso è bello: se no, lì niente buco.
   - **Il lato si decide una volta** (punto 19): quando arrivano le azioni di un'app, che sono righe in più, il menu oggi può saltare
     sopra l'icona. Si contano anche quelle che stanno arrivando (Android dice quante sono prima dei disegni).
   - **Un filo tra le azioni dell'app e le voci di myGlass** (E24), `Hairline`, solo se ci sono tutte e due.
   - **I lati del menu stanno sulle linee tra le colonne** (aggiunta del 25 dicembre, 21:50 UTC: il direttore artistico, guardando le app
     vere). Oggi è largo 256 dp attorno all'icona, e di fianco lascia fuori una striscia delle icone che copre e pezzi dei loro nomi
     («s F…», «Tiny»): sopra una foto scura, con un menu chiaro, è la cosa che si nota di più. È largo il numero minimo di colonne intere
     che fa almeno 232 dp per la grandezza dei caratteri, al più tutta la griglia; sono quelle che lasciano l'icona più al centro, e a
     parità quelle dal lato da cui si legge. Su 411 dp: con 4 colonne ne prende 3 (282 dp), con 3 fa 250, con 5 fa 300, con 6 fa 250;
     su 360 dp con 4 colonne 243. Una voce che non ci sta va su due righe, come oggi. Regola pura accanto a `beside`, con test in ogni
     misura della Home. Nella cartella aperta le colonne sono quelle del pannello; dal dock e per un widget, quelle della pagina.
     Prima e dopo: `/tmp/claude-0/s/152947695241/scratchpad/aw/menu-three-cells.png`.
3. **La cartella aperta ha i margini uguali** (punto 13): 28 dp sopra il titolo, sotto i nomi e ai lati; oggi 26, 39 e 29.
4. **I cursori sono larghi quanto le scritte** (punto 14): il binario comincia dove comincia il titolo, il centro del pomello arriva a
   12 dp dai capi. Dove va un dito e cosa succede non cambia di un punto oltre quello.
5. **La cornice sull'orologio grande** (punto 16): il punto di sinistra sta a 3 px dalla prima cifra. La cornice sta fuori dal suo
   widget quanto serve, uguale per tutti, e non esce dallo schermo né copre il vicino. **L'arco nei temi chiari** (punto 15): 3 dp
   all'85% e non 4 dp quasi neri; quello che prende il dito resta com'è.
6. **«Su tutto il telefono» si chiude quando è a posto** (E6). In Aspetto è un gruppo che si apre (`Fold`), e accanto al titolo dice com'è
   messo: «A posto», «1 cosa da fare», «2 cose da fare» (`plurals`, due lingue; il conto è una regola pura in `system/Reach.kt`, con
   test). Aperto da solo finché c'è qualcosa da fare, e non si chiude da solo sotto gli occhi di chi l'ha appena finita. L'effetto di
   `GlassWallpaper.choosing` va nella pagina: chiuso il gruppo, i colori devono partire lo stesso. `system-colours` nella Preview lo
   apre con un tocco dove è chiuso.
7. **Caratteri molto grandi** (punto 12): i nomi sotto le icone crescono fino a 1,3 volte, o si tagliano dopo quattro lettere: tutto il
   resto va fino al 200%. In «Regola» le icone che il pannello copre non si disegnano: oggi ne spunta una fetta.
   E «Pagine e griglia» non lascia una parola sola a capo (punto 17: «…per spostarla tra le altre.»).
8. **I widget delle altre app**:
   - uno con l'intestazione su niente (punto 20, Agenda Todo sotto Chiaro: la data e i tasti sono bianchi sul chiaro). La regola è
     scritta lì: `Tone` a fasce di 40 dp. Chi l'ha provata su 17 widget veri dice che prende solo quello giusto, e che vuole due cose in
     più. **Due soglie**, come la coperta: contorni oltre 0,3 di quello che copre per mettere la lastra, 0,2 per tenerla (sotto no:
     l'ultima fascia di BatteryBot è a 0,18), o la lastra va e viene, perché con lei il widget ha 8 dp in meno per lato e l'intestazione
     scende da 0,35 a 0,30, a 0,24 con l'agenda piena. E **il colore della lastra lo decide la fascia che si perde** (`backing` riceve il
     suo tono), se no con l'agenda piena arriva una lastra bianca sotto scritte bianche. Due test: l'agenda piena, e la lastra già messa;
   - la lastra dietro uno di una cella (punto 21): il raggio è il minore tra quello di sempre (30 dp, `Pane.Card.radius`) e **un quarto
     del lato corto**: 20 dp per una cella, come la Torcia, che ha 20 nel suo file. Due riquadri vicini hanno gli stessi angoli. Lo dice
     un punto solo, e lo leggono tutti quelli che oggi leggono 30: la lastra e il ritaglio (`home/GuestTile.kt`, `GuestBox` e
     `GuestLook`), la cornice coi punti, il filo e l'arco (`Tile.round` in `home/SizeFrame.kt`: una riga nel file di «Le mani»), il filo
     nella Home in piccolo (`home/HomeSketch.kt`), l'anteprima (`guest/Offers.kt`);
   - «Dalle tue app» (punto 23): le anteprime che sono un'immagine hanno gli angoli dei riquadri: si ritaglia l'immagine com'è disegnata,
     non la scatola che la contiene, col raggio alla sua scala (larghezza disegnata diviso quella vera). Non l'icona dell'app, che
     `rememberPicture` mette dove un'immagine non c'è. L'icona di un'app che non è nell'elenco è già a posto (1273adfb). E le anteprime
     **cominciano tutte sulla linea della pagina**, a 24 dp, e non ognuna al centro della sua colonna; al centro restano solo quelle col
     fondo scuro dietro (`staged`). Vale anche nel pannello di un'app che chiede un widget. Prima e dopo: `scratchpad/aw/offers-aligned.png`;
   - **«Metti un vetro dietro» solo dove serve**: su 17 widget veri a 13 fa soltanto una cornice attorno a un pannello che ha già il suo
     fondo, ed è il vetro «dove non serve» di cui parla l'utente. La voce c'è se il vetro c'è già, se la Home lo metterebbe da sé, se
     l'utente ha già scelto per quel widget, o se il widget copre meno di 0,65 del suo riquadro (`tone.cover` sotto `STILL_BARE`).
     Regola pura in `guest/Guest.kt`, con test, insieme al tono a fasce. Un vetro già messo non se ne va. Il menu è `home/TileMenu.kt`,
     che è di «Le mani»: qui una riga sola, che si unisce alla fine.
9. **Le icone** (le fa chi le ha già in mano, in `feature/real-apps-fixes`): il filo sotto un distintivo si vede anche su un'icona scura
   (punto 22); sotto un tema chiaro una vecchia va sulla placca scura solo se sulla bianca non si legge (punto 24: la soglia è 0,06 quando
   la placca di sempre è quella chiara, 0,25 quando è quella scura. Provata: sei icone tornano sulla bianca, tre restano giustamente
   sulla scura, e due non cambiano più placca con la grandezza). E tutto quello che le icone vere hanno mostrato, in fondo a questo file.
10. **L'alone dei nomi, in un punto solo** (E30, `Theme.halo`): in dp e non in px, sotto un testo chiaro nero 55% di 2,7 dp, sotto uno
    scuro bianco 30% di 1,5 dp. Oggi è scritto due volte (`apps/AppIcon.kt` e la ricerca): la ricerca non la tocchi, dillo nel
    resoconto.

## Regole

- Movimenti: niente di nuovo si ricompone mentre un dito si muove; `measures`, `folder-moves`, `edit-panes` e `resize-moves` uguali o
  meglio. Gli shader restano 8, una sfumatura ha al più tre colori.
- Un'impostazione nuova qui non c'è: niente di tutto questo si sceglie.
- Niente permessi, dipendenze, richieste di rete.

## Prove

- Test puri: `Undo` (mosse a caso avanti e indietro, `FuzzFolders.kt` è un inizio: dopo ogni «Annulla» la Home è quella di prima, e
  niente si perde), il conto delle cose da fare, il tono a fasce, le placche, il lato del menu.
- Release, «Le mani»: gruppi `home folders folders-seen resize resize-seen guests pins look shape-seen`, Android 15; `resize pins guests`
  anche con la 17. Controlli nuovi, nel gruppo che ha posto (`timings.txt`): `edit-undo` (un'app tolta, un widget di un'altra app tolto e un
  contatto tolto tornano tutti e tre com'erano, e Android li tiene ancora: `dumpsys appwidget`, `dumpsys shortcut`; usciti dalla
  modifica senza rimetterli, Android non li tiene più).
- **Le prove con le app vere entrano in `main` con «Gli occhi»**: per prima cosa si unisce `origin/try/real-apps` (gruppi `apps apps-menus
  apps-widgets apps-sizes apps-offers`, che girano solo se si chiamano per nome) e si correggono due cose sue: `real_offers` non apre
  mai l'ultima app dell'elenco e passa lo stesso (quando l'elenco non scorre più si aprono anche le righe in fondo, e se un'app che offre
  widget non è stata aperta è `not seen`); `real_sizes` guarda solo l'altezza, e un widget che non si stringe passerebbe. Una corsa
  all'inizio e una alla fine. Release, «Gli occhi»: `guests look shape shape-seen phone start`, Android 15, `guests phone` anche con la 17.
- Release, «Le icone»: `apps apps-menus` dal gemello, con le prove unite, Android 15 e 17; `look pins-actions pins-seen folders-seen
  shape-seen memory-long`, Android 15.
- Debug: `look`, `library`.
- Fogli prima e dopo per ogni voce, sotto Chiaro sopra la foto scura e sotto Chiaro.

## Consegna

Rami e commit, corse coi numeri, i fogli, cosa non è stato provato, e due righe per ogni voce scritte per l'utente (nel resoconto: le
novità della versione le scrive il coordinatore). `CLAUDE.md` aggiornato, e in `estetica.md`, capitolo 9, le voci fatte segnate come
fatte col loro commit.

## Le icone vere: cosa resta (voce 9)

Il direttore artistico ha guardato le 285 icone vecchie vere di F-Droid disegnate col codice della 0.5.0. Fogli in
`/tmp/claude-0/s/152947695241/scratchpad/art-apps/fogli/`, strumenti in `…/apps-fix/tools/` e `…/art-apps/tools/`.

- **La forma taglia un pezzo del disegno** (`IconArt.fill`, `FULL` = 1,04): 1toX, HackersDiet, gli angoli di Agenda Todo. 1,04 è la misura
  che ne rovina meno. La regola da fare: 0,96 con `goneOn`, solo dove vanno avanti tutti e quattro i lati **e** gli angoli toglierebbero
  qualcosa (coi soli quattro lati FlashCards e Forró Lyrics peggiorano). 1toX e HackersDiet restano come sono.
- **Un lato con due fasce di colore non va avanti** (`Ground.kt`, `goneOn`, `even`), con le forme tonde: uno spicchio di un altro colore in
  DO Swimmer, PassAndroid, OPMT, e di più nell'icona di un sito fatta di una foto. Già provata: `even` accetta un salto netto lungo il
  lato, o due se il colore prima del primo e quello dopo il secondo sono diversi; netto è fino a 2 × `near` + 2 punti. 18 tessere
  cambiano su 61: 9 meglio, 8 pari, una un po' peggio.
- **Di vetro resta una tessera nella tessera** (pMetro, LibreSpeed, Agenda Todo, Deine Rechte): togliere il fondo dal disegno di una
  `fullTile`, opacità nuova = (opacità − 0,30) / 0,70. Non provata: va guardata su tutte e 61 (AnotherMonitor può perderne metà).
- **Nel menu di un'app un'azione a colori sta su una tessera bianca** (Open Camera: un tondo di 17 dp su una tessera di 24): lì un disegno
  con un contorno suo va senza placca, grande 24 dp interi. La placca resta sulla Home. Da guardare anche sotto Scuro.
- **Un disco col bordo di un colore solo riempie la forma** (`apps/Ground.kt`, accanto a `ownTile` e `fullTile`; 25 dicembre, 21:50
  UTC). Oggi sta piccolo su una placca, mentre un disco tutto di un colore la riempie già: lo stesso tipo di icona trattato in due modi.
  Sono 22 delle 285, e si vedono anche sopra una foto scura (Öffi nel dock, «Settings» e «Gallery» di Open Camera). È un disco se il suo
  riquadro è quadrato entro l'8%, dentro 0,95 del raggio è pieno almeno al 98,5%, oltre 1,06 c'è al più il 4%, e nell'anello tra 0,90 e
  0,955 almeno il 60% dei punti è entro 28 livelli da un solo colore. Quel colore riempie la forma; sopra, il disco a 0,90 del lato,
  tagliato a 0,955 del raggio per togliere orlo e ombra, o intero se fuori dal tondo sporge più del 2%. Provata sulle immagini: 19
  meglio, 3 pari, nessuna peggio (`scratchpad/aw/discs-before-after-90.png` e `discs-wider.png`, conti in `aw/disc4.py`). **Insieme al
  filo del distintivo** (punto 22), o quello azzurro di Open Camera si perde sull'azzurro: il filo resta spesso 0,010 del lato, bianco al
  40% dove l'icona attorno ha una luminanza sotto 0,5, scuro com'è ora dove è più chiara. Così va a posto da sé anche la voce qui sopra.
- **Con una forma tonda una tessera di un colore solo perde la punta del disegno** (W2: 19 delle 76, non solo la coda di wallabag). Con
  cerchio, goccia ed esagono conta come disegno quello che dista più di 90 livelli dal colore della tessera (con 40 si rimpiccioliscono
  per niente quelle con un'ombra lunga). Se ingrandita 1,2 volte ne cade fuori più dello 0,4%, a 1,1; se ne resta fuori più dello 0,2%, a
  1,0. Sul cerchio: 16 meglio, 2 pari, una peggio (`aw/w2-round-b.png`, `aw/w2b.py`). Per goccia ed esagono un altro ha provato la regola
  più corta, non ingrandire se esce più dell'1%: 9 e 18 icone cambiano, tutte in meglio (`scratchpad/review/apps-work/sheets/w2-fix.png`);
  ma wallabag perde proprio l'1%, quindi la soglia sta sotto 0,5%.
- **Un'azione sulla Home ha un pezzo del segno sotto il distintivo** (W11, Queue di AntennaPod). Solo per un segno di un colore solo, e solo
  se più del 2% dei suoi punti finisce sotto il distintivo (che comincia a 0,607 del lato): a 0,8 della sua grandezza, col centro a 0,44
  del lato da sinistra e dall'alto. Calcolata, non provata.
- **Di vetro DiskUsage resta com'è** (W7: mezza piena e mezza sbiadita). La regola «dettaglio è solo quello che comincia e finisce di netto»
  è stata provata sulle 285: ne sistema una e ne peggiora una dozzina (`scratchpad/review/apps-work/sheets/w7.png`).
- Ognuna di queste regole è un commit che si toglie da solo, e resta solo se sulle 285 icone vere ne migliora più di quante ne peggiora, in
  tutte e cinque le forme e in tre grandezze: il foglio prima e dopo è la sua prova. Le 285 icone e il banco che le disegna col codice
  vero sono in `scratchpad/apps-fix/tools/`, `scratchpad/art-apps/tools/` e `scratchpad/review/apps-work/`.
- Le prove con le app vere sono i gruppi `apps…` del ramo `try/real-apps` (o di `main`, quando ci saranno).

## Per chi corregge «Le mani» (`feature/undo`)

Dal coordinatore, 26 dicembre, 00:48 UTC, dopo il direttore artistico. Ho guardato le sue prove
(`/tmp/claude-0/s/152947695241/scratchpad/art-undo/crops/`). I suoi cinque punti si fanno tutti:

- **A1, il più importante: anche il menu di un widget senza vetro dice di chi è.** Sulla Home dell'utente è il caso di quasi tutti i widget.
  - Uno di myGlass è ridisegnato acceso sopra lo scuro, com'è sulla Home (`drawWidget` col suo `Stand`), e niente riquadro di luce: è la
    figura di mezzo in `bare-dark.png`. L'ora che cambia mentre il menu è aperto cambia anche lì.
  - Dove le scritte della Home sono scure lo si vede poco: lì in più il filo del widget, al 45% (`thread.png`, in basso a destra). Dove
    sono chiare niente filo.
  - Uno di un'altra app: lo stesso, col disegno che ne ha chi lo porta in mano (`guests.picture`, come fa `GuestLook`), preso quando il
    menu si apre e di nuovo se il widget cambia: due ore diverse una sull'altra non si devono mai vedere. Se questo costa più di quanto
    sembra, per lui basta il filo al 45%, e lo si scrive.
  - Costa solo mentre il menu è aperto: nessun livello in più, nessuno shader, niente da ridisegnare a schermo fermo.
- **A2 e A3 insieme**, con le sue misure: `APART` 4 dp, `DOT` 4,5, `RIM` 1,5, e la barra 2 dp più in alto. Le prese per il dito non cambiano.
  I controlli `dots` e `ringed` guardano nei punti nuovi: si dice nel commit perché, e con le misure di prima devono cadere.
- **A4**: 0,20 su una Home chiara.
- **A5**: il menu che arriverebbe a toccare il dock finisce 4 dp prima, con la sua riga in `BesideTest`. «Apri» resta.
- Di quello che lascia per dopo, niente adesso: va in `estetica.md` con le sue misure.
- **Mia, rileggendo il codice: anche un widget messo o ritoccato è un passo.** Oggi, con la Home in modifica, uno aggiunto dalla pagina
  Widget e uno salvato dall'editor passano da `changeHome` (`Root` in `MainActivity.kt`), come se li avesse fatti un altro: «Annulla» si
  spegne, e con lui se ne va tutto quello che si era tolto prima. Ma li ha fatti una mano, e chi ha appena rovinato il suo orologio
  nell'editor è proprio chi lo cerca. Passano da `byHand`: tolto l'aggiunto, o rimesso il widget com'era. Quello di un'altra app resta com'è
  adesso (di solito apre una finestra sua, e la Home lascia lo schermo), e così la griglia e le pagine. Un test in `UndoTest`, due righe in
  `edit-undo` se ci stanno nel tempo del gruppo, e la frase in `CLAUDE.md` che dice il contrario si corregge.

**Dopo chi ha provato a perdere qualcosa** (26 dicembre, 01:54 UTC): la regola regge, e i suoi quattro punti si fanno.

- **R1, sì: i passi durano quanto la modifica.** «Quando la Home lascia lo schermo», nel compito, voleva dire quando si smette. Uno schermo che
  si spegne da solo, o un'altra app che passa davanti, con la Home ancora in modifica non toglie niente: `if (!state.editing)
  undo.forget()` nei due punti, com'è scritto lì. In `edit-undo` lo si prova come dice lui (tolto il contatto, schermo spento e riacceso,
  «Annulla», il contatto si apre), e col codice di adesso deve cadere. Se nel gruppo non c'è tempo, va in `pins-actions` o in uno suo.
- **R2, tutte e due le regole**, coi test puri: un secondo tocco entro 300 ms non conta (`TWICE`, la stessa costante del meno), e la Home va
  alla pagina da cui qualcosa se ne va. Ora che un widget fatto a mano è un passo, «da correggere» e non più «piccolo».
- **R3** come l'ha provata, col suo test. **R4**: la riga che salva subito, fuori dal main thread; quello che resta nei primi millisecondi non
  si scrive da nessuna parte, è meno di quello che perde un telefono che si spegne.
- Delle sue cose per dopo, adesso: `edit-undo` visto cadere una volta su un ramo di prova con `taken` vuoto (`try/undo-mutant`, mai unito), e
  per chi non vede «Annulla» dice che ha annullato, anche due volte di fila (due testi, nelle due lingue), se sono poche righe.
- Un «Ripeti» non si fa adesso: vuole che anche quello che si è annullato resti ad Android. Va in `estetica.md`, tra le cose per dopo.

Prima delle ultime corse si unisce `origin/main` (ha già le fonti della ricerca, e le foto del debug in cinque gruppi: `comune.md`); del
`README.md` si tiene quello di `main`. Le prove larghe si fanno una volta sola quando i tre rami sono uniti: qui bastano la Build, i gruppi che
il codice tocca con Android 15 (`resize folders pins pins-actions shape home guests`) e, con Android 17, quello di `edit-undo` e `resize-seen`.

**Dal coordinatore, 26 dicembre, 03:55 UTC: `resize-seen` rosso nella corsa 51888432620, sopra la foto chiara.** Non è l'app: nella foto i tre archi ci
sono, negli stessi punti e nello stesso colore di quella sotto Chiaro, che è passata (666, 667 e 669 punti, identici). Sono le scatole: lo script le ha
lette alle 03:21:14.895, meno di due secondi dopo l'avvio, quando la Home non sapeva ancora quanto è alta la barra di stato. L'orologio era
`Rect(65, 44 - 1014, 663)` e un attimo dopo `Rect(65, 180 - 1014, 748)` (righe `AccessibilityNodeInfoDumper` di `resize-seen/log.txt`). È successo anche in
`shape-seen` su `feature/small-looks-try`, senza danno. Quindi: dove un controllo legge le scatole subito dopo `start_with` e poi misura punti dello
schermo, le prende solo quando la prima riga della pagina sta sotto la barra (quanto è alta lo sa già `cutout` in `ui.py`), o quando due letture di fila
sono uguali. In un punto solo, senza aggiungere tre secondi a ogni avvio. E una riga in CLAUDE.md, tra le cose dell'emulatore.

## Per chi corregge «Gli occhi» (`feature/small-looks`)

**Dal coordinatore, 26 dicembre, 00:35 UTC.** Il direttore artistico ha guardato il ramo a 74319894: niente che blocchi. Ho visto le sue
simulazioni (`/tmp/claude-0/s/152947695241/scratchpad/art-small/sim-*.png`) e le sei voci si fanno tutte, come le propone:

- **A1, la lastra dietro un'agenda**: rientro 0 dove il widget ha un fondo suo da un lato all'altro (regola pura, con test, in `Guest.kt`; la
  leggono `GuestBox` e `GuestLook`). È il «riquadro nel riquadro» di cui si lamenta l'utente. Il titolo comincia allora proprio dove finisce
  la curva: si guarda ingrandito che nessuna lettera ne sia tagliata, con Android 15 e 17. Il controllo `apps-glass` legge la lastra
  all'altezza del titolo, dove la lastra si vede: non si allenta, si sposta.
- **A2, la stessa agenda nell'elenco**: `lostOn` guarda anche le fasce, l'immagine dice la sua altezza, e il fondo scuro è grande quanto
  l'immagine, con la sua curva. Da guardare tutte le altre anteprime prima e dopo: nessuna che si leggeva deve prendere un fondo.
- **A3, il titolo di un gruppo che si apre** sta con quello che annuncia: 0 dp di margine, la riga resta alta com'è. La spunta finisce sulla
  linea della freccia e dei tasti.
- **A4**, la scatola di un'anteprima alta 56 dp per i widget di una riga e 100 per gli altri; **A5**, la curva sul pezzo pieno
  dell'immagine, riempiendo il contorno e non ritagliando; **A6**, nel pannello di chi chiede la scatola larga quanto l'anteprima.

Delle cose che lui lascia per dopo, tre costano poco e si fanno qui: un cursore a zero non disegna la parte accesa (`ui/Kit.kt`, un punto
azzurro accanto al pomello); la freccia dei gruppi ha una misura sola, e lo stato e il numero accanto a lei finiscono sulla stessa linea in
Aspetto e in «Dalle tue app»; «Regola» sfuma sopra il tasto fisso, invece di tagliare una riga, se basta quello che le pagine hanno già
(`fadeTop`). Le altre restano scritte lì. «A posto» resta «A posto» anche coi consigli dentro: sono consigli.

L'alone dei titoli nella ricerca e il raggio del buco sotto il menu si fanno quando si uniscono i tre rami, qui sotto. La ricerca a tutto
schermo è già in `main` (a91bd228): si unisce `origin/main` prima delle ultime prove, e il `README.md` è quello di `main`.

**Dopo il revisore del codice** (26 dicembre, 00:53 UTC): si fanno tutti e sei.

- **R1, prima di tutto**: «A posto» si dice solo quando il telefono ha risposto. Con `Unsure` nessuna parola accanto al titolo e il gruppo
  aperto; con `null` e lo sfondo già di myGlass nessuna parola, e il gruppo chiuso. Il test che oggi fissa lo zero dice anche questo.
- **R2**: `SliderKnob` 12 dp. Si guarda un cursore al minimo e uno al massimo, sotto un tema chiaro e uno scuro.
- **R3 e R5** come le ha provate lui, coi suoi numeri nei test: 0 lastre bianche su 840 stati sullo scuro, 840 su 840 sul chiaro, e i 17 widget
  veri come adesso. **R4** con la sua riga, e il controllo torna a volere `auto`: una scelta tolta non deve restare d'intralcio.
- **R6**: tutti e tre. Un controllo che non ha provato niente non è `ok`.
- Delle sue cose per dopo, adesso: le anteprime in «Dalle tue app» guardate anche loro a fasce, con la stessa funzione (il titolo dell'agenda
  lì è bianco su quasi bianco), e un widget di un'altra app che tiene la sua lastra finché un dito ne prova la misura, com'è già per quelli
  di myGlass. Se una delle due costa più di qualche riga si lascia, e si scrive.
- I due consigli della scheda del telefono stanno bene nel gruppo chiuso: sono consigli, non cose da fare.
- L'alone dei nomi nella ricerca si fa quando si uniscono i tre rami, come è scritto qui sotto; il tasto «Fine» della prima volta resta in
  `estetica.md`. Il puntino di R2 è lo stesso del direttore artistico: col pomello di 12 dp se ne va, e se ne resta un filo non si disegna la
  parte accesa a zero.

## Riunire i tre rami (`feature/small-things`)

Si fa quando `feature/undo`, `feature/small-looks` e `feature/real-apps-fixes` sono corretti e il velo di sera (`feature/dark-veil`) è in
`main`. Lo fa uno sviluppatore solo; poi lo rileggono un revisore e il direttore artistico. Il ramo nasce da `origin/main`, e i tre si
uniscono in quest'ordine: `undo`, `small-looks` (porta anche le prove con le app vere), `real-apps-fixes`. Gli stessi file sono già stati
uniti per prova: i risultati sono in `/tmp/claude-0/s/152947695241/scratchpad/small-looks/join/resolved/` (`undo/`, `dark-veil/`), e
vanno guardati, non copiati a occhi chiusi, perché i rami sono andati avanti.

**Dal coordinatore, 26 dicembre, 05:10 UTC: si può cominciare.** I tre rami sono finiti e letti: `feature/undo` a 84f09cfc (94 controlli su 94 con Android 15 e
con la 17; dopo è cambiato solo il nome di una foto), `feature/small-looks` a feb316df (66 su 66 con tutti e due), `feature/real-apps-fixes` a 43ef82a6. I primi
due hanno già dentro `main` con la ricerca e il velo di sera. Conflitti contati adesso: `undo` + `small-looks` in `estetica.md`, `CLAUDE.md`,
`home/SizeFrame.kt` e due punti di `preview-release.py`; `real-apps-fixes` in `estetica.md`, `CLAUDE.md`, `docs/THEMES.md` e negli import di `GuestTest.kt`.

- **L'alone dei nomi scuri dove la foto ha una zona scura** (l'ha lasciato da decidere chi ha corretto «Gli occhi»; foglio
  `small-looks/fogli-finali/10-nomi.png`, ultime due righe). Il 30% di 1,5 dp è giusto dove la foto è chiara dappertutto, e lì resta. Sopra una foto chiara
  con dentro un bosco i nomi stanno a 3,45:1, e in `main` a 3,98: sono scritte piccole, e lì si perdono. Dove sulla parte più scura della foto le lettere
  scure da sole non arrivano a 4,5:1, l'alone è più forte e altrettanto stretto: 80% di 1,5 dp (4,6:1 nella simulazione). Quanto è scura lo dice quello che il
  tema sa già della sua foto (`Backdrop.lights`), una volta per tema e sfondo e mai a ogni fotogramma; l'alone è uno solo per tutta la Home, e lo stesso
  nella ricerca. Sullo sfondo del tema com'è disegnato non cambia niente. In `Theme.halo`, con un test; foto: `veil-light.png` prima e dopo, e una foto chiara
  senza zone scure.
- **`undo` con `small-looks`.** `home/SizeFrame.kt`: resta la riga di `undo`, con `roundOf(tile, apart)`, e la loro `roundOf` riceve quanto
  sta fuori la cornice (`APART`, o `ARC_APART` per gli archi): un widget di un'altra app ha il raggio di `guestRound`. Nello script della
  Preview `along(box, inside, bend)`: i punti sono `along(box, 7 - APART, drawn_in + APART)` (`APART` è 4 dopo le correzioni di `undo`), gli archi
  `along(box, 5, drawn_in + 2)`. **Git non lo
  segnala**: in `home/TileMenu.kt` il buco nell'ombra attorno al widget di un'altra app (`lit`) deve prendere `guestRound`, e non 30 dp.
- **Con `dark-veil`** (in `main` dal 26 dicembre, e1594ca9): `SizeFrame.kt`, le costanti (`APART` è quello di `undo`; il filo lì si chiama `FRAME_LINE`) e gli
  import; `ui/LookScreen.kt`, gli import; tre punti di `home/GuestTile.kt`: la lastra dietro un widget nasce dal `Veil`, col raggio di
  `guestRound` e con la fascia che si perde (`Tone.lost`).
- **Con la ricerca** (che è in `main`): `CLAUDE.md` e `preview.yml`; con le fonti, se ci sono già, anche `preview-release.py`. L'alone dei
  nomi è `Theme.halo` anche nella ricerca (`search/Results.kt`), che nessuno dei tre poteva toccare: qui sì.
- **`real-apps-fixes`** è finito, a 43ef82a6, riletto e verde. Si scontra con `small-looks` in `estetica.md` (voci 20-24: i «Fatto» di tutti e
  due) e negli import di `GuestTest.kt`; con `undo` in `CLAUDE.md`; con `dark-veil` in `estetica.md`, `CLAUDE.md` e `docs/THEMES.md` (il
  paragrafo delle placche: valgono tutte e due le cose). **Il controllo che una tessera riempie la forma** (`not_filled` in
  `preview-release.py`, 73352cc3) sta su `try/real-apps-fixed`: si prende da lì dopo `small-looks`, che porta le prove con le app vere.
- **Da far giudicare al direttore artistico: l'Orologio sotto un tema scuro**, e sulla Home girata. È un disco scuro con un anello chiaro e
  sottile: con la regola dei dischi l'anello va avanti fino al bordo, e tra le placche scure delle altre icone vecchie diventa l'unica
  tessera bianca della riga (`home-dark.png` e `turned-light-dark.png` del debug). Se stona: un anello sottile, grigio, bianco o nero, attorno
  a un disco di un altro colore resta sulla placca del tema, ma più grande di adesso (attorno a 0,86 del lato, e non 0,72), e si guarda
  cosa cambia nelle 285 icone vere. Se non stona, resta com'è.
- **Il quadrante e il mese sulla Home girata** (è il telefono dell'utente: Chiaro sopra una foto scura). Restano nel blu scuro del tema,
  dove l'anello della batteria e le scritte hanno l'accento della Home (`turnedAccent`): il centro e la lancetta dei secondi (`drawDial`) e
  il disco di oggi (`drawMonth`, in `widget/WidgetView.kt`). Prendono quello della Home dove il widget è della Home
  (`stand.ofHome(spec.base)`, come fanno già lì le parti in accento e le icone di vetro), e il numero sul disco la scritta che su quel
  colore si legge (`onAccent` della Home). Su una Home che non è girata non cambia un punto. Una foto del gruppo `turned` con un quadrante
  coi secondi e il mese, prima e dopo. È il punto 27 di `estetica.md`.
- In `CLAUDE.md` e in `estetica.md` si tengono le due parti, e si rileggono: due frasi che dicono la stessa cosa diventano una.
- **Prove, una volta sola, sul codice unito**: Build; tutta la release con Android 15 e con Android 17; i gruppi `apps apps-menus
  apps-widgets apps-sizes apps-offers` con tutti e due; tutto il debug. Fogli in `scratchpad/small-things/fogli/`: il menu di un'icona e di un
  widget di un'altra app, la cornice attorno a tutti e due, la Home di sera, la ricerca. Le novità vanno in `docs/releases/v0.6.0.md`.
