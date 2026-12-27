# L'ultimo tratto della 0.7.0: da `main` finito al link da toccare

Scritto la notte tra il 26 e il 27 dicembre 2026. Il modello è `release-0.6.md`; qui c'è solo quello che cambia.

## Cosa c'è nella 0.7.0 (tutto in `main`, tranne gli ultimi tre)

- Lo spazio privato in fondo all'elenco delle app (c71cdd0b).
- Le icone delle app da scaricare, nell'APK (775143fb): l'APK passa da 5,12 a 12 MB.
- «Offri un liquore a Binks» in Aspetto (97b1b79b).
- L'app tenuta premuta: la Home sotto una lastra smerigliata, l'icona che si solleva (f9e03cb3).
- Le icone vecchie su una placca del loro colore (92084818).
- I risultati del web, con un tocco (4f67e337); senza DuckDuckGo per volere dell'utente (`feature/web-free`, da unire): dentro
  la ricerca solo Wikipedia, «Cerca sul web» col motore del browser o con un indirizzo scritto in Ricerca › Motore di ricerca.
- Stanza, persona e contatti nella ricerca (e6b27e33), con la Plancia nuova (ramo `claude/brave-tesla-taavr9` a 15c9be5, che
  l'utente pubblica prima di myGlass: le persone le dà solo a una myGlass con versionCode ≥ 700).
- Le raccolte, spente di partenza (2305e5ac).
- Da unire: `feature/web-free`, `fix/messages-quiet` (il controllo di riservatezza dei messaggi rifatto: il `grep -i` di Android
  15 si rompeva), `chore/fdroid-0.7` (l'elenco di F-Droid del 26 dicembre).

## Le parole all'utente

- `docs/releases/v0.7.0.md`, IT e EN, al più sei punti in grassetto, poi «Cose piccole» in una frase, in fondo che la Home resta al
  suo posto e i permessi come sono: due nuovi, `INTERNET` (solo per i risultati del web, dopo un tocco) e `ACCESS_HIDDEN_PROFILES`
  (lo spazio privato), e il peso dell'APK. Ogni promessa si controlla sulle foto delle corse finali.
- Casa ha la sua voce solo se la Plancia nuova è uscita: il numero (0.1.45 o più) si scrive dopo la pubblicazione.
- `README.md` nelle due lingue, foto con `readme-photos.py` dalle corse finali.

## Le prove, chi rilegge, il ramo

Come per la 0.6.0 (`release-0.6.md`, punti 3, 4 e 5), con `published published-photo` partendo dalla 0.6.0. In più: `memory
memory-long` con le raccolte accese e spente, e il peso dell'APK detto all'utente prima del link. Il link:
`https://github.com/SirioNero/myGlass/releases/new?tag=v0.7.0&target=release%2Fv0.7.0&title=myGlass%200.7.0`.

## Dopo, non per la 0.7.0

- `house-on` su Android 17 conta un aggiornamento in più su una macchina lenta (conta anche quelli dopo 30 s).
- `.github/workflows/preview.yml`: la descrizione di `only` non nomina i gruppi nuovi.
- I gruppi `search` (fino a 889 s) e `sources-seen` (821 s) passano i 720 s.
