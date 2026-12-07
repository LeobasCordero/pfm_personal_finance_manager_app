package app.pfm.finance.domain.model

import java.math.BigDecimal

enum class MinimumPaymentStatus {
    UNPAID,
    PARTIAL,
    PAID_NO_INTEREST,
}

data class LiabilityPaymentSummary(
    val paidThisMonth: BigDecimal,
    val status: MinimumPaymentStatus?,
)

data class DashboardSummary(
    val totalLiquidityMxn: BigDecimal,
    val totalDebtMxn: BigDecimal,
    val netBalanceMxn: BigDecimal,
    val monthlyIncomeMxn: BigDecimal,
    val monthlyExpenseMxn: BigDecimal,
    val usdExchangeRate: BigDecimal,
    val activeAccounts: List<Account>,
    val currentMonth: YearMonthKey,
    val liabilityPayments: Map<Long, LiabilityPaymentSummary> = emptyMap(),
)
