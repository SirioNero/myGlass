package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import io.github.sirionero.myglass.home.TileTouch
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
}
