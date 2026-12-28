export const meta = {
  name: 'myglass-after-nine',
  description: 'myGlass after the 0.9.0: the page of the search from five screens to what matters first, and the card that finds myCar finished as the art director asked; and beside it what nobody sees but keeps it solid (threads, limits, a note whose search closes); one designs, two write, two read, one looks, then it is mended',
  phases: [
    { title: 'Disegno', detail: 'la pagina «Ricerca» e la scheda, con disegni a grandezza vera' },
    { title: 'Scrivere', detail: 'uno la pagina e la scheda, uno la solidità' },
    { title: 'Rileggere e guardare', detail: 'due il codice, uno le foto' },
    { title: 'Correggere', detail: 'solo se serve' },
  ],
}
const WITH = { model: 'claude-opus-5-5', effort: 'max' }
const S = '@S@'
const BASE = args.base
const PAGE = 'feature/search-page'
const SOLID = 'feature/nine-solid'
const TRAILER = `@TRAILER@`

const REVIEW = {
  type: 'object',
  properties: {
    esito: { type: 'string' },
    daCorreggere: { type: 'array', items: { type: 'object', properties: {
      titolo: { type: 'string' }, dove: { type: 'string' }, caso: { type: 'string' }, correzione: { type: 'string' }, ferma: { type: 'boolean' },
    }, required: ['titolo', 'dove', 'caso', 'correzione', 'ferma'] } },
  },
  required: ['esito', 'daCorreggere'],
}

const common = `Lavori su myGlass (launcher Android, repository pubblico SirioNero/myGlass, clone in /home/user/myGlass). Leggi .claude/compiti/comune.md e seguilo. Rispondi in italiano; codice, commenti e commit in inglese. La 0.9.0 è uscita (\`origin/${BASE}\`, uguale al tag v0.9.0, ferma): si parte da lì, e quello che si fa ora esce dopo. Se il nome di un ramo in locale c'è già (un altro worktree lo tiene), lavora staccato (\`git checkout --detach FETCH_HEAD\`) e spingi con \`git push origin HEAD:refs/heads/<ramo>\`.

**Lavorano intanto altri tre, sui loro rami**: \`feature/voice-words\` (la testa della voce: \`search/Errand.kt\`, \`ClockCard.kt\`, \`Clocks.kt\`, e righe in \`Results.kt\`, \`Search.kt\`, \`Searching.kt\`, \`Groups.kt\`, \`Written.kt\`, \`HouseRow.kt\`, un interruttore «Timer e sveglie» in \`ui/SearchScreen.kt\`), \`feature/full-days\` (gli impegni: \`events/\`, \`widget/Agenda*.kt\`, \`search/Past*.kt\` e le righe degli impegni) e \`feature/page-0.9\` (le due pagine README e le foto). Quei file si toccano solo dove il compito lo dice, con la modifica più piccola: poi i rami si uniscono.

**Per chi è**: l'utente non è un tecnico, usa myGlass sul telefono vero (GrapheneOS, Android 17, 120 Hz, tema Chiaro sopra una foto scura) e la vuole vicina alla linea di iOS, con più stile: pulita, niente vetri dove non servono, «ben rappresentate, non brutte».

**Regole che non si toccano**: nessun permesso nuovo, nessuna dipendenza; quello che uno scrive e i nomi delle persone mai nel log né a un'altra app; ogni testo in \`values/\` e \`values-it/\`; un dito ha 48 dp; una pagina sta su un piano e non ha vetri; l'accento pieno è della sola cosa da fare.`

