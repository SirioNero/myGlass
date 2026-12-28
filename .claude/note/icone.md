# Le icone delle app e le loro forme

- Le icone (`apps/IconArt.kt`: ognuna una volta, lontano dal main thread, mai mentre si va sullo schermo) hanno la luce del
  vetro: sul bordo un filo solo, 0,7 dp su un'icona di 64, e un'ombra larga e leggera, metà di quella di un riquadro, uguale
  per le icone a colori, di vetro e per le cartelle piccole (`Theme.small`). Niente lucidi, niente rilievi.
  - Ad Android si chiedono alla densità che serve per quanto sono grandi da disegnare (`densityFor` in `apps/Density.kt`, pura,
    con test): a quella del telefono una vecchia, che è di 48 dp, sarebbe stirata e sfocata. Né alla più fine che c'è:
    rimpicciolita più di due volte un'icona della ricerca o un distintivo escono seghettati.
  - Una adattiva tiene i suoi colori fino al bordo. Una vecchia, un disegno con un contorno suo, è a 0,72 del lato su una
    placca sua (`theme/Plates.kt`, pura, con test): ne ha due del colore del suo disegno (`ownPlates`; il colore lo trova
    `colourOf`), una chiara e una scura, a 0,91 e 0,24 di luce in HSL e lontane da un colore pieno. Nessuna è bianca: su
    una placca bianca un'icona è un timbro bianco, e l'elenco di un tema chiaro un foglio di timbri. Un disegno in nero,
    bianco e grigi, con appena un punto di colore o con tanti colori senza uno che vince, le ha grigie, un passo più chiare
    (`#EDEDED` e `#424242`: un grigio sembra più spento di un colore della stessa luce). Il tema dice solo da quale lato si
    comincia (`Plates.light`): dalla chiara in un tema chiaro, dalla scura in uno scuro, e al contrario su una Home girata
    (`turnedPlates`). Il disegno va sull'altra dove su quella si perde, e dove si perde su tutte e due su quella dove si
    perde meno (`plateOf`). Dalla chiara stacca chi è a 1,5:1 e più scuro di lei, e bastano poche linee, il 6% del
    disegno. Dalla scura chi è a 2:1 e più chiaro di lei (il nero le sta a quasi 2:1, e lì si perde), e ne serve un
    quarto: un blu o un rosso su cui si legge il bianco lì non si perde, ma è spento. Così un disegno nero sta sulla
    chiara anche in un tema scuro, uno bianco sulla scura anche in uno chiaro, e uno giallo, che sulla sua chiara si
    perde, sulla scura dappertutto. Un file di tema fatto per un myGlass di prima può dire ancora `plate`: si legge, e
    conta solo se è chiaro o scuro (`docs/THEMES.md`).
    Cambiato il tema resta com'era finché non è pronta sulla placca nuova, sulla Home e nei widget: non se ne va e torna.
  - Una vecchia che è già una tessera o un disco di un colore solo non ha placca: il suo colore arriva fino al bordo, e il
    disegno è un quinto più grande (`ownTile` in `apps/Ground.kt`, pura, con test); in una forma tonda solo se ci sta intero
    (`largestIn`), o la coda di un animale resterebbe fuori. Non se ha un buco (`noHoles`): un anello, o un disco col
    disegno tagliato fuori, diventerebbe una tessera vuota.
  - Nemmeno una tessera di più colori, sfumata, con una cornice, un'immagine (`fullTile`, lì accanto), o sarebbe una tessera
    nella tessera: riempie la forma, e la riga che ha sul bordo resta fuori (`FULL`). Dove i suoi quattro lati possono
    andare avanti (`FullTile.even`) è un po' più piccola della forma (`FULL_EVEN`), e gli angoli non le tolgono niente. Una
    forma tonda le taglierebbe gli angoli del disegno: lì è più piccola (`FULL_ROUND`), e ogni suo lato, se non ci arriva un
    disegno, va avanti fino al bordo (`goneOn`), anche con due o tre fasce di colore e con gli angoli tondi che ha. Un buco
    piccolo, come la tacca di un biglietto, prende il colore che ha accanto (`closed`).
  - Un disco con l'orlo di un colore solo riempie la forma anche lui (`discOf`, lì accanto; `lay` in `IconArt`): il colore
    va avanti, e la riga e l'ombra che ha attorno no. Uno con l'orlo di tanti colori, come una foto tonda, lo fa solo dove
    la forma è un cerchio. Una figura, un foglio, una pila di fogli (le mancano due angoli opposti), una cornice vuota hanno
    un contorno loro, e stanno sulla placca. Ci sta anche un disco in un anello bianco sottile, al più un ottavo del raggio,
    attorno a un colore lontano più di 60 livelli (`Disc.ringed`), come il quadrante dell'Orologio dell'emulatore: andando
    avanti l'anello diventerebbe una tessera bianca, su una Home scura la cosa più chiara. Dove la forma è un cerchio resta
    un disco. Delle 285 vecchie di F-Droid cambia solo `com.digitalfishfun.openshift`, in meglio in Scuro e in Chiaro; un
    anello nero (`warpclock`, `quoteunquote`) lascia la tessera nera, che in un tema scuro si confonde con lo sfondo e tiene
    il disegno grande.
  - Una tessera o un disco di un colore solo che è bianco (`isWhite` in `apps/WhiteTile.kt`, puro, con test) non riempie la
    forma: l'icona è un timbro. Il suo disegno da solo, nei suoi colori e grande com'era sulla tessera (`drawingAlone`; di
    un disco `drawingOff`, senza la riga e l'ombra del suo orlo), sta sulla sua placca chiara in ogni tema (`onPale` in
    `IconArt`): era fatto per un fondo chiaro. Solo dove il bianco si riconosce lungo il bordo; se del disegno non resta
    niente, l'icona resta com'era. Una tessera di più colori col bordo bianco (`fullTile`) no.
  - Cos'è un'icona, su che placca sta e cosa c'è disegnato si guarda sempre in una grandezza sola (`LOOKED`), o sarebbe una
    tessera sulla Home e una figura nella ricerca. Di 285 vecchie di app di F-Droid (25 dicembre 2026) 76 sono tessere di un
    colore, 60 di più colori, 21 dischi (31 con le icone tonde), e 128 stanno su una placca (109 del colore del disegno, 19
    grigie); delle tessere e dei dischi 22 sono bianchi, e 20 diventano timbri. Con la squircle, in un tema chiaro 6 vanno
    sulla placca scura, in uno scuro 10 sulla chiara. Con le placche loro (26 dicembre 2026) ne cambiano 148, e 4 si leggono
    peggio, tenute così: `felixwiemuth.lincal` e `org.gdroid.gdroid` in un tema scuro, `org.example.rosary` in uno chiaro,
    sul suo grigio, e il timbro di `ro.ciubex.dscautorename`, che perde il contorno del suo foglio. Di quelle
    dell'emulatore l'Orologio è un disco, tessere non ce n'è, e 7 stanno su una placca. Una regola nuova si guarda su
    tutte, prima e dopo, in ogni forma: quasi ognuna ne sistema molte e ne rovina una o due.
  - Di vetro è il disegno solo: lo strato monocromatico, o quello che si stacca dal fondo dell'icona (`cutOut`, con test),
    punto per punto, perché un fondo può essere sfumato. In due livelli, c'è o non c'è, e a 0,30 quello che sta sotto i
    dettagli: in un colore solo una scala di grigi è una macchia. Dove i dettagli sono pochi, meno di un quarto del disegno,
    è il contrario: lui è pieno, e loro sono buchi (`On.few`), come gli occhi di un robot nelle icone che le app fanno di un
    colore solo; non su una tessera, o sarebbe un quadrato bianco. Di una tessera o di un disco vecchi resta il disegno,
    senza il fondo se lo si riconosce lungo il bordo (`onGround`): la tessera è già il vetro.
    Dove di un'icona senza fondo si stacca più del 70% il suo colore più presente è quello del disegno, su una tessera
    sfumata o di tanti colori: il disegno è l'altra parte, o l'icona sarebbe un quadrato bianco vuoto. I dettagli contano
    dal 2%, gli occhi di un robot o una parola su una tessera; sotto il 5% solo se stanno dentro il contorno e insieme
    (`isDrawing`), o sono le briciole di un'icona vecchia. Se quello che si stacca dal fondo è un blocco solo, pieno e di un
    colore, come un foglio con le sue righe, si cercano dentro di lui (`onBlock`). Quello che è largo un punto solo se ne va
    (`settled`), ma non da un'icona piccola, dove lo sono le lancette di un orologio, né dove è più di un ottavo dei
    dettagli (`cleared`): righe scritte su un foglio, una ragnatela. Un disegno che arriva ai bordi, come le colline della
    Galleria, ha con sé il suo fondo: è un quadretto in mezzo al vetro, grande come i disegni delle altre (`pictured`).
    Quello di una tessera vecchia è intero, e basta che non sia più grande di loro (`within`). Nell'emulatore di tutto
    questo si vedono la Galleria, le briciole e il robot di WebView, pieno e col cubo che è un buco: il resto si prova con
    le icone di app vere.
  - Un'app di un altro profilo, come quello di lavoro, ha il segno di Android dovunque sia la sua icona: Home, dock, cartelle,
    elenco, raccolte, A–Z, ricerca, menu. Android lo disegna nel quadrato che gli si dà (`getUserBadgedDrawableForDensity`: per
    il lavoro una valigetta su un disco bianco), dove sta il distintivo di una scorciatoia (`IconShape.badge`, circa 0,3 del
    lato in basso a destra), e `profiled` in `IconArt` lo mette dentro la forma, che lo taglia, col disegno dell'icona spostato
    per lui (`marked`) e un filo attorno; su un'icona che è tutta disegno, come AntennaPod, ne copre un angolo, come in ogni
    Home. `getUserBadgedIcon` lo metteva nell'angolo dell'icona intera: usciva dalle forme
    tonde e, nell'emulatore, anche dalla squircle. Su un'icona di vetro è fatto come il disegno: bianco, col disegno di Android
    che è un buco nel disco (`holed` in `apps/ProfileSign.kt`, pura, con test), e un vuoto attorno. Si disegna con l'icona, una
    volta e lontano dal main thread. Una scorciatoia lì ha già il distintivo della sua app, e il segno no; nemmeno le app
    dello spazio privato nel loro vetro dell'elenco, anche tenute (`elenco.md`). TalkBack dice il nome col profilo, come lo
    dice Android (`getUserBadgedLabel`, in `AppEntry.spoken`: «Aegis lavoro»), e delle app del telefono il nome solo.
