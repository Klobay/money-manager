package app.moneymanager.domain

import app.moneymanager.domain.export.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportTests {
    private val a = brotherAllocation()
    private val debt = Debt("d1", "friend", DebtDirection.I_OWE, d("10000"), "DZD", LocalDate.parse("2026-10-02"))
    private val txs = listOf(
        tx(TxType.EXPENSE, "1500", date = "2026-10-03", alloc = a.id, desc = "Water", category = "bev"),
        tx(TxType.EXPENSE, "2500", date = "2026-10-04", alloc = a.id, desc = "Soda", category = "bev"),
        tx(TxType.EXPENSE, "40", date = "2026-10-04", currency = "EUR", desc = "Book", category = "edu"),
        tx(TxType.EXPENSE, "999", date = "2026-09-30", desc = "Last month", category = "edu"),
        tx(TxType.DEBT_REPAYMENT, "3000", date = "2026-10-06", debt = "d1")
    )
    private val data = ReportData(listOf(a), txs, listOf(debt), mapOf("brother" to "Brother", "friend" to "Friend"),
        mapOf("bev" to "Beverages", "edu" to "Education"), emptyMap())
    private fun req(range: DateRange?, currencies: Set<String>? = null, sections: Set<ReportSection> = ReportSection.entries.toSet()) =
        ReportRequest(range, currencies, sections, today, at("2026-10-20", "12:00"))
    private val october = Periods.of(PeriodKind.MONTH, LocalDate.parse("2026-10-15"))

    private fun parts(wb: XlsxWorkbook): Map<String, String> {
        val out = ByteArrayOutputStream(); wb.write(out)
        val map = linkedMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { z ->
            generateSequence { z.nextEntry }.forEach { map[it.name] = z.readBytes().toString(Charsets.UTF_8) }
        }
        return map
    }

    @Test fun monthlyExportOnlyContainsRecordsInRange() {
        val wb = ReportBuilder.build(data, req(october))
        val p = parts(wb)
        val names = wb.sheets.map { it.name }
        assertEquals(listOf("Summary", "Transactions", "Allocations", "Allocation Expenses", "Debts", "Repayments", "Category Summary"), names)
        val tsheet = p["xl/worksheets/sheet2.xml"]!!
        assertTrue(tsheet.contains("Water") && tsheet.contains("Soda") && tsheet.contains("Book"))
        assertTrue(!tsheet.contains("Last month"))
        assertTrue(tsheet.contains("-1500")); assertTrue(tsheet.contains("DZD")); assertTrue(tsheet.contains("EUR"))
    }

    @Test fun allocationSheetHasCorrectBalances() {
        val p = parts(ReportBuilder.build(data, req(october)))
        val s = p["xl/worksheets/sheet3.xml"]!!
        assertTrue(s.contains("<v>6000</v>")); assertTrue(s.contains("<v>4000</v>")); assertTrue(s.contains("<v>2000</v>"))
        assertTrue(s.contains("Olive, Water &amp; Soda"))
    }

    @Test fun debtSheetHasOutstanding() {
        val p = parts(ReportBuilder.build(data, req(october)))
        val s = p["xl/worksheets/sheet5.xml"]!!
        assertTrue(s.contains("<v>7000</v>") && s.contains("<v>3000</v>") && s.contains("Partially paid"))
    }

    @Test fun summaryKeepsCurrenciesInSeparateColumns() {
        val p = parts(ReportBuilder.build(data, req(october)))
        val s = p["xl/worksheets/sheet1.xml"]!!
        assertTrue(s.contains(">DZD<") && s.contains(">EUR<"))
        assertTrue(!s.contains("<v>40</v><v>"))
    }

    @Test fun currencyFilterRemovesOtherCurrencies() {
        val p = parts(ReportBuilder.build(data, req(october, setOf("EUR"))))
        val t = p["xl/worksheets/sheet2.xml"]!!
        assertTrue(t.contains("Book") && !t.contains("Water"))
    }

    @Test fun singleDayExport() {
        val day = Periods.of(PeriodKind.DAY, LocalDate.parse("2026-10-04"))
        val t = parts(ReportBuilder.build(data, req(day)))["xl/worksheets/sheet2.xml"]!!
        assertTrue(t.contains("Soda") && t.contains("Book") && !t.contains("-1500"))
    }

    @Test fun emptyExportProducesValidWorkbookWithMessage() {
        val range = DateRange(LocalDate.parse("2020-01-01"), LocalDate.parse("2020-01-31"))
        val wb = ReportBuilder.build(data, req(range))
        val p = parts(wb)
        assertEquals(7, wb.sheets.size)
        wb.sheets.indices.forEach { assertTrue(p["xl/worksheets/sheet${it + 1}.xml"]!!.contains("No records match")) }
        val none = ReportBuilder.build(ReportData(emptyList(), emptyList(), emptyList(), emptyMap(), emptyMap(), emptyMap()), req(null))
        assertTrue(parts(none)["xl/worksheets/sheet1.xml"]!!.contains("No records match"))
    }

    @Test fun fileNames() {
        assertEquals("MoneyManager_Transactions_2026-10.xlsx", ExportNaming.fileName("Transactions", october))
        assertEquals("MoneyManager_Report_2026-10-04.xlsx", ExportNaming.fileName("Report", Periods.of(PeriodKind.DAY, LocalDate.parse("2026-10-04"))))
        assertEquals("MoneyManager_Report_2026.xlsx", ExportNaming.fileName("Report", Periods.of(PeriodKind.YEAR, LocalDate.parse("2026-03-04"))))
        assertEquals("MoneyManager_Report_All.xlsx", ExportNaming.fileName("Report", null))
        assertEquals("MoneyManager_Report_2026-10-02_to_2026-10-09.xlsx", ExportNaming.fileName("Report", DateRange(LocalDate.parse("2026-10-02"), LocalDate.parse("2026-10-09"))))
    }
}
