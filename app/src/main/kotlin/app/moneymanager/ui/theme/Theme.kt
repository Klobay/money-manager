package app.moneymanager.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.moneymanager.R
import app.moneymanager.data.AppAccent

val Smooth = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

@Immutable
class AccentColors(val dark: Color, val light: Color, val onDark: Color, val card: Color, val cardGlow: Color, val cardShade: Color, val slice: Color)

fun AppAccent.colors(): AccentColors = when (this) {
    AppAccent.GREEN -> AccentColors(Color(0xFF30D158), Color(0xFF1E8E3E), Color(0xFF00230B), Color(0xFF0B5E2F), Color(0xFF17834A), Color(0xFF0A4A4A), Color(0xFF7DF0A3))
    AppAccent.TEAL -> AccentColors(Color(0xFF40C8E0), Color(0xFF0B7285), Color(0xFF00242B), Color(0xFF0B5A69), Color(0xFF16808F), Color(0xFF123F6B), Color(0xFF8BE9F7))
    AppAccent.BLUE -> AccentColors(Color(0xFF4C9BFF), Color(0xFF1F5FD0), Color(0xFF001B3D), Color(0xFF123F9C), Color(0xFF1F66D6), Color(0xFF2A2F86), Color(0xFFA9CBFF))
    AppAccent.PURPLE -> AccentColors(Color(0xFFC57CFF), Color(0xFF7A3CC4), Color(0xFF24003D), Color(0xFF56249A), Color(0xFF8140C9), Color(0xFF2C2A80), Color(0xFFDCB8FF))
    AppAccent.ROSE -> AccentColors(Color(0xFFFF6482), Color(0xFFC22A50), Color(0xFF3D000E), Color(0xFF94193D), Color(0xFFC93257), Color(0xFF5C1C6E), Color(0xFFFFB3C4))
    AppAccent.ORANGE -> AccentColors(Color(0xFFFF9F0A), Color(0xFFB25A00), Color(0xFF2E1B00), Color(0xFF95450A), Color(0xFFBD6410), Color(0xFF7A1F2C), Color(0xFFFFD08A))
}

@Immutable
class Palette(
    val dark: Boolean,
    val background: Color,
    val ink: Color,
    val dim: Color,
    val faint: Color,
    val separator: Color,
    val group: Color,
    val fill: Color,
    val fillStrong: Color,
    val raised: Color,
    val bar: Color,
    val sheet: Color,
    val accent: Color,
    val onAccent: Color,
    val positive: Color,
    val negative: Color,
    val onNegative: Color,
    val brand: AccentColors
)

private fun palette(dark: Boolean, accent: AppAccent): Palette {
    val brand = accent.colors()
    return if (dark) Palette(
        dark = true, background = Color.Black, ink = Color.White, dim = Color(0x9EEBEBF5), faint = Color(0x52EBEBF5),
        separator = Color(0x57787880), group = Color(0xFF1A1A1C), fill = Color(0x38767680), fillStrong = Color(0x57767680),
        raised = Color(0x8C787880), bar = Color(0xD6141416), sheet = Color(0xFF202023),
        accent = brand.dark, onAccent = brand.onDark, positive = Color(0xFF30D158), negative = Color(0xFFFF5F57), onNegative = Color(0xFF2B0300), brand = brand
    ) else Palette(
        dark = false, background = Color(0xFFF2F2F7), ink = Color.Black, dim = Color(0xA83C3C43), faint = Color(0x573C3C43),
        separator = Color(0x3D3C3C43), group = Color.White, fill = Color(0x1F767680), fillStrong = Color(0x33767680),
        raised = Color.White, bar = Color(0xD9F9F9FB), sheet = Color(0xFFF2F2F7),
        accent = brand.light, onAccent = Color.White, positive = Color(0xFF1E8E3E), negative = Color(0xFFD92D20), onNegative = Color.White, brand = brand
    )
}

val LocalPalette = staticCompositionLocalOf { palette(true, AppAccent.GREEN) }

val colors: Palette
    @Composable @ReadOnlyComposable get() = LocalPalette.current

@OptIn(ExperimentalTextApi::class)
private fun inter(weight: FontWeight) = Font(R.font.inter, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val Inter = FontFamily(inter(FontWeight.Normal), inter(FontWeight.Medium), inter(FontWeight.SemiBold), inter(FontWeight.Bold))

private fun style(size: Int, weight: FontWeight, tracking: Double, line: Double = 1.35) = TextStyle(
    fontFamily = Inter, fontSize = size.sp, fontWeight = weight, letterSpacing = tracking.em, lineHeight = (size * line).sp, fontFeatureSettings = "tnum"
)

object Type {
    val large = style(34, FontWeight.Bold, -0.032, 1.15)
    val hero = style(46, FontWeight.Bold, -0.05, 1.2)
    val entry = style(68, FontWeight.SemiBold, -0.06, 1.15)
    val ring = style(30, FontWeight.Bold, -0.045, 1.2)
    val figure = style(25, FontWeight.Bold, -0.04, 1.2)
    val key = style(28, FontWeight.Normal, 0.0, 1.2)
    val title = style(21, FontWeight.Bold, -0.025)
    val headline = style(17, FontWeight.SemiBold, -0.02)
    val body = style(16, FontWeight.Normal, -0.018)
    val bodyMedium = style(16, FontWeight.Medium, -0.018)
    val bodyStrong = style(16, FontWeight.SemiBold, -0.018)
    val small = style(14, FontWeight.Normal, -0.01)
    val tab = style(11, FontWeight.Medium, 0.0)
}

@Composable
fun MoneyManagerTheme(dark: Boolean, accent: AppAccent, content: @Composable () -> Unit) {
    val palette = remember(dark, accent) { palette(dark, accent) }
    val scheme = remember(palette) {
        if (dark) darkColorScheme(primary = palette.accent, background = palette.background, surface = palette.group, onSurface = palette.ink)
        else lightColorScheme(primary = palette.accent, background = palette.background, surface = palette.group, onSurface = palette.ink)
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalPalette provides palette, LocalContentColor provides palette.ink, LocalTextStyle provides Type.body, content = content
        )
    }
}

fun Color.over(other: Color, amount: Float): Color = lerp(other, this, amount)
