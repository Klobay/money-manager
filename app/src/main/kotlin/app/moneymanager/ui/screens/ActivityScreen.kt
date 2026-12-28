package app.moneymanager.ui.screens

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import app.moneymanager.data.Books
import app.moneymanager.domain.DaySummary
import app.moneymanager.domain.Transaction
import app.moneymanager.ui.ActivityFilter
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.appLocale
import app.moneymanager.ui.i18n.tr
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import androidx.compose.material3.Text as RawText
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.R
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors

@Composable
fun ActivityScreen(vm: AppViewModel, open: (String) -> Unit, onBack: (() -> Unit)?) {
    val state by vm.activity.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val overlays = LocalOverlays.current
    val filter by vm.filter.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf(vm.search.value) }
    Page("Activity", onBack = onBack) {
        item(key = "search", contentType = "search") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchField(text, Modifier.weight(1f)) {
                        text = it
                        vm.search.value = it
                    }
                    Box(
                        Modifier.size(46.dp).tap { overlays.show { FilterSheet(vm) } }.clip(CircleShape).background(if (filter.on) colors.accent else colors.fill), contentAlignment = Alignment.Center
                    ) { Glyph(R.drawable.ic_options_outline, if (filter.on) colors.onAccent else colors.dim, size = 21.dp, label = "Filter") }
                }
                if (filter.on) Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RawText(filterSummary(filter, books), style = Type.small, color = colors.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(Modifier.height(36.dp).tap { vm.filter.value = ActivityFilter() }.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) { Text("Clear", style = Type.small, color = colors.accent) }
                }
            }
        }
        val current = state ?: return@Page
        if (current.days.isEmpty()) item(key = "none") {
            if (current.hasAny) EmptyNote("No results", if (filter.on) "Try other filters." else "Try a different search.") else EmptyNote("No transactions yet", "Income and expenses you add will show up here.")
        }
        dayRows(current.days, books, open) { t -> prefs?.let { p -> overlays.show { EditSheet(vm, p, t) } } }
    }
    DisposableEffect(Unit) { onDispose { vm.search.value = ""; vm.filter.value = ActivityFilter() } }
}

fun LazyListScope.dayRows(
    days: List<DaySummary>, books: Books?, open: (String) -> Unit, firstTop: Dp = 24.dp, showOwner: Boolean = true, account: String? = null, onEdit: (Transaction) -> Unit
) {
    days.forEachIndexed { n, day ->
        item(key = "day-${day.date}", contentType = "day") {
            Text(dayLabel(day.date), style = Type.bodyStrong, translate = false, modifier = Modifier.animateItem().padding(start = 4.dp, top = if (n == 0) firstTop else 24.dp, bottom = 8.dp))
        }
        val received = day.allocationsReceived
        received.forEachIndexed { i, a ->
            item(key = "received-${a.id}", contentType = "transaction") {
                ListRow(
                    a.title, Modifier.animateItem().clip(groupShape(i == 0, i == received.lastIndex && day.items.isEmpty())).background(colors.group),
                    subtitle = a.personId?.takeIf { showOwner }?.let { books?.peopleById?.get(it)?.name }?.let { "From $it" } ?: "Money received",
                    value = signedMoney(a.originalAmount, false, a.currency), valueColor = colors.positive, divider = i > 0, translateTitle = false,
                    leading = { GlyphCircle(R.drawable.ic_people, colors.brand.cardGlow) }
                ) { open("allocation/${a.id}") }
            }
        }
        transactionRows("day", day.items, books, showOwner, received.size, account, onEdit)
    }
}

@Composable
private fun SearchField(value: String, modifier: Modifier, onChange: (String) -> Unit) {
    Row(
        modifier.clip(CircleShape).background(colors.fill).height(46.dp).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Glyph(R.drawable.ic_search_outline, colors.dim, size = 19.dp)
        BasicTextField(
            value, onChange, Modifier.weight(1f), textStyle = Type.body.copy(color = colors.ink), singleLine = true, cursorBrush = SolidColor(colors.accent),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text("Search transactions", color = colors.dim, maxLines = 1)
                    field()
                }
            }
        )
        if (value.isNotEmpty()) GlyphButton(R.drawable.ic_close_outline, "Clear", color = colors.dim, size = 20.dp) { onChange("") }
    }
}

@Composable
private fun monthName(month: YearMonth): String = month.format(DateTimeFormatter.ofPattern(if (month.year == LocalDate.now().year) "LLLL" else "LLL yyyy", appLocale(LocalArabic.current)))

@Composable
private fun filterSummary(f: ActivityFilter, books: Books?): String =
    listOfNotNull(f.month?.let { monthName(it) }, f.personId?.let { books?.peopleById?.get(it)?.name }, f.categoryId?.let { id -> books?.categoriesById?.get(id)?.let { tr(it.name) } }).joinToString(" · ")

@Composable
private fun FilterSheet(vm: AppViewModel) {
    val overlays = LocalOverlays.current
    val books by vm.books.collectAsStateWithLifecycle()
    val now by vm.filter.collectAsStateWithLifecycle()
    var f by remember { mutableStateOf(now) }
    val b = books ?: return
    val months = remember(b) { (b.transactions.map { YearMonth.from(it.date) } + b.allocations.map { YearMonth.from(it.receivedAt) }).distinct().sortedDescending() }
    val used = remember(b) { b.transactions.mapNotNullTo(HashSet()) { it.categoryId } }
    FormSheet("Filter", true, "Show", onSave = {
        vm.filter.value = f
        overlays.dismiss()
    }) {
        FilterLine("Month", months, f.month, { monthName(it) }) { f = f.copy(month = it) }
        if (b.people.isNotEmpty()) FilterLine("Person", b.people.map { it.id }, f.personId, { b.peopleById[it]?.name.orEmpty() }) { f = f.copy(personId = it) }
        FilterLine("Category", b.categories.map { it.id }.filter { it in used }, f.categoryId, { tr(b.categoriesById[it]?.name.orEmpty()) }) { f = f.copy(categoryId = it) }
    }
}

@Composable
private fun <T : Any> FilterLine(title: String, options: List<T>, selected: T?, name: @Composable (T) -> String, onPick: (T?) -> Unit) {
    Column {
        Text(title, style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Choice("Any", selected == null) { onPick(null) } }
            items(options) { o -> Choice(name(o), o == selected, translate = false) { onPick(if (o == selected) null else o) } }
        }
    }
}
