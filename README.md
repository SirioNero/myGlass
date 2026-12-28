# Gli strumenti del coordinatore di myGlass

Solo script: questo ramo non si unisce mai. Li aveva fatti il coordinatore del 24-28 dicembre 2026 nella sua scratchpad; qui stanno senza i suoi percorsi.

## Come si mettono

```
git clone -q --depth 1 --single-branch --branch design/coordinator-tools https://github.com/SirioNero/myGlass <scratchpad>/tools
printf 'Co-Authored-By: …\nClaude-Session: https://claude.ai/code/session_…\n' > <scratchpad>/trailer.txt     # le righe della propria sessione
python3 <scratchpad>/tools/install.py <scratchpad> <scratchpad>/trailer.txt
bash <scratchpad>/now/bench-f/get.sh          # solo per il banco: i jar, da Maven Central, una volta
```

## Cosa c'è

- **Le squadre** (strumento Workflow): si scrive l'id della corsa e un nome in `now/runs.txt` («wf_… voce»), poi `now/teams.py` (chi lavora, da quando, l'ultima cosa detta),
  `now/first.py 110` (in sottofondo: finisce quando uno consegna), `now/last_words.py <wf_…> "<etichetta>" 12`, `now/res.py <wf_…> "<etichetta>"`.
- **Il lavoro salvato**: `now/keep.sh` (in sottofondo, due ore: ogni 8 minuti quello che gli agenti non hanno ancora spinto va su `ci/saved-…`, e le corse superate si fermano),
  `now/save.sh`, `now/older.py --stop`, `now/unstick.py 115` (una Preview ferma dietro una annullata).
- **Le corse**: `now/watch.py <corsa>…` (finisce al primo rosso), `now/passes.py <owner/repo> <corsa>…` (finisce quando sono finite), `now/whole09.py <corsa>` (giusti, sbagliati, non
  visti), `now/machines.py` (le macchine occupate: venti per tutto l'account), `now/touched.py <commit della corsa> <commit di adesso> <worktree>` (quali gruppi rifare),
  `now/pics.py <ramo senza ci/preview-> <cartella> "<regex>"` (le foto), `now/publish-wait.py 118` (finisce quando l'utente pubblica qualcosa; i tag che guarda sono scritti dentro).
- **Il banco**: `bash now/bench-f/commit.sh <commit> [Test…]`, cinque minuti in sottofondo, uno alla volta: compila tutta l'app con delle finte al posto di Android e di Compose, e lancia
  i test. Tre errori sono delle finte: `Fingers`, `Told`, e in `SightTest` «a corner that is not a number». `HouseWordsTest` lo prende solo la Build vera. Quando il codice usa una cosa
  di Android che le finte non hanno, si aggiunge in `now/bench-f/types/`.
- `edit-mine/push-notes.sh`: spinge `main` quando sono solo note, e ferma la Build di quel commit.
- `launch/`: gli script delle squadre fermate o mai partite (`voice-head.js`, `full-days.js`, `page-09.js`, `after-nine.js`): si leggono con `.claude/compiti/next-1.0.md` di `main`, che dice a che punto è
  ognuna. `node launch/check.mjs <script>` prima di lanciarne uno.
