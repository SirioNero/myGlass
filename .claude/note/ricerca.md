# La ricerca

- Ricerca (`search/`; la pagina "Ricerca", dal segno in fondo al campo e da Aspetto, è `ui/SearchScreen.kt`): un campo
  solo trova app, azioni dentro le app, conversazioni, pagine delle Impostazioni, conti e misure, contatti, impegni del
  calendario (`impegni.md`), le cose di casa, musica, file, app da scaricare, e per il resto apre web e negozi; con un
  tocco anche i primi risultati del web, quello che hanno le app di musica, e un impegno nuovo scritto a parole, che si apre
  già riempito nel calendario (`ricerca-scrivere.md`); a voce, col riconoscimento del telefono, in `ricerca-voce.md`, e le parole
  sono come scritte. Quello che si scrive non va nel log, alla
  tastiera si chiede di non impararlo, su questo telefono ne resta solo quello che dice «La ricerca che ricorda», qui sotto, ed
  esce da myGlass solo aprendo un risultato in un'altra app, con un tocco
  o col tasto Vai, toccando un'app di musica sotto «Cerca … in», che lo riceve, la scheda di un impegno nuovo, che lo dà al
  calendario, «Scrivi “…” in», che lo scrive nell'elenco scelto, attraverso l'app della casa, o lo passa all'app di note
  scelta, o «Mostra risultati dal web», che lo manda a Wikipedia.

- «Ho trovato myCar» (`search/FamilyCard.kt`, regole pure in `search/Kin.kt` con `KinTest`): myCar, Plancia e Xonos, se
  ci sono, firmati come devono e aperti dall'elenco delle app, possono rispondere nella ricerca; una volta per app una scheda
  sopra la Home li offre, e il sì accende per ciascuno quello che accende il suo interruttore della pagina, e nient'altro:
  per myCar lo dice alla sua porta (`search/KinDoor.kt`: azione `io.github.sirionero.myglass.MEDIA`, `hello` e `allow` da
  un thread suo, con un client instabile, e solo dopo un tocco `search` e `stop`, sotto; il patto è in `docs/SOURCES.md`). `hello` sveglia myCar dove dorme (1,5 s e 95 MB
  nell'emulatore, a freddo con Android 17 fino a 4,6 s: aspetta 8 s, `DOOR_TIME`, e chi non risponde in tempo si richiede la
  volta dopo): dalla Home si bussa solo finché la scheda può venire per lei, quando la Home torna davanti o cambiano le app,
  dalla pagina Ricerca e dopo un sì sempre (`Family.look`), alla prima lettera di una ricerca se quello che ha detto ha più di
  10 minuti (sotto); mai perché si apre la ricerca. I servizi che myCar elenca hanno le loro righe tra le app di musica e video
  (sotto, «I servizi di myCar»). Gli accessi restano in myCar: myGlass non riceve cookie,
  token, password, nomi di account. Dove c'è myCar la scheda dice prima del sì anche come fa: legge la pagina web di ogni
  servizio, e le regole dei servizi, anche di Spotify, non lo permettono (`found_private_car`; con altre app, in breve,
  `found_private_more_car`), nella stessa riga piccola e tenue, senza avvisi. I servizi sono capsule con l'icona della loro app
  dove il telefono ce l'ha (`service.app`, per Spotify `com.spotify.music`: `apps.own` e `AppIcon` piatta, come le righe, e alla
  porta allora non si chiede), se no quella che dà la porta, e finché non c'è l'iniziale (`serviceMark`, con `KinTest`); l'iniziale è grande quanto l'icona: 12 dp anche coi caratteri al 200%, dove una di 24 sp scendeva e la tessera di
  20 dp la tagliava a metà; il nome accanto cresce, e TalkBack legge quello. La scheda chiede l'icona una volta sola, quando viene:
  myCar la va a prendere solo quando è già `ready` (la sua porta, `GlassDoor`), e la scheda viene solo quando non lo è (`ask`, o
  `off`) e se ne va 600 ms dopo il sì. Richiederla dopo qualche secondo, come fanno le righe, lì non porterebbe niente: ha l'icona
  solo una myCar che l'ha già, per una tessera mostrata in auto, e le altre mostrano l'iniziale (visto con myCar vera, Android 17).
  La chiede `Family.icon`, come le righe, e la sua risposta vuota non le fa tacere dopo il sì (sotto, «I servizi di myCar»).
  Quella e la frase di quello che fa un'app sola vanno
  a capo a righe pari (`LineBreak.Heading`, come il titolo di «In riproduzione»; e così il titolo della riga sulla pagina
  Ricerca, `FamilyRow`, dove «Xonos» restava solo sotto): andando a capo dove finiva la riga, «risponde.» e
  «usi in myCar.» restavano soli sotto.
- Ci si arriva in due modi, e sono due schermate (`home/Library.kt`). Toccando "Cerca", o tirando giù la Home, è in
  focus (`Sheet.focus`): il campo col cursore e la tastiera, "Più usate" (quelle che ci sono, al più una riga), e
  dietro lo sfondo sfocato e scurito (`Veil`). Quanto lo dice `darkBehind` (`glass/Cover.kt`, pura, con test): 8% di nero
  dove sullo sfondo si scrive in scuro, che di più sarebbe solo grigio; 34% dove si scrive in bianco; ma 12% dove il velo
  della Home toglie alla foto quasi un quarto della sua luce o di più, come sopra un tramonto: lì, col 34%, vetro e
  sfondo sarebbero della stessa tinta. Conta com'è metà della foto (`Backdrop.half`) e non quanto copre il velo: una lampada
  in una notte lo vuole spesso, ma la foto è quasi nera, e lì il vetro si vede perché è lei a scurirsi. Nessun'altra app, né
  da vedere né per TalkBack. Tirando su la Home c'è l'elenco, col campo in cima: lì niente tastiera finché non si tocca il
  campo, niente "Più usate" e niente velo. Passando da una porta all'altra quello che era scritto se ne va; una ricerca chiusa
  senza arrivare a niente torna solo dalla porta della ricerca.
- «Cerca» diventa il campo, e il campo «Cerca»: è una cosa sola che sale o scende (`home/Travel.kt`), sotto un dito o da
  sola. Tutto quello che si vede è funzione di `Sheet.open`: dov'è il vetro, quanto si vede di ogni scritta, quanto è scesa
  la Home, da dove compare quello che sta sotto il campo. Lo dice `Passage` (`home/Focus.kt`, pura, con test) dai due capi
  fermi (`Rest`), che ognuno dice quando viene impaginato: con più pagine, con caratteri più grandi o in un'altra griglia
  la strada è già quella giusta.
  - Il vetro è uno, disegnato nel posto di quel fotogramma (`FieldGlass`), come il pannello di una cartella che si apre; ai
    due capi è proprio quello che lì sta fermo. Se la ricerca è per strada lo dice un sì solo, `Travel.on`: con lui il
    tasto della Home non si vede più e si vede questo, o per un fotogramma ce ne sarebbero due, o nessuno.
  - Nel primo quarto di strada la Home scende e svanisce, prima che dietro l'elenco perché la ricerca le passa sopra le icone
    (`Sheet.behind`), e le scritte del tasto diventano quelle del campo. Quello che è uguale ai due capi, la parola e la
    lente, è una cosa sola che cresce, ognuna quanto le serve (coi caratteri grandi la lente più delle lettere), e non è mai
    più chiara che nel campo: quella del campo viene sopra quella del tasto, che solo dopo se ne va. Di quello che non lo è, i
    puntini delle pagine e la lente, o quello che uno ha scritto e la parola del tasto (`Travel.written`), uno se n'è quasi
    andato prima che venga l'altro (`leaves`, `comes`), o si leggerebbero uno sull'altro. Prima del fondo del vetro le lettere
    sfumano, invece di essere tagliate. Il segno in fondo al campo va con quel capo del vetro, e viene quando lì c'è posto per
    lui intero (`Motion.FIELD_WIDE`). Sotto il campo non c'è niente finché non è quasi arrivato (`Motion.FIELD_NEAR`).
  - Sale con una molla sua, `Motion.SearchSettle`, che non passa mai il suo posto: con una che ci va, lì il vetro si vedrebbe
    fermarsi di colpo. Torna con quella dell'elenco, `Motion.Settle`: con la sua ci metterebbe di più, e c'è chi l'aspetta (un
    dito, vedi sotto). L'ultimo dp di quando sale non lo vede e non lo aspetta nessuno: la tastiera se ne va col dito che
    porta giù la ricerca (`Sheet.lowered`), e non con uno che arriva un momento prima di lei.
  - Mentre torna da sola la ricerca è già dietro la Home, per chi tocca, ma le si vede passare davanti: quello che
    `SearchField` disegna lo mostra un altro nodo, sopra (`showsFront`), come fa `Whole` per una cartella. Niente di tutto
    questo è un'immagine grande quanto lo schermo: contato nell'emulatore a ogni passo, sulla scheda grafica ci sono al più
    0,4 MB più che da ferma, e a parte si disegna solo la striscia dove le lettere sfumano, 20 KB.
  - Un dito che tira giù il campo lo ha in mano punto per punto fino al tasto, quasi 700 dp (`Sheet.away`); ma se si
    chiude lo decide quanta strada ha fatto lui, la stessa che gli serve per aprire (`felt`, 100 dp). Uno che arriva mentre
    la ricerca se ne sta andando da sola non la riprende: aspetta che non ci sia più, e ha in mano la Home chiusa
    (`Sheet.take`), da cui viene l'elenco se va in su e la ricerca, con la tastiera, se va in giù.
  - La tastiera si chiede in due momenti soli: al tocco, e quando lascia il dito che ha aperto. Con "Rimuovi animazioni"
    di Android non c'è nessuna strada: c'è il tasto o c'è il campo.
- Mentre qualcuno la guarda, la riga "Più usate" non cambia ordine e non ne prende altre: perde solo le app che il
  telefono non ha più, e tutte se le si fa dimenticare. Se era vuota, come per chi apre la ricerca appena myGlass è
  partita, le prende quando si sanno (`mostShown` in `search/Often.kt`, con test).
