# Stato del lavoro — per il coordinatore che riprende

Riscritto il 25 dicembre 2026, di sera, e aggiornato il 27 di notte (UTC). Aggiornare quando cambia, e togliere quello che non è più
vero: la storia sta in git.

## Da dove si riparte

**27 dicembre, notte (UTC), verso la 0.7.0** (piano in `.claude/compiti/release-0.7.md`, ultimo tratto in `release-0.7-fine.md`).
In `main` (3c68e58b): Binks, spazio privato, icone delle app da scaricare (l'APK da 5 a 12 MB), app tenuta premuta, icone vecchie sul
loro colore, risultati del web, casa (stanza, persona, contatti: e6b27e33), raccolte spente di partenza (2305e5ac), l'elenco di F-Droid
del 26 (4121749d), il controllo `messages-quiet` che decide sui byte (3c68e58b: il `grep -i` dell'emulatore Android 15 si rompeva,
nessuna fuga). Da unire: `feature/web-free` (agente ac65361a26e30821d; l'utente: «Togli duck duck go … o semplicemente fai mettere a
mano all utente quale motore di ricerca..così f droid non dice nulla»; a 434475db con main 2305e5ac, corse release 15 e 17 in corso).
Dopo di lui (tocca `Search.kt`): la ricerca che si rifà quando tornano le notifiche (#57: era il rosso raro di `notes-spoiled` su
Android 17; l'agente a17c71d8ee5e37453 sa tutto). Plancia: `claude/brave-tesla-taavr9` a 15c9be5 (porta v2, Binks, «0.7», le persone
solo a una myGlass con versionCode ≥ 700, perché la 0.6.0 le mostrava come cose «In casa»), link dato all'utente: si pubblica prima di
myGlass, poi guardare la sua release (numero e firma `18ef3fc3…c836`) e scriverne il numero al posto di `PLANCIA_VERSION` nelle note.
Note della 0.7.0 scritte: ramo `docs/release-0.7` (agente ae2c080ed60b71147; righe del README pronte in `scratchpad/notes-0.7/readme.md`,
da mettere dopo web-free; poi le foto). In corso tre revisioni indipendenti (a154633b50b2cf9a0 ricerca/rete/casa, aa7c2c92d870b5713
Home/elenco/icone, a0e8dded64e358231 aggiornamento/dati/pacchetto; resoconti in `scratchpad/rev-*`). Corse intere: debug su 2305e5ac
(52034434270); le due release su 2305e5ac annullate per lasciare i runner a web-free: si rifanno sul commit della versione. Poi:
correzioni delle revisioni che valgono il rischio, prove finali, estetica sulle foto, `release/v0.7.0`, link all'utente (prima il
peso). L'utente: «salva ogni 10 min il lavoro»: commit e push almeno ogni 10 minuti, anche gli agenti.

**26 dicembre, 10:30 UTC: il coordinamento è passato alla sessione «myGlass su Obtainium»** (quella che firma i commit con
`session_01SncfSqMVNNtWnfrpkCmHxP`): la sessione di prima si è fermata dopo l'uscita della 0.5.0, e i suoi Workflow non si possono
riprendere da qui. L'utente ha chiesto di arrivare alla 0.6.0. Un coordinatore alla volta: chi riprende guarda prima chi ha scritto
gli ultimi commit.

