package app.moneymanager

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.moneymanager.data.AppAccent
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.ThemeMode
import app.moneymanager.domain.*
import app.moneymanager.widget.Widgets
import app.moneymanager.work.Words
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ShotsTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val app get() = rule.activity.application as MoneyManagerApp

    private fun file(name: String) = File(File(app.getExternalFilesDir(null), "site").apply { mkdirs() }, "$name.png")

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1200)
        rule.waitForIdle()
        val bitmap = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tapText(text: String) = rule.onAllNodesWithText(text).filterToOne(hasClickAction() or hasAnyAncestor(hasClickAction())).performClick()
    private fun tapLabel(text: String) = rule.onAllNodesWithContentDescription(text).onLast().performClick()
    private fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        Thread.sleep(500)
    }

    private fun seed() = runBlocking {
        val repo = app.repository
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        fun id() = UUID.randomUUID().toString()
        fun money(v: Int) = BigDecimal(v)
        suspend fun add(type: TxType, amount: Int, at: LocalDateTime, text: String, category: String, person: String? = null, allocation: String? = null) =
            repo.addTransaction(Transaction(id(), type, money(amount), "DZD", at, text, category, person, allocationId = allocation))

        val brother = repo.personIdForName("Yacine")
        val mother = repo.personIdForName("Mama")
        val friend = repo.personIdForName("Walid")
        val shop = Allocation(id(), "Groceries for the house", money(6000), "DZD", now.minusDays(1), brother)
        val medicine = Allocation(id(), "Pharmacy", money(3500), "DZD", now.minusDays(5), mother)
        repo.createAllocation(shop)
        repo.createAllocation(medicine)
        add(TxType.EXPENSE, 950, now.minusMinutes(20), "Olives", "cat-food", brother, shop.id)
        add(TxType.EXPENSE, 1200, now.minusDays(4), "Medicine", "cat-health", mother, medicine.id)
        val months = listOf(1.0, 1.22, 0.94, 1.31, 1.08, 0.86)
        months.forEachIndexed { m, k ->
            val base = now.minusMonths(m.toLong())
            val salary = if (m == 0) now.minusDays(2) else base.withDayOfMonth(1)
            add(TxType.INCOME, 68000, salary, "Salary", "cat-salary")
            add(TxType.EXPENSE, 150, base.minusMinutes(70), "Coffee", "cat-food")
            add(TxType.EXPENSE, 60, base.minusMinutes(130), "Bus", "cat-transport")
            add(TxType.EXPENSE, (5400 * k).toInt(), base.minusDays(3), "Groceries", "cat-groceries")
            add(TxType.EXPENSE, 2200, base.minusDays(6), "Internet", "cat-internet")
            add(TxType.EXPENSE, (6900 * k).toInt(), base.minusDays(8), "Shoes", "cat-shopping")
            add(TxType.EXPENSE, 150, base.minusDays(9), "Coffee", "cat-food")
        }
        repo.createDebt(Debt(id(), friend, DebtDirection.OWED_TO_ME, money(5000), "DZD", today.minusDays(9), today.plusDays(3), "Phone screen"), id())
        repo.createDebt(Debt(id(), brother, DebtDirection.I_OWE, money(12000), "DZD", today.minusDays(20), null, "Laptop repair"), id())
        repo.saveRecurring(Recurring(id(), TxType.INCOME, money(68000), "DZD", "Salary", "cat-salary", RepeatEvery.MONTHLY, today.plusDays(5), today.plusDays(5)))
        repo.saveRecurring(Recurring(id(), TxType.EXPENSE, money(2200), "DZD", "Internet", "cat-internet", RepeatEvery.MONTHLY, today.plusDays(9), today.plusDays(9)))
        repo.saveRecurring(Recurring(id(), TxType.EXPENSE, money(2500), "DZD", "Gym", "cat-health", RepeatEvery.MONTHLY, today.plusDays(12), today.plusDays(12)))
        val goal = Goal(id(), "Laptop", money(120000), "DZD", today.plusMonths(8))
        repo.saveGoal(goal)
        repo.addTransaction(Transaction(id(), TxType.TRANSFER, money(120000), "DZD", now.minusDays(2).plusMinutes(5), accountId = "acc-cash", toAccountId = "acc-ccp"))
        repo.addTransaction(Transaction(id(), TxType.TRANSFER, money(26000), "DZD", now.minusDays(1).minusHours(2), accountId = "acc-ccp", toAccountId = "acc-baridimob"))
        repo.addTransaction(Transaction(id(), TxType.GOAL_CONTRIBUTION, money(45000), "DZD", now.minusDays(12), goalId = goal.id))
    }

    private fun open(title: String) {
        rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(hasText(title))
        tapText(title)
    }

    @Test
    fun shots() {
        rule.waitUntilAtLeastOneExists(hasText("Get started"), 20000)
        runBlocking { app.settings.setSavedDescriptions(listOf("Coffee", "Bus", "Groceries", "Water")) }
        seed()
        runBlocking { app.settings.setOnboardingComplete(true) }
        rule.waitUntilAtLeastOneExists(hasText("Groceries for the house"), 10000)
        shot("home")

        tapLabel("Add")
        tapText("Expense")
        rule.waitForIdle()
        "950".forEach { rule.onNodeWithTag("key-$it").performClick() }
        shot("expense")
        back()

        tapText("Groceries for the house")
        shot("held")
        back()

        tapText("Debts")
        shot("debts")
        tapText("Reports")
        shot("reports")
        tapText("Home")
        rule.waitForIdle()

        tapLabel("More")
        open("People")
        shot("people")
        tapText("Yacine")
        shot("person")
        rule.onNodeWithTag("face").performClick()
        shot("faces")
        back()
        back()
        back()
        open("Accounts")
        shot("accounts")
        back()
        open("Goals")
        rule.waitForIdle()
        tapText("Laptop")
        shot("goal")
        back()
        back()
        open("Repeating")
        shot("repeating")
        back()
        back()

        runBlocking { app.lock.set("4821") }
        rule.waitUntil(15000) { app.prefs.value?.lock == true }
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitUntilAtLeastOneExists(hasText("Enter your PIN"), 10000)
        listOf("1", "2").forEach { rule.onNodeWithTag("pin-$it").performClick() }
        shot("lock")
        rule.runOnUiThread { app.lock.open() }
        runBlocking { app.settings.clearPin() }

        for (accent in AppAccent.entries.filter { it != AppAccent.GREEN }) {
            runBlocking { app.settings.setAccent(accent) }
            shot("home-${accent.name.lowercase()}")
        }
        runBlocking {
            app.settings.setAccent(AppAccent.GREEN)
            app.settings.setTheme(ThemeMode.LIGHT)
        }
        shot("home-light")
        runBlocking {
            app.settings.setTheme(ThemeMode.DARK)
            app.settings.setLanguage(AppLanguage.ARABIC)
        }
        shot("home-arabic")

        val books = runBlocking { app.repository.snapshotBooks() }
        val prefs = app.prefs.value!!
        for ((name, build, height) in listOf(Triple("balance", Widgets::balance, 150), Triple("add", Widgets::add, 76), Triple("held", Widgets::held, 140))) rule.runOnUiThread {
            val density = rule.activity.resources.displayMetrics.density
            val view = build(app, books, prefs, Words(false)).apply(rule.activity, FrameLayout(rule.activity))
            val w = (300 * density).toInt()
            val h = (height * density).toInt()
            view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, w, h)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file("widget-$name").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
