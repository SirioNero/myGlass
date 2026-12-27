package io.github.sirionero.myglass.notices

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.service.notification.NotificationListenerService
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.os.BundleCompat
import io.github.sirionero.myglass.apps.Dots
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Memory
import io.github.sirionero.myglass.search.Shelf
import io.github.sirionero.myglass.search.search
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The notifications that are there, for who has allowed it: one for the whole app. All that stays here of each is a [Note], which
 * has nothing of what it says, for the search; and for the dots on the icons what they count of it ([Counted]), with only a print
 * of its key. What is written in the messages is read again from Android, by their keys, when somebody looks for something in it,
 * and is here no longer than that.
 *
 * Whatever comes from another app is read away from the main thread and with a guard around each, see [readEach]: nothing in it can
 * take the Home down with it.
 */
class Notices private constructor(private val context: Context) : Memory {
    /** Which of the services of myGlass brings them, for Android's page. */
    val listener = ComponentName(context, Listener::class.java)

    private val manager = context.getSystemService(NotificationManager::class.java)
    private val launcher = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)

    /** One thing at a time, in the order in which Android has said them. */
    private val lane = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1) + CoroutineExceptionHandler { _, e -> failed(e.javaClass.simpleName) })

    /** What was read in the messages: null when they were not here to be read, or not until the end. */
    private class Read(val written: List<Written>?)

    private val kept = Kept<Listener>()
    private val all = Shelf(lane, { kept.version }, Read(emptyList()), read = ::read)
    private val stops = MutableStateFlow(0)

    /** When Android was last asked to bring them, or was to do it by itself: it takes a moment. */
    @Volatile private var asked = SystemClock.uptimeMillis()

    /** The profiles whose apps myGlass shows, by the number that is in the keys of those; null for any other. */
    private val profiles = HashMap<UserHandle, Long?>()

    /** Another number each time that Android has stopped bringing them: what somebody has of them on the screen has to go. */
    val lost: StateFlow<Int> get() = stops

    /** Whether the person has allowed it. It stays so when nobody wants them. */
    val allowed: Boolean get() = manager.isNotificationListenerAccessGranted(listener)

    /** Another number each time that what the dots count may have changed: who draws them reads them again. */
    val counting: StateFlow<Int> get() = kept.counting

    /** How many notifications the dot of an app counts, by whose they are ("package#profile"). */
    fun dots(owner: String): Int = kept.dots(owner)

    /** The same for a shortcut of that app on the Home, by the [id] that its app gave it. */
    fun dots(owner: String, id: String): Int = kept.dots(owner, id)

    init {
        // The dots say whether they want them as soon as there are settings, which are read when the app starts.
        lane.launch { context.myGlass.store.settings.map { it.dots != Dots.None }.distinctUntilChanged().collect { want(Use.Dots, it) } }
    }

    /** Says whether they are wanted for something from now on. Until somebody has said it nothing is read. */
    fun want(use: Use, yes: Boolean) {
        if (!kept.want(use, yes)) return
        if (kept.wanted != true) all.drop()
        lane.launch { settle() }
    }

    /** Has Android bring them as long as somebody wants them. What was allowed stays so, but told to stop it brings nothing until it is asked to again, or until the phone is started again. */
    private fun settle() {
        val from = kept.from
        when (kept.wanted) {
            null -> {}
            false -> if (from != null) {
                kept.end(from)
                from.requestUnbind()
            }
            true -> if (from != null) {
                if (!kept.whole) readAll(from)
            } else if (allowed) {
                asked = SystemClock.uptimeMillis()
                // Where it was never told to stop it is on its way by itself, and this does nothing.
                NotificationListenerService.requestRebind(listener)
            }
        }
    }

    internal fun connected(by: Listener) {
        kept.begin(by)
        lane.launch {
            // Android may have started the process only for this. It is the search that says whether it wants them, once it has read its file.
            context.search
            settle()
        }
    }

    /** At once, and here on the main thread: what Android does not let us have any more is not here a moment longer. */
    internal fun gone(by: Listener) {
        if (!kept.end(by)) return
        all.drop()
        stops.update { it + 1 }
    }

    internal fun posted(by: Listener, one: StatusBarNotification, ranking: RankingMap) {
        // Before it is known whether somebody does they are not read: then all of them are.
        if (kept.wanted != true) return
        lane.launch {
            val seen = listOf(one).readEach(::failed) { seen(it, ranking) }.firstOrNull()
            kept.put(by, one.key, seen?.note, seen?.counted)
        }
    }

    internal fun removed(by: Listener, key: String) {
        lane.launch { kept.put(by, key, null) }
    }

    /**
     * What may have a dot changes without a notification that comes or goes: the dots of an app or of a channel turned off,
     * Android's own for the whole phone, Do Not Disturb. Of each that is there Android says it again, and only that is read.
     */
    internal fun ranked(by: Listener, ranking: RankingMap) {
        if (!kept.wants(Use.Dots)) return
        lane.launch {
            val rank = Ranking()
            kept.badges(by, ranking.orderedKeys.take(KNOWN).map { key -> key to (ranking.getRanking(key, rank) && rank.canShowBadge()) })
        }
    }

    private fun readAll(by: Listener) {
        val ranking = by.currentRanking ?: return
        profiles.clear()
        val all = by.those(ranking.orderedKeys.take(KNOWN)) { one -> seen(one, ranking)?.let { one.key to it } }
        kept.all(by, all.mapNotNull { it.second.note }, all.mapNotNull { (key, seen) -> seen.counted?.let { key to it } })
    }

    /**
     * What [read] makes of the notifications with these [keys], of those that are still there. Each comes with its pictures: a few
     * at a time, and nothing of them is kept. If some can't be brought together, each is asked for by itself.
     */
    private fun <T : Any> Listener.those(keys: List<String>, read: (StatusBarNotification) -> T?): List<T> = keys.chunked(TOGETHER).flatMap { some ->
        val got = listOf(some).readEach(::failed) { ask(it) }.firstOrNull() ?: some.readEach(::failed) { ask(listOf(it)) }.flatten()
        got.readEach(::failed, read)
    }

    /** Those with these [keys]. One that does not bring them any more is not asked: Android would say no, for each of them. */
    private fun Listener.ask(keys: List<String>): List<StatusBarNotification> =
        if (kept.from !== this) emptyList() else getActiveNotifications(keys.toTypedArray()).orEmpty().filterNotNull()

    /** What is kept of one, for each that wants it: for the search a [Note], for the dots what they count of it. */
    private class Seen(val note: Note?, val counted: Counted?)

    /** Nothing of one that is of a profile whose apps myGlass doesn't show. */
    private fun seen(one: StatusBarNotification, ranking: RankingMap): Seen? {
        val profile = profiles.getOrPut(one.user) { if (one.user in launcher.profiles) users.getSerialNumberForUser(one.user) else null } ?: return null
        val it = one.notification
        val rank = Ranking()
        val ranked = ranking.getRanking(one.key, rank)
        val summary = it.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val owner = "${one.packageName}#$profile"
        val note = if (!kept.wants(Use.Search)) null else Note(
            one.key,
            owner,
            one.postTime,
            isMessage(ranked && rank.isConversation, it.category, it.extras?.getString(Notification.EXTRA_TEMPLATE), summary),
        )
        val ongoing = it.flags and Notification.FLAG_ONGOING_EVENT != 0
        // Only whether there is a title or a text: what they say is not looked at.
        val counts = kept.wants(Use.Dots) && mayCount(summary, ongoing, it.extras?.getCharSequence(Notification.EXTRA_TITLE), it.extras?.getCharSequence(Notification.EXTRA_TEXT))
        val counted = if (counts) Counted(owner, it.shortcutId?.let(kept::print), numberOf(it.number), ranked && rank.canShowBadge()) else null
        return Seen(note, counted)
    }

    override val there: Boolean get() = all.there

    override fun refresh() {
        lane.launch { settle() }
    }

    override fun drop() = all.drop()

    override fun turn(on: Boolean) = all.turn(on)

    /**
     * What is written in the messages, the newest first; null as long as Android does not bring them. If it was asked to only a
     * moment ago, as soon as it does.
     */
    suspend fun messages(): List<Written>? {
        val still = asked + COMING - SystemClock.uptimeMillis()
        if (still > 0) withTimeoutOrNull(still) { kept.here.first { it } }
        return all.fresh().written
    }

    /** Until they are here, however long Android takes to bring them. */
    suspend fun come() {
        kept.here.first { it }
    }

    private fun read(): Read {
        val from = kept.from
        val messages = kept.messagesHere(READ)?.associateBy { it.key }
        if (from == null || messages == null) return Read(null)
        val ranking = from.currentRanking
        val rank = Ranking()
        val found = from.those(messages.keys.toList()) { one ->
            val chat = if (ranking != null && ranking.getRanking(one.key, rank)) rank.conversationShortcutInfo?.id else null
            messages[one.key]?.let { written(it, one.notification, chat) }
        }.sortedByDescending { it.note.time }
        // One that has stopped meanwhile has not given them all.
        return Read(found.takeIf { kept.from === from })
    }

    private fun written(note: Note, from: Notification, chat: String?): Written? {
        val extras = from.extras ?: return null
        val messages = Notification.MessagingStyle.Message.getMessagesFromBundleArray(BundleCompat.getParcelableArray(extras, Notification.EXTRA_MESSAGES, Bundle::class.java))
        return written(
            note,
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE),
            extras.getCharSequence(Notification.EXTRA_TITLE),
            // Who has none is the person: what was answered from the notification is there too.
            messages.map { Line(it.senderPerson?.name, it.text, timeWritten(it.timestamp, note.time), mine = it.senderPerson == null) },
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES).orEmpty().toList(),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_TEXT),
            chat,
        )
    }

    /**
     * Opens what touching the notification opens; when it can't, or the notification has gone, [otherwise]. It is the only thing of
     * another app that myGlass sends off, and nothing is added to it.
     */
    fun open(note: Note, otherwise: () -> Unit) {
        lane.launch {
            val sent = runCatching {
                val opens = checkNotNull(kept.from?.ask(listOf(note.key))?.firstOrNull()?.notification?.contentIntent)
                val mode = startMode(Build.VERSION.SDK_INT)
                val options = if (mode == null || Build.VERSION.SDK_INT < 34) null else ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode)
                opens.send(context, 0, null, null, null, null, options?.toBundle())
            }.onFailure { failed(it.javaClass.simpleName) }
            if (sent.isFailure) withContext(Dispatchers.Main) { otherwise() }
        }
    }

    /** Only the kind of an error is written: its words may be those of a message. */
    private fun failed(kind: String) {
        Log.w("myGlass", "Something of the notifications can't be read: $kind")
    }

    companion object {
        /** The messages of so many are read. */
        private const val READ = 50

        /** So many are brought at the same time. */
        private const val TOGETHER = 10

        /** How long Android may take to bring them after it was asked to. */
        private const val COMING = 2000L

        @Volatile private var only: Notices? = null

        fun of(context: Context): Notices = only ?: synchronized(this) { only ?: Notices(context.applicationContext).also { only = it } }
    }
}
