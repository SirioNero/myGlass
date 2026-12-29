# La pagina «Ricerca» e la scheda «Ho trovato myCar», per la 1.0.0 (direttore artistico, 28 dicembre 2026)

Disegnate a grandezza vera (1 dp = 2,625 px, Inter, Chiaro su foto scura e Scuro, 100% e 200%) accanto alle foto della 0.9.0.
Oggi la pagina è lunga 2697 dp al 100% (3,4 schermate) e 5211 dp al 200% (6,5): sedici interruttori in fila. La nuova è lunga
1711 dp (2,1) e 3094 dp (3,8), e tutto «Cosa trova» sta nella prima schermata. Provate due strade: gruppi chiusi (A) e capsule
accese o spente (B). Scelta A: più calma, si legge in una schermata e tiene gli esempi di ogni fonte.

## 1. La pagina, dall'alto

`FamilyRow` resta in cima com'è. Poi tre parti, ognuna con la sua `Section` (22 sp, 32 dp sopra col passo della pagina):
**«Come cerchi»** (la voce: cambia il campo, ed è una riga sola), **«Cosa trova»**, **«Cosa ricorda»**; in fondo `search_private`.
Il primo blocco sotto una `Section` le sta a 16 dp (senza titolo, o `opens = true`), non a 32.

**Come cerchi** / “How you search”. `Block` senza titolo, `Rows`:
- `SwitchLine` «Voce» / “Voice”, spenta all'inizio. Dettaglio «Tocca il microfono nella ricerca, e parla. Ascolta con %1$s» /
  “Tap the microphone in search, and speak. Listens with %1$s” (%1$s: il nome del riconoscimento, `design-1.0-voice.md` §4;
  senza nome solo la prima frase). Accesa, Android chiede il microfono (§6); rifiutato: `search_refused` e `Stuck`, come SMS.
  Senza nessun riconoscimento nel telefono, una `Line` senza interruttore: «Voce», «Serve un’app che scrive quello che dici: nel
  telefono non c’è.» / “Voice”, “It needs an app that writes what you say: this phone has none.”
- Solo con la voce accesa e permessa: `SwitchLine` «Ascolta appena apro Cerca» / “Listen as soon as I open Search”, spenta
  all'inizio, dettaglio «Senza toccare il microfono» / “Without tapping the microphone”.
- Sotto le righe, Small `soft`: «Il suono va solo a %1$s, una frase alla volta, e myGlass non lo tiene.» / “The sound goes only to
  %1$s, one sentence at a time, and myGlass doesn’t keep it.” Senza nome: «al riconoscimento vocale scelto nel telefono» / “to the
  voice recognition chosen on the phone”.

**Cosa trova** (`search_finds`: resta, è l'ancora delle prove). `Block` senza titolo: `search_finds_detail`, poi `Rows` così:
1. `Fold` «Conti, azioni e impostazioni» / “Sums, actions and settings”: Conti e misure, Azioni delle app, Impostazioni di Android.
2. `Fold` «Persone e messaggi» / “People and messages”: Contatti, Conversazioni, SMS, Tra le notifiche.
3. `Fold` «Calendario e orologio» / “Calendar and clock”: Impegni, Nuovi impegni, Timer e sveglie (`feature/voice-words`).
4. `Fold` «Musica, video e file» / “Music, video and files”: Musica, File; poi `Question(search_players)` con `PlayersBlock`.
5. `Fold` «Web e store» / “Web and stores”: App da scaricare, Sul web, Negli store, Risultati dal web; poi `Question` «Apri le app
   da scaricare in» (con App da scaricare accesa) e `Question` «Motore di ricerca» con `EngineBlock` (con Sul web accesa).
6. «Casa»: `HouseSwitch` com'è, dopo il web e prima delle note (Plancia, come loro).
7. `Fold` «Scrivi le note in»: dentro `NotesBlock` senza il suo titolo. Lo stato è il nome scelto («Spesa», «Nessun posto»).

Dentro ogni gruppo gli interruttori di oggi, coi loro dettagli e le righe `Stuck`, in `Rows` con `Hairline`. `PlayersBlock`,
`EngineBlock` e `NotesBlock` vi perdono il titolo del loro `Block`: lo dà `Question`, o il gruppo. Una fonte che non c'è (senza
Plancia, senza orologio) non si vede e non si conta; un gruppo senza niente non c'è.

