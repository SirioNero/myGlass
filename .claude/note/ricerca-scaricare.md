# La ricerca: le app da scaricare, le loro icone, i negozi

- Le app da scaricare sono in `assets/fdroid.tsv` (tutte quelle di F-Droid, 5140 il 23 dicembre 2026, 251 KB
  nell'APK), fatto da `tools/fdroid/make_list.py` con l'indice di F-Droid. **Si rifà prima di ogni versione**: si
  lancia a mano il workflow **F-Droid list**, si guarda sul ramo `ci/fdroid-list` cosa è cambiato, e si copia da lì in
  `app/src/main/assets/` (`git fetch origin ci/fdroid-list && git show FETCH_HEAD:fdroid.tsv > …`). Se manca o è
  rovinato non ci sono app da scaricare, o ce ne sono meno, e il resto si trova come sempre. Da sé parte solo su `main`,
  quando cambiano lo script o il workflow: le corse sono una alla volta, e un'unione di `main` in un altro ramo fermava
  quella di un altro.
  L'ordine dell'elenco è quanto un'app è conosciuta, per quello che l'indice lascia capire (`known`: gli anni, una
  pagina per i traduttori, un sito…; i download lì non ci sono). La ricerca parte da quel posto, e chi è trovato peggio
  scende (`down` in `Listed.kt`): un'app che conoscono tutti passa davanti a una parola nel nome di un'altra.
  Non si cercano per un conto né per un giorno scritto, «oggi», «domani», «lunedì» (`Search.slow`, `impegni.md`): chi li
  scrive non cerca un'app, e «domani» trovava «Domain Blocker».
- Le icone delle app da scaricare (0.7) sono nell'APK, `assets/fdroid-icons.pack`, per le prime `ICONS` = 3500 app
  dell'elenco: scaricate durante la ricerca, F-Droid vedrebbe quasi tutte le ricerche (scelta dell'utente). Il 23
  dicembre 2026: 3191 icone, 6,81 MB; tutte le 5140 app sarebbero 4724 icone e 10,08 MB (oltre 8 MB si chiede
  all'utente, e `IconPackTest` si ferma). Con loro l'APK di release pesa 12,00 MB (la 0.6.0 ne pesava 5,12). Le fa il workflow **F-Droid list** con `fdroid.tsv`, e si copiano con lui
  (`git show FETCH_HEAD:fdroid-icons.pack > app/src/main/assets/fdroid-icons.pack`, e `F-Droid-icons.tsv` in `licenses/`):
  WebP 112 px con trasparenza, qualità 80; in cima un indice di testo (`F-Droid icons\t<giorno>\t112`, poi
  `pacchetto\tbyte\tlicenza` per immagine e una riga vuota), poi le immagini in fila. Nell'APK non è compresso
  (`noCompress`): `search/PackedIcons.kt` legge ogni immagine dov'è (`Os.pread`), e l'indice la prima volta che serve.
  `licenses/F-Droid-icons.tsv` dice di ognuna pacchetto, licenza dell'app, sorgente e da dove viene; le app con
  NonFreeAssets (i loro disegni non hanno la licenza dell'app) ci sono come escluse, e tengono la lettera come quelle
  senza icona nell'indice (45 e 264 delle prime 3500). La pagina Licenze lo dice in una riga, coi marchi. Le immagini le
  fa Pillow 13.0.0, solo nel workflow: in un venv, fissato con gli hash in `tools/fdroid/requirements.txt`, mai
  nell'app. Lanciato a mano con `icons` (un numero di app), il workflow misura e non pubblica: in fondo al log, ogni 250
  app, quante icone e quanti MB.
  Il segno della riga è `search/DownloadMark.kt`: l'icona, o la prima lettera nella forma delle icone sul fondo `hint`,
  che tiene anche sulla riga evidenziata; l'icona arriva sopra la lettera in `Motion.STAND` e niente si sposta; piatta
  anche coi temi di vetro; TalkBack legge la lettera e non l'icona. `search/DownloadIcons.kt` prende le immagini da
  `IconPictures` (qui `PackedIcons`) solo per le righe in vista, lontano dal main thread, le legge piccole (`sampleOf`,
  mai oltre 4096 px) e le disegna con `IconArt.colour` grandi quanto si disegnano; le ultime 40 restano, e vanno via con
  l'elenco un minuto dopo la ricerca.
- Un negozio ha una riga solo se porta davvero a qualcosa (`Stores.kt`, dai loro sorgenti): il nuovo F-Droid apre la
  ricerca vuota, e le parole vanno negli appunti; Aurora Store apre solo la pagina di un'app; quello di GrapheneOS,
  Obtainium e Accrescent niente. Nell'emulatore non ce n'è nessuno.
