package app.pfm.finance.domain.model

import java.math.BigDecimal

enum class DebtStrategy {
    AVALANCHE,
    SNOWBALL,
}

data class DebtRecommendationItem(
    val rank: Int,
    val account: Account,
    val debtMxn: BigDecimal,
    val minimumPaymentMxn: BigDecimal?,
    val annualInterestRate: BigDecimal?,
)

data class CategorySpending(
    val categoryId: Long,
    val categoryName: String,
    val amountMxn: BigDecimal,
    val sharePercent: Int,
)

data class SavingsSuggestionSummary(
    val currentMonth: YearMonthKey,
    val monthlyIncomeMxn: BigDecimal,
    val monthlyExpensesMxn: BigDecimal,
    val totalMinimumPaymentsMxn: BigDecimal,
    val viableSavingsMxn: BigDecimal,
    val isIncomeConfigured: Boolean,
    val topExpenseCategories: List<CategorySpending>,
)
