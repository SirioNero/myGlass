# Un impegno scritto a parole nella ricerca

- **Meglio niente che il giorno sbagliato.** Dove le parole non bastano si dice la cosa più comune (la si vede prima di
  salvare, nella pagina del calendario), ma dove il giorno può essere un altro non si dice niente.
- **Chi capisce e chi decide sono due.** `Written` capisce tutto quello che può, anche un giorno da solo («dentista giovedì»,
  «meteo domani»), e dice con che cosa lo ha capito (`by`). Se far vedere la scheda lo decide chi la fa (`search/Plan.kt`,
  `release-0.9.md`): qui non si toglie niente per farla contenta.
- Quello che si scrive non esce da qui: niente log, niente disco, niente copia. Esce **solo con un tocco sulla riga** che dice
  dove va, verso l'app calendario del telefono e nessun'altra: `Intent.ACTION_INSERT` su `CalendarContract.Events.CONTENT_URI`
  con gli `extras`. Nessun permesso (`WRITE_CALENDAR` no: salva l'app calendario), nessuna libreria.
- `search/Written.kt` è puro, senza Android, coi test: `WrittenTest` (le regole), `WrittenPhrasesTest` (quasi trecento frasi per
  lingua, di impegni e no), `WrittenExtrasTest` (quello che riceve il calendario, anche quando l'ora salta), `WrittenSpeedTest`.
  Le parole dei giorni sono quelle di `Days.kt` (`DAYS_AFTER`, `WEEKDAYS`): una sola lista per la ricerca degli impegni e per
  questa. La scheda «Nuovo impegno», che fa vedere quello che si è capito, è più sotto.

## Per chi fa la riga

- `writtenIn(typed, now, zone, locale)`: a ogni lettera, anche sul main thread. Null dove non c'è un impegno. `locale` dice solo
  l'ordine di giorno e mese in cifre; le parole sono di italiano e inglese insieme, qualunque sia la lingua del telefono, con o
  senza accenti e maiuscole. Oltre 200 segni (`LONGEST_WRITTEN`) non legge: è un testo incollato.
- `Written`: `title`, `first`, `last`, `begin` (null: tutto il giorno, `allDay`), `end` dove è scritta, `lasts` dove è scritto
  quanto dura, `every` (`Repeat`, con `rule` in RRULE). Ore e date sono quelle dell'orologio del telefono; la notte in cui l'ora
  torna indietro, `secondTime` dice se l'inizio è la seconda volta di quell'ora (`begins` e `extras` lo sanno già).
- `by` (`Clue`), il più sicuro di quello che le parole hanno detto: `Hour` (un'ora scritta, «alle 15», «15:30», «dalle 9», «tra
  due ore»; «stasera» no, è una parte del giorno), `Date` (una data col mese, anche in cifre: «12 gennaio», «12/1», «dal 3 al 10
  agosto»), `Weekday` («martedì», «ogni lunedì»), `FromToday` («oggi», «domani», «stasera», «tra tre giorni»), `DayNumber` («il
  12», «il primo del mese»), `Often` (solo quanto spesso: «ogni mese»). La regola del disegno è `Hour` o `Date`; un giorno da
  solo, solo con una prima parola del titolo che è sempre un impegno (dentista, riunione, cena…; non meteo, orari, farmacia).
- `Written.extras(zone)`: la mappa da dare all'Intent così com'è (`title`, `allDay`, `beginTime`, `endTime`, `rrule`, coi nomi di
  `CalendarContract`, Long, Boolean e String). Di uno tutto il giorno, come Android li scrive (`impegni.md`): le mezzanotti UTC
  del primo giorno e del giorno dopo l'ultimo. Una fine non scritta è un'ora dopo l'inizio, un'ora vera anche dove l'ora salta:
  senza, qualche app calendario la mette all'ora in cui si apre. `ends` di quella resta null, perché la riga non dica una fine.
  La scheda non la dà così com'è al calendario: le dà `given` (sotto).
- Per dire quando nella riga: `begins(zone)` e `ends(zone)` in millisecondi, per un `Event` di `events/` e le sue parole
  (`said`, `Words`): le stesse degli impegni che ci sono già.
- La riga non deve comparire quando quello che si è scritto è tutto il nome di una cosa trovata (un'app, una canzone, un
  contatto): «Saturday in the Park» è una canzone, ma qui è un impegno di sabato. Le parole della ricerca degli impegni
  («impegni domani») qui non scrivono niente.

## La scheda «Nuovo impegno»

- `Group.Plan`, titolo «Nuovo impegno», tra le righe che vengono dalle sole parole (`Search.last`, come il web), ma sopra gli
  impegni trovati, che le restano subito sotto come quello che c'è già: chi scrive un giorno e un'ora vuole segnarlo, e sotto la
  scheda di un impegno, due righe, «Mostra altri» e la riga dei passati finiva a 575 dp dall'alto, con la tastiera su: più giù
  dei 520 che le erano dati (`together-new-high` con Android 17, 28 dicembre 2026). Così sta anche sopra la casa, la musica, i messaggi, le notifiche e i file, che nel
  disegno vengono dopo gli impegni, e sotto le app, le azioni, le conversazioni, le pagine e le persone. Non conta come una cosa che il telefono ha
  trovato (`few`): sotto di lei le app da scaricare sono tre, come senza. Con lei la riga della nota sale subito sotto quello che
  il telefono trova, dopo i file e sopra la musica, i video, le app da scaricare e il web, anche con due parole: chi scrive un
  impegno scrive una cosa da segnare, non un titolo (`withJot` in `Listen.kt`, `ricerca.md`). Vai resta quello di prima: la
  scheda e la nota non le apre. Cambia e se ne va con la lettera, anche se una risposta lenta non è ancora
  arrivata (`ofNow` in `Groups.kt`). Arriva invece come ogni riga nuova, con quello che le fonti lente hanno trovato in tempo
  (`gather`: al più 150 ms dopo la lettera, mezzo secondo dove un elenco è ancora da leggere, 3 s per un posto appena
  permesso), e il web sotto di lei scende: entrata con la lettera, la spingerebbero giù le risposte lente che arrivano sopra di
  lei (`WritesTest`). Un tocco che le cade sopra appena arrivata non conta (`cameFor`). Vuole quattro cose: `writes`
  (`Writes.kt`: almeno due parole, e in cima né
  un'app né un conto: chi cerca un'app non vede una riga in più), un impegno capito e da far vedere (`shown`), l'interruttore
  acceso e un'app che apre un impegno nuovo. Non c'è se quello che si è scritto è tutto il nome di una cosa trovata (`namedIn`:
  un'app, un'azione, una conversazione, un contatto, un impegno o il suo luogo, una cosa di casa, una canzone, un'app da
  scaricare), tra quello che c'è adesso e le risposte arrivate in tempo; una che tarda va in fondo, e la scheda resta: niente si
  sposta sotto il dito. Le regole sono in `search/Plan.kt`, pura (`PlanTest`). Le parole si leggono nel momento in cui sono state
  scritte (`writtenAt` in `SearchResults`, `Search.last(at)`), non a ogni riga che arriva: «tra due ore» non si muove, e una ricerca
  ritrovata dopo mezzanotte (`Left.written`, `Opened.writtenAt`) ha «domani» ancora sul giorno che era, che la scheda dice «Oggi».
- `shown`: con un'ora (`Hour`) o una data col mese (`Date`) sempre; con un giorno da solo (`Weekday`, `FromToday`, `DayNumber`)
  solo se la prima parola del titolo, tolti gli articoli, è sempre un impegno (`ALWAYS`: dentista, medico, visita, esame,
  riunione, cena, pranzo, compleanno, palestra, chiamata…, e le inglesi), e nessuna è una cosa che si cerca (meteo, orari,
  treni, cinema, farmacia); con quanto spesso da solo (`Often`) mai. «Appuntamento» non c'è: con lui Written cerca gli impegni.
  Mai per una sveglia o un timer da mettere, come li dice una voce: «metti la sveglia alle sette», «svegliami alle 7», «imposta
  un timer per le 8», «set an alarm for 7am», «wake me up at 7» (`ALARMS`, con prima solo gli articoli e chi li mette, `SETS`). Non
  sono impegni: quelli che l'orologio mette hanno una scheda loro (sotto, «Timer e sveglie»). Dopo la parola della sveglia,
  saltati gli articoli, un nome è chi va svegliato, ed è un impegno («sveglia Anna alle 7», «sveglia la nonna»: la scheda
  dell'orologio non potrebbe dirlo, e vince quella che porta tutte le parole); una parolina («sveglia per la palestra»),
  «presto», «molto», «prestissimo», «early», «very» (`EARLY_ALARM`: «sveglia molto presto domani alle 6») o niente è una sveglia.
  Non sono nessuno nemmeno le parole gentili ai capi, le stesse che la testa della voce non legge (`polite` in `Errand.kt`):
  «svegliami alle 7 grazie», «per favore metti la sveglia alle 7», «please set an alarm at 7»; con «Timer e sveglie» spento, o
  senza orologio, non sono «Nuovo impegno: Svegliami grazie», e «sveglia Anna alle 7 grazie» resta un impegno. «comprare una
  sveglia domani alle 15» è una cosa da fare, e ha la scheda.
- Com'è (`PlanCard.kt`), sorella di quella di un impegno trovato (`EventCard.kt`), senza fondo: a sinistra l'icona dell'app che lo
  apre, 40 dp, o il segno `NewDay` dove sarà Android a chiedere quale; il titolo con la maiuscola, se la sua prima parola è
  tutta minuscola («iPhone da riparare» resta così, `heading`; al più due righe);
  quando (`PlanWords.said`, a pezzi interi: «Martedì 29, alle 15:00», «Domani, lunedì 28, 09:00 – 10:00», «Martedì 12 – sabato
  16 gennaio», «Ogni martedì, alle 18:00», l'anno solo oltre sei mesi), con le parole dei giorni di `events/`, in un `FlowRow`
  che li stacca quanto lo spazio dopo una virgola nella scheda di un impegno trovato (`SPACE`; di più, si leggono a blocchi):
  dove non stanno le ore vanno sotto, intere, e un pezzo solo più largo della riga, come coi caratteri al 200%, va a capo tra le
  sue parole, mai dentro una, con un numero tenuto alla parola dopo («domenica» «10 gennaio», `numbersKept`); e «Si apre in
  %1$s, già riempito», o «nel calendario», in `soft`. Di quello che si ripete (`repeats`) non dice «già riempito», ma «Si apre
  in %1$s: controlla che si ripeta», in `ink`, come le righe delle note dicono quello che non va: Fossify Calendar la ripetizione
  non la prende (sotto), e per chi la usa quella riga è la sola cosa che evita un impegno salvato una volta sola. Per TalkBack
  è un nodo solo, un tasto che dice «Apri in %1$s»: «Nuovo impegno:
  Dentista, martedì 29 dicembre, alle 15:00. Si apre in Calendario, già riempito» (`aloud`, con la data intera). Premuta come le
  altre righe; un tocco conta mezzo secondo dopo che è arrivata (`seesDown`, `cameFor`), e mezzo secondo dopo quello che l'ha
  aperta (`ran`): il secondo di due tocchi svelti apriva una seconda pagina dello stesso impegno, mentre veniva la prima, e chi
  le salvava tutte e due ne aveva due.
- Vai non la apre e non la evidenzia mai (`byGo` falso): quando è la prima Vai abbassa la tastiera e basta, e il web resta sotto.
- Chi la apre (`EventInsert.kt`): `Intent.ACTION_INSERT` su `CalendarContract.Events.CONTENT_URI`, col tipo scritto
  (`vnd.android.cursor.dir/event`: così non conta chi risponde a `getType`). Android si chiede a ogni apertura della ricerca, in
  `warm`, lontano dal main thread, come per i browser: l'app che Android apre, o l'unica; con più app e nessuna scelta, nessuna,
  e il tocco fa scegliere ad Android. Il nome è quello dell'app, l'icona quella dell'elenco. L'Intent ha il componente dell'app
  che la scheda nomina, e di nessun'altra. Se non ce n'è nessuna non c'è la scheda, e nella pagina "Ricerca" non c'è la riga. Se
  l'app rifiuta o non c'è più lo dice un avviso, come per le altre righe (`sayNotOpened`: nel log solo il tipo dell'errore), e la
  ricerca resta con quello che c'è scritto; aperta, la ricerca si chiude come per ogni risultato. Nessuna voce nuova in
  `<queries>`: le app calendario si vedono già per la loro icona (MAIN/LAUNCHER).
- Cosa riceve (`given` in `Plan.kt`): gli `extras` di Written, col titolo della scheda. Di uno di tutto il giorno non le mezzanotti
  in UTC: le app calendario le leggono ognuna a modo suo, in UTC o sull'orologio, e una fine a mezzanotte come il giorno prima o
  come quello (sotto, in «Cosa sbaglia»). Gli si dà un momento del primo giorno e uno dell'ultimo che sono quel giorno sia in UTC
  sia sull'orologio del telefono, e a nessuna mezzanotte: mezzogiorno in UTC meno metà della distanza da UTC (a Roma d'inverno le
  11:30 in UTC, le 12:30 sull'orologio). Così ognuna ha quei giorni, comunque li legga; la fine è l'ultimo giorno, non quello
  dopo, perché nessuna di quelle viste la toglie.
- «Nuovi impegni» nella pagina "Ricerca", prima di "Sul web": accesa dall'inizio (`FROM_THE_START`), in `search.json` col nome
  `Plan`, e quindi nella copia; sotto dice chi la apre, con le parole della scheda («Come “dentista martedì alle 15”: si apre in
  Calendario, già riempito, solo se tocchi la riga»; senza un nome «nel calendario»: `PlanTest`). Non vanno a capo (U+00A0) le
  parole che stanno insieme: «martedì alle 15», «si apre», «in Calendario» («nel calendario»), «già riempito», «solo se tocchi»;
  in inglese «on Tuesday», «at 3pm», «in Calendar» («in the calendar»), «filled in», «only if you tap». Con «in Calendario»
  legato e «alle 15» no, «15”:» apriva la seconda riga; con quelle due sole, «già» restava in fondo alla seconda, da solo.
  `LineBreak.Heading` vuole le righe pari: con Calendario sono tre, «Come “dentista martedì alle 15”:», «si apre in
  Calendario,», «già riempito, solo se tocchi la riga» (`head-off-page`, con Android 15 e 17); con «Friend» due
  (`plan-off-page`). Lo stesso in «Timer e sveglie»: «di 10 minuti», «lo avvia», «si apre», «lo avvii», «solo se tocchi»; in
  inglese «10 minute timer», «Clock starts it» (chi lo avvia con quello che fa), «opens Clock», «only if you tap». Con le
  lettere grandi il doppio, senza «solo se» e «di 10» legati, «solo» e «di» restavano da soli in fondo a una riga («Come “timer
  di / 10 minuti”: lo avvia / Friend, solo se / tocchi la riga»); ora «Come “timer / di 10 minuti”: / lo avvia Friend, / solo se
  tocchi la riga», e «Nuovi impegni» «Come “dentista / martedì alle 15”: / si apre in Calendario, / già riempito, / solo se
  tocchi la riga». In inglese, senza «Clock starts it» legato, «Clock» restava in fondo alla prima riga; ora «Like “10 minute
  timer”: Clock starts it, / only if you tap the row», e al 200% «Like “10 minute timer”: / Clock starts it, / only if you tap
  the row». «Like» resta da solo sulla prima riga sotto circa 375 dp di larghezza: al 200% «Like “10 minute timer”:» tutto
  legato è largo circa 261 dp, e la colonna è lo schermo meno 112 dp. Si lascia così (revisione estetica del 29 dicembre 2026):
  l'esempio resta intero sulla riga dopo ed è come lo dice una voce; uno più corto («10 min timer», circa 224 dp) starebbe intero
  solo fino a circa 336 dp, e con le dimensioni di visualizzazione più grandi di un Pixel (circa 320 dp) nemmeno quello. In
  italiano l'esempio si spezza già («Come “timer / di 10 minuti”:»). In «New events», al 200%, senza «on Tuesday» legato «on»
  restava in fondo alla prima riga («Like “dentist on / Tuesday at 3pm”: opens / …»); ora «Like “dentist on Tuesday / at 3pm”: opens / in Calendar, filled in, / only if you tap the row», e
  come Android ha le lettere la riga è la stessa di prima. Le foto: con le lettere grandi il doppio `head-seen-more`, in inglese
  `head-seen` (anche con le lettere grandi il doppio, `prove-controlli.md`). Spenta, la scheda non c'è.
- Sull'APK la provano `plan` (l'amica come calendario, che dice tutto quello che le arriva), `plan-seen` (le foto), `plan-more`
  (due tocchi svelti, una pagina) e, solo col nome, `apps-calendars` (i calendari veri): `prove-controlli.md`.

## Timer e sveglie, e le altre frasi della testa della voce

- `search/Errand.kt`, puro, coi test (`ErrandTest`: le regole e ventimila frasi a caso, che non cadono e non tardano;
  `ErrandPhrasesTest`: cinquanta frasi e più per ognuna, come le dice la gente e come le hanno scritte Whisper, myCar e Home
  Assistant, e quelle che sembrano e non sono; `SearchSpeedTest`): `errandIn(typed, at, zone, locale)` dice cosa chiede quello
  che si scrive, a ogni lettera, letto quando è stato scritto (`writtenAt`) come la scheda dell'impegno: `Where(who)`,
  `Turn(verb, what)`, `Timer(seconds)`, `Alarm(day, time)`, o null. Il disegno è `.claude/compiti/design-1.0-head.md`; le due
  frasi della casa, «dov'è X» e «accendi X», sono in `ricerca-casa.md`.
- Si legge con `wordsOf`: maiuscole, accenti, apostrofi e i segni non contano, né «per favore», «per piacere», «please» in testa
  o in fondo, né «grazie», «grazie mille», «thanks», «thank you» in fondo. La forma apre la frase: «di dov'è Anna» non è niente.
  Oltre 200 segni (`LONGEST_WRITTEN`) niente, e niente con due ordini, che nessuno sa quale sia: una parola che comanda dopo
  «e», «ed», «poi», «and», «then» o dopo un segno («accendi la luce e spegni la tv», «dov'è Anna? Accendi la luce»). La X è il
  resto, senza l'articolo in testa; un articolo o una parolina da sola non è una X («dov'è il», «where to eat»).
- **Come le chiede una voce** (29 dicembre 2026; `ErrandPhrasesTest`, «as a voice asks them» e «what a voice says before them»): le
  parole che una voce dice prima (`OPENINGS` in `Errand.kt`: «ehi», «ok», «okay», «senti», «ascolta», «allora», «dai», «bene», «va
  bene», «ecco», «ciao», «scusa», «perfetto», «sì», «no», «ehm», «eh», «hey», «hi», «so», «well», «alright», «all right», «yes»,
  «listen», «um», «uh», anche più d'una) non contano dove il resto è una delle quattro: «Ehi, accendi la luce in cucina», «Ok, spegni
  la tv», «Senti, dov'è Anna?», «Hey, turn on the kitchen light», «Ok, set a timer for 10 minutes». Dove il resto non lo è, la frase
  resta com'è e si cerca come sempre: «Ehi», «Senti», «Ok», «Hey Jude», «Ok Google», «Senti chi parla» non chiedono niente, e chi si
  chiama Ok o Senti si trova («dov'è Ok?», «accendi Senti»). Davanti a una sveglia o a un timer senza verbo (`UNSAID`: «sveglia»,
  «alarm», «timer», anche dopo un articolo, «nuova» o «mia») vanno solo con un segno dopo, come Whisper le scrive (`openingOf`, anche
  in `unopened`): «Sì, sveglia alle 7», «No, sveglia alle 7», «Allora, la sveglia alle 7», «Allora, timer di 10 minuti» sono la
  sveglia e il timer; senza, sono parole della frase, e un impegno: «Si sveglia alle 7» (qualcuno si sveglia), «No sveglia alle 7»,
  «Senti la sveglia alle 7?», «Ecco la sveglia alle 7» (revisione del 29 dicembre 2026; prima davano la sveglia). Così anche
  «Allora sveglia alle 7» e «Allora timer di 10 minuti» senza virgola non sono più niente dell'orologio. Le parole gentili dopo
  quello che una voce dice prima lo staccano come un segno, perché non sono parole della frase: «Sì grazie sveglia alle 7», «Ehi per
  favore sveglia alle 7», «Hey please alarm at 7» sono la sveglia. Una seconda parola di quelle, dopo una con la virgola, va solo con
  un segno anche lei: «Ok, allora, sveglia alle 7» è la sveglia, «Ok, allora sveglia alle 7» l'impegno «Ok, allora sveglia», come
  «Ok, no sveglia alle 7» e «Sì, si sveglia alle 7», che una sveglia non sono (`ricerca-voce.md`); col verbo resta tutto com'era
  («Allora svegliami alle 7», «No, svegliami alle 8»), e «ok» e «okay» non contano dovunque in una sveglia e in un timer (`KIND`: «Ok
  sveglia alle 7» è la sveglia). Come si chiedono: la casa con «puoi», «potresti», «mi/ci puoi», «mi/ci
  potresti», «can/could/would/will you» davanti al verbo all'infinito o com'è («Puoi accendere la luce in cucina?», «Potresti
  spegnere la luce?», «Can you turn off the TV?»), e con «mi» o «ci» davanti al verbo detto a chi lo fa («Mi accendi la luce in
  cucina?», «Mi spegni la tv?», «Ci chiudi le persiane?»); dov'è con «sai», «mi dici», «dimmi», «mi sai dire», «sapresti/puoi/
  potresti dirmi», «tell me», «can/could you tell me», «do you know» davanti, e in inglese «is» o «are» in fondo («Sai dov'è
  Anna?», «Mi dici dov'è Anna?», «Dimmi dov'è Anna», «Could you tell me where Anna is?», «Do you know where Anna is?»); un timer e
  una sveglia anche con «fammi», «mi fai», «mi faresti», «mi metteresti», «crea», «nuovo», e voluti (`WANTS`: «vorrei», «voglio», «mi
  serve», «mi servirebbe», «I need», «I want», «I'd like», «can I get», «could I have»): «Fammi un timer di 10 minuti», «Mi fai un
  timer di 5 minuti?», «Vorrei una sveglia alle 7», «I need a timer for 10 minutes», «Can I get an alarm at 7?». Due ordini restano
  niente anche chiesti («Puoi accendere la luce e spegnere la tv?», «Mi accendi la luce e mi spegni la tv?»). Restano fuori, e si
  cercano come sempre: «Mi metti in contatto con Anna» e «Sai che ore sono?» (non sono una delle quattro, e non scrivono un impegno),
  «Dimmi di accendere la luce», il condizionale dei verbi della casa («Mi spegneresti la luce?»), e chi è chiamato per nome prima
  della virgola («Senti Luca, accendi la luce», «Ok Google, svegliami alle 7»: non è detto a myGlass). Cose strane ma innocue: «Sai
  accendere la luce?» ha la riga della luce con «Accendi», che parte solo con un dito; «Mi dici dove sei?» cerca «sei» tra le
  persone, come «dove sei» da sempre.
- **Timer**: `[attiva | imposta | metti | avvia | fai partire | attivami | impostami | mettimi | avviami] [un | il] [mio] timer [di |
  da | per | a] D`, `[set | start] [me | up] [a | my] timer [for | of] D`, `[set | start] [me | up] [a] D timer`: come per la
  sveglia, tra chi lo mette e la sua parola ci possono essere per chi e di chi (`WOKEN`, `MINE`, con «mio» e «miei»: «set me a
  timer», «set up a timer», «set my timer», «metti il mio timer»). «metti il mio timer alle 8» e «set my timer at 8» non sono
  niente, e nemmeno un impegno (`Written.alarm`); «mio» e «miei» contano per la sveglia solo prima della sua parola: «sveglia per i
  miei alle 7» è la sveglia di altri, e non ha scheda, come «sveglia Anna». D è tutto il resto, letto da `lengthOf` in `Written.kt` (`Reading.span`, coi suoi
  `count` e `quantity`, non copiati; i secondi, e «sessanta», «novanta», «sixty», «ninety», solo lì): uno o più pezzi, ognuno di
  un'unità più piccola di quello prima, con «e», «and», la virgola o niente in mezzo, l'ultimo anche un numero solo dell'unità
  dopo («1 ora e 20», «2 minuti e 30»), o dopo le ore da uno a tre quarti d'ora («un'ora e un quarto», «2 ore e tre quarti», «an
  hour and a quarter»; «un quarto» da solo e «10 minuti e un quarto» no); «mezz'ora», «un quarto d'ora», «tre quarti d'ora», «un'ora
  e mezza», «mezzo minuto», «half an hour», «an hour and a half», «a quarter of an hour», «three quarters of an hour», «half a
  minute», «1h30», «1,5 ore», «a 10-minute timer»; e come lo scrive un orologio, la lettera attaccata al numero (`SHORT_UNITS`:
  «10m», «2h 30m», «2h30m», «1h», «90s», «5m30s»; anche «10mi» e «90se», perché la scheda arrivi alla prima lettera e resti mentre
  si scrive «10minuti»; e in fondo un numero attaccato alla lettera di prima, dell'unità dopo, perché resti mentre si scrive
  «1m30s»: «1m3» è un minuto e 3 secondi, «1m30» uno e mezzo, «2h15» due ore e un quarto), mai staccata («10 m» sono metri). Da 1 secondo a 24 ore, a secondi interi.
  «timer alle 15» (un'ora) e «timer di 10 minuti per la pasta» (l'etichetta, per dopo) non sono niente.
- **Sveglia**: una parola che sveglia (sveglia, sveglie, svegliami, svegliarmi, svegliaci, svegliarci, alarm, alarms, wake; «svegliare» solo
  chiesto, «mi puoi svegliare alle 6?») e quello che
  `writtenIn` legge con un'ora (`Clue.Hour`, anche «tra 20 minuti»), senza ripetizione, fine o durata, di un giorno solo, col
  titolo fatto solo delle parole della sveglia, di `SETS` («metti», «punta», «imposta», «set»…), di «me», «up», «us» (`WOKEN`),
  di «my», «mia», «mie» (`MINE`), di `EARLY_ALARM` («presto», «molto», «prestissimo», «early», «very») e delle parolette, e che
  `Written.alarm` dice sveglia: anche con quelle tra chi la mette e la sua parola, «set me an alarm for 7am», «set up an alarm
  at 7», «set me up an alarm at 7», «set my alarm at 7», «metti la mia sveglia alle 7» (`ErrandPhrasesTest`). Il suo giorno è
  quello in cui l'orologio la suonerà la prima volta (`ringsOn`: oggi se l'ora deve ancora venire, se no domani), o non è
  niente: «sveglia giovedì alle 7» di lunedì, meglio niente che il giorno sbagliato. «domani», «stasera» valgono solo se sono
  quel giorno. `writtenIn` la legge come la sente l'orologio (`alarm`): dopo la parola che sveglia «for» dice l'ora come «at»
  («set an alarm for 7»; «per le» lo dice sempre, «metti la sveglia per le 7»), e non in un impegno («dinner for 4», «table for 2
  at 8», «tickets for 7» restano chi e quanti) né in un timer («set a timer for 7» resta niente); «for 10 minutes» resta quanto
  dura, e niente. Un'ora da 1 a 3 senza mattino né pomeriggio («am», «pm»,
  «di notte», «del mattino», «del pomeriggio», «di sera», «stanotte») e non scritta come un'ora di 24 («03:00») è la prima a venire
  tra notte e pomeriggio (deciso dall'utente il 29 dicembre 2026): «svegliami alle 3» alle 23 è domani alle 03:00, alle 10 oggi alle
  15:00, alle 02:00 oggi alle 03:00, alle 15:30 domani alle 03:00; «sveglia domani alle 3» alle 10 è domani alle 03:00, alle 02:00
  niente (la prima è oggi). Solo per la sveglia: «dentista alle 3» alle 23 resta domani alle 15:00. Mai un timer: «timer alle 15»
  non è una sveglia. Niente anche la seconda volta di un'ora che viene due volte, la notte in cui l'ora torna indietro
  (`secondTime`: «svegliami tra 2 ore» alle 01:30 del 31 ottobre 2027 è la seconda 02:30): all'orologio va solo l'ora, e
  suonerebbe alla prima, un'ora prima; così «svegliami alle 2:30» scritto nella seconda delle due ore, quando le 02:30 tornano, non
  è niente, e nella prima, passate le 02:30, è alle 14:30. Niente anche un'ora che quella notte non c'è, dove l'ora salta avanti
  («sveglia alle 02:30» il 28 marzo 2027 a Roma): cosa suonerebbe non è sicuro, e la scheda direbbe un'ora che non è scritta (un
  impegno lì è quello dopo il salto, sotto). Mentre si scrive l'unità, «minu», «minut», «seco», «secon»
  sono già i minuti e i secondi (`UNITS_IT`, `UNITS_EN`, `SECOND_WORDS`): la scheda arriva a «min» o a «sec» e resta, senza
  andare e tornare a ogni lettera con le righe sotto che saltano della sua altezza.
- **La scheda** (`Group.Clock`, `Found.Clock`, `ClockCard.kt`): in `Search.now`, nello stesso fotogramma della lettera, prima
  di tutto dopo i conti; così Vai (`firstOf`) la vede prima delle app, e non la apre mai (`byGo` falso): abbassa la tastiera.
  Titolo «Nuovo timer» o «Nuova sveglia»; sorella di quella dell'impegno: l'icona vera dell'orologio (`AppMark`, 40 dp), quanto o
  quando in `Type.Section` a pezzi che vanno a capo interi («1 ora» «e 30 minuti», «Domani,» «alle 07:00»), sotto con chi farlo
  in `Small` tenue, col verbo di quello che resta da fare («Avvialo con Orologio», «Mettila con Orologio»: «Lo avvia Orologio»
  si leggeva come fatto, e chi posava il telefono restava senza timer). Una sveglia da mezzanotte alle 04:59 letta da mezzogiorno
  del giorno prima è «Stanotte, alle 03:00» («Tonight, at 3:00 AM», `find_clock_tonight`, `dayWord`), e lo resta dopo mezzanotte
  finché suona: «Domani, alle 03:00» alle 23 faceva pensare alla notte dopo (revisione del 29 dicembre 2026); prima di mezzogiorno
  resta «Domani». «Oggi» e «Domani» cambiano a mezzanotte, «Domani» e «Stanotte» a mezzogiorno, anche con la scheda sullo schermo
  (`nextDayWord`, `rememberNow`). Chi si fa leggere lo schermo la sente in una frase, un tasto («Nuovo timer: 10 minuti.
  Avvialo con Orologio»), il cui doppio tocco dice «Avvia in Orologio», «Metti in Orologio» (dove si apre e basta, «Apri in
  Orologio»). Sotto la scheda non c'è niente che scriva le parole (`writes`), né «Cerca … in» (`canSend`), né le app da
  scaricare: lo decide la scheda (`clockCard`, puro, in `ErrandTest`), non la frase. Senza scheda («Timer e sveglie» spento,
  nessun orologio, una sveglia che ha già suonato) le parole sono quelle di sempre, con tutto quello che hanno sotto. Tra le
  ultime ricerche non va mai, scheda o no (`reached`, con la frase). Quella della sveglia se ne va quando la sveglia suona, e le
  righe che salgono al suo posto non prendono un tocco per mezzo secondo (`Arrivals`, `cameFor`, come quando arrivano). Il tocco
  conta come su quella dell'impegno (`cameFor`, `ran`).
- **Quale orologio** (`Clocks.kt`, chiesto in `Search.warm`, lontano dal main thread, come `EventInsert`; la scelta è pura,
  `chooseClock`): chi risponde a `ACTION_SET_TIMER` (`ACTION_SET_ALARM`), esportato, nell'elenco delle app. Nessuna riga in
  `<queries>`. **Può** chi non vuole permessi (`ActivityInfo.permission` nullo) o ne vuole uno che myGlass ha.
  Si prende quello che Android apre già, se può; se no, tra quelli che possono, il più aperto, poi per nome; se nessuno può, lo
  stesso ordine tra tutti. Senza orologi non c'è né la scheda né la riga nella pagina.
- **Al tocco** (`Searching.clock`): all'orologio scelto e a nessun altro, `ACTION_SET_TIMER` con `EXTRA_LENGTH`, o
  `ACTION_SET_ALARM` con `EXTRA_HOUR` ed `EXTRA_MINUTES`, ed `EXTRA_SKIP_UI` falso: si apre col timer o la sveglia, e lì si
  toglie. Solo numeri, niente `EXTRA_MESSAGE`. **L'orologio di Android vuole `SET_ALARM`, e myGlass ce l'ha**
  (`com.android.alarm.permission.SET_ALARM`, nel manifest e in `apk_guard.txt`; il sì dell'utente è del 28 dicembre 2026): è un
  permesso normale, Android lo dà senza chiedere niente, e con lui myGlass non può fare altro che chiedere a un orologio. Così
  quello di Android avvia il timer e si apre lì (`head-asks`), e mette la sveglia (nella prova della voce, `design-1.0-voice.md`,
  dove senza il permesso rispondeva «Permission Denial»): la scheda dice «Avvialo con Orologio», «Mettila con Orologio». Un orologio che vuole
  un permesso che myGlass non ha: la scheda lo dice in inchiostro, «Si apre X: lì lo avvii tu» («lì la metti tu»; «Opens X: start
  it there», «set it there»), con quelle ultime parole unite (U+00A0, `HeldWordsTest`), che al 200% «tu» e «there» non restino
  soli, e il tocco lo apre come l'elenco delle app, senza passargli niente. «Annulla» non c'è: Android non ha una richiesta per togliere
  il timer o la sveglia di un'altra app, e myGlass non sa cosa l'orologio ha fatto.
- «Timer e sveglie» nella pagina "Ricerca", dopo «Nuovi impegni»: acceso dall'inizio (`FROM_THE_START`, `Clock` in
  `search.json`), dice chi avvia un timer, o che si apre e lo si avvia lì. Lo dice anche `search_private`.
- Con «apri X» la X si cerca anche tra le app, senza indovinare (un'app a caso aprirebbe quello che nessuno ha chiesto), e tra le
  pagine di Android, prima di quello che trovano tutte le parole.
- Non capisce, e si sa: la X tiene
  quello che viene dopo («dov'è Anna adesso» cerca «Anna adesso»); «accendi la luce alle 8» è una frase di casa con X «luce alle
  8», che tra le cose non trova niente, e la scheda «Nuovo impegno» resta. Le parole gentili contano solo ai capi, come il disegno
  dice (`polite` in `Errand.kt`), per le frasi di casa e per dov'è. Per una sveglia e un timer dovunque, e come si chiedono
  (revisione del 29 dicembre 2026: una frase che chiede una sveglia non dà mai un «Nuovo impegno»; `asked` in `Errand.kt`):
  «per favore», «perfavore», «per piacere», «ti prego», «mi raccomando», «grazie», «please», «thanks», «thank you», «ok»
  dovunque («metti per favore la sveglia alle 7», «ok svegliami alle 7», «svegliami alle 7 ti prego»); in testa «can you», «could
  you», «would you», «will you», «puoi» e «potresti» (con quello che la mette: «puoi mettere la sveglia alle 7?», «mi puoi svegliare
  alle 6?»), e «mi» davanti a quello che la mette, anche detto a chi lo chiede: «mi metti la sveglia alle 7?», «mi imposti»,
  «mi punti», «mi programmi», «mi attivi» (in `SETS`), «mi fai partire un timer?». Danno la scheda della sveglia («Nuova sveglia /
  Domani, alle 07:00»), del timer («mi metti un timer di 10 minuti?», «can you set a timer for 10 minutes»), o niente. E dove non
  si capisce tutto, una parola che sveglia con una che la mette o la chiede non scrive mai un impegno (`asksForAlarm`): «metti
  subito la sveglia alle 7», «set the alarm clock at 7», «set an alarm Anna at 7» non danno nessuna scheda, e così quello che chiede
  a chi lo sveglia: «svegli» dopo «mi» e «ci» («mi svegli alle 7?», «ci svegli tra 20 minuti?»), «wake» dopo «can you», «could
  you», «would you», «will you» («can you wake Anna at 7», «could you wake the kids at 7?»), «fai» dopo «mi» («mi fai la sveglia
  alle 7?»). Un impegno sì se una sua parola lo è da sola (`ALWAYS`: «set up meeting about alarm system at 3»), e «ricordami di
  puntare la sveglia alle 22», «comprare una sveglia», dove non la si mette; «ti svegli alle 7?» e «mi fai una torta alle 7?» non
  la chiedono. «svegliarci» è come «svegliarmi»: «puoi svegliarci alle 7?», «potresti svegliarci alle 6?» sono la sveglia. Un «wake»
  che non sveglia nessuno non la fa nemmeno chiesto, che le sue 6 sono del pomeriggio: «can you wake at 6» non dà niente (in
  `alarm` di `Errand.kt` conta la prima parola che sveglia qualcuno). Dalla revisione dell'orologio del 29 dicembre 2026: «Mi svegli
  alle 7?», «Ci svegli alle 7?», «Mi sveglieresti alle 7?», «Ci sveglieresti alle 6?» (alle 6, non alle 18) sono la sveglia (`woken`:
  come «svegliami», «svegliaci»), e così il condizionale di chi la mette («Mi metteresti la sveglia alle 7?», «Mi imposteresti una
  sveglia alle 7?», «Mi faresti la sveglia alle 7?»), «ci puoi svegliare alle 7?», altri verbi (`SETS`: «crea», «aggiungi»,
  «fissa», «fammi», «programmami», «create», «add», «make»: «Crea una sveglia alle 7», «Add an alarm at 7»), «nuova» o «new» davanti
  alla sua parola (`FRESH`: «Nuova sveglia alle 7», «New alarm at 7»), e voluta (`WANTS`). I verbi che fanno anche altro (`MAKES`:
  «crea», «creami», «aggiungi», «aggiungimi», «fissa», «fissami», «fammi», «create», «add», «make») la chiedono solo con la sua
  parola subito dopo, con in mezzo al più «mi», «ci», «me» o «us», un articolo e «nuova» o «new», e dopo niente o quello che può stare
  nel titolo di una sveglia (`makesAlarm`: «Crea una nuova sveglia alle 7», «Aggiungi una sveglia nuova alle 7», «Make me an alarm
  for 7am», «Crea una sveglia per la palestra alle 7»); non dovunque nella frase. Così restano impegni «Aggiungi le pile alla sveglia
  domani alle 15», «Crea la playlist della sveglia domani alle 10», «Fissa la sveglia rotta domani alle 15», «Add batteries to the
  alarm clock tomorrow at 3pm», «Make sure the alarm is on tomorrow at 7», «Create alarm schedule for the office tomorrow at 10»
  (revisione del 29 dicembre 2026: prima non davano né impegno né sveglia). Con le parole gentili in mezzo e chi la
  chiede a un altro («can you please wake Anna at 7?», «could you please wake the kids at 7?») nessuna scheda e nessun impegno, come
  con una parola che è un impegno da sola, dopo che sveglia («Mi svegli per la riunione alle 7?», «Mi fai la sveglia per la palestra
  alle 7?», «Ci svegli per la cena alle 7?»). Le parole che una voce dice prima e dopo non fanno un impegno (`unopened` in `Errand.kt`,
  `OPENINGS` e `CLOSINGS`): «Allora, svegliami alle 7», «Va bene, svegliami alle 7», «Svegliami alle 7, va bene?», «Svegliami alle 7
  allora», «Hey, wake me up at 7» sono la sveglia, e così, dopo, che è più o meno allora: «Svegliami alle 7 circa», «Svegliami alle 7
  più o meno», «Svegliami tra un'ora e venti circa», «Wake me up at 7 or so» (revisione del 29 dicembre 2026; prima la prima era «Nuovo
  impegno: Svegliami circa», e la terza niente); «Mamma, svegliami alle 7», «Ehi Luca, svegliami alle 7», «Mom, wake me up at 7»
  (detta a un altro, prima della virgola) e «Svegliami alle 7 che ho il treno» (`BECAUSE`: il perché) nessuna scheda e nessun
  impegno. Restano impegni «ti svegli alle 7?», «mi fai una torta alle 7?», «svegliami Luca alle 6», «sveglia Anna alle 7»,
  «Comprare una sveglia nuova alle 15», «Riparare la sveglia domani alle 15», «Ricordami di puntare la sveglia alle 22», «Buy an
  alarm clock tomorrow at 3pm», «Devo svegliarmi alle 7», «I need to wake up at 7» (`PlanTest`). Senza virgola «Ok Google
  svegliami alle 7» è ancora un impegno, come prima.
- Sull'APK la provano `head` (l'amica come orologio che non chiede permessi, e che dice tutto quello che le arriva; come uno che
  vuole un permesso suo, che myGlass non chiede mai, e si apre e basta; l'orologio dell'emulatore, che vuole `SET_ALARM` e avvia il
  timer), `head-house` (la casa dell'amica, l'accento, l'attesa, la riga della pagina),
  `head-seen` e `head-seen-more` (le foto): `prove-controlli.md`.

## Cosa capisce

- Giorni: «oggi», «domani», «dopodomani», «stasera», «stamattina», «stanotte», «domattina», «domani sera», «today», «tonight»,
  «the day after tomorrow», «tmrw», «tonite», «dmn»; i giorni della settimana, anche corti («lun», «giov», «sab», «Sat», «Tue»:
  solo con un numero, un mese, un'ora o una parte del giorno dopo, un'ora subito prima, «3pm tue», o «on» prima; «mar» e «mart»
  no, «mar» è anche marzo;
  con la maiuscola, dopo l'inizio, «Gio» e «Dom» sono un nome, «cena con Gio alle 20», «dinner with Dom at 8», e gli altri no,
  «dentista Lun alle 15» è lunedì), con «prossimo»,
  «questo», «della prossima settimana», «la settimana prossima», «next», «this», «Monday next week», «the following week», e
  prima del giorno «la prossima settimana martedì», «next week on Tuesday»; «la settimana prossima», «il mese prossimo», «l'anno
  prossimo», «next week», «next month», «next year» anche staccati dal giorno («la settimana prossima riunione venerdì», «il mese
  prossimo dentista il 5»), «del mese prossimo», «del prossimo mese», «of next month» dopo il giorno («il 5 del mese prossimo»),
  «dell'anno prossimo», «next year» dopo la data («12 marzo dell'anno prossimo»), e con una ripetizione «dalla settimana
  prossima», «dal mese prossimo», «starting next month»; «il 12», «the 12th», «12 gennaio», «12 gen»,
  «January 12», «12th of January», «primo maggio», «1° maggio», «May first», «il primo del mese», «il primo» da solo o prima di
  un'ora («affitto il primo»; non «il primo piatto», «il primo pomeriggio»), «il giorno 15»; in cifre «12/1», «12/1/2027»,
  «12.1.27», «2027-01-12», e accanto a un'ora «24.02», «24-02», «3.5.» («dentista 24.02 9:30»; da soli, o dopo «costa»,
  «versione», sono un prezzo, una versione), col mese di una cifra solo col punto in fondo o con l'articolo («il 16.3 alle
  10»; non «aggiornamento 5.1 alle 10»); «tra tre giorni», «in a week», «tra un mese».
- Ore: «alle 15», «15:30», «15.30», «ore 15», «h 15», «alle tre», «all'una», «alle 8 e mezza», «alle 7 meno un quarto», «4 e tre
  quarti», «9 e venti», «alle 8 di sera», «3 del pomeriggio», «mezzogiorno», «mezzanotte», «verso le», «intorno alle», «in punto»,
  «3pm», «3 p.m.», «half past three», «quarter to five», «ten past three», «three thirty», «noon», «12 noon», «@ 3pm», «o'clock».
- Da un'ora a un'altra: «dalle 9 alle 10», «9:00-10:00», «3-4pm», «from 9 to 5», «between 2 and 4», «alle 11 fino alle 13», e
  subito dopo un giorno «lunedì 9-11», «sabato 22-6» (col secondo numero più piccolo, solo se il primo è un'ora sicura:
  «partita domenica 3-1» è un risultato); «dalle 9» da solo è l'inizio. Da un giorno a un altro: «dal 3 al 10 agosto»,
  «3-10 agosto», «3 agosto - 10 agosto», «from Dec 28 to Jan
  3», «da lunedì a venerdì». Quanto dura: «per due ore», «per 90 minuti», «per 1h30», «for an hour and a half», «per due
  settimane da lunedì». Da adesso: «tra due ore», «fra 10 minuti», «tra mezz'ora», «in half an hour». «tutto il giorno», «all day».
  Da adesso e quanto dura, anche con i minuti dopo le ore e i quarti d'ora (`amount` in `Written.kt`, 29 dicembre 2026): «tra
  un'ora e un quarto», «tra 1 ora e 20 minuti», «tra un'ora e venti», «tra 2 ore e tre quarti», «in an hour and twenty minutes»,
  «for an hour and a quarter», «tra un quarto d'ora», «tra tre quarti d'ora», «in a quarter of an hour», e «Svegliami tra un quarto
  d'ora» è la sveglia. Prima «chiamare Luca tra un'ora e un quarto» era «Chiamare Luca e un quarto» un'ora dopo, e «per un'ora e un
  quarto» durava un'ora. Dove dopo le ore «e» porta quello che potrebbero essere i loro minuti e non lo è («cena tra un'ora e 20
  persone», «tra un'ora e un po'», «tra un'ora e 90 minuti»), niente: meglio che una scheda con l'ora sbagliata. Un numero da solo
  dopo «e» è dei minuti solo dove chiude quello che si dice, alla fine o prima di un segno che non è di soldi né di un conto, con in
  mezzo al più le parole gentili e quelle che dicono che è più o meno allora (`closes`, `ROUGHLY`: «tra un'ora e venti», «…e venti,
  grazie», «…e venti per favore», «in an hour and twenty please», «…e venti circa», «…e venti più o meno», «…e venti ok», «in an hour
  and twenty or so»; le seconde restano nel titolo, come dopo «e mezza»: «chiamare Luca tra un'ora e venti circa» è «Chiamare Luca
  circa» alle 23:20, revisione del 29 dicembre 2026); se no niente, che dopo può venire di tutto: «cena tra un'ora e tre amici» era «Cena amici» alle 23:03, «chiamare Luca
  tra 1 ora e 1 secondo» «Chiamare Luca secondo», «tra un'ora e 20 30» «Chiamare Luca 30» (revisione del 29 dicembre 2026). Così
  anche «tra un'ora e venti chiamare Luca» e «riunione domani alle 10 per un'ora e venti con Marco» non leggono più i venti minuti
  (la seconda resta un impegno alle 10 col suo titolo intero); con la virgola sì, «per un'ora e venti, con Marco». I quarti d'ora come
  `quantity` legge il resto: in italiano dopo «tra» e «fra», in inglese dopo «in», tutti e due dopo «per» e «for». «in un quarto
  d'ora», come «in mezz'ora» e «in 10 minuti», è quanto ci vuole e non quando: «Faccio i compiti in un quarto d'ora» nessuna scheda
  (prima le 22:15), e «Svegliami in un quarto d'ora» niente, come «Svegliami in 10 minuti».
- Ripetizioni: «ogni lunedì», «ogni lunedì e giovedì», «tutti i martedì», «tutte le domeniche», «il lunedì» e «il martedì e il
  giovedì» (in italiano è un'abitudine, anche con un'ora: «il giovedì 16:30»; non «il lunedì 18», «il lunedì di Pasqua», «il
  lunedì dopo»), «ogni giorno», «ogni due
  settimane», «ogni 3 giorni», «il 5 di ogni mese», «ogni anno il 3 marzo», «ogni mattina», «every Friday», «on Mondays», «every
  other week», «daily», «weekly», «monthly».

## Le regole dove le parole non bastano

- Un'ora senza giorno è la prossima che viene: alle 15 in punto «alle 15» è domani. Ma se nel titolo resta qualcosa che sembra
  un giorno non letto, niente (meglio niente che il giorno sbagliato): un giorno o un mese, anche con una lettera sbagliata
  («mertedi», «febbriao», «tomorow»), un giorno corto (anche «mar» e «mart», che non si leggono; «cena al Mar Nero» no, con la
  maiuscola dopo l'inizio e senza il punto), un numero da 1 a 31 da solo o col punto («dentista 9 alle 16:30»), un giorno e un
  mese col punto o il trattino, come si leggono accanto a un'ora («alle 15 dentista 12-04»; non «sala 3-4», «partita 3-1»,
  «aggiornamento 5.1», «costa 12.04»), «settimana», «weekend». Una lettera sbagliata è una in più, una in meno, due
  scambiate, o una vicina sulla tastiera o una vocale
  per un'altra, con la prima giusta: «aprire», «salato», «saggio» non sono aprile, sabato, maggio. Non contano un nome (`NAMES`,
  «Monday.com», una strada, una parola con la maiuscola dopo l'inizio: «Domenico», «Paolo Marzo»), un numero che conta o dice
  quale («per 4», «room 3», «binario 9», «Apollo 13»).
- Un'ora che si legge in due modi: da 1 a 6 del pomeriggio, da 7 a 11 della mattina, 12 a mezzogiorno (una sveglia da 1 a 3 è la
  prima a venire tra notte e pomeriggio, sopra). La decidono uno zero
  davanti («06:45»), un'ora dopo le 12, «pm», «di sera», «del mattino». Da 5 a 11 la dice anche il titolo: «cena», «aperitivo»,
  «cinema», «festa», «pizza», «serata», «dinner», «movie», «party», «date night» la sera, «colazione», «breakfast» la mattina; da 4
  a 7, «volo», «aereo», «treno», «partenza», le parole che svegliano qualcuno («sveglia», «svegliami», «svegliarmi»,
  «svegliaci», «svegliarci», «alarm»), «flight», «train» la mattina («volo domani alle 6», «aereo per Napoli alle 6:50»); «wake» solo se
  sveglia qualcuno («wake me up at 6:30», «wake us at 5», `WOKEN`), «sveglie» e «alarms» solo se il titolo è tutto della sveglia,
  con quello che la mette, quanto presto, per chi e di chi (`SETS`, `EARLY_ALARM`, `WOKEN`, `MINE`: «metti le sveglie alle 6»,
  «alarms at 5», «metti le sveglie molto presto alle 6», «set alarms early at 5», «set up alarms at 6», «set my alarms at 5»,
  «metti le mie sveglie alle 6», `ALARMS_EARLY`). «funeral wake at 6» è alle 18, «wake for grandpa at 5», «check
  alarms at 5», «comprare sveglie alle 5» alle 17. «aeroporto» no, perché all'aeroporto si va anche a prendere qualcuno («taxi
  aeroporto alle 5» è alle 17).
