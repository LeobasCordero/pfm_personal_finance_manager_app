package app.pfm.finance.presentation.options

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun OptionsMcpSection(
    modifier: Modifier = Modifier,
    viewModel: LocalMcpViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.isAvailable) {
        return
    }
    val actions = remember(viewModel) {
        LocalMcpActions(
            onToggleServer = viewModel::onToggleServer,
            onRegenerateToken = viewModel::onRegenerateToken,
            onSnippetCopied = viewModel::onSnippetCopied,
        )
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        OptionsMcpContent(
            state = state,
            actions = actions,
        )
    }
}

@Composable
fun OptionsMcpContent(
    state: LocalMcpUiState,
    actions: LocalMcpActions,
    modifier: Modifier = Modifier,
) {
    OptionsCard(
        title = stringResource(R.string.options_mcp_heading),
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.options_mcp_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        McpToggleRow(
            checked = state.isRunning,
            onCheckedChange = actions.onToggleServer,
        )
        if (state.startFailed) {
            Text(
                text = stringResource(R.string.options_mcp_start_error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (state.isRunning) {
            McpRunningDetails(
                state = state,
                onRegenerateToken = actions.onRegenerateToken,
                onSnippetCopied = actions.onSnippetCopied,
            )
        }
    }
}

@Composable
private fun McpToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.options_mcp_toggle),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun McpRunningDetails(
    state: LocalMcpUiState,
    onRegenerateToken: () -> Unit,
    onSnippetCopied: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
        Text(
            text = stringResource(R.string.options_mcp_endpoint_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = state.endpointUrl,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        )
    }
    val token = state.deviceToken
    if (token != null) {
        Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
            Text(
                text = stringResource(R.string.options_mcp_token_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = token,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
        }
        OutlinedButton(
            onClick = onRegenerateToken,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.options_mcp_regenerate_token))
        }
    }
    val snippet = state.clientSnippet
    if (snippet != null) {
        McpSnippetBlock(
            snippet = snippet,
            copiedFeedback = state.copiedFeedback,
            onSnippetCopied = onSnippetCopied,
        )
    }
}

@Composable
private fun McpSnippetBlock(
    snippet: String,
    copiedFeedback: Boolean,
    onSnippetCopied: () -> Unit,
) {
    val context = LocalContext.current
    val clipLabel = stringResource(R.string.options_mcp_clip_label)
    Text(
        text = stringResource(R.string.options_mcp_snippet_label),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            text = snippet,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.padding(LedgerSpacing.s12),
        )
    }
    Button(
        onClick = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(clipLabel, snippet))
            onSnippetCopied()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.options_mcp_copy_config))
    }
    if (copiedFeedback) {
        Text(
            text = stringResource(R.string.options_mcp_copied_feedback),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
