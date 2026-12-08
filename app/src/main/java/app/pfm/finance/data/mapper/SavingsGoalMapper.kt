package app.pfm.finance.data.mapper

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.data.local.entity.GoalContributionEntity
import app.pfm.finance.data.local.entity.SavingsGoalEntity
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.SavingsGoal

fun SavingsGoal.toEntity(): SavingsGoalEntity = SavingsGoalEntity(
    id = id,
    name = name,
    purpose = purpose,
    targetAmountMinor = MoneyConverter.toMinorUnits(targetAmount, currency),
    currency = currency,
    targetDate = targetDate,
    isActive = isActive,
    createdAt = createdAt,
    reminderEnabled = reminderEnabled,
    reminderDayOfMonth = reminderDayOfMonth,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    kind = kind.name,
)

fun SavingsGoalEntity.toDomain(): SavingsGoal = SavingsGoal(
    id = id,
    name = name,
    purpose = purpose,
    targetAmount = MoneyConverter.fromMinorUnits(targetAmountMinor, currency),
    currency = currency,
    targetDate = targetDate,
    isActive = isActive,
    createdAt = createdAt,
    reminderEnabled = reminderEnabled,
    reminderDayOfMonth = reminderDayOfMonth,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    kind = runCatching { GoalKind.valueOf(kind) }.getOrDefault(GoalKind.GOAL),
)

fun GoalContribution.toEntity(goalCurrency: CurrencyCode): GoalContributionEntity = GoalContributionEntity(
    id = id,
    goalId = goalId,
    date = date,
    amountMinor = MoneyConverter.toMinorUnits(amount, currency),
    note = note,
    currency = currency.name,
    convertedAmountMinorUnits = convertedAmount?.let { MoneyConverter.toMinorUnits(it, goalCurrency) },
    accountId = accountId,
    transactionId = transactionId,
)

fun GoalContributionEntity.toDomain(goalCurrency: CurrencyCode): GoalContribution {
    val contributionCurrency = runCatching { CurrencyCode.valueOf(currency) }.getOrDefault(goalCurrency)
    return GoalContribution(
        id = id,
        goalId = goalId,
        date = date,
        amount = MoneyConverter.fromMinorUnits(amountMinor, contributionCurrency),
        note = note,
        currency = contributionCurrency,
        convertedAmount = convertedAmountMinorUnits?.let { MoneyConverter.fromMinorUnits(it, goalCurrency) },
        accountId = accountId,
        transactionId = transactionId,
    )
}
