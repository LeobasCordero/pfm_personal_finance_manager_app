package app.pfm.finance.presentation.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CaptureValidator
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.IntegerRangeField
import app.pfm.finance.presentation.components.LastFourDigitsField
import app.pfm.finance.presentation.components.currencyLabelRes
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
internal fun AccountFormSection(
    state: AccountsUiState,
    actions: AccountsScreenActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Text(
            text = stringResource(
                if (state.isEditing) R.string.accounts_form_edit else R.string.accounts_form_new,
            ),
            style = MaterialTheme.typography.titleLarge,
        )
        BoundedTextField(
            value = state.name,
            label = stringResource(R.string.accounts_name),
            maxLength = CaptureLimits.NAME_MAX,
            onValueChange = actions.onNameChange,
        )
        BoundedTextField(
            value = state.alias,
            label = stringResource(R.string.accounts_alias),
            maxLength = CaptureLimits.ALIAS_MAX,
            onValueChange = actions.onAliasChange,
        )
        AccountTypeSelector(selected = state.type, onSelect = actions.onTypeChange)
        AccountCurrencySelector(selected = state.currency, onSelect = actions.onCurrencyChange)
        AmountField(
            amount = state.initialAmount,
            currency = state.currency,
            issue = null,
            onAmountChange = actions.onInitialAmountChange,
            label = stringResource(
                if (state.isLiability) R.string.accounts_initial_debt else R.string.accounts_initial_balance,
            ),
        )
        if (state.showLastFour) {
            LastFourDigitsField(
                value = state.lastFour,
                issue = null,
                onValueChange = actions.onLastFourChange,
            )
        }
        if (state.isLiability) {
            LiabilityFieldsSection(state = state, onFieldChange = actions.onLiabilityFieldChange)
        }
        AccountFormButtons(state = state, actions = actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountTypeSelector(
    selected: AccountType,
    onSelect: (AccountType) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.accounts_type),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            AccountType.entries.forEach { accountType ->
                FilterChip(
                    selected = accountType == selected,
                    onClick = { onSelect(accountType) },
                    label = { Text(stringResource(accountType.labelRes())) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountCurrencySelector(
    selected: CurrencyCode,
    onSelect: (CurrencyCode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.accounts_currency),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            CurrencyCode.entries.forEach { currency ->
                FilterChip(
                    selected = currency == selected,
                    onClick = { onSelect(currency) },
                    label = { Text(stringResource(currency.currencyLabelRes())) },
                )
            }
        }
    }
}

@Composable
private fun LiabilityFieldsSection(
    state: AccountsUiState,
    onFieldChange: (LiabilityField, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16)) {
        AmountField(
            amount = state.minimumMonthlyPayment,
            currency = state.currency,
            issue = null,
            onAmountChange = { onFieldChange(LiabilityField.MINIMUM_PAYMENT, it) },
            label = stringResource(R.string.accounts_minimum_payment),
        )
        AmountField(
            amount = state.noInterestPayment,
            currency = state.currency,
            issue = null,
            onAmountChange = { onFieldChange(LiabilityField.NO_INTEREST_PAYMENT, it) },
            label = stringResource(R.string.accounts_no_interest_payment),
        )
        IntegerRangeField(
            value = state.cutoffDay,
            label = stringResource(R.string.accounts_cutoff_day),
            maxDigits = CaptureLimits.DAY_MAX_DIGITS,
            issue = null,
            onValueChange = { onFieldChange(LiabilityField.CUTOFF_DAY, it) },
        )
        IntegerRangeField(
            value = state.paymentDueDay,
            label = stringResource(R.string.accounts_due_day),
            maxDigits = CaptureLimits.DAY_MAX_DIGITS,
            issue = null,
            onValueChange = { onFieldChange(LiabilityField.PAYMENT_DUE_DAY, it) },
        )
        InterestRateInput(
            value = state.annualInterestRate,
            label = stringResource(R.string.accounts_interest_rate),
            onValueChange = { onFieldChange(LiabilityField.ANNUAL_INTEREST_RATE, it) },
        )
    }
}

@Composable
private fun InterestRateInput(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { proposed ->
            val sanitized = CaptureValidator.sanitizeAmountInput(proposed, CurrencyCode.MXN)
            if (sanitized != null) {
                onValueChange(sanitized)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = LedgerType.amount.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = MaterialTheme.typography.bodyLarge.fontSize,
            lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
        ),
    )
}

@Composable
private fun AccountFormButtons(
    state: AccountsUiState,
    actions: AccountsScreenActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        Button(
            onClick = actions.onSaveAccount,
            modifier = Modifier.weight(1f),
        ) {
            Text(
                stringResource(
                    if (state.isEditing) R.string.accounts_update else R.string.accounts_save,
                ),
            )
        }
        if (state.isEditing) {
            OutlinedButton(
                onClick = actions.onCancelEdit,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.accounts_cancel_edit))
            }
        }
    }
}

internal fun AccountType.labelRes(): Int = when (this) {
    AccountType.DEBIT -> R.string.account_type_debit
    AccountType.CREDIT_CARD -> R.string.account_type_credit_card
    AccountType.LOAN -> R.string.account_type_loan
    AccountType.MORTGAGE -> R.string.account_type_mortgage
    AccountType.INVESTMENT -> R.string.account_type_investment
    AccountType.CASH -> R.string.account_type_cash
}
