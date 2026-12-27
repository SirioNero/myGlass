package io.github.sirionero.myglass.apps

import io.github.sirionero.myglass.search.AppKind
import io.github.sirionero.myglass.search.wordsOf

/**
 * The collections that the list of the apps is in, for who wants it so ([io.github.sirionero.myglass.Settings.collections]),
 * in the order of the table that gives them. An app is in one of them from [Talk] to [Other]: the first of the table that it
 * is of, but [Games] before all. It can be in [MostUsed] and [New] too.
 */
enum class Gathering {
    /** The four apps opened more: they are all of it, and it doesn't open. Without any opened, there is none. */
    MostUsed,

    /** Installed in the last [NEW_DAYS] days by who has the phone, the newest first: not those that came with it. */
    New,
    Talk,
    Social,
    Pictures,
    Music,
    Maps,
    Reading,
    Work,
    Security,
    Health,
    Games,
    Tools,

    /** All the rest: always the last. */
    Other,
}

/** How many days an app is new. */
const val NEW_DAYS = 30

/** How many apps "Most used" has: one for each place of its glass. */
const val MOST_USED = 4

/**
 * What an [app] is, for the collections: what Android says that it answers to and is ([kinds]), its categories on F-Droid,
 * if it is there, by their names in English ([categories], in any way of writing them), whether it is the app of Android's
 * [settings], when who has the phone [installed] it (null for one that came with the phone), and how much it is [opened]
 * now, as opened.json says it.
 */
class GatheringApp<T>(
    val app: T,
    val kinds: Set<AppKind>,
    val categories: Collection<String>,
    val settings: Boolean,
    val installed: Long?,
    val opened: Double,
)

/** A collection with its [apps], in the order they have in it: the first three are the large ones. */
class Gathered<T>(val gathering: Gathering, val apps: List<T>)

/** What each collection from [Gathering.Talk] to [Gathering.Tools] takes: by what Android says of an app, and by F-Droid. */
private class Takes(val kinds: Set<AppKind>, categories: List<String>) {
    val categories: Set<String> = categories.mapTo(HashSet(), ::wordsOf)
}

/**
 * By the table of the design. Where F-Droid has no place in the table for one of its categories, that is in "Other", or in
 * the collection that it is most like: tools that come with a system are among the tools.
 */
private val TAKES: Map<Gathering, Takes> = mapOf(
    Gathering.Talk to Takes(
        setOf(AppKind.Phone, AppKind.Messages, AppKind.Contacts, AppKind.Mail),
        listOf("Messaging", "Phone & SMS", "Voice & Video Chat", "Email", "Contact"),
    ),
    Gathering.Social to Takes(setOf(AppKind.Social), listOf("Social Network", "Forum")),
    Gathering.Pictures to Takes(
        setOf(AppKind.Camera, AppKind.Image, AppKind.Video),
        listOf("Camera", "Gallery", "Graphics", "Draw", "Online Media Player"),
    ),
    Gathering.Music to Takes(
        setOf(AppKind.Audio),
        listOf("Podcast", "Radio", "Audiobook", "Local Media Player", "Lyrics", "Ambient Sound", "Music Practice Tool"),
    ),
    Gathering.Maps to Takes(setOf(AppKind.Maps), listOf("Navigation", "Public Transport", "Location Tracker & Sharer")),
    Gathering.Reading to Takes(
        setOf(AppKind.News),
        listOf("News", "Reading", "Ebook Reader", "Bookmark", "Translation & Dictionary", "Science & Education"),
    ),
    Gathering.Work to Takes(
        setOf(AppKind.Productivity, AppKind.Calendar),
        listOf(
            "Note", "Task", "Calendar & Agenda", "Text Editor", "Writing", "Schedule", "Time Tracker", "Finance Manager", "Wallet",
            "Shopping List", "Cloud Storage & File Sync", "Pass Wallet", "Inventory", "Market & Price",
        ),
    ),
    Gathering.Security to Takes(
        emptySet(),
        listOf("Password & 2FA", "Security", "VPN & Proxy", "Firewall", "DNS & Hosts", "File Encryption & Vault", "Text Encryption", "Emergency Action"),
    ),
    Gathering.Health to Takes(
        emptySet(),
        listOf(
            "Sports & Health", "Workout", "Health Manager", "Habit Tracker", "Diet", "Medication", "Meditation", "Mental Health",
            "Digital Wellbeing", "Recipe Manager",
        ),
    ),
    Gathering.Games to Takes(
        setOf(AppKind.Game),
        listOf(
            "Action Game", "Board Game", "Card Game", "Casual Game", "Educational Game", "Party Game", "Platformer Game", "Puzzle Game",
            "Role-playing Game", "Shooter Game", "Sport Game", "Strategy Game", "Word Game", "Visual Novel", "Emulator", "Game Helper", "Dice",
        ),
    ),
    Gathering.Tools to Takes(
        setOf(AppKind.Clock, AppKind.Calculator, AppKind.Files, AppKind.Store, AppKind.Weather, AppKind.Accessibility, AppKind.Browser),
        listOf(
            "Launcher", "Keyboard & IME", "Theming", "App Manager", "Battery", "File Manager", "Timer", "Alarm Clock", "Clock", "Stopwatch",
            "Calculator", "Unit Convertor", "Flashlight", "Weather", "Browser", "App Store & Updater", "System", "Icon Pack", "Wallpaper",
            "Volume", "Notification", "Clipboard", "Connectivity", "Network Analyzer", "File Transfer", "Download", "Recorder", "OCR",
            "Speech Recognizer", "Text to Speech", "Remote Access", "Remote Controller", "Cast", "Push", "Development", "Code & Forge",
        ),
    ),
)

