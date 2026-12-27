# Disegno della 0.9.0 (direttore artistico, 27 dicembre 2026)

Per chi scrive il codice. Il piano è `release-0.9.md`. I bozzetti stanno sul ramo `design/0.9` (`git fetch --no-tags origin design/0.9 && git show
FETCH_HEAD:9-nota.png > …`), sopra le foto vere della Preview, 2 px per dp. Le regole comuni sono quelle di `design-0.8.md` (pezzo 0).

**Decisioni del coordinatore** (27 dicembre), sulle domande rimaste aperte:

- «Vai» non apre mai la scheda e non scrive mai una nota: esce solo quello che un dito manda, sulla riga che dice dove va.
- La riga della nota c'è già con due parole, per chi ha scelto dove vanno; la proposta a chi non ha mai scelto, da tre.
- Le app di note che si possono scegliere: chi risponde ad `ACTION_CREATE_NOTE`, e chi prende un testo condiviso (`ACTION_SEND`, `text/plain`) ed è nella
  categoria delle note dell'elenco di F-Droid che myGlass ha già (`ricerca-scaricare.md`). Niente elenco scritto a mano.
- Una nota con un giorno scritto non ha scadenza, per ora: è quello che c'è scritto. Con un'ora c'è già la scheda dell'impegno.
- Verso un elenco di casa il segno è il nostro (`Jot`), non l'icona di Plancia: quella sta sulle righe che aprono Plancia.
- Il testo più lungo che un elenco prende lo dice Plancia nella sua risposta, e la riga lo dice prima di mandarlo.
- Una nota «forse scritta» non si tocca, per ora: che Plancia apra quell'elenco in Home Assistant è un'idea per dopo. Il segno `Unsure` è nuovo, e va bene.
- L'interruttore delle note in Plancia sta sotto quello della porta, come gli altri quattro: senza la porta aperta non arriva niente.
- Home Assistant tiene ogni azione anche nella sua cronologia (di solito 10 giorni), col testo della nota: Annulla la toglie dall'elenco, non da lì. Lo
  dicono Plancia e il patto; qui si dice «dall'elenco», e non si promette altro.
- Due cose che il disegno ha supposto e che chi scrive verifica: la scala dei caratteri al 200% (quella di Android: 14→26, 16→28, 18→30, 22→35), e che
  sopra una foto scura le righe nuove hanno lo stesso inchiostro delle altre (`OverHome`).

## 9. Scrivere dalla ricerca: un impegno, una nota (`9-impegno.png`, `9-nota.png`, `9-scelta.png`, `9-forse.png`)
**L'idea.** Quello che si scrive può uscire in due posti, e la riga dice dove prima del tocco: un **impegno nuovo**, che si apre già riempito nell'app
calendario (`Intent.ACTION_INSERT`, nessun permesso), e una **nota**, in un elenco di casa con Plancia o in un'app di note. Esce solo col tocco sulla sua
riga: **Vai non le apre e non le accende mai**. Nessun vetro né fondo nuovo, nessun accento: segni e scritte `ink` e `soft`, fondi `hint`.

