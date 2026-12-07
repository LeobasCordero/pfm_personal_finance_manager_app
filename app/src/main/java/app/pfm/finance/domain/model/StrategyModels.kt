package app.pfm.finance.domain.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

enum class DebtStrategy {
    AVALANCHE,
    SNOWBALL,
}

enum class DebtAccountStatus {
    PENDING,
    IN_PROGRESS,
    PAID_OFF,
}

data class DebtStrategyPlan(
    val id: Long = 0L,
    val strategy: DebtStrategy,
    val createdDate: LocalDate,
    val initialTotalDebtMxn: BigDecimal,
    val initialAccountDebtsMxn: Map<Long, BigDecimal> = emptyMap(),
)

data class DebtAccountProgress(
    val account: Account,
    val initialDebtMxn: BigDecimal,
    val currentDebtMxn: BigDecimal,
    val paidMxn: BigDecimal,
    val status: DebtAccountStatus,
)

data class DebtStrategyStatus(
    val plan: DebtStrategyPlan,
    val currentTotalDebtMxn: BigDecimal,
    val reducedDebtMxn: BigDecimal,
    val progressPercent: Int,
    val focusAccountName: String?,
    val accountProgress: List<DebtAccountProgress>,
)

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
