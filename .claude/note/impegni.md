# Gli impegni del calendario

- `READ_CALENDAR`, **solo in lettura**, per due cose e nient'altro: gli impegni nella ricerca (`Group.Events`) e il widget
  «Agenda». `WRITE_CALENDAR` non c'è, e la riga di `.github/apk_guard.txt` dice perché c'è l'altro. Chi dice no non perde
  niente: senza permesso la fonte non c'è, e basta. Quando Android lo toglie chiude myGlass, che riparte senza.
- **Di un impegno niente va nel log, su disco, in una copia o a un'altra app**: titolo, luogo, ore. Il solo luogo va alla
  mappa del telefono, con un dito sulla sua freccia (`placeWay`), e Android scrive nel suo log di sistema che si apre una
  mappa: con Android 15 e 17 solo `dat=geo:`, senza il luogo (con 13 e 14 non è stato guardato). Nel log c'è quanti ne ha
  letti e in quanti ms (`The calendar: N times read in M ms`), e di un errore solo il tipo. Quello che si scrive nel campo
  non va al calendario: si legge tutto qui e si confronta qui. Si tengono in memoria come i contatti, mai su disco.

## Il pacchetto `events/`

- `Events.kt` è puro, coi test (`EventsTest`, `EventWordsTest`, `EventLineTest`); `Calendar.kt` è il solo che parla con
  Android (`PhoneCalendar`, e `calendarKeeper` per la spiegazione di `NoCalendar.kt`). Lo usano la ricerca e il widget: le
  regole di uno valgono per l'altro.
- `PhoneCalendar.read(from, to)` legge `CalendarContract.Instances` (una riga per ogni volta di un impegno, anche di uno che
  si ripete), lontano dal main thread, con le sole colonne che servono. Solo calendari visibili (`visible = 1`); niente di
  annullato (`STATUS`) né di rifiutato da chi ha il telefono (`SELF_ATTENDEE_STATUS`): quei due si scartano in Kotlin
  (`counts`), non nella query, perché un `NULL` non è un valore. Senza permesso, o con un errore, dà null e non lancia.
- «Tutto il giorno» Android lo scrive in UTC, da mezzanotte del primo giorno a quella dopo l'ultimo: si legge come date
  (`firstDay`, `lastDay`), se no a Roma un compleanno sfora nel giorno dopo e a New York comincia in quello prima. Per
  questo si chiede un giorno in più per parte (`asked`) e si taglia dopo (`between`). Il cambio dell'ora è nei test.
- Titolo e luogo passano da `told` (una riga, 160 segni): un'altra app può scriverci qualsiasi cosa, anche niente.
- Di uno che si ripete si mostra una volta (`once`): quella in corso o la prossima, se no l'ultima passata. `every` dice
  quanto spesso, dove la sua regola lo dice chiaro (`everyOf`: `FREQ` con `INTERVAL` 1); una volta cambiata di una serie,
  che non ha regola sua, si ripete e basta.
- L'ordine (`nextFirst`): quello in corso e i prossimi, per data, quelli di tutto il giorno prima degli altri dello stesso
  giorno; poi i passati, il più recente prima. `nextChange` dice quando quello che si mostra cambia da solo (un inizio, una
  fine, la mezzanotte): è per il widget, che non guarda niente ogni minuto.
- `changes` avvisa quando il calendario cambia (`ContentObserver` su `CalendarContract.CONTENT_URI`), finché qualcuno
  ascolta; senza permesso finisce subito, e chi ascolta ricomincia quando c'è.
- `open(event)` apre quella volta nel calendario del telefono: `ACTION_VIEW` su `Events/<id>` con inizio e fine, se no uno
  che si ripete si apre sul giorno sbagliato. È quello che Android scrive in `CalendarContract`. Il Calendario di AOSP in
  Kotlin (quello degli emulatori) ci cade: prende l'id con un cast a `Long`, e legge solo un indirizzo suo
  (`…/EventTime/<inizio>/<fine>`). Si tiene quello di Android, e la prova (`events-open`) spegne quel Calendario e usa
  l'amica. Senza nessun calendario `start` dice che non si apre.

