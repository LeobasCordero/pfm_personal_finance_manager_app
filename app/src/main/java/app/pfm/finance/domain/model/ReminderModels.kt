package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CurrencyCode
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

data class DuePaymentReminder(
    val accountId: Long,
    val accountName: String,
    val dueDate: LocalDate,
    val daysUntilDue: Int,
    val debtAmount: BigDecimal,
    val currency: CurrencyCode,
)

data class ReminderDigest(
    val evaluatedDate: LocalDate,
    val duePayments: List<DuePaymentReminder>,
    val goalsNeedingContributionCount: Int,
    val monthRolloverPending: Boolean,
) {
    val hasAnyReminder: Boolean
        get() = duePayments.isNotEmpty() ||
            goalsNeedingContributionCount > 0 ||
            monthRolloverPending
}
