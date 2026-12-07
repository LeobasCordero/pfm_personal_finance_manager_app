package app.pfm.finance.presentation.options

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.domain.model.DomainError
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
fun OptionsReminderBackupSection(
    state: OptionsUiState,
    actions: OptionsActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        LocalRemindersCard(state = state, actions = actions)
        BackupScheduleCard(state = state, actions = actions)
        OptionsDriveBackupSection()
        LockOnResumeCard(
            enabled = state.lockOnResumeEnabled,
            onToggle = actions.onToggleLockOnResume,
        )
        LocalDatabaseResetCard(onReset = actions.onResetLocalDatabase)
    }
}

@Composable
private fun LocalRemindersCard(
    state: OptionsUiState,
    actions: OptionsActions,
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Permission result is handled by the system; local reminder state remains user-controlled.
    }

    OptionsCard(title = stringResource(R.string.options_reminders_heading)) {
        ToggleOptionRow(
            title = stringResource(R.string.options_reminders_toggle),
            description = stringResource(R.string.options_reminders_description),
            checked = state.remindersEnabled,
            onCheckedChange = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                actions.onToggleReminders(enabled)
            },
        )
        NonNegativeIntegerField(
            value = state.leadDays,
            label = stringResource(R.string.options_lead_days),
            onValueChange = { proposed ->
                val sanitized = CaptureValidator.sanitizeBoundedInteger(
                    proposed = proposed,
                    min = CaptureLimits.REMINDER_LEAD_DAYS_MIN,
                    max = CaptureLimits.REMINDER_LEAD_DAYS_MAX,
                    maxDigits = CaptureLimits.DAY_MAX_DIGITS,
                )
                if (sanitized != null) {
                    actions.onLeadDaysChange(sanitized)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        TimeInputsRow(
            hour = state.reminderHour,
            minute = state.reminderMinute,
            onHourChange = actions.onReminderHourChange,
            onMinuteChange = actions.onReminderMinuteChange,
        )
        Button(
            onClick = actions.onSaveReminderSettings,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.options_reminders_save))
        }
        SectionFeedback(
            error = state.reminderError,
            saved = state.reminderSaved,
            savedMessage = stringResource(R.string.options_reminders_saved),
        )
    }
}

@Composable
private fun BackupScheduleCard(
    state: OptionsUiState,
    actions: OptionsActions,
) {
    OptionsCard(title = stringResource(R.string.options_backup_heading)) {
        ToggleOptionRow(
            title = stringResource(R.string.options_backup_toggle),
            description = stringResource(R.string.options_backup_note),
            checked = state.backupScheduleEnabled,
            onCheckedChange = actions.onToggleBackupSchedule,
        )
        TimeInputsRow(
            hour = state.backupHour,
            minute = state.backupMinute,
            onHourChange = actions.onBackupHourChange,
            onMinuteChange = actions.onBackupMinuteChange,
        )
        Button(
            onClick = actions.onSaveBackupSchedule,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.options_backup_save))
        }
        SectionFeedback(
            error = state.backupError,
            saved = state.backupSaved,
            savedMessage = stringResource(R.string.options_backup_saved),
        )
    }
}

@Composable
private fun LockOnResumeCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    OptionsCard(title = stringResource(R.string.options_security_heading)) {
        ToggleOptionRow(
            title = stringResource(R.string.options_lock_toggle),
            description = stringResource(R.string.options_lock_description),
            checked = enabled,
            onCheckedChange = onToggle,
        )
    }
}

@Composable
private fun TimeInputsRow(
    hour: String,
    minute: String,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
    ) {
        NonNegativeIntegerField(
            value = hour,
            label = stringResource(R.string.options_reminders_hour),
            onValueChange = { proposed ->
                val sanitized = sanitizeHourInput(proposed)
                if (sanitized != null) {
                    onHourChange(sanitized)
                }
            },
            modifier = Modifier.weight(1f),
        )
        NonNegativeIntegerField(
            value = minute,
            label = stringResource(R.string.options_reminders_minute),
            onValueChange = { proposed ->
                val sanitized = sanitizeMinuteInput(proposed)
                if (sanitized != null) {
                    onMinuteChange(sanitized)
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NonNegativeIntegerField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
}

@Composable
private fun ToggleOptionRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SectionFeedback(
    error: DomainError?,
    saved: Boolean,
    savedMessage: String,
) {
    if (error != null) {
        Text(
            text = domainErrorText(error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    } else if (saved) {
        Text(
            text = savedMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun LocalDatabaseResetCard(
    onReset: () -> Unit,
) {
    var showConfirmDialog by remember { mutableStateOf(false) }

    OptionsCard(title = stringResource(R.string.options_reset_db_heading)) {
        Text(
            text = stringResource(R.string.options_reset_db_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = { showConfirmDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.options_reset_db_button))
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(stringResource(R.string.options_reset_db_confirm_title)) },
            text = { Text(stringResource(R.string.options_reset_db_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        onReset()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.options_reset_db_confirm_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
internal fun OptionsCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s16),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            content()
        }
    }
}
