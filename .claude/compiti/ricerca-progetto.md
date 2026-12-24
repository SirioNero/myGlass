# La ricerca dentro le altre app — progetto, versione definitiva dopo i due critici

24 dicembre 2026. myGlass `main` 414aa95 (i sorgenti sono quelli di a0a4edd: tra i due commit cambia solo `.claude/STATO.md`, visto con `git diff --stat`), Plancia `main` 5e92c3a, Xonos `main` 9493ef0. **Niente di quello che segue è stato visto su un telefono.**

**Come sono segnati i fatti.** [S] letto nel sorgente da me, in questa stesura o nella prima; [Sc] letto nel sorgente da uno dei due critici e non riaperto da me; [Sr] letto dai sei raccoglitori di fatti e non riaperto; [D] letto nella documentazione; [NV] non verificato. `MG/` = `app/src/main/java/io/github/sirionero/myglass/` in `/home/user/myGlass`. `PL/` = `/home/user/home-assistant-on-gearslip/app/src/main/`. `XO/` = `/home/user/musicassistantserver-on_android/app/src/main/java/it/xonos/ma/`. `src/`, `security/`, `critic/`, `aosp17/` sono le copie dei sorgenti di Android 17 (GrapheneOS), delle librerie e delle app sotto `/tmp/claude-0/s/152947695241/scratchpad/search-design/`.

La richiesta dell'utente di un agente che guardi l'estetica di tutta l'app riguarda il coordinatore, che l'ha già avviata (`.claude/STATO.md` r. 34-38): qui ogni compito dice di leggere `.claude/compiti/estetica.md`, se c'è.

## 0. Cosa è cambiato dopo i critici, in dieci righe

1. Il focus non è più in questo lavoro: ha un padrone solo, `feature/focus` (`.claude/STATO.md` r. 25-27 [S]).
2. Il lavoro di myGlass è tagliato in cinque compiti in fila: uno piccolo da fare subito e quattro rami, ognuno unito prima del prossimo.
3. Casa: con un tocco solo luci, ventilatori, tapparelle, lettori e aspirapolvere. Prese, clima, scene, script e pulsanti restano senza tasto finché l'utente non accende un secondo interruttore in Plancia, e in myGlass vogliono un secondo tocco di conferma.
4. La chiave di Home Assistant (il token) passa dalla porta solo su `https`. Con il solo `http` serve un terzo interruttore in Plancia, che dice il rischio, e mai sulla sola rete cellulare.
5. Il patto non si contraddice più sui verbi: `act` accetta ogni verbo della tabella per quel tipo, e una luce già accesa risponde "fatto". In più: `number`, `unit`, `count`, `stamp`, l'esito `changed`.
6. La musica dentro le app non parte mai da sola: le parole vanno a un'app solo con un tocco su "Cerca … in <app>". È l'ultimo ramo, o nessuno.
7. L'ascoltatore delle notifiche tiene solo le chiavi; i testi si rileggono quando servono, e ogni notifica si legge dentro un suo riparo: una notifica fatta male non fa cadere la Home.
8. Niente di un'altra app si sveglia quando si apre l'elenco delle app: né Plancia, né Xonos, né gli SMS.
9. Una copia ("Tutto in un file", backup di Android) non riaccende niente che parli con un'altra app.
10. Un guardiano automatico confronta permessi e componenti esportati dell'APK con una lista scritta nel repository.

## 1. Dove i fatti cambiano quello che era deciso

