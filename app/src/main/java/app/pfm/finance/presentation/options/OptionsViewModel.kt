package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import app.pfm.finance.presentation.theme.ThemeMode
import app.pfm.finance.worker.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

const val TUTORIAL_STEP_COUNT: Int = 4

@Immutable
data class OptionsUiState(
    val theme: ThemeMode = ThemeMode.Paper,
    val monthlyIncome: String = "",
    val usdExchangeRate: String = "",
    val preferencesSaved: Boolean = false,
    val preferencesError: DomainError? = null,
    val remindersEnabled: Boolean = true,
    val leadDays: String = AppPreferences.DEFAULT_REMINDER_LEAD_DAYS.toString(),
    val reminderHour: String = AppPreferences.DEFAULT_REMINDER_HOUR.toString(),
    val reminderMinute: String = formatTwoDigits(AppPreferences.DEFAULT_REMINDER_MINUTE),
    val reminderSaved: Boolean = false,
    val reminderError: DomainError? = null,
    val backupScheduleEnabled: Boolean = false,
    val backupHour: String = AppPreferences.DEFAULT_BACKUP_HOUR.toString(),
    val backupMinute: String = formatTwoDigits(AppPreferences.DEFAULT_BACKUP_MINUTE),
    val backupSaved: Boolean = false,
    val backupError: DomainError? = null,
    val lockOnResumeEnabled: Boolean = false,
    val showTutorial: Boolean = false,
    val tutorialStep: Int = 0,
)

@Immutable
data class OptionsActions(
    val onThemeChange: (ThemeMode) -> Unit,
    val onMonthlyIncomeChange: (String) -> Unit,
    val onUsdExchangeRateChange: (String) -> Unit,
    val onSavePreferences: () -> Unit,
    val onToggleReminders: (Boolean) -> Unit,
    val onLeadDaysChange: (String) -> Unit,
    val onReminderHourChange: (String) -> Unit,
    val onReminderMinuteChange: (String) -> Unit,
    val onSaveReminderSettings: () -> Unit,
    val onToggleBackupSchedule: (Boolean) -> Unit,
    val onBackupHourChange: (String) -> Unit,
    val onBackupMinuteChange: (String) -> Unit,
    val onSaveBackupSchedule: () -> Unit,
    val onToggleLockOnResume: (Boolean) -> Unit,
    val onOpenTutorial: () -> Unit,
    val onCloseTutorial: () -> Unit,
    val onNextTutorialStep: () -> Unit,
    val onPreviousTutorialStep: () -> Unit,
)

