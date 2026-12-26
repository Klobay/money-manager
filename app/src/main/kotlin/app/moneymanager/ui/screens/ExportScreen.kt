package app.moneymanager.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import app.moneymanager.ui.i18n.Text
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
import app.moneymanager.domain.DateRange
import app.moneymanager.domain.Money
import app.moneymanager.domain.PeriodKind
import app.moneymanager.domain.Periods
import app.moneymanager.domain.export.ExportNaming
import app.moneymanager.domain.export.ReportBuilder
import app.moneymanager.domain.export.ReportRequest
import app.moneymanager.domain.export.ReportSection
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

private sealed interface ExportStatus {
    data object Idle : ExportStatus
    data object Working : ExportStatus
    data class Done(val name: String) : ExportStatus
    data class Failed(val message: String) : ExportStatus
}

private val sectionLabels = linkedMapOf(
    ReportSection.SUMMARY to "Summary",
    ReportSection.TRANSACTIONS to "Transactions",
    ReportSection.ALLOCATIONS to "Allocations and their expenses",
    ReportSection.DEBTS to "Debts and repayments",
    ReportSection.CATEGORY_SUMMARY to "Category summary"
)

@Composable
fun ExportScreen() {
    val ctx = LocalContext.current
    val app = ctx.applicationContext as MoneyManagerApp
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf(PeriodKind.MONTH) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var currency by remember { mutableStateOf<String?>(null) }
    var sections by remember { mutableStateOf(sectionLabels.keys.toSet()) }
    var status by remember { mutableStateOf<ExportStatus>(ExportStatus.Idle) }
    var pending by remember { mutableStateOf<ReportRequest?>(null) }
    val range: DateRange? = Periods.of(kind, anchor)

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(XLSX)) { uri ->
        val req = pending
        if (uri == null || req == null) return@rememberLauncherForActivityResult
        status = ExportStatus.Working
        scope.launch {
            status = withContext(Dispatchers.IO) {
                runCatching {
                    val workbook = ReportBuilder.build(app.repository.reportData(), req)
                    val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: error("Could not open the chosen file")
                    out.use { workbook.write(it) }
                    val size = ctx.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
                    check(size > 0) { "The file was created but is empty" }
                }.fold({ ExportStatus.Done(ExportNaming.fileName("Report", req.range)) }, { ExportStatus.Failed(it.message ?: "Export failed") })
            }
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurfaceCard {
            Text("Period", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(PeriodKind.DAY to "Day", PeriodKind.MONTH to "Month", PeriodKind.YEAR to "Year", PeriodKind.ALL to "All").forEach { (k, label) ->
                    FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(label) })
                }
            }
            if (kind != PeriodKind.ALL) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = Periods.shift(kind, anchor, -1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous") }
                Text(range?.let { if (it.start == it.end) "${it.start}" else "${it.start} to ${it.end}" } ?: "", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { anchor = Periods.shift(kind, anchor, 1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next") }
            }
        }
        SurfaceCard {
            Text("Currency", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = currency == null, onClick = { currency = null }, label = { Text("All (separate)") })
                Money.SUPPORTED.forEach { c -> FilterChip(selected = currency == c, onClick = { currency = c }, label = { Text(c) }) }
            }
        }
        SurfaceCard {
            Text("Include", style = MaterialTheme.typography.titleMedium)
            sectionLabels.forEach { (s, label) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = s in sections, onCheckedChange = { on -> sections = if (on) sections + s else sections - s })
                    Text(label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        ActionButton(
            "Export to Excel", Icons.Outlined.FileDownload,
            enabled = sections.isNotEmpty() && status != ExportStatus.Working,
            onClick = {
                pending = ReportRequest(range, currency?.let(::setOf), sections, LocalDate.now(), LocalDateTime.now())
                launcher.launch(ExportNaming.fileName("Report", range))
            }
        )
        when (val s = status) {
            ExportStatus.Idle -> Unit
            ExportStatus.Working -> Text("Exporting…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            is ExportStatus.Done -> Text("Saved ${s.name}", color = MaterialTheme.colorScheme.primary)
            is ExportStatus.Failed -> {
                Text("Export failed: ${s.message}", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { pending?.let { launcher.launch(ExportNaming.fileName("Report", it.range)) } }) { Text("Try again") }
            }
        }
    }
}
