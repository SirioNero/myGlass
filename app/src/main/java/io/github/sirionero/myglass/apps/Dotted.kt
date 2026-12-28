package io.github.sirionero.myglass.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.notices.MOST
import io.github.sirionero.myglass.notices.Notices
import io.github.sirionero.myglass.theme.writingOn
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.standingOut
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Where an icon with a dot is, which says how it is drawn: on the Home, in the dock and in a folder in the accent of the Home,
 * standing out from the wallpaper; in the list of the apps in that of the theme. A [small] one, as those of a collection and the
 * rows from A to Z, has always a dot and never a number; so has a closed folder, of either size, where the bite of a number would
 * take a piece of its small icons.
 */
enum class DotPlace(val onHome: Boolean, val small: Boolean) {
    Home(onHome = true, small = false),
    List(onHome = false, small = false),
    SmallOnHome(onHome = true, small = true),
    SmallInList(onHome = false, small = true),
}

/** How the dots of a place are drawn: worked out once for a choice, a theme and a wallpaper, and not for each notification. */
@Immutable
data class DotLook(val number: Boolean, val colour: Color, val writing: Color, val least: Dp)

/**
 * How the dots are drawn where this is, in this [place]; null while the user wants none, and then nothing of them is made or
 * read. The colour is never red by a rule: red would be an alarm, where it only says that something has come.
 */
@Composable
fun dotLook(place: DotPlace): DotLook? {
    val context = LocalContext.current
    val chosen = context.myGlass.store.dots
    if (chosen == Dots.None) return null
    val theme = LocalTheme.current
    val light = LocalBackdrop.current?.light.takeIf { place.onHome }
    return remember(chosen, theme, light, place) {
        val accent = theme.accent.toArgb()
        // On the Home it is read on any wallpaper, as the ring of the battery is: by 2 to 1 at the least from how light it is.
        val colour = if (light == null) accent else standingOut(accent, Color(light, light, light).toArgb(), STANDS)
        DotLook(chosen == Dots.Number && !place.small, Color(colour), Color(writingOn(colour)), if (place.small) Dot.LEAST.dp else 0.dp)
    }
}

/** The dot of an app or of a shortcut, null where it has none: also while it isn't known yet which apps are browsers, whose sites never have one. */
@Composable
fun dotKeyOf(app: AppEntry): DotKey? {
    val browsers = DotCounts.of(LocalContext.current).browsers
    return remember(app.key, browsers) { browsers?.let { dotOf(app.key, it) } }
}

/** The dots of these [apps], in their order: null for one that has none. */
@Composable
fun dotKeysOf(apps: List<AppEntry>): List<DotKey?> {
    val browsers = DotCounts.of(LocalContext.current).browsers
    return remember(apps, browsers) { apps.map { app -> browsers?.let { dotOf(app.key, it) } } }
}

/**
 * The dot of the notifications of [keys], all together, on what this is around: an icon, or a folder; whose middle is [from]
 * its top right corner, see [dotFrom]. Nothing while [look] is null. See [dots].
 */
fun Modifier.dot(look: DotLook?, keys: List<DotKey>, from: Float): Modifier = dots(look, listOf(DotSpot(keys)), from)

/** A dot that says [shown], whatever the notifications are: for a window that shows how the dots are, as that of the icons in Aspetto. */
fun Modifier.dot(look: DotLook?, shown: Int, from: Float): Modifier = dots(look, listOf(DotSpot(emptyList(), shown = shown)), from)

/**
 * Where a dot may be on what is drawn, in parts of its width: on an icon [side] wide whose top left corner is at [x], [y], for these
 * [keys] together; without keys, one that says [shown].
 */
@Immutable
data class DotSpot(val keys: List<DotKey>, val x: Float = 0f, val y: Float = 0f, val side: Float = 1f, val shown: Int = 0)

