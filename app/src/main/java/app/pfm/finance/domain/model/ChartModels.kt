package app.pfm.finance.domain.model

import java.math.BigDecimal

enum class ChartRange(val monthCount: Int) {
    SIX_MONTHS(6),
    TWELVE_MONTHS(12),
}

data class MonthlyCashFlowPoint(
    val month: YearMonthKey,
    val incomeMxn: BigDecimal,
    val expenseMxn: BigDecimal,
)

data class CategoryExpensePoint(
    val categoryId: Long,
    val categoryName: String,
    val amountMxn: BigDecimal,
    val percentage: BigDecimal,
)

data class BalanceVsDebtPoint(
    val liquidityMxn: BigDecimal,
    val debtMxn: BigDecimal,
    val netWorthMxn: BigDecimal,
)

data class FinancialChartsData(
    val range: ChartRange,
    val referenceMonth: YearMonthKey,
    val monthlyCashFlow: List<MonthlyCashFlowPoint>,
    val topExpenseCategories: List<CategoryExpensePoint>,
    val balanceVsDebt: BalanceVsDebtPoint,
    val hasCashFlowData: Boolean,
    val hasBalanceOrDebtData: Boolean,
    val hasData: Boolean,
)
