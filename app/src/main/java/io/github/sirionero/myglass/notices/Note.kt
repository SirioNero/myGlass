package io.github.sirionero.myglass.notices

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * All that is kept of a notification: nothing of what it says, no picture, and never the notification itself. Not which
 * conversation it is of either, which for some apps says who writes: that is asked again when somebody looks, see [Written].
 *
 * @param key what Android calls it. Its app chooses a part of it, the tag, which may say who writes: so it is here only as long
 *   as the search may look in the notifications, and goes when that is turned off or Android stops bringing them
 * @param owner whose it is, as the icon of an app says it too: "package#profile"
 * @param time when it came
 * @param message whether somebody wrote to the person, see [isMessage]
 */
class Note(val key: String, val owner: String, val time: Long, val message: Boolean)

/** What an app says of a notification in which somebody writes: by its category, or by how it is laid out. */
private const val MESSAGE = "msg"
private const val MESSAGES = "android.app.Notification\$MessagingStyle"

/**
 * Whether in a notification somebody wrote to the person: Android says that it is a [conversation], or the app that it is a
 * message, by its [category] or its [style]. Not the [summary] of a group, which only stands for the others and says again
 * what is in them.
 */
internal fun isMessage(conversation: Boolean, category: String?, style: String?, summary: Boolean): Boolean =
    !summary && (conversation || category == MESSAGE || style == MESSAGES)

/** No more than so many are known. */
internal const val KNOWN = 200

/** The notifications that are there now, as many as [most]: when there are more, the newest. */
internal class Notes(private val most: Int = KNOWN) {
    private val all = HashMap<String, Note>()

    /** Another number each time that something of this changes. */
    @get:Synchronized
    var version: Int = 0
        private set

    /** One that has come, or that has changed. */
    @Synchronized
    fun put(note: Note) {
        all[note.key] = note
        if (all.size > most) all.remove(all.values.minBy { it.time }.key)
        version++
    }

    @Synchronized
    fun remove(key: String) {
        if (all.remove(key) != null) version++
    }

    /** All of those that are there, for whatever was here before. */
    @Synchronized
    fun replace(with: List<Note>) {
        all.clear()
        with.sortedByDescending { it.time }.take(most).associateByTo(all) { it.key }
        version++
    }

    @Synchronized
    fun clear() = replace(emptyList())

    /** Those in which somebody wrote, the newest first, no more than [most]. */
    @Synchronized
    fun messages(most: Int): List<Note> = all.values.filter { it.message }.sortedByDescending { it.time }.take(most)

    @get:Synchronized
    val size: Int get() = all.size
}

/**
 * What [read] makes of each of these, without those of which it makes nothing. What another app has made may be made badly, by
 * mistake or to do harm: whatever happens while one is read, it is only that one that does not count. [failed] is told the kind
 * of the error and no more, as its words may have somebody's in them.
 */
internal fun <T, R : Any> Iterable<T>.readEach(failed: (kind: String) -> Unit, read: (T) -> R?): List<R> = mapNotNull { one ->
    try {
        read(one)
    } catch (e: Throwable) {
        failed(e.javaClass.simpleName)
        null
    }
}

/**
 * What the notifications are wanted for: the messages in them for the search, how many there are of each app for the dots on the
 * icons. With nobody who wants them Android is told to bring none.
 */
enum class Use { Search, Dots }

/**
 * What stays of the notifications, and until when: as long as somebody wants them, and a listener, an [L], brings them. Android
 * says who that is on one thread and they are read on another. So whatever is told of them says from whom it comes: what was on
 * its way when they were turned off, or is of a listener that is not the one of now, is not kept.
 *
 * Each keeps what it wants, and only while it does: the search the [Note]s, with their keys, the dots a [Tally], where the key of
 * each is only a print of it ([prints]).
 */
internal class Kept<L : Any>(private val prints: Prints = Prints()) {
    private val notes = Notes()
    private val tally = Tally()
    private val read = MutableStateFlow(false)
    private val counts = MutableStateFlow(0)
    private var counted = false
    private var uses: Set<Use> = emptySet()

    /** Those that have said whether they want them. */
    private var said: Set<Use> = emptySet()

    /** Who brings them now. */
    @get:Synchronized
    var from: L? = null
        private set

