package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.moneymanager.domain.Allocation
import app.moneymanager.domain.AllocationKind
import app.moneymanager.domain.Money
import app.moneymanager.ui.HomeViewModel
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun CreateAllocationScreen(vm: HomeViewModel, onDone: () -> Unit) {
    val id = remember { UUID.randomUUID().toString() }
    val scope = rememberCoroutineScope()
    val people by vm.people.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("DZD") }
    var person by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(AllocationKind.ENTRUSTED) }
    var notes by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val parsed = Money.parse(amount)

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SurfaceCard {
            OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(
                amount, { amount = it }, label = { Text("Amount") }, suffix = { Text(currency) },
                isError = amount.isNotBlank() && parsed == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Money.SUPPORTED.forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
            }
            PersonPicker(person, { person = it }, people)
        }
        SurfaceCard {
            KindPickerField(kind, { kind = it })
            OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        }
        Button(
            enabled = title.isNotBlank() && parsed != null && !saving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                saving = true
                scope.launch {
                    vm.createAllocation(Allocation(id, title.trim(), parsed!!, currency, LocalDateTime.now(), null, kind, notes = notes.trim()), person)
                    onDone()
                }
            }
        ) { Text("Save", style = androidx.compose.material3.MaterialTheme.typography.labelLarge) }
    }
}
