# Stato del lavoro — per il coordinatore che riprende

Riscritto il 28 dicembre 2026, 12:36 UTC. Dice quello che è vero adesso: quando cambia si cambia, e la storia sta in git (quella
fino alla 0.7 è in questo file a e151306c, quella della 0.8 a 68e93e6f).

## Da dove si riparte

**Il coordinamento è tornato alla prima sessione** (commit firmati `session_01DJSPDvKbqeokE6uhtcXkHa`) il 27 dicembre alle 15:25 UTC;
quella che aveva fatto uscire la 0.6.0 (`session_01SncfSqMVNNtWnfrpkCmHxP`) si era fermata alle 01:27. Un coordinatore alla volta: chi
riprende guarda prima chi ha scritto gli ultimi commit.

L'utente, il 27 dicembre: «Continua il progetto su My glass, dovrebbe mancare poco al rilascio della 0.7 poi parti con la 0.8. Che ci
sia sempre un occhio artistico».

### La 0.7.0 e la 0.8.0

**Pubblicate dall'utente e finite**: la 0.7.0 il 27 dicembre alle 19:05 UTC (`release/v0.7.0`, d0e5f587), la 0.8.0 il 28 alle 06:26 UTC (`release/v0.8.0` = tag `v0.8.0` = a29a53ea, Release
52239365043). Dell'una e dell'altra: `check-release.sh` senza sorprese (certificato di sempre, i permessi attesi), l'aggiornamento dalla versione pubblicata provato con Android 15 e 17 (0.8.0:
52240113636 e 52240134309), quello che salvano fra i file dei test, tutto in `main`. `release/v0.8.0` non si tocca più: una correzione urgente è una **0.8.1**, da lì. Com'è stata provata la 0.8.0, corsa
per corsa, è in questo file a 68e93e6f; quello che resta è in `compiti/after-0.8.md`, vagliato.

Vale ancora: il PIN dello spazio privato (`space-pin`) su un telefono appena acceso Android 15 lo chiede su una pagina sua, Android 17 mai, e con un dito sulla tastiera del telefono nessuna prova l'ha visto (un
caso raro è in `difetti.md`). Le scelte fatte nelle unioni: l'accento di un tema acceso dalla foto vince su quello girato (`home/Stands.kt`); una cosa della Home dice le notifiche o cosa suona, mai tutte e due;
nell'app amica il lettore da cui si cerca è `Records` e quello che suona è `Player`; quello che sta fra le righe della ricerca lo conta `arrivals` (`Groups.kt`); una cartella chiusa ha sempre il pallino e mai il
numero, come le raccolte. `feature/last-home-menu` non si unisce: c'è già in un altro modo.

### La 0.8.1, pronta: aspetta l'utente

L'utente, il 28 dicembre alle 07:30: «Se hai già qualcosa di pronto rilascia la 0.8.1». **Il link è in mano sua dalle 09:53 UTC**; alle 12:10 il tag non c'era ancora.
`release/v0.8.1` = **1853e6c1** (`docs/releases/v0.8.1.md` dice cosa c'è): Spotify si apre sui suoi risultati, un'app di musica lenta è aspettata, un giorno pieno detto tutto, «Nessun calendario», «Oggi» e «Mese» a ogni misura, il meno,
il colore della foto. Build 52251306121 e Release a mano 52252222762 verdi (firmata, niente pubblicato). Le corse intere: Android 15 52251308269 (268 giusti, `space-hidden` non visto), Android 17 52251311103 (267 giusti; `space-pin` rosso; `events-themes` non finito nel tempo della macchina); nessun arresto; le foto guardate.
`space-pin` con Android 17 era cieco il controllo, non l'app: col cursore che lampeggia uiautomator non trova mai lo schermo fermo, e quello che non trova non vuol dire che manchi. Corretto (`still_missing` in `preview-release.py`, già nell'unione della 0.9.0) e riprovato sul codice della 0.8.1 nella corsa 52270661561 (`try/v0.8.1-pin-2`, da non unire): **tre controlli su tre giusti**, 10:18 UTC.
Dopo la pubblicazione: `check-release.sh v0.8.1`, `saved.sh`, e in `main`. L'unione della 0.9.0 ce l'ha già dentro.

