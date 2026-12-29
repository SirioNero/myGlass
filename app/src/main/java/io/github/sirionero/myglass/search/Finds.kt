package io.github.sirionero.myglass.search

/**
 * The rows of «What it finds» on the page of the search, in their order: groups of sources, which open on their switches, and the
 * house, which is a switch of its own. Closed, a group says which of its sources are on ([stateOf]): the page is read in one screen,
 * and each source keeps the examples of what it finds where it is turned on. Where notes are written has no switch, only chips.
 */
internal enum class FindRow(val groups: List<Group>) {
    /** Sums and measures, the actions of the apps, the settings of Android. */
    Basics(listOf(Group.Sums, Group.Actions, Group.Pages)),

    /** Contacts, conversations, text messages, what is in the notifications. */
    People(listOf(Group.People, Group.Chats, Group.Sms, Group.Notices)),

    /** Events, new events, timers and alarms. */
    Time(listOf(Group.Events, Group.Plan, Group.Clock)),

    /** The songs and the files of the phone, and under them the music and video apps. */
    Media(listOf(Group.Music, Group.Files)),

    /** Apps to download, the web, the stores, results from the web; and where the first open, and the search engine of the web. */
    Web(listOf(Group.Downloads, Group.Web, Group.Stores, Group.FromWeb)),

    /** The house: one switch, which opens nothing. */
    House(listOf(Group.House)),

    /** Where notes are written: chips, and no switch. */
    Notes(emptyList()),
}

/** The row that the switch of [group] is in, and for notes ([Group.Jot]) their chips; null for the apps, which are always there. */
internal fun rowOf(group: Group): FindRow? = if (group == Group.Jot) FindRow.Notes else FindRow.entries.firstOrNull { group in it.groups }

/**
 * Whether the group of [row] opens by itself: that of the source that the page is opened [about], with its switch in sight; the
 * music for the music and video apps ([players]); and one where something waits for a finger, the source that Android is to be told
 * about ([helped]), or the events, which are on with no calendar to read them in ([calendarless]). What somebody came for, or has
 * to do, does not stay closed.
 */
internal fun opensItself(row: FindRow, about: Group?, players: Boolean, helped: Group?, calendarless: Boolean): Boolean =
    about?.let(::rowOf) == row || players && row == FindRow.Media || helped?.let(::rowOf) == row || calendarless && row == FindRow.Time

/**
 * One of the things that a group finds, as its row says it while it is closed: by its [name], whether it is [on], and whether that is
 * the name of an [app], which is written as it is.
 */
internal class Switched(val name: String, val on: Boolean, val app: Boolean = false)

/**
 * The words of the row, in the language of the page: for all on, for none, and the sentence ([some], "%1$s, not %2$s") of the names
 * that are on and of those that are not, each list with its own word before its last name: [and] for those on, [nor] for those off.
 */
internal class StateWords(val allOn: String, val allOff: String, val some: String, val and: String, val nor: String)

/**
 * What the row of a group says of the [names] in it while it is closed, in their order: «All on», «All off», or those that are on, then
 * those that are not, «Contacts and conversations, not text messages or notifications». Its first letter is a capital, unless it is
 * the name of an app («myCar and Xonos, not music or files»). What Android refuses is off, as its switch is. Null for a group that
 * has nothing in it, and is not there.
 */
internal fun stateOf(names: List<Switched>, words: StateWords): String? {
    if (names.isEmpty()) return null
    val (on, off) = names.partition { it.on }
    return when {
        off.isEmpty() -> words.allOn
        on.isEmpty() -> words.allOff
        else -> words.some.format(strung(on.map { it.name }, words.and), strung(off.map { it.name }, words.nor)).let { said ->
            if (on.first().app) said else said.replaceFirstChar { it.titlecase() }
        }
    }
}

/** [names] in one line: one alone, or all but the last with commas between them, and [last] before the last one. */
internal fun strung(names: List<String>, last: String): String =
    if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString(", ") + " $last " + names.last()
