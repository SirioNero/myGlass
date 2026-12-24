# Stato del lavoro — per il coordinatore che riprende

Scritto il 24 dicembre 2026 dal secondo coordinatore della 0.4.0. `main` è la 0.3.0 pubblicata più le cartelle.
Aggiornare o cancellare questo file quando non è più vero.

## Da dove si riparte

L'utente il 24 dicembre ha detto di lavorare "in ultracode": più agenti insieme (strumento Workflow), col lavoro riletto da
un revisore indipendente prima di entrare in `main`. A ogni agente si danno `.claude/compiti/comune.md` e il suo compito; le
righe di attribuzione dei commit sono quelle della sessione del coordinatore.

1. **Cartelle**: in `main` (unite il 24 dicembre da `feature/folders`, f749654). Preview della release: Android 15 tutti i
   gruppi `ok`, Android 17 il gruppo `folders` `ok`, nessun crash. Quello che resta della revisione è nel compito `resize.md`.
2. **Prima ondata, quattro rami insieme**, ognuno costruito, riletto e corretto (vedi "In corso"):
   - `feature/home-shape`: forma della Home a scelta, `.claude/compiti/home-shape.md`;
   - `feature/pins`: scorciatoie, siti e web app sulla Home, `.claude/compiti/pins.md`;
   - `feature/clean-look`: l'aspetto pulito, **parte 1** (vetro, temi, controlli), `.claude/compiti/look.md`. I fogli
     prima/dopo vanno mandati all'utente (SendUserFile), che decide;
   - `perf/memory`: la memoria (582 MB di immagini sul telefono dell'utente), `.claude/compiti/memory.md`.
   Poi il coordinatore rilegge i diff e unisce uno alla volta; chi viene dopo unisce `main` nel suo ramo e rifà Build e il
   suo gruppo di controlli. Alla fine una Preview intera su `main`.
3. **Seconda ondata**, quando la prima è in `main`:
   - `feature/resize`: misura dei widget col dito, e il resto della revisione delle cartelle, `.claude/compiti/resize.md`;
   - `feature/clean-look` **parte 2** (icone, Home, pagine);
   - `feature/focus`: la ricerca "in modalità focus", come in myLab; il compito lo sta scrivendo un Workflow
     (`.claude/compiti/focus.md`). È un ramo suo perché tocca i movimenti della Home, e va riletto come quelli;
   - la ricerca dentro le altre app: il progetto c'è (sotto, "Ricerca dentro le app: il progetto"). In myGlass sono
     cinque compiti in fila, in `.claude/compiti/search-apps.md`, e cominciano dopo il focus; fuori da myGlass ci sono
     Plancia e Xonos, che non aspettano niente.
4. **La versione**: `versionName`, README (righe 78 e 145 dicono ancora che le cartelle mancano), elenco di F-Droid rifatto
   (workflow **F-Droid list**), prova della Release a mano, link per l'utente (vedi "Rilasci"). L'utente aveva chiesto la
   0.4.0 dopo cartelle, forma della Home e scorciatoie: si può pubblicare dopo la prima ondata, senza aspettare la seconda.

## In corso

- **Estetica di tutta l'app** (chiesto dall'utente il 24 dicembre: "attiva anche un subagente che guarda l'estetica di
  tutta l'app"): c'è un ruolo nuovo, `.claude/agents/estetica.md`, e un Workflow lanciato il 24 dicembre che guarda ogni
  schermata in ogni tema (foto di debug di `main` sul ramo `design/audit`, risultati su `ci/preview-design-audit`) con
  cinque lenti, e ne fa un sistema e una lista: il risultato va salvato in `.claude/compiti/estetica.md`, e dato a chi fa
  l'aspetto (parte 2, e una ripassata della parte 1) e a ogni ramo che cambia quello che si vede.

- **Il focus della ricerca**: Workflow lanciato il 24 dicembre verso le 11:50 UTC (tre progettisti, un giudice, due
  critici). Quello che fa myLab è scritto, per chi progetta, nella scratchpad della sessione
  (`search-design/mylab-focus.md`); se la sessione è finita, è riassunto sopra, in "Cosa ha deciso l'utente".

- **Il vetro nuovo** (`feature/clean-look`, parte 1): consegnato il 24 dicembre al commit 9e48b8c, Build verde, Preview di
  debug verde, release 62 ok sul ramo gemello `feature/clean-look-try` (dopo aver rilanciato `search`: `search-top` cade
  una volta su tre per una divisione per zero nello script, da correggere). Fogli prima/dopo mandati all'utente (Home
  chiara e scura, Aspetto, Misure): si aspetta cosa ne dice. Lo sta rileggendo un Workflow (cinque revisori, ognuno con
  uno scettico); poi una seconda passata dello sviluppatore con quello che trovano loro e con le voci `look-1` della
  lista dell'estetica, Build, Preview, e si unisce. Da chiedere all'utente: se l'orologio nuovo (la data sopra, nel
  colore del tema) deve prendere da solo il posto di quello vecchio a chi ha già la Home (oggi no: il riquadro tiene
  una copia del widget). Rami d'appoggio rimasti su origin: `feature/clean-look-try`, `feature/clean-look-before`,
  `design/audit`.

