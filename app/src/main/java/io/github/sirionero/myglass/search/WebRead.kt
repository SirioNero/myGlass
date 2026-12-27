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

/** A page of Wikipedia, as its search gives it: what it is called and what it is, its first two sentences, its picture, its address. */
internal class WikiPage(val title: String, val description: String?, val extract: String?, val picture: String?, val url: String)

/** A title of Wikipedia that begins as the words that were typed, and the address of its page. */
internal class WikiTitle(val title: String, val url: String)

/**
 * The card over the results from the web: the first page that the search of Wikipedia found, with what it is called and what it
 * is, its first sentences and its picture. [page] is that page, which is then not among the rows.
 */
internal class WebCard(val title: String, val description: String?, val extract: String?, val picture: String?, val opens: String, val page: WikiPage)

/** What the web has for some words, as it is shown: the [card], the other [pages] of Wikipedia under it, and the [suggestions]. */
internal class WebFound(val card: WebCard?, val pages: List<WikiPage>, val suggestions: List<WikiTitle>) {
    val nothing: Boolean get() = card == null && pages.isEmpty() && suggestions.isEmpty()

    /** The pictures that are shown, that of the card first: three at the most, which is all the places there are. */
    val pictures: List<String> get() = (listOfNotNull(card?.picture) + pages.mapNotNull { it.picture }).distinct()
}

/**
 * What is shown of what came: of each of the two what it gave, or null where it did not answer. The first page
 * is the card, and the others are rows under it. The titles that Wikipedia suggests come after them, only those that are not
 * among the pages: where they are all there, there are none.
 */
internal fun webFound(suggestions: List<WikiTitle>?, pages: List<WikiPage>?): WebFound {
    val all = pages.orEmpty().take(PAGES)
    val card = all.firstOrNull()?.let { WebCard(it.title, it.description, it.extract, it.picture, it.url, it) }
    val shown = all.map { plain(it.title) }.toSet()
    val others = suggestions.orEmpty().filter { plain(it.title) !in shown }.distinctBy { plain(it.title) }.take(SUGGESTIONS)
    return WebFound(card, all.drop(1), others)
}

/**
 * The titles that Wikipedia suggests for some words: its answer has the words, the titles, what they are (empty) and their
 * addresses (`["roma", ["Roma", "Romania"], ["", ""], ["https://…/Roma", "https://…/Romania"]]`). Each with an address that
 * can be opened. Null if what came is not that: then it did not answer.
 */
internal fun readTitles(body: ByteArray): List<WikiTitle>? {
    val read = parsed(body) as? JsonArray ?: return null
    val titles = read.getOrNull(1) as? JsonArray ?: return null
    val urls = read.getOrNull(3) as? JsonArray ?: return null
    return titles.indices.mapNotNull { at ->
        val title = told(titles[at].text()) ?: return@mapNotNull null
        WikiTitle(title, WebPlaces.opens(urls.getOrNull(at).text()) ?: return@mapNotNull null)
    }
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
