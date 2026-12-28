package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.home.nameScale
import io.github.sirionero.myglass.playing.Art
import io.github.sirionero.myglass.playing.Key
import io.github.sirionero.myglass.playing.Keys
import io.github.sirionero.myglass.playing.Lit
import io.github.sirionero.myglass.playing.PlayingLayout
import io.github.sirionero.myglass.playing.PlayingLayout.Form
import io.github.sirionero.myglass.playing.Words
import io.github.sirionero.myglass.playing.Written
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.coverRound
import io.github.sirionero.myglass.widget.playing
import io.github.sirionero.myglass.widget.roundIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where everything is in the part that shows what plays, as it was drawn, and in any size that somebody may give it. */
class PlayingLayoutTest {
    /** The three that were drawn, as large as they are on their pane: four cells by two, two by two, and four by one. */
    private val wide = PlayingLayout(329f, 183f)
    private val tall = PlayingLayout(142f, 183f)
    private val strip = PlayingLayout(329f, 69f)

    /** A text that takes so many lines, if it may. */
    private fun takes(lines: Int): (Int) -> Int = { most -> minOf(lines, most) }

    private fun PlayingLayout.song(title: Int, artist: Boolean = true) = write(Art.Cover, Keys.All, label = true, takes(title), takes(if (artist) 1 else 0))

    private fun close(what: String, wanted: Float, found: Float?) = assertEquals(what, wanted, checkNotNull(found) { what }, 0.4f)

    @Test
    fun `beside its cover it has the app, the song and three keys`() {
        assertEquals(Form.Wide, wide.form)
        assertEquals(Rect(0f, 0f, 183f, 183f), wide.cover)
        assertEquals(199f..329f, wide.across(Keys.All))
        val song = wide.song(title = 2)
        close("the app", 9.8f, song.label)
        close("the title", 34.8f, song.title)
        close("who plays it, under its second line", 34.8f + 41f, song.under)
        assertEquals(listOf(Key.Before, Key.Play, Key.After), wide.keys(Keys.All).map { it.key })
        assertEquals(listOf(210.5f, 264f, 317.5f), wide.keys(Keys.All).map { it.centre.x })
        assertEquals(setOf(168f), wide.keys(Keys.All).map { it.centre.y }.toSet())
        assertEquals(listOf(28f, 34f, 28f), wide.keys(Keys.All).map { it.side })
        assertEquals("three lines at the most", 3, wide.song(title = 9).titles)
    }

    @Test
    fun `under its cover the song rests at the bottom, and the key is beside the cover`() {
        assertEquals(Form.Tall, tall.form)
        assertEquals(Rect(0f, 0f, 102f, 102f), tall.cover)
        val one = tall.song(title = 1)
        val two = tall.song(title = 2)
        assertNull(two.label)
        for (song in listOf(one, two)) close("who plays it", 183f - 3.6f, song.under)
        close("a title of one line is right over it", 183f - 24.1f, one.title)
        close("one of two begins higher", 183f - 44.6f, two.title)
        close("alone, it rests there itself", 183f - 3.6f, tall.song(title = 1, artist = false).title)
        assertEquals(2, tall.song(title = 9).titles)
        val key = tall.keys(Keys.All).single()
        assertEquals(Key.Play, key.key)
        assertEquals(Offset(129f, 51f), key.centre)
    }

    @Test
    fun `in a strip all is on one line, around its middle`() {
        assertEquals(Form.Strip, strip.form)
        assertEquals(Rect(0f, 0f, 69f, 69f), strip.cover)
        // Twelve after the cover, and twenty-four before the key.
        assertEquals(81f..237f, strip.across(Keys.All))
        val song = strip.song(title = 5)
        assertEquals(1, song.titles)
        close("the title", 34.5f - 4.2f, song.title)
        close("who plays it", 34.5f + 15.6f, song.under)
        close("alone, the capitals of the title are around the middle", 34.5f + 5.8f, strip.song(title = 1, artist = false).title)
        assertEquals(listOf(Key.Play to Offset(261f, 34.5f), Key.After to Offset(309f, 34.5f)), strip.keys(Keys.All).map { it.key to it.centre })
        assertEquals("the only one there is", Offset(309f, 34.5f), strip.keys(Keys.Play).single().centre)
    }

