package app.pfm.finance.presentation.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.Account
import app.pfm.finance.presentation.components.ErrorAlertDialog
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.components.currencyLabelRes
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerSpacing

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
            onConsumeFeedback = viewModel::onConsumeFeedback,
            onDismissError = viewModel::onDismissError,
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val successMessage = when (state.feedback) {
        AccountsFeedback.SAVED -> stringResource(R.string.accounts_saved)
        AccountsFeedback.DEACTIVATED -> stringResource(R.string.accounts_deactivated)
        null -> null
    }
    SuccessToastEffect(message = successMessage, onConsumed = actions.onConsumeFeedback)
    ErrorAlertDialog(
        message = state.error?.let { domainErrorText(it) },
        onDismiss = actions.onDismissError,
    )

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = {
                    Text(
                        stringResource(
                            if (state.isEditing) R.string.accounts_form_edit else R.string.accounts_tab_form,
                        ),
                    )
                },
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.accounts_tab_list)) },
            )
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            Text(
                text = stringResource(R.string.accounts_heading),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = LedgerSpacing.s16),
            )
            if (selectedTab == 0) {
                AccountFormSection(state = state, actions = actions)
            } else {
                ActiveAccountsSection(
                    accounts = state.accounts,
                    onEdit = { account ->
                        actions.onEditAccount(account)
                        selectedTab = 0
                    },
                    onDeactivate = actions.onDeactivateAccount,
                )
            }
        }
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
    val currencyLabel = stringResource(account.currency.currencyLabelRes())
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
        FormattedAmountText(
            currency = account.currency,
            amount = amountValue,
            prefixLabel = amountLabel,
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
