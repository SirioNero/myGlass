# Stato del lavoro — per il coordinatore che riprende

Riscritto il 28 dicembre 2026, 18:20 UTC, quando l'utente ha chiesto di passare a un nuovo coordinatore. Dice quello che è vero adesso: quando
cambia si cambia, e la storia sta in git (la 0.7 fino a e151306c, la 0.8 a 68e93e6f, la 0.9 corsa per corsa a e29a3e73).

## Da dove si riparte

**Un coordinatore alla volta.** Dalle 18:30 UTC del 28 dicembre è quello dei commit firmati `session_01SncfSqiDYyCw5s3UwnTBm3`. Quello di prima
(`session_01DJSPDvKbqeokE6uhtcXkHa`) ha fermato le sue squadre alle 18:10 UTC e non scrive più: il lavoro è tutto sui rami. Chi riprende guarda prima chi ha scritto gli ultimi commit, poi va in quest'ordine:

1. ~~Chiudere la 0.9.0~~: fatto (qui sotto).
2. **Quello che l'utente dice della 0.9.0** appena la usa: viene prima di tutto. Un guasto esce con una 0.9.1, da `release/v0.9.0`.
   **Detto il 29 dicembre, 06:20 UTC**, con myGlass 0.9.0 e myCar 0.8.5-alpha sul telefono: «la ricerca non funziona bene passando per myCar, va come in
   timeout, non è veloce. È istantanea senza passare per myCar, e poi non è come la immaginavo, pensavo che passando per myCar venissero i risultati
   direttamente sotto»; alla domanda «dopo il tocco su “Cerca in Spotify” i brani arrivano tardi o non arriva niente?», «Non arriva nulla». E della voce:
   «per l'inglese non ci sono problemi penso, ma con l'italiano su myCar non va bene». Letto (wf_1cbef062-574, tre letture e tre smentite):
   - **I brani**: **confermato** (wf_c97a4bab-715, corse 52475745321 e 52482562000 su `ci/try-mycar-songs`): con myCar in italiano 6 ricerche su 6
     senza brani, in inglese 18 su 19 con 10 brani in 2-5 s. Due cause nella porta di myCar: in italiano Spotify scrive i link «/intl-it/track/…»
     e `read.js` prende solo «/track/» e «/artist/»; con 0 righe, l'iframe reCAPTCHA che la pagina ha sempre gli fa chiudere con no_answer dopo
     2,4 s. Il testo per il coordinatore di myCar è `note/per-mycar.md`, dato all'utente. Intanto: myCar in inglese, o Spotify al posto di myCar
     nella pagina «Ricerca». In myGlass, **nella 1.0, senza 0.9.1** (l'utente, qui sotto): «Tutti i risultati in Spotify» già dal tocco, un secondo tocco che
     non ricomincia, l'attesa che dice myCar, e per il `no_answer` della porta una frase vera invece di «non ha risposto in tempo». **In
     `main`** (4c112d2b, 29 dicembre 14:55 UTC): «Chiedo a Spotify con myCar…», «myCar non ha trovato risposta in Spotify», «myCar non ha
     risposto in tempo».
   - **La voce di myCar**: in italiano scrive solo Parakeet multilingue (640 MB), quasi mai già caricato; Kroko sa solo l'inglese. Testo per il suo
     coordinatore; per l'utente, scaricare Parakeet multilingue o usare Whisper col riconoscimento del telefono.
   - **La voce di myGlass** (1.0): ascolta col riconoscimento scelto in Android (Whisper da F-Droid, «small» o «base», lingua Italiano; o Parakeetype).
     Da fare nelle orecchie, dopo le due squadre: dire la lingua al riconoscimento (`EXTRA_LANGUAGE`), più modi di dire («Puoi…», «Mi metti…»,
     «Ehi…»), messaggi chiari quando non ascolta, via le frasi che Whisper inventa nel silenzio. L'utente ha detto sì (qui sotto). La lingua e i
     modi di dire si scrivono dopo che l'orologio e le orecchie sono in `main`, perché toccano i loro file.
3. ~~I lavori che aspettano~~ (`compiti/next-1.0.md`, cinque): tutti nella 1.0.0. Quello che è rimasto di piccolo è in `compiti/after-0.9.md` e qui sotto, «Per dopo».
4. **Quello che l'utente dice della 1.0.0** appena la usa: viene prima di tutto. Un guasto esce con una 1.0.1, da `release/v1.0.0`.

### Le squadre di adesso (31 dicembre, 12:55 UTC)

Nessuna al lavoro: la 1.0.0 è uscita e chiusa (qui sotto, «Cosa è uscito»). Quando ci sono squadre, ognuna sul suo ramo (Workflow; il lavoro non
spinto va su `ci/saved-…` ogni 8 minuti), e nessuna unisce in `main`: lo fa il coordinatore.
- **La testa della voce** (`feature/voice-words`, next-1.0 n. 1): **in `main`** (8aef702d, 29 dicembre 08:37 UTC; Build 52483302969 verde), con
  `SET_ALARM`. Prima: Build 52474795424 verde e Preview 52475644049 (15) e 52475646726 (17) con 17 ok a 5dd27888, riletta e guardata tre volte.
- **Timer e sveglie come si dicono** (`feature/voice-clock`, da `main` 8aef702d): **in `main`** (0bdac633, 29 dicembre 18:44 UTC): la sveglia
  di notte che prende la prima che viene, con «Stanotte» sulla scheda (sì dell'utente, qui sotto); il timer detto come la sveglia («mettimi un
  timer…», «set me a timer…»); «set an alarm for 7» e «sveglia per le 7»; le durate dette («un quarto d'ora», «an hour and a quarter», «2h 30m»);
  via le parole gentili dai titoli degli impegni; «and» legato nella riga inglese dell'orologio; le domande che chiedono una sveglia; le frasi come
  le scrive Whisper, con la loro scheda e mai un impegno accanto. Prima: unito con le orecchie (625e57e6: in `HeldWordsTest` le due parti intere),
  Build 52580243795 verde e Preview 52580402264 (15) e 52580414358 (17) con 35 ok a 1060eea3; con i gruppi delle orecchie a 27cc981d, 52565249185
  (45 ok) e 52565252772 (44 ok, e `voice-themes` di nuovo da solo, 52571234720: ok); riletto e guardato cinque volte: «si può unire».
- **La voce in italiano** (`feature/voice-italian`, da `main` 0bdac633; wf_06e455ec-a0e): **in `main`** (7ed64f98, 30 dicembre 01:57 UTC):
  la lingua detta al riconoscimento (`EXTRA_LANGUAGE`, «it-IT», «en-US»); quello che una voce dice prima («Ehi», «Senti», «Ok», «Hey») e le
  domande («Mi accendi…?», «Sai dov'è…?»); i minuti dopo le ore solo dove chiudono la frase, o prima di «circa» e delle parole gentili; i quarti
  italiani non dopo «in»; la riga della nota tolta sotto una frase della casa capita dalla testa solo con la casa accesa. Prima: a 3a366cf4 (e306239d
  ha solo una nota in più), con `main` dentro, Build 52644994095 verde e Preview 52644682297 (15) e 52649114072 (17) con 45 ok; riletta e
  guardata tre volte: «si può unire». Il punto 5 resta com'è («Allora sveglia alle 7» senza virgola è un impegno; il direttore artistico: va
  bene). I tre punti facoltativi del revisore sono in «Per dopo».
- **I ritocchi dei risultati al 200%** (`feature/results-touches`, da `main` 15303901; wf_e52b6c4b-901): **in `main`** (f9cba3c2, 30 dicembre
  04:09 UTC): il numero legato alla sua unità nelle righe che ripetono quello che è scritto; il taglio di `short()` all'ultimo spazio; al 200%
  l'inizio del campo che sfuma (il direttore artistico ha scelto il bordo che sfuma, non la prima lettera intera); «web» non da solo in «Mostra
  risultati dal web». Prima: a 2bbe4ca4, con `main` cf34db01 dentro (la voce in italiano), Build 52660483377 verde e Preview 52661370864 (15) e
  52661380655 (17) con 161 ok; i gruppi della voce in italiano che mancavano (`voice-more`, `voice-said`, `voice-said-seen`, sui gemelli di
  `feature/voice-italian` portati a 2bbe4ca4) 52673290062 (15) e 52673292609 (17) con 10 ok; riletti e guardati tre volte: «si può unire».
- **I numeri coi trattini** (`feature/results-touches` di nuovo, da `main` f9cba3c2; wf_4288af91-0d7): **in `main`** (5a3f277f, 30 dicembre
  06:50 UTC): si lega alla parola dopo solo un numero intero di quattro cifre al più, contate anche prima di un punto, una virgola, i due punti,
  una barra o un trattino («555-123-4567 tomorrow», «2026-12-30 dentista» e «COVID-19 sintomi» vanno a capo allo spazio); il meno col suo numero;
  dopo una lettera e un apostrofo una cifra sola («l'8 marzo» legato, «dell'11 settembre» no); il segno di un'unità col suo numero («750 €», «20 %»,
  «180 °C»). Prima: a d0a17ae0, con `main` e8ea64fa dentro, Build 52688532513 verde e Preview 52688634184 (15) e 52688643031 (17) con 54 ok;
  riletti e guardati due volte: «si può unire». **Il secondo giro** (stesso workflow): **in `main`** (b9a89230, 30 dicembre 09:00 UTC) e nella 1.0: un numero si lega
  solo a una parola di dieci lettere al più, e solo se numero, spazio e parola sono 13 segni al più («android 17 aggiornamento» va a capo fra le
  parole); il segno dei soldi prima del numero va col numero («€ 50»). Prima: Build 52703003151 verde a 402c5ed6, Preview 52701993811 (15) e
  52702003804 (17) a 1ffaf6aa, lo stesso codice, con 54 ok; riletto e guardato: «si può unire». I punti piccoli rimasti (una parola con
  l'apostrofo dopo un numero, «alle 17 dall'ortopedico»; «rata 350 € 24 mesi»; «in Note» che sparisce dal titolo della riga di Note quando al
  200% le servono quattro righe) sono per dopo la 1.0.
- **La pagina su GitHub per la 1.0** (`feature/page-1.0`, n. 4; wf_6018dd26-553, wf_407dde7e-502 e wf_081392e6-d01): **in `main`** (d6214c52,
  30 dicembre 05:49 UTC), senza più «Una delle prime versioni» (sì dell'utente, qui sotto). Le foto finali vengono dalla Preview 52673819048 (17)
  ad aa0bceef, col codice della 1.0 di allora (2bbe4ca4): sei gruppi `readme-…` ok (`page-search-it` rifatto da solo una volta, per il cursore);
  «cuci» invece di «cuc», così quel fotogramma viene come «kit»; nelle foto della voce la riga del web si ferma fra due parole. Build 52686507133
  verde a 775cd048; rilette e guardate tre volte, le foto finali tre volte ancora: «si può unire». Le note dicono che i sei gruppi sono in
  `main` dalla 1.0.0, e il foglio di `readme-photos.py` ha ogni fotogramma delle animazioni.
- **Le note della 1.0** (`design/notes-1.0`, da `main` 52a2e4e7; wf_0b63a3a9-381 e wf_05ddd9bc-1f0; sui rami `design/**` la Build non
  parte): `docs/releases/v1.0.0.md` **pronte** a 26d29fe5, in italiano e in inglese come la 0.9.0, rilette contro il codice di 2bbe4ca4 e
  guardate dopo l'ultimo passo: «si può usare così». Con «Mi spegni la luce?», il sì nella scheda «Ho trovato myCar», nella riga «Tutto il
  giorno» quello che dura tutto il giorno o di più una volta cominciato, il campo che sfuma, e sotto «Nuovo impegno» gli impegni di quel giorno
  con quel nome. Sono su `release/v1.0.0`.
- **Le orecchie** (`feature/voice-ears`, nato da `feature/voice-words`, n. 2): **in `main`** (6fa3ebbb, 29 dicembre 16:20 UTC): il microfono
  nel campo, `RECORD_AUDIO` chiesto solo accendendo «Voce», «Come cerchi» in cima alla pagina «Ricerca», l'amica che finge di sentire; cosa fare
  con gli errori 9 (anche quando è l'app che ascolta a non avere il microfono), 12 e 13, con «Apri» che porta dove si sistema («Language &
  region» da Android 17, con «Voice input» dentro «Speech»); via le frasi che Whisper inventa nel silenzio. Prima: Build 52552584457 verde e
  Preview 52553685168 (15) e 52553698437 (17) con 19 ok a d4d91649, con `main` dentro; le corse intere dei suoi gruppi 52516149762 e 52516161242,
  48 ok; riletta e guardata tre volte: «si può unire».
- **I brani con myCar** (`feature/songs-help`, wf_dd56790f-9dd): **in `main`** (4c112d2b, 29 dicembre 14:55 UTC). Prima: Build 52537820526
  verde, Preview 52538130056 (15) e 52538143928 (17) con 33 ok a 17d67eff; riletto e guardato due volte: «si può unire».
- **Le giornate piene** (`feature/full-days`, n. 3): dal disegno di `design-full-days.md` (1784272a), con le due scelte a cui l'utente ha detto sì
  (qui sotto). **In `main`** (1b9fb891, 29 dicembre 11:52 UTC; Build 52514809140 verde). Prima: a c45179b5, con `main` dentro, Build 52502001773 verde, Preview 52502047061
  (15) con 45 ok e 52502058418 (17) con 44 ok e `plan-card` «not seen» (da solo di nuovo, 52508606116: 5 ok); riletta e guardata tre volte prima
  di `main` e una dopo: «si può unire». La freccia del conto cresce con le lettere anche nella riga «Tutto il giorno».
- **La pagina «Ricerca» e la scheda «Ho trovato myCar»** (`feature/search-page`, n. 5, prima parte): **in `main`** (0563a105, 29 dicembre 09:42 UTC;
  Build 52493571441 verde). Prima: 46 gruppi verdi a ea20c061 (178 ok con 15 e con 17), 27 a 4c2ad185, e Preview 52484763709 (15) e 52484779168 (17)
  a 84a0f988; riletta e guardata tre volte. La scheda in Chiaro sopra una foto scura è chiara, come dice il §2 del disegno (la tavola la mostrava
  scura): il direttore artistico l'ha tenuta così.
**L'ordine.** In `main` tutto quello che va nella 1.0: le orecchie (6fa3ebbb), l'orologio (0bdac633), la voce in italiano (7ed64f98), i
ritocchi (f9cba3c2), la pagina (d6214c52) e i numeri (5a3f277f e b9a89230). **La 1.0.0 è uscita** (qui sotto, «Cosa è uscito»): `release/v1.0.0`
a 4716effe, cioè d82425c8 (da `main` 5a3f277f, con `versionName` 1.0.0 e le note di 26d29fe5) più `main` b9a89230, il secondo giro sui numeri.
- Preview intera a d82425c8. Con 15 (52697984645, su `release/v1.0.0`) 401 ok e `space-hidden` «not seen», che con Android 15 non si può
  vedere; con 17 (52697987349, sul gemello `try/v1.0.0-17`) 400 ok; `crash.txt` vuoto in tutte e due. Al primo giro quattro FAIL dell'emulatore
  sotto carico, ok quando sono stati rifatti: `keep-locked` e `music-files` (15; anche su `try/v1.0.0-again`), `together-order` (17; anche su
  `try/v1.0.0-again-17`) e `voice-recent` (17). `focus-scrolls` e `house-people`, «not seen» con 17, ok di nuovo a 4716effe (52717796297).
- Il secondo giro sui numeri ha le sue corse sullo stesso codice (qui sopra).
- I sei gruppi `readme-…` con 17 a 4716effe (52716818345, su `try/v1.0.0-page`): 6 ok. Rifatte con `readme-photos.py`, 17 foto su 18 sono
  uguali al byte a `docs/screenshots`; `home-dark-en` cambia al più di 19 livelli nel vetro in basso, uguale a vedersi: le foto restano quelle.
  A d82425c8 (52697989517) erano uguali tutte e 18.
- Build 52716786767 verde e Release a mano 52716821668 verde, a 4716effe.

Il link è stato dato all'utente il 30 dicembre alle 09:30 UTC. Dopo la pubblicazione: `check-release.sh v1.0.0` fatto, `release/v1.0.0` in
`main` (ee1138e1), `published published-photo` su `main` fatto, `saved.sh v1.0.0` in `main` (qui sotto, «Cosa è uscito»).

**Risposta dell'utente, 29 dicembre 20:15 UTC** («Sì, toglila» a «Con la 1.0, tolgo "Una delle prime versioni" dalla pagina su GitHub?»): in
«A che punto è» la pagina dice «Ogni versione si prova su telefoni virtuali con Android 15 e 17, poi si usa su un telefono vero con GrapheneOS.
Fatto con l'aiuto di Claude.», e così in inglese.

**Risposte dell'utente, 29 dicembre 06:00 UTC** («Ok» a «Giornate piene e sveglia di notte: va bene come ti consiglio?»):
- **La sveglia di notte**: con 1, 2 o 3 e niente che dica mattina o pomeriggio, la sveglia prende **la prima che viene**, le 3 o le 15: «svegliami
  alle 3» alle 23 dà le 03:00, alle 10 le 15:00. Solo per la sveglia: un impegno alle 3 resta alle 15. Si scrive su `feature/voice-clock`, con le prove e
  `design-1.0-head.md` (riga «da 1 a 3 pomeriggio»).
- **Le giornate piene**: nella ricerca la riga «Tutto il giorno» sta sopra la scheda; nel widget solo i nomi e «+N».

**Risposte dell'utente, 29 dicembre 12:05 UTC** («Ok» a «Metto i miglioramenti dei brani nella 1.0 invece di fare una 0.9.1, e la voce di myGlass come ti
ho scritto: va bene?»):
- **Niente 0.9.1**: il guasto dei brani è in myCar; quello che myGlass fa da parte sua va nella 1.0 (`feature/songs-help`).
- **La voce di myGlass**, come gli è stato scritto alle 07:29 UTC: dirà al riconoscimento che si parla italiano; capirà più modi di dire, come «Puoi
  accendere…» o «Mi metti la sveglia…»; dirà chiaro cosa manca quando non sente; scarterà le frasi che Whisper a volte inventa nel silenzio. Le ultime due
  le fanno già le orecchie (wf_5f021eea-087); le prime due vengono dopo l'orologio e le orecchie.

### Cosa è uscito

- **myGlass 1.0.0**, pubblicata dall'utente il 30 dicembre alle 11:10 UTC (tag `v1.0.0` = 4716effe = `release/v1.0.0`; Release 52737688186, che ha messo
  `myGlass.apk` e il testo di `docs/releases/v1.0.0.md`, 12.247 caratteri); detto al coordinatore il 31 dicembre alle 12:00 UTC («Pubblicata»). In `main`
  dal 31 dicembre alle 12:11 UTC (ee1138e1, Build 52962342456 verde). `check-release.sh` senza sorprese: versionCode 10000, il certificato di sempre
  (`e477a479…cc31`), dei permessi solo `RECORD_AUDIO` e `SET_ALARM` più della 0.9.0, i due del sì dell'utente; SHA-256 `cc50813c…609e`, lo stesso APK
  della Release di prova 52716821668. L'aggiornamento dalla 1.0.0 pubblicata: `published published-photo` 52962426857 (`main`, Android 15) e 52962435233
  (`try/v1.0.0-out-17`, Android 17), 7 ok ciascuna («From v1.0.0»), `crash.txt` vuoto. Quello che la 1.0.0 salva, per i test: `feature/saved-1.0`
  in `main` (973cecd4, 31 dicembre 12:50 UTC; Build 52965478857 verde a 30e7ee8f, 1830 test), coi valori di `voice` e `listenAtOnce` in `Saved.kt`,
  la Home dalla corsa su `main` e `BackupTest` che sa che una copia della 1.0.0 porta la voce e «ascolta subito». Riletto da chi non l'ha scritto
  (wf_8ec95da1-860), che ha rifatto i quattro file uguali al byte. Da una copia su un altro telefono la voce torna accesa, ma Android chiede di
  nuovo il microfono.
