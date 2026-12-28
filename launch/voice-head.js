export const meta = {
  name: 'myglass-1-0-voice-head',
  description: 'myGlass 1.0.0, first step of the voice, which needs no permission: the search understands «dov’è …», «accendi …», «timer di 10 minuti», «sveglia alle 7», typed or said; one designs it, one writes it with pure tests, one reads it and one looks at it, then it is mended',
  phases: [
    { title: 'Disegno', detail: 'le frasi, le righe, cosa sta per primo' },
    { title: 'Scrivere', detail: 'regole pure con test, le righe, i controlli' },
    { title: 'Rileggere e guardare', detail: 'uno il codice, uno le foto' },
    { title: 'Correggere', detail: 'solo se serve' },
  ],
}
const WITH = { model: 'claude-opus-5-5', effort: 'max' }
const S = '@S@'
const BASE = args.base
const BRANCH = 'feature/voice-words'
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

const common = `Lavori su myGlass (launcher Android, repository pubblico SirioNero/myGlass, clone in /home/user/myGlass). Leggi .claude/compiti/comune.md e seguilo, poi .claude/compiti/design-1.0-voice.md (le due pagine in testa e la sezione 7; le prove in fondo solo se ti servono). Rispondi in italiano; codice, commenti e commit in inglese. La 0.9.0 è finita (\`origin/${BASE}\`, ferma: esce stasera e nessuno la tocca più): si parte da lì, per la 1.0.0. Se il nome di un ramo in locale c'è già (un altro worktree lo tiene), lavora staccato (\`git checkout --detach FETCH_HEAD\`) e spingi con \`git push origin HEAD:refs/heads/<ramo>\`. **Fino alle 18:15 UTC le macchine di GitHub servono alla 0.9.0: prima niente Preview** (la Build di un push va bene).

L'utente ha chiesto: «Voglio che sia integrabile la ricerca con un assistente digitale, che posso attivare il timer etc. La mia idea è che clicco la ricerca e rimane tutto uguale, ma se parlo si scrive in automatico, tipo attiva un timer, dov'è [nome]…» (il nome vero di una persona non si scrive mai nel repository: «[nome]»). Il disegno divide la cosa in tre: le orecchie (dopo, coi permessi), **la testa** (questo compito) e la mano, che è sempre un tocco. La testa sono quattro regole pure, buone anche per chi scrive con la tastiera:
1. «dov'è / dove è / dove si trova / dove sta X», e «dove X» come lo scrivono Whisper e Home Assistant → X fra le persone (Plancia dice già dove sono); anche “where is X”;
2. «accendi / spegni / apri / chiudi X» → X fra le cose di casa, col tasto di quel verbo in evidenza; anche “turn on / turn off / open / close X”. «Apri X» trova anche le app, come adesso;
3. «timer di 10 (o dieci) minuti», «attiva / imposta / metti un timer di …» → una riga che dice quanto e quale orologio lo mette;
4. «sveglia alle 7», «svegliami alle 7», «metti la sveglia alle sette e mezza» → una riga che dice quando e quale orologio, e la scheda «Nuovo impegno» per quelle parole non viene (oggi viene, ed è sbagliato).
Le frasi arrivano anche con maiuscola e punto in fondo, come le scrive un riconoscitore («Accendi la luce in cucina.», «Dentista martedì alle 15.» oggi diventa un impegno che si chiama «Dentista.»: da correggere).

**Regole che non si toccano**: dopo una frase non parte niente da solo, la fa un dito sulla sua riga (Vai non accende luci e non mette timer finché non lo decide l'utente); quello che si scrive non va nel log, né a un'altra app prima del tocco; niente rete; una lettera risponde nello stesso fotogramma e niente di quello che si vede si sposta sotto il dito; niente vetri dentro il vetro; un dito ha 48 dp. **Nessun permesso nuovo**: \`SET_ALARM\` ${args.alarm ? 'l’utente lo ha già permesso: va nel manifest e in .github/apk_guard.txt, con la frase che lo spiega' : 'non è ancora permesso: il codice guarda se l’orologio che risponde a ACTION_SET_TIMER / ACTION_SET_ALARM lo vuole (ActivityInfo.permission) e se myGlass ce l’ha; se manca, quella riga non promette quello che non può fare. Così, col sì dell’utente, basta una riga nel manifest'}.`

phase('Disegno')
const design = await agent(`${common}

Sei il direttore artistico, e decidi anche come funziona: sola lettura del codice, scrivi un file solo, \`.claude/compiti/design-1.0-head.md\`, sul ramo nuovo \`${BRANCH}\` (\`git fetch --no-tags origin ${BASE} && git checkout -b ${BRANCH} FETCH_HEAD\`; il worktree è tuo; il commit finisce con le righe qui sotto; push).
${TRAILER}

Due pagine, non di più, che uno sviluppatore può seguire senza chiederti niente. Leggi \`ricerca.md\`, \`ricerca-scrivere.md\` e \`ricerca-casa.md\` in .claude/note/, e guarda le foto più nuove della ricerca (rami \`ci/preview-try-v0.9.0-*\`: \`python3 ${S}/now/pics.py <ramo senza ci/preview-> <cartella nella scratchpad> "<regex>"\`). Decidi:
- **le frasi**: per ognuna delle quattro regole la forma esatta accettata, in italiano e in inglese, con dieci esempi che valgono e cinque che somigliano e non valgono («sveglia» da sola resta com'è oggi: le azioni dell'Orologio; «timer» uguale; «apri il mare» non è una luce);
- **cosa si vede**: per ogni regola la riga o la scheda, con le misure in dp, le parole esatte nelle due lingue, l'icona (disegno nostro in \`ui/Glyphs.kt\` o icona vera dell'orologio), cosa sta sopra e cosa sotto, cosa fa Vai, cosa dice TalkBack; com'è col 200% e con due orologi sul telefono; com'è quando l'orologio non può;
- **cosa resta uguale**: chi scrive «dove» o «apri» da solo, chi cerca un'app che si chiama «Dove», un impegno vero («sveglia Marco alle 7»?): di' cosa vince e perché;
- **cosa si vede dopo il tocco**: la riga che lo conferma, o l'orologio che si apre; «Annulla» si può? (un timer messo da un altro orologio non si toglie: dillo).
Il tuo testo finale: il riassunto in venti righe, e le scelte che deve confermare l'utente (al più due, con la tua risposta).`,
  { ...WITH, label: 'voce, la testa: disegno', phase: 'Disegno', agentType: 'general-purpose', isolation: 'worktree' })

