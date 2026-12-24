# Stato del lavoro — per il coordinatore che riprende

Scritto il 24 dicembre 2026, quando `main` era la 0.3.0 pubblicata (739ec45) e niente di quello che segue era unito in `main`.
Aggiornare o cancellare questo file quando non è più vero.

## Da dove si riparte

1. **Cartelle** (`feature/folders`, af0cd3e, con `main` dentro): finite, e con le correzioni della revisione (sotto). I 420 test
   passano. Prima delle correzioni la Preview della release era a posto (Android 15: 62 su 62; Android 17, gruppi `folders
   folders-seen`: 10 su 10; nessun crash). Sul codice corretto sono partite il 24 dicembre, e l'esito va letto: Build 51552690931,
   Preview 51552714802 (Android 15, tutti i gruppi; risultati su `ci/preview-feature-folders`) e 51552718540 (Android 17, i due
   gruppi delle cartelle; `ci/preview-feature-folders-try`). Se `checks.txt` è tutto `ok` e `crash.txt` è vuoto, si unisce in
   `main`; quello che resta della revisione può venire dopo, nei rami che toccano gli stessi file.
2. **Scorciatoie, siti e web app sulla Home** (`feature/pins`): non cominciato. Compito pronto: `.claude/compiti/pins.md`.
3. **Forma della Home a scelta**, griglia, icone, pagine, blocco (`feature/home-shape`): non cominciato. Compito pronto:
   `.claude/compiti/home-shape.md`.
4. Poi la 0.4.0: `versionName`, README (righe 78 e 145 dicono ancora che le cartelle mancano), elenco di F-Droid rifatto
   (workflow **F-Droid list**), prova della Release a mano, link per l'utente.

2 e 3 possono andare insieme, ma solo dopo che le cartelle sono in `main`. A ogni agente si danno `.claude/compiti/comune.md` e
il suo compito. L'utente ha pochi token: un agente alla volta se possibile, e niente giri doppi.

## Revisione delle cartelle

Fatta da un revisore indipendente su b329cae, con l'app intera sulla JVM (Robolectric, dita simulate). Percorsi in `home/`.

**Corretto** (efcb1b6; il coordinatore ha riletto le correzioni; la Preview non ha ancora detto la sua):
- myGlass cadeva: cartella grande sotto un dito mentre la Home se ne va (`Hands.lift`).
- Doppio tocco su una cartella: il secondo apriva un'app non scelta o la richiudeva (`Whole` in `OpenFolder.kt`).
- Un tocco che Android si riprende valeva come lasciare, e nascevano cartelle non volute (`tileGestures`).
- Lastra ingrandita per sempre se un secondo dito prende un'altra app (`Hands.lift`).
- App dell'ultima riga, vista a metà, che usciva dalla cartella appena mossa; menu che restava aperto dopo lo schermo spento;
  Indietro a vuoto quando la cartella sparisce sotto la domanda "Rimuovere…?".

**Resta da fare**, in ordine di importanza:
- `Gestures.kt`, `guestGestures`: la stessa correzione di `tileGestures` (`isConsumed` letto prima di `consume()`, poi `giveUp()`).
- `FolderIcon.kt`, `rememberMinis`: una guardia per misure non positive, in più della correzione della caduta.
- `Hands.kt:128` e `:135`: a pagina piena "Rimuovi dalla cartella" e "Separa" mandano le app in un'altra pagina senza andarci né
  dirlo; `addToHome` ci va.
- `OpenFolder.kt`, `Folder.kt:31`: un nome incollato di oltre 40 caratteri è ignorato in silenzio; con un a capo se ne vede una riga.
- `HomeLayout.arranged` e `Hands.shift`: il posto è contato tra le app visibili, ma `folder.apps` può averne di nascoste (profilo
  chiuso): spostando in fondo può finire un posto prima.
- Preview: `folder-moves` non controlla che la cartella si sia aperta mentre misurava, `folder-out` che si chiuda con l'app in
  mano, `folder-themes` di aver rimesso l'app al suo posto. Mancano: doppio tocco, gesto annullato, secondo dito, cartella che
  scorre, app portata fuori da una cartella del dock.

**Solo sospetti**, non verificati: un nome scritto si perde se il processo viene chiuso prima della conferma; nelle lingue da
destra a sinistra la cartella si aprirebbe dal lato opposto.

**Già provato, da non rifare**: regole pure a tappeto (240.000 mosse a caso, `.claude/compiti/FuzzFolders.kt`: niente si perde,
niente si copre, riletto dal file è uguale); un riquadro che esce dallo schermo con un dito sopra viene lasciato, non resta in
aria; file rovinati, copie, disinstallazioni con la cartella aperta, due `MainActivity`, caratteri al 200%, cambio di tema.

## Cosa ha deciso l'utente

- Priorità: fluidità e movimenti, poi più scelte. "Deve essere qualcosa di super migliorativo al livello di prestazioni e design".
- Gesto verso il basso sulla Home: resta la ricerca. Niente `EXPAND_STATUS_BAR`, non richiederlo.
- Sì ai due permessi facoltativi (file e contatti), spenti finché non li accende. Nessun altro permesso senza chiedere, mai
  `INTERNET`.
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono.
- La 0.3.0 l'ha installata: "è più fluida". Non ha ancora detto se i widget delle sue app si vedono e si leggono.

## Da chiedergli, quando capita

- Se si può togliere dalle istruzioni degli agenti la regola dei minuti di Actions contati (il repository è pubblico: gratis).
- Pallini delle notifiche (vogliono l'accesso alle notifiche); Spazio privato (`ACCESS_HIDDEN_PROFILES`); pacchetti di icone;
  installare gli APK trovati dalla ricerca (`REQUEST_INSTALL_PACKAGES`).

## Cose da sapere

- **Rilasci**: il token della sessione non può creare tag, Release, né cancellare rami (403). Si prepara `release/vX.Y.Z`, si
  lancia Release a mano (`actions/workflows/release.yml/dispatches`), poi l'utente pubblica dal link
  `https://github.com/SirioNero/myGlass/releases/new?tag=vX.Y.Z&target=release%2FvX.Y.Z&title=…&body=…` (novità in italiano e
  inglese già dentro). Il workflow allega `myGlass.apk`. Poi `bash .claude/compiti/check-release.sh vX.Y.Z` (certificato
  `e477a479…cc31`, versionCode, permessi) e la Preview `only=published` su `main`.
- `versionCode` = maggiore*10000 + minore*100 + patch. La 0.2.0 non è mai uscita.
- Le unioni in `main` le fa il coordinatore, dopo aver riletto il diff, con Build verde.
- La Preview ferma la corsa precedente dello stesso ramo; per due insieme servono due rami.
- Foto affiancate: `python3 .claude/compiti/sheet.py uscita.png larghezza foto…` (serve Pillow).
- Rami già uniti o di prova che solo l'utente può cancellare dalla pagina dei rami (facoltativo): `*-try*`, `chore/colours-*`,
  `chore/preview-groups-*`, `release/v0.2.0`, e i rispettivi `ci/preview-…`.

## Difetti e idee in attesa

- Preview: `whole_card()` può passare oltre il punto cercato e `system-colours` resta "not seen" (emulatore, non l'app).
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste, colonne e indice delle lettere nell'elenco; altri widget di myGlass (`assets/widgets` ne ha 9);
  "Disinstalla" trascinando; ordine delle app da scaricare.