- **myGlass 0.9.0**, pubblicata dall'utente il 28 dicembre alle 18:06 UTC (`release/v0.9.0` = tag `v0.9.0` = bf1ee64c, Release 52354411850), l'APK sulla pagina alle
  18:12, in `main` dalle 18:07 (9211150c). `check-release.sh` senza sorprese: versionCode 900, certificato di sempre, gli stessi permessi della 0.8.1, e lo
  SHA-256 è quello dell'APK provato prima (`20f70095…6639`). Cosa c'è: `docs/releases/v0.9.0.md`. Le due prove intere (346 e 344 giusti) senza un errore.
- **Xonos 0.1.60**, unita dall'utente alle 18:07 UTC (`main` 151a5f63): la pubblica la corsa 52354623794. Se è riuscita: la Release v0.1.60 ha `Xonos.apk`, certificato
  `18ef3fc3…c836`. Le canzoni al primo tocco, e l'attesa di Spotify quando Music Assistant è appena partito.
- **Plancia 0.1.68** (081e7966, 17:15 UTC): il codice della 0.1.65 (la porta che scrive negli elenchi), con la licenza AGPL-3.0 e l'APK consigliato.
- **myCar 0.8.5-alpha**, pubblicata dall'utente come pre-release (detto il 29 dicembre alle 06:10 UTC): tag `v0.8.5-alpha` = a49b86ef = `release/v0.8.5-alpha2`,
  che contiene la porta per myGlass di `release/v0.8.5-alpha` (a5fbab94), con anteprime, Roger, microfono e la nuova Home. La prepara **un altro coordinatore**,
  quello di myCar. Guardato da qui l'APK della pagina (`myCar-release.apk`, SHA-256 `59ba8587…3ed1`): 0.8.5-alpha, versionCode 61, il certificato di myGlass
  (`e477a479…cc31`), la porta `GlassDoor` con l'azione `io.github.sirionero.myglass.MEDIA` e il patto 1, quello di `CAR_PACT`: myGlass 0.9.0 la vede. Con le
  due sul telefono si prova per davvero la scheda «Ho trovato myCar» e i brani sotto «Cerca “…” in Spotify».

