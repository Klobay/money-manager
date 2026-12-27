package app.moneymanager.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import app.moneymanager.MoneyManagerApp
import app.moneymanager.R
import app.moneymanager.data.AppAccent
import app.moneymanager.data.Books
import app.moneymanager.data.Prefs
import app.moneymanager.domain.*
import app.moneymanager.ui.screens.EntryMode
import app.moneymanager.work.Shortcut
import app.moneymanager.work.Words
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.first

abstract class MoneyWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as MoneyManagerApp
        val pending = goAsync()
        app.background {
            try {
                app.ready.first { it }
                Widgets.refresh(app, app.repository.snapshotBooks(), app.settings.prefs.first())
            } finally {
                pending.finish()
            }
        }
    }
}

class BalanceWidget : MoneyWidget()

class AddWidget : MoneyWidget()

class HeldWidget : MoneyWidget()

object Widgets {
    private const val HIDDEN = "••••"
    private const val LTR = "\u200E"

    private fun AppWidgetManager.has(context: Context, type: Class<*>) = getAppWidgetIds(ComponentName(context, type)).isNotEmpty()

    fun any(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return listOf(BalanceWidget::class.java, AddWidget::class.java, HeldWidget::class.java).any { manager.has(context, it) }
    }

    fun refresh(context: Context, b: Books, prefs: Prefs) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val words = Words(prefs)
        listOf(BalanceWidget::class.java to ::balance, AddWidget::class.java to ::add, HeldWidget::class.java to ::held).forEach { (type, build) ->
            if (manager.has(context, type)) manager.updateAppWidget(ComponentName(context, type), build(context, b, prefs, words))
        }
    }

    private fun base(context: Context, layout: Int, prefs: Prefs, words: Words) = RemoteViews(context.packageName, layout).apply {
        setInt(android.R.id.background, "setLayoutDirection", if (words.arabic) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR)
        setImageViewResource(
            R.id.bg, when (prefs.accent) {
                AppAccent.GREEN -> R.drawable.widget_bg_green
                AppAccent.TEAL -> R.drawable.widget_bg_teal
                AppAccent.BLUE -> R.drawable.widget_bg_blue
                AppAccent.PURPLE -> R.drawable.widget_bg_purple
                AppAccent.ROSE -> R.drawable.widget_bg_rose
                AppAccent.ORANGE -> R.drawable.widget_bg_orange
            }
        )
        setOnClickPendingIntent(android.R.id.background, Shortcut.pending(context))
    }

    fun balance(context: Context, b: Books, prefs: Prefs, words: Words): RemoteViews {
        val currency = prefs.homeCurrency
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val all = Ledger.summary(b.allocations, b.transactions, emptyList(), null, today, b.summaries)
        val now = Ledger.summary(b.allocations, b.transactions, emptyList(), DateRange(month.atDay(1), month.atEndOfMonth()), today, b.summaries)
        fun shown(sign: String, value: BigDecimal?) = if (prefs.showOutside) LTR + sign + Money.number((value ?: BigDecimal.ZERO).abs()) else HIDDEN
        val total = all.availableBalance[currency] ?: BigDecimal.ZERO
        return base(context, R.layout.widget_balance, prefs, words).apply {
            setTextViewText(R.id.title, words("My balance"))
            setTextViewText(R.id.amount, shown(if (total.signum() < 0) "−" else "", total) + " " + currency)
            setTextViewText(R.id.income_label, words("Income"))
            setTextViewText(R.id.income, shown("+", now.income[currency]))
            setTextViewText(R.id.spent_label, words("Spent"))
            setTextViewText(R.id.spent, shown("−", now.personalExpenses[currency]))
            setContentDescription(R.id.plus, words("Add expense"))
            setOnClickPendingIntent(R.id.plus, Shortcut.pending(context, add = EntryMode.EXPENSE))
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun add(context: Context, b: Books, prefs: Prefs, words: Words) = base(context, R.layout.widget_add, prefs, words).apply {
        setTextViewText(R.id.add_expense_label, words("Expense"))
        setTextViewText(R.id.add_income_label, words("Income"))
        setTextViewText(R.id.add_received_label, words("Received"))
        setOnClickPendingIntent(R.id.add_expense, Shortcut.pending(context, add = EntryMode.EXPENSE))
        setOnClickPendingIntent(R.id.add_income, Shortcut.pending(context, add = EntryMode.INCOME))
        setOnClickPendingIntent(R.id.add_received, Shortcut.pending(context, add = EntryMode.RECEIVED))
    }

    fun held(context: Context, b: Books, prefs: Prefs, words: Words): RemoteViews {
        val items = b.allocations.filter { it.status == AllocationStatus.ACTIVE && !it.kind.personalMoney }
        val rows = listOf(Triple(R.id.row1, R.id.name1, R.id.left1), Triple(R.id.row2, R.id.name2, R.id.left2), Triple(R.id.row3, R.id.name3, R.id.left3))
        return base(context, R.layout.widget_held, prefs, words).apply {
            setTextViewText(R.id.title, words("Held for others"))
            setTextViewText(R.id.empty, words("Nothing right now"))
            setViewVisibility(R.id.empty, if (items.isEmpty()) View.VISIBLE else View.GONE)
            rows.forEachIndexed { i, (row, name, left) ->
                val a = items.getOrNull(i)
                setViewVisibility(row, if (a == null) View.GONE else View.VISIBLE)
                if (a != null) {
                    val rest = b.summaries.getValue(a.id).remaining
                    setTextViewText(name, a.personId?.let { b.peopleById[it]?.name } ?: a.title)
                    setTextViewText(left, if (prefs.showOutside) LTR + (if (rest.signum() < 0) "−" else "") + Money.format(rest.abs(), a.currency) else HIDDEN)
                }
            }
        }
    }
}
