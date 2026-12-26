# Compito: la porta di Plancia per la ricerca di myGlass

Questo compito è completo da solo: non serve conoscere né Plancia né myGlass. Il patto intero tra le due app è
`docs/SOURCES.md` nel repository di myGlass (`SirioNero/myGlass`); il coordinatore te lo dà insieme a questo foglio. Se qui e lì
c'è una differenza, vale il patto: fermati e scrivilo.

Il coordinatore ti dice due cose prima che cominci: se l'utente ha approvato JUnit, e da quale versione di myGlass la porta
serve.

## Dove sei

- Repository: `SirioNero/Home-Assistant-on-Gearslip`, clone in `/home/user/home-assistant-on-gearslip`. L'app si chiama
  **Plancia**, pacchetto `it.plancia.ha`: mostra le plance di Home Assistant sullo schermo dell'auto. Sul telefono ha una sola
  schermata, le impostazioni (lingua, due indirizzi, token, "Salva e prova"). Tiene indirizzo e token e ha il permesso
  `INTERNET`.
- Ramo: `feature/myglass-door`, da `origin/main`, in un worktree tuo. **Mai spingere su `main`**: lì ogni push pubblica subito
  una Release (`.github/workflows/build.yml` r. 79-95), che arriva sui telefoni. A unire pensa il coordinatore.
- I file: `app/src/main/java/it/plancia/ha/` con `car/` (lo schermo dell'auto), `data/` (`HaClient.kt` la connessione
  WebSocket, `HaRepository.kt` la connessione tenuta viva in auto, `Settings.kt` le preferenze, `AccountProvider.kt` e
  `MyCarBridge.kt` le due porte per myCar), `phone/` (`SettingsActivity.kt`, `Languages.kt`); `res/values*/` in nove lingue
  (`values`, `-it`, `-de`, `-el`, `-es`, `-fr`, `-pt`, `-ru`, `-zh`); `res/values/arrays.xml`.
- Come si compila: solo con GitHub Actions, il workflow "Compila Plancia", a ogni push su ogni ramo. Gradle 8.9 lo installa il
  workflow (nel repository non c'è `gradlew`), Java 17, `compileSdk` 35, `minSdk` 26, `targetSdk` 34, senza R8. Esito e log:
  `gh api "repos/SirioNero/Home-Assistant-on-Gearslip/actions/runs?branch=feature/myglass-door&per_page=5"`, poi
  `gh api repos/SirioNero/Home-Assistant-on-Gearslip/actions/jobs/<id>/logs`. Aspetta controllando ogni 30-60 secondi. Dalla
  sessione cloud il Maven di Google non si raggiunge: non provare a compilare lì.
- **Oggi non c'è nessun test e nessuna libreria di test** (`app/build.gradle.kts` r. 67-74). JUnit 4
  (`testImplementation("junit:junit:4.13.2")`, non entra nell'APK) è una dipendenza nuova, ed è tra le domande all'utente. Se
  ha detto sì: aggiungila e fai girare i test nella corsa (vedi "Il workflow"). Se non si sa ancora: scrivi regole e test lo
  stesso, in `app/src/test/`, lascia fuori il job dei test, e dillo.
- Lo stile: codice in inglese, **commenti e commit in italiano**, come quelli che ci sono. Commit piccoli. Niente pull request,
  tag, rebase, force-push. Repository pubblico: niente dati personali, niente indirizzi veri negli esempi.

## Cosa non toccare

- **La firma.** In `app/build.gradle.kts` le righe della firma hanno dentro dei valori di riserva (r. 31 e 33): non ricopiarli
  da nessuna parte (né nel resoconto, né in un commit, né nei log), non cambiarli, non spostarli. La chiave arriva dal secret
  `PLANCIA_KEYSTORE` e non va mai nel repository. Di quei valori si scrive solo "file e riga".
- Lo schermo dell'auto (`car/*`), `AccountProvider`, `MyCarBridge`, l'azione `io.github.sirionero.mycar.BRIDGE`, l'authority
  `it.plancia.ha.account`: myCar ci conta, e la sua CI scarica gli APK di Plancia.
- **`hosts_allowlist` in `arrays.xml`**: è anche l'elenco degli schermi d'auto ammessi. myGlass lì **non** va: ha una lista
  sua.
- `targetSdk` resta 34. Nessun permesso nuovo. Nessuna dipendenza nuova oltre a JUnit, se approvata. Non creare `Plancia.zip`
  nella radice: il workflow lo scompatterebbe sopra il repository.
- Come Plancia si collega per l'auto (`HaRepository.connectLoop`) e **l'ordine degli indirizzi per l'auto** (`Settings.kt`
  r. 10): non cambiarli. Quello che vedi di rischioso scrivilo nel resoconto: lo decide l'utente.

## Perché

myGlass è la schermata Home dello stesso autore, e non ha il permesso `INTERNET`, per scelta. L'utente vuole che cercando lì
"luce cucina" la trovi, veda se è accesa e la accenda. myGlass non può parlare con Home Assistant: lo fa Plancia. Plancia dà a
myGlass **l'elenco** delle cose di casa (myGlass cerca da sé: a Plancia non arriva mai quello che l'utente scrive) e fa lei il
comando. myGlass non vede né l'indirizzo né il token.