- Le forme delle icone sono i valori di `IconShape` (`apps/IconArt.kt`). Il vetro ha un raggio solo per i quattro angoli:
  dove una forma non ne ha uno (`radius` nullo: goccia, esagono) le icone di vetro sono rotonde, e Aspetto lo dice. Chi
  disegna un'icona, o la prepara, anche dentro un widget, la chiede a `Shaped` (`apps/AppIcon.kt`): `Apps` conosce solo
  la prima forma.
- I pallini delle notifiche (`Settings.dots`, spenti di partenza; la scelta è `ui/DotsChoice.kt`, sotto «Nomi delle app») sono
  incastonati: all'icona manca un morso in alto a destra, e il pallino ci sta dentro con un filo di vuoto attorno, dove si vede
  quello che c'è dietro. Misure e posti sono in `apps/Dot.kt` (pura, con `DotTest`): tutto in parti del lato, il centro sulla
  diagonale 0,029 dentro il contorno (quello del vetro per un'icona di vetro); l'esagono dove l'ha disegnato il direttore
  artistico, misurato sui sei angoli prima che si arrotondino (0,011 più dentro del contorno vero). Su una cartella tonda il
  centro sta sul contorno, e con le gocce un po' più fuori (0,139): più dentro il morso taglierebbe la terza iconcina. Il numero
  è alto 0,265 e cresce solo verso sinistra; oltre 99 «99+».
  - Si disegna nell'icona, non è un nodo: è il primo dei suoi modificatori (`Modifier.dot`/`dots` in `apps/Dotted.kt`), e il
    morso si toglie con `clipPath(…, Difference)` da tutto quello che viene dopo, ombra e vetro compresi. Niente shader, niente
    immagini. I conti sono stati letti solo lì, dove si disegna (`DotCounts`: uno per app o scorciatoia sullo schermo, tenuto
    finché c'è), così una notifica ridisegna un'icona e non ricompone niente; chi non ha un pallino non taglia niente, e con la
    scelta spenta non si crea niente. Compare e va in `Motion.STAND`; dove la Home non si vede è già lì.
  - Ce l'ha solo un'icona il cui posto lo chiede (`dot` di `AppIcon`, `dots` di `FolderIcon`): Home, dock, cartelle, elenco,
    A–Z, raccolte, il menu tenuto, e le app trovate dalla ricerca, che sono le icone dell'elenco. Mai le righe della ricerca né i
    disegni dei temi. Il numero, con «Numero», ce l'ha solo un'app grande quanto un'icona: Home, dock, elenco, cartella o raccolta
    aperta. Le icone piccole (raccolte, A–Z) hanno sempre il pallino, e così una cartella chiusa, anche piccola, dove il morso di un
    numero taglierebbe le iconcine (`cartelle.md`). Nella finestra della scheda Icone di Aspetto (`IconsNow`) la seconda e la quarta icona ne hanno uno che dice
    com'è il pallino, e non cosa è arrivato: «3» e «12» col numero, come sulla Home (`Modifier.dot` con `shown`, il primo dei
    modificatori dell'icona). Una scorciatoia conta solo le notifiche col suo id; un sito fissato da un browser niente (`dotOf`): quali app sono browser
    `DotCounts.browsers` lo richiede ad Android, lontano dal main thread, ogni volta che le app cambiano (`Apps.all`), e un browser
    installato dopo l'avvio lo è anche lui. Colore:
    sulla Home l'accento della Home, almeno 2:1 da quanto è chiaro lo sfondo (`standingOut`); nell'elenco quello del tema; le
    cifre in `writingOn`. Mai rosso di regola.
  - TalkBack dice dopo il nome quante notifiche, anche col solo pallino (`dotSaying`, letto dove sono le semantiche; `saysDots`
    le ridà quando i conti cambiano, senza ricomporre).
  - Le notifiche sono quelle della ricerca, con lo stesso accesso, e la scelta lo chiede come il resto dell'app (`dotsLine` e
    `refusedHere` in `ui/DotsLines.kt`, pure, con `DotsLineTest`): senza, sotto «Nessuno» una riga dice prima dove si dà e cosa
    ne fa myGlass (`dots_allow`, le ultime due parole legate da `\u00A0` come in `playing_refused`, perché sull'ultima riga
    non ne resti una sola); «Pallino» o «Numero» aprono la pagina di Android, e finché manca c'è una riga sola, la frase
    dei due widget (`playing_refused`), che si tocca tutta da 48 dp (`finger`) e la riapre. Cosa fare se Android ha detto di no
    da sé (`search_stuck`, con «Apri» per la pagina dell'app) c'è solo dopo un no detto da qui: quella pagina aperta da qui, e
    lasciata senza l'accesso. Non quando Android se lo riprende, né quando una copia porta «Numero». Con l'accesso, una riga al
    più dice che Android ha spento i suoi pallini, o che li segue.

