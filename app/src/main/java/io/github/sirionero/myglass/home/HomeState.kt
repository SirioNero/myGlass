package io.github.sirionero.myglass.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.ui.Measured
import io.github.sirionero.myglass.widget.Standing
import io.github.sirionero.myglass.widget.WidgetSpec

/** What covers the Home. Its [word] says which it is, the same one every time that myGlass runs. */
sealed class Screen(val word: String) {
    data object Look : Screen("look")
    data object Gallery : Screen("gallery")

    /** The pages of the Home all together, and its measure: opened from the Home while it is changed. */
    data object Pages : Screen("pages")

    /** Opened from [Look], and goes back to it. */
    data object Licenses : Screen("licenses")

    /** How fluid the Home is, in numbers. Opened from [Look] too, and by itself when it has measured it. */
    data object Measures : Screen("measures")

    /** [tile] is the widget being changed, or null for a new one. */
    data class Editor(val spec: WidgetSpec, val tile: String?) : Screen("editor")

    companion object {
        /** The screen of a [word], to open it again. Not the editor, which would come back without what was being made there. */
        fun of(word: String?): Screen? = listOf(Look, Gallery, Pages, Licenses, Measures).firstOrNull { it.word == word }
    }
}

/**
 * The menu of an app, a widget or a folder, beside what was held, and where that is [from]. Its [picture] is in this place of the
 * window, and stays as it is while the rest of the screen gets darker; null for a menu of nothing that is seen. An app in the
 * list of all of them may have gone up behind the [field], which ends so far down and gets darker too.
 */
data class Menu(val anchor: Rect, val app: AppEntry?, val tile: Tile?, val from: Origin = Origin.Page, val picture: Rect? = null, val field: Float = 0f) {
    val growth = Growth()
}

/** How much there is by now of a menu, and of the shade that comes with it, over the Home and under a widget: read only where they are drawn. */
@Stable
class Growth {
    private val open = Animatable(0f)

    /** An action has gone into the fingers: the menu is not seen any more, but it is there until they let go. */
    var away by mutableStateOf(false)

    /** How large the menu is, of what it will be, and how much of it is seen. */
    val large: Float get() = 0.7f + 0.3f * open.value
    val seen: Float get() = if (away) 0f else open.value.coerceIn(0f, 1f)

    suspend fun comes() {
        open.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f))
    }
}

/**
 * A tile in the user's fingers: [at] is its corner on the screen. It changes at every step of the finger and is read only
 * where the tile is drawn, so that the Home is composed again when a tile is lifted and dropped, and not in between.
 *
 * @param from where it was taken
 * @param named whether it has its name under its icon
 * @param hold where the finger is on it, from its corner
 */
@Stable
class Carried(val tile: Tile, at: Offset, val size: Size, val from: Origin, val named: Boolean, private val hold: Offset) {
    var at by mutableStateOf(at)
    val centre: Offset get() = at + Offset(size.width / 2, size.height / 2)
    val finger: Offset get() = at + hold

    /** What it goes into if it is let go, by its id, once the slab of that folder is out. */
    var over by mutableStateOf<String?>(null)
}

@Stable
class HomeState {
    var editing by mutableStateOf(false)
    var menu by mutableStateOf<Menu?>(null)

    /** The menu of an app in the list of all of them, which is another one. */
    var listed by mutableStateOf<Menu?>(null)

    /** Where the app of that menu can go: the folders there are, and the apps it can make one with. */
    var filing by mutableStateOf<Menu?>(null)

    /** What was last taken away from a Home that is being changed, by its name: it is said to who doesn't see it go. */
    var taken by mutableStateOf<String?>(null)

    /** How many things were undone on it so far: that is said to them too. */
    var undone by mutableIntStateOf(0)

    /** The folder that the user wants to take away with all that is in it, and where it is from: they are asked first. */
    var leaving by mutableStateOf<Pair<Tile, Origin>?>(null)
    var carried by mutableStateOf<Carried?>(null)

