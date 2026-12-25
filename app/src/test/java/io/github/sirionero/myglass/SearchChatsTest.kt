package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Shortcut
import io.github.sirionero.myglass.search.initials
import io.github.sirionero.myglass.search.ownPicture
import io.github.sirionero.myglass.search.sorted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which of the shortcuts of the apps are conversations, and that each of them is there once. */
class SearchChatsTest {
    private fun shortcut(
        id: String,
        short: String? = null,
        long: String? = null,
        locus: String? = null,
        app: String = "chat",
        cached: Boolean = false,
        published: Boolean = true,
        categories: Set<String>? = null,
        changed: Long = 0,
        rank: Int = 0,
    ) = Shortcut(id, app, short, long, locus, cached, published, categories, changed, rank)

    /** One that only Android still has, for a notification. */
    private fun kept(id: String, short: String, long: String = short, app: String = "chat") =
        shortcut(id, short, long, locus = id, app = app, cached = true, published = false)

    private fun chats(vararg all: Shortcut<String>) = all.toList().sorted().chats.map { it.it }
    private fun actions(vararg all: Shortcut<String>) = all.toList().sorted().actions.map { it.it }

    @Test
    fun `a conversation says where it is, is kept for a notification, or is of that category`() {
        assertTrue(shortcut("a", "Zoe", locus = "zoe").isChat)
        assertTrue(shortcut("a", "Zoe", cached = true).isChat)
        assertTrue(shortcut("a", "Zoe", categories = setOf("other", "android.shortcut.conversation")).isChat)
        assertFalse(shortcut("a", "New tab").isChat)
        assertFalse(shortcut("a", "New tab", categories = emptySet()).isChat)
        // The categories that an app makes for itself, to be found where one shares.
        assertFalse(shortcut("a", "Zoe", categories = setOf("org.example.SHARE")).isChat)
    }

    @Test
    fun `conversations are not among what the apps offer to do`() {
        val all = arrayOf(shortcut("tab", "New tab"), shortcut("zoe", "Zoe", locus = "zoe"), shortcut("ines", "Ines", cached = true))
        assertEquals(listOf("zoe", "ines"), chats(*all))
        assertEquals(listOf("tab"), actions(*all))
    }

    @Test
    fun `the same conversation is there once`() {
        // The same place twice, as an app that has made its shortcuts anew: the one that changed last.
        assertEquals(listOf("new"), chats(shortcut("old", "Zoe", locus = "zoe", changed = 1), shortcut("new", "Zoe P.", locus = "zoe", changed = 2)))
        // Come together: the one that its app puts first, and has made first.
        assertEquals(listOf("first"), chats(shortcut("second", "Zoe", locus = "zoe", rank = 1, changed = 9), shortcut("first", "Zoe", locus = "zoe", rank = 0, changed = 8)))
        // For the notification with its place, and for whom shares without: the names are written in two ways.
        val told = shortcut("told", "Zoe", "Zoe Prova", locus = "zoe", cached = true)
        val share = shortcut("share", "Zoe Prova", "Zoe Prova", categories = setOf("org.example.SHARE"), changed = 9)
        assertEquals(listOf("told"), chats(share, told))
        assertEquals(emptyList<String>(), actions(share, told))
        // Kept too, but still without a place.
        assertEquals(listOf("told"), chats(shortcut("kept", "Zoe Prova", cached = true, changed = 9), told))
    }

    @Test
    fun `two people with the same name are two, and so are two apps`() {
        assertEquals(setOf("a", "b"), chats(shortcut("a", "Zoe", locus = "1"), shortcut("b", "Zoe", locus = "2")).toSet())
        assertEquals(setOf("a", "b"), chats(shortcut("a", "Zoe", cached = true), shortcut("b", "Zoe", cached = true)).toSet())
        assertEquals(setOf("a", "b"), chats(shortcut("a", "Zoe", locus = "1", app = "one"), shortcut("b", "Zoe", locus = "1", app = "two")).toSet())
        // Only the whole name says who it is: the first one alone does not.
        val zoe = shortcut("zoe", "Zoe", "Zoe Prova", locus = "zoe")
        assertEquals(listOf("other"), actions(zoe, shortcut("other", "Zoe")))
        assertEquals(listOf("other"), actions(zoe, shortcut("other", "Zoe Prova", app = "mail")))
    }

