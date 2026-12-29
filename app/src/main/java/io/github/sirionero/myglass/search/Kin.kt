package io.github.sirionero.myglass.search

import kotlinx.serialization.Serializable

/*
 * "Found myCar": the apps of the same author that can answer in the search, and the card over the Home that offers to add them
 * there. Who they are, when the card comes and when it doesn't, what a yes turns on, what a "Not now" remembers, and what the page
 * of the search says of them: pure, with tests (KinTest). Android is asked in Family.kt, myCar through its door in KinDoor.kt, and
 * the card is FamilyCard.kt.
 */

/** One of the family, by its package, in the order that the card names them. */
internal enum class Kin(val app: String) {
    /** myCar: songs and films from the services used there, through its door ([KinDoor]). It is signed as myGlass is. */
    Car("io.github.sirionero.mycar"),

    /** Plancia: the lights, the rooms and the people of a house, as the house of the search. */
    House("it.plancia.ha"),

    /** Xonos: its songs, as one of the music apps. */
    Music("it.xonos.ma");

    companion object {
        fun of(app: String): Kin? = entries.firstOrNull { it.app == app }
    }
}

/** What one of the family can do for the search, as it is on the phone now. */
internal enum class Can {
    /** Nothing that this myGlass could ask: a version before its door. Only the page says so, of myCar ([toUpdate]). */
    Older,

    /** It can be added: myCar has its door, Plancia its house, Xonos lets the search look in it. */
    Answer,

    /** It is added already: as the switch of the page says, or for myCar as its door says. */
    Added,
}

/**
 * One of the family on this phone: installed, opened from the list of the apps, signed as it always is ([kinTrusted]), with the
 * name that Android gives it ([label]) and what it [can] do. One that is none of that isn't one.
 */
internal data class KinApp(val kin: Kin, val label: String, val can: Can)

/** The apps of the family that the card was shown for on this phone, by their packages: in a file that goes into no copy. */
@Serializable
internal data class Asked(val apps: Set<String> = emptySet())

/** Who the card is about: those that can be added and that it was never shown for, in the order of [Kin]. None: no card. */
internal fun toAsk(apps: List<KinApp>, asked: Asked): List<KinApp> = toAdd(apps).filter { it.kin.app !in asked.apps }

/** Who the row at the top of the page of the search is about, which opens the card again: those that can be added, asked or not. */
internal fun toAdd(apps: List<KinApp>): List<KinApp> = apps.filter { it.can == Can.Answer }.sortedBy { it.kin }

/** A myCar before its door: only the page says that this version of it doesn't answer, to who opens it; the Home says nothing of it. */
internal fun toUpdate(apps: List<KinApp>): KinApp? = apps.firstOrNull { it.kin == Kin.Car && it.can == Can.Older }

/** The card has gone, whichever way: what it was [about] is never asked again by itself. A yes too, which turned them on. */
internal fun Asked.after(about: List<KinApp>): Asked = copy(apps = apps + about.map { it.kin.app })

/**
 * The Home, as the card sees it: it comes only over one that is there alone, and still.
 *
 * @param front the Home is in front and has the focus: neither Android nor another app is over it
 * @param bare nothing is open on it: the search or the list, a folder, a menu, a question, a page, the changing of the Home; and no
 *   finger is carrying anything
 * @param welcomed the welcome of the first time was there in this life of the process: who has just met myGlass is not asked more
 * @param back it has come back in front, or an app has come or gone, since the last time the card could have come, or since the
 *   process began
 */
internal data class HomeNow(val front: Boolean, val bare: Boolean, val welcomed: Boolean, val back: Boolean)

/** Whether the card may come now, if the Home stays so for [ui.Motion.FOUND_STILL] without a touch: a touch starts that again. */
internal fun HomeNow.mayCome(): Boolean = front && bare && !welcomed && back

/** What a yes turns on, for each of [about]: what the page of the search turns on for it, and nothing else. */
internal sealed interface Turn {
    /** myCar is told the yes, which its door keeps: the services that it lists answer the search ([KinDoor.allow]). */
    data object Car : Turn

    /** The house, as its switch in the page does: for Plancia, which may want a page of its own after that. */
    data object House : Turn

    /** The switch of [app] among the music apps. */
    data class Player(val app: String) : Turn
}

internal fun turns(about: List<KinApp>): List<Turn> = about.map {
    when (it.kin) {
        Kin.Car -> Turn.Car
        Kin.House -> Turn.House
        Kin.Music -> Turn.Player(it.kin.app)
    }
}

/**
 * The names of [about] as the title of the card and the row of the page say them: "myCar", "myCar and Xonos", "myCar, Plancia and
 * Xonos", with the word for [and] of the language, which goes with the name after it: at the end of a line it would seem to say that
 * more is to come. Where the last name has that word in it already ("timers and alarms") it is not said twice: "new events, timers
 * and alarms", not "new events and timers and alarms".
 */