1. **Il focus** era deciso dentro questo lavoro. Lo stato del progetto lo dà a `feature/focus`, con un compito suo (`.claude/STATO.md` r. 25-27 e 40-42 [S]). Qui non c'è più; quello che avevo scritto di buono passa a quel compito (vedi "Ordine").
2. **"La domanda parte dopo una pausa"** (musica dentro le app): tolta. Le parole vanno a un'app solo con un tocco. I fatti: Xonos gira ogni ricerca al server Music Assistant e ai servizi in rete e la tiene in una mappa che non svuota mai (`XO/playback/PlaybackService.kt` r. 99 e 731-747 [S]; il resto [Sc]); collegarsi passa all'app le "capacità" dell'app in primo piano (`src/gos17/MediaBrowser.java` r. 466-473 [S]); la promessa di oggi è che quello che si scrive esce solo con un tocco. Con il tocco la promessa resta intera.
3. **"Firmata con la stessa chiave"** non si può: Plancia ha `18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836`, myGlass e myCar `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31` (`PL/res/values/arrays.xml` r. 10-11 [S]; i due APK della Release v0.1.20 di Plancia in `apk-plancia/` e `apk-plancia-release/` [S]). Ognuna controlla pacchetto e impronta dell'altra nel codice, come Plancia fa già con myCar (`PL/java/it/plancia/ha/data/AccountProvider.kt` r. 56-66 [S]).
4. **"Niente serrature, allarmi o cancelli con un tocco"** non basta: un cancello è spesso una presa, e una scena o uno script possono fare qualsiasi cosa [D, NV]. Per questo i tipi "ciechi" hanno due chiavi in più (punto 3 qui sopra).
5. **L'ordine dei gruppi** deciso (musica, conversazioni e messaggi, casa) cambia: prima chi si trova per nome, poi chi si trova nel testo. Conversazioni subito dopo le azioni, poi Contatti, Casa, Musica, SMS, Tra le notifiche, File. Se no la riga col tasto "Accendi" finisce sotto la bolletta della luce.
6. **"Un gruppo nuovo nella Preview"** diventa un gruppo per ramo: i gruppi di oggi arrivano già a 11 minuti su 12 (`CLAUDE.md`; `.github/preview-release.py` r. 51-52 [S]).
7. **Xonos**: l'utente ha già detto "Ok" alla piccola modifica (`.claude/STATO.md` r. 109-111 [S]). Il compito è l'allegato A. Solo quella modifica.
8. **Impostazioni con limitazioni**: SMS e accesso alle notifiche sono protetti per le app arrivate da un file; con Obtainium dalla prima installazione non dovrebbe scattare (§6).
9. **Le notifiche**: la Home predefinita le legge intere, anche quelle coi codici (`src/perm/PermissionController/res/xml/roles.xml` r. 462-505 [S]); gli SMS coi codici invece restano nascosti tre ore (`src/tel17/ProviderUtil.java` r. 65-71 e 396-418 [S]). Quindi un codice appena arrivato si trova tra le notifiche, non tra gli SMS.
10. **"Si apre dentro la fonte"**: oggi Plancia sul telefono ha solo le impostazioni (`PL/AndroidManifest.xml` r. 53-61 [S]). Una cosa di casa si trova, si legge e si comanda; non si "apre". Il patto ha già `opens` per quando ci sarà.
11. **Una Home non sa quali scorciatoie sono conversazioni** (`src/fb17/ShortcutInfo.java` r. 210-211 e 1942-1943 [S]): le riconosciamo da quello che resta visibile.
12. **Con l'accesso alle notifiche acceso molte app di musica trattano myGlass come fidata** (`src/media3/legacy_MediaSessionManager.java` r. 235-270 [S]). Non è una scelta nostra: va detto.
13. **Confermato**: l'app ufficiale di Home Assistant non si può interrogare [Sr]. Di lei si trovano scorciatoie e widget.
14. **Un limite nuovo, da sapere**: Plancia risponde solo alla myGlass firmata con `e477…cc31`. Una myGlass compilata da altri (anche da F-Droid con la sua chiave) non avrà la casa finché Plancia non aggiunge una riga alla sua lista.

## 2. Cosa vede l'utente

### 2.1 Prima di scrivere
Tastiera, campo e app più usate sono del compito del focus. Qui vale una regola sola: aprire la ricerca non sveglia nessun'altra app e non legge niente.

### 2.2 Musica (le canzoni tra i file)
Un gruppo "Musica": copertina, titolo, "Artista · Album". Si trova per titolo, artista, album e nome del file. Un tocco la apre nel lettore; tenuta premuta mostra la cartella, come un file. Vocali delle chat, registrazioni e suonerie restano tra i File. Serve lo stesso permesso dei file: chi li ha già accesi non deve fare niente. Il tasto Vai non la fa partire.

### 2.3 Conversazioni
Un gruppo "Conversazioni", subito sotto "Dentro le app": la foto della persona, il nome, l'app (sempre il nome vero dell'app). Sono le chat che Signal, Telegram e Messaggi offrono a una Home come scorciatoie (`LocusId`: `src/signal/…/ConversationUtil.java` r. 257-266, `src/telegram/…/NotificationsController.java` r. 3696-3697, `src/messaging/…/BugleNotifications.java` r. 780-782 [S]). Un tocco o Vai aprono quella chat. Nessun permesso: acceso da subito. Quante ne pubblica ogni app lo decide l'app (WhatsApp [NV]).

### 2.4 SMS
Un gruppo "SMS": chi (il nome, se i contatti sono accesi; se no il numero), il pezzo di testo con le parole cercate, la data. Da tre lettere. Un tocco apre la conversazione, non quel messaggio preciso. Al più due righe finché ci sono altri gruppi. Vai apre un SMS solo se è stato trovato dal nome di chi l'ha mandato, mai da una parola del testo. Non trova: i codici arrivati da meno di tre ore, RCS, il testo degli MMS.

### 2.5 Tra le notifiche
Un gruppo "Tra le notifiche": chi, l'app, la riga di testo. Sono i messaggi ancora nella tendina, letti dalla notifica. Qui si trova anche il codice appena arrivato per SMS. Tolta la notifica, il messaggio non si trova più. Lo stesso messaggio arrivato per SMS e per notifica è una riga sola.

### 2.6 Casa
Un gruppo "Casa": un segno per il tipo, il nome, "Stanza · com'è" con le parole accordate ("Cucina · Spenta", "Sala · Chiusa", "Studio · 21,5 °C"), e a destra un tasto con la parola di quello che fa ("Accendi").
- Un tocco sul tasto: "…", poi com'è adesso ("Accesa"), o perché non è andata. Mai "fatto" senza averlo visto.
- Luci, ventilatori, tapparelle, lettori, aspirapolvere: un tocco.
- Prese, clima, scene, script, pulsanti: senza tasto finché l'utente non lo decide in Plancia; poi il primo tocco cambia il tasto in "Conferma", e solo il secondo, entro 3 secondi, comanda.
- Sensori, porte, finestre, cancelli, garage, serrature, allarme: si vedono, senza tasto. Così una cosa che Plancia giudica pericolosa dal nome ("Presa apricancello").
- Tre tocchi di fila su tre luci aspettano il loro turno; il quarto dice "Un momento".
- Sotto il titolo, quando serve: "com'era alle 14:32", "Casa non risponde", "Nessuna rete per la casa", "ne guardo 2.000 su 2.431".
- Mentre la sezione è sullo schermo le righe non cambiano posto; un tasto che ha appena cambiato parola non fa niente per mezzo secondo.

