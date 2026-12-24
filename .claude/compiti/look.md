# Compito: un aspetto pulito, di oggi

Sei lo sviluppatore di myGlass, e qui anche il suo designer. Leggi prima `.claude/compiti/comune.md` (regole comuni),
`CLAUDE.md` (tutto) e `.claude/agents/sviluppo.md`, poi `docs/THEMES.md`.

- Ramo: `feature/clean-look`, da `origin/main`. Lavori nel tuo worktree, solo su quel ramo.
- Il lavoro è in due parti, e il coordinatore ti dice quale fai. La prima gira insieme ad altri rami che cambiano la Home e
  Aspetto: per questo ha solo i file del vetro. La seconda viene quando quei rami sono in `main`.

## Perché

L'utente, il 24 dicembre, con la 0.3.0 sul telefono: "L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile e
adesso siamo al livello estetico dei primi iPhone, sa da vecchio". Ha ragione, e si vede nelle foto (`docs/screenshots/`,
e quelle della Preview): ogni pannello è un cuscino, con un rilievo largo, chiaro in alto e scuro in basso, un bordo
spesso e un'ombra pesante; lo stesso i pulsanti, il dock, il tasto "Cerca", le icone. È il vetro di quindici anni fa. Nei
temi `relief` è 0.75, `rim` 0.95, `shade` fino a 0.40. In una foto del suo telefono (tema Chiaro sopra una foto scura,
pagina Misure) i pannelli sono di un grigio lattiginoso e il tasto "Registra 10 secondi" è lucido e bombato: è proprio
questo che non vuole più.

Dove andare: il vetro dei telefoni di oggi è una **lastra sottile**. Il bordo è un filo di luce, più vivo dove la luce lo
prende e quasi niente dall'altra parte; il corpo è uniforme e lascia vedere lo sfondo sfocato e coi colori vivi; l'ombra è
larga e leggerissima, o non c'è; la lente piega lo sfondo solo sull'orlo. Niente contorni scuri, niente bombature, niente
riflessi lucidi sui pulsanti. Il resto è tipografia e spazio: poche misure, margini uguali, righe sottili.

Somiglianza di stile, disegni nostri: niente asset, nomi, icone o sfondi di Apple; "iOS" e "Liquid Glass" non compaiono
nell'app, nei file né nei commit.

## Parte 1: il vetro, i temi, i controlli

Tuoi: `assets/shaders/glass.agsl`; in `glass/` quello che porta i numeri allo shader (`Glass.kt`, `Cut.kt`, `Slots.kt`,
`Glazier.kt`, `Light.kt`, `Cover.kt`, `Squircle.kt`), non `Backdrop.kt`, `Lay.kt` né `Soften.kt` (li tocca il ramo della
memoria); `assets/themes/*.json` e `theme/`; `ui/Kit.kt`, `ui/Theme.kt`, `ui/Page.kt`, `ui/Fold.kt`, `ui/Glyphs.kt`;
`widget/WidgetView.kt`, `widget/Fill.kt` e `assets/widgets/*.json`; `tools/wallpapers/` e gli sfondi; `docs/THEMES.md`,
`docs/WIDGETS.md`; i test dei temi; `CLAUDE.md` (solo la voce del vetro e quella dei temi).
Non tuoi, adesso: `home/*`, `apps/*`, `ui/LookScreen.kt`, `ui/SearchScreen.kt`, `search/*`, `Settings.kt`.

