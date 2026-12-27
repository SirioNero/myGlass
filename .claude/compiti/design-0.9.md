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
- Due cose che il disegno ha supposto e che chi scrive verifica: la scala dei caratteri al 200% (quella di Android: 14→26, 16→28, 18→30, 22→35), e che
  sopra una foto scura le righe nuove hanno lo stesso inchiostro delle altre (`OverHome`).

## 9. Scrivere dalla ricerca: un impegno, una nota (`9-impegno.png`, `9-nota.png`, `9-scelta.png`)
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
| due ore | «Domani, 9:00 – 10:00» |
| una data | «12 gennaio, tutto il giorno» / “12 January, all day” |
| più giorni | «12 – 16 gennaio»: tutto il giorno, il 16 compreso |
| solo l'ora | «Oggi, alle 11:00»; «Domani, alle 11:00» se è passata |
| «ogni martedì» | «Ogni martedì, alle 18:00» / “Every Tuesday, at 6:00 PM”: `FREQ=WEEKLY;BYDAY=TU` |
| data già passata | l'anno dopo, con l'anno: «3 dicembre 2027, alle 20:00» |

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
**Gli stati**, verso la casa (verso un'app si apre l'app col testo e la ricerca si chiude: niente «Scritta»). La riga tiene l'altezza che aveva
(`heightIn(min)`), il testo resta nel campo, le parole cambiano con una dissolvenza (una durata di `ui/Motion.kt`), nessun timer.

| Stato | L1 | Titolo / dettaglio | Il tocco |
|---|---|---|---|
| prima | Jot | «Scrivi “…” in Note» / «Elenco di casa, con Plancia» | scrive: `todo.add_item`, con `OneCall` |
| scrive | Jot | uguale / «Scrivo in Note…» / “Writing in Note…” | niente: un tocco alla volta |
| scritta | `Glyph.Check` | «Scritta in Note» / “Written in Note”; il testo `soft`; a destra Annulla / “Undo” | Annulla: `todo.remove_item` |
| toglie | Check | uguale / «Tolgo da Note…» / “Taking it out…”, Annulla al 40% | niente |
| tolta | Jot | «Scrivi “…” in Note» / «Tolta da Note» / “Taken out of Note” | scrive di nuovo |
| non scritta | Jot | uguale / «Non scritta: Home Assistant non risponde» in `ink` | riprova, solo così |
| Plancia non permette | Jot | uguale / «Plancia non lo permette ancora: tocca per vedere cosa puoi fare» | la pagina Ricerca, sulle note |

Altri dettagli: «Non scritta: %1$s non risponde» (Plancia ferma), «Non scritta: l’elenco %1$s non c’è più», «Troppo lungo per un elenco: al più %1$d
lettere», e da scritta «Non tolta: Home Assistant non risponde», con Annulla che riprova. «Scritta» solo quando Plancia ha detto sì. **Annulla** è il
bottone delle righe di casa (40 dp, `hint`, `Type.Body` 600, 14 dp ai lati, si tocca da 48) e vale finché la riga è lì con le stesse parole; con `NARROW`
(300 dp per la scala dei caratteri) va sotto il titolo al posto del testo, che è già nel campo, e l'altezza resta quella di prima.
**La prima volta.** Una proposta, in fondo con le altre (in `OFFERED` dopo `People`): `MarkTile` Jot, «Fanne una nota» / “Make it a note”, «Scegli prima
dove vanno» / “Choose first where they go”, X «Non proporlo più». Il tocco apre la pagina Ricerca sul blocco delle note; tornando, il testo è nel campo.
### La pagina Ricerca
**«Nuovi impegni»** / “New events”: uno `SwitchLine` in «Cosa trova», nell'ordine dei gruppi (sopra «Sul web»), acceso di partenza: «Come “dentista
martedì alle 15”: %1$s si apre già riempito, solo se tocchi la riga». Senza un'app che apre un impegno nuovo la riga non c'è, come Casa senza Plancia.
**«Scrivi le note in»** / “Write notes in”: un blocco come «Apri le app da scaricare in», dopo quello della musica. `Chips`: «Nessun posto» / “Nowhere”
(scelto di partenza), un chip per elenco di casa col segno `Glyph.Home` (`WordGlyph`: l'elenco «Note» non si confonde con l'app «Notes»), uno per app
di note, senza segno. La scelta è `picked` con `onInk` come ogni chip; l'accento resta agli interruttori. 12 dp sotto, `Type.Small` `soft`:
- nessun posto: «Nessuna riga in più quando cerchi.» / “No extra row when you search.”
- un elenco: «Quando tocchi “Scrivi in %1$s”, quello che hai scritto va nell’elenco %1$s di Home Assistant, con %2$s. Annulla lo toglie.»
- un'app: «Quando tocchi “Scrivi in %1$s”, %1$s riceve quello che hai scritto, e può mandarlo in rete ai suoi servizi.» (come la musica)
- Plancia non permette: il chip «Un elenco di casa» (un tasto, non una scelta) apre Plancia: «Per gli elenchi di casa, in %1$s accendi “myGlass può
  scrivere nei tuoi elenchi”: “Un elenco di casa” ti porta lì.» Plancia vecchia: «Aggiorna %1$s per scrivere negli elenchi di casa.»
`search_private` si riscrive, insieme alla versione della musica (0.8).

**Temi, 200%.** Nessun colore nuovo: Chiaro, Scuro e Chiaro sopra una foto scura (`OverHome`) coi valori di sempre. Al 200% «quando», la frase della
scheda e i chip vanno a capo, il dettaglio delle righe resta di una riga, i segni crescono con `besideWords()`. **TalkBack.** La scheda è un nodo, un
bottone: «Nuovo impegno: Dentista, martedì 29 dicembre alle 15:00. Si apre in Calendario, già riempito» (la data intera anche se scritta corta). «Scritta
in Note», «Tolta da Note» e gli errori in una live region cortese; Annulla è un bottone suo, «Annulla: togli “comprare il latte” da Note»; i chip sono scelte.

**File.** `search/Groups.kt` (`Plan`, `Jot`, `OFFERED`), `Found.kt` (`Found.Plan`, `Found.Jot`, `byGo` falso), `Search.kt` (`last`), `Results.kt` (scheda,
riga, stati, `under`); nuovi `search/Plan.kt` e `search/Jot.kt` (puri, coi test), `search/EventInsert.kt` (l'intent, chi risponde), `search/NoteDoor.kt`
(`todo.add_item`/`todo.remove_item` con `OneCall`, l'intent verso l'app); `HouseDoor.kt` e `Pact.kt` (gli elenchi, il permesso), `Choices.kt` (`notes`: null
mai scelto, vuoto nessun posto, poi elenco o pacchetto; `newEvents`), `Marks.kt` (`Jot`, `NewDay`), `ui/SearchScreen.kt`, `values/` e `values-it/strings.xml`,
`docs/SOURCES.md`, il README (la promessa su quello che si scrive), le note `ricerca.md` e `ricerca-casa.md`; `door/` in Plancia (lo unisce l'utente).
`NewDay`: `M6.5 6H17.5A2 2 0 0 1 19.5 8V17.5A2 2 0 0 1 17.5 19.5H6.5A2 2 0 0 1 4.5 17.5V8A2 2 0 0 1 6.5 6M4.5 10H19.5M8.5 4V7.5M15.5 4V7.5M12 12.25V16.75M9.75 14.5H14.25`.
