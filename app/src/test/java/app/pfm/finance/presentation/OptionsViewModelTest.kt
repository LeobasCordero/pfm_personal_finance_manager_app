package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeExchangeRateRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.usecase.RefreshExchangeRatesUseCase
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import app.pfm.finance.presentation.options.OptionsViewModel
import app.pfm.finance.presentation.options.TUTORIAL_STEP_COUNT
import app.pfm.finance.presentation.theme.ThemeMode
import app.pfm.finance.worker.DriveBackupScheduler
import app.pfm.finance.worker.ReminderScheduler
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OptionsViewModelTest : MainDispatcherRule() {
    @Test
    fun hydratesPersistedPreferencesOnInit() = runTest(dispatcher) {
        val repository = FakePreferencesRepository().apply {
            updateThemeMode(AppThemeMode.CARBON)
            updateMonthlyIncome(BigDecimal("42000"))
            updateUsdExchangeRate(BigDecimal("19.50"), kotlinx.datetime.Instant.fromEpochSeconds(1))
            updateReminderSettings(enabled = false, leadDays = 5, hour = 8, minute = 5)
            updateBackupSchedule(enabled = true, hour = 23, minute = 15)
            updateLockOnResume(true)
        }
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(ThemeMode.Carbon, state.theme)
        assertEquals("42000", state.monthlyIncome)
        assertEquals("19.50", state.usdExchangeRate)
        assertFalse(state.remindersEnabled)
        assertEquals("5", state.leadDays)
        assertEquals("8", state.reminderHour)
        assertEquals("05", state.reminderMinute)
        assertTrue(state.backupScheduleEnabled)
        assertEquals("23", state.backupHour)
        assertEquals("15", state.backupMinute)
        assertTrue(state.lockOnResumeEnabled)
    }

    @Test
    fun persistsThemeChangeWithoutOverwritingDraftFields() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        viewModel.onMonthlyIncomeChange("18500")
        viewModel.onThemeChange(ThemeMode.Ink)
        advanceUntilIdle()

        assertEquals(ThemeMode.Ink, viewModel.state.value.theme)
        assertEquals("18500", viewModel.state.value.monthlyIncome)
        assertEquals(AppThemeMode.INK, repository.observePreferences().first().themeMode)
    }

    @Test
    fun persistsPreferredCurrencyChangeWithoutOverwritingDraftFields() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        viewModel.onMonthlyIncomeChange("24000")
        viewModel.onPreferredCurrencyChange(CurrencyCode.USD)
        advanceUntilIdle()

        assertEquals(CurrencyCode.USD, viewModel.state.value.preferredCurrency)
        assertEquals("24000", viewModel.state.value.monthlyIncome)
        assertEquals(CurrencyCode.USD, repository.observePreferences().first().preferredCurrency)
    }

    @Test
    fun savesValidMonthlyIncomeAndExchangeRate() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        viewModel.onMonthlyIncomeChange("32000.50")
        viewModel.onUsdExchangeRateChange("19.75")
        viewModel.onSavePreferences()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.preferencesSaved)
        assertNull(state.preferencesError)
        val stored = repository.observePreferences().first()
        assertEquals(BigDecimal("32000.50"), stored.monthlyIncome)
        assertEquals(BigDecimal("19.75"), stored.usdToMxnRate)
    }

    @Test
    fun rejectsZeroExchangeRateAndKeepsPreviousRate() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        viewModel.onMonthlyIncomeChange("25000")
        viewModel.onUsdExchangeRateChange("0")
        viewModel.onSavePreferences()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.preferencesSaved)
        assertEquals(DomainError.InvalidRate, state.preferencesError)
        assertEquals(BigDecimal("20.00"), repository.observePreferences().first().usdToMxnRate)
    }

    @Test
    fun savesValidReminderSettingsAndSyncsScheduler() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        viewModel.onToggleReminders(true)
        viewModel.onLeadDaysChange("7")
        viewModel.onReminderHourChange("10")
        viewModel.onReminderMinuteChange("5")
        viewModel.onSaveReminderSettings()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.reminderSaved)
        assertNull(state.reminderError)
        assertEquals("05", state.reminderMinute)
        assertEquals(listOf(SyncCall(true, 10, 5)), scheduler.calls)
        val stored = repository.observePreferences().first()
        assertTrue(stored.remindersEnabled)
        assertEquals(7, stored.paymentReminderLeadDays)
        assertEquals(10, stored.reminderHour)
        assertEquals(5, stored.reminderMinute)
    }

    @Test
    fun disablingRemindersCancelsSchedulerImmediately() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        viewModel.onToggleReminders(false)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.remindersEnabled)
        assertFalse(repository.observePreferences().first().remindersEnabled)
        assertEquals(
            listOf(
                SyncCall(
                    enabled = false,
                    hour = AppPreferences.DEFAULT_REMINDER_HOUR,
                    minute = AppPreferences.DEFAULT_REMINDER_MINUTE,
                ),
            ),
            scheduler.calls,
        )
    }

    @Test
    fun rejectsOutOfRangeLeadDaysOrHourWithoutSyncingScheduler() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)
        advanceUntilIdle()

        val initialLeadDays = viewModel.state.value.leadDays
        viewModel.onLeadDaysChange("31")
        assertEquals(initialLeadDays, viewModel.state.value.leadDays)

        val initialHour = viewModel.state.value.reminderHour
        viewModel.onReminderHourChange("24")
        assertEquals(initialHour, viewModel.state.value.reminderHour)

        viewModel.onReminderHourChange("60")
        assertEquals(initialHour, viewModel.state.value.reminderHour)

        viewModel.onReminderHourChange("")
        viewModel.onSaveReminderSettings()
        advanceUntilIdle()

        assertFalse(viewModel.state.value.reminderSaved)
        assertEquals(
            DomainError.InvalidDayOfMonth(DomainField.REMINDER_TIME),
            viewModel.state.value.reminderError,
        )
        assertTrue(scheduler.calls.isEmpty())
    }

    @Test
    fun savesBackupScheduleAndTogglesLockOnResume() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val backupScheduler = FakeDriveBackupScheduler()
        val viewModel = createViewModel(repository, scheduler, backupScheduler = backupScheduler)
        advanceUntilIdle()

        viewModel.onToggleBackupSchedule(true)
        viewModel.onBackupHourChange("21")
        viewModel.onBackupMinuteChange("30")
        viewModel.onSaveBackupSchedule()
        viewModel.onToggleLockOnResume(true)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.backupSaved)
        assertNull(state.backupError)
        assertTrue(state.lockOnResumeEnabled)
        assertEquals(listOf(SyncCall(enabled = true, hour = 21, minute = 30)), backupScheduler.calls)
        val stored = repository.observePreferences().first()
        assertTrue(stored.backupScheduleEnabled)
        assertEquals(21, stored.backupHour)
        assertEquals(30, stored.backupMinute)
        assertTrue(stored.lockOnResumeEnabled)
    }

    @Test
    fun disablingBackupScheduleCancelsBackupSchedulerImmediately() = runTest(dispatcher) {
        val repository = FakePreferencesRepository().apply {
            updateBackupSchedule(enabled = true, hour = 22, minute = 15)
        }
        val scheduler = FakeReminderScheduler()
        val backupScheduler = FakeDriveBackupScheduler()
        val viewModel = createViewModel(repository, scheduler, backupScheduler = backupScheduler)
        advanceUntilIdle()

        viewModel.onToggleBackupSchedule(false)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.backupScheduleEnabled)
        assertFalse(repository.observePreferences().first().backupScheduleEnabled)
        assertEquals(
            listOf(SyncCall(enabled = false, hour = 22, minute = 15)),
            backupScheduler.calls,
        )
    }

    @Test
    fun navigatesTutorialStepsWithinBounds() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val scheduler = FakeReminderScheduler()
        val viewModel = createViewModel(repository, scheduler)

        viewModel.onOpenTutorial()
        assertTrue(viewModel.state.value.showTutorial)
        assertEquals(0, viewModel.state.value.tutorialStep)

        viewModel.onPreviousTutorialStep()
        assertEquals(0, viewModel.state.value.tutorialStep)

        repeat(TUTORIAL_STEP_COUNT + 2) {
            viewModel.onNextTutorialStep()
        }
        assertEquals(TUTORIAL_STEP_COUNT - 1, viewModel.state.value.tutorialStep)

        viewModel.onPreviousTutorialStep()
        assertEquals(TUTORIAL_STEP_COUNT - 2, viewModel.state.value.tutorialStep)

        viewModel.onCloseTutorial()
        assertFalse(viewModel.state.value.showTutorial)
    }

    @Test
    fun refreshesExchangeRatesAndUpdatesUiState() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val exchangeRateRepository = FakeExchangeRateRepository(
            nextResult = ExchangeRateFetchResult.Success(
                ExchangeRateSnapshot(
                    base = "MXN",
                    date = LocalDate(2026, 4, 10),
                    usdPerMxn = BigDecimal("0.0525"),
                    jpyPerMxn = BigDecimal("7.6500"),
                    cadPerMxn = BigDecimal("0.0720"),
                ),
            ),
        )
        val viewModel = createViewModel(repository, FakeReminderScheduler(), exchangeRateRepository)
        advanceUntilIdle()

        viewModel.onRefreshExchangeRates()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isRefreshingRates)
        assertTrue(state.exchangeRateRefreshSuccess)
        assertNull(state.exchangeRateRefreshError)
        assertEquals("19.0476", state.usdExchangeRate)
        assertEquals("2026-04-10", state.exchangeRateDate)
        assertEquals("0.0525", state.usdPerMxnDisplay)
        assertEquals("7.65", state.jpyPerMxnDisplay)
        assertEquals("0.072", state.cadPerMxnDisplay)
        val stored = repository.observePreferences().first()
        assertEquals(BigDecimal("19.0476"), stored.usdToMxnRate)
        assertEquals(LocalDate(2026, 4, 10), stored.exchangeRateDate)
    }

    @Test
    fun failedExchangeRateRefreshPreservesPreviousRateAndReportsError() = runTest(dispatcher) {
        val repository = FakePreferencesRepository().apply {
            updateUsdExchangeRate(BigDecimal("19.50"), kotlinx.datetime.Instant.fromEpochSeconds(1))
        }
        val exchangeRateRepository = FakeExchangeRateRepository(
            nextResult = ExchangeRateFetchResult.Failure(OnlineErrorReason.NETWORK),
        )
        val viewModel = createViewModel(repository, FakeReminderScheduler(), exchangeRateRepository)
        advanceUntilIdle()

        viewModel.onRefreshExchangeRates()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isRefreshingRates)
        assertFalse(state.exchangeRateRefreshSuccess)
        assertEquals(OnlineErrorReason.NETWORK, state.exchangeRateRefreshError)
        assertEquals("19.50", state.usdExchangeRate)
        assertEquals(BigDecimal("19.50"), repository.observePreferences().first().usdToMxnRate)
    }

    private fun createViewModel(
        repository: FakePreferencesRepository,
        scheduler: FakeReminderScheduler,
        exchangeRateRepository: FakeExchangeRateRepository = FakeExchangeRateRepository(),
        backupScheduler: FakeDriveBackupScheduler = FakeDriveBackupScheduler(),
    ): OptionsViewModel = OptionsViewModel(
        preferencesRepository = repository,
        updatePreferencesUseCase = UpdatePreferencesUseCase(repository),
        refreshExchangeRatesUseCase = RefreshExchangeRatesUseCase(
            exchangeRateRepository = exchangeRateRepository,
            preferencesRepository = repository,
        ),
        reminderScheduler = scheduler,
        driveBackupScheduler = backupScheduler,
    )
}

private data class SyncCall(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
)

private class FakeReminderScheduler : ReminderScheduler {
    val calls = mutableListOf<SyncCall>()

    override fun syncSchedule(enabled: Boolean, hour: Int, minute: Int) {
        calls += SyncCall(enabled = enabled, hour = hour, minute = minute)
    }
}

private class FakeDriveBackupScheduler : DriveBackupScheduler {
    val calls = mutableListOf<SyncCall>()

    override fun syncSchedule(enabled: Boolean, hour: Int, minute: Int) {
        calls += SyncCall(enabled = enabled, hour = hour, minute = minute)
    }
}
