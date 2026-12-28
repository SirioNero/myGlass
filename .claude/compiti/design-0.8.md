# Disegno della 0.8.0 (direttore artistico, 27 dicembre 2026)

Per chi scrive il codice. Guardate le foto della Preview di 8f415f6 e il codice di `main` a 10992b85.
I bozzetti stanno sul ramo `design/0.8` (`git fetch --no-tags origin design/0.8 && git show FETCH_HEAD:1-benvenuto.png > …`), 1080×2400,
2,625 px per dp: lo sfondo, il vetro (lo shader di `glass.agsl`, rifatto uguale) e le icone sono quelli veri dell'emulatore. Inventati: la
canzone, la copertina (è il nostro sfondo Velluto), gli impegni e l'icona del lettore, perché lì non c'è un'app di musica. Quello che è solo
ricordato, e va provato prima di scriverci sopra, dice **da provare**.

**Decisioni del coordinatore** (27 dicembre): «In riproduzione» è una parte sola che si impagina da sé (pezzo 3), e `now-playing.md` lo dice
adesso anche lui. «Il colore della foto» (idea 1 del pezzo 7) entra nella 0.8.0 come scelta in più, chi non la tocca resta com'è; le altre
due idee no, per ora. L'Agenda si fa: l'utente ha detto sì al calendario, e vuole gli
impegni anche nella ricerca (pezzo 8). I disegni li ha visti l'utente il 27 dicembre alle
16:50 UTC: quello che ne dice si scrive in `release-0.8.md`, e vale più di questo.

## 0. Regole comuni

- **Le misure sono in dp** su uno schermo largo 411. Riquadri della Home 4×6: 4×2 è 361×215, 2×2 è 174×215, 4×1 è 361×101. Con
  la lastra sotto le parti stanno 16 dp più dentro (`Base.inset`): restano 329×183, 142×183, 329×69.
- **Niente misure di caratteri nuove** nelle pagine: `Type` com'è. Nei due widget nuovi le scritte sono in dp, tre sole: 12 l'etichetta (600,
  maiuscola), 16 un titolo (600), 13,5 il resto (500). Crescono con le lettere del telefono fino a 1,3 volte, come i nomi delle app
  (`nameScale`): meno righe, mai lettere più piccole.
- **Il colore viene da cose vere:** la copertina, il calendario di un impegno. L'accento è della sola cosa da fare e di ciò che è acceso.
- **Shader: restano 8.** Un widget nuovo ha al più la sua lastra, quella che arriva da sola (`auto`); un pallino non ne ha.
- **Una fonte non permessa** si dice con le parole della pagina Ricerca: «Android non lo permette ancora: …» e, dopo un no,
  `search_stuck`. Mai una terza maniera.
- **Titoli, artisti, impegni, nomi:** mai nel log, su disco, in una copia. Nelle foto della Preview sono inventati.

## 1. Il benvenuto (`1-benvenuto.png`)

**L'idea.** Tre Home vere, la tua, vestite in tre modi. Una sta in mezzo, grande; le altre due spuntano ai lati. Si sfoglia o si
tocca: cambia tutta la pagina. Sotto, un tasto solo. Di parole, una riga.

