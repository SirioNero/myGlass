# La voce della ricerca

Si tocca il microfono nel campo della ricerca, si dice una frase, e le parole si scrivono nel campo: la ricerca risponde come se
fossero state scritte. Le orecchie non sono di myGlass: ascolta il telefono (`SpeechRecognizer`), col riconoscimento scelto nelle
sue Impostazioni (Whisper, su GrapheneOS). myGlass non ha un riconoscitore suo e per la voce non usa la rete. myCar non è un
orecchio per myGlass: non ha un servizio di riconoscimento (`RecognitionService`). Il disegno è in
`.claude/compiti/design-1.0-voice.md`; la testa, cioè cosa capisce la ricerca delle frasi, in `ricerca-scrivere.md`.

## I file

- `search/Hearing.kt`, Kotlin puro con test (`HearingTest`): quando ascolta, quando smette, cosa si vede delle parole e cosa si
  scrive, cosa dice il campo di un errore, chi ascolta. Lo stato è `Hearing`: `Still` (fermo, con quello che c'è da dire della
  frase di prima, `Unheard`) o `Listening` (la frase numero `sentence`, con le parole capite fin lì). Il numero tiene lontano
  quello che il telefono dice ancora di una frase che non c'è più: la cancellata, quella prima di una lettera.
- `search/Ears.kt` è **il solo file che parla con `SpeechRecognizer`** e con i riconoscimenti, come `Web.kt` con la rete: quali
  ci sono (`queryIntentServices` di `RecognitionService`, con le `<queries>` del manifest), quale è scelto
  (`voice_recognition_service`, che Android lascia leggere; dentro `runCatching`), e il nome della sua app (`told`, 40 segni).
  Chi ascolta si chiede lontano dal main thread (`Looks` in `Voice.kt`, con `Dispatchers.IO`): il binder del package manager e i nomi
  delle app, che la prima volta si leggono dalle loro risorse, non stanno nel fotogramma in cui la ricerca o la Home si muovono.
  Una frase: `RecognizerIntent` a testo libero, parole a metà, una sola risposta, `PREFER_OFFLINE`, e la lingua in cui myGlass
  parla (`EXTRA_LANGUAGE`, sotto: `asking` in `Ears.kt`, `listeningIn` in `Hearing.kt`). `onBufferReceived` è vuoto: il suono non arriva mai a myGlass, che riceve solo testo. Nel log solo il numero
  dell'errore. `HearingTest` guarda che `android.speech`, `AudioRecord` e `MediaRecorder` non siano in nessun altro file.
