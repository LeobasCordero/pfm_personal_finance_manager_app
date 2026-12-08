package app.pfm.finance.data.backup

import app.pfm.finance.core.util.CurrencyCode
import app.pfm.finance.core.util.MoneyConverter
import app.pfm.finance.domain.model.AppPreferences
import app.pfm.finance.domain.model.AppThemeMode
import app.pfm.finance.domain.model.GoalContribution
import app.pfm.finance.domain.model.GoalKind
import app.pfm.finance.domain.model.SavingsGoal
import app.pfm.finance.domain.model.TemplateFrequency
import app.pfm.finance.domain.model.TransactionKind
import app.pfm.finance.domain.model.TransactionTemplate
import app.pfm.finance.domain.model.TransactionType
import app.pfm.finance.domain.model.YearMonthKey
import java.math.BigDecimal
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate

internal fun SavingsGoal.toDto(): SavingsGoalBackupDto = SavingsGoalBackupDto(
    id = id,
    name = name,
    purpose = purpose,
    targetAmount = targetAmount.toPlainString(),
    currency = currency.name,
    targetDate = targetDate?.toString(),
    isActive = isActive,
    createdAt = createdAt.toString(),
    reminderEnabled = reminderEnabled,
    reminderDayOfMonth = reminderDayOfMonth,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    kind = kind.name,
)

internal fun SavingsGoalBackupDto.toDomain(): SavingsGoal = SavingsGoal(
    id = id,
    name = name,
    purpose = purpose,
    targetAmount = BigDecimal(targetAmount),
    currency = CurrencyCode.valueOf(currency),
    targetDate = targetDate?.let { LocalDate.parse(it) },
    isActive = isActive,
    createdAt = Instant.parse(createdAt),
    reminderEnabled = reminderEnabled,
    reminderDayOfMonth = reminderDayOfMonth,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    kind = runCatching { GoalKind.valueOf(kind) }.getOrDefault(GoalKind.GOAL),
)

internal fun GoalContribution.toDto(goalCurrency: CurrencyCode): GoalContributionBackupDto =
    GoalContributionBackupDto(
        id = id,
        goalId = goalId,
        date = date.toString(),
        amount = amount.toPlainString(),
        note = note,
        currency = currency.name,
        convertedAmountMinorUnits = convertedAmount?.let { MoneyConverter.toMinorUnits(it, goalCurrency) },
        accountId = accountId,
        transactionId = transactionId,
    )

internal fun GoalContributionBackupDto.toDomain(goalCurrency: CurrencyCode): GoalContribution =
    GoalContribution(
        id = id,
        goalId = goalId,
        date = LocalDate.parse(date),
        amount = BigDecimal(amount),
        note = note,
        currency = runCatching { CurrencyCode.valueOf(currency) }.getOrDefault(CurrencyCode.MXN),
        convertedAmount = convertedAmountMinorUnits?.let { MoneyConverter.fromMinorUnits(it, goalCurrency) },
        accountId = accountId,
        transactionId = transactionId,
    )

internal fun TransactionTemplate.toDto(): TransactionTemplateBackupDto = TransactionTemplateBackupDto(
    id = id,
    name = name,
    type = type.name,
    kind = kind.name,
    frequency = frequency.name,
    accountId = accountId,
    targetAccountId = targetAccountId,
    categoryId = categoryId,
    concept = concept,
    amount = amount.toPlainString(),
    dayOfMonth = dayOfMonth,
    isActive = isActive,
)

internal fun TransactionTemplateBackupDto.toDomain(): TransactionTemplate = TransactionTemplate(
    id = id,
    name = name,
    type = TransactionType.valueOf(type),
    kind = TransactionKind.fromPersisted(kind),
    frequency = TemplateFrequency.valueOf(frequency),
    accountId = accountId,
    targetAccountId = targetAccountId,
    categoryId = categoryId,
    concept = concept,
    amount = BigDecimal(amount),
    dayOfMonth = dayOfMonth,
    isActive = isActive,
)

internal fun AppPreferences.toDto(): AppPreferencesBackupDto = AppPreferencesBackupDto(
    themeMode = themeMode.name,
    monthlyIncome = monthlyIncome.toPlainString(),
    usdToMxnRate = usdToMxnRate.toPlainString(),
    usdPerMxn = usdPerMxn?.toPlainString(),
    jpyPerMxn = jpyPerMxn?.toPlainString(),
    cadPerMxn = cadPerMxn?.toPlainString(),
    hkdPerMxn = hkdPerMxn?.toPlainString(),
    sgdPerMxn = sgdPerMxn?.toPlainString(),
    exchangeRateDate = exchangeRateDate?.toString(),
    secondaryRatesLastAttemptDate = secondaryRatesLastAttemptDate?.toString(),
    lastExchangeRateUpdate = lastExchangeRateUpdate?.toString(),
    lastReconciledYear = lastReconciledMonth?.year,
    lastReconciledMonth = lastReconciledMonth?.month,
    remindersEnabled = remindersEnabled,
    paymentReminderLeadDays = paymentReminderLeadDays,
    reminderHour = reminderHour,
    reminderMinute = reminderMinute,
    backupScheduleEnabled = backupScheduleEnabled,
    backupHour = backupHour,
    backupMinute = backupMinute,
    lockOnResumeEnabled = lockOnResumeEnabled,
    preferredCurrency = preferredCurrency.name,
)

internal fun AppPreferencesBackupDto.toDomain(): AppPreferences {
    val reconciledMonth = if (lastReconciledYear != null && lastReconciledMonth != null) {
        require(lastReconciledMonth in YearMonthKey.MIN_MONTH..YearMonthKey.MAX_MONTH)
        YearMonthKey(year = lastReconciledYear, month = lastReconciledMonth)
    } else {
        null
    }
    return AppPreferences(
        themeMode = AppThemeMode.valueOf(themeMode),
        monthlyIncome = BigDecimal(monthlyIncome),
        usdToMxnRate = BigDecimal(usdToMxnRate),
        usdPerMxn = usdPerMxn?.let { BigDecimal(it) },
        jpyPerMxn = jpyPerMxn?.let { BigDecimal(it) },
        cadPerMxn = cadPerMxn?.let { BigDecimal(it) },
        hkdPerMxn = hkdPerMxn?.let { BigDecimal(it) },
        sgdPerMxn = sgdPerMxn?.let { BigDecimal(it) },
        exchangeRateDate = exchangeRateDate?.let { LocalDate.parse(it) },
        secondaryRatesLastAttemptDate = secondaryRatesLastAttemptDate?.let { LocalDate.parse(it) },
        lastExchangeRateUpdate = lastExchangeRateUpdate?.let { Instant.parse(it) },
        lastReconciledMonth = reconciledMonth,
        remindersEnabled = remindersEnabled,
        paymentReminderLeadDays = paymentReminderLeadDays,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        backupScheduleEnabled = backupScheduleEnabled,
        backupHour = backupHour,
        backupMinute = backupMinute,
        lockOnResumeEnabled = lockOnResumeEnabled,
        preferredCurrency = runCatching { CurrencyCode.valueOf(preferredCurrency) }.getOrDefault(CurrencyCode.MXN),
    )
}