- La ricerca che ricorda (le regole in `search/Recall.kt`, pura, con `RecallTest`; `Keeping.kt` tiene, `Recents.kt` scrive,
  `RecentPane.kt` mostra). Arriva a qualcosa un tocco, o Vai, che apre o fa qualcosa fuori dal riquadro: un'app, un contatto o
  i suoi tasti, una conversazione, una notifica, un impegno o la sua freccia, un file, una pagina, un tasto di casa, «Cerca …
  sul web», uno store, un'app da scaricare, un risultato del web, una canzone suonata, un'app di musica che si apre sui suoi
  risultati o ▶, un impegno nuovo, una nota scritta, un conto copiato (`Searching.reached`; quello che passa da
  `Searching.start` quando Android l'ha aperto). Non ci arrivano «Mostra altri», «Mostra risultati dal web», un'app di musica
  che risponde qui (chiede e resta), le proposte, la X. Il menu di un'app trovata, con le sue scorciatoie, non lo dice. Una nota
  arriva quando la risposta dice che è scritta, o forse (`Jotted.wrote`): una che non è partita («Riprova tra poco», «L'elenco non
  risponde», «Nessuna rete»…) non arriva a niente, e chiusa la ricerca la ritrova. La risposta può venire a ricerca chiusa: allora
  lascia andare la ricerca tenuta per quelle parole, e nessun'altra (`Searching.wrote`, `Keeping.spent`).
  - Una ricerca sola chiusa senza arrivare a niente resta in memoria, un oggetto solo e mai su disco (`Left`, in
    `Search.keeping`), per il tempo di «Tieni la ricerca» (`Choices.keep`, di serie 5 minuti), contato da quando si è chiusa
    con l'orologio che va dall'accensione e nessuna mano sposta. Comunque si chiuda (Indietro, un tocco fuori, giù, il tasto
    Home, lo schermo spento): lo prende l'effetto di `home/Library.kt` che a ogni chiusura toglie le parole, prima che
    `SearchResults` se ne vada. Tiene le parole, i gruppi aperti con «Mostra altri», la riga degli impegni passati se è aperta e
    quanti ne mostra (`Fold`), le app di musica che hanno tutte le canzoni sotto la riga, il punto (la chiave della prima riga che
    si vede e quanto è salita: `Scrolled`, che dentro quelle cade giusto solo se sono come prima), e le risposte già arrivate dal
    web e dalle app di musica, che non si richiedono. Quello che era aperto torna solo per le sue parole (`Opened`): una lettera lo
    chiude, e tornare alle stesse parole non lo riapre. Le risposte:
    finché c'è `Search.rest` non le butta, e dopo le butta solo se nessun riquadro le mostra (`Keeping.shows`). Le righe delle
    fonti del telefono no: si rifanno dalle parole, coi dati che restano il loro minuto (`Shelf`), così uno spazio privato
    richiuso, un'app tolta, un messaggio cancellato o una notifica andata non tornano. Il nome dello spazio privato scritto intero
    non resta mai, toccato o no (`spentOn`): chi aprisse la ricerca dopo leggerebbe il nome di uno spazio nascosto, con la riga che
    lo apre (`elenco.md`); e la riga che lo chiede ad Android arriva a qualcosa (`Searching.reached`), ma tra le ultime ricerche no;
    e nemmeno quelle parole quando toccano un'altra riga, una pagina di Android o il web (`recentOn`).
  - Torna solo dalla porta della ricerca: l'elenco tirato su è sempre pulito, e «Cerca» sulla Home non mostra mai le parole.
    Riaperta le ha tutte scelte (`TextRange(0, n)`; il colore della scelta è quello del cursore, al 40% sotto le lettere:
    `Field`) con la tastiera su: una lettera le sostituisce, la X le toglie. Il punto lo chiede `Return` con
    `requestScrollToItem`, appena la riga che era in cima torna, e solo nei primi 400 ms e finché la lista è in cima: dopo
    qualcuno guarda altrove, e sotto il dito non si sposta niente. Le righe sono nuove per `Arrivals`. Finisce passato il
    tempo, con la X o con «No», quando una riga arriva a qualcosa (il campo si riapre pulito) o con parole nuove.
  - Le ultime ricerche (`Recents`, in `no_backup/recent.json`: mai in una copia, mai nel log) sono quelle arrivate a qualcosa
    con quattro segni o più (`searchedOf`): le parole come scritte, senza gli spazi ai capi, il momento, e il tipo e la chiave di
    quello a cui sono arrivate (`Reached`), mai un titolo o quello che c'è dentro. Di una persona solo il numero del contatto, mai la
    sua `LOOKUP_KEY`: di un contatto senza account (quasi tutti, su GrapheneOS) Android la fa con le lettere del nome intero, che da
    lì si rileggono senza maiuscole e accenti. Quella che un file di prima ha ancora se ne va appena il file si legge, e dal file con
    la scrittura che segue subito (`plain`, in `Recents`). Uguali senza maiuscole e accenti sono una, in
    cima; otto al più, la più nuova prima, per il tempo di «Ultime ricerche» (`Choices.recent`, di serie una settimana; «No»
    cancella quelle che ci sono). L'età la dice `Moment`: nella stessa accensione (`BOOT_COUNT`) l'orologio che nessuno sposta,
    se no quello a muro, mai sotto zero. Si conta a ricerca chiusa, lontano dallo schermo: quando si chiude e ogni volta che la
    Home torna sullo schermo, e lì si pulisce il file; mai mentre si apre, che la molla la muove (`RecentPane.kt`). Il file si
    pulisce anche a ogni avvio di myGlass e quando si sceglie un altro tempo, sempre dopo aver letto qual è (`Search.cleanRecents`):
    con la settimana dell'inizio se ne andrebbero quelle di chi ha scelto un mese. Controllo `recent-cleaned`. Non ci vanno mai: le app della riga delle app, che sono già tra le più usate, lo spazio
    privato (`secret`) e il suo nome scritto intero, qualunque riga abbia toccato (`recentOn`), conversazioni, SMS e notifiche, le cui parole cercano quello che altri hanno scritto, note, impegni
    nuovi, conti, e quello che `sendable` butta (numeri di telefono, mail, indirizzi, numeri di più di sei cifre, codici, meno di
    tre lettere, più di cinque parole o di 40 segni). I segni sono quelli che non sono spazi: «tv a» ne ha tre.
  - Stanno a campo vuoto sotto «Più usate», sullo stesso vetro dei risultati (`AppsOverPane`), che comincia 24 dp sotto le
    lettere dei nomi (`UNDER_MOST` conta i 3,5 della loro riga sotto le lettere, e gli 8 sotto la riga); senza ultime ricerche il
    vetro non c'è. Il titolo come gli altri gruppi, righe di una riga sola alte 58, la figura e
    le parole in `Body` che finiscono coi puntini, tre e poi «Mostra altri», fino a otto. Con la tastiera su tre righe e «Mostra
    altri» finiscono a 558,9 dp, e quella dell'emulatore comincia a 571,4: niente di più nel vetro. La figura si rifà ogni
    volta dalla chiave (`Figure`): un contatto con la sua faccia o le iniziali, senza permesso la persona sul colore del suo numero; un impegno col
    calendario sulla tessera, nel colore del suo calendario reso leggibile come la linea della scheda; una cosa di casa col
    suo segno; una canzone del telefono con la nota; un'app, un'azione, uno store con l'icona dell'app; il web con quella del
    browser; Wikipedia col mondo sul tondo; pagine e file come le loro righe; quello che non si trova più con la lente. Un tocco
    scrive le parole col cursore in fondo e cerca nello stesso fotogramma, la tastiera resta; Vai a campo vuoto non fa niente
    (`Found.Again`, `byGo`); tenuta ha «Rimuovi» e «Rimuovi tutte», che per TalkBack sono azioni, con «Cerca di nuovo» per il
    tocco. Le righe contano i loro arrivi come quelle dei risultati (`Arrivals` di `RecentRows`), chi le fa scorrere manda via la
    tastiera (`KeyboardLeaves`), e il buco del loro menu è grande quanto il loro vetro ne mostra (`Searching.Held.pane`).
- Quello che si trova sta in due posti, da tutte e due le porte (`search/Results.kt`, `search/FoundPane.kt`). Le app
  sono icone sullo sfondo, dove erano le più usate: due righe al più, senza "Mostra altri". Tutto il resto è una lista
  sola su un vetro solo, alto quanto le sue righe, che finisce almeno 12 dp sopra la tastiera: se sono di più scorrono lì
  dentro. Ma 120 dp li ha sempre: dove non ci stanno, coi caratteri più grandi, finisce dietro la tastiera. La
  lista è grande quanto lo schermo, così un dito la muove anche da sotto un riquadro corto, e il vetro è un modificatore
  della lista: si misura insieme a lei, se no il suo bordo arriverebbe un fotogramma dopo le righe, e mentre scorre non
  cambia. Dove sta tutto lo dice `Extent` (con test). Sullo schermo le app stanno anche sopra un conto, che nell'ordine
  di `Group` viene prima: il tasto Vai apre lui. Dove le righe continuano oltre il bordo del vetro non sono tagliate a
  metà parola: sfumano in una striscia di 44 dp, quasi una riga, mai più di un terzo del riquadro, e mai più alta di
  quanto c'è di nascosto (`Extent.fades`), così arrivati in fondo se n'è andata da sé.
- Di ogni gruppo si vedono tre righe, poi "Mostra altri"; di app da scaricare una sola, se il telefono ha trovato
  qualcosa di suo (`few` in `Groups.kt`, con test): quello che uno ha viene prima di quello che potrebbe installare.
  «Mostra altri» (`More` in `Results.kt`) dice in fondo quante righe del gruppo non si vedono, col numero e la freccia ⌄ della
  riga dei passati, disegnati dallo stesso pezzo (`Tally` in `PastRows.kt`, Small Medium `soft`, 6 dp, la freccia di 18 dp): chi
  cerca «domani» con 21 impegni vedeva due righe e «Mostra altri», e non sapeva se dietro ce n'era uno o diciotto (il direttore
  artistico, 28 dicembre 2026). Così sotto le ultime ricerche, sotto le canzoni di un'app di musica e sotto i passati aperti.
  TalkBack: «Mostra altri, 18»; la parola resta un testo suo (`find_more`), che le prove cercano. Gli
  impegni passati non si mescolano a quelli aperti: stanno sotto una riga loro in fondo al gruppo, «Mostra gli impegni passati», che li
  apre sotto di sé, e dove non c'è niente di aperto la scheda è l'ultimo passato (`search/Past.kt`, `impegni.md`). Il
  negozio in cui si aprono è in fondo alla riga del loro titolo. Il web ha il titolo solo dove non è il primo sul vetro: lì
  la sua riga dice già dove cerca, ma sotto le righe di un gruppo sembrava una di loro (sotto "Impostazioni di Android"
  un'altra pagina, sotto "Mostra altri" un'app da scaricare). Quando ha il titolo le proposte che vengono dopo di lui («Cerca
  anche nei contatti»…) ne stanno lontane quanto un gruppo, 20 dp e non 12, o sembrerebbero anche loro del web.
  Un gruppo sta 20 dp sotto quello di prima. Sotto «Mostra altri» (o la riga dei passati), che ha già posto sotto di sé, un gruppo
  col titolo sta a 8, e così «Mostra risultati dal web»; la riga di una nota no, che il titolo non ce l'ha: a 8 restava al passo
  delle righe sopra e sembrava una riga in più degli impegni o del web. Sta a 20, come dopo ogni altro gruppo (`over` in
  `Results.kt`; il direttore artistico, 28 dicembre 2026; `together-new-note`).
- I segni all'inizio delle righe sono nel colore del testo e di nessun altro, e così la lettera di un'app da scaricare,
  senza un segno sopra: che si scarica lo dice già il nome del gruppo. Una pagina delle Impostazioni ha l'icona di quell'app
  (`Search.settings`), e un ingranaggio nostro dove non c'è: i due cursori sono il segno in fondo al campo.
