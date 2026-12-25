package io.github.sirionero.myglass.search

/** The category that Android gives to the conversations of an app, for who publishes them by hand. */
private const val CONVERSATION = "android.shortcut.conversation"

/**
 * What a Home is told of a shortcut that an [app] has published: [it] is what opens it. [locus] is the place in the app
 * that it leads to, if the app says which; [cached] says that Android keeps it for a notification, also after the app has
 * taken it back: then it is not [published] any more. The [rank] is the order that the app gives them, from zero, which is
 * also that of all those it has taken back.
 */
class Shortcut<out T>(
    val it: T,
    val app: String,
    short: CharSequence?,
    long: CharSequence?,
    val locus: String?,
    val cached: Boolean,
    val published: Boolean,
    val categories: Set<String>?,
    val changed: Long,
    val rank: Int,
) {
    val short: String? = told(short)
    val long: String? = told(long)

    /** Of who writes, the whole name: the short one may be only the first, that many have. */
    val whole: String? get() = long ?: short

    /** Whether it is a conversation, and not something that the app does. */
    val isChat: Boolean get() = locus != null || cached || categories.orEmpty().any { it == CONVERSATION }
}

/** The shortcuts of the apps by what they are: every conversation once, and what the apps offer to do. */
class Sorted<out T>(val chats: List<Shortcut<T>>, val actions: List<Shortcut<T>>)

/**
 * Tells the conversations from the rest. They are in the order that their apps give them, and then the last ones that
 * changed are first: only then, as of many that an app publishes together the last is made a moment after the others.
 *
 * One that Android only keeps is there as long as its app still publishes another, or anything that has a category, as Telegram
 * does: it takes back each conversation that has a message, and leaves those for where one shares. When all that an app still
 * says of itself is what it does, or nothing, nobody's name is to be seen: it is behind its own passcode, or it is one that
 * was locked on the phone, of which Android 17 gives only what it keeps.
 *
 * An app may publish the same one more than once, as for a notification and for the panel where one shares. It is the same
 * when it leads to the same place, or when it says no place and has the whole name of one that does; and so is what does
 * not even look like a conversation, but has the name of one. Two that lead to different places are two, whatever they are
 * called.
 */
fun <T> List<Shortcut<T>>.sorted(): Sorted<T> {
    val all = filter { it.whole != null }
    val open = filter { it.published && (it.isChat || !it.categories.isNullOrEmpty()) }.mapTo(HashSet()) { it.app }
    val chats = all.filter { it.isChat && (it.published || it.app in open) }.sortedWith(compareBy<Shortcut<T>> { it.rank }.thenByDescending { it.changed })
    val places = HashSet<Pair<String, String>>()
    val named = chats.filter { it.locus != null }.mapTo(HashSet()) { it.app to it.whole }
    val once = chats.filter { if (it.locus != null) places.add(it.app to it.locus) else (it.app to it.whole) !in named }
    val names = chats.mapTo(HashSet()) { it.app to it.whole }
    return Sorted(once, all.filter { !it.isChat && (it.app to it.whole) !in names })
}

/**
 * Whether the picture of a shortcut may be asked for, by what the shortcut [says] of itself: only there does Android tell how its app
 * gave it. A picture that Android has, or that is in the package of the app, may be. One that is only an address, "Ic-u", may not:
 * Android would open it from here, whole, however large it is, and ask that app for it, which would know that its row is
 * on the screen while somebody types.
 */
fun ownPicture(says: String): Boolean {
    val signs = says.substringAfter(" [", "").substringBefore(']')
    return "Ic-u" !in says && ("Ic-f" in signs || "Ic-r" in signs)
}
