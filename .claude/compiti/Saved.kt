package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.Dots
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.pinKey
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.FolderKind
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.theme.FROM_PHOTO
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartAlign
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant
import kotlin.system.exitProcess

/*
 * What a version of myGlass saves, for the tests of those after it: saved.sh, beside this, says how it is run and what comes
 * out. It is compiled with the code of that version. All the names in it are made up.
 *
 * Each thing has a value that isn't the one it starts with. What the version saves and is not here, a field or one of the
 * words that a field can have, is said at the end: it goes here, and nothing is written until it does.
 */

private fun app(name: String, profile: Int = 0) = "org.example.$name/org.example.$name.Main#$profile"
private fun shortcut(name: String, id: String, profile: Long = 0) = pinKey("org.example.$name", id, profile)

private const val OF_A_THEME = "7a1d2c44-0b8e-4f6e-8a5d-5b0f4b1f7c22.webp"
private const val OF_ALL = "c0ffee00-1111-4222-8333-444455556666.webp"
private const val OF_A_WIDGET = "3f0c1d6a-8f3e-4a55-9b1c-2d6b7f0a9e11.webp"

private val ofEverything = WidgetSpec(
    name = mapOf("it" to "Di tutto", "en" to "A bit of everything"), w = 4, h = 3,
    base = Base(Ground.Colour, colour = "#0A3D62", clear = 0.4f, radius = 12f, relief = 1.6f),
    parts = listOf(
        Part(PartKind.Text, 0.05f, 0.04f, 0.6f, 0.2f, "{WEEKDAY} {date}\nÈ quasi Natale 🎄", colour = "accent", alpha = 0.75f, weight = 700, align = PartAlign.End, lines = 3, tap = "calendar"),
        Part(PartKind.Ring, 0.7f, 0.05f, 0.25f, 0.33f, measure = Measure.Storage, colour = "p2", thick = 0.3f),
        Part(PartKind.Bar, 0.05f, 0.3f, 0.6f, 0.06f, measure = Measure.Year, colour = "#FFB347", thick = 1f),
        Part(PartKind.Dial, 0.7f, 0.4f, 0.25f, 0.33f, seconds = true, tap = "alarms"),
        Part(PartKind.Month, 0.05f, 0.4f, 0.4f, 0.5f, weight = 300),
        Part(PartKind.App, 0.5f, 0.45f, 0.15f, 0.2f, app = app("notes")),
        Part(PartKind.Photo, 0.5f, 0.7f, 0.2f, 0.25f, thick = 0.2f, photo = OF_A_WIDGET, tap = "url:https://example.org/?a=1&b=2"),
        Part(PartKind.Shape, 0.75f, 0.8f, 0.1f, 0.1f, tap = "torch"),
        Part(PartKind.Pane, 0.87f, 0.8f, 0.1f, 0.1f, tap = "app:${app("maps", 10)}"),
    ),
)

/** With a word in another language, as its file has it, and one ring or bar for each thing that they can measure. */
private val bare = WidgetSpec(
    name = mapOf("it" to "Senza fondo"), base = Base(Ground.None),
    parts = listOf(Part(PartKind.Text, h = 0.15f, text = "Today", align = PartAlign.Centre)) +
        Measure.entries.map { Part(if (it.ordinal % 2 == 0) PartKind.Ring else PartKind.Bar, y = (30 + 9 * it.ordinal) / 100f, h = 0.07f, measure = it) },
    texts = mapOf("it" to mapOf("Today" to "Oggi")),
)

/** What the Home has on it, on a page of six columns and eight rows: the first two pages, and one with a folder for each thing that its apps can be for. */
private val tiles = listOf(
    Tile("an-app", app = app("notes")),
    Tile("a-widget", widget = ofEverything, col = 2, w = 4, h = 3, panel = Panel.On),
    Tile("a-site", app = shortcut("browser", "a-site"), row = 1),
    Tile("a-bare-one", widget = bare, row = 3, w = 2, h = 2, panel = Panel.Off),
    Tile("a-large-folder", folder = Folder(listOf(app("chess"), app("cards"), shortcut("cards", "new/game #2")), "Giochi di casa ♟", FolderKind.Games), col = 2, row = 3, w = 2, h = 2),
    Tile("a-folder", folder = Folder(listOf(app("mail"), app("mail", 10)), "Posta"), col = 5, row = 7),
    Tile("at-work", app = app("mail", 10), page = 1),
    Tile("a-person", app = shortcut("contacts", "contact/7#home", 10), page = 1, col = 1),
    Tile("bare-guest", guest = Guest(19, "org.example.notes/org.example.notes.Pinned#10", Panel.Off), page = 1, col = 2, w = 2),
    Tile("waits", guest = Guest(provider = "org.example.gone/org.example.gone.Old#0"), page = 1, col = 4),
    Tile("a-guest", guest = Guest(17, "org.example.weather/org.example.weather.Now#0"), page = 1, row = 1, w = 4, h = 2),
    Tile("on-glass", guest = Guest(18, "org.example.music/org.example.music.Player#0", Panel.On), page = 1, row = 3, w = 2, h = 2),
) + FolderKind.entries.map { kind ->
    val name = kind.name.lowercase()
    Tile("for-$name", folder = Folder(listOf(app("$name.one"), app("$name.two")), kind = kind), page = 2, col = kind.ordinal % 4, row = kind.ordinal / 4)
}

