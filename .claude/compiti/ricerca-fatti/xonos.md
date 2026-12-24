# Xonos visto da una Home che si collega come Android Auto

Letto: Xonos in `/home/user/sirionero/xonos` (ramo `main`, commit `9493ef0`, versione 0.1.59, media3 1.11.1: `app/build.gradle.kts:38, 160-161`). Sola lettura: niente cambiato in nessun clone.

**Fonti.** Dove non è scritto altro, un fatto è *letto nel sorgente*, col file e la riga accanto (i percorsi interi sono in fondo). Le eccezioni sono segnate *documentazione* o *non verificato*. Niente è stato visto su un telefono o in un emulatore, e nessun tempo è stato misurato: i tempi sono le attese scritte nel codice.

## In breve

- Si collega chiunque, senza permessi e senza controllo di firma, e riceve tutti i comandi: sfogliare, cercare, far partire.
- Basta `MediaBrowserCompat` di `androidx.media`, la libreria già approvata: è la strada che usano Gearslip e myCar. Per Xonos myGlass non ha bisogno di INTERNET, di altri permessi né di nuove righe `<queries>`.
- Xonos però prende chi si collega per un'auto: segna un "viaggio in auto" nel diario degli ascolti e tiene acceso il Music Assistant sul telefono. Per una Home sono due effetti sbagliati, e si tolgono solo cambiando Xonos.
- Una ricerca dà pochi risultati "migliori" (uno per tipo) e poi una cartella per tipo, fino a 25 voci l'una. Ogni richiesta cerca in tutti i servizi di Music Assistant, senza pausa e senza fermare la precedente: una Home non può cercare a ogni lettera.
- Se Music Assistant non risponde torna un elenco vuoto, uguale a "niente trovato", dopo 20–45 secondi.
- La musica parte sempre dal telefono, mai su una cassa. Xonos non si può aprire su un album o un artista: solo sul lettore.

## 1. Chi può collegarsi, e cosa parte

**Tutti.**

- `PlaybackService` è esportato, senza permesso, e risponde a due azioni: `androidx.media3.session.MediaLibraryService` e `android.media.browse.MediaBrowserService` (`AndroidManifest.xml:39-47`).
- `onGetSession` dà la sessione a chiunque (`PlaybackService.kt:208`). `onConnectAsync` accetta chiunque con tutti i comandi di sessione, libreria e lettore (`PlaybackService.kt:672-684`; `AcceptedResultBuilder(session)` in media3, `MediaSession.java:2246-2252`). Senza quella riga media3 lascerebbe a un'app non di sistema solo la lettura (`MediaSession.java:1683-1685`).
- Nessun controllo di pacchetto o di firma. Li hanno invece `AccountProvider` e `MyCarBridge`, che rispondono solo a myCar col suo certificato (`AccountProvider.kt:58-60, 77-80`): myGlass ha la stessa firma ma un altro nome di pacchetto, quindi lì non entra (e senza INTERNET non le servirebbe).

**Cosa cambia per chi non è Xonos, System UI o Bluetooth.** Due insiemi:

- `outside` (`PlaybackService.kt:360-373`): ci entra chi si collega e non è Xonos né `com.android.systemui` (`:677-682`). Finché non è vuoto vale `keeper.hold(Need.CAR)`: il Music Assistant sul telefono parte e resta acceso (`ServerKeeper.kt:61-62, 89-100`). Succede solo se Xonos usa il Music Assistant sul telefono ed è scaricato (`XonosApp.kt:101-111`); con un Music Assistant in casa non cambia niente. Nel log resta "Comanda da fuori: <pacchetto>" (`:680`).
- `trips` (`PlaybackService.kt:375-389`): ci entra chi chiede la radice del menu e non è Xonos, System UI né il Bluetooth (`:696-699`, `:847-850`). Finché non è vuoto è "un viaggio in auto": `listening.carTrip(true)` (`Listening.kt:160-168`) apre un intervallo in `per-te/car-sessions.json` (`Journal.kt:457-487`), e ogni ascolto cominciato lì dentro ha come luogo "auto" invece di "telefono" (`Journal.kt:304-305`). Con la cronologia spenta non si apre niente (`Journal.kt:482`).

