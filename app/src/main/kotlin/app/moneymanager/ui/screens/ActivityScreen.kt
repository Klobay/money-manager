package app.moneymanager.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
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
    var text by remember { mutableStateOf(vm.search.value) }
    Page("Activity", onBack = onBack) {
        item(key = "search", contentType = "search") {
            SearchField(text) {
                text = it
                vm.search.value = it
            }
        }
        val current = state ?: return@Page
        if (current.days.isEmpty()) item(key = "none") {
            if (current.hasAny) EmptyNote("No results", "Try a different search.") else EmptyNote("No transactions yet", "Income and expenses you add will show up here.")
        }
        current.days.forEach { day ->
            item(key = "day-${day.date}", contentType = "day") {
                Text(dayLabel(day.date), style = Type.bodyStrong, translate = false, modifier = Modifier.animateItem().padding(start = 4.dp, top = 24.dp, bottom = 8.dp))
            }
            val received = day.allocationsReceived
            received.forEachIndexed { i, a ->
                item(key = "received-${a.id}", contentType = "transaction") {
                    ListRow(
                        a.title, Modifier.animateItem().clip(groupShape(i == 0, i == received.lastIndex && day.items.isEmpty())).background(colors.group),
                        subtitle = a.personId?.let { books?.peopleById?.get(it)?.name }?.let { "From $it" } ?: "Money received",
                        value = signedMoney(a.originalAmount, false, a.currency), valueColor = colors.positive, divider = i > 0, translateTitle = false,
                        leading = { GlyphCircle(R.drawable.ic_people, colors.brand.cardGlow) }
                    ) { open("allocation/${a.id}") }
                }
            }
            transactionRows("day", day.items, books, offset = received.size) { t ->
                prefs?.let { p -> overlays.show { EntrySheet(vm, p, modeFor(t.type), edit = t) } }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { vm.search.value = "" } }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(colors.fill).height(46.dp).padding(start = 14.dp, end = 4.dp),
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
