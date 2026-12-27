package app.moneymanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.domain.CurrencyTotals
import app.moneymanager.data.Books
import app.moneymanager.data.Prefs
import app.moneymanager.domain.AllocationStatus
import app.moneymanager.domain.Transaction
import app.moneymanager.domain.TxType
import app.moneymanager.domain.isOutflowForDisplay
import app.moneymanager.ui.AllocationView
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.HomeState
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import java.math.BigDecimal
import androidx.compose.material3.Text as RawText

@Composable
fun HomeScreen(vm: AppViewModel, prefs: Prefs, open: (String) -> Unit, onSeeAll: () -> Unit) {
    val state by vm.home.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val home = state
    Page(
        "Home",
        header = {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                val name = tr("Money Manager")
                LogoMark(38.dp, Modifier.semantics { contentDescription = name })
                Spacer(Modifier.weight(1f))
                GlyphButton(R.drawable.ic_ellipsis_horizontal_circle_outline, "More", size = 28.dp) { open("more") }
            }
        }
    ) {
        item(key = "balance", contentType = "balance") { BalanceCard(vm, prefs, home) }
        if (home == null) return@Page
        if (home.empty) item(key = "empty") { EmptyNote("Nothing here yet", "Tap + to add your first one.") }
        if (home.allocations.isNotEmpty()) {
            item(key = "allocations", contentType = "section") { SectionTitle("Held for others") }
            allocationRows(home.allocations, open)
        }
        if (home.recent.isNotEmpty()) {
            item(key = "recent", contentType = "section") {
                SectionTitle("Recent") {
                    Box(Modifier.height(32.dp).tap(onClick = onSeeAll), contentAlignment = Alignment.Center) { Text("See All", color = colors.accent) }
                }
            }
            transactionRows("recent", home.recent, books) { t -> overlays.show { EntrySheet(vm, prefs, modeFor(t.type), edit = t) } }
        }
    }
}

@Composable
private fun BalanceCard(vm: AppViewModel, prefs: Prefs, home: HomeState?) {
    val currency = prefs.homeCurrency
    val muted = Color.White.copy(alpha = 0.86f)
    val covered = LocalOverlays.current.sheet != null
    fun CurrencyTotals.here() = this[currency] ?: BigDecimal.ZERO
    val income = home?.income?.here()
    val spent = home?.spent?.here()
    GlowCard(colors.brand, !covered, currency, income, spent, Modifier.padding(top = 6.dp)) {
        Text("My balance", style = Type.small.copy(fontWeight = Type.bodyMedium.fontWeight), color = muted, modifier = Modifier.padding(start = 20.dp, top = 20.dp))
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 2.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            val shown = shortMoney(home?.available?.here() ?: BigDecimal.ZERO, currency)
            RollingText(shown.trimStart('\u200E'), Type.hero.fit(shown, 9), Color.White)
            Row(
                Modifier.height(44.dp).tap(prefs.homeCurrencies.size > 1) {
                    val next = prefs.homeCurrencies[(prefs.homeCurrencies.indexOf(currency) + 1) % prefs.homeCurrencies.size]
                    vm.edit { setHomeCurrency(next) }
                }.padding(start = 8.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RawText(currency, style = Type.headline, color = muted)
                if (prefs.homeCurrencies.size > 1) Glyph(R.drawable.ic_chevron_down_outline, muted, size = 13.dp)
            }
            GlyphButton(
                if (prefs.hideBalance) R.drawable.ic_eye_off_outline else R.drawable.ic_eye_outline, if (prefs.hideBalance) "Show" else "Hide", color = muted, size = 24.dp
            ) { vm.edit { setHideBalance(!prefs.hideBalance) } }
        }
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MonthFigure("Income", signedMoney(income ?: BigDecimal.ZERO, false, currency), Color(0xFF4ADE74), Modifier.weight(1f))
            MonthFigure("Spent", signedMoney(spent ?: BigDecimal.ZERO, true, currency), Color(0xFFFF8D84), Modifier.weight(1f))
        }
    }
}

