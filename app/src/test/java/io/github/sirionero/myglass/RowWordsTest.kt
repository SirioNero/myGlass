package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Asks
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.PhonePage
import io.github.sirionero.myglass.search.Store
import io.github.sirionero.myglass.search.Tags
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.WebSearch
import io.github.sirionero.myglass.search.saysWhatItDoes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows whose words say what a touch on them does: with the largest letters too, those are never cut. */
class RowWordsTest {
    private val download = Folder("external_primary", "Download/")

    @Test
    fun `what myGlass says it does is never cut, and the names of people, files and pages are`() {
        val store = Store("org.fdroid.fdroid", "F-Droid", Asks.Yes, pages = true)
        val doing = listOf(
            Found.Web("monte bianco"),
            Found.Web("monte bianco", WebSearch("org.mozilla.firefox", "Firefox", asks = true)),
            Found.FromWeb("monte bianco"),
            Found.InStore("monte bianco", store),
            Found.Call("333 1234567"),
            Found.Sum("12×12", "144", "144"),
            Found.Space,
            Found.NoCalendar(null),
        )
        for (one in doing) assertTrue("$one", one.saysWhatItDoes)
        val song = Tags().song("monte.mp3", download, "Monte bianco", "Zufoli", null)
        val named = listOf(
            Found.Document(Filed(1, "Monte bianco.pdf", download, "application/pdf", 0)),
            Found.Tune(Filed(2, "monte.mp3", download, "audio/mpeg", 0, 2, song), song),
            Found.Page(PhonePage.Wifi),
            Found.Human(Person(3, "key", "Bianca Monti", null, null, listOf("333 1234567"), null)),
            Found.OfHouse(Thing("light.monte", "Luce monte", ThingKind.Light, how = How.On)),
            Found.Somebody(Thing("person.bianca", "Bianca", ThingKind.Person, how = How.Home), null),
        )
        for (one in named) assertFalse("$one", one.saysWhatItDoes)
    }
}