### La 0.9.0 è chiusa (28 dicembre, 18:55 UTC)

- **L'aggiornamento dalla 0.9.0 pubblicata**: le due Preview coi gruppi `published published-photo`, 52355638388 (`main`, Android 15) e 52355642480
  (`try/v0.9.0-out-17`, Android 17), hanno tutte le righe `ok` («From v0.9.0») e `crash.txt` vuoto.
- **Quello che la 0.9.0 salva, per i test**: `feature/saved-0.9` è in `main` (fa3a0106), con `0.9.0-home.json` dalla corsa su `main` e `BackupTest` che sa che una
  copia della 0.9.0 porta anche dove vanno le note, quanto si tiene una ricerca e i giorni delle ultime ricerche (`noted`). Riletto da chi non l'ha scritto.
- **Xonos 0.1.60**: la Release c'è dalle 18:20, con `Xonos.apk` (pacchetto `it.xonos.ma`, 0.1.60, certificato `18ef3fc3…c836`).

### Cosa sa l'utente, e cosa gli si è chiesto

Gli è stato scritto (17:49 UTC): i link; che le canzoni di Spotify dentro myGlass passano da myCar, che le legge dalla pagina web di Spotify, cosa che le regole di Spotify non
permettono, e decide l'utente se usarle; di scegliere in Fossify il calendario di DAVx⁵ al primo impegno nuovo; che DAVx⁵ porta solo gli ultimi 90 giorni; che per le note in Home
Assistant ci sono tre passi, da scrivergli quando vuole:
1. Baïkal, pagina admin: «Users and resources», «Calendars» del suo utente, «Add calendar», nome «Note», spunta «Todos», «Save changes».
2. Home Assistant: «Impostazioni», «Dispositivi e servizi», «Aggiungi integrazione», «CalDAV»: l'indirizzo di Baïkal con `/dav.php/` in fondo, e il suo utente.
3. Plancia: «myGlass può scrivere nei tuoi elenchi». myGlass, pagina «Ricerca»: «Scrivi le note in», «Note». (Un elenco qualunque di Home Assistant va bene: basta questo passo.)

