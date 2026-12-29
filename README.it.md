<p align="right"><a href="README.md">English</a> · <b>Italiano</b></p>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/banner-dark.svg">
  <img src="docs/readme/banner-light.svg" width="100%" alt="Un campo di ricerca di vetro e sopra, a ventaglio, quello che trova: app, persone, impegni, musica, una luce di casa, chat, file, impostazioni e il web">
</picture>

<h1 align="center"><img src="docs/readme/icon.svg" alt="" width="44" height="44" align="top"> myGlass</h1>

<p align="center">
  <b>Una ricerca sola per le tue app, le persone, gli&nbsp;impegni e la casa.</b><br>
  Una Home di vetro per GrapheneOS.
</p>

<p align="center">Software libero (AGPL-3.0)&nbsp;· niente root, niente ADB&nbsp;· niente pubblicità, tracciamento o Google Play Services&nbsp;· la rete solo per i risultati del web che chiedi&nbsp;· Android 13 o successivo</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/SirioNero/myGlass"><b>Aggiungi&nbsp;a&nbsp;Obtainium</b></a>&nbsp;&nbsp;·&nbsp;
  <a href="https://github.com/SirioNero/myGlass/releases/latest"><b>Scarica&nbsp;l'APK</b></a>&nbsp;&nbsp;·&nbsp;
  <a href="#cosa-esce-dal-telefono">Cosa&nbsp;esce&nbsp;dal&nbsp;telefono</a>&nbsp;&nbsp;·&nbsp;
  <a href="#offri-un-liquore-a-binks">Offri&nbsp;un&nbsp;liquore&nbsp;a&nbsp;Binks</a>
</p>

## Una ricerca sola

<p align="center">
  <picture><source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/search-it-still.webp"><img src="docs/screenshots/search-it.webp" width="400" alt="Sei ricerche una dopo l'altra: cal trova due app, un contatto e due file; cucina porta quella stanza di casa; domani porta un compleanno che dura tutto il giorno, poi gli impegni di domani con le loro ore; pontile trova due messaggi; 3,5 km in miglia dà 2,1748 mi; cuffie trova la pagina Bluetooth"></picture>
</p>

<p align="center"><i>Sei ricerche, come arrivano sul telefono. Nomi e dati sono inventati.</i></p>

Tira giù la Home, o tocca **Cerca**, e scrivi. Un campo solo trova le app e le azioni dentro le app, le tue chat per
nome, le impostazioni di Android, conti e misure, i contatti con quello che puoi farci, gli impegni, i file, le canzoni,
gli SMS e le notifiche, le cose di casa, le app da scaricare e, con un tocco, il web. App, conti e impostazioni arrivano
con la lettera stessa; il resto subito dopo. E quello che scrivi può diventare un impegno nel calendario, o una nota in
un elenco di casa.

| Scrivi | Hai |
|---|---|
| `cal` | Calendario tra le app, un contatto il cui nome comincia così coi tasti per scrivere e chiamare, i file che si chiamano così |
| `cucina` | Quella stanza del tuo Home Assistant, con Plancia: le luci, la musica, tutto quello che c'è |
| `domani` | Gli impegni di domani: quello che dura tutto il giorno in una riga, poi il primo con l'ora, il posto e una freccia per la strada |
| `dentista` | Il prossimo impegno con quel nome; una riga apre quelli passati, e se non ce n'è da fare c'è l'ultimo, segnato *Passato* |
| `dentista martedì alle 15` | Un impegno nuovo, già riempito: un tocco lo apre nel tuo calendario, e lo salvi lì |
| `comprare il latte` | Una nota, per un elenco del tuo Home Assistant o per la tua app di note |
| `pontile` | Gli SMS e le notifiche che lo dicono |
| `3,5 km in miglia` | 3,5 km = 2,1748 mi |
| `15% di 80` | 12 |
| `cuffie` | La pagina Bluetooth delle impostazioni di Android |
| il titolo di una canzone | La canzone tra i tuoi file, e una riga per ogni app di musica che accendi: Spotify si apre sui suoi risultati, altre rispondono qui, nella ricerca. Con myCar, anche una riga per ogni suo servizio: un tocco passa le parole a myCar, che le cerca nella pagina web di quel servizio |
| un'app che non hai | App da scaricare, dall'elenco di F-Droid che myGlass ha dentro di sé |
| qualunque cosa, poi un tocco | I primi risultati di Wikipedia: *Mostra risultati dal web* |