/**
 * On its pages, after those above, the ready-made widgets of the version as the page of the widgets puts them there, and an
 * empty page at the end. It was made in the largest measure there is and has a smaller one now, which has moved what has
 * no place there, and remembers where it was.
 */
private fun home(readyMade: Map<String, WidgetSpec>): HomeLayout =
    readyMade.entries.fold(HomeLayout(tiles, shape = Shape(6, 8, 6))) { home, (name, spec) -> home.add(Tile("ready-made-$name", widget = spec.spoken("it"), w = spec.w, h = spec.h), from = 3) }
        .toDock(app("phone"), 0).toDock(Tile("in-the-dock", folder = Folder(listOf(app("camera"), app("gallery")), "Foto", FolderKind.Photos)), 1)
        .toDock(shortcut("browser", "another-site"), 2).toDock(app("maps"), 3).toDock(app("calendar", 10), 4).toDock(app("music"), 5)
        .withPage().opening(1).reshaped(Shape(5, 7, 5))

private fun settings(readyMade: Map<String, WidgetSpec>) = Settings(
    theme = "monokai", follow = true, day = "mio", night = "velvet",
    tunings = mapOf("monokai" to Tuning(0.7f, 0.3f, 0.8f, "#C3A6FF"), "mio" to Tuning(clear = 0.2f, accent = FROM_PHOTO)),
    photoOf = mapOf("monokai" to OF_A_THEME), shared = OF_ALL,
    lays = mapOf(OF_ALL to Lay(0.3f, 0.65f, 2.5f, 0.4f, 0.2f), "mio" to Lay(zoom = 1.5f)),
    icons = IconLook.Colour, iconInk = IconInk.Ink, iconShape = IconShape.Hexagon,
    names = false, lettering = Lettering.Small, dockNames = true, dots = Dots.Number, collections = true, iconSize = 1.15f, locked = true, tilt = false,
    imported = listOf(
        GlassTheme(
            "mio", mapOf("en" to "Mine", "it" to "Mio"), dark = false, wallpaper = "light.webp", ink = "#101820", accent = "#C2185B",
            palette = listOf("#C2185B", "#00796B", "#F57C00"), system = listOf("#C2185B", "#00796B"), icons = IconLook.Glass, iconInk = IconInk.Accent,
            glass = GlassLook("#F4E9FF", cover = 0.4f, frost = 0.6f, vivid = 1.1f, relief = 0.5f, rim = 0.9f, outline = 0.4f, bend = 0.7f, split = 0.1f, corner = 3.2f, shadow = "#201030", shade = 0.25f),
            plane = "#FBF6FF", iconPlate = "#E6D8F2", turnedAccent = "#F48FB1", lamp = "#FFC45C", past = "#B8541A",
        ),
        GlassTheme("altro", mapOf("en" to "Another"), dark = true, wallpaper = "dark.webp", ink = "#FFFFFF", accent = "#00FF00", iconInk = IconInk.Palette),
    ),
    home = home(readyMade), ready = true, welcome = true, faintRead = true,
)

private val looks = Choices(
    quiet = setOf("People"), store = "org.fdroid.fdroid", engine = "https://searx.example.org/search?q=%s", players = setOf("org.example.radio"),
    notes = "org.example.notes", keep = 15, recent = 30, voice = true, listenAtOnce = true,
)
    .with(Group.Files, true).with(Group.Events, true).with(Group.Web, false)

/** One of each thing, with nothing chosen for any. */
private val plain = Settings(
    tunings = mapOf("a" to Tuning()), lays = mapOf("a" to Lay()),
    imported = listOf(GlassTheme("a", mapOf("en" to "A"), dark = true, wallpaper = "dark.webp", ink = "#FFFFFF", accent = "#00FF00")),
    home = HomeLayout(
        listOf(
            Tile("a", app = app("a")),
            Tile("b", widget = WidgetSpec(parts = listOf(Part(PartKind.Text)))),
            Tile("c", guest = Guest(provider = "org.example.c/org.example.c.Widget#0")),
            Tile("d", folder = Folder(listOf(app("a"), app("b")))),
        ),
        was = mapOf("a" to Place(0, 0)), wasOut = mapOf("a" to Place(0, 0)),
    ).toDock(Tile("e", folder = Folder(listOf(app("a"), app("b")))), 0),
)