Due critici hanno provato a rompere la prima stesura di questo compito. Le tre regole più strette vengono da lì: quali cose si
comandano, dove va il token, cosa dice l'interruttore. Niente di quello che segue è stato visto su un telefono.

## Cosa deve fare

1. **Un provider esportato**, `it.plancia.ha.myglass`, con l'intent filter `io.github.sirionero.myglass.SOURCE`, senza
   permesso nel manifest: chi può chiamare lo decide il codice. In ogni chiamata, per prima cosa: `callingPackage` (nullo o
   eccezione = estraneo), e `PackageManager.hasSigningCertificate(pacchetto, impronta, CERT_INPUT_SHA256)`, come fa
   `AccountProvider.kt` r. 56-66. Chi può chiamare sta in una **lista nuova** (un `string-array` suo, righe
   "impronta,pacchetto"), con una riga sola:
   `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31,io.github.sirionero.myglass`.
   - A chiunque altro: `SecurityException`, e niente altro.
   - **Mai `io.github.sirionero.myglass.dev`**: la sua chiave è di tutti. Pacchetto esatto, niente prefissi.
   - **Nessuna scorciatoia per le build di debug.** `MyCarBridge.kt` r. 171 ne ha una (`BuildConfig.DEBUG`): qui no. Il README
     e ogni Release dicono di installare l'APK di debug (`build.yml` r. 94), quindi una porta aperta nel debug è aperta sui
     telefoni. **Nei file della porta la parola `BuildConfig` non compare**: il workflow lo controlla.
   - Sotto Android 9 la porta non risponde a nessuno.
   - Perché Plancia possa guardare se myGlass c'è, nel manifest:
     `<queries><package android:name="io.github.sirionero.myglass" /></queries>`. Non è un permesso.
