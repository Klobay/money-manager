package app.moneymanager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.moneymanager.MoneyManagerApp
import app.moneymanager.domain.Backup
import app.moneymanager.domain.BackupData
import app.moneymanager.domain.BackupResult
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupScreen() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as MoneyManagerApp
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupData?>(null) }

    fun report(text: String, error: Boolean) { message = text; isError = error }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = app.repository.exportBackupText()
                    val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Could not open the chosen file")
                    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    val size = ctx.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
                    check(size > 0) { "The file was created but is empty" }
                }
            }
            result.fold({ report("Backup saved.", false) }, { report("Backup failed: ${it.message}", true) })
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)!!.bufferedReader(Charsets.UTF_8).use { it.readText() } }
                    .fold({ Backup.import(it) }, { BackupResult.Failed(listOf("Could not read the file: ${it.message}")) })
            }
            when (parsed) {
                is BackupResult.Ok -> pendingRestore = parsed.data
                is BackupResult.Failed -> report("Cannot restore: ${parsed.reasons.joinToString("; ")}", true)
            }
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurfaceCard {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Outlined.Info, MaterialTheme.colorScheme.primary)
                Text(
                    "A backup contains all of your financial records in a plain, unencrypted file. Anyone who has the file can read it, so store it somewhere you trust. App lock does not encrypt it.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)
                )
            }
        }
        ActionButton("Export backup", Icons.Outlined.CloudUpload, onClick = { exportLauncher.launch("MoneyManager_Backup_${LocalDate.now()}.json") })
        OutlinedButton(modifier = Modifier.fillMaxWidth().height(52.dp), onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Restore from backup", style = MaterialTheme.typography.labelLarge)
        }
        message?.let { Text(it, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
    }

    pendingRestore?.let { data ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Replace all current data?") },
            text = { Text("This backup has ${data.allocations.size} allocations and ${data.transactions.size} transactions. Everything currently in the app will be replaced. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { app.repository.restore(data) } }
                        r.fold({ report("Backup restored.", false) }, { report("Restore failed, your previous data was kept: ${it.message}", true) })
                    }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } }
        )
    }
}