/**
 * The dots of these [spots] on what this is around. It has to be the first of its modifiers, before its shadow and its glass:
 * the bite is cut out of all that is drawn after it. The counts are read only here, as it is drawn, and so a notification draws
 * this again and composes nothing; one that has no dot cuts nothing. With more spots, as on the small icons of a large folder,
 * each is a dot and never a number.
 */
fun Modifier.dots(look: DotLook?, spots: List<DotSpot>, from: Float): Modifier =
    if (look == null || spots.all { it.keys.isEmpty() && it.shown == 0 }) this else this then DotsElement(look, spots, from)

/** What a screen reader says of an icon of these [keys]: see [said]. */
@Stable
class DotSaying internal constructor(private val counts: DotCounts, private val keys: List<DotKey>, private val words: Resources) {
    /** The [name], and how many notifications there are while there are some. Read where the semantics are given, it is said again when they change. */
    fun said(name: String): String {
        val count = count()
        return if (count == 0) name else words.getQuantityString(R.plurals.dots_said, count, name, count)
    }

    internal fun count(): Int = Dot.together(keys.map(counts::count))
}

/**
 * Where a screen reader is told of the dots with [DotSaying.said], in the semantics of this node: they are given again when the
 * counts change, and nothing is composed again for it.
 */
fun Modifier.saysDots(saying: DotSaying?): Modifier = if (saying == null) this else this then SaysElement(saying)

private data class SaysElement(val saying: DotSaying) : ModifierNodeElement<SaysNode>() {
    override fun create() = SaysNode(saying)

    override fun update(node: SaysNode) {
        node.saying = saying
        node.watch()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "saysDots"
    }
}

private class SaysNode(var saying: DotSaying) : Modifier.Node(), SemanticsModifierNode, ObserverModifierNode {
    override fun onAttach() = watch()

    override fun onObservedReadsChanged() {
        watch()
        invalidateSemantics()
    }

    fun watch() {
        if (isAttached) observeReads { saying.count() }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {}
}

/** What a screen reader says of the icon of an app or of a shortcut, or of a folder of these [apps], with their dots; null while the user wants none. */
@Composable
fun dotSaying(apps: List<AppEntry>): DotSaying? {
    val context = LocalContext.current
    if (context.myGlass.store.dots == Dots.None) return null
    val keys = dotKeysOf(apps)
    return remember(keys) { keys.filterNotNull().takeIf { it.isNotEmpty() }?.let { DotSaying(DotCounts.of(context), it, context.resources) } }
}

/** [name] with the notifications of its dot, where there is one. */
fun DotSaying?.said(name: String): String = this?.said(name) ?: name

/**
 * The counts of the dots, as states that only the drawing reads: one for each app and shortcut that has an icon on the screen,
 * held while it is there. When what the notifications count changes they are all set again, on the main thread, and only the
 * icons whose number has changed are drawn again. Nothing is kept of an icon that has gone: of a private space that is closed
 * nothing stays.
 */
@Stable
class DotCounts private constructor(context: Context) {
    private val notices = Notices.of(context)
    private val each = HashMap<DotKey, Held>()
    private class Held(val count: MutableIntState) {
        var by = 0
    }

    /** Another number each time that one is held: a screen reader that asked for one before it was there hears of it. */
    private val more = mutableIntStateOf(0)

    /**
     * The apps that open the sites of the web, whose sites on the Home have no dot; null until Android has said which they are.
     * Asked again each time the apps change: a browser installed since is one too, and one that has gone is no longer.
     */
    var browsers: Set<String>? by mutableStateOf(null)
        private set

    init {
        val main = MainScope()
        main.launch { notices.counting.collect { renew() } }
        main.launch {
            // The letters of the numbers too, away from the main thread, before the first is drawn.
            withContext(Dispatchers.IO) { Letters.load(context) }
            // The same ones again are no change, and nothing is drawn again for them.
            context.myGlass.apps.all.collect { browsers = withContext(Dispatchers.IO) { browsersOf(context) } }
        }
    }

