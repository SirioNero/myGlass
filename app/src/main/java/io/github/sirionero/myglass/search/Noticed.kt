package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.notices.LINE
import io.github.sirionero.myglass.notices.Line
import io.github.sirionero.myglass.notices.Written
import kotlin.math.abs

/** What was found in one notification: the [line] of it that a row shows, as [said] there, and the [chat] it opens in its app; null if nobody knows which. */
class NoticedIn(val written: Written, val line: Line, val said: Quote, val chat: String?) {
    /**
     * Whether "Go" may open it: as a text message, only when it was found by who wrote it. And only in a conversation that Android
     * knows of: what touching the notification itself would open nobody knows before.
     */
    internal val byGo: Boolean get() = said.byWho && chat != null
}

/**
 * The first [most] of these in which there is what is [wanted], each with one row: the last thing written there that has it. It is
 * looked for as in the text messages: each of the words begins one of what is written, or of the name of who wrote it or of the
 * conversation it is in. The newest is first, by when that was written, as the row says: a notification comes again with each
 * new message, and may have what is looked for in an old one. [opens] says whether myGlass may open a conversation in its app, as
 * only the default Home may. With the time of [now] a line that came with a code waits, see [waits].
 */
internal fun List<Written>.find(wanted: Wanted, most: Int, opens: Boolean, now: Long? = null): List<NoticedIn> {
    val looked = InMessages(wanted)
    if (!looked.enough) return emptyList()
    return mapNotNull { one -> one.lines.firstNotNullOfOrNull { line -> one.find(line, looked, opens, now) } }.sortedByDescending { it.said.time }.take(most)
}

private fun Written.find(line: Line, looked: InMessages, opens: Boolean, now: Long?): NoticedIn? {
    val rest = looked.starts.filterNot { looked.has(names, it) || looked.has(line.names, it) }
    if (!rest.all { looked.has(line.words, it) }) return null
    if (now != null && waits(line.said, line.time, line.mine, now)) return null
    // In a conversation of many it says whose words these are.
    val by = line.who?.takeIf { !line.mine && title != null && it != title }
    val piece = pieceOf(line.said, looked)
    val said = Quote(title ?: line.who.orEmpty(), if (by == null) piece else "$by: $piece", line.mine, line.time, byWho = rest.isEmpty())
    return NoticedIn(this, line, said, chat.takeIf { opens })
}

/** A message is in both places within so long: the phone may have been busy, or without a network. */
private const val TOGETHER = 10 * 60_000L

/**
 * Whether a [line] of a notification is this text message, which has a row already: the same words from the same person, at the
 * same time. Whichever app has put it there: one may read the messages of another. The notification of the app [ofTexts] may have
 * the name of who wrote, and here there is only the number, as long as nobody lets the search look in the contacts: of its words
 * it is known that they are a text message.
 */
internal fun SaidIn.isAlso(line: Line, title: String?, ofTexts: Boolean): Boolean {
    if (line.mine != message.mine || abs(line.time - message.time) > TOGETHER || told(message.said, LINE) != line.said) return false
    return ofTexts || listOfNotNull(line.who, title).any { numberKey(it) == message.who.key || person != null && wordsOf(it) == wordsOf(person.name) }
}
