package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class RecurringTests {
    private fun day(text: String) = LocalDate.parse(text)

    private fun rule(every: RepeatEvery, start: String, next: String = start, paused: Boolean = false) =
        Recurring("r1", TxType.EXPENSE, BigDecimal("2200"), "DZD", "Internet", "cat-internet", every, day(start), day(next), paused)

    @Test
    fun monthlyKeepsTheLastDayOfTheMonth() {
        val due = RecurringEngine.due(rule(RepeatEvery.MONTHLY, "2026-01-31"), day("2026-05-31"))
        assertEquals(listOf("2026-01-31", "2026-02-28", "2026-03-31", "2026-04-30", "2026-05-31").map(::day), due)
    }

    @Test
    fun leapDayYearlyReturnsToTheTwentyNinth() {
        val due = RecurringEngine.due(rule(RepeatEvery.YEARLY, "2024-02-29"), day("2028-03-01"))
        assertEquals(listOf("2024-02-29", "2025-02-28", "2026-02-28", "2027-02-28", "2028-02-29").map(::day), due)
    }

    @Test
    fun advancingNeverRepeatsADate() {
        var r = rule(RepeatEvery.WEEKLY, "2026-12-01")
        val first = RecurringEngine.due(r, day("2026-12-15"))
        r = RecurringEngine.advance(r, first)
        assertEquals(3, first.size)
        assertEquals(day("2026-12-22"), r.next)
        assertTrue(RecurringEngine.due(r, day("2026-12-21")).isEmpty())
    }

    @Test
    fun pausedRulesPostNothing() = assertTrue(RecurringEngine.due(rule(RepeatEvery.DAILY, "2026-12-01", paused = true), day("2026-12-27")).isEmpty())

    @Test
    fun oldStartDatesContinueFromTheAskedDay() {
        assertEquals(day("2026-12-31"), RecurringEngine.firstOnOrAfter(day("2020-08-31"), RepeatEvery.MONTHLY, day("2026-12-01")))
        assertEquals(day("2027-01-05"), RecurringEngine.firstOnOrAfter(day("2027-01-05"), RepeatEvery.DAILY, day("2026-12-01")))
    }

    @Test
    fun entriesHaveStableIds() {
        val r = rule(RepeatEvery.MONTHLY, "2026-12-01")
        assertEquals(RecurringEngine.entry(r, day("2026-12-01")).id, RecurringEngine.entry(r.copy(amount = BigDecimal.ONE), day("2026-12-01")).id)
    }

    @Test
    fun backupKeepsRepeatingEntries() {
        val r = rule(RepeatEvery.MONTHLY, "2026-01-31", "2027-01-31", paused = true)
        val data = BackupData(emptyList(), emptyList(), emptyList(), emptyList(), emptyMap(), emptyMap(), emptyMap(), emptyMap(), recurring = listOf(r))
        val back = Backup.import(Backup.export(data, LocalDateTime.of(2026, 12, 27, 2, 0))) as BackupResult.Ok
        assertEquals(listOf(r), back.data.recurring)
    }

    @Test
    fun debtRemindersFollowTheDueDate() {
        val debt = Debt("d1", null, DebtDirection.I_OWE, BigDecimal("1000"), "DZD", day("2026-12-01"), day("2026-12-28"))
        fun stages(today: String, txs: List<Transaction> = emptyList()) = ReminderEngine.debts(listOf(debt), txs, day(today))
        assertTrue(stages("2026-12-26").isEmpty())
        assertEquals(DueStage.TOMORROW, stages("2026-12-27").single().stage)
        assertEquals(DueStage.TODAY, stages("2026-12-28").single().stage)
        assertEquals(stages("2026-12-29").single().key, stages("2027-01-04").single().key)
        assertTrue(stages("2027-01-04").single().key != stages("2027-01-05").single().key)
        val paid = Transaction("t", TxType.DEBT_REPAYMENT, BigDecimal("1000"), "DZD", LocalDateTime.of(2026, 12, 20, 1, 0), debtId = "d1")
        assertTrue(stages("2026-12-28", listOf(paid)).isEmpty())
    }

    @Test
    fun budgetAlertsAtNinetyAndOverLimit() {
        val b = Budget("b", "Food", null, BigDecimal("1000"), "DZD", BudgetPeriod.MONTHLY)
        fun alert(spent: String) = ReminderEngine.budgets(
            listOf(b), emptyList(), listOf(Transaction("t", TxType.EXPENSE, BigDecimal(spent), "DZD", LocalDateTime.of(2026, 12, 5, 1, 0))), day("2026-12-27")
        ).singleOrNull()?.over
        assertEquals(null, alert("899"))
        assertEquals(false, alert("900"))
        assertEquals(false, alert("1000"))
        assertEquals(true, alert("1001"))
    }
}
