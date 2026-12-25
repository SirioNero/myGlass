# Compito: icone e segni puliti

> **Dal coordinatore, 25 dicembre, 21:55 UTC, per chi corregge `feature/real-apps-fixes`.** Le sei correzioni di quel ramo sono già in
> `main` e nella 0.5.0, che è chiusa: quindi niente `git revert`, e niente da togliere «prima della 0.5.0». Da adesso quel ramo è il posto
> di **tutto quello che resta delle icone**, per la 0.6.0: la voce 9 di `look-6.md` e l'elenco in fondo a quel file («Le icone vere: cosa
> resta»), insieme a quello che ti dicono il direttore artistico e il revisore. Unisci prima `origin/main` nel ramo. Un commit per regola,
> che si toglie da solo; resta solo se sulle 285 icone vecchie vere ne migliora più di quante ne peggiora. File tuoi, prove e consegna
> sono scritti in `look-6.md`. Prendi il tempo che serve: qui non c'è un quarto d'ora.

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md`, `CLAUDE.md` (icone, forme, memoria delle immagini) e,
in `.claude/compiti/estetica.md`, il capitolo 2 e le voci E10, E11, E12, E18.

- Ramo `feature/clean-icons`, gemello `feature/clean-icons-try`, da `origin/feature/clean-pages` (ha già le icone piatte sopra
  un vetro, E12) o da `origin/main` se ci è già entrato. Alla fine si riunisce `origin/main`.
- L'utente: «L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile e adesso siamo al livello estetico dei primi
  iPhone, sa da vecchio»; «I vetri servono per mettere in rilievo qualcosa, dove serve». Il vetro è fatto. Restano le icone, che
  sono la cosa che si guarda di più: due fili di luce sul bordo, un'ombra pesante e una placca quasi bianca sotto le icone vecchie
  sono proprio il rilievo dei primi telefoni.
- Tuoi: `apps/IconArt.kt`, `apps/CutOut.kt`, `apps/Shade.kt`, di `apps/AppIcon.kt` l'ombra e il bordo, `apps/Apps.kt` solo la
  chiave delle immagini, `ui/Glyphs.kt`, l'immagine delle cartelle chiuse (`home/FolderIcon.kt`, solo la placca), i file dei temi
  (solo il campo della placca), i test, gli script, `docs/THEMES.md`, `CLAUDE.md`. I posti in cui un segno ha uno spessore scritto
  a mano: una riga ciascuno. Non tuoi: il vetro, i widget, la ricerca, la cornice dei widget, gli sfondi.

## Cosa fare

1. **E10, le icone a colori.** Un filo di luce solo, sottile; l'ombra larga e appena visibile; la placca delle icone vecchie nel
   colore del tema e non più bianca fissa, con un campo facoltativo nel file del tema. I numeri di E10 sono di partenza: valgono
   quelli che il direttore artistico ha fissato all'inizio di questo lavoro, guardando le foto col vetro nuovo.
2. **E11, le icone di vetro.** Due livelli puliti invece di cinque grigi, e il disegno più piccolo nella sua tessera.
3. **E18, i segni.** Un tratto solo in tutta l'app, in dp; Cestino, X, Aspetto e Widget che si capiscono anche piccoli;
   «Ridimensiona» e «Separa» col segno loro.
4. **Le azioni nei menu.** L'icona di un'azione di un'app è una tessera bianca nei menu scuri (`home/TileMenu.kt`): prende la
   placca del tema, o niente dietro se si legge da sola.
5. **I distintivi** delle scorciatoie seguono: stessa placca, stesso bordo, leggibili a 1/3 dell'icona.

## Regole

- Le immagini si disegnano una volta: la placca entra nel nome con cui un'icona è tenuta, e nelle immagini delle cartelle.
  `ofOtherLooks`, `ofOtherSides`, `ofOtherShapes` leggono quel nome: i loro test restano verdi e ne hanno uno in più.
- Un'icona non costa più di oggi: niente livelli, niente sfocature dal vivo, nessuno shader in più. `measures`, `shape-panes`,
  `folder-moves`, `memory` e `memory-long` uguali o meglio.
- Il marchio di un'app non si tocca: un'icona adattiva resta coi suoi colori. Niente disegni che ricordino quelli di Apple.
- Contrasto: il disegno di un'icona vecchia sulla sua placca almeno come oggi; i segni da 3:1 in su.

## Prove

Foto prima e dopo, stessa Home: Chiaro, Scuro, Carta, Monokai, Velluto; con le icone a colori e di vetro; una Chiara sopra una
foto scura, che è il telefono dell'utente; elenco delle app, cartella chiusa e aperta, menu di un'app con le sue azioni, dock,
una scorciatoia. Nell'emulatore le icone vecchie sono poche: quale sia lo dice la tua nota; se non ce n'è nessuna, una prova sul
disegno (`IconArt`) con un'icona vecchia fatta apposta.

## Deciso dal coordinatore (25 dicembre 2026)

Per chi rilegge e per chi corregge: queste due cose non sono più da discutere.

- **La placca di Scuro è `#3D4959`**, non `#333D4B`. Il pannello di una cartella aperta ha quasi lo stesso colore della prima, e
  delle icone vecchie lì restava solo il filo (`fogli/scelta-placca-scuro.png`, quella di mezzo). `dark.json`, `docs/THEMES.md` e
  la prova dei temi di serie con lei.
