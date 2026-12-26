package app.moneymanager.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTests {
    private val a = brotherAllocation().copy(personId = "p1", notes = "Arabic: تنظيم \"quoted\" & <tag>\nnew line")
    private val debt = Debt("d1", "p1", DebtDirection.I_OWE, d("10000"), "DZD", LocalDate.parse("2026-10-02"), LocalDate.parse("2026-11-01"), "Loan", d("2.5"))
    private val goal = Goal("g1", "Phone", d("60000"), "DZD", LocalDate.parse("2027-01-01"))
    private val txs = listOf(
        tx(TxType.EXPENSE, "1500", alloc = a.id, desc = "Water", category = "bev", person = "p1", id = "t1"),
        tx(TxType.DEBT_REPAYMENT, "3000", debt = "d1", id = "t2"),
        tx(TxType.GOAL_CONTRIBUTION, "4000", goal = "g1", id = "t3"),
        tx(TxType.EXPENSE, "12.50", currency = "EUR", id = "t4")
    )
    private val data = BackupData(listOf(a), txs, listOf(debt), listOf(goal), mapOf("p1" to "Brother"), mapOf("bev" to "Beverages"), mapOf("cash" to "Cash"), mapOf("2026-10-04" to "Buy olive tomorrow"))

    @Test fun roundTripPreservesEverythingAndBalances() {
        val text = Backup.export(data, at("2026-10-20", "12:00"))
        val r = Backup.import(text)
        assertTrue(r is BackupResult.Ok)
        val back = (r as BackupResult.Ok).data
        assertEquals(data, back)
        assertMoney("4500", AllocationEngine.summarize(back.allocations[0], back.transactions).remaining)
        assertMoney("7000", DebtEngine.summarize(back.debts[0], back.transactions, today).outstanding)
        assertMoney("12.50", back.transactions.first { it.id == "t4" }.amount)
    }

    @Test fun editedFileIsRejectedByChecksum() {
        val text = Backup.export(data, at("2026-10-20")).replace("1500", "9500")
        val r = Backup.import(text)
        assertTrue(r is BackupResult.Failed)
        assertTrue((r as BackupResult.Failed).reasons.first().contains("Checksum"))
    }

    @Test fun garbageAndWrongFormatAreRejectedWithoutThrowing() {
        assertTrue(Backup.import("not json") is BackupResult.Failed)
        assertTrue(Backup.import("[]") is BackupResult.Failed)
        assertTrue(Backup.import("{\"format\":\"other\"}") is BackupResult.Failed)
        assertTrue(Backup.import("") is BackupResult.Failed)
    }

    @Test fun newerVersionIsRejected() {
        val text = Backup.export(data, at("2026-10-20")).replace("\"version\":1", "\"version\":99")
        assertTrue((Backup.import(text) as BackupResult.Failed).reasons.first().contains("newer"))
    }

    @Test fun brokenReferencesAreReportedBeforeRestore() {
        val bad = data.copy(transactions = txs + tx(TxType.EXPENSE, "5", alloc = "ghost", id = "t9"))
        val r = Backup.import(Backup.export(bad, at("2026-10-20")))
        assertTrue(r is BackupResult.Failed)
        assertTrue((r as BackupResult.Failed).reasons.any { it.contains("missing allocation") })
    }

    @Test fun emptyDatabaseBacksUpAndRestores() {
        val empty = BackupData(emptyList(), emptyList(), emptyList(), emptyList(), emptyMap(), emptyMap(), emptyMap(), emptyMap())
        assertEquals(empty, (Backup.import(Backup.export(empty, at("2026-10-20"))) as BackupResult.Ok).data)
    }

    @Test fun jsonParserHandlesEscapesAndNesting() {
        val v = Json.parse("""{"a":[1,2.5,{"b":"x\u0041\n"}],"c":null,"d":true}""") as Map<*, *>
        assertEquals(true, v["d"]); assertEquals(null, v["c"])
        assertEquals("xA\n", ((v["a"] as List<*>)[2] as Map<*, *>)["b"])
    }
}
