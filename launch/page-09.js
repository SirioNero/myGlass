export const meta = {
  name: 'myglass-page-0-9',
  description: 'The page of myGlass on GitHub with the pictures of the 0.9.0: the search that finds the next appointment, writes an event and a note, and remembers; one takes and cuts the pictures, one who did not looks at them, then they are mended',
  phases: [
    { title: 'Foto', detail: 'le foto nuove con Android 17, tagliate e messe nelle due pagine' },
    { title: 'Guardare', detail: 'un direttore artistico che non le ha fatte' },
    { title: 'Correggere', detail: 'solo se serve' },
  ],
}
const WITH = { model: 'claude-opus-5-5', effort: 'max' }
const S = '@S@'
const BASE = args.base
const BRANCH = 'feature/page-0.9'
const SHOTS = 'try/page-shots-0.9'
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

const common = `Lavori su myGlass (launcher Android, repository pubblico SirioNero/myGlass, clone in /home/user/myGlass). Leggi .claude/compiti/comune.md e seguilo, poi in .claude/note/rilascio.md le righe su «La pagina su GitHub», \`prove.md\`, e .claude/compiti/readme-photos.py. Rispondi in italiano; codice, commenti e commit in inglese. La 0.9.0 è \`origin/${BASE}\`, ferma: si parte da lì. Se il nome di un ramo in locale c'è già (un altro worktree lo tiene), lavora staccato (\`git checkout --detach FETCH_HEAD\`) e spingi con \`git push origin HEAD:refs/heads/<ramo>\`.

L'utente ha chiesto una pagina che metta «in risalto sì l'aspetto ma soprattutto la potenza della funzione di ricerca e l'ottima integrazione con HA». Il testo delle due pagine (README.md e README.it.md) dice già le cose della 0.9.0; le foto sono ancora della 0.8.0. La ricerca nuova sa: gli appuntamenti ancora da fare per primi, i passati dietro una riga («Mostra gli appuntamenti passati»), l'ultimo passato con l'arancione «Passato»; un impegno scritto nella ricerca («dentista martedì alle 15») che arriva già compilato; una nota per una lista di casa («compra il latte»); le canzoni delle app che rispondono qui; e sotto le app più usate le ultime ricerche.

**Regole**: nomi, indirizzi e cose inventati, mai di una persona vera, niente marchi di altri in primo piano (Spotify solo come nome di una riga, se ci sta bene; niente Apple); ogni foto ha la sua frase \`alt\` vera, nelle due lingue; il peso resta quello di adesso (\`MOST\` in readme-photos.py); le foto si guardano larghe 400, come sulla pagina, di giorno e di notte; il testo della pagina si tocca solo dove una foto nuova lo chiede. Niente nel codice dell'app.`

phase('Foto')
const made = await agent(`${common}

Fai tu le foto. Due rami, tutti e due da \`origin/${BASE}\`: \`${SHOTS}\` (ci unisci \`origin/try/page-shots\`, che ha i gruppi \`readme-…\` della 0.8.0: li aggiorni; non va mai in main) e \`${BRANCH}\` (le foto, \`readme-photos.py\` se cambia, le frasi \`alt\` e le due pagine: è quello che andrà in main). Ogni commit finisce con:
${TRAILER}

1. Decidi la storia dell'immagine che si muove (\`search-en.webp\`, \`search-it.webp\`): sei ricerche, una dopo l'altra. Tieni le più forti di adesso (la stanza di casa è la prima da tenere) e metti dentro l'appuntamento («dentist», con la riga dei passati), l'impegno scritto («dentist on Tuesday at 3pm») e la nota per una lista di casa. Una cosa che si capisce in due secondi vale più di una completa.
2. Una foto ferma nuova, se è bella: la ricerca appena aperta, le app più usate con sotto le ultime ricerche. Se no dillo e lasciala fuori.
3. La casa, le persone, la Home e i temi si rifanno solo se con la 0.9.0 sono cambiati: confrontali con quelli di adesso, pixel per pixel, sulle foto della corsa.
4. Le corse: Preview su \`${SHOTS}\`, \`variant=release\`, \`api=37.0\`, \`only=\` i gruppi \`readme-…\` che servono; niente altro. Mentre l'utente pubblica una versione le macchine servono a quella: prima di lanciare guarda \`gh api 'repos/SirioNero/myGlass/actions/workflows/release.yml/runs?per_page=2'\`, e se una Release è in corso aspetta che finisca.
5. Taglia con \`readme-photos.py\`, guarda le due pagine come le mostra GitHub (una pagina HTML tua con Chromium, larga come la sua colonna, chiara e scura) e solo dopo spingi \`${BRANCH}\`, col banco dei test della pagina (\`BinksTest\` la legge) verde nella Build.
Il tuo testo finale: le scelte in dieci righe, dove sono le foto delle due pagine intere, commit e corse, cosa non ti convince.`,
  { ...WITH, label: 'pagina 0.9: foto', phase: 'Foto', agentType: 'general-purpose', isolation: 'worktree' })

phase('Guardare')
const seen = made ? await agent(`${common}

Sei il direttore artistico, e non le hai fatte tu: sola lettura, niente corse. Guarda le immagini del ramo \`${BRANCH}\` (docs/screenshots) una per una a grandezza vera, poi le due pagine come le mostra GitHub, chiare e scure, larghe e su un telefono; confrontale con quelle di adesso su \`main\`. In tre secondi si capisce cosa sa fare? L'immagine che si muove si legge, o corre troppo? C'è una parola tagliata, una riga che salta, una cosa di prova rimasta, un nome che non dovrebbe esserci? Le frasi \`alt\` dicono quello che si vede?
IL RESOCONTO DI CHI LE HA FATTE (non è una prova):
${made}`, { ...WITH, label: 'pagina 0.9: guardare', phase: 'Guardare', agentType: 'estetica', schema: REVIEW }) : null

phase('Correggere')
const last = seen?.daCorreggere?.length ? await agent(`${common}

Continui tu il lavoro di chi ha fatto le foto (rami \`${SHOTS}\` e \`${BRANCH}\`; il worktree è tuo). Ogni commit finisce con:
${TRAILER}
Il direttore artistico ha guardato: ogni punto lo controlli prima con gli occhi; se è sbagliato dillo e non toccarlo.
I PUNTI: ${JSON.stringify(seen.daCorreggere)}
IL RESOCONTO DI PRIMA:
${made}
Il tuo testo finale: punto per punto, commit, corse, cosa resta.`,
  { ...WITH, label: 'pagina 0.9: correggere', phase: 'Correggere', agentType: 'general-purpose', isolation: 'worktree' }) : null

return { made, seen, last }