@Suppress("TooManyFunctions")
@HiltViewModel
class OptionsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val updatePreferencesUseCase: UpdatePreferencesUseCase,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(OptionsUiState())
    val state: StateFlow<OptionsUiState> = _state.asStateFlow()

    private var hydrated = false
    private var lastPersistedPrefs = AppPreferences()

    init {
        viewModelScope.launch {
            preferencesRepository.observePreferences().collect { prefs ->
                lastPersistedPrefs = prefs
                _state.update { current -> syncWithPreferences(current, prefs) }
            }
        }
    }

    private fun syncWithPreferences(
        current: OptionsUiState,
        prefs: AppPreferences,
    ): OptionsUiState {
        val syncedTheme = prefs.themeMode.toUi()
        return if (!hydrated) {
            hydrated = true
            current.copy(
                theme = syncedTheme,
                monthlyIncome = prefs.monthlyIncome.toPlainString(),
                usdExchangeRate = prefs.usdToMxnRate.toPlainString(),
                remindersEnabled = prefs.remindersEnabled,
                leadDays = prefs.paymentReminderLeadDays.toString(),
                reminderHour = prefs.reminderHour.toString(),
                reminderMinute = formatTwoDigits(prefs.reminderMinute),
                backupScheduleEnabled = prefs.backupScheduleEnabled,
                backupHour = prefs.backupHour.toString(),
                backupMinute = formatTwoDigits(prefs.backupMinute),
                lockOnResumeEnabled = prefs.lockOnResumeEnabled,
            )
        } else {
            current.copy(
                theme = syncedTheme,
                lockOnResumeEnabled = prefs.lockOnResumeEnabled,
            )
        }
    }

    fun onThemeChange(theme: ThemeMode) {
        _state.update { it.copy(theme = theme) }
        viewModelScope.launch {
            updatePreferencesUseCase.updateThemeMode(theme.toDomain())
        }
    }

    fun onMonthlyIncomeChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, CurrencyCode.MXN)
                ?: return@update current
            current.copy(
                monthlyIncome = sanitized,
                preferencesSaved = false,
                preferencesError = null,
            )
        }
    }

    fun onUsdExchangeRateChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, CurrencyCode.MXN)
                ?: return@update current
            current.copy(
                usdExchangeRate = sanitized,
                preferencesSaved = false,
                preferencesError = null,
            )
        }
    }

    fun onSavePreferences() {
        val current = _state.value
        val income = parseMonthlyIncome(current.monthlyIncome)
        val rate = parseDecimalOrNull(current.usdExchangeRate)
        val validationError = when {
            income == null -> DomainError.CaptureValidation(
                field = DomainField.MONTHLY_INCOME,
                issue = CaptureIssue.NotANumber,
            )
            rate == null -> DomainError.InvalidRate
            else -> null
        }
        if (validationError != null) {
            _state.update { it.copy(preferencesSaved = false, preferencesError = validationError) }
            return
        }
        persistFinancialPreferences(requireNotNull(income), requireNotNull(rate))
    }

    private fun persistFinancialPreferences(income: BigDecimal, rate: BigDecimal) {
        viewModelScope.launch {
            val incomeResult = updatePreferencesUseCase.updateMonthlyIncome(income)
            val finalResult = if (incomeResult is DomainResult.Failure) {
                incomeResult
            } else {
                updatePreferencesUseCase.updateUsdExchangeRate(rate, Clock.System.now())
            }
            when (finalResult) {
                is DomainResult.Failure -> _state.update {
                    it.copy(preferencesSaved = false, preferencesError = finalResult.error)
                }
                is DomainResult.Success -> _state.update {
                    it.copy(preferencesSaved = true, preferencesError = null)
                }
            }
        }
    }

    fun onToggleReminders(enabled: Boolean) {
        _state.update {
            it.copy(
                remindersEnabled = enabled,
                reminderSaved = false,
                reminderError = null,
            )
        }
        if (!enabled) {
            val current = _state.value
            val leadDays = current.leadDays.toIntOrNull()
                ?.takeIf { it in AppPreferences.MIN_LEAD_DAYS..AppPreferences.MAX_LEAD_DAYS }
                ?: lastPersistedPrefs.paymentReminderLeadDays
            val hour = current.reminderHour.toIntOrNull()
                ?.takeIf { it in AppPreferences.MIN_HOUR..AppPreferences.MAX_HOUR }
                ?: lastPersistedPrefs.reminderHour
            val minute = current.reminderMinute.toIntOrNull()
                ?.takeIf { it in AppPreferences.MIN_MINUTE..AppPreferences.MAX_MINUTE }
                ?: lastPersistedPrefs.reminderMinute
            viewModelScope.launch {
                val result = updatePreferencesUseCase.updateReminderSettings(
                    enabled = false,
                    leadDays = leadDays,
                    hour = hour,
                    minute = minute,
                )
                if (result is DomainResult.Success) {
                    reminderScheduler.syncSchedule(enabled = false, hour = hour, minute = minute)
                }
            }
        }
    }

    fun onLeadDaysChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeIntegerInput(
                proposed,
                CaptureLimits.DAY_MAX_DIGITS,
            ) ?: return@update current
            current.copy(
                leadDays = sanitized,
                reminderSaved = false,
                reminderError = null,
            )
        }
    }

    fun onReminderHourChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeTimeDigits(proposed, CaptureLimits.HOUR_MAX_DIGITS)
                ?: return@update current
            current.copy(
                reminderHour = sanitized,
                reminderSaved = false,
                reminderError = null,
            )
        }
    }

    fun onReminderMinuteChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeTimeDigits(proposed, CaptureLimits.MINUTE_MAX_DIGITS)
                ?: return@update current
            current.copy(
                reminderMinute = sanitized,
                reminderSaved = false,
                reminderError = null,
            )
        }
    }

    fun onSaveReminderSettings() {
        val current = _state.value
        val leadDays = current.leadDays.toIntOrNull()
        val hour = current.reminderHour.toIntOrNull()
        val minute = current.reminderMinute.toIntOrNull()
        val parseError = when {
            leadDays == null -> DomainError.InvalidDayOfMonth(DomainField.REMINDER_LEAD_DAYS)
            hour == null || minute == null -> DomainError.InvalidDayOfMonth(DomainField.REMINDER_TIME)
            else -> null
        }
        if (parseError != null) {
            _state.update { it.copy(reminderSaved = false, reminderError = parseError) }
            return
        }
        val validLeadDays = requireNotNull(leadDays)
        val validHour = requireNotNull(hour)
        val validMinute = requireNotNull(minute)
        viewModelScope.launch {
            val result = updatePreferencesUseCase.updateReminderSettings(
                enabled = current.remindersEnabled,
                leadDays = validLeadDays,
                hour = validHour,
                minute = validMinute,
            )
            when (result) {
                is DomainResult.Failure -> _state.update {
                    it.copy(reminderSaved = false, reminderError = result.error)
                }
                is DomainResult.Success -> {
                    reminderScheduler.syncSchedule(
                        enabled = current.remindersEnabled,
                        hour = validHour,
                        minute = validMinute,
                    )
                    _state.update {
                        it.copy(
                            reminderMinute = formatTwoDigits(validMinute),
                            reminderSaved = true,
                            reminderError = null,
                        )
                    }
                }
            }
        }
    }

    fun onToggleBackupSchedule(enabled: Boolean) {
        _state.update {
            it.copy(
                backupScheduleEnabled = enabled,
                backupSaved = false,
                backupError = null,
            )
        }
        if (!enabled) {
            val current = _state.value
            val hour = current.backupHour.toIntOrNull()
                ?.takeIf { it in AppPreferences.MIN_HOUR..AppPreferences.MAX_HOUR }
                ?: lastPersistedPrefs.backupHour
            val minute = current.backupMinute.toIntOrNull()
                ?.takeIf { it in AppPreferences.MIN_MINUTE..AppPreferences.MAX_MINUTE }
                ?: lastPersistedPrefs.backupMinute
            viewModelScope.launch {
                updatePreferencesUseCase.updateBackupSchedule(
                    enabled = false,
                    hour = hour,
                    minute = minute,
                )
            }
        }
    }

    fun onBackupHourChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeTimeDigits(proposed, CaptureLimits.HOUR_MAX_DIGITS)
                ?: return@update current
            current.copy(
                backupHour = sanitized,
                backupSaved = false,
                backupError = null,
            )
        }
    }

    fun onBackupMinuteChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeTimeDigits(proposed, CaptureLimits.MINUTE_MAX_DIGITS)
                ?: return@update current
            current.copy(
                backupMinute = sanitized,
                backupSaved = false,
                backupError = null,
            )
        }
    }

    fun onSaveBackupSchedule() {
        val current = _state.value
        val hour = current.backupHour.toIntOrNull()
        val minute = current.backupMinute.toIntOrNull()
        if (hour == null || minute == null) {
            _state.update {
                it.copy(
                    backupSaved = false,
                    backupError = DomainError.InvalidDayOfMonth(DomainField.BACKUP_TIME),
                )
            }
            return
        }
        viewModelScope.launch {
            val result = updatePreferencesUseCase.updateBackupSchedule(
                enabled = current.backupScheduleEnabled,
                hour = hour,
                minute = minute,
            )
            when (result) {
                is DomainResult.Failure -> _state.update {
                    it.copy(backupSaved = false, backupError = result.error)
                }
                is DomainResult.Success -> _state.update {
                    it.copy(
                        backupMinute = formatTwoDigits(minute),
                        backupSaved = true,
                        backupError = null,
                    )
                }
            }
        }
    }

    fun onToggleLockOnResume(enabled: Boolean) {
        _state.update { it.copy(lockOnResumeEnabled = enabled) }
        viewModelScope.launch {
            updatePreferencesUseCase.updateLockOnResume(enabled)
        }
    }

    fun onOpenTutorial() {
        _state.update { it.copy(showTutorial = true, tutorialStep = 0) }
    }

    fun onCloseTutorial() {
        _state.update { it.copy(showTutorial = false) }
    }

    fun onNextTutorialStep() {
        _state.update { current ->
            current.copy(
                tutorialStep = (current.tutorialStep + 1).coerceAtMost(TUTORIAL_STEP_COUNT - 1),
            )
        }
    }

    fun onPreviousTutorialStep() {
        _state.update { current ->
            current.copy(
                tutorialStep = (current.tutorialStep - 1).coerceAtLeast(0),
            )
        }
    }
}

