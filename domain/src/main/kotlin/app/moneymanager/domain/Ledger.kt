package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate

data class PersonalSummary(
    val income: CurrencyTotals,
    val personalExpenses: CurrencyTotals,
    val netCashFlow: CurrencyTotals,
    val availableBalance: CurrencyTotals,
    val entrustedSpent: CurrencyTotals,
    val entrustedRemaining: CurrencyTotals,
    val owedToMe: CurrencyTotals,
    val iOwe: CurrencyTotals
)

object Ledger {
    private enum class Bucket { PERSONAL, ENTRUSTED, NONE }

    private fun bucket(t: Transaction, byId: Map<String, Allocation>): Bucket {
        if (t.allocationId == null) return Bucket.PERSONAL
        val a = byId[t.allocationId] ?: return Bucket.NONE
        return if (a.kind.personalMoney) Bucket.PERSONAL else Bucket.ENTRUSTED
    }

    fun summary(
        allocations: List<Allocation>,
        txs: List<Transaction>,
        debts: List<Debt>,
        range: DateRange?,
        today: LocalDate,
        summaries: Map<String, AllocationSummary> = AllocationEngine.summarizeAll(allocations, txs)
    ): PersonalSummary {
        val byId = allocations.associateBy { it.id }
        val income = LinkedHashMap<String, BigDecimal>()
        val expenses = LinkedHashMap<String, BigDecimal>()
        val entrustedSpent = LinkedHashMap<String, BigDecimal>()
        fun inRange(d: LocalDate) = range == null || d in range

        for (a in allocations) if (a.kind.countsAsIncome && inRange(a.receivedAt.toLocalDate())) {
            income.addTo(a.currency, a.originalAmount)
        }
        for (t in txs) {
            if (!inRange(t.date)) continue
            val a = t.allocationId?.let(byId::get)
            when (t.type) {
                TxType.INCOME -> if (t.allocationId == null) income.addTo(t.currency, t.amount)
                TxType.ALLOCATION_FUNDING -> if (a != null && a.kind.countsAsIncome) income.addTo(t.currency, t.amount)
                TxType.EXPENSE, TxType.REFUND -> {
                    val v = if (t.type == TxType.EXPENSE) t.amount else t.amount.negate()
                    when (bucket(t, byId)) {
                        Bucket.PERSONAL -> expenses.addTo(t.currency, v)
                        Bucket.ENTRUSTED -> entrustedSpent.addTo(t.currency, v)
                        Bucket.NONE -> Unit
                    }
                }
                else -> Unit
            }
        }

        val currencies = (income.keys + expenses.keys).toSortedSet()
        val net = LinkedHashMap<String, BigDecimal>()
        currencies.forEach { c ->
            net[c] = (income[c] ?: BigDecimal.ZERO) - (expenses[c] ?: BigDecimal.ZERO)
        }

        val available = LinkedHashMap<String, BigDecimal>()
        for (a in allocations) if (a.kind.personalMoney) {
            available.addTo(a.currency, summaries.getValue(a.id).remaining)
        }
        for (t in txs) {
            if (t.allocationId != null) continue
            when (t.type) {
                TxType.INCOME, TxType.REFUND, TxType.GOAL_WITHDRAWAL ->
                    available.addTo(t.currency, t.amount)
                TxType.EXPENSE, TxType.GOAL_CONTRIBUTION ->
                    available.addTo(t.currency, t.amount.negate())
                else -> Unit
            }
        }

        val entrustedRemaining = LinkedHashMap<String, BigDecimal>()
        for (a in allocations) if (!a.kind.personalMoney && a.status != AllocationStatus.ARCHIVED) {
            val left = summaries.getValue(a.id).remaining
            if (a.status == AllocationStatus.ACTIVE || left.signum() > 0) entrustedRemaining.addTo(a.currency, left)
        }

        val owedToMe = LinkedHashMap<String, BigDecimal>()
        val iOwe = LinkedHashMap<String, BigDecimal>()
        for (d in debts) {
            if (d.archived) continue
            val s = DebtEngine.summarize(d, txs, today)
            if (s.outstanding.signum() == 0) continue
            (if (d.direction == DebtDirection.OWED_TO_ME) owedToMe else iOwe).addTo(d.currency, s.outstanding)
        }

        return PersonalSummary(income, expenses, net, available, entrustedSpent, entrustedRemaining, owedToMe, iOwe)
    }
}
