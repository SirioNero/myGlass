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

/** or knows another myGlass, and lets nobody else in, whatever it is asked. */
private const val REFUSES = "house-refuses"

/**
 * A whole source for the search of myGlass: a house that is only in here. Not all that it offers may be taken: it has a verb
 * for its gate, its garage and its lock too, for which myGlass must never have a button.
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
            "act" -> act(arg, extras?.getString("verb"))
            else -> Bundle()
        }
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, arguments: Array<String>?, order: String?): Cursor {
        asked("things")
        return MatrixCursor(COLUMNS).also { rows -> if (context!!.letsIn) for (one in things()) rows.addRow(one.row()) }
    }

    /** Somebody asks, and is answered or not. */
    private fun asked(what: String) {
        val context = context!!
        Log.i("Friend", "The house of ${context.packageName} is asked by $callingPackage: $what")
        if (context.packageName == FRIEND) onlyMyGlass()
        when (context.houseIs) {
            SILENT -> Thread.sleep(Long.MAX_VALUE)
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
    }

    /** One that has just let myGlass in has nothing until this. */
    private fun refresh() = Bundle().apply {
        if (context!!.letsIn) {
            for (one in HOME) one.look(switched = context!!.houseIs == LIVED)
            looked = true
            stamp = System.currentTimeMillis()
        }
        putString("result", if (context!!.letsIn) "ok" else "off")
    }

    private fun act(id: String?, verb: String?): Bundle {
        val one = HOME.find { it.id == id }
        Log.i("Friend", "The house is told: $verb")
        if (context!!.houseIs == DIES) Process.killProcess(Process.myPid())
        val result = if (one == null || verb !in one.takes) "not_allowed" else one.goes(verb!!)
        return Bundle().apply {
            putString("result", result)
            if (one == null) return@apply
            putString("state", one.state)
            one.number?.let { putDouble("number", it) }
            putString("unit", one.unit)
            putString("value", one.value)
            putString("verb", one.verb)
            putLong("at", one.at)
        }
    }

    /** What it has, by what it is like. */
    private fun things(): List<Something> = when {
        !looked && context!!.houseIs == HOUSE -> emptyList()
        context!!.houseIs == MANY -> List(3000) { Something("many.$it", "Luce ${it + 1}", "Corridoio", "light", "off") }
        context!!.houseIs == LONG -> "a".repeat(1_000_000).let { long ->
            listOf(
                Something("light.long", "Luce $long", long.take(100_000), "light", "off"),
                Something(long, "Luce senza fine", null, "light", "off"),
                Something("light.words", "Luce breve", "Veranda", "light", "off", words = long),
            )
        }
        else -> HOME
    }

    override fun getType(uri: Uri) = null
    override fun insert(uri: Uri, values: ContentValues?) = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0

    /** As long as its process lives: a house that has died comes back as it was at first. */
    private companion object {
        var stamp = System.currentTimeMillis()
        var looked = false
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
        )
    }
}

private const val MY_GLASS = "io.github.sirionero.myglass"
private const val FRIEND = "io.github.sirionero.myglass.friend"

/** The last one is none that myGlass has ever heard of. */
private val COLUMNS = arrayOf("id", "title", "place", "words", "kind", "state", "number", "unit", "value", "verb", "opens", "at", "colour")

/** One of the things. It says what it is and how it is, and which verb a touch would run now, whether it may or not. */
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
) {
    var at = System.currentTimeMillis()

    val verb: String?
        get() = when (kind) {
            "light", "switch" -> mapOf("on" to "off", "off" to "on")[state]
            "blind", "gate", "garage" -> if (state == "closed") "open" else "close"
            "lock" -> "open"
            "alarm" -> "off"
            "vacuum" -> if (state == "cleaning") "dock" else "start"
            "scene" -> "run"
            else -> null
        }

    /** What it does when it is told: not all that it offers. */
    val takes: Set<String>
        get() = when (kind) {
            "light", "switch" -> setOf("on", "off")
            "blind" -> setOf("open", "close", "stop")
            "vacuum" -> setOf("start", "dock")
            "scene" -> setOf("run")
            else -> emptySet()
        }

    fun row(): Array<Any?> = arrayOf(id, title, place, words, kind, state, number, unit, value, verb, opens, at, "green")

    /** It is looked at once more: it gets warmer all the time, for who watches that. And a lamp may have been [switched] meanwhile. */
    fun look(switched: Boolean) {
        at = System.currentTimeMillis()
        number = number?.plus(0.5)
        if (switched && kind == "light") state = verb ?: state
    }

    fun goes(verb: String): String {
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
            else -> verb
        }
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
    return true
}
