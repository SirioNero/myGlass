# I difetti che si conoscono, e perché sono rimasti

- Ripristinando un backup su un telefono nuovo, le icone delle app non ancora reinstallate spariscono dalla Home
  dopo 2 secondi (`MainActivity.kt`). "Tutto in un file" dice prima quante sono.
- Una foto tolta dallo sfondo o da un widget resta nella cartella dell'app (`files/photos`).
- Con due icone dello stesso pacchetto, un cambio di icona può far seguire quella sbagliata (`apps/Follow.kt`).
- Dopo un ripristino di Android su un telefono nuovo le scorciatoie di un'app non ancora reinstallata lasciano la Home,
  come le sue icone: finché l'app non c'è Android non le dà (`apps/Pins.kt`, `settle`).
- Il menu di un'app nell'elenco di tutte non ha le sue azioni: le ha solo quello della sua icona sulla Home.
- Con più icone uscite da un dock rimpicciolito, se una mano sposta o toglie la prima, o toglie un'app dal dock, un dock di
  nuovo grande non riprende neanche le altre: restano sulle pagine (`sure` in `home/HomeLayout.kt`). Non si perde niente.
- Dopo aver scelto un'altra griglia, spostare un'icona o cambiare la misura di un widget fa dimenticare di solito dov'erano
  anche le cose che quella griglia aveva spostato e nessuna mano ha toccato: tornando a quella di prima restano dove sono,
  col loro posto libero (sempre `sure`: rifà i posti con la misura nuova del widget, e crede spostato a mano chi non è dove
  andrebbe adesso). Non si perde niente, e se il widget riprende la sua misura prima di cambiare griglia tornano tutte.
- Se Android chiude myGlass mentre un widget di un'altra app ha davanti le sue impostazioni, dopo quel widget non è sulla
  Home e niente lo dice: va aggiunto di nuovo (`adding` in `guest/Guests.kt` sta solo in memoria; letto, non provato).
- Con la 0.6.0 il vetro messo dal menu dietro un widget di Fossify Calendar ha avuto sul telefono una tinta gialla, poi
  andata via da sola. Non riprodotto: nessuna corsa, letti il diff dalla 0.5.0 di `glass/`, `guest/`, `ui/Theme.kt` e Fossify.
- Dopo Indietro, o un tocco fuori, il menu resta composto per circa mezzo secondo, finché la copia non è tornata giù
  (`Growth.goes`), e intanto prende i tocchi: quelli sulla sua scheda (le righe non fanno più niente), e il gesto
  dell'elenco non parte (`busy` in `Stage`).
- In un tema scuro la placca scura di un'icona vecchia può stare vicina al pannello di una cartella aperta: è del colore
  del suo disegno, e niente la tiene lontana da lui (fino alla 0.6 la placca era del tema, e `BuiltInThemesTest` la voleva
  a 1,1:1 dal vetro del tema al 92% sopra il nero, `TOLD`). Di 285 vecchie di F-Droid, sotto Scuro 118 stanno sulla
  scura: 49 sono a meno di 1,1:1 da quel vetro (`#36404F`), 6 dal pannello com'è nella foto `apps-dark-folder`
  (`#232B36`; 20 sotto 1,2:1). Da quel vetro sotto Laguna sono 20, sotto Monokai 25, sotto Velluto 2. Tenuto così (26
  dicembre 2026): la forma la tiene il filo di luce del bordo.
- Le raccolte: le immagini delle icone piccole (`SmallsArt`, `Collections.kt`) hanno nella chiave tutto il `GlassTheme`, quindi
  ogni tema provato le rifà, e a raccolte spente ne restano fino a 16. Una raccolta aperta è composta tutta insieme, come
  `OpenFolder`: con decine di app l'apertura può perdere fotogrammi (non misurato).
- Il motore di ricerca scritto a mano è in `search.json`, quindi nelle copie e nel backup di Android: con una chiave
  nell'indirizzo, la chiave viaggia con la copia. Voluto.
