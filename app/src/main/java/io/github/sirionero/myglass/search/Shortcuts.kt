package io.github.sirionero.myglass.search

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.util.LruCache
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.PictureBy
import io.github.sirionero.myglass.apps.pictureBy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * What the apps offer to do at once, and their conversations. Android gives them together, and only to the default Home.
 * They are [read] when the list of the apps opens, so that they are there from the first letter, and they stay. What is
 * turned on after that is not there yet: then [again] has to have it read.
 */
class Shortcuts(private val context: Context, private val again: () -> Unit) {
    private val launcher = context.getSystemService(LauncherApps::class.java)
    private val photos = LruCache<String, Bitmap>(40)

    /** The photos are drawn one at a time: each comes from another app, and is as large as that wants. */
    private val drawing = Mutex()

    /** Those of one kind, as the source that finds them keeps them, [with] what goes when they do. */
    inner class Kind<T>(private val with: () -> Unit = {}) : Memory {
        @Volatile var all: List<Named<T>> = emptyList()
            private set
        private var on = true

        override fun refresh() {}

        /** They are few. */
        override fun drop() = with()

        override fun turn(on: Boolean) {
            synchronized(this) {
                if (on == this.on) return
                this.on = on
                all = emptyList()
                with()
            }
            if (on) again()
        }

        @Synchronized
        internal fun put(list: List<Named<T>>) {
            if (on) all = list
        }
    }

    val actions = Kind<Found.Action>()
    val chats = Kind<Found.Chat>(photos::evictAll)

    /**
     * Reads them for the apps of this [list]. What is off by the user's [choices] is not even asked for: nothing at all when
     * both are, and without the conversations not those that Android only keeps.
     */
    fun read(list: List<AppEntry>, choices: Choices) {
        val withChats = Group.Chats in choices
        if (!withChats && Group.Actions !in choices) return
        val query = ShortcutQuery().setQueryFlags(if (withChats) PUBLISHED or ShortcutQuery.FLAG_MATCH_CACHED else PUBLISHED)
        val doing = ArrayList<Named<Found.Action>>()
        val talking = ArrayList<Named<Found.Chat>>()
        if (launcher.hasShortcutHostPermission()) for ((user, of) in list.groupBy { it.user }) {
            val byPackage = of.groupBy { it.component.packageName }
            // Not those of a profile that is locked.
            val all = runCatching { launcher.getShortcuts(query, user) }.getOrNull().orEmpty().filter { it.isEnabled }.mapNotNull { one ->
                val same = byPackage[one.`package`] ?: return@mapNotNull null
                val from = (same.firstOrNull { it.component == one.activity } ?: same.first()) to one
                val published = one.isDynamic || one.isDeclaredInManifest
                Shortcut(from, one.`package`, one.shortLabel, one.longLabel, one.locusId?.id, one.isCached, published, one.categories, one.lastChangedTimestamp, one.rank)
            }.sorted()
            for (one in all.actions) {
                val (app, shortcut) = one.it
                val name = one.short ?: one.long ?: continue
                doing += Named(Found.Action(name, app, shortcut), name, listOfNotNull(one.long), inside = app.label)
            }
            if (withChats) for (one in all.chats) {
                val (app, shortcut) = one.it
                val name = one.whole ?: continue
                talking += Named(Found.Chat(name, app, shortcut), name, listOfNotNull(one.short), inside = app.label)
            }
        }
        actions.put(doing)
        chats.put(talking)
    }

    /** Whether myGlass may open one by its name in its app, as only the default Home may. */
    val opens: Boolean get() = launcher.hasShortcutHostPermission()

    /** The photo of a conversation, [side] pixels wide; null if it has none, or none that may be asked for. */
    suspend fun photo(chat: Found.Chat, side: Int): Bitmap? = photoNow(chat) ?: withContext(Dispatchers.IO) {
        drawing.withLock { photoNow(chat) ?: runCatching { draw(chat.shortcut, side) }.getOrNull()?.also { photos.put(key(chat), it) } }
    }

    fun photoNow(chat: Found.Chat): Bitmap? = photos.get(key(chat))

    /** With another photo the shortcut has changed. */
    private fun key(chat: Found.Chat) = "${chat.id} ${chat.shortcut.lastChangedTimestamp}"

    private fun draw(shortcut: ShortcutInfo, side: Int): Bitmap? {
        if (pictureBy(shortcut.toString()) != PictureBy.Itself) return null
        val picture = launcher.getShortcutIconDrawable(shortcut, context.resources.displayMetrics.densityDpi) ?: return null
        val out = createBitmap(side, side)
        val canvas = Canvas(out)
        if (picture is AdaptiveIconDrawable) {
            // Its layers are larger than what is seen of them, by a quarter on each side, and here nothing else cuts them.
            val more = side / 4
            for (layer in listOfNotNull(picture.background, picture.foreground)) {
                layer.setBounds(-more, -more, side + more, side + more)
                layer.draw(canvas)
            }
        } else {
            picture.setBounds(0, 0, side, side)
            picture.draw(canvas)
        }
        return out
    }

    private companion object {
        /** What the apps publish now. Many conversations are only among those that Android keeps for a notification. */
        const val PUBLISHED = ShortcutQuery.FLAG_MATCH_MANIFEST or ShortcutQuery.FLAG_MATCH_DYNAMIC
    }
}
