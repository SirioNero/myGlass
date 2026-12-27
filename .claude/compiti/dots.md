# Compito: i pallini delle notifiche sulle icone

Riletto il 27 dicembre 2026 sul codice della 0.7.0: dove il testo sotto dice un file o una regola, vale questa parte.

Sei lo sviluppatore di myGlass. Prima `comune.md`, le note `ricerca-messaggi.md`, `icone.md`, `cartelle.md`, `elenco.md`,
`scorciatoie.md` e `vetro.md`, e `design-0.8.md`: com'è un pallino, dove sta e quanto è grande lo dice quello.

- Ramo `feature/dots`, da `main`. Nessun permesso e nessuna libreria: l'accesso alle notifiche è quello della ricerca, già approvato
  dall'utente. Il manifest non si tocca: se serve cambiare cosa riceve l'ascoltatore, lo scrivi al coordinatore.
- Tuoi: `notices/` (solo per contare), `apps/AppIcon.kt` e i punti che lo disegnano sulla Home, nel dock, nelle cartelle, nelle raccolte
  e nella A–Z; `Settings.kt` e `ReadSettings.kt` per la scelta; la sua riga in Aspetto, i testi, i test, un gruppo suo della Preview.

**Cosa c'è già.** `notices/Listener.kt` è l'ascoltatore, `Notices.kt` il solo punto che gli parla, `Kept` in `Note.kt` (pura) dice chi le
vuole: `enum class Use { Search }`, e i pallini aggiungono il loro valore. Con nessuno che le vuole Android non ne porta. Tutto quello che
viene da un'altra app si legge in `readEach`.

**Le chiavi.** La chiave di una notifica contiene un'etichetta scelta dalla sua app, che può dire chi scrive: oggi sta in memoria solo
finché la ricerca può guardare tra le notifiche. Coi soli pallini accesi **non si tiene**: per sapere quale se n'è andata basta la sua
impronta con un sale nuovo a ogni avvio. Test: con i soli pallini, in quello che resta non c'è nessuna chiave intera.

**Dove stanno le app adesso, oltre alla Home.** Le raccolte (spente di partenza) hanno icone piccole: il pallino sta sul loro quadratino
come su una cartella. Lo spazio privato: le sue app hanno il pallino solo mentre è aperto; chiuso, niente dice che ne ha.

## Cosa dice Android (letto nei sorgenti di Android 17 e del launcher di serie; non visto su un telefono)

- Il launcher di serie non conta: le notifiche di un canale che non vuole il pallino (`Ranking.canShowBadge()`), i riassunti
  di gruppo, quelle senza titolo né testo, e quelle in corso **solo** nel vecchio canale di serie
  (`notification/NotificationListener.java` r. 311-332 di Launcher3). Il numero di una notifica è quello che dichiara, almeno
  1, e la somma si ferma a 999 (`NotificationKeyData.java` r. 47-52; `dot/DotInfo.kt` r. 27-29).
- Una scorciatoia fissata ha il pallino solo se una notifica porta il suo id di scorciatoia (`popup/PopupDataProvider.java`
  r. 112-137).
- L'utente può spegnere i pallini per tutto il telefono: `notification_badging` in `Settings.Secure`, segnato come leggibile
  dalle app (`Settings.java` r. 12788-12795). Che myGlass lo legga davvero: non verificato. La pagina delle notifiche di
  Android è `android.settings.NOTIFICATION_SETTINGS`, una costante nascosta (r. 2517-2522): che si apra da un'app: non
  verificato.
- L'ascoltatore di myGlass non riceve le notifiche in corso (lo dice il suo manifest, dalla parte 3 della ricerca).
- Leggere un campo fatto male di una notifica lancia un'eccezione che Android non ripara: l'ascoltatore della ricerca legge
  ogni notifica dentro un suo riparo, su un thread suo. Tu conti lì dentro, non accanto.

## Cosa deve vedere e poter fare

1. In Aspetto una scelta, spenta: niente, pallino, pallino col numero. Accenderla senza accesso alle notifiche apre la pagina
   di Android per myGlass, come fa la ricerca; se l'accesso manca la riga lo dice, con le stesse parole (anche quelle sulle
   impostazioni con limitazioni).
