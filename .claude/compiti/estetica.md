# L'estetica di myGlass: l'idea, dove sta il vetro, il sistema, la lista

Versione del 24 dicembre 2026, del direttore artistico. Mette insieme tre lavori dello stesso giorno: la lista dei cinque critici (E1…E37), con le correzioni del suo scettico applicate una per una; la revisione del vetro nuovo (`.claude/compiti/look-revisione.md`: 34 voci, ognuna col verdetto di uno scettico); il capitolo «Dove sta il vetro» con le modifiche V1…V15, scritto dopo l'ultima frase dell'utente e passato da due scettici. Dove si contraddicono vale il capitolo: è l'ultima cosa che l'utente ha detto.

**L'utente.** Prima: «L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile e adesso siamo al livello estetico dei primi iPhone, sa da vecchio». Poi, visti quattro fogli prima e dopo del vetro nuovo (Home chiara, Home scura, Aspetto, Misure): «Ci sono troppi vetri anche dove non servono». Gli sono state mandate tre domande, ancora senza risposta: sono in fondo al capitolo 2, con quello che cambia per ogni risposta. Somiglianza di stile, disegni nostri: nel codice, nei testi e nelle schermate niente nomi, icone o sfondi di Apple.

**Guardato.** Il ramo `feature/clean-look` al commit 9e48b8c (vetro, temi e comandi rifatti). I rami dei risultati nominano quel codice: `ci/preview-feature-clean-look`, «Preview of 9e48b8c (feature/clean-look)», per le foto di debug; `ci/preview-feature-clean-look-try`, «Preview of 9e48b8c (feature/clean-look-try)», per i controlli della release (62 `ok`, nessun `FAIL`, nessun `not seen`, `crash.txt` vuoto). Le foto di prima sono su `ci/preview-design-audit`, «Preview of 87bf355 (design/audit)»: il codice dell'app è quello di `main`, che dopo a0a4edd ha cambiato solo documenti. Dal telefono dell'utente c'è una foto sola, la pagina Misure di prima del ramo (tema Chiaro su un fondo scuro). Le righe citate sono quelle di 9e48b8c, sotto `app/src/main/java/io/github/sirionero/myglass/`.

**Come si usa.** Ogni voce ha un numero che non cambia (E… dei critici, V… del capitolo sul vetro): citarlo nel commit. Accanto al numero c'è a che punto è:
- **seconda passata**: si fa adesso, su `feature/clean-look` (il compito è `.claude/compiti/look-2.md`);
- **parte 2**: dopo, su un altro ramo (icone, Home, pagine una per una);
- **`focus`**, **`resize`**, **coordinatore**: del compito con quel nome (`home-shape` e `pins` non hanno voci loro: cosa devono sapere è in «In che ordine»);
- **tolta**: resta nella lista col perché, e il suo numero non si riusa.

Nessuna voce è «fatta dal vetro nuovo» per intero: l'ho controllato nel codice di 9e48b8c voce per voce. Quello che il ramo ha già fatto sta nella tabella in testa alla lista. Una voce è finita quando ci sono la foto prima e dopo, i test verdi e il suo gruppo di controlli `ok`. I numeri sono punti di partenza, provati su foto o su disegni: si ritoccano guardando, senza cambiare la regola. I «dopo» del capitolo 2 sono disegni fatti dalle foto e dai numeri dei temi, non l'app.

**Le foto.** I nomi `<nome>.png` sono quelli della Preview, sui rami scritti sopra. Una foto è larga 1080 px per 411 dp: 2.625 px per dp.

## 1. L'idea

1. Fogli di vetro sottili su uno sfondo calmo: un filo di luce sul bordo, il corpo piatto, un'ombra larga che quasi non si vede.
2. Il vetro sta solo dove dietro si vede lo sfondo, e solo sotto quello che da solo non si leggerebbe. Un livello solo: quello che sta sopra un vetro è piatto, un velo del colore del testo. Nelle pagine nessun vetro.
3. Il colore è dello sfondo e delle icone; l'interfaccia è neutra. L'accento pieno è del tasto da premere (uno per gruppo o domanda in vista) e di quello che è acceso; in una scritta piccola solo dove arriva a 4.5:1.
4. Cinque misure di carattere e tre pesi. I numeri grandi dei widget sono leggeri; sopra, un'etichetta piccola in maiuscolo.
5. Poche linee: nelle pagine una sola, a 24 dp; sulla Home un bordo solo e la stessa distanza tra le cose (E2). I raggi seguono una regola sola (E33).
6. Sopra una foto un vetro o resta vetro o diventa un foglio del suo colore: mai un grigio a metà. Una pagina sta su un piano di quel colore.
7. Tanto spazio: una schermata dice una cosa, e quello che si tocca una volta sola sta chiuso.
8. Quello che lo distingue, e non è una copia: ogni tema è un mondo intero (uno sfondo disegnato da noi, che con meno vetri si vede di più; il suo vetro; i colori che dà a tutto il telefono); la luce sul filo segue il telefono; le icone hanno la forma scelta e possono essere di vetro; i widget si fanno a mano; Ambra e Carta non somigliano a nessuno.
9. Non deve più avere: cuscini e rilievi, bordi spessi, lucido sui tasti, ombre pesanti, doppi fili sulle icone, placche bianche nei temi scuri, vetri dentro vetri, pile di schede, quattro macchie d'accento in un gruppo, tre bordi diversi sulla Home, grigio latte.
10. Ogni correzione sta nelle regole: un tema e un widget sono file di dati, gli shader restano 8, niente lavoro in più mentre qualcosa si muove, ogni testo in due lingue, caratteri fino al 200%, TalkBack, nessuna dipendenza, nessun permesso.

## 2. Dove sta il vetro

> **Il vetro sta solo dove dietro si vede lo sfondo, e solo sotto quello che da solo non si leggerebbe. Dove si legge e si sceglie c'è una pagina, e una pagina non ha vetri.**

Chi scrive il codice si fa tre domande, in quest'ordine:

1. **È in una pagina?** Una pagina copre tutto lo schermo e si apre per leggere e scegliere: Aspetto, Misure, Ricerca, Licenze, Widget, il banco dell'editor, la scelta di un'app nell'editor. Lì tutto è piatto, sul piano. Sola eccezione: una finestra sulla Home (la scheda di un tema, la miniatura dello sfondo, l'anteprima di un widget, un campione), che mostra il vetro com'è sulla Home.
2. **Sta sopra un altro vetro?** Allora è piatto, `ink` al 9% (`QUIET`, `ui/Kit.kt:113`). Mai un vetro su un vetro.
3. **Sta sullo sfondo: si legge da solo?** Una scritta col corpo di almeno 24 dp (19 se ha peso 700) che arriva a 3:1, una più piccola che arriva a 4.5:1, un segno a 3:1, un'icona col suo corpo: niente vetro. Se no, un vetro solo per tutto l'oggetto (come si misura: V2).

Due fondi non sono vetro. Sotto quello che galleggia per poco (menu, domanda) c'è un'**ombra**: il nero al 34% nei temi scuri e al 14% nei chiari, che c'è già (`home/TileMenu.kt:142` e `:189`); lì sopra un vetro resta acceso. Una pagina ha un **piano** del colore del vetro; lì sopra un vetro si scioglierebbe, perché lo shader legge lo sfondo e non quello che l'app gli mette dietro. myGlass resta un'app di vetro: il vetro è sulla Home e sopra l'elenco delle app, dove c'è uno sfondo da vedere attraverso. Nel dubbio se ne toglie uno; e se una scritta non si legge, prima si cambia il fondo.

### Cosa c'è sotto: tre stati

Oggi `LocalOnPane` (`ui/Kit.kt:116`) è un sì o no, dato solo da `Card` (`:191`) e letto solo da `quiet()` (`:120-121`). Diventa un valore con tre stati:

| Sotto c'è | Dove | Tasti quieti, scelte, campi, X | Icone di vetro | Un gruppo di una pagina | Un widget |
|---|---|---|---|---|---|
| lo sfondo | Home, elenco delle app, dentro una finestra; una pagina non ancora passata al piano | di vetro solo quelli che la mappa nomina | di vetro | una `Card` di vetro, come oggi | sta qui e solo qui: la sua lastra è vetro, `auto` segue V2 |
| un piano | le pagine | piatti, `ink` 9% | piatte: il segno su `ink` 9% | titolo e spazio, nessun riquadro | mai: nelle pagine sta in una finestra |
| un vetro | menu, domanda, scheda della misura, scheda di «Regola», cartella aperta e grande, dock, riquadro dei risultati, la lastra di un widget | piatti, `ink` 9% | piatte (E12), `ink` 6% dove il vetro è chiaro | non c'è | mai |

Una finestra rimette «lo sfondo» per quello che ha dentro. `WidgetView` dà «un vetro» alle sue parti solo quando ha la lastra.

### La mappa

| Dove | Cosa | Vetro | Nel codice, e la voce |
|---|---|---|---|
| Home | Orologio grande | no; la lastra torna da sola dove non si leggerebbe | cifre col corpo di 122 dp; sul suo sfondo sta senza lastra in 8 temi su 9 (V2) |
| Home | Batteria, Oggi, gli altri widget piccoli | sì, una lastra ciascuno | scritte piccole e segni sottili; due riquadri gemelli restano gemelli |
| Home | Widget di un'altra app | come oggi: solo dove si perderebbe | `paneBehind`, `home/GuestTile.kt:218-234` |
| Home | Icone a colori, nomi | no | hanno il loro corpo |
| Home | Icone di vetro | sì sullo sfondo, piatte sopra un vetro o un piano | sono lo stile del tema, non un fondo (`apps/AppIcon.kt:63-65`; E12) |
| Home | Cartella chiusa, cartella grande | sì | è il suo corpo (`home/FolderIcon.kt:164`); nel dock è una tessera piatta (E12) |
| Home | «Cerca», dock | sì | `home/HomeScreen.kt:633` e `:441` |
| Home in modifica | Il meno | no: un disco piatto | oggi un vetro per riquadro (V9) |
| Home in modifica | Un widget senza lastra | no: un filo di 1 dp, solo in modifica | se no non si vede quanto è grande (V9) |
| Home in modifica | La barra | sì, una capsula sola | V9 |
| Sopra la Home | Menu, domanda | sì, uno, con l'ombra sotto | `home/TileMenu.kt:203` e `:148`: restano `Card` |
| Sopra la Home | Scheda della misura | sì, una, al posto del dock | `home/GuestTile.kt:316`; finché non c'è la cornice di E36 (V11) |
| Sopra la Home | Cartella aperta | sì, uno; dentro tutto piatto | `home/OpenFolder.kt:305`; E12 |
| Elenco delle app | Campo di ricerca | sì, una capsula col segno delle opzioni dentro | oggi due vetri: `ui/Kit.kt:356`, `search/Pages.kt:76` (V4) |
| Ricerca | Risultati | sì, un riquadro solo; le app trovate restano icone sullo sfondo | oggi un vetro per gruppo: `search/Results.kt:249-252` (V4) |
| Pagine | Aspetto (anche la prima volta), Misure, Ricerca, Licenze | no | piano; X, tasti, scelte e campi piatti (V1, V3) |
| Pagine | Widget | no; ogni anteprima è un pezzo di Home col suo filo | V8; fino ad allora resta com'è |
| Pagine | Editor dei widget | sopra, la scena: una finestra sullo sfondo, il widget, i tasti in una capsula di vetro. Sotto, il banco: piano | V10; fino ad allora resta com'è |
| Pagine | Scelta di un'app nell'editor | no | oggi campo e X di vetro e nomi sullo sfondo sfocato (`widget/Editor.kt:519-549`): 2.1:1 in Monokai (V10) |
| Sfondo | «Regola» | sì: la scheda dei cursori; titolo e «Fine» sullo sfondo | lì si guarda lo sfondo intero (`ui/WallpaperEditor.kt:219-232`): resta `Card`, niente piano |

### Il piano, in numeri

Il piano è `glass.tint` al 92% sopra `Backdrop.soft`: un rettangolo pieno, nessuno shader. È lo stesso materiale del «foglio» di E1 e lo stesso 0.92: una costante sola (`theme/GlassTheme.kt`), che il cursore Trasparenza non tocca. Regge anche sopra la foto peggiore (tutta nera dietro un vetro chiaro, tutta bianca dietro uno scuro).

**Lo disegna chi ospita la pagina, non la pagina.** Messo in `Page` scivolerebbe con lei: salirebbe di un quattordicesimo di schermo in 260 ms, e tra una pagina e l'altra lo sfondo passerebbe al 43% (`MainActivity.kt:188-193`). I posti che ospitano una pagina sono due: `Root`, tra la Home e l'`AnimatedContent`, con un'alfa sua letta nel blocco del livello e la durata di `cover` (`home/HomeScreen.kt:194-204`); `SearchPages` (`search/Pages.kt:95-100`), con la sola dissolvenza. Tra due pagine resta fermo a 1; se ne va per «Regola» e per una pagina non ancora passata. **Le barre** di Android seguono chi c'è sotto, separatamente in alto e in basso: `bars()` (`MainActivity.kt:115-120`, chiamata a `:163`) prende due valori; chiaro o scuro si ricava da `glass.tint`.

| Tema | Piano sul suo sfondo | Testo | Secondario 74% | Filetto 12% | Sulla foto peggiore: piano, testo, secondario |
|---|---|---|---|---|---|
| Chiaro | `#FCFCFC` | 16.4 | 7.2 | 1.28 | `#EBEBEB`, 14.7, 6.8 |
| Scuro | `#394352` | 8.3 | 5.4 | 1.38 | `#4B5564`, 7.0, 4.7 |
| Carta | `#FEFEFD` | 15.8 | 7.0 | 1.27 | `#EBEBEB`, 14.4, 6.6 |
| Monokai | `#3C3C35` | 9.3 | 5.9 | 1.40 | `#4A4B43`, 8.3, 5.4 |
| Ambra | `#000000` | 19.2 | 10.3 | 1.25 | `#141414`, 17.1, 9.6 |
| Laguna | `#0B3A4A` | 10.0 | 6.3 | 1.39 | `#1F4A58`, 8.8, 5.7 |
| Velluto | `#3D1D54` | 11.4 | 7.0 | 1.39 | `#4A2E60`, 10.0, 6.3 |
| Duna | `#FCE3C0` | 12.8 | 6.1 | 1.26 | `#EBD5B4`, 11.7, 5.8 |
| Alba | `#FCF9FC` | 15.5 | 6.9 | 1.27 | `#EBEBEB`, 13.9, 6.5 |

Contrasti nel punto peggiore del piano, contati due volte da due persone. Perché 0.92 e non meno: a 0.86 in Monokai le bande tornano dietro le righe. Senza piano non si legge: scritto sullo sfondo sfocato il testo è a 2.1:1 in Monokai, 3.1 in Laguna e in Velluto, 3.8 in Scuro. **Scuro**: il piano `#394352` è del colore delle schede di oggi, ma 1.5 volte più chiaro del vetro come si vede sulla Home (`#212730`). **Ambra**: piano nero pieno, filetti a 1.25:1 e scelte quiete a 1.16:1. **Chiaro, Carta e Alba**: piani quasi bianchi, li distinguono l'accento e la riga dei temi. I numeri della pagina senza schede (margini, titoli, righe, filetti) sono nel capitolo 3.