@Composable
private fun MonthFigure(label: String, value: String, tint: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.34f)).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 12.dp)) {
        Text(label, style = Type.small, color = Color.White.copy(alpha = 0.82f))
        RawText(value, style = Type.headline.copy(fontSize = Type.title.fontSize * 0.92f).fit(value, 11), color = tint, maxLines = 1)
    }
}

fun LazyListScope.allocationRows(items: List<AllocationView>, open: (String) -> Unit) {
    itemsIndexed(items, key = { _, a -> "alloc-${a.allocation.id}" }, contentType = { _, _ -> "allocation" }) { i, a ->
        val total = a.summary.totalFunded
        val left = a.summary.remaining
        val fraction = if (total.signum() == 0) 0f else (left.toDouble() / total.toDouble()).toFloat()
        val over = left.signum() < 0
        ListRow(
            a.allocation.title, Modifier.animateItem().clip(groupShape(i == 0, i == items.lastIndex)).background(colors.group),
            subtitle = a.personName?.let { "From $it" }, value = shortMoney(left, a.allocation.currency),
            valueColor = if (over) colors.negative else colors.ink, valueStyle = Type.bodyStrong, titleStyle = Type.bodyStrong,
            divider = i > 0, chevron = true, minHeight = 68.dp, translateTitle = false,
            leading = {
                Ring(if (a.allocation.status == AllocationStatus.ACTIVE) fraction else 0f, hueFor(a.personName ?: a.allocation.id), 44.dp, 4.dp) {
                    RawText(initial(a.personName ?: a.allocation.title), style = Type.bodyStrong)
                }
            }
        ) { open("allocation/${a.allocation.id}") }
    }
}

fun modeFor(type: TxType): EntryMode = when (type) {
    TxType.INCOME -> EntryMode.INCOME
    TxType.ALLOCATION_FUNDING -> EntryMode.RECEIVED
    else -> EntryMode.EXPENSE
}

val EditableTypes = setOf(TxType.INCOME, TxType.EXPENSE, TxType.ALLOCATION_FUNDING)

private val MovedTypes = setOf(TxType.GOAL_CONTRIBUTION, TxType.GOAL_WITHDRAWAL, TxType.ALLOCATION_TRANSFER_IN, TxType.ALLOCATION_TRANSFER_OUT, TxType.TRANSFER)

fun LazyListScope.transactionRows(prefix: String, items: List<Transaction>, books: Books?, showOwner: Boolean = true, offset: Int = 0, onEdit: (Transaction) -> Unit) {
    itemsIndexed(items, key = { _, t -> "$prefix-${t.id}" }, contentType = { _, _ -> "transaction" }) { i, t ->
        val category = t.categoryId?.let { books?.categoriesById?.get(it) }
        val allocation = t.allocationId?.let { books?.allocationsById?.get(it) }
        val out = t.type.isOutflowForDisplay
        val moved = t.type in MovedTypes
        val plain = t.type == TxType.EXPENSE || t.type == TxType.INCOME
        val title = t.description.ifBlank { if (plain && category != null) category.name else typeLabel(t.type) }
        val owner = allocation?.takeIf { showOwner && !it.kind.personalMoney }?.personId?.let { books?.peopleById?.get(it)?.name }
        ListRow(
            title, Modifier.animateItem().clip(groupShape(i + offset == 0, i == items.lastIndex)).background(colors.group),
            subtitle = when {
                owner != null -> "$owner's money"
                !plain && t.description.isNotBlank() -> typeLabel(t.type)
                else -> null
            },
            value = if (moved) shortMoney(t.amount, t.currency) else signedMoney(t.amount, out, t.currency), valueColor = if (moved) colors.ink else if (out) colors.negative else colors.positive,
            divider = i + offset > 0, translateTitle = t.description.isBlank() || t.description in StarterLabels,
            leading = {
                GlyphCircle(
                    if (category != null) categoryIcon(category.icon) else if (out) R.drawable.ic_arrow_up_outline else R.drawable.ic_arrow_down_outline,
                    category?.tint ?: Color(0xFF7C7C84)
                )
            },
            onClick = if (t.type in EditableTypes) ({ onEdit(t) }) else null
        )
    }
}

fun typeLabel(type: TxType): String = type.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
