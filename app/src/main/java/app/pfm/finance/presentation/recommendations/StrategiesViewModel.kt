package app.pfm.finance.presentation.recommendations

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.DebtRecommendationItem
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.SavingsSuggestionSummary
import app.pfm.finance.domain.usecase.GenerateSavingsSuggestionsUseCase
import app.pfm.finance.domain.usecase.GetDebtPaymentRecommendationsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class StrategiesUiState(
    val isLoading: Boolean = true,
    val selectedStrategy: DebtStrategy = DebtStrategy.AVALANCHE,
    val debtRecommendations: List<DebtRecommendationItem> = emptyList(),
    val savingsSummary: SavingsSuggestionSummary? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StrategiesViewModel @Inject constructor(
    getDebtPaymentRecommendationsUseCase: GetDebtPaymentRecommendationsUseCase,
    generateSavingsSuggestionsUseCase: GenerateSavingsSuggestionsUseCase,
) : ViewModel() {
    private val _selectedStrategy = MutableStateFlow(DebtStrategy.AVALANCHE)

    private val recommendationsFlow = _selectedStrategy.flatMapLatest { strategy ->
        getDebtPaymentRecommendationsUseCase(strategy).map { recommendations ->
            strategy to recommendations
        }
    }

    val state: StateFlow<StrategiesUiState> = combine(
        recommendationsFlow,
        generateSavingsSuggestionsUseCase(),
    ) { (strategy, recommendations), savingsSummary ->
        StrategiesUiState(
            isLoading = false,
            selectedStrategy = strategy,
            debtRecommendations = recommendations,
            savingsSummary = savingsSummary,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = StrategiesUiState(),
    )

    fun onSelectStrategy(strategy: DebtStrategy) {
        _selectedStrategy.value = strategy
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
