package app.pfm.finance.presentation.reports

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pfm.finance.R
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.presentation.components.ErrorAlertDialog
import app.pfm.finance.presentation.components.SuccessToastEffect
import app.pfm.finance.presentation.reports.export.ReportExportFormat
import app.pfm.finance.presentation.reports.export.ReportExportLabels
import app.pfm.finance.presentation.theme.LedgerSpacing

@Composable
fun ReportsDestination(
    modifier: Modifier = Modifier,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportLabels = localizedExportLabels()

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.PDF.mimeType),
    ) { uri ->
        if (uri != null) {
            viewModel.exportToStream(ReportExportFormat.PDF, exportLabels) {
                context.contentResolver.openOutputStream(uri)
            }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.CSV.mimeType),
    ) { uri ->
        if (uri != null) {
            viewModel.exportToStream(ReportExportFormat.CSV, exportLabels) {
                context.contentResolver.openOutputStream(uri)
            }
        }
    }
    val xlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.XLSX.mimeType),
    ) { uri ->
        if (uri != null) {
            viewModel.exportToStream(ReportExportFormat.XLSX, exportLabels) {
                context.contentResolver.openOutputStream(uri)
            }
        }
    }

    ReportsScreen(
        state = state,
        onSelectMonthly = viewModel::onSelectMonthly,
        onSelectAnnual = viewModel::onSelectAnnual,
        onPreviousPeriod = viewModel::onPreviousPeriod,
        onNextPeriod = viewModel::onNextPeriod,
        onRequestExport = { format ->
            val fileName = format.suggestedFileName(state.period)
            when (format) {
                ReportExportFormat.PDF -> pdfLauncher.launch(fileName)
                ReportExportFormat.CSV -> csvLauncher.launch(fileName)
                ReportExportFormat.XLSX -> xlsxLauncher.launch(fileName)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun ReportsScreen(
    state: ReportsUiState,
    onSelectMonthly: () -> Unit,
    onSelectAnnual: () -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
    onRequestExport: (ReportExportFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    ReportsFeedbackEffects(exportFeedback = state.exportFeedback)

    Column(modifier = modifier.fillMaxSize()) {
        ReportsTabBar(selectedTab = selectedTab, onSelectTab = { selectedTab = it })
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LedgerSpacing.s16)
                .padding(bottom = LedgerSpacing.s24),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s16),
        ) {
            Text(
                text = stringResource(R.string.reports_heading),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = LedgerSpacing.s16),
            )
            PeriodModeSelector(
                period = state.period,
                onSelectMonthly = onSelectMonthly,
                onSelectAnnual = onSelectAnnual,
            )
            PeriodNavigatorRow(
                period = state.period,
                onPreviousPeriod = onPreviousPeriod,
                onNextPeriod = onNextPeriod,
            )
            ReportsTabBody(
                selectedTab = selectedTab,
                state = state,
                onRequestExport = onRequestExport,
            )
        }
    }
}

@Composable
private fun ReportsFeedbackEffects(exportFeedback: ReportExportFeedback?) {
    var dismissedError by rememberSaveable(exportFeedback) { mutableIntStateOf(0) }
    val successToast = exportFeedback
        ?.takeIf { it != ReportExportFeedback.EXPORT_FAILED }
        ?.let { stringResource(it.messageRes()) }
    val errorAlert = if (exportFeedback == ReportExportFeedback.EXPORT_FAILED && dismissedError == 0) {
        stringResource(R.string.reports_export_error)
    } else {
        null
    }
    SuccessToastEffect(message = successToast)
    ErrorAlertDialog(message = errorAlert, onDismiss = { dismissedError = 1 })
}

@Composable
private fun ReportsTabBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    PrimaryTabRow(selectedTabIndex = selectedTab) {
        Tab(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            text = { Text(stringResource(R.string.reports_tab_summary)) },
        )
        Tab(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            text = { Text(stringResource(R.string.reports_tab_categories)) },
        )
        Tab(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            text = { Text(stringResource(R.string.reports_tab_movements)) },
        )
    }
}

