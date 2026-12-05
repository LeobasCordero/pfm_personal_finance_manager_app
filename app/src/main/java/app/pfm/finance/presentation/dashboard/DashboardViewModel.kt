package app.pfm.finance.presentation.dashboard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.DashboardSummary
import app.pfm.finance.domain.usecase.ObserveDashboardSummaryUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class DashboardUiState(
    val isLoading: Boolean = true,
    val summary: DashboardSummary? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
) : ViewModel() {
    val state: StateFlow<DashboardUiState> = observeDashboardSummaryUseCase()
        .map { summary ->
            DashboardUiState(
                isLoading = false,
                summary = summary,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DashboardUiState(),
        )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
