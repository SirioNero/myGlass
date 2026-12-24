# Il "focus" della ricerca di myLab, letto nel sorgente il 24 dicembre 2026

myLab è un'altra applicazione dell'utente, privata: pagine web. Qui c'è solo come si comporta la sua ricerca, letto nel
sorgente: niente codice da copiare (è un altro linguaggio), e di quell'applicazione in questo repository, che è pubblico,
non si scrive altro.

L'utente lo aveva chiesto lì così (16/11/2026): «Giusta l'idea della barra che è più piccola ma che si allarga in modalità
focus». E per myGlass (24/12/2026): «quando attivo la ricerca questa deve essere in modalità focus (tipo come avviene con
la ricerca di Mylab)».

## Cosa si vede

1. **A riposo**: una pillola piccola (alta 36 px), sempre allo stesso posto.
2. **Toccata** (o col tasto «/»): *la stessa barra* si allarga dalla pillola e va in mezzo allo schermo, in alto: parte
   dal rettangolo della pillola (spostata e rimpicciolita, scala = larghezza pillola / larghezza barra, mai sotto 0,3) e
   arriva grande, sfumando da 0 a 1. 220 ms, curva `cubic-bezier(.2, .8, .2, 1)` (parte svelta, arriva morbida).
   La pillola intanto non c'è più al suo posto (è "uscita").
3. **Tutto il resto della pagina va sotto un velo**: scuro al 38% (`rgba(10, 12, 16, .38)`) e sfocato (6 px, saturazione
   110%), che entra in 220 ms. La pagina sotto non scorre e non riceve tocchi.
4. **Il cursore è già nel campo** appena si apre (la tastiera, su un telefono). Il campo è grande: barra alta 54 px
   (50 sul telefono), testo da 16 px, un'ombra larga e morbida sotto.
5. **Prima di scrivere**, sotto la barra: poche proposte pronte (gettoni), centrate, che salgono di 8 px sfumando (220 ms).
   Dopo la prima domanda restano solo le azioni.
6. **I risultati**: un riquadro solo sotto la barra (angoli 20 px, 16 sul telefono), che scorre da sé; le righe entrano una
   dopo l'altra (220 ms, 40 ms di distanza). Larghezza massima 720 px; sul telefono 10 px di margine.
7. **Si chiude** con la X nella barra, con Esc (su un telefono: Indietro), o toccando il velo: la barra torna nella pillola
   (200 ms, lo stesso viaggio al contrario), il velo se ne va (200 ms), e la pillola è di nuovo al suo posto.
8. Aprire un risultato e tornare indietro riporta al focus com'era (la lista, e il risultato da cui si era partiti segnato).
9. Con «riduci il movimento» niente viaggio: compare e basta. Con «riduci la trasparenza» niente sfocatura, velo più scuro
   (62%).
10. Solo `opacity` e `transform`: niente che ricalcoli la pagina mentre si muove.

## Cosa vuol dire per myGlass (da decidere nel progetto)

- La pillola è il tasto "Cerca" della Home (sopra il dock) e il campo in cima all'elenco delle app.
- Il velo è lo sfondo della Home sfocato e scurito: la Home lo disegna già lei (`Backdrop.soft`), quindi costa poco; la
  Home sotto (icone, widget) sparisce o va sotto il velo, e non riceve tocchi.
- Il campo viaggia dal tasto "Cerca" fino in cima, col dito se lo si tira giù dalla Home, da solo se lo si tocca.
- La tastiera è su appena il campo arriva; sullo schermo solo il campo e, sotto, i risultati in un vetro solo.
- Prima di scrivere: le app più usate (ci sono già, per chi apre l'elenco per cercare), e niente altro.
- Indietro, un tocco sul velo o tirare giù chiude: il campo torna nel tasto "Cerca".
