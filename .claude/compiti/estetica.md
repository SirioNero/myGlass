> **Bozza.** Scritta il 24 dicembre 2026 dal direttore artistico dopo cinque critici, sulle foto di `main` (87bf355, prima del
> vetro nuovo). Uno scettico l'ha controllata sul codice e sulle regole (i suoi verdetti sono in fondo); il controllo sulle foto
> e la versione definitiva non ci sono: gli agenti hanno finito i token della settimana. **Dopo questa bozza l'utente ha detto:
> "Ci sono troppi vetri anche dove non servono"**: il capitolo "Dove sta il vetro" è ancora da scrivere, e cambia ogni voce che
> tiene una pagina come pila di schede di vetro. I percorsi sotto `/tmp/…/scratchpad` erano della sessione di quel giorno.
# L'estetica di myGlass: l'idea, il sistema, la lista

Scritto il 24 dicembre 2026 dal direttore artistico, mettendo insieme cinque critici (materiale; caratteri e spazio; icone, widget e sfondi; pagine e comandi; colore e temi). Guardato: ogni schermata di `main` (a0a4edd: la 0.3.0 più le cartelle) nei nove temi, la pagina Misure mandata dall'utente (tema Chiaro su un fondo scuro, Android 17, 120 Hz), e il ramo `feature/clean-look` al commit 9e48b8c, che ha già rifatto vetro, temi e comandi: ogni voce dice cosa c'è già lì e cosa resta.

L'utente, il 24 dicembre: «L'aspetto non è ancora pulito come l'iPhone, lo vorrei più simile e adesso siamo al livello estetico dei primi iPhone, sa da vecchio». Somiglianza di stile, disegni nostri: nel codice, nei testi e nelle schermate niente nomi, icone o sfondi di Apple.

**Come si usa.** Ogni voce della lista ha un numero (E1, E2…) che non cambia: citarlo nel commit. `look-1` è la parte 1 di `feature/clean-look` (vetro, temi, comandi, widget di myGlass, sfondi); `look-2` la parte 2 (icone, Home, pagine). Una voce è finita quando ci sono la foto prima e dopo, i test verdi e il gruppo di controlli che la riguarda `ok`. I numeri sono punti di partenza, provati su foto o su disegni: si ritoccano guardando, senza cambiare la regola.

**Le foto.** I nomi `<nome>.png` sono quelli della Preview: di `main` su `ci/preview-design-audit` (debug); del ramo su `ci/preview-feature-clean-look` (debug) e `ci/preview-feature-clean-look-try` (release), tutte e due di 9e48b8c. Le prove (ritagli e disegni fatti per questo documento) sono nella scratchpad della sessione, scritte col percorso intero: se la sessione è finita si rifanno dai numeri. Il disegno dei widget si rifà con `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/tools/widgets_proof.py`.

## 1. L'idea

1. Fogli di vetro sottili su uno sfondo calmo: un filo di luce sul bordo, il corpo piatto, un'ombra larga che quasi non si vede.
2. Un livello solo di vetro: quello che sta sopra un foglio (tasti, scelte, campi, icone) è piatto, un velo del colore del testo. Mai un vetro dentro un vetro.
3. Il colore è dello sfondo e delle icone; l'interfaccia è neutra. L'accento si vede una volta per schermata: il tasto da premere, e quello che è acceso.
4. Cinque misure di carattere e tre pesi. I numeri grandi dei widget sono leggeri; sopra, un'etichetta piccola in maiuscolo nell'accento.
5. Poche linee: nelle pagine 16, 24 e 34 dp; sulla Home un bordo solo a 33 dp e 30 dp tra una cosa e l'altra. Tre raggi: 30, 24, capsula.
6. Sopra una foto un vetro o resta vetro o diventa un foglio del suo colore: mai un grigio a metà.
7. Tanto spazio: una schermata dice una cosa, e quello che si tocca una volta sola sta chiuso.
8. Quello che lo distingue, e non è una copia: ogni tema è un mondo intero (uno sfondo disegnato da noi, il suo vetro, i colori che dà a tutto il telefono); la luce sul filo segue il telefono; le icone hanno la forma scelta e possono essere di vetro; i widget si fanno a mano; Ambra e Carta non somigliano a nessuno.
9. Non deve più avere: cuscini e rilievi, bordi spessi, lucido sui tasti, ombre pesanti, doppi fili sulle icone, placche bianche nei temi scuri, vetri dentro vetri, quattro macchie d'accento in una scheda, tre bordi diversi sulla Home, grigio latte.
10. Ogni correzione sta nelle regole: un tema e un widget sono file di dati, gli shader restano 8, niente lavoro in più mentre qualcosa si muove, ogni testo in due lingue, caratteri fino al 200%, TalkBack, nessuna dipendenza, nessun permesso.

## 2. Il sistema

### Il materiale: un foglio di vetro

| Parte | Numeri | Dove sta |
|---|---|---|
| Filo di luce | largo 0.7 dp (mai meno di 1.25 px); tutto intorno `outline` 0.08–0.15, e 0.45–0.50 dove non c'è ombra (Ambra, Carta); dal lato della luce `rim` 0.4–1.0 | `glass.agsl`, `Cut.kt` (`LINE`), file del tema |
| Corpo | piatto: `relief` del tema 0–0.30 (sette temi su nove a 0.14 o meno). Il bordo che piega la luce è `bevel × (0.3 + 0.7 × relief / 0.75)`: 6–8 dp su una scheda, 3–4 su un'icona | `Cut.kt`, `GlassTheme.kt` (`DEEP`) |
| Ombra | `shade` 0.12–0.16 nei temi chiari, 0.28–0.34 negli scuri, 0 in Ambra; metà della forza al bordo, finita entro 30 dp. Scheda `lift` 26 / `drop` 8; icona e capsula 12 / 4 | `glass.agsl`, `Glass.kt` |
| Lente | `bend` del tema 0.15–1.6, moltiplicato per il rilievo: su un foglio quasi non c'è. `split` 0.05 (0.10–0.12 solo Alba e Laguna) | file del tema |
| Copertura | del tema, sul suo sfondo: 0.22–0.80. Sopra una foto: o quella, o 0.92 (E1). Schede da leggere: almeno 0.78, con `frost` 1 e `vivid` 1 (E4) | `Cover.kt`, `GlassTheme.kt`, `Kit.kt` |
| Colore dietro | `vivid` 1.0–1.6; nei temi chiari non oltre 1.35 | file del tema |
| Angoli | curva continua, `corner` 2.2–3.6. Tre raggi: 30, 24, capsula; dentro un riquadro, quello di fuori meno il margine (E33) | `Squircle.kt`, `Glass.kt` |
| Un livello solo | su un riquadro niente è un riquadro: tasti, scelte, campi e icone sono `ink` al 9%, piatti (E12) | `Kit.kt` (`LocalOnPane`, `QUIET`) |

### I caratteri

| Nome | sp | Peso | Dove |
|---|---|---|---|
| `Title` | 30 | Bold, Display, −0.4 | titolo della pagina |
| `Section` (nuova) | 22 | SemiBold, Display, −0.3 | sezioni scritte sullo sfondo; risultato grande di un conto |
| `Head` | 16 (oggi 17) | SemiBold | titolo di una scheda, tasti, valore tra più e meno |
| `Body` | 16 | Regular | righe e testo |
| `Small` | 13.5, riga 18 | Regular; Medium per etichette e scelte; SemiBold per i titoli dei gruppi | dettagli, etichette dei comandi |
| `Label` | 12 | Medium | nomi sotto le icone, didascalie |
| Widget | etichetta 13.4 · riga 16 · numero grande | 600 · 500 · 300 | i widget di myGlass, in frazioni del riquadro |

Tre pesi nelle pagine (Regular, Medium, SemiBold); Bold solo il titolo della pagina; 300 solo i numeri grandi dei widget. Il testo secondario è `soft`: il testo al 74% (oggi 66%).

### Gli spazi

| Cosa | dp |
|---|---|
| Linee a sinistra nelle pagine | 16 il bordo di ogni vetro · 24 quello che è scritto sullo sfondo · 34 il testo nelle schede |
| Dentro una scheda | 18 ai lati, 16 sopra e sotto; 8 dentro un gruppo, 20 tra due gruppi |
| Tra due schede | 16; prima di una sezione 28 |
| Cima della pagina | sfumatura 32, prima scheda a 24 |
| Righe | almeno 44; di un menu 48; una riga che apre una pagina 56; filetto di 1 dp, `ink` 10%, rientrato di 18 |
| Tutto quello che si preme | alto 40 (tasto, scelta, tondo, più e meno); area di tocco mai sotto 40 |
| Home | margine 18; bordo dei vetri e delle icone a 33; 30 tra due riquadri; dock a 19 dai lati con 14 intorno alle icone |
| Tratto dei segni | 1.6 dp ovunque; 1.8 accanto a un testo SemiBold |

### I comandi: uno stile ciascuno

| Comando | Com'è |
|---|---|
| Tasto principale | capsula piena d'accento, alta 40, testo 16 SemiBold nel colore che ci si legge meglio (E29). Uno per schermata |
| Tasto quieto | su una scheda `ink` 9% piatto; sullo sfondo un vetro `Pane.Pill`. Testo 16 SemiBold |
| Scelta (etichetta) | capsula alta 40, 13.5 Medium, `ink` 9%. Scelta: `ink` 88% pieno, testo in negativo, SemiBold. Mai l'accento |
| Selettore a segmenti | per 2–4 scelte che si escludono: binario `ink` 9% alto 40, segmenti larghi uguale, quello scelto come sopra, rientrato di 3 |
| Interruttore | 52 × 31; spento `ink` 16%, acceso accento; pomello bianco con ombra morbida, senza contorno |
| Cursore | binario di 4 dp `ink` 16%, parte piena d'accento, pomello bianco di 23.5 dp con ombra morbida |
| Campo | in una scheda `ink` 9%, raggio 16; sullo sfondo una capsula di vetro. Testo 16 Regular |
| Più e meno | due tondi da 40, `ink` 9%, il valore in mezzo |
| Riga che apre una pagina | la riga intera, con una freccia a destra: niente etichetta «Apri» |
| Domanda | al centro, larga al massimo 320, raggio 24; «Annulla» quieto e l'azione principale a destra |

### Icone e nomi

| Cosa | Numeri |
|---|---|
| Misura | `min(cella × 0.68, 66 dp)`: 64 dp su uno schermo largo 411; la forma è quella scelta in Aspetto |
| A colori | un filo di luce solo (2.4% del lato, alfa 96); ombra `shade × 0.35`, sfocata 10 dp, 3 dp più giù; la placca delle icone vecchie è del colore del tema (E10) |
| Di vetro | sullo sfondo un vetro `Pane.Icon` (bordo 3–4 dp, `lift` 12, `drop` 4); su un riquadro una tessera piatta `ink` 9% (E12); il disegno di un'icona vecchia al 64% del lato, in due livelli (E11) |
| Nome | `Label` 12 Medium, una riga, a 6 dp dall'icona; alone nero 55% di 7 px sotto un testo chiaro, bianco 30% di 4 px sotto uno scuro (E30) |
| Cartella chiusa | un vetro e nove mini, senza placchette |
| Meno, in modifica | disco di vetro di 22 dp, area di tocco 40 |
| «Cerca» | capsula di vetro alta 34, `Small` Medium, segno di 16 dp |

