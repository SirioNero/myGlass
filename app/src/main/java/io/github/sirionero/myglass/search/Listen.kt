package io.github.sirionero.myglass.search

/*
 * The rows that look for the words inside the music and video apps that are on, under «To listen to» and «To watch»: how each
 * works, where they go among the rest, and what is under them. Pure, with tests (SearchListenTest); the rows are in PlayerBlock,
 * and the apps whose results open from outside in PlayerPages.
 */

/** What an app of the phone plays: songs, or films and videos ([VIDEOS]). Its row is in the group of that, and on the page under its name. */
internal enum class Medium { Music, Video }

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
 * since myGlass started ([refused]); then, or without one, it opens on its own results or its own search, where Android says it
 * [opens] there with the words; and if it does neither, it can't be searched.
 */
internal fun manner(browses: Boolean, refused: Boolean, opens: Boolean): Manner = when {
    browses && !refused -> Manner.Answers
    opens -> Manner.Opens
    else -> Manner.Refuses
}

/**
 * How the row of this app works, with those that [refused] since myGlass started. One that a service of myCar answers for is asked
 * through its door, where the service answers; else it opens on the page of results that the door says at once.
 */
internal fun PlayerApp.manner(refused: Set<String>): Manner =
    car?.let { if (it.answers) Manner.Answers else Manner.Opens } ?: manner(browses, app in refused, opens || searches != null)

/** How many of the songs that an app found are under its row before somebody asks for the others. */
internal const val FEW_SONGS = 3

/** The songs under the row of an app: the first [FEW_SONGS], or [all] of them. */
internal fun shownSongs(songs: List<Track>, all: Boolean): List<Track> = if (all) songs else songs.take(FEW_SONGS)

/**
 * What is under the row of [app], each by a key of its own, for Arrivals: the songs that are shown, the word that shows the others,
 * where there are others, and last the row of all the results, for a service of myCar ([results]). As they come, all that is under
 * them goes down.
 */
internal fun underRow(app: String, songs: List<Track>, all: Boolean, results: Boolean = false): List<Any> =
    shownSongs(songs, all).map { "song $app ${it.id}" } + listOfNotNull("songs $app".takeIf { !all && songs.size > FEW_SONGS }, "results $app".takeIf { results })

/** What [app] found for the words of these answers, under its row: only while it is one that answers. */
internal fun List<Reply>.songsOf(app: PlayerApp, refused: Set<String>): List<Track> =
    if (app.manner(refused) != Manner.Answers) emptyList() else (heardOf(app) as? Heard.Songs)?.songs.orEmpty()

/** What the row of [app] has heard, for the words of these answers; null before a touch. */
internal fun List<Reply>.heardOf(app: PlayerApp): Heard? = firstOrNull { it.app == app.key }?.heard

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

/**
 * These answers with the row that writes the words where notes go (Group.Jot) right under what the phone found, after its files
 * and over the rows that look inside the music and video apps, the apps to download, the web and the stores, where the words are
 * a note more than a title: three of them or more ([threeWords]), or a new event that they write, whose card is there (Group.Plan).
 * With two words that don't write an event, «bohemian rhapsody», it stays where the order of the groups has it, under the web: there the music
 * comes first. Only where it is drawn, among what came in time: what came late stays under all of it, and the order of the groups,
 * what Go opens ([forGo]) and how many apps to download are there (few) stay as they are.
 *
 * Made of the words alone, it is the one of the rows that are always there ([last], as Search.last makes them for the words of now), and
 * it is there from the first frame, as the rows inside the music apps are: where the words come all at once, a recent search touched, a
 * paste or the voice, what the slow sources found was for none, and if it waited for them it would come 150 to 500 ms after the music
 * apps, and push them down a row.
 */
internal fun <T> Answers<T>.withJot(typed: String, last: List<Section<T>>): Answers<T> {
    val jot = last.firstOrNull { it.group == Group.Jot } ?: first.firstOrNull { it.group == Group.Jot } ?: return this
    if (!threeWords(typed) && all.none { it.group == Group.Plan }) return this
    val placed = first.filterTo(ArrayList()) { it.group != Group.Jot }
    val at = placed.indexOfFirst { it.group > Group.Files }
    placed.add(if (at < 0) placed.size else at, jot)
    return Answers(placed, late)
}

/**
 * Where "Go" looks for the best of these answers ([Answers.waited]): not among the rows that look inside the music and video apps,
 * nor at the row of a note. Made of the words alone, they are there for any words that may be a title, as the web is, and Go never
 * opens them: it skips them, and opens what is under them, the web or an app to download, as it did under «Search … in:». So where
 * the row of a note is over the web ([withJot]) Go opens the web, which is marked, as when that row was under it.
 */
internal val <T> Answers<T>.forGo: List<Section<T>> get() = waited.filter { it.group !in INSIDE && it.group != Group.Jot }
