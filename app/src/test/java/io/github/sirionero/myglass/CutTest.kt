package io.github.sirionero.myglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.CutMemo
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.cutOf
import io.github.sirionero.myglass.glass.paneRadius
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.hexToArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a pane tells its shader is what it always told it, but worked out once and said once. */
class CutTest {
    private val phone = Density(2.75f)
    private val glass = GlassLook()
    private val night = GlassLook(
        tint = "#101418", cover = 0.42f, frost = 0.6f, vivid = 1.1f, relief = 0.9f, rim = 1.3f,
        bend = 0.7f, split = 0.12f, corner = 3.4f, shadow = "#000814", shade = 0.65f,
    )

    /** What the painter told its shader at every draw before there were cuts, line for line. */
    private fun before(density: Density, look: GlassLook, pane: Pane, width: Float, height: Float): Told = with(density) {
        val shader = Told()
        val half = minOf(width, height) / 2f
        val radius = paneRadius(pane.radius.toPx(), half)
        shader.two("size", width, height)
        shader.one("radius", radius)
        shader.one("corner", if (radius > half * 0.92f) 2f else look.corner)
        shader.one("bevel", pane.bevel.toPx().coerceAtMost(half * 0.9f))
        shader.one("bend", pane.bend.toPx().coerceAtMost(half * 1.4f) * look.bend * pane.relief.coerceAtMost(1f))
        shader.one("split", look.split)
        shader.one("frost", look.frost)
        shader.one("vivid", look.vivid)
        shader.one("relief", look.relief * pane.relief)
        shader.one("rim", look.rim * (0.35f + 0.65f * pane.relief).coerceAtMost(1.2f))
        shader.one("line", 1.1.dp.toPx())
        val lift = pane.lift.toPx()
        shader.one("shadowSize", lift)
        shader.one("shadowDrop", pane.drop.toPx())
        val tint = pane.tint?.toArgb() ?: hexToArgb(look.tint) ?: 0
        shader.colour("tint", Color(tint).copy(alpha = (pane.cover ?: look.cover).coerceIn(0f, 1f)).toArgb())
        shader.colour("shadow", Color(hexToArgb(look.shadow) ?: 0).copy(alpha = look.shade.coerceIn(0f, 1f)).toArgb())
        shader
    }

    @Test
    fun `a cut tells the shader what a pane told it at every draw, to the last bit`() {
        val panes = listOf(
            Pane.Card,
            Pane.Bar,
            Pane.Icon,
            Pane.Pill,
            Pane.Pill.copy(radius = 22.dp, tint = Color(0xFF3D8BFF), cover = 0.94f),
            Pane.Card.copy(radius = 24.dp, bevel = 14.dp, relief = 0.4f),
            Pane.Card.copy(relief = 1.6f, cover = 1.4f),
            Pane.Icon.copy(radius = 500.dp),
        )
        val sizes = listOf(300f to 200f, 173f to 173f, 96f to 34f, 12f to 400f, 1f to 1f, 1080f to 2400f)
        for (density in listOf(Density(1f), phone, Density(3.5f))) for (look in listOf(glass, night)) for (pane in panes) for ((width, height) in sizes) {
            val what = "$pane in $look, $width by $height at ${density.density}"
            val cut = cutOf(density, look, pane, width, height)
            val told = Told().also { cut.send(it, null) }
            assertEquals(what, before(density, look, pane, width, height).holds, told.holds)
            assertEquals("each thing once: $what", told.holds.size, told.calls.size)
            assertEquals(what, width, cut.width, 0f)
            assertEquals(what, height, cut.height, 0f)
            // The rectangle the pane is drawn in, shadow and all, is the one it was.
            val margin = with(density) { pane.lift.toPx() * 1.3f + pane.drop.toPx() }
            assertEquals(what, margin.toRawBits(), cut.margin.toRawBits())
        }
    }

