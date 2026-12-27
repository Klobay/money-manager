package app.moneymanager.ui.kit

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.moneymanager.ui.theme.AccentColors
import app.moneymanager.ui.theme.Smooth
import java.math.BigDecimal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val FRAME = 42L

@Composable
private fun animationsOn(): Boolean {
    val context = LocalContext.current
    return remember {
        if (Build.VERSION.SDK_INT >= 26) ValueAnimator.areAnimatorsEnabled()
        else Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

private class Totals(val key: String, val income: BigDecimal, val spent: BigDecimal)

private const val SOFT = 128

private fun soft(color: Color): ImageBitmap {
    val image = ImageBitmap(SOFT, SOFT)
    val half = SOFT / 2f
    val paint = Paint().apply { shader = RadialGradientShader(Offset(half, half), half, listOf(color, color.copy(alpha = 0f))) }
    Canvas(image).drawRect(0f, 0f, SOFT.toFloat(), SOFT.toFloat(), paint)
    return image
}

private fun DrawScope.blob(image: ImageBitmap, x: Float, y: Float, radius: Float, alpha: Float = 1f) {
    val side = (radius * 2).roundToInt()
    drawImage(image, dstOffset = IntOffset((x - radius).roundToInt(), (y - radius).roundToInt()), dstSize = IntSize(side, side), alpha = alpha)
}

@Composable
fun GlowCard(brand: AccentColors, moving: Boolean, key: String, income: BigDecimal?, spent: BigDecimal?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val time = remember { mutableFloatStateOf(0f) }
    val pulse = remember { Animatable(1f) }
    var pulseColor by remember { mutableStateOf(Color.Transparent) }
    var last by remember { mutableStateOf<Totals?>(null) }
    val animated = animationsOn()
    val light = remember(brand) { soft(lerp(brand.dark, brand.cardGlow, 0.88f)) }
    val shade = remember(brand) { soft(brand.cardShade) }
    val mid = remember(brand) { soft(brand.cardGlow.copy(alpha = 0.7f)) }
    val glow = remember(pulseColor) { soft(pulseColor) }
    val owner = LocalLifecycleOwner.current

    LaunchedEffect(moving, animated) {
        if (!moving || !animated) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var before = withInfiniteAnimationFrameMillis { it }
            while (true) {
                delay(FRAME)
                withInfiniteAnimationFrameMillis { now ->
                    time.floatValue += (now - before).coerceIn(0L, 100L) / 1000f
                    before = now
                }
            }
        }
    }
    LaunchedEffect(key, income, spent) {
        if (income == null || spent == null) return@LaunchedEffect
        val before = last
        last = Totals(key, income, spent)
        if (before == null || before.key != key) return@LaunchedEffect
        pulseColor = when {
            spent > before.spent -> Color(0xFFC22F27)
            income > before.income -> Color(0xFF4ADE74)
            else -> return@LaunchedEffect
        }
        pulse.snapTo(0f)
        pulse.animateTo(1f, tween(1500, delayMillis = 200, easing = Smooth))
    }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).drawWithCache {
            val unit = size.width / 361f
            val radius = 150f * unit
            val base = lerp(Color.Black, brand.card, 0.82f)
            val dark = Brush.verticalGradient(0.34f to Color.Transparent, 0.82f to Color.Black.copy(alpha = 0.29f))
            val w = size.width
            val h = size.height
            onDrawBehind {
                fun swing(seconds: Float) = (0.5f - 0.5f * cos(PI * time.floatValue / seconds)).toFloat()
                drawRect(base)
                swing(17f).let { blob(shade, (40f + 130f * it) * unit, h - (20f + 50f * it) * unit, radius * (1f + 0.2f * it)) }
                swing(21f).let { blob(mid, w * 0.1f + radius + 110f * unit * it, (30f + 80f * it) * unit, radius * (1f - 0.2f * it)) }
                swing(13f).let { blob(light, w - (60f + 120f * it) * unit, 60f * unit * it, radius * (1f + 0.25f * it)) }
                val p = pulse.value
                if (p > 0f && p < 1f) blob(glow, w / 2, h, 190f * unit * (0.3f + 1.05f * p), if (p < 0.25f) 0.8f * p / 0.25f else 0.8f * (1f - p) / 0.75f)
                drawRect(dark)
            }
        },
        content = content
    )
}
