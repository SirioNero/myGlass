package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.COLS
import io.github.sirionero.myglass.home.DOCK
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.ROWS
import io.github.sirionero.myglass.home.Tile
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
    val photos: List<String> = emptyList(),
)

/**
 * A copy that was read whole. Its photos are in [folder]: nothing that is in use was touched.
 *
 * @param search what the search looks for; null in a file that says nothing of it
 */
class Backup(val settings: Settings, val search: Choices?, val photos: List<String>, val made: Instant, val folder: File)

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
fun writeBackup(to: OutputStream, settings: Settings, search: Choices, version: Int, name: String, made: Instant, photo: (String) -> File) {
    val photos = settings.pictures.filter { PLAIN.matches(it) && photo(it).isFile }
    ZipOutputStream(to.buffered()).use { zip ->
        fun put(entry: String, write: () -> Unit) {
            zip.putNextEntry(ZipEntry(entry).apply { time = made.toEpochMilli() })
            write()
            zip.closeEntry()
        }
        put(COVER) { zip.write(GlassJson.encodeToString(Cover.serializer(), Cover(FORMAT, version, name, made.toString(), photos)).encodeToByteArray()) }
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
        Backup(settings, search, cover.photos, Instant.parse(cover.made).apply { toEpochMilli() }, folder)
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
    val settings = whole(text, Settings.serializer(), newer) { old -> readSettings(old).takeIf { it.whole }?.settings }
    if (settings.home.tiles.size > MOST_TILES) throw NoBackup(newer = false)
    return settings.sound().copy(home = settings.home.sound(), imported = settings.imported.filter { it.problem() == null })
}

/** A Home that can be drawn, whatever its file says: every tile in the grid, over no other, and no page empty. */
private fun HomeLayout.sound(): HomeLayout {
    val pages = tiles.map { it.page }.distinct().sorted()
    val kept = mutableListOf<Tile>()
    val loose = mutableListOf<Tile>()
    for (tile in tiles.distinctBy { it.id }) {
        val one = tile.copy(page = pages.indexOf(tile.page), widget = tile.widget?.sound())
        val inside = one.w >= 1 && one.h >= 1 && one.col >= 0 && one.row >= 0 && one.col <= COLS - one.w && one.row <= ROWS - one.h
        if (inside && kept.none { it.covers(one.page, one.col, one.row, one.w, one.h) }) kept += one else loose += one
    }
    return loose.fold(HomeLayout(kept, dock.distinct().take(DOCK))) { home, tile -> home.add(tile) }
}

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

/** How many apps with an icon on its Home aren't [there]: myGlass keeps no place for them. */
fun Backup.missing(there: Set<String>): Int =
    settings.home.following(there).let { home -> home.tiles.mapNotNull { it.app } + home.dock }.distinct().count { it !in there }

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
