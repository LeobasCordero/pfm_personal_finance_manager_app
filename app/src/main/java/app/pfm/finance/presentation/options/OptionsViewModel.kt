package app.pfm.finance.presentation.options

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.presentation.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class OptionsUiState(
    val theme: ThemeMode = ThemeMode.Paper,
    val leadDays: String = "",
    val leadDaysIssue: CaptureIssue? = null,
    val leadDaysAccepted: Boolean = false,
)

@HiltViewModel
class OptionsViewModel @Inject constructor() : ViewModel() {
    private val _state = MutableStateFlow(OptionsUiState())
    val state: StateFlow<OptionsUiState> = _state.asStateFlow()

    fun onThemeChange(theme: ThemeMode) {
        _state.update { it.copy(theme = theme) }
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