Un client vecchio stile chiede la radice nel momento stesso in cui si collega (media3 `MediaLibraryServiceLegacyStub.java:83-185`, poi `MediaLibrarySessionImpl.java:142-161`): una Home con `MediaBrowserCompat` finisce sempre in tutti e due gli insiemi. La musica che fa partire dalla ricerca va quindi nel diario come ascoltata in auto. Quanto il luogo pesi sui consigli "Per te" non l'ho letto.

**Quando se ne va.** Un client media3 esce subito (`onDisconnected`, `:686-689`). Un client vecchio stile esce solo quando l'ultimo si slega dal servizio (`onUnbind`, `:254-265`); un controller vecchio stile che ha mandato comandi resta collegato fino a 5 minuti dopo l'ultimo (media3 `MediaSessionLegacyStub.java:131`; lo dice anche il commento a `:375-380`). Lasciato `CAR`, il server sul telefono resta acceso altri 2 minuti (`ServerKeeper.kt:62, 106-122`), o si ferma subito se il servizio muore (`:224-225`).

**Cosa fa partire un collegamento**, con Xonos fermo:

- il processo di Xonos e `PlaybackService.onCreate` (`:110-206`): motore audio, sessione, e `app.repo.acquire()` (`:177`), cioè il collegamento a Music Assistant in rete (`MaRepository.kt:66-70`);
- appena collegato, il telefono si presenta a Music Assistant come lettore (`sendspin.start`, `:453`); una volta per server e versione di Xonos, 30 secondi dopo scarica tutti gli artisti della libreria (`diagnose`, `:330-358`, `:865`);
- **un servizio in primo piano: no.** media3 lo porta in primo piano solo quando la musica suona o sta per suonare (`MediaNotificationManager.java:275-300`);
- **il server**: quello sul telefono, come detto sopra, solo se Xonos usa quello. Non ha una notifica sua: in tutta l'app l'unico servizio in primo piano è `PlaybackService`;
- **una notifica: può darsi.** media3 mostra la sua quando la coda non è vuota e lo stato non è IDLE (`MediaNotificationManager.java:377-388`), e `MaPlayer` dice READY ogni volta che la coda del telefono in Music Assistant ha un brano, anche in pausa (`MaPlayer.kt:219-230`). Collegandosi può quindi comparire il riquadro dell'ultimo brano, in pausa. Se su Android 17 si vede davvero: *non verificato*.

Quando la Home si slega e niente suona, il servizio viene distrutto e lascia tutto (`:210-240`): aprire e chiudere il collegamento a ogni ricerca rifà tutto ogni volta. Che Android distrugga un servizio solo legato è il suo comportamento normale: *non verificato* sul telefono.

## 2. La ricerca

**Il giro.** `MediaBrowserCompat.search(parole, extras, callback)` arriva a media3 (`MediaLibraryServiceLegacyStub.java:343-377`), che chiama `onSearch` di Xonos (`PlaybackService.kt:731-747`). Xonos cerca, tiene da parte l'elenco e avvisa; media3 chiede allora tutto l'elenco in una volta (`MediaLibraryServiceLegacyStub.java:646-699`; `onGetSearchResult`, `PlaybackService.kt:749-765`) e la Home riceve una sola risposta, `onSearchResult(parole, extras, voci)`.

**Cosa chiede a Music Assistant.** `music/search` con le parole e 25 risultati per tipo, senza dire quali tipi: libreria e tutti i servizi (`Library.kt:228-245, 508`).

**Cosa torna** (`Menu.kt:131-151`), in quest'ordine:

