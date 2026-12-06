package app.pfm.finance.domain.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

data class Transaction(
    val id: Long = 0L,
    val date: LocalDate,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long,
    val concept: String,
    val amount: BigDecimal,
    val type: TransactionType,
    val kind: TransactionKind = TransactionKind.STANDARD,
) {
    val isOperatingIncome: Boolean
        get() = type == TransactionType.INCOME && kind != TransactionKind.LOAN
}
