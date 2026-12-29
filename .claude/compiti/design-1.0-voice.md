# La voce nella ricerca, per la 1.0.0

28 dicembre 2026. Nelle frasi di prova il nome della persona cercata è scritto «[nome]». Risponde a: «clicco la ricerca e rimane tutto uguale, ma se parlo si scrive in automatico (attiva un timer,
dov'è [nome]…): qual è la strada più pulita?». Due pagine; poi le prove (sezione 2) e le fonti.

## La risposta

La strada di Android, in tre pezzi separati:

- **le orecchie non sono di myGlass**: la ricerca chiede al telefono di ascoltare (`SpeechRecognizer`), il telefono usa il
  riconoscimento scelto nelle sue Impostazioni. Su GrapheneOS oggi è Whisper (F-Droid), che capisce ma è lento: nell'emulatore
  30 s a frase; col modello `small` (307 MB) o `base` (108 MB), e la lingua scelta nelle sue impostazioni (myGlass non gliela
  dice). myCar non è un orecchio per myGlass: non ha un servizio di riconoscimento (sul computer delle prove un terzo di secondo
  a frase, cinque su cinque, ma solo per sé). Parakeetype ne ha uno, ma non vede myGlass e risponde con l'errore 9 anche col
  microfono permesso: la ricerca lo dice («Non risponde a myGlass»), e la pagina porta a sceglierne un altro;
- **la testa è la ricerca di sempre**, con quattro regole nuove, senza rete;
- **la mano è un tocco**: dopo una frase detta non parte niente da solo.

Il prezzo è il permesso del microfono, chiesto solo quando si accende la voce. Senza, la voce c'è con un tocco (la tastiera
vocale, la finestrella del riconoscimento), ma non ascolta da sola.

## 1. Chi ascolta

Provato con Android 15 (corse 5 e 8) da tre app: `bare` senza permessi, come myGlass; `client` col microfono; `ears` col
microfono e un servizio che ascolta per gli altri, come farebbe myCar.

| Strada | A myGlass serve | Provato |
|---|---|---|
| `SpeechRecognizer` | il microfono | senza: «permessi insufficienti», anche dandogli il suono già registrato. Con: Whisper scrive, Android mostra il pallino verde |
| finestrella `RECOGNIZE_SPEECH` | niente | la striscia di Whisper ascolta e ridà le parole a `bare`; un tocco, e intanto non si scrive |
| tastiera vocale | niente | quella di Whisper scrive nel campo di `bare` e ridà la tastiera di prima |
| myCar legato con `BIND_INCLUDE_CAPABILITIES` | una riga `<queries>` | registra per `bare` finché `bare` è sullo schermo, ma **senza pallino verde** |
| Home Assistant via Plancia | il microfono in Plancia | 3 frasi su 5, 2 s dopo la fine |
| un riconoscitore dentro myGlass | microfono, libreria nativa, 100-650 MB | scartato |

Il pallino che manca esclude il legame diretto con myCar: ascoltare senza che Android lo dica non è pulito, e Android può
chiuderlo. myCar dia le sue orecchie come `RecognitionService`: pallino, ogni app, nessuna riga in più in myGlass. Un
riconoscitore deve vedere chi lo chiama (`<queries>`; Whisper e Sayboard hanno `QUERY_ALL_PACKAGES`).

I riconoscitori: **myCar** (Parakeet v3, 640 MB, CC BY 4.0) solo a frase finita; sul telefono i suoi modelli si caricano in
8-13 s e restano caricati solo se c'è memoria; la build F-Droid è senza voce. **Whisper** (MIT) solo a frase finita, small 307 MB o base 108
MB. **Sayboard** (Vosk, GPL-3) dà parole a metà, non provato. **Transcribro** solo inglese. **GrapheneOS** non ne ha uno suo
(Speech Services 3 legge soltanto). Il riconoscimento si sceglie nelle Impostazioni di Android, non da un'app.

## 3. Chi capisce

