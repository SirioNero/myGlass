package io.github.sirionero.myglass.search

import java.security.MessageDigest

/*
 * The row that writes what is typed in a list of the house, as a note: where it is at, what a touch on it does, and what each answer
 * of the source makes of it. A row is for its words: with one letter more, or less, it is another one, and begins again. Nothing here
 * waits, nor tries again by itself, and nothing here takes the words out of the field. Pure, with tests (JotTest).
 */

/** Whether [typed] has three words at least, as what the row of a note is offered for to who has never chosen where notes go. */
internal fun threeWords(typed: String): Boolean = typed.split(' ', '\t', '\n').count { it.isNotBlank() } >= 3

/** How long myGlass keeps in mind a line that may have gone to a list, and does not send it again: as long as the source does. */
internal const val RECENT = 60_000L

/** Why a row that has not sent anything, or has not taken it back, says what it says under its title. */
internal enum class Why {
    /** It was taken back: a touch writes it again. */
    TakenOut,
    Busy,
    NotAnswering,
    NoNetwork,

    /** The source has to connect again, there. */
    Reconnect,

    /** The source does not allow it yet, or is not ready: that is changed there. */
    NotAllowed,

    /** The list is not there any more, or not with that name: another one is chosen on the page of the search. */
    Gone,

    /** The source does not accept this myGlass. */
    Refuses,

    /** The line is not as it was written, and was not taken back. */
    Changed,

    /** The source knows the line no more. */
    TooLate,
}

/** Where the row of a note is at. */
internal sealed interface Jotted {
    /** Nothing has gone: before a touch, or after one that sent nothing, and for [why]. */
    data class Ready(val why: Why? = null) : Jotted

    /** It was touched, and the source has not said yet. */
    data object Writing : Jotted

    /** The source has seen it in the list. With [undo] it can be taken back; after a touch on Annulla that took nothing back, [why]. */
    data class Written(val undo: String?, val why: Why? = null) : Jotted

    data class Undoing(val undo: String) : Jotted

    /** It may have gone, or may have been taken back ([out]): nobody knows, and a touch does nothing. */
    data class Maybe(val out: Boolean) : Jotted

    /** It is in the list, and stays there: it was [Why.Changed] there, or it is [Why.TooLate] to take it back. */
    data class Kept(val why: Why) : Jotted
}

/**
 * Whether the line went to the list, or may have: then the search has reached somewhere, as with a row that opens something, and is not
 * kept once it is closed. One that sent nothing, and says why, has reached nothing: closed, the search is found again with its words.
 */
internal val Jotted.wrote: Boolean get() = this is Jotted.Written || this is Jotted.Maybe || this is Jotted.Kept

/** What is so before any touch, and has the row say it in place of what it would: the first that holds. */
internal enum class Before {
    /** What is typed is longer than the list takes. */
    TooLong,

    /** The source does not accept this myGlass. */
    Refuses,

    /** The source does not let myGlass in, or does not allow notes yet. */
    NotAllowed,
}

/** What a touch, on the row or on its Annulla, has to be done. */
internal sealed interface JotDoes {
    data object Nothing : JotDoes

    /** The note goes, with these words. */
    data class Note(val text: String) : JotDoes

    data class Unnote(val undo: String) : JotDoes

    /** The app that has the list opens, for what only the person can do there: the search stays. */
    data object OpenSource : JotDoes

    /** The page of the search opens, where notes are given a place. */
    data object OpenPage : JotDoes
}

/** The sign at the start of the row. */
internal enum class JotMark { Jot, Check, Unsure }

/** What the title says: where the words go, that they went, that they may have gone or have been taken back, or that they are too long. */
internal enum class JotTitle { Write, Written, MaybeWritten, MaybeTakenOut, TooLong }

/** What the line under the title says. */
internal enum class JotLine {
    /** Where the list is, and with which app. */
    Where,
    Writing,

    /** What was written. */
    Text,
    Undoing,
    TakenOut,
    CheckList,
    TryLater,
    NotAnswering,
    NoNetwork,
    Reconnect,
    NotAllowed,
    Gone,
    Refuses,
    Changed,
    TooLate,

    /** How many letters the list takes. */
    AtMost,
}

/** What the touch on the row does: it writes, it opens the source or the page, or it is no button at all. */
internal enum class JotTouch { Note, OpenSource, OpenPage, Nothing }

/** Annulla: there is none, there is one, or it waits for what it asked. */
internal enum class Annul { None, Ready, Waiting }

/**
 * What the row looks like: its [mark], its [title], the line under it, which is [soft] when all is well, what its touch does, and its
 * Annulla. [failed] when the line says why Annulla took nothing back: where there is room for one thing under the title only, that is
 * Annulla, and the line takes the place of the title.
 */
