package app.pfm.finance.domain.model

import java.math.BigDecimal

enum class TemplateFrequency {
    ONE_TIME,
    FREQUENT,
    RECURRING,
}

data class TransactionTemplate(
    val id: Long = 0L,
    val name: String,
    val type: TransactionType,
    val kind: TransactionKind = TransactionKind.PURCHASE,
    val frequency: TemplateFrequency,
    val accountId: Long,
    val targetAccountId: Long? = null,
    val categoryId: Long,
    val concept: String,
    val amount: BigDecimal,
    val dayOfMonth: Int? = null,
    val isActive: Boolean = true,
)