### I widget di myGlass

| Cosa | Numeri |
|---|---|
| Riquadro | il vetro del tema, raggio 30 (20 per una cella sola); intorno circa un decimo del lato corto |
| Etichetta | maiuscolo, 600, accento, `h` 0.075 (13.4 sp), a 32 dp dall'alto (`y` 0.135 in un riquadro di due file) |
| Numero grande | 300, `h` 0.50–0.68; non si restringe mai: provare le cifre più larghe |
| Riga piccola | 500, testo al 70%, `h` 0.09 (16 sp); non si restringe mai: provare «settembre 2026» e «September 2026» |
| Anello | `thick` 0.2 (7–8 dp); il numero dentro a 500, con 15 dp d'aria per parte |
| Ritmo | spazi uguali tra le righe (28 dp); sotto, non più di una volta e mezza quello sopra |
| Mai | due misure a un punto di distanza; un testo che cambia misura col contenuto; più di tre pesi |

Le misure in sp valgono col riquadro di oggi, alto 216 dp. Dopo E2 è alto 199.5: l'etichetta passa a `h` 0.08, la riga piccola a 0.095.

## 3. La lista

### Cosa ha già fatto la parte 1 (ramo `feature/clean-look`, 9e48b8c)

| Cosa sapeva di vecchio | Su main | Sul ramo | Resta |
|---|---|---|---|
| Cuscino sui riquadri | bordo sfumato per 7 dp e più (Scuro, luce a passi di 2.3 dp dal bordo: 126, 61, 54, 49) | piatto dopo 2 dp (63, 38, 36, 36) | guardare Laguna sul telefono |
| Ombra pesante | nel canale tra due riquadri: luce 11 su uno sfondo di 28 (Scuro), 184 (Chiaro) | 16; 205 | niente |
| Lucido sul tasto principale | un vetro colorato col suo riflesso | capsula piatta d'accento | il testo sopra: E29 |
| Pomelli col contorno | sì | ombra morbida, niente contorno | niente |
| Altezze dei comandi | ognuno la sua | 40 quello che si preme, 44 la riga | niente |
| Orologio grande | ora sopra, data sotto | data in maiuscolo nell'accento sopra l'ora, cifre leggere | la misura dell'etichetta: E9 |
| Tema chiaro su foto scura | `#B8B9BB` | `#CFD0D2` | E1 |
| Nastri degli sfondi | ombre forti | ombre più leggere in Chiaro, Scuro e Monokai | E5, E13, E14 |

La Preview della release del ramo è tutta `ok` (`measures`: 0 Home rifatte, 18 vetri, 0 shader) tranne `search-top`, `FAIL` per un errore dello script (`ZeroDivisionError`), non dell'app: va visto prima di unire.

### Molto

**E1 · molto · look-1 · Sopra una foto: o vetro o foglio**
- Dove: Home e ogni pagina, quando un tema sta sopra una foto o sopra il suo sfondo scurito. È il telefono dell'utente: Chiaro su un fondo scuro.
- Foto: `read-light-after.png`, `read-dark-after.png`, `look-wallpaper-home.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/sopra-una-foto-dopo.png`, e `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/materiale/prova-latte-grigio.png`.
- Cosa non va: per farsi leggere il vetro si ferma alla copertura più bassa che basta, e quella è sempre un grigio a metà. Chiaro su scuro: riquadri `#B8B9BB` su main, `#CFD0D2` sul ramo (regola `LIGHT` 0.8), `#A8C2C1` sulla foto verde (copertura 0.77), `#B6B7B9` sul telefono dell'utente. Scuro su chiaro: `#626E7E`. Accanto alle placche bianche delle icone sembra plastica grigia.
- Come: due stati soli, in `glass/Cover.kt` `clearOver`. Il vetro del tema resta com'è disegnato (`Tuning().clear`) solo se, dove la foto è più lontana dal suo colore, testo (4.5:1) e accento (2.1:1) si leggono e il riquadro resta del suo colore: per un vetro chiaro la soglia `least` che c'è già (`LIGHT` 0.8, `DARK` 0.2, `MIDDLE` 0.5), usata come prova e non come bersaglio; per uno scuro la stessa allo specchio (nel punto più chiaro di una foto chiara, non più di 0.12 sopra la sua tinta). Se no va in fondo (`0f`), senza passi in mezzo: via il ciclo. In `theme/GlassTheme.kt` `tuned` il fondo di Trasparenza sale da 0.86 a 0.92. Attesi: Chiaro su scuro circa `#ECECEC` (testo 14.7:1), Scuro su chiaro circa `#495564` (7.3:1). Da riscrivere: i test di `Cover.kt`, il paragrafo di `docs/THEMES.md`, la frase sotto il cursore in Aspetto (due lingue); il controllo `look-wallpaper` legge 0.77 e leggerà 0.92. Chi ha mosso Trasparenza resta com'è.

**E2 · molto · look-2 · Home: un bordo solo, e 30 dp tra le cose**
- Dove: Home, ogni pagina: widget, cartelle grandi, icone, dock.
- Foto: `home-dark.png`, `home-light.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/home-tre-bordi.png`.
- Cosa non va: tre bordi a sinistra: il vetro del dock a 12 dp, quello dei widget a 25, le icone a 33. Tra due widget ci sono 14 dp, tra due icone 30. Niente è allineato a niente.
- Come: una regola: un riquadro va dal bordo esterno della sua prima icona a quello dell'ultima, nome compreso. Rientro ai lati da 7 dp a `((cellW − icona) / 2).coerceIn(7.dp, 16.dp)` (oggi 15: il vetro parte a 33 dp, e tra due widget ce ne sono 30); in basso da 7 a `cellH − 7 − icona − 6 − riga del nome` (23.5 dp: 30 anche in verticale), tra 7 e 24; coi nomi spenti come ai lati. Dock: vetro a 19 dp dai lati (oggi 12), 14 dp intorno alle icone, raggio = raggio dell'icona + 14 dp. Tutto dal piano della griglia (`Plan`, `Grid`, `CellGrid` con due rientri e i suoi test; `Grid.placeOf`, `faceOf`, `Minis`). Le celle non cambiano, quindi nemmeno le Home salvate; ai widget delle altre app si ridice la misura (`OPTION_APPWIDGET_SIZES`). Dopo `feature/home-shape` in main, prima di `feature/resize` o insieme (le maniglie stanno su questi bordi); rifare `folders`, `folders-seen`, `guests`. Poi ripassare le frazioni dei widget (E8, E9): il riquadro è più piccolo dell'8%.

**E3 · molto · look-2 · L'accento solo per l'azione e per «acceso»**
- Dove: Aspetto (schede Icone, Sfondo, Su tutto il telefono), editor dei widget, pagina Widget, Licenze, Tutto in un file.
- Foto: `look-more-dark.png`, `gallery.png`, `editor-part.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/icone-due-domande.png`.
- Cosa non va: l'accento pieno fa quattro mestieri: l'azione, la scelta fatta, la linguetta attiva, l'interruttore acceso. Nella scheda Icone ci sono quattro macchie d'accento e nessuna è un'azione; nella pagina Widget la linguetta scelta e «Nuovo widget» sono uguali.
- Come: l'accento pieno resta a tre cose: il tasto principale (uno per schermata), l'interruttore acceso con la parte piena del cursore, il contorno del tema in uso. Una scelta fatta è neutra: `Chip` scelto = `theme.ink.copy(alpha = 0.88f)` pieno, testo SemiBold nel colore che ci si legge (E29); la forma scelta delle icone ha l'anello di 2 dp del colore del testo, come i colori in `Swatches`. Due-quattro scelte che si escludono diventano un selettore a segmenti uguali (binario `ink` 9%, alto 40, segmento scelto rientrato di 3 dp). Nello stesso commit le `Chip` usate come azione passano a `PillButton(main = true)`: «Imposta» (`ui/LookScreen.kt`, `Step`), «Sostituisci» (`ui/BackupCard.kt` 107), «Fatto» (`widget/Editor.kt` 482): se no diventano nere. Cambia il punto 2 di `look.md`, che voleva l'accento anche per la scelta fatta. In Scuro guardare che il tasto principale resti la cosa più forte: se no 0.88 scende a 0.72. `selected` per TalkBack resta. Dopo look-1 in main: tocca `ui/Kit.kt`.

**E4 · molto · look-1 · Schede da leggere: più coperte, senza colore dietro**
- Dove: ogni pagina (Aspetto, Misure, Ricerca, Widget, editor), i menu, i risultati: tutto quello che usa `readable()`.
- Foto: `measured.png`, `editor.png`, `menu.png` (Monokai). Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/materiale/prova-schede-monokai.png`.
- Cosa non va: una scheda da leggere copre il 66%: dietro il testo passano i colori dello sfondo. In Monokai le bande arcobaleno attraversano Misure, l'editor e il menu (scarto di colore dietro il testo: 66 livelli); in Chiaro su scuro le schede sono `#B6B7B9`.
- Come: in `ui/Kit.kt` `readable()` la copertura minima sale da 0.66 a 0.78, e questi vetri hanno sfocatura piena e colore non spinto: due campi facoltativi `frost` e `vivid` in `Pane` (`glass/Glass.kt`), letti in `cutOf` (`pane.frost ?: look.frost`, `pane.vivid ?: look.vivid`); `readable` mette `frost = 1f`, `vivid = 1f`. Sono numeri che lo shader ha già: gli shader restano 8, e il conto si fa una volta in `Cut`. Sulla prova lo scarto dietro il testo in Monokai scende da 66 a 34.

**E5 · molto · look-1 · Lo sfondo di Monokai**
- Dove: tema Monokai: Home, elenco delle app, ogni pagina.
- Foto: `home-monokai.png`, `home-again-monokai.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/colore-temi/monokai-sfondo-prove.png`.
- Cosa non va: le bande piene di sei colori passano sotto icone, nomi e dock: più di metà dei nomi sta sotto 4.5:1, e il colore forte copre il 26% dello schermo. È il tema più debole, e il terzo che si vede.
- Come: in `tools/wallpapers/make_wallpapers.py`, `BANDS` di Monokai: nastri sottili, raccolti dietro i widget. `wave` da 0.105 a 0.045; bordi dei fogli: `#2B2C26` −0.400, `#33342C` −0.300, `#66D9EF` −0.200, `#A6E22E` −0.170, `#E6DB74` −0.140, `#FD971F` −0.110, `#F92672` −0.080, `#AE81FF` −0.050, fondo `#272822` −0.020; `shadow` da 0.24 a 0.15. Icone, nomi e dock stanno sul fondo scuro: i nomi sotto 4.5:1 passano dal 55% a 0, il colore forte dal 26% all'8% dello schermo. Ridisegnare `monokai.webp` con lo script (`skia-python` serve solo a chi lo lancia). Scartate le bande sotto il dock (lo colorano) e i colori spenti (tolgono il carattere al tema).