    @Test
    fun `what it says in place of a song is where a song would be`() {
        // In a strip around its middle, and all of its width without keys.
        val asks = strip.write(Art.Note, Keys.None, label = false, takes(1), takes(2))
        assertEquals(1 to 2, asks.titles to asks.unders)
        close("the title", 34.5f + 5.8f - 19f, asks.title)
        close("what there is to do", 34.5f + 5.8f + 1f, asks.under)
        assertEquals(81f..329f, strip.across(Keys.None))
        // At the bottom of a tall one: two lines of what it is, and four of what there is to do.
        val whole = tall.write(Art.Note, Keys.None, label = false, takes(2), takes(4))
        assertEquals(2 to 4, whole.titles to whole.unders)
        close("the last line", 183f - 3.6f, whole.under + 3 * PlayingLayout.LINE)
        assertTrue(whole.title > tall.note(alone = true).bottom)
        // The note is in the middle of its square in a strip, and with its line over that of the words elsewhere.
        assertEquals(strip.cover.center, strip.note(alone = true).center)
        assertEquals(Offset(16f, 16f), tall.note(alone = true).center)
        assertEquals(Rect(0f, 0f, 64f, 64f), tall.icon)
        assertEquals(60f, strip.icon.width, 0.01f)
        // With nothing beside it, neither words nor a key, it is in the middle of all.
        val short = PlayingLayout(142f, 69f)
        assertEquals(Offset(71f, 34.5f), short.note(alone = true).center)
        assertEquals("a key is beside it", short.cover.center, short.note(alone = false).center)
    }

    @Test
    fun `in a strip of three cells what it says without a song is there to its end`() {
        // On its pane, and right on the wallpaper, where the letters are as much larger.
        for (three in listOf(PlayingLayout(235.6f, 69f), PlayingLayout(251.6f, 85f, 1.17f))) {
            assertEquals(Form.Strip, three.form)
            val times = three.letters
            // «Android non lo / permette ancora: / tocca per chiederlo.»
            val asks = three.write(Art.Note, Keys.None, label = false, takes(1), takes(3))
            assertEquals(1 to 3, asks.titles to asks.unders)
            close("around the middle", three.high / 2, (asks.title - 11.6f * times + asks.under + 2 * PlayingLayout.LINE * times) / 2)
            // «Niente in / riproduzione», and which app it was.
            val nothing = three.write(Art.Icon, Keys.Play, label = false, takes(2), takes(1))
            assertEquals(2 to 1, nothing.titles to nothing.unders)
            close("under its second line", nothing.title + (PlayingLayout.STEP + 20f) * times, nothing.under)
            // That word is 98.4 wide, and ends before the sign, which begins 4 before its middle.
            val room = checkNotNull(three.across(Keys.Play))
            assertTrue("$room", room.endInclusive - room.start >= 98.5f * times)
            assertTrue("$room", room.endInclusive <= three.keys(Keys.Play).single().centre.x - 4f - 8f)
            // A song has one line of each there too.
            assertEquals(1 to 1, three.song(title = 2).run { titles to unders })
        }
        // As large as letters are on the Home, the name of the app is there too.
        assertEquals(2 to 1, PlayingLayout(235.6f, 69f, 1.3f).write(Art.Icon, Keys.Play, label = false, takes(2), takes(1)).run { titles to unders })
    }

