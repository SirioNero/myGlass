package io.github.sirionero.myglass.friend

import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.util.Log

/**
 * What the friend may be opened to be [LIKE], when it is an app with a house: everything as docs/SOURCES.md has it, and shut
 * until the person lets myGlass in. And one that somebody has let in long ago, and that
 */
private const val HOUSE = "house"
private const val OPEN = "house-open"

/** never answers, */
private const val SILENT = "house-silent"

/** throws something, whatever it is asked, */
private const val THROWS = "house-throws"

/** dies when it has to do something, */
private const val DIES = "house-dies"

/** has somebody in it who uses the switches: each time that it is looked at once more its lamps are the other way round, */
private const val LIVED = "house-lived"

/** has more things than anybody reads, */
private const val MANY = "house-many"

/** has texts of a million letters, */
private const val LONG = "house-long"

/** has its switch for where the people are turned off, and of each of them gives only the name, */
private const val UNTOLD = "house-untold"

/** takes nearly as long as myGlass waits over each answer, and has nothing until it is asked to look, as a big house may, */
private const val SLOW = "house-slow"

/** is as the sources were before rooms and people, as the Plancia that is published: the columns of then, and nobody who lives there, */
private const val BEFORE = "house-before"

/** or knows another myGlass, and lets nobody else in, whatever it is asked. */
private const val REFUSES = "house-refuses"

/**
 * One that writes notes in its lists, as docs/SOURCES.md has it, and is an app of notes too: all of those that begin so. The others
 * are as a Plancia from before notes, which says nothing of them and gives nothing for them. Of those that write notes, one
 */
private const val NOTES = "house-notes"

/** has them turned off, */
private const val NOTES_OFF = "house-notes-off"

/** has them on and no list yet, */
private const val NOTES_NONE = "house-notes-none"

/** no longer has the list that a note is for, nor any list but one, */
private const val NOTES_GONE = "house-notes-gone"

/** is busy with another one, */
private const val NOTES_BUSY = "house-notes-busy"

/** has a house that does not answer it, */
private const val NOTES_AWAY = "house-notes-away"

/** writes a note after myGlass has stopped waiting for it, */
private const val NOTES_SLOW = "house-notes-slow"

/** or has forgotten the lines that it wrote, and takes none back. */
private const val NOTES_LATE = "house-notes-late"

/** The longest line that its lists take: short, so that a check can type a longer one. */
private const val LONGEST = 30

/** How long one that writes late takes: more than the twelve seconds that myGlass waits for a note. */
private const val LATE = 14_000L

/**
 * One more, only for the pictures of the page on GitHub: open, in the language of the friend (English, or Italian), with a few
 * things that look well and a thermometer that stays as warm as it is. With [LOW] after it, its island lamp is so dim already.
 */
private const val SHOWN = "house-shown"
private const val LOW = "-low"

/**
 * How long a slow one takes, by what it is asked: under the five seconds that myGlass waits for a hello or a list, and the eight
 * for a look.
 */
private val SLOWLY = mapOf("hello" to 3_500L, "things" to 3_500L, "refresh" to 6_500L)

/**
 * A whole source for the search of myGlass: a house that is only in here. Not all that it offers may be taken: it has a verb
 * for its gate, its garage and its lock too, for which myGlass must never have a button. Its things are in rooms; a lamp of
 * the kitchen dims and two players there play something, and two people live in the house: where one of them is, it says.
 *
 * Who asks for what is written in the log, before anything else, and never what of: the Preview counts the lines. The same app
 * with another name or another key answers to whoever asks, so that a myGlass that asks it has something to show for that.
 */
