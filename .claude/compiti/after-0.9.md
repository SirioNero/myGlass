# Quello che la 0.9.0 lascia (raccolto dal coordinatore, 28 dicembre 2026)

Ogni punto viene da chi ha riletto, guardato o provato la 0.9.0; chi lo prende guarda prima se è ancora vero.

## Gli impegni, per chi ne ha tanti (occhio dei giorni pieni, sulle foto della prova con Baïkal)

1. **Il più vicino non è il primo** (conta molto). `byTime` in `events/Events.kt` mette prima quello che dura tutto il giorno e quello di più giorni cominciato prima: «domani» con 21 impegni mostra un convegno di tre
   giorni, una giornata ecologica e un compleanno, e nessuna delle 18 cose con l'ora; l'Agenda 4×2 dà due posti su tre a loro. Proposta: in una giornata, quello che dura tutto il giorno e quello di più giorni già cominciato stanno in una riga
   sola di 48 dp, «Tutto il giorno · Giornata ecologica, Compleanno di Matteo, Convegno a Milano», tagliata in fondo, con la linea di colore del primo; la scheda è la prima cosa con l'ora non ancora finita. Nell'Agenda larga quella riga va
   nella colonna di sinistra sotto il numero (SMALL 13,5 dp, al più due nomi e «+1»), nella stretta una riga sotto il nome del giorno. Cambia insieme la ricerca, il widget e TalkBack.
2. **La lista aperta è un muro**: «domani» aperto fa 21 voci di 59 dp. Voci di una riga, 48 dp, con l'ora a sinistra in una colonna di 44 dp (cifre tabellari) e il titolo accanto; «impegni» diviso per giorno, col nome del giorno come nel widget.
3. Una serie nella scheda: «Ogni settimana · l'ultima volta mercoledì 23».
4. L'Agenda al 200%: l'ora non si taglia mai, si taglia il titolo; dove «Fino alle 10:45» non c'entra, «Fino 10:45»; se no due righe.
5. L'Agenda 1×2 è vuota nella metà di sotto: l'ora del prossimo impegno con la sua linea di colore, o la misura non si offre.
6. Fossify apre un impegno che si ripete dal primo giorno della serie (difetto di Fossify, non nostro).

## La ricerca

7. Una ricerca tenuta si compone tutta al primo fotogramma della molla dell'apertura (`home/Library.kt`, `keeping.take()`), contro `vetro.md`. È una volta sola, quanto una lettera scritta; nessuna prova lo misura. Se si vede uno scatto, le parole tornano quando il dito scende su «Cerca».
8. «Mostra altri» con 60 impegni, o 50 passati per volta, compone tutte le righe in una volta: se si vede uno scatto, righe come voci della lista.
9. «Cerca in» un negozio di app che non prende le parole le copia negli appunti (`Searching.kt`): lo dice la riga? Da guardare con la frase di `search_private`.
10. Il riempimento automatico di Android (Autofill) sul campo della ricerca non è stato guardato.
11. Una ricerca tenuta con le parole di un'app dello spazio privato torna anche quando lo spazio si è chiuso (voluto, `keep-locked`: le parole le ha scritte chi ha il telefono in mano): da decidere con l'utente, un giorno.

12. Una nota la cui ricerca si chiude mentre la riga dice «Scrivo…»: riaperta, la riga è nuova e dice «Scrivi», e la risposta della prima non si vede (`search/JotBlock.kt`, `Results.kt`; prima della 0.9.0 la ricerca non si teneva).
    Un tocco dà «Riprova tra poco», passato il minuto la scrive di nuovo. Tenere anche un `Done` in `search.notes.recent`, tolto quando «Annulla» riesce, o la riga nuova che legge lo stato di quella ancora in viaggio.
13. L'Agenda, mentre aspetta che il calendario stia fermo (`changed.stillAfter`, `widget/AgendaSource.kt`), non sente `again`: un cambio di fuso, di data, o il sì al permesso durante una sincronizzazione arrivano fino a 10 s dopo.
14. Il dialogo «Ho trovato» con tre app e le lettere al 200% è più alto dello schermo: «Aggiungi alla ricerca» sta in fondo e si arriva scorrendo.
15. «Azioni delle app» era «Dentro le app» fino alla 0.8.1: le novità non lo dicono.