    @Test
    fun `a song without a cover has its words beside the icon of its app, and the rest where it is`() {
        fun PlayingLayout.bare(title: Int) = write(Art.Icon, Keys.Bare, label = true, takes(title), takes(1))
        // The icon and sixteen more, and on to the end; as high as they are beside a cover, and over the same keys.
        val nude = PlayingLayout(345f, 199f, 215f / 183f)
        for (layout in listOf(wide, nude)) {
            assertEquals(80f..layout.wide, layout.across(Keys.Bare))
            for (title in 1..3) assertEquals(layout.song(title), layout.bare(title))
            assertEquals(layout.keys(Keys.All), layout.keys(Keys.Bare))
        }
        // Two cells by two on a pane, and three by two on the wallpaper: only the key is elsewhere, in line with the icon as when nothing plays.
        for (layout in listOf(tall, PlayingLayout(251.6f, 199f, 215f / 183f))) {
            assertEquals(Form.Tall, layout.form)
            assertEquals(layout.across(Keys.All), layout.across(Keys.Bare))
            for (title in 1..2) assertEquals(layout.song(title), layout.bare(title))
            assertEquals(Offset(layout.wide - 13f, 32f), layout.keys(Keys.Bare).single().centre)
            assertEquals(layout.keys(Keys.Play), layout.keys(Keys.Bare))
        }
        // A strip of any length, a large one and the cover alone are as they are with one.
        for (layout in listOf(strip, PlayingLayout(235.6f, 69f), PlayingLayout(142f, 69f), PlayingLayout(235.6f, 298f), PlayingLayout(48f, 69f))) {
            assertEquals("${layout.form}", layout.across(Keys.All), layout.across(Keys.Bare))
            assertEquals("${layout.form}", layout.song(title = 2), layout.bare(title = 2))
            assertEquals("${layout.form}", layout.keys(Keys.All), layout.keys(Keys.Bare))
        }
    }

    @Test
    fun `what is in the same place with a cover and without doesn't fade into itself`() {
        val words = Words("Player", "A light left on", "Velvet Quartet", Art.Icon, Keys.All)
        val keys = Lit(Keys.All, setOf(Key.Play), plays = true)
        // The words of a wide one go elsewhere, and so does the key of a tall one.
        for ((layout, still) in listOf(wide to (false to true), tall to (true to false), strip to (true to true), PlayingLayout(329f, 298f) to (true to true))) {
            assertEquals("${layout.form}: the words", still.first, words.same(words.copy(which = Keys.Bare), layout))
            assertEquals("${layout.form}: the keys", still.second, keys.same(keys.copy(which = Keys.Bare), layout))
            // Something else is written there, or another sign.
            for (other in listOf(words.copy(title = "The last tram"), words.copy(label = null), words.copy(under = null))) assertFalse(words.same(other, layout))
            for (other in listOf(keys.copy(plays = false), keys.copy(lit = emptySet()))) assertFalse(keys.same(other, layout))
        }
    }

    @Test
    fun `without a song the icon is in its corner, the key in the other, and the words under them, however wide it is`() {
        val large = PlayingLayout(329f, 298f)
        for (layout in listOf(wide, tall, large)) {
            val key = layout.keys(Keys.Play).single()
            assertEquals(Key.Play, key.key)
            assertEquals("${layout.form}: beside the icon", Offset(layout.wide - 13f, 32f), key.centre)
            for (which in listOf(Keys.Play, Keys.None)) assertEquals(0f..layout.wide, layout.across(which))
            val says = layout.write(Art.Icon, Keys.Play, label = false, takes(1), takes(1))
            assertNull(says.label)
            close("${layout.form}: its last line", layout.high - 3.6f, says.under)
            close("${layout.form}: and the one over it", layout.high - 24.1f, says.title)
        }
        // One whose cover may still come has everything where it will be then.
        assertEquals(wide.song(title = 2), wide.write(Art.Icon, Keys.All, label = true, takes(2), takes(1)))
        assertEquals(large.song(title = 2), large.write(Art.Icon, Keys.All, label = true, takes(2), takes(1)))
        // Where it is too low for the words to be under the icon they are beside it, and the key is where that of a song is.
        val low = PlayingLayout(329f, 100f)
        assertEquals(Form.Wide, low.form)
        for (which in listOf(Keys.Bare, Keys.Play, Keys.None)) assertEquals("$which", 80f..329f, low.across(which))
        assertEquals(low.keys(Keys.All)[1], low.keys(Keys.Play).single())
    }

    @Test
    fun `who plays it has one line, whatever is written there, and the title all the others`() {
        for (layout in listOf(wide, tall, strip, PlayingLayout(329f, 298f), PlayingLayout(158f, 298f))) {
            val said = layout.write(Art.Cover, Keys.All, label = true, takes(9), takes(9))
            assertEquals("${layout.form}", 1, said.unders)
            assertEquals("${layout.form}", mapOf(Form.Wide to 3, Form.Tall to 2, Form.Large to 2, Form.Strip to 1)[layout.form], said.titles)
        }
    }

