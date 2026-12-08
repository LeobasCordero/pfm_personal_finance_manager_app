package app.pfm.finance.domain.repository

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.YearMonthKey
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

interface PreferencesRepository {
    fun observePreferences(): Flow<AppPreferences>
    suspend fun updateThemeMode(mode: AppThemeMode)
    suspend fun updateMonthlyIncome(income: BigDecimal)
    suspend fun updateUsdExchangeRate(rate: BigDecimal, updatedAt: Instant)
    suspend fun updateExchangeRateSnapshot(
        snapshot: ExchangeRateSnapshot,
        usdToMxnRate: BigDecimal,
        updatedAt: Instant,
        secondaryAttemptDate: LocalDate? = null,
    )
    suspend fun updateLastReconciledMonth(yearMonth: YearMonthKey)
    suspend fun updateReminderSettings(enabled: Boolean, leadDays: Int, hour: Int, minute: Int)
    suspend fun updateBackupSchedule(enabled: Boolean, hour: Int, minute: Int)
    suspend fun updateLockOnResume(enabled: Boolean)
    suspend fun updatePreferredCurrency(currency: CurrencyCode)
}