internal fun sanitizeTimeDigits(proposed: String, maxDigits: Int): String? {
    val valid = proposed.isEmpty() ||
        (proposed.length <= maxDigits && proposed.all { it.isDigit() })
    return if (valid) proposed else null
}

private fun formatTwoDigits(value: Int): String = value.toString().padStart(2, '0')

private fun parseMonthlyIncome(raw: String): BigDecimal? =
    if (raw.isBlank()) BigDecimal.ZERO else parseDecimalOrNull(raw)

private fun parseDecimalOrNull(raw: String): BigDecimal? {
    if (raw.isBlank() || raw.endsWith('.')) {
        return null
    }
    return try {
        BigDecimal(raw)
    } catch (_: NumberFormatException) {
        null
    }
}

private fun AppThemeMode.toUi(): ThemeMode = when (this) {
    AppThemeMode.PAPER -> ThemeMode.Paper
    AppThemeMode.INK -> ThemeMode.Ink
    AppThemeMode.CARBON -> ThemeMode.Carbon
}

private fun ThemeMode.toDomain(): AppThemeMode = when (this) {
    ThemeMode.Paper -> AppThemeMode.PAPER
    ThemeMode.Ink -> AppThemeMode.INK
    ThemeMode.Carbon -> AppThemeMode.CARBON
}
