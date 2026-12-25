# Messaggi nella ricerca di myGlass: i fatti di Android 15, 16, 17 e di GrapheneOS

**Come leggere.** Dove non è scritto altro, un fatto è **letto nel sorgente** di GrapheneOS, ramo `17-qpr2` (Android 17 QPR2, SDK 37), al file e alla riga indicati. Gli altri portano scritto **letto nella documentazione**, **riportato da terzi** o **non verificato**. Per Android 15 e 16 ho riletto, sulle copie di LineageOS, solo le tre cose che decidono (impostazioni con limitazioni, ruoli, provider degli SMS). **Niente è stato provato su un telefono né in un emulatore.**

## In breve

1. Installata con Obtainium su GrapheneOS, myGlass non è tra le app "con limitazioni": `READ_SMS` e l'accesso alle notifiche si chiedono come in ogni app. Installata la prima volta aprendo un file APK sì, e resta così anche se poi la aggiorna Obtainium, finché l'utente non tocca "Consenti impostazioni con limitazioni".
2. `READ_SMS` "hard restricted" non è un ostacolo: una sessione di `PackageInstaller` mette in allowlist da sé tutti i permessi ristretti.
3. Gli SMS si cercano con `body LIKE ?`; `LIMIT` su Android 17 fa rifiutare la query, quindi si leggono le prime righe. 20.000 messaggi: decine di millisecondi su questo computer.
4. myGlass ha `targetSdk 37`: un SMS con un codice le resta nascosto per tre ore.
5. Da Android 15 la Home predefinita legge le notifiche intere **senza nessun permesso nuovo**: il ruolo Home le dà l'app-op che serve.
6. Le chat recenti di Signal, Telegram e Messaggi arrivano già a myGlass come scorciatoie (oggi sono tra le "azioni" della ricerca). Il testo delle loro chat no, salvo quello che sta in una notifica ancora nella tendina.
7. Si apre la conversazione, mai il messaggio trovato.

## Da dove ho letto

| Sigla | Repository e commit |
|---|---|
| fwb | `GrapheneOS/platform_frameworks_base@17-qpr2` (9f8ce8f3, 24 dic 2026) |
| perm | `GrapheneOS/platform_packages_modules_Permission@17-qpr2` (1f4324fc) |
| settings | `GrapheneOS/platform_packages_apps_Settings@17-qpr2` (fd89bb24) |
| launcher3 | `GrapheneOS/platform_packages_apps_Launcher3@17-qpr2` (e3be6e90) |
| telprov | `GrapheneOS/platform_packages_providers_TelephonyProvider@17-qpr2` (b46b1cbc) |
| messaging | `GrapheneOS/platform_packages_apps_Messaging` (d29e167e), pacchetto `com.android.messaging` |
| contactsprov | `GrapheneOS/platform_packages_providers_ContactsProvider@17-qpr2` (dc59613f) |
| adevtool | `GrapheneOS/adevtool` (0fba7ce6, 21 dic 2026) |
| signal | `signalapp/Signal-Android@main` (c05596c6, 18 dic 2026) |
| telegram | `DrKLO/Telegram@master` (4a0740dc, 8 dic 2026) |
| obtainium | `ImranR98/Obtainium@main` (6d104b8a) e il suo plugin `ImranR98/android_package_installer` al commit fissato `adb96562…` |
| LineageOS | `LineageOS/android_packages_modules_Permission` e `…_providers_TelephonyProvider`, rami `lineage-22.0`/`22.2` (Android 15), `23.0`/`23.2` (16), `24.0` (17) |

Copie e strumenti miei: `/tmp/claude-0/s/152947695241/scratchpad/search-design/` (`src/`, `git/`, `tools/`). Non ho scritto altrove; `/home/user/myGlass` è su `main`, senza modifiche.

## 1. `READ_SMS` e le impostazioni con limitazioni

### 1.1 "Hard restricted": l'allowlist
- `READ_SMS` è `dangerous` con `permissionFlags="hardRestricted|…"`. — fwb `core/res/AndroidManifest.xml` l.1094-1104
- Una sessione nasce con `installFlags = INSTALL_ALL_WHITELIST_RESTRICTED_PERMISSIONS`: tutti i permessi ristretti chiesti dall'app sono in allowlist, a ogni installazione e aggiornamento. — fwb `core/java/android/content/pm/PackageInstaller.java` l.3211; `services/core/java/com/android/server/pm/InstallPackageHelper.java` l.3134-3146
- Un installatore senza privilegi può solo restringere quell'elenco; il flag non gli viene tolto. — fwb `…/pm/PackageInstallerService.java` l.1146-1150
- Obtainium di serie usa `StockInstaller` (è il ramo `default` della scelta), che crea `SessionParams(MODE_FULL_INSTALL)` e non tocca l'allowlist. — obtainium `lib/providers/apps_provider_install.dart` l.122-134; `pubspec.yaml` l.34-37; plugin `Installer.kt` l.173-184
- **Ne segue:** sì, è in allowlist da sé. Resta da chiedere all'utente, come ogni permesso.

