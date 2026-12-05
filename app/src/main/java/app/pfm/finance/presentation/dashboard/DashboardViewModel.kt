package app.pfm.finance.presentation.dashboard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.model.MonthRolloverStatus
import app.pfm.finance.domain.usecase.CheckMonthRolloverUseCase
import app.pfm.finance.domain.usecase.ObserveDashboardSummaryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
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
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
    private val checkMonthRolloverUseCase: CheckMonthRolloverUseCase,
) : ViewModel() {
    private val _isConfirmingRollover = MutableStateFlow(false)

    val state: StateFlow<DashboardUiState> = combine(
        observeDashboardSummaryUseCase(),
        checkMonthRolloverUseCase.observeStatus(),
        _isConfirmingRollover,
    ) { summary, rolloverStatus, isConfirmingRollover ->
        DashboardUiState(
            isLoading = false,
            summary = summary,
            rolloverStatus = rolloverStatus,
            isConfirmingRollover = isConfirmingRollover,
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

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
