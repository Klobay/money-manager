package app.moneymanager.domain.export

import app.moneymanager.domain.*
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime

enum class ReportSection { SUMMARY, TRANSACTIONS, ALLOCATIONS, DEBTS, CATEGORY_SUMMARY }

data class ReportRequest(
    val range: DateRange?,
    val currencies: Set<String>?,
    val sections: Set<ReportSection>,
    val today: LocalDate,
    val generatedAt: LocalDateTime
)

data class ReportData(
    val allocations: List<Allocation>,
    val transactions: List<Transaction>,
    val debts: List<Debt>,
    val people: Map<String, String>,
    val categories: Map<String, String>,
    val accounts: Map<String, String>
)

object ExportNaming {
    fun fileName(kind: String, range: DateRange?): String {
        val part = when {
            range == null -> "All"
            range.start == range.end -> range.start.toString()
            range.start.dayOfMonth == 1 && range.end == range.start.withDayOfMonth(range.start.lengthOfMonth()) ->
                "%04d-%02d".format(range.start.year, range.start.monthValue)
            range.start == LocalDate.of(range.start.year, 1, 1) && range.end == LocalDate.of(range.start.year, 12, 31) ->
                range.start.year.toString()
            else -> "${range.start}_to_${range.end}"
        }
        return "MoneyManager_${kind}_$part.xlsx"
    }
}

object ReportBuilder {
    private const val EMPTY = "No records match the selected period."

    fun build(data: ReportData, req: ReportRequest): XlsxWorkbook {
        val wb = XlsxWorkbook()
        val cur = req.currencies
        fun curOk(c: String) = cur == null || c in cur
        fun inR(d: LocalDate) = req.range == null || d in req.range

        val allocs = data.allocations.filter { curOk(it.currency) }
        val allTxs = data.transactions.filter { curOk(it.currency) }
        val debts = data.debts.filter { curOk(it.currency) }
        val txs = allTxs.filter { inR(it.date) }.sortedWith(compareBy({ it.dateTime }, { it.id }))
        val allocById = allocs.associateBy { it.id }
        val debtById = debts.associateBy { it.id }

        val relevantAllocs = allocs.filter { a -> inR(a.receivedAt.toLocalDate()) || txs.any { it.allocationId == a.id } }
            .sortedBy { it.receivedAt }
        val repayTypes = setOf(TxType.DEBT_REPAYMENT, TxType.LOAN_REPAYMENT_RECEIVED)
        val repayments = txs.filter { it.type in repayTypes && it.debtId != null }
        val relevantDebts = debts.filter { d -> inR(d.createdAt) || repayments.any { it.debtId == d.id } }.sortedBy { it.createdAt }
        val hasAnything = txs.isNotEmpty() || relevantAllocs.isNotEmpty() || relevantDebts.isNotEmpty()

        if (ReportSection.SUMMARY in req.sections) summarySheet(wb, req, allocs, allTxs, debts, txs, hasAnything)
        if (ReportSection.TRANSACTIONS in req.sections) transactionsSheet(req.range, wb, txs, data, allocById)
        if (ReportSection.ALLOCATIONS in req.sections) {
            allocationsSheet(req.range, wb, relevantAllocs, allTxs, data)
            allocationExpensesSheet(req.range, wb, txs, data, allocById)
        }
        if (ReportSection.DEBTS in req.sections) {
            debtsSheet(req.range, wb, relevantDebts, allTxs, data, req.today)
            repaymentsSheet(req.range, wb, repayments, data, debtById)
        }
        if (ReportSection.CATEGORY_SUMMARY in req.sections) categorySheet(req.range, wb, txs, allocs, data)
        if (wb.sheets.isEmpty()) summarySheet(wb, req, allocs, allTxs, debts, txs, hasAnything)
        return wb
    }

    private fun periodLabel(r: DateRange?) = if (r == null) "All time" else "${r.start} to ${r.end}"

    private fun header(sheet: XSheet, title: String, req: ReportRequest?, cols: List<String>, widths: List<Double>, range: DateRange?): Int {
        sheet.add(XCell(title, XStyle.TITLE))
        sheet.add(XCell("Period: ${periodLabel(range)}", XStyle.SUBTITLE))
        sheet.blank()
        val h = sheet.add(*cols.map { XCell(it, XStyle.HEADER) }.toTypedArray())
        sheet.columnWidths = widths
        sheet.freezeRows = h
        sheet.filterHeaderRow = h
        return h
    }

    private fun emptyRow(sheet: XSheet) {
        sheet.add(XCell(EMPTY, XStyle.SUBTITLE))
    }

