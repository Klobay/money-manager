package app.moneymanager.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.moneymanager.LauncherIcon
import app.moneymanager.R
import app.moneymanager.data.AppAccent
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.Prefs
import app.moneymanager.ui.AppViewModel
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.kit.*
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import androidx.compose.material3.Text as RawText

private const val LAST = 6

val StarterLabels = listOf("Coffee", "Bus", "Groceries", "Bread", "Water", "Snacks", "Pharmacy", "Fuel", "Internet", "Gym")

@Composable
fun WelcomeScreen(vm: AppViewModel, prefs: Prefs, onDone: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var ready by rememberSaveable { mutableStateOf(false) }
    var labels by rememberSaveable { mutableStateOf(prefs.labels.ifEmpty { StarterLabels.take(3) + "Water" }) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    fun finish() {
        vm.edit { setSavedDescriptions(labels) }
        onDone()
    }

    BackHandler(step > 0) { step-- }
    val wash = animateFloatAsState(if (ready) 1f else 0f, tween(900), label = "wash")
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Wash(colors.brand.cardGlow.copy(alpha = 0.42f), colors.brand.cardShade.copy(alpha = 0.4f), Modifier.graphicsLayer { alpha = wash.value })
        AnimatedContent(
            step, Modifier.fillMaxSize().systemBarsPadding().padding(bottom = 104.dp),
            transitionSpec = {
                val forward = if ((targetState > initialState) != rtl) 1 else -1
                (slideInHorizontally(tween(480, easing = Smooth)) { it / 2 * forward } + fadeIn(tween(340))) togetherWith
                    (slideOutHorizontally(tween(480, easing = Smooth)) { -it / 2 * forward } + fadeOut(tween(220)))
            }, label = "step"
        ) { shown ->
            when (shown) {
                0 -> Welcome(ready) { ready = true }
                1 -> StepPage("Choose your language") {
                    val arabic = LocalArabic.current
                    Options(listOf("English" to null, "العربية" to null), if (arabic) 1 else 0) { i -> vm.edit { setLanguage(if (i == 0) AppLanguage.ENGLISH else AppLanguage.ARABIC) } }
                }
                2 -> StepPage("Your main currency", "You can still use the others any time.") {
                    val codes = listOf("DZD", "EUR", "USD")
                    Options(listOf("Algerian dinar" to "DZD", "Euro" to "EUR", "US dollar" to "USD"), codes.indexOf(prefs.defaultCurrency)) { i -> vm.edit { setDefaultCurrency(codes[i]) } }
                }
                3 -> StepPage("Pick your color") {
                    val brand = colors.brand
                    Box(Modifier.size(128.dp).clip(RoundedCornerShape(30.dp)).brandCard(brand.card, brand.cardGlow, brand.cardShade), contentAlignment = Alignment.Center) {
                        LogoMark(76.dp, ink = Color.White, slice = brand.slice)
                    }
                    Spacer(Modifier.height(40.dp))
                    AppAccent.entries.chunked(3).forEach { row ->
                        Row(Modifier.padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            row.forEach { a ->
                                AccentDot(a, a == prefs.accent, 64) {
                                    vm.edit { setAccent(a) }
                                    LauncherIcon.apply(context, a)
                                }
                            }
                        }
                    }
                }
                4 -> StepPage("What do you buy often?", "These become one-tap labels when you add an expense.") {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        (StarterLabels + labels.filter { it !in StarterLabels }).forEach { l -> Choice(l, l in labels) { labels = if (l in labels) labels - l else labels + l } }
                    }
                }
                5 -> StepPage("Money from others stays separate", "Your brother gives you 6,000 to shop. Spend some and watch what's left.") { TryIt() }
                else -> Box(Modifier.fillMaxSize().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedLogo(124.dp)
                        Text("You're ready", style = Type.large, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 36.dp))
                        Text("Everything stays on this phone. Tap + to add your first one.", style = Type.headline.copy(fontWeight = Type.body.fontWeight), color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }
        AnimatedVisibility(step > 0, Modifier.statusBarsPadding(), enter = fadeIn(tween(300)), exit = fadeOut(tween(200))) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(76.dp)) { Box(Modifier.size(44.dp).tap { if (step > 0) step-- }, contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_chevron_back_outline, colors.accent, size = 27.dp, mirror = true, label = "Back") } }
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    for (i in 1..LAST) Box(Modifier.size(22.dp, 4.dp).clip(CircleShape).background(if (i <= step) colors.accent else colors.fillStrong))
                }
                Box(Modifier.width(76.dp), contentAlignment = Alignment.CenterEnd) {
                    if (step < LAST) Box(Modifier.height(44.dp).tap { finish() }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { Text("Skip", style = Type.headline.copy(fontWeight = Type.body.fontWeight), color = colors.accent, maxLines = 1) }
                }
            }
        }
        AnimatedVisibility(
            ready, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 26.dp),
            enter = fadeIn(tween(500, 250)) + slideInVertically(tween(600, 200, Smooth)) { it / 2 }
        ) {
            PrimaryButton(if (step == 0) "Get started" else if (step == LAST) "Start" else "Continue", Modifier.fillMaxWidth().widthIn(max = 520.dp).semantics { testTag = "next" }) {
                if (step < LAST) step++ else finish()
            }
        }
    }
}