**E6 · molto · look-2 · Aspetto: la prima schermata**
- Dove: Aspetto in cima, e la prima volta.
- Foto: `first-run.png`, `first-run-look.png`, `look-dark.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/prima-volta-dopo.png`.
- Cosa non va: la scheda «Su tutto il telefono» riempie la prima schermata: «Personalizza» comincia in fondo allo schermo, e quello che si cambia più spesso (sfondo, icone, colore) non si vede. La prima volta l'unica uscita è una X.
- Come: «Su tutto il telefono» diventa una scheda chiusa (`Fold`) che dice com'è messa accanto al titolo: «A posto», «1 cosa da fare», «2 cose da fare» (testi nuovi, due lingue). Si apre da sola finché c'è qualcosa da fare: la prima volta «Imposta» si vede. «Segui il telefono» resta fuori, sotto i temi, col dettaglio in una riga. La prima volta, in fondo allo schermo, un tasto principale «Fine» largo quanto la pagina; la X resta. Il controllo `system-colours` legge quella scheda: quando è chiusa lo script la apre con un tocco. Coi caratteri oltre il 130% lo stato va sotto il titolo.

**E7 · molto · look-1 · Caratteri: cinque misure, e un titolo di sezione vero**
- Dove: tutte le pagine.
- Foto: `look-more-dark.png`, `look-end-dark.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/pagine-controlli/section-rank.png`.
- Cosa non va: il titolo di sezione («Personalizza», «Altro») e il titolo di una scheda hanno la stessa misura, 17 sp SemiBold: la pagina non ha gradini. 17 e 16 sp stanno a un punto di distanza; il risultato di un conto ne aggiunge una sesta, 24.
- Come: `ui/Theme.kt`: `Type.Section` nuovo, 22 sp SemiBold `DisplayFont`, −0.3 sp; `Type.Head` da 17 a 16 sp; le altre restano. `soft` da 0.66 a 0.74. `ui/Fold.kt` `Section`: usa `Type.Section`, sulla linea dei 24 dp come il titolo della pagina (8 dp dentro i 16 della pagina, non 18), con 12 dp in più sopra. Le etichette dei comandi (cursore, più e meno): `Small` Medium, testo pieno. Il risultato grande di un conto (`search/Results.kt`, 24 sp) prende `Type.Section`: quella riga la fa look-2. Provare al 200%: «Personalizza» a 44 sp sta in una riga.

**E8 · molto · look-1 · L'anello della batteria**
- Dove: widget Batteria, sulla prima Home di ogni tema.
- Foto: `home-<tema>.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/prova-widget.png` (a sinistra com'è, a destra coi numeri nuovi).
- Cosa non va: l'anello è spesso 14.3 dp, un ottavo del suo lato, e il numero in SemiBold lo tocca: «100%» è largo 79 dp in un foro di 86. È l'oggetto più pesante della prima Home, e la parte 1 non l'ha toccato.
- Come: solo `assets/widgets/2-battery.json`: `thick` dell'anello da 0.5 a 0.2 (7.8 dp); testo `x` 0.30, `y` 0.425, `w` 0.40, `h` 0.15 (27 sp), `weight` 500. Con «100%» restano 17 dp per parte tra numero e anello.

### Abbastanza

**E9 · abbastanza · look-1 · Widget Oggi, Mese, Orologio: un'etichetta, un ritmo**
- Dove: i tre widget con un'etichetta in maiuscolo; poi gli altri.
- Foto: `home-<tema>.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/prova-widget-scuro.png`.
- Cosa non va: tre etichette in maiuscolo, due misure: 15 sp nell'orologio, 18 in Oggi e in Mese. In Oggi gli spazi sono 26 / 22 / 46 / 39 dp, e la riga «mese anno» chiede 30 sp e si restringe secondo il nome: 17.7 sp a settembre, 21.3 a maggio, 28 in inglese a maggio.
- Come: un'etichetta sola: `h` 0.075 (13.4 sp), peso 600, accento. `1-clock.json`: data `y` 0.15, `h` 0.075. `3-date.json`: `{WEEKDAY}` `y` 0.135, `h` 0.075; `{day}` `x` 0.09, `y` 0.22, `w` 0.82, `h` 0.52 (93 sp, peso 300); `{month} {year}` `y` 0.735, `h` 0.09 (16 sp, sempre). Ritmo 32 / 28 / 28 / 42 dp. `5-month.json`: `{MONTH}` `y` 0.135, `h` 0.075; griglia `y` 0.25, `h` 0.66. Facoltativo, in `widget/WidgetView.kt` `fit`: 0.5 sp in più tra le lettere di un testo tutto maiuscolo sotto i 16 sp. Scriverlo in `docs/WIDGETS.md`. Anelli del tempo, Conto alla rovescia, Telefono, Torcia e Lancette non sono in nessuna foto: portarli alle stesse tre misure quando si vedono (Lancette: provare `thick` 0.25).

**E10 · abbastanza · look-2 · Icone a colori: un filo, un'ombra leggera, la placca del tema**
- Dove: Home, dock, elenco e ricerca nei temi con le icone a colori (Chiaro, Scuro, Duna, Alba, Velluto).
- Foto: `home-dark.png`, `home-velvet.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/icone-dopo.png`.
- Cosa non va: ogni icona a colori ha due fili di luce sul bordo (uno largo il 7.5% del lato, uno il 3%): è un rilievo. L'ombra sotto è `shade × 0.8`, sfocata 7 dp, 4 dp più giù. Le icone vecchie, senza un fondo loro, stanno su una placca fissa `#F2F4F7`: nei temi scuri è la cosa più chiara dello schermo.
- Come: `apps/IconArt.kt` `colour()`: un filo solo, `listOf(s * 0.024f to 96)`. Ombra in `apps/AppIcon.kt` e `home/FolderIcon.kt`: `shade × 0.35`, sfocata 10 dp, 3 dp più giù. Placca delle icone vecchie: il colore del vetro del tema portato a luminanza 0.94 nei temi chiari e 0.20 negli scuri (resta chiara se il disegno è scuro: luminanza media sotto 0.30); un campo facoltativo `plate` nel file del tema (`docs/THEMES.md`); si calcola quando l'icona si prepara, e il colore entra nella chiave della cache. Il punto 6 di `look.md` (riempire la forma col colore dell'icona) viene dopo, se serve. Prima contare sul telefono quante app hanno ancora un'icona vecchia: l'emulatore ne ha molte di più.

**E11 · abbastanza · look-2 · Icone di vetro: due livelli puliti**
- Dove: temi con le icone di vetro (Monokai, Ambra, Laguna, Carta), per le app senza un disegno a un colore.
- Foto: `home-lagoon.png`, `home-paper.png`, `home-monokai.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/icone-vetro-dopo.png`.
- Cosa non va: un'icona vecchia disegnata «di vetro» (Calendario, Contatti) è un blocco grigio con dentro i resti della sua immagine: cinque o sei grigi, dettagli impastati. Accanto a quelle col disegno a un colore (File, Galleria) sembra un errore.
- Come: `apps/CutOut.kt`: due livelli puliti al posto della scala di grigi: `0.18f + 0.82f × rise`, con la rampa `(part − 0.30) / 0.25` tenuta tra 0 e 1. Il disegno di un'icona vecchia dentro la tessera scende da 0.80 a 0.64 del lato (`apps/IconArt.kt`). Aggiornare `PixelsTest`. Si prepara una volta, come oggi.

**E12 · abbastanza · look-2 · Dentro un riquadro niente è un riquadro**
- Dove: icone di vetro sul dock, in una cartella aperta, in una cartella grande, in un widget.
- Foto: `home-monokai.png` (dock), `folder-themes-monokai.png`, `folder-themes-paper.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/materiale/prova-icone-su-vetro-scuro.png`.
- Cosa non va: nei temi con le icone di vetro ogni icona su un riquadro è un vetro dentro un vetro, con la sua ombra e il suo filo: oblò. Sul telefono dell'utente la pagina Misure ha contato 806 vetri disegnati in dieci secondi.
- Come: la regola dei comandi del ramo (`LocalOnPane`: su un riquadro un tasto non è un riquadro) vale anche per le icone: dove `LocalOnPane` è vero l'icona di vetro è una tessera piatta, `theme.ink` al 9% nella forma scelta, senza `glass()`, senza ombra e senza filo; l'icona a colori lì non ha ombra. Il dock, `OpenFolder`, la cartella grande e `WidgetView` danno `LocalOnPane`. Sono meno vetri da disegnare: guardare il conto nella pagina Misure prima e dopo. Scartato il ritocco di sola ombra e copertura (`lift` da 12 a 6): restava un vetro su un vetro.

**E13 · abbastanza · look-1 · Chiaro: il foglio si stacca dal suo sfondo**
- Dove: tema Chiaro sul suo sfondo.
- Foto: `home-light.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/canale-prima-dopo.png`.
- Cosa non va: ora che il foglio è sottile, in Chiaro ha lo stesso tono del suo sfondo: in alto il riquadro ha luce 247 su uno sfondo di 241. Lo staccano solo il filo e un'ombra del 12%.
- Come: lo sfondo un passo più scuro e freddo in alto, il foglio più bianco. `make_wallpapers.py`, `BANDS` di Chiaro: `base` `#E4EBF3` / `#D9E4EF`; i primi tre fogli `#DFE8F1`, `#D3E0EC`, `#C2D8EA` (oggi `#F1F6FA`, `#E3EEF6`, `#CFE3F1`); gli altri restano. `light.json`: `cover` da 0.30 a 0.45. Bersaglio: il foglio almeno 12 livelli su 255 più chiaro del fondo in ogni punto (atteso circa 236 su 221). Aiuta anche l'orologio del blocco schermo.

**E14 · abbastanza · look-1 · Sfondi: tagli morbidi, meno fogli, ombre basse**
- Dove: gli sfondi dei temi; è il lavoro più grande della parte 1.
- Foto: `home-lagoon.png`, `home-dune.png`, `home-velvet.png`, `home-dark.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/icone-widget-sfondi/walls-edges-1to1.png`.
- Cosa non va: gli sfondi sono fogli tagliati di netto, con un filo chiaro e un'ombra a ogni taglio, e sono troppi: 9 nastri in Chiaro e Scuro, 11 onde in Laguna, 7 creste in Duna, 9 fori in Velluto. Sotto un vetro sottile ogni taglio si vede, e fa rumore dietro i nomi.
- Come: `bands.sksl` e `sheets.sksl`: un numero nuovo, `soft`, che sfuma il taglio su 0.006 dell'altezza (5 dp). Meno fogli: nastri da 9 a 5 o 6, onde di Laguna da 11 a 5, creste di Duna da 7 a 4, fori di Velluto da 9 a 5. Ombre dei fogli: Duna `shadow` da 0.46 a 0.20; Laguna da 0.55 a 0.25 e `rim` da 0.50 a 0.15; Velluto da 0.50 a 0.25. Una guardia nello script: nella fascia delle icone (y da 0.08 a 0.29) il colore dei nomi sta a 4.5:1 su almeno il 90% dei punti, se no lo script si ferma. Gli sfondi che non cambiano escono identici byte per byte, come oggi. Dopo E5, un tema alla volta, con `home-<tema>.png` prima e dopo.

