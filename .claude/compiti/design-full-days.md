# Le giornate piene: il disegno (direttore artistico, 28 dicembre 2026)

Disegnato a grandezza vera sopra la foto scura col tema Chiaro, coi dati della prova con Baïkal (domani 21 impegni). Misure in dp,
lettere in sp; `soft`, `ink`, `accent` sono del tema. Copre next-1.0 n. 3 e after-0.9 n. 1-5, 8, 17, 23-25, 57.

## 1. Chi viene prima (regole da provare)

1. **Il primo** di un giorno è, fra i suoi impegni (`isOn`, e oggi `going`, come ora), il primo per `byTime` che ha un'ora, non è
   nella riga (regola 2) e non è finito (`until > now`): quello in corso o il prossimo. Ha la scheda (ricerca) e la prima riga
   (Agenda). «domani» del 29: la scheda è «Passeggiata col cane, 07:15 – 07:45», non più «Convegno a Milano».
2. **Nella riga «Tutto il giorno»** vanno gli `allDay` del giorno e quelli di più giorni già cominciati (`from < max(now,
   startOf(giorno))`). Di più giorni: `onMoreDays`, o con le ore e lungo 24 ore o più. La riga c'è solo se il giorno ha un
   primo; se non ha niente con un'ora da finire, il giorno è com'è adesso.
3. **Ordine nella riga**: prima quelli di tutto il giorno di un giorno solo (`byTime`, poi `id`), poi quelli di più giorni, da quello
   che finisce prima. La linea di colore della riga è quella del primo.
4. **Più giorni, comincia oggi alle 15:00**: fino alle 15:00 è la voce «15:00» (da primo, scheda «Dalle 15:00»); dalle 15:00 è nella
   riga. **Finisce oggi alle 15:00**: è nella riga (aperta dice «Fino alle 15:00»); alle 15:00 va fra i passati.
5. **Turno mar 22:00 – mer 06:00** (8 ore): è della sera in cui comincia. Martedì è la voce «22:00»; mercoledì fino alle 06:00 è il
   primo di «oggi» («Fino alle 06:00»), mai nella riga; poi non c'è più. **Seminario mar 09:00 – mer 18:00** (33 ore): di più giorni,
   martedì dalle 09:00 e mercoledì fino alle 18:00 è nella riga.
6. **Cambio dell'ora**: ordine, in corso e finito per istanti; l'ora scritta solo per mostrarla; un giorno va da `startOf(d)` a
   `startOf(d+1)` (23 o 25 ore); quelli di tutto il giorno per data. Prove: il 31/10/2027 le 02:45 dell'ora legale vengono prima
   delle 02:15 dell'ora solare; il 28/3/2027 dura 23 ore e il suo impegno di tutto il giorno resta lì.
7. Quando uno comincia o finisce, riga e primo cambiano da soli (`nextChange` ha già inizi e fini), mai sotto un dito fermo.

## 2. La riga «Tutto il giorno»

**Ricerca**, sotto il nome del giorno e sopra la scheda: alta 48 al minimo; nella colonna del segno (40) la linea 3×22, tonda, del
colore del primo; da 68, sulla stessa base, «Tutto il giorno · » in Small Medium 13,5 `soft` e i nomi in Body 16 `ink`, uniti da
«, », su una linea tagliata in fondo con «…». In fondo il `Tally` (quanti e ⌄) se sono due o più: toccata si apre come «Mostra gli
impegni passati» (aperta: «Tutto il giorno», il numero, ⌃; sotto, le voci di adesso a due linee: «Giornata ecologica / Tutto il
giorno», «Convegno a Milano / Fino a mercoledì 30»), alta come la più alta delle due (`AsHighAsBoth`): non si sposta. Con uno solo
niente `Tally`, e toccata apre l'impegno. Lettere oltre 1,3: «Tutto il giorno» su una linea sua, sopra i nomi. EN «All day · ».
**Agenda**: una riga alta come quella di un giorno (23×letters), la base a 10,5×letters dal suo alto (nella forma larga sulla linea
di «LUNEDÌ»), la linea 3×13,5 (×letters) del colore del primo. Solo i nomi, in SMALL 600 `ink`: interi quanti ce ne stanno, poi
« +2» in 500; se nemmeno il primo c'entra intero col suo «+N», si taglia lui con «…» e «+N» resta intero.
**TalkBack**, anche dove la riga non è disegnata: «Tutto il giorno: Giornata ecologica, Compleanno di Matteo, Convegno a Milano»;
nella ricerca con «, 3» e apri/chiudi; nel widget dopo il giorno, prima degli impegni.

## 3. La giornata aperta: voci di una linea (n. 2, 8)

