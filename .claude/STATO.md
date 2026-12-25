# Stato del lavoro — per il coordinatore che riprende

Riscritto il 25 dicembre 2026. Aggiornare quando cambia, e togliere quello che non è più vero: la storia sta in git.

## Da dove si riparte

L'utente lavora "in ultracode": più agenti insieme (strumento Workflow), ogni lavoro riletto da chi non l'ha scritto prima di
entrare in `main`. A ogni agente si danno `.claude/compiti/comune.md` e il suo compito; le righe di attribuzione dei commit
sono quelle della sessione del coordinatore. Il limite d'uso dell'abbonamento è già scattato due volte (24 dicembre) e ha
fermato gli agenti a metà: per questo ognuno spinge spesso e tiene i suoi appunti in un file mentre lavora, e un Workflow si
riprende con `resumeFromRunId`. Se succede ancora, all'utente si dice cosa è fermo e fino a quando.

1. **La 0.4.0** (cartelle, misura della Home, scorciatoie e siti chiesti dalle app): **pubblicata dall'utente il 25 dicembre
   2026 alle 13:28 UTC**, sul commit b715fa1. Vedi "La 0.4.0".
2. **La versione dopo, la 0.5.0**: il vetro solo dove serve, la memoria e il guardiano dell'APK (**in `main` dal 25 dicembre**), i
   widget tirati per gli angoli (**in `main` anche loro**), gli ultimi vetri, icone e segni puliti. `feature/clean-pages` e
   `feature/clean-icons` si uniscono in `main` in quest'ordine, uno alla volta, quando la loro squadra ha finito; intanto
   **`feature/clean-edit`** (`clean-edit.md`, `wf_e965233f-df6`, partito alle 15:41) li ha già tutti insieme, coi conflitti
   risolti, e ci aggiunge la Home in modifica pulita (V9): la 0.5.0 nasce da lì. **La ricerca a fuoco non ci entra** (deciso il 25
   dicembre alle 18:00: ha ancora correzioni da fare): è la 0.6.0, con `feature/search-sources`. Prima di preparare la versione:
   l'elenco di F-Droid (rifatto il 25 alle 15:34: uguale a quello in `main`, niente da copiare), la pagina del progetto (`readme-0.5.md`:
   testo e foto), `docs/releases/v0.5.0.md`, `versionName`, la Release a mano (ora ha anche il guardiano dell'APK, che con la
   0.4.0 già uscita non si può provare finché non si alza la versione). Vedi "In corso".
3. **Poi**, in quest'ordine: la ricerca dentro le altre app (`search-apps.md`: la parte 1 è cominciata), la tappa 2 di `focus`, il
   resto dell'aspetto parte 2 (`estetica.md`: E2, E3, E6, E14, E24), i pallini (`dots.md`).

## La 0.4.0

- **Pubblicata** il 25 dicembre 2026 alle 13:28 UTC (tag `v0.4.0` su b715fa1, corsa della Release 51792413893 verde). L'APK che
  prende Obtainium, controllato: 4680394 byte, SHA-256 `966e9c8f…386f5`, versionCode 400, stesso certificato di sempre
  (`e477a479…cc31`), gli stessi permessi della 0.3.0, niente `INTERNET`, non debuggable.
- Prima: Build 51753685653; Preview intera della release 51753733521, 86 ok; prova della Release a mano 51753736141; Android 17
  51752452054 e 51754742374. Esce col vetro di prima e senza il lavoro sulla memoria.
- Dopo: l'aggiornamento da questa versione a `main` col vetro nuovo è provato (Preview `only=published` 51794203521, 4 ok): ogni
  cosa al suo posto, i widget di serie mai toccati prendono il disegno nuovo, quello fatto a mano resta.
