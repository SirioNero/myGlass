# Stato del lavoro — per il coordinatore che riprende

Scritto il 24 dicembre 2026 dal secondo coordinatore della 0.4.0. `main` è la 0.3.0 pubblicata più le cartelle.
Aggiornare o cancellare questo file quando non è più vero.

## Da dove si riparte

L'utente il 24 dicembre ha detto di lavorare "in ultracode": più agenti insieme (strumento Workflow), col lavoro riletto da
un revisore indipendente prima di entrare in `main`. A ogni agente si danno `.claude/compiti/comune.md` e il suo compito; le
righe di attribuzione dei commit sono quelle della sessione del coordinatore.

**Il 24 dicembre, nel primo pomeriggio, tutti gli agenti si sono fermati insieme** ("You've hit your weekly limit · resets
Dec 27, 3pm (UTC)": il limite settimanale dell'abbonamento dell'utente). Verso le 13:30 UTC rispondevano di nuovo. Quello che
avevano fatto era sui rami, o è stato salvato in `.claude/compiti/`; perso solo il progetto "meno vetri" (tre agenti a metà).
Se succede ancora: i rami restano, un Workflow si riprende con `resumeFromRunId`, e all'utente si dice che il lavoro è fermo
e fino a quando. Per questo ogni agente deve fare push spesso e scrivere i suoi appunti in un file mentre lavora.

1. **Cartelle**: in `main` (unite il 24 dicembre da `feature/folders`, f749654). Preview della release: Android 15 tutti i
   gruppi `ok`, Android 17 il gruppo `folders` `ok`, nessun crash. Quello che resta della revisione è nel compito `resize.md`.
2. **Prima ondata**, quattro rami. A che punto è ognuno (24 dicembre, 13:30 UTC):
   - `feature/home-shape` (56e20fd), forma della Home a scelta, `.claude/compiti/home-shape.md`: costruito. Build verde;
     Preview della release coi suoi gruppi più `published` e `look`: 16 ok, 0 FAIL, 1 `not seen` (`shape-panes`: tre volte il
     dito dell'emulatore è passato per un dito fermo; va reso stabile). Lo sviluppatore si è fermato prima del resoconto.
     **Manca**: la rilettura di un revisore, le correzioni, la rilettura del diff del coordinatore, l'unione.
   - `feature/pins` (f827044), scorciatoie, siti e web app sulla Home, `.claude/compiti/pins.md`: costruito. Build verde;
     Preview della release intera 72 ok, 0 FAIL; i suoi gruppi anche sul gemello `feature/pins-try`. Nel manifest una sola
     activity nuova, `PinActivity`, non esportata; nessun permesso. **Manca**: come sopra. È la risposta a "le scorciatoie
     dal browser non si vedono": quando è in `main` dirlo all'utente, che lo prova sul telefono con Vanadium (nell'emulatore
     chi chiede è un'app di Android).
   - `perf/memory` (76c21be), la memoria, `.claude/compiti/memory.md`: **a metà**. Build verde; Preview intera 68 ok e 1 FAIL
     (`memory-away`: 26,5 MB sulla scheda grafica con un'altra app davanti, e il massimo che si è dato è 20); sul gemello
     anche `memory-tour` (34,1 contro 34). Va finito, poi riletto.
   - `feature/clean-look` (9e48b8c), l'aspetto pulito, **parte 1**, `.claude/compiti/look.md`: consegnato e riletto (34 voci,
     nessuna che blocca: `.claude/compiti/look-revisione.md`). **Non si unisce così**: l'utente, viste le foto, ha detto "Ci
     sono troppi vetri anche dove non servono". Serve una seconda passata con: le voci confermate della rilettura, la lista
     dell'estetica (`.claude/compiti/estetica.md`, ancora bozza) e la mappa di dove sta il vetro (da fare: capitolo "Dove sta
     il vetro"). Poi foto prima/dopo all'utente, che decide.
   Ordine di unione: `home-shape`, `pins`, poi `memory` e `clean-look` quando sono pronti. Il coordinatore rilegge il diff e
   unisce uno alla volta; chi viene dopo unisce `main` nel suo ramo e rifà Build e il suo gruppo di controlli. Alla fine una
   Preview intera su `main`.
3. **Seconda ondata**, quando la prima è in `main`:
   - `feature/resize`: misura dei widget col dito, e il resto della revisione delle cartelle, `.claude/compiti/resize.md`;
   - `feature/clean-look` **parte 2** (icone, Home, pagine);
   - `feature/focus`: la ricerca "in modalità focus", come in myLab. Tre proposte sono in
     `.claude/compiti/focus-proposte.md`, quello che fa myLab in `focus-mylab.md`; manca chi sceglie e scrive il compito
     (`.claude/compiti/focus.md`). È un ramo suo perché tocca i movimenti della Home, e va riletto come quelli;
   - la ricerca dentro le altre app: il progetto c'è (sotto, "Ricerca dentro le app: il progetto"). In myGlass sono
     cinque compiti in fila, in `.claude/compiti/search-apps.md`, e cominciano dopo il focus; fuori da myGlass ci sono
     Plancia e Xonos, che non aspettano niente (non ancora cominciati).
4. **La versione**: `versionName`, README (righe 78 e 145 dicono ancora che le cartelle mancano), elenco di F-Droid rifatto
   (workflow **F-Droid list**), prova della Release a mano, link per l'utente (vedi "Rilasci"). L'utente aveva chiesto la
   0.4.0 dopo cartelle, forma della Home e scorciatoie: si pubblica quando `home-shape` e `pins` sono in `main`, senza
   aspettare il resto.

## In corso

- **Ripartiti il 24 dicembre verso le 14:30 UTC** (se la sessione finisce prima dei resoconti, si guarda sui rami e in
  `.claude/compiti/`, e gli appunti che ogni agente tiene mentre lavora):
  1. `feature/home-shape` e `feature/pins`: tre revisori ognuno (dati e compito, movimento o sicurezza, quello che si vede),
     uno scettico, poi uno sviluppatore che corregge e rifà Build e Preview (alle 16:30 UTC erano alle correzioni).
     `perf/memory`: prima uno sviluppatore lo finisce, poi due revisori, scettico, correzioni. Poi il coordinatore rilegge
     i diff e unisce: prima home-shape, poi pins, poi la 0.4.0.
  2. Il focus: **il compito è pronto**, `.claude/compiti/focus.md` (24 dicembre, 17:00 UTC). Scelta: lo `Sheet` che c'è
     con un sì/no in più (`focus`), un vetro solo che viaggia dal tasto "Cerca" al campo, un riquadro solo per i
     risultati, "Più usate" sul velo; 31 obiezioni di due critici, tutte chiuse nel testo. Due tappe sullo stesso ramo
     `feature/focus`: prima il focus fermo (si consegna da sola), poi il viaggio del tasto. Parte dopo che home-shape e
     pins sono in `main`; meglio dopo la seconda passata sul vetro (V4 vuole E4). Niente compilato né visto su un
     telefono. Tre domande per l'utente, nessuna blocca: tornando da un risultato aperto, la Home (come oggi) o la
     ricerca com'era; dietro la ricerca le icone nascoste (così parte) o intraviste sfocate; il campo in cima all'elenco
     delle app com'è oggi (così parte) o in focus anche lì.
  3. **Alle 17:30 UTC home-shape e pins hanno finito le correzioni**, tutti e due verdi:
     - `feature/home-shape` a a912996: Build 51628650193; corsa intera della release 51625971717 (su 74a2b22: dopo ci
       sono solo righe di CLAUDE.md), 72 ok, 0 FAIL, 0 not seen. Nessun permesso né dipendenza.
     - `feature/pins` a 1fa0ca7: Build 51626271200; corsa intera 51626275291, 73 ok; i tre gruppi dei pin con Android
       17 (gemello), 11 ok. Nel manifest solo `PinActivity`, non esportata. Delle 17 voci della rilettura 14 corrette,
       due in parte (S5, O5), D6 e O4 lasciate. Un sito aggiunto da un browser vero non è provato: lo prova l'utente.
     - **20:20 UTC: `feature/home-shape` è in `main`** (9aa0acc), e anche `fix/search-top` (lo script di `search-top`
       non cade più quando "Da scaricare" risponde tardi: riprova, tre volte al massimo; i filtri del log tengono le
       righe `HWUI`). Le correzioni dei tre rami sono state rilette da un revisore ciascuna: nessuna blocca.
       **Da correggere prima della 0.4.0**, su un ramo da `main` dopo che c'è anche pins: home-shape F1 (un dock
       tornato grande e poi di nuovo piccolo non ridà sempre la Home di prima: nasce una pagina in più, niente si
       perde; il test a caso non lo vede e CLAUDE.md promette il contrario), F2 piccolo (una grandezza delle icone
       salvata oltre la fine del cursore); pins P1 (`Settings.kt:210` scrive nel log l'errore intero, con un pezzo
       del file dove ora ci sono gli id delle scorciatoie: una riga), P2 (le scorciatoie "risparmiate" tornano solo
       con una copia: la frase delle novità va detta giusta), P3 piccolo (nei menu scuri le azioni a colori sono
       piastrelle bianche). I testi interi sono nei resoconti dei revisori (scratchpad della sessione,
       `review/results/postfix_*.json`): se la sessione è un'altra, si rifanno leggendo i commit delle correzioni.
     - **25 dicembre, 06:30 UTC: `feature/pins` è in `main`** (fb4dd71), provata insieme a home-shape: corsa intera
       51664379430, 86 ok, 0 FAIL, 0 not seen. Dall'unione sono usciti e corretti: due riquadri con lo stesso id quando
       due app escono insieme dal dock, un'azione che si poteva portare fuori dal menu con la Home bloccata, la misura
       di un widget chiesto con un'altra griglia.
     - In corso: `fix/before-0.4.0` (F1, F2, P1; P2 è una frase delle novità) e `docs/readme-0.4` (README, elenco di
       F-Droid, note della versione). Poi: unione, `versionName` 0.4.0, corsa intera su `main`, `release/v0.4.0`, prova
       della Release a mano, link per l'utente. Detto all'utente alle 06:30 UTC: due o tre ore.
     - Partiti alle 06:45 UTC del 25, su Workflow: (1) `fix/before-0.4.0` + `docs/readme-0.4` + un revisore; (2) la
       consegna del vetro nuovo su `feature/clean-look`; (3) `perf/memory` portato su `main` di adesso, pronto a entrare
       appena `release/v0.4.0` è tagliato. Plancia e Xonos dopo la 0.4.0 (il limite d'uso è già scattato due volte: prima
       quello che l'utente aspetta).
     - `perf/memory`, piccoli da fare quando unisce `main`: P1 (`apps/AppIcon.kt:189-191`: tra Cerchio, Goccia ed
       Esagono con le icone di vetro si buttano icone ancora buone), P2 (`memory-follow`: una Home che non segue il
       telefono deve essere `FAIL`, non `not seen`), P3 (le durate della corsa intera in CLAUDE.md).
     - Poi il coordinatore unisce in `main` home-shape, poi pins, e fa preparare la 0.4.0 (`versionName`, README alle
       righe che dicono che le cartelle mancano, elenco di F-Droid rifatto, una corsa intera su `main`, la prova della
       Release a mano, il link per l'utente; dopo la pubblicazione `check-release.sh` e `only=published` su `main`).
     - `perf/memory` ha finito anche lui (19:40 UTC): è a c59a466, con `main` dentro. Build 51655672643 (440 test);
       corsa intera 51651974606 su c203a32 (dopo c'è una riga di CLAUDE.md), 72 ok; `memory` e `memory-long` con
       Android 17 sul gemello, 10 ok. Delle 12 voci della rilettura 10 corrette. **I 582 MB di immagini visti sul
       telefono dell'utente non sono né spiegati né riprodotti nell'emulatore**: lo dirà solo una foto della pagina
       Misure fatta sul telefono con la versione nuova. Un revisore sta rileggendo le sue correzioni.
       Deciso dal coordinatore: **la 0.4.0 esce senza** (cartelle, forma della Home, scorciatoie: quello che l'utente
       ha chiesto, già provato insieme); `perf/memory` entra in `main` dopo che `release/v0.4.0` è tagliato, unendo
       prima `main` e rifacendo Build e Preview, ed esce con la versione dopo. Cambia chi tiene le immagini: se al
       ritorno sulla Home le icone tardano si vede solo su un telefono.
  Plancia e Xonos non sono ancora partiti: dopo questi.
- **Meno vetri** (dopo "Ci sono troppi vetri anche dove non servono"): **il progetto è arrivato il 24 dicembre alle 16:30
  UTC** (tre direttori artistici, un giudice, due scettici con 26 obiezioni, la versione definitiva).
  - `.claude/compiti/estetica.md` è **definitivo**: l'idea, il capitolo 2 "Dove sta il vetro" (la regola, la mappa, il
    piano, quanti vetri prima e dopo, le tre domande), il sistema, la lista E1–E37 e V1–V15, tema per tema.
  - La regola: il vetro sta solo dove dietro si vede lo sfondo, e solo sotto quello che da solo non si leggerebbe. Una
    pagina (Aspetto, Misure, Ricerca, Licenze) non ha vetri: è un piano del colore del vetro del tema al 92%, con titoli,
    righe e spazio. Aspetto passa da 12 vetri a 0; la Home da 5 a 4 (l'orologio grande sta da solo sullo sfondo, e la
    lastra gli torna da sola dove non si leggerebbe), dal 51% al 30% dello schermo.
  - `.claude/compiti/look-2.md` è il compito della **seconda passata** su `feature/clean-look` (da 9e48b8c), con dentro
    i difetti confermati dalla rilettura (`look-revisione.md`). **Partita senza aspettare la risposta dell'utente**, sui
    valori consigliati: Home B, pagine B, e sì all'orologio nuovo al posto del vecchio nei widget mai modificati. Ogni
    risposta diversa cambia un punto solo: è la prima riga di `look-2.md`.
  - Il 24 sera due dei tre sviluppatori hanno finito, sul ramo `feature/clean-look` (f30a525, con home-shape dentro, senza
    pins): «pagine» (E7, V1, V3, V5, V15, E4, E32, TalkBack, ombra del pomello) e «orologio» (E1, V2, V14, V6, V13). Build
    51669599237, debug 51669603802, release `home look published` 51669600765: 27 ok. Il secondo si è fermato per il
    limite d'uso prima del resoconto: i suoi appunti dicono che non manca niente. Il terzo («consegna») riparte il 25,
    poi l'occhio del direttore artistico sulle foto vere, tre revisori, uno scettico e le correzioni.
    Punti da toccare se l'utente cambia idea: `RENEWS` in `widget/Stock.kt` (terza domanda), `ground` nei tre file dei
    widget, `PageGround` in `ui/Plane.kt` (pagine).
  - Deciso dal coordinatore, da dire nelle note della versione: un tema importato con la 0.3.0 che non diceva rilievo,
    bordo e ombra prende il foglio sottile, come i temi di serie (`shader/S5`).
- **La risposta dell'utente sul vetro (25 dicembre)**: «I vetri servono per mettere in rilievo qualcosa, dove serve.. no che
  ogni riquadro deve avere un vetro». Quindi pagine senza schede di vetro, e sulla Home nessun widget ha il vetro per
  abitudine: anche batteria e data ce l'hanno solo dove senza non si leggerebbero (`auto`), senza spaiare due gemelli
  affiancati. L'orologio nuovo prende il posto del vecchio nei widget mai modificati (consigliato, l'utente non ha detto
  di no).
- Rami d'appoggio rimasti su origin (il coordinatore non può cancellarli): `feature/folders-try`,
  `feature/clean-look-try`, `feature/clean-look-before`, `feature/pins-try`, `perf/memory-try`, `design/audit`.

## Cosa ha deciso l'utente

- **Il vetro mette in rilievo qualcosa, dove serve; non è la cornice di ogni riquadro** (25 dicembre, dopo "Ci sono troppi
  vetri anche dove non servono"). Vale per ogni schermata nuova, anche quelle che verranno.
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
  - "Quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con la ricerca di Mylab)". myLab è
    un'altra sua applicazione, privata (pagine web): quello che conta è come si comporta lì la ricerca, scritto in
    `.claude/compiti/focus-mylab.md`. Il tasto piccolo si allarga e va in alto, il resto va sotto un velo scuro e
    sfocato, il cursore è già nel campo, sotto ci sono poche proposte e poi i risultati in un riquadro solo; si chiude
    con la X, con Indietro o toccando il velo, e la barra torna nel tasto (220 ms ad aprire, 200 a chiudere). In myGlass
    il tasto "Cerca" è la pillola. **Di quell'applicazione in questo repository, che è pubblico, non si scrive altro: né
    dove sta, né di cosa si occupa.**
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
