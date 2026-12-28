package app.moneymanager

import android.app.Application
import androidx.room.Room
import app.moneymanager.data.AppDatabase
import app.moneymanager.data.FaceStore
import app.moneymanager.data.FinanceRepository
import app.moneymanager.data.Migrations
import app.moneymanager.data.Prefs
import app.moneymanager.data.SettingsStore
import app.moneymanager.lock.AppLock
import app.moneymanager.widget.Widgets
import app.moneymanager.work.DailyTasks
import app.moneymanager.work.Notices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MoneyManagerApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var repository: FinanceRepository
        private set

    lateinit var settings: SettingsStore
        private set

    lateinit var notices: Notices
        private set

    lateinit var lock: AppLock
        private set

    lateinit var prefs: StateFlow<Prefs?>
        private set

    val ready = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        val db = Room.databaseBuilder(this, AppDatabase::class.java, "money-manager.db").addMigrations(*Migrations).build()
        repository = FinanceRepository(db, FaceStore(this), scope)
        settings = SettingsStore(this)
        notices = Notices(this, settings)
        lock = AppLock(settings)
        prefs = settings.prefs.stateIn(scope, SharingStarted.Eagerly, null)
        scope.launch(Dispatchers.IO) {
            try {
                repository.ensureDefaults()
                if (!settings.prefs.first().onboardingComplete && (settings.hasPriorConfiguration() || repository.hasUserData())) {
                    settings.setOnboardingComplete(true)
                }
            } finally {
                ready.value = true
            }
            DailyTasks.schedule(this@MoneyManagerApp)
        }
        scope.launch {
            ready.first { it }
            combine(repository.books, settings.prefs) { b, p -> b to p }.collectLatest { (b, p) ->
                kotlinx.coroutines.delay(400)
                Widgets.refresh(this@MoneyManagerApp, b, p)
                notices.budgets(b, p)
            }
        }
        scope.launch {
            var first = true
            settings.prefs.distinctUntilChangedBy { it.remindDaily to it.dailyHour }.collectLatest {
                if (!first) DailyTasks.scheduleEvening(this@MoneyManagerApp, it)
                first = false
            }
        }
    }

    fun background(block: suspend () -> Unit) = scope.launch(Dispatchers.IO) { block() }

    fun refreshDay() = background { DailyTasks.run(this) }
}
