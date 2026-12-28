package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.R
import java.math.BigDecimal

/*
 * What myGlass says of the things of a house. In Italian a lamp is "accesa" and a fan "acceso": how something is said to be
 * depends on what it is, and it is written here for every kind and every state, also for those that never go together.
 */

/** What this kind of thing is called, for one that says neither where it is nor how. */
internal val ThingKind.title: Int
    get() = when (this) {
        ThingKind.Light -> R.string.house_light
        ThingKind.Fan -> R.string.house_fan
        ThingKind.Blind -> R.string.house_blind
        ThingKind.Media -> R.string.house_media
        ThingKind.Vacuum -> R.string.house_vacuum
        ThingKind.Switch -> R.string.house_switch
        ThingKind.Climate -> R.string.house_climate
        ThingKind.Scene -> R.string.house_scene
        ThingKind.Script -> R.string.house_script
        ThingKind.Button -> R.string.house_press
        ThingKind.Door -> R.string.house_door
        ThingKind.Gate -> R.string.house_gate
        ThingKind.Garage -> R.string.house_garage
        ThingKind.Lock -> R.string.house_lock
        ThingKind.Alarm -> R.string.house_alarm
        ThingKind.Sensor -> R.string.house_sensor
        ThingKind.Person -> R.string.house_person
        ThingKind.Other -> R.string.house_other
    }

/** Those that are "she" in Italian, as a lamp is and a gate is not: and a person, whoever it is. */
private val ThingKind.she: Boolean
    get() = this == ThingKind.Light || this == ThingKind.Blind || this == ThingKind.Door || this == ThingKind.Lock || this == ThingKind.Scene ||
        this == ThingKind.Person

/** How a thing of this kind is said to be when it is [how]. */
internal fun ThingKind.says(how: How): Int {
    fun one(he: Int, she: Int) = if (this.she) she else he
    return when (how) {
        How.On -> when (this) {
            // Of what is only seen on is no light: somebody has moved, or there is water.
            ThingKind.Sensor -> R.string.house_on_sensor
            ThingKind.Script, ThingKind.Button -> R.string.house_on_script
            // A switch is also a plug, which is "she", and nobody can tell which one it is: what is said of it has no gender.
            ThingKind.Switch -> R.string.house_on_power
            else -> one(R.string.house_on, R.string.house_on_she)
        }
        How.Off -> when (this) {
            ThingKind.Sensor -> R.string.house_off_sensor
            ThingKind.Script, ThingKind.Button -> R.string.house_idle
            ThingKind.Switch -> R.string.house_off_power
            else -> one(R.string.house_off, R.string.house_off_she)
        }
        How.Open -> one(R.string.house_open, R.string.house_open_she)
        How.Closed -> one(R.string.house_closed, R.string.house_closed_she)
        How.Opening, How.Unlocking -> R.string.house_opening
        How.Closing, How.Locking -> R.string.house_closing
        How.Locked -> one(R.string.house_locked, R.string.house_locked_she)
        How.Unlocked -> one(R.string.house_unlocked, R.string.house_unlocked_she)
        How.Jammed -> one(R.string.house_jammed, R.string.house_jammed_she)
        How.Playing -> R.string.house_playing
        How.Paused -> R.string.house_paused
        How.Idle -> one(R.string.house_idle, R.string.house_idle_she)
        How.Home -> R.string.house_home
        How.Away -> R.string.house_away
        How.Cleaning -> R.string.house_cleaning
        How.Docked -> R.string.house_docked
        How.Returning -> R.string.house_returning
        How.Disarmed -> R.string.house_disarmed
        How.Arming -> R.string.house_arming
        How.Armed -> R.string.house_armed
        How.ArmedHome -> R.string.house_armed_home
        How.ArmedAway -> R.string.house_armed_away
        How.ArmedNight -> R.string.house_armed_night
        How.Pending -> R.string.house_pending
        How.Disarming -> R.string.house_disarming
        How.Triggered -> R.string.house_triggered
        How.Error -> R.string.house_error
        How.Unavailable -> R.string.house_unavailable
    }
}

/** What is written on the button that does it. */
internal val Verb.word: Int
    get() = when (this) {
        Verb.On -> R.string.house_verb_on
        Verb.Off -> R.string.house_verb_off
        Verb.Open -> R.string.house_verb_open
        Verb.Close -> R.string.house_verb_close
        Verb.Stop -> R.string.house_verb_stop
        Verb.Start -> R.string.house_verb_start
        Verb.Dock -> R.string.house_verb_dock
        Verb.Play -> R.string.house_verb_play
        Verb.Pause -> R.string.house_verb_pause
        Verb.Press -> R.string.house_verb_press
        Verb.Run -> R.string.house_verb_run
        Verb.Level -> R.string.house_verb_level
    }

