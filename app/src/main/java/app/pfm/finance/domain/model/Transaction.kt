package app.pfm.finance.domain.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

enum class TransferLeg {
    OUTFLOW,
    INFLOW,
}

data class Transaction(
    val id: Long = 0L,
    val date: LocalDate,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long,
    val concept: String,
    val amount: BigDecimal,
    val type: TransactionType,
    val kind: TransactionKind = TransactionKind.PURCHASE,
    val transferLeg: TransferLeg? = null,
    val transferGroupId: String? = null,
    val goalId: Long? = null,
) {
    val isOperatingIncome: Boolean
        get() = type == TransactionType.INCOME && kind != TransactionKind.LOAN
}
