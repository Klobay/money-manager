package app.moneymanager.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime

data class AllocationSummary(
    val allocationId: String,
    val currency: String,
    val original: BigDecimal,
    val additionalFunding: BigDecimal,
    val transferredIn: BigDecimal,
    val spent: BigDecimal,
    val returned: BigDecimal,
    val transferredOut: BigDecimal
) {
    val totalFunded: BigDecimal get() = original + additionalFunding + transferredIn
    val remaining: BigDecimal get() = totalFunded - spent - returned - transferredOut
    val isOverspent: Boolean get() = remaining.signum() < 0
    val spentPercent: BigDecimal
        get() = if (totalFunded.signum() == 0) BigDecimal.ZERO.setScale(1)
        else spent.multiply(BigDecimal(100)).divide(totalFunded, 1, RoundingMode.HALF_UP)
}

sealed interface SpendCheck {
    data object Allowed : SpendCheck
    data class WouldOverspend(val remainingBefore: BigDecimal, val shortfall: BigDecimal) : SpendCheck
}

enum class CloseOutOption { KEEP_HOLDING, RETURN_TO_OWNER, KEEP_AS_MINE, TRANSFER_TO_ALLOCATION }

object AllocationEngine {
    fun summarizeAll(allocations: List<Allocation>, transactions: List<Transaction>): Map<String, AllocationSummary> {
        val byAllocation = HashMap<String, MutableList<Transaction>>()
        for (t in transactions) t.allocationId?.let { byAllocation.getOrPut(it) { ArrayList() }.add(t) }
        return allocations.associate { it.id to summarize(it, byAllocation[it.id].orEmpty()) }
    }

    fun summarize(allocation: Allocation, transactions: List<Transaction>): AllocationSummary {
        var funding = BigDecimal.ZERO
        var tin = BigDecimal.ZERO
        var spent = BigDecimal.ZERO
        var returned = BigDecimal.ZERO
        var tout = BigDecimal.ZERO
        for (t in transactions) {
            if (t.allocationId != allocation.id || t.currency != allocation.currency) continue
            when (t.type) {
                TxType.ALLOCATION_FUNDING -> funding += t.amount
                TxType.ALLOCATION_TRANSFER_IN -> tin += t.amount
                TxType.EXPENSE -> spent += t.amount
                TxType.REFUND -> spent -= t.amount
                TxType.ALLOCATION_RETURN -> returned += t.amount
                TxType.ALLOCATION_TRANSFER_OUT -> tout += t.amount
                else -> Unit
            }
        }
        return AllocationSummary(allocation.id, allocation.currency, allocation.originalAmount, funding, tin, spent, returned, tout)
    }

    fun checkSpend(summary: AllocationSummary, amount: BigDecimal): SpendCheck {
        val after = summary.remaining - amount
        return if (after.signum() >= 0) SpendCheck.Allowed
        else SpendCheck.WouldOverspend(summary.remaining, after.negate())
    }

    fun planCloseOut(
        allocation: Allocation,
        summary: AllocationSummary,
        option: CloseOutOption,
        now: LocalDateTime,
        targetAllocationId: String? = null,
        newId: () -> String
    ): List<Transaction> {
        val left = summary.remaining
        if (left.signum() <= 0) return emptyList()
        return when (option) {
            CloseOutOption.KEEP_HOLDING -> emptyList()
            CloseOutOption.KEEP_AS_MINE -> {
                val group = newId()
                val handedOver = Transaction(
                    newId(), TxType.ALLOCATION_RETURN, left, allocation.currency, now,
                    "Kept by me", personId = allocation.personId, allocationId = allocation.id, groupId = group
                )
                if (allocation.kind.personalMoney) emptyList()
                else listOf(
                    handedOver,
                    Transaction(
                        newId(), TxType.INCOME, left, allocation.currency, now, allocation.title,
                        categoryId = DefaultCatalog.DEFAULT_INCOME_CATEGORY, personId = allocation.personId, groupId = group
                    )
                )
            }
            CloseOutOption.RETURN_TO_OWNER -> listOf(
                Transaction(
                    newId(), TxType.ALLOCATION_RETURN, left, allocation.currency, now,
                    "Returned unused money", personId = allocation.personId, allocationId = allocation.id
                )
            )
            CloseOutOption.TRANSFER_TO_ALLOCATION -> {
                requireNotNull(targetAllocationId) { "Target allocation required" }
                require(targetAllocationId != allocation.id) { "Cannot transfer to the same allocation" }
                val group = newId()
                listOf(
                    Transaction(newId(), TxType.ALLOCATION_TRANSFER_OUT, left, allocation.currency, now,
                        "Transferred to another allocation", allocationId = allocation.id, groupId = group),
                    Transaction(newId(), TxType.ALLOCATION_TRANSFER_IN, left, allocation.currency, now,
                        "Transferred from ${allocation.title}", allocationId = targetAllocationId, groupId = group)
                )
            }
        }
    }
}
