package app.pfm.finance.domain.usecase

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.GoalPlan
import app.pfm.finance.domain.model.GoalProgress
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.SavingsSuggestionSummary
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

class ObserveSavingsGoalsUseCase @Inject constructor(
    private val savingsGoalRepository: SavingsGoalRepository,
    private val generateSavingsSuggestionsUseCase: GenerateSavingsSuggestionsUseCase,
    private val preferencesRepository: PreferencesRepository,
) {
    operator fun invoke(
        today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    ): Flow<List<GoalProgress>> = combine(
        savingsGoalRepository.observeActiveGoals(),
        savingsGoalRepository.observeAllContributions(),
        generateSavingsSuggestionsUseCase(today),
        preferencesRepository.observePreferences(),
    ) { activeGoals, allContributions, savingsSummary, preferences ->
        val contributionsByGoal = allContributions.groupBy { it.goalId }
        activeGoals.map { goal ->
            buildGoalProgress(
                goal = goal,
                goalContributions = contributionsByGoal[goal.id].orEmpty(),
                savingsSummary = savingsSummary,
                preferences = preferences,
                today = today,
            )
        }
    }

    private fun buildGoalProgress(
        goal: SavingsGoal,
        goalContributions: List<GoalContribution>,
        savingsSummary: SavingsSuggestionSummary,
        preferences: AppPreferences,
        today: LocalDate,
    ): GoalProgress {
        val sortedContributions = goalContributions.sortedWith(
            compareByDescending<GoalContribution> { it.date }
                .thenByDescending { it.id },
        )
        val scale = goal.currency.minorUnitScale
        val savedAmount = sortedContributions
            .fold(BigDecimal.ZERO) { acc, item -> acc.add(item.convertedAmount ?: item.amount) }
            .setScale(scale, RoundingMode.HALF_UP)
        val isOpenSavings = goal.kind == GoalKind.SAVINGS && goal.targetAmount.compareTo(BigDecimal.ZERO) == 0
        val remainingAmount = if (isOpenSavings) {
            BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP)
        } else {
            goal.targetAmount
                .subtract(savedAmount)
                .coerceAtLeast(BigDecimal.ZERO)
                .setScale(scale, RoundingMode.HALF_UP)
        }
        val isCompleted = !isOpenSavings && remainingAmount.compareTo(BigDecimal.ZERO) == 0
        val progressPercent = if (isOpenSavings) 0 else computeProgressPercent(savedAmount, goal.targetAmount)
        val needsContributionThisMonth = !isOpenSavings && !isCompleted && sortedContributions.none {
            it.date.year == today.year && it.date.monthNumber == today.monthNumber
        }
        val plan = buildGoalPlan(
            goal = goal,
            remainingAmount = remainingAmount,
            isCompleted = isCompleted,
            isOpenSavings = isOpenSavings,
            savingsSummary = savingsSummary,
            preferences = preferences,
            today = today,
        )
        val preferredCurrency = preferences.preferredCurrency
        val savedInPreferred = convertCurrency(savedAmount, goal.currency, preferredCurrency, preferences)
        val targetInPreferred = convertCurrency(goal.targetAmount, goal.currency, preferredCurrency, preferences)
        val remainingInPreferred = convertCurrency(remainingAmount, goal.currency, preferredCurrency, preferences)
        return GoalProgress(
            goal = goal,
            savedAmount = savedAmount,
            remainingAmount = remainingAmount,
            progressPercent = progressPercent,
            isCompleted = isCompleted,
            needsContributionThisMonth = needsContributionThisMonth,
            plan = plan,
            contributions = sortedContributions,
            savedInPreferredCurrency = savedInPreferred,
            targetInPreferredCurrency = targetInPreferred,
            remainingInPreferredCurrency = remainingInPreferred,
            preferredCurrency = preferredCurrency,
        )
    }

    private fun computeProgressPercent(savedAmount: BigDecimal, targetAmount: BigDecimal): Int =
        if (targetAmount > BigDecimal.ZERO) {
            savedAmount
                .multiply(HUNDRED)
                .divide(targetAmount, 0, RoundingMode.DOWN)
                .toInt()
                .coerceIn(0, MAX_PERCENT)
        } else {
            0
        }

    @Suppress("LongParameterList")
    private fun buildGoalPlan(
        goal: SavingsGoal,
        remainingAmount: BigDecimal,
        isCompleted: Boolean,
        isOpenSavings: Boolean,
        savingsSummary: SavingsSuggestionSummary,
        preferences: AppPreferences,
        today: LocalDate,
    ): GoalPlan {
        val scale = goal.currency.minorUnitScale
        val viableMxn = savingsSummary.viableSavingsMxn
        val topCategories = savingsSummary.topExpenseCategories
        val targetDate = goal.targetDate
        return when {
            isOpenSavings -> GoalPlan(
                suggestedMonthlyContribution = null,
                estimatedMonthsToGoal = null,
                fitsViableSavings = null,
                localViableSavingsMxn = viableMxn,
                topExpenseCategories = topCategories,
            )
            isCompleted -> GoalPlan(
                suggestedMonthlyContribution = BigDecimal.ZERO.setScale(scale, RoundingMode.HALF_UP),
                estimatedMonthsToGoal = 0,
                fitsViableSavings = true,
                localViableSavingsMxn = viableMxn,
                topExpenseCategories = topCategories,
            )
            targetDate != null -> buildDeadlinePlan(
                goal = goal,
                targetDate = targetDate,
                remainingAmount = remainingAmount,
                savingsSummary = savingsSummary,
                preferences = preferences,
                today = today,
            )
            else -> buildOpenEndedPlan(
                goal = goal,
                remainingAmount = remainingAmount,
                savingsSummary = savingsSummary,
                preferences = preferences,
            )
        }
    }

    private fun buildDeadlinePlan(
        goal: SavingsGoal,
        targetDate: LocalDate,
        remainingAmount: BigDecimal,
        savingsSummary: SavingsSuggestionSummary,
        preferences: AppPreferences,
        today: LocalDate,
    ): GoalPlan {
        val monthsRemaining = ((targetDate.year - today.year) * MONTHS_PER_YEAR +
            (targetDate.monthNumber - today.monthNumber)).coerceAtLeast(1)
        val suggested = remainingAmount.divide(
            BigDecimal(monthsRemaining),
            goal.currency.minorUnitScale,
            RoundingMode.CEILING,
        )
        val suggestedMxn = convertToMxn(suggested, goal.currency, preferences)
        val fitsViable = if (savingsSummary.isIncomeConfigured) {
            savingsSummary.viableSavingsMxn >= suggestedMxn
        } else {
            null
        }
        return GoalPlan(
            suggestedMonthlyContribution = suggested,
            estimatedMonthsToGoal = monthsRemaining,
            fitsViableSavings = fitsViable,
            localViableSavingsMxn = savingsSummary.viableSavingsMxn,
            topExpenseCategories = savingsSummary.topExpenseCategories,
        )
    }

    private fun buildOpenEndedPlan(
        goal: SavingsGoal,
        remainingAmount: BigDecimal,
        savingsSummary: SavingsSuggestionSummary,
        preferences: AppPreferences,
    ): GoalPlan {
        val viableMxn = savingsSummary.viableSavingsMxn
        val viableInGoalCurrency = convertFromMxn(viableMxn, goal.currency, preferences)
        return if (viableMxn > BigDecimal.ZERO && viableInGoalCurrency > BigDecimal.ZERO) {
            val suggested = viableInGoalCurrency
                .coerceAtMost(remainingAmount)
                .setScale(goal.currency.minorUnitScale, RoundingMode.HALF_UP)
            val estimatedMonths = remainingAmount
                .divide(suggested, 0, RoundingMode.CEILING)
                .toInt()
                .coerceAtLeast(1)
            GoalPlan(
                suggestedMonthlyContribution = suggested,
                estimatedMonthsToGoal = estimatedMonths,
                fitsViableSavings = true,
                localViableSavingsMxn = viableMxn,
                topExpenseCategories = savingsSummary.topExpenseCategories,
            )
        } else {
            GoalPlan(
                suggestedMonthlyContribution = null,
                estimatedMonthsToGoal = null,
                fitsViableSavings = null,
                localViableSavingsMxn = viableMxn,
                topExpenseCategories = savingsSummary.topExpenseCategories,
            )
        }
    }

    private companion object {
        const val MAX_PERCENT = 100
        const val MONTHS_PER_YEAR = 12
        val HUNDRED: BigDecimal = BigDecimal(MAX_PERCENT)
    }
}
