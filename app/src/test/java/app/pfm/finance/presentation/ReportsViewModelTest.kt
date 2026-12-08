package app.pfm.finance.presentation

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.FakeAccountRepository
import app.pfm.finance.domain.FakeCategoryRepository
import app.pfm.finance.domain.FakePreferencesRepository
import app.pfm.finance.domain.FakeTransactionRepository
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.Category
import app.pfm.finance.domain.model.CategoryType
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.Transaction
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.usecase.ObserveFinancialReportUseCase
import app.pfm.finance.presentation.reports.ReportExportFeedback
import app.pfm.finance.presentation.reports.ReportsViewModel
import app.pfm.finance.presentation.reports.export.CsvReportExporter
import app.pfm.finance.presentation.reports.export.PdfReportExporter
import app.pfm.finance.presentation.reports.export.ReportExportFormat
import app.pfm.finance.presentation.reports.export.ReportExportLabels
import app.pfm.finance.presentation.reports.export.XlsxReportExporter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModelTest : MainDispatcherRule() {
    @Test
    fun switchesBetweenMonthlyAndAnnualPeriodsUpdatingReport() = runTest(dispatcher) {
        val env = TestEnv(dispatcher)
        env.seedSampleData()

        val viewModel = env.createViewModel(initialPeriod = ReportPeriod.Monthly(2026, 3))
        val marchState = viewModel.state.first { !it.isLoading }

        val marchReport = assertNotNull(marchState.report)
        assertEquals(ReportPeriod.Monthly(2026, 3), marchState.period)
        assertEquals(BigDecimal("15000.00"), marchReport.totalIncomeMxn)
        assertEquals(BigDecimal("4000.00"), marchReport.totalExpenseMxn)
        assertEquals(BigDecimal("11000.00"), marchReport.netPeriodMxn)
        assertEquals(3, marchReport.movements.size)

        viewModel.onSelectAnnual()
        val annualState = viewModel.state.first { it.period == ReportPeriod.Annual(2026) }
        val annualReport = assertNotNull(annualState.report)
        assertEquals(BigDecimal("27000.00"), annualReport.totalIncomeMxn)
        assertEquals(BigDecimal("6500.00"), annualReport.totalExpenseMxn)
        assertEquals(BigDecimal("20500.00"), annualReport.netPeriodMxn)
        assertEquals(5, annualReport.movements.size)

        viewModel.onSelectMonthly()
        val backToMonthly = viewModel.state.first { it.period == ReportPeriod.Monthly(2026, 3) }
        assertEquals(ReportPeriod.Monthly(2026, 3), backToMonthly.period)
        assertEquals(3, assertNotNull(backToMonthly.report).movements.size)
    }

    @Test
    fun navigatesPreviousAndNextPeriodsReloadingMovements() = runTest(dispatcher) {
        val env = TestEnv(dispatcher)
        env.seedSampleData()

        val viewModel = env.createViewModel(initialPeriod = ReportPeriod.Monthly(2026, 3))
        viewModel.state.first { !it.isLoading }

        viewModel.onPreviousPeriod()
        val febState = viewModel.state.first { it.period == ReportPeriod.Monthly(2026, 2) }
        val febReport = assertNotNull(febState.report)
        assertEquals(BigDecimal("12000.00"), febReport.totalIncomeMxn)
        assertEquals(BigDecimal("2500.00"), febReport.totalExpenseMxn)
        assertEquals(2, febReport.movements.size)

        viewModel.onNextPeriod()
        viewModel.onNextPeriod()
        val aprilState = viewModel.state.first { it.period == ReportPeriod.Monthly(2026, 4) }
        val aprilReport = assertNotNull(aprilState.report)
        assertEquals(BigDecimal("0.00"), aprilReport.totalIncomeMxn)
        assertEquals(BigDecimal("0.00"), aprilReport.totalExpenseMxn)
        assertTrue(aprilReport.movements.isEmpty())
    }

    @Test
    fun exportsCsvAndXlsxWritingValidOutputAndFeedback() = runTest(dispatcher) {
        val env = TestEnv(dispatcher)
        env.seedSampleData()

        val viewModel = env.createViewModel(initialPeriod = ReportPeriod.Monthly(2026, 3))
        viewModel.state.first { !it.isLoading }

        val csvOut = ByteArrayOutputStream()
        viewModel.exportToStream(ReportExportFormat.CSV, sampleLabels()) { csvOut }
        val csvState = viewModel.state.first { it.exportFeedback == ReportExportFeedback.EXPORTED_CSV }
        assertFalse(csvState.isExporting)
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.contains("2026-03"))
        assertTrue(csvText.contains("Renta"))
        assertTrue(csvText.contains("15000.00"))

        val xlsxOut = ByteArrayOutputStream()
        viewModel.exportToStream(ReportExportFormat.XLSX, sampleLabels()) { xlsxOut }
        val xlsxState = viewModel.state.first { it.exportFeedback == ReportExportFeedback.EXPORTED_XLSX }
        assertFalse(xlsxState.isExporting)
        val entries = readZipEntries(xlsxOut.toByteArray())
        assertTrue("xl/workbook.xml" in entries)
        assertTrue("xl/worksheets/sheet1.xml" in entries)
        assertTrue("xl/worksheets/sheet2.xml" in entries)
        assertTrue(entries.getValue("xl/worksheets/sheet2.xml").contains("Renta"))
    }

    @Test
    fun emitsExportFailedWhenStreamIsNull() = runTest(dispatcher) {
        val env = TestEnv(dispatcher)
        env.seedSampleData()

        val viewModel = env.createViewModel(initialPeriod = ReportPeriod.Monthly(2026, 3))
        viewModel.state.first { !it.isLoading }

        viewModel.exportToStream(ReportExportFormat.CSV, sampleLabels()) { null }
        val failedState = viewModel.state.first { it.exportFeedback == ReportExportFeedback.EXPORT_FAILED }
        assertFalse(failedState.isExporting)
        assertEquals(ReportExportFeedback.EXPORT_FAILED, failedState.exportFeedback)
    }

    private fun readZipEntries(bytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                result[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return result
    }

    private fun sampleLabels(): ReportExportLabels = ReportExportLabels(
        appTitle = "Personal Financial Manager",
        summaryTitle = "Resumen",
        periodLabel = "Periodo",
        incomeLabel = "Ingresos",
        expenseLabel = "Gastos",
        netLabel = "Balance",
        liquidityLabel = "Liquidez",
        debtLabel = "Deuda",
        exchangeRateLabel = "Tipo de cambio",
        accountsTitle = "Cuentas",
        categoriesTitle = "Categorias",
        movementsTitle = "Movimientos",
        dateCol = "Fecha",
        typeCol = "Tipo",
        accountCol = "Cuenta",
        targetAccountCol = "Destino",
        categoryCol = "Categoria",
        conceptCol = "Concepto",
        amountCol = "Monto",
        currencyCol = "Moneda",
        amountMxnCol = "Monto MXN",
        balanceOrDebtCol = "Saldo",
        shareCol = "Porcentaje",
        incomeTypeLabel = "Ingreso",
        expenseTypeLabel = "Gasto",
        transferTypeLabel = "Traspaso",
        savingsTypeLabel = "Ahorro",
    )

    private class TestEnv(private val ioDispatcher: CoroutineDispatcher) {
        val accountRepository = FakeAccountRepository()
        val categoryRepository = FakeCategoryRepository()
        val transactionRepository = FakeTransactionRepository(accountRepository)
        val preferencesRepository = FakePreferencesRepository()

        fun createViewModel(initialPeriod: ReportPeriod): ReportsViewModel = ReportsViewModel(
            observeFinancialReportUseCase = ObserveFinancialReportUseCase(
                accountRepository = accountRepository,
                categoryRepository = categoryRepository,
                transactionRepository = transactionRepository,
                preferencesRepository = preferencesRepository,
            ),
            csvReportExporter = CsvReportExporter(),
            xlsxReportExporter = XlsxReportExporter(),
            pdfReportExporter = PdfReportExporter(),
            ioDispatcher = ioDispatcher,
            initialPeriod = initialPeriod,
        )

        suspend fun seedSampleData() {
            val debit = saveAccount(
                Account(
                    name = "Nomina",
                    alias = "Nomina",
                    type = AccountType.DEBIT,
                    currency = CurrencyCode.MXN,
                    lastFourDigits = "1234",
                    initialBalance = BigDecimal("20000.00"),
                    currentBalance = BigDecimal("20000.00"),
                ),
            )
            val credit = saveAccount(
                Account(
                    name = "Tarjeta",
                    alias = "Tarjeta",
                    type = AccountType.CREDIT_CARD,
                    currency = CurrencyCode.MXN,
                    lastFourDigits = "5678",
                    initialDebt = BigDecimal("3000.00"),
                    currentDebt = BigDecimal("3000.00"),
                ),
            )
            val incomeCat = categoryRepository.save(
                Category(name = "Salario", type = CategoryType.INCOME, iconName = "work"),
            )
            val expenseCat = categoryRepository.save(
                Category(name = "Vivienda", type = CategoryType.EXPENSE, iconName = "home"),
            )
            val transferCat = categoryRepository.save(
                Category(name = "Traspasos", type = CategoryType.EXPENSE, iconName = "swap"),
            )

            record(LocalDate(2026, 3, 1), debit, null, incomeCat, "Quincena marzo", "15000.00", TransactionType.INCOME)
            record(LocalDate(2026, 3, 5), debit, null, expenseCat, "Renta", "4000.00", TransactionType.EXPENSE)
            record(LocalDate(2026, 3, 10), debit, credit, transferCat, "Pago TDC", "2000.00", TransactionType.TRANSFER)

            record(LocalDate(2026, 2, 1), debit, null, incomeCat, "Quincena feb", "12000.00", TransactionType.INCOME)
            record(LocalDate(2026, 2, 14), debit, null, expenseCat, "Despensa", "2500.00", TransactionType.EXPENSE)
        }

        private suspend fun saveAccount(account: Account): Account {
            val id = accountRepository.save(account)
            return account.copy(id = id)
        }

        private suspend fun record(
            date: LocalDate,
            source: Account,
            target: Account?,
            categoryId: Long,
            concept: String,
            amount: String,
            type: TransactionType,
        ) {
            transactionRepository.recordTransaction(
                transaction = Transaction(
                    date = date,
                    accountId = source.id,
                    targetAccountId = target?.id,
                    categoryId = categoryId,
                    concept = concept,
                    amount = BigDecimal(amount),
                    type = type,
                ),
                updatedSource = source,
                updatedTarget = target,
            )
        }
    }
}
