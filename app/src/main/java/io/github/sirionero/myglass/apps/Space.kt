package io.github.sirionero.myglass.apps

/**
 * How the private space of the phone is for a Home that Android shows it to. Closed, nothing of it is known: what is in it
 * is read only while it is [Open], and only to be shown.
 */
enum class SpaceIs {
    /** There is none, or Android doesn't show it to this Home. */
    None,

    /** Closed, with a row of its own at the end of the list of the apps, that asks Android to open it. */
    Closed,

    /** Closed, and Android says that then nothing of it is to be seen: it is found only by its whole name. */
    Hidden,

    Open,
}

/**
 * How the private space is, by what Android says of its profile: whether [there] is one, whether it is [unlocked] and in
 * [quiet] mode, which is how Android keeps it closed, and whether closed it is [hidden]. On its way from one to the other,
 * started but not unlocked yet, it is still closed: its apps can't be read.
 */
fun spaceIs(there: Boolean, unlocked: Boolean, quiet: Boolean, hidden: Boolean): SpaceIs = when {
    !there -> SpaceIs.None
    unlocked && !quiet -> SpaceIs.Open
    hidden -> SpaceIs.Hidden
    else -> SpaceIs.Closed
}

/**
 * Whether what is [typed] is the whole name of the private space, as one of its [names] says it: so it is found by who
 * knows it, also where it is not to be seen, as in Android's own Home. Not a piece of it, nor with a mistake: who looks for
 * something else is not to be told that there is one. Accents, capitals and the spaces between the words don't count.
 */
fun asksForSpace(typed: String, names: Collection<String>): Boolean {
    val wanted = words(typed)
    return wanted.isNotEmpty() && names.any { words(it) == wanted }
}

private fun words(text: String): String = plainText(text).split(' ', '\t', '\n').filter { it.isNotEmpty() }.joinToString(" ")

/**
 * The numbers of the profiles whose apps can be on the Home, of all those of the phone, each with whether it is the private
 * space: never that one, nothing of which goes on the Home. The apps of a copy that has its number, which on the phone it was
 * made on was another profile, come to the one that myGlass runs in.
 */
fun forTheHome(profiles: Map<String, Boolean>): Set<String> = profiles.filterValues { private -> !private }.keys
