package io.github.sirionero.myglass.playing

import androidx.compose.ui.graphics.ImageBitmap
import io.github.sirionero.myglass.search.told

/** What the app that plays can be asked for, in the order that its keys are in. */
enum class Key { Before, Play, After }

/** The picture of a song, as small as it is shown. The same one is the same object: see [Players]. */
class Cover(val picture: ImageBitmap)

/**
 * What there is to show of what plays. Two that look the same are the same one, and nothing is composed or drawn for the second:
 * how far the song has gone, which an app may say each second, is in none of them.
 */
sealed interface Playing {
    /** Android doesn't let myGlass know: nobody has allowed it to. */
    data object Refused : Playing

    /** Nothing plays. [last] is the package of the app that did, if a touch can have it go on. */
    data class Silence(val last: String?) : Playing

    /**
     * A song that plays, or that waits to go on.
     *
     * @param app the package of the app that plays it
     * @param title what it is called, and [artist] who plays it: one of the two may not be there
     * @param keys what the app can be asked for now
     * @param late it has no [cover], and one may still come: everything is where it is with one
     */
    data class Song(val app: String, val title: String?, val artist: String?, val plays: Boolean, val keys: Set<Key>, val cover: Cover?, val late: Boolean = false) : Playing
}

/** Which keys there are of it, */
internal val Playing.which: Keys
    get() = when (this) {
        Playing.Refused -> Keys.None
        is Playing.Silence -> if (last == null) Keys.None else Keys.Play
        is Playing.Song -> if (cover != null || late) Keys.All else Keys.Bare
    }

/** and those that have an answer now. */
internal val Playing.lit: Set<Key>
    get() = when (this) {
        Playing.Refused -> emptySet()
        is Playing.Silence -> if (last == null) emptySet() else setOf(Key.Play)
        is Playing.Song -> keys
    }

/** What a touch does on what plays. */
sealed interface Touch {
    /** Asks the app for what is on this key. */
    data class Press(val key: Key) : Touch

    /** Opens the app. */
    data object Open : Touch

    /** Asks the person to let myGlass know what plays. */
    data object Allow : Touch
}

/** What a finger does [on] this key, or beside all of them; or null where it has no answer: a key that the app doesn't give opens nothing either. */
internal fun Playing.touch(on: Key?): Touch? = when {
    this == Playing.Refused -> Touch.Allow
    on != null -> Touch.Press(on).takeIf { on in lit }
    this == Playing.Silence(null) -> null
    else -> Touch.Open
}

/** What is known of an app that plays, or that did and is still there. */
internal interface Heard {
    val title: String?
    val artist: String?
    val plays: Boolean
}

/**
 * Which of these is shown, in the order of Android, where the one that was heard last comes first: the first that plays; if none
 * does the one that was shown before, [last], as long as it is there; else the first with a title. One that says neither what
 * it plays nor who plays it doesn't count.
 */
internal fun <H : Heard> List<H>.toShow(last: (H) -> Boolean): H? {
    val known = filter { it.title != null || it.artist != null }
    return known.firstOrNull { it.plays } ?: known.firstOrNull(last) ?: known.firstOrNull { it.title != null }
}

/**
 * What there is to show when there is nobody to show. To whom may not know who plays Android says the same, as soon as the access is
 * taken back: that it isn't [allowed] comes before the [silence], or a touch on the widget would have nothing to ask for.
 */
internal fun quiet(allowed: Boolean, silence: () -> Playing.Silence): Playing = if (allowed) silence() else Playing.Refused

/** What an app says that it can do now, as Android numbers it. */
private const val PAUSE = 1L shl 1
private const val PLAY = 1L shl 2
private const val BEFORE = 1L shl 4
private const val AFTER = 1L shl 5
private const val PLAY_PAUSE = 1L shl 9

/** The keys that have an answer in an app that says that it can do these [actions]: the one in the middle stops what [plays], and has the rest go on. */
internal fun keys(actions: Long, plays: Boolean): Set<Key> = buildSet {
    fun has(action: Long) = actions and action != 0L
    if (has(BEFORE)) add(Key.Before)
    if (has(PLAY_PAUSE) || has(if (plays) PAUSE else PLAY)) add(Key.Play)
    if (has(AFTER)) add(Key.After)
}

/**
 * The first of what another app may have written in more than one place, on one line and no longer than there is ever room for.
 * Each is read only if those before it say nothing.
 */
internal fun firstTold(vararg texts: () -> CharSequence?): String? = texts.firstNotNullOfOrNull { told(it()) }

/** No cover is kept with more pixels than these on a side, wherever it is shown. */
internal const val COVER_MOST = 512

/** How many pixels a cover has on a side, where the largest place that it is shown in has so many [shown]: a picture that is smaller is not made larger. */
internal fun coverSide(wide: Int, high: Int, shown: Int): Int = minOf(wide, high, minOf(shown, COVER_MOST)).coerceAtLeast(1)

/** How long the cover of a song is waited for, in milliseconds: many apps say what plays first, and bring its picture a moment later. */
internal const val COVER_WAITS = 700L

/**
 * This song as it is shown while its cover is waited for, that has been playing [since] so long, after what was there [before]. It has
 * the cover of the last song of the same app, and never one of another app, which has nothing to do with it. Where there was none the
 * words are already where they are beside a cover, or they would move when it comes. But an app whose last song had none isn't waited
 * for: at each song, and each time that the Home is back, the words would go there and back.
 */
internal fun Playing.Song.awaiting(before: Playing?, since: Long): Playing.Song = when {
    cover != null || since >= COVER_WAITS -> this
    before is Playing.Song && before.app == app -> copy(cover = before.cover, late = before.late)
    else -> copy(late = true)
}
