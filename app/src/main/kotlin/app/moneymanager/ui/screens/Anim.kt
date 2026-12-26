package app.moneymanager.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text as M3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.moneymanager.domain.Money
import java.math.BigDecimal
import kotlinx.coroutines.delay

fun Modifier.staggerIn(index: Int, played: MutableSet<Any>, key: Any): Modifier = composed {
    val already = remember { key in played }
    val a = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!already) {
            delay(index.coerceIn(0, 8) * 50L)
            a.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        played.add(key)
    }
    graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * 32.dp.toPx()
    }
}

@Composable
fun AnimatedMoney(target: BigDecimal, currency: String, style: TextStyle, color: Color) {
    var start by remember { mutableStateOf(BigDecimal.ZERO) }
    var goal by remember { mutableStateOf(BigDecimal.ZERO) }
    val p = remember { Animatable(1f) }
    LaunchedEffect(target) {
        val shownNow = if (p.value >= 1f) goal else start + (goal - start).multiply(BigDecimal(p.value.toDouble()))
        start = shownNow
        goal = target
        p.snapTo(0f)
        p.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val shown = if (p.value >= 1f) goal else start + (goal - start).multiply(BigDecimal(p.value.toDouble()))
    M3Text(Money.format(shown.setScale(2, java.math.RoundingMode.HALF_UP), currency), style = style, color = color, maxLines = 1)
}