- Da chiedere all'utente: com'è andato «Aggiungi a schermata Home» in Vanadium. Nell'emulatore, con Cromite (Chromium 153), va: un
  sito e una web app, con Android 15 e 17 (`try/real-browser`, 1721190a, `wf_9187b9e6-449`). Il gruppo `browser` parte solo se
  chiamato per nome (scarica 350 MB da altri): si unisce in `main` dopo la 0.5.0, e si lancia prima di ogni Release. Controllato
  anche da uno scettico: niente da correggere in myGlass. Il nome della voce nel menu («Install and create shortcut») si è visto
  solo in Cromite, in inglese: in Vanadium non si sa. Chiedere due volte lo stesso sito fa due icone, come in ogni Home. Con le
  icone di `feature/clean-icons` (`try/browser-0.5`, 51827103195, guardato) l'icona di un sito con una tessera sua arriva ai bordi,
  come una web app: è il controllo che è rimasto indietro. Unendo il gruppo, `as_given` in `preview-release.py` deve sapere che una
  così non è più larga 0,72 su una targa chiara, ma ingrandita finché la sua tessera riempie la forma.
- **La pagina della Release è uscita senza una riga di novità**: il testo del link non è arrivato. Da adesso le novità stanno in
  `docs/releases/vX.Y.Z.md` e il workflow Release le mette sulla pagina se è vuota, dopo l'APK (`feature/release-notes`,
  `wf_2f7fb919-de5`, **in `main`** dal 25 dicembre alle 17:11 UTC; riletto, 147 casi provati contro un GitHub locale; la prima
  volta vera sarà la 0.5.0). La pagina della 0.4.0 è ancora vuota: può riempirla solo l'utente, incollando
  `docs/releases/v0.4.0.md`; nel testo della 0.5.0 c'è una riga che dice cosa aveva portato. Se nella 0.5.0 entra la ricerca a
  fuoco va aggiunta a `docs/releases/v0.5.0.md`: lo fa il coordinatore, alla fine.
- `check-release.sh` vuole androguard: qui è in un ambiente a parte nella scratchpad (`apkvenv`).

## In corso

Tutto con lo strumento Workflow: chi scrive, chi rilegge, chi corregge. I nomi `wf_…` servono a riprenderli.

- **Il vetro solo dove serve** (`feature/clean-look`) **e la memoria** (`perf/memory`): **in `main`** dal 25 dicembre alle 13:40
  UTC (ddea400a), con `feature/look-and-memory`, che ci aggiunge la pagina che si apre intera, la scorciatoia spenta che cambia
  subito e il file scelto che arriva anche se Android ha chiuso myGlass nel frattempo. Riletto dal coordinatore e da un
  revisore; ultime corse su d68d68e3: Android 15 `start memory look` 51789950370, Android 17 `start memory` 51791562989; le
  corse intere sono su bdfad0b6 (51779676583, 104 ok; 51782259254, Android 17, 50 ok; debug 51779695333). I fogli prima e dopo
  sono nella scratchpad, `look2/fogli-finali/`.
  Punti da toccare se l'utente cambia idea: `ground` nei file dei widget, `PageGround` in `ui/Plane.kt` (pagine), `RENEWS` in
  `widget/Stock.kt` (l'orologio nuovo al posto del vecchio nei widget mai modificati: consigliato, l'utente non ha detto di
  no). Da dire nelle note: un tema importato che non diceva rilievo, bordo e ombra prende il foglio sottile, come quelli di
  serie; «Trasparenza» tutta a sinistra copre più di prima.
  Piccola cosa vista e non fatta: se Android chiude myGlass mentre si è in un'altra app, tornando col tasto Home la pagina della
  prima volta si chiude da sola (`away` è falso nella `MainActivity` rifatta: vero in `onCreate` con uno stato salvato).