/** What the row says while it is done. */
internal val Verb.doing: Int
    get() = when (this) {
        Verb.On -> R.string.house_doing_on
        Verb.Off -> R.string.house_doing_off
        Verb.Open -> R.string.house_doing_open
        Verb.Close -> R.string.house_doing_close
        Verb.Stop -> R.string.house_doing_stop
        Verb.Start, Verb.Play, Verb.Run -> R.string.house_doing_start
        Verb.Dock -> R.string.house_doing_dock
        Verb.Pause -> R.string.house_doing_pause
        Verb.Press -> R.string.house_doing_press
        Verb.Level -> R.string.house_doing_level
    }

/** How something ended, in a word or in a few: it may have the name of the source in it. "Done" is only what the source has seen. */
internal val Outcome.word: Int
    get() = when (this) {
        Outcome.Done -> R.string.house_done
        Outcome.Sent -> R.string.house_sent
        Outcome.Unavailable -> R.string.house_unavailable
        Outcome.NotAllowed -> R.string.house_not_allowed
        Outcome.Changed -> R.string.house_changed
        Outcome.Busy -> R.string.house_busy
        Outcome.NoNetwork -> R.string.house_no_network
        Outcome.NoAnswer -> R.string.house_no_answer
        Outcome.Refused -> R.string.house_refused
        Outcome.Silent -> R.string.house_silent
        // The first is for a refresh, and with the next two there is nothing left to say it of. The last is for a note.
        Outcome.Ok, Outcome.NotSetUp, Outcome.Off, Outcome.Unknown, Outcome.Late -> R.string.house_failed
    }

/** Why the states are not of now, in as few words as there is room for, and where there is something to say of it: a source that only wants a moment has none. */
internal val Outcome.why: Int?
    get() = when (this) {
        Outcome.NoNetwork -> R.string.house_why_network
        Outcome.NoAnswer -> R.string.house_no_answer
        Outcome.Refused -> R.string.house_why_refused
        Outcome.Silent -> R.string.house_silent
        else -> null
    }

/** How many digits of a number are worth a look. */
private const val DIGITS = 6

/**
 * The state of a thing, all that its source says of it: "Accesa", "21,5 °C", "Aperta · Non si comanda da qui". And of a player
 * what it has on, "In riproduzione · Titolo · Artista".
 */
internal fun Thing.states(numbers: Numbers, text: (Int) -> String): List<String> = listOfNotNull(
    how?.let { text(kind.says(it)) },
    number?.let { numbers.measure(it, unit) },
    value,
    detail,
)

/** A number with its unit, as they are written by hand: "45%" and "30°", but "21,5 °C". */
private fun Numbers.measure(number: Double, unit: String?): String {
    val written = write(BigDecimal.valueOf(number), DIGITS)
    return if (unit == null) written else if (unit == "%" || unit == "°") written + unit else "$written $unit"
}

/**
 * What a room says of itself, what there is of it: its lights, how warm it is and its music, "2 luci accese · 21,5 °C · Musica in
 * pausa"; or, for a room that is only named, its lights and how many things it has, "2 luci accese · 4 cose". [plural] is the
 * text for so many, by its id and that number, before the number is put in it.
 */
internal fun RoomSays.words(numbers: Numbers, text: (Int) -> String, plural: (Int, Int) -> String, short: Boolean = false): List<String> {
    if (!reached) return listOf(text(R.string.house_room_unreached))
    fun many(id: Int, count: Int) = plural(id, count).format(numbers.write(BigDecimal(count)))
    val lit = when {
        lights == 0 -> null
        on == 0 -> plural(R.plurals.house_room_off, lights)
        else -> many(R.plurals.house_room_on, on)
    }
    if (short) return listOfNotNull(lit, many(R.plurals.house_room_things, count))
    return listOfNotNull(
        lit,
        warm?.let { numbers.measure(it, unit) },
        when (music) {
            How.Playing -> text(R.string.house_room_playing)
            How.Paused -> text(R.string.house_room_paused)
            else -> null
        },
    )
}

/** What is between two things that are said on one line. */
internal const val BETWEEN = " · "

/**
 * Whether what is said in parts, each as wide as it [wants] with what is between it and the one before, is on one line so
 * [wide]. Where it is not, and there is room for more lines, each part has one of its own: so none of them is cut, and no line
 * ends with what was between two of them.
 */
internal fun oneLine(wants: List<Int>, wide: Int): Boolean = wants.sum() <= wide

/** What the row of a thing says under its name: [where] it is, if that is known and is not all there is to say, and the [rest]. */
internal class Line(val where: String?, val rest: String) {
    override fun toString() = listOfNotNull(where, rest).joinToString(BETWEEN)
}

