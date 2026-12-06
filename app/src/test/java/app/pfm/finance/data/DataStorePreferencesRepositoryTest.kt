package app.pfm.finance.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.pfm.finance.data.preferences.AppPreferencesDataStore
import app.pfm.finance.data.repository.DataStorePreferencesRepository
import app.pfm.finance.domain.model.AppPreferences
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
