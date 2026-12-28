package io.github.sirionero.myglass.search

import kotlin.math.roundToInt

/*
 * The rooms of a house, as the rows of its source say them (docs/SOURCES.md, "Rooms"): which they are, when what is typed is
 * one of them, what is in it and in which order, and what it says of itself.
 */

/** Fewer letters than these are the start of too many words: a room is typed from here, or by its whole name. */
private const val LEAST = 3

/**
 * A room of a house: its [id] for the source, its [name] as most of its rows write it, and its [things], in the order in which
 * they are shown: what has to be seen first, as a door that is open, then the lights, what plays, what is commanded, and what
 * is only looked at. The bar of its music may have been there before, for the player with the id [last]; and a [hand] may have
 * commanded that with this other id from there.
 */
class HouseRoom(val id: String, val name: String, val things: List<Thing>, private val last: String? = null, private val hand: String? = null) {
    /** Whether the source has something to show for it. */
    val opens: Boolean get() = things.any { it.roomOpens }

    /** Its lights. */
    val lights: List<Thing> get() = things.filter { it.kind == ThingKind.Light }

    /** The lights that the bar of the room is for: those that myGlass may command one by one now. None, and there is no bar. */
    val bar: List<Thing> get() = lights.filter { it.verb != null || it.level != null }

    /**
     * How far the bar of the room is turned up: as bright as its lights that are on are, together, and one that does not dim
     * counts as all the way; 0 when none is on. Null when none of them dims: then the bar is only its button.
     */
    val brightness: Int? get() = LightsBar(bar).level

    /** Its players: the bar of the music is for one of them. */
    val players: List<Thing> get() = things.filter { it.kind == ThingKind.Media }

    /**
     * The player that the bar of the music is for. The one that a hand has commanded from there, as long as it is in the room:
     * what somebody has paused is what they play again, and not another one that comes under their finger. Else the one that had
     * the bar, if it still plays; then the first that plays, then again the one that had it, then the first.
     */
    val player: Thing?
        get() {
            val all = players
            val before = all.firstOrNull { it.id == last }
            return all.firstOrNull { it.id == hand } ?: before?.takeIf { it.how == How.Playing } ?: all.firstOrNull { it.how == How.Playing } ?: before ?: all.firstOrNull()
        }

    /** What has a tile of its own: what has no bar, and the lights one by one when there is more than one. */
    val tiles: List<Thing>
        get() {
            val player = player?.id
            val lights = lights.size
            return things.filter { it.id != player && (it.kind != ThingKind.Light || lights > 1) }
        }

    /** The same room, where the bar of the music was for the player [last], and a [hand] has commanded that other one from there. */
    fun after(last: String?, hand: String?): HouseRoom = HouseRoom(id, name, things, last, hand)
}

/** What the bar of the music of a room remembers as long as that room is on the screen: see [HouseRoom.player]. */
internal class MusicKept {
    var last: String? = null
    var hand: String? = null
}

/** What has to be seen: what lets somebody in and is open or not locked, an alarm that goes off, what is stuck. */
private val Thing.watched: Boolean
    get() = when (kind) {
        ThingKind.Door, ThingKind.Gate, ThingKind.Garage -> how == How.Open || how == How.Opening
        ThingKind.Lock -> how == How.Unlocked || how == How.Unlocking || how == How.Open || how == How.Opening || how == How.Jammed
        ThingKind.Alarm -> how == How.Triggered || how == How.Pending
        else -> how == How.Jammed || how == How.Error
    }

/** Where a thing goes among those of its room. Among those that go in the same place, the order of the source. */
private val Thing.inRoom: Int
    get() = if (watched) 0 else when (kind) {
        ThingKind.Light -> 1
        ThingKind.Media -> 2
        ThingKind.Fan, ThingKind.Vacuum -> 3
        ThingKind.Blind -> 4
        ThingKind.Climate -> 5
        ThingKind.Switch -> 6
        ThingKind.Scene, ThingKind.Script, ThingKind.Button -> 7
        ThingKind.Sensor, ThingKind.Door, ThingKind.Gate, ThingKind.Garage, ThingKind.Lock, ThingKind.Alarm, ThingKind.Person, ThingKind.Other -> 8
    }

/**
 * The rooms of [things], as they are now, in the order in which the source first names each. Rows with the same room id are one
 * room, whose name is the one that most of them write, the first of those if they are as many. What is in no room is in none of
 * these, and so is a person, who has none.
 */
