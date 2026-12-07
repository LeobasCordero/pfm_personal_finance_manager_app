package app.pfm.finance.data.mapper

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.data.local.entity.GoalContributionEntity
import app.pfm.finance.data.local.entity.SavingsGoalEntity
import app.pfm.finance.domain.model.GoalContribution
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
)

fun GoalContribution.toEntity(currency: CurrencyCode): GoalContributionEntity = GoalContributionEntity(
    id = id,
    goalId = goalId,
    date = date,
    amountMinor = MoneyConverter.toMinorUnits(amount, currency),
    note = note,
)

fun GoalContributionEntity.toDomain(currency: CurrencyCode): GoalContribution = GoalContribution(
    id = id,
    goalId = goalId,
    date = date,
    amount = MoneyConverter.fromMinorUnits(amountMinor, currency),
    note = note,
)
