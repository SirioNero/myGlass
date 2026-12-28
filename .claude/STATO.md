# Stato del lavoro — per il coordinatore che riprende

Riscritto il 28 dicembre 2026, 07:05 UTC. Dice quello che è vero adesso: quando cambia si cambia, e la storia sta in git (quella
fino alla 0.7 è in questo file a e151306c).

## Da dove si riparte

**Il coordinamento è tornato alla prima sessione** (commit firmati `session_01DJSPDvKbqeokE6uhtcXkHa`) il 27 dicembre alle 15:25 UTC;
quella che aveva fatto uscire la 0.6.0 (`session_01SncfSqMVNNtWnfrpkCmHxP`) si era fermata alle 01:27. Un coordinatore alla volta: chi
riprende guarda prima chi ha scritto gli ultimi commit.

L'utente, il 27 dicembre: «Continua il progetto su My glass, dovrebbe mancare poco al rilascio della 0.7 poi parti con la 0.8. Che ci
sia sempre un occhio artistico».

### La 0.7.0

**Pubblicata dall'utente il 27 dicembre alle 19:05 UTC** dal ramo `release/v0.7.0` (d0e5f587), e finita: l'APK controllato con `check-release.sh` (versionCode 700, il
certificato di sempre, nessun permesso oltre a quelli di `apk_guard.txt`, 12,3 MB: sono 7,2 più della 0.6.0, 6,8 di icone delle app da scaricare), l'aggiornamento dalla
versione pubblicata provato (corsa 52158116483, i sette controlli verdi), quello che salva scritto tra i file dei test (`settings/0.7.0.json` e gli altri), il README
nuovo, i controlli dell'elenco (`fix/list-hands`): tutto in `main`.

**Il PIN dello spazio privato** (`space-pin`) è provato anche su un telefono appena acceso: la prima volta Android 15 lo chiede su una pagina sua, Android 17 mai. Con un dito
sulla tastiera del telefono nessuna prova l'ha visto (nell'emulatore i tasti di Android non si vedono nelle foto): l'utente lo sa. Un caso raro è in `difetti.md`.

### La 0.8.0

**Pubblicata dall'utente il 28 dicembre alle 06:26 UTC** (tag `v0.8.0` = a29a53ea, Release 52239365043 riuscita). Controllata: `check-release.sh` dice versionCode 800, il
certificato di sempre, i permessi attesi, il testo nella pagina; l'aggiornamento dalla versione pubblicata è giusto, sette controlli su sette, con Android 15 (52240113636) e 17
(52240134309). Quello che salva (`compiti/saved.sh v0.8.0`) è nelle prove, in `main`. È finita. `release/v0.8.0` non si tocca più: una correzione urgente è una 0.8.1, da lì.

**Le pagine su GitHub si rifanno** (richiesta dell'utente, 28 dicembre 06:29: «la presentazione su github, mettendo in risalto sì l'aspetto ma soprattutto la potenza della funzione di
ricerca e l'ottima integrazione con HA»; Plancia «come il ponte per HA», «mostrando gli esempi di MyCar e MyGlass», «in primis mycar piuttosto che gearslip», e il suo repository si
chiamerà **Plancia**). Workflow `pages.js` dalle 06:34, tutto con Opus 5.5: un direttore artistico per tutte e due, poi `docs/page-08` (myGlass) e `claude/pagina-ponte` (Plancia), riletture, ritocchi.
Poi: `docs/page-08` in `main` lo unisce il coordinatore; il nome del repository e «About» (testo e `topics`, di tutti e due) **li cambia l'utente** quando le pagine sono pronte, da GitHub nel browser
(Settings, «Repository name», Rename): da una sessione di Claude le impostazioni non si scrivono (403, provato il 28 dicembre). Dopo, una sessione lo riaggiunge col nome nuovo; la pagina di Plancia la unisce l'utente, perché ogni push sul suo `main` pubblica una versione. La 0.9.0 cambia la pagina di myGlass: all'unione
le sue righe vanno nel posto nuovo, nelle due lingue.

