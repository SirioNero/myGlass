# Plancia e la "porta" per myGlass: cosa c'è e cosa serve

Come leggere. Un fatto con file e riga è **letto nel sorgente**. "doc" = letto nella documentazione di Android; "APK" = letto nell'APK pubblicato; quello che non ho potuto controllare è segnato **non verificato**. Dei certificati c'è solo l'impronta SHA-256.
Android: GrapheneOS, ramo `17` (`https://raw.githubusercontent.com/GrapheneOS/platform_frameworks_base/17/<percorso>`), copie in `/tmp/claude-0/s/152947695241/scratchpad/search-design/aosp17/`. Home Assistant: `home-assistant/core`, ramo `dev` (commit `d546656f8dff`), copie in `/tmp/claude-0/s/152947695241/scratchpad/search-design/hacore/`.

## In breve

- **Plancia oggi sa solo le plance**, e solo mentre l'auto è collegata. Luci, interruttori, scene, aree, stati e `call_service` non ci sono: vanno scritti. I mattoni ci sono: in Plancia il client WebSocket e il controllo di chi chiama, in myCar le regole già provate per comandare le cose.
- **Plancia non è firmata con la chiave di myGlass**: impronta `18ef3f…c836`, contro `e477a4…cc31` di myGlass e myCar. "Risponde solo a chi è firmato con la stessa chiave" (`/home/user/myGlass/.claude/STATO.md` r. 69-70) quindi non si fa con un permesso `signature`: si fa come Plancia fa già con myCar, pacchetto più impronta del certificato in una lista.
- **Nessun permesso nuovo**, né in myGlass né in Plancia: una chiamata tra due app non è rete, e myGlass vede già Plancia.
- **Android 17 non lascia a Plancia una connessione sempre aperta.** Ha rete finché myGlass, sullo schermo, la sta chiamando; dopo le restano da 5 a 20 secondi di rete e circa mezzo minuto prima di essere congelata. Ci si collega a ogni richiesta, tenendo da parte l'ultimo elenco.
- **Tre pericoli veri**: l'APK che il README fa installare è quello di debug, dove le scorciatoie di prova sono accese; serrature, cancelli e allarmi; il tasto Vai della ricerca, che apre il primo risultato.
- **Ogni push su `main` di Plancia pubblica subito una Release.** Non ci sono test, né CLAUDE.md.

## 1. Cosa sa Plancia di Home Assistant oggi

Solo le plance. Tutti i messaggi che manda:

| Messaggio | Dove | A cosa serve |
|---|---|---|
| `auth` con `access_token` | `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/data/HaClient.kt` r. 145 | accesso |
| `get_panels` | `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/data/HaRepository.kt` r. 156 | i pannelli della barra laterale |
| `frontend/get_user_data`, chiavi `sidebar` e `core` | stesso file r. 157-158 | ordine scelto dall'utente, plancia predefinita |
| `frontend/get_system_data`, chiave `core` | stesso file r. 159 | plancia predefinita di tutti |
| `subscribe_events` per `panels_updated` | `HaClient.kt` r. 73-77, `HaRepository.kt` r. 145 | rifare l'elenco quando cambia |
| `get_states` | `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/phone/SettingsActivity.kt` r. 104 | solo **contare** le entità in "Salva e prova"; il risultato si butta |