/** The collections between "New" and "Other", in the order of the table: an app is in the first that takes it, games before all. */
private val TABLE = listOf(Gathering.Games) + Gathering.entries.filter { it in TAKES && it != Gathering.Games }

/** Which of the collections from [Gathering.Talk] to [Gathering.Other] this app is in. */
fun GatheringApp<*>.gathering(): Gathering {
    val words = categories.mapTo(HashSet(), ::wordsOf)
    return TABLE.firstOrNull { gathering ->
        val takes = TAKES.getValue(gathering)
        settings && gathering == Gathering.Tools || kinds.any { it in takes.kinds } || words.any { it in takes.categories }
    } ?: Gathering.Other
}

/**
 * The collections of these [apps], which come in the order of the list, [now]. First "Most used" and "New", then the others by
 * how much their apps are opened, all together, in the order of the table where that is the same, and "Other" at the end.
 * In each, the apps opened more come first, and the others as the list has them. A collection without apps is not there, and
 * one of a kind with one app alone is in "Other": a glass with one icon and three empty places says nothing that its name
 * doesn't. Not "Most used" and "New", whose apps are in the others too.
 */
fun <T> gather(apps: List<GatheringApp<T>>, now: Long): List<Gathered<T>> {
    // Sorted, those that are opened as much stay as the list has them, by their names.
    val byUse = apps.sortedByDescending { it.opened }
    val most = byUse.filter { it.opened > 0 }.take(MOST_USED)
    val fresh = apps.filter { it.installed != null && it.installed <= now && now - it.installed < NEW_DAYS * DAY }.sortedByDescending { it.installed }
    val kind = byUse.associateWith { it.gathering() }
    val alone = kind.values.groupingBy { it }.eachCount().filterValues { it == 1 }.keys
    val rest = byUse.groupBy { app -> kind.getValue(app).takeIf { it !in alone } ?: Gathering.Other }
    val kinds = rest.keys.filter { it != Gathering.Other }
        .sortedWith(compareByDescending<Gathering> { kind -> rest.getValue(kind).sumOf { it.opened } }.thenBy { it.ordinal })
    return buildList {
        if (most.isNotEmpty()) add(Gathered(Gathering.MostUsed, most.map { it.app }))
        if (fresh.isNotEmpty()) add(Gathered(Gathering.New, fresh.map { it.app }))
        for (kind in kinds) add(Gathered(kind, rest.getValue(kind).map { it.app }))
        rest[Gathering.Other]?.let { add(Gathered(Gathering.Other, it.map { one -> one.app })) }
    }
}

private const val DAY = 24 * 3600 * 1000L

/** Where the apps whose names begin with no letter from A to Z are, at the end of the list from A to Z. */
const val NO_LETTER = '#'

/** What stands for the letters that the index has no room for, one every two. */
const val SKIPPED = '•'

/** The letter that an app called so is under: the first of its [name], without its accent. */
fun letterOf(name: String): Char {
    val first = wordsOf(name).trimStart().firstOrNull()?.uppercaseChar() ?: return NO_LETTER
    return if (first in 'A'..'Z') first else NO_LETTER
}

/** These [apps], in the order they come, under their letters: from A to Z, and those of none at the end. */
fun <T> lettered(apps: List<T>, name: (T) -> String): List<Pair<Char, List<T>>> {
    val under = apps.groupBy { letterOf(name(it)) }
    return under.keys.sortedWith(compareBy<Char> { it == NO_LETTER }.thenBy { it }).map { it to under.getValue(it) }
}

/** The letters of the index, where they are [all] there or one every two, which is when they don't fit: the others are [SKIPPED]. */
fun indexShown(letters: List<Char>, all: Boolean): List<Char> = if (all) letters else letters.mapIndexed { at, letter -> if (at % 2 == 0) letter else SKIPPED }
