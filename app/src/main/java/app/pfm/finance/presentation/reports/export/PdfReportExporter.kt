package app.pfm.finance.presentation.reports.export

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import app.pfm.finance.core.util.MoneyFormatter
import app.pfm.finance.domain.model.FinancialReport
import java.io.OutputStream
import javax.inject.Inject

class PdfReportExporter @Inject constructor() : ReportExporter {
    override fun export(
        report: FinancialReport,
        labels: ReportExportLabels,
        output: OutputStream,
    ) {
        val lines = buildPdfLines(report, labels)
        val document = PdfDocument()
        try {
            drawLines(document, lines)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    internal fun buildPdfLines(
        report: FinancialReport,
        labels: ReportExportLabels,
    ): List<String> = buildList {
        add("${labels.appTitle} — ${labels.summaryTitle}")
        add("${labels.periodLabel}: ${report.period.fileSlug()}")
        add("")
        add("${labels.incomeLabel}: ${MoneyFormatter.formatAmount(report.totalIncomeMxn)} MXN")
        add("${labels.expenseLabel}: ${MoneyFormatter.formatAmount(report.totalExpenseMxn)} MXN")
        add("${labels.netLabel}: ${MoneyFormatter.formatAmount(report.netPeriodMxn)} MXN")
        add("${labels.liquidityLabel}: ${MoneyFormatter.formatAmount(report.totalLiquidityMxn)} MXN")
        add("${labels.debtLabel}: ${MoneyFormatter.formatAmount(report.totalDebtMxn)} MXN")
        add("${labels.exchangeRateLabel}: ${MoneyFormatter.formatAmount(report.usdExchangeRate)} MXN")
        add("")

        add(labels.accountsTitle)
        report.activeAccounts.forEach { account ->
            val amount = MoneyFormatter.formatAmount(accountEffectiveAmount(account))
            add("- ${accountDisplayName(account)} (${account.type.name}): $amount ${account.currency.name}")
        }
        add("")

        add(labels.categoriesTitle)
        report.expenseByCategory.forEach { category ->
            add(
                "- ${category.categoryName}: ${MoneyFormatter.formatAmount(category.amountMxn)} MXN " +
                    "(${category.sharePercent}%)",
            )
        }
        add("")

        add(labels.movementsTitle)
        report.movements.forEach { movement ->
            val typeLabel = labels.transactionTypeLabel(movement.type)
            val accountTrail = if (movement.targetAccountName.isNullOrBlank()) {
                movement.accountName
            } else {
                "${movement.accountName} -> ${movement.targetAccountName}"
            }
            val originalAmount = MoneyFormatter.formatAmount(movement.amount)
            val mxnAmount = MoneyFormatter.formatAmount(movement.amountMxn)
            val line = "${movement.date} | $typeLabel | $accountTrail | ${movement.categoryName} | " +
                "${movement.concept} | $originalAmount ${movement.currency.name} ($mxnAmount MXN)"
            addAll(wrapLine(line))
        }
    }

    private fun drawLines(document: PdfDocument, lines: List<String>) {
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = TITLE_TEXT_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = BODY_TEXT_SIZE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            isAntiAlias = true
        }

        var pageNumber = 1
        var page = startPage(document, pageNumber)
        var y = MARGIN_TOP

        lines.forEachIndexed { index, line ->
            val paint = if (index == 0) titlePaint else bodyPaint
            val lineHeight = if (index == 0) TITLE_LINE_HEIGHT else BODY_LINE_HEIGHT
            if (y + lineHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                document.finishPage(page)
                pageNumber += 1
                page = startPage(document, pageNumber)
                y = MARGIN_TOP
            }
            if (line.isNotEmpty()) {
                page.canvas.drawText(line, MARGIN_HORIZONTAL, y, paint)
            }
            y += lineHeight
        }

        document.finishPage(page)
    }

    private fun startPage(document: PdfDocument, pageNumber: Int): PdfDocument.Page {
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        return document.startPage(pageInfo)
    }

    private fun wrapLine(line: String): List<String> {
        if (line.length <= MAX_CHARS_PER_LINE) {
            return listOf(line)
        }
        return line.chunked(MAX_CHARS_PER_LINE)
    }

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN_HORIZONTAL = 36f
        const val MARGIN_TOP = 48f
        const val MARGIN_BOTTOM = 48f
        const val TITLE_TEXT_SIZE = 14f
        const val BODY_TEXT_SIZE = 10f
        const val TITLE_LINE_HEIGHT = 22f
        const val BODY_LINE_HEIGHT = 15f
        const val MAX_CHARS_PER_LINE = 88
    }
}