    @Test
    fun `a large one has the cover on top, and all the keys under the words`() {
        // Three cells by three, four by three and four by four, on their pane.
        for ((w, h, side) in listOf(Triple(235.6f, 298f, 180f), Triple(329f, 298f, 180f), Triple(329f, 413f, 295f))) {
            val large = PlayingLayout(w, h)
            assertEquals(Form.Large, large.form)
            assertEquals(side, large.cover.width, 0.1f)
            assertEquals(3, large.keys(Keys.All).size)
            assertEquals(2, large.song(title = 2).titles)
        }
        // Three by two has no room for that: the cover would be smaller than under the words alone.
        assertEquals(Form.Tall, PlayingLayout(235.6f, 183f).form)
    }

    @Test
    fun `where there is hardly any room it is the cover, or the cover and a key`() {
        for ((w, h) in listOf(48f to 69f, 48f to 183f, 104f to 151f, 300f to 30f)) {
            val small = PlayingLayout(w, h)
            assertEquals("$w by $h", Form.Cover, small.form)
            assertEquals(minOf(w, h), small.cover.width, 0.01f)
            // At the top, where the widgets beside it begin, and in the middle across.
            assertEquals("$w by $h", 0f, small.cover.top, 0f)
            assertEquals("$w by $h", w / 2, small.cover.center.x, 0.01f)
            assertNull(small.across(Keys.All))
            assertTrue(small.grounds().words.isEmpty())
        }
        // One cell has no key; one cell wide and two high, the one that plays under the cover, as low as the row of a large one.
        assertTrue(PlayingLayout(48f, 69f).keys(Keys.All).isEmpty())
        assertTrue(PlayingLayout(104f, 151f).keys(Keys.All).isEmpty())
        for (which in listOf(Keys.All, Keys.Bare, Keys.Play)) {
            val key = PlayingLayout(48f, 183f).keys(which).single()
            assertEquals(Key.Play, key.key)
            assertEquals(Offset(24f, 183f - 15f), key.centre)
            assertEquals(34f, key.side, 0f)
        }
        assertTrue(PlayingLayout(48f, 183f).keys(Keys.None).isEmpty())
        assertEquals(Key.Play, PlayingLayout(48f, 183f).key(Offset(24f, 170f), Keys.Play))
        assertTrue("it is under the cover", PlayingLayout(48f, 183f).let { it.keys(Keys.All).single().centre.y - 17f >= it.cover.bottom + 40f })
        val short = PlayingLayout(142f, 69f)
        assertEquals(Form.Strip, short.form)
        assertNull("no room for a title", short.across(Keys.All))
        assertEquals(listOf(Key.Play), short.keys(Keys.All).map { it.key })
        val three = PlayingLayout(235.6f, 69f)
        assertEquals("room for a title, if there is one key", listOf(Key.Play), three.keys(Keys.All).map { it.key })
        assertNotNull(three.across(Keys.All))
        // The lowest line of a Home of eight, on its pane.
        assertEquals(Form.Strip, PlayingLayout(329f, 40f).form)
    }

    @Test
    fun `a finger has forty-eight of each key, and of two that are near the nearest`() {
        for (layout in listOf(wide, tall, strip, PlayingLayout(329f, 298f))) for (which in listOf(Keys.All, Keys.Bare)) for (key in layout.keys(which)) {
            assertEquals(key.key, layout.key(key.centre, which))
            assertEquals("what is not there has no answer", null, layout.key(key.centre, Keys.None))
            for (way in listOf(Offset(0f, 23.9f), Offset(0f, -23.9f))) assertEquals(key.key, layout.key(key.centre + way, which))
            assertNull(layout.key(key.centre + Offset(0f, -24.5f), which))
        }
        val (before, play, after) = wide.keys(Keys.All)
        assertEquals(Key.Before, wide.key(before.centre + Offset(23f, 0f), Keys.All))
        assertEquals(Key.Play, wide.key(play.centre + Offset(-23f, 0f), Keys.All))
        assertEquals("out of the part, where the pane goes on", Key.After, wide.key(after.centre + Offset(23.5f, 16f), Keys.All))
        val narrow = PlayingLayout(311f, 183f).keys(Keys.All)
        assertTrue("less than a finger apart", narrow[1].centre.x - narrow[0].centre.x < PlayingLayout.FINGER)
        assertEquals(Key.Before, PlayingLayout(311f, 183f).key(narrow[0].centre + Offset(21f, 0f), Keys.All))
        assertEquals(Key.Play, PlayingLayout(311f, 183f).key(narrow[1].centre + Offset(-21f, 0f), Keys.All))
        assertNull("the cover opens the app", wide.key(wide.cover.center, Keys.All))
    }

