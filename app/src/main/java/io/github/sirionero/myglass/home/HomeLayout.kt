package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.apps.follow
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.Serializable
import java.util.UUID

const val COLS = 4
const val ROWS = 6
const val DOCK = 4

/** The side of a large folder, in cells. */
private const val LARGE = 2

/** An app, a widget or a folder on the Home, and the cells it takes. */
@Serializable
data class Tile(
    val id: String,
    /** The app's key (see AppEntry.key), or null for a widget or a folder. */
    val app: String? = null,
    val widget: WidgetSpec? = null,
    /** A widget of another app. */
    val guest: Guest? = null,
    val folder: Folder? = null,
    val page: Int = 0,
    val col: Int = 0,
    val row: Int = 0,
    val w: Int = 1,
    val h: Int = 1,
    /** Whether a widget of myGlass has a pane under it: what the Home does by itself, or what the user chose from its menu. */
    val panel: Panel = Panel.Auto,
) {
    fun covers(page: Int, col: Int, row: Int, w: Int, h: Int): Boolean =
        page == this.page && col < this.col + this.w && this.col < col + w && row < this.row + this.h && this.row < row + h

    /** The apps that have their icon in it: one, those of a folder, or none in a widget. */
    val apps: List<String> get() = folder?.apps ?: listOfNotNull(app)

    /** What an app or a folder is called in the dock, as it is saved: see [HomeLayout.dock]. */
    val entry: String get() = app ?: (FOLDER + id)

    /** A folder over four cells, where its first apps open with a touch. */
    val large: Boolean get() = folder != null && w >= LARGE && h >= LARGE
}

/** What the dock calls a folder: this, and its id. The key of an app has a slash in it, and no colon before that. */
private const val FOLDER = "folder:"

data class Spot(val page: Int, val col: Int, val row: Int)

