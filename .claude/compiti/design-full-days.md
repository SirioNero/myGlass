# Le giornate piene: il disegno (direttore artistico, 28 dicembre 2026)

Disegnato a grandezza vera sopra la foto scura col tema Chiaro, coi dati della prova con Baïkal (domani 21 impegni). Misure in dp,
lettere in sp; `soft`, `ink`, `accent` sono del tema. Copre next-1.0 n. 3 e after-0.9 n. 1-5, 8, 17, 23-25, 57.

## 1. Chi viene prima (regole da provare)

1. **Il primo** di un giorno è, fra i suoi impegni (`isOn` o `going`, come ora), il primo per `byTime` che ha un'ora, non è
   «già cominciato su più giorni» (regola 2) e non è finito (`until > now`). Ha la scheda (ricerca) e la prima riga (Agenda).
   «domani» del 29: la scheda è «Passeggiata col cane, 07:15 – 07:45», non più «Convegno a Milano».
2. **Nella riga «Tutto il giorno»** vanno gli `allDay` di quel giorno e gli `onMoreDays` con `from < max(now, startOf(giorno))`.
   La riga c'è solo se il giorno ha un primo; se non ha niente con un'ora ancora da finire, il giorno è com'è adesso.
3. **Ordine nella riga**: prima quelli di tutto il giorno di un giorno solo (`byTime`, poi `id`), poi quelli di più giorni, da quello
   che finisce prima. La linea di colore della riga è quella del primo.
4. **Più giorni che comincia oggi alle 15:00**: fino alle 15:00 è la riga «15:00» (se è il primo, scheda «Dalle 15:00»); dalle
   15:00 entra nella riga. **Che finisce oggi alle 15:00**: sta nella riga, aperta dice «Fino alle 15:00»; alle 15:00 va fra i passati.
5. **Turno 22:00–06:00**: è della sera in cui comincia (`isOn`). Martedì è la riga «22:00»; mercoledì fino alle 06:00 è il primo di
   «oggi» («Fino alle 06:00»), mai nella riga; dopo, mercoledì non c'è più.
6. **Cambio dell'ora**: ordine, in corso e finito per istanti; l'ora scritta solo per mostrarla; un giorno va da `startOf(d)` a
   `startOf(d+1)` (23 o 25 ore); quelli di tutto il giorno per data. Prove: il 31/10/2027 le 02:45 dell'ora legale vengono prima
   delle 02:15 dell'ora solare; il 28/3/2027 dura 23 ore e il suo impegno di tutto il giorno resta lì.
7. Quando uno comincia o finisce, riga e primo cambiano da soli (`nextChange` ha già inizi e fini), mai sotto un dito fermo.

## 2. La riga «Tutto il giorno»

**Ricerca** (riga sotto il nome del giorno, sopra la scheda): alta 48 al minimo; la colonna del segno (40) ha la linea 3×22,
tonda, del colore del primo; le parole da 68, sulla stessa base: «Tutto il giorno · » in Small Medium 13,5 `soft`, i nomi in Body
16 `ink`, uniti da «, », una linea tagliata in fondo con «…». In fondo il `Tally` (quanti, ⌄) se sono due o più: toccata si apre
come «Mostra gli impegni passati» (aperta: «Tutto il giorno», il numero, ⌃; sotto, le voci di adesso a due linee: «Giornata
ecologica / Tutto il giorno», «Convegno a Milano / Fino a mercoledì 30»), alta come la più alta delle due (`AsHighAsBoth`), così
non si sposta. Con uno solo niente `Tally`: toccata apre quell'impegno. Con lettere oltre 1,3 «Tutto il giorno» va su una linea
sua, sopra i nomi. EN: «All day · », «Show more».
**Agenda**: una riga alta come quella di un giorno (23×letters); niente «Tutto il giorno» (non lascerebbe posto a un nome); i
nomi in SMALL 600 `ink`, interi quanti ce ne stanno, poi « +2» in 500; se nemmeno il primo intero c'entra col suo «+N», si taglia il
primo con «…» e «+N» resta intero. Linea 3×13,5 (×letters) del colore del primo; la base a 10,5×letters dal suo alto: nella forma
larga sta sulla linea di «LUNEDÌ».
**TalkBack**, ovunque e anche dove la riga non è disegnata: «Tutto il giorno: Giornata ecologica, Compleanno di Matteo, Convegno
a Milano», nella ricerca con «, 3» e apri/chiudi; nel widget dopo il giorno, prima degli impegni.

## 3. La giornata aperta: voci di una linea (n. 2, 8)

