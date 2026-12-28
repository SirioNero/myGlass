# Dopo la 0.8.0

Quello che i lettori della 0.8.0 hanno lasciato per dopo, riletto sul codice di `release/v0.8.0` (a29a53ea) il 28 dicembre 2026:
c'è solo quello che è ancora vero, una volta anche dove l'hanno detto in due. «Occhio» è chi ha guardato le foto delle prove,
«rilettura» chi ha letto il codice. I difetti veri sono anche in `.claude/note/difetti.md`, in una riga.

## Da fare

Prima i più in vista.

1. **Il meno di «Modifica Home» copre la prima lettera** di Oggi, Mese e Agenda senza lastra (Chiaro sopra una foto scura, e la
   Home di chi installa adesso): `minusOf` (`home/Minus.kt`) mette il disco, raggio 11 dp, col centro 4 dp dentro l'angolo, e
   copre 4 dp della «L» di «LUNEDÌ» (dell'Agenda quasi 6). Strade: per un widget nudo il disco 6 dp più in fuori, ma va sui
   punti della cornice accanto (`MinusTest`: 17,8 dp contro 17, nella Home di partenza); o la prima riga di quei tre a 16 dp dal
   bordo, perdendo la riga in comune con la copertina. Decide `estetica`. Occhio, sulle foto (`edit-large`).
2. **Oggi e Mese piccoli non si leggono**: a 2×1, a 1×1 e nella griglia 6×8 etichetta e mese sono alti 5–7 dp (anche nella
   0.7.0). Un'impaginazione per misura: etichetta mai sotto 11 dp, mese mai sotto 12, a una cella solo «MER 23». Le strade sono
   due, e decide l'utente: una parte nuova che si impagina da sé, come `agenda` (`AgendaLayout.Form`), e l'editor non apre più
   Oggi e Mese pezzo per pezzo; o misure per cella nei dati, contro quello che `docs/WIDGETS.md` dice oggi («a widget keeps its
   look at any size»). In tutte e due `docs/WIDGETS.md` da riscrivere, e le copie 0.8.0 di `3-date.json` e `5-month.json` in
   `before/` (`widget.md`). Occhio, sulle foto `oneoff-date-*`.
3. **Il mese di Oggi sta sospeso**: senza lastra 33,1 dp dall'etichetta al numero e 47,6 dal numero al mese (1,44: la regola
   arriva a 1,5), e il mese a 38 dp dalle icone sotto; sulla lastra il fondo è sfalsato di 16 dp da quello di «In riproduzione».
   Con `Base.inset` a 8 dp (`difetti.md`), in `3-date.json` il mese sulla riga dell'ultima di «In riproduzione» o a circa 28 dp
   sotto il numero, e la copia di prima in `assets/widgets/before/`. Occhio, misurato sulle foto.
4. **I testi della pagina «Ricerca»** (occhio, sulle foto): `search_sms_detail` «Chi ti scrive e cosa, da tre lettere in su» /
   "Who wrote and what, once you type three letters" («from the third letter» sembra il terzo messaggio); `find_actions` «Azioni
   delle app» / "App actions", che oggi si confonde con «Dentro le app di musica» (col titolo del gruppo nei risultati; con lei
   cambiano in `.github/preview-release.py` `IN_APPS` e il primo titolo che cerca `photo-used`, o `chats` è `FAIL`, e quello che
   in `chats` e in `sources-off` boccia il gruppo dove non deve esserci non boccia più); senza permesso `find_allow_sms` va su tre
   righe: «Android dirà “inviare”: myGlass li legge e basta»; senza i file
   `search_music_detail` anche: «Le canzoni del telefono: titolo, artista, album» (cambia `SONGS_SAID` di `music-files`);
   l'inglese ricalcato di `grid_moved` («Going back to the previous grid puts everything back.») e `player_refused` («Can’t be
   searched»).