    @Test
    fun `the numbers of a card and of a capsule`() {
        val card = Told().also { cutOf(Density(3f), glass, Pane.Card, 300f, 200f).send(it, null) }.holds
        fun number(name: String) = Float.fromBits(card.getValue(name).single())
        assertEquals(listOf(300f.toRawBits(), 200f.toRawBits()), card["size"])
        assertEquals(90f, number("radius"), 0.001f)
        assertEquals(2.6f, number("corner"), 0.001f)
        assertEquals(60f, number("bevel"), 0.001f)
        assertEquals(90f, number("bend"), 0.001f)
        assertEquals(0.75f, number("relief"), 0.001f)
        assertEquals(0.8f, number("rim"), 0.001f)
        assertEquals(3.3f, number("line"), 0.001f)
        assertEquals(78f, number("shadowSize"), 0.001f)
        assertEquals(24f, number("shadowDrop"), 0.001f)
        // White that covers three tenths, and a shadow of four tenths of black.
        assertEquals(listOf(0x4DFFFFFF), card["tint"])
        assertEquals(listOf(0x66000000), card["shadow"])
        assertEquals(125.4f, cutOf(Density(3f), glass, Pane.Card, 300f, 200f).margin, 0.001f)

        // As round as it is high: the ends of a capsule are half circles, whatever curve the theme has.
        val capsule = Told().also { cutOf(Density(1f), night, Pane.Pill.copy(radius = 17.dp), 100f, 34f).send(it, null) }.holds
        assertEquals(listOf(2f.toRawBits()), capsule["corner"])
        assertEquals(listOf(17f.toRawBits()), capsule["radius"])
        // A pane thinner than its bevel has the bevel that fits.
        val thin = Told().also { cutOf(Density(3f), glass, Pane.Card, 300f, 20f).send(it, null) }.holds
        assertEquals(9f, Float.fromBits(thin.getValue("bevel").single()), 0.001f)
        assertEquals(14f, Float.fromBits(thin.getValue("bend").single()), 0.001f)
    }

    @Test
    fun `after another cut only what differs is told`() {
        val card = cutOf(phone, glass, Pane.Card, 300f, 200f)
        val shader = Told().also { card.send(it, null) }
        assertEquals(15, shader.since().size)

        val taller = cutOf(phone, glass, Pane.Card, 300f, 260f)
        taller.send(shader, card)
        assertEquals(listOf("size"), shader.since())

        val icon = cutOf(phone, glass, Pane.Icon, 173f, 173f)
        icon.send(shader, taller)
        assertEquals(listOf("size", "radius", "bevel", "bend", "shadowSize", "shadowDrop"), shader.since())
        assertEquals("as if it had been told everything", Told().also { icon.send(it, null) }.holds, shader.holds)

        // Another theme changes the glass and not the pane.
        val atNight = cutOf(phone, night, Pane.Icon, 173f, 173f)
        atNight.send(shader, icon)
        assertEquals(listOf("corner", "bend", "split", "frost", "vivid", "relief", "rim", "tint", "shadow"), shader.since())
        assertEquals(Told().also { atNight.send(it, null) }.holds, shader.holds)
    }

    @Test
    fun `a cut like the last one tells nothing`() {
        val one = cutOf(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f)
        val same = cutOf(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f)
        assertEquals(one, same)
        assertEquals(one.hashCode(), same.hashCode())
        val shader = Told().also { one.send(it, null) }
        shader.since()
        same.send(shader, one)
        one.send(shader, one)
        assertTrue(shader.since().isEmpty())
    }

    @Test
    fun `cuts that differ in anything are not equal`() {
        val one = cutOf(phone, glass, Pane.Icon, 80f, 80f)
        assertNotEquals(one, cutOf(phone, glass, Pane.Icon, 80f, 81f))
        assertNotEquals(one, cutOf(phone, glass, Pane.Icon, 81f, 80f))
        assertNotEquals(one, cutOf(Density(3f), glass, Pane.Icon, 80f, 80f))
        assertNotEquals(one, cutOf(phone, night, Pane.Icon, 80f, 80f))
        assertNotEquals(one, cutOf(phone, glass, Pane.Pill, 80f, 80f))
        assertNotEquals(one, cutOf(phone, glass, Pane.Icon.copy(cover = 0.5f), 80f, 80f))
        assertNotEquals(one, cutOf(phone, glass.copy(shade = 0.5f), Pane.Icon, 80f, 80f))
        assertFalse(one.equals("a pane"))
    }

    @Test
    fun `a pane drawn again and again is worked out once`() {
        val memo = CutMemo(room = 3)
        val first = memo.cut(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f)
        // Who draws on a canvas makes its pane anew at every draw: it is the same pane all the same.
        assertSame(first, memo.cut(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f))
        assertSame(first, memo.cut(Density(2.75f), GlassLook(), Pane.Icon.copy(radius = 12.dp), 80f, 80f))

        val taller = memo.cut(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 81f)
        assertNotEquals(first, taller)
        assertNotEquals(first, memo.cut(Density(3f), glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f))
        assertSame(taller, memo.cut(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 81f))
        assertSame(first, memo.cut(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f))

        // One pane more than it has room for, and the oldest is worked out again: it comes out the same.
        assertNotEquals(first, memo.cut(phone, night, Pane.Icon.copy(radius = 12.dp), 80f, 80f))
        val again = memo.cut(phone, glass, Pane.Icon.copy(radius = 12.dp), 80f, 80f)
        assertNotSame(first, again)
        assertEquals(first, again)
    }
}
