package app.moneymanager.ui.kit

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.core.view.WindowCompat
import app.moneymanager.ui.i18n.Text
import app.moneymanager.ui.theme.Smooth
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AlertRequest(val title: String, val body: String?, val action: String, val destructive: Boolean, val onConfirm: () -> Unit)

class ToastRequest(val text: String, val onUndo: (() -> Unit)?)

class Overlays(private val scope: CoroutineScope) {
    internal val progress = Animatable(0f)
    internal var sheet by mutableStateOf<(@Composable () -> Unit)?>(null)
    internal var sheetId by mutableIntStateOf(0)
    internal var sheetHeight by mutableIntStateOf(1)
    internal var alert by mutableStateOf<AlertRequest?>(null)
    internal var toast by mutableStateOf<ToastRequest?>(null)

    fun show(content: @Composable () -> Unit) {
        toast = null
        sheet = content
        sheetId++
        scope.launch { progress.animateTo(1f, tween(480, easing = Smooth)) }
    }

    fun dismiss() {
        if (sheet == null) return
        val leaving = sheetId
        scope.launch {
            progress.animateTo(0f, tween(360, easing = Smooth))
            if (sheetId == leaving) sheet = null
        }
    }

    fun confirm(title: String, body: String? = null, action: String = "Delete", destructive: Boolean = true, onConfirm: () -> Unit) {
        alert = AlertRequest(title, body, action, destructive, onConfirm)
    }

    fun toast(text: String, onUndo: (() -> Unit)? = null) {
        toast = ToastRequest(text, onUndo)
    }

    internal fun drag(delta: Float) {
        scope.launch { progress.snapTo((progress.value - delta / sheetHeight).coerceIn(0f, 1f)) }
    }

    internal fun release(velocity: Float) {
        if (progress.value < 0.72f || velocity > 1100f) dismiss()
        else scope.launch { progress.animateTo(1f, tween(320, easing = Smooth)) }
    }
}

val LocalOverlays = staticCompositionLocalOf<Overlays> { error("No overlays") }

@Composable
fun OverlayHost(content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val overlays = remember { Overlays(scope) }
    val activity = LocalActivity.current
    val dark = colors.dark
    val covered = overlays.sheet != null
    LaunchedEffect(covered, dark) {
        val window = activity?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !dark && !covered
    }
    CompositionLocalProvider(LocalOverlays provides overlays) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val p = overlays.progress.value
                    if (p > 0f) {
                        scaleX = 1f - 0.07f * p
                        scaleY = 1f - 0.07f * p
                        translationY = 8.dp.toPx() * p
                        shape = RoundedCornerShape(38.dp * p)
                        clip = true
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val radius = 14.dp.toPx() * p
                            renderEffect = if (radius > 0.5f) BlurEffect(radius, radius, TileMode.Decal) else null
                        }
                    }
                }
            ) { content() }
            SheetLayer(overlays)
            ToastLayer(overlays, Modifier.align(Alignment.BottomCenter))
            AlertLayer(overlays)
        }
    }
}

@Composable
private fun SheetLayer(overlays: Overlays) {
    val sheet = overlays.sheet ?: return
    val focus = LocalFocusManager.current
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.94f).dp
    fun close() {
        focus.clearFocus()
        overlays.dismiss()
    }
    BackHandler(onBack = ::close)
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = overlays.progress.value }.background(Color.Black.copy(alpha = 0.42f))
                .pointerInput(Unit) { detectTapGestures { close() } }
        )
        val shape = RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp)
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().widthIn(max = 560.dp)
                .graphicsLayer { translationY = (1f - overlays.progress.value) * overlays.sheetHeight }
                .onSizeChanged { overlays.sheetHeight = it.height.coerceAtLeast(1) }
                .clip(shape).background(colors.sheet.copy(alpha = if (colors.dark) 0.93f else 0.98f))
                .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
                .heightIn(max = maxHeight).navigationBarsPadding().imePadding()
        ) {
            Box(
                Modifier.fillMaxWidth().height(24.dp).draggable(
                    rememberDraggableState { overlays.drag(it) }, Orientation.Vertical, onDragStopped = { velocity -> overlays.release(velocity) }
                ),
                contentAlignment = Alignment.Center
            ) { Box(Modifier.size(38.dp, 5.dp).clip(CircleShape).background(colors.faint)) }
            key(overlays.sheetId) { sheet() }
        }
    }
}