5. **Una parte nuova copre il widget**: «In riproduzione» o «Agenda» aggiunta nell'editor nasce x 0, y 0, larga e alta 1, sopra
   quello che c'è (`newPart` in `widget/Editor.kt`). Dove ci sono altre parti, una striscia in basso: x 0, y 0,55, larga 1, alta
   0,45 (da provare). Occhio, sulle foto (`playing-editor`).
6. **Salvare di nuovo un widget rifà la domanda** dopo un «Non ora»: basta cambiare il colore dell'Agenda o di «In riproduzione»
   (`asks(spec)` in `MainActivity.kt` anche con `screen.tile != null`). Chiedere quando sulla Home arriva una parte che vuole un
   permesso: con un widget nuovo, o in uno che c'era e non l'aveva (`screen.spec`, com'era all'apertura dell'editor). Solo
   all'arrivo del widget, «In riproduzione» o un'Agenda aggiunti a uno già sulla Home non chiederebbero niente fino a un tocco.
   Rilettura, letto.
7. **«Dalla foto» tra due colori quasi pari** (un cielo azzurro e un tramonto pesca): la foto delle prove scurita di 0,3 dà
   #CA9F88 con Android 17 e #94A5C7 con 15. Strade: i pari entro 10 livelli verso il più chiaro, solo tra i gruppi di almeno 16
   livelli (se no un grigio toglie il colore a una foto che ce l'ha); o il colore cercato prima dello scurimento
   (`makeBackdrop`, senza `darkened`). Prima di scegliere: `turned` con 15 e 17, `night.png` e `pale.png` col loro colore, e una
   foto vera. Resta spento finché uno non lo sceglie. Visto in due corse della Preview.
8. **L'Agenda con le lettere grandi** dice «Fino a venerdì 25» senza «Domani» per un impegno di tutto il giorno, su più giorni,
   che comincia domani (`inAgenda` dà `Said.Until`, e `pieces` per lui non guarda `withDay`): in `agendaHours`
   (`widget/Agenda.kt`), con `withDay`, il primo giorno davanti. Rilettura, letto; non in foto.
9. **Da destra a sinistra le ore da sole si leggono al contrario**: «13:00 – 12:30» (`events-themes-right-to-left-domani`).
   Isolarle da sinistra a destra (U+2066…U+2069) dove `Words` le scrive (`events/`, anche per il widget), o
   `TextDirection.ContentOrLtr` dove si disegnano. Visto in foto.
10. **Una lettera nella ricerca può aspettare 2–3 s**, e nessun controllo lo guarda: Android scrive «InputDispatcher: …
    MainActivity (server) spent … ms processing KeyEvent» otto volte nel debug di 198dc034 (passi `library` e `web`, 2088–3166
    ms, anche a metà parola), mai in quello di be98b521. Nella release c'è già nella 0.7.0 con Android 15 (24 righe, in
    `messages`, `house` e `collections`), e nelle corse intere della 0.8.0 ce ne sono 53 con Android 15 (`house` 30,
    `events-more` 9, `house-seen` 8, `players-bad` 3, `players-seen` 2, `events-seen` 1; 2002–3448 ms) e una con la 17
    (`players-seen`). Il tempo fino al fotogramma con le righe misurerebbe soprattutto l'emulatore, che ne disegna uno al
    secondo: meglio un controllo che bocci una riga così di myGlass nel log della release (`InputDispatcher` è già in `NAMING`)
    sopra una soglia presa da queste corse. Occhio, sui log.
11. **Il primo avvio aspetta fino a 2 s** (`holdFirst` in `MainActivity.kt`, `FIRST_HELD` in `ui/Welcome.kt`): nell'emulatore
    «Displayed +2s443ms» (0.7.0: +832 ms), e le schede arrivano dopo comunque. Da misurare sul telefono: se è così, i 2 s non
    servono. Rilettura.

## Piccole

- 1×1 «In riproduzione»: la copertina è centrata, 18 dp sotto le icone della sua riga, e non in cima (`Form.Cover`).
- 4×2: «tardi» resta solo sulla terza riga: `LineBreak.Heading` in `lay` (`playing/Drawing.kt`).
- 1×3 «In riproduzione»: una lastra alta quasi vuota attorno a una copertina di 48 dp, perché segue la lastra del vicino.
- Una cella sulla lastra: la copertina ha `ROUND` 14 dp fisso, non parallelo all'angolo di 20 (`max(4, angolo − margine)`).
- Editor, «Angoli» su un widget di una cella: segna 30 e ne disegna 20; 30 scelto a mano conta come quello di serie.
- Una striscia alta una riga di un'altra app ha angoli di 24,4 dp, una di myGlass 30.
- `Ask` coi tasti uno sotto l'altro: allineati a destra e larghi diversi, 16 dp fuori dalla colonna; meglio larghi quanto lei.
- `playing_refused` va a capo dopo «tocca» (e "tap"): lo spazio che non si spezza anche lì.
- Agenda 2×2 con la lastra, «tre, o due e un giorno»: la riga del giorno chiede 186 dp e ce ne sono 183 (dal bozzetto).
- Agenda 3×2 nuda: ai titoli restano 118 dp, e uno di tre parole si taglia: `TITLE_LEAST` da 90 a 120.
- Agenda e «In riproduzione» scelgono la forma con `TITLE_BASE` (14·l) e `CAPS` (11,6·l): in 2,4·l dp due forme diverse.
- Agenda: la linea si misura sul fondo calcolato (`agendaGround`), non sul vetro vero, più chiaro nei temi scuri.
- `LocalConfiguration` letto in una tessera (`AgendaSource.kt`, `WidgetView.kt`, `HomeSketch.kt`), contro `vetro.md`.
- Le Agende restano in ascolto sotto le pagine di myGlass che coprono la Home (Widget, editor, Aspetto).
- Un'app che tra due brani non dice per un attimo né titolo né artista fa dire subito «Niente in riproduzione» (`toShow`).
- `Players.kt`: `tell()` guarda `over` solo all'inizio; il tasto di mezzo sceglie tra pausa e suona all'arrivo del comando.
- Android chiude myGlass col selettore delle foto aperto su «Di notte»: la foto va al tema del giorno (`again` non ridà `half`).
- Il primo tocco in «Regola» toglie «Trascina per spostare…»: dove la scheda scorre, quello sotto il dito sale (non visto).
- «Segui il telefono» spento da una copia rimessa: `half` resta, perché solo `follow(false)` la azzera.
- Da destra a sinistra il dock di `GlassNow` e le icone di `IconsNow` seguono la pagina, mentre il dock vero va da sinistra.
- Scuro sopra una foto chiara: nella finestra dell'accento l'accento non c'è (i temi scuri senza `turnedAccent`).
- Con «Dalla foto», «Fine» in Modifica Home e «Regola» restano nell'accento del tema.
- `photoAccent` guarda la luce media della foto (`paneOver`), non `veiled()`: su zone chiare o scure può stare sotto 4,5:1.
- Foto che non si legge: «Dalla foto» dà il colore dello sfondo del tema; `photoColour` conta i pixel trasparenti come neri.
- A–Z: la copia sollevata può avere il numero (`DotPlace.List`), la riga il pallino; il commento in `TileMenu.kt` dice di no.
- Cartella grande: mentre arriva un'app le sue mini non hanno pallini (`Arriving`).
- `DotCounts.browsers` si calcola una volta per processo: un browser installato dopo conta quando myGlass riparte.
- `DotsLineTest.kt:26` dice che senza accesso non si sa cosa fa Android coi pallini: `notification_badging` si legge.
- Inglese: «Choose a theme. Change it whenever you like.» è larga 349,8 dp: `LineBreak.Heading` (non visto).
- All'uscita del benvenuto `welcomed()` ricompone Root e la Home mentre la molla parte; `grow()` fa un `Path` a ogni fotogramma.
- Due tocchi svelti su «Usa myGlass come Home» fanno due domande ad Android: `askHome()` guarda solo `going`.
- Nel benvenuto, cambiando tema, il tasto pieno cambia colore di colpo e il resto sfuma in 220 ms (`PillButton`).
- Gli arrivi della ricerca contano anche le righe dietro «Mostra altri» (`arrivals` in `search/Groups.kt`): per mezzo secondo un
  tocco su righe ferme non fa niente. Contare solo quelle mostrate.
- Da destra a sinistra `search/HouseCapsule.kt` scrive il numero a destra e riempie la barra da sinistra: `layoutDirection`.
- La freccia da sola non è in colonna con le × (2,3 dp); al 200% le righe d'azione vanno a 4–6 righe, con l'icona in mezzo.
- I dischi delle iniziali si calcolano su `theme.look.floating`, non sul velo vero (Chiaro girato): `tintOf` in `FaceTint.kt`.
- `Searching.players` resta vero chiusa la pagina: tornando da Android (File) la pagina è portata sul blocco della musica.
- Un'app di musica che spegne da sé il suo servizio perde scelta e concessione: quando torna va riaccesa a mano.
- Le voci di una risposta si leggono intere dal Parcel, bitmap comprese; TalkBack non dice l'arrivo dei brani.
- La frase della pagina sulle app di musica, in inglese, va su tre righe.
- I menu stanno tra 40 dp dall'alto e 40 dal fondo fissi (`beside` in `home/TileMenu.kt`), non tra le barre vere.
- Android 15, primo PIN dopo l'accensione: chi lo dà dopo più di un minuto trova la Home, non l'elenco (`goes()` di
  `Unlocking`).
- Aprendo la mappa (persona di casa, luogo di un impegno) Android scrive `dat=geo:` e basta con 15 e 17: 13 e 14 non guardati.
- Commenti non più veri: il KDoc di `homePresses` (`HomeState.kt`), quello delle colonne in `Hands.kt`, il KDoc di
  `rememberAgenda`, e in `.github/preview.sh` quello di `laid-large` («what is chosen scrolls»).
- README: la ricerca in sette frasi (via «It opens with the keyboard ready»); le foto larghe 107 px dal telefono, senza scritta.
- Prove: nessun controllo spegne lo schermo mentre Android chiede il PIN (`SLEEP` sopra la sua pagina, `WAKEUP`, e la Home).
- Prove: `space-pin-letters` col PIN non guarda più che l'elenco torni dov'era, e docstring ed esito lo dicono ancora.
- Prove: `space-pin` riaccende il telefono due volte; su una macchina lenta `space-pin-search` resta `not seen`: un gruppo suo.
- Prove: `health()` trova a volte myGlass sparito subito dopo un riavvio voluto (2 su 4 con `an_agenda`) e dopo un `NoStart`:
  l'attesa in un posto solo.
- Prove: `NAMING` non ha `UserManagerService` né `lowmemorykiller`; il tocco sotto l'ultima lettera arriva 1 s dopo la lettura.
- Prove: `player-ask` guarda solo che `EXCLUDE_CAPABILITIES` arrivi all'amica; i controlli dei menu non misurano, e col codice
  di prima resterebbero verdi; `space-collections.png` è nera, e il controllo passa; `memory-welcome` non fa scorrere le schede.
- Prove: tolto l'ultimo widget, niente guarda che canzone e impegni lascino la memoria; il collegamento dei pezzi della musica
  non ha prove (`links.forget`, `awaits`, `playing.ended`, `letGo`): poche righe sui sorgenti, come in `PlayingTest`.
- Prove: `web_asked` al 200% non vede niente per più di un minuto, e `web-large` viene senza risultati; `search-files` con
  Android 15 dura 234 s (0.7.0: 115); `web-engine` è fallito una volta («the field was emptied»).
- Prove: foto scattate prima che la Home sia pronta (`laid-home-paper`, `laid-home-amber`, `shape-widget-paper`,
  `whole-amber-1`); `agenda-menu-light-dark` senza menu, perché il giro dei menu dell'agenda non aspetta il nodo.
- Prove: nel debug un `Watch` di `Players.invents` può scrivere `Refused` sopra la canzone inventata (`playing-large-song`).
- Prove: `welcome-panes` guarda solo Scuro a 411 dp (a 320 Laguna ha una lastra sotto Oggi); `CHOSEN` senza `"accent": "photo"`.
- Rami d'appoggio da cancellare: `feature/finish-0.8-*`, `feature/last-home-*` e i loro `ci/…`.
- 0.9, le date scritte (`search/Written.kt` su `try/v0.9.0-next`, non ancora chiamato): «installare Ubuntu 22.04 alle 10» dà il
  22 aprile; «Gio» e «Dom» dopo la prima parola sono un nome («Riunione Gio 9:30»); «il treno delle 7:30» lascia «delle» nel
  titolo; `monthFirst` prende lo schema del locale intero (en-IT dà M/d/yy); in `Plan.kt` una data da sola non deve fare di una
  ricerca un impegno («previsioni meteo 15 marzo»); i giorni interi da provare con un calendario vero.

## Foto che mancano

- `dots-seen`: la cartella aperta; una mini da sola in una cartella grande; Ambra, Duna, Laguna, Alba e Velluto; la riga di
  Aspetto al 200% nei due stati (`dots-refused`, `dots-android-off`); un'app di lavoro col pallino, e `apps-work` con le icone
  tonde e a goccia.
- `players-seen`: Chiaro sopra la foto scura e sopra una chiara (`players-themes-light-on-a-dark-photo-{row,found}`); gli altri
  temi; un brano mentre si chiede di suonarlo; «Niente in … per “…”»; la proposta «Cerca anche nelle app di musica».
- `events-seen` (`events-themes`): Ambra, Laguna, Velluto, Duna, Alba, Scuro sopra una foto chiara; un contatto con lo stesso
  nome, «Niente in programma», un giorno intero solo, «31 dicembre, dalle 22:00», le ore a 12, l'inglese.
- `agenda` (debug): la 4×1 col prossimo domani; più giorni («Fino a venerdì 25»); «Dalle 20:00»; «Senza titolo»; da destra a
  sinistra; il menu sopra la foto scura.
- `look` e `phone` (debug): Aspetto in Chiaro sopra la foto scura coi tre riquadri; «Segui il telefono» al 200% (i nomi col sole
  e la luna, «Di giorno · Di notte»); i tre dischi di «Colori di sistema» dopo `wall`; la riga dello scurimento in «Regola»;
  «Icone» coi nomi spenti; una «Regola» che scorre.
- `web` e `library` (debug): «pdf» con le proposte sotto «Sul web»; al 200% «Motore di ricerca», una raccolta aperta, i
  suggerimenti a 420 dpi e la proposta in inglese.
- `home`: i menu al 200% di un'icona della prima colonna e di un widget; il menu di un file in Chiaro, di un contatto, di un'app
  da scaricare.
- `themes` (debug): il benvenuto coi soli caratteri al 200%; la Home di Laguna a 320 dp.
- In nessun gruppo: le pagine in inglese; uno schermo di 360 dp oltre al benvenuto; la pagina Widget e l'editor al 200%; un SMS
  fuori rubrica con lettere nel nome.
- README, dalla corsa del commit da taggare (`readme-photos.py`): le tre di e316d0c1 sono di prima di 127de707, afb23af8 e
  0d7ff5e6; `playing.webp` ha «OROLOGIO», l'app del debug; `event.webp` meglio con contatti e file già permessi.

## Da guardare sul telefono

1. **La prima apertura.** Installa myGlass da zero e aprila: le tre schede arrivano subito, e scorrendole i colori cambiano
   piano, anche quello del tasto grande. Tocca «Usa myGlass come Home»: la scheda cresce fino allo schermo e diventa la Home,
   senza lampi.
2. **«Di notte».** In Aspetto accendi «Segui il telefono» e tocca «Di notte»: la pagina e le barre di Android cambiano insieme.
3. **Al sole.** Tema Chiaro sopra una foto scura: in Aspetto e sulla Home colori, pallini e tasti si leggono, e si vedono i tre
   dischi accanto a «Colori di sistema».
4. **I pallini.** Fatti mandare un messaggio: sulla sua icona, e su una cartella, il pallino compare piano, e se ne va piano
   quando lo leggi.
5. **Le raccolte.** Nell'elenco delle app apri e chiudi una raccolta con tante app: va liscia, senza scatti.
6. **«domani».** Con gli impegni accesi scrivi «domani» nella ricerca: gli impegni arrivano al loro posto, e niente si sposta
   sotto il dito.
7. **La musica.** Scrivi il nome di una canzone e tocca un'app di musica vera nella riga «Cerca … in:»: dice che chiede, poi
   mostra i brani, e un tocco li suona. Con un'app che non sa cercare la riga resta leggibile.
8. **In riproduzione.** Col widget sulla Home cambia brano: non dice «Niente in riproduzione» nemmeno per un attimo.
9. **Allargare un widget.** In «Modifica Home» allarga un widget da una a due celle: gli angoli cambiano senza scatti, e il meno
   non copre le scritte.
10. **La domanda della Home.** Rispondi due volte «Non ora» a myGlass che chiede di essere la Home, poi tocca «Imposta» in
    Aspetto: si apre subito la pagina di Android delle Home.
11. **Lo spazio privato.** Tocca «Sblocca» e metti il PIN: ritrovi l'elenco con lo spazio aperto. Se invece spegni lo schermo
    mentre chiede il PIN, riaccendendo trovi la Home.
12. **Con TalkBack.** La scheda del benvenuto dice «Chiaro, 2 di 3»; un'icona col pallino dice quante notifiche ha; nelle
    domande i tasti si sentono nell'ordine in cui si vedono.

## Da decidere

- Licenze e Misure, pagine di Aspetto, fanno dimenticare la metà scelta («Di giorno» o «Di notte»): oggi la dimenticano.
- Signal e Molly tra le app di musica (hanno un servizio per i vocali): oggi ci sono.
- Per «domani» con gli impegni spenti, «Cerca anche negli impegni» sotto il web: oggi viene per ultima.
- La proposta della musica più in vista su un telefono appena installato: oggi al più due proposte, contatti e file prima.
- Chi ha tolto con la X «Cerca anche negli impegni» e dà poi il calendario al widget: oggi gli impegni tornano nella ricerca.
- Il segno del lavoro (0,31 dell'icona) sulle icone disegnate fino al bordo e sulle mini di una cartella chiusa: oggi resta.
- La torcia: 20 dp scritti nel suo file, non `roundIn`: oggi 20 in ogni griglia, più tonda con 5 o 6 colonne.
- La pillola «Apri … e cerca» di un'app che non sa cercare (150 dp: la riga va su due, e «cerca» si legge due volte): «Apri …»,
  con TalkBack che dice tutto, guardando app vere; oggi la frase intera.
- Un'app di musica che rifiuta e non ha una sua pagina di ricerca (`MEDIA_SEARCH`) esce dalla riga «Cerca … in:» (`sendTo` in
  `search/Results.kt`): se era la sola la riga se ne va e quello sotto sale, e per mezzo secondo non prende tocchi (`arrivals`).
  Oggi è così, come scrive `ricerca.md`. Nessun controllo ci passa: l'amica ha sempre `.Searches`.
- L'Agenda 4×1 senza permesso: oggi il segno e «Agenda»; forse la frase che dice cosa fare (`estetica`).
- Il pallino da destra a sinistra: oggi resta in alto a destra, come il segno del profilo in basso a destra (`estetica`).
- Un calendario c'è ma è vuoto, perché l'app li tiene per sé (Fossify Calendar dopo aver acceso la sincronizzazione, con «Calendario
  locale» ancora scelto: corsa 52227551906): myGlass dice «Niente in programma», ed è vero solo per Android. La pagina Ricerca
  potrebbe dire quali calendari legge, coi loro nomi, sotto «Impegni»: chi ne vede uno solo, e non il suo, capisce.
