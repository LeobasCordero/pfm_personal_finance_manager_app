package app.pfm.finance.presentation.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.Account
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
fun AccountsDestination(
    modifier: Modifier = Modifier,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AccountsScreen(
        state = state,
        actions = AccountsScreenActions(
            onNameChange = viewModel::onNameChange,
            onAliasChange = viewModel::onAliasChange,
            onTypeChange = viewModel::onTypeChange,
            onCurrencyChange = viewModel::onCurrencyChange,
            onInitialAmountChange = viewModel::onInitialAmountChange,
            onLastFourChange = viewModel::onLastFourChange,
            onLiabilityFieldChange = viewModel::onLiabilityFieldChange,
            onSaveAccount = viewModel::onSaveAccount,
            onEditAccount = viewModel::onEditAccount,
            onCancelEdit = { viewModel.onEditAccount(null) },
            onDeactivateAccount = viewModel::onDeactivateAccount,
        ),
        modifier = modifier,
    )
}

@Composable
fun AccountsScreen(
    state: AccountsUiState,
    actions: AccountsScreenActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = LedgerSpacing.s16)
            .padding(bottom = LedgerSpacing.s24),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(R.string.accounts_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        ActiveAccountsSection(
            accounts = state.accounts,
            onEdit = actions.onEditAccount,
            onDeactivate = actions.onDeactivateAccount,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        AccountFormSection(state = state, actions = actions)
    }
}

@Composable
private fun ActiveAccountsSection(
    accounts: List<Account>,
    onEdit: (Account) -> Unit,
    onDeactivate: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16)) {
        Text(
            text = stringResource(R.string.accounts_active_list),
            style = MaterialTheme.typography.titleLarge,
        )
        if (accounts.isEmpty()) {
            Text(
                text = stringResource(R.string.accounts_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            accounts.forEach { account ->
                AccountRow(
                    account = account,
                    onEdit = { onEdit(account) },
                    onDeactivate = { onDeactivate(account.id) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun AccountRow(
    account: Account,
    onEdit: () -> Unit,
    onDeactivate: () -> Unit,
) {
    val typeLabel = stringResource(account.type.labelRes())
    val currencyLabel = stringResource(account.currency.labelRes())
    val amountLabel = stringResource(
        if (account.type.isLiability) R.string.accounts_current_debt else R.string.accounts_current_balance,
    )
    val amountValue = if (account.type.isLiability) account.currentDebt else account.currentBalance
    val subtitle = buildString {
        append(account.alias)
        append(" · ")
        append(typeLabel)
        append(" · ")
        append(currencyLabel)
        if (account.lastFourDigits.isNotEmpty()) {
            append(" · •••• ")
            append(account.lastFourDigits)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        Text(text = account.name, style = MaterialTheme.typography.titleMedium)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$amountLabel: $currencyLabel ${amountValue.toPlainString()}",
            style = LedgerType.amount.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            OutlinedButton(onClick = onEdit) {
                Text(stringResource(R.string.accounts_edit))
            }
            TextButton(onClick = onDeactivate) {
                Text(
                    text = stringResource(R.string.accounts_deactivate),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
