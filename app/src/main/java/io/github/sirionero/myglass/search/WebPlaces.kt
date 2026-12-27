package io.github.sirionero.myglass.search

/**
 * Where the results from the web come from, and what is asked there. It is all that myGlass says to the network: the words
 * that were typed, to Wikipedia, over HTTPS, with the language of the phone that its search needs, and nothing else. Only
 * `Web.kt` asks, and only what [mayAsk] lets through. Wikipedia is free, as what it gives is: there is no other.
 */
internal object WebPlaces {
    /**
     * Of Wikipedia: the two whose pages are asked for, and where their pictures are. In its answers of 26 December 2026 they are
     * on a host of their own ([THUMBS]); before they were on that of its files ([UPLOADS]), and may be again.
     */
    val WIKIS = setOf("it.wikipedia.org", "en.wikipedia.org")
    const val THUMBS = "thumb.wikimedia.org"
    const val UPLOADS = "upload.wikimedia.org"

    /** No address that is asked for or opened is longer. */
    private const val LONGEST = 4096

    /** Of what was typed, no more than this goes: nobody searches the web with a page of words, and the addresses stay short. */
    const val WORDS = 200

    /** What myGlass says it is to who answers: its name, its version, and where it is made. Nothing of the phone, nor of the person. */
    fun agent(version: String) = "myGlass/${version.filter { it.isLetterOrDigit() || it in ".-+_" }} (+https://github.com/SirioNero/myGlass)"

    /** The words that go, of what is [typed]: none when there is nothing. */
    fun words(typed: String): String? {
        val text = typed.trim()
        if (text.isEmpty()) return null
        if (text.length <= WORDS) return text
        // Never half of a sign that takes two places.
        return text.substring(0, if (text[WORDS - 1].isHighSurrogate()) WORDS - 1 else WORDS).trimEnd()
    }

    /**
     * The titles of Wikipedia in that [language] that begin as the [words] do, as its own field suggests them (OpenSearch), each
     * with its address: the one of a page that sends to another is that other, which may then be one of [pages] too.
     */
    fun suggestions(words: String, language: String) =
        "https://$language.wikipedia.org/w/api.php?action=opensearch&format=json&formatversion=2&search=${encoded(words)}&namespace=0&limit=$TITLES&redirects=resolve"

    /** How many titles are asked for: those that are not among the pages are the suggestions, four at the most. */
    private const val TITLES = 8

    /**
     * The first three pages of Wikipedia in that [language] for the [words], each with its picture, what it is, and two sentences.
     * The picture is 250 points wide, enough for the card: Wikimedia gives its pictures only in some widths (20, 40, 60, 120, 250,
     * 330, 500, 960 and larger), and to one in another width it answers 429, "Use thumbnail steps" (T360589).
     */
    fun pages(words: String, language: String) =
        "https://$language.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrsearch=${encoded(words)}" +
            "&gsrlimit=3&prop=pageimages%7Cdescription%7Cextracts%7Cinfo&piprop=thumbnail&pithumbsize=$PAGE_PICTURE&exintro=1&explaintext=1" +
            "&exsentences=2&exlimit=3&inprop=url"

    private const val PAGE_PICTURE = 250

    /** Whether something may be asked at [url]: one of the addresses above, over HTTPS, with nothing odd in it. */
    fun mayAsk(url: String): Boolean {
        val (host, path) = parts(url) ?: return false
        return when (host) {
            in WIKIS -> path.startsWith("/w/api.php?")
            THUMBS, UPLOADS -> isPicture(host, path)
            else -> false
        }
    }

    /**
     * Where the picture that an answer [said] is, if it may be asked for: Wikipedia gives a whole address, or one without
     * `https:`. To that it adds where it gave it (`utm_source=it.wikipedia.org`, `utm_campaign=api`): those words are the same for
     * everybody, the picture does not need them, and they do not go.
     */
    fun picture(said: String?): String? {
        val text = said?.trim().orEmpty()
        val url = untagged(
            when {
                text.isEmpty() -> return null
                text.startsWith("//") -> "https:$text"
                else -> text
            },
        )
        val (host, path) = parts(url) ?: return null
        return url.takeIf { isPicture(host, path) }
    }

    /** The [url] without the words of its query that say where it was found (`utm_…`), and without what comes after a `#`. */
    private fun untagged(url: String): String {
        val whole = url.substringBefore('#')
        if ('?' !in whole) return whole
        val kept = whole.substringAfter('?').split('&').filter { it.isNotEmpty() && !it.startsWith("utm_") }
        return whole.substringBefore('?') + if (kept.isEmpty()) "" else kept.joinToString("&", "?")
    }

    /** An address that a touch gives to the browser: of the web, with nothing odd in it. The browser opens it, and not myGlass. */
    fun opens(said: String?): String? {
        val url = said?.trim() ?: return null
        if (url.length > LONGEST || !url.startsWith("https://") && !url.startsWith("http://")) return null
        if (url.any { it.isWhitespace() || it.isISOControl() }) return null
        val host = url.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
        return url.takeIf { host.isNotEmpty() && '@' !in host }
    }

    private fun isPicture(host: String, path: String) = (host == THUMBS || host == UPLOADS) && path.startsWith("/wikipedia/")

    /** The host and what comes after it of an HTTPS [url] that has neither a name nor a port before its host, nor anything odd in it. */
    private fun parts(url: String): Pair<String, String>? {
        if (url.length > LONGEST || !url.startsWith("https://")) return null
        if (url.any { it <= ' ' || it.code >= 127 || it == '\\' }) return null
        val rest = url.substring("https://".length)
        val end = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
        if (end <= 0) return null
        val host = rest.substring(0, end)
        if (host.any { it !in 'a'..'z' && it !in '0'..'9' && it != '.' && it != '-' }) return null
        return host to rest.substring(end)
    }

    /** The words as they go in an address: of the letters of UTF-8 only those that need nothing are as they are. */
    fun encoded(words: String): String = buildString {
        for (byte in words.encodeToByteArray()) {
            val code = byte.toInt() and 0xFF
            val sign = code.toChar()
            if (sign in 'A'..'Z' || sign in 'a'..'z' || sign in '0'..'9' || sign in "-._~") {
                append(sign)
            } else {
                append('%')
                append(HEX[code shr 4])
                append(HEX[code and 15])
            }
        }
    }

    private const val HEX = "0123456789ABCDEF"

    /** The language of the pages of Wikipedia that are asked for: Italian on a phone in Italian, and English on every other. */
    fun wiki(language: String): String = if (language == "it") "it" else "en"
}
