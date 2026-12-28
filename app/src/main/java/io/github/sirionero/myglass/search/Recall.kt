package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.apps.asksForSpace
import kotlinx.serialization.Serializable
import java.text.Normalizer
import java.util.Locale

/*
 * What the search remembers of itself, with no Android. A search alone that was closed without reaching anything is found again as it
 * was for a while, in the memory only ([Left]); the words that took somebody somewhere are under the apps opened more ([Searched]), in a
 * file of this phone that no copy has.
 */

/** For how long a search closed without reaching anything is found again, in minutes, as the page of the search offers it: none first. */
internal val KEEPS = listOf(0, 5, 15, 60)
internal const val KEEP_FIRST = 5

/** For how long the recent searches stay, in days, as the page offers it: none first. */
internal val RECENT_DAYS = listOf(0, 1, 7, 30)
internal const val RECENT_FIRST = 7

/** How many recent searches there are at the most, and how many are seen before "Show more". */
internal const val RECENT_MOST = 8
internal const val RECENT_SEEN = 3

/** The fewest signs that words must have to be among the recent searches: fewer say little, and are typed again at once. */
internal const val RECENT_LEAST = 4

private const val MINUTE = 60_000L
private const val DAY = 24 * 60 * MINUTE

/**
 * Where a list was: the [key] of the row at its top, and how far that was scrolled, in pixels. A key and not a place: what the phone
 * finds is looked for again, and a row may be somewhere else by then, or not there at all.
 */
internal data class Scrolled(val key: Any, val offset: Int)

/**
 * A search alone that closed without any row reaching anything: its [words], the groups whose other rows had been asked for
 * ([opened]), where its list was ([at]), and when it closed ([closed]), on the clock that counts the time since the phone started,
 * sleep too: a change of the hour, or of the date, moves nothing of it. And what else was open: the row of the events over ([past]),
 * and the music apps that had all their songs shown ([songs]), as where the list was is in those; and when the words were written, on
 * the wall clock ([written]), which a new event is read from. Nothing of what was found: that is looked for again from the words, so a
 * private space locked meanwhile, an app taken away, a message deleted or a notification gone do not come back by themselves.
 */
internal class Left(
    val words: String,
    val opened: Set<Group>,
    val at: Scrolled?,
    val closed: Long,
    val past: Fold? = null,
    val songs: Set<String> = emptySet(),
    val written: Long? = null,
)

/**
 * Whether it is to be found again [now], on the same clock, when the search is kept so many [minutes]: from the moment it was closed,
 * and never with none. A clock that is behind the moment it closed is that of a phone that started again.
 */
internal fun Left.alive(now: Long, minutes: Int): Boolean = minutes > 0 && words.isNotBlank() && now - closed in 0 until minutes * MINUTE

/**
 * What closing the search alone leaves [now]: what was [written], unless it reached something with those very words ([spent]), and
 * nothing for nothing written.
 */
internal fun leftOf(
    written: String,
    spent: String?,
    opened: Set<Group>,
    at: Scrolled?,
    now: Long,
    past: Fold? = null,
    songs: Set<String> = emptySet(),
    writtenAt: Long? = null,
): Left? = if (written.isBlank() || written == spent) null else Left(written, opened, at, now, past, songs, writtenAt)

/**
 * What a search alone that is back ([left]) had open besides its groups, for its own words and only until they change: other words
 * close what was open for those, and coming back to them does not open it again.
 */
internal class Opened(private var left: Left?) {
    /** What it had open, while what is typed is still its [words]. */
    fun of(words: String): Left? = left?.takeIf { it.words.trim() == words.trim() }.also { if (it == null) left = null }

    /** When these [words] were written: as the search that is back had them, while they are its own; else [now]. */
    fun writtenAt(words: String, now: Long): Long = of(words)?.written ?: now
}

/**
 * A moment, as two clocks have it: the [wall] one, in milliseconds since 1970 everywhere in the world, which a change of the hour does
 * not move but a hand can; and the time since the phone started, sleep too ([since]), in the start that has the number [boot], which no
 * hand moves. Without that number ([boot] -1) only the wall one counts.
 */
