package app.moneymanager.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

data class CategoryShare(val categoryId: String?, val currency: String, val total: BigDecimal, val percent: BigDecimal, val count: Int)
data class MonthComparison(val current: BigDecimal, val previous: BigDecimal, val changePercent: BigDecimal?)
data class DayActivity(val date: LocalDate, val income: CurrencyTotals, val expenses: CurrencyTotals, val count: Int)
data class TrendPoint(val month: YearMonth, val currency: String, val income: BigDecimal, val expenses: BigDecimal)

object Insights {
    private fun monthRange(m: YearMonth) = DateRange(m.atDay(1), m.atEndOfMonth())

    fun categoryBreakdown(allocations: List<Allocation>, txs: List<Transaction>, range: DateRange?): List<CategoryShare> {
        val byId = allocations.associateBy { it.id }
        val personal = txs.filter { t ->
            (t.type == TxType.EXPENSE || t.type == TxType.REFUND) && (range == null || t.date in range) &&
                (t.allocationId == null || byId[t.allocationId]?.kind?.personalMoney == true)
        }
        val out = mutableListOf<CategoryShare>()
        for ((currency, items) in personal.groupBy { it.currency }.toSortedMap()) {
            val rows = items.groupBy { it.categoryId }.map { (cat, list) ->
                Triple(cat, list.size, list.fold(BigDecimal.ZERO) { a, t -> if (t.type == TxType.EXPENSE) a + t.amount else a - t.amount })
            }.filter { it.third.signum() > 0 }
            val sum = rows.fold(BigDecimal.ZERO) { a, r -> a + r.third }
            rows.sortedByDescending { it.third }.forEach {
                out += CategoryShare(it.first, currency, it.third, it.third.multiply(BigDecimal(100)).divide(sum, 1, RoundingMode.HALF_UP), it.second)
            }
        }
        return out
    }

    fun spending(allocations: List<Allocation>, txs: List<Transaction>, ranges: List<DateRange>, currency: String): List<BigDecimal> {
        val byId = allocations.associateBy { it.id }
        val totals = Array(ranges.size) { BigDecimal.ZERO }
        for (t in txs) {
            if (t.currency != currency || (t.type != TxType.EXPENSE && t.type != TxType.REFUND)) continue
            if (t.allocationId != null && byId[t.allocationId]?.kind?.personalMoney != true) continue
            val date = t.date
            val signed = if (t.type == TxType.EXPENSE) t.amount else t.amount.negate()
            for (i in ranges.indices) if (date in ranges[i]) totals[i] += signed
        }
        return totals.toList()
    }

    fun topCategory(shares: List<CategoryShare>, currency: String): CategoryShare? =
        shares.filter { it.currency == currency }.maxByOrNull { it.total }

    fun monthOverMonth(allocations: List<Allocation>, txs: List<Transaction>, anchor: LocalDate, today: LocalDate): Map<String, MonthComparison> {
        val cur = YearMonth.from(anchor)
        val now = Ledger.summary(allocations, txs, emptyList(), monthRange(cur), today).personalExpenses
        val before = Ledger.summary(allocations, txs, emptyList(), monthRange(cur.minusMonths(1)), today).personalExpenses
        val out = linkedMapOf<String, MonthComparison>()
        for (c in (now.keys + before.keys).toSortedSet()) {
            val a = now[c] ?: BigDecimal.ZERO
            val b = before[c] ?: BigDecimal.ZERO
            val change = if (b.signum() == 0) null else (a - b).multiply(BigDecimal(100)).divide(b, 1, RoundingMode.HALF_UP)
            out[c] = MonthComparison(a, b, change)
        }
        return out
    }

    fun calendarDays(allocations: List<Allocation>, txs: List<Transaction>, month: YearMonth, today: LocalDate): Map<LocalDate, DayActivity> {
        val range = monthRange(month)
        val byDay = txs.filter { it.date in range }.groupBy { it.date }
        val allocDays = allocations.map { it.receivedAt.toLocalDate() }.filter { it in range }
        val out = linkedMapOf<LocalDate, DayActivity>()
        for (day in (byDay.keys + allocDays).toSortedSet()) {
            val s = Ledger.summary(allocations, byDay[day].orEmpty(), emptyList(), DateRange(day, day), today)
            out[day] = DayActivity(day, s.income, s.personalExpenses, byDay[day].orEmpty().size)
        }
        return out
    }

    fun trend(allocations: List<Allocation>, txs: List<Transaction>, endMonth: YearMonth, months: Int, today: LocalDate): List<TrendPoint> {
        val currencies = (allocations.map { it.currency } + txs.map { it.currency }).toSortedSet()
        val out = mutableListOf<TrendPoint>()
        for (back in months - 1 downTo 0) {
            val m = endMonth.minusMonths(back.toLong())
            val s = Ledger.summary(allocations, txs, emptyList(), monthRange(m), today)
            for (c in currencies) out += TrendPoint(m, c, s.income[c] ?: BigDecimal.ZERO, s.personalExpenses[c] ?: BigDecimal.ZERO)
        }
        return out
    }
}
