package io.github.sirionero.myglass.apps

/** The densities that apps have their pictures for, as Android calls them: at the first one a dp is a pixel. */
private val DENSITIES = intArrayOf(160, 240, 320, 480, 640)

/**
 * The density to ask Android for a picture at that is [dp] wide and is drawn [pixels] wide: the least where it is not stretched,
 * or the last one. No finer than that: made smaller, two by two of its points are read for each one that is drawn, and from a
 * picture more than twice as large some are missed, and thin lines come out broken.
 */
internal fun densityFor(dp: Int, pixels: Int): Int = DENSITIES.firstOrNull { dp * it / 160 >= pixels } ?: DENSITIES.last()