**26 dicembre, 13:45 UTC, verso la 0.6.0**: in `main` ci sono le cose piccole, Casa e i messaggi. **Plancia 0.1.38 è uscita** con la porta
per Casa (l'utente ha unito `claude/brave-tesla-taavr9`, PR #2; firma `18ef3fc3…c836` controllata sull'APK): Casa ha una voce nelle
novità, e `house-real` ora trova una Plancia con la porta. Il viaggio di «Cerca» fa le corse finali sul codice con tutto dentro. Un
revisore rilegge `v0.5.0..main` (poi il viaggio). L'elenco di F-Droid rifatto è uguale a quello in `main` (indice del 23 dicembre):
niente da copiare. Resta per `chore/before-0.6.0`, dopo il viaggio: il gruppo `browser`, la caduta del debug che fa rosso,
`widget-bare` e `twice`, `among`/`seen`, i file salvati dalla 0.5.0 (sul ramo `test/saved-0.5.0`, mai unito: rifarli col tag e
aggiungere `0.5.0-home.json` da una corsa `published`), `CLAUDE.md` riletto. Poi le novità (oggi dieci punti: al più sei, con Casa e il
viaggio) e il README; le prove finali; il ramo della versione e il link.
**14:10 UTC**: il viaggio di «Cerca» è in `main` (56e2ef08; release intera con Android 15 e 17, 163 ok ciascuna, `crash.txt`
vuoto; `house-real` trova già Plancia 0.1.38 «with a door»). La revisione di `v0.5.0..8ec93c40` non ha trovato niente che
fermi la versione (979 test sul banco, i 39 di `Path` a parte; i file della 0.5.0 di `test/saved-0.5.0` passano); ora rilegge
il viaggio. Su `among`/`seen`: l'agente del viaggio dice che coi messaggi la pagina «Ricerca» si apre anche con qualcosa di
scritto (dalla riga di una fonte bloccata), quindi forse servono ancora: `chore/before-0.6.0` lo controlla prima di toglierli.
Da provare sul telefono dopo l'uscita: gli 11 punti della tappa 2 di `focus.md`. Restano sul remoto `try/travel-unmoved` e
`try/travel-unmoved-17` (prove, da non unire): solo l'utente può cancellare rami.
**15:05 UTC**: `chore/before-0.6.0` è in `main` (14f4801d): il gruppo `browser` (Cromite, provato con 15 e 17), una caduta nel
debug fa rosso il gruppo, `widget-bare` e `twice`, i file salvati della 0.5.0 (rifatti, identici a quelli di `test/saved-0.5.0`,
con `0.5.0-home.json`), «Sul web» col titolo sotto altri risultati (dal direttore artistico), il tasto della casa su `Theme.hint` e tre
controlli negativi che aspettano prima una riga (dalla revisione del viaggio), `CLAUDE.md` riletto. `among`/`seen` restano. Le note e il
README sono su `docs/notes-0.6.0` (fase 1; le foto dopo le corse finali). Il direttore artistico: niente che fermi; l'Orologio
dell'emulatore che diventa una tessera bianca resta com'è, per dopo (`estetica.md`, 47). Da decidere dopo la 0.6.0: con Android 15
`sources-seen` (743 s) e `house-trust` (728 s) passano i 12 minuti di `ROOM`; i gemelli `chore/before-0.6.0-b17` e quelli del viaggio
si possono cancellare (solo l'utente).

**17:40 UTC: la 0.6.0 è pubblicata** (16:33). `check-release.sh` è a posto: certificato `e477a479…cc31`, versionCode 600, niente
INTERNET, 8409 caratteri di novità. `release/v0.6.0` è in `main` (1f0d1684); su `main` gira `published published-photo`
(51981004726). L'utente ha chiesto altro, e il piano è in `.claude/compiti/release-0.7.md`:
- spazio privato;
- elenco delle app a raccolte, come sull'iPhone;
- icone delle app da scaricare (aspetta il suo sì);
- mini plancia di una stanza e posizione delle persone, con la porta di Plancia allargata;
- il giallo sul vetro di un widget di Fossify Calendar, che esce come 0.6.1.

**16:20 UTC, la 0.6.0 è pronta**. Le prove finali su `d303645c` sono passate:
- release con Android 15, 177 ok, `crash.txt` vuoto (`ci/preview-main`);
- release con Android 17, 173 ok e 4 not seen: `browser`, perché sul runner il pacchetto dell'emulatore era rotto, e `focus-scrolls`,
  dove il dito scendeva 9 ms dopo le lettere, prima delle righe. Rifatti su `try/recheck-0.6.0`: ok;
- debug verde, 311 foto;
- dalla 0.4.0 con Android 17 (`try/published-0.4.0`): 7 ok.

Le misure contro la 0.5.0 sono meglio o entro il 5%; l'APK è più grande per il codice nuovo (debug +3,3%). Con Android 15 la memoria
nativa sale di 11-12 MB subito dopo la prima apertura di Aspetto (viene dalle schede dei temi con la prima Home), poi è uguale o più
bassa della 0.5.0; con la 17 no. La causa si cerca dopo, con un dump dell'heap nativo.

Il direttore artistico: niente che fermi la versione; `estetica.md` 51-52. Note e README sono in `main` (45c3e6ee).
`release/v0.6.0` = 79b1abfd, cioè `main` 8525beb8 più `versionName`. Girano la Release a mano e `start published published-photo`
con 15 e con 17 (gemello `release-check/0.6.0-b17`).

Dopo la pubblicazione:
- `check-release.sh v0.6.0`;
- `release/v0.6.0` in `main`;
- `published published-photo` su `main`;
- `saved.sh v0.6.0` su un ramo suo.

Per dopo:
- il controllo `focus-scrolls` aspetti le righe prima del dito;
- `apps-widgets` e `apps-sizes` passano anche loro i 720 s di `ROOM`;
- nei `crash-others` di quei due c'è sempre un NPE del Calendario AOSP dell'emulatore: non è myGlass.

Rami da cancellare (solo l'utente): `try/published-0.4.0`, `try/recheck-0.6.0`, `release-check/0.6.0-b17`, `release-check/0.6.0-dbg`,
`chore/before-0.6.0`, `chore/before-0.6.0-b17`, `docs/notes-0.6.0`, e i loro `ci/preview-…`.

L'utente lavora "in ultracode": più agenti insieme (strumento Workflow), ogni lavoro riletto da chi non l'ha scritto prima di
entrare in `main`. A ogni agente si danno `.claude/compiti/comune.md` e il suo compito; le righe di attribuzione dei commit
sono quelle della sessione del coordinatore. Il limite d'uso dell'abbonamento è già scattato due volte (24 dicembre) e ha
fermato gli agenti a metà: per questo ognuno spinge spesso e tiene i suoi appunti in un file mentre lavora, e un Workflow si
riprende con `resumeFromRunId`. Se succede ancora, all'utente si dice cosa è fermo e fino a quando.

1. **La 0.5.0**: pronta, in `release/v0.5.0` (286ee7dc). Il link per pubblicarla è stato dato all'utente il 25 dicembre,
   verso le 21 UTC: si aspetta che la pubblichi. Vedi "La 0.5.0".
2. **La 0.6.0**: in `main` ci sono la ricerca a tutto schermo e, dal 26 dicembre, quella dentro le altre app (conversazioni e canzoni:
   parte 1 di `search-apps.md`), le foto di prova divise per gruppi e il velo di sera. Poi, in quest'ordine: le cose piccole
   (`feature/small-things`), il viaggio di «Cerca» (`feature/focus-travel`), Casa (`feature/search-house`), i messaggi
   (`feature/search-messages`). Ognuna riletta dal coordinatore. Vedi "La 0.6.0"; l'ultimo tratto, dal
   `main` finito al link per l'utente, è in `release-0.6.md`.
3. **Il velo di sera** (`look-5.md`, `feature/dark-veil`): **in `main`** dal 26 dicembre (e1594ca9), riletto da due e corretto. Verdi
   sull'ultimo commit (74d7480c) tutta la release con Android 15 (51881754088) e con la 17 (51885921936), 134 controlli su 134 ognuna, e
   tutto il debug (51881726796, 266 foto). Quello che resta è scritto in `estetica.md` (25, 26 e 28) e, per il quadrante e il mese, in
   fondo a `look-6.md`. Sul telefono si guarda il passaggio da Chiaro a Scuro la sera, a velocità vera.
4. **Le cose piccole** (`look-6.md`, `feature/small-things`): **in `main`** dal 26 dicembre (96873c6d), con «Annulla», il menu che dice
   di chi è, la cornice, i widget e le icone delle altre app, l'alone dei nomi. Verdi sullo stesso codice (61648070, con la 0.5.0
   dentro): tutta la release con Android 15 e 17 (51906457807, 51909297493), poi `focus published published-photo` e i gruppi delle app
   vere con tutti e due (51933930216, 51933932406: 26 su 26 ognuna) e il debug intero (51936752507: 268 foto, nessuna caduta). Il
   giudizio del direttore artistico sull'Orologio sotto un tema scuro e quello che resta in `estetica.md` vanno nella sua revisione prima
   della 0.6.0 (`release-0.6.md`, punto 4).
5. **La tappa 2 della ricerca** (`feature/focus-travel`, `wf_97638a0c-599`: «Cerca» diventa il campo): letta dal coordinatore e riletta dai
   due: in più di mille prove a caso sullo schermo non si è mai bloccata, e niente ferma l'unione. Si fanno le ultime correzioni: le
   decisioni, e come si unisce agli altri rami, sono in fondo a `focus.md` («03:35», «04:40»), con quello che si prova solo sul telefono.
6. **Casa e messaggi** (`search-apps.md`, parti 2 e 3), due squadre che non si aspettano:
   - Casa, `feature/search-house`: **in `main`** dal 26 dicembre (e7902dc4). Riletta da un revisore (34ad5c41), che ha trovato tre
     difetti, corretti da chi l'ha scritta (cfaaf7d8): un comando rimasto fuori partiva ore dopo, se Casa veniva spenta e riaccesa
     (`OneCall`); una Casa accesa che la sua app non lascia entrare non si poteva più spegnere (`stuck` in `Trust.kt`); `still()` prima
     del client. Verdi `house house-trust house-seen search sources published start` con Android 15 e 17 (51941765895, 51941767749: 39
     su 39 ognuna). Lasciati: le righe della casa tenute in memoria dietro una finestra trasparente oltre i dieci minuti (solo memoria);
     una Plancia aggiornata a ricerca aperta (non verificato, credo innocuo dopo `stuck`). Con la Plancia pubblicata oggi (0.1.20, senza
     porta) la pagina «Ricerca» dice «Casa: aggiorna Plancia», senza interruttore (`house-real-page.png`): **la 0.6.0 esce insieme a una
     Plancia con la porta**, o quella riga promette un aggiornamento che non c'è. Cosa manca a Plancia: in fondo a `plancia-door.md`.
   - I messaggi, `feature/search-messages`: **in `main`** dal 26 dicembre (b1e696ac). Riletti da un revisore (cc7d8d08): niente che
     fermasse l'unione; corretti da chi li ha scritti (73eb740d): un messaggio con un codice (da 4 a 8 cifre, anche a gruppi, o una parola
     di 5-8 lettere e cifre con una cifra) aspetta tre ore prima di comparire (`search/Codes.kt`: per gli SMS sotto Android 17, che dalla
     17 li trattiene da sé; per le notifiche sempre, perché Android le dà intere alla Home), una `Note` non tiene più l'id della
     conversazione, e la finestra di myGlass non dà niente al servizio di content capture (`MainActivity`). Verdi `start look search
     messages sources sources-seen published` con Android 15 e 17 sul codice con Casa dentro (51947593379, 51947595446: 44 su 44
     ognuna). La regola dei codici è più larga di quella di Android (un anno, un numero di telefono, «COVID19» fanno aspettare): scelta
     del coordinatore, la più prudente; si stringe se l'utente lo chiede. Il gruppo `messages` è pieno (fino a 724 s): un controllo
     nuovo va in un gruppo nuovo.
   Il viaggio di «Cerca» unisce `main` con le due dentro prima delle sue corse finali, che provano così tutto insieme.
   La parte 4 quando l'utente ha detto quali app di musica usa. Restano poi quello che c'è in `estetica.md` (E2, E3, E14) e i pallini
   (`dots.md`).