### 1.2 Chi finisce "con limitazioni"
- Cosa è protetto: `SEND_SMS`, `RECEIVE_SMS`, `READ_SMS`, `RECEIVE_MMS`, `RECEIVE_WAP_PUSH`, `READ_CELL_BROADCASTS` e il gruppo SMS; `BIND_DEVICE_ADMIN`; accessibilità, **accesso alle notifiche** (`OPSTR_ACCESS_NOTIFICATIONS`), finestre sopra le altre app, statistiche d'uso; i ruoli Telefono e SMS. — perm `service/java/com/android/ecm/EnhancedConfirmationService.java` l.193-212. Stesso elenco in Android 15 e 16: LineageOS `lineage-22.0` l.120-137, `lineage-23.0` l.121-138.
- La regola, nell'ordine (`isPackageEcmGuarded`, l.399-447):
  1. app preinstallata o in elenco di fiducia: libera;
  2. stato scritto nell'app-op `OP_ACCESS_RESTRICTED_SETTINGS`: vale quello;
  3. origine dichiarata `PACKAGE_SOURCE_LOCAL_FILE` o `PACKAGE_SOURCE_DOWNLOADED_FILE`: bloccata;
  4. altrimenti libera se l'installatore è preinstallato o in elenco, **oppure se l'elenco degli installatori di fiducia è vuoto** (l.478-487: "we treat all installers as trusted").
  Nessuna eccezione per la Home predefinita.
- Lo stato del passo 2 lo scrive Android dopo un'installazione da file, solo per gli utenti per cui il pacchetto è nuovo; nessun aggiornamento lo toglie. — fwb `InstallPackageHelper.java` l.3515-3528; `InstallRequest.java` l.889-940
- L'origine dichiarata è invece riscritta a ogni installazione. — fwb `InstallPackageHelper.java` l.352, 472
- L'installatore di Android, per un APK aperto da File o dal browser, dichiara `DOWNLOADED_FILE` o `LOCAL_FILE`. — fwb `packages/PackageInstaller/…/v2/model/InstallRepository.kt` l.572-587
- Obtainium dichiara **`PACKAGE_SOURCE_STORE`**. — plugin `Installer.kt` l.181. Nei due file del server che ricevono la sessione `packageSource` è solo copiato (`PackageInstallerService.java` l.1225; `PackageInstallerSession.java` l.1681, 3146): non ho trovato controlli su chi può dichiararsi negozio.
- GrapheneOS: elenco di fiducia vuoto (fwb `data/etc/enhanced-confirmation.xml`: solo commenti), meccanismo acceso (fwb `core/res/res/values/config.xml` l.3951), nessun commit proprio su questo codice. Lo strumento con cui GrapheneOS sceglie voce per voce cosa prendere dalla configurazione dei Pixel non nomina mai `enhanced-confirmation` né `trusted-installer` (0 righe in tutto adevtool).

| Come è arrivata myGlass | Origine | Con limitazioni su GrapheneOS? |
|---|---|---|
| Obtainium di serie, dalla prima installazione | `STORE` | No |
| APK aperto da File o dal browser, la prima volta | `…_FILE` | Sì, e resta anche dopo gli aggiornamenti con Obtainium |
| Prima Obtainium, poi un aggiornamento a mano da file | `…_FILE` | Sì finché l'ultima installazione è da file; libera al prossimo aggiornamento con Obtainium |
| Obtainium con "installatore esterno" o Shizuku | dipende | **non verificato** |

- Android 15 e 16: stessa regola (LineageOS `lineage-22.0` l.270-281, `lineage-23.0` l.387-398, e `22.2`, `23.2`, `24.0`). Android 13 e 14, che myGlass accetta (`minSdk 33`): **non letti**.
- Fuori da GrapheneOS: se il produttore elenca il suo negozio tra gli installatori di fiducia, un'app messa da Obtainium è bloccata comunque. Che i Pixel di serie lo facciano: **non verificato**.
- **Riportato da terzi** (forum di GrapheneOS, visto nei risultati di una ricerca web): https://discuss.grapheneos.org/d/1624 , https://discuss.grapheneos.org/d/11315 , https://discuss.grapheneos.org/d/17429 — casi di "App was denied access", e una risposta che dice che il blocco non scatta quando l'installatore dichiara `PACKAGE_SOURCE_STORE`.

