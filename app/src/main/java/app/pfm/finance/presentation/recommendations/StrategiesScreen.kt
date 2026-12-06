package app.pfm.finance.presentation.recommendations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.DebtRecommendationItem
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
fun StrategiesDestination(
    modifier: Modifier = Modifier,
    viewModel: StrategiesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StrategiesScreen(
        state = state,
        onSelectStrategy = viewModel::onSelectStrategy,
        onOpenEducationalSource = viewModel::onOpenEducationalSource,
        onRetryEducationalSource = viewModel::onRetryEducationalSource,
        onCloseEducationalReader = viewModel::onCloseEducationalReader,
        modifier = modifier,
    )
}

@Composable
fun StrategiesScreen(
    state: StrategiesUiState,
    onSelectStrategy: (DebtStrategy) -> Unit,
    onOpenEducationalSource: (EducationalSource) -> Unit,
    onRetryEducationalSource: () -> Unit,
    onCloseEducationalReader: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LedgerSpacing.s16)
            .padding(bottom = LedgerSpacing.s24),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.strategies_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        EducationalDisclaimerCard()
        val savingsSummary = state.savingsSummary
        if (state.isLoading || savingsSummary == null) {
            Text(
                text = stringResource(R.string.strategies_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            DebtRecommendationsSection(
                selectedStrategy = state.selectedStrategy,
                recommendations = state.debtRecommendations,
                onSelectStrategy = onSelectStrategy,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SavingsSuggestionsSection(summary = savingsSummary)
        }
        if (state.educationalSources.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            EducationalReaderSection(
                sources = state.educationalSources,
                onOpenSource = onOpenEducationalSource,
            )
        }
    }
    EducationalReaderDialog(
        readerState = state.readerState,
        onRetry = onRetryEducationalSource,
        onClose = onCloseEducationalReader,
    )
}

@Composable
private fun EducationalDisclaimerCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = stringResource(R.string.strategies_disclaimer_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.strategies_disclaimer_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DebtRecommendationsSection(
    selectedStrategy: DebtStrategy,
    recommendations: List<DebtRecommendationItem>,
    onSelectStrategy: (DebtStrategy) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        Text(
            text = stringResource(R.string.strategies_debt_heading),
            style = MaterialTheme.typography.titleLarge,
        )
        StrategySelectorRow(
            selectedStrategy = selectedStrategy,
            onSelectStrategy = onSelectStrategy,
        )
        val explanationRes = when (selectedStrategy) {
            DebtStrategy.AVALANCHE -> R.string.strategies_avalanche_description
            DebtStrategy.SNOWBALL -> R.string.strategies_snowball_description
        }
        Text(
            text = stringResource(explanationRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (recommendations.isEmpty()) {
            Text(
                text = stringResource(R.string.strategies_debt_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            recommendations.forEach { item ->
                DebtRecommendationCard(item = item)
            }
        }
    }
}

@Composable
private fun StrategySelectorRow(
    selectedStrategy: DebtStrategy,
    onSelectStrategy: (DebtStrategy) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        FilterChip(
            selected = selectedStrategy == DebtStrategy.AVALANCHE,
            onClick = { onSelectStrategy(DebtStrategy.AVALANCHE) },
            label = { Text(stringResource(R.string.strategies_method_avalanche)) },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = selectedStrategy == DebtStrategy.SNOWBALL,
            onClick = { onSelectStrategy(DebtStrategy.SNOWBALL) },
            label = { Text(stringResource(R.string.strategies_method_snowball)) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DebtRecommendationCard(item: DebtRecommendationItem) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            DebtRecommendationHeader(item = item)
            DebtRecommendationMetrics(item = item)
        }
    }
}

@Composable
private fun DebtRecommendationHeader(item: DebtRecommendationItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.strategies_debt_rank, item.rank),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = item.account.alias.ifBlank { item.account.name },
            style = MaterialTheme.typography.titleMedium,
        )
    }
    if (item.account.alias.isNotBlank() && item.account.alias != item.account.name) {
        Text(
            text = item.account.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DebtRecommendationMetrics(item: DebtRecommendationItem) {
    val mxnLabel = stringResource(R.string.currency_mxn)
    val rateText = item.annualInterestRate?.let { rate ->
        stringResource(R.string.strategies_debt_rate, rate.stripTrailingZeros().toPlainString())
    } ?: stringResource(R.string.strategies_debt_no_rate)

    Text(
        text = stringResource(R.string.strategies_debt_amount, mxnLabel, item.debtMxn.toPlainString()),
        style = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
    Text(
        text = rateText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val minPayment = item.minimumPaymentMxn
    if (minPayment != null) {
        Text(
            text = stringResource(
                R.string.strategies_debt_min_payment,
                mxnLabel,
                minPayment.toPlainString(),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
