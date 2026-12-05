package app.pfm.finance.presentation.transactions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import app.pfm.finance.core.util.CaptureIssue
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class TransactionEntryUiState(
    val currency: CurrencyCode = CurrencyCode.MXN,
    val amount: String = "",
    val concept: String = "",
    val amountIssue: CaptureIssue? = null,
    val formatAccepted: Boolean = false,
)

@HiltViewModel
class TransactionEntryViewModel @Inject constructor() : ViewModel() {
    private val _state = MutableStateFlow(TransactionEntryUiState())
    val state: StateFlow<TransactionEntryUiState> = _state.asStateFlow()

    fun onAmountChange(proposed: String) {
        _state.update { current ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, current.currency)
                ?: return@update current
            current.copy(amount = sanitized, amountIssue = null, formatAccepted = false)
        }
    }

    fun onConceptChange(proposed: String) {
        _state.update { current ->
            current.copy(
                concept = CaptureValidator.sanitizeBoundedText(proposed, CaptureLimits.CONCEPT_MAX),
                formatAccepted = false,
            )
        }
    }

    fun onCurrencyChange(currency: CurrencyCode) {
        _state.update { current ->
            current.copy(
                currency = currency,
                amount = CaptureValidator.alignAmountToCurrency(current.amount, currency),
                amountIssue = null,
                formatAccepted = false,
            )
        }
    }

    fun onCheckFormat() {
        _state.update { current ->
            val issue = CaptureValidator.validatePositiveAmount(current.amount, current.currency)
            val conceptIssue = CaptureValidator.validateBoundedText(
                current.concept,
                CaptureLimits.CONCEPT_MAX,
            )
            current.copy(
                amountIssue = issue ?: conceptIssue,
                formatAccepted = issue == null && conceptIssue == null,
            )
        }
    }
}
