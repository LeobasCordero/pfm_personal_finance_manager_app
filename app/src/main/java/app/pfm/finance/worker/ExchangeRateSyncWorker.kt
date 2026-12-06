package app.pfm.finance.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.usecase.RefreshExchangeRatesUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class ExchangeRateSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val refreshExchangeRatesUseCase: RefreshExchangeRatesUseCase,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result = when (val result = refreshExchangeRatesUseCase()) {
        is ExchangeRateFetchResult.Success -> Result.success()
        is ExchangeRateFetchResult.Failure -> when (result.reason) {
            OnlineErrorReason.NETWORK,
            OnlineErrorReason.SERVICE_UNAVAILABLE,
            -> if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

            OnlineErrorReason.INVALID_RESPONSE,
            OnlineErrorReason.NOT_ALLOWED,
            -> Result.failure()
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
