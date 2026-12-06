package app.pfm.finance.presentation.options

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R

@Composable
fun OptionsGeminiKeySection(
    modifier: Modifier = Modifier,
    viewModel: GeminiKeyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = remember(viewModel) {
        GeminiKeyActions(
            onKeyInputChange = viewModel::onKeyInputChange,
            onSaveKey = viewModel::onSaveKey,
            onClearKey = viewModel::onClearKey,
        )
    }
    OptionsGeminiKeyContent(
        state = state,
        actions = actions,
        modifier = modifier,
    )
}

@Composable
fun OptionsGeminiKeyContent(
    state: GeminiKeyUiState,
    actions: GeminiKeyActions,
    modifier: Modifier = Modifier,
) {
    OptionsCard(
        title = stringResource(R.string.options_gemini_heading),
        modifier = modifier,
    ) {
        val statusRes = if (state.hasKey) {
            R.string.options_gemini_status_configured
        } else {
            R.string.options_gemini_status_local_only
        }
        Text(
            text = stringResource(statusRes),
            style = MaterialTheme.typography.bodyLarge,
            color = if (state.hasKey) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = stringResource(R.string.options_gemini_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!state.hasKey) {
            GeminiKeyCaptureBlock(
                keyInput = state.keyInput,
                keyError = state.keyError,
                onKeyInputChange = actions.onKeyInputChange,
                onSaveKey = actions.onSaveKey,
            )
        } else {
            if (state.savedFeedback) {
                Text(
                    text = stringResource(R.string.options_gemini_saved),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            OutlinedButton(
                onClick = actions.onClearKey,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.options_gemini_clear))
            }
        }
    }
}

@Composable
private fun GeminiKeyCaptureBlock(
    keyInput: String,
    keyError: Boolean,
    onKeyInputChange: (String) -> Unit,
    onSaveKey: () -> Unit,
) {
    OutlinedTextField(
        value = keyInput,
        onValueChange = onKeyInputChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.options_gemini_key_label)) },
        singleLine = true,
        isError = keyError,
        visualTransformation = PasswordVisualTransformation(),
    )
    if (keyError) {
        Text(
            text = stringResource(R.string.options_gemini_key_error),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    Button(
        onClick = onSaveKey,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.options_gemini_save))
    }
}
