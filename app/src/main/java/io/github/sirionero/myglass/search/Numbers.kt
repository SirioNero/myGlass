package io.github.sirionero.myglass.search

import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Enough digits to get back a round number after dividing and multiplying again. */
internal val exact: MathContext = MathContext.DECIMAL128

/** Numbers as they are written where the phone is: "1.234,5" in Italy, "1,234.5" in England. */
class Numbers(locale: Locale) {
    private val signs = DecimalFormatSymbols.getInstance(locale)

    // Some countries write a space or an apostrophe there, which nobody types: a point or a comma are understood.
    private val comma = signs.decimalSeparator == ','

    /** A number that somebody typed, or null. A point or a comma alone is a decimal one, unless it can only be a thousands one. */
    fun read(typed: String): BigDecimal? {
        val point = typed.count { it == '.' }
        val commas = typed.count { it == ',' }
        val decimal = when {
            point > 0 && commas > 0 -> if (typed.lastIndexOf('.') > typed.lastIndexOf(',')) '.' else ','
            point + commas > 1 -> null
            point + commas == 0 -> null
            else -> {
                val sign = if (point == 1) '.' else ','
                val thousands = (sign == '.') == comma && typed.substringAfter(sign).length == 3 && typed.substringBefore(sign).length in 1..3 && typed[0] != '0'
                if (thousands) null else sign
            }
        }
        val whole = if (decimal == null) typed else typed.substringBeforeLast(decimal)
        val groups = whole.split('.', ',')
        if (groups.size > 1 && (groups[0].length !in 1..3 || groups.drop(1).any { it.length != 3 })) return null
        val part = if (decimal == null) "" else typed.substringAfterLast(decimal)
        val digits = groups.joinToString("")
        if (digits.isEmpty() && part.isEmpty() || !(digits + part).all { it in '0'..'9' }) return null
        return "${digits.ifEmpty { "0" }}.${part.ifEmpty { "0" }}".toBigDecimalOrNull()?.stripTrailingZeros()
    }

    /** With [digits] that count, or all those before the comma; the thousands apart, unless it is for another app to read. */
    fun write(number: BigDecimal, digits: Int = 12, apart: Boolean = true): String {
        val round = number.round(MathContext((number.precision() - number.scale()).coerceIn(digits, 15))).stripTrailingZeros()
        val size = round.precision() - round.scale()
        if (round.signum() != 0 && (size > 15 || size < -8)) {
            val power = round.precision() - round.scale() - 1
            return write(round.movePointLeft(power), digits, false) + if (apart) " × 10" + "$power".map(::raised).joinToString("") else "E$power"
        }
        val format = DecimalFormat("0", signs).apply {
            isGroupingUsed = apart
            groupingSize = 3
            maximumFractionDigits = maxOf(round.scale(), 0)
        }
        return format.format(round).replace('-', '−'.takeIf { apart } ?: '-')
    }

    private fun raised(digit: Char): Char = if (digit == '-') '⁻' else "⁰¹²³⁴⁵⁶⁷⁸⁹"[digit - '0']
}
