package app.moneymanager.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.data.Prefs
import app.moneymanager.domain.*
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.time.LocalDate
import java.util.UUID
import androidx.compose.material3.Text as RawText

val LocalAskNotices = staticCompositionLocalOf<() -> Unit> { {} }

private val everyLabels = listOf(RepeatEvery.DAILY to "Every day", RepeatEvery.WEEKLY to "Every week", RepeatEvery.MONTHLY to "Every month", RepeatEvery.YEARLY to "Every year")

@Composable
fun RepeatScreen(vm: AppViewModel, prefs: Prefs, onBack: () -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("Repeating", onBack = onBack, trailing = { GlyphButton(R.drawable.ic_add_outline, "New repeating entry", size = 30.dp) { overlays.show { RepeatSheet(vm, prefs, null) } } }) {
        val b = books ?: return@Page
        if (b.recurring.isEmpty()) item(key = "none") { EmptyNote("Nothing repeats yet", "Add your salary, internet or rent once. The app records it by itself on the right day.") }
        else item(key = "rules") {
            Group {
                b.recurring.sortedBy { it.paused }.forEachIndexed { i, r ->
                    val category = r.categoryId?.let(b.categoriesById::get)
                    val out = r.type == TxType.EXPENSE
                    val every = tr(everyLabels.first { it.first == r.every }.second)
                    ListRow(
                        r.description.ifBlank { category?.name ?: if (out) "Expense" else "Income" }, subtitle = if (r.paused) "Paused" else "$every · ${dayLabel(r.next)}",
                        value = signedMoney(r.amount, out, r.currency), valueColor = if (r.paused) colors.dim else if (out) colors.negative else colors.positive,
                        divider = i > 0, minHeight = 66.dp, translateTitle = r.description.isBlank() || r.description in StarterLabels,
                        leading = { GlyphCircle(categoryIcon(category?.icon), category?.tint ?: parseColor(null)) }
                    ) { overlays.show { RepeatSheet(vm, prefs, r) } }
                }
            }
        }
    }
}

@Composable
private fun RepeatSheet(vm: AppViewModel, prefs: Prefs, rule: Recurring?) {
    val overlays = LocalOverlays.current
    val ask = LocalAskNotices.current
    var type by remember { mutableStateOf(rule?.type ?: TxType.EXPENSE) }
    var name by remember { mutableStateOf(rule?.description.orEmpty()) }
    var amount by remember { mutableStateOf(rule?.amount?.stripTrailingZeros()?.toPlainString().orEmpty()) }
    var currency by remember { mutableStateOf(rule?.currency ?: prefs.defaultCurrency) }
    var every by remember { mutableStateOf(rule?.every ?: RepeatEvery.MONTHLY) }
    var start by remember { mutableStateOf(rule?.next ?: LocalDate.now()) }
    val kind = if (type == TxType.EXPENSE) "EXPENSE" else "INCOME"
    val quick by vm.quickLabels.collectAsStateWithLifecycle()
    val parsed = Money.parse(amount)
    val books by vm.books.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf(rule?.accountId) }
    val account = picked ?: vm.lastAccount(type)

    fun build(paused: Boolean): Recurring {
        val changed = rule == null || start != rule.next || every != rule.every
        val first = if (changed) start else rule!!.start
        val from = if (changed) start else rule!!.next
        val fallback = if (type == TxType.INCOME) DefaultCatalog.DEFAULT_INCOME_CATEGORY else DefaultCatalog.DEFAULT_EXPENSE_CATEGORY
        val category = if (rule != null && rule.description == name.trim() && rule.type == type) rule.categoryId else vm.categoryFor(name, kind) ?: fallback
        return Recurring(
            rule?.id ?: UUID.randomUUID().toString(), type, parsed!!, currency, name.trim(), category, every, first,
            RecurringEngine.firstOnOrAfter(first, every, maxOf(from, LocalDate.now())), paused, account
        )
    }

    FormSheet(if (rule == null) "New repeating entry" else "Repeating entry", name.isNotBlank() && parsed != null, onSave = {
        vm.saveRecurring(build(false))
        overlays.dismiss()
        ask()
    }) {
        Segmented(listOf("Expense", "Income"), if (type == TxType.EXPENSE) 0 else 1) { type = if (it == 0) TxType.EXPENSE else TxType.INCOME }
        FormGroup {
            FieldRow("Name", name, { name = it }, placeholder = if (type == TxType.EXPENSE) "Internet" else "Salary")
            FieldRow("Amount", amount, { amount = it }, divider = true, number = true, placeholder = "0", suffix = currency, error = amountError(amount))
            DateRow(if (rule == null) "Starts" else "Next", start, divider = true, optional = false) { if (it != null) start = it }
        }
        if (rule == null && name.isBlank()) quick[kind].orEmpty().let { labels ->
            if (labels.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(labels, key = { it }) { l -> Choice(l, false) { name = l } } }
        }
        CurrencySegment(currency) { currency = it }
        Segmented(listOf("Daily", "Weekly", "Monthly", "Yearly"), every.ordinal) { every = RepeatEvery.entries[it] }
        AccountChoice("Account", books?.openAccounts.orEmpty(), account) { picked = it }
        if (rule != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Box(Modifier.height(44.dp).tap(parsed != null && name.isNotBlank()) {
                vm.saveRecurring(build(!rule.paused))
                overlays.dismiss()
            }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text(if (rule.paused) "Resume" else "Pause", color = colors.accent) }
            Box(Modifier.height(44.dp).tap {
                vm.deleteRecurring(rule.id)
                overlays.dismiss()
                overlays.toast("Deleted") { vm.saveRecurring(rule) }
            }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text("Delete", color = colors.negative) }
        }
    }
}