internal fun named(about: List<String>, and: String): String = when (about.size) {
    0 -> ""
    1 -> about[0]
    else -> {
        val last = about.last()
        about.dropLast(1).joinToString(", ") + (if (" $and " in last.replace(HARD, ' ')) ", " else " $and$HARD") + last
    }
}

/** A space that is no place to go on to the next line. */
private const val HARD = '\u00A0'

/** The version of the pact with myCar that this myGlass speaks: a door that speaks an older one is as none. */
internal const val CAR_PACT = 1

/** No longer than this, the name of a service of myCar, or of an app of the family. */
internal const val KIN_NAME = 40

/** What myCar's door says of itself to hello ([KinDoor]), as much of it as myGlass takes: no account, no address, nothing else. */
internal data class CarHello(val version: Int, val state: CarState, val services: List<CarService>)

/** Whether somebody said yes to myGlass, there or on the card: not yet, yes, or turned off in myCar. */
internal enum class CarState { Ask, Ready, Off }

/**
 * A service that myCar has on, by its [id], with its own [name], and whether it gives films ([video]) or songs; its icon is at
 * [icon], an address of the door, where there is one. Whether it [answers] the search with what it finds, or only says the page of
 * its results; and its [app] of the phone, by its package, where it has one.
 */
internal data class CarService(val id: String, val name: String, val video: Boolean, val icon: String?, val answers: Boolean = false, val app: String? = null)

/** What a service of myCar has beside its name in the card "Found myCar". */
internal enum class ServiceMark { App, Door, Letter }

/**
 * The icon of its app, where the phone has it ([own]), as the rows of the search have: the door is not asked for one then. Else the
 * one the door gives, where it has given it ([door]); else its first letter.
 */
internal fun serviceMark(own: Boolean, door: Boolean): ServiceMark = when {
    own -> ServiceMark.App
    door -> ServiceMark.Door
    else -> ServiceMark.Letter
}

/**
 * How round the corners of the card "Found myCar" are, in dp: as those of the [screen] at the bottom, which Android says, or none, as
 * far in as the card is from the edge ([side]), and never less than [least]. With a corner of 45 dp they are 32.4, and follow it.
 */
internal fun cardRound(screen: Float?, side: Float, least: Float): Float = maxOf(least, (screen ?: 0f) - side)

/** The state that the door says with [word]; null for one that this myGlass doesn't know, which says nothing. */
internal fun carState(word: String?): CarState? = when (word) {
    "ask" -> CarState.Ask
    "ready" -> CarState.Ready
    "off" -> CarState.Off
    else -> null
}

/**
 * A service as the door gives it, or null where it says it in a way that this myGlass doesn't take: its id is as the pact writes
 * them ("spotify", "cinema:youtube.com"). Its icon only at the address of that same door, the [door], for that same service: never
 * anything else that a door could point at.
 */
internal fun carService(id: String?, name: String?, kind: String?, icon: String?, door: String, answers: Int = 0, app: String? = null): CarService? {
    if (id.isNullOrEmpty() || id.length > 100 || id.any { !(it in 'a'..'z' || it in '0'..'9' || it in "._:-") }) return null
    val shown = told(name, KIN_NAME) ?: return null
    val video = when (kind) {
        "music" -> false
        "video" -> true
        else -> return null
    }
    val at = "content://$door/icon/"
    // Its app by a name that a package can have, and nothing else: one that is not, is none.
    val own = app?.takeIf { it.length <= 200 && PACKAGE.matches(it) }
    return CarService(id, shown, video, icon?.takeIf { it == at + id || it == at + id.replace(":", "%3A") }, answers == 1, own)
}

private val PACKAGE = Regex("""[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+""")

/** What myCar can do for the search, with its [door] or without, and what that said to hello; none where it didn't answer. */
internal fun carCan(door: Boolean, hello: CarHello?): Can? = when {
    !door -> Can.Older
    hello == null -> null
    hello.version < CAR_PACT -> Can.Older
    hello.state == CarState.Ready -> Can.Added
    else -> Can.Answer
}

/**
 * What Plancia can do, with its [door] or without: added where the house is [chosen] and was allowed here for it ([granted]),
 * whatever it says now; else free to turn on, also where it was on in a copy. A version before its door is said by the switch of
 * the house, in the page, and not here.
 */
internal fun houseCan(door: Boolean, chosen: Boolean, granted: Boolean): Can? = when {
    !door -> null
    chosen && granted -> Can.Added
    else -> Can.Answer
}

/** What Xonos can do: nothing where it isn't [listed] among the music apps, as one that lets nobody look in it isn't. */
internal fun musicCan(listed: Boolean, on: Boolean): Can? = if (!listed) null else if (on) Can.Added else Can.Answer
