package app.pfm.finance.presentation.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.LedgerDatePickerField
import app.pfm.finance.presentation.components.LedgerSelectField
import app.pfm.finance.presentation.components.currencyLabelRes
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
internal fun GoalFormSection(
    state: GoalsUiState,
    actions: GoalsScreenActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(
                if (state.isEditing) R.string.goals_form_edit else R.string.goals_form_new,
            ),
            style = MaterialTheme.typography.titleLarge,
        )
        LedgerSelectField(
            label = stringResource(R.string.goals_kind_label),
            options = GoalKind.entries,
            selectedLabel = stringResource(state.kind.kindLabelRes()),
            optionLabel = { stringResource(it.kindLabelRes()) },
            onSelect = actions.onKindChange,
        )
        BoundedTextField(
            value = state.name,
            label = stringResource(R.string.goals_name),
            maxLength = CaptureLimits.NAME_MAX,
            onValueChange = actions.onNameChange,
        )
        BoundedTextField(
            value = state.purpose,
            label = stringResource(R.string.goals_purpose),
            maxLength = CaptureLimits.GOAL_PURPOSE_MAX,
            onValueChange = actions.onPurposeChange,
        )
        GoalCurrencySelector(selected = state.currency, onSelect = actions.onCurrencyChange)
        AmountField(
            amount = state.targetAmount,
            currency = state.currency,
            issue = null,
            onAmountChange = actions.onTargetAmountChange,
            label = stringResource(
                if (state.kind == GoalKind.SAVINGS) {
                    R.string.goals_target_amount_optional
                } else {
                    R.string.goals_target_amount
                },
            ),
        )
        if (state.kind == GoalKind.GOAL) {
            LedgerDatePickerField(
                dateText = state.targetDateText,
                label = stringResource(R.string.goals_target_date),
                onDateSelected = actions.onTargetDateChange,
            )
        }
        GoalFormButtons(state = state, actions = actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalCurrencySelector(
    selected: CurrencyCode,
    onSelect: (CurrencyCode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.goals_currency),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            CurrencyCode.entries.forEach { currency ->
                FilterChip(
                    selected = currency == selected,
                    onClick = { onSelect(currency) },
                    label = { Text(stringResource(currency.currencyLabelRes())) },
                )
            }
        }
    }
}

@Composable
private fun GoalFormButtons(
    state: GoalsUiState,
    actions: GoalsScreenActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        Button(
            onClick = actions.onSaveGoal,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                stringResource(
                    if (state.isEditing) R.string.goals_update else R.string.goals_save,
                ),
            )
        }
        if (state.isEditing) {
            OutlinedButton(
                onClick = actions.onCancelEdit,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.goals_cancel_edit))
            }
        }
    }
}

internal fun CurrencyCode.goalLabelRes(): Int = currencyLabelRes()

private fun GoalKind.kindLabelRes(): Int = when (this) {
    GoalKind.GOAL -> R.string.goals_kind_goal
    GoalKind.SAVINGS -> R.string.goals_kind_savings
}