- Prima ondata: lanciata il 24 dicembre verso le 09:50 UTC con lo strumento Workflow (quattro sviluppatori, poi revisore e
  correzioni per `home-shape`, `pins` e `memory`). Se la sessione è finita prima del resoconto: guardare i quattro rami su
  origin, le loro Build e le loro Preview (`ci/preview-<ramo>`), e ripartire da lì.

## Cosa ha deciso l'utente

- Priorità: fluidità e movimenti, poi più scelte. "Deve essere qualcosa di super migliorativo al livello di prestazioni e design".
- Gesto verso il basso sulla Home: resta la ricerca. Niente `EXPAND_STATUS_BAR`, non richiederlo.
- Sì ai due permessi facoltativi (file e contatti), spenti finché non li accende. Nessun altro permesso senza chiedere, mai
  `INTERNET`, mai chiavi nel repository o in chat.
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono. All'inizio: pochi token, un agente alla
  volta. Poi, lo stesso giorno: "lavora pure in ultracode per potenziare il lavoro e farlo il meglio possibile".
- La 0.3.0 l'ha installata: "è più fluida". Il 24 dicembre ha aggiunto:
  - "L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile e adesso siamo al livello estetico dei primi
    iPhone, sa da vecchio" (`look.md`).
  - "Anche i widget devono essere regolabili selezionando gli angoli o i lati e trascinando la loro dimensione, non
    regolando dei numeri" (`resize.md`).
  - "myGlass deve avere una perfetta integrazione con app tipo Plancia (nello stesso account GitHub), Home Assistant, app
    musicali, in modo che se cerco qualcosa la trova, trova la musica, file, contatti. È possibile anche messaggi?"
    (ricerca dentro le app, sotto).
  - "Quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con la ricerca di Mylab)". myLab
    ("Crest") è un'altra sua applicazione, pagine web del suo lavoro: repository privato `mrcriticita-source/myLab`
    (la sessione lo può leggere; **sola lettura, niente da copiare, dentro ci sono regole e dati del suo lavoro**). Lì la
    barra di ricerca a riposo è una pillola piccola; toccata si allarga e va in mezzo, in alto, il resto della pagina va
    sotto un velo scuro e sfocato, il cursore è già nel campo, sotto ci sono poche proposte e poi i risultati in un
    riquadro solo; si chiude con la X, con Esc o toccando il velo, e la barra torna nella pillola (220 ms ad aprire, 200
    a chiudere). In myGlass: il tasto "Cerca" è la pillola.
  - Viste le foto prima/dopo del vetro nuovo (Home chiara e scura, Aspetto, Misure): **"Ci sono troppi vetri anche dove
    non servono"**. Il vetro va tenuto dove serve e tolto dove non serve: la regola, la mappa schermata per schermata e
    cosa prende il posto di un vetro tolto li sta scrivendo un Workflow (tre direttori artistici, un giudice, due
    scettici); ne esce il capitolo "Dove sta il vetro" di `.claude/compiti/estetica.md`. Vale per ogni lavoro
    sull'aspetto da qui in poi: mai una pagina fatta di schede di vetro una sotto l'altra.
  - "Le scorciatoie dal browser non si vedono": con la 0.3.0 "Aggiungi a schermata Home" di un browser non mette niente
    sulla Home. È il compito `pins.md` (`feature/pins`), in corso: va controllato che un sito aggiunto da un browser
    arrivi davvero sulla Home, e detto all'utente quando c'è.
  - Ha mandato la pagina Misure del suo telefono (0.3.0, Android 17, 120 Hz, tema Chiaro): 609 fotogrammi in 10 secondi, 9
    in ritardo, di solito 9,3 ms, il più lento 40 ms, 0 Home rifatte, 806 vetri, 0 shader; **memoria 879 MB, 582 di
    immagini** (`memory.md`).

## Ricerca dentro le app: cosa si è visto, cosa si è chiesto

