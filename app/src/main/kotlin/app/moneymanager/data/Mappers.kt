package app.moneymanager.data

import app.moneymanager.domain.Allocation
import app.moneymanager.domain.AllocationKind
import app.moneymanager.domain.AllocationStatus
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxType
import java.math.BigDecimal
import java.time.LocalDateTime

fun AllocationEntity.toDomain() = Allocation(
    id, title, BigDecimal(originalAmount), currency, LocalDateTime.parse(receivedAt), personId,
    AllocationKind.valueOf(kind), AllocationStatus.valueOf(status), accountId, categoryId, purpose, notes
)

fun Allocation.toEntity() = AllocationEntity(
    id, title, originalAmount.toPlainString(), currency, receivedAt.toString(), personId,
    kind.name, status.name, accountId, categoryId, purpose, notes
)

fun TransactionEntity.toDomain() = Transaction(
    id, TxType.valueOf(type), BigDecimal(amount), currency, LocalDateTime.parse(dateTime), description,
    categoryId, personId, accountId, toAccountId, allocationId, debtId, goalId, groupId, notes
)

fun Transaction.toEntity() = TransactionEntity(
    id, type.name, amount.toPlainString(), currency, dateTime.toString(), description,
    categoryId, personId, accountId, toAccountId, allocationId, debtId, goalId, groupId, notes
)

fun DebtEntity.toDomain() = app.moneymanager.domain.Debt(
    id, personId, app.moneymanager.domain.DebtDirection.valueOf(direction), BigDecimal(originalAmount), currency,
    java.time.LocalDate.parse(createdAt), dueDate?.let(java.time.LocalDate::parse), description, interestRate?.let(::BigDecimal), archived, notes
)

fun app.moneymanager.domain.Debt.toEntity() = DebtEntity(
    id, personId, direction.name, originalAmount.toPlainString(), currency, createdAt.toString(), dueDate?.toString(),
    description, interestRate?.toPlainString(), archived, notes
)

fun GoalEntity.toDomain() = app.moneymanager.domain.Goal(
    id, name, BigDecimal(target), currency, targetDate?.let(java.time.LocalDate::parse), app.moneymanager.domain.GoalStatus.valueOf(status)
)

fun app.moneymanager.domain.Goal.toEntity() = GoalEntity(id, name, "savings", target.toPlainString(), currency, targetDate?.toString(), "", status.name)

fun BudgetEntity.toDomain(): app.moneymanager.domain.Budget {
    val range = if (customStart != null && customEnd != null)
        app.moneymanager.domain.DateRange(java.time.LocalDate.parse(customStart), java.time.LocalDate.parse(customEnd)) else null
    return app.moneymanager.domain.Budget(
        id, name, categoryId, BigDecimal(limitAmount), currency, app.moneymanager.domain.BudgetPeriod.valueOf(period), range,
        includeEntrusted, thresholds.split(",").mapNotNull { it.trim().toIntOrNull() }
    )
}

fun app.moneymanager.domain.Budget.toEntity() = BudgetEntity(
    id, name, categoryId, limit.toPlainString(), currency, period.name, customRange?.start?.toString(), customRange?.end?.toString(),
    includeEntrusted, thresholds.joinToString(",")
)

fun ExchangeRateEntity.toDomain() = app.moneymanager.domain.ExchangeRate(fromCurrency, toCurrency, BigDecimal(rate), java.time.LocalDate.parse(asOf), source)

fun app.moneymanager.domain.ExchangeRate.toEntity() = ExchangeRateEntity("$from-$to-$asOf", from, to, rate.toPlainString(), asOf.toString(), source)

fun app.moneymanager.domain.Category.toEntity(order: Int) = CategoryEntity(id, name, kind, icon, colorHex, order, archived)

fun RecurringEntity.toDomain() = app.moneymanager.domain.Recurring(
    id, app.moneymanager.domain.TxType.valueOf(type), BigDecimal(amount), currency, description, categoryId,
    app.moneymanager.domain.RepeatEvery.valueOf(every), java.time.LocalDate.parse(start), java.time.LocalDate.parse(next), paused, accountId
)

fun app.moneymanager.domain.Recurring.toEntity() =
    RecurringEntity(id, type.name, amount.toPlainString(), currency, description, categoryId, every.name, start.toString(), next.toString(), paused, accountId)

fun AccountEntity.toDomain() = app.moneymanager.domain.Account(id, name, type, archived)

fun app.moneymanager.domain.Account.toEntity(order: Int) = AccountEntity(id, name, type, order, archived)