- «oggi alle 9» alle 19 è alle 21: con «oggi», da 7 a 11 è anche di sera, e vale la prima che deve venire. Passate tutte e due, la
  mattina di oggi, come è scritto. Così una parte del giorno di oggi già passata («stamattina» alle 10:30).
- La notte: «alle 3 di notte» è alle 3 del giorno detto. Con la sera o la notte di un giorno («stasera», «sabato sera»,
  «stanotte», «domani notte»), un'ora piccola è nella notte dopo quel giorno: con lo zero prima delle 6 (con la notte anche le 6),
  senza da 1 a 3 con la sera e da 1 a 5 con la notte. «stanotte alle 02:00» venerdì alle 23 è sabato alle 2, «sabato sera
  all'una» domenica all'una, «stanotte alle 3 del mattino» anche; oggi può essere ancora da venire (a mezzanotte e dieci
  «stanotte alle 2» è fra due ore). Mezzanotte è la fine del giorno su cui è.
- Un giorno della settimana è il prossimo che viene, oggi compreso; con l'ora già passata, quello della settimana dopo.
  «prossimo» è il primo dopo oggi, anche se è domani: «venerdì prossimo» di giovedì è domani, di venerdì fra una settimana (lo
  dice la Crusca; la riga dice il giorno, e chi voleva l'altro lo vede). «della prossima settimana» e, in inglese, «next» (lì
  «this» e «next» sono due): quello della settimana dopo, che comincia di lunedì. «questo» è come niente.
