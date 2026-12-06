package app.pfm.finance.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.BackupOperationResult
import app.pfm.finance.domain.usecase.RunDriveBackupUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DriveBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val runDriveBackupUseCase: RunDriveBackupUseCase,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result = when (val result = runDriveBackupUseCase()) {
        is BackupOperationResult.Success -> Result.success()
        is BackupOperationResult.Failure -> when (result.reason) {
            BackupErrorReason.NETWORK,
            BackupErrorReason.SERVICE_UNAVAILABLE,
            -> if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

            BackupErrorReason.MISSING_SESSION,
            BackupErrorReason.UNAUTHORIZED,
            BackupErrorReason.INVALID_BACKUP,
            BackupErrorReason.NOT_FOUND,
            -> Result.failure()
        }
    }

    companion object {
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