**Aspetta una sua risposta**: con la vera app di Spotify, «Apri Spotify e cerca» si apre già sui risultati? Qui non si può provare. Se no, si mette
`https://open.spotify.com/search/%s` per primo in `RESULTS_AT`: una riga di dati.

## Gli strumenti

Sul ramo **`design/coordinator-tools`** (solo script, non si unisce mai) c'è quello che il coordinatore di prima si era fatto: chi sta lavorando e cosa ha detto, le macchine occupate, le
corse che finiscono, le foto di una corsa, il banco che compila tutta l'app e lancia i test qui in cinque minuti, senza Actions (`now/bench-f`), e gli script delle squadre
(`launch/`). Come si mettono nella propria scratchpad lo dice il suo `README.md`: provato da zero, due
minuti e mezzo per compilare tutta l'app e fare quattro classi di test.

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
  così se cerco un impegno mi propone la scheda»). **`RECORD_AUDIO` e `SET_ALARM`, per la voce della 1.0** (28 dicembre,
  18:10 UTC: «si aggiungi i permessi», alla domanda se aggiungere il microfono e «imposta sveglie» per timer e sveglie): entrano col codice che li usa
  (`compiti/next-1.0.md`, punti 1 e 2). `SET_ALARM` è in `feature/voice-words`, `RECORD_AUDIO` andrà in `feature/voice-ears`; in `main` non ancora. Nessun altro senza chiedere; mai chiavi nel repository o in chat.
