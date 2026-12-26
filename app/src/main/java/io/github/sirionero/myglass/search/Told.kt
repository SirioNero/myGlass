package io.github.sirionero.myglass.search

/** Nothing that is shown on one line is longer. */
private const val LINE = 160

/**
 * What another app or a file says of itself, as it is compared and shown: only its letters, on one line, whatever it has
 * between them, and no longer than a line, or than [most] signs. Null when nothing is left.
 */
internal fun told(text: CharSequence?, most: Int = LINE): String? {
    text ?: return null
    val line = StringBuilder()
    for (sign in text) {
        if (!sign.isWhitespace() && !sign.isISOControl()) line.append(sign) else if (line.isNotEmpty() && line.last() != ' ') line.append(' ')
        if (line.length > most) break
    }
    // Never half of a sign that takes two places, as most emoji do.
    if (line.length > most) line.setLength(if (line[most - 1].isHighSurrogate()) most - 1 else most)
    return line.trimEnd().toString().ifEmpty { null }
}
