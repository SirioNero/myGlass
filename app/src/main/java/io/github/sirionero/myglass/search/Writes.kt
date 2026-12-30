package io.github.sirionero.myglass.search

/*
 * The rows that write what is typed somewhere else: a new event in the calendar app of the phone, a note. They are made of the words
 * alone, as the row of the web is (Search.last), and what is typed leaves only with a touch on one of them, which says where it goes:
 * "Go" never opens them. Pure, with tests (WritesTest).
 */

/**
 * Whether a row that writes what is [typed] somewhere may be under what is found [now], in the same frame as the letter: only for two
 * words at least, and never where an app, a sum or a timer or an alarm is at the top. Who looks for an app, works something out, or
 * sets a clock, sees no row more.
 */
fun writes(typed: String, now: List<Section<*>>): Boolean =
    words(typed) >= 2 && now.none { (it.group == Group.Apps || it.group == Group.Sums || it.group == Group.Clock) && it.rows.isNotEmpty() }

/**
 * Whether the row of a note, or the offer to choose where notes go, may be there for what is [typed]: where a row writes ([writes]),
 * and not where the head of the voice understood a sentence of the house ([errand], read from the words alone, in the same frame as
 * the letter) and the house is [on]: «Ehi, mi accendi la luce della veranda?», «Accendi la luce della veranda.», «turn on the porch
 * light» are no note, as a timer and an alarm are none, and the row would only say no to what nobody asked, «Troppo lungo per Note».
 * Without the house no row of it comes, and a sentence taken so loses nothing: «Chiudi gli occhi», «Chiudi la valigia». What is to be
 * done keeps it, as it is written in a note, with the verb as it is said of a thing to do ([TO_DO]), also after what a voice says
 * first ([firstAsked]): «aprire un conto in banca», «chiudere il gas prima di uscire», «Ehi, aprire un conto».
 */
fun mayJot(typed: String, now: List<Section<*>>, errand: Errand?, on: Set<Group>): Boolean =
    writes(typed, now) && (errand !is Errand.Turn || Group.House !in on || firstAsked(typed) in TO_DO)

/** The verbs of the house as a thing to do is written, the first word: «aprire un conto in banca»; to the phone they are asked. */
private val TO_DO = setOf("accendere", "spegnere", "aprire", "chiudere")

/** How many words there are in [typed], whatever is between them: no more than two are counted. */
private fun words(typed: String): Int {
    var words = 0
    var apart = true
    for (c in typed) {
        if (c.isWhitespace()) {
            apart = true
        } else if (apart) {
            if (++words == 2) return words
            apart = false
        }
    }
    return words
}