    @Test
    fun `one that Android only keeps is there as long as its app shows its own`() {
        // Telegram takes back at once who has written, and has the same people for where one shares, in a category of its own.
        val telegram = setOf("org.telegram.messenger.SHORTCUT_SHARE")
        val wrote = kept("ndid_7", "Zoe", "Zoe Prova")
        val writes = shortcut("compose", "New message", "New message")
        val shares = shortcut("did3_7", "Zoe Prova", "Zoe Prova", categories = telegram, rank = 1)
        assertEquals(listOf("ndid_7"), chats(writes, shares, wrote))
        assertEquals(listOf("compose"), actions(writes, shares, wrote))
        assertEquals(listOf("ndid_7"), chats(writes, shortcut("did3_8", "Ines Prova", "Ines Prova", categories = telegram, rank = 1), wrote))
        // With a passcode in Telegram there is only what it does.
        assertEquals(emptyList<String>(), chats(writes, wrote))
        assertEquals(listOf("compose"), actions(writes, wrote))
        assertEquals(emptyList<String>(), chats(shortcut("compose", "New message", categories = emptySet()), wrote))
        // Signal has its last conversations there, and with its lock none.
        val last = shortcut("5", "Ines", "Ines Prova", locus = "5", cached = true)
        assertEquals(setOf("7", "5"), chats(kept("7", "Zoe", "Zoe Prova"), last).toSet())
        assertEquals(emptyList<String>(), chats(kept("7", "Zoe", "Zoe Prova")))
        // Of an app that was locked on the phone there is only what Android keeps, whatever it has published. No other app answers for it.
        val locked = arrayOf(kept("7", "Zoe", "Zoe Prova", app = "locked"), kept("5", "Ines", "Ines Prova", app = "locked"))
        assertEquals(emptyList<String>(), chats(*locked))
        assertEquals(emptyList<String>(), actions(*locked))
        assertEquals(listOf("5"), chats(*locked, last))
    }

    @Test
    fun `they are in the order of their app, then the last ones that changed are first, and one without a name is not there`() {
        assertEquals(listOf("c", "a", "b"), chats(shortcut("a", "A", locus = "a", changed = 5), shortcut("b", "B", locus = "b", changed = 1), shortcut("c", "C", cached = true, changed = 7)))
        assertEquals(listOf("a", "b"), chats(shortcut("b", "B", locus = "b", rank = 2, changed = 7), shortcut("a", "A", locus = "a", rank = 1, changed = 5)))
        assertEquals(emptyList<String>(), chats(shortcut("a", " ", "\n", locus = "a")))
        assertEquals(emptyList<String>(), actions(shortcut("a")))
        assertEquals("Zoe Prova", shortcut("a", "Zoe", " Zoe\n Prova ").whole)
        assertEquals("Zoe", shortcut("a", " Zoe ").whole)
    }

    @Test
    fun `who has no photo has the letters of the name, and a number has none`() {
        assertEquals("ZP", initials("Zoe Prova"))
        assertEquals("ZP", initials(" zoe maria  prova "))
        assertEquals("E", initials("Élise"))
        assertEquals("ZI", initials("Zoe, Ines, +39 333 123 4567"))
        assertEquals("ZP", initials("Zoe 2 Prova"))
        assertEquals("Z", initials("2 Zoe 3"))
        for (none in listOf("+39 333 123 4567", "4040", "", " ", "🌊", "🌊 12", "…", "-")) assertEquals(none, "", initials(none))
    }

    @Test
    fun `a picture that is only an address is not asked for`() {
        // As Android 15 and 17 write them.
        fun says(signs: String, more: String = "") = "ShortcutInfo {id=***, flags=0x2689 [$signs], packageName=com.example, shortLabel=***, categories=[$more], icon=null}"
        assertTrue(ownPicture(says("DynIc-fIc-aStrRetsLiv")))
        assertTrue(ownPicture(says("ImManIc-rStrRets")))
        assertFalse(ownPicture(says("DynIc-uStrRetsLiv")))
        assertFalse(ownPicture(says("DynIc-uIc-aStrRetsLiv", more = "Ic-f")))
        assertFalse(ownPicture(says("DynStrRetsLiv", more = "Ic-f")))
        // Written in a way that is not known: then no picture is asked for.
        for (other in listOf("", "ShortcutInfo", "ShortcutInfo {id=***}")) assertFalse(ownPicture(other))
    }
}
