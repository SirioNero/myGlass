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
