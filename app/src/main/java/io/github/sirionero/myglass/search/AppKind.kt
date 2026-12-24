package io.github.sirionero.myglass.search

/** What an app is for, in the words people look for it with, in English and in Italian whatever the phone speaks. */
enum class AppKind(words: String) {
    Phone("phone, calls, dialer, telefono, chiamate, chiama"),
    Messages("messages, sms, chat, messaggi"),
    Contacts("contacts, address book, contatti, rubrica"),
    Mail("mail, email, e-mail, posta"),
    Browser("browser, internet, web"),
    Camera("camera, photo, qr, qr code, fotocamera, foto, macchina fotografica, codice qr"),
    Clock("clock, alarm, timer, stopwatch, orologio, sveglia, cronometro"),
    Calendar("calendar, events, calendario, agenda, eventi"),
    Calculator("calculator, calcolatrice"),
    Files("files, documents, folders, file, documenti, cartelle"),
    Store("store, market, new apps, negozio, nuove app"),
    Weather("weather, forecast, meteo, previsioni, tempo"),

    // Those that an app says of itself.
    Game("games, giochi, gioco"),
    Audio("music, audio, songs, musica, canzoni"),
    Video("video, movies, film, tv"),
    Image("photos, pictures, gallery, foto, immagini, galleria"),
    Social("social, chat"),
    News("news, newspapers, notizie, giornali"),
    Maps("maps, navigation, directions, mappe, navigatore, strada"),
    Productivity("office, work, productivity, ufficio, lavoro, produttività"),
    Accessibility("accessibility, accessibilità"),
    ;

    val words: List<Name> = words.split(", ").map(::Name)
}
