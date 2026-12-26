package io.github.sirionero.myglass.apps

/** What the key of a shortcut has where that of an app has its class. No class has a colon in its name. */
private const val MARK = "shortcut:"

/**
 * The key of what an app asked to have on the Home, or of one of its actions carried there: a site, a conversation, a
 * contact. Android calls it a pinned shortcut. On the Home it is wherever an app can be, in a tile, in the dock, in a
 * folder, and so it is written as an app is, with the id its app gave it where an app has its class:
 * "package/shortcut:id#profile". An id can have anything in it: the package ends at the first slash and the profile comes
 * after the last hash, as in the key of an app (see AppEntry.key), and who reads only those two reads them right.
 */
fun pinKey(packageName: String, id: String, profile: Long): String = "$packageName/$MARK$id#$profile"

/** Whether the key of something on the Home is that of a shortcut, and not of an app. */
fun isPin(key: String): Boolean {
    val slash = key.indexOf('/')
    return slash > 0 && key.startsWith(MARK, slash + 1)
}

/** What the icons drawn from a picture of a shortcut are kept under: its key, and the [stamp] of that picture. */
fun pinArt(key: String, stamp: Long): String = "$key|$stamp"

/** A shortcut, as its key says it: whose it is, the id that app gave it, and the number Android has for its profile. */
data class Pin(val packageName: String, val id: String, val profile: Long)

/** What the key of a shortcut says; nothing for the key of an app, or for one that is not whole. */
fun pinOf(key: String): Pin? {
    if (!isPin(key)) return null
    val hash = key.lastIndexOf('#')
    val from = key.indexOf('/') + 1 + MARK.length
    if (hash < from) return null
    return Pin(key.substringBefore('/'), key.substring(from, hash), key.substring(hash + 1).toLongOrNull() ?: return null)
}

/**
 * How long the name under an icon can be, and a name or a message where there is room for more. Android sets no limit to
 * what an app says of a shortcut it asks to have on the Home, and an app can send a book: it would be laid out, kept and
 * looked through at every letter of a search.
 */
private const val LABEL = 60
private const val TELLING = 200

/** No longer than [most] signs, and never with half of one that takes two places, as most emoji do. */
private fun String.atMost(most: Int): String {
    if (length <= most) return this
    return substring(0, if (this[most - 1].isHighSurrogate()) most - 1 else most).trimEnd()
}

/**
 * What an app says of one of its shortcuts, as it is kept and shown: on one line, with a space where it had a new line, a
 * tab or another sign that is no letter of any writing, without the spaces around it, and no longer than [most]. Null
 * when nothing is left of it.
 */
private fun said(text: CharSequence?, most: Int): String? {
    text ?: return null
    val line = StringBuilder(minOf(text.length, most + 1))
    for (sign in text) {
        val one = if (sign.isISOControl() || sign == '\u2028' || sign == '\u2029') ' ' else sign
        // Not the spaces it begins with, however many: they are not what is counted.
        if (line.isEmpty() && one.isWhitespace()) continue
        line.append(one)
        if (line.length > most) break
    }
    return line.toString().atMost(most).trimEnd().ifEmpty { null }
}

/**
 * The name under the icon of a shortcut, of the two that its app gives it. The [short] one is meant for there. But an app
 * may have made it by cutting the [long] one at so many letters, as the address book does with the name of a person, and
 * then it is the long one: the Home cuts a name itself, where it has no more room for it and only there.
 */
fun pinLabel(short: CharSequence?, long: CharSequence?): String? {
    val brief = said(short, LABEL)
    val whole = said(long, TELLING)
    if (brief == null || whole == null) return (brief ?: whole)?.atMost(LABEL)
    val begun = brief.trimEnd('…', '.').trimEnd()
    val cut = begun.isNotEmpty() && begun.length < brief.length && whole.length > begun.length && whole.startsWith(begun)
    return if (cut) whole.atMost(LABEL) else brief
}

/** Its name where there is room for all of it, as in the question about it: the long one, when its app gave it one. */
fun pinName(short: CharSequence?, long: CharSequence?): String? = said(long, TELLING) ?: said(short, TELLING)

/** Why a shortcut that its app has turned off doesn't open, in the words of the app, which may be none. */
fun pinOff(message: CharSequence?): String = said(message, TELLING).orEmpty()

/**
 * Whether a shortcut is drawn another way than before from the picture it has: it is paler while its app has it turned off.
 * What is said of that, [before] and [now], is as [pinOff] gives it, and null while it opens; said in other words, it is
 * drawn as it was.
 */
fun pinTurned(before: String?, now: String?): Boolean = (before == null) != (now == null)

/** The profile a key is in, as it is written there. */
private fun profile(key: String): String = key.substringAfterLast('#', "")