Se chiudi la ricerca per sbaglio la ritrovi com'era, per il tempo che scegli. Sotto le app che usi di più ci sono le tue
ultime ricerche.

Contatti, impegni, file e messaggi restano fuori finché non li accendi, ognuno col suo permesso. Quello che scrivi
resta su questo telefono, e alla tastiera si chiede di non impararlo: le ricerche che ti hanno portato a qualcosa
restano tra le *Ultime ricerche*, fuori dai backup, per una settimana o per il tempo che scegli, anche niente. Esce da
myGlass solo quando apri un risultato in un'altra app, con un tocco o con Vai sulla tastiera; quando tocchi *Cerca “…”
in* un'app di musica o di video; quando tocchi la riga di un impegno nuovo o di una nota, che lo passa al calendario,
all'app di note o alla casa; o quando tocchi *Mostra risultati dal web*, che lo manda a Wikipedia. Cercare app da
scaricare non chiede niente a F-Droid.

## Dillo, o scrivilo

<p align="center">
  <picture><source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/voice-it-still.webp"><img src="docs/screenshots/voice-it.webp" width="400" alt="La ricerca con un microfono nel campo. Un tocco, e il campo dice Ti ascolto; poi nel campo ci sono le parole Attiva un timer di 10 minuti, e una scheda dice Nuovo timer, 10 minuti, Avvialo con Orologio"></picture>
</p>

<p align="center"><i>Parli, e le parole compaiono nel campo. Niente parte finché non tocchi la scheda.</i></p>

La ricerca capisce anche quattro frasi, scritte o dette come parli. Una luce si accende o si spegne solo con un tocco
sul suo tasto, un timer o una sveglia partono solo con un tocco sulla loro scheda: mai con Vai.

| Dici o scrivi | Hai |
|---|---|
| `dov'è Ginevra` | Dove si trova, se vive nella tua casa: la zona, da quando, una freccia per la strada |
| `accendi la luce in cucina` | Quella luce, con *Accendi* nel colore in evidenza |
| `attiva un timer di 10 minuti` | Una scheda: un tocco lo avvia con la tua app dell'orologio |
| `svegliami alle 7` | Una scheda: un tocco la mette con la tua app dell'orologio, per le prossime 7:00 |

La voce all'inizio è spenta: la accendi in cima alla pagina Ricerca, e solo allora Android chiede il microfono. Poi
tocchi il microfono nel campo e dici una frase: le sue parole si scrivono come se le scrivessi tu. Serve un'app che
scrive quello che dici, scelta nelle impostazioni di Android, perché myGlass non ne ha una sua: il suono va solo a
quell'app, una frase alla volta, e a myGlass arrivano solo le parole. Se l'app che ascolta non risponde a myGlass, o
le manca la lingua, la ricerca lo dice, e nella pagina Ricerca *Apri* porta dove sistemarlo.

## La casa, dalla ricerca

