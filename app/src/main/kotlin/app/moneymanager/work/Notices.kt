package app.moneymanager.work

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.moneymanager.R
import app.moneymanager.data.Books
import app.moneymanager.data.Prefs
import app.moneymanager.data.SettingsStore
import app.moneymanager.domain.*
import app.moneymanager.ui.screens.EntryMode
import java.time.LocalDate

class Notices(private val context: Context, private val settings: SettingsStore) {
    private enum class Channel(val id: String, val label: String) {
        DEBTS("debts", "Debt reminders"), REPEATS("repeats", "Repeating entries"), BUDGETS("budgets", "Budget alerts"), DAILY("daily", "Daily reminder")
    }

    private val manager = context.getSystemService(NotificationManager::class.java)

    val allowed: Boolean
        get() = manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private fun send(channel: Channel, key: String, words: Words, title: String, text: String, route: String? = null, add: EntryMode? = null) {
        manager.createNotificationChannel(NotificationChannel(channel.id, words(channel.label), NotificationManager.IMPORTANCE_DEFAULT))
        manager.notify(
            key.hashCode(),
            Notification.Builder(context, channel.id).setSmallIcon(R.drawable.ic_notice).setContentTitle(words(title)).setContentText(words(text))
                .setContentIntent(Shortcut.pending(context, route, add)).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build()
        )
    }

    private fun name(b: Books, personId: String?, words: Words) = personId?.let { b.peopleById[it]?.name } ?: words("someone")

    suspend fun debts(b: Books, prefs: Prefs) {
        if (!prefs.remindDebts || !allowed) return
        val words = Words(prefs)
        for (r in ReminderEngine.debts(b.debts, b.transactions, LocalDate.now())) {
            if (!settings.claimNotice(r.key)) continue
            val who = name(b, r.debt.personId, words)
            val due = when (r.stage) {
                DueStage.TOMORROW -> "due tomorrow"
                DueStage.TODAY -> "due today"
                DueStage.OVERDUE -> "overdue"
            }
            send(
                Channel.DEBTS, "debt-${r.debt.id}", words, if (r.debt.direction == DebtDirection.I_OWE) "You owe $who" else "$who owes you",
                if (prefs.showOutside) "${Money.format(r.outstanding, r.debt.currency)}, $due" else due.replaceFirstChar { it.uppercase() }, "debts"
            )
        }
    }

    suspend fun budgets(b: Books, prefs: Prefs) {
        if (!prefs.remindBudgets || !allowed) return
        val words = Words(prefs)
        for (a in ReminderEngine.budgets(b.budgets, b.allocations, b.transactions, LocalDate.now())) {
            if (!settings.claimNotice(a.key)) continue
            val left = Money.format(a.progress.remaining.abs(), a.budget.currency)
            send(
                Channel.BUDGETS, "budget-${a.budget.id}", words, if (a.over) "${a.budget.name} is over budget" else "${a.budget.name} is almost used up",
                if (!prefs.showOutside) "Open your budgets" else if (a.over) "$left over" else "$left left", "budgets"
            )
        }
    }

    fun repeats(posted: List<Transaction>, prefs: Prefs) {
        if (posted.isEmpty() || !prefs.remindRepeats || !allowed) return
        val words = Words(prefs)
        val one = posted.singleOrNull()
        val title = one?.let { "${words(it.description.ifBlank { if (it.type == TxType.INCOME) "Income" else "Expense" })} added" } ?: "${posted.size} repeating entries added"
        val text = if (one != null && prefs.showOutside) "\u200E" + (if (one.type == TxType.INCOME) "+" else "−") + Money.format(one.amount, one.currency) else "See them in Activity"
        send(Channel.REPEATS, "repeats", words, title, text, "transactions")
    }

    fun daily(b: Books, prefs: Prefs) {
        if (!prefs.remindDaily || !allowed) return
        val today = LocalDate.now()
        if (b.transactions.any { it.date == today && !it.id.startsWith("repeat-") }) return
        send(Channel.DAILY, "daily", Words(prefs), "Spent anything today?", "Add it while you remember", add = EntryMode.EXPENSE)
    }

    suspend fun forgetOld(b: Books) {
        val today = LocalDate.now()
        val live = HashSet<String>()
        ReminderEngine.debts(b.debts, b.transactions, today).forEach { live += it.key }
        ReminderEngine.budgets(b.budgets, b.allocations, b.transactions, today).forEach { a ->
            live += a.key
            if (a.over) live += a.key.removeSuffix("over") + "near"
        }
        settings.keepNotices(live)
    }
}
