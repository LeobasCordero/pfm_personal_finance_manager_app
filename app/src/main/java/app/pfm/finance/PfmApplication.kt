package app.pfm.finance

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.worker.DriveBackupScheduler
import app.pfm.finance.worker.ExchangeRateScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltAndroidApp
class PfmApplication : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var exchangeRateScheduler: ExchangeRateScheduler

    @Inject
    lateinit var driveBackupScheduler: DriveBackupScheduler

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        exchangeRateScheduler.ensureDailySyncScheduled()
        applicationScope.launch {
            val prefs = preferencesRepository.observePreferences().first()
            driveBackupScheduler.syncSchedule(
                enabled = prefs.backupScheduleEnabled,
                hour = prefs.backupHour,
                minute = prefs.backupMinute,
            )
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
