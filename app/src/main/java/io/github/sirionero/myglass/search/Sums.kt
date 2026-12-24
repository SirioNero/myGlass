package io.github.sirionero.myglass.search

import java.math.BigDecimal
import java.math.BigDecimal.ONE
import java.math.BigDecimal.ZERO
import java.math.MathContext

/** A mobile number as it is written in Italy, "347-1234567": who types it wants to call, and not to subtract. */
private val mobile = Regex("""3\d\d[-/]\d{6,7}""")

/** What comes of "12*7", "15% of 80", "(3+4)^2" or "√2"; null for what is not a sum. A number by itself is not one. */
fun sum(typed: String, numbers: Numbers): BigDecimal? {
    // Most of what is typed is a name: it is not even looked at.
    if (typed.length > 80 || typed.none { it in '0'..'9' || it == 'π' }) return null
    if (mobile.matches(typed.trim())) return null
    val signs = signsOf(typed, numbers) ?: return null
    // What is still being typed counts up to there: "12*7+" is 84.
    val said = signs.dropLastWhile { it is Sign.Do && it.sign in "+-*/^(√" }
    if (said.none { it is Sign.Do && it.sign in "+-*/^%√" }) return null
    return runCatching { Sum(said).all() }.getOrNull()?.takeIf { said.size > if (said[0] is Sign.Do && (said[0] as Sign.Do).sign in "+-") 2 else 1 }
}

private sealed interface Sign {
    class Number(val value: BigDecimal) : Sign
    class Do(val sign: Char) : Sign
}

/** The signs said in words, as somebody does to a phone: "15% di 80" is a product. */
private val spoken = mapOf(
    "x" to '*', "per" to '*', "times" to '*', "di" to '*', "of" to '*', "piu" to '+', "plus" to '+', "meno" to '-', "minus" to '-',
    "diviso" to '/', "fratto" to '/', "over" to '/', "divided" to '/', "pi" to 'π', "radice" to '√', "sqrt" to '√',
)

private fun signsOf(typed: String, numbers: Numbers): List<Sign>? = buildList {
    var i = 0
    while (i < typed.length) {
        val c = typed[i]
        when {
            c.isWhitespace() -> i++
            c in '0'..'9' || (c == '.' || c == ',') && typed.getOrNull(i + 1).let { it != null && it in '0'..'9' } -> {
                var end = i
                while (end < typed.length && (typed[end] in '0'..'9' || typed[end] == '.' || typed[end] == ',')) end++
                val word = typed.substring(i, end).trimEnd('.', ',')
                // "06 1234" and "007" are not quantities.
                if (word.length > 1 && word[0] == '0' && word[1] in '0'..'9') return null
                add(Sign.Number(numbers.read(word) ?: return null))
                i = end
            }
            c in "+*/^%()√π-" -> { add(Sign.Do(c)); i++ }
            c in "×·∙" -> { add(Sign.Do('*')); i++ }
            c == '÷' -> { add(Sign.Do('/')); i++ }
            c in "−–" -> { add(Sign.Do('-')); i++ }
            c == '²' || c == '³' -> { add(Sign.Do('^')); add(Sign.Number(BigDecimal(if (c == '²') 2 else 3))); i++ }
            c == '=' && typed.substring(i + 1).isBlank() -> i++
            c.isLetter() -> {
                var end = i
                while (end < typed.length && typed[end].isLetter()) end++
                val word = wordsOf(typed.substring(i, end)).trim()
                i = end
                // "Divided by", "diviso per", "radice quadrata di": one sign in more words.
                val before = (lastOrNull() as? Sign.Do)?.sign
                val along = before == '/' && (word == "by" || word == "per") || before == '√' && (word == "quadrata" || word == "di")
                if (!along) add(Sign.Do(spoken[word] ?: return null))
            }
            else -> return null
        }
    }
}

/** Reads the signs one after the other: sums of products of powers. What makes no sense throws. */
private class Sum(private val signs: List<Sign>) {
    private var at = 0

    /** What was just read is "10%", which in "80+10%" is ten in a hundred of 80. */
    private var part = false

    fun all(): BigDecimal = plus().also { require(at == signs.size) }

    private fun next(): Char? = (signs.getOrNull(at) as? Sign.Do)?.sign
    private fun take(sign: Char): Boolean = (next() == sign).also { if (it) at++ }

    private fun plus(): BigDecimal {
        var sum = times()
        while (next() == '+' || next() == '-') {
            val less = signs[at++].let { it is Sign.Do && it.sign == '-' }
            var other = times()
            if (part) other = sum.multiply(other, exact)
            part = false
            sum = if (less) sum.subtract(other, exact) else sum.add(other, exact)
        }
        return sum
    }

    private fun times(): BigDecimal {
        var product = signed()
        while (true) {
            product = when {
                take('*') -> product.multiply(signed(), exact)
                take('/') -> product.divide(signed(), exact)
                // "2(3+4)" and "2π".
                next() == '(' || next() == 'π' || next() == '√' -> product.multiply(signed(), exact)
                else -> return product
            }
            part = false
        }
    }

    private fun signed(): BigDecimal = when {
        take('-') -> signed().negate()
        take('+') -> signed()
        else -> power()
    }

    private fun power(): BigDecimal {
        val base = percent()
        if (!take('^')) return base
        val times = signed()
        part = false
        val whole = times.stripTrailingZeros().scale() <= 0 && times.abs() <= MOST
        if (whole && (base.signum() != 0 || times.signum() >= 0)) return base.pow(times.intValueExact(), exact)
        return near(Math.pow(base.toDouble(), times.toDouble()))
    }

    private fun percent(): BigDecimal {
        var value = one()
        part = false
        while (take('%')) {
            value = value.movePointLeft(2)
            part = true
        }
        return value
    }

    private fun one(): BigDecimal {
        val sign = signs[at++]
        if (sign is Sign.Number) return sign.value
        return when ((sign as Sign.Do).sign) {
            'π' -> PI
            '√' -> {
                val of = percent()
                require(of.signum() >= 0)
                near(Math.sqrt(of.toDouble()))
            }
            // The last brackets may still have to be typed.
            '(' -> plus().also { require(at == signs.size || take(')')) }
            else -> throw IllegalArgumentException()
        }
    }

    private fun near(value: Double): BigDecimal {
        require(!value.isNaN() && !value.isInfinite())
        return if (value == 0.0) ZERO else if (value == 1.0) ONE else BigDecimal(value, MathContext(15))
    }

    private companion object {
        val PI = BigDecimal("3.141592653589793238462643383279503")

        /** The highest power that is worked out digit by digit. */
        val MOST = BigDecimal(9999)
    }
}
