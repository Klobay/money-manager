package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate

data class Lookup(
    val people: Map<String, String> = emptyMap(),
    val categories: Map<String, String> = emptyMap(),
    val accounts: Map<String, String> = emptyMap()
)

data class TxFilter(
    val range: DateRange? = null,
    val types: Set<TxType> = emptySet(),
    val categoryIds: Set<String> = emptySet(),
    val personIds: Set<String> = emptySet(),
    val accountIds: Set<String> = emptySet(),
    val allocationId: String? = null,
    val currency: String? = null,
    val minAmount: BigDecimal? = null,
    val maxAmount: BigDecimal? = null,
    val search: String = ""
)

data class DaySummary(
    val date: LocalDate,
    val items: List<Transaction>,
    val allocationsReceived: List<Allocation>,
    val income: CurrencyTotals,
    val personalExpenses: CurrencyTotals,
    val net: CurrencyTotals,
    val entrustedSpent: CurrencyTotals
)

object TxQuery {
    fun apply(txs: List<Transaction>, f: TxFilter, lookup: Lookup = Lookup()): List<Transaction> {
        val tokens = f.search.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return txs.filter { t ->
            (f.range == null || t.date in f.range) &&
                (f.types.isEmpty() || t.type in f.types) &&
                (f.categoryIds.isEmpty() || t.categoryId in f.categoryIds) &&
                (f.personIds.isEmpty() || t.personId in f.personIds) &&
                (f.accountIds.isEmpty() || t.accountId in f.accountIds || t.toAccountId in f.accountIds) &&
                (f.allocationId == null || t.allocationId == f.allocationId) &&
                (f.currency == null || t.currency == f.currency) &&
                (f.minAmount == null || t.amount >= f.minAmount) &&
                (f.maxAmount == null || t.amount <= f.maxAmount) &&
                (tokens.isEmpty() || haystack(t, lookup).let { h -> tokens.all { it in h } })
        }.sortedWith(compareByDescending<Transaction> { it.dateTime }.thenBy { it.id })
    }

    private fun haystack(t: Transaction, l: Lookup): String =
        listOfNotNull(
            t.description, t.notes, t.personId?.let(l.people::get), t.categoryId?.let(l.categories::get), t.accountId?.let(l.accounts::get), t.toAccountId?.let(l.accounts::get)
        ).joinToString(" ").lowercase()

    fun groupByDay(txs: List<Transaction>, allocations: List<Allocation>, received: List<Allocation> = allocations): List<DaySummary> {
        val byDay = txs.groupBy { it.date }
        val receivedByDay = received.groupBy { it.receivedAt.toLocalDate() }
        val byId = allocations.associateBy { it.id }
        return (byDay.keys + receivedByDay.keys).sortedDescending().map { day ->
            val items = byDay[day].orEmpty().sortedWith(compareByDescending<Transaction> { it.dateTime }.thenBy { it.id })
            daySummary(day, items, receivedByDay[day].orEmpty(), byId)
        }
    }

    private fun daySummary(day: LocalDate, items: List<Transaction>, received: List<Allocation>, byId: Map<String, Allocation>): DaySummary {
        val income = LinkedHashMap<String, BigDecimal>()
        val expenses = LinkedHashMap<String, BigDecimal>()
        val entrusted = LinkedHashMap<String, BigDecimal>()
        for (a in received) if (a.kind.countsAsIncome) income.addTo(a.currency, a.originalAmount)
        for (t in items) {
            val a = t.allocationId?.let(byId::get)
            when (t.type) {
                TxType.INCOME -> if (t.allocationId == null) income.addTo(t.currency, t.amount)
                TxType.ALLOCATION_FUNDING -> if (a?.kind?.countsAsIncome == true) income.addTo(t.currency, t.amount)
                TxType.EXPENSE, TxType.REFUND -> {
                    val signed = if (t.type == TxType.EXPENSE) t.amount else t.amount.negate()
                    if (t.allocationId == null || a?.kind?.personalMoney == true) expenses.addTo(t.currency, signed)
                    else if (a != null) entrusted.addTo(t.currency, signed)
                }
                else -> Unit
            }
        }
        val net = LinkedHashMap<String, BigDecimal>()
        (income.keys + expenses.keys).toSortedSet().forEach { c -> net[c] = (income[c] ?: BigDecimal.ZERO) - (expenses[c] ?: BigDecimal.ZERO) }
        return DaySummary(day, items, received, income, expenses, net, entrusted)
    }
}
