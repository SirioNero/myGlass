package io.github.sirionero.myglass.search

import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

/*
 * The songs and films that myCar finds in the services used there, through its door (the pact of myCar and the search, in
 * docs/SOURCES.md): which row each of its services has among those of the music and video apps, when myCar is asked what it has,
 * what its answers are worth, and what each of its errors says. Pure, with tests (CarSongsTest); the questions are in KinDoor, what
 * the search knows of myCar in Family, and the rows are those of the music apps (PlayerBlock).
 */

/** How old what myCar said of its services may be before the first letter of a search asks it again ([helloDue]). */
internal const val CAR_FRESH = 10 * 60_000L

/** How long myGlass waits for what myCar finds: its door gives up after 12 seconds. */
internal const val CAR_ANSWERS = 15_000L

/** How many songs myCar is asked for: as many as its door gives. */
internal const val CAR_SONGS = 10

/** No more of the words go to myCar than its door takes. */
internal const val CAR_WORDS = 100

/** How long a cover that myCar gives may take: it fetches it when it is opened, up to 5 seconds. */
internal const val CAR_COVER_TIME = 5_500L

/** What the key of the row of a service of myCar without its app begins with ([PlayerApp.key]). */
internal const val CAR_ROW = "mycar "

/**
 * What myCar answers for in the search, as it said it last: whether it was [ready] for myGlass, and the [services] that it had on
 * then, none when it was not. In a file of no_backup, out of every copy, so that the rows are right from the first frame, with
 * myGlass just started and nothing asked: of each service its id, its name, its kind, whether it answers and its app, and nothing
 * else.
 */
@Serializable
internal data class CarKept(val ready: Boolean = false, val services: List<KeptService> = emptyList())

@Serializable
internal data class KeptService(val id: String, val name: String, val video: Boolean = false, val answers: Boolean = false, val app: String? = null)

/** What is kept of what myCar said to hello: its services where it is ready for myGlass, in a version this myGlass speaks; else none. */
internal fun keptOf(hello: CarHello): CarKept =
    if (hello.version >= CAR_PACT && hello.state == CarState.Ready) CarKept(true, hello.services.map { KeptService(it.id, it.name, it.video, it.answers, it.app) }) else CarKept()

/** The services that were kept, as the rows have them: their icons are asked of the door, by their ids. */
internal fun CarKept.services(): List<CarService> = services.map { CarService(it.id, it.name, it.video, null, it.answers, it.app) }

/** The apps of the phone, by package, that a service of myCar answers for with what it finds, as it was [kept]: the page says so of them. */
internal fun carAnswers(kept: CarKept): Set<String> = kept.services.filter { it.answers }.mapNotNullTo(HashSet()) { it.app }

/** What the page says under an app that a service of myCar answers for. */
internal enum class CarLine {
    /** That it answers here, through myCar. */
    Answers,

    /** That it answers through myCar, and that turned on it also plays at once what it finds. */
    PlaysOnceOn,

    /** That it answers through myCar, and plays at once what it finds. */
    Plays,
}

/**
 * For an app that [plays] at once what it finds for some words, by its own switch [on]: the row of its service has the button that
 * plays at once only while the app is on for the search ([carRows]). One that doesn't play at once only answers.
 */
internal fun carLine(plays: Boolean, on: Boolean): CarLine = when {
    !plays -> CarLine.Answers
    on -> CarLine.Plays
    else -> CarLine.PlaysOnceOn
}

/**
 * Whether the first letter of a search asks myCar what it has now: only where it was ready for myGlass the last time it was asked
 * ([listed]), as one that has said no yet is woken by nothing of the search, and that was longer ago than [CAR_FRESH], or not in this
 * life of the process ([heard] null). Never because a search opens, nor at each letter: the first letter of a search is the only
 * moment, and what it changes counts from the next search.
 */
internal fun helloDue(listed: Boolean, heard: Long?, now: Long): Boolean = listed && (heard == null || now - heard >= CAR_FRESH || now < heard)

/**
 * How long after the door first had no icon of a service an empty answer says that myCar could not fetch it: it begins to fetch one
 * the first time it is asked for it, and has it a few seconds later, while a search closed sooner, or a slow door, says nothing yet.
 * The rows ask again after 3 and then 10 seconds (ICON_AGAIN in PlayerBlock), so a row that stays has its third try past this.
 */
internal const val ICON_FETCH = 10_000L