    /** What is drawn of a line that rests here: its capitals, and what goes under it. */
    private fun line(base: Float, times: Float) = base - 11.6f * times..base + 3.6f * times

    private infix fun ClosedFloatingPointRange<Float>.over(other: ClosedFloatingPointRange<Float>) = start < other.endInclusive - 0.01f && other.start < endInclusive - 0.01f

    private fun Written.lines(times: Float): List<ClosedFloatingPointRange<Float>> = listOfNotNull(label?.let { line(it, times * 0.75f) }) +
        List(titles) { line(title + it * PlayingLayout.STEP * times, times) } + List(unders) { line(under + it * PlayingLayout.LINE * times, times * 0.84f) }

    /** The words are put together only for one that is wrong: there are many. */
    private inline fun sure(right: Boolean, what: () -> String) = if (right) Unit else throw AssertionError(what())

    @Test
    fun `in no size and with no letters does anything lie on something else, or out of it`() {
        var seen = 0
        for (w in 40..400 step 8) for (h in 24..640 step 8) for (times in listOf(1f, 1.17f, 1.53f)) {
            val layout = PlayingLayout(w.toFloat(), h.toFloat(), times)
            fun where() = "$w by $h at $times, ${layout.form}"
            fun Rect.inside(what: String, more: Float = 0.01f) =
                sure(left >= -more && top >= -more && right <= w + more && bottom <= h + more) { "${where()}: $what $this" }
            layout.cover.inside("the cover")
            layout.icon.inside("the icon")
            sure(layout.icon.width <= layout.cover.width + 0.01f) { "${where()}: ${layout.icon} on ${layout.cover}" }
            sure(layout.cover.width >= minOf(w, h, 48) - 0.01f) { "${where()}: ${layout.cover}" }
            // A song, with its cover, before it comes, or without any; the app that can go on; and what there is to say where there is neither.
            for ((which, arts) in listOf(Keys.All to Art.entries, Keys.Bare to listOf(Art.Icon, Art.Note), Keys.Play to listOf(Art.Icon), Keys.None to listOf(Art.Note))) {
                val keys = layout.keys(which)
                // There is a cover only with a song that has one.
                val face = if (which == Keys.All) layout.cover else layout.icon
                for (key in keys) {
                    // A sign is narrower than its square.
                    Rect(key.centre, key.side / 2).inside("${key.key}", 4.1f)
                    sure(!Rect(key.centre, key.side / 2 - 5f).overlaps(face)) { "${where()}: ${key.key} on $face" }
                }
                keys.zipWithNext { a, b -> sure(b.centre.x - a.centre.x >= 44f) { "${where()}: $a and $b" } }
                val across = layout.across(which) ?: continue
                sure(across.endInclusive <= w + 0.01f && across.endInclusive - across.start >= 72f) { "${where()}: $across" }
                // What there is to do where it isn't allowed is whole, or not there.
                for (art in arts) for (title in 1..4) for (under in 0..5) for (whole in listOf(false, which == Keys.None).distinct()) {
                    val said = layout.write(art, which, label = which.song, takes(title), takes(under), whole)
                    sure(said.titles in 1..title && said.unders in 0..under) { "${where()}: $said" }
                    sure(!whole || said.unders == under || said.unders == 0) { "${where()}: $said is cut" }
                    val lines = said.lines(times)
                    val box = when (art) {
                        Art.Cover -> layout.cover
                        Art.Icon -> layout.icon
                        Art.Note -> layout.note(which == Keys.None)
                    }
                    val spills = if (layout.form == Form.Strip) 6f else 0.1f
                    for (line in lines) {
                        sure(line.start >= -spills && line.endInclusive <= h + spills) { "${where()}: $said goes out" }
                        // Where the words have the place of the note, it isn't there.
                        sure(!said.noted || across.start >= box.right || line.start >= box.bottom + 7.9f) { "${where()}: $said is on what is over it, ${box.bottom}" }
                        for (key in keys) if (across.endInclusive > key.centre.x - key.side / 2 && across.start < key.centre.x + key.side / 2) {
                            sure(!(line over key.centre.y - key.side / 2 + 5f..key.centre.y + key.side / 2 - 5f)) { "${where()}: $said is on ${key.key}" }
                        }
                    }
                    lines.zipWithNext { a, b -> sure(a.endInclusive <= b.start + 1.5f * times) { "${where()}: $said is on itself" } }
                    seen++
                }
            }
        }
        assertTrue("$seen", seen > 100_000)
    }

