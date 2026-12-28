# La testa della voce: quattro frasi nella ricerca (1.0.0)

28 dicembre 2026, il direttore artistico. Il passo 1 di `design-1.0-voice.md`: niente permessi né microfono, buono anche per chi scrive.
I nomi degli esempi sono inventati; quello vero dell'utente non si scrive mai (`[nome]`). **Già nella 0.9.0**: «metti la sveglia alle
sette» non ha più la scheda «Nuovo impegno» (3a0089f9, `Written.alarm`), e «Dentista martedì alle 15.» si chiama «Dentista» (3bbf0789).

## Quattro regole per tutte

- **La testa aggiunge e non toglie.** Una frase capita cerca la sua X *anche* nella fonte che nomina, come se X fosse scritta da sola; il
  resto è la ricerca di oggi sulla frase intera. Così una frase presa male («Dov'è l'amore», una canzone) non perde niente. Toglie
  qualcosa solo la scheda di timer e sveglia, certa dalle sole parole nello stesso fotogramma, come un conto.
- **Niente parte da solo**: lo fa un dito sulla sua riga. Vai non accende, non mette timer né sveglie: con la voce, o con una tastiera
  che detta, può arrivare senza che nessuno guardi. Prima del tocco non esce niente; dopo, all'orologio vanno solo dei numeri.
- Si legge come `wordsOf`: maiuscole, accenti, apostrofi dritti o curvi e i segni in fondo («.», «?», «!») non contano, e nemmeno «per
  favore», «grazie», «please» ai capi. La forma apre la frase. Oltre 200 segni no, come `Written`. Una frase con due ordini: nessuno.
- **La casa si aspetta.** Una frase detta arriva intera, come una prima lettera: la casa fuori memoria andrebbe in fondo (`aside`),
  sotto il web, e Vai aprirebbe il web. Per Dove e Casa, con Casa accesa, la casa è una fonte lenta aspettata come un posto appena
  permesso (`ALLOWED`, 3 s), e intanto restano le righe di prima; oltre, in fondo come oggi.

## Le frasi

**1. Dove**: `dov'è | dove è | dove si trova | dove sta | dove sono | dove` + X; `where is | where's | where are | where` + X. X, da una a
quattro parole senza l'articolo in testa, si cerca **tra le persone**: chi vive in casa (`whoLives`) e i contatti.
Valgono: «dov'è Anna» · «Dov'è Anna?» · «dov’è Anna Rossi» · «dove è Luca» · «Dove Anna?» (Whisper, Home Assistant) · «dove si
trova Luca» · «dove sta la nonna» · «where is Anna» · «Where's Luca?» · «where is grandma».
Non valgono: «dove», «dov'è» da soli · «di dov'è Anna» (non apre la frase) · «dovete chiamare Anna» · «Dov'è l'amore», «where to eat»
(nessuna persona: resta la ricerca di oggi, canzone e web compresi).

