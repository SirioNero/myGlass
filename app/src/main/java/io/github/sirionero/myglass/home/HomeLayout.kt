package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.apps.follow
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.Serializable

const val COLS = 4
const val ROWS = 6
const val DOCK = 4

/** An app or a widget on the Home, and the cells it takes. */
@Serializable
data class Tile(
    val id: String,
    /** The app's key (see AppEntry.key), or null for a widget. */
    val app: String? = null,
    val widget: WidgetSpec? = null,
    /** A widget of another app. */
    val guest: Guest? = null,
    val page: Int = 0,
    val col: Int = 0,
    val row: Int = 0,
    val w: Int = 1,
    val h: Int = 1,
) {
    fun covers(page: Int, col: Int, row: Int, w: Int, h: Int): Boolean =
        page == this.page && col < this.col + this.w && this.col < col + w && row < this.row + this.h && this.row < row + h
}

data class Spot(val page: Int, val col: Int, val row: Int)

/** The Home as it is saved. Every change gives back a new one, with no two tiles on the same cell. */
@Serializable
data class HomeLayout(
    val tiles: List<Tile> = emptyList(),
    val dock: List<String> = emptyList(),
) {
    val pages: Int get() = (tiles.maxOfOrNull { it.page } ?: 0) + 1

    private fun free(spot: Spot, w: Int, h: Int, among: List<Tile>): Boolean =
        spot.col >= 0 && spot.row >= 0 && spot.col + w <= COLS && spot.row + h <= ROWS &&
            among.none { it.covers(spot.page, spot.col, spot.row, w, h) }

    private fun firstFree(w: Int, h: Int, from: Int, among: List<Tile>): Spot {
        var page = from
        while (true) {
            for (row in 0..ROWS - h) for (col in 0..COLS - w) {
                val spot = Spot(page, col, row)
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
    fun add(tile: Tile, from: Int = 0): HomeLayout {
        val w = tile.w.coerceIn(1, COLS)
        val h = tile.h.coerceIn(1, ROWS)
        val spot = firstFree(w, h, from.coerceAtLeast(0), tiles)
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
            val spot = nearest(one, settled) ?: firstFree(one.w, one.h, one.page + 1, settled)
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

    fun toDock(app: String, at: Int): HomeLayout {
        val rest = dock.filter { it != app }
        if (rest.size >= DOCK) return this
        return copy(dock = rest.toMutableList().apply { add(at.coerceIn(0, rest.size), app) })
    }

    fun fromDock(app: String): HomeLayout = copy(dock = dock.filter { it != app })

    /** Points every app, in the widgets too, to the icon it has now among [there], without moving anything. */
    fun following(there: Collection<String>): HomeLayout {
        val now = follow(tiles.flatMap { listOfNotNull(it.app) + it.widget?.apps().orEmpty() } + dock, there)
        fun at(key: String) = now[key] ?: key
        return copy(tiles = tiles.map { it.copy(app = it.app?.let(::at), widget = it.widget?.withApps(::at)) }, dock = dock.map(::at).distinct())
    }

    /** Drops what belongs to apps that are no longer installed. */
    fun without(gone: (String) -> Boolean): HomeLayout =
        copy(tiles = tiles.filter { it.app == null || !gone(it.app) }, dock = dock.filterNot(gone)).tidy()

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

    /** Whether a widget of another app has a pane of glass behind it: what the user chose for it in its menu. */
    fun panelled(tile: String, panel: Panel): HomeLayout =
        copy(tiles = tiles.map { if (it.id == tile && it.guest != null) it.copy(guest = it.guest.copy(panel = panel)) else it })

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
