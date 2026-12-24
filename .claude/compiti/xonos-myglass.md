# Compito per Xonos: riconoscere myGlass

L'utente ha detto sì a questa modifica, e solo a questa, il 24 dicembre 2026 ("Ok" a "posso fare una piccola modifica anche
a Xonos, perché riconosca myGlass?"). Il progetto intero è in `.claude/compiti/ricerca-progetto.md` (repository di myGlass).

Serve prima di accendere "Cerca in Xonos" sul telefono; non blocca altro.

**Dove sei.** Repository `SirioNero/MusicAssistantServer-on_Android`, clone in `/home/user/musicassistantserver-on_android`. **Leggi per primo tutto il suo `CLAUDE.md`**: codice, commenti, commit e log in italiano; ramo `claude/…` (qui `claude/myglass-ricerca`); mai spingere su `main` (ogni push lì che cambia l'app pubblica una Release); niente pull request; il log passa da `data/Logged.kt` e non porta mai le parole cercate; si compila solo con GitHub Actions; all'utente si dà il link per unire. Le correzioni al motore vanno portate anche in myCar: non toccare myCar, scrivilo nel resoconto.

**Perché.** myGlass, la Home dello stesso autore, cercherà dentro Xonos quando l'utente tocca "Cerca in Xonos". Oggi Xonos prende per un'auto chiunque la interroghi da fuori: tiene acceso il server finché quello è collegato (`playback/PlaybackService.kt` r. 364-373 e 677-683), segna un "viaggio in auto" nel diario (r. 381-389 e 696-699), sveglia il server sul telefono (r. 484), e tiene ogni ricerca in una mappa che non svuota mai (r. 99 e 744).

**Cosa deve fare.**
1. Riconoscere myGlass: pacchetto esattamente `io.github.sirionero.myglass` e certificato `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31`, con `hasSigningCertificate`, come `data/AccountProvider.kt` r. 60 fa per myCar. Mai `.dev`. **Nessuna scorciatoia nel debug** (`data/MyCarBridge.kt` r. 191 ne ha una: qui no). **Verifica per prima cosa** da dove viene `ControllerInfo.packageName` per un browser vecchio stile nella versione di media3 che Xonos usa: se è controllato contro l'uid, basta; se no, parti da `ControllerInfo.uid` e chiedi a `PackageManager` i pacchetti di quell'uid. Scrivi cosa hai trovato.
2. Per myGlass: niente viaggio in auto; il server acceso solo per il tempo della domanda (guarda cosa offre `Keeper`: un bisogno corto suo, non `Need.CAR` tenuto); la ricerca risponde come a chiunque.
3. La mappa `searches`: si svuota. Una voce se ne va quando è stata servita o quando quel browser si scollega, e non ce ne sono mai più di quattro.
4. myGlass non riceve niente più di un estraneo. Nessun componente nuovo esportato.

**Prove.** Quello che si può sul banco JVM di `tools/` (la regola "chi è myGlass", la mappa che si svuota). Sul telefono, dall'utente: dopo una ricerca da myGlass il diario non ha un viaggio in auto, e il server si ferma.

**Consegna.** Ramo e commit; file per file in una riga; le corse coi loro esiti; cosa va portato in myCar; cosa non è stato provato; il link per unire. La versione la alza chi pubblica.

**Fuori da questo compito**: fare di Xonos una fonte del patto di myGlass. Va chiesto all'utente.