**2. Casa**: `accendi | spegni | apri | chiudi` (o `accendere`, `spegnere`, `aprire`, `chiudere`) + X; `turn on | switch on | turn off
| switch off | open | close` + X, e `turn | switch` + X + `on | off`. X si cerca **tra le cose di casa** (`inHouse`) col verbo chiesto
(On, Off, Open, Close); con «apri», «open» anche **tra le app**.
Valgono: «accendi la luce in cucina» · «Accendi la luce in cucina.» · «spegni la plafoniera» · «spegni le luci» · «apri le tapparelle
in sala» · «chiudi la tenda» · «apri Spotify» (l'app) · «turn on the kitchen light» · «turn the porch light off» · «open the blinds».
Non valgono: «accendi» da solo · «apri il mare» (né una cosa né un'app) · «accendi la luce alle 8» (X non è una cosa: resta la scheda
«Accendi la luce» di oggi) · «spegnimento automatico» · «apri il cancello» (si vede, senza tasto: myGlass non apre mai quello che fa
entrare in casa, `ThingKind.verbs`).

**3. Timer**: `[attiva | imposta | metti | avvia | fai partire] [un | il] timer [di | da | per | a] D`; `[set | start] [a] timer [for]
D` e `[set | start] [a] D timer`. D: un numero in cifre o a parole («un», «a», «an» compresi) con `secondi | secondo | sec | minuti |
minuto | min | ore | ora | h` (`seconds | second | sec | secs | minutes | minute | min | mins | hours | hour | hr | hrs`), anche due o
tre di fila («1 ora e 20 minuti», «1 ora e 20», «2 minuti e 30 secondi», «1 hour 20 minutes»), e «mezz'ora», «un quarto d'ora», «un'ora
e mezza», «half an hour», «an hour and a half», «1h30», «1,5 ore». Da 1 secondo a 24 ore (`EXTRA_LENGTH`).
Valgono: «timer di 10 minuti» · «attiva un timer di dieci minuti» · «Attiva un timer di 10 minuti.» · «imposta un timer da 5 min» ·
«metti il timer a mezz'ora» · «timer 1 ora e 20» · «timer di 90 secondi» · «set a timer for 10 minutes» · «set a 5 minute timer» ·
«timer for half an hour».
Non valgono: «timer» (le azioni dell'Orologio, come oggi) · «timer alle 15» (un'ora, non quanto) · «timer di 10 minuti per la pasta»
(l'etichetta è per dopo) · «comprare un timer da cucina» · «timer di 25 ore».

**4. Sveglia**: quello che `writtenIn` legge con un'ora (`Clue.Hour`, anche «tra 20 minuti»), senza ripetizione né fine, con un titolo
fatto **solo** di parole di chi mette una sveglia (`SETS`, `ALARMS`, «wake», «me», «up» e le parolette di `LITTLE`), e il giorno in cui
l'orologio la farà suonare: la prima volta che viene quell'ora. «domani», «stasera», un giorno della settimana valgono solo se sono
quello. L'ora come per un impegno, e tutte le parole della sveglia partono presto come «sveglia» (`EARLY_WORDS` + svegliami,
svegliarmi, svegliaci, sveglie, alarms, wake): da 4 a 11 mattina, da 1 a 3 pomeriggio, «di sera», «pm» e 13-23 come scritto.
Valgono (lunedì 28 alle 22): «sveglia alle 7» · «svegliami alle 7» · «metti la sveglia alle sette e mezza» · «Metti la sveglia alle
sette.» · «sveglia domani alle 6:45» · «punta la sveglia alle 5» · «sveglia alle 23» (oggi) · «svegliami tra 20 minuti» (22:20) · «set
an alarm for 7am» · «wake me up at 6:30».
Non valgono: «sveglia» (azioni dell'Orologio) · «sveglia giovedì alle 7» (non è la prossima: meglio niente che il giorno sbagliato) ·
«sveglia ogni giorno alle 7» (dopo) · «comprare una sveglia domani alle 15» («Nuovo impegno», come oggi) · «sveglia Anna alle 7» (sotto).

## Cosa si vede

**Dove**: nessuna riga nuova. Le righe di oggi per X tra le persone: chi vive in casa prima, col volto, il nome, «In casa · da 2 ore»,
«Fuori casa» o la zona, e la freccia della mappa; poi i contatti. Un contatto che non vive lì ha la riga di sempre: myGlass non sa dove
sia, e non lo dice. Con «dove» spento nella fonte la riga lo dice, come oggi. Vai e TalkBack come oggi (Vai apre il contatto, mai la mappa).

**Casa**: nessuna riga nuova. Le righe di oggi per X in «Casa»; **la prima il cui tasto dice il verbo chiesto ha il tasto
nell'accento** (`theme.own.accent`, la parola in `onAccent`), come «Conferma», con le stesse misure: disegnato 40 dp, 48 per il dito,
largo quanto la sua parola più larga. Una alla volta (`pagine.md`): la sceglie la lettera, e se la sua parola cambia (dopo il tocco, o
da sola) l'accento se ne va e non passa a un'altra. Le altre come oggi: una già accesa ha «Spegni» grigio e dice «Accesa». Prese e
clima: «Accendi» nell'accento, poi «Conferma». Al 200% il tasto è sotto (`narrowHouse`), uguale. Vai non comanda: se la prima riga non
apre niente, abbassa la tastiera. TalkBack come oggi («Accendi, Luce cucina», con stanza e stato). Le app di «apri X» stanno in «App»
come se X fosse scritta da sola: «apri Spotify» e Vai aprono Spotify, come «Spotify» e Vai oggi.

**Timer e Sveglia**: una scheda nuova, sorella di «Nuovo impegno» (`PlanCard`), **prima di tutto** (`Group.Clock`, dopo i conti).
- Il titolo del gruppo: «Nuovo timer» / «New timer», «Nuova sveglia» / «New alarm». Poi 16 dp ai lati, 12 sopra e sotto; a sinistra
  l'**icona vera dell'orologio** come nell'elenco delle app (`AppMark`, 40 dp, piatta: dice chi lo fa, e nessun segno nuovo), 12 dp, in
  `Type.Section` (22 sp, inchiostro) quanto o quando, e 3 dp sotto in `Small` tenue chi lo fa. Alta 73 dp, 99 col titolo. Premuta,
  l'inchiostro al 14% (`PRESSED`), angoli `ROUND - EDGE`; mai accesa.
- Quanto, in cifre: «10 minuti», «1 ora e 30 minuti», «1 minuto e 30 secondi» / «10 minutes», «1 hour and 30 minutes». Quando: «Domani,
  alle 07:00», «Oggi, alle 23:00» / «Tomorrow, at 7:00 AM», con le ore del telefono (`Words`). Sotto: «Lo avvia Orologio» / «Clock
  starts it», «La mette Orologio» / «Clock sets it», col nome dell'app.
- Al 200% va a capo a pezzi interi («1 ora» | «e 30 minuti», «Domani,» | «alle 07:00»), la riga sotto in due; niente si taglia.
- TalkBack: un nodo, un tasto: «Nuovo timer: 10 minuti. Lo avvia Orologio», «Nuova sveglia: domani, alle 07:00. La mette Orologio»;
  il doppio tocco «Apri in Orologio» (`find_open_in`).
- Sotto c'è il web, col suo titolo; niente «Scrivi … in», «Nuovo impegno», «Da ascoltare» (`writes` e `canSend` come con un conto).
  Vai non la apre mai (`byGo` falso): se è la prima abbassa la tastiera. Un tocco conta come sulla scheda dell'impegno (`cameFor`, `ran`).
- **Quale orologio**: chi risponde a `ACTION_SET_TIMER` (`ACTION_SET_ALARM`), esportato, dell'utente principale, nell'elenco delle
  app. **Può** se la sua attività non vuole permessi (`ActivityInfo.permission` nullo) o ne vuole uno che myGlass ha. Si sceglie quello
  che Android apre già, se può; se no, tra quelli che possono, il più aperto (`opened.json`), poi per nome. Con due orologi la scheda
  nomina quello che userà, e la pagina Ricerca lo dice.
- **Quando nessuno può** (oggi l'Orologio di GrapheneOS, che vuole `SET_ALARM`): la stessa scheda, e sotto, in inchiostro come
  «controlla che si ripeta», «Si apre Orologio: lì lo avvii tu» / «Opens Clock: start it there» («lì la metti tu» / «set it there»); il
  tocco apre l'orologio come l'elenco delle app, senza passargli niente. Nessun orologio nell'elenco: né scheda né riga nella pagina.
- Pagina Ricerca, accanto a «Nuovi impegni»: «Timer e sveglie» / «Timers and alarms», acceso dall'inizio (`FROM_THE_START`, `Clock`
  in `search.json`), con «Come “timer di 10 minuti”: lo avvia Orologio, solo se tocchi la riga» / «Like “10 minute timer”: Clock
  starts it, only if you tap the row», o «… si apre Orologio, e lo avvii lì» / «… opens Clock, and you start it there».
  `search_private` aggiunge «“Nuovo timer” e “Nuova sveglia” all'orologio, che riceve solo quanto o a che ora».

## Cosa resta uguale, e chi vince

- «dove», «apri», «accendi», «timer», «sveglia» da soli: la ricerca di oggi. Un'app che si chiama «Dove» si trova scrivendo «dove»;
  con «dove Anna» resta se la frase intera la trova. Canzoni e titoli («Chiudi gli occhi»): «Da ascoltare» e la nota restano.
- **«sveglia Anna alle 7» è un impegno**: «Nuovo impegno: Sveglia Anna, martedì 29, alle 07:00». Vince la scheda che porta tutte le
  parole: quella dell'orologio non può dire «Anna», e una scheda che lascia cadere una parola mente un po'. Così `Written.alarm` vuole
  tutte le parole del titolo di chi mette una sveglia, non solo la prima.

## Dopo il tocco

- **Casa**: come oggi, «Accendo…» e poi lo stato nuovo; tornare indietro è il tasto, che dice l'altro verbo. **Dove**: come oggi.
- **Timer e sveglia**: si apre l'orologio (`EXTRA_SKIP_UI` falso) e la ricerca si chiude come per ogni app. Quello di Android (e, dal
  sorgente, quello di GrapheneOS) mostra il timer che corre col tasto per toglierlo, o la sveglia nuova tra le altre; Clock You chiede
  prima se avviarlo; Fossify Clock lo avvia (provato senza interfaccia). myGlass non dice niente di suo: non sa cosa ha fatto
  l'orologio, e la sola conferma vera, con ogni orologio, è il suo schermo.
- **«Annulla» non c'è.** Android non ha una richiesta per togliere un timer o una sveglia di un'altra app (`ACTION_DISMISS_TIMER`
  zittisce uno che suona; `ACTION_DISMISS_ALARM`, con l'orologio di Android, salta la prossima volta, e gli altri non lo promettono), e
  myGlass non sa cosa l'orologio ha creato. Si toglie nell'orologio, che è aperto proprio lì.
- Un orologio che rifiuta o non c'è più: l'avviso di sempre (`sayNotOpened`, nel log solo il tipo dell'errore), e la ricerca resta.
  Timer e sveglie non vanno tra le ultime ricerche, come impegni nuovi e note.

## Per chi lo fa

- `search/Errand.kt`, puro: `errandIn(typed, now, zone, locale): Errand?` (`Where(who)`, `Turn(verb, what)`, `Timer(seconds)`,
  `Alarm(day, time)`), coi numeri a parole e `quantity` di `Written.kt` resi `internal`, non copiati. Ogni lettera, sul main thread
  (`SearchSpeedTest`). `search/Clocks.kt` parla con Android in `warm`, lontano dal main thread, come `EventInsert`; la scelta è pura.
- Nessuna riga in `<queries>` (gli orologi si vedono per l'icona, come i calendari), nessun permesso. Al tocco `ACTION_SET_TIMER` con
  `EXTRA_LENGTH`, o `ACTION_SET_ALARM` con `EXTRA_HOUR` ed `EXTRA_MINUTES`; niente `EXTRA_MESSAGE`; il componente nominato e basta.
- `Group.Clock`, `Found.Clock` (`byGo` falso, `saysWhatItDoes`), `search/ClockCard.kt`; `Search.slow` e `aside` per l'attesa della
  casa; `HouseRow` e `Act` col verbo chiesto; `Plan.kt` e `Written.kt` per la sveglia. Testi accanto a `find_plan*` e
  `search_new_events*`, ore, minuti e secondi con `plurals`.
- Test: `ErrandTest`, `ErrandPhrasesTest` (le frasi di qui, e quelle di Whisper, myCar e Home Assistant di `design-1.0-voice.md`),
  la scelta dell'orologio, `PlanTest`, `WrittenTest`. Preview: un gruppo con l'amica come Plancia e come orologio, con e senza
  permesso sulla sua attività (dice cosa riceve: solo numeri), foto nei quattro temi e al 200%; Fossify Clock e Clock You veri.
- Nello stesso ramo `ricerca.md`, `ricerca-casa.md`, `ricerca-scrivere.md`; le foto passano dall'`estetica` prima di `main`.

**Dopo**: l'etichetta («per la pasta», scritta sulla scheda prima del tocco), le sveglie che si ripetono (`EXTRA_DAYS`), «le luci della
cucina» con la barra della stanza, «alza / abbassa le tapparelle», «apri il wifi» con le pagine di Android.
