export const meta = {
  name: 'myglass-full-days',
  description: 'myGlass after the 0.9.0, for who has very many events: in a full day the first thing with an hour comes first and what lasts all day is one row; the open list reads as a day, with the hours in a column; a series says so; one designs it on drawings at true size, one writes it with pure tests, one reads it and one looks at it, then it is mended',
  phases: [
    { title: 'Disegno', detail: 'le giornate piene, con disegni a grandezza vera' },
    { title: 'Scrivere', detail: 'regole pure con test, ricerca, Agenda, controlli' },
    { title: 'Rileggere e guardare', detail: 'uno il codice, uno le foto' },
    { title: 'Correggere', detail: 'solo se serve' },
  ],
}
const WITH = { model: 'claude-opus-5-5', effort: 'max' }
const S = '@S@'
const BASE = args.base
const BRANCH = 'feature/full-days'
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

const common = `Lavori su myGlass (launcher Android, repository pubblico SirioNero/myGlass, clone in /home/user/myGlass). Leggi .claude/compiti/comune.md e seguilo, poi le note \`impegni.md\`, \`ricerca.md\`, \`widget.md\` e \`griglia.md\` in .claude/note/, e i punti 1-5, 8, 17, 23-25, 57 di .claude/compiti/after-0.9.md: è questo il compito. Rispondi in italiano; codice, commenti e commit in inglese. La 0.9.0 è finita (\`origin/${BASE}\`, ferma): si parte da lì. Se il nome di un ramo in locale c'è già (un altro worktree lo tiene), lavora staccato (\`git checkout --detach FETCH_HEAD\`) e spingi con \`git push origin HEAD:refs/heads/<ramo>\`. Un altro sviluppatore lavora intanto sulla voce (\`feature/voice-words\`: frasi nella ricerca, \`search/\`): non toccare le sue regole.

**Per chi è**: l'utente ha «tantissimi impegni, sincronizzati con Baïkal» (migliaia, in Fossify Calendar, con DAVx⁵), e vuole myGlass vicina alla linea di iOS, con più stile. Tema Chiaro sopra una foto scura, 120 Hz. Oggi una giornata piena mette per primo quello che dura tutto il giorno o che è cominciato giorni fa, e le cose con l'ora, quelle che servono, restano sotto o fuori.

**Cosa deve diventare vero**:
1. In una giornata, la prima cosa è **la prossima con un'ora non ancora finita** (o quella in corso). Quello che dura tutto il giorno e quello di più giorni già cominciato stanno insieme in **una riga sola** («Tutto il giorno · Giornata ecologica, Compleanno di …»), tagliata in fondo, col colore del primo. Uguale nella ricerca («oggi», «domani», un giorno), nell'Agenda sulla Home a ogni misura e per TalkBack. Se in quel giorno non c'è niente con un'ora, com'è adesso.
2. La lista aperta (21 voci) si legge come una giornata: righe di una linea da 48 dp con l'ora in una colonna (cifre tabellari) e il titolo accanto; «impegni» è diviso per giorno, col nome del giorno come nel widget. Niente si sposta sotto il dito, e una lettera risponde nello stesso fotogramma.
3. Un impegno che si ripete lo dice nella scheda («Ogni settimana»), solo con quello che il calendario di Android dice già e senza un'altra lettura lenta.
4. L'Agenda al 200% non taglia mai un'ora: si taglia il titolo. La 1×2 non è vuota a metà.

**Regole che non si toccano**: solo \`READ_CALENDAR\`, mai scritto; di un impegno niente nel log, su disco, in una copia; spenti non si legge niente; il lavoro lontano dal main thread com'è adesso (\`Shelf\`, \`SearchEvents\`), mai più lento con 6.600 impegni (\`SearchEventsTest\` lo misura); niente vetro dentro il vetro; un dito ha 48 dp; ogni testo in \`values/\` e \`values-it/\`; nessun permesso nuovo, nessuna dipendenza.`

phase('Disegno')
const design = await agent(`${common}

Sei il direttore artistico: sola lettura del codice, scrivi un file solo, \`.claude/compiti/design-full-days.md\` (due pagine, non di più), sul ramo nuovo \`${BRANCH}\` da \`origin/${BASE}\`; commit e push, con in fondo:
${TRAILER}

Guarda le foto vere di oggi (\`python3 ${S}/now/pics.py <ramo senza ci/preview-> <cartella nella scratchpad> "<regex>"\`): \`try-v0.9.0-final\` e \`try-v0.9.0-final-17\` (gruppi \`agenda agenda-more events events-more events-seen events-past-more events-past-seen\`), e l'elenco dei rami con \`grep baikal ${S}/now/logs/branches.txt\` per la prova con Baïkal (giorni di 21 cose).
Poi **disegna a grandezza vera**, prima di decidere: una pagina HTML con le misure in dp (1 dp = 2,625 px a 420 dpi) e il tema dell'utente, fotografata con Chromium (Playwright c'è già: \`require('playwright')\`, deviceScaleFactor 1), nella scratchpad (${S}/now/full-days/): la giornata piena nella ricerca (chiusa e aperta), «impegni» diviso per giorno, l'Agenda 1×2, 2×1, 2×2, 4×2, 4×4, al 100% e al 200%. Dove ci sono due strade disegnale tutte e due, mettile accanto alla foto di oggi, guardale e scegli.
Il documento dice: per ogni misura cosa c'è, con dp, sp, colori per nome (\`theme.soft\`, l'arancione di Passato, …), parole esatte in italiano e in inglese, cosa si taglia e cosa mai; le regole per lo sviluppatore in frasi che si possono provare (chi è il primo; quando la riga «Tutto il giorno» c'è; quanti nomi e il «+N»; cosa succede a un impegno di più giorni che comincia o finisce oggi alle 15); cosa legge TalkBack; cosa resta com'è. In fondo le scelte da confermare con l'utente, al più due, con la tua risposta. Il tuo testo finale: il riassunto in venti righe e dove sono i disegni.`,
  { ...WITH, label: 'giornate piene: disegno', phase: 'Disegno', agentType: 'general-purpose', isolation: 'worktree' })

