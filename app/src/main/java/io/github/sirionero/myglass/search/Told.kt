package io.github.sirionero.myglass.search

/** Nothing that is shown on one line is longer. */
private const val LINE = 160

/**
 * What another app or a file says of itself, as it is compared and shown: only its letters, on one line, whatever it has
 * between them, and no longer than a line. Null when nothing is left.
 */
internal fun told(text: CharSequence?): String? {
    text ?: return null
    val line = StringBuilder()
    for (sign in text) {
        if (!sign.isWhitespace() && !sign.isISOControl()) line.append(sign) else if (line.isNotEmpty() && line.last() != ' ') line.append(' ')
        if (line.length > LINE) break
    }
    // Never half of a sign that takes two places, as most emoji do.
    if (line.length > LINE) line.setLength(if (line[LINE - 1].isHighSurrogate()) LINE - 1 else LINE)
    return line.trimEnd().toString().ifEmpty { null }
}