- **Le icone di vetro disegnate nel colore del testo vanno con la Home girata** (voce 10): `feature/clean-icons-turned` si unisce
  in `feature/clean-icons`. Su una Home girata tutto quello che è vetro è un velo solo, e tessere bianche accanto a un dock scuro
  sarebbero di nuovo la cosa più chiara dello schermo. Quelle nell'accento o a più colori restano sul vetro del tema. Le foto
  (Preview 51806302941, `turned-*` e `shape-widget-paper-dark.png`) il coordinatore le ha viste: vanno bene così. Lì «Oggi» è
  nudo accanto a una Batteria sul velo perché lo script scrive quella Batteria col vetro voluto dal suo file: non è un difetto.
- «Mostra la cartella» col segno di una cartella di file, e il distintivo di un'app da scaricare che è solo la freccia, li fa chi
  lavora alla ricerca, non questo ramo.

### Le correzioni (17:50 UTC, dopo il revisore e il direttore artistico)

La 0.5.0 aspetta questo ramo: prima quello che si vede sul telefono dell'utente, e niente che non sia in questo elenco.

- **Adesso**, in quest'ordine: R1 (con la regola provata dal revisore: il cerchio pieno al 98%, se no niente tessera), R2, A1 con R4,
  R3, A2, A5, A7, e per R5 solo la riga accanto al tetto `USED`.
- **La placca sulla Home girata**: `TURNED` 0,28 (il numero del direttore artistico; R4 diceva tra 0,28 e 0,30). Una prova in più: la
  placca girata dei quattro temi chiari ha una luce diversa da quella che le lasciava solo il filo.
- **Quando un disegno passa sull'altra placca** (R3): `APART` 2,0. Un rosso #C62828, un blu #1565C0, un verde #2E7D32 e un grigio
  #616161 stanno tra 1,5 e 1,8 a 1 da tutte e due le placche scure, e tra 5 e 6 dalla bianca: vanno su quella. Quelli più chiari
  (#E53935, #1E88E5, #43A047) restano su quella scura. In `PlatesTest` coi loro colori. Le otto icone dell'emulatore restano sulla
  placca scura, in Scuro e sulla Home girata: se con 2,0 una cade (l'orologio è al limite) si scende di un decimo per volta finché
  ci stanno tutte, e si scrive il numero trovato e perché.
- **Dopo la 0.5.0**, non adesso: A3 (i segni che crescono coi caratteri: tocca gli stessi posti di `feature/clean-edit`), A4 (la
  mediana sulle icone vecchie di vetro), A6 (Galleria di vetro). Stanno in `estetica.md`, "Dopo la 0.5.0".
- L'unione con `main`: se quando finisci `feature/clean-pages` non è ancora in `main`, unisci la sua testa. Le corse intere una
  volta sola, sull'ultimo commit.

**Dal coordinatore, 19:25 UTC.** Le due correzioni nate dalle icone vere (9d34c381, 431ad053) sono rilette, buone, e già in
`feature/clean-edit-next` (d068526c), unite a mano con quella dei disegni oltre il 70%: `cutOut` conta i dettagli prima di togliere le
briciole, e i test sono verdi. La corsa intera della release su `feature/clean-icons-try` (51835261574) l'ha fermata il coordinatore:
era un doppione, le corse intere si fanno una volta sola su `feature/clean-edit-next`, e le venti macchine servono alla 0.5.0. Non va
rilanciata. Basta la prova con le app vere (`try/clean-icons-apps`): quella finita, il lavoro è finito e si consegna.

**Per chi lavora alle icone vere (`feature/real-apps-fixes`), dal coordinatore, 19:40 UTC.** Le prime due correzioni (13401c39, le icone
alla densità giusta; 217b22bc, il widget che si abbassa fino a una cella) sono rilette e già in `feature/clean-edit-next` (358afff8):
sono nella 0.5.0, e lì restano. Il resto (119bbdc3 e quello che viene dopo: W1, W10 e W9, W8) non ferma la versione: ci entra solo se è
riletto e unito prima delle corse finali, verso le 20:00 UTC; se no è per la versione dopo, e si finisce con calma. Perché si possa
unire, chi corregge unisce lui `origin/feature/clean-edit-next` nel suo ramo: `cutOut` lì è cambiata (9d34c381 e d068526c). Quanto si
stacca si conta prima di togliere le briciole (`apart`), e su quel conto va deciso anche `nearlyAll`: contando dopo, un gioco a
quadretti esce rovesciato, e lo dice la prova `where the threads between its squares close, the ground of a game is still told from
them`. Poi si rifà il conto sulle 285 icone.