7. **Le foto di prova su cinque macchine** (`feature/preview-parts`): **finite**, in `main` (2245a48b, Build 51886798892 verde), rilette e
   corrette. Il debug intero dura da 13 a 15 minuti e non 40, in sei gruppi, `themes library look turned veiled phone` (l'ultimo venuto,
   `veiled`, è del velo di sera); `only` ne prende quanti se ne vuole.

## La 0.5.0

Il vetro solo dove serve, i widget tirati per gli angoli e i lati, le pagine senza riquadri, le icone e i segni puliti, la
Home in modifica senza vetri sui meno, meno memoria per le immagini, il guardiano dell'APK, le novità scritte nel
progetto. Cosa porta è in `docs/releases/v0.5.0.md`.

- **Da dove nasce**: `feature/clean-edit-next`, che ha riunito `clean-pages`, `clean-icons`, `clean-edit`, `from-0.4.0` e
  le prime due correzioni chieste dalle app vere. In `main` dal 25 dicembre (e27f93b9).
- **Provata**: sullo stesso codice, 118 controlli su 119 in una corsa intera della release con Android 15 (51840323640) e
  in una con Android 17 (51842029400), `crash.txt` vuoto; il debug intero; i gruppi `start published published-photo`
  anche sul ramo di uscita, con tutti e due. Il controllo che mancava, `resize-leave`, misurava male il punto da toccare:
  corretto in `fix/beside-button`, e ripassato con tutti e due (51845791645 e 51845793854: 8 su 8). È in `main`
  (9c42f599); l'app non è cambiata. La prova della firma (51842376582) è passata: versionCode 500, certificato di sempre,
  permessi come nella lista.
