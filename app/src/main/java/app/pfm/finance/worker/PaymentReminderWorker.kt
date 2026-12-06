package app.pfm.finance.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.usecase.EvaluateDueRemindersUseCase
import app.pfm.finance.notification.LocalNotificationDispatcher
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

@HiltWorker
class PaymentReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val evaluateDueRemindersUseCase: EvaluateDueRemindersUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val notificationDispatcher: LocalNotificationDispatcher,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val preferences = preferencesRepository.observePreferences().first()
        if (!preferences.remindersEnabled) {
            return Result.success()
        }
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val digest = evaluateDueRemindersUseCase(today)
        notificationDispatcher.dispatchReminderDigest(digest)
        return Result.success()
    }
}
