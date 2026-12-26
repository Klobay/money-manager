package app.moneymanager.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppAccent(val label: String) {
    TEAL("Teal"), BLUE("Blue"), PURPLE("Violet"), ROSE("Rose"), ORANGE("Orange"), GREEN("Green")
}

enum class AppLanguage { SYSTEM, ENGLISH, ARABIC }

object NavConfig {
    val ids = listOf("transactions", "budgets", "goals", "debts", "people", "reports")
    val defaultEnabled = listOf("transactions", "budgets", "goals")
    const val MAX = 3

    fun order(csv: String?): List<String> {
        val saved = csv.orEmpty().split(',').filter { it in ids }.distinct()
        return saved + ids.filter { it !in saved }
    }

    fun enabled(csv: String?): List<String> {
        val saved = csv.orEmpty().split(',').filter { it in ids }.distinct().take(MAX)
        return if (csv == null) defaultEnabled else saved
    }
}

class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val languageKey = stringPreferencesKey("language")
    private val currencyKey = stringPreferencesKey("default_currency")
    private val hideBalanceKey = booleanPreferencesKey("hide_balance")
    private val homeCurrencyKey = stringPreferencesKey("home_currency")
    private val accentKey = stringPreferencesKey("accent")
    private val homeCurrenciesKey = stringPreferencesKey("home_currencies")
    private val descriptionsKey = stringPreferencesKey("saved_descriptions")
    private val navOrderKey = stringPreferencesKey("nav_order")
    private val navEnabledKey = stringPreferencesKey("nav_enabled")
    private val onboardingCompleteKey = booleanPreferencesKey("onboarding_complete")

    val theme: Flow<ThemeMode> = context.store.data.map { p -> p[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK }
    val accent: Flow<AppAccent> = context.store.data.map { p -> p[accentKey]?.let { runCatching { AppAccent.valueOf(it) }.getOrNull() } ?: AppAccent.TEAL }
    val language: Flow<AppLanguage> = context.store.data.map { p -> p[languageKey]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.SYSTEM }
    val defaultCurrency: Flow<String> = context.store.data.map { it[currencyKey] ?: "DZD" }

    val homeCurrencies: Flow<List<String>> = context.store.data.map { p ->
        val def = p[currencyKey] ?: "DZD"
        val saved = p[homeCurrenciesKey]?.split(',')?.filter { it in app.moneymanager.domain.Money.SUPPORTED }.orEmpty()
        val base = if (saved.isEmpty()) app.moneymanager.domain.Money.SUPPORTED else saved
        app.moneymanager.domain.Money.SUPPORTED.filter { it in base || it == def }
    }

    val hideBalance: Flow<Boolean> = context.store.data.map { it[hideBalanceKey] ?: false }
    val homeCurrency: Flow<String> = context.store.data.map { it[homeCurrencyKey] ?: it[currencyKey] ?: "DZD" }

    val savedDescriptions: Flow<List<String>> = context.store.data.map { p ->
        p[descriptionsKey].orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    val navOrder: Flow<List<String>> = context.store.data.map { NavConfig.order(it[navOrderKey]) }
    val navEnabled: Flow<List<String>> = context.store.data.map { NavConfig.enabled(it[navEnabledKey]) }
    val onboardingComplete: Flow<Boolean> = context.store.data.map { it[onboardingCompleteKey] ?: false }

    suspend fun hasPriorConfiguration(): Boolean {
        val p = context.store.data.first()
        return p[themeKey] != null || p[languageKey] != null || p[currencyKey] != null || p[accentKey] != null ||
            p[hideBalanceKey] != null || p[homeCurrencyKey] != null || p[homeCurrenciesKey] != null || p[descriptionsKey] != null ||
            p[navOrderKey] != null || p[navEnabledKey] != null
    }

    suspend fun setOnboardingComplete(value: Boolean) {
        context.store.edit { it[onboardingCompleteKey] = value }
    }

    suspend fun setNav(order: List<String>, enabled: List<String>) {
        context.store.edit {
            it[navOrderKey] = order.joinToString(",")
            it[navEnabledKey] = enabled.joinToString(",")
        }
    }

    suspend fun setSavedDescriptions(list: List<String>) { context.store.edit { it[descriptionsKey] = list.joinToString("\n") } }
    suspend fun setHideBalance(v: Boolean) { context.store.edit { it[hideBalanceKey] = v } }
    suspend fun setHomeCurrency(c: String) { context.store.edit { it[homeCurrencyKey] = c } }
    suspend fun setAccent(a: AppAccent) { context.store.edit { it[accentKey] = a.name } }
    suspend fun setTheme(mode: ThemeMode) { context.store.edit { it[themeKey] = mode.name } }
    suspend fun setLanguage(l: AppLanguage) { context.store.edit { it[languageKey] = l.name } }
    suspend fun setHomeCurrencies(list: List<String>) { context.store.edit { it[homeCurrenciesKey] = list.joinToString(",") } }
    suspend fun setDefaultCurrency(code: String) {
        context.store.edit {
            it[currencyKey] = code
            it[homeCurrencyKey] = code
        }
    }
}