Oggi la ricerca (0.9.0) non trova «dov'è [nome]», «accendi la luce in cucina», «attiva un timer di dieci minuti»: una parola
che non sta in un nome fa sparire la riga. «metti la sveglia alle sette» diventa un **impegno** sbagliato, e «Dentista martedì
alle 15.» uno che si chiama «Dentista.». Servono quattro regole pure, con test, come `Written.kt`, buone anche per chi scrive:

1. «dov'è / dove si trova / dove sta X», e «dove X», come lo scrivono Whisper e Home Assistant → X tra le persone (Plancia dà
   già dove sono);
2. «accendi / spegni / apri / chiudi X» → X tra le cose di casa, col tasto di quel verbo in evidenza;
3. «timer di 10 (o dieci) minuti» → la riga «Timer 10:00 · Orologio»;
4. «sveglia alle 7», «svegliami alle 7» → «Sveglia 7:00 · Orologio», e la scheda dell'impegno non viene.

**Home Assistant non serve**: con le frasi scritte ha acceso la luce da solo, i timer «non sono supportati su questo
dispositivo», la sveglia e il dentista non li capisce; quello che fa bene myGlass lo fa già con l'elenco di Plancia, e
mandargli la frase romperebbe la regola della porta («A source never receives a query»). **Timer e sveglia li mette
l'orologio** (`ACTION_SET_TIMER`, `ACTION_SET_ALARM`) con un tocco sulla riga: quello di Android, come quello di GrapheneOS, vuole
`SET_ALARM` e poi parte da solo; Fossify Clock parte senza permessi; Clock You chiede sempre conferma.

## 4. Cosa vede l'utente

- Si tocca Cerca: tutto come oggi. La voce è spenta all'inizio; si accende tra le scelte della ricerca, e allora Android chiede
  il microfono. Chi aggiorna non trova domande.
- Accesa, nel campo c'è il segno del microfono: toccato, ascolta una frase. «Ascolta appena apro Cerca» (spenta all'inizio) lo
  fa da solo: è quello che chiedi.
- Mentre ascolta, il segno prende l'accento e respira con la voce (solo nel disegno, niente si sposta), il campo vuoto dice «Ti
  ascolto», e Android mostra il pallino verde. Finita la frase, le parole sono nel campo come scritte e la ricerca risponde.
- La scelta dice dove va la voce: «Tocca il microfono nella ricerca, e parla. Ascolta con Whisper», e sotto «Il suono va solo a
  Whisper, una frase alla volta, e myGlass non lo tiene.»; il segno, a chi si fa leggere lo schermo, dice «Parla». Va a
  quell'app solo dopo il tocco sul segno, o con la scelta accesa. Il nome si sa senza permessi: l'elenco dei riconoscimenti lo
  legge anche `bare`, quello scelto sta in `voice_recognition_service`, che Android lascia leggere (`@Readable` in
  `Settings.java`); dove non lo dice, è l'unico che c'è (`recognition` in `search/Hearing.kt`).
- Se scrivi, smette e vale quello che scrivi. Nel silenzio smette dopo qualche secondo, senza dire niente. Il rumore diventa
  testo come un altro, si cancella con la ×. Uscendo dalla ricerca smette.
- Dopo una frase non parte niente da solo: la riga giusta è la prima, la fa un tocco o Vai. Una parola capita male non fa danni.
- Niente nel log di quello che si dice, niente su disco oltre a quello che la ricerca già ricorda; dello spazio privato chiuso
  niente, come sempre.

## 5. «Assistente digitale» di Android

