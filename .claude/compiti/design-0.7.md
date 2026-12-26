# Disegno della 0.7.0 (direttore artistico, 26 dicembre 2026)

Specifica per gli sviluppatori. L'ha scritta il direttore artistico guardando le foto della Preview di d303645 e il codice;
il coordinatore l'ha copiata qui com'è.

Le misure dell'iPhone sono a memoria, non misurate: vanno confrontate con la foto di un iPhone vero.

**Decise dal coordinatore** sulle tre domande del direttore (l'utente può cambiarle):
1. Le luci accese sono color oro, `lamp`: ogni tema ha il suo oro. In Carta una luce rossa sembrerebbe un allarme.
2. Le icone delle app da scaricare sono quelle delle app più conosciute, quante ne stanno entro circa 8 MB: il numero si
   sceglie dopo la misura, e all'utente si dice il peso prima di pubblicare. Le altre restano con la lettera. L'utente ha
   detto sì a «qualche MB»: 25 MB per tutte non glieli si chiede.
3. Lo spazio privato nascosto si apre scrivendo «spazio privato» nella ricerca, come fa Launcher3.

**Riferimenti usati in tutto il testo:**
- Lo schermo è largo 411 dp.
- Nel riquadro dei risultati, **L1** è la colonna dei segni: 34 dp dal bordo (`FIELD_SIDE` 12 + `EDGE` 6 + `ROW_SIDE` 16).
- **L2** è la colonna dei testi: 86 dp dal bordo (L1 + `MARK` 40 + `ROW_GAP` 12).

## 0. Regole comuni

- **Il colore viene da cose vere.** Lo danno l'icona di un'app, una foto, una luce accesa o la musica che suona; non si usa
  mai per decorare. È la risposta a «non sembrare tutto spento». I segni restano nel colore del testo, ma dove c'è una cosa
  vera (il browser, l'app da scaricare, un volto, una luce) si vede lei.
- **Due soli vetri nuovi:** ogni raccolta, che è come una cartella chiusa grande; la sezione dello spazio privato. Tutto il
  resto sta nel vetro dei risultati che c'è già, ed è piatto: barre e tessere hanno solo un fondo d'inchiostro.
- **Due campi nuovi del tema,** calcolati una volta per tema e sfondo, come `Theme.home`:
  - `lamp` è il colore della luce accesa. Un file di tema lo può dire (va aggiunto a `docs/THEMES.md`). Se non lo dice, è il
    colore di `palette` (o l'accento) con la tinta più vicina a 45°, l'oro: Chiaro #E0A100, Scuro #FFD166, Carta #B7791F,
    Monokai #E6DB74, Ambra #FFC24A, Laguna #FFD27A, Velluto #FFE08A, Duna #B07D12, Alba #C98A0C. Poi si schiarisce o si
    scurisce, tenendo la tinta, finché stacca 3:1 dal binario (inchiostro al 9%) sul riquadro dove sta: il vetro del tema o
    il velo della Home. In Chiaro su bianco diventa circa #B08000, un ocra; in Scuro resta #FFD166.
  - `onLamp` è quello che si scrive sopra `lamp`: `ink` o il colore del riquadro, quello dei due che stacca di più (almeno
    4,5:1). In Chiaro esce l'inchiostro scuro, in Scuro il fondo scuro.
- **Segni nuovi, disegnati da noi** sul quadrato di 24, con la linea di sempre (`LINE` 1,6 dp): Play, Pausa e Ferma (un
  quadrato tondo); **Freccia**, un aquilone che punta in alto a destra: `M18.5 5.5L5.5 10.9L11 13L13.1 18.5Z`, con giunture
  tonde; Segnaposto (una goccia con un cerchio); Lente come `Mark`, per i suggerimenti del web; Riempi (↖). Il lucchetto
  chiuso c'è già (`Mark.Lock`), quello aperto pure (`Glyph.Unlock`).
- **Movimenti:** solo le molle e le durate di `ui/Motion.kt`. Quello che segue un dito si legge solo dove si disegna: niente
  ricomposizioni. Il nodo che un dito trascina non cambia mai i suoi modificatori.
- **Cosa serve dalla porta di Plancia v2** (compito «casa»): la stanza come area, con id e nome, separata dal dispositivo
  (oggi `place` vale per tutte e due); per ogni luce la luminosità da 0 a 100, o niente se non si regola; per ogni cassa il
  volume da 0 a 100, con titolo e artista facoltativi; un `act` con un valore (luminosità o volume) e un `act` per tutte le
  luci di una stanza, che deve essere **un** comando, così vale «uno alla volta»; per le persone nome, zona (casa, fuori, o il
  nome della zona), da quando (`last_changed`) e ultimo aggiornamento, latitudine e longitudine solo con l'interruttore di
  Plancia acceso. `opens` per una stanza o una persona è facoltativo.

## 1. L'elenco delle app a raccolte

### 1.1 Com'è sull'iPhone (a occhio, su un telefono largo 390 punti)

- **Sfondo:** tutto lo schermo è la foto della Home sfocata e scurita, un «materiale».
- **Campo di ricerca:** in cima, fermo mentre le raccolte gli scorrono sotto; alto circa 36 pt, angoli di circa 10 pt (non è
  una capsula); largo quanto la griglia; lente e scritta centrate.
- **Raccolte:** due colonne di riquadri quadrati da circa 160 pt (41% della larghezza); 20 pt dai bordi e circa 30 pt tra le
  colonne; angoli di circa 26 pt; lo stesso materiale delle cartelle.
- **Dentro un riquadro:** una griglia 2×2, con margine e spazio tra le celle uguali, circa 13 pt; tre icone grandi da circa
  60 pt (come quelle della Home) e senza nome; nella quarta cella quattro icone piccole da circa 26 pt, a 8 pt l'una
  dall'altra; con 4 app o meno sono tutte grandi, e il quadratino non c'è.
- **Nome della raccolta:** sotto il riquadro, centrato, su una riga, 12–13 pt, circa 7 pt sotto. La fila dopo comincia circa
  20 pt più in basso.
- **Ordine:** prima i suggerimenti (quattro icone grandi, quella raccolta non si apre); poi le app aggiunte da poco; poi le
  categorie in ordine d'uso; in fondo le «altre».
- **Tocchi:** un'icona grande apre l'app; il quadratino apre la raccolta come una cartella (un pannello al centro col titolo,
  tutte le app coi nomi, e scorre); un tocco fuori o Indietro la richiude dentro il riquadro.
- **Elenco alfabetico:** si apre toccando il campo, o tirando giù le raccolte. Righe con un'icona da circa 40 pt, il nome e un
  filo tra l'una e l'altra; intestazioni A, B, C…; a destra l'indice delle lettere, da far scorrere col dito. Viene la
  tastiera; scrivendo, l'elenco si filtra; «Annulla» torna alle raccolte.
- **Un'app tenuta premuta** apre il suo menu; trascinata, va sulla Home.

Il nome che Apple dà a questa schermata non deve comparire né nell'app né nei testi.

### 1.2 In myGlass

**L'interruttore**
- In Aspetto → Personalizza, un `Block` nuovo, «Elenco delle app» / «App list», subito dopo «Icone» e prima di «Griglia».
- Dentro una sola `SwitchLine`: «Raggruppa in raccolte» / «Group into collections».
- Sotto il titolo: «Le più usate e le nuove in alto, poi le altre per tipo. Toccando il campo, tutte dalla A alla Z.» /
  «Most used and new ones at the top, then the others by kind. Touch the field for all of them from A to Z.»
- Spento di partenza. È un campo di `Settings`, quindi va anche in «Tutto in un file».
- Cambiarlo non ha animazioni: il prossimo elenco che si apre è già nel modo nuovo.

**Cosa c'è, dall'alto**
1. Il campo di oggi («Cerca app e altro», capsula di vetro, segno delle opzioni). Resta così e non si centra come
   sull'iPhone: è lo stesso campo che viaggia con la ricerca (`Travel`).
2. Le raccolte, due per fila, a partire da `APPS_TOP` (92 dp sotto la barra di stato), con le sfumature di oggi (`FADE_TOP`,
   `FADE`).
3. In fondo, la sezione dello spazio privato (1.3).

Scorrono in verticale. Tirare giù con l'elenco in cima lo chiude, come oggi: per questo l'elenco alfabetico si apre dal
campo e non tirando giù.

**Misure** (formule, poi i valori a 411 dp con la Home 4×6)
- Colonne: `cols` = colonne della Home diviso 2, per difetto, ma almeno 2. Con 4 o 5 colonne fa 2, con 6 fa 3.
- Lato di un riquadro: `T` = (W − 2×12 − (cols−1)×20) / cols, cioè **183,5 dp**. I riquadri stanno a filo del campo (12 dp
  dai bordi), con 20 dp tra loro: x da 12 a 195,5 e da 215,5 a 399.
- Icone grandi: misurano `S`, quella delle icone dell'elenco, cioè della Home (64 dp). Sono le stesse immagini che ci sono
  già: niente memoria in più.
- Margine attorno alle icone e spazio tra le celle, uguali: `P` = (T − 2S)/3, cioè **18,5 dp**. Se P scende sotto 12 dp o
  supera 0,4·S (griglie da 3 o da 5–6 colonne), le icone grandi prendono la misura S′ = T/2,75 (allora P = 0,25·S′). È una
  misura nuova e va detta in `IconSides`, se no a ogni ritorno le icone sarebbero da rifare. A 4×6 non succede.
- Angoli del riquadro: **30 dp**, quelli dei riquadri della Home e di una cartella grande.
- Il quarto posto ha quattro icone piccole in 2×2: lato (S − S/8)/2 = **28 dp**, con **8 dp** tra loro, nella forma scelta
  per le icone. È un'immagine sola per raccolta, fatta lontano dal main thread come quella di una cartella chiusa, senza
  ombra, contata tra le icone (`Held`).
- Nome della raccolta: 8 dp sotto il riquadro, centrato, su una riga con i tre puntini se non ci sta. Ha la tinta e l'alone
  dei nomi della Home (`nameLetters`, `Theme.halo`).
- La fila dopo comincia 16 dp sotto il nome: il passo verticale è di circa 224 dp. In fondo restano 28 dp, più la barra di
  navigazione.

**Vetro e colori, in ogni tema.** Ogni raccolta è disegnata **come una cartella chiusa grande della Home**: stesso vetro,
`OnHome`, e lo stesso velo dove la Home ce l'ha. Così vale in ogni tema senza una regola nuova:
- tema sul suo sfondo, o foto dello stesso tono su cui il vetro si legge: il vetro del file del tema; nomi con la tinta della
  Home (chiari con l'alone nero al 55% su una foto scura, scuri con l'alone bianco al 30% su una chiara);
- foto del tono opposto, Home girata (Chiaro su una foto scura, Scuro su una chiara): il riquadro è il velo del colore del
  testo del tema, almeno al 30%, e i nomi hanno l'altra tinta;
- foto dello stesso tono su cui il vetro non si legge ovunque (Scuro su un tramonto): il velo del colore delle pagine, come
  il dock;
- icone: quelle a colori restano com'erano. In un tema con le icone di vetro (Laguna, Ambra), dentro la raccolta le icone
  grandi sono tessere piatte (`Theme.tile`), come nel dock, perché dentro un vetro niente è un vetro. Le piccole sono sempre
  piatte;
- nessun altro vetro: né sotto i nomi, né attorno al quadratino.

**Le raccolte: quali e in che ordine** (nomi nostri)

| # | Italiano / Inglese | Da dove viene |
|---|---|---|
| 1 | Più usate / Most used (la stringa `find_most` c'è già) | `opened.json`: quattro icone grandi, niente quadratino, non si apre. Senza aperture non c'è |
| 2 | Nuove / New | installate da meno di 30 giorni (`firstInstallTime`), la più nuova prima |
| 3 | Chiamate e messaggi / Calls & messages | `AppKind` Phone, Messages, Contacts, Mail; F-Droid Messaging, Phone & SMS, Voice & Video Chat, Email, Contact |
| 4 | Social / Social | categoria SOCIAL; F-Droid Social Network, Forum |
| 5 | Foto e video / Photos & video | Camera, Image, Video; F-Droid Camera, Gallery, Graphics, Draw, Online Media Player |
| 6 | Musica e podcast / Music & podcasts | Audio; F-Droid Podcast, Radio, Audiobook, Local Media Player, Lyrics, Ambient Sound |
| 7 | Mappe e viaggi / Maps & travel | Maps; F-Droid Navigation, Public Transport, Location Tracker & Sharer |
| 8 | Notizie e letture / News & reading | News; F-Droid News, Reading, Ebook Reader, Bookmark, Translation & Dictionary, Science & Education |
| 9 | Lavoro e finanze / Work & money | Productivity, Calendar; F-Droid Note, Task, Calendar & Agenda, Text Editor, Writing, Schedule, Time Tracker, Finance Manager, Wallet, Shopping List, Cloud Storage & File Sync |
| 10 | Sicurezza / Security | F-Droid Password & 2FA, Security, VPN & Proxy, Firewall, DNS & Hosts, File Encryption & Vault, Text Encryption |
| 11 | Salute / Health | F-Droid Sports & Health, Workout, Health Manager, Habit Tracker, Diet, Medication, Meditation, Mental Health, Digital Wellbeing, Recipe Manager |
| 12 | Giochi / Games | categoria GAME; F-Droid ogni «… Game», Emulator, Game Helper, Dice |
| 13 | Strumenti / Tools | Clock, Calculator, Files, Store, Weather, Accessibility, Browser, l'app delle Impostazioni (quella di `Settings.ACTION_SETTINGS`); F-Droid le categorie di sistema (Launcher, Keyboard, Theming, App Manager, Battery, File Manager, Timer…) |
| 14 | Altre / Other | tutto il resto |

**Le fonti**, in quest'ordine: `Kinds` (le risposte agli intent e `ApplicationInfo.category`); le categorie F-Droid di
`fdroid.tsv`, per le app installate che stanno lì (`installed` in `Listed.kt`). Su GrapheneOS molte app vengono da F-Droid, e
senza quelle categorie metà finirebbe in «Altre». La colonna delle categorie in `fdroid.tsv` la aggiunge il compito delle
icone delle app da scaricare.

**Regole delle raccolte**
- Un'app sta in **una** sola raccolta tra la 3 e la 14: la prima nell'ordine della tabella (i giochi prima di tutto). Può
  essere anche in «Più usate» e «Nuove».
- Le raccolte senza app non ci sono. Una con un'app sola si mostra: un'icona grande e tre celle vuote, come sull'iPhone.
- Ordine sullo schermo: «Più usate» e «Nuove» sempre per prime; le altre per quante volte sono state aperte le loro app, in
  tutto, con l'ordine della tabella a parità; «Altre» sempre ultima. L'ordine si calcola quando l'elenco si compone a Home
  ferma, mai mentre lo si guarda.
- Ordine dentro una raccolta: prima le più aperte, poi per nome. Le prime tre sono le icone grandi, le quattro dopo le
  piccole. Lo stesso ordine vale nella raccolta aperta, così le icone escono dal riquadro al loro posto.

**Tocchi**
- Icona grande: apre l'app. Tenuta premuta apre il menu dell'app, quello dell'elenco; trascinata fa quello che fa
  dall'elenco. Premuta si stringe come un'icona dell'elenco: `ICON_GIVES` 0,9, con `Give` e `Bounce`.
- Quadratino delle piccole: apre la raccolta. Le piccole non si prendono una per una. Il tocco vale nella cella intera,
  allargata fino a metà del margine. Premuto si stringe a 0,9.
- Vetro fuori dalle icone: un tocco non fa niente; tenuto premuto apre la raccolta. Non ha un menu.

**Una raccolta aperta** è il pannello di una cartella aperta (`OpenFolder`): `Unfold.open` dal riquadro al pannello con
`Motion.Unfold` (0,82, 360), `AROUND` 28 dp. Le icone piccole diventano grandi, e i nomi arrivano da `NAMES_FROM` 0,45. Oltre
4 file scorre, con mezza fila in vista, come una cartella. Il titolo è il nome della raccolta e non si cambia. Si chiude con un
tocco fuori o con Indietro, e torna nel suo riquadro. Dentro, le app si tengono premute e si trascinano come nell'elenco; non
si spostano tra loro: l'ordine è delle aperture.

**Dalla A alla Z** (si apre toccando il campo)
- Col campo toccato e vuoto, al posto delle raccolte c'è l'elenco alfabetico e viene la tastiera. Scrivendo, è la ricerca di
  oggi (le app come icone sopra il riquadro, il resto nel riquadro). La X del campo riporta alla A–Z. Indietro, con qualcosa
  di scritto, abbassa la tastiera come oggi; a campo vuoto riporta alle raccolte, cursore e tastiera insieme; dalle raccolte
  chiude l'elenco. Far scorrere la A–Z abbassa la tastiera ma tiene il cursore, così la A–Z resta.
- Il riquadro: un vetro solo, quello dei risultati (`readable`). Comincia 10 dp sotto il campo e finisce 12 dp sopra la
  tastiera o in fondo. Largo come il campo, angoli `ROUND` 24, sfumature di 44 dp. Quando si scrive diventa il riquadro dei
  risultati senza spostarsi.
- Le righe: icona `AppMark` (40 dp, piatta) in L1, nome `Type.Body` in L2, alte 56 dp, col filo dei risultati tra l'una e
  l'altra.
- Le lettere: intestazioni `Type.Small` Medium in `soft` su L1, 20 dp sopra (8 per la prima) e 8 sotto, come «Contatti».
- L'indice: una colonna larga 24 dp sul bordo destro dentro il riquadro, che finisce 8 dp prima del contorno; lettere
  `Type.Label` in `soft`, centrate in altezza tra le sfumature; solo le lettere che hanno app, più «#» in fondo; se a 16 dp
  l'una non ci stanno, una sì e una no, con «•» al posto delle saltate. Prende il dito su 32 dp di larghezza (i nomi finiscono
  prima). Un dito che scende lì scorre le lettere e non l'elenco: salta con `requestScrollToItem` (non `scrollToItem`, che un
  dito già giù rifiuta) e dà un colpo leggero (`SegmentTick`) a ogni lettera nuova; alla prima lettera la tastiera scende.
  Niente bolla con la lettera, come sull'iPhone.

**Stati.** Una raccolta senza app non c'è; l'elenco non è mai vuoto (c'è almeno Impostazioni). Premuto: si stringono le icone
e il quadratino, il vetro no. Senza permesso: non serve, le app le dà `LauncherApps`.

**TalkBack.** Il nome della raccolta si legge per primo ed è un'intestazione: «Strumenti, 12 app» / «Tools, 12 apps». Poi le
icone, coi loro nomi. Poi il quadratino: «Apri Strumenti: altre 9 app» / «Open Tools: 9 more apps». Nella A–Z ogni lettera è
un'intestazione; l'indice è nascosto a TalkBack.

**Caratteri grandi.** I nomi seguono `nameScale`, fino a 1,3 volte, su una riga. I riquadri non cambiano. Le righe della A–Z
crescono fino al 200%.

### 1.3 Lo spazio privato (in tutti e due gli elenchi)

**Dove:** nell'elenco di sempre, in fondo alla griglia; nelle raccolte, dopo «Altre»; nella A–Z, dopo la Z.

**Nelle due griglie** è un vetro della Home (`OnHome`, con il velo dove c'è), da 12 a 399 dp, con angoli di 30 dp, 32 dp
sotto l'ultima cosa sopra.
- **Chiuso:** alto 64 dp. A sinistra `Mark.Lock` da 22 dp in `ink`, a 20 dp dal bordo del vetro. Poi «Spazio privato» /
  «Private space» in `Type.Head`, 12 dp dopo il segno. A destra, a 12 dp dal bordo, una `PillButton` quieta (piatta su
  `hint`, perché è dentro un vetro): «Sblocca» / «Unlock».
- **Aperto:** la stessa riga in cima, con `Glyph.Unlock`. A destra «Blocca» / «Lock», e prima un `RoundButton` con
  `Mark.Gear` («Impostazioni dello spazio privato» / «Private space settings»), solo se Android offre quella pagina. Sotto, 12
  dp più giù, le sue app in quattro colonne, le stesse dell'elenco sopra (x = 18 + k·93,75), così le icone stanno in colonna
  con quelle di sopra. Icone S piatte, nomi come in una cartella aperta, 20 dp in fondo. Senza app: «Ancora nessuna app qui»
  / «No apps here yet», in `Type.Small` `soft`.
- **Sblocca:** Android chiede PIN o impronta. Finché non risponde la parola della pillola è al 40% (`WAITS`). Poi il vetro
  cresce con `Motion.makeRoom` (0,8, 480) e le icone arrivano con `STAND` 220 ms. Se l'utente annulla, la pillola torna
  com'era.
- **Blocca:** le icone vanno via con `STAND` e il vetro si richiude con `makeRoom`, senza aspettare Android.
- **Nella A–Z:** un'intestazione «Spazio privato», una riga col lucchetto (`MarkTile(Mark.Lock)`) e «Sblocca» in fondo alla
  riga. Aperto, le sue app in righe dalla A alla Z, senza lettere.

**Quando non c'è niente:** se Android non dà il permesso (`ACCESS_HIDDEN_PROFILES`) o myGlass non è la Home; se lo spazio
privato non c'è; se Android dice di nasconderlo quando è bloccato. Nascosto così, si apre scrivendo «spazio privato» nella
ricerca, con una riga «Apri lo spazio privato» / «Open the private space» (decisione 3, come Launcher3).

**Mai:** in «Più usate», in «Nuove» o nelle raccolte; in `opened.json`, nelle copie o nel log; sulla Home (niente «Aggiungi
alla Home», e non si trascina fuori dalla sezione).

**Nella ricerca:** le sue app ci sono solo da sbloccato, col distintivo del profilo che dà Android.

**TalkBack:** la riga è un'intestazione, «Spazio privato, bloccato» / «… sbloccato». La pillola dice «Sblocca lo spazio
privato» / «Unlock the private space», e così «Blocca…».

**Caratteri grandi:** se non ci sta, la pillola va sotto il titolo (la regola `NARROW`).

## 2. La plancia della stanza (cerco «cucina»)

**Quando c'è.** Quando quello che si scrive somiglia al nome di una stanza che dà la porta v2, con le stesse regole di
confronto dei nomi delle cose. Una sola plancia, per la stanza trovata meglio (prima il nome intero, poi il più corto). Le
altre stanze trovate sono righe normali, con `Mark.House`, «Bagno ospiti» e sotto «2 luci accese · 4 cose»; un tocco su una di
loro porta la plancia su quella stanza. Sta nel gruppo «Casa», al posto delle righe delle cose di quella stanza; le cose di
altre stanze trovate per nome restano righe sotto, 20 dp più giù. Con Casa spenta, o con una Plancia più vecchia, la ricerca è
come oggi.

**Vetro:** nessuno nuovo. Tutto sta nel vetro dei risultati, senza un fondo per la plancia (sarebbe un pannello nel pannello).

**Dall'alto**
1. L'intestazione «Casa», come oggi.
2. Il nome della stanza, **«Cucina»**, in `Type.Section` (22 sp), su L1, 8 dp sotto l'intestazione. Subito sotto, in
   `Type.Small` `soft`, al massimo due righe, il riassunto: «2 luci accese · 21,5 °C · Musica in pausa» / «2 lights on ·
   21.5 °C · Music paused». Al più tre parti, in quest'ordine: luci, prima temperatura (sensore o clima), musica.
3. 12 dp, poi la **barra delle luci**, se nella stanza ce n'è almeno una.
4. 8 dp, poi la **barra della musica**, se c'è una cassa.
5. 12 dp, poi le **tessere** delle altre cose. Oltre sei tessere: «Mostra altri», come oggi.

**La barra delle luci** (una capsula che è anche un cursore)
- Misure: da x 26 a 385 dp (comincia 8 dp prima di L1, così il disco sta sulla colonna dei segni; larga 359 dp); alta 56 dp,
  angoli di 28; il binario è `ink` al **9%** su ogni tema, non `hint`: nei temi chiari il 6% su una barra così larga sparisce
  al sole (punto 52 di `estetica.md`).
- Riempimento: `lamp` da sinistra, col bordo dritto, tagliato dalla capsula. Accese, è largo 56 dp + luminosità ×
  (larghezza − 56 dp), cioè copre sempre il disco; spente, è 0. La luminosità è la media delle luci accese; una luce che non
  si regola conta 100.
- Disco (il tasto acceso/spento): 40 dp, a 8 dp dai bordi della capsula, con `Mark.Lamp` da 22 dp. Spente: fondo `ink` al 9%
  sopra il binario, segno in `ink`. Accese: fondo `onLamp` al 9%, segno in `onLamp`.
- Testi: in L2 «Luci» / «Lights» in `Type.Body` SemiBold, e sotto, in `Type.Small`, «3 di 4 accese» / «3 of 4 on», «Tutte
  spente» / «All off» o «Tutte accese» / «All on». Con una luce sola, il suo nome e «Accesa»/«Spenta». A destra, a 16 dp
  dalla fine, la percentuale («60%»), in `Type.Body` Medium con cifre tabellari. Il testo si disegna due volte: in `ink` (il
  dettaglio in `soft`), poi ritagliato sul riempimento in `onLamp`. Così cambia colore dove passa l'oro, solo nel disegno.
- Tocchi:
  - un tocco sul disco accende tutte le luci (se sono tutte spente) o le spegne tutte (se ce n'è anche una accesa); un tocco
    solo, perché le luci non sono `twice`;
  - un tocco sul resto della barra non fa niente;
  - un dito che va **di lato** oltre lo slop regola la luminosità (come `Slider`, `awaitHorizontalTouchSlopOrCancellation`),
    anche se è partito dal disco; si muove di quanto si muove il dito, senza saltare dove tocca; in su o in giù scorre
    l'elenco;
  - portata a 0 le spegne; tirata da spente le accende a quel valore, almeno 1%;
  - il valore parte **quando il dito si alza**: un solo `act` per la stanza; con TalkBack (`setProgress`) parte 600 ms dopo
    l'ultimo cambio;
  - se nessuna luce si regola, la barra non si trascina e non mostra la percentuale; il riempimento è pieno se ce n'è una
    accesa.
- Stati:
  - inviato: il riempimento resta dove l'ha lasciato il dito, e il dettaglio dice «Regolo…» / «Adjusting…» («Accendo…» e
    «Spengo…» di `Verb.doing` per il disco); torna a «3 di 4 accese» quando la fonte risponde;
  - esito diverso o nessuna risposta entro 10 s: il riempimento torna al vero con `Motion.Arrive` (0,78, 380), e il dettaglio
    dice per 4 s la parola dell'esito (`Outcome.word`);
  - un comando ancora in corso: non parte niente, la barra torna al vero e il dettaglio dice «Un momento» per 1,5 s
    (`OneCall`);
  - arrivata o cambiata da meno di 0,5 s, o con qualcosa intorno appena andato via: il dito non vale (`Press`, `Calm`);
  - luci non disponibili: tutto al 40%, nessun gesto, «Non disponibili».
- Movimenti: il riempimento segue il dito solo nel disegno; acceso o spento dal disco, il riempimento va con `Arrive`, e il
  fondo del disco sfuma in 150 ms; il disco premuto si stringe a 0,94 con la molla (0,6, 700) del tasto delle righe di casa;
  colpi leggeri: `ToggleOn`/`ToggleOff` sul disco, `SegmentTick` ogni 10%.
- TalkBack: la barra è un cursore «Luminosità» / «Brightness», da 0 a 100 a passi di 5, con stato «60 per cento, 3 di 4
  accese»; il disco è un tasto: «Spegni le luci di Cucina» / «Turn off the lights in Cucina», o «Accendi…».
- Caratteri grandi: la barra cresce quanto il testo più 16 dp. Se il riquadro è più stretto di `NARROW`, la percentuale va nel
  dettaglio («3 di 4 accese · 60%»).

**La barra della musica:** uguale, con queste differenze. Il disco ha Play o Pausa, e fa play o pausa. Il riempimento è il
volume: `accent` mentre suona, `ink` al 24% in pausa (il volume si vede, ma non è «acceso"); sopra si scrive `onAccent`. Testi:
«Musica» / «Music», e sotto «In riproduzione · Cassa cucina» / «Playing · Kitchen speaker», o «In pausa»; se la porta li dà,
titolo e artista al posto del nome della cassa. TalkBack: cursore «Volume». Con più casse nella stanza, la barra è per la prima
che suona (o la prima); le altre sono tessere.

**Le tessere** (le altre cose della stanza)
- Misure: due colonne da 175,5 dp, 8 dp tra loro, a partire da x 26; alte almeno 64 dp, quelle della stessa fila alte uguali;
  angoli di 18 dp (quelli della riga accesa), fondo `hint`; disco da 40 dp a 8 dp dal bordo, cioè su L1; nome in L2,
  `Type.Small` SemiBold, al più due righe; stato sotto, `Type.Small` `soft`, una riga; per i sensori il valore è in `ink`
  («21,5 °C»).
- Ordine: prima quelle che vanno guardate (aperte, sbloccate, allarme scattato, inceppate), così si vedono anche a plancia
  chiusa; poi le luci (una tessera per luce solo se sono almeno due), le altre casse, i ventilatori, le tapparelle, il clima,
  prese e interruttori, scene, script e pulsanti, e in fondo le cose che si guardano soltanto.
- Il disco dice lo stato, con un significato per ogni colore: `ink` al 9% a riposo (spento, chiuso, fermo); `lamp` con il
  segno in `onLamp` una luce accesa; `accent` con `onAccent` un'altra cosa accesa o al lavoro; `ink` pieno con il segno in
  `onInk` da guardare; non disponibile: tutto al 40%, niente tocchi.

**Cosa fa un tocco** (vale `ThingKind.verbs`, mai un verbo della fonte)

| Cosa | Tocco | Tenuta premuta |
|---|---|---|
| Luce | accende o spegne | se si regola, una barra della luce solo per lei, sotto la sua fila (`makeRoom`); va via tenendola di nuovo, toccando un'altra tessera o cambiando il testo |
| Ventilatore, robot | acceso/spento; parte/torna alla base | — |
| Cassa (non nella barra) | play o pausa | la barra del volume sotto la sua fila |
| Tapparella | apre se è chiusa o si chiude, chiude se è aperta o si apre, ferma se si muove; un segno da 16 dp in fondo alla tessera (Su, Giù, Ferma, in `soft`) dice quale | — |
| Presa, interruttore, clima, scena, script, pulsante (`twice`) | il primo tocco fa il disco `accent` con `Glyph.Check` e lo stato «Conferma» in `ink` SemiBold; il secondo esegue, con i tempi del tasto delle righe di oggi | — |
| Porta, cancello, garage, serratura, allarme, sensore, altro | **mai un comando**: apre Plancia su di lei se la porta dà `opens`, se no niente, nemmeno l'effetto del tocco | — |

Valgono le regole delle righe di casa: un tocco va con `Press` e `Calm`, uno alla volta («Un momento»). Mentre lavora il segno
è al 40% e lo stato dice `Verb.doing`. Premuta, la tessera si stringe a `WIDGET_GIVES` 0,97 con `Give`.

**Movimenti:** la plancia arriva con una dissolvenza `STAND` di 220 ms, mai scivolando. «Mostra altri» apre con `makeRoom`.

**Tasto Vai:** la plancia non si evidenzia mai (`marked`) e non comanda niente. Vai apre la stanza in Plancia se la porta dà
`opens`; se no abbassa la tastiera e basta.

**TalkBack:** il nome della stanza è un'intestazione («Cucina, 2 luci accese su 4»); le tessere sono tasti che dicono nome,
stanza, stato e cosa fanno («Spegni Faretto bacheca, accesa»); quelle che si guardano soltanto si leggono come testo.

**Caratteri grandi:** se il riquadro è più stretto di `NARROW`, le tessere vanno su una colonna.

**Testi nuovi:** Luci / Lights; %d di %d accese (con i plurali) / %d of %d on; Tutte accese / Tutte spente — All on / All off;
%d luci accese / Luci spente — %d lights on / Lights off; Musica / Music; Regolo… / Adjusting…; Luminosità / Brightness;
Volume / Volume; Accendi le luci di %s / Spegni le luci di %s — Turn on the lights in %s / Turn off the lights in %s; Niente
di raggiungibile ora / Nothing reachable right now. Gli stati delle cose usano le parole che ci sono già in `HouseWords`.

## 3. La persona (scrivo un nome che è anche una persona di Home Assistant)

**Dove:** la prima riga del gruppo «Contatti», sopra i contatti. Due persone trovate fanno due righe; contano nelle tre righe
del gruppo. Se l'elenco della casa non è in memoria la riga arriva tardi e va in fondo ai risultati (regola di
`Search.aside`): succede alla prima ricerca dopo dieci minuti.

**La riga** (alta come le altre, 58 dp)
- In L1 il volto: se un solo contatto ha tutte le parole del nome della persona, la sua foto (`Picture`); altrimenti le
  iniziali (`Initials`, con i colori del punto 4).
- In L2 il nome, in `Type.Body`; sotto, in `Type.Small`, il segno del posto (`Mark.House` per casa, Segnaposto per il resto,
  14 dp, in `ink`), poi **dove** in `ink` Medium, poi **da quando** in `soft`: «A casa · da 2 ore» / «At home · for 2 hours».
  Fuori: «Fuori casa · da 20 min» / «Away · for 20 min». Una zona: il suo nome, «Lavoro · da 3 ore».
- In fondo la **Freccia**, in un `Do` da 40 dp su `hint`. Apre la mappa del telefono con `geo:lat,lon?q=lat,lon(Nome)`, cioè
  l'app che l'utente ha per le mappe, come Vela. Non c'è se manca la posizione o se nessuna app apre `geo:`. TalkBack:
  «Indicazioni per raggiungere Giulia, con Vela» / «Directions to Giulia, with Vela».
- Da quando: meno di un'ora «da N min»; meno di un giorno «da N ore»; poi «da N giorni». Si legge quando si cerca e quando la
  casa si rilegge (ogni 30 s, mentre la riga è in vista).

**Tocchi:** la riga apre il contatto, se c'è; se no apre la persona in Plancia, se la porta dà `opens`; altrimenti si legge
soltanto. **Vai non apre mai la persona**, né la mappa: va al contatto.

**Stati**

| Caso | Cosa dice | Freccia |
|---|---|---|
| Posizione vecchia (più di un'ora dall'ultimo aggiornamento) | «… · aggiornata 3 ore fa» / «… · updated 3 hours ago», in `soft` | sì |
| Interruttore di Plancia spento (lo stato di partenza) | «Plancia non dice dove si trova» / «Plancia doesn't say where they are» | no |
| Posizione sconosciuta | «Posizione non nota» / «Location unknown» | no |

**Mai:** posizione su disco, nel log o nelle copie; in memoria al più 10 minuti. Nessun movimento suo: arriva come le righe
lente. TalkBack: «Giulia, a casa da 2 ore», e la Freccia come tasto a parte. Coi caratteri grandi il testo va a capo e la
Freccia resta in fondo, come i tasti `Do`.

## 4. I contatti

La riga di oggi è già pulita, ed è la base. Niente bagliori né effetti. Tre cambi:
1. **Ogni persona ha il suo colore, al posto delle iniziali grigie.** È un colore di `palette`, scelto dalla chiave del
   contatto (`key`) e sempre lo stesso. Il disco è quel colore al 18% sui riquadri chiari e al 24% su quelli scuri; le
   lettere sono dello stesso colore, schiarito o scurito finché stacca 4,5:1 dal disco. Non è un segno (la regola «i segni
   nel colore del testo» resta): fa le veci di una foto, e le foto hanno i loro colori. Le foto restano com'erano, col filo
   di 1 dp al 12%.
2. **Il dettaglio dice di che numero si tratta:** «Cellulare · 333 123 4567». L'etichetta la dà Android, tradotta:
   `Phone.getTypeLabel`.
3. **Il resto resta com'è:** volto da 40 dp in L1, nome `Type.Body` in L2, alte 58 dp; i due `Do` (Scrivi e Chiama, 40 dp su
   `hint`, 12 dp tra loro); sulla riga evidenziata il disco tiene il suo fondo.

Senza permesso, come oggi la riga «Cerca anche nei contatti». Premuto: il fondo della riga accesa. Nessun testo nuovo.

## 5. Le icone delle app da scaricare

**Dove:** solo nel gruppo «Da scaricare» della ricerca.

**Com'è**
- Al posto della lettera di `ToFetch` c'è l'icona vera dell'app.
  - Misura 40 dp (`MARK`), nella forma scelta (`Shaped.icon`).
  - Si disegna come un'icona vecchia di un'app installata, con le regole di `IconArt`: placca, tessera propria, tessera
    piena, disco.
  - È piatta, senza vetro e senza ombra, come `AppMark`: sta dentro il vetro dei risultati, anche nei temi con le icone di
    vetro.
- Nessun segno di scaricamento: lo dice il nome del gruppo, e in fondo alla sua riga c'è già il negozio.
- Sulla riga evidenziata l'icona resta com'è: è un'icona, non un segno.
- Senza icona nel pacchetto:
  - la prima lettera dentro la stessa forma delle icone, non più nel quadrato con angoli di 12;
  - fondo `hint`, lettera in `Type.Head`, colore `soft`;
  - tiene il fondo anche sulla riga evidenziata, come le iniziali di un contatto (oggi `ToFetch` lo perde).
- Arrivo dell'icona: la riga è la stessa dal primo fotogramma, con la lettera. L'icona compare al suo posto con una
  dissolvenza `Motion.STAND` (220 ms), e niente si sposta.
- TalkBack: come oggi, l'immagine non si legge. Caratteri grandi: niente cambia (`MARK` è fisso).

**Dati**
- Le prende `tools/fdroid/make_list.py` (workflow «F-Droid list») dall'indice di F-Droid, insieme all'elenco: stesse app,
  stesso ordine di `fdroid.tsv`.
- Formato: quadrate da 112 px, WebP con trasparenza, qualità circa 80. Un file solo o una cartella, non compressi una seconda
  volta nell'APK (`noCompress`). 112 px sono nitidi fino a 2,8x: un Pixel alla risoluzione di partenza disegna a 2,625x; a
  piena risoluzione (3,5x) si ingrandiscono del 25%, ed è da guardare sul telefono.
- Quante: le prime N di `fdroid.tsv`, le più conosciute, dove cade quasi ogni ricerca. N è una costante dello script, e lo
  script scrive in fondo quanti MB sono venuti. Il direttore consiglia 1.500, circa 7–8 MB; tutte e 5.140 sarebbero circa
  25 MB (l'APK di debug di oggi pesa 30,6 MB). Si sceglie dopo la misura (decisione 2). Le app oltre N restano con la lettera.
- Licenze: ogni icona è della sua app e ne ha la licenza. Un file generato in `licenses/`, con pacchetto, licenza e sorgente
  di ogni icona, e una riga nella pagina Licenze. Alcuni nomi e loghi sono marchi dei loro proprietari: va detto lì.
- Memoria: le icone si leggono fuori dal main thread, alla misura del disegno, e solo quelle in vista, al più 40. Se ne
  vanno un minuto dopo la ricerca, come i volti dei contatti. La pagina Misure non le conta.
- Le categorie di F-Droid ci sono già in `fdroid.tsv`: le righe delle categorie in cima, e per ogni app i loro numeri.

## 6. La riga del web

### 6a. L'icona del browser

**Il segno** è l'icona vera del browser predefinito, `AppMark` dell'app che `webSearch()` trova: piatta, nella forma scelta. Si
legge dal telefono, quindi nel pacchetto non c'è nessun logo di altri. Se il browser non ha un'icona nell'elenco delle app, si
usa `Mark.Globe` come oggi.

**Testi:** il titolo resta «Cerca “x” sul web» / «Search “x” on the web». Il dettaglio dice dove cerca e con cosa: se il browser
prende le parole da sé (`asks`), «Con Vanadium» / «With Vanadium»; se no, «duckduckgo.com, con Vanadium» / «duckduckgo.com,
with Vanadium».

**Altri browser:** si vede solo la riga del predefinito. Se ci sono altri browser (o app che prendono `ACTION_WEB_SEARCH`),
sotto c'è «Mostra altri», che apre una riga per ognuno, con la sua icona: «Cerca con Firefox» / «Search with Firefox», e sotto
«col suo motore di ricerca» / «with its own search engine», oppure «duckduckgo.com». Niente righe per i motori senza un'app:
niente loghi nel pacchetto, e un globo per ogni motore sarebbero righe tutte uguali.

**Senza browser:** la riga non c'è, come oggi. **Il resto non cambia:** tasto Vai, segno sulla riga evidenziata, TalkBack
(«Apre Vanadium»).

### 6b. I primi risultati dal web

L'utente ha detto sì a internet, solo per questo. La domanda era: «Posso dare a myGlass il permesso di usare internet solo per
mostrarti i primi risultati del web, quando tocchi "Mostra risultati dal web"? Quello che hai scritto andrebbe a DuckDuckGo e a
Wikipedia.» La risposta: «Sì, procedi» (26 dicembre 2026).

**Il permesso**
- `INTERNET` va nel manifest, ma lo usa un punto solo: una classe che fa le richieste di questo blocco e nient'altro.
- Cambiano insieme:
  - il commento in cima al manifest («No INTERNET permission, on purpose…»);
  - la regola «Niente permesso INTERNET» in `CLAUDE.md` (quella in `.claude/compiti/comune.md` la cambia il coordinatore);
  - la promessa della pagina «Ricerca», `search_private`, che oggi dice che quello che si scrive esce dal telefono solo aprendo
    un risultato. Diventa: «Quello che scrivi resta qui: non viene salvato, ed esce solo quando apri un risultato in un’altra
    app o tocchi “Mostra risultati dal web”, che lo manda a DuckDuckGo e a Wikipedia. I messaggi che legge non li salva e non
    li manda a nessuno.» / «What you type stays here: it is not saved, and leaves only when you open a result in another app,
    or touch “Show results from the web”, which sends it to DuckDuckGo and Wikipedia. The messages it reads are not saved, and
    are sent to nobody.»;
  - il README: la riga «**No root, no ADB, no network permission.**» diventa «**No root, no ADB. The network only for the web
    results you ask for with a touch.**»; la sezione Permissions, che comincia con «myGlass has no access to the network.»,
    comincia con «myGlass uses the network for one thing only: when you touch “Show results from the web”, it sends what you
    typed to DuckDuckGo and Wikipedia and shows their first results. Nothing else leaves the phone.»
- F-Droid potrebbe segnare myGlass con l'anti-funzione NonFreeNet per DuckDuckGo (Wikipedia è libera): da sapere prima del
  rilascio.

**Dove**
- È un gruppo a sé, `Group.FromWeb`, l'ultimo di tutti (dopo i negozi), con la sua riga in `Search.source`.
- Nella pagina «Ricerca» c'è un interruttore «Risultati dal web» / «Results from the web». È acceso di partenza (la riga non
  manda niente finché non la si tocca), e spento toglie la riga. Sotto: «Suggerimenti e risposte di DuckDuckGo e Wikipedia,
  solo quando li chiedi con un tocco» / «Suggestions and answers from DuckDuckGo and Wikipedia, only when you ask with a
  touch».
- È separato da tutto il resto: si toglie spegnendo la sua fonte.

**1) Prima del tocco** (sempre così, a ogni testo nuovo)
- Una riga sola: `MarkTile(Mark.Globe)`, titolo «Mostra risultati dal web» / «Show results from the web».
- Sotto il titolo, sempre (è onesto dirlo ogni volta): «Manda “x” a DuckDuckGo e a Wikipedia» / «Sends “x” to DuckDuckGo and
  Wikipedia».
- Il tasto Vai non la apre mai (`byGo`), e la riga non si evidenzia.
- Finché non la si tocca, non si chiede niente a nessuno.

**2) Al tocco**
- Tre richieste insieme, e nessun'altra:
  - suggerimenti di DuckDuckGo: `https://ac.duckduckgo.com/ac/?q=…&type=list&kl=…`, l'indirizzo che DuckDuckGo dà ai browser
    (OpenSearch); `kl` è paese-lingua del telefono (es. `it-it`), o `wt-wt` se non si sa;
  - risposta pronta di DuckDuckGo: `https://api.duckduckgo.com/?q=…&format=json&no_html=1&no_redirect=1&skip_disambig=1&t=myglass`
    (i suoi termini chiedono `t` col nome dell'app, e di citare DuckDuckGo e la fonte: sulla sua scheda «DuckDuckGo · <fonte>»).
    Servono Heading, AbstractText, AbstractSource, AbstractURL, Image (un percorso da mettere dopo `https://duckduckgo.com`),
    Answer, Definition;
  - Wikipedia, in italiano se il telefono è in italiano, se no in inglese:
    `https://<it|en>.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrsearch=…&gsrlimit=3&prop=pageimages|description|extracts|info&piprop=thumbnail&pithumbsize=240&exintro=1&explaintext=1&exsentences=2&exlimit=3&inprop=url`.
    Le pagine arrivano senza ordine: si ordinano per `index`, l'ordine della ricerca. L'indirizzo da aprire è `fullurl`. 240 px
    bastano per i 72 dp della scheda; per le righe da 40 dp la stessa immagine si riduce.
- Poi le immagini, al più 4, da `duckduckgo.com` e da `upload.wikimedia.org` o `thumb.wikimedia.org` (sempre sotto
  `/wikipedia/`: dal 26 dicembre 2026 Wikipedia dà le miniature anche dal secondo, trovato dall'agente del web). Le parole
  `utm_*` che Wikipedia aggiunge agli indirizzi si tolgono prima di chiedere.
- Come si chiede: `User-Agent` «myGlass/<versione> (+https://github.com/SirioNero/myGlass)»; niente cookie, nessuna cache su
  disco (`useCaches = false`); nessuna libreria nuova, bastano `HttpsURLConnection` e `org.json`; 5 secondi in tutto, e allo
  scadere si mostra quello che è arrivato.
- Mentre aspetta: la stessa riga, col titolo al 40% (`WAITS`), e sotto «Chiedo a DuckDuckGo e a Wikipedia…» / «Asking
  DuckDuckGo and Wikipedia…».

**3) Il blocco.** Prende il posto della riga, in fondo a tutto: niente di quello che sta sopra si sposta. In cima
l'intestazione «Dal web» / «From the web», in `Type.Small` Medium `soft` come gli altri gruppi; in fondo alla stessa riga
«DuckDuckGo · Wikipedia», in `soft`. Poi tre cose, in quest'ordine.

a) **La risposta pronta**, una sola e solo se c'è.
- Chi la fa, in quest'ordine (c'è sempre una scheda sola). Il riassunto di DuckDuckGo viene quasi sempre dalla Wikipedia
  inglese, anche con `kl=it-it`, e «Rome» e «Roma» sono due indirizzi diversi: confrontare gli indirizzi non basta.
  1. Se AbstractSource di DuckDuckGo è «Wikipedia» (in qualsiasi lingua) e Wikipedia nella lingua del telefono ha trovato
     almeno una pagina, la fa la prima pagina di Wikipedia (titolo, descrizione, estratto, miniatura), e il riassunto di
     DuckDuckGo non si mostra.
  2. Se AbstractSource è un'altra fonte, o c'è una risposta breve (Answer) o una definizione (Definition), la fa DuckDuckGo;
     sotto, le pagine di Wikipedia restano righe.
  3. Se DuckDuckGo non ha niente, la fa la prima pagina di Wikipedia.
  4. Se Wikipedia non ha niente e DuckDuckGo ha un riassunto da Wikipedia, la fa DuckDuckGo.
- È una scheda senza fondo, come una riga alta.
- L'immagine: 72×72 dp su L1, angoli di 12, filo di 1 dp all'inchiostro 12% (come `Picture`), tagliata al centro. Se non c'è,
  al suo posto `MarkTile(Mark.Paper)` da 40 dp, e il testo comincia in L2.
- Il testo, 12 dp dopo l'immagine, dall'alto: il titolo (Heading, o il titolo della pagina), `Type.Head`, una riga; la riga
  che descrive (la descrizione di Wikipedia, o Definition), `Type.Small` `soft`, una riga; l'estratto, `Type.Small` `ink`, al
  più tre righe coi tre puntini; in fondo la fonte, `Type.Label` `soft` («Wikipedia», o quello che dice AbstractSource).
- Se DuckDuckGo dà una risposta breve (Answer), quella sta in `Type.Section` (22 sp) al posto del titolo.
- Spazio di 12 dp sopra e sotto.
- Un tocco apre AbstractURL, o la pagina, nel browser. La scheda si accende come una riga (`Touched`, fondo dell'inchiostro
  al 14%).

b) **Le pagine di Wikipedia**, al più 3, senza quella già nella scheda. Righe come le altre: in L1 la miniatura da 40 dp con
angoli di 12, o `MarkTile(Mark.Paper)` se non c'è; il titolo in `Type.Body`; sotto la descrizione in `Type.Small` `soft`. Un
tocco apre la pagina nel browser.

