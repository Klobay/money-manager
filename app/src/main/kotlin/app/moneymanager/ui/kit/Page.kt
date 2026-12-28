package app.moneymanager.ui.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.theme.Palette
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import androidx.compose.material3.Text as RawText

val LocalBarInset = compositionLocalOf { 0.dp }

fun frost(palette: Palette) = HazeStyle(
    backgroundColor = palette.background,
    tints = listOf(HazeTint(palette.bar.copy(alpha = if (palette.dark) 0.66f else 0.72f))),
    blurRadius = 24.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(palette.bar.copy(alpha = 0.97f))
)

@Composable
fun Page(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    translateTitle: Boolean = true,
    largeTitle: Boolean = true,
    washFirst: Color = colors.brand.cardGlow.copy(alpha = if (colors.dark) 0.40f else 0.12f),
    washSecond: Color = colors.brand.cardShade.copy(alpha = if (colors.dark) 0.36f else 0.08f),
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit
) {
    val haze = remember { HazeState() }
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val threshold = with(LocalDensity.current) { 36.dp.roundToPx() }
    val scrolled by remember(state) { derivedStateOf { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > threshold } }
    val barAlpha = animateFloatAsState(if (scrolled) 1f else 0f, tween(200), label = "bar")
    val palette = colors
    val ownHeader = header != null

    Box(modifier.fillMaxSize().background(palette.background)) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            Wash(washFirst, washSecond)
            LazyColumn(
                Modifier.fillMaxSize(), state = state,
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = statusBar + if (ownHeader) 6.dp else 52.dp,
                    bottom = navigationBar + LocalBarInset.current + 32.dp
                )
            ) {
                item(key = "page-title", contentType = "title") {
                    if (header != null) Box(Modifier.graphicsLayer {
                        alpha = if (state.firstVisibleItemIndex > 0) 0f else 1f - (state.firstVisibleItemScrollOffset / 26.dp.toPx()).coerceIn(0f, 1f)
                    }) { header() }
                    else if (largeTitle) Text(
                        title, style = Type.large, translate = translateTitle,
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 14.dp).semantics { heading() }
                    )
                }
                content()
            }
        }
        Box(
            Modifier.fillMaxWidth().height(if (ownHeader) statusBar else statusBar + 52.dp)
                .graphicsLayer { alpha = barAlpha.value }
                .then(if (scrolled) Modifier.hazeEffect(haze, frost(palette)) else Modifier)
        )
        if (LocalBarInset.current == 0.dp) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(navigationBar + 20.dp)
                .background(Brush.verticalGradient(0f to Color.Transparent, 0.4f to palette.background.copy(alpha = 0.92f), 1f to palette.background))
        )
        if (!ownHeader) Box(Modifier.fillMaxWidth().padding(top = statusBar).height(52.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
            if (onBack != null) Row(
                Modifier.align(Alignment.CenterStart).height(44.dp).tap(onClick = onBack), verticalAlignment = Alignment.CenterVertically
            ) {
                Glyph(R.drawable.ic_chevron_back_outline, palette.accent, size = 27.dp, mirror = true)
                Text("Back", style = Type.body.copy(fontSize = Type.headline.fontSize), color = palette.accent)
            }
            Text(
                title, style = Type.headline, maxLines = 1, overflow = TextOverflow.Ellipsis, translate = translateTitle, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 92.dp).graphicsLayer {
                    alpha = barAlpha.value
                    translationY = (1 - barAlpha.value) * 6.dp.toPx()
                }
            )
            if (trailing != null) Row(Modifier.align(Alignment.CenterEnd), content = trailing)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, top: Dp = 30.dp, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = top, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Type.title, modifier = Modifier.weight(1f).semantics { heading() })
        trailing?.invoke()
    }
}

@Composable
fun Group(modifier: Modifier = Modifier, container: Color = colors.group, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(container), content = content)
}

fun Modifier.rowDivider(color: Color, inset: Dp): Modifier = drawBehind {
    val from = inset.toPx()
    val to = 16.dp.toPx()
    val rtl = layoutDirection == LayoutDirection.Rtl
    drawLine(color, Offset(if (rtl) to else from, 0f), Offset(size.width - if (rtl) from else to, 0f), 0.7.dp.toPx())
}

fun groupShape(first: Boolean, last: Boolean) = RoundedCornerShape(
    topStart = if (first) 24.dp else 0.dp, topEnd = if (first) 24.dp else 0.dp,
    bottomStart = if (last) 24.dp else 0.dp, bottomEnd = if (last) 24.dp else 0.dp
)

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    valueColor: Color = colors.ink,
    divider: Boolean = false,
    dividerInset: Dp = 68.dp,
    chevron: Boolean = false,
    minHeight: Dp = 60.dp,
    titleStyle: TextStyle = Type.bodyMedium,
    valueStyle: TextStyle = Type.bodyMedium,
    titleColor: Color = colors.ink,
    translateTitle: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press = colors.fill
    val shade = animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 0 else 280), label = "row")
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(source, null, role = Role.Button, onClick = onClick) else Modifier)
            .drawBehind { if (shade.value > 0f) drawRect(press, alpha = shade.value) }
            .then(if (divider) Modifier.rowDivider(colors.separator, dividerInset) else Modifier)
            .heightIn(min = minHeight).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = titleStyle, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis, translate = translateTitle)
            if (subtitle != null) Text(subtitle, style = Type.small, color = colors.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (value != null) RawText(value, style = valueStyle, color = valueColor, maxLines = 1)
        trailing?.invoke()
        if (chevron) Glyph(R.drawable.ic_chevron_forward_outline, colors.faint, size = 17.dp, mirror = true)
    }
}

@Composable
fun EmptyNote(title: String, body: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = Type.headline, textAlign = TextAlign.Center)
        if (body != null) Text(body, style = Type.body, color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}
