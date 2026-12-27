# Compito: gli impegni, nella ricerca e sulla Home (`feature/agenda`)

Sei lo sviluppatore di myGlass. L'utente, il 27 dicembre 2026: «Sì fai chiedere [il] permesso del calendario, così se cerco un impegno mi
propone la scheda». Quindi `READ_CALENDAR`, **solo in lettura**, per due cose e nient'altro: gli impegni nella ricerca e il widget «Agenda».
`WRITE_CALENDAR` no.

Prima `comune.md`; le note `ricerca.md` (tutta: «Per farne una» dice i punti in cui nasce una fonte), `widget.md`, `prove.md`, `rilascio.md` (il
guardiano dell'APK); `design-0.8.md`, punto 0 e pezzo 4 (il widget: misure, stati, testi, cosa si legge e come); e il disegno della scheda nella
ricerca, `design-0.8.md` pezzo 8, che il direttore artistico sta facendo: finché non c'è si lavora al resto.

## In quest'ordine

1. **Leggere il calendario** (un pacchetto suo, `events/`): regole pure in un file con test, Android in un altro, uno solo.
   - `CalendarContract.Instances`, lontano dal main thread, con le sole colonne che servono. Solo calendari visibili; niente di annullato; niente che
     l'utente ha rifiutato (`SELF_ATTENDEE_STATUS`). «Tutto il giorno» è in UTC: si legge come data. Un impegno che si ripete conta una volta.
   - Quello che scrive un'altra app (titolo, luogo, colore) passa da `told` e può mancare, essere enorme o lanciare un'eccezione.
   - Manifest: `READ_CALENDAR` e niente altro, con la sua riga e il perché in `.github/apk_guard.txt`; il commento in cima al manifest resta vero.
2. **Nella ricerca**, una fonte nuova: `Group.Events`, tra `People` e `House`.
   - **La scheda**: scrivendo una parola di un impegno («dentista») il primo è una scheda con giorno, titolo, ore e luogo; gli altri righe. Un tocco lo
     apre nel calendario (`ACTION_VIEW` su `Events/<id>` con inizio e fine). Con un luogo c'è la freccia che apre la mappa del telefono
     (`HouseMaps.kt` fa già la stessa cosa), e la apre solo una mano sul suo tasto. Com'è fatta lo dice il pezzo 8.
   - Si trovano per titolo e luogo, con le regole delle parole che ci sono già (`Names.kt`, `Find.kt`); mai per la descrizione né per gli invitati.
   - Da un anno fa a un anno avanti. Prima quello in corso e i prossimi, per data; di quelli passati il più recente, solo se di prossimi non ce n'è, o
     sotto «Mostra altri». Di uno che si ripete il prossimo.
   - «impegni», «agenda», «appuntamenti» danno i prossimi; «oggi», «domani», «dopodomani» e i giorni della settimana quelli di quel giorno
     (e lo stesso in inglese): una funzione pura, con test, che conosce solo quelle parole.
   - Spenta finché nessuno la accende (`Choices`): dalla pagina «Ricerca» o dalla proposta in fondo ai risultati, che chiedono il permesso ad Android come i
     contatti. **Un sì solo vale per tutte e due**: chi dà il permesso mettendo il widget ha accesa anche la ricerca, se non l'aveva spenta lui; la frase della
     domanda lo dice: «Per gli impegni, Android chiede se myGlass può leggere il calendario. Restano sul telefono, e li trovi anche cercando.» / “For your
     events, Android asks whether myGlass may read the calendar. They stay on the phone, and the search finds them too.”
   - Si legge solo mentre si cerca, si tiene in memoria come i contatti (`Memory`), mai su disco, nel log o in una copia. Le parole scritte non vanno al
     calendario: si legge e si confronta qui.
   - Vai apre un impegno se è il primo (`Found.byGo`).
3. **Il widget «Agenda»**: il pezzo 4 di `design-0.8.md`, tutto. Nasce sopra `feature/now-playing`, che porta `Ask`, `kind: "playing"` e il modo in cui un
   widget nuovo sta in galleria, editor e copia: quando arrivi qui unisci quel ramo nel tuo.

## Prove

- Test puri: giorni e UTC (Roma, New York, il cambio dell'ora), uno di più giorni, uno che si ripete, l'ordine, i giorni scritti a parole, quante righe ci
  stanno, chi accende cosa.
- Release, gruppo nuovo `events`, con impegni inventati messi nel calendario dell'emulatore («Dentista», «Caffè con Elena», «Cena della vigilia»): spenta, non
  si legge niente; accesa dalla pagina, Android chiede; un no; un sì; la scheda; un tocco apre il calendario su quel giorno; la mappa; un impegno che
  cambia; 2.000 impegni (quanto ci mette, e che una lettera risponda nello stesso fotogramma); un titolo di 10.000 lettere; il log senza nessuna di
  quelle parole. Poi il widget, con quello che dice il pezzo 4.
- Foto: la scheda e le righe in tutti i temi, sopra una foto, al 200%; il widget in ogni misura.
- Le note: `ricerca.md` (una riga nell'elenco di cosa trova il campo), una nota sua se serve (`impegni.md`, con la sua riga nella tabella di `CLAUDE.md`), `widget.md`,
  `docs/WIDGETS.md`.
