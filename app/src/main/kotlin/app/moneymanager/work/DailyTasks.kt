package app.moneymanager.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.moneymanager.MoneyManagerApp
import app.moneymanager.data.Prefs
import app.moneymanager.widget.Widgets
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object DailyTasks {
    private const val MORNING = "morning"
    private const val EVENING = "evening"
    private const val BACKUP_GAP = 20 * 60 * 60 * 1000L
    private val mutex = Mutex()

    suspend fun run(app: MoneyManagerApp) = mutex.withLock {
        app.ready.first { it }
        val prefs = app.settings.prefs.first()
        app.notices.repeats(app.repository.postRecurring(LocalDate.now()), prefs)
        val books = app.repository.snapshotBooks()
        app.notices.forgetOld(books)
        app.notices.debts(books, prefs)
        app.notices.budgets(books, prefs)
        if (prefs.backupFolder != null && System.currentTimeMillis() - prefs.lastBackup > BACKUP_GAP) backUp(app, prefs.backupFolder)
        Widgets.refresh(app, books, prefs)
    }

    suspend fun backUp(app: MoneyManagerApp, folder: String): Boolean {
        val result = runCatching { AutoBackup.run(app, app.repository, folder) }
        if (result.isFailure) app.settings.setBackupResult(null) else if (result.getOrThrow()) app.settings.setBackupResult(System.currentTimeMillis())
        return result.getOrDefault(false)
    }

    private fun wait(hour: Int): Duration {
        val now = LocalDateTime.now()
        val today = now.toLocalDate().atTime(LocalTime.of(hour, 0))
        return Duration.between(now, if (today.isAfter(now)) today else today.plusDays(1))
    }

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<MorningWorker>(Duration.ofDays(1)).setInitialDelay(wait(9)).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(MORNING, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun scheduleEvening(context: Context, prefs: Prefs) {
        val manager = WorkManager.getInstance(context)
        if (!prefs.remindDaily) manager.cancelUniqueWork(EVENING)
        else manager.enqueueUniquePeriodicWork(
            EVENING, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            PeriodicWorkRequestBuilder<EveningWorker>(Duration.ofDays(1)).setInitialDelay(wait(prefs.dailyHour)).build()
        )
    }
}

class MorningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        DailyTasks.run(applicationContext as MoneyManagerApp)
        return Result.success()
    }
}

class EveningWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as MoneyManagerApp
        app.ready.first { it }
        app.notices.daily(app.repository.snapshotBooks(), app.settings.prefs.first())
        return Result.success()
    }
}
