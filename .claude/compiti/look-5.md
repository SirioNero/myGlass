# Compito: un tema scuro sopra una foto, e gli ultimi disordini

> **Dal coordinatore, 26 dicembre, 00:25 UTC, per chi corregge `feature/dark-veil`.** Ho letto tutto il codice fino a 5137526a e guardato gli
> otto fogli: la sera è molto più pulita, la regola in un punto solo (`veilOver`) va bene così.
> - **La ricerca a tutto schermo adesso è in `main`** (a91bd228). Unendolo, i cinque file che si toccano sono già risolti in
>   `/tmp/claude-0/s/152947695241/scratchpad/dark-veil/focus-next/` (`CLAUDE.md`, `CoverTest.kt`, `PlaneTest.kt`, `Theme.kt`, `preview.sh`):
>   si guardano, non si copiano a occhi chiusi, perché tutti e due i rami possono essere andati avanti. In `home/Library.kt` chi chiama
>   `darkBehind` legge `cover` e `tint` dal `Veil`. Del `README.md` si tiene quello di `main`. Dopo l'unione vanno riguardate le foto
>   della ricerca di sera (`turned-*-focus*`, `focus-dark*`), che nessuno ha ancora visto col velo nuovo.
> - **Azzurro o bianco** (il tema Chiaro sopra una foto scura, 497e81f9): **resta l'azzurro**. Col bianco, nella notte con la lampada,
>   l'anello della batteria restava blu scuro e non si leggeva; e una Home dove tutto è bianco è più spenta di quella che l'utente
>   ha scelto. Si torna al bianco solo se il direttore artistico porta una foto in cui l'azzurro è peggio, e allora si scrive qui sotto.
> - `feature/undo` e `feature/small-looks` toccano `home/SizeFrame.kt`, `home/GuestTile.kt` e `ui/LookScreen.kt`: a unirli pensa chi fa
>   `feature/small-things`, dopo. Qui non serve fare niente.
>
> **00:32 UTC, dopo il direttore artistico.** Ho guardato le sue prove (`/tmp/claude-0/s/152947695241/scratchpad/art-veil/out/pair-all3.png` e
> `crop-all3.png`: la sera com'è, con l'ombra corretta, con tutte e tre le correzioni). **A1, A2 e A3 si fanno tutte e tre**, come le propone:
> - **A1 è la più importante**: sopra una foto l'ombra è nera e mai più profonda di 0,12, che è quella di Chiaro. Una funzione sola
>   (`overPhoto()` o come si chiamerà), usata da `Settings.readable` e da `WallpaperEditor`, che oggi scrivono la stessa riga due volte.
> - **A2**: su una Home scura il filo tutto intorno è almeno quanto quello che si vede in Chiaro (0,255 dopo `rim`).
> - **A3**: sopra una foto un tema scuro ha le placche quasi grigie della Home girata; `Settings.iconPlates` le conosce, o a ogni ritorno
>   le icone sarebbero da rifare (`memory-away` e `memory-follow` lo guardano). `feature/real-apps-fixes` cambia le soglie in
>   `theme/Plates.kt`: qui si tocca solo di che colore è la placca, non quando c'è.
> - **L'azzurro è deciso**, anche da lui. Per la stessa ragione, se costa poco (tre righe di dati): un `turnedAccent` anche per Carta,
>   Duna e Alba, la tinta del loro accento schiarita fino alla stessa luce dell'azzurro (luminanza 0,45). Da cui partire: `#FF9482`,
>   `#F0A071`, `#FF8FBB`. Valgono i test che ci sono per ogni tema che ne ha uno; di Carta c'è la foto (`turned-paper*`): se lì è peggio
>   del bianco si lascia il bianco, e si scrive qui.
> - Di quello che lascia per dopo: i nomi sopra una zona dell'altra luce li sistema `feature/small-looks`; l'editor sopra una foto a mezza
>   luce resta scritto in `estetica.md`. Il resto no.
> - Dopo le correzioni si rifanno le foto della sera (`look` di debug) e si guardano accanto a quelle del giorno, con gli stessi punti che
>   ha misurato lui: tra i due widget, sotto Batteria e sotto «Cerca» la luce della sera deve stare entro il 5% di quella del giorno.
>
> **00:47 UTC, dopo il revisore del codice.** Niente che blocchi. Delle sue quattro:
> - **R1 si corregge, con A1-A3**: è proprio la sera dell'utente («Segui il telefono»), e il foglio che lampeggia è quello che si voleva
>   togliere. Come propone lui: `Standing.on` sa se il tema nuovo ha un velo, e la lastra che c'è già resta un velo finché non arriva il
>   conto nuovo. Test in `StandTest` da Chiaro a Scuro **e ritorno** sulla stessa foto, che senza la correzione cade. Se costa poco, nel
>   debug anche due o tre foto prese subito dopo `cmd uimode night yes` (e `no`) con «Segui il telefono» sopra una foto: solo da guardare.
> - **R2 si fa** (una lista sola in `inkOver`, i due commenti).
> - **R3 si fa se la foto è più bella**: la tessera piena sotto un'icona di vetro colorata vale su ogni velo e non solo sulla Home girata, che
>   è anche una regola più semplice da dire. Prima e dopo di `veil-monokai-folder.png`; `PlaneTest` chiede 2,1 anche lì.
> - **R4 resta scritta** in `estetica.md` coi suoi numeri: riguarda foto molto accese, e il conto cambierebbe anche le Home girate, che
>   sono già giuste.
> - Le novità in `docs/releases/v0.6.0.md` le scrive chi unisce le cose piccole: qui no.
> - Cambiando le placche si rifanno anche `memory` e `memory-long`. Prima delle ultime corse si unisce `origin/main`.

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md`, `CLAUDE.md` (il vetro sopra una foto, `clearOver`, la Home
girata, come sta un widget sulla Home) e `.claude/compiti/estetica.md`, capitoli 1, 2 e 9.

- Ramo `feature/dark-veil`, gemello `feature/dark-veil-try`, da `origin/main`, **dopo che la 0.5.0 è uscita**.
- L'utente: «Ci sono troppi vetri anche dove non servono»; «I vetri servono per mettere in rilievo qualcosa, dove serve..no che ogni
  riquadro deve avere un vetro». Con Chiaro sopra una foto scura è fatto. Con **Scuro sulla stessa foto**, che è quello che vede chi
  ha "Segui il telefono" quando viene sera, Batteria e Oggi sono ancora due lastre d'ardesia piene.
- Tuoi: `glass/Cover.kt`, `widget/Stand.kt`, `home/Stands.kt`, `ui/Theme.kt`, `ui/LookScreen.kt` (la scheda di un tema),
  `ui/WallpaperEditor.kt` (il gruppo "Sfondo"), `widget/Editor.kt` (la cornice della parte scelta), i test, gli script, `CLAUDE.md`,
  `docs/THEMES.md`. Non tuoi: lo shader, le icone, la ricerca, la cornice sulla Home.

## Cosa fare

1. **D1, il velo anche per i temi scuri.** È la cosa che conta.
   - Com'è: `clearOver` dice che il vetro del file di Scuro non si legge dove la foto ha una luce, e lo porta al 92% (`PLANE`):
     da `#414957` a `#464B55`. `veilOver` non dice niente, perché i nomi sulla foto sono chiari come le scritte del tema: la Home
     non è girata. Così dock e «Cerca», che stanno sul buio, restano vetro, e i due widget, che stanno sul tramonto, sono fogli.
   - Come deve essere: quando un tema scuro sta sopra una foto (`!onItsOwn`) e il suo vetro lì non si legge, al posto del foglio
     un velo **del colore della sua pagina** (`page`: in Scuro `#12161C`), con le scritte dei nomi, coperto il meno che basta, da 30%
     a passi di 5: la stessa regola della Home girata (`veilOver`, `inked`), con un altro colore. Uno solo per tutta la Home: dock,
     «Cerca», cartelle, campo, risultati, e la lastra che arriva sotto un widget.
   - I conti del direttore artistico, da rifare sulle foto: al 35% il bianco va da 5,0 a 7,4:1 e l'anello `#FF9A5C` a 3,8:1; al 40%
     le scritte all'86% arrivano a 4,6:1. L'anello resta nel suo colore, dove si legge.
   - Un tema chiaro sopra una foto chiara è lo stesso caso allo specchio: si guarda se il foglio lì pesa altrettanto, e se sì vale
     la stessa regola; se no si dice perché.
   - Chi ha mosso "Trasparenza" decide lui, come adesso. Sullo sfondo suo un tema non cambia di un punto: foto prima e dopo uguali.
   - Le tessere delle icone vecchie, le icone di vetro, i distintivi e l'ombra seguono, come fanno già sulla Home girata.
   - `Theme.home` / `Theme.own` / `veils` ci sono: si riusa quello che c'è, e il conto resta in un punto solo. Se una regola nuova ne
     rende inutile una vecchia, la vecchia se ne va.
