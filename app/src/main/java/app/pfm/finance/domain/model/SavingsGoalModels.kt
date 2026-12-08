package app.pfm.finance.domain.model

import app.pfm.finance.core.util.CurrencyCode
import java.math.BigDecimal
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

enum class GoalKind {
    GOAL,
    SAVINGS,
}

data class SavingsGoal(
    val id: Long = 0L,
    val name: String,
    val purpose: String = "",
    val targetAmount: BigDecimal,
    val currency: CurrencyCode = CurrencyCode.MXN,
    val targetDate: LocalDate? = null,
    val isActive: Boolean = true,
    val createdAt: Instant = Clock.System.now(),
    val reminderEnabled: Boolean = false,
    val reminderDayOfMonth: Int? = null,
    val reminderHour: Int? = null,
    val reminderMinute: Int? = null,
    val kind: GoalKind = GoalKind.GOAL,
)

data class GoalContribution(
    val id: Long = 0L,
    val goalId: Long,
    val date: LocalDate,
    val amount: BigDecimal,
    val note: String = "",
    val currency: CurrencyCode = CurrencyCode.MXN,
    val convertedAmount: BigDecimal? = null,
    val accountId: Long? = null,
    val transactionId: Long? = null,
)

data class GoalPlan(
    val suggestedMonthlyContribution: BigDecimal?,
    val estimatedMonthsToGoal: Int?,
    val fitsViableSavings: Boolean?,
    val localViableSavingsMxn: BigDecimal,
    val topExpenseCategories: List<CategorySpending> = emptyList(),
)

data class GoalProgress(
    val goal: SavingsGoal,
    val savedAmount: BigDecimal,
    val remainingAmount: BigDecimal,
    val progressPercent: Int,
    val isCompleted: Boolean,
    val needsContributionThisMonth: Boolean,
    val plan: GoalPlan,
    val contributions: List<GoalContribution>,
    val savedInPreferredCurrency: BigDecimal = savedAmount,
    val targetInPreferredCurrency: BigDecimal = goal.targetAmount,
    val remainingInPreferredCurrency: BigDecimal = remainingAmount,
    val preferredCurrency: CurrencyCode = goal.currency,
)