@Serializable
data class Moment(val wall: Long, val boot: Int = -1, val since: Long = 0)

/**
 * How long before [now] it was: within the same start of the phone by the clock that no hand moves; from another by the wall one, and
 * then a clock that was put back makes nothing younger than now.
 */
internal fun Moment.age(now: Moment): Long =
    if (boot >= 0 && boot == now.boot && now.since >= since) now.since - since else (now.wall - wall).coerceAtLeast(0)

/**
 * What words reached, for the figure of their row: of which [kind] it was, and its [key] there, or the [colour] of the calendar of an
 * event. Never a title, nor anything that it says.
 */
@Serializable
data class Reached(val kind: String, val key: String = "", val colour: Int? = null) {
    companion object {
        /**
         * Somebody of the address book, by the number of the contact alone: never its lookup key, which for a contact of no account
         * Android makes of the letters of the name ([plain]).
         */
        const val PERSON = "person"
        const val EVENT = "event"

        /** A thing of the house, by the code of its kind; or a room. */
        const val HOUSE = "house"
        const val ROOM = "room"

        /** A song of the phone. */
        const val SONG = "song"

        /** An app, by its key: what one of its shortcuts opened. */
        const val APP = "app"

        /** The app of a package, in the profile of myGlass: a music app, a store. */
        const val PACKAGE = "package"

        /** The web, by the package that looked there; none for the browser of the phone. */
        const val WEB = "web"

        /** A page of Wikipedia, of those the search showed. */
        const val WIKI = "wiki"

        /** A page of Android's settings, by its name. */
        const val PAGE = "page"

        /** A file, by the name of the mark of its kind. */
        const val FILE = "file"

        /** An app to download, by its package. */
        const val DOWNLOAD = "download"
    }
}

/** One of the recent searches: the [words] as they were typed, but for the spaces at their ends; when they reached something, and what. */
@Serializable
data class Searched(val words: String, val at: Moment, val reached: Reached)

/** The words as they are the same for whoever looks at them: without capitals or accents, with one space between two. "Caffè " is "caffe". */
internal fun sameWords(words: String): String {
    val plain = Normalizer.normalize(words.trim(), Normalizer.Form.NFD)
    val out = StringBuilder(plain.length)
    var apart = false
    for (c in plain) {
        when {
            Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> {}
            c.isWhitespace() -> apart = true
            else -> {
                if (apart && out.isNotEmpty()) out.append(' ')
                apart = false
                out.append(c)
            }
        }
    }
    return out.toString().lowercase(Locale.ROOT)
}

/**
 * The recent search that [typed] words make [now], having [reached] something; null when they make none. Where what they reached is
 * never remembered it is null itself (see [Found.reached]); and so are words of fewer than [RECENT_LEAST] signs, and those that may say
 * something of the person ([sendable] false: numbers of more than six figures, codes, phones, mails, addresses).
 */
internal fun searchedOf(typed: String, reached: Reached?, sendable: Boolean, now: Moment): Searched? {
    val words = typed.trim()
    // The spaces between the words are no signs: "tv a" is three of them.
    if (reached == null || !sendable || words.codePoints().filter { !Character.isWhitespace(it) }.count() < RECENT_LEAST) return null
    return Searched(words, now, reached)
}

/**
 * Those that are still there [now], kept so many [days]: as they are, the newest first, without the second of two that are the same
 * ([sameWords]), and no more than [RECENT_MOST]. With no days, none.
 */
internal fun List<Searched>.fresh(now: Moment, days: Int): List<Searched> {
    if (days <= 0) return emptyList()
    val seen = HashSet<String>()
    return filter { it.at.age(now) < days * DAY && seen.add(sameWords(it.words)) }.take(RECENT_MOST)
}

/**
 * With [one] first, in the place of one that has the same words, and only those that are still there [now] ([fresh]). The same that
 * reached the same within a minute, as with each step of the bar of a light, changes nothing: nothing is written again.
 */
