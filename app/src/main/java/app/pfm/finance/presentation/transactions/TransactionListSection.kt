package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.pfm.finance.R
import app.pfm.finance.core.util.CaptureLimits
import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.presentation.components.BoundedTextField
import app.pfm.finance.presentation.theme.LedgerSpacing
import app.pfm.finance.presentation.theme.LedgerType

@Composable
internal fun TransactionListSection(
    state: TransactionEntryUiState,
    onFilterAction: (TransactionFilterAction) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accountsById = state.accounts.associateBy { it.id }
    val categoriesById = state.categories.associateBy { it.id }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.entry_movements_heading),
                style = MaterialTheme.typography.titleLarge,
            )
            if (state.hasActiveFilters) {
                TextButton(onClick = onClearFilters) {
                    Text(stringResource(R.string.entry_clear_filters))
                }
            }
        }
        TransactionFiltersBlock(
            state = state,
            onFilterAction = onFilterAction,
        )
        if (state.transactions.isEmpty()) {
            Text(
                text = stringResource(R.string.entry_movements_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.transactions.forEach { transaction ->
                TransactionRow(
                    transaction = transaction,
                    accountsById = accountsById,
                    categoriesById = categoriesById,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun TransactionFiltersBlock(
    state: TransactionEntryUiState,
    onFilterAction: (TransactionFilterAction) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s12)) {
        FilterTypeChips(
            selected = state.filterType,
            onSelect = { onFilterAction(TransactionFilterAction.Type(it)) },
        )
        if (state.accounts.isNotEmpty()) {
            FilterAccountChips(
                accounts = state.accounts,
                selectedId = state.filterAccountId,
                onSelect = { onFilterAction(TransactionFilterAction.Account(it)) },
            )
        }
        if (state.categories.isNotEmpty()) {
            FilterCategoryChips(
                categories = state.categories,
                selectedId = state.filterCategoryId,
                onSelect = { onFilterAction(TransactionFilterAction.Category(it)) },
            )
        }
        BoundedTextField(
            value = state.filterConceptQuery,
            label = stringResource(R.string.entry_filter_concept),
            maxLength = CaptureLimits.CONCEPT_MAX,
            onValueChange = { onFilterAction(TransactionFilterAction.Concept(it)) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterTypeChips(
    selected: TransactionType?,
    onSelect: (TransactionType?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.entry_filter_type),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.entry_filter_all)) },
            )
            TransactionType.entries.forEach { txType ->
                FilterChip(
                    selected = selected == txType,
                    onClick = { onSelect(txType) },
                    label = { Text(stringResource(txType.labelRes())) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterAccountChips(
    accounts: List<Account>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.entry_filter_account),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            FilterChip(
                selected = selectedId == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.entry_filter_all)) },
            )
            accounts.forEach { account ->
                FilterChip(
                    selected = selectedId == account.id,
                    onClick = { onSelect(account.id) },
                    label = { Text(account.alias) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterCategoryChips(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
        Text(
            text = stringResource(R.string.entry_filter_category),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8)) {
            FilterChip(
                selected = selectedId == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.entry_filter_all)) },
            )
            categories.forEach { category ->
                FilterChip(
                    selected = selectedId == category.id,
                    onClick = { onSelect(category.id) },
                    label = { Text(category.name) },
                )
            }
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: Transaction,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
) {
    val sourceAccount = accountsById[transaction.accountId]
    val targetAccount = transaction.targetAccountId?.let { accountsById[it] }
    val categoryName = categoriesById[transaction.categoryId]?.name.orEmpty()
    val typeLabel = stringResource(transaction.type.labelRes())
    val kindLabel = if (transaction.kind != TransactionKind.STANDARD) {
        stringResource(transaction.kind.labelRes())
    } else {
        ""
    }
    val currency = sourceAccount?.currency ?: CurrencyCode.MXN
    val currencyLabel = stringResource(currency.labelRes())
    val conceptTitle = transaction.concept.ifBlank { stringResource(R.string.entry_no_concept) }
    val accountSummary = buildAccountSummary(sourceAccount, targetAccount)
    val metadataLine = listOf(transaction.date.toString(), typeLabel, kindLabel, categoryName)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val amountColor = when (transaction.type) {
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.error
        TransactionType.INCOME -> MaterialTheme.colorScheme.primary
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s4),
    ) {
        Text(text = conceptTitle, style = MaterialTheme.typography.titleMedium)
        Text(
            text = metadataLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (accountSummary.isNotBlank()) {
            Text(
                text = accountSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "$currencyLabel ${transaction.amount.toPlainString()}",
            style = LedgerType.amount.copy(
                color = amountColor,
                fontSize = MaterialTheme.typography.bodyLarge.fontSize,
                lineHeight = MaterialTheme.typography.bodyLarge.lineHeight,
            ),
        )
    }
}

private fun buildAccountSummary(source: Account?, target: Account?): String = when {
    source != null && target != null -> "${source.alias} -> ${target.alias}"
    source != null -> source.alias
    else -> ""
}
