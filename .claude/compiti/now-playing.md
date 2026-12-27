# Compito: il widget «In riproduzione»

Sei lo sviluppatore di myGlass. Prima `comune.md`, le note `widget.md`, `ricerca-messaggi.md` (l'ascoltatore delle notifiche) e
`vetro.md`, `docs/WIDGETS.md` e `design-0.8.md`: com'è fatto da vedere, le misure e le parole le dice quello. Qui c'è come funziona.

- Ramo `feature/now-playing`, da `main`. Tuoi: `widget/`, un pacchetto nuovo `playing/`, `assets/widgets/`, i loro test, `docs/WIDGETS.md`,
  la nota `widget.md`, un pezzo dell'amica (`tools/friend`) e un gruppo suo della Preview.
- Nessun permesso e nessuna libreria. Il manifest non si tocca.

## Cosa dice Android (letto nei sorgenti di Android 17, non visto su un telefono)

- `MediaSessionManager.getActiveSessions(componente)` dà le sessioni in ordine d'importanza **se il componente è un ascoltatore di
  notifiche permesso** (`MediaSessionService.java` L930-939, L2752-2767): conta il permesso, non che l'ascoltatore sia collegato. Senza:
  `SecurityException`. `addOnActiveSessionsChangedListener` avvisa quando cambiano. Nessuna app viene svegliata.
- Ci sono solo quelle dell'utente che chiede (L454-468): lo spazio privato e il profilo di lavoro no. Va bene così.
- La copertina è un'immagine dentro i metadati, se l'app la mette; o un indirizzo, che può essere `https://`: **un indirizzo non si apre
  mai**. Titolo, artista e copertina li scrive un'altra app: possono mancare, essere enormi, o lanciare un'eccezione a leggerli.

## Le regole

1. **Un widget resta un file di dati.** Entrano nel formato, e valgono in ogni widget: i segnaposto `{track}`, `{artist}`, `{album}` e
   `{player}` (il nome dell'app); una parte `cover`; una parte `button` con `does`: `play` (fa e mostra Pausa o Riproduci), `next`,
   `previous`; la misura `track` per `ring` e `bar`; il tocco `player`, che apre l'app che suona. Un file che usa una parola che questa
   versione non conosce si comporta come oggi (guarda come fa `WidgetSpec` con le altre, e scrivilo in `docs/WIDGETS.md`).
   I nomi definitivi li scegli tu se ce ne sono di più chiari: una volta usciti non si cambiano.
2. **Quale sessione**: la prima che suona; se nessuna suona, quella mostrata per ultima finché c'è, in pausa; se no la prima dell'elenco
   che ha un titolo. Regola pura, con test. Una sessione senza titolo né artista non conta.
3. **Quando si ascolta**: solo se un widget sulla Home (o nell'editor, o nella pagina Widget) ha una di quelle parti, e solo mentre la
   schermata è in vista (`STARTED`, come `rememberLive`). Via dalla Home ci si stacca da tutto e l'immagine si lascia; al ritorno si
   chiede da capo, e finché non risponde resta quello che c'era (niente lampi).
4. **Un punto solo parla con Android** (`playing/Players.kt`), lontano dal main thread per tutto quello che legge un'altra app, con un
   riparo attorno a ognuna: come `Notices`. Il resto è puro.
5. **La copertina** si rimpicciolisce una volta a quanto è grande sullo schermo (mai oltre 512 px per lato), poi l'originale si lascia.
   Una sola alla volta, segnata con `held` (nota `memoria.md`). Arriva sopra il segno di chi non ne ha con la dissolvenza di `Motion`.
6. **Niente si ricompone per il tempo che passa**: `track` è una posizione, una velocità e un momento, letti solo dove si disegna; un
   fotogramma al secondo, e nessuno in pausa o fuori vista. Un brano nuovo ricompone le parti di quel widget e basta (`Count`).
7. **I tasti** hanno 48 dp, la voce per TalkBack, e chiamano `transportControls` della sessione che si vede; il segno cambia quando lo
   dice l'app, non quando si tocca. Un comando che l'app non offre (`PlaybackState.actions`) non ha il tasto acceso.
8. **Senza il permesso** il widget dice cosa manca e un tocco porta alla pagina di Android, con le stesse parole e gli stessi modi della
   ricerca (anche per le impostazioni con limitazioni). Le parole dicono il vero: Android fa vedere cosa suona solo a chi può leggere le
   notifiche; **per questo widget myGlass non ne legge nessuna** (l'ascoltatore resta scollegato se la ricerca e i pallini non lo vogliono).
9. **Riservatezza**: titolo, artista, album, copertina e nome dell'app mai nel log, su disco, in una copia, in una foto del widget
   condiviso. Sulla Home disegnata in piccolo (Aspetto) va bene quello che c'è adesso.
10. **Il vetro solo dove serve**: `ground: auto`, e la regola dei colori che c'è già. Una copertina chiara o scura non cambia la tinta
    delle scritte fuori da lei.

## Prove

- Test puri: quale sessione, i testi mancanti o lunghissimi, la posizione che avanza, cosa offre l'app, il formato (vecchio e nuovo).
- Release, gruppo nuovo `playing`, con l'amica che ha una `MediaSession` di Android (niente librerie): il widget aggiunto dalla pagina
  Widget senza permesso, poi col permesso; titolo, artista, copertina; Pausa e Avanti arrivano all'amica; cambia brano; l'app sparisce;
  un titolo mancante, uno di 10.000 lettere, una copertina enorme, un metadato che non si legge; la Home fuori vista (nessun ascolto);
  il log senza nessuna di quelle parole; `measures` con la musica che va; la memoria prima e dopo.
- Debug: foto sui nove temi, sopra una foto chiara e una scura, in ogni misura del widget, coi caratteri al 200% e a destra-sinistra.
- Poi il direttore artistico.
