# Compito: quello che le app chiedono di mettere sulla Home (per la 0.4.0)

Sei lo sviluppatore di myGlass. Leggi prima
`.claude/compiti/comune.md` (regole comuni), `CLAUDE.md` (tutto: regole, com'è fatto,
Build) e `.claude/agents/sviluppo.md`.

- Ramo: `feature/pins`, da `origin/main` quando le cartelle ci sono dentro. Lavori nel tuo worktree, solo su quel ramo.
- Tuoi: `apps/*`, `guest/Guests.kt` e `guest/Guest.kt` per i widget chiesti da un'app, `search/*` per il punto 7, il manifest
  (solo l'activity nuova), `Backup.kt` e `MainActivity.kt` solo dove leggono la chiave di un'app, file nuovi, `home/TileMenu.kt` e quello che serve negli altri file di `home/`. La versione, il README, `ui/LookScreen.kt`, le
  costanti della griglia (`COLS`, `ROWS`, `DOCK`) no: ci lavora un altro agente, su `feature/home-shape`.

## Perché

Con myGlass come Home, "Aggiungi a schermata Home" non fa niente: né per un sito o una web app di Vanadium (su GrapheneOS
le web app passano da lì), né per una conversazione, un contatto, una nota, una cartella di un'app di file. Android chiede
alla Home predefinita di confermare, e da noi non c'è nessuno che risponda: `isRequestPinShortcutSupported()` dice di no,
e molte app non mostrano nemmeno la voce. Lo stesso per i widget che un'app propone da sé (`requestPinAppWidget`). Il
launcher di serie li ha tutti e due; l'utente viene da lì e ha detto che myGlass è "tanto più limitante".

## Cosa dice Android (letto in `LauncherApps.java` di GrapheneOS 17-qpr2)

- Un'activity con `android.content.pm.action.CONFIRM_PIN_SHORTCUT` e una con `…CONFIRM_PIN_APPWIDGET` (può essere la
  stessa); `LauncherApps.getPinItemRequest(intent)`; tipo, `shortcutInfo` o `getAppWidgetProviderInfo(context)`, `isValid`.
  Si accetta una volta sola: `accept()` per una scorciatoia, `accept(bundle con EXTRA_APPWIDGET_ID)` per un widget. Se la
  scorciatoia è già fissata si accetta lo stesso, e nasce un'altra icona.
- `pinShortcuts(pacchetto, id, profilo)` dice ad Android TUTTE quelle che questa Home tiene di quel pacchetto: togliendo
  l'ultima icona di una bisogna ridirgli le altre, se no l'app crede che ci sia ancora.
- Si leggono con `ShortcutQuery` e `FLAG_MATCH_PINNED`, si avviano con `startShortcut`, cambiano con `onShortcutsChanged`.
  Tutto solo mentre myGlass è la Home predefinita (`hasShortcutHostPermission`): quando non lo è le icone restano dove
  sono, col nome e il disegno che avevano.
- Una scorciatoia può essere spenta dall'app (`isEnabled`, `disabledMessage`): l'icona resta, spenta, e un tocco dice perché.

## Cosa deve vedere e poter fare

1. **Un'app chiede.** Sopra l'app che chiede sale dal basso un pannello di vetro del tema: l'icona com'è sulla Home, il
   nome, da che app viene, "Aggiungi" e "Annulla". Con "Aggiungi" va nel primo posto libero dalla pagina che la Home ha
   davanti in poi, il pannello scende e si resta nell'app che ha chiesto. Tornando sulla Home si vede dov'è (come già fa per
   un'app aggiunta dall'elenco). Fuori dal pannello, Indietro: annullato, e non resta niente.
2. **Sulla Home** è un'icona come le altre, nella forma e nello stile scelti (anche di vetro), col nome sotto e un
   distintivo piccolo dell'app da cui viene: bello, non un adesivo. Guarda com'è una web app: la sua icona è tutto, il
   distintivo deve disturbare poco.
3. **Un tocco** la apre, dal rettangolo della sua icona come un'app. Tenuta premuta: il menu, con l'app da cui viene
   ("Informazioni" su di lei), sposta, togli, modifica.
4. **Dappertutto dove sta un'app**: nel dock, nelle cartelle (una cartella si può fare anche con una scorciatoia).
5. **Le azioni di un'app** (tenendola premuta): hanno la loro icona, e tenute premute vanno in mano, da mettere sulla
   Home, nel dock o in una cartella, come nel launcher di serie. Per TalkBack una voce che fa lo stesso.
6. **Un widget chiesto da un'app**: lo stesso pannello, con l'anteprima e quante celle prende; "Aggiungi" passa per la
   domanda di Android e per le impostazioni del widget come dalla pagina Widget (`Guests`), e solo alla fine si accetta.
7. **La ricerca** trova per nome quelle fissate, web app comprese, tra le app o le azioni: scegli tu dove si legge meglio.

## Dati

- Una scorciatoia deve poter stare dove sta un'app: in un riquadro, nel dock, in una cartella. Pensa a una forma della
  chiave (`AppEntry.key`) che la dica, così il resto della Home non la distingue; e guarda tutti i punti che dalla chiave
  ricavano il pacchetto, il profilo o l'activity (`owner`, `follow`, `following`, `Backup`, `Apps.launch`, "aperte di più").
- `settings.json` di tutte le versioni pubblicate si rilegge intero. Una versione vecchia che ne trova una non deve perdere
  il resto della Home: guarda cosa farebbe la 0.3.0 e scrivilo.
- "Tutto in un file" su un altro telefono: Android lì quelle scorciatoie non le ha, e una web app non si può rifare da sé.
  Niente buchi: contate tra quello che manca, e la risposta dice che si rimettono dall'app.
- Un'app disinstallata porta via le sue; un'app che toglie una scorciatoia anche; un profilo chiuso no.

## Prestazioni

Come nel resto dell'app ("Perché mentre qualcosa si muove…"): icone lette e preparate fuori dal thread principale e tenute;
il distintivo fa parte del disegno dell'icona, non un nodo in più; niente ricomposizione della Home mentre si muove.

## Prove

- Test puri per ogni regola. Build verde sul ramo.
- Preview della release, un gruppo nuovo `pins`: nell'emulatore chi chiede c'è (la scheda di un contatto in Contatti ha
  "Crea scorciatoia"; per un widget cerca tra le app di Android, e se non c'è nessuno dillo). Controlli: accettata sta
  sulla Home e apre quel contatto; annullata non resta niente; in una cartella e nel dock; resta dopo un force-stop e dopo
  un aggiornamento; tolta, Android non la conta più (`dumpsys shortcut`); un'azione dal menu di un'app portata sulla
  Home. Foto del pannello e della Home su Chiaro, Scuro, Carta e Monokai, icone colorate e di vetro. Solo il tuo gruppo
  mentre lavori, tutta la corsa una volta alla fine (Android 15), e il tuo gruppo anche con `inputs[api]=37.0`.
- **Guarda le foto con Read**, una per una, con l'occhio di chi deve dire "è meglio del launcher di prima".
- Aggiorna `CLAUDE.md`; togli dai prossimi passi quello che hai fatto.

## Come lavorare

Commit piccoli, uno per modifica logica, e push quando compila. Se una scelta di design è dubbia scegli tu la più semplice
che resta bella, e scrivila nel resoconto. Se trovi un difetto fuori dal compito non correggerlo: segnalalo.

Consegna: ramo e commit; cosa è cambiato, file per file in una riga; corse di Actions coi loro esiti; quali foto
guardare; cosa non hai potuto provare e cosa va provato sul telefono vero.