- Sì alla libreria `androidx.media`, per cercare nelle app di musica; sì a lavorare nel repository di Plancia; in Xonos quello che serve alla
  ricerca di myGlass: per altro, chiedere. Di musica usa Spotify, che gli interessa di più, e Xonos (28 dicembre).
- Le icone delle app da scaricare dentro l'APK, ognuna con la sua licenza (26 dicembre).
- Vuole risposte brevi, in italiano semplice: non è tecnico e usa il telefono.
- **La pagina «Ricerca» della 1.0.0** (28 dicembre, 19:35 UTC, visto il foglio di oggi accanto al disegno nuovo: «Va bene così»): «Cosa trova» in sette righe che si
  aprono e dicono cosa trova e cosa no, e la voce in cima. Il disegno è `.claude/compiti/design-search-page.md` su `feature/search-page`.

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
- **myCar** (`SirioNero/MyCar`, pubblico, AGPL-3.0; il suo `CLAUDE.md` si legge per primo): le modifiche le scrive solo **Fable 5.2**, regola dell'utente per quel progetto; si lavora su un ramo `claude/…`, e a unire è l'utente.
  La porta per la ricerca di myGlass è uscita con myCar 0.8.5-alpha (pre-release del 29 dicembre, `release/v0.8.5-alpha2`).

