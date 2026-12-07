@file:Suppress("TooManyFunctions")

package app.pfm.finance.presentation.recommendations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.DebtAccountProgress
import app.pfm.finance.domain.model.DebtAccountStatus
import app.pfm.finance.domain.model.DebtRecommendationItem
import app.pfm.finance.domain.model.DebtStrategy
import app.pfm.finance.domain.model.DebtStrategyStatus
import app.pfm.finance.domain.model.EducationalSource
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LocalLedgerSemanticColors

@Composable
fun StrategiesDestination(
    modifier: Modifier = Modifier,
    viewModel: StrategiesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    StrategiesScreen(
        state = state,
        onSelectStrategy = viewModel::onSelectStrategy,
        onActivateStrategy = viewModel::onActivateStrategy,
        onClearStrategy = viewModel::onClearStrategy,
        onConsumeFeedback = viewModel::onConsumeFeedback,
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
    onActivateStrategy: () -> Unit = {},
    onClearStrategy: () -> Unit = {},
    onConsumeFeedback: () -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    SuccessToastEffect(
        message = if (state.strategySavedFeedback) stringResource(R.string.strategies_plan_activated) else null,
        onConsumed = onConsumeFeedback,
    )

    Column(modifier = modifier.fillMaxSize()) {
        StrategiesTabBar(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            Text(
                text = stringResource(R.string.strategies_heading),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = LedgerSpacing.s16),
            )
            EducationalDisclaimerCard()
            StrategiesTabContent(
                selectedTab = selectedTab,
                state = state,
                onSelectStrategy = onSelectStrategy,
                onActivateStrategy = onActivateStrategy,
                onClearStrategy = onClearStrategy,
                onOpenEducationalSource = onOpenEducationalSource,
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
private fun StrategiesTabBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            text = { Text(stringResource(R.string.strategies_tab_debt)) },
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            text = { Text(stringResource(R.string.strategies_tab_savings)) },
        )
        Tab(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            text = { Text(stringResource(R.string.strategies_tab_readings)) },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun StrategiesTabContent(
    selectedTab: Int,
    state: StrategiesUiState,
    onSelectStrategy: (DebtStrategy) -> Unit,
    onActivateStrategy: () -> Unit,
    onClearStrategy: () -> Unit,
    onOpenEducationalSource: (EducationalSource) -> Unit,
) {
    val savingsSummary = state.savingsSummary
    when (selectedTab) {
        0 -> if (state.isLoading || savingsSummary == null) {
            Text(
                text = stringResource(R.string.strategies_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            DebtRecommendationsSection(
                selectedStrategy = state.selectedStrategy,
                recommendations = state.debtRecommendations,
                activePlanStatus = state.activePlanStatus,
                onSelectStrategy = onSelectStrategy,
                onActivateStrategy = onActivateStrategy,
                onClearStrategy = onClearStrategy,
            )
        }
        1 -> if (state.isLoading || savingsSummary == null) {
            Text(
                text = stringResource(R.string.strategies_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            SavingsSuggestionsSection(summary = savingsSummary)
        }
        else -> EducationalReaderSection(
            sources = state.educationalSources,
            onOpenSource = onOpenEducationalSource,
        )
    }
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
    activePlanStatus: DebtStrategyStatus?,
    onSelectStrategy: (DebtStrategy) -> Unit,
    onActivateStrategy: () -> Unit,
    onClearStrategy: () -> Unit,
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
        DetailedStrategyGuideCard(selectedStrategy = selectedStrategy)
        if (recommendations.isNotEmpty()) {
            Button(
                onClick = onActivateStrategy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.strategies_activate_plan))
            }
        }
        if (activePlanStatus != null) {
            DebtStrategyStatusCard(
                status = activePlanStatus,
                onClearStrategy = onClearStrategy,
            )
        }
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
private fun DetailedStrategyGuideCard(selectedStrategy: DebtStrategy) {
    val summaryRes = when (selectedStrategy) {
        DebtStrategy.AVALANCHE -> R.string.strategies_avalanche_description
        DebtStrategy.SNOWBALL -> R.string.strategies_snowball_description
    }
    val detailRes = when (selectedStrategy) {
        DebtStrategy.AVALANCHE -> R.string.strategies_avalanche_detailed
        DebtStrategy.SNOWBALL -> R.string.strategies_snowball_detailed
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        ) {
            Text(
                text = stringResource(R.string.strategies_detailed_guide_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(summaryRes),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(detailRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DebtStrategyStatusCard(
    status: DebtStrategyStatus,
    onClearStrategy: () -> Unit,
) {
    val methodName = stringResource(
        if (status.plan.strategy == DebtStrategy.AVALANCHE) {
            R.string.strategies_method_avalanche
        } else {
            R.string.strategies_method_snowball
        },
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        ) {
            Text(
                text = stringResource(R.string.strategies_status_heading, methodName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            DebtStrategyMetricsBlock(status = status)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            status.accountProgress.forEach { progress ->
                DebtAccountProgressRow(progress = progress)
            }
            OutlinedButton(
                onClick = onClearStrategy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.strategies_clear_plan))
            }
        }
    }
}

@Composable
private fun DebtStrategyMetricsBlock(status: DebtStrategyStatus) {
    val semantic = LocalLedgerSemanticColors.current
    Text(
        text = stringResource(R.string.strategies_status_started, status.plan.createdDate.toString()),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = stringResource(R.string.strategies_status_progress, status.progressPercent),
        style = MaterialTheme.typography.bodyMedium,
    )
    LinearProgressIndicator(
        progress = { status.progressPercent / 100f },
        modifier = Modifier.fillMaxWidth(),
    )
    FormattedAmountText(
        currency = CurrencyCode.MXN,
        amount = status.plan.initialTotalDebtMxn,
        prefixLabel = stringResource(R.string.strategies_status_initial_debt),
    )
    FormattedAmountText(
        currency = CurrencyCode.MXN,
        amount = status.currentTotalDebtMxn,
        prefixLabel = stringResource(R.string.strategies_status_current_debt),
        color = semantic.chargeRed,
    )
    FormattedAmountText(
        currency = CurrencyCode.MXN,
        amount = status.reducedDebtMxn,
        prefixLabel = stringResource(R.string.strategies_status_reduced_debt),
        color = semantic.incomeGreen,
    )
    status.focusAccountName?.let { focus ->
        Text(
            text = stringResource(R.string.strategies_status_focus, focus),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun DebtAccountProgressRow(progress: DebtAccountProgress) {
    val semantic = LocalLedgerSemanticColors.current
    val (statusRes, statusColor) = when (progress.status) {
        DebtAccountStatus.PENDING -> R.string.strategies_account_pending to semantic.chargeRed
        DebtAccountStatus.IN_PROGRESS -> R.string.strategies_account_in_progress to semantic.partialOrange
        DebtAccountStatus.PAID_OFF -> R.string.strategies_account_paid_off to semantic.incomeGreen
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = progress.account.alias.ifBlank { progress.account.name },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(statusRes),
            style = MaterialTheme.typography.labelMedium,
            color = statusColor,
        )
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
            FormattedAmountText(
                currency = CurrencyCode.MXN,
                amount = item.debtMxn,
                prefixLabel = stringResource(R.string.accounts_current_debt),
            )
            val rateText = item.annualInterestRate?.let { rate ->
                stringResource(R.string.strategies_debt_rate, rate.stripTrailingZeros().toPlainString())
            } ?: stringResource(R.string.strategies_debt_no_rate)
            Text(
                text = rateText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