Nelle ricerche di un giorno («oggi», «domani», «mercoledì», «30 dicembre») e in «impegni». Voce alta 48 al minimo; segno 40 con la
linea 3×22; poi, sulla stessa base: l'ora d'inizio in Small Medium 13,5 `soft` a cifre tabellari (`"tnum"`), allineata a destra in
una colonna larga quanto «22:59» nel formato del telefono (24 ore: 31; 12 ore, «10:59 PM»: 54), misurata una volta per grandezza
di lettere e mai sulle ore delle voci (aprendo la lista non cambia); 12; il titolo in Body 16 `ink`, una linea con «…» (due con
lettere oltre 1,3). «Senza titolo» / "No title" in `soft`. Fra le voci la `Hair` di adesso. La scheda resta com'è. Ogni voce è un
elemento suo della lista (chiave l'`id`): «Mostra altri» le compone mentre arrivano, e una lettera risponde nello stesso
fotogramma. Le ricerche per parole («dentista») restano com'è (due linee, col giorno). TalkBack legge le voci come adesso: titolo
e quando, intero.

## 4. «impegni» diviso per giorno (n. 2, 23, 24)

Sotto «Impegni», ogni giorno ha il suo nome come le righe di un giorno del widget («OGGI», «DOMANI», «MERCOLEDÌ 30»; EN «TODAY»,
«TOMORROW», «WEDNESDAY 30»): Label 12 SemiBold `soft`, da 68, 18 sopra e 4 sotto, `heading()`; poi la sua riga, poi le sue voci.
La scheda è il primo (regola 1), dovunque cada. Chiusa: fino alla scheda e due voci, poi «Mostra altri N». I passati restano in
fondo, piegati, come adesso. «Altri 140 nel calendario» toccata apre il calendario su quel giorno (`ACTION_VIEW` su
`content://com.android.calendar/time/<ms>`, solo se un'app lo apre; se no non si tocca, com'è); dove il calendario ne ha più
dei 60 cercati, il `Tally` di «Mostra altri» dice «57+» (TalkBack «più di 57»). Sotto la scheda «Nuovo impegno», com'è, gli impegni
di quel giorno col titolo capito: «dentista domani alle 15» mostra «09:30 Dentista»; le parole del giorno e dell'ora non si cercano
nei titoli. Le regole che capiscono la frase sono del gruppo della voce: non cambiano.

## 5. Ogni settimana (n. 3)

La scheda lo dice già («Ogni settimana · Palestra Virtus», «Ogni anno»), da `RRULE` letta nella stessa riga di `Instances`. Si
aggiunge solo `INTERVAL` maggiore di 1: «Ogni 2 settimane» / "Every 2 weeks" (anche giorni, mesi, anni); il resto «Si ripete».
Niente «l'ultima volta»: lo dice la riga dei passati, e servirebbe un'altra lettura.

## 6. L'Agenda, misura per misura (spoglia sulla foto; letters = min(scala, 1,3) × 215/183; n. 4, 5, 25)

| Misura | al 100% | al 200% |
|---|---|---|
| 4×2 (345×200) | larga: «LUNEDÌ» `accent` e 28; a destra la riga, il primo, altri due; «Altri 3 oggi» sotto il numero | stretta: «LUNEDÌ 28», la riga, il primo, «Altri 5 oggi» |
| 4×4 (345×431) | larga: la riga e tutti e 6 quelli di oggi; «DOMANI» dove c'entra | stretta: la riga, 4 impegni, «Altri 2 oggi» |
| 2×2 (158×200) | stretta: «LUNEDÌ 28», la riga, 2 impegni, «Altri 4 oggi» | la riga, il primo, «Altri 5 oggi» |
| 2×1 (158×85) | la riga sopra il primo | il primo solo |
| 1×2 (64×200) | sotto il numero, con la sua linea: «Fino» sopra «10:45» (SemiBold, grande quanto c'entra intera, al più come un titolo), il titolo su due linee | «Fino» / «10:45», e l'ora del secondo |

- **Un'ora non si taglia mai**, si taglia il titolo: «Fino alle 10:45» → «Fino 10:45» → su due linee; «12:30 – 13:00» → «12:30»;
  «Mar 29 · 12:30 – 13:00» → «Mar 29 · 12:30». EN «Until 10:45», «12:30 PM».
- **«Altri N oggi»** conta tutti quelli di oggi ancora da venire che non ci sono, anche oltre i 60 letti (`AGENDA_MOST`): il numero
  viene dalla stessa lettura (le righe del cursore), mai da un'altra. Va sotto l'ultimo se c'entra; se no nella forma larga sotto
  il numero (su due linee al più, l'ultima sulla base delle ore dell'ultimo), senza togliere un impegno; nella stretta al posto
  dell'ultimo se ne restano due, se no «+N» in fondo alla riga di «LUNEDÌ 28»; nella 2×1 lo dice solo TalkBack.

## 7. Al 200% il punto non resta in fondo (n. 17, 57)

«·» solo fra due pezzi sulla stessa linea: dove «Mercoledì 23 · 18:00 – 19:00» non c'entra, vanno su due linee senza punto. Così il
nome del gruppo: «Domani» / «martedì 29 dicembre».

## 8. Cosa resta com'è

La scheda (Vai, la riga del posto, la freccia), «Passato» arancione e i passati piegati, le ricerche per parole, le linee di colore,
l'aspetto del widget, «Niente in programma». Si legge quello che si legge già (`Instances`, fuori dal main thread, `Shelf` e
`SearchEvents`); niente su disco o nel log; nessun permesso, nessuna dipendenza; `SearchEventsTest` non più lento.

## 9. Parole nuove (`values/` e `values-it/`)

«Fino %1$s» / "Until %1$s"; «Ogni %d giorni/settimane/mesi/anni» / "Every %d days/weeks/months/years" (plurals); «Tutto il
giorno: %1$s» / "All day: %1$s"; «+%1$d»; «%1$d+» e «più di %1$d» / "more than %1$d". Il resto c'è già.

## 10. Da confermare con l'utente

1. **Nella ricerca la riga «Tutto il giorno» sta sopra la scheda o sotto?** La mia risposta: sopra. La giornata si legge dall'alto
   come un'agenda, le ore restano in fila (07:15, 08:00, 09:00), e la scheda resta la cosa più grande e quella che apre «Vai».
2. **Nel widget la riga è solo nomi e «+N» («Compleanno di Giulia +1»), senza «Tutto il giorno»?** La mia risposta: sì. Con le
   parole davanti non resta posto per un nome intero; sta sulla linea di «LUNEDÌ» e TalkBack dice tutto.