/**
 * How long, after those tries, an icon that never came is not asked again: each ask wakes myCar, which goes to the site of that
 * service for it, and at each search, with nobody touching anything, the site would see the moment.
 */
internal const val ICON_REST = 60 * 60_000L

/**
 * When the door had no icon of a service, on the clock that runs since the phone is on: the [first] empty answer, and the one at
 * least [ICON_FETCH] later, which begins the [rest] of [ICON_REST], if it came.
 */
internal data class IconMissed(val first: Long, val rest: Long? = null)

/**
 * Whether the icon of a service is asked of the door [now]: where it has had none yet ([missed] null), at each try and each search
 * until the rest begins, and after that only once [ICON_REST] has gone by, or where the clock went back, as the one that runs since the
 * phone is on does when the phone restarts.
 */
internal fun iconDue(missed: IconMissed?, now: Long): Boolean {
    val rest = missed?.rest ?: return true
    return now < rest || now - rest >= ICON_REST
}

/**
 * What is marked once the door has no icon of a service again [now]: the rest begins where myCar had the time to fetch it since the
 * first empty answer; where it is over, or the clock went back, all begins again from this answer.
 */
internal fun iconMissed(missed: IconMissed?, now: Long): IconMissed = when {
    missed == null || now < missed.first -> IconMissed(now)
    missed.rest != null -> if (iconDue(missed, now)) IconMissed(now) else missed
    now - missed.first >= ICON_FETCH -> missed.copy(rest = now)
    else -> missed
}

/**
 * What myCar is for the search that is open: the [services] that it answers for, who it is by its certificate ([signed]), and the
 * name that Android gives it ([label]). Taken when a search opens: in one that is open no row changes what it does under a finger.
 */
internal data class CarRows(val services: List<CarService> = emptyList(), val signed: Signed? = null, val label: String = "myCar")

/**
 * The rows of the music and video apps once myCar answers for its [services]: each has one, and never two. One whose app is on the
 * phone is the row of that app, with its icon and the name that Android gives it: of the apps that are [lit], or of [all] the music
 * apps, where it is not on (then without the button that plays at once, which sends the words to the app), or of the other apps of
 * the phone ([label], by package; null for one that is not there). One without is a row of its own, by the name of the service, as
 * myCar is the app that answers ([car]). Two services with the same app: the first has it. The apps that are lit and that no service
 * answers for are as they were. The music first, then the videos; in each first who brings here what it finds, by what it can do (a
 * service that answers, an app that may be asked) and not by whether it has just said no: in a search that is open nothing moves.
 * Then each by name. Of the videos one row is there before «Mostra altri», and by name alone it was RaiPlay, which opens on its
 * results, with YouTube behind it.
 */
internal fun carRows(lit: List<PlayerApp>, all: List<PlayerApp>, services: List<CarService>, car: Signed, label: (app: String) -> String?): List<PlayerApp> {
    val taken = HashSet<String>()
    val answered = services.distinctBy { it.id }.map { service ->
        val medium = if (service.video) Medium.Video else Medium.Music
        val app = service.app?.takeIf { it != car.app && it !in taken }
        val own = app?.let { one -> lit.firstOrNull { it.app == one } ?: all.firstOrNull { it.app == one }?.copy(playsFrom = null) }
        val named = if (own == null && app != null) label(app) else null
        when {
            own != null -> own.copy(medium = medium, car = service)
            named != null -> PlayerApp(Signed(app!!, ""), null, named, null, medium = medium, car = service)
            else -> PlayerApp(car, null, service.name, null, medium = medium, car = service)
        }.also { if (it.car?.app == it.app) taken += it.app }
    }
    return (lit.filter { it.app !in taken } + answered).sortedWith(compareBy({ it.medium }, { if (it.car?.answers ?: it.browses) 0 else 1 }, { it.label.lowercase() }))
}

/** Why a service of myCar did not look, as its door says it. */
internal enum class CarTrouble {
    /** The service wants a sign-in, which is made in myCar, under Music. */
    SignIn,

    /** The phone is offline. */
    Offline,

    /**
     * The door found no answer in the page of the service: it did not answer in its time, changed its page, or asks whether it is a
     * human. The door of myCar 0.8.5 says it also where it can't read the page, after two and a half seconds without rows.
     */
    NoAnswer,

    /** myCar is in a car: its door does not look, not to touch the page that plays. */
    Driving,

    /** The door is not ready for myGlass, or the service was turned off in myCar. */
    Off,

    /** A service that the door does not know, or no words. */
    Unknown,

