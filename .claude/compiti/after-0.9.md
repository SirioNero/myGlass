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
14. Il dialogo «Ho trovato» con tre app e le lettere al 200% è più alto dello schermo: «Aggiungi alla ricerca» sta in fondo e si arriva scorrendo. (Fatto in `feature/search-page`: il sì e il no stanno in fondo, sotto quello che scorre, `CardText`.)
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
26. (Fatto nella 0.9.0, `feature/nine-seen-page`: «Dimentica» sta sotto la frase.)
27. `SongRow` dopo 8 s segna come arrivate le parole di una ricerca scritta dopo.
28. `Planner.watch()`: se `changes()` finisce subito (calendario di Android assente) il ciclo resta fermo e non si rimette in ascolto fino a `unwatch()`. Oggi non ci si arriva (`Sources.on` lo chiama solo col permesso).
29. L'icona di YouTube non arriva dalla porta di myCar nelle prove su GitHub (la riga resta «Y» finché l'app non è sul telefono): `SiteIcons` la chiede a `www.youtube.com`, che lì dà forse la pagina del consenso. Da guardare in Italia, col telefono.
30. Nelle prove: `baikal-found` legge lo schermo mentre il cursore lampeggia (si legge con `on_screen`; in `try/baikal-09` la ricerca si apre con `search_door()`), e ogni parola lì legge il calendario due volte a 7 s di distanza; nessuna prova che possa fallire guarda come il widget usa `stillAfter` e `sameAs`; la ricerca durante una sincronizzazione vera non è provata, solo il suo test; `CalendarStillTest` usa il tempo vero con finestre strette.
31. `preview.yml`: il lavoro `publish` ha `if: always()`, e una corsa fermata riscrive i risultati di quella di prima con «not seen»: `if: ${{ !cancelled() }}`.

## Aggiunti dopo i due occhi e la prova vera della musica