## Da chiedere all'utente, quando capita (niente ferma i lavori)

- Tre foto del telefono: la Home, la Home di sera col tema scuro, la pagina Misure dopo un po' d'uso. **I 582 MB di immagini visti con
  la 0.3.0 non sono né spiegati né riprodotti**: ora quella pagina dice dove vanno.
- Com'è andato «Aggiungi a schermata Home» in Vanadium (nell'emulatore, con Cromite, va).
- Se i widget di serie rinnovati gli piacciono (`RENEWS` in `widget/Stock.kt`, se no).
- In Plancia l'indirizzo di casa è `https` o `http`? Con `http` la casa nella ricerca resta spenta finché non accende un interruttore
  in Plancia che spiega il rischio.
- Pacchetti di icone; installare gli APK trovati dalla ricerca (`REQUEST_INSTALL_PACKAGES`).
- Una cosa della firma di Plancia, già detta: solo l'utente la può sistemare. Qui, in un file pubblico, non si scrive quale.

## Per dopo

- Dalla voce in italiano (30 dicembre, il revisore): `WrittenSpeedTest` tiene appena (una `closes()` che riscorre il resto senza copie lo passa);
  dopo «e venti» le parole che chiudono una sveglia non chiudono i minuti («Svegliami tra un'ora e venti allora» non dà niente, nessuna scheda
  sbagliata); senza virgola una parola gentile dopo «circa», con «Timer e sveglie» spento, dà «Nuovo impegno: Svegliami circa grazie». Sul
  telefono vero: che Whisper, ora che gli si chiede l'italiano, scriva in italiano anche con «auto» nelle sue impostazioni.