**E15 · abbastanza · look-1 · Alba**
- Dove: tema Alba.
- Foto: `home-sunrise.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/icone-widget-sfondi/sunrise-sun-widgets.png`, e `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/materiale/prova-alba.png`.
- Cosa non va: il vetro copre il 10% e spinge i colori a 1.5: i riquadri sono caramelle rosa e lilla. Il disco del sole taglia a metà i due widget piccoli con un bordo netto.
- Come: `sunrise.json`: `vivid` da 1.50 a 1.10, `cover` da 0.10 a 0.22, `frost` da 0.30 a 0.70. Nello sfondo il sole ha il bordo sfumato (il `soft` di E14, 0.02 per questo disco). L'accento è in E28.

**E16 · abbastanza · look-1 · Duna**
- Dove: tema Duna.
- Foto: `home-dune.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/materiale/prova-duna.png`.
- Cosa non va: il vetro è color caramello: tinta `#FFE7C4` coi colori spinti a 1.3 sopra la sabbia. Sa di plastica ambrata.
- Come: `dune.json`: `vivid` da 1.30 a 1.05, `tint` `#FFF4E3`, `cover` da 0.22 a 0.34. L'ombra bruna `#7A3E1E` resta. L'accento è in E28.

**E17 · abbastanza · look-1 · Carta**
- Dove: tema Carta, il dock.
- Foto: `home-paper.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/icone-widget-sfondi/paper-dot-dock.png`.
- Cosa non va: il mezzo disco rosso dietro il dock lo tinge di rosa: sembra una macchia.
- Come: `paper.json`: `cover` da 0.62 a 0.80: sotto il vetro il disco resta un'ombra di rosso. Il mezzo disco resta dov'è: un disco intero sopra il dock, proposto da un critico, sembrerebbe un tasto da toccare.

**E18 · abbastanza · look-2 · Segni: un tratto solo, in dp**
- Dove: tutti i segni dell'app (tasti, menu, etichette, ricerca).
- Foto: `menu.png`, `edit.png`, `look-exchange.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/icone-widget-sfondi/glyphs-specimen.png`.
- Cosa non va: il tratto è scritto in ventiquattresimi del segno: 1.65 dp a 22 dp, 1.2 dp a 16, e allora ogni posto lo corregge a mano (2.2, 2.4, 2.6). Quattro segni non si capiscono a 17 dp: Widget, Cestino, Aspetto, la X. «Ridimensiona» e «Separa» usano segni di altri.
- Come: `ui/Glyphs.kt` `GlyphIcon`: lo spessore in dp, `Stroke(stroke.toPx() / k)`, 1.6 dp ovunque e 1.8 accanto a un testo SemiBold; via i casi a parte (`HomeScreen.kt` 576 e 647, `GuestTile.kt` 201, `LookScreen.kt` 424, `Marks.kt` 81). `MarkIcon` in `search/Marks.kt` lo stesso. Ridisegnare: Cestino `M5 7H19M9.5 7V4.5H14.5V7M7 7L8 19.5H16L17 7` (senza le due righe dentro), Aspetto con due linee sole nel mezzo cerchio, la X su 12 unità (`M6 6L18 18M18 6L6 18`), Widget con tre riquadri dagli angoli tondi. «Ridimensiona» usa `Glyph.Larger`, «Separa» ha un segno suo; `Mark.Picture` è `Glyph.Photo`. È di look-2 perché cambia chi chiama `GlyphIcon` in `home/` e in `search/`.

**E19 · abbastanza · look-2 · Ricerca: riga migliore e segni neutri**
- Dove: risultati della ricerca.
- Foto: `search.png`, `library-typed.png`, e le `search-*.png` della release. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/after-search.png`.
- Cosa non va: la riga migliore ha una placca dell'accento al 16%: in Scuro è marrone. Le iniziali dei contatti e le tessere «da scaricare» sono colorate; «Mostra altri» sta fuori dalla scheda, accanto al titolo.
- Come: `search/Results.kt`: riga migliore `theme.ink` al 10% (premuta 14%), raggio 18 dentro 24; «Mostra altri» è l'ultima riga dentro la scheda del gruppo, alta 44 dp; i titoli dei gruppi sulla linea dei 24 dp; i tasti di una riga (`Do`) da 42 a 40 dp. `search/Marks.kt`: `Initials` su `ink` 12% con le lettere nel colore del testo; `ToFetch` su `ink` 8% con la lettera nel colore della tavolozza, bollino di 16 dp spostato di 3 dp, con una freccia giù di 10 dp. Chi fa `feature/focus` ridisegna campo e contenitore: queste righe le prende lui, se tocca `Results.kt` per primo.

**E20 · abbastanza · look-2 · Aspetto: le schede Icone e Sfondo**
- Dove: Aspetto, «Personalizza».
- Foto: `look-more-dark.png`, `look-more-paper.png`, `look-more-amber.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/pagine-controlli/icons-paper-edges.png`.
- Cosa non va: scheda Icone: due file di etichette senza titolo rispondono a due domande diverse (come sono le icone; di che colore è il disegno) e sembrano una fila sola andata a capo. Scheda Sfondo: tre etichette una sotto l'altra, larghe ognuna quanto la sua scritta.
- Come: Icone: ogni gruppo ha la sua etichetta (`Small` Medium): «Forma», «Stile» (nuova), «Colore del disegno» (nuova, solo col vetro); 8 dp tra etichetta e comando, 20 dp tra un gruppo e l'altro; i due gruppi di tre sono selettori a segmenti (E3); un filetto, poi «Nomi delle app». Sfondo: la miniatura, accanto com'è adesso in una riga di testo, sotto due tasti quieti larghi uguale, «Scegli una foto» e «Regola»; «Quello del tema» è una riga col suo tasto, e c'è solo quando c'è una foto. Testi nuovi in `values/` e `values-it/`; oltre il 130% di caratteri i segmenti tornano etichette che vanno a capo.

**E21 · abbastanza · look-2 · Aspetto: «Altro», e la pagina Ricerca, a righe**
- Dove: Aspetto in fondo; pagina Ricerca.
- Foto: `look-end-dark.png`, `look-end-paper.png`, `look-search.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/altro-cinque-schede.png`.
- Cosa non va: «Altro» sono cinque schede una sotto l'altra, e tre hanno una riga sola con un'etichetta «Apri». La pagina Ricerca ha una scheda per ogni interruttore.
- Come: «Altro»: una scheda sola di righe per Ricerca, Misure e Licenze: riga intera toccabile, alta 56 dp con titolo e dettaglio, freccia a destra (`Glyph.Fold` girato), filetti di 1 dp (`ink` 10%) rientrati di 18 dp; sotto restano le due schede chiuse («Tutto in un file», «Scambia temi»). Pagina Ricerca: due schede di righe (cosa trova; dove si apre), e il negozio scelto è una riga col suo valore a destra. I testi restano: la Preview li cerca sullo schermo (dove toccava «Apri» tocca il titolo della riga).

**E22 · abbastanza · look-2 · Pagina Widget**
- Dove: pagina Widget; il selettore anche in Licenze.
- Foto: `gallery.png`, `gallery-more.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/galleria-gerarchia-tasti.png`.
- Cosa non va: la linguetta scelta («Di myGlass») e «Nuovo widget» sono due capsule piene d'accento una sopra l'altra: due cose principali. «Crea il tuo» è una scheda con titolo, due righe, un tasto largo e due etichette. Le anteprime rientrano di 6 dp e non stanno su nessuna linea.
- Come: `widget/Gallery.kt`: le due linguette sono un selettore a segmenti (E3), neutro; lo stesso nella pagina Licenze. «Crea il tuo» è una riga sola alta 76 dp: titolo e dettaglio a sinistra, tasto principale «Nuovo» a destra; «Incolla» e «Apri un file» vanno in fondo alla pagina, tasti quieti. Le anteprime senza i 6 dp di margine: il primo vetro parte a 16 dp.

**E23 · abbastanza · look-2 · Editor dei widget**
- Dove: editor dei widget.
- Foto: `editor.png`, `editor-part.png`, `editor-ring.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/editor-etichette-a-scalini.png`.
- Cosa non va: le etichette vanno a capo su tre o quattro file, a scalini: segnaposto, peso, allineamento, «Aggiungi». Nella fila dei colori l'accento c'è due volte.
- Come: `widget/Editor.kt`: i segnaposto su una fila sola che scorre di lato, col bordo destro che sfuma (oltre il 130% di caratteri tornano a capo); peso e allineamento sono segmenti uguali (E3); «Aggiungi» è una griglia 3 × 3 di tessere uguali (segno sopra, nome sotto, `ink` 9%, raggio 16); nei colori l'accento una volta sola; le schede a 16 dp dal bordo (oggi 14). «Fatto» è il tasto principale. La misura a numeri la toglie `feature/resize`.

**E24 · abbastanza · look-2 · Domande e menu**
- Dove: la domanda prima di togliere qualcosa; il menu di un'icona o di un riquadro.
- Foto: `folder-menu.png`, `look-copy-asks.png`, `menu.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/pagine-controlli/sheets-bottom.png`.
- Cosa non va: la domanda è una scheda appoggiata in basso, e il dock le spunta sotto. Le domande dell'app hanno tre forme (qui, in «Tutto in un file», nell'editor). Nel menu le scorciatoie dell'app e le voci di myGlass sono una lista sola, con «Rimuovi» in mezzo.
- Come: `home/TileMenu.kt`: la domanda al centro (`Alignment.Center`, `widthIn(max = 320.dp)`, raggio 24), sopra il velo che c'è già (nero 34% nei temi scuri, 14% nei chiari). Una forma per tutte: titolo 16 SemiBold, una riga `Small`, poi a destra «Annulla» quieto e l'azione principale, a 10 dp. Menu: righe da 48 dp, un filetto tra le scorciatoie dell'app e le voci di myGlass, chi toglie qualcosa per ultimo; i segni col tratto di E18.

**E25 · abbastanza · look-2 · Home in modifica**
- Dove: Home in modifica.
- Foto: `edit.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/pagine-controlli/edit-bar.png`.
- Cosa non va: ogni riquadro ha un meno di 26 dp, una pillola di vetro con la sua ombra: su una Home piena sono venti bottoni. I tre tasti in fondo stanno a 6 dp dal dock, larghi ognuno a modo suo.
- Come: `home/HomeScreen.kt` e `home/GuestTile.kt`: il meno è un disco di 22 dp, `Pane.Pill.copy(radius = 11.dp, bevel = 2.dp, relief = 0f, cover = 0.8f, lift = 4.dp, drop = 1.dp)`, col segno di 12 dp; l'area che si tocca resta di 40 dp. La barra: «Widget» e «Aspetto» in una capsula sola di vetro con un filetto in mezzo, «Fine» principale a destra, tutti alti 40 dp, a 16 dp sopra il dock. Scartato «Fine» in alto a destra: lì c'è l'angolo del primo riquadro, col suo meno.

**E26 · abbastanza · look-2 · Cartelle**
- Dove: cartella chiusa, cartella grande, cartella aperta con poche app.
- Foto: `folder-themes-dark.png`, `folder-large.png`, `folder-open.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/icone-widget-sfondi/folder-minis-dark.png`.
- Cosa non va: nella cartella chiusa ogni mini di vetro ha la sua placchetta (`ink` 14% o 8%): nove quadratini in un quadrato. Nella cartella grande l'ultimo posto è un mucchietto che non si legge. Aperta con due app, il pannello è largo quanto lo schermo e mezzo vuoto.
- Come: `home/FolderIcon.kt`: placchette dei mini a 0 (solo i disegni); l'ombra come le icone (E10). Cartella grande: l'ultimo posto mostra quattro mini, 2 × 2 (`Minis` in `Unfold.kt`, coi suoi test). `home/OpenFolder.kt`: il pannello è largo quanto le sue colonne, due al minimo, al centro; dentro, le icone seguono E12. Rifare `folders` e `folders-seen`.

**E27 · abbastanza · look-2 · Tre linee a sinistra, spazi da 8 e da 20**
- Dove: tutte le pagine.
- Foto: `look-dark.png`, `editor.png`, `gallery.png`, `search.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/aspetto-bordi-sinistri.png`.
- Cosa non va: nelle pagine i bordi sinistri sono cinque o sei (14, 16, 22, 24, 28, 34 dp). Dentro una scheda tutto è a 12 dp da tutto, e non si capisce cosa va con cosa.
- Come: tre linee: 16 dp il bordo di ogni vetro; 24 dp quello che è scritto sullo sfondo (titolo, sezioni, titoli dei gruppi); 34 dp il testo dentro una scheda. `ui/Kit.kt` `Card`: `spacedBy(8.dp)`, e chi apre un gruppo nuovo aggiunge 12 (8 dentro un gruppo, 20 tra due). Pagine da ripassare una per una: Aspetto, editor (14 → 16), pagina Widget, risultati. Dopo look-1 in main: tocca `ui/Kit.kt`.

**E28 · abbastanza · look-1 · Accenti che si leggono: Chiaro, Alba, Duna**
- Dove: le scritte piccole nell'accento (l'etichetta dei widget, le spunte) e i tasti principali di tre temi chiari.
- Foto: `home-light.png`, `home-sunrise.png`, `home-dune.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/direttore/prova-widget.png` (Chiaro è disegnato con l'accento nuovo).
- Cosa non va: tre accenti si leggono poco come scritta piccola sul loro foglio: Chiaro `#1F7AE0` è a 3.6:1 su un foglio `#EAEBEC`, Alba `#C92F72` a 5.1:1, Duna `#A8431A` a 5.0:1 sulla sua tinta.
- Come: solo i file dei temi: `light.json` `accent` `#0F62C8` (4.9:1 sul foglio; il bianco sopra passa da 4.3 a 5.8:1), `sunrise.json` `#B32463` (6.3:1), `dune.json` `#9C3D17` (6.2:1 sulla tinta nuova). Il primo colore di `palette` segue l'accento. `system` non si tocca: i colori dati al telefono restano quelli.

