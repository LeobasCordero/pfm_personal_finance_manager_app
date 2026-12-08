package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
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

    suspend fun updateReminderSettings(
        enabled: Boolean,
        leadDays: Int,
        hour: Int,
        minute: Int,
    ): DomainResult<Unit> {
        val leadRange = AppPreferences.MIN_LEAD_DAYS..AppPreferences.MAX_LEAD_DAYS
        return when {
            leadDays !in leadRange ->
                DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.REMINDER_LEAD_DAYS))

            !isValidTime(hour, minute) ->
                DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.REMINDER_TIME))

            else -> {
                preferencesRepository.updateReminderSettings(
                    enabled = enabled,
                    leadDays = leadDays,
                    hour = hour,
                    minute = minute,
                )
                DomainResult.Success(Unit)
            }
        }
    }

    suspend fun updateBackupSchedule(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ): DomainResult<Unit> = if (!isValidTime(hour, minute)) {
        DomainResult.Failure(DomainError.InvalidDayOfMonth(DomainField.BACKUP_TIME))
    } else {
        preferencesRepository.updateBackupSchedule(
            enabled = enabled,
            hour = hour,
            minute = minute,
        )
        DomainResult.Success(Unit)
    }

    suspend fun updateLockOnResume(enabled: Boolean): DomainResult<Unit> {
        preferencesRepository.updateLockOnResume(enabled)
        return DomainResult.Success(Unit)
    }

    suspend fun updatePreferredCurrency(currency: CurrencyCode): DomainResult<Unit> {
        preferencesRepository.updatePreferredCurrency(currency)
        return DomainResult.Success(Unit)
    }

    private fun isValidTime(hour: Int, minute: Int): Boolean =
        hour in AppPreferences.MIN_HOUR..AppPreferences.MAX_HOUR &&
            minute in AppPreferences.MIN_MINUTE..AppPreferences.MAX_MINUTE
}