**La riga del gruppo.** Come una `Line` col dettaglio: titolo Body, sotto lo stato (Small, `soft`, 2 dp sopra), tutti e due
`LineBreak.Heading` e senza limite di righe; `FoldArrow` in fondo, `FoldGap` 10, almeno 56 dp, 8 dp sopra e sotto. A `Fold` va
un parametro `under: String?` per questo (il `now` di oggi sta a fianco, su una riga sola, e al 200% si taglierebbe). Lo stato si
vede solo da chiuso: aprendo se ne va in `FOLDING` (240 ms) insieme all'apertura, così niente si sposta sotto il dito mentre si
toccano gli interruttori; chiudendo torna, aggiornato.

**Le parole dello stato.** Tutte accese «Tutto acceso» / “All on”; tutte spente «Tutto spento» / “All off”; se no «%1$s, non %2$s»
/ “%1$s, not %2$s”: prima le accese, unite da «, » e l'ultima da «e» / “and”, poi le spente, l'ultima con «né» / “or”. Prima
lettera maiuscola, se non è il nome di un'app. Nomi corti, nuove stringhe: conti / sums, azioni / actions, impostazioni /
settings, contatti / contacts, conversazioni / conversations, SMS / text messages, notifiche / notifications, i tuoi impegni /
your events, nuovi impegni / new events, timer e sveglie / timers and alarms, musica / music, file / files, app da scaricare / apps
to download, web / web, store / stores, Wikipedia; le app di musica col loro nome. Esempio: «Contatti e conversazioni, non SMS né
notifiche» / “Contacts and conversations, not text messages or notifications”. Conta l'interruttore: rifiutata da Android è spenta.
«e», «né», “and”, “or” e «non» / “not” vanno con la parola dopo (U+00A0), «timer e sveglie» / “timers and alarms” è unito, e dove
l'ultimo nome ha già la sua «e» non ce n'è un'altra: con le scelte di partenza «Nuovi impegni, timer e sveglie, non i tuoi impegni» /
“New events, timers and alarms, not your events”, in una riga al 100%; al 200% «non» non resta in fondo a una riga.

**Si apre da solo** (`opened = true`): il gruppo di `about`, con l'interruttore in vista come oggi; Musica per `players`, Note per
`Group.Jot`, Web per `Group.Web` (il campo in vista); e ogni gruppo con una riga `Stuck` o col «Perché?» degli impegni senza
calendario, Note dopo una copia o verso un elenco che la casa adesso non lascia scrivere, Musica con un'app che era accesa nella
copia: quello che aspetta l'utente non resta chiuso.

**Cosa ricorda** / “What it remembers”: «Tieni la ricerca», «Ultime ricerche», «Più usate» come oggi, nello stesso ordine, le
capsule in righe pari (§3). Il tasto delle Ultime ricerche diventa «Rimuovi tutte» (`find_recent_remove_all`, come nel menu) e
TalkBack dice «Rimuovi tutte le ultime ricerche» / “Remove all recent searches”; «Dimentica» resta solo alle Più usate, e TalkBack
dice «Dimentica le più usate» / “Forget the most used”. In inglese una parola sola: “…They stay on this phone, outside backups.”

**In fondo** `search_private`, 32 dp sotto «Dimentica» (16 dp in più del passo), con le parole di `feature/voice-words`.

**TalkBack.** La riga del gruppo è una cosa sola: «Persone e messaggi, Contatti e conversazioni, non SMS né notifiche», poi
compresso o espanso, come `Fold` fa già. Le `Section` sono titoli. Gli interruttori come oggi.