@Composable
private fun ReportsTabBody(
    selectedTab: Int,
    state: ReportsUiState,
    onRequestExport: (ReportExportFormat) -> Unit,
) {
    val report = state.report
    if (state.isLoading || report == null) {
        Text(
            text = stringResource(R.string.reports_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    when (selectedTab) {
        0 -> {
            ReportExportCard(
                isExporting = state.isExporting,
                canExport = true,
                exportFeedback = state.exportFeedback,
                onRequestExport = onRequestExport,
            )
            ReportSummarySection(report = report)
            if (report.period is ReportPeriod.Monthly && report.healthTips.isNotEmpty()) {
                ReportHealthTipsSection(tips = report.healthTips)
            }
        }
        1 -> ReportCategoriesSection(categories = report.expenseByCategory)
        else -> ReportMovementsSection(movements = report.movements)
    }
}

@Composable
private fun PeriodModeSelector(
    period: ReportPeriod,
    onSelectMonthly: () -> Unit,
    onSelectAnnual: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
    ) {
        FilterChip(
            selected = period is ReportPeriod.Monthly,
            onClick = onSelectMonthly,
            label = { Text(stringResource(R.string.reports_period_monthly)) },
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = period is ReportPeriod.Annual,
            onClick = onSelectAnnual,
            label = { Text(stringResource(R.string.reports_period_annual)) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PeriodNavigatorRow(
    period: ReportPeriod,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = onPreviousPeriod) {
            Text(stringResource(R.string.reports_period_previous))
        }
        Text(
            text = period.fileSlug(),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedButton(onClick = onNextPeriod) {
            Text(stringResource(R.string.reports_period_next))
        }
    }
}

@Composable
private fun ReportExportCard(
    isExporting: Boolean,
    canExport: Boolean,
    exportFeedback: ReportExportFeedback?,
    onRequestExport: (ReportExportFormat) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(LedgerSpacing.s12),
            verticalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
        ) {
            Text(
                text = stringResource(R.string.reports_export_heading),
                style = MaterialTheme.typography.titleMedium,
            )
            val buttonsEnabled = canExport && !isExporting
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LedgerSpacing.s8),
            ) {
                Button(
                    onClick = { onRequestExport(ReportExportFormat.PDF) },
                    enabled = buttonsEnabled,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.reports_export_pdf))
                }
                Button(
                    onClick = { onRequestExport(ReportExportFormat.CSV) },
                    enabled = buttonsEnabled,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.reports_export_csv))
                }
                Button(
                    onClick = { onRequestExport(ReportExportFormat.XLSX) },
                    enabled = buttonsEnabled,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.reports_export_xlsx))
                }
            }
            if (isExporting) {
                Text(
                    text = stringResource(R.string.reports_export_in_progress),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (exportFeedback != null) {
                ReportExportFeedbackText(feedback = exportFeedback)
            }
        }
    }
}

@Composable
private fun ReportExportFeedbackText(feedback: ReportExportFeedback) {
    val color = if (feedback == ReportExportFeedback.EXPORT_FAILED) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    Text(
        text = stringResource(feedback.messageRes()),
        style = MaterialTheme.typography.bodyMedium,
        color = color,
    )
}

@Composable
private fun localizedExportLabels(): ReportExportLabels = ReportExportLabels(
    appTitle = stringResource(R.string.app_name),
    summaryTitle = stringResource(R.string.reports_export_summary_title),
    periodLabel = stringResource(R.string.reports_export_period),
    incomeLabel = stringResource(R.string.reports_income_label),
    expenseLabel = stringResource(R.string.reports_expense_label),
    netLabel = stringResource(R.string.reports_net_label),
    liquidityLabel = stringResource(R.string.reports_liquidity_label),
    debtLabel = stringResource(R.string.reports_debt_label),
    exchangeRateLabel = stringResource(R.string.reports_export_exchange_rate),
    accountsTitle = stringResource(R.string.dashboard_active_accounts),
    categoriesTitle = stringResource(R.string.reports_categories_heading),
    movementsTitle = stringResource(R.string.reports_movements_heading),
    dateCol = stringResource(R.string.reports_col_date),
    typeCol = stringResource(R.string.reports_col_type),
    accountCol = stringResource(R.string.reports_col_account),
    targetAccountCol = stringResource(R.string.reports_col_target_account),
    categoryCol = stringResource(R.string.reports_col_category),
    conceptCol = stringResource(R.string.reports_col_concept),
    amountCol = stringResource(R.string.reports_col_amount),
    currencyCol = stringResource(R.string.reports_col_currency),
    amountMxnCol = stringResource(R.string.reports_col_amount_mxn),
    balanceOrDebtCol = stringResource(R.string.reports_col_balance_or_debt),
    shareCol = stringResource(R.string.reports_col_share),
    incomeTypeLabel = stringResource(R.string.transaction_type_income),
    expenseTypeLabel = stringResource(R.string.transaction_type_expense),
    transferTypeLabel = stringResource(R.string.transaction_type_transfer),
    savingsTypeLabel = stringResource(R.string.transaction_type_savings),
)

private fun ReportExportFeedback.messageRes(): Int = when (this) {
    ReportExportFeedback.EXPORTED_PDF -> R.string.reports_export_success_pdf
    ReportExportFeedback.EXPORTED_CSV -> R.string.reports_export_success_csv
    ReportExportFeedback.EXPORTED_XLSX -> R.string.reports_export_success_xlsx
    ReportExportFeedback.EXPORT_FAILED -> R.string.reports_export_error
}
