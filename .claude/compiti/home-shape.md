# Compito: la forma della Home, a scelta (per la 0.4.0)

Sei lo sviluppatore di myGlass. Leggi prima
`.claude/compiti/comune.md` (regole comuni), `CLAUDE.md` (tutto: regole, com'è fatto,
Build) e `.claude/agents/sviluppo.md`.

- Ramo: `feature/home-shape`, da `origin/main` (le cartelle ci sono già dentro). Lavori nel tuo worktree, solo su quel ramo.
- Tuoi: `home/HomeLayout.kt`, `home/HomeScreen.kt`, `home/HomeState.kt`, `home/Landing.kt`, `home/Library.kt` (solo le
  colonne), `ui/LookScreen.kt` e i file nuovi che le servono, `Settings.kt`, `ReadSettings.kt`, `Backup.kt`, i punti di
  `widget/Gallery.kt`, `search/Results.kt`, `MainActivity.kt`, `guest/` dove si contano le celle. La versione, il README,
  `apps/`, `home/TileMenu.kt` no (ci lavora un altro ramo, `feature/pins`).

## Perché

Il giudizio dell'utente sulla prima versione: "si può cambiare poco: decisamente sì", e myGlass "tanto più limitante" del
launcher di serie, che ha almeno la griglia a scelta. Oggi la griglia è 4×6 con quattro posti nel dock (`COLS`, `ROWS`,
`DOCK`), la misura delle icone la decide myGlass, e le pagine non si toccano: una in più compare solo in modifica, quelle
vuote si chiudono da sole.

## Cosa deve vedere e poter fare

1. **Griglia**: colonne da 3 a 6, righe da 4 a 8, posti nel dock da 3 a 6. Cambiandola niente si perde: ogni cosa resta
   dov'è se ci sta, se no trova il posto più vicino (sulla stessa pagina, poi sulle altre), e un widget più largo della
   griglia nuova si stringe, se può (`Wants`), o prende tutta la larghezza. Tornando alla misura di prima, se nel frattempo
   non si è spostato niente, la Home è quella di prima. Quello che non sta più nel dock va sulla Home, non sparisce.
2. **Icone**: la misura, dal 70 al 130% di quella che myGlass sceglierebbe, senza che si tocchino o coprano i nomi. **Nomi**:
   la grandezza (tre passi), e se ci sono anche nel dock.
3. **Si vede mentre si sceglie.** Le scelte stanno in Aspetto, in una scheda "Griglia" (`Fold` o `Card`, come le altre),
   con un disegno piccolo e vero della Home (la pagina che si ha davanti, coi colori e il vetro del tema) che cambia sotto
   le dita; la Home si rifà quando il dito si alza. Ci si arriva anche da "Modifica Home".
4. **Pagine.** In modifica, le pagine si vedono tutte insieme, piccole: se ne aggiunge una, se ne sposta una tra le altre
   trascinandola, se ne toglie una (vuota subito; se ha qualcosa prima chiede, e dice dove va quello che c'è), e si sceglie
   quella che apre il tasto Home. Una pagina vuota aggiunta a mano resta, finché non la si toglie.
5. **Bloccata**: un interruttore che ferma spostamenti e rimozioni per sbaglio. Il menu di un'icona resta, senza le voci che
   cambierebbero la Home, e dice perché.
6. **TalkBack**: ogni scelta dice il suo valore; spostare una pagina si può anche senza trascinare.

## Dati

- Le costanti diventano una misura della Home che sta nelle impostazioni, con i valori di oggi se il campo non c'è:
  `settings.json` di tutte le versioni pubblicate si rilegge intero e la Home resta identica (il gruppo `published` lo guarda).
- Una copia ("Tutto in un file") fatta con una griglia si rimette con quella griglia; `sound()` accetta solo misure che
  esistono. Una versione vecchia che legge una Home 5×7: guarda cosa farebbe la 0.3.0 e scrivilo.
- La griglia in cui sta ogni misura non è più una costante per chi la usa: passala, non leggerla da un oggetto globale.
- I conti (cosa va dove cambiando misura, ritorno alla misura di prima, pagine spostate e tolte, misura delle icone) sono
  puri, in `home/`, con test: anche uno che prova tutte le griglie con una Home piena e controlla che niente si perda, niente
  si copra e niente resti fuori.

## Prestazioni

Come nel resto dell'app ("Perché mentre qualcosa si muove…" in CLAUDE.md). Con 6×8 le icone di vetro su una pagina sono il
doppio di oggi: guarda quanti pannelli si disegnano (`GlassCount`) mentre l'elenco si apre e una pagina gira, e se crescono
in proporzione dillo nel resoconto con i numeri. Il disegno piccolo in Aspetto non è una seconda Home composta: è un disegno.

## Prove

- Build verde sul ramo; test puri per ogni regola.
- Preview della release: controlli nei gruppi che hanno posto (`timings.txt`) o in un gruppo nuovo `shape`: la griglia
  cambiata da Aspetto è sulla Home, con tutto quello che c'era, e tornando indietro è identica; un widget di un'altra app
  resta suo e sa la misura nuova; il dock da 6 e da 3; una pagina aggiunta, spostata, tolta; il blocco; dopo un force-stop e
  una copia rimessa. Le impostazioni nuove vanno in `CHOSEN`. Foto: 3×4, 5×7 e 6×8 su Chiaro, Scuro e Carta, icone colorate e
  di vetro, la più grande e la più piccola; Aspetto; le pagine insieme.
- **Guarda le foto con Read**, una per una, con l'occhio di chi deve dire "è meglio del launcher di prima": allineamenti,
  nomi tagliati, icone che si toccano, il dock.
- Aggiorna `CLAUDE.md`; togli dai prossimi passi quello che hai fatto.

## Come lavorare

Commit piccoli, uno per modifica logica, e push quando compila. Comincia dai dati (la misura al posto delle costanti, senza
che cambi niente alla vista), poi griglia e icone, poi le pagine, poi il blocco. Se una scelta di design è dubbia scegli tu la
più semplice che resta bella, e scrivila nel resoconto. Se dopo un paio d'ore non sei in fondo, fermati a un punto che sta in
piedi (1-3 senza il 4) e consegna quello. Se trovi un difetto fuori dal compito non correggerlo: segnalalo.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse di Actions coi loro esiti; quali foto
guardare; cosa non hai potuto provare e cosa va provato sul telefono vero.
