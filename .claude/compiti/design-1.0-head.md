# La testa della voce: quattro frasi nella ricerca (1.0.0)

28 dicembre 2026, il direttore artistico. Passo 1 di `design-1.0-voice.md`: niente microfono, buono anche per chi scrive. Un permesso
solo, `SET_ALARM`, perché l'orologio di Android avvii timer e sveglie (sì dell'utente, 28 dicembre 2026).
Nomi inventati; quello vero dell'utente mai (`[nome]`). **Già nella 0.9.0**: niente «Nuovo impegno» per «metti la sveglia alle sette»
(3a0089f9, `Written.alarm`), e «Dentista martedì alle 15.» si chiama «Dentista» (3bbf0789).

## Per tutte

- **Aggiunge, non toglie.** Una frase capita cerca la sua X anche nella fonte che nomina, come se X fosse scritta da sola (prima quello
  che trova X, poi la frase intera, senza doppi); il resto è la ricerca di oggi, così una frase presa male («Dov'è l'amore», una
  canzone) non perde niente. Toglie solo la scheda di timer e sveglia, certa dalle parole come un conto, e con Casa accesa la riga della
  nota sotto una frase della casa (sotto, «Cosa resta uguale»).
- **Niente parte da solo**: lo fa un dito sulla sua riga, mai Vai, che con una tastiera che detta arriva senza che nessuno guardi. Prima
  del tocco non esce niente; dopo, all'orologio vanno solo numeri.
- Si legge con `wordsOf`: maiuscole, accenti, apostrofi e segni in fondo («.», «?», «!») non contano, né «per favore», «grazie»,
  «please» ai capi. La forma apre la frase; oltre 200 segni, o con due ordini, niente. Per una sveglia e un timer le parole gentili
  non contano dovunque, e una domanda vale l'ordine: «mi metti la sveglia alle 7?», «can you set a timer for 10 minutes» (`asked`);
  una frase che chiede una sveglia non dà mai un «Nuovo impegno» (revisione del 29 dicembre 2026).
- **La casa si aspetta.** Con una frase di Dove o di Casa, e Casa accesa, la casa fuori memoria va tra le fonti lente (`slow`, non
  `aside`) con la pazienza di un posto appena permesso (`ALLOWED`, 3 s): se no arriva sotto il web, e Vai aprirebbe il web. Le righe che
  spinge giù valgono un tocco mezzo secondo dopo (`Arrivals`); oltre i 3 s va in fondo, come oggi.

## Le frasi

**1. Dove**: `dov'è | dove è | dove si trova | dove sta | dove` + X; `where is | where's | where` + X. X, senza l'articolo in testa, si
cerca **tra le persone**: chi vive in casa (`whoLives`) e i contatti.
Valgono: «dov'è Anna» · «Dov'è Anna?» · «dov’è Anna Rossi» · «dove è Luca» · «Dove Anna?» (Whisper, Home Assistant) · «dove si trova
Luca» · «dove sta la nonna» · «where is Anna» · «Where's Luca?» · «where is grandma».
Non valgono: «dove», «dov'è» da soli · «di dov'è Anna» (non apre la frase) · «dovete chiamare Anna» · «where to eat» · «Dov'è
l'amore», se nessuno si chiama così (la ricerca di oggi, canzone compresa).