/** The ids of the shortcuts among [keys], by whose they are (see [owner]): only those of the profiles in [asked]. */
private fun ids(keys: Collection<String>, asked: Set<String>): Map<String, Set<String>> = buildMap<String, MutableSet<String>> {
    for (key in keys) pinOf(key)?.takeIf { profile(key) in asked }?.let { getOrPut(owner(key)) { LinkedHashSet() } += it.id }
}

/**
 * What to tell Android of the shortcuts on the Home, when it has said which ones it holds for it. Android doesn't add to
 * what it knows: every time it is told all those of an app that the Home has, and it lets go of the others, for good when
 * they were only there because they were pinned. So an app whose shortcuts are the same on the two sides isn't in the
 * answer; one whose last shortcut has left the Home is, with none.
 *
 * @param held every key on the Home: the apps among them are not looked at
 * @param pinned the keys of the shortcuts that Android holds for this Home
 * @param asked the profiles Android answered for: of the others nothing is known, and nothing is told
 * @param spared those that are not on the Home and are not to be let go (see [sparedPins] and [takenPins]): told with the
 * others for as long as Android holds them, and never asked for where it doesn't
 * @return for each app that has something to be told, as [owner] writes it, all the ids of its shortcuts on the Home
 */
fun toPin(held: Collection<String>, pinned: Collection<String>, asked: Set<String>, spared: Collection<String> = emptyList()): Map<String, List<String>> {
    val there = pinned.toSet()
    val mine = ids(held + spared.filter { it in there }, asked)
    val theirs = ids(pinned, asked)
    return (mine.keys + theirs.keys).filter { mine[it].orEmpty() != theirs[it].orEmpty() }.associateWith { mine[it].orEmpty().toList() }
}

/**
 * The shortcuts that are kept though the Home doesn't hold them, and that Android is not told to let go of. Nobody takes
 * one away from the Home while myGlass is not running. One that was [kept] when it last ran, and is not [held] when it
 * starts, went with a file of the settings that could not be read, or not all of it: with a new Home in place of the one
 * that was, every site on the old one would be gone from Android for good, where it is only for as long as it is pinned,
 * and no copy could bring it back. So the [first] time since myGlass started all of those are spared. After that, what
 * leaves the Home was taken away, and only those that were spared before still are. One is spared until it is on the
 * Home again, as when a copy that names it is put back, or until Android has it no more (see [lostPins]).
 *
 * @param kept those that are kept, and whether each was spared already
 * @param taken those that a hand has taken away, if it can still put them back ([takenPins]) or could when myGlass ended:
 * that one didn't go by itself, and spared it would be with Android for good, and seen by nobody
 */
fun sparedPins(kept: Map<String, Boolean>, held: Collection<String>, first: Boolean, taken: Collection<String> = emptyList()): Set<String> {
    val there = held.toSet() + taken
    return kept.filterTo(LinkedHashMap()) { (key, spared) -> isPin(key) && key !in there && (first || spared) }.keys
}

/**
 * The shortcuts that a hand has taken away from the Home, which doesn't hold them now ([held]), and can put back: they are
 * on one of the Homes of before ([before]: see [io.github.sirionero.myglass.home.Steps]). Until they are not Android goes on
 * holding them, as those that are spared: once it lets go of a site, nobody can give it back.
 */
fun takenPins(before: Collection<String>, held: Collection<String>): Set<String> {
    val there = held.toSet()
    return before.filterTo(LinkedHashSet()) { isPin(it) && it !in there }
}

/**
 * The shortcuts on the Home that Android doesn't hold, once it has been told of them: their app has taken them away, or
 * is gone itself, or they came in a copy from another phone, where they were made. Those of a profile that is closed
 * stay: Android says nothing of them until it is open again.
 */
fun lostPins(held: Collection<String>, pinned: Collection<String>, asked: Set<String>): Set<String> {
    val there = pinned.toSet()
    return held.filterTo(LinkedHashSet()) { isPin(it) && it !in there && profile(it) in asked }
}

/** How an app gave the picture of a shortcut: [Itself], or only its [Address]; [Unsaid] when Android does not tell. */
enum class PictureBy { Itself, Address, Unsaid }

/**
 * How the picture of a shortcut was given, by what the shortcut [says] of itself: only there does Android tell. One that
 * Android has, or that is in the package of its app, may be asked for. One that is only an address may not: Android would
 * open it from here, whole, however large it is, and ask that app for it, which would know that somebody sees it. Of
 * one that an app is asking to have on the Home nothing is told, nor of one that has no picture.
 */
fun pictureBy(says: String): PictureBy {
    val signs = says.substringAfter(" [", "").substringBefore(']')
    return when {
        "Ic-u" in signs -> PictureBy.Address
        "Ic-f" in signs || "Ic-r" in signs -> PictureBy.Itself
        else -> PictureBy.Unsaid
    }
}
