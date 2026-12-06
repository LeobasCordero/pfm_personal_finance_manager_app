package app.pfm.finance.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.YearMonthKey
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Instant

@Singleton
class AppPreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    fun observePreferences(): Flow<AppPreferences> =
        dataStore.data.map { preferences ->
            val themeMode = preferences[KEY_THEME_MODE]
                ?.let { raw -> runCatching { AppThemeMode.valueOf(raw) }.getOrNull() }
                ?: AppThemeMode.PAPER
            val monthlyIncome = preferences[KEY_MONTHLY_INCOME]
                ?.let { raw -> runCatching { BigDecimal(raw) }.getOrNull() }
                ?: BigDecimal.ZERO
            val usdToMxnRate = preferences[KEY_USD_TO_MXN_RATE]
                ?.let { raw -> runCatching { BigDecimal(raw) }.getOrNull() }
                ?: AppPreferences.DEFAULT_USD_TO_MXN_RATE
            val lastExchangeRateUpdate = preferences[KEY_LAST_EXCHANGE_RATE_UPDATE_MS]
                ?.let { millis -> Instant.fromEpochMilliseconds(millis) }
            val lastReconciledMonth = parseYearMonth(
                year = preferences[KEY_LAST_RECONCILED_YEAR],
                month = preferences[KEY_LAST_RECONCILED_MONTH],
            )
            AppPreferences(
                themeMode = themeMode,
                monthlyIncome = monthlyIncome,
                usdToMxnRate = usdToMxnRate,
                lastExchangeRateUpdate = lastExchangeRateUpdate,
                lastReconciledMonth = lastReconciledMonth,
            ).withReminderAndBackupPreferences(preferences)
        }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun updateMonthlyIncome(income: BigDecimal) {
        dataStore.edit { preferences ->
            preferences[KEY_MONTHLY_INCOME] = income.toPlainString()
        }
    }

    suspend fun updateUsdExchangeRate(rate: BigDecimal, updatedAt: Instant) {
        dataStore.edit { preferences ->
            preferences[KEY_USD_TO_MXN_RATE] = rate.toPlainString()
            preferences[KEY_LAST_EXCHANGE_RATE_UPDATE_MS] = updatedAt.toEpochMilliseconds()
        }
    }

    suspend fun updateLastReconciledMonth(yearMonth: YearMonthKey) {
        dataStore.edit { preferences ->
            preferences[KEY_LAST_RECONCILED_YEAR] = yearMonth.year
            preferences[KEY_LAST_RECONCILED_MONTH] = yearMonth.month
        }
    }

    suspend fun updateReminderSettings(
        enabled: Boolean,
        leadDays: Int,
        hour: Int,
        minute: Int,
    ) {
        dataStore.edit { preferences ->
            preferences[KEY_REMINDERS_ENABLED] = enabled
            preferences[KEY_PAYMENT_REMINDER_LEAD_DAYS] = leadDays
            preferences[KEY_REMINDER_HOUR] = hour
            preferences[KEY_REMINDER_MINUTE] = minute
        }
    }

    suspend fun updateBackupSchedule(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ) {
        dataStore.edit { preferences ->
            preferences[KEY_BACKUP_SCHEDULE_ENABLED] = enabled
            preferences[KEY_BACKUP_HOUR] = hour
            preferences[KEY_BACKUP_MINUTE] = minute
        }
    }

    suspend fun updateLockOnResume(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_LOCK_ON_RESUME_ENABLED] = enabled
        }
    }

    private fun AppPreferences.withReminderAndBackupPreferences(
        preferences: Preferences,
    ): AppPreferences = copy(
        remindersEnabled = preferences[KEY_REMINDERS_ENABLED] ?: true,
        paymentReminderLeadDays = preferences[KEY_PAYMENT_REMINDER_LEAD_DAYS]
            ?: AppPreferences.DEFAULT_REMINDER_LEAD_DAYS,
        reminderHour = preferences[KEY_REMINDER_HOUR] ?: AppPreferences.DEFAULT_REMINDER_HOUR,
        reminderMinute = preferences[KEY_REMINDER_MINUTE] ?: AppPreferences.DEFAULT_REMINDER_MINUTE,
        backupScheduleEnabled = preferences[KEY_BACKUP_SCHEDULE_ENABLED] ?: false,
        backupHour = preferences[KEY_BACKUP_HOUR] ?: AppPreferences.DEFAULT_BACKUP_HOUR,
        backupMinute = preferences[KEY_BACKUP_MINUTE] ?: AppPreferences.DEFAULT_BACKUP_MINUTE,
        lockOnResumeEnabled = preferences[KEY_LOCK_ON_RESUME_ENABLED] ?: false,
    )

    private fun parseYearMonth(year: Int?, month: Int?): YearMonthKey? =
        if (year != null && month != null && month in YearMonthKey.MIN_MONTH..YearMonthKey.MAX_MONTH) {
            YearMonthKey(year = year, month = month)
        } else {
            null
        }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_MONTHLY_INCOME = stringPreferencesKey("monthly_income")
        private val KEY_USD_TO_MXN_RATE = stringPreferencesKey("usd_to_mxn_rate")
        private val KEY_LAST_EXCHANGE_RATE_UPDATE_MS = longPreferencesKey("last_exchange_rate_update_ms")
        private val KEY_LAST_RECONCILED_YEAR = intPreferencesKey("last_reconciled_year")
        private val KEY_LAST_RECONCILED_MONTH = intPreferencesKey("last_reconciled_month")
        private val KEY_REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        private val KEY_PAYMENT_REMINDER_LEAD_DAYS = intPreferencesKey("payment_reminder_lead_days")
        private val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
        private val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        private val KEY_BACKUP_SCHEDULE_ENABLED = booleanPreferencesKey("backup_schedule_enabled")
        private val KEY_BACKUP_HOUR = intPreferencesKey("backup_hour")
        private val KEY_BACKUP_MINUTE = intPreferencesKey("backup_minute")
        private val KEY_LOCK_ON_RESUME_ENABLED = booleanPreferencesKey("lock_on_resume_enabled")
    }
}