**Il peso**, una regola sola, pura, in `search/Jot.kt`:
```kotlin
fun writes(typed: String, now: List<Section<*>>) = typed.trim().split(' ').count { it.isNotBlank() } >= 2 && now.none { it.group == Group.Apps || it.group == Group.Sums }
```
Con una parola, o con un'app o un conto in cima, nessuna riga per scrivere. La scheda: `writes`, un impegno capito, l'interruttore acceso. La nota:
`writes` e un posto scelto. La proposta: `writes`, tre parole, mai scelto, non zittita. Tutte in `Search.last()`, come il web: ci sono o no con la lettera,
e quando non ci sono più vanno via subito (oggi in `under` un gruppo di `last` che manca resta con le parole di prima fino alla risposta lenta).
### L'impegno
**Dove.** `Group.Plan`, titolo «Nuovo impegno» / “New event”, subito prima di `Web`: sotto tutto quello che il telefono trova, sopra il web.
**La scheda**, sorella di quella del pezzo 8 ma mai accesa (non è di Vai): senza fondo, 12 dp sopra e sotto, `ROW_SIDE` ai lati, contenuto centrato in
verticale. In L1 l'icona (40 dp, come nelle righe) dell'app che risponde ad `ACTION_INSERT`, la predefinita o l'unica; con più app e nessuna
predefinita `MarkTile` col segno nuovo `NewDay`, un foglio di calendario col più (il percorso in fondo). In L2:
1. il titolo capito, `Type.Head` `ink`, con la maiuscola, al più due righe;
2. 1 dp sotto, **quando**, `Type.Section` `ink`, in un `FlowRow` di pezzi interi («Martedì 29,» «alle 15:00»): dove non sta, le ore vanno sotto;
3. 3 dp sotto, `Type.Small` `soft`: «Si apre in %1$s, già riempito» / “Opens in %1$s, filled in”; senza un nome «Si apre nel calendario, già riempito».
Alta 12 + 19,4 + 1 + 26,6 + 3 + 18 + 12 = 92 dp. Premuta come le altre righe. Il tocco apre l'app con titolo, inizio, fine (un'ora dopo, o la seconda ora
scritta), `ALL_DAY`, `RRULE`, e la ricerca si chiude come per ogni risultato. Salva chi la riceve; nel log niente.
**Quando c'è** (`search/Plan.kt`, puro, coi test, accanto a `Days.kt`; parole intere, delle due lingue): un'**ora col suo segno** («alle 15», «ore 9»,
«dalle 9 alle 10», «15:30», “at 3pm”) o una **data col mese** («12 gennaio», «12/1», «dal 12 al 16 gennaio»), **e** un titolo che resta tolte quelle parole
e le parolette ai bordi (il, alle, dal, di, per; the, at, on). Un giorno della settimana, «oggi», «domani» valgono solo con un'ora. Così «venerdì 17»,
«Formula 1», «meteo domani», «farmacia aperta domenica», «ricetta pollo alle mandorle», «10:30» non danno niente (la colonna di `9-impegno.png`).

| Si scrive | Quando (la scritta grande; le parole del giorno sono quelle del pezzo 8; ore come il telefono, 12 o 24) |
|---|---|
| giorno e ora | «Martedì 29, alle 15:00» / “Tuesday 29, at 3:00 PM” (nuova: «alle %1$s» / “at %1$s”) |
| due ore | «Domani, lunedì 28, 9:00 – 10:00» |
| una data | «Martedì 12 gennaio, tutto il giorno» / “Tuesday 12 January, all day” |
| più giorni | «Martedì 12 – sabato 16 gennaio»: tutto il giorno, il 16 compreso |
| solo l'ora | «Oggi, domenica 27, alle 11:00»; «Domani, lunedì 28, alle 11:00» se è passata |
| «ogni martedì» | «Ogni martedì, alle 18:00» / “Every Tuesday, at 6:00 PM”: `FREQ=WEEKLY;BYDAY=TU` |
| data già passata | l'anno dopo, con l'anno: «Venerdì 3 dicembre 2027, alle 20:00» |