- **`feature/clean-icons`** (`look-4.md`, `wf_793c62e9-971`, partito alle 13:42): icone a colori, icone di vetro, segni, placca
  delle icone vecchie nel colore del tema. Il direttore artistico ha fissato i numeri. Parte da `feature/clean-pages`. **Scritto e
  provato** (f1133e26, 25 dicembre 17:22): Build 51819436287; release intera con Android 15 51812185851, 113 ok su 113; debug
  intera 51812183581; `look pins-seen folders-seen memory` con Android 17 51817843294, 14 ok. Il codice è riletto dal coordinatore
  riga per riga, senza difetti; adesso lo guardano un revisore e il direttore artistico. A `memory-use` restano meno di 3 MB di
  margine (37,1 su 40): il più viene da `feature/resize`. I due segni della ricerca (voce 27) sono in `focus.md`.
- **`feature/clean-edit`** (`clean-edit.md`, `wf_e965233f-df6`): la Home in modifica pulita, coi due rami qui sotto e `main` già
  dentro. **Scritto e provato** (4fa0921e, 25 dicembre 17:47): Build 51824234952; release con Android 15, dieci gruppi, 66 ok su
  66, 51824247788; debug `library` 51824250319 e `look` 51821681179. Riletto dal coordinatore, che ha guardato anche una
  sessantina di foto: niente da correggere. Poi un revisore e il direttore artistico su tutta l'app, le correzioni, e le corse
  intere: il suo ultimo commit è la 0.5.0.
- **`feature/clean-pages`** (`look-3.md`, `wf_aa1b957a-d68`, partito alle 11:58): gli ultimi vetri di troppo. Con un tema chiaro
  sopra una foto scura, che è il telefono dell'utente, dock e «Cerca» erano fogli quasi bianchi: prendono la tinta della Home.
  Poi miniature dei temi, pagina Widget, editor, vetri dentro i vetri, il piano quasi nero delle pagine scure. **Scritto e
  provato** (1a788c3a, poi `main` unito in 20a0fa66): release intera 51816046784, debug `look` 51816049221, `look` e altri con
  Android 17 51819034348. Riletto dal coordinatore riga per riga, senza difetti. I due revisori hanno finito (18:19 UTC), niente
  che blocchi; correzioni in corso: cosa entra nella 0.5.0 e cosa dopo è in fondo a `look-3.md`.
- **`feature/resize`** (`resize.md`, `wf_fd3a5a7f-0ff`): **finito, in `main`** dal 25 dicembre (2eff9e5f alle 16:00 UTC, e le due
  ultime correzioni, 34aac8d4, alle 17:11). La misura di un widget, di myGlass o di un'altra app, si cambia tirando angoli e
  lati. Riletto da quattro, da uno scettico e riga per riga dal coordinatore; ultime corse su 34aac8d4: release intera con
  Android 15 51814357010, 113 ok su 113; `resize resize-seen guests` con Android 17 51817399044, 17 ok; debug intera 51814359344.
  Lasciate a chi fa la Home in modifica (V9): l'arco in un colore neutro, e 11 dp tra l'ultima riga e la barra invece di 7. Il
  filo della cornice sopra una foto è bianco o scuro dove l'accento si perde (`accentLines`): diverso da E36, da far vedere al
  direttore artistico. Solo su un telefono si vedono: il widget che segue il dito a 120 Hz, la molla, il colpetto a ogni cella,
  TalkBack.
