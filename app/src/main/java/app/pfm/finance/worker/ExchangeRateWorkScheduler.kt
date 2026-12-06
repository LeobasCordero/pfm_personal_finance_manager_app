package app.pfm.finance.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface ExchangeRateScheduler {
    fun ensureDailySyncScheduled()
}

@Singleton
class ExchangeRateWorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ExchangeRateScheduler {
    override fun ensureDailySyncScheduled() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<ExchangeRateSyncWorker>(
            SYNC_INTERVAL_HOURS,
            TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            EXCHANGE_RATE_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        const val EXCHANGE_RATE_SYNC_WORK_NAME: String = "pfm_daily_exchange_rate_sync"
        private const val SYNC_INTERVAL_HOURS: Long = 24L
    }
}
