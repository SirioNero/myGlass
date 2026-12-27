# La ricerca: gli SMS e i messaggi nelle notifiche

- Quello che le persone scrivono lo si trova in due posti, spenti finché qualcuno non li accende: gli SMS
  (`TextMessages.kt`, `READ_SMS`; le regole in `Messages.kt`, pura, con test) e "Tra le notifiche" (`Noticed.kt` e
  `notices/`), i messaggi di ogni app finché la loro notifica è lì. **Di quello che c'è scritto, e di chi l'ha scritto,
  niente va nel log, su disco, in una copia o a un'altra app**: nel log c'è quanto ci ha messo a leggere gli SMS, e di che
  tipo era un errore. Né al servizio di Android che riceve i testi sullo schermo delle app (Content Capture: sui Pixel lo usa
  Android System Intelligence, GrapheneOS non ce l'ha). Compose gli dà ogni parola che disegna: a ogni avvio mette da sé su
  sì `importantForContentCapture` della sua vista, non chiede a nessuna vista se è importante, e salta solo i campi password,
  non quello che è `sensitiveContent` (letto nei sorgenti di Compose 1.11.2): una vista messa a no non basterebbe. Per questo
  `MainActivity.onCreate` lo spegne per tutta la finestra di myGlass (`setContentCaptureEnabled(false)`, dove Android dice di
  chiamarlo): Compose fa ancora il suo lavoro, e Android lo butta. Letto, non visto: l'emulatore quel servizio non ce l'ha.
  - Si leggono dalla terza lettera (`inMessages`), mai all'avvio né aprendo la ricerca: gli ultimi 10.000 SMS, di mille
    segni al più, e i messaggi di 50 notifiche. Se ne vanno un minuto dopo la ricerca, e subito quando il posto si spegne o
    Android lo nega: dall'heap di Java, che è quello che guarda `messages-gone`. Le parole che Android ha già impaginato per
    disegnarle (la cache di minikin, nella memoria nativa) possono restare finché altre non prendono il loro posto, e lì non
    guarda nessuno. Una loro riga è contenuto sensibile (`MessageRow.kt`): da Android 15 chi condivide lo schermo non la fa
    vedere.
  - Così anche le loro righe, che Compose da solo terrebbe. Lo stato di un elenco ha tutto quello che l'elenco ha mostrato
    per ultimo: quello dei risultati è loro, e non della Home. E dove la Home non si ridisegna, con un'altra app davanti o lo
    schermo spento, quello che stava attorno alle righe le ha ancora com'erano: un minuto dopo la si disegna una volta, dove
    nessuno la vede (`drawUnseen` in `Searching.kt`). Visto nell'heap di myGlass, nell'emulatore.
  - Un messaggio arrivato con un codice, per entrare o per pagare, si trova tre ore dopo (`Codes.kt`, pura, con test:
    `waits`, `hasCode`). Android 17 fa così da sé con gli SMS, per chi non è fidato, e una Home non lo è: il provider li
    lascia fuori finché non sono passate tre ore (`getOtpWhereFilter` in `ProviderUtil.java` di TelephonyProvider, letto
    nel sorgente di GrapheneOS; in Android 15 e 16 fino a QPR1 non c'è). Sotto la 17 lo fa myGlass: salta gli SMS in arrivo
    da meno di tre ore con quello che può essere un codice. Una notifica con un codice, dalla 15, Android la dà nascosta a
    chi non è fidato, ma intera alla Home predefinita, a cui il suo ruolo dà `receive_sensitive_notifications`: lì una riga
    con un codice aspetta tre ore su ogni versione. Un codice qui sono da 4 a 8 cifre, anche a gruppi divisi da uno spazio
    o un trattino, senza altre cifre accanto, o una parola di 5-8 lettere e cifre con almeno una cifra: più largo di
    Android, di cui non si è letto come riconosce un codice (è in ExtServices), così aspettano anche un anno, un numero di
    telefono, «COVID19». Meglio uno in più che uno in meno. Il tempo si legge quando si cerca, come nel resto della
    ricerca: un messaggio torna da sé. Uno con un'ora più avanti di adesso, da un orologio spostato, aspetta anche lui.
    Non visto nell'emulatore: i messaggi della Preview non hanno cifre, apposta.
  - Ogni parola scritta deve cominciarne una del messaggio o di chi l'ha mandato, senza errori perdonati; le parolette non
    contano; un numero da sei cifre in su vale anche se è un pezzo di quello di chi scrive. La riga dice chi (il nome in
    rubrica, se i contatti sono accesi, o il numero coi suoi spazi), il punto del testo in cui c'è la parola (`pieceOf`), e
    quando. Le righe sono due, se si è trovato anche altro (`few`). Chi non è in rubrica ha il volto di un contatto senza
    foto (`TintedInitials`): il segno, o le iniziali del nome di chi scrive senza numero, su un colore suo, che viene dal
    numero com'è per `numberKey` (`Writer.key`), uguale comunque lo scriva un messaggio. Come il numero, non va nel log.
  - Il tasto Vai apre una conversazione solo se quello che è scritto sta tutto nel nome o nel numero di chi c'è: non una
    trovata per una parola del testo, né una riga delle notifiche di cui Android non conosce la conversazione (`byGo`).
  - Lo stesso messaggio, come SMS e come notifica, ha una riga sola, tra gli SMS (`isAlso`: stesse parole, stesso mittente,
    entro dieci minuti). Una notifica trovata solo per il nome non ha una riga se la sua conversazione ne ha già una.
  - Chi ascolta le notifiche (`notices/Listener.kt`) sta nel processo della Home: se cade, cade lei, e Android la rifà con
    la stessa notifica ancora lì. Sul main passa soltanto l'oggetto, com'è; lo legge `Notices`, su una corsia sua, ognuno
    dentro un suo riparo (`readEach`: un'altra app può averci messo una classe che solo lei ha). Di una notifica tiene la
    chiave, l'app col profilo, l'ora e se è un messaggio (`Note`, al più 200): quello che dice, e di che conversazione è, lo
    si chiede ad Android di nuovo, per chiave, mentre qualcuno cerca. L'id di una conversazione può dire chi scrive
    (quello di WhatsApp il numero, dice una revisione: non verificato qui), e così il pezzo della chiave che sceglie l'app,
    il tag: la chiave resta solo finché "Tra le notifiche" è accesa e Android le porta. Un riassunto di gruppo non è un
    messaggio (`isMessage`).
  - È collegato finché qualcuno lo vuole (`Use`: la ricerca, "Tra le notifiche", e i pallini sulle icone). Spenti tutti e due
    gli si dice di smettere (`requestUnbind`), e riacceso uno di tornare: la concessione in Android resta. Nessuno lo vuole solo
    quando l'hanno detto tutti e due: la ricerca quando ha letto `search.json`, i pallini appena `Notices` c'è, dalle
    impostazioni, che sono lette all'avvio. Prima non si fa niente (`Kept`, pura, con test).
  - Ognuno tiene solo quello che vuole, e finché lo vuole. I pallini contano (`Tally` in `notices/Tally.kt`, pura, con
    `DotsCountTest`): per app col profilo e per id di scorciatoia, e di ogni notifica tengono solo un'impronta della chiave
    (`Prints`: SHA-256 con un sale nuovo a ogni avvio, 8 byte), così come dell'id di una scorciatoia; mai un testo. Coi soli
    pallini accesi in memoria non c'è nessuna chiave intera (il test lo cerca in tutto quello che `Kept` tiene). Non contano un
    riassunto di gruppo, una notifica senza titolo né testo (si guarda solo se ci sono), una in corso (né il launcher di serie né
    noi: e l'ascoltatore non le riceve), una che Android dice senza pallino (`Ranking.canShowBadge`, dove Android mette anche i
    suoi pallini spenti per tutto il telefono, quelli dell'app o del canale, e Non disturbare). Una conta quanto dice
    (`Notification.number`), almeno 1, e la somma si ferma a 999. Quando Android cambia quelle impostazioni non porta di nuovo le
    notifiche: lo dice in `onNotificationRankingUpdate`, e lì si rilegge solo `canShowBadge` di ognuna (`Notices.ranked`).
    Si conta nello stesso riparo, sulla stessa corsia: chi disegna i pallini legge i conti sul main (`apps/Dotted.kt`).
  - Le notifiche arrivano quando vuole Android: di solito un attimo dopo che il processo è partito, a volte più tardi. Una
    ricerca, e Vai con lei, le aspetta al più due secondi da quando sono state chieste (`COMING`); poi risponde senza. Ma
    «non ci sono ancora» non è «non c'è niente»: `Kept.messagesHere` e `Notices.messages` dicono `null`, e allora quella
    ricerca le guarda un'altra volta, da sola, quando ci sono (`onceThere` e `gather` in `Groups.kt`, puri;
    `SearchAgainTest` li prova con `Kept`). Solo loro, e una volta sola: quello che ci trova va sotto a tutto, o al suo posto
    se le righe sono coperte, e Vai apre quello che apriva prima (`Answers.waited`). Le altre fonti non si rileggono, i
    risultati del web già chiesti restano dove sono. Non si richiedono per ogni notifica che arriva, né se c'erano senza
    quella parola.
  - Quando Android smette di portarle, invece, si rifà tutta la ricerca (`Notices.lost`): le loro righe devono andarsene. Può
    ricominciare subito dopo: dieci secondi dopo un arresto forzato a volte stacca chi le ascolta e ne collega un altro (nel
    log un secondo `binding`; nell'emulatore una volta su due con Android 15, una su sette con la 17), e allora le righe
    tornano da sole, in fondo o al loro posto.
    Se ha tolto l'accesso la fonte è spenta finché `Sources.look` non guarda di nuovo: lo fa a ogni ritorno sullo schermo,
    anche dalla pagina di Android dove lo si ridà, e quando le notifiche ricominciano con myGlass davanti. Lì la ricerca si
    rifà come per una fonte appena accesa: le righe vanno al loro posto, e quello che c'è sotto scende.
  - L'accesso alle notifiche serve anche al widget «In riproduzione» (`widget.md`), che non ne vuole nessuna: ad Android basta che
    sia dato per dire quali app suonano, e l'ascoltatore non deve essere collegato (`MediaSessionService` di Android 15, letto; visto
    nell'emulatore anche con la 17). Per questo il widget **non** ha un valore in `Use`: dato l'accesso per lui le notifiche non
    arrivano (`playing-allowed`), e "Tra le notifiche" resta spenta; spenta quella, il widget continua. Chi vuole cosa lo guarda
    `NoticesTest`. Sotto myGlass la pagina di Android dice tutto, coi pallini (`notices_label`).
    Un permesso dato per una cosa non ne riaccende un'altra che sullo schermo risultava spenta. Di chi aveva acceso "Tra le
    notifiche", e ad Android ha detto di no o ha tolto l'accesso, la scelta resta accesa in `search.json` con l'interruttore spento:
    prima di chiedere l'accesso per il widget, o per i pallini, si salva spenta (`Search.noticesForOthers`), o quel sì la
    riaccenderebbe da solo (`playing-allowed`). Chi la rivuole la riaccende, e Android non chiede più niente. Dato dalla pagina di
    Android aperta a mano, invece, la riaccende, come prima.
  - Un tocco su una riga delle notifiche apre la conversazione, se Android la conosce; se no quello che aprirebbe la
    notifica: è l'unico `PendingIntent` di un'altra app che myGlass manda (`Notices.open`), e come si chiede cambia con la
    versione di Android (`startMode`); se nemmeno quello, l'app.
  - A un'app arrivata da un file Android può negare SMS e notifiche senza chiedere niente a nessuno ("impostazioni con
    limitazioni"). Dopo un no (non mentre la domanda è sullo schermo: `Sources.waits`) la riga che li propone apre la pagina
    "Ricerca", dove una volta sola c'è cosa fare e il tasto per la pagina dell'app (`Asking.guarded`, `Sources.stuck`). La
    voce nei tre puntini di quella pagina c'è solo dopo che Android ha detto di no (visto nell'emulatore, con Android 15 e
    17).
