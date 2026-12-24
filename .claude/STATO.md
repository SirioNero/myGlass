# Stato del lavoro — per il coordinatore che riprende

Scritto il 24 dicembre 2026, quando `main` era la 0.3.0 pubblicata (739ec45) e niente di quello che segue era unito.
Aggiornare o cancellare questo file quando non è più vero.

## Da dove si riparte

1. **Cartelle** (`feature/folders`, b329cae): finite. Build verde; Preview della release 62 su 62 con Android 15, gruppi
   `folders folders-seen` 10 su 10 con Android 17, nessun crash. Il coordinatore ha riletto tutto il diff e guardato le foto.
   Manca: correggere quello che dice la revisione (sotto), rifare Build e Preview, unire in `main`.
2. **Scorciatoie, siti e web app sulla Home** (`feature/pins`): non cominciato. Compito pronto: `.claude/compiti/pins.md`.
3. **Forma della Home a scelta**, griglia, icone, pagine, blocco (`feature/home-shape`): non cominciato. Compito pronto:
   `.claude/compiti/home-shape.md`.
4. Poi la 0.4.0: `versionName`, README (righe 78 e 145 dicono ancora che le cartelle mancano), elenco di F-Droid rifatto
   (workflow **F-Droid list**), prova della Release a mano, link per l'utente.

2 e 3 possono andare insieme, ma solo dopo che le cartelle sono in `main`. A ogni agente si danno `.claude/compiti/comune.md` e
il suo compito. L'utente ha pochi token: un agente alla volta se possibile, e niente giri doppi.

## Revisione delle cartelle

Verificato dal coordinatore: regole pure provate a tappeto (240.000 mosse a caso, `.claude/compiti/FuzzFolders.kt`: niente si
perde, niente si copre, riletto dal file è uguale); un riquadro che esce dallo schermo con un dito sopra viene lasciato, non resta
in aria. Da valutare, piccoli:
- Doppio tocco veloce su una cartella chiusa: il secondo tocco può richiuderla o aprire un'app, perché mentre si apre i tocchi
  sono già del pannello, coi riquadri al posto finale (`OpenFolder.kt`, `Outside` e `Inside`). Basta non ascoltare un secondo
  tocco nello stesso punto entro il tempo di un doppio tocco.
- `HomeLayout.arranged` e `Hands.shift`: il posto è contato tra le app visibili, ma `folder.apps` può averne di nascoste (profilo
  chiuso): spostando in fondo può finire un posto prima.

Del revisore indipendente (`revisione`, su b329cae): il suo elenco va scritto qui; se manca, si rifà una revisione breve.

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
- Cartella che sparisce con la domanda "Rimuovere…?" aperta: un Indietro va a vuoto.
- Idee: app nascoste, colonne e indice delle lettere nell'elenco; altri widget di myGlass (`assets/widgets` ne ha 9);
  "Disinstalla" trascinando; ordine delle app da scaricare.
