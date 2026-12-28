# La voce nella ricerca, per la 1.0.0 (28 dicembre 2026)

In corso: le prove nell'emulatore girano sul ramo `ci/try-voice` (risultati su `ci/try-voice-out`); qui arrivano man mano.

## 1. Chi ascolta (in scrittura)

**myCar** (Parakeet TDT 0.6B v3 int8, 640 MB, CC BY 4.0, sherpa-onnx 2.0.4), provato sul computer delle prove (4 core x86,
corsa 5, job `host`): caricato in 1,7 s, memoria da 34 a 656 MB (picco 771 MB); ogni frase scritta in 0,23-0,41 s, a frase
finita. Con la voce di Piper le cinque frasi giuste, con la punteggiatura: «Attiva un timer di dieci minuti.», «Dov'è
Caterina?», «Accendi la luce in cucina.», «Dentista martedì alle quindici?», «Metti la sveglia alle sette.». Con la voce di
espeak (robotica) due su cinque. Sul telefono myCar dice di sé: niente parole a metà in italiano (solo la frase finita),
modelli caricati in 8-13 s da zero, i margini di memoria di `SpeechRoom`, il modello grande tolto appena finisce il viaggio, e
la build di F-Droid senza voce.

## 3. Chi capisce: la ricerca di oggi e quello che le manca

Quello che la ricerca della 0.9.0 (`try/v0.9.0-both`, c25da302) fa delle frasi, scritte come le scrive un riconoscitore: le sue
regole vere, chiamate da una prova (`voice/today/VoicePhrasesTest.kt` sul ramo `ci/try-voice`, corsa 4, job `today`), con in
casa «Luce cucina» e «Plafoniera» nella stanza Cucina, la persona Caterina, il contatto Caterina Bianchi, l'app Orologio con le
azioni «Nuova sveglia» e «Avvia timer» (nomi d'esempio), lunedì 28 dicembre alle 10.

| Detto | Oggi trova | Senza le parole di chi parla |
|---|---|---|
| «attiva un timer di dieci minuti» | niente | «timer»: l'azione «Avvia timer» (senza i 10 minuti) |
| «dov'è Caterina» | niente | «Caterina»: la persona di casa e il contatto |
| «accendi la luce in cucina» | niente | «luce in cucina»: le due luci della cucina, coi loro tasti |
| «dentista martedì alle quindici» | la scheda «Nuovo impegno»: dentista, martedì 29, 15:00 | — |
| «metti la sveglia alle sette» | **sbagliato**: la scheda «Nuovo impegno» «metti la sveglia», martedì 29 alle 7:00 | «sveglia»: l'azione «Nuova sveglia» |

E con la punteggiatura che i riconoscitori mettono: «Dentista martedì alle 15.» dà un impegno che si chiama «Dentista.».

**Home Assistant** 2026.12.3 in Docker (corsa 6, job `host`), con le frasi scritte (`conversation/process`, come le
manderebbe Plancia): «dov'è Caterina» → «Caterina è in unknown» (la persona non aveva un telefono che la segue); «accendi la
luce in cucina» → «Ho acceso le luci in cucina», **e la luce si è accesa da sola**; «attiva / imposta un timer di dieci
minuti» → «Mi dispiace, i timer non sono supportati su questo dispositivo»; «metti la sveglia alle sette» → «non conosco
nessun dispositivo chiamato sette»; «svegliami alle sette» e «dentista martedì alle quindici» → «non ho capito». Con la voce
(pipeline da `stt`, faster-whisper small int8 in Wyoming, sullo stesso computer): la frase scritta 1,7-2,1 s dopo la fine
dell'audio, giuste tre su cinque con Piper («Dove Caterina?», «Mettilas vi alle sete.» sbagliate).

## Fatti letti nel codice

- `SpeechRecognizer` di un'altra app: Android controlla che chi chiede abbia `RECORD_AUDIO` anche lui, sempre, anche con
  `EXTRA_AUDIO_SOURCE` (`RecognitionService.dispatchStartListening` → `checkPermissionAndStartDataDelivery`).
- Il servizio scelto in Impostazioni, quello on-device e uno preinstallato sono legati da Android con
  `BIND_INCLUDE_CAPABILITIES | BIND_FOREGROUND_SERVICE`; uno chiesto col suo nome no (`SpeechRecognitionManagerServiceImpl.checkPrivilege`).
- Whisper di woheller69 (4.0 su GitHub, 3.9 su F-Droid, MIT): il servizio vuole `RECORD_AUDIO` da chi lo chiama, non legge
  `EXTRA_AUDIO_SOURCE`, dà solo la frase finita, carica il modello a ogni frase. La finestrella (`RECOGNIZE_SPEECH`) e la
  tastiera (sottotipo «voice», modo automatico) non chiedono niente all'app del campo.
- Orologi: Fossify Clock e Clock You prendono `SET_TIMER` e `SET_ALARM` senza permesso; l'orologio di GrapheneOS (DeskClock)
  vuole `com.android.alarm.permission.SET_ALARM` (normale: dato all'installazione, senza domanda).
- Sayboard (Vosk, GPL-3): il suo servizio dà le parole a metà (`partialResults`); non provato.
