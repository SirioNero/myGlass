# Design per la 0.7.0: le icone vecchie sul loro colore (1) e l'app tenuta premuta (5)

Direttore artistico, 26 dicembre 2026. Sono specifiche per gli sviluppatori: nel repository non è stato toccato niente.

Valgono le regole di sempre:
- colori dai campi del tema;
- solo le molle e le durate di `ui/Motion.kt`;
- niente lavoro a ogni fotogramma;
- 8 shader;
- nessuna dipendenza nuova.

Riguardano i punti 1 e 5 delle «5 cose», scelti dall'utente.

---

## 1. Le icone vecchie su un fondo del loro colore, mai bianco pieno

### Cosa cambia

**Oggi** un'icona vecchia col suo contorno sta a 0,72 del lato su una placca del tema (`theme/Plates.kt`):
- bianca nei temi chiari;
- una tinta scura del vetro nei temi scuri (`plate` nel file del tema);
- l'altra delle due dove il disegno si perde.

Nell'elenco chiaro sono quadrati bianchi uno accanto all'altro (foto `/tmp/claude-0/s/397146035463/scratchpad/rel/apps-light-list.png`). Nei temi scuri i disegni scuri finiscono su una placca bianca.

**D'ora in poi** la placca la dà l'icona. Ogni icona vecchia ha **due placche sue**, una **chiara** e una **scura**, dello stesso colore.
- Il tema dice solo quale delle due si prova per prima: la chiara dove oggi la placca è chiara, la scura dove è scura. È `isLight` della placca che danno oggi `iconPlates`, `photoPlate` e `turnedPlates`; queste tre restano e servono solo a questo.
- Il resto resta com'è oggi: il disegno a 0,72 del lato, il filo di luce di 0,7 dp, l'ombra, la forma scelta.

**Restano come oggi:**
- le icone adattive, anche quelle col fondo bianco (Aegis, Etar, Auxio): sono il disegno delle loro app;
- le vecchie che sono già una tessera o un disco di un colore (`ownTile`, `discOf`) o di più colori (`fullTile`), **tranne quelle bianche** (vedi sotto);
- lo stile Vetro, che non ha placche.

### Il colore: da dove si prende

Un'icona vecchia col suo contorno fuori dal disegno è trasparente: non ha un colore del bordo da prendere. Il colore viene dal disegno.

Come oggi, si guarda l'icona a `LOOKED` (192 px), e solo i punti del disegno (alpha ≥ 0x80).
1. **Punti di colore:** croma ≥ 0,15 (cioè max − min dei tre canali, da 0 a 1) e luminosità HSL tra 0,12 e 0,90. Bianchi, neri, grigi e tinte quasi bianche non contano.
2. Se i punti di colore sono meno del **4%** del disegno, l'icona è **grigia**.
3. Altrimenti si fa un istogramma delle tinte: 24 spicchi da 15°, e ogni punto pesa quanto la sua croma. Si cerca la finestra di **3 spicchi vicini (45°)** che pesa di più.
4. Se quella finestra ha meno del **45%** del peso di tutti i punti di colore, l'icona è **di più colori** senza uno che vinca, e si tratta come grigia.
5. Altrimenti il **colore dell'icona** è la media in RGB dei punti di quella finestra, pesata con la croma.

### Quanto chiaro: le due placche

Si usa `toned` di `theme/Plates.kt`, che tiene la tinta, mette la luminosità e ferma la saturazione.

| | icona con un colore | icona grigia o di più colori |
|---|---|---|
| placca chiara | `toned(colore, 0.91, 0.50)` | `toned(grigio, 0.93, 0)` = #EDEDED |
| placca scura | `toned(colore, 0.24, 0.40)` | `toned(grigio, 0.26, 0)` = #424242 |

Esempi, calcolati con lo stesso `toned`:
- blu #2196F3 → chiara #DDE9F4, scura #254056;
- rosso #F44336 → #F4DEDD e #562825;
- verde #4CAF50 → #DFF1E0 e #255527;
- giallo #FFC107 → #F4EEDD e #564925.

Mai #FFFFFF: la chiara più chiara è #EDEDED. La chiara del blu sta a 1,23:1 dal bianco: un azzurro, non un bianco.

### Quale delle due: le soglie

