# I widget di myGlass e quelli delle altre app

- Un widget di myGlass sulla Home sta come dice `stands` (`widget/Stand.kt`, pura, con test), che `home/Stands.kt` chiede
  fuori dal main thread quando cambiano tema, sfondo, un widget o il suo posto, mai mentre si disegna: l'esito è in
  `HomeState.stands`. Mentre si tiene qualcosa in mano, un riquadro o il lato di un widget, tutti restano com'erano, e
  non si calcola niente; sotto una pagina di myGlass si aspetta che chi prova un tema o muove un cursore stia fermo un
  momento (`RESTS`). Finché l'esito
  non c'è (un momento, all'avvio) il widget non si vede: cambierebbe colori e misura sotto gli occhi. L'esito vale per il
  tema e lo sfondo per cui è stato detto (`Scenery`): nel fotogramma in cui ne arrivano altri la lastra resta dov'è e i
  colori sono quelli del tema nuovo, mai quelli di prima (`Standing.on`). Se la Home che arriva ha un velo la lastra è già
  quello, o la sera, quando sopra la stessa foto arriva il tema della notte, sarebbe per un momento un foglio. Il widget
  arriva, e la lastra viene e va, con una dissolvenza (`Motion.STAND`): sulla lastra le parti stanno più dentro, e si
  vedrebbero saltare.
  - Il vetro mette in rilievo una cosa, dove serve: non è la cornice di ogni riquadro. `base.ground` può essere `auto`,
    il vetro solo dove senza non si legge, e lo è in tutti i widget di serie tranne la Torcia, che è un tasto
    (`StockTest`). Lo decide `bare` in `glass/Cover.kt` (pura, con test): sotto quello che ogni parte disegna (di una
    scritta, quanto è larga nel giorno in cui è più lunga, `longest` in `widget/Fill.kt`, e non tutta la sua scatola)
    legge lo sfondo come si vede (`Backdrop.sharp`, un punto ogni 4 px, senza il 2% a ogni capo); una scritta deve
    staccare 4.5:1, 3:1 se è grande (24 dp, o 19 con peso 700, il corpo che esce da `fit`), 3:1 un anello, una barra, una
    forma, un quadrante; foto, icone e vetri interni non contano. Le scritte prendono una sola tinta, quella dei nomi
    delle icone o l'altra delle due; una parte colorata tiene il suo colore dove si legge. Se le parti hanno più colori
    diversi (gli anelli) il colore è quello che le distingue: o si leggono tutte così, o arriva la lastra. Quello che sta
    sopra una forma, una foto o un vetro del widget stesso (`beds`) non chiede niente allo sfondo: tiene il colore del suo
    file, e così la forma che ha sotto, o prenderebbero la stessa tinta tutti e due. Con `none` tiene il suo colore tutto
    quello che ne ha uno, e la tinta che si legge è solo quella del testo (`marks`, da cui passa ogni parte). Se tutto si
    legge il widget è nudo; se no arriva la lastra: il velo della Home, se ce n'è uno, o il vetro del tema, che copre almeno
    quanto quello degli altri widget e quanto `clearOver` dice per le luci di quel riquadro, anche se l'utente ha mosso
    "Trasparenza". Conta solo
    cosa c'è adesso (tema, sfondo, posto), mai cosa aveva prima: la stessa Home è la stessa dopo un tema provato e tolto, e
    dopo un riavvio.
  - Sopra una foto la Home ha una tinta sola, quella dei nomi delle app: un widget è nudo solo se si legge in quella, e se no
    ha la lastra anche dove nell'altra si leggerebbe. Con le due tinte, sopra una foto a mezza luce c'erano un orologio bianco e
    una Batteria scritta in scuro (`laid-home-light.png` del debug). Sullo sfondo del tema com'è disegnato (`Theme.onItsOwn`)
    valgono tutte e due, e così dove la lastra l'ha tolta il menu o non la vuole il file (`none`): lì basta leggere.
  - Dove la Home ha un velo la lastra che arriva è lui, con quelle stesse scritte sopra (`Stand.inked`): comincia da quanto
    copre sotto il dock, e copre di più solo se serve perché ogni parte passi la sua soglia di un decimo (`inked` in
    `glass/Cover.kt`). È una sola per una fila. Ce l'ha anche un widget il cui file vuole il vetro e non dice né di che colore né
    quanto copre (la Torcia, `Base.plain`). Se una parte che deve tenere il suo colore (gli anelli) lì non si legge arriva il
    vetro del tema, per cui quei colori sono disegnati. Non vale per un widget con un colore suo.
  - Due riquadri alti uguale, affiancati nelle stesse righe, non si spaiano (`Spot.beside`): se uno ha bisogno della lastra
    ce l'hanno tutti e due, e copre uguale, e così una fila di tre. Chi l'ha scelta dal menu fa per sé, e agli altri non
    chiede niente.
  - Sulla lastra arrivata le parti si impaginano 16 dp più dentro per lato: lo dice solo `Base.inset`, per chi disegna
    (`WidgetView`), per i tocchi (`Hands.part`, l'editor) e per `inset` in `.github/preview-release.py`.
  - Gli angoli sono quelli del file (`radius`); ma uno che lascia quelli di ogni lastra (30, quello che una base ha quando
    non dice niente) ne ha al più un quarto della sua larghezza, della sola larghezza (`Base.roundIn` in `widget/Stand.kt`,
    pura, con test in `SizeFrameTest`): quella delle sue celle meno 7 dp per lato, che cambia con le colonne e con lo schermo.
    Con la griglia di serie (4 colonne e 6 righe) su uno schermo di 411 dp, come quello della Preview, largo una cella ha 20,
    come la Torcia accanto, che non dice niente nel suo file e la segue anche lei, e come un widget di un'altra app
    (`guestRound`): con 30 il giorno dell'Agenda sembrava una botte; da due celle in su ha 30. Con più colonne ha meno, con 3
    di più: in una cella 15 con 5 colonne, 12 con 6 e 27,8 con 3, e in due celle con 6 ancora 27,8. La copertina di «In
    riproduzione» ha la curva accanto a quella della lastra, 16 dp più dentro: `max(4, angolo − 16)`, 14 da due celle in su e 4
    in una; senza lastra quella di un'icona grande come lei, `min(14, lato·17/60)` (`coverRound` in `widget/PlayingPart.kt`,
    pura, con test; `IconArt.RADIUS`): 14 in una cella di 4×6, 12,8 di 5×7, 9,2 di 6×8. Una curva scelta nell'editor,
    anche 60, resta. Lo leggono tutti quelli che seguono il bordo: la lastra (`round` di `WidgetView`), il filo e l'arco della
    Home in modifica, la cornice delle misure e il buco nel menu (`Tile.roundIn`), il disegno della Home (Aspetto e
    benvenuto), la pagina Widget e l'editor, ognuno con le celle che il widget ha: mai a ogni fotogramma. Nella Preview i
    punti della cornice e gli archi si cercano con la stessa regola (`along` in `.github/preview-release.py`). Nell'editor il
    cursore degli angoli parte da quelli che si vedono, con la larghezza che il widget ha sulla Home (20 su una cella), e quello
    che un dito sceglie resta, anche 30: scelto a mano diventa appena più di 30 (`Base.roundedBy` in `Editor.kt`, con test in
    `EditorTest`), se no sarebbe come non averlo toccato e su una cella tornerebbe a 20.
  - L'accento di un widget della Home è quello del tema, o quello che la Home ha di suo: preso dalla sua foto, se così è
    scelto (`Theme.litBy`, `sfondo-e-velo.md`), o quello di una Home girata (`turnedAccent`). Quello della foto, dove la Home
    non ha un velo, anche sulla lastra del vetro del tema, che lì è il vetro della Home (`lit`): non su un fondo di un colore suo.
  - Le scritte nell'accento restano nell'accento se arrivano tutte a 4.5:1 su quello che hanno dietro (lo sfondo, o il
    corpo del vetro contato come in `clearOver`, sulla copia sfocata), in ogni widget della Home; se una non ci arriva
    sono tutte nel colore del testo. Un widget col fondo di un colore suo (`Asked.coloured`) ne resta fuori: l'accento lì
    l'ha messo chi ha scelto il fondo, e il colore del testo potrebbe leggersi ancora meno.
  - Dal menu del riquadro la lastra si toglie e si mette (`Tile.panel`, come `Guest.panel`: da sola, sì, no; la scelta
    uguale a quello che la Home fa da sola torna "da sola"), tranne su un fondo `colour`. Senza lastra le scritte hanno
    la tinta che lì si legge. Uno sfondo scelto dopo nell'editor conta più della scelta del menu, che torna "da sola"
    (`HomeLayout.replace`), e così un ritocco al vetro che il menu aveva tolto.
  - Nell'editor un `auto` è sempre nudo, nella tinta che lì si legge. Sopra una foto a mezza luce può non essere quella che avrà
    sulla Home, dove sotto gli arriva il velo: nella tinta dei nomi, senza velo, chi lo sta facendo non lo leggerebbe. La parte
    scelta è nel colore che le si sta scegliendo, anche se non si legge. Nella pagina Widget è come sulla Home in quel punto
    dello schermo. Un'icona di vetro e un vetro interno (`pane`) in un widget che ha una lastra sono piatti (`Base.tileOn` in
    `widget/WidgetView.kt`).
