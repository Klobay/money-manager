package app.moneymanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTests {
    @Test fun entrustedMoneyIsNotPersonalIncomeOrExpense() {
        val a = brotherAllocation()
        val txs = listOf(tx(TxType.EXPENSE, "1500", alloc = a.id), tx(TxType.EXPENSE, "300", category = "coffee"))
        val l = Ledger.summary(listOf(a), txs, emptyList(), null, today)
        assertTrue(l.income.isEmpty())
        assertMoney("300", l.personalExpenses["DZD"])
        assertMoney("1500", l.entrustedSpent["DZD"])
        assertMoney("4500", l.entrustedRemaining["DZD"])
        assertMoney("-300", l.availableBalance["DZD"])
    }

    @Test fun personalIncomeAllocationCountsAsIncomeAndItsSpendingIsPersonal() {
        val salary = Allocation("sal", "Salary", d("80000"), "DZD", at("2026-10-01"), kind = AllocationKind.PERSONAL_INCOME)
        val txs = listOf(tx(TxType.EXPENSE, "10000", alloc = "sal"), tx(TxType.INCOME, "5000"))
        val l = Ledger.summary(listOf(salary), txs, emptyList(), null, today)
        assertMoney("85000", l.income["DZD"]); assertMoney("10000", l.personalExpenses["DZD"])
        assertMoney("75000", l.netCashFlow["DZD"]); assertMoney("75000", l.availableBalance["DZD"])
    }

    @Test fun transfersBetweenAccountsDoNotInflateIncomeOrExpenses() {
        val txs = listOf(tx(TxType.INCOME, "1000"), tx(TxType.TRANSFER, "700"), tx(TxType.EXPENSE, "100"))
        val l = Ledger.summary(emptyList(), txs, emptyList(), null, today)
        assertMoney("1000", l.income["DZD"]); assertMoney("100", l.personalExpenses["DZD"]); assertMoney("900", l.availableBalance["DZD"])
    }

    @Test fun goalContributionsAreEarmarkedNotExpenses() {
        val txs = listOf(tx(TxType.INCOME, "10000"), tx(TxType.GOAL_CONTRIBUTION, "4000", goal = "g"))
        val l = Ledger.summary(emptyList(), txs, emptyList(), null, today)
        assertTrue(l.personalExpenses.isEmpty())
        assertMoney("6000", l.availableBalance["DZD"])
    }

    @Test fun debtsNeverTouchTheAvailableBalance() {
        val txs = listOf(tx(TxType.DEBT_BORROWED, "10000"), tx(TxType.DEBT_REPAYMENT, "3000", debt = "x"))
        val l = Ledger.summary(emptyList(), txs, emptyList(), null, today)
        assertTrue(l.income.isEmpty() && l.personalExpenses.isEmpty())
        assertTrue(l.availableBalance.isEmpty())
    }

    @Test fun lendingAndBorrowingDoNotChangeTheBalanceInYourPocket() {
        val owedToMe = Debt("d9", "friend", DebtDirection.OWED_TO_ME, d("1300"), "DZD", java.time.LocalDate.parse("2026-10-02"))
        val txs = listOf(
            tx(TxType.INCOME, "5000"),
            tx(TxType.MONEY_LENT, "1300", debt = "d9"),
            tx(TxType.LOAN_REPAYMENT_RECEIVED, "300", debt = "d9")
        )
        val l = Ledger.summary(emptyList(), txs, listOf(owedToMe), null, today)
        assertMoney("5000", l.availableBalance["DZD"])
        assertMoney("1000", l.owedToMe["DZD"])
    }

    @Test fun differentCurrenciesAreNeverAddedTogether() {
        val txs = listOf(tx(TxType.INCOME, "1000", currency = "DZD"), tx(TxType.INCOME, "50", currency = "EUR"), tx(TxType.EXPENSE, "20", currency = "EUR"))
        val l = Ledger.summary(emptyList(), txs, emptyList(), null, today)
        assertEquals(setOf("DZD", "EUR"), l.income.keys)
        assertMoney("1000", l.income["DZD"]); assertMoney("50", l.income["EUR"]); assertMoney("30", l.netCashFlow["EUR"])
    }

    @Test fun defaultCurrencyIsNotPartOfTheCalculationSoHistoryIsUntouched() {
        val txs = listOf(tx(TxType.INCOME, "1000", currency = "DZD"))
        val before = Ledger.summary(emptyList(), txs, emptyList(), null, today)
        val after = Ledger.summary(emptyList(), txs, emptyList(), null, today)
        assertEquals(before, after)
        assertEquals("1,000 DZD", Money.format(d("1000"), "DZD"))
        assertEquals("€1,000.50", Money.format(d("1000.5"), "EUR"))
    }

    @Test fun refundReducesPersonalSpending() {
        val l = Ledger.summary(emptyList(), listOf(tx(TxType.EXPENSE, "500"), tx(TxType.REFUND, "200")), emptyList(), null, today)
        assertMoney("300", l.personalExpenses["DZD"])
    }

    @Test fun dateFiltersUseTransactionDateWithInclusiveBoundaries() {
        val txs = listOf(
            tx(TxType.EXPENSE, "1", date = "2026-09-30", id = "a"), tx(TxType.EXPENSE, "2", date = "2026-10-01", id = "b"),
            tx(TxType.EXPENSE, "4", date = "2026-10-31", id = "c"), tx(TxType.EXPENSE, "8", date = "2026-11-01", id = "d")
        )
        fun spent(r: DateRange?) = Ledger.summary(emptyList(), txs, emptyList(), r, today).personalExpenses["DZD"]
        assertMoney("6", spent(Periods.of(PeriodKind.MONTH, java.time.LocalDate.parse("2026-10-15"))))
        assertMoney("2", spent(Periods.of(PeriodKind.DAY, java.time.LocalDate.parse("2026-10-01"))))
        assertMoney("15", spent(null))
        assertMoney("15", spent(Periods.of(PeriodKind.YEAR, java.time.LocalDate.parse("2026-06-01"))))
        assertMoney("6", spent(DateRange(java.time.LocalDate.parse("2026-10-01"), java.time.LocalDate.parse("2026-10-31"))))
    }

    @Test fun weekStartsOnMondayAndEndsOnSunday() {
        val w = Periods.of(PeriodKind.WEEK, java.time.LocalDate.parse("2026-10-20"))!!
        assertEquals("2026-10-19", w.start.toString()); assertEquals("2026-10-25", w.end.toString())
    }
}
