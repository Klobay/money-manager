package app.moneymanager.ui.screens

import app.moneymanager.domain.AllocationStatus
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.data.SaveResult
import app.moneymanager.domain.Allocation
import app.moneymanager.domain.AllocationSummary
import app.moneymanager.domain.CloseOutOption
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxType
import app.moneymanager.domain.signedAmount
import app.moneymanager.ui.AllocationDetailViewModel
import app.moneymanager.ui.theme.AmountLarge
import app.moneymanager.ui.theme.AmountMedium
import app.moneymanager.ui.theme.positiveColor
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.launch

private enum class Dialog { NONE, EXPENSE, FUNDING, COMPLETE, DELETE }

@Composable
fun AllocationDetailScreen(vm: AllocationDetailViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editingAllocation by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<app.moneymanager.domain.Transaction?>(null) }
    val people by vm.people.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf(Dialog.NONE) }
    val item = state.item
    if (item == null) {
        if (state.loaded) LaunchedEffect(Unit) { onBack() }
        return
    }
    val a = item.allocation
    val s = item.summary

    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            HeroCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(a.title, style = MaterialTheme.typography.titleLarge, color = OnHero, modifier = Modifier.weight(1f))
                    IconButton(onClick = { editingAllocation = true }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = OnHero) }
                }
                Text("Remaining", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                Text(Money.format(s.remaining, a.currency), style = AmountLarge, color = if (s.isOverspent) Color(0xFFFECACA) else OnHero)
                AppProgress(
                    progress = if (a.status == AllocationStatus.COMPLETED) 1f else s.spentPercent.toFloat() / 100f,
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = if (s.isOverspent) Color(0xFFFCA5A5) else Color.White,
                    trackColor = Color.White.copy(alpha = 0.25f)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Original", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                        Text(Money.format(s.original, a.currency), style = AmountMedium, color = OnHero)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Spent", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                        Text(Money.format(s.spent, a.currency), style = AmountMedium, color = OnHero)
                    }
                }
                Text((if (a.status == AllocationStatus.COMPLETED) "Completed" else "${s.spentPercent.toPlainString()}% spent") + " · received ${a.receivedAt.toLocalDate()}", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                if (s.additionalFunding.signum() > 0) Text("Additional funding: ${Money.format(s.additionalFunding, a.currency)}", style = MaterialTheme.typography.labelMedium, color = OnHeroMuted)
                if (s.isOverspent) Text("Overspent by ${Money.format(s.remaining.abs(), a.currency)}", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFECACA))
                if (a.notes.isNotBlank()) Text(a.notes, style = MaterialTheme.typography.bodyMedium, color = OnHeroMuted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = { dialog = Dialog.DELETE }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete allocation", tint = OnHero)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { dialog = Dialog.EXPENSE }, modifier = Modifier.weight(1f).height(48.dp)) { BtnLabel(Icons.Outlined.ArrowUpward, "Add expense") }
                    OutlinedButton(onClick = { dialog = Dialog.FUNDING }, modifier = Modifier.weight(1f).height(48.dp)) { BtnLabel(Icons.Outlined.Add, "Add money") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { dialog = Dialog.COMPLETE }, modifier = Modifier.weight(1f).height(48.dp)) { BtnLabel(Icons.Outlined.CheckCircle, "Complete") }
                    if (a.status == AllocationStatus.ARCHIVED) {
                        OutlinedButton(onClick = { vm.restore() }, modifier = Modifier.weight(1f).height(48.dp)) { BtnLabel(Icons.Outlined.Unarchive, "Restore") }
                    } else {
                        OutlinedButton(onClick = { vm.archive(); onBack() }, modifier = Modifier.weight(1f).height(48.dp)) { BtnLabel(Icons.Outlined.Archive, "Archive") }
                    }
                }
            }
        }
        item { SectionHeader("History") }
        items(state.transactions, key = { it.id }) { t ->
            val signed = t.signedAmount()
            val positive = signed.signum() > 0
            SurfaceCard(onClick = { editingTx = t }, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        if (positive) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                        if (positive) positiveColor() else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.description.ifBlank { t.type.pretty() }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.dateTime.toLocalDate().toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Money.formatSigned(signed, t.currency), style = AmountMedium, color = if (positive) positiveColor() else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }

    if (editingAllocation) EditAllocationDialog(
        a, people.firstOrNull { it.id == a.personId }?.name ?: "", people,
        onSave = { alloc, name -> vm.updateAllocation(alloc, name) }, onClose = { editingAllocation = false }
    )
    editingTx?.let { tx0 ->
        if (tx0.type in EditableTypes) TransactionEditDialog(
            tx0, emptyList(), onSave = { vm.updateTransaction(it) }, onDelete = { vm.deleteTransaction(tx0.id) }, onClose = { editingTx = null }
        ) else editingTx = null
    }
    when (dialog) {
        Dialog.EXPENSE -> AmountDialog("Add expense", a, s, TxType.EXPENSE, vm, { dialog = Dialog.NONE })
        Dialog.FUNDING -> AmountDialog("Add money", a, s, TxType.ALLOCATION_FUNDING, vm, { dialog = Dialog.NONE })
        Dialog.COMPLETE -> CompleteDialog(s, a, state.others, vm, onCompleted = onBack) { dialog = Dialog.NONE }
        Dialog.DELETE -> AlertDialog(
            onDismissRequest = { dialog = Dialog.NONE },
            title = { Text("Delete allocation?") },
            text = { Text("This permanently deletes the allocation and all ${state.transactions.size} transactions linked to it. Consider archiving instead.") },
            confirmButton = { TextButton(onClick = { vm.delete(); dialog = Dialog.NONE }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { dialog = Dialog.NONE }) { Text("Cancel") } }
        )
        Dialog.NONE -> Unit
    }
}

