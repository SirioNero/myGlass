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

## 6. I permessi

(in scrittura)

## 7. I passi della 1.0.0

(in scrittura)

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
