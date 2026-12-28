# La voce nella ricerca, per la 1.0.0

28 dicembre 2026. Risponde a: «clicco la ricerca e rimane tutto uguale, ma se parlo si scrive in automatico (attiva un timer,
dov'è Caterina…): qual è la strada più pulita?». Le prove sono sul ramo `ci/try-voice`, i risultati su `ci/try-voice-out`
(una cartella per corsa); in fondo le corse e le fonti. In corso: i risultati dell'emulatore (corsa 5) arrivano man mano.

## La risposta

La strada più pulita è quella di Android, in tre pezzi che restano separati:

- **le orecchie non sono di myGlass**: la ricerca chiede al telefono di ascoltare (`SpeechRecognizer`), e il telefono usa il
  riconoscimento vocale scelto nelle sue Impostazioni: oggi Whisper da F-Droid; domani myCar, se offre il suo come servizio di
  Android, che in italiano è il migliore provato;
- **la testa è la ricerca di sempre**, con poche regole nuove, senza rete: timer, sveglia, «dov'è…», «accendi…»;
- **la mano è un tocco**: dopo una frase detta non parte niente da solo.

## 1. Chi ascolta

Provato in un emulatore con Android 15 (corsa 5; Android 17 nelle corse 5 e 8), con tre app di prova: `bare`, senza nessun
permesso, come myGlass oggi; `client`, col microfono; `ears`, col microfono e un servizio che ascolta per gli altri, come
farebbe myCar.

| Strada | Cosa serve a myGlass | Provato |
|---|---|---|
| **`SpeechRecognizer`**, col riconoscimento scelto nel telefono | il microfono (`RECORD_AUDIO`) | senza, errore 9 «permessi insufficienti», col servizio scelto o col suo nome, anche dandogli il suono già registrato (`EXTRA_AUDIO_SOURCE`). Col microfono Whisper ascolta, e Android mostra il pallino verde |
| **La finestrella** (`RECOGNIZE_SPEECH`) | niente | `bare` apre quella di Whisper, una striscia in basso che ascolta da sola, e riceve le parole. Un tocco, e mentre c'è non si scrive |
| **La tastiera vocale** | niente, nemmeno una riga | la tastiera di Whisper scrive nel campo di `bare` e ridà la tastiera di prima; quella di Android ha già il tasto del microfono |
| **Le orecchie di myCar** con `BIND_INCLUDE_CAPABILITIES` | una riga `<queries>` | il servizio di `ears` registra per `bare`, non silenziato, solo finché `bare` è sullo schermo; ma **il pallino verde non compare**: chi usa il telefono non vede il microfono acceso. Senza quel segno, o con `bare` dietro, Android lo silenzia |
| Home Assistant da `stt`, via Plancia | il microfono in Plancia, un riconoscitore in Home Assistant | in Docker: frase scritta 1,7-2,1 s dopo la fine, tre su cinque giuste |
| Un riconoscitore dentro myGlass | il microfono, una libreria nativa, 100-650 MB di modello | scartato |

Per le orecchie di myCar il pallino che manca decide: una strada che ascolta senza che Android lo dica non è pulita, e Android
la può chiudere. myCar può dare le sue orecchie nel modo di tutti, come `RecognitionService`: allora il pallino c'è, valgono
per ogni app, e myGlass non ha una riga in più. Un riconoscitore deve vedere chi lo chiama: quello di prova, senza
`<queries>`, rispondeva «permessi insufficienti» anche a `client` («voicetry.client not found»); Whisper e Sayboard dichiarano
`QUERY_ALL_PACKAGES` per questo.

**I riconoscitori** (fine dicembre 2026):

- **myCar** (Parakeet TDT 0.6B v3 int8, 640 MB, CC BY 4.0): il migliore in italiano, cinque frasi su cinque con la voce di Piper,
  0,23-0,41 s a frase sul computer delle prove, caricato in 1,7 s, 656 MB in memoria. Solo la frase finita, niente parole a metà;
  sul telefono i suoi modelli si caricano in 8-13 s e restano solo col margine di memoria di `SpeechRoom`; la build di F-Droid è
  senza voce; e non è ancora un `RecognitionService`.
- **Whisper** (woheller69, 4.0 su GitHub, 3.9 su F-Droid, MIT): servizio, finestrella e tastiera, senza rete dopo lo scarico dei
  modelli (small 307 MB, base 108 MB). Solo la frase finita; carica il modello a ogni frase; non legge `EXTRA_AUDIO_SOURCE`; nel
  silenzio ascolta 30 s e poi dà l'errore 6; un passaggio di small su 30 s di audio, nell'emulatore, 27-28 s.
- **Sayboard** (Vosk, GPL-3): servizio e tastiera, dà le parole a metà (`partialResults` nel codice); il modello si sceglie e si
  scarica dalla sua pagina; non provato.
- **Transcribro** (ISC): solo inglese. **Voxscribe** e **Scrib**: tastiere; **Kõnele**: verso un server. **GrapheneOS** non
  ne ha uno suo: Speech Services, alla versione 3, fa solo la voce che legge; il riconoscimento è annunciato, senza data.

Su GrapheneOS il riconoscimento si sceglie in Impostazioni (Sistema › Lingue › Voce › Input vocale nell'Android di Whisper; il
nome su GrapheneOS non verificato). Col microfono spento dalle impostazioni rapide un'app sullo schermo che ascolta fa uscire
la domanda di Android «Sbloccare il microfono del dispositivo?»; il servizio di un'altra app invece riceve silenzio, e Android
scrive che «l'utente non sarà informato».

## 3. Chi capisce

Quello che la ricerca della 0.9.0 (`try/v0.9.0-both`, c25da302) fa delle frasi: le sue regole vere, chiamate da una prova
(`voice/today/VoicePhrasesTest.kt`, corsa 4), con in casa «Luce cucina» e «Plafoniera» nella stanza Cucina, la persona
Caterina, il contatto Caterina Bianchi, l'app Orologio con le azioni «Nuova sveglia» e «Avvia timer» (nomi d'esempio), lunedì
28 dicembre alle 10. Uguale con le frasi come le scrive un riconoscitore («Dov'è Caterina?», «Metti la sveglia alle 7.»).

| Detto | Oggi trova | Togliendo le parole di chi chiede |
|---|---|---|
| «attiva un timer di dieci minuti» | niente | «timer»: l'azione «Avvia timer», senza i 10 minuti |
| «dov'è Caterina» | niente | «Caterina»: la persona di casa e il contatto |
| «accendi la luce in cucina» | niente | «luce in cucina»: le due luci della cucina, coi loro tasti |
| «dentista martedì alle quindici» | la scheda «Nuovo impegno»: dentista, martedì 29, 15:00 | — |
| «metti la sveglia alle sette» | **sbagliato**: «Nuovo impegno» «metti la sveglia», martedì 29 alle 7:00 | «sveglia»: «Nuova sveglia» |

Una parola che non sta in un nome fa sparire la riga (`Wanted.missing`), e i riconoscitori mettono la punteggiatura
(«Dentista martedì alle 15.» dà un impegno che si chiama «Dentista.»). Servono quattro regole pure, con test, come
`Written.kt`, che valgono anche per chi scrive:

1. **«dov'è / dove si trova / dove sta X»** → X tra le persone (Plancia dà già dove sono).
2. **«accendi / spegni / apri / chiudi X»** → X tra le cose di casa, col tasto di quel verbo in evidenza. Lo tocca la mano.
3. **«timer (di / da / per) 10 minuti»**, con «attiva / metti / imposta / avvia» → la riga «Timer 10:00 · Orologio».
4. **«sveglia alle 7»**, «metti / imposta la sveglia…», «svegliami alle…» → la riga «Sveglia 7:00 · Orologio»; davanti a
   queste due la scheda «Nuovo impegno» non viene.

Il resto resta com'è (la scheda del calendario, il web con un tocco); la punteggiatura alla fine di una frase si toglie.

**Home Assistant non serve a capire.** Provato davvero (2026.12.3 in Docker, corsa 6, `conversation/process` in italiano,
come lo manderebbe Plancia): «accendi la luce in cucina» → «Ho acceso le luci in cucina» **e la luce si è accesa da sola**;
«dov'è Caterina» → «Caterina è in unknown» (nessun telefono la seguiva); «attiva / imposta un timer di dieci minuti» → «Mi
dispiace, i timer non sono supportati su questo dispositivo» (i timer di Home Assistant vogliono un suo altoparlante); «metti
la sveglia alle sette» → «non conosco nessun dispositivo chiamato sette»; «svegliami alle sette» e il dentista → «non ho
capito». Quello che ha fatto bene myGlass lo sa già fare con l'elenco di Plancia, e mandargli la frase romperebbe la prima
regola della porta («A source never receives a query», `docs/SOURCES.md`). Quindi niente frasi a Home Assistant nella 1.0.0.

**Timer e sveglia li mette l'orologio del telefono** (`AlarmClock.ACTION_SET_TIMER`, `ACTION_SET_ALARM`), con un tocco sulla
riga, che dice dove va. Nel codice: Fossify Clock e Clock You li prendono senza permesso; l'orologio di GrapheneOS (DeskClock)
vuole `com.android.alarm.permission.SET_ALARM`, un permesso «normale» (Android lo dà all'installazione, senza domanda, corsa 5).
Fossify avvia il timer senza aprirsi solo con `EXTRA_SKIP_UI`.

## 4. Cosa vede l'utente

- **Si tocca Cerca: tutto come oggi.** La voce è spenta all'inizio, e chi aggiorna non trova domande nuove. Si accende tra le
  scelte della ricerca, come i contatti e i messaggi («Voce: scrive quello che dici»), e solo allora Android chiede il
  microfono.
- **Accesa, nel campo c'è il segno del microfono**: toccato, ascolta una frase. Una seconda scelta, spenta all'inizio,
  «Ascolta appena apro Cerca», lo fa da solo a ogni apertura: è quello che chiedi.
- **Mentre ascolta** il segno prende l'accento e respira con la voce (solo nel disegno: niente si sposta, niente si
  ricompone), il suggerimento del campo vuoto diventa «Ti ascolto», e Android mostra il suo pallino verde in alto, che dice chi
  ascolta. Le parole a metà, se il riconoscitore le dà, si scrivono nel campo più chiare; Whisper e myCar le danno tutte
  insieme a frase finita.
- **Finita la frase** (il riconoscitore sente il silenzio) le parole sono nel campo come se le avessi scritte, la ricerca
  risponde come a una lettera, il segno si spegne. Una frase per volta; per un'altra si tocca il segno.
- **Se scrivi** mentre ascolta, smette subito e vale quello che scrivi. **Silenzio**: dopo qualche secondo smette senza dire
  niente. **Rumore**: quello che il riconoscitore scrive è testo come un altro, non fa partire niente e si cancella con la ×.
  **Se esci** dalla ricerca (Indietro, Home, schermo spento) smette subito.
- **Nessun riconoscitore sul telefono** (GrapheneOS ne è senza): il segno non c'è, e la scelta «Voce» dice dove prenderlo e
  apre la pagina di Android dove si sceglie.
- **Dopo una frase non parte niente da solo.** La riga giusta è la prima, in evidenza; la fa un tocco o Vai, come per chi
  scrive. Il timer si ferma dall'orologio, come uno messo a mano; la luce col suo tasto. Così una parola capita male non fa
  danni.

Di quello che si dice non va niente nel log (nemmeno la lunghezza) né su disco, fuori da quello che la ricerca già ricorda
di una ricerca scritta; dal riconoscitore nel log va solo il numero dell'errore. Di uno spazio privato chiuso la voce non sa
niente, come la ricerca.

## 5. «Assistente digitale» di Android

Basta un'attività che risponde ad `ACTION_ASSIST`: Android la mette tra gli assistenti digitali (il ruolo
`android.app.role.ASSISTANT`), e chi la sceglie (Impostazioni › App › App predefinite › App assistente digitale) la apre col
gesto dell'assistente: il tasto dell'assistente, un angolo in basso trascinato verso il centro con la navigazione a gesti,
Home tenuto premuto coi tre tasti, o il tasto di accensione tenuto premuto, se lo si sceglie. Provato (corsa 5): `bare`, con
solo quell'attività, prende il ruolo, e il tasto dell'assistente la apre, con l'app che c'era sotto (`ASSIST_PACKAGE`) e il
momento; Home tenuto premuto con la navigazione a gesti non fa niente. Il ruolo non dà nessun permesso.