    /** Whether somebody wants them; null until that is known, which is when one does, or all have said that they don't. */
    @get:Synchronized
    val wanted: Boolean?
        get() = when {
            uses.isNotEmpty() -> true
            said.containsAll(Use.entries) -> false
            else -> null
        }

    /** Whether they are wanted for that. */
    @Synchronized
    fun wants(use: Use): Boolean = use in uses

    /** Whether all that is wanted of them has been read since who brings them began: then each that comes is enough. */
    @get:Synchronized
    val whole: Boolean get() = (Use.Search !in uses || read.value) && (Use.Dots !in uses || counted)

    /** Whether those that were there already have been read for the search, and since then each that came. */
    val here: StateFlow<Boolean> get() = read

    /** Another number each time that something of them changes. */
    val version: Int get() = notes.version

    /** Another number each time that what the dots count may have changed. */
    val counting: StateFlow<Int> get() = counts

    fun messages(most: Int): List<Note> = notes.messages(most)

    /** The same, or null as long as they are not [here]: some may have come already, but they are not all that there are. */
    @Synchronized
    fun messagesHere(most: Int): List<Note>? = if (read.value) messages(most) else null

    /** The print of the id of a shortcut, as the dots keep it. */
    fun print(text: String): Long = prints.of(text)

    /** How many notifications the dot of an app counts, by its owner ("package#profile"). */
    @Synchronized
    fun dots(owner: String): Int = tally.of(owner)

    /** How many the dot of the shortcut of that app with this [id] counts. */
    @Synchronized
    fun dots(owner: String, id: String): Int = tally.of(owner, prints.of(id))

    /** Says whether they are wanted for something from now on. True if that is new. */
    @Synchronized
    fun want(use: Use, yes: Boolean): Boolean {
        val before = uses
        val knew = said
        said = said + use
        uses = if (yes) uses + use else uses - use
        if (Use.Search !in uses) forget()
        if (Use.Dots !in uses) uncount()
        return uses != before || said != knew
    }

    /** From now on [by] brings them. It has not said yet which ones there are. */
    @Synchronized
    fun begin(by: L) {
        from = by
        clear()
    }

    /** It does not any more. False if it was another one that did. */
    @Synchronized
    fun end(by: L): Boolean {
        if (from !== by) return false
        from = null
        clear()
        return true
    }

    /** These are all that there are: what the search keeps of them, and what the dots count, by their keys. */
    @Synchronized
    fun all(by: L, now: List<Note>, count: List<Pair<String, Counted>> = emptyList()) = kept(by) {
        if (Use.Search in uses) {
            notes.replace(now)
            read.value = true
        }
        if (Use.Dots in uses) {
            tally.replace(count.associate { (key, one) -> prints.of(key) to one })
            counted = true
            counts.value++
        }
    }

    /** One has come, or has changed: what is known of it now, for each, or null if nothing can be. */
    @Synchronized
    fun put(by: L, key: String, now: Note?, count: Counted? = null) = kept(by) {
        if (Use.Search in uses) if (now != null) notes.put(now) else notes.remove(key)
        if (Use.Dots in uses) {
            tally.put(prints.of(key), count)
            counts.value++
        }
    }

    /** What Android says now, of these by their keys, of whether they may have a dot: what it lets them have changes with its settings. */
    @Synchronized
    fun badges(by: L, now: List<Pair<String, Boolean>>) = kept(by) {
        if (Use.Dots !in uses) return@kept
        tally.badges(now.associate { (key, badge) -> prints.of(key) to badge })
        counts.value++
    }

    private fun kept(by: L, keep: () -> Unit) {
        if (from === by && wanted == true) keep()
    }

    private fun clear() {
        forget()
        uncount()
    }

    private fun forget() {
        notes.clear()
        read.value = false
    }

    private fun uncount() {
        if (!counted && tally.size == 0) return
        tally.clear()
        counted = false
        counts.value++
    }
}

/**
 * What Android wants to be told before a notification of another app may open its screen, when who sends it is on the screen: it
 * has changed with the versions. From Android 16 that it may as long as we are in sight. In 14 and 15 only that it may: 14 falls
 * over a number that it doesn't know. Before that there was nothing to say, and no way to say it: null.
 */
internal fun startMode(version: Int): Int? = when {
    version >= 36 -> 4 // ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE
    version >= 34 -> 1 // ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
    else -> null
}
