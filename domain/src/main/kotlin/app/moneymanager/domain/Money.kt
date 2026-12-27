package app.moneymanager.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Money {
    val SUPPORTED = listOf("DZD", "EUR", "USD")

    fun parse(text: String): BigDecimal? {
        val plain = normalize(text) ?: return null
        return plain.toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP)?.takeIf { it.signum() > 0 }
    }

    private val plainNumber = Regex("\\d+(\\.\\d*)?|\\.\\d+")
    private val groupedByComma = Regex("[1-9]\\d{0,2},\\d{3}")

    private fun normalize(text: String): String? {
        val raw = buildString {
            for (c in text) when {
                c.isWhitespace() || c == '\u00A0' || c == '\u202F' || c == '\u066C' || c == '\'' -> Unit
                c.isDigit() -> append(Character.digit(c, 10))
                c == '\u066B' -> append('.')
                else -> append(c)
            }
        }
        val dots = raw.count { it == '.' }
        val commas = raw.count { it == ',' }
        val plain = when {
            dots > 0 && commas > 0 ->
                if (raw.lastIndexOf(',') > raw.lastIndexOf('.')) raw.replace(".", "").replace(',', '.') else raw.replace(",", "")
            commas > 1 || groupedByComma.matches(raw) -> raw.replace(",", "")
            commas == 1 -> raw.replace(',', '.')
            dots > 1 -> raw.replace(".", "")
            else -> raw
        }
        return plain.takeIf { plainNumber.matches(it) }
    }

    fun format(amount: BigDecimal, currency: String): String {
        val whole = amount.stripTrailingZeros().scale() <= 0
        val pattern = if (whole) "#,##0" else "#,##0.00"
        val body = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US)).format(amount)
        return when (currency) {
            "EUR" -> "€$body"
            "USD" -> "$$body"
            else -> "$body $currency"
        }
    }

    fun number(amount: BigDecimal): String {
        val whole = amount.stripTrailingZeros().scale() <= 0
        return DecimalFormat(if (whole) "#,##0" else "#,##0.00", DecimalFormatSymbols(Locale.US)).format(amount)
    }

    fun formatSigned(amount: BigDecimal, currency: String): String {
        val sign = if (amount.signum() < 0) "−" else if (amount.signum() > 0) "+" else ""
        return sign + format(amount.abs(), currency)
    }

    fun total(items: Iterable<Pair<String, BigDecimal>>): CurrencyTotals {
        val out = LinkedHashMap<String, BigDecimal>()
        items.forEach { (c, v) -> out.addTo(c, v) }
        return out
    }
}
