package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.data.Prefs
import app.moneymanager.domain.*
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.DebtView
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import androidx.compose.material3.Text as RawText

private fun DebtView.fraction(): Float = if (summary.original.signum() == 0) 0f else (summary.repaid.toDouble() / summary.original.toDouble()).toFloat()

@Composable
fun DebtView.dueText(): String =
    debt.dueDate?.let { "${tr(if (summary.status == DebtStatus.OVERDUE) "Overdue" else "Due")} ${dayLabel(it)}" } ?: tr("No due date")

@Composable
fun DebtsScreen(vm: AppViewModel, prefs: Prefs, onBack: (() -> Unit)?) {
    val state by vm.debts.collectAsStateWithLifecycle()
    val people by vm.people.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    Page("Debts", onBack = onBack, trailing = {
        GlyphButton(R.drawable.ic_add_outline, "New debt", size = 30.dp) { overlays.show { NewDebtSheet(vm, prefs, people.orEmpty().map { it.person.name }) } }
    }) {
        val all = state ?: return@Page
        if (all.isEmpty()) item(key = "none") { EmptyNote("No debts yet", "Record money you owe or money others owe you, then log each repayment.") }
        val open = all.filter { !it.debt.archived && it.summary.status != DebtStatus.PAID }
        section(vm, "I owe", open.filter { it.debt.direction == DebtDirection.I_OWE }, 4)
        section(vm, "Owed to me", open.filter { it.debt.direction == DebtDirection.OWED_TO_ME }, 30)
        section(vm, "Settled", all.filter { it.debt.archived || it.summary.status == DebtStatus.PAID }, 30)
    }
}

private fun LazyListScope.section(vm: AppViewModel, title: String, items: List<DebtView>, top: Int) {
    if (items.isEmpty()) return
    item(key = title) {
        val overlays = LocalOverlays.current
        val settled = title == "Settled"
        Column {
            SectionTitle(title, top = top.dp) {
                if (!settled) {
                    val totals = Money.total(items.map { it.debt.currency to it.summary.outstanding })
                    val parts = ArrayList<String>()
                    for ((currency, value) in totals) parts.add(fullMoney(value, currency))
                    RawText(parts.joinToString("  "), style = Type.headline, color = if (items.first().debt.direction == DebtDirection.I_OWE) colors.negative else colors.positive)
                }
            }
            Group {
                items.forEachIndexed { i, d ->
                    val name = d.personName ?: tr("Unknown person")
                    ListRow(
                        name, subtitle = d.debt.dueDate?.let { d.dueText() } ?: d.debt.description.ifBlank { tr("No due date") },
                        value = shortMoney(if (settled) d.summary.original else d.summary.outstanding, d.debt.currency),
                        valueColor = if (d.summary.status == DebtStatus.OVERDUE) colors.negative else if (settled) colors.dim else colors.ink,
                        valueStyle = Type.bodyStrong, titleStyle = Type.bodyStrong, divider = i > 0, minHeight = 68.dp, translateTitle = false,
                        dividerInset = 76.dp, leading = { FaceRing(name, d.person?.avatar, d.fraction()) }
                    ) { overlays.show { DebtSheet(vm, d.debt.id) } }
                }
            }
        }
    }
}

@Composable
fun DebtSheet(vm: AppViewModel, id: String) {
    val all by vm.debts.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val view = all?.firstOrNull { it.debt.id == id } ?: return
    val debt = view.debt
    val owe = debt.direction == DebtDirection.I_OWE
    var amount by remember { mutableStateOf("") }
    val parsed = Money.parse(amount)
    val name = view.personName ?: tr("Unknown person")
    val settled = view.summary.status == DebtStatus.PAID
    Column {
        SheetHeader(if (owe) "I owe" else "Owed to me", trailing = {
            GlyphButton(R.drawable.ic_ellipsis_horizontal_circle_outline, "More", size = 26.dp) {
                overlays.show {
                    ActionList(name, listOf(
                        SheetAction(if (debt.archived) "Restore" else "Archive", R.drawable.ic_archive) { vm.archiveDebt(id, !debt.archived) },
                        SheetAction("Delete", R.drawable.ic_trash_outline, destructive = true) {
                            overlays.confirm("Delete debt?", "This permanently deletes the debt and all its repayments.") { vm.deleteDebt(id) }
                        }
                    ))
                }
            }
        }) { overlays.dismiss() }
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Ring(view.fraction(), hueFor(name), 172.dp, 16.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val shown = fullMoney(view.summary.outstanding, debt.currency)
                    RawText(shown, style = Type.figure.fit(shown, 8), maxLines = 1)
                    Text("left of ${fullMoney(view.summary.original, debt.currency)}", style = Type.small, color = colors.dim)
                }
            }
            RawText(name, style = Type.title, modifier = Modifier.padding(top = 14.dp), textAlign = TextAlign.Center)
            if (debt.description.isNotBlank()) RawText(debt.description, style = Type.body, color = colors.dim, textAlign = TextAlign.Center)
            if (!settled && !debt.archived) Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormGroup { FieldRow(if (owe) "I paid back" else "I got back", amount, { amount = it }, number = true, placeholder = "0", suffix = debt.currency, error = amountError(amount)) }
                if (parsed != null && parsed > view.summary.outstanding) Text("This is more than the outstanding ${fullMoney(view.summary.outstanding, debt.currency)}", style = Type.small, color = colors.negative)
                PrimaryButton("Save", Modifier.fillMaxWidth(), enabled = parsed != null) {
                    val tx = Transaction(UUID.randomUUID().toString(), DebtEngine.repaymentType(debt.direction), parsed!!, debt.currency, LocalDateTime.now(), personId = debt.personId, debtId = id)
                    vm.repay(tx)
                    amount = ""
                    overlays.toast("Saved") { vm.remove(tx) }
                }
            }
            if (view.repayments.isNotEmpty()) {
                SectionTitle("History", top = 22.dp)
                FormGroup {
                    view.repayments.forEachIndexed { i, t ->
                        ListRow(dayLabel(t.date), value = signedMoney(t.amount, owe, t.currency), valueColor = if (owe) colors.negative else colors.positive, divider = i > 0, dividerInset = 16.dp, minHeight = 50.dp, translateTitle = false)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun NewDebtSheet(vm: AppViewModel, prefs: Prefs, people: List<String>) {
    val overlays = LocalOverlays.current
    var owe by remember { mutableStateOf(true) }
    var person by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(prefs.defaultCurrency) }
    var due by remember { mutableStateOf<LocalDate?>(null) }
    var reason by remember { mutableStateOf("") }
    val parsed = Money.parse(amount)
    val ask = LocalAskNotices.current
    FormSheet("New debt", person.isNotBlank() && parsed != null, onSave = {
        val direction = if (owe) DebtDirection.I_OWE else DebtDirection.OWED_TO_ME
        vm.createDebt(Debt(UUID.randomUUID().toString(), null, direction, parsed!!, currency, LocalDate.now(), due, reason.trim()), person, UUID.randomUUID().toString())
        overlays.dismiss()
        if (due != null) ask()
    }) {
        Segmented(listOf("I owe", "Owed to me"), if (owe) 0 else 1) { owe = it == 0 }
        FormGroup {
            FieldRow("Amount", amount, { amount = it }, number = true, placeholder = "0", suffix = currency, error = amountError(amount))
            FieldRow("Reason", reason, { reason = it }, divider = true)
            DateRow("Due date", due, divider = true) { due = it }
        }
        CurrencySegment(currency) { currency = it }
        PersonField(person, { person = it }, people)
    }
}