## Come si dice quando (`Words`)

- Le parole del giorno sono le stesse nella ricerca e nel widget (`dayWord`): «Oggi», «Domani», «Ieri»; fino a sei giorni
  avanti o indietro «Sabato 26»; poi «12 gennaio», con l'anno se è a più di sei mesi. Quando è un impegno (`said`, `Said`):
  «Adesso, fino alle 10:15»; «Venerdì 25, tutto il giorno»; di più giorni «Venerdì 25 – domenica 27», «2 – 6 gennaio», e già
  cominciato «Fino a domenica 27» se l'ultimo giorno è entro sei, se no tutto il tratto; uno che finisce il giorno dopo
  «31 dicembre, dalle 22:00». Ore come il telefono, 24 o 12 («4:30 – 5:15 PM»). Le ore da sole si scrivono da sinistra anche
  su una riga che si gira da destra (`fromTheLeft` in `pieces`, tra U+2066 e U+2069, per la ricerca e per il widget): sotto il
  titolo di un giorno, senza una lettera che dica da che parte si legge, in ebraico si leggevano «13:00 – 12:30». Dopo il giorno
  no: vanno come le sue parole, e tenute a parte la virgola del giorno passava dall'altra parte, «,Tomorrow», e la scheda andava
  a capo (`events-themes-right-to-left-card.png`, 28 dicembre 2026). Non quelle lette ad alta voce (`spoken`, anche di un
  momento), che non passano da `pieces`. La scheda di un impegno nuovo (`Plan.kt`) ha le sue, che non passano di lì.
- I testi sono in `values/` e `values-it/` (`events_*`) come a metà frase, «oggi», «fino alle %1$s»: dove una frase comincia
  la prima lettera diventa maiuscola (`first`). I nomi di giorni e mesi sono nella lingua di quei testi, che lo dice il loro
  file (`events_language`, letto da `eventWords` in `Calendar.kt`): mai mescolati («Domani · Monday 28 December»), qualunque
  lingua del telefono Android scelga per i testi, e senza contare su come la sceglie. Letto ad alta voce le ore sono «dalle 20:30 alle
  23:00» (`spoken`). Di uno che si ripete il luogo comincia con «Ogni settimana · » (`place`).
- La linea accanto a un impegno ha il colore del suo calendario (`DISPLAY_COLOR`), passato da `standingOut` contro il fondo
  su cui si legge, 3:1 (`line`): si calcola quando arrivano, mai disegnando. Nella ricerca è il più forte che può avere,
  l'inchiostro al 14% sotto il dito sopra il vetro dei risultati (`lineGround` in `Days.kt`), e così stacca anche dal fondo
  di Vai, dove sta la prima scheda, e dal vetro da solo. Contro la sola tinta del vetro (`floating`, senza la foto sotto) stava
  a 2:1 proprio lì e sui vetri scuri, e una linea scura sull'ardesia sembrava sporca (`EventLineTest`). Il widget passa il
  fondo che ha davvero. Le scritte sono sempre inchiostro.

## Nella ricerca

- `Group.Events`, titolo «Impegni», tra le persone e la casa; in `slow`, da due lettere. Lo tiene `Planner.kt` (una
  `Memory` come i contatti): si legge quando qualcuno scrive e la fonte è accesa, da un anno fa a un anno avanti, e se ne va
  un minuto dopo la ricerca. Mentre lo tiene ascolta il calendario: un secondo dopo un cambio rilegge, e chi ha i risultati
  sullo schermo li rifà (`ready`), solo se quello che ha letto non è quello che aveva dato (`Diary.sameAs`): Android avvisa
  per ogni sua scrittura, anche per un promemoria che suona o il colore di un calendario, e ogni volta ripartirebbero tutte
  le fonti lente, con quella che tarda in fondo. **Spenta, o senza permesso, del calendario non si chiede niente, nemmeno all'avvio**
  (`SearchEventsTest`).
