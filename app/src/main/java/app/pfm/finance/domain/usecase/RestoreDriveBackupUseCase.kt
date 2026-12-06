package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.BACKUP_SCHEMA_VERSION
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.RestoreOperationResult
import app.pfm.finance.domain.repository.BackupSnapshotRepository
import app.pfm.finance.domain.repository.DriveBackupRepository
import app.pfm.finance.domain.repository.DriveSessionRepository
import javax.inject.Inject

class RestoreDriveBackupUseCase @Inject constructor(
    private val driveSessionRepository: DriveSessionRepository,
    private val backupSnapshotRepository: BackupSnapshotRepository,
    private val driveBackupRepository: DriveBackupRepository,
) {
    suspend operator fun invoke(): RestoreOperationResult {
        val accessToken = driveSessionRepository.getAccessToken()?.takeIf { it.isNotBlank() }
        return if (accessToken == null) {
            RestoreOperationResult.Failure(BackupErrorReason.MISSING_SESSION)
        } else {
            fetchAndRestore(accessToken)
        }
    }

    private suspend fun fetchAndRestore(accessToken: String): RestoreOperationResult =
        when (val listed = driveBackupRepository.listBackupFiles(accessToken)) {
            is DriveFilesResult.Failure -> RestoreOperationResult.Failure(listed.reason)
            is DriveFilesResult.Success -> {
                val latest = listed.files.maxByOrNull { it.name }
                if (latest == null) {
                    RestoreOperationResult.Failure(BackupErrorReason.NOT_FOUND)
                } else {
                    downloadAndApply(accessToken = accessToken, file = latest)
                }
            }
        }

    private suspend fun downloadAndApply(
        accessToken: String,
        file: DriveFileMetadata,
    ): RestoreOperationResult = when (val downloaded = driveBackupRepository.downloadBackupFile(accessToken, file)) {
        is DriveDownloadResult.Failure -> RestoreOperationResult.Failure(downloaded.reason)
        is DriveDownloadResult.Success -> validateAndRestore(
            file = downloaded.file,
            payload = downloaded.payload,
        )
    }

    private suspend fun validateAndRestore(
        file: DriveFileMetadata,
        payload: String,
    ): RestoreOperationResult {
        val snapshot = backupSnapshotRepository.validateAndParseSnapshot(payload)
        return if (snapshot == null || snapshot.schemaVersion != BACKUP_SCHEMA_VERSION) {
            RestoreOperationResult.Failure(BackupErrorReason.INVALID_BACKUP)
        } else {
            backupSnapshotRepository.restoreSnapshot(snapshot)
            RestoreOperationResult.Success(
                file = file,
                accountsRestored = snapshot.accounts.size,
                transactionsRestored = snapshot.transactions.size,
            )
        }
    }
}
