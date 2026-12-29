package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.spoken
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/**
 * The sentences of the head of the voice exactly as the recognitions write them, with their capitals, their final signs and their
 * apostrophes, from the ears to what the search understands: what the field keeps of them ([spoken], Hearing.kt), and what the head
 * makes of that (search/Errand.kt, with [said] of ErrandTest). On Monday 28 December 2026, at ten in the evening in Rome
 * ([ERRAND_AT]); the names are made up. What only looks like one of them has no card, and what Whisper writes of the silence is not
 * even in the field. The phrases as a hand types them are in ErrandPhrasesTest.
 */
class HeardPhrasesTest {
    /** What the field has of what the ears [wrote], or null for nothing, and what the head understands of it: «-» for nothing. */
    private fun heard(wrote: String, locale: Locale): Pair<String?, String> = spoken(listOf(wrote)).let { field -> field to (field?.let { errandAt(it, locale = locale) }).said() }

    /**
     * Each sentence as the ears wrote it, with what the field is to have and the card that the head is to give. Those that the head
     * doesn't take yet are in [notYet], for whoever has the head: they must have no card, or that one, and never another.
     */
    private fun check(locale: Locale, vararg phrases: Triple<String, String?, String>, notYet: Set<String> = emptySet()) {
        val wrong = phrases.mapNotNull { (wrote, field, card) ->
            val (kept, gave) = heard(wrote, locale)
            when {
                kept != field -> "«$wrote»: the field has ${kept?.let { "«$it»" }}, not ${field?.let { "«$it»" }}"
                gave == card -> null
                wrote in notYet && gave == "-" -> null.also { println("heard: «$wrote» has no card yet, and is to have $card") }
                else -> "«$wrote»: $gave, not $card"
            }
        }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test
    fun `the four sentences, as the recognitions write them in Italian, have their card`() = check(
        Locale.ITALY,
        Triple("Accendi la luce della veranda.", "Accendi la luce della veranda", "On luce della veranda"),
        Triple("Dov'è Ada?", "Dov'è Ada?", "where Ada"),
        Triple("Dov’è Ada?", "Dov’è Ada?", "where Ada"),
        Triple("Dovè Ada?", "Dovè Ada?", "where Ada"),
        Triple("Dov'e' Ada?", "Dov'e' Ada?", "where Ada"),
        Triple("Sveglia alle 7:30.", "Sveglia alle 7:30", "alarm 2026-12-29 07:30"),
        Triple("Sveglia alle 7.30.", "Sveglia alle 7.30", "alarm 2026-12-29 07:30"),
        Triple("Sveglia alle sette e trenta.", "Sveglia alle sette e trenta", "alarm 2026-12-29 07:30"),
        Triple("Attiva un timer di cinque minuti.", "Attiva un timer di cinque minuti", "timer 300"),
        Triple("Attiva un timer di 5 minuti.", "Attiva un timer di 5 minuti", "timer 300"),
    )

    @Test
    fun `and so in English`() = check(
        Locale.UK,
        Triple("Turn on the porch light.", "Turn on the porch light", "On porch light"),
        Triple("Where's Ada?", "Where's Ada?", "where Ada"),
        Triple("Where’s Ada?", "Where’s Ada?", "where Ada"),
        Triple("Where is Ada?", "Where is Ada?", "where Ada"),
        Triple("Set an alarm for 7:30.", "Set an alarm for 7:30", "alarm 2026-12-29 07:30"),
        Triple("Set an alarm for 7.30.", "Set an alarm for 7.30", "alarm 2026-12-29 07:30"),
        Triple("Set an alarm for seven thirty.", "Set an alarm for seven thirty", "alarm 2026-12-29 07:30"),
        Triple("Wake me up at 7:30 a.m.", "Wake me up at 7:30 a.m.", "alarm 2026-12-29 07:30"),
        Triple("Set a timer for five minutes.", "Set a timer for five minutes", "timer 300"),
        Triple("Set a timer for 5 minutes.", "Set a timer for 5 minutes", "timer 300"),
        // The hours in words, in English, the head doesn't read yet (29 December 2026).
        notYet = setOf("Set an alarm for seven thirty."),
    )

    @Test
    fun `what only looks like one has no card, and what Whisper writes of the silence is not in the field`() = check(
        Locale.ITALY,
        Triple("Sottotitoli creati dalla comunità Amara.org", null, "-"),
        Triple("Sottotitoli e revisione a cura di QTSS", null, "-"),
        Triple("Grazie per la visione.", null, "-"),
        Triple("Thanks for watching!", null, "-"),
        Triple("Thank you for watching.", null, "-"),
        Triple("...", null, "-"),
        Triple("Grazie.", "Grazie", "-"),
        Triple("Thank you.", "Thank you", "-"),
        // A real sentence, and Whisper's line after it: only the sentence.
        Triple("Attiva un timer di cinque minuti. Sottotitoli creati dalla comunità Amara.org", "Attiva un timer di cinque minuti", "timer 300"),
    )
}
