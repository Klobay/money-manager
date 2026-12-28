package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTests {
    private val at = LocalDateTime.of(2026, 12, 20, 10, 0)
    private val accounts = DefaultCatalog.accounts
    private var n = 0

    private fun tx(type: TxType, amount: Int, account: String? = null, to: String? = null, currency: String = "DZD", allocation: String? = null) =
        Transaction("t${n++}", type, BigDecimal(amount), currency, at, accountId = account, toAccountId = to, allocationId = allocation)

    private fun balances(txs: List<Transaction>, allocations: List<Allocation> = emptyList()) = Accounts.balances(accounts, allocations, txs)

    private fun CurrencyTotals?.dzd() = (this?.get("DZD") ?: BigDecimal.ZERO).toInt()

    @Test fun entriesWithoutAnAccountAreCash() {
        val b = balances(listOf(tx(TxType.INCOME, 1000), tx(TxType.EXPENSE, 300)))
        assertEquals(700, b["acc-cash"].dzd())
        assertEquals(0, b["acc-ccp"].dzd())
    }

    @Test fun movingMoneyChangesAccountsButNotTheBalance() {
        val txs = listOf(tx(TxType.INCOME, 5000), tx(TxType.TRANSFER, 2000, "acc-cash", "acc-baridimob"))
        val b = balances(txs)
        assertEquals(3000, b["acc-cash"].dzd())
        assertEquals(2000, b["acc-baridimob"].dzd())
        val s = Ledger.summary(emptyList(), txs, emptyList(), null, at.toLocalDate())
        assertEquals(5000, s.availableBalance.dzd())
        assertEquals(5000, s.income.dzd())
        assertEquals(0, s.personalExpenses.dzd())
    }

    @Test fun accountsAlwaysAddUpToTheBalance() {
        val held = Allocation("a1", "Shopping", BigDecimal(6000), "DZD", at)
        val own = Allocation("a2", "Bonus", BigDecimal(900), "DZD", at, kind = AllocationKind.PERSONAL_INCOME, accountId = "acc-ccp")
        val txs = listOf(
            tx(TxType.INCOME, 68000, "acc-ccp"), tx(TxType.EXPENSE, 1250, "acc-baridimob"), tx(TxType.EXPENSE, 90), tx(TxType.REFUND, 40, "acc-gone"),
            tx(TxType.TRANSFER, 20000, "acc-ccp", "acc-cash"), tx(TxType.GOAL_CONTRIBUTION, 5000, "acc-ccp"), tx(TxType.GOAL_WITHDRAWAL, 100),
            tx(TxType.EXPENSE, 950, "acc-cash", allocation = "a1"), tx(TxType.EXPENSE, 200, allocation = "a2"), tx(TxType.INCOME, 70, "acc-cash", currency = "EUR")
        )
        val all = balances(txs, listOf(held, own)).values
        val total = Ledger.summary(listOf(held, own), txs, emptyList(), null, at.toLocalDate()).availableBalance
        for (currency in listOf("DZD", "EUR")) {
            val sum = all.fold(BigDecimal.ZERO) { a, m -> a + (m[currency] ?: BigDecimal.ZERO) }
            assertEquals(currency, 0, sum.compareTo(total.getValue(currency)))
        }
    }

    @Test fun oldAccountListGetsTheNewOnesAndHidesUnusedOnes() {
        val old = listOf("acc-cash", "acc-bank", "acc-transfer", "acc-card", "acc-baridimob", "acc-other").map { Account(it, it, "X") }
        val tidy = Accounts.upgrade(old, setOf("acc-card"))
        assertEquals(listOf("acc-cash", "acc-baridimob", "acc-ccp", "acc-card"), tidy.filter { !it.archived }.map { it.id })
        assertEquals(7, tidy.size)
        assertEquals(tidy, Accounts.upgrade(tidy, emptySet()))
    }

    @Test fun anAccountListWithoutCashGetsCash() {
        assertTrue(Accounts.upgrade(emptyList(), emptySet()).any { it.id == Accounts.DEFAULT && !it.archived })
    }

    @Test fun historyShowsBothSidesOfAMove() {
        val move = tx(TxType.TRANSFER, 100, "acc-cash", "acc-ccp")
        val held = tx(TxType.EXPENSE, 5, "acc-cash", allocation = "a1")
        val lent = tx(TxType.MONEY_LENT, 5, "acc-cash")
        val ids = accounts.map { it.id }.toSet()
        assertTrue(Accounts.touches(move, "acc-cash", ids) && Accounts.touches(move, "acc-ccp", ids))
        assertFalse(Accounts.touches(move, "acc-baridimob", ids))
        assertFalse(Accounts.touches(held, "acc-cash", ids))
        assertFalse(Accounts.touches(lent, "acc-cash", ids))
        assertTrue(Accounts.touches(tx(TxType.EXPENSE, 5), "acc-cash", ids))
    }

    @Test fun repeatingEntriesKeepTheirAccount() {
        val day = LocalDate.of(2027, 1, 1)
        val rule = Recurring("r", TxType.INCOME, BigDecimal(68000), "DZD", "Salary", null, RepeatEvery.MONTHLY, day, day, accountId = "acc-ccp")
        assertEquals("acc-ccp", RecurringEngine.entry(rule, day).accountId)
    }

    @Test fun backupKeepsAccountsFacesAndPhotos() {
        val day = LocalDate.of(2027, 1, 1)
        val data = BackupData(
            emptyList(), listOf(tx(TxType.TRANSFER, 100, "acc-cash", "acc-ccp")), emptyList(), emptyList(), mapOf("p" to "Mama"), emptyMap(), mapOf("acc-cash" to "Cash"), emptyMap(),
            personRecords = listOf(Person("p", "Mama", avatar = "photo:x1", photo = "AAEC")), accountRecords = listOf(Account("acc-cash", "Cash", "CASH"), Account("acc-old", "Old", "BANK", true)),
            recurring = listOf(Recurring("r", TxType.EXPENSE, BigDecimal(5), "DZD", "Gym", null, RepeatEvery.WEEKLY, day, day, accountId = "acc-ccp"))
        )
        val back = (Backup.import(Backup.export(data, at)) as BackupResult.Ok).data
        assertEquals(data.personRecords, back.personRecords)
        assertEquals(data.accountRecords, back.accountRecords)
        assertEquals(data.recurring, back.recurring)
        assertEquals(data.transactions, back.transactions)
    }
}