- La settimana, il mese, l'anno dopo staccati dal giorno portano lì quello che non dice di quale sono: il giorno della settimana
  («la settimana prossima riunione venerdì» di martedì 9 marzo è il 19), il giorno senza mese («il mese prossimo dentista il
  5» il 3 marzo è il 5 aprile), la data senza anno («l'anno prossimo compleanno 12 marzo» è nel 2028). Con «della», «del» davanti
  possono dire di chi è una cosa e non quando («il menu della settimana prossima va fatto venerdì»): il giorno resta quello che
  è, e se non ci cade, niente. Niente anche senza un giorno («riunione il mese prossimo alle 10», «dentist next month at 3pm»),
  con un giorno che non ci cade («next week dentist tomorrow») e con una ripetizione che non dice da quando («palestra ogni
  giorno la settimana prossima»); con «dalla», «dal», «starting» la ripetizione comincia lì («yoga ogni martedì dal mese
  prossimo» è dal 6 aprile). «la prossima settimana bianca», «il prossimo anno scolastico», «la prossima settimana di ferie»
  sono il nome di una cosa: restano nel titolo.
- Un giorno già passato quest'anno è dell'anno dopo («12 gennaio» il 14 è nel 2028); «il 12» passato, del mese dopo; il giorno
  di oggi con l'ora passata, il prossimo che può essere («il 14 alle 9» alle 10:30 del 14 è il 14 febbraio). Più giorni già
  cominciati e non finiti sono quelli («ferie dal 28 dicembre al 6 gennaio» il 30 dicembre cominciano il 28).
- Il 31 di un mese che non ce l'ha è del primo mese dopo che ce l'ha; il 29 febbraio, del primo anno che ce l'ha. «31 aprile»,
  «30 febbraio», «29/2/2027», «13/13»: niente.
- Un anno scritto va da quest'anno a dieci anni avanti, se no è un'altra cosa («4 marzo 1943», una nascita): niente. Una data con
  l'anno già passata resta dov'è. Da adesso, lo stesso: «tra 10 anni» sì, «tra 99 anni» niente.
- In cifre, l'ordine del paese del telefono (`monthFirst`, dallo schema corto di Java per quel locale: Stati Uniti, Giappone,
  Cina, Corea il mese prima); dove in quell'ordine non può essere, l'altro («25/12» a New York).
