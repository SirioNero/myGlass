package io.github.sirionero.myglass.apps

import io.github.sirionero.myglass.notices.MOST
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Whether the icons have a dot for the notifications of their apps, and what it says: nothing, that there are some, or how many. */
@Serializable
enum class Dots {
    @SerialName("none") None,
    @SerialName("dot") Dot,
    @SerialName("number") Number,
}

/**
 * The dot of the notifications is set into an icon, at its top right: the icon has a bite out of it there, and the dot is in the
 * bite with a thread of nothing around it, where what is behind is seen, the wallpaper, a pane, the dock. No white edge, no
 * shadow. All the sizes are parts of the side of the icon: on one of 64 dp the dot is 11 dp, the number 17 dp high, the gap
 * 1.7 dp, its letters 11 dp.
 */
object Dot {
    /** How wide the dot is. Wider, the bite took a piece of the third small icon of a folder. */
    const val DOT = 0.17f

    /** How high the number is: with one figure a circle, with more as wide as what it says and [PAD] more. */
    const val NUMBER = 0.265f
    const val PAD = 0.16f

    /** The nothing around it. */
    const val GAP = 0.026f

    /** How large the figures are: they don't follow the letters of the phone, but the icon. */
    const val LETTERS = 11f / 64f

    /** How far inside the outline of the icon the middle is, along the diagonal from the corner: across and down, alike. */
    const val INSIDE = 0.029f

    /** No dot on a small icon is smaller than this, in dp. */
    const val LEAST = 6f

    /** What a number says: up to 99, and then that it is more. */
    fun said(count: Int): String = if (count > 99) "99+" else count.toString()

    /** The dot of a folder: of all its apps together, and no more than a dot counts. */
    fun together(counts: List<Int>): Int = minOf(counts.sum(), MOST)
}

/** Whose notifications a dot counts: those of an app, by its [owner] ("package#profile"); for a shortcut only those that carry its [id]. */
data class DotKey(val owner: String, val id: String? = null)

/**
 * The dot of the icon with this [key], "package/class#profile" or that of a shortcut (see [pinKey]). A site that one of the
 * [browsers] pinned never has one: what a browser says is of the browser, not of a site.
 */
fun dotOf(key: String, browsers: Set<String>): DotKey? {
    if (!isPin(key)) return DotKey(owner(key))
    val pin = pinOf(key) ?: return null
    if (pin.packageName in browsers) return null
    return DotKey("${pin.packageName}#${pin.profile}", pin.id)
}

/**
 * Where the middle of the dot is on an icon of this shape, as a part of its side: as far from its right edge as from its top, on
 * the diagonal and [Dot.INSIDE] inside the outline. On [glass], that of the pane, see [IconShape.onGlass]. The hexagon has it as it
 * was drawn, a little further in, where its side is slanted: the drawing measured it on the six corners before they are softened.
 */
fun IconShape.dotFrom(glass: Boolean = false): Float = when (if (glass) onGlass else this) {
    IconShape.Squircle -> 0.095f
    IconShape.Circle -> 0.175f
    IconShape.Square -> 0.071f
    IconShape.Drop -> 0.076f
    IconShape.Hexagon -> 0.205f
}

/**
 * The same on a folder whose small icons are of this shape, and whose slab is a pane in the shape of the icons of glass. A round one
 * has it right on its outline: further in, the bite would take a piece of its third small icon, which on a round slab lies further
 * from the edge; and with drops a little further out, where the third one has its corner.
 */
fun IconShape.folderDotFrom(): Float = when {
    (onGlass.radius ?: 0.5f) <= 0.4f -> dotFrom(glass = true)
    this == IconShape.Drop -> 0.139f
    else -> 0.146f
}

/**
 * A dot as it lies on an icon, in any unit: its middle at [x], [y], so [high] and so [wide], with a [gap] of nothing around it. With a
 * number that needs more room it is longer to the left: its right end, and the half circle there, are where those of the dot are.
 */
class DotShape(val x: Float, val y: Float, val high: Float, val wide: Float, val gap: Float) {
    val right: Float get() = x + high / 2
    val left: Float get() = right - wide
    val top: Float get() = y - high / 2
    val bottom: Float get() = y + high / 2

    /** As it is while it comes or goes, [grown] from nothing: around the middle of its last half circle, the bite with it. */
    fun grown(grown: Float): DotShape = DotShape(x, y, high * grown, wide * grown, gap * grown)
}

/**
 * The dot on an icon [side] wide, whose middle is [from] its right edge and its top as a part of that side. With a number, of the
 * width that is [written] in the unit of [side], it is a number, and with one figure, which is written as nothing wide, a circle;
 * else a dot, no smaller than [least].
 */
fun dotOn(side: Float, from: Float, written: Float? = null, least: Float = 0f): DotShape {
    val x = side * (1f - from)
    val y = side * from
    if (written == null) {
        val high = maxOf(side * Dot.DOT, least)
        return DotShape(x, y, high, high, high * Dot.GAP / Dot.DOT)
    }
    val high = side * Dot.NUMBER
    return DotShape(x, y, high, maxOf(high, written + side * Dot.PAD), side * Dot.GAP)
}

/** How wide a number is written, for [dotOn]: one figure has a circle around it, and is nothing wide. */
fun writtenWide(said: String, wide: (String) -> Float): Float = if (said.length == 1) 0f else wide(said)
