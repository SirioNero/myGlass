package io.github.sirionero.myglass.apps

/**
 * Whether [key], "package/class#profile", is an icon of the app [packageName]: in the profile [profile], or in any of
 * them with null. The whole name of the package: that of the debug build only begins like the other.
 */
fun isIconOf(key: String, packageName: String, profile: Long? = null): Boolean =
    key.substringBefore('/') == packageName && (profile == null || key.substringAfterLast('#') == profile.toString())

/**
 * The apps the first Home shows above its dock: the first [count] of [all], which are in alphabetical order. Never
 * myGlass itself, [itself] being its package, in whatever profile: it is in the list of the apps, and whoever wants
 * its icon on the Home puts it there.
 */
fun <T> firstApps(all: List<T>, dock: Collection<T>, itself: String, count: Int = 8, key: (T) -> String): List<T> {
    val there = dock.map(key).toSet()
    return all.filter { key(it) !in there && !isIconOf(key(it), itself) }.take(count)
}