Le soglie sono quelle di oggi di `Plates.under`:
- **Chiara:** un punto conta se sta ad almeno 1,5:1 dalla placca ed è più scuro. Basta il 6% del disegno.
- **Scura:** un punto conta se sta ad almeno 2:1 ed è più chiaro. Serve il 25% del disegno.

L'ordine:
1. Si prova prima la placca del tema.
2. Se lì il disegno si perde, si prova l'altra, con le sue soglie.
3. Se si perde su tutte e due, va su quella dove si stacca di più: la quota di punti oltre la soglia, divisa per quella che servirebbe.

Esempi:
- un disegno nero va sulla chiara anche nei temi scuri (oggi va su una placca bianca);
- un disegno bianco va sulla scura anche nei temi chiari;
- un disegno giallo si perde sulla sua chiara (1,41:1) e va sulla scura (5,42:1);
- un foglio quasi tutto bianco, con righe colorate oltre il 6% del disegno, resta sulla chiara del colore delle righe. Con righe grigie, sulla #EDEDED.

### Le tessere e i dischi bianchi

Anche una vecchia che è una tessera o un disco **bianco** è un francobollo bianco. Conta come bianco: `ownColour`, o l'orlo di `discOf`, con luminosità HSL ≥ 0,94 e croma ≤ 0,06.
- Il fondo bianco si toglie come fa lo stile Vetro (`onGround`, `cutOut`). Resta il disegno, grande quanto è oggi su quella tessera, sulla **placca chiara** del suo colore, in ogni tema: era disegnato per un fondo chiaro.
- Se il fondo non si riconosce lungo il bordo, l'icona resta com'è.
- Questa parte si può togliere da sola: se sulle icone vere rovina più di quanto sistema, si tiene solo la placca.

### Dove vale

Ovunque un'icona vecchia si disegna con i suoi colori:
- Home e dock;
- cartelle chiuse e aperte;
- elenco delle app (griglia, raccolte, A–Z);
- ricerca (app sullo sfondo e righe `AppMark`), app da scaricare comprese;
- widget di myGlass, `HomeSketch` di Griglia, `guest/Offers.kt`.

Nel menu di un'app (`bare`) resta la regola di oggi. Se l'icona sta sulla placca della famiglia del tema, il disegno si legge sul menu e lì non ha placca. Se no, tiene la sua placca.

TalkBack e caratteri grandi: non cambia niente.

### Memoria

- Il colore dipende solo dall'icona. Quindi **un'icona ha lo stesso fondo in tutti i temi chiari**, e lo stesso in tutti i temi scuri.
  - Oggi è vero nei temi chiari, dove la placca è bianca, ma non negli scuri, dove ogni tema ha la sua.
  - Vale anche sopra una foto e su una Home girata.
- Nel nome (`IconName`) la placca si dice con la famiglia, non col colore: `on light` oppure `on dark` (`Plated` diventa No, Light, Dark).
  - Un'icona sulla scura in un tema chiaro (perché si perdeva sulla chiara) è la stessa immagine di quella sulla scura in un tema scuro.
  - Per ogni icona, misura e forma ci sono al più due immagini, per tutti i temi.
- `ofOtherPlates` tiene sempre `on light` e `on dark`. Alla prima partenza dopo l'aggiornamento toglie i nomi di prima (`on #…`).
- Il campo `plate` dei file dei temi non decide più niente. Si toglie da `docs/THEMES.md` e dai cinque temi di myGlass che lo hanno; un file che lo ha ancora si legge senza errori.
- Il resto della regola di oggi non cambia: cambiato il tema, un'icona resta com'era finché non è pronta sulla placca nuova.

### Prove

**Test puri**, accanto a quelli di `Plates`. Ogni caso con il risultato atteso:

| Caso | Risultato |
|---|---|
| un'icona blu | chiara e scura blu |
| un'icona grigia | #EDEDED e #424242 |
| tre colori con lo stesso peso | come grigia |
| un punto rosso sotto il 4% su un disegno grigio | come grigia |
| un disegno bianco | scura, anche in un tema chiaro |
| un disegno nero | chiara, anche in un tema scuro |
| un disegno giallo | scura |
| qualsiasi icona | mai #FFFFFF |

