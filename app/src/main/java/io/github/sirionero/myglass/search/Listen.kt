package io.github.sirionero.myglass.search

import java.net.URLEncoder

/** What an app of the phone plays: songs, or films and videos. Its row is in the group of that, and on the page under its name. */
internal enum class Medium { Music, Video }

/**
 * An app that opens on its own results for some words, by its package, as its makers say it does: the addresses that do that,
 * tried in this order, with [WORDS] where the words go; and whether the service through which other apps look in it ([BROWSED])
 * [answers] them at all. Spotify's lets in only the apps of cars and watches that it knows: asked, it would say no each time.
 * What Android says of the app comes first: an address is used only where Android says that this app, and no other, opens it.
 */
internal class Searchable(val app: String, val medium: Medium, val opens: List<String>, val answers: Boolean = true)

/** Where the words go in an address of [Searchable]. */
internal const val WORDS = "{q}"

/**
 * The apps whose own results open from outside, and how: a line here is all that another one takes, with where it is written
 * (ricerca.md, «Dentro le app di musica»). Any other app that Android says has a search of its own ([PlayerApp.searches]) opens
 * on it too, with no line here.
 */
internal val SEARCHABLE = listOf(
    // Spotify's own address of a search, as it opens its search with the words (librespot reads spotify:search:… as Spotify's
    // own), and its page of results on the web, which its app opens too, for one that does not take the first.
    Searchable("com.spotify.music", Medium.Music, listOf("spotify:search:$WORDS", "https://open.spotify.com/search/$WORDS"), answers = false),
    // The page of results of YouTube, which its app opens where it says so to Android.
    Searchable("com.google.android.youtube", Medium.Video, listOf("https://www.youtube.com/results?search_query=$WORDS")),
)

/** What [SEARCHABLE] says of [app]; null for one that it does not know, which is a music app as Android says, and no more. */
internal fun searchable(app: String): Searchable? = SEARCHABLE.firstOrNull { it.app == app }

/**
 * The address [template] with the [words] in it, as words go in an address: each sign that is not a letter, a figure or one of
 * "-._~" in its bytes, a space too. A slash is a space first: in Spotify's address of a search it leaves its page empty, and for
 * a search it is as good as a space ("AC/DC" finds AC/DC as "AC DC" does).
 */
internal fun withWords(template: String, words: String): String =
    template.replace(WORDS, URLEncoder.encode(words.trim().replace('/', ' '), Charsets.UTF_8).replace("+", "%20").replace("*", "%2A").replace("%7E", "~"))

/** How the row of a music or video app works, for some words. */
internal enum class Manner {
    /** A touch asks it, and what it finds comes back under its row. */
    Answers,

    /** A touch opens it on its own results for the words. */
    Opens,

    /** It does neither: its row says so, and takes no touch. */
    Refuses,
}

/**
 * How the row of an app works: one that [browses], with a service through which it may answer, is asked, until it has said no
 * since myGlass started ([refused]); then, or without one, it opens on its own results, where Android says it [opens] there with
 * the words; and if it does neither, it can't be searched.
 */
internal fun manner(browses: Boolean, refused: Boolean, opens: Boolean): Manner = when {
    browses && !refused -> Manner.Answers
    opens -> Manner.Opens
    else -> Manner.Refuses
}

/** How the row of this app works, with those that [refused] since myGlass started. */
internal fun PlayerApp.manner(refused: Set<String>): Manner = manner(browses, app in refused, opens != null || searches != null)

/** How many of the songs that an app found are under its row before somebody asks for the others. */
internal const val FEW_SONGS = 3

/** The songs under the row of an app: the first [FEW_SONGS], or [all] of them. */
internal fun shownSongs(songs: List<Track>, all: Boolean): List<Track> = if (all) songs else songs.take(FEW_SONGS)

/**
 * What is under the row of [app], each by a key of its own, for Arrivals: the songs that are shown, and the word that shows the
 * others, where there are others. As they come, all that is under them goes down.
 */
internal fun underRow(app: String, songs: List<Track>, all: Boolean): List<Any> =
    shownSongs(songs, all).map { "song $app ${it.id}" } + listOfNotNull("songs $app".takeIf { !all && songs.size > FEW_SONGS })

/** What [app] found for the words of these answers, under its row: only while it is one that answers. */
internal fun List<Reply>.songsOf(app: PlayerApp, refused: Set<String>): List<Track> =
    if (app.manner(refused) != Manner.Answers) emptyList() else (firstOrNull { it.app == app.app }?.heard as? Heard.Songs)?.songs.orEmpty()

/**
 * The rows that look for [words] inside the music and video [apps] that are on and have one ([inRow]), each in the group of what
 * it plays; none for words that may not go to an app (null), nor for no words.
 */
internal fun insideRows(words: String?, apps: List<PlayerApp>): List<Section<Found>> {
    if (words.isNullOrEmpty()) return emptyList()
    return listOf(Medium.Music to Group.Listen, Medium.Video to Group.Watch)
        .map { (medium, group) -> Section(group, apps.filter { it.medium == medium }.map { Found.Listen(words, it) }) }
        .filter { it.rows.isNotEmpty() }
}

/**
 * These answers with the rows that look [inside] the music and video apps, each over the first group that comes after its own among
 * what came in time, as the rows of the web are there: made of the words alone, they are there from the first frame, and with other
 * words they are those of the words now. The rest stays as it was.
 */
internal fun <T> Answers<T>.withInside(inside: List<Section<T>>): Answers<T> {
    if (inside.isEmpty() && all.none { it.group in INSIDE }) return this
    val placed = first.filterTo(ArrayList()) { it.group !in INSIDE }
    for (one in inside.filter { it.rows.isNotEmpty() }.sortedBy { it.group }) {
        val at = placed.indexOfFirst { it.group > one.group }
        placed.add(if (at < 0) placed.size else at, one)
    }
    return Answers(placed, late.filter { it.group !in INSIDE })
}
