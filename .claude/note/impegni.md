# Gli impegni del calendario

- `READ_CALENDAR`, **solo in lettura**, per due cose e nient'altro: gli impegni nella ricerca (`Group.Events`) e il widget
  «Agenda». `WRITE_CALENDAR` non c'è, e la riga di `.github/apk_guard.txt` dice perché c'è l'altro. Chi dice no non perde
  niente: senza permesso la fonte non c'è, e basta. Quando Android lo toglie chiude myGlass, che riparte senza.
- **Di un impegno niente va nel log, su disco, in una copia o a un'altra app**: titolo, luogo, ore. Il solo luogo va alla
  mappa del telefono, con un dito sulla sua freccia (`placeWay`), e Android scrive nel suo log di sistema che si apre una
  mappa: con Android 15 e 17 solo `dat=geo:`, senza il luogo (con 13 e 14 non è stato guardato). Nel log c'è quanti ne ha
  letti e in quanti ms (`The calendar: N times read in M ms`, e per quelli più indietro `The calendar further back: N events
  read in M ms`, che non dice «times»: le prove contano le volte da quella), e di un errore solo il tipo. Quello che si scrive
  nel campo non va al calendario: si legge tutto qui e si confronta qui. Si tengono in memoria come i contatti, mai su disco.
  Su disco restano solo le parole scritte che hanno portato a un impegno, tra le ultime ricerche (`no_backup/recent.json`,
  `ricerca.md`), col tipo e il colore del suo calendario: mai il titolo, il luogo, l'ora o il nome del calendario.

## Il pacchetto `events/`

- `Events.kt` è puro, coi test (`EventsTest`, `EventWordsTest`, `EventLineTest`); `Calendar.kt` è il solo che parla con
  Android (`PhoneCalendar`, e `calendarKeeper` per la spiegazione di `NoCalendar.kt`). Lo usano la ricerca e il widget: le
  regole di uno valgono per l'altro.
- `PhoneCalendar.read(from, to)` legge `CalendarContract.Instances` (una riga per ogni volta di un impegno, anche di uno che
  si ripete), lontano dal main thread, con le sole colonne che servono. Solo calendari visibili (`visible = 1`); niente di
  annullato (`STATUS`) né di rifiutato da chi ha il telefono (`SELF_ATTENDEE_STATUS`): quei due si scartano in Kotlin
  (`counts`), non nella query, perché un `NULL` non è un valore. Senza permesso, o con un errore, dà null e non lancia.
- `PhoneCalendar.before(from, to)` legge quello che è finito più indietro dalla tabella degli impegni (`CalendarContract.Events`,
  una riga per impegno, non per volta): `visible = 1`, `deleted = 0` e `LAST_DATE` nel tratto, un giorno in più per parte, poi
  tagliato in Kotlin (`over` in `Before.kt`, puro, con `EventsBeforeTest`). Di uno che non si ripete la riga è la sua volta; una
  volta cambiata di una serie (`ORIGINAL_ID`) è di quella serie; di una serie finita l'ultima volta, che finisce a `LAST_DATE`
  (Android lo calcola) e dura `DURATION` (`lengthOf`, RFC 5545). Una che si ripete per sempre non ha `LAST_DATE`: le sue volte
  sono nell'anno. `counts` e `told` come per le volte. Da `Instances` cinque anni di un allenamento settimanale sarebbero 260
  righe, e Android dovrebbe prima calcolarle; da qui è una. I due tratti si toccano senza sovrapporsi: questo fino a quello che
  finisce entro un anno fa, `between` da lì (il test con 3.000 impegni a caso).
- «Tutto il giorno» Android lo scrive in UTC, da mezzanotte del primo giorno a quella dopo l'ultimo: si legge come date
  (`firstDay`, `lastDay`), se no a Roma un compleanno sfora nel giorno dopo e a New York comincia in quello prima. Per
  questo si chiede un giorno in più per parte (`asked`) e si taglia dopo (`between`). Il cambio dell'ora è nei test.
