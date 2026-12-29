package io.github.sirionero.myglass.search

import android.content.pm.ShortcutInfo
import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.events.Said
import java.time.LocalDate

/** One row of the results. */
@Immutable
sealed interface Found {
    /** No other row of its group has the same. */
    val id: String

    /** [said] is what was typed, as it was understood; [copied] what a touch leaves in the clipboard. */
    data class Sum(val said: String, val result: String, val copied: String) : Found {
        override val id get() = "sum"
    }

    data class App(val app: AppEntry) : Found {
        override val id get() = app.key
    }

    /** Something an app offers to do: a new tab, a new message. */
    data class Action(val name: String, val app: AppEntry, val shortcut: ShortcutInfo) : Found {
        override val id get() = "${app.key} ${shortcut.id}"
    }

    /** Who one writes to in an app, one or more: by [name] only, and not by what is written there. */
    data class Chat(val name: String, val app: AppEntry, val shortcut: ShortcutInfo) : Found {
        override val id get() = "${app.key} ${shortcut.id}"
    }

    data class Page(val page: PhonePage) : Found {
        override val id get() = page.name
    }

    /** A number that was typed. */
    data class Call(val number: String) : Found {
        override val id get() = "call"
    }

    data class Human(val person: Person) : Found {
        override val id get() = "${person.id}"
    }

    /** A [thing] of the house as it was when it was found: how it is now is known by who keeps the house. */
    data class OfHouse(val thing: Thing) : Found {
        override val id get() = thing.id
    }

    /** The [rooms] of a house that were typed, the best first: its board, with the others under it, to bring it to one of them. */
    data class Board(val rooms: List<HouseRoom>) : Found {
        override val id get() = "room ${rooms.first().id}"
    }

    /** Somebody who lives in the house, as its source says them ([thing]), and the [contact] that is them, if there is one alone. */
    data class Somebody(val thing: Thing, val contact: Person?) : Found {
        override val id get() = "somebody ${thing.id}"
    }

    /**
     * A time of an event of the calendar, and when it is as it was [said] at the moment it was found, and whether it was still
     * [coming] then, or going on: else it is over, and was so for so long ([ago], from a week on). Under the title of the [day] that
     * was typed its row does not say that day again, nor under the name of its day among those to come ([under]). One found by its
     * place alone says it in its row ([byPlace]). The first is a [card], the others are rows; of a day, one in its line «Tutto il
     * giorno» ([lined]), which is there each day that it is on, or one that is a line with its [hour] (design-full-days.md).
     */
    data class Event(
        val event: io.github.sirionero.myglass.events.Event,
        val said: Said,
        val coming: Boolean,
        val day: LocalDate?,
        val byPlace: Boolean,
        val card: Boolean,
        val ago: Ago? = null,
        val under: LocalDate? = null,
        val lined: Boolean = false,
        val hour: Boolean = false,
    ) : Found {
        override val id get() = "event ${event.id} ${event.begin}" + if (lined && under != null) " $under" else ""
    }

    /** What is said under a [day] that was typed and has no events. */
    data class Free(val day: LocalDate) : Found {
        override val id get() = "free"
    }

    /**
     * What is said where Android has no calendar to read, under a [day] that was typed or among those to come (null): never that
     * nothing is planned. A touch tells why.
     */
    data class NoCalendar(val day: LocalDate?) : Found {
        override val id get() = "no calendar"
    }

    data class Text(val sms: SaidIn) : Found {
        override val id get() = "${sms.message.id}"
    }

    /** A message that is still among the notifications, of an [app]. */
    data class Notice(val app: AppEntry, val found: NoticedIn) : Found {
        override val id get() = found.written.note.key
    }

    /** Whatever is a [file] of the phone. */
    sealed interface OfFile : Found {
        val file: Filed
        override val id get() = "${file.id}"
    }

    data class Document(override val file: Filed) : OfFile

    data class Tune(override val file: Filed, val song: Song) : OfFile

    /** An app that is not on the phone. */
    data class Download(val app: Listed) : Found {
        override val id get() = app.id
    }

    /**
     * A new event [written] in what was typed, which the calendar app of the phone opens filled in, to be saved there: the one that
     * its card names ([to]), and nothing of it leaves before a finger is on that. It is one, and stays the same row while the words
     * change it.
     */
    data class Plan(val written: Written, val to: EventApp) : Found {
        override val id get() = "plan"
    }

    /**
     * A timer or an alarm that what was typed asks for ([errand]), which the clock that its card names sets ([clock]), with a touch on
     * that and nothing else: only numbers go to it. Where myGlass may not ask that clock ([ClockApp.may]) the card says so, and only
     * opens it.
     */
    data class Clock(val errand: Errand, val clock: ClockApp) : Found {
        override val id get() = "clock"
    }

    /** What is [typed], looked for on the web: in the browser of the phone, or [with] another app that looks for words there. */
    data class Web(val typed: String, val with: WebSearch? = null) : Found {
        override val id get() = if (with == null) "web" else "web ${with.app}"
    }

    /** The row that asks the web for its first results: nothing is asked before somebody touches it. */
    data class FromWeb(val typed: String) : Found {
        override val id get() = "fromweb"
    }

