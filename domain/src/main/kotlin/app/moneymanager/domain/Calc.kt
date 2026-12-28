package app.moneymanager.domain

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object Calc {
    private const val SIGNS = "+-*/"
    private const val LONGEST = 48

    fun isMath(text: String): Boolean = text.any { it in SIGNS }

    fun press(text: String, key: Char): String {
        val current = text.takeLastWhile { it !in SIGNS }
        return when {
            key == '<' -> text.dropLast(1)
            key in SIGNS -> when {
                text.isEmpty() -> text
                text.last() in SIGNS || text.last() == '.' -> press(text.dropLast(1), key)
                else -> text + key
            }
            text.length >= LONGEST -> text
            key == '.' -> if ('.' in current) text else text + if (current.isEmpty()) "0." else "."
            '.' in current -> if (current.substringAfter('.').length >= 2) text else text + key
            current == "0" -> text.dropLast(1) + key
            current.length >= 9 -> text
            else -> text + key
        }
    }

    fun value(text: String): BigDecimal? {
        val clean = text.trimEnd { it in SIGNS || it == '.' }
        if (clean.isEmpty()) return null
        var total = BigDecimal.ZERO
        var part = BigDecimal.ZERO
        var sign = '+'
        var i = 0
        while (i < clean.length) {
            val number = clean.substring(i).takeWhile { it !in SIGNS }
            val n = number.toBigDecimalOrNull() ?: return null
            when (sign) {
                '+' -> { total += part; part = n }
                '-' -> { total += part; part = n.negate() }
                '*' -> part = part.multiply(n)
                else -> part = if (n.signum() == 0) return null else part.divide(n, MathContext.DECIMAL64)
            }
            i += number.length
            if (i < clean.length) sign = clean[i++]
        }
        return (total + part).setScale(2, RoundingMode.HALF_UP).takeIf { it.signum() > 0 && it.precision() <= 17 }
    }

    fun shown(text: String): String {
        if (text.isEmpty()) return "0"
        val out = StringBuilder()
        var number = ""
        fun flush() {
            if (number.isEmpty()) return
            out.append(number.substringBefore('.').reversed().chunked(3).joinToString(",").reversed())
            if ('.' in number) out.append('.').append(number.substringAfter('.'))
            number = ""
        }
        for (c in text) if (c in SIGNS) {
            flush()
            out.append(' ').append(when (c) { '+' -> '+'; '-' -> '−'; '*' -> '×'; else -> '÷' }).append(' ')
        } else number += c
        flush()
        return out.toString().trimEnd()
    }
}