@Composable
private fun Welcome(ready: Boolean, onDrawn: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(0.42f))
        if (ready) LogoMark(132.dp) else AnimatedLogo(132.dp, onDone = onDrawn)
        Box(Modifier.weight(0.58f)) {
            androidx.compose.animation.AnimatedVisibility(ready, enter = fadeIn(tween(600, 100)) + slideInVertically(tween(700, 100, Smooth)) { it / 5 }) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Welcome", style = Type.large, modifier = Modifier.padding(top = 44.dp))
                    Text("See what's yours, and what you're holding for others.", style = Type.headline.copy(fontWeight = Type.body.fontWeight), color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).widthIn(max = 310.dp))
                }
            }
        }
    }
}

@Composable
private fun StepPage(title: String, body: String? = null, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints {
        val height = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = height).padding(start = 24.dp, end = 24.dp, top = 84.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = Type.large.copy(fontSize = Type.ring.fontSize * 1.06f), textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 330.dp))
            if (body != null) Text(body, style = Type.headline.copy(fontWeight = Type.body.fontWeight), color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp).widthIn(max = 320.dp))
            Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
    }
}

@Composable
private fun Options(items: List<Pair<String, String?>>, selected: Int, onSelect: (Int) -> Unit) {
    Group {
        items.forEachIndexed { i, (label, detail) ->
            ListRow(
                label, subtitle = detail, divider = i > 0, dividerInset = 16.dp, minHeight = 66.dp, titleStyle = Type.headline.copy(fontWeight = Type.body.fontWeight), translateTitle = detail != null,
                trailing = if (i == selected) ({ Glyph(R.drawable.ic_checkmark_outline, colors.accent, size = 24.dp) }) else null
            ) { onSelect(i) }
        }
    }
}

@Composable
private fun TryIt() {
    var spent by rememberSaveable { mutableStateOf(false) }
    Ring(if (spent) 5050f / 6000f else 1f, Color(0xFFFF9F0A), 216.dp, 22.dp) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            RollingText(if (spent) "5,050 DZD" else "6,000 DZD", Type.ring.copy(fontSize = Type.ring.fontSize * 0.92f), colors.ink)
            Text("left of 6,000", style = Type.small, color = colors.dim)
        }
    }
    Box(Modifier.height(104.dp), contentAlignment = Alignment.Center) {
        if (!spent) SecondaryButton("Spend 950 on olives", Modifier.width(230.dp)) { spent = true }
        androidx.compose.animation.AnimatedVisibility(spent, enter = fadeIn(tween(250)) + slideInVertically(tween(450, easing = Smooth)) { -it }) {
            RawText("\u200E−950 DZD", style = Type.title, color = colors.negative)
        }
    }
}