    fun hold(key: DotKey): IntState {
        val held = each.getOrPut(key) { Held(mutableIntStateOf(countOf(key))).also { more.intValue++ } }
        held.by++
        return held.count
    }

    fun leave(key: DotKey) {
        val held = each[key] ?: return
        if (--held.by <= 0) each.remove(key)
    }

    /** How many notifications the dot of [key] counts, as it is drawn: none for an icon that isn't on the screen, until it is. */
    fun count(key: DotKey): Int {
        val held = each[key]
        if (held != null) return held.count.intValue
        more.intValue
        return 0
    }

    private fun renew() {
        for ((key, held) in each) {
            val now = countOf(key)
            if (held.count.intValue != now) held.count.intValue = now
        }
    }

    private fun countOf(key: DotKey): Int = if (key.id == null) notices.dots(key.owner) else notices.dots(key.owner, key.id)

    companion object {
        private var only: DotCounts? = null

        /** On the main thread. */
        fun of(context: Context): DotCounts = only ?: DotCounts(context.applicationContext).also { only = it }
    }
}

/** The packages that open an address of the web as a browser does. */
private fun browsersOf(context: Context): Set<String> = runCatching {
    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).addCategory(Intent.CATEGORY_BROWSABLE)
    context.packageManager.queryIntentActivities(web, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())).mapTo(HashSet()) { it.activityInfo.packageName }
}.getOrDefault(emptySet())

/** By how much a dot on the Home stands out at the least from how light the wallpaper is. */
private const val STANDS = 2.0

/** The letters of the numbers: the semibold ones of myGlass, with figures all as wide. One paint for all, on the main thread, where it is drawn. */
private object Letters {
    @Volatile private var face: Typeface? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
    }

    fun load(context: Context) {
        if (face != null) return
        face = runCatching { ResourcesCompat.getFont(context, R.font.text_semibold) }.getOrNull() ?: Typeface.create(Typeface.DEFAULT, 600, false)
    }

    fun paint(context: Context, size: Float, colour: Int): Paint {
        load(context)
        paint.typeface = face
        paint.textSize = size
        paint.color = colour
        return paint
    }
}

private data class DotsElement(val look: DotLook, val spots: List<DotSpot>, val from: Float) : ModifierNodeElement<DotsNode>() {
    override fun create() = DotsNode(look, spots, from)

    override fun update(node: DotsNode) = node.update(look, spots, from)

    override fun InspectorInfo.inspectableProperties() {
        name = "dots"
    }
}

/** How much there is of a dot, from 0 to 1: it comes and goes from its middle, the bite with it. Read only as it is drawn. */
private class Grown {
    var there = false
        private set
    private var moving: Animatable<Float, AnimationVector1D>? = null
    private var job: Job? = null

    val value: Float get() = moving?.value ?: if (there) 1f else 0f

    /** As it is, without moving: where it is not seen, or as it comes on the screen. */
    fun be(there: Boolean) {
        this.there = there
        job?.cancel()
        moving = null
    }

    fun go(there: Boolean, scope: CoroutineScope) {
        val from = value
        this.there = there
        job?.cancel()
        val moving = moving ?: Animatable(from).also { moving = it }
        job = scope.launch { moving.animateTo(if (there) 1f else 0f, tween(Motion.STAND)) }
    }
}

