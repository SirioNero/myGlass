package io.github.sirionero.myglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.CutMemo
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.cutOf
import io.github.sirionero.myglass.glass.panePoints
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
import kotlin.math.abs
import kotlin.math.pow

/** What a pane tells its shader: each number of shaders/glass.agsl, worked out once and said once. */
class CutTest {
    private val phone = Density(2.75f)
    private val glass = GlassLook()
    private val night = GlassLook(
        tint = "#101418", cover = 0.42f, frost = 0.6f, vivid = 1.1f, relief = 0.9f, rim = 1.3f, outline = 0.3f,
        bend = 0.7f, split = 0.12f, corner = 3.4f, shadow = "#000814", shade = 0.65f,
    )

    /** What a painter with no cuts would tell its shader at every draw, line for line. */
    private fun plainly(density: Density, look: GlassLook, pane: Pane, width: Float, height: Float): Told = with(density) {
        val shader = Told()
        val half = minOf(width, height) / 2f
        val radius = paneRadius(pane.radius.toPx(), half)
        // How much of the bevel of the pane there is: three tenths for a flat sheet, all of it from a relief of 0.75.
        val edge = 0.3f + 0.7f * (look.relief * pane.relief / 0.75f).coerceIn(0f, 1f)
        shader.two("size", width, height)
        shader.one("radius", radius)
        shader.one("corner", if (radius > half * 0.92f) 2f else look.corner)
        shader.one("bevel", (pane.bevel.toPx() * edge).coerceAtMost(half * 0.9f))
        shader.one("bend", (pane.bend.toPx() * edge).coerceAtMost(half * 1.4f) * look.bend * pane.relief.coerceAtMost(1f))
        shader.one("split", look.split)
        shader.one("frost", pane.frost ?: look.frost)
        shader.one("vivid", pane.vivid ?: look.vivid)
        shader.one("relief", look.relief * pane.relief)
        shader.one("rim", look.rim * (0.35f + 0.65f * pane.relief).coerceAtMost(1.2f))
        shader.one("outline", look.outline.coerceIn(0f, 1f))
        shader.one("line", 0.7.dp.toPx().coerceAtLeast(1.25f))
        val shade = look.shade.coerceIn(0f, 1f)
        shader.one("shadowSize", if (shade < 0.5f / 255f) 0f else pane.lift.toPx())
        shader.one("shadowDrop", pane.drop.toPx())
        val tint = pane.tint?.toArgb() ?: hexToArgb(look.tint) ?: 0
        shader.colour("tint", Color(tint).copy(alpha = (pane.cover ?: look.cover).coerceIn(0f, 1f)).toArgb())
        shader.colour("shadow", Color(hexToArgb(look.shadow) ?: 0).copy(alpha = shade).toArgb())
        shader
    }

    @Test
    fun `a cut tells the shader what a pane would tell it at every draw, to the last bit`() {
        val panes = listOf(
            Pane.Card,
            Pane.Bar,
            Pane.Icon,
            Pane.Pill,
            Pane.Pill.copy(radius = 22.dp, tint = Color(0xFF3D8BFF), cover = 0.94f),
            Pane.Card.copy(radius = 24.dp, bevel = 14.dp, relief = 0.4f),
            Pane.Card.copy(relief = 1.6f, cover = 1.4f),
            Pane.Icon.copy(radius = 500.dp),
            Pane.Card.copy(radius = 28.dp).toRead(0.3f),
            Pane.Pill.copy(frost = 0.2f),
            Pane.Bar.copy(vivid = 0.8f),
        )
        val sizes = listOf(300f to 200f, 173f to 173f, 96f to 34f, 12f to 400f, 1f to 1f, 1080f to 2400f)
        val looks = listOf(glass, night, glass.copy(relief = 0f), glass.copy(relief = 0.4f, outline = 1.7f), night.copy(relief = 2.1f))
        for (density in listOf(Density(1f), phone, Density(3.5f))) for (look in looks) for (pane in panes) for ((width, height) in sizes) {
            val what = "$pane in $look, $width by $height at ${density.density}"
            val cut = cutOf(density, look, pane, width, height)
            val told = Told().also { cut.send(it, null) }
            assertEquals(what, plainly(density, look, pane, width, height).holds, told.holds)
            assertEquals("each thing once: $what", told.holds.size, told.calls.size)
            assertEquals(what, width, cut.width, 0f)
            assertEquals(what, height, cut.height, 0f)
            // The rectangle the pane is drawn in has its shadow in it, all of it.
            val margin = with(density) { pane.lift.toPx() * 1.3f + pane.drop.toPx() }
            assertEquals(what, margin.toRawBits(), cut.margin.toRawBits())
        }
    }

