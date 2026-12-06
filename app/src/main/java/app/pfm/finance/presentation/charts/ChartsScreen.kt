package app.pfm.finance.presentation.charts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.ChartRange
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun ChartsDestination(
    modifier: Modifier = Modifier,
    viewModel: ChartsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ChartsScreen(
        state = state,
        onSelectRange = viewModel::onSelectRange,
        modifier = modifier,
    )
}

@Composable
fun ChartsScreen(
    state: ChartsUiState,
    onSelectRange: (ChartRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = LedgerSpacing.s16,
            vertical = LedgerSpacing.s24,
        ),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        item(key = "header") {
            Text(
                text = stringResource(R.string.charts_heading),
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        item(key = "range_selector") {
            ChartRangeSelector(
                selectedRange = state.selectedRange,
                onSelectRange = onSelectRange,
            )
        }
        val data = state.data
        when {
            state.isLoading || data == null -> {
                item(key = "loading") {
                    Text(
                        text = stringResource(R.string.charts_loading),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            !data.hasData -> {
                item(key = "empty") {
                    ChartsEmptyStateCard()
                }
            }
            else -> {
                item(key = "cash_flow") {
                    MonthlyCashFlowCard(
                        points = data.monthlyCashFlow,
                        hasCashFlowData = data.hasCashFlowData,
                    )
                }
                item(key = "balance_debt") {
                    BalanceVsDebtCard(
                        balanceVsDebt = data.balanceVsDebt,
                        hasBalanceOrDebtData = data.hasBalanceOrDebtData,
                    )
                }
                item(key = "categories") {
                    CategoryExpensesCard(
                        categories = data.topExpenseCategories,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartRangeSelector(
    selectedRange: ChartRange,
    onSelectRange: (ChartRange) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        FilterChip(
            selected = selectedRange == ChartRange.SIX_MONTHS,
            onClick = { onSelectRange(ChartRange.SIX_MONTHS) },
            label = { Text(stringResource(R.string.charts_range_6_months)) },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = selectedRange == ChartRange.TWELVE_MONTHS,
            onClick = { onSelectRange(ChartRange.TWELVE_MONTHS) },
            label = { Text(stringResource(R.string.charts_range_12_months)) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChartsEmptyStateCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s16),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        ) {
            Text(
                text = stringResource(R.string.charts_empty_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = stringResource(R.string.charts_empty_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
