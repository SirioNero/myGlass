# Le giornate piene: il disegno (direttore artistico, 28 dicembre 2026)

Disegnato a grandezza vera sopra la foto scura col tema Chiaro, coi dati della prova con Baïkal (domani 21 impegni). Misure in
dp, lettere in sp; `soft`, `ink`, `accent` sono quelli del tema. Punti: next-1.0 n. 3; after-0.9 n. 1-5, 8, 17, 23-25, 57.

## 1. Chi viene prima (regole da provare)

1. **Il primo** di un giorno è, fra i suoi impegni (`isOn` o `going`), il primo per `byTime` che ha un'ora, non è già cominciato
   su più giorni (regola 2) e non è finito (`until > now`): quello in corso o il prossimo. Ha la scheda (ricerca) e la prima riga
   (Agenda). «domani» del 29: la scheda è «Passeggiata col cane, 07:15 – 07:45», non più «Convegno a Milano».
2. **Nella riga «Tutto il giorno»** vanno quelli `allDay` di quel giorno e quelli `onMoreDays` già cominciati:
   `from < max(now, startOf(giorno))`. La riga c'è solo se il giorno ha un primo (regola 1); se no il giorno è com'è adesso.
3. **Ordine nella riga**: prima quelli di tutto il giorno di un giorno solo (`byTime`, poi `id`), poi quelli di più giorni, da
   quello che finisce prima. La linea di colore è quella del primo della riga.
4. **Più giorni, comincia oggi alle 15:00**: fino alle 15:00 è una riga «15:00» (può essere il primo: scheda «Dalle 15:00»);
   dalle 15:00 entra nella riga. **Finisce oggi alle 15:00**: sta nella riga fino alle 15:00 (aperta, la sua voce dice «Fino alle
   15:00»), poi va fra i passati.
5. **Turno 22:00–06:00**: è della sera in cui comincia (`isOn`). Martedì è la riga «22:00»; mercoledì fino alle 06:00 è il primo di
   «oggi» («Fino alle 06:00»), mai nella riga; dopo, mercoledì non c'è più.
6. **Cambio dell'ora**: ordine, «in corso» e «finito» per istanti; l'ora scritta solo per mostrarla; il giorno va da `startOf(d)` a
   `startOf(d+1)` (23 o 25 ore); quelli di tutto il giorno per data. Prove: il 31/10/2027 un impegno alle 02:45 (ora legale) viene
   prima di uno alle 02:15 (ora solare); il 28/3/2027 ha 23 ore e un impegno di tutto il giorno di quel giorno resta lì.
7. Quando uno comincia o finisce la riga e il primo cambiano da soli (`nextChange` ha già inizi e fini): niente sotto il dito.

_(continua: la riga, le voci di una linea, «impegni» per giorno, l'Agenda per misura, TalkBack, le parole, le due scelte.)_
