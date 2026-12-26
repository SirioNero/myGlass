package io.github.sirionero.myglass.search

/*
 * The pact with an app that gives results to the search, which is docs/SOURCES.md: the words that cross from one app to the
 * other, and what myGlass makes of them. What is not written here is not understood; and what a source says of a button
 * counts only as far as the table of [ThingKind] goes.
 */

/** The version of the pact that this myGlass speaks, which is also the oldest one that it understands. */
internal const val PACT = 1

/** No more rows than these are read. */
internal const val MOST_THINGS = 2000

/** How long a text may be: a longer one is cut. But an id that is cut is that of something else, and its row is left out. */
private const val ID = 200
private const val TITLE = 100
private const val PLACE = 60
private const val WORDS = 200
private const val UNIT = 12
private const val VALUE = 24
private const val CODE = 20

/** What a touch asks a thing to do. It says where the thing goes, never "the other way". */
enum class Verb(val code: String) {
    On("on"),
    Off("off"),
    Open("open"),
    Close("close"),
    Stop("stop"),
    Start("start"),
    Dock("dock"),
    Play("play"),
    Pause("pause"),
    Press("press"),
    Run("run"),
}

/**
 * What a thing of a house is. Only what has [verbs] here may have a button, and only for those, whatever its source says:
 * what lets somebody into the house, and what myGlass doesn't know, has none. [twice] is what nobody can tell the effect of:
 * a switch may be a lamp or a gate, and a scene anything. That wants a second touch.
 *
 * It is also looked for by the [words] that people call it by, in both languages, as an app is by what it is for: of the
 * lamps of a house few are called "light", and nobody who types "luci" is after a name.
 */
enum class ThingKind(val code: String, val verbs: Set<Verb> = emptySet(), val twice: Boolean = false, words: String = "") {
    Light("light", setOf(Verb.On, Verb.Off), words = "light, lights, lamp, luce, luci, lampada, lampade"),
    Fan("fan", setOf(Verb.On, Verb.Off), words = "fan, ventilatore, ventola"),
    Blind("blind", setOf(Verb.Open, Verb.Close, Verb.Stop), words = "blind, blinds, shutter, curtain, tapparella, tapparelle, persiana, tenda, tende"),
    Media("media", setOf(Verb.Play, Verb.Pause), words = "speaker, player, tv, television, cassa, lettore, televisore, televisione"),
    Vacuum("vacuum", setOf(Verb.Start, Verb.Dock), words = "vacuum, robot, aspirapolvere"),
    Switch("switch", setOf(Verb.On, Verb.Off), twice = true, words = "switch, plug, socket, interruttore, presa, prese"),
    Climate("climate", setOf(Verb.On, Verb.Off), twice = true, words = "climate, thermostat, heating, air conditioner, clima, termostato, riscaldamento, condizionatore"),
    Scene("scene", setOf(Verb.Run), twice = true, words = "scene, scena"),
    Script("script", setOf(Verb.Run), twice = true, words = "script"),
    Button("button", setOf(Verb.Press), twice = true, words = "button, pulsante"),
    Door("door", words = "door, porta"),
    Gate("gate", words = "gate, cancello"),
    Garage("garage", words = "garage"),
    Lock("lock", words = "lock, serratura"),
    Alarm("alarm", words = "alarm, allarme, antifurto"),
    Sensor("sensor", words = "sensor, sensore"),
    Other("other"),
    ;

    val words: List<Name> = if (words.isEmpty()) emptyList() else words.split(", ").map(::Name)

    companion object {
        fun of(code: String): ThingKind = entries.find { it.code == code } ?: Other
    }
}

/** How a thing is, where a word says it: what is written on the screen for it depends on what the thing is. */
enum class How(val code: String) {
    On("on"),
    Off("off"),
    Open("open"),
    Closed("closed"),
    Opening("opening"),
    Closing("closing"),
    Locked("locked"),
    Unlocked("unlocked"),
    Locking("locking"),
    Unlocking("unlocking"),
    Jammed("jammed"),
    Playing("playing"),
    Paused("paused"),
    Idle("idle"),
    Home("home"),
    Away("away"),
    Cleaning("cleaning"),
    Docked("docked"),
    Returning("returning"),
    Disarmed("disarmed"),
    Arming("arming"),
    Armed("armed"),
    ArmedHome("armed_home"),
    ArmedAway("armed_away"),
    ArmedNight("armed_night"),
    Pending("pending"),
    Disarming("disarming"),
    Triggered("triggered"),

    /** It has stopped, and waits for somebody: a vacuum that is stuck, or full. */
    Error("error"),
    Unavailable("unavailable"),
}

/** How a reading of the house or an action ended, as its source says it, and in the two ways that it can't say. */
enum class Outcome(val code: String?) {
    Ok("ok"),
    Done("done"),
    Sent("sent"),
    Unavailable("unavailable"),
    NotAllowed("not_allowed"),
    Changed("changed"),
    Busy("busy"),
    NoNetwork("no_network"),
    NoAnswer("no_answer"),
    Refused("refused"),
    NotSetUp("not_set_up"),
    Off("off"),

    /** The source has not said how it ended: it fell, it threw, it gave nothing, or it took too long. */
    Silent(null),

