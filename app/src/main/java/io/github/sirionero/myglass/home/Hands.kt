package io.github.sirionero.myglass.home

import android.content.Context
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.toSize
import io.github.sirionero.myglass.MyGlass
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.Seat
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.playing.Key
import io.github.sirionero.myglass.playing.Players
import io.github.sirionero.myglass.playing.Playing
import io.github.sirionero.myglass.playing.Sight
import io.github.sirionero.myglass.playing.Touch
import io.github.sirionero.myglass.playing.touch
import io.github.sirionero.myglass.playing.which
import io.github.sirionero.myglass.search.Kinds
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Push
import io.github.sirionero.myglass.widget.Agenda
import io.github.sirionero.myglass.widget.Agendas
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.Taps
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.agenda
import io.github.sirionero.myglass.widget.inset
import io.github.sirionero.myglass.widget.listed
import io.github.sirionero.myglass.widget.playing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/** Where everything on the Home lies, in pixels. */
data class Grid(
    val left: Float,
    val top: Float,
    val cellW: Float,
    val cellH: Float,
    val dockTop: Float,
    val dockH: Float,
    /** The side of an icon, and the room around what is drawn in a cell. */
    val icon: Float,
    val room: Float,
    /** How many cells there are in a row; and how wide a place of the dock is, which is a cell or less. */
    val cols: Int,
    val dockW: Float,
    /** How far under an icon its name ends, where it has one, and the [letters] of it, but for their tails. */
    val under: Float = 0f,
    val letters: Float = under,
) {
    fun size(w: Int, h: Int) = Size(w * cellW, h * cellH)
}

/** Where something is on the screen, for whoever asks: what moves doesn't have to say so at every step. */
class Placed {
    var there: LayoutCoordinates? = null
    val bounds: Rect get() = there?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero

    /** Also with the part of it that has scrolled out of sight. */
    val whole: Rect get() = there?.takeIf { it.isAttached }?.let { Rect(it.positionInWindow(), it.size.toSize()) } ?: Rect.Zero
}

/** What is seen on the Home now, wherever a tile can be put: the pages and the dock, and whether the apps of the pages have their [names] under them, and those of the dock. */
class Shown(val tiles: List<Tile>, val dock: List<Tile>, val names: Boolean, val dockNames: Boolean = false)

/** Where the picture of the tile with this [id] is in the window, when the Home is in its place. */
internal fun Grid.placeOf(id: String, shown: Shown): Rect? {
    val index = shown.dock.indexOfFirst { it.id == id }
    if (index >= 0) return picture(shown.dock[index], docked(index, shown.dock.size), shown.dockNames)
    return shown.tiles.firstOrNull { it.id == id }?.let { picture(it, cells(it), shown.names) }
}

/**
 * The one way by which a hand changes the Home, with a finger, from a menu, from the page of the widgets, or by a name for
 * whom doesn't see it. While the Home is being changed what it does can be undone ([Undo]), and then the Home goes to the page
 * of this tile, [at] which it was done: where that is again, or was until then.
 */
internal fun MyGlass.byHand(state: HomeState, at: String?, how: (HomeLayout) -> HomeLayout) = if (state.editing) undo.step(at, how) else store.changeHome(how)

/**
 * What the fingers do on the Home. There is one for all of it, always the same, and what it needs to know it looks up
 * when it is touched: a tile is given the same thing each time it is composed, and isn't composed again for it.
 */