**2. Casa**: `accendi | spegni | apri | chiudi` (o `accendere`, `spegnere`, `aprire`, `chiudere`) + X; `turn on | switch on | turn off
| switch off | open | close` + X, e `turn | switch` + X + `on | off`. X si cerca **tra le cose di casa** (`inHouse`) col verbo chiesto
(On, Off, Open, Close); con «apri» e «open» anche tra le app e le impostazioni di Android (`Pages`).
Valgono: «accendi la luce in cucina» · «Accendi la luce in cucina.» · «spegni la plafoniera» · «spegni le luci del soggiorno» · «apri
le tapparelle in sala» · «chiudi la tenda» · «apri Spotify» (l'app) · «apri il wifi» (la pagina) · «turn on the kitchen light» · «turn
the porch light off».
Non valgono: «accendi» da solo · «apri il mare» (niente con quel nome) · «accendi la luce alle 8» (X non è una cosa: resta «Nuovo
impegno», come oggi) · «spegnimento automatico» · «apri il cancello» (si vede, senza tasto: myGlass non apre mai quello che fa entrare).

**3. Timer**: `[attiva | imposta | metti | avvia | fai partire | attivami | impostami | mettimi | avviami] [un | il] [mio] timer [di |
da | per | a] D`; `[set | start] [me | up] [a | my] timer [for] D` e `[set | start] [me | up] [a] D timer`. D: un numero (in cifre, o a parole come le legge `Written`, più «sessanta», «novanta», «sixty», «ninety»)
con `secondi | secondo | sec | minuti | minuto | min | ore | ora | h` (`seconds | second | sec | secs | minutes | minute | min | mins |
hours | hour | hr | hrs`), anche due o tre di fila («1 ora e 20 minuti», «1 ora e 20», «2 minuti e 30 secondi»); o «mezz'ora», «un
quarto d'ora», «tre quarti d'ora», «un'ora e mezza», «un'ora e un quarto», «un'ora e tre quarti», «mezzo minuto», «half an hour», «an
hour and a half», «a quarter of an hour», «an hour and a quarter», «three quarters of an hour», «half a minute», «1h30», «1,5 ore»; o
come lo scrive un orologio, la lettera attaccata al numero: «10m», «2h 30m», «1h», «90s» («10 m» staccato no: sono metri). Da 1
secondo a 24 ore (`EXTRA_LENGTH`).
Valgono: «timer di 10 minuti» · «attiva un timer di dieci minuti» · «Attiva un timer di 10 minuti.» · «imposta un timer da 5 min» ·
«metti il timer a mezz'ora» · «timer 1 ora e 20» · «timer di 90 secondi» · «set a timer for 10 minutes» · «set a 5 minute timer» ·
«timer for half an hour» · «set me a timer for 10 minutes» · «start me a timer for 10 minutes» · «set up a timer for 10 minutes» ·
«set my timer for 10 minutes» · «mettimi un timer di 10 minuti» · «impostami un timer di 5 minuti» · «metti il mio timer di 10 minuti» ·
«timer di un'ora e un quarto» · «timer di mezzo minuto» · «set a timer for an hour and a quarter» · «timer 2h 30m» · «timer 90s» ·
«Timer di un quarto d'ora.».
Non valgono: «timer» (le azioni dell'Orologio, come oggi) · «timer alle 15» (un'ora, non quanto) · «timer di 10 minuti per la pasta»
(l'etichetta è per dopo) · «comprare un timer da cucina» · «timer di 25 ore» · «set a timer for 7» (un numero solo non è quanto) ·
«metti il mio timer alle 8», «set my timer at 8» (un'ora: niente, e nemmeno un «Nuovo impegno»).

**4. Sveglia**: quello che `writtenIn` legge con un'ora (`Clue.Hour`, anche «tra 20 minuti»), senza ripetizione né fine, col titolo
fatto solo di parole della sveglia (`SETS`, `ALARMS`, «wake», «me», «up», «us», «my», «mia», «mie», «presto», «molto», «prestissimo», «early», «very», e le parolette di `LITTLE`; anche tra chi la mette e la sua parola, «set me an alarm», «set up an alarm», «set my alarm», «metti la mia sveglia»; le parole gentili, dovunque, e come la si chiede non sono un nome), e il cui momento è il primo a
venire con quell'ora e quei minuti: quando suonerà quella che l'orologio mette. «domani», «stasera», un giorno valgono solo se sono
quello. L'ora come per un impegno, e le parole che svegliano qualcuno partono presto come «sveglia» (`EARLY_WORDS` + svegliami,
svegliarmi, svegliaci; «wake» solo con me, us, up; «sveglie», «alarms» solo in un titolo tutto della sveglia, «set up alarms at 6»: «funeral wake at 6»
e «check alarms at 5» restano del pomeriggio): da 4 a 11 è mattina, «pm», «di sera» e 13-23 come scritto. Da 1 a 3 senza
mattino né pomeriggio («am», «pm», «di notte», «del mattino», «del pomeriggio», «di sera», «stanotte»), e non scritta come un'ora di 24
(«03:00»), è la prima a venire tra notte e pomeriggio, come suona l'orologio (deciso dall'utente il 29 dicembre 2026): «svegliami alle
3» alle 23 è alle 03:00 di domani, alle 10 alle 15:00 di oggi; «sveglia domani alle 3» alle 10 è stanotte alle 03:00, alle 2 di notte
niente. Solo per la sveglia: un impegno alle 3 resta del pomeriggio.
La seconda volta di un'ora che viene due volte, la notte in cui l'ora torna indietro, non vale: l'orologio suonerebbe alla prima.
Un'ora che quella notte non c'è, dove l'ora salta avanti («sveglia alle 02:30» il 28 marzo a Roma), non dà scheda: cosa suonerebbe non
è sicuro, e la scheda direbbe un'ora che non è scritta.
Dopo le parole della sveglia «for» dice l'ora, come «at», e «per le» come sempre: «set an alarm for 7», «metti la sveglia per le 7»;
non in un impegno («dinner for 4», «table for 2 at 8») né in un timer («set a timer for 7» resta niente).
Valgono (lunedì 28 alle 22): «sveglia alle 7» · «svegliami alle 7» · «metti la sveglia alle sette e mezza» · «Metti la sveglia alle
sette.» · «sveglia domani alle 6:45» · «punta la sveglia alle 5» · «sveglia alle 23» (oggi) · «svegliami tra 20 minuti» (22:20) · «set
an alarm for 7am» · «set an alarm for 7» · «sveglia per le 6 e mezza» · «wake me up at 6:30».
Non valgono: «sveglia» (le azioni dell'Orologio) · «sveglia giovedì alle 7» (non è la prima: meglio niente che il giorno sbagliato) ·
«sveglia ogni giorno alle 7» (dopo) · «comprare una sveglia domani alle 15» («Nuovo impegno», come oggi) · «sveglia Anna alle 7» (sotto).

## Cosa si vede

**Dove**: nessuna riga nuova; quelle di oggi per X tra le persone. Chi vive in casa prima: volto, nome, «In casa · da 2 ore», «Fuori
casa» o la zona, la freccia della mappa (con l'interruttore «dove» di Plancia spento la riga dice che la fonte non lo dice); poi i
contatti, con la riga di sempre: di loro myGlass non sa dove siano, e non lo dice. Vai apre il contatto, mai la mappa; TalkBack come oggi.

**Casa**: nessuna riga nuova; quelle di oggi per X, e **una sola ha il tasto nell'accento** (`theme.own.accent`, la parola in
`onAccent`, come «Conferma»): la prima, nell'ordine in cui arrivano, il cui tasto dice il verbo chiesto. Ce l'ha finché il suo tasto
lo dice, e non passa a un'altra. Misure di oggi: 40 dp disegnato, 48 per il dito, largo quanto la sua parola più larga. Una luce già
accesa ha «Spegni» grigio e dice «Accesa». Prese e clima: «Accendi» nell'accento, poi «Conferma», e sotto il nome «Tocca ancora» al
posto dello stato (dalle foto del 29 dicembre: nello stesso accento «Conferma» era solo un'altra parola). X che è una stanza dà la sua plancia,
senza accento. Al 200% il tasto va sotto (`narrowHouse`), uguale. Vai su una cosa abbassa la tastiera; TalkBack come oggi («Accendi,
Luce cucina», stanza e stato).

**Timer e Sveglia**: una scheda sorella di «Nuovo impegno» (`PlanCard`), **prima di tutto** (`Group.Clock`, dopo i conti).
- Titolo del gruppo «Nuovo timer» / «New timer», «Nuova sveglia» / «New alarm». Poi 16 dp ai lati, 12 sopra e sotto; a sinistra
  l'**icona vera dell'orologio**, come nell'elenco delle app (`AppMark`, 40 dp, piatta: dice chi lo fa, e nessun segno nuovo); 12 dp;
  quanto o quando in `Type.Section` (22 sp, inchiostro); 3 dp sotto, chi lo fa in `Small` tenue. Premuta, l'inchiostro al 14%
  (`PRESSED`), angoli `ROUND - EDGE`; mai accesa, mai accento.
- Quanto, in cifre: «10 minuti», «30 minuti» (anche per «mezz'ora»), «1 ora e 30 minuti», «1 minuto e 30 secondi» / «10 minutes»,
  «1 hour and 30 minutes». Quando: «Domani, alle 07:00», «Oggi, alle 23:00» / «Tomorrow, at 7:00 AM», con le ore del telefono
  (`Words`); «Stanotte, alle 03:00» / «Tonight, at 3:00 AM» dove suona da mezzanotte alle 04:59 e la si legge da mezzogiorno del
  giorno prima, e resta così dopo mezzanotte; prima di mezzogiorno «Domani» (revisione del 29 dicembre 2026; `dayWord`,
  `find_clock_tonight`). La scheda guarda di nuovo a mezzogiorno e a mezzanotte (`nextDayWord`). Sotto, col verbo di quello che resta da fare: «Avvialo con Orologio» / «Start it with Clock», «Mettila con
  Orologio» / «Set it with Clock», col nome dell'app («Lo avvia Orologio» si leggeva come fatto: correzione del 28 dicembre).
- Al 200% va a capo a pezzi interi («1 ora» | «e 30 minuti», «Domani,» | «alle 07:00», «Stanotte,» | «alle 03:00»); niente si taglia.
- TalkBack, un nodo e un tasto: «Nuovo timer: 10 minuti. Avvialo con Orologio», «Nuova sveglia: domani, alle 07:00. Mettila con
  Orologio», «Nuova sveglia: stanotte, alle 03:00. Mettila con Orologio» / «New alarm: tonight, at 3:00 AM. Set it with Clock»;
  il doppio tocco «Avvia in Orologio» / «Start in Clock», «Metti in Orologio» / «Set in Clock» (`find_clock_start_in`,
  `find_clock_set_in`); dove si apre e basta, «Apri in Orologio» (`find_open_in`).
- Sotto, il web col suo titolo; niente «Scrivi … in», «Nuovo impegno», «Cerca … in», come sotto un conto (`writes`, `canSend`):
  dove c'è la scheda (`clockCard`); senza, la ricerca di sempre. Vai
  non la apre mai (`byGo` falso): abbassa la tastiera. Il tocco conta come sulla scheda dell'impegno (`cameFor`, `ran`). Quando il
  momento della sveglia passa, la scheda se ne va.
- **Quale orologio**: chi risponde a `ACTION_SET_TIMER` (`ACTION_SET_ALARM`), esportato, nell'elenco delle app. **Può** se la sua
  attività non vuole permessi (`ActivityInfo.permission` nullo) o ne vuole uno che myGlass ha. Si prende quello che Android apre già,
  se può; se no, tra quelli che possono, il più aperto (`opened.json`), poi per nome. Con due orologi, anche dallo stesso nome, la
  scheda mostra icona e nome di quello che userà.
- L'Orologio di Android vuole `SET_ALARM`, che myGlass ha: lui può, e col tocco avvia il timer o mette la sveglia, e si apre lì.
- **Quando nessuno può** (un orologio che vuole un permesso che myGlass non ha): la stessa scheda; sotto, in inchiostro come «controlla che si
  ripeta», «Si apre [app]: lì lo avvii tu» / «Opens [app]: start it there» («lì la metti tu» / «set it there»), le ultime parole
  unite (U+00A0), che al 200% vanno a capo insieme e l'ultima non resta sola («Si apre Friend: lì lo / avvii tu», «Opens Friend:
  start it / there» prima, revisione del 29 dicembre 2026), e il tocco apre l'orologio come l'elenco delle app, senza passargli
  niente. Nessun orologio nell'elenco: né scheda né riga nella pagina.
- Pagina Ricerca, dopo «Nuovi impegni»: «Timer e sveglie» / «Timers and alarms», acceso dall'inizio (`FROM_THE_START`; `Clock` in
  `search.json`), con «Come “timer di 10 minuti”: lo avvia Orologio, solo se tocchi la riga» («lo» e «avvia» uniti, che «lo» non resti
  solo in fondo a una riga) / «Like “10 minute timer”: Clock starts
  it, only if you tap the row», o «… si apre [app], e lo avvii lì» / «… opens [app], and you start it there» (l'orologio del timer).
  `search_private` dice «messaggi, note, impegni, timer e sveglie nuovi» / «messages, notes, new events, timers and alarms», e dopo il
  calendario «“Nuovo timer” e “Nuova sveglia” all’orologio, solo quanto e a che ora» / «“New timer” and “New alarm” to the clock,
  only how long and what time».

## Cosa resta uguale, e chi vince

- «dove», «apri», «accendi», «timer», «sveglia» da soli: la ricerca di oggi. L'app «Dove» si trova scrivendo «dove»; con «dove Anna»
  resta solo se la frase intera la trova, come oggi. Canzoni e titoli («Chiudi gli occhi»): «Da ascoltare» resta, subito sotto quello
  che il telefono trova; la riga della nota e «Fanne una nota» no, come sotto ogni frase della casa che la testa capisce (`mayJot` in
  `Writes.kt`; il direttore artistico, 29 dicembre 2026). Restano con l'infinito in testa, come si scrive una cosa da fare («aprire un
  conto in banca»), e sotto «dov'è». Con Casa spenta nessuna riga della casa può venire, e una frase presa così non perde niente:
  sotto «Chiudi gli occhi» e «Chiudi la valigia» la riga della nota e «Fanne una nota» restano (revisione del 29 dicembre 2026).
- **«sveglia Anna alle 7» è un impegno**: «Nuovo impegno: Sveglia Anna, martedì 29, alle 07:00». Vince la scheda che porta tutte le
  parole: quella dell'orologio non può dire «Anna», e una scheda che lascia cadere una parola mente un po'. Così `Written.alarm` guarda
  anche la parola dopo quella della sveglia, saltati gli articoli: un nome («Anna», «la nonna») è chi va svegliato, ed è un impegno; una
  parolina («per la palestra») o niente è una sveglia, e con l'etichetta, per ora, nessuna scheda.

## Dopo il tocco

- **Casa**: «Accendo…», poi lo stato nuovo; si torna indietro con lo stesso tasto, che dice l'altro verbo. **Dove**: come oggi.
- **Timer e sveglia**: si apre l'orologio (`EXTRA_SKIP_UI` falso) e la ricerca si chiude, come per ogni app. Nella prova della voce
  quello di Android mostra il timer che corre, col tasto per toglierlo; Clock You chiede prima se avviarlo; Fossify Clock lo avvia e lo
  dice in una notifica. myGlass non dice niente di suo: non sa cosa ha fatto l'orologio, e la conferma vera è il suo schermo.
- **«Annulla» non c'è.** Android non ha una richiesta per togliere il timer o la sveglia di un'altra app (`ACTION_DISMISS_TIMER` zittisce
  uno che suona; `ACTION_DISMISS_ALARM` salta la prossima volta, e non con ogni orologio), e myGlass non sa cosa l'orologio ha creato:
  si toglie nell'orologio, che è aperto proprio lì.
- Un orologio che rifiuta o non c'è più: l'avviso di sempre (`sayNotOpened`, nel log solo il tipo dell'errore); la ricerca resta.
  Timer e sveglie non vanno tra le ultime ricerche né in una ricerca tenuta, come gli impegni nuovi.

## Per chi lo fa

- `search/Errand.kt`, puro: `errandIn(typed, at, zone, locale): Errand?` con `Where(who)`, `Turn(verb, what)`, `Timer(seconds)`,
  `Alarm(day, time)`. D col lettore di `Written.kt` (`count`, `quantity`), reso `internal` e non copiato, coi secondi solo lì.
  `Search.now` lo chiama a ogni lettera con `writtenAt`, come la scheda dell'impegno; la scheda sta in `now` perché Vai (`firstOf`)
  la veda prima delle app. `SearchSpeedTest` ne misura il tempo.
- `search/Clocks.kt` chiede ad Android in `warm`, lontano dal main thread, come `EventInsert`; la scelta è pura. Nessuna riga in
  `<queries>` (gli orologi si vedono per l'icona, come i calendari); un permesso, `SET_ALARM`, normale: Android non chiede niente a
  chi installa, e myGlass con lui non può fare altro. Al tocco `ACTION_SET_TIMER` con `EXTRA_LENGTH`, o
  `ACTION_SET_ALARM` con `EXTRA_HOUR` ed `EXTRA_MINUTES`, al componente scelto e a nessun altro; niente `EXTRA_MESSAGE`.
- `Group.Clock`, `Found.Clock` (`byGo` falso, `saysWhatItDoes`), `search/ClockCard.kt`; `slow`, `aside` e `patience` per la casa;
  `HouseRow` e `Act` col verbo chiesto; `Plan.kt` e `Written.kt` per la sveglia. Testi accanto a `find_plan*` e `search_new_events*`,
  con `plurals` per ore, minuti e secondi.
- Test: `ErrandTest`, `ErrandPhrasesTest` (le frasi di qui, e quelle di Whisper, myCar e Home Assistant in `design-1.0-voice.md`), la
  scelta dell'orologio, `PlanTest`, `WrittenTest`. Preview: l'amica come Plancia e come orologio, senza permesso sulla sua attività e
  con uno suo, che myGlass non ha (dice cosa riceve: solo numeri), l'Orologio dell'emulatore, che avvia il timer, nei quattro temi e al
  200%; poi Fossify Clock e Clock You veri.
- Nello stesso ramo `ricerca.md`, `ricerca-casa.md`, `ricerca-scrivere.md`; le foto passano dall'`estetica` prima di `main`.

**Dopo**: l'etichetta («per la pasta», scritta sulla scheda prima del tocco), le sveglie che si ripetono (`EXTRA_DAYS`), «spegni le luci
del soggiorno» con la barra della stanza invece della prima luce, «alza / abbassa le tapparelle».