32. **Il blocco della musica è alto**: ogni riga ripete le parole già scritte nel campo e va su due righe (74 dp). Da pesare una riga di una linea sola, «Cerca in Spotify» (circa 58 dp), che dice ancora dove vanno le parole. Cambierebbero anche `search_private` e i controlli che cercano «Cerca “…” in».
33. **Da chiedere all'utente**: quando le parole hanno un'ora («dentista domani alle 15»), le app di musica in una riga sola, o nessuna?
34. **Da chiedere all'utente**: con un giorno senza ora («dentista martedì») la scheda «Nuovo impegno» esce in cima anche quando quel giorno il dentista c'è già. Va con il punto 23.
35. Con Plancia accesa e Home Assistant senza elenchi la pagina dice solo «Nessuna riga in più quando cerchi» (`NotesSays.Nowhere`, `NoteDoor.kt`; `SAYS_NOWHERE` nei controlli): meglio «Home Assistant non ha ancora un elenco: fanne uno lì.» / “Home Assistant has no list yet: make one there.” (Fatto in `feature/search-page`: `NotesSays.NoLists`.)
36. Una cosa con due nomi: le ultime ricerche si tolgono con «Rimuovi tutte» nel menu e «Dimentica» nella pagina, dove «Dimentica» c'è due volte: TalkBack deve dire di quale blocco è ognuno. (Fatto in `feature/search-page`: «Rimuovi tutte» nella pagina, e TalkBack dice di quale blocco è ognuno.)
37. «Tieni la ricerca» e «Ultime ricerche» stanno alla quinta schermata della pagina Ricerca: chi non vuole che resti niente deve scorrere sedici interruttori. (Fatto in `feature/search-page`: «Cosa trova» in sette righe, e «Cosa ricorda» viene subito dopo.)
38. In fondo alla lista le righe senza titolo («Scrivi … in Note», «Mostra risultati dal web», le proposte) stanno a 39, 44 e 48 dp l'una dall'altra: 40 per tutte.
39. Al 200% «Le canzoni arrivano / qui» lascia una parola sola: `LineBreak.Heading` sul dettaglio di `ListenRow`, e su «Scegli un motore di ricerca». (Fatto in `feature/search-page`.)
40. **Il patto della musica**: con il server fermo «Xonos non ha risposto in tempo» arriva dopo 31-33 s (due domande da 15 s), e Xonos lo sa subito. Un segno `io.github.sirionero.myglass.LATE` negli extra, come `MORE`, che myGlass legge come `Heard.Late` senza richiedere.
41. Quando la libreria ha già tre canzoni o più, quelle degli altri servizi stanno dietro «Mostra altri N» (`withRest` in `search/Players.kt`): per chi ha Spotify in Music Assistant conta. Da guardare col direttore artistico.
42. Il ▶ in fondo alla riga di Xonos vuole lì un'attività o un MediaSession con `MEDIA_PLAY_FROM_SEARCH`.
43. myCar, dalla rilettura: «Tutti i risultati» manca quando myCar muore o tace e il servizio non ha la sua app (`allShown`, `CarSongs.kt`); `doorFound` e `helloAgain` toccano variabili del main thread da un altro (`Family.kt`); `COUNTRY` (`PlayerPages.kt`) accetta `music.amazon.` più qualunque dominio di due o tre lettere; `KinDoor.icon` decodifica intera un'immagine con un lato lunghissimo; `carService` (`Kin.kt`) non rifiuta un servizio la cui app è myCar.
44. In Plancia la spiegazione di «myGlass può scrivere nei tuoi elenchi» è di circa 110 parole: a chi arriva da myGlass basta la prima frase.
45. **Solo sul telefono vero**: la scheda «Ho trovato myCar» e la ricerca ritrovata a 120 Hz; le tre ultime ricerche sopra la sua tastiera (nell'emulatore restano 35 dp); «Passato» al sole; TalkBack sulla scheda nuova con gli impegni sotto; in quale calendario Fossify salva l'impegno nuovo; quanto ci mettono le canzoni di myCar e di Xonos.

## Aggiunti dopo gli ultimi ritocchi (15:10)

46. Un segno «si esce» (disegno nostro, 16 dp, in `ui/Glyphs.kt`) in fondo a «Tutti i risultati in …»: oggi niente dice che si apre un'altra app. (Fatto in `feature/search-page`: `Glyph.Out`, `WordsOut` in `PlayerBlock.kt`.)
47. Al 200% la freccia di «Mostra altri N» (`Tally`, `PastRows.kt`) non cresce con le lettere, come quelle di `Kit.kt` e `Fold.kt`. (Fatto in `feature/search-page`.)
48. Col tema Carta l'icona che dà myCar resta a colori, accanto alle altre che non lo sono. (Fatto in `feature/search-page`: grigia anche lei, `doorTint`.)
49. **Xonos, da decidere con l'utente**: con il server fermo la riga resta su «Chiedo a Xonos…» per 31-33 s (va col punto 40); la ricerca di Xonos in macchina ha lo stesso difetto dei servizi non ancora caricati; nessuna corsa di Xonos lancia `MyGlassCheckKt` e `KeeperCheckKt`.
50. Nelle prove: dove una ricerca torna dal suo tasto, il riquadro del campo si prende prima di chiudere (`found_again`), e una lista si riporta su a tratti corti: tirata oltre la cima chiude la ricerca.

## Aggiunti dopo le ultime riletture (15:26)

51. Con soli spazi nel campo la ricerca è una pagina vuota, con la X: né «Più usate» né le ultime ricerche. Uno spazio scritto per sbaglio dovrebbe valere come il campo vuoto.
52. Quando tre parole o più arrivano tutte insieme (una ricerca recente, un incolla, domani la voce) la riga della nota arriva fino a 150-500 ms dopo quelle della musica e le spinge giù di una riga: nel primo fotogramma, come `inside`. Serve prima della 1.0.0.
53. Con tre parole e niente trovato la nota è la prima riga e il web prende il titolo «Sul web» (`Results.kt`): da guardare col direttore artistico.
54. Parole da correggere: `.claude/note/ricerca.md` e `search/Listen.kt` dicono «due parole senza un'ora», e con «cena sabato» non torna: «due parole che non scrivono un impegno».
55. `docs/SOURCES.md` dice che basta quella pagina, ma «Controlla l'elenco in Home Assistant» è falso per una fonte che non è Home Assistant: la fonte dovrebbe poter dire dove sta il suo elenco.
56. Nelle prove: nessun controllo guarda che sotto la scheda «Nuovo impegno» il primo impegno sia una riga (`together_new_high`), né cerca «Risponde con myCar, e ascolti subito»; `car-rows` non prova davvero che al sì le icone si chiedano di nuovo; i segni delle icone non si azzerano se myGlass viene acceso da dentro myCar.
57. Al 200% la data di un impegno finisce col puntino («Sabato 2 ·») quando l'ora va a capo: il separatore solo dove le due stanno sulla stessa riga.
58. **Xonos, da decidere con l'utente**: l'attesa dei servizi serve anche alla ricerca in macchina e a quella del telefono, che col server appena partito hanno lo stesso guasto.

## Aggiunti nelle ultime ore prima della firma (16:05)

59. Con le lettere al 130% o al 150% la riga della nota in dubbio cresce di una riga mentre il suo titolo si accorcia (`difetti.md`): il titolo che se ne va dovrebbe sfumare senza occupare righe. Col direttore artistico.
60. Anche nelle righe della ricerca una parola resta sola, dal 130% in su («Lo permetti nella pagina di / Android») e in una riga di
    myCar già al 100% («SoundCloud chiede l'accesso: si fa in myCar, / in Musica»): righe pari anche lì, sul titolo e sul dettaglio
    (`ListenRow`, le righe di myCar, le proposte), come adesso in `Line` di `ui/Kit.kt`. (Fatto in `feature/search-page`: `even` in `Results.kt`, `ListenRow`.)
61. Nelle prove: `car-rows` aspetta 36 s e ne basterebbero meno; la striscia dell'Agenda 2×1 con un impegno di un altro giorno resta vuota, e i mesi corti di un periodo di più giorni non li ha visti nessuno schermo.
62. In inglese la stessa cosa è detta «outside backups» e «out of backups»: una sola. (Fatto in `feature/search-page`: «outside backups».)
63. «Mostra altri 57» potrebbe dire che ce ne sono anche oltre quelli letti, ora che sotto c'è «Altri 500 nel calendario».
64. Con due parole che non scrivono un impegno la nota sta fra «Mostra altri» del web e «Mostra risultati dal web»: guardare sul
    telefono se la seconda sembra staccata dal suo gruppo; in `withJot` (`search/Listen.kt`) può andare prima della nota.
65. Solo commenti: in `over` (`search/Results.kt`) dire perché «Mostra risultati dal web», che non ha titolo come la nota, resta a
    8 dp (è del web, sotto il suo «Mostra altri»); in `Listen.kt` una riga del KDoc di `withJot` è troppo lunga.
66. In inglese «Answers through myCar; / on, you can also play at once» non l'ha fotografata nessuna prova. (Fatto in `feature/search-page`: `car-page-english`.)

## Dagli ultimi due occhi sulle foto della 0.9.0 (16:41): «può uscire», e questo per dopo

Le foto e le misure stanno nel resoconto; i numeri sono questi, in ordine di quanto contano.

67. **Il paragrafo di myCar nella pagina «Ricerca»** (`SwitchLine` in `ui/Kit.kt`; si vede solo prima del sì): è a metà strada fra il
    suo interruttore e la riga dopo (22,9 dp e 22,9; al 200% 27 e 24). Dove le righe si toccano `top` va da 8 a 0 dp (15 contro 23),
    dove no resta 8: `top = if (LocalTouching.current) 0.dp else 8.dp`. Lì accanto, al 200% resta sola «permettono.»: righe pari. (Fatto in `feature/search-page`.)
68. **Gli angoli della scheda «Ho trovato myCar»** (`ROUND` di `FoundPane.kt`, 24 dp a 12,6 dal bordo): che seguano quelli dello
    schermo, `RoundedCorner` di Android meno `SIDE`, mai meno di 24. Un conto fatto una volta. Prima si guarda su una foto. (Fatto in `feature/search-page`: `cardRound` in `Kin.kt`.)
69. **Le due icone della scheda** (`Signs` in `FamilyCard.kt`): che finiscano una sopra l'altra di 12 dp con un anello di 3, come le
    disegna la riga in cima alla pagina (`Overlapped`), e non una accanto all'altra. Prima si guarda su una foto. (Fatto in `feature/search-page`.)
70. La frase in fondo alla pagina «Ricerca» (`search_private`) sta 16 dp sotto le «Più usate», e sembra una loro riga: 32, come fra
    un gruppo e l'altro. (Fatto in `feature/search-page`.)
71. Le capsule sole su una riga: nella scheda i servizi vanno 3+1, in «Tieni la ricerca» al 200% «1 ora» resta sola. Righe pari
    anche per loro (al più ⌈n/r⌉ per riga): `FlowRow` in `FamilyCard.kt`, `Chips` in `ui/Kit.kt`. (Fatto in `feature/search-page`: `EvenRows` in `ui/Even.kt`.)
72. Nelle prove: la scheda «Ho trovato myCar» in Chiaro sopra una foto scura (il tema dell'utente) nel gruppo `family`, dove adesso è
    solo in Scuro; e `events-beyond` nello stesso tema. (Fatto in `feature/search-page`: `family-seen`, e `events-beyond` in Chiaro sopra la foto scura.)
73. Sul telefono vero: un tocco sul paragrafo di myCar accende l'interruttore, perché la riga è una cosa sola: vedere se sorprende.
