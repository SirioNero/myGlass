package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.isPin
import io.github.sirionero.myglass.apps.owner
import io.github.sirionero.myglass.home.DOCKED
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/*
 * Everything the user made and chose, in one file they keep where they like: docs/BACKUP.md says what is in it. No
 * Android here: a file is written and read in the same way by the tests.
 */

/** What the first thing in the file says of the rest, for a version of myGlass that may not know how to read it. */
@Serializable
private data class Cover(
    val format: Int,
    /** The version of myGlass that wrote it. */
    val version: Int,
    val name: String = "",
    val made: String,
    /** The number that Android has for the profile it was made in: the keys of the apps end with it. */
    val profile: String = "",
    val photos: List<String> = emptyList(),
)

/**
 * A copy that was read whole. Its photos are in [folder]: nothing that is in use was touched.
 *
 * @param search what the search looks for; null in a file that says nothing of it
 * @param profile the number of the profile it was made in, there; empty when the file doesn't say
 */
class Backup(val settings: Settings, val search: Choices?, val photos: List<String>, val made: Instant, val profile: String, val folder: File)

/** A file that is no copy of myGlass's, or not all of one; or one that only a [newer] myGlass can read. */
class NoBackup(val newer: Boolean, cause: Throwable? = null) : Exception(cause)

/** Goes up when a version that reads the files of today would read a new one wrong. */
private const val FORMAT = 1
private const val COVER = "myglass.json"
private const val SETTINGS = "settings.json"
private const val SEARCH = "search.json"
private const val PHOTOS = "photos/"

/** The names of the photos are made by myGlass: nothing in them leads to another folder. */
private val PLAIN = Regex("[A-Za-z0-9_-][A-Za-z0-9._-]{0,99}")

/** More than any copy has: a file that goes on beyond this was not made by myGlass. */
private const val MOST_TEXT = 16L shl 20
private const val MOST_PHOTO = 64L shl 20
private const val MOST_TILES = 1000
private const val LONGEST_TEXT = 10_000

/** Unlike the settings of this phone, that are read as far as they can be, a copy is read whole or not at all. */
private val Strict = Json

/**
 * Writes the choices and the photos they name: those that are there, and [photo] says where. How often each app is
 * opened stays out: the page of the search promises that it never leaves the phone.
 */
fun writeBackup(to: OutputStream, settings: Settings, search: Choices, version: Int, name: String, made: Instant, profile: String, photo: (String) -> File) {
    val photos = settings.pictures.filter { PLAIN.matches(it) && photo(it).isFile }
    ZipOutputStream(to.buffered()).use { zip ->
        fun put(entry: String, write: () -> Unit) {
            zip.putNextEntry(ZipEntry(entry).apply { time = made.toEpochMilli() })
            write()
            zip.closeEntry()
        }
        put(COVER) { zip.write(GlassJson.encodeToString(Cover.serializer(), Cover(FORMAT, version, name, made.toString(), profile, photos)).encodeToByteArray()) }
        // Before the settings, without which there is no copy: of half a file nothing is taken for the whole.
        put(SEARCH) { zip.write(GlassJson.encodeToString(Choices.serializer(), search).encodeToByteArray()) }
        put(SETTINGS) { zip.write(GlassJson.encodeToString(Settings.serializer(), settings).encodeToByteArray()) }
        for (one in photos) put(PHOTOS + one) { photo(one).inputStream().use { it.copyTo(zip) } }
    }
}

/**
 * Makes a file with [write], and puts it where [open] says once there is all of it [aside]: what is there already, a copy
 * of another day, is not lost to one that can't be made.
 */
fun writeWhole(aside: File, open: () -> OutputStream, write: (OutputStream) -> Unit) {
    try {
        aside.outputStream().use(write)
        open().use { to -> aside.inputStream().use { it.copyTo(to) } }
    } finally {
        aside.delete()
    }
}

/**
 * Reads a file written by [writeBackup] all the way to its end, with its photos into [folder], which is emptied first.
 *
 * @param version the version of this myGlass
 * @throws NoBackup when anything of it is missing, wrong, or not known here: then [folder] is gone
 */
