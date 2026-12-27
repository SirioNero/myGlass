package io.github.sirionero.myglass.notices

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Of one notification, all that the dots on the icons count: whose it is, as the icon of an app says it too ([owner],
 * "package#profile"), the [print][Prints] of the shortcut it says it is of, if any, how many it says it is ([number], see
 * [numberOf]), and whether its app, its channel and Android let it have a dot ([badge]): Android may say otherwise later. Nothing
 * of what it says, and not its key.
 */
internal class Counted(val owner: String, val shortcut: Long?, val number: Int, val badge: Boolean)

/**
 * Whether a notification counts for a dot at all. As in Android's own Home, not the one that stands for a group, which says again
 * what is in the others, nor one with neither a title nor a text. And never one that goes on, a download, a song, a call: a dot
 * that stays there for hours says nothing, and the Home would hear of every step of a download. That is stricter than Android's
 * own Home, which leaves out only those of the old channel of an app that has none. Whether its channel wants a dot is not
 * here: Android may change that while it is there ([Counted.badge]).
 */
internal fun mayCount(summary: Boolean, ongoing: Boolean, title: CharSequence?, text: CharSequence?): Boolean =
    !summary && !ongoing && !(title.isNullOrEmpty() && text.isNullOrEmpty())

/** How many a notification is: as many as it says, at least one, and never more than a dot counts. */
internal fun numberOf(said: Int): Int = said.coerceIn(1, MOST)

/** No dot counts more than this, as in Android's own Home. */
internal const val MOST = 999

/**
 * A print of a text, the key of a notification or the id of a shortcut, that can't be turned back into it: SHA-256 with a [salt]
 * that is new at each start, of which eight bytes are kept. Who has one can tell that the same text has come again in that
 * process, and nothing else: a key can't be tried against it in another one. Eight bytes are enough for the few hundred
 * notifications that are there at a time.
 */
internal class Prints(private val salt: ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }) {
    fun of(text: String): Long {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val all = digest.digest(text.encodeToByteArray())
        var print = 0L
        for (i in 0 until 8) print = print shl 8 or (all[i].toLong() and 0xFF)
        return print
    }
}

/**
 * The notifications that are there, for the dots: each by its print, and how many there are by app and by shortcut, of those
 * that may have a dot. Only these counts and those prints: what a notification says, and its key, are never here.
 */
internal class Tally {
    private val all = HashMap<Long, Counted>()
    private val owners = HashMap<String, Int>()
    private val shortcuts = HashMap<Shortcut, Int>()

    private data class Shortcut(val owner: String, val print: Long)

    /** One that has come, or has changed, by its [print]; or has gone, with null. */
    fun put(print: Long, one: Counted?) {
        all.remove(print)?.let { take(it, -1) }
        if (one == null) return
        all[print] = one
        take(one, 1)
    }

    /** All that there are, for whatever was here before. */
    fun replace(with: Map<Long, Counted>) {
        clear()
        for ((print, one) in with) put(print, one)
    }

    /** What Android says now of whether these may have a dot, by their prints. Those that it does not name stay as they were. */
    fun badges(now: Map<Long, Boolean>) {
        for ((print, badge) in now) {
            val one = all[print] ?: continue
            if (one.badge != badge) put(print, Counted(one.owner, one.shortcut, one.number, badge))
        }
    }

    fun clear() {
        all.clear()
        owners.clear()
        shortcuts.clear()
    }

    /** How many notifications the dot of an app counts, in its profile: all of its own that may have one, up to [MOST]. */
    fun of(owner: String): Int = minOf(owners[owner] ?: 0, MOST)

    /** The same for a shortcut on the Home: only those of its app that say that they are of it. */
    fun of(owner: String, shortcut: Long): Int = minOf(shortcuts[Shortcut(owner, shortcut)] ?: 0, MOST)

    val size: Int get() = all.size

    private fun take(one: Counted, sign: Int) {
        if (!one.badge) return
        owners.merge(one.owner, sign * one.number, Int::plus)?.let { if (it == 0) owners.remove(one.owner) }
        val shortcut = one.shortcut ?: return
        val of = Shortcut(one.owner, shortcut)
        shortcuts.merge(of, sign * one.number, Int::plus)?.let { if (it == 0) shortcuts.remove(of) }
    }
}
