package app.moneymanager

import android.app.Application
import androidx.room.Room
import app.moneymanager.data.AppDatabase
import app.moneymanager.data.FinanceRepository
import app.moneymanager.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MoneyManagerApp : Application() {
    lateinit var repository: FinanceRepository
        private set

    lateinit var settings: SettingsStore
        private set

    val startupReady = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "money-manager.db").build()
        repository = FinanceRepository(db)
        settings = SettingsStore(this)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.ensureDefaults()
                if (!settings.onboardingComplete.first() && (settings.hasPriorConfiguration() || repository.hasUserData())) {
                    settings.setOnboardingComplete(true)
                }
            } finally {
                startupReady.value = true
            }
        }
    }
}