phase('Disegno')
const design = await agent(`${common}

Leggi le note \`pagine.md\` e \`ricerca.md\`, e di .claude/compiti/after-0.9.md i punti 14, 35-37, 39, 46-48, 60, 62, 66-72. Sei il direttore artistico: sola lettura del codice, scrivi un file solo, \`.claude/compiti/design-search-page.md\` (due pagine, non di più), sul ramo nuovo \`${PAGE}\` da \`origin/${BASE}\`; commit e push, con in fondo:
${TRAILER}

**Due cose.**
1. **La pagina «Ricerca»** oggi è lunga cinque schermate e ha più di sedici interruttori in fila; «Tieni la ricerca» e «Ultime ricerche», che l'utente ha chiesto, stanno nella quinta. Chi la apre deve capire in un'occhiata cosa cerca myGlass, cosa è acceso e cosa vuole un permesso, e arrivare a quello che gli serve senza scorrere tutto. Decidi l'ordine, i gruppi, cosa sta già aperto e cosa dietro una riga che dice com'è messo («6 accese»), con le parole esatte nelle due lingue. Deve avere posto per quello che arriva: l'interruttore «Timer e sveglie» (dal ramo della voce) e, con la 1.0, la voce (un interruttore e due scelte). Nessuna scelta di oggi sparisce, e chi arriva sulla pagina da una riga della ricerca (le proposte «Cerca anche nei contatti», «Lo permetti nella pagina…») trova subito quella giusta, visibile e segnata. Guarda come lo fanno le altre pagine dell'app: si somigliano.
2. **La scheda «Ho trovato myCar»**: gli angoli come quelli dello schermo, le due icone sovrapposte come nella riga in cima alla pagina, le capsule a righe pari, il caso con tre app e le lettere al 200% (oggi il tasto sta sotto il bordo), e l'app più bella che si può senza un vetro di troppo.
Guarda le foto vere di oggi (\`python3 ${S}/now/pics.py <ramo senza ci/preview-> <cartella nella scratchpad> "<regex>"\`): \`try-v0.9.0-final\`, \`try-v0.9.0-final-17\` e \`try-v0.9.0-look-17\` (gruppi \`look\`, \`family\`, \`search-page\` o quelli che trovi con \`grep -n "SearchScreen\\|found-card\\|family" .github/preview-release.py\`).
Poi **disegna a grandezza vera**, prima di decidere: una pagina HTML con le misure in dp (1 dp = 2,625 px a 420 dpi) e il tema dell'utente, fotografata con Chromium (Playwright c'è già: \`require('playwright')\`, deviceScaleFactor 1), nella scratchpad (${S}/now/search-page/), al 100% e al 200%, in Chiaro e in Scuro. Dove ci sono due strade disegnale tutte e due accanto alla foto di oggi, guardale e scegli.
Il documento dice: dp, sp, colori per nome, parole esatte nelle due lingue, cosa si muove e come (\`ui/Motion.kt\`), cosa legge TalkBack, cosa resta com'è, e quali controlli della Preview leggono parole che cambiano. In fondo le scelte da confermare con l'utente, al più due, con la tua risposta. Il tuo testo finale: il riassunto in venti righe e dove sono i disegni.`,
  { ...WITH, label: 'pagina e scheda: disegno', phase: 'Disegno', agentType: 'general-purpose', isolation: 'worktree' })

