# La pagina del progetto per la 0.5.0 — README e foto

Prima si legge `comune.md`. Ramo `docs/readme-0.5`, da dove dice il coordinatore quando fa partire il compito (la testa da cui
nasce la 0.5.0, non `main` se è ancora indietro). Solo `README.md` e `docs/screenshots/`: niente codice.

## Perché

Le foto di oggi sono della 0.3.0: riquadri di vetro spesso dovunque, col bordo in rilievo. L'utente ha chiesto il contrario («I
vetri servono per mettere in rilievo qualcosa, dove serve.. no che ogni riquadro deve avere un vetro»), e la 0.5.0 è così. Chi
arriva alla pagina deve vedere la myGlass che installa.

## Le foto

Vengono dalle corse intere del ramo della versione, quelle che il coordinatore indica: debug (`home-*`, `editor`, `gallery-more`,
`turned-light-dark`, `system-lock-lagoon`) e release (`resize-left-held`, `search-themes-light`). Mai da una corsa più vecchia dell'ultimo cambiamento che si vede.
Ognuna si apre e si guarda prima di metterla: niente schermate a metà strada, niente tastiera che copre, niente finestre di
Android sopra, l'ora 09:41 dove c'è.

| File | Cosa deve far vedere |
| --- | --- |
| `home-light.webp`, `home-dark.webp`, `home-monokai.webp` | la Home dei primi tre temi |
| `themes.webp` | gli altri sei temi in fila (Ambra, Duna, Laguna, Carta, Alba, Velluto), fatta come quella di adesso |
| `photo.webp` | una foto dietro a un tema |
| `lock-screen.webp`, **nuova** | il blocco schermo di Android con lo sfondo di un tema e l'ora nel suo colore |
| `search.webp` | la ricerca con app, contatti, file e app da scaricare insieme (solo nomi finti: quelli che mette la Preview) |
| `editor.webp` | l'editor di un widget com'è adesso, senza i numeri della misura |
| `widgets.webp`, **nuova** | alcuni dei widget pronti, nella pagina Widget |
| `resize.webp`, **nuova** | un widget tirato con un dito, con la cornice e i suoi punti |

La disposizione è del direttore artistico (25 dicembre): i primi tre temi; gli altri sei coi nomi sotto; il telefono di tutti i
giorni (foto, ricerca, blocco schermo); i widget (pronti, editor, tirato). `look` e `quick-settings`, che c'erano prima, sono
uscite. Le fa tutte `readme-photos.py`, qui accanto, da una corsa intera del debug e una della release: in cima dice come.

Stesso formato di quelle che ci sono (webp, 720 × 1600; `themes.webp` 2140 × 756), leggere come loro (da 45 a 75 KB; `themes`
quanto adesso). I testi alternativi in inglese dicono quello che si vede davvero.

Se nessuna foto della Preview fa vedere bene una di queste cose lo si dice, e resta il posto vuoto: non se ne fa una finta.

## Il testo

In inglese e in italiano, le due parti uguali. Frasi corte, per chi non è un tecnico; niente parole grosse («rivoluzionario»,
«stupendo»). Cambia solo quello che la 0.5.0 ha cambiato:

- la prima riga («clean lines, relief, transparency» / «linee pulite, rilievi, trasparenze»): il vetro è sottile e sta dove serve;
- «Vetro vero»: piega e sfoca quello che ha sotto e prende la luce da come si tiene il telefono, sì, ma non è la cornice di ogni
  cosa: arriva dove senza non si leggerebbe, e si mette o si toglie da ogni widget;
- «I tuoi widget» e «Anche i widget delle tue app»: la misura si cambia sulla Home tirando un angolo o un lato, e quello che c'è
  intorno fa posto da solo;
- dove si dice cosa si può cambiare di un tema, «rilievo» resta (c'è ancora il cursore);
- «A che punto è» / «Status»: solo se qualcosa non è più vero.

Quello che c'è in `docs/releases/v0.5.0.md` e il README non si contraddicono. Niente nomi o marchi di altri telefoni, niente
dati personali, niente promesse su cose che non ci sono ancora (la ricerca dentro le altre app, i messaggi, i pallini).

## Alla fine

Ramo spinto, Build non serve (solo testo e immagini). Nel resoconto: per ogni foto da quale corsa e da quale file viene, quanto
pesa, e cosa non si è potuto far vedere.