Nelle ricerche di un giorno («oggi», «domani», «mercoledì», «30 dicembre») e in «impegni». Voce alta 48 al minimo; segno 40 con la
linea 3×22; poi, sulla stessa base, l'ora d'inizio in Small Medium 13,5 `soft` a cifre tabellari (`"tnum"`), allineata a destra in
una colonna larga quanto «22:59» nel formato del telefono (24 ore 31; 12 ore, «10:59 PM», 54), misurata una volta per grandezza di
lettere, mai sulle ore delle voci (aprendo, non cambia); 12; il titolo in Body 16 `ink`, una linea con «…» (due con lettere oltre
1,3). «Senza titolo» / "No title" in `soft`. Fra le voci la `Hair` di adesso. Ogni voce è un elemento suo della lista (chiave
l'`id`): «Mostra altri» le compone mentre arrivano, e una lettera risponde nello stesso fotogramma. Le ricerche per parole
(«dentista») restano com'è. TalkBack legge le voci come adesso: titolo e quando, intero.

## 4. «impegni» diviso per giorno (n. 2, 23, 24)

Sotto «Impegni» ogni giorno ha il nome che ha nel widget («OGGI», «DOMANI», «MERCOLEDÌ 30»; EN «TODAY», «TOMORROW», «WEDNESDAY
30»): Label 12 SemiBold `soft`, da 68, 18 sopra e 4 sotto, `heading()`; poi la sua riga e le sue voci. La scheda è il primo, dovunque
cada. Chiusa: fino alla scheda e due voci, poi «Mostra altri N». I passati restano in fondo, piegati. Dove il calendario ne ha più
dei 60 cercati, il `Tally` dice «57+» (TalkBack «più di 57»), e «Altri 140 nel calendario», toccata, apre il calendario su quel giorno
(`ACTION_VIEW` su `content://com.android.calendar/time/<ms>`, solo se un'app lo apre; se no com'è). Sotto la scheda «Nuovo impegno»
gli impegni di quel giorno col titolo capito: «dentista domani alle 15» mostra «09:30 Dentista». Le regole che capiscono la frase
sono del gruppo della voce e non cambiano.

## 5. Ogni settimana (n. 3)

La scheda lo dice già («Ogni settimana · Palestra Virtus», «Ogni anno»), da `RRULE` letta nella stessa riga di `Instances`. Si
aggiunge solo `INTERVAL` oltre 1: «Ogni 2 settimane» / "Every 2 weeks" (e giorni, mesi, anni); il resto «Si ripete». Niente
«l'ultima volta»: la dice la riga dei passati, e servirebbe un'altra lettura.

## 6. L'Agenda, misura per misura (spoglia; letters = min(scala, 1,3) × 215/183; n. 4, 5, 25)

| Misura | al 100% | al 200% |
|---|---|---|
| 4×2 (345×200) | larga: «LUNEDÌ» `accent` e 28; a destra la riga e tre impegni; «Altri 3 oggi» sotto il numero | stretta: «LUNEDÌ 28», la riga, il primo, «Altri 5 oggi» |
| 4×4 (345×431) | larga: la riga e tutti e 6 quelli di oggi, poi «DOMANI» dove c'entra | la riga, 4 impegni, «Altri 2 oggi» |
| 2×2 (158×200) | stretta: «LUNEDÌ 28», la riga, 2 impegni, «Altri 4 oggi» | la riga, il primo, «Altri 5 oggi» |
| 2×1 (158×85) | la riga sopra il primo | il primo solo |
| 1×2 (64×200) | sotto il numero, con la sua linea: «Fino» sopra «10:45» (600, grande quanto c'entra intera, al più come un titolo) e il titolo su due linee | «Fino» / «10:45», e l'ora del secondo |

- **Un'ora non si taglia mai**, si taglia il titolo: «Fino alle 10:45» → «Fino 10:45» → su due linee; «12:30 – 13:00» → «12:30»;
  «Mar 29 · 12:30 – 13:00» → «Mar 29 · 12:30». EN «Until 10:45», «12:30 PM».
- **«Altri N oggi»** conta quelli di oggi ancora da venire che non ci sono, anche oltre i 60 letti (`AGENDA_MOST`), con le righe del
  cursore della stessa lettura. Va sotto l'ultimo se c'entra; se no: nella forma larga sotto il numero, su due linee al più, l'ultima
  sulla base delle ore dell'ultimo, senza togliere un impegno; nella stretta al posto dell'ultimo dove se ne vedono due o più (anche
  se fuori ne resta uno), se no «+N» in fondo alla riga di «LUNEDÌ 28»; nella 2×1 lo dice TalkBack.

## 7. Al 200% il punto non resta in fondo (n. 17, 57)

«·» solo fra due pezzi sulla stessa linea: dove «Mercoledì 23 · 18:00 – 19:00» non c'entra, due linee e niente punto. Così anche il
nome del gruppo: «Domani» / «martedì 29 dicembre».

## 8. Cosa resta com'è

La scheda (Vai, il posto, la freccia), «Passato» arancione e i passati piegati, le ricerche per parole, le linee di colore, l'aspetto
del widget, «Niente in programma». Si legge solo quello che si legge già (`Instances`, fuori dal main thread, `Shelf`,
`SearchEvents`); niente su disco o nel log; nessun permesso, nessuna dipendenza; `SearchEventsTest` non più lento.

## 9. Parole nuove (`values/` e `values-it/`)

«Fino %1$s» / "Until %1$s"; plurals «Ogni %d giorni/settimane/mesi/anni» / "Every %d days/weeks/months/years"; «Tutto il giorno:
%1$s» / "All day: %1$s"; «+%1$d»; «%1$d+» e «più di %1$d» / "more than %1$d". Le altre ci sono già.

## 10. Da confermare con l'utente

1. **Nella ricerca la riga «Tutto il giorno» sta sopra la scheda o sotto?** La mia risposta: sopra. La giornata si legge dall'alto
   come un'agenda, le ore restano in fila (07:15, 08:00, 09:00) e la scheda resta la più grande, quella che apre «Vai».
2. **Nel widget la riga ha solo i nomi e «+N» («Compleanno di Giulia +1»), senza «Tutto il giorno»?** La mia risposta: sì. Con le
   parole davanti non resta posto per un nome intero; sta sulla linea di «LUNEDÌ», e TalkBack dice tutto.