Basta un'attività per `ACTION_ASSIST`: Android la offre tra gli assistenti, e chi la sceglie la apre col gesto dell'assistente
(l'angolo in basso, o Home o il tasto di accensione tenuti premuti). Provato: un'app con solo quella prende il ruolo, il tasto
dell'assistente la apre dicendo quale app c'era sotto, e il ruolo non dà permessi. Per myGlass: da qualunque app, la ricerca che
ascolta. Si fa dopo la voce nella ricerca.

## 6. I permessi

1. **Microfono** (`RECORD_AUDIO`, Android lo chiede). «Per la voce nella ricerca myGlass deve usare il microfono. È spenta finché
   non accendi "Voce", e allora Android ti chiede il permesso. Ascolta solo con la ricerca aperta, una frase alla volta; il suono
   va solo al riconoscimento che hai scelto nel telefono, e myGlass non lo tiene né lo manda altrove. Va bene?» Senza: la
   tastiera vocale, o il segno nel campo che apre la finestrella; niente ascolto da solo.
2. **Sveglie** (`com.android.alarm.permission.SET_ALARM`, normale: nessuna domanda a chi installa). «Per mettere timer e sveglie
   con l'orologio di GrapheneOS myGlass deve dichiarare "impostare una sveglia", che non permette altro. Va bene?» Senza: Fossify
   Clock e Clock You funzionano lo stesso; l'orologio di GrapheneOS si apre soltanto.
3. Non permessi, ma righe di `apk_guard.txt`: `<queries>` per il riconoscimento, gli orologi e la pagina della voce di Android.

## 7. I passi

1. **La testa** (nessun permesso, può uscire prima): le quattro regole, con test sulle frasi come le scrivono Whisper e myCar;
   le righe Timer e Sveglia che dicono quale orologio.
2. **La voce**: un file solo parla con `SpeechRecognizer` (come `Web.kt` con la rete), le regole dell'ascolto in un file puro con
   test, la scelta, il segno, i testi in `values/` e `values-it/`, `ricerca.md`, `apk_guard.txt`, le foto all'`estetica`. Fatto
   nel ramo `feature/voice-ears`: `search/Ears.kt`, `search/Hearing.kt` (`HearingTest`), `search/Voice.kt`, «Come cerchi» in
   `ui/HowYouSearch.kt`; com'è adesso in `.claude/note/ricerca-voce.md`.
3. **Le prove**: nella Preview un riconoscitore finto (come `TryRecognizer`) scelto con `adb`, che dà parole a metà e finali
   senza sentire niente; il microfono vero solo nell'emulatore con la finestra (quello senza non sente). Fatto: sono le orecchie
   dell'amica (`tools/friend`, `Hears.kt`), nei gruppi `voice`, `voice-more` e `voice-seen` (`prove-controlli.md`), verdi con
   Android 15 e 17 il 29 dicembre 2026. Il microfono vero e Whisper su un telefono restano da provare.
4. **myCar**, nel suo ramo: le sue orecchie come `RecognitionService`.

Fuori: la parola per svegliarlo («Ehi…», solo app di sistema), l'ascolto fuori dalla ricerca, le risposte a voce, le frasi a
Home Assistant, quello che parte da solo, un riconoscitore in myGlass, il legame diretto con myCar; l'assistente digitale dopo.

## 2. Le prove

Ramo `ci/try-voice`, risultati su `ci/try-voice-out` in `run-<numero>/`: `run.txt`, il log di ogni passo, le foto. Le frasi
(«attiva un timer di dieci minuti», «dov'è [nome]», «accendi la luce in cucina», «dentista martedì alle quindici», «metti la
sveglia alle sette») le dicono Piper (`it_IT-paola-medium`) ed espeak-ng; all'emulatore arrivano dal microfono, via PulseAudio.

**Il microfono e i permessi** (Android 15, corse 5 e 8):

- `bare` chiede col `SpeechRecognizer` il servizio scelto, o uno per nome, anche con `EXTRA_AUDIO_SOURCE`: errore 9 «permessi
  insufficienti» («#startListening received from a caller without permission android.permission.RECORD_AUDIO»); con Whisper
  lo stesso. Whisper con `EXTRA_AUDIO_SOURCE`: «not supported», errore 5.
- Il servizio di `ears` legato da `bare` con `BIND_INCLUDE_CAPABILITIES` registra, non silenziato; senza quel segno, o con `bare`
  dietro, o col microfono spento dalle impostazioni rapide, audioserver lo silenzia («App op 27 missing, silencing record»).
  Il pallino verde in alto c'è quando `ears` ascolta da sé, quando ascolta la tastiera o il servizio di Whisper, e non c'è
  mai per il servizio legato (foto `a0-mine`, `a1-bound`, `c-keyboard` nelle corse 5 e 8, `c-small-p1` nella 5). Col microfono spento, un'app sullo schermo
  fa uscire «Unblock device microphone?»; per il servizio legato Android scrive «The user will not be informed».
- Un riconoscitore che non vede chi lo chiama risponde errore 9 anche a chi ha il microfono («voicetry.client not found from
  10148»); con `<queries>` ascolta, chiesto per nome o scelto.

**Whisper** 4.0, compilato dal sorgente, modelli controllati (corsa 8, emulatore con la finestra): small scrive «attiva un timer
di 10 minuti», «Dove [nome]?», «Accendi la luce in cucina.», «Dentista martedielle 15», «Mettilas Vialesete»; espeak «A gente a
ucce in cucchia.»; la frase 33-35 s dopo la domanda, 29-30 s di trascrizione. Base: «Dove [nome storpiato]?», «Dentista Marte di alle 15»,
13-15 s; tre volte il suono non è arrivato (errore 6 dopo 30 s): il microfono dell'emulatore è incerto e satura. Finestrella e
tastiera (small): «Dove [nome]?» nel campo di `bare`, 34 s. Nel silenzio Whisper ascolta 30 s e dà errore 6.

**myCar** (sherpa-onnx 2.0.4 sul runner, 4 core, corsa 5): Parakeet caricato in 1,7 s, 656 MB (picco 771); Piper, cinque su
cinque: «Attiva un timer di dieci minuti.», «Dov'è [nome]?», «Accendi la luce in cucina.», «Dentista martedì alle quindici?»,
«Metti la sveglia alle sette.», 0,23-0,41 s ciascuna; espeak due su cinque. Dal `CLAUDE.md` di myCar: modelli caricati in 8-13 s
sul telefono, margini di `SpeechRoom`, una caduta con Android 17 un secondo dopo l'inizio del caricamento di questo modello.

**Home Assistant** 2026.12.3 in Docker (corsa 6). Scritte, `conversation/process`: «dov'è [nome]» → «[nome] è in unknown»
(nessun telefono la seguiva); «accendi la luce in cucina» → «Ho acceso le luci in cucina», e la luce si è accesa; «attiva /
imposta un timer di dieci minuti» → «Mi dispiace, i timer non sono supportati su questo dispositivo»; «metti la sveglia alle
sette» → «non conosco nessun dispositivo chiamato sette»; «svegliami alle sette», il dentista → «non ho capito». Dette (pipeline
da `stt`, faster-whisper small int8 in Wyoming): «Attiva un timer di 10 minuti.», «Dove [nome]?», «Accendi la luce in
cucina.», «Dentista martedì alle 15.», «Mettilas vi alle sete.», 1,7-2,1 s dopo la fine.

**La ricerca della 0.9.0** (`try/v0.9.0-both` c25da302, `VoicePhrasesTest.kt`, corsa 5), casa con «Luce cucina» e «Plafoniera»
in Cucina, la persona [nome], un contatto [nome], l'Orologio con «Nuova sveglia» e «Avvia timer», lunedì 28 alle 10:
le prime tre frasi niente; il dentista «Nuovo impegno» martedì 29 alle 15; la sveglia «Nuovo impegno» «metti la sveglia» martedì
alle 7. «[nome]» trova persona e contatto, «luce in cucina» le due luci, «timer» e «sveglia» le azioni dell'Orologio.

**Orologi** (corsa 5 e 8): l'orologio di Android senza `SET_ALARM` «Permission Denial»; con, timer avviato senza aprirsi, sveglia
delle 7 creata, e senza `EXTRA_SKIP_UI` si apre sul timer. Fossify Clock 1.6.0 senza permessi: «Timer for VoiceTry is running».
Clock You 13.0: «Start timer? Duration: 10:00», e la sveglia da salvare. **Assistente**: `bare` col ruolo; il tasto
dell'assistente la apre con `ASSIST_PACKAGE`, `ASSIST_UID`, `ASSIST_CONTEXT`; Home tenuto premuto, con la navigazione a gesti,
niente; nessun permesso col ruolo.

**Le corse**: 5 ([52249095860](https://github.com/SirioNero/myGlass/actions/runs/52249095860)) tutto, ma l'emulatore senza
finestra non sente: il suo PulseAudio è finto (`audio/paaudio-headless-impl.c` di `external/qemu`), e Android 17 non ha finito;
6 ([52249904467](https://github.com/SirioNero/myGlass/actions/runs/52249904467)) Home Assistant; 7 e 9 pubblicano; 8
([52255716993](https://github.com/SirioNero/myGlass/actions/runs/52255716993)) l'emulatore con la finestra (Xvfb). Con Android
17, nella 8, system_server è caduto otto volte in 25 minuti nella grafica dell'emulatore (`GoldfishMapper::readFromHost`,
«hasReadColorBufferDma»), e l'ho fermato: vale solo che un'app sullo schermo sente, che il servizio legato senza il segno o col
microfono spento è silenziato come con Android 15, e che il riconoscimento scelto ascolta per `client`.

**Cosa vale il tempo dell'emulatore**: poco. È un x86_64 con KVM su 4 core, senza grafica vera; Whisper passa sempre 30 s di
audio, qualunque sia la frase, e lo stesso modello small sul runner, fuori dall'emulatore (faster-whisper, in Home Assistant),
scrive in 2 s invece di 30. Dice cosa scrive, che le strade funzionano e cosa Android permette; quanto ci mette un telefono:
non verificato.

**Non provato**: un telefono vero, GrapheneOS, i suoi gesti e il nome delle sue pagine; il pallino, Whisper, gli orologi e
l'assistente con Android 17; Sayboard e le parole a metà;
myCar come `RecognitionService` (non esiste); i timer di Home Assistant con un altoparlante; la fluidità.

## Fonti

- Android: [`SpeechRecognizer`](https://developer.android.com/reference/android/speech/SpeechRecognizer),
  [`AlarmClock`](https://developer.android.com/reference/android/provider/AlarmClock),
  [`BIND_INCLUDE_CAPABILITIES`](https://developer.android.com/reference/android/content/Context#BIND_INCLUDE_CAPABILITIES),
  [ruoli](https://source.android.com/docs/core/permissions/android-roles),
  [assistente](https://developer.android.com/training/articles/assistant); il codice di
  [frameworks/base](https://github.com/aosp-mirror/platform_frameworks_base) (1cdfff55: `RecognitionService.java`,
  `SpeechRecognitionManagerServiceImpl.java`, `RemoteSpeechRecognitionService.java`) e di
  [external/qemu](https://github.com/aosp-mirror/platform_external_qemu) (emu-master-dev, ae9d18d).
- Riconoscitori: [Whisper](https://github.com/woheller69/whisperIME) (V4.0, 7b12ff4), i suoi
  [modelli](https://huggingface.co/DocWolle/whisper_tflite_models); [Sayboard](https://github.com/ElishaAz/Sayboard) (0f1ee18);
  [Transcribro](https://github.com/soupslurpr/Transcribro) (c5f159e); [Voxscribe](https://codeberg.org/y20k/voxscribe);
  [Scrib](https://github.com/23rd/Scrib); [Kõnele](https://github.com/Kaljurand/K6nele); Parakeet in
  [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models); la voce di
  [Piper](https://huggingface.co/rhasspy/piper-voices); l'indice di F-Droid del 26 dicembre (corsa 5, `prep/fdroid.txt`).
  GrapheneOS Speech Services: [versione 3](https://discuss.grapheneos.org/d/36408-grapheneos-speech-services-version-3-released),
  [«solo text-to-speech»](https://discuss.grapheneos.org/d/36450-speech-services-v3-microphone-permission-not-appearing-in-permission-list)
  (letti dai riassunti della ricerca: il forum non si apre da qui).
- Orologi: [DeskClock di GrapheneOS](https://github.com/GrapheneOS/platform_packages_apps_DeskClock) (7e04cd4),
  [Fossify Clock](https://github.com/FossifyOrg/Clock) (f4ea4ce), [Clock You](https://github.com/you-apps/ClockYou) (1f76e30).
- Home Assistant: [intents](https://github.com/home-assistant/intents) (2c3c72b), `ghcr.io/home-assistant/home-assistant:stable`,
  `rhasspy/wyoming-whisper`. Il gesto di un assistente qualunque:
  [Android Authority](https://www.androidauthority.com/set-meta-ai-default-digital-assistant-android-3582776).