- **Plancia** è `SirioNero/Home-Assistant-on-Gearslip` (pacchetto `it.plancia.ha`): Home Assistant sullo schermo dell'auto.
  Sul telefono ha solo le impostazioni. Tiene l'indirizzo e il token di Home Assistant, e ha `INTERNET`; myGlass no, e
  non lo avrà. Per trovare luci e scene dalla ricerca Plancia dovrebbe dare l'elenco a myGlass (un `ContentProvider` che
  risponde solo a chi è firmato con la stessa chiave) e fare lei la chiamata: è lavoro nel repository di Plancia.
- **Xonos** è `SirioNero/Music-Assistant-on-Gearslip` (`it.xonos.ma`): ha un `MediaLibraryService` che accetta chiunque e
  sa cercare (`onSearch`). Una Home può cercarci come fa Android Auto, ma la ricerca di un `MediaBrowser` esiste solo
  nella libreria `androidx.media` (o `media3-session`): è una dipendenza nuova. Senza, c'è solo "riproduci quello che ho
  scritto" (`MediaController.playFromSearch`).
- Senza chiedere niente: la musica che è nei file del telefono, per titolo, artista e album (`MediaStore`, col permesso
  dei file che c'è già); le conversazioni che le app di messaggi offrono come scorciatoie (`FLAG_MATCH_DYNAMIC` c'è già,
  `FLAG_MATCH_CACHED` no).
- La regola di oggi: quello che si scrive non esce da myGlass. Passarlo a un'altra app a ogni lettera la rompe: una fonte
  che sta in un'altra app si accende a mano, una per una, e la pagina "Ricerca" lo dice.
- L'app ufficiale di Home Assistant non dà niente da cercare: solo widget, scorciatoie e scorciatoie fissate (`pins.md`).
- **L'utente ha risposto "Sì a tutto" il 24 dicembre**: (a) sì alla libreria `androidx.media` per cercare nelle app di
  musica; (b) sì a lavorare anche nel repository di Plancia (`SirioNero/Home-Assistant-on-Gearslip`); (c) sì al permesso
  degli SMS (`READ_SMS`) e all'accesso alle notifiche (messaggi arrivati di recente, e i pallini sulle icone), tutti e due
  facoltativi e spenti finché non li accende; (d) "modalità focus" vuol dire: tastiera subito aperta, e sullo schermo solo
  il campo e i risultati.
