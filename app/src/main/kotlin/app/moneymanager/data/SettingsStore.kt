package app.moneymanager.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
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
    val onboardingComplete: Boolean,
    val remindDebts: Boolean,
    val remindRepeats: Boolean,
    val remindBudgets: Boolean,
    val remindDaily: Boolean,
    val dailyHour: Int,
    val lock: Boolean,
    val fingerprint: Boolean,
    val lockAfter: Int,
    val outsideAmounts: Boolean,
    val backupFolder: String?,
    val lastBackup: Long,
    val backupFailed: Boolean
) {
    val showOutside: Boolean get() = !hideBalance && (!lock || outsideAmounts)
}

class PinRecord(val salt: String, val hash: String, val misses: Int, val blockedUntil: Long)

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
    private val remindDebtsKey = booleanPreferencesKey("remind_debts")
    private val remindRepeatsKey = booleanPreferencesKey("remind_repeats")
    private val remindBudgetsKey = booleanPreferencesKey("remind_budgets")
    private val remindDailyKey = booleanPreferencesKey("remind_daily")
    private val dailyHourKey = intPreferencesKey("daily_hour")
    private val pinSaltKey = stringPreferencesKey("pin_salt")
    private val pinHashKey = stringPreferencesKey("pin_hash")
    private val pinMissesKey = intPreferencesKey("pin_misses")
    private val pinBlockedKey = longPreferencesKey("pin_blocked_until")
    private val fingerprintKey = booleanPreferencesKey("fingerprint")
    private val lockAfterKey = intPreferencesKey("lock_after")
    private val outsideAmountsKey = booleanPreferencesKey("outside_amounts")
    private val backupFolderKey = stringPreferencesKey("backup_folder")
    private val lastBackupKey = longPreferencesKey("last_backup")
    private val backupFailedKey = booleanPreferencesKey("backup_failed")
    private val sentKey = stringSetPreferencesKey("sent_notices")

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
            onboardingComplete = p[onboardingCompleteKey] ?: false,
            remindDebts = p[remindDebtsKey] ?: true,
            remindRepeats = p[remindRepeatsKey] ?: true,
            remindBudgets = p[remindBudgetsKey] ?: true,
            remindDaily = p[remindDailyKey] ?: false,
            dailyHour = p[dailyHourKey] ?: 21,
            lock = p[pinHashKey] != null,
            fingerprint = p[fingerprintKey] ?: false,
            lockAfter = p[lockAfterKey] ?: 0,
            outsideAmounts = p[outsideAmountsKey] ?: false,
            backupFolder = p[backupFolderKey],
            lastBackup = p[lastBackupKey] ?: 0L,
            backupFailed = p[backupFailedKey] ?: false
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

    suspend fun setRemindDebts(v: Boolean) { context.store.edit { it[remindDebtsKey] = v } }
    suspend fun setRemindRepeats(v: Boolean) { context.store.edit { it[remindRepeatsKey] = v } }
    suspend fun setRemindBudgets(v: Boolean) { context.store.edit { it[remindBudgetsKey] = v } }
    suspend fun setRemindDaily(v: Boolean) { context.store.edit { it[remindDailyKey] = v } }
    suspend fun setDailyHour(hour: Int) { context.store.edit { it[dailyHourKey] = hour } }
    suspend fun setFingerprint(v: Boolean) { context.store.edit { it[fingerprintKey] = v } }
    suspend fun setLockAfter(seconds: Int) { context.store.edit { it[lockAfterKey] = seconds } }
    suspend fun setOutsideAmounts(v: Boolean) { context.store.edit { it[outsideAmountsKey] = v } }

    suspend fun pin(): PinRecord? {
        val p = context.store.data.first()
        return PinRecord(p[pinSaltKey] ?: return null, p[pinHashKey] ?: return null, p[pinMissesKey] ?: 0, p[pinBlockedKey] ?: 0L)
    }

    suspend fun setPin(salt: String, hash: String) {
        context.store.edit {
            it[pinSaltKey] = salt
            it[pinHashKey] = hash
            it.remove(pinMissesKey)
            it.remove(pinBlockedKey)
        }
    }

    suspend fun setPinMisses(misses: Int, blockedUntil: Long) {
        context.store.edit {
            it[pinMissesKey] = misses
            it[pinBlockedKey] = blockedUntil
        }
    }

    suspend fun clearPin() {
        context.store.edit { p -> listOf(pinSaltKey, pinHashKey, pinMissesKey, pinBlockedKey, fingerprintKey, outsideAmountsKey).forEach { p.remove(it) } }
    }

    suspend fun setBackupFolder(uri: String?) {
        context.store.edit {
            if (uri == null) it.remove(backupFolderKey) else it[backupFolderKey] = uri
            it[backupFailedKey] = false
        }
    }

    suspend fun setBackupResult(at: Long?) {
        context.store.edit {
            if (at != null) it[lastBackupKey] = at
            it[backupFailedKey] = at == null
        }
    }

    suspend fun claimNotice(key: String): Boolean {
        var fresh = false
        context.store.edit {
            val sent = it[sentKey].orEmpty()
            fresh = key !in sent
            if (fresh) it[sentKey] = sent + key
        }
        return fresh
    }

    suspend fun keepNotices(live: Set<String>) {
        context.store.edit { p -> p[sentKey]?.let { sent -> p[sentKey] = sent.filterTo(HashSet()) { it in live } } }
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