@Composable
private fun AmountDialog(title: String, a: Allocation, s: AllocationSummary, type: TxType, vm: AllocationDetailViewModel, onClose: () -> Unit) {
    val id = remember { UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var overspend by remember { mutableStateOf<SaveResult.NeedsOverspendConfirmation?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val parsed = Money.parse(amount)

    fun build() = Transaction(id, type, parsed!!, a.currency, LocalDateTime.now(), description.trim(), allocationId = a.id, personId = a.personId)

    fun save(confirm: Boolean) = scope.launch {
        val result = if (type == TxType.EXPENSE) vm.addExpense(build(), confirm) else vm.addFunding(build())
        when (result) {
            is SaveResult.Saved, is SaveResult.Duplicate -> onClose()
            is SaveResult.NeedsOverspendConfirmation -> overspend = result
            is SaveResult.Rejected -> error = result.reason
        }
    }

    overspend?.let { o ->
        AlertDialog(
            onDismissRequest = { overspend = null },
            title = { Text("This exceeds the remaining balance") },
            text = { Text("Remaining: ${Money.format(o.check.remainingBefore, a.currency)}. This expense is ${Money.format(o.check.shortfall, a.currency)} more. Record it anyway and allow a negative balance?") },
            confirmButton = { TextButton(onClick = { overspend = null; save(true) }) { Text("Record anyway") } },
            dismissButton = { TextButton(onClick = { overspend = null }) { Text("Go back") } }
        )
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Remaining: ${Money.format(s.remaining, a.currency)}", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    amount, { amount = it }, label = { Text("Amount") }, suffix = { Text(a.currency) },
                    isError = amount.isNotBlank() && parsed == null, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                DescriptionField(description, { description = it }, Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(enabled = parsed != null, onClick = { save(false) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun CompleteDialog(s: AllocationSummary, a: Allocation, others: List<Allocation>, vm: AllocationDetailViewModel, onCompleted: () -> Unit, onClose: () -> Unit) {
    val left = s.remaining
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Complete allocation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (left.signum() > 0) "${Money.format(left, a.currency)} is still unspent." else "Nothing left to settle.")
                if (left.signum() > 0) {
                    TextButton(onClick = { vm.complete(CloseOutOption.RETURN_TO_OWNER, null); onClose(); onCompleted() }) { Text("Return it to the owner") }
                    others.filter { it.currency == a.currency }.forEach { o ->
                        TextButton(onClick = { vm.complete(CloseOutOption.TRANSFER_TO_ALLOCATION, o.id); onClose(); onCompleted() }) { Text("Move to ${o.title}") }
                    }
                }
                TextButton(onClick = { vm.complete(CloseOutOption.KEEP_REMAINING, null); onClose(); onCompleted() }) { Text("Just mark completed") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } }
    )
}

@Composable
private fun BtnLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(text, maxLines = 1)
}