- Un giorno della settimana e un numero dicono lo stesso giorno, o niente («lunedì 19», che è martedì; «venerdì 17» se il 17 non
  è venerdì). Così «domani venerdì».
- Due giorni, due ore, due parti del giorno o due ripetizioni diverse: niente («domani o dopodomani», «alle 9 e alle 15»,
  «stasera alle 9 di mattina», «tra due ore domani», un intervallo di giorni che si ripete). Lo stesso detto due volte va bene.
  Così più giorni della settimana di fila, anche corti, dove si leggerebbe solo quello vicino all'ora («palestra lun mer ven alle
  7», «gym Mon/Wed at 7am», «lun-ven»): non sono quello. «Gio» e «Dom» dopo l'inizio restano nomi («cena venerdì con Gio e Dom»).
- Da un'ora a un'altra: l'inizio prende la metà del giorno della fine («dalle 7 alle 8 di sera» è 19–20, «from 9 to 5pm» 9–17);
  prima di un'ora sicura (dopo le 12, o con lo zero) o di mezzogiorno, un inizio da 1 a 6 è di mattina se di pomeriggio non verrebbe
  prima della fine: «dalle 6 alle 14», «6:00-14:00» e «dalle 6 alle 12» sono di mattina, «dalle 3 alle 17» 15–17, «festa dalle 6 alle
  12» 18–24 (il titolo dice la sera, e le 12 sono mezzanotte). Una fine prima dell'inizio è il giorno dopo («dalle 22 alle 6», «dalle
  6 alle 2» è 18–02). «fino alle 17» da solo non basta.