- Si trovano per le parole del titolo e del luogo (`Diary.find` in `Days.kt`, puro, con le regole di `Names.kt` e
  `Find.kt`), mai per la descrizione né per gli invitati, che non si leggono nemmeno. Solo alcune parole chiedono un tempo
  (`whenIn`, scritte intere, in italiano o in inglese): «impegni», «agenda», «appuntamenti» danno i prossimi, ognuno col suo
  giorno; «oggi», «domani», «dopodomani» e i giorni della settimana quelli di quel giorno, sotto il suo nome («Domani ·
  giovedì 24 dicembre») e senza ripeterlo. Di un giorno è quello che ci comincia, e uno di più giorni di ognuno (`isOn`); di
  più giorni lo dice un punto solo, `onMoreDays`, anche a `said`: di tutto il giorno su più di uno, o con le ore su più di due.
  Una sera che va nella notte è della sua sera: il pomeriggio del 31 «domani» dava per primo il cenone dalle 20:30 alle 02:00,
  nella scheda e con le sole ore, «Dalle 20:30», che sotto «Domani» si leggeva domani sera, e l'impegno vero del primo gennaio
  sotto, in una riga. Così un volo dalle 23:50 alle 06:30 e un turno di notte. Oggi ha anche quello che è in corso: all'una di
  notte «oggi», o il nome di oggi, trova la festa, «Adesso, fino alle 02:00»; finita, è della sera prima. Il widget mette già
  ogni impegno sotto il giorno in cui comincia. Un giorno vuoto dice «Niente in programma», ma solo se il calendario si è letto
  e c'è un calendario da leggere (sotto, «Senza calendari»): di uno che non si legge (un errore, un cursore che non c'è) non si
  sa niente, e la sezione non c'è, come a fonte spenta (`Diary.read`). A chi le scrive con la fonte spenta
  si propongono per primi gli impegni (`offers`); se no vengono dopo le altre proposte. Per un giorno non si cercano app da
  scaricare, come per un conto (`dayAsked` in `Search.slow`): «domani» trovava «Domain Blocker», sotto la scheda o, con gli
  impegni spenti, come prima riga, quella di Vai. Per «impegni», «agenda», «appuntamenti» sì: lì un'app di calendari può servire.
  Le parole dei giorni (`DAYS_AFTER`, `WEEKDAYS`) sono anche quelle di un impegno scritto a parole (`ricerca-scrivere.md`).
- Tre righe, poi «Mostra altri», ma i passati solo se di prossimi non ce n'è (`few`, con `coming`). Al più 60 (`MOST_EVENTS` in
  `Days.kt`), dove le altre fonti ne danno 20 (`Search.MOST`): un giorno di un calendario vero (Baïkal, 28 dicembre 2026) ne aveva
  22, e i due della sera mancavano senza che niente lo dicesse. «Mostra altri» le compone tutte insieme, nella voce della sezione
  come per le altre fonti: sono righe leggere, due testi e la linea, e la prima risposta ne compone tre.
- Il primo è una scheda (`EventCard.kt`, il pezzo 8 del design): titolo, quando in grande (in `soft` se è passato), il luogo
  con la freccia che lo apre sulla mappa del telefono (`placeWay`: `geo:0,0?q=` con le sole parole del calendario), in una
  riga alta 40 dp (`PLACE_ROW`). Di uno che si ripete senza luogo, come un compleanno, «Ogni anno» sta nella stessa riga, e
  non attaccato alle ore: a caratteri normali una scheda è alta 71 dp senza terza riga e 107 con lei. Il
  posto della freccia, largo e alto quanto lei, c'è dal primo fotogramma, anche prima di sapere quale mappa la apre, e resta
  vuoto dove il telefono non ne ha: quando arriva il luogo non perde larghezza, e coi caratteri grandi non va su un'altra riga
  (la scheda crescerebbe, e quello che sta sotto scenderebbe un momento dopo essere comparso). Gli altri
  sono righe, col luogo in fondo solo se la parola è solo lì. La linea sta dove le altre righe hanno il segno, all'inizio: a
  destra dove si scrive da destra (arabo, ebraico, «Forza layout da destra a sinistra»), perché la riga si gira da sé e quello
  che si disegna no (`stroke`). Vai apre il primo nel calendario (`Found.byGo`), mai la
  freccia: quella la apre solo un dito. TalkBack legge la scheda in una frase, con l'azione «Apri nel calendario».
  Scheda e righe valgono un tocco come le altre righe, mezzo secondo dopo che sono arrivate dove sono (`Arrivals`, `ricerca.md`):
  sono una fonte lenta, e arrivando tardi, o spinte giù da chi arriva in tempo dopo un cambio del calendario, possono finire
  sotto un dito che andava altrove. La freccia no, come i tasti in fondo alle altre righe.