/** Writes what is as it was at the start too, which a file leaves out. */
private val Whole = Json(GlassJson) { encodeDefaults = true }

/** All that can be said of something: every field, by where it is ("home.tiles.page"), and every word of those that are one of a few ("Panel auto"). */
@OptIn(ExperimentalSerializationApi::class)
private fun known(of: SerialDescriptor, at: String = ""): Set<String> = (0 until of.elementsCount).flatMapTo(sortedSetOf()) { index ->
    val name = of.getElementName(index)
    when (of.kind) {
        SerialKind.ENUM -> setOf("${of.simple} $name")
        StructureKind.CLASS -> known(of.getElementDescriptor(index), "$at$name.") + "$at$name"
        else -> known(of.getElementDescriptor(index), at)
    }
}

/** What a file says, of all that. */
@OptIn(ExperimentalSerializationApi::class)
private fun said(json: JsonElement, of: SerialDescriptor, at: String = ""): Set<String> = when {
    json is JsonNull -> emptySet()
    json is JsonArray -> json.flatMap { said(it, of.getElementDescriptor(0), at) }
    json is JsonObject && of.kind == StructureKind.MAP -> json.values.flatMap { said(it, of.getElementDescriptor(1), at) }
    json is JsonObject -> json.flatMap { (name, value) -> said(value, of.getElementDescriptor(of.getElementIndex(name)), "$at$name.") + "$at$name" }
    of.kind == SerialKind.ENUM -> listOf("${of.simple} ${json.jsonPrimitive.content}")
    else -> emptyList()
}.toSet()

@OptIn(ExperimentalSerializationApi::class)
private val SerialDescriptor.simple get() = serialName.removeSuffix("?").substringAfterLast('.')

/** Which can't be in the file: a Home has one shape of the icons (their words are all in IconShapeTest), one size of the names and one kind of dots, and what comes out of the dock is as large as an icon. */
private fun isNever(one: String) = one.startsWith("IconShape ") || one.startsWith("Lettering ") || one.startsWith("Dots ") || one == "home.wasOut.w" || one == "home.wasOut.h"

private fun <T> missing(how: KSerializer<T>, one: T, plain: T = one): Set<String> {
    val known = known(how.descriptor)
    val whole = said(Whole.encodeToJsonElement(how, one), how.descriptor)
    // A field is said when it isn't what it was at the start. A word can be the one there is at the start.
    val chosen = said(GlassJson.encodeToJsonElement(how, one), how.descriptor) + whole.filter { ' ' in it }
    val left = said(Whole.encodeToJsonElement(how, plain), how.descriptor)
    println("${how.descriptor.simple}: ${known.count { ' ' !in it }} fields and ${known.count { ' ' in it }} words")
    return known.filterNot { it in chosen || isNever(it) }.toSet() + known.filter { ' ' !in it && it !in left }
}

/** The version, "0.4.0"; the folder of its ready-made widgets; and the one of the resources of the tests. */
fun main(args: Array<String>) {
    val (version, widgets, to) = args
    val readyMade = File(widgets).listFiles().orEmpty().filter { it.extension == "json" }.sorted()
        .associate { it.nameWithoutExtension to GlassJson.decodeFromString(WidgetSpec.serializer(), it.readText()) }
    val settings = settings(readyMade)
    val missing = missing(Settings.serializer(), settings, plain) + missing(Choices.serializer(), looks)
    if (missing.isNotEmpty()) {
        println("$version saves these too. Give each a value in Saved.kt that isn't the one it starts with: ${missing.joinToString()}")
        exitProcess(1)
    }
    fun write(folder: String, how: (File) -> Unit) = File(to, folder).resolve("$version.${if (folder == "copies") "zip" else "json"}").let {
        it.parentFile.mkdirs()
        how(it)
        println("$it: ${it.length()} bytes")
    }
    write("settings") { it.writeText(GlassJson.encodeToString(Settings.serializer(), settings)) }
    write("unsaid") {
        val both = mapOf("said" to GlassJson.encodeToJsonElement(Settings.serializer(), plain), "read" to Whole.encodeToJsonElement(Settings.serializer(), plain))
        it.writeText(GlassJson.encodeToString(JsonObject.serializer(), JsonObject(both)))
    }
    write("copies") { file ->
        val code = version.split('.').fold(0) { all, one -> all * 100 + one.toInt() }
        val photos = file.resolveSibling("photos").apply { mkdirs() }
        // Any bytes will do for a photo: here, its name.
        file.outputStream().use { writeBackup(it, settings, looks, code, version, Instant.parse("2026-12-24T17:30:00Z"), "0") { name -> File(photos, name).apply { writeText(name) } } }
        photos.deleteRecursively()
    }
}
