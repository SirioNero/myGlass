# Compito: la Home mentre si modifica, pulita, e tutto insieme

Sei lo sviluppatore di myGlass. Leggi prima `.claude/compiti/comune.md`, `CLAUDE.md` e, in `.claude/compiti/estetica.md`, il
capitolo 2 e le voci V9 ed E31.

- Ramo `feature/clean-edit`, gemello `feature/clean-edit-try`. Nasce da `origin/main` e riunisce `origin/feature/resize`, poi
  `origin/feature/clean-icons` (che ha già dentro `origin/feature/clean-pages`). Quei rami hanno ancora chi corregge piccole
  cose: si riuniscono di nuovo alla fine, e ogni volta che il coordinatore ne unisce uno in `main`.
- È il ramo da cui nasce la 0.5.0: qui si vede per la prima volta tutto insieme. Quello che non torna perché due rami dicono due
  cose diverse è compito tuo; quello che è sbagliato in un ramo solo si scrive nel resoconto, con file e riga.
- L'utente: «I vetri servono per mettere in rilievo qualcosa, dove serve..no che ogni riquadro deve avere un vetro»; «sa da
  vecchio»; «lo vorrei più simile» all'iPhone.
- Tuoi: `home/HomeScreen.kt` (il meno, la barra), `home/GuestTile.kt` (il meno, il filo), `home/Gestures.kt` solo per il tocco
  del meno, `MainActivity.kt` solo per il punto 3, `Settings.kt` solo per E31, i test, gli script, le due lingue, `CLAUDE.md`.

## 1. Riunire

Dove si toccano, provato unendo a mano (25 dicembre):
- `home/GuestTile.kt`: di `clean-pages` resta `theme.under(...)` per il vetro dietro al widget, di `resize` resta `told`.
- `widget/Editor.kt`: la scheda del widget è il `Block(...)` di `clean-pages` senza i due `Stepper` di larghezza e altezza e
  senza `page`; del commento in cima restano tutte e due le frasi.
- `home/SizeFrame.kt` (`FrameOn`, `Arc`): la linea, i puntini e gli archi hanno i colori del tema anche su una Home girata:
  `LocalTheme.current.own` al posto di `LocalTheme.current`. Guardalo su una foto scura sotto Chiaro.
- `home/TileMenu.kt`: «Ridimensiona» ha il segno nuovo delle icone e la regola di `resize` (`hands.frame.stretches`).
- `CLAUDE.md`: tengono tutti e due i paragrafi; dopo, rileggilo intero dove parla di widget, icone e Home in modifica.

## 2. La Home mentre si modifica (V9)

1. **Il meno.** Un disco piatto di 22 dp del colore del piano (su una Home girata, di quello della Home), un filo di 1 dp del
   testo al 16%, il segno di 12 dp nel tratto degli altri segni. Niente vetro e niente ombra: oggi sono quindici vetri sopra
   sedici. Resta con l'angolo sull'angolo di quello che toglie.
2. **Il suo tocco.** Un dito fermo entro 24 dp dal centro di un meno è suo, tranne dove un puntino della cornice, un arco o il
   centro di un riquadro sono più vicini (`SizeFrame.take` fa già questi conti: la stessa regola, in un punto solo). Un dito che
   da lì si muove porta via il riquadro, come oggi. In una griglia 6×8 le icone si devono ancora poter prendere.
