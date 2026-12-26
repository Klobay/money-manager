package app.moneymanager

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.moneymanager.data.AppLanguage
import app.moneymanager.data.ThemeMode
import app.moneymanager.ui.i18n.LocalArabic
import app.moneymanager.ui.AppRoot
import app.moneymanager.ui.theme.MoneyManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MoneyManagerApp
        val initialMode = runBlocking { app.settings.theme.first() }
        val initialLang = runBlocking { app.settings.language.first() }
        val initialAccent = runBlocking { app.settings.accent.first() }
        setContent {
            val mode by app.settings.theme.collectAsStateWithLifecycle(initialMode)
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val accent by app.settings.accent.collectAsStateWithLifecycle(initialAccent)
            val lang by app.settings.language.collectAsStateWithLifecycle(initialLang)
            val arabic = when (lang) {
                AppLanguage.SYSTEM -> java.util.Locale.getDefault().language == "ar"
                AppLanguage.ARABIC -> true
                AppLanguage.ENGLISH -> false
            }
            CompositionLocalProvider(
                LocalLayoutDirection provides (if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr),
                LocalArabic provides arabic
            ) { MoneyManagerTheme(dark, accent) { AppRoot() } }
        }
    }
}
