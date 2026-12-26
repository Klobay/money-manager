package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.MoneyManagerApp
import app.moneymanager.domain.DefaultCatalog
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxType
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun QuickEntryScreen(type: TxType, onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val scope = rememberCoroutineScope()
    val id = remember { UUID.randomUUID().toString() }
    val kind = if (type == TxType.INCOME) "INCOME" else "EXPENSE"
    val categories by app.repository.categories.collectAsStateWithLifecycle(emptyList())
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("DZD") }
    var category by remember { mutableStateOf(if (type == TxType.INCOME) DefaultCatalog.DEFAULT_INCOME_CATEGORY else DefaultCatalog.DEFAULT_EXPENSE_CATEGORY) }
    var saving by remember { mutableStateOf(false) }
    val parsed = Money.parse(amount)

    LaunchedEffect(Unit) { currency = app.settings.defaultCurrency.first() }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SurfaceCard {
            Text("Amount", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                amount, { amount = it }, placeholder = { Text("0") }, suffix = { Text(currency) },
                textStyle = app.moneymanager.ui.theme.AmountTitle,
                isError = amount.isNotBlank() && parsed == null, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Money.SUPPORTED.forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
            }
        }
        SurfaceCard {
            DescriptionField(description, { description = it }, Modifier.fillMaxWidth())
            CategoryPickerField(categories.filter { it.kind == kind }, category, { category = it })
        }
        Button(
            enabled = parsed != null && !saving, modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                saving = true
                scope.launch {
                    app.repository.addTransaction(Transaction(id, type, parsed!!, currency, LocalDateTime.now(), description.trim(), categoryId = category))
                    onDone()
                }
            }
        ) { Text("Save", style = MaterialTheme.typography.labelLarge) }
    }
}
