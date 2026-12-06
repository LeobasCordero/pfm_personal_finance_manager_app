package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.domainErrorText
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
internal fun TransactionFormSection(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        if (!state.hasActiveAccounts) {
            Text(
                text = stringResource(R.string.entry_no_accounts),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = actions.onScanReceipt,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.scanner_open_button))
        }
        TransactionTypeSelector(
            selected = state.type,
            onSelect = actions.onTypeChange,
        )
        TransactionKindSelector(
            selected = state.selectedKind,
            onSelect = actions.onKindChange,
        )
        AccountSelectorsBlock(state = state, actions = actions)
        if (state.availableCategories.isNotEmpty()) {
            CategorySelector(
                categories = state.availableCategories,
                selectedId = state.selectedCategoryId,
                onSelect = actions.onCategorySelect,
            )
        }
        DateInputField(
            dateText = state.dateText,
            isError = state.invalidDate,
            onDateChange = actions.onDateChange,
        )
        TransactionAmountAndConceptBlock(state = state, actions = actions)
        Button(
            onClick = actions.onSaveTransaction,
            enabled = state.hasActiveAccounts,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.entry_save))
        }
        TransactionFormFeedback(state = state)
    }
}

@Composable
private fun TransactionAmountAndConceptBlock(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
) {
    AmountField(
        amount = state.amount,
        currency = state.currency,
        issue = null,
        onAmountChange = actions.onAmountChange,
    )
    BoundedTextField(
        value = state.concept,
        label = stringResource(R.string.entry_concept),
        maxLength = CaptureLimits.CONCEPT_MAX,
        onValueChange = actions.onConceptChange,
    )
}

@Composable
private fun AccountSelectorsBlock(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
) {
    if (!state.hasActiveAccounts) {
        return
    }
    AccountSelector(
        label = stringResource(R.string.entry_source_account),
        accounts = state.accounts,
        selectedId = state.selectedAccountId,
        onSelect = actions.onAccountSelect,
    )
    if (state.type == TransactionType.TRANSFER) {
        AccountSelector(
            label = stringResource(R.string.entry_target_account),
            accounts = state.accounts.filter { it.id != state.selectedAccountId },
            selectedId = state.targetAccountId,
            onSelect = actions.onTargetAccountSelect,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionTypeSelector(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.entry_type),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            TransactionType.entries.forEach { txType ->
                FilterChip(
                    selected = txType == selected,
                    onClick = { onSelect(txType) },
                    label = { Text(stringResource(txType.labelRes())) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionKindSelector(
    selected: TransactionKind,
    onSelect: (TransactionKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.entry_kind),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            TransactionKind.entries.forEach { kind ->
                FilterChip(
                    selected = kind == selected,
                    onClick = { onSelect(kind) },
                    label = { Text(stringResource(kind.labelRes())) },
                )
            }
        }
        if (selected == TransactionKind.LOAN) {
            Text(
                text = stringResource(R.string.entry_loan_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountSelector(
    label: String,
    accounts: List<Account>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            accounts.forEach { account ->
                val currencyLabel = stringResource(account.currency.labelRes())
                FilterChip(
                    selected = account.id == selectedId,
                    onClick = { onSelect(account.id) },
                    label = { Text("${account.alias} ($currencyLabel)") },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySelector(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.entry_category),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            categories.forEach { category ->
                FilterChip(
                    selected = category.id == selectedId,
                    onClick = { onSelect(category.id) },
                    label = { Text(category.name) },
                )
            }
        }
    }
}

@Composable
private fun DateInputField(
    dateText: String,
    isError: Boolean,
    onDateChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = dateText,
        onValueChange = onDateChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.entry_date)) },
        isError = isError,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun TransactionFormFeedback(state: TransactionEntryUiState) {
    val error = state.error
    when {
        state.invalidDate -> Text(
            text = stringResource(R.string.error_invalid_date),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
        error != null -> Text(
            text = domainErrorText(error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
        state.savedFeedback -> Text(
            text = stringResource(R.string.entry_saved),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

internal fun TransactionType.labelRes(): Int = when (this) {
    TransactionType.EXPENSE -> R.string.transaction_type_expense
    TransactionType.INCOME -> R.string.transaction_type_income
    TransactionType.TRANSFER -> R.string.transaction_type_transfer
}

internal fun CurrencyCode.labelRes(): Int = when (this) {
    CurrencyCode.MXN -> R.string.currency_mxn
    CurrencyCode.USD -> R.string.currency_usd
    CurrencyCode.JPY -> R.string.currency_jpy
    CurrencyCode.CAD -> R.string.currency_cad
}
