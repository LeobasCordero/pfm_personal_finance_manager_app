package app.pfm.finance.presentation.reports

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.AccountType
import app.pfm.finance.domain.model.CategorySpending
import app.pfm.finance.domain.model.FinancialReport
import app.pfm.finance.domain.model.ReportMovementRow
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.presentation.reports.export.ReportExportLabels
import app.pfm.finance.presentation.reports.export.XlsxReportExporter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import org.testng.annotations.Test

class XlsxReportExporterTest {
    private val exporter = XlsxReportExporter()

    @Test
    fun exportWritesValidOpenXmlArchiveWithEscapedSummaryAndMovements() {
        val output = ByteArrayOutputStream()
        exporter.export(sampleReport(), sampleLabels(), output)

        val entries = readZipEntries(output.toByteArray())
        val expectedEntries = setOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/styles.xml",
            "xl/worksheets/sheet1.xml",
            "xl/worksheets/sheet2.xml",
        )
        assertEquals(expectedEntries, entries.keys)

        val sheet1 = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1.contains("<t>Personal Financial Manager</t>"))
        assertTrue(sheet1.contains("<t>2026</t>"))
        assertTrue(sheet1.contains("""t="n"><v>120000.00</v>"""))
        assertTrue(sheet1.contains("""t="n"><v>45000.75</v>"""))
        assertTrue(sheet1.contains("<t>R&amp;D &lt;Savings&gt;</t>"))
        assertTrue(sheet1.contains("<t>Food &amp; Drink</t>"))

        val sheet2 = entries.getValue("xl/worksheets/sheet2.xml")
        assertTrue(sheet2.contains("<t>Date</t>"))
        assertTrue(sheet2.contains("<t>Expense</t>"))
        assertTrue(
            sheet2.contains("<t>Tom &amp; Jerry &lt;Cafe&gt; &quot;Special&quot; &apos;Menu&apos;</t>"),
        )
        assertTrue(sheet2.contains("""t="n"><v>150.00</v>"""))
        assertTrue(sheet2.contains("""t="n"><v>3000.00</v>"""))
    }

    private fun readZipEntries(bytes: ByteArray): Map<String, String> {
        val result = linkedMapOf<String, String>()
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

    private fun sampleReport(): FinancialReport = FinancialReport(
        period = ReportPeriod.Annual(year = 2026),
        totalIncomeMxn = BigDecimal("120000.00"),
        totalExpenseMxn = BigDecimal("45000.75"),
        netPeriodMxn = BigDecimal("74999.25"),
        totalLiquidityMxn = BigDecimal("85000.00"),
        totalDebtMxn = BigDecimal("12000.00"),
        usdExchangeRate = BigDecimal("20.00"),
        expenseByCategory = listOf(
            CategorySpending(
                categoryId = 2L,
                categoryName = "Food & Drink",
                amountMxn = BigDecimal("3000.00"),
                sharePercent = 100,
            ),
        ),
        activeAccounts = listOf(
            Account(
                id = 1L,
                name = "Savings",
                alias = "R&D <Savings>",
                type = AccountType.DEBIT,
                currency = CurrencyCode.USD,
                lastFourDigits = "4321",
                currentBalance = BigDecimal("4250.00"),
            ),
        ),
        movements = listOf(
            ReportMovementRow(
                id = 20L,
                date = LocalDate(2026, 6, 15),
                type = TransactionType.EXPENSE,
                accountName = "R&D <Savings>",
                targetAccountName = null,
                categoryName = "Food & Drink",
                concept = "Tom & Jerry <Cafe> \"Special\" 'Menu'",
                amount = BigDecimal("150.00"),
                currency = CurrencyCode.USD,
                amountMxn = BigDecimal("3000.00"),
            ),
        ),
    )

    private fun sampleLabels(): ReportExportLabels = ReportExportLabels(
        appTitle = "Personal Financial Manager",
        summaryTitle = "Financial Summary",
        periodLabel = "Period",
        incomeLabel = "Income",
        expenseLabel = "Expenses",
        netLabel = "Net balance",
        liquidityLabel = "Liquidity",
        debtLabel = "Debt",
        exchangeRateLabel = "USD exchange rate",
        accountsTitle = "Accounts",
        categoriesTitle = "Expenses by category",
        movementsTitle = "Movements",
        dateCol = "Date",
        typeCol = "Type",
        accountCol = "Account",
        targetAccountCol = "Target account",
        categoryCol = "Category",
        conceptCol = "Concept",
        amountCol = "Amount",
        currencyCol = "Currency",
        amountMxnCol = "Amount MXN",
        balanceOrDebtCol = "Balance / Debt",
        shareCol = "Share",
        incomeTypeLabel = "Income",
        expenseTypeLabel = "Expense",
        transferTypeLabel = "Transfer",
        savingsTypeLabel = "Savings",
    )
}