class House : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        asked(method)
        return when (method) {
            "hello" -> hello()
            "refresh" -> refresh()
            "act" -> act(arg, extras?.getString("verb"), extras?.level)
            "lights" -> if (context!!.houseIs == BEFORE) Bundle() else lights(arg, extras?.getString("verb"), extras?.level)
            // A Plancia from before notes knows none of these, and gives nothing for them.
            "lists" -> if (writesNotes) lists() else Bundle()
            "note" -> if (writesNotes) note(arg, extras?.getString("title"), extras?.getString("text")) else Bundle()
            "unnote" -> if (writesNotes) unnote(arg) else Bundle()
            else -> Bundle()
        }
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, arguments: Array<String>?, order: String?): Cursor {
        asked("things")
        // A source of before rooms has only the first columns: those of then.
        val then = context!!.houseIs == BEFORE
        return MatrixCursor(if (then) COLUMNS.copyOfRange(0, THEN) else COLUMNS).also { rows ->
            if (context!!.letsIn) for (one in things()) rows.addRow(one.row(told = context!!.houseIs != UNTOLD).let { if (then) it.copyOfRange(0, THEN) else it })
        }
    }

    /** Somebody asks, and is answered or not. */
    private fun asked(what: String) {
        val context = context!!
        Log.i("Friend", "The house of ${context.packageName} is asked by $callingPackage: $what")
        if (context.packageName == FRIEND) onlyMyGlass()
        when (context.houseIs) {
            SILENT -> Thread.sleep(Long.MAX_VALUE)
            SLOW -> Thread.sleep(SLOWLY[what] ?: 0L)
            THROWS -> error("The house is not in the mood")
            REFUSES -> throw SecurityException()
        }
    }

    /** As every source does; but the myGlass of an emulator has not its true key, it has the one that the friend has. */
    private fun onlyMyGlass() {
        val signed = context!!.packageManager.checkSignatures(MY_GLASS, FRIEND) == PackageManager.SIGNATURE_MATCH
        if (callingPackage != MY_GLASS || !signed) throw SecurityException()
    }

    private fun hello() = Bundle().apply {
        val here = context!!
        putInt("version", 1)
        putString("state", if (here.letsIn) "ready" else "off")
        putString("what", "home")
        putInt("count", if (here.letsIn) things().size else 0)
        putLong("stamp", stamp)
        // Its switch for where the people are is on, unless it is one that does not tell, or one of before people.
        if (here.houseIs != BEFORE) putInt("where", if (here.houseIs == UNTOLD) 0 else 1)
        if (writesNotes) putString("notes", if (here.houseIs == NOTES_OFF) "off" else "on")
    }

    /** Whether it is one that writes notes, which says so in its hello. */
    private val writesNotes: Boolean get() = context!!.houseIs?.startsWith(NOTES) == true

    /** Its lists: two of them called the same, as Home Assistant lets them be. */
    private fun lists() = Bundle().apply {
        if (context!!.houseIs == NOTES_OFF) return@apply putString("result", "not_allowed")
        val lists = when (context!!.houseIs) {
            NOTES_GONE -> LISTS.drop(1)
            NOTES_NONE -> emptyList()
            else -> LISTS
        }
        putString("result", "ok")
        putStringArray("ids", lists.map { it.first }.toTypedArray())
        putStringArray("titles", lists.map { it.second }.toTypedArray())
        putBooleanArray("keeps", BooleanArray(lists.size))
        putInt("longest", LONGEST)
    }

    /** It writes a line in a list, by its id and its title, and says how that went: what is written is never in the log, only how long. */
    private fun note(list: String?, title: String?, text: String?): Bundle {
        Log.i("Friend", "The house is told to write a line of ${text?.length ?: 0} letters")
        if (context!!.houseIs == NOTES_SLOW) Thread.sleep(LATE)
        val result = when {
            context!!.houseIs == NOTES_OFF -> "not_allowed"
            context!!.houseIs == NOTES_BUSY -> "busy"
            context!!.houseIs == NOTES_AWAY -> "unavailable"
            context!!.houseIs == NOTES_GONE || LISTS.none { it.first == list && it.second == title } -> "changed"
            text.isNullOrBlank() || text.length > LONGEST || text != text.trim() -> "not_allowed"
            else -> "done"
        }
        Log.i("Friend", "The house has written: $result")
        return Bundle().apply {
            putString("result", result)
            if (result == "done") putString("undo", "line.${++lines}".also { written += it })
        }
    }

    /** It takes back a line that it wrote: within a minute, as Plancia does, but this one forgets only if it is one that is late. */
    private fun unnote(undo: String?): Bundle {
        val result = when {
            context!!.houseIs == NOTES_LATE -> "late"
            context!!.houseIs == NOTES_BUSY -> "busy"
            undo != null && written.remove(undo) -> "done"
            else -> "changed"
        }
        Log.i("Friend", "The house has taken back: $result")
        return Bundle().apply { putString("result", result) }
    }

    /** One that has just let myGlass in has nothing until this. */
    private fun refresh() = Bundle().apply {
        if (context!!.letsIn) {
            for (one in home) one.look(switched = context!!.houseIs == LIVED, warmer = context!!.houseIs?.startsWith(SHOWN) != true)
            looked = true
            stamp = System.currentTimeMillis()
        }
        putString("result", if (context!!.letsIn) "ok" else "off")
    }

    private fun act(id: String?, verb: String?, level: Int?): Bundle {
        val one = home.find { it.id == id }
        // For the pictures, the level too: there is nothing true to keep quiet about.
        Log.i("Friend", "The house is told: $verb" + if (context!!.houseIs?.startsWith(SHOWN) == true && level != null) " to $level" else "")
        if (context!!.houseIs == DIES) Process.killProcess(Process.myPid())
        val result = if (one == null || !one.takes(verb, level)) "not_allowed" else one.goes(verb!!, level)
        return Bundle().apply {
            putString("result", result)
            if (one == null) return@apply
            putString("state", one.state)
            one.number?.let { putDouble("number", it) }
            putString("unit", one.unit)
            putString("value", one.value)
            putString("verb", one.verb)
            one.level?.let { putInt("level", it) }
            putString("detail", one.detail)
            putLong("at", one.at)
        }
    }

    /** All the lights of a room at once: one action. */
    private fun lights(room: String?, verb: String?, level: Int?): Bundle {
        Log.i("Friend", "The house is told: $verb")
        if (context!!.houseIs == DIES) Process.killProcess(Process.myPid())
        val lights = home.filter { it.roomId == room && it.kind == "light" && it.verb != null }
        val result = when {
            lights.isEmpty() -> "changed"
            verb !in setOf("on", "off", "level") || (verb == "level") != (level != null) || level != null && level !in 0..100 -> "not_allowed"
            else -> lights.map { it.goes(verb!!, level) }.let { if ("sent" in it) "sent" else "done" }
        }
        return Bundle().apply {
            putString("result", result)
            putLong("at", System.currentTimeMillis())
        }
    }

    /** What it has, by what it is like. */
    private fun things(): List<Something> = when {
        !looked && context!!.houseIs in setOf(HOUSE, SLOW) -> emptyList()
        context!!.houseIs == BEFORE -> HOME.filter { it.kind != "person" }
        context!!.houseIs == MANY -> List(3000) { Something("many.$it", "Luce ${it + 1}", "Corridoio", "light", "off") }
        context!!.houseIs == LONG -> "a".repeat(1_000_000).let { long ->
            listOf(
                Something("light.long", "Luce $long", long.take(100_000), "light", "off"),
                Something(long, "Luce senza fine", null, "light", "off"),
                Something("light.words", "Luce breve", "Veranda", "light", "off", words = long),
            )
        }
        else -> home
    }

    /** What it has, all of it: that of the pictures, in its language, or else the house of the checks. */
    private val home: List<Something>
        get() = context!!.let { here -> if (here.houseIs?.startsWith(SHOWN) == true) shown(here, low = here.houseIs!!.endsWith(LOW)) else HOME }

    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0

    /** As long as its process lives: a house that has died comes back as it was at first. */
    private companion object {
        var stamp = System.currentTimeMillis()
        var looked = false

        /** The lines that it has written, which it may take back, and how many there have been. */
        val written = mutableSetOf<String>()
        var lines = 0

        /** Its lists, by id and title. */
        val LISTS = listOf("todo.note" to "Note", "todo.spesa" to "Spesa", "todo.spesa_casa" to "Spesa")

        /** The house of the pictures, made the first time that it is asked for, in the language that the friend has then. */
        private var pictured: List<Something>? = null

        fun shown(context: Context, low: Boolean): List<Something> = pictured ?: run {
            val italian = context.resources.configuration.locales[0].language == "it"
            val bright = if (low) 20 else 60
            if (italian) {
                listOf(
                    Something("light.isola", "Lampada isola", "Cucina", "light", "on", bright = bright, roomOpens = 1),
                    Something("light.pensile", "Pensile", "Cucina", "light", "off"),
                    Something("media.altoparlante", "Altoparlante", "Cucina", "media", "playing", volume = 30, detail = "Maree di vetro · Banda Nebbiolina"),
                    Something("media.radiolina", "Radiolina", "Cucina", "media", "playing", volume = 45, detail = "Onde di sale · Coro Brezzamarina"),
                    Something("sensor.cucina", "Termometro", "Cucina", "sensor", null, number = 22.0, unit = "°C"),
                    Something("light.veranda", "Luce veranda", "Veranda", "light", "off"),
                    Something("light.soppalco", "Luce soppalco", "Soppalco", "light", "on"),
                    Something("switch.acquario", "Presa acquario", "Soppalco", "switch", "on"),
                    Something("vacuum.zenzero", "Robot Zenzero", "Soppalco", "vacuum", "paused"),
                    Something("cover.vialetto", "Cancello vialetto", "Giardino", "gate", "closed"),
                    Something("alarm.perimetro", "Allarme perimetro", null, "alarm", "armed_night"),
                    Something("person.ginevra", "Ginevra", null, "person", "away", value = "Palestra", ago = 2 * HOUR, lat = 45.070312, lon = 7.686856),
                    Something("person.ottavio", "Ottavio", null, "person", "home", ago = 20 * MINUTE),
                )
            } else {
                listOf(
                    Something("light.island", "Island lamp", "Kitchen", "light", "on", bright = bright, roomOpens = 1),
                    Something("light.cabinet", "Cabinet light", "Kitchen", "light", "off"),
                    Something("media.speaker", "Speaker", "Kitchen", "media", "playing", volume = 30, detail = "Glass Tides · The Fog Band"),
                    Something("media.radio", "Radio", "Kitchen", "media", "playing", volume = 45, detail = "Salt Waves · Sea Breeze Choir"),
                    Something("sensor.kitchen", "Thermometer", "Kitchen", "sensor", null, number = 22.0, unit = "°C"),
                    Something("light.porch", "Porch light", "Porch", "light", "off"),
                    Something("light.loft", "Loft light", "Loft", "light", "on"),
                    Something("switch.aquarium", "Aquarium plug", "Loft", "switch", "on"),
                    Something("vacuum.ginger", "Ginger the robot", "Loft", "vacuum", "paused"),
                    Something("cover.driveway", "Driveway gate", "Garden", "gate", "closed"),
                    Something("alarm.perimeter", "Perimeter alarm", null, "alarm", "armed_night"),
                    Something("person.ginevra", "Ginevra", null, "person", "away", value = "Gym", ago = 2 * HOUR, lat = 45.070312, lon = 7.686856),
                    Something("person.ottavio", "Ottavio", null, "person", "home", ago = 20 * MINUTE),
                )
            }.also { pictured = it }
        }
        val HOME = listOf(
            Something("light.veranda", "Luce veranda", "Veranda", "light", "off", opens = 1),
            Something("light.soppalco", "Luce soppalco", "Soppalco", "light", "on"),
            Something("light.cantina", "Luce cantina", "Cantina", "light", "unavailable"),
            // It says that it has been told, a while after, and nobody sees it go on.
            Something("light.bacheca", "Faretto bacheca", "Soppalco", "light", "off", sends = true),
            Something("switch.acquario", "Presa acquario", "Soppalco", "switch", "on"),
            Something("cover.vialetto", "Cancello vialetto", "Giardino", "gate", "closed"),
            Something("cover.rimessa", "Basculante rimessa", "Giardino", "garage", "closed"),
            Something("lock.portone", "Serratura portone", "Giardino", "lock", "locked"),
            Something("sensor.veranda", "Temperatura veranda", "Veranda", "sensor", null, number = 21.5, unit = "°C"),
            Something("cover.veranda", "Tapparella veranda", "Veranda", "blind", "closed"),
            Something("vacuum.zenzero", "Robot Zenzero", "Soppalco", "vacuum", "paused"),
            Something("alarm.perimetro", "Allarme perimetro", null, "alarm", "armed_night"),
            Something("scene.cinema", "Serata cinema", null, "scene", null),
            // A room that opens in the friend: a lamp that dims, one that does not, two players and how warm it is there.
            Something("light.isola", "Lampada isola", "Cucina", "light", "on", bright = 60, roomOpens = 1),
            Something("light.pensile", "Pensile", "Cucina", "light", "off"),
            Something("media.altoparlante", "Altoparlante", "Cucina", "media", "playing", volume = 30, detail = "Maree di vetro · Banda Nebbiolina"),
            // Another, which goes on playing when the first is paused from the bar of the room: the bar stays with that one.
            Something("media.radiolina", "Radiolina", "Cucina", "media", "playing", volume = 45, detail = "Onde di sale · Coro Brezzamarina"),
            Something("sensor.cucina", "Termometro", "Cucina", "sensor", null, number = 22.0, unit = "°C"),
            // Who lives there: one is out, and it is known where; of the other it is not.
            Something("person.ginevra", "Ginevra", null, "person", "away", value = "Palestra", ago = 2 * HOUR, lat = 45.070312, lon = 7.686856),
            Something("person.ottavio", "Ottavio", null, "person", "home", ago = 20 * MINUTE),
        )
    }
}

