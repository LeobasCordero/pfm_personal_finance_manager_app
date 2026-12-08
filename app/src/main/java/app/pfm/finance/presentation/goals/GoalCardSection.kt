package app.pfm.finance.presentation.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyFormatter
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.GoalPlan
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.LedgerDatePickerField
import app.pfm.finance.presentation.components.LedgerSelectField
import app.pfm.finance.presentation.components.currencyLabelRes
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType
import java.math.BigDecimal

@Composable
internal fun GoalCardSection(
    progress: GoalProgress,
    state: GoalsUiState,
    actions: GoalsScreenActions,
    modifier: Modifier = Modifier,
    onOpenDetail: () -> Unit = {},
) {
    val goal = progress.goal
    val isOpenSavings = goal.kind == GoalKind.SAVINGS && goal.targetAmount.compareTo(BigDecimal.ZERO) == 0
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s16),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            GoalCardHeader(progress = progress)
            GoalProgressSummary(progress = progress, isOpenSavings = isOpenSavings)
            if (!isOpenSavings) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GoalPlanSummary(
                    isCompleted = progress.isCompleted,
                    plan = progress.plan,
                    currency = goal.currency,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            GoalCardActionsRow(
                progress = progress,
                actions = actions,
                onOpenDetail = onOpenDetail,
            )
            if (state.contributingGoalId == goal.id) {
                GoalContributionInlineForm(state = state, actions = actions)
            }
        }
    }
}

