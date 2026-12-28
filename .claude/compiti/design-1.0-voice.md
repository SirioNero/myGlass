# La voce nella ricerca, per la 1.0.0

28 dicembre 2026. Risponde a: «clicco la ricerca e rimane tutto uguale, ma se parlo si scrive in automatico (attiva un timer,
dov'è Caterina…): qual è la strada più pulita?». Due pagine; poi le prove (sezione 2), le corse e le fonti.

## La risposta

La strada più pulita è quella di Android, in tre pezzi che restano separati:

- **le orecchie non sono di myGlass**: la ricerca chiede al telefono di ascoltare (`SpeechRecognizer`) e il telefono usa il
  riconoscimento vocale scelto nelle sue Impostazioni. Su GrapheneOS oggi è Whisper, da F-Droid, che capisce ma è lento
  (nell'emulatore 30 s a frase); il vero orecchio italiano è quello di myCar (un terzo di secondo, cinque frasi su cinque), se
  lo offre nello stesso modo;
- **la testa è la ricerca di sempre**, con quattro regole nuove, senza rete: «dov'è…», «accendi…», il timer, la sveglia;
- **la mano è un tocco**: dopo una frase detta non parte niente da solo.

Il prezzo è un permesso: il microfono, che myGlass chiede solo quando si accende la voce. Senza, la voce c'è lo stesso con un
tocco (la tastiera vocale, o la finestrella del riconoscimento), ma non si mette in ascolto da sola.

## 1. Chi ascolta

Provato in un emulatore con Android 15 (corse 5 e 8) con tre app di prova: `bare`, senza permessi, come myGlass oggi;
`client`, col microfono; `ears`, col microfono e un servizio che ascolta per gli altri, come farebbe myCar.

| Strada | A myGlass serve | Provato |
|---|---|---|
| **`SpeechRecognizer`**, col riconoscimento scelto nel telefono | il microfono (`RECORD_AUDIO`) | senza: errore 9 «permessi insufficienti», col servizio scelto o col suo nome, anche dandogli il suono già registrato (`EXTRA_AUDIO_SOURCE`). Col microfono Whisper ascolta, e Android mostra il pallino verde |
| **La finestrella** (`RECOGNIZE_SPEECH`) | niente | `bare` apre quella di Whisper (una striscia in basso che ascolta da sola) e riceve le parole. Un tocco; mentre c'è non si scrive |
| **La tastiera vocale** | niente, nemmeno una riga | la tastiera di Whisper scrive nel campo di `bare` e ridà la tastiera di prima; la tastiera di Android ha già il tasto del microfono |
| **Le orecchie di myCar**, legate con `BIND_INCLUDE_CAPABILITIES` | una riga `<queries>` | il servizio di `ears` registra per `bare`, non silenziato, solo finché `bare` è sullo schermo; ma **il pallino verde non compare**. Senza quel segno, o con `bare` dietro, Android lo silenzia |
| Home Assistant da `stt`, via Plancia | il microfono in Plancia, un riconoscitore in Home Assistant | in Docker: la frase scritta 1,7-2,1 s dopo la fine, tre su cinque giuste |
| Un riconoscitore dentro myGlass | il microfono, una libreria nativa, 100-650 MB di modello | scartato |

Il pallino che manca decide per le orecchie di myCar: una strada che ascolta senza che Android lo dica non è pulita, e Android
la può chiudere. myCar può darle nel modo di tutti, come `RecognitionService`: il pallino c'è, valgono per ogni app, e myGlass
non ha una riga in più. Un riconoscitore deve vedere chi lo chiama: quello di prova senza `<queries>` rispondeva «permessi
insufficienti» anche a `client` («voicetry.client not found»); Whisper e Sayboard dichiarano `QUERY_ALL_PACKAGES`.

**I riconoscitori**, fine dicembre 2026:

- **myCar** (Parakeet TDT 0.6B v3 int8, 640 MB, CC BY 4.0): cinque frasi su cinque con la voce di Piper, 0,23-0,41 s a frase sul
  computer delle prove, caricato in 1,7 s, 656 MB in memoria. Solo la frase finita. Sul telefono, dice il suo `CLAUDE.md`, i
  modelli si caricano in 8-13 s, restano solo col margine di memoria di `SpeechRoom`, e una caduta con Android 17 è venuta un
  secondo dopo l'inizio del caricamento di questo modello; la build di F-Droid è senza voce. Non è ancora un `RecognitionService`.
- **Whisper** (woheller69; 4.0 su GitHub, 3.9 su F-Droid; MIT): servizio, finestrella e tastiera, senza rete dopo lo scarico dei
  modelli (small 307 MB, base 108 MB). Solo la frase finita; carica il modello a ogni frase; non legge `EXTRA_AUDIO_SOURCE`; nel
  silenzio ascolta 30 s, poi errore 6. Con le frasi vere (corsa 8): small scrive «attiva un timer di 10 minuti», «Dove
  Caterina?», «Accendi la luce in cucina.», ma «Dentista martedielle 15» e «Mettilas Vialesete», 29-30 s a frase; base 10 s,
  «Dove catarina?», «Dentista Marte di alle 15».
- **Sayboard** (Vosk, GPL-3): servizio e tastiera; dà le parole a metà (`partialResults`, nel codice); il modello si sceglie e si
  scarica dalla sua pagina; non provato.
- **Transcribro** (ISC): solo inglese. **Voxscribe**, **Scrib**: tastiere. **Kõnele**: verso un server. **GrapheneOS** non ne ha
  uno suo: Speech Services, alla versione 3, è solo la voce che legge; il riconoscimento è annunciato, senza data.

Il riconoscimento si sceglie nelle Impostazioni di Android («System > Languages > Speech > Voice input», dice Whisper; il nome
su GrapheneOS non verificato); un'app non può sceglierlo, può aprire quella pagina. Col microfono spento dalle impostazioni
rapide, un'app sullo schermo che ascolta fa uscire la domanda di Android «Unblock device microphone?»; il servizio di un'altra
app riceve silenzio, e Android scrive che «l'utente non sarà informato».

## 3. Chi capisce

La ricerca della 0.9.0 (`try/v0.9.0-both`, c25da302) con le sue regole vere (`voice/today/VoicePhrasesTest.kt`, corsa 5), in una
casa con «Luce cucina» e «Plafoniera» nella Cucina, la persona Caterina, il contatto Caterina Bianchi, l'app Orologio con le
azioni «Nuova sveglia» e «Avvia timer», lunedì 28 alle 10; uguale con le frasi come le scrive un riconoscitore («Dov'è
Caterina?», «Metti la sveglia alle 7.»):

| Detto | Oggi trova | Togliendo le parole di chi chiede |
|---|---|---|
| «attiva un timer di dieci minuti» | niente | «timer»: l'azione «Avvia timer», senza i 10 minuti |
| «dov'è Caterina» | niente | «Caterina»: la persona e il contatto |
| «accendi la luce in cucina» | niente | «luce in cucina»: le due luci, coi loro tasti |
| «dentista martedì alle quindici» | «Nuovo impegno»: dentista, martedì 29, 15:00 | — |
| «metti la sveglia alle sette» | **sbagliato**: «Nuovo impegno» «metti la sveglia», martedì 29 alle 7:00 | «sveglia»: «Nuova sveglia» |

Una parola che non sta in un nome fa sparire la riga (`Wanted.missing`), e i riconoscitori mettono la punteggiatura
(«Dentista martedì alle 15.» dà un impegno che si chiama «Dentista.»). Servono quattro regole pure, con test, come `Written.kt`,
che valgono anche per chi scrive, e la punteggiatura in fondo tolta:

1. **«dov'è / dove si trova / dove sta X»** → X tra le persone (Plancia dà già dove sono).
2. **«accendi / spegni / apri / chiudi X»** → X tra le cose di casa, col tasto di quel verbo in evidenza. Lo tocca la mano.
3. **«timer (di / da / per) 10 minuti»**, con «attiva / metti / imposta / avvia» → la riga «Timer 10:00 · Orologio».
4. **«sveglia alle 7»**, «metti / imposta la sveglia…», «svegliami alle…» → la riga «Sveglia 7:00 · Orologio»; davanti a queste
   due la scheda «Nuovo impegno» non viene.

**Home Assistant non serve a capire.** Provato (2026.12.3 in Docker, corsa 6, `conversation/process` in italiano, come lo
manderebbe Plancia): «accendi la luce in cucina» → «Ho acceso le luci in cucina» **e la luce si è accesa da sola**; «dov'è
Caterina» → «Caterina è in unknown» (nessun telefono la seguiva); «attiva / imposta un timer di dieci minuti» → «i timer non sono
supportati su questo dispositivo» (vogliono un suo altoparlante); «metti la sveglia alle sette» → «non conosco nessun dispositivo
chiamato sette»; «svegliami alle sette» e il dentista → «non ho capito». Quello che ha fatto bene myGlass lo fa già con l'elenco
di Plancia, e mandargli la frase romperebbe la prima regola della porta («A source never receives a query», `docs/SOURCES.md`).

**Timer e sveglia li mette l'orologio** (`AlarmClock.ACTION_SET_TIMER`, `ACTION_SET_ALARM`), con un tocco sulla riga, che dice
quale. Provato (corsa 5): l'orologio di Android, lo stesso codice di quello di GrapheneOS, senza `SET_ALARM` rifiuta
(«Permission Denial»), con `SET_ALARM` avvia il timer senza aprirsi e mette la sveglia delle 7; Fossify Clock 1.6.0 avvia il timer
senza aprirsi e senza permessi; Clock You 13.0 li prende senza permessi ma chiede sempre («Start timer? 10:00», o la sveglia da
salvare).

## 4. Cosa vede l'utente

- **Si tocca Cerca: tutto come oggi.** La voce è spenta all'inizio; chi aggiorna non trova domande nuove. Si accende tra le scelte
  della ricerca, come i contatti e i messaggi, e solo allora Android chiede il microfono.
- **Accesa, nel campo c'è il segno del microfono**: toccato, ascolta una frase. «Ascolta appena apro Cerca», spenta all'inizio, lo
  fa da solo a ogni apertura: è quello che chiedi.
- **Mentre ascolta** il segno prende l'accento e respira con la voce (solo nel disegno: niente si sposta), il campo vuoto dice «Ti
  ascolto», e Android mostra il suo pallino verde. Le parole a metà, se il riconoscitore le dà, si scrivono più chiare; Whisper e
  myCar danno la frase intera alla fine.
- **Finita la frase** (il riconoscitore sente il silenzio) le parole sono nel campo come scritte, la ricerca risponde come a una
  lettera, il segno si spegne. Una frase per volta; per un'altra si tocca il segno.
- **Se scrivi**, smette subito e vale quello che scrivi. **Silenzio**: dopo qualche secondo smette senza dire niente (Whisper da
  solo aspetterebbe 30 s: myGlass smette prima). **Rumore**: quello che il riconoscitore scrive è testo come un altro, non fa
  partire niente, si cancella con la ×. **Se esci** (Indietro, Home, schermo spento) smette subito.
- **Nessun riconoscitore sul telefono**: il segno non c'è, e la scelta dice dove prenderne uno e apre la pagina di Android.
- **Dopo una frase non parte niente da solo.** La riga giusta è la prima, in evidenza; la fa un tocco o Vai. Il timer si ferma
  dall'orologio, la luce col suo tasto. Una parola capita male non fa danni.

Di quello che si dice niente nel log (dal riconoscitore solo il numero dell'errore), niente su disco oltre a quello che la ricerca
già ricorda di una ricerca scritta; di uno spazio privato chiuso la voce non sa niente, come la ricerca.

## 5. «Assistente digitale» di Android

Basta un'attività per `ACTION_ASSIST`: Android la mette tra gli assistenti digitali (ruolo `android.app.role.ASSISTANT`), e chi la
sceglie (Impostazioni › App › App predefinite) la apre col gesto dell'assistente: il tasto, un angolo in basso trascinato verso il
centro con la navigazione a gesti, Home tenuto premuto coi tre tasti, o il tasto di accensione, se lo si sceglie. Provato (corsa
5): `bare`, con solo quell'attività, prende il ruolo, e il tasto dell'assistente la apre dicendo l'app che c'era sotto; il ruolo
non dà nessun permesso. Per myGlass: il gesto, da qualunque app, apre la ricerca che ascolta. Un `VoiceInteractionService` darebbe
anche lo schermo dell'app aperta e una finestra sopra di lei: non serve. Si fa dopo la voce nella ricerca.

## 6. I permessi

Ogni permesso in più lo decidi tu, e `.github/apk_guard.txt` vuole la sua riga.

1. **Microfono** (`android.permission.RECORD_AUDIO`; Android lo chiede a chi usa l'app). La domanda: «Per la voce nella ricerca
   myGlass deve poter usare il microfono. È spenta finché non accendi "Voce", e allora Android ti chiede il permesso. Ascolta solo
   con la ricerca aperta, una frase alla volta; il suono va solo al riconoscimento che hai scelto nel telefono, che ridà le parole,
   e myGlass non lo tiene e non lo manda altrove. Va bene?» Senza: la voce col tasto del microfono della tastiera, o il segno nel
   campo apre la finestrella del riconoscimento; nessuna delle due ascolta da sola.
2. **Sveglie** (`com.android.alarm.permission.SET_ALARM`; «normale»: Android lo dà all'installazione, senza domanda). La domanda:
   «Per mettere timer e sveglie con l'orologio di GrapheneOS myGlass deve dichiarare "impostare una sveglia": non permette altro, e
   a chi installa non si chiede niente. Va bene?» Senza: la riga va con Fossify Clock e Clock You; l'orologio di GrapheneOS lo apre
   soltanto.
3. **Non permessi**, ma `apk_guard.txt` li guarda: le righe `<queries>` per sapere se c'è un riconoscimento
   (`android.speech.RecognitionService`), quale orologio prende un timer o una sveglia (`SET_TIMER`, `SET_ALARM`) e la pagina della
   voce di Android (`android.settings.VOICE_INPUT_SETTINGS`).

## 7. I passi della 1.0.0

1. **La testa**, senza permessi: le quattro regole, pure, con test sulle frasi come le scrivono Whisper e myCar; le righe Timer e
   Sveglia, che dicono quale orologio le prende. Serve anche a chi scrive, e può uscire prima.
2. **La voce**: un file solo parla con `SpeechRecognizer` (come `Web.kt` con la rete); le regole dell'ascolto (comincia, smette, il
   silenzio, una lettera, l'uscita) in un file puro, con test; la scelta, il segno nel campo, i testi in `values/` e `values-it/`,
   `ricerca.md`, le righe di `apk_guard.txt`; le foto al direttore artistico.
3. **Le prove**: un gruppo della Preview con un riconoscitore finto scelto con `adb` nell'emulatore (come `TryRecognizer`), che dà
   parole a metà e finali; l'emulatore con la finestra, perché quello senza non ha microfono (sezione 2).
4. **myCar**, nel suo ramo: le sue orecchie come `RecognitionService`.

Fuori dalla 1.0.0: una parola per svegliarlo («Ehi…»: Android la dà solo alle app di sistema), l'ascolto fuori dalla ricerca, le
risposte a voce, le frasi a Home Assistant, quello che parte da solo, un riconoscitore dentro myGlass, le orecchie di myCar legate a
myGlass, e myGlass assistente digitale (dopo).

## 2. Le prove

Ramo `ci/try-voice`, risultati su `ci/try-voice-out` in `run-<numero>/` (log di ogni passo, foto, `run.txt`). Le frasi le dice
Piper (voce `it_IT-paola-medium`) ed espeak-ng; nell'emulatore arrivano dal microfono, da PulseAudio sul runner.

- **Corsa 5** ([52249095860](https://github.com/SirioNero/myGlass/actions/runs/52249095860)): le tre app di prova, Whisper 4.0
  compilato dal sorgente, i modelli controllati, l'indice di F-Droid; myCar e Home Assistant sul runner; la ricerca della 0.9.0;
  Android 15 per i permessi, il pallino, gli orologi e l'assistente. Il microfono dell'emulatore non sentiva niente:
  l'emulatore senza finestra ha PulseAudio finto (`audio/paaudio-headless-impl.c` di `external/qemu`). Android 17 non ha finito
  (le app di prova non rispondevano, poi il job è stato fermato): niente risultati con Android 17 da questa corsa.
- **Corsa 6** ([52249904467](https://github.com/SirioNero/myGlass/actions/runs/52249904467)): Home Assistant, frasi scritte e
  dette.
- **Corsa 8** ([52255716993](https://github.com/SirioNero/myGlass/actions/runs/52255716993), Android 15 pubblicato dalla corsa 9):
  l'emulatore con la finestra (Xvfb), che sente. Whisper small, chiesto da `client` con `SpeechRecognizer`: «attiva un timer di
  10 minuti», «Dove Caterina?», «Accendi la luce in cucina.», «Dentista martedielle 15», «Mettilas Vialesete»; con espeak «A
  gente a ucce in cucchia.»; la frase finita 33-35 s dopo la domanda, di cui 29-30 s di trascrizione. Base: «Dove catarina?»,
  «Dentista Marte di alle 15», «accendi a uccendo chi ha» (espeak), 13-15 s; tre volte il suono non è arrivato all'emulatore
  (errore 6 dopo 30 s), il suo microfono è incerto e satura (picchi a 32768). La finestrella e la tastiera, con small:
  «Dove Caterina?» nel campo di `bare`, 34 s. Il pallino verde: con `ears` che ascolta da sé sì, col servizio legato di nuovo no.
  Il riconoscitore di prova, ora che vede chi lo chiama, ascolta per `client` anche chiesto col suo nome.

**Cosa vale il tempo dell'emulatore**: è un x86_64 con KVM su 4 core; Whisper ci gira in codice nativo, quindi i suoi tempi sono
quelli di un piccolo server, non di un telefono, e di un telefono non si è misurato niente. Whisper passa sempre 30 s di audio,
qualunque sia la frase: small, nell'emulatore, 27-28 s a passaggio.

**Non provato**: un telefono vero, GrapheneOS, i suoi gesti e il nome delle sue pagine; Sayboard e le parole a metà; myCar come
`RecognitionService` (non esiste); i timer di Home Assistant con un altoparlante; la fluidità (l'emulatore disegna a scatti).

## Fonti

- Android: [`SpeechRecognizer`](https://developer.android.com/reference/android/speech/SpeechRecognizer),
  [`AlarmClock`](https://developer.android.com/reference/android/provider/AlarmClock),
  [`BIND_INCLUDE_CAPABILITIES`](https://developer.android.com/reference/android/content/Context#BIND_INCLUDE_CAPABILITIES),
  [ruoli](https://source.android.com/docs/core/permissions/android-roles),
  [assistente](https://developer.android.com/training/articles/assistant); il codice di
  [frameworks/base](https://github.com/aosp-mirror/platform_frameworks_base) (1cdfff55: `RecognitionService.java`,
  `SpeechRecognitionManagerServiceImpl.java`, `RemoteSpeechRecognitionService.java`) e di
  [external/qemu](https://github.com/aosp-mirror/platform_external_qemu) (emu-master-dev, ae9d18d).
- Riconoscitori: [Whisper](https://github.com/woheller69/whisperIME) (V4.0, 7b12ff4) e i suoi
  [modelli](https://huggingface.co/DocWolle/whisper_tflite_models); [Sayboard](https://github.com/ElishaAz/Sayboard) (0f1ee18);
  [Transcribro](https://github.com/soupslurpr/Transcribro) (c5f159e); [Voxscribe](https://codeberg.org/y20k/voxscribe);
  [Scrib](https://github.com/23rd/Scrib); [Kõnele](https://github.com/Kaljurand/K6nele); Parakeet in
  [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models); la voce di
  [Piper](https://huggingface.co/rhasspy/piper-voices). GrapheneOS Speech Services:
  [versione 3](https://discuss.grapheneos.org/d/36408-grapheneos-speech-services-version-3-released) e
  [«solo text-to-speech»](https://discuss.grapheneos.org/d/36450-speech-services-v3-microphone-permission-not-appearing-in-permission-list)
  (letti dai riassunti della ricerca: il forum non si apre da qui).
- Orologi: [DeskClock di GrapheneOS](https://github.com/GrapheneOS/platform_packages_apps_DeskClock) (7e04cd4),
  [Fossify Clock](https://github.com/FossifyOrg/Clock) (f4ea4ce), [Clock You](https://github.com/you-apps/ClockYou) (1f76e30).
- Home Assistant: [intents](https://github.com/home-assistant/intents) (2c3c72b; `HassStartTimer`, `HassGetState` «dov'è»),
  l'immagine `ghcr.io/home-assistant/home-assistant:stable` (2026.12.3), `rhasspy/wyoming-whisper`.
- Gesto dell'assistente di un'app qualunque: [Android Authority](https://www.androidauthority.com/set-meta-ai-default-digital-assistant-android-3582776).
