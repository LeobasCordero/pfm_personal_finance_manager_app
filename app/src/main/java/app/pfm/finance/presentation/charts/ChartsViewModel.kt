package app.pfm.finance.presentation.charts

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.ChartRange
import app.pfm.finance.domain.model.FinancialChartsData
import app.pfm.finance.domain.model.YearMonthKey
import app.pfm.finance.domain.usecase.ObserveFinancialChartsUseCase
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
import kotlinx.coroutines.flow.update
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

@Immutable
data class ChartsUiState(
    val selectedRange: ChartRange = ChartRange.SIX_MONTHS,
    val selectedMonth: YearMonthKey = currentYearMonth(),
    val data: FinancialChartsData? = null,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ChartsViewModel internal constructor(
    observeFinancialChartsUseCase: ObserveFinancialChartsUseCase,
    referenceMonth: YearMonthKey,
) : ViewModel() {
    @Inject
    constructor(
        observeFinancialChartsUseCase: ObserveFinancialChartsUseCase,
    ) : this(
        observeFinancialChartsUseCase = observeFinancialChartsUseCase,
        referenceMonth = currentYearMonth(),
    )

    private val _selectedRange = MutableStateFlow(ChartRange.SIX_MONTHS)
    private val _selectedMonth = MutableStateFlow(referenceMonth)

    val uiState: StateFlow<ChartsUiState> = combine(_selectedRange, _selectedMonth) { range, month ->
        range to month
    }
        .flatMapLatest { (range, month) ->
            observeFinancialChartsUseCase(range = range, referenceMonth = month).map { data ->
                ChartsUiState(
                    selectedRange = range,
                    selectedMonth = month,
                    data = data,
                    isLoading = false,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ChartsUiState(selectedMonth = referenceMonth),
        )

    fun onSelectRange(range: ChartRange) {
        _selectedRange.value = range
    }

    fun onPreviousMonth() {
        _selectedMonth.update { current ->
            if (current.month == YearMonthKey.MIN_MONTH) {
                YearMonthKey(year = current.year - 1, month = YearMonthKey.MAX_MONTH)
            } else {
                YearMonthKey(year = current.year, month = current.month - 1)
            }
        }
    }

    fun onNextMonth() {
        _selectedMonth.update { current ->
            if (current.month == YearMonthKey.MAX_MONTH) {
                YearMonthKey(year = current.year + 1, month = YearMonthKey.MIN_MONTH)
            } else {
                YearMonthKey(year = current.year, month = current.month + 1)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

internal fun currentYearMonth(): YearMonthKey {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    return YearMonthKey(year = today.year, month = today.monthNumber)
}
