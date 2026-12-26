package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.MoneyManagerApp
import app.moneymanager.ui.i18n.Text
import kotlinx.coroutines.launch

@Composable
fun QuickLabelsScreen() {
    val app = LocalContext.current.applicationContext as MoneyManagerApp
    val scope = rememberCoroutineScope()
    val labels by app.settings.savedDescriptions.collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ActionButton("Add label", Icons.Outlined.Add, onClick = { adding = true }) }
        item {
            Text(
                "Short labels you can pick from a drop-down when adding an expense.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (labels.isEmpty()) item { EmptyState(Icons.Outlined.Label, "No quick labels yet", "Add labels like Water or Coffee to fill descriptions in one tap.") }
        items(labels, key = { it }) { label ->
            SurfaceCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.Label, MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = { editing = label }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                    IconButton(onClick = { deleting = label }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (adding) LabelDialog("Add label", "", labels, onClose = { adding = false }) { text ->
        scope.launch { app.settings.setSavedDescriptions(labels + text) }
    }
    editing?.let { old ->
        LabelDialog("Edit label", old, labels - old, onClose = { editing = null }) { text ->
            scope.launch { app.settings.setSavedDescriptions(labels.map { if (it == old) text else it }) }
        }
    }
    deleting?.let { d ->
        ConfirmDialog("Delete label?", d, onConfirm = { scope.launch { app.settings.setSavedDescriptions(labels - d) }; deleting = null }, onDismiss = { deleting = null })
    }
}

@Composable
private fun LabelDialog(title: String, initial: String, others: List<String>, onClose: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val clean = text.trim()
    val duplicate = others.any { it.equals(clean, ignoreCase = true) }
    FormDialog(title, canSave = clean.isNotEmpty() && !duplicate, onDismiss = onClose, onSave = { onSave(clean); onClose() }) {
        OutlinedTextField(text, { text = it }, label = { Text("Label") }, singleLine = true, isError = duplicate, modifier = Modifier.fillMaxWidth())
    }
}