### 1.3 Cosa vede l'utente, e come si sblocca
- Non bloccata: "Consentire all'app myGlass di inviare e visualizzare SMS?", con "Consenti" e "Non consentire". — perm `PermissionController/res/values-it/strings.xml` l.537, 53, 31. Android parla anche di inviare perché chiede per gruppo; myGlass dichiarerebbe solo `READ_SMS` (che così non possa inviare è la regola generale dei gruppi: non riletta qui).
- Bloccata, dalla richiesta dentro myGlass: una volta sola la finestra "All'app è stato negato l'accesso a SMS" / "L'app ha richiesto l'accesso a un'autorizzazione sensibile che può mettere a rischio le tue informazioni finanziarie e personali. È possibile che l'app non funzioni correttamente senza questa autorizzazione limitata. Scopri di più su come consentire l'accesso", con un solo tasto di chiusura. Le volte dopo la richiesta è negata senza mostrare niente. — perm `…/permission/ui/GrantPermissionsActivity.java` l.505-618, 1239-1255; `…/ecm/EnhancedConfirmationDialogActivity.kt` l.194-246; `values-it/strings.xml` l.731-732
- Bloccata, da Impostazioni: la scelta "Consenti" del permesso è grigia, e così l'interruttore dell'accesso alle notifiche; toccarli apre la stessa finestra col testo generico "All'app è stato negato l'accesso". — perm `…/AppPermissionViewModel.kt` l.618-627, 730-745; settings `…/notificationaccess/ApprovalPreferenceController.java` l.91-136; perm `values-it/strings.xml` l.735-736. In Impostazioni c'è ancora il testo più vecchio "Impostazioni con limitazioni — Per la tua sicurezza, questa impostazione non è al momento disponibile." (settings `res/values-it/strings.xml` l.5446, 5448): quale dei due compaia su un telefono **non verificato**.
- Sblocco: Impostazioni → App → myGlass → menu ⋮ → **"Consenti impostazioni con limitazioni"**, poi lo sblocco del telefono, poi "Impostazioni con limitazioni consentite per myGlass". Sul telefono in italiano è scritto "con limitazioni", non "con restrizioni". La voce compare **solo dopo** che la finestra del blocco è stata vista una volta. — settings `src/com/android/settings/spa/app/appinfo/AppInfoSettingsMoreOptions.kt` l.55-120, 189-204; `…/applications/appinfo/AppInfoDashboardFragment.java` l.435-460, 533-600; `res/values-it/strings.xml` l.2097, 5447

### 1.4 Come fa myGlass a sapere di essere bloccata
- Non può leggerlo. L'app-op è a lettura riservata (fwb `core/java/android/app/AppOpsManager.java` l.3754; `services/core/java/com/android/server/appop/AppOpsService.java` l.4773-4790), e `EnhancedConfirmationManager` è API di sistema (`EnhancedConfirmationService.java` l.392-397).
- Restano indizi: `getInstallSourceInfo(…).getPackageSource()` dice l'origine dell'ultima installazione, non lo stato scritto alla prima; una richiesta che torna negata; `isNotificationListenerAccessGranted` ancora falso al ritorno.
- **Ne segue:** dopo un rifiuto conviene una riga che spiega dove toccare, con "Apri" su `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`, senza indovinare il motivo.

## 2. Leggere gli SMS

### 2.1 Dove e cosa
- Provider `sms`, `mms`, `mms-sms`: esportati, lettura con `READ_SMS`. — telprov `AndroidManifest.xml` l.79-117
- URI: `content://sms`, `/inbox`, `/sent`, `/conversations`; `content://mms`, `content://mms/part`; `content://mms-sms/search`. — fwb `core/java/android/provider/Telephony.java` l.874, 1066, 1129, 1312, 2777, 3070, 3294
- Chi non è l'app SMS predefinita legge la vista `sms_restricted`: solo ricevuti e inviati (`type` 1 e 2). — telprov `src/com/android/providers/telephony/MmsSmsDatabaseHelper.java` l.996-1000
- Colonne: `_id, thread_id, address, person, date, date_sent, protocol, read, status, type, reply_path_present, subject, body, service_center, locked, sub_id, error_code, creator, seen`, e su Android 17 `contains_otp, transaction_id, restricted`. `address` è il numero o il nome del mittente; ordine di serie `date DESC`. — `MmsSmsDatabaseHelper.java` l.1213-1239