- **`feature/focus`** (`focus.md`, `wf_e90e7a82-65a`, partito alle 12:10): solo la tappa 1, da `feature/look-and-memory`. La
  tappa 2 (il tasto che diventa il campo) è un altro giro, dopo. Alle 17:10 la prima stesura c'è (b4bd8573), due revisori su
  tre hanno risposto, niente che blocchi; poi lo scettico e le correzioni (cosa devono fare in più: `focus.md`, "Per chi corregge
  la tappa 1"). **Non è ancora finita.**
- **La memoria**, in `main`: riletta, 98 controlli su 98 con Android 15, i gruppi della memoria e delle scorciatoie anche con
  la 17, le foto di debug uguali a quelle di prima. **I 582 MB di immagini visti sul telefono dell'utente non sono né spiegati
  né riprodotti nell'emulatore**: lo dirà solo una foto della pagina Misure fatta sul telefono con la versione nuova, che ora
  dice dove vanno (sfondo, icone, foto, il resto). Se al ritorno sulla Home le icone tardano si vede solo su un telefono.
- **Xonos** (`xonos-myglass.md`, ramo `claude/myglass-ricerca`, d3ae203): finito, riletto anche dal coordinatore. Non serve a
  niente finché myGlass non cerca nelle app di musica: si unisce allora, alzando prima la sua versione (la 0.1.59 è già uscita:
  senza, la corsa su `main` è rossa). All'utente si dà il link `compare/main...claude/myglass-ricerca`. Da chiedergli allora:
  se chiude Xonos o myCar e sale in auto molto più tardi, il menu aspetta che il server si fermi e riparta; succede già oggi,
  si corregge con una riga, ma tocca anche i casi senza myGlass.
- **Plancia** (`plancia-door.md`, ramo `feature/myglass-door`, cb0af54 del 25 dicembre alle 12:56): **finito e corretto**, corsa
  35 (51788461668) verde, niente pubblicato. Riletti dal coordinatore: ogni riga di `build.yml` (un lavoro `test` senza segreti
  davanti a `build`, la chiave solo per un push su `main`, il certificato controllato prima di pubblicare, azioni fissate allo
  SHA), il provider, chi può chiamare, dove va il token. I tre difetti che bloccavano sono chiusi: nomi in russo e greco in
  lettere latine, nomi composti, gruppi e scene con un garage dentro.
  **Si unisce insieme alla versione di myGlass che lo usa** (parte 2 di `search-apps.md`), non prima: un push sul suo `main`
  pubblica subito, e senza l'altra metà i suoi interruttori non servono a niente. Allora si chiede all'utente il sì, e JUnit
  (139 prove già scritte, che senza non girano su GitHub).
  Da dire all'utente allora: una luce chiamata solo «Cancello» o «Garage» si comanda (di solito è una lampada); se è il relè che
  apre, va chiamata «Relè cancello». Uno script o un pulsante dal nome qualunque che apre il cancello si comanda col secondo
  interruttore. Cose di Plancia viste e non toccate: il backup di Android porta con sé il token; il token va a chi risponde a
  quell'indirizzo anche in `http`; l'APK consigliato è quello di debug.
- **Il guardiano dell'APK** (`feature/apk-guard`, `search-apps.md` parte 0): **in `main`** dal 25 dicembre alle 15:31 UTC
  (a90d491). `.github/apk_guard.txt` ha permessi, componenti aperti, componenti chiusi con un permesso (notifiche, schermo,
  VPN), `sharedUserId` e `<queries>`; `.github/apk_guard.py` lo confronta con l'APK in ogni Preview della release e in ogni
  Release. Riletto dal coordinatore, verde sugli APK della 0.3.0 e della 0.4.0, rosso su cinque cose in più e due in meno.
- **`feature/search-sources`** (`search-apps.md` parte 1, `wf_3ee3c7af-e6d`, partito alle 15:33 da `feature/focus`): le fonti in
  un punto solo, la musica tra i file, le conversazioni, l'app finta `tools/friend`. Si unisce dopo la 0.5.0. Riletta dal
  coordinatore (47252510), senza difetti. Contiene la prima stesura di `focus`: le correzioni di quello vanno riportate qui.
- **L'aggiornamento dalla 0.4.0** (`wf_d113ad32-af7`): `feature/from-0.4.0` (85df10d3: file scritti dal codice della 0.4.0, riletti
  dai test; dopo ogni Release si rifanno con `.claude/compiti/saved.sh`) e `feature/from-0.4.0-photo` (80395510: il gruppo
  `published-photo`, Chiaro sopra una foto scura; 7 ok su 7 con Android 15, 51826958222, e con la 17, 51826960459). Solo prove:
  nessuna riga dell'app. Si uniscono in `main` dopo `feature/clean-edit`. Il direttore artistico, guardando prima e dopo: niente che
  blocchi; due numeri da correggere nell'app sono in `clean-edit.md`, il blu che diventa bianco è in `look-5.md`. Il revisore ha
  rifatto i conti: niente si perde, e il controllo dei fogli chiari con la 0.4.0 cade davvero. Quello che ha trovato nei test e
  nello script (R1, R3, R4) si corregge in `feature/from-0.4.0`; le novità (R2) sono già corrette in `main`.
