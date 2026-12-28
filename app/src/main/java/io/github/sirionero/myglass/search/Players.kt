package io.github.sirionero.myglass.search

/** What goes to a music app is no longer than a name, and has no more words than a title: a song, an album, who made them. */
private const val SENT_LONGEST = 40
private const val SENT_WORDS = 5
private const val SENT_LETTERS = 3

/** More figures than these in a row are the number of something: a phone, a card, an account. */
private const val SENT_FIGURES = 6

/** A word of letters with this many figures among them is a code: that of somebody's taxes, of a document, of a parcel. */
private const val CODE_FIGURES = 5

/** The songs of an answer, at most, of those that can be played. */
internal const val SONGS = 12

private val SPACES = Regex("""\s+""")
private val MAIL = Regex("""[^\s@]+@[^\s@]+""")
private val WEB = Regex(
    """(?i)://|(^|\s)www\.|(^|\s)[\p{L}\d-]+(\.[\p{L}\d-]+)*\.(com|org|net|it|eu|io|info|de|fr|uk|es|ch|at|nl|be|app|dev|me|co|tv|fm|xyz|online|site)(/\S*)?($|\s)""",
)

/** Figures one after the other, also with the signs that people write between them in a number: "333 123 4567", "(055) 12-34-56". */
private val FIGURES = Regex("""\d([\s.\-/()]{0,2}\d){$SENT_FIGURES,}""")

/** The words that say that what follows is a street, in the languages of myGlass and a few more. */
private val STREETS = setOf(
    "via", "viale", "piazza", "piazzale", "corso", "largo", "vicolo", "strada", "contrada", "street", "st", "avenue", "ave", "road",
    "rd", "lane", "boulevard", "square", "rue", "platz", "strasse", "straße",
)

/**
 * Whether what is [typed] may go to a music app, with a touch on its name under the results: words that may be a song, an album,
 * or who made them. Three letters or more, forty signs and five words at the most; and nothing that says something of the
 * person: a [sum], a phone number, a mail, an address on the web or in a street, a number of more than six figures, or a code of
 * letters and figures.
 */
internal fun sendable(typed: String, sum: Boolean): Boolean {
    val text = typed.trim()
    if (sum || text.length > SENT_LONGEST || text.count(Char::isLetter) < SENT_LETTERS) return false
    val words = text.split(SPACES)
    if (words.size > SENT_WORDS) return false
    if (MAIL.containsMatchIn(text) || WEB.containsMatchIn(text) || FIGURES.containsMatchIn(text)) return false
    if (words.any { word -> word.any(Char::isLetter) && word.count(Char::isDigit) >= CODE_FIGURES }) return false
    // A street is a street with its number: "Via con me" and "Piazza Grande" are songs.
    val street = words.any { it.lowercase().trimEnd('.', ',') in STREETS }
    return !(street && words.any { word -> word.any(Char::isDigit) })
}

/** The words that an answer is for: those that were typed, but for the spaces at their two ends. */
internal fun askedFor(typed: String): String = typed.trim()

/**
 * A song that a music app has found, as it is shown: [id] is what the app knows it by, to play it. Only text, and an address. One
 * that myCar found [opens] at an address of its service ([carLink]), which is its id too.
 */
internal data class Track(val id: String, val title: String, val about: String?, val cover: String?, val opens: String? = null)

/** What a music app has said, or is saying, for some words. */
internal sealed interface Heard {
    /** It is asked, and has not answered yet. */
    data object Asking : Heard

    /**
     * Its [songs], the best first. None when it has nothing for those words. With [more] while it looks in its other services too,
     * of which the songs come under these. Of a service of myCar, with the [page] of all its results for the words, where it gave one.
     */
    class Songs(val songs: List<Track>, val more: Boolean = false, val page: String? = null) : Heard

    /** It doesn't let myGlass look in it, or can't look for anything. */
    data object Refused : Heard

    /**
     * It has not answered in time, or has gone while it was asked. That is no no: one may be slow once, as when its process begins
     * cold, or when it asks a server of its own.
     */
    data object Late : Heard

    /** A service of myCar did not look, and myCar said why ([CarTrouble]), with the [page] of its results where it gave one. */
    class Trouble(val trouble: CarTrouble, val page: String?) : Heard
}

/**
 * Whether an app that was asked is asked once more, by itself, while its row still says that it is asked: one that has not answered
 * in time, which may have been waking. As Xonos, while it connects again to its server: it keeps the question, and has the answer
 * ready for the second. Once: the second answer is the answer.
 */
