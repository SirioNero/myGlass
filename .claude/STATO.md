# Stato del lavoro — per il coordinatore che riprende

Riscritto il 28 dicembre 2026, 17:42 UTC. Dice quello che è vero adesso: quando cambia si cambia, e la storia sta in git (quella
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

### La 0.8.1

**Pubblicata dall'utente il 28 dicembre alle 13:17 UTC** (`release/v0.8.1` = tag `v0.8.1` = 1853e6c1, Release 52303119915, l'APK sulla pagina alle 13:33): `check-release.sh` senza sorprese (certificato di sempre, i permessi della 0.8.0), in `main`.
`docs/releases/v0.8.1.md` dice cosa c'è: Spotify si apre sui suoi risultati, un'app di musica lenta è aspettata, un giorno pieno detto tutto, «Nessun calendario», «Oggi» e «Mese» a ogni misura, il meno, il colore della foto. Com'è stata provata, corsa per corsa, è in questo file a cf396092.
L'aggiornamento dalla 0.8.1 pubblicata è giusto, 7 casi su 7: verso `main` con Android 15 (52305904668) e verso la 0.9.0 con Android 17 (52305907625). Quello che salva è fra i file dei test.
Resta quello che l'utente dice di Spotify: se non si apre sui risultati, si cambia una riga sola di `RESULTS_AT`.

### Le pagine su GitHub

Richiesta dell'utente (28 dicembre, 06:29): «la presentazione su github, mettendo in risalto sì l'aspetto ma soprattutto la potenza della funzione di ricerca e l'ottima integrazione con HA»; Plancia «come il ponte
per HA», «mostrando gli esempi di MyCar e MyGlass», «in primis mycar piuttosto che gearslip», e il suo repository si chiamerà **Plancia**. Workflow `pages.js` dalle 06:34, tutto con Opus 5.5. **myGlass: finita e in `main`** dalle 11:26 (80a10ebd): `README.md` in inglese e
`README.it.md` in italiano, con quattordici foto nuove dalla Preview su `try/page-shots`, un ramo da tenere (lo nomina `rilascio.md`). Il link a Plancia ha il nome nuovo del repository.
**Plancia: finita, unita dall'utente alle 13:18 UTC** (d61ebcc4: la pagina nuova e la porta che scrive negli elenchi), pubblicata come **0.1.65** (stesso certificato e stessi permessi della 0.1.46), e il repository rinominato dall'utente **`SirioNero/Plancia`**: GitHub manda il nome vecchio al nuovo. Alle 17:15 UTC è uscita la **0.1.68** (081e7966), fatta in un'altra sessione: la licenza AGPL-3.0 e l'APK consigliato, `Plancia-release.apk`; il codice è quello della 0.1.65.
Ogni push sul suo `main` pubblica una versione, quindi a unire resta sempre l'utente; da una sessione di Claude le impostazioni non si scrivono (403), e «About» dei due repository li mette l'utente. Le righe della 0.9.0 sono già nella pagina dell'unione, nelle due lingue: le note vogliono Plancia 0.1.65 o più nuova.

### La 0.9.0

