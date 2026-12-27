package io.github.sirionero.myglass.search

import java.text.Normalizer

/**
 * A search engine written by hand on the page of the search: an [address] with `%s` where the words go, as a SearXNG has it
 * (`https://searx.example.org/search?q=%s`). It is the browser that opens it, never myGlass: it is not one of [WebPlaces], and
 * nothing of it reaches the network from here. It is kept in search.json, and so it goes in the copies; it is never written in
 * the log.
 *
 * Only `https`, or `http` for an address at home ([home]): what was typed goes in it, and over `http` it could be read by
 * whoever is on the way. [host] is what the row of the web shows of it.
 */
class SearchEngine private constructor(val address: String, val host: String) {
    /** The address for what is [typed]: where `%s` is, the words as they go in an address. */
    fun with(typed: String): String = address.replace(WORDS, WebPlaces.encoded(typed.trim()))

    companion object {
        /** Where the words go. */
        const val WORDS = "%s"

        /** No address is longer: that of a search engine is short. */
        private const val LONGEST = 2048

        /** The engine that is [written], or null where nothing is, or what is is not one: see [trouble]. */
        fun read(written: String?): SearchEngine? {
            val text = written?.trim()
            if (text.isNullOrEmpty() || trouble(text) != null) return null
            return SearchEngine(text, parts(text)?.host?.lowercase()?.removeSuffix(".") ?: return null)
        }

        /** What is wrong with what is [written], if anything is: nothing is wrong with nothing written. */
        fun trouble(written: String): EngineTrouble? {
            val text = written.trim()
            if (text.isEmpty()) return null
            if (text.length > LONGEST || text.any { it.isWhitespace() || it.isISOControl() }) return EngineTrouble.NotAnAddress
            val parts = parts(text) ?: return EngineTrouble.NotAnAddress
            if (!parts.safe && !home(parts.host)) return EngineTrouble.NotSafe
            if (WORDS !in parts.rest) return EngineTrouble.NoWords
            return null
        }

        /**
         * Whether a [host] is at home: the phone itself, an address of a network at home (and 100.64.0.0/10, where Tailscale
         * has those of its own), or a name that only a network at home has: of a single word, or ending as those that the
         * internet never gives (RFC 6761, 6762, 8375; `.internal`, kept by ICANN in 2024). A host that ends in a number is
         * one only as an IPv4 address in four decimal parts ([v4]); one with letters or digits that are not of ASCII never is,
         * as the browser makes some of them ASCII first (８, ｘ), and then it may be a number.
         */
        fun home(host: String): Boolean {
            val name = host.lowercase().removeSuffix(".")
            if (name.isEmpty() || name.any { it.code > 0x7F }) return false
            if (':' in name) return homeV6(name)
            if (endsInNumber(name)) {
                val (a, b) = v4(name) ?: return false
                return a == 10 || a == 127 || a == 192 && b == 168 || a == 172 && b in 16..31 || a == 169 && b == 254 || a == 100 && b in 64..127
            }
            return '.' !in name || HOME_ENDS.any { name.endsWith(it) }
        }

        private val HOME_ENDS = listOf("localhost", "local", "lan", "home", "home.arpa", "internal", "intranet", "private", "corp").map { ".$it" }

        /**
         * Whether a host [name] ends in a number, as the browser reads it (the URL standard, as Chromium does): its last label
         * all digits, or `0x` and hex digits. For the browser it is then an IPv4 address, whose parts may be octal (with a 0
         * before), hex (`0x`) or decimal, and fewer than four, the last for the bytes that are left: `010.010.010.010`,
         * `0x08080808`, `134744072` and `8.526344` are all 8.8.8.8.
         */
        private fun endsInNumber(name: String): Boolean {
            val last = name.lowercase().removeSuffix(".").substringAfterLast('.')
            return last.isNotEmpty() && last.all(::ascii) || last.startsWith("0x") && last.drop(2).all { ascii(it) || it in 'a'..'f' }
        }

        /** The four numbers of an IPv4 address in four decimal parts, none with a 0 before but 0 itself: null for any other form. */
        private fun v4(name: String): List<Int>? {
            val numbers = name.removeSuffix(".").split('.')
            if (numbers.size != 4 || numbers.any { it.isEmpty() || it.length > 3 || !it.all(::ascii) || it.length > 1 && it[0] == '0' || it.toInt() > 255 }) return null
            return numbers.map(String::toInt)
        }

        /** A digit of ASCII: other digits are digits for Kotlin too. */
        private fun ascii(char: Char) = char in '0'..'9'

        /** The phone itself (::1), a network at home (fc00::/7), or the one that a cable or a Wi-Fi alone makes (fe80::/10). */
        private fun homeV6(name: String): Boolean {
            if (name == "::1") return true
            val first = name.substringBefore(':')
            if (first.isEmpty() || first.length > 4 || !first.all { ascii(it) || it in 'a'..'f' }) return false
            val group = first.toInt(16)
            return group in 0xFC00..0xFDFF || group in 0xFE80..0xFEBF
        }

        /** Whether it goes over `https` ([safe]), its host without the port, and what comes after that. */
        private class Parts(val safe: Boolean, val host: String, val rest: String)

        /**
         * The parts of a whole address of the web, with neither a name nor a password before its host, and with a port that is
         * one, if it has one. Null where it is not so.
         */
        private fun parts(text: String): Parts? {
            val safe = text.startsWith("https://", ignoreCase = true)
            if (!safe && !text.startsWith("http://", ignoreCase = true)) return null
            val after = text.substring(if (safe) 8 else 7)
            val end = after.indexOfFirst { it == '/' || it == '?' || it == '#' }.let { if (it < 0) after.length else it }
            val authority = after.substring(0, end)
            if (authority.isEmpty() || authority.any { it == '@' || it == '%' || it == '\\' }) return null
            val host: String
            val port: String?
            if (authority.startsWith("[")) {
                val close = authority.indexOf(']')
                if (close < 0) return null
                host = authority.substring(1, close)
                val more = authority.substring(close + 1)
                port = if (more.isEmpty()) null else more.removePrefix(":").takeIf { more.startsWith(":") } ?: return null
                if (host.isEmpty() || !host.all { ascii(it) || it.lowercaseChar() in 'a'..'f' || it == ':' || it == '.' } || ':' !in host) return null
            } else {
                val colon = authority.lastIndexOf(':')
                host = if (colon < 0) authority else authority.substring(0, colon)
                port = if (colon < 0) null else authority.substring(colon + 1)
                // A name may end with a dot, as one that is said whole.
                if (host.removeSuffix(".").split('.').any { label -> label.isEmpty() || !label.all { it.isLetterOrDigit() || it == '-' } }) return null
                // One that ends in a number goes where the browser reads it, once it has made letters and digits of ASCII those
                // that stand for them (８, ｘ, ˣ): only four decimal parts of ASCII say the same here and there.
                if (endsInNumber(Normalizer.normalize(host, Normalizer.Form.NFKC)) && v4(host) == null) return null
            }
            if (port != null && (port.isEmpty() || port.length > 5 || !port.all(::ascii) || port.toInt() !in 1..65535)) return null
            return Parts(safe, host, after.substring(end))
        }
    }
}

/** What is wrong with what is written for a search engine. */
enum class EngineTrouble {
    /** It is not a whole address of the web, from `https://`. */
    NotAnAddress,

    /** It goes over `http`, and not to an address at home. */
    NotSafe,

    /** It has no `%s` after its host, where the words would go. */
    NoWords,
}