    @Test
    fun `larger letters have fewer lines, and never less than a title`() {
        for (layout in listOf(329f to 183f, 142f to 183f, 329f to 69f, 329f to 126f, 235.6f to 298f)) {
            var before = 9
            for (times in listOf(1f, 1.17f, 1.3f, 1.53f)) {
                val said = PlayingLayout(layout.first, layout.second, times).song(title = 3)
                val lines = said.titles + said.unders + if (said.label == null) 0 else 1
                assertTrue("$layout at $times", said.titles >= 1 && lines <= before)
                before = lines
            }
        }
        // Without room for all that there is to say, what there is to do stays longer than what it is about.
        val large = tall.let { PlayingLayout(it.wide, it.high, 1.3f) }.write(Art.Note, Keys.None, label = false, takes(2), takes(4))
        assertEquals(1 to 4, large.titles to large.unders)
    }

    /** What there is to do where it isn't allowed: cut, it would lose the very thing to do, as «tocca per chied…» did. */
    @Test
    fun `what there is to do is whole or not there, and has the place of the note where it has no room under it`() {
        // Four cells by two right on the wallpaper of a screen 320 wide, at 200%: «Android non lo permette / ancora: tocca per /
        // chiederlo.» has room for two lines under the note, and for all three in its place.
        val large = PlayingLayout(253f, 132f, 1.3f * 215f / 183f)
        val times = large.letters
        assertEquals(Form.Tall, large.form)
        assertEquals("cut, as what isn't to be whole", 1 to 2, large.write(Art.Note, Keys.None, label = false, takes(1), takes(3)).run { titles to unders })
        val whole = large.write(Art.Note, Keys.None, label = false, takes(1), takes(3), whole = true)
        assertEquals(1 to 3, whole.titles to whole.unders)
        assertFalse("the note isn't there", whole.noted)
        close("the last line rests where it does under the note", 132f - 3.6f * times, whole.under + 2 * PlayingLayout.LINE * times)
        assertTrue("and the title is under the top", whole.title - 11.6f * times >= 0f)
        // Where it has room under the note, the note is there; where it has none even in its place, the title is alone under it.
        assertTrue(tall.write(Art.Note, Keys.None, label = false, takes(1), takes(3), whole = true).run { noted && unders == 3 })
        val alone = large.write(Art.Note, Keys.None, label = false, takes(1), takes(5), whole = true)
        assertEquals(1 to 0, alone.titles to alone.unders)
        assertTrue(alone.noted)
        // In a strip the note is beside the words: all the lines, or none.
        val strip = PlayingLayout(329f, 69f, 1.3f)
        for (lines in 1..4) {
            val said = strip.write(Art.Note, Keys.None, label = false, takes(1), takes(lines), whole = true)
            assertTrue("$lines: $said", said.noted && (said.unders == lines || said.unders == 0))
        }
        assertEquals("three of them have no room there", 0, strip.write(Art.Note, Keys.None, label = false, takes(1), takes(3), whole = true).unders)
    }