phase('Scrivere')
const made = design ? await agent(`${common}

Sei lo sviluppatore. Il ramo è \`${BRANCH}\` (c'è già, con il disegno: \`git fetch --no-tags origin ${BRANCH} && git checkout -b ${BRANCH} FETCH_HEAD\`; il worktree è tuo). Il disegno è \`.claude/compiti/design-1.0-head.md\`: si segue, e dove il codice dice che non si può lo scrivi lì e nel resoconto. RIASSUNTO DI CHI L'HA FATTO:
${design}

Le regole in un file puro con test (come \`search/Written.kt\` e \`Jot.kt\`), chi parla con Android in un file a parte; i testi in values/ e values-it/; le note aggiornate (\`ricerca-scrivere.md\`, \`ricerca-casa.md\`, una riga in CLAUDE.md solo se serve). Test con almeno cinquanta frasi vere per regola, più una prova a tappeto (parole a caso: mai un'eccezione, mai lenta). I controlli nella Preview: un gruppo nuovo che sta sotto i 12 minuti, con l'app amica che fa da orologio (e quello vero dell'emulatore se c'è), le foto \`…-themes\` coi soliti temi e al 200%.
Ogni commit finisce con:
${TRAILER}
Il banco prima di spingere il codice: \`bash ${S}/now/bench-f/commit.sh <commit> > ${S}/now/whole/voice-words.txt 2>&1\`, in sottofondo (tre errori sono delle finte: Fingers, Told, e in SightTest «a corner that is not a number»). Corse: solo il gruppo nuovo e quelli che tocchi, \`variant=release\`, Android 15 su \`${BRANCH}\` e 17 su \`${BRANCH}-17\` (stesso commit, \`api=37.0\`). Push almeno ogni dieci minuti. Finito quando sono verdi e hai guardato le foto. Il tuo testo finale: cosa fa, file per file; commit e corse; cosa non è provato; due righe di novità per l'utente.`,
  { ...WITH, label: 'voce, la testa: scrivere', phase: 'Scrivere', agentType: 'sviluppo', isolation: 'worktree' }) : null

phase('Rileggere e guardare')
const [read, seen] = made ? await parallel([
  () => agent(`${common}

Sei un revisore indipendente: sola lettura, niente push, niente corse. Leggi tutta la differenza \`git diff origin/${BASE}...origin/${BRANCH}\` e quello che tocca, e prova a smentirla: una frase che oggi trovava qualcosa e adesso no; un impegno vero che sparisce; una luce che si accende senza il dito sul suo tasto; Vai che fa partire qualcosa; una parola nel log o in un file; un orologio che non c'è, che chiede un permesso, che lancia un'eccezione; ore ambigue («alle 7» di sera), mezzanotte, il cambio dell'ora, «tra dieci minuti»; frasi lunghissime; il telefono in inglese con frasi italiane. I test li provi togliendo la regola: devono fallire.
IL RESOCONTO DI CHI L'HA SCRITTO (non è una prova):
${made}`, { ...WITH, label: 'voce, la testa: rileggere', phase: 'Rileggere e guardare', agentType: 'revisione', schema: REVIEW }),
  () => agent(`${common}

Sei il direttore artistico: sola lettura, niente corse. Guarda le foto del ramo (\`python3 ${S}/now/pics.py ${BRANCH.replace('/', '-')} <cartella nella scratchpad> "<regex>"\`, e \`${BRANCH.replace('/', '-')}-17\`), a grandezza vera e misurate in dp, accanto a quelle della 0.9.0: le righe nuove sembrano della stessa mano? È la cosa giusta per prima? Si capisce cosa succede toccando, senza spiegazioni, e lo capisce anche uno che non è un tecnico? Chiaro sopra una foto scura, Scuro, Carta, 200%.
IL DISEGNO E IL RESOCONTO:
${design}
${made}`, { ...WITH, label: 'voce, la testa: guardare', phase: 'Rileggere e guardare', agentType: 'estetica', schema: REVIEW }),
]) : [null, null]

phase('Correggere')
const points = [...(read?.daCorreggere ?? []), ...(seen?.daCorreggere ?? [])]
const last = points.length ? await agent(`${common}

Sei lo sviluppatore, sul ramo \`${BRANCH}\` (il worktree è tuo). Un revisore e il direttore artistico hanno guardato. Ogni punto lo controlli prima nel codice e nelle foto: se è sbagliato dillo e non toccarlo. Ogni commit finisce con:
${TRAILER}

I PUNTI: ${JSON.stringify(points)}

Poi il banco, le corse dei gruppi toccati con Android 15 e 17, e le foto guardate da te. Il tuo testo finale: punto per punto, commit, corse, cosa resta.`,
  { ...WITH, label: 'voce, la testa: correggere', phase: 'Correggere', agentType: 'sviluppo', isolation: 'worktree' }) : null

return { design, made, read, seen, last }
