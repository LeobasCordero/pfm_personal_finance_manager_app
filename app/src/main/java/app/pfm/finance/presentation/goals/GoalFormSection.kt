package app.pfm.finance.presentation.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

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
        GoalAmountInput(
            value = state.targetAmount,
            label = stringResource(R.string.goals_target_amount),
            currency = state.currency,
            onValueChange = actions.onTargetAmountChange,
        )
        OutlinedTextField(
            value = state.targetDateText,
            onValueChange = actions.onTargetDateChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.goals_target_date)) },
            singleLine = true,
        )
        GoalFormButtons(state = state, actions = actions)
        GoalFormFeedback(feedback = state.feedback)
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
                    label = { Text(stringResource(currency.goalLabelRes())) },
                )
            }
        }
    }
}

@Composable
internal fun GoalAmountInput(
    value: String,
    label: String,
    currency: CurrencyCode,
    onValueChange: (String) -> Unit,
) {
    val currencyLabel = stringResource(currency.goalLabelRes())
    OutlinedTextField(
        value = value,
        onValueChange = { proposed ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, currency)
            if (sanitized != null) {
                onValueChange(sanitized)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        prefix = { Text(currencyLabel) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (currency.minorUnitScale == 0) {
                KeyboardType.Number
            } else {
                KeyboardType.Decimal
            },
        ),
        textStyle = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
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

@Composable
private fun GoalFormFeedback(feedback: GoalsFeedback?) {
    when (feedback) {
        null -> Unit
        GoalsFeedback.GoalSaved -> FeedbackLine(
            text = stringResource(R.string.goals_saved),
            isError = false,
        )
        GoalsFeedback.GoalDeactivated -> FeedbackLine(
            text = stringResource(R.string.goals_deactivated),
            isError = false,
        )
        GoalsFeedback.ContributionRecorded -> FeedbackLine(
            text = stringResource(R.string.goals_contribution_recorded),
            isError = false,
        )
        GoalsFeedback.InvalidDate -> FeedbackLine(
            text = stringResource(R.string.error_invalid_date),
            isError = true,
        )
        is GoalsFeedback.Error -> FeedbackLine(
            text = domainErrorText(feedback.error),
            isError = true,
        )
    }
}

@Composable
private fun FeedbackLine(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}

internal fun CurrencyCode.goalLabelRes(): Int = when (this) {
    CurrencyCode.MXN -> R.string.currency_mxn
    CurrencyCode.USD -> R.string.currency_usd
    CurrencyCode.JPY -> R.string.currency_jpy
    CurrencyCode.CAD -> R.string.currency_cad
}
