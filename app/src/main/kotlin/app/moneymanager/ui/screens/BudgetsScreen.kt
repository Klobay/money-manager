package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.domain.Budget
import app.moneymanager.domain.BudgetPeriod
import app.moneymanager.domain.DateRange
import app.moneymanager.domain.Money
import app.moneymanager.ui.ManageViewModel
import app.moneymanager.ui.theme.MoneyColors
import java.util.UUID

@Composable
fun BudgetsScreen(vm: ManageViewModel) {
    val rows by vm.budgets.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ActionButton("New budget", Icons.Outlined.Add, onClick = { creating = true }) }
        if (rows.isEmpty()) item {
            EmptyState(
                Icons.Outlined.AccountBalanceWallet,
                "No budgets yet",
                "Set a limit for a category or for all personal spending. Money held for other people is excluded by default."
            )
        }
        items(rows, key = { it.budget.id }) { r ->
            val p = r.progress
            val b = r.budget
            val over = p.remaining.signum() < 0
            val crossed = p.crossedThreshold
            val barColor = when {
                crossed != null && crossed >= 90 -> MaterialTheme.colorScheme.error
                crossed != null && crossed >= 75 -> MoneyColors.warning
                else -> MaterialTheme.colorScheme.primary
            }
            SurfaceCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(b.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Pill(r.categoryName ?: "All spending")
                }
                LabeledAmount(
                    if (over) "Over by" else "Left", Money.format(p.remaining.abs(), b.currency),
                    valueColor = if (over) MaterialTheme.colorScheme.error else Color.Unspecified
                )
                AppProgress(progress = p.percent.toFloat() / 100f, color = barColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    LabeledAmount("Limit", Money.format(p.limit, b.currency))
                    LabeledAmount("Spent", Money.format(p.spent, b.currency))
                }
                Text("${p.percent.toPlainString()}% used · ${p.daysRemaining} days left (${p.range.start} – ${p.range.end})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                crossed?.let { StatusLabel(if (it >= 100) "Budget reached" else "Passed $it% of budget", it >= 90) }
                TextButton(onClick = { vm.deleteBudget(b.id) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (creating) CreateBudgetDialog(vm) { creating = false }
}

@Composable
private fun CreateBudgetDialog(vm: ManageViewModel, onClose: () -> Unit) {
    val categories by vm.expenseCategories.collectAsStateWithLifecycle()
    val id = remember { UUID.randomUUID().toString() }
    var name by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("DZD") }
    var period by remember { mutableStateOf(BudgetPeriod.MONTHLY) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var includeEntrusted by remember { mutableStateOf(false) }
    val parsed = Money.parse(limit)
    val range = parseDate(start)?.let { s -> parseDate(end)?.takeIf { !it.isBefore(s) }?.let { DateRange(s, it) } }
    FormDialog("New budget", canSave = name.isNotBlank() && parsed != null && (period != BudgetPeriod.CUSTOM || range != null), onDismiss = onClose, onSave = {
        vm.saveBudget(Budget(id, name.trim(), categoryId, parsed!!, currency, period, if (period == BudgetPeriod.CUSTOM) range else null, includeEntrusted))
        onClose()
    }) {
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
        AmountField(limit, { limit = it }, currency, "Limit")
        CurrencyChips(currency) { currency = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BudgetPeriod.entries.forEach { p -> FilterChip(period == p, { period = p }, { Text(p.name.lowercase().replaceFirstChar { it.uppercase() }) }) }
        }
        if (period == BudgetPeriod.CUSTOM) {
            DateField(start, { start = it }, "Start")
            DateField(end, { end = it }, "End")
        }
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(categoryId == null, { categoryId = null }, { Text("All") }) }
            items(categories) { c -> FilterChip(categoryId == c.id, { categoryId = c.id }, { Text(c.name) }) }
        }
        FilterChip(includeEntrusted, { includeEntrusted = !includeEntrusted }, { Text("Include money held for others") })
    }
}
