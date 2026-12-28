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
private const val ROOM = 60
private const val DETAIL = 100

/** No more lists than these are read; and a line of a note is never longer than this, whatever the source takes. */
internal const val MOST_LISTS = 100
internal const val LONGEST_NOTE = 1000

/** How far a bar goes: a level is from none to all of it. */
internal val LEVEL_RANGE = 0..100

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

    /** To that level: how bright a light is, or how loud a player. It is a bar, and never a button. */
    Level("level"),
}

/**
 * What a thing of a house is. Only what has [verbs] here may have a button, and only for those, whatever its source says:
 * what lets somebody into the house, and what myGlass doesn't know, has none. [twice] is what nobody can tell the effect of:
 * a switch may be a lamp or a gate, and a scene anything. That wants a second touch. Only what [levels] may have a bar, which
 * is one touch: a light, how bright, and a player, how loud.
 *
 * It is also looked for by the [words] that people call it by, in both languages, as an app is by what it is for: of the
 * lamps of a house few are called "light", and nobody who types "luci" is after a name.
 */
enum class ThingKind(val code: String, val verbs: Set<Verb> = emptySet(), val twice: Boolean = false, val levels: Boolean = false, words: String = "") {
    Light("light", setOf(Verb.On, Verb.Off), levels = true, words = "light, lights, lamp, luce, luci, lampada, lampade"),
    Fan("fan", setOf(Verb.On, Verb.Off), words = "fan, ventilatore, ventola"),
    Blind("blind", setOf(Verb.Open, Verb.Close, Verb.Stop), words = "blind, blinds, shutter, curtain, tapparella, tapparelle, persiana, tenda, tende"),
    Media("media", setOf(Verb.Play, Verb.Pause), levels = true, words = "speaker, player, tv, television, cassa, lettore, televisore, televisione"),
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

    /** Somebody who lives in the house: where they are, and nothing to do. */
    Person("person", words = "person, people, persona, persone"),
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

    /** The source no longer knows the line of a note that it was asked to take back. */
    Late("late"),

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

/** Where somebody is, in degrees, and when the source last heard it ([at]), if it says. */
data class Position(val lat: Double, val lon: Double, val at: Long? = null)

/**
 * One thing of the house, as its source last said it, [at] that time. Its [verb] is the action that a touch would run now, if
 * it may have a button at all, and it [opens] if its source has something to show for it. It is in its [room], if the source
 * knows that: a name, and the id of the room for the source ([roomId]), which [roomOpens] if the source has something to show
 * for it. The [level] of a light or a player is how far it is turned up, when myGlass may set that: then it has a bar too. A
 * player says what it has on, [detail]; and a person [since] when they are where they are, and where that is, [position], if
 * the source may say it.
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
    val room: String? = null,
    val roomId: String? = null,
    val roomOpens: Boolean = false,
    val level: Int? = null,
    val detail: String? = null,
    val since: Long? = null,
    val position: Position? = null,
) {
    /** How many touches run its [verb]: none when it has no button. */
    val touches: Int get() = if (verb == null) 0 else if (kind.twice) 2 else 1

    /** Whether it says how it is: a scene doesn't. */
    val says: Boolean get() = how != null || number != null || value != null

    /** Where it is, as its row says it: the place that its source gives, or else its room. */
    val where: String? get() = place ?: room
}

/** A text of a source. A number is one too: a database of another app may have it as it likes. */
private fun text(cell: Any?, most: Int): String? = told(cell as? CharSequence ?: (cell as? Number)?.toString(), most)

private fun Any?.whole(): Long? = (this as? Number)?.toLong()

/** A level, from none to all: only a whole number, as a database or a bundle gives it, and nothing that is not one. */
private fun Any?.level(): Int? = (if (this is Long || this is Int || this is Short || this is Byte) (this as Number).toLong() else null)
    ?.takeIf { it >= LEVEL_RANGE.first && it <= LEVEL_RANGE.last }?.toInt()

/** How far north, or east, somebody is: what is no number of degrees is none. */
private fun Any?.degrees(most: Double): Double? = (this as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= -most && it <= most }

/**
 * A row of the list of a source, whose columns are asked by their names to [cell]; null for one that is left out. Whatever
 * the source has in there, it is only texts, no longer than they may be, and numbers.
 */
internal fun thingOf(cell: (String) -> Any?): Thing? {
    val id = (cell("id") as? CharSequence)?.takeIf { it.length <= ID && it.isNotBlank() }?.toString() ?: return null
    val title = text(cell("title"), TITLE) ?: return null
    val kind = ThingKind.of(text(cell("kind"), CODE) ?: return null)
    // Somebody is not in a room of the house as a lamp is. A room is its name and its id, or none.
    val roomId = (cell("room_id") as? CharSequence)?.takeIf { it.length <= ID && it.isNotBlank() }?.toString()
    val room = text(cell("room"), ROOM)?.takeIf { roomId != null && kind != ThingKind.Person }
    return Thing(
        id, title, kind, text(cell("place"), PLACE), text(cell("words"), WORDS), opens = cell("opens").whole() == 1L,
        room = room, roomId = roomId?.takeIf { room != null }, roomOpens = room != null && cell("room_opens").whole() == 1L,
    ).being(cell)
}

/**
 * The same thing as it is now, from the row of a list or from what comes back with an action. There what is missing is
 * empty: but without the time at which it was read the source knows nothing of the thing, and it stays as it was.
 */
internal fun Thing.now(cell: (String) -> Any?): Thing = if (cell("at").whole() == null) this else being(cell)

