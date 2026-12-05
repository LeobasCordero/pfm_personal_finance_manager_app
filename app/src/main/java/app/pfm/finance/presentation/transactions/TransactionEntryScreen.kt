package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun TransactionEntryScreen(
    state: TransactionEntryUiState,
    onAmountChange: (String) -> Unit,
    onConceptChange: (String) -> Unit,
    onCurrencyChange: (CurrencyCode) -> Unit,
    onCheckFormat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = LedgerSpacing.s16),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.entry_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        Text(
            text = stringResource(R.string.entry_currency),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            CurrencyCode.entries.forEach { currency ->
                CurrencyChoice(
                    currency = currency,
                    selected = currency == state.currency,
                    onSelect = { onCurrencyChange(currency) },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        AmountField(
            amount = state.amount,
            currency = state.currency,
            issue = state.amountIssue,
            onAmountChange = onAmountChange,
        )
        BoundedTextField(
            value = state.concept,
            label = stringResource(R.string.entry_concept),
            maxLength = CaptureLimits.CONCEPT_MAX,
            onValueChange = onConceptChange,
        )
        Button(
            onClick = onCheckFormat,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = LedgerSpacing.s8),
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

@Composable
private fun CurrencyChoice(
    currency: CurrencyCode,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val label = stringResource(currencyLabel(currency))
    Column(
        modifier = Modifier
            .heightIn(min = LedgerSpacing.s48)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = LedgerSpacing.s8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            style = MaterialTheme.typography.bodyLarge,
        )
        if (selected) {
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                thickness = LedgerSpacing.s4,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

private fun currencyLabel(currency: CurrencyCode): Int = when (currency) {
    CurrencyCode.MXN -> R.string.currency_mxn
    CurrencyCode.USD -> R.string.currency_usd
    CurrencyCode.JPY -> R.string.currency_jpy
    CurrencyCode.CAD -> R.string.currency_cad
}