### Cosa può scegliere l'utente

| Scelta | Dove | Di partenza |
|---|---|---|
| La lastra dietro un widget di myGlass | menu del riquadro: «Metti un vetro dietro», «Togli il vetro» (testi che ci sono già); la scelta resta nel riquadro (V6) | orologio grande: da sola, solo se serve; gli altri: vetro |
| Per cosa è disegnato un widget | editor, «Sfondo»: Vetro, Colore, Nessuno e il nuovo «Solo se serve» (V2) | quello del file |
| La lastra dietro un widget di un'altra app | menu del riquadro (c'è già) | da sola, dove si perderebbe |
| Icone di vetro o a colori; trasparenza, satinatura e rilievo | Aspetto (ci sono già), con una lastra di prova sopra i cursori (V5) | come il tema |
| Quanto si legge sopra una foto | «Regola»: sfocatura e scurimento (c'è già); è il modo di cambiare il fondo invece di rimettere un vetro | la foto com'è |
| Vetro nelle pagine | nessuna scelta | no |

Nessun interruttore nuovo in Aspetto e nessun campo nuovo delle impostazioni.

### Quanti vetri, prima e dopo

| Schermata | Oggi | Dopo |
|---|---|---|
| Home nuova, icone a colori (Chiaro, Scuro, Duna, Alba) | 5, il 51% dello schermo | 4, il 30%. In Velluto restano 5: lì la lastra serve |
| Home nuova, icone di vetro (Carta, Monokai, Ambra, Laguna) | 17 | 12 (con E12) |
| Home che c'è già | 5 | come una nuova se l'utente dice sì alla terza domanda (V13); se no 5, finché non tocca «Togli il vetro» |
| Home sopra una foto piena di dettagli | 5 | può restare 5: la lastra torna dove l'orologio non si leggerebbe |
| Home in modifica: Monokai; icone a colori | 33; 21 | 12; 4 |
| Elenco delle app | 2, più le icone se sono di vetro | 1, più le icone |
| Risultati della ricerca | 6 | 2 |
| Cartella aperta con 12 app, Monokai | 13 | 1 (E12) |
| Menu, domanda, misura, «Regola» | 1 | 1 |
| Aspetto | 12, più le immagini dei temi | 0 nella pagina; nelle due finestre la lastra di prova e i campioni |
| Misure, Ricerca (la pagina), Licenze | 3, 4, 2 | 0 |
| Widget; editor; scelta di un'app | 6 in vista; 6; 2 | i soli widget col loro vetro; 2; 0 |

Contati nel codice (`glass(`, le 24 chiamate di `Card`, `Fold`) e sulle foto; le parti di schermo misurate su `home-dark.png`.

### Le tre domande all'utente

> **Risposta del 25 dicembre**, con parole sue: «I vetri servono per mettere in rilievo qualcosa, dove serve.. no che ogni riquadro deve avere un vetro». Vale più dei consigli qui sotto: pagine **B**; Home: anche Batteria e Oggi `auto`, cioè col vetro solo dove senza non si leggono, e senza spaiare due gemelli affiancati (vale il verdetto più severo dei due); terza domanda **sì**. La prova è sulle foto vere, coi nove temi.

1. **Home: A com'è adesso, B il vetro solo sotto i widget piccoli, C nessun vetro sotto i widget.** Consiglio **B**. A lascia la lastra più grande, il 21% dello schermo, sotto la sola scritta che non ne ha bisogno. C spaia i due gemelli e non si legge: senza lastra «Oggi» è a 2.8:1 in Scuro e a 2.2:1 in Monokai dove passa la fascia, la Batteria a 2.0:1 in Monokai.
2. **Pagine: A con le schede di vetro, B senza schede.** Consiglio **B**, col piano al 92%.
3. **La Home che ha già: l'aggiornamento mette l'orologio nuovo al posto del vecchio, solo nei widget mai modificati?** Consiglio **sì** (V13). Se no resta com'è, e il vetro lo toglie lui dal menu dell'orologio.

**Un avviso onesto.** Sopra una foto piena di dettagli la lastra dell'orologio può tornare da sola: sul telefono dell'utente (Chiaro su un fondo scuro, che io non ho visto) B può essere uguale ad A per l'orologio. Il rimedio è nel fondo: «Regola».

**Regge comunque.** Con **A** l'orologio di serie resta `glass` nel suo file; restano V14, V6 e V13, e `auto` resta una scelta dell'editor. Con **C** Batteria e Oggi diventano `auto`: la regola di V2 conta già anelli e barre. Con le **schede** la costante di V1 resta su «sfondo» e il gruppo nuovo è la `Card` di oggi: restano buoni E7, le righe da 48, `soft` 0.74, l'86% sul fondo quieto, V15 e tutta la Home. Con **no** alla terza V13 serve solo a «Togli il vetro», e le foto di una Home nuova gli si mandano dicendo che è una Home nuova.

## 3. Il sistema

### Il materiale: un foglio di vetro

| Parte | Numeri | Dove sta |
|---|---|---|
| Filo di luce | largo 0.7 dp (mai meno di 1.25 px); tutto intorno `outline` 0.10–0.15, e 0.45–0.50 in Ambra (senza ombra) e in Carta (ombra 0.16), e sul velo di una Home scura mai meno di 0.30, e mai meno di 0.255 di filo che si vede (`outline` × `rim`; Scuro e Monokai 0.51, Laguna 0.43, Velluto 0.64), così è uguale di giorno e di sera: su una foto quasi nera il velo ha la luce della foto, e una cartella chiusa si riconosce solo dal filo; dal lato della luce `rim` 0.4–1.0 | `glass.agsl`, `Cut.kt`, file del tema, `Cover.kt` (`veiled`) |
| Corpo | piatto: `relief` del tema 0–0.30 (sette temi su nove a 0.14 o meno; Duna 0.22, Laguna 0.30). Il bordo che piega la luce è `bevel × (0.3 + 0.7 × relief / 0.75)`: 6–8 dp su una scheda, 3–4 su un'icona | `Cut.kt`, `GlassTheme.kt` (`DEEP`) |
| Ombra | `shade` 0.12–0.16 nei temi chiari, 0.28–0.34 negli scuri, 0 in Ambra; sopra una foto nera, e mai oltre 0.12 in nessuno; metà della forza al bordo, finita entro 30 dp. Scheda `lift` 26 / `drop` 8; icona e capsula 12 / 4 | `glass.agsl`, `Glass.kt`, `Cover.kt` (`overPhoto`) |
| Lente | `bend` del tema, moltiplicato per il rilievo: su un foglio quasi non c'è. `split` 0 in Ambra, Carta e Velluto; 0.05–0.06 negli altri; 0.10 Alba, 0.12 Laguna | file del tema |
| Copertura | del tema, sul suo sfondo: oggi 0.10–0.62, dopo E13 ed E15–E17 0.22–0.80. Sopra una foto: quella, o un velo solo per tutta la Home, che copre il meno che lascia leggere, da 0.30 in su (capitolo 9, punto 1). Quello che galleggia e si legge: almeno 0.78, con `frost` 1 e `vivid` 1 (E4). Il piano: 0.92 | `Cover.kt`, `GlassTheme.kt`, `Kit.kt` |
| Colore dietro | `vivid` 1.0–1.6; nei temi chiari non oltre 1.35 | file del tema |
| Angoli | curva continua, `corner` 2.2–3.6; i raggi in E33 | `Squircle.kt`, `Glass.kt` |

### I caratteri

| Nome | sp | Peso | Dove |
|---|---|---|---|
| `Title` | 30 | Bold, Display, −0.4 | titolo della pagina |
| `Section` (nuova, E7) | 22 | SemiBold, Display, −0.3 | titoli di sezione; risultato grande di un conto |
| `Head` | 16 (oggi 17) | SemiBold | titolo di un gruppo, tasti, valore tra più e meno |
| `Body` | 16 | Regular | righe e testo |
| `Small` | 13.5, riga 18 | Regular; Medium per etichette e scelte | dettagli, etichette dei comandi |
| `Label` | 12 | Medium | nomi sotto le icone, didascalie |
| Widget | etichetta 13.4 dp · riga 16 dp · numero grande | 600 · 500 · 300 | frazioni del riquadro: sono dp, non sp, e non seguono i caratteri del telefono |

Tre pesi nelle pagine (Regular, Medium, SemiBold); Bold solo il titolo della pagina; 300 solo i numeri grandi dei widget. Sopra i 22 dp un widget usa il taglio Display, che ha 100, 300, 400, 600 e 700: lì un 500 scritto nel file è disegnato a 400. Il testo secondario è `soft`: il testo al 74% (oggi 66%, `ui/Theme.kt:22`); sopra un fondo quieto (hint e segno di un campo, dettaglio sulla riga migliore) 86%: col 74% scenderebbe a 3.9:1.

### Le pagine e gli spazi

| Cosa | Numeri | Dove |
|---|---|---|
| Margini | 24 dp a sinistra e a destra per tutto: titolo, testi, righe, comandi, X. Una linea sola | `ui/Page.kt:40` e `:50` |
| Titolo della pagina | 30 Bold, in `ink` (oggi `onWallpaper`) | `ui/Page.kt:54` |
| Titolo di sezione; di gruppo | 22 SemiBold; 16 SemiBold; in `ink`, 32 dp sopra ognuno; il titolo di gruppo è un componente solo, detto a TalkBack come intestazione | `ui/Fold.kt:50-56`, `ui/Theme.kt:74` |
| Gruppi | spazio e titolo, nessun riquadro; dentro 8 dp tra un'etichetta e il suo comando, 20 tra due sottogruppi | `ui/Kit.kt:190-197` |
| Cima della pagina | sfumatura 24 dp, primo gruppo a 24 (E32) | `ui/Page.kt:38`, `:41` |
| Righe | alte almeno 48 dp; 56 con una riga di dettaglio o se aprono qualcosa; di un menu 48 | `ui/Kit.kt:110` (oggi 44) |
| Filetto | 1 dp, `ink` 12%, da 24 a 24, solo tra due righe della stessa lista | |
| Scheda chiusa (`Fold`) | una riga da 56 dp: titolo, com'è messa a destra in 13.5 secondario, freccia | `ui/Fold.kt:95` |
| Finestra sulla Home | un buco nel piano: lo sfondo nitido di quel punto dello schermo, raggio 24, filo di 1 dp `ink` 18% (V5) | `ui/LookScreen.kt:475` ha già quel filo |
| Quello che si preme | disegnato alto 40 dp, toccato da 48 (V15) | `ui/Kit.kt:107`, `:124-131`, `:144`, `:166`, `:279`, `:331-333` |
| Home | a 411 dp di larghezza, quelli dell'emulatore: margine 18; bordo dei vetri e delle icone a 33; 30 tra due riquadri; il vetro del dock a 14 dp dal bordo delle sue icone (E2). A 360 e a 448 dp si ricalcola dalla griglia | `home/HomeScreen.kt:126-148` |
| Tratto dei segni | 1.6 dp ovunque; 1.8 accanto a un testo SemiBold (E18) | `ui/Glyphs.kt` |

Tutte le altezze sono minime: crescono coi caratteri.

### I comandi: uno stile ciascuno

| Comando | Com'è |
|---|---|
| Tasto principale | capsula piena d'accento, alta 40, testo 16 SemiBold nel colore che ci si legge meglio (E29). Uno per gruppo o domanda in vista |
| Tasto quieto, scelta, X | `ink` 9%, piatti dove sotto non c'è lo sfondo; di vetro solo quelli che la mappa nomina. La scelta fatta oggi è piena d'accento; con E3 diventa `ink` 88% |
| Selettore a segmenti | solo dove la scritta più lunga delle due lingue ci sta coi caratteri al 200%: si misura. Se no restano etichette che vanno a capo (E3) |
| Interruttore | 52 × 31; spento `ink` 16%, acceso accento; pomello bianco con un'ombra che non esce dalla capsula |
| Cursore | binario di 4 dp `ink` 16%, parte piena d'accento, pomello bianco di 23.5 dp con ombra morbida; disegnato alto 36, toccato da 48 |
| Campo | piatto, `ink` 9%, raggio 16; di vetro solo se chi lo chiama lo chiede (`onGlass`, `ui/Kit.kt:351-359`): quello sopra l'elenco delle app (`home/Library.kt:191`) |
| Più e meno | due tondi da 40, `ink` 9%, il valore in mezzo |
| Riga che apre una pagina | la riga intera, con una freccia a destra: niente etichetta «Apri» (V7) |
| Domanda | al centro, larga al massimo 320, raggio 24; «Annulla» quieto e l'azione principale a destra; coi caratteri grandi i due tasti vanno in colonna (E24) |

### Icone e nomi

| Cosa | Numeri |
|---|---|
| Misura | `minOf(cellW × 0.68, cellH × 0.66, 66 dp)`: 64 dp su uno schermo largo 411; la forma è quella scelta in Aspetto |
| A colori | un filo di luce solo (2.4% del lato, alfa 96); ombra `shade × 0.35`, sfocata 10 dp, 3 dp più giù; la placca delle icone vecchie è del colore del tema (E10), e sopra una foto, sotto un tema scuro, quasi grigia come su una Home girata |
| Di vetro | sullo sfondo un vetro `Pane.Icon` (bordo 3–4 dp, `lift` 12, `drop` 4); su un vetro o su un piano una tessera piatta `ink` 9%, 6% nei temi chiari (E12); il disegno di un'icona vecchia al 64% del lato, in due livelli (E11) |
| Nome | `Label` 12 Medium, una riga, a 6 dp dall'icona; l'alone in E30 |
| Cartella chiusa | un vetro e nove mini, senza placchette (E26) |
| Meno, in modifica | disco piatto di 22 dp, area di tocco 48 (V9) |
| «Cerca» | capsula di vetro alta 34, `Small` Medium, segno di 16 dp |

### I widget di myGlass

| Cosa | Numeri |
|---|---|
| Riquadro | il vetro del tema, raggio 30 (20 per una cella sola); l'orologio grande è `auto`: senza lastra dove si legge (V2) |
| Etichetta | maiuscolo, 600, `h` 0.075 (13.4 dp), in cima (`y` 0.03 in un riquadro di due file), sulla riga dove cominciano la copertina di «In riproduzione» e oggi dell'«Agenda»: da nudo a circa 9 dp dall'alto; nell'accento dove arriva a 4.5:1, se no nel colore del testo (V14) |
| Numero grande | 300, `h` 0.50–0.68; non si restringe mai: provare le cifre più larghe |
| Riga piccola | 500, testo pieno, `h` 0.09 (16 dp); non si restringe mai: provare «settembre 2026» e «September 2026» |
| Anello | `thick` 0.2 (7–8 dp); il numero dentro a 400, con 15 dp d'aria per parte |
| Ritmo | spazi uguali tra le righe (28 dp); sotto, non più di una volta e mezza quello sopra |
| Mai | due misure a un punto di distanza; un testo che cambia misura col contenuto; più di tre pesi |

Le misure in dp valgono col riquadro di oggi, alto 216 dp. Dopo E2 è alto 199.5: l'etichetta passa a `h` 0.08, la riga piccola resta 0.09, l'anello è di 7.1 dp.

## 4. La lista

### Cosa ha già fatto il vetro nuovo (9e48b8c)

| Cosa sapeva di vecchio | Su main | Sul ramo | Resta |
|---|---|---|---|
| Cuscino sui riquadri | bordo sfumato per 7 dp e più | piatto dopo 2 dp (`relief` 0.12) | guardare Laguna sul telefono |
| Ombra pesante | nel canale tra due riquadri luce 11 su uno sfondo di 28 (Scuro) | 16 | niente |
| Lucido sul tasto principale | un vetro colorato col suo riflesso | capsula piatta d'accento | il testo sopra: E29 |
| Pomelli col contorno | sì | ombra morbida, niente contorno | l'ombra dell'interruttore esce dalla capsula (revisione, `occhio/F2`) |
| Altezze dei comandi | ognuno la sua | 40 quello che si preme, 44 la riga | righe a 48 (V3), tocco a 48 (V15) |
| Orologio grande | ora sopra, data sotto | data in maiuscolo nell'accento sopra l'ora, cifre leggere | la lastra (V2), il colore (V14), la misura (E9) |
| Tema chiaro su foto scura | `#B8B9BB` | `#CFD0D2` | E1 |
| Nastri degli sfondi | ombre forti | più leggere in Chiaro, Scuro e Monokai | E5, E13, E14 |

Regge, dalla revisione: i 20 numeri che il codice dà allo shader sono quelli che lo shader legge; gli shader restano 8; `measures` dice 18 vetri disegnati e 0 shader fatti, `folder-moves` 22; 424 test verdi. `search-top` è caduto una volta su tre per un errore dello script (`ZeroDivisionError`), non dell'app. I difetti da correggere trovati dalla revisione sono nel compito della seconda passata.

### A che punto è ogni voce

- **Seconda passata**, in quest'ordine: E7; V1, V3, V5, V15 insieme; V2, V14, V6, V13 insieme; E1, E4, E29, E32; i soli dati E8, E9, E15, E16, E17, E28; in coda, con gli sfondi da ridisegnare, E5 ed E13.
- **Parte 2**: V7 per prima, poi E3, E2, E12, E10, E11, E18; le pagine V8, V10, E6, E20, E24 con V11, V9, E26, V12; E14 un tema alla volta; E30, E31, E33, E34.
- **`focus`**: V4, E19, E37 (il compito non è ancora scritto: ci sono solo le proposte). **`resize`**: E36. **Coordinatore**: E35.
- **Tolte**: E21 (è V7), E22 (è V8), E23 (è V10), E25 (è V9), E27 (è V3).

### Molto

**V1 · molto · seconda passata · Il piano al posto delle schede.** Dove: Aspetto, Misure, Ricerca, Licenze; Widget ed editor restano com'erano fino a V8 e V10. Foto: `look-more-dark.png`, `measured.png`. Cosa non va: una pagina è una pila di schede di vetro, undici in Aspetto: pannelli uno sull'altro per dire cose che si leggono; in Monokai le bande dello sfondo passano dietro i numeri di Misure. Come: (1) il piano lo disegna chi ospita la pagina, come scritto nel capitolo 2; `Page` (`ui/Page.kt:33`) e `ui/LicensesScreen.kt:41` non disegnano nessun fondo, dicono solo «sotto c'è un piano». (2) Le barre in due valori. (3) Un gruppo nuovo in `ui/Kit.kt`, qui `Block` (un nome che non urti `search.Group`): su un piano è titolo e spazio, senza vetro e senza margini suoi; dove sotto c'è lo sfondo è la `Card` di oggi. Lo usano le 17 chiamate che stanno in una pagina: `ui/LookScreen.kt:201`, `:212`, `:234`, `:275`, `:314`, `:320`, `WholePhoneCard` (`:339`), `WallpaperCard` (`ui/WallpaperEditor.kt:92`), `Fold` (`ui/Fold.kt:95`), `ui/MeasuresScreen.kt:70` e `:76`, `ui/SearchScreen.kt:41`, `:48`, `:58`, `ui/LicensesScreen.kt:46`, `widget/Gallery.kt:84`, `guest/Offers.kt:81`. `Card` resta com'è per le tre che galleggiano (`home/GuestTile.kt:316`, `home/TileMenu.kt:148`, `ui/WallpaperEditor.kt:232`) e per il banco dell'editor (`widget/Editor.kt:338`, `:357`, `:388`, `:480`) fino a V10. (4) Una costante sola dice se le pagine hanno il piano, e la leggono tutti quelli che cambiano: il fondo, `Block`, i margini (24 contro 16 più 18), il colore dei titoli, il valore a tre stati, le barre. Vetri: Aspetto da 12 a 0, Misure da 3 a 0, Ricerca da 4 a 0, Licenze da 2 a 0.

**V2 · molto · seconda passata · L'orologio grande senza lastra, e la lastra solo se serve.** Dove: Home; per una Home che c'è già, V13. Foto: `home-dark.png`, `home-light.png`. Cosa non va: cinque vetri coprono il 51% dello schermo, e il più grande (il 21%) sta sotto cifre che si leggono da sole: lo sfondo, che è il tema, non si vede. Come:
- **Il dato.** `widget/WidgetSpec.kt:91-96`: un quarto valore di `Ground`, `auto`: disegnato per stare sullo sfondo. `assets/widgets/1-clock.json`: `base.ground` `auto`, etichetta `x` 0.022, ora `x` 0.008 (il bordo che si vede sta sulla linea delle icone, a 33 dp). Batteria e Oggi restano `glass`. `none` resta com'è: le Home che ci sono non cambiano.
- **La regola**, una funzione pura in `glass/Cover.kt` coi suoi test. Legge `Backdrop.sharp`, cioè lo sfondo come si vede (già sfocato o scurito se l'utente l'ha regolato), un punto ogni 4 px, sotto la scatola di ogni parte presa sempre senza rientro, e toglie il 2% dei punti a ogni capo; non la copia sfocata e non il decimo di `lights` (`glass/Cover.kt:64-68`), che su 140 casi dicevano «nudo» 11 volte dove una fascia taglia le cifre. Contano scritte, anelli, barre, forme, mese e quadrante, col loro `alpha`; non contano foto, icone, vetri interni e il binario al 18% (`widget/WidgetView.kt:222`, `:228`). Soglie: 4.5:1 per una scritta; 3:1 se il corpo impaginato (quello di `fit`, `:295-335`, dato alla funzione da chi la chiama) è di almeno 24 dp, o 19 con peso 700; 3:1 per i segni. Le parti `ink` prendono una sola delle due tinte di `onWallpaper`: quella con cui arrivano tutte alla soglia, e a parità quella dei nomi delle icone (oggi è sempre `theme.named(part.colour)`, `:200`: Chiaro sopra una foto scura scriverebbe scuro su scuro). Una parte colorata tiene il suo colore se arriva alla soglia, se no prende la tinta del testo. Tutte ci arrivano: nudo. Se no: lastra. Un tipo di parte che la regola non conosce: come `glass`. Chi ha già la lastra la tiene finché le soglie non sono passate di un decimo (4.95 e 3.3). Casi fissi nei test: lo sfondo di Scuro con l'orologio quattro righe più giù e quello di Laguna tre righe più giù dicono lastra. Sui 140 casi: 117 nudi, 2 dei quali sotto soglia (il filo dorato di Ambra su due lettere, 3.2:1: a occhio si leggono); 23 lastre, 7 per prudenza.
- **Quando.** Fuori dal main thread, quando cambiano tema, sfondo o posto: mai mentre si disegna. Il verdetto di ogni riquadro sta in uno stato della Home, come `guests.behind` (`home/GuestTile.kt:277-291`): lo leggono il disegno, il menu di V6 e il riquadro in mano, che resta com'era quando è stato alzato. Finché il primo verdetto non c'è il riquadro è nudo, nel colore dei nomi delle icone.
- **La lastra che torna** è quella del tema, con la copertura che `clearOver` (`glass/Cover.kt:39-61`) dà per le luci di quel riquadro e mai meno di quella degli altri widget; anche dove l'utente ha mosso Trasparenza, perché arriva solo per far leggere. Nei 23 casi: etichetta da 4.7:1, cifre da 4.9.
- **Il rientro.** Un widget disegnato per stare nudo (`auto`, `none`) che ha un bordo intorno, la lastra o un'anteprima grande quanto lui, impagina le parti 16 dp più dentro per lato; uno disegnato per un fondo (`glass`, `colour`) non si sposta mai. Sta in un punto solo, usato dal disegno (`widget/WidgetView.kt:198-199`), dai tocchi dell'editor (`widget/Editor.kt:249-262`) e dalle misure dello script (`thin_part`, `.github/preview-release.py:2672-2694`). Con la lastra l'orologio ha l'etichetta a 23 dp dal bordo, come oggi, e le cifre da 104 dp invece di 122.
- **Editor.** `widget/Editor.kt:364-369`: quarta scelta di «Sfondo», «Solo se serve» / "Only if needed" (`ground_auto`), e sotto una riga `Small` secondaria: «Il vetro arriva solo dove lo sfondo non lascia leggere.» / "Glass comes only where the wallpaper makes it hard to read." Nella scena un `auto` è sempre nudo, nella tinta scelta quando l'editor si apre. Nella pagina Widget, fino a V8, è disegnato con la lastra.
- **Preview.** Un controllo nuovo nella release: sullo sfondo di Scuro l'orologio al suo posto non ha la lastra, spostato quattro righe più giù ce l'ha. Vetri: da 5 a 4, dal 51% al 30% dello schermo.

**V13 · molto · seconda passata · Le Home che ci sono già.** Foto: `published-after-1.png`: dopo l'aggiornamento la Home ha l'orologio di prima, con la lastra. Cosa non va: un riquadro tiene la copia del suo widget (`home/HomeLayout.kt:23`, `MainActivity.kt:270-277`), senza legame col file: chi ha detto «troppi vetri» avrebbe gli stessi cinque vetri, e le foto gli mostrerebbero una Home nuova. Come: una funzione pura in `widget/`, coi suoi test. Un riquadro la cui copia è uguale, dopo la decodifica (i valori di partenza non sono scritti, `theme/GlassTheme.kt:8-13`), a un widget di serie pubblicato come va sulla Home (`spoken`, `widget/WidgetSpec.kt:124-127`) prende il widget di adesso con lo stesso nome di file; posto, celle e scelta della lastra restano. Una copia modificata non si tocca mai. I nove file di serie sono identici in v0.1.0, v0.1.1 e v0.3.0; quelli che il ramo cambia (oggi `1-clock.json`, `3-date.json`, `5-month.json`; con E8 anche `2-battery.json`) restano nell'APK come dati (`assets/widgets/before/`, presi da `git show v0.3.0:`): nessun codice per i prossimi. Si applica dove la Home viene letta, quindi anche a una copia arrivata da un altro telefono, **se l'utente dice sì alla terza domanda**; e sempre quando «Togli il vetro» (V6) cade su una copia di serie vecchia, che senza lastra avrebbe l'ora a 45 dp dal bordo. Nei file di prova delle impostazioni oggi non c'è nessuna copia di serie: ne va aggiunta una Home scritta dalla versione pubblicata (`published-settings-before.json`, tra i risultati della release). `published-settings` (`.github/preview-release.py:2996-3010`) impara quali copie cambiano e che «Fatto a mano» no, o diventa `FAIL`.

**V3 · molto · seconda passata · Titoli, righe e filetti: una linea sola a 24 dp.** Dove: tutte le pagine; con V1, dopo E7. Foto: `look-more-dark.png`. Cosa non va: tolte le schede, i gruppi devono distinguersi da soli; oggi i bordi sinistri sono tre (16, 24, 35 dp: revisione, `occhio/F4`) e il titolo di una scheda pesa quanto quello di una sezione. Come: i numeri della tabella «Le pagine e gli spazi». Nel codice: `ui/Page.kt:40` da 16 a 24, `:50` la X finisce a 24; `PageSide` (`ui/LookScreen.kt:430`), `RowEdge` (`:433`) senza i suoi 3 dp, `ui/ThemeRow.kt` e i 19 dp scritti in `ThemeRowTest.kt:13` seguono; `Section` senza i suoi 18 dp (`ui/Fold.kt:55`). In `ink` e non in `onWallpaper`: titolo della pagina (`ui/Page.kt:54`), sezione (`ui/Fold.kt:53`), nomi dei temi (`ui/LookScreen.kt:515`); in `soft` la versione in fondo (`:327`) e la riga in fondo a Ricerca (`ui/SearchScreen.kt:63`). Il titolo di gruppo è un componente solo con `heading()`, usato da `Block` e da `Fold`, dove resta anche il tasto che apre e chiude (`ui/Fold.kt:97-109`): oggi è intestazione solo `Section`. Secondaria sopra un fondo quieto `ink` 86% (`ui/Kit.kt:372`, `:376`).

**E7 · molto · seconda passata, per prima · Caratteri: cinque misure, e un titolo di sezione vero.** Foto: `look-more-dark.png`, `look-end-dark.png`. Cosa non va: il titolo di sezione («Personalizza», «Altro») e il titolo di una scheda hanno la stessa misura, 17 sp SemiBold: la pagina non ha gradini; 17 e 16 sp stanno a un punto di distanza; il risultato di un conto ne aggiunge una sesta, 24. Come: `ui/Theme.kt`: `Type.Section` nuovo, 22 sp SemiBold `DisplayFont`, −0.3 sp; `Type.Head` da 17 a 16 (`:74`); `soft` da 0.66 a 0.74 (`:22`), obbligatorio col piano: Scuro sopra una foto chiara oggi è a 4.1:1. `ui/Fold.kt` `Section` usa `Type.Section`, con 32 dp sopra (oggi 16 più i suoi 12: 28). Le etichette dei comandi (cursore, più e meno): `Small` Medium, testo pieno. Il risultato grande di un conto (`search/Results.kt`, 24 sp) prende `Type.Section` con V4. Cambia il punto 8 di `.claude/compiti/look.md`, che chiedeva «titoletti piccoli»: un titolo piccolo scritto sullo sfondo non si leggeva, e la pagina vuole un gradino vero. Provare al 200%: «Personalizza» a 44 sp sta in una riga.

**E1 · molto · seconda passata · Sopra una foto: o vetro o foglio.** Dove: i vetri della Home e quello che galleggia, quando un tema sta sopra una foto o sopra il suo sfondo scurito; nelle pagine non serve più, c'è il piano. Foto: `read-light-after.png`, `read-dark-after.png`, `look-wallpaper-home.png`. Cosa non va: per farsi leggere il vetro si ferma alla copertura più bassa che basta, e quella è sempre un grigio a metà. Chiaro su scuro: riquadri `#B8B9BB` su main, `#CFD0D2` sul ramo, `#A8C2C1` sulla foto verde (copertura 0.77), `#B6B7B9` sul telefono dell'utente; Scuro su chiaro `#626E7E`. Come: due stati soli, in `glass/Cover.kt` `clearOver` (`:39-61`). Il vetro resta com'è disegnato solo se, dove la foto è più lontana dal suo colore, testo (4.5:1) e accento (2.1:1) si leggono e il riquadro resta del suo colore: per un vetro chiaro la soglia `least` che c'è già (`:50-54`), usata come prova e non come bersaglio, e mai più chiara della tinta (`min(tint, …)` alla riga 51: oggi Duna sopra una foto quasi bianca non trova nessuna copertura e finisce a 0.86; revisione, `temi-dati/T1`); per un vetro scuro la stessa rampa allo specchio, non la soglia fissa di 0.12 proposta all'inizio, che bocciava Monokai (+0.19) e Laguna (+0.15) sul loro stesso sfondo. Se no va in fondo, senza passi in mezzo: via il ciclo (`:55-59`). Il fondo di Trasparenza sale da 0.86 a 0.92 (`theme/GlassTheme.kt:125`): è la costante del piano. Detto chiaro: sul telefono dell'utente i riquadri diventano fogli al 92%, circa `#ECECEC` (testo 14.7:1): meno vetro, per scelta; Scuro su chiaro circa `#495564` (7.3:1), dove l'arancio è a 3.6:1: basta per un tasto pieno, non per una scritta piccola (V14). Il 0.92 sposta anche la metà sinistra del cursore per chi l'aveva mosso: va detto nelle note della versione. Da riscrivere: i test di `Cover.kt` (i nove temi sul loro sfondo restano com'è disegnato; Duna sopra una foto da 0.93 a 0.99 anche), il paragrafo di `docs/THEMES.md`, la frase sotto il cursore in Aspetto (due lingue), e quello che legge `look-wallpaper` (oggi 0.77). Da provare: il salto da vetro a foglio mentre si scurisce in «Regola», e un tema fatto da un utente.

**E4 · molto · seconda passata · Quello che galleggia e si legge: più coperto, senza colore dietro.** Dove: menu, domande, riquadro dei risultati, cartella aperta, scheda di «Regola», e le pagine non ancora passate al piano (Widget, editor); per le altre pagine cade. Foto: `menu.png`, `editor.png` (Monokai). Cosa non va: `readable()` copre il 66%: dietro il testo passano i colori dello sfondo (in Monokai scarto di 66 livelli). Come: `ui/Kit.kt:201` da 0.66 a 0.78, con sfocatura piena e colore non spinto: due campi facoltativi `frost` e `vivid` in `Pane` (`glass/Glass.kt:36-50`), letti in `cutOf` (`pane.frost ?: look.frost`); `readable` mette 1 e 1. `Pane.towards` (`home/OpenFolder.kt:329`) porta anche i due campi nuovi. Numeri che lo shader ha già: gli shader restano 8. Va fatta prima di V4.

**V4 · molto · `focus` · Un riquadro solo per i risultati.** Foto: `search-themes-dark-more.png`, `search.png`. Cosa non va: un vetro per ogni gruppo, coi titoli che galleggiano sullo sfondo tra uno e l'altro, più il campo e il tondo delle opzioni: sei vetri per una lista. Come: dopo E4 (con lo 0.66 di oggi nome del gruppo e dettagli scendono a 4.0:1 in Monokai; con E4 restano da 4.8). Un vetro solo (`search/Results.kt:249-252`), raggio 24, sotto il campo e largo come lui (18 dp dai lati), alto quanto le sue righe e al massimo fino alla tastiera. Dentro: nome del gruppo 13.5 Medium `soft`, 20 dp sopra e 8 sotto; filetto `ink` 12%; «Mostra altri» ultima riga del gruppo; «Nessun risultato» (`:158-160`) dentro, in `ink`. Le app trovate restano icone sullo sfondo, sopra. Il segno delle opzioni entra nella capsula del campo (`search/Pages.kt:61-79`, `ui/Kit.kt:356`), 48 dp di tocco. Punti fermi: (1) una sola superficie riceve i trascinamenti di tutta l'area dei risultati, ed è lei la lista per lo `Sheet`, `scrollsAlone`, la tastiera che se ne va, il ritorno in cima a ogni lettera e l'entrata dei gruppi lenti (`search/Results.kt:118-139`, `:169-181`); (2) un conto è la prima riga del riquadro, e il tasto Vai apre lui (`search/Groups.kt:12`, `:29-30`): la frase di CLAUDE.md sull'ordine si aggiorna; (3) l'altezza del riquadro cambia a scatti, a ogni lettera e mai a ogni fotogramma (un vetro che cambia misura rifà il suo taglio, `glass/Glass.kt:186-190`), e segue la tastiera dove arriverà (`home/Library.kt:259`); (4) restano i testi che la Preview cerca («Apre f-droid.org», `search/Results.kt:224`), e `begin_to_scroll` (`.github/preview-release.py:3075-3084`) deve ancora muovere la lista; (5) il gruppo `search` si lancia da solo prima di tutta la corsa. Vetri: da 6 a 2.

**E2 · molto · parte 2 · Home: un bordo solo, e 30 dp tra le cose.** Dopo `feature/home-shape` in main, prima di `feature/resize` o insieme. Foto: `home-dark.png`, `home-light.png`. Cosa non va: tre bordi a sinistra (il vetro del dock a 12 dp, quello dei widget a 25, le icone a 33), 14 dp tra due widget e 30 tra due icone; il dock è alto 92 dp con quattro margini diversi, 12, 16, 18 e 25 (revisione, `occhio/P3`). Come: un riquadro va dal bordo esterno della sua prima icona a quello dell'ultima, nome compreso. Rientro ai lati da 7 dp a `(cellW − icona) / 2`, mai sotto 7 e senza tetto (il tetto di 16 romperebbe il bordo unico oltre i 428 dp di larghezza); a 411 dp è 15: il vetro parte a 33, e tra due widget ce ne sono 30. In basso da 7 a `cellH − 7 − icona − 6 − riga del nome com'è impaginata` (23.5 dp; coi caratteri al 200% 9), mai sotto 7; coi nomi spenti come ai lati. Dock: il vetro a 14 dp dal bordo delle icone, raggio = raggio della forma delle icone più 14 (per goccia ed esagono quello di `shape.onGlass`); con meno di quattro app le icone stanno sulle colonne della griglia e non sparse (`SpaceEvenly`, `home/HomeScreen.kt:443`). Un widget di un'altra app che così scende sotto il suo minimo (`Wants`) tiene il rientro di oggi; agli altri si ridice la misura (`OPTION_APPWIDGET_SIZES`). Abbassare il dock sposta ogni riga delle Home che ci sono (`planOf`): le celle non devono cambiare. Rifare `folders`, `folders-seen`, `guests`, e foto a 360 e a 448 dp. Poi ripassare le frazioni dei widget (E8, E9).

**E3 · molto · parte 2 · L'accento solo per l'azione e per «acceso».** Foto: `look-more-dark.png`, `gallery.png`, `editor-part.png`. Cosa non va: l'accento pieno fa quattro mestieri (azione, scelta fatta, linguetta attiva, interruttore acceso): nel gruppo Icone quattro macchie d'accento e nessuna è un'azione; due «Imposta» pieni insieme, e due capsule piene nella pagina Widget (revisione, `controlli/C1`). Come: l'accento pieno resta a tre cose: il tasto principale, uno per gruppo o domanda in vista (in `Step` solo il primo passo non fatto; nell'editor «Salva», e «Fatto» quieto); l'interruttore acceso con la parte piena del cursore; il contorno del tema in uso. Una scelta fatta è neutra: `Chip` scelto = `ink` 88% pieno, testo SemiBold nel colore che ci si legge (la funzione `on(colour)` di E29); la forma scelta ha l'anello di 2 dp del colore del testo. Segmenti uguali solo dove la scritta più lunga ci sta (si misura nelle due lingue al 200%: «Come il tema» in tre segmenti non ci sta). Nello stesso commit le `Chip` usate come azione passano a `PillButton(main = true)`: «Imposta» (`ui/LookScreen.kt:421-427`), «Sostituisci» (`ui/BackupCard.kt:107`). Cambia il punto 2 di `look.md`. In Scuro guardare che il tasto principale resti la cosa più forte: se no 0.88 scende a 0.72.

**E6 · molto · parte 2 · Aspetto: la prima schermata.** Foto: `first-run.png`, `first-run-look.png`, `look-dark.png`. Cosa non va: «Su tutto il telefono» riempie la prima schermata, e quello che si cambia più spesso non si vede; la prima volta l'unica uscita è una X. Come: «Su tutto il telefono» è una riga chiusa (`Fold`) che dice com'è messa: «A posto», «1 cosa da fare», «2 cose da fare» (`plurals`, due lingue); il conto è una regola pura in `system/Reach.kt`, coi suoi test. Si apre da sola finché c'è qualcosa da fare: `Fold` oggi tiene il suo stato (`ui/Fold.kt:74`) e non compone quello che ha dentro da chiusa, quindi serve un modo di aprirla da fuori, e l'effetto di `GlassWallpaper.choosing` esce da `WholePhoneCard` e va nella pagina. «Segui il telefono» resta fuori, sotto i temi. La prima volta, in fondo, un tasto principale «Fine» largo quanto la pagina; la X resta. `system-colours` legge quel gruppo: quando è chiuso lo script lo apre con un tocco. Dove sta lo stato coi caratteri grandi si decide misurando. Fatto in `feature/small-looks` (21e7abb4, 2802ff49), con lo stato sotto il titolo dove coi caratteri grandi accanto non ci sta; resta il tasto «Fine» della prima volta.

**E5 · molto · seconda passata, in coda · Lo sfondo di Monokai.** Foto: `home-monokai.png`, `home-again-monokai.png`. Cosa non va: le bande piene di sei colori passano sotto icone, nomi e dock: più di metà dei nomi sta sotto 4.5:1, e il colore forte copre il 26% dello schermo. Come: `tools/wallpapers/make_wallpapers.py`, `BANDS` di Monokai: nastri sottili, raccolti dietro i due widget piccoli. `wave` da 0.105 a 0.045; bordi dei fogli `#2B2C26` −0.400, `#33342C` −0.300, `#66D9EF` −0.200, `#A6E22E` −0.170, `#E6DB74` −0.140, `#FD971F` −0.110, `#F92672` −0.080, `#AE81FF` −0.050, fondo `#272822` −0.020; `shadow` da 0.24 a 0.15. I nomi sotto 4.5:1 passano dal 55% a 0, il colore forte dal 26% all'8%. Dopo V2: sul disegno proposto, sotto la scatola dell'ora la regola di V2 scende da 8.7:1 a 3.9:1 (soglia 3.0, 3.3 per chi ha già la lastra): l'orologio resta nudo, ma i nastri non devono salire di più. Scartate le bande sotto il dock (lo colorano) e i colori spenti (tolgono il carattere al tema).

**E8 · molto · seconda passata · L'anello della batteria.** Foto: `home-dark.png` e ogni `home-<tema>.png`. Cosa non va: l'anello è spesso 14.3 dp, un ottavo del suo lato, e il numero in SemiBold lo tocca: «100%» è largo 79 dp in un foro di 86. È l'oggetto più pesante della prima Home, e il vetro nuovo non l'ha toccato. Come: solo `assets/widgets/2-battery.json`: `thick` da 0.5 a 0.2 (7.8 dp); testo `x` 0.30, `y` 0.425, `w` 0.40, `h` 0.15 (27 dp), `weight` 400. Con «100%» restano 17 dp per parte.

### Abbastanza

**V14 · abbastanza · seconda passata · Le scritte nell'accento dei widget: una regola sola.** Dove: Orologio, Oggi, Mese e ogni widget con una scritta nell'accento; vale con A, B o C. Foto: `home-light.png`. Cosa non va: l'etichetta resta nell'accento anche dove non si legge (il giorno di «Oggi» a 3.3:1 in Chiaro e 4.4 in Duna; la data dell'orologio a 3.1 in Alba), e la riga «dicembre 2026» è inchiostro al 70%: 3.1:1 in Monokai, 3.5 in Scuro e in Laguna dove lo sfondo passa dietro. La prima Home dice la data due volte in maiuscolo nell'accento. Come: una scritta nell'accento resta nell'accento se arriva a 4.5:1 su quello che ha dietro (il corpo del vetro, contato come lo conta `clearOver`, o lo sfondo), se no prende il colore del testo; e su una Home vale il verdetto più severo: se una non ci arriva, tutte nel colore del testo. È la funzione pura di V2, negli stessi momenti; `widget/WidgetView.kt:200` chiede a lei. Sui loro sfondi: accento in Scuro, Monokai, Ambra, Laguna e Velluto (lì finché l'orologio ha la sua lastra: 5.0 sul vetro, 3.3 senza); colore del testo in Chiaro, Carta, Duna e Alba, finché E28 non cambia i loro accenti. Solo dati: `assets/widgets/3-date.json`, riga 8, via `alpha` (a inchiostro pieno 4.5:1 in Monokai, 5.4 in Scuro e in Laguna). `docs/WIDGETS.md:47`. Chiude `controlli/W1`, `occhio/F1` e `occhio/F5` della revisione.

**V6 · abbastanza · seconda passata · Mettere e togliere la lastra dal menu.** Foto: `menu.png`. Come: `home/TileMenu.kt:84-90`: le due voci che un widget di un'altra app ha già, anche per un widget di myGlass (oggi c'è solo l'editor, `:74`). La scelta sta nel riquadro, in un campo suo come `Guest.panel` (`guest/Guest.kt:28-45`: da sola, sì, no; un dato della Home, non un campo di `Settings`), e `base.ground` resta quello del file. `auto`: da sola segue V2. `glass`: «Togli il vetro» la toglie, e le scritte prendono la tinta che lì si legge. `none`: «Metti un vetro dietro» mette la lastra del tema, col rientro. `colour`: il menu non offre le due voci. Si vede una voce sola; una scelta uguale a quello che la Home farebbe da sola torna «da sola» (`turned`). Su una copia di serie vecchia «Togli il vetro» mette anche il widget di adesso (V13).

**V5 · abbastanza · seconda passata · Aspetto: due finestre sulla Home.** Foto: `look-more-dark.png`, `look-glass.png`. Cosa non va: tolte le schede, i tre cursori di «Vetro» non muovono niente che si veda, e i campioni delle icone di vetro verrebbero piatti. Come: un componente `Window` in `ui/Kit.kt`: disegna la parte di `Backdrop.sharp` che sta in quel punto dello schermo (la posizione la sa come `Modifier.glass`, `glass/Glass.kt:152-162`), ritagliata a 24 dp, col filo, e dice «sotto c'è lo sfondo» a quello che ha dentro: un'immagine, nessuno shader, nessuna copia in più. `AppIcon` e `Modifier.glass` lì dentro funzionano come sono. Due finestre, da 24 a 24: i campioni (`ui/LookScreen.kt:214`), alta 80 dp; sopra i cursori (`:260-271`) una lastra di prova di 160 × 72 dp in una finestra alta 104. Senza filo, in Ambra dentro e fuori sono nero su nero e in Carta a 1.11–1.29. Non si toccano: TalkBack non le legge.

**E9 · abbastanza · seconda passata · Widget Oggi, Mese, Orologio: un'etichetta, un ritmo.** Foto: `home-<tema>.png`. Cosa non va: tre etichette in maiuscolo, due misure (15 dp nell'orologio, 18 in Oggi e in Mese); in Oggi gli spazi sono 26 / 22 / 46 / 39 dp, e la riga «mese anno» si restringe secondo il nome: 17.7 dp a settembre, 21.3 a maggio. Come, solo dati: un'etichetta sola, `h` 0.075, peso 600; il colore lo dice V14. `1-clock.json`: data `y` 0.15, `h` 0.075 (le `x` sono di V2). `3-date.json`: `{WEEKDAY}` `y` 0.135, `h` 0.075; `{day}` `x` 0.09, `y` 0.22, `w` 0.82, `h` 0.52 (peso 300); `{month} {year}` `y` 0.735, `h` 0.09. Ritmo 32 / 28 / 28 / 42 dp. `5-month.json`: `{MONTH}` `y` 0.135, `h` 0.075; griglia `y` 0.25, `h` 0.66. Scriverlo in `docs/WIDGETS.md`. «Oggi» è il nostro widget che più somiglia a uno molto noto di un altro sistema: non avvicinarlo oltre. Anelli del tempo, Conto alla rovescia, Telefono, Torcia e Lancette non sono in nessuna foto: si portano alle stesse misure quando si vedono. La striscia della data nell'orologio è alta 18 dp per un tocco (revisione, `controlli/W2`): si corregge in `home/Hands.kt:150-155`, nella parte 2.

**E13 · abbastanza · seconda passata, in coda · Chiaro: il foglio si stacca dal suo sfondo.** Foto: `home-light.png`. Cosa non va: il foglio ha lo stesso tono del suo sfondo (luce 247 su 241): lo staccano solo il filo e un'ombra del 12%. Come: `make_wallpapers.py`, `BANDS` di Chiaro: `base` `#E4EBF3` / `#D9E4EF`; i primi tre fogli `#DFE8F1`, `#D3E0EC`, `#C2D8EA`. `light.json`: `cover` da 0.30 a 0.45. Bersaglio: il foglio almeno 12 livelli più chiaro del fondo in ogni punto.

**E15, E16, E17 · abbastanza · seconda passata · Alba, Duna, Carta: i numeri del tema.** Foto: `home-sunrise.png`, `home-dune.png`, `home-paper.png`. Alba: il vetro copre il 10% e spinge i colori a 1.5: caramelle rosa e lilla; `sunrise.json`: `vivid` 1.10, `cover` 0.22, `frost` 0.70 (il bordo sfumato del sole è di E14). Duna: vetro color caramello; `dune.json`: `vivid` 1.05, `tint` `#FFF4E3`, `cover` 0.34; l'ombra bruna resta. Carta: il mezzo disco rosso tinge di rosa il dock; `paper.json`: `cover` da 0.62 a 0.80; il mezzo disco resta dov'è.

**E28 · abbastanza · seconda passata · Accenti che si leggono: Chiaro, Alba, Duna.** Cosa non va: tre accenti si leggono poco: Chiaro `#1F7AE0` è a 3.6:1 sul suo foglio, e il bianco sopra il tasto a 4.3. Come: solo i file dei temi: `light.json` `#0F62C8` (4.9:1 sul foglio; il bianco sopra passa a 5.8), `dune.json` `#9C3D17`, `sunrise.json` `#B32463`. Il conto si fa sulla lastra vera, non sulla tinta: `#B32463` è a 6.3:1 solo contro il bianco, e sulla lastra dell'orologio di Alba di oggi a 4.1; dopo E15 si ricontrolla sulla foto, e se non arriva a 4.5 si scende verso `#A7215C`. Il primo colore di `palette` segue l'accento; `system` non si tocca. Prima del test di E29.

**E29 · abbastanza · seconda passata · Il testo sull'accento, per contrasto.** Cosa non va: `onAccent` (`ui/Theme.kt:27`) sceglie con una soglia di luminanza: dieci dei colori che Aspetto offre danno il bianco dove lo scuro si leggerebbe meglio (`#FF6F4A`: 2.8:1 contro 6.5). Come: una funzione `on(colour)`: tra `#14181D` e il bianco, quello col contrasto più alto; la usa `onAccent`, e poi E3. Un test con tutti i colori di tutte le tavolozze: mai sotto 4.2:1 (il minimo vero è 4.22).

**E10 · abbastanza · parte 2 · Icone a colori: un filo, un'ombra leggera, la placca del tema.** Dopo `feature/pins`, che tocca gli stessi file. Foto: `home-dark.png`, `home-velvet.png`. Cosa non va: due fili di luce sul bordo (è un rilievo); ombra `shade × 0.8`; le icone vecchie stanno su una placca fissa `#F2F4F7` col disegno al 72% (`apps/IconArt.kt:134-138`; revisione, `occhio/P1`): nei temi scuri è la cosa più chiara dello schermo. Come: un filo solo, `listOf(s * 0.024f to 96)`; ombra `shade × 0.35`, sfocata 10 dp, 3 dp più giù: è disegnata dal vivo, e il suo costo si misura con la pagina Misure prima e dopo. Placca: il colore del vetro del tema a luminanza 0.94 nei temi chiari e 0.20 negli scuri (chiara se il disegno è scuro), con un campo facoltativo `plate` nel file del tema; il colore entra nella chiave delle due cache delle icone e nell'immagine dei mini di una cartella. Il punto 6 di `look.md` (riempire la forma col colore dell'icona) viene dopo, se serve. Prima contare sul telefono quante app hanno un'icona vecchia.

**E11 · abbastanza · parte 2 · Icone di vetro: due livelli puliti.** Foto: `home-lagoon.png`, `home-paper.png`. Cosa non va: un'icona vecchia disegnata «di vetro» è un blocco grigio con dentro cinque o sei grigi impastati. Come: `apps/CutOut.kt`: `0.18f + 0.82f × rise`, con la rampa `(part − 0.30) / 0.25` tra 0 e 1; il disegno scende da 0.80 a 0.64 del lato. Aggiornare `PixelsTest`.

**E12 · abbastanza · parte 2 · Dentro un riquadro niente è un riquadro.** Foto: `home-monokai.png` (dock), `folder-themes-monokai.png`. Cosa non va: nei temi con le icone di vetro ogni icona su un riquadro è un vetro dentro un vetro, con la sua ombra e il suo filo. Come: dove il valore a tre stati non dice «sfondo» l'icona di vetro è una tessera piatta, `ink` 9% nella forma `shape.onGlass`, senza ombra e senza filo; l'icona a colori lì non ha ombra. Dock, `OpenFolder`, cartella grande e righe dei risultati (`search/Results.kt:275`) danno «un vetro». In un widget non passa da `AppIcon`: si cambia in `drawPart` (`widget/WidgetView.kt:249`), e lì anche una parte «Vetro» sopra una lastra è una tessera piatta. L'eccezione dei campioni in Aspetto è la finestra di V5. Il conto si guarda con la pagina Misure, con un tema dalle icone di vetro (la Preview ne conta 18 con le icone a colori).

**E18 · abbastanza · parte 2 · Segni: un tratto solo, in dp.** Foto: `menu.png`, `edit.png`. Cosa non va: il tratto è scritto in ventiquattresimi del segno (1.65 dp a 22, 1.2 a 16), e ogni posto lo corregge a mano; Widget, Cestino, Aspetto e la X non si capiscono a 17 dp. Come: `ui/Glyphs.kt` `GlyphIcon`: spessore in dp, 1.6 ovunque e 1.8 accanto a un SemiBold; via i casi a parte (`home/HomeScreen.kt:576` e `:647`, `home/GuestTile.kt:201`, `search/Marks.kt:81`). Cestino `M5 7H19M9.5 7V4.5H14.5V7M7 7L8 19.5H16L17 7`, la X `M6 6L18 18M18 6L6 18`, Aspetto con due linee sole, Widget con tre riquadri dagli angoli tondi; «Ridimensiona» usa `Glyph.Larger`, «Separa» ha un segno suo.

**E19 · abbastanza · `focus` · Ricerca: riga migliore e segni neutri.** Con V4. Foto: `search.png`, `library-typed.png`. Come: `search/Results.kt`: riga migliore `ink` 10% (premuta 14%), raggio 18 dentro 24, col dettaglio in `ink` 86% (`:392`); «Mostra altri» ultima riga del gruppo, alta almeno 48; filetti tra le righe, senza appiattire le icone (revisione, `occhio/P5`); i tasti di una riga da 42 a 40. `search/Marks.kt`: iniziali su `ink` 12% con le lettere nel colore del testo; «da scaricare» su `ink` 8% con la lettera nel colore del testo e nessun segno sopra. (Corretto il 25 dicembre guardando la tappa 1: la lettera colorata e il tondo nell'accento erano la cosa più forte della schermata, tre volte una sotto l'altra, e che si scaricano lo dice già il nome del gruppo.)

**E20 · abbastanza · parte 2 · Aspetto: i gruppi Icone e Sfondo.** Foto: `look-more-dark.png`, `look-more-paper.png`. Cosa non va: due file di etichette senza titolo rispondono a due domande diverse; in Sfondo tre etichette una sotto l'altra. Come: gruppi sul piano, non schede. Icone: ogni sottogruppo ha la sua etichetta (`Small` Medium): «Forma», «Stile» (nuova), «Colore del disegno» (nuova, solo col vetro); 8 e 20 dp; le scelte restano etichette (in tre segmenti le scritte italiane non ci stanno); un filetto, poi «Nomi delle app». Sfondo: la miniatura, accanto com'è adesso, sotto due tasti quieti larghi uguale; «Quello del tema» è una riga col suo tasto, solo quando c'è una foto.

**V7 · abbastanza · parte 2, per prima · «Altro», Ricerca, Misure, Licenze: righe.** Foto: `look-end-dark.png`, `measured.png`. Cosa non va: senza schede, tre gruppi di una riga sola sembrano dimenticati. Come: `ui/LookScreen.kt:275-279`, `:314-318`, `:320-324`: tre righe di una lista sola sotto «Altro» (56 dp, titolo e dettaglio, freccia, filetti), senza l'etichetta «Apri». Nella stessa modifica lo script: dove toccava «Apri» tocca il titolo della riga (`.github/preview-release.py:2432`, `:2648`, `:3783`; il tasto «Apri» di «Su tutto il telefono», `:1996`, resta). `ui/SearchScreen.kt:41-62`: gli interruttori sono righe di una lista, il negozio una riga col suo valore. `ui/MeasuresScreen.kt:70-80`: due gruppi col loro titolo, e le righe lunghe di E34. `ui/LicensesScreen.kt:46`: il testo sul piano.

**V8 · abbastanza · parte 2 · Pagina Widget.** Foto: `widget-gallery.png`, `gallery.png`, `host-offers.png`. Cosa non va: X, linguetta e scheda «Crea il tuo» sono vetri accanto ai vetri delle anteprime: non si capisce quali sono i widget. Come: la pagina passa al piano (`widget/Gallery.kt:64`). Le linguette (`:75-78`) sono un selettore piatto, neutro; «Crea il tuo» (`:84-92`) è una riga alta almeno 76 dp col tasto principale, che resta «Nuovo widget» (lo script riconosce la pagina da quel testo, `.github/preview-release.py:758-761`); «Incolla» e «Apri un file» restano dove sono finché lo script li tocca lì. Ogni anteprima (`:93-109`) è grande quanto il suo riquadro, raggio 30 e filo di 1 dp `ink` 18%: un widget col vetro è il suo vetro vero; uno nudo ha dietro una finestra grande quanto lui, e rientra di 16 dp. Mai una finestra più grande intorno a una lastra: è un riquadro dentro un riquadro. Per `auto` il verdetto si fissa quando la pagina si apre. Partono a 24 dp, con 12 dp tra due; il nome in `ink`. «Dalle tue app» (`guest/Offers.kt:81`): righe da 56 dp con filetti; `Tone` resta com'è.

**V9 · abbastanza · parte 2 · Home in modifica.** Foto: `edit.png`. Cosa non va: quindici meno di vetro, ognuno con la sua ombra, sopra sedici vetri: 33 in una schermata. Come: `home/HomeScreen.kt:562-576` e `home/GuestTile.kt:194-201`: il meno è un disco piatto di 22 dp del colore del piano con un filo di 1 dp `ink` 16% e il segno di 12 dp; resta con l'angolo sull'angolo del riquadro, e i 48 dp di tocco gli stanno intorno (oggi il tocco è 26). A TalkBack dice «Togli %s» / "Remove %s" (oggi «−»). Solo in modifica, un widget senza lastra ha un filo di 1 dp `onWallpaper` al 22% col raggio del riquadro. La barra: «Widget» e «Aspetto» in una capsula sola di vetro, «Fine» pieno d'accento, a 16 dp sopra il dock; coi caratteri grandi deve stare in 411 dp (oggi tre capsule ne chiedono 426 al 180%; revisione, `controlli/E1`). `feature/home-shape` la ridisegna: si parte dalla sua.

**V10 · abbastanza · parte 2 · Editor dei widget.** Foto: `editor.png`, `editor-part.png`. Cosa non va: tre tondi di vetro in alto e quattro schede di vetro sotto il widget, sopra uno sfondo sfocato che sulla Home non c'è; le etichette vanno a capo a scalini. Come: la scena (`widget/Editor.kt:156-164`) è una finestra sullo sfondo per tutta la parte alta; un `auto` è nudo e fisso. X, annulla e condividi (`:143-155`) in una capsula sola di vetro alta 44 dp, 48 di tocco ciascuno; «Salva» pieno d'accento. Il piano sta solo sotto il banco (`:165-173`): angoli in alto di 30 dp, margini a 24; le quattro `Card` diventano gruppi. Segnaposto su una fila che scorre di lato; i cinque pesi restano etichette, e c'è anche 500, che i file di serie usano (`:416`; revisione, `controlli/P1`); «Aggiungi» resta com'è (per una griglia servirebbero nove segni che non ci sono); nei colori l'accento una volta sola. `AppPicker` (`:519-549`) è una pagina sul piano. Se la scena cambia misure cambiano `thin_part` e le due foto di `.github/preview.sh:277-279`. La misura a numeri la toglie `feature/resize`. Vetri: da 6 a 2.

**E24 · abbastanza · parte 2 · Domande e menu.** Foto: `folder-menu.png`, `look-copy-asks.png`, `menu.png`. Cosa non va: la domanda è una scheda appoggiata in basso; le domande hanno tre forme; nel menu scorciatoie dell'app e voci di myGlass sono una lista sola. Come: `home/TileMenu.kt:148`: la domanda al centro, `widthIn(max = 320.dp)`, raggio 24, sopra l'ombra che c'è già. Una forma per tutte: titolo 16 SemiBold, una riga `Small`, poi «Annulla» quieto e l'azione principale; coi caratteri al 200% i due tasti chiedono 361 dp e ne hanno 284: vanno in colonna, e la domanda scorre. Menu: righe da 48 dp, un filetto tra le scorciatoie e le voci di myGlass, chi toglie qualcosa per ultimo. Cambia dove si tocca: rifare `folder-menu` e `look-copy`.

**E26 · abbastanza · parte 2 · Cartelle.** Foto: `folder-themes-dark.png`, `folder-large.png`, `folder-open.png`. Come: `home/FolderIcon.kt`: placchette dei mini a 0; l'ombra come le icone (E10). Cartella grande: l'ultimo posto mostra quattro mini, 2 × 2 (`Minis` in `Unfold.kt`, coi suoi test). `home/OpenFolder.kt`: il pannello è largo quanto le sue colonne, due al minimo e mai meno del suo nome, al centro; raggio da 34 a 30. Rifare `folders` e `folders-seen`.

### Poco

**V15 · poco · seconda passata · Si disegna da 40, si tocca da 48.** Cosa non va: nel codice X, capsule, scelte, più e meno sono da 40, il cursore 36. Come: un modificatore solo in `ui/Kit.kt` che porta a 48 dp l'area di tocco senza cambiare il disegno (tra le dipendenze non c'è Material: si scrive a mano), per X (`:124-131`), capsule (`:144`), scelte (`:166`), più e meno (`:331-333`), cursore (`:279`). Compose allarga già da sé i nodi piccoli dove intorno non c'è altro (letto nei sorgenti, non provato): il modificatore serve dove due cose da premere sono vicine.

**E32 · poco · seconda passata · La cima delle pagine.** Foto: `look-dark.png`. Cosa non va: sotto il titolo il contenuto sparisce in 18 dp di sfumatura e riparte a 18. Come: `ui/Page.kt:38` e `:41`: sfumatura 24 dp e primo gruppo a 24: la sfumatura non supera mai lo spazio sopra il primo gruppo.

**V11 · poco · parte 2 · Niente che galleggia sta sopra il dock.** Foto: `folder-menu-asks.png`, `host-resize-card.png` (il dock spunta di 20 px sotto la scheda). Come: la domanda al centro (E24). La scheda della misura (`home/GuestTile.kt:316`), in basso, prende il posto del dock: stessi 12 dp dai lati, e il dock non si disegna finché c'è (`alpha` 0 nel suo livello, `home/HomeScreen.kt:440`). Fino alla cornice di E36.

**V12 · poco · parte 2 · La miniatura dei temi segue la Home.** Foto: `look-dark.png`. Come: `ui/LookScreen.kt:488-490`: la scheda chiama sul suo sfondo in piccolo la funzione di V2: disegna la lastra dell'orologio solo se lì serve, e le due barrette nella tinta che lì si legge.

**E14 · abbastanza · parte 2 · Sfondi: tagli morbidi, meno fogli, ombre basse.** Foto: `home-lagoon.png`, `home-dune.png`, `home-velvet.png`. Cosa non va: fogli tagliati di netto, con un filo e un'ombra a ogni taglio, e troppi: 9 nastri in Chiaro e Scuro, 11 onde in Laguna, 7 creste in Duna, 9 fori in Velluto. Come: `bands.sksl` e `sheets.sksl`: un numero `soft` per ogni foglio (0.006 dell'altezza, 0.02 per il sole di Alba), e uno sfondo esce identico byte per byte solo se a `soft` 0 l'espressione è quella di oggi. Meno fogli: nastri 5 o 6 (`bands.sksl` ha `N = 9` fisso), onde 5, creste 4, fori 5. Ombre: Duna da 0.46 a 0.20; Laguna da 0.55 a 0.25 e `rim` da 0.50 a 0.15; Velluto da 0.50 a 0.25. Una guardia nello script: nella fascia delle icone il colore dei nomi (quello di `Theme.onWallpaper`, soglia 0.58) sta a 4.5:1 su almeno il 90% dei punti; oggi Laguna (87.6%) e Monokai (31%) non passano, quindi entra tema per tema. `drawnWith` in `CoverTest` segue. Un tema alla volta, con `home-<tema>.png` prima e dopo.

**E30 · poco · parte 2 · Nomi sotto le icone: un alone solo.** Foto: `home-light.png`, `library.png`. Come: un posto solo in `ui/Theme.kt` (`Theme.halo`), in dp e non in px come oggi (`apps/AppIcon.kt:138`, `search/Results.kt:215`): sotto un testo chiaro nero 55% di 2.7 dp; sotto uno scuro bianco 30% di 1.5 dp. Fatto dopo la 0.5.0 (5b9487a8; nella ricerca 0cedeb06): vedi il 18 del capitolo 9.

**E31 · poco · parte 2 · L'ombra di Chiaro sopra una foto.** Foto: `read-light-after.png`. Come: in `Settings.readable`, quando il tema non è sul suo sfondo, l'ombra `#3C5A80` diventa nera con lo stesso `shade`. Due righe e un test.

**E33 · poco · parte 2 · I raggi: una regola.** Cosa non va: i raggi nel codice sono undici (34, 30, 28, 24, 23, 22, 18, 17, 16, 13, 12 dp), e tre numeri non bastano a dirli. Come: (a) quello che sta sulla Home come riquadro (widget, cartella grande e aperta, anteprime, banco dell'editor): 30; (b) quello che galleggia per poco o fa da finestra (menu, domande, riquadro dei risultati, finestre, schede dei temi): 24; (c) capsula per quello che si preme e per un campo sullo sfondo; (d) dentro un riquadro, il raggio di fuori meno il margine (riga 18 dentro 24 con 6 dp; tessera 12; campo piatto 16); (e) il dock: il raggio delle sue icone più il margine (E2); (f) le icone: la forma scelta. Vale da subito per quello che si scrive nuovo; i raggi che ci sono si portano alla regola con la voce che tocca ogni cosa. `Card` non passa da 28 a 30: resta per quello che galleggia, e va a 24 con E24.

**E34 · poco · parte 2 · Misure: le righe lunghe.** Foto: `measured.png`. Come: `ui/MeasuresScreen.kt`: l'etichetta su una riga sola; un valore che non ci sta va sotto, a sinistra, in `Small`; cifre della stessa larghezza (`tnum`). Con V7.

**E35 · poco · coordinatore · L'ordine dei temi.** Dopo E5 non serve cambiare niente. Se Monokai resta indietro: `ORDER` in `MyGlass.kt`, ma costa i tre cicli di `.github/preview.sh` e i controlli `theme-*`. Nel README: Scuro, Carta, Ambra.

**E36 · poco · `resize` · La cornice al posto della scheda coi numeri.** Foto: `host-resize.png`. Come: un filo di 1.5 dp nell'accento col raggio del riquadro; punti pieni di 10 dp con un bordo di 2 dp del colore del vetro, toccati da 48 dp: otto, e solo i quattro angoli su un lato di una cella, dove si coprirebbero; dischi piatti, nessun vetro nuovo. Le stesse misure si cambiano con TalkBack, Voice Access e una tastiera (azioni col nome). I bordi sono quelli di E2. Fino ad allora V11.

**E37 · poco · `focus` · Il velo e il riquadro del focus.** Il velo usa `Backdrop.soft` scurito, mai una sfocatura dal vivo: è un'ombra, il nero al 34% dove sullo sfondo si scrive in bianco, come sotto una domanda, e all'8% dove si scrive in scuro. (Corretto il 25 dicembre guardando la tappa 1: al 14%, quanto sotto una domanda, uno sfondo chiaro era solo grigio.) Il campo è la capsula «Cerca» che si allarga (da 34 a 44 dp); i risultati nel riquadro solo di V4. La riga migliore è neutra.

**Tolte.** E21 («Altro» e Ricerca a righe): è V7; cade «una scheda di righe», le righe stanno sul piano. E22 (pagina Widget): è V8; il tasto non diventa «Nuovo». E23 (editor): è V10; cade «le schede a 16 dp dal bordo», il banco è il piano. E25 (Home in modifica): è V9; il meno non è più un `Pane`. E27 (tre linee a sinistra): è V3; la linea è una, a 24; restano 8 e 20 dentro un gruppo.

### Dove i critici non erano d'accordo, e cosa si è scelto

1. **Titolo di sezione**: 22 sp contro 13.5. Scelto 22, in `ink`, sulla linea dei 24.
2. **La scelta fatta**: neutra contro piena d'accento. Neutra (E3): con l'accento su ogni scelta il tasto da premere non si distingue.
3. **Vetro sopra una foto**: una scala di grigi, un vetro fumé, scurire la foto. Scelti due stati (E1): quello che sta in mezzo è grigio per costruzione; il fumé cambia il tema; la foto è dell'utente.
4. **Monokai**: nastri sottili dietro i widget contro bande sotto il dock o colori spenti. I nastri (E5).
5. **Il disco di Carta**: resta mezzo, sotto un vetro più coperto: intero sembrerebbe un tasto.
6. **La placca delle icone vecchie**: il colore del tema (E10): è un dato, e non cambia le icone di nessuno.
7. **Icone sopra un vetro**: niente vetro (E12), non un'ombra più leggera.
8. **Altezze**: si disegna da 40 e si tocca da 48; le righe 48.
9. **«Segui il telefono»** resta fuori da «Su tutto il telefono»: sta accanto alla riga dei temi.

### Scartato

- Scurire da soli la foto dell'utente: la foto è sua.
- Sfocature dal vivo per veli e domande: lavoro a ogni fotogramma.
- Il piano disegnato dentro `Page` (scivola con lei), o a 0.86 (in Monokai tornano le bande).
- Una finestra più grande intorno all'anteprima di un widget col vetro: un riquadro dentro un riquadro.
- Riordinare i colori `system` di Scuro: cambia il telefono a chi ha già l'app; lo decide l'utente.
- Un secondo carattere o altri pesi; qualunque cosa chieda uno shader in più.

### In che ordine, e gli altri rami

1. **Seconda passata**, su `feature/clean-look`, prima di unirlo: l'ordine scritto in «A che punto è ogni voce», poi i fogli prima e dopo all'utente. Il ramo si unisce dopo `feature/home-shape`, `feature/pins` e `perf/memory`, e incontra i loro file: per questo tocca i file della Home in pochi punti contati.
2. **Parte 2**, su un altro ramo: V7; E3 ed E2 (E2 dopo `home-shape`, prima di `resize` o insieme); E12, E10 (dopo `pins`), E11, E18; le pagine; E14 un tema alla volta; alla fine E30, E31, E34.
3. **`focus`**: V4 con E19 ed E37, dopo E4. **`resize`**: E36.
4. Cosa devono sapere gli altri rami:
   - `feature/home-shape`: i suoi gruppi in Aspetto (`GridFold`, `PagesCard`) sono gruppi sul piano, non schede; più e meno disegnati da 40 e toccati da 48; il disegno della Home in piccolo è fatto di rettangoli `ink` dal 9 al 20%, senza accento; la sua barra di modifica deve stare in 411 dp coi caratteri al 200%.
   - `feature/pins`: l'icona di un sito è un'icona come le altre (`Shaped`, la placca di E10, la stessa ombra); il suo pannello galleggia sopra un'altra app: resta un vetro solo, con un tasto principale.
   - `perf/memory`: riscrive le dissolvenze delle pagine e `fadeTop`; il piano sta in un nodo suo e non ne dipende. Lo sfondo nitido diventa una cosa che si può lasciare andare: una finestra lo legge quando disegna, non lo tiene.

## 5. Tema per tema

| Tema | Tenere | Cambiare | Orologio; etichette |
|---|---|---|---|
| **Scuro** (di partenza) | tinta `#3B4656`, copertura 0.30, filo 0.12, ombra 0.30, l'arancio | placca delle icone vecchie (E10); riga migliore (E19); nastri da 9 a 5 o 6 (E14); sopra una foto chiara un foglio `#495564` (E1). Il piano accanto alla Home: da guardare | nudo; accento |
| **Chiaro** | filo 0.10, rilievo 0.12, i colori dello sfondo | sfondo più scuro in alto e copertura 0.45 (E13); accento `#0F62C8` (E28); foglio sopra una foto scura (E1), con l'ombra nera (E31) | nudo; colore del testo |
| **Carta** | quasi tutto: è il più pulito. Vetro senza rilievo tenuto dalla sua ombra, filo 0.50, il mezzo disco rosso | copertura da 0.62 a 0.80 (E17) | nudo; colore del testo |
| **Ambra** | tutto: vetro nero, filo 0.45, niente ombra | niente; guardare il filo e le pagine nere su uno schermo OLED | nudo; accento |
| **Laguna** | tinta, accento, icone di vetro | onde da 11 a 5, ombre dello sfondo (E14). Sul telefono, se il bordo sa ancora di cuscino: `relief` da 0.30 a 0.20 e `split` da 0.12 a 0.05 | nudo; accento |
| **Velluto** | il vetro smerigliato (`frost` 1.0, copertura 0.50), filo 0.15 | fori da 9 a 5 (E14); placche bianche (E10) | tiene la lastra; accento |
| **Duna** | l'ombra bruna, la sabbia | `vivid` 1.05, tinta `#FFF4E3`, copertura 0.34 (E16); creste da 7 a 4 (E14); accento `#9C3D17` (E28) | nudo; colore del testo |
| **Alba** | i colori del cielo | `vivid` 1.10, copertura 0.22, `frost` 0.70 (E15); sole dal bordo morbido (E14); accento (E28) | nudo; colore del testo |
| **Monokai** | vetro, lime, icone di vetro coi colori della tavolozza | lo sfondo (E5) | nudo; accento |

**Da mostrare per primi**: Scuro, Chiaro, Carta. Monokai per ultimo finché il suo sfondo non è rifatto.

## 6. Da lasciare com'è, e da guardare sul telefono

### Da lasciare com'è

- La curva continua degli angoli, per riquadri e icone; Inter, coi suoi due tagli.
- Ambra e Carta, a parte la copertura di Carta.
- La luce sul filo che segue il telefono: è la firma di myGlass.
- Dock, «Cerca», cartelle chiuse e aperte, menu: un vetro ciascuno, con l'ombra nera sotto menu e domande.
- I due widget piccoli sul vetro: è dove il vetro di myGlass si vede meglio. Cambia solo la riga del mese (V14) e l'anello (E8).
- L'orologio nudo senza alone: nei nove temi al suo posto la lettera peggiore dell'etichetta è da 5.6:1 e la cifra peggiore da 3.6.
- Il vetro che la Home mette da sola dietro un widget di un'altra app, e le icone di vetro sullo sfondo.
- La riga dei temi: piccole Home col loro vetro vero, la scheda che spunta dal bordo, il contorno d'accento su quella in uso.
- «Regola»: lo sfondo intero, una scheda sola, il titolo e «Fine».
- I comandi piatti del ramo (`ink` 9%, tasto principale pieno), e il tasto che si stringe un poco sotto il dito.
- I nomi sotto le icone: 12 sp Medium, una riga. L'anello di 2 dp intorno al colore scelto: è il modello per ogni scelta.
- Il passaggio tra Home ed elenco delle app.

### Da guardare sul telefono (una foto non lo dice)

1. Il filo di 0.7 dp: si vede a un braccio di distanza? Trema quando il telefono si inclina? Su uno schermo meno denso (sotto 2 px per dp) può diventare una fila di perline: si decide con una foto a un'altra densità (revisione, `shader/S1`).
2. Le ombre leggere su uno schermo OLED: fanno gradini nel nero? (Scuro 0.30, Velluto 0.34.)
3. I riquadri che su uno schermo vero potrebbero sciogliersi nel fondo: Carta e Velluto (1.14:1), il dock di Chiaro (1.08). Solo se lì si perdono: Carta `shade` da 0.16 a 0.22, Velluto `outline` da 0.15 a 0.25 (revisione, `occhio/F3`).
4. Come entra il piano quando si apre una pagina, e da una pagina all'altra: i tempi sono calcolati, non visti.
5. Scuro: il piano `#394352` accanto alla Home quasi nera. Se sembra grigio il rimedio sta nei dati (un campo facoltativo del tema per il colore del piano), non in un altro numero nel codice.
6. Il piano sopra la foto vera dell'utente: se passa colore o sembra plastica, il numero è uno solo, tra 0.88 e 0.95. E1 sui suoi riquadri: se restano grigi, il cursore Trasparenza è stato mosso («Come il tema»).
7. Ambra su uno schermo OLED: comandi quieti a 1.16:1, finestre nere su nero tenute dal filo. Chiaro e Carta di sera: una pagina quasi bianca piena.
8. L'orologio senza lastra: le cifre leggere all'aperto; quante volte la lastra torna sulla foto vera; com'è il salto quando l'orologio scende di una riga o cambia lo sfondo (una dissolvenza della lastra, da provare).
9. Le dita: tasti da 40 col tocco di 48, l'interruttore, il meno da 22 su una Home piena (se i trascinamenti ci inciampano, 40 per le sole icone), la cornice della misura.
10. Caratteri al 200%, inglese e TalkBack su ogni pagina toccata: il titolo di sezione a 44 sp, i titoli di gruppo detti come intestazioni, interruttori e scelte che dicono il loro stato. Le scritte dei widget non seguono i caratteri del telefono: l'etichetta dell'orologio resta piccola.
11. La pagina Misure prima e dopo: fotogrammi in ritardo, Home rifatte 0, shader 0, e i vetri disegnati in dieci secondi, che devono scendere.
12. La luce che segue il telefono: nelle pagine restano solo le finestre.
13. Quante delle sue app hanno ancora un'icona vecchia o una placca bianca (E10), e come vengono le icone di vetro con le app vere (E11).
14. I widget mai fotografati: Anelli del tempo, Conto alla rovescia, Telefono, Torcia, Lancette, Mese.
15. Laguna: il bordo (rilievo 0.30) e le frange di colore (`split` 0.12; Alba 0.10). Duna sopra una foto quasi bianca (E1).
16. L'orologio del blocco schermo sopra Chiaro, Duna e Alba: lo disegna Android. Impostazioni rapide e Impostazioni per ogni tema: non devono cambiare.
17. Un tema importato o condiviso con la 0.3.0: dopo l'aggiornamento prende il foglio sottile (vedi le obiezioni).
18. Gusto dell'utente: l'ordine dei colori che Scuro dà al telefono. Non si cambia senza chiederglielo.

## 7. Obiezioni respinte, e rimedi diversi da quelli proposti

Le 25 correzioni dello scettico della lista sono tutte dentro le voci; le 15 conferme restano com'erano. Dove ho fatto diversamente:

- **Il cursore come eccezione ai 48 dp** (scettico della lista): respinta. V15 porta a 48 anche il tocco del cursore, senza cambiarne il disegno: nessuna eccezione da ricordare.
- **Cambiare `#D8436B` e `#0E8C8A` per arrivare a 4.4:1** (scettico della lista, E29): respinta questa metà. Sono colori delle tavolozze che qualcuno ha già scelto come accento; si abbassa la soglia del test a 4.2.
- **La data dell'orologio a inchiostro pieno, o all'80%** (revisione, `controlli/W1` e `occhio/F1`): rimedio diverso. La regola di V14 tiene l'accento nei cinque temi dove si legge e lo toglie negli altri quattro.
- **Una formula per il cursore «Rilievo» di un widget** (revisione, `shader/S3`): scelto l'altro rimedio proposto, la frase in `docs/WIDGETS.md`. Sotto Carta il rilievo 0 è il tema: un widget che lo forza riporterebbe il cuscino.
- **I temi importati con la 0.3.0 «restano com'erano»** (revisione, `shader/S5`): non rimetto i numeri vecchi. Un tema che non li scriveva prende il foglio sottile, che è quello che l'utente ha chiesto; si corregge la frase di `docs/THEMES.md:70-72`, che oggi promette il contrario, con un test che lo fissa. Se l'utente vuole altro si decide prima della versione, non dopo.
- **E14 nella parte 1** (la lista dei critici): spostata nella parte 2. È il lavoro più grande, vuole uno sfondo ridisegnato per tema, e non toglie nessun vetro; nella seconda passata restano Monokai (E5) e Chiaro (E13).
- **La lastra che torna «almeno quanto `backing`»** (scettico del capitolo): quello è il vetro fumé per scritte non nostre (`guest/Guest.kt:169-174`). Qui scritte e vetro sono del tema, e `clearOver` sulle luci del riquadro basta: nei 23 casi etichetta da 4.7:1 e cifre da 4.9.
- **Velluto e l'accento nel colore del testo** (scettico del capitolo): vale solo se l'orologio sta nudo (3.3:1); ma in Velluto la regola gli lascia la lastra, e sul vetro l'accento è a 5.0: resta.
- **Togliere lo 0.5% e non il 2% dei punti** (scettico del capitolo): provato: zero «nudo» sbagliati, ma 11 lastre in più, 9 per niente. Resta il 2%: i due casi sotto soglia sono un filo dorato di 1 px su due lettere, che si leggono.

## 8. Codice guardato, e i file da aggiornare insieme

- **Riletto a 9e48b8c per questa versione**: `ui/Kit.kt`, `ui/Theme.kt`, `ui/Page.kt`, `ui/Fold.kt`, `glass/Cover.kt`, `theme/GlassTheme.kt`, `glass/Glass.kt` (i tipi di lastra), `widget/WidgetSpec.kt` e `widget/WidgetView.kt` (i punti citati), `ui/LookScreen.kt:104-330`, i nove file di `assets/themes` e i nove di `assets/widgets`, i raggi scritti in tutto il codice, e i punti citati di `MainActivity.kt`, `home/HomeScreen.kt`, `home/TileMenu.kt`, `search/Pages.kt`; le differenze di `feature/home-shape`, `feature/pins` e `perf/memory` nei file che la seconda passata tocca. Le altre righe citate vengono dal capitolo sul vetro e dalla revisione, che le hanno lette coi loro scettici.
- **Non guardato**: nessun telefono; `Unfold.kt`, `Landing.kt`, `Sheet.kt`, `ui/ThemeRow.kt`; lo script dei controlli per intero.
- **Da aggiornare insieme al codice**: `docs/WIDGETS.md:22` (i valori di `ground`) e `:47`; `docs/THEMES.md:57` (con `shade` 1 al bordo c'è metà del colore dell'ombra, circa tre quarti appena sotto), `:70-72`, `:93` (Carta: riquadri piatti tenuti dalla loro ombra); CLAUDE.md (le schede di Aspetto, «tre intere da 350 a 489 dp», il valore a tre stati e `onGlass`, i widget pubblicati tenuti come dati, l'ordine dei risultati dopo V4, e che `skia-python` su una macchina senza schermo vuole anche `libegl1`); `ThemeRowTest.kt:13`; i punti 2 e 8 di `.claude/compiti/look.md`.

## 9. Dopo la 0.5.0

Quello che il direttore artistico e i revisori hanno trovato rileggendo i rami della 0.5.0, e che non la ferma. In ordine.

1. Fatto dopo la 0.5.0 (d1d5d5d5): dove il vetro di un tema non si legge su tutta la foto c'è un velo solo, sotto ogni cosa, anche se la
   Home non è girata. Scuro sopra la foto scura della Preview lo ha di `#12161C` al 45%, e non più due fogli di ardesia. Riletto e
   corretto: sopra una foto nessuna ombra è più profonda di quella di Chiaro (6108f962), il filo di un velo si vede la sera quanto il
   giorno (f1c1c091), le placche sotto le icone vecchie sono quasi grigie (60855c1a), e quando la sera cambia il tema non lampeggia
   nessun foglio (4ba804b5). Carta, Duna e Alba hanno un accento per una Home girata, come Chiaro (de618a5f).
2. Fatto nella 0.5.0 (2ebf74bf): i segni accanto a una parola crescono coi caratteri.
3. Fatto nella 0.5.0 (06075b18): la Galleria di vetro è un quadretto col suo fondo, grande come gli altri disegni.
4. Fatto nella 0.5.0 (6123b00e, 2edd355d): niente briciole nelle icone vecchie di vetro.
5. Fatto dopo la 0.5.0 (e7cd4af6): le schede dei temi hanno l'anello e il giorno, con la lastra dove la mette la Home, e la data ha la
   tinta che avrebbe lì: lo si chiede alla regola della Home, per i tre widget nei loro posti veri. In otto temi su nove torna a ogni
   larghezza della scheda; in Laguna solo ad alcune, perché la cresta chiara dell'onda in piccolo si perde.
6. Fatto dopo la 0.5.0 (0c4d9aa3): la cornice della parte scelta nell'editor è quella di un widget sulla Home.
7. Fatto dopo la 0.5.0 (f6385c6e): "Sfondo" in Aspetto ha i due tasti accanto alla miniatura, ed è 52 dp più basso.
8. Fatto dopo la 0.5.0 (663f06cd, 2c2caa95, 21dcb8f6, f1f1af13): «Annulla» nella barra di "Modifica Home", per tutto quello che fa una
   mano lì e quante volte si vuole, finché la modifica non finisce, anche se intanto lo schermo si spegne (49678dc9), e per un widget
   messo o ritoccato intanto (1a9e0d13). Due tocchi in fretta disfano una cosa sola (4060d49f), e quello che torna si salva subito
   (66627f79). Il widget di un'altra app e una scorciatoia restano di myGlass anche per Android finché si possono rimettere.
9. Fatto dopo la 0.5.0 (f1f1af13): "Tolto: nome", detto a chi non vede; e così quello che si annulla (aefa403e).

Quello che resta dell'ultimo sguardo a tutta l'app (direttore artistico, 25 dicembre, su Android 15 e 17: "niente che blocchi la
0.5.0"). I nomi sono quelli delle foto della Preview.

10. Fatto dopo la 0.5.0, col punto 1 (d1d5d5d5): sopra una foto c'è una tinta sola in tutta la Home, quella dei nomi delle app, e un
    widget che lì non si legge ha il velo.
11. Fatto dopo la 0.5.0 (1ec6de12): l'icona tenuta resta accesa sotto il suo menu, i cui lati stanno sulle linee tra le colonne. Così
    quello che mostra un widget senza niente dietro, di myGlass o di un'altra app, senza un rettangolo acceso attorno, che sembrava una
    lastra che non ha (cd1d48f8). Su una Home chiara il resto si scurisce del 20%, era 14 (a74ed777). E il menu di una cartella grande
    non tocca più il dock (fbab1980). Di un'app dell'elenco salita a metà sotto il campo della ricerca resta accesa solo la parte che
    se ne vede, e non anche il pezzo di campo che la copre (7024f8f9).
12. Fatto dopo la 0.5.0 (96fbff27): i nomi sotto le icone seguono le lettere del telefono fino a 1,3 volte, e in «Regola»
    le icone su cui arriva il pannello non si disegnano.
13. Fatto dopo la 0.5.0 (b57649e0): cartella aperta con 28 dp da ogni lato, in ogni misura della Home.
14. Fatto dopo la 0.5.0 (3111399e, c28fe632): i cursori sono larghi quanto le scritte, col centro del pomello a 12 dp dai
    capi, e al minimo accanto al pomello non resta un punto d'accento.
15. Fatto dopo la 0.5.0 (a7b16304): l'arco per ridimensionare è di 3 dp all'85% dove le scritte sono scure. Quello che prende il dito
    è lo stesso.
16. Fatto dopo la 0.5.0 (a7b16304, ea43ef28): la cornice sta 4 dp fuori dal suo widget, era 2, coi punti più piccoli: non toccano più la
    prima cifra dell'orologio grande, né il tasto meno del riquadro sotto. E la barra di "Modifica Home" sta a 8 dp dal dock.
17. Fatto dopo la 0.5.0 (96fbff27): in «Pagine e griglia» le frasi vanno a capo con righe lunghe uguale, in ogni lingua e con
    ogni grandezza, e nessuna parola resta sola.
18. **Le voci già rimandate**: tutte le domande al centro (E24; di lei è fatto, in 1ec6de12, il filo nel menu tra le azioni dell'app e
    le voci di myGlass), una regola sola per i raggi (E33), i margini del dock (E2). L'alone dei nomi (E30) è fatto (5b9487a8),
    anche per il titolo sopra le app trovate (0cedeb06), e dove una foto chiara ha una zona scura è più forte (cf2a2dbb): sul bosco di
    `veil-light.png` un nome sta a 4,4:1, era a 3,45 e nella 0.5.0 a 4. Dove la foto è quasi nera un nome scuro non lo salva nessun alone
    così stretto: l'ultimo dell'elenco delle app in `veil-light-list.png` sta a 2,2:1, era a 1,9.
19. Fatto dopo la 0.5.0 (1ec6de12): il menu decide il suo lato una volta, contando anche le azioni di un'app che stanno arrivando.

E quello che si è visto con le app vere di F-Droid nell'emulatore (gruppi `apps…`):

20. Fatto dopo la 0.5.0 (906e1f41, efc10890): il tono di un widget si guarda anche a fasce di 40 dp (`Tone` in
    `guest/Guest.kt`), con due soglie, 0,3 per mettere la lastra e 0,2 per tenerla. I contorni si contano solo da un lato all'altro,
    senza le righe di punti che hanno un fondo né quelle accanto: contati tutti, l'agenda piena stava a 0,28, e quattro quinti erano il
    bordo della lista sotto il titolo. Così il titolo sta tra 0,63 e 0,85, e tutto il resto al più a 0,04. Vale anche per un titolo in
    maiuscolo da un lato all'altro (38320348), e una fascia bianca conta più delle righe scure che ha sotto (70f75633). Dietro un widget
    che è una carta da sé la lastra finisce dove finisce lui, e non fa una cornice (ea09e18c).
21. Fatto dopo la 0.5.0 (2fdd5132): il raggio di un widget di un'altra app è di 30 dp o di un quarto del suo lato corto, se è
    meno (`guestRound`), per il ritaglio, la lastra, la cornice, il disegno della Home e le anteprime.
22. Fatto dopo la 0.5.0 (acbaa6f3, 518efd58): il filo attorno a un distintivo è chiaro o scuro, quello che si vede di più
    sul colore del suo bordo; e il segno di un'azione gli sta accanto e non sotto, della stessa grandezza in tutte.
23. Fatto: nella pagina «Dalle tue app» l'icona di un'app che non è nell'elenco ha la forma scelta (0.5.0, 1273adfb), e dopo
    la 0.5.0 le anteprime che sono un'immagine hanno gli angoli che il widget avrà sulla Home, attorno al loro fondo e coi
    bordi lisci, e cominciano tutte sulla linea della pagina (5767384c, 0d7f31f8). Una che ha solo l'intestazione bianca sul niente ha un
    fondo scuro grande quanto lei (5a3c9f61), una di un widget alto una cella è alta 56 dp (71412440), e nel pannello di un'app che
    chiede il nome sta accanto all'immagine (2ca6177d).
24. Fatto dopo la 0.5.0 (56fcdbb9, df5ea111): sotto un tema chiaro un'icona vecchia va sulla placca scura solo se sulla
    bianca non si legge (il 6% del disegno e non un quarto): 8 delle 11 che ci stavano sono tornate sulla bianca. E la placca è la stessa
    in ogni grandezza.

Quello che resta del velo sopra una foto (revisione e direttore artistico, 26 dicembre: "niente che blocca"):

25. **Sopra una foto dai colori molto accesi**, fiori rossi o luci al neon, le scritte piccole più tenui (l'86% dell'inchiostro) non
    arrivano a 4,5:1: 4,11 in Scuro, 4,34 in Chiaro, dove la Home è girata, 4,26 in Laguna, da 4,29 a 4,35 nei temi importati. Quelle
    piene ci stanno sempre. Il vetro ravviva i colori della foto (`vivid`), e il conto del velo (`Mark.on` in `glass/Cover.kt`) non lo sa.
    O si conta la foto già ravvivata, o il velo copre cinque centesimi in più dove è molto accesa: ma cambia anche le Home girate, che
    già si leggono, e va guardato in foto.
26. **L'editor sopra una foto a mezza luce**: il widget è nudo, nella tinta che lì si legge, e può essere scuro dove la Home lo scriverà
    in bianco sul suo velo (`widget/Editor.kt`). Era così anche nella 0.5.0. Bianco e nudo chi lo sta facendo non lo leggerebbe: da
    provare col velo della Home anche lì, ma solo quando le due tinte non sono la stessa.
27. Fatto dopo la 0.5.0 (1a021efe): su una Home girata il centro di un quadrante, la lancetta dei secondi e il disco di oggi in un mese
    hanno l'accento della Home, come l'anello della batteria, e non il blu scuro di Chiaro.
28. **Le icone di vetro a colori sul velo della sera** (Monokai, Laguna, Ambra): dove hanno già un velo sotto, nel dock e in una cartella
    aperta, stanno su un velo d'inchiostro leggero (`Theme.tile`), e lì il rosa di Monokai è a 1,5:1. Provata la tessera del colore del
    vetro del tema, come su una Home girata (63d3dac7, tolta con 7ed7131f): il rosa va a 3,0:1, ma nel dock le tessere sono nere in Ambra,
    petrolio in Laguna e quasi niente in Monokai, accanto a quella di una cartella che resta chiara, e in foto è peggio. Se si riprova
    vanno cambiate tutte insieme.

Quello che resta di «Annulla», del menu di un riquadro e della cornice (revisione e direttore artistico, 26 dicembre: "niente che
blocchi"):

29. **Un «Ripeti» accanto ad «Annulla»**: vuole che anche quello che si è annullato resti ad Android, il widget di un'altra app e la
    scorciatoia, finché si può rimettere (`Steps` in `home/Undo.kt`, `Undo.seen`). Senza, chi annulla una volta di troppo rifà a mano.
30. **«Annulla» che si accende cambia solo da spento ad acceso**, e chi guarda l'icona appena tolta può non accorgersene: un respiro solo
    del segno, da 1 a 1,12 e ritorno in circa 250 ms (`BarSign` in `home/HomeScreen.kt`). Da giudicare sul telefono.
31. **I tasti meno degli altri riquadri mentre c'è una cornice**: farli sbiadire, e resta una cosa sola da guardare. Cambia però cosa fa un
    tocco lì (`SizeFrame.meant`): va pensato.
32. **«Cerca» tagliata a metà lettere dal menu di un widget della seconda fila** (`menu-seen-on-a-dark-photo-widget.png`: il menu finisce a
    y 2028, «Cerca» va da 1991 a 2080). Provare a spegnerla quando un menu le passa sopra.
33. **Il nome dell'icona tenuta** si scurisce col resto: acceso insieme a lei.
34. **Quello che un menu lascia fuori di poco**: quello di un'icona del dock con quattro righe comincia 1 dp sotto le icone dell'ultima
    fila, e ne copre i nomi; in una cartella aperta gli angoli in basso del pannello spuntano 12,5 dp ai suoi lati
    (`menu-seen-on-a-dark-photo-folder.png`); quello corto di una Home bloccata lascia strisce delle icone che ha sotto.
35. **Coi caratteri al 200% i segni della barra** restano di 22 dp accanto a un «Fine» molto grande: farli crescere un poco, come quelli
    accanto a una parola (`WordGlyph`).
36. **Gli archi su una Home scura** sono 4 dp di bianco pieno, e a grandezza vera vanno bene. Solo se sul telefono pesano: 3 dp all'85%,
    come nei temi chiari.
37. **Due cose con lo stesso nome tolte di fila** sono dette una volta sola a chi non vede (`HomeState.taken` è lo stesso testo). Letto nel
    codice, da sentire con TalkBack vero.

Quello che resta della strada tra «Cerca» e il campo (direttore artistico, 26 dicembre: "la strada regge, niente blocca"). Quello che lui e
la revisione volevano corretto è fatto, dopo la 0.5.0: la parola e la lente restano scure per tutta la strada, e coi caratteri al 200% la
lente è una sola (51ba7d99); il segno in fondo al campo va con la fine del vetro, e viene intero (56ddde70); la Home lascia prima il posto
alla ricerca (042b3107); una riga accesa ha un disegno solo, per il tasto Vai e per il suo menu (f0e58965); aprendo, il campo non passa più
il suo posto (364fff0b). Di E2 è fatto quello che tocca la ricerca: campo e riquadro sono larghi quanto il dock (b3f969a9). Le foto
`focus-moves-*` sono della release (gruppo `focus-seen`), le altre del debug (`library`).

38. **I numeri che dice il telefono**, uno alla volta e in quest'ordine (i conti sono a 120 Hz). La molla che apre, `Motion.SearchSettle`:
    se il tasto non si vede salire, la rigidezza da 300 a 260, mai sotto 240; nel punto più svelto il vetro passa da 37 a 34 dp per
    fotogramma. Poi `Motion.SearchWay`: da 200 a 240 dp se il tasto scappa al dito, mai oltre 260, dove il controllo che apre con 130 dp
    starebbe sul limite, né sotto 200. Per ultima la curva della larghezza (`Passage` in `home/Focus.kt`), solo se la scritta sembra ancora
    tagliata: esponente 2,5, mai meno di 2.
39. **Con qualcosa di scritto, tornando giù**, la parola scritta e «Cerca» sono per un momento tutte e due sotto il 20% e una sull'altra, e
    il tasto sembra vuoto (`search-away-5.png`): lasciata andare, circa 23 ms. Si può accorciare quel cambio (`APART` in `home/Focus.kt`),
    ma sono due parole diverse, e un passaggio ci sarà sempre.
40. **Lo sfondo doppio**: da 125 a 175 dp si vede il profilo nitido della foto sopra la sua copia sfocata (`focus-light-photo-half-3.png`).
    È la dissolvenza che ha sempre avuto anche l'elenco. Una copia sfocata a metà la toglierebbe, per circa 0,65 MB: vale per tutti e due,
    e vuole un compito suo.
41. **Il tasto premuto è al 94%**, e il vetro che parte è a misura piena: circa 3 dp per lato in un fotogramma. Se sul telefono si vede uno
    scatto, la strada comincia dalla misura che il tasto ha in quel momento.
42. **Il cursore si vede già nella capsula in viaggio**, aprendo con un tocco (`focus-moves-again-2.png`): può venire da 0,85 della strada,
    insieme a quello che sta sotto il campo.
43. **Con una lingua che si legge da destra** le due parole stanno ai due capi opposti del vetro: a 25 dp sono tutte e due tenui e una
    sull'altra, e tra 37 e 50 dp quella del campo ha le prime lettere tagliate a sinistra. La Preview non ne fa foto.
44. **Il menu di una riga trovata**: le sue parole cominciano 4 dp prima dei segni delle righe. Con 22 dp di margine invece di 18
    starebbero sulla stessa linea, ma il menu è lo stesso anche sulla Home, e lì va riguardato.
45. **Il tratto in cui ci sono solo il vetro e lo sfondo** (`focus-*-half-2.png`): se sembra ancora vuoto, quello che sta sotto il campo
    può comparire prima, `Motion.FIELD_NEAR` da 0,85 a 0,75.
46. **In inglese, coi caratteri al 150%**, le ultime lettere della scritta e il segno in fondo si toccano per un tratto breve, da 0,55 a
    0,60 della strada, quando il segno è ancora sotto il 16%: contato, non visto in una foto.

## 10. Dalla revisione della 0.6.0 (26 dicembre 2026), per dopo

Il direttore artistico ha messo la 0.6.0 accanto alla 0.5.0 (fogli in `scratchpad/art-06/sheets/` di quella sessione). Prima
della versione si corregge solo la riga del web, che ha di nuovo «Sul web» quando non è la prima del vetro (`chore/before-0.6.0`).
Il resto è qui:

47. **L'Orologio dell'emulatore sopra una foto scura è una tessera bianca** (`turned-light-dark.png`, `laid-home-light-dark.png`,
    `veil-dark`, `follow-*`, e quattro foto su dieci del README): dalla 0.6.0 un disco vecchio col bordo di un colore solo riempie
    la forma (`discOf`, 7d19b81d), e il suo anello bianco sottile diventa la tessera. Su una Home scura è la cosa più chiara.
    Proposta: un disco con un anello sottile (fino a 0,12 del raggio) e neutro (saturazione sotto 0,15), attorno a un colore
    lontano più di 60 livelli, resta sulla placca come nella 0.5.0. Si fa solo provandolo prima e dopo sulle 285 icone vecchie
    vere, in ogni forma, come 7d19b81d («nessuna peggiora» su 21 e 31 che cambiavano): quelle icone non sono in questa sessione.
    Sul telefono dell'utente l'Orologio di GrapheneOS è adattivo, e questo non succede.
48. **La pagina Widget sulla Home girata** (`turned-light-dark-gallery.png`): l'anteprima di Oggi ha il giorno nell'accento, che
    sulla Home è bianco: l'accento del giorno e della data va deciso con `stand.ofHome`, come sulla Home.
49. **La scheda di Monokai in Aspetto**: le due lastre grigie dietro anello e giorno sono quelle della Home, ma in piccolo pesano.
    Da guardare sul telefono prima di cambiarle.
50. **Da guardare sul telefono**: il cambio di tema di «Segui il telefono» (in `follow-evening-1` c'è ancora quello del giorno: se
    arriva tardi o con un lampo), «Cerca» che diventa campo a metà strada, la lampada dietro «Cerca» con la luminosità vera, il
    quadrante scuro a 0,80 sui temi chiari.
51. **Le proposte sotto «Sul web»** (`house-themes-light-asks`, `search-people-found`, `apps-search-meteo`, release con Android 15):
    da quando il web ha il titolo sotto altri risultati, «Cerca anche nei contatti», «tra file e musica», «negli SMS» stanno
    sotto di lui e sembrano del web. Tra l'icona del web e quella della prima proposta ci sono 30 dp, dentro un gruppo 19.
    Proposta: quando il web ha il titolo, le proposte hanno sopra lo stacco di una sezione, 20 dp invece di 12.
52. **Il tasto di una cosa di casa su `Theme.hint`, nei temi chiari** (foglio `g-1`, `g-9`): è come i tasti di un contatto, ma
    stacca dal fondo 9 livelli (#EEF1F4 su #F7F9FB), e 7 sulla riga accesa; prima 19-21. La parola si legge, la pastiglia quasi
    no. Da guardare sul telefono, al sole, con il 50: se sparisce si alza il fondo di tutti i tasti di una riga, casa e
    contatti insieme.

## 11. Provato per la 0.8.0 (27 dicembre 2026, `feature/finish-0.8`)

Sulle 285 icone vecchie vere di F-Droid, prima e dopo, in Scuro e in Chiaro (fogli nello scratchpad di quella sessione,
`now/rifiniture/plates/`: `disc-sheet.png`, `c-dark-*.png`, `k-dark-*.png`).

53. **Il 47 è fatto, per l'anello bianco** (`Disc.ringed` in `apps/Ground.kt`, con la sua prova in `OwnTileTest`): un disco in un
    anello bianco al più di un ottavo del raggio, attorno a un colore lontano più di 60 livelli, sta sulla sua placca e non riempie
    la forma; dove la forma è un cerchio resta un disco. Delle 285 cambia una sola, `com.digitalfishfun.openshift`: era una
    tessera bianca, ora sta sul suo magenta scuro in Scuro e sul suo rosa chiaro in Chiaro, meglio in tutti e due. L'anello nero
    (`com.antonok.warpclock`, `com.github.jameshnsears.quoteunquote`), che la proposta metteva insieme come «neutro», resta com'è:
    in Scuro la tessera nera si confonde con lo sfondo e tiene il disegno grande, sulla placca sarebbe più piccolo, cioè due su due
    non meglio. L'Orologio dell'emulatore si guarda nelle foto della Preview (`turned-*`, `veil-*`).
54. **Le placche oliva e marroni nei temi scuri: provate, non fatte.** Sono le placche scure (`toned(colore, 0.24, 0.40)`) dei
    disegni arancioni, gialli e verde oliva: 44 icone sulla placca, da 16° a 96° di tinta, tutte sulla scura in Scuro, e 3 (gialle)
    anche in Chiaro. Più scure e meno sature (luce da 0,19 a 0,22, forza da 0,18 a 0,30, piena tra 30° e 70° e a zero sotto 12° e
    sopra 95°) se ne leggono peggio 3 su 44, oltre una su venti: `com.easwareapps.baria` (la scheda nera: punti a 1,5:1 dalla
    placca dall'89% al 37%), `ch.blinkenlights.android.vanillaplug` (la cassa nera, dal 67 al 56%) e `com.jovial.jrpn` (la
    calcolatrice scura, dal 71 al 59%): il disegno scuro si perde sulla placca più scura. Meno sature e chiare uguali (la stessa
    luminanza, forza 0,22 o 0,28) nessuna peggiora, ma cambiano poco: un kaki grigio al posto dell'oliva. Per farle davvero più scure
    la placca dovrebbe guardare anche quanto del disegno è scuro: da decidere col direttore artistico.
