package app.moneymanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.domain.*
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import app.moneymanager.ui.theme.over
import java.math.BigDecimal
import androidx.compose.material3.Text as RawText

@Composable
fun AllocationScreen(vm: AppViewModel, id: String, onBack: () -> Unit) {
    val books by vm.books.collectAsStateWithLifecycle()
    val loadedPrefs by vm.prefs.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val current = books
    val prefs = loadedPrefs
    val allocation = current?.allocationsById?.get(id)
    if (current == null || prefs == null || allocation == null) {
        Box(Modifier.fillMaxSize().background(colors.background))
        if (current != null && allocation == null) LaunchedEffect(Unit) { onBack() }
        return
    }
    val summary = current.summaries.getValue(id)
    val person = allocation.personId?.let { current.peopleById[it]?.name }
    val hue = hueFor(person ?: id)
    val history = remember(current, id) { current.transactions.filter { it.allocationId == id } }
    val total = summary.totalFunded
    val left = summary.remaining
    val archived = allocation.status == AllocationStatus.ARCHIVED

    Page(
        allocation.title, onBack = onBack, translateTitle = false,
        washFirst = hue.over(Color.Black, 0.5f).copy(alpha = if (colors.dark) 0.62f else 0.16f), washSecond = hue.over(Color.Black, 0.25f).copy(alpha = if (colors.dark) 0.5f else 0.08f),
        trailing = {
            GlyphButton(R.drawable.ic_ellipsis_horizontal_circle_outline, "More", size = 28.dp) {
                overlays.show {
                    ActionList(allocation.title, buildList {
                        add(SheetAction("Edit", R.drawable.ic_create_outline) { overlays.show { EditAllocationSheet(vm, allocation, person.orEmpty(), current.people.map { it.name }) } })
                        if (allocation.status != AllocationStatus.COMPLETED && !archived) add(SheetAction("Complete", R.drawable.ic_checkmark_circle) {
                            if (left.signum() <= 0) vm.complete(id, CloseOutOption.KEEP_HOLDING)
                            else overlays.show {
                                CompleteList(vm, allocation, left, current.allocations.filter { it.id != id && it.status == AllocationStatus.ACTIVE && it.currency == allocation.currency })
                            }
                        })
                        add(SheetAction(if (archived) "Restore" else "Archive", R.drawable.ic_archive) { vm.archive(id, !archived) })
                        add(SheetAction("Delete", R.drawable.ic_trash_outline, destructive = true) {
                            overlays.confirm("Delete this money?", "This permanently deletes it and all ${history.size} entries paid from it. You can archive it instead.") {
                                vm.deleteAllocation(id)
                            }
                        })
                    })
                }
            }
        }
    ) {
        item(key = "from") {
            Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (person != null) {
                    PersonFace(person, allocation.personId?.let { current.peopleById[it]?.avatar }, 28.dp, Modifier.padding(end = 2.dp))
                    Text("From $person", color = colors.dim)
                    RawText("·", color = colors.dim)
                }
                Text(dayLabel(allocation.receivedAt.toLocalDate()), color = colors.dim, translate = false)
                if (allocation.status != AllocationStatus.ACTIVE) RawText("·", color = colors.dim)
                if (allocation.status != AllocationStatus.ACTIVE) Text(if (archived) "Archived" else "Completed", color = colors.accent)
            }
        }
        item(key = "ring") {
            val fraction = if (total.signum() == 0) 0f else (left.toDouble() / total.toDouble()).toFloat()
            Box(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 22.dp), contentAlignment = Alignment.Center) {
                Ring(fraction, if (left.signum() < 0) colors.negative else hue, 230.dp, 22.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val shown = fullMoney(left, allocation.currency)
                        RollingText(shown.trimStart('\u200E'), Type.ring.fit(shown, 11), if (left.signum() < 0) colors.negative else colors.ink)
                        Text("left of ${fullMoney(total, allocation.currency)}", style = Type.small, color = colors.dim)
                    }
                }
            }
        }
        if (!archived) item(key = "actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Add expense", Modifier.weight(1f)) { overlays.show { EntrySheet(vm, prefs, EntryMode.EXPENSE, allocationId = id) } }
                SecondaryButton("Add money", Modifier.weight(1f)) { overlays.show { EntrySheet(vm, prefs, EntryMode.RECEIVED, allocationId = id) } }
            }
        }
        if (allocation.notes.isNotBlank()) item(key = "notes") { RawText(allocation.notes, style = Type.body, color = colors.dim, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp)) }
        item(key = "history") {
            SectionTitle("History") {
                if (summary.spent.signum() > 0) RawText(signedMoney(summary.spent, true, allocation.currency, full = true), style = Type.small, color = colors.negative)
            }
        }
        if (history.isEmpty()) item(key = "none") { EmptyNote("No expenses yet") }
        transactionRows("history", history, current, showOwner = false) { t -> overlays.show { EditSheet(vm, prefs, t) } }
    }
}

@Composable
private fun CompleteList(vm: AppViewModel, allocation: Allocation, left: BigDecimal, others: List<Allocation>) {
    val amount = fullMoney(left, allocation.currency)
    ActionList("Finish", buildList {
        add(SheetAction("Return it to the owner", R.drawable.ic_arrow_undo) { vm.complete(allocation.id, CloseOutOption.RETURN_TO_OWNER) })
        if (!allocation.kind.personalMoney) add(SheetAction("It's mine now", R.drawable.ic_wallet_outline) { vm.complete(allocation.id, CloseOutOption.KEEP_AS_MINE) })
        others.forEach { o -> add(SheetAction("Move to ${o.title}", R.drawable.ic_swap_horizontal_outline) { vm.complete(allocation.id, CloseOutOption.TRANSFER_TO_ALLOCATION, o.id) }) }
        add(SheetAction("I still have it", R.drawable.ic_checkmark_circle) { vm.complete(allocation.id, CloseOutOption.KEEP_HOLDING) })
    }, note = "$amount is still unspent.")
}

@Composable
private fun EditAllocationSheet(vm: AppViewModel, allocation: Allocation, personName: String, people: List<String>) {
    val overlays = LocalOverlays.current
    var title by remember { mutableStateOf(allocation.title) }
    var amount by remember { mutableStateOf(allocation.originalAmount.stripTrailingZeros().toPlainString()) }
    var person by remember { mutableStateOf(personName) }
    var notes by remember { mutableStateOf(allocation.notes) }
    var date by remember { mutableStateOf(allocation.receivedAt.toLocalDate()) }
    val parsed = Money.parse(amount)
    FormSheet("Edit money received", title.isNotBlank() && parsed != null, onSave = {
        vm.updateAllocation(
            allocation.copy(title = title.trim(), originalAmount = parsed!!, notes = notes.trim(), receivedAt = date.atTime(allocation.receivedAt.toLocalTime())), person
        )
        overlays.dismiss()
    }) {
        FormGroup {
            FieldRow("Title", title, { title = it })
            FieldRow("Amount", amount, { amount = it }, divider = true, number = true, suffix = allocation.currency, error = amountError(amount))
            FieldRow("Notes", notes, { notes = it }, divider = true)
            DateRow("Date", date, divider = true, optional = false) { if (it != null) date = it }
        }
        PersonField(person, { person = it }, people)
    }
}
