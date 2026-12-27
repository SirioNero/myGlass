# Verso la 0.8.0 (piano, dal 27 dicembre 2026)

## Cosa ha chiesto l'utente

- Il 26 dicembre, sulle «5 cose» del direttore artistico (in fondo a `design-0.7.md`): «Procedi con la 1 e la 5, il resto poi,
  continua!». La 1 e la 5 sono nella 0.7.0. Il resto: **2** i widget di myGlass per agenda e musica, **3** un benvenuto alla prima
  apertura, **4** le pagine di Aspetto con anteprime vive e meno parole.
- Il 24 dicembre, «Sì a tutto»: l'accesso alle notifiche anche per **i pallini sulle icone** (`dots.md`); la libreria
  `androidx.media` per **cercare nelle app di musica** (`search-apps.md`, parte 4).
- Il 27 dicembre: «poi parti con la 0.8. Che ci sia sempre un occhio artistico».

## I pezzi

| Pezzo | Cosa porta | Permessi | Dove tocca |
|---|---|---|---|
| Benvenuto | la prima apertura non è una pagina di impostazioni: tre temi grandi da toccare, «Usa myGlass come Home», e la Home | nessuno | `ui/FirstHome.kt`, `ui/LookScreen.kt`, `MainActivity.kt` |
| Aspetto dal vivo | ogni scelta si vede mentre la si fa; al più una riga di parole | nessuno | `ui/LookScreen.kt` e le sue schede, i testi |
| «In riproduzione» | la copertina, il brano, l'artista, i tasti; un tocco apre l'app che suona | l'accesso alle notifiche che c'è già: Android fa vedere cosa suona solo a chi ce l'ha (`MediaSessionManager`) | `now-playing.md`: `widget/`, `playing/`, `docs/WIDGETS.md` |
| Agenda | i prossimi impegni, con l'ora e il colore del loro calendario | **il calendario (`READ_CALENDAR`): da chiedere all'utente**, facoltativo e chiesto solo mettendo il widget | `widget/`, un file nuovo che legge il calendario |
| Pallini | sull'icona di un'app con notifiche; spenti di partenza | l'accesso alle notifiche che c'è già | `dots.md` |
| Musica nella ricerca | brani e album dentro le app di musica, con un tocco | nessuno (`androidx.media` ha già il sì) | `search-apps.md`, parte 4 |
| Rifiniture | `estetica.md`, sezioni 9 e 10, e quello che il direttore artistico rimanda dalla 0.7.0 | nessuno | |

## Rimandato dalla 0.7.0 (direttore artistico, 27 dicembre 2026)

- Una raccolta con un'app sola va in «Altre»: `gather` in `apps/Gatherings.kt`, con un caso in `GatheringsTest`.
- Una raccolta aperta sta sopra un elenco solo scurito: la stessa lastra smerigliata del menu (`drawFrost` in `home/TileMenu.kt`) anche
  sotto `home/OpenCollection.kt`.
- `search_engine_detail`: «L'indirizzo dei risultati del tuo motore, con %s al posto delle parole.» / «The address of your engine's
  results, with %s in place of the words.»
- Le placche oliva e marroni nei temi scuri più scure e meno sature: si provano sulle icone vere (`apps…`).
- Da guardare sul telefono: i movimenti a 120 Hz, una raccolta con decine di app, la A–Z col dito, le barre di luci e volume, l'oro delle
  luci al sole, lo spazio privato col blocco vero, le placche delle sue app, la riga del web con Vanadium, la freccia della mappa.

## Regole che valgono per tutti

- Un widget è un file di dati: «In riproduzione» e «Agenda» sono parti nuove (`kind`) che ogni widget può usare, più un widget già
  pronto ciascuno, nello stile degli altri nove (le regole in fondo a `docs/WIDGETS.md`).
- Il vetro solo dove serve; niente vetro su vetro; niente immagini grandi quanto lo schermo; niente lavoro quando la Home non si vede.
- Quello che suona, gli impegni, chi scrive: mai nel log, su disco, in una copia. Lo spazio privato chiuso non si vede da nessuna parte.
- Una fonte non permessa si dice con le parole e i modi della pagina Ricerca, non con un modo nuovo.

## In che ordine

Prima il disegno (`design-0.8.md`, direttore artistico), poi due squadre che non toccano gli stessi file, poi le altre due; ognuna riletta
da chi non l'ha scritta, e guardata dal direttore artistico, prima di entrare in `main`. Il coordinatore scrive qui le decisioni.
