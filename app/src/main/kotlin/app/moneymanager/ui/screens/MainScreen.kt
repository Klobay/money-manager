package app.moneymanager.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.data.Prefs
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

class Tab(val route: String, val label: String, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int)

val HomeTab = Tab("home", "Home", R.drawable.ic_home_outline, R.drawable.ic_home)

val TabChoices = listOf(
    Tab("transactions", "Activity", R.drawable.ic_receipt_outline, R.drawable.ic_receipt),
    Tab("debts", "Debts", R.drawable.ic_swap_horizontal_outline, R.drawable.ic_swap_horizontal),
    Tab("reports", "Reports", R.drawable.ic_stats_chart_outline, R.drawable.ic_stats_chart),
    Tab("budgets", "Budgets", R.drawable.ic_wallet_outline, R.drawable.ic_wallet),
    Tab("goals", "Goals", R.drawable.ic_flag_outline, R.drawable.ic_flag),
    Tab("people", "People", R.drawable.ic_people_outline, R.drawable.ic_people)
)

@Composable
fun MainScreen(vm: AppViewModel, prefs: Prefs, open: (String) -> Unit) {
    val tabs = remember(prefs.navOrder, prefs.navEnabled) {
        listOf(HomeTab) + prefs.navOrder.filter { it in prefs.navEnabled }.mapNotNull { r -> TabChoices.firstOrNull { it.route == r } }.take(3)
    }
    var route by rememberSaveable { mutableStateOf("home") }
    val current = if (tabs.any { it.route == route }) route else "home"
    var menu by remember { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    val haze = remember { HazeState() }
    val overlays = LocalOverlays.current
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(current != "home" && !menu) { route = "home" }
    BackHandler(menu) { menu = false }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        CompositionLocalProvider(LocalBarInset provides 66.dp) {
            Crossfade(current, Modifier.fillMaxSize().hazeSource(haze), animationSpec = tween(180), label = "tab") { shown ->
                holder.SaveableStateProvider(shown) {
                    when (shown) {
                        "transactions" -> ActivityScreen(vm, open, null)
                        "debts" -> DebtsScreen(vm, prefs, null)
                        "reports" -> ReportsScreen(vm, null)
                        "budgets" -> BudgetsScreen(vm, prefs, null)
                        "goals" -> GoalsScreen(vm, prefs, null)
                        "people" -> PeopleScreen(vm, open, null)
                        else -> HomeScreen(vm, prefs, open) { if (tabs.any { it.route == "transactions" }) route = "transactions" else open("transactions") }
                    }
                }
            }
        }
        val reveal = animateFloatAsState(if (menu) 1f else 0f, tween(if (menu) 380 else 200, easing = Smooth), label = "menu")
        if (menu || reveal.value > 0f) {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = reveal.value }.background(Color.Black.copy(alpha = 0.45f))
                    .then(if (menu) Modifier.pointerInput(Unit) { detectTapGestures { menu = false } } else Modifier)
            )
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = navigationBar + 80.dp).width(250.dp)
                    .graphicsLayer {
                        val s = 0.3f + 0.7f * reveal.value
                        scaleX = s
                        scaleY = s
                        alpha = (reveal.value * 1.6f).coerceAtMost(1f)
                        transformOrigin = TransformOrigin(0.5f, 1.1f)
                    }
                    .clip(RoundedCornerShape(26.dp)).background(if (colors.dark) Color(0xF22C2C30) else Color(0xF7FFFFFF))
            ) {
                EntryMode.entries.forEachIndexed { i, mode ->
                    ListRow(
                        mode.label, minHeight = 56.dp, divider = i > 0, dividerInset = 16.dp, titleStyle = Type.body,
                        trailing = { Glyph(mode.icon, if (mode == EntryMode.EXPENSE) colors.negative else colors.positive, size = 22.dp) }
                    ) {
                        menu = false
                        overlays.show { EntrySheet(vm, prefs, mode) }
                    }
                }
            }
        }
        BottomBar(tabs, current, menu, haze, Modifier.align(Alignment.BottomCenter), onAdd = { menu = !menu }) {
            menu = false
            route = it
        }
    }
}

@Composable
private fun BottomBar(tabs: List<Tab>, current: String, menu: Boolean, haze: HazeState, modifier: Modifier, onAdd: () -> Unit, onSelect: (String) -> Unit) {
    val palette = colors
    val turn = animateFloatAsState(if (menu) 45f else 0f, tween(340, easing = Smooth), label = "add")
    Row(
        modifier.fillMaxWidth().hazeEffect(haze, frost(palette))
            .drawBehind { drawLine(palette.separator, Offset.Zero, Offset(size.width, 0f), 0.7.dp.toPx()) }
            .navigationBarsPadding().height(66.dp).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val middle = (tabs.size + 1) / 2
        tabs.forEachIndexed { i, tab ->
            if (i == middle) AddButton(turn.value, Modifier.weight(1f), onAdd)
            val on = tab.route == current
            Column(
                Modifier.weight(1f).height(60.dp).semantics { selected = on }
                    .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(tab.route) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                val tint = if (on) palette.accent else palette.dim
                Glyph(if (on) tab.selectedIcon else tab.icon, tint, size = 26.dp)
                Text(tab.label, style = Type.tab, color = tint, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
            }
        }
        if (middle >= tabs.size) AddButton(turn.value, Modifier.weight(1f), onAdd)
    }
}

@Composable
private fun AddButton(turn: Float, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(60.dp).tap(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(50.dp).graphicsLayer { rotationZ = turn }.clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
            Glyph(R.drawable.ic_add_outline, colors.onAccent, size = 30.dp, label = "Add")
        }
    }
}