3. **Il suo nome.** TalkBack e Voice Access dicono «Togli %s» / "Remove %s" col nome di quello che va via, non «−».
4. **Un filo per chi non ha lastra.** Solo in modifica, un widget senza niente dietro (di myGlass o di un'altra app) ha un filo di
   1 dp del colore dei nomi delle app al 22%, con la curva dei riquadri: si capisce quanto è grande, e l'arco che lo ridimensiona
   sta su un angolo che si vede. Dentro la cornice non c'è: c'è lei. Viene e va con la modifica, con la dissolvenza delle altre cose.
5. **La barra.** «Widget», Aspetto e «Pagine e griglia» in una capsula sola di vetro, coi segni senza un fondo loro (come quella
   sopra l'editor), e «Fine» pieno d'accento accanto. Coi caratteri al 200% in 360 dp «Fine» resta intero, come oggi (`spelled`).
   I puntini della cornice nell'ultima riga restano sopra la barra e si prendono come adesso.

Regole: niente si ricompone mentre un dito trascina (`measures`, `resize-moves`), nessuno shader nuovo, e nella Home in modifica i
vetri disegnati scendono: dì da quanti a quanti (`GlassCount`).

## 3. Due cose piccole

- **La pagina della prima volta** si chiude da sola se Android chiude myGlass mentre davanti c'è un'altra app e poi si torna col
  tasto Home: `away` in `MainActivity.kt` riparte da `false` nella `MainActivity` rifatta. Con uno stato salvato chi torna viene
  da fuori. `chosen-later` ha già tutto quello che serve per provarlo.
- **E31**, l'ombra di Chiaro sopra una foto: due righe e un test. Sulla Home girata è già nera (`veiled`): non due regole.

## 4. La ricerca a fuoco, se è pronta

Vale per chi corregge, prima delle corse intere: **se in `.claude/STATO.md` (su `origin/main`), alla voce `feature/focus`, c'è
scritto che è finita**, si riunisce anche `origin/feature/focus`, e la 0.5.0 esce con lei. Se non c'è scritto, niente: sarà la
0.6.0. Provato unendo a mano (25 dicembre), i conflitti veri sono pochi:
- `search/Pages.kt`: solo gli import (resta `OverHome`, se ne va `LocalTheme`).
- `CLAUDE.md` e `.github/preview.sh`: restano tutte e due le parti; i tempi dei gruppi si riscrivono da `timings.txt`.
- Quello che si unisce da solo e poi non torna: `search/Marks.kt` (`MarkIcon` non ha più `width`: il `width = 2.6f` di `ToFetch` se
  ne va, e i segni del campo hanno il tratto di tutti gli altri); in `.github/preview-release.py` `recorded` tocca ancora «Apri»
  accanto a Misure, e la riga adesso è `tap("Misure")`, come in `resize-moves`; `home/Library.kt` (`plates` in `IconsAhead`,
  `OverHome` attorno alla ricerca).
- **Da guardare sulle foto**: con Chiaro sopra una foto scura (il telefono dell'utente) la ricerca aperta è della Home girata,
  velo scuro e scritte bianche: il campo, «Più usate», il vetro dei risultati, il menu di un'app. Lo stesso con Carta, e con
  Scuro sopra una foto chiara.
- Poi i gruppi `focus` e `search` con Android 15 e 17, e `library` nel debug.

## Prove

- Nel debug `only` prende un gruppo solo alla volta (`look`, `library` o `themes`): con due la corsa si ferma subito. Nella release
  se ne possono dire quanti se ne vuole.
- `start`, `home`, `shape`, `shape-seen`, `shape-panes`, `resize`, `resize-seen`, `guests`, `folders`, `look`; nel debug `look` e
  `library`. Foto prima e dopo della Home in modifica sotto Chiaro, Scuro, Carta e Monokai, Chiaro sopra una foto scura, coi
  caratteri al 200%, e una 6×8 piena.
- Un difetto dei controlli da togliere prima delle corse intere (chi corregge): `open_folder` in `.github/preview-release.py`. Su
  una macchina lenta il suo tocco di 60 ms è passato per un dito fermo, al posto della cartella è venuto il suo menu («Separa»)
  e `folder-themes` è caduto (corsa 51807956175; rifatto sullo stesso commit passava, 51812403325). Il tocco che apre va dentro
  `no_hold()`, che c'è già e fa proprio questo: Android per quel momento conta fermo solo un dito che sta giù sei secondi. Così
  non si allenta niente: che un tocco apra la cartella lo si pretende ancora.
- Alla fine, con `main` e i tre rami riuniti un'ultima volta, la Preview intera del debug e quella della release con Android 15 e
  17: è quello che diventa la 0.5.0.

## Per chi corregge (coordinatore, 25 dicembre 2026)

Da qui nasce la 0.5.0, stasera. Il coordinatore ha riletto il ramo fino a 4fa0921e, e non ha trovato difetti.

- **Adesso**: quello che blocca, quello che vedrebbe chi ha il tema Chiaro sopra una foto scura, e quello che si corregge in poche
  righe. Il resto va in `estetica.md`, "Dopo la 0.5.0", con le misure e i file: non si perde, e non ferma la versione.
- **Quando riunisci i rami**: `feature/clean-pages` e `feature/clean-icons` hanno le loro correzioni in arrivo tra le 19:00 e le
  19:30 UTC. Prima si guarda se sono finite (in fondo ai loro appunti: `look3/correzioni-note.md`, `icons/correzioni-note.md`
  nello scratchpad), poi si uniscono, e dopo si guardano di nuovo i posti che toccano tutti e tre: `ui/Kit.kt`, `home/TileMenu.kt`,
  `ui/LookScreen.kt`, `glass/Cover.kt`, `.github/preview-release.py`.
- **Riunendo, un numero va detto uguale in due posti**: `feature/clean-pages` fa scegliere il velo della Home girata da un intervallo
  di luci che scarta un punto su cento e non uno su dieci (una lampada dietro «Cerca» prima non contava); `feature/clean-icons` ha
  lo stesso conto per la pagina «Regola», in `glass/PhotoLights.kt`. Se i due non scartano lo stesso, in «Regola» le icone non sono
  più quelle della Home. Lo dice una prova sola per tutti e due. In `veiled` (`glass/Cover.kt`) i due hanno corretto la stessa
  ombra, quella di un tema scuro sopra una foto chiara: vale 0,08 (`BY_DAY` di `clean-icons`), con `frost` 1 di `clean-pages`.
- **L'unione con le pagine corrette è già pronta: `feature/clean-edit-next`** (84bd58e0: `feature/clean-edit` a d134ad5b, con dentro
  tutte le icone, e `feature/clean-pages` a f43b3796 con tutte le sue correzioni). Build verde. Le corse intere sono partite alle
  18:50 UTC: il debug sul ramo, la release con Android 15 su `feature/clean-edit-next-try`.
  - Chi rilegge guarda quel codice, e le foto di quelle corse appena ci sono; fin lì quelle di 8f030adb.
  - Chi corregge parte da lì (`git merge --ff-only origin/feature/clean-edit-next` su `feature/clean-edit`) e non riunisce da capo.
    Se `feature/clean-pages` o `feature/clean-icons` sono andati avanti, si prende solo quello che manca.
  - Sistemati a mano, da riguardare: `veiled` in `glass/Cover.kt`; `hint` e `tile` in `ui/Theme.kt`; `PhotoLights.lights` scarta un
    punto su cento come `Backdrop.gleams` (`LayTest`); "Regola" passa anche il cursore della sfocatura; `UnlistedIcon` in
    `guest/Offers.kt` prende le placche del tema.
- **L'aggiornamento dalla 0.4.0** (`feature/from-0.4.0`, `feature/from-0.4.0-photo`: solo prove) lo unisce il coordinatore dopo. Se
  trova un difetto dell'app è scritto qui sotto, e si corregge in questo ramo.
- **Trovate da chi ha guardato l'aggiornamento** (Chiaro sopra una foto quasi nera, `published-photo-after-*.png`), decise, da fare
  in questo ramo:
  - **il filo attorno al velo** (A1): dove la foto è quasi nera il velo ha la sua stessa luce, e una cartella chiusa si riconosce solo
    dal filo, che lontano dalla luce è l'8% di bianco: sembra interrotto. In `veiled` (`glass/Cover.kt`), dove i nomi sono chiari:
    `outline = maxOf(glass.outline, 0.30f)`. Confronto in `art-a/work/folder-lines.png` e `dock-lines.png` nello scratchpad: com'è,
    0,20, 0,30, 0,45; vale il terzo. Una prova in `CoverTest`, e la riga "Filo di luce" di `estetica.md`. La cornice di un widget e la
    barra di "Modifica Home" lo seguono da sole: si guardano.
  - **la data sopra l'orologio grande** (A3) è un'etichetta di 14,7 dp, uguale al «VENERDÌ» di Oggi che sta più in basso, e nella
    0.4.0 era una riga di 25. In `assets/widgets/1-clock.json`, la prima parte: `y` 0.13, `h` 0.10 (circa 18 dp; finisce sempre a
    0,23, e l'ora non si muove). `docs/WIDGETS.md`, dove dice `h` 0.08 dei titoli: la data sopra un orologio è più grande. Va fatto
    adesso: dopo la Release la copia di quella Home vorrebbe un file in più in `widgets/before/`.
- **Due cose piccole trovate fuori da qui**, da fare in questo ramo:
  - la foto dei widget pronti (`gallery-more` del debug, che va anche nella pagina del progetto) si ferma ogni volta in un punto
    diverso, a volte con un nome tagliato dal bordo: in `.github/preview.sh` lo scorrimento diventa un dito che si ferma prima di
    alzarsi. È una riga, già provata: `git cherry-pick 5d18c44b` (ramo `try/readme-photos`).
  - un'icona vecchia con una sfumatura o tanti colori, di vetro, è un quadrato bianco senza niente dentro (5 su 206 di quelle vere di
    F-Droid: pMetro, Phone Saver, A2DP Volume…; era così anche nella 0.4.0). In `cutOut` (`apps/CutOut.kt`, il ramo senza fondo) il
    colore più presente è quello del disegno, quello che «risalta» passa il 70% e la sagoma si riempie tutta. Provato con le icone vere:
    oltre il 70% il disegno è l'altra parte, `FAINT + (1 - FAINT) * (1 - rise(…))`. Foglio `apps/glass-blank.png` nello scratchpad
    (com'è, adesso, corretto), conti in `apps/tools/`. Con la sua prova.
- **Aggiunte alle 19:15 UTC.** Si parte da `feature/clean-edit-next` com'è adesso (9b366d50 o più avanti), non più da 84bd58e0. Dentro
  ci sono già, riletti dal coordinatore:
  - A1, A3 e le due cose piccole qui sopra (3abd109c). Restano da guardare nelle foto delle corse finali: una cartella chiusa e il dock
    di Chiaro sopra la foto quasi nera, la data sopra l'orologio con Velluto;
  - **l'emulatore che si spegneva** ("The emulator does not answer any more", in sei gruppi di due corse, sempre con Aspetto sullo
    schermo). Non era l'app: era l'ombra nuova sotto il pallino dei cursori, il solo gradiente a quattro punti di tutta l'app, che
    fa cadere l'emulatore. Adesso sono due gradienti a tre punti, uguali da vedere (fc7dd1ea di `feature/clean-pages`). In `CLAUDE.md`,
    dove ci sono le cose dell'emulatore, va una riga: **un gradiente ha al più tre punti**; di più, se ne disegnano due;
  - `feature/from-0.4.0` (l'aggiornamento dalla versione pubblicata, solo prove).
  In corso su quel codice: la release con Android 15, quattordici gruppi, su `feature/clean-edit-next-try`.
- **`edit-panes`** passa da `resize-seen`, che con Android 17 supera i 12 minuti, in fondo a `shape-panes`; in `CLAUDE.md` i tempi dei due
  gruppi.
- **Arrivano da `feature/real-apps-fixes`** (parte da 3abd109c): le icone vecchie sfocate, un widget che non si può abbassare, un quadrato
  dentro un quadrato, i segni delle azioni nei menu. Li unisce il coordinatore in `feature/clean-edit-next` quando sono pronti: prima
  delle corse intere si guarda se quel ramo è andato avanti.
- **Aggiunta alle 19:30 UTC.** La base è adesso `e2316d12`: dentro ci sono anche le ultime due correzioni di `feature/clean-icons`
  (9d34c381, le righe larghe un punto non sono briciole; 431ad053, il disegno di una tessera vecchia sul vetro non è più grande degli
  altri), unite a mano in `cutOut` con quella dei disegni oltre il 70%. Riletta dal coordinatore, test verdi. Le pagine sono verdi
  nella release dove prima l'emulatore si spegneva (51834167499), e l'aggiornamento dalla 0.4.0 lo è con Android 15 e 17
  (51834185928, 51834188034).
  Alle 19:35 è diventata `358afff8`, con le prime due correzioni di `feature/real-apps-fixes`: le icone chieste ad Android alla densità
  in cui si disegnano (le vecchie erano stirate e sfocate), e un widget di un'altra app che dice 0 si abbassa fino a una cella. Il
  resto di quel ramo entra solo se è pronto prima delle corse finali, e lo unisce il coordinatore: chi corregge non lo aspetta.
- **Le corse intere una volta sola**, sull'ultimo commit con dentro tutto, tutte insieme, ognuna su un ramo suo (una Preview ferma quella
  dello stesso ramo), perché la corsa intera di debug dura da sola tre quarti d'ora:
  - release con Android 15 su `feature/clean-edit-next`, release con Android 17 su `feature/clean-edit-next-try`, senza `only`;
  - debug in tre corse da un quarto d'ora: `only=look` su `feature/clean-edit-next-look`, `only=themes` su `feature/clean-edit-next-themes`,
    `only=library` su `feature/clean-edit-next-library`. Quello che fa solo la corsa intera (la pagina Widget, l'editor, il blocco
    schermo) si guarda in quella di 84bd58e0 (51831835552) e nella release.
  Prima di lanciarle si guarda che `git log HEAD..origin/feature/clean-edit-next` sia vuoto: il coordinatore ci unisce quello che è pronto.
- **Appena le corse partono** si dice nel file `edit/correzioni-note.md` dello scratchpad il commit e i numeri delle corse: il
  coordinatore prepara la versione mentre girano.
- **Deciso sui tre difetti della revisione** (19:45 UTC):
  - **R1 adesso**, com'è proposto: con la cornice attorno a un widget il meno degli altri vale solo sul suo disco (`NEAR`). I due file
    corretti e le due prove sono nella scratchpad, `review/edit-work/fixed/app/src/`: partono da e2316d12 e sono uguali in 358afff8.
  - **R3 adesso**: è una riga.
  - **R2 adesso, se resta piccolo**: due tocchi veloci sul meno sono un gesto che le mani fanno, e nella 0.4.0 nel dock non succedeva.
    `press` ricorda dove e quando ha tolto l'ultimo riquadro, e un tocco entro 24 dp da lì, prima del tempo del doppio tocco, non toglie
    altro. Con la sua prova, che cade senza. Se chiede più di una decina di righe va in `estetica.md`, "Dopo la 0.5.0".
  - Un «Annulla» dopo il meno, e la frase per TalkBack dopo «Togli»: dopo la 0.5.0 (`estetica.md`).
- **La release dell'unione con Android 15 è verde**, quattordici gruppi su quattordici (51834862491, su 9b366d50): memoria, misura dei
  widget, ricerca, aggiornamento dalla 0.4.0, foto. La corsa di debug 51831835552 no: provava 84bd58e0, dove l'emulatore si spegneva
  ancora. Quella intera su 358afff8 è 51837700276, partita alle 19:39; `look` e `themes` su e2316d12 sono 51836665246 e 51836667374;
  Android 17, tredici gruppi, su e2316d12: 51836324747.
- **Due mani insieme, per fare prima** (19:50 UTC). R1, R2, R3, la riga di CLAUDE.md sulle sfumature con più di tre colori e lo spostamento
  di `edit-panes` in `shape-panes` li fa già un altro sviluppatore, sul ramo **`feature/clean-edit-fixes`** (parte da 358afff8). Chi
  corregge nel giro della revisione **non li rifà**: fa solo quello che chiede il direttore artistico, se è piccolo e sicuro o se blocca,
  unisce quel ramo appena la sua Build è verde (`git fetch origin feature/clean-edit-fixes`), e lancia le ultime corse. Se alle 20:15
  quel ramo non c'è ancora, li fa lui.
- Quello che il direttore artistico chiede e non è né piccolo né sicuro va in `estetica.md`, "Dopo la 0.5.0": la versione esce stasera, e
  una cosa cambiata all'ultimo si porta dietro tutte le prove.
- **Decisioni delle 20:05 UTC, dopo il direttore artistico. Valgono su tutto quello che c'è scritto sopra.**
  - `feature/clean-edit-next` è a **5d08de3f**: ha già i tre difetti del revisore (`feature/clean-edit-fixes`, 207c0a94) e
    `feature/real-apps-fixes` fino a d8d812c5 (A3, e i dettagli di un'icona vecchia sul vetro), riletti dal coordinatore. R1, R2, R3 e
    A3 sono fatti, con la riga sui gradienti e `edit-panes` in fondo a `shape-panes`. Si parte da lì.
  - Da fare adesso, in quest'ordine: **A1** (il menu parte da quello che si vede e non dalla cella, 6 dp, mai sopra il dock per quello che
    sta sulle pagine, largo 256: il conto in una funzione pura, con la sua prova anche nella griglia più fitta), **A4** (`frost` di Laguna
    a 0.92), **A6** (la domanda al centro, larga al più 320 dp). **A5** solo se ci arrivi entro le 20:15; se no va in `estetica.md`, "Dopo
    la 0.5.0", con le voci di `later`.
  - A2 (una tessera nella tessera) lo finisce chi lavora su `feature/real-apps-fixes`, e lo unisce il coordinatore se arriva in tempo:
    non aspettarlo e non rifarlo.
  - L'ultimo commit su `feature/clean-edit-next` **entro le 20:25 UTC** (in avanti, o con un'unione; mai a forza). In `main` unisce il
    coordinatore.
  - Le corse finali: la release intera con Android 15 è già partita su 5d08de3f (51840323640): non rilanciarla. Sul tuo ultimo commit
    lancia la release intera con Android 17 su `feature/clean-edit-next-17`, e il debug in tre (`look`, `themes`, `library`) sui rami
    gemelli. Appena sono partite scrivi commit e numeri in `edit/correzioni-note.md` e consegna: non aspettare che finiscano, le guarda il
    coordinatore.
  - **20:16 UTC**: il coordinatore ha riletto c9373c17, gli ha unito le tessere vecchie che riempiono la loro forma (2fb22d9f) e ha
    fatto ripartire le corse finali su quel commit, **b3d55418**: release con Android 17 (51842029400), debug `look` (51842031709),
    `themes` (51842033964), `library` (51842036440). Quelle su c9373c17 le ha fermate lui. Chi corregge ha finito: consegna, senza
    lanciare altro.
