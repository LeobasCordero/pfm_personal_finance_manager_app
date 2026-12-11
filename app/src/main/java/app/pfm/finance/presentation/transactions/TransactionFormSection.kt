@file:Suppress("TooManyFunctions")

package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.presentation.components.AmountField
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.components.FormattedAmountText
import app.pfm.finance.presentation.components.LedgerDatePickerField
import app.pfm.finance.presentation.components.LedgerSelectField
import app.pfm.finance.presentation.components.currencyLabelRes
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
internal fun TransactionFormSection(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
    modifier: Modifier = Modifier,
) {
    var selectedTemplateId by rememberSaveable { mutableStateOf<Long?>(null) }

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
        TransactionFormShortcutsRow(actions = actions)
        TemplateSelectBlock(
            templates = state.templates,
            selectedTemplateId = selectedTemplateId,
            onSelect = { template ->
                selectedTemplateId = template?.id
                if (template != null) {
                    actions.templates.onPrefill(template)
                }
            },
        )
        TransactionAmountBlock(state = state, onAmountChange = actions.onAmountChange)
        TransactionCurrencySelector(selected = state.currency, onSelect = actions.onCurrencyChange)
        TransactionTypeSelector(selected = state.type, onSelect = actions.onTypeChange)
        AccountSelectorsBlock(state = state, actions = actions)
        TransactionDetailsBlock(state = state, actions = actions)
        TransactionPrimaryButtonsRow(
            state = state,
            actions = actions.copy(
                onResetForm = {
                    selectedTemplateId = null
                    actions.onResetForm()
                },
            ),
        )
    }
}

@Composable
private fun TransactionDetailsBlock(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
) {
    LedgerDatePickerField(
        dateText = state.dateText,
        label = stringResource(R.string.entry_date),
        isError = state.invalidDate,
        onDateSelected = actions.onDateChange,
    )
    TransactionKindSelector(selected = state.selectedKind, onSelect = actions.onKindChange)
    if (state.availableCategories.isNotEmpty()) {
        CategorySelector(
            categories = state.availableCategories,
            selectedId = state.selectedCategoryId,
            onSelect = actions.onCategorySelect,
        )
    }
    if (state.type == TransactionType.SAVINGS && state.activeGoals.isNotEmpty()) {
        GoalContributionSelector(
            goals = state.activeGoals,
            selectedGoalId = state.selectedGoalId,
            onSelect = actions.onGoalSelect,
        )
    }
    BoundedTextField(
        value = state.concept,
        label = stringResource(R.string.entry_concept),
        maxLength = CaptureLimits.CONCEPT_MAX,
        onValueChange = actions.onConceptChange,
    )
}

@Composable
private fun TransactionFormShortcutsRow(actions: TransactionEntryActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        OutlinedButton(onClick = actions.onScanReceipt, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.scanner_open_button))
        }
        TextButton(onClick = actions.onOpenTemplates) {
            Text(stringResource(R.string.entry_open_templates))
        }
    }
}

@Composable
private fun TemplateSelectBlock(
    templates: List<TransactionTemplate>,
    selectedTemplateId: Long?,
    onSelect: (TransactionTemplate?) -> Unit,
) {
    val noneLabel = stringResource(R.string.entry_template_none)
    val options: List<TransactionTemplate?> = listOf(null) + templates
    val selectedLabel = templates.firstOrNull { it.id == selectedTemplateId }?.name ?: noneLabel
    LedgerSelectField(
        label = stringResource(R.string.entry_template_select),
        options = options,
        selectedLabel = selectedLabel,
        optionLabel = { template -> template?.name ?: noneLabel },
        onSelect = onSelect,
    )
}

@Composable
private fun TransactionAmountBlock(
    state: TransactionEntryUiState,
    onAmountChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4)) {
        AmountField(
            amount = state.amount,
            currency = state.currency,
            issue = null,
            onAmountChange = onAmountChange,
        )
        val mxnPreview = state.amountInMxnPreview
        if (mxnPreview != null) {
            FormattedAmountText(
                currency = CurrencyCode.MXN,
                amount = mxnPreview,
                prefixLabel = stringResource(R.string.entry_mxn_equivalent_label),
            )
        }
    }
}