### 2.2 Cercare nel testo
- `body LIKE ?` passa, `LIMIT` no. Su Android 17 il provider usa la grammatica severa: `SELECT, FROM, WHERE, GROUP, HAVING, WINDOW, VALUES, ORDER, LIMIT` nella selezione o nell'ordine danno `IllegalArgumentException("Invalid token LIMIT")`, che arriva a chi ha chiesto. Il provider non legge nessun parametro `limit`. — telprov `SmsProvider.java` l.244-275, ≈281-284, 592; fwb `core/java/android/database/sqlite/SQLiteQueryBuilder.java` l.811-836; `SQLiteTokenizer.java` l.253-275, 299-314
- Rifiutate anche sottoquery, `UNION`, `JOIN` e le funzioni `SUBSTR, INSTR, HEX, PRINTF…`: il testo non si accorcia in SQL. — telprov `SqlQueryChecker.java` l.28-43
- Nelle copie di LineageOS la grammatica severa c'è in `lineage-22.2`, `23.2`, `24.0` e non in `22.0`, `23.0`: dipende dagli aggiornamenti di sicurezza.
- **Ne segue:** `body LIKE ?` con `date DESC`, e si leggono le prime N righe del cursore, su ogni versione. Il provider conta comunque tutte le righe prima di rispondere (`cursor.getCount()`, l.253).
- Indici: solo `(type, thread_id)` e `(thread_id, date)`. Una ricerca nel testo legge tutta la tabella. — `MmsSmsDatabaseHelper.java` l.851-867
- **Misura, non su un telefono** (questo computer Linux, SQLite 3.55, tabella, viste e indici fatti come quelli di Android 17; `/tmp/claude-0/s/152947695241/scratchpad/search-design/tools/sms_bench.py`): con 20.000 messaggi (153 caratteri in media, 5,3 MB) 23–37 ms a ricerca e 56 ms a leggere tutti i testi; con 100.000, 157–246 ms. Su un telefono mi aspetto qualche volta tanto: lavoro per `Search.slow`.
- C'è anche la ricerca del provider: `content://mms-sms/search?pattern=<parole>`. Usa un indice a testo pieno (`words`, FTS3) su SMS e testo degli MMS, risponde **una riga per conversazione**, vuole proiezione, selezione e ordine nulli, non è riservata all'app SMS predefinita e applica gli stessi filtri. — telprov `MmsSmsProvider.java` l.230-296, 675-678, 736-760; `MmsSmsDatabaseHelper.java` l.816; `SmsProvider.java` l.1183-1188. Se l'indice contenga tutti i messaggi (per esempio quelli rimessi da un backup) e come tratti gli accenti: **non verificato**.

