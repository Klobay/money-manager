package app.moneymanager.ui.kit

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as RawText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.i18n.tr
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import kotlin.math.floor

@Composable
fun Modifier.tap(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val alpha = animateFloatAsState(if (pressed) 0.45f else 1f, tween(if (pressed) 40 else 220), label = "tap")
    return graphicsLayer { this.alpha = alpha.value }
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

@Composable
fun Glyph(@DrawableRes id: Int, color: Color, modifier: Modifier = Modifier, size: Dp = 24.dp, mirror: Boolean = false, label: String? = null) {
    val flip = mirror && LocalLayoutDirection.current == LayoutDirection.Rtl
    Image(
        painterResource(id), contentDescription = label?.let { tr(it) }, colorFilter = ColorFilter.tint(color),
        modifier = modifier.size(size).graphicsLayer { scaleX = if (flip) -1f else 1f }
    )
}

@Composable
fun GlyphButton(@DrawableRes id: Int, label: String, modifier: Modifier = Modifier, color: Color = colors.accent, size: Dp = 26.dp, mirror: Boolean = false, onClick: () -> Unit) {
    Box(modifier.size(44.dp).tap(onClick = onClick), contentAlignment = Alignment.Center) { Glyph(id, color, size = size, mirror = mirror, label = label) }
}

@Composable
fun GlyphCircle(@DrawableRes id: Int, color: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { Glyph(id, Color.White, size = size / 2) }
}

@Composable
fun GlyphSquare(@DrawableRes id: Int, color: Color) {
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(color), contentAlignment = Alignment.Center) { Glyph(id, Color.White, size = 19.dp) }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = colors.accent,
    content: Color = colors.onAccent,
    onClick: () -> Unit
) {
    Box(
        modifier.height(52.dp).tap(enabled, onClick).clip(CircleShape).background(if (enabled) container else colors.fillStrong),
        contentAlignment = Alignment.Center
    ) { Text(text, style = Type.headline, color = if (enabled) content else colors.dim, maxLines = 1) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, color: Color = colors.ink, onClick: () -> Unit) {
    PrimaryButton(text, modifier, container = colors.fillStrong, content = color, onClick = onClick)
}

private fun DrawScope.arc(color: Color, start: Float, sweep: Float, stroke: Float) = drawArc(
    color, start, sweep, false, Offset(stroke / 2, stroke / 2), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round)
)

@Composable
fun Ring(fraction: Float, color: Color, size: Dp, stroke: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(fraction) { shown.animateTo(fraction.coerceIn(0f, 1f), tween(850, easing = Smooth)) }
    Box(
        modifier.size(size).drawBehind {
            val width = stroke.toPx()
            arc(color.copy(alpha = 0.28f), 0f, 360f, width)
            if (shown.value > 0.001f) arc(color, -90f, 360f * shown.value, width)
        },
        contentAlignment = Alignment.Center, content = content
    )
}

private const val MARK_START = -96f
private const val MARK_SWEEP = -258f
private const val SLICE_START = -59f
private const val SLICE_SWEEP = 28f

@Composable
fun LogoMark(size: Dp, modifier: Modifier = Modifier, ink: Color = colors.ink, slice: Color = colors.accent, main: () -> Float = { 1f }, piece: () -> Float = { 1f }) {
    Canvas(modifier.size(size)) {
        val width = this.size.width * 36f / 186f
        if (main() > 0.001f) arc(ink, MARK_START, MARK_SWEEP * main(), width)
        if (piece() > 0.001f) arc(slice, SLICE_START, SLICE_SWEEP * piece(), width)
    }
}

@Composable
fun AnimatedLogo(size: Dp, modifier: Modifier = Modifier, quick: Boolean = false, onDone: () -> Unit = {}) {
    val main = remember { Animatable(0f) }
    val piece = remember { Animatable(0f) }
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) { piece.animateTo(1f, tween(if (quick) 200 else 400, delayMillis = if (quick) 300 else 700, easing = FastOutSlowInEasing)) }
    LaunchedEffect(Unit) {
        main.animateTo(1f, tween(if (quick) 420 else 900, easing = Smooth))
        kotlinx.coroutines.delay(if (quick) 90 else 250)
        done()
    }
    LogoMark(size, modifier, main = { main.value }, piece = { piece.value })
}

@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val digits = remember(style) { (0..9).map { measurer.measure(it.toString(), style) } }
    val density = LocalDensity.current
    val width = with(density) { digits.maxOf { it.size.width }.toDp() }
    val height = with(density) { digits.maxOf { it.size.height }.toDp() }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier.clearAndSetSemantics { contentDescription = text }) {
            text.forEachIndexed { i, c ->
                key(text.length - i) {
                    if (c in '0'..'9') {
                        val position = animateFloatAsState((c - '0').toFloat(), tween(550, easing = Smooth), label = "digit")
                        Canvas(Modifier.size(width, height).clipToBounds()) {
                            val low = floor(position.value).toInt().coerceIn(0, 9)
                            val shift = position.value - low
                            drawText(digits[low], color, Offset(0f, -shift * size.height))
                            if (shift > 0f && low < 9) drawText(digits[low + 1], color, Offset(0f, (1 - shift) * size.height))
                        }
                    } else RawText(c.toString(), style = style, color = color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
fun Wash(first: Color, second: Color, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().fillMaxHeight(0.62f).drawBehind {
        drawRect(Brush.radialGradient(listOf(first, Color.Transparent), Offset(size.width * 0.18f, 0f), size.width * 0.95f))
        drawRect(Brush.radialGradient(listOf(second, Color.Transparent), Offset(size.width, size.height * 0.1f), size.width * 0.8f))
    })
}

fun Modifier.brandCard(card: Color, glow: Color, shade: Color): Modifier = drawBehind {
    drawRect(card)
    drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), Offset(size.width * 0.88f, 0f), size.width * 0.8f))
    drawRect(Brush.radialGradient(listOf(shade, Color.Transparent), Offset(0f, size.height), size.width * 0.8f))
}
