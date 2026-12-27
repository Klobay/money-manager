package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class DueStage { TOMORROW, TODAY, OVERDUE }

data class DebtReminder(val key: String, val debt: Debt, val outstanding: BigDecimal, val stage: DueStage)

data class BudgetAlert(val key: String, val budget: Budget, val progress: BudgetProgress, val over: Boolean)

object ReminderEngine {
    fun debts(debts: List<Debt>, txs: List<Transaction>, today: LocalDate): List<DebtReminder> {
        val byDebt = txs.filter { it.debtId != null }.groupBy { it.debtId }
        return debts.mapNotNull { d ->
            val due = d.dueDate
            if (d.archived || due == null) return@mapNotNull null
            val left = DebtEngine.summarize(d, byDebt[d.id].orEmpty(), today).outstanding
            if (left.signum() <= 0) return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, due)
            when {
                days == 1L -> DebtReminder("debt-${d.id}-$due-tomorrow", d, left, DueStage.TOMORROW)
                days == 0L -> DebtReminder("debt-${d.id}-$due-today", d, left, DueStage.TODAY)
                days < 0L -> DebtReminder("debt-${d.id}-$due-late-${(-days - 1) / 7}", d, left, DueStage.OVERDUE)
                else -> null
            }
        }
    }

    fun budgets(budgets: List<Budget>, allocations: List<Allocation>, txs: List<Transaction>, today: LocalDate): List<BudgetAlert> = budgets.mapNotNull { b ->
        val p = BudgetEngine.progress(b, today, allocations, txs)
        if (today !in p.range) return@mapNotNull null
        val percent = p.percent
        when {
            percent > BigDecimal(100) -> BudgetAlert("budget-${b.id}-${p.range.start}-over", b, p, true)
            percent >= BigDecimal(90) -> BudgetAlert("budget-${b.id}-${p.range.start}-near", b, p, false)
            else -> null
        }
    }
}