@Composable
private fun GoalCardHeader(progress: GoalProgress) {
    val goal = progress.goal
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(text = goal.name, style = MaterialTheme.typography.titleMedium)
        if (goal.kind == GoalKind.SAVINGS) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    text = stringResource(R.string.goals_no_expiration_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = LedgerSpacing.s8, vertical = LedgerSpacing.s4),
                )
            }
        }
        if (goal.purpose.isNotBlank()) {
            Text(
                text = goal.purpose,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val targetDate = goal.targetDate
        if (goal.kind == GoalKind.GOAL && targetDate != null) {
            Text(
                text = stringResource(R.string.goals_target_date_value, targetDate.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            progress.isCompleted -> Text(
                text = stringResource(R.string.goals_status_completed),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            progress.needsContributionThisMonth -> Text(
                text = stringResource(R.string.goals_status_needs_contribution),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun GoalProgressSummary(
    progress: GoalProgress,
    isOpenSavings: Boolean,
) {
    val goal = progress.goal
    val showPreferredEquivalent = goal.currency != progress.preferredCurrency
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        if (isOpenSavings) {
            FormattedAmountText(
                currency = goal.currency,
                amount = progress.savedAmount,
                prefixLabel = stringResource(R.string.goals_saved_label),
                style = LedgerType.amount.copy(
                    fontSize = MaterialTheme.typography.titleMedium.fontSize,
                    lineHeight = MaterialTheme.typography.titleMedium.lineHeight,
                ),
                color = MaterialTheme.colorScheme.primary,
            )
            if (showPreferredEquivalent) {
                FormattedAmountText(
                    currency = progress.preferredCurrency,
                    amount = progress.savedInPreferredCurrency,
                    prefixLabel = stringResource(R.string.goals_preferred_equivalent),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Text(
                text = stringResource(R.string.goals_progress_percent, progress.progressPercent),
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { progress.progressPercent / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            FormattedAmountText(
                currency = goal.currency,
                amount = progress.savedAmount,
                prefixLabel = stringResource(R.string.goals_saved_label),
            )
            if (showPreferredEquivalent) {
                FormattedAmountText(
                    currency = progress.preferredCurrency,
                    amount = progress.savedInPreferredCurrency,
                    prefixLabel = stringResource(R.string.goals_preferred_equivalent),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FormattedAmountText(
                currency = goal.currency,
                amount = goal.targetAmount,
                prefixLabel = stringResource(R.string.goals_target_label),
            )
            FormattedAmountText(
                currency = goal.currency,
                amount = progress.remainingAmount,
                prefixLabel = stringResource(R.string.goals_remaining_label),
            )
        }
    }
}

@Composable
private fun GoalPlanSummary(
    isCompleted: Boolean,
    plan: GoalPlan,
    currency: CurrencyCode,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.goals_plan_heading),
            style = MaterialTheme.typography.titleSmall,
        )
        val suggested = plan.suggestedMonthlyContribution
        val estimatedMonths = plan.estimatedMonthsToGoal
        when {
            isCompleted -> Text(
                text = stringResource(R.string.goals_plan_completed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            suggested != null && estimatedMonths != null -> {
                FormattedAmountText(
                    currency = currency,
                    amount = suggested,
                    prefixLabel = stringResource(R.string.goals_plan_suggested_label),
                )
                Text(
                    text = stringResource(R.string.goals_plan_estimated_months, estimatedMonths),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GoalPlanViabilityLine(plan = plan)
            }
            else -> Text(
                text = stringResource(R.string.goals_plan_configure_income),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GoalPlanViabilityLine(plan: GoalPlan) {
    when (plan.fitsViableSavings) {
        true -> Text(
            text = stringResource(R.string.goals_plan_fits_viable),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        false -> Text(
            text = stringResource(
                R.string.goals_plan_exceeds_viable,
                MoneyFormatter.formatAmount(plan.localViableSavingsMxn),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        null -> Text(
            text = stringResource(R.string.goals_plan_configure_income),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCardActionsRow(
    progress: GoalProgress,
    actions: GoalsScreenActions,
    onOpenDetail: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        OutlinedButton(onClick = onOpenDetail) {
            Text(stringResource(R.string.goals_view_detail))
        }
        OutlinedButton(onClick = { actions.onStartContribution(progress.goal.id) }) {
            Text(stringResource(R.string.goals_add_contribution))
        }
        OutlinedButton(onClick = { actions.onStartEditGoal(progress.goal) }) {
            Text(stringResource(R.string.goals_edit))
        }
        TextButton(onClick = { actions.onDeactivateGoal(progress.goal.id) }) {
            Text(
                text = stringResource(R.string.goals_deactivate),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun GoalContributionInlineForm(
    state: GoalsUiState,
    actions: GoalsScreenActions,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s16),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            Text(
                text = stringResource(R.string.goals_contribution_form_title),
                style = MaterialTheme.typography.titleSmall,
            )
            LedgerDatePickerField(
                dateText = state.contributionDateText,
                label = stringResource(R.string.goals_contribution_date),
                onDateSelected = actions.onContributionDateChange,
            )
            GoalContributionSelectors(state = state, actions = actions)
            AmountField(
                amount = state.contributionAmount,
                currency = state.contributionCurrency,
                issue = null,
                onAmountChange = actions.onContributionAmountChange,
                label = stringResource(R.string.goals_contribution_amount),
            )
            val preferredPreview = state.contributionPreferredPreview
            if (preferredPreview != null) {
                FormattedAmountText(
                    currency = state.preferences.preferredCurrency,
                    amount = preferredPreview,
                    prefixLabel = stringResource(R.string.goals_preferred_equivalent),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            BoundedTextField(
                value = state.contributionNote,
                label = stringResource(R.string.goals_contribution_note),
                maxLength = CaptureLimits.CONCEPT_MAX,
                onValueChange = actions.onContributionNoteChange,
            )
            GoalContributionFormButtons(actions = actions)
        }
    }
}

@Composable
private fun GoalContributionSelectors(
    state: GoalsUiState,
    actions: GoalsScreenActions,
) {
    val accountOptions: List<Long?> = listOf<Long?>(null) + state.activeAccounts.map { it.id }
    val selectedAccountLabel = state.activeAccounts
        .firstOrNull { it.id == state.contributionAccountId }
        ?.let { it.alias.ifBlank { it.name } }
        ?: stringResource(R.string.goals_contribution_account_none)
    LedgerSelectField(
        label = stringResource(R.string.goals_contribution_currency),
        options = CurrencyCode.entries,
        selectedLabel = stringResource(state.contributionCurrency.currencyLabelRes()),
        optionLabel = { stringResource(it.currencyLabelRes()) },
        onSelect = actions.onContributionCurrencyChange,
    )
    LedgerSelectField(
        label = stringResource(R.string.goals_contribution_account),
        options = accountOptions,
        selectedLabel = selectedAccountLabel,
        optionLabel = { accountId ->
            if (accountId == null) {
                stringResource(R.string.goals_contribution_account_none)
            } else {
                state.activeAccounts
                    .firstOrNull { it.id == accountId }
                    ?.let { it.alias.ifBlank { it.name } }
                    .orEmpty()
            }
        },
        onSelect = actions.onContributionAccountChange,
    )
}

@Composable
private fun GoalContributionFormButtons(actions: GoalsScreenActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        Button(
            onClick = actions.onSaveContribution,
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.goals_contribution_save))
        }
        OutlinedButton(
            onClick = actions.onCancelContribution,
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.goals_contribution_cancel))
        }
    }
}
