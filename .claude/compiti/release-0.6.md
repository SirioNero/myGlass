# L'ultimo tratto della 0.6.0: da `main` finito al link da toccare

Prima si legge `comune.md`. Si comincia quando il coordinatore dice che in `main` c'è tutto quello che entra nella 0.6.0: di sicuro la
ricerca a tutto schermo, le conversazioni e la musica (`feature/search-sources`), la Home di sera (`feature/dark-veil`) e le cose piccole
(`feature/small-things`); se sono pronti anche il viaggio di «Cerca», Casa e i messaggi. Quello che non è pronto aspetta la 0.7.0: una
versione non si ferma per un pezzo solo.

## 1. Quello che manca al codice (ramo `chore/before-0.6.0`, da `main`)

- **L'elenco delle app di F-Droid** si rifà prima di ogni versione: il workflow **F-Droid list** a mano, poi si guarda sul ramo
  `ci/fdroid-list` cosa è cambiato (quante app, le prime cinquanta, quante righe sono uscite: se ne mancano più di cento c'è qualcosa
  che non va) e si copia in `app/src/main/assets/`. I test della ricerca restano verdi, e `SearchSpeedTest` con loro.
- **Il gruppo `browser` della Preview** entra in `main`: i commit sono in `try/browser-0.5` (e `try/real-browser`). I conflitti sono in
  `preview-release.py`, `preview.yml` e `CLAUDE.md`, tutti sull'elenco `BY_NAME` dei gruppi che partono solo se chiamati, dove ci sono
  già quelli delle app vere (`apps…`). `as_given` si aspetta il disegno di un sito al 72% su una placca chiara: ora una tessera di un
  colore solo riempie la forma, e si corregge il controllo, non l'app.
- **Una caduta di myGlass nel debug è rossa**: oggi quel gruppo della Preview finisce in verde, e lo dice solo `crash.txt` (visto in
  51875041495). In `preview.sh`, dove si scrive `crash.txt`: se c'è qualcosa di myGlass il gruppo esce con un errore che dice cosa.
- **La foto di `widget-bare`** ha lo stesso nome di quella che lo script fa alla fine di ogni controllo, che le va sopra: basta darle un altro
  nome (`picture("widget-bare")` in `preview-release.py`; è il solo controllo con questo difetto). E `twice`, lì accanto, può accorgersene da
  sé: una foto col nome di un controllo ferma la corsa prima che cominci.
- **`among` e il parametro `seen` di `gather`** (`search/Groups.kt`): col viaggio di «Cerca» la ricerca non si apre più dietro la pagina
  delle sue opzioni con qualcosa di scritto, e nessuno li raggiunge più. Se in `main` ci sono sia il viaggio sia Casa si tolgono, coi loro
  test, dopo aver controllato che sia ancora vero.
- **`CLAUDE.md`**: riletto da cima a fondo una volta, con gli occhi di chi arriva adesso. Quello che non è più vero se ne va; due frasi
  che dicono la stessa cosa diventano una; i tempi dei gruppi sono quelli delle ultime corse.

## 2. Quello che legge l'utente

- **`docs/releases/v0.6.0.md`**, in italiano e in inglese: al massimo sei punti in grassetto, i primi due sono quelli che si notano
  subito; poi «Cose piccole» in una frase; in fondo che la Home resta al suo posto, e i permessi com'è vero (se ci sono i messaggi: «due
  permessi nuovi, spenti finché non li accendi tu», con le parole che si leggono sullo schermo). Ogni promessa si controlla sulle foto
  di quella versione. Se la 0.5.0 non è mai uscita, le sue novità vengono qui: prima quelle che si vedono di più.
- **Casa** ha una voce sua, nelle novità e nel `README.md`, solo se la versione di Plancia che le risponde è già uscita: senza quella in
  myGlass non se ne vede niente, e chi legge la cercherebbe. Se no se ne parla nella versione dopo. Lo stesso per ogni cosa che dipende da
  un'altra app.
- **`README.md`**, nelle due lingue: tornano le righe della ricerca nuova (f62af8e8 in `feature/focus-next`, e i commit che toccano
  `README.md` nella storia delle fonti: le frasi su chat e canzoni sono in `d351a378:README.md`), con quello che c'è in più: conversazioni,
  musica, «Annulla». Niente su cose che non ci sono.
  La tabella delle foto si rifà tutta con `readme-photos.py` dalle corse intere del codice finale; `home-dark` e `photo` sono quelle che
  cambiano di più. Quella della ricerca deve far vedere app, una conversazione, una canzone e un contatto, tutti coi nomi finti della
  Preview: se non c'è una foto così si prende dal gruppo `sources-seen`.

## 3. Le prove, sul commit da cui nasce la versione

- La release intera con Android 15 e, su un gemello, con Android 17 (`inputs[api]=37.0`); il debug intero; `browser` e `apps apps-menus
  apps-widgets apps-sizes apps-offers` con tutti e due. `crash.txt` vuoto in ognuna.
- `published` e `published-photo` partono dalla versione pubblicata in quel momento: si legge da quale. Se la 0.5.0 è uscita da poco,
  anche una corsa di quei due gruppi partendo dalla 0.4.0 (chi salta una versione): si fa su un ramo di prova che scarica quel tag.
- Le misure accanto a quelle della 0.5.0, prese dalle stesse righe: fotogrammi e ricomposizioni (`measures`, `folder-moves`,
  `resize-moves`, `edit-panes`, `shape-panes`, `focus-still`), memoria (`memory.txt`), quanto pesa l'APK. Quello che è peggiorato di più
  di un decimo ha una ragione, o si corregge.

## 4. Chi rilegge

- **Un revisore** sul diff intero dall'ultima versione pubblicata (`git diff v0.5.0..`): non un ramo alla volta, che è già stato fatto,
  ma quello che nessuno ha visto insieme. Chi aggiorna: le impostazioni scritte dalla 0.3.0, 0.4.0 e 0.5.0 si rileggono intere, e così
  le loro copie. Permessi, componenti, `<queries>` accanto a `apk_guard.txt`. Niente nomi, parole cercate, etichette di app nel log.
  Niente chiavi, password, dati personali in file, cronologia e immagini. Un errore che toglie qualcosa dalla Home ferma la versione.
- **Il direttore artistico** su tutte le schermate, accanto alle stesse della 0.5.0: cosa è peggiorato, e cosa stona adesso che i pezzi
  stanno insieme. Con Chiaro sopra una foto scura per prime, poi la sera.
- Chi corregge fa solo quello che vale il rischio a questo punto: il resto va in `estetica.md` o nei difetti noti.

## 5. Il ramo della versione

Lo fa il coordinatore, o `rilascio` se glielo chiede: `release/v0.6.0` dal commit provato, con dentro solo `versionName = "0.6.0"`; Build
verde; il workflow **Release** a mano su quel ramo (prova della firma: versionCode 600, certificato `e477a479…cc31`, permessi come nella
lista); poi `start published published-photo` su quel ramo con Android 15 e 17. All'utente il link
`https://github.com/SirioNero/myGlass/releases/new?tag=v0.6.0&target=release%2Fv0.6.0&title=myGlass%200.6.0`.