- Titolo e luogo passano da `told` (una riga, 160 segni): un'altra app può scriverci qualsiasi cosa, anche niente.
- Di uno che si ripete si mostra una volta (`once`): quella in corso o la prossima, se no l'ultima passata. Nella ricerca per
  parole una tra gli aperti e una tra i passati (`apart`, sotto). `every` dice
  quanto spesso, dove la sua regola lo dice chiaro (`everyOf`: `FREQ` con `INTERVAL` 1); una volta cambiata di una serie,
  che non ha regola sua, si ripete e basta.
- L'ordine (`nextFirst`): quello in corso e i prossimi, per data, quelli di tutto il giorno prima degli altri dello stesso
  giorno; poi i passati, il più recente prima. `nextChange` dice quando quello che si mostra cambia da solo (un inizio, una
  fine, la mezzanotte): il widget rilegge allora, e la ricerca aperta ritrova (sotto); nessuno dei due guarda niente ogni minuto.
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
  momento), che non passano da `pieces`. La scheda di un impegno nuovo (`Plan.kt`) ha le sue, che non passano di lì. Dove una riga
  non ha posto il widget li dice coi nomi corti di giorni e mesi, «Fino a mer 30», «6 gen» (`dayShort`, `pieces` con `short`); la
  ricerca no.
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
  `Memory` come i contatti): si legge quando qualcuno scrive e la fonte è accesa, da un anno fa a un anno avanti (`YEAR`, da
  `Instances`), e accanto, su un filo suo, quello che è finito fino a cinque anni fa (`BACK`, `before`), chiesto appena Android
  ha servito l'anno (`read` lo dice, `served`). **La prima risposta non lo aspetta oltre il tempo della lettera**: se c'è già
  quando c'è l'anno viene con lui; se no la risposta va con l'anno solo, e chi l'ha avuta è avvisato una volta (`ready`) quando c'è
  tutto, e da lì ha tutto (`Planner.find`, `whole`). Le parole che nell'anno non trovano niente lo aspettano: prima non avevano
  niente da dire; le parole del tempo no, che i passati non li cercano. Quelle che nell'anno trovano qualcosa, ma non ancora la riga
  dei passati (nessun passato, o nessun aperto e il solo passato della scheda), lo aspettano entro il tempo della lettera (150 ms,
  500 alla prima ricerca, `patience`), meno 50 ms per farne le righe (`EVENTS_SPARE` in `Search.kt`), e oltre vanno con l'anno:
  arrivato dopo la prima risposta, la riga dei passati compariva sotto la scheda un momento dopo, 48 dp che spingevano giù tutto
  quello che c'era sotto, e per mezzo secondo un tocco lì non faceva niente (il revisore, 28 dicembre 2026). Chi aspetta intanto non
  è avvisato di quello che sta per avere (`given` vuoto), o tutte le fonti lente ripartirebbero per niente. Se quella più indietro
  non si legge, c'è l'anno.
  Se ne va un minuto dopo la ricerca. Mentre lo tiene ascolta il calendario: rilegge quando è fermo da 2 s, e il tempo riparte a
  ogni cambio, ma mentre continua a cambiare al più ogni 10 s (`stillAfter` e `readAgainAt` in `events/Still.kt`, puro, con
  `CalendarStillTest`; lo stesso per il widget). Chi ha i risultati sullo schermo li rifà (`ready`) solo se quello che ha letto non è
  quello che aveva dato (`Diary.sameAs`): Android avvisa per ogni sua scrittura, anche per un promemoria che suona o il colore di un
  calendario, e ogni volta ripartirebbero tutte le fonti lente, con quella che tarda in fondo. DAVx⁵ scrive una riga alla volta:
  alla prima sincronizzazione di otto anni di Baïkal (6.639 righe, corsa 52264912201) la ricerca aperta su «impegni», che rileggeva
  un secondo dopo ogni cambio, ha letto 209 volte in 103 s, 11,5 s passati a leggere, con myGlass fino al 100% di un core. **Spenta, o senza permesso, del calendario non si chiede niente, nemmeno all'avvio**
  (`SearchEventsTest`).
  Mentre ascolta, avvisa anche quando quello che ha dato cambia da solo, al prossimo inizio o fine di uno di quelli trovati o a
  mezzanotte (`nextChange` di quelli che `find` ha dato, e di un giorno chiesto anche senza niente, più 50 ms come il widget): chi
  ha i risultati li rifà con l'ora di allora, senza rileggere il calendario. Prima la ricerca aperta su «impegni» a cavallo della
  mezzanotte teneva «DOMANI» sopra le cose di oggi, e la riga «Tutto il giorno» quello che era finito (punto 9 della revisione,
  29 dicembre 2026). Parole che non trovano niente non mettono nessuna sveglia; lasciata la ricerca, o spenta, non avvisa più.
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
- **Aperto è quello che non è finito** (in corso o da venire), **passato quello che è finito**, e non si mescolano mai
  (`search/Past.kt`, puro, con `EventsPastTest`). Per le parole di un titolo o di un luogo `Diary.find` dà gli aperti, per data,
  al più 60 (`MOST_EVENTS` in `Days.kt`, dove le altre fonti ne danno 20, `Search.MOST`: un giorno di un calendario vero, Baïkal,
  28 dicembre 2026, ne aveva 22, e i due della sera mancavano senza che niente lo dicesse), poi tutti i passati, dall'ultimo
  (`apart`); di una serie la prossima volta e l'ultima passata, non le cinquanta di un anno. Sotto «Impegni» (`eventsPieces`): la scheda e gli aperti, tre righe e «Mostra altri» come in ogni gruppo
  (`few`, con `coming` e `over`: «Mostra altri» le compone tutte insieme, nella voce della sezione come per le altre fonti, righe
  leggere, due testi e la linea); in fondo al gruppo la riga dei passati col loro numero. Senza aperti la scheda è l'ultimo
  passato, e la riga c'è se ce ne sono altri. Le parole sono quelle dell'utente (il coordinatore, 28 dicembre 2026, 08:26):
  chiusa «Mostra gli impegni passati» / "Show past events", aperta «Impegni passati» / "Past events"; sotto la scheda di un
  passato «Mostra gli altri impegni passati» / "Show other past events" e «Altri impegni passati» / "Other past events"
  (`pastWords`). Toccata apre sotto di sé i passati, dall'ultimo: 5, poi
  «Mostra altri» ne aggiunge 50 alla volta (`PAST_MORE`: migliaia in una colonna sola fermerebbero lo schermo). Quello che sta
  sopra non si muove; quello sotto scende, e vale un tocco mezzo secondo dopo (`Arrivals`: le righe che si aprono hanno chiavi
  loro, `arrivals` con `own`). Ritoccata si chiude; altre parole la chiudono (`PastFold`, ricordato con `typed.trim()`). Con le
  parole del tempo («impegni», «oggi», «domani»…) è lo stesso: sotto un giorno scritto i passati stanno in fondo, piegati sotto la
  loro riga, come per le parole (`folds`, dove ce n'è uno; `design-full-days.md`, 3); sopra di loro tre righe, poi «Mostra altri»,
  al più 60 (`few`, con `coming`).
- Dove i 60 lasciano fuori qualcosa lo si dice: `Diary.finding` conta quanti ne restano nel calendario (degli aperti per le
  parole, di tutti per le parole del tempo: «impegni» con un calendario pieno, un giorno di più di 60), e `Section.left` lo porta
  fin sotto «Impegni». Quando gli aperti ci sono tutti (dopo «Mostra altri»), sotto l'ultimo c'è «Altri 140 nel calendario» /
  "140 more in the calendar" (plurale `events_beyond`; `EventsPiece.Beyond`), sopra la riga dei passati: una riga di parole
  come «Mostra altri», Small Medium. Prima di «Mostra altri» no: c'è già il numero di «Mostra altri».
  La provano `SearchEventsTest`, `EventsPastTest` e, coi 6.400 impegni di `events-past-far`, `events-beyond`, con le sue foto.
  Dove il calendario ne ha più dei 60, «Mostra altri» lo dice col «+»: «Mostra altri, 57+» (`events_more_beyond`, `EventsPiece.More`
  con `plus`; `design-full-days.md`, 3). «Altri N nel calendario» apre il calendario del telefono sul giorno dell'ultimo dei 60
  (`content://com.android.calendar/time/` e il mezzogiorno di quel giorno, col tipo `time/epoch`: `calendarOn` e `dayAt` in
  `search/DayRows.kt`), dove lo apre un'app che myGlass può aprire, che lo lascia aprire agli altri e non chiede permessi, o solo
  uno che myGlass ha (`mayOpen`, chiesto lontano dal main thread): lì TalkBack la dice come un bottone, ed è in `ink` come «Mostra
  altri», perché si tocca; dove nessuna lo apre resta una riga di parole in `soft` che non si tocca. Il Calendario degli emulatori su quell'indirizzo parte e si chiude subito, anche dalla shell,
  come cade su quello di un impegno: in `events-beyond` i giorni li apre l'amico, che dice l'indirizzo che ha avuto.
- **La giornata piena** (`design-full-days.md`, il punto 3 di `next-1.0.md`, i punti 1-5 di `after-0.9.md`): di un giorno, e di
  ogni giorno di «impegni», quello che dura tutto il giorno o è cominciato un altro giorno e va oltre questo (`long` e `fullDay`
  in `events/FullDay.kt`, puro, con `FullDayTest` e `SearchDaysTest`) sta in una riga sola, «Tutto il giorno · Compleanno di
  Giulia, Convegno a Milano», col numero e la freccia in fondo dove sono due o più (`LineRow` in `search/DayRows.kt`; `inDay`,
  `inDays` e `byDays`). Uno con le ore lungo 24 ore o più è di ogni giorno che tocca (`fills`, `lastOfDays`), anche se i giorni
  del calendario sono due: il seminario da martedì 09:00 a mercoledì 18:00 è nella riga di mercoledì, «Fino alle 18:00», e
  martedì, cominciato, dice «Fino a domani» e non «Fino alle 18:00», che si leggeva come oggi (`saidInDay` col giorno sotto cui
  sta). Così anche trovato per le parole, «seminario» martedì alle 10:00 (`said`: uno lungo, `long`, in corso che finisce dopo
  oggi), che diceva «Adesso, fino alle 18:00» (revisione del 29 dicembre 2026, `FullDayTest`). Il turno di notte di 8 ore resta della sua sera, e la mattina dopo, finché va, è fra quelli di oggi (`byDays`, con
  `going`). La linea di colore della riga sta nella colonna di quelle della scheda e delle righe, da sinistra e da destra (`dayLine`
  misura dalla riga intera: dentro il suo margine era 16 dp più in là). Sta sopra la scheda o la prima riga del giorno: lo sceglie un punto solo, `LINE_OVER_CARD` in
  `search/Past.kt` (il design la vuole sopra, e l'utente ha detto sì il 29 dicembre 2026). Toccata apre sotto di sé quelli che ha, ognuno
  con quando, «Tutto il giorno», «Fino a mercoledì 30» (`Found.Event.lined`, con la chiave del giorno, `under`), come la riga dei
  passati: sopra non si muove niente, e la riga è alta quanto la più alta delle sue due forme (`AsHighAsEither`). Con uno solo un
  tocco lo apre nel calendario. Coi caratteri oltre il 130% «Tutto il giorno» va sopra i nomi. TalkBack la dice intera, «Tutto il
  giorno: Giornata ecologica, Compleanno di Matteo, Convegno a Milano, 3», e che si apre o si chiude (`events_line_spoken`). I nomi
  stanno su una linea tagliata in fondo coi puntini, e quanti sono lo dice il numero del `Tally`; aperta, la riga dice solo «Tutto
  il giorno». (Nel widget invece i nomi sono interi, con «+N» per quelli che non ci stanno: `wholeNames`, `widget.md`.)
  Di «impegni» ogni giorno ha il suo nome sopra i suoi, come lo scrive il widget, «OGGI», «DOMANI», «MERCOLEDÌ 30» (`DayName`,
  intestazione per TalkBack, col giorno di quando si disegna: la ricerca ritrova a mezzanotte, `nextChange` nel `Planner`), e la
  scheda è il primo con le ore che non è finito. Vai apre la scheda dove si vede (`lead` in `Found.kt`, con `eventsSeen` in
  `Past.kt`, che conta come le righe): anche dove oggi ha solo cose di tutto il giorno e la scheda è il primo di domani. Dove la
  scheda è dietro «Mostra altri», o non c'è, apre il primo che si vede e non sta in una riga: alle 20:00, con tre cose di tutto il
  giorno oggi e niente con le ore, a lista chiusa si vedono OGGI e quelle tre, e Vai apriva la passeggiata di domani, che non si
  vedeva, senza segnare niente sullo schermo (revisione del 29 dicembre 2026, `SearchDaysTest`). Sotto il nome di un giorno le
  righe hanno l'ora in una colonna, cifre tabulari larghe quanto la più larga fra «22:59», o «10:59 AM» e «10:59 PM» con le 12
  ore (`widestHours`: nei caratteri di myGlass «AM» è più largo di «PM», e la colonna misurata su «10:59 PM» tagliava «10:00 AM»),
  e il titolo accanto, su una linea coi puntini (`HourRow` in `EventCard.kt`; oltre il 130%, `HOUR_LARGE`, su due); TalkBack
  «Riunione di reparto. Dalle 15:00 alle 16:00». Quello che si dice di uno di un giorno sotto il suo nome non ripete il giorno
  (`saidInDay`), e di quello in corso dice solo fino a quando, «Fino alle 10:45», anche la scheda, come il disegno e il widget:
  «fino» dice già che è in corso, e al 200% «Adesso,» restava solo su una linea. Il luogo della scheda coi caratteri grandi è a
  pezzi come le righe (`placePieces` e `Pieces`), ma mai oltre due linee, come nella 0.9.0: di due pezzi uno per linea, tagliato
  coi puntini, «Ogni settimana» / «Circolo Tennis La…», senza il puntino in fondo; uno solo su due, «Parco della» / «Montagnola».
  Il luogo di una serie andava su tre, con «Lame» da solo, e la scheda era 30 dp più alta (revisione del 29 dicembre 2026). La
  freccia e TalkBack hanno il luogo intero. Di uno che si ripete con un `INTERVAL` oltre 1 la scheda dice ogni quanto, «Ogni 2
  settimane» (`everyTimes` e `Event.times`, da `timesOf`, nella stessa lettura); «Fino 10:45» è la forma corta di «Fino alle
  10:45», per dove non c'è posto (`untilShort`, `events_until_short`; `agendaShorter` nel widget).
  **Mai più lenta**: con 6.600 impegni in un anno (`SearchEventsTest`, che stampa i tempi) un giorno guarda prima l'ora di
  ciascuno (`ofDay`: chi comincia dopo il giorno, o finisce prima, non si chiede di che giorno è, `isOn`, che costa le date di un
  fuso), e «impegni» mette in ordine solo i primi 60 (`firstByTime`, che li sceglie per ora d'inizio e solo loro ordina come
  `byTime`): sulla stessa macchina, cinque volte a turno con la versione di prima (`ab2c9ac7`), «oggi» da 1,29 ms a 0,19 di
  mediana, «domani» da 1,21 a 0,16, «impegni» da 1,43 a 1,09, e le parole come prima («dentista», «d», «riunione di»).
  `FullDayTest` prova che le vie corte danno quello che davano le lunghe, con 400 impegni a caso in quattro fusi.
- Quanto tempo fa (`agoOf`, accanto a «Passato» solo da 7 giorni): 7–13 «una settimana fa», 14–29 «N settimane fa», 30–364
  mesi di 30 giorni, da 365 anni (plurali `events_ago_*`). Uno di tutto il giorno finito ieri è «Passato», col giorno «Ieri» e
  niente «fa». I giorni sono quelli di `dayWord`: «Ieri», «lunedì 23», «12 novembre», con l'anno oltre sei mesi.
- Le misure con Baïkal e DAVx⁵ veri (`try/baikal-08`, corsa 52243445512, Android 17, sulla 0.8.0): 6.608 impegni in 8 anni sul
  server, 3.509 volte nell'anno prima e dopo; ogni ricerca le legge una volta, 2.814 volte in 146–643 ms (una volta 1.478). DAVx⁵
  di serie porta sul telefono solo gli impegni finiti negli ultimi 90 giorni, più le serie (1.366 righe di `Events`): il dentista
  di tre anni fa c'è solo se in DAVx⁵ si allunga quel limite (il limite degli impegni passati, nelle impostazioni dell'account), o
  con un calendario che li tiene tutti. Quanto costa la lettura più indietro con migliaia di impegni lo misura `events-past-far`
  (sotto, e accanto al suo esito), con 2.930 impegni più indietro e 1.360 volte nell'anno. **Android 15 serve una alla volta
  quello che si chiede al calendario**: chieste insieme, una aspettava l'altra. Più indietro finiva 44–76 ms dopo l'anno (l'anno
  713, 188 e 312 ms, più indietro 789, 232 e 386: corsa 52272744592), o finiva prima e l'anno dopo di lui (505 contro 433 ms, corsa
  52265979281). Con Android 17 vanno davvero insieme, e più indietro finisce prima cinque volte su sei (l'anno 85, 218 e 76 ms, più
  indietro 59, 177 e 83: corsa 52272747507). Per questo più indietro si chiede dopo che Android ha servito l'anno, e la prima
  risposta non lo aspetta (sopra). Chiesto così, con Android 15 è arrivato prima che l'anno fosse letto tutto in una corsa (141,
  57 e 48 ms contro 370, 400 e 141: 52282655607), e dopo in tutte e tre le ricerche di un'altra (339, 192 e 242 ms contro 115, 102
  e 79: 52291128171): lì la prima risposta è andata con l'anno, che con l'attesa di prima sarebbe arrivata dopo 192–339 ms, e la
  riga li ha avuti tutti un momento dopo. Con la 17 è arrivato dopo una volta su sei (110 contro 107 ms: 52282658829). Si legge nell'ordine della tabella, che non costa niente, e non si mette in ordine qui (lo
  fanno `apart` e `nextFirst`); la sua riga del log dice anche quel tempo.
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
- Sotto la scheda «Nuovo impegno» (`Group.Plan`, che sta sopra gli impegni) il primo che viene è una riga, alta come le altre
  (`underPlan` in `Past.kt`, test in `EventsPastTest`): due schede con la data grande una sotto l'altra sembravano gemelle («cena
  sabato», i due direttori artistici, 28 dicembre 2026). Si decide sulle sezioni in `Results`, dopo `namedIn`, nello stesso
  fotogramma in cui la scheda nuova arriva o se ne va, e la riga ha la chiave della scheda: niente si sposta un momento dopo. Filo,
  linea del calendario, riga accesa e TalkBack sono quelli di ogni riga. La scheda dell'ultimo passato, dove niente viene, resta una
  scheda; senza la scheda nuova tutto è com'era.
