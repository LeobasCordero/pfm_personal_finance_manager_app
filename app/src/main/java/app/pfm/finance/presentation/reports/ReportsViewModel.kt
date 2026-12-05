package app.pfm.finance.presentation.reports

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.pfm.finance.domain.model.FinancialReport
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.usecase.ObserveFinancialReportUseCase
import app.pfm.finance.presentation.reports.export.CsvReportExporter
import app.pfm.finance.presentation.reports.export.PdfReportExporter
import app.pfm.finance.presentation.reports.export.ReportExportFormat
import app.pfm.finance.presentation.reports.export.ReportExportLabels
import app.pfm.finance.presentation.reports.export.ReportExporter
import app.pfm.finance.presentation.reports.export.XlsxReportExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

enum class ReportExportFeedback {
    EXPORTED_PDF,
    EXPORTED_CSV,
    EXPORTED_XLSX,
    EXPORT_FAILED,
}

@Immutable
data class ReportsUiState(
    val isLoading: Boolean = true,
    val period: ReportPeriod = currentMonthPeriod(),
    val report: FinancialReport? = null,
    val isExporting: Boolean = false,
    val exportFeedback: ReportExportFeedback? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel internal constructor(
    observeFinancialReportUseCase: ObserveFinancialReportUseCase,
    private val csvReportExporter: CsvReportExporter,
    private val xlsxReportExporter: XlsxReportExporter,
    private val pdfReportExporter: PdfReportExporter,
    private val ioDispatcher: CoroutineDispatcher,
    initialPeriod: ReportPeriod,
) : ViewModel() {
    @Inject
    constructor(
        observeFinancialReportUseCase: ObserveFinancialReportUseCase,
        csvReportExporter: CsvReportExporter,
        xlsxReportExporter: XlsxReportExporter,
        pdfReportExporter: PdfReportExporter,
    ) : this(
        observeFinancialReportUseCase = observeFinancialReportUseCase,
        csvReportExporter = csvReportExporter,
        xlsxReportExporter = xlsxReportExporter,
        pdfReportExporter = pdfReportExporter,
        ioDispatcher = Dispatchers.IO,
        initialPeriod = currentMonthPeriod(),
    )

    private val _selectedPeriod = MutableStateFlow(initialPeriod)
    private val _isExporting = MutableStateFlow(false)
    private val _exportFeedback = MutableStateFlow<ReportExportFeedback?>(null)
    private var lastSelectedMonth: Int = when (initialPeriod) {
        is ReportPeriod.Monthly -> initialPeriod.month
        is ReportPeriod.Annual -> currentMonthPeriod().month
    }

    private val reportFlow = _selectedPeriod.flatMapLatest { period ->
        observeFinancialReportUseCase(period).map { report ->
            period to report
        }
    }

    val state: StateFlow<ReportsUiState> = combine(
        reportFlow,
        _isExporting,
        _exportFeedback,
    ) { (period, report), isExporting, exportFeedback ->
        ReportsUiState(
            isLoading = false,
            period = period,
            report = report,
            isExporting = isExporting,
            exportFeedback = exportFeedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ReportsUiState(period = initialPeriod),
    )

    fun onSelectMonthly() {
        val current = _selectedPeriod.value
        if (current is ReportPeriod.Annual) {
            _selectedPeriod.value = ReportPeriod.Monthly(
                year = current.year,
                month = lastSelectedMonth,
            )
            _exportFeedback.value = null
        }
    }

    fun onSelectAnnual() {
        val current = _selectedPeriod.value
        if (current is ReportPeriod.Monthly) {
            lastSelectedMonth = current.month
            _selectedPeriod.value = ReportPeriod.Annual(year = current.year)
            _exportFeedback.value = null
        }
    }

    fun onPreviousPeriod() {
        val updated = _selectedPeriod.value.previous()
        if (updated is ReportPeriod.Monthly) {
            lastSelectedMonth = updated.month
        }
        _selectedPeriod.value = updated
        _exportFeedback.value = null
    }

    fun onNextPeriod() {
        val updated = _selectedPeriod.value.next()
        if (updated is ReportPeriod.Monthly) {
            lastSelectedMonth = updated.month
        }
        _selectedPeriod.value = updated
        _exportFeedback.value = null
    }

    fun exportToStream(
        format: ReportExportFormat,
        labels: ReportExportLabels,
        openStream: () -> OutputStream?,
    ) {
        val activeReport = state.value.report
        if (activeReport == null) {
            _exportFeedback.value = ReportExportFeedback.EXPORT_FAILED
            return
        }
        viewModelScope.launch {
            _isExporting.value = true
            _exportFeedback.value = null
            try {
                val feedback = withContext(ioDispatcher) {
                    writeReport(format, activeReport, labels, openStream)
                }
                _exportFeedback.value = feedback
            } finally {
                _isExporting.value = false
            }
        }
    }

    private fun writeReport(
        format: ReportExportFormat,
        report: FinancialReport,
        labels: ReportExportLabels,
        openStream: () -> OutputStream?,
    ): ReportExportFeedback {
        return try {
            val stream = openStream() ?: return ReportExportFeedback.EXPORT_FAILED
            stream.use { output ->
                exporterFor(format).export(report, labels, output)
            }
            successFeedbackFor(format)
        } catch (_: IOException) {
            ReportExportFeedback.EXPORT_FAILED
        } catch (_: SecurityException) {
            ReportExportFeedback.EXPORT_FAILED
        }
    }

    private fun exporterFor(format: ReportExportFormat): ReportExporter = when (format) {
        ReportExportFormat.PDF -> pdfReportExporter
        ReportExportFormat.CSV -> csvReportExporter
        ReportExportFormat.XLSX -> xlsxReportExporter
    }

    private fun successFeedbackFor(format: ReportExportFormat): ReportExportFeedback = when (format) {
        ReportExportFormat.PDF -> ReportExportFeedback.EXPORTED_PDF
        ReportExportFormat.CSV -> ReportExportFeedback.EXPORTED_CSV
        ReportExportFormat.XLSX -> ReportExportFeedback.EXPORTED_XLSX
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

internal fun currentMonthPeriod(): ReportPeriod.Monthly {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    return ReportPeriod.Monthly(year = today.year, month = today.monthNumber)
}
