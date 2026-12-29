# Le giornate piene: il disegno (direttore artistico, 28 dicembre 2026)

A grandezza vera sulla foto scura, tema Chiaro, coi dati di Baïkal; dp, sp e colori del tema. next-1.0 n. 3; after-0.9 n. 1-5, 8,
17, 23-25, 57.

## 1. Chi viene prima (regole da provare)

1. **Il primo** di un giorno è, fra i suoi (`isOn`, e oggi `going`, come ora), il primo per `byTime` con un'ora, non nella riga e
   non finito (`until > now`). Ha la scheda e, nell'Agenda, la prima riga. «domani» del 29: «Passeggiata col cane», non «Convegno».
2. **Nella riga «Tutto il giorno»**: gli `allDay` del giorno e quelli di più giorni (`onMoreDays`, o con le ore e lunghi 24 ore o
   più) già cominciati, `from < max(now, startOf(giorno))`. Senza un primo non c'è riga: il giorno è com'è adesso.
3. **Ordine nella riga**: quelli di un giorno solo (`byTime`, poi `id`), poi quelli di più giorni, da chi finisce prima. La linea ha
   il colore del primo. Riga e primo cambiano da soli a ogni inizio e fine (`nextChange`).
4. **Più giorni, comincia oggi alle 15:00**: fino alle 15:00 è la voce «15:00» (da primo, scheda «Dalle 15:00»), poi nella riga.
   **Finisce oggi alle 15:00**: nella riga (aperta, «Fino alle 15:00»), poi fra i passati.
5. **Turno mar 22:00 – mer 06:00** (8 ore): di martedì, voce «22:00»; mercoledì fino alle 06:00 è il primo di «oggi», mai nella
   riga. **Seminario mar 09:00 – mer 18:00** (33 ore): nella riga martedì dalle 09:00 e mercoledì fino alle 18:00.
6. **Cambio dell'ora**: tutto per istanti, il giorno da `startOf(d)` a `startOf(d+1)`, tutto il giorno per data: il 31/10/2027 le
   02:45 (legale) vengono prima delle 02:15 (solare); il 28/3/2027 ha 23 ore e tiene il suo impegno.

## 2. La riga «Tutto il giorno»

**Ricerca**, fra il nome del giorno e la scheda, fatta come una voce (§3): «Tutto il giorno · » Small Medium `soft`, i nomi Body
`ink` uniti da «, », una linea tagliata in fondo con «…»; in fondo il `Tally` (quanti, ⌄) se sono due o più, e toccata si apre come
i passati (sotto, le voci di adesso a due linee: «Convegno a Milano / Fino a mercoledì 30»), alta come la più alta delle due
(`AsHighAsBoth`). Con uno solo: niente `Tally`, apre l'impegno. Lettere oltre il 130%: «Tutto il giorno» sopra i nomi. EN «All day · ».\
**Agenda**: alta come la riga di un giorno (23×letters), base a 10,5×letters (in `Wide` sulla linea di «LUNEDÌ»), linea
3×13,5×letters. Solo nomi, SMALL 600 `ink`: interi quanti ce ne stanno, poi « +2» (500); se il primo non c'entra col suo «+N», si
taglia lui con «…».\
**TalkBack**, anche dove non c'è: «Tutto il giorno: Giornata ecologica, Compleanno di Matteo, Convegno a Milano» (ricerca:
«, 3» e apri/chiudi; widget: dopo il giorno).

## 3. Le voci di una linea e «impegni» (n. 2, 3, 8, 23, 24)

