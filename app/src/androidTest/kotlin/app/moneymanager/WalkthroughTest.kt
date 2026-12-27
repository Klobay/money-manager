package app.moneymanager

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.ThemeMode
import app.moneymanager.domain.*
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = rule.activity.application as MoneyManagerApp
    private val failures = ArrayList<String>()
    private var count = 0

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(250)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(app.getExternalFilesDir(null), "shots").apply { mkdirs() }
        File(dir, "%02d-%s.png".format(++count, name)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun step(name: String, action: () -> Unit) {
        runCatching { action() }.onFailure {
            failures += "$name: ${it.message?.lineSequence()?.take(4)?.joinToString(" ")}"
            Log.e("Walkthrough", name, it)
        }
        runCatching { shot(name) }
    }

    private fun tapText(text: String) = rule.onAllNodesWithText(text).filterToOne(hasClickAction() or hasAnyAncestor(hasClickAction())).performClick()
    private fun tapLabel(text: String) = rule.onAllNodesWithContentDescription(text).onLast().performClick()
    private fun tapTag(tag: String) = rule.onNodeWithTag(tag).performClick()
    private fun type(digits: String) = digits.forEach { tapTag("key-$it") }
    private fun back() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
    private fun see(text: String) = rule.waitUntilAtLeastOneExists(hasText(text, substring = true), 5000)

    private fun seed() = runBlocking {
        val repo = app.repository
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        fun id() = UUID.randomUUID().toString()
        fun money(v: Int) = BigDecimal(v)
        val brother = repo.personIdForName("Yacine")
        val mother = repo.personIdForName("Mama")
        val friend = repo.personIdForName("Walid")
        val shop = Allocation(id(), "Groceries for the house", money(6000), "DZD", now.minusDays(2), brother)
        val gift = Allocation(id(), "Pharmacy", money(3500), "DZD", now.minusDays(5), mother)
        repo.createAllocation(shop)
        repo.createAllocation(gift)
        repo.addTransaction(Transaction(id(), TxType.EXPENSE, money(950), "DZD", now.minusHours(3), "Olives", "cat-food", brother, allocationId = shop.id))
        repo.addTransaction(Transaction(id(), TxType.EXPENSE, money(1200), "DZD", now.minusDays(4), "Medicine", "cat-health", mother, allocationId = gift.id))
        for (m in 0..5L) {
            val base = now.minusMonths(m)
            repo.addTransaction(Transaction(id(), TxType.INCOME, money(68000), "DZD", if (m == 0L) now.minusDays(1) else base.withDayOfMonth(1), "Salary", "cat-salary"))
            listOf(Triple("Coffee", 150, "cat-food"), Triple("Bus", 60, "cat-transport"), Triple("Internet", 2200, "cat-internet"), Triple("Groceries", 5400, "cat-groceries"), Triple("Shoes", 7800, "cat-shopping")).forEachIndexed { i, (d, v, c) ->
                repo.addTransaction(Transaction(id(), TxType.EXPENSE, money(v + (m * 137 * (i % 3)).toInt()), "DZD", base.minusHours(5L * i + 1), d, c))
            }
        }
        repo.createDebt(Debt(id(), friend, DebtDirection.OWED_TO_ME, money(5000), "DZD", today.minusDays(9), today.plusDays(6), "Phone screen"), id())
        repo.createDebt(Debt(id(), brother, DebtDirection.I_OWE, money(12000), "DZD", today.minusDays(20), null, "Laptop repair"), id())
        repo.saveBudget(Budget(id(), "Food", "cat-groceries", money(9000), "DZD", BudgetPeriod.MONTHLY))
        val goal = Goal(id(), "Laptop", money(120000), "DZD", today.plusMonths(8))
        repo.saveGoal(goal)
        repo.addTransaction(Transaction(id(), TxType.GOAL_CONTRIBUTION, money(30000), "DZD", now.minusDays(1), goalId = goal.id))
    }

    @Test
    fun walkthrough() {
        rule.waitUntilAtLeastOneExists(hasText("Get started"), 20000)
        step("welcome") {}
        step("language") { tapTag("next") }
        step("currency") { tapTag("next") }
        step("color") { tapTag("next") }
        step("labels") { tapTag("next") }
        step("try-before") { tapTag("next") }
        step("try-after") { tapText("Spend 950 on olives") }
        step("ready") { tapTag("next") }
        step("home-empty") { tapTag("next"); see("Tap + to add your first one.") }

        step("add-menu") { tapLabel("Add") }
        step("expense-empty") { tapText("Expense") }
        step("expense-typed") { type("1250") }
        step("expense-saved") { tapTag("save"); see("1,250") }
        step("received-sheet") { tapLabel("Add"); tapText("Money received") }
        step("close-sheet") { back() }

        val saved = runBlocking { app.repository.snapshot().transactions }
        if (saved.size != 1 || saved[0].amount.compareTo(BigDecimal(1250)) != 0) failures += "expense was not stored: $saved"

        seed()
        step("home") { see("Groceries for the house") }
        step("home-scrolled") { rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() } }
        step("allocation") {
            rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Groceries for the house"))
            tapText("Groceries for the house")
        }
        step("allocation-add") { tapText("Add expense") }
        step("allocation-close") { back(); rule.waitForIdle(); back() }
        step("activity") { tapText("Activity") }
        step("activity-edit") { tapText("Olives") }
        step("activity-close") { back() }
        step("debts") { tapText("Debts") }
        step("debt") { tapText("Walid") }
        step("debt-close") { back() }
        step("debt-new") { tapLabel("New debt") }
        step("debt-new-close") { back() }
        step("reports") { tapText("Reports") }
        step("more") { tapText("Home"); rule.waitForIdle(); tapLabel("More") }
        for ((name, title) in listOf("people" to "People", "budgets" to "Budgets", "goals" to "Goals", "categories" to "Categories", "labels-list" to "Labels", "finished" to "Finished allocations", "export" to "Export to Excel", "backup" to "Backup and restore", "settings" to "Settings")) {
            step(name) {
                rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(hasText(title))
                tapText(title)
            }
            if (name == "goals") {
                step("goal") { tapText("Laptop") }
                step("goal-close") { back() }
            }
            if (name == "budgets") {
                step("budget-new") { tapLabel("New budget") }
                step("budget-close") { back() }
            }
            if (name == "categories") {
                step("category") { tapText("Groceries") }
                step("category-close") { back() }
            }
            runCatching { back() }
            rule.waitForIdle()
        }
        step("arabic") { runBlocking { app.settings.setLanguage(AppLanguage.ARABIC) }; back() }
        step("arabic-expense") { rule.onAllNodesWithContentDescription("إضافة").onLast().performClick(); tapText("مصروف") }
        step("arabic-close") { back() }
        step("light") { runBlocking { app.settings.setLanguage(AppLanguage.ENGLISH); app.settings.setTheme(ThemeMode.LIGHT) } }
        step("light-expense") { tapLabel("Add"); tapText("Expense") }
        step("light-close") { back() }
        step("light-reports") { tapText("Reports") }

        val before = runBlocking { app.repository.snapshot() }
        val text = Backup.export(before, LocalDateTime.now())
        val parsed = Backup.import(text)
        assertTrue(parsed is BackupResult.Ok)
        runBlocking { app.repository.restore((parsed as BackupResult.Ok).data) }
        val after = runBlocking { app.repository.snapshot() }
        assertEquals(before.transactions.sortedBy { it.id }, after.transactions.sortedBy { it.id })
        assertEquals(before.allocations.sortedBy { it.id }, after.allocations.sortedBy { it.id })
        assertTrue(runBlocking { app.settings.prefs.first().onboardingComplete })

        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