/** The Home as it is saved. Every change gives back a new one, with no two tiles on the same cell. */
@Serializable
data class HomeLayout(
    val tiles: List<Tile> = emptyList(),
    /** The keys of the apps in the dock, with the folders among them, each by its id in [dockFolders]. Who draws it wants [docked]. */
    val dock: List<String> = emptyList(),
    /** The folders of the dock. Those of the pages are in their tiles. */
    val dockFolders: Map<String, Folder> = emptyMap(),
) {
    val pages: Int get() = (tiles.maxOfOrNull { it.page } ?: 0) + 1

    /** The dock as tiles, that have no place on a page. An app in it has always the same id. */
    val docked: List<Tile>
        get() = dock.mapNotNull { entry ->
            val id = entry.removePrefix(FOLDER)
            if (id == entry) Tile(id = inDock(entry), app = entry) else dockFolders[id]?.let { Tile(id = id, folder = it) }
        }

    /** Every app that has its icon on it, wherever it is: in the dock, on the pages, in the folders of both. */
    val apps: List<String> get() = (docked + tiles).flatMap { it.apps }

    /** The tile with this [id], on a page or in the dock. */
    fun tile(id: String): Tile? = tiles.firstOrNull { it.id == id } ?: docked.firstOrNull { it.id == id }

    private fun free(spot: Spot, w: Int, h: Int, among: List<Tile>): Boolean =
        spot.col >= 0 && spot.row >= 0 && spot.col + w <= COLS && spot.row + h <= ROWS &&
            among.none { it.covers(spot.page, spot.col, spot.row, w, h) }

    /** The first place there is [from] that one on, as one reads: along the rows, and then the pages after it. */
    private fun firstFree(w: Int, h: Int, from: Spot, among: List<Tile>): Spot {
        var page = from.page
        while (true) {
            for (row in 0..ROWS - h) for (col in 0..COLS - w) {
                val spot = Spot(page, col, row)
                if (page == from.page && row * COLS + col < from.row * COLS + from.col) continue
                if (free(spot, w, h, among)) return spot
            }
            page++
        }
    }

    private fun nearest(tile: Tile, among: List<Tile>): Spot? {
        val spots = (0..ROWS - tile.h).flatMap { row -> (0..COLS - tile.w).map { col -> Spot(tile.page, col, row) } }
        return spots.filter { free(it, tile.w, tile.h, among) }
            .minByOrNull { (it.row - tile.row) * (it.row - tile.row) * 2 + (it.col - tile.col) * (it.col - tile.col) }
    }

    /** Adds a tile in the first place it fits, from page [from] on. */
    fun add(tile: Tile, from: Int = 0): HomeLayout = add(tile, Spot(from.coerceAtLeast(0), 0, 0))

    /** The same, [from] a place of a page on. */
    fun add(tile: Tile, from: Spot): HomeLayout {
        val w = tile.w.coerceIn(1, COLS)
        val h = tile.h.coerceIn(1, ROWS)
        val spot = firstFree(w, h, from, tiles)
        return copy(tiles = tiles + tile.copy(page = spot.page, col = spot.col, row = spot.row, w = w, h = h))
    }

    /** Puts a tile where the user drops it; the ones under it move to the closest free cells. */
    fun put(tile: Tile, page: Int, col: Int, row: Int): HomeLayout {
        val w = tile.w.coerceIn(1, COLS)
        val h = tile.h.coerceIn(1, ROWS)
        val placed = tile.copy(
            page = page.coerceAtLeast(0),
            col = col.coerceIn(0, COLS - w),
            row = row.coerceIn(0, ROWS - h),
            w = w,
            h = h,
        )
        val others = tiles.filter { it.id != tile.id }
        val (moved, still) = others.partition { it.covers(placed.page, placed.col, placed.row, w, h) }
        val settled = (still + placed).toMutableList()
        // The largest first: a widget has fewer places to go than an icon.
        for (one in moved.sortedWith(compareByDescending<Tile> { it.w * it.h }.thenBy { it.row }.thenBy { it.col })) {
            val spot = nearest(one, settled) ?: firstFree(one.w, one.h, Spot(one.page + 1, 0, 0), settled)
            settled += one.copy(page = spot.page, col = spot.col, row = spot.row)
        }
        return copy(tiles = settled).tidy()
    }

    fun move(id: String, page: Int, col: Int, row: Int): HomeLayout {
        val tile = tiles.firstOrNull { it.id == id } ?: return this
        return put(tile, page, col, row)
    }

    fun remove(id: String): HomeLayout = copy(tiles = tiles.filter { it.id != id }).tidy()

    /** Saves an edited widget over the one it came from, making room if it grew. */
    fun replace(id: String, widget: WidgetSpec): HomeLayout {
        val old = tiles.firstOrNull { it.id == id } ?: return this
        return put(old.copy(widget = widget, w = widget.w, h = widget.h), old.page, old.col, old.row)
    }

    fun toDock(app: String, at: Int): HomeLayout = toDock(Tile(id = inDock(app), app = app), at)

    /** An app or a folder in the dock, after [at] of the others. Where there is no more room, and for a widget, nothing changes. */
    fun toDock(tile: Tile, at: Int): HomeLayout {
        val rest = docked.filter { it.entry != tile.entry }
        if (rest.size >= DOCK || tile.app == null && tile.folder == null) return this
        return docking(rest.toMutableList().apply { add(at.coerceIn(0, rest.size), tile) })
    }

    /** Without an app, or a folder, by what the dock calls it: see [Tile.entry]. */
    fun fromDock(entry: String): HomeLayout = docking(docked.filter { it.entry != entry })

    /** With these in the dock and no others. */
    private fun docking(tiles: List<Tile>): HomeLayout = copy(
        dock = tiles.map { it.entry }.distinct(),
        dockFolders = tiles.mapNotNull { tile -> tile.folder?.let { tile.id to it } }.toMap(),
    )

    /** Every tile, on the pages and in the dock, as [how] gives it back, in its place; where it gives nothing there is none. */
    private inline fun each(how: (Tile) -> Tile?): HomeLayout = copy(tiles = tiles.mapNotNull(how)).docking(docked.mapNotNull(how))

    private inline fun change(id: String, how: (Tile) -> Tile?): HomeLayout = each { if (it.id == id) how(it) else it }

    /** Every app, in the folders and in the widgets too, under the key that [now] gives it. Nothing moves. */
    fun keyed(now: (String) -> String): HomeLayout = each { tile ->
        tile.copy(app = tile.app?.let(now), widget = tile.widget?.withApps(now)).holding(tile.folder?.apps.orEmpty().map(now))
    }

    /** Points every app to the icon it has now among [there]. */
    fun following(there: Collection<String>): HomeLayout {
        val now = follow(tiles.flatMap { it.apps + it.widget?.apps().orEmpty() } + docked.flatMap { it.apps }, there)
        return keyed { now[it] ?: it }
    }

    /** Drops what belongs to apps that are no longer installed. */
    fun without(gone: (String) -> Boolean): HomeLayout =
        each { tile -> if (tile.app != null && gone(tile.app)) null else tile.holding(tile.folder?.apps.orEmpty().filterNot(gone)) }.tidy()

    /**
     * With every folder as a folder is, whatever its file says: one with less than two apps is that app, or isn't there, and
     * one that is larger than an icon is as large as a large one.
     */
    fun folded(): HomeLayout = each { it.holding(it.folder?.apps.orEmpty())?.run { if (folder == null) this else sized(large) } }

    /** The folder [id] large, or as small as an icon, where it is on its page: what it comes to cover makes room. */
    fun grown(id: String, large: Boolean): HomeLayout = tiles.firstOrNull { it.id == id && it.folder != null }?.sized(large)?.let { resized(id, it.w, it.h) } ?: this

    /**
     * With [app] in the folder [id], after the others; or where that tile is another app, in a new folder with it and in its
     * place. On a page the tile stays the same one, and has become a folder. In the dock the folder has a [fresh] id: that
     * of an app there is made from its key, and the app can come back on its own while the folder is still there.
     */
    private fun into(id: String, app: String, fresh: String): HomeLayout {
        fun joined(tile: Tile, new: String): Tile = when {
            tile.id != id || tile.app == app -> tile
            tile.folder != null -> tile.copy(folder = tile.folder.with(app))
            tile.app != null -> tile.copy(id = new, app = null, folder = Folder(listOf(tile.app, app)))
            else -> tile
        }
        return if (tiles.any { it.id == id }) copy(tiles = tiles.map { joined(it, id) }) else docking(docked.map { joined(it, fresh) })
    }

    /** Without [app] in the folder [id], and nowhere else for now. */
    private fun outOf(id: String, app: String): HomeLayout = change(id) { it.holding(it.folder?.apps.orEmpty() - app) }

    /**
     * What the user has in their fingers, put where they leave it. It comes [from] where it was taken: out of a folder,
     * [tile] is the app that was in it. Where there is no room for it, or it isn't there any more, nothing changes at all.
     * [fresh] is the id of what is new, if anything: a folder in the dock, or a tile on a page for an app that had none.
     */
    fun landed(tile: Tile, from: Origin, to: Landing, fresh: String): HomeLayout {
        // Back into the folder it was taken from, where it still is.
        if (to is Landing.Into && from is Origin.In && to.id == from.folder) return this
        val held = when (from) {
            Origin.Page -> tiles.firstOrNull { it.id == tile.id }
            Origin.Dock -> docked.firstOrNull { it.entry == tile.entry }
            is Origin.In -> tile.takeIf { it.app != null && it.app in this.tile(from.folder)?.folder?.apps.orEmpty() }
        } ?: return this
        val left = when (from) {
            Origin.Page -> copy(tiles = tiles - held)
            Origin.Dock -> fromDock(held.entry)
            is Origin.In -> outOf(from.folder, held.app.orEmpty())
        }
        return when (to) {
            is Landing.On -> left.put(if (from == Origin.Page || held.folder != null) held else held.copy(id = fresh), to.spot.page, to.spot.col, to.spot.row)
            is Landing.InDock -> left.toDock(held, to.at).takeIf { home -> home.docked.any { it.entry == held.entry } }?.tidy() ?: this
            is Landing.Into -> {
                val on = left.tile(to.id)
                val takes = on?.folder != null || on?.app != null && on.app != held.app
                if (held.app != null && takes) left.into(to.id, held.app, fresh).tidy() else this
            }
        }
    }

    /** [app], one of those in the folder [id], in another place there: after [to] of the others. */
    fun arranged(id: String, app: String, to: Int): HomeLayout = change(id) { it.copy(folder = it.folder?.moved(app, to)) }

    fun named(id: String, name: String?): HomeLayout = change(id) { it.copy(folder = it.folder?.named(name)) }

    fun kind(id: String, kind: FolderKind?): HomeLayout = change(id) { it.copy(folder = it.folder?.copy(kind = kind)) }

    /** Takes [app] out of the folder [id] and puts it on the Home, as near to it as there is room. Out of one of the dock it goes to [page], or after it. */
    fun takenOut(id: String, app: String, page: Int, fresh: String): HomeLayout {
        if (app !in tile(id)?.folder?.apps.orEmpty()) return this
        val tile = Tile(id = fresh, app = app)
        val left = outOf(id, app)
        val beside = left.tiles.firstOrNull { it.id == id } ?: return left.add(tile, page).tidy()
        val spot = left.nearest(tile.copy(page = beside.page, col = beside.col, row = beside.row), left.tiles)
        return if (spot != null) left.put(tile, spot.page, spot.col, spot.row) else left.add(tile, beside.page + 1)
    }

    /**
     * Takes the folder [id] apart: the first of its apps is in its place, and the others in those that are free from there
     * on. Those of one in the dock go to [page] and on: in the dock there is room for one.
     */
    fun split(id: String, page: Int, fresh: () -> String): HomeLayout {
        val tile = tile(id) ?: return this
        val apps = tile.folder?.apps ?: return this
        val first = change(id) { it.holding(apps.take(1)) }
        val from = if (tiles.any { it.id == id }) Spot(tile.page, tile.col, tile.row) else Spot(page.coerceAtLeast(0), 0, 0)
        return apps.drop(1).fold(first) { home, app -> home.add(Tile(id = fresh(), app = app), from) }.tidy()
    }

    /** The ids that Android gave to the widgets of other apps on it. */
    val guests: Set<Int> get() = tiles.mapNotNullTo(mutableSetOf()) { tile -> tile.guest?.id?.takeIf { it != 0 } }

    /**
     * Without the ids of the widgets that Android no longer has, or has for another app: they keep their place, and
     * wait to be put back. No two tiles show the same id: Android has one widget for it.
     */
    fun unbound(lost: (Guest) -> Boolean): HomeLayout {
        val seen = mutableSetOf<Int>()
        val now = tiles.map { tile ->
            val guest = tile.guest
            if (guest == null || !guest.bound || (!lost(guest) && seen.add(guest.id))) tile else tile.copy(guest = guest.copy(id = 0))
        }
        return if (now == tiles) this else copy(tiles = now)
    }

    /** Gives a widget of another app the id that Android made for it. */
    fun rebound(tile: String, id: Int): HomeLayout =
        copy(tiles = tiles.map { if (it.id == tile && it.guest != null) it.copy(guest = it.guest.copy(id = id)) else it })

    /** Whether a widget, of another app or of myGlass, has a pane of glass behind it: what the user chose for it in its menu. */
    fun panelled(tile: String, panel: Panel): HomeLayout = copy(
        tiles = tiles.map {
            when {
                it.id != tile -> it
                it.guest != null -> it.copy(guest = it.guest.copy(panel = panel))
                it.widget != null -> it.copy(panel = panel)
                else -> it
            }
        },
    )

    /** Another size for a tile, where it is: what it comes to cover makes room. */
    fun resized(id: String, w: Int, h: Int): HomeLayout {
        val old = tiles.firstOrNull { it.id == id } ?: return this
        return put(old.copy(w = w, h = h), old.page, old.col, old.row)
    }

    /** Drops the widgets of other apps that wait to be put back, and can't be: their app is [gone]. */
    fun withoutGuests(gone: (Guest) -> Boolean): HomeLayout {
        val kept = tiles.filter { it.guest == null || it.guest.bound || !gone(it.guest) }
        return if (kept.size == tiles.size) this else copy(tiles = kept).tidy()
    }

    /** Closes up the pages left empty. */
    private fun tidy(): HomeLayout {
        val used = tiles.map { it.page }.distinct().sorted()
        if (used.isEmpty() || used == used.indices.toList()) return this
        val now = used.withIndex().associate { (index, page) -> page to index }
        return copy(tiles = tiles.map { it.copy(page = now.getValue(it.page)) })
    }
}

private fun Tile.sized(large: Boolean): Tile = if (large) copy(w = LARGE, h = LARGE) else copy(w = 1, h = 1)

/** The id of an app in the dock, always the same: what is on the screen for it stays, whatever changes around. On a page it has another. */
private fun inDock(app: String): String = UUID.nameUUIDFromBytes("dock $app".toByteArray()).toString()
