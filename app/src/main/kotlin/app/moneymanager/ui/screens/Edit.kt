package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.ArrowDropUp
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.MoneyManagerApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.moneymanager.data.CategoryEntity
import app.moneymanager.data.PersonEntity
import app.moneymanager.domain.Allocation
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxType
import app.moneymanager.ui.i18n.Text

/** Text field with a drop-down of the quick labels. Typing freely still works. */
@Composable
fun DescriptionField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, label: String = "Description") {
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val saved by app.settings.savedDescriptions.collectAsStateWithLifecycle(emptyList())
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            trailingIcon = if (saved.isEmpty()) null else ({
                IconButton(onClick = { open = !open }) {
                    Icon(if (open) Icons.Outlined.ArrowDropUp else Icons.Outlined.ArrowDropDown, contentDescription = "Quick labels")
                }
            })
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            saved.forEach { d -> DropdownMenuItem(text = { Text(d) }, onClick = { onChange(d); open = false }) }
        }
    }
}

/** Pick an existing person or add a new one. [value] is the person's name ("" = nobody). */
@Composable
fun PersonPicker(value: String, onChange: (String) -> Unit, people: List<PersonEntity>, optional: Boolean = true) {
    var creating by remember { mutableStateOf(false) }
    Text("Person", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (optional) item(key = "none") {
            FilterChip(selected = !creating && value.isBlank(), onClick = { creating = false; onChange("") }, label = { Text("None") })
        }
        items(people, key = { it.id }) { p ->
            FilterChip(
                selected = !creating && p.name.equals(value, ignoreCase = true),
                onClick = { creating = false; onChange(p.name) },
                label = { Text(p.name) }
            )
        }
        item(key = "new") {
            FilterChip(
                selected = creating, onClick = { creating = true; onChange("") },
                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("New person") }
            )
        }
    }
    if (creating) OutlinedTextField(value, onChange, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
fun ConfirmDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit, confirmLabel: String = "Delete") {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

val EditableTypes = setOf(TxType.INCOME, TxType.EXPENSE, TxType.ALLOCATION_FUNDING)

@Composable
fun TransactionEditDialog(
    tx: Transaction,
    categories: List<CategoryEntity>,
    onSave: (Transaction) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    var amount by remember { mutableStateOf(tx.amount.toPlainString()) }
    var description by remember { mutableStateOf(tx.description) }
    var category by remember { mutableStateOf(tx.categoryId) }
    var confirmDelete by remember { mutableStateOf(false) }
    val parsed = Money.parse(amount)
    val kind = tx.type.name
    val showCategories = tx.allocationId == null && (tx.type == TxType.INCOME || tx.type == TxType.EXPENSE)
    FormDialog("Edit transaction", canSave = parsed != null, onDismiss = onClose, onSave = {
        onSave(tx.copy(amount = parsed!!, description = description.trim(), categoryId = category))
        onClose()
    }) {
        AmountField(amount, { amount = it }, tx.currency)
        DescriptionField(description, { description = it }, Modifier.fillMaxWidth())
        if (showCategories) {
            CategoryPickerField(categories.filter { it.kind == kind }, category, { category = it })
        }
        TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
    }
    if (confirmDelete) ConfirmDialog(
        "Delete transaction?", "This transaction will be permanently deleted.",
        onConfirm = { onDelete(); onClose() }, onDismiss = { confirmDelete = false }
    )
}

@Composable
fun EditAllocationDialog(
    allocation: Allocation,
    personName: String,
    people: List<PersonEntity>,
    onSave: (Allocation, String) -> Unit,
    onClose: () -> Unit
) {
    var title by remember { mutableStateOf(allocation.title) }
    var amount by remember { mutableStateOf(allocation.originalAmount.toPlainString()) }
    var notes by remember { mutableStateOf(allocation.notes) }
    var person by remember { mutableStateOf(personName) }
    val parsed = Money.parse(amount)
    FormDialog("Edit money received", canSave = title.isNotBlank() && parsed != null, onDismiss = onClose, onSave = {
        onSave(allocation.copy(title = title.trim(), originalAmount = parsed!!, notes = notes.trim()), person)
        onClose()
    }) {
        OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        AmountField(amount, { amount = it }, allocation.currency)
        PersonPicker(person, { person = it }, people)
        OutlinedTextField(notes, { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
    }
}

@Composable
fun PersonDialog(initial: PersonEntity?, onSave: (PersonEntity) -> Unit, onClose: () -> Unit) {
    val id = remember { initial?.id ?: java.util.UUID.randomUUID().toString() }
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var label by remember { mutableStateOf(initial?.label ?: "") }
    FormDialog(if (initial == null) "Add person" else "Edit person", canSave = name.isNotBlank(), onDismiss = onClose, onSave = {
        val base = initial ?: PersonEntity(id, name.trim())
        onSave(base.copy(name = name.trim(), phone = phone.trim().ifBlank { null }, label = label.trim().ifBlank { null }))
        onClose()
    }) {
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(label, { label = it }, label = { Text("Relationship (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(phone, { phone = it }, label = { Text("Phone (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}
