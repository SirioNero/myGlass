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
) {
    /** Files and people ask for a permission, so they are off until somebody wants them. */
    operator fun contains(group: Group): Boolean = groups[group.name] ?: (group != Group.Files && group != Group.People)

    fun with(group: Group, on: Boolean) = copy(groups = groups + (group.name to on))
}