c) **I suggerimenti**, al più 4, senza quello uguale al testo scritto.
- In L1 `MarkTile` con la Lente (segno nuovo, sul quadrato di 24 con la linea di sempre, `LINE` 1,6 dp).
- Il suggerimento sta su una riga: la parte già scritta in Regular, il resto in SemiBold.
- In fondo alla riga un `Do` (40 dp su `hint`) col segno Riempi, nuovo (una freccia in alto a sinistra, ↖), che si chiama
  «Scrivi nel campo» / «Put in the field». Mette il suggerimento nel campo: la ricerca riparte da sé, e il blocco torna alla
  riga del tocco.
- Un tocco sulla riga cerca quel suggerimento nel browser, come fa la riga del web.

**Le immagini.** Ogni posto c'è dal primo fotogramma: il riquadro vuoto col suo filo, e l'immagine ci compare con `STAND`
(220 ms). Si leggono fuori dal main thread, alla misura del disegno (72 o 40 dp), al più 10, solo in memoria, e se ne vanno
un minuto dopo la ricerca, come i volti dei contatti. Mai su disco e mai nel log, e lo stesso per il testo scritto, gli
indirizzi e i titoli.

**4) Stati**
- Nessuno ha risposto niente: una riga «Niente dal web per “x”» / «Nothing from the web for “x”», in `soft`.
- Nessuna risposta in 5 s, o niente rete: «Il web non risponde» / «The web isn't answering», con una pillola quieta «Riprova» /
  «Try again».
