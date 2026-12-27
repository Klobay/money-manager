package app.moneymanager.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.moneymanager.R
import app.moneymanager.ui.theme.Type
import app.moneymanager.ui.theme.colors
import androidx.compose.material3.Text as RawText

const val PIN_LENGTH = 4

@Composable
fun PadKey(tag: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val fill = colors.fillStrong
    val shade = animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 0 else 320), label = "key")
    Box(modifier.semantics { testTag = tag }.clickable(source, null, enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = shade.value }.clip(CircleShape).background(fill))
        content()
    }
}

@Composable
fun PinDots(count: Int, wrong: Int, modifier: Modifier = Modifier) {
    val shake = remember { Animatable(0f) }
    LaunchedEffect(wrong) {
        if (wrong == 0) return@LaunchedEffect
        for (x in listOf(-12f, 10f, -7f, 4f, 0f)) shake.animateTo(x, tween(55))
    }
    Row(
        modifier.graphicsLayer { translationX = shake.value.dp.toPx() }.semantics { contentDescription = "$count / $PIN_LENGTH" },
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        repeat(PIN_LENGTH) { i ->
            val on = animateFloatAsState(if (i < count) 1f else 0f, tween(140), label = "dot$i")
            Box(Modifier.size(14.dp).clip(CircleShape).background(colors.fillStrong)) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = on.value; scaleX = 0.5f + 0.5f * on.value; scaleY = scaleX }.clip(CircleShape).background(colors.accent))
            }
        }
    }
}

@Composable
fun PinPad(pin: String, enabled: Boolean, modifier: Modifier = Modifier, onFingerprint: (() -> Unit)? = null, onChange: (String) -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxWidth().widthIn(max = 340.dp).graphicsLayer { alpha = if (enabled) 1f else 0.4f }) {
            listOf("123", "456", "789", "f0<").forEach { row ->
                Row {
                    row.forEach { c ->
                        val cell = Modifier.weight(1f).height(68.dp)
                        when (c) {
                            'f' -> if (onFingerprint != null) PadKey("pin-fingerprint", cell, enabled, onFingerprint) { Glyph(R.drawable.ic_finger_print, colors.accent, size = 32.dp, label = "Use fingerprint") } else Spacer(cell)
                            '<' -> PadKey("pin-delete", cell, enabled, { onChange(pin.dropLast(1)) }) { Glyph(R.drawable.ic_backspace_outline, colors.ink, size = 27.dp, label = "Delete") }
                            else -> PadKey("pin-$c", cell, enabled, { if (pin.length < PIN_LENGTH) onChange(pin + c) }) { RawText(c.toString(), style = Type.key) }
                        }
                    }
                }
            }
        }
    }
}
