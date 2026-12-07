package app.pfm.finance.presentation.recommendations

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.DebtRecommendationItem
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.DebtStrategyStatus
import app.pfm.finance.domain.model.EducationalArticle
import app.pfm.finance.domain.model.EducationalReadResult
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.domain.model.OnlineErrorReason
import app.pfm.finance.domain.model.SavingsSuggestionSummary
import app.pfm.finance.domain.usecase.GenerateSavingsSuggestionsUseCase
import app.pfm.finance.domain.usecase.GetDebtPaymentRecommendationsUseCase
import app.pfm.finance.domain.usecase.GetEducationalSourcesUseCase
import app.pfm.finance.domain.usecase.ManageDebtStrategyPlanUseCase
import app.pfm.finance.domain.usecase.ReadEducationalSourceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
sealed interface EducationalReaderUiState {
    data object Closed : EducationalReaderUiState
    data class Loading(val source: EducationalSource) : EducationalReaderUiState
    data class Content(
        val source: EducationalSource,
        val article: EducationalArticle,
    ) : EducationalReaderUiState
    data class Error(
        val source: EducationalSource,
        val reason: OnlineErrorReason,
    ) : EducationalReaderUiState
}

@Immutable
data class StrategiesUiState(
    val isLoading: Boolean = true,
    val selectedStrategy: DebtStrategy = DebtStrategy.AVALANCHE,
    val debtRecommendations: List<DebtRecommendationItem> = emptyList(),
    val activePlanStatus: DebtStrategyStatus? = null,
    val strategySavedFeedback: Boolean = false,
    val savingsSummary: SavingsSuggestionSummary? = null,
    val educationalSources: List<EducationalSource> = emptyList(),
    val readerState: EducationalReaderUiState = EducationalReaderUiState.Closed,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StrategiesViewModel private constructor(
    getDebtPaymentRecommendationsUseCase: GetDebtPaymentRecommendationsUseCase,
    generateSavingsSuggestionsUseCase: GenerateSavingsSuggestionsUseCase,
    getEducationalSourcesUseCase: GetEducationalSourcesUseCase,
    private val readEducationalSourceUseCase: ReadEducationalSourceUseCase,
    private val manageDebtStrategyPlanUseCase: ManageDebtStrategyPlanUseCase?,
    @Suppress("UnusedPrivateProperty") marker: Unit,
) : ViewModel() {
    @Inject
    constructor(
        getDebtPaymentRecommendationsUseCase: GetDebtPaymentRecommendationsUseCase,
        generateSavingsSuggestionsUseCase: GenerateSavingsSuggestionsUseCase,
        getEducationalSourcesUseCase: GetEducationalSourcesUseCase,
        readEducationalSourceUseCase: ReadEducationalSourceUseCase,
        manageDebtStrategyPlanUseCase: ManageDebtStrategyPlanUseCase,
    ) : this(
        getDebtPaymentRecommendationsUseCase = getDebtPaymentRecommendationsUseCase,
        generateSavingsSuggestionsUseCase = generateSavingsSuggestionsUseCase,
        getEducationalSourcesUseCase = getEducationalSourcesUseCase,
        readEducationalSourceUseCase = readEducationalSourceUseCase,
        manageDebtStrategyPlanUseCase = manageDebtStrategyPlanUseCase,
        marker = Unit,
    )

    internal constructor(
        getDebtPaymentRecommendationsUseCase: GetDebtPaymentRecommendationsUseCase,
        generateSavingsSuggestionsUseCase: GenerateSavingsSuggestionsUseCase,
        getEducationalSourcesUseCase: GetEducationalSourcesUseCase,
        readEducationalSourceUseCase: ReadEducationalSourceUseCase,
    ) : this(
        getDebtPaymentRecommendationsUseCase = getDebtPaymentRecommendationsUseCase,
        generateSavingsSuggestionsUseCase = generateSavingsSuggestionsUseCase,
        getEducationalSourcesUseCase = getEducationalSourcesUseCase,
        readEducationalSourceUseCase = readEducationalSourceUseCase,
        manageDebtStrategyPlanUseCase = null,
        marker = Unit,
    )

    private val educationalSources: List<EducationalSource> = getEducationalSourcesUseCase()
    private val _selectedStrategy = MutableStateFlow(DebtStrategy.AVALANCHE)
    private val _readerState = MutableStateFlow<EducationalReaderUiState>(EducationalReaderUiState.Closed)
    private val _strategySaved = MutableStateFlow(false)
    private var readerJob: Job? = null

    private val recommendationsFlow = _selectedStrategy.flatMapLatest { strategy ->
        getDebtPaymentRecommendationsUseCase(strategy).map { recommendations ->
            strategy to recommendations
        }
    }

    private val planStatusFlow = manageDebtStrategyPlanUseCase?.observeStatus() ?: flowOf(null)

    val state: StateFlow<StrategiesUiState> = combine(
        recommendationsFlow,
        generateSavingsSuggestionsUseCase(),
        _readerState,
        planStatusFlow,
        _strategySaved,
    ) { (strategy, recommendations), savingsSummary, readerState, planStatus, strategySaved ->
        StrategiesUiState(
            isLoading = false,
            selectedStrategy = strategy,
            debtRecommendations = recommendations,
            activePlanStatus = planStatus,
            strategySavedFeedback = strategySaved,
            savingsSummary = savingsSummary,
            educationalSources = educationalSources,
            readerState = readerState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = StrategiesUiState(educationalSources = educationalSources),
    )

    fun onSelectStrategy(strategy: DebtStrategy) {
        _selectedStrategy.value = strategy
    }

    fun onActivateStrategy() {
        val useCase = manageDebtStrategyPlanUseCase ?: return
        val selected = _selectedStrategy.value
        viewModelScope.launch {
            useCase.activateStrategy(selected)
            _strategySaved.value = true
        }
    }

    fun onClearStrategy() {
        val useCase = manageDebtStrategyPlanUseCase ?: return
        viewModelScope.launch {
            useCase.clearStrategy()
        }
    }

    fun onConsumeFeedback() {
        _strategySaved.value = false
    }

    fun onOpenEducationalSource(source: EducationalSource) {
        readerJob?.cancel()
        _readerState.value = EducationalReaderUiState.Loading(source)
        readerJob = viewModelScope.launch {
            _readerState.value = when (val result = readEducationalSourceUseCase(source)) {
                is EducationalReadResult.Success -> EducationalReaderUiState.Content(
                    source = source,
                    article = result.article,
                )
                is EducationalReadResult.Failure -> EducationalReaderUiState.Error(
                    source = source,
                    reason = result.reason,
                )
            }
        }
    }

    fun onRetryEducationalSource() {
        val errorState = _readerState.value as? EducationalReaderUiState.Error ?: return
        onOpenEducationalSource(errorState.source)
    }

    fun onCloseEducationalReader() {
        readerJob?.cancel()
        readerJob = null
        _readerState.value = EducationalReaderUiState.Closed
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
