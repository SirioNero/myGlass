package io.github.sirionero.myglass

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.Cut
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Sink
import io.github.sirionero.myglass.glass.Slots
import io.github.sirionero.myglass.glass.cutOf
import io.github.sirionero.myglass.theme.GlassLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** The few shaders every pane is drawn with: each is told as little as it can be, and never ends up wrong. */
class SlotsTest {
    private val phone = Density(2.75f)
    private val glass = GlassLook()
    private val wall = Wall("day")

    private fun cut(pane: Pane, width: Float, height: Float): Cut = cutOf(phone, glass, pane, width, height)

    private val icon = cut(Pane.Icon, 173f, 173f)
    private val card = cut(Pane.Card, 900f, 400f)
    private val bar = cut(Pane.Bar, 1000f, 220f)
    private val pill = cut(Pane.Pill, 300f, 96f)

    /** Shaders that are there for the asking, and the ones that were asked for. */
    private class Shelf(private val stock: Int = Int.MAX_VALUE) {
        val made = ArrayList<Told>()
        val asked = ArrayList<Boolean>()

        fun more(first: Boolean): Told? {
            asked += first
            return if (made.size < stock) Told().also { made += it } else null
        }
    }

    /** Everything a shader holds after drawing [cut] at [x], [y], lit from [lx], [ly]. */
    private fun whole(cut: Cut, x: Float, y: Float, lx: Float, ly: Float): Map<String, List<Int>> = Told().also {
        cut.send(it, null)
        it.two("origin", x, y)
        it.two("light", lx, ly)
    }.holds

