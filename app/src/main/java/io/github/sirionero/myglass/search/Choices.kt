package io.github.sirionero.myglass.search

import kotlinx.serialization.Serializable

/** What the user wants to find. */
@Serializable
data class Choices(
    /** By the name of the group, those that were turned on or off. */
    val groups: Map<String, Boolean> = emptyMap(),
    /** The groups that are off, and that the results must not offer to turn on any more. */
    val quiet: Set<String> = emptySet(),
    /** The package of the store where apps to download are opened, if one was chosen. */
    val store: String? = null,
    /**
     * The search engine written by hand ([SearchEngine]), where the row of the web looks; null when there is none, and the
     * browser looks with its own, if it takes words from other apps.
     */
    val engine: String? = null,
    /**
     * The music apps where somebody looks for what was typed with a touch on their name, by their packages: only those that were
     * turned on with a finger, one by one. A copy carries this, and not what was allowed on the phone it was made on ([Grants]).
     */
    val players: Set<String> = emptySet(),
    /**
     * Where notes go, as a touch on their row sends them: null as long as nobody has chosen, empty for nowhere, [HOUSE_LIST] for a
     * list of the house, and otherwise the package of an app of notes. Which list it is, and that it was chosen with a finger on this
     * phone, a copy does not carry ([Grants.notes]): the name of a list is a name of the house.
     */
    val notes: String? = null,
    /** For how many minutes a search alone closed without reaching anything is found again ([KEEPS]): none is "No". */
    val keep: Int = KEEP_FIRST,
    /**
     * For how many days the words that reached something stay among the recent searches ([RECENT_DAYS]): none is "No". A copy carries
     * this, and never the searches.
     */
    val recent: Int = RECENT_FIRST,
    /**
     * Whether the field of the search has the sign of the microphone, which listens to a sentence with the recognition chosen on the
     * phone (Hearing.kt): off until somebody turns it on, and only then Android asks for the microphone. Where it is not allowed, as on
     * the phone that a copy goes to, it is on and refused ([Sources.voiceRefused]).
     */
    val voice: Boolean = false,
    /** Whether, with the voice on and allowed, the search alone listens as soon as it opens, without a touch on the sign: off at first. */
    val listenAtOnce: Boolean = false,
) {
    /**
     * Whether somebody wants it. One that is not written is off, but for those that are on [FROM_THE_START], and for two that
     * go with another until somebody says otherwise. The songs are files. The conversations were among what is inside the
     * apps up to the 0.5.0, and whoever turned that off then is not to find names of people now.
     */
    operator fun contains(group: Group): Boolean = groups[group.name] ?: when (group) {
        Group.Music -> Group.Files in this
        Group.Chats -> Group.Actions in this
        else -> group in FROM_THE_START
    }

    fun with(group: Group, on: Boolean) = copy(groups = groups + (group.name to on))

    /** With it off, if somebody had turned it on: who never has stays as before. */
    fun without(group: Group) = if (groups[group.name] == true) with(group, false) else this

    /**
     * As after a yes given elsewhere to what [group] needs, as to the calendar for the widget of the events: on, unless somebody has
     * said something of it here, which stays as it is.
     */
    fun given(group: Group) = if (group.name in groups) this else with(group, true)
}

/**
 * The groups that are on before anybody says so. It is a closed list, of those that ask nothing: neither Android for a
 * permission, nor another app for what it has. The results from the web are one row that asks nothing of anybody until it is
 * touched, and so are a new event, which only a touch opens in the calendar app, a timer and an alarm, which only a touch on their
 * card gives to the clock, the row of a note, which is there only where
 * somebody chose with a finger where notes go ([Choices.notes]), and those that look inside the music and video apps, which are there
 * only for each that was turned on with a finger ([Choices.players]). Any other, now or in another version, is off until it is
 * written that it is on.
 */
private val FROM_THE_START = setOf(
    Group.Sums, Group.Clock, Group.Apps, Group.Actions, Group.Pages, Group.Listen, Group.Watch, Group.Downloads, Group.Plan, Group.Web, Group.Stores,
    Group.Jot, Group.FromWeb,
)