**E29 · abbastanza · look-1 · Il testo sull'accento, per contrasto**
- Dove: tasti principali, e la scelta fatta di E3, con un accento scelto a mano.
- Foto: nessuna: è un conto.
- Cosa non va: il testo sull'accento si sceglie con una soglia (`luminance > 0.55` → scuro). Coi nove accenti dei temi è giusto, ma dieci dei colori che Aspetto offre come accento danno il bianco dove lo scuro si leggerebbe meglio: `#FF6F4A`, il secondo dei sei di Chiaro, 2.8:1 (lo scuro 6.5:1); in Alba `#F2752E` 2.9:1 e `#3FA66B` 3.1:1.
- Come: `ui/Theme.kt` `onAccent`: tra `#14181D` e il bianco, quello col rapporto di contrasto più alto. Un test con tutti i colori di tutte le tavolozze: mai sotto 4.4:1.

### Poco

**E30 · poco · look-2 · Nomi sotto le icone: un alone solo, più leggero nei temi chiari**
- Dove: nomi sotto le icone, titoli dei gruppi di risultati.
- Foto: `home-light.png`, `library.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/tipografia-spazio/halo-headings-labels.png`.
- Cosa non va: nei temi chiari i nomi scuri hanno intorno una nebbia bianca (55%, 7 px): sopra il blu e il corallo sembrano sporchi. L'alone è scritto due volte, in `AppIcon.kt` e in `Results.kt`.
- Come: un posto solo, in `ui/Theme.kt` (`Theme.halo`): sotto un testo chiaro nero 55% di 7 px, com'è; sotto un testo scuro bianco 30% di 4 px. Lo usano i nomi (`apps/AppIcon.kt`) e i titoli dei risultati (`search/Results.kt`).

**E31 · poco · look-2 · L'ombra di Chiaro sopra una foto**
- Dove: tema Chiaro sopra una foto scura.
- Foto: `read-light-after.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/materiale/prova-alone-chiaro.png`.
- Cosa non va: l'ombra di Chiaro è azzurra (`#3C5A80`): sopra una foto scura è più chiara del fondo, e intorno al foglio fa un alone.
- Come: in `Settings.readable`, quando il tema non è sul suo sfondo, l'ombra diventa `#000000` con lo stesso `shade`. Due righe e un test.

**E32 · poco · look-1 · La cima delle pagine**
- Dove: ogni pagina, sotto il titolo.
- Foto: `look-dark.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/crops/pagine-controlli/look-dark-ruler.png`.
- Cosa non va: sotto il titolo le schede spariscono in 18 dp di sfumatura e ripartono a 18 dp: il titolo ha poco respiro, e una scheda a metà ci si legge sotto.
- Come: `ui/Page.kt`: `fadeTop` da 18 a 32 dp; lo spazio sopra la prima scheda da 18 a 24 dp.

**E33 · poco · look-1 · Tre raggi**
- Dove: tutta l'app.
- Foto: nessuna.
- Cosa non va: i raggi sono undici: 34, 30, 28, 24, 23, 22, 18, 17, 16, 13, 12 dp.
- Come: tre: 30 dp i riquadri (widget, pannello della cartella, e le schede delle pagine: `Card` da 28 a 30); 24 dp quello che sta sopra per poco (menu, domande, gruppi di risultati, schede dei temi); capsula per tasti, etichette, campi, «Cerca». Dentro un riquadro il raggio è quello di fuori meno il margine (riga 18 dentro 24 con 6 dp; tessera 12 dentro la riga). Il raggio del dock è in E2.