2. **Tre interruttori nella schermata**, tutti spenti, in nove lingue, visibili solo se myGlass con quella firma è installata.
   Ognuno promette **solo quello che il codice garantisce**. Stanno in file dentro `noBackupFilesDir`, non nelle preferenze:
   così un backup non li riaccende su un altro telefono.
   - **"myGlass può trovare le cose di casa e comandare luci, ventilatori, tapparelle, lettori e aspirapolvere"**. Sotto: nomi,
     stanze e stati vanno a myGlass, che è su questo telefono e non ha rete; porte, cancelli, garage, serrature e allarme da lì
     si vedono e non si comandano; da quale versione di myGlass serve (se il coordinatore non ha ancora il numero: "con la
     prossima versione di myGlass"). Acceso: Plancia legge subito l'elenco e dice quante cose ha trovato o perché no. Spento:
     **la copia dell'elenco si cancella**.
   - **"Anche prese, clima, scene, script e pulsanti"**. Sotto: "Possono fare qualsiasi cosa tu abbia programmato in Home
     Assistant, anche aprire un cancello o togliere l'allarme. In myGlass chiedono un secondo tocco."
   - **"Anche con l'indirizzo http://"**, solo se tra gli indirizzi salvati non ce n'è uno `https`. Sotto: "Con un indirizzo che
     comincia con http:// la chiave di casa viaggia senza protezione. Accendilo solo se quell'indirizzo si raggiunge soltanto
     da casa tua o dalla tua VPN."
   - Sotto gli interruttori, sempre: com'è andata l'ultima lettura e l'ultimo comando (l'ora e l'esito, senza nomi). È il solo
     modo che l'utente ha di capire, a casa sua, cosa non va.
3. **`call("hello")`** → `version` 1, `what` = `home`, `count` (quante cose ha la copia in tutto), `stamp` (un numero che
   cambia ogni volta che la copia cambia), `state`: `ready`; `off` se il primo interruttore è spento; `not_set_up` se mancano
   indirizzo o token, o se c'è solo `http` e il terzo interruttore è spento. Senza rete, subito.
4. **L'elenco**: `query` su `content://it.plancia.ha.myglass/things` → un `MatrixCursor` con le colonne del patto (`id`,
   `title`, `place`, `words`, `kind`, `state`, `number`, `unit`, `value`, `verb`, `opens`, `at`), **dalla copia**, mai dalla
   rete, entro un secondo. La copia sta in `cacheDir`, con accanto l'indirizzo a cui appartiene: se quello salvato è un altro,
   non vale. **Si cancella quando il primo interruttore si spegne e a ogni "Salva".** Finché non è `ready`: cursore vuoto.
   `opens` è sempre 0. Al massimo 2000 righe: se sono di più restano prima quelle che si comandano, e `count` dice il totale.
5. **`call("refresh")`**: apre una connessione, legge, chiude, salva la copia; al massimo 6 secondi; risponde `ok` o perché no
   (`no_network`, `no_answer`, `refused`, `not_set_up`, `off`). Due insieme: la seconda aspetta la prima e dà lo stesso esito.
   **Plancia tiene un minimo suo di 20 secondi tra due letture**: se ne arriva un'altra prima, risponde l'ultimo esito senza
   andare in rete.
6. **`call("act", id, verb)`**: al massimo 10 secondi, uno alla volta (`busy` al secondo), lo stesso id non due volte in un
   secondo, **al più 20 comandi al minuto** (poi `busy`). Può correre insieme a un `refresh`. Nella stessa connessione, prima
   di mandare qualsiasi cosa:
   - l'id è nel **suo** elenco; se no `not_allowed`;
   - **rilegge quella cosa** (lo stato di adesso, col nome e la classe) e ricalcola tipo, parole pericolose e verbi **da
     quello che ha appena letto**. Se nome o tipo non sono quelli della copia: `changed`, niente parte, e la copia si
     aggiorna;
   - il verbo è **uno della tabella chiusa per quel tipo**, non per forza quello offerto adesso, ed è permesso dagli
     interruttori; se no `not_allowed`;
   - **se la cosa è già dove il verbo la porterebbe** (una luce già accesa e il verbo `on`): `done` col suo stato, senza
     mandare niente.
   Poi: si mette in ascolto di quella cosa, manda il servizio, aspetta che lo stato diventi quello atteso (5 secondi; 10 per
   una tapparella). `done` solo se l'ha visto cambiare; `sent` se Home Assistant ha preso il comando e lo stato non è cambiato
   in tempo; `unavailable` se la cosa non c'è o non risponde. Insieme all'esito, com'è adesso: `state`, `number`, `unit`,
   `value`, `verb`, `at`. **Home Assistant dice "riuscito" anche per una cosa che non esiste**: conta solo lo stato visto.

## Le regole, in Kotlin puro con test

