package io.github.sirionero.myglass.notices

import io.github.sirionero.myglass.search.told
import io.github.sirionero.myglass.search.wordsOf

/** Of what is written in one notification the last things are read, so many, and of each no more than this. */
private const val LINES = 20
internal const val LINE = 300

/** One thing that is written in a notification: [who] wrote it, where that is said, and when. It is [mine] when the person did, answering from there. */
class Line(who: CharSequence?, said: CharSequence?, val time: Long, val mine: Boolean = false) {
    val who: String? = told(who)
    val said: String = told(said, LINE).orEmpty()
    internal val names = this.who?.let(::wordsOf).orEmpty()
    internal val words = wordsOf(this.said)
}

/**
 * When something in a notification was written: when its app [says], if that can be. One that doesn't know says nothing, which is
 * the year 1970, and another may say whatever it likes; but nobody wrote it after the notification [came].
 */
internal fun timeWritten(says: Long, came: Long): Long = if (says in 1..came) says else came

/**
 * What somebody wrote in the notification of a [note]: who the conversation is with, and the [lines] of it, the last one first; and
 * the [chat] it is of, as its app calls it, null when Android knows of none. It is only here while somebody looks for something.
 */
class Written internal constructor(val note: Note, val title: String?, val lines: List<Line>, val chat: String? = null) {
    internal val names = title?.let(::wordsOf).orEmpty()
}

/**
 * What there is to read in a notification, from what its app has put in it; null when that is nothing. The [messages] are in the
 * order in which they were written. Where an app has none, it has its words in the other places: one line for each message, or a
 * [long] text and the same, shorter, for where there is no room. The name of the [conversation], which has many people in it,
 * comes before the [title], where Android adds who wrote last. The [chat] is the conversation, as Android says it now.
 */
internal fun written(
    note: Note,
    conversation: CharSequence?,
    title: CharSequence?,
    messages: List<Line>,
    lines: List<CharSequence?>,
    long: CharSequence?,
    text: CharSequence?,
    chat: String? = null,
): Written? {
    val all = messages.takeLast(LINES).filter { it.said.isNotEmpty() }.asReversed().sortedByDescending { it.time }
        .ifEmpty { lines.take(LINES).map { Line(null, it, note.time) }.filter { it.said.isNotEmpty() } }
        .ifEmpty { listOf(Line(null, told(long, LINE) ?: text, note.time)).filter { it.said.isNotEmpty() } }
    return if (all.isEmpty()) null else Written(note, told(conversation) ?: told(title), all, chat)
}