    private fun summarySheet(wb: XlsxWorkbook, req: ReportRequest, allocs: List<Allocation>, allTxs: List<Transaction>, debts: List<Debt>, txs: List<Transaction>, hasAnything: Boolean) {
        val s = wb.sheet("Summary")
        s.add(XCell("Money Manager — Summary", XStyle.TITLE))
        s.add(XCell("Period: ${periodLabel(req.range)}", XStyle.SUBTITLE))
        s.add(XCell("Currencies: ${req.currencies?.sorted()?.joinToString(", ") ?: "all (reported separately, never added together)"}", XStyle.SUBTITLE))
        s.add(XCell("Generated: ${req.generatedAt.toLocalDate()} ${req.generatedAt.toLocalTime().withNano(0).withSecond(0)}", XStyle.SUBTITLE))
        s.blank()
        s.columnWidths = listOf(34.0, 18.0, 18.0, 18.0, 18.0, 18.0, 18.0)
        if (!hasAnything) {
            s.add(XCell(EMPTY, XStyle.LABEL))
            return
        }
        val currencies = (allocs.map { it.currency } + allTxs.map { it.currency } + debts.map { it.currency }).toSortedSet()
        s.add(XCell("Metric", XStyle.HEADER), *currencies.map { XCell(it, XStyle.HEADER) }.toTypedArray())
        val perCurrency = currencies.associateWith { c ->
            val a = allocs.filter { it.currency == c }
            val t = allTxs.filter { it.currency == c }
            val d = debts.filter { it.currency == c }
            Ledger.summary(a, t, d, req.range, req.today)
        }
        fun zero(m: CurrencyTotals, c: String) = m[c] ?: BigDecimal.ZERO
        val inRange = txs.groupBy { it.currency }
        val allocFunds = currencies.associateWith { c ->
            var total = BigDecimal.ZERO
            allocs.filter { it.currency == c && (req.range == null || it.receivedAt.toLocalDate() in req.range) }.forEach { total += it.originalAmount }
            (inRange[c] ?: emptyList()).filter { it.type == TxType.ALLOCATION_FUNDING }.forEach { total += it.amount }
            total
        }
        val allocSpent = currencies.associateWith { c ->
            (inRange[c] ?: emptyList()).filter { it.type == TxType.EXPENSE && it.allocationId != null }
                .fold(BigDecimal.ZERO) { acc, t -> acc + t.amount }
        }
        val rows: List<Pair<String, (String) -> Any>> = listOf(
            "Total personal income" to { c -> zero(perCurrency.getValue(c).income, c) },
            "Total personal expenses" to { c -> zero(perCurrency.getValue(c).personalExpenses, c) },
            "Net cash flow" to { c -> zero(perCurrency.getValue(c).income, c) - zero(perCurrency.getValue(c).personalExpenses, c) },
            "Allocation funds received" to { c -> allocFunds.getValue(c) },
            "Allocated funds spent" to { c -> allocSpent.getValue(c) },
            "Entrusted funds remaining (active, all time)" to { c -> zero(perCurrency.getValue(c).entrustedRemaining, c) },
            "Outstanding money owed to me (all time)" to { c -> zero(perCurrency.getValue(c).owedToMe, c) },
            "Outstanding money I owe (all time)" to { c -> zero(perCurrency.getValue(c).iOwe, c) },
            "Transaction count" to { c -> (inRange[c]?.size ?: 0).toLong() }
        )
        rows.forEachIndexed { i, (label, f) ->
            val banded = i % 2 == 1
            val cells = currencies.map { c ->
                val v = f(c)
                if (v is Long) XCell(v, XStyle.INT, banded) else XCell(v, XStyle.MONEY, banded)
            }
            s.add(XCell(label, XStyle.TEXT, banded), *cells.toTypedArray())
        }
        s.blank()
        s.add(XCell("Entrusted money is never counted as personal income or personal expense. Transfers and debt principal are excluded from income and expenses.", XStyle.SUBTITLE))
    }

