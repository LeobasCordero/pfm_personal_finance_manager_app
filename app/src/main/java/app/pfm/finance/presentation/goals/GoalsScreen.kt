package app.pfm.finance.presentation.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun GoalsDestination(
    modifier: Modifier = Modifier,
    viewModel: GoalsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    GoalsScreen(
        state = state,
        actions = GoalsScreenActions(
            onNameChange = viewModel::onNameChange,
            onPurposeChange = viewModel::onPurposeChange,
            onTargetAmountChange = viewModel::onTargetAmountChange,
            onCurrencyChange = viewModel::onCurrencyChange,
            onTargetDateChange = viewModel::onTargetDateChange,
            onSaveGoal = viewModel::onSaveGoal,
            onStartEditGoal = viewModel::onStartEditGoal,
            onCancelEdit = viewModel::onCancelEdit,
            onDeactivateGoal = viewModel::onDeactivateGoal,
            onStartContribution = viewModel::onStartContribution,
            onCancelContribution = viewModel::onCancelContribution,
            onContributionAmountChange = viewModel::onContributionAmountChange,
            onContributionDateChange = viewModel::onContributionDateChange,
            onContributionNoteChange = viewModel::onContributionNoteChange,
            onSaveContribution = viewModel::onSaveContribution,
        ),
        modifier = modifier,
    )
}

@Composable
fun GoalsScreen(
    state: GoalsUiState,
    actions: GoalsScreenActions,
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
            text = stringResource(R.string.goals_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        if (state.pendingReminderCount > 0) {
            GoalsReminderBanner(pendingCount = state.pendingReminderCount)
        }
        GoalFormSection(state = state, actions = actions)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        ActiveGoalsSection(state = state, actions = actions)
    }
}

@Composable
private fun GoalsReminderBanner(pendingCount: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = stringResource(R.string.goals_reminder_banner_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = stringResource(R.string.goals_reminder_banner_body, pendingCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActiveGoalsSection(
    state: GoalsUiState,
    actions: GoalsScreenActions,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16)) {
        Text(
            text = stringResource(R.string.goals_active_list),
            style = MaterialTheme.typography.titleLarge,
        )
        when {
            state.isLoading -> Text(
                text = stringResource(R.string.goals_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.goals.isEmpty() -> Text(
                text = stringResource(R.string.goals_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> state.goals.forEach { progress ->
                GoalCardSection(
                    progress = progress,
                    state = state,
                    actions = actions,
                )
            }
        }
    }
}