16. `search/Planner.kt`: alla prima ricerca dopo una lettura del calendario, se le parole stanno solo nei cinque anni prima, le fonti lente si possono richiedere una volta in più, e una che tarda va in fondo. Nessuna prova lo mostra ancora.
17. Nella lista degli impegni passati, coi caratteri al 200%, la data va a capo dopo il puntino.

## La famiglia (myCar, Plancia, Xonos)

18. Quando si spegne myGlass da dentro myCar, la scheda «Ho trovato myCar» si mostra una volta, e il suo sì riaccende myCar: da decidere con l'utente se va bene.
19. `hello` di myCar dice anche se in un servizio si è entrati (`signed_in`) prima del sì; myGlass non lo legge. Da togliere dalla porta di myCar, quando ci si lavora (lì scrive solo Fable 5.2).
20. myCar potrebbe preparare le icone dei servizi già al sì, invece di prenderle alla prima domanda.

## Da guardare sul telefono vero

21. «domani» scritto subito dopo lo sblocco con 6.600 impegni (oltre 150 ms, 500 la prima volta, il gruppo «Impegni» finisce in fondo); la tastiera vera sopra la scheda «Nuovo impegno» e la riga della nota; il widget mentre DAVx⁵ sincronizza tutti gli anni; TalkBack su «Mostra altri, 18» e sull'Agenda con «Altri 12 oggi»; l'arancione di «Passato» al sole.
22. La scheda «Ho trovato myCar»: come sale e come arrivano le icone a 120 Hz; la prima riga «Cerca “…” in Spotify» dopo il sì; la tastiera sopra le ultime ricerche; TalkBack sulla scheda.

## Aggiunti dopo la prova con Baïkal, quella con la vera myCar e la rilettura delle 14

23. **«dentista domani alle 15» non dice che quel giorno c'è già il dentista**: sotto la scheda «Nuovo impegno» si potrebbero mostrare gli impegni di quel giorno che hanno le altre parole («dentista»), contro i doppioni. Oggi un'ora fra le parole non trova niente.
24. La riga «Altri N nel calendario» (`Beyond`, `search/PastRows.kt`) dice quanti ce ne sono e toccata non fa niente: potrebbe aprire il calendario su quel giorno. E prima di «Mostra altri 57» niente dice che dietro ce ne sono di più.
25. L'Agenda 4×2 al 200% con un impegno solo non dice quanti altri ce ne sono; se ne resta fuori uno solo e sotto non c'è posto, non dice niente. Con più di 60 impegni in un giorno «Altri N oggi» dice meno del vero (`AGENDA_MOST`).
26. Al 200% le parole sotto «Più usate» stanno strette accanto a «Dimentica».
27. `SongRow` dopo 8 s segna come arrivate le parole di una ricerca scritta dopo.
28. `Planner.watch()`: se `changes()` finisce subito (calendario di Android assente) il ciclo resta fermo e non si rimette in ascolto fino a `unwatch()`. Oggi non ci si arriva (`Sources.on` lo chiama solo col permesso).
29. L'icona di YouTube non arriva dalla porta di myCar nelle prove su GitHub (la riga resta «Y» finché l'app non è sul telefono): `SiteIcons` la chiede a `www.youtube.com`, che lì dà forse la pagina del consenso. Da guardare in Italia, col telefono.
30. Nelle prove: `baikal-found` legge lo schermo mentre il cursore lampeggia (si legge con `on_screen`; in `try/baikal-09` la ricerca si apre con `search_door()`), e ogni parola lì legge il calendario due volte a 7 s di distanza; nessuna prova che possa fallire guarda come il widget usa `stillAfter` e `sameAs`; la ricerca durante una sincronizzazione vera non è provata, solo il suo test; `CalendarStillTest` usa il tempo vero con finestre strette.
31. `preview.yml`: il lavoro `publish` ha `if: always()`, e una corsa fermata riscrive i risultati di quella di prima con «not seen»: `if: ${{ !cancelled() }}`.