    private fun transactionsSheet(range: DateRange?, wb: XlsxWorkbook, txs: List<Transaction>, d: ReportData, allocById: Map<String, Allocation>) {
        val s = wb.sheet("Transactions")
        header(s, "Transactions", null,
            listOf("Transaction ID", "Date", "Time", "Type", "Description", "Category", "Person", "Payment method", "Currency", "Amount", "Allocation", "Notes"),
            listOf(38.0, 12.0, 8.0, 24.0, 28.0, 18.0, 16.0, 16.0, 9.0, 14.0, 26.0, 32.0), range)
        if (txs.isEmpty()) return emptyRow(s)
        txs.forEachIndexed { i, t ->
            val b = i % 2 == 1
            s.add(
                XCell(t.id, XStyle.TEXT, b), XCell(t.date, XStyle.DATE, b), XCell(t.dateTime.toLocalTime().withSecond(0).withNano(0), XStyle.TIME, b),
                XCell(label(t.type), XStyle.TEXT, b), XCell(t.description, XStyle.TEXT, b),
                XCell(t.categoryId?.let(d.categories::get) ?: "", XStyle.TEXT, b), XCell(t.personId?.let(d.people::get) ?: "", XStyle.TEXT, b),
                XCell(t.accountId?.let(d.accounts::get) ?: "", XStyle.TEXT, b), XCell(t.currency, XStyle.TEXT, b),
                XCell(t.signedAmount(), XStyle.MONEY, b), XCell(t.allocationId?.let { allocById[it]?.title } ?: "", XStyle.TEXT, b),
                XCell(t.notes, XStyle.TEXT, b)
            )
        }
    }

    private fun allocationsSheet(range: DateRange?, wb: XlsxWorkbook, allocs: List<Allocation>, allTxs: List<Transaction>, d: ReportData) {
        val s = wb.sheet("Allocations")
        header(s, "Allocations (balances are all-time for allocations active in the period)", null,
            listOf("Allocation ID", "Date received", "Title", "Person", "Original amount", "Additional funding", "Total spent", "Amount returned", "Transferred out", "Remaining balance", "Currency", "Status"),
            listOf(38.0, 14.0, 30.0, 16.0, 16.0, 18.0, 14.0, 16.0, 16.0, 18.0, 9.0, 12.0), range)
        if (allocs.isEmpty()) return emptyRow(s)
        allocs.forEachIndexed { i, a ->
            val b = i % 2 == 1
            val m = AllocationEngine.summarize(a, allTxs)
            s.add(
                XCell(a.id, XStyle.TEXT, b), XCell(a.receivedAt.toLocalDate(), XStyle.DATE, b), XCell(a.title, XStyle.TEXT, b),
                XCell(a.personId?.let(d.people::get) ?: "", XStyle.TEXT, b), XCell(m.original, XStyle.MONEY, b),
                XCell(m.additionalFunding + m.transferredIn, XStyle.MONEY, b), XCell(m.spent, XStyle.MONEY, b),
                XCell(m.returned, XStyle.MONEY, b), XCell(m.transferredOut, XStyle.MONEY, b), XCell(m.remaining, XStyle.MONEY, b),
                XCell(a.currency, XStyle.TEXT, b), XCell(a.status.name.lowercase().replaceFirstChar { it.uppercase() }, XStyle.TEXT, b)
            )
        }
    }

    private fun allocationExpensesSheet(range: DateRange?, wb: XlsxWorkbook, txs: List<Transaction>, d: ReportData, allocById: Map<String, Allocation>) {
        val s = wb.sheet("Allocation Expenses")
        header(s, "Allocation Expenses", null,
            listOf("Expense ID", "Allocation", "Person", "Date", "Description", "Category", "Amount", "Currency", "Notes"),
            listOf(38.0, 30.0, 16.0, 12.0, 28.0, 18.0, 14.0, 9.0, 32.0), range)
        val rows = txs.filter { it.type == TxType.EXPENSE && it.allocationId != null }
        if (rows.isEmpty()) return emptyRow(s)
        rows.forEachIndexed { i, t ->
            val b = i % 2 == 1
            val a = allocById[t.allocationId]
            s.add(
                XCell(t.id, XStyle.TEXT, b), XCell(a?.title ?: "", XStyle.TEXT, b), XCell(a?.personId?.let(d.people::get) ?: "", XStyle.TEXT, b),
                XCell(t.date, XStyle.DATE, b), XCell(t.description, XStyle.TEXT, b), XCell(t.categoryId?.let(d.categories::get) ?: "", XStyle.TEXT, b),
                XCell(t.amount, XStyle.MONEY, b), XCell(t.currency, XStyle.TEXT, b), XCell(t.notes, XStyle.TEXT, b)
            )
        }
    }