internal fun askAgain(heard: Heard): Boolean = heard == Heard.Late

/**
 * The songs of a first answer and, under them, those of the [rest], which the app found looking in its other services too: none
 * among them, and none twice, by their ids. [SONGS] at the most.
 */
internal fun List<Track>.withRest(rest: List<Track>): List<Track> = (this + rest).distinctBy { it.id }.take(SONGS)

/**
 * The music apps that would not let themselves be searched, by their packages, once [app] has [heard] what it said: one that said
 * no, or can't look for anything, is among them, and one that answered is not. One that has not answered in time is as it was: its
 * name stays under what is typed, for a second touch.
 */
internal fun Set<String>.after(app: String, heard: Heard): Set<String> = when (heard) {
    Heard.Refused -> this + app
    is Heard.Songs -> this - app
    Heard.Late, Heard.Asking, is Heard.Trouble -> this
}

/**
 * The music and video apps that have a row of their own under what is typed, of these that are on: not one that can't be searched
 * ([Manner.Refuses]: it would not let itself be searched since myGlass started, [refused], and it opens on no results of its own),
 * unless it said so for the words that are typed now ([saidNo]), with its row there already. That one keeps its place until other
 * words, and nobody asks it anything: the row does not go from under a finger, nor does what is under it come up.
 */
internal fun List<PlayerApp>.inRow(refused: Set<String>, saidNo: Set<String>): List<PlayerApp> =
    filter { it.manner(refused) != Manner.Refuses || it.app in saidNo }

/** What the music app [app] has said for [words], when it was [asked]: each time that it is asked is another. */
internal class Reply(val words: String, val app: String, val heard: Heard, val asked: Long)

/**
 * The answers when [app] is asked for [words], or has answered for them: they are for those words only, and with other words those
 * for the words before go. One that is asked again keeps its place, and the others too: a new one goes under them all.
 */
internal fun List<Reply>.with(words: String, app: String, heard: Heard, asked: Long): List<Reply> {
    val kept = filter { it.words == words }
    val one = Reply(words, app, heard, asked)
    return if (kept.any { it.app == app }) kept.map { if (it.app == app) one else it } else kept + one
}

/** What [app] has [heard] when it was [asked], in its place: only while that is still the last time it was asked, for those words. */
internal fun List<Reply>.answered(app: String, asked: Long, heard: Heard): List<Reply> =
    map { if (it.app == app && it.asked == asked) Reply(it.words, app, heard, asked) else it }

/**
 * The answers once nobody is there to wait for those still on their way, as when the search is closed and kept: what came stays, for
 * when it is found again, and an app that is still asked has its row to be touched again, as if it never was. Nor is it asked once
 * more by itself ([askAgain]). Of one that was looking in its other services too there are the songs that came.
 */
internal fun List<Reply>.paused(): List<Reply> = mapNotNull { reply ->
    when (val heard = reply.heard) {
        Heard.Asking -> null
        is Heard.Songs -> if (heard.more) Reply(reply.words, reply.app, Heard.Songs(heard.songs, page = heard.page), reply.asked) else reply
        is Heard.Trouble, Heard.Refused, Heard.Late -> reply
    }
}

/** The answers that are for what is [typed] now: when the words change, those for the words before go. */
internal fun List<Reply>.of(typed: String): List<Reply> = filter { it.words == askedFor(typed) }

/** The answers once [app] is turned off: what it said goes, and so what it says after that has no place ([awaits]). */
internal fun List<Reply>.turnedOff(app: String): List<Reply> = filter { it.app != app }

/**
 * Whether what [app] says, when it was [asked], still has its place among the answers: that is still the last time it was asked,
 * for the words that are typed, and it has not been turned off since. Of an answer that has none nothing is read: no song, no no,
 * no cover.
 */
internal fun List<Reply>.awaits(app: String, asked: Long): Boolean = any { it.app == app && it.asked == asked }

/**
 * Whether the picture at an address, of which [scheme] and [authority] were read, may be read for a song of [app]: only from a
 * provider of that same app, by what Android says of whose that is ([owner] of an authority), and never by what the address says
 * of itself. Not from the network, and not from an authority that names somebody, as one with a user in it.
 */
internal fun ownCover(scheme: String?, authority: String?, app: String, owner: (authority: String) -> String?): Boolean =
    scheme == "content" && authority != null && AUTHORITY.matches(authority) && owner(authority) == app

private val AUTHORITY = Regex("""[A-Za-z0-9._-]+""")