internal fun roomsOf(things: Collection<Thing>): List<HouseRoom> {
    val rooms = LinkedHashMap<String, MutableList<Thing>>()
    for (one in things) {
        val room = one.roomId?.takeIf { one.room != null && one.kind != ThingKind.Person } ?: continue
        rooms.getOrPut(room) { ArrayList() } += one
    }
    return rooms.map { (id, those) ->
        val names = those.mapNotNull { it.room }
        val name = names.groupingBy { it }.eachCount().maxBy { (written, count) -> count * names.size - names.indexOf(written) }.key
        HouseRoom(id, name, those.sortedBy { it.inRoom })
    }
}

/**
 * The rooms that what is typed names, the best first: one whose name it is, then those whose name starts so, then those of
 * which each word typed starts a word; among those as good, the shorter name, then the order of the house. The little words
 * do not count ("la cucina"), and nothing comes of a mistake: a room is a whole page of things, and none is better than the
 * wrong one. Nor of fewer than three letters, unless they are its whole name.
 */
internal fun List<HouseRoom>.typed(wanted: Wanted): List<HouseRoom> {
    val telling = wanted.telling
    if (telling.isEmpty || telling.little) return emptyList()
    return mapNotNull { room -> Name(room.name).starts(telling, sure = true)?.let { fit -> room to fit } }
        .filter { (_, fit) -> fit == Fit.Whole || telling.whole.length >= LEAST }
        .sortedWith(compareBy<Pair<HouseRoom, Fit>> { it.second }.thenBy { it.first.name.length })
        .map { it.first }
}

/** What is found in a house: the [rooms] that were typed, the best first, whose board is that of the first; and the [things] that have rows of their own. */
internal class InHouse(val rooms: List<HouseRoom>, val things: List<Thing>)

/**
 * What [wanted] finds among these things: the rooms of that name, and at most [most] things. What is in the room of the board
 * is there, and has no row; what was found in another room, by its name or by the name of that room, still has one.
 */
internal fun Things.inHouse(wanted: Wanted, most: Int): InHouse {
    val called = rooms.typed(wanted)
    val found = find(wanted, most)
    val board = called.firstOrNull() ?: return InHouse(emptyList(), found)
    return InHouse(called, found.filter { it.roomId != board.id })
}

/**
 * What a room says of itself, as numbers: how many of its [lights] that say how they are are [on]; how [warm] it is, by the first
 * of its sensors that says that, or else of its climates, in its [unit]; its [music], which plays if any of its players does, or
 * waits as that of its bar; how many things it has, [count]; and whether any of them can be [reached] now.
 */
internal class RoomSays(
    val on: Int,
    val lights: Int,
    val warm: Double?,
    val unit: String?,
    val music: How?,
    val count: Int,
    val reached: Boolean,
)

/** Of the units that the things of a house have, those of how warm it is. */
private val WARMTH = setOf("°C", "°F")

internal val HouseRoom.says: RoomSays
    get() {
        val lights = things.filter { it.kind == ThingKind.Light && (it.how == How.On || it.how == How.Off) }
        fun warmth(kind: ThingKind) = things.firstOrNull { it.kind == kind && it.unit in WARMTH && it.number != null }
        // A thermometer says how warm the room is; a climate may say how warm it is to be.
        val warm = warmth(ThingKind.Sensor) ?: warmth(ThingKind.Climate)
        return RoomSays(
            on = lights.count { it.how == How.On },
            lights = lights.size,
            warm = warm?.number,
            unit = warm?.unit,
            music = How.Playing.takeIf { players.any { it.how == How.Playing } } ?: player?.how?.takeIf { it == How.Paused },
            count = things.size,
            reached = things.any { it.how != How.Unavailable },
        )
    }

/**
 * The bar of the lights of a room, as they are now: [lights] are those that myGlass may command one by one, as [HouseRoom.bar]
 * says them. Its button turns them all off while one of them is on, and else all on; a finger along it sets how bright they
 * are, where one of them dims.
 */
internal class LightsBar(val lights: List<Thing>) {
    /** How many of them are on. */
    val on: Int = lights.count { it.how == How.On }

    /** Whether any of them can be reached now: if not, nothing is done with the bar, and it says so. */
    val reached: Boolean = lights.any { it.how != How.Unavailable }

    /** What its button does. */
    val verb: Verb get() = if (on > 0) Verb.Off else Verb.On

    /** Whether a finger sets how bright they are. If none of them dims the bar is its button only, and says no number. */
    val dims: Boolean = lights.any { it.level != null }

