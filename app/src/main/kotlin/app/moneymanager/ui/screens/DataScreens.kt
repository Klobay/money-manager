package app.moneymanager.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.domain.*
import app.moneymanager.domain.export.ExportNaming
import app.moneymanager.domain.export.ReportBuilder
import app.moneymanager.domain.export.ReportRequest
import app.moneymanager.domain.export.ReportSection
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.appLocale
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Text as RawText

private const val XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

private val sections = listOf(
    ReportSection.SUMMARY to "Summary",
    ReportSection.TRANSACTIONS to "Transactions",
    ReportSection.ALLOCATIONS to "Allocations and their expenses",
    ReportSection.DEBTS to "Debts and repayments",
    ReportSection.CATEGORY_SUMMARY to "Category summary"
)

private fun Context.save(uri: Uri, write: (OutputStream) -> Unit) {
    val out = contentResolver.openOutputStream(uri, "wt") ?: error("Could not open the chosen file")
    out.use(write)
    val size = contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
    check(size != 0L) { "The file was created but is empty" }
}

@Composable
fun ExportScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val overlays = LocalOverlays.current
    val kinds = listOf(PeriodKind.DAY, PeriodKind.MONTH, PeriodKind.YEAR, PeriodKind.ALL)
    var kind by remember { mutableStateOf(PeriodKind.MONTH) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var currency by remember { mutableStateOf<String?>(null) }
    var chosen by remember { mutableStateOf(sections.map { it.first }.toSet()) }
    var working by remember { mutableStateOf(false) }
    var request by remember { mutableStateOf<ReportRequest?>(null) }
    val range = Periods.of(kind, anchor)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(XLSX)) { uri ->
        val pending = request
        if (uri != null && pending != null) {
            working = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { ReportBuilder.build(vm.reportData(), pending).let { book -> context.save(uri) { book.write(it) } } } }
                working = false
                overlays.toast(result.fold({ "Excel file saved" }, { "Export failed: ${it.message}" }))
            }
        }
    }
    Page("Export to Excel", onBack = onBack) {
        item(key = "period") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Segmented(listOf("Day", "Month", "Year", "All"), kinds.indexOf(kind)) { kind = kinds[it] }
                if (range != null) Group {
                    val locale = appLocale(LocalArabic.current)
                    val label = when (kind) {
                        PeriodKind.DAY -> dayLabel(anchor)
                        PeriodKind.YEAR -> anchor.year.toString()
                        else -> anchor.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
                    }
                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        GlyphButton(R.drawable.ic_chevron_back_outline, "Previous", size = 22.dp, mirror = true) { anchor = Periods.shift(kind, anchor, -1) }
                        RawText(label, style = Type.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        GlyphButton(R.drawable.ic_chevron_forward_outline, "Next", size = 22.dp, mirror = true) { anchor = Periods.shift(kind, anchor, 1) }
                    }
                }
                Segmented(listOf("All") + Money.SUPPORTED, currency?.let { Money.SUPPORTED.indexOf(it) + 1 } ?: 0) { currency = if (it == 0) null else Money.SUPPORTED[it - 1] }
                Group {
                    sections.forEachIndexed { i, (s, label) -> SwitchRow(label, s in chosen, divider = i > 0) { on -> chosen = if (on) chosen + s else chosen - s } }
                }
                PrimaryButton(if (working) "Exporting…" else "Export", Modifier.fillMaxWidth(), enabled = chosen.isNotEmpty() && !working) {
                    request = ReportRequest(range, currency?.let(::setOf), chosen, LocalDate.now(), LocalDateTime.now())
                    launcher.launch(ExportNaming.fileName("Report", range))
                }
            }
        }
    }
}

@Composable
fun BackupScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val overlays = LocalOverlays.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { vm.exportBackup().toByteArray().let { bytes -> context.save(uri) { it.write(bytes) } } } }
            overlays.toast(result.fold({ "Backup saved." }, { "Backup failed: ${it.message}" }))
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching { checkNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { it.readText() } }
                    .fold({ Backup.import(it) }, { BackupResult.Failed(listOf("Could not read the file: ${it.message}")) })
            }
            when (parsed) {
                is BackupResult.Failed -> overlays.toast("Cannot restore: ${parsed.reasons.first()}")
                is BackupResult.Ok -> overlays.confirm(
                    "Replace all current data?",
                    "This backup has ${parsed.data.allocations.size} allocations and ${parsed.data.transactions.size} transactions. Everything currently in the app will be replaced. This cannot be undone.",
                    action = "Replace"
                ) {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { runCatching { vm.restoreBackup(parsed.data) } }
                        overlays.toast(result.fold({ "Backup restored." }, { "Restore failed, your previous data was kept: ${it.message}" }))
                    }
                }
            }
        }
    }
    Page("Backup and restore", onBack = onBack) {
        item(key = "backup") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("A backup is one file with all your records. It isn't encrypted, so keep it somewhere private.", color = colors.dim, modifier = Modifier.padding(horizontal = 4.dp))
                PrimaryButton("Export backup", Modifier.fillMaxWidth().padding(top = 8.dp)) { exporter.launch("MoneyManager_Backup_${LocalDate.now()}.json") }
                SecondaryButton("Restore from backup", Modifier.fillMaxWidth()) { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            }
        }
    }
}
