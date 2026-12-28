package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class RepeatEvery { DAILY, WEEKLY, MONTHLY, YEARLY }

data class Recurring(
    val id: String,
    val type: TxType,
    val amount: BigDecimal,
    val currency: String,
    val description: String,
    val categoryId: String?,
    val every: RepeatEvery,
    val start: LocalDate,
    val next: LocalDate,
    val paused: Boolean = false,
    val accountId: String? = null
) {
    init {
        require(amount.signum() > 0) { "Repeating amount must be positive" }
        require(type == TxType.INCOME || type == TxType.EXPENSE) { "Only income and expenses can repeat" }
    }
}

object RecurringEngine {
    private const val MAX_CATCH_UP = 400

    private fun occurrence(start: LocalDate, every: RepeatEvery, n: Long): LocalDate = when (every) {
        RepeatEvery.DAILY -> start.plusDays(n)
        RepeatEvery.WEEKLY -> start.plusWeeks(n)
        RepeatEvery.MONTHLY -> start.plusMonths(n)
        RepeatEvery.YEARLY -> start.plusYears(n)
    }

    fun firstOnOrAfter(start: LocalDate, every: RepeatEvery, date: LocalDate): LocalDate {
        if (!start.isBefore(date)) return start
        val unit = when (every) {
            RepeatEvery.DAILY -> ChronoUnit.DAYS
            RepeatEvery.WEEKLY -> ChronoUnit.WEEKS
            RepeatEvery.MONTHLY -> ChronoUnit.MONTHS
            RepeatEvery.YEARLY -> ChronoUnit.YEARS
        }
        var n = maxOf(0L, unit.between(start, date) - 1)
        while (occurrence(start, every, n).isBefore(date)) n++
        return occurrence(start, every, n)
    }

    fun due(rule: Recurring, today: LocalDate): List<LocalDate> {
        if (rule.paused) return emptyList()
        val out = ArrayList<LocalDate>()
        var date = rule.next
        while (!date.isAfter(today) && out.size < MAX_CATCH_UP) {
            out += date
            date = firstOnOrAfter(rule.start, rule.every, date.plusDays(1))
        }
        return out
    }

    fun advance(rule: Recurring, posted: List<LocalDate>): Recurring =
        if (posted.isEmpty()) rule else rule.copy(next = firstOnOrAfter(rule.start, rule.every, posted.last().plusDays(1)))

    fun entry(rule: Recurring, date: LocalDate) = Transaction(
        "repeat-${rule.id}-$date", rule.type, rule.amount, rule.currency, date.atStartOfDay(), rule.description, rule.categoryId, accountId = rule.accountId
    )
}
