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
 * is only looked at.
 */
internal class HouseRoom(val id: String, val name: String, val things: List<Thing>) {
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
    val brightness: Int?
        get() {
            val bar = bar
            if (bar.none { it.level != null }) return null
            val on = bar.filter { it.how == How.On }
            return if (on.isEmpty()) LEVEL_RANGE.first else on.map { it.level ?: LEVEL_RANGE.last }.average().roundToInt()
        }

    /** The player that the bar of the music is for: the first that plays, or else the first. */
    val player: Thing? get() = things.filter { it.kind == ThingKind.Media }.let { all -> all.firstOrNull { it.how == How.Playing } ?: all.firstOrNull() }

    /** What has a tile of its own: what has no bar, and the lights one by one when there is more than one. */
    val tiles: List<Thing>
        get() {
            val player = player?.id
            val lights = lights.size
            return things.filter { it.id != player && (it.kind != ThingKind.Light || lights > 1) }
        }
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

/**
 * What a room says of itself, as numbers: how many of its [lights] that say how they are are [on]; how [warm] it is, by the first
 * of its sensors that says that, or else of its climates, in its [unit]; how its player is, [music], if it plays or waits; how many
 * things it has, [count]; and whether any of them can be [reached] now.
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
            music = player?.how?.takeIf { it == How.Playing || it == How.Paused },
            count = things.size,
            reached = things.any { it.how != How.Unavailable },
        )
    }
