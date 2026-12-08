package app.pfm.finance.presentation.reports.export

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.FinancialReport
import app.pfm.finance.domain.model.ReportPeriod
import app.pfm.finance.domain.model.TransactionType
import java.io.OutputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class ReportExportFormat(
    val mimeType: String,
    val extension: String,
) {
    PDF(mimeType = "application/pdf", extension = "pdf"),
    CSV(mimeType = "text/csv", extension = "csv"),
    XLSX(
        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        extension = "xlsx",
    ),
    ;

    fun suggestedFileName(
        period: ReportPeriod,
        createdAt: LocalDateTime = LocalDateTime.now(),
    ): String {
        val stamp = createdAt.format(FILE_TIMESTAMP_FORMATTER)
        return "pfm-report-${period.fileSlug()}-$stamp.$extension"
    }

    private companion object {
        val FILE_TIMESTAMP_FORMATTER: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
    }
}

data class ReportExportLabels(
    val appTitle: String,
    val summaryTitle: String,
    val periodLabel: String,
    val incomeLabel: String,
    val expenseLabel: String,
    val netLabel: String,
    val liquidityLabel: String,
    val debtLabel: String,
    val exchangeRateLabel: String,
    val accountsTitle: String,
    val categoriesTitle: String,
    val movementsTitle: String,
    val dateCol: String,
    val typeCol: String,
    val accountCol: String,
    val targetAccountCol: String,
    val categoryCol: String,
    val conceptCol: String,
    val amountCol: String,
    val currencyCol: String,
    val amountMxnCol: String,
    val balanceOrDebtCol: String,
    val shareCol: String,
    val incomeTypeLabel: String,
    val expenseTypeLabel: String,
    val transferTypeLabel: String,
    val savingsTypeLabel: String = "Ahorro",
) {
    internal fun transactionTypeLabel(type: TransactionType): String = when (type) {
        TransactionType.INCOME -> incomeTypeLabel
        TransactionType.EXPENSE -> expenseTypeLabel
        TransactionType.TRANSFER -> transferTypeLabel
        TransactionType.SAVINGS -> savingsTypeLabel
    }
}

fun interface ReportExporter {
    fun export(
        report: FinancialReport,
        labels: ReportExportLabels,
        output: OutputStream,
    )
}

internal fun accountDisplayName(account: Account): String =
    account.alias.ifBlank { account.name }

internal fun accountEffectiveAmount(account: Account): BigDecimal =
    if (account.type.isLiability) account.currentDebt else account.currentBalance

internal fun formatMxnAmount(amount: BigDecimal): String =
    amount.setScale(CurrencyCode.MXN.minorUnitScale, RoundingMode.HALF_UP).toPlainString()

internal fun formatCurrencyAmount(amount: BigDecimal, currency: CurrencyCode): String =
    amount.setScale(currency.minorUnitScale, RoundingMode.HALF_UP).toPlainString()