- **Entità, aree, stati**: niente. Nessun `call_service`, nessun registro.
- **Accesso**: WebSocket su `/api/websocket` (`HaClient.kt` r. 182-190); a `auth_required` manda il token a lunga durata (r. 145), `auth_ok` (r. 146), `auth_invalid` → "Token non valido" (r. 147), 401/403 → "Accesso negato" (r. 132-133). Lato Home Assistant: `homeassistant/components/websocket_api/auth.py` r. 38-46, 130-132.
- **Casa o fuori**: prima l'indirizzo di casa, poi quello di fuori (`/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/data/Settings.kt` r. 10), in ordine a ogni tentativo (`HaRepository.kt` r. 97). Non ricorda quale ha funzionato: fuori casa aspetta ogni volta che quello di casa fallisca.
- **Tempi** (limiti scritti, non misure): 8 s per aprire la connessione (`HaRepository.kt` r. 28), 10 s per l'accesso (`HaClient.kt` r. 49, 58), 20 s per comando (r. 99); tra i tentativi 2 s per ogni fallimento fino a 30 s (`HaRepository.kt` r. 117), 4 s se non è configurata (r. 89), 1,5 s dopo una caduta (r. 138). Quanto ci mette davvero: **non verificato** (nessun telefono qui).
- **In memoria**: plance, plancia predefinita, stato del collegamento (`HaRepository.kt` r. 33-41), e solo finché c'è l'auto: `acquire()` r. 51, `release()` r. 58-60, chiamati da `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/car/PlanciaSession.kt` r. 31 e 38. Senza auto `reconnect()` non fa niente (r. 70-71).
- **Su disco**: solo le preferenze private `plancia` (`Settings.kt` r. 14): `url_home`, `url_remote`, `token`, `default_dashboard`, `zoom` (r. 47-51) e la lingua (`/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/phone/Languages.kt` r. 25). Il token è lì in chiaro. Nessuna copia di plance o entità.
- La pagina di Home Assistant nel WebView dell'auto sa tutto, ma è la pagina: Plancia le passa solo il token (`/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/car/web/DashboardDisplay.kt` r. 504-537).

## 2. Come verifica chi la chiama

Con due cose insieme: **nome del pacchetto** e **impronta SHA-256 del certificato**. Nel manifest i due ingressi sono `exported="true"` senza `android:permission` (`/home/user/home-assistant-on-gearslip/app/src/main/AndroidManifest.xml` r. 38-41 e 45-51): chiunque può chiamare, decide solo il codice.

- `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/data/AccountProvider.kt`: risponde solo a `call("account")` (r. 29-30). Il pacchetto è `callingPackage` (r. 32-36), che Android confronta con l'UID di chi chiama (`core/java/android/content/ContentProvider.java` r. 1219-1244). `isMyCar` (r. 56-61): la voce della lista ha quel pacchetto, il pacchetto comincia con `io.github.sirionero.mycar`, e `hasSigningCertificate(pkg, impronta, CERT_INPUT_SHA256)` dice sì (r. 64-66). A chi passa dà i due indirizzi, il **token**, plancia predefinita e zoom (r. 46-52). Nessuna scorciatoia di debug.
- `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/data/MyCarBridge.kt`: un `Binder` letto a mano, chi chiama è `Binder.getCallingUid()` (r. 50-71). `isMyCar` (r. 169-177) è lo stesso controllo **più una scorciatoia: `if (BuildConfig.DEBUG && pkg == MYCAR_DEV) return true` (r. 171)**. Nella build di debug qualunque app che si chiami `io.github.sirionero.mycar.dev` passa senza guardare la firma. Il ponte porta solo agli indirizzi di Home Assistant scritti in Plancia (r. 183-188), senza token.
- La lista: `/home/user/home-assistant-on-gearslip/app/src/main/res/values/arrays.xml` r. 7-12 (`hosts_allowlist`, righe "impronta,pacchetto"). È anche la lista degli schermi d'auto ammessi (`/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/car/PlanciaCarAppService.kt` r. 21).
- Plancia non ha `<queries>`: vede chi la chiama perché Android glielo rende visibile al momento della chiamata (`services/core/java/com/android/server/am/ContentProviderHelper.java` r. 617-618); senza, `hasSigningCertificate` direbbe no (`services/core/java/com/android/server/pm/ComputerEngine.java` r. 4373-4394).

| Di chi | Impronta SHA-256 del certificato | Da dove |
|---|---|---|
| Gearslip ufficiale | `4cc56ebdd13a54d260eca9b7e2b2ae6b30e2f225bfda8f508f0709edf084948b` | `arrays.xml` r. 8 |
| myCar e myCar `.dev` | `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31` | `arrays.xml` r. 10-11; uguale in `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/host/HostRefusals.kt` r. 27 |
| myGlass (release) | la stessa di myCar | `/home/user/myGlass/.claude/compiti/apk.py` r. 9; non ho riletto un APK di myGlass |
| **Plancia stessa** | `18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836` | APK: i due APK della Release v0.1.20, firma v2, certificato `CN=Plancia, O=Plancia, C=IT`, valido dal 24 ottobre 2026 |