Per myGlass sarebbe: il gesto da qualunque app apre la ricerca, che ascolta subito. Un `VoiceInteractionService` darebbe in
più il contenuto dello schermo e una finestra sopra l'app aperta: non serve, e una parola per svegliarlo resta delle app di
sistema. Si fa dopo la voce nella ricerca, con un'attività in più (una riga di `apk_guard.txt`).

## 6. I permessi

Ogni permesso in più lo decidi tu (`CLAUDE.md`), e `.github/apk_guard.txt` vuole la sua riga.

1. **Microfono** (`android.permission.RECORD_AUDIO`, di quelli che Android chiede). La domanda: «Per la voce nella ricerca
   myGlass deve poter usare il microfono. È spenta finché non accendi "Voce", e allora Android ti chiede il permesso. Ascolta
   solo con la ricerca aperta, una frase alla volta; il suono va solo al riconoscimento vocale che hai scelto nel telefono, che
   gli ridà le parole, e myGlass non lo tiene e non lo manda altrove. Va bene?» Senza: la voce dal tasto del microfono della
   tastiera (la tastiera di Whisper, nessun codice in myGlass), o la finestrella di Whisper con un tocco, che copre la ricerca.
2. **Sveglie** (`com.android.alarm.permission.SET_ALARM`, «normale»: Android lo dà all'installazione senza chiedere niente).
   La domanda: «Per mettere timer e sveglie con l'orologio di GrapheneOS, myGlass deve dichiarare "impostare una sveglia": non
   permette altro e a chi installa non si chiede niente. Va bene?» Senza: la riga del timer va con Fossify Clock o Clock You;
   con l'orologio di GrapheneOS lo apre soltanto.
3. **Non sono permessi**, ma `apk_guard.txt` li guarda: le righe `<queries>` per vedere se c'è un riconoscitore
   (`android.speech.RecognitionService`), quale orologio prende un timer o una sveglia (`SET_TIMER`, `SET_ALARM`) e la pagina di
   Android della voce (`VOICE_INPUT_SETTINGS`).

## 7. I passi della 1.0.0

1. **La testa**, prima di tutto e senza permessi: le quattro regole di sopra, pure, con test sulle frasi come le scrivono
   Whisper e myCar, e le righe Timer e Sveglia che dicono quale orologio le prende. Serve anche a chi scrive.
2. **La voce**: un file solo parla con `SpeechRecognizer` (come `Web.kt` per la rete); le regole dell'ascolto (quando
   comincia, quando smette, il silenzio, una lettera, l'uscita) in un file puro, con test; la scelta «Voce», il segno nel
   campo, i testi in `values/` e `values-it/`, la nota `ricerca.md` aggiornata, le righe di `apk_guard.txt`.
3. **Le prove**: un gruppo della Preview con un riconoscitore finto, scelto in Impostazioni con `adb` nell'emulatore (come
   `TryRecognizer` di `ci/try-voice`), che dà parole a metà e finali; foto del segno che ascolta, al direttore artistico.