- Il testo cambia: il blocco torna subito alla riga del tocco, e le richieste in corso si lasciano andare. Mai una richiesta a
  ogni lettera.
- La ricerca si chiude: va via tutto.
- Caratteri grandi: le righe crescono; la scheda tiene l'immagine a 72 dp e il testo va a capo.
- TalkBack: la riga del tocco è un tasto, «Mostra risultati dal web: manda il testo a DuckDuckGo e a Wikipedia»; la scheda si
  legge come titolo, descrizione, estratto e fonte, e si apre; i suggerimenti hanno l'azione in più «Scrivi nel campo».

**5) Testi nuovi**, in `values/` e `values-it/`: Risultati dal web / Results from the web; Suggerimenti e risposte di
DuckDuckGo e Wikipedia, solo quando li chiedi con un tocco / Suggestions and answers from DuckDuckGo and Wikipedia, only when
you ask with a touch; Mostra risultati dal web / Show results from the web; Manda “%1$s” a DuckDuckGo e a Wikipedia / Sends
“%1$s” to DuckDuckGo and Wikipedia; Chiedo a DuckDuckGo e a Wikipedia… / Asking DuckDuckGo and Wikipedia…; Dal web / From the
web; Niente dal web per “%1$s” / Nothing from the web for “%1$s”; Il web non risponde / The web isn't answering; Riprova / Try
again; Scrivi nel campo / Put in the field.