    /**
     * How each widget of myGlass stands where it is, by the id of its tile: whether it has a pane under it, and the
     * colours that are read there ([Stands]). Whole, and another one only when something in it is different. It was said
     * of a theme and a wallpaper: who draws them asks how they stand on those that there are ([Standing.on]).
     */
    var stands by mutableStateOf(Standing())

    /** What has just gone into a folder, until it is in its place there. */
    var arrival by mutableStateOf<Arrival?>(null)
    var screen by mutableStateOf<Screen?>(null)

    /** A tile just added: the Home goes to its page. */
    var show by mutableStateOf<String?>(null)

    /** The page to which something has just gone before the eyes, or on which it is back, or from which it goes: the Home turns to it. */
    var follow by mutableStateOf<Int?>(null)

    /** The page that is in front: who draws the Home in small, to choose its measure, draws that one. */
    var page by mutableIntStateOf(0)

    /** The page that the Home is asked for: the one that was in front, where another measure or another order of the pages has taken it. */
    var turn by mutableStateOf<Int?>(null)

    /**
     * Counts the presses of the Home button, which bring everything back to the first page. Each of them closes the screen
     * that was opened: what was left as it was on one of before is not for one that is opened after, and each is known by
     * how many there had been when it came ([opens]). Not by how many there are: the themes of the first time stay, the same
     * ones, for who comes back to them from another app with that button.
     */
    var homePresses by mutableStateOf(0)

    /** That number for each screen, by its word: of one that was opened twice, the last. */
    private val opened = mutableMapOf<String, Int>()

    /** Counts what sets the Home in motion without a finger on it: the Home button, and going back. */
    var stirs by mutableIntStateOf(0)

    /** The widget whose size is being changed, by the id of its tile: it has the [SizeFrame] around it. */
    var sizing by mutableStateOf<String?>(null)

    /** The Home as it will be if the finger that holds a side of that widget lets go now: it is the one that is seen. Null while none does. */
    var trial by mutableStateOf<HomeLayout?>(null)

    /** The Home is being measured while it is used, and what was seen of it the last time. */
    var measuring by mutableStateOf(false)
    var measured by mutableStateOf<Measured?>(null)

    /** The cells of this screen, in dp, once the Home has measured them. */
    var grid: CellGrid? = null

    /** The time of the touch that came down on something that scrolls by itself, in the widget of another app. */
    var guestScroll = -1L

    /**
     * Sends back to the Home, to be measured: the Home as it is used. Most get to that page while they change the Home,
     * and there the list of the apps doesn't open.
     */
    fun measure() {
        editing = false
        unframe()
        screen = null
        measuring = true
    }

    /** The frame goes, and with it the size that a finger was only trying: everything is as it was. */
    fun unframe() {
        trial = null
        sizing = null
    }

    /** A [screen] comes over the Home: gives what it is known by for as long as it is there. */
    fun opens(screen: Screen?): Int = homePresses.also { if (screen != null) opened[screen.word] = it }

    /** What the screen that is over the Home now is known by; with none there, what one that came now would be. */
    fun opening(settings: Settings): Int = over(settings)?.let { opened[it.word] } ?: homePresses

    /**
     * As it was when Android ended myGlass, by the word of the screen that was open and the [presses] it was known by. It
     * does it to have its memory, also while a selector of files that was opened from here is in front; then it makes the
     * Home again to give it what was chosen, and only the button that asked for it can take it.
     */
    fun again(word: String?, presses: Int) {
        screen = Screen.of(word)
        homePresses = presses
    }

    /** What covers the Home now. With nothing opened, the themes of the first time until they are closed. */
    fun over(settings: Settings): Screen? = screen ?: Screen.Look.takeIf { settings.welcome }

    fun home() {
        editing = false
        menu = null
        listed = null
        filing = null
        leaving = null
        carried = null
        screen = null
        unframe()
        follow = null
        homePresses++
        stirs++
    }
}