### Le pagine su GitHub

Richiesta dell'utente (28 dicembre, 06:29): «la presentazione su github, mettendo in risalto sì l'aspetto ma soprattutto la potenza della funzione di ricerca e l'ottima integrazione con HA»; Plancia «come il ponte
per HA», «mostrando gli esempi di MyCar e MyGlass», «in primis mycar piuttosto che gearslip», e il suo repository si chiamerà **Plancia**. Workflow `pages.js` dalle 06:34, tutto con Opus 5.5. **myGlass: finita e in `main`** dalle 11:26 (80a10ebd): `README.md` in inglese e
`README.it.md` in italiano, con quattordici foto nuove dalla Preview su `try/page-shots`, un ramo da tenere (lo nomina `rilascio.md`). Il link a Plancia ha ancora il nome vecchio del repository, che GitHub manda al nuovo: si cambia quando l'utente lo ha rinominato.
**Plancia: finita, la unisce l'utente**, perché ogni push sul suo `main` pubblica una versione: la pagina e la porta che scrive negli elenchi sono insieme in **`claude/ponte-insieme`** (2cd6781), per un solo link
(`https://github.com/SirioNero/home-assistant-on-gearslip/compare/main...claude/ponte-insieme`), e poi cambia lui il nome del repository (Settings, «Repository name», Rename) e «About» di tutti e due: da una sessione di Claude le impostazioni non si scrivono (403).
Dopo, una sessione lo riaggiunge col nome nuovo. Le righe della 0.9.0 sono già nella pagina dell'unione (42357ea2, nelle due lingue): manca il numero della versione di Plancia che scrive le note, che si sa quando l'utente la unisce.

### La 0.9.0

**Le richieste nuove dell'utente** (28 dicembre, 06:45–06:53 UTC, dopo aver usato la 0.8.0), nel workflow `nine-user.js` dalle 06:55, tutto con Opus 5.5:
1. **La ricerca che ricorda**: chiusa per errore si ritrova com'era, e uno sceglie per quanto; sotto le app più usate, le ultime ricerche, «ben rappresentate, non brutte» (`feature/search-keeps`).
2. **Gli impegni**: quelli ancora da fare per primi, sotto una riga «Mostra gli appuntamenti passati» che apre l'elenco; se non ce n'è da fare, l'ultimo passato con «passato» in arancione, in evidenza (`feature/events-past`).
3. **La musica che si trova**: «non funziona (provato Spotify e Xonos)», e poi «in Spotify mi interessa di più» (`feature/music-found`). Spotify non lascia cercare dentro di sé alle altre app: si apre sui suoi risultati, e
   dentro myGlass rispondono i servizi che l'utente ha già aperto in **myCar**. **Xonos, trovata la causa**: aspettava il servizio più lento (fino a 8 s) e myGlass smetteva dopo 3 s; poi mandava anche album e cartelle. Corretto in
   `claude/myglass-ricerca` di quel repository: la **0.1.60** (241fa5f), provata col vero Music Assistant 2.10.8 (2 s, solo canzoni; quelle dei servizi lenti arrivano dopo da sole, con gli extra `AGAIN`, `MORE`, `ALL`) e riletta da un altro alle 10:43: «il ramo si può unire». Dalle 10:47 `xonos-last.js` fa tre punti
   decisi dal coordinatore, e accanto la prova vera delle due app insieme (`ci/try-music-nine`: la 0.8.1 firmata e la 0.9 con Xonos e Music Assistant veri). Poi il link all'utente, che la unisce lui: ogni push sul suo `main` pubblica. La metà di myGlass è in `feature/music-found`.
