# Compito: la ricerca "in focus"

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md` (regole comuni), `CLAUDE.md` (tutto; con più cura
"Movimenti", "Perché mentre qualcosa si muove…", "Frequenza dello schermo", "Cartelle" e "Ricerca"),
`.claude/agents/sviluppo.md`, `.claude/compiti/focus-mylab.md` (la cosa da rifare: il comportamento, non il codice) e, in
`.claude/compiti/estetica.md`, il capitolo 2 ("Dove sta il vetro") e le voci V4, E19 ed E37, che sono di questo compito.

- Ramo: `feature/focus`, da `origin/main` com'è il giorno in cui cominci: te lo dice il coordinatore, dopo che ci sono
  entrati `feature/home-shape` e `feature/pins`. Meglio se c'è già anche la seconda passata sul vetro
  (`feature/clean-look`, `.claude/compiti/look-2.md`), perché V4 vuole E4 prima; se parti senza, l'ordine dei passi in
  "Come lavorare" lascia l'aspetto per ultimo, e "Da verificare", 3 dice cosa fare. Lavori nel tuo worktree, solo su quel
  ramo.
- **Due tappe, sullo stesso ramo.** La tappa 1, "il focus fermo": tutto quello che si vede a focus aperto e tutte le regole
  per aprirlo, usarlo e chiuderlo, col movimento che la ricerca ha oggi. Si consegna da sola: ti fermi, scrivi il
  resoconto, e il coordinatore decide se entra in `main`. La tappa 2, "il viaggio": il tasto "Cerca" che diventa il campo
  e ci torna. Comincia dopo la consegna della 1, da te o da un altro sviluppatore (unendo `origin/main`, se la 1 c'è già
  entrata). Dove un paragrafo non dice di quale tappa è, vale per tutte e due.
- Altri rami cambiano gli stessi posti: `home/HomeScreen.kt` (il piano della Home, `SearchPill`), `HomeState.kt`, le colonne
  dell'elenco (`cols` in `Library`, `SearchResults`, `MostUsed`, `Icons`), `ui/Kit.kt` (il valore che dice "sotto c'è un
  vetro", i 48 dp di tocco, `readable()`), `search/Pages.kt` (il piano sotto la pagina "Ricerca", le dissolvenze), il
  vetro (`glass/*`), `apps/*`, la ricerca (che troverà anche le scorciatoie), `.github/preview-release.py`. **Le righe
  scritte qui sono di `main` al 24 dicembre 2026 (29df4ea; il codice dell'app è quello di a0a4edd): prima di toccare un
  punto rileggilo su `main` e cercalo per nome, non per numero.** Le righe di `ui/Kit.kt` scritte in `estetica.md` sono
  invece quelle di `feature/clean-look`: su `main` gli stessi nomi stanno altrove.
- **L'aspetto è deciso in `estetica.md`**, che dal 24 dicembre è definitivo. Di questo compito sono **V4** (le app trovate
  sullo sfondo e un riquadro solo per il resto; il segno delle opzioni dentro il campo), **E19** (le righe e i segni dei
  risultati) ed **E37** (il velo, e "Cerca" che diventa il campo): i loro numeri valgono, anche dove qui non sono
  ripetuti. Non sono tue, e non le anticipi: E4, E7, V15 e il valore a tre stati, che arrivano con la seconda passata; E12
  (le icone piatte sopra un vetro) ed E18 (i segni), che sono della parte 2. Questo compito si scosta da quelle voci in
  tre punti: ripetili nel resoconto, perché il direttore artistico li confermi o li cambi.
  1. L'altezza del campo è quella di `Field` (circa 46 dp, raggio 23: `ui/Kit.kt:309-334`), non i 44 di E37: il campo è
     uno solo per le due porte, ed è lo stesso `Field` delle pagine.
  2. Il velo è scuro secondo lo SFONDO (34% di nero dove `Theme.wallpaperIsLight` è falso, 8% dove è vero:
     `ui/Theme.kt:30-35`) e non secondo il tema, come è l'ombra dei menu (`theme.look.dark`, `home/TileMenu.kt:142` e
     `:189`). Sopra il velo stanno nomi scritti col colore da sfondo ("Più usate", le app trovate) e le icone della barra
     di stato, che seguono lo sfondo (`MainActivity.kt:163`): con una foto di tono opposto al tema l'ombra del tema li
     spegnerebbe. Senza foto i due modi danno lo stesso numero.
  3. Le app trovate stanno ferme sopra il riquadro, due righe al più, e per loro "Mostra altri" non c'è più (V4 non lo
     dice): vedi il punto 5.
  In più, che `estetica.md` non nomina: la X che cancella dentro il campo, e "Più usate" anche con meno app di una riga.
  Nella consegna metti l'elenco dei numeri di aspetto che hai usato (raggi, altezze, margini, i due del velo).
- Tuoi, tappa 1: `home/Sheet.kt` (solo lo stato: `focus`, `asked`, `stir`, la porta di `open()`, la riapertura al suo posto,
  il dito lasciato al suo posto) con `SheetTest.kt` e un test a caso nuovo; `home/Library.kt`; `home/Stage.kt` (solo la
  guardia dei due tocchi); un file puro nuovo `home/Focus.kt` (in questa tappa: la regola di Indietro a campo vuoto, cosa
  fa un tocco sul velo, la guardia dei due tocchi) col suo `FocusTest.kt`; in `home/HomeScreen.kt` solo la riga che crea
  lo `Sheet` (:187-189); `search/Results.kt` (le app trovate, il riquadro, `MostUsed`, le righe di E19);
  `search/Marks.kt` (i segni di E19); `search/Pages.kt` (`SearchButton`, che diventa il segno dentro il campo);
  `search/Searching.kt` (solo da quale porta si riapre); `ui/Kit.kt` (solo `Field`); `ui/Motion.kt`; i due `strings.xml`
  (due testi nuovi); `.github/preview-release.py`, `.github/preview.sh`; `CLAUDE.md`.
- Tuoi, tappa 2, in più: in `home/HomeScreen.kt` `SearchPill` (si nasconde, dice la sua misura, e le sue scritte diventano
  una funzione che si può disegnare due volte), la distanza detta allo `Sheet`, quello che la chiamata di `Stage` passa
  all'elenco; in `home/Stage.kt` `stepsBack` (la Home che scende) e il nodo in cima; il resto di `home/Sheet.kt` (il
  movimento) e di `home/Focus.kt` (la strada).
- Non tuoi: `glass/*` e lo shader (restano 8, nessun numero nuovo da dire al vetro); `apps/*` (le icone restano come le
  disegna `AppIcon`); il manifest; `Settings`, `Backup` e `CHOSEN` (non c'è nessuna impostazione nuova);
  `home/Gestures.kt`, `home/Hands.kt`, `home/TileMenu.kt`; `home/OpenFolder.kt` e `home/Unfold.kt` (da lì si copia, non si
  sposta: le cartelle non si toccano); cosa trova la ricerca e in che ordine (`Search.kt`, `Groups.kt`, `Find.kt`, le
  fonti); `ui/LookScreen.kt`, `ui/SearchScreen.kt`; la versione; il README.

## Per chi corregge la tappa 1 (coordinatore, 25 dicembre 2026, 17:25 UTC)

- **Due segni che mancano ancora**, decisi dal direttore artistico per `look-4.md` (voce 27, corretta il 25 alle 17:41) e lasciati
  a questo ramo: «Mostra la cartella», nel menu di un file trovato (`search/Pages.kt`), ha il segno di una cartella di file, quella
  con la linguetta che la ricerca ha già (`Mark.Folder` in `search/Marks.kt`), e non la lente, che dice "cerca"; non
  `Glyph.Folder`, che è una cartella di app. Una riga di menu vuole un `Glyph`: il disegno resta uno solo, in un punto. E dove
  resta un segno sulle app da scaricare è solo la freccia, `M12 5V18M6.5 12.5L12 18L17.5 12.5`, senza il vassoio, che a 12 dp si
  impasta: se correggendo il distintivo se ne va del tutto, non serve.
- **La stessa correzione anche in `feature/search-sources`**: quella del controllo `focus-stays`, che dopo aver chiuso la tendina
  delle notifiche non rileggeva lo schermo. Tu la fai qui; di là la porta il coordinatore, unendo.
- **Quando riunisci `main`** può avere già `feature/clean-pages` e `feature/clean-icons`. Quello che cambia per la ricerca:
  - quello che sta appoggiato sulla Home ha l'inchiostro della Home (`OnHome { }`, `Theme.home`), quello che la copre ha quello
    del tema (`OverHome { }`, `Theme.own`): i risultati, il campo e il velo sono della Home, la pagina "Ricerca" che si apre da lì
    del tema. In `search/Pages.kt` il tuo codice e il loro toccano le stesse righe: servono tutti e due;
  - `GlyphIcon` e `MarkIcon` non hanno più `width`: il tratto è uno solo in dp (`LINE`, o `BOLD_LINE` accanto a una scritta in
    grassetto), e chi non dice niente ha quello giusto;
  - un vetro fatto da chi disegna prende la sua grandezza di ombra da `Theme.small` se è piccolo come un'icona.
  Dopo l'unione guarda le foto `turned-*-found` e `turned-*-list` del gruppo `look` del debug: Chiaro sopra una foto scura, che è
  il telefono dell'utente, dev'essere scritto in bianco su un velo, senza un foglio bianco da nessuna parte, anche a focus aperto.

## Perché

L'utente, il 24 dicembre 2026: "quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con la
ricerca di Mylab)". Oggi "Cerca", o il dito che tira giù la Home, apre tutto l'elenco delle app con un campo in cima: la
tastiera, una griglia intera sotto, e scrivendo un vetro per ogni gruppo di risultati. In quell'altra sua applicazione
(`focus-mylab.md`) la pillola diventa il campo, tutto il resto va sotto un velo, sotto il campo ci sono poche proposte e poi
i risultati in un riquadro solo, e chiudendo il campo torna nella pillola. Lo stesso giorno, dei vetri nuovi: "Ci sono
troppi vetri anche dove non servono".

Già deciso, non da ridiscutere:
- Attivando la ricerca (tirando giù la Home, o toccando "Cerca") sullo schermo restano il campo e, sotto, i risultati; la
  tastiera è su; il resto è sotto un velo sfocato e scurito. Prima di scrivere: le app più usate, e niente altro.
- Il campo è il tasto "Cerca" che si allarga e va in cima; chiudendo, ci torna.
- Si chiude con Indietro, col tasto Home, toccando il velo, o tirando giù.
- Tirando SU la Home c'è l'elenco delle app, com'è oggi: è un'altra porta.
- Le regole sul movimento valgono tutte; `measures` resta `ok`; gli shader restano 8; l'elenco è composto una volta.

La strada scelta tra tre proposte (sono in `.claude/compiti/focus-proposte.md`, coi loro rischi: leggile se vuoi sapere
perché): **il motore è lo `Sheet` che c'è, con un sì/no in più; viaggia un vetro solo, dalla pillola al campo, disegnato
come il pannello di una cartella; dove sta ogni cosa a ogni punto lo dice una funzione pura.** Niente secondo motore,
niente copia dello schermo da sfumare, niente sfocatura dal vivo. Due critici hanno poi provato a rompere questo compito:
dove si chiude ognuno dei loro buchi è scritto in fondo.

## Da verificare per prima cosa

Sette fatti da cui dipende una scelta. Questo compito è scritto leggendo: niente è stato compilato, nessuna corsa di
Actions, nessun telefono. I primi due si fanno prima di toccare il codice dell'app.

1. **Il gruppo `search` con Android 17 non è mai passato, nemmeno su `main`** (`.claude/STATO.md:18-19`: con la 17 è corso
   solo `folders`). Appena creato il ramo, quando è ancora uguale a `main`, lancia la Preview della release con
   `inputs[only]=search` e `inputs[api]=37.0`. Tutto `ok`: alla fine deve esserlo anche col focus. Qualcosa non è `ok`:
   scrivilo nel resoconto come punto di partenza; non è del focus, e non lo correggi tu.
2. **Quanto costa oggi il cursore.** Il commento di `KeyboardLeaves` (`search/Results.kt:164-167`) dice che a ogni lampeggio
   si ridisegnano "tutti i vetri dello schermo". Nel codice il vetro del campo è un modificatore del `BasicTextField`
   (`ui/Kit.kt:309-317`): vetro, testo e cursore stanno sullo stesso livello; che cosa altro si ridisegni non è stato
   letto. Scrivi per prima la registrazione di `focus-still` (sotto, in "Prove") e lanciala col codice di `main`: quel
   numero di "Vetri disegnati" è il costo di oggi, e va nel resoconto. Se è già quasi zero, il livello a parte per il testo
   non serve: non farlo, e dillo. Se col testo su un livello suo il numero non scende, non girarci intorno: scrivi che
   cosa si ridisegna.
3. **Cosa c'è già su `main` della seconda passata sul vetro.** V4 viene dopo E4. Prima di cominciare i risultati (passo
   5) unisci `origin/main` e guarda quattro cose: `readable()` (oggi `ui/Kit.kt:176`, copre 0,66; con E4 0,78, con `frost`
   e `vivid` a 1); il valore con cui un vetro dice "sotto c'è un vetro" a quello che ha dentro (`LocalOnPane`: oggi su
   `main` non c'è, su `feature/clean-look` sì, e lì diventa a tre stati); `Type.Section` (E7); il modificatore dei 48 dp
   di tocco (V15). Quello che c'è lo usi: il riquadro dà quel valore a quello che ha dentro, come fa `Card`; il risultato
   grande di un conto prende `Type.Section` (oggi 24 sp, `Results.kt:391`); i due segni del campo usano il modificatore.
   Quello che non c'è non lo copi e non lo anticipi: lo stanno scrivendo su un altro ramo, negli stessi file. Fai il
   riquadro con `readable()` com'è, e scrivi nel resoconto cosa manca: fino a E4 nome del gruppo e dettagli sono a 4,0:1
   in Monokai (lo dice V4; `readable()` e `soft` cambiano da soli quando quel ramo entra), e le righe da aggiungere
   quando i due rami si incontrano.
4. **Il gesto Indietro sull'emulatore con Android 17.** La regola di Indietro a campo vuoto è pensata per un gesto che
   comincia e può essere annullato; `keyevent BACK` quella fase non ce l'ha. In `focus-stays`, solo nella corsa con la 17,
   prova un dito vero dal bordo (`motionevent`: giù sul bordo, passi verso il centro, ritorno al bordo, su). Se l'emulatore
   lo regge: dopo il gesto annullato focus e tastiera ci sono ancora; dopo uno rilasciato il focus si è chiuso, una volta
   sola. Se non lo regge: `not seen`, mai `FAIL`, e resta un punto per il telefono. Se sul telefono la regola dà fastidio
   si toglie, e si torna a due Indietro: per questo è una funzione sola, chiamata in un posto solo.
5. **Compose, nella versione del progetto.** Che `detectTapGestures` consumi il giù e il su e mai i movimenti, e che un
   campo di testo lasci passare un dito che scende, è letto in `androidx-main`, non nella versione fissata qui. Lo dice
   `focus-close` (il dito giù dal velo e dal campo). Se quel dito non arriva allo `Sheet`, fermati e scrivilo: non un
   secondo gesto.
6. **Un giù consumato e il widget di un'altra app.** La guardia dei due tocchi consuma il giù al passo `Initial`, sopra
   Home ed elenco. Che la vista di Android di un widget lo rispetti è a memoria, non letto: è un punto del telefono. Se un
   widget si apre lo stesso, scrivilo: il rimedio sarebbe in `guestGestures` (`home/Gestures.kt`), che non è tuo.
7. **Due tocchi vicini sull'emulatore.** La guardia vale per il tempo dei due tocchi di Android (300 ms, a memoria), e tra
   due comandi `input` l'emulatore ne mette di più: un controllo fatto così non saprebbe se il secondo tocco è arrivato
   dentro o fuori quel tempo, e darebbe la colpa all'app. La regola è una funzione pura, col suo test. Sull'emulatore
   prova a mandare i due tocchi da un processo solo, a 100 ms uno dall'altro (per esempio uno script di `monkey` con
   `UserWait`: a memoria, non provato). Se ci riesci: sono le due righe di `focus-open` e `focus-stays` che ne parlano. Se
   no, non scriverle: restano il test puro e il punto 5 del telefono, e lo dici nel resoconto.

## Cosa deve vedere e poter fare

Quello che segue è la scena finita, dopo la tappa 2. La tappa 1 ne fa tutto tranne il viaggio: cosa cambia lì è scritto
in fondo alla sezione.

Misure dell'esempio: l'emulatore della Preview, 411 × 914 dp, barra dei gesti. "Cerca" è alta 34 dp e larga quanto le sue
parole (91 dp con la lente; di più coi puntini delle pagine), col bordo alto a `searchTop` (759 dp). Il campo arrivato sta a
18 dp dai lati (375 dp: senza il tasto tondo accanto, è largo quanto l'elenco; nessuna larghezza massima) e 12 dp sotto la
barra di stato (bordo alto a 65 dp), alto quanto lo fa `Field` (circa 46 dp). Tra i due bordi alti ci sono 694 dp: è la
strada (`away`). I numeri veri vengono dal piano della Home e dal campo impaginato, non da costanti. I tempi sono
calcolati sul modello della molla (`Motion.Settle`, 0,9 e 320), non misurati.

Tutto quello che si vede è funzione di un numero solo, `open` dello `Sheet`, da 0 (la Home) a 1 (il focus):
- **Il vetro**: bordo alto dalla pillola al campo in linea retta; larghezza secondo `1 − (1 − open)²` (si allarga presto,
  arriva piano); altezza in linea retta; raggio sempre metà dell'altezza: una capsula a ogni passo. Oltre 1 (la molla che
  arriva di slancio, fino a 1,03) resta fermo: non va mai sotto la barra di stato.
- **Le scritte**: nel primo quarto (`HOME_GONE`) quelle della pillola (puntini o lente, e "Cerca") lasciano il posto a quelle
  del campo (lente, "Cerca app e altro" o quello che c'è scritto, i segni in coda). "Cerca" è la prima parola di "Cerca app
  e altro" in tutte e due le lingue: mentre le une sfumano nelle altre, la sua distanza dal bordo sinistro del vetro va in
  linea retta da quella che ha nella pillola (38 dp con la lente, 50 con due pagine, 92 con cinque: `HomeScreen.kt:633-649`)
  a quella che ha nel campo (42 dp: `ui/Kit.kt:324-327`). Il resto esce da sotto il bordo destro man mano che il vetro si
  allarga. Mai un vetro vuoto a metà strada.
- **La Home** (icone, widget, dock): scende di `open × SearchWay` e intanto svanisce, senza rimpicciolirsi (quello è
  dell'elenco); a `HOME_GONE` (0,25: 50 dp) non c'è più ed è fuori dalla finestra, come oggi. La "Cerca" vera è invisibile
  finché il vetro è in giro.
- **Lo sfondo**: la parte sfocata è `open`, com'è oggi. Sopra, il velo: `open ×` 34% di nero dove le scritte sullo sfondo
  sono chiare, 8% dove sono scure.
- **Sotto il campo**: niente fino a 0,85; da lì compare, appeso al campo (spostato in giù di quanto il campo è lontano dal
  suo posto).
- La barra di stato resta com'è.

1. **A riposo.** La Home com'è. Con la Home in modifica la ricerca non si apre, come oggi: né il tasto né il gesto ci
   sono. Con una cartella aperta, come oggi, prima si chiude la cartella: il suo pannello sta sopra e si tiene i tocchi.
2. **Toccando "Cerca".** Al rilascio, nello stesso fotogramma: parte `Motion.Settle`, la pillola vera sparisce e al suo
   posto c'è il vetro, il campo ha il cursore e la tastiera è chiesta. A 52 ms un quarto di strada: la Home non c'è più, il
   vetro è largo 215 dp col bordo alto a 585. A 89 ms metà (412 dp, largo 304). A 138 ms tre quarti (238 dp, 357). Da circa
   170 ms "Più usate". A 247 ms manca il 3%; a 340 ms è fermo. Nel punto più svelto fa 41 dp per fotogramma a 120 Hz. La
   tastiera sale per conto suo (285 ms da quando Android la muove) e non sposta niente: tutto è appeso in alto.
   Al rilascio la pillola vera è ancora rimpicciolita dalla pressione (`press`, `ui/Kit.kt:87-98`: fino al 94%, con una
   molla sua), e il vetro nasce a misura piena: quasi 3 dp in più per lato in un fotogramma. Si accetta, e si guarda: nella
   prima foto di `focus-moves-opens` e sul telefono. Il rimedio, se si vede, è far partire la strada dalla misura che la
   pillola ha in quel momento. Per chi tira giù non c'è: lì sono gli stessi pixel.
3. **Tirando giù la Home**, da qualunque punto. La strada del dito è `Motion.SearchWay` (200 dp), ed è la stessa strada del
   tocco, dosata dal dito: in mano c'è la Home, che scende con lui punto per punto e in 50 dp è sparita; la pillola,
   liberata, sale e si allarga (a 50 dp di dito è a 585 dp, 215 × 37; a 100 dp a 412, 304 × 40, e il dito sente il
   colpetto: da lì, lasciando, si apre; a 150 dp a 238, 357 × 43; da 170 dp spunta "Più usate"; a 200 dp è il campo). La
   tastiera non c'è finché il dito non lascia. Lasciato oltre metà, o più svelto di `Motion.Flick` verso il basso: arriva con
   `Settle` dalla velocità del dito, e cursore e tastiera si chiedono lì. Lasciato prima e piano: torna pillola, e la
   tastiera non è mai stata chiesta. Il dito che torna su ripercorre tutto, e passata la Home chiusa continua con l'elenco,
   come oggi. Aperto così o con un tocco, il focus è lo stesso, anche preso al volo prima che arrivi: il dito che scende
   lo porta giù uno a uno.
4. **Fermo, prima di scrivere.** Sullo schermo: il campo col cursore (lente, "Cerca app e altro", in coda il segno delle
   opzioni); sotto, dove sono oggi (92 dp sotto la barra di stato), "Più usate": il titoletto e una riga di icone, quelle
   che ci sono, da una fino a quante sono le colonne, dalla prima colonna. Oggi ci sono solo se sono proprio tante quante
   le colonne (`Results.kt:201`), e il conto non entra mai in una copia: il primo focus dopo l'installazione resterebbe
   vuoto a lungo. Stanno appoggiate sul velo, senza vetro sotto, coi nomi nel colore da sfondo, come le icone dell'elenco.
   Poi il velo e la tastiera. Nient'altro: nessuna griglia di app, né da vedere né da toccare né per TalkBack. Senza
   nessuna app contata, solo il campo. Un vetro in tutto; per chi ha le icone di vetro (4 temi su 9 le hanno di partenza)
   in più ci sono quelle di "Più usate", che sullo sfondo restano di vetro (lo dice la mappa di `estetica.md`).
5. **Scrivendo.** Alla prima lettera, nello stesso fotogramma, al posto di "Più usate" c'è quello che si trova, come lo
   vuole V4: le app sullo sfondo, e sotto un riquadro solo.
   - **Le app trovate restano icone sullo sfondo**, dove erano le più usate: il loro titoletto ("App") e le icone nelle
     colonne dell'elenco, coi nomi nel colore da sfondo e la placca sotto la migliore, com'è oggi (`Icons`,
     `Results.kt:255-262`). I due titoletti sono alti uguale (oggi no: `Results.kt:202` e `:221`): alla prima lettera la
     riga di icone resta dov'è, e cambia solo chi c'è. Due righe al più, come oggi (`Results.kt:143`); non scorrono, e
     per le app "Mostra altri" non c'è più: chi ne cerca un'altra scrive una lettera in più, o tira su l'elenco.
   - Sotto, **un riquadro di vetro solo** per tutto il resto: 12 dp sotto le app, o 10 dp sotto il campo se di app non ce
     ne sono; largo come il campo, raggio 24, vetro da leggere (`readable()`: quello che oggi ha ogni gruppo, `Ground` in
     `Results.kt:250-252`), alto quanto le sue righe e mai oltre 12 dp dalla tastiera, o dalla barra in basso quando la
     tastiera non c'è; oltre scorre dentro di sé, senza uscire dai suoi angoli. Mai più basso di 120 dp: dove tra le app e
     la tastiera ne restano meno (caratteri grandi, schermo piccolo) finisce dietro la tastiera, e scorrerlo la manda via.
     Senza righe il riquadro non c'è.
   - Dentro: un conto è la prima riga, e il tasto Vai apre lui, come oggi (l'ordine di `Group` e `firstOf`,
     `search/Groups.kt:12` e `:29-30`, non si tocca: cambia solo che le app, che in quell'ordine vengono dopo il conto,
     sullo schermo stanno sopra). Poi i gruppi, ognuno col suo nome in 13,5 Medium secondario (`soft`), 20 dp sopra e 8
     sotto; tra due righe dello stesso gruppo un filetto di 1 dp, `ink` 12%, rientrato quanto il testo; "Mostra altri" è
     l'ultima riga del suo gruppo, alta almeno 48 dp; "Niente con queste parole" e le righe che propongono file e contatti
     sono righe del riquadro. Le righe sono quelle di E19: la migliore `ink` 10% (premuta 14%), raggio 18, col dettaglio
     `ink` 86%; i tasti di una riga da 42 a 40 dp; iniziali e "da scaricare" neutri. Restano i testi che la Preview cerca:
     i nomi dei gruppi ("Da scaricare", "Sul web"), "Apre f-droid.org" accanto al nome del suo gruppo (`Results.kt:224`),
     "Niente con queste parole".
   - Nel riquadro niente è scritto col colore da sfondo: nomi dei gruppi, "Mostra altri" e "Niente con queste parole"
     passano da `onWallpaper` con l'alone (`Results.kt:208-234`, `:158-160`) al colore del testo; i nomi dei gruppi restano
     titoli per TalkBack. Le icone no (E19: "senza appiattire le icone"): quella piccola di un'app nella riga di un'azione
     (`Results.kt:275`) resta come la disegna `AppIcon`, e per chi ha le icone di vetro è un vetro piccolo sopra il
     riquadro, com'è oggi sopra il vetro del suo gruppo. La fa piatta E12, nella parte 2, senza toccare niente qui se il
     riquadro dice "sotto c'è un vetro".
   - In coda al campo, subito a sinistra del segno delle opzioni (che non si sposta), compare una **X che cancella**: il
     focus resta aperto, la tastiera resta, tornano le più usate. Non chiude.
   - Quello che c'è sotto il campo cambia con la lettera, di colpo: nessuna misura animata. Il bordo alto del riquadro ha
     tre posti soli (sotto il campo, sotto una riga di app, sotto due); quello basso segue le righe. I gruppi lenti
     arrivano sotto, sfumando in 160 ms come oggi, e non spostano niente. Le righe non entrano una dopo l'altra: qui un
     risultato c'è nel fotogramma della lettera, e farlo aspettare sarebbe peggio. Cancellando tutto tornano le più usate.
   - Scorrere i risultati manda via tastiera e cursore, come oggi, e il riquadro prende l'altezza che la tastiera lascia.
     Uno striscio sotto un riquadro corto, o tra il campo e quello che ha sotto, vale come uno sul riquadro. Uno che
     parte su una delle app trovate no: in giù porta giù la ricerca, come sul campo; in su non fa niente. Due vetri in
     tutto, campo e riquadro; per chi ha le icone di vetro, in più quelle delle app trovate e quelle piccole nelle righe.
6. **Chiudere.**
   - *Tasto Home*: `Settle` verso 0. La tastiera scende subito; in 40 ms quello che era sotto il campo è sparito; il campo
     scende e si stringe; dall'ultimo quarto la Home risale e ricompare, e il vetro le passa DAVANTI; a 340 ms è la
     pillola, al suo posto, senza rimbalzo.
   - *Un tocco sul velo* fa quello che fa Indietro. A campo vuoto, o senza tastiera: chiude. Con qualcosa di scritto e la
     tastiera su: il primo abbassa solo la tastiera, il secondo chiude. Chiudere butta via quello che si è scritto
     (`Library.kt:153-162`), e il velo è dove passa il pollice. È un tocco solo se tra giù e su il dito ha fatto meno di
     `viewConfiguration.touchSlop`: una strisciata non chiude, nemmeno di lato, nemmeno una che il telefono racconta
     tutta nel su.
   - *Una fascia che non chiude*: dall'alto dello schermo fino a 24 dp sotto l'ultima cosa che c'è (il riquadro, o le app
     trovate, o "Più usate", o il campo se è solo), per tutta la larghezza. Dentro ci sono gli spazi tra campo, app e
     riquadro, i 18 dp ai lati e le parti vuote delle righe di icone. Lì un tocco che nessuno ha preso non fa niente. Il
     velo che chiude è quello che resta sotto; quando il riquadro arriva alla tastiera non ce n'è, e restano gli altri
     modi.
   - *Due tocchi*: per `doubleTapTimeoutMillis` dopo che il focus è stato aperto o chiuso senza un dito che lo porta (il
     tocco su "Cerca", il tocco sul velo, Indietro, il tasto Home) un altro dito che scende non tocca niente, dovunque
     sia: né chiude, né arriva alla Home. Così chi tocca "Cerca" due volte ha la ricerca, e chi tocca due volte il velo non
     apre un'app della Home che sta tornando e ancora non si vede (da quando si chiude i tocchi sono già della Home:
     `Stage.kt:59-66`). I trascinamenti non cambiano, e per l'elenco delle app non cambia niente.
   - *Indietro*: a campo vuoto uno solo chiude tastiera e focus insieme, quando la tastiera se ne va davvero: non quando
     il gesto comincia, e mai se viene annullato. Con qualcosa di scritto il primo abbassa la tastiera (lo fa Android) e i
     risultati prendono tutta l'altezza; il secondo chiude. Senza tastiera, uno. Con un menu aperto sopra il focus chiude
     prima il menu, e il focus resta.
   - *Tirando giù*: sul velo, su "Più usate", sulle app trovate, sul campo (un dito che ci resta fermo più di una
     pressione lunga è del campo, che seleziona) o sui risultati quando sono in cima. In mano c'è il campo, che scende col
     dito punto per punto lungo la strada vera (694 dp), con quello che ha appeso sotto, sparito dopo 104 dp. Decide la
     strada del DITO, la stessa dell'apertura: lasciato dopo più di metà di `SearchWay` (100 dp, col colpetto), o di
     scatto verso il basso, si chiude, e la molla lo porta nella pillola dalla velocità del dito; se no torna su. Chiude
     anche con del testo scritto: è un gesto voluto, come per l'elenco. Verso l'alto non si muove niente, nemmeno di un
     punto, nemmeno lasciando di scatto.
   - *La tastiera* se ne va quando il campo scende davvero sotto il dito, non quando il dito lo prende: uno striscio verso
     l'alto sul velo la lascia dov'è. Se la tirata è lasciata prima della soglia e il campo è vuoto, cursore e tastiera
     tornano da soli (il campo è in cima, lontano dal pollice); con del testo no: chi ha tirato guarda i risultati, e un
     tocco nel campo la riporta, come oggi.
   - La X cancella e non chiude. Il tasto Vai a campo vuoto non fa niente, e la tastiera resta (oggi la abbassa,
     `Library.kt:187-190`: nel focus sarebbe una chiusura per caso). I modi di chiudere sono questi quattro.
7. **Tornando da quello che si è aperto**: la Home, come oggi (la Home chiude lo `Sheet` quando lascia lo schermo,
   `HomeScreen.kt:206-214`). Solo dalla pagina di Android per un permesso si ritrova la ricerca com'era, con le sue parole,
   dalla porta da cui si era partiti e già al suo posto, senza viaggio. Ritrovare il focus dopo un risultato non è in questo
   compito: è una domanda fatta all'utente.
8. **Tirando SU la Home: l'elenco, com'è oggi.** 320 dp, tutte le app, niente tastiera, niente "Più usate", nessun velo
   scuro; il campo in cima arriva con l'elenco come oggi, e toccato prende la tastiera come oggi. Tre cose sole cambiano
   anche lì, perché campo e risultati sono gli stessi: il segno delle opzioni sta dentro il campo (il tasto tondo di vetro
   accanto sparisce: un vetro in meno), c'è la X, e chi scrive lì trova le app sullo sfondo e il resto nello stesso
   riquadro. Il resto è dell'elenco, e va scritto perché a vedersi le due schermate si somigliano: lì Indietro a campo
   vuoto toglie la tastiera e l'elenco resta; un tocco accanto al riquadro non fa niente; tirando giù va via l'elenco,
   lungo i suoi 320 dp; cancellando torna la griglia, non "Più usate"; il fondo non è scurito. Toccare "Cerca" non porta
   mai qui, e scrivere qui non porta mai nel focus. Se anche questa porta debba diventare focus è una domanda fatta
   all'utente: finché non risponde resta così. Guardalo nelle foto `library-*`.
9. **TalkBack, caratteri, animazioni, e quello che qui non c'è.** "Cerca" è un pulsante come oggi. Aperto il focus la Home
   per TalkBack non c'è; il fuoco è nel campo, poi la X se c'è, poi il segno delle opzioni, con un'etichetta sua
   ("Impostazioni della ricerca": oggi dice "Ricerca", che dentro un campo non dice che cosa apre), poi "Più usate" o le
   app trovate e i risultati. Il focus ha l'azione per chiuderlo (`dismiss`, come la cartella aperta,
   `OpenFolder.kt:217-220`) e nessun titolo: lo annuncia il campo che prende il fuoco. Il velo non è un elemento. **Finché
   il focus è aperto nessun nodo dice esattamente "Cerca"** (nella tappa 2 la copia delle parole della pillola non ha
   semantica). Chi scorre senza dito sposta solo i risultati (`scrollsAlone`). Dove finisce il cursore di TalkBack quando
   il focus si chiude non si decide qui: è tra le cose da provare sul telefono. Al 200% il riquadro scorre, e nella tappa
   2 il vetro va dal rettangolo della pillola a quello misurato del campo. Con "Rimuovi animazioni" la molla è già
   arrivata al primo fotogramma (`springTo` usa `animateTo`, `ui/Motion.kt:110-117`): chi tocca vede il focus comparire;
   chi tira muove ancora tutto, perché quello è il dito e non un'animazione: si lascia così. Non in questo compito, e dillo
   nel resoconto: aprire la ricerca con un tasto di una tastiera fisica; una scelta "meno trasparenza" per il velo
   (myGlass non ne legge nessuna per nessun vetro, e non comincia qui); una larghezza massima per gli schermi larghi.

**Nella tappa 1** c'è tutto questo, tranne il viaggio. Il movimento è quello di oggi: toccando "Cerca", o tirando giù, la
Home sfuma senza scendere, la pillola se ne va con lei, e il campo viene giù da dietro la barra di stato (`fieldComes`,
`Library.kt:209-219`); quello che sta sotto il campo arriva come oggi (`UnderField`, `:231-253`). Chiudendo, e tirando giù
per chiudere, il focus scende e sfuma come fa oggi l'elenco, lungo `ListWay` (320 dp), e lasciato decide a metà di quella
(160 dp). Dei punti 2, 3 e 6 valgono le regole, non i numeri del viaggio. Tre limiti noti, da scrivere nel resoconto e da
non correggere lì: "Cerca" non diventa il campo; chi chiude e subito tira su si ritrova in mano la ricerca (è così anche
oggi: `Sheet.kt:125-133`); un focus preso al volo dopo un tocco è sulla riga dall'alto, dove il dito che scende lo apre.

## Com'è costruito

### Tappa 1: lo stato, e quello che si vede fermo

**Lo stato: `home/Sheet.kt`, puro, coi suoi test.** Oggi "aperta per cercare" non è uno stato dello `Sheet`: `place()`
(:187-192) rimette `from = Below` a tutti e due i capi, e `Library` lo ricostruisce a mano (`looking`, `Library.kt:121` e
`:134-142`). Diventa uno stato:

```kotlin
/** What is out is the search, and nothing else: no list of apps. */
var focus by mutableStateOf(false); private set
/** When the search was last asked to open or to close without a finger, in the time of the touches. */
var asked = 0L; private set
```

- `open(search = true)` da chiuso: `focus = true`. Chiesto mentre se ne sta andando l'ALTRA porta (un tocco su "Cerca"
  nell'ultimo quarto di un elenco che si chiude, dove dell'elenco non si vede più niente): quella è chiusa lì (`place(0f)`)
  e si parte da chiuso. A foglio voluto non cambia porta. Per il ritorno da un permesso serve dire a parte se si scrive:
  `open(search, type = search)`.
- Il dito dalla Home chiusa (`only == null`): giù è `From.Above` e `focus` è vero; su è `From.Below` e `focus` è falso. Un
  dito che cambia idea passando dalla Home chiusa lo cambia con la riga, come oggi cambia `from`.
- `focus` non cambia in nessun altro momento: non quando il foglio arriva, non mentre se ne va. Si spegne a foglio chiuso
  (`place(0f)`) e con `shut()`.
- `asked` è l'ora (`clock() / 1_000_000`, come `asked` in `home/Unfold.kt:52-64`) dell'ultimo `open(search = true)`, o
  dell'ultimo `close()` di un focus, che ha fatto qualcosa: serve alla guardia dei due tocchi. Un dito che porta il
  foglio non la cambia, e nemmeno l'elenco delle app.
- `stir`: una funzione in più nel costruttore, chiamata da `go()` ogni volta che parte una molla; la Home
  (`HomeScreen.kt:187-189`) ci mette `state.stirs++`. Così chiede la frequenza alta anche una chiusura senza un dito sulla
  finestra e fuori dalla scala di Indietro: la regola di Indietro a campo vuoto, `dismiss` di TalkBack. `stirs` si legge
  solo nello `snapshotFlow` di `AtFullRate` (`ui/Rates.kt:82`): con un dito è in più, e non costa. Attento: alla riga 188
  il colpetto è passato come ultima lambda (`tick`, `Sheet.kt:86`), e un parametro aggiunto dopo se la prenderebbe.
- Una chiamata nuova mette il foglio aperto al suo posto senza molla (`open = 1`, `wanted`, `out`, la porta chiesta,
  `typing` se si scriveva): è il ritorno dalla pagina di un permesso, che oggi riparte da chiuso, 320 o 200 dp di strada
  mentre la finestra sta ancora tornando.
- Nel focus, un dito che lo prende al suo posto e sale non muove niente già oggi (`dragged` non passa 1, `Sheet.kt:53`), ma
  lasciato di scatto dà alla molla la sua velocità (`letGo`, :149-155), e tutto fa un saltello fino a 1,03: nel focus,
  lasciato al suo posto, la molla parte ferma, come fa già `onPreFling` (:237-246). Per l'elenco resta com'è.
- Il resto del motore, in questa tappa, resta com'è: le due righe, `up` e `down`, `opens()`, `take()`.

I punti di `HomeScreen` che mandano via lo `Sheet` (una pagina sopra, :197-204; `onStop`, :206-214; il tasto Home,
:217-223; la scala di Indietro, :253-271; un'app aggiunta dal menu, :331) chiudono anche il focus senza saperlo. È il
motivo di questa scelta.

**Le regole pure: `home/Focus.kt`, con `FocusTest`.** In questa tappa tre funzioni, senza Compose:
- *La tastiera se ne va da sola.* Riceve, ogni volta che cambiano: dove sta andando la tastiera (l'altezza di
  `imeAnimationTarget`), dov'è (`WindowInsets.ime`, quello animato), se il campo ha il fuoco, se la finestra ha il fuoco.
  È un fronte, mai un livello: si arma quando il bersaglio è sopra zero col campo a fuoco, e ricorda l'altezza più grande
  che la tastiera ha avuto da allora; scatta, una volta, quando il bersaglio è 0 E la tastiera è scesa sotto il 75% di
  quell'altezza E campo e finestra hanno ancora il fuoco; si disarma se il campo perde il fuoco o la finestra lo perde.
  Appena aperto il focus il campo è vuoto e a fuoco, e il bersaglio è ancora 0: non deve scattare. Il gesto Indietro non
  rilasciato abbassa la tastiera al più del 10%, uno annullato la riporta su, uno confermato passa il 75% nei primi
  fotogrammi.
- *Cosa fa un tocco che nessuno ha preso*: dentro la fascia, niente; fuori, con del testo e la tastiera su (bersaglio
  sopra zero) abbassa la tastiera; se no chiude.
- *La guardia dei due tocchi*: un giù che arriva entro il tempo dei due tocchi dall'ultima apertura o chiusura del focus
  chiesta senza dito non tocca niente; dopo, sì.

**`home/Library.kt`.**
- `looking` e il suo effetto se ne vanno: si legge `sheet.focus`, solo dove si piazza e si disegna o in uno
  `snapshotFlow`. `focus` cambia sotto il dito, al primo passo di chi tira giù: niente di composto può dipenderne.
- *La griglia* resta composta e misurata, e si piazza solo se non è focus (il blocco che piazza c'è già, :285-288). Le
  righe che al primo avvio crescono una per fotogramma (:275-282) aspettano finché quello che è fuori è il focus.
- *"Più usate"* esce dalla griglia, dov'è il primo elemento (:294-296), e diventa un nodo suo sotto il campo, allo stesso
  posto (92 dp sotto la barra di stato, 18 ai lati), piazzato solo nel focus a campo vuoto, raccolto da chiuso come fa
  `MostUsed`, da una app in su (`Search.most` ne dà già meno quando sono meno, `search/Search.kt:189-192`: cambia solo
  il confronto di `Results.kt:201`). Nello stesso commit `contentPadding` della griglia diventa `around(APPS_TOP)`: oggi
  è `APPS_TOP - GAP` (:291) perché conta su quella riga, che porta il suo spazio anche quando è alta zero
  (`Results.kt:193-198`); senza, le app dell'elenco salirebbero di 20 dp. Guarda `library-*` accanto a quelle di `main`.
- *Il velo*: il primo figlio della scatola che va sotto le pagine della ricerca (`underPages`, :164), così sotto la pagina
  "Ricerca" se ne va col resto. Un rettangolo nero disegnato una volta su un livello suo, di cui cambia solo l'alfa (`open`
  per uno dei due numeri, solo se `focus`). La sfocatura è `Backdrop.soft`, che `Wallpaper` incrocia già con `sheet.open`
  (`HomeScreen.kt:281`): non si paga. Il vetro legge lo sfondo e non il velo: campo e riquadro restano in luce, come i
  menu sopra la Home scurita. Mentre il focus se ne va l'elenco è già dietro la Home (`Stage.kt:60-66`), e il velo con lui.
- *Il tocco sul velo*: un rilevatore tuo, di poche righe (giù non consumato, su non consumato, meno di `touchSlop` in
  mezzo), che chiama la funzione pura; attivo solo con `focus` e `wanted`, letti al momento del tocco. Mettilo su un
  antenato di campo, app e lista (la scatola di `underPages`), non su una scatola dietro come `Outside` nelle cartelle
  (`OpenFolder.kt:279-283`): la lista dei risultati è grande quanto lo schermo, e un fratello sotto di lei non riceverebbe
  i tocchi (in Compose tra fratelli li prende quello sopra: a memoria, non letto; sull'antenato funziona comunque). Dove
  finisce la fascia lo dice una funzione sola ("dove finisce quello che c'è sotto il campo"): cambia quando arriva il
  riquadro. Una strisciata il rilevatore non la consuma: così quella che il telefono racconta tutta nel su arriva al
  gesto di `Stage`, che la tratta da trascinamento (`Gestures.kt:216-236`, `Pace.leaving`).
- *Tirare giù per chiudere*: sul velo, sulle app e sul campo il dito lo prende il gesto di `Stage`, che a foglio aperto
  prende quello che nessuno sotto ha consumato (`Stage.kt:50`, `Gestures.kt:217-227`); sui risultati in cima passa da
  `Sheet.scroll` (`onPostScroll`, `Sheet.kt:230-235`), com'è oggi.
- *La tastiera e il dito* (oggi :144-152: se ne va appena un dito prende il foglio). Nel focus se ne va quando
  `sheet.held && sheet.open < 1f` (`open` si legge solo mentre `held`: nessuna lettura a ogni fotogramma di una molla);
  nell'elenco resta com'è. Quando quel dito lascia e il focus resta voluto, a campo vuoto il campo richiede il fuoco.
- *Indietro a campo vuoto*: uno `snapshotFlow` solo, attivo con `focus` e `wanted`, dà alla funzione pura i quattro
  valori; quando scatta e il campo è vuoto: `sheet.close()`. Niente si compone: `imeAnimationTarget` e `ime` si leggono
  lì dentro. Dove è myGlass a mandare via la tastiera il fuoco si toglie PRIMA (come fa `KeyboardLeaves`,
  `Results.kt:172-178`), e la regola resta disarmata: uno scorrimento, un'app toccata (`ListedApp`, :348-351: oggi
  nasconde la tastiera senza togliere il fuoco), un risultato toccato (`Touched`, `Results.kt:380-383`: lo stesso), il
  primo tocco sul velo, e **una tenuta premuta su un'app** (`onLongPress` e `onLongClick` di `ListedApp`, :331 e :344-347:
  prima di `hands.ask`): se no, col menu aperto su una delle più usate, Indietro chiuderebbe il focus sotto il menu.
- *Vai a campo vuoto* (:187-190): niente. Con del testo, come oggi.
- *Il ritorno da un permesso* (`Searching.left` e `back`, `search/Searching.kt:51-70`; `again`, `Library.kt:129-132`):
  riapre la porta da cui si era partiti, con la chiamata che mette il foglio al suo posto. Oggi `again` dice solo se si
  scriveva (`!page`), e chi torna sulla pagina "Ricerca" aperta dal focus sotto ritroverebbe l'elenco.
- `UnderField` sfuma sotto il campo quello che è scorso (`fading`, :245-250 e :305-313): vale per la griglia, non per il
  riquadro, che taglia da sé quello che scorre.

**`search/Results.kt` e `search/Marks.kt`: le app sopra, e un riquadro solo (V4, E19).** Oggi `SearchResults` è una lista
sola con un elemento per gruppo (:139-161): le app a icone sullo sfondo, e per ogni altro gruppo un titolo sullo sfondo e
un vetro (`Heading`, `Ground`). Diventa tre cose, e la lista resta una:
- *Le app trovate*, fuori dalla lista: il titoletto e `Icons` com'è, due righe al più, piazzate dove sta "Più usate". Non
  hanno "Mostra altri" e non scorrono: un dito che parte su una di loro arriva al gesto di `Stage`.
- *La lista* (`LazyColumn`, :139) resta com'è per lo `Sheet`, per `scrollsAlone`, per la tastiera che se ne va
  (`KeyboardLeaves`), per il ritorno in cima a ogni lettera e per l'entrata dei gruppi lenti (:118-139, :169-181): grande
  quanto lo schermo, col fondo sul bersaglio della tastiera (`around()`, `Library.kt:255-259`), un elemento per gruppo.
  Dentro ha solo le righe del riquadro, e si disegna tagliata sul riquadro.
- *Il vetro*, uno (`glass(readable(…))`, raggio 24), dietro la lista: alto quanto il contenuto, mai oltre 12 dp dalla
  tastiera e mai meno di 120 dp. La sua altezza cambia quando cambiano il contenuto o il bersaglio della tastiera, mai
  mentre la lista scorre (un vetro che cambia misura rifà il suo taglio): se la leggi da `layoutInfo`, passa da un
  `derivedStateOf`, e misura il vetro dopo la lista nello stesso passo, o il suo bordo arriva un fotogramma dopo le righe.
- **I margini del riquadro sono `contentPadding` della lista** (6 dp ai lati, come `Ground` oggi; almeno 10 in alto), non
  spazio attorno alla lista. Il dito di `begin_to_scroll` parte 17 dp sotto il bordo basso del campo, al centro: senza
  app è 7 dp dentro il riquadro, con le app è nello spazio tra il campo e il loro titoletto. In tutti e due i casi lì
  deve esserci la lista (che manda via la tastiera), e niente che si possa tenere premuto.
- Titoli (`Title`, `Heading`, :208-234) e "Niente con queste parole" (:158-160) cambiano come dice il punto 5. Le righe
  (`Touched`, :352-396; `Do`, :399-406) e i segni (`Initials`, `ToFetch`: `search/Marks.kt:66` e `:74`) sono quelli di E19.
- `MostUsed` (:187-206): quelle che ci sono, dalla prima colonna (`Icons` lascia già vuoti i posti che avanzano, :260).
- `feature/search-apps` parte da qui: un gruppo nuovo devono essere righe e basta.

**`ui/Kit.kt`, `Field`, e `search/Pages.kt`.**
- `Field` (:296-336) prende un posto in coda, dentro la decorazione (:323-334), come l'icona in fondo a un campo
  qualsiasi: lì stanno la X (`Glyph.Close`), quando c'è del testo, e il segno delle opzioni (`Mark.Tune`), ultimo. Ognuno
  ha 48 dp di tocco (V4). `SearchButton` (`Pages.kt:61-79`), il tondo di vetro accanto al campo (`Library.kt:194`), se ne
  va: quello che faceva (togliere il fuoco, mandare via la tastiera, `searching.options = true`) lo fa il segno.
- Il testo e il cursore stanno su un livello loro, sopra il vetro: il cursore che lampeggia non deve ridisegnare nessun
  vetro (vedi "Da verificare", 2).
- Gli altri che usano `Field` (Aspetto, l'editor dei widget, i nomi delle cartelle, la pagina Widget) non devono cambiare
  di un pixel: guardalo nelle foto.

**`home/Stage.kt`: la guardia.** Un `pointerInput` in più sulla scatola del gesto (:45-54), prima di `verticalDrags`: al
passo `Initial`, un giù che arriva entro `viewConfiguration.doubleTapTimeoutMillis` da `sheet.asked` viene consumato (lo
dice la funzione pura). È quello che fa `Whole` per chi tocca due volte una cartella (`OpenFolder.kt:260-266`), senza
guardare dove. Il pager e `verticalDrags` partono anche da un giù consumato (`awaitFirstDown(requireUnconsumed = false)`,
`Gestures.kt:197`): i trascinamenti restano. Menu e cartelle stanno fuori dallo `Stage`, e non se ne accorgono.

### Tappa 2: il viaggio

**Il motore: ancora `home/Sheet.kt`.**

```kotlin
/** Pixels from the field down to its button: how far a finger takes the search to close it. The Home says it. */
var away = up
```

- `open(search = true)` da chiuso viaggia sulla riga dal basso (non mette più `From.Above`, :159): la riga dall'alto resta
  solo sotto il dito che tira giù dalla Home chiusa.
- Finché `focus`, la riga dal basso è lunga `away` e non `up`: in `dragged`, in `along`, nella velocità data alla molla.
  Lo `Sheet` prende `away` quando parte da chiuso: cambiato a foglio fuori non sposta niente, e vale dalla prossima
  apertura. La Home lo dice quando sa dove stanno pillola e campo (dal piano: `searchTop`; il campo: barra di stato più
  12 dp).
- Al rilascio che apre, dalla riga dall'alto, si cambia riga subito senza toccare `open` (`from = Below` prima di `go`):
  nel focus le due righe disegnano la stessa cosa, e così un focus preso al volo va uno a uno lungo `away` comunque sia
  stato aperto. La riga 130 di `take()` (`place(1f)` per la ricerca quasi arrivata) resta senza lavoro: toglila se i
  test lo confermano.
- Lasciato sulla riga dal basso con `focus`, decide la strada del dito: `opens()` guarda
  `felt = max(0, 1 − (1 − open) × away / down)` al posto di `open` (una funzione pura in più, col suo test), e lì scatta
  il colpetto. Così fermo a più di 100 dp dal suo posto si chiude, di scatto in giù si chiude da ovunque, e di scatto in
  su si apre da ovunque, come l'elenco.
- **Un focus che se ne sta andando da solo non si riprende, e il dito che arriva in quel momento aspetta.** `take()` con
  `focus && !wanted && from == Below && open > 0` non ferma la molla e non prende niente, ma segna che un dito aspetta;
  quando la molla arriva (`place(0f)`) quel dito riceve la Home chiusa (`held = true`, `only = null`, `told = false`), e i
  suoi passi da lì in poi portano l'elenco se va su, la ricerca se va giù. `letGo`, `go`, `shut`, e `onPreFling` quando
  `!held`, cancellano l'attesa. Senza la regola chi chiude e subito tira su per l'elenco si ritrova in mano la ricerca,
  che un colpo verso l'alto riapre, e senza tastiera. Senza l'attesa quel dito non avrebbe niente per tutta la
  strisciata: `Stage` l'ha già preso e ne consuma ogni passo (`Stage.kt:50-53`, `Gestures.kt:216-234`), mentre `drag`
  torna 0 e `letGo` esce (`Sheet.kt:138`, `:150`). `Stage` e `Sheet.scroll` passano tutti e due da `take()`: fanno la
  stessa cosa. Un tocco su "Cerca" mentre torna lo riapre da dov'è, come oggi. Mentre si apre, invece, si prende. Una
  tirata lasciata presto, che torna a zero sulla riga dall'alto, si riprende come oggi: è ancora il gesto che apriva.
- `typing`, `wanted`, `held`, `out` restano come sono. La tastiera si chiede dove si chiede oggi, e solo lì: al tocco, e
  al rilascio che apre (`Library.kt:143`).

**La strada: `home/Focus.kt`, pura, come `Way` in `Unfold.kt`.** Dati il rettangolo della pillola e quello del campo, per
ogni `open`: rettangolo e raggio del vetro; quanto si vedono le parole della pillola e quelle del campo, e a che distanza
dal bordo sinistro sta "Cerca"; quanto è scesa la Home e quanto si vede; il velo; quanto si vede quello che sta sotto il
campo e di quanto è spostato.

**Chi legge cosa, e dove.** `open`, `focus` e `from` si leggono solo dove si piazza e si disegna (`layout { }`,
`graphicsLayer { }`, il disegno), mai componendo; componendo solo `wanted`, come fa già `Whole` (`OpenFolder.kt:272`).
- *Il rettangolo della pillola* è il piano (`searchTop`, al centro) più la sua misura, detta a ogni cambio
  (`onSizeChanged`) e letta quando si disegna. Non si chiede alla Home con `positionInWindow`: sopra `HOME_GONE` la Home
  è due schermi più giù (`Stage.kt:83`), e sotto il dito la pillola è al 94%. È lo stesso motivo di `Grid.placeOf`. E non
  "una volta": coi puntini la pillola è larga 14 dp in più per pagina (`HomeScreen.kt:637-645`), le pagine nascono e
  muoiono anche a focus aperto ("Aggiungi alla Home" dal menu di una delle più usate), e per misura dello schermo,
  densità e tema scuro l'activity non viene rifatta (`AndroidManifest.xml:53`).
- *Pillola vera*: un livello con alfa 0 finché `focus && open > 0`. **La stessa condizione, e solo quella, accende il
  vetro che viaggia**: con un dito tornato a zero senza lasciare il foglio è ancora `out`, e con due condizioni diverse
  lì si vedrebbero tutti e due, con l'ombra doppia.
- *Il vetro che viaggia*: una `Canvas` che chiama `PanePainter.draw` al rettangolo di quel fotogramma, come `Panel` in
  `OpenFolder.kt` (:289-307), con un `PanePainter` suo (`rememberPanePainter()`, `glass/Glass.kt:86-90`: i suoi tagli, uno
  per fotogramma, non devono cacciare dalla memoria quelli delle icone delle cartelle, e `CutMemo` ne tiene 8). Ai due
  capi è `Pane.Pill` col raggio della pillola (17 dp, `HomeScreen.kt:633`) e con quello del campo (23 dp,
  `ui/Kit.kt:310`): in mezzo è `Pane.Pill` col raggio di quel fotogramma, e non c'è altro da mescolare. **La prima riga
  del blocco che disegna è l'uscita**: finché il foglio non è fuori non disegna e non legge niente, né la luce né `open`.
  `Panel` può leggere la luce perché esce dalla composizione con la sua cartella; questo vetro resta composto per sempre
  con l'elenco, e non è un `GlassNode`: non ha `Sight` (`glass/Glass.kt:149-158`, `:188-191`), che è quello che oggi tiene
  ferma la capsula del campo a elenco chiuso. Senza l'uscita una Home ferma col telefono in mano ridisegnerebbe un vetro
  a ogni passo della luce.
- *Il campo*: uno solo per le due porte, impaginato una volta al suo posto, e da questa tappa senza vetro suo (`Field`
  prende un modo senza fondo): il vetro è sempre quello della `Canvas`. Dalla porta dell'elenco vetro e scritte arrivano
  con la formula di oggi (`fieldComes`). Nel focus le scritte seguono il vetro nel disegno, come `follows`
  (`OpenFolder.kt:338-348`), tagliate dal vetro, sul loro livello.
- *Le scritte della pillola* che viaggiano le disegna la stessa funzione che disegna quelle della pillola vera (puntini
  con la pagina di quel fotogramma, o lente, e "Cerca"): il tasto Home chiude il focus mentre porta alla prima pagina, e
  una copia fatta a parte all'arrivo scatterebbe. Senza semantica.
- *La Home*: `stepsBack` (`Stage.kt:79-88`) la disegna spostata in giù quando quello che viene è il focus. Nel disegno e
  non col livello, come la riduzione che c'è già: nessun vetro della Home si ridisegna. Un vetro prende lo sfondo da dove è
  impaginato, non da dove è disegnato: dock, widget e icone di vetro si portano dietro il loro pezzo di sfondo per quei
  50 dp, mentre svaniscono. C'è una foto apposta (sotto); se è brutto dillo: il rimedio è in `glass/`, non tuo.
- *Davanti alla Home mentre torna*: mentre si chiude `Library` è già dietro la Home (`Stage.kt:60-66`), ma il vetro del
  campo le deve passare davanti. Come `Whole` (`OpenFolder.kt:252-276`): una scatola attorno a vetro, scritte della
  pillola e campo che, **solo mentre l'elenco è dietro la Home** (`!held && !wanted`, a foglio fuori), invece di
  disegnarsi si registra in un `GraphicsLayer`; e un terzo figlio dello `Stage`, sopra Home ed elenco e sotto menu e
  cartelle, che in quel momento lo mostra e non prende tocchi. Il resto del tempo il campo si disegna al suo posto, sotto
  i menu e le pagine della ricerca come oggi, e il nodo in cima non disegna e non legge niente: la sua prima riga è
  l'uscita. Mostra solo il vetro del campo e le sue scritte, non tutto l'elenco: se no ogni fotogramma di ogni apertura,
  anche dal basso, passerebbe da una registrazione dell'elenco intero. Va via con le pagine nostre come l'elenco
  (`stepsBack(cover)`). L'alfa di `underPages` deve stare DENTRO quello che si registra, non sopra: chiudendo col tasto
  Home dalla pagina "Ricerca" il campo è nascosto, e tale deve restare (lì la pillola ricompare alla fine: va bene così).
- *Sotto il campo* (`UnderField`): nel focus, niente fino a 0,85, poi appeso al campo. Le formule di `fieldComes` e di
  `UnderField` per `From.Above`, e `FIELD_THERE`, se ne vanno con la strada dall'alto.

### Letto, e non visto su un telefono

Se è diverso, dillo nel resoconto. Nei sorgenti di Android scaricati per le proposte (detti di GrapheneOS 17; la
versione non è scritta nei file): con la tastiera su il primo Indietro è suo (`ImeBackCallbackProxy`,
`WindowOnBackInvokedDispatcher.getTopCallback`); col gesto, la tastiera viene presa in mano quando il gesto COMINCIA
(`ImeBackAnimationController.onBackStarted`), il gesto non rilasciato la abbassa al più del 10% (`PEEK_FRACTION`), e in
quel momento alla finestra arrivano già gli inset di arrivo (`InsetsController`: letto fin lì, non dentro `ViewRootImpl`);
la tastiera sale in 285 ms. Nei sorgenti di Compose (`androidx-main`, non la versione fissata dal progetto):
`imeAnimationTarget` si scrive a ogni `onApplyWindowInsets` e `WindowInsets.ime` a ogni passo dell'animazione;
`detectTapGestures` consuma il giù e il su, mai i movimenti, e non ha soglia né tempo; un campo di testo guarda i
trascinamenti solo dopo una pressione lunga. **Non letto**: in che ordine, quando si apre la tendina delle notifiche,
arrivano la finestra che perde il fuoco e la tastiera che scende; se il nuovo Indietro è acceso da solo per myGlass; i
due punti a memoria detti sopra (i fratelli in Compose, il giù consumato e la vista di un widget). Il ramo
`feature/clean-look` è stato letto com'era la sera del 24 dicembre (b9ed863, della seconda passata fatta solo E7):
`search/*`, `Library.kt`, `Sheet.kt` e `Stage.kt` lì erano ancora quelli di `main`. Un Indietro solo anche con del testo
vorrebbe un callback nostro a `PRIORITY_OVERLAY`, che passa davanti a ogni altro Indietro: non si fa.

## Dati

Nessuna impostazione nuova: niente in `Settings`, in "Tutto in un file", in `CHOSEN`. Il conto delle app aperte resta dov'è
(`no_backup/opened.json`). Quello che si scrive continua a non andare nel log e a non essere salvato: nemmeno per ridarlo
a chi chiude per sbaglio. Nessun permesso, nessuna dipendenza, niente nel manifest. Se scopri che serve una di queste
cose, non aggiungerla: scrivilo.

## Prestazioni

- `focus-still` e `focus-moves` (sotto) devono dire quello che dice `measures`: Home rifatta al più 1 volta (attesa 0),
  riquadri al più 1, shader creati 0. Anche con la tastiera che sale: `HomeScreen` legge le barre di sistema componendo
  (:282-287), e la Preview non ha mai contato cosa succede quando arriva la tastiera (`measures` apre l'elenco dal basso,
  senza). Se la Home si rifà lì, trovare perché fa parte del compito.
- Vetri fermi: 1 prima di scrivere, 2 coi risultati (oggi campo, tasto tondo e uno per gruppo: 6, conta `estetica.md`);
  in più, per chi ha le icone di vetro, quelle sullo sfondo e quelle piccole nelle righe, come oggi. Con la luce ferma e
  il cursore che lampeggia un focus fermo non disegna vetri: lo tiene `focus-still`, con un tetto scritto nello script.
  Scorrendo i risultati il vetro del riquadro non si ridisegna.
- (Tappa 2) Un vetro solo viaggia, e dice numeri nuovi a uno degli 8 shader a ogni fotogramma, come il pannello di una
  cartella: nessuno ne nasce. Quanti vetri si disegnano per fotogramma mentre il focus si apre e si chiude lo tiene
  `focus-moves`, con un tetto. A focus chiuso il vetro che viaggia e il nodo in cima non disegnano niente.
- L'elenco è composto una volta, quando la Home è ferma (`HomeScreen.kt:273-279`), e con lui campo, "Più usate" e velo;
  `SearchResults` nasce alla prima lettera, come oggi. Mentre qualcosa si muove non cambia nessuno stato letto
  componendo.
- La lista dei risultati è alta come senza tastiera (lo è già: `Results.kt:139`, `Library.kt:255-259`): quando un dito
  comincia a scorrere e la tastiera se ne va, sotto quel dito non si compone niente; cambiano l'altezza del vetro e del
  ritaglio, una volta.
- Niente `RenderEffect`, niente copia dello schermo da sfumare (il velo è un rettangolo solo, con `ModulateAlpha`), niente
  lavoro nel fotogramma del tocco oltre a chiedere il fuoco. La Home sotto il velo non si sfoca: se ne va, come sotto
  l'elenco e sotto una cartella.
- Distanze, soglie e molle in `ui/Motion.kt`. Ci sono già: `SearchWay`, `ListWay`, `Flick`, `Settle`, `HOME_GONE`. Nuovi:
  i due numeri del velo, la fascia che non chiude (24 dp), la parte di tastiera della regola di Indietro (0,75); nella
  tappa 2 da dove si vede quello che sta sotto il campo (0,85), e `FIELD_THERE` se ne va. Nessuna molla nuova.

## Prove

**Test puri.** Build verde sul ramo a ogni tappa.
- `SheetTest` (`app/src/test/java/io/github/sirionero/myglass/SheetTest.kt`), tappa 1: `focus` acceso dal tocco e da chi
  tira giù, mai da chi tira su né da `open(false)`; un dito che cambia idea passando dalla Home chiusa lo cambia; resta
  acceso mentre il foglio se ne va, spento da chiuso e dopo `shut()`; chiesto mentre l'altra porta se ne va, quella è
  chiusa e si parte da zero; a foglio voluto la porta non cambia; `open(true, type = false)` non chiede la tastiera;
  messo al suo posto non passa da nessun punto di mezzo, con la porta e il `typing` chiesti; `asked` è l'ora di
  `open(true)` e del `close()` di un focus, e non la cambiano un dito, `open(false)` né il `close()` dell'elenco; `stir`
  è chiamato quando parte una molla; nel focus, al suo posto, il dito che sale non lo muove, e lasciato di scatto verso
  l'alto resta fermo; nell'elenco lo slancio c'è ancora.
- `SheetTest`, tappa 2: cambia "a search all but in its place is pulled away downwards, as the list is" (dopo
  `open(true)` la riga è già quella dal basso, e il dito la porta giù da dov'è lungo `away`, non lungo `up`, senza
  salto); "pulled down it is the search, with the keyboard once it is let go" resta, con `focus` vero fino alla chiusura.
  Nuovi: in focus e al suo posto, il dito che scende di `d` porta `open` a `1 − d / away`; lasciato fermo oltre metà di
  `down` si chiude, prima no; di scatto in giù si chiude da ovunque, e di scatto in su si apre da ovunque; la molla parte
  alla velocità del dito; il colpetto scatta una volta, a metà di `down`; preso al volo dopo un tocco va uno a uno lungo
  `away`, e preso al volo dopo una tirata lasciata lo stesso; preso mentre se ne va, i passi prima dell'arrivo non
  muovono niente e la molla arriva in fondo, quelli dopo portano l'elenco (in su) o la ricerca (in giù); lasciato mentre
  aspetta, non resta niente; lo stesso passando da `Sheet.scroll`; `typing` è vero subito toccando, e tirando solo al
  rilascio che apre; `away` cambiato a foglio fuori non sposta niente, e vale alla prossima apertura.
- Un test a caso, come `.claude/compiti/FuzzFolders.kt`, già dalla tappa 1: qualunque sequenza di prendi, trascina,
  lascia, apri, chiudi, `shut` e "al suo posto" lascia `open` tra 0 e 1,03, `focus` falso da chiuso, mai `typing` senza
  `wanted`; dalla tappa 2, mai un dito che aspetta dopo che si è alzato.
- `FocusTest`, tappa 1. La tastiera: scatta una volta quando se ne va davvero; non scatta appena aperto (bersaglio
  ancora 0, mai armata); non per una tastiera chiesta e mai salita; non per un gesto cominciato e annullato (scende del
  10% e torna); non se il fuoco è stato tolto prima; non se la finestra non ha il fuoco; scattata, non riscatta finché
  la tastiera non è tornata. Il tocco: niente dentro la fascia; fuori, tastiera giù con testo e tastiera, chiude negli
  altri casi. La guardia: un giù entro il tempo dei due tocchi non tocca niente, uno dopo sì.
- `FocusTest`, tappa 2: a 0 il vetro è il rettangolo della pillola e a 1 quello del campo, bit per bit; oltre 1 non si
  muove; il raggio è sempre metà dell'altezza; il bordo alto è una retta (il dito che scende di `d` trova il campo `d`
  più giù); la larghezza non cala mai e non passa quella del campo, anche con una pillola più larga del solito (caratteri
  al 200%, tante pagine); pillola con la lente, con 2 e con 5 pagine: le sue parole finiscono a `HOME_GONE`, e "Cerca" va
  in linea retta dalla distanza che ha nella pillola a quella che ha nel campo, sempre dentro il vetro; rettangolo della
  pillola cambiato a focus aperto: il ritorno arriva su quello nuovo; sotto il campo niente prima di 0,85 e tutto a 1,
  spostato quanto il campo; la Home è sparita a `HOME_GONE` ed è scesa di `open × down`, cioè quanto il dito di chi tira
  giù; il velo è 0 a 0, pieno a 1, mai di più, coi due valori.

**Preview della release** (`.github/preview-release.py`).
- Quello che c'è deve passare senza cambiare cosa controlla: tutto il gruppo `search`, `search-themes` (in `start`),
  `look-search`, `measures`, `apps-open`. Passano da `home()` (:405), `look_for` (:3087-3105), `begin_to_scroll`
  (:3075-3084), `bring` (:219), `in_list` (:546-551), `app_list` (:554-562), che contano su cinque cose: toccato "Cerca"
  c'è "Cerca app e altro" (`FIELD`, :72); a focus aperto nessun nodo dice "Cerca" (`find` è un confronto esatto,
  :137-138); il dito di `begin_to_scroll` (parte 40 dp sotto il centro del campo e sale di 50 pixel) manda via la
  tastiera; quello di `bring` (da 1900 a 700 pixel, al centro) scorre i risultati; il segno delle opzioni si tocca anche
  con del testo nel campo. Di quel segno cambia l'etichetta: le quattro righe che toccano "Ricerca" dal campo (:2534,
  :3325, :3351, :3394) cercano quella nuova; quelle che la cercano in Aspetto (:2431-2432, :2456) restano. `in_list()` è
  vero anche nel focus (c'è il campo e non c'è "Cerca"): dove serve distinguerli si guarda un'app dell'elenco. Il gruppo
  `search` si lancia da solo prima di tutta la corsa.
- `search-top` (`search_top`, :3187-3209) confronta i pixel tra il titolo "Da scaricare" e il titolo "Sul web" con e
  senza tastiera: la regola che controlla vale anche col riquadro, perché quello che si trova è appeso in alto. Se cade
  perché il vetro del riquadro, più basso con la tastiera, lì dentro ha un'altra sfumatura, non allentare la soglia:
  scrivi cosa cambia. Cade già una volta su tre per una divisione per zero dello script (il riquadro confrontato è vuoto
  quando il primo titolo arriva sotto il secondo, :3193): quella non correggerla tu. La corregge un altro agente sul
  ramo `fix/search-top`, e arriva con `origin/main` (`.claude/STATO.md:80-81`, `.claude/compiti/look-2.md:62`); finché
  non c'è, un `FAIL` di `search-top` con `ZeroDivisionError` nel log si rilancia.
- `search-most` (:3356-3371) cambia: dopo "Cerca" ci sono il campo, "Più usate" e la tastiera, e un'app dell'elenco che
  non è tra le più usate NON è sullo schermo; con due sole app contate "Più usate" c'è lo stesso, con quelle due; tirando
  su c'è l'elenco, e non "Più usate" (questo c'è già). Riscrivi la sua riga in `STEPS`.
- Gruppo nuovo, `group("focus", OPENED)`: `search` arriva già a 11 minuti su 12 (`CLAUDE.md`, i tempi del 24 dicembre), e
  un emulatore in più non costa tempo. Con le app contate scritte a mano, come fa `search_most`. **Le strisciate dei
  controlli nuovi vanno a passi** (`motionevent`: giù, passi, su), non con `swipe`: l'emulatore ogni tanto ne perde una,
  e di una strisciata può arrivare solo il su. Il `carry()` della release (:3445-3462) tiene il dito fermo 1,2 secondi
  prima di muoverlo, che sulla Home è una pressione lunga: serve una variante senza attesa, che prima di lasciare si
  ferma (un dito lasciato "piano" deve avere velocità zero). E vanno fatte con `long_press_timeout` alzato, come fanno
  già `moving()` (:2198-2211) e `search_themes` (:3374-3398): tra il giù e il primo passo l'emulatore può metterci più di
  una pressione lunga, che sulla Home è la modifica, su un'icona il menu e sul campo la selezione. Le distanze sono scelte
  perché i controlli valgano in tutte e due le tappe: 60 dp non bastano mai, 130 aprono, 220 chiudono.
  - `focus-open`: toccando: campo, tastiera (`writing()`), "Più usate", nessuna app che non sia tra le più usate, nessun
    nodo "Cerca". Due tocchi su "Cerca" a 100 ms uno dall'altro ("Da verificare", 7): il focus è aperto e il campo è
    vuoto. Tre lettere che trovano un'app e una pagina delle Impostazioni: l'app è sopra il riquadro (più in alto del
    nome del primo gruppo) e c'è "Cancella"; toccata: campo vuoto, tastiera ancora su, di nuovo "Più usate". Tirando giù
    la Home di 130 dp, da accanto a "Cerca": lo stesso focus, con la tastiera. Una tirata di 60 dp, lenta: resta la Home,
    e la tastiera non è venuta.
  - `focus-close`: ogni volta si ritrova la Home con "Cerca" dove era prima di aprire, e senza tastiera. Un Indietro a
    campo vuoto con la tastiera su; con del testo, il primo Indietro lascia i risultati e toglie la tastiera, il secondo
    chiude; il tasto Home; un tocco sul velo a campo vuoto; con del testo e la tastiera, il primo tocco sul velo lascia i
    risultati e toglie la tastiera, il secondo chiude; il dito giù di 220 dp sul velo a campo vuoto, poi dal campo, poi
    sui risultati in cima con del testo. Poi un risultato aperto e Indietro: la Home.
  - `focus-stays`, quello che NON deve chiudere: un tocco tra il campo e quello che ha sotto, uno 10 dp sotto il
    riquadro, uno tra due icone di "Più usate"; un dito giù di 60 dp, lento, sul velo a campo vuoto: il focus c'è, e la
    tastiera è tornata; uno striscio verso l'alto sul velo: focus e tastiera come prima; Vai a campo vuoto: lo stesso;
    tenuta premuta una delle più usate: c'è il menu, Indietro lo chiude, e il focus c'è ancora; due tocchi a 100 ms uno
    dall'altro sul velo, sopra un'icona della Home ("Da verificare", 7): resta la Home, e nessuna app si è aperta. Con
    `inputs[api]=37.0`: il gesto dal bordo cominciato e annullato ("Da verificare", 4).
  - `focus-list`, la porta dell'elenco: elenco tirato su, campo toccato, parole scritte: i risultati ci sono, e un'app
    dell'elenco che non è tra le trovate no; Indietro toglie la tastiera e l'elenco resta; "Cancella" riporta la griglia,
    e non "Più usate"; dalla riga che propone i contatti alla domanda di Android, e ritorno: si ritrova l'elenco con le
    parole, non il focus.
  - `focus-still`: la pagina Misure registra dieci secondi col focus aperto toccando "Cerca", fermo, a campo vuoto, col
    cursore che lampeggia: Home rifatta al più 1 volta, riquadri al più 1, nessuno shader, e "Vetri disegnati" sotto un
    tetto che scrivi nello script dopo la prima corsa verde (atteso: pochi, quelli dell'apertura; col codice di `main`
    sono campo e tasto tondo a ogni lampeggio). Nell'emulatore la luce è ferma: quel conto è solo del cursore.
  - (Tappa 2) `focus-moves`, come `folder_moves` (:3773-3814): la pagina Misure registra, con le animazioni tre volte più
    lente, mentre il focus si apre toccando (con la tastiera) e si chiude, e mentre si apre tirando giù (in una seconda
    registrazione, se in dieci secondi non ci sta): Home e riquadri rifatti al più una volta, nessuno shader, e i vetri
    per fotogramma sotto un tetto scritto dopo la prima corsa verde (atteso: quelli dell'elenco che si apre in
    `measures`, più uno che viaggia): se no `FAIL`. Poi, con Android venti volte più lento, foto in fila mentre si apre,
    mentre si chiude col tasto Home e mentre si riapre prima che sia arrivato (`focus-moves-opens-N`, `-closes-N`,
    `-again-N`): lì si guardano lo scambio tra la pillola e il vetro ai due capi (e il 94% del tocco), le scritte, il vetro
    davanti alle icone che tornano. Per `-again-N`: un tocco su "Cerca" riapre solo nell'ultimo quarto, quando la Home è
    rientrata nella finestra (con Android venti volte più lento, da circa 2,8 a 5 secondi dopo il tasto Home), e lì
    `uiautomator` non legge: si tocca a coordinate salvate prima.
  Se un gruppo passa i 12 minuti dividilo (`focus-list`, `focus-still` e `focus-moves` in un gruppo `focus-seen`, come
  `folders-seen`): costa un emulatore, non tempo. Solo il tuo gruppo mentre lavori (`inputs[only]=focus`, e `search`
  quando tocchi `Results.kt`); alla fine di ogni tappa tutta la corsa una volta (Android 15), e `focus` e `search` anche
  con `inputs[api]=37.0`.

**Preview di debug** (`.github/preview.sh`, gruppo `library`, :225-255), con le app contate scritte come fa già `looks`
per `shape-most`:
- Tappa 1. Sotto Chiaro, Scuro e Carta: il focus fermo prima di scrivere (`focus-<tema>`) e coi risultati
  (`focus-<tema>-found`); coi risultati anche sotto Monokai, dove nome del gruppo e dettagli si leggono peggio finché
  non c'è E4. Carta è quella dove il velo rischia di fare grigio, e ha le icone di vetro: lì si vedono sul velo quelle di
  "Più usate" e delle app trovate, e nel riquadro quelle piccole nelle righe. Con una foto di tono opposto al tema, come
  fa già `looks` (:161-173): Chiaro su una foto scura e Scuro su una chiara, fermo e coi risultati (`focus-light-photo`,
  `-found`, `focus-dark-photo`, `-found`): lì si leggono i nomi sul velo, le icone della barra di stato e le scritte del
  riquadro. Il menu di una delle più usate tenuta premuta (`focus-menu`): la sua ombra va sopra tutto, campo compreso,
  come sulla Home; se è troppo scuro dillo, il rimedio è in `TileMenu.kt`. Coi caratteri e lo schermo più grandi che ci
  siano (`font_scale 2.0`, `wm density 540`, come per "Regola"): `focus-large`, `focus-large-found` (lì il riquadro ha
  poco posto: si guarda la regola dei 120 dp).
- Tappa 2. A metà strada sotto un dito fermo: `carry search-pull` (:240) col dito a 25, 50, 100 e 150 dp di strada, e
  quella a 25 dp anche con una foto come sfondo e un tema dal vetro limpido (la Home che scende coi suoi vetri); poi
  `search-pulled`. Chiudendo, il dito fermo a 50, 150 e 400 dp col campo in mano (`focus-away-N`), poi `focus-gone`: si
  parte dal velo appena sotto il campo, non dal campo, dove un primo passo in ritardo sarebbe una pressione lunga (2
  secondi nel debug) e il campo si terrebbe il dito. Sotto Chiaro, Scuro e Carta a metà strada (`focus-<tema>-half`), e
  `focus-large-half`.
- Cambiano da sole, e vanno riguardate: `shape-most`, `shape-found`, `search`, `library-typed`, `library-*`,
  `search-pull-*`, e nella release `search-themes-*` (sono le foto di V4).
- **Guarda le foto con Read**, una per una, accanto a quelle di `main`: con l'occhio di chi deve dire "c'è meno vetro di
  prima" e, nella tappa 2, "il tasto è diventato il campo".

**Solo sul telefono.** L'emulatore fa un fotogramma al secondo e di solito ha Android 15: se la scena è bella lo dice solo
il telefono dell'utente (Android 17, 120 Hz). Nel resoconto di ogni tappa metti una sezione "Da provare sul telefono" con
questi punti, e per ognuno: cosa fare, in parole che l'utente possa seguire; cosa guardare; quale numero lo cambia (file
e nome) e cosa proveresti per primo.

Tappa 1:
1. Il velo: 34% e 8% sul suo sfondo e su una foto; il vetro in luce sopra il velo, bello o sbagliato; Carta. I nomi
   delle app sul velo e le scritte nel riquadro con una foto di tono opposto al tema.
2. Indietro a campo vuoto, col gesto: "appoggia il dito sul bordo e trascina senza lasciare: la ricerca resta; torna al
   bordo e lascia: tutto com'era; rifallo lasciando: si chiude una volta sola, insieme alla tastiera". E quando la
   tastiera se ne va per altro (la tendina delle notifiche, un cambio di tastiera): la ricerca resta? Se la regola dà
   fastidio si toglie, e si torna a due Indietro.
3. Toccare fuori con delle parole scritte: il primo tocco abbassa la tastiera, il secondo chiude. Giusto, o uno di
   troppo? E tirando giù: capita di perdere le parole per sbaglio? Rimedio pronto, da non fare ora: le parole restano in
   memoria qualche secondo per chi riapre subito, mai su disco.
4. Con una mano sola: apri, tocca una delle più usate; scrivi, tocca un'app trovata e il terzo risultato. Le icone, sotto
   il campo, sono a portata di pollice? Rimedio, da non fare ora: appese sopra la tastiera. E scrivendo una lettera sola:
   mancano le app oltre le prime due righe, ora che "Mostra altri" per le app non c'è?
5. Tocca "Cerca" due volte in fretta: resta aperta? Compare una lettera (il secondo tocco può finire sulla tastiera che
   sale)? Due tocchi svelti fuori, sopra un'icona e sopra un widget di un'altra app: si apre qualcosa?
6. Scrivi piano tre lettere guardando i bordi del riquadro; poi scorri, e tocca di nuovo il campo. Il riquadro che cambia
   misura e posto dà fastidio? Due rimedi, da non fare ora: non si accorcia finché il campo non è vuoto; oppure la sua
   altezza segue una molla nel disegno, come il pannello di una cartella.
7. La pagina Misure, registrando mentre apri e chiudi la ricerca tre o quattro volte: "Home rifatta" (se non è 0, la
   tastiera cambia qualcosa che la Home legge) e i fotogrammi in ritardo, accanto ai numeri della 0.3.0 (609 fotogrammi,
   9 in ritardo, Home rifatta 0, shader 0). La luce che segue il telefono mentre scrivi: si ridisegnano campo e riquadro,
   mai i vetri della Home.
8. Arresto forzato di myGlass e subito un tocco su "Cerca": si apre senza inciampare?
9. TalkBack: in che ordine legge; dove finisce il suo cursore quando la ricerca si chiude (dovrebbe tornare su "Cerca").
   I caratteri al 200%.

Tappa 2:
1. Tirando giù, il tasto sale tre volte e mezza più svelto del dito, e gli passa sotto: sembra una cosa in mano o un
   telecomando? Numero: `Motion.SearchWay` (a 260 dp il rapporto scende a 2,7). Se non basta, per chi tira il campo può
   scendere dall'alto col dito, com'è nella tappa 1: è un compito a parte, non farlo ora.
2. La pillola a 41 dp per fotogramma: un movimento o una fila di pillole? Anche tirando svelto e lasciando di scatto:
   sotto un dito a 1000 dp al secondo il vetro fa 29 dp per fotogramma, a 2000 ne fa 58, e lasciato a 3000 la molla
   parte a 87. Numeri: `SearchWay`, e una molla sua per il focus (0,9 e 220: 34 dp per fotogramma, al 97% in 300 ms).
3. Al tocco, il tasto premuto (94%) che diventa il vetro a misura piena: si vede uno scatto?
4. La tastiera: quanti fotogrammi dopo il tocco comincia a salire, se il campo arriva prima o dopo di lei.
5. Chiudi e subito tira su: l'elenco viene al primo colpo?
6. Tira giù, lascia, e riprendi subito il campo: ti segue?
7. Chiudere tirando giù: 100 dp bastano, sono troppi o troppo pochi?
8. Chiudendo con un tocco fuori a tastiera su, il ritorno nel tasto avviene dietro la tastiera che scende: si nota?
9. Tirando giù piano con una foto come sfondo: i vetri della Home (dock, widget) che scendono si portano dietro il loro
   pezzo di sfondo. Si vede?
10. La pagina Misure con la Home ferma, la ricerca chiusa e il telefono mosso in mano: "Vetri disegnati" accanto a
    quelli della versione di prima.

**Testi.** Due nuovi, nelle due lingue, accanto a quelli della ricerca: l'etichetta della X ("Cancella" / "Clear":
`delete` è "Elimina", `close` è "Chiudi") e quella del segno delle opzioni ("Impostazioni della ricerca" / "Search
settings"). `search_options` ("Ricerca") resta per il titolo della pagina e per Aspetto. Ci sono già: `search` ("Cerca"),
`search_all` ("Cerca app e altro"), `find_most` ("Più usate"), `find_apps` ("App"), `find_more`, `find_none`.

**`CLAUDE.md`.** Tappa 1, "Ricerca": cosa c'è sullo schermo nel focus; le app trovate sullo sfondo e il riquadro solo, e
che sullo schermo le app stanno sopra un conto, che nell'ordine di `Group` viene prima e che Vai apre ancora per primo;
la X; i modi di chiudere e la regola di Indietro a campo vuoto; cosa resta dell'elenco. "Movimenti": lo `Sheet` ha
`focus`; cosa fa tirare giù la Home lo dice ancora `Sheet.take()`. "Perché mentre qualcosa si muove…": il cursore su un
livello suo. Build: il gruppo `focus` coi suoi controlli, la riga di `search-most`, le foto nuove del gruppo `library`, i
tempi. Tappa 2: lo `Sheet` ha `away`, dov'è ogni cosa lo dice `Focus.kt`, il dito che aspetta, il nodo in cima;
`focus-moves`.

## Come lavorare

Commit piccoli, uno per modifica logica, col numero della voce (V4, E19, E37) dove c'è, e push quando compila. Un ordine
in cui a ogni passo tutto funziona ancora, e l'aspetto viene per ultimo: se la seconda passata entra in `main` mentre
lavori, la incontri una volta sola.

Tappa 1:
1. Le corse di riferimento ("Da verificare", 1 e 2).
2. Lo `Sheet` (`focus`, `asked`, `stir`, la porta, al suo posto, il dito lasciato al suo posto) coi suoi test; `Library`
   legge `sheet.focus` al posto di `looking`. Non cambia niente da vedere: il gruppo `search` deve essere verde.
3. La griglia non piazzata nel focus, "Più usate" fuori dalla griglia, il velo; `search-most`.
4. Chiudere e tastiera: `Focus.kt` coi suoi test, il tocco sul velo, la guardia, Indietro, Vai, la tenuta premuta, il
   ritorno da un permesso.
5. Unisci `origin/main` ("Da verificare", 3). I risultati: le app sopra, il riquadro solo, le righe e i segni di E19:
   foto.
6. Il campo: i segni in coda, il tondo che se ne va, il testo sul suo livello, i testi, le righe dello script.
7. I controlli nuovi, le foto, `CLAUDE.md`. Consegna.

Tappa 2:
8. Il motore (`away`, la riga dal basso per il tocco, `felt`, il dito che aspetta, il cambio di riga) coi suoi test. Qui
   il focus si apre e si chiude già lungo la strada nuova, col campo disegnato ancora come nella tappa 1.
9. `Focus.kt`, la strada, coi suoi test; il vetro che viaggia, la pillola che si nasconde, il campo senza vetro suo, le
   scritte; la Home che scende; il nodo in cima.
10. `focus-moves`, le foto a metà strada, `CLAUDE.md`. Consegna.

Se una scelta di disegno è dubbia scegli la più semplice che resta bella, e scrivila nel resoconto. Chi disegna cosa lo
decidi tu: contano le regole scritte sopra. Se una di queste non regge (il dito sul velo non arriva allo `Sheet`, la regola
di Indietro, lo scambio ai due capi), non girarci intorno con un secondo motore o con uno stato in più nella Home: fermati
alla versione più semplice che funziona e scrivi cosa manca. Un controllo che non passa va capito, non allentato. Se trovi
un difetto fuori dal compito non correggerlo: segnalalo.

Consegna, a ogni tappa: ramo e commit; cosa è cambiato, file per file in una riga; corse di Actions coi loro esiti
(Build, Preview di debug `library`, Preview della release `focus` e `search` con Android 15 e 17, tutta la corsa, e le
corse di riferimento); quali foto guardare, e per ognuna cosa si deve vedere; i numeri di `focus-still` (prima e dopo) e,
nella tappa 2, di `focus-moves`; i tre punti in cui questo compito si scosta da `estetica.md` e l'elenco dei numeri di
aspetto usati; cosa mancava della seconda passata; la sezione "Da provare sul telefono"; i limiti noti; cosa non hai
potuto provare.

## Dopo i due critici: dove si chiude ogni buco

I buchi del critico del movimento sono M1…M14, quelli del critico dell'occhio e dell'uso O1…O17, nell'ordine in cui li
hanno scritti (le voci V… ed E… sono invece quelle di `estetica.md`).

Movimento:
- M1, il dito che dopo una chiusura non prende niente per tutta la strisciata: vero. Il dito aspetta e riceve la Home
  chiusa (motore, tappa 2), due test, punto 5 del telefono (tappa 2); "quasi chiuso è chiuso" non c'è più.
- M2, Indietro a campo vuoto che scatta quando il gesto comincia: vero nei sorgenti. Regola a fronte sulla tastiera vera,
  pura, con test; Vai e la tenuta premuta; `focus-stays` con la 17; punto 2 del telefono (tappa 1).
- M3, il tocco sul velo senza soglia: vero. Rilevatore con `touchSlop`, la fascia, i margini dentro la lista, le
  strisciate a passi e senza pressioni lunghe.
- M4, nessun tetto sui vetri disegnati: `focus-still` e i vetri per fotogramma di `focus-moves`.
- M5, il vetro che viaggia sempre composto e fuori da `Sight`: la prima riga è l'uscita, per lui e per il nodo in cima;
  punto 10 del telefono (tappa 2).
- M6, `search` con Android 17 mai corso: "Da verificare", 1.
- M7, il riquadro che si allunga sotto il dito: la lista resta alta come senza tastiera.
- M8, la Home spostata, il rettangolo della pillola, `away`: foto a 25 dp su una foto; piano più misura; `away` preso da
  chiuso, con un test.
- M9, la riga "most" e il nodo che mostra tutto: `around(APPS_TOP)` nello stesso commit; il nodo mostra solo il campo.
- M10, le righe che crescono durante il viaggio: aspettano; punto 8 del telefono (tappa 1).
- M11, il 94%, l'ombra doppia, `focus` letto componendo: accettato e guardato; una condizione sola; mai componendo.
- M12, le note per i controlli: scritte accanto a `-again-N` e a `focus-away-N`; il ritorno al suo posto; `stir`.
- M13, icone di vetro e nomi dentro il riquadro: le app trovate nel riquadro non ci entrano più (V4): restano sullo
  sfondo, ferme, coi loro nomi da sfondo. Carta tra le foto.
- M14, più svelto sotto il dito che al tocco: punto 2 del telefono (tappa 2).

Occhio e uso:
- O1, i nomi delle app nel riquadro col colore da sfondo: vero, e chiuso alla radice: le app restano fuori dal riquadro
  (V4), sul velo, che è scuro secondo lo sfondo; nel riquadro niente è scritto col colore da sfondo. Quattro foto con una
  foto di tono opposto al tema.
- O2: come M2.
- O3, chiudere butta il testo: il velo ha i due gradini di Indietro; la fascia che non chiude; tirare giù chiude anche
  col testo, scelto e scritto; tutto in `focus-close` e `focus-stays`; punto 3 del telefono (tappa 1), col rimedio.
- O4, il secondo tocco sul velo che apre un'app: la guardia vale da tutte e due le parti; test puro, e `focus-stays`
  se l'emulatore sa mandare due tocchi vicini.
- O5, il campo dell'elenco: la porta resta (era già deciso), le cinque regole sono scritte al punto 8, c'è `focus-list`,
  e una domanda all'utente che non blocca.
- O6, le icone di vetro nel riquadro: scelta l'eccezione, detta al punto 5 e in "Prestazioni": quelle piccole nelle
  righe restano com'è oggi fino a E12, che `estetica.md` mette nella parte 2 (E19: "senza appiattire le icone");
  `apps/AppIcon.kt` non si tocca.
- O7, la X: c'è, e cancella; testo nuovo.
- O8, tutto in cima e la tastiera che non torna: se ne va solo se il campo scende, torna a campo vuoto; punto 4 del
  telefono (tappa 1). "Più usate" restano sotto il campo: non è una domanda per l'utente, si giudica lì, col rimedio
  scritto.
- O9, lo scambio ai due capi: misura a ogni cambio, stessa funzione per le scritte, "Cerca" in linea retta, test.
- O10, il capitolo che non c'era ed E37: adesso c'è, ed è la regola; i tre punti in cui questo compito se ne scosta sono
  in cima, e il menu sopra il focus ha la sua foto.
- O11, "Più usate" che può non esserci: da una in su.
- O12, i due tocchi su "Cerca": in `focus-open`, e al punto 5 del telefono (tappa 1).
- O13, tastiera fisica, meno trasparenza, larghezza, "Rimuovi animazioni": una riga ciascuno, al punto 9.
- O14, TalkBack: etichetta nuova e righe dello script; nessun titolo; `stir`; il cursore di TalkBack al punto 9 del
  telefono (tappa 1: spostarlo da codice non è poco, e non è certo).
- O15, il bordo del riquadro che salta: tre posti soli per quello alto; punto 6 del telefono (tappa 1), coi due rimedi.
- O16, tirare e toccare diversi in volo: cambio di riga al rilascio, due test, punto 6 del telefono (tappa 2).
- O17, la cartella aperta e il dito dal campo: punti 1 e 6, e `focus-close`.

## Obiezioni respinte

Nessuna. Ogni buco "da correggere" è stato riletto sul codice e regge: sono tutti chiusi qui sopra. Dove il rimedio è
diverso da quello proposto: O1 e M13 chiedevano nomi `ink` e icone piene per le app dentro il riquadro, e qui le app nel
riquadro non entrano, come vuole `estetica.md`, uscita definitiva dopo la critica; O6 lasciava scegliere tra un'eccezione
e la tessera piatta, e qui c'è l'eccezione; O5 e O8 chiedevano due domande in più per l'utente, e ne resta una (la porta
dell'elenco); O10 chiedeva che un menu sopra il focus non mettesse la sua ombra, e qui la mette (`TileMenu.kt` non è di
questo compito: c'è la foto); M3 chiedeva che riquadro e "Più usate" consumassero i tocchi sulle parti vuote, e qui lo fa
la fascia, per geometria.

**Dal coordinatore, 25 dicembre, 19:55 UTC.** La corsa intera della release su `feature/focus-try` (51838503721, c3e41437) l'ha fermata
il coordinatore, non è caduta: aveva 21 macchine su 20 mentre escono le ultime prove della 0.5.0. **Non rilanciarla stasera**: la tappa 1
si unisce dopo la 0.5.0, e allora la corsa intera va comunque rifatta sul codice unito. Chi corregge consegna con quello che ha: la
Build, la corsa di debug (51838501534) e i gruppi già verdi delle corse prima (51835460362, 51835462354); se un gruppo solo serve
davvero a dire che una correzione è giusta, uno alla volta dopo le 21:15 UTC.

**Dal coordinatore, 25 dicembre, 20:45 UTC: come si unisce la tappa 1 a `main`, dopo la 0.5.0.** `feature/focus` (c3e41437) è nata prima
del vetro nuovo, della Home girata e dei segni nuovi. I file in conflitto sono otto: `CLAUDE.md`, `.github/preview.sh`,
`.github/preview.yml` (in `workflows/`), `.github/preview-release.py`, `search/Marks.kt`, `search/Pages.kt`, `search/Results.kt`,
`ui/Glyphs.kt`.

- `ui/Glyphs.kt`: restano `Folder`, `Split`, `Remove`, `besideWords` e `WordGlyph` di `main`, e si aggiunge `Files` di questo ramo (lo usa
  `Mark.Folder`).
- `search/Marks.kt`: gli import di tutti e due; `ToFetch` com'è qui (la lettera e basta, senza distintivo). `Mark.Fetch` se ne va se non lo
  usa più nessuno.
- `search/Pages.kt`: gli import di tutti e due, e `OverHome { }` attorno a `SearchPages` resta.
- `search/Results.kt`: il fondo delle righe è quello di questo ramo (il colore del testo, 0,14 sotto il dito e `BEST` 0,1 per la prima), con
  `ask` che manda via la tastiera, `Type.Section`, e il dettaglio della riga segnata allo 0,86. Dopo, `Theme.marked` e `softMarked`
  non li usa più nessuno: via, e `PlaneTest` va adattato.
- `home/Stage.kt` in `main` dà già `OnHome` all'elenco: campo, riquadro e velo della ricerca prendono l'inchiostro della Home. Dove un tema
  chiaro sta sopra una foto scura **non deve arrivare nessun foglio bianco**: è la prima cosa da guardare, con `turned-*-found` e
  `turned-*-list` del debug (`look`) e con `published-photo-found.png` della release.
- Campo e riquadro dei risultati sono fatti della stessa cosa: lo stesso vetro o lo stesso piano, uno accanto all'altro. Lo guarda
  `estetica` dopo l'unione, coi punti 1 e 10 di "Dopo la 0.5.0" di `estetica.md`.
- `recorded`, in `preview-release.py`, apre Misure con `tap("Misure")`: in `main` quella riga è in fondo ad "Altro".
- La correzione di `focus-stays` va anche in `feature/search-sources`, che ha lo stesso controllo.
- Il README torna a dire della ricerca a tutto schermo: si annulla f1865645, con la versione che la porta.
- `docs/releases/v0.6.0.md` si scrive in quel ramo.

Prove sul codice unito: `focus search` con Android 15 e 17, `library` e `look` del debug, poi una corsa intera della release. Con
Android 17 `focus-keyboards` non è mai arrivato in fondo: se resta `not seen` si dice perché.

**Dal coordinatore, 25 dicembre, 22:10 UTC, dopo aver letto tutto il ramo unito (32af23f0) e guardato i fogli.** I tre scostamenti da
`estetica.md` sono giusti e restano: il campo alto come gli altri campi dell'app (46 dp), il velo che dipende dallo sfondo e non dal
tema, le app trovate ferme sopra il riquadro in due righe al più, senza «Mostra altri». Restano anche `Theme.marked` e `softMarked`
com'è adesso (poi cambiato: vedi A4, in fondo). Chi corregge non tocca il `README.md`: unendo in `main` si tiene quello di `main`, e le righe del ramo (f62af8e8) tornano
con la 0.6.0. Nella corsa intera i gruppi `published` partono dalla versione pubblicata in quel momento: se intanto è uscita la 0.5.0,
va bene così.

**Dal coordinatore, 25 dicembre, 22:24 UTC: per chi fa la tappa 2 (il viaggio), dopo l'unione col codice della 0.5.0.** Si comincia da
`origin/main` quando `feature/focus-next` c'è dentro; ramo `feature/focus-travel`, gemelli `-try` e `-17`. «Tappa 2: il viaggio», «Prove» e
«Solo sul telefono» qui sopra valgono, tranne dove il codice intanto è cambiato (riletto su 32af23f0):

- **I due capi non sono più dello stesso vetro.** «Cerca» è `Pane.Pill` alto 34 dp e raggio 17, col vetro della Home com'è; il campo è
  `readable(Pane.Pill)`, che copre almeno quanto `Theme.reads`, sfoca tutto e non spinge i colori. Quindi il vetro che viaggia va anche
  dall'uno all'altro: è quello che fa già il pannello di una cartella con `Pane.towards` (privata, in fondo a `home/OpenFolder.kt`).
  Quella funzione si sposta accanto a `Pane`, in `glass/`, e la usano tutti e due: è il solo ritocco a `OpenFolder.kt` e a `glass/`, un
  commit suo, e `folder-moves` deve dire gli stessi numeri di prima. Ai due capi il vetro che viaggia è identico, punto per punto, a
  quello fermo che sostituisce: lo si guarda in una foto e lo dice un test (a 0 il `Pane` della pillola, a 1 quello del campo).
- **La tinta e l'inchiostro sono della Home** (`OnHome { }`, che `Stage` dà già a Home ed elenco): anche il terzo figlio di `Stage` sta lì
  dentro. Su una Home girata (Chiaro sopra una foto scura, il telefono dell'utente) i due capi coprono uguale e si muove solo la forma: è
  la prima foto da guardare.
- **Il campo non è alto 46 dp e basta**: cresce con le lettere del telefono, e il raggio è metà della sua altezza (`Library` la misura già,
  `field`). La pillola ha `WordGlyph` da 16 dp, che cresce anche lui.
- **Il buco noto da chiudere**: tirando di nuovo giù la Home entro circa 350 ms dalla chiusura la ricerca arriva senza tastiera. È il dito che
  aspetta, descritto nel motore: il controllo lo prova, due volte di fila.
- Quanto è scura la Home dietro la ricerca non è più un numero di `Motion` (`VEIL` e `VEIL_LIGHT` non ci sono più): lo dice `darkBehind` in
  `glass/Cover.kt` (8% su uno sfondo chiaro; su uno scuro 34%, o 12% dove il velo della Home toglie quasi un quarto della luce che ha metà della foto,
  `Backdrop.half`: non quanto copre). Il viaggio lo porta da 0 a
  quello, qualunque sia. `FIELD_THERE`, `Sheet.pulled` e i pezzi di `fieldComes` e di `UnderField` per `From.Above` se ne vanno come scritto;
  `strayTouches`, `twice`, `untaken`, `KeyboardGone` ed `Extent` restano.
- **Altri rami toccano gli stessi file**: `feature/undo` ha la barra della Home in modifica (`EditBar`, in `HomeScreen.kt`) e
  `feature/dark-veil` ha `Theme.home`, `Theme.veils` (diventa un `Veil?`) e `veilOver`. In `HomeScreen.kt` si tocca solo `SearchPill` e
  quello che serve attorno a lei; in `ui/Theme.kt` niente.
- Una sfumatura ha al più tre colori, o l'emulatore muore. Il `README.md` non si tocca. In `docs/releases/v0.6.0.md` la riga della
  ricerca dice già che ha lo schermo per sé: si allunga di mezza frase, in tutte e due le lingue, e non se ne aggiunge un'altra.
- Con «Rimuovi animazioni» di Android non c'è nessun viaggio: il campo è al suo posto al primo fotogramma. Un controllo lo guarda.

**Dal coordinatore, 25 dicembre, 22:25 UTC: dopo il direttore artistico, per chi corregge `feature/focus-next`.** Ho guardato le sue prove a
mano (`scratchpad/art-focus/out/`): A1–A7 si correggono come dice lui. Le scelte:
- **A1**: se il telefono ha trovato qualcosa di suo c'è una sola app da scaricare, poi «Mostra altri»; tre righe solo quando non c'è altro. Quello
  che uno ha viene prima di quello che potrebbe installare.
- Insieme ad A1 e A5, perché è la stessa intestazione: **il titolo «Sul web» se ne va** (sotto c'è una riga sola, che lo dice già), e sopra il
  gruppo che segue «Mostra altri» ci sono 8 dp invece di 20. Se nello script costa troppo, resta alla tappa 2, e lo si scrive.
- **A2**: prima la foto che manca (Chiaro sopra il tramonto, aperta da «Cerca», con qualcosa di scritto e col menu di un'app), poi la regola:
  8% su uno sfondo chiaro; su uno scuro 34%, o 12% dove il vetro della Home copre dal 40% in su (poi, in 9377c123: dove toglie quasi un quarto
  della luce di metà della foto, perché una lampada nella notte vuole un velo spesso sopra una foto quasi nera). `Theme.veils` in `feature/dark-veil` diventa un
  `Veil?`: chi unisce legge `cover`.
- **A3**: l'icona dell'app Impostazioni del telefono, piatta, e un ingranaggio nostro dove non c'è.
- **A4**: il velo della riga in evidenza è il 6% dove il fondo è chiaro e il 10% dove è scuro, e cambia per questo quello che era scritto qui alle
  22:10. Il segno di quella riga è senza tessera.
- **A7**: a 200% il campo può dire «Cerca»: nelle foto coi caratteri grandi, e solo lì, lo script non deve prendere il campo per il tasto.

**E per la tappa 2 (il viaggio)**, dalle cose che ha lasciato per dopo, perché stanno negli stessi file:
- **campo e riquadro larghi quanto il dock**: oggi sono 5 dp più stretti per lato (E2). Il viaggio arriva già alla larghezza giusta;
- **in fondo al campo un segno alla volta**: a campo vuoto le opzioni, mentre si scrive solo la X, nello stesso punto. Chi con qualcosa di scritto
  vuole le opzioni svuota il campo. I controlli che oggi aprono la pagina «Ricerca» coi risultati davanti la aprono a campo vuoto, o da Aspetto;
- un grigio solo per quello che sta sul vetro: `Theme.hint` anche per le tessere dei segni (`search/Marks.kt`, `search/Results.kt`);
- il menu di un file o di un contatto trovato: allineato al riquadro, e la riga tenuta resta accesa;
- non si fanno: una riga sola per le due proposte (se ne vanno appena uno risponde) e un altro ordine tra «Da scaricare» e «Sul web» (si guarda sul
  telefono se cambiano posto).

**Dal coordinatore, 26 dicembre, 03:12 UTC: per chi corregge la tappa 2 (`feature/focus-travel`, 9f26bf8a).** Ho riletto tutto il codice, guardato i
dieci fogli e controllato le corse: il viaggio è quello chiesto, e da parte mia non c'è niente da cambiare in come si muove. Le scelte:

- **Restano**: il campo che, tirato giù, ne chiede 100 dp per chiudersi; il dito che arriva mentre la ricerca torna e aspetta la Home ferma; «Cerca»
  premuta al 94% che riparte dalla misura intera (cresce nello stesso verso del viaggio: se si vede lo dice il telefono); 200 dp di `SearchWay`; il
  fondo dell'app in evidenza 6 dp dentro il riquadro, in fila con quello di una riga. Sono tutti numeri che si cambiano in un punto solo, dopo il
  telefono dell'utente.
- **Un controllo mai visto cadere non si sa se guarda.** `focus-early` è caduto sull'app di prima. `focus-moves`, `focus-unmoved` e `focus-closed` no:
  una corsa sola su un ramo di prova (`try/travel-mutant`, gruppo `focus-seen`), con dentro un difetto per ognuno, che nessuno dei tre può
  scambiare per quello di un altro. Se uno non cade si corregge il controllo.
- **`among` e `seen` di `gather`**, che nessuno raggiunge più: non qui. `feature/search-house` riscrive proprio quella parte; si tolgono quando i due
  sono insieme in `main` (è in `release-0.6.md`).
- **Con gli altri rami**: chi trova già in `main` `feature/dark-veil`, o le cose piccole, ci si unisce e risolve lui, come è scritto nella consegna: in
  `TileMenu.kt` vince la `MenuCard` di `feature/undo`, con `from` in tutte e due le versioni; in `OpenFolder.kt` sono solo import; in `Results.kt` il
  blocco è quello di Casa, con `lit` al posto di `pressed`.

**Dal coordinatore, 26 dicembre, 03:35 UTC: dopo il direttore artistico, sempre per chi corregge la tappa 2.** Ha guardato la strada un passo alla
volta, in su e in giù, in cinque temi, al 200% e da destra a sinistra: ai due capi è identica al fermo, e niente blocca. Ho visto i suoi confronti
(`/tmp/claude-0/s/152947695241/scratchpad/art-travel/out/`: `swap.png`, `word-zoom.png`, `home-square.png`, `held-zoom.png`); le quattro voci si fanno
tutte, come le propone.

- **A1, la parola che si spegne e si riaccende**: è la più importante, succede a ogni apertura e a ogni chiusura. Prima si riempie la scritta che
  arriva, poi sbiadisce quella che va, e «app e altro» comincia quando c'è posto (in `swap.png` la colonna di destra). Per la stessa parola e la stessa
  lente, con `t` = `(turned − 0,3) / 0,7` tenuto tra 0 e 1: chi arriva `min(1, 2t)`, chi va `min(1, 2 − 2t)`. La lente ha una misura sua, da 16 a 19 dp,
  e non quella delle lettere; la parola del tasto si stringe dell'1% mentre gira. Nel test non è più la somma a fare 1, ma il più grande dei due.
  Al 200% la lente non si vede più doppia: una foto.
- **A2, il segno in fondo al campo tagliato a metà dal bordo**: ha un livello suo come la lente, sta appeso alla fine del vetro e arriva sbiadendo,
  intero, da 0,55 a 0,85 della strada; al contrario dove si legge da destra. `cutTo` resta per le parole.
- **A3, una riga accesa è una sola**: quella del tasto Vai e quella tenuta dal menu hanno lo stesso disegno, senza il filo sopra e sotto e senza la
  tessera del segno. La regola è una, e chi unisce Casa la dà anche alle sue righe.
- **A4, la Home che se ne va**: solo per la ricerca la sua opacità è al quadrato. L'elenco resta com'è. Si guardano `focus-moves` e i conti di
  `focus-still`: niente lavoro in più.
- **La molla, solo per la ricerca: 1 e 300** al posto di 0,9 e 320 (quella resta per l'elenco e per il pannello di chi chiede). Il campo si ferma al suo
  posto e non lo passa mai, quindi il rimbalzo della molla lì si vede solo come una fermata secca: con 1 arriva piano. Un nome suo in `ui/Motion.kt`.
  `SearchWay` e la curva della larghezza non si toccano: li dice il telefono (240 dp se il tasto scappa; mai meno di 200).
- Le altre cose che lascia per dopo restano per dopo: si scrivono in `estetica.md`, in un gruppo suo, con le foto che le mostrano.
- Una sola corsa di foto prima e una dopo, con gli stessi passi; e le stesse prove della consegna sull'ultimo commit.

**Dal coordinatore, 26 dicembre, 04:40 UTC: dopo il revisore, sempre per chi corregge la tappa 2.** In più di 1.500 sequenze a caso sulle schermate vere e
420.000 sul motore non l'ha bloccata, e niente ferma il ramo. Si fanno tutte e tre le sue voci, con queste scelte:

- **La molla 1/300 solo per aprire**; per tornare resta `Motion.Settle` (0,9 e 320). Vale più di quello che è scritto qui sopra: usata nei due versi il
  ritorno passerebbe da 350 a 583 ms, e un gesto svelto subito dopo aver chiuso non porterebbe niente per il doppio del tempo. In `home/Sheet.kt` la molla
  dipende da dove si va, e lo dice un test. Con 1 anche l'arrivo ha una coda: si guarda che niente la aspetti (la tastiera, un tocco sui risultati, un dito
  che chiude). Se qualcosa la aspetta, è arrivata quando manca meno di 1 dp.
- **R1**: il limite di `focus-moves` si sceglie sui conti delle corse nuove, dopo A1-A4 e la molla: sopra il più alto di quelle sane, e sotto quello che
  darebbe un vetro solo in più a ogni passo, con Android 15 e con la 17 (adesso sarebbe 0,85). Il commento dice quei numeri. Su `try/travel-mutant` il
  difetto per `focus-moves` è un vetro solo in più a ogni passo (per esempio il dock ridisegnato), non tutta la Home.
- **R2**: la frase in `CLAUDE.md` e il commento dicono com'è: aperta con un tocco, per una decina di fotogrammi i vetri sono due, quello che viaggia e il
  tasto che torna alla sua misura, già invisibile. Il codice resta. **R3**: `[showsFront]`.
- Dopo le correzioni si rifanno le sue prove, che sono in `/tmp/claude-0/s/152947695241/scratchpad/review/ft-work/`: un «Cerca» solo in ogni fotogramma, zero
  ricomposizioni sotto il dito.

**Come si unisce la tappa 2 agli altri rami** (provato con `git merge-tree`, 26 dicembre, 04:45 UTC). Con `main`, «Gli occhi» e «Le icone» quasi niente; il
resto lo fa chi arriva per secondo:

- **`feature/undo`, o `feature/small-things` che lo porta.** `home/Library.kt`: resta `UnderField(sheet, travel, …)`, e il campo dietro cui sale l'elenco lo dice
  il viaggio: `AllApps(sheet, apps, grid, iconSize, cols, hands, travel::end)`, e così `field` in `ListedApp`. `home/OpenFolder.kt`: solo gli import, resta
  `myGlass` e vanno via `GlassLook` e `hexToArgb`. `home/TileMenu.kt`: vince il `MenuCard` di `undo`, con in più `from: Int? = null` nelle due versioni: dove
  un menu non è di qualcosa della Home (`around` nullo) e `from` c'è, comincia lì, o a `screen.width - wide - from` dove si legge da destra.
- **`feature/search-house`**: `CLAUDE.md`, e in `search/Results.kt` il blocco della casa con `lit` al posto di `pressed`. Le righe della casa prendono la
  regola unica della riga accesa (A3).
- **`feature/search-messages`**: `search/Results.kt`, lo stesso `lit`. Lo stato dell'elenco di quello che si trova ora è di `SearchResults`: il parametro
  `kept` e il `found` di `Library.kt` se ne vanno. Nei suoi controlli la pagina «Ricerca» si apre con `where_to_look()`, perché con qualcosa di scritto il segno
  in fondo al campo non c'è.

**Da provare sul telefono, tappa 2** (dalla consegna; tra parentesi il numero che la cambia, per chi sviluppa):
1. «Cerca» toccata più volte: il tasto si vede salire, o sembra una fila di tasti fermi? (`Motion.Settle`: fino a 41 dp per fotogramma a 120
   Hz; adesso ha una molla sua, 1/300, che ne fa 37; con 1/260 ne farebbe 34.)
2. La Home tirata giù piano: il tasto sale mentre il dito scende, tre volte e mezzo più svelto. Piace, o scappa? (`Motion.SearchWay`, 200 dp;
   con 260 sarebbe 2,7 volte.)
3. Il momento in cui si alza il dito da «Cerca»: si vede un saltino? (Il 94% di `press`, circa 3 dp per lato.)
4. Tastiera e campo arrivano insieme? (`Sheet.typing`, quando la si chiede.)
5. Chiusa la ricerca e tirato subito su: l'elenco al primo colpo; tirato subito giù: la ricerca con la tastiera. Un colpo finito entro un terzo
   di secondo dalla chiusura non porta niente: capita? (L'attesa in `Sheet.take`.)
6. Tirata giù, lasciata, e ripreso il campo mentre sale: resta sotto il dito?
7. Chiusa tirando giù il campo: basta un gesto corto? (100 dp, metà di `SearchWay`; per un colpo svelto `Motion.Flick`.)
8. Chiusa toccando fuori: si vede il campo tornare tasto, o lo copre la tastiera che scende?
9. Sopra la sua foto, mentre la Home scende, dock e widget portano con sé per un attimo il loro pezzo di sfondo: si nota?
10. La pagina Misure: dieci secondi con la Home ferma muovendo il telefono, poi dieci aprendo e chiudendo la ricerca: le due foto.
11. La Home tirata giù due volte di fila, in fretta: la seconda tirata chiude quello che la prima ha aperto. Dà fastidio?