    @Test
    fun `the first pane tells its shader everything, and the backdrop first`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(4, shelf::more)
        val shader = slots.ready(wall, icon, 40f, 300f, -0.55f, -0.835f)!!
        assertEquals(listOf(true), shelf.asked)
        assertSame(shelf.made.single(), shader)
        assertSame(wall, shader.backdrop)
        // The backdrop, the sixteen things of a cut, where it is and where the light is.
        assertEquals(19, shader.calls.size)
        assertEquals("behind", shader.calls.first())
        assertEquals(listOf("origin", "light"), shader.calls.takeLast(2))
        assertEquals(whole(icon, 40f, 300f, -0.55f, -0.835f), shader.holds)
    }

    /**
     * To a name that the shader hasn't, or that is of another kind, Android answers with an exception at the first pane
     * drawn; of one that it is never told it makes a zero, and says nothing.
     */
    @Test
    fun `the shader has a place for all that it is told, and none for anything else`() {
        val said = HashMap<String, String>()
        val sink = object : Sink<Wall> {
            override fun one(name: String, a: Float) = said.set(name, "float")

            override fun two(name: String, a: Float, b: Float) = said.set(name, "float2")

            override fun colour(name: String, argb: Int) = said.set(name, "layout(color) half4")

            // The two names are in glass/Glazier.kt, with what is Android's.
            override fun behind(backdrop: Wall?) = listOf("sharp", "soft").forEach { said[it] = "shader" }
        }
        Slots<Wall, Sink<Wall>>(1) { sink }.ready(wall, card, 40f, 300f, -0.55f, -0.835f)
        val text = File("src/main/assets/shaders/glass.agsl").readText()
        val has = Regex("""(layout\(color\) )?uniform (\w+) (\w+);""").findAll(text).associate { it.groupValues[3] to it.groupValues[1] + it.groupValues[2] }
        assertEquals(20, has.size)
        assertEquals(has, said)
    }

    @Test
    fun `a pane that is drawn again as it was tells nothing`() {
        val slots = Slots<Wall, Told>(4, Shelf()::more)
        val shader = slots.ready(wall, icon, 40f, 300f, -0.55f, -0.835f)!!
        shader.since()
        repeat(3) { assertSame(shader, slots.ready(wall, icon, 40f, 300f, -0.55f, -0.835f)) }
        // Nor does a pane cut the same that isn't the same object, which is every pane of a canvas.
        assertSame(shader, slots.ready(wall, cut(Pane.Icon, 173f, 173f), 40f, 300f, -0.55f, -0.835f))
        assertTrue(shader.since().isEmpty())
    }

    @Test
    fun `a pane that moved says only where it is, and a light that moved only where it comes from`() {
        val slots = Slots<Wall, Told>(4, Shelf()::more)
        val shader = slots.ready(wall, icon, 40f, 300f, -0.55f, -0.835f)!!
        shader.since()
        slots.ready(wall, icon, 40f, 280.5f, -0.55f, -0.835f)
        assertEquals(listOf("origin"), shader.since())
        slots.ready(wall, icon, 40f, 280.5f, -0.5f, -0.866f)
        assertEquals(listOf("light"), shader.since())
        slots.ready(wall, icon, 12f, 280.5f, -0.45f, -0.893f)
        assertEquals(listOf("origin", "light"), shader.since())
        assertEquals(whole(icon, 12f, 280.5f, -0.45f, -0.893f), shader.holds)
    }

    @Test
    fun `a row of icons is drawn with one shader, each saying only where it is`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(8, shelf::more)
        for (frame in 0 until 3) for (i in 0 until 30) {
            slots.ready(wall, icon, 40f + 200f * (i % 5), 300f + 240f * (i / 5) - 16f * frame, -0.55f, -0.835f)
        }
        assertEquals(1, shelf.made.size)
        // Nineteen calls for the first, one for each of the other eighty-nine draws.
        assertEquals(19 + 89, shelf.made.single().calls.size)
        assertEquals(89, shelf.made.single().calls.drop(19).count { it == "origin" })
    }

    @Test
    fun `panes that are not alike each keep a shader`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(4, shelf::more)
        val shaders = listOf(icon, card, bar).map { slots.ready(wall, it, 0f, 0f, -0.55f, -0.835f)!! }
        assertEquals(3, shaders.toSet().size)
        assertEquals(listOf(true, false, false), shelf.asked)
        shaders.forEach { it.since() }
        // A frame later, in another order, each finds its own and has nothing to say.
        assertSame(shaders[2], slots.ready(wall, bar, 0f, 0f, -0.55f, -0.835f))
        assertSame(shaders[0], slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f))
        assertSame(shaders[1], slots.ready(wall, card, 0f, 0f, -0.55f, -0.835f))
        assertTrue(shaders.all { it.since().isEmpty() })
        assertEquals(3, shelf.made.size)
    }

    @Test
    fun `with every shader taken a new kind of pane has the one that waited longest`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(2, shelf::more)
        val forIcon = slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f)!!
        val forCard = slots.ready(wall, card, 5f, 6f, -0.55f, -0.835f)!!
        slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f)
        forCard.since()
        // The card's: the icon was drawn after it. It hears what a bar has that a card hasn't, and where the bar is.
        val forBar = slots.ready(wall, bar, 7f, 8f, -0.55f, -0.835f)
        assertSame(forCard, forBar)
        assertNotSame(forIcon, forBar)
        assertEquals(listOf("size", "radius", "bevel", "bend", "origin"), forCard.since())
        assertEquals(whole(bar, 7f, 8f, -0.55f, -0.835f), forCard.holds)
        // No more than two were ever made, or asked for.
        assertEquals(2, shelf.made.size)
        assertEquals(2, shelf.asked.size)
        // Now the icon's has waited longest.
        assertSame(forIcon, slots.ready(wall, pill, 0f, 0f, -0.55f, -0.835f))
    }

    @Test
    fun `while only some shaders are ready panes share them, and take the others as they come`() {
        var stock = 1
        val made = ArrayList<Told>()
        val slots = Slots<Wall, Told>(4) { if (made.size < stock) Told().also { made += it } else null }
        val one = slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f)!!
        assertSame(one, slots.ready(wall, card, 0f, 0f, -0.55f, -0.835f))
        assertEquals(whole(card, 0f, 0f, -0.55f, -0.835f), one.holds)
        stock = 4
        val two = slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f)!!
        assertNotSame(one, two)
        assertEquals(whole(icon, 0f, 0f, -0.55f, -0.835f), two.holds)
        assertSame(one, slots.ready(wall, card, 0f, 0f, -0.55f, -0.835f))
        assertEquals(2, made.size)
    }

    @Test
    fun `without a shader nothing is drawn, and the next draw asks again`() {
        val asked = ArrayList<Boolean>()
        var shader: Told? = null
        val slots = Slots<Wall, Told>(4) { first -> asked += first; shader }
        assertNull(slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f))
        assertNull(slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f))
        assertEquals(listOf(true, true), asked)
        shader = Told()
        assertSame(shader, slots.ready(wall, icon, 3f, 4f, -0.55f, -0.835f))
        assertSame(wall, shader.backdrop)
        assertEquals(whole(icon, 3f, 4f, -0.55f, -0.835f), shader.holds)
    }

    @Test
    fun `every shader looks through the backdrop drawn over last`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(4, shelf::more)
        slots.ready(wall, icon, 0f, 0f, -0.55f, -0.835f)
        slots.ready(wall, card, 0f, 0f, -0.55f, -0.835f)
        shelf.made.forEach { it.since() }
        // The wallpaper changed: both hear of it at the first draw, even the one that draws nothing now, so
        // that nothing keeps the old one.
        val night = Wall("night")
        slots.ready(night, icon, 0f, 0f, -0.55f, -0.835f)
        assertTrue(shelf.made.all { it.backdrop === night })
        assertEquals(listOf(listOf("behind"), listOf("behind")), shelf.made.map { it.since() })
        // A shader made later starts with it.
        val late = slots.ready(night, bar, 0f, 0f, -0.55f, -0.835f)!!
        assertSame(night, late.backdrop)
        // And the same backdrop is not said twice.
        slots.ready(night, card, 0f, 0f, -0.55f, -0.835f)
        assertTrue(shelf.made.take(2).all { it.since().isEmpty() })
    }

    @Test
    fun `forgetting lets go of the backdrop until the next draw`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(4, shelf::more)
        slots.ready(wall, icon, 1f, 2f, -0.55f, -0.835f)
        slots.ready(wall, card, 3f, 4f, -0.55f, -0.835f)
        slots.forget()
        assertTrue(shelf.made.all { it.backdrop == null })
        shelf.made.forEach { it.since() }
        slots.forget()
        assertTrue("once is enough", shelf.made.all { it.since().isEmpty() })
        // The next pane says the backdrop again, to all of them, and nothing else: the rest they still know.
        slots.ready(wall, icon, 1f, 2f, -0.55f, -0.835f)
        assertTrue(shelf.made.all { it.backdrop === wall })
        assertEquals(listOf(listOf("behind"), listOf("behind")), shelf.made.map { it.since() })
    }

    @Test
    fun `a backdrop that goes for good is let go at once, and no other`() {
        val shelf = Shelf()
        val slots = Slots<Wall, Told>(4, shelf::more)
        slots.ready(wall, icon, 1f, 2f, -0.55f, -0.835f)
        slots.ready(wall, card, 3f, 4f, -0.55f, -0.835f)
        shelf.made.forEach { it.since() }
        // One that the shaders had before, or never: they keep the one they look through, and hear nothing.
        slots.forget(Wall("night"))
        assertTrue(shelf.made.all { it.backdrop === wall && it.since().isEmpty() })
        // The one they have: no pane has to be drawn first for them to let it go.
        slots.forget(wall)
        assertTrue(shelf.made.all { it.backdrop == null })
        assertEquals(listOf(listOf("behind"), listOf("behind")), shelf.made.map { it.since() })
        // The next pane says its own, to all of them, and nothing else.
        val night = Wall("night")
        slots.ready(night, icon, 1f, 2f, -0.55f, -0.835f)
        assertTrue(shelf.made.all { it.backdrop === night })
        assertEquals(listOf(listOf("behind"), listOf("behind")), shelf.made.map { it.since() })
    }

    @Test
    fun `whatever is drawn, in whatever order, each shader holds what its pane would have told it`() {
        val random = Random(20261223)
        val cuts = listOf(
            icon, card, bar, pill,
            cut(Pane.Icon.copy(radius = 12.dp), 80f, 80f),
            cut(Pane.Card, 900f, 460f),
            cutOf(phone, glass.copy(frost = 0.5f, tint = "#102030"), Pane.Card, 900f, 400f),
            cutOf(Density(3f), glass, Pane.Bar, 1000f, 220f),
        )
        val walls = listOf(wall, Wall("night"))
        for (max in 1..5) {
            var stock = 1
            val made = ArrayList<Told>()
            val slots = Slots<Wall, Told>(max) { if (made.size < stock) Told().also { made += it } else null }
            repeat(600) { step ->
                if (step % 37 == 36) stock++
                if (step % 101 == 100) slots.forget()
                val cut = cuts[random.nextInt(cuts.size)]
                val backdrop = walls[if (random.nextInt(20) == 0) 1 else 0]
                val x = random.nextInt(4) * 10f
                val y = random.nextInt(3) * 10f
                val lx = if (random.nextInt(8) == 0) -0.5f else -0.55f
                val shader = slots.ready(backdrop, cut, x, y, lx, -0.835f)!!
                assertEquals("step $step with $max", whole(cut, x, y, lx, -0.835f), shader.holds)
                assertSame("step $step with $max", backdrop, shader.backdrop)
                assertTrue(made.size <= max)
            }
        }
    }
}