**Quando.** Al posto di Aspetto finché `Settings.welcome` è vero (`HomeState.over`: `Screen.Welcome` dove oggi c'è `Screen.Look`). Chi
aggiorna ha già `ready`, e `begun` non fa niente: non lo vede mai. Nemmeno chi rimette una copia (`Backup.over` lascia `welcome` com'è).

**Dall'alto** (schermo 411×914, barre 52 e 24; tutto al centro, unica pagina così: è una porta, non una lista)

| Cosa | Misure |
|---|---|
| Fondo | il piano del tema scelto (`Plane`), come ogni pagina. Nessuna X, nessun titolo a sinistra |
| «myGlass» | `Title` 30 Bold, 26 dp sotto la barra di stato |
| La riga | `Body` 16, `soft`, 4 dp sotto |
| La scheda in mezzo | 24 dp sotto la riga. Alta quello che resta, qui 560; larga quanto vuole la forma dello schermo, 252; mai oltre 0,66 della larghezza. Angoli `0,105 × larghezza` (come `HomeSketch`), filo di 1 dp `ink` 18%, nessuna ombra |
| Le due ai lati | la stessa Home al 92%, centrate in altezza, a 16 dp: se ne vede circa 63 dp per lato. Non sono sbiadite |
| Il nome del tema | 14 dp sotto la scheda, `Head` 16 SemiBold, solo quello in mezzo |
| Il tasto | 18 dp sotto, `PillButton(main = true)`, largo quanto la scheda, alto 40 |
| «Non ora» | 12 dp sotto, `PillButton` quieto, largo quanto la parola. Poi 24 dp e la barra |

**Le tre Home.**
- Sono **Chiaro, Scuro e Laguna**: una chiara, una scura, una con le icone di vetro. Le altre sei stanno in Aspetto.
- In mezzo, all'inizio, c'è quella della modalità del telefono, e ha un vicino per lato: telefono chiaro, Laguna · **Chiaro** · Scuro;
  telefono scuro, Chiaro · **Scuro** · Laguna. Per questo `begun` scrive `theme = "light"` se il telefono è in modalità chiara: oggi parte
  sempre Scuro, e la prima cosa che si legge è «Tema scuro, telefono in modalità chiara».
- Ogni scheda è `HomeSketch` con la prima Home già fatta da `firstHome`: le app, l'ora, la batteria e il giorno di quel telefono, col
  vetro di quel tema (`LocalTheme` di quel tema attorno, `stands` da `standing` come fa `ThemeCard`). Due cose cambiano dove il disegno
  è largo almeno 160 dp (così anche coi caratteri al 200% e su uno schermo di 360): i nomi e «Cerca» sono scritti (`Type.Label` alla scala del disegno) e non tratti, e le icone si chiedono a 40 dp
  (`PICTURE` è 30, per disegni più piccoli).
- Memoria: tre sfondi da 660×1470, 3,9 MB l'uno, 11,6 in tutto, liberati con la pagina; uno schermo intero ne prende 10,4.
  Se `gfx.txt` sale troppo si leggono a metà misura per i due lati. Il vetro delle schede ha la luce ferma: sfogliando si sposta un
  livello, niente si ricompone e nessun disegno si rifà.

**Scegliere.** Un `HorizontalPager` con la pagina larga 252 e 16 tra due. Il tema cambia quando la pagina si posa, non sotto il dito;
un tocco su una ai lati la porta in mezzo. Il piano, il tasto e le barre di Android cambiano colore con la dissolvenza di Aspetto
(220 ms). I colori del telefono non si toccano (`HoldColours`, come in Aspetto).

**Cosa succede**

| Caso | Cosa si vede |
|---|---|
| Tocca «Usa myGlass come Home» | la domanda di Android (`Phone.askHome`) |
| Dice sì | la Home, col tema scelto; `welcomed()` |
| Dice no, o sceglie un'altra | si torna qui, uguale. Nessun rimprovero, nessuna riga in più |
| Android non mostra la domanda (ha già avuto due no) | se la risposta arriva entro 300 ms ed è no, si apre `Settings.ACTION_HOME_SETTINGS`. **Da provare** |
| «Non ora» | la Home di myGlass, aperta come un'app; `welcomed()`. Il passo resta in Aspetto, «Su tutto il telefono», già aperto |
| myGlass è già la Home | il tasto dice «Comincia» e porta alla Home; «Non ora» non c'è, e il suo posto resta vuoto |
| Tasto Home | come oggi: `welcomed()` in `onNewIntent` |
| Ha una copia da un altro telefono | «Non ora», poi Aspetto → «Tutto in un file», come oggi. Qui non si dice: sarebbe una terza strada |
| Indietro | se è già la Home, come «Comincia»; se no fa quello che fa Android (lascia l'app), e il benvenuto c'è ancora la volta dopo |

**Lo sfondo del telefono non sta qui.** Vuole una pagina di Android, a tutto schermo, con altre due scelte dentro: messa al primo minuto
è la cosa più brutta che uno vedrebbe. Resta il secondo passo di «Su tutto il telefono», che si apre da solo finché c'è da fare.

**Se ne va così:** la scheda in mezzo cresce fino a essere lo schermo (dal suo posto a tutto, gli angoli da 26 dp a 0) con
`Motion.Settle`; titolo, vicine e tasti sbiadiscono nel primo terzo; dall'85% della strada compare la Home vera, che è uguale e sta già
sotto. È un nodo solo che si muove mentre si disegna. Se nell'emulatore si vede uno scatto si tiene `fades`, com'è adesso.

**Caratteri al 200%, schermo basso.** Titolo e riga vanno a capo; la scheda si stringe, mai sotto 300 dp di altezza; se non basta la
pagina scorre e i due tasti restano fermi in basso, con la sfumatura di 24 dp sopra. Dove «Usa myGlass come Home» non ci sta
(`pillWide`) il tasto dice «Usa come Home». Su 360×640 la scheda è 175×312.

**TalkBack.** Titolo (intestazione), riga, le tre schede («Chiaro, scelto, 1 di 3», `Role.RadioButton`), i tasti. Dentro una scheda non si
legge niente. Le due ai lati si raggiungono e si scelgono senza sfogliare.

**Testi**

| Italiano | Inglese |
|---|---|
| Scegli un tema. Lo cambi quando vuoi. | Choose a theme. Change it whenever you like. |
| Usa myGlass come Home · Usa come Home | Use myGlass as Home · Use as Home |
| Comincia · Non ora | Start · Not now |

**File.** `ui/WelcomeScreen.kt` nuovo; `home/HomeSketch.kt` (nomi scritti, misura delle icone, tema di chi la chiede); `home/HomeState.kt`
(`Screen.Welcome`, `word`, `over`); `MainActivity.kt` (`Over`); `Settings.begun`; `ui/Motion.kt` se serve una durata. Prove: `first-run` guarda
il benvenuto e non Aspetto; `first-run-look`, `-home`, `-home-second`, `-home-restart` restano, col passo in più.

## 2. Aspetto dal vivo

**La regola.** Una scelta si fa guardando, non leggendo: sopra ogni scelta c'è una finestra (`Window`) dove si vede com'è adesso, e sotto
al più **una riga** di `Small` 13,5. La riga dice solo quello che la finestra non può mostrare. Le righe qui sotto sono misurate con
l'Inter vero e ci stanno: 252 dp accanto a «Imposta», 299 accanto a un interruttore, 363 da sole. Al 200% vanno a capo, come oggi.
Nessuna immagine nuova: una finestra mostra il pezzo dello sfondo che è già in memoria, e le icone sono quelle già disegnate.

| Scheda | Cosa si vede mentre si sceglie | Riga che resta (italiano / inglese) |
|---|---|---|
| I temi | com'è: le schede, e tutta la pagina che cambia | nessuna |
| Segui il telefono | acceso: sotto compare `Segments` «Di giorno · Di notte» / «By day · By night». Vedi sotto | «Un tema di giorno e uno di notte» / «One theme by day, one by night» |
| Su tutto il telefono | la riga «Colori di sistema» ha tre dischi di 16 dp, 4 tra loro, coi colori che il telefono ha adesso (`Phone.palette`: `system_accent1/2/3_500`). Cambiano da soli quando Android li prende | quelle dei passi, più sotto |
| Sfondo | com'è: il telefono piccolo con lo sfondo di adesso | nessuna. «Con tutti i temi» sta da sé |
| Sfondo, «Regola» | com'è: è già a tutto schermo | «Trascina per spostare, due dita per ingrandire.» / «Drag to move, two fingers to enlarge.» Se ne va al primo tocco |
| Icone | la finestra passa da 80 a 104 dp, sempre alta uguale: cinque icone da 48, **coi nomi sotto quando sono accesi**, e coi pallini su due quando sono accesi (pezzo 5) | «Di vetro sono rotonde.» / «Glass ones are round.», solo con Goccia ed Esagono di vetro |
| Elenco delle app | l'interruttore diventa due telefoni disegnati, 96×128, da toccare: «Griglia» e «Raccolte» / «Grid», «Collections» | nessuna |
| Griglia | com'è: la Home piccola cambia a ogni tocco | «Con la griglia di prima torna tutto dov’era.» / «The grid of before puts everything back.», solo quando qualcosa si è spostato |
| Colore in evidenza | una finestra di 80 dp sullo sfondo: l'anello della batteria e il giorno, col colore scelto, come starebbero sulla Home (dentro `OnHome`) | nessuna |
| Vetro | al posto della lastra vuota **un pezzo di Home vero**, finestra di 128 dp: «Cerca» e, 10 sotto, un dock alto 72 con quattro icone dell'utente da 48. I tre cursori lo cambiano sotto il dito, come oggi | «I riflessi si muovono quando giri il telefono.» resta (la finestra non lo mostra a chi tiene fermo il telefono) |

**Di giorno, di notte.** Oggi il tema della notte si può scegliere solo di notte. Con `Segments` si tocca «Di notte» e la pagina intera si
veste di quel tema: chi sceglie vede quello che avrà. È uno stato della pagina e non un'impostazione (`HomeState.half: Boolean?`, letto dove
si chiede `themeId(dark)`), e chiudendo Aspetto torna la metà che è vera adesso. I due temi scelti hanno accanto al nome, nella riga delle
schede, un sole e una luna di 14 dp (due segni nostri, linea 1,8). Il tasto «Modalità chiara o scura» lì
se ne va; resta tra i passi di «Su tutto il telefono», quando serve.

**Raccolte o griglia.** Due disegni su un `Canvas`, coi colori del tema e senza parole dentro: «Griglia» è 4×5 quadratini da 14; «Raccolte» è 2×3
lastre da 34 con quattro quadratini l'una. Angoli 14, filo di 1 dp `ink` 18%; quello scelto ha il filo di 2,5 dp dell'accento, come i temi. Il
nome sotto, 16. TalkBack legge per «Raccolte»: «Le più usate e le nuove in alto, poi le altre per tipo.» (la frase di oggi, accorciata).

**I passi di «Su tutto il telefono»** (le chiavi sono quelle di oggi)

| Chiave | Italiano | Inglese |
|---|---|---|
| `be_home_detail` | Il tasto Home apre myGlass. | The Home button opens myGlass. |
| `be_wallpaper_detail` | Scegli “Home e blocco schermo”. | Choose “Home and lock screen”. |
| `wallpaper_lock` | Solo sul blocco schermo. | On the lock screen only. |
| `colours_almost_stock` | In uso, quasi quelli di serie. | In use, almost the stock ones. |
| `colours_arriving` | Arrivano quando blocchi lo schermo. | They come when you lock the screen. |
| `colours_unsure` | Non arrivano? Sceglili in Sfondo e stile. | Not there? Try Wallpaper & style. |
| `colours_other` | In Sfondo e stile c’è un altro colore. | Wallpaper & style has another colour. |
| `colours_from_lock` | Vengono dal blocco schermo. | They come from the lock screen. |
| `colours_grey` | Un tema grigio usa il blu di Android. | A grey theme uses Android’s blue. |
| `colours_faint_detail` | In Sfondo e stile prova “Vivace”. | In Wallpaper & style try “Vibrant”. |

**Le altre righe**

| Chiave | Italiano | Inglese |
|---|---|---|
| `icon_size_dock` | Più grandi non stanno nel dock. | Larger ones don’t fit in the dock. |
| `icon_size_most` | Con questa griglia, di più non si può. | With this grid they can’t be larger. |
| `pages_hint` | Tieni premuta una pagina e trascinala per spostarla. | Hold a page and drag it to move it. |
| `darken_detail_lock` | Sul blocco schermo resta nitido e chiaro. | On the lock screen it stays sharp and bright. |
| `search_options_detail` | App, chat, persone, musica, file, web | Apps, chats, people, music, files, the web |
| `backup_detail` | Home, temi, widget, foto e scelte in un file solo | Home, themes, widgets, photos and choices in one file |
| `exchange_detail` | Un tema è un piccolo file di testo | A theme is a small text file |
| `measures_detail` | Quanto è fluido, in numeri | How smooth it is, in numbers |
| `licenses_detail` | myGlass è software libero | myGlass is free software |

**Si tolgono:** `whole_phone_detail`, `mode_detail` (il titolo e i due tasti bastano), `every_theme_detail`, `darken_detail`,
`collections_detail` (resta detto da TalkBack). **Restano lunghe apposta:** le frasi di una copia che non si legge o che perde qualcosa
(`backup_missing`, `backup_pins…`, `backup_replaces`) e quelle di una pagina che si toglie: lì uno decide, e deve sapere tutto.

**File.** `ui/LookScreen.kt`, `ui/GridCard.kt`, `ui/PagesCard.kt`, `ui/WallpaperEditor.kt`, `ui/BackupCard.kt`, `home/HomeState.kt`, `MainActivity.kt`,
i due `strings.xml`. Prove che cercano quelle parole: `look`, `adjust`, `backup`; da guardare con `grep` prima di cambiarle.

## 3. «In riproduzione» (`3-in-riproduzione.png`, `3-in-riproduzione-stati.png`)

**L'idea.** Il colore lo dà la copertina; tutto il resto è inchiostro. Nessuna barra che avanza, nessun cerchio attorno ai tasti, niente che
scorre: è fermo finché non cambia la canzone. Come funziona lo dice `now-playing.md`; qui c'è com'è fatto.

**Una parte sola, che si impagina da sé.** Con riquadri separati (copertina, tasto, titolo, artista) per l'occhio non va, e viene da come è
fatto un widget: i riquadri sono frazioni e una scritta riempie il suo (`fit` in `WidgetView.kt`). L'artista non potrebbe stare subito sotto
un titolo che è di una riga o di due; un titolo lungo si stringerebbe fino a sparire invece di finire coi puntini; e il 4×1 sarebbe il 4×2
schiacciato, non un'altra impaginazione. Perciò: `kind: "playing"`, un rettangolo e il colore dell'etichetta, come `month` e `dial`. Il
widget pronto è `10-playing.json`: 4×2, `ground: "auto"`, quella parte da 0 a 1. Il resto lo dice `now-playing.md`. Le parti separate, per
chi vuole comporre il suo, possono venire dopo senza cambiare questa: un nome uscito non si cambia più.

**Le tre forme** (dp, con la lastra; `L` e `H` sono la parte). Una funzione pura, `PlayingLayout`, dice i rettangoli e cosa vuol dire un tocco.

| | Striscia: `H` < 100 (4×1: 329×69) | Larga: `L − H − 16 ≥ 112` (4×2: 329×183) | Alta: le altre (2×2: 142×183) |
|---|---|---|---|
| Copertina | quadrato `H` = 69, a sinistra | quadrato `H` = 183, a sinistra | quadrato `min(L − 40, H − 74)` = 102, in alto a sinistra |
| Angoli | 14: la lastra ne ha 30 e il margine è 16, i due archi sono paralleli | 14 | 14 |
| Etichetta | no | il nome dell'app, prima riga | no |
| Titolo | una riga, base 4 sopra la metà | fino a 3 righe ogni 20,5, la prima 25 sotto l'etichetta | fino a 2 righe, appoggiate in basso |
| Artista | una riga, base 20 sotto | una riga, 20,5 sotto l'ultima del titolo | l'ultima riga |
| Tasti | pausa e dopo, centri a 68 e 20 dal bordo destro, a metà altezza | prima, pausa, dopo: in basso, larghi quanto la colonna di 130 | pausa, a destra della copertina, a metà della sua altezza |
| Segni | 28 e 24 | 34 e 28 | 34 |

- **Le lettere:** etichetta 12, 600, maiuscola, accento (inchiostro se sulla Home l'accento non si legge, la regola di tutti i widget);
  titolo 16, 600; artista 13,5, 500; inchiostro pieno. Senza lastra la parte sta 8 dp dentro il riquadro, in riga con le icone, e le lettere
  sono × 1,17 (215/183), come succede da sé agli altri nove.
- Il testo della striscia ha 156 dp: comincia 12 dopo la copertina, finisce 24 prima del tasto.
- Alta e larga almeno 220 (3×3, 4×3, 4×4): la copertina è il quadrato `min(L, H − 118)` in alto a sinistra, sotto titolo, artista e i tre tasti
  in una riga. Sotto 48 di altezza o 120 di larghezza: la copertina sola.
- **I tasti** sono segni pieni, senza cerchio; il dito ne prende 48×48. Sul quadrato di 24, riempiti, contorno tondo di 1,6:
  suona `M8.5 5.8L18.5 12L8.5 18.2Z`, pausa `M7.4 6H9.6V18H7.4ZM14.4 6H16.6V18H14.4Z`, dopo `M6.5 6.9L14.6 12L6.5 17.1ZM17.6 6.9V17.1`,
  prima lo stesso allo specchio. Sotto il dito il respiro e la vibrazione dei tasti di myGlass; il segno cambia quando lo dice l'app.

**Gli stati**

| Quando | Copertina | Scritte | Tasti |
|---|---|---|---|
| Suona | quella della canzone | titolo, artista | pausa |
| In pausa | uguale: non si spegne e non sbiadisce | uguali | suona |
| Senza copertina | l'icona dell'app **da sola**, 60 dp nella striscia e 64 altrove: nessuna piastrella sotto | uguali | uguali |
| Titolo lungo | | finisce coi puntini. Non si stringe, non scorre | |
| Senza artista | | il titolo da solo, nella striscia a metà altezza | |
| Un tasto che l'app non dà | | | resta al suo posto al 30% e non risponde |
| Niente suona | l'icona dell'ultima app, se si sa; se no `Mark.Note` da 40 dp, linea 2 | «Niente in riproduzione» / “Nothing playing”, sotto il nome dell'app | suona, solo se si può |
| Non permesso | `Mark.Note` | «In riproduzione» / “Now playing”, sotto «Android non lo permette ancora: tocca per chiederlo.» / “Android does not allow it yet: touch to ask.” | nessuno |

**Da provare per prima cosa:** che `getMediaKeyEventSessionPackageName` dica l'ultima app, e che `AudioManager.dispatchMediaKeyEvent` la faccia
ripartire. Se no, «Niente in riproduzione» ha la nota e nessun tasto: va bene lo stesso.

**La domanda,** quando il widget si mette e quando si tocca senza permesso (`Ask`, pezzo 6):
«Per dire cosa suona, Android vuole l’accesso alle notifiche. Per questo widget myGlass non ne legge nessuna.» [Non ora] [Continua] /
“To say what is playing, Android asks for access to the notifications. For this widget myGlass reads none of them.” [Not now] [Continue].
«Continua» apre la pagina di Android che apre già la Ricerca; dopo un no, sotto la frase c'è `search_stuck` com'è. Di nuovo c'è solo
«tocca per chiederlo» al posto di «accendi per chiederlo di nuovo»: qui non c'è un interruttore.

**Il tocco fuori dai tasti** apre l'app che suona. **La copertina** che cambia si dissolve in 220 ms (`Motion.STAND`), e così le scritte.

**TalkBack.** «In riproduzione: Una luce accesa fino a tardi, Quartetto Velluto. In pausa»; azioni «Riproduci» o «Pausa», «Brano dopo», «Brano prima»,
«Apri Xonos» (*Now playing · Paused · Play · Pause · Next track · Previous track · Open*). Una canzone che cambia non si annuncia da sola.

**Galleria ed editor.** La galleria lo mostra con una canzone inventata: «Una luce accesa fino a tardi» / “A light left on until late”, «Quartetto
Velluto» / “Velvet Quartet”, e la copertina è un ritaglio di 256 px del nostro sfondo Velluto. Nell'editor è una pastiglia in più sotto
«Aggiungi». Una versione più vecchia che legge una copia perde la parte, non la Home (`readSettings` legge parte per parte).

**File.** Quelli di `now-playing.md`; in `widget/`: `WidgetSpec.kt`, `WidgetView.kt`, `Stand.kt` (scritte e segni tra le cose da leggere, 4,5 e 3),
`Gallery.kt`, `Editor.kt`; `home/Hands.kt` e `HomeScreen.kt` per il tocco e le azioni.

## 4. «Agenda» (`4-agenda.png`, `4-agenda-stati.png`)

**L'utente ha detto sì a `READ_CALENDAR`** (27 dicembre), anche per la ricerca: il compito è `agenda.md`, e la scheda di un impegno nella ricerca
è il pezzo 8.

**L'idea.** Oggi in grande a sinistra, quello che viene a destra. Il solo colore è una linea sottile: quella del calendario.

**La parte.** `kind: "agenda"`, una sola come nel pezzo 3 e con le sue stesse regole senza lastra (8 dp dentro, lettere × 1,17), impaginata da
`AgendaLayout` (pura). Widget pronto `11-agenda.json`: 4×2, `ground: "auto"`.

**Una riga** è alta 37 e se ne mette una ogni 48 (il dito): linea 3×33 dp con gli angoli tondi, a 2 dalla cima; a 12 dp il titolo, 16/600, una
riga coi puntini; sotto le ore, 13,5/500. Un **giorno che non è oggi** ha la sua riga: 12/600 maiuscola, 26 dp in tutto, in linea con
le linee dei calendari. Non resta mai ultima, senza un impegno sotto.

| Misura | A sinistra | Impegni |
|---|---|---|
| 4×2 (329×183) | colonna di 88: il giorno della settimana 12/600 nell'accento e il numero 60/300 `Display`, 14 dp sotto | colonna di 229, da 100: quattro, o tre e un giorno |
| 2×2 (142×183) | niente colonna: in cima «MERCOLEDÌ 23», 27 dp | tre, o due e un giorno; al titolo restano 130 dp, circa 16 lettere |
| 4×3 e più alto | come 4×2 | quanti ce ne stanno: `(H + 11 − 26 × giorni) / 48`. Non oltre sette giorni |
| 4×1 (329×69) | il numero solo, 44/300 | il prossimo, uno solo; se non è di oggi con il suo giorno sopra |

Con le lettere del telefono più grandi (fino a 1,3) crescono righe e passo, e ne entrano meno: mai titoli su due righe.

**Cosa si vede**

| Quando | Titolo e ore |
|---|---|
| Oggi, domani, dopo | ore «12:30 – 13:00», 12 o 24 ore come il telefono. Le righe dei giorni: «Domani» / “Tomorrow”, poi «Venerdì 25» |
| Tutto il giorno | «Tutto il giorno» / “All day”, prima degli altri di quel giorno |
| Comincia un giorno e finisce un altro | «Dalle 20:00» / “From 20:00”; di più giorni, già cominciato: «Fino a venerdì» / “Until Friday” |
| È in corso | resta il primo: «Fino alle 10:15» / “Until 10:15”. Finito, se ne va |
| Senza titolo | «Senza titolo» / “No title” |
| Oggi niente, domani sì | comincia da «Domani». Nessuna frase su oggi |
| Niente per sette giorni | «Niente in programma» 16/600, «nei prossimi sette giorni» 13,5 / “Nothing planned”, “in the next seven days” |
| Non permesso | un segno di calendario nostro, 40 dp, linea 2; «Agenda»; «Android non lo permette ancora: tocca per chiederlo.» |

**Il colore** è `Instances.DISPLAY_COLOR` dell'impegno, passato da `standingOut` (`ui/Lamp.kt`) contro quello che ha dietro, almeno 3:1: un blu
scuro su una foto scura si schiarisce e resta blu. Le scritte sono sempre inchiostro.

**Il tocco.** Su una riga apre quell'impegno (`ACTION_VIEW` su `Events/<id>` con inizio e fine: senza, uno che si ripete apre il giorno
sbagliato); altrove apre il calendario, come il widget «Oggi». Non permesso: chiede.

**Il permesso** si chiede quando il widget si mette: prima la nostra domanda (`Ask`, pezzo 6), poi quella di Android: «Per gli impegni,
Android chiede se myGlass può leggere il calendario. Restano sul telefono.» / “For your events, Android asks whether myGlass may read the
calendar. They stay on the phone.” [Non ora] [Continua]. Dopo due no Android non chiede più: il tocco apre la sua pagina di myGlass.

**Da dove vengono i dati.** `CalendarContract.Instances` da adesso a sette giorni, lontano dal main thread: solo calendari visibili, niente di
annullato, niente che l'utente ha rifiutato (`SELF_ATTENDEE_STATUS`), al più 24 righe. Le ore di «tutto il giorno» sono in UTC: si leggono
come date, se no a Roma un compleanno sfora nel giorno dopo e a New York comincia in quello prima (test). Si rilegge quando il calendario cambia (`ContentObserver`), al prossimo
inizio o fine, a mezzanotte; solo mentre la Home si vede. Non c'è niente ogni minuto. Titoli mai nel log, su disco, in una copia.

**TalkBack.** Una frase per riga, nell'ordine: «Mercoledì 23. Caffè con Elena, fino alle 10:15. Domani: …»; ogni impegno è anche un'azione, «Apri
Dentista». In galleria e nelle foto: impegni inventati («Caffè con Elena», «Dentista», «Cena della vigilia» / “Coffee with Elena”, “Dentist”,
“Christmas Eve dinner”).

**File.** `widget/WidgetSpec.kt`, `widget/Agenda.kt` nuovo (puro, coi test: giorni, UTC, ordine, quante righe), `widget/AgendaSource.kt` nuovo,
`LiveSource.kt`, `WidgetView.kt`, `Stand.kt`, `Gallery.kt`, `Editor.kt`, `Taps.kt`, `home/Hands.kt`, `HomeScreen.kt`, un segno nuovo in `ui/Glyphs.kt`:
`M6.5 5.5H17.5A2 2 0 0 1 19.5 7.5V17.5A2 2 0 0 1 17.5 19.5H6.5A2 2 0 0 1 4.5 17.5V7.5A2 2 0 0 1 6.5 5.5M4.5 9.75H19.5M8.5 3.75V6.5M15.5 3.75V6.5`.

## 5. I pallini (`5-pallini.png`, `5-pallini-forme.png`)

**L'idea.** Non è appoggiato sull'icona: è **incastonato**. All'icona manca un morso, in alto a destra, e il pallino ci sta dentro con un filo
di vuoto attorno, dove si vede quello che c'è dietro: lo sfondo, la lastra, il dock. Nessun bordo bianco, nessuna ombra.

**Misure, in parti del lato dell'icona** (tra parentesi a 64 dp)

| | Pallino | Numero |
|---|---|---|
| Alto | 0,17 (11) | 0,265 (17) |
| Largo | uguale | una cifra: un cerchio. Se no la scritta più 0,16; cresce **verso sinistra**, il lato destro non si muove |
| Vuoto attorno | 0,026 (1,7) | uguale |
| Lettere | | 11 dp, 600, cifre larghe uguale (`tnum`); non seguono le lettere del telefono. Oltre 99: «99+» |

**Dove.** Il centro sta sulla diagonale, 0,029 dentro il contorno dell'icona. Dal bordo destro e dal bordo alto, uguale:

| Squircle | Cerchio | Quadrata | Goccia | Esagono | Cartella tonda |
|---|---|---|---|---|---|
| 0,095 | 0,175 | 0,071 | 0,076 | 0,205 | 0,146 |

Il numero ha lo stesso centro (il suo ultimo mezzo cerchio). Le icone di vetro usano la forma di `onGlass`. Una tabella accanto a `BadgeSpot`
in `apps/IconArt.kt`, col suo test: a 0,17 il morso non tocca la terza iconcina di una cartella (provato: a 0,19 la tagliava).

**Colore.** L'accento della Home (`theme.home.accent`), quello dell'anello della batteria: `#7CB7FF` sulla Home dell'utente. Passa da
`standingOut` contro lo sfondo, almeno 2:1 (misurato sui nove sfondi: l'accento ci arriva già nel 97-100% dei punti; in mezzo va da 3,9:1 di
Duna a 12,9 di Ambra). Le cifre in `onAccent`. Nell'elenco delle app l'accento del tema. **Mai rosso di regola**: rosso è
un allarme, e qui direbbe solo «c'è posta»; dove il tema è rosso (Carta) lo è.

| Dove | Come |
|---|---|
| Icona, dock, elenco, icona con menu aperto | uguale. In «Modifica Home» resta: il meno è in alto a sinistra, l'arco in basso a destra |
| Icona di vetro | il morso è anche nel vetro |
| Cartella chiusa, anche nel dock | se ce l'ha una delle sue app; sempre come pallino; la somma la dice TalkBack. Il morso è nella lastra |
| Cartella grande, raccolta | sulla sua iconcina, sempre come pallino, almeno 6 dp; per le app dell'ultimo posto, sul posto |
| Scorciatoia | in alto a destra; il suo distintivo è in basso a destra |
| Righe della ricerca, disegni piccoli dei temi | mai |

**Come si disegna.** Il primo dei modificatori dell'icona (prima dell'ombra e del vetro): `drawWithContent` con `clipPath(morso, Difference)` attorno a
`drawContent()`, poi il pallino. Il conto si legge lì, così una notifica ridisegna un'icona e non ricompone niente; chi non ha il pallino non
taglia niente. Nessuno shader, nessuna immagine. Compare e se ne va in 220 ms (`Motion.STAND`): il raggio cresce da zero, morso e pallino
insieme; se la Home non si vede c'è già. **Da provare:** il bordo del morso ingrandito 4 volte (deve essere liscio) e i fotogrammi in ritardo con
venti pallini che scorrono; se pesa, si dice al direttore artistico prima di togliere il morso: senza, il disegno cambia.

**Aspetto → Icone**, sotto «Nomi delle app»: domanda «Pallini delle notifiche» / “Notification dots”, tre scelte «Nessuno · Pallino · Numero» /
“None · Dot · Number”; di partenza «Nessuno». La finestra della scheda li mostra su due icone («3» e «12» col numero). Sotto, al più una riga:
senza accesso `search_refused`, e `search_stuck` se serve, com'è nella Ricerca; se Android ha i suoi spenti «Android ha spento i pallini.» /
“Android has its dots turned off.” con «Apri».

**TalkBack.** Dopo il nome: «Telefono, 3 notifiche» / “Phone, 3 notifications” (plurale), anche con il solo pallino; sulla cartella la somma.
**File.** `apps/Dot.kt` nuovo (geometria pura e disegno), `apps/AppIcon.kt`, `home/FolderIcon.kt`, le raccolte, `ui/LookScreen.kt`, `Settings.kt`; il conto è di `dots.md`.

## 6. Il resto

**Nella 0.8.0, in quest'ordine** (dal più visibile col meno lavoro)

1. Una raccolta con un'app sola va in «Altre»: `gather` in `apps/Gatherings.kt`, e il suo test.
2. Il motore di ricerca: `search_engine_detail` «L’indirizzo dei risultati del tuo motore, con %s al posto delle parole.» / “The address of your
   engine’s results, with %s in place of the words.” Due righe, erano quattro.
3. `estetica.md` 51: sotto «Sul web», quando ha il suo titolo, le proposte stanno a 20 dp e non a 12.
4. 48: nella pagina Widget il giorno di «Oggi» si scrive con `stand.ofHome`. Va fatto **prima** dei pezzi 3 e 4: anche loro hanno un'etichetta.
5. Una raccolta aperta ha dietro la lastra smerigliata del menu (`drawFrost`), non un elenco nitido e scuro. Il movimento si guarda al telefono.
6. 14: le foto di debug della galleria prendono anche Conto alla rovescia, Telefono e Torcia, con i due widget nuovi.
7. 52: il fondo dei tasti di una riga nei temi chiari, solo dopo averlo guardato al sole; se sparisce si alza per casa e contatti insieme.
8. Le placche oliva e marroni nei temi scuri, insieme al 47 (il disco con l'anello bianco): solo con le 285 icone vere davanti, prima e
   dopo. Se quelle icone non si hanno, non si tocca.

**Del 18 è già fatto E24:** la domanda al centro della Home è `LeavingFolder`. Diventa un pezzo comune, `Ask(titolo, frase, no, sì)`, e
la usano le due domande nuove: titoli «Far vedere cosa suona?» / “Show what is playing?” e «Far vedere i tuoi impegni?» / “Show your events?”.

**Non nella 0.8.0:** 40, lo sfondo doppio dietro la ricerca (una copia in più in memoria: compito suo); del 18, E2 ed E33, cioè margini del dock e
raggi: spostano la Home di chi aggiorna, per una differenza di pochi dp; 49, la scheda di Monokai, che si guarda prima sul telefono.

## 7. Tre idee, senza permessi nuovi

1. **Il colore della foto** (`7-colore-della-foto.png`: a sinistra com'è, a destra così). Sopra una foto l'accento della Home è quello del tema, che
   la foto non conosce: azzurro freddo su un tramonto. In «Colore in evidenza» il primo dei colori diventa «Dalla foto» / “From the
   photo”: il più vivo di sei gruppi di colori, cercati una volta su una copia larga 48 px (nel bozzetto è fatto così; i tre che Android
   ricava per sé possono essere tutti smorti), schiarito o scurito da `standingOut` fino a 4,5:1. L'anello, i pallini e le etichette prendono
   la luce della foto. **Costo basso** (`theme/`, la scheda, i test): è quella che cambia di più per quello che costa. Si sceglie; chi non lo
   tocca resta com'è.
2. **Cambiare tema dalla Home.** Dalla barra di «Modifica Home» un tasto «Temi»: la Home si stringe fino a essere una scheda e ai lati ci sono le altre, come
   nel benvenuto; si sfoglia, si tocca, torna grande. È il pezzo 1 usato ogni giorno. **Costo medio:** le schede diventano nove e se ne
   tengono pronte tre alla volta, per la memoria.
3. **La Home che si posa.** Tornando da un'app la griglia arriva da 0,96 alla sua misura, il dock da 8 dp più in basso, con `Motion.Arrive` e senza
   dissolvenza: oggi compare ferma. **Costo basso, rischio di gusto:** Android ha già la sua animazione sopra, e due insieme possono
   litigare. Si prova su un ramo, si giudica solo sul telefono a 120 Hz, e se non convince si butta.

## 8. Un impegno nella ricerca (`8-impegno.png`, `8-impegno-stati.png`)


**L'idea.** Un'occhiata risponde a «quando?»: giorno e ore sono la scritta più grande. Il solo colore è la linea del calendario, la stessa del widget
«Agenda» (pezzo 4). Nessun vetro né fondo nuovo: tutto sta nel vetro dei risultati. Ore vere, mai «tra 20 minuti» (si riscriverebbe ogni minuto).

**Dove.** `Group.Events`, titolo «Impegni» / “Events”, tra le persone e la casa. Tre cose, poi «Mostra altri», come ogni gruppo. Le colonne di sempre:
L1 a 34 dp (i segni, larghi 40), L2 a 86 (i testi), fine a 377; tra due gruppi 20 dp.

**La linea.** In L1, centrata: da x 52,5 a 55,5 dp (3 dp, capi tondi), lunga quanto il testo che accompagna meno 2 dp per capo. Il colore è
`Instances.DISPLAY_COLOR` passato da `standingOut` contro il vetro su cui si legge (`readable`: quello del tema o il velo della Home), 3:1; si calcola
quando arrivano gli impegni, mai disegnando. Le scritte sono sempre inchiostro: `ink` e `soft`.

**La scheda** (il primo trovato): una riga alta senza fondo, come la scheda del web; 12 dp sopra e sotto (8 sotto quando c'è la freccia). In L2:
1. il titolo, `Type.Head` (16/600) `ink`, al più due righe;
2. 1 dp sotto, **quando**, `Type.Section` (22, Display 600) `ink`: «Domani, 20:30 – 23:00». Due pezzi in un `FlowRow`, il giorno con la sua virgola e le
   ore: dove non stanno in una riga le ore vanno sotto, intere;
3. il luogo, `Type.Small` `soft`, una riga coi puntini (due coi caratteri grandi), dentro una riga alta 40 che in fondo ha la **Freccia** (il `Do` della
   persona: 40 dp su `hint`, segno 20 `ink`, si tocca da 48). La freccia sta col luogo che apre, e titolo e ore hanno tutta la larghezza, 291 dp.
Alta 12 + 19,4 + 1 + 26,6 + 12 = 71 dp senza luogo; col luogo 12 + 19,4 + 1 + 26,6 + 40 + 8 = 107.

**Le righe** (gli altri): quelle di sempre, almeno 58 dp, 8 sopra e sotto. In L1 la linea (34 dp a caratteri normali), centrata; in L2 il titolo
`Type.Body`, una riga; sotto, `Type.Small` `soft`, «Sabato 26 · 10:00 – 11:30»: giorno e ore in un `FlowRow` come nella scheda, che coi caratteri grandi
va a capo dopo « · ». Se la parola cercata è solo nel luogo, il luogo in fondo coi puntini. Il filo tra due righe come altrove, da L2. Niente freccia.

**Le parole del giorno** (pure, in `events/`, le stesse del widget): «Oggi», «Domani», fino a sei giorni «Sabato 26», poi «12 gennaio», con l'anno se è a più
di sei mesi; indietro «Ieri», «Lunedì 21», «15 novembre». “Today”, “Tomorrow”, “Saturday 26”, “12 January”, “Yesterday”. Ore come il telefono, 12 o 24.

| Caso | Quando (la scritta grande; nel dettaglio di una riga lo stesso, con « · » al posto della virgola) |
|---|---|
| Oggi, domani, dopo | «Oggi, 16:30 – 17:15», «Domani, …», «Sabato 26, …», «12 gennaio, …» / “Today, 4:30 – 5:15 PM” |
| In corso | «Adesso, fino alle 10:15» / “Now, until 10:15”: resta il primo finché non finisce |
| Tutto il giorno | «Venerdì 25, tutto il giorno» / “Friday 25, all day” |
| Di più giorni | «Venerdì 25 – domenica 27», «2 – 6 gennaio»; già cominciato e entro sei giorni «Fino a domenica 27» / “Until Sunday 27”, se no il tratto intero |
| Finisce il giorno dopo | «31 dicembre, dalle 22:00» / “31 December, from 22:00” |
| Passato | «Ieri, 18:00 – 18:30» in `soft` (la scritta grande, non il titolo): solo se di prossimi non ce n'è, o sotto «Mostra altri» |
| Senza luogo / senza titolo | niente terza riga né freccia / «Senza titolo» / “No title” in `soft` |
| Si ripete | il prossimo; il luogo comincia con «Ogni settimana · », o senza luogo è solo quello, senza freccia (`FREQ` con `INTERVAL` 1: giorno, settimana, mese, anno; se no «Si ripete») |

**Un giorno intero** («oggi», «domani», «lunedì»): il titolo del gruppo è il giorno, «Domani · giovedì 24 dicembre» / “Tomorrow · Thursday 24 December”,
come gli altri titoli; sotto, la scheda del primo e le righe, che non ripetono il giorno: «12:30 – 13:00». Il giorno non ha scatola: è il titolo. Vuoto,
«Niente in programma» / “Nothing planned”, `Type.Body` `soft`, come «Niente con queste parole». «impegni», «agenda»: titolo «Impegni», ogni riga col suo giorno.

**Insieme al resto.** Una persona con lo stesso nome sta sopra (le persone vengono prima, e Vai va al suo contatto); il web sotto, col suo titolo.

**Vai** apre la scheda quando è la prima (`Found.byGo`): fondo `marked` dietro tutta la scheda (da 18 a 393 dp, angoli 18), senza fili sopra e sotto, il
luogo in `softMarked`; la linea e il disco della freccia restano. La freccia non la apre mai Vai. Premuta: inchiostro al 14%, come la scheda del web.

**Temi e foto.** Niente colori del tema: `ink`, `soft`, `hint`, `marked`, e la linea rifatta contro quel vetro. Circa: Banana #F6BF26 su Chiaro #B68808, sul
velo scuro e in Scuro resta; Mirtillo #3F51B5 resta su Chiaro, sul velo scuro #5465C4, in Monokai #6373C9; Grafite #616161 sul velo scuro #6C6C6C.

**Caratteri al 200%.** Titolo fino a due righe, le ore sotto il giorno, il luogo e il dettaglio delle righe fino a due; la linea cresce con loro, la
freccia resta in fondo alla riga del luogo, 40 dp.

**TalkBack.** La scheda è un nodo: «Cena da Ginevra. Domani, dalle 20:30 alle 23:00. Via dei Mille 8», con l'azione «Apri nel calendario»; la freccia è un
tasto a parte, `house_way_to` col luogo al posto del nome. Le righe come le altre, con la frase intera.

**Non permesso.** In fondo ai risultati, come i contatti: `MarkTile` col segno del calendario del pezzo 4, «Cerca anche negli impegni» / “Search the events
too”, sotto `find_allow_window`. Dopo un no, `search_stuck`.

**Testi nuovi:** Impegni / Events; Cerca anche negli impegni / Search the events too; Apri nel calendario / Open in the calendar; Oggi, Domani, Ieri /
Today, Tomorrow, Yesterday; Adesso, fino alle %1$s / Now, until %1$s; %1$s, tutto il giorno / %1$s, all day; %1$s – %2$s; Fino a %1$s / Until %1$s; %1$s,
dalle %2$s / %1$s, from %2$s; Senza titolo / No title; Niente in programma / Nothing planned; Ogni giorno, settimana, mese, anno / Every day, week, month,
year; Si ripete / Repeats. Quelli del pezzo 4 non si rifanno.

**File.** `search/Groups.kt` (`Group.Events`), `Search.kt` (`source`), `Found.kt` (`Found.Event`, `byGo`), `Results.kt` (la riga; la scheda chiamata da
`FoundRow`), `search/EventCard.kt` nuovo, `Marks.kt` (la linea; il segno del calendario, se non lo porta il pezzo 4 in `ui/Glyphs.kt`), `events/` (le parole del
giorno, pure, coi test), `ui/SearchScreen.kt`, `values/` e `values-it/strings.xml`. Bozzetti a 2,625 px per dp sulle foto vere di r-try-seven, impegni inventati.

## 9. Da guardare sul telefono vero

- Benvenuto: lo sfoglio a 120 Hz con tre vetri veri; la domanda di Android detta di no due volte; la scheda che diventa la Home.
- Aspetto: «Di notte» toccato di giorno, che non mandi un lampo né i colori al telefono; il dock piccolo coi cursori che scorrono.
- «In riproduzione» con le app vere (quella di musica, un browser, un video): copertina che arriva tardi, tasti che non ci sono, l'app chiusa.
- Agenda, se c'è il sì: un impegno che si ripete, uno di più giorni, un compleanno, il cambio dell'ora, un calendario scuro su una foto scura.
- Pallini a un braccio di distanza e al sole; se distraggono, il pallino diventa 0,15.
- Le tre parti senza lastra: sopra una foto calma dove la lastra non arriva.