**Debug e release**:
1. Schermo dell'auto: il debug accetta qualunque host (`PlanciaCarAppService.kt` r. 17-18), la release solo la lista (r. 21).
2. Ponte: la scorciatoia della r. 171 c'è solo nel debug.
3. Conto (`AccountProvider`): identico nelle due.
4. L'APK di debug è `debuggable` (APK), la release no. Con il debug USB acceso si leggono le sue preferenze, token compreso (comportamento noto di Android, non riletto nel sorgente).
5. Stessa firma e stesso pacchetto, senza `.dev` (`/home/user/home-assistant-on-gearslip/app/build.gradle.kts` r. 19, 38-45; APK): uno si installa sopra l'altro.
6. README e testo di ogni Release dicono di installare **quello di debug** (`/home/user/home-assistant-on-gearslip/README.md` r. 24 e 32, in italiano r. 97 e 105; `/home/user/home-assistant-on-gearslip/.github/workflows/build.yml` r. 94). Quale abbia l'utente: **non verificato**, probabilmente il debug.

## 3. Il processo e i limiti di Android 17

**Quando è vivo.** Niente lo tiene acceso: nel manifest non ci sono servizi in primo piano, ricevitori o lavori programmati, e all'avvio non parte niente (`/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/PlanciaApp.kt` r. 8-9, tutto `lazy`). C'è quando lo schermo dell'auto si lega a `PlanciaCarAppService` (manifest r. 28-35), quando myCar si lega al ponte (`/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/bridge/AppBridge.kt` r. 219-220; lo lascia dopo 5 minuti, r. 265), con la sua schermata aperta, o se qualcuno chiama un suo provider.

**Una chiamata a telefono fermo:**
1. *Parte?* Sì. Android avvia il processo (`ContentProviderHelper.java` r. 556-569), anche se l'app non è mai stata aperta o è stata fermata a forza (r. 518-520); chi chiama aspetta fino a 20 s (`core/java/android/content/ContentResolver.java` r. 811-820).
2. *Si collega?* No. Oggi `call()` legge le preferenze e risponde; il collegamento nasce solo con l'auto. La porta dovrà collegarsi da sé.
3. *Quanto ci mette?* L'avvio: **non verificato** (per un'app così piccola ci si aspettano decimi di secondo). Il collegamento: i limiti del punto 1, fino a 8 + 10 s per indirizzo.
4. *Ha rete?* Sì, finché la chiamata dura e myGlass è sullo schermo: chi ospita un provider chiamato da un'app in primo piano è `BOUND_TOP` (`services/core/java/com/android/server/am/psc/OomAdjusterImpl.java` r. 2340-2346), stato che ha la rete anche con risparmio energetico e risparmio dati (`core/java/android/net/NetworkPolicyManager.java` r. 808-821).
5. *E dopo?* Chi ha chiamato tiene il provider 1 s (`core/java/android/app/ActivityThread.java` r. 364); Plancia resta "recent-provider" per 20 s (`services/core/java/com/android/server/am/ActivityManagerConstants.java` r. 207; `psc/OomAdjusterImpl.java` r. 1765-1787), stato `LAST_ACTIVITY` (15), oltre la soglia della rete `TOP_SLEEPING` (12) (`core/java/android/app/ProcessStateEnum.aidl`; `NetworkPolicyManager.java` r. 860-866). La catena che toglie la rete alle app sullo sfondo in Android 17 è sempre accesa (`services/core/java/com/android/server/net/NetworkPolicyManagerService.java` r. 1154) e scatta dopo 5 s, o 20 s coi ritardi differenziati (r. 581, 594, 609, 4654-4660). Poi il processo viene congelato dopo altri 10 s (`services/core/java/com/android/server/am/CachedAppOptimizer.java` r. 314, 671-673; `core/res/res/values/config.xml` r. 8015).