@Composable
private fun AlertLayer(overlays: Overlays) {
    val request = overlays.alert
    var last by remember { mutableStateOf<AlertRequest?>(null) }
    if (request != null) last = request
    if (request != null) BackHandler { overlays.alert = null }
    AnimatedVisibility(request != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
        val shown = last ?: return@AnimatedVisibility
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) { detectTapGestures { overlays.alert = null } },
            contentAlignment = Alignment.Center
        ) {
            Column(
                Modifier.animateEnterExit(scaleIn(tween(260, easing = Smooth), 1.12f), scaleOut(tween(140), 0.96f))
                    .padding(36.dp).widthIn(max = 330.dp).clip(RoundedCornerShape(32.dp)).background(colors.sheet)
                    .pointerInput(Unit) { detectTapGestures { } }.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(shown.title, style = Type.headline, textAlign = TextAlign.Center)
                if (shown.body != null) Text(shown.body, style = Type.small, color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("Cancel", Modifier.weight(1f)) { overlays.alert = null }
                    PrimaryButton(
                        shown.action, Modifier.weight(1f),
                        container = if (shown.destructive) colors.negative else colors.accent,
                        content = if (shown.destructive) colors.onNegative else colors.onAccent
                    ) {
                        overlays.alert = null
                        shown.onConfirm()
                    }
                }
            }
        }
    }
}

@Composable
private fun ToastLayer(overlays: Overlays, modifier: Modifier) {
    val request = overlays.toast
    var last by remember { mutableStateOf<ToastRequest?>(null) }
    if (request != null) last = request
    LaunchedEffect(request) {
        if (request != null) {
            delay(5_000)
            if (overlays.toast === request) overlays.toast = null
        }
    }
    AnimatedVisibility(
        request != null, modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 80.dp),
        enter = slideInVertically(tween(420, easing = Smooth)) { it / 2 } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(220)) { it / 3 } + fadeOut(tween(180))
    ) {
        val shown = last ?: return@AnimatedVisibility
        Row(
            Modifier.fillMaxWidth().widthIn(max = 520.dp).shadow(12.dp, CircleShape).clip(CircleShape)
                .background(if (colors.dark) Color(0xFF2C2C30) else Color.White).padding(start = 20.dp, end = 6.dp).height(54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(shown.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (shown.onUndo != null) Box(
                Modifier.height(44.dp).tap {
                    overlays.toast = null
                    shown.onUndo.invoke()
                }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center
            ) { Text("Undo", style = Type.bodyStrong, color = colors.accent) }
        }
    }
}

class SheetAction(val label: String, @DrawableRes val icon: Int, val destructive: Boolean = false, val onClick: () -> Unit)

@Composable
fun ActionList(title: String?, actions: List<SheetAction>, note: String? = null) {
    val overlays = LocalOverlays.current
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
        if (title != null) Text(title, style = Type.headline, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = if (note == null) 18.dp else 4.dp))
        if (note != null) Text(note, style = Type.small, color = colors.dim, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp))
        Group(container = colors.fill) {
            actions.forEachIndexed { i, a ->
                val tint = if (a.destructive) colors.negative else colors.ink
                ListRow(
                    a.label, divider = i > 0, dividerInset = 16.dp, minHeight = 56.dp, titleColor = tint,
                    trailing = { Glyph(a.icon, tint, size = 22.dp) }
                ) {
                    overlays.dismiss()
                    a.onClick()
                }
            }
        }
    }
}