@Composable
private fun TransactionPrimaryButtonsRow(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        Button(
            onClick = actions.onSaveTransaction,
            enabled = state.hasActiveAccounts,
            modifier = Modifier.weight(1f),
        ) {
            Text(stringResource(R.string.entry_save))
        }
        OutlinedButton(onClick = actions.onResetForm, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.entry_reset))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransactionCurrencySelector(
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
private fun AccountSelectorsBlock(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
) {
    if (!state.hasActiveAccounts) return
    val selectedSource = state.accounts.firstOrNull { it.id == state.selectedAccountId }
    LedgerSelectField(
        label = stringResource(R.string.entry_source_account),
        options = state.accounts,
        selectedLabel = selectedSource?.let { accountDisplayLabel(it) }.orEmpty(),
        optionLabel = { accountDisplayLabel(it) },
        onSelect = { actions.onAccountSelect(it.id) },
    )
    if (state.type.requiresTargetAccount()) {
        val targetCandidates = state.accounts.filter { it.id != state.selectedAccountId }
        val selectedTarget = targetCandidates.firstOrNull { it.id == state.targetAccountId }
        val targetLabelRes = if (state.type == TransactionType.SAVINGS) {
            R.string.entry_savings_target_account
        } else {
            R.string.entry_target_account
        }
        LedgerSelectField(
            label = stringResource(targetLabelRes),
            options = targetCandidates,
            selectedLabel = selectedTarget?.let { accountDisplayLabel(it) }.orEmpty(),
            optionLabel = { accountDisplayLabel(it) },
            onSelect = { actions.onTargetAccountSelect(it.id) },
            enabled = targetCandidates.isNotEmpty(),
        )
        if (targetCandidates.isEmpty()) {
            Text(
                text = stringResource(R.string.entry_target_account_needs_second),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun accountDisplayLabel(account: Account): String {
    val currencyLabel = stringResource(account.currency.currencyLabelRes())
    return "${account.alias} ($currencyLabel)"
}

@Composable
private fun GoalContributionSelector(
    goals: List<SavingsGoal>,
    selectedGoalId: Long?,
    onSelect: (Long?) -> Unit,
) {
    val noneLabel = stringResource(R.string.entry_goal_none)
    val options: List<SavingsGoal?> = listOf(null) + goals
    val selectedLabel = goals.firstOrNull { it.id == selectedGoalId }?.name ?: noneLabel
    LedgerSelectField(
        label = stringResource(R.string.entry_savings_goal_select),
        options = options,
        selectedLabel = selectedLabel,
        optionLabel = { goal -> goal?.name ?: noneLabel },
        onSelect = { goal -> onSelect(goal?.id) },
    )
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

@Composable
private fun TransactionKindSelector(
    selected: TransactionKind,
    onSelect: (TransactionKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        LedgerSelectField(
            label = stringResource(R.string.entry_kind),
            options = TransactionKind.entries,
            selectedLabel = stringResource(selected.labelRes()),
            optionLabel = { kind -> stringResource(kind.labelRes()) },
            onSelect = onSelect,
        )
        if (selected == TransactionKind.LOAN) {
            Text(
                text = stringResource(R.string.entry_loan_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CategorySelector(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
) {
    val selectedCategory = categories.firstOrNull { it.id == selectedId }
    LedgerSelectField(
        label = stringResource(R.string.entry_category),
        options = categories,
        selectedLabel = selectedCategory?.name.orEmpty(),
        optionLabel = { category -> category.name },
        onSelect = { category -> onSelect(category.id) },
    )
}

internal fun TransactionType.labelRes(): Int = when (this) {
    TransactionType.EXPENSE -> R.string.transaction_type_expense
    TransactionType.INCOME -> R.string.transaction_type_income
    TransactionType.TRANSFER -> R.string.transaction_type_transfer
    TransactionType.SAVINGS -> R.string.transaction_type_savings
}