### 2.7 Musica dentro le app (ultimo ramo)
Per le app accese a mano nella pagina "Ricerca", in fondo ai risultati c'è una riga sola: "Cerca "…" in: Xonos · …". Finché non si tocca, a quelle app non arriva niente e non vengono svegliate. Un tocco su un'app: le parole vanno a lei, e sotto compare "In Xonos" con le sue righe (copertina, titolo, sottotitolo). Un tocco su una riga: la suona quell'app, e la riga lo dice; se in 4 secondi non parte e quella riga è ancora sullo schermo, si apre l'app. La riga non compare per un testo lungo o incollato, un conto, un numero, una mail, un indirizzo.

### 2.8 Il tasto Vai
Apre il risultato evidenziato, come oggi. Non è mai evidenziata una riga che comanda la casa, una che suona (anche una canzone nei file), né un messaggio trovato solo da una parola del testo. Una riga delle notifiche si apre con Vai solo dalla scorciatoia della sua conversazione.

### 2.9 L'ordine, e cosa non si muove
Conti, App, Dentro le app, **Conversazioni**, Impostazioni (stesso fotogramma); poi Contatti, **Casa**, **Musica**, **SMS**, **Tra le notifiche**, File, Da scaricare, Web, Store; in fondo le proposte e la riga "Cerca … in". Quello che arriva dopo va in fondo, sotto tutto, anche sotto le proposte: niente di quello che c'è si sposta. Non c'è nessuna riga d'attesa che poi sparisce.

### 2.10 La pagina "Ricerca" e le proposte
- In "Cosa trova", nell'ordine dei risultati, ogni fonte con cosa trova e cosa chiede.
- "Casa" c'è solo se sul telefono c'è Plancia con la firma giusta. Se è una Plancia vecchia, senza la porta: una riga spenta, "Casa: aggiorna Plancia".
- La scheda "Dentro le app di musica" c'è solo se almeno un'app offre il servizio; sotto ogni interruttore: "Quando tocchi "Cerca in <app>", <app> riceve le parole che hai scritto, e può mandarle in rete ai suoi servizi."
- In fondo ai risultati al massimo due proposte: prima "Cerca anche in casa, con Plancia" (non chiede niente ad Android), poi SMS, poi notifiche.
- Dopo un rifiuto di Android per SMS o notifiche, la proposta apre la pagina "Ricerca" su quella riga, dove c'è l'aiuto sulle impostazioni con limitazioni.
- Una fonte che una copia riporta "accesa" ma che su questo telefono non è stata accesa dice: "Era accesa nella copia: riaccendila qui".

## 3. I pezzi, e chi li costruisce

