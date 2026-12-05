package app.pfm.finance.domain

import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.testng.annotations.Test

class UpdatePreferencesUseCaseTest {
    @Test
    fun savesThemeModeAndMonthlyIncome() = runTest {
        val repository = FakePreferencesRepository()
        val useCase = UpdatePreferencesUseCase(repository)

        val themeResult = useCase.updateThemeMode(AppThemeMode.INK)
        val incomeResult = useCase.updateMonthlyIncome(BigDecimal("35000.00"))
        val monthResult = useCase.updateLastReconciledMonth(YearMonthKey(2026, 3))

        assertEquals(DomainResult.Success(Unit), themeResult)
        assertEquals(DomainResult.Success(Unit), incomeResult)
        assertEquals(DomainResult.Success(Unit), monthResult)
        val stored = repository.observePreferences().first()
        assertEquals(AppThemeMode.INK, stored.themeMode)
        assertEquals(BigDecimal("35000.00"), stored.monthlyIncome)
        assertEquals(YearMonthKey(2026, 3), stored.lastReconciledMonth)
    }

    @Test
    fun rejectsNegativeMonthlyIncome() = runTest {
        val repository = FakePreferencesRepository()
        val useCase = UpdatePreferencesUseCase(repository)

        val result = useCase.updateMonthlyIncome(BigDecimal("-1.00"))

        assertEquals(
            DomainResult.Failure(DomainError.NegativeAmount(DomainField.MONTHLY_INCOME)),
            result,
        )
        assertEquals(BigDecimal.ZERO, repository.observePreferences().first().monthlyIncome)
    }

    @Test
    fun rejectsZeroOrNegativeUsdExchangeRateAndKeepsPreviousValue() = runTest {
        val repository = FakePreferencesRepository()
        val useCase = UpdatePreferencesUseCase(repository)
        val timestamp = Instant.fromEpochMilliseconds(1_700_000_000_000L)
        useCase.updateUsdExchangeRate(BigDecimal("19.50"), timestamp)

        val zeroResult = useCase.updateUsdExchangeRate(BigDecimal.ZERO, timestamp)
        val negativeResult = useCase.updateUsdExchangeRate(BigDecimal("-18.00"), timestamp)

        assertEquals(DomainResult.Failure(DomainError.InvalidRate), zeroResult)
        assertEquals(DomainResult.Failure(DomainError.InvalidRate), negativeResult)
        assertEquals(BigDecimal("19.50"), repository.observePreferences().first().usdToMxnRate)
    }
}
