package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate

data class DebtSummary(
    val debtId: String,
    val currency: String,
    val original: BigDecimal,
    val repaid: BigDecimal,
    val status: DebtStatus
) {
    val outstanding: BigDecimal get() = (original - repaid).max(BigDecimal.ZERO)
    val overpaid: BigDecimal get() = (repaid - original).max(BigDecimal.ZERO)
}

object DebtEngine {
    private val repaymentTypes = setOf(TxType.DEBT_REPAYMENT, TxType.LOAN_REPAYMENT_RECEIVED)

    fun repayments(debt: Debt, txs: List<Transaction>) =
        txs.filter { it.debtId == debt.id && it.type in repaymentTypes && it.currency == debt.currency }

    fun summarize(debt: Debt, txs: List<Transaction>, today: LocalDate): DebtSummary {
        val repaid = repayments(debt, txs).fold(BigDecimal.ZERO) { a, t -> a + t.amount }
        val outstanding = debt.originalAmount - repaid
        val status = when {
            outstanding.signum() <= 0 -> DebtStatus.PAID
            debt.dueDate != null && today.isAfter(debt.dueDate) -> DebtStatus.OVERDUE
            repaid.signum() > 0 -> DebtStatus.PARTIALLY_PAID
            else -> DebtStatus.ACTIVE
        }
        return DebtSummary(debt.id, debt.currency, debt.originalAmount, repaid, status)
    }

    fun repaymentType(direction: DebtDirection) =
        if (direction == DebtDirection.I_OWE) TxType.DEBT_REPAYMENT else TxType.LOAN_REPAYMENT_RECEIVED

    fun wouldOverpay(summary: DebtSummary, amount: BigDecimal) = amount > summary.outstanding
}