| Pezzo | Dove | Ramo | Aspetta |
|---|---|---|---|
| Il patto | `docs/SOURCES.md` | subito su `main` | niente |
| Il guardiano dell'APK | myGlass | `feature/apk-guard` | niente |
| La porta | Plancia | `feature/myglass-door` | il patto |
| Riconoscere myGlass | Xonos | `claude/myglass-ricerca` | niente |
| Il focus | myGlass | `feature/focus` | compito suo |
| 1. Fonti in un punto solo, musica nei file, conversazioni, l'app finta | myGlass | `feature/search-sources` | focus, home-shape, pins in `main` |
| 2. Casa | myGlass | `feature/search-house` | il ramo 1 |
| 3. SMS e notifiche | myGlass | `feature/search-messages` | il ramo 2 (o l'1: 2 e 3 si possono scambiare) |
| 4. Musica dentro le app | myGlass | `feature/search-players` | il ramo 3, le risposte dell'utente, Xonos pubblicata |
| I pallini | myGlass | `feature/dots` | il ramo 3, pins, resize, clean-look parte 2 |

L'app finta (`tools/friend`) nasce nel ramo 1 con una conversazione, e ogni ramo le aggiunge il suo pezzo: la porta, le notifiche, il servizio di musica, e i casi cattivi.

## 4. Il percorso dei dati

| Cosa | Da dove | Quando si legge | Dove sta | Cosa esce da myGlass |
|---|---|---|---|---|
| Canzoni | `MediaStore`, coi file | alla prima lettera, coi file | in memoria, via 60 s dopo la ricerca | niente |
| Conversazioni | `LauncherApps` | con le azioni, come oggi | in memoria con le azioni | niente; un tocco avvia la scorciatoia |
| SMS | `content://sms` | alla terza lettera | in memoria (i 10.000 più recenti), via dopo 60 s e subito se si spegne | niente |
| Messaggi delle notifiche | l'ascoltatore tiene le chiavi; i testi da `getActiveNotifications(chiavi)` | alla terza lettera | i testi in memoria, via dopo 60 s, subito se l'accesso o l'interruttore se ne vanno | niente; un tocco fa quello che farebbe la notifica |
| Casa | Plancia dà tutto l'elenco, dalla sua copia | alla prima lettera, solo se myGlass non ha un elenco di meno di 10 minuti | in memoria fino a 10 minuti; mai su disco | l'id e il verbo di un tasto toccato, a Plancia |
| Musica nelle app | l'app cerca | solo al tocco | le righe, in memoria finché le parole non cambiano | le parole scritte, a quell'app, a quel tocco |

**Mai all'apertura.** "Quando la ricerca si apre" nel codice non esiste: c'è `warm`, 300 ms dopo ogni apertura dell'elenco delle app, e `begin`, alla prima lettera (`MG/search/Searching.kt` r. 127-140; `MG/search/Results.kt` r. 110 [S]). Niente di nuovo si aggancia a `warm`.

**Casa, passo per passo.** Prima lettera → se non c'è un elenco recente, `hello` e poi l'elenco (dalla copia di Plancia: nessuna rete) → myGlass ci cerca con le sue regole (`Names.kt`, `Find.kt`) → quando righe di casa sono sullo schermo con uno stato più vecchio di 30 secondi, `refresh` (Plancia va in rete, se può) → `hello`, e se `stamp` è cambiato si rilegge l'elenco; le righe si aggiornano sul posto → tasto (due tocchi per i tipi ciechi) → `act` col verbo che era scritto quando il dito è sceso → Plancia rilegge quella cosa nella stessa connessione, ricalcola tipo, parole e verbo, e se la cosa è già così risponde "fatto" senza mandare niente; se no manda, guarda lo stato cambiare, risponde.

**Notifiche, passo per passo.** Android consegna ogni notifica sul thread principale (`security/src/core_java_android_service_notification_NotificationListenerService.java` r. 475 [S]) → lì si passa solo l'oggetto a un thread dell'ascoltatore → dentro un riparo per ogni notifica si tengono chiave, pacchetto, profilo, ora, se è un messaggio, id della scorciatoia, e il conto per i pallini → alla terza lettera i testi dei soli messaggi si rileggono per chiave → via 60 secondi dopo la ricerca.

## 5. Riservatezza e sicurezza

1. **Quello che si scrive resta in myGlass.** Esce solo con un tocco: aprendo un risultato, come oggi, o toccando "Cerca … in <app>". Nessuna fonte riceve le parole da sola. Ai provider di Android non arrivano: nessuna selezione.
2. **myGlass non va in rete.** Né indirizzo né token passano la porta: il patto non ha un campo per loro.
3. **Chi parla con chi.** myGlass interroga una fonte solo se è firmata col suo stesso certificato (non nelle build `.dev`, la cui chiave è di tutti) o se è nella sua lista, che è codice, con pacchetto e impronta (oggi: Plancia). Preso il collegamento, ricontrolla che l'authority sia di quel pacchetto. La fonte risponde solo a `io.github.sirionero.myglass` con `e477…cc31`: a chiunque altro `SecurityException`. Mai `.dev`, mai una scorciatoia nelle build di debug: sono quelle che le persone installano (`PL/java/it/plancia/ha/data/MyCarBridge.kt` r. 171; `/home/user/home-assistant-on-gearslip/.github/workflows/build.yml` r. 94 [S]). Che Android confronti davvero il pacchetto dichiarato con l'uid e la firma con un certificato solo: [Sc] (`aosp17/17--core_java_android_content_ContentProvider.java` r. 1219-1244, `aosp17/17--core_java_android_content_pm_SigningDetails.java` r. 1016-1041).
4. **Un comando è sicuro o non c'è, e lo decidono in tre.** Plancia: tabella chiusa; parole pericolose cercate per radice dentro nome, dispositivo, stanza e id; niente verbo se lo stesso dispositivo ha una serratura, un allarme o un garage; tipi ciechi solo col secondo interruttore; e prima di mandare rilegge la cosa. myGlass: per conto suo non disegna mai un tasto per i tipi vietati o sconosciuti, chiede il secondo tocco per i tipi ciechi, e non manda mai "inverti". L'utente: i due interruttori in Plancia.
5. **Il token.** Oggi Plancia lo manda a chiunque risponda `auth_required` all'indirizzo che prova, in chiaro se è `http`, e un indirizzo scritto senza schema diventa `http` (`PL/java/it/plancia/ha/data/HaClient.kt` r. 145; `Settings.kt` r. 8-12 e 55-60; `PL/AndroidManifest.xml` r. 18 [S]). La porta: solo `https` se un indirizzo `https` c'è, senza mai ripiegare; con il solo `http`, leggere e comandare restano fermi finché l'utente non accende l'interruttore che dice il rischio, e mai sulla sola rete cellulare; un rifiuto del token si crede solo se viene da `https`. L'ordine degli indirizzi per l'auto non si tocca: è lo stesso rischio, di oggi, e lo decide l'utente.
6. **Una riga non fa fare a myGlass quello che vuole un'altra app.** Una fonte non può dare un Intent né un indirizzo; aprire vuol dire avviare un'activity del pacchetto della fonte. Le scritte di un'altra app sono testo, una riga, tagliate. Il nome dell'app mostrato è sempre quello del pacchetto. L'unico `PendingIntent` che myGlass manda è quello di una notifica, con un tocco, senza intent di riempimento. "Aprire" un'app di musica è la sua activity dell'elenco delle app.
7. **Quello che un'altra app risponde non fa cadere la Home.** Ogni notifica si legge dentro un suo riparo, fuori dal thread principale: fuori dal sistema un campo fatto male rilancia l'eccezione (`security/src/core_java_android_os_BaseBundle.java` r. 445-460 e 513-524 [S]) e Android ripara solo `IllegalArgumentException` (`…NotificationListenerService.java` r. 1163-1190 e 1528-1543 [S]). Plancia e le copertine si leggono con un collegamento "instabile": con quello normale, se l'altra app cade Android chiude anche myGlass [Sc]. Le app di musica parlano su un thread loro, uno per collegamento: la libreria legge la risposta sul thread di chi l'ha costruita e con un cast senza riparo (`src/androidx/androidx-media-release__media_src_main_java_android_support_v4_media_MediaBrowserCompat.java` r. 2093-2100 e 2281-2313 [S]). Immagini di altre app: mai sul thread principale, sempre ridotte.
8. **Il testo dei messaggi**: non nel log, non su disco, non nelle copie. L'ascoltatore non lo tiene: tiene le chiavi. Si butta subito se l'accesso o l'interruttore se ne vanno. Solo le notifiche dei profili di cui myGlass mostra le app. Le righe di SMS e notifiche si segnano come contenuto sensibile dove Android lo offre (da Android 15 [NV]).
9. **Nel log** solo la classe di un errore, in myGlass e nella porta di Plancia: mai parole scritte, mittenti, testi, nomi di cose di casa, indirizzi. Oggi `part` scrive l'eccezione intera (`MG/search/Search.kt` r. 105 [S]) e `HaClient` pure (`PL/…/HaClient.kt` r. 117-119 [S]).
10. **Una copia non accende niente.** Casa e le app di musica hanno la loro "concessione" in `no_backup/`, con pacchetto e impronta del certificato; in `search.json` resta solo la scelta. Da una copia tornano spente; se l'app sparisce o cambia firma la concessione si cancella. Per i gruppi nuovi quello che non è scritto è spento, per costruzione. Oggi `search.json` va intero nelle copie e un gruppo non scritto vale acceso (`MG/Backup.kt` r. 87 e 130-131; `MG/search/Choices.kt` r. 16; `MG/search/Sources.kt` r. 41-45 [S]).
11. **Un'azione di casa non arriva mai da un file**: tema, widget, copia. Vale anche per i widget "Casa" di domani.
12. **Mai `INTERNET`, e nessun permesso che nessuno ha visto**: lo guarda il guardiano dell'APK a ogni Release e a ogni Preview. Oggi lo guarda una persona (`.github/release.sh` r. 44-59; `.claude/compiti/apk.py` r. 10-11 [S]).
13. **La chiave di Plancia**: i test girano in un job senza segreti; la chiave si scrive solo per i push su `main`; le azioni di terzi fissate allo SHA; rosso se nel codice della porta compare `BuildConfig` (oggi: `build.yml` r. 9-10, 17, 45-54, 57, 63, 89 [S]).

## 6. I permessi, e come si chiedono (Android 17, installata con Obtainium)

| Cosa | Cosa serve | Come si chiede | Cosa vede |
|---|---|---|---|
| Musica nei file | l'accesso a tutti i file (c'è già) | come i file | la pagina di Android |
| Conversazioni | niente: basta essere la Home | — | — |
| Casa | tre interruttori dentro Plancia: la porta; "anche prese, scene, script e pulsanti"; "anche con l'indirizzo http" (solo se non c'è un https) | myGlass apre Plancia; tornando guarda di nuovo | le frasi sotto ogni interruttore |
| SMS | `READ_SMS` (approvato) | la finestra di Android | "…inviare e visualizzare SMS?" [Sr]: Android chiede per gruppo; myGlass legge soltanto |
| Tra le notifiche, e i pallini | l'accesso alle notifiche (approvato): un servizio nel manifest | Android apre la pagina di myGlass | l'interruttore, poi una conferma che elenca più di quello che myGlass fa |
| Musica dentro le app | un interruttore per app in "Ricerca"; la libreria `androidx.media` (approvata) | nessuna domanda di Android | la frase che dice cosa riceve l'app, e che può mandarlo in rete |

Nel manifest di myGlass entrano anche due righe in `<queries>` (chi si dichiara fonte; chi offre musica all'auto): dichiarazioni, non permessi. Niente `READ_MEDIA_AUDIO`, `RECEIVE_SENSITIVE_NOTIFICATIONS`, `QUERY_ALL_PACKAGES`, `INTERNET`.

**Impostazioni con limitazioni.** `READ_SMS`, il gruppo SMS e l'accesso alle notifiche sono tra le cose protette (`src/perm/service/java/com/android/ecm/EnhancedConfirmationService.java` r. 192-210 [S]). La regola (r. 399-447 [S]): un'app arrivata da un file è limitata; le altre no, se chi le ha installate è fidato o se la lista degli installatori fidati è vuota, e su GrapheneOS è vuota [Sr]. Obtainium dichiara un'installazione "da negozio" (`src/obtainium/Installer.kt` r. 181 [S]). Lo stato resta scritto in un app-op (r. 107-114 e 497-518 [S]), e Android segna l'app solo alla prima installazione [Sc].
- Con Obtainium dalla prima volta: nessuna limitazione. [NV su un telefono]
- Prima installazione aprendo un file: limitata, e lo resta anche se poi aggiorna Obtainium. Android lo dice una volta, poi nega in silenzio.
- myGlass non può saperlo. Dopo un rifiuto mostra, sotto quella riga della pagina "Ricerca": "Se Android dice che l'impostazione ha delle limitazioni: nella pagina dell'app tocca i tre puntini in alto, poi "Consenti impostazioni con limitazioni", e riprova", con "Apri" sulla pagina dell'app. La proposta in fondo ai risultati, dopo un rifiuto, porta lì e non alla pagina di Android.
- All'utente lo dico prima, nelle otto righe: non è una domanda, perché nessuna scelta dipende dalla risposta.

## 7. Cosa si rompe, e come si vede

| Cosa succede | Cosa si vede |
|---|---|
| Plancia non c'è | "Casa" non compare |
| Plancia c'è, senza la porta | nella pagina: "Casa: aggiorna Plancia" |
| Un'app si dice fonte, o si chiama come Plancia, con un'altra firma | niente: né proposta né interrogata |
| Plancia non riconosce questa myGlass | niente tra i risultati; nella pagina: "Plancia non accetta questa myGlass" |
| L'interruttore di Plancia è spento | "Plancia non lo permette ancora", e "Apri Plancia"; l'elenco che myGlass aveva si butta |
| Plancia non è collegata, o ha solo http senza il suo interruttore | "Plancia non è pronta", e "Apri Plancia" |
| Nessuna rete adatta, o casa non risponde | le righe dell'ultimo elenco con l'ora a cui valevano; un tasto prova lo stesso |
| Token rifiutato (solo da https) | "Plancia deve ricollegarsi a Home Assistant"; Plancia non riprova per un'ora o finché la rete non cambia |
| La cosa non è più quella dell'elenco | "È cambiata: riprova"; l'elenco si rilegge |
| Il comando parte e lo stato non cambia in tempo | "Inviato, nessuna conferma" |
| Plancia cade, lancia un'eccezione, non risponde | "Plancia non risponde"; myGlass resta in piedi; si riprova dopo 30 s, 5 min, 1 h |
| Plancia parte lenta | la sezione "Casa" arriva dopo, in fondo; niente la aspetta |
| Un'app di musica rifiuta, non sa cercare o non risponde in 3 s | nella pagina "Non si lascia cercare"; nella riga, se l'app lo accetta, "Apri <app> e cerca" |
| La musica non parte entro 4 s | si apre l'app, solo se quella riga è ancora sullo schermo |
| Android toglie SMS, file o contatti | chiude myGlass, che riparte senza quella fonte e la propone di nuovo |
| L'utente toglie l'accesso alle notifiche | la fonte se ne va, le righe spariscono, i testi si buttano; la pagina dice "Android non lo permette ancora" |
| Una notifica fatta male | quella notifica non conta; nel log la classe dell'errore |
| "Tutto in un file" su un altro telefono | le scelte tornano; permessi, Casa e app di musica no, e la pagina lo dice |
| Android limita SMS o notifiche | l'aiuto sotto la riga, e "Apri" |

## 8. I tempi

| Cosa | Tempo |
|---|---|
| App, azioni, conversazioni, pagine, conti | nello stesso fotogramma, come oggi |
| Fonti lente di casa nostra | su altri thread, fermate alla lettera dopo; mostrate insieme dopo 150 ms al più (`PATIENCE`, `MG/search/Results.kt` [S]) |
| SMS, la prima lettura | alla terza lettera, fuori dal thread principale. Nessun numero promesso: si misura sul telefono |
| Saluto ed elenco di casa | Plancia entro 1 s; nessuno li aspetta; dopo 5 s la pagina dice "Plancia non risponde"; un elenco che arriva dopo si usa lo stesso |
| Aggiornare la casa | Plancia 6 s, myGlass ne aspetta 8; mai più di una volta ogni 30 s |
| Un comando | Plancia 10 s, myGlass 12; può correre insieme a un aggiornamento |
| App di musica | 2 s per collegarsi e 3 per rispondere, dal tocco; poi ci si scollega |
| Copertina | 1,5 s, poi il segno della nota |
| Suonare | il collegamento resta finché l'app dice che suona, o 4 s |

Una chiamata ferma in un'altra app tiene occupato un thread finché quella non risponde: per questo ogni fonte ha thread suoi, pochi, e non quelli del resto di myGlass.

## 9. Come si prova

- **Regole pure, con test**: ordine e scelte di partenza; Vai; cosa è una conversazione; canzoni; SMS; cosa è un messaggio e i doppioni; chi è fidato; quale tasto, quanti tocchi, quanto è vecchio uno stato, la frase di ogni esito; la fila dei tre tocchi; quando si aggiorna; cosa si può mandare a un'app di musica; le concessioni. In Plancia: tabella, parole pericolose coi nomi composti, chi può chiamare, quale indirizzo, il rifiuto, il dialogo con Home Assistant come macchina a stati su tipi di Kotlin con un finto copione.
- **Preview della release, un gruppo per ramo**, con l'app finta compilata dal repository: "l'amica" (firmata nella corsa con la chiave usa e getta di myGlass: accettata per la regola vera), "l'estranea" (altra firma, altro nome), "l'impostora" (pacchetto `it.plancia.ha`, altra firma). E la Plancia pubblicata vera accanto alla myGlass della Preview, che ha il nome giusto e la firma sbagliata. Nell'emulatore tre esiti soli (fatto, inviato, non risponde); tutta la tabella nei test puri.
- **Il gruppo dei messaggi e quello della casa anche con Android 17** (`inputs[api]=37.0`).
- **Solo sul telefono vero**: Plancia vera con Home Assistant. Nessuna prova automatica parla con un Home Assistant: la prima vera è a casa dell'utente, con una luce, dopo che le due app sono pubblicate. Per questo Plancia mostra sotto l'interruttore com'è andata l'ultima lettura e l'ultimo comando. Poi: Xonos, un'app di musica di F-Droid, le conversazioni di Signal, la domanda degli SMS, la pagina delle notifiche.

## 10. Dopo, e fuori da questo lavoro

- Una pagina di Plancia sul telefono, da aprire (`opens`).
- Spuntare in Plancia le cose una per una; cancello e garage con una conferma: lo decide l'utente, più avanti.
- Xonos come fonte del patto (dà l'elenco della sua libreria e non riceve parole): è più della piccola modifica approvata (domanda 4).
- "Mentre scrivo" per un'app di musica: non costruito.
- Le due password della chiave di Plancia sono nel file di build pubblico (`/home/user/home-assistant-on-gearslip/app/build.gradle.kts` r. 31 e 33: solo file e riga). Spostarle tra i segreti così come sono non chiude niente, perché restano nella storia pubblica; cambiarle può farlo solo l'utente, con la chiave in mano. Non blocca.
- Le impostazioni di Plancia (token compreso) finiscono nei backup di Android: è di oggi, non di questo lavoro (`PL/AndroidManifest.xml` r. 11-18 [S]).
- I widget "in riproduzione" e "Casa" di myGlass passeranno dalle stesse porte.
- Tutte le notifiche e non solo i messaggi; gli MMS; `READ_MEDIA_AUDIO`: non chiesti, non proposti.

## 11. Risposte ai buchi

**Critico "riservatezza-sicurezza"**

| Buco | Risposta | Dove |
|---|---|---|
| S1 (blocca) | Chiuso. Un tocco solo per `light`, `fan`, `media`, `vacuum`, `blind`. Tipi ciechi senza verbo finché non c'è il secondo interruttore, e due tocchi in myGlass. Parole per radice su nome, dispositivo, stanza e id; non per luci, ventilatori, lettori, aspirapolvere. `act` rilegge e ricalcola. Il testo dell'interruttore promette solo quello che il codice fa. | Patto; Plancia "Le regole" e punti 2 e 6; myGlass parte 2; domanda 2 |
| S2 (blocca) | Chiuso. Solo `https` se c'è; con solo `http` un interruttore che dice il rischio, e mai sulla sola rete cellulare; `refused` creduto solo da `https`, per indirizzo, per un'ora; minimo tra due letture e tetto di comandi in Plancia. | Plancia "La chiave di casa"; §5.5; domanda 3 |
| S3 | Chiuso. Riparo per ogni notifica, fuori dal thread principale, tetti scritti, notifica avvelenata nell'app finta. | myGlass parte 3; pallini |
| S4 | Chiuso. Concessioni in `no_backup/` con impronta; non scritto = spento; `allowed` senza `else`. | myGlass "Dati", parti 1, 2 e 4 |
| S5 | Chiuso. Ci si collega solo al tocco, con `EXCLUDE_CAPABILITIES`, e ci si scollega alla risposta. | myGlass parte 4 |
| S6 | Chiuso, più stretto: solo con un tocco. Frase corretta; meno cose mandate; Xonos svuota la mappa. | parte 4; allegato A |
| S7 | Chiuso. Copertine con collegamento instabile, app decisa dal provider, una alla volta, tetti. | parte 4 |
| S8 | Chiuso. Un thread per collegamento; mai `extras`; 12 voci; foto delle scorciatoie fuori dal thread principale, riparate e ridotte. | parti 1 e 4 |
| S9 | Chiuso. Solo chiavi; testi riletti e buttati; spegnere butta; solo i profili mostrati. | parte 3; pallini |
| S10 | Chiuso nel workflow (test senza segreti, chiave solo su `main`, azioni allo SHA, `BuildConfig` vietato nella porta). Le password: vedi §12. | Plancia "Il workflow" |
| S11 | Chiuso. Il guardiano dell'APK. | myGlass parte 0 |
| S12 | Chiuso. Impostora, Plancia vera pubblicata, casi cattivi. | parte 2; Plancia |
| S13 | Chiuso. Solo la classe dell'errore; test sul log della porta. | Plancia; myGlass "Dati" |
| S14 | Chiuso. Copia cancellata allo spegnimento e a ogni "Salva", con l'indirizzo accanto; interruttori fuori dai backup. | Plancia punti 2 e 4 |
| S15 | Chiuso. Vai solo dalla scorciatoia; nome del pacchetto; niente riempimento; activity dell'elenco. | parti 3 e 4 |
| S16 | Chiuso. Sul posto, senza riordinare; mezzo secondo. | parte 2; patto |
| S17 | Chiuso: nove cifre; contenuto sensibile (da verificare); "mai da un file" nel patto; lista nel codice; authority ricontrollata; `.dev` senza la regola del certificato uguale. | parti 2 e 3; patto |

**Critico "android17-velocita-uso"**

| Buco | Risposta | Dove |
|---|---|---|
| focus-doppio (blocca) | Chiuso: tolto da qui. Le cose buone passano al compito del focus. | "Ordine" |
| patto-verbo (blocca) | Chiuso: ogni verbo della tabella; già così = `done`; esempio corretto. | Patto; Plancia punto 6 |
| aggiorna-token (blocca) | Chiuso: via "vuoto o vecchio di un giorno"; attese 30 s, 5 min, 1 h; il resto come S2. | Patto; parte 2; Plancia |
| parole-pericolose (blocca) | Chiuso, come S1; più "stesso dispositivo". | Plancia |
| quando-si-apre | Chiuso: mai in `warm`. Al posto di `notifyChange`, `stamp` nel saluto (§12). | §4; parti 2-4 |
| musica-da-sola | Chiuso: solo al tocco, ultimo ramo. | parte 4; domanda 4 |
| xonos-senza-compito | Chiuso: allegato A; la vecchia prima domanda è tolta. | allegato A |
| suona-e-chiude | Chiuso: il collegamento resta fino a "suona" o 4 s; l'app si apre solo se la riga c'è ancora; "Cerca" usa `MEDIA_SEARCH`. | parte 4 |
| thread-principale | Chiuso: thread loro; mai i `get…` del controller; ascoltatore fuori dal thread principale, collegato finché serve. | parti 3 e 4 |
| vai-sbagliato | Chiuso. | "Per tutte le parti" |
| salti | Chiuso: nessuna riga d'attesa; tutto in fondo; mezzo secondo. | "Per tutte le parti"; parti 2 e 4 |
| troppi-gruppi | Chiuso: ordine nuovo; due righe per SMS e notifiche. | §2.9 |
| tempi-del-patto | Chiuso: l'elenco tardivo si usa; `act` insieme a `refresh`; fila di tre. | Patto; parte 2 |
| apertura-da-notifica | Chiuso, per versione, riletto da me: Android 14 lancia un'eccezione per un valore che non conosce, il 15 lo prende per "consentito", il 13 non ha il metodo (`critic/a14/ComponentOptions.java` r. 142-158, `critic/a15/core_java_android_app_ComponentOptions.java` r. 114-129, `critic/a13/ActivityOptions.java`, `src/fwb/core/java/android/app/ActivityOptions.java` r. 104-175). | parte 3 |
| limitazioni | Chiuso, tranne la domanda (§12). | §6; parte 3 |
| rete-appena-sveglia | Chiuso: un secondo tentativo dopo 300-500 ms. | Plancia |
| plancia-senza-prove | Chiuso: tipi di Kotlin, macchina a stati col copione, esito sotto l'interruttore; detto all'utente. | Plancia; "Per l'utente" |
| troppo-grande | Chiuso: cinque compiti in fila. | §3; compito myGlass |
| plancia-vecchia | Chiuso. | parte 2; Plancia punto 2 |
| codici-e-doppioni | Chiuso. | parte 3 |
| pallini | Chiuso. Le notifiche in corso non contano mai: più stretto del launcher di serie, che le scarta solo nel canale vecchio (`src/launcher3/src/com/android/launcher3/notification/NotificationListener.java` r. 311-332 [S]), ed è voluto. | compito dei pallini |
| parole-di-casa | Chiuso: testi per tipo e stato, `number` e `unit`, verbo `dock`. | Patto |
| vocali-tra-la-musica | Chiuso. | parte 1 |
| proposte | Chiuso. | "Per tutte le parti"; parte 4 |
| app-finta | Chiuso: `./gradlew -p tools/friend`, paragrafo "in arrivo", SMS senza cifre, `.dev`. | parte 1; patto |
| case-grandi-e-fuori-casa | Chiuso: `count`; 3 secondi dopo un "non risponde" recente. | Patto; Plancia |
| tempo-degli-sms | Chiuso. | §8; parte 3 |

## 12. Obiezioni respinte

Nessun buco è respinto: dove ho riaperto i sorgenti, i critici avevano ragione. Quattro correzioni sono fatte in un modo diverso da quello proposto.

1. **`notifyChange` e un osservatore** (quando-si-apre). Uso un numero `stamp` nel saluto. Un osservatore si registra su un indirizzo, e il controllo "solo myGlass" della porta sta in `call` e `query`: un'altra app potrebbe registrarsi e sapere quando la casa viene letta o comandata. Che Android 17 lo lasci fare a un'app qualunque su un provider esportato: [NV]. `stamp` chiude lo stesso buco senza quel dubbio.
2. **Chiedere all'utente come ha installato myGlass** (limitazioni). Non è una domanda: si costruisce la stessa cosa nei due casi. Glielo dico nelle otto righe.
3. **Le password della chiave di Plancia dai segreti** (S10). Non lo chiedo adesso: sono già nella storia pubblica del repository, e spostarle senza cambiarle non protegge. Quello che protegge è non scrivere la chiave dove gira codice scaricato, ed è nel compito.
4. **Prima SMS e notifiche, poi la casa** (troppo-grande). Metto prima la casa: è quello che l'utente ha chiesto per primo, e la sua prova vera è la più lunga. I due rami non si aspettano: il coordinatore può scambiarli se vuole prima i pallini.

## Allegato A

Il compito per Xonos è in `.claude/compiti/xonos-myglass.md`.