    data class InStore(val typed: String, val store: Store) : Found {
        override val id get() = store.id
    }

    /**
     * The row that looks for what is [typed] inside a music or video [app] that is on: a touch opens it on its own results, or asks it,
     * and what it finds comes under the row. Nothing reaches it before somebody touches the row. The same row for the same words and
     * the same app, as a data class would be: what an app is stays inside the search.
     */
    class Listen internal constructor(val typed: String, internal val app: PlayerApp) : Found {
        override val id get() = "listen ${app.key}"

        override fun equals(other: Any?) = other is Listen && other.typed == typed && other.app == app

        override fun hashCode() = 31 * typed.hashCode() + app.hashCode()
    }

    /** The row that writes what is [typed] where notes go, which the search says: nothing goes before somebody touches it. */
    data class Jot(val typed: String) : Found {
        override val id get() = "jot"
    }

    /** What opens the private space while it is closed: found only by its name, written whole, as in Android's own Home. */
    data object Space : Found {
        override val id get() = "private space"
    }

    /** One of the recent searches, under the apps opened more: a touch looks for its words again. */
    data class Again(val searched: Searched) : Found {
        override val id get() = sameWords(searched.words)
    }
}

/**
 * Whether its row says what a touch on it does: an action of an app, or one of myGlass, to look for what was typed somewhere
 * (also inside a music app), call it, copy what it makes, open the private space. Those words are never cut, also with the largest letters, where half of
 * them said nothing («Cerca “monte bianco” sul …»): the row grows. Names are cut, of people, files and pages.
 */
internal val Found.saysWhatItDoes: Boolean
    get() = this is Found.Action || this is Found.Sum || this is Found.Call || this is Found.Web || this is Found.InStore ||
        this is Found.FromWeb || this == Found.Space || this is Found.NoCalendar || this is Found.Listen || this is Found.Clock

/**
 * The row of a group that "Go" opens ([firstOf]), among those that are seen before «Mostra altri» is touched, or since it was ([all]):
 * of the events their card, which is the first of them wherever it is (design-full-days.md, 3), where it is seen; where it is not, or
 * there is none, the first seen that is not in the line «Tutto il giorno» of a day, over its card, hidden or open. With the line first
 * "Go" opened what the line hides, the birthday of somebody, and marked it once it was open; and in «impegni», where today had only
 * what is all day and tomorrow the card, the convention of today. Where today has three of those in the evening the card of tomorrow is
 * behind «Mostra altri»: "Go" opened what was not on the screen, and marked none of what was.
 */
internal fun List<Found>.lead(all: Boolean = false): Found? {
    val seen = eventsSeen(this, all)
    return seen.firstOrNull { it is Found.Event && it.card } ?: seen.firstOrNull { it !is Found.Event || !it.lined }
}

/**
 * Whether "Go" on the keyboard may open it, and so mark it before. Not what plays, a song or a recording: who types a word and
 * goes on wants to see something, and not to be heard by everybody around. And of the things of a house it only opens those
 * that their app shows, and never does anything with them: that takes a finger on the button. With one of the others at the top
 * "Go" only sends the keyboard away. The same goes for a message that was found by a word somebody wrote in it: it was looked
 * for, and not who wrote it, whose conversation would open. A new kind of row has to be decided here.
 */
internal val Found.byGo: Boolean
    get() = when (this) {
        is Found.Document -> !file.plays
        is Found.Tune -> false
        // What it does sends the words out of the phone, or gives them to another app, of the calendar, of notes, of music or of
        // videos: only a finger on it. So it is with a timer or an alarm, which a keyboard that listens could set with nobody looking.
        is Found.FromWeb, is Found.Plan, is Found.Jot, is Found.Listen, is Found.Clock -> false
        is Found.OfHouse -> thing.opens
        // A room opens where its source shows it, and is never marked. Somebody opens only as a contact: in the source a finger does.
        is Found.Board -> rooms.first().opens
        is Found.Somebody -> contact != null
        is Found.Text -> sms.said.byWho
        is Found.Notice -> found.byGo
        // Under a day that has nothing there is nothing to open; nor where there is no calendar, whose why is only for a finger.
        is Found.Free, is Found.NoCalendar -> false
        // With nothing written there is nothing for "Go" to open: the recent searches are only for a finger.
        is Found.Again -> false
        is Found.Sum, is Found.App, is Found.Action, is Found.Chat, is Found.Page, is Found.Call, is Found.Human, is Found.Event, is Found.Download,
        is Found.Web, is Found.InStore, Found.Space -> true
    }

/**
 * Whether "Go" may open it, and so mark it, under what the words ask ([errand]): as [byGo], but under a sentence that asks the house
 * for a verb, «accendi la luce veranda», no thing and no room of the house. Its button has that verb in the accent, and only a finger
 * on it turns the thing: with the mark of Go on the same row, Go would read as the verb, and it would open the page of the thing in its
 * app, with a keyboard that listens and nobody looking. With one of them at the top "Go" only sends the keyboard away, as under the
 * card of a timer.
 */
internal fun Found.byGo(errand: Errand?): Boolean = byGo && !(errand is Errand.Turn && (this is Found.OfHouse || this is Found.Board))