**Al 200%.** Titoli, stati e dettagli su righe pari, mai tagliati; la freccia cresce con le lettere (`FoldArrow`); gli
interruttori restano 52 × 31 dp. Disegnata così: nessuna parola sola, niente tagliato, le capsule 2 + 2.

## 2. La scheda «Ho trovato …»

- **Angoli**: `max(24 dp, angolo dello schermo − SIDE)`, l'angolo da `RoundedCorner.POSITION_BOTTOM_LEFT` (in dp; nessuno o 0:
  24). Calcolato una volta, per `CardGlass` e il taglio. Con un angolo di 45 dp fa 32,4: segue lo schermo. `ROUND` di
  `FoundPane.kt` resta 24 per il riquadro dei risultati.
- **Icone sovrapposte**, l'app sopra myGlass, come `Overlapped`: una app 72 dp, sovrapposte di 12 dp; più app 56 dp, di 10. Fra
  le due un anello vuoto di 3 dp: quella sotto è tagliata dalla forma di quella sopra allargata di 3 dp (strato a parte e
  `BlendMode.Clear`), così si vede il vetro della scheda e non un colore. L'arrivo resta: si incontrano già sovrapposte.
- **Capsule dei servizi** in righe pari (2 + 2, non 3 + 1), alte almeno 32 dp (`heightIn`, 4 dp sopra e sotto): al 200% il nome
  ha posto. Icona 20 dp com'è.
- **Righe delle app** (`KinRow`): il dettaglio `Even.Small`: «Brani e film / dai tuoi servizi», non «servizi» da solo.
- **Il sì e il no fermi in fondo**: scorre la parte dalle icone al testo degli accessi (`weight(1f, fill = false)`); sotto, fuori
  dallo scorrimento, 20 dp, «Aggiungi alla ricerca» (48 dp, `main`), 4 dp, «Non ora» (48 dp), 12 dp. Quando sotto c'è altro, una
  dissolvenza di 24 dp sul fondo della parte che scorre. Disegnata con tre app al 200%: oggi «Aggiungi» è tagliato e «Non ora»
  fuori; così stanno in vista e il testo scorre sopra. TalkBack: stesso ordine, il titolo per primo (`paneTitle`).
- **Carta** (icone di vetro): l'icona che dà myCar (`ServiceMark.Door`) in grigio, `ColorMatrix` con saturazione 0, nella capsula
  e in `PlayerBlock.kt` (~riga 245). Lettere e icone delle app come sono.
- **Il colore della scheda** segue il tema, non la foto: in Chiaro su una foto scura la scheda è chiara (`CardGlass` sopra la Home,
  come ogni vetro sopra lo sfondo, `sfondo-e-velo.md`), anche se il foglio la disegnava scura.

## 3. Pezzi di tutta l'app

- **Righe pari** in `Chips` di `ui/Kit.kt` e nei servizi della scheda: si contano le righe r che servono, poi al più ⌈n/r⌉ per
  riga; se così ne servono di più, uno in più per riga finché bastano r. Con quel tanto per riga, la più vuota ne ha più che può e
  le prime sono le più piene: sette di cui tre stanno su una riga vanno 3 + 2 + 2, non 3 + 3 + 1.
- `SwitchLine` `more`: `top = if (LocalTouching.current) 0.dp else 8.dp`, Small `LineBreak.Heading`: vicino al suo interruttore.
- Righe pari (`LineBreak.Heading`) su titolo e dettaglio di `ListenRow`, «Scegli un motore di ricerca», righe di myCar e proposte.
- «Tutti i risultati in …»: in fondo il segno «si esce», `Glyph.Out` in `ui/Glyphs.kt`, 16 dp, 6 dp dopo l'ultima parola, del
  colore delle parole, cresce con le lettere: `M14 5.5H18.5V10M18.5 5.5L11.5 12.5M17 13.5V17A1.5 1.5 0 0 1 15.5 18.5H7A1.5 1.5 0 0 1
  5.5 17V8.5A1.5 1.5 0 0 1 7 7H10.5`. TalkBack niente in più.
