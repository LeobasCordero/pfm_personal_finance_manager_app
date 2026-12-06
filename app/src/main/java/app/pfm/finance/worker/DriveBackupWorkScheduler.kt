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
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

interface DriveBackupScheduler {
    fun syncSchedule(enabled: Boolean, hour: Int, minute: Int)
}

@Singleton
class DriveBackupWorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : DriveBackupScheduler {
    override fun syncSchedule(enabled: Boolean, hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(DRIVE_BACKUP_WORK_NAME)
            return
        }

        val initialDelayMillis = computeInitialDelayMillis(
            now = Clock.System.now(),
            timeZone = TimeZone.currentSystemDefault(),
            hour = hour,
            minute = minute,
        )
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<DriveBackupWorker>(
            BACKUP_INTERVAL_HOURS,
            TimeUnit.HOURS,
        )
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            DRIVE_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    internal fun computeInitialDelayMillis(
        now: Instant,
        timeZone: TimeZone,
        hour: Int,
        minute: Int,
    ): Long {
        val localNow = now.toLocalDateTime(timeZone)
        val todayTarget = LocalDateTime(
            year = localNow.year,
            monthNumber = localNow.monthNumber,
            dayOfMonth = localNow.dayOfMonth,
            hour = hour,
            minute = minute,
            second = ZERO_SECONDS,
            nanosecond = ZERO_NANOSECONDS,
        )
        val targetInstant = if (todayTarget > localNow) {
            todayTarget.toInstant(timeZone)
        } else {
            val tomorrow = localNow.date.plus(ONE_DAY, DateTimeUnit.DAY)
            LocalDateTime(
                year = tomorrow.year,
                monthNumber = tomorrow.monthNumber,
                dayOfMonth = tomorrow.dayOfMonth,
                hour = hour,
                minute = minute,
                second = ZERO_SECONDS,
                nanosecond = ZERO_NANOSECONDS,
            ).toInstant(timeZone)
        }
        return (targetInstant - now).inWholeMilliseconds.coerceAtLeast(MIN_DELAY_MILLIS)
    }

    companion object {
        const val DRIVE_BACKUP_WORK_NAME: String = "pfm_daily_drive_backup"
        private const val BACKUP_INTERVAL_HOURS: Long = 24L
        private const val MIN_DELAY_MILLIS: Long = 0L
        private const val ONE_DAY: Int = 1
        private const val ZERO_SECONDS: Int = 0
        private const val ZERO_NANOSECONDS: Int = 0
    }
}