phase('Scrivere')
const made = design ? await agent(`${common}

Sei lo sviluppatore. Il ramo è \`${BRANCH}\` (c'è già, col disegno \`.claude/compiti/design-full-days.md\`: si segue; dove il codice dice che non si può, lo scrivi lì e nel resoconto; il worktree è tuo). RIASSUNTO DI CHI L'HA FATTO:
${design}

Le regole in Kotlin puro con test (\`events/Events.kt\`, \`widget/Agenda.kt\` e un file nuovo se serve), con le giornate vere che le hanno fatte nascere: 21 cose di cui tre senza ora; solo cose di tutto il giorno; un viaggio di tre giorni; un turno a cavallo della mezzanotte; il cambio dell'ora; un fuso diverso; due calendari con lo stesso impegno. I test si provano togliendo la regola: devono fallire. I controlli della Preview che ci sono già si aggiornano dove leggono le righe che cambiano (\`agenda*\`, \`events*\`, \`together*\`, \`baikal-*\`), e uno nuovo misura una giornata piena; le foto coi soliti temi e al 200%. Le note aggiornate nello stesso ramo (\`impegni.md\`, \`widget.md\`, \`prove-controlli.md\`), e i punti fatti tolti da \`after-0.9.md\`.
Ogni commit finisce con:
${TRAILER}
Il banco prima di spingere il codice: \`bash ${S}/now/bench-f/commit.sh <commit> > ${S}/now/whole/full-days.txt 2>&1\`, in sottofondo (si mette in fila da sé; tre errori sono delle finte: Fingers, Told, e in SightTest «a corner that is not a number»). Corse: solo i gruppi che tocchi, \`variant=release\`, Android 15 su \`${BRANCH}\` e 17 su \`${BRANCH}-17\` (stesso commit, \`api=37.0\`), fermando la Build doppia del ramo gemello. Push almeno ogni dieci minuti. Finito quando sono verdi e hai guardato le foto. Il tuo testo finale: cosa fa, file per file; commit e corse; cosa non è provato; due righe di novità per l'utente.`,
  { ...WITH, label: 'giornate piene: scrivere', phase: 'Scrivere', agentType: 'sviluppo', isolation: 'worktree' }) : null

phase('Rileggere e guardare')
const [read, seen] = made ? await parallel([
  () => agent(`${common}

Sei un revisore indipendente: sola lettura, niente push, niente corse. Leggi tutta la differenza \`git diff origin/${BASE}...origin/${BRANCH}\` e quello che tocca, e prova a smentirla: un impegno che c'era e non si vede più da nessuna parte; una giornata in cui il primo non è quello giusto (mezzanotte, cambio dell'ora, fusi, impegni di più giorni, in corso, appena finiti); la ricerca, il widget e TalkBack che dicono cose diverse; un'ora tagliata; lavoro in più sul main thread o a ogni fotogramma; più lento con 6.600 impegni; una riga che si sposta sotto il dito quando arriva il resto; una parola di un impegno nel log, in un file, in una copia. I test li provi togliendo la regola.
IL RESOCONTO DI CHI L'HA SCRITTO (non è una prova):
${made}`, { ...WITH, label: 'giornate piene: rileggere', phase: 'Rileggere e guardare', agentType: 'revisione', schema: REVIEW }),
  () => agent(`${common}

Sei il direttore artistico, e non hai fatto tu il disegno: sola lettura, niente corse. Guarda le foto del ramo (\`python3 ${S}/now/pics.py ${BRANCH.replace('/', '-')} <cartella nella scratchpad> "<regex>"\`, e \`${BRANCH.replace('/', '-')}-17\`), a grandezza vera e misurate in dp, accanto a quelle della 0.9.0 e ai disegni: in un'occhiata si sa cosa viene adesso? Quello di tutto il giorno si legge senza rubare il posto? La lista aperta è una giornata e non un muro? L'Agenda sta bene sopra una foto a ogni misura? Chiaro sopra una foto scura, Scuro, Carta, 200%. Quello che è peggio di prima dillo per primo.
IL DISEGNO E IL RESOCONTO:
${design}
${made}`, { ...WITH, label: 'giornate piene: guardare', phase: 'Rileggere e guardare', agentType: 'estetica', schema: REVIEW }),
]) : [null, null]

phase('Correggere')
const points = [...(read?.daCorreggere ?? []), ...(seen?.daCorreggere ?? [])]
const last = points.length ? await agent(`${common}

Sei lo sviluppatore, sul ramo \`${BRANCH}\` (il worktree è tuo). Un revisore e il direttore artistico hanno guardato. Ogni punto lo controlli prima nel codice e nelle foto: se è sbagliato dillo e non toccarlo. Ogni commit finisce con:
${TRAILER}

I PUNTI: ${JSON.stringify(points)}

Poi il banco, le corse dei gruppi toccati con Android 15 e 17, e le foto guardate da te. Il tuo testo finale: punto per punto, commit, corse, cosa resta.`,
  { ...WITH, label: 'giornate piene: correggere', phase: 'Correggere', agentType: 'sviluppo', isolation: 'worktree' }) : null

return { design, made, read, seen, last }
