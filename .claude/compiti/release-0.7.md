# Verso la 0.7.0 (piano del 26 dicembre 2026, sera)

## Cosa ha chiesto l'utente

Il 26 dicembre, dopo la 0.6.0. Sono le sue parole, con i refusi corretti:

1. «Spazio privato attualmente non è visibile, deve esserlo.»
2. «Voglio un menu delle app stile quello dell'iPhone, per organizzare (per chi vuole, interruttore su myGlass), aspetto che
   deve essere il più simile possibile.»
3. «Quando ricerco una cosa, se ha una sua copertina/icona deve mostrarla: avviene coi contatti, non con le app da cercare
   negli store.»
4. «Quando cerco il nome di una stanza deve mostrarmi, in modo figo, una mini plancia. Tipo cerco cucina (ma qualsiasi
   stanza): Luci (barra che mostra lo stato) con barra luci e possibilità di regolare la luminosità con lo slide, dentro
   questa barra un tasto di spegnimento e accensione. Sotto delle icone fighe su cos'altro c'è nella stanza (musica, con
   regolazione musica stile come luci, lampadine nel dettaglio, ecc.).»
5. «Se scrivo un nome utente che c'è anche su HA e che su HA ha la sua posizione, mi dice dov'è, e nella stessa barra la
   freccia (tipo di Vela Maps, ma in generale della mappa dell'utente) che se cliccata dà le indicazioni per raggiungerla.
   Sotto i vari contatti, sempre in modo figo e futuristico.»
6. Un bug: «Ho provato a mettere un vetro sul widget del calendario Fossify, ma dà del giallo che non so da dove viene. La
   versione precedente non lo dava.»

Dopo, la stessa sera:

7. «Oltre a quell'indirizzo btc, se voglio offrire un liquore a Binks aggiungi questa fattura riutilizzabile di lightning. Sia
   in myGlass, sia in Plancia, MyCar e Xonos. Ugualizza su tutti quella parte: nelle varie lingue, Offri un liquore a Binks per
   supportare il progetto.» Poi: «ti ho detto di aggiornare le descrizioni con i dettagli della fattura lightning, non di
   partire con Xonos», e «voglio che ci concentriamo su myGlass e su cosa serve per poterlo portare al livello che voglio».
8. «Se cerco qualcosa e la corrispondenza potrebbe stare nel browser, sì, mostra dove cerca con... Ma anche deve darmi i primi
   risultati, con tanto di icone o immagini se ci sono, non sembrare tutto spento.»
9. Sul giallo: «Il giallo è sparito, non so... lavora sul resto, e tienilo lì come segnalazione da sistemare se ti capita nei
   futuri test.»
10. Sulle 5 cose del direttore artistico (in fondo a `design-0.7.md`): «Procedi con la 1 e la 5, il resto poi, continua! Quando
    possiamo rilasciare la prossima?»

## Compiti

| # | Compito | Ramo | Chi | Quando |
|---|---|---|---|---|
| 6 | il giallo sul vetro | `fix/guest-glass-yellow` | sviluppo «vetro» | fatto: nei difetti noti (2f5c8449); niente 0.6.1. Da aggiungere alle app vere della Preview (`apps`): il widget di Fossify Calendar col vetro dal menu, in un tema chiaro e in uno scuro |
| 7 | Binks: Bitcoin e Lightning | myGlass `feature/binks`; README di myCar e Xonos su `claude/brave-tesla-taavr9`; Plancia sul ramo della porta | sviluppo «Binks» | subito; myGlass con la 0.7.0, i README con un link all'utente, Plancia con la porta |
| 8 | i primi risultati del web, e l'icona del browser | `feature/web-results` | sviluppo «web» | l'utente ha detto sì il 26 dicembre; disegno, punto 6 |
| — | i file salvati della 0.6.0 per i test | `chore/saved-0.6.0` | sviluppo «vetro» | fatto (8b73b2db) |
| 1 | spazio privato | `feature/private-space` | sviluppo «profili» | subito |
| 2 | l'elenco delle app a raccolte | `feature/app-library` | sviluppo «profili» | dopo l'1 e col disegno |
| 4, 5 | la porta di Plancia, seconda versione | Plancia `claude/brave-tesla-taavr9`, myGlass `feature/house-rooms` | sviluppo «casa» | subito |
| 4, 5 | stanza e persona nella ricerca, i contatti | `feature/house-rooms` | sviluppo «casa» | dopo la porta e col disegno |
| 3 | le icone delle app da scaricare | `feature/store-icons` | sviluppo «vetro» | l'utente ha detto sì il 26 dicembre; disegno, punto 5 |
| 2-6 | il disegno | — | estetica | fatto: `design-0.7.md` |
| 5 cose, 1 | le icone vecchie su un fondo del loro colore | `feature/icon-plates` | sviluppo «icone» | subito; disegno in `design-1-5.md` |
| 5 cose, 5 | l'app tenuta premuta: icona sollevata, sfondo sfocato | `feature/lifted-menu` | sviluppo «menu» | subito; disegno in `design-1-5.md` |

Le stesse cartelle non hanno due agenti insieme:
- «vetro» lavora in `glass/` e `guest/`;
- «profili» in `apps/`, nell'elenco delle app e nel manifest;
- «casa» in `search/House*`, `Pact`, `Things`, `Press`, `Trust`, `Waits` e in `docs/SOURCES.md`, poi (fase 2) in `lamp` e
  `onLamp` del tema;
- «web» in `search/Web*`; «vetro» in `tools/fdroid/` e nelle icone delle app da scaricare.

`Results.kt` e `Found.kt` li tocca uno alla volta, chi lo chiede al coordinatore. `.github/preview-release.py`, i testi e
`CLAUDE.md` li toccano tutti: ognuno scrive vicino al suo gruppo o al suo argomento, senza riformattare il resto.

## Cose già decise

- **Spazio privato**: il permesso `ACCESS_HIDDEN_PROFILES` l'ha chiesto l'utente, chiedendo lo spazio privato. Android lo dà
  solo alla Home scelta, senza domande. Quando è chiuso non se ne vede niente, se non la riga per aprirlo, e niente se Android
  dice di nasconderlo. Niente dello spazio privato va su disco, nelle copie o nel log.
- **Casa**: restano le regole della 0.6.0. Una porta, un cancello, un garage, una serratura, un allarme, un sensore o una cosa
  sconosciuta non hanno mai un tasto né una barra: nella mini plancia si vede com'è, e basta. Prese, clima, scene, script e
  pulsanti vogliono due tocchi. Si comanda una cosa alla volta, e un tocco o una barra valgono solo se li muove una mano.
- **Luminosità e volume**: la barra manda il valore quando il dito si alza, non a ogni passo. Uno scorrimento in verticale
  muove l'elenco e non la barra. Una barra arrivata o cambiata da meno di mezzo secondo non prende il dito.
- **Persone**: Plancia dice dove è una persona (a casa o fuori, la zona, da quando, la posizione) solo se lì è acceso un
  interruttore nuovo, spento finché la persona non lo accende. Spento, di una persona passa solo il nome, e myGlass scrive
  «Plancia non dice dove si trova», senza freccia (scelta del coordinatore del 26 dicembre, la più stretta). myGlass non scrive posizioni su disco né nel log: le tiene in memoria come il resto dell'elenco (al più dieci
  minuti). La freccia apre la mappa del telefono. Non è un comando di casa: è un'app che si apre. Plancia nella sua copia su
  disco (`cacheDir`, per rispondere entro un secondo senza rete) tiene di una persona solo se è a casa o fuori: la zona e da
  quando (`since`) stanno solo in memoria, latitudine e longitudine mai (deciso dal coordinatore il 26 dicembre: la scelta
  più stretta, detta all'utente).
- **Icone delle app da scaricare**: dentro l'APK, ognuna con la licenza della sua app. Il 26 dicembre gli è stato chiesto in
  chiaro: «Posso mettere dentro myGlass le icone delle app da scaricare da F-Droid? Sono i disegni di quelle app, ognuno con la
  sua licenza, e myGlass diventerebbe più pesante di qualche MB.» Ha risposto «Sì, procedi». Quelle delle app più conosciute,
  entro circa 8 MB: le prime 3500 app, 3191 icone, 6,8 MB (myGlass da 5 a circa 12 MB). Il 26 dicembre ha chiesto se non si
  potessero scaricare durante la ricerca; gli è stato detto che F-Droid vedrebbe allora quali app cerca, e ha risposto «Si
  ma allora f droid vedrebbe tutte le ricerche praticamente»: restano nell'APK, come il suo primo sì, e non ha obiettato.
- **Raccolte**: somiglianza di stile, disegni e nomi nostri. Il nome della funzione di Apple non va nell'app.
- **Binks**: la stessa parte in ogni app e in ogni README: «Offri un liquore a Binks» in ogni lingua, poi Bitcoin e Lightning.
  L'offerta Lightning (BOLT12, 392 caratteri) si copia sempre da un file, mai a mano, e alla fine si confronta byte per byte.
  myCar e Xonos per ora cambiano solo il README, senza versioni nuove; nelle loro app arriva con le prossime versioni.
- **Risultati del web**: il 26 dicembre gli è stato chiesto in chiaro (il primo «procedi» valeva in tutti e due i sensi):
  «Posso dare a myGlass il permesso di usare internet solo per mostrarti i primi risultati del web, quando tocchi "Mostra
  risultati dal web"? Quello che hai scritto andrebbe a DuckDuckGo e a Wikipedia.» Ha risposto «Sì, procedi». Quindi
  `INTERNET` solo per quella riga, in un punto solo del codice, e solo dopo il tocco; la fonte è accesa di partenza, perché la
  riga da sola non manda niente. F-Droid potrebbe segnare myGlass con NonFreeNet per DuckDuckGo: è stato detto all'utente.
- **Disegno** (`design-0.7.md`): le tre domande del direttore artistico le ha decise il coordinatore, e l'utente lo sa: le
  luci accese sono oro (`lamp`); le icone delle app da scaricare stanno entro circa 8 MB; lo spazio privato che Android nasconde
  si apre scrivendo «spazio privato» nella ricerca, come in Launcher3.
- **Versioni** (proposta all'utente il 26 dicembre, sera, perché chiede quando esce la prossima; se preferisce tutto insieme
  lo dice):
  - 0.6.1: non c'è, il giallo è sparito.
  - 0.7.0, appena pronti e provati: spazio privato, risultati del web e icona del browser, icone delle app da scaricare, Binks
    in myGlass, le icone vecchie su un fondo del loro colore, l'app tenuta premuta.
  - Le raccolte nella 0.7.0 se sono pronte e provate quando lo sono gli altri sei (l'utente, la sera del 26: «se le raccolte
    stile iphone ci stanno nella 0.7, li mettiamo li»); se no nella 0.8.0. Non dipendono da Plancia, e stanno dietro un
    interruttore spento.
  - **Cambiato la sera del 26** (l'utente: «se ha passato le prove mettila nella 0.7»): stanza, persona e contatti
    (`feature/house-rooms`) vanno nella 0.7.0 se passano tutte le prove, e con loro esce Plancia (porta v2 e Binks, ramo
    `claude/brave-tesla-taavr9` a 913b74c). L'utente pubblica prima Plancia, poi myGlass. Quello che segue era il piano di prima:
  - 0.8.0: stanza, persona e contatti, con Plancia ≥ 0.1.39 (porta v2 e Binks in Plancia). Con una Plancia più vecchia la
    ricerca resta com'è.
  - Il ramo `release/v0.7.0` si taglia da `main` quando i sei della 0.7.0 sono uniti; il lavoro della 0.8.0 intanto va avanti
    nei suoi rami e si unisce in `main` dopo il taglio.