## Da guardare sul telefono vero

- **Raccolte:** sulla foto vera dell'utente, vetro o velo, e se i nomi si leggono con l'alone; lo scorrimento con 8–10 vetri in
  vista; nella pagina Misure, «Memoria in uso» prima e dopo (non devono nascere icone di misure nuove con la Home 4×6); quante
  app finiscono in «Altre» con le sue app vere.
- **A–Z:** l'indice delle lettere col pollice, i colpi leggeri, la tastiera che scende scorrendo.
- **Spazio privato,** su GrapheneOS con uno spazio vero: la richiesta di Android dopo «Sblocca», il blocco automatico,
  l'opzione «nascondi», e che nessuna sua app compaia in «Più usate», «Nuove» o nelle raccolte.
- **Plancia della stanza:** trascinare la barra col pollice mentre il riquadro scorre (vince il verticale); il valore che parte
  all'alzata e il tempo di risposta di Home Assistant; l'oro sui temi chiari al sole, e il binario al 9%; TalkBack sul cursore.
- **Persona:** che la Freccia apra Vela (o Organic Maps, OsmAnd) con le indicazioni, e quanto è fresca la posizione.
- **Contatti:** i colori delle iniziali in tutti i nove temi, e su una Home girata.
- **App da scaricare:** se le icone a 96 px, mostrate a 40 dp (105 px), sono nitide.
- **Web:** l'icona di Vanadium, e se Vanadium prende le parole da sé (`ACTION_WEB_SEARCH`), così il dettaglio dice «Con
  Vanadium».

