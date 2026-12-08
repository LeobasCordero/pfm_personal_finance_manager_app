package app.pfm.finance.presentation.goals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.MoneyFormatter
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.theme.LedgerSpacing
import java.math.BigDecimal

@Composable
internal fun GoalDetailDialog(
    progress: GoalProgress,
    onDismiss: () -> Unit,
    onSaveReminder: (SavingsGoal, Boolean, String, String, String) -> Unit,
) {
    val goal = progress.goal
    var reminderEnabled by remember(goal.id) { mutableStateOf(goal.reminderEnabled) }
    var reminderDay by remember(goal.id) { mutableStateOf(goal.reminderDayOfMonth?.toString() ?: "1") }
    var reminderHour by remember(goal.id) { mutableStateOf(goal.reminderHour?.toString() ?: "9") }
    var reminderMinute by remember(goal.id) {
        mutableStateOf((goal.reminderMinute ?: 0).toString().padStart(2, '0'))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(goal.name) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
            ) {
                GoalDetailAmountsSection(progress = progress)
                GoalFundingAdviceCard(progress = progress)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                GoalReminderConfigSection(
                    enabled = reminderEnabled,
                    day = reminderDay,
                    hour = reminderHour,
                    minute = reminderMinute,
                    onToggle = { reminderEnabled = it },
                    onDayChange = { reminderDay = it },
                    onHourChange = { reminderHour = it },
                    onMinuteChange = { reminderMinute = it },
                    onSave = {
                        onSaveReminder(goal, reminderEnabled, reminderDay, reminderHour, reminderMinute)
                        onDismiss()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun GoalDetailAmountsSection(progress: GoalProgress) {
    val goal = progress.goal
    val isOpenSavings = goal.kind == GoalKind.SAVINGS && goal.targetAmount.compareTo(BigDecimal.ZERO) == 0
    if (goal.purpose.isNotBlank()) {
        Text(
            text = goal.purpose,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    FormattedAmountText(
        currency = goal.currency,
        amount = progress.savedAmount,
        prefixLabel = stringResource(R.string.goals_detail_saved),
    )
    if (goal.currency != progress.preferredCurrency) {
        FormattedAmountText(
            currency = progress.preferredCurrency,
            amount = progress.savedInPreferredCurrency,
            prefixLabel = stringResource(R.string.goals_preferred_equivalent),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (!isOpenSavings) {
        FormattedAmountText(
            currency = goal.currency,
            amount = progress.remainingAmount,
            prefixLabel = stringResource(R.string.goals_detail_remaining),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun GoalReminderConfigSection(
    enabled: Boolean,
    day: String,
    hour: String,
    minute: String,
    onToggle: (Boolean) -> Unit,
    onDayChange: (String) -> Unit,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    Text(
        text = stringResource(R.string.goals_reminder_section_title),
        style = MaterialTheme.typography.titleSmall,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.goals_reminder_enable),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
    if (enabled) {
        GoalReminderTimeFields(
            day = day,
            hour = hour,
            minute = minute,
            onDayChange = onDayChange,
            onHourChange = onHourChange,
            onMinuteChange = onMinuteChange,
        )
    }
    Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.goals_reminder_save))
    }
}

@Suppress("LongParameterList")
@Composable
private fun GoalReminderTimeFields(
    day: String,
    hour: String,
    minute: String,
    onDayChange: (String) -> Unit,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = day,
        onValueChange = { proposed ->
            CaptureValidator.sanitizeBoundedInteger(
                proposed, CaptureLimits.DAY_OF_MONTH_MIN, CaptureLimits.DAY_OF_MONTH_MAX, CaptureLimits.DAY_MAX_DIGITS,
            )?.let(onDayChange)
        },
        label = { Text(stringResource(R.string.goals_reminder_day)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        OutlinedTextField(
            value = hour,
            onValueChange = { proposed ->
                CaptureValidator.sanitizeBoundedInteger(
                    proposed, CaptureLimits.HOUR_MIN, CaptureLimits.HOUR_MAX, CaptureLimits.HOUR_MAX_DIGITS, true,
                )?.let(onHourChange)
            },
            label = { Text(stringResource(R.string.options_reminders_hour)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = minute,
            onValueChange = { proposed ->
                CaptureValidator.sanitizeBoundedInteger(
                    proposed, CaptureLimits.MINUTE_MIN, CaptureLimits.MINUTE_MAX, CaptureLimits.MINUTE_MAX_DIGITS, true,
                )?.let(onMinuteChange)
            },
            label = { Text(stringResource(R.string.options_reminders_minute)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun GoalFundingAdviceCard(progress: GoalProgress) {
    val plan = progress.plan
    val topCategories = plan.topExpenseCategories.take(2)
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
                text = stringResource(R.string.goals_advice_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            val adviceBody = when {
                progress.isCompleted -> stringResource(R.string.goals_plan_completed)
                topCategories.isNotEmpty() -> {
                    val catSummary = topCategories.joinToString(", ") {
                        "${it.categoryName} (MXN ${MoneyFormatter.formatAmount(it.amountMxn)})"
                    }
                    stringResource(
                        R.string.goals_advice_from_categories,
                        MoneyFormatter.formatAmount(plan.localViableSavingsMxn),
                        catSummary,
                    )
                }
                else -> stringResource(
                    R.string.goals_advice_general,
                    MoneyFormatter.formatAmount(plan.localViableSavingsMxn),
                )
            }
            Text(
                text = adviceBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