(Com'è nata, ramo per ramo e corsa per corsa, è in questo file a 7f684094.)

**Le richieste dell'utente**: il 27 dicembre alle 19:12 UTC, quello che scrive diventa una nota o un impegno (piano `compiti/release-0.9.md`, disegno `compiti/design-0.9.md`); il 28 dalle 06:45, dopo aver usato la 0.8.0, le cinque cose qui sotto. Tutto fatto con Opus 5.5 e
tutto nell'unione **`try/v0.9.0-both`**, che ha già `versionName` 0.9.0 e `docs/releases/v0.9.0.md`:
1. **La ricerca che ricorda**: chiusa per errore si ritrova com'era, e uno sceglie per quanto; sotto le app più usate, le ultime ricerche.
2. **Gli impegni**: quelli da fare per primi, sotto la riga «Mostra gli appuntamenti passati»; se non ce n'è da fare, l'ultimo passato con «Passato» in arancione.
3. **La musica che si trova**: «in Spotify mi interessa di più» (di Xonos). Spotify non lascia cercare dentro di sé alle altre app: si apre sui suoi risultati, e dentro myGlass rispondono i servizi che l'utente ha già aperto in myCar.
4. **«Ho rilevato myCar…»**: la scheda in sovraimpressione, a fuoco (`search/Kin.kt`, `Family.kt`, `FamilyCard.kt`), e le canzoni chieste alla porta di myCar (`CarSongs.kt`). Gli accessi restano in myCar, che risponde solo a myGlass (stessa firma).
5. **Per la 1.0.0**: la voce nella ricerca. Studiata e provata: `compiti/design-1.0-voice.md`. **Il primo pezzo, «la testa», che non vuole permessi**, è su `feature/voice-words`, da `release/v0.9.0` (`voice-head.js`): il disegno è finito (`compiti/design-1.0-head.md` su quel ramo), si scrive dalle 17:18: «dov'è …», «accendi …», «timer di 10 minuti», «sveglia alle 7», scritti o detti. Le orecchie dopo, chiedendo prima i due permessi (microfono, sveglie).

**Le prove vere, tutte buone**: Baïkal, DAVx⁵ e Fossify con 6.608 impegni; Home Assistant e Baïkal con le note (`ci/try-baikal-house`); la myCar vera con le pagine vere dei servizi (`ci/try-mycar-songs`, 17 su 17 con Android 15 e 17: a freddo le canzoni in 7-13 secondi); Xonos e Music Assistant veri con la myGlass firmata (`ci/try-music-nine`).
L'aggiornamento dalla 0.8.1 pubblicata è giusto; la Release a mano (52306193226) pure: firma di sempre, versionCode 900. Le riletture di tutta la differenza dicono «può uscire»; i due direttori artistici anche, dopo i ritocchi qui sotto.

**Cosa manca** (alle 16:38 UTC): l'unione è a **bf1ee64c** (`try/v0.9.0-both`), con dentro tutto. Il codice dell'app è fermo ad **a709a397**: sopra ci sono solo controlli corretti e note. Le quattro correzioni piccole di oggi pomeriggio ci sono: `feature/nine-last` (la nota in dubbio che al 130% e al 150% perdeva «in Home Assistant»; l'interruttore di myCar accanto al suo nome),
`feature/car-icons` (il riposo di un'icona di myCar comincia solo da una risposta vuota dopo 10 s), `feature/note-gap` (la nota a 20 dp dal gruppo che ha altre righe), `feature/nine-seen-page` (quello che una riga di una pagina dice sotto il titolo va a capo a righe pari). Compilazione e test passano. Le corse:
- **le due intere** su 90e62f43, **finite senza nessun FAIL**: 52322562103 (`try/v0.9.0-final`, Android 15: 344 ok, 4 `not seen`) e 52322565729 (`try/v0.9.0-final-17`: 346 ok, 2 `not seen`), nove macchine per una (`inputs[machines]`, `prove.md`);
- **i gruppi toccati da quello che è venuto dopo**, su a709a397: 52329150490 (`try/v0.9.0-last`, Android 15) e 52329154849 (`try/v0.9.0-last-17`), finite, con i soli rossi spiegati qui sotto;
- **i controlli corretti**, tutti verdi: `jot jot-seen` su 86b2b2b2 (52332163046, 52332166638); `car-songs-bad` su ab25f845 (52336472801); `focus jot` su bf1ee64c con Android 15 (52338101461) e 17 (52338105086);
- `look shape-seen` con Android 17 (52333911175, `try/v0.9.0-look-17`): verdi, per guardare le altre pagine con le righe pari.

**Rossi già spiegati, tutti della prova e corretti nell'unione**: `jot-scrolled` (su un emulatore lento il dito che si muove vale per tenuto giù, e apriva il menu di un'app), `focus-scrolls` «not seen» (la ricerca si riapriva con le sue parole, e la misura non riconosceva una riga sfumata al bordo), `car-stop` con Android 15 (l'app amica rispondeva da sé dopo 9 s, prima della lettera). `together-order` «not seen» nella corsa intera con Android 15: lo schermo di quell'emulatore non si leggeva («On the screen: nothing»); sul codice che esce è verde con 15 e 17. `resize-moves` «not seen» lì pure (l'emulatore non ha preso l'ultima cella; verde con Android 17, e quel codice non è cambiato dalla 0.8.1): rifatto da solo sul codice che esce, verde (corsa 52347320716, 8 su 8). `space-hidden` è solo da Android 16. I due ultimi direttori artistici, sulle foto di a709a397: **«può uscire»**, niente da correggere (quello che lasciano è nei punti 67-73 di `after-0.9.md`). **`release/v0.9.0` = bf1ee64c** dalle 16:43, e la Release a mano **52339738469** è riuscita (versionCode 900, certificato di sempre, permessi uguali a `apk_guard.txt`, non pubblica niente). I tre controlli corretti sono verdi: `car-songs-bad` 52336472801, `focus jot` 52338101461 (15) e 52338105086 (17). **Tutto verde: i link della 0.9.0 e di Xonos sono stati mandati all'utente alle 17:44 UTC.** Quando pubblica: si lasciano libere le macchine, poi `check-release.sh v0.9.0`, l'unione in `main` (provata: nessun conflitto), la Preview `published published-photo` su `main`, `saved.sh v0.9.0` sul ramo `feature/saved-0.9` (lo script è già pronto lì, provato sul codice della 0.9.0), le foto nuove della pagina (`page-09.js`).
Il testo è nella scratchpad, `now/final09/stasera.md`: myGlass, poi Xonos, poi (se vuole) myCar.

**Le altre due app, da pubblicare dall'utente**:
- **Xonos 0.1.60** (`claude/myglass-ricerca` = **e68bcd3** dalle 17:27, con dentro `servizi` e `attesa`): le canzoni al primo tocco e solo canzoni; e quando Music Assistant è appena partito aspetta Spotify, fino a 10 s per chi chiede come la 0.9.0, 5 s per la 0.8. **Va insieme alla 0.9.0** (serve anche alla 0.8.1). Riletta tre volte da chi non l'ha scritta: niente da correggere. Compila, F-Droid e Server MA verdi su quel commit; provato con la myGlass firmata: servizi pronti dopo 7 s, 3 brani su 3 con Android 15 e 17 (corsa 52337213111). Sul ramo del link le stesse corse girano di nuovo (52347551630, 52347551660, 52347551608, e le foto 52347551672).
  Quello che viene dopo è la 0.1.61. Da guardare sul telefono vero, coi log: quanto ci mette Spotify a caricarsi («aspettato N ms»); se `ALL` scade spesso, il tempo si allunga in myGlass, non in Xonos.
- **myCar**: la porta per myGlass sta in **`release/v0.8.5-alpha2`** (versionCode 61), dove **un altro coordinatore**, quello di myCar, unisce `release/v0.8.4-alpha` (anteprime delle notifiche e Roger) sopra `release/v0.8.5-alpha` (a5fbab94, riletta). Detto dall'utente il 28 dicembre alle 16:40 UTC: **da qui non si prepara un'altra 0.8.5-alpha2, si parte da quel ramo**, e il link lo dà chi la prepara. A 03cd063d il codice della porta è identico a quello provato (guardato file per file). **Lì le modifiche le scrive solo Fable 5.2**, regola dell'utente nel suo `CLAUDE.md`. Le canzoni di Spotify vengono dalla sua pagina web, col suo accesso: cosa ne dicono le regole di Spotify si dice all'utente, e sceglie lui.
  La strada ufficiale (Web API, Premium, un Client ID suo) sta dietro lo stesso patto, dopo. Spotify è già collegato al suo Music Assistant, sul telefono (lo dice il `CLAUDE.md` di Xonos): non si chiede più.
- Quello che la 0.9.0 lascia per dopo è in `compiti/after-0.9.md`; quello della 0.8.0 in `after-0.8.md`.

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
  accende; `ACCESS_HIDDEN_PROFILES`, che viene con lo spazio privato chiesto dall'utente; `INTERNET` solo per i risultati del web chiesti con
  un tocco (26 dicembre: «Sì, procedi»; poi «Togli duck duck go … o semplicemente fai mettere a mano all'utente quale motore di
  ricerca»); `READ_CALENDAR`, solo in lettura, per la ricerca e il widget Agenda (27 dicembre: «Sì fai chiedere permise di del calendario,
  così se cerco un impegno mi propone la scheda»). Nessun altro senza chiedere; mai chiavi nel repository o in chat.
- Sì alla libreria `androidx.media`, per cercare nelle app di musica; sì a lavorare nel repository di Plancia; una modifica sola in
  Xonos (che riconosca myGlass): per altro, chiedere.
- Le icone delle app da scaricare dentro l'APK, ognuna con la sua licenza (26 dicembre).
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono.

## Le altre sue app

- **Plancia** è `SirioNero/Plancia` (fino al 28 dicembre 2026 `Home-Assistant-on-Gearslip`; pacchetto `it.plancia.ha`; non ha un CLAUDE.md): Home Assistant sullo schermo
  dell'auto; sul telefono ha le impostazioni e la porta per myGlass (`docs/SOURCES.md`). **Ogni push sul suo `main` pubblica subito una
  Release**: si lavora su un ramo, e a unire è l'utente. Ha una chiave sua (certificato `18ef3fc3…c836`); myGlass e myCar un'altra
  (`e477a479…cc31`): ognuna controlla pacchetto e certificato dell'altra nel codice. I rami che non sono di myGlass sono di altri
  lavori: non si toccano. Da dire all'utente se capita: una luce chiamata solo «Cancello» o «Garage» si comanda; se è il relè che apre,
  va chiamata «Relè cancello».
- **Xonos** è `SirioNero/MusicAssistantServer-on_Android` (`it.xonos.ma`; ha un CLAUDE.md lungo, che si legge per primo): ha un
  `MediaLibraryService` che sa cercare. Il ramo di myGlass lì è `claude/myglass-ricerca`; ogni push sul suo `main` pubblica, quindi a unire è
  l'utente, dal link `compare/main...claude/myglass-ricerca`, e la versione si alza prima a mano. Da chiedergli allora: se chiude Xonos
  o myCar e sale in auto molto più tardi, il menu aspetta che il server si fermi e riparta.
- **myCar** (`SirioNero/MyCar`, pubblico, AGPL-3.0; il suo `CLAUDE.md` si legge per primo): le modifiche le scrive solo **Fable 5.2**, regola dell'utente per quel progetto; si lavora su un ramo `claude/…`, e a unire è lui.
  La porta per la ricerca di myGlass è in `release/v0.8.5-alpha2`, preparata dal coordinatore di myCar.

## Da chiedere all'utente, quando capita (niente ferma i lavori)

- Tre foto del telefono: la Home, la Home di sera col tema scuro, la pagina Misure dopo un po' d'uso. **I 582 MB di immagini visti con
  la 0.3.0 non sono né spiegati né riprodotti**: ora quella pagina dice dove vanno.
- Com'è andato «Aggiungi a schermata Home» in Vanadium (nell'emulatore, con Cromite, va).
- Quali app di musica usa oltre a Xonos.
- Se i widget di serie rinnovati gli piacciono (`RENEWS` in `widget/Stock.kt`, se no).
- In Plancia l'indirizzo di casa è `https` o `http`? Con `http` la casa nella ricerca resta spenta finché non accende un interruttore
  in Plancia che spiega il rischio.
- Pacchetti di icone; installare gli APK trovati dalla ricerca (`REQUEST_INSTALL_PACKAGES`).
- Una cosa della firma di Plancia, già detta: solo l'utente la può sistemare. Qui, in un file pubblico, non si scrive quale.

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
