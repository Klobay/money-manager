package app.moneymanager.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import app.moneymanager.data.AppAccent
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E), onPrimary = Color.White,
    primaryContainer = Color(0xFFD3F4EE), onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF0F766E), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F4EE), onSecondaryContainer = Color(0xFF042F2E),
    background = Color(0xFFF4F7F8), onBackground = Color(0xFF15202A),
    surface = Color(0xFFFBFCFD), onSurface = Color(0xFF15202A),
    surfaceVariant = Color(0xFFE9EFF2), onSurfaceVariant = Color(0xFF667680),
    surfaceTint = Color.Transparent,
    surfaceContainer = Color(0xFFF9FBFC), surfaceContainerHigh = Color(0xFFF0F4F6), surfaceContainerHighest = Color(0xFFE8EEF1),
    outline = Color(0xFFD5DFE4), outlineVariant = Color(0xFFE5EBEE),
    error = Color(0xFFB91C1C), errorContainer = Color(0xFFFEE2E2), onErrorContainer = Color(0xFF7F1D1D)
)

// Charcoal-navy surfaces with a bright mint accent, matching the new welcome flow.
private val DarkColors = darkColorScheme(
    primary = Color(0xFF59E1CF), onPrimary = Color(0xFF053A38),
    primaryContainer = Color(0xFF184C4B), onPrimaryContainer = Color(0xFFC3FFF5),
    secondary = Color(0xFF59E1CF), onSecondary = Color(0xFF053A38),
    secondaryContainer = Color(0xFF184C4B), onSecondaryContainer = Color(0xFFC3FFF5),
    background = Color(0xFF0C121A), onBackground = Color(0xFFF2F6F8),
    surface = Color(0xFF121B26), onSurface = Color(0xFFF2F6F8),
    surfaceVariant = Color(0xFF202C39), onSurfaceVariant = Color(0xFFA5B2BD),
    surfaceTint = Color.Transparent,
    surfaceDim = Color(0xFF0A1017), surfaceBright = Color(0xFF2C3946),
    surfaceContainerLowest = Color(0xFF091019), surfaceContainerLow = Color(0xFF101923),
    surfaceContainer = Color(0xFF151F2B), surfaceContainerHigh = Color(0xFF1B2734), surfaceContainerHighest = Color(0xFF243241),
    outline = Color(0xFF4B5B69), outlineVariant = Color(0xFF2A3846),
    error = Color(0xFFF87171), errorContainer = Color(0xFF5A2A2A), onErrorContainer = Color(0xFFFEE2E2)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(9.dp),
    small = RoundedCornerShape(13.dp),
    medium = RoundedCornerShape(17.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

val AmountLarge = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp, fontFeatureSettings = "tnum")
val AmountTitle = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
val AmountMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

class AccentPalette(
    val light: Color, val lightContainer: Color, val onLightContainer: Color,
    val dark: Color, val onDark: Color, val darkContainer: Color, val onDarkContainer: Color,
    val heroStart: Color, val heroEnd: Color
)

private fun accentBase(a: AppAccent): Color = when (a) {
    AppAccent.TEAL -> Color(0xFF0F766E)
    AppAccent.BLUE -> Color(0xFF1D4ED8)
    AppAccent.PURPLE -> Color(0xFF7C3AED)
    AppAccent.ROSE -> Color(0xFFE11D48)
    AppAccent.ORANGE -> Color(0xFFEA580C)
    AppAccent.GREEN -> Color(0xFF16A34A)
}

fun AppAccent.palette(): AccentPalette {
    val b = accentBase(this)
    val hero = if (this == AppAccent.TEAL) Color(0xFF13AFA5) else b
    return AccentPalette(
        light = b, lightContainer = lerp(b, Color.White, 0.86f), onLightContainer = lerp(b, Color.Black, 0.72f),
        dark = lerp(b, Color.White, 0.38f), onDark = lerp(b, Color.Black, 0.85f),
        darkContainer = lerp(b, Color.Black, 0.62f), onDarkContainer = lerp(b, Color.White, 0.85f),
        heroStart = hero, heroEnd = lerp(hero, Color.Black, 0.34f)
    )
}

val LocalAccent = staticCompositionLocalOf { AppAccent.TEAL.palette() }

object MoneyColors {
    val positiveLight = Color(0xFF15803D)
    val positiveDark = Color(0xFF4ADE80)
    val warning = Color(0xFFD97706)
    val heroStart = Color(0xFF0F766E)
    val heroEnd = Color(0xFF155E75)
}

@Composable
@ReadOnlyComposable
fun positiveColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) MoneyColors.positiveDark else MoneyColors.positiveLight

@Composable
fun MoneyManagerTheme(dark: Boolean = isSystemInDarkTheme(), accent: AppAccent = AppAccent.TEAL, content: @Composable () -> Unit) {
    val palette = remember(accent) { accent.palette() }
    val colors = remember(dark, accent) {
        if (dark) DarkColors.copy(
            primary = palette.dark, onPrimary = palette.onDark, primaryContainer = palette.darkContainer, onPrimaryContainer = palette.onDarkContainer,
            secondary = palette.dark, onSecondary = palette.onDark, secondaryContainer = palette.darkContainer, onSecondaryContainer = palette.onDarkContainer
        ) else LightColors.copy(
            primary = palette.light, primaryContainer = palette.lightContainer, onPrimaryContainer = palette.onLightContainer,
            secondary = palette.light, secondaryContainer = palette.lightContainer, onSecondaryContainer = palette.onLightContainer
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.surface.toArgb()
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(colors.background.toArgb()))
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalAccent provides palette) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