- **La pagina del progetto** (`docs/readme-0.5`, `readme-0.5.md`, `wf_88def09e-4cb`): testo riletto, dieci foto nella disposizione
  del direttore artistico. Alla fine, quando si unisce: `git revert 22104592` (parla della ricerca a fuoco; con la 0.6.0 si toglie
  il revert) e le foto rifatte dalle ultime corse intere con `.claude/compiti/readme-photos.py`, che dice come. La foto dei widget
  sempre uguale vuole una riga in `.github/preview.sh` (`try/readme-photos`, 5d18c44b).
- **App vere di F-Droid** (`try/real-apps` e `-17`, `wf_6e61347a-c53`, partito alle 17:47): icone, menu e widget di app che la gente
  usa, nell'emulatore. Dice cosa va corretto prima della 0.5.0 e cosa dopo.

## Cosa ha deciso l'utente

- **Il vetro mette in rilievo qualcosa, dove serve; non è la cornice di ogni riquadro**: «I vetri servono per mettere in
  rilievo qualcosa, dove serve.. no che ogni riquadro deve avere un vetro» (25 dicembre), dopo «Ci sono troppi vetri anche dove
  non servono». Pagine senza schede di vetro; sulla Home nessun widget ha il vetro per abitudine. Vale per ogni schermata nuova.
- Priorità: fluidità e movimenti, poi più scelte. "Deve essere qualcosa di super migliorativo al livello di prestazioni e design".
- Gesto verso il basso sulla Home: resta la ricerca. Niente `EXPAND_STATUS_BAR`, non richiederlo.
- Permessi: sì a file e contatti (0.3.0), sì a SMS e accesso alle notifiche (24 dicembre), tutti facoltativi e spenti finché non
  li accende. Nessun altro senza chiedere, mai `INTERNET`, mai chiavi nel repository o in chat.
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono. "Lavora pure in ultracode per potenziare il
  lavoro e farlo il meglio possibile".
- La 0.3.0 l'ha installata: "è più fluida". Il 24 dicembre ha aggiunto:
  - "L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile e adesso siamo al livello estetico dei primi
    iPhone, sa da vecchio" (`look.md`, `estetica.md`), e "Attiva anche un subagente che guarda l'estetica di tutta l'app"
    (`.claude/agents/estetica.md`).
  - "Anche i widget devono essere regolabili selezionando gli angoli o i lati e trascinando la loro dimensione, non
    regolando dei numeri" (`resize.md`).
  - "myGlass deve avere una perfetta integrazione con app tipo Plancia (nello stesso account GitHub), Home Assistant, app
    musicali, in modo che se cerco qualcosa la trova, trova la musica, file, contatti. È possibile anche messaggi?"
    (ricerca dentro le app, sotto).
  - "Quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con la ricerca di Mylab)": tastiera
    subito aperta, e sullo schermo solo il campo e i risultati. myLab è un'altra sua applicazione, privata: come si comporta
    lì la ricerca è in `focus-mylab.md`. **Di quell'applicazione in questo repository, che è pubblico, non si scrive altro: né
    dove sta, né di cosa si occupa.**
  - "Le scorciatoie dal browser non si vedono": è nella 0.4.0.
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

