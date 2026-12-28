# Lo sfondo della Home, e il vetro sopra una foto

- Lo sfondo della Home: la foto di un tema (`photos` in `settings.json`) o quella dietro a tutti (`photo`), e per ogni
  immagine come sta sullo schermo (`lays`, col nome della foto, o con l'id del tema per il suo sfondo): il punto al
  centro, l'ingrandimento, la sfocatura, lo scurimento (`glass/Lay.kt`, pura, con test). Chi lo mostra chiede
  `Settings.photo` e `Settings.lay`. `makeBackdrop` lo stende, lo sfoca e lo scurisce una volta, e da quello che ne esce
  fa la copia piccola (`Backdrop.soft`): così il vetro, il colore dei nomi e il vetro dietro ai widget delle altre app
  vanno con lo sfondo come si vede. Al blocco schermo e ai colori del telefono arriva la stessa parte della foto, nitida
  e con la sua luce (`Lay.spot`). In "Regola" (`ui/WallpaperEditor.kt`) lo muove la scheda grafica; la Home si rifà
  quando il dito si alza. Le icone che lì stanno sulla foto sono come le avrà la Home, anche girata: quanto è chiara la foto
  sotto il dito lo dice una sua copia piccola (`PhotoLights`), a ventesimi, o si ridisegnerebbero a ogni punto. Coi
  caratteri grandi il pannello può non starci tutto, e allora le scelte scorrono, e sfumano sopra il tasto che resta fermo; o
  può arrivare sopra le icone, e allora non si disegnano (`UnderIcons`), o ne spunterebbe una fetta: si vedono mentre un dito
  muove la foto, quando il pannello non c'è.
- Un tema è disegnato per il suo sfondo, e lì il vetro è esattamente quello del suo file. Sopra una foto, o quello sfondo
  scurito, resta finché ci si legge (`clearOver` in `glass/Cover.kt`, pura, con test): dove la foto è più lontana dal suo
  colore, scritte (4.5:1) e accento (2.1:1) si leggono e il riquadro è ancora del suo colore: uno chiaro, con le scritte
  scure, ha almeno 0,85 della luce del suo colore dove la foto è più scura, uno scuro lo stesso allo specchio. Se no quello
  che sta sulla Home è un velo (qui sotto), e quello che la copre un foglio: il colore del vetro al 92% (`GlassLook.PLANE`, lo
  stesso del piano delle pagine), che è anche dove finisce il cursore "Trasparenza". Il foglio lo dice `Settings.readable`,
  che sa se c'è una foto, con quanto è scuro e quanto è chiaro lo sfondo (`Backdrop.lights`). Un vetro che copre quanto basta
  per leggere, nel colore del vetro, è un grigio a metà: per questo non c'è.
  Il conto si fa quando cambiano tema o sfondo, mai a ogni fotogramma. Chi ha mosso "Trasparenza" decide lui.
  Anche l'ombra è disegnata per il suo sfondo, e lì è com'è nel file. Sopra una foto è nera, e in nessun tema più di 0,12, che
  è quella di Chiaro. Una blu sopra una foto scura è un alone attorno a ogni vetro; e quella di Scuro, 0,30 perché si veda sul suo
  sfondo quasi nero, sopra un tramonto era un riquadro scuro attorno a ogni vetro, la sera, che di giorno non c'era. Lo dice un
  punto solo, `overPhoto` in `glass/Cover.kt`, a `Settings.readable` e a "Regola": anche il velo (qui sotto) prende da lì
  l'ombra.
- Quello che sta appoggiato sulla Home ha l'inchiostro e il vetro della Home; quello che la copre ha quelli del tema. Sopra
  una foto su cui il vetro del tema non può stare c'è un velo solo, con sopra la tinta dei nomi delle app: dock, «Cerca» coi
  punti delle pagine, la barra di "Modifica Home", cartelle chiuse, grandi e aperte, campo e riquadro della ricerca, e la
  lastra che arriva sotto un widget. Di che colore è, e quanto copre, lo dice un punto solo, `veilOver` in `glass/Cover.kt`
  (pura, con test; `Veil`, e `veiled` per il tema che se ne fa). I casi sono due:
  - La foto è dell'altra parte (scura sotto un tema chiaro, o chiara sotto uno scuro): la Home è girata. I nomi hanno l'altra
    tinta, e il vetro del tema con le sue scritte sarebbe un foglio, la cosa più chiara di una Home scura. Il velo è del colore
    del testo del tema. Lì l'accento di un tema chiaro si perde, e tutto sarebbe bianco: un tema può averne un altro per quella
    Home (`turnedAccent`), che prendono l'anello della batteria e, dove stacca 4,5 a 1 in tutta la Home, il giorno e la data; e
    il centro di un quadrante, con la lancetta dei secondi, e il disco di oggi in un mese, che lo hanno senza che il file lo dica
    (`accents` in `widget/WidgetView.kt`).
    L'hanno i quattro chiari di serie: la tinta del loro accento (in Chiaro un azzurro) schiarita quanto basta perché sul velo
    stacchi 3 a 1 sopra qualunque foto. Un accento scelto dall'utente resta il suo.
  - È della stessa parte, ma il vetro del tema non ci si legge dappertutto: Scuro sopra un tramonto. Il velo è del colore
    delle pagine del tema (`GlassTheme.page`), tra quelli che ha il più lontano dalle sue scritte, e quindi quello che copre
    meno: il 45% di `#12161C` dove prima c'erano fogli di ardesia al 92%. È lo stesso allo specchio, con un tema chiaro sopra
    una foto chiara che ha dentro un bosco scuro. Del tema resta tutto il resto, come l'accento dove si vede, e il velo non copre
    mai meno del suo vetro (Carta resta carta).

  Copre dal 30% in su, a passi di 5, il meno che lascia leggere quelle scritte sulla foto dove è più scura e dove è più chiara, e
  il cursore "Trasparenza" muove lui: se c'è un velo si chiede sempre al vetro del file (`Theme.drawn`, `coverOf`), dovunque
  sia il cursore. Della foto lì si lascia fuori un centesimo per capo (`Backdrop.gleams`) e non il decimo di
  `Backdrop.lights`: una lampada in una foto scura non è la foto, ma può stare proprio dietro «Cerca», e la scritta bianca ci
  restava a 2,2:1. Sopra una luce più piccola di quel centesimo si legge ancora un po' meno di quanto dovrebbe. Quello che
  lascia passare è tutto sfocato (`frost` 1, da cui parte il cursore "Sfocatura"), o le linee della foto passerebbero sotto le
  scritte.
  Menu, domande, schede che galleggiano e pagine restano del tema; «Fine» e «Salva» restano nell'accento. Un'icona di vetro va
  con la Home, vetro e disegno (`Theme.icons`; dentro un widget, `Stand.ofHome`): col vetro del tema sarebbe la cosa più
  accesa dello schermo. Solo su una Home girata una nell'accento o nei colori della tavolozza tiene il vetro del tema, per cui
  quei colori sono scelti (sul velo, `Theme.tile`). Su una Home chiara col velo le ombre sono ancora più leggere
  (`BY_DAY`). Su una scura il filo di luce è tutto intorno almeno il 30% (`LINED`), e di più in un tema che ha il filo più debole
  (`rim`), così se ne vede quanto in Chiaro (`LINE_SEEN`; in Scuro è il 51%): dove la foto è quasi nera il velo ha la sua stessa
  luce, e una cartella chiusa si riconosce solo dal filo.
  - È un tema come gli altri, `Theme.home` (`ui/Theme.kt`), calcolato una volta per un tema e il suo sfondo, mai a ogni
    fotogramma; da lui si torna con `Theme.own`. Chi disegna non chiede niente: `OnHome { }` e `OverHome { }` dicono quale
    dei due è `LocalTheme`. Una cartella che si apre è della Home fino in fondo, e non cambia colore a metà strada. Una
    Home senza velo si disegna con lo stesso oggetto di sempre: non un pixel in più (`PlaneTest`).
  - Le foto del debug: `turned-*` è la Home girata, sotto Chiaro, Carta e Scuro (gruppo `turned`); `veil-*` quella dell'altro caso,
    sotto Scuro, Monokai e Chiaro (gruppo `veiled`).
- Il colore della foto, una scelta (di partenza no: chi non la tocca ha la Home di prima). In «Colore in evidenza» il primo dei
  colori è «Dalla foto», col segno di una foto, solo quando sulla Home c'è una foto dell'utente che ha un colore; scelto, la
  scelta del tema è la parola `photo` al posto del colore (`FROM_PHOTO` in `Tuning.accent`). Il colore lo cerca `photoColour`
  (`theme/PhotoColour.kt`, pura, con test) una volta, quando `makeBackdrop` fa lo sfondo di una foto (`Backdrop.colour`), lontano
  dal main thread, su una copia larga 48 px della copia piccola che il vetro ha già, che è la foto come si vede: sei gruppi di
  colori, che cominciano dal più scuro al più chiaro a passi uguali (la stessa foto ha sempre lo stesso colore), e il più vivo
  (il canale più forte più lontano dal più debole) di quelli che sono almeno un ventesimo della foto; nessuno sotto 16 livelli
  (una foto grigia, quasi nera, bianca), e allora la scelta non c'è. Al colore trovato torna la luce che lo scurimento di
  "Regola" gli ha tolto (`darkened`, cioè `shade`), fino a 255, e ai punti no: un colore chiaro scurito è più spento, e schiarito
  per leggersi sulla Home restava un beige quasi grigio. I gruppi si fanno sulla copia scurita, come prima: lo scurimento toglie a
  ogni parte di ogni punto in proporzione, ma la copia si arrotonda a ogni passo (lo scurimento, la copia piccola, la sfocatura), e
  dove due gruppi sono vivi quasi uguali uno scurimento, o un altro Android, può far vincere l'altro. La foto della Preview è così:
  com'è e scurita di 0,55 ha il pesco del tramonto; scurita di 0,3 con Android 17 lo stesso pesco, `#CA9F88` come com'è, e con
  Android 15 l'azzurro del cielo (`turned-photo`, `laid-home-dark-photo`, `turned-photo-dark`).
  `Theme.photoAccent` lo fa più chiaro o più scuro, con la
  sua tinta, da `standingOut` fino a 4,5:1 sul vetro di quella Home (il velo, o il vetro del tema) dove sta sulla foto, chiara
  quanto è in media. Scelto è l'accento di `Theme.home` e di nient'altro (`Theme.litBy`): l'anello e le scritte nell'accento
  dei widget (`stands` lo prende come l'accento di una Home girata, e dove non si legge è del colore del testo), il centro di
  un quadrante e il disco di oggi, le icone di vetro disegnate nell'accento (non su una Home girata, dove tengono i colori del
  tema: `Theme.icons`). Anche sulla lastra del vetro del tema di un widget (la Torcia, una che arriva, una messa dal menu), dove
  la Home non ha un velo: lì quel vetro è il suo, e il colore è contato proprio su di lui (`lit` in `stands` e in
  `drawWidget`); l'inchiostro sulla lastra resta del tema. Dove la Home ha un velo il colore è contato sul velo, e il vetro del
  tema rimasto (gli anelli, un vetro con la trasparenza del suo file) tiene l'accento del tema. Pagine, menu, domande e «Fine» restano del tema
  (`own`), e ad Android vanno i colori di prima. Tolta la foto la scelta resta e l'accento è quello del tema; tornata una
  foto, torna il suo colore. Sta in `settings.json`, quindi anche nella copia; una versione di prima legge `photo` come
  nessun colore, cioè l'accento del tema. La scheda del tema in Aspetto (`ThemeCard`) non lo cerca e resta con l'accento del tema.