@Stable
class Hands(
    private val context: Context,
    private val view: View,
    private val haptics: HapticFeedback,
    private val state: HomeState,
    val unfold: Unfold,
    val frame: SizeFrame,
    private val scope: CoroutineScope,
    private val page: () -> Int,
) {
    private val apps = context.myGlass.apps
    private val store = context.myGlass.store
    private val steps = context.myGlass.undo

    /** As the Home has measured it. */
    var grid = Grid(0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 1, 1f)
    var shown = Shown(emptyList(), emptyList(), true)

    /** What a tile of the Home is called, or an app in one of its folders. */
    var called: (Tile) -> String? = { null }

    /** Where the apps of the open folder lie, and how far they have been scrolled. */
    var opened: Opened? = null
    var scrolled: () -> Float = { 0f }

    /** What each app of the phone is for, asked of Android when an app is picked up: it takes a moment, and a new folder wants to know at once. */
    private var kinds: Kinds? = null

    /** The slabs of the folders, or of those that would be made, by the ids of their tiles. */
    private val slabs = HashMap<String, Push>()
    private var near: String? = null
    private var waiting: Job? = null

    /** Where this Home is, for what is put on it while another app is in front. */
    private val seat = Seat({ page() }, { state.grid })

    init {
        apps.pins.seat = seat
        // What an app has put on the Home, with a yes of the user, while it was in front: the Home is on its page when they
        // come back, as for an app added from the list. A frame after it is back: the Home button, that brought it, has
        // set it on its way to the page that it opens by then, and what is asked last is where it stays. A Home that is
        // not in view has no frames: by the time it does, the one that was there has gone to that page, and nothing is
        // left to say.
        scope.launch {
            apps.pins.returned.collect {
                withFrameNanos { }
                apps.pins.arrived()?.let { state.show = it }
            }
        }
    }

    /**
     * This Home is no more: where it was is still said, until another one is in its place, but not by itself. It would be
     * kept for that, with the window that it had.
     */
    fun leave() {
        if (apps.pins.seat !== seat) return
        val last = page()
        val cells = state.grid
        apps.pins.seat = Seat({ last }, { cells })
    }

    /** An app, or what an app put on the Home, which is an icon as they are. */
    private fun app(key: String?): AppEntry? = apps.all.value?.firstOrNull { it.key == key } ?: apps.pins.entries.value[key]

    /** Whether an app is seen on the Home: not one of a profile that is locked. */
    private fun here(key: String) = app(key) != null

    private fun fresh() = UUID.randomUUID().toString()

    /** An app opens from its icon, which Android wants to know in this view. */
    fun launch(app: AppEntry, icon: Rect?) {
        // Of two Homes, the one that was last used.
        apps.pins.seat = seat
        apps.launch(app, icon?.toAndroid(), view, ::showLook)
    }

    /** What the icon of myGlass itself does, wherever it is touched: the themes, here, over what is there. */
    private fun showLook() {
        state.screen = Screen.Look
    }

    /**
     * The menu of an app held in the list of all of them, beside where it is, [at]. That scrolls behind its [field], which ends
     * so far down. Its icon is at the top of its place, as large as on the Home, or lies in [picture] where that says: on a
     * collection, which can have it larger, on [glass]. One [from] a collection that is open is as one in a folder that is
     * open, which has said where it is ([opened]). One [bare] has no badge there: on the glass of the private space.
     */
    fun ask(app: AppEntry, at: Rect, field: Int, picture: Rect? = null, from: Origin = Origin.Page, glass: Boolean = false, bare: Boolean = false) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        // There an icon is at the top of its place.
        val drawn = picture ?: grid.copy(room = 0f).drawn(Tile(app.key, app.key), at, named = true)
        state.listed = Menu(at, app, null, from = from, picture = drawn, field = field.toFloat(), glass = glass, bare = bare)
    }

    /** What a [menu] doesn't lie across, from the top of the screen: the dock, for one of what is on a page. */
    fun floor(menu: Menu): Float? = grid.dockTop.takeIf { menu.from == Origin.Page }

    /** The columns that a [menu] has its sides on the lines of: those of the page, or of the folder that is open for what is in it. */
    fun columns(menu: Menu): Columns =
        opened?.takeIf { menu.from is Origin.In }?.let { Columns(it.view.left, it.cell.width, ABREAST, most = grid.cellW * grid.cols) } ?: Columns(grid.left, grid.cellW, grid.cols)

    /** See [byHand]. */
    fun change(at: String?, how: (HomeLayout) -> HomeLayout) = context.myGlass.byHand(state, at, how)

    /**
     * The Home is again as it was before the last thing that a hand did to it, while it is being changed: what has moved goes back
     * before the eyes, and the page turns to where that was. Not while a finger has something of it.
     */
    fun undo() {
        if (state.carried != null || state.trial != null) return
        frame.goes()
        val there = apps.all.value?.mapTo(HashSet()) { it.key }
        val now = store.settings.value.home
        // An app that is gone meanwhile doesn't come back with it.
        val undone = steps.undo(frame.touched) { home -> if (there == null) home else home.back(now, there) } ?: return
        // Saved now, and not in a moment with all the rest: if myGlass ended before, the file would be the one without it.
        Thread { store.flush() }.start()
        state.taken = null
        state.undone++
        if (undone.page != page()) state.follow = undone.page
    }

    /** On the page in view, or on the first one after it that has room: the Home goes there. */
    fun addToHome(app: AppEntry) {
        val tile = Tile(id = fresh(), app = app.key)
        change(tile.id) { it.add(tile, from = page()) }
        state.show = tile.id
    }

    /** Takes a tile away from where it is: an app of a folder goes on the Home, near it. A folder, that has much in it, only when the user has said so. */
    fun remove(tile: Tile, from: Origin) {
        when {
            tile.folder != null -> state.leaving = tile to from
            from is Origin.In -> {
                state.taken = called(tile)
                fresh().let { id -> spread(from.folder) { it.takenOut(from.folder, tile.app.orEmpty(), page(), id) } }
            }
            else -> takeAway(tile, from)
        }
    }

    /** A finger came down [at] this point of the Home, while it is changed, and went nowhere: the tile whose button it meant goes, if it meant one ([SizeFrame.press]). */
    fun press(at: Offset): Boolean = frame.press(at) { remove(it.tile, it.from) }

    fun takeAway(tile: Tile, from: Origin) {
        state.taken = called(tile)
        change(tile.id) { if (from == Origin.Dock) it.fromDock(tile.entry) else it.remove(tile.id) }
    }

    fun split(folder: String) = spread(folder) { it.split(folder, page(), ::fresh) }

    /** Puts apps of a [folder] on the Home. Those that have no room on the page in view are on another one: the Home goes there, once the folder is closed. */
    private fun spread(folder: String, how: (HomeLayout) -> HomeLayout) {
        val before = store.settings.value.home
        change(folder, how)
        val gone = store.settings.value.home.beyond(page(), before) ?: return
        unfold.close()
        state.follow = gone.page
    }

    /** What [tile], an app, can go into or make a folder with, for whom doesn't carry it there: every folder, and the other apps in view. */
    fun company(tile: Tile): List<Tile> {
        val apps = (shown.tiles.filter { it.page == page() } + shown.dock).filter { it.app != null && it.app != tile.app }
        return (shown.tiles + shown.dock).filter { it.folder != null } + apps
    }

    /** Moves an app of a folder one place back or on, among those that are seen. */
    fun shift(folder: String, app: String, by: Int) = change(folder) { home ->
        val apps = home.tile(folder)?.folder?.apps.orEmpty().filter(::here)
        home.arranged(folder, app, apps.indexOf(app) + by, ::here)
    }

    /** The room that the parts of a widget have in its [tile], which is [size] large: it is drawn inside its cells, with a little room around it, and further in on a pane that came under it. */
    private fun room(tile: Tile, spec: WidgetSpec, size: Size): Rect =
        Rect(Offset.Zero, size).deflate(grid.room + spec.base.inset(state.stands.all[tile.id]?.came == true) * context.resources.displayMetrics.density)

    /** What a tap [at] this point of a widget that is [size] large would act on. */
    private fun part(tile: Tile, spec: WidgetSpec, at: Offset, size: Size): Part? {
        val room = room(tile, spec, size)
        val x = (at.x - room.left) / room.width
        val y = (at.y - room.top) / room.height
        fun Part.takes() = tap.isNotEmpty() || kind == PartKind.Playing || kind == PartKind.Agenda
        return spec.parts.lastOrNull { it.takes() && it.holds(x, y) } ?: spec.parts.singleOrNull()?.takeIf { it.takes() }
    }

    /** A finger on what plays: on this [key] of it, or beside them all, and what that [does]: nothing where the key has no answer. */
    private class OnPlaying(val key: Key?, val does: Touch?)

    /** What is under a finger [at] this point of the widget of this [tile], where that is what plays, which it shows as [sight]. A key reaches a little out of its part, but not into another that takes the touch. */
    private fun playing(tile: Tile, spec: WidgetSpec, at: Offset, size: Size, sight: Sight?): OnPlaying? {
        val playing = sight?.playing ?: return null
        val on = part(tile, spec, at, size)
        if (on != null && on.kind != PartKind.Playing) return null
        val room = room(tile, spec, size)
        val dp = context.resources.displayMetrics.density
        val stand = state.stands.all[tile.id] ?: Stand.before(spec.base, tile.panel)
        val key = spec.playing().asReversed().firstNotNullOfOrNull { index ->
            val laid = spec.base.playing(spec.parts[index], room.size / dp, stand, context.resources.configuration.fontScale)
            laid.layout.key((at - room.topLeft) / dp - laid.at, playing.which)
        }
        return if (on == null && key == null) null else OnPlaying(key, playing.touch(key))
    }

    /**
     * What a tap [at] this point of the widget of this [tile] does, where it is on the events: where Android doesn't let myGlass read
     * the calendar it asks, and where there is no calendar to read it tells why; on the row of an event it opens that, and elsewhere
     * the calendar. Null away from them.
     */
    private fun dated(tile: Tile, spec: WidgetSpec, at: Offset, size: Size): (() -> Unit)? {
        if (part(tile, spec, at, size)?.kind != PartKind.Agenda) return null
        val known = when (val now = Agendas.of(context).now.value) {
            Agenda.Refused -> return { state.dating = true }
            is Agenda.NoCalendar -> return { state.calendarless = true }
            is Agenda.Known -> now
            null -> null
        }
        val room = room(tile, spec, size)
        val dp = context.resources.displayMetrics.density
        val event = known?.let {
            val listed = known.listed()
            spec.agenda().asReversed().firstNotNullOfOrNull { index ->
                val laid = spec.base.agenda(spec.parts[index], room.size / dp, stand(tile, spec), context.resources.configuration.fontScale)
                // As it is drawn, with how many the calendar has beyond those read: where some of today's have no room the line
                // of today may give way to it, and the rows be higher.
                laid.layout.at((at - room.topLeft) / dp - laid.at, laid.layout.lines(listed, known.beyond))
            }
        }
        return if (event != null) {
            { open(event) }
        } else {
            { Taps.run(context, "calendar", apps.all.value.orEmpty(), ::showLook) }
        }
    }

    /** The room that the parts of a widget have in its [tile], which is [size] large, in dp: for who reads it out. */
    fun room(tile: Tile, spec: WidgetSpec, size: DpSize): Size {
        val dp = context.resources.displayMetrics.density
        return room(tile, spec, Size(size.width.value * dp, size.height.value * dp)).size / dp
    }

    /** How a widget stands on the Home, or, until that is known, as its file wants it. */
    fun stand(tile: Tile, spec: WidgetSpec): Stand = state.stands.all[tile.id] ?: Stand.before(spec.base, tile.panel)

    /** Opens that time of an event in the calendar of the phone. That it was opened from here is written nowhere. */
    fun open(event: Event) = Taps.event(context, event)

    /** Has the app that plays do what is on this [key]. What is shown changes when it says that it has. */
    fun press(key: Key, sight: Sight) {
        val stops = key == Key.Play && (sight.playing as? Playing.Song)?.plays == true
        haptics.performHapticFeedback(if (stops) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        Players.of(context).press(key)
    }

    /** Opens the app that plays. That it was this one is written nowhere. */
    fun open(sight: Sight) {
        sight.app?.let { apps.launch(it, null, view, ::showLook, quiet = true) }
    }

    /** What gives way under a finger [at] this point of a [tile]: [all] of it, or only a key of what plays, that it shows as [sight]; and nothing where there is no answer. */
    fun under(tile: Tile, at: Offset, size: Size, sight: Sight?, all: Push): Push? {
        val on = tile.widget?.let { playing(tile, it, at, size, sight) } ?: return all.takeIf { answers(tile, at, size) }
        return (if (on.key == null) all else sight?.push(on.key)).takeIf { on.does != null }
    }

    /** The app that a large folder has in its own place [at] this point of its [cells], and where its small icon is. */
    private fun alone(tile: Tile, at: Offset, cells: Rect, named: Boolean): Pair<AppEntry, Rect>? {
        if (!tile.large) return null
        val apps = tile.apps.mapNotNull(::app)
        val slab = grid.picture(tile, cells, named)
        val minis = Minis.large(slab.height / slab.width, apps.size)
        val place = minis.place((cells.topLeft + at - slab.topLeft) / slab.width)?.takeIf { it < minis.alone } ?: return null
        val icon = minis.square(place)
        return apps.getOrNull(place)?.let { it to Rect(slab.topLeft + icon.topLeft * slab.width, slab.topLeft + icon.bottomRight * slab.width) }
    }

    /** Whether a tap there does anything: only then a tile gives way under the finger. */
    private fun answers(tile: Tile, at: Offset, size: Size): Boolean =
        tile.widget?.let { part(tile, it, at, size)?.run { tap.isNotEmpty() || kind == PartKind.Agenda } == true } ?: (tile.app != null || tile.folder != null)

    /** What the tile with this id is drawn with when an app is held over it, and while it comes back from that. */
    fun slab(id: String): Push = slabs.getOrPut(id) { Push(scope, Motion.SLAB) }

    /** The touches of a [tile], whatever it is by then, that is [from] there, and shows what plays as [sight] if it does. */
    fun on(tile: () -> Tile, from: Origin, sight: Sight? = null, bounds: () -> Rect) = object : TileTouch {
        /** The icons of the dock have their names only where the user wants them there, and those in a folder always have. */
        private val named: Boolean get() = from is Origin.In || from == Origin.Page && shown.names || from == Origin.Dock && shown.dockNames

        override fun tap(at: Offset) {
            val touched = tile()
            val spec = touched.toEdit
            when {
                touched.folder != null -> {
                    // It opens also while the Home is edited: what is in it can be moved and taken away too.
                    val one = if (state.editing) null else alone(touched, at, bounds(), named)
                    if (one == null) unfold.open(touched.id) else launch(one.first, one.second)
                }
                // The first tap puts the frame around it, and the next one opens the editor.
                spec != null && (state.editing || state.sizing == touched.id) -> if (!frame.choose(touched)) {
                    state.unframe()
                    state.screen = Screen.Editor(spec, touched.id)
                }
                state.editing -> Unit
                spec != null -> {
                    val on = playing(touched, spec, at, bounds().size, sight)
                    val events = if (on == null) dated(touched, spec, at, bounds().size) else null
                    if (events != null) {
                        events()
                    } else if (on == null || sight == null) {
                        part(touched, spec, at, bounds().size)?.let { Taps.run(context, it.tap, apps.all.value.orEmpty(), ::showLook) }
                    } else {
                        when (val does = on.does) {
                            null -> Unit
                            is Touch.Press -> press(does.key, sight)
                            Touch.Open -> open(sight)
                            Touch.Allow -> state.allowing = true
                        }
                    }
                }
                else -> app(touched.app)?.let { launch(it, iconBox(bounds(), grid.icon, grid.room.takeIf { named })) }
            }
        }

        override fun press(at: Offset) = this@Hands.press(bounds().topLeft + at)

        override fun hold(at: Offset) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            state.unframe()
            // Beside what is seen of it; of one in the dock, over all of the dock.
            val held = tile()
            val there = bounds()
            state.menu = Menu(if (from == Origin.Dock) there else grid.seen(held, there, named), app(held.app), held, from, grid.drawn(held, there, named))
        }

        override fun lift(at: Offset) {
            // On a Home that is locked nothing is picked up: what was held keeps its menu.
            if (store.settings.value.locked) return
            val box = bounds()
            // The Home has gone away under this finger, and all that was on it: there is nothing to pick up.
            if (box.isEmpty) return
            // What another finger had stays where it was, and nothing waits for it any more.
            letGo()
            state.unframe()
            state.menu = null
            state.editing = true
            if (tile().app != null) scope.launch { kinds = learnt() }
            // Out of the dock it is as large as a cell of a page, around the picture that the finger took: that stays under it.
            val cells = if (from == Origin.Dock) grid.lifted(box, named) else box
            state.carried = Carried(tile(), cells.topLeft, cells.size, from, named, hold = at + (box.topLeft - cells.topLeft))
        }

        override fun drag(by: Offset) {
            val carried = state.carried ?: return
            carried.at += by
            feel()
        }

        override fun drop() {
            // On a Home that is locked the finger that moved had nothing in it: nothing is put down, and nothing is felt.
            if (state.carried != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            putDown()
        }

        override fun giveUp() = letGo()
    }

    /**
     * The touches of an action in the menu of its app, read as the icon that [read] gives, or not yet. A tap [start]s it.
     * Held and then moved it is in the fingers as an icon of the Home is, to be put down on a page, in the dock or in a
     * folder. The menu it came out of, a row of which is where the finger is, is [hidden] and not closed: what is under a
     * finger stays where it is until the finger leaves, or the touch ends there.
     */
    fun action(read: () -> AppEntry?, bounds: () -> Rect, start: () -> Unit, hidden: () -> Unit) = object : TileTouch {
        /** Whether this touch took it: not one that has no picture yet, in the first moment of its menu. */
        private var taken = false

        override fun tap(at: Offset) = start()

        override fun hold(at: Offset) {
            // Nothing says that it can be carried where it can't.
            if (!store.settings.value.locked) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }

        override fun lift(at: Offset) {
            val row = bounds()
            // On a Home that is locked nothing is carried onto it either, as nothing is picked up there: put down, it would
            // move what is under it, or make a folder of it. The menu stays, with the line that unlocks.
            val entry = read().takeUnless { store.settings.value.locked }
            taken = entry != null && !row.isEmpty
            if (entry == null || row.isEmpty) return
            letGo()
            apps.pins.lift(entry)
            hidden()
            // Of an app in a folder: the folder closes, and what was behind it is where the action can go.
            unfold.close()
            state.editing = true
            scope.launch { kinds = learnt() }
            // An icon of the Home in its cell, with the middle of its picture under the finger.
            val size = grid.size(1, 1)
            val middle = iconBox(Rect(Offset.Zero, size), grid.icon, grid.room.takeIf { shown.names }).center
            state.carried = Carried(Tile(id = fresh(), app = entry.key), row.topLeft + at - middle, size, Origin.Menu, shown.names, hold = middle)
        }

        override fun drag(by: Offset) {
            val carried = state.carried ?: return
            carried.at += by
            feel()
        }

        override fun drop() {
            if (!taken) return
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            putDown()
            state.menu = null
        }

        override fun giveUp() {
            if (!taken) return
            letGo()
            state.menu = null
        }
    }

    /** An action of an app on the Home, for whom doesn't carry it there: as an app added from the list. */
    fun addAction(entry: AppEntry) {
        apps.pins.lift(entry)
        addToHome(entry)
    }

    /**
     * What is in the fingers may be over something else by now: it was moved, or what is under it was. In the open folder
     * the others make room for it; out of it the folder closes, and from there on it is over the Home, where the slab of a
     * folder comes out under what it would go into.
     */
    fun feel() {
        val carried = state.carried ?: return
        val open = opened
        if (carried.from is Origin.In && unfold.wanted && open != null) {
            val before = unfold.gap
            // The finger, and not the middle of the app: of one in a row that is cut off that can be out of the panel already.
            if (open.panel.contains(carried.finger)) {
                unfold.gap = open.place(carried.centre, scrolled())
                if (before >= 0 && unfold.gap != before) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            } else {
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                // The others close the hole it leaves, as they are on the folder that they go back to.
                unfold.gap = open.count - 1
                unfold.close()
            }
            return
        }
        over(carried, (landing(carried) as? Landing.Into)?.id)
    }

    /** Where [carried] would land. */
    private fun landing(carried: Carried): Landing =
        grid.landing(carried.tile, carried.at, carried.size, shown.names, carried.named, Under(page(), shown.tiles, shown.dock, shown.dockNames), carried.over)

    private fun over(carried: Carried, id: String?) {
        if (id == near) return
        near = id
        waiting?.cancel()
        carried.over?.let { slab(it).up(false) }
        carried.over = null
        if (id != null) waiting = scope.launch {
            delay(Motion.FOLDER_WAITS)
            carried.over = id
            slab(id).down()
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        }
    }

    /** Nothing is in the fingers any more, and no slab waits for it. */
    fun letGo() {
        waiting?.cancel()
        near?.let { slab(it).up(true) }
        near = null
        unfold.gap = -1
        state.carried = null
    }

    private fun putDown() {
        val carried = state.carried ?: return letGo()
        val from = carried.from
        val app = carried.tile.app
        if (from is Origin.In && app != null && unfold.wanted) {
            val to = unfold.gap
            if (to >= 0) change(from.folder) { it.arranged(from.folder, app, to, ::here) }
        } else {
            land(carried.tile, from, landing(carried), iconBox(Rect(carried.at, carried.size), grid.icon, grid.room.takeIf { carried.named }).scaled(Motion.HELD, carried.centre))
        }
        letGo()
    }

    /**
     * Puts a [tile], that is [from] there and [seen] at that place, where it goes. What goes into a folder does it before
     * the eyes; and of one that is made this way it is said what it is for.
     */
    fun land(tile: Tile, from: Origin, to: Landing, seen: Rect? = grid.placeOf(tile.id, shown)) {
        val old = store.settings.value.home
        val fresh = fresh()
        val coming = (to as? Landing.Into)?.let { coming(tile, seen, it.id) }
        change(lookedFor(tile, from, to, fresh)) { it.landed(tile, from, to, fresh) }
        if (to !is Landing.Into) return
        val now = store.settings.value.home
        // In the dock what was an app is another tile now, which has the slab that was under that app.
        val made = if (now.tile(to.id)?.folder != null) to.id else fresh
        if (coming != null && now !== old) state.arrival = Arrival(made, coming)
        if (old.tile(to.id)?.app == null || now.tile(made)?.folder == null) return
        if (made == fresh) slabs.remove(to.id)?.let {
            slabs[fresh] = it
            it.up(true)
        }
        // Without a wait for what is known: then it has its name from the first time it is seen.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val known = kinds ?: learnt()
            // Of the same thing that made it: undone, that is undone whole, and what was done to the folder since leaves it its word.
            steps.amend { home ->
                val folder = home.tile(made)?.folder
                if (folder == null || folder.kind != null) home else home.kind(made, FolderKind.of(folder.apps.mapNotNull(::app).map(known::get)))
            }
        }
    }

    /** Where the icons are that go to a small place on the slab of the folder [id]: that of [tile], and that of the app which was there on its own. */
    private fun coming(tile: Tile, seen: Rect?, id: String): Map<String, Rect>? {
        val slab = grid.placeOf(id, shown) ?: return null
        val large = asMuch(slab(id).scale, slab.width / grid.icon)
        val under = (shown.tiles + shown.dock).firstOrNull { it.id == id }?.app
        return buildMap {
            if (tile.app != null && seen != null) put(tile.app, seen.on(slab, large))
            if (under != null) put(under, slab.scaled(2f - large).on(slab, large))
        }
    }

    private suspend fun learnt(): Kinds = withContext(Dispatchers.IO) { Kinds.read(context) }
}

private fun Rect.toAndroid() = android.graphics.Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
