# Look 3: gli ultimi vetri di troppo, e la Home chiara sopra una foto scura

Ramo `feature/clean-pages`, da `origin/feature/look-and-memory` (gemello per la seconda Preview: `feature/clean-pages-try`).
Prima di toccare il codice: `comune.md`, `estetica.md` capitoli 1, 2, 3 e le voci nominate qui, e la regola dell'utente:
**«I vetri servono per mettere in rilievo qualcosa, dove serve.. no che ogni riquadro deve avere un vetro»**. Vuole la
pulizia dell'iPhone, con lo stile di myGlass.

Il giro prima (`feature/clean-look`) è riuscito: due vetri sulla Home, pagine senza schede. Restano questi, in quest'ordine.
Ognuno è un commit suo, o pochi, con la Build verde.

## A. Quello che sta sulla Home prende la tinta della Home (il telefono dell'utente: tema Chiaro, foto scura)

Oggi, con un tema chiaro sopra una foto scura, i nomi delle app e i widget sono scritti in bianco e la lastra che serve a un
widget è un velo del colore del testo del tema (`Stand.inked`, `inked()` in `glass/Cover.kt`). Il dock, «Cerca», le cartelle e
il campo sopra l'elenco sono invece fogli quasi bianchi: la cosa più accesa dello schermo, e un altro stile accanto al velo.
Foto: `/tmp/claude-0/s/152947695241/scratchpad/look2/fogli-finali/05-…png`, `06-…png` (prima e seconda), `07-…png`.

La regola: **quello che sta appoggiato sulla Home ha l'inchiostro della Home; quello che la copre ha quello del tema.**

- «Girata» è una Home in cui i nomi delle app (`Theme.onWallpaper`) sono dell'altra parte rispetto a `Theme.ink`. Si sa quando
  cambiano tema o sfondo, mai a ogni fotogramma. Vale nei due versi: tema chiaro su foto scura, tema scuro su foto chiara.
- Su una Home girata sono un velo (tinta `ink` del tema, copertura la minore che basta a quello che ci sta scritto, come per i
  widget) con scritte e segni in `onWallpaper`: il dock (coi nomi, se ci sono), «Cerca» coi pallini delle pagine, i tasti
  quieti della barra di «Modifica Home», la cartella chiusa piccola e grande, la cartella aperta (è lo stesso vetro che si
  apre: a metà strada non deve cambiare colore), il campo e il tasto accanto sopra l'elenco delle app, i riquadri dei
  risultati della ricerca. Un velo solo per tutti: stessa tinta, stessa copertura, così la Home è una cosa sola.
- Restano com'è il tema: menu, domande e schede che galleggiano sopra l'ombra, e le pagine. «Fine» resta pieno d'accento.
- Le icone di vetro (Carta, Monokai…) restano come sono, sulla Home e nel dock: hanno già il loro disco chiaro coi segni scuri.
- Dove la Home non è girata non cambia niente, nemmeno un pixel: lo dicono le foto dei nove temi.
- La copertura del dock è una scelta da guardare: 45% è il minimo di oggi per i widget. Senza nomi il dock non ha niente da
  leggere: prova anche meno, e scegli quello che sembra vetro e non una macchia. Il direttore artistico giudica le foto.
- Il conto di `measures` non cambia: 0 Home rifatte, 0 shader nuovi.
- Prove: test puri su quando è girata e su quanto copre (tutti i temi, le foto di `CoverTest`); foto nella Preview di debug,
  gruppo `look`: Chiaro e Carta sopra la foto, com'è e scurita, con una cartella sulla Home e aperta, l'elenco delle app, un
  risultato della ricerca, la modifica; Scuro sopra una foto chiara.

## B. Le miniature dei temi dicono la Home com'è (V12)