- Quello che apre il tasto Vai ha sotto un fondo dell'inchiostro, e nessun colore: il 10% dove quello che ha sotto è scuro,
  il 6% dove è chiaro, che di più è una scatola grigia (`Theme.marked`; per un'app, che sta sullo sfondo e non sul vetro,
  `markedApp`). Quella riga non ha il filo sopra né sotto, e il suo segno non ha la sua tessera: sarebbe una scatola nella
  scatola. Vale per ogni riga accesa, anche quella tenuta dal suo menu (`Searching.lights`). Lì la scritta piccola ha
  l'86% dell'inchiostro, e tutto quanto su un velo, dove con l'86% starebbe a 4,1:1 (`Theme.softMarked`,
  con test).
- Le parole di quello che una riga fa non si tagliano mai, nemmeno coi caratteri più grandi: la riga cresce
  (`Found.saysWhatItDoes`, con test). Sono le azioni delle app e quelle di myGlass: cercare quello che si è scritto sul
  web, in un negozio o con Wikipedia, chiamare un numero, copiare un conto, aprire lo spazio privato. Al 200% «Cerca “monte
  bianco” sul …» e «Scegli un mot…» non dicevano niente. I nomi, di persone, file e pagine, si tagliano su una riga, quelli
  di una casa su due. Quelle parole, e quello che hanno sotto, vanno a capo a righe pari (`even` in `Results.kt`,
  `LineBreak.Heading`, come `Detail` delle pagine), e così il titolo e la riga sotto di `ListenRow` e delle proposte: dal 130% in su
  «Android» restava solo sotto «Lo permetti nella pagina di», e già al 100% «in Musica» sotto una riga di myCar.
  Quello che si è scritto, fra le virgolette delle righe che lo ripetono (il web, uno store, «Da ascoltare», una nota, «Manda “…” a
  Wikipedia»), ha 24 segni al più (`short` in `Results.kt`, con `RowWordsTest`): si taglia dove finisce una parola, coi «…» attaccati
  all'ultima, che li porta con sé a capo. Tagliato dove finiva il posto, «set me a timer for 10 m…» si leggeva come metri.
  Mai dopo una parolina (`NEVER_LAST`: articoli, preposizioni, «e», «o», e in inglese “the”, “of”, “for”…), che se ne va anche lei
  finché restano 12 segni: «Accendi la luce della…», «Mettimi un timer di un…», «Sveglia alle sette e…» erano frasi lasciate a metà,
  e al 100% «Cerca “Accendi la / luce della…” sul web» andava su due righe; ora «Accendi la luce…», «Mettimi un timer…», «Sveglia
  alle sette…». Un numero resta, o «alle 15» perderebbe l'ora: “set me a timer for 10…”, «sveglia alle 7 e 30…». Dove ne
  resterebbero meno di 12 segni, come prima di una parola lunghissima, si taglia dove finisce il posto, mai fra le due metà di un
  segno che ne è due, come un'emoji (restava un segno rotto). Quello che finisce già con «…», un punto, una virgola, un punto e
  virgola o i due punti ha solo i «…» del taglio: «aspetta… aspetta……».
  E un numero di quattro cifre al più (ore, minuti, quantità, anni) va a capo con la parola di lettere dopo, come nelle schede degli
  impegni (`quoted`, con `numbersHeld`, che fa anche la riga sotto «Scritta in Note»): al 200% «Cerca “timer 10 / minuti” sul web».
  Le cifre si contano tutte, anche quelle prima di un punto, una virgola, i due punti, una barra o un trattino: «15:00», «1.500»,
  «7.30», «30/12» e «2-3» sono legati, e «-5 gradi» col suo meno. Mai con un altro numero (`numbersKept` di `Plan.kt` lo fa, per le
  schede): legato, «“055 123 4567”» era 206 dp al 200%, più dei 200 della colonna del telefono più stretto, e Android lo spezzava dentro
  un numero; «IT60 X054 2811 1010…» su ogni telefono. Né uno più lungo, né la fine di una parola: per Android sono già un pezzo solo, e
  con la parola dopo non stavano nella riga di un telefono da 360 dp. Un numero di telefono senza spazi, «chiama 3331234567 domani», legato era un pezzo di
  284 dp (da solo il numero ne fa 166); coi trattini o coi punti «“555-123-4567 tomorrow”» 351 e «“333.123.4567 domani”» 308 (da soli
  203 e 191); «“COVID-19 sintomi”» 257, «“windows11 aggiornamento”» 372. Cinque cifre sono già troppe: «“10000 chilometri”» sarebbe
  245 dp, più dei 240 della colonna di un telefono da 360; così «10.000 passi» va a capo allo spazio (`HeldWordsTest`).
  Dopo una lettera e un apostrofo, una cifra sola: «l'8 marzo» e «dell'8 marzo» sono legati, «dell'11» e «nell'800» no, che per
  Android sono un pezzo solo come «COVID-19» (con ' e con ’): legati, «“dell'11 settembre”» era 242 dp e «“nell'800 musicisti”» 256, e
  su un telefono da 360 dp Android li spezzava dentro una parola. Con una cifra il più largo è «“nell'8 settembre”», 237. Il prezzo:
  «l'11 settembre» può andare a capo fra le due parole, come «COVID-19 / sintomi».
  E la parola dopo di dieci lettere al più (il direttore artistico, 30 dicembre 2026), con numero, spazio e parola di 13 segni al più
  (`HELD_MOST`): legati, «17 aggiornamento”» di «android 17 aggiornamento» era 247 dp, «“2026 compleanno”» 265 e «“1/1/26 capodanno”»
  258, e a 360 dp Android li spezzava dentro la parola, «Cerca “android / 17 aggiornam / ento” sul web». Ora, su undicimila frasi
  provate, il pezzo legato più largo è «“2026 novembre”», 233 dp; con 14 segni «“300 compleanno”» sarebbe 248. Il prezzo: «300
  chilometri» e «15:00 dentista» vanno a capo fra le due parole, e ci stanno lo stesso. Il conto comincia dalla cifra: dopo un
  apostrofo «“dell'8 compleanno”» resta legato, 267 dp, ma non si scrive così; «dell'8 dicembre» (228) e «nell'8 settembre» (237)
  ci stanno.
  Il segno della sua unità, «50 €», «20 %», «180 °C», va a capo col numero, anche lungo (`NUMBER_AND_SIGN`): staccato, al 200% «Cerca
  “affitto 750 / € al mese” sul web» cominciava una riga con «€» già a 411 dp; legato, il pezzo più largo è «“1.500.000 €”», 182 dp.
  E il segno prima, «€ 50», va col numero, che allora non si lega alla parola dopo (`SIGN_AND_NUMBER`; il direttore artistico, 30
  dicembre 2026): legato a lei, «Cerca “cena € / 50 stasera” sul web» finiva una riga con «€», e tutto legato «“€ 10 compleanno”»
  sarebbe 251 dp; il pezzo più largo è «“€ 1.500.000», 170. «€1.250 affitto», senza spazio, è legato come «1.250 affitto».
  Cambia solo dove si va a capo: si cerca, e si manda, quello che si è scritto. I controlli
  fanno lo stesso in `quoted` di `preview-release.py`; le foto al 200% di queste righe, con uno store, sono in `web-seen` e
  `web-seen-more` (`prove-controlli.md`).
  «Mostra risultati dal web» ha «dal\u00A0web» legato, “Show results from\u00A0the\u00A0web”: al 200% «web» restava da solo sotto.
  Le file legate delle frasi provate (un timer, una sveglia, numeri di telefono con e senza spazi o coi punti, un IBAN, un milione e
  mezzo, «COVID-19», «dell'11 settembre», «2026 compleanno», «1/1/26 capodanno», un affitto, una spesa e una casa in euro, «Mostra
  risultati dal web») stanno nella colonna di una riga del telefono più stretto (320 dp: 200 di colonna, a 28 dp; `HeldWordsTest`).
  Un numero legato può non starci: «“15:00 domani”» fa 202 dp, e Android lo spezza dove finisce la riga; da 360 dp (240 di colonna)
  sta, e lì `HeldWordsTest` prova «android 17 aggiornamento», «windows 11 aggiornamento» e «treno 18:40 prenotazione», dove
  «aggiornamento”» da solo, 212 dp, in 200 non sta.
  Quello che sente chi si fa leggere lo schermo (`find_web_ask_said`) non va a capo, ed è com'era: i controlli toccano quello.
- Campo e riquadro sono lo stesso vetro, quello su cui si legge (`readable`): del tema, o il velo della Home. Sono
  larghi quanto il dock (`FIELD_SIDE`), e quello che hanno dentro comincia dove cominciano le icone. Dentro non c'è altro
  vetro: l'icona di un'app, nella riga di una sua azione, lì è piatta. Quello che sta su una tessera (i segni, i tasti di
  una riga, che sotto il dito hanno l'inchiostro al 14%) ce l'ha del grigio del tema,
  `Theme.hint`; le iniziali di chi non ha una foto, persona o conversazione, un colore suo (`FaceTint.kt`), il disco calcolato
  sul vetro com'è visto (`Theme.foundOn`): sul velo di una Home, il velo sopra la foto chiara quanto è in tutto (`seenOver`), non
  il solo colore del velo, che su Chiaro girato è più scuro di quello che si vede e il disco non staccava (`FaceTintTest`).
- Il menu di un contatto, di un file, di un'app da scaricare o di un'ultima ricerca comincia dove comincia la riga tenuta, e non è più largo di
  lei. La riga resta accesa finché il menu c'è (`Searching.holds`), e si vede: la lastra ha un buco grande quanto lei, con i
  suoi angoli tondi (`MenuCard` con `round`), come il widget della Home. È lei, e non una copia come quella che di un'app
  sale sopra la lastra: niente immagine nuova. Il buco sta dove la riga era quando il dito l'ha tenuta (`Searching.Held.at`):
  un risultato arrivato dopo che la spostasse lascerebbe lì quello che le è venuto sotto (`search-files` guarda che la riga
  si veda, nitida, e che il menu non le stia sopra). Ed è grande quanto quello che il vetro ne mostra (`Extent.shows`, con
  test): di una riga scorsa oltre il bordo di sopra, o tagliata da quello di sotto, un buco grande quanto lei mostrerebbe,
  accesi, il campo o le app trovate. In fondo si taglia solo se la tastiera non c'era (`Held.keyboard`): il menu la manda via, e il vetro
  scende fin dove può. Il menu si mette da sinistra (`AbsoluteAlignment.TopLeft` attorno a `MenuCard`, che dice il suo
  posto da sinistra): l'elenco va come il telefono, e messo da destra, da destra a sinistra, finirebbe quasi tutto fuori dallo
  schermo (`search-files-rtl`).
- In fondo al campo (`signs` di `Field`) c'è un segno alla volta: a campo vuoto quello che apre la pagina "Ricerca", e
  appena c'è scritto qualcosa, nello stesso posto, una X che lo cancella: cursore e tastiera restano, o tornano. La X non
  chiude. Con la voce accesa e permessa, a campo vuoto, subito prima del segno della pagina c'è quello del microfono, che con una
  lettera se ne va con lui (`VoiceSigns`, `ricerca-voce.md`): quello della pagina resta dov'era. Chi cambia dove cercare da quel segno riscrive quello che cercava. Dove coi caratteri grandi "Cerca app e altro"
  non ci sta il campo dice "Cerca" (`brief`), ma per chi non vede, e per i controlli, si chiama ancora con tutto il nome:
  "Cerca" e basta è il tasto della Home.
- In focus si chiude in quattro modi: tasto Home, Indietro, un tocco dove non c'è niente, tirando giù. Con qualcosa di
  scritto e la tastiera su, Indietro e il tocco abbassano prima quella. A campo vuoto un Indietro solo chiude tutto:
  Android lo dà alla tastiera, e `KeyboardGone` (`home/Focus.kt`, con test) capisce che se n'è andata da quanto è scesa
  davvero, perché un gesto cominciato e annullato la abbassa di poco e la riporta su. E non se n'è andata se al suo
  posto ne viene un'altra, dal tasto che le cambia o da quello che ascolta: quale sia quella di adesso Android lo scrive
  (`DEFAULT_INPUT_METHOD`) prima di togliere quella di prima. Dove è myGlass a mandarla via il cursore si toglie prima
  (`keyboardAway`), o la ricerca se ne andrebbe con lei. Un tocco non chiude fino a 24 dp sotto l'ultima cosa che c'è
  (`untaken`). Nell'elenco Indietro a campo vuoto toglie la tastiera e basta, e un tocco a vuoto non fa niente.
- Senza tastiera una ricerca vuota non serve a niente. Qualunque cosa l'abbia mandata via, un dito che la tira o
  qualcosa che le è venuto sopra (la pagina "Ricerca", il menu di un'app o di quello che si è trovato, la spiegazione di un
  telefono senza calendari, una finestra di Android), quando non c'è più il cursore torna, e la tastiera con lui. È una regola sola, in `home/Library.kt`: una
  cosa nuova che copre la ricerca si aggiunge lì. Aspetta un ottavo di secondo (`Motion.KEYBOARD_BACK`): quel che si è
  toccato può stare aprendo un'altra app, e la tastiera si vedrebbe andare e venire.
- Due tocchi non sono per quello che hanno sotto (`strayTouches` in `home/Stage.kt`): il secondo di due svelti, che
  aprirebbe un'app della Home che sta tornando, o dopo la X la pagina "Ricerca", il cui segno è venuto lì (`gaveWay`); e
  quello di un altro dito mentre il primo ha in mano la ricerca, che con la X le toglierebbe quello che sta scorrendo e la
  lascerebbe a metà strada.
- Una lettera ha due tempi. `Search.now` risponde nello stesso fotogramma: conti, timer e sveglie (`Group.Clock`,
  `ricerca-scrivere.md`), app, azioni, conversazioni, pagine.
  `Search.slow` (contatti, impegni, musica, file, app da scaricare) lavora su altri thread e si ferma alla lettera dopo: chi
  risponde entro 150 ms, o entro mezzo secondo dove un elenco è ancora da leggere (la prima ricerca, quella dopo un minuto
  di riposo: `Search.hasRead`), sta al suo posto, nell'ordine di `Group`. Un posto appena permesso, con le stesse parole già
  scritte, si aspetta fino a 3 s (`patience` in `Groups.kt`): chi ha detto sì vuole quello, e intanto le righe di prima restano.
  Il calendario del telefono può dover ancora partire, e la prima volta conta tutto quello che si ripete in due anni: con
  Android 15 ci ha messo 997 ms, e la giornata chiesta finiva sotto a tutto (`events-asked`). Chi tarda va in fondo a
  tutto, anche sotto le proposte, nell'ordine in cui arriva (`gather`, `Answers` e `pieces` in `Groups.kt`). Niente di
  quello che è sullo schermo si sposta sotto il dito, e nessuna riga dice di aspettare. Sotto la pagina "Ricerca", dove
  nessuno vede le righe, va al suo posto anche chi tarda (`among`): con qualcosa di scritto la apre la riga che propone SMS
  o notifiche dopo un no di Android (`ricerca-messaggi.md`), e lì si accendono altre fonti. Chi deve svegliare un'altra app per
  rispondere, come la casa quando il suo elenco non è in memoria, non lo aspetta nessuno, nemmeno Vai (`Search.aside`): va
  in fondo e basta. Tranne per «accendi la luce» e «dov'è Anna», che sono per lei: lì va tra le lente, aspettata come un posto
  appena permesso (`waitsForHouse`, `ricerca-casa.md`). E così una fonte che non c'era quando è stata chiesta, come le
  notifiche che Android porta tardi: risponde
  senza niente, e quando c'è la si guarda ancora, lei sola (`onceThere`, `ricerca-messaggi.md`).
- Il tasto Vai apre il risultato evidenziato, il primo nell'ordine di `Group`: se subito non c'è niente aspetta che
  abbiano risposto tutti (`firstOf` e `Go`), o al nome di un contatto risponderebbe la riga del web, che c'è sempre. Una
  riga che suona, una canzone o una registrazione, non la apre e non la evidenzia mai: se è la prima Vai abbassa la
  tastiera e basta, e non apre quella che ha sotto, che nessuno ha chiesto. Così una cosa di casa che la sua app non mostra,
  e ogni cosa e stanza della casa sotto la frase di un verbo («accendi la luce veranda»: `byGo(errand)`, `ricerca-casa.md`);
  e non ne comanda nessuna. E la scheda di un impegno nuovo: quello che si è scritto va al calendario solo col tocco. Così la
  scheda di un timer o di una sveglia, che con una tastiera che detta arriverebbe senza che nessuno guardi: sta in `now`
  perché Vai la veda prima delle app: con lei in cima abbassa la tastiera e basta. Così un
  giorno vuoto, e la riga che dice che non c'è un calendario da leggere (`Found.NoCalendar`, `impegni.md`): il suo perché lo
  apre solo un dito, sopra i risultati (`Searching.calendarless`, in `covered`). Una riga di un tipo nuovo lo deve dire in
  `Found.byGo`, che è un `when` senza `else`. Le righe che guardano dentro le app di musica e video («Da ascoltare», «Da
  guardare») Vai non le apre e nemmeno le guarda: fatte delle sole parole, ci sono per tutto quello che può essere un titolo, e
  con loro in cima Vai non apriva più niente, né il web né un'app da scaricare. Le salta, e apre quello che c'è sotto, come
  nella 0.8.1 sotto «Cerca … in:» (`forGo` in `Listen.kt`, `SearchPlayersTest`; controllo `player-go`).
  «in» sta sempre col nome che lo segue (U+00A0 in `find_listen_in`, `find_in_store`, `jot_write_in`, come «sul web»; e in `find_car_all` e
  `find_car_sign_in`, dove anche «in Musica» resta insieme, `RowWordsTest`): con parole lunghe andava
  a capo il nome da solo. I controlli cercano quelle righe lettera per lettera, con lo stesso spazio (`send_to`, `car_row`, `jot_row`,
  `car_all`, `CAR_FAILS`).
  `SearchSpeedTest` guarda quanto ci mette una lettera.
- Una riga vale un tocco solo mezzo secondo dopo che è arrivata dov'è tra le altre, come un tasto di casa (`Arrivals` in
  `Press.kt`, con `LateRowTest`; la guarda `Touched`): chi tarda va in fondo, ma può arrivare dove andava un dito, e le
  notifiche anche secondi dopo. Conta quando il dito è sceso; chi si fa leggere lo schermo o usa una tastiera tocca adesso.
  Il posto è quello nell'ordine delle righe, non sullo schermo: una riga che scorre col dito non si è spostata, una che
  qualcosa arrivato ha spinto più giù sì. «Mostra altri» conta come una riga, e quello che mostra arriva al suo posto. Una
  riga che se ne va e torna, o che c'era prima che la ricerca si chiudesse, è nuova. Le righe vengono tutte dall'elenco di
  `SearchResults` (`pane`), che le conta: una che `Touched` disegnasse da un'altra parte non si aprirebbe mai. Conta anche quello
  che sta tra loro e può crescere o andarsene (`arrivals` in `Groups.kt`, dove un pezzo di un tipo nuovo deve dire le sue righe,
  o sposta quelle sotto di lui senza che si sappia): le proposte, le righe di «Da ascoltare» e «Da guardare», e
  quello che un'app di musica ha detto, con le sue canzoni, che arrivano sopra quello che è venuto dopo di lei. Gli impegni, che
  hanno un fondo loro (`EventGround`), chiedono allo stesso modo (`seesDown` e `cameFor`, accanto a `Touched`). Un gruppo che
  dice da sé cosa mostra ha le sue chiavi (`own` in `arrivals`): gli impegni, con la riga dei passati, che conta come una riga
  e chiede anche lei, e quelli che apre sotto di sé, che arrivano al loro posto e spingono giù il resto. I tasti in
  fondo a una riga (scrivere o chiamare un contatto, la freccia di una persona) non hanno questa regola; quelli della casa
  la loro.
- Quello che c'è da sapere di una fonte sta in un punto solo, `Search.source` (un `when` senza `else`): chi la deve
  permettere e come glielo si chiede (`Asking`: nessuno, una domanda o una pagina di Android, un'altra app), cosa tiene
  in memoria (`Memory`: quando si rilegge, quando si butta) e se adesso è permessa. Per farne una: un valore di `Group`, al suo
  posto tra i risultati; la riga in `Search.source`; dove trova, in `now` o in `slow`; la sua riga (`Found`, con `byGo`,
  `Searching.run`, `FoundRow` in `Results.kt`); il titolo e l'interruttore (`ui/SearchScreen.kt`), con quello che trova in una
  riga, a 411 dp coi caratteri normali, e con quello che Android chiede, finché manca, in due al più, in tutte e due le lingue
  (la pagina è un elenco, non un modulo da firmare). Ne ha due anche senza la casa, col nome della sua app, e i nuovi impegni,
  con quello del calendario; quella della musica la legge `music-files`. Le misure, col carattere dell'app, sono state prese
  il 28 dicembre 2026 con PIL e tarate su `music-files-page.png`: 299 dp di colonna accanto all'interruttore, 363 per il
  paragrafo sotto un titolo («Dentro le app di musica», due righe anche lui). Sullo schermo una riga viene dallo 0,7 al 2%
  più larga che con PIL (`player-bad-player-refuses-page.png`, dove quel paragrafo andava su tre): una riga scelta che sta
  sotto i 299 dp di meno di quel 2% non la si scrive, perché in inglese non la vede nessun controllo. Che myGlass legge e basta lì non
  si dice: lo dice una volta sola l'ultima frase della pagina
  (`search_private`), di messaggi e impegni insieme, che non vanno a nessuno «se non lo chiedi tu» (il luogo di un impegno,
  con un dito sulla sua freccia, va alla mappa: `impegni.md`). Del permesso lì non si scrive: finché manca lo dice
  `Sources.asks`, nella pagina e nelle proposte in fondo ai risultati. Lì va a capo dopo i due punti (`offerLines` in
  `Results.kt`, con test): su una riga quello che fa Android, sotto quello che fa myGlass, o cosa si può fare
  (`find_stuck`). Lasciata andare a capo dov'è finita la riga, che ne tiene dai 251 ai 270 dp, l'ultima parola degli SMS
  restava da sola sotto le altre («basta», "them"). La pagina la dice in una riga con quello che la fonte trova, e TalkBack
  legge le stesse parole.
  Senza che nessuno l'abbia scritto sono accese solo quelle di una lista chiusa (`FROM_THE_START` in `Choices.kt`), che
  non chiedono niente a nessuno, e due che vanno con un'altra finché non le si tocca: la musica coi file, e le
  conversazioni con «Azioni delle app», dove stavano fino alla 0.5.0. Una che manca in `search.json`, o che questa versione non
  conosce, non accende mai niente. I nomi di `Group` sono in quel file: non si cambiano. Spenta, una fonte non chiede niente
  ad Android, nemmeno all'avvio (chi legge aspetta il file: `Remembered.known`), butta quello che teneva, e le sue righe se
  ne vanno subito (`Shelf.turn`, `without`).
- Le canzoni (`Songs.kt`, pura, con test) si trovano per titolo, artista, album, e per i nomi del file e della cartella.
  Vengono da `MediaStore.Audio.Media`, che con l'accesso a tutti i file si legge intero, con gli stessi numeri dei file,
  e senza `READ_MEDIA_AUDIO`; senza quell'accesso ci sono solo suonerie, sveglie e avvisi (visto nell'emulatore, con
  Android 15 e 17). Per Android è musica tutto quello che non sta nelle cartelle di suonerie, registrazioni e simili,
  anche un vocale arrivato in una chat: qui è una canzone solo se sta in `Music/` o se dice chi l'ha fatta (`isSong`), e
  il resto resta tra i file. Dove una canzone non dice il suo album Android mette il nome della cartella, e a una che non
  sta in nessuna quello della radice, "0" o il numero della scheda: non si mostrano (`Tags`). Con la musica spenta e i file
  accesi le canzoni sono file.
  Accese tutte e due, dai file va via solo quella che la Musica trova con le stesse parole: "love" è in mylovesong.mp3, ma
  non è una parola di quella canzone, e tolta anche da lì non si troverebbe più. Un errore si perdona solo se quello che è
  scritto non c'è nemmeno tra i file (`findNearly`). Una canzone ha la nota anche tra i file; il resto che si sente, una
  registrazione o un vocale, ha un'onda.
- Le conversazioni (`Chats.kt`, pura, con test; `Shortcuts.kt`) sono le scorciatoie che dicono in che posto dell'app
  portano (`LocusId`), o che Android tiene da parte per una notifica (`FLAG_MATCH_CACHED`: spesso ci sono solo lì), o che
  hanno la categoria delle conversazioni. Ognuna c'è una volta, anche se la sua app la pubblica in due modi, come fa
  Telegram, e non sta anche in «Azioni delle app». Si trovano per nome: di quello che c'è scritto Android non dice niente.
  Una che c'è solo perché Android la tiene ancora si mostra finché la sua app ne pubblica un'altra, o qualcosa che ha una
  categoria (`sorted`). Telegram toglie ogni chat che ha un messaggio, e lascia quelle per condividere: così ci sono tutte. Con
  un codice suo non lascia che "Nuovo messaggio", e di un'app bloccata Android 17 dà solo quello che tiene: allora non si
  vede il nome di nessuno (letto nei sorgenti, e provato con l'amica).
  La foto si disegna fuori dal main thread, una alla volta, grande quanto la riga. Una data solo per indirizzo non si
  chiede (`pictureBy` in `apps/Pin.kt`): Android la leggerebbe intera qui dentro, 576 MB per una di 12.000 × 12.000 punti
  (visto nell'emulatore), e la sua app saprebbe che la sua riga è sullo schermo mentre qualcuno scrive. Signal, Telegram e
  Messaggi non fanno così (letto nei loro sorgenti). Al suo posto ci sono le iniziali, solo di parole che cominciano con
  una lettera (`initials` in `Names.kt`): chi si chiama come un numero di telefono ha un segno. Sono disegnate come quelle di
  un contatto, su un colore suo (`TintedInitials`, `FaceTint.kt`), e così il segno: la chiave è l'app con l'id della
  scorciatoia, che restano se il nome cambia.
- Dentro le app di musica e video (`MusicApps.kt`, `PlayerLink.kt`, `PlayerCovers.kt`, `PlayerBlock.kt`; le regole in `Players.kt`,
  `Listen.kt` e `PlayerPages.kt`, pure, con test): sono quelle che per Android hanno il servizio `android.media.browse.MediaBrowserService`, aperto a tutti,
  firmate da un certificato solo e che si possono aprire, con la schermata che cerca l'elenco delle app (`offered`): Android
  ha servizi suoi che nessuno chiama app di musica, come quello del Bluetooth, senza icona. Una accesa che non si apre più è
  come una tolta dal telefono (`keptPlayers`). Nessun pacchetto è speciale, tranne quelli che aprono i loro risultati (sotto). È
  l'unica azione di `<queries>` (`.github/apk_guard.txt`),
  e la libreria è `androidx.media`, quella con `MediaBrowserCompat.search`: niente media3. Finché nessuno tocca, a quelle app
  non arriva niente e non ci si collega: `look()`, in `warm` e nella pagina, chiede solo ad Android.
  - La pagina "Ricerca" (`pagine.md`) ha "Dentro le app di musica e video" solo se ce n'è una, nel gruppo «Musica, video e
    file», sotto i suoi interruttori; il motore di ricerca e lo store stanno in «Web e store», sotto i loro (chi ha appena acceso
    il web lo trova subito sotto); poi «Casa», «Scrivi le note in», dove c'è da scegliere, e in «Cosa ricorda» «Tieni la
    ricerca» e «Ultime ricerche» (le chips, una riga di `Small`, e sotto, quando ce n'è qualcuna, «Rimuovi tutte»), "Più usate"
    (allo stesso modo: la frase a tutta larghezza, e sotto, a sinistra, «Dimentica» se ce n'è qualcuna) e la frase sulla
    riservatezza. Prima la musica, poi i video, ognuna per nome. Sotto il titolo una
    frase sola dice cosa riceve un'app toccata
    nella ricerca, e a chi può mandarlo; poi ogni app è una riga, il nome e l'interruttore, spenta finché un dito non la accende,
    e sotto il nome come va la sua riga (`Manner` in `Listen.kt`): «Risponde qui», «Si apre sui suoi risultati», e «Non si
    lascia cercare» solo per chi non fa né l'una né l'altra; prima di tutto «Era accesa nella copia: riaccendila qui». La stessa
    frase di quattro righe sotto ogni app, tre volte, era un modulo da firmare. Chi si fa leggere lo schermo sente con ogni
    interruttore cosa riceve quell'app, col suo nome (`heard` di `SwitchLine`). La scelta è in `search.json` e va nelle copie;
    la concessione, col certificato, è in `no_backup/granted.json` con quella della casa (`Grants`: un file solo, che `Keeper` e
    `MusicApps` cambiano ognuno nella sua parte). Da una copia torna spenta, e la pagina dice che era accesa; se l'app non c'è
    più o ha un'altra firma non resta niente (`keptPlayers`).
  - Ogni app accesa ha una riga sua (`Found.Listen`, `ListenRow` in `PlayerBlock.kt`), nel gruppo di quello che suona
    (`VIDEOS` in `PlayerPages.kt`): «Da ascoltare» e «Da guardare» (`INSIDE` in `Groups.kt`), sotto la scheda «Nuovo impegno»
    dove c'è, subito prima di «Da scaricare», e senza app da scaricare prima di «Sul web»; con tre parole o più, o con la scheda
    «Nuovo impegno», sopra di loro c'è la riga della nota (`withJot`, sotto). Fatta delle sole parole, come il web, c'è dal primo fotogramma e non si sposta
    (`insideRows` e `withInside` in `Listen.kt`, con test: con altre parole sono quelle delle parole di adesso, il resto resta
    com'era); sopra «Da scaricare» non conta come qualcosa che il telefono ha trovato (`few`); dei video ce n'è una, poi «Mostra
    altri». La riga: l'icona vera dell'app (o la nota, o il film), «Cerca “maestrale” in Spotify» in Body, con le parole tagliate
    come nella riga del web e mai il resto (`saysWhatItDoes`), e sotto, in Small tenue, cosa fa un tocco o cosa fa l'app: «Si apre
    sui risultati», «Le canzoni arrivano qui» («I video…» per un'app di video), «Chiedo a Xonos…», «Niente con queste parole»,
    «Xonos non ha risposto in tempo», «Non si lascia cercare»; quella riga si legge anche quando cambia da sola (`liveRegion`).
    C'è solo per parole che possono essere un titolo (`sendable`): tre lettere, 40 segni e cinque parole al più, e niente conti,
    numeri di telefono, mail, indirizzi, numeri di più di sei cifre o codici di lettere e cifre. Vai non la apre mai e la salta:
    apre quello che c'è sotto, come nella 0.8.1 (`byGo`, `forGo`). Conta un tocco solo se è ferma da un momento, come la riga del web (`Knock`). Nessuna ricerca
    parte da sola mentre si scrive, nemmeno come scelta.
  - In fondo alla riga di chi per Android suona subito quello che trova per delle parole (`MEDIA_PLAY_FROM_SEARCH`, `playsIn`) c'è
    un tasto tondo come la freccia di una persona: 40 dp sul grigio delle tessere, 48 per il dito, col segno `Glyph.Play`, e la
    stessa regola del tocco. Chi si fa leggere lo schermo lo sente a parte: «Ascolta subito in Spotify». Il tocco apre l'app col
    componente intero, `SearchManager.QUERY` e `EXTRA_MEDIA_FOCUS` `vnd.android.cursor.item/*` (qualunque cosa): come dice Android
    delle app di musica. Non c'è per chi non si lascia cercare. Controllo `player-now`.
  - Finché nessuna è accesa, chi cerca una canzone lo sa dalle proposte: per ultima «Cerca anche nelle app di musica», sotto
    «Le scegli nella pagina Ricerca», col segno della nota. C'è solo se un'app si lascia cercare (non ha detto di no:
    `mayOfferPlayers` in `Players.kt`), se le parole possono andare a un'app (`sendable`), e se le altre proposte le lasciano
    posto: due al più, e non lo toglie a nessuna (`playersOffered` in `Groups.kt`, con test). Contano solo le app di musica. Il
    tocco apre la pagina con "Dentro le app di musica e video" in vista, sopra la barra (`Searching.show(players = true)`): a nessuna app arriva niente, e la
    scelta resta a un dito, lì. Il blocco finisce 12 dp sopra la barra di Android, come in `Fold`: la pagina continua sotto di
    lei, e da sola Compose ne porta il fondo al fondo dello schermo, con l'interruttore dell'ultima app dove comincia il gesto
    Home. Lo stesso fa la riga di una fonte da cui si apre la pagina («Cerca anche nei file»). Tutta la barra anche con la
    tastiera su, che il tocco ha mandato via: mentre il blocco arriva la pagina cresce. La X
    non la propone più: tra i posti da non proporre (`Choices.quiet`) c'è `Players`, che non è il nome di nessun gruppo.
  - Il tocco apre un collegamento su un thread suo, con un `Looper` suo: lì `androidx.media` legge quello che l'app manda, e
    con quella di una ricerca non si ripara da niente (una classe che non conosce, una lista d'altro). Un'eccezione finisce
    il collegamento, mai la Home. 5 secondi per entrare e 15 per rispondere, poi si lascia l'app: Xonos deve prima ricollegarsi
    a Music Assistant, che poi cerca in tutti i suoi servizi, e intanto la riga dice «Chiedo a Xonos…». Una che non risponde in
    tempo, che si stava forse svegliando, la si chiede di nuovo da sola, una volta, e la riga intanto dice ancora che la chiede
    (`askAgain` in `Players.kt`, con test): Xonos tiene la domanda, e alla seconda ha la risposta pronta. Mai a ricerca chiusa:
    con la ricerca tenuta quello che è arrivato resta, e quello che è ancora chiesto si lascia andare quando i risultati se ne
    vanno (`paused` in `Players.kt`, da `Keeping.shows`, con test): ritrovata, la riga è da toccare di nuovo. Nei `rootHints`
    `EXCLUDE_CAPABILITIES`, scritta col suo testo, perché Android 17 non le presti quello che può fare chi è in primo piano.
  - Il patto con Xonos, per i servizi lenti (in `PlayerLink`, solo valori `Boolean`): ogni ricerca dice negli `extras`
    `io.github.sirionero.myglass.AGAIN`, «so chiedere il resto»; un'app che risponde prima di aver sentito tutti i suoi servizi
    segna ogni canzone con `…MORE` (negli `extras` della sua descrizione). Allora quelle si vedono subito, la riga dice «Cerco
    anche negli altri servizi…», e sullo stesso collegamento si rifà la domanda con `…ALL`: quello che arriva va sotto, mai in
    mezzo, senza doppioni per id, 12 al più (`withRest` in `Players.kt`, con test), e la riga torna a «Le canzoni arrivano qui».
    Se il resto non arriva in 15 secondi, o va storto, restano le prime: non è un no. Chi non conosce il patto non lo vede.
    Controllo: `players_said` con `player-parts`.
  - Al più 12 canzoni, solo quelle che si suonano, come testo (`told`); degli `extras` solo il sì di `MORE`, in un punto solo,
    mai `iconBitmap` (lo guarda `SearchPlayersTest`).
    Quello che dice viene sotto la sua riga: tre canzoni (copertina di 40, angoli di 8), poi «Mostra altri», che le mostra tutte per quelle parole; vale per
    le parole con cui è stato chiesto, e con altre se ne va. Quello che sta sotto scende, e un dito che ci arriva in quel momento
    non conta: le canzoni sono nelle chiavi di `Arrivals` (`underRow` in `Listen.kt`, `LateRowTest`). La riga e quello che le sta
    sopra non si muovono. Un secondo tocco lo rifà al suo posto. Di una risposta che il suo posto non l'ha più
    (altre parole, un secondo tocco, l'app spenta) non si legge niente: né le canzoni, né un no, né le copertine (`awaits` in
    `Players.kt`, con test; chi guarda e chi legge tengono lo stesso lucchetto, `answering`). Spenta nella pagina, l'app la si
    lascia subito: quello che le si chiedeva si ferma, e quello che aveva detto se ne va con le sue copertine (`turnedOff`;
    una che si sta già leggendo finisce, entro 1,5 secondi, e non si tiene). Una canzone che sta per suonare va avanti, come
    quando la ricerca si chiude.
  - Chi rifiuta o non sa cercare (non fa entrare, risponde con un errore o con quello che non si legge, ha un'altra firma) non
    lo si chiede più finché non lo si spegne e riaccende. Non lo si dimentica con la ricerca: `drop` viene anche col campo
    svuotato, che è la strada per la pagina. Se ha un'activity per `MEDIA_SEARCH` la sua riga si apre lì con le parole, col
    componente intero, e dice «Si apre sui risultati», come la pagina «Si apre sui suoi risultati». Senza, per le parole a cui ha
    detto di no la sua riga resta dov'era, più chiara, con «Non si lascia cercare», e un tocco lì non fa niente (TalkBack: «X:
    non si lascia cercare»): andando via avrebbe fatto salire sotto il dito quello che c'è sotto (`inRow` in `Players.kt`, con
    test; controllo `player-stays`). Con altre parole non ha una riga.
  - Chi apre da fuori una pagina dei suoi risultati non si chiede mai (`RESULTS_AT` in `PlayerPages.kt`, una tabella di dati: un'app
    in più è una riga, e il suo nome in `VIDEOS` se è di video). Spotify, che col suo `MediaBrowserService` fa entrare solo chi è
    nella sua lista, con `spotify:search:` e in riserva `https://open.spotify.com/search/`: il «content linking» della sua
    documentazione; librespot legge `spotify:search:` come il contesto di una ricerca di Spotify (`AbsSpotifyContext`), e una
    copia pubblicata del manifesto di Spotify (1.1.1, in un insieme di dati di ricerca su GitHub) ha i filtri per lo schema
    `spotify`, per `open.spotify.com` e per `MEDIA_PLAY_FROM_SEARCH`. YouTube e LibreTube con
    `https://www.youtube.com/results?search_query=`: LibreTube lo scrive nel suo manifesto («search prefix»), di YouTube lo
    fanno i launcher che lo aprono lì (`Shell$UrlActivity`), senza una sua pagina che lo dica. Vale solo se Android dice che
    un'attività sua, esportata e senza permesso, apre quell'indirizzo, chiesto col suo pacchetto in `look()` con parole di
    nessuno (`resultsIn`). Chi è nella tabella e non ha un servizio c'è lo stesso, per i soli risultati (`musicApps`): il suo
    pacchetto si vede per la `<queries>` delle app con un'icona, e il suo collegamento non parte mai (`PlayerLink`). Allora dal
    primo momento la sua riga dice «Si apre sui risultati» (`PlayerApp.opens`), e non cambia sotto il dito; un tocco la apre lì
    col componente intero, con le parole scritte come in un indirizzo (`WebPlaces.encoded`) e la «/», che lascerebbe la pagina
    vuota, diventata uno spazio (`resultsFor`). Nella pagina non dice mai «Non si lascia cercare», e `ask` non la chiede nemmeno
    se qualcuno lo chiamasse (`browses`). Non provato su un telefono: l'amica non ha il pacchetto di Spotify né quello di YouTube.
  - I servizi di myCar (`search/CarSongs.kt`, puro, con `CarSongsTest`; le domande in `KinDoor`, quello che si sa di myCar in
    `Family`; il patto in `docs/SOURCES.md`): una riga per servizio, mai due (`carRows`). Quello la cui app (`app` di `hello`) è
    sul telefono è la riga di quell'app, col suo nome e la sua icona: accesa com'era, spenta senza il tasto tondo (che
    manderebbe le parole all'app), o un'app qualunque del telefono; senza app è una riga sua col nome del servizio, l'icona della
    porta o l'iniziale, sempre sulla tessera grigia del tema (`Theme.hint`, come la nota e il film): un'icona coi bordi trasparenti,
    come il cuore di Deezer, sul velo galleggiava sola in una colonna di tessere. La chiave è `mycar <id>` (`PlayerApp.key`), firmata
    come myCar, che è quindi l'app delle ultime ricerche.
    L'icona myCar la va a prendere la prima volta che gliela si chiede, e ce l'ha qualche secondo dopo: finché la riga c'è la si
    richiede dopo 3 e altri 10 secondi (`askedAgain` con `ICON_AGAIN` di `PlayerBlock.kt`), o la prima ricerca dopo il sì avrebbe
    solo lettere. Ogni domanda sveglia myCar, che va sul sito di quel servizio: così una che non arriva mai (YouTube, nelle prove)
    `Family.icon` la chiede a ogni tentativo e a ogni ricerca finché una risposta vuota non arriva almeno 10 secondi dopo la
    prima (`ICON_FETCH`, il tempo che myCar ha avuto per prenderla: dentro quei 10 secondi una ricerca chiusa, la porta lenta o
    niente rete non dicono ancora niente; dopo sì: `difetti.md`), e da lì non per un'ora (`ICON_REST`), e la riga ha l'iniziale:
    se no il sito vedrebbe il momento di ogni ricerca, senza che nessuno abbia toccato niente. Passata l'ora si ricomincia allo
    stesso modo. Sono poche domande: 0, 3 e
    13 s se la riga resta, o una sola in più alla ricerca dopo. Il segno ha due tempi, la prima risposta vuota e l'inizio del
    riposo (`IconMissed`, con `iconDue` e `iconMissed` in `CarSongs.kt`, con test); l'orologio tornato indietro la richiede. Il
    segno è per servizio, non per misura, solo in memoria, sull'orologio che va dall'accensione; se ne va quando l'icona arriva, e
    tutti col sì della scheda o con l'interruttore riacceso, dopo che la porta l'ha saputo: lì myCar comincia appena a prenderle.
    Una risposta chiesta prima di quel momento non segna niente (`cleared`): le domande vanno su `Dispatchers.IO`, più righe
    insieme, e quella vuota della scheda, che prima del sì ha solo le icone che myCar ha già, farebbe tacere le righe dopo.
    Controllo `car-rows`: quella di Deezer, che l'amica non dà mai, si chiede tre volte con la riga sullo schermo (che resta fino
    al terzo tentativo, perché Vai può chiudere la ricerca), e la ricerca dopo, passati 36 secondi, non la chiede.
    In ogni gruppo vengono prima quelli che portano qui quello che trovano, poi gli altri, ognuno per nome: conta quello che sanno
    fare (`answers` del servizio, se no `browses` dell'app), non se hanno appena detto di no, così in una ricerca aperta niente si
    sposta. Per nome soltanto, dei video si vedeva RaiPlay, che si apre sui risultati, e YouTube stava dietro «Mostra altri».
    Sotto: «Le canzoni arrivano qui, con myCar» («I video…»; `answers` 1, `Manner.Answers`) o «Si apre sui risultati» (0: un
    tocco chiede e apre la `page` che la porta dà subito). Le regole del tocco sono quelle di sempre (`sendable`, `Knock`, mai Vai),
    una domanda alla volta: altre parole, un'altra riga o la ricerca che se ne va la fermano (`stop`, mandato solo se ce n'è una
    alla porta, per non svegliare myCar), e la riga torna a dire quello che diceva. Fermata da un'altra riga (`stopped` in
    `CarSongs.kt`, con test) quello che le è venuto sotto dal tocco resta, «Tutti i risultati» compreso: andando via tutto quello
    che c'è sotto saliva di una riga, e la riga appena toccata saliva sotto il dito (controllo `car-wait`, foto `car-wait-other`); di
    una domanda lasciata non si legge niente (`stillAsked`). La ricerca che se ne va la ferma per la stessa strada delle app,
    quando nessun riquadro mostra più i risultati: `MusicApps.pause` se la ricerca si tiene, se no `drop` (`Keeping.shows`); con
    un'altra Home che li mostra la domanda resta sua. Si aspetta 15 s (`CAR_ANSWERS`), da un thread per domanda. Mentre aspetta la
    riga dice chi è chiesto, col nome che Android dà a myCar: «Chiedo a Spotify con myCar…» (`find_car_asking`), non «Chiedo a
    Spotify…» come un'app di musica, perché a Spotify va myCar, nella sua pagina web.
    Un secondo tocco sulla stessa riga, per le stesse parole, non ricomincia (`asksDoor` in `CarSongs.kt`, con test): mentre myCar è
    chiesto la domanda e l'attesa vanno avanti, e la riga dice ancora che chiede (fermarla e rifarla da capo farebbe aspettare di più
    chi tocca di nuovo perché non arriva niente); con le canzoni sotto, o nessuna, non chiede niente e la riga non prende tocchi
    (TalkBack la dice disattivata): sono la risposta per quelle parole, e chiesta di nuovo myCar ridarebbe la stessa dopo un'attesa in
    cui tutto quello che c'è sotto la riga se ne va. Dopo un errore, uno stop o «non ha risposto in tempo» ogni tocco
    chiede di nuovo, una volta; con altre parole è un'altra domanda. Chi dà solo la pagina la chiede a ogni tocco.
    Quello che arriva è come quello di un'app di musica (tre, «Mostra altri», `Arrivals`), e per ultimo, sotto le canzoni o al
    loro posto, «Tutti i risultati in Spotify», solo parole col segno che si esce (`Glyph.Out`, 16 dp, dopo l'ultima parola e a metà
    della sua riga, anche quando va a capo: `WordsOut` in `PlayerBlock.kt`), che apre `page` (`allShown`: c'è se c'è la pagina, o
    l'app che la apre da sé). Dove l'app del servizio ha una sua ricerca c'è già dal tocco, mentre myCar è chiesto, subito sotto la
    riga: chi non vuole aspettare va lì con le parole, e la domanda si ferma quando la ricerca se ne va (`car-wait`, con «garbino»);
    quando arriva la risposta resta (con la pagina della porta, se c'è), e resta anche dopo uno stop, `off` o `unknown`. Arrivate
    le canzoni scende sotto di loro: è tra quello che sta sotto la riga (`underRow`), e come ogni riga che si è mossa conta un tocco
    solo mezzo secondo dopo (`Knock`); le canzoni, appena nate dove era lei, lo stesso.
    Gli errori: «Spotify chiede l’accesso: si fa in myCar, in Musica», «Il telefono è senza rete», «myCar non ha trovato risposta in
    Spotify» (`no_answer` della porta, e anche un errore che questa myGlass non conosce o una risposta senza niente del patto:
    `CarSays.NoAnswer`), «myCar è in auto, e adesso non cerca»; e «myCar non ha risposto in tempo» / "myCar didn’t answer in time"
    quando dalla porta non è venuto niente (`Heard.Late`, `carHeard`): in 15 s, e anche subito, se myCar muore mentre è chiesta, se
    la sua porta non dà niente o non è più quella trovata (`KinDoor.search`). Ogni volta chi non ha risposto è myCar, che myGlass
    ha chiesto, non il servizio: per questo la riga nomina myCar (`find_player_late` col nome di myCar, decisione dell'art director
    del 29 dicembre 2026); un'app di musica in ritardo resta «Xonos non ha risposto in tempo». Subito o dopo 15 s è la stessa frase:
    per chi guarda conta che myCar non ha dato niente, e un tocco chiede di nuovo. Per il `no_answer` «non ha risposto in tempo»
    sarebbe falso: la porta di myCar 0.8.5 lo dice anche dopo 2,4 s, quando non sa leggere la pagina (con myCar in italiano, a
    ogni ricerca: `per-mycar.md`), e sembra un'attesa finita male. Sotto ognuno «Tutti i risultati», con la pagina che la porta dà anche con l'errore. La riga sotto
    il nome ne ha tre al più, per la prima: al 200% è «Spotify chiede | l’accesso: si fa | in myCar, in Musica», e in due si
    tagliava proprio dove dice dove si fa (`car-seen-letters-200-error`); le altre ci stanno in due. `off` e `unknown`
    rifanno `hello` e le righe di quella ricerca diventano quelle di adesso; `stopped` niente: la riga torna a dire quello che diceva
    prima del tocco, con «Tutti i risultati» dove c'era. Un indirizzo vale solo `https` e a
    un host del suo servizio (`CAR_HOSTS` e `carLink` in `PlayerPages.kt`, dati); una copertina solo alla porta (`carArt`), letta
    come quelle delle app, in 5,5 s; i testi come `told`, dieci al più. Una canzone si apre nell'app del servizio col suo pacchetto,
    se c'è, se no come apre il telefono (`Searching.startAt`). Quello che myCar fa ha la sua ultima risposta a `hello` (id, nome,
    tipo, `answers`, app, e se era pronta) in `no_backup/car.json` (`CarKept`), fuori dalle copie: le righe ci sono dal primo
    fotogramma senza chiedere niente, e si prendono quando la ricerca si apre (`Family.searchOpens`), così in una ricerca aperta
    nessuna riga cambia sotto il dito. La prima lettera chiede `hello` solo se myCar era pronta e l'ha detto più di 10 minuti
    fa, o mai in questa vita del processo (`helloDue`). Senza porta non c'è niente e non si chiede niente. La pagina ha
    l'interruttore di myCar in cima a "Dentro le app di musica e video" («Brani e film dai tuoi servizi»), che dice e cambia quello
    che dice la porta (`allow`), e sotto un'app a cui risponde un servizio «Risponde qui, con myCar» (`carAnswers`); per una che
    suona subito quello che trova (`playsFrom`), che il tasto per suonare subito sulla riga del servizio lo ha solo accesa per la
    ricerca (`carRows`), spenta «Risponde con myCar; accesa, ascolti anche subito», accesa «Risponde con myCar, e ascolti subito»
    (`carLine`, con `CarSongsTest`). È un sì come
    quello della scheda, e finché è spento dice sotto, in un paragrafo suo, quello che la scheda dice sopra il suo tasto
    (`found_private_car`; `more` di `SwitchLine`, lo stesso carattere e lo stesso inchiostro): chi lo accende da lì lo legge prima, e
    chi si fa leggere lo schermo lo sente con quello che myCar riceve. Acceso non c'è più, come la riga in cima della famiglia, che
    torna con lui spento. Controlli `car-songs`, `car-songs-bad`, `car-songs-seen`, con l'amica che fa la porta. La myCar vera, con
    le pagine vere dei servizi, si prova a parte, sul ramo `ci/try-mycar-songs`: a freddo le canzoni di Spotify sono sullo schermo in
    7-8 secondi. Non provato con le app vere dei servizi (un indirizzo di Spotify aperto col pacchetto di Spotify), né con un accesso.
  - Chi non risponde in tempo, o se ne va mentre lo si chiede (il suo processo muore), non ha detto di no (`Heard.Late`,
    `after` in `Players.kt`): un'app può essere lenta una volta, quando parte a freddo o chiede a un suo server, come Xonos a
    Music Assistant. Lo dice la sua riga, «X non ha risposto in tempo», per quelle parole, e un secondo tocco la chiede di nuovo.
  - Un tocco su una canzone apre un altro collegamento: il `MediaController` di Android dal token della sessione, e
    `playFromMediaId`. Si ascoltano solo i suoi avvisi, sul thread del collegamento: un `get…` entrerebbe nell'altra app e
    aspetterebbe. Resta finché lo stato dice che suona, o per 8 secondi, anche a ricerca chiusa; poi non lo tiene più nessuno,
    come quello di una ricerca (`OnItsWay` in `Players.kt`, con test): quello che deve dire alla riga tiene la schermata che
    l'ha chiesto, che intanto può essere chiusa. Se non suona e la riga è ancora sullo schermo (nel riquadro, myGlass
    davanti, niente sopra) si apre l'app come dall'elenco, mai il suo `sessionActivity`.
  - Le copertine vengono solo da un `content://` di un provider della stessa app, come lo dice `resolveContentProvider`
    (`ownCover`: l'indirizzo non conta, un'authority con `@` o `:` no), mai dalla rete. Si leggono con un collegamento che
    Android non tiene (`acquireUnstableContentProviderClient`: se l'altra app cade, myGlass resta), una alla volta per app,
    su thread loro; a 1,5 secondi si chiude tutto, e il resto di quella risposta non si legge. Al più 4 MB e 4096 punti di
    lato, decodificate alla misura della riga, in memoria finché c'è la risposta. Mentre arriva il suo posto ha il filo; una
    che non arriva è la nota sulla tessera, come quella di una canzone senza copertina (`Frame`, `ricerca-web.md`).
  - Per R8 le classi che passano da un'app all'altra tengono il loro nome (`app/proguard-rules.pro`: la libreria non ha
    regole sue), e `Log.i` con un errore in fondo si toglie: `MediaBrowserCompat` lo usa per scrivere le parole cercate
    quando l'altra app muore, e myGlass non lo usa (`SearchPlayersTest`). Nel debug, in quel caso, resta. Lo provano
    `player-ask` e `player-play`, sull'APK della release.
- Le note (`Jot.kt`, pura, con test; `JotBlock.kt`, la riga; `NoteDoor.kt`, dove vanno): quello che si è scritto va, con un
  tocco sulla riga «Scrivi “…” in», in un elenco della casa (`ricerca-casa.md`, il patto in `docs/SOURCES.md`) o in un'app di
  note. **Esce solo con quel tocco, e solo verso il posto che la riga nomina**: mai mentre si scrive, mai con Vai (`byGo` è
  `false`), mai da sé una seconda volta, mai a un'altra app; mai nel log, su disco, in una copia, in un testo d'errore. Resta nel
  campo finché uno non lo toglie, anche dopo che è andato.
  - Dove vanno si sceglie solo con un dito, nella pagina "Ricerca", in «Scrivi le note in» (`NotesBlock`, dopo le app di
    musica): «Nessun posto», com'è all'inizio; gli elenchi della casa, solo con Casa accesa e permessa a quella stessa app, due
    dello stesso nome come «Spesa» e «Spesa (2)» (`namesOf`); «Un elenco di casa» dove la sua app non li permette ancora e
    nessun elenco è scelto, che la apre; le app di note. Dove la casa non permette l'elenco scelto (le note spente, o una casa di
    prima delle note) il suo chip resta acceso, ed è il solo elenco: una scelta con niente di acceso sembra rotta. Sotto i chip
    una frase sola per dove vanno: di quell'elenco, dove si accende o che la casa va aggiornata per lui, e non cosa farebbe un
    tocco (`listChips`, `opensHouse`, `notesSays`, con test). Dove la casa non lascia entrare myGlass, o non è pronta
    (`HouseLine.Shut`, `NoteHouse.Closed`), degli elenchi non si dice niente, perché prima va accesa la casa e lo dice la sua riga:
    niente «Un elenco di casa», niente «ripeti la scelta qui», e dell'elenco scelto solo «Plancia non lo permette ancora: per
    scrivere in Spesa, accendi Casa qui sopra.», mai l'interruttore delle note. Il blocco c'è solo se c'è qualcosa da scegliere o da dire
    (`choosable`). La scelta è in `search.json` (`Choices.notes`: `house`, il pacchetto, o vuota per nessun posto) e va nelle
    copie; la concessione è in `no_backup/granted.json` (`NotesTo` in `Grants`): l'app con la sua firma e, di un elenco, l'id,
    il nome dato dalla fonte, quello mostrato e quante lettere prende. Da una copia torna la scelta e basta: la pagina dice
    «Nella copia le note andavano in un elenco di casa: ripeti la scelta qui.», o col nome dell'app (`copiedTo`), e la riga
    non c'è finché un dito non sceglie (`copiedNotes`, `keptNotes`). Spenta Casa, andata l'app o
    tornata con un'altra firma, non resta niente. Gli elenchi la pagina li chiede quando si apre e quando si torna lì
    (`RESUMED`), solo a una fonte che ha detto `notes`: un elenco che ha cambiato nome lo prende senza dire niente, uno che non
    c'è più non è più scelto.
  - Un'app di note è chi risponde a `CREATE_NOTE`, o chi prende un testo (`SEND`, `text/plain`) ed è tra le note dell'elenco di
    F-Droid (`fdroid.tsv`, la categoria "Note", letto di nuovo solo quando cambiano le app che prendono un testo: `inNotes`): nessun
    elenco scritto a mano. Conta quello che Android dà, cioè quello che è
    acceso adesso: `enabled` di un'attività dice il manifest, e un'app che la accende dopo (l'amica) sparirebbe. Si apre col
    testo, col suo componente, solo quella scelta e firmata come allora, mai con la scelta di Android (andata via, o tornata con
    un'altra firma, mentre la ricerca è aperta: il tocco lo dice con un avviso, come le altre righe, `sayNotOpened`); con `SEND` se lo prende,
    come le altre righe che aprono un'app, e la ricerca si chiude. Finché l'app non è davanti la riga resta lì e dice lo stesso:
    la apre solo il primo tocco, di un dito o di chi si fa leggere lo schermo (`Jotting.opens`), finché non cambiano le parole o
    la ricerca non si chiude: un'app come Notally fa una nota nuova ogni volta che si apre col testo.
  - La riga (`Group.Jot`, nell'ordine di `Group` dopo il web e i negozi; `Found.Jot`) sta in fondo, sotto il web, solo dove le parole
    possono essere un titolo, due che non scrivono un impegno («bohemian rhapsody»): lì all'utente la musica interessa di più. Con tre parole o
    più (`threeWords`) o con la scheda «Nuovo impegno» sta subito sotto quello che il telefono trova, dopo i file e sopra «Da
    ascoltare», «Da guardare», le app da scaricare e il web (`withJot` in `Listen.kt`, accanto a `withInside`, con test in
    `SearchPlayersTest`; i due direttori artistici e il coordinatore, 28 dicembre 2026). È quella delle sole parole (`last`, come la
    fa `Search.last`), e così c'è dal primo fotogramma come «Da ascoltare»: quando le parole arrivano tutte insieme (una ricerca
    recente, un incolla, la voce) quello che le fonti lente avevano trovato era per nessuna, e aspettandole arrivava 150-500 ms dopo
    la musica e la spingeva giù di una riga (punto 52 di `after-0.9.md`; il test «three words that come all at once…», che
    senza `last` non passa). L'enum non cambia: Vai non la apre mai,
    anche sopra il web (`forGo` la salta, `firstOf` guarda nell'ordine di `Group`), la riga accesa resta quella del web, e le app
    da scaricare sotto di lei sono quante erano (`few`). Chi arriva tardi resta sotto a tutto. La proposta «Fanne una nota» resta
    fra le proposte. La riga c'è per due parole o più senza un'app o un
    conto in cima (`writes`), e solo con un posto scelto; per un elenco, solo se la fonte non ha detto di non avere le note
    (`Gate`). Non c'è, e nemmeno «Fanne una nota», dove la testa della voce ha capito una frase della casa e Casa è accesa, come
    sotto un timer e una sveglia (`mayJot` in `Writes.kt`, dalle sole parole e con la lettera: niente si sposta quando la casa
    risponde): sotto «Ehi, mi accendi la luce della veranda?» c'era «Troppo lungo per Note», un no a quello che nessuno ha chiesto, e
    ora sotto la luce viene il web (il direttore artistico, 29 dicembre 2026); così anche sotto «Chiudi gli occhi», una canzone. Con
    Casa spenta nessuna riga della casa può venire, e la riga resta: «Chiudi gli occhi», «Chiudi la valigia», «Close the deal» la
    perdevano senza niente al suo posto (revisione del 29 dicembre 2026). Resta anche per una cosa da fare scritta come si scrive una
    nota, col verbo all'infinito in testa, anche dopo quello che una voce dice prima (`firstAsked` in `Errand.kt`): «aprire un conto in
    banca», «chiudere il gas prima di uscire», «Ehi, aprire un conto», che la testa legge come la casa; e sotto «dov'è». Le sue parole sono gli stati di `JotRow`, un `when` senza `else` per ogni risposta: «Scrivo…», «Scritta in Note»
    con le parole e «Annulla», «Tolgo…», «Tolta dall’elenco», e «Forse scritta» (o tolta) dove non si sa, col segno del forse
    e sotto dove guardare, «Controlla l’elenco in Home Assistant» (l'elenco è lì: la fonte, Plancia, è la porta; dopo un Annulla
    arrivato tardi «Troppo tardi: toglila in Home Assistant»; «in Home Assistant» non va a capo, U+00A0. Misurate con PIL, al 100%
    stanno in una riga, al 200% sono la seconda di due, e due righe ci sono; al 130% e al 150% (305 e 356 dp, in una colonna di
    290-300) ne prendono due dove con una nota corta ne resta una, e lì si dicono le parole di prima, «Controlla l’elenco» e
    «Troppo tardi per annullare»: la scelta si fa misurando la frase alla larghezza della riga prima di mostrarla (`saysShort`,
    accanto a `linesAfter`), così nessun fotogramma la taglia e nessuno cambia le parole; chi ascolta sente la frase intera. Sopra
    Annulla non vanno mai: lì c'è solo quello che un Annulla non riuscito ha da dire):
    lì un tocco non fa niente, e quella riga, per quell'elenco, nessun tocco la rimanda per un minuto (`Recent`: elenco e
    SHA-256, in memoria), «Riprova tra poco». Quello che si sa prima del tocco lo dice prima (`Before`): troppo lunga, la fonte
    che non accetta questa myGlass, o che non lo permette ancora, e lì il tocco apre la sua app. «L’elenco non c’è più» apre la
    pagina. La riga vale un tocco come quella del web (`Knock`), Annulla come i tasti della casa; le parole cambiano sfumando
    (`Motion.STAND`), e dopo il primo tocco non si abbassa più: niente si sposta sotto il dito. Quello a cui è arrivata
    («Scritta» con Annulla, l'altezza, le righe) lo tengono i risultati, fuori dall'elenco, che dimentica una riga uscita di
    vista (`Jotting`, in `SearchResults`, per le stesse parole verso lo stesso posto); mai `rememberSaveable`, che metterebbe le
    parole in quello che Android salva di una schermata. Coi caratteri grandi il titolo
    ha tre righe, o il nome del posto si taglierebbe, e Annulla sta sotto il titolo, nell'altezza che la riga ha già. Sotto il
    titolo, prima del tocco, due righe (`LINES_BEFORE`: «Elenco di casa, con Plancia» al 200% non sta in una); dopo, quelle che
    il titolo lascia libere di quante i due ne avevano al tocco (`linesAfter`, con `onTextLayout`), e sopra Annulla quello che va
    al posto del titolo ha lo spazio dei due meno quello di Annulla (`linesOverAnnul`): una riga del titolo è più alta di una
    sotto, e la riga non cresce. Verso un'app, due righe. Al 100% è tutto una riga. Per chi
    si fa leggere lo schermo è una cosa sola, «titolo. riga», che si rilegge da sé quando cambia dopo un tocco (`liveRegion`, come
    le righe di casa: prima cambia a ogni lettera, con le parole, e si sarebbe riletta a ognuna), e Annulla un
    tasto suo, che dice cosa toglie e da dove: le parole si tolgono a chi legge una per una, non con la colonna, che coi
    caratteri grandi ha dentro anche Annulla.
  - Chi non ha scelto, per tre parole o più (`threeWords`), ha tra le proposte «Fanne una nota», «Scegli prima dove vanno»,
    dopo i contatti (`OFFERED`): apre la pagina col blocco in vista. Solo dove c'è qualcosa da scegliere (`NoteDoor.offers`);
    la X la toglie (`Jot` in `Choices.quiet`). Delle note non c'è un interruttore: sono accese dall'inizio (`FROM_THE_START`), e
    la scelta è il blocco.
  - Lo provano `jot`, `jot-more`, `jot-fails`, `jot-seen` e `jot-seen-more` con l'amica, e `apps-notes`, col suo nome, con le
    app di note vere (`prove-controlli.md`).
- Quello che un'altra app, o un file, dice di sé passa da `told` (`Told.kt`): solo testo, una riga, 160 segni al più.
- Le parole si confrontano in `Names.kt` e `Find.kt` (pure, con test come tutto quello che non parla con Android):
  l'inizio di ogni parola, senza accenti né segni. Solo tra le app del telefono, che sono poche, si indovina anche
  (`guess`): iniziali, pezzi di parola, un errore da quattro lettere. In un elenco lungo (pagine, azioni, contatti,
  app da scaricare) qualcosa somiglia sempre a quello che si scrive, e niente è meglio di un risultato a caso: tutte
  le parole nella stessa riga, un errore solo in una parola intera da cinque lettere in su, e le parolette ("di",
  "per", "the") non contano. Un errore si cerca sempre e solo se senza non si trova niente.
- Un'app si trova anche col nome inglese, con quello che fa (`AppKind`) e, se è una di quelle di F-Droid, con quello che
  ne dice l'elenco (`installed` in `Listed.kt`): "password" trova KeePassDX. Una pagina delle Impostazioni si trova con
  le parole delle due lingue (`PhonePage`), e solo se il telefono ce l'ha. Le pagine di Android si aprono da sole
  (`alone`): sopra una lasciata aperta lì, Indietro porterebbe a quella e non alla ricerca.
- Tre app di F-Droid su quattro si descrivono solo in inglese. `Meanings.kt` ha le parole italiane con cui si cerca
  un'app e cosa vogliono dire: "bici" trova chi dice "bicycle", solo a parola intera. Una parola che manca è una riga lì.
- Le app aperte di più vengono prima. Il conto è in `no_backup/opened.json` (`apps/Opened.kt`), fuori da
  `settings.json` e dai backup, come le ultime ricerche (`no_backup/recent.json`); dove cercare è in `files/search.json`, che va
  anche in "Tutto in un file", con quanto tenere una ricerca e le ultime (`Choices.keep`, `Choices.recent`): le parole mai.
- File, musica, contatti e impegni sono spenti finché qualcuno non li accende, dalla pagina "Ricerca" o dall'ultima riga dei
  risultati; allora Android chiede (`MANAGE_EXTERNAL_STORAGE`, sulla sua pagina, `READ_CONTACTS` e `READ_CALENDAR`), e tornando
  indietro la ricerca è com'era. Gli impegni li accende anche il sì dato al widget Agenda, se qui nessuno li ha accesi o spenti
  (`Choices.given`, `impegni.md`). Senza permesso la fonte non c'è, e basta: quando Android lo toglie chiude myGlass, che riparte
  senza. Casa la permette la sua app, in una pagina sua. Un APK apre la sua cartella: installarlo vorrebbe un altro permesso.
