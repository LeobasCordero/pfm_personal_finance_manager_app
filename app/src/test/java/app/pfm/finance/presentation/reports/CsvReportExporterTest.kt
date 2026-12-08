package app.pfm.finance.presentation.reports

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.FinancialReport
import app.pfm.finance.domain.model.ReportMovementRow
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.presentation.reports.export.CsvReportExporter
import app.pfm.finance.presentation.reports.export.ReportExportFormat
import app.pfm.finance.presentation.reports.export.ReportExportLabels
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class CsvReportExporterTest {
    private val exporter = CsvReportExporter()

    @Test
    fun exportIncludesLocalizedHeadersSummaryAccountsCategoriesAndRfc4180EscapedMovements() {
        val report = sampleReport()
        val labels = sampleLabels()
        val output = ByteArrayOutputStream()

        exporter.export(report, labels, output)

        val csv = output.toString(Charsets.UTF_8.name())
        val lines = csv.split("\r\n")

        assertEquals("Personal Financial Manager,Resumen financiero", lines[0])
        assertEquals("Periodo,2026-12", lines[1])
        assertEquals("Ingresos,25000.00", lines[2])
        assertEquals("Gastos,8450.50", lines[3])
        assertEquals("Balance neto,16549.50", lines[4])
        assertEquals("Liquidez,42000.00", lines[5])
        assertEquals("Deuda,6500.25", lines[6])
        assertEquals("Tipo de cambio USD,20.00", lines[7])

        assertTrue(lines.contains("Cuenta,Tipo,Moneda,Saldo o deuda"))
        assertTrue(lines.contains("Nomina Principal,DEBIT,MXN,42000.00"))
        assertTrue(lines.contains("Oro,CREDIT_CARD,MXN,6500.25"))

        assertTrue(lines.contains("Categoria,Monto MXN,Participacion"))
        assertTrue(lines.contains("Despensa,8450.50,100%"))

        assertTrue(
            lines.contains("Fecha,Tipo,Cuenta,Cuenta destino,Categoria,Concepto,Monto,Moneda,Monto MXN"),
        )
        assertTrue(
            lines.contains(
                "2026-12-05,Gasto,Nomina Principal,,Despensa," +
                    "\"Supermercado, \"\"La Comer\"\"\",8450.50,MXN,8450.50",
            ),
        )
        assertTrue(
            lines.contains(
                "2026-12-06,Traspaso,Nomina Principal,Oro,Traspaso,Pago tarjeta,1000.00,MXN,1000.00",
            ),
        )
        assertTrue(
            lines.contains(
                "2026-12-07,Ahorro,Nomina Principal,,Ahorro,Fondo emergencia,2500.00,MXN,2500.00",
            ),
        )
    }

    @Test
    fun suggestedFileNameUsesPeriodSlugAndExtension() {
        val createdAt = java.time.LocalDateTime.of(2026, 12, 6, 18, 45)
        assertEquals(
            "pfm-report-2026-12-20261206-1845.csv",
            ReportExportFormat.CSV.suggestedFileName(ReportPeriod.Monthly(2026, 12), createdAt),
        )
        assertEquals(
            "pfm-report-2026-20261206-1845.xlsx",
            ReportExportFormat.XLSX.suggestedFileName(ReportPeriod.Annual(2026), createdAt),
        )
        assertEquals(
            "pfm-report-2026-01-20261206-1845.pdf",
            ReportExportFormat.PDF.suggestedFileName(ReportPeriod.Monthly(2026, 1), createdAt),
        )
    }

    private fun sampleReport(): FinancialReport = FinancialReport(
        period = ReportPeriod.Monthly(year = 2026, month = 12),
        totalIncomeMxn = BigDecimal("25000.00"),
        totalExpenseMxn = BigDecimal("8450.50"),
        netPeriodMxn = BigDecimal("16549.50"),
        totalLiquidityMxn = BigDecimal("42000.00"),
        totalDebtMxn = BigDecimal("6500.25"),
        usdExchangeRate = BigDecimal("20.00"),
        expenseByCategory = listOf(
            CategorySpending(
                categoryId = 1L,
                categoryName = "Despensa",
                amountMxn = BigDecimal("8450.50"),
                sharePercent = 100,
            ),
        ),
        activeAccounts = sampleAccounts(),
        movements = sampleMovements(),
    )

    private fun sampleAccounts(): List<Account> = listOf(
        Account(
            id = 1L,
            name = "Banco A",
            alias = "Nomina Principal",
            type = AccountType.DEBIT,
            currency = CurrencyCode.MXN,
            lastFourDigits = "1234",
            currentBalance = BigDecimal("42000.00"),
        ),
        Account(
            id = 2L,
            name = "Tarjeta Banco B",
            alias = "Oro",
            type = AccountType.CREDIT_CARD,
            currency = CurrencyCode.MXN,
            lastFourDigits = "9876",
            currentDebt = BigDecimal("6500.25"),
        ),
    )

    private fun sampleMovements(): List<ReportMovementRow> = listOf(
        ReportMovementRow(
            id = 10L,
            date = LocalDate(2026, 12, 5),
            type = TransactionType.EXPENSE,
            accountName = "Nomina Principal",
            targetAccountName = null,
            categoryName = "Despensa",
            concept = "Supermercado, \"La Comer\"",
            amount = BigDecimal("8450.50"),
            currency = CurrencyCode.MXN,
            amountMxn = BigDecimal("8450.50"),
        ),
        ReportMovementRow(
            id = 11L,
            date = LocalDate(2026, 12, 6),
            type = TransactionType.TRANSFER,
            accountName = "Nomina Principal",
            targetAccountName = "Oro",
            categoryName = "Traspaso",
            concept = "Pago tarjeta",
            amount = BigDecimal("1000.00"),
            currency = CurrencyCode.MXN,
            amountMxn = BigDecimal("1000.00"),
        ),
        ReportMovementRow(
            id = 12L,
            date = LocalDate(2026, 12, 7),
            type = TransactionType.SAVINGS,
            accountName = "Nomina Principal",
            targetAccountName = null,
            categoryName = "Ahorro",
            concept = "Fondo emergencia",
            amount = BigDecimal("2500.00"),
            currency = CurrencyCode.MXN,
            amountMxn = BigDecimal("2500.00"),
        ),
    )

    private fun sampleLabels(): ReportExportLabels = ReportExportLabels(
        appTitle = "Personal Financial Manager",
        summaryTitle = "Resumen financiero",
        periodLabel = "Periodo",
        incomeLabel = "Ingresos",
        expenseLabel = "Gastos",
        netLabel = "Balance neto",
        liquidityLabel = "Liquidez",
        debtLabel = "Deuda",
        exchangeRateLabel = "Tipo de cambio USD",
        accountsTitle = "Cuentas",
        categoriesTitle = "Gastos por categoria",
        movementsTitle = "Movimientos",
        dateCol = "Fecha",
        typeCol = "Tipo",
        accountCol = "Cuenta",
        targetAccountCol = "Cuenta destino",
        categoryCol = "Categoria",
        conceptCol = "Concepto",
        amountCol = "Monto",
        currencyCol = "Moneda",
        amountMxnCol = "Monto MXN",
        balanceOrDebtCol = "Saldo o deuda",
        shareCol = "Participacion",
        incomeTypeLabel = "Ingreso",
        expenseTypeLabel = "Gasto",
        transferTypeLabel = "Traspaso",
        savingsTypeLabel = "Ahorro",
    )
}
