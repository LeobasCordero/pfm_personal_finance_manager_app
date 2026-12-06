package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeBackupSnapshotRepository
import app.pfm.finance.domain.FakeDriveBackupRepository
import app.pfm.finance.domain.FakeDriveSessionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.BACKUP_SCHEMA_VERSION
import app.pfm.finance.domain.model.BackupErrorReason
import app.pfm.finance.domain.model.BackupSnapshot
import app.pfm.finance.domain.model.DriveDownloadResult
import app.pfm.finance.domain.model.DriveFileMetadata
import app.pfm.finance.domain.model.DriveFilesResult
import app.pfm.finance.domain.model.DriveUploadResult
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.ManageDriveSessionUseCase
import app.pfm.finance.domain.usecase.RestoreDriveBackupUseCase
import app.pfm.finance.domain.usecase.RunDriveBackupUseCase
import app.pfm.finance.presentation.options.DriveBackupViewModel
import app.pfm.finance.presentation.options.RestoredSummaryUi
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DriveBackupViewModelTest : MainDispatcherRule() {
    @Test
    fun saveValidTokenConnectsSessionAndBlankTokenSetsError() = runTest(dispatcher) {
        val sessionRepo = FakeDriveSessionRepository()
        val viewModel = createViewModel(sessionRepo = sessionRepo)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasDriveSession)

        viewModel.onTokenInputChange("   ")
        viewModel.onSaveDriveToken()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.hasDriveSession)
        assertTrue(viewModel.state.value.tokenError)

        viewModel.onTokenInputChange("ya29.valid-oauth-token")
        viewModel.onSaveDriveToken()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.hasDriveSession)
        assertEquals("", state.tokenInput)
        assertFalse(state.tokenError)
        assertNull(state.errorReason)
        assertEquals("ya29.valid-oauth-token", sessionRepo.getAccessToken())
    }

    @Test
    fun runBackupNowUpdatesLastBackupFileNameOrReportsMissingSession() = runTest(dispatcher) {
        val withoutSession = createViewModel(sessionRepo = FakeDriveSessionRepository(initialToken = null))
        advanceUntilIdle()

        withoutSession.onRunBackupNow()
        advanceUntilIdle()

        assertFalse(withoutSession.state.value.isRunningBackup)
        assertNull(withoutSession.state.value.lastBackupFileName)
        assertEquals(BackupErrorReason.MISSING_SESSION, withoutSession.state.value.errorReason)

        val driveRepo = FakeDriveBackupRepository(
            listResult = DriveFilesResult.Success(emptyList()),
            uploadResultProvider = { _, _ ->
                DriveUploadResult.Success(DriveFileMetadata(id = "f-1", name = "2026-04-15.pfmbackup"))
            },
        )
        val withSession = createViewModel(
            sessionRepo = FakeDriveSessionRepository(initialToken = "ya29.active-token"),
            driveRepo = driveRepo,
        )
        advanceUntilIdle()

        withSession.onRunBackupNow()
        advanceUntilIdle()

        val state = withSession.state.value
        assertFalse(state.isRunningBackup)
        assertEquals("2026-04-15.pfmbackup", state.lastBackupFileName)
        assertNull(state.errorReason)
    }

    @Test
    fun requestAndConfirmRestoreAppliesSnapshotAndUpdatesSummary() = runTest(dispatcher) {
        val latestFile = DriveFileMetadata(id = "f-9", name = "2026-04-15.pfmbackup")
        val snapshot = sampleSnapshot()
        val snapshotRepo = FakeBackupSnapshotRepository(parsedSnapshot = snapshot)
        val driveRepo = FakeDriveBackupRepository(
            listResult = DriveFilesResult.Success(listOf(latestFile)),
            downloadResultProvider = { file ->
                DriveDownloadResult.Success(file = file, payload = "{\"schemaVersion\":1}")
            },
        )
        val viewModel = createViewModel(
            sessionRepo = FakeDriveSessionRepository(initialToken = "ya29.active-token"),
            snapshotRepo = snapshotRepo,
            driveRepo = driveRepo,
        )
        advanceUntilIdle()

        viewModel.onRequestRestore()
        assertTrue(viewModel.state.value.showRestoreConfirmation)

        viewModel.onConfirmRestore()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.showRestoreConfirmation)
        assertFalse(state.isRestoring)
        assertNull(state.errorReason)
        assertEquals(
            RestoredSummaryUi(
                fileName = "2026-04-15.pfmbackup",
                accountsRestored = 1,
                transactionsRestored = 1,
            ),
            state.lastRestoredSummary,
        )
        assertEquals(listOf(snapshot), snapshotRepo.restoredSnapshots)
    }

    @Test
    fun disconnectDriveClearsSessionAndFeedback() = runTest(dispatcher) {
        val sessionRepo = FakeDriveSessionRepository(initialToken = "ya29.active-token")
        val viewModel = createViewModel(sessionRepo = sessionRepo)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.hasDriveSession)

        viewModel.onDisconnectDrive()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.hasDriveSession)
        assertNull(state.lastBackupFileName)
        assertNull(state.lastRestoredSummary)
        assertNull(state.errorReason)
        assertNull(sessionRepo.getAccessToken())
    }

    private fun createViewModel(
        sessionRepo: FakeDriveSessionRepository = FakeDriveSessionRepository(),
        snapshotRepo: FakeBackupSnapshotRepository = FakeBackupSnapshotRepository(),
        driveRepo: FakeDriveBackupRepository = FakeDriveBackupRepository(),
    ): DriveBackupViewModel = DriveBackupViewModel(
        manageDriveSessionUseCase = ManageDriveSessionUseCase(sessionRepo),
        runDriveBackupUseCase = RunDriveBackupUseCase(sessionRepo, snapshotRepo, driveRepo),
        restoreDriveBackupUseCase = RestoreDriveBackupUseCase(sessionRepo, snapshotRepo, driveRepo),
    )

    private fun sampleSnapshot(): BackupSnapshot = BackupSnapshot(
        schemaVersion = BACKUP_SCHEMA_VERSION,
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
