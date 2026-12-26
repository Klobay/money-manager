package app.moneymanager.ui.screens

import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.moneymanager.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import app.moneymanager.ui.theme.MoneyColors
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.data.AllocationWithSummary
import app.moneymanager.domain.AllocationStatus
import app.moneymanager.domain.Money
import app.moneymanager.ui.HomeViewModel
import app.moneymanager.ui.theme.AmountLarge
import java.math.BigDecimal

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onOpen: (String) -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val lookup by vm.lookup.collectAsStateWithLifecycle()
    val hidden by vm.hideBalance.collectAsStateWithLifecycle()
    val savedCurrency by vm.homeCurrency.collectAsStateWithLifecycle()
    val currencies by vm.homeCurrencies.collectAsStateWithLifecycle()
    val cur = if (savedCurrency in currencies) savedCurrency else currencies.first()
    var menu by remember { mutableStateOf(false) }
    val mask = "******"
    val played = remember { mutableSetOf<Any>() }
    val active = remember(state.items) { state.items.filter { it.allocation.status == AllocationStatus.ACTIVE } }
    val archived = remember(state.items) { state.items.filter { it.allocation.status == AllocationStatus.ARCHIVED } }
    var showArchived by remember { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = ListPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeroCard(Modifier.staggerIn(0, played, "hero")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("My balance", style = MaterialTheme.typography.labelLarge, color = OnHeroMuted, modifier = Modifier.weight(1f))
                    Box {
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).clickable(enabled = currencies.size > 1) { menu = true }
                                .background(Color.White.copy(alpha = 0.18f)).padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cur, style = MaterialTheme.typography.labelLarge, color = OnHero)
                            if (currencies.size > 1) Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, tint = OnHero, modifier = Modifier.size(18.dp))
                            else Spacer(Modifier.width(6.dp))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            currencies.forEach { c ->
                                DropdownMenuItem(text = { Text(c) }, onClick = { vm.setHomeCurrency(c); menu = false })
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hidden) "$mask $cur" else Money.format(state.available[cur] ?: BigDecimal.ZERO, cur),
                        style = AmountLarge, color = OnHero, maxLines = 1, modifier = Modifier.weight(1f, fill = false)
                    )
                    IconButton(onClick = { vm.setHideBalance(!hidden) }) {
                        Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = if (hidden) "Show" else "Hide", tint = OnHero)
                    }
                }
                val others = currencies.filter { it != cur }
                if (others.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    others.forEach { c ->
                        Text(
                            if (hidden) "$mask $c" else Money.format(state.available[c] ?: BigDecimal.ZERO, c),
                            style = MaterialTheme.typography.labelLarge, color = OnHero, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MonthStat(
                        "Income this month", Icons.Outlined.ArrowDownward, Color(0xFF86EFAC),
                        if (hidden) "$mask $cur" else Money.format(state.monthIncome[cur] ?: BigDecimal.ZERO, cur), Modifier.weight(1f)
                    )
                    MonthStat(
                        "Spent this month", Icons.Outlined.ArrowUpward, Color(0xFFFCA5A5),
                        if (hidden) "$mask $cur" else Money.format(state.monthExpenses[cur] ?: BigDecimal.ZERO, cur), Modifier.weight(1f)
                    )
                }
            }
        }
        if (state.loaded && state.items.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.AccountBalanceWallet,
                    "No money recorded yet",
                    "Tap + when someone gives you money for a purchase. Then add each expense and always see what is left."
                )
            }
        }
        if (state.loaded && state.items.isNotEmpty() && active.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.AccountBalanceWallet,
                    "No active allocations",
                    "Everything is completed or archived. Find them in More."
                )
            }
        }
        if (active.isNotEmpty()) item { SectionHeader("Allocations") }
        itemsIndexed(active, key = { _, item -> item.allocation.id }, contentType = { _, _ -> "allocation" }) { i, item ->
            AllocationCard(item, onOpen, Modifier.staggerIn(i + 1, played, item.allocation.id), item.allocation.personId?.let(lookup.people::get))
        }
        if (archived.isNotEmpty()) {
            item(key = "archived-header") {
                SurfaceCard(onClick = { showArchived = !showArchived }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Outlined.Archive, MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text("Archived", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Pill("${archived.size}")
                        Icon(if (showArchived) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (showArchived) items(archived, key = { "arch-${it.allocation.id}" }, contentType = { "allocation" }) { AllocationCard(it, onOpen, personName = it.allocation.personId?.let(lookup.people::get)) }
        }
    }
}

@Composable
fun AllocationCard(item: AllocationWithSummary, onOpen: (String) -> Unit, modifier: Modifier = Modifier, personName: String? = null) {
    val a = item.allocation
    val s = item.summary
    val barColor = when {
        s.isOverspent -> MaterialTheme.colorScheme.error
        s.spentPercent.toFloat() >= 80f -> MoneyColors.warning
        else -> MaterialTheme.colorScheme.primary
    }
    val done = a.status == AllocationStatus.COMPLETED
    SurfaceCard(modifier, onClick = { onOpen(a.id) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(a.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (personName != null) Text("From $personName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (a.status != AllocationStatus.ACTIVE) {
                Spacer(Modifier.width(8.dp))
                Pill(a.status.pretty())
            }
        }
        LabeledAmount("Remaining", Money.format(s.remaining, a.currency), valueColor = if (s.isOverspent) MaterialTheme.colorScheme.error else androidx.compose.ui.graphics.Color.Unspecified)
        AppProgress(progress = if (done) 1f else s.spentPercent.toFloat() / 100f, color = barColor)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "Spent ${Money.format(s.spent, a.currency)} of ${Money.format(s.original, a.currency)}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(if (done) "Completed" else "${s.spentPercent.toPlainString()}% spent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MonthStat(label: String, icon: ImageVector, tint: Color, value: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = OnHeroMuted, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, color = OnHero, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
