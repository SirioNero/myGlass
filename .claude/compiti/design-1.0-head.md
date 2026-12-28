# La testa della voce: quattro frasi nella ricerca (1.0.0)

28 dicembre 2026, il direttore artistico. Il primo passo di `design-1.0-voice.md` (sezione 7.1): niente permessi, niente microfono, buono
anche per chi scrive. Il nome di una persona negli esempi è inventato; quello vero dell'utente non si scrive mai (`[nome]`).
**Già nella 0.9.0** (`release/v0.9.0`): «metti la sveglia alle sette» non ha più la scheda «Nuovo impegno» (3a0089f9, `Written.alarm`), e
«Dentista martedì alle 15.» è «Dentista» (3bbf0789). Qui non si rifanno.

## La regola di tutto

- **La testa aggiunge e non toglie.** Una frase capita cerca la sua X *anche* nella fonte che nomina, come se X fosse scritta da sola;
  tutto il resto è la ricerca di oggi sulla frase intera. Così una frase capita male («Dov'è l'amore», una canzone) non perde niente.
  Toglie qualcosa solo la scheda di timer e sveglia, che è certa dalle sole parole, nello stesso fotogramma, come un conto.
- **Niente parte da solo.** La fa un dito sulla sua riga: Vai non accende, non mette timer né sveglie (con la voce, o con una tastiera
  che detta, Vai può arrivare senza che nessuno guardi). Prima del tocco niente esce; dopo, all'orologio vanno solo dei numeri.
- Si legge come `wordsOf`: maiuscole, accenti, apostrofi dritti o curvi e i segni in fondo («.», «?», «!») non contano; via anche «per
  favore», «per piacere», «grazie», «please» ai due capi. La forma deve aprire la frase. Oltre 200 segni no, come `Written`.
- **La casa si aspetta.** Una frase detta arriva tutta insieme, come una prima lettera: la casa che non è in memoria andrebbe in fondo
  (`aside`), sotto il web, e Vai aprirebbe il web. Per una frase di Dove o di Casa, con Casa accesa, la casa è una fonte lenta che si
  aspetta come un posto appena permesso (`ALLOWED`, 3 s): intanto restano le righe di prima. Oltre, in fondo come oggi.

## Le frasi

