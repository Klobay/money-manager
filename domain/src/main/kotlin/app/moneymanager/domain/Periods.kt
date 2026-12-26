package app.moneymanager.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

data class DateRange(val start: LocalDate, val end: LocalDate) {
    init {
        require(!start.isAfter(end)) { "Range start must not be after end" }
    }

    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
    operator fun contains(dateTime: LocalDateTime) = contains(dateTime.toLocalDate())
}

enum class PeriodKind { DAY, WEEK, MONTH, YEAR, ALL }

object Periods {
    fun of(kind: PeriodKind, anchor: LocalDate): DateRange? = when (kind) {
        PeriodKind.DAY -> DateRange(anchor, anchor)
        PeriodKind.WEEK -> {
            val s = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            DateRange(s, s.plusDays(6))
        }
        PeriodKind.MONTH -> DateRange(anchor.withDayOfMonth(1), anchor.with(TemporalAdjusters.lastDayOfMonth()))
        PeriodKind.YEAR -> DateRange(anchor.withDayOfYear(1), anchor.with(TemporalAdjusters.lastDayOfYear()))
        PeriodKind.ALL -> null
    }

    fun shift(kind: PeriodKind, anchor: LocalDate, steps: Long): LocalDate = when (kind) {
        PeriodKind.DAY -> anchor.plusDays(steps)
        PeriodKind.WEEK -> anchor.plusWeeks(steps)
        PeriodKind.MONTH -> anchor.plusMonths(steps)
        PeriodKind.YEAR -> anchor.plusYears(steps)
        PeriodKind.ALL -> anchor
    }
}