- **Xonos si può cambiare** (l'utente, 24 dicembre: "Ok" a "posso fare una piccola modifica anche a Xonos, perché
  riconosca myGlass?"). Oggi Xonos prende per un'auto qualunque app le chieda la musica: segna un "viaggio in auto" nel
  diario degli ascolti e tiene acceso il suo server. Solo quella modifica: per altro in Xonos, chiedere.
- Dove sono le altre app, per la sessione: Plancia è `SirioNero/Home-Assistant-on-Gearslip` (clone con scrittura in
  `/home/user/home-assistant-on-gearslip`; non ha un CLAUDE.md); Xonos è `SirioNero/MusicAssistantServer-on_Android`
  (prima si chiamava `Music-Assistant-on-Gearslip`; clone con scrittura in `/home/user/musicassistantserver-on_android`;
  ha un CLAUDE.md lungo, con regole sue: chi ci lavora lo legge per primo). myCar (`SirioNero/MyCar`) si legge soltanto.

## Ricerca dentro le app: il progetto

Scritto il 24 dicembre da un Workflow (sei raccoglitori di fatti, un progettista, due critici che hanno trovato 44 buchi,
la versione definitiva). **Niente è stato visto su un telefono.** Dove sta:
- `.claude/compiti/ricerca-progetto.md`: il progetto (cosa vede l'utente, i pezzi, riservatezza, permessi, cosa si rompe,
  tempi, le risposte ai critici).
- `docs/SOURCES.md`: il patto tra myGlass e un'app che le dà risultati (Plancia è la prima). È il cardine: i due lati si
  costruiscono da lì. Non è ancora costruito niente.
- `.claude/compiti/search-apps.md`: myGlass, cinque compiti in fila. Parte 0 `feature/apk-guard` (un guardiano che
  confronta permessi e componenti esportati dell'APK con una lista scritta: si può fare subito, ma tocca `.github`, quindi
  dopo `perf/memory`); parte 1 `feature/search-sources` (le fonti in un punto solo, la musica nei file, le conversazioni,
  un'app finta per le prove) quando in `main` ci sono focus, home-shape e pins; parte 2 `feature/search-house` (Casa);
  parte 3 `feature/search-messages` (SMS e notifiche); parte 4 `feature/search-players` (musica dentro le app: per ultima,
  o mai). Ognuno unito prima del prossimo.
- `.claude/compiti/plancia-door.md`: la porta in Plancia (ramo `feature/myglass-door` nel suo repository).
  **In Plancia ogni push su `main` pubblica subito una Release**: si lavora sul ramo, e si unisce solo dopo la revisione e
  col sì dell'utente; il coordinatore rilegge ogni riga cambiata di `build.yml`.
- `.claude/compiti/xonos-myglass.md`: Xonos riconosce myGlass (ramo `claude/myglass-ricerca` nel suo repository; anche lì
  `main` pubblica, e le sue regole vogliono che all'utente si dia il link per unire).
- `.claude/compiti/dots.md`: i pallini delle notifiche (`feature/dots`), dopo la parte 3.

Cosa cambia rispetto a quello che si credeva: Plancia ha una chiave **sua** (certificato `18ef3fc3…c836`), myGlass e myCar
un'altra (`e477a479…cc31`): ognuna controlla pacchetto e certificato dell'altra nel codice. La Home predefinita legge le
notifiche intere; gli SMS con un codice restano nascosti tre ore. La musica dentro le app non parte mai da sola: le parole
vanno a un'app solo con un tocco su "Cerca … in <app>". La casa vera si prova solo con le due app pubblicate, a casa
dell'utente, con una luce.

La 0.4.0 esce senza niente di questo.

Da chiedere all'utente (nessuna ferma i lavori: si costruisce con le scelte più sicure):
1. JUnit in Plancia (lo strumento che prova da solo le regole di sicurezza; resta fuori dall'app). Finché non dice sì i
   test si scrivono ma non girano nella corsa.
2. Prese, scene, script e pulsanti: oggi "solo con un interruttore in più in Plancia e un secondo tocco di conferma". Gli
   va bene, o li vuole con un tocco solo?
3. In Plancia l'indirizzo di casa è `https` o `http`? Con `http` la casa nella ricerca resta spenta finché non accende un
   interruttore in Plancia che spiega il rischio.
4. Senza fretta: quali app di musica usa oltre a Xonos; e se Xonos deve dare a myGlass l'elenco della musica (modifica più
   grande di quella approvata).

## Da chiedergli, quando capita

- Se si può togliere dalle istruzioni degli agenti la regola dei minuti di Actions contati (il repository è pubblico: gratis).
- Spazio privato (`ACCESS_HIDDEN_PROFILES`); pacchetti di icone; installare gli APK trovati dalla ricerca
  (`REQUEST_INSTALL_PACKAGES`).

## Cose da sapere

- **Rilasci**: il token della sessione non può creare tag, Release, né cancellare rami (403). Si prepara `release/vX.Y.Z`, si
  lancia Release a mano (`actions/workflows/release.yml/dispatches`), poi l'utente pubblica dal link
  `https://github.com/SirioNero/myGlass/releases/new?tag=vX.Y.Z&target=release%2FvX.Y.Z&title=…&body=…` (novità in italiano e
  inglese già dentro). Il workflow allega `myGlass.apk`. Poi `bash .claude/compiti/check-release.sh vX.Y.Z` (certificato
  `e477a479…cc31`, versionCode, permessi) e la Preview `only=published` su `main`.
- `versionCode` = maggiore*10000 + minore*100 + patch. La 0.2.0 non è mai uscita.
- Le unioni in `main` le fa il coordinatore, dopo aver riletto il diff, con Build verde.
- La Preview ferma la corsa precedente dello stesso ramo; per due insieme servono due rami (`<ramo>-try`). Android 17:
  `-f 'inputs[api]=37.0'`.
- Un controllo della Preview che trascina deve lasciare il dito dove la regola guarda: dalla revisione delle cartelle è il
  dito, non il centro dell'app, a dire se un'app è fuori dal pannello (`folder-out` lasciava il dito 10 pixel dentro).
- Foto affiancate: `python3 .claude/compiti/sheet.py uscita.png larghezza-di-ogni-foto foto…` (serve Pillow).
- Rami già uniti o di prova che solo l'utente può cancellare dalla pagina dei rami (facoltativo): `*-try*`, `chore/colours-*`,
  `chore/preview-groups-*`, `release/v0.2.0`, `feature/folders`, e i rispettivi `ci/preview-…`.

## Difetti e idee in attesa

- Preview: `whole_card()` può passare oltre il punto cercato e `system-colours` resta "not seen" (emulatore, non l'app).
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste, colonne e indice delle lettere nell'elenco; altri widget di myGlass (`assets/widgets` ne ha 9);
  "Disinstalla" trascinando; ordine delle app da scaricare; un widget "in riproduzione" e uno per Home Assistant, nello
  stile di myGlass (passano dalle stesse porte della ricerca dentro le app).