    @Test
    fun `the wallpaper that is looked at is the one behind any song`() {
        val three = listOf(PlayingLayout(235.6f, 69f), PlayingLayout(251.6f, 85f, 1.17f))
        for (layout in listOf(wide, tall, strip, PlayingLayout(345f, 199f, 1.17f), PlayingLayout(158f, 199f, 1.17f), PlayingLayout(345f, 85f, 1.17f), PlayingLayout(329f, 298f)) + three) {
            val grounds = layout.grounds()
            val times = layout.letters
            val (words, silent) = grounds.words
            for (title in 1..3) for (artist in listOf(true, false)) {
                val said = layout.song(title, artist)
                for (line in said.copy(label = null).lines(times)) assertTrue("${layout.form}: $line of $words", line.start >= words.top - 0.1f && line.endInclusive <= words.bottom + 0.1f)
            }
            assertEquals(layout.form == Form.Wide, grounds.label != null)
            for (which in listOf(Keys.All, Keys.Bare)) {
                val across = checkNotNull(layout.across(which))
                for (place in listOfNotNull(words, grounds.label)) assertTrue("${layout.form}, $which: $across of $place", across.start >= place.left && across.endInclusive <= place.right)
                for (key in layout.keys(which)) assertTrue("${layout.form}, $which", grounds.signs.any { it.contains(key.centre) })
            }
            // Behind a cover it is only where the words go without one, from right beside the icon.
            if (layout.form == Form.Wide) assertEquals(80f, words.left, 0.01f) else assertFalse(words.overlaps(layout.cover))
            assertFalse("the keys are never on it", grounds.signs.first().overlaps(layout.cover))
            // And what there is without a song, which in some is somewhere else: what is not allowed, the name of an app, its key and a note.
            val room = checkNotNull(layout.across(Keys.None)).run { endInclusive - start }
            val (one, four) = if (room >= 208f * times) 1 to 2 else 2 to 4
            for (title in 1..one) for (under in 0..four) for (which in listOf(Keys.None, Keys.Play)) for (whole in listOf(false, which == Keys.None).distinct()) {
                val said = layout.write(Art.Note, which, label = false, takes(title), takes(under), whole)
                val across = checkNotNull(layout.across(which))
                assertTrue(across.start >= silent.left && across.endInclusive <= silent.right)
                for (line in said.lines(times)) assertTrue("${layout.form}: $line of $silent", line.start >= silent.top - 0.1f && line.endInclusive <= silent.bottom + 0.1f)
            }
            for (sign in listOf(layout.keys(Keys.Play).single().centre, layout.note(alone = true).center)) assertTrue(grounds.signs.any { it.contains(sign) })
        }
        // One cell has nothing but a note, and that only without a song.
        assertEquals(1, PlayingLayout(48f, 69f).grounds().signs.size)
    }

    @Test
    fun `in any size all that is ever written is where the wallpaper was looked at`() {
        for (w in 120..400 step 10) for (h in 36..480 step 6) for (times in listOf(1f, 1.17f, 1.53f)) {
            val layout = PlayingLayout(w.toFloat(), h.toFloat(), times)
            val looked = layout.grounds().words
            for (which in Keys.entries) {
                val across = layout.across(which) ?: continue
                val roomy = checkNotNull(layout.across(Keys.None)).run { endInclusive - start } >= 208f * times
                val (one, four) = if (which.song) 3 to 1 else if (roomy) 1 to 2 else 2 to 4
                for (title in 1..one) for (under in 0..four) for (whole in listOf(false, which == Keys.None).distinct()) {
                    val said = layout.write(if (which == Keys.All) Art.Cover else Art.Note, which, label = which.song, takes(title), takes(under), whole).copy(label = null)
                    val lines = said.lines(times)
                    val box = Rect(across.start, lines.minOf { it.start }, across.endInclusive, lines.maxOf { it.endInclusive })
                    sure(looked.any { it.left <= box.left && it.top <= box.top + 0.1f && it.right >= box.right && it.bottom >= box.bottom - 0.1f }) {
                        "$w by $h at $times, ${layout.form}: $box of $looked"
                    }
                }
            }
        }
    }