1. *I migliori*, al massimo uno per tipo. I tipi sono otto: artisti, brani, album, playlist, podcast, audiolibri, radio, generi (`Library.kt:537`). Per ogni tipo si sceglie tra i primi 5 il più somigliante: 3 punti se il nome è uguale alle parole, 2 se comincia così, 1 se le contiene tutte, 0 altrimenti. Se almeno uno ha punti, quelli a 0 spariscono. Ordine: per punti, e a parità nell'ordine dei tipi qui sopra (`Menu.kt:418, 476-501`). Una parola di tipo all'inizio o in fondo ("album …", "radio …", "podcast …", "artista …", "playlist …") mette davanti i primi 3 di quel tipo ed esce dalle parole cercate (`Menu.kt:446-456, 499-512`).
2. *Una cartella per tipo* che ha risultati non già tutti in cima: titolo "Brani", "Album"…, sottotitolo "N risultati". Si apre; solo quella dei brani si può anche suonare intera (`Menu.kt:144-149`).

Quindi al massimo 8 + 8 righe (11 + 8 con la parola di tipo). Gli altri risultati, fino a 25 per tipo, stanno dentro le cartelle: una richiesta in più per cartella (`subscribe` sul suo id), che non rifà la ricerca finché quelle parole sono tra le ultime 16 cercate (`Menu.kt:109-110, 153-164`). Dentro un tipo l'ordine è quello di Music Assistant: prima i nomi uguali e la libreria, poi i servizi alternati (Music Assistant `controller.py:479-692`, `helpers.py:54-91`).

**In quanto tempo.**

| Passo | Attesa scritta nel codice | Dove |
|---|---|---|
| Xonos non ancora collegato a Music Assistant | fino a 20 s; 45 s col server sul telefono, che viene svegliato | `PlaybackService.kt:473-496, 837, 840` |
| Risposta di `music/search` | fino a 45 s | `Library.kt:229` |
| Dentro Music Assistant | prima la libreria, poi i servizi insieme: ognuno ha 8 s, chi tarda resta fuori e continua da solo fino a 120 s per la volta dopo | Music Assistant `constants.py:21-28`, `controller.py:548-614, 2640-2741` |
| Le stesse parole di nuovo | subito per 10 minuti, se la prima volta hanno risposto tutti; per ogni servizio, 24 ore | Music Assistant `constants.py:29-35`, `controller.py:686-691` |

Chi viene da fuori non ha la ricerca veloce "solo libreria" dello schermo di Xonos (libreria dopo 350 ms, tutti i servizi dopo 1 s senza scrivere, la ricerca nuova ferma la vecchia: `PhoneModel.kt:1068-1123, 2039-2043`). Da fuori ogni richiesta è una ricerca intera in tutti i servizi (`Menu.kt:138-140, 155-159`), quelle di prima vanno avanti (`PlaybackService.kt:736-747`), e ogni elenco resta in una mappa che non si svuota mai (`:99, 744`). Le note di Xonos trattano a lungo i blocchi di Spotify per troppe richieste: per questo sul server del telefono la ricerca su Spotify è ridotta a 10 risultati per tipo (`/home/user/sirionero/xonos/CLAUDE.md:956-961`).

**Le parole escono dal telefono.** Vanno a Xonos, da lì a Music Assistant e ai servizi collegati (`Library.kt:229-231`). myGlass oggi promette che quello che si scrive esce dal telefono solo aprendo un risultato con un tocco o col tasto Vai (`/home/user/myGlass/CLAUDE.md`, sezione Ricerca).

**Se Music Assistant non risponde.** L'errore viene ingoiato e la Home riceve un elenco vuoto (`PlaybackService.kt:738-745`): non si distingue da "niente trovato". Lo stesso, subito, se Xonos non è configurato (`:478`; `MaRepository.kt:105-109`). `onError` arriva solo se le parole sono vuote o se fallisce la seconda metà del giro (`PlaybackService.kt:762-763`; media3 `MediaLibraryServiceLegacyStub.java:346-350`, `legacy/MediaBrowserServiceCompat.java:1646-1675`). Dopo una prima attesa andata a vuoto le ricerche seguenti rispondono vuoto subito, finché Xonos non si ricollega (`browsedOffline`, `:443-446, 478, 495`).

**Com'è un risultato** (`BrowseTree.kt:29-40`; conversione di media3, `LegacyConversions.java:333-345, 796-871`):