- Focus (nessuna blocca; tra parentesi quello che si fa se non risponde): tornando da un risultato aperto, la Home o la
  ricerca com'era (la Home, come oggi); le icone dietro la ricerca nascoste o intraviste sfocate (nascoste); il campo in cima
  all'elenco delle app com'è oggi o a fuoco anche lì (com'è oggi).
- Le password di riserva della firma di Plancia sono scritte nel suo file di build, che è pubblico: gliel'ho detto, solo lui le
  può cambiare. Non si ricopiano da nessuna parte.
- Se si può togliere dalle istruzioni degli agenti la regola dei minuti di Actions contati (il repository è pubblico: gratis).
- Spazio privato (`ACCESS_HIDDEN_PROFILES`); pacchetti di icone; installare gli APK trovati dalla ricerca
  (`REQUEST_INSTALL_PACKAGES`).

## Cose da sapere

- **Rilasci**: il token della sessione non può creare tag, Release, né cancellare rami (403). Si prepara `release/vX.Y.Z`, si
  lancia Release a mano (`actions/workflows/release.yml/dispatches`), poi l'utente pubblica dal link
  `https://github.com/SirioNero/myGlass/releases/new?tag=vX.Y.Z&target=release%2FvX.Y.Z&title=…`, senza il testo
  (`&body=…`): la pagina nasce vuota, e dopo `myGlass.apk` il workflow ci mette le novità da `docs/releases/vX.Y.Z.md`. Un testo
  arrivato tagliato gli sembrerebbe dell'utente, e resterebbe così. Poi `bash .claude/compiti/check-release.sh vX.Y.Z` (quanto è
  lungo il testo della pagina, certificato `e477a479…cc31`, versionCode, permessi) e la Preview `only=published` su `main`.
- `versionCode` = maggiore*10000 + minore*100 + patch. La 0.2.0 non è mai uscita.
- Le unioni in `main` le fa il coordinatore, dopo aver riletto il diff, con Build verde.
- La Preview ferma la corsa precedente dello stesso ramo; per due insieme servono due rami (`<ramo>-try`). Android 17:
  `-f 'inputs[api]=37.0'`.
- Un controllo della Preview che trascina deve lasciare il dito dove la regola guarda: dalla revisione delle cartelle è il
  dito, non il centro dell'app, a dire se un'app è fuori dal pannello (`folder-out` lasciava il dito 10 pixel dentro).
- Foto affiancate: `python3 .claude/compiti/sheet.py uscita.png larghezza-di-ogni-foto foto…` (serve Pillow).
- Rami già uniti o di prova che solo l'utente può cancellare dalla pagina dei rami (facoltativo): `*-try*`, `chore/colours-*`,
  `chore/preview-groups-*`, `release/v0.2.0`, `feature/folders`, `feature/home-shape`, `feature/pins`, `fix/search-top`,
  `fix/before-0.4.0`, `fix/late-row`, `docs/readme-0.4`, `perf/memory`, `feature/clean-look-before`, `feature/clean-look`, `feature/look-and-memory`, `feature/look-and-memory-before` (app rotta apposta: mai in `main`), `design/audit`,
  `feature/apk-guard`, `feature/apk-guard-try`, `feature/resize`, `feature/release-notes`, `feature/clean-icons-turned`,
  `feature/clean-edit-before`, `feature/clean-edit-before-0.4.0`, `try/real-browser`, `try/real-browser-17`, e i rispettivi
  `ci/preview-…`.

## Difetti e idee in attesa

- Preview: `whole_card()` può passare oltre il punto cercato e `system-colours` resta "not seen" (emulatore, non l'app).
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste, colonne e indice delle lettere nell'elenco; altri widget di myGlass (`assets/widgets` ne ha 9);
  "Disinstalla" trascinando; ordine delle app da scaricare; un widget "in riproduzione" e uno per Home Assistant, nello
  stile di myGlass (passano dalle stesse porte della ricerca dentro le app).
