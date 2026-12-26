package app.moneymanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.domain.Money
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxFilter
import app.moneymanager.domain.TxQuery
import app.moneymanager.domain.signedAmount
import app.moneymanager.ui.HomeViewModel
import app.moneymanager.ui.theme.positiveColor
import java.time.LocalDate

@Composable
fun TransactionsScreen(vm: HomeViewModel) {
    val arabic = app.moneymanager.ui.i18n.LocalArabic.current
    val txs by vm.transactions.collectAsStateWithLifecycle()
    val home by vm.state.collectAsStateWithLifecycle()
    val lookup by vm.lookup.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val catById = remember(cats) { cats.associateBy { it.id } }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Transaction?>(null) }
    val allocations = remember(home.items) { home.items.map { it.allocation } }
    val searchLookup = if (query.isBlank()) null else lookup
    val days = remember(txs, query, searchLookup, allocations) {
        val filtered = TxQuery.apply(txs, TxFilter(search = query), lookup)
        TxQuery.groupByDay(filtered, if (query.isBlank()) allocations else emptyList(), LocalDate.now())
    }

    val listState = remember { androidx.compose.foundation.lazy.LazyListState() }
    val topKey = days.firstOrNull()?.let { d -> d.items.firstOrNull()?.id ?: d.allocationsReceived.firstOrNull()?.id.orEmpty() }
    var lastTop by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(topKey, query) {
        if (lastTop != null && topKey != lastTop) listState.scrollToItem(0)
        lastTop = topKey
    }

    editing?.let { tx0 ->
        TransactionEditDialog(tx0, cats, onSave = { vm.updateTransaction(it) }, onDelete = { vm.deleteTransaction(tx0.id) }, onClose = { editing = null })
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            query, { query = it }, placeholder = { Text("Search transactions") }, singleLine = true,
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") } },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
        )
        if (days.isEmpty() && !home.loaded) return@Column
        if (days.isEmpty()) {
            EmptyState(
                Icons.Outlined.Receipt,
                if (query.isBlank()) "No transactions yet" else "No matches",
                if (query.isBlank()) "Income and expenses you add will show up here." else "Try a different search."
            )
            return
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { day ->
                item(key = "h-${day.date}", contentType = "header") {
                    Column(Modifier.padding(top = 10.dp, start = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(day.date.friendly(arabic), style = MaterialTheme.typography.titleSmall)
                        Text(
                            "In ${day.income.display()}  ·  Out ${day.personalExpenses.display()}" + if (day.entrustedSpent.isNotEmpty()) "  ·  From entrusted ${day.entrustedSpent.display()}" else "",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(day.allocationsReceived, key = { "a-${it.id}" }, contentType = { "received" }) { a ->
                    SurfaceCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Outlined.AccountBalanceWallet, MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text("Received: ${a.title}", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(Money.format(a.originalAmount, a.currency), style = app.moneymanager.ui.theme.AmountMedium)
                        }
                    }
                }
                items(day.items, key = { it.id }, contentType = { "tx" }) { t ->
                    val signed = t.signedAmount()
                    val positive = signed.signum() > 0
                    val cat = t.categoryId?.let(catById::get)
                    val editable = t.type in EditableTypes
                    SurfaceCard(
                        onClick = if (editable) ({ editing = t }) else null,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (cat != null) IconBadge(categoryIcon(cat.icon), parseColor(cat.colorHex))
                            else IconBadge(
                                if (positive) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                                if (positive) positiveColor() else MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(t.description.ifBlank { cat?.name ?: t.type.pretty() }, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(t.type.pretty(), cat?.name).joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                Money.formatSigned(signed, t.currency), style = app.moneymanager.ui.theme.AmountMedium,
                                color = if (positive) positiveColor() else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
