package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.repository.PreferencesRepository
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.datetime.Instant

class UpdatePreferencesUseCase @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
) {
    suspend fun updateThemeMode(mode: AppThemeMode): DomainResult<Unit> {
        preferencesRepository.updateThemeMode(mode)
        return DomainResult.Success(Unit)
    }

    suspend fun updateMonthlyIncome(
        income: BigDecimal,
        currency: CurrencyCode = CurrencyCode.MXN,
    ): DomainResult<Unit> {
        val error = validateNonNegativeMoney(income, currency, DomainField.MONTHLY_INCOME)
        return if (error != null) {
            DomainResult.Failure(error)
        } else {
            preferencesRepository.updateMonthlyIncome(income)
            DomainResult.Success(Unit)
        }
    }

    suspend fun updateUsdExchangeRate(rate: BigDecimal, updatedAt: Instant): DomainResult<Unit> =
        if (rate.signum() <= 0) {
            DomainResult.Failure(DomainError.InvalidRate)
        } else {
            preferencesRepository.updateUsdExchangeRate(rate, updatedAt)
            DomainResult.Success(Unit)
        }

    suspend fun updateLastReconciledMonth(yearMonth: YearMonthKey): DomainResult<Unit> {
        preferencesRepository.updateLastReconciledMonth(yearMonth)
        return DomainResult.Success(Unit)
    }
}