**Le regole ricevono tipi di Kotlin, mai un `JSONObject`**: `org.json` nei test sul computer non funziona. Il passaggio da JSON
a quei tipi è uno strato sottile, a parte.

**Quali cose, e con che verbo.** Tabella chiusa: quello che non c'è non ha verbo, e quello che non è in nessuna riga non va
nell'elenco.

| Dominio di Home Assistant | `kind` | Verbi della tabella | Offerto, dallo stato | Servizio | Quando |
|---|---|---|---|---|---|
| `light` | `light` | `on`, `off` | spenta → `on`; accesa → `off` | `light.turn_on` / `turn_off` | sempre |
| `fan` | `fan` | `on`, `off` | come sopra | `fan.turn_on` / `turn_off` | sempre |
| `cover` con classe `awning`, `blind`, `curtain`, `shade`, `shutter` | `blind` | `open`, `close`, `stop` | chiusa → `open`; aperta → `close`; in movimento → `stop` (se `supported_features` lo dice) | `cover.open_cover` / `close_cover` / `stop_cover` | sempre |
| `media_player` | `media` | `play`, `pause` | suona → `pause`; in pausa o ferma → `play` (se `supported_features` lo dice) | `media_player.media_pause` / `media_play` | sempre |
| `vacuum` | `vacuum` | `start`, `dock` | al lavoro → `dock`; altrimenti → `start` | `vacuum.start` / `vacuum.return_to_base` | sempre |
| `switch`, `input_boolean` | `switch` | `on`, `off` | spenta → `on`; accesa → `off` | `<dominio>.turn_on` / `turn_off` | solo col secondo interruttore |
| `climate` | `climate` | `on`, `off` | spento → `on`; altro → `off` (se `supported_features` lo dice) | `climate.turn_on` / `turn_off` | solo col secondo interruttore |
| `scene` | `scene` | `run` | `run` | `scene.turn_on` | solo col secondo interruttore |
| `script` | `script` | `run` | ferma → `run` | `script.turn_on` | solo col secondo interruttore |
| `button`, `input_button` | `button` | `press` | `press` | `<dominio>.press` | solo col secondo interruttore |
| `cover` con classe `garage` | `garage` | nessuno | — | — | mai |
| `cover` con classe `gate` | `gate` | nessuno | — | — | mai |
| `cover` con classe `door`, `window`, un'altra, o senza | `door` | nessuno | — | — | mai |
| `lock` | `lock` | nessuno | — | — | mai |
| `alarm_control_panel` | `alarm` | nessuno | — | — | mai |
| `sensor`, `binary_sensor` | `sensor` | nessuno | — | — | mai |

- Mai `toggle`: il servizio è quello del verbo.
- Per scene, script e pulsanti `done` vuol dire: l'ora dell'ultima volta è cambiata.
- **Parole pericolose, per radice.** Si confrontano, tutto minuscolo e senza accenti (ü → u, ß → ss), quattro testi: il nome
  della cosa, il nome del suo dispositivo, il nome della sua stanza, il suo `entity_id` (con `_` e `.` come spazi). Una cosa
  che ne ha una **non ha verbo**, e la riga dice "non si comanda da qui" (in `value`). **Non vale per `light`, `fan`,
  `media_player`, `vacuum`**: "Luce garage" tiene il suo tasto. Tre modi:
  - *dentro la parola*: `cancell`, `garage`, `serratur`, `basculant`, `allarm`, `antifurt`, `siren`, `citofon`, `sblocc`,
    `apriport`, `portone`, `portoncin`, `alarm`, `unlock`, `doorlock`, `smartlock`, `padlock`, `deadbolt`, `intercom`,
    `garagentor`, `hoftor`, `gartentor`, `rolltor`, `haustur`, `haustuer`, `turoffner`, `tueroeffner`, `schloss`, `portail`,
    `serrur`, `verrou`, `interphon`, `cerradur`, `cochera`, `puerta`, `fechadur`, `portao`;
  - *a inizio parola*: `port`, `apri`, `gate`, `door`, `lock`;
  - *parola intera*: `box`, `tor`, `tur`, `tuer`.
  Prima del confronto si tolgono `portafinestr` e `porta finestr`: una portafinestra è una finestra. La lista è il minimo:
  aggiungi greco e russo per gli stessi otto concetti (cancello, garage, serratura, porta, allarme, sirena, citofono o
  apriporta, sblocca o apri), e in cinese, che non ha spazi, vale sempre "dentro". **Nel dubbio, niente tasto**: un falso
  allarme costa un tasto in meno, un buco costa un cancello aperto.