    /** It said something that this version doesn't know. */
    Unknown(null),
    ;

    companion object {
        /** What the text of a source means; when there is none it has not answered. */
        fun of(code: Any?): Outcome = if (code == null) Silent else entries.find { it.code == code } ?: Unknown
    }
}

/**
 * One thing of the house, as its source last said it, [at] that time. Its [verb] is the action that a touch would run now, if
 * it may have a button at all, and it [opens] if its source has something to show for it.
 */
data class Thing(
    val id: String,
    val title: String,
    val kind: ThingKind,
    val place: String? = null,
    val words: String? = null,
    val how: How? = null,
    val number: Double? = null,
    val unit: String? = null,
    val value: String? = null,
    val verb: Verb? = null,
    val opens: Boolean = false,
    val at: Long = 0,
) {
    /** How many touches run its [verb]: none when it has no button. */
    val touches: Int get() = if (verb == null) 0 else if (kind.twice) 2 else 1

    /** Whether it says how it is: a scene doesn't. */
    val says: Boolean get() = how != null || number != null || value != null
}

/** A text of a source. A number is one too: a database of another app may have it as it likes. */
private fun text(cell: Any?, most: Int): String? = told(cell as? CharSequence ?: (cell as? Number)?.toString(), most)

private fun Any?.whole(): Long? = (this as? Number)?.toLong()

/**
 * A row of the list of a source, whose columns are asked by their names to [cell]; null for one that is left out. Whatever
 * the source has in there, it is only texts, no longer than they may be, and numbers.
 */
internal fun thingOf(cell: (String) -> Any?): Thing? {
    val id = (cell("id") as? CharSequence)?.takeIf { it.length <= ID && it.isNotBlank() }?.toString() ?: return null
    val title = text(cell("title"), TITLE) ?: return null
    val kind = ThingKind.of(text(cell("kind"), CODE) ?: return null)
    return Thing(id, title, kind, text(cell("place"), PLACE), text(cell("words"), WORDS), opens = cell("opens").whole() == 1L).being(cell)
}

/**
 * The same thing as it is now, from the row of a list or from what comes back with an action. There what is missing is
 * empty: but without the time at which it was read the source knows nothing of the thing, and it stays as it was.
 */
internal fun Thing.now(cell: (String) -> Any?): Thing = if (cell("at").whole() == null) this else being(cell)

/** The same thing as it was seen in [other]. */
internal fun Thing.being(other: Thing): Thing =
    copy(how = other.how, number = other.number, unit = other.unit, value = other.value, verb = other.verb?.takeIf { it in kind.verbs }, at = other.at)

private fun Thing.being(cell: (String) -> Any?): Thing {
    val state = text(cell("state"), CODE)
    val offered = text(cell("verb"), CODE)
    return copy(
        how = How.entries.find { it.code == state },
        number = (cell("number") as? Number)?.toDouble()?.takeIf { it.isFinite() },
        unit = text(cell("unit"), UNIT),
        value = text(cell("value"), VALUE),
        verb = kind.verbs.find { it.code == offered },
        at = cell("at").whole() ?: 0,
    )
}

/** The rows of a list, as [thingOf] reads each: no more than the first [MOST_THINGS], and of two with the same id the first. */
internal fun thingsOf(rows: Sequence<(String) -> Any?>): List<Thing> {
    val ids = HashSet<String>()
    return rows.take(MOST_THINGS).mapNotNull(::thingOf).filter { ids.add(it.id) }.toList()
}

/** What a source has last said of itself, or done. */
enum class Said {
    /** It was not asked yet. */
    Nothing,
    Ready,

    /** The person has not allowed myGlass there. */
    Off,

    /** It is not ready itself, whatever the reason. */
    NotSetUp,

    /** It does not know this myGlass, and gives it nothing. */
    Refuses,

    /** It does not answer. */
    Silent,

    /** It speaks a version of the pact that this myGlass doesn't understand any more, */
    Older,

    /** or doesn't understand yet. */
    Newer,
    ;

    /** Whether it may have something to give: if not it is by its own word, and nothing stays of what it had given. */
    val gives: Boolean get() = this == Nothing || this == Ready || this == Silent
}

/** What a source answers when myGlass says hello: how many things it has in all, and a number that changes when their list does. */
internal class Greeting(val said: Said, val count: Int = 0, val stamp: Long? = null)

/** The answer to a hello, whose keys are asked by their names to [cell]; null for one that doesn't even say its version. */
internal fun greeting(cell: (String) -> Any?): Greeting? {
    val version = cell("version").whole() ?: return null
    return when {
        version < PACT -> Greeting(Said.Older)
        version > PACT -> Greeting(Said.Newer)
        cell("state") == "off" -> Greeting(Said.Off)
        cell("state") != "ready" -> Greeting(Said.NotSetUp)
        // Things of another sort, that only a newer myGlass would know how to show.
        cell("what") != "home" -> Greeting(Said.Newer)
        else -> Greeting(Said.Ready, cell("count").whole()?.coerceIn(0, Int.MAX_VALUE.toLong())?.toInt() ?: 0, cell("stamp").whole())
    }
}
