package app.pfm.finance.presentation.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.LastFourDigitsField
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun AccountIdentityScreen(
    state: AccountIdentityUiState,
    onAliasChange: (String) -> Unit,
    onLastFourChange: (String) -> Unit,
    onCheckFormat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = LedgerSpacing.s16),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.accounts_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        BoundedTextField(
            value = state.alias,
            label = stringResource(R.string.accounts_alias),
            maxLength = CaptureLimits.ALIAS_MAX,
            onValueChange = onAliasChange,
        )
        LastFourDigitsField(
            value = state.lastFour,
            issue = state.lastFourIssue,
            onValueChange = onLastFourChange,
        )
        Button(
            onClick = onCheckFormat,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.entry_check))
        }
        if (state.formatAccepted) {
            Text(
                text = stringResource(R.string.format_valid),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
