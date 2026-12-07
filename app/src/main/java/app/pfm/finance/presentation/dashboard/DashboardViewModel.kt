package app.pfm.finance.presentation.dashboard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.domain.model.DomainResult
import app.pfm.finance.domain.model.MonthRolloverStatus
import app.pfm.finance.domain.usecase.CheckMonthRolloverUseCase
import app.pfm.finance.domain.usecase.ObserveDashboardSummaryUseCase
import app.pfm.finance.domain.usecase.SaveAccountUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class DashboardUiState(
    val isLoading: Boolean = true,
    val summary: DashboardSummary? = null,
    val rolloverStatus: MonthRolloverStatus? = null,
    val isConfirmingRollover: Boolean = false,
    val paymentSavedFeedback: Boolean = false,
    val paymentError: DomainError? = null,
)

@HiltViewModel
class DashboardViewModel private constructor(
    observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
    private val checkMonthRolloverUseCase: CheckMonthRolloverUseCase,
    private val saveAccountUseCase: SaveAccountUseCase?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) : ViewModel() {
    @Inject
    constructor(
        observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
        checkMonthRolloverUseCase: CheckMonthRolloverUseCase,
        saveAccountUseCase: SaveAccountUseCase,
    ) : this(
        observeDashboardSummaryUseCase = observeDashboardSummaryUseCase,
        checkMonthRolloverUseCase = checkMonthRolloverUseCase,
        saveAccountUseCase = saveAccountUseCase,
        marker = Unit,
    )

    internal constructor(
        observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
        checkMonthRolloverUseCase: CheckMonthRolloverUseCase,
    ) : this(
        observeDashboardSummaryUseCase = observeDashboardSummaryUseCase,
        checkMonthRolloverUseCase = checkMonthRolloverUseCase,
        saveAccountUseCase = null,
        marker = Unit,
    )

    private val _isConfirmingRollover = MutableStateFlow(false)
    private val _paymentSaved = MutableStateFlow(false)
    private val _paymentError = MutableStateFlow<DomainError?>(null)

    val state: StateFlow<DashboardUiState> = combine(
        observeDashboardSummaryUseCase(),
        checkMonthRolloverUseCase.observeStatus(),
        _isConfirmingRollover,
        _paymentSaved,
        _paymentError,
    ) { summary, rolloverStatus, isConfirmingRollover, paymentSaved, paymentError ->
        DashboardUiState(
            isLoading = false,
            summary = summary,
            rolloverStatus = rolloverStatus,
            isConfirmingRollover = isConfirmingRollover,
            paymentSavedFeedback = paymentSaved,
            paymentError = paymentError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardUiState(),
    )

    fun onConfirmMonthRollover() {
        val month = state.value.rolloverStatus?.currentMonth ?: return
        if (_isConfirmingRollover.value) return
        viewModelScope.launch {
            _isConfirmingRollover.value = true
            try {
                checkMonthRolloverUseCase.confirmCurrentBalances(month)
            } finally {
                _isConfirmingRollover.value = false
            }
        }
    }

    fun onSaveCardPayments(account: Account, minPaymentRaw: String, noInterestRaw: String) {
        val useCase = saveAccountUseCase ?: return
        val parsedMin = minPaymentRaw.trim().ifBlank { null }?.let { runCatching { BigDecimal(it) }.getOrNull() }
        val parsedNoInt = noInterestRaw.trim().ifBlank { null }?.let { runCatching { BigDecimal(it) }.getOrNull() }
        viewModelScope.launch {
            val updated = account.copy(
                minimumMonthlyPayment = parsedMin,
                noInterestPayment = parsedNoInt,
            )
            when (val result = useCase(updated)) {
                is DomainResult.Failure -> _paymentError.value = result.error
                is DomainResult.Success -> {
                    _paymentError.value = null
                    _paymentSaved.value = true
                }
            }
        }
    }

    fun onConsumeFeedback() {
        _paymentSaved.value = false
    }

    fun onDismissError() {
        _paymentError.value = null
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
