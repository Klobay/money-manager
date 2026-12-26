package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.data.PersonEntity
import app.moneymanager.ui.ManageViewModel
import app.moneymanager.ui.theme.positiveColor

@Composable
fun PeopleScreen(vm: ManageViewModel) {
    val rows by vm.people.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PersonEntity?>(null) }
    var deleting by remember { mutableStateOf<PersonEntity?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ActionButton("Add person", Icons.Outlined.PersonAdd, onClick = { adding = true }) }
        if (rows.isEmpty()) item {
            EmptyState(
                Icons.Outlined.People,
                "No people yet",
                "People are added automatically when you name who gave you money or who you owe."
            )
        }
        items(rows, key = { it.person.id }) { r ->
            val s = r.summary
            SurfaceCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(r.person.name)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.person.name, style = MaterialTheme.typography.titleMedium)
                        listOfNotNull(r.person.label, r.person.phone).takeIf { it.isNotEmpty() }?.let {
                            Text(it.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { editing = r.person }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { deleting = r.person }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                }
                if (s.activeAllocationIds.isNotEmpty()) Pill("${s.activeAllocationIds.size} active")
                LabeledAmount("Still held for them", s.remainingInTheirAllocations.display())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledAmount("Entrusted to me (total)", s.entrustedReceived.display(), Modifier.weight(1f))
                    LabeledAmount("Spent from their money", s.spentFromTheirAllocations.display(), Modifier.weight(1f))
                }
                if (s.owedToMe.isNotEmpty() || s.iOweThem.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (s.owedToMe.isNotEmpty()) LabeledAmount("They owe me", s.owedToMe.display(), Modifier.weight(1f), positiveColor())
                    if (s.iOweThem.isNotEmpty()) LabeledAmount("I owe them", s.iOweThem.display(), Modifier.weight(1f), MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (adding) PersonDialog(null, onSave = { vm.savePerson(it) }, onClose = { adding = false })
    editing?.let { person -> PersonDialog(person, onSave = { vm.savePerson(it) }, onClose = { editing = null }) }
    deleting?.let { person ->
        ConfirmDialog(
            "Delete person?", "Their records stay in the app but are no longer linked to this person.",
            onConfirm = { vm.deletePerson(person.id); deleting = null }, onDismiss = { deleting = null }
        )
    }
}
