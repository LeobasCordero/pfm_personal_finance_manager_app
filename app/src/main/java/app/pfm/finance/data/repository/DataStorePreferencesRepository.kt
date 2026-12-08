package app.pfm.finance.data.repository

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.preferences.AppPreferencesDataStore
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.repository.PreferencesRepository
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

class DataStorePreferencesRepository @Inject constructor(
    private val preferencesDataStore: AppPreferencesDataStore,
) : PreferencesRepository {
    override fun observePreferences(): Flow<AppPreferences> =
        preferencesDataStore.observePreferences()

    override suspend fun updateThemeMode(mode: AppThemeMode) {
        preferencesDataStore.updateThemeMode(mode)
    }

    override suspend fun updateMonthlyIncome(income: BigDecimal) {
        preferencesDataStore.updateMonthlyIncome(income)
    }

    override suspend fun updateUsdExchangeRate(rate: BigDecimal, updatedAt: Instant) {
        preferencesDataStore.updateUsdExchangeRate(rate, updatedAt)
    }

    override suspend fun updateExchangeRateSnapshot(
        snapshot: ExchangeRateSnapshot,
        usdToMxnRate: BigDecimal,
        updatedAt: Instant,
        secondaryAttemptDate: LocalDate?,
    ) {
        preferencesDataStore.updateExchangeRateSnapshot(
            snapshot = snapshot,
            usdToMxnRate = usdToMxnRate,
            updatedAt = updatedAt,
            secondaryAttemptDate = secondaryAttemptDate,
        )
    }

    override suspend fun updateLastReconciledMonth(yearMonth: YearMonthKey) {
        preferencesDataStore.updateLastReconciledMonth(yearMonth)
    }

    override suspend fun updateReminderSettings(
        enabled: Boolean,
        leadDays: Int,
        hour: Int,
        minute: Int,
    ) {
        preferencesDataStore.updateReminderSettings(
            enabled = enabled,
            leadDays = leadDays,
            hour = hour,
            minute = minute,
        )
    }

    override suspend fun updateBackupSchedule(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        preferencesDataStore.updateBackupSchedule(
            enabled = enabled,
            hour = hour,
            minute = minute,
        )
    }

    override suspend fun updateLockOnResume(enabled: Boolean) {
        preferencesDataStore.updateLockOnResume(enabled)
    }

    override suspend fun updatePreferredCurrency(currency: CurrencyCode) {
        preferencesDataStore.updatePreferredCurrency(currency)
    }
}
