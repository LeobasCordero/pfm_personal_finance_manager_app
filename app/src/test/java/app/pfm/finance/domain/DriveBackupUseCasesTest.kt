package app.pfm.finance.domain

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.BACKUP_SCHEMA_VERSION
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.BackupOperationResult
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult
import app.pfm.finance.domain.model.RestoreOperationResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.ManageDriveSessionUseCase
import app.pfm.finance.domain.usecase.RestoreDriveBackupUseCase
import app.pfm.finance.domain.usecase.RunDriveBackupUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class DriveBackupUseCasesTest {
    @Test
    fun backupUploadsFormattedFileAndDeletesPreviousBackup() = runTest {
        val sessionRepo = FakeDriveSessionRepository(initialToken = "oauth-token-123")
        val snapshotRepo = FakeBackupSnapshotRepository(exportedJson = "{\"schemaVersion\":1}")
        val previousFile = DriveFileMetadata(id = "old-1", name = "2026-04-14.pfmbackup")
        val driveRepo = FakeDriveBackupRepository(
            listResult = DriveFilesResult.Success(listOf(previousFile)),
            uploadResultProvider = { fileName, _ ->
                DriveUploadResult.Success(DriveFileMetadata(id = "new-2", name = fileName))
            },
        )
        val useCase = RunDriveBackupUseCase(sessionRepo, snapshotRepo, driveRepo)
        val now = Instant.fromEpochMilliseconds(1_776_211_200_000L)
        val today = LocalDate(2026, 4, 15)

        val result = useCase(now = now, today = today)

        assertEquals(
            BackupOperationResult.Success(
                file = DriveFileMetadata(id = "new-2", name = "2026-04-15.pfmbackup"),
                deletedPreviousCount = 1,
            ),
            result,
        )
        assertEquals(listOf("2026-04-15.pfmbackup" to "{\"schemaVersion\":1}"), driveRepo.uploadedFiles)
        assertEquals(listOf("old-1"), driveRepo.deletedFileIds)
    }

    @Test
    fun backupWithoutSessionReturnsMissingSessionWithoutCallingDrive() = runTest {
        val sessionRepo = FakeDriveSessionRepository(initialToken = null)
        val snapshotRepo = FakeBackupSnapshotRepository()
        val driveRepo = FakeDriveBackupRepository()
        val useCase = RunDriveBackupUseCase(sessionRepo, snapshotRepo, driveRepo)

        val result = useCase(
            now = Instant.fromEpochMilliseconds(1_776_211_200_000L),
            today = LocalDate(2026, 4, 15),
        )

        assertEquals(BackupOperationResult.Failure(BackupErrorReason.MISSING_SESSION), result)
        assertEquals(0, driveRepo.listCount)
        assertEquals(0, snapshotRepo.exportCount)
        assertTrue(driveRepo.uploadedFiles.isEmpty())
        assertTrue(driveRepo.deletedFileIds.isEmpty())
    }

    @Test
    fun uploadFailurePreservesPreviousRemoteBackup() = runTest {
        val sessionRepo = FakeDriveSessionRepository(initialToken = "oauth-token-123")
        val snapshotRepo = FakeBackupSnapshotRepository()
        val previousFile = DriveFileMetadata(id = "old-1", name = "2026-04-14.pfmbackup")
        val driveRepo = FakeDriveBackupRepository(
            listResult = DriveFilesResult.Success(listOf(previousFile)),
            uploadResultProvider = { _, _ ->
                DriveUploadResult.Failure(BackupErrorReason.NETWORK)
            },
        )
        val useCase = RunDriveBackupUseCase(sessionRepo, snapshotRepo, driveRepo)

        val result = useCase(
            now = Instant.fromEpochMilliseconds(1_776_211_200_000L),
            today = LocalDate(2026, 4, 15),
        )

        assertEquals(BackupOperationResult.Failure(BackupErrorReason.NETWORK), result)
        assertTrue(driveRepo.deletedFileIds.isEmpty())
    }

    @Test
    fun restoreDownloadsLatestBackupFileAndAppliesSnapshot() = runTest {
        val olderFile = DriveFileMetadata(id = "f-1", name = "2026-04-10.pfmbackup")
        val latestFile = DriveFileMetadata(id = "f-2", name = "2026-04-15.pfmbackup")
        val snapshot = sampleSnapshot(schemaVersion = BACKUP_SCHEMA_VERSION)
        val sessionRepo = FakeDriveSessionRepository(initialToken = "oauth-token-123")
        val snapshotRepo = FakeBackupSnapshotRepository(parsedSnapshot = snapshot)
        val driveRepo = FakeDriveBackupRepository(
            listResult = DriveFilesResult.Success(listOf(olderFile, latestFile)),
            downloadResultProvider = { file ->
                DriveDownloadResult.Success(file = file, payload = "{\"schemaVersion\":1}")
            },
        )
        val useCase = RestoreDriveBackupUseCase(sessionRepo, snapshotRepo, driveRepo)

        val result = useCase()

        assertEquals(
            RestoreOperationResult.Success(
                file = latestFile,
                accountsRestored = 1,
                transactionsRestored = 1,
            ),
            result,
        )
        assertEquals(listOf(latestFile), driveRepo.downloadedFiles)
        assertEquals(listOf(snapshot), snapshotRepo.restoredSnapshots)
    }

    @Test
    fun restoreRejectsMalformedOrUnsupportedVersionWithoutTouchingLocalData() = runTest {
        val latestFile = DriveFileMetadata(id = "f-2", name = "2026-04-15.pfmbackup")
        val sessionRepo = FakeDriveSessionRepository(initialToken = "oauth-token-123")
        val driveRepo = FakeDriveBackupRepository(
            listResult = DriveFilesResult.Success(listOf(latestFile)),
            downloadResultProvider = { file ->
                DriveDownloadResult.Success(file = file, payload = "{bad-json")
            },
        )

        val malformedSnapshotRepo = FakeBackupSnapshotRepository(parsedSnapshot = null)
        val malformedResult = RestoreDriveBackupUseCase(sessionRepo, malformedSnapshotRepo, driveRepo).invoke()
        assertEquals(RestoreOperationResult.Failure(BackupErrorReason.INVALID_BACKUP), malformedResult)
        assertTrue(malformedSnapshotRepo.restoredSnapshots.isEmpty())

        val unsupportedVersionRepo = FakeBackupSnapshotRepository(
            parsedSnapshot = sampleSnapshot(schemaVersion = BACKUP_SCHEMA_VERSION + 1),
        )
        val unsupportedResult = RestoreDriveBackupUseCase(sessionRepo, unsupportedVersionRepo, driveRepo).invoke()
        assertEquals(RestoreOperationResult.Failure(BackupErrorReason.INVALID_BACKUP), unsupportedResult)
        assertTrue(unsupportedVersionRepo.restoredSnapshots.isEmpty())
    }

    @Test
    fun manageDriveSessionRejectsBlankSavesTrimmedAndDisconnects() = runTest {
        val sessionRepo = FakeDriveSessionRepository()
        val useCase = ManageDriveSessionUseCase(sessionRepo)

        assertFalse(useCase.hasSession())
        assertFalse(useCase.saveToken("   "))
        assertFalse(useCase.hasSession())
        assertNull(sessionRepo.getAccessToken())

        assertTrue(useCase.saveToken("  ya29.valid-token  "))
        assertTrue(useCase.hasSession())
        assertEquals("ya29.valid-token", sessionRepo.getAccessToken())

        useCase.disconnect()
        assertFalse(useCase.hasSession())
        assertNull(sessionRepo.getAccessToken())
    }

    private fun sampleSnapshot(schemaVersion: Int): BackupSnapshot = BackupSnapshot(
        schemaVersion = schemaVersion,
        generatedAt = Instant.fromEpochMilliseconds(1_776_211_200_000L),
        accounts = listOf(
            Account(
                id = 1L,
                name = "Efectivo",
                alias = "Cartera",
                type = AccountType.CASH,
                currency = CurrencyCode.MXN,
                currentBalance = BigDecimal("1500.00"),
            ),
        ),
        categories = emptyList(),
        transactions = listOf(
            Transaction(
                id = 10L,
                date = LocalDate(2026, 4, 15),
                accountId = 1L,
                categoryId = 2L,
                concept = "Supermercado",
                amount = BigDecimal("350.00"),
                type = TransactionType.EXPENSE,
            ),
        ),
        savingsGoals = emptyList(),
        goalContributions = emptyList(),
        transactionTemplates = emptyList(),
        preferences = AppPreferences(),
    )
}
