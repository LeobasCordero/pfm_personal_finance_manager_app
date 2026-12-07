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
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalPlan
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.LedgerDatePickerField
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
internal fun GoalCardSection(
    progress: GoalProgress,
    state: GoalsUiState,
    actions: GoalsScreenActions,
    modifier: Modifier = Modifier,
    onOpenDetail: () -> Unit = {},
) {
    val goal = progress.goal
    val currencyLabel = stringResource(goal.currency.goalLabelRes())
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            GoalCardHeader(progress = progress)
            GoalProgressSummary(progress = progress, currencyLabel = currencyLabel)
            GoalPlanSummary(
                isCompleted = progress.isCompleted,
                plan = progress.plan,
                currencyLabel = currencyLabel,
            )
            GoalCardActionsRow(
                progress = progress,
                actions = actions,
                onOpenDetail = onOpenDetail,
            )
            if (state.contributingGoalId == goal.id) {
                GoalContributionInlineForm(
                    state = state,
                    currency = goal.currency,
                    actions = actions,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            GoalContributionsHistory(
                contributions = progress.contributions,
                currencyLabel = currencyLabel,
            )
        }
    }
}

@Composable
private fun GoalCardHeader(progress: GoalProgress) {
    val goal = progress.goal
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
        Text(text = goal.name, style = MaterialTheme.typography.titleMedium)
        if (goal.purpose.isNotBlank()) {
            Text(
                text = goal.purpose,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val targetDate = goal.targetDate
        if (targetDate != null) {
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
    currencyLabel: String,
) {
    val amountStyle = LedgerType.amount.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = MaterialTheme.typography.bodyMedium.fontSize,
        lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
    )
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
        Text(
            text = stringResource(R.string.goals_progress_percent, progress.progressPercent),
            style = MaterialTheme.typography.bodyMedium,
        )
        LinearProgressIndicator(
            progress = { progress.progressPercent / 100f },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(
                R.string.goals_saved_amount,
                currencyLabel,
                progress.savedAmount.toPlainString(),
            ),
            style = amountStyle,
        )
        Text(
            text = stringResource(
                R.string.goals_target_amount_value,
                currencyLabel,
                progress.goal.targetAmount.toPlainString(),
            ),
            style = amountStyle,
        )
        Text(
            text = stringResource(
                R.string.goals_remaining_amount,
                currencyLabel,
                progress.remainingAmount.toPlainString(),
            ),
            style = amountStyle,
        )
    }
}

@Composable
private fun GoalPlanSummary(
    isCompleted: Boolean,
    plan: GoalPlan,
    currencyLabel: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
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
                Text(
                    text = stringResource(
                        R.string.goals_plan_suggested_monthly,
                        currencyLabel,
                        suggested.toPlainString(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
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
                plan.localViableSavingsMxn.toPlainString(),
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
    FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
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
    currency: CurrencyCode,
    actions: GoalsScreenActions,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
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
            GoalAmountInput(
                value = state.contributionAmount,
                label = stringResource(R.string.goals_contribution_amount),
                currency = currency,
                onValueChange = actions.onContributionAmountChange,
            )
            BoundedTextField(
                value = state.contributionNote,
                label = stringResource(R.string.goals_contribution_note),
                maxLength = CaptureLimits.CONCEPT_MAX,
                onValueChange = actions.onContributionNoteChange,
            )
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
    }
}

@Composable
private fun GoalContributionsHistory(
    contributions: List<GoalContribution>,
    currencyLabel: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.goals_contributions_heading),
            style = MaterialTheme.typography.titleSmall,
        )
        if (contributions.isEmpty()) {
            Text(
                text = stringResource(R.string.goals_contributions_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            contributions.forEach { contribution ->
                Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = contribution.date.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "$currencyLabel ${contribution.amount.toPlainString()}",
                            style = LedgerType.amount.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight,
                            ),
                        )
                    }
                    if (contribution.note.isNotBlank()) {
                        Text(
                            text = contribution.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
