package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import io.github.sirionero.myglass.home.GripTouch
import io.github.sirionero.myglass.home.TileTouch
import io.github.sirionero.myglass.home.gripGestures
import io.github.sirionero.myglass.home.guestGestures
import io.github.sirionero.myglass.home.tileGestures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a finger does to a tile while the Home is changed, whether its own widget or that of another app is in it. */
class TouchTest {
    private val heard = mutableListOf<String>()
    private val touch = object : TileTouch {
        override fun tap(at: Offset) { heard += "tap" }
        override fun hold(at: Offset) { heard += "hold" }
        override fun lift(at: Offset) { heard += "lift" }
        override fun drag(by: Offset) { heard += "drag" }
        override fun drop() { heard += "drop" }
        override fun giveUp() { heard += "give up" }
    }

    private val both = mapOf<String, suspend PointerInputScope.() -> Unit>(
        "ours" to { tileGestures({ true }, touch) { null } },
        "of another app" to { guestGestures({ true }, { false }, { heard += "let go" }, touch) },
    )

    private fun told(whose: String, how: Fingers.() -> Unit): List<String> {
        heard.clear()
        Fingers(both.getValue(whose)).how()
        return heard.toList()
    }

    @Test
    fun `it goes with the finger, and stays where the finger leaves it`() {
        for (whose in both.keys) assertEquals(whose, listOf("lift", "drag", "drag", "drop"), told(whose) { down(500f, 500f); move(0f, 30f); move(0f, 10f); up() })
    }

    @Test
    fun `a touch that Android takes away puts it back`() {
        for (whose in both.keys) assertEquals(whose, listOf("lift", "drag", "give up"), told(whose) { down(500f, 500f); move(0f, 30f); cancel() })
    }

    @Test
    fun `and is not a tap`() {
        for (whose in both.keys) {
            assertEquals(whose, listOf("tap"), told(whose) { down(500f, 500f); move(0f, 5f); up() })
            assertEquals(whose, emptyList<String>(), told(whose) { down(500f, 500f); move(0f, 5f); cancel() })
            // Nor is one that something around it wanted.
            assertEquals(whose, emptyList<String>(), told(whose) { down(500f, 500f); move(30f, 0f, taken = true); up() })
        }
    }

    @Test
    fun `while the Home is changed a finger that goes nowhere may have meant a button there, from where it came down`() {
        for (meant in listOf(true, false)) {
            val asked = mutableListOf<Offset>()
            val asks = object : TileTouch by touch {
                override fun press(at: Offset) = meant.also { asked += at }
            }
            fun told(editing: Boolean, how: Fingers.() -> Unit) = listOf<suspend PointerInputScope.() -> Unit>(
                { tileGestures({ editing }, asks) { null } },
                { guestGestures({ editing }, { true }, { heard += "let go" }, asks) },
            ).map {
                heard.clear()
                asked.clear()
                Fingers(it).how()
                heard.toList() to asked.toList()
            }
            for (told in told(editing = true) { down(500f, 500f); move(0f, 5f); up() }) {
                assertEquals("it is one thing or the other", (if (meant) emptyList() else listOf("tap")) to listOf(Offset(500f, 500f)), told)
            }
            for (told in told(editing = true) { down(500f, 500f); move(0f, 30f); up() }) assertEquals("one that goes on takes the tile", listOf("lift", "drag", "drop") to emptyList<Offset>(), told)
            for (told in told(editing = true) { down(500f, 500f); cancel() }) assertEquals("and one that Android takes away is nothing", emptyList<String>() to emptyList<Offset>(), told)
            for (told in told(editing = false) { down(500f, 500f); up() }) assertEquals("there is no button on a Home that is only used", listOf("tap") to emptyList<Offset>(), told)
        }
    }

    @Test
    fun `in its frame a widget of another app hears nothing, and its tile is as ever`() {
        fun told(framed: Boolean, how: Fingers.() -> Unit): Pair<Boolean, List<String>> {
            heard.clear()
            val fingers = Fingers { guestGestures({ false }, { framed }, { heard += "let go" }, touch) }
            fingers.down(500f, 500f)
            val left = fingers.left
            fingers.how()
            return left to heard.toList()
        }
        // The touch is the widget's as long as it has no frame around it.
        assertTrue(told(false) { up() }.first)
        assertEquals(false to listOf("tap"), told(true) { up() })
        // Held it has its menu, and one that goes on turns the page: it is not lifted at once, as while the Home is changed.
        assertEquals(false to listOf("let go", "hold", "lift", "drag", "drop"), told(true) { stay(); move(0f, 30f); up() })
        assertEquals(false to emptyList<String>(), told(true) { move(30f, 0f); move(30f, 0f); up() })
    }

    /** How fast a side of a widget is left by a finger that takes it at (500, 500), in pixels a second. */
    private fun left(how: Fingers.() -> Unit): Offset? {
        var left: Offset? = null
        Fingers {
            gripGestures(object : GripTouch {
                override fun take(at: Offset) = true
                override fun pull(way: Offset) = Unit
                override fun leave(speed: Offset) { left = speed }
                override fun tap() = Unit
                override fun giveUp() = Unit
                override fun aside(at: Offset) = false
            })
        }.run { down(500f, 500f); how() }
        return left
    }

    private fun Fingers.moves(x: Float, y: Float) = repeat(12) { move(x, y, after = 8) }

    @Test
    fun `a side of a widget goes on as fast as the finger that left it, whenever Android says that it did`() {
        // At 120 moves a second, 8 pixels each and as many downwards the other way.
        for (after in listOf(1L, 4L, 8L, 16L)) {
            val speed = checkNotNull(left { moves(8f, -4f); up(after = after) })
            assertEquals("said $after ms later", 1000f, speed.x, 1f)
            assertEquals(-500f, speed.y, 1f)
        }
        assertEquals("it had stopped before", Offset.Zero, left { moves(8f, -4f); up(after = 60) })
        assertEquals("a stroke that is all told at once", Offset(1500f, 0f), left { move(30f, 0f, after = 16); up(after = 4) })
        assertEquals("a tap", null, left { move(5f, 0f); up() })
    }
}