/**
 * What the row of a [thing] says under its name: where it is and how, or what is being done with it, or how that ended. The
 * [source] is the app that has it, as Android calls it.
 */
internal fun Housed.line(thing: Thing, source: String, numbers: Numbers, text: (Int) -> String): Line {
    val verb = doing[thing.id]
    val after = after[thing.id]?.first
    if (verb != null) return Line(thing.where, text(verb.doing))
    // When it is done how it is now says so by itself, if it says anything.
    if (after != null && (after != Outcome.Done || !thing.says)) return Line(null, text(after.word).format(source))
    val states = thing.states(numbers, text)
    return if (states.isEmpty()) Line(null, thing.where ?: text(thing.kind.title)) else Line(thing.where, states.joinToString(BETWEEN))
}

/** What a bar says: its [title], how what it is for is, [detail], and how far it is turned up, [percent], if it says that. */
internal class BarSays(val title: String, val detail: String, val percent: String?)

/** A level as a bar writes it: "60%". */
internal fun Numbers.percent(level: Int): String = write(BigDecimal(level)) + "%"

/**
 * What the bar of the lights of a room says: "Luci", and "3 di 4 accese", "Tutte spente" or "Tutte accese"; with one light, its
 * name and how it is. How bright they are where one of them dims and is on.
 */
internal fun LightsBar.says(numbers: Numbers, text: (Int) -> String, plural: (Int, Int) -> String): BarSays {
    val one = lights.singleOrNull()
    val title = one?.title ?: text(R.string.house_lights)
    val detail = when {
        !reached -> text(R.string.house_lights_unavailable)
        one != null -> one.how?.let { text(one.kind.says(it)) }.orEmpty()
        on == 0 -> text(R.string.house_lights_all_off)
        on == lights.size -> text(R.string.house_lights_all_on)
        else -> plural(R.plurals.house_lights_of, on).format(numbers.write(BigDecimal(on)), numbers.write(BigDecimal(lights.size)))
    }
    return BarSays(title, detail, level?.takeIf { on > 0 && reached }?.let(numbers::percent))
}

/**
 * What the bar of the music of a room says: "Musica", and "In riproduzione · Cassa cucina" with what it has on where its source
 * says that, or how the player is; where the room has [others], also which one it is, "In pausa · Cassa cucina". How loud it is.
 */
internal fun MusicBar.says(numbers: Numbers, text: (Int) -> String, others: Boolean = false): BarSays {
    val how = player.how
    val detail = when (how) {
        How.Playing -> listOf(text(R.string.house_playing), player.detail ?: player.title).joinToString(BETWEEN)
        null -> player.title
        else -> listOfNotNull(text(player.kind.says(how)), player.title.takeIf { others }).joinToString(BETWEEN)
    }
    return BarSays(text(R.string.house_music), detail, player.level?.takeIf { how != How.Unavailable }?.let(numbers::percent))
}

/**
 * What the row of somebody says under their name: where they are, [place], with the sign of home or of another place ([home],
 * null for none), and then, softer, since when and how old that is, [rest].
 */
internal class WhereLine(val home: Boolean?, val place: String, val rest: String?)

/**
 * The line of somebody who is so ([Whereabouts]): "In casa · da 2 ore", "Palestra · da 20 min · aggiornata 3 ore fa", or that
 * the [source] does not say where they are. [plural] is the text for so many, by its id and that number.
 */
internal fun Whereabouts.line(source: String, numbers: Numbers, text: (Int) -> String, plural: (Int, Int) -> String): WhereLine {
    fun many(id: Int, count: Int) = plural(id, count).format(numbers.write(BigDecimal(count)))
    return when (this) {
        Whereabouts.Untold -> WhereLine(null, text(R.string.house_untold).format(source), null)
        Whereabouts.Unknown -> WhereLine(null, text(R.string.house_place_unknown), null)
        is Whereabouts.At -> {
            val since = since?.let {
                when (it.span) {
                    Span.Minutes -> many(R.plurals.house_for_minutes, it.count)
                    Span.Hours -> many(R.plurals.house_for_hours, it.count)
                    Span.Days -> many(R.plurals.house_for_days, it.count)
                }
            }
            val heard = heard?.let {
                when (it.span) {
                    // It says how old it is only after an hour.
                    Span.Minutes -> null
                    Span.Hours -> many(R.plurals.house_updated_hours, it.count)
                    Span.Days -> many(R.plurals.house_updated_days, it.count)
                }
            }
            val place = if (home) text(R.string.house_home) else zone ?: text(R.string.house_away)
            WhereLine(home, place, listOfNotNull(since, heard).joinToString(BETWEEN).ifEmpty { null })
        }
    }
}