internal fun List<Searched>.with(one: Searched, now: Moment, days: Int): List<Searched> {
    val first = firstOrNull()
    if (first != null && first.reached == one.reached && sameWords(first.words) == sameWords(one.words) && first.at.age(now) < MINUTE) return fresh(now, days)
    return (listOf(one) + without(one.words)).fresh(now, days)
}

/** Without the one that has these [words], or the same ones ([sameWords]). */
internal fun List<Searched>.without(words: String): List<Searched> {
    val same = sameWords(words)
    return filter { sameWords(it.words) != same }
}

/**
 * Those that a file has, as they are kept now: of somebody only the number of the contact ([Reached.PERSON]). Where its lookup key was
 * kept beside it, that goes as the file is read, and from the file with the writing that follows: for a contact of no account, as most
 * are on GrapheneOS, Android makes that key of the letters of the whole name (ContactLookupKey, in AOSP), and the name could be read
 * back from it, without capitals and accents.
 */
internal fun List<Searched>.plain(): List<Searched> = map { one ->
    val key = one.reached.key
    if (one.reached.kind == Reached.PERSON && ' ' in key) one.copy(reached = one.reached.copy(key = key.substringBefore(' '))) else one
}

/**
 * What a row reaches, for the recent searches; null for what is never one of them. Not an app of the row of the apps, which is among
 * those opened more already; nothing of the private space, which is not told even there; nor what somebody wrote, a conversation, a
 * text message or a notification, whose words were typed to find what people say; nor a note, a new event, a timer, an alarm, a sum or
 * a number to call, which are what was typed.
 */
internal val Found.reached: Reached?
    get() = when (this) {
        is Found.Human -> Reached(Reached.PERSON, "${person.id}")
        is Found.Event -> Reached(Reached.EVENT, colour = event.colour)
        is Found.OfHouse -> Reached(Reached.HOUSE, thing.kind.code)
        is Found.Board -> Reached(Reached.ROOM)
        is Found.Somebody -> contact?.let { Reached(Reached.PERSON, "${it.id}") } ?: Reached(Reached.HOUSE, thing.kind.code)
        is Found.Tune -> Reached(Reached.SONG)
        is Found.Document -> Reached(Reached.FILE, file.mark.name)
        is Found.Page -> Reached(Reached.PAGE, page.name)
        is Found.Action -> Reached(Reached.APP, app.key).takeIf { !app.secret }
        is Found.Web -> Reached(Reached.WEB, with?.app.orEmpty())
        is Found.InStore -> Reached(Reached.PACKAGE, store.id)
        is Found.Download -> Reached(Reached.DOWNLOAD, app.id)
        is Found.Listen -> Reached(Reached.PACKAGE, app.app)
        is Found.App, is Found.Sum, is Found.Call, is Found.Chat, is Found.Text, is Found.Notice, is Found.Plan, is Found.Jot, Found.Space,
        is Found.Free, is Found.NoCalendar, is Found.FromWeb, is Found.Again, is Found.Clock -> null
    }

/**
 * The words that are spent as the search alone goes, as those that reached something ([spent], for [leftOf]): and so is what was
 * [written] when it is the whole name of the private space, as one of its names that find it says it ([space]), touched or not.
 * Whoever opened the search after that would read it, with the row that opens a space that is hidden while it is locked.
 */
internal fun spentOn(written: String, spent: String?, space: Collection<String>): String? = if (asksForSpace(written, space)) written else spent

/**
 * What the [typed] words that [reached] something are among the recent searches: nothing where they are the whole name of the
 * private space, as one of its names that find it says it ([space]), whatever row they reached, as with [spentOn]. Whoever opened the
 * search after that would read them there, and a touch would bring the row that opens a space that is hidden while it is locked.
 */
internal fun recentOn(typed: String, reached: Reached?, space: Collection<String>): Reached? = reached.takeUnless { asksForSpace(typed, space) }