phase('Scrivere')
const [page, solid] = await parallel([
  () => design ? agent(`${common}

Leggi le note \`pagine.md\`, \`ricerca.md\` e \`vetro.md\`. Sei lo sviluppatore della pagina e della scheda. Il ramo è \`${PAGE}\` (c'è già, col disegno \`.claude/compiti/design-search-page.md\`: si segue; dove il codice dice che non si può, lo scrivi lì e nel resoconto; il worktree è tuo). RIASSUNTO DI CHI L'HA FATTO:
${design}

Oltre al disegno: i punti 47, 48, 60, 62, 66 e 70 di .claude/compiti/after-0.9.md. Quello che decide (che cosa sta dove, cosa è aperto, quante capsule per riga) è Kotlin puro con test; i test si provano togliendo la regola. I controlli della Preview che leggono quelle parole si aggiornano, e ognuno di quelli che arrivano sulla pagina da una riga della ricerca deve ancora trovare il suo interruttore; le foto della pagina intera e della scheda in Chiaro sopra una foto scura, in Scuro, in Carta, al 100% e al 200%, in italiano e in inglese. Le note aggiornate nello stesso ramo, e i punti fatti tolti da \`after-0.9.md\`.
Ogni commit finisce con:
${TRAILER}
Il banco prima di spingere il codice: \`bash ${S}/now/bench-f/commit.sh <commit> > ${S}/now/whole/search-page.txt 2>&1\`, in sottofondo (si mette in fila da sé; tre errori sono delle finte: Fingers, Told, e in SightTest «a corner that is not a number»). Corse: solo i gruppi che tocchi, \`variant=release\`, Android 15 su \`${PAGE}\` e 17 su \`${PAGE}-17\` (stesso commit, \`api=37.0\`), fermando la Build doppia del ramo gemello. Push almeno ogni dieci minuti. Finito quando sono verdi e hai guardato le foto. Il tuo testo finale: cosa fa, file per file; commit e corse; cosa non è provato; due righe di novità per l'utente.`,
    { ...WITH, label: 'pagina e scheda: scrivere', phase: 'Scrivere', agentType: 'sviluppo', isolation: 'worktree' }) : null,
  () => agent(`${common}

Leggi le note \`ricerca.md\`, \`ricerca-casa.md\`, \`impegni.md\` e \`prove.md\`. Sei lo sviluppatore della solidità: quello che nessuno vede e che un giorno si romperebbe. Il ramo nuovo è \`${SOLID}\`, da \`origin/${BASE}\`. Il compito sono questi punti di .claude/compiti/after-0.9.md: **43** (cinque cose nel codice di myGlass che parla con myCar: «Tutti i risultati» che manca, le variabili del main thread toccate da un altro, il paese di Amazon Music, un'icona con un lato lunghissimo, un servizio la cui app è myCar), **12** (una nota la cui ricerca si chiude mentre scrive), **13** (l'Agenda sorda per 10 s a un cambio di fuso o di permesso), **16**, **27**, **28**, **9** e **10** (gli appunti e il riempimento automatico sul campo della ricerca: prima si guarda cosa succede davvero, poi si decide; quello che uno cerca non esce verso un'altra app senza che lui l'abbia chiesto), **55**, **31** (\`preview.yml\`: una corsa fermata non riscrive i risultati di quella di prima) e dei punti 30, 50, 56, 61 solo i controlli che oggi non possono fallire o che sbagliano su un emulatore lento.
Ogni punto lo controlli prima nel codice di oggi: se non è più vero, o se la cura costa più del male, lo scrivi e lo lasci. Un commit per punto, con un test che senza la correzione fallisce (provato). Dove si parla con un'altra app si pensa a un'app ostile o rotta: risposte enormi, che non arrivano, che arrivano due volte, dopo. Le note aggiornate nello stesso ramo, e i punti fatti tolti da \`after-0.9.md\`.
Ogni commit finisce con:
${TRAILER}
Il banco prima di spingere il codice: \`bash ${S}/now/bench-f/commit.sh <commit> > ${S}/now/whole/nine-solid.txt 2>&1\`, in sottofondo (si mette in fila da sé; tre errori sono delle finte: Fingers, Told, e in SightTest «a corner that is not a number»). Corse: solo i gruppi che tocchi, \`variant=release\`, Android 15 su \`${SOLID}\` e 17 su \`${SOLID}-17\` (stesso commit, \`api=37.0\`), fermando la Build doppia del ramo gemello. Push almeno ogni dieci minuti. Il tuo testo finale: punto per punto, commit e corse; cosa non è provato; cosa va deciso dall'utente.`,
    { ...WITH, label: 'solidità: scrivere', phase: 'Scrivere', agentType: 'sviluppo', isolation: 'worktree' }),
])

