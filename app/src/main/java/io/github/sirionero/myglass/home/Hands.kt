package io.github.sirionero.myglass.home

import android.content.Context
import android.view.View
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.Taps
import io.github.sirionero.myglass.widget.WidgetSpec
import java.util.UUID
import kotlin.math.roundToInt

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
) {
    fun size(w: Int, h: Int) = Size(w * cellW, h * cellH)
}

/** Where something is on the screen, for whoever asks: what moves doesn't have to say so at every step. */
class Placed {
    var there: LayoutCoordinates? = null
    val bounds: Rect get() = there?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero
}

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
    private val page: () -> Int,
) {
    private val apps = context.myGlass.apps
    private val store = context.myGlass.store

    /** As the Home has measured it. */
    var grid = Grid(0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f)

    private fun app(key: String?): AppEntry? = apps.all.value?.firstOrNull { it.key == key }

    /** An app opens from its icon, which Android wants to know in this view. */
    fun launch(app: AppEntry, icon: Rect?) = apps.launch(app, icon?.toAndroid(), view, ::showLook)

    /** What the icon of myGlass itself does, wherever it is touched: the themes, here, over what is there. */
    private fun showLook() {
        state.screen = Screen.Look
    }

    /** The menu of an app held in the list of all of them, beside where it is. */
    fun ask(app: AppEntry, at: Rect) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        state.listed = Menu(at, app, null, false)
    }

    /** On the page in view, or on the first one after it that has room: the Home goes there. */
    fun addToHome(app: AppEntry) {
        val tile = Tile(id = UUID.randomUUID().toString(), app = app.key)
        store.changeHome { it.add(tile, from = page()) }
        state.show = tile.id
    }

    fun remove(tile: Tile, inDock: Boolean) = store.changeHome { if (inDock) it.fromDock(tile.app.orEmpty()) else it.remove(tile.id) }

    /** What a tap [at] this point of a widget that is [size] large would act on. */
    private fun part(spec: WidgetSpec, at: Offset, size: Size): Part? {
        // The widget is drawn inside its cells, with a little room around it.
        val x = (at.x - grid.room) / (size.width - 2 * grid.room)
        val y = (at.y - grid.room) / (size.height - 2 * grid.room)
        return spec.parts.lastOrNull { it.tap.isNotEmpty() && it.holds(x, y) } ?: spec.parts.firstOrNull { it.tap.isNotEmpty() && spec.parts.size == 1 }
    }

    /** Whether a tap there does anything: only then a tile gives way under the finger. */
    fun answers(tile: Tile, at: Offset, size: Size): Boolean = tile.widget?.let { part(it, at, size) != null } ?: (tile.app != null)

    /** The touches of a [tile], whatever it is by then. */
    fun on(tile: () -> Tile, inDock: Boolean, bounds: () -> Rect) = object : TileTouch {
        override fun tap(at: Offset) {
            val touched = tile()
            val spec = touched.widget
            when {
                state.editing && spec != null -> state.screen = Screen.Editor(spec, touched.id)
                state.editing -> Unit
                spec != null -> part(spec, at, bounds().size)?.let { Taps.run(context, it.tap, apps.all.value.orEmpty(), ::showLook) }
                else -> app(touched.app)?.let { launch(it, iconBox(bounds(), grid.icon, grid.room.takeIf { store.settings.value.names && !inDock })) }
            }
        }

        override fun hold(at: Offset) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            state.menu = Menu(bounds(), app(tile().app), tile(), inDock)
        }

        override fun lift(at: Offset) {
            state.menu = null
            state.editing = true
            val box = bounds()
            state.carried = Carried(tile(), box.topLeft, if (inDock) grid.size(1, 1) else box.size, inDock)
        }

        override fun drag(by: Offset) {
            state.carried?.let { it.at += by }
        }

        override fun drop() {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            putDown()
        }

        override fun giveUp() {
            state.carried = null
        }
    }

    private fun putDown() {
        val carried = state.carried ?: return
        state.carried = null
        val key = carried.tile.app
        if (key != null && carried.centre.y > grid.dockTop) {
            val at = ((carried.centre.x - grid.left) / grid.cellW).toInt()
            store.changeHome { old ->
                val with = old.toDock(key, at)
                if (key in with.dock) with.remove(carried.tile.id) else old
            }
            return
        }
        val col = ((carried.at.x - grid.left) / grid.cellW).roundToInt()
        val row = ((carried.at.y - grid.top) / grid.cellH).roundToInt()
        val to = page()
        store.changeHome { old ->
            val from = if (carried.fromDock && key != null) old.fromDock(key) else old
            from.put(carried.tile, to, col, row)
        }
    }
}

private fun Rect.toAndroid() = android.graphics.Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
