package io.github.sirionero.myglass.search

import kotlinx.serialization.Serializable

/** An app, by its package, and the SHA-256 of a certificate that it is signed with. */
@Serializable
internal data class Signed(val app: String, val by: String)

/**
 * The sources that are signed by somebody else, and that myGlass knows. This list is code, and only code: never a line in the
 * settings, in a theme or in a copy, that anybody could write.
 */
private val KNOWN = listOf(Signed("it.plancia.ha", "18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836"))

/** The myGlass that is published. Its key is a secret; that of the builds that are only for trying, everybody has. */
private const val PUBLISHED = "io.github.sirionero.myglass"

/** The packages of the sources that myGlass knows: one may be here in a version that has nothing to give yet. */
internal val knownSources: List<String> get() = KNOWN.map { it.app }

/**
 * By which certificate the package [app] is trusted as a source, or null: one that isn't is never asked anything, nor shown.
 * It is a known one, signed as it always was; or it is signed with the certificate of myGlass itself, whose digest is [own],
 * where that says anything: what myGlass is called decides that, [self], and not what sort of build it is.
 *
 * @param signs whether the package is signed with the certificate that has this digest, which is for Android to say
 */
internal fun trusted(app: String, self: String, own: String?, signs: (by: String) -> Boolean): Signed? =
    (KNOWN.filter { it.app == app } + listOfNotNull(own?.takeIf { self == PUBLISHED }?.let { Signed(app, it) })).firstOrNull { signs(it.by) }

/**
 * The apps of the family ([Kin]) that are no source of a house, by who signs them, as their Releases are: myGlass may offer to add
 * them to the search, and asks them nothing as a house. Code too, and only code. Xonos is signed as Plancia is.
 */
private val KIN = listOf(Signed("it.xonos.ma", "18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836"))

/** By which certificate [app] is trusted as one of the family: as a source ([trusted]), or as one of [KIN]; null for none. */
internal fun kinTrusted(app: String, self: String, own: String?, signs: (by: String) -> Boolean): Signed? =
    trusted(app, self, own, signs) ?: KIN.filter { it.app == app }.firstOrNull { signs(it.by) }

/**
 * What somebody has allowed here with a finger, by who it was then: in a file that goes into no copy and into no backup. The
 * [house], the music apps that have the words with a touch ([players]), and where [notes] go.
 */
@Serializable
internal data class Grants(val house: Signed? = null, val players: List<Signed> = emptyList(), val notes: NotesTo? = null)

/**
 * Where notes were sent with a finger on this phone: the app that has them, [by] who it was then, and for a list of the house its id,
 * its [title] as the source gave it, the [name] that the page showed for it, and how long a line it takes ([longest]).
 */
@Serializable
internal data class NotesTo(val by: Signed, val list: String? = null, val title: String? = null, val name: String? = null, val longest: Int = 0)

/** An app that can give the things of a house, as it is on the phone now: trusted, and with the name that Android gives it. */
internal data class HouseApp(val signed: Signed, val label: String, val door: String?)

/** Which of the [apps] that could have the house does: that which was [granted], or else the first that has a door, or that only lacks one. */
internal fun keeps(apps: List<HouseApp>, granted: Signed?): HouseApp? =
    apps.firstOrNull { it.signed == granted } ?: apps.firstOrNull { it.door != null } ?: apps.firstOrNull()

/** Whether the search is to look in the house, and for which app that was allowed here. */
internal data class Held(val chosen: Boolean, val granted: Signed?)

/**
 * What is left of the choice and of what was [granted] while this app is [there], or none. That holds only as long as the search
 * is to look there, whoever has changed that: turned on again by a copy, it is not allowed by it. And when the app is gone, or
 * another has come with its name, nothing is left of either: it was not a copy that brought the choice, and nobody has to
 * turn on again what is not there.
 */
internal fun held(there: Signed?, chosen: Boolean, granted: Signed?): Held = when (granted) {
    null -> Held(chosen, null)
    there -> Held(chosen, granted.takeIf { chosen })
    else -> Held(false, null)
}

/** What the page of the search says of the house. */
internal enum class HouseLine {
    /** Nothing: no app on this phone has one to give. */
    Absent,

    /** There is an app that could, in a version that doesn't: it has to be updated before the house can be turned on. */
    UpdateIt,

    /** It can be turned on. */
    Free,

    /** It was on where a copy of the settings comes from, and here nobody has turned it on. */
    Copied,

    /** It is on, */
    On,

    /** but its app doesn't answer, */
    Silent,

    /** or doesn't let myGlass in yet, which is for the person to change there, */
    Shut,

    /** or in the version that is there by now gives none, or not in a way that this myGlass understands: it has to be updated, */
    Outdated,

    /** or myGlass has, */
    UpdateMe,

    /** or it never will let myGlass in: it knows another myGlass. */
    Refuses,
}

/**
 * Where the house is: the [app] that has it, whether it was [chosen], which is what a copy of the settings carries, and
 * [granted], which none does, and what that app [said] last.
 */
internal fun houseLine(app: HouseApp?, chosen: Boolean, granted: Boolean, said: Said): HouseLine = when {
    app == null -> HouseLine.Absent
    !chosen || !granted -> when {
        app.door == null -> HouseLine.UpdateIt
        !chosen -> HouseLine.Free
        else -> HouseLine.Copied
    }
    app.door == null -> HouseLine.Outdated
    else -> when (said) {
        Said.Nothing, Said.Ready -> HouseLine.On
        Said.Silent -> HouseLine.Silent
        Said.Off, Said.NotSetUp -> HouseLine.Shut
        Said.Refuses -> HouseLine.Refuses
        Said.Older -> HouseLine.Outdated
        Said.Newer -> HouseLine.UpdateMe
    }
}

/** Whether its things are looked for, and shown: also while its app doesn't answer, as what it had said is still there. */
internal val HouseLine.looks: Boolean get() = this == HouseLine.On || this == HouseLine.Silent

/** Whether there is a switch to turn, and an offer to make at the end of the results. */
internal val HouseLine.turns: Boolean get() = looks || this == HouseLine.Free || this == HouseLine.Copied || this == HouseLine.Shut

/** Whether it is on here, and what keeps it from giving anything is to be changed elsewhere: here all there is to do is to turn it off. */
internal val HouseLine.stuck: Boolean get() = this == HouseLine.Outdated || this == HouseLine.UpdateMe || this == HouseLine.Refuses
