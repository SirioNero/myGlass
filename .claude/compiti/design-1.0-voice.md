# La voce nella ricerca, per la 1.0.0 (28 dicembre 2026)

In corso: le prove nell'emulatore girano sul ramo `ci/try-voice` (risultati su `ci/try-voice-out`); qui arrivano man mano.

## La risposta, in breve

(da scrivere quando le prove sono finite)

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

E con la punteggiatura che Whisper mette: «Dentista martedì alle 15.» dà un impegno che si chiama «Dentista.», col punto.

Una parola che non è in un nome fa sparire la riga (`Wanted.missing`: in una frase di più parole ognuna deve esserci). Per questo
la testa che serve è piccola, pura, con test, come `Written.kt`, e vale anche per chi scrive:

- toglie la punteggiatura finale e le parole di chi chiede, e cerca il resto con le regole di sempre: «dov'è / dove si trova /
  dove sta X» → X tra le persone; «accendi / spegni / apri / chiudi X» → X tra le cose di casa, col tasto di quel verbo in
  evidenza, che resta da toccare (la regola della casa non cambia);
- capisce due cose nuove: «timer di 10 minuti» (con «attiva / metti / imposta / avvia», «per», «da») e «sveglia alle 7»
  («metti / imposta la sveglia», «svegliami»), con le parole dei numeri che `Written.kt` ha già; davanti a queste la scheda
  «Nuovo impegno» non viene;
- il resto resta com'è: la scheda del calendario, il web con un tocco.

## 4. Cosa vede l'utente

(in scrittura)

## 5. «Assistente digitale» di Android

(in prova: e-role)

## 6. I permessi

(in scrittura)

## 7. I passi della 1.0.0

(in scrittura)

## Fatti letti nel codice (da provare nell'emulatore)

- `SpeechRecognizer` di un'altra app: Android controlla che chi chiede abbia `RECORD_AUDIO` anche lui, sempre, anche con
  `EXTRA_AUDIO_SOURCE` (`RecognitionService.dispatchStartListening` → `checkPermissionAndStartDataDelivery` sulla catena di
  attribuzione).
- Il servizio scelto in Impostazioni è legato da Android con `BIND_INCLUDE_CAPABILITIES`; uno chiesto col suo nome no
  (`RemoteSpeechRecognitionService`, `checkPrivilege`).
- Whisper di woheller69 (4.0, MIT, F-Droid): il servizio vuole `RECORD_AUDIO` da chi lo chiama, non legge `EXTRA_AUDIO_SOURCE`,
  dà solo la frase finita, carica il modello a ogni frase (multilingue small 307 MB, base 108 MB, da Hugging Face). La sua
  finestrella (`RECOGNIZE_SPEECH`) e la sua tastiera (sottotipo «voice», modo automatico: ascolta appena si apre, scrive, ridà la
  tastiera di prima) non chiedono niente all'app del campo.
- `BIND_INCLUDE_CAPABILITIES` da un'app in primo piano passa il microfono al servizio legato (`OomAdjuster`).
- Orologi: Fossify Clock e Clock You prendono `SET_TIMER` e `SET_ALARM` senza permesso; l'orologio di GrapheneOS (DeskClock)
  vuole `com.android.alarm.permission.SET_ALARM`. Fossify avvia il timer senza aprirsi solo con `EXTRA_SKIP_UI`.
