# Verso la 0.9.0 (dal 27 dicembre 2026)

## Cosa ha chiesto l'utente

Il 27 dicembre, alle 19:12 UTC: «Per la 0.9. Quello che scrivo può tramutarsi in una nota o appuntamento del calendario (questo se non è già
previsto sulla 0.8). Da quale app meglio partire per le note? Deve essere qualcosa di sincronizzabile.. Oppure se semplicemente HA lo
permette la scrive lì grazie a Plancia».

Nella 0.8.0 gli impegni si leggono soltanto: scriverli è di questa.

## La strada consigliata all'utente

Finché non dice altro si va così.

### Una nota: in Home Assistant, con Plancia

Home Assistant ha gli elenchi di cose da fare (`todo`), che si vedono da ogni telefono e computer che apre la sua casa: è già sincronizzato, e non
serve un'altra app né un altro account. `todo.add_item` aggiunge una voce, con descrizione e scadenza dove l'elenco le sa tenere
(home-assistant.io/actions/todo.add_item). Gli elenchi vengono da «Elenco locale» (`local_todo`: se ne fa uno chiamato «Note»), dalla lista della
spesa, da CalDAV (Nextcloud) e da altri. Una voce è una riga con una descrizione: per appunti lunghi non è un quaderno.

Serve un pezzo in Plancia (`door/`): l'utente lo unisce lui, perché ogni push sul suo `main` pubblica.

### Un quaderno vero: l'app di note del telefono

Chi vuole appunti lunghi sceglie l'app una volta, nella pagina Ricerca, e il testo le arriva come quando si condivide (`ACTION_SEND`, `text/plain`), o
con `ACTION_CREATE_NOTE` a chi ha il ruolo delle note (Android 14; il testo in `EXTRA_TEXT`: developer.android.com/guide/components/intents-common).
Aperte, su F-Droid e sincronizzate: **Notesnook** (cifrata, col suo servizio gratuito: niente da preparare) e **Joplin** (cifrata, con Nextcloud,
WebDAV, Dropbox, OneDrive). Da provare davvero prima di dirlo all'utente: che tutte e due prendano un testo condiviso e ne facciano una nota.

### Un impegno: l'app calendario del telefono

`Intent.ACTION_INSERT` su `CalendarContract.Events.CONTENT_URI` apre la pagina di un impegno nuovo già riempita: titolo, inizio, fine, tutto il giorno,
luogo, ripetizione. La persona guarda, sceglie il calendario e salva: si sincronizza come quel calendario. **Nessun permesso**
(developer.android.com/identity/providers/calendar-provider: «doesn't even need to have the WRITE_CALENDAR permission»). Scriverlo senza far vedere
quella pagina vorrebbe `WRITE_CALENDAR`, che l'utente non ha dato. Il calendario di Home Assistant (`calendar.create_event`, dove l'integrazione sa
scrivere) può venire dopo, per la stessa porta.

## Le regole

- Quello che si scrive esce **solo con un tocco sulla riga che dice dove va**: come per il web e per le app di musica. Oggi il patto dice «What is typed
  stays in myGlass» e il README «What you type never reaches Plancia»: si cambiano tutti e due, con questa eccezione detta chiara.
- Mai nel log, mai su disco, in una copia, in un'altra app oltre a quella toccata.
- «Scritta» si dice solo quando chi la riceve ha risposto di sì. Casa irraggiungibile: si dice, il testo resta nel campo, e niente si riprova da solo.
- In Plancia un interruttore suo, spento di partenza («myGlass può scrivere nei tuoi elenchi»); chi chiama si controlla a ogni chiamata, come adesso; un
  testo ha una lunghezza massima; una alla volta; niente nel log. Si scrive solo negli elenchi che Home Assistant dice di saper riempire (`supported_features`).
- Un tocco solo, e si può tornare indietro: «Annulla» toglie la voce appena scritta (`todo.remove_item`).

## I pezzi

Il disegno delle righe e della scelta è in `design-0.9.md`, coi bozzetti sul ramo `design/0.9`.

| Pezzo | Dove | Note |
|---|---|---|
| Le due righe nella ricerca, e la riga che dice com'è andata | `search/`, `ui/SearchScreen.kt` | prima il direttore artistico le disegna: dove stanno, con che segno, quando compaiono («Nuovo impegno» solo se c'è un giorno o un'ora) |
| Il giorno e l'ora scritti a parole | Kotlin puro con test, accanto a `search/Days.kt` della 0.8 | «dentista martedì alle 15», «cena sabato 20:30», «12 gennaio ferie», «riunione domani dalle 9 alle 10», nelle due lingue; quello che resta è il titolo |
| Dove vanno le note | la pagina Ricerca | un elenco di casa, un'app del telefono, o niente |
| La porta di Plancia | `docs/SOURCES.md`, `door/` in Plancia | `lists` (id e nome) e `note` (elenco, testo, descrizione, scadenza); il numero del patto |
| Le prove | l'app amica fa la casa, un'app di note e un calendario | `prove.md` |

