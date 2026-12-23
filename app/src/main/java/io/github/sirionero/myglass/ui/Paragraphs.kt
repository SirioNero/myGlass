package io.github.sirionero.myglass.ui

private val blank = Regex("\\n\\s*\\n")

/**
 * A text written in lines of some 70 letters, in paragraphs that can be wrapped again on a narrower screen. Short
 * lines, such as titles, and lines without words keep their end.
 */
fun paragraphs(text: String): List<String> = text.split(blank).filter { it.isNotBlank() }.map { block ->
    val lines = block.trim().lines().map { it.trim() }
    lines.zipWithNext { line, next -> line + if (line.length > 50 && line.hasWords() && next.hasWords()) " " else "\n" }.joinToString("") + lines.last()
}

private fun String.hasWords() = any { it.isLetter() }