    private fun debtsSheet(range: DateRange?, wb: XlsxWorkbook, debts: List<Debt>, allTxs: List<Transaction>, d: ReportData, today: LocalDate) {
        val s = wb.sheet("Debts")
        header(s, "Debts (balances are all-time)", null,
            listOf("Debt ID", "Person", "Direction", "Date created", "Due date", "Original amount", "Amount repaid", "Outstanding amount", "Currency", "Status"),
            listOf(38.0, 16.0, 20.0, 14.0, 12.0, 16.0, 16.0, 18.0, 9.0, 16.0), range)
        if (debts.isEmpty()) return emptyRow(s)
        debts.forEachIndexed { i, debt ->
            val b = i % 2 == 1
            val m = DebtEngine.summarize(debt, allTxs, today)
            s.add(
                XCell(debt.id, XStyle.TEXT, b), XCell(debt.personId?.let(d.people::get) ?: "", XStyle.TEXT, b),
                XCell(if (debt.direction == DebtDirection.I_OWE) "I owe" else "Owed to me", XStyle.TEXT, b),
                XCell(debt.createdAt, XStyle.DATE, b), XCell(debt.dueDate, XStyle.DATE, b),
                XCell(m.original, XStyle.MONEY, b), XCell(m.repaid, XStyle.MONEY, b), XCell(m.outstanding, XStyle.MONEY, b),
                XCell(debt.currency, XStyle.TEXT, b), XCell(label(m.status), XStyle.TEXT, b)
            )
        }
    }

    private fun repaymentsSheet(range: DateRange?, wb: XlsxWorkbook, rows: List<Transaction>, d: ReportData, debtById: Map<String, Debt>) {
        val s = wb.sheet("Repayments")
        header(s, "Repayments", null,
            listOf("Repayment ID", "Debt ID", "Person", "Date", "Direction", "Amount", "Currency", "Payment method", "Notes"),
            listOf(38.0, 38.0, 16.0, 12.0, 22.0, 14.0, 9.0, 16.0, 32.0), range)
        if (rows.isEmpty()) return emptyRow(s)
        rows.forEachIndexed { i, t ->
            val b = i % 2 == 1
            val debt = debtById[t.debtId]
            s.add(
                XCell(t.id, XStyle.TEXT, b), XCell(t.debtId ?: "", XStyle.TEXT, b), XCell((debt?.personId ?: t.personId)?.let(d.people::get) ?: "", XStyle.TEXT, b),
                XCell(t.date, XStyle.DATE, b), XCell(if (t.type == TxType.DEBT_REPAYMENT) "Paid by me" else "Received by me", XStyle.TEXT, b),
                XCell(t.amount, XStyle.MONEY, b), XCell(t.currency, XStyle.TEXT, b), XCell(t.accountId?.let(d.accounts::get) ?: "", XStyle.TEXT, b),
                XCell(t.notes, XStyle.TEXT, b)
            )
        }
    }

    private fun categorySheet(range: DateRange?, wb: XlsxWorkbook, txs: List<Transaction>, allocs: List<Allocation>, d: ReportData) {
        val s = wb.sheet("Category Summary")
        header(s, "Personal spending by category", null,
            listOf("Category", "Currency", "Transaction count", "Total spending", "Percentage of spending"),
            listOf(26.0, 10.0, 18.0, 18.0, 22.0), range)
        val byId = allocs.associateBy { it.id }
        val personal = txs.filter { t ->
            (t.type == TxType.EXPENSE || t.type == TxType.REFUND) &&
                (t.allocationId == null || byId[t.allocationId]?.kind?.personalMoney == true)
        }
        if (personal.isEmpty()) return emptyRow(s)
        var row = 0
        for ((c, group) in personal.groupBy { it.currency }.toSortedMap()) {
            val totals = group.groupBy { it.categoryId }.map { (cat, items) ->
                Triple(cat?.let(d.categories::get) ?: "Other", items.size, items.fold(BigDecimal.ZERO) { a, t -> if (t.type == TxType.EXPENSE) a + t.amount else a - t.amount })
            }.sortedByDescending { it.third }
            val sum = totals.fold(BigDecimal.ZERO) { a, t -> a + t.third }
            for ((name, count, total) in totals) {
                val b = row++ % 2 == 1
                val pct = if (sum.signum() == 0) BigDecimal.ZERO else total.multiply(BigDecimal(100)).divide(sum, 1, RoundingMode.HALF_UP)
                s.add(XCell(name, XStyle.TEXT, b), XCell(c, XStyle.TEXT, b), XCell(count, XStyle.INT, b), XCell(total, XStyle.MONEY, b), XCell("$pct%", XStyle.TEXT, b))
            }
            s.add(XCell("Total ($c)", XStyle.LABEL), XCell(c, XStyle.LABEL), XCell(totals.sumOf { it.second }, XStyle.INT), XCell(sum, XStyle.MONEY_BOLD), XCell("100%", XStyle.LABEL))
        }
    }

    private fun label(e: Enum<*>) = e.name.lowercase().split('_').joinToString(" ").replaceFirstChar { it.uppercase() }
}
