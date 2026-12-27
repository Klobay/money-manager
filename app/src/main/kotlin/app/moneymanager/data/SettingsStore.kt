package app.moneymanager.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.moneymanager.domain.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppAccent(val label: String) {
    GREEN("Green"), TEAL("Teal"), BLUE("Blue"), PURPLE("Violet"), ROSE("Rose"), ORANGE("Orange")
}

enum class AppLanguage { SYSTEM, ENGLISH, ARABIC }

object NavConfig {
    val ids = listOf("transactions", "budgets", "goals", "debts", "people", "reports")
    val defaultEnabled = listOf("transactions", "debts", "reports")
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

data class Prefs(
    val theme: ThemeMode,
    val accent: AppAccent,
    val language: AppLanguage,
    val defaultCurrency: String,
    val homeCurrency: String,
    val homeCurrencies: List<String>,
    val hideBalance: Boolean,
    val labels: List<String>,
    val navOrder: List<String>,
    val navEnabled: List<String>,
    val onboardingComplete: Boolean
)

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

    val prefs: Flow<Prefs> = context.store.data.map { p ->
        val currency = p[currencyKey] ?: "DZD"
        val chosen = p[homeCurrenciesKey]?.split(',')?.filter { it in Money.SUPPORTED }.orEmpty().ifEmpty { Money.SUPPORTED }
        val homeCurrencies = Money.SUPPORTED.filter { it in chosen || it == currency }
        Prefs(
            theme = p[themeKey].toEnum(ThemeMode.DARK),
            accent = p[accentKey].toEnum(AppAccent.GREEN),
            language = p[languageKey].toEnum(AppLanguage.SYSTEM),
            defaultCurrency = currency,
            homeCurrency = p[homeCurrencyKey]?.takeIf { it in homeCurrencies } ?: currency,
            homeCurrencies = homeCurrencies,
            hideBalance = p[hideBalanceKey] ?: false,
            labels = p[descriptionsKey].orEmpty().split('\n').map { it.trim() }.filter { it.isNotEmpty() },
            navOrder = NavConfig.order(p[navOrderKey]),
            navEnabled = NavConfig.enabled(p[navEnabledKey]),
            onboardingComplete = p[onboardingCompleteKey] ?: false
        )
    }.distinctUntilChanged()

    private inline fun <reified T : Enum<T>> String?.toEnum(fallback: T): T =
        this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: fallback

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