2. **D6 (c), la scheda di un tema dice la verità anche in mezzo**: un anello di 26 dp e un numero tra y 58 e 86, le icone a y 98 e
   125, e la lastra solo dove `stands` la mette. Le schede restano disegni: nessuno shader in più, e le loro immagini se ne vanno
   con loro (`Backdrop.free`).
3. **D9, la cornice della parte scelta nell'editor è quella della Home**: 4 dp più fuori per lato, filo 1,5 dp senza alone, punto da
   5 dp nell'accento con 2 dp di `theme.sheet`; dove l'accento si perde sulla foto, il colore dei nomi all'85% (`accentLines`). La
   presa segue il punto. Il disegno del punto e dell'arco è uno solo, in un file solo (`home/SizeFrame.kt` ha `drawDot`).
4. **D13, "Sfondo" in Aspetto**: il testo in alto accanto alla miniatura, e sotto di lui i due tasti uno sull'altro (40 dp, 8 tra i
   due); coi caratteri grandi, dove non ci stanno, sotto come ora. Il gruppo si accorcia di circa 56 dp.
5. **Un po' di colore sulla Home girata.** Con Chiaro sopra una foto scura l'accento non si legge quasi mai (`#0F62C8` stacca 2,1:1
   attorno all'anello della batteria; servono 3 per un segno, 4,5 per una scritta), e tutto diventa bianco, anche l'anello di un
   widget fatto a mano. Un campo facoltativo nel file di un tema, l'accento per quando la Home è girata, che `veiled` e `stands`
   provano prima di passare al bianco: per Chiaro `#6FB0FF` (5,4:1 nell'anello, 5,7 sotto «VENERDÌ», 6,9 sotto la data: conti da
   rifare sulla foto). Un accento scelto dall'utente resta il suo. Prima un foglio, bianco contro azzurro, al direttore artistico: se
   il bianco è più bello si lascia, e si scrive perché.
6. Quello che è finito in `estetica.md`, capitolo 9, dalle correzioni di `look-3.md`, `look-4.md` e `clean-edit.md`: una voce alla
   volta, ognuna col suo commit; quello che non vale la pena si dice, e si toglie da lì.

## Regole

- Movimenti e fotogrammi: `measures`, `folder-moves`, `resize-moves` e `shape-panes` uguali o meglio. Il conto si fa quando cambiano
  tema o sfondo, fuori dal main thread, mai mentre si disegna. Gli shader restano 8.
- Contrasto: 4,5:1 le scritte piccole, 3:1 il resto, sul punto peggiore della foto, luci piccole comprese (l'intervallo che scarta un
  punto su cento, quello del velo della Home girata).
- Niente permessi, dipendenze, richieste di rete.

## Prove

- Test puri: Scuro, Monokai, Ambra, Laguna e Velluto sopra una foto scura con una luce, sopra una a mezza luce e sopra una chiara;
  Chiaro e Carta sopra una chiara; un tema importato senza `plane`; "Trasparenza" mossa.
- Debug `look` e `themes`: ogni Home di un tema sul suo sfondo è uguale a prima, punto per punto; le foto `laid-home-*` e `turned-*`
  prima e dopo, su un foglio.
- Release: `home look folders-seen resize-seen published-photo`, con Android 15; `look` e `published-photo` anche con la 17.

## Consegna

- Fogli prima e dopo: Scuro e Monokai sopra la foto dell'utente finta (`published-photo` ne ha una), di sera e di giorno.
- Una riga in `docs/releases/` per la versione in cui entra. `CLAUDE.md` e `estetica.md` aggiornati.
