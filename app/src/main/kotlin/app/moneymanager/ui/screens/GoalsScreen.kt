package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.Button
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
import app.moneymanager.domain.Goal
import app.moneymanager.domain.GoalStatus
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxType
import app.moneymanager.ui.GoalRow
import app.moneymanager.ui.ManageViewModel
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun GoalsScreen(vm: ManageViewModel) {
    val rows by vm.goals.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf<Pair<GoalRow, Boolean>?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ActionButton("New goal", Icons.Outlined.Add, onClick = { creating = true }) }
        if (rows.isEmpty()) item {
            EmptyState(
                Icons.Outlined.Savings,
                "No savings goals yet",
                "Contributions are earmarked from your balance, not counted as expenses."
            )
        }
        items(rows, key = { it.goal.id }) { r ->
            val g = r.goal
            val p = r.progress
            SurfaceCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    StatusLabel(g.status.pretty())
                }
                LabeledAmount("Saved", Money.format(p.saved, g.currency))
                AppProgress(progress = p.percent.toFloat() / 100f)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LabeledAmount("Target", Money.format(g.target, g.currency))
                    LabeledAmount("Needed", Money.format(p.remaining, g.currency))
                }
                Text("${p.percent.toPlainString()}%${g.targetDate?.let { " · by $it" } ?: ""}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                p.suggestedMonthly?.let { Text("Save about ${Money.format(it, g.currency)} / month or ${Money.format(p.suggestedDaily!!, g.currency)} / day", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (g.status == GoalStatus.ACTIVE) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { moving = r to true }, modifier = Modifier.weight(1f)) { Text("Add") }
                        OutlinedButton(onClick = { moving = r to false }, modifier = Modifier.weight(1f)) { Text("Withdraw") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (g.status) {
                        GoalStatus.ACTIVE -> {
                            TextButton(onClick = { vm.saveGoal(g.copy(status = GoalStatus.PAUSED)) }) { Text("Pause") }
                            TextButton(onClick = { vm.saveGoal(g.copy(status = GoalStatus.COMPLETED)) }) { Text("Complete") }
                        }
                        GoalStatus.PAUSED -> TextButton(onClick = { vm.saveGoal(g.copy(status = GoalStatus.ACTIVE)) }) { Text("Resume") }
                        else -> TextButton(onClick = { vm.saveGoal(g.copy(status = GoalStatus.ACTIVE)) }) { Text("Reopen") }
                    }
                    if (g.status != GoalStatus.ARCHIVED) TextButton(onClick = { vm.saveGoal(g.copy(status = GoalStatus.ARCHIVED)) }) { Text("Archive") }
                    TextButton(onClick = { vm.deleteGoal(g.id) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                r.history.take(5).forEach { t ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${t.date} · ${if (t.type == TxType.GOAL_CONTRIBUTION) "added" else "withdrawn"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.format(t.amount, t.currency), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (creating) CreateGoalDialog(vm) { creating = false }
    moving?.let { (row, adding) -> GoalMoveDialog(vm, row, adding) { moving = null } }
}

@Composable
private fun CreateGoalDialog(vm: ManageViewModel, onClose: () -> Unit) {
    val id = remember { UUID.randomUUID().toString() }
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("DZD") }
    var date by remember { mutableStateOf("") }
    val parsed = Money.parse(target)
    FormDialog("New goal", canSave = name.isNotBlank() && parsed != null && (date.isBlank() || parseDate(date) != null), onDismiss = onClose, onSave = {
        vm.saveGoal(Goal(id, name.trim(), parsed!!, currency, parseDate(date)))
        onClose()
    }) {
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
        AmountField(target, { target = it }, currency, "Target")
        CurrencyChips(currency) { currency = it }
        DateField(date, { date = it }, "Target date (optional)")
    }
}

@Composable
private fun GoalMoveDialog(vm: ManageViewModel, row: GoalRow, adding: Boolean, onClose: () -> Unit) {
    val id = remember { UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf("") }
    val parsed = Money.parse(amount)
    val tooMuch = !adding && parsed != null && parsed > row.progress.saved
    FormDialog(if (adding) "Add to ${row.goal.name}" else "Withdraw from ${row.goal.name}", canSave = parsed != null && !tooMuch, onDismiss = onClose, onSave = {
        scope.launch {
            vm.goalTx(Transaction(id, if (adding) TxType.GOAL_CONTRIBUTION else TxType.GOAL_WITHDRAWAL, parsed!!, row.goal.currency, LocalDateTime.now(), goalId = row.goal.id))
            onClose()
        }
    }) {
        AmountField(amount, { amount = it }, row.goal.currency)
        if (tooMuch) Text("You only have ${Money.format(row.progress.saved, row.goal.currency)} saved here.", color = MaterialTheme.colorScheme.error)
    }
}
