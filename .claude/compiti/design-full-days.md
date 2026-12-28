# Le giornate piene: il disegno (direttore artistico, 28 dicembre 2026)

Disegnato a grandezza vera sulla foto scura, tema Chiaro, coi dati della prova con Baïkal; dp e sp; `soft`, `ink`, `accent` del
tema. Copre next-1.0 n. 3 e after-0.9 n. 1-5, 8, 17, 23-25, 57.

## 1. Chi viene prima (regole da provare)

1. **Il primo** di un giorno è, fra i suoi (`isOn`, e oggi `going`, come ora), il primo per `byTime` con un'ora, non nella riga e
   non finito (`until > now`). Ha la scheda e, nell'Agenda, la prima riga. «domani» del 29: «Passeggiata col cane», non «Convegno».
2. **Nella riga «Tutto il giorno»**: gli `allDay` del giorno e quelli di più giorni (`onMoreDays`, o con le ore e lunghi 24 ore o
   più) già cominciati, `from < max(now, startOf(giorno))`. Senza un primo non c'è riga: il giorno è com'è adesso.
3. **Ordine nella riga**: quelli di un giorno solo (`byTime`, poi `id`), poi quelli di più giorni, da chi finisce prima. La linea ha
   il colore del primo. Riga e primo cambiano da soli a ogni inizio e fine (`nextChange`).
4. **Più giorni, comincia oggi alle 15:00**: fino alle 15:00 è la voce «15:00» (da primo, scheda «Dalle 15:00»), poi è nella riga.
   **Finisce oggi alle 15:00**: è nella riga (aperta, «Fino alle 15:00»), poi fra i passati.
5. **Turno mar 22:00 – mer 06:00** (8 ore): è di martedì, voce «22:00»; mercoledì fino alle 06:00 è il primo di «oggi» («Fino alle
   06:00»), mai nella riga. **Seminario mar 09:00 – mer 18:00** (33 ore): nella riga martedì dalle 09:00, mercoledì fino alle 18:00.
6. **Cambio dell'ora**: tutto per istanti, il giorno da `startOf(d)` a `startOf(d+1)`, tutto il giorno per data: il 31/10/2027 le
   02:45 (legale) vengono prima delle 02:15 (solare); il 28/3/2027 ha 23 ore e tiene il suo impegno.

## 2. La riga «Tutto il giorno»

**Ricerca**, fra il nome del giorno e la scheda, fatta come una voce (§3): «Tutto il giorno · » Small Medium `soft`, i nomi Body
`ink` uniti da «, », una linea tagliata in fondo con «…»; in fondo il `Tally` (quanti, ⌄) se sono due o più, e toccata si apre come
i passati (sotto, le voci di adesso a due linee: «Convegno a Milano / Fino a mercoledì 30»), alta come la più alta delle due
(`AsHighAsBoth`). Con uno solo: niente `Tally`, apre l'impegno. Oltre 1,3 «Tutto il giorno» va sopra i nomi.
**Agenda**: alta come la riga di un giorno (23×letters), base a 10,5×letters (nella forma larga sulla linea di «LUNEDÌ»), linea
3×13,5×letters. Solo nomi, SMALL 600 `ink`: interi quanti ce ne stanno, poi « +2» (500); se il primo non c'entra col suo «+N», si
taglia lui con «…». **TalkBack**, anche dove non è disegnata: «Tutto il giorno: Giornata ecologica, Compleanno di Matteo, Convegno a
Milano» (ricerca: più «, 3» e apri/chiudi; widget: dopo il giorno).

## 3. Le voci di una linea e «impegni» (n. 2, 3, 8, 23, 24)

