package app.pfm.finance.presentation.reports.export

import app.pfm.finance.domain.model.FinancialReport
import java.io.BufferedWriter
import java.io.OutputStream
import java.io.OutputStreamWriter
import javax.inject.Inject

class CsvReportExporter @Inject constructor() : ReportExporter {
    override fun export(
        report: FinancialReport,
        labels: ReportExportLabels,
        output: OutputStream,
    ) {
        val writer = BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8))
        writeSummarySection(writer, report, labels)
        writer.write(CRLF)
        writeAccountsSection(writer, report, labels)
        writer.write(CRLF)
        writeCategoriesSection(writer, report, labels)
        writer.write(CRLF)
        writeMovementsSection(writer, report, labels)
        writer.flush()
    }

    private fun writeSummarySection(
        writer: BufferedWriter,
        report: FinancialReport,
        labels: ReportExportLabels,
    ) {
        writeRow(writer, listOf(labels.appTitle, labels.summaryTitle))
        writeRow(writer, listOf(labels.periodLabel, report.period.fileSlug()))
        writeRow(writer, listOf(labels.incomeLabel, formatMxnAmount(report.totalIncomeMxn)))
        writeRow(writer, listOf(labels.expenseLabel, formatMxnAmount(report.totalExpenseMxn)))
        writeRow(writer, listOf(labels.netLabel, formatMxnAmount(report.netPeriodMxn)))
        writeRow(writer, listOf(labels.liquidityLabel, formatMxnAmount(report.totalLiquidityMxn)))
        writeRow(writer, listOf(labels.debtLabel, formatMxnAmount(report.totalDebtMxn)))
        writeRow(writer, listOf(labels.exchangeRateLabel, formatMxnAmount(report.usdExchangeRate)))
    }

    private fun writeAccountsSection(
        writer: BufferedWriter,
        report: FinancialReport,
        labels: ReportExportLabels,
    ) {
        writeRow(writer, listOf(labels.accountsTitle))
        writeRow(
            writer,
            listOf(
                labels.accountCol,
                labels.typeCol,
                labels.currencyCol,
                labels.balanceOrDebtCol,
            ),
        )
        report.activeAccounts.forEach { account ->
            writeRow(
                writer,
                listOf(
                    accountDisplayName(account),
                    account.type.name,
                    account.currency.name,
                    formatCurrencyAmount(accountEffectiveAmount(account), account.currency),
                ),
            )
        }
    }

    private fun writeCategoriesSection(
        writer: BufferedWriter,
        report: FinancialReport,
        labels: ReportExportLabels,
    ) {
        writeRow(writer, listOf(labels.categoriesTitle))
        writeRow(
            writer,
            listOf(
                labels.categoryCol,
                labels.amountMxnCol,
                labels.shareCol,
            ),
        )
        report.expenseByCategory.forEach { category ->
            writeRow(
                writer,
                listOf(
                    category.categoryName,
                    formatMxnAmount(category.amountMxn),
                    "${category.sharePercent}%",
                ),
            )
        }
    }

    private fun writeMovementsSection(
        writer: BufferedWriter,
        report: FinancialReport,
        labels: ReportExportLabels,
    ) {
        writeRow(writer, listOf(labels.movementsTitle))
        writeRow(
            writer,
            listOf(
                labels.dateCol,
                labels.typeCol,
                labels.accountCol,
                labels.targetAccountCol,
                labels.categoryCol,
                labels.conceptCol,
                labels.amountCol,
                labels.currencyCol,
                labels.amountMxnCol,
            ),
        )
        report.movements.forEach { movement ->
            writeRow(
                writer,
                listOf(
                    movement.date.toString(),
                    labels.transactionTypeLabel(movement.type),
                    movement.accountName,
                    movement.targetAccountName.orEmpty(),
                    movement.categoryName,
                    movement.concept,
                    formatCurrencyAmount(movement.amount, movement.currency),
                    movement.currency.name,
                    formatMxnAmount(movement.amountMxn),
                ),
            )
        }
    }

    private fun writeRow(writer: BufferedWriter, cells: List<String>) {
        writer.write(cells.joinToString(separator = ",") { escapeCsvField(it) })
        writer.write(CRLF)
    }

    internal fun escapeCsvField(value: String): String {
        val needsQuoting = value.any { ch -> ch == ',' || ch == '"' || ch == '\n' || ch == '\r' }
        if (!needsQuoting) {
            return value
        }
        return "\"${value.replace("\"", "\"\"")}\""
    }

    private companion object {
        const val CRLF = "\r\n"
    }
}
