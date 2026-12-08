package app.pfm.finance.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.presentation.components.ErrorAlertDialog
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.components.domainErrorText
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
            onCurrencyChange = viewModel::onCurrencyChange,
            onAccountSelect = viewModel::onAccountSelect,
            onTargetAccountSelect = viewModel::onTargetAccountSelect,
            onCategorySelect = viewModel::onCategorySelect,
            onGoalSelect = viewModel::onGoalSelect,
            onDateChange = viewModel::onDateChange,
            onAmountChange = viewModel::onAmountChange,
            onConceptChange = viewModel::onConceptChange,
            onSaveTransaction = viewModel::onSaveTransaction,
            onResetForm = viewModel::onResetForm,
            onConsumeFeedback = viewModel::onConsumeFeedback,
            onDismissError = viewModel::onDismissError,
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    TransactionFeedbackEffects(state = state, actions = actions)

    Column(modifier = modifier.fillMaxSize()) {
        TransactionEntryTabs(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
        )
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            when (selectedTab) {
                0 -> {
                    Text(
                        text = stringResource(R.string.entry_heading),
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(top = LedgerSpacing.s16),
                    )
                    TransactionFormSection(
                        state = state,
                        actions = actions.copy(onOpenTemplates = { selectedTab = 2 }),
                    )
                }
                1 -> {
                    TransactionListSection(
                        state = state,
                        onFilterAction = actions.onFilterAction,
                        onClearFilters = actions.onClearFilters,
                        modifier = Modifier.padding(top = LedgerSpacing.s16),
                    )
                }
                else -> {
                    TransactionTemplatesSection(
                        state = state,
                        actions = actions.templates.copy(
                            onPrefill = { template ->
                                actions.templates.onPrefill(template)
                                selectedTab = 0
                            },
                        ),
                        modifier = Modifier.padding(top = LedgerSpacing.s16),
                    )
                }
            }
        }
    }
}

@Composable
private fun TransactionEntryTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            text = { Text(stringResource(R.string.entry_tab_movement)) },
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            text = { Text(stringResource(R.string.entry_tab_movements)) },
        )
        Tab(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            text = { Text(stringResource(R.string.entry_tab_templates)) },
        )
    }
}

@Composable
private fun TransactionFeedbackEffects(
    state: TransactionEntryUiState,
    actions: TransactionEntryActions,
) {
    val successMessage = when {
        state.savedFeedback -> stringResource(R.string.entry_saved)
        state.templateFeedback == TemplateFeedback.Saved -> stringResource(R.string.templates_saved)
        state.templateFeedback == TemplateFeedback.Applied -> stringResource(R.string.templates_applied)
        state.templateFeedback == TemplateFeedback.Deactivated -> stringResource(R.string.templates_deactivated)
        else -> null
    }
    val errorMessage = when {
        state.invalidDate -> stringResource(R.string.error_invalid_date)
        state.error != null -> domainErrorText(state.error)
        state.templateFeedback is TemplateFeedback.Error -> domainErrorText(state.templateFeedback.error)
        else -> null
    }
    SuccessToastEffect(message = successMessage, onConsumed = actions.onConsumeFeedback)
    ErrorAlertDialog(message = errorMessage, onDismiss = actions.onDismissError)
}