    /** Stopped by a newer question, or by myGlass. */
    Stopped,
}

/** The error that the door says with [word], as the pact names them; one that this myGlass doesn't know is as no answer. */
internal fun carTrouble(word: String): CarTrouble = when (word) {
    "sign_in" -> CarTrouble.SignIn
    "offline" -> CarTrouble.Offline
    "no_answer" -> CarTrouble.NoAnswer
    "driving" -> CarTrouble.Driving
    "off" -> CarTrouble.Off
    "unknown" -> CarTrouble.Unknown
    "stopped" -> CarTrouble.Stopped
    else -> CarTrouble.NoAnswer
}

/** What the row of a service says under its name, for an error of myCar: in a true sentence of its own. */
internal enum class CarSays {
    /** «Spotify asks you to sign in: do it in myCar, under Music». */
    SignIn,

    /** «The phone is offline». */
    Offline,

    /**
     * «myCar found no answer in Spotify»: its door gave up, in its time or long before it, and not myGlass waiting. Not «myCar didn't
     * answer in time», which is what the row says where nothing came from the door in time, or nothing at all (Heard.Late, carHeard).
     */
    NoAnswer,

    /** «myCar is in the car, and doesn't search now». */
    Driving,
}

/**
 * What the row says for [this] error: null for those after which it says again what it said before its touch, with what came under it
 * from the touch ([allShown]): Off and Unknown, after which myCar is asked hello again and the rows are what that says, the row of the
 * app or none; and Stopped, by a newer question or by myGlass, after which nothing is said.
 */
internal val CarTrouble.says: CarSays?
    get() = when (this) {
        CarTrouble.SignIn -> CarSays.SignIn
        CarTrouble.Offline -> CarSays.Offline
        CarTrouble.NoAnswer -> CarSays.NoAnswer
        CarTrouble.Driving -> CarSays.Driving
        CarTrouble.Off, CarTrouble.Unknown, CarTrouble.Stopped -> null
    }

/** Whether myCar is asked hello again after [this] error: what it answers for may have changed, and the row with it. */
internal val CarTrouble.hellosAgain: Boolean get() = this == CarTrouble.Off || this == CarTrouble.Unknown

/** What myCar found for some words in a service, or why it did not ([trouble]); and the [page] of all its results, where there is one. */
internal data class CarAnswer(val trouble: CarTrouble?, val songs: List<Track>, val page: String?)

/** One answer of the door, as it comes: each of its texts, before anything of it is believed. */
internal data class CarSaid(val title: String?, val by: String?, val art: String?, val open: String?)

/**
 * A song or a video of an answer of the door of [service], as it is shown: its title and who sings it as one line of text each
 * ([told]); its cover only at the address of that same [door], as art ([carArt]); and where it opens only at an address of its
 * service ([carLink]), which is its id: without one it is none.
 */
internal fun carTrack(said: CarSaid, service: String, door: String): Track? {
    val link = carLink(said.open, service) ?: return null
    val title = told(said.title) ?: return null
    return Track(link, title, told(said.by), said.art?.takeIf { carArt(it, door) }, link)
}

/** Whether [address] is the cover of a song at the door, at [door]: as its pact says them, and nothing else that a door could point at. */
internal fun carArt(address: String, door: String): Boolean =
    address.startsWith("content://$door/art/") && ART.matches(address.removePrefix("content://$door/art/"))

private val ART = Regex("""[A-Za-z0-9._~%-]{1,200}""")

/**
 * What the door of myCar at [door] said for a question to [service]: its [error] by name, or its songs ([results]: each believed
 * only as [carTrack] says, once, and [CAR_SONGS] at the most), with the [page] of all the results where it is one of the service
 * ([carLink]). Without an error and without results it said nothing that the pact has: as no answer.
 */
internal fun carAnswer(error: String?, results: List<CarSaid>?, page: String?, service: String, door: String): CarAnswer {
    val all = carLink(page, service)
    if (error != null) return CarAnswer(carTrouble(error), emptyList(), all)
    results ?: return CarAnswer(CarTrouble.NoAnswer, emptyList(), all)
    return CarAnswer(null, results.asSequence().take(CAR_SONGS * 2).mapNotNull { carTrack(it, service, door) }.distinctBy { it.id }.take(CAR_SONGS).toList(), all)
}

/**
 * What a row of a service of myCar has [heard] from its door: its songs, its error, or that it said nothing in time ([Heard.Late]).
 * Nothing is also where the door gave nothing at once: myCar died while it was asked, its door said nothing, or is no longer the
 * door that was found (KinDoor.search). Each time who did not answer is myCar, whom myGlass asked, and not the service: the row says
 * «myCar didn't answer in time», and a touch asks again.
 */