Nelle ricerche di un giorno («domani», «mercoledì») e in «impegni». Alta 48; segno 40 con la linea 3×22;
sulla stessa base: l'ora d'inizio Small Medium 13,5 `soft`, cifre tabellari (`"tnum"`), a destra in una colonna larga quanto «22:59»
nel formato del telefono (31; «10:59 PM» 54), misurata per grandezza di lettere, mai sulle voci; 12; il titolo Body 16 `ink`, una
linea con «…» (due oltre 1,3); «Senza titolo» `soft`; fra le voci la `Hair`. Ogni voce è un elemento suo della lista (chiave `id`):
«Mostra altri» le compone mentre arrivano, una lettera risponde nello stesso fotogramma. TalkBack: titolo e quando, intero.
**«impegni»**: ogni giorno col nome del widget («OGGI», «DOMANI», «MERCOLEDÌ 30»; EN «TODAY», «TOMORROW»), Label 12 SemiBold
`soft`, da 68, 18 sopra e 4 sotto, `heading()`; poi la sua riga e le sue voci. La scheda è il primo, dovunque cada; chiusa, fino a
lei e due voci, poi «Mostra altri N»; i passati in fondo, piegati. Oltre i 60 il `Tally` dice «57+» («più di 57») e «Altri 140 nel
calendario» apre il calendario su quel giorno (`content://com.android.calendar/time/<ms>`, se un'app lo apre). Sotto «Nuovo
impegno», quelli di quel giorno col titolo capito («dentista domani alle 15»: «09:30 Dentista»); le regole della voce non cambiano.
**Ogni settimana**: la scheda lo dice già (`RRULE`, stessa lettura); si aggiunge `INTERVAL` oltre 1, «Ogni 2 settimane» / "Every 2
weeks". Niente «l'ultima volta»: servirebbe un'altra lettura.

## 4. L'Agenda (spoglia; letters = min(scala, 1,3) × 215/183; n. 4, 5, 25)

| Misura | 100% | 200% |
|---|---|---|
| 4×2 | «LUNEDÌ» `accent`, 28; a destra la riga e 3 impegni; «Altri 3 oggi» sotto il numero | «LUNEDÌ 28», riga, il primo, «Altri 5 oggi» |
| 4×4 | la riga e tutti e 6 di oggi, poi «DOMANI» dove c'entra | riga, 4 impegni, «Altri 2 oggi» |
| 2×2 | «LUNEDÌ 28», riga, 2 impegni, «Altri 4 oggi» | riga, il primo, «Altri 5 oggi» |
| 2×1 | la riga sopra il primo | il primo |
| 1×2 | sotto il numero, con la sua linea: «Fino», «10:45» (600, grande quanto c'entra), il titolo su due linee | «Fino», «10:45», l'ora del secondo |

**Un'ora non si taglia mai**, si taglia il titolo: «Fino alle 10:45» → «Fino 10:45» → due linee; «12:30 – 13:00» → «12:30».
**«Altri N oggi»** conta quelli di oggi da venire che mancano, anche oltre `AGENDA_MOST` (righe del cursore, stessa lettura): sotto
l'ultimo se c'entra; se no larga, sotto il numero, sulla base delle ore dell'ultimo; stretta, al posto dell'ultimo se se ne vedono
due, se no «+N» in fondo a «LUNEDÌ 28»; 2×1, solo TalkBack.

## 5. Il resto e le due scelte

- **Al 200%** (n. 17, 57): «·» solo fra due pezzi sulla stessa linea, se no due linee senza punto («Mercoledì 23» / «18:00 – 19:00»).
- **Resta com'è**: la scheda, i passati, le ricerche per parole, il widget; si legge solo quello che si legge già, fuori dal main
  thread, niente su disco o nel log, nessun permesso né dipendenza, `SearchEventsTest` non più lento.
- **Parole nuove**: «Fino %1$s» / "Until %1$s"; «Ogni %d settimane» (giorni, mesi, anni) / "Every %d weeks"; «Tutto il giorno:
  %1$s» / "All day: %1$s"; «+%1$d»; «%1$d+», «più di %1$d» / "more than %1$d".
- **Da confermare con l'utente.** (1) Nella ricerca la riga «Tutto il giorno» sopra la scheda? Mia risposta: sì; la giornata si legge
  dall'alto come un'agenda, le ore restano in fila e la scheda resta la più grande, quella di «Vai». (2) Nel widget solo nomi e
  «+N» («Compleanno di Giulia +1»)? Mia risposta: sì; con «Tutto il giorno» davanti non resta posto per un nome intero, sta sulla
  linea di «LUNEDÌ» e TalkBack dice tutto.