- **Stesso dispositivo.** Una cosa non ha verbo se il suo dispositivo ha anche una serratura, un allarme o una `cover` di
  classe `garage`, `gate` o `door`.
- `unavailable` e `unknown`: `state` = `unavailable`, nessun verbo. Ma `unknown` di una scena o di un pulsante (`scene`, `button`,
  `input_button`) è solo l'ora che non c'è ancora: il verbo resta, `state` niente.
- **Stati**: `on`/`off`; per `cover` `open`, `closed`, `opening`, `closing`; `lock` `locked`, `unlocked`, `locking`, `unlocking`,
  `jammed`, `open`, `opening`; `media_player` `playing`/`paused`/`idle` (`standby` è `off`); `vacuum`
  `cleaning`/`docked`/`returning`/`idle`/`paused`/`error`; `alarm_control_panel` com'è (`disarmed`, `arming`, `armed_home`,
  `armed_away`, `armed_night`, `pending`, `disarming`, `triggered`), e ogni altro `armed_…` è `armed`; un `binary_sensor` di porta, finestra o apertura
  `open`/`closed`. Per un sensore con un numero: `state` nullo, `number` il numero e `unit` la sua unità; per quello che non
  ha né un codice né un numero, `value` = lo stato com'è.
- **Cosa resta fuori**: le cose nascoste (`hb` nel registro) e quelle con una categoria (`ec`). Quelle disattivate non ci sono
  già.
- **Nomi**: `title` = `friendly_name` dello stato; `place` = il nome dell'area della cosa, o del suo dispositivo se lei non ne
  ha; `words` = il nome del dispositivo, se dice qualcosa in più.
- **Prima e dopo un comando**: quale stato si aspetta per ogni verbo; quando è `done`, quando `sent`; "già così" = `done`.
- **Chi può chiamare**: la riga della lista letta e confrontata (pacchetto esatto, impronta esatta).
- **Il dialogo con Home Assistant** (autenticarsi, leggere, comandare, vedere cambiare) come macchina a stati pura su tipi di
  Kotlin: i test la provano con un finto copione, senza rete.

Test: ogni riga della tabella, con e senza il secondo interruttore; ogni radice, anche nei nomi composti ("Apricancello",
"Cancelletto", "Apriporta", "Elettroserratura", "Portoncino", "Basculante", "Antifurto", "Garagentor") e nella stanza e
nell'id ("Relè 2" nella stanza "Cancello"); "Luce garage" e "Tapparella portafinestra" tengono il tasto; lo stesso dispositivo;
una cosa che manca; un verbo della tabella che non è quello offerto (passa); un verbo fuori tabella; "già così"; nome cambiato
(`changed`); `sent` e `done`; un elenco di tremila cose; la lista dei chiamanti con una riga rovinata; quale indirizzo; il
rifiuto ricordato e dimenticato; **quello che la porta scrive nel log per un elenco finto non contiene nessun nome**.

## La chiave di casa (il token)

Oggi Plancia manda il token a chiunque risponda `auth_required` all'indirizzo che prova (`HaClient.kt` r. 145), in chiaro se è
`http`; un indirizzo scritto senza schema diventa `http` (`Settings.kt` r. 55-60), e prova sempre prima quello di casa (r. 10).
Con la porta succederebbe più spesso che in auto, e su qualunque Wi-Fi. Per la porta, e solo per lei:

- **Se tra gli indirizzi salvati ce n'è uno `https`, la porta usa solo quelli. Non ripiega mai su `http`.**
- Se c'è solo `http`: leggere e comandare restano fermi finché il terzo interruttore è spento; acceso, **mai sulla sola rete
  cellulare**: la rete attiva deve essere Wi-Fi, cavo o VPN (`ConnectivityManager`, col permesso `ACCESS_NETWORK_STATE` che
  c'è già). Se no: `no_network`.
- **`refused` (il token rifiutato) si crede solo se viene da `https`.** Si ricorda per quell'indirizzo, e si dimentica quando
  la rete attiva cambia, dopo un'ora, o a ogni "Salva": fino ad allora la porta non riprova lì. Da `http` un rifiuto vale
  "casa non risponde" (`no_answer`) e non si ricorda: su un'altra rete, a quell'indirizzo può rispondere un altro Home
  Assistant.
- Nessuna lettura che non sia stata chiesta da myGlass.
- **Rete appena sveglia.** Plancia svegliata da myGlass può tentare un attimo prima di avere la rete: se il primo tentativo
  fallisce in meno di mezzo secondo (indirizzo non trovato, permesso negato), aspetta 300-500 ms e riprova **una volta**
  prima di rispondere `no_network`.
- Dopo un "non risponde" di meno di due minuti prima, il tentativo successivo dura 3 secondi in tutto.

## Home Assistant, quello che serve (letto nei sorgenti del core 2026.12; non provato)

- `HaClient` c'è: `connect(url, token)` (10 secondi), `command(tipo) { … }` (20 secondi: qui servono tempi più corti, da
  fuori), `subscribeEvents`. Gli manca un'iscrizione generica (per `subscribe_entities`) e va sempre chiuso. La forma "apri,
  chiedi, chiudi" è in `SettingsActivity.kt` r. 87-117. Per la porta: un `OkHttpClient` con 3 secondi per collegarsi.
- **Il log.** `HaClient` scrive l'eccezione intera di un messaggio che non riesce a leggere (r. 117-119), e i messaggi di
  `HaException` hanno dentro l'indirizzo (r. 54 e 65). Per la porta nel log va **solo la classe dell'errore**: mai `e.message`,
  mai l'eccezione. Se tocchi `HaClient`, il comportamento per l'auto non cambia.
- Stati: `subscribe_entities` con `include: {domains: [...]}` dà subito gli stati di quei domini in forma corta e poi i cambi;
  con `entity_ids: [...]` una cosa sola, che è quello che serve intorno a un comando.
- Registri: `config/entity_registry/list_for_display` (`ei` l'id, `ai` l'area, `di` il dispositivo, `hb` se è nascosta, `ec`
  la categoria), `config/area_registry/list`, `config/device_registry/list`. Cambiano di rado: rileggili quando hanno più di
  un'ora o manca qualcosa.
- Comando: `call_service` con `domain`, `service`, `target: {entity_id: …}`. La risposta arriva quando il servizio ha finito.
- `auth_invalid`: vedi "La chiave di casa". Home Assistant conta i tentativi sbagliati per indirizzo di chi chiama.
- Se nella sessione c'è il clone di myCar (`/home/user/sirionero/mycar`, sola lettura), lì c'è codice già provato:
  `car/JollyAction.kt`, `car/Jolly.kt`, `home/EntityWatch.kt`, `home/HaClient.kt`. **Attenzione**: myCar apre cancelli e garage
  con un tocco, per chi arriva in auto. Qui no.

## Android, quello che serve (letto nei sorgenti di Android 17; non visto su un telefono)

- Una chiamata al provider fa partire il processo di Plancia anche se non è mai stata aperta. Finché myGlass, che è sullo
  schermo, ha la chiamata aperta, Plancia può usare la rete; pochi secondi dopo no, e viene congelata. Quindi: **tutto dentro
  la chiamata** (`runBlocking` con un tempo massimo, sul thread della chiamata), niente lavori lasciati a dopo, una connessione
  per richiesta.
