package app.moneymanager

import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.ThemeMode
import app.moneymanager.data.Books
import app.moneymanager.domain.*
import app.moneymanager.lock.PinCheck
import app.moneymanager.widget.Widgets
import app.moneymanager.work.DailyTasks
import app.moneymanager.work.Words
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
        Log.i("Walkthrough", "start $name")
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
    private fun pin(digits: String) = digits.forEach { tapTag("pin-$it") }
    private fun back() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
    private fun see(text: String) = rule.waitUntilAtLeastOneExists(hasText(text, substring = true), 5000)

    private val automation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun shell(command: String) = ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command)).bufferedReader().use { it.readText() }

    private fun find(node: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.text?.toString().equals(text, true)) return node
        for (i in 0 until node.childCount) find(node.getChild(i), text)?.let { return it }
        return null
    }

    private fun tapSystem(text: String) {
        repeat(40) {
            var node = find(automation.rootInActiveWindow, text)
            while (node != null && !node.isClickable) node = node.parent
            if (node != null && node.isEnabled && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                Thread.sleep(900)
                return
            }
            Thread.sleep(300)
        }
        error("No system button called $text")
    }

    private fun chooseBackupFolder() {
        shell("mkdir -p /sdcard/Documents/MoneyTest")
        tapText("Automatic backup")
        Thread.sleep(2500)
        shell("screencap -p /sdcard/Android/data/${app.packageName}/files/shots/picker.png")
        if (find(automation.rootInActiveWindow, "MoneyTest") == null) tapSystem("Documents")
        tapSystem("MoneyTest")
        tapSystem("Use this folder")
        tapSystem("Allow")
        rule.waitUntil(15000) { (app.prefs.value?.lastBackup ?: 0L) > 0L }
        val file = shell("ls /sdcard/Documents/MoneyTest").trim()
        check(file == "MoneyManager_Auto_${LocalDate.now()}.json") { "Unexpected files: $file" }
        val folder = checkNotNull(app.prefs.value?.backupFolder)
        check(runBlocking { DailyTasks.backUp(app, folder) }) { "Second backup failed" }
        check(shell("ls /sdcard/Documents/MoneyTest").trim() == file) { "The second backup made another file" }
        val restored = Backup.import(shell("cat /sdcard/Documents/MoneyTest/$file"))
        check(restored is BackupResult.Ok && restored.data.transactions.size == runBlocking { app.repository.snapshot().transactions.size }) { "The backup can't be read back" }
    }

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
        repo.createDebt(Debt(id(), friend, DebtDirection.OWED_TO_ME, money(5000), "DZD", today.minusDays(9), today.plusDays(1), "Phone screen"), id())
        repo.createDebt(Debt(id(), brother, DebtDirection.I_OWE, money(12000), "DZD", today.minusDays(20), null, "Laptop repair"), id())
        repo.saveBudget(Budget(id(), "Food", "cat-groceries", money(9000), "DZD", BudgetPeriod.MONTHLY))
        repo.saveBudget(Budget(id(), "Shopping", "cat-shopping", money(8000), "DZD", BudgetPeriod.MONTHLY))
        repo.saveRecurring(Recurring(id(), TxType.EXPENSE, money(2500), "DZD", "Gym", "cat-health", RepeatEvery.MONTHLY, today, today))
        repo.saveRecurring(Recurring(id(), TxType.INCOME, money(68000), "DZD", "Salary", "cat-salary", RepeatEvery.MONTHLY, today.plusDays(4), today.plusDays(4)))
        app.refreshDay().join()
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
        step("expense-typed") { type("1000+250") }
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
        step("filter") { tapLabel("Filter"); tapText("Yacine") }
        step("filtered") { tapText("Show"); see("Yacine") }
        step("filter-clear") { tapText("Clear") }
        step("debts") { tapText("Debts") }
        step("debt") { tapText("Walid") }
        step("debt-close") { back() }
        step("debt-new") { tapLabel("New debt") }
        step("debt-new-close") { back() }
        step("reports") { tapText("Reports") }
        step("more") { tapText("Home"); rule.waitForIdle(); tapLabel("More") }
        for ((name, title) in listOf("people" to "People", "accounts" to "Accounts", "budgets" to "Budgets", "goals" to "Goals", "categories" to "Categories", "labels-list" to "Labels", "finished" to "Finished", "about" to "About", "repeating" to "Repeating", "notices" to "Notifications", "export" to "Export to Excel", "backup" to "Backup and restore", "settings" to "Settings")) {
            step(name) {
                rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(hasText(title))
                tapText(title)
            }
            if (name == "people") {
                step("person") { tapText("Yacine"); see("Laptop repair") }
                step("person-scrolled") { rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(hasText("Olives")) }
                step("face-picker") { rule.onAllNodes(hasScrollAction()).onLast().performScrollToIndex(0); tapTag("face") }
                step("face-chosen") { tapTag("face-cap"); rule.waitUntil(5000) { runBlocking { app.repository.snapshot().personRecords.any { it.name == "Yacine" && it.avatar == "cap" } } } }
                step("person-close") { back() }
                val faces = runBlocking { app.repository.snapshot().personRecords.map { it.avatar } }
                if (faces.any { it == null } || faces.toSet().size != faces.size) failures += "faces: $faces"
            }
            if (name == "accounts") {
                step("move") { tapText("Move money") }
                step("move-typed") { rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("20000") }
                step("moved") { tapText("Save"); see("20,000") }
                step("account") { tapText("BaridiMob") }
                step("account-entry") { tapText("Cash to BaridiMob") }
                step("account-entry-close") { back() }
                step("account-close") { back() }
                val b = runBlocking { app.repository.snapshotBooks() }
                val sum = b.balances.values.mapNotNull { it["DZD"] }.fold(BigDecimal.ZERO, BigDecimal::add)
                val available = Ledger.summary(b.allocations, b.transactions, emptyList(), null, LocalDate.now()).availableBalance["DZD"] ?: BigDecimal.ZERO
                if (sum.compareTo(available) != 0) failures += "accounts add up to $sum, balance is $available"
                if ((b.balances["acc-baridimob"]?.get("DZD") ?: BigDecimal.ZERO).compareTo(BigDecimal(20000)) != 0) failures += "BaridiMob holds ${b.balances}"
                step("account-new") { tapLabel("New account") }
                step("account-new-close") { back() }
            }
            if (name == "goals") {
                step("goal") { tapText("Laptop") }
                step("goal-close") { back() }
            }
            if (name == "budgets") {
                step("budget-new") { tapLabel("New budget") }
                step("budget-close") { back() }
            }
            if (name == "about") step("about-checked") {
                rule.waitUntil(20000) { listOf("You have the latest version", "Couldn't check for updates").any { rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() } }
            }
            if (name == "backup") step("backup-folder") { chooseBackupFolder() }
            if (name == "budgets") {
                step("budget-edit") { tapText("Food") }
                step("budget-edit-close") { back() }
            }
            if (name == "repeating") {
                step("repeat-new") { tapLabel("New repeating entry") }
                step("repeat-new-close") { back() }
            }
            if (name == "categories") {
                step("category") { tapText("Groceries") }
                step("category-close") { back() }
            }
            runCatching { back() }
            rule.waitForIdle()
        }
        step("source") { back(); rule.waitForIdle(); tapLabel("Add"); tapText("Expense"); rule.waitForIdle(); tapTag("source") }
        step("source-picked") { rule.onAllNodesWithText("BaridiMob").onLast().performClick(); rule.waitForIdle(); type("500"); tapTag("save"); rule.waitUntil(5000) { runBlocking { app.repository.snapshot().transactions.any { it.amount.compareTo(BigDecimal(500)) == 0 && it.accountId == "acc-baridimob" } } } }
        step("home-accounts") {}
        step("more-again") { tapLabel("More") }
        step("arabic") { runBlocking { app.settings.setLanguage(AppLanguage.ARABIC) }; back() }
        step("arabic-expense") { rule.onAllNodesWithContentDescription("إضافة").onLast().performClick(); tapText("مصروف") }
        step("arabic-source") { tapTag("source") }
        step("arabic-close") { back(); rule.waitForIdle(); back() }
        step("arabic-accounts") { rule.onAllNodesWithContentDescription("المزيد").onLast().performClick(); rule.waitForIdle(); tapText("الحسابات") }
        step("arabic-move") { tapText("نقل المال") }
        step("arabic-person") { back(); rule.waitForIdle(); back(); rule.waitForIdle(); tapText("الأشخاص"); rule.waitForIdle(); tapText("Yacine") }
        step("arabic-back") { back(); rule.waitForIdle(); back(); rule.waitForIdle(); back() }
        step("light") { runBlocking { app.settings.setLanguage(AppLanguage.ENGLISH); app.settings.setTheme(ThemeMode.LIGHT) } }
        step("light-expense") { tapLabel("Add"); tapText("Expense") }
        step("light-close") { back() }
        step("light-person") { tapLabel("More"); rule.waitForIdle(); tapText("People"); rule.waitForIdle(); tapText("Mama") }
        step("light-faces") { tapTag("face") }
        step("light-faces-close") { back(); rule.waitForIdle(); back(); rule.waitForIdle(); back(); rule.waitForIdle(); back() }
        step("light-reports") { tapText("Reports") }

        step("back-dark") { runBlocking { app.settings.setTheme(ThemeMode.DARK) }; tapText("Home") }
        step("lock-settings") {
            tapLabel("More")
            rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(hasText("App lock"))
            tapText("App lock")
        }
        step("pin-new") { tapText("PIN lock"); pin("1234") }
        step("pin-on") { pin("1234"); rule.waitUntil(15000) { app.prefs.value?.lock == true }; see("Lock after leaving") }
        step("locked") {
            rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            see("Enter your PIN")
        }
        step("pin-wrong") { pin("9999"); see("Wrong PIN") }
        if (!app.lock.locked.value) failures += "a wrong PIN opened the app"
        step("pin-blocked") { repeat(4) { n -> pin("9999"); rule.waitUntil(8000) { runBlocking { (app.settings.pin()?.misses ?: 0) >= n + 2 } }; Thread.sleep(500); rule.waitForIdle() }; see("Try again in") }
        runBlocking { app.settings.setPinMisses(0, 0L) }
        val opened = runBlocking { app.lock.check("1234") }
        if (opened != PinCheck.Right) failures += "the right PIN was refused: $opened"
        val stored = runBlocking { app.settings.pin() }
        if (stored == null || "1234" in stored.hash || stored.hash.length != 64) failures += "PIN is not stored as a hash"
        step("unlocked") { app.lock.open(); see("Lock after leaving") }
        runBlocking { app.settings.clearPin() }

        step("widgets") {
            val books = runBlocking { app.repository.snapshotBooks() }
            val prefs = app.prefs.value!!
            for (arabic in listOf(false, true)) for ((name, build, height) in listOf(Triple("balance", Widgets::balance, 150), Triple("add", Widgets::add, 76), Triple("held", Widgets::held, 170))) {
                rule.runOnUiThread {
                    val density = rule.activity.resources.displayMetrics.density
                    val parent = FrameLayout(rule.activity)
                    val view = build(app, books, prefs, Words(arabic)).apply(rule.activity, parent)
                    val w = (300 * density).toInt()
                    val h = (height * density).toInt()
                    view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, w, h)
                    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(bitmap))
                    File(app.getExternalFilesDir(null), "shots/widget-$name-${if (arabic) "ar" else "en"}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
        val rules = runBlocking { app.repository.snapshot().recurring }
        val posted = runBlocking { app.repository.snapshot().transactions.filter { it.id.startsWith("repeat-") } }
        if (rules.size != 2 || posted.size != 1 || posted.single().date != LocalDate.now()) failures += "repeating entries: ${rules.size} rules, posted ${posted.map { it.id }}"
        runBlocking { DailyTasks.run(app); DailyTasks.run(app) }
        val again = runBlocking { app.repository.snapshot().transactions.count { it.id.startsWith("repeat-") } }
        if (again != 1) failures += "a repeating entry was recorded $again times"
        runBlocking { app.settings.setRemindDaily(true) }
        rule.waitUntil(5000) { app.prefs.value?.remindDaily == true }
        app.notices.daily(Books(), app.prefs.value!!)
        step("notifications") {
            InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cmd statusbar expand-notifications").close()
            Thread.sleep(2500)
        }
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cmd statusbar collapse").close()
        Thread.sleep(800)

        val before = runBlocking { app.repository.snapshot() }
        val text = Backup.export(before, LocalDateTime.now())
        val parsed = Backup.import(text)
        assertTrue(parsed is BackupResult.Ok)
        runBlocking { app.repository.restore((parsed as BackupResult.Ok).data) }
        val after = runBlocking { app.repository.snapshot() }
        assertEquals(before.transactions.sortedBy { it.id }, after.transactions.sortedBy { it.id })
        assertEquals(before.recurring.sortedBy { it.id }, after.recurring.sortedBy { it.id })
        assertEquals(before.allocations.sortedBy { it.id }, after.allocations.sortedBy { it.id })
        assertEquals(before.personRecords.sortedBy { it.id }, after.personRecords.sortedBy { it.id })
        assertEquals(before.accountRecords.sortedBy { it.id }, after.accountRecords.sortedBy { it.id })
        assertTrue(runBlocking { app.settings.prefs.first().onboardingComplete })

        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