## Deciso mentre si fa

- **«venerdì prossimo» è il primo venerdì dopo oggi**, anche se è domani: lo dice la Crusca («giovedì prossimo», detto di mercoledì, è il giorno dopo:
  accademiadellacrusca.it/it/consulenza/prossimo-con-unità-temporali/132). «Venerdì della prossima settimana» è quello della settimana dopo. In inglese
  «next Friday» resta quello della settimana dopo: lì «this» e «next» si distinguono. `feature/written-dates` (3d6a2301) fa ancora il contrario in
  italiano: si corregge prima di fare la riga.
- La riga dice sempre il giorno e l'ora che ha capito, col nome del giorno: chi intendeva un altro lo vede prima di toccare.
- **Chi capisce e chi decide sono due** (dopo la rilettura delle date, 27 dicembre, 22:10). `Written` capisce tutto quello che può, anche un giorno da solo
  («dentista giovedì»), e dice **con che cosa** lo ha capito: un'ora, una data col mese, un giorno della settimana, oggi o domani, «il 12». Se far vedere la scheda lo decide
  `search/Plan.kt`, con la regola del disegno: un'ora o una data col mese. Per un giorno da solo la scheda c'è soltanto quando la prima parola del titolo è di quelle che sono
  sempre un impegno (dentista, visita, riunione, cena, compleanno, palestra, dinner, meeting, birthday…: un elenco corto nelle due lingue, senza quelle che si cercano, come
  «meteo», «orari», «treni», «cinema», «farmacia»). Così «dentista giovedì» ce l'ha, e «meteo domani» no. Quindi in `Written` non si toglie niente per far contenta la scheda.
