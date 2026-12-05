package app.pfm.finance.domain.model

enum class AccountType(
    val supportsLastFour: Boolean,
    val isLiability: Boolean,
) {
    DEBIT(supportsLastFour = true, isLiability = false),
    CREDIT_CARD(supportsLastFour = true, isLiability = true),
    LOAN(supportsLastFour = false, isLiability = true),
    MORTGAGE(supportsLastFour = false, isLiability = true),
    INVESTMENT(supportsLastFour = false, isLiability = false),
    CASH(supportsLastFour = false, isLiability = false),
}
