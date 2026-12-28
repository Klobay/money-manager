package app.moneymanager.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.moneymanager.LauncherIcon
import app.moneymanager.R
import app.moneymanager.data.*
import app.moneymanager.domain.Money
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import app.moneymanager.ui.theme.colors as brandColors

private class MoreItem(val label: String, val route: String, @DrawableRes val icon: Int, val color: Color)

private val manage = listOf(
    MoreItem("Accounts", "accounts", R.drawable.ic_card, Color(0xFF1F9D78)),
    MoreItem("People", "people", R.drawable.ic_people, Color(0xFF0A7CF0)),
    MoreItem("Budgets", "budgets", R.drawable.ic_wallet, Color(0xFF25A34A)),
    MoreItem("Goals", "goals", R.drawable.ic_flag, Color(0xFFDD7A10)),
    MoreItem("Activity", "transactions", R.drawable.ic_receipt, Color(0xFF1A93C4)),
    MoreItem("Debts", "debts", R.drawable.ic_swap_horizontal, Color(0xFFC2417F)),
    MoreItem("Reports", "reports", R.drawable.ic_stats_chart, Color(0xFF6A5FE0)),
    MoreItem("Categories", "categories", R.drawable.ic_grid, Color(0xFF8A5AE0)),
    MoreItem("Labels", "labels", R.drawable.ic_pricetags, Color(0xFFC98A08)),
    MoreItem("Repeating", "repeating", R.drawable.ic_repeat, Color(0xFF0D9488)),
    MoreItem("Finished", "finished", R.drawable.ic_archive, Color(0xFF64708A))
)

private val tools = listOf(
    MoreItem("Notifications", "notices", R.drawable.ic_notifications, Color(0xFFE2453D)),
    MoreItem("App lock", "lock", R.drawable.ic_lock_closed, Color(0xFF3A6FD8)),
    MoreItem("Export to Excel", "export", R.drawable.ic_download, Color(0xFF1A8F4A)),
    MoreItem("Backup and restore", "backup", R.drawable.ic_cloud_upload, Color(0xFF1A93C4)),
    MoreItem("Settings", "settings", R.drawable.ic_settings, Color(0xFF7C7C84)),
    MoreItem("About", "about", R.drawable.ic_information_circle, Color(0xFF30A0A8))
)

@Composable
fun AccentDot(accent: AppAccent, selected: Boolean, size: Int, onClick: () -> Unit) {
    val scale = animateFloatAsState(if (selected) 0.78f else 1f, tween(320, easing = Smooth), label = "dot")
    val tint = accent.brandColors().dark
    val name = tr(accent.label)
    Box(
        Modifier.size(size.dp).semantics { contentDescription = name; this.selected = selected }.tap(onClick = onClick)
            .then(if (selected) Modifier.border(2.5.dp, tint, CircleShape) else Modifier), contentAlignment = Alignment.Center
    ) { Box(Modifier.fillMaxSize().padding(2.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(CircleShape).background(tint)) }
}

@Composable
fun MoreScreen(vm: AppViewModel, prefs: Prefs, onBack: () -> Unit, open: (String) -> Unit) {
    val context = LocalContext.current
    Page("More", onBack = onBack) {
        item(key = "color") {
            Group {
                Text("Color theme", style = Type.bodyStrong, modifier = Modifier.padding(start = 16.dp, top = 16.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    AppAccent.entries.forEach { a ->
                        AccentDot(a, a == prefs.accent, 44) {
                            vm.edit { setAccent(a) }
                            LauncherIcon.apply(context, a)
                        }
                    }
                }
            }
        }
        item(key = "manage") { Column { Spacer(Modifier.height(20.dp)); Rows(manage.filterNot { it.route in prefs.navEnabled }, open) } }
        item(key = "tools") {
            Column {
                Spacer(Modifier.height(20.dp))
                Group {
                    tools.forEachIndexed { i, m -> MoreRow(m, i > 0) { open(m.route) } }
                }
            }
        }
    }
}

@Composable
private fun Rows(items: List<MoreItem>, open: (String) -> Unit) = Group { items.forEachIndexed { i, m -> MoreRow(m, i > 0) { open(m.route) } } }

@Composable
private fun MoreRow(item: MoreItem, divider: Boolean, onClick: () -> Unit) =
    ListRow(item.label, divider = divider, dividerInset = 60.dp, chevron = true, minHeight = 54.dp, titleStyle = Type.body, leading = { GlyphSquare(item.icon, item.color) }, onClick = onClick)

@Composable
fun FinishedScreen(vm: AppViewModel, open: (String) -> Unit, onBack: () -> Unit) {
    val items by vm.finished.collectAsStateWithLifecycle()
    Page("Finished", onBack = onBack) {
        val list = items ?: return@Page
        if (list.isEmpty()) item(key = "none") { EmptyNote("Nothing here yet", "Money you finished spending or archived shows here.") }
        allocationRows(list, open)
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, prefs: Prefs, onBack: () -> Unit) {
    Page("Settings", onBack = onBack) {
        item(key = "look") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Theme", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp))
                Segmented(listOf("System", "Light", "Dark"), prefs.theme.ordinal) { i -> vm.edit { setTheme(ThemeMode.entries[i]) } }
                Text("Language", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, top = 14.dp))
                Segmented(listOf("System", "English", "العربية"), prefs.language.ordinal) { i -> vm.edit { setLanguage(AppLanguage.entries[i]) } }
                Text("Default currency", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, top = 14.dp))
                CurrencySegment(prefs.defaultCurrency) { c -> vm.edit { setDefaultCurrency(c) } }
            }
        }
        item(key = "home-currencies") {
            Column(Modifier.padding(top = 24.dp)) {
                Text("Currencies on Home", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
                Group {
                    Money.SUPPORTED.forEachIndexed { i, c ->
                        SwitchRow(c, c in prefs.homeCurrencies, divider = i > 0) { on ->
                            if (c != prefs.defaultCurrency) vm.edit { setHomeCurrencies(if (on) prefs.homeCurrencies + c else prefs.homeCurrencies - c) }
                        }
                    }
                }
            }
        }
        item(key = "bar") {
            Column(Modifier.padding(top = 24.dp)) {
                Text("Bottom bar", style = Type.bodyStrong, modifier = Modifier.padding(start = 4.dp))
                Text("Pick up to 3. Home always stays.", style = Type.small, color = colors.dim, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
                Group {
                    prefs.navOrder.forEachIndexed { i, route ->
                        val tab = TabChoices.first { it.route == route }
                        val on = route in prefs.navEnabled
                        ListRow(
                            tab.label, divider = i > 0, dividerInset = 16.dp, minHeight = 56.dp, titleStyle = Type.body,
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (i > 0) GlyphButton(R.drawable.ic_arrow_up_outline, "Move up", color = colors.dim, size = 20.dp) {
                                        val order = prefs.navOrder.toMutableList().apply { add(i - 1, removeAt(i)) }
                                        vm.edit { setNav(order, prefs.navEnabled) }
                                    }
                                    Toggle(on)
                                }
                            }
                        ) {
                            val next = if (on) prefs.navEnabled - route else prefs.navEnabled + route
                            if (next.size in 1..NavConfig.MAX) vm.edit { setNav(prefs.navOrder, next) }
                        }
                    }
                }
            }
        }
    }
}