- **Dopo che l'utente l'ha pubblicata**, in ordine:
  1. la pagina della Release ha le novità (le mette il workflow, dopo l'APK, solo se la pagina è vuota: è la prima volta
     vera);
  2. `bash .claude/compiti/check-release.sh v0.5.0` (vuole androguard: qui è in `scratchpad/apkvenv`);
  3. `release/v0.5.0` unito in `main`, che così dice `versionName` 0.5.0;
  4. su `main` la Preview della release coi gruppi `published published-photo`: da lì in poi si parte dalla 0.5.0;
  5. su un ramo, `.claude/compiti/saved.sh v0.5.0`: prima vanno dati in `Saved.kt` un valore a `home.tiles.panel`,
     `imported.glass.outline`, `imported.plane` e `imported.plate`. **Già pronto** sul ramo `test/saved-0.5.0`, scritto col
     codice di 286ee7dc: manca solo la Home (`0.5.0-home.json`), che viene dalla corsa del punto 4;
  6. in `assets/widgets/before/` non serve niente finché i widget di serie non cambiano ancora.
- **Da chiedere all'utente**: tre foto dello schermo (la Home, la Home di sera col tema scuro, la pagina Misure dopo un
  po' d'uso). **I 582 MB di immagini visti sul suo telefono con la 0.3.0 non sono né spiegati né riprodotti**: ora quella
  pagina dice dove vanno. Se risponde che i widget di serie rinnovati non gli piacciono: `RENEWS` in `widget/Stock.kt`.