1. **Il vetro** di ogni pannello, pulsante, dock, tasto "Cerca", scheda, menu: sottile come sopra, in tutti e nove i temi.
   Si cambia lo shader dove i numeri non bastano (un filo di luce di un pixel o due non è un `rim` largo fatto più
   stretto), e poi i numeri di ogni tema. Ogni tema resta sé stesso (Duna resta il più caldo, Laguna piega come
   l'acqua, Velluto il più smerigliato), ma nessuno è un cuscino. Il cursore "Rilievo" di Aspetto resta, e chi lo
   alza ritrova un rilievo: al centro, che è dove sta chi non l'ha mai toccato, c'è la lastra sottile.
2. **I controlli** (`ui/Kit.kt`): pulsanti a capsula, piatti, col colore dell'accento pieno solo per la scelta fatta e per
   l'azione principale; interruttori e cursori semplici; niente lucido, niente bombato. Una misura sola per l'altezza dei
   pulsanti, una per le righe.
3. **Chiaro e scuro** tutti e due curati: il vetro chiaro non deve diventare latte grigio sopra uno sfondo scuro, quello
   scuro non un buco nero. Rifai i conti di `clearOver` (`glass/Cover.kt`): un vetro più sottile copre meno, e scritte e
   accento devono leggersi lo stesso.
4. **I widget di myGlass** (`assets/widgets`): stessa curva dei pannelli, numeri e scritte con pochi pesi e poche misure,
   aria attorno. L'orologio grande della prima Home è la prima cosa che si vede: deve essere bello.
5. **Gli sfondi**: guardali uno per uno con gli occhi dell'utente. Dove un'ombra dura tra due bande sa di carta ritagliata,
   addolciscila (`tools/wallpapers/`, serve `skia-python`: se qui non si installa, dillo e lascia gli sfondi come sono).
   Cambiando uno sfondo guarda anche `system` e `Backdrop.lights` di quel tema.

## Parte 2: icone, Home, pagine

Tuoi in più: `apps/AppIcon.kt`, `apps/IconArt.kt`, `apps/CutOut.kt`; il disegno di icone, nomi, dock e tasto "Cerca" in
`home/`; l'aspetto (non cosa fanno) di `ui/LookScreen.kt`, `ui/SearchScreen.kt`, `search/Results.kt`, `widget/Gallery.kt`,
`home/TileMenu.kt`, `home/OpenFolder.kt`; `docs/screenshots/` e il README dove le mostra.

6. **Le icone**: tutte della stessa misura e della forma scelta, piene fino al bordo. Un'icona vecchia (non adattiva) non
   sta su una piastrella bianca con un disegno piccolo in mezzo: riempie la forma, col fondo preso dai suoi colori se non
   arriva ai bordi. Niente rilievo e niente ombra dura sotto un'icona: al più un'ombra larga e leggera. Le icone di vetro:
   la stessa lastra sottile, col disegno che si legge.
7. **La Home**: nomi piccoli e leggeri, che si leggono su ogni sfondo senza un'ombra pesante; dock una lastra sola, bassa,
   con le icone e basta; "Cerca" una capsula sottile; distanze uguali tra le cose, e dai bordi.
8. **Aspetto, Ricerca, Widget, i menu, la cartella aperta**: elenchi puliti. Righe con un filo tra l'una e l'altra,
   titoli a gradini (la pagina 30 sp, una sezione 22, un gruppo 16: un titoletto piccolo scritto sullo sfondo non si
   leggeva, e senza gradini la pagina non si scorre con l'occhio; `Type` in `ui/Theme.kt`), scelte in un controllo a
   segmenti o in capsule piatte; meno pannelli dentro pannelli. Le stesse cose negli stessi posti: cambia l'aspetto, non
   dove si tocca (i controlli della Preview cercano i testi sullo schermo: i testi restano).
9. Rifai le foto del README (`docs/screenshots/`) da quelle della Preview.

## Quello che non deve cambiare

- Le prestazioni: gli shader restano 8, compilati all'avvio (`Glazier`); quello che non cambia si calcola una volta
  (`Cut`), a ogni disegno passano posizione e luce (`Slots`). Il controllo `measures` della Preview deve restare `ok`, e
  `GlassCount` non deve crescere. Uno shader più semplice è benvenuto: dillo coi numeri.
- La leggibilità: `clearOver` e `Settings.readable` contano su `ink` e `accent` che staccano da `tint`. Guarda le foto
  con una foto dietro (`only: look`).
- I file dei temi fatti dagli utenti e i `settings.json` pubblicati si rileggono come prima (`BuiltInThemesTest`, i test di
  `settings/`); un campo nuovo di un tema ha un valore di partenza che dà la lastra sottile.

## Prove

- Build verde; test aggiornati dove i numeri cambiano.
- Preview di debug a mano sul tuo ramo: `only=themes`, `only=look`, `only=library`, poi tutta. **Guarda le foto con Read**,
  una per una, e accanto a quelle di prima (`ci/preview-main`, o una Preview di debug di `main` lanciata su un ramo di
  prova tuo): fai fogli prima/dopo con `python3 .claude/compiti/sheet.py` (Home chiara, Home scura, elenco app, ricerca,
  Aspetto, un menu, una cartella aperta, la pagina Misure), salvali nella scratchpad e scrivine i percorsi nel resoconto:
  il coordinatore li manda all'utente, che decide.
- Alla fine la Preview della release intera (Android 15): `checks.txt` tutto `ok`, `crash.txt` vuoto.
- Aggiorna `CLAUDE.md` e `docs/THEMES.md` (i numeri di partenza, cosa vuol dire ogni campo adesso).

## Come lavorare

Prima il vetro (shader, un tema chiaro e uno scuro), una Preview, guardi; poi gli altri temi; poi i controlli e i widget.
A ogni passo confronta con la foto di prima e chiediti: è più pulito, o solo diverso? Se dopo due giri una cosa non
migliora, lasciala com'era e dillo. Commit piccoli, uno per modifica logica.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse coi loro esiti; i fogli prima/dopo; cosa va
guardato sul telefono vero (la luce che segue il telefono, la fluidità: l'emulatore non le giudica).
