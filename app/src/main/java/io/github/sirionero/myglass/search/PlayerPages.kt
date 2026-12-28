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

/**
 * Where the songs and the pages of results of each service of myCar may open, by the id of the service, as the pact of myCar and the
 * search writes it: the hosts of its addresses, and nothing else. One with "*" for its last part is any country of that service, one
 * or two short parts ("music.amazon.it", "music.amazon.co.uk"). A film site of myCar ("cinema:raiplay.it") opens at its own host,
 * with or without "www." ([carHosts]). Data: a service more is a line here.
 */
internal val CAR_HOSTS: Map<String, List<String>> = mapOf(
    "spotify" to listOf("open.spotify.com"),
    "youtube-music" to listOf("music.youtube.com"),
    "apple-music" to listOf("music.apple.com"),
    "amazon-music" to listOf("music.amazon.*"),
    "deezer" to listOf("www.deezer.com"),
    "tidal" to listOf("listen.tidal.com", "tidal.com"),
    "soundcloud" to listOf("soundcloud.com"),
    "qobuz" to listOf("play.qobuz.com", "open.qobuz.com"),
)

/** What the id of a film site of myCar begins with: its host follows. */
internal const val CINEMA = "cinema:"

/** The hosts where what [service] gives may open: those of [CAR_HOSTS], or of a film site its own; none for one nobody knows. */
internal fun carHosts(service: String): List<String> {
    CAR_HOSTS[service]?.let { return it }
    val host = service.removePrefix(CINEMA).takeIf { service.startsWith(CINEMA) && HOST.matches(it) && '.' in it } ?: return emptyList()
    return listOf(host, "www.$host")
}

private val HOST = Regex("""[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+""")

/** An address that may be opened: https, a host of letters, figures, dots and dashes, then a path of what can be written, or nothing. */
private val LINK = Regex("""https://([A-Za-z0-9.-]{1,253})(/[\x21-\x7E&&[^\\]]*)?""")

/** The country of a service that has many, at the end of its host: one or two short parts. */
private val COUNTRY = Regex("""[a-z]{2,3}(\.[a-z]{2})?""")

/** No address of a song is longer than this. */
private const val LINK_LONGEST = 1_000

/**
 * The address that a song or a page of results of [service] opens, if it is one that may be opened: https, at one of the hosts of
 * that service ([carHosts]), and with nothing that could make it another (a user, a port, a space, a backslash). Any other address is
 * as none.
 */
internal fun carLink(address: String?, service: String): String? {
    if (address == null || address.length > LINK_LONGEST) return null
    val host = LINK.matchEntire(address)?.groupValues?.get(1)?.lowercase() ?: return null
    val fits = carHosts(service).any { known ->
        if (known.endsWith(".*")) host.startsWith(known.dropLast(1)) && COUNTRY.matches(host.removePrefix(known.dropLast(1))) else host == known
    }
    return address.takeIf { fits }
}
