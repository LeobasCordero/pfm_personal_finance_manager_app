package app.pfm.finance.presentation.goals

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.presentation.components.ErrorAlertDialog
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.components.domainErrorText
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
            onKindChange = viewModel::onKindChange,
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
            onContributionCurrencyChange = viewModel::onContributionCurrencyChange,
            onContributionAccountChange = viewModel::onContributionAccountChange,
            onContributionDateChange = viewModel::onContributionDateChange,
            onContributionNoteChange = viewModel::onContributionNoteChange,
            onSaveContribution = viewModel::onSaveContribution,
            onSaveGoalReminder = viewModel::onSaveGoalReminder,
            onConsumeFeedback = viewModel::onConsumeFeedback,
            onDismissError = viewModel::onDismissError,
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var detailGoalId by remember { mutableStateOf<Long?>(null) }

    GoalsFeedbackEffects(feedback = state.feedback, actions = actions)

    Column(modifier = modifier.fillMaxSize()) {
        GoalsTabBar(
            selectedTab = selectedTab,
            isEditing = state.isEditing,
            onSelectTab = { selectedTab = it },
        )
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            Text(
                text = stringResource(R.string.goals_heading),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = LedgerSpacing.s16),
            )
            if (state.pendingReminderCount > 0) {
                GoalsReminderBanner(pendingCount = state.pendingReminderCount)
            }
            GoalsTabContent(
                selectedTab = selectedTab,
                state = state,
                actions = actions.copy(
                    onStartEditGoal = { goal ->
                        actions.onStartEditGoal(goal)
                        selectedTab = 0
                    },
                ),
                onOpenDetail = { progress -> detailGoalId = progress.goal.id },
            )
        }
    }

    val selectedProgress = detailGoalId?.let { id -> state.goals.firstOrNull { it.goal.id == id } }
    if (selectedProgress != null) {
        GoalDetailDialog(
            progress = selectedProgress,
            onDismiss = { detailGoalId = null },
            onSaveReminder = actions.onSaveGoalReminder,
        )
    }
}

@Composable
private fun GoalsTabBar(
    selectedTab: Int,
    isEditing: Boolean,
    onSelectTab: (Int) -> Unit,
) {
    PrimaryScrollableTabRow(selectedTabIndex = selectedTab) {
        Tab(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            text = {
                Text(stringResource(if (isEditing) R.string.goals_form_edit else R.string.goals_tab_new))
            },
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            text = { Text(stringResource(R.string.goals_tab_list)) },
        )
        Tab(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            text = { Text(stringResource(R.string.goals_tab_savings)) },
        )
        Tab(
            selected = selectedTab == 3,
            onClick = { onSelectTab(3) },
            text = { Text(stringResource(R.string.goals_tab_history)) },
        )
    }
}

@Composable
private fun GoalsTabContent(
    selectedTab: Int,
    state: GoalsUiState,
    actions: GoalsScreenActions,
    onOpenDetail: (GoalProgress) -> Unit,
) {
    when (selectedTab) {
        0 -> GoalFormSection(state = state, actions = actions)
        1 -> GoalsListSection(
            headingRes = R.string.goals_active_list,
            emptyRes = R.string.goals_empty,
            items = state.goalItems,
            state = state,
            actions = actions,
            onOpenDetail = onOpenDetail,
        )
        2 -> GoalsListSection(
            headingRes = R.string.goals_savings_list,
            emptyRes = R.string.goals_savings_empty,
            items = state.savingsItems,
            state = state,
            actions = actions,
            onOpenDetail = onOpenDetail,
        )
        else -> GoalHistorySection(
            goals = state.goals,
            accounts = state.allAccounts,
            preferences = state.preferences,
        )
    }
}

@Composable
private fun GoalsFeedbackEffects(
    feedback: GoalsFeedback?,
    actions: GoalsScreenActions,
) {
    val successMessage = when (feedback) {
        GoalsFeedback.GoalSaved -> stringResource(R.string.goals_saved)
        GoalsFeedback.GoalDeactivated -> stringResource(R.string.goals_deactivated)
        GoalsFeedback.ContributionRecorded -> stringResource(R.string.goals_contribution_recorded)
        GoalsFeedback.ReminderSaved -> stringResource(R.string.goals_reminder_saved)
        else -> null
    }
    val errorMessage = when (feedback) {
        GoalsFeedback.InvalidDate -> stringResource(R.string.error_invalid_date)
        is GoalsFeedback.Error -> domainErrorText(feedback.error)
        else -> null
    }
    SuccessToastEffect(message = successMessage, onConsumed = actions.onConsumeFeedback)
    ErrorAlertDialog(message = errorMessage, onDismiss = actions.onDismissError)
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

@Suppress("LongParameterList")
@Composable
private fun GoalsListSection(
    @StringRes headingRes: Int,
    @StringRes emptyRes: Int,
    items: List<GoalProgress>,
    state: GoalsUiState,
    actions: GoalsScreenActions,
    onOpenDetail: (GoalProgress) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16)) {
        Text(
            text = stringResource(headingRes),
            style = MaterialTheme.typography.titleLarge,
        )
        when {
            state.isLoading -> Text(
                text = stringResource(R.string.goals_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            items.isEmpty() -> Text(
                text = stringResource(emptyRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> items.forEach { progress ->
                GoalCardSection(
                    progress = progress,
                    state = state,
                    actions = actions,
                    onOpenDetail = { onOpenDetail(progress) },
                )
            }
        }
    }
}
