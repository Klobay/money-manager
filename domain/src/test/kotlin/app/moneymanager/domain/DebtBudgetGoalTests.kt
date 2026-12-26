package app.moneymanager.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtBudgetGoalTests {
    private val owe = Debt("d1", "friend", DebtDirection.I_OWE, d("10000"), "DZD", LocalDate.parse("2026-10-01"), LocalDate.parse("2026-11-01"))

    @Test fun debtOfTenThousandMinusThreeThousandLeavesSeven() {
        val txs = listOf(tx(TxType.DEBT_REPAYMENT, "3000", debt = "d1"))
        val s = DebtEngine.summarize(owe, txs, today)
        assertMoney("10000", s.original); assertMoney("3000", s.repaid); assertMoney("7000", s.outstanding)
        assertEquals(DebtStatus.PARTIALLY_PAID, s.status)
        val l = Ledger.summary(emptyList(), txs, listOf(owe), null, today)
        assertMoney("7000", l.iOwe["DZD"])
        assertTrue(l.personalExpenses.isEmpty())
    }

    @Test fun partialRepaymentReceivedReducesMoneyOwedToUser() {
        val lent = owe.copy(id = "d2", direction = DebtDirection.OWED_TO_ME)
        val txs = listOf(tx(TxType.LOAN_REPAYMENT_RECEIVED, "4000", debt = "d2"))
        val l = Ledger.summary(emptyList(), txs, listOf(lent), null, today)
        assertMoney("6000", l.owedToMe["DZD"])
        assertTrue(l.income.isEmpty())
    }

    @Test fun statusTransitionsIncludingOverdueAndPaid() {
        assertEquals(DebtStatus.ACTIVE, DebtEngine.summarize(owe, emptyList(), today).status)
        assertEquals(DebtStatus.OVERDUE, DebtEngine.summarize(owe, emptyList(), LocalDate.parse("2026-11-02")).status)
        assertEquals(DebtStatus.PAID, DebtEngine.summarize(owe, listOf(tx(TxType.DEBT_REPAYMENT, "10000", debt = "d1")), today).status)
        assertTrue(DebtEngine.wouldOverpay(DebtEngine.summarize(owe, emptyList(), today), d("10001")))
    }

    @Test fun personDebtOnlyUsesDebtTransactions() {
        val a = brotherAllocation()
        val txs = listOf(tx(TxType.EXPENSE, "1500", alloc = a.id), tx(TxType.DEBT_REPAYMENT, "1000", debt = "d1"))
        val p = PersonEngine.summarize("friend", listOf(a), listOf(owe), txs, today)
        assertMoney("9000", p.iOweThem["DZD"])
        val b = PersonEngine.summarize("brother", listOf(a), listOf(owe), txs, today)
        assertMoney("6000", b.entrustedReceived["DZD"]); assertMoney("1500", b.spentFromTheirAllocations["DZD"])
        assertTrue(b.iOweThem.isEmpty())
    }

    @Test fun budgetExcludesEntrustedByDefaultAndCanIncludeIt() {
        val a = brotherAllocation()
        val txs = listOf(
            tx(TxType.EXPENSE, "3000", category = "groc"), tx(TxType.EXPENSE, "1000", category = "groc", alloc = a.id),
            tx(TxType.EXPENSE, "999", category = "fun"), tx(TxType.TRANSFER, "500", category = "groc")
        )
        val b = Budget("b", "Groceries", "groc", d("4000"), "DZD", BudgetPeriod.MONTHLY)
        val p = BudgetEngine.progress(b, LocalDate.parse("2026-10-20"), listOf(a), txs)
        assertMoney("3000", p.spent); assertMoney("1000", p.remaining)
        assertEquals("75.0", p.percent.toPlainString()); assertEquals(75, p.crossedThreshold); assertEquals(12L, p.daysRemaining)
        val p2 = BudgetEngine.progress(b.copy(includeEntrusted = true), LocalDate.parse("2026-10-20"), listOf(a), txs)
        assertMoney("4000", p2.spent); assertEquals(100, p2.crossedThreshold)
    }

    @Test fun goalProgressAndSuggestions() {
        val g = Goal("g", "Phone", d("60000"), "DZD", LocalDate.parse("2027-01-20"))
        val txs = listOf(tx(TxType.GOAL_CONTRIBUTION, "20000", goal = "g"), tx(TxType.GOAL_WITHDRAWAL, "5000", goal = "g"))
        val p = GoalEngine.progress(g, txs, today)
        assertMoney("15000", p.saved); assertMoney("45000", p.remaining); assertEquals("25.0", p.percent.toPlainString())
        assertMoney("15000", p.suggestedMonthly)
        assertTrue(p.suggestedDaily != null)
    }

    @Test fun moneyParsingRejectsNonPositive() {
        assertTrue(Money.parse("-1") == null); assertTrue(Money.parse("0") == null); assertTrue(Money.parse("") == null)
        assertMoney("6000", Money.parse("6,000"))
    }
}