- La freccia di «Mostra altri N» (`Tally`, `PastRows.kt`) cresce con le lettere come quelle di `Kit.kt` e `Fold.kt`.
- `NotesSays.Nowhere` con Plancia e Home Assistant senza elenchi: «Home Assistant non ha ancora un elenco: fanne uno lì.» / “Home
  Assistant has no list yet: make one there.” (`SAYS_NOWHERE` nelle prove).

## 4. Le prove (`.github/preview-release.py`)

«Cosa trova», «Tieni la ricerca», «Ultime ricerche» restano ancore. Chi tocca o legge un interruttore apre prima il suo gruppo,
toccando il titolo, solo se è chiuso (elenco al §1; quelli con una riga `Stuck` sono già aperti). Nuove foto: la pagina chiusa e
con un gruppo aperto, al 100% e al 200%, in Chiaro su foto scura e in Scuro, senza parole sole; la scheda `family` in Chiaro su
foto scura e `events-beyond` in quel tema; la scheda con tre app al 200% con «Aggiungi alla ricerca» e «Non ora» in vista senza
scorrere; la riga inglese «Answers through myCar; on, you can also play at once».

## 5. Cosa resta com'è e cosa chiude

Restano: titoli e dettagli delle fonti, `Stuck`, `HouseSwitch`, `EngineBlock`, `PlayersBlock`, `NotesBlock` (dentro i gruppi),
`FamilyRow`, le scelte di «Tieni la ricerca» e «Ultime ricerche», il testo della scheda. Chiude i punti di `after-0.9.md` 14, 35,
36, 37, 39, 46, 47, 48, 60, 62, 66 (la prova), 67, 68, 69, 70, 71, 72.

## 6. Le due scelte, confermate dall'utente

Il 28 dicembre, alle 19:35 UTC, visto il foglio di oggi accanto alla pagina nuova: «Va bene così». Vale **A**, e la voce sta in cima.


1. «Cosa trova» in sette righe che dicono cosa trova e cosa no, sei da aprire e Casa (A), o tutte le fonti in vista come bottoni
   accesi o spenti (B)? **A**: si legge in una schermata e dentro restano gli esempi; B fa diciassette bottoni scuri e accorcia
   i nomi.
2. La voce in cima alla pagina, prima di «Cosa trova»? **Sì**: è una riga sola, spenta all'inizio, e dice subito dove va il suono.

## 7. Com'è adesso (`feature/search-page`, 29 dicembre)

Fatto come sopra, §1-§4, tranne «Come cerchi», che fa `feature/voice-ears` in un file suo, con una riga sopra «Cosa trova»: la
pagina la aspetta lì, fra `FamilyRow` e «Cosa trova». Quello che è vero lo dicono `.claude/note/pagine.md` (la pagina, la
scheda), `vetro.md` (gli angoli), `ricerca.md` (le righe pari dei risultati, «Tutti i risultati» col segno) e
`prove-controlli.md` (le prove). Il gruppo di una fonte bloccata si apre per quella che ha la riga `Stuck`, che è una sola:
quella per cui si è aperta la pagina, o la prima. La scheda con tre app esiste solo nel debug (nelle prove di `release` non ci
sono né Plancia con la porta né Xonos): la sua foto al 200% è `family-three-200` del gruppo `family` delle foto, con
`family.txt` che dice se il sì e il no sono in vista; con myCar sola lo controlla `family-seen`. Lo stesso gruppo fotografa la
scheda con due app, in Chiaro e in Carta (`family-two-light`, `family-two-paper`), e myCar sola in Carta (`family-paper`). La
scheda segue il tema e non la foto (§2): in Chiaro su una foto scura è chiara, come in `family-card-light-on-a-dark-photo`, e non
scura come nel foglio. «Home Assistant non ha ancora un elenco» lo fotografa `jot-none` (`jot-none-page`), con la casa dell'amico
che lascia scrivere e non ha elenchi.
