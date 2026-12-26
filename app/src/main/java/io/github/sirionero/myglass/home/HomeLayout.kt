package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.apps.follow
import io.github.sirionero.myglass.apps.isPin
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.Serializable
import java.util.UUID

/** The side of a large folder, in cells. */
private const val LARGE = 2

/** More pages than a Home ever has: see [HomeLayout.reshaped]. */
private const val APART = 1000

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

    /**
     * A widget of myGlass as its editor opens it: as large as it is on the Home. Its file may say another size, where the
     * page was smaller than that when it was added, or another measure of the Home has made it smaller since.
     */
    val toEdit: WidgetSpec? get() = widget?.copy(w = w, h = h)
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
    /** How many cells a page has, and how many places the dock. Another one is given by [reshaped], which loses nothing. */
    val shape: Shape = Shape(),
    /** The pages that stay though nothing is on them: a hand added them, and only a hand takes them away. */
    val kept: Set<Int> = emptySet(),
    /** The page that the Home button opens. */
    val first: Int = 0,
    /** Where each thing that another measure moved was before, by the id of its tile: see [reshaped]. */
    val was: Map<String, Place> = emptyMap(),
    /**
     * The other way round: where on the pages a measure put what the dock had no place for, by the id of its tile. Of what a
     * larger dock has taken back since, the page it goes by the next time, where that isn't the one the Home opens.
     */
    val wasOut: Map<String, Place> = emptyMap(),
) {
    val pages: Int get() = maxOf(tiles.maxOfOrNull { it.page } ?: 0, kept.maxOrNull() ?: 0) + 1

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
        spot.col >= 0 && spot.row >= 0 && spot.col + w <= shape.cols && spot.row + h <= shape.rows &&
            among.none { it.covers(spot.page, spot.col, spot.row, w, h) }

    /** The first place there is [from] that one on, as one reads: along the rows, and then the pages after it. */
    private fun firstFree(w: Int, h: Int, from: Spot, among: List<Tile>): Spot {
        var page = from.page
        while (true) {
            for (row in 0..shape.rows - h) for (col in 0..shape.cols - w) {
                val spot = Spot(page, col, row)
                if (page == from.page && row * shape.cols + col < from.row * shape.cols + from.col) continue
                if (free(spot, w, h, among)) return spot
            }
            page++
        }
    }

    private fun nearest(tile: Tile, among: List<Tile>): Spot? {
        val spots = (0..shape.rows - tile.h).flatMap { row -> (0..shape.cols - tile.w).map { col -> Spot(tile.page, col, row) } }
        return spots.filter { free(it, tile.w, tile.h, among) }
            .minByOrNull { (it.row - tile.row) * (it.row - tile.row) * 2 + (it.col - tile.col) * (it.col - tile.col) }
    }

    /** Adds a tile in the first place it fits, from page [from] on. */
    fun add(tile: Tile, from: Int = 0): HomeLayout = add(tile, Spot(from.coerceAtLeast(0), 0, 0))

    /** The same, [from] a place of a page on. */
    fun add(tile: Tile, from: Spot): HomeLayout {
        val w = tile.w.coerceIn(1, shape.cols)
        val h = tile.h.coerceIn(1, shape.rows)
        val spot = firstFree(w, h, from, tiles)
        return copy(tiles = tiles + tile.copy(page = spot.page, col = spot.col, row = spot.row, w = w, h = h))
    }

    /** Puts a tile where the user drops it; the ones under it move to the closest free cells. */
    fun put(tile: Tile, page: Int, col: Int, row: Int): HomeLayout {
        val w = tile.w.coerceIn(1, shape.cols)
        val h = tile.h.coerceIn(1, shape.rows)
        val placed = tile.copy(
            page = page.coerceAtLeast(0),
            col = col.coerceIn(0, shape.cols - w),
            row = row.coerceIn(0, shape.rows - h),
            w = w,
            h = h,
        )
        return around(placed) { one, settled -> firstFree(one.w, one.h, Spot(one.page + 1, 0, 0), settled) }?.tidy() ?: this
    }

    /**
     * With [placed] where it is, and what was there as near as there is room on the page. Where there is none it goes where
     * [otherwise] says; and where that says nothing, there is no such Home.
     */
    private inline fun around(placed: Tile, otherwise: (Tile, List<Tile>) -> Spot?): HomeLayout? {
        val others = tiles.filter { it.id != placed.id }
        val (moved, still) = others.partition { it.covers(placed.page, placed.col, placed.row, placed.w, placed.h) }
        val settled = (still + placed).toMutableList()
        // The largest first: a widget has fewer places to go than an icon.
        for (one in moved.sortedWith(compareByDescending<Tile> { it.w * it.h }.thenBy { it.row }.thenBy { it.col })) {
            val spot = nearest(one, settled) ?: otherwise(one, settled) ?: return null
            settled += one.copy(page = spot.page, col = spot.col, row = spot.row)
        }
        return copy(tiles = settled)
    }

    /**
     * With the widget [id] over other cells of its page: what it comes to cover makes room as for anything that is put
     * there, but on the same page. To change the size of a widget sends nothing out of sight: where one of the others would
     * have no place left there is no such Home, and neither is there off the grid. Whatever doesn't move is as it was.
     */
    fun stretched(id: String, to: Place): HomeLayout? {
        val old = tiles.firstOrNull { it.id == id && (it.widget != null || it.guest != null) } ?: return null
        if (old.place == to) return this
        if (to.page != old.page || !to.fits(shape)) return null
        // One of myGlass says its size in its file too: the editor goes by that.
        val now = old.at(to).copy(widget = old.widget?.copy(w = to.w, h = to.h))
        val settled = around(now) { _, _ -> null }?.tiles?.associateBy { it.id } ?: return null
        return copy(tiles = tiles.map { settled.getValue(it.id) })
    }

    fun move(id: String, page: Int, col: Int, row: Int): HomeLayout {
        val tile = tiles.firstOrNull { it.id == id } ?: return this
        return put(tile, page, col, row)
    }

    fun remove(id: String): HomeLayout = copy(tiles = tiles.filter { it.id != id }).tidy()

    /**
     * Saves an edited widget over the one it came from. It has the cells it had, whatever its file says: how large it is a
     * finger says on the Home, and nothing around it moves. What the menu was told of its pane was about the ground it had:
     * another one is a later choice, and so is what the user does in the editor to a glass that the menu had taken away.
     * Else that glass would be on the page of the editor, and not on the Home.
     */
    fun replace(id: String, widget: WidgetSpec): HomeLayout {
        val old = tiles.firstOrNull { it.id == id } ?: return this
        val was = old.widget?.base
        val chosenAgain = was != null && (was.ground != widget.base.ground || old.panel == Panel.Off && was.ground == Ground.Glass && was != widget.base)
        val now = old.copy(widget = widget.copy(w = old.w, h = old.h), panel = if (chosenAgain) Panel.Auto else old.panel)
        return copy(tiles = tiles.map { if (it.id == id) now else it })
    }

    fun toDock(app: String, at: Int): HomeLayout = toDock(Tile(id = inDock(app), app = app), at)

    /** An app or a folder in the dock, after [at] of the others. Where there is no more room, and for a widget, nothing changes. */
    fun toDock(tile: Tile, at: Int): HomeLayout {
        val rest = docked.filter { it.entry != tile.entry }
        if (rest.size >= shape.dock || tile.app == null && tile.folder == null) return this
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
     * Without the apps that the phone no longer has: [there] are all those it has. The apps of a profile that is locked come back,
     * and keep their places. Not the shortcuts, which are no icon of an app: Android says when one is gone, and
     * [io.github.sirionero.myglass.apps.Pins] hears it. Nor those that are to be [kept] whatever the phone says of them.
     */
    fun withoutGone(there: Set<String>, kept: Set<String> = emptySet()): HomeLayout {
        val profiles = there.mapTo(HashSet()) { it.substringAfterLast('#') }
        return without { !isPin(it) && it !in there && it !in kept && it.substringAfterLast('#') in profiles }
    }

    /**
     * This Home of before, as far as it can come back where the one there is [now]: with the icons that its apps have by now among
     * [there], all those of the phone, and without the apps that are gone. But what is on the one of now stays, also if the phone
     * doesn't have it: an app that changes its icon may switch the old one off a moment before the new one is on, and in that
     * moment nobody has taken it away.
     */
    fun back(now: HomeLayout, there: Set<String>): HomeLayout {
        val on = now.apps.toSet()
        return following(there + on.filterNot(::isPin)).withoutGone(there, on)
    }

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
     * [tile] is the app that was in it, and out of a menu what was nowhere yet. Where there is no room for it, or it isn't
     * there any more, nothing changes at all.
     * [fresh] is the id of what is new, if anything: a folder in the dock, or a tile on a page for an app that had none.
     */
    fun landed(tile: Tile, from: Origin, to: Landing, fresh: String): HomeLayout {
        // Back into the folder it was taken from, where it still is.
        if (to is Landing.Into && from is Origin.In && to.id == from.folder) return this
        val held = when (from) {
            Origin.Page -> tiles.firstOrNull { it.id == tile.id }
            Origin.Dock -> docked.firstOrNull { it.entry == tile.entry }
            is Origin.In -> tile.takeIf { it.app != null && it.app in this.tile(from.folder)?.folder?.apps.orEmpty() }
            Origin.Menu -> tile.takeIf { it.app != null }
        } ?: return this
        val left = when (from) {
            Origin.Page -> copy(tiles = tiles - held)
            Origin.Dock -> fromDock(held.entry)
            is Origin.In -> outOf(from.folder, held.app.orEmpty())
            Origin.Menu -> this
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

    /** [app], one of those in the folder [id], in another place there: after [to] of the others that are [seen]. */
    fun arranged(id: String, app: String, to: Int, seen: (String) -> Boolean = { true }): HomeLayout = change(id) { it.copy(folder = it.folder?.moved(app, to, seen)) }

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

    /**
     * The first of what is on this Home, and wasn't on the one [before], that isn't on the page [page]: where that one was in
     * front, it is what went out of sight for want of room there. Null when all of it is there.
     */
    fun beyond(page: Int, before: HomeLayout): Tile? {
        val old = before.tiles.mapTo(mutableSetOf()) { it.id }
        return tiles.filter { it.id !in old && it.page != page }.minByOrNull { it.page }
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

    /**
     * The same Home with another measure, and nothing lost. What still fits stays where it is. What doesn't goes to the
     * nearest place there is on its page, the largest first, and then to the pages after it; a tile wider or taller than a
     * page becomes as wide or as tall as one. What the dock has no more place for goes on the pages, from the one that
     * the Home button opens.
     *
     * Each of those is remembered where it was ([was]), and the Home of every measure is made from there: so the measure
     * of before gives the Home of before, whichever others came in between. What a hand has moved since is where the
     * hand put it.
     *
     * Another page chosen for the Home button since ([opening]) takes nothing from that. What is out of the dock stays by
     * the page it went to, and goes by the same one ([wasOut]) when it comes out again after a larger dock had it, unless
     * that was the page that the Home opened: then it goes by the one that it opens now. A page that a measure added, and
     * the Home opens, is no more where that measure is no more: then the Home opens the page it was added after, and that
     * one it stays.
     */
    fun reshaped(to: Shape): HomeLayout = to.sound().let { if (it == shape) this else sure().remade(it) }

    /** Where a tile would be if no measure had moved it. On a page, that is: one that came out of the dock is where it is. */
    private fun wish(tile: Tile): Place = was[tile.id]?.takeIf { it.page != DOCKED } ?: tile.place

    /**
     * This Home, remembering only what is still so. A tile that the last measure moved and that isn't where that put it, a
     * hand has moved since; and one that has something else where it was has no place to go back to: both are where
     * they are, as if they had always been there.
     */
    private fun sure(): HomeLayout {
        // What came out of the dock and isn't where the measure put it, a hand has moved, whatever place it has now.
        var home = copy(was = was.filter { (id, before) -> tiles.any { it.id == id && (before.page != DOCKED || it.place == wasOut[id]) } })
        while (home.was.isNotEmpty()) {
            val again = home.remade(shape)
            val there = again.tiles.associate { it.id to it.place }
            val off = home.tiles.filter { it.id in home.was && (there[it.id] != it.place || home.taken(it)) }.map { it.id }
            // Something else is not as the measure left it, such as the dock: then nothing of it is.
            if (off.isEmpty()) return if (again.same(home)) home else home.copy(was = emptyMap())
            home = home.copy(was = home.was - off.toSet())
        }
        return home
    }

    /** Whether something else is, or would be, where [tile] was before a measure moved it. What came out of the dock is put after everything else, each time. */
    private fun taken(tile: Tile): Boolean {
        val wish = wish(tile)
        return wish != tile.place && tiles.any { it.id != tile.id && was[it.id]?.page != DOCKED && it.at(wish(it)).covers(wish.page, wish.col, wish.row, wish.w, wish.h) }
    }

    /** The same things at the same places. Which page the Home opens is not one of them: choosing another moves nothing. */
    private fun same(other: HomeLayout): Boolean = dock == other.dock && was == other.was && kept == other.kept &&
        tiles.associate { it.id to it.place } == other.tiles.associate { it.id to it.place }

    /**
     * This Home in the measure [to], made from where everything was before any measure moved it. What has no room on its
     * page any more goes on with a page of its own right after it, and not into the room of the others: so where things go
     * depends on their page alone, and they come back whatever has become of the rest.
     */
    private fun remade(to: Shape): HomeLayout {
        // The dock as it was: what came out of it is in it again, each in its turn.
        val line = docked.toMutableList()
        val turns = mutableMapOf<String, String>()
        for (tile in tiles.filter { was[it.id]?.page == DOCKED }.sortedBy { was.getValue(it.id).col }) {
            if (tile.app == null && tile.folder == null || tile.w != 1 || tile.h != 1 || line.any { it.entry == tile.entry }) continue
            line.add(was.getValue(tile.id).col.coerceIn(0, line.size), tile)
            turns[tile.entry] = tile.id
        }
        val rest = tiles.filter { it.id !in turns.values }

        // The pages as they were, without those that a measure added, and far apart: each has room after it for its own.
        val apart = (rest.map { wish(it).page } + kept).distinct().sorted().withIndex().associate { (index, page) -> page to index * APART }
        val wishes = rest.associate { tile -> tile.id to wish(tile).let { it.copy(page = apart.getValue(it.page)) } }
        // A page that a measure added goes with the one it was added after: the last of those of before that isn't after it.
        fun own(page: Int): Int? = apart.keys.filter { it <= page }.maxOrNull()
        // The Home may open one of those: so many pages after its own, and there it is found again, while there are as many.
        val opens = if (first in kept || tiles.any { it.page == first }) own(first) else null
        val ahead = first - (opens ?: first)
        val next = copy(shape = to, tiles = emptyList(), was = emptyMap(), kept = kept.mapTo(mutableSetOf()) { apart.getValue(it) }, first = opens?.let(apart::getValue) ?: 0)
        val settled = mutableListOf<Tile>()
        val now = mutableMapOf<String, Place>()
        fun settle(tile: Tile, place: Place) {
            now[tile.id] = place
            settled += tile.at(place)
        }
        fun room(place: Place) = place.fits(to) && settled.none { it.covers(place.page, place.col, place.row, place.w, place.h) }
        // What no measure has moved stays where it is, if it fits; then what one has moved goes back, where there is room again.
        for (tile in rest) if (wish(tile) == tile.place && room(wishes.getValue(tile.id))) settle(tile, wishes.getValue(tile.id))
        for (tile in rest) if (tile.id !in now && room(wishes.getValue(tile.id))) settle(tile, wishes.getValue(tile.id))
        // The rest has no room where it was: as near as can be on its page, the largest first, which have fewer places to go.
        val loose = rest.filter { it.id !in now }.map { tile ->
            val wish = wishes.getValue(tile.id)
            val w = wish.w.coerceIn(1, to.cols)
            val h = wish.h.coerceIn(1, to.rows)
            tile to Place(wish.page, wish.col.coerceIn(0, to.cols - w), wish.row.coerceIn(0, to.rows - h), w, h)
        }.sortedWith(compareByDescending<Pair<Tile, Place>> { it.second.w * it.second.h }.thenBy { it.second.page }.thenBy { it.second.row }.thenBy { it.second.col })
        val over = mutableListOf<Pair<Tile, Place>>()
        for ((tile, near) in loose) {
            val spot = next.nearest(tile.at(near), settled)
            if (spot != null) settle(tile, near.copy(col = spot.col, row = spot.row)) else over += tile to near
        }
        // And then on the page after it, which is new.
        for ((tile, near) in over) {
            val spot = next.firstFree(near.w, near.h, Spot(near.page + 1, 0, 0), settled)
            settle(tile, near.copy(page = spot.page, col = spot.col, row = spot.row))
        }
        val memory = mutableMapOf<String, Place>()
        for (tile in rest) if (wishes.getValue(tile.id) != now.getValue(tile.id)) memory[tile.id] = wishes.getValue(tile.id)

        // What the dock has no more place for: after everything else, from the page that the Home opens on. But what is out of
        // the dock already stays by the page that has it, and what was out of it before goes by the page it was by then: the
        // Home may open another one since, and there may be something else beside it.
        fun by(tile: Tile): Int? = (if (tile.id in turns.values) tile.page else wasOut[tile.id]?.page)?.let(::own)?.let(apart::getValue)
        val leaving = line.drop(to.dock)
        // The ids of the tiles that are out already are theirs: one of them may be that of another app by now, the one that a
        // folder made on it was left with, and the app it was made for comes out beside it.
        val taken = (rest.map { it.id } + leaving.mapNotNull { turns[it.entry] }).toMutableSet()
        val out = leaving.mapIndexed { index, tile ->
            val spot = next.firstFree(1, 1, Spot(by(tile) ?: next.first, 0, 0), settled)
            val id = turns[tile.entry] ?: if (tile.folder != null) tile.id else outOfDock(tile.entry, taken)
            taken += id
            memory[id] = Place(DOCKED, to.dock + index)
            tile.copy(id = id, page = spot.page, col = spot.col, row = spot.row, w = 1, h = 1).also { settled += it }
        }
        val outside = out.associateTo(mutableMapOf()) { it.id to it.place }
        for (tile in line.take(to.dock)) by(tile)?.takeIf { it != next.first }?.let { outside[tile.app?.let(::inDock) ?: tile.id] = Place(it, 0) }
        // The page that the Home opens, where this measure has it; or the last one before it that goes with the same page.
        val opened = (next.first + ahead downTo next.first).first { page -> page == next.first || settled.any { it.page == page } }
        return next.copy(tiles = rest.map { it.at(now.getValue(it.id)) } + out, was = memory, wasOut = outside, first = opened).docking(line.take(to.dock)).tidy()
    }

    /**
     * In its measure, whatever its file says: a measure that can be chosen, and in it everything that was off its grid,
     * beyond the places of its dock or on a page after an empty one, brought in as [reshaped] does. Nothing is lost here either.
     */
    fun fitted(): HomeLayout {
        val real = shape.sound()
        val used = tiles.map { it.page }.toSet() + kept
        val right = real == shape && dock.size <= real.dock && tiles.all { it.place.fits(real) } && first in 0 until pages &&
            (used.isEmpty() || used == (0 until pages).toSet())
        return if (right) this else copy(was = emptyMap()).remade(real).copy(was = emptyMap(), wasOut = emptyMap())
    }

    /** One more page after the others, with nothing on it: it stays until a hand takes it away. */
    fun withPage(): HomeLayout = copy(kept = kept + (0..pages).filter { page -> tiles.none { it.page == page } })

    /** The page [from] among the others, where [to] is now. The Home button opens the same page as before, wherever it is. */
    fun pageMoved(from: Int, to: Int): HomeLayout {
        if (from !in 0 until pages || to !in 0 until pages || from == to) return this
        val order = (0 until pages).toMutableList().apply { add(to, removeAt(from)) }
        return paged(order.withIndex().associate { (index, page) -> page to index })
    }

    /**
     * Without the page [page]. What is on it goes to the other pages: the one before it, or the one after it for the
     * first, and then the others, the nearest first. On the page that takes it each thing is where it was, or as near as
     * there is room, the largest first: on an empty page it is all as it was. Where they have no room for all of it there
     * is nothing to give back, and the page stays: as a new one it would only have changed its turn.
     *
     * An empty page that goes takes nothing with it: what a measure had moved is still remembered where it was ([was]).
     * With something on it, that has gone where no measure put it, and from then on the Home is as it is.
     */
    fun withoutPage(page: Int): HomeLayout? {
        if (page !in 0 until pages || pages < 2) return null
        val (gone, others) = tiles.partition { it.page == page }
        val left = copy(tiles = others, kept = kept - page, was = if (gone.isEmpty()) was else emptyMap())
        val order = (left.pages - 1 downTo 0).sortedBy { other -> if (other < page) 2 * (page - other) - 1 else 2 * (other - page) }.filter { it != page }
        val settled = others.toMutableList()
        for (tile in gone.sortedWith(compareByDescending<Tile> { it.w * it.h }.thenBy { it.row }.thenBy { it.col })) {
            val spot = order.firstNotNullOfOrNull { other -> left.nearest(tile.copy(page = other), settled) } ?: return null
            settled += tile.copy(page = spot.page, col = spot.col, row = spot.row)
        }
        return left.copy(tiles = settled).tidy()
    }

    /** The pages that take what is on [page] when it is taken away, as they are numbered now; null where [withoutPage] gives nothing. */
    fun takers(page: Int): List<Int>? {
        val after = withoutPage(page) ?: return null
        val gone = tiles.filter { it.page == page }.mapTo(mutableSetOf()) { it.id }
        return after.tiles.filter { it.id in gone }.map { if (it.page >= page) it.page + 1 else it.page }.distinct().sorted()
    }

    /** With [page] as the one that the Home button opens. */
    fun opening(page: Int): HomeLayout = if (page in 0 until pages) copy(first = page) else this

    /** With every page where [now] has it; one that it doesn't name is no more. */
    private fun paged(now: Map<Int, Int>): HomeLayout = copy(
        tiles = tiles.map { it.copy(page = now.getValue(it.page)) },
        kept = kept.mapNotNullTo(mutableSetOf()) { now[it] },
        first = now[first] ?: 0,
        was = was.filterValues { it.page == DOCKED || it.page in now }.mapValues { (_, place) -> if (place.page == DOCKED) place else place.copy(page = now.getValue(place.page)) },
        wasOut = wasOut.filterValues { it.page in now }.mapValues { (_, place) -> place.copy(page = now.getValue(place.page)) },
    )

    /** Closes up the pages left empty, but for those that a hand added. */
    private fun tidy(): HomeLayout {
        val used = (tiles.map { it.page } + kept).distinct().sorted()
        if (used == used.indices.toList() && wasOut.values.all { it.page in used }) return if (first in 0 until pages) this else copy(first = 0)
        return paged(used.withIndex().associate { (index, page) -> page to index })
    }
}

private fun Tile.sized(large: Boolean): Tile = if (large) copy(w = LARGE, h = LARGE) else copy(w = 1, h = 1)

/** The id of an app in the dock, always the same: what is on the screen for it stays, whatever changes around. On a page it has another. */
private fun inDock(app: String): String = UUID.nameUUIDFromBytes("dock $app".toByteArray()).toString()

/** The id of an app that the dock had no more place for, on its page: the same each time, as the Home of a measure is, and not one of those [taken]. */
private fun outOfDock(app: String, taken: Set<String>): String =
    generateSequence(0) { it + 1 }.map { UUID.nameUUIDFromBytes("out of the dock $it $app".toByteArray()).toString() }.first { it !in taken }
