package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.presentation.scanner.ReceiptScannerDialog
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun TransactionEntryDestination(
    modifier: Modifier = Modifier,
    viewModel: TransactionEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showReceiptScanner by rememberSaveable { mutableStateOf(false) }

    TransactionEntryScreen(
        state = state,
        actions = TransactionEntryActions(
            onTypeChange = viewModel::onTypeChange,
            onKindChange = viewModel::onKindChange,
            onAccountSelect = viewModel::onAccountSelect,
            onTargetAccountSelect = viewModel::onTargetAccountSelect,
            onCategorySelect = viewModel::onCategorySelect,
            onDateChange = viewModel::onDateChange,
            onAmountChange = viewModel::onAmountChange,
            onConceptChange = viewModel::onConceptChange,
            onSaveTransaction = viewModel::onSaveTransaction,
            onScanReceipt = { showReceiptScanner = true },
            onFilterAction = viewModel::onFilterAction,
            onClearFilters = viewModel::onClearFilters,
            templates = TemplateActions(
                onNameChange = viewModel::onTemplateNameChange,
                onFrequencyChange = viewModel::onTemplateFrequencyChange,
                onDayOfMonthChange = viewModel::onTemplateDayOfMonthChange,
                onSaveAsTemplate = viewModel::onSaveAsTemplate,
                onPrefill = viewModel::onPrefillFromTemplate,
                onApply = viewModel::onApplyTemplate,
                onDeactivate = viewModel::onDeactivateTemplate,
            ),
        ),
        modifier = modifier,
    )
    if (showReceiptScanner) {
        ReceiptScannerDialog(
            onDismiss = { showReceiptScanner = false },
            onApplyDraft = { draft ->
                viewModel.applyScannedDraft(draft)
                showReceiptScanner = false
            },
        )
    }
}

@Composable
fun TransactionEntryScreen(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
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
            text = stringResource(R.string.entry_heading),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = LedgerSpacing.s24),
        )
        TransactionFormSection(state = state, actions = actions)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        TransactionTemplatesSection(state = state, actions = actions.templates)
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        TransactionListSection(
            state = state,
            onFilterAction = actions.onFilterAction,
            onClearFilters = actions.onClearFilters,
        )
    }
}