Nelle ricerche di un giorno e in «impegni». Alta 48; segno 40 con la linea 3×22; sulla stessa base: l'ora d'inizio Small Medium
13,5 `soft`, cifre tabellari (`"tnum"`), a destra in una colonna larga quanto «22:59» nel formato del telefono (31; «10:59 PM» 54),
misurata per grandezza di lettere, mai sulle voci; 12; il titolo Body 16 `ink`, una linea con «…» (due oltre il 130%); «Senza
titolo» `soft`; fra le voci la `Hair`. Chiusa: la riga, la scheda, due voci, «Mostra altri N» (N: quelli che non si vedono). Ogni
voce è un elemento della lista (chiave `id`): «Mostra altri» e ogni lettera stanno in un fotogramma. TalkBack: titolo e quando,
intero.\
**«impegni»**: ogni giorno col nome del widget («OGGI», «DOMANI», «MERCOLEDÌ 30»; EN «TODAY», «TOMORROW»), Label 12 SemiBold
`soft`, da 68, 18 sopra e 4 sotto, `heading()`; poi la sua riga e le sue voci. La scheda è il primo, dovunque cada; i passati in
fondo, piegati. Oltre i 60 il `Tally` dice «57+» e «Altri 140 nel calendario» apre il calendario su quel giorno
(`content://com.android.calendar/time/<ms>`, se un'app lo apre). Sotto «Nuovo impegno», quelli di quel giorno col titolo capito
(«dentista domani alle 15»: «09:30 Dentista»); le regole della voce non cambiano.\
**Ogni settimana**: la scheda lo dice già (`RRULE`, stessa lettura); si aggiunge `INTERVAL` oltre 1, «Ogni 2 settimane» / "Every 2
weeks". Niente «l'ultima volta»: servirebbe un'altra lettura.

## 4. L'Agenda (spoglia; letters = min(scala, 1,3) × 215/183; n. 4, 5, 25)

| Misura | 100% | 200% |
|---|---|---|
| 4×2 | «LUNEDÌ» `accent`, 28; a destra la riga e 3 impegni; «Altri 3 oggi» sotto il numero | «LUNEDÌ 28», riga, il primo, «Altri 5 oggi» |
| 4×4 | la riga e tutti e 6 di oggi, poi «DOMANI» dove c'entra | riga, 4 impegni, «Altri 2 oggi» |
| 2×2 | «LUNEDÌ 28», riga, 2 impegni, «Altri 4 oggi» | riga, il primo, «Altri 5 oggi» |
| 2×1 | la riga sopra il primo | il primo |
| 1×2 | sotto il numero, con la linea: l'ora (in corso «Fino» sopra la fine) in 600, grande quanto c'entra; il titolo in due linee | «Fino», «10:45», l'ora del secondo |

- **Un'ora non si taglia mai**, si taglia il titolo: «Fino alle 10:45» → «Fino 10:45» → due linee; «12:30 – 13:00» → «12:30».
- **«Altri N oggi»** conta quelli di oggi da venire che mancano, anche oltre `AGENDA_MOST` (righe del cursore, stessa lettura):
  sotto l'ultimo se c'entra; se no in `Wide` sotto il numero, sulla base delle ore dell'ultimo; in `Narrow` al posto dell'ultimo se
  se ne vedono due, se no «+N» in fondo a «LUNEDÌ 28»; nella 2×1 solo TalkBack.

## 5. Il resto e le due scelte

- **Al 200%** (n. 17, 57): «·» solo fra due pezzi sulla stessa linea, se no due linee senza punto
  («Mercoledì 23» / «18:00 – 19:00»).
- **Resta com'è**: la scheda, l'arancione di «Passato», le ricerche per parole, il widget; si legge solo quello che si legge già,
  fuori dal main thread, niente su disco o nel log, nessun permesso né dipendenza, `SearchEventsTest` non più lento.
- **Parole nuove**: «Fino %1$s» / "Until %1$s"; «Ogni %d settimane» (e giorni, mesi, anni) / "Every %d weeks"; «Tutto il giorno:
  %1$s» / "All day: %1$s"; «+%1$d»; «%1$d+».
- **Da confermare con l'utente** (confermate il 29 dicembre 2026: sì a tutte e due). (1) Nella ricerca la riga «Tutto il giorno» sopra la scheda? Mia risposta: sì; la giornata si
  legge dall'alto, le ore restano in fila e la scheda resta la più grande. (2) Nel widget solo nomi e «+N»
  («Compleanno di Giulia +1»)? Mia risposta: sì; con «Tutto il giorno» davanti non resta posto per un nome, e TalkBack dice tutto.

## 6. Com'è adesso (sviluppo, 29 dicembre 2026)

Fatto come sopra, su `feature/full-days`; le due scelte da confermare stanno ognuna in un punto solo: `LINE_OVER_CARD` in
`search/Past.kt` (la riga sopra la scheda) e `LINE_NAMES_ONLY` in `widget/AgendaPart.kt` (solo nomi e «+N»), tutte e due `true`
come la risposta qui sopra. Le regole del §1 sono `fullDay`, `byDays` e `long` in `events/FullDay.kt` (`FullDayTest`, anche coi
cambi dell'ora); la ricerca è in `impegni.md`, il widget in `widget.md`. Dove è diverso dal disegno, o ne dice di più:

- **La scheda** sotto il nome di un giorno dice «Fino alle 10:45», come il disegno (dal 29 dicembre, dopo la revisione: al 200%
  «Adesso,» restava solo su una linea); altrove «Adesso, fino alle 10:45». Coi caratteri grandi il luogo di una serie va a capo
  senza il puntino in fondo, mai oltre due linee come nella 0.9.0: «Ogni settimana» / «Circolo Tennis La…»; un luogo solo su due.
- **Il seminario** è nella riga di mercoledì, «Fino alle 18:00», anche guardato da lunedì; martedì, cominciato, «Fino a domani».
- **Nel widget la riga di oggi cede** al suo primo e a «Altri N oggi» dove non ci stanno insieme (TalkBack la dice lo stesso), e
  toccata apre il calendario anche con un solo impegno: alta 23×letters, è meno di un dito.
- **Aperta**, la riga della ricerca dice solo «Tutto il giorno», come la riga dei passati aperta dice «Impegni passati»; le sue voci
  sono quelle di adesso, «Convegno a Milano / Fino a mercoledì 30».
- **«Mostra altri N»** si legge «Mostra altri» col numero del `Tally` accanto; TalkBack «Mostra altri, 16», e «Mostra altri, 57+»
  dove il calendario ne ha più di 60.
- **«Altri 140 nel calendario»** si tocca solo dove un'app apre il calendario su un giorno; dove nessuna lo fa resta una scritta.
- **Non più lento**, come vuole il §5: un giorno guarda prima le ore di ognuno (`ofDay`), e «impegni» mette in ordine solo i primi
  60 (`firstByTime`). Con 6.600 impegni, sulla stessa macchina e a turno con la versione di prima, «oggi» da 1,29 a 0,19 ms di
  mediana, «impegni» da 1,43 a 1,09, le parole come prima (`SearchEventsTest`).
- Nelle prove sul telefono, coi giorni di questi disegni scritti nel calendario e l'orologio alle 10:41 di quel lunedì: `days`,
  `days-seen` e `days-agenda` (`prove-controlli.md`), con le foto da guardare accanto a queste.