## Dopo: le 5 cose che oggi tengono myGlass più lontano dal livello che l'utente vuole

Viste dal direttore artistico nelle foto della Preview di d303645 (in `coord/cinque-cose.jpg` della scratchpad della sessione
del 26 dicembre); fuori dalla 0.7, da scegliere con l'utente.
1. Nell'elenco chiaro le icone vecchie sono quadrati bianchi uno accanto all'altro (la placca bianca): servirebbe un fondo del
   loro colore, mai bianco pieno. I temi a tinta (Laguna, Ambra) sono già uniformi.
2. I widget delle altre app arrivano col loro vestito (bianco, grigio, nero, angoli e caratteri loro) e rompono il vetro:
   servirebbero widget di myGlass per agenda e musica, i due più usati. Per l'agenda serve il permesso del calendario.
3. La prima apertura è una pagina di impostazioni piena di testo, non un benvenuto: meglio tre temi grandi da toccare e un
   tasto «Usa myGlass come Home».
4. Le pagine di Aspetto spiegano ogni scelta con un paragrafo grigio: meglio anteprime che cambiano dal vivo e al più una riga.
5. Tenendo premuta un'app la Home dietro si scurisce ma resta nitida, e l'icona resta ferma: andrebbe sfocato lo sfondo e
   sollevata l'icona (attenzione alla memoria: niente immagine grande quanto lo schermo, vedi CLAUDE.md).