- `onCreate` del provider gira all'avvio del processo: vuoto.
- Una risposta in un `Bundle` non può passare 1 MB: l'elenco va nel cursore.
- Nel log: quante cose, quale esito, quale pacchetto ha chiamato. **Mai un nome, una stanza, un id, un indirizzo, il token.**

## Il workflow (`.github/workflows/build.yml`)

myGlass si fiderà di tutto quello che è firmato con la chiave di Plancia. Oggi quella chiave viene scritta nella cartella di
lavoro a ogni push su ogni ramo, prima che girino Gradle e quattro azioni di terzi fissate per etichetta, in un job che può
scrivere nel repository (r. 9-10, 17, 45-54, 57, 63, 89). Cambia questo, e niente altro:

1. **I test in un job a parte**, `test`: senza segreti, con `permissions: contents: read`, che fa girare
   `:app:testDebugUnitTest`. Nello stesso job: **rosso se nei file della porta compare `BuildConfig`**.
2. Il job `build` ha `needs: test`: coi test rossi non esce nessuna Release.
3. **Il passo "Prepara la chiave di firma" solo per un push su `main`**: sugli altri rami si compila con la chiave di debug, e
   lì non si pubblica niente.
4. **Le azioni fissate allo SHA del commit**, con la versione in un commento. Lo SHA di un'etichetta si legge con
   `git ls-remote https://github.com/<owner>/<repo>`.
5. Su `main`, prima di "Pubblica la release": un passo che stampa lo SHA-256 del certificato dell'APK
   (`apksigner verify --print-certs`: è pubblico) e **si ferma** se non è
   `18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836`, quello che myGlass ha nella sua lista.

Il coordinatore rilegge ogni riga cambiata di `build.yml` prima di unire. Non spostare la firma in un altro job: sarebbe
giusto, ma è un altro compito; proponilo nel resoconto.

## README

Dice che il token "va solo alle pagine del tuo Home Assistant" (r. 58 e 131): resta vero, e va detto anche della porta. Un
paragrafo nuovo: cosa riceve myGlass (nomi, stanze, stati), cosa può fare, cosa no, i tre interruttori, che è spenta finché
non la si accende, che risponde solo a myGlass con quella firma, cosa vuol dire l'indirizzo `http`.

## Prove

- I test delle regole verdi nella corsa (se JUnit è approvato).
- **Nessuna prova automatica parla con un Home Assistant vero**: non c'è un emulatore né un Home Assistant di prova. Dillo
  chiaro nel resoconto, voce per voce. La prima prova vera è a casa dell'utente, con una luce, dopo che Plancia e myGlass sono
  pubblicate: per questo sotto gli interruttori c'è l'esito dell'ultima lettura e dell'ultimo comando.
- La Preview di myGlass, più avanti, installerà la Plancia pubblicata accanto a una myGlass con la firma sbagliata: la porta
  deve rifiutarla, e rifiutare `adb shell content call`.

## Consegna

Ramo e commit; cosa è cambiato, file per file in una riga; le corse di Actions coi loro numeri ed esiti; ogni riga cambiata di
`build.yml`; se i test girano; cosa non è stato provato; cosa hai visto di rischioso fuori dal compito (solo file e riga); cosa
deve fare l'utente (aggiornare Plancia, accendere gli interruttori); cosa va provato sul suo telefono con la myGlass
pubblicata: a casa e fuori casa, una luce, una tapparella, una cosa non disponibile, il token sbagliato, l'interruttore
spento, e col secondo interruttore una presa e una scena.

## Da fare in Plancia prima di pubblicare la porta

**Fatto il 26 dicembre 2026**, sul ramo `claude/brave-tesla-taavr9` di Plancia (7869956, sopra `cb0af54`), un commit per punto, ognuno
col suo test: «Compila Plancia» verde (51947670913), e i 146 test della porta verdi su un banco nella scratchpad (JUnit in Plancia non
è approvato: lì non girano). Per il punto 5 letti i sorgenti del core 2026.12.3: una scena o un pulsante mai usati sono davvero
`unknown`. Non provato con un Home Assistant vero. Si pubblica unendo quel ramo nel `main` di Plancia, insieme alla 0.6.0 di myGlass:
il link all'utente è `https://github.com/SirioNero/Home-Assistant-on-Gearslip/compare/main...claude/brave-tesla-taavr9`. Sotto, com'era
prima.