4. **myCar**, nel suo ramo: le sue orecchie offerte come `RecognitionService` di Android. Allora valgono per myGlass senza una
   riga in più, e per ogni altra app.

Fuori dalla 1.0.0: una parola per svegliarlo («Ehi…», Android la dà solo alle app di sistema), l'ascolto fuori dalla ricerca,
le risposte a voce, le frasi a Home Assistant, quello che parte da solo, un riconoscitore dentro myGlass (una libreria nativa e
centinaia di MB di modello), e myGlass come assistente digitale, che viene dopo (sezione 5).

## Le prove (in scrittura)

- **myCar** (Parakeet TDT 0.6B v3 int8, 640 MB, sherpa-onnx 2.0.4) sul computer delle prove (4 core x86, corsa 5, `host`):
  caricato in 1,7 s, memoria da 34 a 656 MB (picco 771 MB), ogni frase in 0,23-0,41 s a frase finita. Voce di Piper: le
  cinque giuste («Attiva un timer di dieci minuti.», «Dov'è Caterina?», «Accendi la luce in cucina.», «Dentista martedì alle
  quindici?», «Metti la sveglia alle sette.»). Voce di espeak, robotica: due su cinque.
- **Home Assistant con la voce** (pipeline da `stt`, faster-whisper small int8 in Wyoming, corsa 6): la frase scritta 1,7-2,1 s
  dopo la fine dell'audio; tre giuste su cinque con Piper («Dove Caterina?», «Mettilas vi alle sete.»).
- **F-Droid** (indice del 26 dicembre, corsa 5): Whisper 3.9 (MIT), Whisper+ 2.1 (GPL-3), Sayboard 4.2.1 (Vosk, GPL-3),
  Voxscribe 1.0.5 (MIT), Scrib 0.42 (GPL-3), Kõnele 1.9.16 (Apache-2.0, solo verso server), Dicio 4.2 (GPL-3); FUTO Voice Input
  non c'è.
