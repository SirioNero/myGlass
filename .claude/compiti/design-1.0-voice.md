# La voce nella ricerca, per la 1.0.0 (28 dicembre 2026)

In corso: la strada, le prove e i fatti arrivano qui man mano. Le prove nell'emulatore sono sul ramo `ci/try-voice`.

## Fatti già letti nel codice (da provare nell'emulatore)

- `SpeechRecognizer` di un'altra app: Android controlla che chi chiede abbia `RECORD_AUDIO` anche lui, sempre, anche con
  `EXTRA_AUDIO_SOURCE` (`RecognitionService.dispatchStartListening` → `checkPermissionAndStartDataDelivery` sulla catena di
  attribuzione). Quindi myGlass, per usare un servizio di riconoscimento, chiederebbe il microfono.
- Il servizio di riconoscimento scelto in Impostazioni (o di sistema) è legato da Android con `BIND_INCLUDE_CAPABILITIES`: può
  ascoltare mentre chi chiede è in primo piano. Uno scelto a mano col suo nome no (`RemoteSpeechRecognitionService`,
  `checkPrivilege`).
- Whisper di woheller69 (MIT, F-Droid): il servizio ha `android:permission="android.permission.RECORD_AUDIO"`, non legge
  `EXTRA_AUDIO_SOURCE`, dà solo la frase finita (niente parole mentre si parla), carica il modello a ogni frase; il modello
  multilingue piccolo pesa 307 MB, il base 108 MB, scaricati da Hugging Face. Ha anche la finestrella
  `RECOGNIZE_SPEECH`, che non chiede niente a chi la apre.
- `BIND_INCLUDE_CAPABILITIES` da un'app in primo piano passa il microfono al servizio legato (`OomAdjuster`): è la strada
  per far ascoltare myCar mentre la ricerca di myGlass è aperta.
- Orologi: Fossify Clock e Clock You prendono `SET_TIMER` e `SET_ALARM` senza chiedere nessun permesso; l'orologio di
  GrapheneOS (DeskClock) vuole `com.android.alarm.permission.SET_ALARM` (normale, dato all'installazione, ma è una riga in più
  nel manifest). Fossify avvia il timer da solo solo con `EXTRA_SKIP_UI`.

1. Chi ascolta
2. La prova nell'emulatore
3. Chi capisce
4. Cosa vede l'utente
5. «Assistente digitale» di Android
6. I permessi
7. I passi della 1.0.0