- Quanto dura, senza quando: niente («ferie per tre giorni»). Ore e giorni interi insieme: niente.
- Un'ora scritta che non può essere («at 25:00»): non si è capito, niente.
- Dove l'ora salta: un'ora che quella notte non c'è è quella dopo il salto (02:30 il 28 marzo a Roma è 03:30; una sveglia lì non
  c'è, sopra); quanto dura è di
  ore vere; una fine nell'ora che torna è la seconda volta, se la prima non viene dopo l'inizio. Da adesso («tra due ore») è
  tanto tempo vero dopo adesso, anche la notte in cui l'ora torna: alle 01:50 è la seconda volta delle 02:50 (`secondTime`).

## Cosa non è un impegno

- Un giorno o un'ora senza titolo («domani», «alle 15», «12 gennaio»): si cerca il giorno. Il titolo deve avere una parola che
  non sia solo di legame né della ricerca degli impegni, un numero o un'emoji.
- Un numero è un'ora solo con una parola che lo dice («alle», «ore», «at», «@», «dalle», «verso le») o con una forma che lo dice
  («15:30», «3pm»): senza parola «15.30» solo con l'ora di due cifre o i minuti 00, 15, 30, 45 («3.50» è un prezzo), con un
  treno o un volo nel testo, o chi va svegliato come lo dice la regola della mattina (`early`, sopra: «svegliami», «wake me up»,
  «metti le sveglie»; non «funeral wake 7.10», «check alarms 7.10»), anche «7.10», dopo «costa», «prezzo», «versione» mai
  («costa 12.50»); «3:16» solo con minuti multipli
  di 5 (è un versetto). Un numero è un giorno solo con «il», «the», un mese, un ordinale.
