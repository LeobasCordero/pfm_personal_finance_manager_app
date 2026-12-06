package app.pfm.finance.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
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

interface ReminderScheduler {
    fun syncSchedule(enabled: Boolean, hour: Int, minute: Int)
}

@Singleton
class ReminderWorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReminderScheduler {
    override fun syncSchedule(enabled: Boolean, hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val delayMinutes = computeInitialDelayMinutes(
            now = Clock.System.now(),
            timeZone = TimeZone.currentSystemDefault(),
            hour = hour,
            minute = minute,
        )
        val request = PeriodicWorkRequestBuilder<PaymentReminderWorker>(
            REPEAT_INTERVAL_HOURS,
            TimeUnit.HOURS,
        )
            .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    internal fun computeInitialDelayMinutes(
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
            second = 0,
            nanosecond = 0,
        )
        val targetInstant = if (todayTarget > localNow) {
            todayTarget.toInstant(timeZone)
        } else {
            val tomorrow = localNow.date.plus(1, DateTimeUnit.DAY)
            LocalDateTime(
                year = tomorrow.year,
                monthNumber = tomorrow.monthNumber,
                dayOfMonth = tomorrow.dayOfMonth,
                hour = hour,
                minute = minute,
                second = 0,
                nanosecond = 0,
            ).toInstant(timeZone)
        }
        return (targetInstant - now).inWholeMinutes.coerceAtLeast(MIN_DELAY_MINUTES)
    }

    companion object {
        const val UNIQUE_WORK_NAME: String = "pfm_daily_reminders"
        private const val REPEAT_INTERVAL_HOURS: Long = 24L
        private const val MIN_DELAY_MINUTES: Long = 0L
    }
}
