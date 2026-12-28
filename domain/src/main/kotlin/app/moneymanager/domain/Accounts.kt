package app.moneymanager.domain

import java.math.BigDecimal

object Accounts {
    const val DEFAULT = "acc-cash"

    private val spending = setOf(TxType.EXPENSE, TxType.GOAL_CONTRIBUTION)
    private val earning = setOf(TxType.INCOME, TxType.REFUND, TxType.GOAL_WITHDRAWAL)

    fun resolve(id: String?, known: Set<String>): String = if (id != null && id in known) id else DEFAULT

    fun balances(
        accounts: List<Account>,
        allocations: List<Allocation>,
        txs: List<Transaction>,
        summaries: Map<String, AllocationSummary> = AllocationEngine.summarizeAll(allocations, txs)
    ): Map<String, CurrencyTotals> {
        val known = accounts.mapTo(HashSet()) { it.id }
        val out = LinkedHashMap<String, LinkedHashMap<String, BigDecimal>>()
        accounts.forEach { out[it.id] = LinkedHashMap() }
        fun add(id: String?, currency: String, value: BigDecimal) = out.getOrPut(resolve(id, known)) { LinkedHashMap() }.addTo(currency, value)
        for (a in allocations) if (a.kind.personalMoney) add(a.accountId, a.currency, summaries.getValue(a.id).remaining)
        for (t in txs) {
            if (t.allocationId != null) continue
            when (t.type) {
                in earning -> add(t.accountId, t.currency, t.amount)
                in spending -> add(t.accountId, t.currency, t.amount.negate())
                TxType.TRANSFER -> {
                    add(t.accountId, t.currency, t.amount.negate())
                    add(t.toAccountId, t.currency, t.amount)
                }
                else -> Unit
            }
        }
        return out
    }

    fun touches(t: Transaction, id: String, known: Set<String>): Boolean {
        if (t.allocationId != null) return false
        return when (t.type) {
            in earning, in spending -> resolve(t.accountId, known) == id
            TxType.TRANSFER -> resolve(t.accountId, known) == id || resolve(t.toAccountId, known) == id
            else -> false
        }
    }

    fun upgrade(accounts: List<Account>, used: Set<String>): List<Account> {
        if (accounts.any { it.id == "acc-ccp" }) return accounts
        val byId = accounts.associateBy { it.id }
        val fresh = DefaultCatalog.accounts.map { byId[it.id]?.copy(archived = false) ?: it }
        val rest = accounts.filter { a -> fresh.none { it.id == a.id } }.map { it.copy(archived = it.archived || it.id !in used) }
        return fresh + rest
    }
}
