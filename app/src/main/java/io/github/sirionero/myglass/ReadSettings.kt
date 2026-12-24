package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File

/** The settings read from a file, and whether that is all there was in it. */
class Reading(val settings: Settings, val whole: Boolean)

/**
 * Reads the settings, leaving out only what can't be read: a part of a widget of a kind that a newer version made,
 * a theme, a setting. Fails when the text isn't JSON at all.
 */
fun readSettings(text: String): Reading {
    runCatching { GlassJson.decodeFromString(Settings.serializer(), text) }.onSuccess { return Reading(it.sound().drawn(), true) }
    val root = GlassJson.parseToJsonElement(text) as? JsonObject ?: throw IllegalArgumentException("Not an object")
    val good = root
        .change("tunings") { it.entries(Tuning.serializer()) }
        .change("photos") { it.entries(String.serializer()) }
        .change("lays") { it.entries(Lay.serializer()) }
        .change("imported") { it.entries(GlassTheme.serializer()) }
        .change("home") { home ->
            home.change("tiles", ::tiles)
                .change("dock") { it.entries(String.serializer()) }
                .change("dockFolders") { all -> if (all is JsonObject) JsonObject(all.mapValues { (_, one) -> folder(one) }).entries(Folder.serializer()) else all }
                .fields(HomeLayout.serializer())
        }
        .fields(Settings.serializer()).jsonObject
    // The first Home must not take the place of this one; but if this one is lost, a first one is better than none.
    val ready = root["ready"].let { it != null && it != JsonPrimitive(false) } && ("home" in good || "home" !in root)
    return Reading(GlassJson.decodeFromJsonElement(Settings.serializer(), good).sound().drawn().copy(ready = ready), false)
}

/** With a Home that is all in its measure, whatever was written by hand or left unread: see [HomeLayout.fitted]. A copy puts more in order, by itself. */
private fun Settings.drawn(): Settings = home.fitted().let { if (it === home) this else copy(home = it) }

/**
 * As a file says, but for what no hand can do. With the wallpapers: from there the numbers would be lost, and nothing saved
 * any more. With the folders: one without apps holds a place where nothing is seen. With the size of the icons: only as
 * large as they can be chosen.
 */
fun Settings.sound(): Settings = copy(
    lays = lays.mapValues { (_, lay) -> lay.sound() },
    home = home.folded(),
    iconSize = if (iconSize.isNaN()) 1f else iconSize.coerceIn(ICON_SIZES),
)

private fun tiles(tiles: JsonElement): JsonElement {
    if (tiles !is JsonArray) return tiles
    return JsonArray(tiles.map { tile ->
        if (tile !is JsonObject) return@map tile
        tile.change("widget") { widget -> widget.change("parts") { it.entries(Part.serializer()) }.fields(WidgetSpec.serializer()) }
            // Without an id that can be read, a widget of another app keeps its place and can be put back.
            .change("guest") { guest -> if (guest !is JsonObject || reads(guest, Guest.serializer())) guest else JsonObject(guest - "id") }
            .change("folder", ::folder)
    }).entries(Tile.serializer())
}

private fun folder(folder: JsonElement): JsonElement = folder.change("apps") { it.entries(String.serializer()) }.fields(Folder.serializer())

private fun reads(json: JsonElement, how: KSerializer<*>): Boolean = runCatching { GlassJson.decodeFromJsonElement(how, json) }.isSuccess

/** Those that can be read, of a list or of a map. */
private fun JsonElement.entries(how: KSerializer<*>): JsonElement = when (this) {
    is JsonArray -> JsonArray(filter { reads(it, how) })
    is JsonObject -> JsonObject(filterValues { reads(it, how) })
    else -> this
}

/** The fields that can be read, of an object where any of them can be missing. */
private fun JsonElement.fields(how: KSerializer<*>): JsonElement =
    if (this is JsonObject) JsonObject(filter { (name, value) -> reads(JsonObject(mapOf(name to value)), how) }) else this

private fun JsonElement.change(name: String, how: (JsonElement) -> JsonElement): JsonElement {
    val old = (this as? JsonObject)?.get(name) ?: return this
    return JsonObject(this + (name to how(old)))
}

/** Keeps a file that couldn't be read, or not all of it, beside the one that will be written in its place. */
fun setAside(file: File, move: Boolean) {
    val aside = File(file.parentFile, "${file.nameWithoutExtension}.unreadable.${file.extension}")
    if (move) file.renameTo(aside) else runCatching { file.copyTo(aside, overwrite = true) }
}
