package app.moneymanager

import android.app.Application
import androidx.room.Room
import app.moneymanager.data.AppDatabase
import app.moneymanager.data.FinanceRepository
import app.moneymanager.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MoneyManagerApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var repository: FinanceRepository
        private set

    lateinit var settings: SettingsStore
        private set

    val ready = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        repository = FinanceRepository(Room.databaseBuilder(this, AppDatabase::class.java, "money-manager.db").build(), scope)
        settings = SettingsStore(this)
        scope.launch(Dispatchers.IO) {
            try {
                repository.ensureDefaults()
                if (!settings.prefs.first().onboardingComplete && (settings.hasPriorConfiguration() || repository.hasUserData())) {
                    settings.setOnboardingComplete(true)
                }
            } finally {
                ready.value = true
            }
        }
    }
}
