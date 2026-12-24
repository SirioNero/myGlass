# Musica da una Home: i fatti di Android

24 dicembre 2026. Sola lettura: nessun clone toccato, niente push, nessuna corsa di Actions. **Niente di quello che segue è stato visto su un telefono.**

**Sigle.** [S] letto nel sorgente · [D] letto nella documentazione · [NV] non verificato.

**Sorgenti** (copie in `/tmp/claude-0/s/152947695241/scratchpad/search-design/music/src/`):
- `fb` = `GrapheneOS/platform_frameworks_base`, ramo `17-qpr2`
- `mp` = `GrapheneOS/platform_packages_providers_MediaProvider`, ramo `17-qpr2`
- `ax` = `androidx/androidx`, commit `19a064aec8f76ba3a43976496afa3fb7b90b233f` (androidx.media 1.8.0-alpha01; la nota di rc01 dice "nessuna modifica", quella di 1.8.0 solo la deprecazione), sotto `media/media/src/main/java/`
- `m3` = `androidx/media`, tag `1.11.2`, sotto `libraries/session/src/main/java/androidx/media3/session/`
- `uamp` = `android/uamp`, ramo `main` (l'esempio di Google)

## 1. Cercare dentro un'app di musica

**La piattaforma non cerca.** `android.media.browse.MediaBrowser` ha connect, disconnect, getRoot, getExtras, getSessionToken, subscribe, unsubscribe, getItem: nessun `search`. [S] `fb media/java/android/media/browse/MediaBrowser.java`; `fb media/java/android/service/media/IMediaBrowserService.aidl` L14-25.

**`MediaBrowserCompat.search`, sul filo.** [S]
1. Alla connessione il client aggiunge ai rootHints `extra_client_version` e `extra_calling_pid` (`ax android/support/v4/media/MediaBrowserCompat.java` L1670-1671).
2. Un servizio fatto con la libreria risponde mettendo negli extra della radice `extra_service_version`, `extra_messenger` (il binder di un `Messenger`) e `extra_session_binder` (`ax androidx/media/MediaBrowserServiceCompat.java` L356-399; nomi in `ax androidx/media/MediaBrowserProtocol.java` L49-53).
3. Il client registra il suo messenger (messaggio 6) e manda la ricerca come messaggio 8, `CLIENT_MSG_SEARCH`, con `data_search_query`, `data_search_extras`, `data_result_receiver` (`MediaBrowserCompat.java` L1920-1949, L2251-2258; `MediaBrowserProtocol.java` L180, L199).
4. Il servizio chiama `onSearch(query, extras, result)` dell'app e risponde sul receiver: codice 0 con `search_results` = array di `MediaBrowserCompat.MediaItem` (id, titolo, sottotitolo, icona come bitmap o indirizzo, sfogliabile o riproducibile), oppure codice -1 (`MediaBrowserServiceCompat.java` L159-172, L1639-1648, L1841-1866). Al client arriva `SearchCallback.onSearchResult` o `onError` (`MediaBrowserCompat.java` L932-953, L2310-2345).
5. Una sola transazione binder: niente pagine, niente scadenza. Query vuota: eccezione (L421-430).
- Servizio che estende quello della piattaforma, senza libreria: niente `extra_messenger`, `onError` subito (L1854-1864).
- App che non ha scritto `onSearch`: `onError` (`MediaBrowserServiceCompat.java` L1431-1435).

**Con un servizio media3 (`MediaLibraryService`).** [S]
- Risponde ai browser vecchi se il manifest dichiara anche l'azione `android.media.browse.MediaBrowserService` (`m3 MediaSessionService.java` L471-506).
- Stesso formato sul filo, di proposito (`m3 legacy/MediaBrowserServiceCompat.java` L1434-1444, L1646-1667).
- La ricerca è in due tempi: `onSearch` dell'app, poi l'app chiama `notifySearchResultChanged`, e solo allora la libreria chiede `onGetSearchResult` e risponde (`m3 MediaLibraryServiceLegacyStub.java` L343-377, L645-699). L'elenco è tagliato a quanto sta in una transazione (L451-460).
- Se l'app non chiama mai `notifySearchResultChanged` al client non arriva niente: serve una scadenza nostra.
- Negli extra della radice media3 mette `android.media.browse.SEARCH_SUPPORTED`, vero se quel chiamante può cercare (L158-160; `m3 legacy/MediaConstants.java` L172-173). UAMP fa lo stesso (`uamp common/src/main/java/com/example/android/uamp/media/MusicService.kt` L280).

**Manifest.**
- `<queries><intent><action android:name="android.media.browse.MediaBrowserService"/></intent></queries>` è una dichiarazione, non un permesso: il permesso è `QUERY_ALL_PACKAGES`. [D] https://developer.android.com/training/package-visibility e `/declaring`.
- Dalla 1.5.0 `androidx.media` non la aggiunge più da sé. [D] https://developer.android.com/jetpack/androidx/releases/media
- La visibilità è per pacchetto: basta che un `<intent>` dei `<queries>` trovi un componente qualsiasi dell'altra app. [S] `fb services/core/java/com/android/server/pm/AppsFilterUtils.java` L50-64.
- myGlass dichiara già MAIN (`/home/user/myGlass/app/src/main/AndroidManifest.xml` riga 19), quindi vede già ogni app con un'icona, servizi compresi; la riga nuova aggiunge solo le app di musica senza icona. Dedotto dal sorgente: [NV].
- Le app si trovano con `queryIntentServices`. Anche Signal e Molly hanno quel servizio, per le note vocali: myCar tiene solo chi si dichiara "media" per l'auto. [S] `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/media/MediaCatalog.kt`.

**App che accettano solo chiamanti noti.**
- Decide `onGetRoot(pacchetto, uid, hints)` dell'app; `null` è connessione rifiutata, senza motivo. [S] `ax MediaBrowserServiceCompat.java` L356-399.
- Esempio di Google: è "noto" chi è l'app stessa, il sistema, una firma in elenco, chi ha `MEDIA_CONTENT_CONTROL`, **o un'app con l'accesso alle notifiche acceso**. Gli altri si connettono a una radice vuota; `onSearch` lì non controlla chi chiama. [S] `uamp .../PackageValidator.kt` L111-140; `MusicService.kt` L267-307, L354-373.
- media3 da 1.11.0, se l'app non scrive `onConnect`: tutti si connettono, chi non è fidato può solo leggere. Leggere comprende cercare; far partire no. Fidato: stessa app, sistema, `MEDIA_CONTENT_CONTROL`, accesso alle notifiche acceso. [S] `m3 MediaSession.java` L703-721, L1640-1675, L2413-2462; `SessionCommand.java` L107-117; `legacy/MediaSessionManager.java` L235-306; `RELEASENOTES.md` L324-326.
- Spotify rifiuta la libreria a chi non conosce e per `playFromSearch` ascolta solo Google; Audiobookshelf lascia sfogliare solo i pacchetti di Google; Metrolist e ViVi rispondono alla ricerca. Sono commenti dell'autore in myCar (`.../media/CarMedia.kt`, `.../host/KnownApps.kt`): [NV] nel sorgente di quelle app.
- Xonos (media3 1.11.1) accetta tutti con tutti i comandi e cerca chiedendo a Music Assistant. [S] `/home/user/sirionero/xonos/app/src/main/java/it/xonos/ma/playback/PlaybackService.kt` L673-684, L731-766.
- Ma Xonos oggi prende per un viaggio in auto chiunque sfogli e non sia lui, System UI o il Bluetooth (L691-701), e segna `Need.CAR` per chiunque si colleghi (L673-684): myGlass (`io.github.sirionero.myglass`, e `.dev`) lì va riconosciuta. [S]

**Le parole escono.** Ogni lettera mandata a `search` arriva a un'app che ha INTERNET. `CLAUDE.md` di myGlass promette che quello che si scrive "esce dal telefono solo aprendo un risultato in un'altra app, con un tocco o col tasto Vai". [S] `/home/user/myGlass/CLAUDE.md`.

**Le due librerie.**

| | `androidx.media:media` | `androidx.media3:media3-session` |
|---|---|---|
| Ultima stabile | 1.8.0, 6 maggio 2026 [D] | 1.11.2 (1.12.0 in RC) [D] https://developer.android.com/jetpack/androidx/releases/media3 |
| Stato | in 1.8.0 tutto `@Deprecated` ("usa media3"); 1.7.1 (13 agosto 2025) è l'ultima senza avvisi [D]; [S] `ax media/media/api/current.txt` L4-19 | attiva |
| Licenza | Apache-2.0 [S] | Apache-2.0 [S] |
| Dipendenze | `androidx.core`, `annotation`, `collection`, `jspecify` [S] `ax media/media/build.gradle`. myGlass le ha già con core-ktx e Compose: dedotto, [NV] con Gradle | `media3-common` (porta Guava 33.3.1), `media3-datasource`, `lifecycle-service`, `concurrent-futures`, **e `androidx.media` 1.7.0 stessa** [S] `m3 libraries/session/build.gradle.kts` L27-34, `libraries/common/build.gradle.kts` L36-47 |
| Nel manifest | niente [S] (nessun manifest nel modulo) | un'activity esportata in più, `BluetoothValidationActivity` [S] `m3 libraries/session/src/main/AndroidManifest.xml` |
| API | callback | `ListenableFuture` e `ImmutableList` di Guava nelle firme di `search` e `getSearchResult` [S] `m3 MediaBrowser.java` L479-504 |
| minSdk | [NV] (myGlass è 33: non conta) | 23 [S] `m3 gradle/libs.versions.toml` |
| Peso | [NV]. A memoria: AAR sui 300 KB, nell'APK con R8 molto meno | [NV]. A memoria: session e common oltre 1,5 MB prima di R8, più Guava |

- Sul filo sono la stessa cosa, e media3-session contiene l'altra: per restare piccoli va `androidx.media:media`.
- Il Maven di Google da questa sessione non si raggiunge: i pesi veri si leggono dall'APK della Build, prima e dopo.
- R8: i nomi di `MediaBrowserCompat$MediaItem`, `MediaDescriptionCompat` e `MediaBrowserCompat$SearchResultReceiver` viaggiano tra processi dentro un Parcel (`MediaBrowserCompat.java` L1866, L2251-2258) e non vanno rinominati. [S]
- myGlass offusca e non ha regole sue (`/home/user/myGlass/app/build.gradle.kts` righe 52-54). myCar ha `-dontobfuscate`, quindi non prova niente. Se l'AAR porta le sue regole: [NV].

## 2. Far partire un risultato

- Dal browser connesso si prende `getSessionToken()`; `MediaController(context, token)` non chiede permessi: il token è il permesso. [S] `fb MediaBrowser.java` L279-290; `fb media/java/android/media/session/MediaController.java` L58-69, L103-117.
- Con quel controller un'app qualunque legge stato e metadati e manda i comandi: play, pausa, avanti, `playFromMediaId(id, extras)` (L733-743), `playFromSearch(parole, extras)` (L754-765), che non dà un elenco: l'app sceglie cosa suonare. [S]
- myGlass non ha bisogno di un servizio in primo piano né di un permesso. [S]
- Android gira il comando all'app (`fb services/core/java/com/android/server/media/MediaSessionRecord.java` L1981-2003), che può non obbedire. Una media3 da 1.11.0 con le scelte di serie lo ignora, in silenzio, se chi chiama non è fidato: serve `COMMAND_SET_MEDIA_ITEM` (`m3 MediaSessionLegacyStub.java` L607-619, L1113-1130). [S]
- L'app parte in background. Insieme al comando, se chi comanda è sullo schermo, Android le dà 10 secondi per avviare un servizio in primo piano coi diritti "mentre è in uso". [S] `fb .../media/MediaSessionService.java` L879-918; `MediaSessionDeviceConfig.java` L34, L45-46; `fb .../am/ActiveServices.java` L9792-9925.
- Android 17, "Background audio hardening": per suonare, prendere il focus audio o cambiare volume serve un'activity visibile o un servizio in primo piano; per un'app fatta per API 37 quel servizio deve avere i diritti "mentre è in uso". Se no fallisce in silenzio. [D] https://developer.android.com/about/versions/17/changes/bg-audio
- Come si incastrano: nei 10 secondi il controllo passa comunque (`fb .../appop/AppOpsUidStateTrackerImpl.java` L144-163); un servizio in primo piano partito lì tiene il diritto finché vive (`fb .../am/psc/OomAdjusterImpl.java` L1806-1826); mentre myGlass è sullo schermo e collegata il diritto passa anche dal collegamento (`fb .../am/psc/OomAdjuster.java` L2333-2339). [S]
- Quindi sì, Android 17 la lascia suonare, se l'app avvia il suo servizio entro 10 secondi dal comando.
- [NV]: un'app che ci mette di più, dopo che myGlass ha lasciato lo schermo. Xonos aspetta Music Assistant fino a 20 secondi (`PlaybackService.kt` L837).
- Il browser della piattaforma si collega con `BIND_INCLUDE_CAPABILITIES`: finché è collegata, l'app di musica ha i diritti "mentre è in uso" di myGlass (posizione, microfono, se ha quei permessi). [S] `fb MediaBrowser.java` L467-473; `fb core/java/android/content/Context.java` L503-515.
- Senza libreria e senza collegarsi: l'intent `android.media.action.MEDIA_PLAY_FROM_SEARCH` con `SearchManager.QUERY` apre l'app e le chiede di suonare quelle parole; `android.intent.action.MEDIA_SEARCH` apre la sua ricerca. [S] `mp apex/framework/java/android/provider/MediaStore.java` L648, L668. Quali app li accettano: [NV].

## 3. La musica nei file del telefono

- Sì: chi ha "tutti i file" vede tutte le righe, senza `READ_MEDIA_AUDIO`. "Apps that have permission to manage external storage can work with all files", e la query non riceve filtri. [S] `mp src/com/android/providers/media/MediaProvider.java` L13375-13384, L7434-7449; `mp .../util/PermissionUtils.java` L115-120.
- Con gli Storage Scopes di GrapheneOS si vedono i brani delle cartelle date, ma solo su `Audio.Media` e `Files`: album, artisti e generi no ("these Uri types don't support scoped access"). [S] `MediaProvider.java` L7491-7518; `mp .../StorageScopesHooks.java` L194-212.
- Non ci sono: i file in cartelle nascoste o con `.nomedia`, che lì non contano come audio (`mp .../scan/ModernMediaScanner.java` L2170-2174), e gli altri profili. [S]
- Colonne: `_id`, `title`, `artist`, `album`, `album_id`, `duration`, `mime_type`, `_display_name`, `relative_path`, `volume_name`, `is_music`, `is_podcast`, `is_audiobook`, `is_recording`, `track`, `year`. [S] `MediaStore.java` L2337-2840, L4200-4420.
  - Senza tag: titolo = nome del file, artista = `<unknown>`, album = nome della cartella (`ModernMediaScanner.java` L1441, L1617-1618). [S]
  - `is_music` viene dal percorso: vale 1 se il file non è sotto Ringtones, Notifications, Alarms, Podcasts, Audiobooks o Recordings (`mp .../util/FileUtils.java` L1740-1769). Un vocale in una cartella qualsiasi è "musica". [S]
  - `title`, `artist`, `album`, `duration` ci sono anche in `MediaStore.Files` (`MediaProvider.java` L7250-7252; `MediaStore.java` L2756-2816). [S]
- Ordinamento e limite vanno nel Bundle di `query`: `QUERY_ARG_SORT_COLUMNS` con `QUERY_ARG_SORT_COLLATION` (diventa `COLLATE NOCASE`) e `QUERY_ARG_LIMIT`. [S] `mp .../util/DatabaseUtils.java` L301-367.
- Un `LIMIT` scritto dentro l'ordinamento non viene più recuperato per chi è fatto per Android 11 o dopo, e la grammatica è stretta (`MediaProvider.java` L4515-4523, L6892-6899). [S] Che errore dia: [NV].
- `LIKE` funziona (`title LIKE ? OR artist LIKE ? OR album LIKE ?`), ma `%parola%` non usa indici (`mp .../DatabaseHelper.java` L1979-1992). [S] Per SQLite maiuscole e minuscole sono uguali solo in ASCII e gli accenti contano, quindi "perche" non trova "Perché": a memoria, [NV].
- Le vecchie URI `audio/search/...` non ci sono più (`mp .../LocalUriMatcher.java`). Resta `?filter=`, che ignora gli accenti, ma il sorgente lo chiama "legacy" e non è pubblico (`MediaProvider.java` L6788-6795, L6935). [S]
- Costo con diecimila brani: [NV] su un telefono. Su questa macchina (SQLite di Python, 10 000 brani tra 60 000 file) una `LIKE` su tre colonne costa 8 ms e leggerli tutti 23 ms. Script: `/tmp/claude-0/s/152947695241/scratchpad/search-design/music/tools/like_bench.py`.
- Copertina: `ContentResolver.loadThumbnail(uri del brano, Size, null)`. MediaProvider la prende dal file (immagine incorporata, se no un `.jpg` della cartella, `albumart.jpg` per primo; mai in Download), la tiene in `Music/.thumbnails`, e per l'audio non controlla i permessi. Senza copertina: eccezione. [S] `fb core/java/android/content/ContentResolver.java` L4345-4384; `MediaProvider.java` L9942-9982, L11527-11580, L11592-11594; `fb media/java/android/media/ThumbnailUtils.java` L148-208.
- `content://media/external/audio/albumart/<album_id>` porta allo stesso posto (`MediaProvider.java` L11341-11346). [S]
- Aprire: `Intent(ACTION_VIEW).setDataAndType(<uri del brano>, <mime>).addFlags(FLAG_GRANT_READ_URI_PERMISSION)`. MediaProvider concede il permesso al lettore se myGlass vede la riga (`MediaProvider.java` L4297-4362; `mp AndroidManifest.xml` L130-134). [S] Chi lo apre lo decide Android; se nessuno, `ActivityNotFoundException`.
- **myGlass 0.3.0 fa già quasi tutto** in `/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/Files.kt`: legge `MediaStore.Files` una volta (L45), dà ai file audio l'URI di `Audio.Media` (L105-109), li apre così (L84), sa chiedere la miniatura (L77). [S]
- Mancano titolo, artista e album (oggi cerca nome del file e cartella) e la copertina per l'audio: `hasPicture` vale solo per immagini e video (`.../search/Results.kt` L313, L337). [S]

## 4. Lo stato di quello che suona

- Senza accesso alle notifiche, col token del browser: sì. `getMetadata()` (titolo, artista, album, durata, copertina), `getPlaybackState()` e `registerCallback()` non controllano chi chiama. [S] `fb MediaSessionRecord.java` L2196-2210, L2499-2516.
  - La copertina c'è come bitmap se l'app la mette. Se mette solo un indirizzo, myGlass può aprire un `content://` leggibile (Xonos ha `ArtworkProvider`, esportato) e mai un `https://`. Android toglie i `content://` che l'app non può dare (L1437-1475). [S]
  - Limiti: bisogna collegarsi a ogni app, cosa che la sveglia; vale solo per chi accetta; il token può non valere più dopo la disconnessione (`fb MediaBrowser.java` L279-290). [S]
- Con l'accesso alle notifiche: `MediaSessionManager.getActiveSessions(<componente del listener>)` dà i controller di tutte le sessioni attive, in ordine d'importanza, senza svegliare nessuno; `addOnActiveSessionsChangedListener` avvisa dei cambi. Senza accesso: `SecurityException`. [S] `fb media/java/android/media/session/MediaSessionManager.java` L201-219, L414; `fb MediaSessionService.java` L930-939, L1701-1713, L2752-2767.
  - L'altra strada, `MEDIA_CONTENT_CONTROL`, è `signature|privileged` (`fb core/res/AndroidManifest.xml` L7939-7940). [S]
  - myCar fa già così, anche per Spotify (`CarMedia.kt` L346-372; `KnownApps.kt`). [S]
  - Lo stesso accesso rende myGlass "fidata" per media3 e per le app fatte come l'esempio di Google: i comandi passano (vedi punto 1). [S]

## Da sapere

- Non verificati: i pesi delle librerie; le regole R8 dentro l'AAR; il minSdk di `androidx.media` 1.8.0; Spotify, Audiobookshelf, Metrolist e ViVi (solo dai commenti di myCar); quali app accettano `MEDIA_PLAY_FROM_SEARCH`; i tempi su un telefono; un'app che avvia il servizio dopo i 10 secondi.
- All'inizio ho scaricato alcuni file anche in `/tmp/claude-0/s/152947695241/scratchpad/search-design/src/fb17` e `/tmp/claude-0/s/152947695241/scratchpad/search-design/src/fb17q2`, cartelle di altri agenti. Non ho cancellato niente. `/tmp/claude-0/s/152947695241/scratchpad/search-design/src/fb17/MediaBrowser.java` contiene solo "404: Not Found": non è un sorgente.

## Cosa consiglio (dieci righe)

1. Libreria: `androidx.media:media`, già approvata, e non media3-session. La 1.7.1 se non si vogliono avvisi di deprecazione, la 1.8.0 se si vuole l'ultima: il codice è lo stesso.
2. Manifest: solo la riga `<queries>`, nessun permesso. Per R8 una regola `-keep` nostra sui Parcelable di `android.support.v4.media`.
3. Prima i file: costano poco e niente esce dal telefono. Tre colonne in più nella lettura di `Files.kt`, copertina con `loadThumbnail`, apertura com'è già; il confronto delle parole in memoria con `Names.kt`, non con `LIKE`.
4. Le app di musica spente finché l'utente non le accende, una per una, nella pagina "Ricerca": lì le parole escono a ogni lettera, e la pagina oggi promette il contrario.
5. Collegarsi quando la ricerca si apre, con una scadenza nostra per connessione e risposta, e staccarsi quando si chiude; chiedere solo a chi dice `SEARCH_SUPPORTED`.
6. Far partire con `playFromMediaId` mentre myGlass è sullo schermo, restando collegati finché lo stato dice che suona; se dopo qualche secondo non cambia niente, aprire l'app.
7. Per chi non si lascia cercare (Spotify): una riga "Suona … in …" con `MEDIA_PLAY_FROM_SEARCH`, solo se l'app lo accetta. Le parole escono solo al tocco.
8. Xonos: una piccola modifica perché riconosca myGlass e non la prenda per un'auto. È un altro repository: va chiesto all'utente.
9. Il widget di quello che suona: con l'accesso alle notifiche (già approvato, facoltativo) e `getActiveSessions`; senza accesso, niente widget.
10. Tutto letto, niente visto: prima di pubblicare, una prova sul telefono con Xonos e un'app di F-Droid, anche con l'APK della release.