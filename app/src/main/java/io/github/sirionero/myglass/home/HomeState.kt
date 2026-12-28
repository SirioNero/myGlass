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
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.widget.Standing
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What covers the Home. Its [word] says which it is, the same one every time that myGlass runs. */
sealed class Screen(val word: String) {
    /**
     * The first time: three Homes, the user's own, in three themes, and the way to make myGlass the Home. It is there for as
     * long as the settings say so ([Settings.welcome]), in every Home that Android opens, and not because it was open.
     */
    data object Welcome : Screen("welcome")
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
 * list of all of them may have gone up behind the [field], which ends so far down and gets darker too. One held on [glass]
 * was flat there, as on a collection of the list. One held [bare] was flat there and had no badge, as an app of the private
 * space on its glass, which says whose it is.
 */
data class Menu(val anchor: Rect, val app: AppEntry?, val tile: Tile?, val from: Origin = Origin.Page, val picture: Rect? = null, val field: Float = 0f, val glass: Boolean = false, val bare: Boolean = false) {
    val growth = Growth()
}

/**
 * How much there is by now of a menu, of the slab that comes with it over the Home and under a widget, and of the copy of what
 * it is of, lifted over that: read only where they are drawn. The menu and the slab come together, and go together. The copy
 * grows from the size that what is held had to that of what is carried, a little past it on the way; and going it is back to
 * the size of what is under it before the menu goes, which is when [goes] is over.
 */
@Stable
class Growth {
    private val open = Animatable(0f)
    private var slab = Animatable(0f)
    private var lift = Animatable(0f)
    private var rise = Animatable(0f)

    /** An action has gone into the fingers: the menu is not seen any more, but it is there until they let go. */
    var away by mutableStateOf(false)

    /** A touch out of it, or Back: it is on its way out, and is there until [goes] is over. */
    var leaving by mutableStateOf(false)
        private set

    /** How large the menu is, of what it will be, and how much of it is seen. */
    val large: Float get() = 0.7f + 0.3f * open.value
    val seen: Float get() = if (away) 0f else open.value.coerceIn(0f, 1f)

    /** How much there is of the slab. */
    val shade: Float get() = if (away) 0f else slab.value.coerceIn(0f, 1f)

    /**
     * How large the copy is, of what it is of, which was [from] so large under the finger: from there to [Motion.HELD], and
     * back to as large as that is by then, which it is to the last bit.
     */
    fun lifted(from: Float): Float = 1f + (Motion.HELD - from) * (lift.value - restOf(from))

    /** How much there is of the shadow that the copy casts for being lifted, from 0 to 1. */
    val risen: Float get() = rise.value.coerceIn(0f, 1f)

    suspend fun comes() {
        coroutineScope {
            launch { open.animateTo(1f, COMES) }
            launch { slab.animateTo(1f, COMES) }
            launch { lift.animateTo(1f, Motion.Bounce) }
            launch { rise.animateTo(1f, Motion.Bounce) }
        }
    }

    fun leave() {
        leaving = true
    }

    /**
     * The menu and the slab fade, and the copy of what it was held [from] so large goes back to its size, if there is one: it
     * is over when that is still, and what is under it is the same.
     */
    suspend fun goes(from: Float?) {
        coroutineScope {
            launch { open.animateTo(0f, Motion.Leave) }
            launch { slab.animateTo(0f, Motion.Leave) }
            if (from != null) {
                launch { lift.animateTo(restOf(from), Motion.Settle) }
                launch { rise.animateTo(0f, Motion.Settle) }
            }
        }
    }

    /**
     * A menu that comes in the place of [before], of the same thing: the slab is there already, and the copy is where it was.
     * Said before it is drawn.
     */
    fun after(before: Growth) {
        slab = Animatable(before.slab.value)
        lift = Animatable(before.lift.value)
        rise = Animatable(before.rise.value)
    }

    private companion object {
        val COMES = spring<Float>(dampingRatio = 0.72f, stiffness = 520f)

        /** How far the copy is lifted when it is as large as what is under it, which was [from] so large: never larger than that. */
        fun restOf(from: Float): Float = if (from >= Motion.HELD) 0f else (1f - from) / (Motion.HELD - from)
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

    /** A widget shows what plays, and nobody has let myGlass know that: the user is asked. */
    var allowing by mutableStateOf(false)

    /** A widget shows the events, and nobody has let myGlass read the calendar: the user is asked. */
    var dating by mutableStateOf(false)

    /** A widget shows the events, and Android has no calendar to read them in: why, and what to do. */
    var calendarless by mutableStateOf(false)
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

    /** When a finger, or a key, last touched this screen, in the time of the touches: the card of the family waits for a still Home. */
    @Volatile
    var touched = 0L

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
     * The half of the day that Aspetto is dressed in while somebody chooses its theme: true for the night, false for the
     * day, null for the one the phone is in. A state of the page and not a setting: nothing of it reaches Android. Its pages,
     * Licenze and Misure, wear it too, and Aspetto has it again when it is back from them. Once they are all closed, or the
     * phone is no longer followed, the half that is true now is back ([dark]), and this one is forgotten ([halved]).
     */
    var half by mutableStateOf<Boolean?>(null)

    /** Whether what covers the Home wears the [half] that Aspetto shows: Aspetto or one of its pages, on a phone that it follows. */
    fun halved(settings: Settings): Boolean = settings.follow && over(settings).let { it == Screen.Look || it == Screen.Licenses || it == Screen.Measures }

    /**
     * Whether the theme of the night is the one on the screen: as the phone is ([phone]), or as Aspetto shows it, while it or
     * one of its pages is open on a phone that it follows.
     */
    fun dark(phone: Boolean, settings: Settings): Boolean = half?.takeIf { halved(settings) } ?: phone

    /**
     * The half of the day whose wallpaper is kept ready besides the one on the screen: the phone's own ([phone]), while
     * Aspetto or one of its pages shows the other; null while it doesn't. The Home button closes Aspetto without asking it, and the Home is back in
     * the theme of the phone in the next frame, and not when that wallpaper has been made again.
     */
    fun spare(phone: Boolean, settings: Settings): Boolean? = phone.takeIf { dark(phone, settings) != phone }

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
     * As it was when Android ended myGlass, by the word of the screen that was open, the [presses] it was known by and the
     * [half] of the day that Aspetto showed. It does it to have its memory, also while a selector of files that was opened
     * from here is in front; then it makes the Home again to give it what was chosen, and only the button that asked for it
     * can take it: a photo chosen for the night goes to the theme of the night.
     */
    fun again(word: String?, presses: Int, half: Boolean? = null) {
        screen = Screen.of(word)
        homePresses = presses
        this.half = half
    }

    /** What covers the Home now. With nothing opened, the welcome of the first time until it is closed. */
    fun over(settings: Settings): Screen? = screen ?: Screen.Welcome.takeIf { settings.welcome }

    fun home() {
        editing = false
        menu = null
        listed = null
        filing = null
        leaving = null
        allowing = false
        dating = false
        calendarless = false
        carried = null
        screen = null
        half = null
        unframe()
        follow = null
        homePresses++
        stirs++
    }
}