**Sulle icone vere** (le 285 vecchie di F-Droid e quelle dell'emulatore), prima e dopo, in Chiaro e in Scuro, in ogni forma. Lo sviluppatore riporta:
- quante cambiano famiglia rispetto a oggi;
- quante sono grigie o di più colori;
- quante tessere bianche cambiano;
- le icone dove il disegno si legge peggio.

**Foto del prima e del dopo:**
- l'elenco chiaro (`apps-light-list`) e quello scuro;
- la Home di Alba e quella di Duna;
- una cartella aperta in Scuro (`apps-dark-folder`).

---

## 5. L'app tenuta premuta: sfondo sfocato e icona sollevata

### Com'è oggi, e cosa cambia

**Oggi** il menu (`MenuCard`) scurisce tutto lo schermo tranne quello di cui è il menu (`Lit` in `home/TileMenu.kt`: quattro rettangoli e qualche pezzetto attorno). Quello resta fermo e nitido; le altre icone restano nitide anche loro (foto `/tmp/claude-0/s/397146035463/scratchpad/dbg/menu.png`).

**D'ora in poi:**
- dietro il menu la Home sparisce sotto una **lastra smerigliata**: lo sfondo già sfocato che usa il vetro (`Backdrop.soft`), con lo scurimento di oggi;
- l'app tenuta premuta **si solleva**: una sua copia, disegnata sopra la lastra, più grande e con un'ombra più lunga.

### La lastra: cosa si sfoca e come

**Come si disegna.** Si disegna dove oggi c'è lo scurimento: il `Box` a tutto schermo di `MenuCard`, con `shade(growth)`, quindi senza immagine sua. Tre strati, in quest'ordine:
1. lo sfondo sfocato: un rettangolo con `ShaderBrush(backdrop.softShader)`, lo shader della copia piccola già steso sullo schermo;
2. il velo della Home, se la Home ne ha uno: girata o dello stesso lato, stesso colore e stessa quantità;
3. lo scurimento di oggi (`Theme.dimmed`: nero al 20%, al 34% dove la Home è scura).

**Dove.**
- **App, scorciatoie, cartelle:** un rettangolo solo, su tutto lo schermo, senza buchi. Copre anche il dock, il campo dell'elenco e una cartella aperta. I pezzetti attorno all'icona (`Lit.outside`) non servono più.
- **Widget:** i quattro rettangoli di oggi attorno al suo posto. Sotto il widget (`UnderMenu`) ci sono gli stessi tre strati al posto dello scurimento, così le sue parti trasparenti mostrano la stessa lastra.

**Costo.**
- Nessuna immagine nuova: la copia piccola c'è già, ed è quella del vetro.
- Niente `RenderEffect` e niente `BlurMaskFilter`.
- Durante l'apertura e la chiusura, a ogni fotogramma: un rettangolo con uno shader che legge una texture piccola, più un rettangolo di colore. Dopo, niente.

**Cosa si perde.** Le altre icone e i widget non si vedono sfocati: spariscono sotto la lastra. È la scelta: sulla Home scende la stessa lastra smerigliata dei pannelli.

**Scartato:** un `RenderEffect` (sfocatura) sul livello delle pagine.
- Sarebbe un'immagine grande quanto lo schermo finché il menu è aperto: 10 MB nell'emulatore, 16 su un telefono da 4 milioni di pixel.
- Ci sarebbe una sfocatura di tutto lo schermo a ogni fotogramma dell'animazione.
- Il widget tenuto si sfocherebbe col resto: è nello stesso livello, e non si disegna due volte.

### L'icona sollevata

**Cosa si disegna.** Una copia, sopra la lastra e sotto il menu, al posto dell'originale (`menu.picture`).
- Ha la stessa composable e gli stessi parametri dell'originale:
  - la stessa immagine dalla cache;
  - nei temi di vetro, il suo vetro: una lastra piccola in più, solo mentre il menu è aperto;
  - nel dock, la tessera piatta del dock;
  - per una cartella, le sue icone piccole.
- **Non ha il nome.** Non ha semantica: TalkBack non la vede.

**L'originale non si tocca.** Resta sotto la lastra coi modificatori di sempre, perché il dito è ancora lì sopra.

**Quanto si alza.**
- La copia parte dalla scala dell'originale in quel momento: sotto il dito è `ICON_GIVES` (0,9); con TalkBack, senza dito, è 1,0.
- Arriva a `Motion.HELD` (1,07) con `Motion.Bounce` (0,55, 700). Passa un po' oltre, fino a circa 1,09, e torna: è un salto.
- 1,07 è la scala di quello che si porta. Se il dito si muove e l'app va in mano, la mano la prende della stessa grandezza.

**Ombra.**
- Resta l'ombra di sempre dell'icona.
- In più c'è un'ombra del sollevamento: la stessa immagine di `apps/Shade.kt`, 1,25 volte più grande, 6 dp più in basso, al 35%.
- Segue un valore `f` suo, da 0 a 1: spostamento 6 dp × f, alpha 0,35 × f.
  - All'andata `f` sale con la copia (`Bounce`, fermato a 1 nel disegno).
  - Al ritorno scende con `Motion.Settle`.
- Nessuna sfocatura nuova: è un'immagine già fatta, stirata.

**Arrivo.**
- La lastra arriva col `growth` del menu, come oggi lo scurimento.
- La copia c'è dal primo fotogramma, al posto e alla grandezza dell'originale, quindi l'icona non sparisce mai.

**Uscita.**
- **Tocco fuori o Indietro:**
  - la copia torna a 1,0 con `Motion.Settle` (0,9, 320);
  - lastra e menu sbiadiscono con `Motion.Leave` (1, 900);
  - quando la copia è ferma, menu e copia vanno via, e sotto c'è l'originale, uguale.
  
  Per questo `Growth` ha bisogno di un `goes()` con `Leave`, e il menu resta composto finché non è finito.
- **Una voce del menu avvia un'app o un'azione:** come oggi, senza animazione.
- **Il dito porta via l'app o un'azione** (`growth.away`): la copia va via nello stesso fotogramma in cui la mano disegna quella portata, alla stessa scala.

### Cartelle, widget, elenco delle app

- **Cartelle** (piccole, grandi, nel dock): come un'app. La copia è la cartella chiusa: il suo vetro e l'immagine delle sue icone piccole.
- **App dentro una cartella aperta:** la lastra copre anche il pannello della cartella, e la copia si alza.
- **Widget: non si alza.**
  - È una vista viva e non si disegna due volte (CLAUDE.md: «È lo stesso widget e non un secondo disegnato sopra»).
  - Resta al suo posto, nitido, con la lastra attorno e sotto.
  - Resta il filo dei widget senza fondo su uno sfondo chiaro (`ASKED_OF`).
- **Elenco delle app** (`ListedMenu`): come sulla Home. La lastra copre tutto, campo compreso.
  - La copia è intera anche se l'app era in parte sotto il campo (`Menu.field`).
  - Chiudendo, in quel caso la copia sfuma con `Leave` invece di sparire di colpo. È un livello piccolo quanto l'icona.
- **Ricerca:** dove si apre lo stesso menu, vale lo stesso.
- **Menu senza niente sotto** (`MenuCard` senza `picture`): la lastra, senza copia.
- **La domanda prima di togliere una cartella** (`LeavingFolder`): resta com'è oggi.

### TalkBack, caratteri grandi, animazioni spente

- **TalkBack:** niente cambia. Il menu si legge come oggi, la copia è nascosta, e un tocco sulla lastra chiude come oggi.
- **Caratteri grandi:** il menu si allarga come oggi (`fontScale`). Lastra e copia non cambiano.
- **Animazioni spente** (`animator_duration_scale` a 0): lastra e copia arrivano e vanno via subito.

### Da guardare nell'emulatore e sul telefono

- Nella pagina Misure, la memoria «di immagini» deve essere uguale col menu aperto e chiuso.
- Il salto della copia, e il passaggio alla mano quando il dito si muove.
- Il widget tenuto, con la lastra sotto le sue parti trasparenti.
- In un tema di vetro, in un tema con le icone a colori e su una Home girata: la copia deve essere uguale all'originale.
- Sul telefono, al sole, se lo scurimento di oggi sopra la lastra va bene anche nei temi chiari.
- Le foto del prima e del dopo: `menu.png` (Monokai), il menu di Etar in Scuro (`apps-menu-dark-etar`), il menu di un widget, il menu dall'elenco.
