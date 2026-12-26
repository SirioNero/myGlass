package io.github.sirionero.myglass.search

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** How many suggestions are shown at the most, and how many pages of Wikipedia are asked for. */
internal const val SUGGESTIONS = 4
internal const val PAGES = 3

/** How long what a card says may be: it is shown on three lines at the most. */
private const val EXTRACT = 300

/** Who says what a card of DuckDuckGo says. */
private const val DUCKDUCKGO = "DuckDuckGo"

/** What DuckDuckGo says of some words in its instant answer: of all its fields, those that are shown. Each is null where it says nothing. */
internal class Abstract(
    val heading: String? = null,
    val text: String? = null,
    /** Where [text] comes from, and the address of it there. */
    val source: String? = null,
    val url: String? = null,
    val picture: String? = null,
    val answer: String? = null,
    val definition: String? = null,
    val definitionSource: String? = null,
    val definitionUrl: String? = null,
) {
    /** Whether what it says comes from Wikipedia, in whatever language. */
    val ofWikipedia: Boolean get() = source?.lowercase()?.startsWith("wikip") == true
}

/** A page of Wikipedia, as its search gives it: what it is called and what it is, its first two sentences, its picture, its address. */
internal class WikiPage(val title: String, val description: String?, val extract: String?, val picture: String?, val url: String)

/**
 * The card over the results from the web: one, of DuckDuckGo or of Wikipedia. Its [title] is what it is about, or an [answer],
 * which is shown larger. [source] says who says it; [page] is the page of Wikipedia that it is, which is then not among the rows.
 */
internal class WebCard(
    val title: String,
    val answer: Boolean,
    val description: String?,
    val extract: String?,
    val source: String,
    val picture: String?,
    val opens: String,
    val page: WikiPage? = null,
)

/** What the web has for some words, as it is shown: the [card], the [pages] of Wikipedia under it, and the [suggestions]. */
internal class WebFound(val card: WebCard?, val pages: List<WikiPage>, val suggestions: List<String>) {
    val nothing: Boolean get() = card == null && pages.isEmpty() && suggestions.isEmpty()

    /** The pictures that are shown, that of the card first: four at the most, which is all the places there are. */
    val pictures: List<String> get() = (listOfNotNull(card?.picture) + pages.mapNotNull { it.picture }).distinct()
}

/**
 * What is shown of what came for the [words]: of each source what it gave, or null where it did not answer. There is one card,
 * and the rest are rows:
 * - DuckDuckGo has nothing: the first page of Wikipedia;
 * - it has an answer or a definition, or an abstract from another source than Wikipedia: that;
 * - its abstract is from Wikipedia: the first page of the Wikipedia of the phone, if there is one, and if not that abstract.
 *
 * The pages of Wikipedia that are not the card are rows under it.
 */
internal fun webFound(words: String, suggestions: List<String>?, duck: Abstract?, pages: List<WikiPage>?): WebFound {
    val all = pages.orEmpty().take(PAGES)
    val ofDuck = duck?.let { cardOf(it, words) }
    val ofWiki = all.firstOrNull()?.let(::cardOf)
    // What DuckDuckGo says is only an abstract of Wikipedia, which the Wikipedia of the phone has in its language.
    val fromWikipedia = duck != null && duck.answer == null && duck.definition == null && duck.ofWikipedia
    val card = if (ofDuck == null || fromWikipedia && ofWiki != null) ofWiki else ofDuck
    return WebFound(card, all.filter { it !== card?.page }, suggestions.orEmpty())
}

private fun cardOf(duck: Abstract, words: String): WebCard? {
    val search = WebPlaces.results(words)
    val about = duck.heading ?: told(words) ?: words
    return when {
        duck.answer != null -> WebCard(duck.answer, true, duck.heading?.takeIf { it != duck.answer }, null, DUCKDUCKGO, null, search)
        duck.definition != null -> WebCard(about, false, null, duck.definition, by(duck.definitionSource), null, duck.definitionUrl ?: search)
        duck.text != null -> WebCard(about, false, null, duck.text, by(duck.source), duck.picture, duck.url ?: search)
        else -> null
    }
}

