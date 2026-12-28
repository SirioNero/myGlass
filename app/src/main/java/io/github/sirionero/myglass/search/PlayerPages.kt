package io.github.sirionero.myglass.search

/*
 * The music and video apps that open a page of their own results for some words, from outside, at an address of theirs: one of
 * these is a touch away from what is typed even when it lets nobody look in it, as Spotify, or has no service to look in at all,
 * as YouTube. Data: an app more is a line here, and its name in [VIDEOS] for one of videos. Pure, with tests (PlayerPagesTest,
 * SearchListenTest). It counts only where Android says that the app opens the address (MusicApps), and then the app is never asked
 * anything: a touch on its row opens it there.
 */

/** Where the words go in an address of [RESULTS_AT]. */
internal const val WORDS_AT = "%s"

/**
 * The pages of results that these music and video apps open, by their packages: the first address that Android says the app opens
 * is the one. Of Spotify its "content linking": its own address, then that of its pages on the web, which it opens too. Of YouTube
 * the page of its results on the web, which its app opens as launchers open it there; and LibreTube, which says in its manifest
 * that it opens that page ("search prefix").
 */
internal val RESULTS_AT: Map<String, List<String>> = mapOf(
    "com.spotify.music" to listOf("spotify:search:%s", "https://open.spotify.com/search/%s"),
    "com.google.android.youtube" to listOf("https://www.youtube.com/results?search_query=%s"),
    "com.github.libretube" to listOf("https://www.youtube.com/results?search_query=%s"),
)

/** Of the apps of [RESULTS_AT], those of films and videos: their rows are under «To watch», and the others under «To listen to». */
internal val VIDEOS: Set<String> = setOf("com.google.android.youtube", "com.github.libretube")

/** The page of results that Android says an app opens: at [address], one of [RESULTS_AT], with its [activity]. */
internal data class OwnResults(val address: String, val activity: String)

private val SPACES = Regex("""\s+""")

/**
 * The page at [address], one of [RESULTS_AT], with the results of [words]: as they go in an address, every sign escaped but letters
 * and figures ([WebPlaces.encoded]). A "/" would leave the page empty: it is a space, and more spaces in a row are one.
 */
internal fun resultsFor(address: String, words: String): String =
    address.replace(WORDS_AT, WebPlaces.encoded(words.replace('/', ' ').trim().replace(SPACES, " ")))