- **id** (`Menu.kt:59-67, 386-394`):
  - `play|<uri di Music Assistant>` per brano, radio, audiolibro: si suona e basta;
  - `open|<uri>` per album, artista, playlist, podcast, genere: si apre, e si può anche suonare tutto;
  - `find|<tipo>|<parole>` per una cartella di risultati.
  
  Lo schema è interno: è scritto solo in quel commento.
- **titolo**: il nome. **Sottotitolo**: per un brano "artisti · album", per un album "artisti · anno", per una playlist il proprietario, per un podcast l'editore, per un audiolibro gli autori; artisti, radio e generi non ne hanno (`Model.kt:209-220`).
- **si apre / si suona**: i due flag ci sono tutti e due per album, playlist, artisti, podcast e generi (`Model.kt:161, 170, 185`).
- **tipo**: nell'extra `androidx.media3.session.EXTRAS_KEY_MEDIA_TYPE_COMPAT`, un numero: 1 brano, 4 radio, 10 album, 11 artista, 12 genere, 13 playlist, 15 audiolibro, 16 podcast, 20 cartella (`BrowseTree.kt:45-57`; `LegacyConversions.java:821-823`; `MediaConstants.java:480-481`).
- Nient'altro: niente artista e album separati, durata, servizio di provenienza, "è in libreria", "è tra i preferiti".

**La copertina.** `iconUri` è `content://it.xonos.ma.art/img?v=<immagine>&s=256&h=<firma>` (`Artwork.kt:36-52`); senza immagine, `content://it.xonos.ma.art/icon/<nome>`, un disegno di Xonos (`:55-60, 127-148`). È un JPEG di 256 punti che Xonos stesso scarica da Music Assistant e tiene da parte (`MaRepository.kt:238-243`; `ArtCache.kt:16-40, 79`): myGlass non ha bisogno di rete.

- Si legge da un'altra app senza permessi: il provider è esportato e non ne chiede (`AndroidManifest.xml:50-53`), in sola lettura (`Artwork.kt:157-162`). Android dà accesso a un provider così a chiunque veda il pacchetto (GrapheneOS `17-qpr2`, `ActivityManager.java:5711-5722`), e myGlass vede Xonos perché dichiara già le app con un'icona (`/home/user/myGlass/app/src/main/AndroidManifest.xml:17-21`; `AppsFilterUtils.java:50-64, 131-149`). Mai provato su un telefono.
- Valgono solo gli indirizzi che Xonos ha dato (la firma, `Artwork.kt:106-110`). La chiave è salvata, quindi restano buoni dopo un riavvio (`Settings.kt:138-145`), ma niente lo promette.
- La prima lettura scarica dentro la chiamata: può fermarsi fino a 15 s (`ArtCache.kt:18`), e se Music Assistant non c'è dà `FileNotFoundException` (`Artwork.kt:160`). Va letta fuori dal thread principale, con un'immagine di riserva.

## 3. Far partire

**Cosa succede.** `playFromMediaId(id)` (dal `MediaController` di Android o da `MediaControllerCompat`, col token che dà il browser) arriva a media3 (`MediaSessionLegacyStub.java:607-612, 1113-1166`), che chiama `onSetMediaItems` (`PlaybackService.kt:767-776`) e poi `MaPlayer.handleSetMediaItems` (`MaPlayer.kt:679-723`). Lo stesso per `setMediaItems` di un client media3. Lì:

- conta una voce sola, la prima o quella di `startIndex` (`:680`);
- si aspetta che il telefono sia un lettore di Music Assistant: fino a 20 s, o fino a 60 s svegliando il server sul telefono (`:865-898, 1038, 1041`);
- `Menu.play` (`Menu.kt:169-188`) manda `player_queues/play_media` con `option: replace` (`Library.kt:271-297`): la coda del telefono viene **sostituita** e la musica parte subito, senza un "prepara" a parte (Xonos aspetta proprio che la coda suoni, `MaPlayer.kt:699-704`);
- `play|…` suona quella voce; `open|…` tutto l'album, la playlist, l'artista; `find|tracks|…` fino a 100 dei brani trovati (`Menu.kt:185, 190-197, 406`); le altre cartelle non si suonano (`:186`);
- `playFromSearch(parole)` suona il risultato migliore che si può suonare (`Menu.kt:173, 199-204`);
- la stessa voce chiesta due volte mentre parte non manda un secondo comando (`MaPlayer.kt:683-689`);
- "suona dopo" e "aggiungi in coda" da fuori non ci sono: `handleAddMediaItems` non fa niente (`MaPlayer.kt:761-762`) e il servizio non ha comandi suoi (nessun `onCustomCommand` né `onAddMediaItems`);
- se non riesce, il motivo arriva come errore della sessione, nella lingua scelta in Xonos (`PlaybackService.kt:149-158`; media3 `MediaSessionLegacyStub.java:1510-1524`).

