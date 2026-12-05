package app.pfm.finance.presentation.reports.export

import app.pfm.finance.domain.model.FinancialReport
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject

class XlsxReportExporter @Inject constructor() : ReportExporter {
    override fun export(
        report: FinancialReport,
        labels: ReportExportLabels,
        output: OutputStream,
    ) {
        val zip = ZipOutputStream(output)
        writeEntry(zip, ENTRY_CONTENT_TYPES, XlsxXmlParts.contentTypesXml())
        writeEntry(zip, ENTRY_ROOT_RELS, XlsxXmlParts.rootRelsXml())
        writeEntry(
            zip,
            ENTRY_WORKBOOK,
            XlsxXmlParts.workbookXml(
                summarySheetName = labels.summaryTitle,
                movementsSheetName = labels.movementsTitle,
            ),
        )
        writeEntry(zip, ENTRY_WORKBOOK_RELS, XlsxXmlParts.workbookRelsXml())
        writeEntry(zip, ENTRY_STYLES, XlsxXmlParts.stylesXml())
        writeEntry(zip, ENTRY_SHEET_SUMMARY, XlsxXmlParts.buildWorksheetXml(buildSummaryRows(report, labels)))
        writeEntry(zip, ENTRY_SHEET_MOVEMENTS, XlsxXmlParts.buildWorksheetXml(buildMovementRows(report, labels)))
        zip.finish()
        zip.flush()
    }

    private fun buildSummaryRows(
        report: FinancialReport,
        labels: ReportExportLabels,
    ): List<List<XlsxCell>> = buildList {
        add(listOf(bold(labels.appTitle), bold(labels.summaryTitle)))
        add(listOf(text(labels.periodLabel), text(report.period.fileSlug())))
        add(listOf(text(labels.incomeLabel), number(formatMxnAmount(report.totalIncomeMxn))))
        add(listOf(text(labels.expenseLabel), number(formatMxnAmount(report.totalExpenseMxn))))
        add(listOf(text(labels.netLabel), number(formatMxnAmount(report.netPeriodMxn))))
        add(listOf(text(labels.liquidityLabel), number(formatMxnAmount(report.totalLiquidityMxn))))
        add(listOf(text(labels.debtLabel), number(formatMxnAmount(report.totalDebtMxn))))
        add(listOf(text(labels.exchangeRateLabel), number(formatMxnAmount(report.usdExchangeRate))))
        add(emptyList())

        add(listOf(bold(labels.accountsTitle)))
        add(
            listOf(
                bold(labels.accountCol),
                bold(labels.typeCol),
                bold(labels.currencyCol),
                bold(labels.balanceOrDebtCol),
            ),
        )
        report.activeAccounts.forEach { account ->
            add(
                listOf(
                    text(accountDisplayName(account)),
                    text(account.type.name),
                    text(account.currency.name),
                    number(formatCurrencyAmount(accountEffectiveAmount(account), account.currency)),
                ),
            )
        }
        add(emptyList())

        add(listOf(bold(labels.categoriesTitle)))
        add(
            listOf(
                bold(labels.categoryCol),
                bold(labels.amountMxnCol),
                bold(labels.shareCol),
            ),
        )
        report.expenseByCategory.forEach { category ->
            add(
                listOf(
                    text(category.categoryName),
                    number(formatMxnAmount(category.amountMxn)),
                    number(category.sharePercent.toString()),
                ),
            )
        }
    }

    private fun buildMovementRows(
        report: FinancialReport,
        labels: ReportExportLabels,
    ): List<List<XlsxCell>> = buildList {
        add(
            listOf(
                bold(labels.dateCol),
                bold(labels.typeCol),
                bold(labels.accountCol),
                bold(labels.targetAccountCol),
                bold(labels.categoryCol),
                bold(labels.conceptCol),
                bold(labels.amountCol),
                bold(labels.currencyCol),
                bold(labels.amountMxnCol),
            ),
        )
        report.movements.forEach { movement ->
            add(
                listOf(
                    text(movement.date.toString()),
                    text(labels.transactionTypeLabel(movement.type)),
                    text(movement.accountName),
                    text(movement.targetAccountName.orEmpty()),
                    text(movement.categoryName),
                    text(movement.concept),
                    number(formatCurrencyAmount(movement.amount, movement.currency)),
                    text(movement.currency.name),
                    number(formatMxnAmount(movement.amountMxn)),
                ),
            )
        }
    }

    private fun writeEntry(zip: ZipOutputStream, entryName: String, content: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun text(value: String): XlsxCell.Text = XlsxCell.Text(value)

    private fun bold(value: String): XlsxCell.Text =
        XlsxCell.Text(value = value, styleIndex = XlsxCell.STYLE_BOLD)

    private fun number(value: String): XlsxCell.Number = XlsxCell.Number(value)

    private companion object {
        const val ENTRY_CONTENT_TYPES = "[Content_Types].xml"
        const val ENTRY_ROOT_RELS = "_rels/.rels"
        const val ENTRY_WORKBOOK = "xl/workbook.xml"
        const val ENTRY_WORKBOOK_RELS = "xl/_rels/workbook.xml.rels"
        const val ENTRY_STYLES = "xl/styles.xml"
        const val ENTRY_SHEET_SUMMARY = "xl/worksheets/sheet1.xml"
        const val ENTRY_SHEET_MOVEMENTS = "xl/worksheets/sheet2.xml"
    }
}