phase('Rileggere e guardare')
const [readPage, seen, readSolid] = await parallel([
  () => page ? agent(`${common}

Sei un revisore indipendente: sola lettura, niente push, niente corse. Leggi tutta la differenza \`git diff origin/${BASE}...origin/${PAGE}\` e quello che tocca, con le note \`pagine.md\` e \`ricerca.md\`, e prova a smentirla: una scelta di prima che non si trova più o ha cambiato valore; chi arriva dalla ricerca e non trova il suo interruttore; un interruttore acceso senza il suo permesso; qualcosa che si ricompone o si sposta mentre un dito scorre; una pagina che perde il punto quando si torna da Android; TalkBack che legge una riga due volte o non dice com'è messa; una parola in una lingua sola. I test li provi togliendo la regola.
IL RESOCONTO DI CHI L'HA SCRITTO (non è una prova):
${page}`, { ...WITH, label: 'pagina e scheda: rileggere', phase: 'Rileggere e guardare', agentType: 'revisione', schema: REVIEW }) : null,
  () => page ? agent(`${common}

Sei il direttore artistico, e non hai fatto tu il disegno: sola lettura, niente corse. Guarda le foto del ramo (\`python3 ${S}/now/pics.py ${PAGE.replace('/', '-')} <cartella nella scratchpad> "<regex>"\`, e \`${PAGE.replace('/', '-')}-17\`), a grandezza vera e misurate in dp, accanto a quelle della 0.9.0 (\`try-v0.9.0-final\`, \`try-v0.9.0-look-17\`) e ai disegni: la pagina si capisce in tre secondi? Quello che l'utente ha chiesto si trova? Somiglia alle altre pagine dell'app? La scheda è la cosa più bella che si vede quel giorno, o ha qualcosa di storto? Chiaro sopra una foto scura, Scuro, Carta, 200%. Quello che è peggio di prima dillo per primo.
IL DISEGNO E IL RESOCONTO:
${design}
${page}`, { ...WITH, label: 'pagina e scheda: guardare', phase: 'Rileggere e guardare', agentType: 'estetica', schema: REVIEW }) : null,
  () => solid ? agent(`${common}

Sei un revisore indipendente: sola lettura, niente push, niente corse. Leggi tutta la differenza \`git diff origin/${BASE}...origin/${SOLID}\` e quello che tocca, con le note delle parti toccate, e prova a smentirla: una corsa fra due thread rimasta; una risposta che non arriva più; una cosa che prima andava e ora no; un test che passa anche senza la correzione (li provi togliendola); un controllo allentato invece che capito; una parola di qualcuno nel log, in un file, in una copia.
IL RESOCONTO DI CHI L'HA SCRITTO (non è una prova):
${solid}`, { ...WITH, label: 'solidità: rileggere', phase: 'Rileggere e guardare', agentType: 'revisione', schema: REVIEW }) : null,
])

phase('Correggere')
const mend = (branch, what, points, before) => agent(`${common}

Sei lo sviluppatore, sul ramo \`${branch}\` (il worktree è tuo). Chi non l'ha scritto ha guardato. Ogni punto lo controlli prima nel codice e nelle foto: se è sbagliato dillo e non toccarlo. Ogni commit finisce con:
${TRAILER}

I PUNTI: ${JSON.stringify(points)}

IL RESOCONTO DI PRIMA:
${before}

Poi il banco, le corse dei gruppi toccati con Android 15 e 17, e le foto guardate da te. Il tuo testo finale: punto per punto, commit, corse, cosa resta.`,
  { ...WITH, label: `${what}: correggere`, phase: 'Correggere', agentType: 'sviluppo', isolation: 'worktree' })
const pagePoints = [...(readPage?.daCorreggere ?? []), ...(seen?.daCorreggere ?? [])]
const solidPoints = readSolid?.daCorreggere ?? []
const [pageLast, solidLast] = await parallel([
  () => pagePoints.length ? mend(PAGE, 'pagina e scheda', pagePoints, page) : null,
  () => solidPoints.length ? mend(SOLID, 'solidità', solidPoints, solid) : null,
])

return { design, page, solid, readPage, seen, readSolid, pageLast, solidLast }