4. **«Ho rilevato myCar, vuoi che includa gli account registrati su myCar anche su myGlass?»**: brani e film cercati coi servizi di myCar, e una scheda in sovraimpressione, a fuoco, «nel modo più figo possibile»
   (`feature/found-app`, **finita**, 8f64dcbf, nell'unione). Deciso: gli accessi restano in myCar, che risponde solo a myGlass (stessa firma); a myGlass non arrivano cookie, token o password, né un permesso di rete in più. La porta di myCar sta
   sul ramo `claude/porta-myglass` di quel repository (workflow `mycar-door.js`, dalle 07:02; la sessione ci può scrivere dal 28 dicembre), e la unisce l'utente. **Lì le modifiche le scrive solo Fable 5.2**: è la regola dell'utente nel suo `CLAUDE.md`. Il patto fra le due app nasce in `now/mycar/patto.md` della scratchpad, poi va in `docs/SOURCES.md`.
   **Spotify dentro myGlass: due strade, chiesto all'utente alle 07:14** (hai Premium? quale preferisci?): leggere la pagina web col suo accesso in myCar, che le regole di Spotify non permettono a un programma, o la strada ufficiale (Web API, Client ID
   personale, Premium, una configurazione fatta una volta). **Richiesto alle 10:05 e alle 10:21, ancora senza risposta.** La porta di myCar è finita, riletta e corretta (5e21328, 38 controlli su 38 con Android 15 e 17). **Nasce da `main`, che è più vecchia della 0.8.4 sperimentale che l'utente può avere**: per questo dalle 10:58 Fable 5.2 ha fatto `release/v0.8.5-alpha` di quel repository, **finita alle 12:08** (cf86fed1: la 0.8.4-alpha uscita, `main` e la porta; versionCode 61; Build 52290084729, porta e aggiornamento verdi; riletta da un altro, due testi corretti). Le sue novità dicono «una myGlass con questa ricerca, che non è ancora uscita»: se `feature/car-songs` entra nella 0.9.0, prima di dare il link Fable 5.2 ci rimette «myGlass 0.9.0 o più nuova» (solo testi, e una Build). La pubblica l'utente, se sceglie la prima strada: `https://github.com/SirioNero/MyCar/releases/new?tag=v0.8.5-alpha&target=release/v0.8.5-alpha&title=myCar%200.8.5-alpha&prerelease=1`, dicendogli che le regole di Spotify non la prevedono. Una terza c'è già: se Spotify è collegato al suo Music Assistant, le canzoni arrivano nella ricerca con Xonos (suonano sulle casse di Music Assistant). **La metà di myGlass che chiede le canzoni a myCar mancava** (la scheda le prometteva): la costruisce `car-songs.js` dalle 10:51, su `feature/car-songs`, con accanto la prova con la myCar vera (`ci/try-mycar-songs`). Se alle 15:30 UTC non è pronta, la 0.9.0 esce senza, e la scheda lascia fuori myCar. Senza una scelta la 0.9.0 esce lo stesso, e la scheda di myCar non compare. Il coordinatore consiglia la seconda; stanno tutte e due dietro lo stesso patto, e la pagina non si legge mai senza un suo sì. Aprire Spotify sui risultati non chiede niente, e sta nella 0.9.0 comunque.
5. **Per la 1.0.0**: la voce nella ricerca («attiva un timer», «dove è [nome]»), la strada più pulita. **Studiata e provata** (09:03): `compiti/design-1.0-voice.md`, prove su `ci/try-voice-out`. In breve: ascolta il riconoscimento vocale scelto nel telefono
   (`SpeechRecognizer`), non myGlass; oggi su GrapheneOS è Whisper, lento; quello di myCar capisce cinque frasi su cinque in un terzo di secondo, e va offerto da myCar a tutto il telefono come `RecognitionService` (legarsi a lui direttamente funziona, ma Android non accende il pallino
   verde: scartato). La testa è la ricerca com'è, più quattro regole senza permessi (dove è qualcuno, accendi/spegni, timer, sveglia); una frase detta non fa partire niente da sola. I permessi da chiedere all'utente quando si comincia: microfono (`RECORD_AUDIO`) e sveglie (`SET_ALARM`).