Con [Plancia](https://github.com/SirioNero/Plancia) sul telefono, accesa la casa nelle due app, la ricerca conosce il tuo
Home Assistant.

<p align="center">
  <img src="docs/screenshots/house-it.webp" width="400" alt="La parola cucina porta la stanza: una barra per le luci, una per la musica che suona, una tessera per ogni cosa, e la lampada dell'isola, tenuta premuta, con una barra sua al 20%"><br>
  <img src="docs/screenshots/people-it.webp" width="400" alt="dove si trova Ginevra la porta dalla casa: in palestra da 2 ore, con una freccia per la strada">
</p>

<p align="center"><i>La cucina, con una luce che si abbassa; e dove si trova Ginevra. La casa è inventata.</i></p>

- **Scrivi il nome di una cosa**, una luce, una tapparella o un sensore: arriva e dice com'è adesso, con un tasto per
  quello che si comanda da lì.
- **Scrivi il nome di una stanza** e la stanza arriva: una barra per le luci, che un tocco accende o spegne e un dito di
  lato fa più forti o più deboli; una barra per la musica, col volume e la pausa; una tessera per tutto il resto.
- **Tieni premuta una luce che si può abbassare**, e ha una barra tutta sua.
- **Scrivi il nome di chi ci vive**, o chiedi “dov'è Ginevra”: in casa o fuori, da quando, in che zona, e una freccia
  che apre la tua mappa, se lo permetti in Plancia.
- **Certe cose un tasto non ce l'hanno mai**: porte, cancelli, garage, serrature e allarmi. Prese, clima, scene, script e
  pulsanti vogliono un secondo tocco, e solo se li permetti in Plancia.
- **Scrivi una nota e tocca un elenco**: la spesa, le cose da fare, un elenco qualunque del tuo Home Assistant che
  permetti in Plancia. *Annulla* la toglie.
- **Solo allora Plancia riceve quello che scrivi**, col tuo tocco su quell'elenco. myGlass non conosce né l'indirizzo né
  il token di casa: con Home Assistant parla Plancia. In myGlass le cose di casa restano in memoria, al più dieci minuti
  dopo l'ultima ricerca; su disco solo l'id e il nome dell'elenco che scegli per le note, fuori dai backup. E la casa
  non chiede permessi ad Android.

Stanze e persone vogliono Plancia 0.1.46 o successiva; le note, la 0.1.65 o successiva.

## L'aspetto

<p align="center">
  <img src="docs/screenshots/home-light-it.webp" width="400" alt="La Home nel tema Chiaro: la data, un orologio grande, la batteria e oggi, le app e il dock">
  <img src="docs/screenshots/home-dark-it.webp" width="400" alt="La stessa Home nel tema Scuro">
</p>

<p align="center"><i>La stessa Home in Chiaro e in Scuro.</i></p>

- **Nove temi**: Chiaro, Scuro, Monokai, Ambra, Duna, Laguna, Carta, Alba e Velluto. Trasparenza, sfocatura, rilievo,
  colore in evidenza e forma delle icone si cambiano, e ogni scelta la vedi mentre la fai. Dietro puoi mettere una tua foto.
- **Il vetro dove serve**: una lastra sottile che sfoca quello che ha sotto e prende la luce quando giri il telefono.
  Arriva da sola dietro ai widget che lo sfondo non lascerebbe leggere; tieni premuto un widget per metterla o toglierla.
- **Widget**: undici già pronti, tra cui *Agenda* e *In riproduzione*, un editor per farne di tuoi, e accanto i widget
  delle tue app. Tienine premuto uno e tocca *Ridimensiona*: quello che ha intorno gli fa posto.
- **Una Home su misura**: da 3 a 6 colonne, da 4 a 8 righe, da 3 a 6 posti nel dock, cartelle, un pallino o un numero
  sulle icone delle app con notifiche.
- **Tutto il telefono**: blocco schermo, impostazioni rapide, Impostazioni e app con colori dinamici seguono il tema.

<details>
<summary>Gli altri sette temi</summary>
<br>
<p align="center">
  <img src="docs/screenshots/themes-it.webp" width="100%" alt="La Home nei temi Monokai, Ambra, Duna, Laguna, Carta, Alba e Velluto"><br>
  <sub>Monokai · Ambra · Duna · Laguna · Carta · Alba · Velluto</sub>
</p>
</details>

## Inoltre

- **Tutte le tue app** in un elenco solo o in raccolte. Lo spazio privato di Android (da Android 15) è in fondo: si apre
  col suo blocco, e finché è chiuso niente dice cosa c'è dentro.
- **"Aggiungi a schermata Home"**, in un browser o in un'altra app, arriva a myGlass: un sito, un contatto, un widget.
  E le azioni di un'app si portano sulla Home.
- **Tutto in un file**: la Home, i tuoi widget, i temi, le foto e le scelte, da conservare o da portare su un altro telefono.

## Installazione

Serve Android 13 o successivo. [Obtainium](https://github.com/ImranR98/Obtainium) la installa da qui e la tiene
aggiornata.

1. Con Obtainium sul telefono, tocca **[Aggiungi myGlass a Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/SirioNero/myGlass)**
   (passa dal sito di Obtainium), oppure incolla questo indirizzo in *Aggiungi app*:

   ```
   https://github.com/SirioNero/myGlass
   ```

2. Aggiungila e installala da Obtainium.
3. Apri myGlass, scegli un tema e tocca **Usa myGlass come Home**. Poi tocca di nuovo myGlass tra le tue app, e in
   **Aspetto > Su tutto il telefono** impostala anche come sfondo (scegli *Home e blocco schermo*). Per modificare la
   Home tieni premuto un punto vuoto.

Se dopo un aggiornamento Android ti chiede quale Home usare, scegli myGlass e *Sempre*.

Senza Obtainium, scarica `myGlass.apk` dalle [Release](https://github.com/SirioNero/myGlass/releases): le versioni
nuove dovrai cercarle tu.

## Cosa esce dal telefono

myGlass usa la rete per una cosa sola: quando tocchi “Mostra risultati dal web”, manda quello che hai scritto a
Wikipedia e mostra i suoi primi risultati. *Cerca sul web* passa le parole al browser, che cerca col suo motore di
ricerca o con quello che scrivi nelle impostazioni della ricerca: myGlass non ne ha uno suo. Allo stesso modo un tocco
su *Cerca “…” in* un'app di musica, di video o un negozio di app passa le parole a quell'app, che può mandarle ai
suoi servizi; a un negozio che non le prende le lascia copiate, da incollare lì. Con myCar, un tocco su *Cerca “…” in*
un suo servizio passa le parole a myCar, che le cerca nella pagina web di quel servizio. Con Plancia, i comandi per la
casa e le note che scrivi nei suoi elenchi vanno a Plancia, che li manda al tuo Home Assistant; il resto di quello che
scrivi resta qui. Un impegno nuovo passa all'app calendario, e una nota all'app di note, quando tocchi la loro riga.
Un timer o una sveglia passa all'app dell'orologio, solo quanto o a che ora, quando tocchi la sua scheda. La freccia
di una persona o di un impegno passa quel luogo all'app delle mappe. Con la voce accesa, il suono va solo all'app che
ascolta, scelta nelle impostazioni di Android, che scrive le parole nella ricerca: myGlass non tiene niente del suono,
e quello che ne fa quell'app lo decide lei. Whisper, una di queste app, scrive nel log di Android la frase che ha
sentito: lo fa da sé, fuori da myGlass. Nient'altro esce dal telefono.

Sei permessi restano spenti finché non accendi tu quello che li vuole:

- *Accesso a tutti i file*: per trovare i file dal nome, e le canzoni anche dall'artista.
- *Contatti*.
- *Calendario*: solo per leggere i tuoi impegni, nella ricerca e nel widget *Agenda*. Un impegno nuovo lo salvi tu,
  nella tua app calendario.
- *SMS*, che Android chiama "inviare e visualizzare": myGlass li legge e basta, e solo mentre cerchi.
- *Accesso alle notifiche*: per i messaggi che ci sono dentro, che myGlass legge e basta, e solo mentre cerchi; per i
  pallini sulle icone, e lì le conta soltanto; per il widget *In riproduzione*, che non ne legge nessuna.
- *Microfono*: solo con *Voce* accesa, perché l'app che ascolta ti senta per la ricerca.

Senza, tutto il resto funziona uguale. Le cose di casa ad Android non chiedono niente: le permetti in Plancia. Uno in
più, *accedi ai profili nascosti*, Android lo dà senza chiedere, e solo alla Home del telefono: serve a mostrare lo
spazio privato. Altri tre arrivano con l'app e non chiedono niente: quello per chiedere di disinstallare un'app, per
*Disinstalla* nel menu di un'app, dove Android chiede ogni volta; quello per impostare una sveglia, per la scheda di
un timer o di una sveglia, che all'app dell'orologio dà solo i numeri; e, su GrapheneOS, *Sensori*, per *Luce che ti
segue* in Aspetto: senza, la luce sul vetro resta ferma.

## Cosa Android non permette

Senza root nessuna app può cambiare la *forma* di impostazioni rapide, notifiche, Impostazioni e altre app: lì
myGlass porta i colori e lo sfondo, non il vetro. Android applica i colori nuovi alla prossima volta che spegni lo
schermo, e il passaggio tra modalità chiara e scura lo puoi fare solo tu.

## A che punto è

Una delle prime versioni: ognuna si prova su telefoni virtuali con Android 15 e 17, poi si usa su un telefono vero con
GrapheneOS. Fatto con l'aiuto di Claude.

## Fallo tuo

[Creare un tema](docs/THEMES.md) · [Creare un widget](docs/WIDGETS.md): sono file di dati, non serve scrivere codice.
[Cosa c'è nel file con tutto](docs/BACKUP.md). Le guide sono in inglese.

## Offri un liquore a Binks

<p align="center">
  <img src="docs/pour-binks-a-sake.svg" alt="Offri un liquore a Binks: un codice QR per Bitcoin e uno per Lightning" width="820">
</p>

myGlass è un'app gratuita, senza pubblicità e senza tracciamento. Offri un liquore a Binks per sostenere il progetto.

**Bitcoin**: manda quanto vuoi a questo indirizzo dal tuo portafoglio Bitcoin.

```
bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx
```

**Lightning**: manda quanto vuoi a questa offerta da un portafoglio Lightning che legge le offerte BOLT12. La stessa
offerta vale ogni volta.

```
lno1pgqppmsrse80qf0aara4slvcjxrvu6j2rp5ftmjy4yntlsmsutpkvkt6878s8qcdajhkvvql4u7uzy3kprze6scetxlelt6zsez7cvr9gu8r5hv8qgp5lxfp2qmwy5p2373s6v2uk3qhf37j7jswy4attxwv4guvjpwwlygqx0zjdyg56psvp2dp85030cva49xwpu2kzy42jv4qemts386yhdfe8673xfvhmv20c9pqq96lxfjht0gmjwrsx6lesqazfguy0w8d4py64upykyrhc9tp950tqlhmvej3xqcnet5pqqedmqpphys3at8e8tsj4sm6p0ejgm0q6h3sn8ha7gl6vqhxcp6e2n2ehz3qq2afrj9kmuych7gdjwkr4uvq
```

Nell'app è in fondo ad Aspetto, sotto Altro: *Offri un liquore a Binks*, con un tasto che apre il tuo portafoglio.

## Licenza

Copyright (C) 2026 SirioNero. myGlass è software libero con licenza [AGPL-3.0](LICENSE). Il carattere Inter è
sotto la [SIL Open Font License 1.1](licenses/Inter-OFL.txt). L'elenco delle app da scaricare viene
dall'[indice di F-Droid](licenses/F-Droid-list.txt), anche lui sotto AGPL-3.0. Le icone delle prime di quelle app sono
loro, ognuna con la licenza della sua app: vedi [F-Droid-icons.tsv](licenses/F-Droid-icons.tsv).