    @Test
    fun `a pane to read on blurs all that is behind it and pushes none of its colours, whatever the theme`() {
        fun numbers(look: GlassLook, pane: Pane) = Told().also { cutOf(phone, look, pane, 300f, 200f).send(it, null) }.holds
        fun one(told: Map<String, List<Int>>, name: String) = Float.fromBits(told.getValue(name).single())
        for (look in listOf(glass, night)) {
            val read = numbers(look, Pane.Card.toRead(look.cover))
            assertEquals(1f, one(read, "frost"), 0f)
            assertEquals(1f, one(read, "vivid"), 0f)
            // Every other pane has the glass of its theme, as it always had.
            val plain = numbers(look, Pane.Card)
            assertEquals(look.frost, one(plain, "frost"), 0f)
            assertEquals(look.vivid, one(plain, "vivid"), 0f)
        }
        // It covers 78% at the least, and as much as the theme does if that is more: a slider moved to opaque stays so.
        assertEquals(Pane.READ, Pane.Card.toRead(0.3f).cover!!, 0f)
        assertEquals(0.78f, Pane.READ, 0f)
        assertEquals(0.9f, Pane.Card.toRead(0.9f).cover!!, 0f)
        // The rest of the pane is as it was.
        assertEquals(Pane.Card.copy(radius = 24.dp, bevel = 14.dp), Pane.Card.copy(radius = 24.dp, bevel = 14.dp).toRead(0.5f).copy(cover = null, frost = null, vivid = null))
        // And it is another cut: one made with the frost of the theme is not drawn in its place.
        val card = cutOf(phone, glass, Pane.Card, 300f, 200f)
        assertNotEquals(card, cutOf(phone, glass, Pane.Card.copy(frost = 1f), 300f, 200f))
        assertNotEquals(card, cutOf(phone, glass, Pane.Card.copy(vivid = 1f), 300f, 200f))
    }

    @Test
    fun `a pane in the list of the apps lets nothing sharp through, and is that of the theme in all the rest`() {
        fun numbers(look: GlassLook, pane: Pane) = Told().also { cutOf(phone, look, pane, 300f, 200f).send(it, null) }.holds
        for (look in listOf(glass, night)) {
            val (shelf, card) = numbers(look, Pane.Shelf) to numbers(look, Pane.Card)
            assertEquals(1f, Float.fromBits(shelf.getValue("frost").single()), 0f)
            assertEquals(card - "frost", shelf - "frost")
            // Nor does the collection that opens, on all of its way to the panel, which is one to read on.
            val panel = Pane.Card.copy(radius = 34.dp).toRead(look.cover)
            for (step in 0..100) assertEquals(1f, Float.fromBits(numbers(look, Pane.Shelf.towards(panel, step / 100f, look)).getValue("frost").single()), 0f)
        }
    }

    @Test
    fun `a sheet has a narrow edge, and the relief widens it up to the bevel of its pane`() {
        fun edge(relief: Float, pane: Pane = Pane.Card): Pair<Float, Float> {
            val told = Told().also { cutOf(Density(1f), glass.copy(relief = relief), pane, 600f, 400f).send(it, null) }.holds
            return Float.fromBits(told.getValue("bevel").single()) to Float.fromBits(told.getValue("bend").single())
        }
        // A card has a bevel of 20 and bends by 30: flat, it keeps three tenths of them.
        assertEquals(6f, edge(0f).first, 0.001f)
        assertEquals(9f, edge(0f).second, 0.001f)
        assertEquals(20f, edge(GlassLook.DEEP).first, 0.001f)
        assertEquals(30f, edge(GlassLook.DEEP).second, 0.001f)
        // Never wider than the pane says, however far the slider goes.
        assertEquals(edge(GlassLook.DEEP), edge(1.95f))
        val reliefs = listOf(0f, 0.06f, 0.12f, 0.3f, 0.5f, 0.74f)
        for ((less, more) in reliefs.zipWithNext()) {
            assertTrue("$less then $more", edge(less).first < edge(more).first && edge(less).second < edge(more).second)
        }
        // The sheets of myGlass keep under half of it, where a pane was all bevel before.
        assertTrue(edge(GlassLook().relief).first < 20f * 0.45f)
        // A pane that asks for less relief than the others has a narrower edge with the same glass.
        assertTrue(edge(0.3f, Pane.Card.copy(relief = 0.4f)).first < edge(0.3f).first)
    }