internal data class JotLook(
    val mark: JotMark,
    val title: JotTitle,
    val line: JotLine,
    val soft: Boolean,
    val touch: JotTouch,
    val annul: Annul = Annul.None,
    val failed: Boolean = false,
)

private val Why.line: JotLine
    get() = when (this) {
        Why.TakenOut -> JotLine.TakenOut
        Why.Busy -> JotLine.TryLater
        Why.NotAnswering -> JotLine.NotAnswering
        Why.NoNetwork -> JotLine.NoNetwork
        Why.Reconnect -> JotLine.Reconnect
        Why.NotAllowed -> JotLine.NotAllowed
        Why.Gone -> JotLine.Gone
        Why.Refuses -> JotLine.Refuses
        Why.Changed -> JotLine.Changed
        Why.TooLate -> JotLine.TooLate
    }

/** What the row of a list of the house looks like in this state, with what holds [before] any touch. */
internal fun Jotted.look(before: Before?): JotLook = when (this) {
    is Jotted.Ready -> when (before) {
        Before.TooLong -> JotLook(JotMark.Jot, JotTitle.TooLong, JotLine.AtMost, soft = true, JotTouch.Nothing)
        Before.Refuses -> JotLook(JotMark.Jot, JotTitle.Write, JotLine.Refuses, soft = false, JotTouch.Nothing)
        Before.NotAllowed -> JotLook(JotMark.Jot, JotTitle.Write, JotLine.NotAllowed, soft = false, JotTouch.OpenSource)
        null -> JotLook(
            JotMark.Jot, JotTitle.Write, why?.line ?: JotLine.Where, soft = why == null || why == Why.TakenOut,
            when (why) {
                Why.Reconnect, Why.NotAllowed -> JotTouch.OpenSource
                Why.Gone -> JotTouch.OpenPage
                Why.Refuses -> JotTouch.Nothing
                else -> JotTouch.Note
            },
        )
    }
    Jotted.Writing -> JotLook(JotMark.Jot, JotTitle.Write, JotLine.Writing, soft = true, JotTouch.Nothing)
    is Jotted.Written -> JotLook(
        JotMark.Check, JotTitle.Written, why?.line ?: JotLine.Text, soft = why == null, JotTouch.Nothing,
        if (undo != null) Annul.Ready else Annul.None, failed = why != null,
    )
    is Jotted.Undoing -> JotLook(JotMark.Check, JotTitle.Written, JotLine.Undoing, soft = true, JotTouch.Nothing, Annul.Waiting)
    is Jotted.Maybe -> JotLook(JotMark.Unsure, if (out) JotTitle.MaybeTakenOut else JotTitle.MaybeWritten, JotLine.CheckList, soft = false, JotTouch.Nothing)
    is Jotted.Kept -> JotLook(JotMark.Check, JotTitle.Written, why.line, soft = false, JotTouch.Nothing)
}

/**
 * How many lines what is under the title may have before the touch: no finger is on the row yet, and it may grow. With the largest
 * letters "A list at home, through Plancia" or "Plancia doesn't allow it yet" are longer than one.
 */
internal const val LINES_BEFORE = 2

/**
 * How many lines what is under the title may have after the touch: of those that the title and the line under it had then ([titleAt],
 * [lineAt]), the ones that the title leaves free as it is [now], and one at least. A line of the title is higher than one under it,
 * and no title after the touch has more lines than at the touch: the row does not grow.
 */
internal fun linesAfter(titleAt: Int, lineAt: Int, now: Int): Int = maxOf(1, titleAt + lineAt - now)

/**
 * Whether a line that has shorter words, one that says where to look ("Check the list in Home Assistant", "Too late: remove it in
 * Home Assistant"), says those of before instead ("Check the list", "Too late to undo"): when the whole ones take more lines at the
 * width of the row ([whole]) than there are under the title ([room]), as with a short note at 130% and 150%. Cut, they would lose
 * the place where to look.
 */
internal fun saysShort(whole: Int, room: Int): Boolean = whole > room

/**
 * Over Annulla, where what is to be known of it takes the place of the title, how many lines of the title that may have: as many as
 * there was room for at the touch, in [titleAt] lines of the title, each [titleLine] high, and [lineAt] under it, each [lineLine], less
 * what Annulla takes under it ([annul]); and one at least, for which the row always has room.
 */
internal fun linesOverAnnul(titleAt: Int, lineAt: Int, titleLine: Float, lineLine: Float, annul: Float): Int =
    maxOf(1, ((titleAt * titleLine + lineAt * lineLine - annul) / titleLine).toInt())