- Dalla pagina «Ricerca» (29 dicembre): al 200% i titoli e gli artisti dei brani si tagliano con «…»; una foto della pagina chiusa al 200% su uno
  schermo stretto (`wm density` 500 e 540, cioè 345 e 320 dp) per vedere i casi che oggi si calcolano; in codice, un nome tenuto unito che non entra
  nella sua riga lasciato libero invece che spezzato dentro una parola; «Scrivi le note in» con un nome di 9-10 lettere a 320 dp.
- Dalle giornate piene (29 dicembre): sotto la scheda di un impegno nuovo scritto («dentista oggi alle 15») le righe del calendario non si rifanno da
  sole quando un impegno comincia o finisce (`Planner.find`, `next` è null; `Search.kt`, `planned()`). Nelle note: `prove.md` 283-284 conta 87 gruppi
  e 67 che aspettano (ora 90 e 70); `impegni.md` 239 dice la freccia di 18 dp (ora cresce fino a 27); `prove-controlli.md` 709 ha i tempi di
  `events-beyond` di prima (ora 183 s con 15 e 224 con 17). La foto di fine controllo `events-beyond.png` è nera: dopo `start_with(first)` non si
  aspetta la Home. `plan-card` con Android 17 va e viene (FAIL sul ramo dell'orologio, «not seen» sulle giornate): `words()` taglia a 30 lettere,
  e il messaggio di `plan_card` dovrebbe dire il testo intero del campo. I rami `feature/full-days-17-try` e il suo `ci/…` si possono cancellare.
- Dai brani con myCar (29 dicembre): `car-songs` con Android 15 ha preso 774 s, sopra i 720 (`car-rows` vuole circa 115 s dal 28 dicembre): da
  dividere. Sul telefono vero: «Tutti i risultati in Spotify» mentre si aspetta apre `spotify:search:…`; se Spotify lo apre sui risultati o su una
  ricerca vuota non si è potuto provare. La frase del `no_answer` con un nome lungo («…in SoundCloud») al 200% può andare su tre righe: non
  fotografata.

- Dalle orecchie (29 dicembre): `voice-more` con Android 17 ha preso 728 s, sopra i 720: se cresce va diviso. A 320 dp coi caratteri al 200%
  le etichette lunghe accanto ad «Apri» («“Autorizzazioni”,», «“Permissions”,», «“Microphone”,») si spezzano dentro la parola (c'era già):
  il pulsante sotto la frase quando non c'è posto, o la soglia di 360 dp scritta in `pagine.md`. In inglese a 360 dp al 200% «then» resta solo su
  una riga nelle frasi «deaf» e «stuck»: il direttore artistico lo lascia; «tap “Permissions”, “Microphone”, then “Allow only while using the
  app”» lo toglierebbe. Già in `main`: nei risultati al 200% «Mostra risultati dal web» lascia «web» da solo sull'ultima riga.

- Dall'orologio (29 dicembre): «Attiva un timer di 2h 30m.» detto tiene il punto finale nel campo, perché `Hearing.kt` legge «m.» come
  un'iniziale (la scheda è giusta; Whisper non scrive le unità così). Con Android 17 `voice-themes` è caduto una volta («not seen»: uiautomator
  non vedeva niente su un emulatore lento), da solo di nuovo ok. Oltre i 720 s: con 15 `plan` 756 s, `head-house` 783 s, `head` 769 s,
  `head-seen-more` 777 s; con 17 `head-seen-more` 742 s. La scheda inglese di notte («Tonight, at 3:00 AM») non ha una foto. «TMoble», l'app
  della SIM dell'emulatore, a volte compare nella Home con 15. I rami `feature/voice-clock-17-try` e il suo `ci/…` si possono cancellare.

- Dalla pagina su GitHub (29 dicembre): in inglese la ricerca scrive la data «Tuesday 29 December» (`events/Events.kt` 387 e 395, «EEEE d
  MMMM» fisso), mentre la Home scrive «MONDAY DECEMBER 28». Nel campo, «Cerca app e altro» comincia circa 3 dp più a destra del testo scritto;
  nell'animazione della voce il testo si sposta un poco tra il primo e il secondo fotogramma (c'era già nella 0.8.0). I rami
  `feature/page-1.0-try` e il suo `ci/…` si possono cancellare.