private class DotsNode(private var look: DotLook, private var spots: List<DotSpot>, private var from: Float) :
    Modifier.Node(), DrawModifierNode, ObserverModifierNode, CompositionLocalConsumerModifierNode {
    private var counts: DotCounts? = null
    private var held: List<List<IntState>> = emptyList()
    private var grown: List<Grown> = emptyList()

    /** What the number of each said last: it is still written while it goes. */
    private var last = IntArray(0)
    private val bite = Path()
    private val bounds = android.graphics.Rect()

    override fun onAttach() = hold()

    override fun onDetach() = leave()

    fun update(look: DotLook, spots: List<DotSpot>, from: Float) {
        this.look = look
        this.from = from
        if (spots != this.spots) {
            if (isAttached) leave()
            this.spots = spots
            if (isAttached) hold()
        }
        invalidateDraw()
    }

    private fun hold() {
        val counts = DotCounts.of(currentValueOf(LocalContext))
        this.counts = counts
        held = spots.map { spot -> spot.keys.map(counts::hold) }
        last = IntArray(spots.size)
        grown = spots.indices.map { Grown().apply { be(count(it) > 0) } }
        watch()
    }

    private fun leave() {
        val counts = counts ?: return
        spots.forEach { spot -> spot.keys.forEach(counts::leave) }
        held = emptyList()
        grown = emptyList()
    }

    private fun count(spot: Int): Int {
        val all = held[spot]
        if (all.isEmpty()) return spots[spot].shown
        if (all.size == 1) return all[0].intValue
        var sum = 0
        for (one in all) sum += one.intValue
        return minOf(sum, MOST)
    }

    /** A dot that comes or goes while it is seen moves; one that isn't seen is there already, or gone, when it is. */
    private fun watch() = observeReads {
        val seen = currentValueOf(LocalLifecycleOwner).lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        for (spot in grown.indices) {
            val there = count(spot) > 0
            val grown = grown[spot]
            if (there == grown.there) continue
            if (seen) grown.go(there, coroutineScope) else grown.be(there)
        }
    }

    override fun onObservedReadsChanged() {
        watch()
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        var any = false
        for (spot in spots.indices) {
            val count = count(spot)
            if (count > 0) last[spot] = count
            if (grown[spot].value > 0f) any = true
        }
        if (!any) return drawContent()
        val wide = size.width
        val least = look.least.toPx()
        val one = spots.size == 1
        bite.rewind()
        for (spot in spots.indices) {
            val grown = grown[spot].value
            if (grown <= 0f) continue
            val dot = shape(spot, wide, least, one).grown(grown)
            val round = dot.high / 2 + dot.gap
            bite.addRoundRect(RoundRect(dot.left - dot.gap, dot.top - dot.gap, dot.right + dot.gap, dot.bottom + dot.gap, CornerRadius(round)))
        }
        clipPath(bite, ClipOp.Difference) { this@draw.drawContent() }
        for (spot in spots.indices) {
            val grown = grown[spot].value
            if (grown <= 0f) continue
            val whole = shape(spot, wide, least, one)
            val dot = whole.grown(grown)
            drawRoundRect(look.colour, Offset(dot.left, dot.top), Size(dot.wide, dot.high), CornerRadius(dot.high / 2))
            if (one && look.number) drawIntoCanvas { canvas ->
                val said = Dot.said(last[spot])
                val letters = Letters.paint(currentValueOf(LocalContext), spots[spot].side * wide * Dot.LETTERS, look.writing.toArgb())
                letters.getTextBounds(said, 0, said.length, bounds)
                // The figures grow with it, from the middle of its last half circle.
                val native = canvas.nativeCanvas
                native.save()
                native.scale(grown, grown, whole.x, whole.y)
                native.drawText(said, (whole.left + whole.right) / 2, whole.y - bounds.exactCenterY(), letters)
                native.restore()
            }
        }
    }

    /** The dot of a [spot] as it is when it is all there, on what is [wide] so wide, no smaller than [least]. */
    private fun shape(spot: Int, wide: Float, least: Float, one: Boolean): DotShape {
        val at = spots[spot]
        val side = at.side * wide
        val written = if (one && look.number) {
            val said = Dot.said(last[spot])
            writtenWide(said) { Letters.paint(currentValueOf(LocalContext), side * Dot.LETTERS, look.writing.toArgb()).measureText(it) }
        } else {
            null
        }
        val dot = dotOn(side, from, written, least)
        val x = at.x * wide
        val y = at.y * wide
        return DotShape(dot.x + x, dot.y + y, dot.high, dot.wide, dot.gap)
    }
}