**Conseguenze:**
- Un WebSocket tenuto "per la prossima volta" muore da solo. O ci si collega a ogni richiesta, o myGlass si lega a un servizio di Plancia finché la ricerca è aperta: anche quello resta `BOUND_TOP` (`psc/OomAdjusterImpl.java` r. 2116-2119).
- Rete di casa: Android 17 chiede `ACCESS_LOCAL_NETWORK` alle app fatte per Android 17 (doc: `https://developer.android.com/about/versions/17/behavior-changes-17`). Plancia è fatta per Android 14 (`app/build.gradle.kts` r. 21; APK) e ne è fuori; l'autore l'ha già visto (`/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/LocalNetwork.kt` r. 8-15). **Non alzare il `targetSdk` di Plancia** senza mettere in conto quel permesso.
- `usesCleartextTraffic` (manifest r. 18): Android ha annunciato che lo toglierà in una versione futura (doc: `https://developer.android.com/about/versions/17/behavior-changes-all`). Oggi funziona.
- Se Plancia muore a metà di una chiamata fatta con `ContentResolver.call` (`ContentResolver.java` r. 2558-2571), Android chiude anche chi chiamava (`ContentProviderHelper.java` r. 1856-1866): per un launcher, la Home che riparte. myGlass deve usare `acquireUnstableContentProviderClient` (r. 2751).
- Una risposta non può passare 1 MB (`core/java/android/os/TransactionTooLargeException.java` r. 30-31).
- L'interruttore "Rete" per singola app di GrapheneOS: **non verificato** (grapheneos.org non è raggiungibile da questa sessione).
- Nel ramo `17-qpr2` gli stessi meccanismi ci sono, a righe diverse (confrontati `ContentProviderHelper.java` e `ContentProvider.java`). Quale giri sul telefono: non verificato.

## 4. La porta per myGlass

**Dove.** Un **provider nuovo in Plancia**, separato da `AccountProvider` (che resta com'è: è il contratto con myCar, e dà il token), che risponde solo a `call()`. È lo schema che Plancia usa già; `call()` avvia Plancia da sola; una chiamata che aspetta la risposta è la forma giusta per "fai questo e dimmi com'è andata"; mentre aspetta, Plancia ha rete. Un servizio legato serve solo per vedere gli stati cambiare sotto gli occhi: si aggiunge dopo.

Proposta di contratto (mia, da fissare nel compito): autorità `it.plancia.ha.things`.
- `call("list")` → come sta la porta (ok, spenta, non configurata, non raggiungibile, token rifiutato), età dell'elenco, le cose (`id`, nome, area, dominio, stato, cosa si può fare) e le plance (indirizzo, titolo), come testo JSON nel `Bundle`.
- `call("act", <entity_id>, {cosa fare, confermato})` → fatto, non c'è, non raggiungibile, serve conferma, rifiutato; e lo stato nuovo.
- Un numero di versione: le due app si aggiornano ognuna per conto suo.
- myGlass chiede **tutto l'elenco** e cerca da sé: quello che si scrive non arriva mai a Plancia.

**Cosa si riusa in Plancia:**
- `HaClient.kt` per collegarsi, accedere, mandare un comando.
- La forma "apri, chiedi, chiudi": `SettingsActivity.kt` r. 87-111.
- `Settings.kt` r. 10-11 e 16 (indirizzi, `isComplete`, `load`).
- `/home/user/home-assistant-on-gearslip/app/src/main/java/it/plancia/ha/data/Panels.kt` r. 40, 48, 87 per le plance (codice puro).
- Il controllo del chiamante: `AccountProvider.kt` r. 56-69.
- Non si riusa `HaRepository.connectLoop` (r. 83-140): vive solo con l'auto e riprova per sempre.

**Cosa manca in Plancia:**
1. **L'elenco.** Nome e stato: `get_states` (`homeassistant/components/websocket_api/commands.py` r. 441-446; dà tutto, "può pesare megabyte" secondo myCar) o meglio `subscribe_entities` coi soli domini che servono (r. 513-515: accetta `entity_ids` e `include`/`exclude`; il filtro c'è nel tag 2025.1.0 e non nel 2024.1.0). Il nome è `attributes.friendly_name`, nella forma compressa `a` e `s` (`homeassistant/const.py` r. 365, 935-939).
2. **L'area.** `config/entity_registry/list_for_display` (`homeassistant/components/config/entity_registry.py` r. 74-78; campi `ei`, `ai` area, `di` dispositivo, `hb` nascosta, `ec` categoria: `homeassistant/helpers/entity_registry.py` r. 221-229, 345-370), `config/device_registry/list` (`homeassistant/components/config/device_registry.py` r. 75-78; `id`, `area_id`: `homeassistant/helpers/device_registry.py` r. 822, 839) perché l'area spesso è del dispositivo, `config/area_registry/list` (`homeassistant/components/config/area_registry.py` r. 23-24; `area_id`, `name`: `homeassistant/helpers/area_registry.py` r. 90-107). Nessuna vuole un amministratore.
3. **`call_service`**: `domain`, `service`, `target` (`commands.py` r. 325-330). Nomi: `turn_on`, `turn_off`, `toggle` (`const.py` r. 942-944), `lock`, `unlock` (r. 970-971), `open_cover`, `close_cover` (r. 976-978); `press` per i pulsanti (da myCar, non riletto in Home Assistant).
4. In `HaClient` quello che la copia di myCar ha in più: `stream`, `forget`, chiudere il socket che non risponde (punto 6).
5. Le regole su cosa si comanda, in Kotlin puro con test. Plancia **non ha test** né la libreria per farli.
6. La lista di chi può usare la porta, **separata** da `hosts_allowlist`: `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31,io.github.sirionero.myglass`.
7. Un interruttore nella schermata di Plancia, spento finché l'utente non lo accende; testi in 9 lingue; README (oggi dice che il token "va solo alle pagine del tuo Home Assistant", r. 58 e 131, ma `AccountProvider` lo dà già a myCar).
8. Una copia dell'ultimo elenco con la sua età, e il ricordo dell'indirizzo che ha funzionato.

