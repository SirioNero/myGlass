# Compito: la misura di un widget si cambia col dito (per la 0.4.0), e quello che resta della revisione delle cartelle

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md` (regole comuni), `CLAUDE.md` (tutto: regole, com'è
fatto, Build) e `.claude/agents/sviluppo.md`.

- Ramo: `feature/resize`, da `origin/main`. Lavori nel tuo worktree, solo su quel ramo.
- Tuoi: in `home/` `GuestTile.kt` (`GuestSize`), `Gestures.kt`, `HomeScreen.kt`, `HomeLayout.kt` (`resized`), `Hands.kt`,
  `TileMenu.kt`, `FolderIcon.kt`, `OpenFolder.kt`, `Folder.kt` e file nuovi; `guest/Guest.kt` (`Wants`) e `guest/Guests.kt`
  dove si dice la misura a un widget; `ui/Motion.kt`; i testi; `.github/preview-release.py`; `CLAUDE.md`. La versione e il
  README no.

## Perché

L'utente, il 24 dicembre: "Anche i widget devono essere regolabili selezionando gli angoli o i lati e trascinando la loro
dimensione, non regolando dei numeri". Oggi la misura si cambia da una scheda con più e meno (`GuestSize`), e solo per i
widget delle altre app: quelli di myGlass hanno la misura del loro file.

## Cosa deve vedere e poter fare

1. **La cornice.** "Ridimensiona" nel menu di un widget (per quelli delle altre app c'è già; ora anche per quelli di
   myGlass), o un tocco su un widget con la Home in modifica: attorno al widget una cornice sottile con otto maniglie,
   quattro agli angoli e quattro a metà dei lati. Una maniglia che non può muoversi (il widget non cambia in quel verso)
   non c'è. La cornice è un disegno nostro, leggero, nel colore dell'accento: un filo e otto punti, facili da prendere
   (48 dp di tocco anche se il punto è piccolo), niente che sembri uno strumento da ufficio.
2. **Trascinare.** Il lato o l'angolo preso segue il dito punto per punto (`ui/Motion.kt`), e sotto si vede il contorno
   delle celle che il widget prenderà se il dito si alza lì. Lasciata, la cornice arriva a quelle celle con una molla che
   parte dalla velocità del dito. Un angolo cambia larghezza e altezza insieme. Il lato opposto a quello preso resta
   dov'è: da sinistra e dall'alto il widget cresce verso sinistra e verso l'alto (oggi `resized` tiene fermo l'angolo in
   alto a sinistra: serve una regola in `HomeLayout`, pura, con test).
3. **Quello che c'è intorno** fa posto come quando si posa un riquadro: guarda come lo fanno già lo spostamento (`Hands`,
   `Landing`) e `put`, e fai uguale, senza inventare regole nuove. Dove non c'è posto il lato si ferma lì.
4. **Limiti**: la griglia (che può non essere 4×6: la misura della Home si passa, non è una costante); per un widget di
   un'altra app quello che dichiara (`Wants`), una cella alla volta; per uno di myGlass da 1×1 a tutta la pagina (il suo
   contenuto riempie qualunque misura: `docs/WIDGETS.md`); una cartella resta alle sue due misure, senza cornice.
5. **Il widget** di un'altra app sa la misura nuova (`OPTION_APPWIDGET_SIZES`) quando arriva in celle nuove, non a ogni
   punto del dito. Mentre il dito trascina, dentro la cornice c'è il widget com'era, steso nel disegno: non un layout
   nuovo a ogni fotogramma ("Perché mentre qualcosa si muove…" in `CLAUDE.md`). E mai cambiare i modificatori del nodo
   che il dito tiene.
6. **Uscire**: un tocco fuori, Indietro, o cominciare a spostare un riquadro. La scheda coi numeri non c'è più.
7. **TalkBack e tastiera**: sul widget le azioni "Più largo", "Più stretto", "Più alto", "Più basso", che dicono la misura
   nuova. La cornice non è l'unico modo.
8. Con la Home bloccata (c'è, se `feature/home-shape` è già in `main`) niente cornice e niente "Ridimensiona".

## Quello che resta della revisione delle cartelle

Trovato da un revisore indipendente, non ancora corretto. Ognuno col suo test dove la regola è pura.

- `Gestures.kt`, `guestGestures`: la stessa correzione già fatta in `tileGestures` (efcb1b6): `isConsumed` letto prima di
  `consume()`, poi `giveUp()`. Un tocco che Android si riprende non deve valere come un dito che si alza.
- `FolderIcon.kt`, `rememberMinis`: una guardia per misure non positive.
- `Hands.kt`, "Rimuovi dalla cartella" e "Separa" (circa righe 128 e 135): a pagina piena mandano le app in un'altra
  pagina senza andarci né dirlo; `addToHome` ci va: fai uguale.
- `OpenFolder.kt` e `Folder.kt` (circa riga 31): un nome incollato di oltre 40 caratteri è ignorato in silenzio, e con un
  a capo se ne vede una riga. Si taglia a 40 e gli a capo diventano spazi.
- `HomeLayout.arranged` e `Hands.shift`: il posto è contato tra le app visibili, ma `folder.apps` può averne di nascoste
  (profilo chiuso): spostando in fondo può finire un posto prima.
- Preview, se c'è posto nei gruppi `folders` e `folders-seen`: `folder-moves` non controlla che la cartella si sia aperta
  mentre misurava, `folder-out` che si chiuda con l'app in mano, `folder-themes` di aver rimesso l'app al suo posto.
- Solo sospetti, da verificare prima di toccare: un nome scritto si perde se il processo viene chiuso prima della
  conferma; nelle lingue da destra a sinistra la cartella si aprirebbe dal lato opposto. Se non sono veri, scrivilo.

## Prove

- Test puri per ogni regola (la misura da un lato e da un angolo, i limiti, chi fa posto; una prova a tappeto: migliaia di
  trascinamenti a caso su Home piene, niente perso, niente uno sull'altro, niente fuori dalla griglia).
- Build verde. Preview della release: `host-resize` riscritto (una maniglia trascinata davvero, con `tap_moving` o come
  fanno i controlli che trascinano un'icona; il widget sa la misura nuova: `dumpsys appwidget`), e un widget di myGlass
  ridimensionato da un angolo, che resta così dopo un force-stop. Foto della cornice su Chiaro, Scuro e Carta. Solo il tuo
  gruppo mentre lavori; alla fine tutta la corsa una volta (Android 15) e `guests` anche con `inputs[api]=37.0`.
- **Guarda le foto con Read**: la cornice è bella? Le maniglie si vedono su ogni sfondo?
- Aggiorna `CLAUDE.md` (la voce "Misura" dei widget delle altre app) e togli da `.claude/STATO.md` quello che hai corretto.

## Come lavorare

Commit piccoli, uno per modifica logica, push quando compila. Prima le correzioni della revisione (piccole), poi la
cornice. Se una scelta di design è dubbia scegli la più semplice che resta bella, e scrivila nel resoconto. Un difetto
fuori dal compito non si corregge: si segnala.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse di Actions coi loro esiti; quali foto guardare;
cosa non hai potuto provare e cosa va provato sul telefono vero.
