package app.moneymanager.ui.screens

import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

private data class MoreItem(val label: String, val route: String, val icon: ImageVector)

@Composable
fun MoreScreen(bottomBarRoutes: Set<String>, onNavigate: (String) -> Unit) {
    // Shortcuts already present in the bottom bar are intentionally hidden here.
    // This list reacts to the user's saved bottom-bar configuration.
    val manage = listOf(
        MoreItem("People", "people", Icons.Outlined.People),
        MoreItem("Debts", "debts", Icons.Outlined.SwapHoriz),
        MoreItem("Reports", "reports", Icons.Outlined.BarChart),
        MoreItem("Budgets", "budgets", Icons.Outlined.AccountBalanceWallet),
        MoreItem("Goals", "goals", Icons.Outlined.Savings),
        MoreItem("Categories", "categories", Icons.Outlined.Category),
        MoreItem("Quick labels", "labels", Icons.Outlined.Label),
        MoreItem("Completed allocations", "completed", Icons.Outlined.CheckCircle),
        MoreItem("Archived allocations", "archived", Icons.Outlined.Archive)
    )
    val data = listOf(
        MoreItem("Export to Excel", "export", Icons.Outlined.FileDownload),
        MoreItem("Backup and restore", "backup", Icons.Outlined.Backup),
        MoreItem("Settings", "settings", Icons.Outlined.Settings)
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ScreenPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { SectionHeader("Manage") }
        manage.filterNot { it.route in bottomBarRoutes }.forEach { m -> item { MoreRow(m, onNavigate) } }
        item { SectionHeader("Data and app") }
        data.forEach { m -> item { MoreRow(m, onNavigate) } }
    }
}

@Composable
private fun MoreRow(item: MoreItem, onNavigate: (String) -> Unit) {
    SurfaceCard(onClick = { onNavigate(item.route) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(item.icon, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Text(item.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