fun readBackup(from: InputStream, folder: File, version: Int): Backup = try {
    folder.deleteRecursively()
    folder.mkdirs()
    ZipInputStream(from.buffered()).use { zip ->
        if (zip.nextEntry?.name != COVER) throw NoBackup(newer = false)
        val cover = GlassJson.decodeFromString(Cover.serializer(), zip.text())
        if (cover.format > FORMAT) throw NoBackup(newer = true)
        if (!cover.photos.all(PLAIN::matches)) throw NoBackup(newer = false)
        var settings: Settings? = null
        var search: Choices? = null
        val newer = cover.version > version
        val missing = cover.photos.toMutableSet()
        // What else there is, a computer that packed the file again put it there.
        while (true) {
            val name = zip.nextEntry?.name ?: break
            val photo = name.removePrefix(PHOTOS)
            if (name == SETTINGS) {
                settings = settings(zip.text(), newer)
            } else if (name == SEARCH) {
                search = whole(zip.text(), Choices.serializer(), newer) { GlassJson.decodeFromString(Choices.serializer(), it) }
            } else if (photo != name && missing.remove(photo)) {
                File(folder, photo).outputStream().use { zip.copy(it, MOST_PHOTO) }
            }
        }
        if (settings == null || missing.isNotEmpty()) throw NoBackup(newer = false)
        // A day that can be written, too: it is shown to whoever is asked.
        Backup(settings, search, cover.photos, Instant.parse(cover.made).apply { toEpochMilli() }, cover.profile, folder)
    }
} catch (e: Exception) {
    folder.deleteRecursively()
    throw e as? NoBackup ?: NoBackup(newer = false, e)
}

/** Reads what there is in a text and nothing less; [older] reads it when that isn't all known. */
private fun <T> whole(text: String, how: KSerializer<T>, newer: Boolean, older: (String) -> T?): T = runCatching { Strict.decodeFromString(how, text) }.getOrElse {
    // Something this version doesn't know. A newer one put it there; in the file of an older one it is no longer used.
    if (newer && runCatching { Strict.parseToJsonElement(text) }.isSuccess) throw NoBackup(newer = true)
    older(text) ?: throw NoBackup(newer = false)
}

private fun settings(text: String, newer: Boolean): Settings {
    val settings = whole(text, Settings.serializer(), newer) { old -> readSettings(old).takeIf { it.whole }?.settings }.sound()
    if (settings.home.tiles.size > MOST_TILES || settings.home.apps.size > MOST_TILES) throw NoBackup(newer = false)
    return settings.copy(home = settings.home.sound(), imported = settings.imported.filter { it.problem() == null })
}

/**
 * A Home that can be drawn, whatever its file says: in a measure that there is, with every tile in the grid of that, over
 * no other, no page empty but those that a hand added, and no id twice.
 */
private fun HomeLayout.sound(): HomeLayout {
    val shape = this.shape.sound()
    val pages = (tiles.map { it.page } + kept.filter { it >= 0 }).distinct().sorted()
    val good = mutableListOf<Tile>()
    val loose = mutableListOf<Tile>()
    for (tile in tiles.distinctBy { it.id }) {
        val one = tile.copy(page = pages.indexOf(tile.page), widget = tile.widget?.sound(), folder = tile.folder?.sound())
        if (one.place.fits(shape) && good.none { it.covers(one.page, one.col, one.row, one.w, one.h) }) good += one else loose += one
    }
    val empty = HomeLayout(
        good,
        shape = shape,
        kept = kept.mapNotNullTo(mutableSetOf()) { page -> pages.indexOf(page).takeIf { it >= 0 } },
        first = pages.indexOf(first).coerceAtLeast(0),
        // Where the things that a measure moved were before: of those that are here, and on a page that is.
        was = was.filter { (id, place) -> good.any { it.id == id } && (place.page == DOCKED || place.page in pages) }
            .mapValues { (_, place) -> if (place.page == DOCKED) place else place.copy(page = pages.indexOf(place.page)) },
        wasOut = wasOut.filterValues { it.page in pages }.mapValues { (_, place) -> place.copy(page = pages.indexOf(place.page)) },
    )
    val pagesDone = loose.fold(empty) { home, tile -> home.add(tile) }
    return docked.distinctBy { it.entry }.take(shape.dock).fold(pagesDone) { home, tile ->
        val one = tile.copy(id = if (home.tiles.any { it.id == tile.id }) "dock ${tile.id}" else tile.id, folder = tile.folder?.sound())
        home.toDock(one, shape.dock)
    }
}

/** With a name as long as one that can be written. */
private fun Folder.sound(): Folder = named(name)

/** As a widget somebody else sent, but with the user's words, however many, and with its photos: they came with it. */
private fun WidgetSpec.sound(): WidgetSpec = safe().let { safe ->
    safe.copy(parts = safe.parts.zip(parts) { new, old -> new.copy(text = old.text.take(LONGEST_TEXT), photo = old.photo) })
}

private fun ZipInputStream.text(): String =
    ByteArrayOutputStream().also { copy(it, MOST_TEXT) }.toByteArray().decodeToString(throwOnInvalidSequence = true)

