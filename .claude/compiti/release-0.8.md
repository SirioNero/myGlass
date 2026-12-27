# Verso la 0.8.0 (piano, dal 27 dicembre 2026)

## Cosa ha chiesto l'utente

- Il 26 dicembre, sulle «5 cose» del direttore artistico (in fondo a `design-0.7.md`): «Procedi con la 1 e la 5, il resto poi,
  continua!». La 1 e la 5 sono nella 0.7.0. Il resto: **2** i widget di myGlass per agenda e musica, **3** un benvenuto alla prima
  apertura, **4** le pagine di Aspetto con anteprime vive e meno parole.
- Il 24 dicembre, «Sì a tutto»: l'accesso alle notifiche anche per **i pallini sulle icone** (`dots.md`); la libreria
  `androidx.media` per **cercare nelle app di musica** (`search-apps.md`, parte 4).
- Il 27 dicembre: «poi parti con la 0.8. Che ci sia sempre un occhio artistico».

**Il disegno è fatto** (`design-0.8.md`, bozzetti sul ramo `design/0.8`), e l'utente ha avuto i bozzetti il 27 dicembre alle 16:50 UTC. Cosa
gli si è chiesto, e finché non risponde si va avanti così:

| Domanda | Senza risposta |
|---|---|
| Il permesso di leggere il calendario | **sì** (17:05 UTC): «Sì fai chiedere permise di del calendario, così se cerco un impegno mi propone la scheda». Per il widget e per la ricerca: `agenda.md` |
| I pallini nel colore della Home e non rossi, spenti di partenza | come nel disegno |
| Il colore preso dalla foto | si fa, come scelta in più: chi non la tocca resta com'è |

## I pezzi

| Pezzo | Cosa porta | Permessi | Dove tocca |
|---|---|---|---|
| Benvenuto | la prima apertura non è una pagina di impostazioni: tre temi grandi da toccare, «Usa myGlass come Home», e la Home | nessuno | `ui/WelcomeScreen.kt` nuovo, `home/HomeSketch.kt`, `home/HomeState.kt`, `MainActivity.kt` |
| Aspetto dal vivo | ogni scelta si vede mentre la si fa; al più una riga di parole | nessuno | `ui/LookScreen.kt` e le sue schede, i testi |
| «In riproduzione» | la copertina, il brano, l'artista, i tasti; un tocco apre l'app che suona | l'accesso alle notifiche che c'è già: Android fa vedere cosa suona solo a chi ce l'ha (`MediaSessionManager`) | `now-playing.md`: `widget/`, `playing/`, `docs/WIDGETS.md` |
| Impegni | nella ricerca, la scheda di quello che si cerca; sulla Home, il widget «Agenda» | `READ_CALENDAR`, col sì dell'utente: facoltativo, chiesto accendendo la fonte o mettendo il widget | `agenda.md`: `events/`, `search/`, `widget/` |
| Pallini | sull'icona di un'app con notifiche; spenti di partenza | l'accesso alle notifiche che c'è già | `dots.md` |
| Musica nella ricerca | brani e album dentro le app di musica, con un tocco | nessuno (`androidx.media` ha già il sì) | `search-apps.md`, parte 4 |
| Il colore della foto | in «Colore in evidenza» il primo è «Dalla foto»: il più vivo dei suoi colori, reso leggibile | nessuno | `theme/`, la scheda, i test |
| Rifiniture | gli otto punti del pezzo 6 di `design-0.8.md`, in quell'ordine | nessuno | |

## Rimandato dalla 0.7.0 (direttore artistico, 27 dicembre 2026)

- Una raccolta con un'app sola va in «Altre»: `gather` in `apps/Gatherings.kt`, con un caso in `GatheringsTest`.
- Una raccolta aperta sta sopra un elenco solo scurito: la stessa lastra smerigliata del menu (`drawFrost` in `home/TileMenu.kt`) anche
  sotto `home/OpenCollection.kt`.