L'utente, il 27 dicembre alle 19:12 UTC: quello che scrive diventa una nota o un impegno. Il piano e la strada consigliata (le note in Home Assistant con Plancia, gli
impegni nell'app calendario) sono in `compiti/release-0.9.md`; il disegno, fatto, in `compiti/design-0.9.md` (mandato all'utente alle 20:46 UTC: quello che ne dice vale più di quello che c'è scritto). Le fondamenta:
la porta di Plancia che scrive (`claude/myglass-note` in quel repository, 319b6f5, da unire dall'utente, perché pubblica una versione; il patto in `docs/notes-pact` qui, 8de34ec1) è finita, riletta e corretta; il giorno e l'ora scritti a parole
(`feature/written-dates`, df903a7c) sono finiti, riletti due volte e corretti; il disegno ha anche gli stati di una nota («forse scritta» e gli altri). La base è `try/v0.9.0-next` (1a203b3e): la 0.8.0 com'è uscita più quei due. Le due squadre delle righe nella ricerca (l'impegno, `feature/new-events`; la nota,
`feature/notes`) sono partite alle 00:18, con un secondo lettore delle date, e dalle 02:33 provano negli emulatori.

- **La nota** (`feature/notes`, 947b8c15) è finita, riletta, guardata e ritoccata (Build 52241092388; i sei gruppi verdi con Android 15 e 17). Quello che resta per l'unione è in `release-0.9.md`. **Provata con Home Assistant e Baïkal veri**
  (`ci/try-baikal-house`, 52245421884): una nota arriva sul server una volta sola e si toglie; la porta di Plancia l'aspetta di più (915fc04). I passi per l'utente sono in `release-0.9.md`.