- I widget di serie che la versione pubblicata aveva diversi restano nell'APK come dati (`assets/widgets/before/`, presi
  dal tag della Release): una Home che ne ha una copia mai modificata prende il widget di adesso di quel file (`renewed` in
  `widget/Stock.kt`, pura, con test); posto, celle e scelta della lastra restano, una copia modificata non si tocca.
  L'interruttore è uno, `RENEWS` lì: con `false` succede solo quando "Togli il vetro" cade su una di quelle copie. `before/`
  ne tiene ogni età: la prima col nome del suo file, quelle dopo col nome e la versione che le aveva (`3-date.0.7.0.json`,
  `3-date.0.8.0.json`, `5-month.0.8.0.json`; la Torcia della 0.8.0, che diceva 20 nel file, è la prima, `9-torch.json`). Di
  quale file di adesso è ognuna lo dice `keptOf`, a `MyGlass.renewed` e a `StockTest`, che legge le cartelle vere, una Home
  salvata dalla 0.7.0 e una fatta coi widget della 0.8.0. Un widget di serie che cambia ancora dopo un'altra Release lascia lì
  così quella di mezzo.
- «Oggi» e «Mese» sono una parte sola, `date` (`measure` `day` o `month`), che si impagina da sé sulle righe dell'«Agenda»:
  `widget/DayLayout.kt` (pura, con test, `DayLayoutTest`, che misura i caratteri veri con java.awt) dice dove sta ogni cosa, in
  dp; `DayPart.kt` la disegna, nel box e con le lettere di `Base.agenda` (16 dp dentro una lastra, 8 senza e lettere ×215/183).
  I widget di serie (`3-date.json`, `5-month.json`) sono quella parte e basta; quelli della 0.8.0, scritte in riquadri che a
  una cella o in 6×8 erano alte 5–7 dp, si rinnovano (sopra).
  - Oggi: il nome in cima, con la base a 10,5 dp come oggi dell'«Agenda» (da nudo 2,1 dp sotto la cima della copertina accanto,
    su lastra 1,8), intero a 12 dp o corto («MER»), e su una cella sola corto fino a 11 (`LABEL_LEAST`); il numero sotto, Display
    300, grande quanto ci sta (al più 92, e largo al più la parte/1,1: 108 da nudo a 2×2, 92 su lastra), un ventesimo più a
    sinistra come nell'«Agenda»; sotto «settembre 2026», o «settembre», dove il numero tiene almeno due terzi di quello che
    avrebbe senza (`KEEPS`): su una lastra, e nella finestra della pagina Widget, in fondo, sulla base dell'ultima riga di «In
    riproduzione» (3,6 dal fondo), dove il riquadro si vede; senza lastra subito sotto il numero, con la cima delle maiuscole a
    16·l dp dalle cifre come il nome sopra (`DayLayout.paned`, deciso da `Base.day`), o in fondo dove questo sta più su (dove il
    mese già stringe il numero). In fondo, lì dove nessun bordo dice che il widget finisce, il mese stava 71,6 dp sotto il numero
    e 26,3 sopra le icone della fila dopo, e sembrava il loro nome. Dove il nome non ci sta, o il
    numero verrebbe sotto 24 (`NAMED`), il numero è solo, in cima (`Alone`). Sotto 100 dp di altezza (`Strip`) il numero è a
    sinistra, al più 44, col nome accanto in alto e il mese sulla sua base, se ci stanno interi e fra le due basi c'è una riga.
  - Mese: da 100 dp di altezza il nome del mese in cima, le iniziali dei giorni (base a 31) e le settimane, con le cifre al più
    13,5 e quanto lasciano un settimo della larghezza (/1,65) e una settimana (·0,68), oggi su un disco nell'accento con le
    cifre in `onAccent` (`Grid`); più basso la settimana di oggi, col nome sopra dove ci sta (`Week`). Le cifre seguono le
    settimane del mese, la forma no: si decide su sei, e non cambia da un mese all'altro. Dove le cifre non arrivano a 10 dp
    (`DIGITS_LEAST`) è Oggi, col nome del mese sopra e l'anno sotto («SET 23 2026»).
  - Un nome ha il posto del più lungo del suo tipo nella lingua e nell'anno (`DayNames`, misurati una volta per lingua e anno da
    `dayNames`, MERCOLEDÌ e WEDNESDAY): la forma è la stessa ogni giorno, cambia solo con la misura, e a mezzanotte non salta.
  - TalkBack dice la data intera (`DayWords.spoken`, lo `stateDescription` di `WidgetView`), anche dove si vede solo il numero;
    mentre la cornice della Home dice la misura conta quella (`HomeScreen`).
  - Segni: quello della parte, per quello che è nel colore del testo, e uno dopo quelli di «In riproduzione» e dell'«Agenda» per
    il nome, nel colore della parte (`DAY_MARKS`, `dayLabel`). `home/Stands.kt` guarda lo sfondo dove possono stare, nudi e sulla
    lastra (`grounds`, coi nomi più lunghi), e la scheda di un tema li prende da lì (`FirstHome`, `pagine.md`).
  - Nell'editor è «Data», con «Giorno» e «Mese» per scegliere cosa mostra. Una versione prima della 0.9.0 che trova la parte in
    `settings.json` la lascia e tiene il resto.
