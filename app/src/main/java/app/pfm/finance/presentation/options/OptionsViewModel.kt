package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainField
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.usecase.UpdatePreferencesUseCase
import app.pfm.finance.presentation.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock

@Immutable
data class OptionsUiState(
    val theme: ThemeMode = ThemeMode.Paper,
    val monthlyIncome: String = "",
    val usdExchangeRate: String = "",
    val preferencesSaved: Boolean = false,
    val preferencesError: DomainError? = null,
    val leadDays: String = "",
    val leadDaysIssue: CaptureIssue? = null,
    val leadDaysAccepted: Boolean = false,
)

@HiltViewModel
class OptionsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val updatePreferencesUseCase: UpdatePreferencesUseCase,
) : ViewModel() {
    private val _state = MutableStateFlow(OptionsUiState())
    val state: StateFlow<OptionsUiState> = _state.asStateFlow()

    private var hydrated = false

    init {
        viewModelScope.launch {
            preferencesRepository.observePreferences().collect { prefs ->
                _state.update { current ->
                    val syncedTheme = prefs.themeMode.toUi()
                    if (!hydrated) {
                        hydrated = true
                        current.copy(
                            theme = syncedTheme,
                            monthlyIncome = prefs.monthlyIncome.toPlainString(),
                            usdExchangeRate = prefs.usdToMxnRate.toPlainString(),
                        )
                    } else {
                        current.copy(theme = syncedTheme)
                    }
                }
            }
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
            val sanitized = CaptureValidator.sanitizeAmountInput(
                proposed,
                CurrencyCode.MXN,
            ) ?: return@update current
            current.copy(
                monthlyIncome = sanitized,
                preferencesSaved = false,
                preferencesError = null,
            )
        }
    }

    fun onUsdExchangeRateChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(
                proposed,
                CurrencyCode.MXN,
            ) ?: return@update current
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
        if (income == null) {
            _state.update {
                it.copy(
                    preferencesSaved = false,
                    preferencesError = DomainError.CaptureValidation(
                        field = DomainField.MONTHLY_INCOME,
                        issue = CaptureIssue.NotANumber,
                    ),
                )
            }
            return
        }
        val rate = parseDecimalOrNull(current.usdExchangeRate)
        if (rate == null) {
            _state.update {
                it.copy(
                    preferencesSaved = false,
                    preferencesError = DomainError.InvalidRate,
                )
            }
            return
        }
        viewModelScope.launch {
            val incomeResult = updatePreferencesUseCase.updateMonthlyIncome(income)
            if (incomeResult is DomainResult.Failure) {
                _state.update {
                    it.copy(preferencesSaved = false, preferencesError = incomeResult.error)
                }
                return@launch
            }
            val rateResult = updatePreferencesUseCase.updateUsdExchangeRate(rate, Clock.System.now())
            when (rateResult) {
                is DomainResult.Failure -> _state.update {
                    it.copy(preferencesSaved = false, preferencesError = rateResult.error)
                }
                is DomainResult.Success -> _state.update {
                    it.copy(preferencesSaved = true, preferencesError = null)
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
            current.copy(leadDays = sanitized, leadDaysIssue = null, leadDaysAccepted = false)
        }
    }

    fun onCheckLeadDays() {
        _state.update { current ->
            val issue = CaptureValidator.validateIntegerRange(
                current.leadDays,
                CaptureLimits.REMINDER_LEAD_DAYS_MIN,
                CaptureLimits.REMINDER_LEAD_DAYS_MAX,
            )
            current.copy(leadDaysIssue = issue, leadDaysAccepted = issue == null)
        }
    }
}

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