- `search/Voice.kt`: lo stato in Compose (`rememberVoice`), il segno (`VoiceSigns`), quello che dice il campo vuoto (`hint`,
  `brief`). `home/Library.kt` lo chiama: `opened` quando la ricerca si apre (con `back` se torna da una pagina di Android, come
  l'aveva lasciata: lo segna `again` quando trova lo `Sheet` chiuso), `left` quando si chiude o diventa l'elenco, `wrote` appena nel
  campo c'è qualcosa, chiunque l'abbia scritto (un flusso solo su `query`), e la frase finita scrive nel campo col cursore in fondo.
  Chi ascolta lo chiede ad Android `look`, quando la Home torna davanti (`LifecycleResumeEffect`) e dopo un errore, e `Looks` quando
  la voce si accende; all'apertura la ricerca guarda solo il microfono (`lookAtMicrophone`), e il segno tiene l'ultima risposta.
- `ui/HowYouSearch.kt`: «Come cerchi», in cima alla pagina "Ricerca", sopra «Cosa trova» (una riga in `SearchScreen.kt`).
- Il permesso sta in `Sources`, come gli SMS (`turnVoice`, `voiceAllowed`, `voiceRefused`); la scelta in `Choices` (`voice`,
  `listenAtOnce`, spente all'inizio e quindi assenti in `search.json`). In `Sources` anche quello che l'ultima frase ha detto e
  che riprovare non cambia (`voiceTrouble`, solo in memoria) e «Apri» per quello (`mendVoice`, con `opensVoiceInput` e
  `opensApp` di `Outside.kt`).

## Il permesso

`RECORD_AUDIO` (sì dell'utente, 28 dicembre 2026; la sua riga in `.github/apk_guard.txt`). Android lo chiede solo quando si
accende «Voce», che è spenta all'inizio: chi aggiorna non trova domande. Dopo un no la pagina lo dice come di un posto
(`search_refused`) con la riga di `Stuck` e «Apri», che porta alla pagina di Android dell'app; toccata di nuovo, Android chiede di
nuovo finché lo fa. Tolto più tardi dalle Impostazioni: il segno se ne va, e la pagina lo dice. myGlass rilegge il permesso a ogni
`look` (la ricerca che si apre, che torna scoperta o in primo piano) e dopo un errore 9.

## Quando ascolta, quando smette

- Ascolta solo con la ricerca aperta, una frase alla volta: dopo un tocco sul segno, o da sola con «Ascolta appena apro Cerca»
  (spenta all'inizio, c'è solo con la voce accesa e permessa), quando la ricerca col campo vuoto è voluta (`Sheet.wanted`): aperta
  dal suo tasto, o lasciata andare verso l'apertura dal dito che l'ha tirata giù. Non sotto quel dito, che ha la ricerca fuori dal
  primo pixel (`out` e `focus`) e può ancora riportarla su o lasciarla prima della soglia: lì il riconoscimento si accendeva e si
  spegneva per niente (con Whisper due vibrazioni, il modello caricato, il segno verde in alto). Lo dice il flusso di `Library.kt`
  che apre e chiude la ricerca, con `wanted` accanto a `out` e `focus`. Non quando si tira su l'elenco delle app, non tornando
  dalla pagina "Ricerca", non con una ricerca tenuta che torna con le sue parole, e non tornando da una pagina di Android (`back`
  in `Hearing.opened`): quella che un posto o «Apri» della pagina "Ricerca" ha aperto, e Indietro riporta alla pagina, con la
  ricerca riaperta sotto, com'era, da nessuno.
- È una regola di stato, non di passaggi (`Listens(free)`): ascolta solo finché la ricerca c'è (aperta, o mentre si apre, o in mano
  a un dito, una frase già cominciata: `there` in `Library.kt`), niente la copre (la pagina "Ricerca", il menu di una riga o di
  un'app, il calendario che manca) e la finestra ha i tasti. Quello che non è così dall'inizio non chiede niente al telefono; appena
  non è più così la frase smette. Così anche quando un'altra densità rifà lo `Sheet`, chiuso: il flusso di `Library` riparte da
  `null`, e senza la regola il microfono restava aperto con la Home, e la frase andava nel campo chiuso.
- Smette con un tocco sul segno (e di quella frase non resta niente), con qualunque cosa che scriva nel campo (`wrote`: vale quello
  che si scrive; una lettera, una ricerca recente, una parola offerta dal web), quando la ricerca si chiude, quando qualcosa la copre
  o la finestra perde il primo piano o l'attività va in pausa (`left`), nel silenzio (errore 6, senza dire niente), e a frase finita.
  `wrote` arriva dal flusso su `query`, un messaggio dopo quello che ha scritto: la frase che finisce in quel momento scrive solo nel
  campo vuoto (`written` in `Hearing.ended`), o una lettera battuta mentre arriva la frase sparirebbe sotto le sue parole.
- Dove il riconoscimento non dice più niente di una frase per un minuto (`QUIET`: né parole, né un errore, né il volume), la frase
  finisce come una senza parole, «Non ho capito» (`Hearing.quiet`), e gli si dice `cancel`. Così fa Whisper di quello che scrive
  come niente (sotto). Non meno: Whisper tace mentre aspetta la voce e la registra, al più 30 s, e mentre scrive, che
  nell'emulatore ha preso altri 30 s; un tetto più corto taglierebbe le frasi che sono solo lente.
- Dopo una frase non parte niente da solo: le parole sono nel campo come scritte e la ricerca risponde nello stesso fotogramma (la
  riga della nota c'è dal primo, `withJot` in `ricerca.md`); la fa un dito sulla sua riga, o Vai.

## Cosa si vede

- Il segno del microfono (`Mark.Microphone`, 20 dp in un segno da 48) c'è a campo vuoto con la voce accesa, permessa e un
  riconoscimento nel telefono, subito prima di quello della pagina, che resta dov'era: niente si sposta sotto il dito. Con una
  lettera al loro posto c'è la X, come sempre.
- Mentre ascolta il segno è nell'accento e respira con la voce: `graphicsLayer` lo ingrandisce fino al 22% col volume
  (`loudness`), solo nel disegno, e nient'altro si ricompone. Chi si fa leggere lo schermo lo sente come «Parla», e mentre ascolta
  «Smetti di ascoltare».
- Il campo vuoto dice «Ti ascolto», poi le parole capite fin lì al posto del suggerimento; dove non c'è posto (`brief`) le ultime
  tre, dopo «…». Mentre ascolta il campo non ha il cursore, e il suggerimento non è spostato di `FIELD_HINT` (`listening` di `Field`):
  le parole sono già dove verranno scritte, e a frase finita cambia solo il colore, col cursore che arriva in fondo. Prima la riga
  faceva un passo di 3 dp a sinistra proprio mentre diventava scritta. Di una frase senza parole: «Non ho capito» (errore 7; dove non c'è posto «Riprova»), «Occupato: riprova tra poco» (8 e 10),
  «Non ha ascoltato: riprova» (gli altri); nel silenzio e col 9 senza microfono niente, e la pagina dice perché. La prima lettera
  lo toglie.
- Quello che riprovare non cambia (`Unheard.lasting`) ha nel campo poche parole, e la frase intera con «Apri» sotto «Voce» nella
  pagina (`Stuck`, come dopo un no di Android): il 9 col microfono permesso, dove l'app che ascolta ha il suo, è un
  riconoscimento che non vede myGlass (per sapere se può ascoltare per un'app la deve vedere; così Parakeetype, a quanto si sa:
  non provato qui), `Unheard.Unseen`, «Non risponde a myGlass» (dove non c'è posto «Non va»), e nella pagina «L’app che ascolta
  non risponde a myGlass: scegline un’altra in “Input vocale”, nelle impostazioni del telefono.» (il nome come lo scrive Android
  in italiano, dalle stringhe di AOSP: sul telefono da vedere), con «Apri» che porta alla pagina delle lingue di Android, dove si sceglie «Input vocale»: quella che risponde da
  sola a `android.settings.LANGUAGE_SETTINGS` (azione che l'SDK non ha tra le sue costanti; `oneFor`), che in Android 16 è Lingue
  e in Android 17 «Lingua e regione», dove «Input vocale» è un tocco più in là, in «Voce»; dove ne rispondono due, come in Android
  14 e 15, Lingue per nome (`Settings$LanguageSettingsActivity`), se no «Lingue e immissione» di Android 13; e solo dopo
  `ACTION_VOICE_INPUT_SETTINGS`, poi le Impostazioni. Quell'azione da sola non basta: da Android 13 apre la pagina dell'assistente
  digitale, che la riga non l'ha più (nel Preview: su Android 15 «Default digital assistant app» di Settings, su Android 17 quella
  del permission controller; nei sorgenti di AOSP 13, 14, 15 e 16 la riga è nella pagina delle lingue); e Android 17 non ha più
  `Settings$LanguageSettingsActivity` (nel log: classe che non c'è). Il 9 dove è l'app che ascolta a non avere il microfono è
  `Unheard.Deaf`: Whisper lo dice così quando a lui l'hanno negato, dato solo quella volta o tolto (`checkRecordPermission`), e
  Android stesso quando il riconoscimento non ce l'ha (`RecognitionService` controlla lui e myGlass insieme, appena dopo
  `onStartListening`). Dopo un 9 col microfono permesso myGlass chiede al gestore dei pacchetti se ce l'ha quell'app
  (`Ears.mayRecord`, `checkPermission`, fuori dal thread principale: intanto la frase continua; la vede per la stessa riga di
  `<queries>`). Il campo dice «Non ha il microfono» («Non sente»), e la pagina «L’app che ascolta non ha il microfono: nella sua
  pagina tocca “Autorizzazioni”, poi “Microfono”, e “Consenti solo mentre l’app è in uso”.», con «Apri» che apre la pagina di
  Android di quell'app (`opensPage(app = …)`): «solo mentre l'app è in uso» e non «Chiedi ogni volta», perché a un riconoscimento,
  che ascolta per un'altra app, Android non lo chiederebbe. Il 12 è una lingua che non conosce, né sua né da scaricare (Whisper
  non lo dice mai: senza modello dice il 13), `Unheard.Foreign`: nel campo come il 13, e nella pagina «L’app che ascolta non
  conosce questa lingua: scegline un’altra in “Input vocale”, nelle impostazioni del telefono.», con l'«Apri» del 9. Il 13 è una
  lingua che ha ma non ancora scaricata, `Unheard.NoLanguage`, «Manca questa lingua» («Senza lingua»), e nella pagina «All’app
  che ascolta manca questa lingua: aprila e scaricala.», con «Apri» che apre quell'app (come dall'elenco; se non si apre, la sua
  pagina di Android). Le misure: col carattere al 100% «Non risponde a myGlass» sta in un campo di 393 dp (216 dp di posto) e non
  in uno di 360 (183), come «Non ha ascoltato: riprova»; «Manca questa lingua» e «Non ha il microfono» stanno anche a 360. Al
  200% (16 sp sono 28 dp) il posto è di 173,5 dp a 360, 206,5 a 393 e 224,5 a 411 (la lente cresce con le lettere,
  `besideWords`): «Manca la lingua» (207 dp), «Non risponde» (179) e «Non ho capito» (185), che non aveva una breve sua, a 360
  erano tagliate con «…», e «I didn’t understand» (248) anche a 411. Ora sono «Senza lingua» (169,5: la più stretta, 4 dp di
  margine), «Non va» (94), «Riprova» (100), «Non sente» (135), e in inglese «No language», «No answer», «Try again», «Can’t hear»:
  `HearingTest` misura ogni stringa di `Voice.brief` nelle due lingue col carattere di myGlass, con un 2% in più come sullo
  schermo, e il Preview le fotografa al 200% a 411 e a 360 dp (`voice-brief`), con la pagina dopo «Non va» e «Non sente», e in
  inglese a 360 dp dopo «No answer». Chi si fa leggere lo schermo sente la frase intera. La pagina lo dice finché non finisce la
  frase dopo (qualunque cosa dica), non ne ascolta un altro (`Looks`), non si spegne la voce, o non si torna da quello che «Apri» ha
  aperto: lì si è fatto quello che si poteva, e la frase dopo dirà com'è.
- «Voce» dice «Tocca il microfono nella ricerca, e parla. Ascolta con Friend», col nome dell'app del riconoscimento scelto; dove
  Android non dice quale, o uno che non c'è più, è l'unico che c'è, e con più d'uno niente nome. Sotto, «Il suono va solo a …, una
  frase alla volta, e myGlass non lo tiene.», in righe pari come ogni frase della pagina (`Detail` di `Kit.kt`). Senza riconoscimenti nel
  telefono non c'è l'interruttore: una riga dice cosa manca, e il segno non c'è.

## Quello che si dice

Il suono non passa da myGlass. Le parole sono come scritte, e vanno solo dove va quello che si scrive (le ultime ricerche, se
arrivano a qualcosa): mai nel log (`voice-quiet` nella Preview), né in un file, né a un'altra app per conto loro. Whisper invece
scrive la frase che ha sentito nel suo log di Android: è fuori da myGlass, che non può impedirlo, e la legge chi legge il log del
telefono (con ADB, per esempio). Whisper scrive
con la maiuscola e il punto in fondo («Comprare il latte.»): il punto che chiude la frase va via (`spoken`, come in fondo al titolo
di un impegno, `ricerca-scrivere.md`: non i puntini, né quello di «dott.» o di un'iniziale, con le stesse parole di `Written.kt`,
che `HearingTest` guarda), e il campo, la riga della nota e le ultime ricerche hanno le parole di una ricerca. La maiuscola resta.
Di un silenzio, o di un rumore, Whisper scrive a volte la riga in fondo ai sottotitoli dei video da cui ha imparato, da sola o in
fondo a una frase vera: «Sottotitoli creati dalla comunità Amara.org», «Sottotitoli e revisione a cura di QTSS», «Sottotitoli a
cura di QTSS», «Grazie per la visione», «Subtitles by the Amara.org community», «Thanks for watching», «Thank you (so much) for
watching», con qualunque maiuscola e coi segni in fondo (`UNSAID` e `unsaid` in `Hearing.kt`). Nel campo non entrano: in fondo
alla frase vanno via, e da sole sono una frase senza parole, «Non ho capito»; così anche «...», e quello che non ha né lettere
né cifre. Restano quelle che si possono dire, «Grazie.», «Thank you.», «you», e una parola che solo finisce così.

La virgola dopo quello che una voce dice prima la scrive Whisper («Ehi, accendi la luce in cucina»), ma non sempre arriva. Davanti a
una sveglia o a un timer detti senza verbo quelle parole vanno solo con un segno dopo, o con una parola gentile, che della frase non
è: senza restano parole della frase, che è un impegno, come «Si sveglia alle 7» (revisione del 29 dicembre 2026). Così «Sì sveglia
alle 7», «Allora sveglia alle 7», «Hey alarm at 7» sono un impegno alle 07:00 («Sì sveglia»); «Sì grazie sveglia alle 7», «Ehi per
favore sveglia alle 7», «Hey please alarm at 7» la sveglia. Una seconda dopo la virgola vuole anche lei il suo segno: «Ok, allora,
sveglia alle 7» è la sveglia, «Ok, allora sveglia alle 7» l'impegno «Ok, allora sveglia». Contarla senza segno farebbe una sveglia
anche di «Ok, no sveglia alle 7» e di «Sì, si sveglia alle 7». Col verbo non c'è niente di questo: «Ok allora svegliami alle 7» è la
sveglia. Le regole sono in `ricerca-scrivere.md` (`openingOf` in `Errand.kt`), le frasi in `ErrandPhrasesTest`.

## La lingua chiesta al riconoscimento

myGlass chiede al riconoscimento di ascoltare nella lingua in cui parla (29 dicembre 2026): quella dei suoi testi,
`events_language` in `values/` e `values-it/` («en», «it»), che è quella del telefono o quella scelta per myGlass nelle
impostazioni di Android, e dove myGlass non la parla l'inglese, perché i suoi testi sono allora in inglese. Gli dice un'etichetta
BCP 47 (`EXTRA_LANGUAGE`), la lingua col paese della prima lingua del telefono che è quella: «it-IT» con il telefono in italiano,
«it-CH» in Svizzera, «en-GB» con il telefono in inglese britannico; senza paese la lingua da sola, «it», «en» (`listeningIn`, provata
in `HearingTest`, con quello che si chiede di ogni frase, `asking`). La pagina e il campo non cambiano. Perché: Whisper, che sul
telefono di GrapheneOS è il riconoscimento, di suo ascolta nella lingua delle sue impostazioni, che di partenza è «auto», indovinata
dal suono di ogni frase; detta la lingua non la deve indovinare, e scrive in quella. Chi ha scelto lì un'altra lingua è sentito da
myGlass nella lingua di myGlass, che parla italiano e inglese: per l'altra delle due la si sceglie per myGlass, nelle impostazioni
di Android (la lingua dell'app).

- **Whisper** (letto in `WhisperRecognitionService.java` di whisperIME, versione 4.0, commit `7b12ff47`, righe 54–79; non visto su
  un telefono): legge `EXTRA_LANGUAGE`, ne prende la parte prima del trattino (o del trattino basso) in minuscolo, «it», e la usa al
  posto della lingua delle sue impostazioni; il paese non gli serve. Una lingua che il modello non conosce diventa il gettone -1, e
  allora la indovina come con «auto»: mai l'errore 12. Il modello solo inglese (`whisper-tiny.en`) la lascia stare e scrive in
  inglese, e così un modello che non è uno dei suoi multilingue. Senza modello scaricato dice il 13, come prima.
- **Il riconoscimento di Google** (chiuso: dalla documentazione di Android e da quello che ne scrive chi lo usa, non provato):
  `EXTRA_LANGUAGE` è un'etichetta BCP 47; con `EXTRA_PREFER_OFFLINE` usa solo il riconoscimento sul telefono, e solo con il
  pacchetto di quella lingua scaricato. Se la lingua c'è ma non è scaricata dice il 13 (`ERROR_LANGUAGE_UNAVAILABLE`, «la lingua
  è supportata ma non disponibile, per esempio non ancora scaricata»), se non la conosce il 12 (`ERROR_LANGUAGE_NOT_SUPPORTED`).
  Le frasi delle orecchie restano vere, e ora sono più precise, perché «questa lingua» è quella di myGlass: del 13 «All’app che
  ascolta manca questa lingua: aprila e scaricala.», del 12 «L’app che ascolta non conosce questa lingua: scegline un’altra in
  “Input vocale”», cioè un'altra app che ascolta. Non provato: se con una lingua senza paese («it») il riconoscimento di Google sul
  telefono faccia lo stesso; myGlass gli dà il paese dove il telefono ne ha uno in quella lingua.
- **Non servono** `EXTRA_LANGUAGE_PREFERENCE` né `EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE`: sono di `ACTION_GET_LANGUAGE_DETAILS`, la
  domanda a un riconoscimento di quali lingue ha (la prima è la risposta, la lingua preferita da chi lo usa; la seconda chiede solo
  quella), non di una frase. Nemmeno `EXTRA_ENABLE_LANGUAGE_DETECTION` (Android 14), che lascerebbe al riconoscimento indovinare la
  lingua: è quello che si evita.

Fonti: developer.android.com/reference/android/speech/RecognizerIntent e /SpeechRecognizer (gli extra e gli errori 12 e 13);
github.com/woheller69/whisperIME, `app/src/main/java/com/whispertflite/WhisperRecognitionService.java` a `7b12ff47`.

## Whisper, dal suo sorgente

Letto in `WhisperRecognitionService.java` (whisperIME, 29 dicembre 2026), non visto su un telefono: quando comincia a registrare
dice `beginningOfSpeech` e `rmsChanged(10)`, poi niente fino al silenzio, quando dice `rmsChanged(-20)` e scrive, con un suo avviso
«Processing» in basso; a parole scritte dice `endOfSpeech` e subito dopo `results`, senza parole a metà. Così il segno resta grande
(il volume al massimo) finché registra, e torna com'è mentre scrive; uno stato «Scrivo…» su `onEndOfSpeech` con Whisper non si
vedrebbe mai, e non c'è. Senza il microfono, suo o di myGlass, dice l'errore 9 (myGlass chiede ad Android quale dei due manca), nel silenzio il 6, e la lingua è
quella che myGlass gli chiede (`EXTRA_LANGUAGE`, sopra). Il modello è `small` (307 MB) o `base` (108 MB), scelto lì.
Di una frase che il suo VAD ha preso per voce e che scrive vuota (un rumore) non dice più niente, né `results` né un errore:
`onResultReceived` risponde solo a un testo che non è vuoto, e il 6 viene solo se il VAD non ha mai sentito voce. Il suo
«Processing» intanto si rimostra da solo finché il `cancel` non scarica il modello. Per questo c'è il tetto di un minuto (sopra).

## Le prove

`HearingTest` (le regole, anche quella della pagina di Android e del punto in fondo, i numeri degli errori uguali a quelli di Android,
quello che riprovare non cambia, le righe dei sottotitoli, il solo `Ears.kt`, il manifest), `HeardPhrasesTest` (le frasi della testa
come le scrivono i riconoscimenti, col punto, il punto di domanda e gli apostrofi, dal campo alla scheda), `SearchPlayersTest`
(la riga della nota dal primo fotogramma). Nella Preview l'amica è il riconoscimento del telefono (`tools/friend`, `Hears.kt`):
non sente niente e dice di ogni frase quello che il controllo le ha detto col `Writer` (`hears`: le parole, quanto dura ognuna,
l'errore con cui finire), una parola in più a ogni passo e poi tutte; si accende con `pm enable` e si sceglie con
`settings put secure voice_recognition_service`; detto `MUTE` (-1) al posto di un errore, finito il suono non dice più niente, come
Whisper di una frase scritta vuota; nel log dice anche in che lingua è chiesta di ascoltare, solo l'etichetta. I gruppi `voice`,
`voice-more` e `voice-seen` (`prove-controlli.md`), verdi con Android 15 e 17 il 29 dicembre 2026; `voice-said` e `voice-said-seen`
per la lingua chiesta e le frasi come le chiede una voce. Lì si è visto anche quello che fa Android: la sua domanda per il microfono ha tre risposte
(sugli emulatori, in inglese: «While using the app», «Only this time», «Don't allow»); mentre il riconoscimento ascolta per
myGlass, in alto c'è il segno verde del microfono, di Android; il riconoscimento scelto si legge da `voice_recognition_service`
(con quello dello straniero la pagina dice Stranger); e dopo il `destroy` di una frase Android lascia andare il riconoscimento
subito dopo il `cancel`, a volte prima che il `cancel` gli arrivi (`Hears.kt`). Non provati: un telefono vero con Whisper, il
microfono vero.