**1. Dove.** `dov'è | dove è | dove si trova | dove sta | dove sono | dove` + X; `where is | where's | where are | where` + X. X (1-4
parole, senza l'articolo in testa) si cerca **tra le persone**: chi vive in casa (`whoLives`) e i contatti.
Valgono: «dov'è Anna» · «Dov'è Anna?» · «dov’è Anna Rossi» · «dove è Luca» · «Dove Anna?» (Whisper, Home Assistant) · «dove si trova
Luca» · «dove sta la nonna» · «where is Anna» · «Where's Luca?» · «where is grandma».
Non valgono: «dove» e «dov'è» da soli (niente X) · «di dov'è Anna» (non apre la frase) · «dovete chiamare Anna» (non è «dove») ·
«Dov'è l'amore» e «where to eat» (nessuna persona: resta la ricerca di oggi, canzone e web compresi).

**2. Casa.** `accendi | accendere | spegni | spegnere | apri | aprire | chiudi | chiudere` + X; `turn on | switch on | turn off |
switch off | open | close` + X, e `turn | switch` + X + `on | off`. X si cerca **tra le cose di casa** (`inHouse`) col verbo chiesto
(On, Off, Open, Close). Con «apri» / «open» X si cerca anche **tra le app**, come se fosse scritta da sola.
Valgono: «accendi la luce in cucina» · «Accendi la luce in cucina.» · «spegni la plafoniera» · «spegni le luci» · «apri le tapparelle in
sala» · «chiudi la tenda» · «apri Spotify» (l'app) · «turn on the kitchen light» · «turn the porch light off» · «open the blinds».
Non valgono: «accendi» da solo · «apri il mare» (né una cosa né un'app: ricerca di oggi) · «accendi la luce alle 8» (X non è una cosa:
resta la scheda «Accendi la luce» di oggi) · «spegnimento automatico» (non è il verbo) · «apri il cancello» (si vede, ma senza tasto:
myGlass non apre mai quello che fa entrare in casa, `ThingKind.verbs`).

**3. Timer.** `[attiva | imposta | metti | avvia | fai partire] [un] timer [di | da | per] D`; `[set | start] [a] timer [for] D` e
`[set | start] [a] D timer` («5 minute timer»). D: un numero in cifre o a parole («un», «a», «an» compresi) con `secondi | secondo |
sec | minuti | minuto | min | ore | ora | h` (`seconds | second | sec | secs | minutes | minute | min | mins | hours | hour | hr | hrs`),
anche due o tre di fila («1 ora e 20 minuti», «1 ora e 20», «2 minuti e 30 secondi», «1 hour 20 minutes»), «mezz'ora», «un quarto
d'ora», «un'ora e mezza», «half an hour», «an hour and a half», «1h30», «1,5 ore». Da 1 secondo a 24 ore (`EXTRA_LENGTH`).
Valgono: «timer di 10 minuti» · «attiva un timer di dieci minuti» · «Attiva un timer di 10 minuti.» · «imposta un timer da 5 min» ·
«metti un timer di mezz'ora» · «timer 1 ora e 20» · «timer di 90 secondi» · «set a timer for 10 minutes» · «set a 5 minute timer» ·
«timer for half an hour».
Non valgono: «timer» (le azioni dell'Orologio, come oggi) · «timer alle 15» (un'ora, non quanto) · «timer di 10 minuti per la pasta»
(parole in più: l'etichetta è per dopo) · «comprare un timer da cucina» · «timer di 25 ore».

**4. Sveglia.** Quello che `writtenIn` legge con un'ora (`Clue.Hour`, anche «tra 20 minuti»), senza ripetizione né fine, e con un titolo
fatto **solo** delle parole di chi mette una sveglia: `SETS`, `ALARMS`, «wake», «me», «up», e le parolette (`LITTLE`). Quindi «sveglia
alle 7», «svegliami alle 7», «metti / imposta / punta la sveglia alle sette e mezza», «set an alarm for 7am», «wake me up at 7», «alarm at
6:30». Il giorno è quello in cui l'orologio la fa suonare, la prima volta che viene quell'ora: «domani», «stasera», un giorno della
settimana valgono solo se sono quello. L'ora si legge come per un impegno, e le parole della sveglia partono presto come «sveglia»
(`EARLY_WORDS` + svegliami, svegliarmi, svegliaci, sveglie, alarms, wake): da 4 a 11 è mattina, 1-3 pomeriggio, «di sera», «pm» e
13-23 come scritto. La scheda dice l'ora prima del tocco.
Valgono (lunedì 28 alle 22): «sveglia alle 7» · «svegliami alle 7» · «metti la sveglia alle sette e mezza» · «Metti la sveglia alle
sette.» · «sveglia domani alle 6:45» · «punta la sveglia alle 5» · «sveglia alle 23» (oggi) · «svegliami tra 20 minuti» (22:20) · «set
an alarm for 7am» · «wake me up at 6:30».
Non valgono: «sveglia» (azioni dell'Orologio) · «sveglia giovedì alle 7» (non è la prossima: niente, meglio niente che il giorno
sbagliato) · «sveglia ogni giorno alle 7» (si ripete: dopo) · «comprare una sveglia domani alle 15» (la scheda «Nuovo impegno», come
oggi) · «sveglia Anna alle 7» (vedi sotto).

## Cosa si vede

**Dove**: nessuna riga nuova. Le righe di oggi per X, al loro posto tra le persone: chi vive in casa prima, col volto, il nome, «In casa
· da 2 ore», «Fuori casa» o la zona, e la freccia della mappa; poi i contatti. Un contatto che non è in casa ha la sua riga di sempre:
myGlass non sa dove sia, e non lo dice. Con «dove» spento nella fonte la riga lo dice, come oggi. Vai e TalkBack come oggi (Vai apre il
contatto, mai la mappa).

**Casa**: nessuna riga nuova. Le righe di oggi per X in «Casa»; **la prima il cui tasto dice adesso il verbo chiesto ha il tasto
nell'accento** (`theme.own.accent`, la parola in `onAccent`), come «Conferma»: disegnato 40 dp, 48 per il dito, largo quanto la sua
parola più larga, niente cambia di misura. Una sola alla volta (`pagine.md`). Le altre come oggi; una già accesa ha «Spegni» grigio, e
la riga dice «Accesa». L'accento va con la parola: se la cosa cambia da sola, o dopo il tocco, la parola diventa l'altra e l'accento
se ne va (niente si sposta; `Press` già non conta il tocco entro mezzo secondo). Prese e clima: «Accendi» nell'accento, poi «Conferma»
come oggi. Al 200% il tasto è sotto (`narrowHouse`), uguale. Vai non comanda mai: se la prima riga non apre niente, abbassa la
tastiera. TalkBack come oggi («Accendi, Luce cucina», con stanza e stato). Con «apri X» le app trovate stanno in «App» come se X fosse
scritta da sola: «apri Spotify» e Vai aprono Spotify, come «Spotify» e Vai oggi.

**Timer e Sveglia**: una scheda nuova, sorella di «Nuovo impegno» (`PlanCard`), **prima di tutto** (`Group.Clock`, dopo i conti).
- Titolo del gruppo, come gli altri: «Nuovo timer» / «New timer», «Nuova sveglia» / «New alarm».
- Riga: 16 dp ai lati, 12 sopra e sotto, a sinistra l'**icona vera dell'orologio** come nell'elenco delle app (`AppMark`, 40 dp,
  piatta), 12 dp, poi in `Type.Section` (22 sp, inchiostro) quanto o quando, e 3 dp sotto in `Small` tenue chi lo fa. Alta 73 dp, 99
  col titolo. Premuta l'inchiostro al 14%, angoli `ROUND - EDGE`; mai accesa. L'icona dice chi lo fa: è l'unica cosa che le parole
  non fanno vedere a colpo d'occhio, e nessun segno nuovo.
- Quanto, sempre in cifre: «10 minuti», «1 ora e 30 minuti», «45 secondi», «1 minuto e 30 secondi» / «10 minutes», «1 hour and 30
  minutes». Quando: «Domani, alle 07:00», «Oggi, alle 23:00» / «Tomorrow, at 7:00 AM», con le ore come le scrive il telefono (`Words`).
- Sotto: «Lo avvia Orologio» / «Clock starts it», «La mette Orologio» / «Clock sets it» (il nome è quello dell'app).
- Al 200% quanto e quando vanno a capo a pezzi interi («1 ora» | «e 30 minuti», «Domani,» | «alle 07:00»), la riga sotto in due;
  niente si taglia, l'icona resta 40 dp al centro.
- TalkBack: un nodo, un tasto: «Nuovo timer: 10 minuti. Lo avvia Orologio», «Nuova sveglia: domani, alle 07:00. La mette Orologio»;
  per il doppio tocco «Apri in Orologio» (`find_open_in`).
- Sotto la scheda resta il web (col suo titolo, non è il primo); niente «Scrivi … in», «Nuovo impegno», «Da ascoltare»: con lei in
  cima `writes` e `canSend` fanno come con un conto. Vai non la apre mai (`byGo` falso): se è la prima abbassa la tastiera e basta.
- Un tocco conta mezzo secondo dopo che è arrivata, e il secondo di due svelti no (`cameFor`, `ran`), come la scheda dell'impegno.
- **Quale orologio**: chi risponde a `ACTION_SET_TIMER` (per la sveglia `ACTION_SET_ALARM`), esportato, dell'utente principale e
  nell'elenco delle app. **Può** se la sua attività non vuole permessi (`ActivityInfo.permission` nullo) o vuole uno che myGlass ha
  (`checkSelfPermission`). Si sceglie: quello che Android apre già per quell'azione, se può; se no, tra quelli che possono, il più
  aperto (`opened.json`), poi il primo per nome. Con due orologi la scheda nomina quello che userà, e la pagina Ricerca lo dice.
- **Quando nessuno può** (oggi l'Orologio di GrapheneOS, che vuole `SET_ALARM`): la stessa scheda, con sotto, in inchiostro come «controlla
  che si ripeta», «Si apre Orologio: lì lo avvii tu» / «Opens Clock: start it there» (sveglia: «lì la metti tu» / «set it there»); il
  tocco apre l'orologio come dall'elenco delle app, senza passargli niente. Senza nessun orologio nell'elenco, né scheda né riga
  nella pagina.
- Pagina Ricerca, prima di «Sul web», accanto a «Nuovi impegni»: «Timer e sveglie» / «Timers and alarms», acceso dall'inizio
  (`FROM_THE_START`, `Clock` in `search.json`), sotto «Come “timer di 10 minuti”: lo avvia Orologio, solo se tocchi la riga» / «Like
  “10 minute timer”: Clock starts it, only if you tap the row»; se non può, «… si apre Orologio, e lo avvii lì» / «… opens Clock, and
  you start it there». `search_private` aggiunge «“Nuovo timer” e “Nuova sveglia” all'orologio, che riceve solo quanto o a che ora».

## Cosa resta uguale, e chi vince

- «dove», «apri», «accendi», «timer», «sveglia» da soli: la ricerca di oggi (l'Orologio con le sue azioni). Un'app che si chiama «Dove»
  si trova scrivendo «dove», come oggi; «dove Anna» cerca Anna tra le persone, e l'app resta se la frase intera la trova.
- Canzoni e titoli («Dov'è l'amore», «Chiudi gli occhi»): la testa non trova la persona o la cosa e non aggiunge niente; «Da
  ascoltare» e la nota restano.
- **«sveglia Anna alle 7» è un impegno**: «Nuovo impegno: Sveglia Anna, martedì 29, alle 07:00». Vince la scheda che porta tutte le
  parole: quella dell'orologio non può dire «Anna» (l'etichetta è per dopo), e una scheda che lascia cadere una parola mente un po'.
  Quindi `Written.alarm` diventa più stretto: tutte le parole del titolo devono essere di chi mette una sveglia, non solo la prima.
- Una frase con due ordini («accendi la luce e metti un timer»): nessuno.

## Dopo il tocco

- **Casa**: come oggi, la riga dice «Accendo…» e poi lo stato nuovo; l'accento se ne va con la parola. Tornare indietro è il tasto,
  che adesso dice l'altro verbo. **Dove**: come oggi.
- **Timer e sveglia**: si apre l'orologio (`EXTRA_SKIP_UI` falso), e la ricerca si chiude come per ogni app aperta. Quello di
  GrapheneOS mostra il timer che corre, col tasto per toglierlo, o la sveglia nuova tra le altre; Clock You chiede prima «Avviare il
  timer?»; Fossify Clock lo avvia (con l'interfaccia non provato). myGlass non dice niente di suo: non sa cosa ha fatto l'orologio, e
  la sola conferma vera, per ogni orologio, è il suo schermo.
- **«Annulla» non c'è**: Android non ha una richiesta per togliere un timer o una sveglia messi da un'altra app (`ACTION_DISMISS_TIMER`
  zittisce solo uno che suona; `ACTION_DISMISS_ALARM`, con l'orologio di Android, salta la prossima volta, e gli altri non lo
  promettono), e myGlass non sa cosa l'orologio ha creato. Si toglie nell'orologio, che è aperto proprio lì.
- Un orologio che rifiuta o non c'è più: l'avviso di sempre (`sayNotOpened`, nel log solo il tipo dell'errore), la ricerca resta.
- Timer e sveglie non vanno mai tra le ultime ricerche, come impegni nuovi e note.

## Per chi lo fa

- `search/Errand.kt`, puro, senza Android: `errandIn(typed, now, zone, locale): Errand?` con `Where(who)`, `Turn(verb, what)`,
  `Timer(seconds)`, `Alarm(day, time)`. Usa `wordsOf`, i numeri a parole e `quantity` di `Written.kt` (resi `internal`, non copiati),
  e `writtenIn` per la sveglia. In `Search.now`, ogni lettera, sul main thread: dentro `SearchSpeedTest`.
- `search/Clocks.kt` parla con Android, in `warm`, lontano dal main thread, come `EventInsert`; la scelta è una funzione pura, con test.
  Nessuna riga nuova in `<queries>`: gli orologi si vedono per la loro icona, come i calendari. Nessun permesso nuovo.
- `Group.Clock`, `Found.Clock` (`byGo` falso, `saysWhatItDoes`), `Searching.run`, `search/ClockCard.kt`; `Search.slow` e `aside` per la
  casa che si aspetta; `HouseRow`/`Act` col verbo chiesto; `Plan.kt` (`alarm` stretto), `Written.kt` (`EARLY_WORDS`).
- Al tocco: `ACTION_SET_TIMER` con `EXTRA_LENGTH`, o `ACTION_SET_ALARM` con `EXTRA_HOUR` ed `EXTRA_MINUTES`; `EXTRA_SKIP_UI` falso,
  niente `EXTRA_MESSAGE`, il componente dell'orologio nominato e di nessun altro.
- Testi in `values/` e `values-it/` accanto a `find_plan*` e `search_new_events*`; ore, minuti, secondi con `plurals`.
- Test: `ErrandTest`, `ErrandPhrasesTest` (tutte le frasi di qui, e quelle di Whisper, myCar e Home Assistant di
  `design-1.0-voice.md`, sezione 2), la scelta dell'orologio, `PlanTest` e `WrittenTest` per la sveglia. Preview: un gruppo `errand`
  con l'amica come Plancia e come orologio, con e senza permesso sulla sua attività (dice cosa riceve: solo numeri), foto nei quattro
  temi e al 200%; con Fossify Clock e Clock You veri, `apps-clocks`.
- Note da aggiornare nello stesso ramo: `ricerca.md` (la testa), `ricerca-casa.md` (l'accento e l'attesa), `ricerca-scrivere.md` (la
  sveglia e la scheda). Le foto passano dall'`estetica` prima di `main`.

**Dopo**: l'etichetta di timer e sveglia («per la pasta», con le parole sulla scheda prima del tocco), le sveglie che si ripetono
(`EXTRA_DAYS`), «le luci della cucina» con la barra della stanza, «alza / abbassa le tapparelle», «apri il wifi» con le pagine di Android.