- Non è né un giorno né un'ora un numero con soldi, conti o misure accanto («100 euro», «3×4», «50%», «il 3 per cento», «15
  minuti di yoga», «1/2 cup», «alle 5 persone»), un telefono, il nome di una strada che è una data in lettere («via 20
  settembre», «piazza 1° maggio»; dopo «via», «piazza», «borgo» un altro giorno è un giorno: «aperitivo in piazza domani»,
  «festa in piazza 31/12»), un ordinale che dice quale («5th Avenue», «1° piano»), un nome con i punti («Monday.com»), una
  versione («Windows 11», «Python 3.12»).
- I nomi con un giorno o un'ora, canzoni, film, feste, insegne (`NAMES`: «Ruby Tuesday», «Black Friday», «martedì grasso»,
  «Domani è un altro giorno», «Friday Night Funkin'», «La domenica sportiva», «h24», «24/7»): dentro un impegno sono il titolo
  («Ruby Tuesday domani»). Un giorno della settimana seguito da «di», «del» è il nome di qualcosa («Domenica delle palme», «Il
  sabato del villaggio»); mezzogiorno e mezzanotte senza «a», «at» anche («Mezzogiorno di fuoco», «Midnight City»).

## Il titolo

- È quello che resta, con le maiuscole e gli accenti di chi l'ha scritto. Le parole che legavano una data («alle», «il», «di»,
  «da», «entro», «per», «at», «on», «from») vanno via con lei; le altre restano («compleanno di Marco»). Più spazi sono uno, niente
  ai capi; i segni ai capi e quelli doppi dove si è tagliato vanno via, e le parentesi rimaste vuote («Cena (domani alle 20)» è
  «Cena»). In fondo va via anche il punto che chiude una frase, come lo scrive una voce («Dentista martedì alle 15.» è
  «Dentista»), ma non i puntini, né il punto di una parola accorciata («dott.», `SHORTENED`) o di un'iniziale («Marco B.»,
  «S.p.A.»). In testa vanno via i segni che chiudono una frase, con uno spazio dopo, come una voce scrive quello che dice quando
  prima del resto: «Domani alle 15. Dentista.» è «Dentista», «Stasera alle 20! Cena con Anna.» «Cena con Anna», «Domani alle
  15... dentista» «dentista» (prima il titolo cominciava col segno); attaccati alla parola dopo restano, perché lì sono di un nome
  («domani alle 18 .NET meetup» è «.NET meetup»). Il possessivo inglese va col giorno («Tuesday's meeting» è «meeting»).
- Le parole gentili ai capi non sono del titolo, se resta qualcosa (quelle di `POLITE_START` in testa e di `POLITE_END` in fondo,
  `Errand.kt`): «sveglia Anna alle 7 grazie» è «Sveglia Anna», «dentista martedì alle 15 per favore» è «Dentista», «please dinner
  with Sam at 8» è «Dinner with Sam», «cena alle 20, grazie» è «Cena». In fondo solo se quello che dice quando, o un segno, le
  stacca dal resto: attaccate alla parola prima dicono altro, e restano («viaggio per piacere», «Santa Maria delle Grazie», «party
  to say thank you», «festa per dire grazie», «cena per favore alle 20»); le stacca anche il segno che chiude la frase prima, e
  va via con loro quello che chiude la loro: «Dentista domani alle 15. Grazie.» è «Dentista», «cena alle 20, grazie!» «Cena»,
  «dinner at 8, thanks!» «Dinner», ma «festa alle 20!» resta «Festa!». Restano anche in fondo dove sono un nome, ogni loro parola
  con la maiuscola e le minuscole, e prima nessuna frase che finisce: «cinema alle 21 Thank You» è «Cinema Thank You»,
  «spettacolo alle 21 Grazie» «Spettacolo Grazie»; «Cena alle 20. Grazie», «CENA ALLE 20 GRAZIE» e «cinema alle 21 Thank you» no
  (la maiuscola è della frase, o di tutto). In testa no dove cominciano un nome, la loro parola e la
  dopo con la maiuscola o la stessa parola di nuovo («Please Like Me», «Please Please Me», «Per Favore Ristorante»); con loro
  vanno via i segni che chiudono la loro frase, come la scrive una voce: «Per favore. Riunione alle 15» è «Riunione», «Please!
  Dinner at 8» «Dinner», «per favore... cena alle 20» «Cena» (prima il titolo cominciava col segno). In mezzo
  restano («festa per favore no»), e così da sole («grazie alle 20» è «Grazie»), e «Thank you party», «Grazie a tutti», che
  cominciano con parole gentili solo di fondo. Non si distingue un titolo che comincia con «Per favore,» e una virgola («Per favore,
  non mordermi sul collo», un film): perde le sue prime parole.

## I tempi

- Una lettura sola, dal primo pezzo all'ultimo, ognuno guardato per pochi pezzi avanti, senza espressioni regolari. Sulla
  macchina dei test una lettera prende 0,003 ms in mezzo e 0,01 al massimo, 200 segni 0,04 ms; una trentina di testi da centomila
  segni fatti apposta (le parole che fanno guardare avanti, ripetute) meno di 100 ms l'uno. Anche il titolo si fa in una volta:
  «domani - - - …» lungo dieci volte prende circa dieci volte il tempo (`WrittenSpeedTest`). Così dove finisce quello che si dice
  dopo i minuti delle ore (`closes`): si trova una volta per tutti i pezzi, da ogni tratto di parole indietro, e «tra due ore e venti …»
  senza segni lungo dieci volte prende circa dieci volte il tempo, dove rileggendo il resto a ogni numero ne prendeva una quarantina
  (revisione del 29 dicembre 2026). Sul telefono non è misurato.

## Cosa sbaglia, e si sa

- «Formula 1 alle 15», «Windows 11 alle 10» non danno niente: la maiuscola della prima parola la mette la tastiera, e quel numero
  da solo può essere un giorno.
- «alle 6» è alle 18 se il titolo non parte presto («riunione alle 6», «bus alle 6»): «06:45» o «di mattina» lo dicono.
- Una canzone con un giorno che non è in `NAMES` è un impegno («Saturday in the Park», «3AM Eternal»): per questo la riga non
  compare quando il testo è tutto il nome di una cosa trovata. «Ubuntu 20.10» è alle 20:10.
- «spostare il dentista da lunedì a martedì» è un impegno da lunedì a martedì; «riunione domani 9.30-11» è domani tutto il
  giorno, con «9.30-11» nel titolo (un'ora coi minuti e una senza, col trattino, non si leggono).
- In mezzo al titolo, dove quello che dice quando stava tra due segni, restano tutti e due: «Riunione, domani alle 9. Con Marco.»
  è «Riunione,. Con Marco», «Riunione. Domani alle 9. Con Marco.» «Riunione.. Con Marco» (due separatori diventano uno, un segno
  che chiude una frase accanto a un altro no).
- Due impegni in una riga con la settimana dopo staccata: «consegna venerdì, revisione la settimana prossima» è il venerdì della
  settimana dopo. Più giorni del mese o dell'anno dopo, detto in fondo, non danno niente («ferie dal 3 al 10 del mese
  prossimo», «ferie dal 3 al 10 agosto dell'anno prossimo»), se l'ultimo non ci cade già («ferie dal 28 dicembre al 6 gennaio
  dell'anno prossimo» comincia quest'anno); detto prima sì («il mese prossimo ferie dal 3 al 10»).
- Solo italiano e inglese: di un'altra lingua capisce le date in cifre, non le parole («demain» resta nel titolo).
- Le app calendario non leggono un impegno di tutto il giorno come Android lo scrive. Quello che fa ognuna con la scheda
  (`apps-calendars`, 28 dicembre 2026, Android 15 e 17, uguali):
  - Etar (provato): legge inizio e fine sull'orologio, e la fine come l'ultimo giorno. Con le mezzanotti in UTC (7 e 11 gennaio,
    la fine esclusa, come Android le scrive) la sua pagina dice dal 7 all'11: un giorno di più. Con quello che dà `given` dice dal
    7 al 10, e con l'orologio di New York dal 6 al 9 se lì si è scritto «ferie 6-9 gennaio». Ore, tutto il giorno di un giorno e
    «ogni martedì» (`Weekly on Tuesday`) giusti.
  - Fossify Calendar, quella dell'utente (la 25 di F-Droid, in `NAMED` di `real_apps.py`; provata con Android 15 e 17): legge
    `beginTime` ed `endTime` sull'orologio e la fine come l'ultimo giorno, come Etar. Con le mezzanotti in UTC dice dal 7 all'11;
    con `given` ore, due ore, un giorno e più giorni giusti («ferie 7-10 gennaio»: dal 7 al 10, anche con l'orologio di New
    York). La ripetizione da un Intent non la legge: «ogni martedì» si apre con «No repetition» (con la 15 la tastiera copre la
    riga), una volta sola, e per questo la scheda di quello che si ripete dice di controllarla lì. Un impegno salvato lì resta
    «Offline (mai sincronizzato)»: nel calendario di Android non arriva, e la ricerca non lo trova (corsa 52220439604). Con la
    sua «Sincronizzazione CalDAV» accesa e un calendario del telefono spuntato lì (di Etar, «Aggiungi calendario offline», o di
    un account) i nuovi ci vanno da sé e la ricerca li trova subito (52224570464); chi aveva già salvato qualcosa ha ancora
    «Calendario locale» scelto, e lo cambia una volta nella pagina di un impegno (52227551906, 52229726349; `comune.md`).
  - Il calendario degli emulatori ha nel manifest la pagina di un impegno nuovo (`EditEventActivity`) ma non la sua classe:
    al tocco si ferma (`ClassNotFoundException`), e quello che fa coi giorni non si vede. Intera, su un telefono, fa
    probabilmente come Etar, che ne viene: non provato.
