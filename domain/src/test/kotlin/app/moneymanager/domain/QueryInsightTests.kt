package app.moneymanager.domain

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryInsightTests {
    private val a = brotherAllocation()
    private val lookup = Lookup(mapOf("p1" to "Brother"), mapOf("bev" to "Beverages", "groc" to "Groceries"), mapOf("cash" to "Cash"))
    private val txs = listOf(
        tx(TxType.EXPENSE, "1500", date = "2026-10-03", alloc = a.id, desc = "Water", category = "bev", person = "p1", id = "t1"),
        tx(TxType.EXPENSE, "2500", date = "2026-10-04", alloc = a.id, desc = "Soda", category = "bev", id = "t2"),
        tx(TxType.EXPENSE, "300", date = "2026-10-04", desc = "Bread", category = "groc", id = "t3"),
        tx(TxType.INCOME, "5000", date = "2026-10-04", desc = "Freelance", id = "t4"),
        tx(TxType.EXPENSE, "40", date = "2026-10-04", currency = "EUR", desc = "Book", id = "t5"),
        tx(TxType.EXPENSE, "200", date = "2026-09-10", desc = "Bread", category = "groc", id = "t6")
    )

    @Test fun filtersCombine() {
        fun ids(f: TxFilter) = TxQuery.apply(txs, f, lookup).map { it.id }.toSet()
        assertEquals(setOf("t2", "t3", "t4", "t5"), ids(TxFilter(range = DateRange(LocalDate.parse("2026-10-04"), LocalDate.parse("2026-10-04")))))
        assertEquals(setOf("t1", "t2"), ids(TxFilter(allocationId = a.id)))
        assertEquals(setOf("t4"), ids(TxFilter(types = setOf(TxType.INCOME))))
        assertEquals(setOf("t1", "t2", "t3"), ids(TxFilter(currency = "DZD", types = setOf(TxType.EXPENSE), range = DateRange(LocalDate.parse("2026-10-01"), LocalDate.parse("2026-10-31")))))
        assertEquals(setOf("t1"), ids(TxFilter(personIds = setOf("p1"))))
        assertEquals(setOf("t2"), ids(TxFilter(minAmount = d("2000"), maxAmount = d("3000"))))
        assertEquals(setOf("t1", "t2"), ids(TxFilter(categoryIds = setOf("bev"))))
    }

    @Test fun searchCoversDescriptionPersonCategoryAndIsCaseInsensitive() {
        fun ids(q: String) = TxQuery.apply(txs, TxFilter(search = q), lookup).map { it.id }.toSet()
        assertEquals(setOf("t1"), ids("WATER"))
        assertEquals(setOf("t1"), ids("brother"))
        assertEquals(setOf("t1", "t2"), ids("beverages"))
        assertEquals(setOf("t3", "t6"), ids("bread"))
        assertEquals(setOf("t1"), ids("water beverages"))
        assertTrue(ids("zzz").isEmpty())
    }

    @Test fun resultsAreNewestFirst() {
        val r = TxQuery.apply(txs, TxFilter(), lookup)
        assertEquals("t6", r.last().id)
        assertTrue(r.first().date >= r.last().date)
    }

    @Test fun dailyGroupsHaveSeparateTotalsAndIncludeAllocationsReceived() {
        val groups = TxQuery.groupByDay(txs, listOf(a), today)
        val oct4 = groups.first { it.date.toString() == "2026-10-04" }
        assertMoney("5000", oct4.income["DZD"]); assertMoney("300", oct4.personalExpenses["DZD"])
        assertMoney("4700", oct4.net["DZD"]); assertMoney("2500", oct4.entrustedSpent["DZD"]); assertMoney("40", oct4.personalExpenses["EUR"])
        val oct1 = groups.first { it.date.toString() == "2026-10-01" }
        assertEquals(1, oct1.allocationsReceived.size)
        assertEquals(groups.map { it.date }.sortedDescending(), groups.map { it.date })
    }

    @Test fun categoryBreakdownExcludesEntrustedAndKeepsCurrenciesApart() {
        val oct = Periods.of(PeriodKind.MONTH, LocalDate.parse("2026-10-15"))
        val b = Insights.categoryBreakdown(listOf(a), txs, oct)
        assertTrue(b.none { it.categoryId == "bev" })
        val groc = b.first { it.categoryId == "groc" && it.currency == "DZD" }
        assertMoney("300", groc.total); assertEquals("100.0", groc.percent.toPlainString())
        assertTrue(b.any { it.currency == "EUR" })
        assertEquals("groc", Insights.topCategory(b, "DZD")?.categoryId)
        assertTrue(Insights.topCategory(b, "USD") == null)
    }

    @Test fun monthOverMonthHasNoPercentWithoutPreviousData() {
        val m = Insights.monthOverMonth(listOf(a), txs, LocalDate.parse("2026-10-15"), today)
        assertMoney("300", m.getValue("DZD").current); assertMoney("200", m.getValue("DZD").previous)
        assertEquals("50.0", m.getValue("DZD").changePercent!!.toPlainString())
        assertTrue(m.getValue("EUR").changePercent == null)
    }

    @Test fun calendarMarksOnlyDaysWithActivity() {
        val cal = Insights.calendarDays(listOf(a), txs, YearMonth.of(2026, 10), today)
        assertEquals(setOf("2026-10-01", "2026-10-03", "2026-10-04"), cal.keys.map { it.toString() }.toSet())
        assertEquals(4, cal.getValue(LocalDate.parse("2026-10-04")).count)
    }

    @Test fun trendCoversRequestedMonths() {
        val t = Insights.trend(listOf(a), txs, YearMonth.of(2026, 10), 3, today)
        assertTrue(t.any { it.month == YearMonth.of(2026, 9) && it.currency == "DZD" })
        assertTrue(t.all { it.month >= YearMonth.of(2026, 8) })
    }

    @Test fun conversionUsesStoredRateAndMarksEstimates() {
        val rates = listOf(ExchangeRate("EUR", "DZD", d("150"), LocalDate.parse("2026-10-01")), ExchangeRate("EUR", "DZD", d("152"), LocalDate.parse("2026-10-10")))
        val c = Conversion.convert(d("10"), "EUR", "DZD", rates)!!
        assertMoney("1520", c.amount); assertMoney("152", c.rateUsed); assertTrue(c.isEstimate)
        val inv = Conversion.convert(d("1520"), "DZD", "EUR", rates)!!
        assertMoney("10", inv.amount)
        assertTrue(Conversion.convert(d("5"), "USD", "DZD", rates) == null)
        assertTrue(!Conversion.convert(d("5"), "DZD", "DZD", rates)!!.isEstimate)
    }

    @Test fun convertedTotalReportsMissingRatesInsteadOfGuessing() {
        val rates = listOf(ExchangeRate("EUR", "DZD", d("150"), LocalDate.parse("2026-10-01")))
        val r = Conversion.totalIn(linkedMapOf("DZD" to d("1000"), "EUR" to d("10"), "USD" to d("5")), "DZD", rates)
        assertMoney("2500", r.total); assertEquals(setOf("USD"), r.missing)
    }
}
