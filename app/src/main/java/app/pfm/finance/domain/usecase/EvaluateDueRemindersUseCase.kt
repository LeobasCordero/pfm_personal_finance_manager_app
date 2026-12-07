package app.pfm.finance.domain.usecase

import app.pfm.finance.domain.model.Account
import app.pfm.finance.domain.model.DuePaymentReminder
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.ReminderDigest
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.repository.AccountRepository
import app.pfm.finance.domain.repository.PreferencesRepository
import app.pfm.finance.domain.repository.SavingsGoalRepository
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

class EvaluateDueRemindersUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val savingsGoalRepository: SavingsGoalRepository,
    private val preferencesRepository: PreferencesRepository,
    private val checkMonthRolloverUseCase: CheckMonthRolloverUseCase,
) {
    suspend operator fun invoke(today: LocalDate): ReminderDigest {
        val preferences = preferencesRepository.observePreferences().first()
        val activeAccounts = accountRepository.observeActiveAccounts().first()
        val activeGoals = savingsGoalRepository.observeActiveGoals().first()
        val allContributions = savingsGoalRepository.observeAllContributions().first()
        val rolloverStatus = checkMonthRolloverUseCase.observeStatus(today = today).first()

        val duePayments = computeDuePayments(
            accounts = activeAccounts,
            today = today,
            leadDays = preferences.paymentReminderLeadDays,
        )
        val goalsNeedingContributionCount = countGoalsNeedingContribution(
            activeGoals = activeGoals,
            allContributions = allContributions,
            today = today,
        )

        return ReminderDigest(
            evaluatedDate = today,
            duePayments = duePayments,
            goalsNeedingContributionCount = goalsNeedingContributionCount,
            monthRolloverPending = rolloverStatus.needsReconciliation,
        )
    }

    private fun computeDuePayments(
        accounts: List<Account>,
        today: LocalDate,
        leadDays: Int,
    ): List<DuePaymentReminder> = accounts
        .mapNotNull { account ->
            val dueDay = account.paymentDueDay
            if (dueDay == null || account.currentDebt <= BigDecimal.ZERO) {
                null
            } else {
                val dueDate = nextDueDate(today = today, paymentDueDay = dueDay)
                val daysUntilDue = today.daysUntil(dueDate)
                if (daysUntilDue in 0..leadDays) {
                    DuePaymentReminder(
                        accountId = account.id,
                        accountName = account.name,
                        dueDate = dueDate,
                        daysUntilDue = daysUntilDue,
                        debtAmount = account.currentDebt,
                        currency = account.currency,
                    )
                } else {
                    null
                }
            }
        }
        .sortedWith(
            compareBy<DuePaymentReminder> { it.daysUntilDue }
                .thenBy { it.accountName },
        )

    private fun nextDueDate(today: LocalDate, paymentDueDay: Int): LocalDate {
        val currentMonthLastDay = lastDayOfMonth(today.year, today.monthNumber)
        val clampedCurrentDay = paymentDueDay.coerceIn(FIRST_DAY_OF_MONTH, currentMonthLastDay)
        return if (clampedCurrentDay >= today.dayOfMonth) {
            LocalDate(today.year, today.monthNumber, clampedCurrentDay)
        } else {
            val nextMonthStart = LocalDate(today.year, today.monthNumber, FIRST_DAY_OF_MONTH)
                .plus(1, DateTimeUnit.MONTH)
            val nextMonthLastDay = lastDayOfMonth(nextMonthStart.year, nextMonthStart.monthNumber)
            val clampedNextDay = paymentDueDay.coerceIn(FIRST_DAY_OF_MONTH, nextMonthLastDay)
            LocalDate(nextMonthStart.year, nextMonthStart.monthNumber, clampedNextDay)
        }
    }

    private fun lastDayOfMonth(year: Int, month: Int): Int =
        LocalDate(year, month, FIRST_DAY_OF_MONTH)
            .plus(1, DateTimeUnit.MONTH)
            .minus(1, DateTimeUnit.DAY)
            .dayOfMonth

    private fun countGoalsNeedingContribution(
        activeGoals: List<SavingsGoal>,
        allContributions: List<GoalContribution>,
        today: LocalDate,
    ): Int {
        val contributionsByGoal = allContributions.groupBy { it.goalId }
        return activeGoals.count { goal ->
            val goalContributions = contributionsByGoal[goal.id].orEmpty()
            val savedAmount = goalContributions.fold(BigDecimal.ZERO) { acc, item ->
                acc.add(item.amount)
            }
            val isIncomplete = savedAmount < goal.targetAmount
            val hasContributionThisMonth = goalContributions.any {
                it.date.year == today.year && it.date.monthNumber == today.monthNumber
            }
            val matchesGoalReminderDay = goal.reminderEnabled &&
                goal.reminderDayOfMonth == today.dayOfMonth
            isIncomplete && (!hasContributionThisMonth || matchesGoalReminderDay)
        }
    }

    private companion object {
        const val FIRST_DAY_OF_MONTH = 1
    }
}
