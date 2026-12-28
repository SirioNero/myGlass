# La ricerca: il web, l'unica cosa che usa la rete

- Il web. La riga che lo apre nel browser ha l'icona del browser del telefono, e gli altri browser, con le app che cercano
  sul web, stanno sotto "Mostra altri", ognuno con la sua (`webSearches` in `Outside.kt`, `Found.Web.with`). Dove cerca
  (dal 26 dicembre 2026, richiesta dell'utente: niente DuckDuckGo, e niente motore scelto da myGlass, «così F-Droid non dice
  nulla»): col motore di ricerca scritto a mano nella pagina "Ricerca", se c'è; se no col motore del browser, a cui le
  parole vanno con `ACTION_WEB_SEARCH` (`WebSearch.asks`), e la riga non nomina nessun motore («Con Vanadium», e sulle
  righe degli altri «Col suo motore di ricerca»); se no da nessuna parte: la riga dice «Scegli un motore di ricerca» e apre
  la pagina "Ricerca" sul campo, con la tastiera (`show(Group.Web)`; anche Vai). Senza motore scritto gli altri browser che
  non prendono le parole non hanno una riga (`lookingWith`, `WebRowsTest`); il motore scritto si apre solo in un'app che
  apre le pagine (`WebSearch.browses`): una che prende solo le parole, come l'app Google, cerca col suo. Il browser
  dell'emulatore (WebView Shell) non le prende.
  - Il campo «Motore di ricerca» (`EngineBlock` in `ui/SearchScreen.kt`, sotto le fonti, solo con il web acceso; vuoto
    all'inizio): l'indirizzo dei risultati di un motore, con `%s` dove vanno le parole (es. una SearXNG). Sopra il campo una
    frase di due righe dice solo questo (`search_engine_detail`); le regole le dice la riga sotto, quando non sono seguite. Regole in
    `SearchEngine.kt` (puro, `SearchEngineTest`): indirizzo intero, al più 2048 segni, senza spazi né segni di controllo, né
    `@`, `%` o `\` prima del percorso, porta da 1 a 65535; solo `https`, o `http` per un indirizzo di casa (`home`: il
    telefono, 10/8, 172.16/12, 192.168/16, 169.254/16, 100.64/10 di Tailscale, `::1`, fc00::/7, fe80::/10, un nome di una
    parola sola, e i nomi che finiscono in .local, .lan, .home, .home.arpa, .internal, .intranet, .private, .corp o
    .localhost; un host con lettere o cifre non ASCII non è mai di casa); `%s` dopo l'host. Un host la cui ultima parte
    "finisce in un numero" (tutta cifre, o `0x…`) il browser lo legge come IPv4 (standard URL, come Chromium: parti ottali
    con lo zero davanti, esadecimali, meno di quattro, punto finale tolto, e dopo aver reso ASCII cifre e lettere come
    ８ e ｘ): va bene solo scritto in quattro parti decimali ASCII senza zeri davanti (tranne "0"), ogni altra forma si
    rifiuta (`http://0x08080808/`, `http://134744072/`, `http://010.010.010.010/`, `http://8.526344/` sono 8.8.8.8, che
    prima passavano per «di casa»; trovato dalla revisione del 27 dicembre 2026). Un nome di una parola non può essere
    tutto cifre né `0x…`. Le parole vanno al posto di ogni `%s`, scritte come in un indirizzo
    (`WebPlaces.encoded`). Si salva in `search.json` (`Choices.engine`, quindi anche nelle copie) solo quando quello che è
    scritto va bene; sotto il campo cosa non va, o cosa apre la riga. Svuotato, il campo lo toglie. Non va mai nel log, e
    myGlass non lo raggiunge: lo apre solo il browser (`ACTION_VIEW`, `CATEGORY_BROWSABLE`, il pacchetto del browser). Con
    la tastiera su, Compose tiene in vista solo il campo, appena sopra la tastiera, e la riga sotto restava dietro (visto in
    CI: sopra la tastiera di Android 15, sotto il bordo dello schermo con Android 17, dove la tastiera dell'emulatore è solo
    la sua barra): il campo e la riga stanno in una colonna sola, portata in vista quando la tastiera si ferma e ogni volta
    che la riga cambia (`KEYBOARD_STILL_MS`). Anche dopo Fatto, quando la tastiera è andata via: con Android 17 la pagina
    si sposta mentre va, e con la frase di due righe sopra il campo la riga finiva di nuovo sotto il bordo (`search-web` e
    `web-engine` rossi). Solo dopo che una mano è stata nel campo: aperta, la pagina resta dov'è. Sotto la riga resta lo
    spazio della barra di Android che la tastiera non copre, più 12 dp, come in `Fold`: se no la barra le passava sopra.
  - Chi prende `ACTION_WEB_SEARCH`, letto nel sorgente il 26 dicembre 2026: Chromium (`chrome/android/java/AndroidManifest.xml`)
    lo dà alla sua `SearchActivity` (`IntentOrigin.WEB_SEARCH`, `SearchManager.QUERY`), che mette le parole nella sua
    casella, tutte selezionate, e cerca al primo Invio col motore predefinito del browser (`SearchUiCoordinator.beginQuery`:
    non cerca da sola). Vanadium (GrapheneOS/Vanadium, commit 112d89e del 17 dicembre 2026) tiene quel filtro: la patch 0163
    gli aggiunge GLOBAL_SEARCH, la 0166 apre WEB_SEARCH in incognito se è scelto "apri i link in incognito", la 0124 mette
    DuckDuckGo come motore predefinito (scelta del browser, non di myGlass). Cromite (uazo/cromite, patch
    `Enable-share-intent.patch`, letta il 27 dicembre 2026; nel suo APK 153 il manifest dice lo stesso) dà WEB_SEARCH anche
    al suo `IntentDispatcher` (`ChromeLauncherActivity`), che manda le parole a `SharedIntentShareActivity`: un foglio con
    l'indirizzo della ricerca nel motore del browser e "Apri" / "Apri in incognito" (in incognito da solo, se scelto). Con
    due attività dello stesso browser per le parole, l'intent col solo pacchetto (`setPackage`, com'era anche in `main`)
    faceva chiedere ad Android quale, con la sua finestra (visto in CI con Android 15 e 17): le parole vanno alla prima
    attività che Android elenca per quell'app (`WebSearch.words`, `setClassName`). Lo prova `browser-words` con Cromite.
  - «Mostra risultati dal web» (`Group.FromWeb`, `Found.FromWeb`, `WebBlock.kt`) sta in fondo a tutto, accesa dall'inizio e
    spenta dalla pagina "Ricerca", che dice ogni volta cosa manderebbe e a chi. **Il web si chiede solo con un tocco**, su
    quella riga o su «Riprova» dove non ha risposto: mai a ogni lettera, mai all'avvio, mai in disparte, né col tasto Vai
    (`byGo`). Un tocco vale per quello che c'è scritto in quel momento: cambiato il testo, quello che era arrivato se ne va
    e la riga torna a chiedere (`WebAnswers.keep`). Vale un tocco solo su una riga ferma da mezzo secondo, con le stesse
    parole e con niente di cambiato attorno (`Knock`, con `Calm`): così anche le righe di quello che arriva, che può
    comparire sotto un dito.
  - Cosa esce: quello che è scritto, 200 segni al più, solo a Wikipedia, solo in HTTPS, e solo gli indirizzi che lascia
    passare `WebPlaces.mayAsk`. Due richieste insieme alla Wikipedia del telefono (in italiano su un telefono in italiano, se
    no in inglese), tutte e due a `/w/api.php`: i titoli che suggerisce (`action=opensearch`, 8 al più, coi reindirizzamenti
    risolti) e le sue prime tre pagine (`generator=search`); poi al più tre immagini, di `thumb.wikimedia.org` o
    `upload.wikimedia.org` (sempre sotto `/wikipedia/`). Wikipedia dà le sue su `thumb.wikimedia.org` (visto il 26 dicembre
    2026: fino ad allora myGlass le lasciava passare solo da `upload.wikimedia.org`, e non ne arrivava nessuna), con in fondo
    tre parole che dicono da dove le ha date (`utm_source=it.wikipedia.org`, `utm_campaign=api`, `utm_content=thumbnail`):
    uguali per tutti, all'immagine non servono, e non escono (`WebPlaces.picture`). Sono larghe 250 punti: Wikimedia le dà
    solo in certe larghezze (20, 40, 60, 120, 250, 330, 500, 960 e più), e a un'altra risponde 429 (T360589). Lo User-Agent
    è `myGlass/<versione> (+https://github.com/SirioNero/myGlass)`; niente cookie (se il processo ne ha un gestore non si
    chiede niente), niente cache, niente Referer, niente id, nessun reindirizzamento seguito, e ogni connessione si chiude
    appena letta la risposta (`Connection: close`: Android la terrebbe aperta cinque minuti).
  - Limiti: 5 secondi dal tocco per tutto, immagini comprese (`WEB_WAIT`); al più 16 KB i titoli, 64 KB le pagine, 512 KB
    un'immagine, che non si legge oltre 4096 punti di lato; tutto fuori dal main thread. Il testo che arriva passa da `told`.
  - Niente su disco. In memoria finché quello che è arrivato è sullo schermo (`DisposableEffect` in `Results.kt`), immagini
    comprese. Nel log solo il tipo di un errore (`WebTrouble`, la classe, e di una risposta che non era quella chiesta
    il suo codice) e quale delle richieste era, e quante delle immagini sono arrivate (`picturesSaid`): mai parole,
    indirizzi o titoli.
  - Cosa si vede (`webFound`): una scheda, la prima pagina, col titolo (su due righe al più, o coi caratteri al 200% sarebbe
    tagliato), cosa è, le prime frasi e l'immagine, e sotto in piccolo «Wikipedia»; le altre due pagine con la loro immagine; e
    i titoli suggeriti che non sono già fra le pagine (al più 4; se le ripetono tutti, niente suggerimenti), col segno di un
    foglio, perché un tocco apre una pagina e non cerca, con in grassetto quello che aggiungono (su due righe al più, quattro
    dove lo schermo è stretto per i caratteri, come le righe della casa, `narrowHouse`: su una, coi caratteri al 200%, erano
    tutti «Monte Bi…»; su due, sullo schermo più stretto, «Monte / Bianco di …» e «Monte / Bianco (do…») e una freccia che li
    scrive nel campo, sola e senza disco: 20 dp nel colore
    di quello che dice meno (`soft`), 48 dp per il dito, e finisce dove finisce il resto (col disco, e la tessera all'inizio,
    quattro suggerimenti erano otto forme grigie che pesavano più della scheda). Un tocco apre la pagina nel browser.
    Il posto di un'immagine c'è dal primo fotogramma, col filo dell'inchiostro al 12%, e una che non arriva è un foglio sulla
    tessera grigia dei segni (`Theme.hint`), senza filo, come dove non ce n'è nessuna; grande uguale e con gli stessi angoli
    (`Frame`, anche delle copertine delle app di musica, che hanno angoli di 8 dp invece di 12: `round`). La riga dice «Manda “…” a
    Wikipedia», tutto, su quante righe le servono (`Found.saysWhatItDoes`). Tra «a» e «Wikipedia», come tra «sul» e «web» nella
    riga che apre il browser («to Wikipedia», «on the web»), uno spazio che non va a capo (U+00A0): «web» restava solo sotto
    «Cerca “dentista Brambilla doma…” sul». I controlli cercano la riga con quello spazio (`on_web`).
  - Senza rete (modalità aereo, nessuna connessione, il permesso Rete di GrapheneOS spento per myGlass) il blocco dice che
    il telefono non arriva a internet e cosa guardare, con «Riprova»: lo capisce dall'errore, senza `ACCESS_NETWORK_STATE`.
  - La rete la usa una parte sola del codice, `search/Web.kt` (`HttpsURLConnection`, nessuna dipendenza nuova), e
    `NetworkTest` guarda che resti così, con le sue difese e col solo `INTERNET` nel manifest.
  - I termini, letti il 26 dicembre 2026: Wikimedia vuole uno User-Agent con un contatto e chiamate misurate, e i testi sono
    CC BY-SA (per questo «Wikipedia» sotto la scheda). Wikipedia è libera: F-Droid non ha niente da segnare.
  - Il gruppo `web` della Preview della release lo prova, e quello del debug ne fa le foto (`prove-controlli.md`).
