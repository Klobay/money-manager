package app.moneymanager.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object Money {
    val SUPPORTED = listOf("DZD", "EUR", "USD")

    fun parse(text: String): BigDecimal? {
        val cleaned = text.trim().replace(" ", "").replace(",", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }?.setScale(2, RoundingMode.HALF_UP)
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
