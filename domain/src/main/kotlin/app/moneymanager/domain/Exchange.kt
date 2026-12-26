package app.moneymanager.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

data class ExchangeRate(val from: String, val to: String, val rate: BigDecimal, val asOf: LocalDate, val source: String = "manual") {
    init {
        require(rate.signum() > 0) { "Rate must be positive" }
        require(from != to) { "Rate needs two different currencies" }
    }
}

data class Converted(val amount: BigDecimal, val rateUsed: BigDecimal?, val asOf: LocalDate?, val isEstimate: Boolean)
data class ConvertedTotal(val total: BigDecimal, val missing: Set<String>, val conversions: Map<String, Converted>)

object Conversion {
    private fun find(from: String, to: String, rates: List<ExchangeRate>): Pair<BigDecimal, LocalDate>? {
        rates.filter { it.from == from && it.to == to }.maxByOrNull { it.asOf }?.let { return it.rate to it.asOf }
        rates.filter { it.from == to && it.to == from }.maxByOrNull { it.asOf }?.let {
            return BigDecimal.ONE.divide(it.rate, 10, RoundingMode.HALF_UP) to it.asOf
        }
        return null
    }

    fun convert(amount: BigDecimal, from: String, to: String, rates: List<ExchangeRate>): Converted? {
        if (from == to) return Converted(amount, null, null, false)
        val (rate, asOf) = find(from, to, rates) ?: return null
        return Converted(amount.multiply(rate).setScale(2, RoundingMode.HALF_UP), rate, asOf, true)
    }

    fun totalIn(totals: CurrencyTotals, target: String, rates: List<ExchangeRate>): ConvertedTotal {
        var sum = BigDecimal.ZERO
        val missing = mutableSetOf<String>()
        val used = LinkedHashMap<String, Converted>()
        for ((c, v) in totals) {
            val conv = convert(v, c, target, rates)
            if (conv == null) missing += c else {
                sum += conv.amount
                used[c] = conv
            }
        }
        return ConvertedTotal(sum, missing, used)
    }
}
