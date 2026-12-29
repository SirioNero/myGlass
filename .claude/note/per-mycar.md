# Per il coordinatore di myCar (29 dicembre 2026)

Che cosa myGlass ha visto della porta di myCar (i brani di Spotify nella ricerca) e della sua voce in italiano. myGlass non scrive in
myCar: qui ci sono solo le prove e le proposte. I numeri vengono dalle corse o dal codice di myCar `a49b86ef` (tag `v0.8.5-alpha`),
e li ha riletti chi non li aveva scritti.

## 1. I brani di Spotify, con myCar in italiano, non arrivano mai

Dal telefono: «la ricerca passando per myCar va come in timeout… non arriva nulla». È stato provato con myCar 0.8.5-alpha e myGlass 0.9.0,
su emulatori Android 15 e 17, senza un account Spotify. Le corse sono 52475745321 e 52482562000 del ramo `ci/try-mycar-songs` di myGlass,
con i risultati su `ci/preview-ci-try-mycar-songs` (`android-*/songs.txt`).
- **myCar in italiano** (`it-IT`): **6 ricerche su 6 senza brani**. Dopo 4,7-6,8 s la porta risponde `no_answer` («door: spotify:
  no_answer after … ms (asked whether a person is there)») e myGlass scrive «Spotify non ha risposto in tempo».
- **myCar in inglese**: 18 ricerche su 19 con 10 brani, in 2,4-5,4 s.
- YouTube in italiano va: 10 video.

Le cause sono due, una dopo l'altra:
1. **I link.** In italiano la pagina di Spotify scrive i link come `/intl-it/track/…`, `/intl-it/artist/…` e `/intl-it/album/…`: 20 righe
   su 20. In inglese li scrive `/track/…`. `assets/door/read.js` (righe 19-21 e 82-85) prende solo i link che cominciano con `/track/` e
   `/artist/`, quindi in italiano legge 0 righe. Sulla stessa pagina in inglese, lo stesso `read.js` ne legge 10.
2. **Il riquadro reCAPTCHA.** Quando non legge righe, `read.js` (righe 96-101) cerca i segni di una domanda «sei una persona?». La pagina
   di Spotify ha sempre un iframe reCAPTCHA (`www.google.com/recaptcha/enterprise/anchor`), in ogni lingua e anche senza parole, e
   l'iframe risponde a 3 dei 5 segni. Dopo 8 letture così, circa 2,4 s, `DoorSearch.kt` chiude con `no_answer` (righe 214 e 220-223).
   Succede anche in inglese quando le righe arrivano tardi: 1 volta su 19.

Le proposte:
- **In `read.js` accettare il prefisso della lingua**, per i brani e anche per gli artisti, se no i brani arrivano senza chi li canta. Per
  esempio `a[href*="/track/"]` e `a[href*="/artist/"]`, oppure `^/(intl-[a-z-]+/)?track/`.
- **Contare come domanda solo una sfida che si vede**, non l'iframe `anchor` che c'è sempre, e aspettare le righe fino al limite di
  sempre. Da sola questa correzione non basta in italiano: senza la prima, la porta ricaricherebbe a 4 s e risponderebbe `no_answer` a 12 s.
- Dalla lettura del codice della stessa versione, non ancora provate:
  - La pagina resta solo 6 s, così quasi ogni ricerca ricarica tutto il lettore web. Meglio tenerla finché la ricerca di myGlass è aperta.
  - Oggi i limiti sono due, 12 s e 13,5 s (`DoorSearch.kt`, righe 84 e 92-95), e il secondo risponde senza le righe già lette. Meglio un
    limite solo, contato dalla richiesta, che risponda con le righe già lette. myGlass aspetta 15 s.
  - Le parole potrebbero arrivare al router della pagina prima di `onPageFinished`.
  - Una ricerca su YouTube svuota la cache del motore web («the web engine's cache emptied»).

Non visto:
- il telefono vero;
- la pagina dentro il motore web di myCar. Che anche lì i link siano `/intl-it/` è dedotto: è lo stesso motore con la stessa lingua;
- un account Spotify;
- la lingua `it` senza regione.

Per l'emulatore, la prova costruisce myCar da `a49b86ef` con due righe cambiate, solo nella sua copia: il certificato di prova in
`DoorPact.kt` e x86_64.

## 2. La voce di myCar in italiano

Viene dalla lettura del codice di `a49b86ef`, riletta da chi non l'ha fatta. Non è stata provata sul telefono.
- In italiano scrive solo **Parakeet multilingue**: 640 MB, circa 800-950 MB di memoria. Kroko, che ascolta mentre si parla, sa solo
  l'inglese. Senza Parakeet l'assistente va in inglese («Listening…»).
- **Parakeet c'è quasi mai quando serve.** Si carica solo dopo 2 minuti di guida, con circa 2,8 GB liberi. Si scarica 5 minuti dopo
  l'ultimo comando, alla fine di ogni viaggio e quando la connessione cade. Così un comando in italiano di solito aspetta il caricamento
  («…»), e sotto 1,8 GB liberi dice «manca memoria».
- A Parakeet non si può dire in che lingua ascoltare: la indovina, e sulle frasi corte a volte sbaglia. Whisper small (circa 450 MB),
  che myCar ha già per il cinese, la lingua la accetta. Proposta: usarlo anche per l'italiano.
- Se si preme di nuovo mentre Parakeet si carica, dopo 10 s esce «Il microfono non è disponibile adesso.». Meglio dire che si sta caricando.
- La voce che risponde: su GrapheneOS la sintesi ha solo l'inglese. SherpaTTS (F-Droid) potrebbe dare voci italiane, da provare.
- I tempi del disegno («5 su 5 in un terzo di secondo») vengono da un modello già caricato, su una macchina grande e con voci
  sintetiche. Vanno misurati sul telefono.
