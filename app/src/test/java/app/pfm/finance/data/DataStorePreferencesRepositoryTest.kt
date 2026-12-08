package app.pfm.finance.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.data.preferences.AppPreferencesDataStore
import app.pfm.finance.data.repository.DataStorePreferencesRepository
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.ExchangeRateSnapshot
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class DataStorePreferencesRepositoryTest {
    @Test
    fun emptyDataStoreEmitsDefaultReminderBackupAndLockPreferences() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val repository = DataStorePreferencesRepository(AppPreferencesDataStore(dataStore))

        val prefs = repository.observePreferences().first()

        assertTrue(prefs.remindersEnabled)
        assertEquals(AppPreferences.DEFAULT_REMINDER_LEAD_DAYS, prefs.paymentReminderLeadDays)
        assertEquals(AppPreferences.DEFAULT_REMINDER_HOUR, prefs.reminderHour)
        assertEquals(AppPreferences.DEFAULT_REMINDER_MINUTE, prefs.reminderMinute)
        assertFalse(prefs.backupScheduleEnabled)
        assertEquals(AppPreferences.DEFAULT_BACKUP_HOUR, prefs.backupHour)
        assertEquals(AppPreferences.DEFAULT_BACKUP_MINUTE, prefs.backupMinute)
        assertFalse(prefs.lockOnResumeEnabled)
        assertEquals(CurrencyCode.MXN, prefs.preferredCurrency)
    }

    @Test
    fun updatesPersistReminderBackupAndLockFieldsWithoutSecrets() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val repository = DataStorePreferencesRepository(AppPreferencesDataStore(dataStore))

        repository.updateReminderSettings(
            enabled = false,
            leadDays = 5,
            hour = 18,
            minute = 30,
        )
        repository.updateBackupSchedule(
            enabled = true,
            hour = 23,
            minute = 15,
        )
        repository.updateLockOnResume(enabled = true)

        val prefs = repository.observePreferences().first()

        assertFalse(prefs.remindersEnabled)
        assertEquals(5, prefs.paymentReminderLeadDays)
        assertEquals(18, prefs.reminderHour)
        assertEquals(30, prefs.reminderMinute)
        assertTrue(prefs.backupScheduleEnabled)
        assertEquals(23, prefs.backupHour)
        assertEquals(15, prefs.backupMinute)
        assertTrue(prefs.lockOnResumeEnabled)

        val storedKeys = dataStore.data.first().asMap().keys.map { it.name }.toSet()
        val expectedKeys = setOf(
            "reminders_enabled",
            "payment_reminder_lead_days",
            "reminder_hour",
            "reminder_minute",
            "backup_schedule_enabled",
            "backup_hour",
            "backup_minute",
            "lock_on_resume_enabled",
        )
        assertEquals(expectedKeys, storedKeys)
        val forbiddenFragments = listOf("key", "secret", "token", "password", "gemini")
        assertTrue(
            storedKeys.none { keyName ->
                forbiddenFragments.any { fragment -> keyName.contains(fragment, ignoreCase = true) }
            },
        )
    }

    @Test
    fun updateExchangeRateSnapshotPersistsAllNonSensitiveRateFields() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val repository = DataStorePreferencesRepository(AppPreferencesDataStore(dataStore))
        val snapshot = ExchangeRateSnapshot(
            base = "MXN",
            date = LocalDate(2026, 12, 6),
            usdPerMxn = BigDecimal("0.05"),
            jpyPerMxn = BigDecimal("7.65"),
            cadPerMxn = BigDecimal("0.068"),
        )
        val updatedAt = Instant.parse("2026-12-06T12:00:00Z")

        repository.updateExchangeRateSnapshot(
            snapshot = snapshot,
            usdToMxnRate = BigDecimal("20.0000"),
            updatedAt = updatedAt,
        )

        val prefs = repository.observePreferences().first()
        assertEquals(0, BigDecimal("20.0000").compareTo(prefs.usdToMxnRate))
        assertEquals(0, BigDecimal("0.05").compareTo(prefs.usdPerMxn))
        assertEquals(0, BigDecimal("7.65").compareTo(prefs.jpyPerMxn))
        assertEquals(0, BigDecimal("0.068").compareTo(prefs.cadPerMxn))
        assertEquals(LocalDate(2026, 12, 6), prefs.exchangeRateDate)
        assertEquals(updatedAt, prefs.lastExchangeRateUpdate)

        val storedKeys = dataStore.data.first().asMap().keys.map { it.name }.toSet()
        val expectedKeys = setOf(
            "usd_to_mxn_rate",
            "usd_per_mxn",
            "jpy_per_mxn",
            "cad_per_mxn",
            "exchange_rate_date",
            "last_exchange_rate_update_ms",
        )
        assertEquals(expectedKeys, storedKeys)
    }

    @Test
    fun updatePreferredCurrencyPersistsValueAndInvalidFallsBackToMxn() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val repository = DataStorePreferencesRepository(AppPreferencesDataStore(dataStore))

        repository.updatePreferredCurrency(CurrencyCode.USD)
        assertEquals(CurrencyCode.USD, repository.observePreferences().first().preferredCurrency)

        dataStore.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                this[stringPreferencesKey("preferred_currency")] = "INVALID_CODE"
            }
        }
        assertEquals(CurrencyCode.MXN, repository.observePreferences().first().preferredCurrency)
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())

        override val data: Flow<Preferences> = state

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }
}