- Chiesto lo spazio privato («Sblocca», la sua riga nella A–Z o la ricerca), se arriva una chiamata mentre Android chiede il blocco (entro
  15 s), o un'altra app viene davanti da sola, chi torna entro un minuto senza il tasto Home trova l'elenco o la ricerca, con lo spazio
  chiuso, e non la Home (`Unlocking` in `home/SpaceRows.kt`: a schermo acceso ogni fermata della Home in quel momento è presa per la
  pagina del blocco, e una chiamata di pochi secondi non si distingue dal blocco dato con calma). Non si perde e non si vede niente.
- La freccia di una persona di casa e quella del luogo di un impegno aprono la mappa, e Android lo scrive nel suo log di sistema
  (ActivityTaskManager). Con Android 15 e 17 ci mette solo `dat=geo:`, senza numeri, nomi né luogo (visto in `house-people` e
  `events`); con 13 e 14, che myGlass vuole ancora (minSdk 33), non è stato guardato: se lì scrive quello che segue `geo:`, ci
  sono il luogo, e di una persona i numeri e il nome (`placeWay` in `search/Days.kt`, `search/HousePeople.kt`).
- Così la riga di un'app di musica che si apre sui suoi risultati: Spotify si apre con un tocco su `spotify:search:<parole>`, e
  Android lo scrive nel suo log di sistema. Con Android 15 e 17 ci mette solo lo schema; con 13 e 14 non è stato guardato: se lì
  scrive quello che segue, ci sono le parole cercate (`resultsFor` in `search/PlayerPages.kt`).
- Con Android 17 (emulatore) WindowManager scrive nel log di sistema, a livello V, `capturedLink=` con l'indirizzo intero di una
  pagina aperta nel browser: quindi le parole di «Cerca sul web», di «Tutti i risultati in …» e di un servizio che si apre sui
  risultati. Non lo scrive myGlass, si legge solo con ADB; sul telefono vero non è stato guardato.
- Sulla lastra le parti dei widget di serie entrano di 16 dp per lato (`Base.inset`). In 6×8 un widget largo una cella ha
  così 16,6 dp di contenuto, e Oggi lì è solo «23», di 15 dp. La correzione intera, sulla lastra 8 dp invece di 16 e le lettere
  di ogni parte ricalcolate, sposterebbe ogni widget, anche quelli fatti da chi lo usa: rimandata dopo la 0.8.0 (27 dicembre
  2026). Oggi, Mese, «In riproduzione» e l'«Agenda» si impaginano da sé e stanno sulle stesse righe.
- Con le lettere grandi l'Agenda dice «Fino a venerdì 25» senza «Domani» di un impegno di più giorni interi che comincia domani.
- Un risultato che arriva o va dietro «Mostra altri» fa perdere per mezzo secondo i tocchi su quello che viene dopo (letto).
- Con Android 15, la prima volta dopo l'accensione, chi dà il PIN dello spazio privato dopo più di un minuto trova la Home.
- Una ricerca tenuta («Tieni la ricerca») perde le risposte già arrivate dal web e dalle app di musica se intanto si cerca
  qualcosa nell'elenco tirato su: le risposte stanno in memoria per un gruppo di parole solo (`MusicApps.keep`,
  `WebAnswers.keep`), e riaperta la ricerca le righe le richiedono al tocco. Le parole, i gruppi aperti, la riga dei passati e
  il punto restano (letto, non provato).
- L'icona di un servizio di myCar resta l'iniziale per un'ora se la prima ricerca dopo il sì è senza rete e quella dopo, almeno 10
  secondi più tardi, ce l'ha: la sua prima domanda fa andare myCar a prenderla, e la risposta ancora vuota comincia il riposo
  (`iconMissed` in `search/CarSongs.kt`; letto, non provato). Rimedio: il riposo solo da una risposta vuota arrivata almeno 10
  secondi dopo un'altra della stessa ricerca.
- Con le lettere al 130% o al 150% la riga di una nota cresce di una riga (circa 23 dp), e quelle sotto scendono, quando il suo titolo
  passa da due righe a una: «Scrivi “comprare il pane” in Note» sfuma e ne tiene ancora due, mentre la frase sotto «Forse scritta in
  Note» ne prende già due (il `Crossfade` del titolo in `search/JotBlock.kt`, `linesAfter` in `Jot.kt`; visto al 130%). Al 100%, 115%,
  180% e 200% no. Rimedio, da vedere col direttore artistico: il titolo che se ne va sfuma senza occupare righe.
