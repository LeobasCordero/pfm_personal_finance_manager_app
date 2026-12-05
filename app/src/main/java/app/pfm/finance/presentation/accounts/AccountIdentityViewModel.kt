package app.pfm.finance.presentation.accounts

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class AccountIdentityUiState(
    val alias: String = "",
    val lastFour: String = "",
    val lastFourIssue: CaptureIssue? = null,
    val formatAccepted: Boolean = false,
)

@HiltViewModel
class AccountIdentityViewModel @Inject constructor() : ViewModel() {
    private val _state = MutableStateFlow(AccountIdentityUiState())
    val state: StateFlow<AccountIdentityUiState> = _state.asStateFlow()

    fun onAliasChange(proposed: String) {
        _state.update { current ->
            current.copy(
                alias = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.ALIAS_MAX),
                formatAccepted = false,
            )
        }
    }

    fun onLastFourChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeLastFour(proposed) ?: return@update current
            current.copy(lastFour = sanitized, lastFourIssue = null, formatAccepted = false)
        }
    }

    fun onCheckFormat() {
        _state.update { current ->
            val lastFourIssue = CaptureValidator.validateLastFour(current.lastFour)
            val aliasIssue = CaptureValidator.validateBoundedText(current.alias, CaptureLimits.ALIAS_MAX)
            current.copy(
                lastFourIssue = lastFourIssue,
                formatAccepted = lastFourIssue == null && aliasIssue == null,
            )
        }
    }
}