Letto il 26 dicembre 2026 sul ramo `feature/myglass-door` a `cb0af54` (solo letto, niente toccato). Il patto ha già le righe
nuove (`docs/SOURCES.md`: "States", `refresh`), e myGlass le segue, coi test: con `ready` e `count` 0 chiede `refresh` una
volta; mostra `value` anche accanto a uno `state` («Aperta · Non si comanda da qui»); conosce `paused` anche per
l'aspirapolvere, i codici dell'allarme e quelli di una serratura in movimento, inceppata o aperta. Quello che resta è in
Plancia, quasi tutto in `door/Table.kt` (`nowOf`, r. 217-235), e cambia la riga **Stati** delle regole qui sopra. Una prova per
ognuno in `TableTest.kt`.

1. **Serratura** (r. 223). Oggi solo `locked` e `unlocked`: gli altri stati di Home Assistant vanno in `value` come lui li
   scrive, in inglese ("jammed"). Vanno in `state` così come sono: `locking`, `unlocking`, `jammed`, e `open`, `opening` di
   una serratura che apre anche la porta. myGlass li scrive per una serratura («Inceppata», «Aperta», «Si sta aprendo»).
2. **Allarme** (r. 227, `Kind.ALARM -> null`). Oggi lo stato di Home Assistant va intero in `value` ("armed_away"). Vanno in
   `state` così come sono `disarmed`, `arming`, `armed_home`, `armed_away`, `armed_night`, `pending`, `disarming`, `triggered`;
   `armed_vacation` e `armed_custom_bypass` diventano `armed`. Mai in `value`.
3. **Aspirapolvere** (r. 225). `paused` c'è già. Manca `error`, che è un codice del patto (fermo, aspetta qualcuno): oggi va
   in `value` come "error".
4. **Lettore** (r. 224), facoltativo: `standby` oggi va in `value` com'è; per chi guarda è spento, `off`.
5. **Scene e pulsanti mai usati** (trovato leggendo, non è tra i punti del patto). In Home Assistant lo stato di una scena è
   l'ora in cui è stata attivata l'ultima volta, e quello di un pulsante l'ora dell'ultima pressione: finché non è mai
   successo è `unknown` (dai sorgenti del core: `BaseScene.state` e `ButtonEntity.state` danno `None` fino ad allora; da
   ricontrollare con una scena appena fatta). Per Plancia `unknown` è `lost` (`Raw.lost`, r. 117, come chiede qui sopra la
   riga «`unavailable` e `unknown`»): una scena nuova in myGlass è «Non disponibile», senza tasto (`offered`, r. 153), e un
   `act` risponde `unavailable` (`Talk.kt`, r. 316) finché qualcuno non la lancia da un'altra parte. Per `scene`, `button` e
   `input_button` `unknown` va trattato come un'ora: il verbo resta, `state` niente; `done` quando l'ora cambia lo dà già
   `ranSince` (r. 207).

Già a posto, niente da cambiare:

- `count` 0: `hello` dà 0 finché non c'è una copia (`House.kt`, r. 156), `refresh` legge (r. 177; al più ogni 20 secondi,
  `Times.apart`, e chi chiede durante una lettura ne aspetta l'esito), e la scheda di Plancia legge da sé quando la porta si
  accende (`DoorCard.kt`, r. 37-40): dopo il `refresh` di myGlass il secondo `hello` ha il conto e lo `stamp`.
- `value` accanto a uno `state`: Plancia lo manda già, «non si comanda da qui» per le cose che lì non hanno il tasto
  (`Listing.kt`, r. 100), e adesso myGlass lo mostra. Nelle nove lingue sta nei 24 segni di `value`.
