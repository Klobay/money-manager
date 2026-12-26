package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.data.SaveResult
import app.moneymanager.domain.Debt
import app.moneymanager.domain.DebtDirection
import app.moneymanager.domain.DebtEngine
import app.moneymanager.domain.DebtStatus
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.ui.DebtRow
import app.moneymanager.ui.ManageViewModel
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.launch

private enum class DebtFilter(val label: String) { ACTIVE("Active"), OVERDUE("Overdue"), PAID("Paid"), I_OWE("I owe"), OWED("Owed to me"), ARCHIVED("Archived") }

@Composable
fun DebtsScreen(vm: ManageViewModel) {
    val rows by vm.debts.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(DebtFilter.ACTIVE) }
    var creating by remember { mutableStateOf(false) }
    var repaying by remember { mutableStateOf<DebtRow?>(null) }
    val shown = rows.filter {
        when (filter) {
            DebtFilter.ACTIVE -> !it.debt.archived && it.summary.status != DebtStatus.PAID
            DebtFilter.OVERDUE -> !it.debt.archived && it.summary.status == DebtStatus.OVERDUE
            DebtFilter.PAID -> !it.debt.archived && it.summary.status == DebtStatus.PAID
            DebtFilter.I_OWE -> !it.debt.archived && it.debt.direction == DebtDirection.I_OWE
            DebtFilter.OWED -> !it.debt.archived && it.debt.direction == DebtDirection.OWED_TO_ME
            DebtFilter.ARCHIVED -> it.debt.archived
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ActionButton("New debt", Icons.Outlined.Add, onClick = { creating = true }) }
        item {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DebtFilter.entries.toList()) { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) }) }
            }
        }
        if (shown.isEmpty()) item {
            EmptyState(
                Icons.Outlined.SwapHoriz,
                if (rows.isEmpty()) "No debts yet" else "Nothing in this filter",
                if (rows.isEmpty()) "Record money you owe or money others owe you, then log each repayment." else null
            )
        }
        items(shown, key = { it.debt.id }) { row -> DebtCard(row, Modifier, onRepay = { repaying = row }, onArchive = { vm.archiveDebt(row.debt.id, !row.debt.archived) }, onDelete = { vm.deleteDebt(row.debt.id) }) }
    }
    if (creating) CreateDebtDialog(vm) { creating = false }
    repaying?.let { RepayDialog(vm, it) { repaying = null } }
}

@Composable
private fun DebtCard(row: DebtRow, modifier: Modifier, onRepay: () -> Unit, onArchive: () -> Unit, onDelete: () -> Unit) {
    val d = row.debt
    val s = row.summary
    var expanded by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) ConfirmDialog(
        "Delete debt?", "This permanently deletes the debt and all its repayments.",
        onConfirm = { onDelete(); confirmDelete = false }, onDismiss = { confirmDelete = false }
    )
    SurfaceCard(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Avatar(row.personName ?: "?")
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(row.personName ?: "Unknown person", style = MaterialTheme.typography.titleMedium)
                Text(if (d.direction == DebtDirection.I_OWE) "I owe" else "Owed to me", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusLabel(s.status.pretty(), s.status == DebtStatus.OVERDUE)
        }
        LabeledAmount("Remaining", Money.format(s.outstanding, d.currency))
        AppProgress(progress = if (s.original.signum() == 0) 0f else (s.repaid.divide(s.original, 4, java.math.RoundingMode.HALF_UP).toFloat()))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LabeledAmount("Original", Money.format(s.original, d.currency))
            LabeledAmount("Repaid", Money.format(s.repaid, d.currency))
        }
        d.dueDate?.let { Text("Due $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (d.description.isNotBlank()) Text(d.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.status != DebtStatus.PAID && !d.archived) Button(onClick = onRepay) { Text(if (d.direction == DebtDirection.I_OWE) "Repay" else "Received") }
            OutlinedButton(onClick = { expanded = !expanded }) { Text("History (${row.repayments.size})") }
            TextButton(onClick = onArchive) { Text(if (d.archived) "Restore" else "Archive") }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
        }
        if (expanded) row.repayments.forEach { t ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${t.date}${if (t.description.isNotBlank()) " · ${t.description}" else ""}", style = MaterialTheme.typography.bodySmall)
                Text(Money.format(t.amount, t.currency), style = app.moneymanager.ui.theme.AmountMedium)
            }
        }
    }
}

@Composable
private fun CreateDebtDialog(vm: ManageViewModel, onClose: () -> Unit) {
    val id = remember { UUID.randomUUID().toString() }
    val principalId = remember { UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()
    val peopleList by vm.people.collectAsStateWithLifecycle()
    var person by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("DZD") }
    var direction by remember { mutableStateOf(DebtDirection.I_OWE) }
    var due by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val parsed = Money.parse(amount)
    val dueOk = due.isBlank() || parseDate(due) != null
    FormDialog("New debt", canSave = person.isNotBlank() && parsed != null && dueOk, onDismiss = onClose, onSave = {
        scope.launch {
            val personId = vm.personIdFor(person)
            vm.createDebt(Debt(id, personId, direction, parsed!!, currency, LocalDate.now(), parseDate(due), reason.trim()), principalId)
            onClose()
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(direction == DebtDirection.I_OWE, { direction = DebtDirection.I_OWE }, { Text("I owe") })
            FilterChip(direction == DebtDirection.OWED_TO_ME, { direction = DebtDirection.OWED_TO_ME }, { Text("Owed to me") })
        }
        PersonPicker(person, { person = it }, peopleList.map { it.person }, optional = false)
        AmountField(amount, { amount = it }, currency)
        CurrencyChips(currency) { currency = it }
        DateField(due, { due = it }, "Due date (optional)")
        OutlinedTextField(reason, { reason = it }, label = { Text("Reason") })
    }
}

@Composable
private fun RepayDialog(vm: ManageViewModel, row: DebtRow, onClose: () -> Unit) {
    val id = remember { UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var overpay by remember { mutableStateOf(false) }
    val parsed = Money.parse(amount)
    FormDialog(
        "Record repayment", canSave = parsed != null, onDismiss = onClose,
        saveLabel = if (overpay) "Record anyway" else "Save",
        onSave = {
            scope.launch {
                val tx = Transaction(
                    id, DebtEngine.repaymentType(row.debt.direction), parsed!!, row.debt.currency, LocalDateTime.now(),
                    note.trim(), personId = row.debt.personId, debtId = row.debt.id
                )
                when (val r = vm.repay(tx, overpay)) {
                    is SaveResult.Saved, is SaveResult.Duplicate -> onClose()
                    is SaveResult.Rejected -> { error = r.reason; overpay = r.reason.startsWith("This is more") }
                    else -> Unit
                }
            }
        }
    ) {
        Text("Remaining: ${Money.format(row.summary.outstanding, row.debt.currency)}", style = MaterialTheme.typography.labelLarge)
        AmountField(amount, { amount = it; overpay = false; error = null }, row.debt.currency)
        OutlinedTextField(note, { note = it }, label = { Text("Note") }, singleLine = true)
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