- **L'impegno** (`feature/new-events`, 327de47e) è finito, riletto, guardato e ritoccato, e nell'unione.
- **Migliaia di impegni** (workflow `baikal.js`): **provati, e va** (10:38): Baïkal 0.10.1, DAVx⁵, Fossify e jtx Board veri sul telefono, con 6.608 impegni, Android 17 e 15 (`try/baikal-08` sulla 0.8.0, `try/baikal-09` sull'unione): tutto si trova, i cambi fatti sul server arrivano da soli 2-3 s dopo che DAVx⁵ sincronizza, le note
  arrivano al server. Resta: durante una sincronizzazione grande il widget e la ricerca rileggono a ogni scrittura (dopo il direttore artistico, `feature/nine-many`). DAVx⁵ porta solo gli ultimi 90 giorni di passato se non gli si toglie il limite: detto all'utente alle 10:42.
- **Chi non ha nessun calendario sul telefono** (`fix/own-calendars`, workflow `own-calendars.js`: riletto e guardato, ai ritocchi) non legge più «Niente in programma». All'unione `calendarKeeper` e `EventApp` diventano una cosa sola.
- **Tutti i pezzi sono insieme in `try/v0.9.0-both`** dalle 10:19, adesso **13a6a45f** (12:34: 1bcd9996 delle 12:06, Build 52291982271 verde, più la frase della scheda «non lo permettono», l'ultimo controllo di `nine-read` e quello del PIN, che con Android 17 apriva da sé le notifiche di Android; la nota, l'impegno, le rifiniture, la 0.8.1, la scheda «Ho trovato myCar», la pagina nuova con le righe della 0.9.0, `search-keeps`, `events-past`, `music-found`, e quello che `nine-together`, `nine-small`, `nine-read` e `nine-many` avevano in mano a quell'ora; 1607 prove, con le sole tre mancanze note del banco). Manca solo `car-songs`: se non è pronta alle 15:30 la 0.9.0 esce senza. **`try/v0.9.0-early`** (f7309d51, da non unire mai) è la stessa cosa **con** `car-songs` (8b5635a2), coi punti dove si toccano messi d'accordo (git li ricorda; sono scritti in `now/together09/punti.md`): 1616 prove, con le sole tre mancanze note, e ci gira la **prima corsa intera con Android 15**, 52294296608 (otto macchine alla volta, per lasciarne alle squadre). **Le canzoni di myCar si chiudono su `feature/car-last`** (workflow `car-last.js`, dalle 12:32; parte da 6fec90c8, cioè l'unione con dentro 8b5635a2): chi risponde qui viene prima, la frase sulle regole anche accanto all'interruttore. **La rilettura finale** (`nine-last-read.js`, dalle 12:28): due estranei leggono tutto quello che è cambiato da 2b65a583 e ogni promessa della versione; le correzioni su `feature/nine-last`. Prima, cf84f013: Build 52277441622 verde; 1583 prove, con le sole tre
  mancanze note del banco. I pezzi nuovi insieme con Android 17 (52274152881): 46 controlli su 49, due rossi del controllo e non dell'app (le parole scritte che stanno, per scelta, nelle ultime ricerche: ora il controllo dice la regola vera, `kept_nowhere`), il terzo una misura che la macchina lenta non ha fatto. Gli scontri risolti: sette (git li ricorda, rerere), più uno che git non vede, due `Moment` nello stesso pacchetto da due rami (`Kin.kt` ora ha `HomeNow`). L'aggiornamento dalla 0.8.0 pubblicata è giusto con Android 15 e 17 (sette casi su sette). Le squadre dei tre pezzi della ricerca finiscono i loro controlli:
  quando ognuna ha finito, i suoi ultimi commit si uniscono qui.
- **L'ultimo giro** (dalle 10:20, `nine-all-2.js`): uno cerca dove un pezzo rovina l'altro e fa le foto di tutto insieme (`feature/nine-together`), uno fa le cose piccole rimaste (`feature/nine-small`; l'elenco è nella scratchpad, `now/together09/da-fare.md`), due hanno riletto tutta la differenza dalla 0.8.1 (finiti alle 10:49; i loro punti in `feature/nine-read`), il direttore
  artistico e «chi ha appena aggiornato» guardano le foto (poi `feature/nine-seen`). Il coordinatore unisce ogni ramo man mano che finisce. La prima corsa intera, con Android 17: 52274633990 (`try/v0.9.0-both-17`); quella con Android 15 va lanciata su `try/v0.9.0-both`.
- **Quello che le due riletture hanno trovato e che ferma la versione**: con un'app di musica accesa Vai non apriva più il web (si corregge: le righe delle app non contano per Vai, come nella 0.8.1); una ricerca tenuta ridava il nome dello spazio privato nascosto; e la pagina del progetto dice ancora «quello che scrivi
  non viene salvato», nelle due lingue e anche in `docs/page-08`: le frasi nuove le mette il coordinatore quando la versione esce. Deciso anche: la scheda «Nuovo impegno» sta sopra le righe della musica.

**Le rifiniture** (dalle 03:30, `nine-finish.js`): dall'elenco di quello che i lettori della 0.8.0 hanno lasciato (`compiti/after-0.8.md`: 426 punti letti, 122 ancora veri) quattro squadre piccole prendono i più in vista, dopo che il direttore artistico ha deciso le misure:
`feature/nine-edit` (il meno che copre la prima lettera, l'editor), `feature/nine-sizes` («Oggi» e «Mese» a ogni misura), `feature/nine-words` (i testi della pagina Ricerca, la prima lettera appena aperta; nasce da `try/v0.9.0-both`), `feature/nine-colour` (il colore della foto, uguale su ogni telefono). Poi un revisore e il direttore artistico su tutto,
e un ramo solo, `feature/nine-finish`, che le mette insieme (il revisore non ha trovato niente da correggere, 07:16; il direttore artistico guarda ancora). Quello che resta si guarda dopo la 0.9.0. Il disegno delle misure è finito alle 04:27: «Oggi» e «Mese»
diventano una parte che si impagina da sé, come l'Agenda (un foglio dei bozzetti è stato mandato all'utente alle 04:30); da lì sono partite `nine-edit` e `nine-sizes`.
`nine-colour` ha finito alle 05:15 (20229576, 45 su 45 con Android 15 e con 17): una foto dà lo stesso colore su ogni telefono, e i temi scuri girati hanno un accento loro.
`nine-words` ha finito alle 06:01 (56a0b8a8, 49 su 49 con tutte e due): la pagina Ricerca su una riga o due per voce; un'app di musica che dice di no resta al suo posto, più
chiara (è la strada scelta, il commit è a sé: 361f7740); in ogni gruppo un tasto o un tocco tenuto oltre 4 secondi è un errore.

**Per farla uscire** (promessa all'utente per il 28 sera, fra le 18 e le 20 UTC): quando le squadre hanno finito, tutto in `try/v0.9.0-both`; l'elenco di F-Droid rifatto; `versionName` 0.9.0 e `docs/releases/v0.9.0.md` (il testo nuovo è nella scratchpad, `now/together09/v0.9.0.md`); le corse intere con Android 15 e 17; `release/v0.9.0`, la Release a mano, il link.

## Come si lavora

- L'utente lavora «in ultracode»: più agenti insieme (strumento Workflow), ogni lavoro riletto da chi non l'ha scritto prima di entrare
  in `main`, e quello che si vede guardato dal direttore artistico. A ogni agente si danno `compiti/comune.md`, il suo compito e quali
  note leggere. Il limite d'uso dell'abbonamento ha già fermato tutto tre volte (il 26 dicembre per più di un giorno): pochi agenti,
  compiti netti, commit e push almeno ogni 10 minuti («salva ogni 10 min il lavoro»).
- Le unioni in `main` le fa il coordinatore, dopo aver riletto il diff, con Build verde. I minuti di Actions non si contano (deciso
  dall'utente il 26 dicembre: il repository è pubblico).
- **Rilasci**: il token della sessione non può creare tag, Release, né cancellare rami (403). Si prepara `release/vX.Y.Z`, si lancia
  Release a mano (`actions/workflows/release.yml/dispatches`), poi l'utente pubblica dal link
  `https://github.com/SirioNero/myGlass/releases/new?tag=vX.Y.Z&target=release%2FvX.Y.Z&title=…`, senza il testo (`&body=…`): la pagina
  nasce vuota, e dopo `myGlass.apk` il workflow ci mette le novità da `docs/releases/vX.Y.Z.md`. Dopo: `bash
  .claude/compiti/check-release.sh vX.Y.Z` (vuole androguard), il ramo in `main`, `published published-photo` su `main`, `saved.sh
  vX.Y.Z` su un ramo suo. `versionCode` = maggiore*10000 + minore*100 + patch.
- La copia locale scarica i rami per nome, senza `ci/*` (foto e APK: 12 GB).
- Foto affiancate: `python3 .claude/compiti/sheet.py uscita.png larghezza-di-ogni-foto foto…` (serve Pillow).
- Un controllo della Preview che trascina deve lasciare il dito dove la regola guarda: è il dito, non il centro dell'app, a dire se
  un'app è fuori dal pannello di una cartella.

## Cosa ha deciso l'utente

- **Il vetro mette in rilievo qualcosa, dove serve**: «I vetri servono per mettere in rilievo qualcosa, dove serve.. no che ogni
  riquadro deve avere un vetro» (25 dicembre), dopo «Ci sono troppi vetri anche dove non servono».
- «Deve essere qualcosa di super migliorativo al livello di prestazioni e design». Priorità: fluidità e movimenti, poi più scelte.
- «L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile». «Attiva anche un subagente che guarda l'estetica di tutta
  l'app». «Che ci sia sempre un occhio artistico».
- «Anche i widget devono essere regolabili selezionando gli angoli o i lati e trascinando la loro dimensione, non regolando dei numeri».
- «myGlass deve avere una perfetta integrazione con app tipo Plancia, Home Assistant, app musicali, in modo che se cerco qualcosa la
  trova, trova la musica, file, contatti. È possibile anche messaggi?».
- «Quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con la ricerca di Mylab)»: tastiera aperta, e
  sullo schermo solo il campo e i risultati. myLab è un'altra sua applicazione, privata: come si comporta lì la ricerca è in
  `focus-mylab.md`. **Di quell'applicazione in questo repository, che è pubblico, non si scrive altro: né dove sta, né di cosa si
  occupa.**
- Gesto verso il basso sulla Home: resta la ricerca. Niente `EXPAND_STATUS_BAR`, non richiederlo.
- **Permessi**: sì a file e contatti (0.3.0), SMS e accesso alle notifiche (24 dicembre), tutti facoltativi e spenti finché non li
  accende; `ACCESS_HIDDEN_PROFILES`, che viene con lo spazio privato chiesto da lui; `INTERNET` solo per i risultati del web chiesti con
  un tocco (26 dicembre: «Sì, procedi»; poi «Togli duck duck go … o semplicemente fai mettere a mano all'utente quale motore di
  ricerca»); `READ_CALENDAR`, solo in lettura, per la ricerca e il widget Agenda (27 dicembre: «Sì fai chiedere permise di del calendario,
  così se cerco un impegno mi propone la scheda»). Nessun altro senza chiedere; mai chiavi nel repository o in chat.
- Sì alla libreria `androidx.media`, per cercare nelle app di musica; sì a lavorare nel repository di Plancia; una modifica sola in
  Xonos (che riconosca myGlass): per altro, chiedere.
- Le icone delle app da scaricare dentro l'APK, ognuna con la sua licenza (26 dicembre).
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono.

## Le altre sue app

- **Plancia** è `SirioNero/Home-Assistant-on-Gearslip` (pacchetto `it.plancia.ha`; non ha un CLAUDE.md): Home Assistant sullo schermo
  dell'auto; sul telefono ha le impostazioni e la porta per myGlass (`docs/SOURCES.md`). **Ogni push sul suo `main` pubblica subito una
  Release**: si lavora su un ramo, e a unire è l'utente. Ha una chiave sua (certificato `18ef3fc3…c836`); myGlass e myCar un'altra
  (`e477a479…cc31`): ognuna controlla pacchetto e certificato dell'altra nel codice. I rami che non sono di myGlass sono di altri
  lavori: non si toccano. Da dire all'utente se capita: una luce chiamata solo «Cancello» o «Garage» si comanda; se è il relè che apre,
  va chiamata «Relè cancello».
- **Xonos** è `SirioNero/MusicAssistantServer-on_Android` (`it.xonos.ma`; ha un CLAUDE.md lungo, che si legge per primo): ha un
  `MediaLibraryService` che sa cercare. Il ramo `claude/myglass-ricerca` (d3ae203) gli fa riconoscere myGlass, e aspetta la parte 4
  della ricerca: si unisce allora, alzando prima la sua versione, dal link `compare/main...claude/myglass-ricerca`. Da chiedergli
  allora: se chiude Xonos o myCar e sale in auto molto più tardi, il menu aspetta che il server si fermi e riparta.
- **myCar** (`SirioNero/MyCar`, pubblico, AGPL-3.0; il suo `CLAUDE.md` si legge per primo): le modifiche le scrive solo **Fable 5.2**, regola dell'utente per quel progetto; si lavora su un ramo `claude/…`, e a unire è lui.
  Adesso `claude/porta-myglass`, la porta per la ricerca di myGlass.

## Da chiedere all'utente, quando capita (niente ferma i lavori)

- Tre foto del telefono: la Home, la Home di sera col tema scuro, la pagina Misure dopo un po' d'uso. **I 582 MB di immagini visti con
  la 0.3.0 non sono né spiegati né riprodotti**: ora quella pagina dice dove vanno.
- Com'è andato «Aggiungi a schermata Home» in Vanadium (nell'emulatore, con Cromite, va).
- Quali app di musica usa oltre a Xonos.
- Se i widget di serie rinnovati gli piacciono (`RENEWS` in `widget/Stock.kt`, se no).
- In Plancia l'indirizzo di casa è `https` o `http`? Con `http` la casa nella ricerca resta spenta finché non accende un interruttore
  in Plancia che spiega il rischio.
- Pacchetti di icone; installare gli APK trovati dalla ricerca (`REQUEST_INSTALL_PACKAGES`).
- Una cosa della firma di Plancia, già detta: solo lui la può sistemare. Qui, in un file pubblico, non si scrive quale.

## Per dopo

- `house-on` su Android 17 conta un aggiornamento in più su una macchina lenta. I gruppi `search` (fino a 889 s), `sources-seen` (821 s),
  `house-trust` (728 s), `apps-widgets` e `apps-sizes` passano i 720 s di `ROOM`. La descrizione di `only` in `preview.yml` non nomina i
  gruppi nuovi. `whole_card()` può passare oltre il punto cercato, e `system-colours` resta «not seen».
- Con Android 15 la memoria nativa sale di 11-12 MB subito dopo la prima apertura di Aspetto: la causa si cerca con un dump dell'heap.
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste; altri widget di myGlass, tra cui uno «in riproduzione» e uno per la casa, nello stile di myGlass (passano dalle
  porte della ricerca dentro le app); «Disinstalla» trascinando; ordine delle app da scaricare.
- Rami già uniti o di prova: solo l'utente può cancellarli (facoltativo). Sono tutti quelli che non sono `main`, `release/…` e i rami
  nominati sopra come da unire.