- «In riproduzione» è una parte sola, `playing`, che si impagina da sé come un mese (`playing/`; il widget di serie è
  `10-playing.json`). `Playing.kt` (pura, con test) dice quale app si mostra, cosa fa un tocco e quali tasti rispondono;
  `PlayingLayout.kt` (pura, con test) dove sta ogni cosa, in dp; `Players.kt` è il solo che parla con Android; `Sight.kt` è quello
  che un widget mostra adesso, `Drawing.kt` lo disegna, `Allow.kt` chiede il permesso.
  - **Titolo, artista, copertina e nome dell'app non vanno nel log, su disco, in una copia né a un'altra app.** Nel log c'è solo il
    tipo dell'errore. L'app aperta da lì non si conta tra quelle aperte di più, e non si scrive quale (`quiet` in `Apps.launch`).
    L'indirizzo che un'app dà per una copertina non si apre mai: è rete, o un file suo. Si leggono solo le immagini che sono nella
    sessione. Un'app può dare un titolo di diecimila lettere, una copertina enorme o una classe che solo lei ha: si legge su un
    filo a parte e ogni cosa ha il suo riparo (`read`), così manca quella e basta. Lo guardano `PlayingTest` nei sorgenti, e
    `playing-spoiled` e `playing-quiet` nella Preview.
  - **Sta fermo finché non cambia quello che si vede.** `Playing` ha solo quello: a che punto è la canzone, che molte app dicono ogni
    secondo, non c'è, e due uguali sono lo stesso stato. Una canzone nuova ricompone solo `Sight.Follow`, che non disegna niente; le
    dissolvenze si leggono dove si disegna (`Turning.turn`). Un widget con quella parte sola non segue l'ora. Si ascolta finché
    qualcuno guarda `Players.now`: con la Home fuori vista myGlass si stacca da tutto (`playing-still`).
  - Di copertine se ne tiene una, quadrata, grande quanto il posto più grande in cui si vede e al più 512 px (`coverSide`, `held`).
    Resta mentre la Home non si vede, o al ritorno lampeggerebbe. Se ne va, con titolo e artista, quando nessuno la guarda e sulla
    Home non c'è più un widget che la mostra, né uno che «Annulla» può rimettere (`letGo`; `Seen.shows` in `home/Undo.kt`, puro,
    con test): un widget tolto mentre la Home è in modifica torna com'era, senza riempirsi un momento dopo. La Home la segue da
    `MyGlass.home`, che si legge e basta: in `playing/` lo store non si nomina (`PlayingTest`), come nei file di «Agenda». La
    pagina Widget e l'editor, con la loro canzone inventata, non la tengono.
    Molte app dicono prima il titolo e poi la copertina: per sette
    decimi di secondo (`COVER_WAITS`; `awaiting` in `Playing.kt`, pura) una canzone senza la sua sta dove starebbe con lei, con quella
    di prima se l'app è la stessa e se no con l'icona, o le scritte si sposterebbero quando arriva. Non dopo una canzone della
    stessa app che non ne aveva: con un'app che non ne dà mai andrebbero e verrebbero a ogni canzone, e a ogni ritorno sulla Home.
  - Android dice cosa suona solo a chi ha l'accesso alle notifiche. È lo stesso della ricerca, e lì c'è perché questo widget non ne
    legge nessuna (`ricerca-messaggi.md`). Si chiede quando un widget così arriva sulla Home, dalla pagina Widget o dall'editor, e
    a un tocco quando manca (`HomeState.allowing`); mai da soli, e mai all'avvio. Dall'editor solo se la parte arriva con lui: un
    widget nuovo, o uno che prima non l'aveva (`brings`, con test in `EditorTest`, contro il widget com'era quando l'editor si è
    aperto); chi ha detto «Non ora» non se lo sente chiedere di nuovo a ogni salvataggio. Che manchi si dice prima di «Niente in
    riproduzione» (`quiet`): a chi non può saperlo Android risponde che non c'è nessuno, e lo si guarda di nuovo anche quando il
    widget dice quanto è grande la copertina. Senza, un tocco non avrebbe niente da chiedere.
  - Quando niente suona dice quale app è stata l'ultima (`getMediaKeyEventSessionPackageName`), e il suo tasto la fa ripartire come
    quello delle cuffie (`dispatchMediaKeyEvent`): nessuno dei due vuole un permesso in più. Se Android quell'app non la
    dice ci sono la nota e nessun tasto. Mette suono: lo fa solo un dito su quel tasto.
  - Una copertina riempie il suo contorno (`Filled` in `Drawing.kt`), come le anteprime dei widget qui sotto: ritagliata, fino a 85 dp
    di lato nell'emulatore aveva gli angoli a scalini. Pennello e contorno nascono una volta per copertina e per misura, non a ogni
    fotogramma, o si rifarebbero di continuo mentre una si scioglie nell'altra e mentre un tasto cede.
  - Una canzone ha le tre forme del disegno, più la copertina sola dove non c'è posto per altro (`Form.Cover`): in cima, sulla riga
    dove cominciano i vicini, e in mezzo di traverso; dove sotto ha posto quanto una forma alta (74 dp, `UNDER`), cioè larga una
    cella e alta due o tre, sotto c'è il tasto che suona, col centro 15 dp sopra il fondo come la fila della forma grande. Senza
    una canzone una copertina non c'è, e accanto al suo posto vuoto le scritte sarebbero lontane dall'icona: dove non è una striscia si impagina come la forma alta,
    icona in un angolo, tasto nell'altro, scritte in basso. Una canzone senza copertina (`Keys.Bare`) tiene la sua forma: nella larga
    le scritte cominciano accanto all'icona e arrivano in fondo, alle stesse altezze e sopra gli stessi tasti, nell'alta il tasto è a
    metà dell'icona, e la striscia, la grande e la copertina sola non cambiano. Quello che lì non cambia posto non si scioglie in se
    stesso (`Words.same`, `Lit.same`): a metà si vedrebbe meno.
  - Un testo che va intero su più righe si rifà con righe uguali (`evenly` in `Drawing.kt`, `LineBreak.Heading`), e lo si tiene
    se ha le stesse righe e resta intero: «Una luce accesa fino a / tardi» lasciava una parola da sola. Lo stesso nell'«Agenda»
    (`Pen.laid`). Il misuratore li tiene tutti e due: si fa quando il testo cambia, non a ogni fotogramma.
  - Cosa fare dove Android non lo permette c'è intero o non c'è (`Words.whole`), come nell'«Agenda»: tagliato perdeva proprio quello
    («…tocca per chied…» con le lettere grandi). In una forma alta, dove sotto la nota non ci sta, prende anche il posto della nota,
    che allora non si disegna (`Written.noted`); dove non ci sta nemmeno così resta il titolo, e TalkBack la dice. In una striscia la
    nota è accanto: tutta la frase o niente. Lo sfondo guardato per le scritte senza una canzone (`grounds`) arriva fin lì.
  - Il margine se lo tiene lei (`Base.playing` in `PlayingPart.kt`): 16 dp dentro una lastra, 8 dentro il riquadro dove non ce n'è, in
    riga con le icone. Una lastra che arriva da sola sposta già le parti (`Base.inset`), un vetro che è del widget no, nemmeno quando
    sopra una foto è fatto del velo della Home (`Stand.came` e `inset` zero): senza guardare tutti e due la copertina toccava il bordo.
    Lo stesso per la finestra di un widget nudo nella pagina Widget, che sposta già le parti di 16 dp (`Shown` in `Gallery.kt`): lì
    si impagina come sulla lastra (`framed`), margine 0 e lettere ×1, con l'inchiostro della Home; se no stava altri 8 dp più
    dentro, e più grande.
  - La lastra e la tinta (`stands`) si decidono su tutto lo sfondo dove può scrivere, con una canzone e senza (`grounds`), anche dove
    di solito c'è la copertina, e non su quello che suona adesso: a ogni canzone cambierebbero. L'etichetta col nome dell'app è una
    scritta nell'accento come le altre.
    Ha segni in più dopo quelli di tutte le parti (`MORE_MARKS`, `WidgetSpec.label`).
  - Un tasto prende 48 dp, anche un po' fuori dalla sua parte, ma non dentro un'altra che ha un tocco suo. Uno che l'app non dà resta
    al suo posto al 30% e non fa niente: non apre nemmeno l'app, che è quello che fa un tocco accanto ai tasti.
  - Nella pagina Widget e nell'editor c'è una canzone inventata (`rememberSample`), mai quella che suona. Nel debug se ne mette una
    dalla riga di comando: `--es plays song|waits|bare|radio|nothing|silent|refused --es app <package>`, con `--es title` e
    `--es artist` (`invented`): da lì in poi Android non è più ascoltato.
  - Aggiunta nell'editor (`adding` e `laidIn` in `Editor.kt`, puri, con test in `EditorTest`), come l'«Agenda» e la «Data», prende tutto
    un widget che non ha altro. In uno che ha già qualcosa non va sopra niente, e il widget resta nelle celle che ha sulla Home (la
    misura la cambia solo lei): in un widget di due righe o più va sotto la parte più bassa, larga tutto, se lì resta almeno 0,45;
    in uno di una riga a destra della parte più a destra, alta tutto, se lì resta almeno metà. Se no prende y 0,55–1 (in una riga
    x 0,5–1) e fa posto la parte più grande: finisce più su di quanto le altre entravano lì, quelle dentro di lei si stringono con
    lei, quelle sotto salgono di altrettanto (l'orologio: l'etichetta resta, l'ora va da 0,255 a 0,55). Se così una parte esce dal
    widget o ne tocca un'altra, tutte si stringono nella parte di sopra (y·0,55 e h·0,55; in una riga nella metà sinistra): così
    gli Anelli, il Telefono e la Torcia. La prova è su ogni widget pronto, su quelli di `before/` e su ventimila fatti a caso:
    nessuna parte sulla nuova, tutte nel widget, nessuna su un'altra da cui era staccata. Nasce già scelta.
  - Una versione prima della 0.8.0 che trova la parte in `settings.json` la lascia e tiene il resto; un file che la contiene, una copia
    di tutto o un widget condiviso, non lo prende, e dice che viene da una versione più nuova.
- «Agenda» è una parte sola, `agenda`, che si impagina da sé come «In riproduzione» (il widget di serie è `11-agenda.json`, 4×2,
  `auto`; il pezzo 4 di `design-0.8.md`). `widget/Agenda.kt` (pura, con test, `AgendaTest`) dice cosa si elenca, come si dice e
  dove sta ogni cosa (`AgendaLayout`, in dp); `AgendaSource.kt` (`Agendas`) è il solo che chiede al calendario, con lo stesso
  `PhoneCalendar` della ricerca (`impegni.md`); `AgendaPart.kt` lo disegna e dice dove stanno i suoi segni.
  - **Di un impegno niente va nel log, su disco, in una copia né a un'altra app.** Si tiene in memoria quello che si mostra, al
    più 60 (`AGENDA_MOST`), finché sulla Home c'è un widget che lo mostra, o uno che «Annulla» può rimettere (`letGo`, come la
    copertina di «In riproduzione»). Lo guardano `AgendaTest` nei sorgenti e `agenda-quiet` nella Preview.
  - **Si legge solo mentre qualcuno guarda `Agendas.now`**, cioè con la Home in vista, e lontano dal main thread: alla prima
    occhiata, quando il calendario cambia (quando è fermo da 2 s, il tempo che riparte a ogni cambio, ma al più ogni 10 s:
    `stillAfter` in `events/Still.kt`, come la ricerca), al prossimo inizio o fine di quello che si mostra (`nextChange`), a
    mezzanotte, quando cambiano ora o fuso, dopo un sì e tornando sullo schermo dove non era permesso (`back`: Android non dice a
    nessuno che il permesso è arrivato); questi ultimi subito. Mai ogni minuto. Con la Home fuori vista si stacca da tutto, anche dal
    calendario (`agenda-still`). Quello che non si legge non cancella quello che c'era. Quello che mostra uguale a prima (gli stessi
    impegni, e niente è cominciato o finito nel frattempo: `Agenda.Known.sameAs`) non si dice di nuovo, e il widget non si
    ridisegna: alla prima sincronizzazione di otto anni di Baïkal con DAVx⁵ (6.639 righe) la Home lo rileggeva e ridisegnava 200
    volte in 121 s, dopo 400 ms di calma ognuna (corsa 52253175379).
  - Si elenca da adesso fino alla fine del settimo giorno (`AGENDA_DAYS`): quello in corso e quello che viene, per ora d'inizio, e
    di tutto il giorno prima degli altri dello stesso giorno (`byTime`), ognuno sotto il giorno in cui comincia, o sotto oggi se è
    cominciato prima (`listed`). Oggi non ha una riga, gli altri giorni sì («DOMANI», «VENERDÌ 25»). Uno che si ripete c'è ogni
    volta, non una come nella ricerca (`once`). Sotto il titolo «12:30 – 13:00», «Tutto il giorno», «Fino alle 10:15» mentre va,
    «Dalle 22:00» se finisce un altro giorno, «Fino a venerdì 25» per uno di più giorni (`inAgenda`): le parole sono quelle della
    ricerca (`Words`), e per questo il giorno ha il suo numero anche dove il disegno non l'aveva. L'ora c'è intera o non c'è
    (`Pen.uncut`, come cosa fare senza permesso): coi caratteri al 200% la stretta scriveva «Fino alle 10:…» e «Fino a merc…», e
    l'ora di fine spariva sotto i puntini (corsa 52253175379). Dove non ci sta intera si prova una forma corta (`agendaShort`), con
    lo stesso Pen, le stesse lettere e la stessa base, e solo dove non ci sta nemmeno quella la riga resta vuota: giorni e mesi coi
    nomi corti, «Fino a mer 30» / "Until Wed 30", «Sab 26 – 6 gen», «Ven 25 · 18:00 – 18:30» (`dayShort`, `pieces` con `short`), e
    uno in corso che è tutto di oggi con le sue ore, come le altre righe, «09:45 – 10:45» (di uno cominciato o che finisce un altro
    giorno no: sotto oggi direbbe quello che non è). Senza, nella stretta a caratteri normali «Fino a mercoledì 30» (145 dp, la
    colonna ne ha 138) lasciava vuota la riga accanto al titolo, e nel 2×2 «Altri 4 oggi» sotto si leggeva come la sua ora (corsa
    52290619428, il direttore artistico). Coi caratteri al 200% le scritte della parte crescono meno (`nameScale`, come i nomi
    delle app), e nella stretta ci stanno anche «Fino a mer 30» e «15:00 – 16:00» al posto di «Fino alle 16:00» (corsa
    52315227164, `baikal-12-sizes-200-3`). Dove la forma lunga ci sta non cambia niente. Si misura come la prima, dal misuratore che tiene le misure fatte (`rememberTextMeasurer`), non a ogni
    fotogramma. TalkBack dice sempre la forma intera (`agendaSpoken`). Dare all'ora due righe, con meno impegni,
    vorrebbe righe alte quanto il loro testo: misure che `AgendaLayout` non ha, e che dovrebbero avere uguali anche il dito
    (`Hands`) e TalkBack.
  - Quattro forme (`AgendaLayout.Form`): larga, da 243 dp (oggi a sinistra in una colonna di 100, col numero grande, gli impegni a
    destra con almeno 131 dp, `TITLE_WIDE`, quanto «Cena della vigilia»: con 90 un 3×2 tagliava i titoli di tre parole), stretta
    (da due a tre celle, e un 4×2 nudo in 5×7: «MERCOLEDÌ 23» in cima e gli impegni sotto), striscia (meno di 100 dp di altezza: il primo
    impegno, col giorno accanto se non è oggi), giorno (una cella di larghezza: solo oggi, il numero grande quanto ci sta; dove
    il nome sopra lo lascerebbe più piccolo del doppio del nome, o il nome non ci sta, il numero è solo, `named`). Il numero è
    scritto un ventesimo della sua grandezza più a sinistra del resto (`numberX`): così il suo inchiostro sta in linea col nome
    sopra, come nel disegno. Una riga che si legge da destra (`readFromTheRight`: la prima lettera che ha un verso) e non ci sta
    la taglia myGlass, dopo il più lungo inizio che ci sta coi puntini, e niente ne resta nascosto (`Pen.lay`): coi puntini di
    Compose perdeva la prima lettera (`agenda-long`). E ogni scritta va nel suo verso (`TextDirection.Content`): Compose le dà
    quello dello schermo, e i puntini di un titolo arabo andavano dopo la sua prima parola.
    Righe di 37 dp ogni 48, la riga di un giorno 23 (il suo nome sta più vicino ai suoi impegni che a quello sopra: 22,5 dp dalla sua
    base al titolo dopo), la linea 3×33 dp a 2 dalla cima della riga. Ci stanno le righe che stanno, con mezzo dp di tolleranza
    (`SPILLS`), e un giorno non è mai l'ultima: il 2×2 su lastra ha posto per due impegni, un giorno e un altro (27 + 48 + 48 + 23 +
    37 = 183). Dove un titolo avrebbe meno di 90 dp resta solo oggi, e una striscia ha il numero a sinistra dove accanto un titolo ne ha 90
    (`TITLE_LEAST`, `numbered`). Senza lastra lettere, righe e passo sono più grandi di 215/183, come nelle altre parti: un 4×2 nudo ha posto
    per tre impegni, o due e un giorno.
    Dove degli impegni di oggi qualcuno non ci sta, nella larga e nella stretta sotto l'ultimo c'è quanti sono, «Altri 12 oggi» /
    "12 more today" («Un altro oggi» / "1 more today", plurale `agenda_others`; `Listed.Others`, messo da `lines` con
    `withOthers`): SMALL 500 nella tinta delle ore, da `words` come i titoli, senza linea, in una riga alta quanto un giorno (23)
    dove comincerebbe la seguente (cima dell'ultima + 48), col testo che poggia come il nome di un giorno (`dayName`). Il 4×2 nudo
    ha tre impegni e la riga sotto; dove non c'è posto prende quello dell'ultimo impegno, ma solo se fuori ne restano già due e ne
    resta almeno uno: il 4×2 su lastra con 15 oggi ne ha tre e «Altri 12 oggi», il 2×2 con cinque due e «Altri 3 oggi». Si contano
    solo quelli di oggi: quelli di domani che non ci stanno no. Non nella striscia né nel giorno solo. TalkBack la dice in fondo
    («… Palestra, dalle 18:30 alle 19:30. Altri 12 oggi.»); un dito lì non è su un impegno, e apre il calendario come accanto.
    Del calendario si tengono 60 impegni (`AGENDA_MOST`, quanti `MOST_EVENTS` della ricerca), così una giornata piena si conta
    tutta: con 15 oggi la Home sembrava dire che la giornata era tutta lì (il direttore artistico, 28 dicembre 2026, corsa
    52253175379). Quelli di oggi da venire che il calendario ha dopo i 60 si contano nella stessa lettura (`Agenda.Known.beyond`,
    da `agendaOf`, che degli altri non tiene niente), e «Altri N oggi» conta anche loro.
  - **La giornata piena** (`design-full-days.md`, 4; i punti 4, 5 e 25 di `after-0.9.md`): i giorni sono quelli della ricerca
    (`byDays` in `events/FullDay.kt`), e sopra il primo di ogni giorno c'è la sua riga di quello che dura tutto il giorno o è
    cominciato prima e va oltre (`Listed.Line`): una lineetta del colore del primo che ha e i nomi interi, quanti ci stanno, poi
    «+N» per gli altri, «Compleanno di Giulia +1» (`wholeNames`, `drawLine`); il primo, dove non ci sta col suo «+N», si taglia.
    Solo i nomi, o anche «Tutto il giorno ·» prima: lo sceglie un punto solo, `LINE_NAMES_ONLY` in `widget/AgendaPart.kt` (il design
    vuole solo i nomi, e l'utente ha detto sì il 29 dicembre 2026). Una riga ha sempre sotto il suo primo, e sopra il suo giorno dove ci
    stanno tutti e due; se no il giorno si dice accanto alle ore (`dayBeside`). Quella di oggi cede al suo primo e a «Altri N oggi»
    (`lines`): dove con lei il primo non ci sta, o il conto non si dice e senza di lei sì, non c'è, e TalkBack la dice lo stesso;
    dove nessuna delle due dice il conto resta, come sopra il primo della 2×1. Al 200% la 4×2 in fondo a uno schermo largo 320 dp
    aveva la riga e niente sotto: oggi sembrava vuoto. Un giorno senza un primo con le ore è com'era:
    quello di tutto il giorno ha una riga sua. Le misure, dal disegno: 4×2 tre impegni a destra della riga e «Altri 3 oggi» sotto il
    numero, al 200% la riga, il primo e «Altri 5 oggi»; 4×4 la riga e tutti e sei, poi «DOMANI» dove c'entra, al 200% quattro e
    «Altri 2 oggi»; 2×2 due e «Altri 4 oggi», al 200% uno e «Altri 5 oggi»; 2×1 la riga sopra il primo, al 200% il primo, e «Altri
    N oggi» solo per TalkBack; 1×2 sotto il numero l'ora del primo, «Fino» sopra la fine se è in corso, in 600 e grande quanto
    c'entra fino a quella di un titolo (`hourSize`, misurata su «10:45»), col titolo su due linee sotto, e al 200% due ore senza
    titolo (`dayBlocks`, `DayBlock`): non è più mezzo vuoto. «Altri N oggi» c'è sempre (`withOthers`): sotto l'ultimo dove c'entra;
    se no nella larga sotto il numero, sulla base delle ore dell'ultimo (`Lies.Number`); nella stretta al posto dell'ultimo dove se
    ne vedono due, se no «+N» in fondo a «LUNEDÌ 28» (`Lies.Today`). **Un'ora non si taglia mai**, si taglia il titolo: «Fino alle
    10:45» → «Fino 10:45» (`agendaShorter`) → niente; «12:30 – 13:00» → «12:30». TalkBack dice oggi, la sua riga anche dove non si
    vede («Lunedì 28. Tutto il giorno: Compleanno di Giulia, Convegno a Milano. Analisi dei requisiti, fino alle 10:45. … Altri 5
    oggi.»), di un altro giorno il nome e poi la riga («Domani. Tutto il giorno: …»), e «Altri N oggi» anche dove non è scritto.
    Lo provano `AgendaTest` e, coi giorni dei disegni a ogni misura, al 100% e al 200%, `days-agenda` (`prove-controlli.md`).
    Nella finestra della pagina Widget si
    impagina come sulla lastra, come «In riproduzione» (`framed`): il 4×2 del disegno, tre impegni e «DOMANI». Le misure dicono le stesse cose a
    chi disegna, a chi chiede dove è un dito (`at`) e a chi guarda lo sfondo (`grounds`); `agenda_taps` in
    `.github/preview-release.py` tocca in punti presi da loro.
  - La linea ha il colore del calendario passato da `standingOut` 3:1 (`line`) contro quello che ha davvero dietro: la media dello
    sfondo sotto la colonna delle linee, nitido senza lastra, sfocato col vetro (`home/Stands.kt`; sono due segni `Aside` dopo
    quelli di tutte le parti e di «In riproduzione», `AGENDA_MARKS`). Si calcola una volta per colore e fondo, mai per fotogramma.
    Titoli, ore e giorni sono nella tinta del testo; oggi nel colore della parte, l'accento, come l'etichetta di «In riproduzione».
  - Senza permesso: il segno del calendario (lo stesso della ricerca, `Mark.Calendar`), «Agenda» e «Android non lo permette ancora:
    tocca per chiederlo.», detto come «In riproduzione» senza una canzone: il segno dove sta oggi, le parole da sinistra in fondo,
    sotto il segno, con l'ultima riga alla stessa distanza dal fondo; in una striscia accanto al segno, tutte insieme a metà altezza
    dalla cima delle maiuscole del nome alla base dell'ultima riga, che possono uscire di 4,5 dp in tutto (`STRIP_SPILLS`), come
    `write` di `PlayingLayout`. Sopra il nome c'è quanto prendono le sue maiuscole (`CAPS`, 11,6), come sopra le parole di «In
    riproduzione»: due widget accanto, alti uguali, lo dicono nello stesso modo, con le stesse righe (`AgendaTest`). La frase
    c'è intera o non c'è (`Pen.uncut`): tagliata perdeva proprio cosa fare («…tocca per chied…»). Dove sotto il segno non ci sta
    prende anche il suo posto, e il segno non si disegna; dove non ci sta nemmeno così resta «Agenda» da solo (TalkBack la dice
    sempre). Il 4×1 nudo in 4×6 ha due righe accanto al segno (62,5 dp su 85); in 6×8, alto 56, solo il nome. Dove stanno lo dice
    `AgendaLayout` (`refusedFrom`, `refusedLines`, `unsignedLines`, `refusedFirst`), puro, e `AgendaTest` lo mette accanto a
    `PlayingLayout`. Si chiede quando il widget
    arriva sulla Home, dalla pagina Widget o dall'editor (`MainActivity.asks`; dall'editor solo se prima non l'aveva, come sopra), e
    a un tocco (`HomeState.dating`, `AllowCalendar`): prima la nostra domanda, poi Android. Mai da soli, mai all'avvio. **Un sì vale
    anche per la ricerca** (`Search.calendarGiven`). Dopo due no Android non chiede più: allora si apre la sua pagina per myGlass.
    Quando lo toglie chiude myGlass, che riparte con la Home com'era (`agenda-taken-back`).
  - **Senza calendari da leggere** (nessuno visibile, come con Fossify Calendar e nessun account, `impegni.md`) non dice mai
    «Niente in programma»: `Agenda.NoCalendar`, deciso nella stessa lettura lontano dal main thread (i calendari si contano solo
    dove si è letto niente). Si vede come «Niente in programma», con oggi com'è, senza segno né accento: «Nessun calendario» (16
    sp, 600) e sotto «Tocca per sapere perché» (13,5 sp, 500), nei punti di `drawNothing` (`noneLines`, `noneFirst` in
    `AgendaLayout`, accanto a quelli di «Niente in programma» in `AgendaTest`). La seconda riga c'è intera o non c'è (`Pen.uncut`);
    nella striscia si mette a metà altezza solo quello che si disegna; in una cella resta solo oggi. Un tocco dovunque porta la
    spiegazione (`HomeState.calendarless`, `events/NoCalendar.kt`), che Indietro chiude. TalkBack: «Lunedì 28. Nessun calendario.
    Tocca per sapere perché», con l'azione «Nessun calendario da leggere». Un calendario che arriva lo cambia da sé, come un
    impegno.
  - Un tocco su un impegno, nella sua riga o in metà dello spazio accanto, lo apre nel calendario, quella volta (`Taps.event`);
    altrove si apre il calendario, anche sulla riga di un giorno con un solo impegno: è alta quanto il nome di un giorno, meno di
    un dito, fra due righe che ne aprono un altro (`at`). Le misure sono quelle disegnate, con quanti il calendario ha oltre i 60
    (`beyond`), che decidono se la riga di oggi c'è. Nessuno dei due conta tra le app aperte di più. TalkBack legge oggi e una frase per ogni impegno
    che si vede, col giorno prima del primo di ogni giorno (`told`), e ogni impegno è un'azione «Apri …».
  - Nella pagina Widget e nell'editor ci sono tre impegni inventati (`sampleAgenda`), mai quelli veri. Il debug legge il calendario
    dell'emulatore, dove la Preview mette quelli del disegno (`events_are` in `preview.sh`); `--es agenda sample|nothing|refused|none`
    li inventa, e da lì il calendario non si legge più.
  - Come «In riproduzione», una versione prima della 0.8.0 che trova la parte in `settings.json` la lascia e tiene il resto.
- Widget delle altre app: myGlass è un `AppWidgetHost`, come ogni Home e senza permessi in più. `guest/Guests.kt` è
  il solo punto che parla con Android di loro. Un host per processo, anche con due `MainActivity`, e una vista sola
  per ogni widget, che va alla Home tornata sullo schermo; Android manda gli aggiornamenti solo mentre una Home è in
  vista (`GuestsOnScreen`), e una Home senza questi widget non crea niente di tutto questo.
  - Nelle impostazioni un `Tile` ha `guest`: l'id che Android ha dato al widget, il provider e il profilo. L'id vale
    finché Android lo conferma (`Guests.check`, all'avvio e quando una Home torna in vista). Se Android non ce l'ha
    più (app reinstallata, backup su un altro telefono) il riquadro resta al suo posto col nome dell'app e "Tocca per
    rimetterlo"; se ne va, come le icone, solo se nessuna app offre più quel widget. Un profilo ancora chiuso non
    conta come perso. Gli id che nessun riquadro usa, né un passo di «Annulla» (`griglia.md`), tornano ad
    Android (`leftover`).
  - Aggiungere: la pagina Widget ha in alto "Di myGlass" e "Dalle tue app" (`guest/Offers.kt`). La prima volta
    Android chiede se myGlass può mostrare i widget delle altre app (`ACTION_APPWIDGET_BIND`; con "consenti sempre"
    non lo chiede più), poi il widget apre le sue impostazioni, se ne ha. Rifiutato o annullato: l'id torna ad
    Android e sulla Home non resta niente.
  - Nell'elenco ogni widget ha la sua anteprima. Un widget fatto per stare su uno sfondo è disegnato in bianco senza
    niente dietro, e sul pannello di un tema chiaro (Carta più di tutti) non si vedrebbe: un'anteprima quasi tutta
    trasparente e del tono dei pannelli sta su un fondo del colore del testo (`Tone` in `guest/Guest.kt`, pura, con
    test; il tono si legge da una copia piccola dell'immagine o del widget impaginato, `Preview`). Basta che ci si perda
    l'intestazione, su una fascia come quelle della Home (qui sotto, `Tone.lostOn`): se il widget è una carta da sé
    (`Tone.card`) il fondo è grande quanto lei, con la sua curva, e se l'immagine comincia con quella scritta le va sopra di 8
    dp, o la curva ne taglierebbe la prima lettera. Le anteprime cominciano tutte sulla linea della pagina; al centro sta solo
    quella che ha un fondo più grande di lei. Il posto è largo 148 dp e alto 100, o 56 per un widget alto una cella, che lì
    era più grande che sulla Home; nel pannello di un'app che chiede è largo quanto l'anteprima (`alone`).
    Un'immagine ha gli angoli che il widget avrebbe sulla Home, alla sua scala (l'icona dell'app, dove di anteprime non ce n'è,
    no), attorno al fondo che ha dentro (`groundIn`, pura, con test) e non al vuoto che ha sopra. Non si ritaglia, o il bordo
    sarebbe a gradini: se ne fa una copia piccola, una volta e lontano dal main thread, che riempie quel contorno.
  - Sulla Home un widget così ha dietro un vetro del tema solo dove si perderebbe: scritte bianche su uno sfondo chiaro
    sotto di lui, nere su uno scuro (`Tone.lostOver` e `backing` in `guest/Guest.kt`, `paneBehind` in
    `home/GuestTile.kt`). Dei due colori del tema, quello del vetro e quello delle scritte, il pannello prende quello su
    cui il widget si legge (un vetro fumé anche in un tema chiaro), e lì copre lo sfondo più degli altri pannelli: sotto
    scritte bianche il meno, dal 72 all'85%, perché stacchino 6:1 anche sullo sfondo più bianco (`UNDER_WHITE`); messo
    a mano dove il widget si legge già è come gli altri. Il tono si legge dai contorni (`Tone.lines`): un'icona copre
    più delle scritte accanto, ma sono le scritte da leggere. Un widget può perdersi in un punto solo, come l'agenda di Todo
    Agenda, col titolo bianco sul niente e sotto righe col loro fondo: guardato tutto insieme sembrava leggersi. Per questo si
    guarda anche a fasce alte 40 dp (`bandsOf`), senza le righe di punti che hanno un fondo né quelle accanto: se una è fatta di
    scritte e lì si perde arriva il vetro, del colore che serve a lei (`Tone.lost`). Di scritte vuol dire tanti contorni da un
    lato all'altro (`edges`) per quello che c'è disegnato: più di 0,3 per metterlo, più di 0,2 per tenerlo. Di diciassette
    widget veri il 25 dicembre 2026 quel titolo era tra 0,63 e 0,85 in ogni misura, da una cella di altezza a otto, e tutto il
    resto al più 0,04. Una riga di punti è di un fondo se copre abbastanza e non è fatta di contorni (`Row.ground`): un titolo in
    maiuscolo da un lato all'altro copre quanto un fondo. E se una fascia è scritta nell'altro colore di quasi tutti i contorni,
    che sopra righe scure sono le fini delle righe, conta lei (`Tone.against`): quell'agenda è bianca, e su una foto scura non
    vuole un vetro chiaro. Provato con 1120 stati di un'agenda disegnata qui: su uno sfondo scuro nessun vetro, su uno chiaro
    arriva e resta in tutti. Il widget si guarda appena è impaginato e poi sempre più di rado, mai a ogni aggiornamento
    (`Looks`): un orologio, che cambia ogni minuto, non più di una volta ogni 2; uno rimasto fermo più a lungo torna come nuovo.
    Sul vetro il widget ha 8 dp in meno per lato e ne riempie di più: per questo chi ne ha uno venuto da solo lo tiene più a
    lungo (`STILL_BARE`), se no andrebbe e verrebbe. Uno messo a mano non conta: tolto lui, la scelta torna alla Home. Quegli 8 dp
    non li ha un widget che è una carta da sé, cioè col fondo da un lato all'altro in più di metà delle righe in cui disegna
    qualcosa (`Tone.card`): arriva al bordo del vetro, e i due sono una carta sola, dove se no sarebbe un riquadro nel riquadro.
    Si contano solo quelle righe perché un'agenda cambia da un giorno all'altro, e con lei cambierebbe misura il widget. Mentre un
    dito ne prova la misura il vetro resta quello che è, anche se il widget si è già disegnato di nuovo. Dal menu del riquadro si mette o si
    toglie; nei dati (`Guest.panel`) le scelte sono tre, e quella uguale a ciò che la Home fa da sola torna `Auto`, così
    una scelta fatta con un tema non resta d'intralcio con un altro. Il menu non ne parla per un widget che ha già un fondo suo
    (`Panel.offered`): dietro, un vetro non si vedrebbe. Ne parla dove la Home lo mette, dove qualcuno ha già scelto, e dove il
    widget è per più di un terzo aria.
  - La vista di un widget si rifà quando Android rifà `MainActivity` senza chiudere il processo (`Guests.show`: un altro
    `owner`), e nella stessa Home quando cambia quello da cui il widget prende l'aspetto: i colori del telefono, chiaro o
    scuro, la lingua (un altro `stamp`). L'id resta quello, e Android non chiede niente.
  - Tocchi (`guestGestures` in `home/Gestures.kt`): la vista di Android sta dentro un nodo di Compose che guarda
    passare i tocchi prima di lei. Un tocco è del widget. Tenuto premuto è del riquadro, come per ogni riquadro
    (menu, trascinamento), e il widget riceve un annullamento: non vede mai un tocco lungo. Uno scorrimento di lato
    lo prende il pager. Uno verso l'alto apre l'elenco delle app, tranne quando parte su qualcosa che dentro il widget
    scorre: `GuestView` lo dice alla Home con l'ora del tocco (`HomeState.guestScroll`) e `verticalDrags` lo lascia
    stare. Mentre la Home è in modifica il widget non riceve tocchi.
  - `verticalDrags` guarda ogni tocco sulla Home prima del pager e dei riquadri, e se lo tiene appena va più in su o in
    giù che di lato: un colpo veloce Android può raccontarlo tutto in una volta, e il pager lo prenderebbe per sé per
    pochi punti di lato.
  - Quello che un widget di un'altra app può rompere (un layout che non si apre, un'eccezione mentre si misura o si
    disegna) si ferma in `GuestView`: al suo posto una scritta, e una riga nel log.
  - Angoli: la vista del widget è ritagliata con la curva dei riquadri (`Squircle` in `GuestBox`), di 30 dp o di un quarto del
    suo lato corto, se è meno: in una cella sola, larga 80 dp e alta di più, con 30 il vetro dietro sembrava una botte. Il
    raggio lo dice un punto solo, `guestRound` in `guest/Guest.kt` (pura, con test), a chi ritaglia, al vetro dietro, al filo,
    alla cornice e all'arco di una Home in modifica, al disegno della Home e alle anteprime. Un widget che si disegna con un
    margine suo dentro la vista, come quelli vecchi di Android (8 dp), non arriva alla curva e resta coi suoi angoli: così
    anche nel launcher di serie.