**Dove suona.** Sempre sul telefono. La coda è quella del telefono come lettore di Music Assistant (`settings.playerId`: `PlaybackService.kt:130, 147`; `Settings.kt:59-65`), e l'audio esce da dove Android lo manda: altoparlante, cuffie, Bluetooth. Il servizio va in primo piano con la sua notifica. Una cassa di Music Assistant non si può scegliere: "Suona su" è una scelta dello schermo di Xonos (`PhoneModel.kt:1181, 1193`), e il menu per chi viene da fuori non la guarda.

**Aprire Xonos su quell'album o artista: no.** L'activity ha solo il filtro dell'icona, nessun deep link (`AndroidManifest.xml:72-81`), e legge un solo extra, `player` (vero o falso), che apre il lettore a schermo intero (`MainActivity.kt:63, 95-103, 157`). Anche l'Intent che la sessione offre apre quello (`PlaybackService.kt:162-171`). Le funzioni per aprire una pagina ci sono, ma solo dentro l'app (`PhoneModel.kt:238, 249`).

Quello che una Home può fare oggi: far partire la voce e aprire Xonos sul lettore. Oppure mostrare lei il contenuto, perché `open|<uri>` si sfoglia: un album o una playlist danno i brani (suonano l'album da lì), un artista i brani più ascoltati, gli album e tutti i brani, un podcast gli episodi (`Menu.kt:286-323`).

## 4. Client vecchio stile e media3-session

**Sì, `MediaBrowserCompat` arriva a tutto.** Letto in media3 1.11.1, la versione che Xonos usa:

- il servizio risponde all'azione dei browser vecchi (`MediaSessionService.java:471-506`) e il collegamento passa da `onConnectAsync` (`MediaSessionServiceLegacyStub.java:70-122`);
- la radice dice che la ricerca c'è, con l'extra `android.media.browse.SEARCH_SUPPORTED` (`MediaLibraryServiceLegacyStub.java:158-160`; `legacy/MediaConstants.java:172-173`);
- sfogliare, una voce, cercare: `MediaLibraryServiceLegacyStub.java:248-377`;
- far partire: `playFromMediaId`, `playFromSearch` e i tasti (`MediaSessionLegacyStub.java:579-619`).

La ricerca passa da un canale che parla solo la libreria di compatibilità (`CLIENT_MSG_SEARCH`: `legacy/MediaBrowserProtocol.java:133`, `legacy/MediaBrowserServiceCompat.java:1434, 1646-1675`). Il `MediaBrowser` di Android 17 non ha nessun metodo per cercare (GrapheneOS `17-qpr2`, `media/java/android/media/browse/MediaBrowser.java`: solo `connect`, `subscribe`, `getItem`). Quindi sfogliare e far partire si può anche senza libreria, cercare no.

myCar fa già esattamente questo, con `androidx.media:media:1.6.0`: il browser di Android per sfogliare, `MediaBrowserCompat.search` per cercare, `playFromMediaId` per far partire (`CarMedia.kt:278-305, 765-829, 805`; `gradle/libs.versions.toml:20`). Per trovare le app musicali dichiara `<queries>` con l'azione `android.media.browse.MediaBrowserService` (`AndroidManifest.xml:134-137` di myCar); myGlass oggi vede solo le app con un'icona, che per Xonos basta. Le note di Xonos dicono che Gearslip cerca allo stesso modo (`/home/user/sirionero/xonos/CLAUDE.md:297-301`). I commenti di myCar avvisano che altre app musicali rifiutano chi non conoscono (Spotify, Audiobookshelf: `CarMedia.kt:272-277, 310-312`): *non verificato*.

Limiti di questa strada: una risposta sola con tutto l'elenco, tagliato a 256 KB (`MediaUtils.java:44`, `MediaLibraryServiceLegacyStub.java:460`; quello della ricerca di Xonos è molto più corto); nessun codice di errore; e la radice chiesta per forza al collegamento, che per Xonos vuol dire "auto" (punto 1).

**Con `media3-session` servirebbe:**

- `MediaBrowser.Builder(context, SessionToken(context, ComponentName("it.xonos.ma", "it.xonos.ma.playback.PlaybackService"))).buildAsync()`;
- `search(parole, params)`, poi `Listener.onSearchResultChanged`, poi `getSearchResult(parole, pagina, quante, params)` (`MediaBrowser.java:295-299, 479-487, 501-513`);
- `setMediaItem(MediaItem.Builder().setMediaId(id).build())` per far partire.

Darebbe pagine, codici di errore, l'uscita detta subito a Xonos, e la possibilità di cercare senza chiedere la radice, quindi senza aprire il "viaggio in auto" (`trips` si riempie solo in `onGetLibraryRoot`, `PlaybackService.kt:691-701`); `outside` resterebbe. Costa una dipendenza che l'utente non ha approvato, e non piccola: porta Guava, `lifecycle-service`, `media3-datasource`, `concurrent-futures` e comunque `androidx.media` 1.7.0 (`libraries/session/build.gradle.kts:27-34`, `libraries/common/build.gradle.kts:36`, `gradle/libs.versions.toml:36`), e il suo manifest aggiunge all'app un'activity esportata, `BluetoothValidationActivity` (`libraries/session/src/main/AndroidManifest.xml`). La ricerca resterebbe la stessa, perché è la stessa `onSearch`.

**Lo stato di `androidx.media`** (*documentazione*: https://developer.android.com/jetpack/androidx/releases/media, letta oggi). L'ultima versione è la 1.8.0 del 6 maggio 2026, e la sua sola novità è che tutta la libreria è segnata come deprecata a favore di media3; la 1.7.1 è del 13 agosto 2025. Dalla 1.4.3 la libreria non aggiunge più da sé la riga `<queries>`: la scrive l'app. Il modulo non c'è più nel ramo `androidx-main` di androidx/androidx (elenco dei file, letto oggi). Funziona ancora perché il protocollo è quello che media3 continua a servire. L'artefatto sul Maven di Google non l'ho potuto aprire: il proxy della sessione lo blocca.

## 5. Cosa manca in Xonos

Solo l'elenco: per cambiare Xonos si chiede all'utente.

1. Un modo perché una Home non conti come auto: oggi apre un viaggio in auto nel diario e tiene acceso il Music Assistant sul telefono (`PlaybackService.kt:677-682, 696-699`; gli esclusi sono solo System UI e Bluetooth, `:847-850`).
2. Una ricerca per chi viene da fuori che risponda subito con la libreria, che si possa fermare e che non cerchi a ogni richiesta in tutti i servizi; e la mappa dei risultati del servizio che si svuoti (`:99, 731-747`).
3. Dire "Music Assistant non risponde" o "Xonos non è configurato" invece di un elenco vuoto, e non far aspettare 20–45 secondi chi non è un'auto (`:473-496, 738-745`).
4. Un elenco dei risultati piatto, per tipo, in una risposta sola (oggi: i migliori più le cartelle).
5. Nei risultati, dichiarati e non da ricavare dall'id: tipo, uri di Music Assistant, artista e album separati, durata, servizio, "in libreria" (`BrowseTree.kt:29-40`); e uno schema degli id promesso, non solo un commento (`Menu.kt:59-67`).
6. Le scritte delle cartelle nella lingua di chi chiede: oggi sono in quella scelta in Xonos (`PlaybackService.kt:147`).
7. Un Intent o un deep link per aprire Xonos su un album, un artista, una playlist o una ricerca (`AndroidManifest.xml:72-81`; `MainActivity.kt:101-103`).
8. Da fuori: scegliere dove suonare (una cassa di Music Assistant), "suona dopo" e "aggiungi in coda" (`MaPlayer.kt:761-762`; `Menu.kt:169-188`).
9. Un collegamento "solo per cercare", che non accenda il lettore, non presenti il telefono a Music Assistant e non possa far comparire la notifica (`PlaybackService.kt:110-206, 453`).
10. Copertine senza attesa: oggi la prima lettura scarica dentro la chiamata, fino a 15 s (`ArtCache.kt:18, 24-40`).

## Non verificato

- Niente visto su un telefono o in un emulatore; nessun tempo misurato.
- Se il Xonos dell'utente usa il Music Assistant sul telefono o uno in casa: da questo dipende se `outside` costa batteria.
- Quale versione di Music Assistant ha l'utente. Ho letto il ramo `stable_2.10` (commit `34a324d`); il server che Xonos mette sul telefono è il pacchetto `2.10.8-13` (`/home/user/sirionero/xonos/gradle.properties:9`).
- Se collegandosi compare davvero la notifica del brano in pausa.
- Legarsi al servizio e leggere le copertine da myGlass su Android 17: letto nei sorgenti di GrapheneOS `17-qpr2`, mai provato. Con Xonos in un altro profilo (Spazio privato, lavoro), mai aperto dopo l'installazione o fermato a forza non so cosa succede.
- Le altre app musicali: qui ho letto solo Xonos.

## File

Xonos, sotto `/home/user/sirionero/xonos/`:

- `app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`, `gradle.properties`, `CLAUDE.md`
- `app/src/main/java/it/xonos/ma/playback/`: `PlaybackService.kt`, `BrowseTree.kt`, `Menu.kt`, `Artwork.kt`, `MaPlayer.kt`, `Listening.kt`
- `app/src/main/java/it/xonos/ma/data/`: `Library.kt`, `MaRepository.kt`, `Model.kt`, `ArtCache.kt`, `Settings.kt`, `AccountProvider.kt`, `MyCarBridge.kt`, `taste/Journal.kt`
- `app/src/main/java/it/xonos/ma/phone/`: `MainActivity.kt`, `ui/SearchScreen.kt`, `model/PhoneModel.kt`, `model/ServerKeeper.kt`
- `app/src/main/java/it/xonos/ma/XonosApp.kt`

Altri cloni: `/home/user/myGlass/app/src/main/AndroidManifest.xml`, `/home/user/myGlass/app/build.gradle.kts`, `/home/user/myGlass/CLAUDE.md`; myCar (commit `54fec93`) `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/media/CarMedia.kt`, `/home/user/sirionero/mycar/app/src/main/AndroidManifest.xml`, `/home/user/sirionero/mycar/gradle/libs.versions.toml`.

Sorgenti scaricati (copie sotto `/tmp/claude-0/s/152947695241/scratchpad/search-design/src/`):

- `media3/`: media3 1.11.1, da `https://raw.githubusercontent.com/androidx/media/1.11.1/libraries/session/src/main/java/androidx/media3/session/` (i file `legacy_*` vengono dalla sottocartella `legacy/`, `m3_MediaBrowser.java` e `m3_SessionToken.java` sono `MediaBrowser.java` e `SessionToken.java`), più `libraries/session/build.gradle.kts`, `libraries/common/build.gradle.kts`, `gradle/libs.versions.toml`, `libraries/session/src/main/AndroidManifest.xml`.
- `ma/`: Music Assistant, da `https://raw.githubusercontent.com/music-assistant/server/stable_2.10/music_assistant/controllers/music/` (`controller.py`, `constants.py`, `helpers.py`).
- `gos17/`: Android 17 di GrapheneOS, da `https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17-qpr2/` (`core/java/android/app/ActivityManager.java`, `services/core/java/com/android/server/pm/AppsFilterUtils.java`, `services/core/java/com/android/server/am/ContentProviderHelper.java`, `media/java/android/media/browse/MediaBrowser.java`).