**Il giorno di un impegno nuovo**, uguale nella tabella qui sopra. Le parole della scheda di un impegno trovato (`dayWord` del
pezzo 8: «Oggi», «Domani», fino a sei giorni «Venerdì 1», poi «8 gennaio», con l'anno oltre sei mesi) e il nome del giorno sempre: dopo «Oggi» e «Domani», davanti
a una data. Nessun segno in più: lo dicono le parole. Una riga, in `events/` accanto a `day`:
```kotlin
fun Words.planned(date: LocalDate, today: LocalDate) = when (val w = dayWord(date, today)) { is DayWord.Weekday -> first(day(w)); is DayWord.Date -> first("${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)} ${day(w)}"); else -> "${first(day(w))}, ${day(DayWord.Weekday(date))}" }
```
«dentista venerdì prossimo alle 15» scritto giovedì 31 è «Domani, venerdì 1, alle 15:00» (chi voleva l'8 lo vede da «Domani»), scritto mercoledì «Venerdì 1,
alle 15:00» (dal numero), scritto venerdì «Venerdì 8 gennaio, alle 15:00». La tabella: «Martedì 29, alle 15:00»; «Domani, lunedì 28, 9:00 – 10:00»; «Martedì 12
gennaio, tutto il giorno»; «Martedì 12 – sabato 16 gennaio» (il mese una volta); «Oggi, domenica 27, alle 11:00»; «Ogni martedì, alle 18:00»; «Venerdì 3 dicembre
2027, alle 20:00». Nel bozzetto, a 100%, «Domani, venerdì 1, alle 15:00» e «Venerdì 8 gennaio, alle 15:00» stanno in una riga; dove non stanno le ore vanno
sotto, intere (`FlowRow`). TalkBack dice la data intera: «domani, venerdì 1 gennaio, alle 15:00».

Niente luogo capito: lo si scrive nel calendario. **Vai** mai sulla scheda (`byGo` falso): quando è la prima riga, per la regola di sempre non c'è una
migliore e Vai abbassa la tastiera; il web resta sotto, a un tocco. È il solo caso che cambia: prima «dentista martedì alle 15» con Vai andava al web.
### La nota
**Dove.** `Group.Jot`, senza titolo (come `FromWeb`), dopo `Stores` e prima di `FromWeb`: con le righe che mandano fuori le parole. 8 dp sotto «Mostra
altri», 20 dopo un gruppo. Il web resta sopra e resta di Vai.
**La riga**, `Touched` come quella del web (almeno 58 dp, 8 sopra e sotto): in L1 `MarkTile` col segno nuovo `Jot`
(`M4.5 6.5H17.5M4.5 11H14M4.5 15.5H10M12.5 20L13.1 17.6L18.8 11.9L20.6 13.7L14.9 19.4Z`) verso un elenco di casa, l'icona dell'app verso un'app. Titolo
`Type.Body` «Scrivi “%1$s” in %2$s» / “Write “%1$s” in %2$s” (il testo con `short()`, al più due righe); dettaglio `Type.Small` `soft` «Elenco di casa,
con %1$s» / “A list at home, through %1$s”, o «Si apre %1$s col testo» / “Opens %1$s with the text”. Un segno accanto al campo è scartato: non dice
dove va, e quel posto è della X.
**Gli stati**, verso la casa (verso un'app si apre l'app col testo e la ricerca si chiude: niente «Scritta»). Bozzetto `9-forse.png`, accanto agli altri.
Il **titolo** dice cosa si sa dell'elenco: con «Scrivi “…” in Note» la riga non c'è, con «Scritta in Note» c'è (`Glyph.Check`), con «Forse scritta in Note» non si
sa (`Unsure`, segno nuovo in `Marks.kt`: `M8.25 8.75A3.75 3.75 0 1 1 14.41 11.62C13.1 12.7 12 13.4 12 14.75V15.25M12 18.75V18.85`, un punto di domanda alto quanto
il Check). Il **dettaglio**, una riga coi puntini, dice perché o cosa fare: `soft` se va tutto bene, `ink` se no; mai rosso, mai «errore». Un tocco che non ha
mandato niente cambia solo il dettaglio, mai il titolo né il segno. Le parole cambiano con una dissolvenza (una durata di `ui/Motion.kt`); nessun timer, niente si
riprova da solo, il testo resta nel campo in ogni stato. Un `when` senza `else` su `Outcome`, uno per `note` e uno per `unnote`:

| Risposta a `note` | L1 | Titolo / dettaglio | Il tocco sulla riga |
|---|---|---|---|
| prima del tocco | Jot | «Scrivi “%1$s” in %2$s» / «Elenco di casa, con %1$s» `soft` | `note`, con `OneCall` |
| in corso (≤ 12 s) | Jot | uguale / «Scrivo…» / “Writing…” `soft` | niente: un tocco alla volta |
| `done` | Check | «Scritta in %1$s» / “Written in %1$s”; il testo `soft`; Annulla se c'è `undo` | niente; Annulla fa `unnote` |
| `sent`, `Silent` (attesa finita, eccezione, `null`, Plancia caduta), `Unknown` (e `ok`, `late`: non sono di `note`) | Unsure | «Forse scritta in %1$s» / “Maybe written in %1$s”; «Controlla l’elenco» / “Check the list” `ink`; niente Annulla | niente: non è un tasto |
| `busy`; un tocco mentre un'altra chiamata è in corso o tarda | Jot | uguale / «Riprova tra poco» / “Try again shortly” `ink` | riprova |
| `unavailable`, `no_answer` | Jot | uguale / «L’elenco non risponde» / “The list isn’t answering” `ink` | riprova |
| `no_network` | Jot | uguale / «Nessuna rete» `ink` (`house_why_network`) | riprova |
| `refused` | Jot | uguale / «Plancia va ricollegata» `ink` (`house_why_refused`) | apre Plancia |
| `not_allowed`, `off`, `not_set_up`; e prima del tocco con `notes` `off` | Jot | uguale / «%1$s non lo permette ancora» / “%1$s doesn’t allow it yet” `ink` | apre Plancia |
| `changed` (e si richiede `lists`) | Jot | uguale / «L’elenco non c’è più» / “The list is gone” `ink` | la pagina Ricerca, su «Scrivi le note in» |
| `SecurityException` | Jot | uguale / «Plancia non accetta questa myGlass» `ink` (`search_house_refuses`) | niente |
| prima del tocco, `typed.trim().length` > `longest` | Jot | «Troppo lungo per %1$s» / “Too long for %1$s”; «Al più %1$d lettere» / “%1$d letters at most” `soft` (plurals) | niente: non è un tasto |

| Risposta a `unnote` | L1 | Titolo / dettaglio | Annulla |
|---|---|---|---|
| in corso | Check | «Scritta in %1$s» / «Tolgo…» / “Taking it out…” `soft` | al 40% (`WAITS`), non si tocca |
| `done` | Jot | «Scrivi “%1$s” in %2$s» / «Tolta dall’elenco» / “Taken out of the list” `soft`; il tocco scrive di nuovo | se ne va |
| `sent`, `Silent`, `Unknown` (e `ok`) | Unsure | «Forse tolta da %1$s» / “Maybe taken out of %1$s”; «Controlla l’elenco» `ink`; non è un tasto | se ne va |
| `changed` | Check | «Scritta in %1$s» / «Cambiata nell’elenco: non tolta» / “Changed in the list: not taken out” `ink` | se ne va |
| `late` | Check | uguale / «Troppo tardi per annullare» / “Too late to undo” `ink` | se ne va |
| `busy`, `unavailable`, `no_answer`, `no_network`, `refused`, `not_allowed`, `off`, `not_set_up`, `SecurityException` | Check | uguale / le parole della nota per la stessa risposta, `ink` | resta: si ritocca |

**Uguali.** `sent`, un'attesa finita, Plancia muta o caduta e una risposta che questa myGlass non conosce sono «Forse»: dire «Non scritta» sarebbe falso se è partita.
`unavailable` e `no_answer` per chi guarda sono la stessa cosa (riprova più tardi); `not_allowed`, `off` e `not_set_up` si aggiustano tutti in Plancia, con le
parole che la pagina Ricerca usa già per la casa. Nessun prefisso «Non scritta:»: lo dicono il titolo rimasto «Scrivi…» e il segno.
**Forse: il tocco non fa niente.** Riscriverla subito può metterla due volte, e per un minuto Plancia risponde `busy` a quella riga: un tasto che nel primo minuto
dice «Riprova tra poco» e dopo scrive un doppione è peggio di niente. Aprire Plancia non serve: sul telefono ha solo le impostazioni, l'elenco lì non si vede.
Chi vuole riscriverla la riscrive: una riga vale per le sue parole, cambiate (anche di una lettera, poi rimessa) è una riga nuova con «Scrivi», o in un'altra
ricerca; entro il minuto Plancia la ferma comunque, e la riga dice «Riprova tra poco».
**Annulla dopo il minuto: resta**, e chi lo tocca tardi sente `late`. Niente cambia da solo sotto il dito; il minuto è di Plancia, che può dimenticare prima (se Android
la chiude), quindi un timer qui mentirebbe nei due sensi; e una ricerca dura secondi. Se ne va solo dopo una risposta che dice che non può più; al suo posto non
viene niente. Come il tasto delle righe di casa, non vale nel mezzo secondo dopo che è arrivato (`Press`).
**«Apre Plancia»**: la sua attività di partenza, e la ricerca non si chiude, come dopo una domanda di Android: tornando il testo è nel campo (e vale `Calm`).
**Troppo lungo**: `longest` viene da `lists` e si tiene con la scelta (`Choices.notes`: id, nome, `keeps`, `longest`). Lo si dice prima del tocco; mentre si
scrive la riga può cambiare altezza come ogni riga, perché lì non c'è un dito.
**Le altezze.** Dopo il primo tocco la riga non scende mai sotto l'altezza che ha avuto (`heightIn(min)`) e nessuno stato la alza: i titoli dopo il tocco sono più
corti di «Scrivi “…” in …» e hanno al più le sue righe (`maxLines` = quelle), il dettaglio una riga coi puntini. A `NARROW` sotto il titolo c'è una cosa sola:
Annulla se c'è, se no il dettaglio. Sopra Annulla il titolo sta in una riga, e dopo un Annulla non riuscito il motivo prende il posto del titolo (il Check resta).
Verso un elenco di casa la riga a `NARROW` è alta almeno 16 + una riga di titolo + 8 + 40 dp: col tasto sotto non cresce.
**TalkBack.** La riga è un nodo; quando cambia la si legge in una live region cortese, titolo e dettaglio insieme. Il tocco dice cosa fa: «Scrivi», o «Apri Plancia»
e «Apri Ricerca» (`open_app`); dove non fa niente la riga non è un tasto (`opens` falso). Annulla è un tasto suo: «Annulla: togli “%1$s” da %2$s».
**Parole nuove** (13 e un `plurals`): Scrivo…, Tolgo…, Tolta dall’elenco, Forse scritta in %1$s, Forse tolta da %1$s, Controlla l’elenco, Riprova tra poco,
L’elenco non risponde, %1$s non lo permette ancora, L’elenco non c’è più, Cambiata nell’elenco: non tolta, Troppo tardi per annullare, Troppo lungo per %1$s; Al più
%1$d lettere. **Tolte dal disegno**: ogni «Non scritta: …» e «Non tolta: …», «Scrivo in Note…», «Tolgo da Note…», «Tolta da Note», «Troppo lungo per un elenco:
…», «Plancia non lo permette ancora: tocca per vedere cosa puoi fare» (andava su due righe: la riga cresceva).
**Annulla** è il bottone delle righe di casa (40 dp, `hint`, `Type.Body` 600, 14 dp ai lati, si tocca da 48); con `NARROW` (300 dp per la scala dei
caratteri) va sotto il titolo al posto del testo, che è già nel campo.
**La prima volta.** Una proposta, in fondo con le altre (in `OFFERED` dopo `People`): `MarkTile` Jot, «Fanne una nota» / “Make it a note”, «Scegli prima
dove vanno» / “Choose first where they go”, X «Non proporlo più». Il tocco apre la pagina Ricerca sul blocco delle note; tornando, il testo è nel campo.
### La pagina Ricerca
**«Nuovi impegni»** / “New events”: uno `SwitchLine` in «Cosa trova», nell'ordine dei gruppi (sopra «Sul web»), acceso di partenza: «Come “dentista
martedì alle 15”: %1$s si apre già riempito, solo se tocchi la riga». Senza un'app che apre un impegno nuovo la riga non c'è, come Casa senza Plancia.
**«Scrivi le note in»** / “Write notes in”: un blocco come «Apri le app da scaricare in», dopo quello della musica. `Chips`: «Nessun posto» / “Nowhere”
(scelto di partenza), un chip per elenco di casa col segno `Glyph.Home` (`WordGlyph`: l'elenco «Note» non si confonde con l'app «Notes»), uno per app
di note, senza segno. La scelta è `picked` con `onInk` come ogni chip; l'accento resta agli interruttori. 12 dp sotto, `Type.Small` `soft`:
- nessun posto: «Nessuna riga in più quando cerchi.» / “No extra row when you search.”
- un elenco: «Quando tocchi “Scrivi in %1$s”, quello che hai scritto va nell’elenco %1$s di Home Assistant, con %2$s. Annulla lo toglie dall’elenco.»
- un'app: «Quando tocchi “Scrivi in %1$s”, %1$s riceve quello che hai scritto, e può mandarlo in rete ai suoi servizi.» (come la musica)
- Plancia non permette: il chip «Un elenco di casa» (un tasto, non una scelta) apre Plancia: «Per gli elenchi di casa, in %1$s accendi “myGlass può
  scrivere nei tuoi elenchi”: “Un elenco di casa” ti porta lì.» Plancia vecchia: «Aggiorna %1$s per scrivere negli elenchi di casa.»
`search_private` si riscrive, insieme alla versione della musica (0.8).

**Temi, 200%.** Nessun colore nuovo: Chiaro, Scuro e Chiaro sopra una foto scura (`OverHome`) coi valori di sempre. Al 200% «quando», la frase della
scheda e i chip vanno a capo, il dettaglio delle righe resta di una riga, i segni crescono con `besideWords()`. **TalkBack.** La scheda è un nodo, un
bottone: «Nuovo impegno: Dentista, martedì 29 dicembre alle 15:00. Si apre in Calendario, già riempito» (la data intera anche se scritta corta). Della nota
è scritto sopra; i chip sono scelte.

**File.** `search/Groups.kt` (`Plan`, `Jot`, `OFFERED`), `Found.kt` (`Found.Plan`, `Found.Jot`, `byGo` falso), `Search.kt` (`last`), `Results.kt` (scheda,
riga, stati, `under`); nuovi `search/Plan.kt` e `search/Jot.kt` (puri, coi test), `search/EventInsert.kt` (l'intent, chi risponde), `search/NoteDoor.kt`
(`todo.add_item`/`todo.remove_item` con `OneCall`, l'intent verso l'app); `HouseDoor.kt` e `Pact.kt` (gli elenchi, il permesso), `Choices.kt` (`notes`: null
mai scelto, vuoto nessun posto, poi elenco o pacchetto; `newEvents`), `Marks.kt` (`Jot`, `NewDay`), `ui/SearchScreen.kt`, `values/` e `values-it/strings.xml`,
`docs/SOURCES.md`, il README (la promessa su quello che si scrive), le note `ricerca.md` e `ricerca-casa.md`; `door/` in Plancia (lo unisce l'utente).
`NewDay`: `M6.5 6H17.5A2 2 0 0 1 19.5 8V17.5A2 2 0 0 1 17.5 19.5H6.5A2 2 0 0 1 4.5 17.5V8A2 2 0 0 1 6.5 6M4.5 10H19.5M8.5 4V7.5M15.5 4V7.5M12 12.25V16.75M9.75 14.5H14.25`.
