package io.github.sirionero.myglass.search

/*
 * The music apps that open a page of their own results for some words, from outside, at an address of theirs: one of these is a
 * touch away from what is typed even when it lets nobody look in it, as Spotify. Data: an app more is a line here. Pure, with
 * tests (PlayerPagesTest). It counts only where Android says that the app opens the address (MusicApps), and then the app is
 * never asked anything: a touch on its name opens it there.
 */

/** Where the words go in an address of [RESULTS_AT]. */
internal const val WORDS_AT = "%s"

/**
 * The pages of results that these music apps open, by their packages: the first address that Android says the app opens is the
 * one. Of Spotify its "content linking": its own address, then that of its pages on the web, which it opens too.
 */
internal val RESULTS_AT: Map<String, List<String>> = mapOf(
    "com.spotify.music" to listOf("spotify:search:%s", "https://open.spotify.com/search/%s"),
)

/** The page of results that Android says an app opens: at [address], one of [RESULTS_AT], with its [activity]. */
internal data class OwnResults(val address: String, val activity: String)

private val SPACES = Regex("""\s+""")

/**
 * The page at [address], one of [RESULTS_AT], with the results of [words]: as they go in an address, every sign escaped but letters
 * and figures ([WebPlaces.encoded]). A "/" would leave the page empty: it is a space, and more spaces in a row are one.
 */
internal fun resultsFor(address: String, words: String): String =
    address.replace(WORDS_AT, WebPlaces.encoded(words.replace('/', ' ').trim().replace(SPACES, " ")))
