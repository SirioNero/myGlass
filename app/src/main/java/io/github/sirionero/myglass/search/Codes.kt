package io.github.sirionero.myglass.search

/**
 * A message that came with a code in it, to sign in or to pay, waits three hours before the search shows it. So Android 17 does with
 * the text messages it takes for codes, for an app it doesn't trust, and it doesn't trust a Home: the provider leaves them out until
 * three hours after they came (`getOtpWhereFilter` in `ProviderUtil.java` of TelephonyProvider). Before 17 it gives them all. And a
 * notification with a code, which from 15 it gives with its words hidden to who it doesn't trust, it gives whole to the default Home,
 * on every version. Where Android doesn't keep them back, myGlass does. What may be a code is wider here than in Android: one too
 * many waits three hours, one too few is on the screen of who looks for the name of the bank.
 */
internal const val CODE_WAITS = 3 * 60 * 60_000L

/** Four to eight digits, also in groups apart by a space or a dash, with no other digit just before or after them: "482913", "482 913", "48-29-13". */
private val DIGITS = Regex("""(?<!\p{Nd})\p{Nd}(?:[ \u00A0\u202F-]?\p{Nd}){3,7}(?!\p{Nd})""")

/** A word of letters and digits, also with dashes in it: "G-482913", "YDT-456". */
private val WORD = Regex("""[\p{L}\p{Nd}]+(?:-[\p{L}\p{Nd}]+)*""")

/** Whether [said] has what may be a code: four to eight digits ([DIGITS]), or a word of five to eight letters and digits that has a digit. */
internal fun hasCode(said: String): Boolean =
    DIGITS.containsMatchIn(said) || WORD.findAll(said).any { word -> word.value.count { it != '-' } in 5..8 && word.value.any(Char::isDigit) }

/**
 * Whether what was [said] at [time] still waits, [now]: it came with a code less than three hours ago. What the person wrote doesn't:
 * the code is that of who sent it. A time ahead of [now], of a clock that was put back, waits too.
 */
internal fun waits(said: String, time: Long, mine: Boolean, now: Long): Boolean = !mine && now - time < CODE_WAITS && hasCode(said)