2. **Verifica per prima cosa** se `notification_badging` si legge e se la pagina delle notifiche di Android si apre:
   - se sì: quando Android ha i pallini spenti la riga in Aspetto lo dice, e "Apri" porta a quella pagina;
   - se una delle due non va: scrivilo, e la riga dice solo che i pallini seguono anche le impostazioni di Android, con "Apri"
     sulle Impostazioni.
3. Un'app con notifiche ha un pallino sull'angolo dell'icona: sulla Home, nel dock, nell'elenco delle app, e su una cartella
   se ce l'ha una delle sue app. Va via quando le notifiche vanno via. Colore, misura e posto li decide `estetica.md`; se non
   c'è, l'accento del tema, e si deve leggere su ogni forma di icona, anche di vetro. Disegno nostro.
4. **Cosa conta** (regola pura): non le notifiche di un canale che non vuole il pallino, non i riassunti di gruppo, non quelle
   senza titolo né testo. **Quelle in corso non contano mai**: è più stretto del launcher di serie, ed è voluto (un pallino che
   resta per ore non dice niente, e la Home non riceve ogni avanzamento di un download). Il numero: per ogni notifica quello
   che dichiara, almeno 1, fino a 999; sullo schermo oltre 99 è "99+".
5. **Di chi è il pallino**: di un'app, per pacchetto e profilo. **Una scorciatoia fissata** conta solo le notifiche che portano
   il suo id di scorciatoia. **Un sito fissato da un browser non ne ha mai.** Solo le notifiche dei profili di cui myGlass
   mostra le app.
6. Un tocco apre l'app come sempre.
7. **Un ascoltatore solo**, quello della ricerca. Coi soli pallini accesi tiene **solo il conto**: mai testi. Resta collegato
   finché i pallini o "Tra le notifiche" sono accesi; `requestUnbind` solo quando l'utente li spegne tutti e due, e
   `requestRebind` quando ne riaccende uno. Tolto l'accesso: i pallini spariscono e la riga in Aspetto lo dice.

## Prestazioni

Il conto è una mappa in memoria, aggiornata dal thread dell'ascoltatore a ogni notifica che arriva o se ne va: niente immagini,
niente testo. Il pallino fa parte del disegno dell'icona, non è un nodo in più; chi lo disegna legge il conto dove disegna,
così una notifica ridisegna un'icona e non ricompone la Home (`Count`, controllo `measures`). Niente su disco: al riavvio si
richiede ad Android.

## Prove

- Test puri: cosa conta, il numero, "99+", la cartella, la scorciatoia fissata, il sito, il profilo. Build verde.
- Preview della release, nel gruppo che ha posto, con l'app finta di `tools/friend`: la sua notifica mette il pallino sulla
  sua icona sulla Home, nel dock, nell'elenco e su una cartella che la contiene; tolta, va via; con la scelta spenta non c'è;
  una sua scorciatoia fissata ha il pallino solo per la notifica col suo id; con la notifica "avvelenata" myGlass è lo stesso
  processo; `measures` resta `ok` mentre arriva. La scelta nuova va in `CHOSEN`. Foto su Chiaro, Scuro, Carta e Monokai, icone
  colorate e di vetro, per ogni forma. Solo il tuo gruppo mentre lavori, tutta la corsa una volta alla fine.
- **Guarda le foto con Read**: il pallino non deve sembrare un adesivo.
- Aggiorna le note che cambiano (`icone.md`, `ricerca-messaggi.md`) e, se serve, la tabella di `CLAUDE.md`.

## Come lavorare, e consegna

Come negli altri compiti: commit piccoli, push quando compila, la scelta più semplice che resta bella, i difetti fuori dal
compito si segnalano. Consegna: ramo e commit; file per file in una riga; corse coi loro esiti; quali foto guardare; cosa hai
trovato alla "verifica per prima cosa"; cosa non hai provato e cosa va provato sul telefono vero (le app di tutti i giorni).