- La fine c'è sempre: un'ora dopo l'inizio, se non è scritta (`extras`): senza, qualche app calendario ci mette adesso.
- Se capisce l'ora ma nel titolo resta qualcosa che sembra un giorno (un refuso, un giorno corto, un numero da solo), niente: meglio niente che il giorno sbagliato.
- «Volo», «treno», «partenza», «sveglia» (flight, train, alarm) con le 4, le 5, le 6 o le 7 senza altro sono del mattino; per il resto «alle 6» resta il pomeriggio.
- «Nuovo impegno» non compare quando quello che è scritto è tutto il nome di qualcosa di trovato (un'app, una canzone, un contatto): «Saturday in the
  Park» è una canzone.
- La porta di Plancia sa dire «forse scritta» (`sent`: la casa non ha risposto in tempo): disegnata, con tutte le altre risposte, in `design-0.9.md`.
- La porta è riletta (27 dicembre): si può unire dopo una correzione che capita solo con Home Assistant 2023.11 (una nota scritta tornava `no_answer`, e il
  tocco dopo la riscriveva). myGlass tiene anche da sé, per un minuto e in memoria, la riga appena mandata a quell'elenco, e non la rimanda; e tornando da
  Plancia chiede di nuovo `hello`, se no l'interruttore appena acceso si vede dieci minuti dopo.

## Le note su un server Baïkal, provate davvero

28 dicembre, `ci/try-baikal-house` (corse 52244229748 e 52245421884): Home Assistant 2026.12.3, Baïkal 0.10.1 e la porta di Plancia, tutti e tre veri. Una nota
si scrive e si toglie una volta sola, con ogni testo provato: 0,1 s in un elenco piccolo, anche accanto a 3.000 impegni; 1 s in un elenco di 1.500 voci, perché Home
Assistant lo rilegge tutto ogni volta. Meglio quindi un calendario nuovo per le note. Con un Baïkal lento la porta diceva «Forse scritta» quando la nota c'era già: ora la
aspetta per tutto il tempo del comando (`claude/myglass-note`, 915fc04). Con Baïkal spento «Forse scritta» resta, perché Home Assistant dà lo stesso errore nei due casi.

I passi, da dare all'utente insieme alla Plancia nuova:

1. Baïkal (le sue pagine sono in inglese), `http://<indirizzo>/admin/`: «Users and resources» → sulla riga del proprio utente «Calendars» → «+ Add calendar» → in «Calendar
   token ID» `note`, in «Display name» «Note» → spuntare «Todos» → «Save changes».
2. Home Assistant: «Impostazioni» → «Dispositivi e servizi» → «Aggiungi integrazione» → «CalDAV». «URL»: `http://<indirizzo>/dav.php/`, con `/dav.php/` in fondo (senza dice
   «Impossibile connettersi»); utente e password sono quelli dell'utente di Baïkal, non di admin; «Verifica il certificato SSL» si toglie solo se il certificato è fatto in casa.
3. In «Liste di attività» compare «Note». In Plancia si accende «myGlass può scrivere nei tuoi elenchi», e in myGlass, pagina «Ricerca», «Scrivi le note in» → «Note».

Non provato: il telefono (la porta girava senza l'app), quanto ci mette DAVx⁵ a portare una nota sul telefono, un Baïkal su una macchina piccola.

## Le parole di Plancia (da mettere coi ritocchi della sua porta)

Il direttore artistico ha guardato l'interruttore «myGlass può scrivere nei tuoi elenchi» (`claude/myglass-note` in Plancia): sta bene dov'è, uguale agli altri quattro. Le frasi
cambiano così, e le altre sette lingue si rifanno con la frase nuova:

- `door_lists_help`: «Acceso, quello che scrivi nella ricerca di myGlass diventa una voce di un tuo elenco di Home Assistant, e la vede chi apre quell’elenco, ma solo quando tocchi la
  riga col suo nome, e solo quella volta. Subito dopo, “Annulla” in myGlass la toglie dall’elenco; più tardi la togli da lì. Plancia non ne tiene una copia; Home Assistant, come per
  ogni azione, la segna anche nella sua cronologia, che di solito dura 10 giorni. Se un’automazione parte quando si aggiunge una voce, parte anche così. Spento, non arriva niente.
  Funziona da myGlass 0.9 in poi.»
  / “On, what you type in myGlass’s search becomes an item in one of your Home Assistant lists, seen by anyone who opens that list, but only when you touch the line with its name, and
  only that once. Right after, “Undo” in myGlass takes it out of the list; later, remove it there. Plancia keeps no copy of it; Home Assistant, as with every action, also notes it in
  its history, which usually lasts 10 days. If an automation starts when an item is added, it starts this way too. Off, nothing arrives. It works with myGlass 0.9 or later.”
- `door_note_changed`: «nell’elenco era cambiata: non è stata tolta» / “it had changed in the list: not taken back” («ed è rimasta» è falso se nel frattempo è stata spuntata o tolta).
- Il README di Plancia nelle due lingue non promette «da nessun’altra parte»: Plancia non ne tiene una copia, la cronologia di Home Assistant sì.
- Nel patto (`docs/SOURCES.md` su `docs/notes-pact`) la colonna «What myGlass says» è quella delle due tabelle di `design-0.9.md`.

## Da vedere quando le due cose sono insieme (detto da chi ha riletto e guardato la nota, 28 dicembre)

Piccole, vere nel codice di `feature/notes` a e1d914fb, non passate a chi l'ha ritoccata: chi mette insieme le guarda e fa quelle che contano.

- `search/House.kt`, `call`: se le note risultano spente solo nell'`hello` fatto al momento del tocco, il testo parte lo stesso verso Plancia, che dice di no. La nota
  dice che non si manda niente: si controlla `!= Notes.On`, non solo `Notes.None`.
- `JotBox` si fa rileggere da TalkBack a ogni lettera (`liveRegion` sempre): le righe di casa lo chiedono solo dopo un tocco.
- L'app di note scelta tolta mentre la ricerca è aperta: la riga resta, e il tocco non fa niente senza dirlo.
- La pagina Ricerca: con la casa spenta o Plancia non pronta la frase dice di accendere l'interruttore delle note; e «sceglilo qui» compare dove non c'è niente da scegliere.
- `inNotes` rilegge `fdroid.tsv` (251 KB) a ogni apertura della ricerca: lontano dal main thread, ma si può tenere.
- `ricerca-casa.md` dice che su disco non va nessun nome: l'id e il nome dell'elenco scelto stanno in `no_backup/granted.json`, e nelle copie no. Va scritto.
- Mentre si scrive, alla seconda parola la riga arriva e «Mostra risultati dal web» scende di 78 dp: che non sembri un salto, e che non capiti sotto un dito.
- Prima dell'unione i gruppi `search` e `house-board` con la riga nuova non sono corsi.
- App di note vere provate: Notally apre una nota nuova con le parole; Fossify Notes chiede prima dove; Omni Notes fa vedere prima il suo benvenuto. Notesnook e Joplin no.

## Da vedere anche per la 0.9

Quello che la 0.8.0 lascia: in fondo a `release-0.8.md` e in `difetti.md`.