- **La 0.4.0** è uscita il 25 dicembre 2026 alle 13:28 UTC (tag su b715fa1; APK di 4680394 byte, SHA-256
  `966e9c8f…386f5`). La sua pagina è uscita senza novità: può riempirla solo l'utente, incollando
  `docs/releases/v0.4.0.md`.
- Da chiedere ancora: com'è andato «Aggiungi a schermata Home» in Vanadium. Nell'emulatore, con Cromite, va con Android 15
  e 17.

## La 0.6.0

- **La ricerca a tutto schermo** (`focus.md`, tappa 1): in `main` dal 26 dicembre (a91bd228, da `feature/focus-next` a 9377c123). Verdi tutti i
  gruppi della release con Android 15 (51864710398) e 17 (51867113590) e il debug intero (51864698534); il coordinatore ha letto tutto il
  codice e guardato i tredici fogli finali.
- **La ricerca dentro le altre app, parte 1** (`search-apps.md`): in `main` dal 26 dicembre (da `feature/search-sources` a ae858811). Le fonti in un
  punto solo (`Search.source`), le conversazioni, la musica tra i file, l'app finta `tools/friend` per le prove. Verde la corsa intera della
  release con Android 15 (51869118771: 134 controlli su 134), con Android 17 i gruppi `search focus sources sources-seen` (51871998676), il debug
  `library` (51869137007). Il coordinatore ha letto tutto il codice e guardato le foto.
- Le novità della versione crescono in `docs/releases/v0.6.0.md`, una riga per pezzo, in tutte e due le lingue. Prima di pubblicarla: una
  corsa intera della release sul codice unito, con Android 15 e 17, il debug, e il gruppo `browser`.
- La pagina del progetto (`README.md`) dice solo quello che c'è nella versione pubblicata: le righe della ricerca nuova tornano quando si
  prepara la 0.6.0. Sono in f62af8e8 (`feature/focus-next`) e nei commit che toccano `README.md` in `feature/search-sources`.