- `search_engine_detail`: «L'indirizzo dei risultati del tuo motore, con %s al posto delle parole.» / «The address of your engine's
  results, with %s in place of the words.»
- Le placche oliva e marroni nei temi scuri più scure e meno sature: si provano sulle icone vere (`apps…`).
- Da guardare sul telefono: i movimenti a 120 Hz, una raccolta con decine di app, la A–Z col dito, le barre di luci e volume, l'oro delle
  luci al sole, lo spazio privato col blocco vero, le placche delle sue app, la riga del web con Vanadium, la freccia della mappa.

## Secondo giro di rifiniture (da chi ha riletto la 0.7.0, 27 dicembre 2026)

Quando `feature/finish-0.8` è finito, su un ramo suo. In ordine:

1. **Le app del profilo di lavoro non hanno il segno del profilo** (c'era già nella 0.6.0, con le raccolte si vede: due «File», due
   «Orologio» uguali). `apps/Apps.kt`, `draw(…)`: `ofProfile` per ogni `app.user` che non è il proprio, disegnato una volta con l'icona; per
   TalkBack l'etichetta di `getUserBadgedLabel`. Senza segno restano solo le app dello spazio privato dentro il loro vetro (`elenco.md`).
2. **Caratteri grandi**: nelle barre della casa il numero prima delle parole, o accanto al titolo (`HouseCapsule.kt`: per un lettore che suona
   finisce dopo i puntini); i suggerimenti del web su due righe al più (`WebBlock.kt`: al 200% sono tutti «Monte Bi…»).
3. **I suggerimenti del web**: il disco di «Riempi» diventa la sola freccia, 20 dp in `theme.soft`, sempre 48 dp per il dito: con le tessere a
   sinistra fanno otto forme grigie, e pesano più della scheda.
4. **Interruttori e prese**: `ThingKind.Switch` li mette insieme, e si legge «Presa acquario · Acceso». Due parole senza genere («Con
   corrente», «Senza corrente»), nelle due lingue e nella prova.
5. **Una riga che arriva tardi sotto il dito** (`Results.kt`, `Touched`): le righe normali non hanno la regola del mezzo secondo di quelle
   della casa e del web, e adesso le notifiche possono arrivare anche secondi dopo.
6. **La freccia di una persona** (`HousePerson.kt`): si tiene con la posizione da cui è nata, e si mostra solo se è ancora quella.
7. **Il permesso della rete**: l'app dice «il permesso Rete di myGlass», le novità «Network». Quale delle due mostra GrapheneOS in italiano
   lo dice il telefono dell'utente.
8. **Prove**: un secondo lettore nella cucina dell'app amica (`house-board` vede così anche il lettore scelto a mano); i tempi in `prove.md`;
   in `rilascio.md`, `skip-checks: true` vale come `[skip ci]`, e il link funziona finché le Release immutabili sono spente; le azioni di
   GitHub fatte per Node 20; `check-release.sh` toglie la sua cartella anche se si ferma a metà. In `build.yml` una Build di un ramo che
   ha già un commit nuovo lascia il posto (`concurrency`, tranne che su `main`): con otto squadre insieme erano macchine perse.
9. **Lo spazio privato aperto dalla A–Z o dalla ricerca** (`AToZ.kt`, `Searching.kt`): solo il tasto «Sblocca» dice a `Unlocking` che si aspetta
   il PIN, e da lì l'elenco si chiude ancora dietro la pagina di Android. Scriverlo in `Apps.openSpace()`, da dove passano tutte e tre.

Dal 27 dicembre alle 18:19 UTC lo fanno in due: `feature/polish-search` (2-6) e `feature/polish-apps` (1, 8, 9), nati dalla candidata della 0.7.0.
Trovati dopo, e affidati a `feature/polish-menus` (alle 18:35 UTC, nato dalla candidata anche lui):

