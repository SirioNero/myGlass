# La ricerca: le cose di casa, le stanze, chi ci vive

- Le cose di casa, una luce o una tapparella, le ha un'altra app, la fonte, e quello che le due si dicono è
  `docs/SOURCES.md`; per adesso è Plancia. Le regole sono pure, con test: cosa si legge di quello che dice (`Pact.kt`), chi
  è fidato (`Trust.kt`), quando si chiede (`House.kt`, `Waits.kt`), come si cerca (`Things.kt`), cosa fa un tocco
  (`Press.kt`), le parole per ogni tipo e ogni stato (`HouseWords.kt`). Con Android parlano solo `HouseKeeper.kt` (quale
  app è, e se è permessa) e `HouseDoor.kt` (le chiamate).
  - **Un'azione di casa non arriva mai da un tema, da un widget o da una copia**: la fa solo una mano, sul tasto di una riga
    che ha davanti. Un file può dire al più che Casa era accesa.
  - Si chiede qualcosa a un'app solo se è nella lista scritta nel codice, col pacchetto e l'impronta (`KNOWN`), o se è
    firmata col certificato di myGlass stessa; non nella `.dev`, che ha una chiave di tutti: lo decide il nome del
    pacchetto. Le altre non sono né proposte né chiamate, e a ogni chiamata si guarda di nuovo di chi è quella porta.
  - Accesa vuol dire due cose: la scelta, in `search.json` come le altre, e la concessione, in `no_backup/granted.json`
    (`Grants`), che dice a quale app, con quale firma, e non va in nessuna copia. Rimessa una copia Casa è spenta, e la
    pagina dice che lì era accesa, finché una mano non la riaccende. Se quell'app se ne va, o torna con un'altra firma,
    vanno via tutte e due (`held`). Accesa, nella pagina "Ricerca" ha sempre l'interruttore, che la spegne: anche dove la sua
    app non fa entrare questa myGlass, o va aggiornata lei o myGlass, e lì non c'è altro da fare (`stuck` in `Trust.kt`). Chi cerca sa che è accesa un momento prima che ci sia una porta a cui chiedere, perché
    le due si scrivono prima su disco: l'elenco la aspetta (`House.things`), o non si troverebbe niente fino alla lettera
    dopo.
  - Alla fonte non si dice mai cosa si cerca: dà tutto il suo elenco (se ne leggono 2.000), che sta in memoria fino a dieci
    minuti dopo l'ultima ricerca e mai su disco. Lo si chiede alla prima lettera. Come stanno le cose si chiede di nuovo
    solo mentre righe di casa sono in vista e lo dicono da più di 30 secondi. Le righe restano dove sono: tengono l'id, e
    il resto lo leggono da `House.now`. Su disco restano solo le parole scritte che hanno portato a una cosa, a una stanza o a
    chi vive in casa, tra le ultime ricerche (`no_backup/recent.json`, `ricerca.md`), col tipo della cosa (`ThingKind`), o il
    contatto di chi ne ha uno: mai il nome, la stanza, lo stato o l'id.
  - Quale tasto ha una cosa lo dice myGlass, qualunque verbo offra la fonte (`ThingKind.verbs`): una porta, un cancello, un
    garage, una serratura, un allarme, un sensore, e quello che non si conosce, mai. Prese, clima, scene, script e pulsanti
    vogliono due tocchi (`twice`): cosa fanno non lo sa nessuno. Finché il tasto aspetta il secondo e dice «Conferma», sotto il
    nome c'è «Tocca ancora» al posto di come sta la cosa (`house_again`), nelle stesse righe (`WhereAndHow` le misura tutte e
    due, anche col tasto sotto il nome): con la frase di un verbo «Spegni» è già nell'accento, e «Conferma» nello stesso accento
    era solo un'altra parola (foto `head-themes-<tema>-plug-confirm`, anche coi caratteri al 200%, `house-act-asks`). Senza il
    posto della cosa, subito dopo un tocco la riga può essere di due righe, o niente: lì non c'è. Un interruttore può essere anche una presa (`ThingKind.Switch`
    li mette insieme), e il suo stato non ha genere: «Con corrente», «Senza corrente» (in inglese On e Off), nella riga, nella
    tessera e per chi si fa leggere lo schermo (`ThingKind.says`).
  - Un tocco non vale (`Press`) se il tasto è arrivato, ha cambiato parola o si è spostato da meno di mezzo secondo: era
    per quello che c'era prima. Un tasto che se ne va, perché la cosa per un po' non c'è, e torna è un tasto nuovo
    (`HouseRow` fa un altro `Press` quando il tasto c'è o non c'è): via lui, via anche «Tocca ancora», e la riga dice come sta
    la cosa; tornato, è appena arrivato, anche nello stesso posto con la stessa parola (`HousePressTest`). Né se da meno di
    mezzo secondo è cambiato quello che ha intorno (`Calm`): un menu, la pagina "Ricerca", le notifiche o la tastiera che se
    ne sono andati, il foglio che è tornato al suo posto. Vanno via tutti in un momento, il tasto lì sotto c'era da sempre, e
    il secondo di due tocchi svelti fuori da un menu accenderebbe una luce. Una
    cosa nuova che può coprire i risultati si aggiunge lì (`beside` in `home/Library.kt`, `Searching.covered`). Un dito che si
    sposta, anche lungo il tasto, non l'ha toccato. Quello che un tocco fa è il verbo che c'era scritto quando il dito è
    sceso. Nessuno comanda senza passare da lì.
  - Chi si fa leggere lo schermo sente il tasto un momento prima di premerlo, e intanto la parola può cambiare: con lei ci
    sono la stanza e lo stato (`stateDescription`), che si rileggono da sé quando cambiano lì, e «Conferma» dice anche cosa.
  - Una chiamata a un'altra app non si interrompe, e può non finire mai: una fonte ha due thread suoi, uno per leggere e
    uno per comandare, e chi non aspetta più smette di ascoltare. Il client è quello instabile: con l'altro, se cade la
    fonte Android chiude anche myGlass. Si comanda una cosa alla volta: finché un'azione è ancora là, anche una chiesta
    prima di spegnere e riaccendere Casa, la riga dice «Un momento» e non parte niente, né adesso né quando quella finisce
    (`OneCall` in `House.kt`): se no un tocco di ore prima accenderebbe una luce quando la fonte si sblocca.
  - Di una riga col tasto si deve leggere cosa comanda e com'è adesso: il nome può andare su due righe, e se manca il posto la
    stanza si taglia prima dello stato (`WhereAndHow`). Coi caratteri grandi il tasto è sotto e non accanto (`NARROW`), e lì
    stanza e stato che non stanno su una riga vanno su due, uno per riga, senza il puntino tra loro (`oneLine` in
    `HouseWords.kt`): «Cantina · Non disponi…» tagliava proprio lo stato.
  - Né un nome, né una stanza, né uno stato vanno nel log o su disco. Solo dell'elenco scelto per le note l'id e il nome, quello
    dato dalla fonte e quello mostrato, stanno su disco, in `no_backup/granted.json` (`NotesTo`, con la firma della casa): mai nel
    log, mai in una copia, che ha solo che le note andavano in un elenco di casa.
  - Una riga che non apre niente chi si fa leggere lo schermo la trova senza il suo tasto (`opens` in `Touched`): due suoi
    tocchi su una cosa che non fa niente diventano un dito nel mezzo di lei, che coi caratteri grandi può essere il tasto.
  - Una stanza (`room` e `room_id` del patto, `HouseRooms.kt`): quando quello che si scrive è il nome di una stanza, al posto
    delle righe delle sue cose c'è la sua plancia (`Found.Board`, `HouseBoard.kt`): il nome, una riga che dice le luci accese,
    la temperatura e la musica (dove non ci sta, una parte per riga, e nessuna riga finisce col puntino: `Parts` in
    `HouseRow.kt`), la barra delle luci e quella della musica (`HouseCapsule.kt`), una tessera per ogni altra cosa
    (`HouseTiles.kt`) e, sotto, le altre stanze trovate, come righe: un tocco porta lì la plancia. La barra delle luci le
    comanda tutte con un'azione sola (`lights` del patto, una alla volta come le altre): il disco le accende o le spegne, un
    dito che va di lato oltre lo slop ne cambia la luminosità (la media di quelle accese; una che non si regola conta 100), uno
    che va in su o in giù fa scorrere i risultati e non comanda niente. Quella della musica fa lo stesso col volume, e il suo
    disco è Pausa o Riproduci. Una luce che si regola, tenuta premuta, apre sotto la sua fila una barra solo per lei. Una
    tessera ha le regole del tasto della sua riga (`Press`, `twice`); un sensore si guarda e basta. La plancia non è mai la riga
    di Vai: Vai apre la stanza nella sua app, se lei la mostra (`room_opens`), e sempre la prima trovata, anche dopo un tocco su
    un'altra.
  - Una barra manda un livello solo quando il dito che la muove si alza. Un dito che Android si riprende Compose lo racconta
    allo stesso modo, ma già consumato (`HouseCapsule`, come in `home/Gestures.kt`): non parte niente, e la barra torna
    com'era. Il dito che scende lo guarda in `Initial`, dopo il vetro e prima del suo disco: il vetro consuma quello che viene
    dove le righe sono uscite e non si vedono, e quello che si prende il disco è ancora della barra, se va di lato. E la barra
    è di una stanza o di una cosa sola (`id`): se sotto il dito diventa di un'altra il gesto finisce lì, e non parte niente.
  - Il livello che una barra dice a chi si fa leggere lo schermo è quello con cui la si compone (`Slide.showing(level)`): a
    `Slide` lo si dice solo dopo, in un `SideEffect`, e fin lì ha ancora quello di prima. Il numero che si vede invece si
    disegna, e non si compone nemmeno mentre un dito la muove: in fondo alla barra, o coi caratteri grandi (`narrowHouse`) in
    fondo alla riga del titolo, dove le parole di un lettore che suona, lunghe quanto vogliono, non lo tagliano.
  - Con più lettori in una stanza la barra della musica è di uno (`HouseRoom.player`, `MusicKept`), gli altri sono tessere: di
    quello che una mano ha comandato da lì, finché la stanza è sullo schermo e lui è nella stanza; se no di quello che l'aveva,
    se suona ancora; poi del primo che suona; poi di quello che l'aveva; poi del primo. Se no dopo Pausa la barra passerebbe a un
    altro che suona, e Riproduci andrebbe a lui. Con più di un lettore la barra dice quale è anche quando non suona.
  - L'oro di una luce accesa è del tema (`Theme.lamp`, `ui/Lamp.kt`): quello che dice il suo file (`lamp`, in
    `docs/THEMES.md`), o il colore del tema più vicino all'oro, fatto più chiaro o più scuro finché stacca 1,8 a 1 dal fondo di
    una barra (l'inchiostro al 9%) sul vetro dei risultati o sul velo della Home; sopra c'è l'inchiostro o il colore di quel
    vetro (`onLamp`), che lì si legge almeno 4,5 a 1. Di più non stacca: a 3 a 1 su un vetro chiaro è un marrone, e che una luce
    è accesa, e quanto, lo dicono anche le parole e il numero. Così sul suo vetro ogni tema di myGlass ha l'oro della sua
    tavolozza com'è (`LampTest`). Lo si calcola una volta per tema e sfondo, come `Theme.home`.
  - Chi vive in casa (`person` del patto, `HousePeople.kt`, `HousePerson.kt`) si trova tra le persone, mai tra le cose, anche
    coi contatti spenti: una riga sua col volto, il nome, dov'è («In casa», «Fuori casa» o il nome della zona) e da quando,
    riscritto ogni mezzo minuto, e la freccia, che apre la mappa del telefono con `geo:`, i due numeri e il nome, e
    nient'altro (`HouseMaps.kt`). La strada la chiede ad Android fuori dal main thread, e la tiene col posto e col nome da cui
    è nata (`WayFrom`): la freccia c'è solo finché la persona è ancora lì, e quando si sposta sparisce finché non arriva
    quella nuova. Volto e tocco sono del contatto che ha tutte le parole del suo nome, se è uno solo
    (`whoLives` in `Search.kt`); senza, un tocco la apre nella sua app, se lei la mostra. Vai apre solo il contatto, mai la
    sua app né la mappa. Con l'interruttore «dove» della fonte spento la riga ha solo il nome e dice che la fonte non dice dove
    si trova, senza freccia. Con l'elenco della casa in memoria queste righe sono le prime tra le persone; senza, arrivano dopo,
    in fondo, con le cose di casa (`Search.aside`), e non spostano quello che c'è. Le persone si cercano tutte insieme fuori dal
    main thread (`slow`): ogni ritorno lì aspetta il suo turno, e sull'emulatore i tre di chi vive in casa passavano la pazienza
    (150 ms), e Ginevra arrivava sotto il web, coi contatti accesi e spenti (`head-where`, `house-people`, 28 dicembre 2026). Così
    le cose di casa (`ofHouse`): i due ritorni di «accendi la luce veranda» una volta su quattro la passavano, e la luce finiva
    sotto il web (`head-lamp` su Android 17, `head-themes-more` su Android 15).
  - Un contatto ha un volto del suo colore (`Faces.kt`, `FaceTint.kt`: lo stesso nome ha sempre lo stesso colore) e, sotto, il
    tipo del numero come lo scrive Android («Cellulare · 055 123456», `People.kt`).
  - Due frasi della testa della voce sono per la casa (`search/Errand.kt`, le regole in `ricerca-scrivere.md`, il disegno in
    `.claude/compiti/design-1.0-head.md`). «accendi | spegni | apri | chiudi X» (e «accendere», «spegnere», «aprire»,
    «chiudere»; «turn on | switch on | turn off | switch off | open | close X», «turn | switch X on | off») cerca X tra le cose
    come se fosse scritta da sola, prima, e poi quello che trovano tutte le parole, senza doppi (`ofHouse(…, also)`); della
    stanza vince quella di X. «dov'è | dove è | dove si trova | dove sta | dove X», «where is | where's | where X» cerca X tra
    chi vive in casa e tra i contatti, prima di quello che trovano tutte le parole (`livesFor`). Aggiungono, non tolgono: una
    frase presa male («Dov'è l'amore», una canzone) trova quello di sempre. Tolgono solo la riga della nota, come la scheda di un
    timer, e solo con Casa accesa: sotto una frase della casa non serve, e diceva «Troppo lungo per Note» (`mayJot` in `Writes.kt`,
    `ricerca.md`). Con Casa spenta, dove nessuna riga della casa può venire («Chiudi gli occhi», «Chiudi la valigia»), o con il
    verbo all'infinito in testa, anche dopo quello che una voce dice prima («aprire un conto in banca», «Ehi, aprire un conto»), resta.
  - **Una sola riga ha il tasto del verbo chiesto nell'accento** (`theme.own.accent`, la parola in `onAccent`, come «Conferma»):
    la prima, nell'ordine in cui le righe sono, il cui tasto dice quel verbo adesso; ce l'ha finché lo dice, e non passa a
    un'altra, nemmeno a una che arriva prima di lei (`accentOf` e `Accent` in `Errand.kt`, che `HouseRow` segna in un
    `SideEffect` quando lo disegna). Toccato, il tasto dice l'altro verbo, e l'accento se ne va. Una luce già accesa ha
    «Spegni» grigio; una stanza dà la sua plancia, senza accento; un cancello si vede, senza tasto. Prese e clima: «Accendi»
    nell'accento, poi «Conferma», con «Tocca ancora» sotto il nome. Il tasto lo preme solo un dito. Con la frase di un verbo Vai non apre una cosa né una stanza
    della casa, e non le segna (`byGo(errand)` in `Found.kt`, `SearchGoTest`): con il segno di Vai sulla riga del tasto
    nell'accento, Vai sembrava il verbo, e apriva la pagina della cosa nell'app con una tastiera che detta e nessuno che guarda. Con
    una di loro in cima Vai abbassa la tastiera e basta, come il disegno dice e come sotto la scheda di un timer; non scende a
    quello che c'è sotto. Senza il verbo («luce veranda») fa quello di sempre: apre la sua pagina nell'app, se lei la mostra.
    Mai il verbo. Lo guarda `head-lamp` (`head-house-go`).
  - **La casa si aspetta.** Con una di quelle frasi, Casa accesa e l'elenco fuori memoria, la casa va tra le fonti lente
    (`slow`, non `aside`) con la pazienza di un posto appena permesso (3 s: `waitsForHouse`, `patience(house = true)`): se no
    arriverebbe sotto il web, e Vai aprirebbe quello. Non finché la sua porta non è aperta (`Housed.open`): lì arriva da parte,
    come senza la frase. Le righe che spinge giù valgono un tocco mezzo secondo dopo (`Arrivals`); oltre i 3 s va in fondo.
  - Da Plancia, dalla prima versione dopo la 0.1.38 (la seconda della porta), passano le stanze (le aree di Home Assistant,
    o quella del dispositivo), la luminosità e il volume di quello che myGlass può comandare, brano e artista di un lettore, e
    delle persone il nome; solo col suo interruttore «dove» anche se sono a casa o fuori, la zona, da quando e dove si trovano.
    Non passano: una pagina per una cosa o per una stanza (`opens` e `room_opens` sono sempre 0, quindi con Plancia Vai su una
    plancia non apre niente, e un tocco su una persona senza contatto nemmeno), le foto delle persone, le copertine. Con la
    Plancia 0.1.38, che ha la porta di prima, senza stanze né persone, la ricerca resta com'era: una riga per ogni cosa, nessuna
    plancia, nessuno di casa (lo prova `house-before`, con l'amica fatta come lei). Una Plancia più vecchia non ha la porta, e
    la pagina "Ricerca" dice «Casa: aggiorna Plancia».
  - Le note (`notes`, `lists`, `note`, `unnote` del patto): una fonte può avere degli elenchi, per Plancia quelli di Home
    Assistant, e scriverci la riga che si è scritta nella ricerca. **Esce solo il testo di quella riga, solo col tocco sulla
    riga che dice in quale elenco va, e solo verso quell'elenco**: mai mentre si scrive, mai con Vai, mai di nuovo da sé, mai
    nel log, su disco, in una copia o a un'altra app. «Scritta» solo quando la fonte l'ha vista nell'elenco (`done`); con
    `sent`, o un'attesa finita, non si sa, e la riga lo dice; il testo resta nel campo e decide la persona. La stessa riga
    nello stesso elenco entro un minuto da un `done` o un `sent` la fonte non la manda (`busy`). «Annulla» c'è solo con un
    `undo`, che la fonte dà quando può togliere quella voce e nessun'altra, e tiene un minuto: la toglie dall'elenco, non
    dalla cronologia di Home Assistant, che la segna come ogni azione e la tiene di solito 10 giorni; myGlass dice
    «dall'elenco», e non promette altro. Quante lettere al più lo dice `lists` (`longest`, 200 con Plancia), contate come
    `trim().length` da tutte e due. Il `title` di `note` è il nome che `lists` ha dato, uguale, mai quello accorciato per lo
    schermo: la fonte lo confronta col nome di adesso, e se no ogni nota tornerebbe `changed`, si richiederebbero gli
    elenchi e si ricomincerebbe. La porta di Plancia che le fa è sul ramo `claude/myglass-note` del suo repository, e la
    unisce l'utente: finché non c'è in una Release, con Plancia non c'è un elenco da scegliere.
  - In myGlass (`NoteDoor.kt`, `Jot.kt`; la riga e la pagina in `ricerca.md`) un elenco si sceglie solo con Casa accesa e
    permessa a quella stessa app: la concessione delle note (`NotesTo`) ha la firma della casa, e va via con lei. Gli elenchi
    si chiedono solo per la pagina "Ricerca", quando si apre e quando si torna lì, e dopo una nota tornata `changed`, che
    cambia solo quello che la pagina mostrerà: sotto il dito la riga resta com'è. Una nota solo col tocco. Le chiamate sono
    quelle delle azioni, una alla volta (`OneCall`): `lists` aspetta 8 secondi, `note` e `unnote` 12, e una risposta che arriva
    dopo non la sente nessuno. Si chiede solo a una fonte che ha detto `notes`: una di prima non ha la riga, e la pagina dice
    di aggiornarla. Con `notes` spento la riga dice prima del tocco che la fonte non lo permette ancora, e il tocco apre la
    sua app; dove lo dice solo l'`hello` chiesto per il tocco, il testo non parte e la riga dice lo stesso (`House.call`:
    solo con `notes` acceso); una nota tornata `not_allowed` lo spegne lo stesso, finché un `hello` non dice altro, e tornando dall'app, con
    le note spente, le si dice di nuovo `hello`. L'id e il nome di un elenco, e l'`undo`, si tengono come sono arrivati,
    perché tornano alla fonte uguali, ma solo dentro le misure del patto: uno vuoto o troppo lungo lascia fuori quell'elenco, o
    quell'`undo`, che c'è solo con `done`; `longest` non passa le lettere che myGlass manda al più (`listsOf`, `notedOf`, con
    `HousePactTest`). Sullo schermo i nomi passano da `told`.

- Plancia è anche della famiglia di «Ho trovato myCar» (`search/Family.kt`, regole in `search/Kin.kt`): si sa se c'è solo
  da Android (firmata come dice `KNOWN`, aperta dall'elenco delle app, con la porta `SOURCE`), senza bussare: la casa che la
  ricerca tiene non si guarda dalla Home, perché aprirla sveglierebbe l'app. È aggiunta quando la casa è scelta e concessa a
  lei. Il sì della scheda fa quello che fa l'interruttore «Casa» della pagina (`Keeper.turn`), dopo che la ricerca ha
  trovato l'app; se Plancia vuole la sua pagina, si apre quando la scheda se n'è andata. Una Plancia senza porta non ha
  scheda: lo dice l'interruttore della casa. Xonos è firmato come Plancia, ma non è una fonte: sta in `KIN` di `Trust.kt`,
  e non in `KNOWN`, che darebbe «Casa: aggiorna Xonos».