private fun InputStream.copy(to: OutputStream, most: Long) {
    val some = ByteArray(64 * 1024)
    var all = 0L
    while (true) {
        val read = read(some)
        if (read < 0) return
        all += read
        if (all > most) throw NoBackup(newer = false)
        to.write(some, 0, read)
    }
}

/**
 * What there is for a Home where a copy is put back: the icons of the [apps], and the [widgets] that they offer, by their
 * keys ("package/class#profile"); the numbers of the [profiles], also of one that is closed, and which of them is myGlass's
 * [own]. And the [pins]: the shortcuts that Android holds for this Home, or would give it if it asked (see pinKey).
 */
class Here(val own: String, val profiles: Set<String>, val apps: Set<String>, val widgets: Set<String>, val pins: Set<String> = emptySet()) {
    private val owners = (apps + widgets).mapTo(HashSet(), ::owner)

    // One that has nothing at all is closed: what it has will be seen when it opens, and keeps its place.
    private val withApps = apps.mapTo(HashSet(), ::profileOf)
    private val withWidgets = widgets.mapTo(HashSet(), ::profileOf)

    /** A shortcut is not an icon of its app: with the app here, it still isn't when Android has nothing to open it with. */
    fun lacksIcon(key: String): Boolean = key !in (if (isPin(key)) pins else apps) && profileOf(key) in withApps

    /** Whether the app of a widget isn't here. One that offers it no longer is: there is nothing to install. */
    fun lacksAppOf(widget: String): Boolean = owner(widget) !in owners && profileOf(widget) in withWidgets
}

private fun profileOf(key: String): String = key.substringAfterLast('#', "")

/**
 * The Home of a copy with the apps found [here]. Another user of the phone, as another phone, has another number for its
 * profile: the apps of the profile that the copy was made in are looked for in the one that myGlass runs in here, and so
 * are those of a profile that isn't here. The id of a widget is good only where Android gave it: there it waits to be put
 * back.
 */
private fun Backup.brought(here: Here): HomeLayout {
    fun at(key: String): String {
        val old = profileOf(key)
        // Of no app, as most parts of a widget; or of another profile, that is here too.
        return if (old.isEmpty() || old != profile && old in here.profiles) key else key.removeSuffix(old) + here.own
    }
    val home = settings.home.keyed(::at)
    val tiles = home.tiles.map { tile ->
        tile.copy(guest = tile.guest?.let { old -> at(old.provider).let { if (it == old.provider) old else old.copy(id = 0, provider = it) } })
    }
    return home.copy(tiles = tiles).following(here.apps)
}

/** The Home to put back: without the icons of the apps that aren't [here], which would hold their places and not be seen. */
fun Backup.home(here: Here): HomeLayout = brought(here).without(here::lacksIcon)

/** How many of the apps with an icon or a widget on its Home aren't [here]. */
fun Backup.missing(here: Here): Int = brought(here).let { home ->
    val icons = home.apps.filter { !isPin(it) && here.lacksIcon(it) }
    val widgets = home.tiles.mapNotNull { it.guest?.provider }.filter(here::lacksAppOf)
    (icons + widgets).map(::owner).distinct().size
}

/**
 * How many of the shortcuts on its Home aren't [here], and don't come back with it: a site or a contact was put there by
 * its app, on the phone the copy was made on, and only that app can make it again. To install the app is not enough, so
 * they are not counted with the apps.
 */
fun Backup.pinsLost(here: Here): Int = brought(here).apps.filter { isPin(it) && here.lacksIcon(it) }.distinct().size

/**
 * The settings of a copy, in place of the ones there are [now]. On a new phone the page they are put back from is open
 * because it is the first time: it stays, and says how it went.
 */
fun Backup.over(now: Settings, here: Here): Settings = settings.copy(home = home(here), ready = true, welcome = now.welcome)

/**
 * Puts the photos of a copy where [photo] says, with the ones in use: all of them or, when one can't be, none. One that
 * is there already is the same: a photo gets a name of its own when it is picked, and never changes.
 */
fun Backup.unpack(photo: (String) -> File): Boolean {
    val mine = mutableListOf<File>()
    val done = photos.all { name ->
        val to = photo(name)
        to.exists() || runCatching {
            to.parentFile?.mkdirs()
            // Moved and not copied: a photo is there whole, or it isn't.
            File(folder, name).renameTo(to)
        }.getOrDefault(false).also { if (it) mine += to }
    }
    if (!done) mine.forEach { it.delete() }
    folder.deleteRecursively()
    return done
}