@Composable
fun NoticesScreen(vm: AppViewModel, prefs: Prefs, onBack: () -> Unit) {
    val context = LocalContext.current
    val ask = LocalAskNotices.current
    var allowed by remember { mutableStateOf(vm.app.notices.allowed) }
    var asked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        allowed = vm.app.notices.allowed
        onPauseOrDispose { }
    }
    Page("Notifications", onBack = onBack) {
        if (!allowed) item(key = "off") {
            Group(Modifier.padding(bottom = 20.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Notifications are off", style = Type.headline)
                    Text("Turn them on so the app can remind you.", color = colors.dim)
                    PrimaryButton("Turn on", Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        if (asked || android.os.Build.VERSION.SDK_INT < 33) context.startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        ) else ask()
                        asked = true
                    }
                }
            }
        }
        item(key = "kinds") {
            Group {
                SwitchRow("Debt reminders", prefs.remindDebts, subtitle = "Day before, due day, then weekly") { on -> vm.edit { setRemindDebts(on) } }
                SwitchRow("Repeating entries", prefs.remindRepeats, divider = true, subtitle = "When one is recorded") { on -> vm.edit { setRemindRepeats(on) } }
                SwitchRow("Budget alerts", prefs.remindBudgets, divider = true, subtitle = "At 90% and over the limit") { on -> vm.edit { setRemindBudgets(on) } }
            }
        }
        item(key = "daily") {
            Column(Modifier.padding(top = 20.dp)) {
                Group {
                    SwitchRow("Daily reminder", prefs.remindDaily, subtitle = "Only if you added nothing that day") { on ->
                        vm.edit { setRemindDaily(on) }
                        if (on && !allowed) ask()
                    }
                    if (prefs.remindDaily) ListRow("Time", divider = true, dividerInset = 16.dp, minHeight = 56.dp, titleStyle = Type.body, trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphButton(R.drawable.ic_chevron_back_outline, "Earlier", size = 20.dp, mirror = true) { vm.edit { setDailyHour((prefs.dailyHour + 23) % 24) } }
                            RawText("%02d:00".format(java.util.Locale.ROOT, prefs.dailyHour), style = Type.bodyStrong, color = colors.accent)
                            GlyphButton(R.drawable.ic_chevron_forward_outline, "Later", size = 20.dp, mirror = true) { vm.edit { setDailyHour((prefs.dailyHour + 1) % 24) } }
                        }
                    })
                }
                Text("Android may deliver reminders a little late to save battery.", style = Type.small, color = colors.dim, modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp))
            }
        }
    }
}