**E34 · poco · look-2 · Misure: le righe lunghe**
- Dove: pagina Misure.
- Foto: `measured.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/phone-misure.jpg` (il telefono dell'utente).
- Cosa non va: una riga con un valore lungo spezza l'etichetta su due righe e storce la colonna.
- Come: `ui/MeasuresScreen.kt`: l'etichetta su una riga sola; un valore che non ci sta va sulla riga sotto, a sinistra, in `Small`. Cifre tutte della stessa larghezza (`tnum`).

**E35 · poco · coordinatore · L'ordine dei temi**
- Dove: la riga dei temi in Aspetto; le immagini del README.
- Foto: `look-dark.png`, `look-row-2.png`.
- Cosa non va: i primi tre sono Chiaro, Scuro, Monokai: il terzo è il più debole finché il suo sfondo non è rifatto (E5).
- Come: dopo E5 non serve cambiare niente. Se Monokai resta indietro: `ORDER` in `MyGlass.kt` diventa Scuro, Chiaro, Carta, Ambra, Laguna, Velluto, Duna, Alba, Monokai; ma costa la riscrittura dei tre cicli di `.github/preview.sh` (righe 194–209, 266, 319) e dei controlli `theme-*`, che cercano i primi tre sullo schermo. Negli screenshot di `docs/screenshots/` e del README: Scuro, Carta, Ambra.

**E36 · poco · resize · La cornice al posto della scheda coi numeri**
- Dove: la misura di un widget.
- Foto: `host-resize.png`. Prova: `/tmp/claude-0/s/152947695241/scratchpad/audit/sheets/guest-resize.png`.
- Cosa non va: la scheda con più e meno copre il dock, ed è un'altra scheda appoggiata in basso. Sparisce col compito `resize`.
- Come: la cornice: un filo di 1.5 dp nell'accento col raggio del riquadro; otto punti pieni di 10 dp nell'accento, con un bordo di 2 dp del colore del vetro; area di tocco 48 dp. Mentre si trascina, le celle sono punti `ink` al 20%. I punti sono dischi piatti: nessun vetro nuovo, nessuno shader. I bordi sono quelli di E2.

**E37 · poco · focus · Il velo e il riquadro del focus**
- Dove: la ricerca «in modalità focus».
- Foto: nessuna: è da fare.
- Cosa non va: niente ancora: sono i limiti per chi lo disegna.
- Come: il velo usa la copia sfocata dello sfondo che c'è già (`Backdrop.soft`), scurita: mai una sfocatura dal vivo mentre qualcosa si muove. Scuro quanto il velo delle domande (E24). Il campo è la capsula «Cerca» che si allarga (da 34 a 44 dp di altezza); i risultati in un riquadro solo di raggio 24, con le righe di E19 e i segni di E18. L'accento solo sul risultato che il tasto Vai apre? No: quello è la riga migliore, neutra.

### Dove i critici non erano d'accordo

1. **Titolo di sezione.** 22 sp sullo sfondo (caratteri) contro 13.5 sp a 34 dp (pagine). Scelto 22: sta sullo sfondo, dove un testo piccolo non si legge (Monokai, una foto), e la pagina vuole un gradino vero. Il ramo l'aveva portato a 34 dp: torna a 24, col titolo della pagina.
2. **La scelta fatta.** Neutra (pagine) contro piena d'accento (`look.md`, materiale, colore). Scelta neutra: con l'accento su ogni scelta il tasto da premere non si distingue più.
3. **Vetro sopra una foto.** Una scala di grigi (il ramo), un vetro fumé col testo chiaro (provato dal critico del materiale), scurire la foto (colore). Scelti due stati: tutto quello che sta in mezzo è grigio per costruzione; il fumé cambia l'identità del tema; la foto è dell'utente.
4. **Monokai.** Nastri sottili dietro i widget (colore) contro bande sotto il dock o colori spenti (icone). Scelti i nastri: provati, e i nomi tornano leggibili senza togliere i colori al tema.
5. **Il disco di Carta.** Mezzo disco dietro il dock (colore) contro un disco intero sopra (icone). Resta il mezzo, sotto un vetro più coperto: intero sembrerebbe un tasto.
6. **La placca delle icone vecchie.** Colore del tema (icone), grigio fisso o icone di vetro in Scuro (colore), riempire la forma (`look.md`). Scelto il colore del tema: è un file di dati, e non cambia le icone di nessuno.
7. **Icone sopra un vetro.** Ombra più leggera (materiale) contro niente vetro. Scelto niente vetro: è la regola che il ramo ha già per i tasti, e toglie lavoro alla scheda grafica.
8. **Altezze.** 44 / 36 / 48 (caratteri), 44 sullo sfondo e 40 in una scheda (pagine), 40 per tutto (il ramo). Resta 40: una regola sola, già fatta.
9. **«Segui il telefono»** dentro «Su tutto il telefono» (pagine). Resta fuori: cambia il senso della riga dei temi che ha sopra, e deve stare lì accanto.
10. **L'orologio.** Non toccarlo (icone) contro una data più piccola (caratteri). Resta la disposizione del ramo; cambia solo la misura dell'etichetta, uguale per tutti.
11. **Il bordo delle icone di vetro.** 3 dp (materiale) contro 4 (icone): sul ramo è già 3.7.

### Scartato, perché contro le regole di myGlass

- Scurire da soli la foto dell'utente (`glass/Lay.kt`, che è di un altro ramo): la foto è sua.
- Sfocature dal vivo per veli e domande: lavoro a ogni fotogramma. Si usa la copia sfocata che c'è già.
- Un'ombra di Compose su ogni etichetta scelta: altri livelli da disegnare; la scelta è un colore pieno.
- Riordinare i colori `system` di Scuro: cambia i colori del telefono a chi ha già l'app (`published-wallpaper`). Lo decide l'utente, dopo averlo visto.
- Un secondo carattere, o altri pesi: file con licenza loro. Resta Inter, coi pesi che ha.
- Qualunque cosa chieda uno shader in più: tutto quello che c'è qui sono numeri che lo shader ha già.

### In che ordine, e gli altri rami

1. **look-1, sul ramo, prima di unirlo**: E1, E4, E7, E8, E9, E15 (i numeri del tema), E16, E17, E28, E29, E32, E33. Sono codice e file di dati, senza immagini da ridisegnare. Poi le foto prima e dopo all'utente. Se la 0.4.0 esce dopo la prima ondata, dentro ci vogliono almeno E1, E4, E8 e E9: sono quello che l'utente vede subito.
2. **look-1, a seguire** (sfondi da ridisegnare con lo script): E5, E13, poi E14 un tema alla volta, col sole di Alba.
3. **look-2, nella seconda ondata**: E2 per primo (cambia le misure di tutto il resto) e E3 (cambia i comandi di tutte le pagine); poi E12, E10, E11, E18; poi le pagine E6, E19–E27; alla fine E30, E31, E34.
4. **Gli altri rami che cambiano quello che si vede** ricevono questo documento:
   - `feature/home-shape`: le sue schede in Aspetto usano più e meno da 40 dp, etichette `Small` Medium, segmenti per le scelte; il disegno della Home in piccolo è fatto di rettangoli `ink` dal 9 al 20%, senza accento. E2 viene dopo di lui e legge le sue misure.
   - `feature/pins`: l'icona di un sito è un'icona come le altre (`Shaped`, placca del tema, la stessa ombra); niente distintivo colorato.
   - `feature/resize`: E36. `feature/focus`: E37 e E19. `feature/search-apps`: le righe nuove sono quelle di E19, coi segni di E18.
   - `perf/memory`: niente da vedere; E12 gli toglie vetri da disegnare.

## 4. Tema per tema

| Tema | Tenere | Cambiare |
|---|---|---|
| **Scuro** (di partenza) | tinta `#3B4656`, copertura 0.30, filo 0.12, ombra 0.30, l'arancio | placca delle icone vecchie (E10); riga migliore della ricerca (E19); nastri da 9 a 5 o 6 (E14); sopra una foto chiara un foglio `#495564` (E1) |
| **Chiaro** | filo 0.10, rilievo 0.12, i colori dello sfondo | sfondo più scuro in alto e copertura 0.45 (E13); accento `#0F62C8` (E28); foglio sopra una foto scura (E1), con l'ombra nera (E31) |
| **Carta** | quasi tutto: è il più pulito. Vetro senza rilievo, filo 0.50, icone nere su bianco, il mezzo disco rosso | copertura da 0.62 a 0.80 (E17) |
| **Ambra** | tutto: vetro nero, filo 0.45, niente ombra. È già il bersaglio | niente; guardare il filo su uno schermo OLED |
| **Laguna** | tinta, accento, icone di vetro | onde da 11 a 5, ombra dello sfondo da 0.55 a 0.25, `rim` da 0.50 a 0.15 (E14). Sul telefono, se il bordo sa ancora di cuscino: `relief` da 0.30 a 0.20 e `split` da 0.12 a 0.05 |
| **Velluto** | il vetro smerigliato (`frost` 1.0, copertura 0.50), filo 0.15 | fori da 9 a 5, ombra dello sfondo da 0.50 a 0.25 (E14); placche bianche (E10) |
| **Duna** | l'ombra bruna, la sabbia | `vivid` 1.05, tinta `#FFF4E3`, copertura 0.34 (E16); creste da 7 a 4, ombra da 0.46 a 0.20 (E14); accento `#9C3D17` (E28) |
| **Alba** | i colori del cielo | `vivid` 1.10, copertura 0.22, `frost` 0.70, sole dal bordo morbido (E15); accento `#B32463` (E28) |
| **Monokai** | vetro, lime, icone di vetro coi colori della tavolozza | lo sfondo (E5); le schede da leggere (E4) |

**Da mostrare per primi**: Scuro, Chiaro, Carta. Poi Ambra, Laguna, Velluto, Duna, Alba. Monokai per ultimo finché il suo sfondo non è rifatto.

## 5. Da lasciare com'è, e da guardare sul telefono

### Da lasciare com'è

- La curva continua degli angoli (`corner`), per riquadri e icone.
- Ambra e Carta, a parte la copertura di Carta.
- La luce sul filo che segue il telefono: è la firma di myGlass.
- La riga dei temi: la scheda che spunta dal bordo, il contorno d'accento su quella in uso, il nome in grassetto.
- L'orologio grande com'è sul ramo: data sopra, cifre leggere.
- I comandi piatti del ramo: 40 e 44 dp, `ink` 9%, pomelli con l'ombra morbida.
- I nomi sotto le icone: 12 sp Medium, una riga.
- Il tasto che si stringe un poco sotto il dito.
- Il passaggio tra Home ed elenco delle app, e la pagina «Regola» dello sfondo.
- L'anello di 2 dp intorno al colore scelto: è il modello per ogni scelta di forma o colore.
- Il campo di ricerca a capsula sopra l'elenco, e la capsula «Cerca» sulla Home.
- Il vetro che la Home mette da sola dietro un widget di un'altra app.
- Inter, coi suoi due tagli.

### Da guardare sul telefono (l'emulatore non lo dice)

1. Il filo di 0.7 dp: si vede a un braccio di distanza? Trema quando il telefono si inclina, a 120 Hz?
2. Le ombre leggere su uno schermo OLED: fanno gradini nel nero? (Scuro 0.30, Velluto 0.34.)
3. E1 sullo sfondo vero dell'utente. Se dopo l'aggiornamento i riquadri restano grigi, il cursore Trasparenza è stato mosso: in Aspetto, scheda Vetro, «Come il tema».
4. Quante delle sue app hanno ancora un'icona vecchia o una placca bianca (E10), e come vengono le icone di vetro con le app vere (E11).
5. I widget mai fotografati: Anelli del tempo, Conto alla rovescia, Telefono, Torcia, Lancette, Mese.
6. Caratteri al 200% e inglese su ogni pagina toccata: il titolo di sezione a 44 sp, i segmenti con le parole lunghe («As the theme»), lo stato accanto a «Su tutto il telefono».
7. Le dita: tasti da 40 dp, il meno da 22 con 40 di tocco, i segmenti, la cornice della misura.
8. L'orologio del blocco schermo di Android 17 sopra Chiaro, Duna e Alba: lo disegna Android, e sul chiaro può perdersi.
9. Impostazioni rapide e Impostazioni per ogni tema: non devono cambiare (`system` non si tocca).
10. La pagina Misure prima e dopo: fotogrammi in ritardo, Home rifatte 0, shader 0, e i vetri disegnati, che con E12 devono scendere.
11. Laguna: il bordo (rilievo 0.30) e le frange di colore (`split` 0.12; Alba 0.10).
12. TalkBack: i segmenti dicono «selezionato»; una scelta non è più detta solo dal colore.
13. Gusto dell'utente: l'ordine dei colori che Scuro dà al telefono. Non si cambia senza chiederglielo.

---

## I verdetti dello scettico delle regole (non ancora applicati)

Niente da togliere per intero: 14 voci confermate, 23 da correggere. Nessuna voce chiede uno shader in più, una dipendenza per l'app o un permesso: `frost` e `vivid` sono uniform che `glass.agsl` ha già, `tnum` è in tutti i file dei caratteri, `skia-python` serve solo a chi ridisegna gli sfondi. Quasi tutti i numeri "di oggi" sono veri nel codice del ramo, righe comprese.

Sono false, o non reggono, queste cose:
- **E29**: "mai sotto 4.4:1" è impossibile, il minimo è 4.22:1.
- **E8**: il peso 500 sopra i 22 dp non esiste, esce Regular.
- **E25**: l'area di tocco di 40 dp del meno non c'è nel codice.
- **E12**: gli 806 vetri vengono da Chiaro, che ha le icone a colori, e non provano il vetro nel vetro.
- **E28**: i 6.3:1 di Alba sono contro il bianco; sul riquadro vero dell'orologio sono 4.1:1.
- **E1**: "chi ha mosso Trasparenza resta com'è" non è esatto.
- **E32**: la sfumatura di 32 dp mangia la prima scheda, che parte a 24.

Le contraddizioni:
- **E3 contro E6 e E23**: "un tasto principale per schermata" non convive con tre «Imposta» più «Fine», né con «Salva» più «Fatto».
- **E3 contro E20 e E23**: i segmenti uguali non contengono le scritte italiane, e i pesi sono cinque, non 2-4.
- **E33 contro E2, E23 e la tabella dei comandi**: i raggi non sono tre.
- **E14 contro E15**: `soft` è un numero solo oppure uno per foglio.
- **Contro `look.md`**: E7 va contro il punto 8 ("titoletti piccoli") ed E10 contro il punto 6 (niente piastrella); E22 cambia un testo che la Preview cerca sei volte. Solo E3 dichiara di cambiare il compito.

I rischi più grossi:
- **E1**: quasi ogni foto vera fa scattare il foglio al 92%, quindi sul telefono dell'utente i riquadri non sono più vetro; la regola per i temi scuri, letta com'è scritta, boccia Monokai e Laguna sul loro stesso sfondo.
- **E6**: chiudere «Su tutto il telefono» spegne `GlassWallpaper.choosing`, e ogni tema toccato cambierebbe i colori di tutto il telefono.
- **E2**: i numeri valgono a 411 dp; oltre circa 428 dp il tetto di 16 rompe il bordo unico.
- **E4**: `Pane.towards` va aggiornato, o il pannello della cartella scatta.

Con caratteri al 200% e TalkBack: le altezze fisse (44, 56, 76) devono essere minime, i bersagli 48 e non 40, la domanda al centro non tiene due tasti affiancati, e la cornice di E36 non si usa senza trascinare.

Non è una copia: tracciati, sfondi e regole sono nostri. Il widget Oggi è il più vicino a uno molto noto di un altro sistema; e dopo E1, E4 e E12 il documento non dice più che cosa resta di myGlass.

Non ho potuto ridisegnare gli sfondi (manca `skia-python`): i conti sui riquadri sono sugli sfondi di oggi del ramo, con una sfocatura approssimata. I miei conti sono in `/tmp/claude-0/s/152947695241/scratchpad/audit/scettico/` (`contrast.py`, `measure.py`, `segments.py`, `guard.py`, `accent_real.py`). Ho letto il ramo da `/tmp/claude-0/s/152947695241/scratchpad/review/clean-look` e non ho scritto niente in `/home/user/myGlass`.

- **E1** · correggi: I numeri di oggi sono veri: 0.86 in `tuned`, `LIGHT` 0.8 / `DARK` 0.2 / `MIDDLE` 0.5, il ciclo `for (step in 50 downTo 1)`, `look-wallpaper` 0.77 sul ramo e 0.74 su main (il controllo boccia solo sotto 0.64: con 0.92 passa). Attesi giusti: testo 14.9:1 su `#ECECEC`, 7.1:1 su `#495564`. Da cambiare: (1) la regola dello scuro, letta com'è scritta (non più di 0.12 sopra la tinta), boccia Monokai (+0.19) e Laguna (+0.15) sul loro stesso sfondo e rompe il test `a photo as dark and as bright as that wallpaper leaves the theme as it was drawn too`: va scritta con la stessa rampa di `least`, allo specchio. (2) In pratica quasi ogni foto vera fa scattare il foglio: Chiaro resta vetro solo se il decimo più scuro della foto è almeno 0.31-0.37, Scuro solo se il più chiaro è al massimo 0.50 circa. Va detto chiaro: sul telefono dell'utente i riquadri diventano fogli al 92%, non vetri. (3) 'Chi ha mosso Trasparenza resta com'è' non è esatto: 0.86 -> 0.92 sposta tutta la metà sinistra del cursore (Chiaro a 0.25: 0.58 -> 0.61; a 0: 0.86 -> 0.92). (4) In «Regola» lo scurimento fa passare da vetro a foglio di colpo: provarlo. (5) Sul foglio scuro l'accento di Scuro è a 3.6:1 (`#FF9A5C` su `#495564`): la regola garantisce all'accento solo 2.1:1, e E9 lo usa per la scritta più piccola.
- **E2** · correggi: A 411 dp i numeri sono veri: vetro del dock a 12, dei widget a 25, icone a 33.0; 14 e 30 dp; rientro 15.02; in basso 23.5. Ma sono numeri dell'emulatore: (1) il tetto di 16 dp rompe il bordo unico oltre circa 428 dp di larghezza (icona ferma a 66): a 448 dp le icone sono a 36.5 e i vetri a 34, e il dock 'a 19' sta a 17.5 dalle icone; a 360 dp il bordo è a 31 e lo spazio 26. Scrivere il dock come 'bordo dell'icona meno 14' e dire cosa succede oltre il tetto. (2) 'Raggio dell'icona + 14' non esiste per goccia ed esagono (`radius` nullo), e col default fa circa 32 dp: un quarto raggio accanto ai tre di E33. (3) Le icone del dock oggi sono `SpaceEvenly`: per stare sulle colonne vanno messe dal piano, e il dock ha da 1 a 4 app (`DOCK = 4`): dire dove stanno quando sono meno di quattro. (4) Il rientro in basso dipende dalla riga del nome, cioè dai caratteri: al 200% è 9 dp, non 23.5: '30 anche in verticale' vale al 100%. (5) Un widget di un'altra app tiene le sue celle ma perde 16 dp di larghezza e 16.5 di altezza: qualcuno scende sotto il minimo che dichiara (`Wants`): dire cosa si fa. (6) La formula dell'icona è `minOf(cellW*0.68, cellH*0.66, 66)`: manca `cellH`.
- **E3** · correggi: Veri: `Step` usa `Chip(…, main)`, righe 107 e 482, anello di 2 dp in `Swatches`. Da cambiare: (1) 'uno per schermata' non regge come scritto: Aspetto avrebbe fino a tre «Imposta» più «Fine» (E6), l'editor «Salva» più «Fatto». Regola: uno per scheda o domanda in vista; in `Step` è principale solo il primo passo non fatto; «Fatto» dell'editor è quieto. (2) I segmenti uguali non contengono le scritte: a 411 dp un terzo è 112 dp; «Colore in evidenza» ne chiede 137 già al 100%, «Come il tema» e 'Their colours' non entrano dal 115%, e su 360 dp (95 dp) nessuna entra al 100%. Il ritorno alle etichette si decide misurando la scritta più lunga, non col 130% dei caratteri. (3) `onAccent` è un valore solo dell'accento: per il testo sulla scelta `ink` 88% serve la funzione `on(colore)` di E29.
- **E4** · correggi: 0.66 è vero, e `frost` e `vivid` sono uniform che lo shader ha già: nessuno shader in più, conto una volta in `Cut`. Manca: `Pane.towards` in `home/OpenFolder.kt` costruisce il `Pane` campo per campo a ogni fotogramma: i due campi nuovi vanno portati anche lì, o il pannello della cartella li perde mentre si apre e scatta alla fine. E dire che cambiano anche menu, risultati e cartella aperta (tutti `readable()`), non solo le pagine.
- **E6** · correggi: (1) `Fold` non compone il contenuto da chiuso, e `WholePhoneCard` tiene il `DisposableEffect` di `GlassWallpaper.choosing` e le letture del telefono: vanno portati fuori dalla scheda, o a scheda chiusa ogni tema toccato cambia i colori di tutto il telefono. (2) Il conto delle cose da fare va in una regola pura in `system/Reach.kt` coi suoi test: colori 'in arrivo' o grigi non sono 'da fare', se no la scheda resta aperta per sempre. (3) «1 cosa da fare» / «2 cose da fare» sono `plurals` nelle due lingue (l'app li usa già: `R.plurals.folder_plain`); possono essere tre. (4) `Fold` oggi si apre solo col tocco (`rememberSaveable(title) { false }`): serve un modo per aprirla da sola senza chiuderla sotto il dito quando l'ultima cosa è fatta. (5) Fino a tre «Imposta» più «Fine»: vedi E3. (6) 'Oltre il 130%' va deciso misurando. `Fold` dice già a TalkBack aperta/chiusa (`expand`/`collapse`).
- **E7** · correggi: Veri: 17 sp, `soft` 0.66, 24 sp del conto, sezione a 34 dp sul ramo. Al 200% «Personalizza» è larga 244 dp e 'Make it yours' 259: stanno anche su 320 dp. Da scrivere: (1) contraddice il punto 8 di `.claude/compiti/look.md` ('titoletti piccoli') e non lo dice, come invece fa E3 col punto 2: è una scelta da far vedere a chi decide. (2) '12 dp in più sopra' è il `top = 12.dp` che `Section` ha già (16 + 12 = 28, come nella tabella degli spazi): scritto così sembra 40.
- **E8** · correggi: Veri: 14.3 dp, «100%» largo 79.4 in un foro di 86.0, 7.8 dp dopo. Il peso 500 a 27 sp non esiste: sopra i 22 dp il widget usa `DisplayFont`, che ha solo 100/300/400/600/700, e Compose dà Regular (la prova è disegnata così: `widgets_proof.py` mappa 500 su `display_regular.otf`). I 17 dp d'aria valgono con Regular (15.3 con 600). Scrivere `weight` 400; un file Display Medium sarebbe un file in più con licenza: da chiedere. L'editor non offre 500. Dopo E2: anello 7.1 dp, numero 24.7, aria 14.9. Sono dp fissi, non sp (vedi E9).
- **E9** · correggi: Veri i numeri di oggi: 15.2 e 17.85, la riga chiede 30.3 e scende a 17.8 a settembre; giusti 13.4, 92.8, 16.07. Ma: (1) non sono sp: il testo dei widget è in frazioni del riquadro (`px.toSp()`) e non segue i caratteri del telefono; l'etichetta scende da 15-18 a 13.4 dp fissi anche per chi ha il 200%, ed è nell'accento. (2) '16, sempre' vale a 411 dp: dopo E2, con `h` 0.095, 'September 2026' chiede 125 dp in una scatola di 123 e si restringe (15.3): tenere `h` 0.09 (14.8) anche dopo E2; su schermi più stretti si restringe comunque. (3) Oggi, col giorno in maiuscolo nell'accento sopra un numero grande e leggero, è il widget più vicino a uno molto noto di un altro sistema: è permesso (nessun asset), ma va guardato.
- **E10** · correggi: Veri: due fili 7.5% e 3%, ombra `shade × 0.8` / 7 dp / 4 dp, placca `#F2F4F7`. (1) Il punto 6 di `look.md` chiede che l'icona vecchia riempia la forma col fondo preso dai suoi colori, 'non su una piastrella': la placca del tema è una toppa su quello che il compito toglie, e mette nei temi un campo `plate` che dopo non servirebbe: decidere prima quale delle due. (2) Le cache sono due (`Apps`, e `Shaped` con chiave `app|look|side|shape`) più l'immagine dei mini delle cartelle: la placca va in tutte, e `IconArt.colour` oggi non riceve il tema. (3) L'ombra è disegnata dal vivo per ogni icona (`drawWithCache` + `BlurMaskFilter`): 10 dp invece di 7 mentre l'elenco scorre va misurato con la pagina Misure, o va messa nell'immagine preparata.
- **E12** · correggi: (1) `WidgetView` non compone `AppIcon`: disegna da sé le app e le parti «Vetro» con `painter.draw(… Pane.Icon / Pane.Pill …)`; dargli `LocalOnPane` non cambia niente: il cambio è in `drawPart`, e la parte «Vetro» dell'editor (un vetro nel vetro per definizione) va decisa. (2) `IconsNow` in Aspetto sta dentro una `Card` (`LocalOnPane` vero): diventerebbe piatta e non mostrerebbe più com'è la Home: lì serve l'eccezione. (3) Mancano i risultati della ricerca: `Results.kt` 275 mette `AppIcon` dentro il vetro del gruppo, che non dà `LocalOnPane`. (4) 'Nella forma scelta' deve essere `shape.onGlass` (goccia ed esagono lì sono tondi), se no sul dock ci sono esagoni piatti e sulla Home vetri tondi. (5) Gli 806 vetri sono del telefono con Chiaro, che ha le icone a colori: qui non provano niente (la Preview del ramo ne conta 18). Misurare prima e dopo con un tema a icone di vetro.
- **E14** · correggi: Veri i conti di oggi (9, 11, 7, 9 fogli; ombre 0.46, 0.55 con `rim` 0.50, 0.50). (1) `soft` qui è 'un numero', ma E15 lo vuole diverso per un disco solo: in `sheets.sksl` serve un posto per foglio (le quattro `float4` di una linea sono tutte piene). (2) `bands.sksl` ha `N = 9` fisso: con 5-6 nastri gli altri vanno messi fuori dal quadro. (3) La guardia deve usare la regola di `Theme.onWallpaper` (soglia 0.58) per sapere di che colore sono i nomi, e non conta l'alone. Provata sugli sfondi di oggi: passano tutti tranne Laguna (87.6%) e Monokai (31%), che si rifanno comunque. (4) Ogni sfondo rifatto cambia `drawnWith` in `CoverTest` e le foto del README. (5) 'Identici byte per byte' regge solo se con `soft` 0 l'espressione del taglio resta la stessa.
- **E19** · correggi: Veri: accento al 16%, `Do` 42, raggio 18 dentro 24. «Mostra altri» alta 44 dp è sotto i 48 di TalkBack, e le righe sopra non lasciano allargare il tocco: almeno 48. Le altezze sono minime, non fisse.
- **E20** · correggi: I due gruppi di tre come segmenti uguali non reggono: a 411 dp un segmento è 112 dp e «Colore in evidenza» ne chiede 137 già al 100%; «Come il tema» e 'Their colours' non entrano dal 115%; su 360 dp nessuna al 100%. O scritte più corte nelle due lingue, o segmenti solo dove la scritta più lunga entra (misurata, non 'oltre il 130%'). I testi nuovi («Stile», «Colore del disegno») in `values/` e `values-it/`: detto.
- **E22** · correggi: (1) Senza i 6 dp le anteprime si toccano: la `FlowRow` non ha spazio orizzontale e le celle sono larghe `(maxWidth − 1) / 4`: serve uno spazio tra due anteprime, non solo togliere il margine. (2) «Nuovo widget» non può diventare «Nuovo»: `preview-release.py` lo cerca sei volte e il punto 8 di `look.md` dice che i testi restano; in una riga da 343 dp ci sta. (3) 'Alta 76' è 'almeno 76'. (4) «Incolla» e «Apri un file» in fondo alla pagina cambiano dove si tocca: dirlo.
- **E23** · correggi: (1) I pesi sono cinque (100, 300, 400, 600, 700), E3 vuole segmenti per 2-4 scelte, e in cinque segmenti da 67 dp «Grassetto» (79), «Normale» (71) e «Leggero» (70) non entrano nemmeno al 100%: i pesi restano etichette, o una fila che scorre; l'allineamento a tre segmenti sì. (2) «Fatto» principale più «Salva» principale sono due tasti d'accento nella stessa schermata: «Fatto» quieto. (3) Tessere di raggio 16 contro la regola di E33 (30 − 18 = 12). (4) La griglia 3 × 3 vuole nove segni che non ci sono. I 14 dp di oggi e la riga 482 sono veri.
- **E24** · correggi: Veri: domanda in `Alignment.BottomCenter`, velo 34% / 14%; le righe del menu sono già da 48 (`TileMenu.kt` 216). Al 200% «Annulla» più «Sostituisci» chiedono 361 dp e ce ne sono 284: i due tasti vanno a capo o in colonna, e la scheda deve poter scorrere. La domanda al centro cambia dove si tocca (punto 8 di `look.md`): dirlo, e rifare i controlli che la cercano.
- **E25** · correggi: 'L'area che si tocca resta di 40 dp' non è vero: oggi il tocco è sul riquadro di 26 dp (`size(26.dp)`), che Compose allarga a 48 solo dove non c'è altro. Con un disco di 22 dp serve una scatola di tocco di 48 dp scritta, e la tabella deve dire 48, non 40. Il `Pane` nuovo non è uno shader in più, ma è un taglio diverso tra gli 8 in vista.
- **E26** · correggi: Placchette 14% / 8% vere (`FolderIcon.kt` 263). Il pannello di due colonne è largo circa 212 dp e il nome della cartella sta nel suo titolo (`OpenFolder.kt` 356, `Type.Head`, 18 dp per lato): un nome lungo, o i caratteri al 200%, non entrano: largo almeno quanto il nome, fino allo schermo. `Pane.towards` porta anche i campi di E4.
- **E28** · correggi: Chiaro: veri 3.6, 4.9 e 4.3 -> 5.8. Alba: 5.1 e 6.3 sono contro il bianco, non contro il riquadro di Alba: sul riquadro vero dell'orologio (lilla, circa `#D5CAF5` dopo E15) `#B32463` è a 4.1:1, e lì l'etichetta è la scritta più piccola. Serve un accento più scuro, circa `#A7215C` (4.5:1 su quel riquadro, bianco sopra a 7:1), o più copertura. Duna: 5.0 e 6.2 sono sulla tinta; sui riquadri veri 5.3: basta. Il conto va fatto sul riquadro, non sulla tinta.
- **E29** · correggi: La soglia 0.55 e i dieci colori sono veri (2.75, 2.85, 3.05). Ma 'mai sotto 4.4:1' non si può: il meglio tra bianco e `#14181D` ha un minimo di 4.22:1, e dopo E28 restano sotto 4.4 `#D8436B` (Chiaro, 4.26) e `#0E8C8A` (Duna, 4.36); in più Aspetto accetta un accento libero `#RRGGBB`. Soglia del test 4.2, o cambiare quei due colori. Farne una funzione `on(colore)`, che serve anche a E3.
- **E32** · correggi: 18 / 18 vero. Con la sfumatura a 32 e la prima scheda a 24, gli 8 dp in cima alla prima scheda sono sfumati anche da ferma (il bordo al 75%): la sfumatura non deve superare lo spazio sopra la prima scheda: 24 / 24 o 32 / 32.
- **E33** · correggi: L'elenco degli undici raggi è vero. Ma i tre non bastano: il campo in una scheda è 16 nella tabella dei comandi (e capsula qui), le tessere di E23 sono 16, il widget di una cella 20, il dock 'icona + 14' (circa 32, e non definito per goccia ed esagono). O la regola 'quello di fuori meno il margine' vale per tutti (12 dentro una scheda), o le eccezioni sono scritte.
- **E36** · correggi: (1) Senza più e meno, TalkBack, Voice Access e la tastiera non possono cambiare misura: una cornice da trascinare vuole azioni dette (più largo, più stretto, più alto, più basso) con i testi nelle due lingue. (2) Otto punti con 48 dp di tocco si sovrappongono sul lato di una cella sola (64 dp dopo E2): lì solo gli angoli. Dischi piatti: nessun vetro, nessuno shader, vero.
- **S:tocco** · correggi: 'Area di tocco mai sotto 40' va scritto 48: si disegna a 40 e si tocca a 48. Il cursore oggi è alto 36 dp (`Kit.kt` 279): è l'eccezione, e va detta o portata a 48.
- **S:tabelle** · correggi: Sviste: Carta ha un'ombra (`shade` 0.16), non è 'dove non c'è ombra'; `split` è 0 in Ambra, Carta e Velluto e 0.06 in Duna, non 0.05; nella misura dell'icona manca `cellH × 0.66`; 'cima: sfumatura 32, prima scheda a 24' ha il difetto di E32; i numeri della Home (33, 30, 19) sono dell'emulatore a 411 dp; nei widget 'sp' non sono sp e il 500 sopra i 22 dp è Regular.

Confermate senza riserve: E5, E11, E13, E15, E16, E17, E18, E21, E27, E30, E31, E34, E35, E37, S:materiale.

### Cosa manca al documento, secondo lui

- Bersagli: la regola è 48 dp di tocco, non 40. Il cursore è alto 36, «Mostra altri» 44, il meno 22-26: per ognuno dire come arriva a 48.
- Caratteri al 200%: ogni 'alta N dp' è un minimo. Le soglie 'oltre il 130%' vanno sostituite da una misura della scritta. Il testo dei widget di myGlass non segue i caratteri del telefono: dirlo, o deciderlo.
- L'accento come scritta piccola: `Cover.kt` gli garantisce 2.1:1 (`ACCENT`), ma le etichette dei widget lo usano a 13.4. Serve un minimo provato sul riquadro vero di ogni tema (in `BuiltInThemesTest`) e sul foglio di E1, dove Scuro è a 3.6:1.
- Che cosa resta di myGlass: dopo E1 (fogli al 92% sopra quasi ogni foto), E4 (schede al 78% senza colore dietro) e E12 il vetro c'è solo sulla Home col suo sfondo. Manca una riga sulla firma (il filo di luce che segue il telefono, gli sfondi a fogli, le forme delle icone) e una prova che sul foglio si veda ancora.
- Schermi diversi dall'emulatore: i numeri della Home (33, 30, 19), delle frazioni dei widget e dei segmenti valgono a 411 dp. Mancano 360 e 448 dp, e lo schermo largo dove vale il tetto di 16.
- Le voci che cambiano il testo di `.claude/compiti/look.md` vanno elencate per chi decide: E3 (punto 2, detto), E7 (punto 8, 'titoletti piccoli'), E10 (punto 6, niente piastrella), E6, E21, E22, E24 e E25 ('cambia l'aspetto, non dove si tocca'; 'i testi restano').
- Test e controlli da toccare, voce per voce: `drawnWith` in `CoverTest` per ogni sfondo rifatto (E5, E13, E14, E15); i sei punti in cui la Preview cerca «Nuovo widget»; i controlli che leggono la scheda «Su tutto il telefono» e la domanda in basso.
- Il conto dei tagli: 8 shader vuol dire 8 `Cut` diversi in vista. Ogni vetro di misura nuova (il meno, la capsula di «Widget» e «Aspetto», il campo che cresce di E37) va contato, e guardato in `measures`.
- E1 non dice che cosa vede chi ha il proprio sfondo scurito a metà (il salto da vetro a foglio mentre si muove lo scurimento in «Regola»), né che cosa succede ai temi fatti dagli utenti.
- E2 non dice dove stanno le icone del dock quando sono meno di quattro, né che cosa si fa con un widget di un'altra app che finisce sotto il minimo che dichiara.
- E6 non dice quali stati contano come 'da fare' (colori in arrivo, tavolozza grigia), né che il `DisposableEffect` di `GlassWallpaper.choosing` deve uscire dalla scheda.
- E12 non nomina la parte «Vetro» dei widget, l'anteprima `IconsNow` in Aspetto e i risultati della ricerca.
- E36 non dice come cambia misura chi usa TalkBack, Voice Access o la tastiera.
- L'ordine tra le voci: E5 prima di E1 (lo sfondo di oggi di Monokai è al limite della regola per i temi scuri), E28 prima del test di E29, E4 insieme a `Pane.towards`, E2 prima di ritoccare le frazioni di E8 e E9 e prima del raggio del dock in E33.
- Per ridisegnare gli sfondi serve `skia-python`, che nella sessione cloud non c'è: dirlo a chi prende E5, E13 e E14. E la prova di E5 è fatta con lo script di main, non del ramo.