### 2.3 Cosa resta nascosto
- Codici: un SMS riconosciuto come codice è nascosto per 3 ore a chi non è "fidato"; per un'app con `targetSdk 37` vale per tutti i codici. — telprov `ProviderUtil.java` l.68-71, 402-447
- Fidati: chi ha `RECEIVE_SENSITIVE_NOTIFICATIONS`, le app di sistema, un telefono gestito, i ruoli SMS, Assistente, Telefono e gestione del dispositivo (**non Home**), l'app-op `OP_READ_OTP_SMS`. — fwb `telephony/java/android/telephony/SmsManager.java` l.324-326, 3932-3990, 4018
- **Letto nella documentazione** (https://developer.android.com/about/versions/17/behavior-changes-17 e https://developer.android.com/about/versions/17/behavior-changes-all): "do not become available until three hours after receipt … SMS provider database queries are filtered. The SMS message is available to these apps after the delay."
- In Android 15 e 16 fino a QPR1 non c'è (`lineage-22.0`, `22.2`, `23.0`: nessun riferimento a OTP in `SmsProvider.java`); c'è da `lineage-23.2`.
- Messaggi RCS "con restrizione" (Android 17, flag `secure_access_to_restricted_rcs_messages`): chi li scrive può segnarli leggibili solo da chi ha l'app-op `read_restricted_messages`, che i ruoli danno ad Assistente, Telefono, SMS e dispositivi associati, **non a Home**. — fwb `Telephony.java` l.143-200; `AppOpsManager.java` l.3170-3192, 3961; perm `PermissionController/res/xml/roles.xml` l.183, 297, 391
- SIM e utenti: le righe sono filtrate sulle SIM associate all'utente che chiede; senza SIM associate la risposta è vuota. — telprov `ProviderUtil.java` l.236-299; `SmsProvider.java` l.536-560. In un profilo secondario può quindi non vedersi niente: **non verificato su un telefono**.

### 2.4 MMS e RCS
- MMS: stesso permesso. Il testo è nelle parti (`content://mms/part`, `ct='text/plain'`, colonna `text`). — telprov `MmsProvider.java` l.254-340, 526-533
- RCS: l'app Messaggi di GrapheneOS è SMS e MMS (che non abbia RCS: **non verificato** in dettaglio). Dove Google Messages tenga le chat RCS: **non verificato**. Conviene non promettere gli RCS.

### 2.5 Nomi dai numeri
- `ContactsContract.PhoneLookup` (`content://com.android.contacts/phone_lookup/<numero>`, colonna `DISPLAY_NAME`) con `READ_CONTACTS`. — fwb `core/java/android/provider/ContactsContract.java`, classe `PhoneLookup` (letto il javadoc, non il provider)
- myGlass legge già i contatti coi numeri e può abbinare da sé. — `/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/People.kt`
- GrapheneOS, "Contact Scopes": l'app a cui l'utente concede solo alcuni contatti vede una copia con quelli soli. — contactsprov `ContactScopes.md`. I nomi ci sono quindi solo per i contatti concessi.
- **Letto nella documentazione** (behavior-changes-17): con `targetSdk 37` da `ContactsContract.Data` spariscono `ACCOUNT_NAME` e `ACCOUNT_TYPE`; myGlass non li usa.

### 2.6 Aprire
- `Intent(ACTION_SENDTO, "smsto:<numero>")` apre la conversazione con quel numero. Nell'app di GrapheneOS lo riceve `LaunchConversationActivity`, esportata, per `sms`, `smsto`, `mms`, `mmsto`. — messaging `AndroidManifest.xml`; `src/com/android/messaging/ui/conversation/LaunchConversationActivity.java` l.64-104. myGlass lo fa già (`People.write`).
- **Sul messaggio trovato non si apre:** l'activity della conversazione non è esportata e da fuori non le si passa un messaggio. — messaging `src/com/android/messaging/ui/UIIntents.java` l.39-82. Per le altre app di messaggi: **non verificato**; nessuna API di Android lo prevede.
- Un mittente con un nome al posto del numero ("POSTE"): cosa faccia `smsto:` **non verificato**.

## 3. Accesso alle notifiche

### 3.1 La pagina di Android
- `Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` con l'extra `EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME` (il nostro servizio, `flattenToString`) apre direttamente la pagina di myGlass, con l'interruttore "Consenti l'accesso alle notifiche". — fwb `core/java/android/provider/Settings.java` l.2168-2196; settings `AndroidManifest.xml` l.4388-4398; `…/notificationaccess/NotificationAccessDetails.java` l.73-112, 278-300; `res/values-it/strings.xml` l.4330
- Accendendo, Android chiede: "Consentire a myGlass di accedere alle notifiche?", ed elenca "Leggere le tue notifiche: Può leggere le tue notifiche, incluse informazioni personali quali contatti, messaggi e foto.", "Rispondere ai messaggi", "Modificare le impostazioni". Elenca tutto quello che un lettore può fare, anche se myGlass legge soltanto. — settings `values-it/strings.xml` l.4332-4339
- Sotto l'interruttore l'utente può togliere tipi ("In tempo reale", "Conversazioni", "Notifiche", "Silenziose") e singole app; il servizio può dichiarare nel manifest i tipi che vuole. — settings `values-it/strings.xml` l.4343-4352; fwb `core/java/android/service/notification/NotificationListenerService.java` l.82-112
- Impostazioni con limitazioni: vale il punto 1. Con Obtainium su GrapheneOS l'interruttore è libero.
- Sapere se è acceso: `NotificationManager.isNotificationListenerAccessGranted(ComponentName)` e `onListenerConnected()`, pubblici.
- Nel manifest serve un servizio con `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"`: è un attributo del servizio, non un `<uses-permission>`. — fwb `core/res/AndroidManifest.xml` l.8698-8699
- Su GrapheneOS il launcher di serie ha l'accesso senza chiederlo (`config_defaultListenerAccessPackages`, fwb `config.xml` l.5251); myGlass deve chiederlo.

### 3.2 Cosa si legge
- Da `Notification.extras`: `EXTRA_TITLE` (l.1393), `EXTRA_TEXT` (1405), `EXTRA_BIG_TEXT` (1500), `EXTRA_CONVERSATION_TITLE` (1706), `EXTRA_MESSAGES` (1721; si aprono con `MessagingStyle.Message.getMessagesFromBundleArray`, l.11015: testo, ora, mittente), `EXTRA_HISTORIC_MESSAGES` (1730), `EXTRA_IS_GROUP_CONVERSATION` (1736), `EXTRA_MESSAGING_PERSON` (1700), `EXTRA_PEOPLE_LIST` (1628). Al massimo 25 messaggi per notifica (l.9892). Poi `getShortcutId()` (4824), `getLocusId()` (4835), `contentIntent` (427), `number` (414). — fwb `core/java/android/app/Notification.java`
- Cosa ci mette lo decide l'app. Signal mette nome e testo solo se le sue impostazioni di privacy lo permettono e non è bloccata. — signal `…/notifications/v2/NotificationBuilder.kt` l.90-166, 204, 296-338. Telegram e Messaggi di GrapheneOS usano `MessagingStyle`. — telegram `…/NotificationsController.java` l.5294-5336; messaging `…/datamodel/BugleNotifications.java` l.773-795
- `contentIntent` si può mandare: apre quello che l'app ha deciso, di solito la conversazione, non un messaggio scelto. Chi lo manda deve acconsentire all'apertura di una schermata (`ActivityOptions.setPendingIntentBackgroundActivityStartMode`; fwb `core/java/android/app/ActivityOptions.java` l.124-176). **Letto nella documentazione** (https://developer.android.com/guide/components/activities/background-starts): con myGlass sullo schermo basta `MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE`; un'apertura bloccata non dà errore, solo una riga nel log.

### 3.3 Notifiche "sensibili" (da Android 15)
- Come: quando l'assistente delle notifiche segna una notifica come sensibile, ai lettori non fidati arriva una copia col nome dell'app al posto del titolo, "Contenuti sensibili della notifica nascosti" al posto del testo, senza messaggi. Vale anche per `getActiveNotifications`. — fwb `services/core/java/com/android/server/notification/NotificationManagerService.java` l.16305-16315, 16509-16610, ≈6940-6990; `core/res/res/values-it/strings.xml` l.2696
- Per chi: è fidato chi ha `RECEIVE_SENSITIVE_NOTIFICATIONS`, o è firmato dal sistema, o ha l'app-op `OP_RECEIVE_SENSITIVE_NOTIFICATIONS` permessa, o ha un dispositivo associato. — `NotificationManagerService.java` l.16418-16456
- **Il ruolo Home dà quell'app-op:** `<app-op name="android:receive_sensitive_notifications" mode="allowed" minSdkVersion="35"/>`. — perm `PermissionController/res/xml/roles.xml` l.462-506 (l.504). Si mette senza che l'app dichiari niente. — perm `…/role/controller/model/AppOp.java` l.107-113; `Permissions.java` l.884-915. Uguale in Android 15, 16, 17 (LineageOS, `roles.xml` di `lineage-22.0`, `22.2`, `23.0`, `23.2`, `24.0`).
- La fiducia è guardata quando il servizio si collega (`NotificationManagerService.java` l.15775-15797, 15903-15909). Se l'accesso è stato dato prima di diventare Home predefinita, vale dal collegamento dopo: `requestUnbind` e `requestRebind`, o il riavvio di myGlass.
- Il ruolo darebbe anche il *permesso* `RECEIVE_SENSITIVE_NOTIFICATIONS` (`roles.xml` l.500; fwb `AndroidManifest.xml` l.10411-10424), ma solo a chi lo dichiara (`Permissions.java` l.121-143). Sarebbe **un permesso nuovo, da chiedere all'utente**: per le notifiche non serve; toglierebbe però anche l'attesa di tre ore sugli SMS coi codici.
- **Letto nella documentazione** (https://developer.android.com/about/versions/15/behavior-changes-all, "OTP Redaction"): "Android will stop untrusted apps that implement a NotificationListenerService from reading unredacted content from notifications where an OTP has been detected."
- Chi decide che una notifica è sensibile: l'assistente di serie `android.ext.services/…notification.Assistant` (fwb `config.xml` l.5807). Il suo codice non era leggibile da qui: come riconosce un codice, e se su GrapheneOS è acceso di serie, **non verificato**.
- Blocco app (Android 17 QPR2; flag accesi nella configurazione di GrapheneOS, pagine presenti in Impostazioni): le notifiche di un'app bloccata dall'utente arrivano a **tutti** i lettori, Home predefinita compresa, con "Nuovo messaggio" o "Nuova notifica" al posto del contenuto, e le sue scorciatoie non vengono date alla Home. **Tranne quelle tenute da parte per una notifica (cached), che servono alle bolle**: chi chiede `FLAG_MATCH_CACHED` le riceve lo stesso, senza i segni dynamic, pinned e manifest, «to ensure they do not show up in the Launcher»; sta a chi le chiede non mostrarle (`ShortcutPackage.java` l.829-843, ramo 17-qpr2; trovato da chi ha riletto la parte 1). — `NotificationManagerService.java` l.16309-16345, 16488-16508; fwb `values-it/strings.xml` l.2694-2695; `services/core/java/com/android/server/pm/ShortcutPackage.java` (`filter`). Che la funzione sia visibile nelle versioni pubblicate di GrapheneOS: **non verificato**.

### 3.4 Cercare senza salvare
- `getActiveNotifications()` dà le notifiche ancora presenti, già filtrate per i tipi e le app concessi. — fwb `NotificationListenerService.java` l.1071-1080; `NotificationManagerService.java` l.14393-14408. Basta per cercare nei messaggi ancora nella tendina, senza scrivere niente su disco.
- Una notifica tolta non si recupera: la cronologia di Android è API nascosta e chiede `ACCESS_NOTIFICATIONS` (`signature|privileged|appop`). — `NotificationManagerService.java` l.6444-6448; fwb `AndroidManifest.xml` l.8520-8521. Per i messaggi già tolti myGlass dovrebbe salvarli: non è tra le cose approvate.

### 3.5 Numeretti
- `Ranking.canShowBadge()` è vero se l'utente tiene accesi i pallini (`notification_badging`) e l'app e il canale li permettono; falso se Non disturbare li sopprime, se una bolla sostituisce la notifica, o per una notifica multimediale. — fwb `services/core/java/com/android/server/notification/BadgeExtractor.java` l.47-75
- Launcher3 scarta: chi ha `canShowBadge()` falso, i riassunti di gruppo (`FLAG_GROUP_SUMMARY`), le notifiche senza titolo né testo, e nel vecchio canale di serie quelle in corso. Il numero è la somma di `max(1, notification.number)` per notifica, fino a 999. All'avvio rilegge tutto con `getActiveNotifications`; se l'utente spegne i pallini si scollega. — launcher3 `src/com/android/launcher3/notification/NotificationListener.java` l.309-332; `…/dot/DotInfo.kt`; `…/notification/NotificationKeyData.java`

## 4. Conversazioni come scorciatoie

- Chi legge: `LauncherApps.getShortcuts` risponde solo alla Home predefinita (o all'assistente vocale attivo); nessun permesso da dichiarare. — fwb `core/java/android/content/pm/LauncherApps.java` l.1509-1537; `services/core/java/com/android/server/pm/LauncherAppsService.java` l.1229-1340; `ShortcutService.java` l.3050-3150
- `FLAG_MATCH_DYNAMIC`, `FLAG_MATCH_PINNED` (quelle fissate da noi), `FLAG_MATCH_MANIFEST` e **`FLAG_MATCH_CACHED`** sono aperti alla Home predefinita. — `LauncherApps.java` l.380-498; `ShortcutService.java` l.3332-3384
- **`FLAG_GET_PERSONS_DATA`** e `FLAG_MATCH_PINNED_BY_ANY_LAUNCHER` chiedono `ACCESS_SHORTCUTS` (`signature|role|recents`, fwb `AndroidManifest.xml` l.9299-9300), che il ruolo Home non dà: con il primo una Home normale riceve `SecurityException`. — `LauncherAppsService.java` l.1229-1340
- Cosa arriva di una scorciatoia: id, pacchetto, activity, etichetta corta e lunga, categorie, `rank`, `locusId`, extras, `isDynamic()`, `isCached()`. **Non le persone e non l'intent**; `isLongLived()` e `getPersons()` non sono pubblici. — fwb `core/java/android/content/pm/ShortcutInfo.java` l.213-214, 1816, 1955-1978
- "In cache": quando una notifica nomina una scorciatoia di lunga durata, Android la tiene finché ci sono notifiche di quella conversazione, anche se l'app la toglie. — `NotificationManagerService.java` l.10064-10071; fwb `…/notification/ShortcutHelper.java` l.122-176
- Limiti: 15 per activity, 100 per app. — `ShortcutService.java` l.191-194
- Aprire: `LauncherApps.startShortcut` apre dinamiche, fissate, del manifest e in cache, con l'identità dell'app che le ha pubblicate; l'activity non deve essere esportata. — `LauncherAppsService.java` l.1510-1575; `ShortcutService.java` l.3610-3636; `ShortcutInfo.java` l.2068-2071
- **myGlass oggi** chiede `FLAG_MATCH_MANIFEST | FLAG_MATCH_DYNAMIC` e apre con `startShortcut`: le conversazioni pubblicate come scorciatoie dinamiche sono già tra le "azioni" della ricerca. Manca `FLAG_MATCH_CACHED`. — `/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/search/Search.kt` l.244-258; `/home/user/myGlass/app/src/main/java/io/github/sirionero/myglass/apps/Apps.kt` l.170-179

Cosa pubblicano le app:
- **Signal:** le 10 conversazioni più recenti, dinamiche e di lunga durata; id = id del destinatario; etichetta corta = nome breve, lunga = nome. **Nessuna se in Signal è acceso il blocco schermo**; le archiviate tolte; una in più quando serve a una notifica. — signal `app/src/main/java/org/thoughtcrime/securesms/util/ConversationUtil.java` l.≈131-262; `ConversationShortcutUpdateJob.java` l.60-90
- **Telegram:** dinamiche `did3_<id>` per le chat più usate (fino a 11 col limite di serie) più "compose"; **nessuna se c'è un codice di accesso**. In più una di lunga durata `ndid_<id>` per chi manda una notifica, solo con le "bolle" accese e non per i canali: la stessa chat può comparire due volte. — telegram `TMessagesProj/src/main/java/org/telegram/messenger/MediaDataController.java` l.5001-5185; `NotificationsController.java` l.3671-3710
- **Messaggi di GrapheneOS:** una di lunga durata per ogni conversazione che manda una notifica; etichetta = titolo della conversazione. — messaging `src/com/android/messaging/datamodel/BugleNotifications.java` l.773-795
- **WhatsApp:** chiuso, **non verificato**. **Riportato da terzi** (risposte di sviluppatori, non documentazione): le sue righe nei contatti hanno il tipo `vnd.android.cursor.item/vnd.com.whatsapp.profile` ([copia di una risposta di Stack Overflow](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/a/35983348), [un'altra](https://kiwix.lema.org/stackoverflow.com_en_all_2023-11/a/38674897)); WhatsApp descrive un indirizzo per aprire una chat da un numero ([FAQ per sviluppatori Android](https://whatsapp.com/faq/android/28000012)). Se pubblica scorciatoie di conversazione si vede solo su un telefono.
- Né Signal né Telegram mettono qualcosa nell'indice di ricerca di Android (AppSearch): 0 file nei due repository.

## 5. Cosa non si può

- **Signal:** il testo delle chat non si legge. I suoi cinque provider sono `exported="false"`, il database è cifrato (SQLCipher), e da fuori ci sono solo azioni: aprire la chat da una riga dei contatti (`vnd.android.cursor.item/vnd.org.thoughtcrime.securesms.contact`), chiamate, link `signal.me` e `sgnl:`. — signal `app/src/main/AndroidManifest.xml` l.717-725, 1630-1666; `gradle/libs.versions.toml` l.184
- **Telegram:** non si legge. È esportato solo il provider dei suoni delle chiamate; ha righe nei contatti (`vnd.org.telegram.messenger.android.profile`) e un'activity che apre una chat. — telegram `TMessagesProj/src/main/AndroidManifest.xml` l.261, 317, 396-399, 643-662
- **WhatsApp:** non si legge, per la regola di Android che tiene i file di ogni app per sé; il suo manifest non l'ho letto: **non verificato** nel dettaglio.
- Confermato quindi. Di queste app restano tre cose: il testo dentro una notifica finché è nella tendina (se l'app ce lo mette e non è bloccata), il nome delle conversazioni pubblicate come scorciatoie, aprire la chat. Niente ricerca nei messaggi vecchi.

## Non verificato, tutto insieme

- Niente provato su un telefono o in un emulatore. I tempi sono di un computer.
- `android.googlesource.com` è bloccato dal proxy. `support.google.com` e `grapheneos.org` non sono tra i siti che questa sessione raggiunge: andrebbero aggiunti nelle sue impostazioni di rete. La pagina di aiuto di Google sulle impostazioni con limitazioni e le pagine di GrapheneOS non sono state lette.
- Installatori di fiducia sui Pixel di serie; Android 13 e 14; Obtainium con installatore esterno o Shizuku.
- Come ExtServices riconosce un codice, e se su GrapheneOS è acceso.
- WhatsApp, tutto. Google Messages e RCS.
- Blocco app: se è visibile su GrapheneOS.
- SMS in un profilo secondario o di una SIM tolta; notifiche di un profilo privato o di lavoro.
- Per Android 15 e 16 ho riletto solo impostazioni con limitazioni, ruoli e provider SMS; il resto è letto sulla 17.

## In dieci righe: cosa può promettere myGlass

1. "Cerca anche nei tuoi SMS", dopo un permesso che accendi tu. Android nella domanda dice "inviare e visualizzare": myGlass legge soltanto.
2. "Con Obtainium basta quel tocco." Se l'hai installata da un file, Android dice "All'app è stato negato l'accesso": si rimedia una volta da Impostazioni → App → myGlass → ⋮ → "Consenti impostazioni con limitazioni".
3. "Un SMS con un codice lo trovi dopo tre ore": è Android che lo tiene nascosto.
4. "Toccando un messaggio si apre la conversazione", non quel messaggio preciso.
5. "Coi contatti accesi vedi il nome al posto del numero"; su GrapheneOS solo dei contatti che hai concesso.
6. "Trova i messaggi arrivati da poco nelle altre app, finché la notifica è ancora nella tendina": serve "Consenti l'accesso alle notifiche", e myGlass non ne salva nessuno.
7. "Trova per nome le chat recenti di Signal, Telegram e Messaggi, e le apre": lo fa già, senza permessi.
8. "I numeretti sulle icone", con lo stesso accesso alle notifiche, contati come li conta la Home di Android.
9. "Non cerca nei vecchi messaggi di Signal, WhatsApp, Telegram": nessuna app può. Se un'app nasconde il testo nelle notifiche o è bloccata, myGlass sa solo che c'è un messaggio.
10. "Niente esce dal telefono": nessun accesso a Internet, niente salvato, due interruttori spenti finché non li accendi tu.