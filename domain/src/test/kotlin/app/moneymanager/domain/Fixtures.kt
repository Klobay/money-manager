package app.moneymanager.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertTrue

fun d(v: String) = BigDecimal(v)

fun assertMoney(expected: String, actual: BigDecimal?) {
    assertTrue("expected $expected but was $actual", actual != null && actual.compareTo(BigDecimal(expected)) == 0)
}

fun at(date: String, time: String = "10:00") = LocalDateTime.parse("${date}T$time")

private var counter = 0
fun nid() = "id-${counter++}"

fun tx(
    type: TxType,
    amount: String,
    date: String = "2026-10-05",
    currency: String = "DZD",
    alloc: String? = null,
    debt: String? = null,
    goal: String? = null,
    category: String? = null,
    person: String? = null,
    desc: String = "",
    id: String = nid()
) = Transaction(id, type, d(amount), currency, at(date), desc, categoryId = category, personId = person, allocationId = alloc, debtId = debt, goalId = goal)

fun brotherAllocation(kind: AllocationKind = AllocationKind.ENTRUSTED, currency: String = "DZD") =
    Allocation("alloc-1", "Olive, Water & Soda", d("6000"), currency, at("2026-10-01"), "brother", kind)

val today: LocalDate = LocalDate.parse("2026-10-20")