/**
 * A light after `lights` has brought those of its room where [verb] says, with that [level], as the source answered in [cell]:
 * on or off, and as bright as the level when there was one. How bright a light is that was turned on nobody has said yet: that
 * stays as it was until the list is read again. Without the time the source knows nothing of it.
 */
internal fun Thing.reached(verb: Verb, level: Int?, cell: (String) -> Any?): Thing {
    val at = cell("at").whole() ?: return this
    val on = if (verb == Verb.Level) level != 0 else verb == Verb.On
    return copy(
        how = if (on) How.On else How.Off,
        verb = (if (on) Verb.Off else Verb.On).takeIf { this.verb != null },
        level = this.level?.let { if (!on) 0 else if (verb == Verb.Level) level ?: it else it },
        at = at,
    )
}

/** The same thing as it was seen in [other]. */
internal fun Thing.being(other: Thing): Thing = copy(
    how = other.how, number = other.number, unit = other.unit, value = other.value, verb = other.verb?.takeIf { it in kind.verbs }, at = other.at,
    level = other.level.takeIf { kind.levels }, detail = other.detail.takeIf { kind == ThingKind.Media },
    since = other.since.takeIf { kind == ThingKind.Person }, position = other.position.takeIf { kind == ThingKind.Person },
)

private fun Thing.being(cell: (String) -> Any?): Thing {
    val state = text(cell("state"), CODE)
    val offered = text(cell("verb"), CODE)
    val lat = cell("lat").degrees(90.0)
    val lon = cell("lon").degrees(180.0)
    return copy(
        how = How.entries.find { it.code == state },
        number = (cell("number") as? Number)?.toDouble()?.takeIf { it.isFinite() },
        unit = text(cell("unit"), UNIT),
        value = text(cell("value"), VALUE),
        verb = kind.verbs.find { it.code == offered },
        at = cell("at").whole() ?: 0,
        level = if (kind.levels) cell("level").level() else null,
        detail = if (kind == ThingKind.Media) text(cell("detail"), DETAIL) else null,
        since = if (kind == ThingKind.Person) cell("since").whole()?.takeIf { it > 0 } else null,
        position = if (kind == ThingKind.Person && lat != null && lon != null) Position(lat, lon, cell("updated").whole()?.takeIf { it > 0 }) else null,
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

/** Whether a source writes notes in its lists: not at all, as one from before them; not yet, where the person has not allowed it; or yes. */
enum class Notes { None, Off, On }

/**
 * What a source answers when myGlass says hello: how many things it has in all, a number that changes when their list does,
 * whether it says [where] the people are, and whether it writes [notes].
 */
internal class Greeting(val said: Said, val count: Int = 0, val stamp: Long? = null, val where: Boolean = false, val notes: Notes = Notes.None)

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
        else -> Greeting(
            Said.Ready, cell("count").whole()?.coerceIn(0, Int.MAX_VALUE.toLong())?.toInt() ?: 0, cell("stamp").whole(), cell("where").whole() == 1L,
            when (cell("notes")) {
                "on" -> Notes.On
                "off" -> Notes.Off
                else -> Notes.None
            },
        )
    }
}

/**
 * A list of a source in which a note can be written: its [id], which goes back as it came, and its [title], exactly as the source
 * gave it, which a note has to name it by.
 */
data class HomeList(val id: String, val title: String)

/** What a source answered when asked for its lists: how that ended, and with [Outcome.Ok] the lists and how long a line may be. */
internal class Lists(val outcome: Outcome, val lists: List<HomeList> = emptyList(), val longest: Int = 0)

/**
 * The answer to `lists`, whose keys are asked by their names to [cell]. What is not as the pact has it is a failure that says
 * nothing: arrays of another type or of other lengths, or no [Lists.longest]. A list without an id, or a title, that can go
 * back as they came is left out, and of two with the same id the second; no more than [MOST_LISTS] are read.
 */
internal fun listsOf(cell: (String) -> Any?): Lists {
    val outcome = Outcome.of(cell("result"))
    if (outcome != Outcome.Ok) return Lists(outcome)
    val ids = cell("ids") as? Array<*>
    val titles = cell("titles") as? Array<*>
    val longest = (cell("longest") as? Int)?.takeIf { it >= 1 }
    if (ids == null || titles == null || ids.size != titles.size || longest == null) return Lists(Outcome.Unknown)
    val seen = HashSet<String>()
    val lists = ids.indices.take(MOST_LISTS).mapNotNull { at ->
        val id = (ids[at] as? String)?.takeIf { it.isNotBlank() && it.length <= ID }
        // Never cut: a note names its list by this, as it came.
        val title = (titles[at] as? String)?.takeIf { it.isNotBlank() && it.length <= TITLE }
        if (id != null && title != null && seen.add(id)) HomeList(id, title) else null
    }
    return Lists(Outcome.Ok, lists, longest.coerceAtMost(LONGEST_NOTE))
}

/** How a note, or taking one back, ended: what the source answered, or [Outcome.Silent]; or that it [refuses] this myGlass. With [undo] it can be taken back. */
internal data class Noted(val outcome: Outcome, val undo: String? = null, val refuses: Boolean = false)

/** The answer to `note` or `unnote`. Only a line that the source has seen in the list can be taken back. */
internal fun notedOf(cell: (String) -> Any?): Noted {
    val outcome = Outcome.of(cell("result"))
    return Noted(outcome, (cell("undo") as? String)?.takeIf { outcome == Outcome.Done && it.isNotBlank() && it.length <= ID })
}
