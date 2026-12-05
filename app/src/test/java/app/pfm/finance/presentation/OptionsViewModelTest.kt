package app.pfm.finance.presentation

import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import app.pfm.finance.presentation.options.OptionsViewModel
import app.pfm.finance.presentation.theme.ThemeMode
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OptionsViewModelTest : MainDispatcherRule() {
    @Test
    fun persistsThemeChangeWithoutOverwritingDraftFields() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = OptionsViewModel(repository, UpdatePreferencesUseCase(repository))
        advanceUntilIdle()

        viewModel.onMonthlyIncomeChange("18500")
        viewModel.onThemeChange(ThemeMode.Ink)
        advanceUntilIdle()

        assertEquals(ThemeMode.Ink, viewModel.state.value.theme)
        assertEquals("18500", viewModel.state.value.monthlyIncome)
        assertEquals(AppThemeMode.INK, repository.observePreferences().first().themeMode)
    }

    @Test
    fun savesValidMonthlyIncomeAndExchangeRate() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = OptionsViewModel(repository, UpdatePreferencesUseCase(repository))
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
        val viewModel = OptionsViewModel(repository, UpdatePreferencesUseCase(repository))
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
    fun validatesLeadDaysWithinAllowedRange() = runTest(dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = OptionsViewModel(repository, UpdatePreferencesUseCase(repository))

        viewModel.onLeadDaysChange("5")
        viewModel.onCheckLeadDays()

        assertTrue(viewModel.state.value.leadDaysAccepted)
        assertNull(viewModel.state.value.leadDaysIssue)
    }
}