/**
 * What came late, in the order it came: the slow sources that answered when the rest was on the screen already ([found]). [before]
 * is the order of the last time: what is still there keeps its place, and what is new goes under it. So nothing on the screen moves,
 * whoever answers first. With the pieces, their order, for the next time.
 */
internal fun <T> arrived(found: List<Section<T>>, before: List<String>): Pair<List<Piece<T>>, List<String>> {
    val pieces = LinkedHashMap<String, Piece<T>>()
    for (section in found) pieces["group ${section.group.name}"] = Piece.Rows(section)
    val order = before.filter { it in pieces } + pieces.keys.filter { it !in before }
    return order.map { pieces.getValue(it) } to order
}

/**
 * A service through which other apps may look in a music app, as Android names it ([BROWSED]): the [app] and the class of the
 * [service]; whether any app may connect to it, as myGlass holds no permission that it could ask for ([open]); and whether the
 * app [opens], with a screen among the apps of the phone, the one that the list of the apps looks for.
 */
internal data class Browsed(val app: String, val service: String, val open: Boolean, val opens: Boolean)

/**
 * The music apps that the search offers, of the services that Android has [browsed]: one each, the first that any app may
 * connect to, never myGlass ([me]), and only of an app that can be opened. Android has services of its own that nobody calls a
 * music app, as that of Bluetooth, which has no screen. One that was turned on and can be opened no more is as one gone from
 * the phone: [keptPlayers] leaves nothing of it.
 */
internal fun offered(browsed: List<Browsed>, me: String): List<Browsed> =
    browsed.filter { it.open && it.opens && it.app != me }.distinctBy { it.app }

/** How a music app of the phone is for the search: off, on, or on in a copy and not here, where nobody has allowed it. */
internal enum class PlayerLine { Off, On, Copied }

/**
 * What is left of the music apps that were [chosen], by their packages, and of those that were [granted] with a finger on this
 * phone, as the apps are [there] now, each by the certificate that it is signed with; null as long as nobody has looked. A grant
 * holds only for an app that is still chosen, whoever has changed that, and is there with the same signature. When it is gone, or
 * has come back with another signature, nothing is left of either: it was not a copy that brought the choice. A choice that only a
 * copy has stays, and is said: it is turned on again with a finger, here.
 */
internal fun keptPlayers(there: List<Signed>?, chosen: Set<String>, granted: List<Signed>): Pair<Set<String>, List<Signed>> {
    if (there == null) return chosen to granted
    val gone = granted.filter { it !in there }.mapTo(HashSet()) { it.app }
    return chosen - gone to granted.filter { it in there && it.app in chosen }.distinctBy { it.app }
}

/** How the music app [app] is for the search, by what is [chosen] and what was [granted], once that was [keptPlayers]. */
internal fun playerLine(app: String, chosen: Set<String>, granted: List<Signed>): PlayerLine = when {
    app !in chosen -> PlayerLine.Off
    granted.any { it.app == app } -> PlayerLine.On
    else -> PlayerLine.Copied
}

/**
 * Whether the results may offer the music apps: one of those [there], by their packages, lets itself be searched (it has not
 * [refused]), and none is on yet, by what is [chosen] and was [granted]. Only the page of the search turns one on, with a finger.
 */
internal fun mayOfferPlayers(there: List<String>, chosen: Set<String>, granted: List<Signed>, refused: Set<String>): Boolean =
    there.any { it !in refused } && there.none { playerLine(it, chosen, granted) == PlayerLine.On }

/**
 * The connections to the music apps that are on their way, one for each key: a new one takes the place of the one before, which is
 * let go ([letGo]). One that ends leaves its place, if that is still its own: then nothing holds it any more, nor what it was to
 * tell, which may hold the screen that asked for it.
 */
internal class OnItsWay<K : Any, T : Any>(private val letGo: (T) -> Unit) {
    private val going = HashMap<K, T>()

    /** What is on its way now, by its key. */
    val now: Map<K, T>
        @Synchronized get() = going.toMap()

    /** [one] is on its way for [key]: the one before is let go. */
    @Synchronized
    fun start(key: K, one: T) {
        going.put(key, one)?.takeIf { it !== one }?.let(letGo)
    }

    /** [one] has ended: its place is free, if it is still its own. */
    @Synchronized
    fun ended(key: K, one: T) {
        if (going[key] === one) going.remove(key)
    }

    /** The one of [key] is let go, if there is one. */
    @Synchronized
    fun stop(key: K) {
        going.remove(key)?.let(letGo)
    }

    /** All are let go. */
    @Synchronized
    fun stopAll() {
        val all = going.values.toList()
        going.clear()
        all.forEach(letGo)
    }
}