private fun cardOf(page: WikiPage) = WebCard(page.title, false, page.description, page.extract, "Wikipedia", page.picture, page.url, page)

/** DuckDuckGo, and where what it says comes from: they ask that both are named. */
private fun by(source: String?) = if (source == null) DUCKDUCKGO else "$DUCKDUCKGO · $source"

/**
 * What the search of DuckDuckGo suggests for the [words] that were typed: four at the most, each once, and not those words
 * themselves. It answers with the words and the list (`["words", ["one", "two"]]`), or with a list of phrases. Null if what came
 * is neither: then it did not answer.
 */
internal fun readSuggestions(body: ByteArray, words: String): List<String>? {
    val read = parsed(body) as? JsonArray ?: return null
    val all = (read.getOrNull(1) as? JsonArray)?.map { it.text() } ?: read.map { it.field("phrase").text() }
    val typed = plain(words)
    return all.mapNotNull { told(it) }.filter { plain(it) != typed }.distinctBy(::plain).take(SUGGESTIONS)
}

/** The instant answer of DuckDuckGo, with the fields that are shown; null if it is not one. */
internal fun readAbstract(body: ByteArray): Abstract? {
    val read = parsed(body) as? JsonObject ?: return null
    fun said(key: String, most: Int = 160) = told(read[key].text(), most)
    return Abstract(
        heading = said("Heading"),
        text = said("AbstractText", EXTRACT),
        source = said("AbstractSource"),
        url = WebPlaces.opens(read["AbstractURL"].text()),
        picture = WebPlaces.picture(read["Image"].text()),
        answer = said("Answer", EXTRACT),
        definition = said("Definition", EXTRACT),
        definitionSource = said("DefinitionSource"),
        definitionUrl = WebPlaces.opens(read["DefinitionURL"].text()),
    )
}

/**
 * The pages that the search of Wikipedia found, in the order of that search: they come in another one. None when it found
 * nothing, and null if what came is not an answer of it.
 */
internal fun readPages(body: ByteArray): List<WikiPage>? {
    val read = parsed(body) as? JsonObject ?: return null
    val pages = read["query"].field("pages") as? JsonArray ?: return emptyList()
    return pages.mapNotNull { page ->
        val title = told(page.field("title").text()) ?: return@mapNotNull null
        val url = WebPlaces.opens(page.field("fullurl").text()) ?: return@mapNotNull null
        val at = (page.field("index") as? JsonPrimitive)?.intOrNull ?: Int.MAX_VALUE
        at to WikiPage(title, told(page.field("description").text()), told(page.field("extract").text(), EXTRACT), WebPlaces.picture(page.field("thumbnail").field("source").text()), url)
    }.sortedBy { it.first }.map { it.second }.take(PAGES)
}

/** What was written, then what a [suggestion] adds to the [words]: all of it is added where it does not begin with them. */
internal fun added(suggestion: String, words: String): Pair<String, String> {
    val typed = words.trim()
    return if (typed.isNotEmpty() && suggestion.startsWith(typed, ignoreCase = true)) suggestion.substring(0, typed.length) to suggestion.substring(typed.length) else "" to suggestion
}

/** One whose letters are another's, with other capitals or spaces, is the same. */
private fun plain(text: String) = text.trim().lowercase().split(' ').filter { it.isNotEmpty() }.joinToString(" ")

/** What came, if it is JSON; anything else is nothing. */
private fun parsed(body: ByteArray): JsonElement? = try {
    Json.parseToJsonElement(body.decodeToString())
} catch (_: IllegalArgumentException) {
    null
}

private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun JsonElement?.field(key: String): JsonElement? = (this as? JsonObject)?.get(key)