    /**
     * How bright they are, together: as those that are on are, and one that does not dim counts as all the way; 0 when none is
     * on. Null where none of them dims.
     */
    val level: Int? = if (!dims) null else lights.filter { it.how == How.On }.map { it.level ?: LEVEL_RANGE.last }.let { on ->
        if (on.isEmpty()) LEVEL_RANGE.first else on.average().roundToInt()
    }

    /** How much of the bar is filled, from 0 to 1: as bright as they are, or all of it while one is on and none dims. */
    val filled: Float get() = if (on == 0) 0f else (level ?: LEVEL_RANGE.last) / LEVEL_RANGE.last.toFloat()
}

/**
 * The bar of the music of a room, for its [player]: its button plays or pauses it, as the player says it can now, and a
 * finger along it sets how loud it is, where the player lets myGlass do that.
 */
internal class MusicBar(val player: Thing) {
    val playing: Boolean get() = player.how == How.Playing

    /** How much of the bar is filled, from 0 to 1: how loud it is. */
    val filled: Float get() = (player.level ?: LEVEL_RANGE.first) / LEVEL_RANGE.last.toFloat()
}

/**
 * How far the fill of a bar goes, in a bar so [long] with a button so wide ([disc]) at its start: always over the button while
 * something is on, so that what is on is never only a sliver beside it, and up to the end of the bar.
 */
internal fun filledTo(long: Float, disc: Float, filled: Float): Float =
    if (filled <= 0f || long <= 0f) 0f else disc + filled.coerceAtMost(1f) * (long - disc).coerceAtLeast(0f)

/**
 * Where the fill of a bar so [long] is drawn, from its left edge to its right, as far as it [reaches] from the start of the bar,
 * where its button is: the right edge in a language written from the right ([rtl]), where the bar is turned up to the left.
 */
internal fun filledSpan(long: Float, reaches: Float, rtl: Boolean): ClosedFloatingPointRange<Float> {
    val far = reaches.coerceIn(0f, long.coerceAtLeast(0f))
    return if (rtl) long - far..long else 0f..far
}

/** How far a finger that went [across] by so much, to the right, has turned a bar up: to the left in a language written from the right ([rtl]). */
internal fun turnedUp(across: Float, rtl: Boolean): Float = if (rtl) -across else across

/** Where something so [wide] begins, from the left edge of what is so [long], to end so far ([end]) from its end: on the left in a language written from the right ([rtl]). */
internal fun atEnd(long: Float, wide: Float, end: Float, rtl: Boolean): Float = if (rtl) end else long - end - wide

/**
 * How a tile says what its thing is, by the colour of its disc: one colour, one meaning. At rest (off, closed, still); a light
 * that is on, in the colour of the light; another thing that is on or at work; and what has to be looked at.
 */
internal enum class Look { Rest, Lit, Working, Watch }

/** What a thing that is on, or at work, is: an alarm that is armed is on, one that is about to go off is to be looked at. */
private val WORKING = setOf(
    How.On, How.Playing, How.Cleaning, How.Returning, How.Opening, How.Closing, How.Locking,
    How.Arming, How.Armed, How.ArmedHome, How.ArmedAway, How.ArmedNight, How.Disarming,
)

internal val Thing.look: Look
    get() = when {
        watched -> Look.Watch
        how == How.On && kind == ThingKind.Light -> Look.Lit
        how in WORKING -> Look.Working
        else -> Look.Rest
    }

/** What a touch on a tile does. */
internal sealed interface Tap {
    /** Nothing at all, not even what a touch looks like. */
    data object None : Tap

    /** Opens the thing in its source. */
    data object Opens : Tap

    /** Runs its [verb], with a second touch where that is what its kind wants. */
    data class Runs(val verb: Verb, val twice: Boolean) : Tap
}

/**
 * What a touch on the tile of a thing does: what its kind allows (ThingKind.verbs), and never anything else, whatever its
 * source says. What lets somebody into the house, what is only looked at and what myGlass doesn't know open it in its source,
 * if that has something to show for it; so does a thing that can't be commanded now. Nothing, where it can't be reached.
 */
internal val Thing.tap: Tap
    get() {
        val verb = verb?.takeIf { it in kind.verbs }
        return when {
            how == How.Unavailable -> Tap.None
            verb != null -> Tap.Runs(verb, kind.twice)
            opens -> Tap.Opens
            else -> Tap.None
        }
    }

/** Whether holding the tile of a thing gives it a bar of its own, under its row: a light that dims, a player whose volume is set from here. */
internal val Thing.holds: Boolean get() = kind.levels && level != null && how != How.Unavailable
