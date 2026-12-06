package app.pfm.finance.presentation.options

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.BackupErrorReason

@Composable
fun OptionsDriveBackupSection(
    modifier: Modifier = Modifier,
    viewModel: DriveBackupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        DriveBackupActions(
            onTokenInputChange = viewModel::onTokenInputChange,
            onSaveDriveToken = viewModel::onSaveDriveToken,
            onDisconnectDrive = viewModel::onDisconnectDrive,
            onRunBackupNow = viewModel::onRunBackupNow,
            onRequestRestore = viewModel::onRequestRestore,
            onDismissRestoreConfirmation = viewModel::onDismissRestoreConfirmation,
            onConfirmRestore = viewModel::onConfirmRestore,
        )
    }
    OptionsDriveBackupContent(
        state = state,
        actions = actions,
        modifier = modifier,
    )
}

@Composable
fun OptionsDriveBackupContent(
    state: DriveBackupUiState,
    actions: DriveBackupActions,
    modifier: Modifier = Modifier,
) {
    OptionsCard(
        title = stringResource(R.string.options_drive_heading),
        modifier = modifier,
    ) {
        val statusRes = if (state.hasDriveSession) {
            R.string.options_drive_status_connected
        } else {
            R.string.options_drive_status_disconnected
        }
        Text(
            text = stringResource(statusRes),
            style = MaterialTheme.typography.bodyLarge,
            color = if (state.hasDriveSession) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = stringResource(R.string.options_drive_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!state.hasDriveSession) {
            DriveTokenCaptureBlock(
                tokenInput = state.tokenInput,
                tokenError = state.tokenError,
                onTokenInputChange = actions.onTokenInputChange,
                onSaveDriveToken = actions.onSaveDriveToken,
            )
        } else {
            DriveSessionActionsBlock(
                isRunningBackup = state.isRunningBackup,
                isRestoring = state.isRestoring,
                onRunBackupNow = actions.onRunBackupNow,
                onRequestRestore = actions.onRequestRestore,
                onDisconnectDrive = actions.onDisconnectDrive,
            )
        }
        DriveBackupFeedbackBlock(state = state)
    }

    if (state.showRestoreConfirmation) {
        RestoreConfirmationDialog(
            onConfirm = actions.onConfirmRestore,
            onDismiss = actions.onDismissRestoreConfirmation,
        )
    }
}

@Composable
private fun DriveTokenCaptureBlock(
    tokenInput: String,
    tokenError: Boolean,
    onTokenInputChange: (String) -> Unit,
    onSaveDriveToken: () -> Unit,
) {
    OutlinedTextField(
        value = tokenInput,
        onValueChange = onTokenInputChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.options_drive_token_label)) },
        singleLine = true,
        isError = tokenError,
        visualTransformation = PasswordVisualTransformation(),
    )
    if (tokenError) {
        Text(
            text = stringResource(R.string.options_drive_token_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Button(
        onClick = onSaveDriveToken,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.options_drive_save_session))
    }
}

@Composable
private fun DriveSessionActionsBlock(
    isRunningBackup: Boolean,
    isRestoring: Boolean,
    onRunBackupNow: () -> Unit,
    onRequestRestore: () -> Unit,
    onDisconnectDrive: () -> Unit,
) {
    val isBusy = isRunningBackup || isRestoring
    Button(
        onClick = onRunBackupNow,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val labelRes = if (isRunningBackup) {
            R.string.options_drive_backup_running
        } else {
            R.string.options_drive_backup_now
        }
        Text(stringResource(labelRes))
    }
    OutlinedButton(
        onClick = onRequestRestore,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val labelRes = if (isRestoring) {
            R.string.options_drive_restore_running
        } else {
            R.string.options_drive_restore_latest
        }
        Text(stringResource(labelRes))
    }
    TextButton(
        onClick = onDisconnectDrive,
        enabled = !isBusy,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.options_drive_disconnect))
    }
}

@Composable
private fun DriveBackupFeedbackBlock(state: DriveBackupUiState) {
    val error = state.errorReason
    val restored = state.lastRestoredSummary
    val backupFileName = state.lastBackupFileName
    when {
        error != null -> Text(
            text = stringResource(error.toMessageRes()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        restored != null -> Text(
            text = stringResource(
                R.string.options_drive_restore_success,
                restored.fileName,
                restored.accountsRestored,
                restored.transactionsRestored,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        backupFileName != null -> Text(
            text = stringResource(R.string.options_drive_backup_success, backupFileName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun RestoreConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.options_drive_restore_confirm_title)) },
        text = { Text(stringResource(R.string.options_drive_restore_confirm_body)) },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text(stringResource(R.string.options_drive_restore_confirm_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.options_drive_restore_cancel))
            }
        },
    )
}

private fun BackupErrorReason.toMessageRes(): Int = when (this) {
    BackupErrorReason.MISSING_SESSION -> R.string.options_drive_error_missing_session
    BackupErrorReason.UNAUTHORIZED -> R.string.options_drive_error_unauthorized
    BackupErrorReason.NETWORK -> R.string.options_drive_error_network
    BackupErrorReason.SERVICE_UNAVAILABLE -> R.string.options_drive_error_service_unavailable
    BackupErrorReason.INVALID_BACKUP -> R.string.options_drive_error_invalid_backup
    BackupErrorReason.NOT_FOUND -> R.string.options_drive_error_not_found
}