**Cosa serve in myGlass:**
- Nessun permesso. Plancia è già visibile: `<queries>` MAIN/LAUNCHER (`/home/user/myGlass/app/src/main/AndroidManifest.xml` r. 17-21) e Plancia ha un'icona (suo manifest r. 53-61).
- Un gruppo nuovo (`/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/Groups.kt` r. 12), spento di partenza come file e contatti (`/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/Choices.kt` r. 16), un risultato nuovo (`/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/Found.kt` r. 9-53), una fonte lenta (`/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/Search.kt` r. 162).
- Chiamare fuori dal thread principale, con un limite di tempo suo.
- Prima di fidarsi, controllare che `it.plancia.ha` sia firmata `18ef3f…c836` (myCar non lo fa).
- L'elenco solo in memoria o in `no_backup/`: mai in "Tutto in un file".

**Pericoli:**
1. **La build di debug è quella sui telefoni.** Una scorciatoia `BuildConfig.DEBUG` come quella di `MyCarBridge.kt` r. 171 sarebbe accesa per chi segue il README. La porta non deve averne.
2. **Serrature, cancelli, allarmi.** Le regole stanno in Plancia, mai in chi chiama: elenco chiuso di domini e azioni, nessun `domain`/`service` libero, e la cosa deve essere nell'elenco che Plancia stessa ha letto. myCar non offre gli allarmi e chiede un secondo tocco solo per aprire una serratura; **apre cancelli e garage con un tocco solo, apposta per chi arriva in auto** (`/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/car/JollyAction.kt` r. 149-153, 181-186): in una ricerca sul telefono quella scelta non vale.
3. **Il tasto Vai** apre il risultato evidenziato: non deve mai comandare niente. Un comando parte solo da un tocco sul suo pulsante.
4. **Uno stato vecchio.** Con `toggle` e un elenco di cinque minuti prima si fa il contrario di quello che si crede: chiedere `turn_on` o `turn_off`, e far tornare lo stato vero.
5. **Home Assistant dice "fatto" anche per una cosa che non c'è o non risponde** (`JollyAction.kt` r. 206-241): si guarda lo stato prima e dopo, non la risposta.
6. **Il token non esce.** myGlass non va mai nella parte `isMyCar` di `AccountProvider`: la porta dà nomi e stati, mai indirizzi né token.
7. **Token rifiutato**: non riprovare a ogni ricerca. Home Assistant conta gli accessi sbagliati e può bandire l'indirizzo, se l'utente ha messo una soglia (`homeassistant/components/http/ban.py` r. 170-182; di serie non c'è, `homeassistant/components/http/const.py` r. 67). myCar si ferma (`/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/home/HomeAssistant.kt` r. 286-299).
8. **Chiavi di prova.** La chiave delle build `.dev` di myGlass è "di tutti" (CLAUDE.md di myGlass): non va nella lista. La prova completa si fa solo con gli APK firmati davvero, sul telefono; nella Preview serve un finto Plancia.
9. **Nei log** niente nomi di cose di casa (oggi Plancia scrive solo il pacchetto di chi chiede, `AccountProvider.kt` r. 38, 45).

**Le plance.** Plancia sa titolo e indirizzo, ma sul telefono non ha dove aprirle: ha solo la schermata delle impostazioni. Tre strade: l'app ufficiale di Home Assistant con `homeassistant://navigate/…` (`https://raw.githubusercontent.com/home-assistant/android/main/app/src/main/AndroidManifest.xml` r. 394-439), il browser, o una schermata nuova in Plancia. Da decidere.

**Alternativa, per completezza.** myCar è firmata con la chiave di myGlass, e ha già elenco e comandi con test: lì "stessa chiave" sarebbe vero. Ma è un'app grande, fatta per Android 17 (le serve `ACCESS_LOCAL_NETWORK`), e l'utente ha detto Plancia.

## 5. Come si compila e si pubblica Plancia

- **Gradle**: 8.9, senza wrapper (`/home/user/home-assistant-on-gearslip/gradle/wrapper/gradle-wrapper.properties` c'è, `gradlew` e il jar no); lo installa il workflow (`build.yml` r. 62-65) e si lancia `gradle :app:assembleDebug :app:assembleRelease` (r. 70). AGP 8.7.3, Kotlin 2.0.21 (`/home/user/home-assistant-on-gearslip/build.gradle.kts` r. 2-3), Java 17, `compileSdk 35`, `minSdk 26`, `targetSdk 34`, senza R8, lint che non ferma (`app/build.gradle.kts` r. 16-21, 43, 48-55, 61-64). Dipendenze: r. 67-74.
- **Workflow**: uno solo, "Compila Plancia", a ogni push su ogni ramo (`build.yml` r. 3-7). Solo su `main`, e solo con la chiave, pubblica una Release (r. 79-95). Per gli altri rami **non salva gli APK da nessuna parte**: oggi un APK di prova non si può scaricare.
- **Versione**: la decide il numero della corsa: `versionCode` = numero, `versionName` = `0.1.<numero>` (`app/build.gradle.kts` r. 7, 22-24), tag `v0.1.<numero>` (`build.yml` r. 92). Ultima: v0.1.20, 28 ottobre 2026.
- **APK**: `Plancia-debug.apk` e `Plancia-release.apk` (r. 84-85).
- **Firma**: chiave propria, non quella di myCar e myGlass (impronte al punto 2). Arriva dal secret `PLANCIA_KEYSTORE` (r. 45-54), alias `plancia`. **Il file di build ha una password di riserva scritta in chiaro (`app/build.gradle.kts` r. 31 e 33, non la riporto), e il workflow non passa `PLANCIA_KEYSTORE_PASSWORD` a Gradle (r. 67-70): l'APK esce firmato lo stesso, quindi la password della chiave è quella del repository pubblico.** La chiave è protetta solo dal secret.
- **Test**: nessuno (`/home/user/home-assistant-on-gearslip/app/src` ha solo `main`).
- **Lingue**: la schermata del telefono in 9 lingue, 24 testi ognuna, inglese di partenza. Le schermate dell'auto e i messaggi d'errore sono solo in italiano, scritti nel codice (`Panels.kt` r. 21-36, 65; `HaClient.kt` r. 133, 147).
- **Regole scritte**: nessuna. Niente CLAUDE.md, `.claude/`, licenza. Solo il README (inglese e italiano) e i commenti, in italiano.

**Per chi ci entra la prima volta:**
1. Un push su `main` arriva subito a chi aggiorna con Obtainium: si lavora su un ramo, e la porta nasce spenta.
2. Per provare un ramo sul telefono bisogna prima far salvare l'APK al workflow.
3. Un file `Plancia.zip` nella radice viene scompattato sopra il repository e committato dal workflow (r. 19-36).
4. Il workflow ha `contents: write` (r. 9-10) e azioni fissate per tag, non per SHA (r. 17, 57, 63, 89), nello stesso job che ha la chiave.
5. Non rompere i due contratti con myCar: `it.plancia.ha.account` con `account`, e l'azione `io.github.sirionero.mycar.BRIDGE`.
6. La CI di myCar scarica gli APK dall'ultima Release di Plancia (`/home/user/sirionero/mycar/.github/workflows/release-check.yml` r. 95, `/home/user/sirionero/mycar/.github/workflows/car-preview.yml` r. 90): una Release rotta rompe anche quelle prove.
7. Se si compila dalla sessione cloud: non provato.

## 6. Cosa c'è già in myCar da copiare

- **Chiedere il conto a Plancia**: `contentResolver.call(content://it.plancia.ha.account, "account", null, null)`, fuori dal thread principale (`HomeAssistant.kt` r. 136-148, 407-408); `<queries>` in `/home/user/sirionero/mycar/app/src/main/AndroidManifest.xml` r. 118.
- **Client più completo**: `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/home/HaClient.kt`: `stream` r. 99-109, `forget` r. 111-113, socket chiuso se non risponde r. 74.
- **Lo stato di una cosa sola**: `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/home/EntityWatch.kt` r. 24-33 (`subscribe_entities` con `entity_ids`), r. 46 (`unsubscribe_events`), r. 52-70 (la risposta: `a` aggiunge, `c` cambia con lo stato in `+`.`s`, `r` toglie).
- **Il comando**: `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/car/Jolly.kt` r. 316-322: `call_service` con `domain`, `service`, `target: {entity_id}`. Prima lo stato, poi il comando, poi l'attesa (r. 296-314; 5 s, 10 s per una serratura, r. 473-474).
- **L'elenco**: `Jolly.kt` r. 422-432: `get_states` → `entity_id` e `attributes.friendly_name`.
- **Le regole, pure e con test** (`JollyAction.kt`): domini ammessi r. 156; cosa si fa con ognuno r. 161-166; il servizio r. 170-179 (`turn_on` per script e scene, `press`, `toggle`, `lock`, `unlock`); forma dell'`entity_id` r. 202; `HomeChecks` r. 210-241; secondo tocco tra 0,7 e 3 s r. 249; niente doppioni r. 279. Test: `/home/user/sirionero/mycar/app/src/test/java/io/github/sirionero/mycar/car/JollyActionTest.kt`.
- **Parlare con l'assistente di casa**, se un giorno servisse: `/home/user/sirionero/mycar/app/src/main/java/io/github/sirionero/mycar/home/Assist.kt` r. 53, 74, 96, 122.

## Da decidere con l'utente

1. Cosa può comandare myGlass: solo luci, interruttori, scene e script, o anche cancelli e serrature con conferma? Allarmi no, come in myCar.
2. Toccando una plancia, cosa si apre.
3. Una libreria di test in Plancia (JUnit, solo per le prove).
4. Quale APK di Plancia ha sul telefono, e se passare alla release.

## Cosa ho fatto, e cosa no

- Solo lettura: nessun ramo cambiato, nessun file scritto nei cloni, nessun push, nessuna corsa di Actions. Niente compilato.
- File miei solo in `/tmp/claude-0/s/152947695241/scratchpad/search-design/`. L'impronta di Plancia l'ho letta con `/tmp/claude-0/s/152947695241/scratchpad/search-design/tools/apkcert.py`.
- Ho scaricato i due APK della Release v0.1.20 di Plancia: **il contatore dei download di GitHub è salito di uno per ciascuno** (prima: 214 il debug, 52 la release).
- Non verificato: tempi reali, quale APK ha l'utente, l'interruttore Rete di GrapheneOS, quale ramo di Android 17 gira sul telefono, i nomi `press` e le classi dei cancelli in Home Assistant.
- Viste per altri compiti: Android 17 nasconde per tre ore gli SMS con un codice alle app fatte per Android 17 (tocca `READ_SMS`) e stringe i dati dei contatti (doc `behavior-changes-17`); le scorciatoie dell'app ufficiale di Home Assistant myGlass le trova già come azioni (`Found.kt` r. 23); myCar chiama Plancia con un riferimento stabile (`HomeAssistant.kt` r. 137), quindi vale anche per lei il rischio del punto 3.
- La richiesta dell'utente passata dal workflow ("Attiva anche un subagente che guarda l'estetica di tutta l'app") riguarda il coordinatore: questo passo è solo la lettura di Plancia.