- Dai ritocchi dei risultati e dai numeri (30 dicembre; nella 1.0.0 non fermavano niente): dentro le virgolette una parolina può restare a fine
  riga («Scrivi “comprare il / latte” in Note», c'era già al 100%); una parola con l'apostrofo dopo un numero non si tiene («alle 17
  dall'ortopedico»); in «rata 350 € 24 mesi» il segno dopo il numero si lega anche al numero dopo; al 200%, quando la riga di Note vuole quattro
  righe, «in Note» sparisce dal titolo; un numero corto prima di una parola lunga non entra a 320 dp («“300 chilometri”», scritto in
  `ricerca.md`); «10.000 passi» non si tiene più. Sul telefono vero: l'inizio del campo che sfuma mentre le parole scorrono.
- In `Saved.kt` i gruppi nuovi della ricerca non hanno un valore diverso da quello con cui cominciano (Plan, Listen, Watch e Jot della 0.9.0, Clock
  della 1.0.0): se li si vuole coperti, `.with(Group.Clock, false)` in `Saved.kt` e in `BackupTest` (`heard`), e si rifà lo zip con `saved.sh`.
- `house-on` su Android 17 conta un aggiornamento in più su una macchina lenta. I gruppi `search` (fino a 889 s), `sources-seen` (821 s),
  `house-trust` (728 s), `apps-widgets` e `apps-sizes` passano i 720 s di `ROOM`. La descrizione di `only` in `preview.yml` non nomina i
  gruppi nuovi. `whole_card()` può passare oltre il punto cercato, e `system-colours` resta «not seen».
- Con Android 15 la memoria nativa sale di 11-12 MB subito dopo la prima apertura di Aspetto: la causa si cerca con un dump dell'heap.
- `release.sh` scarica due volte l'APK precedente. `apps/Apps.kt`: il nome in cache non ha `edition`.
- Idee: app nascoste; altri widget di myGlass, tra cui uno «in riproduzione» e uno per la casa, nello stile di myGlass (passano dalle
  porte della ricerca dentro le app); «Disinstalla» trascinando; ordine delle app da scaricare.
- Rami già uniti o di prova: solo l'utente può cancellarli (facoltativo). Sono tutti quelli che non sono `main`, `release/…` e i rami
  nominati sopra come da unire.