- Il permesso si chiede come per i contatti (`Asking.Window`): dalla pagina «Ricerca» o dalla proposta in fondo ai risultati.
  Dopo un no la pagina lo dice (`search_refused`), la proposta chiede ancora solo a chi la tocca, e dopo due no apre la
  pagina di Android per myGlass. `READ_CALENDAR` non è tra le impostazioni limitate di Android: lì non c'è niente da sbloccare.
- **Un sì solo vale per tutte e due**: chi lo dà mettendo il widget chiama `Search.calendarGiven()`, che accende anche la
  ricerca se nessuno l'aveva accesa o spenta lì (`Choices.given`). Li accende anche a chi nella ricerca aveva tolto la proposta
  con la X: vuol dire «non propormelo più», e la domanda del widget dice in parole che li trova anche cercando.

## Nel widget

- «Agenda» (`widget.md`) legge con lo stesso `PhoneCalendar`, da adesso alla fine del settimo giorno, solo con la Home in vista, e
  si rilegge da sé a `nextChange`: niente ogni minuto. Quello che ha letto resta in memoria mentre la Home non si vede, e se ne va
  quando sulla Home non c'è più un widget che lo mostra, né uno che «Annulla» può rimettere (`letGo`). Di uno che si ripete
  mostra ogni volta, non solo la prossima (`once` è della ricerca). Dice quando con le stesse `Words`, e per uno di più giorni o
  che finisce oggi un po' diverso (`inAgenda` in `widget/Agenda.kt`). La linea passa da `line` contro lo sfondo che ha davvero
  dietro.

## Senza calendari

- Il calendario dell'utente è Fossify Calendar, che di serie tiene gli impegni per sé («Calendario locale · Offline (mai
  sincronizzato)»): ad Android non arriva niente, e su un telefono senza account Android non ha nessun calendario. La lettura
  riesce vuota, e la 0.8.0 diceva «Niente in programma» col dentista segnato per domani (corsa 52220439604, Android 17). Una
  lettura vuota non vuol dire niente in programma: **dove non c'è un calendario da leggere myGlass non dice mai che non c'è
  niente**, dice che non ha calendari da leggere, e perché.
- `reading` (`Events.kt`, puro) dice com'è andata: `Read`, `Unread` (null: senza permesso, un errore) o `NoCalendar`. I calendari si
  contano solo quando si è letto niente (`PhoneCalendar.calendars()`: le righe di `Calendars` con `visible = 1`), nella stessa
  lettura lontano dal main thread; mai a fonte spenta o senza permesso. Nel log solo quanti (`Calendars that can be read: N`),
  mai un nome né un account; di un errore il tipo (`Calendars can't be counted: …`, che non comincia con «The calendar»: le
  prove della release prendono quelle righe per letture).
- Un calendario che arriva si vede da sé: anche un cambio di `Calendars` avvisa su `CalendarContract.CONTENT_URI`, e chi
  ascolta rilegge e riconta. Il widget poco dopo dice «Niente in programma»; la ricerca aperta su «domani» cambia la
  riga, perché `Diary.sameAs` confronta anche `reading`. La pagina «Ricerca» riconta quando si apre e quando torna davanti
  (`repeatOnLifecycle(RESUMED)`), non a ogni cambio.
