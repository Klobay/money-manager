package app.moneymanager.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegressionTests {
    @Test fun commaIsReadAsDecimalUnlessItGroupsThousands() {
        assertMoney("12.50", Money.parse("12,50"))
        assertMoney("0.50", Money.parse("0,5"))
        assertMoney("0.13", Money.parse("0,125"))
        assertMoney("6000", Money.parse("6,000"))
        assertMoney("1250000", Money.parse("1,250,000"))
        assertMoney("1250.75", Money.parse("1.250,75"))
        assertMoney("1250.75", Money.parse("1,250.75"))
        assertMoney("1250", Money.parse("1\u00A0250"))
        assertMoney("125.5", Money.parse("\u0661\u0662\u0665\u066B\u0665"))
    }

    @Test fun amountsThatAreNotPlainNumbersAreRejected() {
        listOf("1e5", "abc", "-5", "+5", ".", ",", "0,001").forEach { assertTrue(it, Money.parse(it) == null) }
    }

    @Test fun completedMoneyStillInYourPocketStaysCountedAsHeld() {
        val done = brotherAllocation().copy(status = AllocationStatus.COMPLETED)
        val txs = listOf(tx(TxType.EXPENSE, "1500", alloc = done.id))
        assertMoney("4500", Ledger.summary(listOf(done), txs, emptyList(), null, today).entrustedRemaining["DZD"])
        assertMoney("4500", PersonEngine.summarize("brother", listOf(done), emptyList(), txs, today).remainingInTheirAllocations["DZD"])
    }

    @Test fun keepingTheRestMovesItFromHeldToYourOwnBalance() {
        val a = brotherAllocation()
        val spent = listOf(tx(TxType.EXPENSE, "1500", alloc = a.id))
        val plan = AllocationEngine.planCloseOut(a, AllocationEngine.summarize(a, spent), CloseOutOption.KEEP_AS_MINE, at("2026-10-10"), newId = ::nid)
        val l = Ledger.summary(listOf(a.copy(status = AllocationStatus.COMPLETED)), spent + plan, emptyList(), null, today)
        assertTrue(l.entrustedRemaining.isEmpty())
        assertMoney("4500", l.availableBalance["DZD"])
        assertMoney("4500", l.income["DZD"])
        assertEquals(1, plan.map { it.groupId }.toSet().size)
    }

    @Test fun onePassSummariesMatchTheSlowOnes() {
        val allocs = (1..5).map { brotherAllocation().copy(id = "a$it") }
        val txs = (1..60).map { tx(if (it % 7 == 0) TxType.REFUND else TxType.EXPENSE, "$it", alloc = "a${it % 6}") }
        val fast = AllocationEngine.summarizeAll(allocs, txs)
        allocs.forEach { assertEquals(AllocationEngine.summarize(it, txs), fast[it.id]) }
    }

    @Test fun spendingPerRangeMatchesTheLedger() {
        val a = brotherAllocation()
        val txs = listOf(
            tx(TxType.EXPENSE, "500", date = "2026-10-05"), tx(TxType.REFUND, "50", date = "2026-10-06"),
            tx(TxType.EXPENSE, "70", date = "2026-09-30"), tx(TxType.EXPENSE, "999", alloc = a.id), tx(TxType.EXPENSE, "9", currency = "EUR")
        )
        val ranges = listOf("2026-09-01" to "2026-09-30", "2026-10-01" to "2026-10-31").map { DateRange(LocalDate.parse(it.first), LocalDate.parse(it.second)) }
        val fast = Insights.spending(listOf(a), txs, ranges, "DZD")
        ranges.forEachIndexed { i, r -> assertMoney(Ledger.summary(listOf(a), txs, emptyList(), r, today).personalExpenses.getValue("DZD").toPlainString(), fast[i]) }
    }
}