Sono la prima cosa di Aspetto e promettono dieci vetri dove la Home ne ha due (`ui/LookScreen.kt`, la lastra dell'orologio per
prima). L'orologio è nudo dove su quello sfondo si legge, nella tinta che lì si legge; le icone sono tessere piatte dove il
tema ha le icone a colori, di vetro dove le ha di vetro; il dock e la capsula sono i soli vetri. Se la foto dell'utente è
dietro a tutti i temi, la miniatura segue la regola A.

## C. La pagina Widget sul piano (V8)

Come scritto in `estetica.md`, V8. È l'ultimo posto dove ogni riquadro ha ancora la sua cornice: da otto o nove lastre a
quelle dei soli widget che ce l'hanno davvero. Linguette e «Crea il tuo» piatte, l'accento solo su «Nuovo widget». Lo script
riconosce la pagina dai suoi testi: se ne cambia uno, si cambia anche `.github/preview-release.py` e `.github/preview.sh`.

## D. L'editor dei widget (V10)

Come scritto in `estetica.md`, V10: da sei vetri a due. La misura a numeri la toglie `feature/resize`: qui non si tocca, e i
due rami si incontreranno in `widget/Editor.kt`. Tieni le modifiche raccolte.

## E. Dentro un vetro niente è un vetro (E12)

Come scritto in `estetica.md`, E12, coi temi dalle icone di vetro: dock, cartella aperta, cartella grande, risultati. Attento
alla regola A: su un velo i segni scuri di Carta non si leggerebbero. Lì l'icona tiene il suo disco chiaro.

## F. Il piano delle pagine nei temi scuri

In Scuro il piano è `#394352`, grigio-blu slavato, accanto a una Home quasi nera (`12-aspetto-scuro-prima-dopo.png`,
`13-…png`); in Monokai è un grigio oliva (`16-…png`). Una pagina di notte è quasi nera. È un dato, come dice `estetica.md`
(cap. 6, punto 5): un campo facoltativo del tema per il colore del piano (`docs/THEMES.md`, chi non lo dice tiene quello di
oggi), scritto nei temi scuri di serie. Punto di partenza: Scuro `#12161C`, Monokai `#1B1C17`, gli altri dalla loro notte; Ambra
è già nera. I comandi piatti (`ink` al 9%) devono staccarsi dal piano almeno 1,15:1, il testo almeno 7:1 (`BuiltInThemesTest`).
Le barre di sistema seguono il piano. I temi chiari non cambiano.

## G. Solo se A–F sono finite e verdi

- «Regola» coi caratteri al 200% e lo schermo ingrandito: il tasto «Togli le modifiche» è tagliato.
- E3 con E20: una scelta fatta è neutra, l'accento pieno resta per l'azione e per quello che è acceso.
- V7: «Altro» in fondo ad Aspetto, righe di una lista sola.

## Non qui

I risultati della ricerca come schermata (`feature/focus`), la cornice della misura e la Home in modifica (`feature/resize`; il
meno piatto e il filo attorno ai widget nudi, V9, vengono dopo di lui), gli sfondi (E14), le placche delle icone (E10, E11).

## Consegna

- Build verde; Preview di debug intera; Preview della release: `look`, `folders`, `folders-seen`, `search`, `guests`, `start`,
  `home`, `shape-seen`, `shape-pages`, `pins-seen`, `memory`, `memory-long`, poi tutta intera una volta, alla fine.
- Fogli prima e dopo (`.claude/compiti/sheet.py`), due foto per foglio, in
  `/tmp/claude-0/s/152947695241/scratchpad/look3/fogli/`: la Home di Chiaro sulla foto, quella di Carta, la cartella aperta lì,
  Aspetto chiaro e scuro, la pagina Widget, l'editor, il dock di Monokai.
- Quanti vetri ha ogni schermata, prima e dopo. Cosa non è stato fatto, e perché.
- `CLAUDE.md`, `docs/THEMES.md`, `docs/WIDGETS.md` aggiornati dove cambia quello che dicono.