- **App vere** (`try/real-apps`, finito e riletto da due): myGlass con 29 app di F-Droid, Android 15 e 17. 17 difetti, niente che
  fermi la 0.5.0: gli otto che si vedono di più sono già corretti lì, gli altri sono in `look-6.md`, voci 8 e 9. I gruppi `apps
  apps-menus apps-widgets apps-sizes apps-offers` scaricano app da F-Droid (accettate solo con lo SHA-256 scritto in
  `.github/real_apps.py`) e partono solo se chiamati per nome: entrano in `main` con «Gli occhi». Con `try/browser-0.5` i conflitti
  sono in `preview-release.py`, `preview.yml` e `CLAUDE.md` (l'elenco `BY_NAME`).
- **Il gruppo `browser`** della Preview (`try/browser-0.5`, `try/real-browser`): parte solo se chiamato per nome, scarica
  350 MB da altri; si lancia prima di ogni Release. Unendolo, `as_given` in `preview-release.py` deve sapere che l'icona
  di un sito con una tessera sua ora riempie la forma.
- **Xonos** (`xonos-myglass.md`, ramo `claude/myglass-ricerca`, d3ae203): finito. Serve quando myGlass cerca nelle app di
  musica: si unisce allora, alzando prima la sua versione. All'utente si dà il link
  `compare/main...claude/myglass-ricerca`. Da chiedergli allora: se chiude Xonos o myCar e sale in auto molto più tardi,
  il menu aspetta che il server si fermi e riparta; si corregge con una riga, ma tocca anche i casi senza myGlass.
- **Plancia** (`plancia-door.md`, ramo `feature/myglass-door`, cb0af54): finito e corretto, niente pubblicato. **Si unisce
  insieme alla versione di myGlass che lo usa** (parte 2 di `search-apps.md`), non prima: un push sul suo `main` pubblica
  subito. Prima di unirlo, nel patto (`docs/SOURCES.md`) e poi in Plancia: con `ready` e `count` 0 si chiede `refresh` una
  volta; `value` si mostra anche se c'è uno `state`; `paused` per l'aspirapolvere; i codici per l'allarme e per una
  serratura in movimento o bloccata. Allora si chiede all'utente il sì, e JUnit. Da dirgli: una luce chiamata solo
  «Cancello» o «Garage» si comanda; se è il relè che apre, va chiamata «Relè cancello». Uno script o un pulsante dal nome
  qualunque che apre il cancello si comanda col secondo interruttore. Cose di Plancia viste e non toccate: il backup di
  Android porta con sé il token; il token va a chi risponde a quell'indirizzo anche in `http`; l'APK consigliato è quello
  di debug.

## Cosa ha deciso l'utente

- **Il vetro mette in rilievo qualcosa, dove serve; non è la cornice di ogni riquadro**: «I vetri servono per mettere in
  rilievo qualcosa, dove serve.. no che ogni riquadro deve avere un vetro» (25 dicembre), dopo «Ci sono troppi vetri anche
  dove non servono». Pagine senza schede di vetro; sulla Home nessun widget ha il vetro per abitudine. Vale per ogni
  schermata nuova.
- Priorità: fluidità e movimenti, poi più scelte. "Deve essere qualcosa di super migliorativo al livello di prestazioni e
  design".
- Gesto verso il basso sulla Home: resta la ricerca. Niente `EXPAND_STATUS_BAR`, non richiederlo.
- Permessi: sì a file e contatti (0.3.0), sì a SMS e accesso alle notifiche (24 dicembre), tutti facoltativi e spenti
  finché non li accende. Nessun altro senza chiedere, mai `INTERNET`, mai chiavi nel repository o in chat.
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
- Una cosa della firma di Plancia, già detta all'utente: solo lui la può sistemare. Qui, in un file pubblico, non si scrive
  quale.
- Chiesto e deciso il 26 dicembre 2026: i minuti di Actions non si contano più (il repository è pubblico: gratis). L'utente ha
  detto «si»; le istruzioni degli agenti lo dicono.
- Spazio privato (`ACCESS_HIDDEN_PROFILES`); pacchetti di icone; installare gli APK trovati dalla ricerca
  (`REQUEST_INSTALL_PACKAGES`).

## Cose da sapere

- **Rilasci**: il token della sessione non può creare tag, Release, né cancellare rami (403). Si prepara `release/vX.Y.Z`, si
  lancia Release a mano (`actions/workflows/release.yml/dispatches`), poi l'utente pubblica dal link
  `https://github.com/SirioNero/myGlass/releases/new?tag=vX.Y.Z&target=release%2FvX.Y.Z&title=…`, senza il testo
  (`&body=…`): la pagina nasce vuota, e dopo `myGlass.apk` il workflow ci mette le novità da `docs/releases/vX.Y.Z.md`. Un
  testo arrivato tagliato gli sembrerebbe dell'utente, e resterebbe così. Poi `bash .claude/compiti/check-release.sh
  vX.Y.Z` (quanto è lungo il testo della pagina, certificato `e477a479…cc31`, versionCode, permessi) e la Preview
  `only=published` su `main`.
- `versionCode` = maggiore*10000 + minore*100 + patch. La 0.2.0 non è mai uscita.
- Le unioni in `main` le fa il coordinatore, dopo aver riletto il diff, con Build verde.
- La Preview ferma la corsa precedente dello stesso ramo; per due insieme servono due rami (`<ramo>-try`). Android 17:
  `-f 'inputs[api]=37.0'`.
- Un controllo della Preview che trascina deve lasciare il dito dove la regola guarda: dalla revisione delle cartelle è il
  dito, non il centro dell'app, a dire se un'app è fuori dal pannello (`folder-out` lasciava il dito 10 pixel dentro).
- Foto affiancate: `python3 .claude/compiti/sheet.py uscita.png larghezza-di-ogni-foto foto…` (serve Pillow).
- Rami già uniti o di prova che solo l'utente può cancellare dalla pagina dei rami (facoltativo): `*-try*`, `chore/colours-*`,
  `chore/preview-groups-*`, `release/v0.2.0`, `feature/folders`, `feature/home-shape`, `feature/pins`, `fix/search-top`,
  `fix/before-0.4.0`, `fix/late-row`, `docs/readme-0.4`, `perf/memory`, `feature/clean-look-before`, `feature/clean-look`,
  `feature/look-and-memory`, `feature/look-and-memory-before` (app rotta apposta: mai in `main`), `design/audit`,
  `feature/apk-guard`, `feature/apk-guard-try`, `feature/resize`, `feature/release-notes`, `feature/clean-icons-turned`,
  `feature/clean-edit-before`, `feature/clean-edit-before-0.4.0`, `try/real-browser`, `try/real-browser-17`, e i
  rispettivi `ci/preview-…`.

## Difetti e idee in attesa

- Dalle revisioni della 0.7 (27 dicembre), da scrivere nei «Difetti noti» del CLAUDE.md quando nessun ramo lo tocca: le
  immagini delle icone piccole delle raccolte (`SmallsArt`, `Collections.kt`) hanno nella chiave tutto il `GlassTheme`, quindi
  ogni tema provato le rifà, e spente le raccolte ne restano fino a 16; una raccolta aperta è composta tutta insieme (come
  `OpenFolder`): con decine di app l'apertura può perdere fotogrammi, non misurato; il motore di ricerca scritto a mano va in
  `search.json`, quindi nelle copie e nel backup di Android (voluto: con una chiave nell'indirizzo, la chiave viaggia con la
  copia); la freccia di una persona apre `geo:` con i numeri e il nome, e Android scrive quell'indirizzo nel suo log di sistema
  (ActivityTaskManager, non quello di myGlass), come per ogni app che apre una mappa.
- Preview: `whole_card()` può passare oltre il punto cercato e `system-colours` resta "not seen" (emulatore, non l'app).
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste, colonne e indice delle lettere nell'elenco; altri widget di myGlass (`assets/widgets` ne ha 9);
  "Disinstalla" trascinando; ordine delle app da scaricare; un widget "in riproduzione" e uno per Home Assistant, nello
  stile di myGlass (passano dalle stesse porte della ricerca dentro le app).
