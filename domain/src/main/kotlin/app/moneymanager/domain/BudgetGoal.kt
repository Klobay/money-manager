package app.moneymanager.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class BudgetPeriod { WEEKLY, MONTHLY, CUSTOM }

data class Budget(
    val id: String,
    val name: String,
    val categoryId: String?,
    val limit: BigDecimal,
    val currency: String,
    val period: BudgetPeriod,
    val customRange: DateRange? = null,
    val includeEntrusted: Boolean = false,
    val thresholds: List<Int> = listOf(75, 90, 100)
) {
    init {
        require(limit.signum() > 0) { "Budget limit must be positive" }
        require(period != BudgetPeriod.CUSTOM || customRange != null) { "Custom budget needs a range" }
    }
}

data class BudgetProgress(
    val range: DateRange,
    val limit: BigDecimal,
    val spent: BigDecimal,
    val remaining: BigDecimal,
    val percent: BigDecimal,
    val daysRemaining: Long,
    val crossedThreshold: Int?
)

object BudgetEngine {
    fun rangeFor(budget: Budget, anchor: LocalDate): DateRange = when (budget.period) {
        BudgetPeriod.WEEKLY -> Periods.of(PeriodKind.WEEK, anchor)!!
        BudgetPeriod.MONTHLY -> Periods.of(PeriodKind.MONTH, anchor)!!
        BudgetPeriod.CUSTOM -> budget.customRange!!
    }

    fun progress(budget: Budget, anchor: LocalDate, allocations: List<Allocation>, txs: List<Transaction>): BudgetProgress {
        val range = rangeFor(budget, anchor)
        val byId = allocations.associateBy { it.id }
        var spent = BigDecimal.ZERO
        for (t in txs) {
            if (t.currency != budget.currency || t.date !in range) continue
            if (t.type != TxType.EXPENSE && t.type != TxType.REFUND) continue
            if (budget.categoryId != null && t.categoryId != budget.categoryId) continue
            val counts = if (t.allocationId == null) true else {
                val a = byId[t.allocationId]
                a != null && (a.kind.personalMoney || budget.includeEntrusted)
            }
            if (!counts) continue
            spent += if (t.type == TxType.EXPENSE) t.amount else t.amount.negate()
        }
        val percent = spent.multiply(BigDecimal(100)).divide(budget.limit, 1, RoundingMode.HALF_UP)
        val days = if (anchor.isAfter(range.end)) 0L else ChronoUnit.DAYS.between(maxOf(anchor, range.start), range.end) + 1
        val crossed = budget.thresholds.sorted().lastOrNull { percent >= BigDecimal(it) }
        return BudgetProgress(range, budget.limit, spent, budget.limit - spent, percent, days, crossed)
    }
}

data class GoalProgress(
    val saved: BigDecimal,
    val remaining: BigDecimal,
    val percent: BigDecimal,
    val suggestedMonthly: BigDecimal?,
    val suggestedDaily: BigDecimal?
)

object GoalEngine {
    fun progress(goal: Goal, txs: List<Transaction>, today: LocalDate): GoalProgress {
        var saved = BigDecimal.ZERO
        for (t in txs) {
            if (t.goalId != goal.id || t.currency != goal.currency) continue
            if (t.type == TxType.GOAL_CONTRIBUTION) saved += t.amount
            if (t.type == TxType.GOAL_WITHDRAWAL) saved -= t.amount
        }
        val remaining = (goal.target - saved).max(BigDecimal.ZERO)
        val percent = saved.multiply(BigDecimal(100)).divide(goal.target, 1, RoundingMode.HALF_UP).min(BigDecimal(100))
        val date = goal.targetDate
        if (date == null || !date.isAfter(today) || remaining.signum() == 0) {
            return GoalProgress(saved, remaining, percent, null, null)
        }
        val days = ChronoUnit.DAYS.between(today, date)
        val months = maxOf(1L, ChronoUnit.MONTHS.between(today, date))
        return GoalProgress(
            saved, remaining, percent,
            remaining.divide(BigDecimal(months), 2, RoundingMode.CEILING),
            remaining.divide(BigDecimal(days), 2, RoundingMode.CEILING)
        )
    }
}

data class PersonSummary(
    val entrustedReceived: CurrencyTotals,
    val spentFromTheirAllocations: CurrencyTotals,
    val remainingInTheirAllocations: CurrencyTotals,
    val owedToMe: CurrencyTotals,
    val iOweThem: CurrencyTotals,
    val activeAllocationIds: List<String>
)

object PersonEngine {
    fun summarize(personId: String, allocations: List<Allocation>, debts: List<Debt>, txs: List<Transaction>, today: LocalDate): PersonSummary {
        val received = LinkedHashMap<String, BigDecimal>()
        val spent = LinkedHashMap<String, BigDecimal>()
        val remaining = LinkedHashMap<String, BigDecimal>()
        val active = mutableListOf<String>()
        for (a in allocations.filter { it.personId == personId && it.kind == AllocationKind.ENTRUSTED }) {
            val s = AllocationEngine.summarize(a, txs)
            received.addTo(a.currency, s.original + s.additionalFunding)
            spent.addTo(a.currency, s.spent)
            if (a.status == AllocationStatus.ACTIVE || (a.status == AllocationStatus.COMPLETED && s.remaining.signum() > 0)) {
                remaining.addTo(a.currency, s.remaining)
            }
            if (a.status == AllocationStatus.ACTIVE) active += a.id
        }
        val owed = LinkedHashMap<String, BigDecimal>()
        val iOwe = LinkedHashMap<String, BigDecimal>()
        for (d in debts.filter { it.personId == personId && !it.archived }) {
            val out = DebtEngine.summarize(d, txs, today).outstanding
            if (out.signum() > 0) (if (d.direction == DebtDirection.OWED_TO_ME) owed else iOwe).addTo(d.currency, out)
        }
        return PersonSummary(received, spent, remaining, owed, iOwe, active)
    }
}