    /** Four cells by two are 361 by 215, inside the room that there is around a widget, and 329 by 183 are left on a pane that comes. */
    @Test
    fun `on a pane it is laid out as it was drawn, and right on the wallpaper it is as much larger as anything else in a widget`() {
        val all = Part(PartKind.Playing, 0f, 0f, 1f, 1f)
        val base = Base(ground = Ground.Auto)
        val pane = base.playing(all, Size(329f, 183f), Stand(came = true), phone = 1f)
        assertEquals(Offset.Zero, pane.at)
        assertEquals(listOf(329f, 183f, 1f), pane.layout.run { listOf(wide, high, letters) })

        val bare = base.playing(all, Size(361f, 215f), Stand(), phone = 1f)
        assertEquals("in line with the icons", Offset(8f, 8f), bare.at)
        assertEquals(listOf(345f, 199f, 215f / 183f), bare.layout.run { listOf(wide, high, letters) })

        // On a glass of its own it keeps as far from its edge, which its file doesn't do by itself. Taken away, it is on the wallpaper.
        val own = Base(ground = Ground.Glass)
        assertEquals(Offset(16f, 16f), own.playing(all, Size(361f, 215f), Stand(), phone = 1f).at)
        assertEquals(329f, own.playing(all, Size(361f, 215f), Stand(), phone = 1f).layout.wide)
        // Over a photo that glass is made of the veil of the Home, which is a pane that came: it is as far from its edge as before.
        for (ground in listOf(Ground.Glass, Ground.Colour)) {
            val veiled = Base(ground = ground).playing(all, Size(361f, 215f), Stand(came = true, inked = true), phone = 1f)
            assertEquals("$ground", Offset(16f, 16f), veiled.at)
            assertEquals("$ground", listOf(329f, 183f, 1f), veiled.layout.run { listOf(wide, high, letters) })
        }
        assertEquals(Offset(8f, 8f), own.playing(all, Size(361f, 215f), Stand(bare = true), phone = 1f).at)
    }

    /** The page of the widgets shows one with no pane through a window, which moves its parts in as a pane that comes does: 4×2 leaves 330 by 186 there. */
    @Test
    fun `in the window of the page of the widgets it is laid out as on a pane`() {
        val all = Part(PartKind.Playing, 0f, 0f, 1f, 1f)
        for (stand in listOf(Stand(), Stand(bare = true))) {
            val shown = Base(ground = Ground.Auto).playing(all, Size(330f, 186f), stand, phone = 1f, framed = true)
            assertEquals("not as far in again", Offset.Zero, shown.at)
            assertEquals("nor larger", listOf(330f, 186f, 1f), shown.layout.run { listOf(wide, high, letters) })
            assertEquals("the cover in the corner of the room in the window", Rect(0f, 0f, 186f, 186f), shown.layout.cover)
        }
    }

    @Test
    fun `it is as large as its box where that is away from the edge, and written as much larger as the names of the apps`() {
        val base = Base(ground = Ground.Auto)
        val inner = base.playing(Part(PartKind.Playing, 0.5f, 0.25f, 0.4f, 0.5f), Size(400f, 200f), Stand(), phone = 1f)
        assertEquals(Offset(200f, 50f), inner.at)
        assertEquals(listOf(160f, 100f), inner.layout.run { listOf(wide, high) })
        for (phone in listOf(0.85f, 1f, 1.3f, 2f)) {
            val laid = base.playing(Part(PartKind.Playing, 0f, 0f, 1f, 1f), Size(329f, 183f), Stand(came = true), phone)
            assertEquals("$phone", nameScale(phone), laid.layout.letters, 0.001f)
        }
        // A box with nothing in it is no reason to fall.
        assertEquals(Form.Cover, base.playing(Part(PartKind.Playing, 0.99f, 0.99f, 0.01f, 0.01f), Size(20f, 10f), Stand(), phone = 1f).layout.form)
    }

    @Test
    fun `a cover has a curve beside that of its pane, and right on the wallpaper that of an icon as large`() {
        val base = Base(ground = Ground.Auto)
        // On a pane it is sixteen further in than that: two cells and more, of a pane of 30; and one cell of the usual grid, of 20.
        assertEquals(14f, coverRound(183f, paned = true, round = base.roundIn(329f)), 0f)
        assertEquals(4f, coverRound(48f, paned = true, round = base.roundIn(80f)), 0f)
        // With six columns that would be less than nothing: it is a little round all the same.
        assertEquals(4f, coverRound(29f, paned = true, round = base.roundIn(48.4f)), 0f)
        // One that has a curve of its own chosen, as round as that.
        assertEquals(44f, coverRound(183f, paned = true, round = 60f), 0f)
        // Right on the wallpaper, as round as an icon so large, and never rounder than on the pane of two cells.
        assertEquals(14f, coverRound(183f, paned = false, round = 30f), 0f)
        assertEquals(14f, coverRound(49.5f, paned = false, round = 30f), 0f)
        assertEquals(12.8f, coverRound(45.2f, paned = false, round = 30f), 0.01f)
        assertEquals(9.2f, coverRound(32.5f, paned = false, round = 30f), 0.01f)
    }
}