internal fun carHeard(answer: CarAnswer?): Heard = when {
    answer == null -> Heard.Late
    answer.trouble == null -> Heard.Songs(answer.songs, page = answer.page)
    else -> Heard.Trouble(answer.trouble, answer.page)
}

/** The page of all the results that the door gave with what a row has heard; none for anything else. */
internal val Heard.doorPage: String?
    get() = when (this) {
        is Heard.Songs -> page
        is Heard.Trouble -> page
        Heard.Asking, Heard.Refused, Heard.Late -> null
    }

/**
 * Whether «All the results in …» is under the row of a service of myCar that has [heard] something, after its songs or in their
 * place: where its door gave the page of its results ([doorPage]) or, where it gave none, as when it said nothing in time, where the
 * app of the service has a page or a search of its own ([own]). So also from the touch, while myCar is asked, where the app has its
 * own: who does not want to wait goes there with the words, and when the answer comes it stays. And it stays where the question
 * ends in nothing that the row says, a stop (another row of myCar asked, as [stopped]), or myCar off or not knowing the service: the
 * row says again what it said before its touch, and what came under it from the touch is still there, so that nothing under it comes
 * up under a finger, as the row that was touched to stop it. Not before a touch.
 */
internal fun allShown(heard: Heard?, own: Boolean): Boolean = when (heard) {
    is Heard.Songs -> heard.page != null || own
    is Heard.Trouble -> if (heard.trouble.says != null) heard.page != null || own else own
    Heard.Late, Heard.Asking -> own
    Heard.Refused, null -> false
}

/**
 * Whether a touch on the row of a service of myCar asks its door, after what the row has [heard] for the words that are typed:
 * before a touch it does, and after an error, a stop or nothing in time it asks again, once for each touch. Not while it is asked:
 * asked again, the door would let go of the question and begin it anew, and the wait with it, for who touches again because nothing
 * comes. Nor once the songs of a service that [answers] are under the row, or that it found none: that is its answer for these
 * words, and asked again it would give it again, after a wait in which all under the row is gone. One that only gives the page of
 * its results, which opens at once, asks for it at each touch.
 */
internal fun asksDoor(heard: Heard?, answers: Boolean): Boolean = when (heard) {
    Heard.Asking -> false
    is Heard.Songs -> !answers
    is Heard.Trouble, Heard.Late, Heard.Refused, null -> true
}

/**
 * Whether a touch on the row known by [key] asks the door of myCar for [words], by these answers: what the row has heard for other
 * words is not for these, which are asked as before any touch ([asksDoor]).
 */
internal fun List<Reply>.asksDoor(key: String, words: String, answers: Boolean): Boolean =
    asksDoor(firstOrNull { it.app == key && it.words == words }?.heard, answers)

/**
 * The answers once the question to myCar of the row known by [key], when it was [asked], is let go before it answered, as another
 * row of myCar touched stops it at the door: as after a stop ([CarTrouble.Stopped]), the row says again what it said before its
 * touch, and a touch asks again ([asksDoor]); and what came under it from the touch stays for these words ([allShown]), as gone it
 * would have all under it come up, the row that was just touched too, under the finger. One that has answered already keeps it.
 */
internal fun List<Reply>.stopped(key: String, asked: Long): List<Reply> = map {
    if (it.app == key && it.asked == asked && it.heard == Heard.Asking) Reply(it.words, key, Heard.Trouble(CarTrouble.Stopped, null), asked) else it
}

/**
 * Whether the question to myCar of the row known by [key], when it was [asked], is still waited for: its row says that it is asked.
 * Of one that was let go meanwhile ([stopped]), or whose words are gone, nothing that comes is read.
 */
internal fun List<Reply>.stillAsked(key: String, asked: Long): Boolean = any { it.app == key && it.asked == asked && it.heard == Heard.Asking }

/**
 * What [ask] gives, asked again after each of [waits] while it gives nothing, or nothing: myCar fetches the icon of a service the first
 * time it is asked for it, and has it a few seconds later (CarMark in PlayerBlock).
 */
internal suspend fun <T : Any> askedAgain(waits: List<Long>, ask: suspend () -> T?): T? {
    ask()?.let { return it }
    for (wait in waits) {
        delay(wait)
        ask()?.let { return it }
    }
    return null
}