- **`fix/own-calendars`** (workflow `own-calendars.js`; d373529b, riletto dal coordinatore) esce con la **0.9.0**: chi ha un'app che tiene gli impegni per sé (Fossify Calendar,
  di serie) e nessun altro calendario non legge più «Niente in programma». Restano la rilettura, il direttore artistico e i ritocchi. All'unione: la frase
  aggiunta a `docs/releases/v0.8.0.md` va in `v0.9.0.md`; in `impegni.md` la frase su «Calendario locale» si corregge (cambiato una volta, i nuovi ci vanno da sé:
  52229726349; tolta Etar e riavviato il telefono il calendario resta: 52233210178); `calendarKeeper` e `EventApp` diventano una cosa sola.
- **La prova coi programmi veri** (dalle 06:25, workflow `baikal.js`): Baïkal, DAVx⁵, Fossify e jtx Board sul telefono, con almeno 6.000 impegni
  (`try/baikal-08` sulla 0.8.0, `try/baikal-09` sull'unione); Home Assistant vero collegato a Baïkal, con la porta di Plancia (`ci/try-baikal-house`). Poi il direttore artistico
  sui giorni pieni, le correzioni in `feature/nine-many`, una rilettura. Se la 0.8.0 per lui sbaglia qualcosa: una 0.8.1 da `release/v0.8.0`.

Il ramo è `release/v0.8.0` (a29a53ea), che è in `main` com'è, con un'unione sola (dee8b766):
`https://github.com/SirioNero/myGlass/releases/new?tag=v0.8.0&target=release%2Fv0.8.0&title=myGlass%200.8.0`. Il disegno è `compiti/design-0.8.md`, il piano e le domande
all'utente `compiti/release-0.8.md`. Se l'utente chiede una correzione prima di pubblicarla, il ramo va avanti (mai riscritto) e si rifanno solo i gruppi toccati.

**Le prove sul codice che esce** (5f4b05ec: dopo cambiano solo un'attesa nelle prove e il testo delle novità).
- Release con Android 15, tutto (52206067631, `try/v0.8.0-whole`): 254 giusti su 263, nessuna app caduta, nessun numero peggiore di quelli della 0.7.0. Gli altri: gli otto di `focus`, perché il file dell'emulatore è arrivato rovinato e non è mai partito, e `space-hidden`, che Android 15 non può fare (con Android 17 è verde).
- `focus` con Android 15 (52208711414, `try/v0.8.0-mend`): gli otto che mancavano, tutti giusti.
- Release con Android 17: tutto a 66b5947a (52199418196), 260 su 263; i tre `not seen` rifatti e giusti; i gruppi toccati dopo rifatti a 5f4b05ec (52206069856), 76 su 76, con
  l'aggiornamento dalla 0.7.0 (`published`, `published-photo`); `messages-seen space-pin` (52206840185) verde.
- Le app vere con Android 17 (52194391477): 21 su 21. Nel banco 1366 test.
- La Release a mano su `release/v0.8.0` (52209783880): riuscita. versionCode 800, il certificato di sempre, si installa sopra la 0.7.0, i permessi di `apk_guard.txt` (uno nuovo, il calendario); non pubblica niente.
- Tre direttori artistici sulle 569 foto finali e su quelle della release: può uscire, niente da correggere prima. Quello che resta per dopo (il meno che copre la prima lettera di
  «Oggi» mentre si modifica la Home, e altre piccolezze) si raccoglie in `compiti/after-0.8.md` con `eight-after.js`.

`main` con dentro la 0.8.0 compila (Build 52211941135). **Dopo la pubblicazione**: `compiti/check-release.sh v0.8.0`, `published published-photo` su `main`, `compiti/saved.sh v0.8.0`. L'elenco di quello che resta è `compiti/after-0.8.md`, vagliato.

Le scelte fatte nelle unioni: la mezza giornata che Aspetto mostra vale solo in Aspetto, il benvenuto ha quella del telefono; l'accento di un tema acceso
dalla foto vince su quello girato (`home/Stands.kt`); una cosa della Home dice le notifiche o cosa suona, mai tutte e due; nell'app amica il lettore da cui si
cerca è `Records` e quello che suona è `Player`; `notices_label` nomina messaggi, pallini, cosa suona; il PIN dello spazio privato si scrive coi tasti di una
tastiera (`write_pin`); quello che sta fra le righe della ricerca lo conta `arrivals` (`Groups.kt`); una cartella chiusa ha sempre il pallino e mai il numero, come le
raccolte (direttore artistico). `feature/last-home-menu` non si unisce: c'è già in un altro modo.

### La 0.9.0

**Le richieste nuove dell'utente** (28 dicembre, 06:45–06:53 UTC, dopo aver usato la 0.8.0), nel workflow `nine-user.js` dalle 06:55, tutto con Opus 5.5:
1. **La ricerca che ricorda**: chiusa per errore si ritrova com'era, e uno sceglie per quanto; sotto le app più usate, le ultime ricerche, «ben rappresentate, non brutte» (`feature/search-keeps`).
2. **Gli impegni**: quelli ancora da fare per primi, sotto una riga «Mostra gli appuntamenti passati» che apre l'elenco; se non ce n'è da fare, l'ultimo passato con «passato» in arancione, in evidenza (`feature/events-past`).
3. **La musica che si trova**: «non funziona (provato Spotify e Xonos)», e poi «in Spotify mi interessa di più» (`feature/music-found`). Spotify non lascia cercare dentro di sé alle altre app: si apre sui suoi risultati, e
   dentro myGlass rispondono i servizi che l'utente ha già aperto in **myCar**. Xonos: la modifica del 25 dicembre che gli fa conoscere myGlass (`claude/myglass-ricerca`) non è mai stata unita, l'ultima Xonos pubblicata è del 4 novembre; la squadra la prova col vero Music Assistant.
4. **«Ho rilevato myCar, vuoi che includa gli account registrati su myCar anche su myGlass?»**: brani e film cercati coi servizi di myCar, e una scheda in sovraimpressione, a fuoco, «nel modo più figo possibile»
   (`feature/found-app`). Deciso: gli accessi restano in myCar, che risponde solo a myGlass (stessa firma); a myGlass non arrivano cookie, token o password, né un permesso di rete in più. La porta di myCar sta
   sul ramo `claude/porta-myglass` di quel repository (workflow `mycar-door.js`, dalle 07:02; la sessione ci può scrivere dal 28 dicembre), e la unisce l'utente. **Lì le modifiche le scrive solo Fable 5.2**: è la regola dell'utente nel suo `CLAUDE.md`. Il patto fra le due app nasce in `now/mycar/patto.md` della scratchpad, poi va in `docs/SOURCES.md`.
5. **Per la 1.0.0**: la voce nella ricerca («attiva un timer», «dove è Caterina»), la strada più pulita. Studio e prova in `docs/voice-1.0`, `compiti/design-1.0-voice.md`. Da cui si parte: ascoltano le orecchie che ci sono già sul telefono, senza
   rete (il riconoscimento di myCar, o quello scelto in Android); la testa è la ricerca com'è; i timer vanno all'orologio del telefono, il resto a Home Assistant con Plancia. I permessi nuovi (microfono, sveglie) si chiedono allora.

L'utente, il 27 dicembre alle 19:12 UTC: quello che scrive diventa una nota o un impegno. Il piano e la strada consigliata (le note in Home Assistant con Plancia, gli
impegni nell'app calendario) sono in `compiti/release-0.9.md`; il disegno, fatto, in `compiti/design-0.9.md` (mandato all'utente alle 20:46 UTC: quello che ne dice vale più di quello che c'è scritto). Le fondamenta:
la porta di Plancia che scrive (`claude/myglass-note` in quel repository, 319b6f5, da unire dall'utente, perché pubblica una versione; il patto in `docs/notes-pact` qui, 8de34ec1) è finita, riletta e corretta; il giorno e l'ora scritti a parole
(`feature/written-dates`, df903a7c) sono finiti, riletti due volte e corretti; il disegno ha anche gli stati di una nota («forse scritta» e gli altri). La base è `try/v0.9.0-next` (1a203b3e): la 0.8.0 com'è uscita più quei due. Le due squadre delle righe nella ricerca (l'impegno, `feature/new-events`; la nota,
`feature/notes`) sono partite alle 00:18, con un secondo lettore delle date, e dalle 02:33 provano negli emulatori.

- **La nota** (`feature/notes`, 947b8c15) è finita, riletta, guardata e ritoccata (Build 52241092388; i sei gruppi verdi con Android 15 e 17). Quello che resta per l'unione è in `release-0.9.md`.
- **L'impegno** (`feature/new-events`) è alle ultime note; poi la sua rilettura.
- **Tutto quello che è finito è insieme in `try/v0.9.0-both`** (dalle 07:00 anche le rifiniture e `fix/own-calendars`; da lì partono le squadre delle richieste nuove), con gli scontri risolti: aggiungono righe negli stessi elenchi. Nell'unione il controllo `apps-work`
  torna nel suo gruppo, e la pagina Ricerca dice in una frase sola dove va quello che si scrive (`search_private`). Con Android 17 tutto giusto: 22 su 22, corsa 52228085982. Quando le
  squadre hanno finito parte `nine-together.js`: le due cose nella stessa ricerca.

**Le rifiniture** (dalle 03:30, `nine-finish.js`): dall'elenco di quello che i lettori della 0.8.0 hanno lasciato (`compiti/after-0.8.md`: 426 punti letti, 122 ancora veri) quattro squadre piccole prendono i più in vista, dopo che il direttore artistico ha deciso le misure:
`feature/nine-edit` (il meno che copre la prima lettera, l'editor), `feature/nine-sizes` («Oggi» e «Mese» a ogni misura), `feature/nine-words` (i testi della pagina Ricerca, la prima lettera appena aperta; nasce da `try/v0.9.0-both`), `feature/nine-colour` (il colore della foto, uguale su ogni telefono). Poi un revisore e il direttore artistico su tutto,
e un ramo solo, `feature/nine-finish`, che le mette insieme. Quello che resta si guarda dopo la 0.9.0. Il disegno delle misure è finito alle 04:27: «Oggi» e «Mese»
diventano una parte che si impagina da sé, come l'Agenda (un foglio dei bozzetti è stato mandato all'utente alle 04:30); da lì sono partite `nine-edit` e `nine-sizes`.
`nine-colour` ha finito alle 05:15 (20229576, 45 su 45 con Android 15 e con 17): una foto dà lo stesso colore su ogni telefono, e i temi scuri girati hanno un accento loro.
`nine-words` ha finito alle 06:01 (56a0b8a8, 49 su 49 con tutte e due): la pagina Ricerca su una riga o due per voce; un'app di musica che dice di no resta al suo posto, più
chiara (è la strada scelta, il commit è a sé: 361f7740); in ogni gruppo un tasto o un tocco tenuto oltre 4 secondi è un errore.

**Per farla uscire**: quando le squadre hanno finito, tutto in `try/v0.9.0-both`; le foto delle novità una accanto all'altra (`nine-together.js`); `versionName` 0.9.0 e `docs/releases/v0.9.0.md`; le corse intere con Android 15 e 17; `release/v0.9.0`, la Release a mano, il link.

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
- **myCar** (`SirioNero/MyCar`) si legge soltanto.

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