    @Test
    fun `a glass with no shadow draws none, and nothing around the pane`() {
        for (look in listOf(glass.copy(shade = 0f), night.copy(shade = -1f), glass.copy(shade = 0.001f))) {
            for (pane in listOf(Pane.Card, Pane.Bar, Pane.Icon, Pane.Pill)) {
                val cut = cutOf(phone, look, pane, 300f, 200f)
                val told = Told().also { cut.send(it, null) }.holds
                assertEquals(listOf(0f.toRawBits()), told["shadowSize"])
                assertEquals(0, told.getValue("shadow").single() ushr 24)
                // The pixel in which the outline of the pane fades out.
                assertEquals(1f, cut.margin, 0f)
            }
        }
        // The faintest shadow a screen can show is still one.
        val faint = cutOf(phone, glass.copy(shade = 0.004f), Pane.Card, 300f, 200f)
        assertEquals(26f * 2.75f * 1.3f + 8f * 2.75f, faint.margin, 0.001f)
    }

    @Test
    fun `the numbers of a card and of a capsule`() {
        val card = Told().also { cutOf(Density(3f), glass, Pane.Card, 300f, 200f).send(it, null) }.holds
        fun number(name: String) = Float.fromBits(card.getValue(name).single())
        assertEquals(listOf(300f.toRawBits(), 200f.toRawBits()), card["size"])
        assertEquals(90f, number("radius"), 0.001f)
        assertEquals(2.6f, number("corner"), 0.001f)
        // A thin sheet: of the 60 pixels of the bevel of a card, and of the 90 it bends by, it has four tenths.
        assertEquals(24.72f, number("bevel"), 0.001f)
        assertEquals(37.08f, number("bend"), 0.001f)
        assertEquals(0.12f, number("relief"), 0.001f)
        assertEquals(0.7f, number("rim"), 0.001f)
        assertEquals(0.08f, number("outline"), 0.001f)
        assertEquals(2.1f, number("line"), 0.001f)
        assertEquals(78f, number("shadowSize"), 0.001f)
        assertEquals(24f, number("shadowDrop"), 0.001f)
        // White that covers three tenths, and a shadow of a seventh of black.
        assertEquals(listOf(0x4DFFFFFF), card["tint"])
        assertEquals(listOf(0x24000000), card["shadow"])
        assertEquals(125.4f, cutOf(Density(3f), glass, Pane.Card, 300f, 200f).margin, 0.001f)
        // On a screen with few pixels the thread of light is still one that can be drawn.
        assertEquals(1.25f, Float.fromBits(Told().also { cutOf(Density(1f), glass, Pane.Card, 300f, 200f).send(it, null) }.holds.getValue("line").single()), 0f)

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
    fun `a flat tile ends where the shader ends the pane it is there for`() {
        val sizes = listOf(167f to 167f, 172f to 171f, 400f to 90f)
        // The icons in every shape that glass can have, a card, and a capsule.
        val radii = IconShape.entries.map { it.onGlass.radius!! }.distinct() + 0.05f
        for (corner in listOf(2.2f, 2.6f, 3.6f)) for ((width, height) in sizes) for (part in radii) {
            val radius = height * part
            val told = Told().also { cutOf(Density(1f), glass.copy(corner = corner), Pane.Icon.copy(radius = radius.dp), width, height).send(it, null) }.holds
            val r = Float.fromBits(told.getValue("radius").single())
            val curve = Float.fromBits(told.getValue("corner").single())
            val points = panePoints(width, height, radius, corner)
            for (i in points.indices step 2) {
                // As shaders/glass.agsl measures how far a point is from the edge.
                val x = abs(points[i] - width / 2f) - width / 2f + r
                val y = abs(points[i + 1] - height / 2f) - height / 2f + r
                val far = if (minOf(x, y) <= 0f) maxOf(x, y) - r else (x.pow(curve) + y.pow(curve)).pow(1f / curve) - r
                assertEquals("$width by $height, a corner of $corner and $part, at ${points[i]}, ${points[i + 1]}", 0f, far, 0.02f)
            }
        }
    }

    @Test
    fun `a pane on its way to another is each of the two at its end, to the last bit, and jumps nowhere between them`() {
        fun numbers(look: GlassLook, pane: Pane) = Told().also { cutOf(phone, look, pane, 296f, 94f).send(it, null) }.holds
        // The button of the Home that becomes the field of the search, and a closed folder that opens.
        for ((from, large) in listOf(Pane.Pill.copy(radius = 17.dp) to Pane.Pill.copy(radius = 100.dp), Pane.Icon to Pane.Card.copy(radius = 34.dp))) {
            // The colour of what is there to be read is that of the glass, or another where its text isn't read on that.
            for (look in listOf(glass, night)) for (tint in listOf(Color(hexToArgb(look.tint)!!), Color(0xFF3B4048))) {
                val to = large.toRead(look.cover).copy(tint = tint)
                assertEquals(numbers(look, from), numbers(look, from.towards(to, 0f, look)))
                assertEquals(numbers(look, to), numbers(look, from.towards(to, 1f, look)))
                var before = numbers(look, from)
                for (step in 1..200) {
                    val now = numbers(look, from.towards(to, step / 200f, look))
                    for ((name, bits) in now) for ((i, bit) in bits.withIndex()) {
                        val was = before.getValue(name)[i]
                        if (name == "tint") {
                            for (shift in listOf(0, 8, 16, 24)) assertEquals("$name at $step", (was ushr shift and 255).toFloat(), (bit ushr shift and 255).toFloat(), 3f)
                        } else {
                            // As round as it is high all the way: the 17 dp of the button are a quarter of a pixel less than half of it.
                            val whole = abs(Float.fromBits(numbers(look, to).getValue(name)[i]) - Float.fromBits(numbers(look, from).getValue(name)[i]))
                            assertEquals("$name at $step", Float.fromBits(was), Float.fromBits(bit), if (name == "radius") 0.25f else whole / 100f + 0.001f)
                        }
                    }
                    before = now
                }
                // A spring takes it a little past its end: its shape goes on with it, and its glass is that of the other.
                val past = from.towards(to, 1.03f, look)
                assertTrue(past.radius > to.radius)
                assertEquals(listOf(to.cover, to.frost, to.vivid, to.tint), listOf(past.cover, past.frost, past.vivid, past.tint))
            }
        }
    }

    @Test
    fun `the button of the search is a capsule all the way to its field, however high it gets`() {
        val field = Pane.Pill.copy(radius = 100.dp).toRead(night.cover)
        for (high in listOf(127f, 190f)) for (step in 0..100) {
            val now = 94f + (high - 94f) * step / 100
            val told = Told().also { cutOf(phone, night, Pane.Pill.copy(radius = 17.dp).towards(field, step / 100f, night), 600f, now).send(it, null) }.holds
            // The 17 dp of the button are a quarter of a pixel less than half of what it is drawn high.
            assertEquals("$step", now / 2, Float.fromBits(told.getValue("radius").single()), 0.251f)
            assertEquals("$step", listOf(2f.toRawBits()), told["corner"])
        }
    }

    @Test
    fun `after another cut only what differs is told`() {
        val card = cutOf(phone, glass, Pane.Card, 300f, 200f)
        val shader = Told().also { card.send(it, null) }
        assertEquals(16, shader.since().size)

        val taller = cutOf(phone, glass, Pane.Card, 300f, 260f)
        taller.send(shader, card)
        assertEquals(listOf("size"), shader.since())

        val icon = cutOf(phone, glass, Pane.Icon, 173f, 173f)
        icon.send(shader, taller)
        assertEquals(listOf("size", "radius", "bevel", "bend", "shadowSize", "shadowDrop"), shader.since())
        assertEquals("as if it had been told everything", Told().also { icon.send(it, null) }.holds, shader.holds)

        // Another theme changes the glass and not the pane: of the pane, only how much of its bevel that glass has.
        val atNight = cutOf(phone, night, Pane.Icon, 173f, 173f)
        atNight.send(shader, icon)
        assertEquals(listOf("corner", "bevel", "bend", "split", "frost", "vivid", "relief", "rim", "outline", "tint", "shadow"), shader.since())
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
