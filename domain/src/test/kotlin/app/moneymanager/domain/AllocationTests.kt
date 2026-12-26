package app.moneymanager.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllocationTests {
    private val a = brotherAllocation()

    @Test fun receivingSixThousandAndSpendingLeavesEightHundred() {
        var txs = emptyList<Transaction>()
        var s = AllocationEngine.summarize(a, txs)
        assertMoney("6000", s.original); assertMoney("0", s.spent); assertMoney("6000", s.remaining)

        txs = txs + tx(TxType.EXPENSE, "1500", alloc = a.id, desc = "Water")
        s = AllocationEngine.summarize(a, txs)
        assertMoney("1500", s.spent); assertMoney("4500", s.remaining)

        txs = txs + tx(TxType.EXPENSE, "2500", alloc = a.id, desc = "Soda")
        s = AllocationEngine.summarize(a, txs)
        assertMoney("4000", s.spent); assertMoney("2000", s.remaining)
        assertEquals("66.7", s.spentPercent.toPlainString())

        txs = txs + tx(TxType.EXPENSE, "1200", alloc = a.id, desc = "Olive")
        s = AllocationEngine.summarize(a, txs)
        assertMoney("6000", s.original); assertMoney("5200", s.spent); assertMoney("800", s.remaining)
    }

    @Test fun secondFundingUpdatesBalanceAndKeepsOriginal() {
        val txs = listOf(tx(TxType.EXPENSE, "5200", alloc = a.id), tx(TxType.ALLOCATION_FUNDING, "1000", alloc = a.id))
        val s = AllocationEngine.summarize(a, txs)
        assertMoney("6000", s.original); assertMoney("1000", s.additionalFunding); assertMoney("1800", s.remaining)
    }

    @Test fun overspendIsNeverSilent() {
        val s = AllocationEngine.summarize(a, listOf(tx(TxType.EXPENSE, "5200", alloc = a.id)))
        assertTrue(AllocationEngine.checkSpend(s, d("800")) is SpendCheck.Allowed)
        val check = AllocationEngine.checkSpend(s, d("1000"))
        assertTrue(check is SpendCheck.WouldOverspend)
        assertMoney("200", (check as SpendCheck.WouldOverspend).shortfall)
        assertMoney("800", check.remainingBefore)
    }

    @Test fun refundReducesAllocationSpend() {
        val s = AllocationEngine.summarize(a, listOf(tx(TxType.EXPENSE, "1500", alloc = a.id), tx(TxType.REFUND, "500", alloc = a.id)))
        assertMoney("1000", s.spent); assertMoney("5000", s.remaining)
    }

    @Test fun returningUnusedMoneyIsNotPersonalSpending() {
        val txs = listOf(tx(TxType.EXPENSE, "4000", alloc = a.id))
        val s0 = AllocationEngine.summarize(a, txs)
        val plan = AllocationEngine.planCloseOut(a, s0, CloseOutOption.RETURN_TO_OWNER, at("2026-10-10"), newId = ::nid)
        assertEquals(1, plan.size)
        assertEquals(TxType.ALLOCATION_RETURN, plan[0].type)
        assertMoney("2000", plan[0].amount)
        val all = txs + plan
        assertMoney("0", AllocationEngine.summarize(a, all).remaining)
        assertMoney("2000", AllocationEngine.summarize(a, all).returned)
        val l = Ledger.summary(listOf(a), all, emptyList(), null, today)
        assertTrue(l.personalExpenses.isEmpty())
        assertTrue(l.income.isEmpty())
    }

    @Test fun transferBetweenAllocationsMovesBalanceWithoutIncomeOrExpense() {
        val b = Allocation("alloc-2", "Other", d("100"), "DZD", at("2026-10-02"), kind = AllocationKind.ENTRUSTED)
        val s0 = AllocationEngine.summarize(a, emptyList())
        val plan = AllocationEngine.planCloseOut(a, s0, CloseOutOption.TRANSFER_TO_ALLOCATION, at("2026-10-10"), b.id, ::nid)
        assertEquals(2, plan.size)
        assertEquals(plan[0].groupId, plan[1].groupId)
        assertMoney("0", AllocationEngine.summarize(a, plan).remaining)
        assertMoney("6100", AllocationEngine.summarize(b, plan).remaining)
        val l = Ledger.summary(listOf(a, b), plan, emptyList(), null, today)
        assertTrue(l.personalExpenses.isEmpty() && l.income.isEmpty())
    }

    @Test fun keepRemainingCreatesNoTransactions() {
        val s = AllocationEngine.summarize(a, listOf(tx(TxType.EXPENSE, "4000", alloc = a.id)))
        assertTrue(AllocationEngine.planCloseOut(a, s, CloseOutOption.KEEP_REMAINING, at("2026-10-10"), newId = ::nid).isEmpty())
    }

    @Test fun editAndDeleteExpenseUpdateTotals() {
        val water = tx(TxType.EXPENSE, "1500", alloc = a.id, id = "water")
        val soda = tx(TxType.EXPENSE, "2500", alloc = a.id, id = "soda")
        val edited = water.copy(amount = d("1800"))
        assertMoney("1700", AllocationEngine.summarize(a, listOf(edited, soda)).remaining)
        assertMoney("3500", AllocationEngine.summarize(a, listOf(soda)).remaining)
    }

    @Test fun nonPositiveAmountsAreRejected() {
        var failed = false
        try { tx(TxType.EXPENSE, "-5") } catch (e: IllegalArgumentException) { failed = true }
        assertTrue(failed)
    }

    @Test fun otherCurrencyTransactionsDoNotTouchAllocationBalance() {
        val s = AllocationEngine.summarize(a, listOf(tx(TxType.EXPENSE, "50", currency = "EUR", alloc = a.id)))
        assertMoney("6000", s.remaining)
        assertFalse(s.isOverspent)
    }
}