/** What [Before] holds, for [text] toward a list that takes lines of [longest] letters at most, from a source that is so. */
internal fun before(text: String, longest: Int, refuses: Boolean, allows: Boolean): Before? = when {
    text.trim().length > longest -> Before.TooLong
    refuses -> Before.Refuses
    !allows -> Before.NotAllowed
    else -> null
}

/**
 * What a note for one text, toward one list, is at: where its row is, and what each touch and each answer make of it. The lines that
 * may have gone to a list, and when, are [recent]: one of them does not go again with a touch on another row of the same words.
 */
internal class JotRow(val text: String, private val list: String, private val recent: Recent, private val time: () -> Long) {
    var state: Jotted = Jotted.Ready()
        private set

    /** A touch on the row, while [before] holds: what is to be done for it, which is never more than one note. */
    fun touch(before: Before?): JotDoes {
        val now = state
        if (now !is Jotted.Ready) return JotDoes.Nothing
        return when (now.look(before).touch) {
            JotTouch.Nothing -> JotDoes.Nothing
            JotTouch.OpenPage -> JotDoes.OpenPage
            JotTouch.OpenSource -> {
                // What it said was for before: back from there, the row is asked again.
                state = Jotted.Ready()
                JotDoes.OpenSource
            }
            JotTouch.Note -> if (recent.has(list, text, time())) {
                state = Jotted.Ready(Why.Busy)
                JotDoes.Nothing
            } else {
                state = Jotted.Writing
                JotDoes.Note(text.trim())
            }
        }
    }

    /** What came of the note: only the one that the row is waiting for counts. */
    fun noted(answer: Noted) {
        if (state != Jotted.Writing) return
        state = if (answer.refuses) Jotted.Ready(Why.Refuses) else when (answer.outcome) {
            Outcome.Done -> Jotted.Written(answer.undo)
            // It may have gone: none of these says that it did not.
            Outcome.Sent, Outcome.Silent, Outcome.Unknown, Outcome.Ok, Outcome.Late -> Jotted.Maybe(out = false).also { recent.keep(list, text, time()) }
            Outcome.Busy -> Jotted.Ready(Why.Busy)
            Outcome.Unavailable, Outcome.NoAnswer -> Jotted.Ready(Why.NotAnswering)
            Outcome.NoNetwork -> Jotted.Ready(Why.NoNetwork)
            Outcome.Refused -> Jotted.Ready(Why.Reconnect)
            Outcome.NotAllowed, Outcome.Off, Outcome.NotSetUp -> Jotted.Ready(Why.NotAllowed)
            Outcome.Changed -> Jotted.Ready(Why.Gone)
        }
    }

    /** A touch on Annulla. */
    fun annul(): JotDoes {
        val undo = (state as? Jotted.Written)?.undo ?: return JotDoes.Nothing
        state = Jotted.Undoing(undo)
        return JotDoes.Unnote(undo)
    }

    /** What came of taking it back. */
    fun unnoted(answer: Noted) {
        val undo = (state as? Jotted.Undoing)?.undo ?: return
        fun failed(why: Why) = Jotted.Written(undo, why)
        state = if (answer.refuses) failed(Why.Refuses) else when (answer.outcome) {
            Outcome.Done -> Jotted.Ready(Why.TakenOut)
            Outcome.Sent, Outcome.Silent, Outcome.Unknown, Outcome.Ok -> Jotted.Maybe(out = true)
            Outcome.Changed -> Jotted.Kept(Why.Changed)
            Outcome.Late -> Jotted.Kept(Why.TooLate)
            Outcome.Busy -> failed(Why.Busy)
            Outcome.Unavailable, Outcome.NoAnswer -> failed(Why.NotAnswering)
            Outcome.NoNetwork -> failed(Why.NoNetwork)
            Outcome.Refused -> failed(Why.Reconnect)
            Outcome.NotAllowed, Outcome.Off, Outcome.NotSetUp -> failed(Why.NotAllowed)
        }
    }
}

/**
 * The lines that may have gone to a list a moment ago, by the list and a digest of the words, never the words themselves: in memory,
 * for [RECENT], as the source keeps them.
 */
internal class Recent {
    private val lines = HashMap<String, Long>()

    fun keep(list: String, text: String, now: Long) {
        lines.values.removeAll { now - it >= RECENT }
        lines[key(list, text)] = now
    }

    fun has(list: String, text: String, now: Long): Boolean = lines[key(list, text)]?.let { now - it < RECENT } == true

    private fun key(list: String, text: String): String =
        list + "\n" + MessageDigest.getInstance("SHA-256").digest(text.trim().toByteArray()).toHexString()
}
