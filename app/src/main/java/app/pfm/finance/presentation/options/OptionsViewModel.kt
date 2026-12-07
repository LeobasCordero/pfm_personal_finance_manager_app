package app.pfm.finance.presentation.options

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.ExchangeRateFetchResult
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.usecase.RefreshExchangeRatesUseCase
import app.pfm.finance.domain.usecase.ResetLocalDatabaseUseCase
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import app.pfm.finance.presentation.theme.ThemeMode
import app.pfm.finance.worker.DriveBackupScheduler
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

@Suppress("TooManyFunctions", "LongParameterList")
@HiltViewModel
class OptionsViewModel private constructor(
    private val preferencesRepository: PreferencesRepository,
    private val updatePreferencesUseCase: UpdatePreferencesUseCase,
    private val refreshExchangeRatesUseCase: RefreshExchangeRatesUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val driveBackupScheduler: DriveBackupScheduler,
    private val resetLocalDatabaseUseCase: ResetLocalDatabaseUseCase?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) : ViewModel() {
    @Inject
    constructor(
        preferencesRepository: PreferencesRepository,
        updatePreferencesUseCase: UpdatePreferencesUseCase,
        refreshExchangeRatesUseCase: RefreshExchangeRatesUseCase,
        reminderScheduler: ReminderScheduler,
        driveBackupScheduler: DriveBackupScheduler,
        resetLocalDatabaseUseCase: ResetLocalDatabaseUseCase,
    ) : this(
        preferencesRepository = preferencesRepository,
        updatePreferencesUseCase = updatePreferencesUseCase,
        refreshExchangeRatesUseCase = refreshExchangeRatesUseCase,
        reminderScheduler = reminderScheduler,
        driveBackupScheduler = driveBackupScheduler,
        resetLocalDatabaseUseCase = resetLocalDatabaseUseCase,
        marker = Unit,
    )

    internal constructor(
        preferencesRepository: PreferencesRepository,
        updatePreferencesUseCase: UpdatePreferencesUseCase,
        refreshExchangeRatesUseCase: RefreshExchangeRatesUseCase,
        reminderScheduler: ReminderScheduler,
        driveBackupScheduler: DriveBackupScheduler,
    ) : this(
        preferencesRepository,
        updatePreferencesUseCase,
        refreshExchangeRatesUseCase,
        reminderScheduler,
        driveBackupScheduler,
        null,
        Unit,
    )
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
        val exchangeRateDate = prefs.exchangeRateDate?.toString()
        val usdPerMxnDisplay = formatRateDisplay(prefs.usdPerMxn)
        val jpyPerMxnDisplay = formatRateDisplay(prefs.jpyPerMxn)
        val cadPerMxnDisplay = formatRateDisplay(prefs.cadPerMxn)
        val hkdPerMxnDisplay = formatRateDisplay(prefs.hkdPerMxn)
        val sgdPerMxnDisplay = formatRateDisplay(prefs.sgdPerMxn)
        return if (!hydrated) {
            hydrated = true
            current.copy(
                theme = syncedTheme,
                monthlyIncome = prefs.monthlyIncome.toPlainString(),
                usdExchangeRate = prefs.usdToMxnRate.toPlainString(),
                exchangeRateDate = exchangeRateDate,
                usdPerMxnDisplay = usdPerMxnDisplay,
                jpyPerMxnDisplay = jpyPerMxnDisplay,
                cadPerMxnDisplay = cadPerMxnDisplay,
                hkdPerMxnDisplay = hkdPerMxnDisplay,
                sgdPerMxnDisplay = sgdPerMxnDisplay,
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
                exchangeRateDate = exchangeRateDate,
                usdPerMxnDisplay = usdPerMxnDisplay,
                jpyPerMxnDisplay = jpyPerMxnDisplay,
                cadPerMxnDisplay = cadPerMxnDisplay,
                hkdPerMxnDisplay = hkdPerMxnDisplay,
                sgdPerMxnDisplay = sgdPerMxnDisplay,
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
                exchangeRateRefreshSuccess = false,
                exchangeRateRefreshError = null,
            )
        }
    }

    fun onRefreshExchangeRates() {
        if (_state.value.isRefreshingRates) {
            return
        }
        _state.update {
            it.copy(
                isRefreshingRates = true,
                exchangeRateRefreshSuccess = false,
                exchangeRateRefreshError = null,
            )
        }
        viewModelScope.launch {
            when (val result = refreshExchangeRatesUseCase(forceSecondary = true)) {
                is ExchangeRateFetchResult.Success -> {
                    val snapshot = result.snapshot
                    _state.update {
                        it.copy(
                            isRefreshingRates = false,
                            usdExchangeRate = deriveUsdToMxnDisplay(snapshot.usdPerMxn),
                            exchangeRateDate = snapshot.date.toString(),
                            usdPerMxnDisplay = formatRateDisplay(snapshot.usdPerMxn),
                            jpyPerMxnDisplay = formatRateDisplay(snapshot.jpyPerMxn) ?: it.jpyPerMxnDisplay,
                            cadPerMxnDisplay = formatRateDisplay(snapshot.cadPerMxn) ?: it.cadPerMxnDisplay,
                            hkdPerMxnDisplay = formatRateDisplay(snapshot.hkdPerMxn) ?: it.hkdPerMxnDisplay,
                            sgdPerMxnDisplay = formatRateDisplay(snapshot.sgdPerMxn) ?: it.sgdPerMxnDisplay,
                            exchangeRateRefreshSuccess = true,
                            exchangeRateRefreshError = null,
                            preferencesSaved = false,
                            preferencesError = null,
                        )
                    }
                }
                is ExchangeRateFetchResult.Failure -> _state.update {
                    it.copy(
                        isRefreshingRates = false,
                        exchangeRateRefreshSuccess = false,
                        exchangeRateRefreshError = result.reason,
                    )
                }
            }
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
            val sanitized = CaptureValidator.sanitizeBoundedInteger(
                proposed = proposed,
                min = CaptureLimits.REMINDER_LEAD_DAYS_MIN,
                max = CaptureLimits.REMINDER_LEAD_DAYS_MAX,
                maxDigits = CaptureLimits.DAY_MAX_DIGITS,
            ) ?: return@update current
            current.copy(leadDays = sanitized, reminderSaved = false, reminderError = null)
        }
    }

    fun onReminderHourChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeHourInput(proposed) ?: return@update current
            current.copy(reminderHour = sanitized, reminderSaved = false, reminderError = null)
        }
    }

    fun onReminderMinuteChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeMinuteInput(proposed) ?: return@update current
            current.copy(reminderMinute = sanitized, reminderSaved = false, reminderError = null)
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
                val result = updatePreferencesUseCase.updateBackupSchedule(
                    enabled = false,
                    hour = hour,
                    minute = minute,
                )
                if (result is DomainResult.Success) {
                    driveBackupScheduler.syncSchedule(
                        enabled = false,
                        hour = hour,
                        minute = minute,
                    )
                }
            }
        }
    }

    fun onBackupHourChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeHourInput(proposed) ?: return@update current
            current.copy(backupHour = sanitized, backupSaved = false, backupError = null)
        }
    }

    fun onBackupMinuteChange(proposed: String) {
        _state.update { current ->
            val sanitized = sanitizeMinuteInput(proposed) ?: return@update current
            current.copy(backupMinute = sanitized, backupSaved = false, backupError = null)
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
                is DomainResult.Success -> {
                    driveBackupScheduler.syncSchedule(
                        enabled = current.backupScheduleEnabled,
                        hour = hour,
                        minute = minute,
                    )
                    _state.update {
                        it.copy(
                            backupMinute = formatTwoDigits(minute),
                            backupSaved = true,
                            backupError = null,
                        )
                    }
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
            current.copy(tutorialStep = (current.tutorialStep - 1).coerceAtLeast(0))
        }
    }

    fun onResetLocalDatabase() {
        val useCase = resetLocalDatabaseUseCase ?: return
        viewModelScope.launch {
            useCase()
            _state.update { it.copy(databaseResetSuccess = true) }
        }
    }

    fun onConsumeFeedback() {
        _state.update {
            it.copy(
                preferencesSaved = false,
                exchangeRateRefreshSuccess = false,
                reminderSaved = false,
                backupSaved = false,
                databaseResetSuccess = false,
            )
        }
    }

    fun onDismissError() {
        _state.update {
            it.copy(
                preferencesError = null,
                exchangeRateRefreshError = null,
                reminderError = null,
                backupError = null,
            )
        }
    }
}
