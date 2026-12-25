package io.github.sirionero.myglass.apps

/** Whose icon a key is ("package/class#profile"), whatever screen it opens. */
fun owner(key: String): String = key.substringBefore('/') + "#" + key.substringAfterLast('#')

/**
 * Where the icons in [keys] are now, among [there], all those of the phone. An icon that is still there is itself.
 * One that isn't may be an app that opens with another screen, after an update or because its icon was changed: it
 * is followed to the other one, in the same profile. When there are more, to one that isn't in [keys] already, and
 * whose name is the closest. An app without icons, or gone, isn't in the answer. Nor is a shortcut (see [isPin]): it is
 * not an icon of its app, and when it is gone no other takes its place.
 */
fun follow(keys: Collection<String>, there: Collection<String>): Map<String, String> {
    val found = keys.intersect(there.toSet()).associateWith { it }.toMutableMap()
    val icons = there.groupBy(::owner)
    for (key in keys.toSet() - found.keys) {
        if (isPin(key)) continue
        val own = icons[owner(key)] ?: continue
        found[key] = own.filter { it !in found.values }.ifEmpty { own }.maxBy { it.commonPrefixWith(key).length }
    }
    return found
}