- Una scheda passata ha sopra il titolo la capsula «Passato» (`PastLine` in `search/PastRows.kt`): alta 22 dp, che crescono con
  la riga, 8 dp ai lati, raggio metà altezza, Small SemiBold 13 sp nel colore dei passati sullo stesso colore al 16% sopra la
  scheda; a 8 dp «3 settimane fa», Small Medium `soft`; 6 dp sotto il titolo; coi caratteri grandi va a capo (`FlowRow`). La
  linea del calendario comincia dalla capsula. È una tinta, non un vetro né un tasto. Il colore (`Theme.past`, `ui/PastTint.kt`)
  parte da un arancio di tinta 28° (`#FF871F`), o da quello del campo `past` del file del tema (`docs/THEMES.md`), e si schiarisce
  o si scurisce a passi di 0.005 finché la parola si legge 4,6:1 sulla capsula, sopra la scheda di Vai (`marked` su `foundOn`):
  una volta per tema (`PastTintTest`). 4,6 e non 4,5 perché sul vetro vero resti sopra 4,5: sul vetro di Chiaro, che lascia
  passare un po' di sfondo, la scheda vera è un poco più scura di quella che il tema calcola. TalkBack comincia la scheda con «Passato, 3 settimane fa.».
- La riga dei passati è come «Mostra altri» (48 dp, Small Medium a `ROW_TEXT`), con in fondo il numero (Small Medium `soft`) e la
  freccia `Glyph.Fold` di 18 dp, che gira aprendosi con `Motion.Unfold`, letta dove si disegna (niente si ricompone mentre gira).
  Numero e freccia sono un pezzo solo, `Tally`, che ha anche «Mostra altri», col numero di quelli che non si vedono (`EventsPiece.More`
  e `MorePast` con `left`: degli aperti fino a 60, dei passati quelli che restano dietro).
  Coi caratteri grandi il testo va a capo e il numero resta in fondo. È alta quanto la più alta delle sue due parole, chiusa e
  aperta (`AsHighAsBoth`: misura tutte e due, disegna una): al 200% «Mostra gli impegni passati» va su due righe e «Impegni
  passati» su una, e la riga cambiando parole non si accorcia, né sposta quello che c'è sotto. Il numero e la freccia restano
  dove sono. Nessuna riga sottile tra lei e il primo passato. Per TalkBack è un bottone con le stesse parole e il numero («Mostra
  gli impegni passati, 7», aperta «Impegni passati, 7») e lo stato aperto o chiuso (`expand`, `collapse`). Compose dà il nome e il
  ruolo a due nodi che inventa dentro di lei (`emitFakeNodes`): quello col nome non si preme, ed è il suo genitore che TalkBack
  legge e preme (`Reader.kt` nelle prove). Le righe dei passati sono le `EventRow` di sempre.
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
  si rilegge da sé a `nextChange`: niente ogni minuto. Dopo un cambio del calendario rilegge come la ricerca, quando è fermo
  (`stillAfter`), e quello che mostra uguale a prima non lo ridisegna (`Agenda.Known.sameAs`). Quello che ha letto resta in memoria mentre la Home non si vede, e se ne va
  quando sulla Home non c'è più un widget che lo mostra, né uno che «Annulla» può rimettere (`letGo`). Di uno che si ripete
  mostra ogni volta, non solo la prossima (`once` è della ricerca). Dice quando con le stesse `Words`, e per uno di più giorni o
  che finisce oggi un po' diverso (`inAgenda` in `widget/Agenda.kt`); dove non c'è posto più corto (`agendaShort`, `widget.md`).
  La giornata piena è come nella ricerca (`byDays`): sopra il primo di ogni giorno la sua riga di quello che dura tutto il giorno,
  e «Altri N oggi» conta anche quelli di oggi che il calendario ha dopo i 60 tenuti (`Agenda.Known.beyond`, dalla stessa lettura).
  La linea passa da `line` contro lo sfondo che ha davvero dietro.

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
- Quale app (`calendarKeeper`, con `keeperOf` puro; la domanda ad Android è una, `eventApp` in `search/EventInsert.kt`, la stessa
  della scheda di un impegno nuovo): quelle che prendono `ACTION_INSERT` di un impegno, che myGlass vede grazie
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
  Silvestro, le proposte, chi accende cosa, quando si legge e quando no, quando si contano i calendari e cosa dice senza, la riga
  dei passati nella prima risposta quando più indietro arriva nel tempo della lettera),
  `EventsPastTest` (aperti e passati, le serie, quanto tempo fa, cosa c'è sotto «Impegni», le chiavi per `Arrivals`),
  `EventsBeforeTest` (la tabella degli impegni, `DURATION`, i due tratti che si toccano, le due letture insieme, più indietro
  chiesto dopo l'anno, la prima risposta che non lo aspetta e chi viene avvisato, le parole che lo aspettano), `PastTintTest`.
- Nella Preview della release i gruppi `events`, `events-more`, `events-seen` ed `events-seen-more` (`prove-controlli.md`): spenti non si legge
  niente, il sì e il no di Android, la scheda, la mappa, il calendario su quel giorno, un cambio, più di 2.000 volte, un
  titolo di 10.000 lettere, il permesso tolto, il log e i file senza una parola degli impegni, e le foto in ogni tema. I passati
  in `events-past`, `events-past-more` (TalkBack, e 6.400 impegni in otto anni scritti nel database del calendario: la riga li ha
  tutti anche dove più indietro arriva dopo l'anno) ed `events-past-seen` (le foto `past`, `open`, `fold`, `series`, `yesterday`
  sotto Chiaro su una foto scura, Scuro, Carta e al 200%). Del widget
  `AgendaTest` e i gruppi `agenda` e `agenda-more`, e nel debug le foto del gruppo `agenda`. Senza calendari `events-none` ed
  `events-none-seen`: il widget, «domani», «impegni», la pagina, la spiegazione che apre il Calendario dell'emulatore, poi un
  calendario che arriva, si nasconde e torna; e le foto sopra la foto scura e al 200%. Fossify prende `ACTION_INSERT` e Android
  lo chiama «Calendario», quindi il tasto dice «Apri Calendario»: lo ha visto la scheda di `EventApp`, che è la stessa domanda
  (`ci/preview-try-fossify-row-17`), non una prova di questo ramo.