10. **Un errore nel log di una versione vera non si capisce**: R8 cambia nome alle eccezioni (`The copy can't be read: bm1`, da `BackupCard.kt`). Tenere i nomi di
    ciò che estende `Throwable` in `proguard-rules.pro`, e guardare quanto pesa.
11. **Il menu di un file trovato** (`search-files-menu.png`) sta da solo sullo sfondo sfocato, senza la riga che si tiene: per un'app l'icona sale sopra il menu.
    `ricerca.md` dice che la riga resta accesa: o si vede, o si corregge la nota. Lo decide il direttore artistico.
12. **Il menu di un widget nudo sopra una foto scura** (il caso dell'utente, `menu-seen-on-a-dark-photo-widget.png`): il filo attorno al posto del widget si disegna solo
    su uno sfondo chiaro (`UnderMenu` in `home/TileMenu.kt`), e il menu sembra lontano 59 dp dall'anello. Il filo al 45% (`ASKED_OF`) anche lì, in `onWallpaper`.
13. **I fianchi di un menu** (`around.columns.span` in `home/TileMenu.kt`) stanno sulle colonne, e si mancano di poco (7 dp sotto un widget, 13 sopra un'icona). La larghezza resta
    quella di adesso (almeno `MENU_WIDE`); sotto un widget o una cartella grande prende i fianchi della lastra, o parte dal suo bordo più vicino al bordo dello schermo se è
    più stretta; sopra un'icona si centra sulla copia, e dove uscirebbe dai 18 dp di margine parte dal bordo della copia (`home/Beside.kt`, `BesideTest`, `griglia.md`).
14. **Lo spazio privato sotto le raccolte**: le sue app sulle stesse x delle icone delle raccolte (`SpaceRows.kt` con `ShelfFit`): la seconda e la terza colonna sono 14 dp fuori riga.
15. **La casa al 200%**: dove il tasto va già sotto, stanza e stato di una cosa su due righe («Cantina · Non disponi…», `WhereAndHow` in `HouseRow.kt`); il riassunto di una stanza
    una parte per riga, senza un puntino in fondo (`HouseBoard.kt`).
16. **L'elenco che resta quando non deve**: schermo spento o chiamata mentre Android chiede il blocco dello spazio privato (`difetti.md`). `polish-apps` ha già fatto metà: la domanda
    si scrive in `Apps.openSpace()` e si dimentica se Android non la prende. Resta, in `HomeScreen.kt` quando la Home si ferma: l'elenco resta solo se lo schermo è acceso
    (`PowerManager.isInteractive`); e `Unlocking` ricorda da quanto la Home è via (`elapsedRealtime`): dopo un minuto si torna alla Home. I casi in `UnlockingTest`.
    Con una tastiera attaccata al telefono, dopo il PIN Android dà il cursore al campo dell'elenco, e la A–Z prende il posto delle raccolte: si tiene così.
17. **Prove**: il gruppo `messages` con Android 15 prende 905 s (ne ha 720 di posto: `notes` e `sms` vanno alleggeriti o divisi); `keep_log` tiene le righe di
    `AccessibilityNodeInfoDumper`, che non è myGlass e ripete le parole che sono sullo schermo: si scartano, perché quel log va su un ramo pubblico. Da chi ha riletto `space-pin`: con lo
    schermo che non si legge è «not seen», non un errore; se il telefono non riparte si deve leggere quello, e non «the PIN does not go away». In `Beside.kt` i commenti di prima (il
    menu si misura dal bordo di quello che si tiene, non dalla fine del nome), e `BesideTest` coi valori che `MenuCard` passa davvero: è di `polish-menus`.

18. **Visti dal coordinatore sulle foto delle squadre** (27 dicembre, 20:15). **Li fa `feature/last-app`**, insieme al punto 16 e alle cuciture, tranne quello che il ramo della sua squadra ha già corretto (si guarda lì prima):
    - Aspetto, «Su tutto il telefono», al 200%: accanto a «Imposta» le parole stanno in una colonna di 80 dp, sei righe col punto da solo sull'ultima. Il tasto va sotto, come nella casa (`HouseRow`).
    - Benvenuto, Scuro: nella scheda batteria e data hanno la lastra, nella Home che nasce da lei no. Causa: `sketchStands` (`home/HomeSketch.kt`) passa a `standing` la densità piccola del disegno, ma il suo `rememberTextMeasurer`
      ha quella della pagina, e `TextMeasurer.fit` (`widget/WidgetView.kt`) chiama `measure` senza dire la densità: ogni scritta viene quasi due volte più grande, si restringe fino a riempire tutto il suo posto, arriva sopra la
      striscia arancione, e la regola mette la lastra. Correzione: in `fit`, `measure(…, density = scope)`; chi lo chiama con la stessa densità non cambia. Con le scritte larghe come sono, la regola dà la stessa risposta in piccolo e
      in grande in 251 casi su 252 (provato fuori dal telefono con lo sfondo vero, a sette altezze della barra di stato). La nota di `pagine.md` lo dice già giusto.
    - Pagina «Ricerca», «Dentro le app di musica»: c'è «Bluetooth» (un servizio di Android senza icona): solo le app che si possono aprire. E la stessa frase di quattro righe sotto ogni app: una volta sola, sotto il titolo; sotto il
      nome solo quello che è suo («Non si lascia cercare», «Era accesa nella copia: riaccendila qui»).
    - Ricerca, appena detto di sì agli impegni: la giornata chiesta arriva in fondo a tutto (foto di 5d9400e). Quello che arriva mentre nessuno vede le righe deve andare al suo posto (`Groups.kt`).

Le **corse intere** si fanno una volta sola, sull'unione: il 27 dicembre alle 19:37 erano 86 i gruppi in fila per 20 macchine, quasi tutti ripetuti da un ramo all'altro. Una squadra
lancia i suoi gruppi e quelli che la sua modifica può rompere.

## Regole che valgono per tutti

- Un widget è un file di dati: «In riproduzione» e «Agenda» sono una parte nuova (`kind`) ciascuno, che si impagina da sé, più un widget
  già pronto ciascuno, nello stile degli altri nove (le regole in fondo a `docs/WIDGETS.md`).
- Il vetro solo dove serve; niente vetro su vetro; niente immagini grandi quanto lo schermo; niente lavoro quando la Home non si vede.
- Quello che suona, gli impegni, chi scrive: mai nel log, su disco, in una copia. Lo spazio privato chiuso non si vede da nessuna parte.
- Una fonte non permessa si dice con le parole e i modi della pagina Ricerca, non con un modo nuovo.

## In che ordine

Dal 27 dicembre alle 17:03 UTC lavorano tutte insieme (l'utente: «Attiva altri agenti con opus 5.5 Max»), ognuna sui suoi file; ognuna riletta
da chi non l'ha scritta, e guardata dal direttore artistico, prima di entrare in `main`. Il coordinatore scrive qui le decisioni.

| Ramo | Cosa porta | In `main` |
|---|---|---|
| `feature/finish-0.8` | le rifiniture, il colore della foto, i gruppi delle prove divisi | per primo |
| `feature/live-look` | Aspetto dal vivo | poi |
| `feature/welcome` | il benvenuto | poi |
| `feature/now-playing` | «In riproduzione», `Ask`, il giorno di «Oggi» nella pagina Widget | poi |
| `feature/dots` | i pallini; dopo l'unione, anche nella finestra della scheda Icone | poi |
| `feature/search-players` | la musica dentro le app, con `androidx.media` | poi |
| `feature/agenda` | gli impegni nella ricerca, con la scheda, e il permesso | poi |
| `feature/agenda-widget` | il widget «Agenda»; nasce da `feature/now-playing` e `feature/agenda` | poi |
| `feature/polish-search`, `feature/polish-apps`, `feature/polish-menus` | il secondo giro di rifiniture | per ultimi |
