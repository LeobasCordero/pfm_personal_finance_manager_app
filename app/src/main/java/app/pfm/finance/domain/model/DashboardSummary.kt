package app.pfm.finance.domain.model

import java.math.BigDecimal

data class DashboardSummary(
    val totalLiquidityMxn: BigDecimal,
    val totalDebtMxn: BigDecimal,
    val netBalanceMxn: BigDecimal,
    val monthlyIncomeMxn: BigDecimal,
    val monthlyExpenseMxn: BigDecimal,
    val usdExchangeRate: BigDecimal,
    val activeAccounts: List<Account>,
    val currentMonth: YearMonthKey,
)
