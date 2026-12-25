# Compito: icone e segni puliti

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
- «Mostra la cartella» col segno della cartella, e il distintivo di un'app da scaricare che è solo la freccia, li fa chi lavora
  alla ricerca, non questo ramo.