- Dove si dice: nel widget, al posto di «Niente in programma» (`Agenda.NoCalendar`, `widget.md`); nella ricerca una riga sotto un
  giorno chiesto o sotto «Impegni» per le parole dei prossimi, mai per le altre parole (`Diary.nothing`, `Found.NoCalendar`, che
  Vai salta: `ricerca.md`); nella pagina «Ricerca», sotto l'interruttore degli impegni, una riga con «Perché?» (`Stuck`), solo con
  gli impegni accesi, il permesso dato e zero calendari. Ognuno porta la stessa spiegazione, un `Ask` (`events/NoCalendar.kt`):
  «Nessun calendario da leggere», cosa li crea e cosa fare, col nome dell'app di calendario se ce n'è una sola.
- Le sue parole: Android «non ne ha da mostrare», perché si contano solo i visibili, e chi li ha nascosti tutti, o li ha in un
  profilo di lavoro o in uno spazio privato, ne ha. La sincronizzazione viene dopo il calendario («Poi, se…»), perché da sola non
  trova niente (sotto). Tre righe al 100% e sei al 200% con «Calendario» e senza nome (il direttore artistico: niente parola da
  sola sull'ultima); con un nome di quindici lettere o più, in italiano, quattro. Con e senza nome sono la stessa frase
  (`EventWordsTest`), e `NONE_DETAIL` nelle prove la confronta parola per parola.
- Quale app (`calendarKeeper`, con `keeperOf` puro): quelle che prendono `ACTION_INSERT` di un impegno, che myGlass vede grazie
  alle `<queries>` di `MAIN`/`LAUNCHER` (un calendario senza icona non si vede). Una, o quella scelta da Android tra più: il suo
  nome e «Apri <nome>», che la apre come la Home. Più, nessuna scelta: «un'app» e «Apri il calendario», cioè l'app di calendario
  di Android (`CATEGORY_APP_CALENDAR`). Nessuna: solo «Ho capito» (`Ask` senza il no).
- Cosa deve fare chi ha Fossify (corse del 28 dicembre 2026 con Android 17): accendere la sua «Sincronizzazione CalDAV» su un
  telefono senza calendari non basta, risponde «Non é stato trovato nessun calendario sincronizzabile» (52222479638). Prima
  serve un calendario di Android: lo fa un account, o Etar («Aggiungi calendario offline»); spuntato in Fossify, un impegno nuovo
  ci va da sé e myGlass lo trova subito (52224570464). Chi in Fossify aveva già salvato qualcosa ha ancora «Calendario locale»
  scelto: lo cambia una volta, e i nuovi ci vanno da sé (52229726349); quelli vecchi restano dov'erano (52227551906). Lì myGlass
  ha un calendario da leggere, vuoto, e dice «Niente in programma»: di più non può sapere.

## Prove

- Test puri: `EventsTest` (giorni, UTC a Roma, New York e ai due capi del mondo, il cambio dell'ora, più giorni, una sera
  che va nella notte, ordine, ripetuti, migliaia a caso), `EventWordsTest` (le frasi delle due lingue, coi testi veri),
  `EventLineTest` (la linea su ogni vetro), `SearchEventsTest` (le parole del tempo, cosa si trova, l'ordine, la notte di San
  Silvestro, le proposte, chi accende cosa, quando si legge e quando no, quando si contano i calendari e cosa dice senza).
- Nella Preview della release i gruppi `events`, `events-more` ed `events-seen` (`prove-controlli.md`): spenti non si legge
  niente, il sì e il no di Android, la scheda, la mappa, il calendario su quel giorno, un cambio, più di 2.000 volte, un
  titolo di 10.000 lettere, il permesso tolto, il log e i file senza una parola degli impegni, e le foto in ogni tema. Del widget
  `AgendaTest` e i gruppi `agenda` e `agenda-more`, e nel debug le foto del gruppo `agenda`. Senza calendari `events-none` ed
  `events-none-seen`: il widget, «domani», «impegni», la pagina, la spiegazione che apre il Calendario dell'emulatore, poi un
  calendario che arriva, si nasconde e torna; e le foto sopra la foto scura e al 200%. Fossify prende `ACTION_INSERT` e Android
  lo chiama «Calendario», quindi il tasto dice «Apri Calendario»: lo ha visto la scheda di `EventApp`, che fa la stessa domanda
  (`ci/preview-try-fossify-row-17`), non una prova di questo ramo.