/** What makes a note, in the manifest: by the name of its class, which is the same in every app like the friend. */
private const val MAKES_NOTES = "io.github.sirionero.myglass.friend.Notes"

private const val MY_GLASS = "io.github.sirionero.myglass"
private const val FRIEND = "io.github.sirionero.myglass.friend"

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

/** The last one is none that myGlass has ever heard of. Those before "room" are all that the sources had before rooms ([THEN]). */
private val COLUMNS = arrayOf(
    "id", "title", "place", "words", "kind", "state", "number", "unit", "value", "verb", "opens", "at",
    "room", "room_id", "room_opens", "level", "detail", "since", "lat", "lon", "updated", "colour",
)

/** How many of the columns the sources had before rooms and people: up to "at". */
private val THEN = COLUMNS.indexOf("room")

/** A level, as myGlass sends it: only a whole number. */
@Suppress("DEPRECATION")
private val Bundle.level: Int? get() = get("level") as? Int

/**
 * One of the things. It says what it is and how it is, and which verb a touch would run now, whether it may or not. Its room
 * is where it is, and has the same name; a lamp that dims is so [bright] when it is on, a player so loud. Of a person it says
 * since when they are in or out, which was so long [ago], and where they are, if it knows.
 */
private class Something(
    val id: String,
    val title: String,
    val place: String?,
    val kind: String,
    var state: String?,
    var number: Double? = null,
    val unit: String? = null,
    val value: String? = null,
    val words: String? = null,
    val opens: Int = 0,
    val sends: Boolean = false,
    var bright: Int? = null,
    var volume: Int? = null,
    val detail: String? = null,
    val roomOpens: Int = 0,
    ago: Long? = null,
    val lat: Double? = null,
    val lon: Double? = null,
) {
    var at = System.currentTimeMillis()
    val since = ago?.let { at - it }
    val heard = lat?.let { at - 5 * MINUTE }
    val roomId = place?.let { "area.${it.lowercase()}" }

    val verb: String?
        get() = when (kind) {
            "light", "switch" -> mapOf("on" to "off", "off" to "on")[state]
            "blind", "gate", "garage" -> if (state == "closed") "open" else "close"
            "lock" -> "open"
            "alarm" -> "off"
            "vacuum" -> if (state == "cleaning") "dock" else "start"
            "scene" -> "run"
            "media" -> if (state == "playing") "pause" else "play"
            else -> null
        }

    /** How far it is turned up: how bright a lamp that dims, 0 while it is off; how loud a player. */
    val level: Int?
        get() = when {
            kind == "media" -> volume
            bright != null -> if (state == "on") bright else 0
            else -> null
        }

    /** What it does when it is told: not all that it offers. */
    val takes: Set<String>
        get() = when (kind) {
            "light" -> setOfNotNull("on", "off", "level".takeIf { bright != null })
            "switch" -> setOf("on", "off")
            "blind" -> setOf("open", "close", "stop")
            "vacuum" -> setOf("start", "dock")
            "scene" -> setOf("run")
            "media" -> setOf("play", "pause", "level")
            else -> emptySet()
        }

    /** Whether it does that, with that level: a level comes only with its verb, from 0 to 100. */
    fun takes(verb: String?, level: Int?) = verb in takes && (verb == "level") == (level != null) && (level == null || level in 0..100)

    /** Its columns, as COLUMNS has them. Of a person that is not [told] about, only the name: what it is, and nothing else. */
    fun row(told: Boolean = true): Array<Any?> = if (kind == "person" && !told) {
        arrayOf(id, title, null, null, kind, null, null, null, null, null, opens, at, null, null, null, null, null, null, null, null, null, null)
    } else {
        arrayOf(
            id, title, place, words, kind, state, number, unit, value, verb, opens, at,
            place, roomId, roomOpens, level, detail, since, lat, lon, heard, "green",
        )
    }

    /**
     * It is looked at once more: it gets warmer all the time, for who watches that, unless it is not to be [warmer]. And a lamp
     * may have been [switched] meanwhile.
     */
    fun look(switched: Boolean, warmer: Boolean = true) {
        at = System.currentTimeMillis()
        if (warmer) number = number?.plus(0.5)
        if (switched && kind == "light") state = verb ?: state
    }

    fun goes(verb: String, level: Int? = null): String {
        if (sends) {
            Thread.sleep(6000)
            return "sent"
        }
        state = when (verb) {
            "open" -> "open"
            "close", "stop" -> "closed"
            "start" -> "cleaning"
            "dock" -> "returning"
            "run" -> null
            "play" -> "playing"
            "pause" -> "paused"
            // A lamp that does not dim is on for anything above 0.
            "level" -> if (kind == "media") state else if (level == 0) "off" else "on"
            else -> verb
        }
        if (verb == "level" && kind == "media") volume = level
        if (verb == "level" && kind == "light" && level != 0 && bright != null) bright = level
        at = System.currentTimeMillis()
        return "done"
    }
}

private val Context.kept get() = getSharedPreferences("house", Context.MODE_PRIVATE)

/** What the friend was opened to be like, if that was one with a house: it stays so also when its process dies. */
internal val Context.houseIs: String? get() = kept.getString(LIKE, null)

/** Whether there is a switch on its screen, that somebody has to turn on for myGlass. */
internal val Context.letsIn: Boolean get() = houseIs != HOUSE || kept.getBoolean("in", false)

internal fun Context.letIn() = kept.edit().putBoolean("in", true).apply()

/**
 * Whether the friend is to be [like] an app with a house. Then its door is there for who looks for one; before that nobody
 * finds any, and the other checks have their friend as it always was.
 */
internal fun Context.hasHouse(like: String?): Boolean {
    if (like?.startsWith(HOUSE) != true) return false
    kept.edit().putString(LIKE, like).putBoolean("in", false).commit()
    packageManager.setComponentEnabledSetting(ComponentName(this, House::class.java), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
    // One that writes notes in its lists is an app of notes too: it makes one with what it is given.
    val notes = if (like?.startsWith(NOTES) == true) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
    packageManager.setComponentEnabledSetting(ComponentName(packageName, MAKES_NOTES), notes, PackageManager.DONT_KILL_APP)
    return true
}
