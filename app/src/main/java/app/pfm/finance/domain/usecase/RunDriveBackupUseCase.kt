package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.BackupOperationResult
import app.pfm.finance.domain.model.DriveDeleteResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult
import app.pfm.finance.domain.model.buildBackupFileName
import app.pfm.finance.domain.repository.BackupSnapshotRepository
import app.pfm.finance.domain.repository.DriveBackupRepository
import app.pfm.finance.domain.repository.DriveSessionRepository
import javax.inject.Inject
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class RunDriveBackupUseCase @Inject constructor(
    private val driveSessionRepository: DriveSessionRepository,
    private val backupSnapshotRepository: BackupSnapshotRepository,
    private val driveBackupRepository: DriveBackupRepository,
) {
    suspend operator fun invoke(
        now: Instant = Clock.System.now(),
        today: LocalDate = now.toLocalDateTime(TimeZone.currentSystemDefault()).date,
    ): BackupOperationResult {
        val accessToken = driveSessionRepository.getAccessToken()?.takeIf { it.isNotBlank() }
        return if (accessToken == null) {
            BackupOperationResult.Failure(BackupErrorReason.MISSING_SESSION)
        } else {
            executeBackup(accessToken = accessToken, now = now, today = today)
        }
    }

    private suspend fun executeBackup(
        accessToken: String,
        now: Instant,
        today: LocalDate,
    ): BackupOperationResult = when (val listed = driveBackupRepository.listBackupFiles(accessToken)) {
        is DriveFilesResult.Failure -> BackupOperationResult.Failure(listed.reason)
        is DriveFilesResult.Success -> uploadAndCleanup(
            accessToken = accessToken,
            previousFiles = listed.files,
            now = now,
            today = today,
        )
    }

    private suspend fun uploadAndCleanup(
        accessToken: String,
        previousFiles: List<DriveFileMetadata>,
        now: Instant,
        today: LocalDate,
    ): BackupOperationResult {
        val payload = backupSnapshotRepository.exportSnapshotJson(now)
        val fileName = buildBackupFileName(today)
        return when (val uploaded = driveBackupRepository.uploadBackupFile(accessToken, fileName, payload)) {
            is DriveUploadResult.Failure -> BackupOperationResult.Failure(uploaded.reason)
            is DriveUploadResult.Success -> {
                val deletedCount = deletePreviousFiles(
                    accessToken = accessToken,
                    previousFiles = previousFiles,
                    uploadedFileId = uploaded.file.id,
                )
                BackupOperationResult.Success(
                    file = uploaded.file,
                    deletedPreviousCount = deletedCount,
                )
            }
        }
    }

    private suspend fun deletePreviousFiles(
        accessToken: String,
        previousFiles: List<DriveFileMetadata>,
        uploadedFileId: String,
    ): Int {
        var deletedCount = 0
        for (previous in previousFiles) {
            if (previous.id != uploadedFileId) {
                val deleteResult = driveBackupRepository.deleteBackupFile(accessToken, previous.id)
                if (deleteResult is DriveDeleteResult.Success) {
                    deletedCount++
                }
            }
        }
        return deletedCount
    }
}
