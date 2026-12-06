package app.pfm.finance.domain.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

const val BACKUP_SCHEMA_VERSION: Int = 1
const val DRIVE_BACKUP_FOLDER_NAME: String = "backup-mpf"
const val BACKUP_FILE_SUFFIX: String = ".pfmbackup"

enum class BackupErrorReason {
    MISSING_SESSION,
    UNAUTHORIZED,
    NETWORK,
    SERVICE_UNAVAILABLE,
    INVALID_BACKUP,
    NOT_FOUND,
}

data class DriveFileMetadata(
    val id: String,
    val name: String,
)

data class BackupSnapshot(
    val schemaVersion: Int = BACKUP_SCHEMA_VERSION,
    val generatedAt: Instant,
    val accounts: List<Account>,
    val categories: List<Category>,
    val transactions: List<Transaction>,
    val savingsGoals: List<SavingsGoal>,
    val goalContributions: List<GoalContribution>,
    val transactionTemplates: List<TransactionTemplate>,
    val preferences: AppPreferences,
)

sealed interface DriveFilesResult {
    data class Success(val files: List<DriveFileMetadata>) : DriveFilesResult
    data class Failure(val reason: BackupErrorReason) : DriveFilesResult
}

sealed interface DriveUploadResult {
    data class Success(val file: DriveFileMetadata) : DriveUploadResult
    data class Failure(val reason: BackupErrorReason) : DriveUploadResult
}

sealed interface DriveDeleteResult {
    data object Success : DriveDeleteResult
    data class Failure(val reason: BackupErrorReason) : DriveDeleteResult
}

sealed interface DriveDownloadResult {
    data class Success(val file: DriveFileMetadata, val payload: String) : DriveDownloadResult
    data class Failure(val reason: BackupErrorReason) : DriveDownloadResult
}

sealed interface BackupOperationResult {
    data class Success(
        val file: DriveFileMetadata,
        val deletedPreviousCount: Int,
    ) : BackupOperationResult

    data class Failure(val reason: BackupErrorReason) : BackupOperationResult
}

sealed interface RestoreOperationResult {
    data class Success(
        val file: DriveFileMetadata,
        val accountsRestored: Int,
        val transactionsRestored: Int,
    ) : RestoreOperationResult

    data class Failure(val reason: BackupErrorReason) : RestoreOperationResult
}

fun buildBackupFileName(date: LocalDate): String = "$date$BACKUP_FILE_SUFFIX"
