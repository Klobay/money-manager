package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

typealias CurrencyTotals = Map<String, BigDecimal>

enum class TxType {
    INCOME, EXPENSE, TRANSFER, ALLOCATION_FUNDING, ALLOCATION_RETURN,
    ALLOCATION_TRANSFER_OUT, ALLOCATION_TRANSFER_IN, DEBT_BORROWED, DEBT_REPAYMENT,
    MONEY_LENT, LOAN_REPAYMENT_RECEIVED, REFUND, GOAL_CONTRIBUTION, GOAL_WITHDRAWAL
}

enum class AllocationKind(val countsAsIncome: Boolean, val personalMoney: Boolean) {
    PERSONAL_INCOME(true, true),
    ENTRUSTED(false, false),
    BORROWED(false, true),
    REIMBURSEMENT(false, false),
    ACCOUNT_TRANSFER(false, true),
    OTHER(false, true)
}

enum class AllocationStatus { ACTIVE, COMPLETED, ARCHIVED }
enum class DebtDirection { I_OWE, OWED_TO_ME }
enum class DebtStatus { ACTIVE, PARTIALLY_PAID, PAID, OVERDUE }
enum class GoalStatus { ACTIVE, PAUSED, COMPLETED, ARCHIVED }

data class Allocation(
    val id: String,
    val title: String,
    val originalAmount: BigDecimal,
    val currency: String,
    val receivedAt: LocalDateTime,
    val personId: String? = null,
    val kind: AllocationKind = AllocationKind.ENTRUSTED,
    val status: AllocationStatus = AllocationStatus.ACTIVE,
    val accountId: String? = null,
    val categoryId: String? = null,
    val purpose: String = "",
    val notes: String = ""
) {
    init {
        require(originalAmount.signum() > 0) { "Allocation amount must be positive" }
    }
}

data class Transaction(
    val id: String,
    val type: TxType,
    val amount: BigDecimal,
    val currency: String,
    val dateTime: LocalDateTime,
    val description: String = "",
    val categoryId: String? = null,
    val personId: String? = null,
    val accountId: String? = null,
    val toAccountId: String? = null,
    val allocationId: String? = null,
    val debtId: String? = null,
    val goalId: String? = null,
    val groupId: String? = null,
    val notes: String = ""
) {
    init {
        require(amount.signum() > 0) { "Transaction amount must be positive; direction is defined by type" }
    }

    val date: LocalDate get() = dateTime.toLocalDate()
}

data class Debt(
    val id: String,
    val personId: String?,
    val direction: DebtDirection,
    val originalAmount: BigDecimal,
    val currency: String,
    val createdAt: LocalDate,
    val dueDate: LocalDate? = null,
    val description: String = "",
    val interestRate: BigDecimal? = null,
    val archived: Boolean = false,
    val notes: String = ""
) {
    init {
        require(originalAmount.signum() > 0) { "Debt amount must be positive" }
    }
}

data class Goal(
    val id: String,
    val name: String,
    val target: BigDecimal,
    val currency: String,
    val targetDate: LocalDate? = null,
    val status: GoalStatus = GoalStatus.ACTIVE
)

internal fun MutableMap<String, BigDecimal>.addTo(currency: String, value: BigDecimal) {
    merge(currency, value, BigDecimal::add)
}

val TxType.isOutflowForDisplay: Boolean
    get() = this in setOf(
        TxType.EXPENSE, TxType.DEBT_REPAYMENT, TxType.MONEY_LENT, TxType.ALLOCATION_RETURN,
        TxType.ALLOCATION_TRANSFER_OUT, TxType.GOAL_CONTRIBUTION
    )

fun Transaction.signedAmount(): BigDecimal = if (type.isOutflowForDisplay) amount.negate() else amount
