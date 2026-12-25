package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.search.AppKind
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The longest name a folder can have: more would not be seen under an icon, nor over the apps. */
const val LONGEST_NAME = 40

/** Apps kept together, in the place of one: each of them once, and never less than two. */
@Serializable
data class Folder(
    /** The keys of the apps (see AppEntry.key), in the order they are seen in. */
    val apps: List<String> = emptyList(),
    /** What the user calls it. Until they do it is null, and the folder is called after its [kind]. */
    val name: String? = null,
    /** What its first two apps have in common; null for nothing that has a name. */
    val kind: FolderKind? = null,
) {
    /** With [app] after the others. One that is there already stays where it is. */
    fun with(app: String): Folder = if (app in apps) this else copy(apps = apps + app)

    /**
     * With [app], one of its own, in another place: after [to] of the others that are [seen]. Those of a profile that is
     * locked are not, and nobody counts them: it goes right before the one that is seen after it, and with none after it
     * it is the last of all.
     */
    fun moved(app: String, to: Int, seen: (String) -> Boolean = { true }): Folder {
        if (app !in apps || to == apps.filter { it == app || seen(it) }.indexOf(app)) return this
        val rest = apps - app
        val next = rest.filter(seen).getOrNull(to.coerceAtLeast(0))
        val at = if (next == null) rest.size else rest.indexOf(next)
        return copy(apps = rest.take(at) + app + rest.drop(at))
    }

    /** Under the name that the user writes. With nothing written it is called as it was before they wrote one. */
    fun named(text: String?): Folder = copy(name = text?.let { asName(it.trim()) }?.trim()?.ifEmpty { null })
}

/** An [app] of the [folder] with this id as the tile that it is while that is open. */
internal fun inside(folder: String, app: String) = Tile(id = "$folder/$app", app = app)

/**
 * What is written, or pasted, for the name of a folder, as it is kept: on one line, which is all that is seen of it, with a
 * space for each new line; and cut where it is too long, though never through a sign that takes two places, as most emoji do.
 */
fun asName(text: String): String {
    val line = String(CharArray(minOf(text.length, LONGEST_NAME)) { at -> text[at].let { if (it.isISOControl() || it == '\u2028' || it == '\u2029') ' ' else it } })
    return if (text.length > LONGEST_NAME && line.last().isHighSurrogate()) line.dropLast(1) else line
}

/**
 * What the apps of a folder are for, which is what it is called until the user calls it something else: the word for it
 * is in the language of the phone, whatever that is by then. In this order: of two that fit the first says more.
 */
@Serializable
enum class FolderKind(private vararg val of: AppKind) {
    @SerialName("games") Games(AppKind.Game),
    @SerialName("music") Music(AppKind.Audio),
    @SerialName("video") Video(AppKind.Video),
    @SerialName("photos") Photos(AppKind.Image, AppKind.Camera),
    @SerialName("news") News(AppKind.News),
    @SerialName("maps") Maps(AppKind.Maps),
    @SerialName("messages") Messages(AppKind.Messages),
    @SerialName("social") Social(AppKind.Social, AppKind.Messages),
    @SerialName("people") People(AppKind.Phone, AppKind.Messages, AppKind.Contacts, AppKind.Mail, AppKind.Social),
    @SerialName("internet") Internet(AppKind.Browser),
    @SerialName("tools") Tools(AppKind.Clock, AppKind.Calendar, AppKind.Calculator, AppKind.Files, AppKind.Store, AppKind.Weather, AppKind.Accessibility),
    @SerialName("work") Work(AppKind.Productivity, AppKind.Mail, AppKind.Calendar, AppKind.Files),
    ;

    companion object {
        /** The first that fits all the [apps], each given with everything it is for; null when none does. */
        fun of(apps: List<Set<AppKind>>): FolderKind? =
            if (apps.isEmpty()) null else entries.firstOrNull { kind -> apps.all { app -> kind.of.any(app::contains) } }
    }
}

/**
 * This folder with only these [apps] in it: left with one it is that app, in the same place, and with none there is
 * nothing. What is not a folder is as it was.
 */
internal fun Tile.holding(apps: List<String>): Tile? {
    val folder = folder ?: return this
    val once = apps.distinct()
    return when {
        once.isEmpty() -> null
        once.size == 1 -> copy(app = once.single(), folder = null, w = 1, h = 1)
        once == folder.apps -> this
        else -> copy(folder = folder.copy(apps = once))
    }
}
